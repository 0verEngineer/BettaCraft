package org.overengineer.bettacraft.client.render;

import com.mojang.blaze3d.buffers.GpuBuffer;
import com.mojang.blaze3d.buffers.GpuBufferSlice;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.mojang.blaze3d.vertex.VertexFormatElement;
import it.unimi.dsi.fastutil.ints.Int2IntOpenHashMap;
import java.nio.ByteBuffer;
import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import javax.annotation.Nullable;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.resources.Identifier;
import org.joml.Matrix3f;
import org.joml.Matrix4f;
import org.joml.Matrix4fc;
import org.lwjgl.system.MemoryUtil;
import org.overengineer.bettacraft.client.interior.IrisCompat;
import org.overengineer.bettacraft.tank.TankBlockEntity;

/**
 * M80.9: the critters of a tank beyond {@code render.critterDetailDistance} as one mesh on the graphics card ({@code render.critterMesh}).
 * <p>
 * Every frame {@link CritterRenderer} compares the animals with the mesh of their tank: an animal that has visibly moved (its position
 * by more than a quarter of a pixel at its distance, its heading by more than two degrees), changed its look or its level of detail, a
 * new or a gone animal, another light or another shader state make the mesh stale. A stale mesh is rebuilt at most
 * {@code render.critterMeshRate} times a second: the render thread only works out the matrices of the animals' parts (a plan), a
 * worker thread writes the vertices (the expensive part), the render thread uploads the finished buffer. Until then the old mesh stays
 * on screen; an animal it does not hold is drawn one by one as before (and the near ones always, with their walking legs). A tank at
 * rest costs a handful of draws per frame.
 * <p>
 * Ports (1.21.11 and 26.x): the block entity renderer only submits its draws here, so the tank's renderer queues its mesh with the
 * pose of the frame ({@link Batch#draw}) and the queue is drawn in the level stage after the block entities ({@link #onRenderStage}),
 * with vanilla's entity cut-out pipeline (no face culling), the pipeline the critters are drawn with one by one: the same light,
 * overlay and fog. One vertex buffer per tank, one draw per texture (own textures first, then the overlays drawn over them). The
 * worker writes the vertices itself in the format the pipeline has when the plan is made (the render thread asks it): with an Iris
 * shader pack that is Iris' extended entity format, whose ids (of the tank, taken on the render thread), mid texture coordinates and
 * tangents are written here too; a mesh built for another format than the pipeline has when drawn is not drawn (the animals one by
 * one until the next build). With a pack the draw runs in Iris' block entity phase, so the pack lights the critters with its block
 * entity program as before.
 */
public final class CritterMeshes {
    private CritterMeshes() {}

    /** Bench and smoke counters (render thread): rebuilds started, finished buffers uploaded, upload time, worker time, vertices uploaded, draws. */
    public static long buildsTotal, uploadsTotal, uploadNanosTotal, planNanosTotal, drawNanosTotal, meshDrawsTotal, meshAnimalsTotal, discardedTotal;
    /** Worker thread: the time spent writing vertices and the vertices written (read on the render thread for the smokes). */
    public static volatile long workerNanosTotal, verticesTotal;

    private static final ExecutorService WORKER = Executors.newSingleThreadExecutor(r -> {
        Thread t = new Thread(r, "Bettacraft critter meshes");
        t.setDaemon(true);
        t.setPriority(Thread.NORM_PRIORITY - 1);
        return t;
    });

    private static final Map<TankBlockEntity, Batch> BATCHES = new IdentityHashMap<>();
    private static long lastSweep;

    /** The pipeline of the mesh: the one the critters are drawn with one by one ({@code entityCutoutNoCull}). */
    static RenderPipeline pipeline() {
        return RenderPipelines.ENTITY_CUTOUT_NO_CULL;
    }

    // ------------------------------------------------------------------ textures (render thread)

    private static final List<Identifier> TEXTURES = new ArrayList<>();
    private static final List<Boolean> OVERLAY = new ArrayList<>();
    private static final Map<Identifier, Integer> TEXTURE_INDEX = new java.util.HashMap<>();

