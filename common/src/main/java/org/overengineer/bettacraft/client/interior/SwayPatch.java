package org.overengineer.bettacraft.client.interior;

import com.mojang.blaze3d.buffers.GpuBuffer;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.MeshData;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.mojang.blaze3d.vertex.VertexFormatElement;
import java.nio.ByteBuffer;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.lwjgl.system.MemoryUtil;
import org.overengineer.bettacraft.config.ClientConfig;
import org.overengineer.bettacraft.tank.TankData;

/**
 * M77: the sway of the miniature's plants without the vertex budget. The static leaves of a cell (M70, one GPU buffer per
 * cell in the block format, {@link MiniatureMesh#staticPlants}) are the only geometry of the plants, also near: for the cells
 * of tanks within reach of the sway (resource level 2) the client keeps the bytes it uploaded as a template, writes the new
 * positions of the plants into it ({@link SwayKernel}: the same formula as inside, plus the root offset and the clip) and
 * uploads the template into the same buffer again (1.21.11: {@code CommandEncoder.writeToBuffer}, the buffer is made with
 * {@code USAGE_COPY_DST}; the leaves are two-sided there, every quad front and back, and both are written).
 * No {@code BufferBuilder} per frame, no shader pack hooks per frame (they run once when the cell is built), one draw per cell,
 * and the shader pack's shadow pass draws the same moved buffers, so the shadows sway too at no cost.
 * <p>
 * Every plant within the sway distance in effect sways; how often its pose is worked out follows how far it moves on screen
 * ({@link SwaySchedule}: near stems every frame, far carpets every few frames, never older than 100 ms), and the governor keeps
 * the time within {@code render.miniaturePlantSwayTimeBudget} by updating every plant less often, never by stopping single
 * ones. A plant whose sway fades out (beyond the distance, the tank out of the sway stage, {@code swayOffForTest}) is written
 * back at rest once.
 * <p>
 * Render thread only (the patch runs in the miniature's main pass before the tanks are drawn).
 */
final class SwayPatch {
    private SwayPatch() {}

    /** The governor of the swaying plants. */
    static final SwaySchedule SCHEDULE = new SwaySchedule();
    private static final SwayKernel KERNEL = new SwayKernel();
    private static long frame, lastFrameStart, workNanos;
    private static double frameNanos = 1e9 / 60, pixelsPerBlock = 771;
    private static int maxInterval = 4, notAtMax;
    /** Smoke tests: the time budget in ms instead of the config (NaN: the config). */
    static double budgetForTest = Double.NaN;

    /**
     * The bytes of a cell's static leaves as they were uploaded, kept to patch: where the positions are ({@code posOffset} in
     * every vertex of {@code stride} bytes) and how many vertices there are; {@code sides} 2 when every quad is in it twice
     * (1.21.11: front, then back with the vertices in reverse order, for the cut-out terrain pipeline that culls back faces).
     * Native memory, freed with {@link #free}.
     */
    static final class Template {
        final ByteBuffer bytes;
        final long address;
        final int stride, posOffset, vertices, sides;
        /** Taken over by a cell (else the cell build's result frees it). */
        boolean kept;
        private boolean freed;

        private Template(ByteBuffer bytes, int stride, int posOffset, int vertices, int sides) {
            this.bytes = bytes;
            this.address = MemoryUtil.memAddress(bytes);
            this.stride = stride;
            this.posOffset = posOffset;
            this.vertices = vertices;
            this.sides = sides;
        }

