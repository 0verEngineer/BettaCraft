package org.overengineer.bettacraft.client.interior;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.ByteBufferBuilder;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.MeshData;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexBuffer;
import com.mojang.blaze3d.vertex.VertexFormat;
import it.unimi.dsi.fastutil.longs.Long2IntOpenHashMap;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.longs.LongArrayList;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicInteger;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.ShaderInstance;
import net.minecraft.client.renderer.block.BlockRenderDispatcher;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.overengineer.bettacraft.platform.client.RenderLevelStageEvent;
import org.joml.Matrix4f;
import org.lwjgl.opengl.GL11;
import org.overengineer.bettacraft.config.ClientConfig;
import org.overengineer.bettacraft.config.ServerConfig;
import org.overengineer.bettacraft.tank.TankBlockEntity;
import org.overengineer.bettacraft.tank.TankData;
import org.overengineer.bettacraft.tank.interior.InteriorRegion;
import org.overengineer.bettacraft.tank.interior.InteriorSnapshot;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Renders tank interiors as miniatures (PLAN 7.4).
 * <ul>
 *     <li>Meshes are built per cell (2x2x2 sections = 32^3 interior blocks) on worker threads with the
 *     {@link BlockRenderDispatcher} (face culling), like vanilla's section compiler. Only the upload to the GPU happens
 *     on the render thread, within a time budget per frame (M3; M0 built the whole region on the render thread).</li>
 *     <li>A delta from the server rebuilds only the touched cells (and neighbours for culling).</li>
 *     <li>At most {@code interior.maxRenderedBlocks} blocks per tank are meshed (cells in y/z/x order).</li>
 *     <li>Solid and cutout layers are drawn at {@code AFTER_BLOCK_ENTITIES}; the translucent layer at
 *     {@code AFTER_TRANSLUCENT_BLOCKS}, skipped during the Iris shadow pass (Iris analysis, M3). Meshes are rebuilt
 *     when an Iris shader pack is switched on or off, because Iris extends the vertex format while a pack is active.</li>
 *     <li>The floor substrate is drawn as a flattened layer just below the interior's floor.</li>
 *     <li>Internal filters get a water jet at their outlet ({@link MiniatureJets}, M4), drawn with the opaque pass
 *     (before the tank water, so it shows through the water) and skipped in the Iris shadow pass.</li>
 *     <li>M70: the leaves of the mesh plants are part of the cells too (static GPU buffers at rest, {@link MiniaturePlants});
 *     the stage of every tank's plants (sway, static, voxel; {@link PlantStages}) and the VRAM budget of the static leaves
 *     are decided once per frame, nearest tanks first ({@link #prepare}). A tank whose sections the world renderer did not
 *     draw is left out ({@link MiniatureOcclusion}). M77: the plants sway in their static buffers ({@link SwayPatch}), no
 *     vertex budget.</li>
 * </ul>
 */
public final class MiniatureRenderer {
    static final Logger LOGGER = LoggerFactory.getLogger("bettacraft/miniature");
    private static final List<RenderType> OPAQUE = List.of(RenderType.solid(), RenderType.cutoutMipped(), RenderType.cutout());
    /** M79.8: the index of each {@link #OPAQUE} layer (for {@link MiniatureMesh#shadowQuads}). */
    private static final it.unimi.dsi.fastutil.objects.Reference2IntOpenHashMap<RenderType> SHADOW_LAYER = new it.unimi.dsi.fastutil.objects.Reference2IntOpenHashMap<>();

    static {
        for (int i = 0; i < OPAQUE.size(); i++) SHADOW_LAYER.put(OPAQUE.get(i), i);
    }

    /**
     * M79.8, worker thread: splits what a block writes into a cell's opaque layer before its floor. The quads that face up are
     * held back and written after the others ({@link #flush}), so the buffer starts with the quads the shadow pass draws
     * ({@link #vertices} of them). Under a light from above a ray that passes through a closed solid leaves it through a side
     * or a bottom face, never a top face: the top faces add nothing to the shadow map (they are about half of the quads).
     * Takes both ways the block renderers write a vertex (the bulk call, and position, colour, uv, overlay, light and normal
     * one by one) and writes every vertex on unchanged.
     */
    private static final class ShadowSplit implements com.mojang.blaze3d.vertex.VertexConsumer {
        private com.mojang.blaze3d.vertex.VertexConsumer to;
        /** Vertices written straight through (side and bottom faces): the shadow part of the buffer. */
        int vertices;
        // the quad being collected: per vertex x, y, z, u, v, nx, ny, nz and colour, overlay, light
        private final float[] qf = new float[32];
        private final int[] qi = new int[12];
        private int n;
        private boolean open;
        private final it.unimi.dsi.fastutil.floats.FloatArrayList upF = new it.unimi.dsi.fastutil.floats.FloatArrayList();
        private final it.unimi.dsi.fastutil.ints.IntArrayList upI = new it.unimi.dsi.fastutil.ints.IntArrayList();

        ShadowSplit to(com.mojang.blaze3d.vertex.VertexConsumer to) {
            this.to = to;
            return this;
        }

        @Override
        public com.mojang.blaze3d.vertex.VertexConsumer addVertex(float x, float y, float z) {
            close();
            open = true;
            int f = n * 8, i = n * 3;
            qf[f] = x;
            qf[f + 1] = y;
            qf[f + 2] = z;
            qf[f + 3] = qf[f + 4] = qf[f + 5] = qf[f + 6] = qf[f + 7] = 0F;
            qi[i] = -1;
            qi[i + 1] = qi[i + 2] = 0;
            return this;
        }

        @Override
        public void addVertex(float x, float y, float z, int color, float u, float v, int overlay, int light, float nx, float ny, float nz) {
            close();
            int f = n * 8, i = n * 3;
            qf[f] = x;
            qf[f + 1] = y;
            qf[f + 2] = z;
            qf[f + 3] = u;
            qf[f + 4] = v;
            qf[f + 5] = nx;
            qf[f + 6] = ny;
            qf[f + 7] = nz;
            qi[i] = color;
            qi[i + 1] = overlay;
            qi[i + 2] = light;
            if (++n == 4) quad();
        }

        @Override
        public com.mojang.blaze3d.vertex.VertexConsumer setColor(int r, int g, int b, int a) {
            if (open) qi[n * 3] = net.minecraft.util.FastColor.ARGB32.color(a, r, g, b);
            return this;
        }

        @Override
        public com.mojang.blaze3d.vertex.VertexConsumer setUv(float u, float v) {
            if (open) {
                qf[n * 8 + 3] = u;
                qf[n * 8 + 4] = v;
            }
            return this;
        }

        @Override
        public com.mojang.blaze3d.vertex.VertexConsumer setUv1(int u, int v) {
            if (open) qi[n * 3 + 1] = (u & 0xFFFF) | v << 16;
            return this;
        }

        @Override
        public com.mojang.blaze3d.vertex.VertexConsumer setUv2(int u, int v) {
            if (open) qi[n * 3 + 2] = (u & 0xFFFF) | v << 16;
            return this;
        }

        @Override
        public com.mojang.blaze3d.vertex.VertexConsumer setNormal(float x, float y, float z) {
            if (open) {
                qf[n * 8 + 5] = x;
                qf[n * 8 + 6] = y;
                qf[n * 8 + 7] = z;
            }
            return this;
        }

        /** The vertex written one call at a time is complete. */
        private void close() {
            if (!open) return;
            open = false;
            if (++n == 4) quad();
        }

        private void quad() {
            n = 0;
            if (qf[6] > 0.9F && qf[14] > 0.9F && qf[22] > 0.9F && qf[30] > 0.9F) {
                upF.addElements(upF.size(), qf, 0, 32);
                upI.addElements(upI.size(), qi, 0, 12);
                return;
            }
            for (int k = 0; k < 4; k++) emit(qf, k * 8, qi, k * 3);
            vertices += 4;
        }

        private void emit(float[] f, int fo, int[] i, int io) {
            to.addVertex(f[fo], f[fo + 1], f[fo + 2], i[io], f[fo + 3], f[fo + 4], i[io + 1], i[io + 2], f[fo + 5], f[fo + 6], f[fo + 7]);
        }

        /** Before the floor (and at the end of the cell): the held-back top faces after the shadow part. */
        void flush() {
            close();
            for (int k = 0; k < n; k++) emit(qf, k * 8, qi, k * 3); // never more than an unfinished quad
            n = 0;
            float[] f = upF.elements();
            int[] i = upI.elements();
            for (int v = 0, count = upF.size() / 8; v < count; v++) emit(f, v * 8, i, v * 3);
            upF.clear();
            upI.clear();
        }
    }
    private static final List<RenderType> LAYERS = List.of(RenderType.solid(), RenderType.cutoutMipped(), RenderType.cutout(), RenderType.translucent());
    /**
     * Keeps the miniature inside the glass: M79.6 at the glass' inner face ({@link org.overengineer.bettacraft.tank.TankGlass#INNER},
     * one pixel; it was half a pixel, so from above the substrate and the blocks at the glass ran on under the glass rim). M79.9: a quarter
     * pixel (the glass is drawn without thickness: a pixel left an empty gap in which the substrate's side face showed from above).
     */
    public static final float MARGIN = (float) org.overengineer.bettacraft.tank.TankGlass.MINIATURE; // M79.9 (2c): at the glass, like the water
    private static final int MAX_IN_FLIGHT = 6;
    private static final long UPLOAD_BUDGET_NANOS = 3_000_000L;

    private static final AtomicInteger THREADS = new AtomicInteger();
    private static final ExecutorService POOL = Executors.newFixedThreadPool(Math.max(1, Math.min(2, Runtime.getRuntime().availableProcessors() / 4)), r -> {
        Thread t = new Thread(r, "Bettacraft Miniature Mesher " + THREADS.incrementAndGet());
        t.setDaemon(true);
        t.setPriority(Thread.NORM_PRIORITY - 1);
        return t;
    });
    private static final ConcurrentLinkedQueue<Result> DONE = new ConcurrentLinkedQueue<>();
    private static int inFlight;
    /** Render-thread time spent on miniatures in the last frame (scheduling + uploads + draws), for the bench. */
    public static volatile long lastFrameNanos;
    /** M63b: a dev scene hides the miniatures for a picture without them (the check that none is drawn outside its tank). */
    public static volatile boolean hiddenForTest;
    /**
     * Dev smoke only (M75, the haze guard of the M67.5 smoke): 1 = the miniature without fog, 2 = the fog the old way (before
     * M67.5: the distance from the region's corner in region blocks). 0 in normal play.
     */
    public static volatile int fogModeForTest;

    private record Result(int regionId, long cell, int generation, Map<RenderType, MeshData> data, Map<RenderType, MeshData> plantData,
                          Map<RenderType, MeshData> swayData, MiniatureSway.Data sway, int plantLevel, int plantRoots,
                          MiniaturePlants.CellPlants plants, List<ByteBufferBuilder> memory, int quads, int blocks, long workerNanos,
                          int minX, int minY, int minZ, int[] shadowQuads) {
        void free() {
            for (ByteBufferBuilder m : memory) m.close();
            // M77: a template nobody took over (the cell was superseded or the world left)
            if (plants != null && plants.template() != null && !plants.template().kept) plants.template().free();
        }
    }

    /** M32 part b: a travelling tank drawn this frame by its block entity renderer (pose at its controller block). */
    private record Travelling(TankData tank, BlockPos origin, Matrix4f pose) {}

    private static final List<Travelling> TRAVELLING = new java.util.ArrayList<>();

    /** M70: a tank of this frame's main pass, nearest first. */
    private record Frame(ClientRegion region, TankData tank, double edge, boolean visible) {}

    private static final List<Frame> FRAMES = new ArrayList<>();
    /** M77: projection times model-view of the last main pass (camera-relative; the picture guard of the smoke scene). */
    static final Matrix4f VIEW_PROJ = new Matrix4f();
    private static double lastSway;

    private MiniatureRenderer() {}

    /** M70 (P6): other plant mesh jobs (the meshes inside the tank) run on the same worker threads. */
    static void submit(Runnable job) {
        POOL.execute(job);
    }

    /**
     * M32 part b: the miniature of a tank on a Create contraption or an airship, at the pose its block entity was drawn with
     * (camera-relative, at the controller block {@code origin}); drawn in the next miniature passes.
     */
    public static void queueTravelling(TankData t, BlockPos origin, Matrix4f pose) {
        if (TRAVELLING.size() < 64) TRAVELLING.add(new Travelling(t, origin.immutable(), pose));
    }

    /** M17 (logout): finished meshes nobody will upload any more give their native memory back now, not in the next world. */
    public static void drainResults() {
        Result r;
        while ((r = DONE.poll()) != null) {
            inFlight = Math.max(0, inFlight - 1);
            r.free();
        }
    }

    private static AABB box(TankData t) {
        BlockPos min = t.min();
        return new AABB(min.getX(), min.getY(), min.getZ(), min.getX() + t.sizeX(), min.getY() + t.sizeY(), min.getZ() + t.sizeZ());
    }

    public static void onRenderStage(RenderLevelStageEvent event) {
        RenderLevelStageEvent.Stage stage = event.getStage();
        if (stage == RenderLevelStageEvent.Stage.AFTER_CUTOUT_BLOCKS) {
            // M79.8: the voxels cast their shadows (Iris posts no AFTER_BLOCK_ENTITIES in its shadow pass); off: nothing at all
            if (voxelShadows() && !hiddenForTest && IrisCompat.renderingShadowPass()) renderShadowVoxels(event);
            else if (shadowBenchSpinNanos > 0 && IrisCompat.renderingShadowPass()) benchSpin(shadowBenchSpinNanos); // M79.11 M0, bench only
            return;
        }
        boolean opaque = stage == RenderLevelStageEvent.Stage.AFTER_BLOCK_ENTITIES;
        if (!opaque && stage != RenderLevelStageEvent.Stage.AFTER_TRANSLUCENT_BLOCKS) return;
        boolean shadow = IrisCompat.renderingShadowPass();
        if (!opaque && shadow) return;
        if (shadow) MiniatureStats.opaqueStagesInShadow++;
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) return;
        Vec3 cam = event.getCamera().getPosition();
        double maxDist = ClientConfig.MINIATURE_RENDER_DISTANCE.get();
        boolean main = opaque && !shadow;
        if (hiddenForTest) {
            // M79.7: the bench measures the same flush without the miniature too (how much of the gain is the frame's)
            if (main && flushBeforeDraws(mc, cam, maxDist)) GL11.glFlush();
            return;
        }
        long t0 = System.nanoTime();
        // M77: a continuous clock, not the game time (the server sets that back and forth: the plants stopped for a moment)
        float time = SwayClock.now(mc);
        if (main && org.overengineer.bettacraft.debug.LogArea.RENDER.debug) {
            SwayHitch.frame(mc.level.getGameTime() + (double) event.getPartialTick().getGameTimeDeltaPartialTick(false), time,
                    event.getPartialTick().getGameTimeDeltaTicks(), mc.isPaused() || !mc.level.tickRateManager().runsNormally());
        }
        if (main) {
            if (flushBeforeDraws(mc, cam, maxDist)) {
                GL11.glFlush();
                MiniatureStats.shaderFlushes++;
            }
            prepare(mc, event, cam, maxDist, time);
        }
        for (TankBlockEntity be : TankBlockEntity.CLIENT_CONTROLLERS) {
            TankData t = be.getTank();
            if (t == null || t.regionId() < 0 || be.getLevel() != mc.level) continue;
            if (org.overengineer.bettacraft.client.render.TravellingTankRenderer.travelling(be)) continue; // M32 part b: drawn at the ship's pose
            ClientRegion region = ClientInteriorCache.get(t.regionId());
            if (region == null || region.meshes.isEmpty()) continue;
            AABB box = box(t);
            if (box.getCenter().distanceToSqr(cam) > maxDist * maxDist || !event.getFrustum().isVisible(box)) continue;
            // M70 (M2): hidden behind the world (decided in the main pass, the translucent pass follows it; never in the shadow pass)
            if (!shadow && region.occluded) continue;
            if (main) {
                draw(event, region, t, cam, OPAQUE, region.plantStage != PlantStages.VOXEL, region.swaying, region.plantStage != PlantStages.VOXEL);
                MultiBufferSource buffers = mc.renderBuffers().bufferSource();
                // M22.1: close enough, kelp, seagrass, corals and the water plants of other mods sway
                if (region.swaying) MiniatureSway.draw(event.getPoseStack(), cam, region, t, buffers, time, event.getFrustum());
                // jets: before the translucent terrain, so the tank water is blended over the part below the surface
                // (drawn after it, the water's depth would hide it); never in the Iris shadow pass
                MiniatureJets.render(event, be, region, cam);
            } else if (opaque) {
                // the Iris shadow pass, if it runs this stage: the voxels; the leaves and the swaying plants of the tanks near
                // enough cast their shadows from MiniaturePlants.renderShadow
                draw(event, region, t, cam, OPAQUE, region.plantStage != PlantStages.VOXEL, region.shadowCandidate, false);
            } else {
                draw(event, region, t, cam, List.of(RenderType.translucent()), region.plantStage != PlantStages.VOXEL, region.swaying, false);
            }
        }
        // M32 part b: travelling tanks (no plant meshes, no sway, no jets: their voxels; lit like open daylight)
        for (Travelling tr : TRAVELLING) {
            ClientRegion region = ClientInteriorCache.get(tr.tank().regionId());
            if (region == null) continue;
            if (opaque) schedule(mc.level, region, tr.tank(), true);
            if (!region.meshes.isEmpty()) {
                drawTravelling(region, tr, new Matrix4f(event.getModelViewMatrix()), event.getProjectionMatrix(),
                        opaque ? OPAQUE : List.of(RenderType.translucent()));
            }
        }
        if (!opaque) TRAVELLING.clear();
        if (main) {
            // the swaying foreign water plants (M77: the mesh plants sway in their buffers, patched in prepare)
            long e0 = System.nanoTime();
            if (MiniatureStats.cpuSwayVerticesMain > 0) mc.renderBuffers().bufferSource().endBatch(PlantMeshRenderer.Mini.TYPE);
            MiniatureStats.swayEndBatchNanos = System.nanoTime() - e0;
            MiniatureStats.swayNanosTotal += MiniaturePlants.lastNanos + MiniatureStats.swayEndBatchNanos;
        }
        long dt = System.nanoTime() - t0;
        lastFrameNanos = main ? dt : lastFrameNanos + dt;
        if (!shadow) MiniatureStats.miniatureNanosTotal += dt;
        if (main) MiniatureStats.frames++;
    }

    /**
     * M79.7: whether the main pass sends the frame's commands so far to the GPU ({@code glFlush}) before the miniatures' draws: only
     * with a shader pack in use ({@link IrisCompat}), {@code render.miniatureShaderFlush} on and at least one tank with a miniature
     * in range. Without Threaded Optimization (Sodium turns it off on NVIDIA) the driver holds the frame's commands back until
     * late and the GPU sits idle while the CPU builds the rest of the frame; with a pack's expensive programs that idle bubble
     * cost 0.5-0.8 ms per frame. The flush itself does not wait for the GPU (+0.02 ms CPU); without a pack it changes nothing
     * measurable, so it is left out there. {@link #flushMode} lets the bench compare.
     */
    static boolean flushBeforeDraws(Minecraft mc, Vec3 cam, double maxDist) {
        int mode = flushMode;
        if (mode == FLUSH_OFF) return false;
        if (mode == FLUSH_CONFIG && !ClientConfig.miniatureShaderFlush()) return false;
        if (!IrisCompat.shaderPackInUse()) return false;
        for (TankBlockEntity be : TankBlockEntity.CLIENT_CONTROLLERS) {
            TankData t = be.getTank();
            if (t == null || t.regionId() < 0 || be.getLevel() != mc.level) continue;
            if (box(t).getCenter().distanceToSqr(cam) <= maxDist * maxDist) return true;
        }
        return !TRAVELLING.isEmpty();
    }


    /** M79.8: whether the voxels go into the shadow pass ({@code render.miniatureShadows}, or the bench's {@link #shadowMode}). */
    private static boolean voxelShadows() {
        int mode = shadowMode;
        return mode == FLUSH_ON || mode == FLUSH_CONFIG && ClientConfig.miniatureShadows();
    }

    /** M79.8: a tank whose voxels go into this shadow pass: its region, its uniforms, its corner relative to the camera and its scale. */
    private static final class ShadowTank {
        ClientRegion region;
        FogSafe fog;
        float ox, oy, oz, fx, fy, fz;
    }

    private static final List<ShadowTank> SHADOW_TANKS = new ArrayList<>();
    private static final List<ShadowTank> SHADOW_POOL = new ArrayList<>();
    private static final Matrix4f SHADOW_MVP = new Matrix4f();
    private static final org.joml.FrustumIntersection SHADOW_FRUSTUM = new org.joml.FrustumIntersection();

    /**
     * M79.8: the Iris shadow pass ({@code AFTER_CUTOUT_BLOCKS}, with {@code render.miniatureShadows}): the rocks, hills, trees and
     * decoration of the miniatures cast shadows, onto the miniature itself and around the tank, like the plant leaves do
     * ({@link MiniaturePlants#renderShadow}). As little as possible: tanks and cells outside the shadow frustum (the pass's
     * projection times its model-view, which also ends at the pack's shadow distance) are left out; of a cell only the start
     * of its buffer ({@link MiniatureMesh#shadowQuads}): its side and bottom faces, not its top faces ({@link ShadowSplit}) and
     * not its floor (the flat substrate at the bottom shades nothing that can be seen); nothing of a cell that has none of
     * those; each layer set up once, the uniforms once per tank;
     * no allocation per draw. The main camera's frustum does not apply (a caster outside the view still shades into it).
     */
    private static void renderShadowVoxels(RenderLevelStageEvent event) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) return;
        long t0 = System.nanoTime();
        MiniatureStats.shadowVoxelPasses++;
        Vec3 cam = event.getCamera().getPosition();
        double maxDist = ClientConfig.MINIATURE_RENDER_DISTANCE.get();
        Matrix4f view = event.getModelViewMatrix();
        Matrix4f proj = RenderSystem.getProjectionMatrix();
        SHADOW_FRUSTUM.set(SHADOW_MVP.set(proj).mul(view));
        SHADOW_POOL.addAll(SHADOW_TANKS);
        SHADOW_TANKS.clear();
        for (TankBlockEntity be : TankBlockEntity.CLIENT_CONTROLLERS) {
            TankData t = be.getTank();
            if (t == null || t.regionId() < 0 || be.getLevel() != mc.level) continue;
            if (org.overengineer.bettacraft.client.render.TravellingTankRenderer.travelling(be)) continue;
            ClientRegion region = ClientInteriorCache.get(t.regionId());
            if (region == null || region.meshes.isEmpty()) continue;
            if (box(t).getCenter().distanceToSqr(cam) > maxDist * maxDist) continue; // as in the main pass: no miniature, no shadow
            BlockPos min = t.min();
            float x = (float) (min.getX() - cam.x), y = (float) (min.getY() - cam.y), z = (float) (min.getZ() - cam.z);
            if (!SHADOW_FRUSTUM.testAab(x, y, z, x + t.sizeX(), y + t.sizeY(), z + t.sizeZ())) continue;
            ShadowTank st = SHADOW_POOL.isEmpty() ? new ShadowTank() : SHADOW_POOL.removeLast();
            st.region = region;
            st.fx = (t.sizeX() - 2 * MARGIN) / region.sizeX;
            st.fy = (t.sizeY() - 2 * MARGIN) / region.sizeY;
            st.fz = (t.sizeZ() - 2 * MARGIN) / region.sizeZ;
            st.ox = x + MARGIN;
            st.oy = y + MARGIN;
            st.oz = z + MARGIN;
            st.fog = new FogSafe(view, null, st.ox, st.oy, st.oz, st.fx, st.fy, st.fz);
            SHADOW_TANKS.add(st);
        }
        if (SHADOW_TANKS.isEmpty()) return;
        int glMode = VertexFormat.Mode.QUADS.asGLMode;
        int draws = 0, applies = 0, benchDraw = shadowBenchDraw;
        long quads = 0, setupNanos = 0;
        for (int li = 0; li < OPAQUE.size(); li++) {
            RenderType rt = OPAQUE.get(li);
            ShaderInstance shader = null;
            boolean setUp = false;
            for (ShadowTank st : SHADOW_TANKS) {
                boolean tankApplied = false;
                for (MiniatureMesh m : st.region.meshes.values()) {
                    int q = m.shadowQuads[li];
                    if (q == 0) continue;
                    VertexBuffer vb = m.buffers.get(rt);
                    if (vb == null) continue;
                    float x0 = st.ox + m.minX * st.fx, y0 = st.oy + Math.max(-1, m.minY) * st.fy, z0 = st.oz + m.minZ * st.fz;
                    if (!SHADOW_FRUSTUM.testAab(x0, y0, z0, x0 + m.extent * st.fx, y0 + (m.extent + 1) * st.fy, z0 + m.extent * st.fz)) continue;
                    if (!setUp) {
                        long s0 = System.nanoTime();
                        setUp = true;
                        rt.setupRenderState();
                        shader = RenderSystem.getShader();
                        setupNanos += System.nanoTime() - s0;
                    }
                    if (shader == null) break;
                    if (!tankApplied) {
                        long s0 = System.nanoTime();
                        tankApplied = true;
                        st.fog.apply(shader, proj);
                        shader.apply();
                        applies++;
                        setupNanos += System.nanoTime() - s0;
                    }
                    // M79.11 M0 (bench only): 1 = bind without the draw, 2 = neither
                    if (benchDraw != SHADOW_BENCH_NOTHING) vb.bind();
                    // the cell's quads before its floor (the sequential quad indices: the first q quads are the first q * 6 indices)
                    if (benchDraw == 0) RenderSystem.drawElements(glMode, q * 6, RenderSystem.getSequentialBuffer(VertexFormat.Mode.QUADS).type().asGLType);
                    draws++;
                    quads += q;
                }
                if (setUp && shader == null) break;
            }
            if (setUp) {
                long s0 = System.nanoTime();
                if (shader != null) shader.clear();
                VertexBuffer.unbind();
                rt.clearRenderState();
                setupNanos += System.nanoTime() - s0;
            }
        }
        if (shadowBenchFlush) GL11.glFlush(); // M79.11 M0 (bench only): option A, the shadow map's commands sent at once
        MiniatureStats.shadowVoxelApplies += applies;
        MiniatureStats.shadowVoxelSetupNanos += setupNanos;
        MiniatureStats.shadowVoxelDraws += draws;
        MiniatureStats.shadowVoxelQuads += quads;
        MiniatureStats.shadowVoxelNanos += System.nanoTime() - t0;
    }

    /** M79.7: the flush of {@link #flushBeforeDraws}: as the client config says, always off, always on (dev bench only). */
    public static final int FLUSH_CONFIG = 0, FLUSH_OFF = 1, FLUSH_ON = 2;
    public static volatile int flushMode = FLUSH_CONFIG;
    /** M79.8: the voxel shadows of {@link #renderShadowVoxels}: as the client config says, always off, always on (dev bench only). */
    public static volatile int shadowMode = FLUSH_CONFIG;
    /**
     * M79.11 (M0, dev bench only, 0 in the game): what the voxel shadow pass leaves out ({@link #SHADOW_BENCH_NO_DRAW}: binds but
     * draws nothing, {@link #SHADOW_BENCH_NOTHING}: neither binds nor draws, only the setups and applies), a busy wait in the shadow
     * hook while the voxel shadows are off (ns; does the render thread's time in the shadow pass reach the frame?) and a
     * {@code glFlush} at the end of the voxel shadows (option A).
     */
    public static final int SHADOW_BENCH_NO_DRAW = 1, SHADOW_BENCH_NOTHING = 2;
    public static volatile int shadowBenchDraw;
    public static volatile long shadowBenchSpinNanos;
    public static volatile boolean shadowBenchFlush;

    private static void benchSpin(long nanos) {
        long end = System.nanoTime() + nanos;
        while (System.nanoTime() < end) Thread.onSpinWait();
    }

    /**
     * M70: the main pass decides for every tank in range, nearest first: its light (rebuild on a change), the plant resources
     * it keeps (hysteresis, {@link PlantStages#resourceLevel}) within the VRAM budget, what is (re)built, whether it is in
     * view (frustum, occlusion), and the stage of its plants. M77: then the swaying plants are written into their buffers
     * ({@link SwayPatch}); every plant within the sway distance sways, there is no vertex budget any more.
     */
    private static void prepare(Minecraft mc, RenderLevelStageEvent event, Vec3 cam, double maxDist, float time) {
        MiniaturePlants.beginFrame();
        MiniatureSway.beginFrame();
        MiniatureOcclusion.beginFrame();
        MiniatureStats.cpuPlantVerticesMain = 0;
        MiniatureStats.cpuSwayVerticesMain = 0;
        MiniatureStats.staticPlantDraws = 0;
        MiniatureStats.tanksSway = 0;
        MiniatureStats.tanksStatic = 0;
        MiniatureStats.tanksVoxel = 0;
        MiniatureStats.plantsSway = 0;
        MiniatureStats.plantsStatic = 0;
        MiniatureStats.tanksOverVramBudget = 0;
        MiniatureStats.tanksOccluded = 0;
        uploadResults();
        boolean pack = IrisCompat.shaderPackInUse();
        int meshRaw = ClientConfig.plantMeshDistance();
        double mesh = PlantMeshRenderer.active() ? meshRaw : 0;
        double sway = PlantStages.swayDistance(ClientConfig.plantSwayDistance(), mesh);
        double swayForeign = MiniatureSway.enabled() ? PlantStages.swayDistance(ClientConfig.plantSwayDistance(), meshRaw) : 0;
        Frustum frustum = event.getFrustum();
        FRAMES.clear();
        for (TankBlockEntity be : TankBlockEntity.CLIENT_CONTROLLERS) {
            TankData t = be.getTank();
            if (t == null || t.regionId() < 0 || be.getLevel() != mc.level) continue;
            if (org.overengineer.bettacraft.client.render.TravellingTankRenderer.travelling(be)) continue;
            ClientRegion region = ClientInteriorCache.get(t.regionId());
            if (region == null) continue;
            AABB box = box(t);
            if (box.getCenter().distanceToSqr(cam) > maxDist * maxDist) continue;
            int lightKey = lightKey(mc, t, region);
            if (region.lightKey != lightKey || region.shaderPack != pack) {
                region.lightKey = lightKey;
                region.shaderPack = pack;
                region.markAllDirty();
            }
            double edge = PlantStages.distanceToBox(cam.x, cam.y, cam.z, box.minX, box.minY, box.minZ, box.maxX, box.maxY, box.maxZ);
            region.edgeDist = edge;
            boolean visible = frustum.isVisible(box);
            region.occluded = visible && MiniatureOcclusion.hidden(be, box, cam);
            if (region.occluded) MiniatureStats.tanksOccluded++;
            FRAMES.add(new Frame(region, t, edge, visible && !region.occluded));
        }
        FRAMES.sort(java.util.Comparator.comparingDouble(Frame::edge));
        // out of range (or no tank any more): the plant resources go back
        java.util.Set<ClientRegion> inRange = java.util.Collections.newSetFromMap(new IdentityHashMap<>());
        for (Frame f : FRAMES) inRange.add(f.region());
        for (ClientRegion r : ClientInteriorCache.all()) {
            if (r.plantLevel > 0 && !inRange.contains(r)) applyPlantLevel(r, 0);
        }
        int n = FRAMES.size();
        // P9: the static leaves of the nearest tanks within the VRAM budget
        int[] want = new int[n];
        long[] bytes = new long[n];
        for (int i = 0; i < n; i++) {
            Frame f = FRAMES.get(i);
            want[i] = PlantStages.resourceLevel(f.region().plantLevel, f.edge(), sway, mesh);
            bytes[i] = want[i] >= 1 ? Math.max(f.region().plantBytes, MiniaturePlants.staticBytes(f.region())) : 0;
        }
        boolean[] keep = PlantStages.vram(bytes, PlantStages.vramBudget);
        for (int i = 0; i < n; i++) {
            Frame f = FRAMES.get(i);
            if (!keep[i] && want[i] >= 1) {
                want[i] = 0;
                if (MiniaturePlants.plantCount(f.region()) > 0) MiniatureStats.tanksOverVramBudget++;
            }
            applyPlantLevel(f.region(), want[i]);
            schedule(mc.level, f.region(), f.tank());
        }
        // P2: the stages; M77: then the sway of every plant in reach is patched into its buffer (no vertex budget)
        SwayPatch.beginFrame(mc);
        VIEW_PROJ.set(event.getProjectionMatrix()).mul(event.getModelViewMatrix());
        lastSway = sway;
        for (int i = 0; i < n; i++) {
            Frame f = FRAMES.get(i);
            ClientRegion r = f.region();
            int built = MiniaturePlants.builtLevel(r);
            int st = PlantStages.stage(f.edge(), sway, mesh);
            if (st == PlantStages.SWAY && (built < 2 || r.plantLevel < 2)) st = PlantStages.STATIC;
            if (st == PlantStages.STATIC && (built < 1 || r.plantLevel < 1)) st = PlantStages.VOXEL;
            if (org.overengineer.bettacraft.debug.LogArea.RENDER.debug && f.visible() && r.plantStage != st && (r.plantStage == PlantStages.SWAY || st == PlantStages.SWAY)) {
                SwayHitch.stageFlip(r.id, r.plantStage, st, f.edge());
            }
            r.plantStage = st;
            double limit = Math.max(sway, swayForeign);
            r.swayFade = PlantStages.fade(f.edge(), limit);
            r.coralFade = PlantStages.coralFade(f.edge(), sway);
            // A7: the foreign swaying plants stay on the CPU path, by their distance alone (no budget)
            r.swaying = swayForeign > 0 && f.edge() <= swayForeign && MiniatureSway.vertices(r) > 0;
            SwayPatch.region(r, f.tank(), cam, time, st == PlantStages.SWAY && f.visible(), st == PlantStages.SWAY && !f.visible(), sway);
            int plants = MiniaturePlants.plantCount(r);
            r.shadowCandidate = f.edge() <= PlantMeshRenderer.SHADOW_DISTANCE && (r.plantStage != PlantStages.VOXEL && plants > 0 || MiniatureSway.vertices(r) > 0);
            if (r.shadowCandidate) MiniaturePlants.shadowCandidate(r, f.tank());
            if (plants == 0 || !f.visible()) continue;
            switch (r.plantStage) {
                case PlantStages.SWAY -> MiniatureStats.tanksSway++;
                case PlantStages.STATIC -> {
                    MiniatureStats.tanksStatic++;
                    MiniatureStats.plantsStatic += plants;
                }
                default -> MiniatureStats.tanksVoxel++;
            }
            if (r.plantStage != PlantStages.VOXEL) {
                MiniaturePlants.lastTanks++;
                MiniaturePlants.lastDrawn += plants;
            }
        }
        SwayPatch.endFrame();
        MiniaturePlants.lastNanos = MiniatureStats.swayPatchNanos + MiniatureStats.swayUploadNanos;
    }

    /** M77, smoke tests: the plants of the tanks in view in the sway stage ({@link MiniaturePlants#swayProbes}). */
    static List<Object[]> swayProbes() {
        List<Object[]> out = new ArrayList<>();
        Vec3 cam = Minecraft.getInstance().gameRenderer.getMainCamera().getPosition();
        for (Frame f : FRAMES) {
            if (f.visible() && f.region().plantStage == PlantStages.SWAY) SwayPatch.probes(f.region(), f.tank(), cam, lastSway, out);
        }
        return out;
    }

    /** M70: the plant resources of a region go to {@code level}: more than that is released, missing cells are rebuilt. */
    private static void applyPlantLevel(ClientRegion region, int level) {
        region.plantLevel = level;
        for (var e : region.meshes.long2ObjectEntrySet()) {
            MiniatureMesh m = e.getValue();
            if (m.plantLevel > level) m.releasePlants(level);
            if (m.plantRoots > 0 && m.plantLevel < level && region.jobLevel.getOrDefault(e.getLongKey(), -1) < level) region.dirtyCells.add(e.getLongKey());
        }
    }

    /**
     * When the light around the tank changes, the miniature is lit again. Three tank blocks are checked every frame; M30 part b:
     * once a second the light of every tank block (a hash): the meshes keep the light of the moment they were built, so a cell
     * built before the world's light reached its tank block (a tank built in freshly loaded chunks, where the client gets the
     * light later) stayed dark for good when the three checked blocks were lit already (the dark floor stripes). M79.6: that hash
     * is worked out a slice per frame (a twentieth of the tank's blocks; a big tank has 16384, all at once took milliseconds in one
     * frame every second), and it covers which tank columns hide their bottom ({@link RegionBlockGetter#hiddenBottoms}).
     */
    private static int lightKey(Minecraft mc, TankData t, ClientRegion region) {
        BlockPos c = t.min().offset(t.sizeX() / 2, t.sizeY() / 2, t.sizeZ() / 2);
        int total = t.sizeX() * t.sizeY() * t.sizeZ();
        if (region.lightHashAt < 0 || region.lightCursor > total) {
            // the first time (or the tank changed size): all at once, the first meshes need it
            region.lightHashAt = 0;
            region.lightHash = lightHash(mc, t, 0, total, 1) * 31 + RegionBlockGetter.hiddenBottomsHash(RegionBlockGetter.hiddenBottoms(mc.level, t));
            region.lightCursor = 0;
            region.lightPartial = 1;
        } else {
            int n = Math.min(total - region.lightCursor, Math.max(64, (total + 19) / 20));
            region.lightPartial = lightHash(mc, t, region.lightCursor, n, region.lightPartial);
            region.lightCursor += n;
            if (region.lightCursor >= total) {
                region.lightHash = region.lightPartial * 31 + RegionBlockGetter.hiddenBottomsHash(RegionBlockGetter.hiddenBottoms(mc.level, t));
                region.lightCursor = 0;
                region.lightPartial = 1;
            }
        }
        return mc.level.getBrightness(LightLayer.BLOCK, c) * 31 + mc.level.getBrightness(LightLayer.SKY, c)
                + mc.level.getBrightness(LightLayer.BLOCK, t.min()) * 961 + mc.level.getBrightness(LightLayer.SKY, t.max()) * 29791
                + region.lightHash * 923521;
    }

    /** M30 part b: a hash of the block and sky light of all tank blocks. */
    static int lightHash(Minecraft mc, TankData t) {
        return lightHash(mc, t, 0, t.sizeX() * t.sizeY() * t.sizeZ(), 1);
    }

    /** M79.6: the hash {@code h} continued over {@code n} tank blocks from block index {@code from} (x fastest, then z, then y). */
    static int lightHash(Minecraft mc, TankData t, int from, int n, int h) {
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
        BlockPos min = t.min();
        int sx = t.sizeX(), sz = t.sizeZ();
        for (int i = from; i < from + n; i++) {
            int x = i % sx, z = (i / sx) % sz, y = i / (sx * sz);
            p.set(min.getX() + x, min.getY() + y, min.getZ() + z);
            h = h * 31 + (mc.level.getBrightness(LightLayer.BLOCK, p) << 4 | mc.level.getBrightness(LightLayer.SKY, p));
        }
        return h;
    }

    // ------------------------------------------------------------------ scheduling

    /** Cells allowed by the render limit (y, z, x order), with their block counts. */
    private static LongOpenHashSet allowedCells(ClientRegion region, Long2ObjectOpenHashMap<InteriorSnapshot.Section> map) {
        Long2IntOpenHashMap counts = new Long2IntOpenHashMap();
        for (InteriorSnapshot.Section s : map.values()) counts.addTo(ClientRegion.cellOf(s), s.nonAir());
        LongArrayList keys = new LongArrayList(counts.keySet());
        keys.sort((a, b) -> {
            int c = Integer.compare(SectionPos.y(a), SectionPos.y(b));
            if (c != 0) return c;
            c = Integer.compare(SectionPos.z(a), SectionPos.z(b));
            return c != 0 ? c : Integer.compare(SectionPos.x(a), SectionPos.x(b));
        });
        int limit = ServerConfig.getOr(ServerConfig.INTERIOR_MAX_RENDERED_BLOCKS, 262144);
        LongOpenHashSet out = new LongOpenHashSet();
        long sum = 0;
        region.limitReached = false;
        for (long k : keys) {
            sum += counts.get(k);
            if (sum > limit) {
                region.limitReached = true;
                break;
            }
            out.add(k);
        }
        return out;
    }

    private static void schedule(ClientLevel level, ClientRegion region, TankData t) {
        schedule(level, region, t, false);
    }

    /** {@code daylight}: a travelling tank (its blocks are not where its data says), meshed as if in open daylight. */
    private static void schedule(ClientLevel level, ClientRegion region, TankData t, boolean daylight) {
        if (region.dirtyCells.isEmpty() || inFlight >= MAX_IN_FLIGHT) return;
        Long2ObjectOpenHashMap<InteriorSnapshot.Section> map = region.sectionsSnapshot();
        LongOpenHashSet allowed = allowedCells(region, map);
        byte[] light;
        if (daylight) {
            light = new byte[t.sizeX() * t.sizeY() * t.sizeZ()];
            java.util.Arrays.fill(light, (byte) 0x0F);
        } else {
            light = RegionBlockGetter.captureLight(level, t.min(), t.sizeX(), t.sizeY(), t.sizeZ());
        }
        boolean[] cells = RegionBlockGetter.cells(t);
        // M79.6: the substrate's bottom faces only where the tank's bottom can be seen (a travelling tank keeps them all)
        boolean[] hidden = daylight ? null : RegionBlockGetter.hiddenBottoms(level, t);
        if (region.pendingJobs == 0) {
            region.waveStart = System.nanoTime();
            region.waveWorkerNanos = 0;
            region.waveUploadNanos = 0;
            region.waveCells = 0;
        }
        var it = region.dirtyCells.iterator();
        while (it.hasNext() && inFlight < MAX_IN_FLIGHT) {
            long cell = it.nextLong();
            it.remove();
            int gen = region.cellGeneration.addTo(cell, 1) + 1;
            if (!allowed.contains(cell)) {
                MiniatureMesh old = region.meshes.remove(cell);
                if (old != null) old.close();
                continue;
            }
            inFlight++;
            region.pendingJobs++;
            int plantLevel = daylight ? 0 : region.plantLevel;
            boolean shade = !region.shaderPack;
            region.jobLevel.put(cell, plantLevel);
            RegionBlockGetter getter = new RegionBlockGetter(map, region.sizeX, region.sizeY, region.sizeZ, region.scale, level, t.min(),
                    t.sizeX(), t.sizeY(), t.sizeZ(), light, cells).hiddenBottom(hidden);
            getter.ribbons = ClientInteriorCache.ribbons(region.id); // M80.1
            int id = region.id;
            POOL.execute(() -> {
                try {
                    DONE.add(build(id, cell, gen, map, getter, plantLevel, shade));
                } catch (Throwable e) {
                    org.overengineer.bettacraft.debug.LogArea.RENDER.errorThrottled("mesh_job", "Miniature mesh job failed for region {} cell {}", id, cell, e); // M57: at most once a minute
                    DONE.add(new Result(id, cell, gen, Map.of(), Map.of(), Map.of(), null, 0, 0, null, List.of(), 0, 0, 0, 0, 0, 0, new int[OPAQUE.size()]));
                }
            });
        }
    }

    /**
     * Worker thread: meshes all blocks of one cell. M70: with {@code plantLevel} 1 also the leaves of the mesh plants rooted
     * in the cell (static, {@link MiniaturePlants#buildCell}; {@code shade} bakes the entity light directions in), with 2
     * their meshes for the sway stage too.
     */
    private static Result build(int regionId, long cell, int gen, Long2ObjectOpenHashMap<InteriorSnapshot.Section> map, RegionBlockGetter getter,
                                int plantLevel, boolean shade) {
        long t0 = System.nanoTime();
        BlockRenderDispatcher brd = Minecraft.getInstance().getBlockRenderer();
        RandomSource rand = RandomSource.create();
        PoseStack ps = new PoseStack();
        Map<RenderType, ByteBufferBuilder> memory = new IdentityHashMap<>();
        Map<RenderType, BufferBuilder> builders = new IdentityHashMap<>();
        // M21.1: the mesh plants into buffers of their own (left out while the tank shows their meshes)
        Map<RenderType, ByteBufferBuilder> plantMemory = new IdentityHashMap<>();
        Map<RenderType, BufferBuilder> plantBuilders = new IdentityHashMap<>();
        // M22.1: the swaying water plants into buffers of their own, and their quads once more for drawing them swaying
        Map<RenderType, ByteBufferBuilder> swayMemory = new IdentityHashMap<>();
        Map<RenderType, BufferBuilder> swayBuilders = new IdentityHashMap<>();
        MiniatureSway.Data swayData = null;
        MiniatureSway.Capture capture = null;
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        int cx = SectionPos.x(cell), cy = SectionPos.y(cell), cz = SectionPos.z(cell);
        int blocks = 0;
        LongArrayList roots = new LongArrayList();
        List<InteriorSnapshot.Section> list = new ArrayList<>();
        for (int sx = cx * 2; sx < cx * 2 + 2; sx++)
            for (int sz = cz * 2; sz < cz * 2 + 2; sz++) {
                for (int sy = cy * 2; sy < cy * 2 + 2; sy++) {
                    InteriorSnapshot.Section s = map.get(SectionPos.asLong(sx, sy, sz));
                    if (s != null) list.add(s);
                }
                // the floor substrate of the cell's world sections (M80.4: the floor under an overhang lies higher up)
                for (int sy = cy * 2; sy < cy * 2 + 2; sy++) {
                    InteriorSnapshot.Section f = map.get(SectionPos.asLong(sx, InteriorSnapshot.FLOOR_SY - sy, sz));
                    if (f != null) list.add(f);
                }
            }
        // M79.8: the floor sections last, so the quads before them (counted per layer) are what casts a shadow
        list.sort(java.util.Comparator.comparingInt(s -> InteriorSnapshot.isFloorSection(s.sy()) ? 1 : 0));
        Map<RenderType, ShadowSplit> counters = new IdentityHashMap<>();
        boolean floorPhase = false;
        for (InteriorSnapshot.Section s : list) {
            boolean floor = InteriorSnapshot.isFloorSection(s.sy());
            int ws = InteriorSnapshot.worldSection(s.sy());
            if (floor && !floorPhase) {
                floorPhase = true;
                for (ShadowSplit c : counters.values()) c.flush();
            }
            for (int i = 0; i < InteriorSnapshot.SECTION_VOLUME; i++) {
                int pi = s.indices()[i];
                if (pi == 0) continue;
                BlockState state = s.palette()[pi];
                if (state.getRenderShape() != RenderShape.MODEL) continue;
                int lx = (s.sx() << 4) + (i & 15);
                int ly = (ws << 4) + ((i >> 8) & 15) - InteriorRegion.BASE_Y; // a floor block: -1, or the floor under an overhang
                int lz = (s.sz() << 4) + ((i >> 4) & 15);
                pos.set(lx, ly, lz);
                try {
                    BakedModel model = brd.getBlockModel(state);
                    Object md = org.overengineer.bettacraft.platform.client.ClientPlatform.get().modelData(model, getter, pos, state);
                    rand.setSeed(state.getSeed(pos));
                    boolean plant = !floor && MiniaturePlants.meshBlock(state);
                    if (plant && MiniaturePlants.meshedRoot(state)) roots.add(BlockPos.asLong(lx, ly, lz));
                    boolean sway = !floor && !plant && MiniatureSway.candidate(state);
                    if (sway) {
                        if (capture == null) capture = new MiniatureSway.Capture(swayData = new MiniatureSway.Data());
                        capture.footY = MiniatureSway.footOf(getter, lx, ly, lz);
                        capture.phase = (float) ((Math.floorMod(lx, 64) * 0.37 + Math.floorMod(lz, 64) * 0.61) % (Math.PI * 2));
                    }
                    for (RenderType rt : org.overengineer.bettacraft.platform.client.ClientPlatform.get().renderTypes(model, state, rand, md)) {
                        RenderType layer = LAYERS.contains(rt) ? rt : RenderType.translucent();
                        Map<RenderType, ByteBufferBuilder> mems = plant ? plantMemory : sway ? swayMemory : memory;
                        BufferBuilder bb = (plant ? plantBuilders : sway ? swayBuilders : builders).computeIfAbsent(layer, k -> {
                            ByteBufferBuilder mem = new ByteBufferBuilder(plant || sway ? 1 << 12 : 1 << 16);
                            mems.put(k, mem);
                            return new BufferBuilder(mem, VertexFormat.Mode.QUADS, DefaultVertexFormat.BLOCK);
                        });
                        if (sway && layer != RenderType.translucent()) {
                            ps.pushPose();
                            ps.translate(lx, ly, lz);
                            rand.setSeed(state.getSeed(pos));
                            org.overengineer.bettacraft.platform.client.ClientPlatform.get().renderBatched(brd, state, pos, getter, ps, capture, true, rand, md, rt);
                            ps.popPose();
                            rand.setSeed(state.getSeed(pos));
                        }
                        ps.pushPose();
                        if (floor) {
                            // substrate: flattened to 1/16 of an interior block at the top of its floor block (just below the floor)
                            ps.translate(lx, ly + 1 - 1F / 16F, lz);
                            ps.scale(1F, 1F / 16F, 1F);
                        } else {
                            ps.translate(lx, ly, lz);
                        }
                        com.mojang.blaze3d.vertex.VertexConsumer out = bb;
                        if (!floor && !plant && !sway && SHADOW_LAYER.containsKey(layer)) out = counters.computeIfAbsent(layer, k -> new ShadowSplit()).to(bb);
                        org.overengineer.bettacraft.platform.client.ClientPlatform.get().renderBatched(brd, state, pos, getter, ps, out, true, rand, md, rt);
                        ps.popPose();
                    }
                    blocks++;
                } catch (RuntimeException e) {
                    // a broken model of another mod must not kill the whole miniature
                }
            }
        }
        if (!floorPhase) for (ShadowSplit c : counters.values()) c.flush();
        Map<RenderType, MeshData> data = new IdentityHashMap<>();
        Map<RenderType, MeshData> plantData = new IdentityHashMap<>();
        Map<RenderType, MeshData> swayStatic = new IdentityHashMap<>();
        int quads = 0;
        for (RenderType layer : LAYERS) {
            for (int pass = 0; pass < 3; pass++) {
                BufferBuilder bb = (pass == 0 ? builders : pass == 1 ? plantBuilders : swayBuilders).get(layer);
                if (bb == null) continue;
                MeshData d = bb.build();
                if (d == null) continue;
                (pass == 0 ? data : pass == 1 ? plantData : swayStatic).put(layer, d);
                quads += d.drawState().vertexCount() / 4;
            }
        }
        List<ByteBufferBuilder> mem = new ArrayList<>(memory.values());
        mem.addAll(plantMemory.values());
        mem.addAll(swayMemory.values());
        MiniaturePlants.CellPlants plants = null;
        if (plantLevel >= 1 && !roots.isEmpty()) {
            // M77: the near tanks (level 2) under a shader pack in the entity format: the pack lights their leaves as before M77
            plants = MiniaturePlants.buildCell(roots, getter, plantLevel, shade, !shade && plantLevel >= 2);
            if (plants.memory() != null) mem.add(plants.memory());
            if (plants.restMemory() != null) mem.add(plants.restMemory());
        }
        int[] shadowQuads = new int[OPAQUE.size()];
        for (var e : counters.entrySet()) shadowQuads[SHADOW_LAYER.getInt(e.getKey())] = e.getValue().vertices / 4;
        return new Result(regionId, cell, gen, data, plantData, swayStatic, swayData != null && swayData.quads() > 0 ? swayData : null, plantLevel,
                roots.size(), plants, mem, quads, blocks, System.nanoTime() - t0, cx * 32, cy * 32 - InteriorRegion.BASE_Y, cz * 32, shadowQuads);
    }

    /** Render thread: uploads finished meshes within the frame budget. */
    private static void uploadResults() {
        long start = System.nanoTime();
        Result r;
        while (System.nanoTime() - start < UPLOAD_BUDGET_NANOS && (r = DONE.poll()) != null) {
            inFlight = Math.max(0, inFlight - 1);
            long u0 = System.nanoTime();
            ClientRegion region = ClientInteriorCache.get(r.regionId);
            try {
                if (region == null) continue;
                region.pendingJobs = Math.max(0, region.pendingJobs - 1);
                region.waveWorkerNanos += r.workerNanos;
                if (region.cellGeneration.get(r.cell) != r.generation) continue; // superseded by a newer job
                region.jobLevel.remove(r.cell);
                MiniatureMesh old = region.meshes.remove(r.cell);
                if (old != null) old.close();
                if (!r.data.isEmpty() || !r.plantData.isEmpty() || !r.swayData.isEmpty() || r.plants != null) {
                    MiniatureMesh mesh = new MiniatureMesh();
                    mesh.minX = r.minX;
                    mesh.minY = r.minY;
                    mesh.minZ = r.minZ;
                    mesh.extent = 32;
                    mesh.sway = r.sway;
                    mesh.shadowQuads = r.shadowQuads;
                    for (int pass = 0; pass < 3; pass++) {
                        for (RenderType layer : LAYERS) {
                            MeshData d = (pass == 0 ? r.data : pass == 1 ? r.plantData : r.swayData).get(layer);
                            if (d == null) continue;
                            mesh.quads += d.drawState().vertexCount() / 4;
                            mesh.vertexBytes += d.vertexBuffer().remaining();
                            VertexBuffer vb = new VertexBuffer(VertexBuffer.Usage.STATIC);
                            vb.bind();
                            vb.upload(d); // closes the mesh data
                            VertexBuffer.unbind();
                            (pass == 0 ? mesh.buffers : pass == 1 ? mesh.plantBuffers : mesh.swayBuffers).put(layer, vb);
                        }
                    }
                    uploadPlants(mesh, r);
                    region.meshes.put(r.cell, mesh);
                    if (r.plantLevel >= 1 && MiniaturePlants.builtLevel(region) >= 1) region.plantBytes = MiniaturePlants.staticBytes(region);
                }
                region.waveCells++;
                MiniatureStats.cellsUploaded++;
            } finally {
                r.free();
                MiniatureStats.uploadNanosTotal += System.nanoTime() - u0;
                if (region != null) {
                    region.waveUploadNanos += System.nanoTime() - u0;
                    if (region.pendingJobs == 0 && region.dirtyCells.isEmpty() && region.waveCells > 0) logWave(region);
                }
            }
        }
    }

    /** M70: the plants of a finished cell: its level, its roots, the static leaves on the GPU, the CPU meshes. */
    private static void uploadPlants(MiniatureMesh mesh, Result r) {
        mesh.plantLevel = r.plantLevel;
        mesh.plantRoots = r.plantRoots;
        MiniaturePlants.CellPlants p = r.plants;
        if (p == null) return;
        mesh.rootKeys = p.keys();
        mesh.rootBlocks = p.blocks();
        mesh.rootBoxes = p.boxes();
        mesh.cpu = p.cpu();
        mesh.rootQuadStart = p.quadStart();
        mesh.rootQuadCount = p.quadCount();
        mesh.cpuVertices = p.cpuVertices();
        mesh.plantOutside = p.outside();
        MiniaturePlants.builds += p.keys().length;
        float[] b = p.bounds();
        mesh.plantMinX = b[0];
        mesh.plantMinY = b[1];
        mesh.plantMinZ = b[2];
        mesh.plantMaxX = b[3];
        mesh.plantMaxY = b[4];
        mesh.plantMaxZ = b[5];
        if (p.data() == null) return;
        long bytes = p.data().vertexBuffer().remaining();
        SwayPatch.Template tpl = p.template();
        VertexBuffer vb = new VertexBuffer(tpl != null ? VertexBuffer.Usage.DYNAMIC : VertexBuffer.Usage.STATIC);
        vb.bind();
        vb.upload(p.data()); // closes the mesh data
        // M77: the cell sways in this buffer: its GL name (still bound after the upload) and the template to patch
        int id = tpl != null ? SwayPatch.boundBuffer(bytes) : 0;
        VertexBuffer.unbind();
        if (tpl != null && id != 0) {
            tpl.kept = true;
            mesh.template = tpl;
            mesh.glBuffer = id;
            int roots = p.keys().length;
            mesh.posed = new boolean[roots];
            mesh.plantFrame = new long[roots];
            mesh.plantNanos = new long[roots];
            mesh.plantTime = new float[roots];
            if (org.overengineer.bettacraft.debug.LogArea.RENDER.debug) SwayHitch.install(roots);
            MiniatureStats.swayTemplateBytes += tpl.size();
        } else if (tpl != null || p.templateBad()) {
            if (tpl != null) org.overengineer.bettacraft.debug.LogArea.RENDER.warnThrottled("sway_buffer", "Plant sway: a miniature cell stays at rest, its buffer could not be found after the upload");
            mesh.templateBad = true;
            MiniatureStats.swayBadCells++;
        }
        mesh.staticPlants = vb;
        mesh.entityPlants = p.entity();
        if (p.rest() != null) {
            if (mesh.template != null) {
                long restBytes = p.rest().vertexBuffer().remaining();
                VertexBuffer rest = new VertexBuffer(VertexBuffer.Usage.STATIC);
                rest.bind();
                rest.upload(p.rest()); // closes the mesh data
                VertexBuffer.unbind();
                mesh.restPlants = rest;
                mesh.restBytes = restBytes;
                MiniatureStats.staticPlantBytes += restBytes;
            } else {
                p.rest().close();
            }
        }
        mesh.staticBytes = bytes;
        mesh.staticVertices = p.vertices();
        mesh.vertexBytes += bytes;
        MiniatureStats.staticPlantBytes += bytes;
        MiniatureStats.staticPlantVertices += p.vertices();
    }

    private static void logWave(ClientRegion region) {
        boolean stats = ClientConfig.LOG_MINIATURE_STATS.get();
        if (!stats && !org.overengineer.bettacraft.debug.LogArea.RENDER.debug) return; // M57: also with the render area of the debug log
        long quads = 0, bytes = 0;
        for (MiniatureMesh m : region.meshes.values()) {
            quads += m.quads;
            bytes += m.vertexBytes;
        }
        logStats(stats, "Miniature region {} ({}x{}x{}, scale {}) v{}: {} cell(s) rebuilt in {} ms (worker threads {} ms, render thread uploads {} ms); "
                        + "{} cells, {} blocks, {} quads, {} KiB VRAM{}",
                region.id, region.sizeX, region.sizeY, region.sizeZ, region.scale, region.version, region.waveCells,
                fmt((System.nanoTime() - region.waveStart) / 1e6), fmt(region.waveWorkerNanos / 1e6), fmt(region.waveUploadNanos / 1e6),
                region.meshes.size(), region.nonAir, quads, bytes / 1024, region.limitReached ? " (render limit reached)" : "");
        region.waveCells = 0;
    }

    /** M57: the statistics into the normal log ({@code logMiniatureStats}) or the debug log (render area). */
    static void logStats(boolean stats, String message, Object... args) {
        if (stats) LOGGER.info(message, args);
        else if (org.overengineer.bettacraft.debug.LogArea.RENDER.debug) org.overengineer.bettacraft.debug.LogArea.RENDER.debug(message, args);
    }

    private static String fmt(double d) {
        return String.format(java.util.Locale.ROOT, "%.1f", d);
    }

    // ------------------------------------------------------------------ drawing

    private static void draw(RenderLevelStageEvent event, ClientRegion region, TankData t, Vec3 cam, List<RenderType> layers, boolean noPlants,
                             boolean noSway, boolean staticLeaves) {
        BlockPos min = t.min();
        float fx = (t.sizeX() - 2 * MARGIN) / region.sizeX;
        float fy = (t.sizeY() - 2 * MARGIN) / region.sizeY;
        float fz = (t.sizeZ() - 2 * MARGIN) / region.sizeZ;
        // M67.5: the translation goes into ChunkOffset (in mesh units), so the fog sees the camera distance (see FogSafe)
        FogSafe fog = new FogSafe(new Matrix4f(event.getModelViewMatrix()), null,
                (float) (min.getX() - cam.x) + MARGIN, (float) (min.getY() - cam.y) + MARGIN, (float) (min.getZ() - cam.z) + MARGIN, fx, fy, fz);
        Matrix4f proj = event.getProjectionMatrix();
        for (RenderType rt : layers) {
            boolean any = false;
            for (MiniatureMesh m : region.meshes.values()) {
                if (m.buffers.containsKey(rt) || !noPlants && m.plantBuffers.containsKey(rt) || !noSway && m.swayBuffers.containsKey(rt)) {
                    any = true;
                    break;
                }
            }
            if (!any) continue;
            rt.setupRenderState();
            // M79.9 (2c): the blocks at the glass lie in the plane of the water's faces and must win against them (M65)
            boolean offset = !org.overengineer.bettacraft.client.tank.TankWaterGeometry.oldSideInsetForTest;
            if (offset) {
                RenderSystem.polygonOffset(GLASS_OFFSET_FACTOR, GLASS_OFFSET_UNITS);
                RenderSystem.enablePolygonOffset();
            }
            ShaderInstance shader = RenderSystem.getShader();
            if (shader != null) {
                fog.apply(shader, proj);
                shader.apply();
                for (MiniatureMesh m : region.meshes.values()) {
                    VertexBuffer vb = m.buffers.get(rt);
                    VertexBuffer pb = noPlants ? null : m.plantBuffers.get(rt);
                    VertexBuffer sb = noSway ? null : m.swayBuffers.get(rt);
                    if (vb == null && pb == null && sb == null) continue;
                    double x0 = min.getX() + m.minX * fx, y0 = min.getY() + Math.max(-1, m.minY) * fy, z0 = min.getZ() + m.minZ * fz;
                    if (!event.getFrustum().isVisible(new AABB(x0, y0, z0, x0 + m.extent * fx + 0.1, y0 + (m.extent + 1) * fy + 0.1, z0 + m.extent * fz + 0.1))) {
                        continue;
                    }
                    if (vb != null) {
                        vb.bind();
                        vb.draw();
                    }
                    if (pb != null) {
                        pb.bind();
                        pb.draw();
                    }
                    if (sb != null) {
                        sb.bind();
                        sb.draw();
                    }
                }
                shader.clear();
                VertexBuffer.unbind();
            }
            if (offset) {
                RenderSystem.polygonOffset(0F, 0F);
                RenderSystem.disablePolygonOffset();
            }
            rt.clearRenderState();
        }
        if (staticLeaves) drawStaticLeaves(event, region, t, fog, proj, fx, fy, fz);
    }

    /**
     * M79.9 (2c): the polygon offset of the miniature's blocks (the same as vanilla's layering of decals): pulls them a few depth
     * steps towards the camera, so a block at the glass wins against the water face in its plane; everything else of the miniature
     * lies at least a sixteenth of a block behind the water's faces, far beyond these few steps.
     */
    static final float GLASS_OFFSET_FACTOR = -1F, GLASS_OFFSET_UNITS = -10F;

    /** M70 (P1): the leaves at rest of the cells in view, one draw per cell. */
    private static void drawStaticLeaves(RenderLevelStageEvent event, ClientRegion region, TankData t, FogSafe fog, Matrix4f proj, float fx, float fy, float fz) {
        for (boolean entity : new boolean[] {false, true}) drawStaticLeaves(event, region, t, fog, proj, fx, fy, fz, entity);
    }

    /** The cells whose leaves are in the block format, or ({@code entity}, M77: near tanks under a shader pack) the entity format. */
    private static void drawStaticLeaves(RenderLevelStageEvent event, ClientRegion region, TankData t, FogSafe fog, Matrix4f proj, float fx, float fy, float fz,
                                         boolean entity) {
        boolean any = false;
        for (MiniatureMesh m : region.meshes.values()) any |= m.staticPlants != null && m.entityPlants == entity;
        if (!any) return;
        BlockPos min = t.min();
        double x0 = min.getX() + MARGIN, y0 = min.getY() + MARGIN, z0 = min.getZ() + MARGIN;
        RenderType rt = entity ? PlantMeshRenderer.StaticEntity.TYPE : PlantMeshRenderer.Static.TYPE;
        rt.setupRenderState();
        ShaderInstance shader = RenderSystem.getShader();
        if (shader != null) {
            fog.apply(shader, proj);
            shader.apply();
            for (MiniatureMesh m : region.meshes.values()) {
                if (m.staticPlants == null || m.entityPlants != entity) continue;
                if (!event.getFrustum().isVisible(new AABB(x0 + m.plantMinX * fx, y0 + m.plantMinY * fy, z0 + m.plantMinZ * fz,
                        x0 + m.plantMaxX * fx, y0 + m.plantMaxY * fy, z0 + m.plantMaxZ * fz))) continue;
                MiniatureStats.staticPlantDraws += drawStaticPlants(m);
            }
            shader.clear();
            VertexBuffer.unbind();
        }
        rt.clearRenderState();
    }

    /**
     * M70 (P4): the Iris shadow pass ({@code view} its model-view matrix, camera-relative like the main pass): the leaves
     * ({@code leaves}; M77: as patched, swaying near) and the swaying foreign water plants at rest ({@code sway}) of a tank from
     * their static buffers, without a frustum (a tank out of view may cast a shadow into it). Returns the plants drawn.
     */
    static int drawShadowStatic(ClientRegion region, TankData t, Vec3 cam, Matrix4f view, boolean leaves, boolean sway) {
        BlockPos min = t.min();
        float fx = (t.sizeX() - 2 * MARGIN) / region.sizeX;
        float fy = (t.sizeY() - 2 * MARGIN) / region.sizeY;
        float fz = (t.sizeZ() - 2 * MARGIN) / region.sizeZ;
        FogSafe fog = new FogSafe(new Matrix4f(view), null,
                (float) (min.getX() - cam.x) + MARGIN, (float) (min.getY() - cam.y) + MARGIN, (float) (min.getZ() - cam.z) + MARGIN, fx, fy, fz);
        Matrix4f proj = RenderSystem.getProjectionMatrix();
        int plants = 0;
        // M77: a cell with leaves at rest for the shadow (near tanks under a pack) casts it from them, in the block format
        for (boolean entity : leaves ? new boolean[] {false, true} : new boolean[0]) {
            boolean any = false;
            for (MiniatureMesh m : region.meshes.values()) any |= m.staticPlants != null && shadowEntity(m) == entity;
            if (!any) continue;
            RenderType rt = entity ? PlantMeshRenderer.StaticEntity.TYPE : PlantMeshRenderer.Static.TYPE;
            rt.setupRenderState();
            ShaderInstance shader = RenderSystem.getShader();
            if (shader != null) {
                fog.apply(shader, proj);
                shader.apply();
                for (MiniatureMesh m : region.meshes.values()) {
                    if (m.staticPlants == null || shadowEntity(m) != entity) continue;
                    // M77: as before M77 the shader pack's shadow of the near leaves is cast by the leaves at rest (the pack
                    // shades the swaying leaves with it: the look of 1.64 under BSL); without a rest copy the patched buffer
                    if (m.restPlants != null) {
                        m.restPlants.bind();
                        m.restPlants.draw();
                        MiniatureStats.staticPlantDrawsShadow++;
                    } else {
                        MiniatureStats.staticPlantDrawsShadow += drawStaticPlants(m);
                    }
                    plants += m.rootKeys.length;
                }
                shader.clear();
                VertexBuffer.unbind();
            }
            rt.clearRenderState();
        }
        if (sway) {
            for (RenderType rt : OPAQUE) {
                List<VertexBuffer> list = new ArrayList<>();
                for (MiniatureMesh m : region.meshes.values()) {
                    VertexBuffer vb = m.swayBuffers.get(rt);
                    if (vb != null) list.add(vb);
                }
                drawGroup(rt, fog, proj, list);
            }
        }
        return plants;
    }

    /** M77: the format of what a cell casts its shadow from: the rest copy is in the block format, else the cell's own leaves. */
    private static boolean shadowEntity(MiniatureMesh m) {
        return m.restPlants == null && m.entityPlants;
    }

    /** The leaves of a cell (its render type and shader set up): the whole buffer, one draw (M77: swaying or not). Returns the draws. */
    private static int drawStaticPlants(MiniatureMesh m) {
        m.staticPlants.bind();
        m.staticPlants.draw();
        return 1;
    }

    /** Draws static buffers with one render type; returns the draws. */
    private static int drawGroup(RenderType rt, FogSafe fog, Matrix4f proj, List<VertexBuffer> list) {
        if (list.isEmpty()) return 0;
        rt.setupRenderState();
        ShaderInstance shader = RenderSystem.getShader();
        int n = 0;
        if (shader != null) {
            fog.apply(shader, proj);
            shader.apply();
            for (VertexBuffer vb : list) {
                vb.bind();
                vb.draw();
                n++;
            }
            shader.clear();
            VertexBuffer.unbind();
        }
        rt.clearRenderState();
        return n;
    }

    /** M32 part b: a travelling tank's meshes at its recorded pose (no culling per mesh: the pose is not the world's). */
    /**
     * M32 part b: the miniature of a tank on a Create contraption, drawn at once from its block entity renderer (the
     * entity pass): Create (Flywheel) draws the contraption's blocks, the tank water among them, before the miniature
     * passes; drawn there, the water would hide the miniature behind it.
     */
    public static void drawTravellingNow(TankData t, BlockPos origin, Matrix4f pose) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || t.regionId() < 0) return;
        ClientRegion region = ClientInteriorCache.get(t.regionId());
        if (region == null) return;
        schedule(mc.level, region, t, true);
        if (region.meshes.isEmpty()) return;
        drawTravelling(region, new Travelling(t, origin, pose), new Matrix4f(RenderSystem.getModelViewMatrix()), RenderSystem.getProjectionMatrix(),
                LAYERS);
    }

    private static void drawTravelling(ClientRegion region, Travelling tr, Matrix4f modelView, Matrix4f proj, List<RenderType> layers) {
        TankData t = tr.tank();
        BlockPos min = t.min(), o = tr.origin();
        float fx = (t.sizeX() - 2 * MARGIN) / region.sizeX;
        float fy = (t.sizeY() - 2 * MARGIN) / region.sizeY;
        float fz = (t.sizeZ() - 2 * MARGIN) / region.sizeZ;
        FogSafe fog = new FogSafe(modelView, tr.pose(), min.getX() - o.getX() + MARGIN, min.getY() - o.getY() + MARGIN, min.getZ() - o.getZ() + MARGIN, fx, fy, fz);
        for (RenderType rt : layers) {
            boolean any = false;
            for (MiniatureMesh m : region.meshes.values()) {
                if (m.buffers.containsKey(rt) || m.plantBuffers.containsKey(rt) || m.swayBuffers.containsKey(rt)) {
                    any = true;
                    break;
                }
            }
            if (!any) continue;
            rt.setupRenderState();
            ShaderInstance shader = RenderSystem.getShader();
            if (shader != null) {
                fog.apply(shader, proj);
                shader.apply();
                for (MiniatureMesh m : region.meshes.values()) {
                    for (VertexBuffer vb : new VertexBuffer[]{m.buffers.get(rt), m.plantBuffers.get(rt), m.swayBuffers.get(rt)}) {
                        if (vb == null) continue;
                        vb.bind();
                        vb.draw();
                    }
                }
                shader.clear();
                VertexBuffer.unbind();
            }
            rt.clearRenderState();
        }
    }

    /**
     * M67.5: the uniforms of a miniature draw. The meshes are in region units (0..region size) and the vanilla terrain shaders
     * work out the fog from {@code Position + ChunkOffset} before the model-view matrix: with the translation and the scale in
     * that matrix (as before) the fog saw the distance from the region's corner in region blocks, so the far half of a big
     * tank (scale 8: 192 region blocks) lay in the sky fog (the white-blue haze over the miniature on NeoForge) and, under
     * water, in the water fog (the blue inside a big tank). Now the model-view matrix keeps only rotation and scale; the
     * translation, divided by the scale, is the ChunkOffset, so {@code Position + ChunkOffset} is the camera vector in region
     * units, and the fog distances are divided by the scale too. A rotated pose (a travelling tank) keeps its rotation in the
     * matrix (the fog distance does not change under a rotation). With a shader pack (its own programs, which may not use
     * ChunkOffset) and for a shader without ChunkOffset the full matrix is used as before.
     */
    static final class FogSafe {
        private final Matrix4f full, linear;
        private final float ox, oy, oz, scale;

        /** {@code view} the camera rotation, {@code pose} the travelling tank's pose (or null), (tx, ty, tz) the mesh origin in that frame. */
        FogSafe(Matrix4f view, @org.jetbrains.annotations.Nullable Matrix4f pose, float tx, float ty, float tz, float fx, float fy, float fz) {
            Matrix4f base = pose == null ? new Matrix4f(view) : new Matrix4f(view).mul(pose);
            full = new Matrix4f(base).translate(tx, ty, tz).scale(fx, fy, fz);
            // the pose's own translation (camera to the pose origin) moved into the tank frame: pose = T(c) * L, so
            // L * (p + t) + c = L * (p + t + L^-1 c)
            float cx = 0, cy = 0, cz = 0;
            if (pose != null) {
                org.joml.Vector3f c = pose.getTranslation(new org.joml.Vector3f());
                Matrix4f lin = new Matrix4f(pose).setTranslation(0, 0, 0);
                lin.invert().transformDirection(c);
                cx = c.x; cy = c.y; cz = c.z;
                base = new Matrix4f(view).mul(new Matrix4f(pose).setTranslation(0, 0, 0));
            }
            linear = new Matrix4f(base).scale(fx, fy, fz);
            ox = (tx + cx) / fx;
            oy = (ty + cy) / fy;
            oz = (tz + cz) / fz;
            scale = (fx + fy + fz) / 3F;
        }

        void apply(ShaderInstance shader, Matrix4f proj) {
            int test = fogModeForTest;
            boolean offset = shader.CHUNK_OFFSET != null && !IrisCompat.shaderPackInUse() && test != 2;
            shader.setDefaultUniforms(VertexFormat.Mode.QUADS, offset ? linear : full, proj, Minecraft.getInstance().getWindow());
            if (shader.CHUNK_OFFSET != null) shader.CHUNK_OFFSET.set(offset ? ox : 0F, offset ? oy : 0F, offset ? oz : 0F);
            if (test == 1) {
                if (shader.FOG_START != null) shader.FOG_START.set(Float.MAX_VALUE);
                if (shader.FOG_END != null) shader.FOG_END.set(Float.MAX_VALUE);
                return;
            }
            if (!offset || scale <= 0) return;
            if (shader.FOG_START != null) shader.FOG_START.set(fogScaled(RenderSystem.getShaderFogStart()));
            if (shader.FOG_END != null) shader.FOG_END.set(fogScaled(RenderSystem.getShaderFogEnd()));
        }

        private float fogScaled(float d) {
            return d >= 1e30F || d <= -1e30F ? d : Math.max(-1e30F, Math.min(1e30F, d / scale));
        }
    }

    /** Releases everything of a region (render thread). */
    static void release(ClientRegion region) {
        region.close();
    }
}