    /** The index of a texture (its own texture of a body plan, or {@code overlay}: bands, dots, lines drawn over it). */
    static int texture(Identifier tex, boolean overlay) {
        Integer i = TEXTURE_INDEX.get(tex);
        if (i != null) return i;
        synchronized (OVERLAY) {
            int n = TEXTURES.size();
            TEXTURES.add(tex);
            OVERLAY.add(overlay);
            TEXTURE_INDEX.put(tex, n);
            return n;
        }
    }

    /** Whether texture {@code k} is an overlay (read on the worker: the lists only grow, on the render thread). */
    private static boolean overlay(int k) {
        synchronized (OVERLAY) {
            return k < OVERLAY.size() && OVERLAY.get(k);
        }
    }

    // ------------------------------------------------------------------ the plan (render thread) and its build (worker)

    /** Floats per part in a plan: the position matrix (4x3) and the normal matrix (3x3). */
    private static final int MAT = 21;

    /**
     * What a rebuild draws, worked out on the render thread: per part of every animal its baked quads, its texture, its tint and its
     * matrices (tank coordinates, relative to the controller); per animal what the mesh was built from (for the comparisons).
     */
    static final class Plan {
        final boolean pack;
        final int light;
        final boolean nether;
        @Nullable
        final short[] ids;
        /** The vertex format of {@link #pipeline()} when the plan was submitted (null in the unit tests: nothing is built). */
        @Nullable
        VertexFormat format;
        CritterMesh[] mesh = new CritterMesh[256];
        int[] tex = new int[256];
        int[] color = new int[256];
        float[] mat = new float[256 * MAT];
        int parts;
        int[] id = new int[64];
        double[] x = new double[64], y = new double[64], z = new double[64];
        float[] yaw = new float[64];
        byte[] lod = new byte[64];
        int[] sig = new int[64];
        int animals;

        Plan(boolean pack, int light, boolean nether, @Nullable short[] ids) {
            this.pack = pack;
            this.light = light;
            this.nether = nether;
            this.ids = ids;
        }

        void part(CritterMesh m, int texture, int argb, Matrix4f p, Matrix3f n) {
            if (parts == mesh.length) {
                int c = parts * 2;
                mesh = java.util.Arrays.copyOf(mesh, c);
                tex = java.util.Arrays.copyOf(tex, c);
                color = java.util.Arrays.copyOf(color, c);
                mat = java.util.Arrays.copyOf(mat, c * MAT);
            }
            int o = parts * MAT;
            float[] f = mat;
            f[o] = p.m00(); f[o + 1] = p.m01(); f[o + 2] = p.m02();
            f[o + 3] = p.m10(); f[o + 4] = p.m11(); f[o + 5] = p.m12();
            f[o + 6] = p.m20(); f[o + 7] = p.m21(); f[o + 8] = p.m22();
            f[o + 9] = p.m30(); f[o + 10] = p.m31(); f[o + 11] = p.m32();
            f[o + 12] = n.m00(); f[o + 13] = n.m01(); f[o + 14] = n.m02();
            f[o + 15] = n.m10(); f[o + 16] = n.m11(); f[o + 17] = n.m12();
            f[o + 18] = n.m20(); f[o + 19] = n.m21(); f[o + 20] = n.m22();
            mesh[parts] = m;
            tex[parts] = texture;
            color[parts] = argb;
            parts++;
        }

        void animal(int critterId, double ax, double ay, double az, float ayaw, int alod, int asig) {
            if (animals == id.length) {
                int c = animals * 2;
                id = java.util.Arrays.copyOf(id, c);
                x = java.util.Arrays.copyOf(x, c);
                y = java.util.Arrays.copyOf(y, c);
                z = java.util.Arrays.copyOf(z, c);
                yaw = java.util.Arrays.copyOf(yaw, c);
                lod = java.util.Arrays.copyOf(lod, c);
                sig = java.util.Arrays.copyOf(sig, c);
            }
            id[animals] = critterId;
            x[animals] = ax;
            y[animals] = ay;
            z[animals] = az;
            yaw[animals] = ayaw;
            lod[animals] = (byte) alod;
            sig[animals] = asig;
            animals++;
        }
    }

    /**
     * A finished build: the vertices (native memory, freed after the upload), per draw its texture, first vertex and quads (own
     * textures first, then the overlays), or {@code failed}.
     */
    private record Result(Plan plan, @Nullable ByteBuffer vertices, int[] textures, int[] first, int[] quads, boolean failed) {
        void free() {
            if (vertices != null) MemoryUtil.memFree(vertices);
        }
    }