        /**
         * Worker thread: a copy of the cell's static leaves, or null when the buffer is not what the patch expects (the
         * vertices of {@link PlantMeshRenderer#emitStatic} one after the other, the position a part of the format): then the
         * cell stays static (a throttled warning, {@link MiniatureStats#swayBadCells}).
         */
        @javax.annotation.Nullable
        static Template of(MeshData data, int vertices, int[] quadStart, int[] quadCount, PlantMeshRenderer.Mesh[] meshes, int sides) {
            VertexFormat format = data.drawState().format();
            ByteBuffer src = data.vertexBuffer();
            int stride = format.getVertexSize();
            String bad = null;
            if (!format.contains(VertexFormatElement.POSITION)) bad = "no position in " + format;
            else if (data.drawState().vertexCount() != vertices || (long) vertices * stride != src.remaining()) {
                bad = data.drawState().vertexCount() + " vertices of " + stride + " bytes in " + src.remaining() + " bytes, " + vertices + " written";
            } else {
                for (int j = 0; j < quadStart.length && bad == null; j++) {
                    if (quadCount[j] * 4 != meshes[j].vertices() * sides || (quadStart[j] + quadCount[j]) * 4 > vertices) bad = "plant " + j + " has " + quadCount[j] + " quads, its mesh " + meshes[j].quads;
                }
            }
            if (bad != null) {
                org.overengineer.bettacraft.debug.LogArea.RENDER.warnThrottled("sway_template", "Plant sway: a miniature cell stays at rest, its buffer is not as written ({})", bad);
                return null;
            }
            ByteBuffer copy = MemoryUtil.memAlloc(src.remaining());
            MemoryUtil.memCopy(MemoryUtil.memAddress(src), MemoryUtil.memAddress(copy), src.remaining());
            return new Template(copy, stride, format.getOffset(VertexFormatElement.POSITION), vertices, sides);
        }

        /** Unit tests: an empty template of {@code vertices} of {@code stride} bytes, the position at {@code posOffset}. */
        static Template forTest(int vertices, int stride, int posOffset) {
            return forTest(vertices, stride, posOffset, 1);
        }

        /** Unit tests: as above, {@code sides} 2: every quad front and back (1.21.11). */
        static Template forTest(int vertices, int stride, int posOffset, int sides) {
            return new Template(MemoryUtil.memCalloc(vertices * stride), stride, posOffset, vertices, sides);
        }

        void free() {
            if (freed) return;
            freed = true;
            MemoryUtil.memFree(bytes);
        }

        long size() {
            return (long) vertices * stride;
        }
    }

    // ------------------------------------------------------------------ the frame

    /** Start of a main frame: the frame time, the pixels of a block on screen, the longest interval. */
    static void beginFrame(Minecraft mc) {
        long now = System.nanoTime();
        if (lastFrameStart != 0) {
            // the frame time without the last frame's own patching and uploading: else a burst (a tank entering the sway stage
            // with all its plants) makes the frames long, the longest interval falls to 1, every plant is due every frame and the
            // frames stay long (26.1.2: a million vertices a frame for seconds, the governor then shrank the sway distance)
            double dt = Math.clamp(now - lastFrameStart - workNanos, 1_000_000L, 250_000_000L);
            frameNanos += (dt - frameNanos) * 0.1;
        }
        lastFrameStart = now;
        frame++;
        double fov = Math.toRadians(Math.clamp(mc.options.fov().get(), 30, 110));
        pixelsPerBlock = mc.getWindow().getHeight() / (2 * Math.tan(fov / 2));
        maxInterval = SwaySchedule.maxInterval(frameNanos);
        workNanos = 0;
        notAtMax = 0;
        MiniatureStats.swayPatchNanos = 0;
        MiniatureStats.swayUploadNanos = 0;
        MiniatureStats.swayUploadBytes = 0;
        MiniatureStats.swayPlantsUpdated = 0;
        MiniatureStats.swayVerticesUpdated = 0;
        MiniatureStats.swayFastPlants = 0;
        MiniatureStats.swayPlantsInRange = 0;
        MiniatureStats.swayVerticesInRange = 0;
        MiniatureStats.swayPlantsFresh = 0;
        MiniatureStats.swayMaxAgeNanos = 0;
        MiniatureStats.swayNearestStill = Double.MAX_VALUE;
        MiniatureStats.swayFarthestMoving = 0;
    }

