package org.overengineer.bettacraft.client.render;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.ByteBufferBuilder;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.MeshData;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexBuffer;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.blaze3d.vertex.VertexFormat;
import it.unimi.dsi.fastutil.ints.Int2IntOpenHashMap;
import it.unimi.dsi.fastutil.ints.Int2ObjectOpenHashMap;
import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import javax.annotation.Nullable;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.RenderStateShard;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.ShaderInstance;
import net.minecraft.resources.ResourceLocation;
import org.joml.Matrix3f;
import org.joml.Matrix4f;
import org.overengineer.bettacraft.client.interior.IrisCompat;
import org.overengineer.bettacraft.tank.TankBlockEntity;

/**
 * M80.9: the critters of a tank beyond {@code render.critterDetailDistance} as one mesh on the graphics card ({@code render.critterMesh}).
 * <p>
 * Every frame {@link CritterRenderer} compares the animals with the mesh of their tank: an animal that has visibly moved (its position
 * by more than a quarter of a pixel at its distance, its heading by more than two degrees), changed its look or its level of detail, a
 * new or a gone animal, another light or another shader state make the mesh stale. A stale mesh is rebuilt at most
 * {@code render.critterMeshRate} times a second: the render thread only works out the matrices of the animals' parts (a plan), a
 * worker thread writes the vertices (the expensive part, about 1 ms for 140 animals in the frame before M80.9), the render thread
 * uploads the finished buffers. Until then the old mesh stays on screen; an animal it does not hold is drawn one by one as before
 * (and the near ones always, with their walking legs). A tank at rest costs a handful of draws per frame.
 * <p>
 * The buffers are drawn at once from the tank's block entity renderer, one draw per texture and face culling, in tank coordinates.
 * Without a shader pack in the block format with the cut-out terrain shader (the translation goes into its ChunkOffset, so the fog
 * sees the real distance as in {@code MiniatureRenderer.FogSafe}; the entity shader's two lights are baked into the colour, its
 * light map read at the texel centres), with a shader pack (Iris) in the entity format with vanilla's entity cut-out render types,
 * which Iris maps to the block entity program of the pack, as the critters were drawn before: the pack lights them. Iris writes the
 * ids of what it is drawing into every vertex of its extended format; a worker would catch those of any entity drawn at the moment,
 * so the ids of the tank, taken on the render thread, are written in after the build ({@link IrisCompat#patchEntityIds}).
 * The mesh holds every face, also the back faces of the closed boxes the frame before M80.9 left out on the CPU (the graphics card
 * hides them behind the front faces; face culling by winding lost faces of some bodies, and every extra draw costs more with a pack).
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

    // ------------------------------------------------------------------ textures (render thread)

    private static final List<ResourceLocation> TEXTURES = new ArrayList<>();
    private static final List<Boolean> OVERLAY = new ArrayList<>();
    private static final Map<ResourceLocation, Integer> TEXTURE_INDEX = new java.util.HashMap<>();
    private static final Int2ObjectOpenHashMap<RenderType> TYPES = new Int2ObjectOpenHashMap<>();

    /** The index of a texture (its own texture of a body plan, or {@code overlay}: bands, dots, lines drawn over it). */
    static int texture(ResourceLocation tex, boolean overlay) {
        Integer i = TEXTURE_INDEX.get(tex);
        if (i != null) return i;
        int n = TEXTURES.size();
        TEXTURES.add(tex);
        OVERLAY.add(overlay);
        TEXTURE_INDEX.put(tex, n);
        return n;
    }

    /** The render type of a buffer key (texture index * 2; + 1 would be with face culling, not used): see the class comment. */
    private static RenderType type(int key, boolean pack) {
        int k = key * 2 + (pack ? 1 : 0);
        RenderType rt = TYPES.get(k);
        if (rt != null) return rt;
        ResourceLocation tex = TEXTURES.get(key >> 1);
        boolean cull = (key & 1) != 0;
        if (pack) {
            rt = cull ? RenderType.entityCutout(tex) : RenderType.entityCutoutNoCull(tex);
        } else {
            rt = RenderType.create("bettacraft_critter_mesh" + (cull ? "" : "_no_cull"), DefaultVertexFormat.BLOCK, VertexFormat.Mode.QUADS, 256, false, false,
                    RenderType.CompositeState.builder()
                            .setShaderState(RenderStateShard.RENDERTYPE_CUTOUT_SHADER)
                            .setTextureState(new RenderStateShard.TextureStateShard(tex, false, false))
                            .setLightmapState(RenderStateShard.LIGHTMAP)
                            .setCullState(cull ? RenderStateShard.CULL : RenderStateShard.NO_CULL)
                            .createCompositeState(false));
        }
        TYPES.put(k, rt);
        return rt;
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

    /** A finished build: the buffers by key, their memory, or {@code failed}. */
    private record Result(Plan plan, Map<Integer, MeshData> data, List<ByteBufferBuilder> memory, boolean failed) {
        void free() {
            for (MeshData d : data.values()) d.close();
            for (ByteBufferBuilder b : memory) b.close();
        }
    }

    /** The two lights of the entity shader in a level ({@code Lighting.setupLevel}, in the Nether {@code setupNetherLevel}). */
    private static final float[] LIGHTS = lights(0.2F, 1.0F, -0.7F, -0.2F, 1.0F, 0.7F), NETHER_LIGHTS = lights(0.2F, 1.0F, -0.7F, -0.2F, -1.0F, 0.7F);

    private static float[] lights(float ax, float ay, float az, float bx, float by, float bz) {
        org.joml.Vector3f a = new org.joml.Vector3f(ax, ay, az).normalize(), b = new org.joml.Vector3f(bx, by, bz).normalize();
        return new float[] {a.x, a.y, a.z, b.x, b.y, b.z};
    }

    /** Worker: writes the plan's quads into one buffer per texture and face culling. */
    private static Result build(Plan p) {
        long t0 = System.nanoTime();
        Map<Integer, BufferBuilder> builders = new java.util.HashMap<>();
        List<ByteBufferBuilder> memory = new ArrayList<>();
        Map<Integer, MeshData> data = new java.util.HashMap<>();
        VertexFormat format = p.pack ? DefaultVertexFormat.NEW_ENTITY : DefaultVertexFormat.BLOCK;
        try {
            // without a pack: the light map of the terrain shader is read between texels (bilinear), the entity shader's at them
            int light = p.pack ? p.light : p.light + 0x00080008;
            float[] lights = p.pack ? null : p.nether ? NETHER_LIGHTS : LIGHTS;
            int vertices = 0;
            for (int i = 0; i < p.parts; i++) {
                int key = p.tex[i] * 2;
                CritterMesh m = p.mesh[i];
                // every quad without face culling: the graphics card's culling by winding left out faces of some bodies the camera sees
                // (the bee shrimp's in the M80.9 compare), and with a shader pack every extra draw sets up the pack's program
                BufferBuilder b = builder(builders, memory, key, format);
                vertices += m.emit(p.mat, i * MAT, p.color[i], light, lights, b, b);
            }
            for (var e : builders.entrySet()) {
                MeshData d = e.getValue().build();
                if (d == null) continue;
                if (p.pack) IrisCompat.patchEntityIds(d.drawState().format(), d.vertexBuffer(), p.ids);
                data.put(e.getKey(), d);
            }
            verticesTotal += vertices;
            workerNanosTotal += System.nanoTime() - t0;
            return new Result(p, data, memory, false);
        } catch (Throwable t) {
            org.overengineer.bettacraft.debug.LogArea.RENDER.warnThrottled("critter_mesh_build", "Critter mesh not built ({}): the critters are drawn one by one", t.toString());
            Result r = new Result(p, data, memory, true);
            r.free();
            return new Result(p, Map.of(), List.of(), true);
        }
    }

    private static BufferBuilder builder(Map<Integer, BufferBuilder> builders, List<ByteBufferBuilder> memory, int key, VertexFormat format) {
        BufferBuilder b = builders.get(key);
        if (b == null) {
            ByteBufferBuilder mem = new ByteBufferBuilder(1 << 14);
            memory.add(mem);
            b = new BufferBuilder(mem, VertexFormat.Mode.QUADS, format);
            builders.put(key, b);
        }
        return b;
    }

    // ------------------------------------------------------------------ one tank

    /** The mesh of one tank: its buffers, what it was built from, the build in flight. */
    static final class Batch {
        private final Int2ObjectOpenHashMap<VertexBuffer> buffers = new Int2ObjectOpenHashMap<>();
        private int[] order = new int[0];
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

        /** Whether the uploaded mesh can be drawn now (built for the shader state in use). */
        boolean usable(boolean packNow) {
            return has && pack == packNow;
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
            try {
                WORKER.execute(() -> done = build(plan));
            } catch (RuntimeException e) {
                inFlight = false;
                broken = true;
            }
        }

        /** Render thread: uploads a finished build (a build for another shader state than the one in use now is thrown away). */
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
                if (r.plan().pack != packNow) {
                    discardedTotal++;
                    return;
                }
                for (Iterator<Int2ObjectOpenHashMap.Entry<VertexBuffer>> it = buffers.int2ObjectEntrySet().iterator(); it.hasNext(); ) {
                    var e = it.next();
                    if (!r.data().containsKey(e.getIntKey())) {
                        e.getValue().close();
                        it.remove();
                    }
                }
                for (var e : r.data().entrySet()) {
                    VertexBuffer vb = buffers.get((int) e.getKey());
                    if (vb == null) {
                        vb = new VertexBuffer(VertexBuffer.Usage.DYNAMIC);
                        buffers.put((int) e.getKey(), vb);
                    }
                    vb.bind();
                    vb.upload(e.getValue()); // closes the mesh data
                }
                VertexBuffer.unbind();
                r.data().clear();
                // own textures first, then the overlays drawn over them (the same vertices: the depth test lets them through)
                int[] keys = buffers.keySet().toIntArray();
                java.util.Arrays.sort(keys);
                int[] ord = new int[keys.length];
                int n = 0;
                for (int k : keys) if (!OVERLAY.get(k >> 1)) ord[n++] = k;
                for (int k : keys) if (OVERLAY.get(k >> 1)) ord[n++] = k;
                order = ord;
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

        /** Render thread: draws the mesh at the pose of the block entity renderer (the controller's corner relative to the camera). */
        void draw(PoseStack pose) {
            if (order.length == 0) return;
            long t0 = System.nanoTime();
            Matrix4f p = pose.last().pose();
            Matrix4f view = RenderSystem.getModelViewMatrix(), proj = RenderSystem.getProjectionMatrix();
            Matrix4f full = new Matrix4f(view).mul(p);
            // a plain translation (every tank but a travelling one, which is drawn one by one anyway) goes into ChunkOffset
            boolean translation = Math.abs(p.m00() - 1F) < 1e-6F && Math.abs(p.m11() - 1F) < 1e-6F && Math.abs(p.m22() - 1F) < 1e-6F
                    && Math.abs(p.m01()) < 1e-6F && Math.abs(p.m02()) < 1e-6F && Math.abs(p.m10()) < 1e-6F && Math.abs(p.m12()) < 1e-6F
                    && Math.abs(p.m20()) < 1e-6F && Math.abs(p.m21()) < 1e-6F;
            var window = Minecraft.getInstance().getWindow();
            for (int key : order) {
                VertexBuffer vb = buffers.get(key);
                if (vb == null) continue;
                RenderType rt = type(key, pack);
                rt.setupRenderState();
                ShaderInstance shader = RenderSystem.getShader();
                if (shader != null) {
                    boolean offset = !pack && translation && shader.CHUNK_OFFSET != null;
                    shader.setDefaultUniforms(VertexFormat.Mode.QUADS, offset ? view : full, proj, window);
                    if (shader.CHUNK_OFFSET != null) shader.CHUNK_OFFSET.set(offset ? p.m30() : 0F, offset ? p.m31() : 0F, offset ? p.m32() : 0F);
                    shader.apply();
                    vb.bind();
                    vb.draw();
                    shader.clear();
                    meshDrawsTotal++;
                }
                rt.clearRenderState();
            }
            VertexBuffer.unbind();
            drawNanosTotal += System.nanoTime() - t0;
        }

        /** Render thread: gives the buffers back (a build still in flight is freed when it lands, see {@link #sweep}). */
        void close() {
            for (VertexBuffer vb : buffers.values()) vb.close();
            buffers.clear();
            order = new int[0];
            has = false;
            built = null;
            slots.clear();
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
        TYPES.clear();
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