    /**
     * Writes quads in a given vertex format straight into native memory (worker thread): position, colour, texture, overlay, light
     * and normal as {@code BufferBuilder} writes them; in Iris' extended entity format also its ids, the quad's mid texture
     * coordinate and its tangent (as Iris' own buffer builder adds them). Elements it does not know stay zero.
     */
    static final class Writer {
        private final int stride, pos, color, uv0, uv1, uv2, normal, ids, midTex, tangent;
        private final int overlay, light;
        private final short id0, id1, id2;
        private long at;
        private int corner, qcolor;
        private final float[] q = new float[4 * 5];
        private float qnx, qny, qnz;

        Writer(ByteBuffer buf, VertexFormat f, int overlay, int light, @Nullable short[] idValues) {
            at = MemoryUtil.memAddress(buf);
            stride = f.getVertexSize();
            pos = off(f, VertexFormatElement.POSITION);
            color = off(f, VertexFormatElement.COLOR);
            uv0 = off(f, VertexFormatElement.UV0);
            uv1 = off(f, VertexFormatElement.UV1);
            uv2 = off(f, VertexFormatElement.UV2);
            normal = off(f, VertexFormatElement.NORMAL);
            ids = off(f, IrisCompat.entityIdElement());
            midTex = off(f, IrisCompat.midTextureElement());
            tangent = off(f, IrisCompat.tangentElement());
            this.overlay = overlay;
            this.light = light;
            id0 = idValues == null ? -1 : idValues[0];
            id1 = idValues == null ? -1 : idValues[1];
            id2 = idValues == null ? -1 : idValues[2];
        }

        private static int off(VertexFormat f, @Nullable Object el) {
            return el instanceof VertexFormatElement e && f.contains(e) ? f.getOffset(e) : -1;
        }

        /** One corner of the current quad (normal and tint: those of its first corner; the quad is written with its fourth corner). */
        void vertex(float x, float y, float z, float u, float v, float nx, float ny, float nz, int argb) {
            int c = corner * 5;
            q[c] = x;
            q[c + 1] = y;
            q[c + 2] = z;
            q[c + 3] = u;
            q[c + 4] = v;
            if (corner == 0) {
                qnx = nx;
                qny = ny;
                qnz = nz;
                qcolor = argb;
            }
            if (++corner == 4) {
                corner = 0;
                quad();
            }
        }

        private void quad() {
            int abgr = qcolor & 0xFF00FF00 | (qcolor >> 16 & 0xFF) | (qcolor & 0xFF) << 16;
            byte bx = norm(qnx), by = norm(qny), bz = norm(qnz);
            float mu = (q[3] + q[8] + q[13] + q[18]) * 0.25F, mv = (q[4] + q[9] + q[14] + q[19]) * 0.25F;
            int tan = tangent >= 0 ? tangent() : 0;
            for (int k = 0; k < 4; k++) {
                long p = at;
                int c = k * 5;
                if (pos >= 0) {
                    MemoryUtil.memPutFloat(p + pos, q[c]);
                    MemoryUtil.memPutFloat(p + pos + 4, q[c + 1]);
                    MemoryUtil.memPutFloat(p + pos + 8, q[c + 2]);
                }
                if (color >= 0) MemoryUtil.memPutInt(p + color, abgr);
                if (uv0 >= 0) {
                    MemoryUtil.memPutFloat(p + uv0, q[c + 3]);
                    MemoryUtil.memPutFloat(p + uv0 + 4, q[c + 4]);
                }
                if (uv1 >= 0) {
                    MemoryUtil.memPutShort(p + uv1, (short) (overlay & 0xFFFF));
                    MemoryUtil.memPutShort(p + uv1 + 2, (short) (overlay >> 16 & 0xFFFF));
                }
                if (uv2 >= 0) {
                    MemoryUtil.memPutShort(p + uv2, (short) (light & 0xFFFF));
                    MemoryUtil.memPutShort(p + uv2 + 2, (short) (light >> 16 & 0xFFFF));
                }
                if (normal >= 0) {
                    MemoryUtil.memPutByte(p + normal, bx);
                    MemoryUtil.memPutByte(p + normal + 1, by);
                    MemoryUtil.memPutByte(p + normal + 2, bz);
                }
                if (ids >= 0) {
                    MemoryUtil.memPutShort(p + ids, id0);
                    MemoryUtil.memPutShort(p + ids + 2, id1);
                    MemoryUtil.memPutShort(p + ids + 4, id2);
                }
                if (midTex >= 0) {
                    MemoryUtil.memPutFloat(p + midTex, mu);
                    MemoryUtil.memPutFloat(p + midTex + 4, mv);
                }
                if (tangent >= 0) MemoryUtil.memPutInt(p + tangent, tan);
                at += stride;
            }
        }