    /** End of the frame's patching: the governor sees the time. */
    static void endFrame() {
        double budget = Double.isNaN(budgetForTest) ? ClientConfig.plantSwayTimeBudget() : budgetForTest;
        SCHEDULE.frame(workNanos, budget * 1e6, notAtMax == 0);
        MiniatureStats.swayFrames++;
        MiniatureStats.swayWorkNanosTotal += workNanos;
        MiniatureStats.swayUploadNanosTotal += MiniatureStats.swayUploadNanos;
        MiniatureStats.swayUploadBytesTotal += MiniatureStats.swayUploadBytes;
        if (MiniatureStats.swayPlantsFresh < MiniatureStats.swayPlantsInRange) MiniatureStats.swayFramesStale++;
        if (MiniatureStats.swayNearestStill < MiniatureStats.swayFarthestMoving - 1e-3) MiniatureStats.swayFramesOrder++;
        MiniatureStats.swayGovernor = SCHEDULE.g();
        MiniatureStats.swayRangeFactor = SCHEDULE.range();
        MiniatureStats.swayMaxInterval = maxInterval;
        MiniatureStats.swayGovernorMeanNanos = SCHEDULE.meanNanos;
        MiniatureStats.swayNotAtMax = notAtMax;
        MiniatureStats.swayVerticesUpdatedTotal += MiniatureStats.swayVerticesUpdated;
        if (org.overengineer.bettacraft.debug.LogArea.RENDER.debug) SwayHitch.endFrame(SCHEDULE.g(), maxInterval, SCHEDULE.range(), backThisFrame);
        backThisFrame = 0;
    }

    /** M77 hitch hunt: plants posed back this frame ({@link SwayHitch}, only while the render debug log is on). */
    private static long backThisFrame;

    /** A new level: the governor starts again. */
    static void reset() {
        SCHEDULE.reset();
        lastFrameStart = 0;
    }