        private static byte norm(float f) {
            return (byte) ((int) (Math.max(-1F, Math.min(1F, f)) * 127.0F) & 0xFF);
        }

        /** The tangent of the quad from its first three corners and their texture coordinates, as four signed bytes (w: handedness). */
        private int tangent() {
            float e1x = q[5] - q[0], e1y = q[6] - q[1], e1z = q[7] - q[2];
            float e2x = q[10] - q[0], e2y = q[11] - q[1], e2z = q[12] - q[2];
            float du1 = q[8] - q[3], dv1 = q[9] - q[4], du2 = q[13] - q[3], dv2 = q[14] - q[4];
            float det = du1 * dv2 - du2 * dv1;
            float f = Math.abs(det) < 1e-12F ? 1F : 1F / det;
            float tx = f * (dv2 * e1x - dv1 * e2x), ty = f * (dv2 * e1y - dv1 * e2y), tz = f * (dv2 * e1z - dv1 * e2z);
            float bx = f * (-du2 * e1x + du1 * e2x), by = f * (-du2 * e1y + du1 * e2y), bz = f * (-du2 * e1z + du1 * e2z);
            float len = (float) Math.sqrt(tx * tx + ty * ty + tz * tz);
            if (len < 1e-12F) {
                tx = 1F;
                ty = tz = 0F;
            } else {
                tx /= len;
                ty /= len;
                tz /= len;
            }
            float cx = qny * tz - qnz * ty, cy = qnz * tx - qnx * tz, cz = qnx * ty - qny * tx;
            float w = cx * bx + cy * by + cz * bz < 0F ? -1F : 1F;
            return (norm(tx) & 0xFF) | (norm(ty) & 0xFF) << 8 | (norm(tz) & 0xFF) << 16 | (norm(w) & 0xFF) << 24;
        }
    }

    /** Worker: writes the plan's quads into one buffer, the parts sorted by texture (own textures first, then the overlays). */
    private static Result build(Plan p) {
        long t0 = System.nanoTime();
        ByteBuffer buf = null;
        try {
            VertexFormat format = p.format;
            if (format == null) throw new IllegalStateException("no vertex format");
            int keys = 0;
            for (int i = 0; i < p.parts; i++) keys = Math.max(keys, p.tex[i] + 1);
            int[] quadsByKey = new int[keys];
            for (int i = 0; i < p.parts; i++) quadsByKey[p.tex[i]] += p.mesh[i].quadCount();
            // the draw order: own textures first, then the overlays drawn over them (the same vertices: the depth test lets them through)
            int[] order = new int[keys];
            int n = 0;
            for (int k = 0; k < keys; k++) if (quadsByKey[k] > 0 && !overlay(k)) order[n++] = k;
            for (int k = 0; k < keys; k++) if (quadsByKey[k] > 0 && overlay(k)) order[n++] = k;
            int total = 0;
            for (int k : quadsByKey) total += k;
            int[] textures = new int[n], first = new int[n], quads = new int[n];
            if (total == 0) return new Result(p, null, textures, first, quads, false);
            buf = MemoryUtil.memAlloc(total * 4 * format.getVertexSize());
            Writer w = new Writer(buf, format, net.minecraft.client.renderer.texture.OverlayTexture.NO_OVERLAY, p.light, p.pack ? p.ids : null);
            int vertices = 0;
            for (int j = 0; j < n; j++) {
                int key = order[j];
                textures[j] = key;
                first[j] = vertices;
                quads[j] = quadsByKey[key];
                // every quad without face culling: the graphics card's culling by winding left out faces of some bodies the camera
                // sees (the bee shrimp's in the M80.9 compare), and with a shader pack every extra draw sets up the pack's program
                for (int i = 0; i < p.parts; i++) if (p.tex[i] == key) vertices += p.mesh[i].emit(p.mat, i * MAT, p.color[i], w);
            }
            verticesTotal += vertices;
            workerNanosTotal += System.nanoTime() - t0;
            return new Result(p, buf, textures, first, quads, false);
        } catch (Throwable t) {
            org.overengineer.bettacraft.debug.LogArea.RENDER.warnThrottled("critter_mesh_build", "Critter mesh not built ({}): the critters are drawn one by one", t.toString());
            if (buf != null) MemoryUtil.memFree(buf);
            return new Result(p, null, new int[0], new int[0], new int[0], true);
        }
    }

    // ------------------------------------------------------------------ one tank

    /** The mesh of one tank: its buffer, what it was built from, the build in flight. */
    static final class Batch {
        @Nullable
        private GpuBuffer buffer;
        private int[] textures = new int[0], first = new int[0], quads = new int[0];
        /** The vertex format the uploaded mesh was written in (drawn only while the pipeline has it). */
        @Nullable
        private VertexFormat format;
        /** Whether a mesh is uploaded, and the shader state and light it was built for. */
        boolean has;
        boolean pack;
        int light;
        private final Int2IntOpenHashMap slots = new Int2IntOpenHashMap();
        private Plan built;
        private volatile Result done;
        private boolean inFlight;
        private long lastSubmit, lastUsed;
        /** A build failed: drawn one by one until the next resource reload. */
        boolean broken;

        Batch() {
            slots.defaultReturnValue(-1);
        }

        /** Whether the uploaded mesh can be drawn now (built for the shader state and the vertex format in use). */
        boolean usable(boolean packNow) {
            return has && pack == packNow && (format == null || format == pipeline().getVertexFormat());
        }

        /** The animals in the uploaded mesh. */
        int count() {
            return built == null ? 0 : built.animals;
        }

        /** The slot of an animal in the uploaded mesh, -1: not in it. */
        int slot(int critterId) {
            return slots.get(critterId);
        }

        /**
         * Whether the animal in {@code slot} has visibly moved since the build: its position by more than {@code eps} blocks (a quarter
         * of a pixel at its distance), its heading by more than two degrees, or its level of detail or look changed.
         */
        boolean stale(int slot, double x, double y, double z, float yaw, int lod, int sig, double eps) {
            Plan b = built;
            if (b.lod[slot] != lod || b.sig[slot] != sig) return true;
            double dx = x - b.x[slot], dy = y - b.y[slot], dz = z - b.z[slot];
            if (dx * dx + dy * dy + dz * dz > eps * eps) return true;
            return Math.abs(net.minecraft.util.Mth.wrapDegrees(yaw - b.yaw[slot])) > 2F;
        }

        /** Where the animal in {@code slot} is in the uploaded mesh (world coordinates). */
        double builtX(int slot) {
            return built.x[slot];
        }

        double builtY(int slot) {
            return built.y[slot];
        }

        double builtZ(int slot) {
            return built.z[slot];
        }

        /** Whether a new build may start now ({@code rate} builds a second at most, one at a time). */
        boolean canSubmit(long now, int rate) {
            return !inFlight && !broken && now - lastSubmit >= 1_000_000_000L / Math.max(1, rate);
        }

        void submit(Plan plan, long now) {
            inFlight = true;
            lastSubmit = now;
            buildsTotal++;
            plan.format = pipeline().getVertexFormat(); // with an Iris pack while the level is drawn: Iris' extended entity format
            try {
                WORKER.execute(() -> done = build(plan));
            } catch (RuntimeException e) {
                inFlight = false;
                broken = true;
            }
        }