    /**
     * The plants of one tank this frame. {@code active}: the tank is in view and in the sway stage (its plants move); else the
     * plants that are not at rest go back to rest, except while the tank is out of view in the sway stage ({@code keep}: they
     * keep their last pose until it is seen again). {@code sway} is the configured sway distance in effect.
     */
    static void region(ClientRegion r, TankData t, Vec3 cam, float time, boolean active, boolean keep, double sway) {
        if (keep && !active) return;
        long t0 = System.nanoTime();
        BlockPos min = t.min();
        float mg = MiniatureRenderer.MARGIN;
        float fx = (t.sizeX() - 2 * mg) / r.sizeX, fy = (t.sizeY() - 2 * mg) / r.sizeY, fz = (t.sizeZ() - 2 * mg) / r.sizeZ;
        double ox = min.getX() + mg, oy = min.getY() + mg, oz = min.getZ() + mg;
        double worldScale = Math.max(fx, Math.max(fy, fz));
        boolean off = PlantMeshRenderer.swayOffForTest;
        double limit = sway * SCHEDULE.range();
        double g = SCHEDULE.g();
        double frameSeconds = frameNanos / 1e9;
        if (active && r.coralFade > 0) MiniaturePlants.sense(r, t, ox, oy, oz, fx, fy, fz, time);
        boolean hitch = org.overengineer.bettacraft.debug.LogArea.RENDER.debug;
        long now = System.nanoTime();
        long upload = 0;
        for (var e : r.meshes.long2ObjectEntrySet()) {
            MiniatureMesh mm = e.getValue();
            if (mm.cpu == null || mm.staticPlants == null) continue;
            Template tpl = mm.template;
            boolean dirty = false;
            DIRTY.clear();
            for (int j = 0; j < mm.cpu.length; j++) {
                PlantMeshRenderer.Mesh m = mm.cpu[j];
                boolean canMove = m.swayMax > 0 || m.coralModes != 0;
                float fade = 0, coral = 0;
                double d = Double.MAX_VALUE;
                if (active && canMove) {
                    AABB b = m.box;
                    d = PlantStages.distanceToBox(cam.x, cam.y, cam.z, ox + b.minX * fx, oy + b.minY * fy, oz + b.minZ * fz,
                            ox + b.maxX * fx, oy + b.maxY * fy, oz + b.maxZ * fz);
                    if (!off) {
                        fade = m.swayMax > 0 ? PlantStages.fade(d, limit) : 0;
                        coral = m.coralModes != 0 ? PlantStages.coralFade(d, limit) : 0;
                    }
                }
                boolean moves = fade > 0 || coral > 0;
                if (active && m.swayMax > 0) {
                    // the guard: by the sway alone (the corals move only up to their own, shorter distance)
                    if (fade > 0) MiniatureStats.swayFarthestMoving = Math.max(MiniatureStats.swayFarthestMoving, d);
                    else if (!off) MiniatureStats.swayNearestStill = Math.min(MiniatureStats.swayNearestStill, d);
                }
                if (!moves) {
                    if (tpl != null && mm.posed[j]) {
                        // back to rest once
                        patch(mm, j, tpl, time, 0, 0);
                        mm.posed[j] = false;
                        dirty = true;
                        markDirty(mm, j);
                    }
                    continue;
                }
                MiniatureStats.swayPlantsInRange++;
                MiniatureStats.swayVerticesInRange += m.vertices();
                MiniatureStats.plantsSway++;
                if (tpl == null) continue; // a refused buffer: counted in range, never fresh (the guards fail on it)
                double speed = Math.max(m.swaySpeed * fade, m.coralSpeed * coral) * worldScale;
                int n = SwaySchedule.interval(SwaySchedule.pixelsPerFrame(speed, frameSeconds, d, pixelsPerBlock), g, maxInterval);
                if (n < maxInterval) notAtMax++;
                // every plant its own phase: the updates of the plants at the same interval spread evenly over the frames
                int phase = (int) (it.unimi.dsi.fastutil.HashCommon.mix(mm.rootKeys[j] ^ e.getLongKey()) & 0x7fffffff);
                boolean due = !mm.posed[j] || frame - mm.plantFrame[j] >= n || ((frame + phase) & (n - 1)) == 0
                        || m.reactive && coral > 0 && m.anyDisturbance(time);
                if (due) {
                    if (hitch && mm.posed[j] && time < mm.plantTime[j] - 1e-3F) {
                        backThisFrame++;
                        SwayHitch.poseBack(m.species == null ? "?" : m.species.id(), mm.plantTime[j] - time);
                    }
                    mm.plantTime[j] = time;
                    patch(mm, j, tpl, time, fade, coral);
                    mm.posed[j] = true;
                    mm.plantFrame[j] = frame;
                    mm.plantNanos[j] = now;
                    dirty = true;
                    markDirty(mm, j);
                    MiniatureStats.swayPlantsUpdated++;
                    MiniatureStats.swayVerticesUpdated += m.vertices();
                }
                if (hitch) SwayHitch.lag(time - mm.plantTime[j]);
                if (frame - mm.plantFrame[j] < maxInterval) MiniatureStats.swayPlantsFresh++;
                MiniatureStats.swayMaxAgeNanos = Math.max(MiniatureStats.swayMaxAgeNanos, now - mm.plantNanos[j]);
            }
            if (dirty) {
                long u0 = System.nanoTime();
                upload(mm, tpl);
                upload += System.nanoTime() - u0;
            }
        }
        long dt = System.nanoTime() - t0;
        MiniatureStats.swayUploadNanos += upload;
        MiniatureStats.swayPatchNanos += dt - upload;
        workNanos += dt;
    }