        /** Render thread: uploads a finished build (a build for another shader state or format than the one in use now is thrown away). */
        void poll(boolean packNow) {
            Result r = done;
            if (r == null) return;
            done = null;
            inFlight = false;
            long t0 = System.nanoTime();
            try {
                if (r.failed()) {
                    broken = true;
                    close();
                    return;
                }
                if (r.plan().pack != packNow || r.plan().format != pipeline().getVertexFormat()) {
                    discardedTotal++;
                    return;
                }
                ByteBuffer v = r.vertices();
                if (v == null) {
                    closeBuffer();
                } else {
                    long size = v.remaining();
                    if (buffer == null || buffer.isClosed() || buffer.size() < size) {
                        closeBuffer();
                        // room to grow: the next builds of a tank whose animals come and go write into the same buffer
                        long cap = size + size / 4;
                        buffer = RenderSystem.getDevice().createBuffer(() -> "Bettacraft critter mesh", GpuBuffer.USAGE_VERTEX | GpuBuffer.USAGE_COPY_DST, cap);
                    }
                    RenderSystem.getDevice().createCommandEncoder().writeToBuffer(buffer.slice(0, size), v);
                }
                textures = r.textures();
                first = r.first();
                quads = r.quads();
                format = r.plan().format;
                adopt(r.plan());
                uploadsTotal++;
            } finally {
                r.free();
                uploadNanosTotal += System.nanoTime() - t0;
            }
        }

        /** What the uploaded mesh was built from (the animals it shows, their places, its shader state and light). */
        void adopt(Plan p) {
            built = p;
            slots.clear();
            for (int i = 0; i < p.animals; i++) slots.put(p.id[i], i);
            has = true;
            pack = p.pack;
            light = p.light;
        }

        /**
         * Render thread, from the block entity renderer: queues the mesh with the renderer's pose (the controller's corner relative to
         * the camera); it is drawn in the level stage after the block entities ({@link #onRenderStage}).
         */
        void draw(PoseStack pose) {
            if (buffer == null || textures.length == 0) return;
            if (QUEUE.size() >= 512) QUEUE.clear(); // no stage came for a long time (should not happen)
            QUEUE.add(new Queued(this, new Matrix4f(pose.last().pose())));
        }

        private void closeBuffer() {
            if (buffer != null && !buffer.isClosed()) buffer.close();
            buffer = null;
        }

        /** Render thread: gives the buffer back (a build still in flight is freed when it lands, see {@link #sweep}). */
        void close() {
            closeBuffer();
            textures = first = quads = new int[0];
            format = null;
            has = false;
            built = null;
            slots.clear();
        }
    }

    /** A mesh queued for the stage after the block entities with the pose of its tank's renderer. */
    private record Queued(Batch batch, Matrix4f pose) {}

    private static final List<Queued> QUEUE = new ArrayList<>();

    /**
     * The level stage after the block entities (main pass, both loaders): draws the queued meshes in one render pass with the entity
     * cut-out pipeline. Not in Iris' shadow pass (there the critters cast their shadows one by one, {@code render.critterShadows}).
     */
    public static void onRenderStage(org.overengineer.bettacraft.platform.client.RenderLevelStageEvent e) {
        if (e.getStage() != org.overengineer.bettacraft.platform.client.RenderLevelStageEvent.Stage.AFTER_BLOCK_ENTITIES) return;
        if (QUEUE.isEmpty() || IrisCompat.renderingShadowPass()) return;
        long t0 = System.nanoTime();
        List<Queued> list = new ArrayList<>(QUEUE);
        QUEUE.clear();
        drawQueued(list, e.getModelViewMatrix());
        drawNanosTotal += System.nanoTime() - t0;
    }