    /** Writes plant {@code j} of the cell at {@code time} ({@code sway}, {@code anim}: 0 = at rest) into the template. */
    static void patch(MiniatureMesh mm, int j, Template tpl, float time, float sway, float anim) {
        PlantMeshRenderer.Mesh m = mm.cpu[j];
        long key = mm.rootKeys[j];
        float rx = BlockPos.getX(key), ry = BlockPos.getY(key), rz = BlockPos.getZ(key);
        int stride = tpl.stride;
        long a = tpl.address + (long) mm.rootQuadStart[j] * 4 * stride + tpl.posOffset;
        if (m.coralModes == 0) {
            patchSway(m, a, stride, tpl.sides, rx, ry, rz, time, sway);
            MiniatureStats.swayFastPlants++;
            return;
        }
        boolean two = tpl.sides == 2;
        long quadBytes = 4L * stride * tpl.sides;
        SwayKernel k = KERNEL;
        k.begin(m, time, sway, anim);
        for (PlantMeshRenderer.Layer l : m.layers) {
            int quads = l.light.size();
            for (int q = 0; q < quads; q++) {
                int mode = l.mode.getInt(q);
                for (int c = 0; c < 4; c++) {
                    k.vertex(l, q * 4 + c, mode);
                    long v = a + (long) c * stride;
                    MemoryUtil.memPutFloat(v, rx + k.x);
                    MemoryUtil.memPutFloat(v + 4, ry + k.y);
                    MemoryUtil.memPutFloat(v + 8, rz + k.z);
                    if (two) {
                        // the back: the same corner, in reverse order after the front
                        v = a + (long) (7 - c) * stride;
                        MemoryUtil.memPutFloat(v, rx + k.x);
                        MemoryUtil.memPutFloat(v + 4, ry + k.y);
                        MemoryUtil.memPutFloat(v + 8, rz + k.z);
                    }
                }
                a += quadBytes;
            }
        }
    }

    /**
     * The common case, as {@link SwayKernel} computes it for a plant without coral motions: only x and z move (without a clip
     * y stays as uploaded), and a vertex whose sway amplitude is 0 (at the root) never moves, so it is not written at all (its
     * rest pose, clipped by {@link PlantMeshRenderer#emitStatic}, is in the template).
     */
    private static void patchSway(PlantMeshRenderer.Mesh m, long a, int stride, int sides, float rx, float ry, float rz, float time, float sway) {
        PlantClip clip = m.clip;
        float[] cp = CLIP;
        float sA = 0, cA = 0, sC = 0, cC = 0;
        if (m.swayMax > 0 && sway > 0) {
            double t1 = time * SwayKernel.W + m.phase, t2 = time * SwayKernel.W * 0.8 + m.phase * 1.3;
            sA = (float) Math.sin(t1) * sway;
            cA = (float) Math.cos(t1) * sway;
            sC = (float) Math.sin(t2) * sway * 0.6F;
            cC = (float) Math.cos(t2) * sway * 0.6F;
        }
        long quadBytes = 4L * stride * sides;
        for (PlantMeshRenderer.Layer l : m.layers) {
            int quads = l.light.size();
            if (quads == 0) continue;
            float[] v = l.v.elements(), pre = l.pre;
            for (int q = 0; q < quads; q++, a += quadBytes) {
                for (int c = 0; c < 4; c++) {
                    int i = q * 4 + c, o = i * PlantMeshRenderer.STRIDE, p = i * PlantMeshRenderer.PRE;
                    float amp = pre[p];
                    if (amp == 0) continue;
                    float x = v[o] + amp * (sA * pre[p + 2] + cA * pre[p + 1]), y = v[o + 1], z = v[o + 2] + amp * (cC * pre[p + 4] - sC * pre[p + 3]);
                    if (clip != null) {
                        cp[0] = x;
                        cp[1] = y;
                        cp[2] = z;
                        clip.apply(cp);
                        x = cp[0];
                        y = cp[1];
                        z = cp[2];
                    }
                    // 1.21.11: the back of a two-sided quad holds the same corners in reverse order after the front
                    for (int side = 0; side < sides; side++) {
                        long w = a + (long) (side == 0 ? c : 7 - c) * stride;
                        MemoryUtil.memPutFloat(w, rx + x);
                        if (clip != null) MemoryUtil.memPutFloat(w + 4, ry + y);
                        MemoryUtil.memPutFloat(w + 8, rz + z);
                    }
                }
            }
        }
    }