    private static void drawQueued(List<Queued> list, Matrix4fc view) {
        Minecraft mc = Minecraft.getInstance();
        RenderPipeline pipeline = pipeline();
        VertexFormat format = pipeline.getVertexFormat();
        // every tank once (Fabric draws a block entity drawn off screen twice a frame), its transform written before the pass
        java.util.Set<Batch> seen = java.util.Collections.newSetFromMap(new IdentityHashMap<>());
        List<Batch> batches = new ArrayList<>();
        List<GpuBufferSlice> transforms = new ArrayList<>();
        int maxQuads = 0;
        for (Queued q : list) {
            Batch b = q.batch();
            if (b.buffer == null || b.buffer.isClosed() || b.format != format || !seen.add(b)) continue;
            Matrix4f mv = new Matrix4f(view).mul(q.pose());
            transforms.add(RenderSystem.getDynamicUniforms().writeTransform(mv, new org.joml.Vector4f(1F, 1F, 1F, 1F), new org.joml.Vector3f(), new Matrix4f()));
            batches.add(b);
            for (int n : b.quads) maxQuads = Math.max(maxQuads, n);
        }
        if (batches.isEmpty()) return;
        RenderSystem.AutoStorageIndexBuffer seq = RenderSystem.getSequentialBuffer(VertexFormat.Mode.QUADS);
        GpuBuffer indices = seq.getBuffer(maxQuads * 6);
        // the textures are looked up before the pass: a texture used for the first time is loaded and uploaded, which no open pass allows
        var textures = mc.getTextureManager();
        List<Object[]> views = new ArrayList<>();
        for (Batch b : batches) {
            Object[] v = new Object[b.textures.length * 2];
            for (int j = 0; j < b.textures.length; j++) {
                var tex = textures.getTexture(TEXTURES.get(b.textures[j]));
                v[j * 2] = tex.getTextureView();
                v[j * 2 + 1] = tex.getSampler();
            }
            views.add(v);
        }
        var target = mc.getMainRenderTarget();
        var color = RenderSystem.outputColorTextureOverride != null ? RenderSystem.outputColorTextureOverride : target.getColorTextureView();
        var depth = target.useDepth ? RenderSystem.outputDepthTextureOverride != null ? RenderSystem.outputDepthTextureOverride : target.getDepthTextureView() : null;
        var linear = RenderSystem.getSamplerCache().getClampToEdge(com.mojang.blaze3d.textures.FilterMode.LINEAR);
        Runnable phase = IrisCompat.beginBlockEntities();
        try (com.mojang.blaze3d.systems.RenderPass pass = RenderSystem.getDevice().createCommandEncoder().createRenderPass(
                () -> "Bettacraft critter meshes", color, java.util.OptionalInt.empty(), depth, java.util.OptionalDouble.empty())) {
            pass.setPipeline(pipeline);
            RenderSystem.bindDefaultUniforms(pass);
            pass.bindTexture("Sampler1", mc.gameRenderer.overlayTexture().getTextureView(), linear);
            pass.bindTexture("Sampler2", mc.gameRenderer.lightTexture().getTextureView(), linear);
            pass.setIndexBuffer(indices, seq.type());
            for (int i = 0; i < batches.size(); i++) {
                Batch b = batches.get(i);
                pass.setUniform("DynamicTransforms", transforms.get(i));
                pass.setVertexBuffer(0, b.buffer);
                for (int j = 0; j < b.textures.length; j++) {
                    Object[] v = views.get(i);
                    pass.bindTexture("Sampler0", (com.mojang.blaze3d.textures.GpuTextureView) v[j * 2], (com.mojang.blaze3d.textures.GpuSampler) v[j * 2 + 1]);
                    pass.drawIndexed(b.first[j], 0, b.quads[j] * 6, 1);
                    meshDrawsTotal++;
                }
            }
        } finally {
            if (phase != null) phase.run();
        }
    }

    /** The mesh of a tank (render thread); also gives back the meshes of tanks not drawn for a while. */
    static Batch batch(TankBlockEntity be) {
        long now = System.nanoTime();
        if (now - lastSweep > 2_000_000_000L) sweep(now, false);
        Batch b = BATCHES.computeIfAbsent(be, k -> new Batch());
        b.lastUsed = now;
        return b;
    }

    /** Gives back the mesh of a tank that is drawn one by one now (render thread). */
    static void release(TankBlockEntity be) {
        Batch b = BATCHES.remove(be);
        if (b != null) drop(b);
    }

    private static void drop(Batch b) {
        b.close();
        Result r = b.done;
        b.done = null;
        if (r != null) r.free();
        // a build still on the worker lands in a batch nobody polls: freed by the next sweep once it is there
        else if (b.inFlight) PENDING.add(b);
    }

    private static final List<Batch> PENDING = new ArrayList<>();

    private static void sweep(long now, boolean all) {
        lastSweep = now;
        for (Iterator<Map.Entry<TankBlockEntity, Batch>> it = BATCHES.entrySet().iterator(); it.hasNext(); ) {
            var e = it.next();
            if (all || e.getKey().isRemoved() || now - e.getValue().lastUsed > 5_000_000_000L) {
                drop(e.getValue());
                it.remove();
            }
        }
        for (Iterator<Batch> it = PENDING.iterator(); it.hasNext(); ) {
            Batch b = it.next();
            Result r = b.done;
            if (r != null) {
                b.done = null;
                r.free();
                it.remove();
            }
        }
    }

    /** Logout and resource reload (render thread): every mesh is given back (the baked models they point to change on a reload). */
    public static void releaseAll() {
        sweep(System.nanoTime(), true);
        QUEUE.clear();
    }

    // ------------------------------------------------------------------ smoke (M80.9 frames)

    /** Smoke: per frame the largest step of an animal on screen and the largest lag of a meshed one behind where it is. */
    public static volatile boolean trackForTest;
    /** Smoke: the last animal shown more than 4 px from where it is. */
    public static volatile String worstLagForTest = "";
    private static final it.unimi.dsi.fastutil.floats.FloatArrayList STEPS = new it.unimi.dsi.fastutil.floats.FloatArrayList(),
            LAGS = new it.unimi.dsi.fastutil.floats.FloatArrayList(), TRUE_STEPS = new it.unimi.dsi.fastutil.floats.FloatArrayList();
    private static final it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap<double[]> LAST = new it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap<>();
    private static long trackFrame = -1;
    private static float frameStep, frameLag, frameTrue;
    /** Pixels per radian of a 1080p screen at a field of view of 70 degrees. */
    private static final double PX = 1080 / (2 * Math.tan(Math.toRadians(35)));

    public static void trackReset() {
        STEPS.clear();
        LAGS.clear();
        TRUE_STEPS.clear();
        LAST.clear();
        trackFrame = -1;
    }

    public static float[] stepsForTest() {
        return STEPS.toFloatArray();
    }

    /** Per frame the largest step of an animal where it really is (the server's moves; the reference for {@link #stepsForTest}). */
    public static float[] trueStepsForTest() {
        return TRUE_STEPS.toFloatArray();
    }

    public static float[] lagsForTest() {
        return LAGS.toFloatArray();
    }

    /** One animal of a frame: where it is shown ({@code sx..}), where it is ({@code x..}), whether the mesh shows it. */
    static void track(Object tank, int id, double sx, double sy, double sz, double x, double y, double z, boolean meshed, net.minecraft.world.phys.Vec3 cam) {
        long frame = BlockEntityCull.levelFrames;
        if (frame != trackFrame) {
            if (trackFrame >= 0) {
                STEPS.add(frameStep);
                LAGS.add(frameLag);
                TRUE_STEPS.add(frameTrue);
            }
            trackFrame = frame;
            frameStep = frameLag = frameTrue = 0;
        }
        double d = Math.max(0.5, Math.sqrt(cam.distanceToSqr(sx, sy, sz)));
        long key = (long) System.identityHashCode(tank) << 32 | (id & 0xFFFFFFFFL);
        double[] last = LAST.get(key);
        if (last != null) {
            double dx = sx - last[0], dy = sy - last[1], dz = sz - last[2];
            frameStep = Math.max(frameStep, (float) (Math.sqrt(dx * dx + dy * dy + dz * dz) / d * PX));
            dx = x - last[3];
            dy = y - last[4];
            dz = z - last[5];
            frameTrue = Math.max(frameTrue, (float) (Math.sqrt(dx * dx + dy * dy + dz * dz) / d * PX));
        } else {
            LAST.put(key, last = new double[6]);
        }
        last[0] = sx;
        last[1] = sy;
        last[2] = sz;
        last[3] = x;
        last[4] = y;
        last[5] = z;
        if (meshed) {
            double dx = sx - x, dy = sy - y, dz = sz - z;
            float lag = (float) (Math.sqrt(dx * dx + dy * dy + dz * dz) / d * PX);
            if (lag > frameLag && lag > 4) worstLagForTest = "animal " + id + " of " + tank + " shown at " + sx + " " + sy + " " + sz + ", is at " + x + " " + y + " " + z;
            frameLag = Math.max(frameLag, lag);
        }
    }

    /** Bench: the tanks with a mesh and the vertices of their buffers. */
    public static int batches() {
        return BATCHES.size();
    }
}