    private static final float[] CLIP = new float[3];

    /** Every plant of the cell that is not at rest back to rest (the cell gives its template back). */
    static void rest(MiniatureMesh mm) {
        Template tpl = mm.template;
        if (tpl == null || mm.cpu == null || mm.staticPlants == null) return;
        boolean dirty = false;
        for (int j = 0; j < mm.posed.length; j++) {
            if (!mm.posed[j]) continue;
            patch(mm, j, tpl, 0, 0, 0);
            mm.posed[j] = false;
            dirty = true;
        }
        if (dirty) {
            DIRTY.clear();
            upload(mm, tpl);
        }
    }

    /** The quads of the plants written this frame in the cell being patched (first quad, end quad; neighbours merged). */
    private static final it.unimi.dsi.fastutil.ints.IntArrayList DIRTY = new it.unimi.dsi.fastutil.ints.IntArrayList();

    private static void markDirty(MiniatureMesh mm, int j) {
        int from = mm.rootQuadStart[j], to = from + mm.rootQuadCount[j];
        int n = DIRTY.size();
        if (n > 0 && DIRTY.getInt(n - 1) == from) DIRTY.set(n - 1, to);
        else {
            DIRTY.add(from);
            DIRTY.add(to);
        }
    }

    /**
     * The written plants into the cell's buffer: only their bytes (the plants of a cell lie one after the other), or the whole
     * template when most of the cell changed. {@link #DIRTY} empty: the whole template. 1.21.11: written with the command
     * encoder ({@code writeToBuffer}, the buffer has {@code USAGE_COPY_DST}; there is no orphaning as with 1.21.1's
     * {@code glBufferData}).
     */
    private static void upload(MiniatureMesh mm, Template tpl) {
        long quadBytes = 4L * tpl.stride, dirty = 0;
        for (int i = 0; i < DIRTY.size(); i += 2) dirty += (DIRTY.getInt(i + 1) - DIRTY.getInt(i)) * quadBytes;
        if (DIRTY.isEmpty() || dirty * 2 > tpl.size()) {
            write(mm, 0, tpl.size());
            MiniatureStats.swayUploadBytes += tpl.size();
        } else {
            for (int i = 0; i < DIRTY.size(); i += 2) {
                long off = DIRTY.getInt(i) * quadBytes, len = (DIRTY.getInt(i + 1) - DIRTY.getInt(i)) * quadBytes;
                write(mm, off, len);
            }
            MiniatureStats.swayUploadBytes += dirty;
        }
    }

    /** Bytes {@code off} to {@code off + len} of the template into the cell's buffer. */
    private static void write(MiniatureMesh mm, long off, long len) {
        Template tpl = mm.template;
        GpuBuffer buffer = mm.staticPlants.vertices();
        RenderSystem.getDevice().createCommandEncoder().writeToBuffer(buffer.slice(off, len), MemoryUtil.memSlice(tpl.bytes, (int) off, (int) len));
    }

    /**
     * Smoke tests: bytes {@code off} to {@code off + len} of the cell's buffer read back (copied into a buffer that can be mapped
     * for reading; the cell's buffer has {@code USAGE_COPY_SRC}). The caller frees it.
     */
    private static ByteBuffer readBack(MiniatureMesh mm, long off, int len) {
        var device = RenderSystem.getDevice();
        var encoder = device.createCommandEncoder();
        try (GpuBuffer tmp = device.createBuffer(() -> "Bettacraft sway probe", GpuBuffer.USAGE_COPY_DST | GpuBuffer.USAGE_MAP_READ, len)) {
            encoder.copyToBuffer(mm.staticPlants.vertices().slice(off, len), tmp.slice());
            // the probe buffer is mapped persistently (not coherent): the copy must have run on the GPU and be visible before it
            // is read (a busy GPU, as under a shader pack, still had the old bytes there)
            org.lwjgl.opengl.GL42.glMemoryBarrier(org.lwjgl.opengl.GL44.GL_CLIENT_MAPPED_BUFFER_BARRIER_BIT);
            try (com.mojang.blaze3d.buffers.GpuFence fence = encoder.createFence()) {
                org.lwjgl.opengl.GL11.glFlush();
                fence.awaitCompletion(2_000_000_000L);
            }
            try (GpuBuffer.MappedView view = encoder.mapBuffer(tmp, true, false)) {
                ByteBuffer src = view.data();
                ByteBuffer out = MemoryUtil.memAlloc(len);
                MemoryUtil.memCopy(MemoryUtil.memAddress(src), MemoryUtil.memAddress(out), len);
                return out;
            }
        }
    }

    /**
     * Smoke tests: the plants of a tank in the sway stage: per plant its species, its world box (6), the amplitude of its sway
     * on screen (px) at this distance, the sum of its positions in the GPU buffer (read back) and whether it moves now.
     */
    static void probes(ClientRegion r, TankData t, Vec3 cam, double sway, java.util.List<Object[]> out) {
        BlockPos min = t.min();
        float mg = MiniatureRenderer.MARGIN;
        float fx = (t.sizeX() - 2 * mg) / r.sizeX, fy = (t.sizeY() - 2 * mg) / r.sizeY, fz = (t.sizeZ() - 2 * mg) / r.sizeZ;
        double ox = min.getX() + mg, oy = min.getY() + mg, oz = min.getZ() + mg;
        double worldScale = Math.max(fx, Math.max(fy, fz));
        double limit = sway * SCHEDULE.range();
        for (MiniatureMesh mm : r.meshes.values()) {
            if (mm.cpu == null || mm.staticPlants == null) continue;
            for (int j = 0; j < mm.cpu.length; j++) {
                PlantMeshRenderer.Mesh m = mm.cpu[j];
                AABB b = m.box;
                double[] box = {ox + b.minX * fx, oy + b.minY * fy, oz + b.minZ * fz, ox + b.maxX * fx, oy + b.maxY * fy, oz + b.maxZ * fz};
                double d = PlantStages.distanceToBox(cam.x, cam.y, cam.z, box[0], box[1], box[2], box[3], box[4], box[5]);
                float fade = m.swayMax > 0 ? PlantStages.fade(d, limit) : 0;
                float coral = m.coralModes != 0 ? PlantStages.coralFade(d, limit) : 0;
                double amp = m.swayMax * fade * worldScale * pixelsPerBlock / Math.max(0.5, d);
                double sum = Double.NaN;
                if (mm.template != null && mm.rootQuadCount[j] > 0) {
                    Template tpl = mm.template;
                    int bytes = mm.rootQuadCount[j] * 4 * tpl.stride;
                    ByteBuffer buf = readBack(mm, (long) mm.rootQuadStart[j] * 4 * tpl.stride, bytes);
                    try {
                        sum = 0;
                        for (int o = tpl.posOffset; o + 12 <= bytes; o += tpl.stride) sum += buf.getFloat(o) * 1.7 + buf.getFloat(o + 4) * 0.3 + buf.getFloat(o + 8);
                    } finally {
                        MemoryUtil.memFree(buf);
                    }
                }
                String name = m.species == null ? "?" : m.species.id();
                out.add(new Object[] {name, box, amp, sum, fade > 0 || coral > 0, d});
            }
        }
    }
}
