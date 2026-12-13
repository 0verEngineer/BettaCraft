package org.overengineer.bettacraft.client.interior;

import net.minecraft.client.renderer.chunk.ChunkSectionLayer;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.ByteBufferBuilder;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.MeshData;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.renderpearl.api.vertex.VertexFormat;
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
import net.minecraft.client.renderer.block.dispatch.BlockStateModel;
import net.minecraft.client.renderer.culling.Frustum;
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
 *     block renderer (face culling), like vanilla's section compiler. Only the upload to the GPU happens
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
    private static final List<ChunkSectionLayer> OPAQUE = List.of(ChunkSectionLayer.SOLID, ChunkSectionLayer.CUTOUT);
    /** M79.8: the index of each {@link #OPAQUE} layer (for {@link MiniatureMesh#shadowQuads}). */
    private static final it.unimi.dsi.fastutil.objects.Reference2IntOpenHashMap<ChunkSectionLayer> SHADOW_LAYER = new it.unimi.dsi.fastutil.objects.Reference2IntOpenHashMap<>();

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
            if (open) qi[n * 3] = net.minecraft.util.ARGB.color(a, r, g, b);
            return this;
        }

        @Override
        public com.mojang.blaze3d.vertex.VertexConsumer setColor(int argb) {
            if (open) qi[n * 3] = argb;
            return this;
        }

        @Override
        public com.mojang.blaze3d.vertex.VertexConsumer setLineWidth(float width) {
            return this; // block quads have none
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
    private static final List<ChunkSectionLayer> LAYERS = List.of(ChunkSectionLayer.SOLID, ChunkSectionLayer.CUTOUT, ChunkSectionLayer.TRANSLUCENT);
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

    /**
     * M63c: whether no mesh job is waiting or running (a dev scene waits for this before a picture, so a freshly loaded
     * tank is not taken without its miniature). Only the tanks the miniatures are drawn for count (within their distance).
     */
    public static boolean idleForTest() {
        return busyForTest() == null;
    }

    /** M63c: why the miniatures are not idle (for the log of a dev scene), null when they are. */
    public static @org.jetbrains.annotations.Nullable String busyForTest() {
        if (inFlight > 0 || !DONE.isEmpty()) return inFlight + " mesh jobs running, " + DONE.size() + " results waiting";
        Minecraft mc = Minecraft.getInstance();
        Vec3 cam = mc.gameRenderer.mainCamera().position();
        double max = ClientConfig.MINIATURE_RENDER_DISTANCE.get();
        for (TankBlockEntity be : TankBlockEntity.CLIENT_CONTROLLERS) {
            if (be.getLevel() != mc.level) continue;
            TankData t = be.getTank();
            if (t == null || t.regionId() < 0) continue;
            double d = Vec3.atLowerCornerOf(t.min()).add(t.sizeX() / 2.0, t.sizeY() / 2.0, t.sizeZ() / 2.0).distanceToSqr(cam);
            if (d > max * max) continue;
            ClientRegion region = ClientInteriorCache.get(t.regionId());
            // a tank close by not synced yet (its chunks just came back; farther ones may never be synced), or not meshed yet
            if (region == null && d < 16 * 16) return "region " + t.regionId() + " of the tank at " + t.min() + " not synced";
            if (region == null) continue;
            if (region.pendingJobs > 0 || !region.dirtyCells.isEmpty()) return "region " + region.id + " at " + t.min() + ": " + region.pendingJobs
                    + " jobs, " + region.dirtyCells.size() + " dirty cells";
        }
        return null;
    }

    private record Result(int regionId, long cell, int generation, Map<ChunkSectionLayer, MeshData> data, Map<ChunkSectionLayer, MeshData> plantData,
                          Map<ChunkSectionLayer, MeshData> swayData, MiniatureSway.Data sway, int plantLevel, int plantRoots,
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
        Vec3 cam = event.getCamera().position();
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
                var buffers = org.overengineer.bettacraft.client.render.ImmediateBuffers.shared();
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
                draw(event, region, t, cam, List.of(ChunkSectionLayer.TRANSLUCENT), region.plantStage != PlantStages.VOXEL, region.swaying, false);
            }
        }
        // M32 part b: travelling tanks (no plant meshes, no sway, no jets: their voxels; lit like open daylight)
        for (Travelling tr : TRAVELLING) {
            ClientRegion region = ClientInteriorCache.get(tr.tank().regionId());
            if (region == null) continue;
            if (opaque) schedule(mc.level, region, tr.tank(), true);
            if (!region.meshes.isEmpty()) {
                drawTravelling(region, tr, new Matrix4f(event.getModelViewMatrix()), opaque ? OPAQUE : List.of(ChunkSectionLayer.TRANSLUCENT));
            }
        }
        if (!opaque) TRAVELLING.clear();
        if (main) {
            // the swaying foreign water plants (M77: the mesh plants sway in their buffers, patched in prepare)
            long e0 = System.nanoTime();
            if (MiniatureStats.cpuSwayVerticesMain > 0) org.overengineer.bettacraft.client.render.ImmediateBuffers.shared().endBatch(PlantMeshRenderer.Mini.TYPE);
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

    private static final java.util.EnumMap<ChunkSectionLayer, List<MiniatureMesh.Buffer>> SHADOW_BY_LAYER = new java.util.EnumMap<>(ChunkSectionLayer.class);
    private static final List<List<MiniatureMesh.Buffer>> SHADOW_LISTS = List.of(new ArrayList<>(), new ArrayList<>());
    private static final Matrix4f SHADOW_MVP = new Matrix4f();
    private static final org.joml.FrustumIntersection SHADOW_FRUSTUM = new org.joml.FrustumIntersection();

    /**
     * M79.8: the Iris shadow pass ({@code AFTER_CUTOUT_BLOCKS}, with {@code render.miniatureShadows}): the rocks, hills, trees and
     * decoration of the miniatures cast shadows, onto the miniature itself and around the tank, like the plant leaves do
     * ({@link MiniaturePlants#renderShadow}). As little as possible: tanks and cells outside the shadow frustum (the pass's
     * projection times its model-view, which also ends at the pack's shadow distance) are left out; of a cell only the start
     * of its buffer ({@link MiniatureMesh#shadowQuads}): its side and bottom faces, not its top faces ({@link ShadowSplit}) and
     * not its floor (the flat substrate at the bottom shades nothing that can be seen); nothing of a cell that has none of
     * those; one render pass per tank (1.21.11: drawn like the leaves' shadow, {@link #drawShadowStatic}); no allocation per draw. The main camera's frustum does not apply (a caster outside the view still shades into it).
     */
    private static void renderShadowVoxels(RenderLevelStageEvent event) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) return;
        long t0 = System.nanoTime();
        MiniatureStats.shadowVoxelPasses++;
        Vec3 cam = event.getCamera().position();
        double maxDist = ClientConfig.MINIATURE_RENDER_DISTANCE.get();
        Matrix4f view = event.getModelViewMatrix();
        SHADOW_FRUSTUM.set(SHADOW_MVP.set(event.getProjectionMatrix()).mul(view));
        int draws = 0, applies = 0, benchDraw = shadowBenchDraw;
        long quads = 0, setupNanos = 0;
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
            float fx = (t.sizeX() - 2 * MARGIN) / region.sizeX, fy = (t.sizeY() - 2 * MARGIN) / region.sizeY, fz = (t.sizeZ() - 2 * MARGIN) / region.sizeZ;
            float ox = x + MARGIN, oy = y + MARGIN, oz = z + MARGIN;
            SHADOW_BY_LAYER.clear();
            for (int li = 0; li < OPAQUE.size(); li++) {
                ChunkSectionLayer rt = OPAQUE.get(li);
                com.mojang.blaze3d.vertex.VertexFormat format = rt.pipeline().getVertexFormat();
                List<MiniatureMesh.Buffer> l = SHADOW_LISTS.get(li);
                l.clear();
                for (MiniatureMesh m : region.meshes.values()) {
                    int q = m.shadowQuads[li];
                    if (q == 0) continue;
                    MiniatureMesh.Buffer vb = m.buffers.get(rt);
                    if (vb == null || !vb.format().equals(format)) continue; // rebuilt by the main pass
                    float x0 = ox + m.minX * fx, y0 = oy + Math.max(-1, m.minY) * fy, z0 = oz + m.minZ * fz;
                    if (!SHADOW_FRUSTUM.testAab(x0, y0, z0, x0 + m.extent * fx, y0 + (m.extent + 1) * fy, z0 + m.extent * fz)) continue;
                    // the cell's quads before its floor (the sequential quad indices: the first q quads are the first q * 6 indices)
                    l.add(m.shadowPart(li, vb, q));
                    draws++;
                    quads += q;
                }
                if (!l.isEmpty()) SHADOW_BY_LAYER.put(rt, l);
            }
            // one render pass per tank (its uniforms), like the plants' shadow (drawShadowStatic)
            // M79.11 M0 (bench only): 1 and 2 leave the draw out (1.21.11: no binding without a render pass; the setup is the pass)
            if (!SHADOW_BY_LAYER.isEmpty() && benchDraw == 0) {
                applies++;
                drawBuffers(view, cam, min.getX(), min.getY(), min.getZ(), fx, fy, fz, SHADOW_BY_LAYER);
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
            region.occluded = visible && MiniatureOcclusion.hidden(box, cam);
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
        Vec3 cam = Minecraft.getInstance().gameRenderer.mainCamera().position();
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
            int id = region.id;
            // M77: the near tanks (level 2) under a shader pack in the entity format: the pack lights their leaves as before M77
            Builders out = new Builders(plantLevel >= 1, !shade && plantLevel >= 2);
            POOL.execute(() -> {
                try {
                    DONE.add(build(id, cell, gen, map, getter, out, plantLevel, shade));
                } catch (Throwable e) {
                    org.overengineer.bettacraft.debug.LogArea.RENDER.errorThrottled("mesh_job", "Miniature mesh job failed for region {} cell {}", id, cell, e); // M57
                    DONE.add(new Result(id, cell, gen, Map.of(), Map.of(), Map.of(), null, 0, 0, null, out.memory(), 0, 0, 0, 0, 0, 0, new int[OPAQUE.size()]));
                }
            });
        }
    }

    /**
     * M53b: the buffer builders of one cell job (blocks, mesh plants, swaying plants; one per layer), made on the render thread
     * while the level is drawn. Iris gives a builder of the block format its extended vertex format only when it is made while
     * the level renders with a shader pack ({@code ImmediateState.isRenderingLevel}, a global flag); made on the mesher threads,
     * most cells got the plain format at random and the terrain pipeline (extended format with a pack) read them with the wrong
     * stride: garbage triangles that the pack's deferred passes turned into large black rectangles (NeoForge 26.1.2 / 26.2).
     */
    private static final class Builders {
        final Map<ChunkSectionLayer, ByteBufferBuilder> memory = new java.util.EnumMap<>(ChunkSectionLayer.class);
        final Map<ChunkSectionLayer, BufferBuilder> builders = new java.util.EnumMap<>(ChunkSectionLayer.class);
        final Map<ChunkSectionLayer, ByteBufferBuilder> plantMemory = new java.util.EnumMap<>(ChunkSectionLayer.class);
        final Map<ChunkSectionLayer, BufferBuilder> plantBuilders = new java.util.EnumMap<>(ChunkSectionLayer.class);
        final Map<ChunkSectionLayer, ByteBufferBuilder> swayMemory = new java.util.EnumMap<>(ChunkSectionLayer.class);
        final Map<ChunkSectionLayer, BufferBuilder> swayBuilders = new java.util.EnumMap<>(ChunkSectionLayer.class);
        /** M70: the static leaves of the mesh plants (drawn with the cut-out layer, so in its format), with a plant level of 1 or more. */
        final Map<ChunkSectionLayer, ByteBufferBuilder> staticMemory = new java.util.EnumMap<>(ChunkSectionLayer.class);
        final Map<ChunkSectionLayer, BufferBuilder> staticBuilders = new java.util.EnumMap<>(ChunkSectionLayer.class);
        /**
         * M77: near tanks under a shader pack, the static leaves in the entity format of the pipeline that draws them
         * ({@link #entityLeafFormat}), or null; Iris extends it only when it is made on the render thread like the others.
         */
        final @org.jetbrains.annotations.Nullable ByteBufferBuilder entityMemory;
        final @org.jetbrains.annotations.Nullable BufferBuilder entityBuilder;

        Builders(boolean leaves, boolean entityLeaves) {
            for (ChunkSectionLayer layer : LAYERS) {
                add(memory, builders, layer, 1 << 16);
                add(plantMemory, plantBuilders, layer, 1 << 12);
                add(swayMemory, swayBuilders, layer, 1 << 12);
            }
            if (leaves) add(staticMemory, staticBuilders, ChunkSectionLayer.CUTOUT, 1 << 14);
            if (leaves && entityLeaves) {
                ByteBufferBuilder mem = entityMemory = new ByteBufferBuilder(1 << 14);
                boolean extend = !entityLeafFormat().equals(DefaultVertexFormat.ENTITY);
                entityBuilder = IrisCompat.withExtension(extend, () -> new BufferBuilder(mem, com.mojang.renderpearl.api.pipeline.PrimitiveTopology.QUADS,
                        DefaultVertexFormat.ENTITY));
            } else {
                entityMemory = null;
                entityBuilder = null;
            }
        }

        BufferBuilder staticBuilder() {
            return staticBuilders.get(ChunkSectionLayer.CUTOUT);
        }

        private static void add(Map<ChunkSectionLayer, ByteBufferBuilder> mems, Map<ChunkSectionLayer, BufferBuilder> bbs, ChunkSectionLayer layer, int size) {
            ByteBufferBuilder mem = new ByteBufferBuilder(size);
            mems.put(layer, mem);
            // M67.5 (point 16): exactly the vertex format of the pipeline that draws the layer now (drawFormat): Iris extends a
            // block-format builder while a pack is in use, but the pipelines keep the format they had when the game started; after
            // a pack was switched on in a running game every mesh came out extended against a plain pipeline, was taken for stale,
            // rebuilt and never drawn
            boolean extend = !drawFormat(layer).equals(DefaultVertexFormat.BLOCK);
            BufferBuilder bb = IrisCompat.withExtension(extend, () -> new BufferBuilder(mem, com.mojang.renderpearl.api.pipeline.PrimitiveTopology.QUADS, DefaultVertexFormat.BLOCK));
            bbs.put(layer, bb);
        }

        List<ByteBufferBuilder> memory() {
            List<ByteBufferBuilder> all = new ArrayList<>(memory.values());
            all.addAll(plantMemory.values());
            all.addAll(swayMemory.values());
            all.addAll(staticMemory.values());
            if (entityMemory != null) all.add(entityMemory);
            return all;
        }
    }

    /**
     * Worker thread: meshes all blocks of one cell. M70: with {@code plantLevel} 1 also the leaves of the mesh plants rooted
     * in the cell (static, {@link MiniaturePlants#buildCell}; {@code shade} bakes the entity light directions in), with 2
     * their meshes for the sway stage too. The buffer builders were made for it on the render thread ({@link Builders}).
     */
    private static Result build(int regionId, long cell, int gen, Long2ObjectOpenHashMap<InteriorSnapshot.Section> map, RegionBlockGetter getter,
                                Builders out, int plantLevel, boolean shade) {
        long t0 = System.nanoTime();
        // M52c (26.1): the block render dispatcher is gone; the models come from the model manager
        var models = Minecraft.getInstance().getModelManager().getBlockStateModelSet();
        RandomSource rand = RandomSource.create();
        PoseStack ps = new PoseStack();
        Map<ChunkSectionLayer, BufferBuilder> builders = out.builders;
        // M21.1: the mesh plants into buffers of their own (left out while the tank shows their meshes)
        Map<ChunkSectionLayer, BufferBuilder> plantBuilders = out.plantBuilders;
        // M22.1: the swaying water plants into buffers of their own, and their quads once more for drawing them swaying
        Map<ChunkSectionLayer, BufferBuilder> swayBuilders = out.swayBuilders;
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
                if (cy == 0) {
                    InteriorSnapshot.Section f = map.get(SectionPos.asLong(sx, InteriorSnapshot.FLOOR_SY, sz));
                    if (f != null) list.add(f);
                }
            }
        // M79.8: the floor sections last, so the quads before them (counted per layer) are what casts a shadow
        list.sort(java.util.Comparator.comparingInt(s -> s.sy() == InteriorSnapshot.FLOOR_SY ? 1 : 0));
        Map<ChunkSectionLayer, ShadowSplit> counters = new java.util.EnumMap<>(ChunkSectionLayer.class);
        boolean floorPhase = false;
        for (InteriorSnapshot.Section s : list) {
            boolean floor = s.sy() == InteriorSnapshot.FLOOR_SY;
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
                int ly = floor ? -1 : (s.sy() << 4) + ((i >> 8) & 15) - InteriorRegion.BASE_Y;
                int lz = (s.sz() << 4) + ((i >> 4) & 15);
                pos.set(lx, ly, lz);
                try {
                    BlockStateModel model = models.get(state);
                    Object md = org.overengineer.bettacraft.platform.client.ClientPlatform.get().modelData(model, getter, pos, state);
                    boolean plant = !floor && MiniaturePlants.meshBlock(state);
                    if (plant && MiniaturePlants.meshedRoot(state)) roots.add(BlockPos.asLong(lx, ly, lz));
                    boolean sway = !floor && !plant && MiniatureSway.candidate(state);
                    if (sway) {
                        if (capture == null) capture = new MiniatureSway.Capture(swayData = new MiniatureSway.Data());
                        capture.footY = MiniatureSway.footOf(getter, lx, ly, lz);
                        capture.phase = (float) ((Math.floorMod(lx, 64) * 0.37 + Math.floorMod(lz, 64) * 0.61) % (Math.PI * 2));
                    }
                    Map<ChunkSectionLayer, BufferBuilder> bbs = plant ? plantBuilders : sway ? swayBuilders : builders;
                    boolean split = !floor && !plant && !sway; // M79.8: the voxels' shadow part first (ShadowSplit)
                    java.util.function.Function<ChunkSectionLayer, com.mojang.blaze3d.vertex.VertexConsumer> buffers = rt -> {
                        ChunkSectionLayer layer = LAYERS.contains(rt) ? rt : ChunkSectionLayer.TRANSLUCENT;
                        BufferBuilder bb = bbs.get(layer);
                        return split && bb != null && SHADOW_LAYER.containsKey(layer) ? counters.computeIfAbsent(layer, k -> new ShadowSplit()).to(bb) : bb;
                    };
                    if (sway) {
                        // the swaying copy (everything but the translucent parts, drawn with their sway)
                        MiniatureSway.Capture cap = capture;
                        ps.pushPose();
                        ps.translate(lx, ly, lz);
                        rand.setSeed(state.getSeed(pos));
                        org.overengineer.bettacraft.platform.client.ClientPlatform.get().tesselate(state, pos, getter, ps,
                                rt -> rt == ChunkSectionLayer.TRANSLUCENT ? org.overengineer.bettacraft.client.render.ImmediateBuffers.NULL : cap, true, rand, md, null);
                        ps.popPose();
                    }
                    rand.setSeed(state.getSeed(pos));
                    ps.pushPose();
                    if (floor) {
                        // substrate: flattened to 1/16 of an interior block just below the floor
                        ps.translate(lx, -1F / 16F, lz);
                        ps.scale(1F, 1F / 16F, 1F);
                    } else {
                        ps.translate(lx, ly, lz);
                    }
                    org.overengineer.bettacraft.platform.client.ClientPlatform.get().tesselate(state, pos, getter, ps, buffers, true, rand, md, null);
                    ps.popPose();
                    blocks++;
                } catch (RuntimeException e) {
                    // a broken model of another mod must not kill the whole miniature
                }
            }
        }
        if (!floorPhase) for (ShadowSplit c : counters.values()) c.flush();
        Map<ChunkSectionLayer, MeshData> data = new java.util.EnumMap<>(ChunkSectionLayer.class);
        Map<ChunkSectionLayer, MeshData> plantData = new java.util.EnumMap<>(ChunkSectionLayer.class);
        Map<ChunkSectionLayer, MeshData> swayStatic = new java.util.EnumMap<>(ChunkSectionLayer.class);
        int quads = 0;
        for (ChunkSectionLayer layer : LAYERS) {
            for (int pass = 0; pass < 3; pass++) {
                BufferBuilder bb = (pass == 0 ? builders : pass == 1 ? plantBuilders : swayBuilders).get(layer);
                if (bb == null) continue;
                MeshData d = bb.build();
                if (d == null) continue;
                (pass == 0 ? data : pass == 1 ? plantData : swayStatic).put(layer, d);
                quads += d.drawState().vertexCount() / 4;
            }
        }
        List<ByteBufferBuilder> mem = out.memory();
        MiniaturePlants.CellPlants plants = null;
        if (plantLevel >= 1 && !roots.isEmpty()) {
            plants = MiniaturePlants.buildCell(roots, getter, plantLevel, shade, out.staticBuilder(), out.entityBuilder);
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
                        for (ChunkSectionLayer layer : LAYERS) {
                            MeshData d = (pass == 0 ? r.data : pass == 1 ? r.plantData : r.swayData).get(layer);
                            if (d == null) continue;
                            mesh.quads += d.drawState().vertexCount() / 4;
                            mesh.vertexBytes += d.vertexBuffer().remaining();
                            MiniatureMesh.Buffer vb = MiniatureMesh.Buffer.upload(d, "Bettacraft miniature " + r.regionId); // closes the mesh data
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
        // M77: a cell that sways keeps its bytes as a template and gets a buffer it can be written into again
        mesh.staticPlants = MiniatureMesh.Buffer.upload(p.data(), "Bettacraft miniature leaves " + r.regionId, tpl != null); // closes the mesh data
        if (tpl != null) {
            tpl.kept = true;
            mesh.template = tpl;
            int roots = p.keys().length;
            mesh.posed = new boolean[roots];
            mesh.plantFrame = new long[roots];
            mesh.plantNanos = new long[roots];
            mesh.plantTime = new float[roots];
            if (org.overengineer.bettacraft.debug.LogArea.RENDER.debug) SwayHitch.install(roots);
            MiniatureStats.swayTemplateBytes += tpl.size();
        } else if (p.templateBad()) {
            mesh.templateBad = true;
            MiniatureStats.swayBadCells++;
        }
        mesh.entityPlants = p.entity();
        if (p.rest() != null) {
            if (mesh.template != null) {
                long restBytes = p.rest().vertexBuffer().remaining();
                mesh.restPlants = MiniatureMesh.Buffer.upload(p.rest(), "Bettacraft miniature leaves at rest " + r.regionId); // closes the mesh data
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

    private static void draw(RenderLevelStageEvent event, ClientRegion region, TankData t, Vec3 cam, List<ChunkSectionLayer> layers, boolean noPlants,
                             boolean noSway, boolean staticLeaves) {
        BlockPos min = t.min();
        float fx = (t.sizeX() - 2 * MARGIN) / region.sizeX;
        float fy = (t.sizeY() - 2 * MARGIN) / region.sizeY;
        float fz = (t.sizeZ() - 2 * MARGIN) / region.sizeZ;
        double lx0 = min.getX() + MARGIN, ly0 = min.getY() + MARGIN, lz0 = min.getZ() + MARGIN;
        java.util.EnumMap<ChunkSectionLayer, List<MiniatureMesh.Buffer>> byLayer = new java.util.EnumMap<>(ChunkSectionLayer.class);
        List<MiniatureMesh.Buffer> entityLeaves = new ArrayList<>();
        // M79.9 (2c): the leaves after the voxels and without their polygon offset, as on 1.21.1
        List<MiniatureMesh.Buffer> leaves = new ArrayList<>();
        for (ChunkSectionLayer rt : layers) {
            List<MiniatureMesh.Buffer> l = new ArrayList<>();
            com.mojang.renderpearl.api.vertex.VertexFormat format = drawFormat(rt);
            for (var me : region.meshes.long2ObjectEntrySet()) {
                MiniatureMesh m = me.getValue();
                if (!m.formatMatches(rt, format)) {
                    // M53b: built in another vertex format (a shader pack switched on or off meanwhile): not drawn, rebuilt once
                    if (!m.formatStale) region.dirtyCells.add(me.getLongKey());
                    m.formatStale = true;
                    continue;
                }
                // M70 (P1): the leaves at rest with the cut-out layer (not while they sway on the CPU this frame), by their own box
                if (staticLeaves && rt == ChunkSectionLayer.CUTOUT && m.staticPlants != null
                        && event.getFrustum().isVisible(new AABB(lx0 + m.plantMinX * fx, ly0 + m.plantMinY * fy, lz0 + m.plantMinZ * fz,
                        lx0 + m.plantMaxX * fx, ly0 + m.plantMaxY * fy, lz0 + m.plantMaxZ * fz))) {
                    MiniatureStats.staticPlantDraws += staticPlants(m, m.entityPlants ? entityLeaves : leaves); // M79.9 (2c): the leaves without the offset
                }
                MiniatureMesh.Buffer vb = m.buffers.get(rt);
                MiniatureMesh.Buffer pb = noPlants ? null : m.plantBuffers.get(rt);
                MiniatureMesh.Buffer sb = noSway ? null : m.swayBuffers.get(rt);
                if (vb == null && pb == null && sb == null) continue;
                double x0 = min.getX() + m.minX * fx, y0 = min.getY() + Math.max(-1, m.minY) * fy, z0 = min.getZ() + m.minZ * fz;
                if (!event.getFrustum().isVisible(new AABB(x0, y0, z0, x0 + m.extent * fx + 0.1, y0 + (m.extent + 1) * fy + 0.1, z0 + m.extent * fz + 0.1))) {
                    continue;
                }
                if (vb != null) l.add(vb);
                if (pb != null) l.add(pb);
                if (sb != null) l.add(sb);
            }
            if (!l.isEmpty()) byLayer.put(rt, l);
        }
        if (!entityLeaves.isEmpty()) drawEntityLeaves(event.getModelViewMatrix(), cam, min.getX(), min.getY(), min.getZ(), fx, fy, fz, entityLeaves);
        java.util.Map<ChunkSectionLayer, List<MiniatureMesh.Buffer>> plain = leaves.isEmpty() ? null : java.util.Map.of(ChunkSectionLayer.CUTOUT, leaves);
        if (byLayer.isEmpty() && plain == null) return;
        // M79.9 (2c): the blocks at the glass lie in the plane of the water's faces and must win against them (M65): the voxels are
        // drawn with a polygon offset (OffsetPipelines; the M65 guard's "old way" without it)
        boolean offset = !org.overengineer.bettacraft.client.tank.TankWaterGeometry.oldSideInsetForTest;
        drawBuffers(event.getModelViewMatrix(), cam, min.getX(), min.getY(), min.getZ(), fx, fy, fz, byLayer, offset, plain);
    }

    /**
     * M77: the vertex format of the static leaves of the near tanks under a shader pack: the one the entity cut-out pipeline
     * takes now (Iris' extended entity format with a pack).
     */
    static com.mojang.renderpearl.api.vertex.VertexFormat entityLeafFormat() {
        com.mojang.renderpearl.api.vertex.VertexFormat f = PlantMeshRenderer.Mini.TYPE.pipeline().getVertexFormatBinding(0);
        return f != null ? f : DefaultVertexFormat.ENTITY;
    }

    /**
     * M77: the static leaves in the entity format (near tanks under a shader pack) with the entity cut-out pipeline of
     * {@link PlantMeshRenderer.Mini#TYPE}, the one the swaying leaves were drawn with before M77: the pack lights them with its
     * entity program (with the terrain program they came out lighter and paler). The transform carries the miniature's
     * position and scale (the vertices are interior-local), the rest of the state is the render type's.
     */
    static void drawEntityLeaves(org.joml.Matrix4fc view, Vec3 cam, double originX, double originY, double originZ, float fx, float fy, float fz,
                                 List<MiniatureMesh.Buffer> leaves) {
        Matrix4f full = new Matrix4f(view).translate((float) (originX - cam.x + MARGIN), (float) (originY - cam.y + MARGIN), (float) (originZ - cam.z + MARGIN))
                .scale(fx, fy, fz);
        net.minecraft.client.renderer.rendertype.PreparedRenderType type = PlantMeshRenderer.Mini.TYPE.prepare();
        var transform = RenderSystem.getDynamicUniforms().writeTransform(full, new org.joml.Vector4f(1F, 1F, 1F, 1F), new org.joml.Vector3f(), new Matrix4f());
        var prepared = new net.minecraft.client.renderer.rendertype.PreparedRenderType(type.name(), type.pipeline(), type.oitPipelineSet(), transform,
                type.scissorState(), type.textures());
        int maxIndices = 0;
        for (MiniatureMesh.Buffer b : leaves) maxIndices = Math.max(maxIndices, b.firstIndex() + b.indexCount());
        RenderSystem.AutoStorageIndexBuffer quads = RenderSystem.getSequentialBuffer(com.mojang.renderpearl.api.pipeline.PrimitiveTopology.QUADS);
        quads.getBuffer(maxIndices); // sized now, before the pass
        List<MiniatureMesh.Buffer> list = List.copyOf(leaves);
        org.overengineer.bettacraft.client.render.LevelDraws.add(pass -> {
            for (MiniatureMesh.Buffer b : list) {
                prepared.drawFromBuffer(new net.minecraft.client.renderer.StagedVertexBuffer.ExecuteInfo(b.vertices(), quads.getBuffer(), quads.type(), 0,
                        b.firstIndex(), b.indexCount(), com.mojang.renderpearl.api.pipeline.PrimitiveTopology.QUADS), pass);
            }
        });
    }

    /**
     * M52b: draws miniature buffers with the terrain pipelines, like {@code ChunkSectionsToRender}: the terrain shader computes
     * {@code Position + (ChunkPosition - CameraBlockPos) + CameraOffset}, i.e. {@code Position + chunk - camera}. M67.5: the
     * chunk position carries the camera vector in region units (whole blocks; {@link MiniatureFog#chunk}) and the model-view
     * matrix only the view, the scale and the rest of a block, so the fog sees the camera distance (in region units, with the
     * fog distances scaled to match: {@link MiniatureFog#scaled}); before, it saw the distance from the region's corner.
     */
    static void drawBuffers(org.joml.Matrix4fc view, Vec3 cam, double originX, double originY, double originZ, float fx, float fy, float fz,
                            java.util.Map<ChunkSectionLayer, List<MiniatureMesh.Buffer>> byLayer) {
        drawBuffers(view, cam, originX, originY, originZ, fx, fy, fz, byLayer, false, null);
    }

    /**
     * M79.9 (2c): {@code depthOffset}: {@code byLayer} with the polygon offset pipelines ({@link OffsetPipelines}); {@code plain}
     * (or null) after it in the same pass with the plain terrain pipelines.
     */
    static void drawBuffers(org.joml.Matrix4fc view, Vec3 cam, double originX, double originY, double originZ, float fx, float fy, float fz,
                            java.util.Map<ChunkSectionLayer, List<MiniatureMesh.Buffer>> byLayer, boolean depthOffset,
                            @org.jetbrains.annotations.Nullable java.util.Map<ChunkSectionLayer, List<MiniatureMesh.Buffer>> plain) {
        Matrix4f lin = new Matrix4f(view).scale(fx, fy, fz);
        org.joml.Vector3d offset = new org.joml.Vector3d((originX - cam.x + MARGIN) / fx, (originY - cam.y + MARGIN) / fy, (originZ - cam.z + MARGIN) / fz);
        drawAt(lin, offset, cam, (fx + fy + fz) / 3F, byLayer, depthOffset, plain);
    }

    /**
     * M79.9 (2c): the polygon offset of the miniature's blocks (the same as vanilla's layering of decals): pulls them a few depth
     * steps towards the camera, so a block at the glass wins against the water face in its plane; everything else of the miniature
     * lies at least a sixteenth of a block behind the water's faces, far beyond these few steps.
     */
    static final float GLASS_OFFSET_FACTOR = 1F, GLASS_OFFSET_UNITS = 10F; // 26.2: reversed depth (near is 1), vanilla's decal offset is +1, +10

    /**
     * M79.9 (2c), 26.1 and 26.2: the terrain pipelines of the three layers with that polygon offset (a pipeline's depth bias:
     * {@code glPolygonOffset(factor, units)} while it is bound, the same call as 1.21.1's {@code RenderSystem.polygonOffset}).
     * Built like the layers' own pipelines; Iris draws them with the shader pack's terrain programs of those
     * ({@link IrisCompat#copyPipeline}).
     */
    static final class OffsetPipelines {
        private static final com.mojang.blaze3d.pipeline.DepthStencilState DEPTH = new com.mojang.blaze3d.pipeline.DepthStencilState(
                com.mojang.blaze3d.pipeline.DepthStencilState.DEFAULT.depthTest(), true, GLASS_OFFSET_FACTOR, GLASS_OFFSET_UNITS);
        static final com.mojang.blaze3d.pipeline.RenderPipeline SOLID = copied(ChunkSectionLayer.SOLID,
                com.mojang.blaze3d.pipeline.RenderPipeline.builder(net.minecraft.client.renderer.RenderPipelines.TERRAIN_SNIPPET)
                        .withLocation(org.overengineer.bettacraft.BettaCraft.id("pipeline/miniature_solid")).withDepthStencilState(DEPTH).build());
        static final com.mojang.blaze3d.pipeline.RenderPipeline CUTOUT = copied(ChunkSectionLayer.CUTOUT,
                com.mojang.blaze3d.pipeline.RenderPipeline.builder(net.minecraft.client.renderer.RenderPipelines.TERRAIN_SNIPPET)
                        .withLocation(org.overengineer.bettacraft.BettaCraft.id("pipeline/miniature_cutout")).withShaderDefine("ALPHA_CUTOUT", 0.5F)
                        .withDepthStencilState(DEPTH).build());
        static final com.mojang.blaze3d.pipeline.RenderPipeline TRANSLUCENT = copied(ChunkSectionLayer.TRANSLUCENT,
                com.mojang.blaze3d.pipeline.RenderPipeline.builder(net.minecraft.client.renderer.RenderPipelines.TERRAIN_SNIPPET)
                        .withLocation(org.overengineer.bettacraft.BettaCraft.id("pipeline/miniature_translucent"))
                        .withColorTargetState(new com.mojang.blaze3d.pipeline.ColorTargetState(com.mojang.blaze3d.pipeline.BlendFunction.TRANSLUCENT))
                        .withShaderDefine("ALPHA_CUTOUT", 0.01F).withDepthStencilState(DEPTH).build());

        private OffsetPipelines() {}

        private static com.mojang.blaze3d.pipeline.RenderPipeline copied(ChunkSectionLayer layer, com.mojang.blaze3d.pipeline.RenderPipeline p) {
            IrisCompat.copyPipeline(layer.pipeline(), p);
            return p;
        }

        static com.mojang.blaze3d.pipeline.RenderPipeline of(ChunkSectionLayer layer) {
            return switch (layer) {
                case SOLID -> SOLID;
                case CUTOUT -> CUTOUT;
                case TRANSLUCENT -> TRANSLUCENT;
            };
        }
    }

    /** M67.5: the draw for the linear part {@code lin} and the camera vector {@code offset} (region units). */
    private static void drawAt(Matrix4f lin, org.joml.Vector3d offset, Vec3 cam, float scale, java.util.Map<ChunkSectionLayer, List<MiniatureMesh.Buffer>> byLayer,
                               boolean depthOffset, @org.jetbrains.annotations.Nullable java.util.Map<ChunkSectionLayer, List<MiniatureMesh.Buffer>> plain) {
        int test = fogModeForTest;
        if (test == 2) { // M75 dev smoke: the fog the old way (chunk at the camera's block, the whole translation in the matrix)
            int bx = net.minecraft.util.Mth.floor(cam.x), by = net.minecraft.util.Mth.floor(cam.y), bz = net.minecraft.util.Mth.floor(cam.z);
            Matrix4f old = new Matrix4f(lin).translate((float) offset.x, (float) offset.y, (float) offset.z)
                    .translate((float) (cam.x - bx), (float) (cam.y - by), (float) (cam.z - bz));
            drawWithModelView(old, bx, by, bz, byLayer, null, depthOffset, plain);
            return;
        }
        org.joml.Vector3d rest = new org.joml.Vector3d();
        int[] chunk = MiniatureFog.chunk(cam, offset, rest);
        if (test == 1) { // M75 dev smoke: the miniature without fog
            drawWithModelView(new Matrix4f(lin).translate((float) -rest.x, (float) -rest.y, (float) -rest.z), chunk[0], chunk[1], chunk[2], byLayer, MiniatureFog.none(), depthOffset, plain);
            return;
        }
        Matrix4f mv = new Matrix4f(lin).translate((float) -rest.x, (float) -rest.y, (float) -rest.z);
        drawWithModelView(mv, chunk[0], chunk[1], chunk[2], byLayer, IrisCompat.shaderPackInUse() ? null : MiniatureFog.scaled(scale), depthOffset, plain);
    }

    /**
     * The draw itself: one render pass on the main target, a terrain pipeline per layer. M52e (26.3): the terrain shader
     * reads the model-view and atlas size from {@code TerrainUniform} and the section position from {@code ChunkSection};
     * textures are uniforms of the pass and pipelines are compiled ones, as in {@code ChunkSectionsToRender$DrawSeparate}.
     */
    private static net.minecraft.client.renderer.DynamicGpuDataStorageMapped<net.minecraft.client.renderer.DynamicGpuData.ChunkSectionInfo> chunkSections;
    private static long chunkSectionsFrame = -1;

    /** M52e: the chunk section uniforms of the miniature draws (a ring buffer of its own, recycled every frame). */
    private static net.minecraft.client.renderer.DynamicGpuDataStorageMapped<net.minecraft.client.renderer.DynamicGpuData.ChunkSectionInfo> chunkSections() {
        if (chunkSections == null) chunkSections = new net.minecraft.client.renderer.DynamicGpuDataStorageMapped<>("Bettacraft miniature chunk sections",
                net.minecraft.client.renderer.DynamicGpuData.CHUNK_SECTION_UBO_SIZE, com.mojang.renderpearl.api.buffers.GpuBuffer.USAGE_UNIFORM, 8);
        long frame = org.overengineer.bettacraft.client.render.LevelDraws.frame();
        if (frame != chunkSectionsFrame) {
            chunkSectionsFrame = frame;
            chunkSections.endFrame();
        }
        return chunkSections;
    }

    static void drawWithModelView(Matrix4f mv, int chunkX, int chunkY, int chunkZ, java.util.Map<ChunkSectionLayer, List<MiniatureMesh.Buffer>> byLayer,
                                  @org.jetbrains.annotations.Nullable com.mojang.renderpearl.api.buffers.GpuBufferSlice fog) {
        drawWithModelView(mv, chunkX, chunkY, chunkZ, byLayer, fog, false, null);
    }

    /** M79.9 (2c): {@code byLayer} with the polygon offset ({@code depthOffset}), then {@code plain} (or null) without it. */
    static void drawWithModelView(Matrix4f mv, int chunkX, int chunkY, int chunkZ, java.util.Map<ChunkSectionLayer, List<MiniatureMesh.Buffer>> byLayer,
                                  @org.jetbrains.annotations.Nullable com.mojang.renderpearl.api.buffers.GpuBufferSlice fog, boolean depthOffset,
                                  @org.jetbrains.annotations.Nullable java.util.Map<ChunkSectionLayer, List<MiniatureMesh.Buffer>> plain) {
        Minecraft mc = Minecraft.getInstance();
        var atlas = mc.getTextureManager().getTexture(net.minecraft.client.renderer.texture.TextureAtlas.LOCATION_BLOCKS).getTextureView();
        var gpuData = RenderSystem.getDynamicUniforms();
        var terrain = gpuData.writeTerrainTransform(mv, atlas.getWidth(0), atlas.getHeight(0));
        // our own chunk section storage: vanilla's switches between a uniform and an instanced vertex storage (multi-draw
        // indirect) and closes the other one, which would take away vanilla's (or ours) in the middle of the frame
        var section = chunkSections().writeData(new net.minecraft.client.renderer.DynamicGpuData.ChunkSectionInfo(chunkX, chunkY, chunkZ, 1.0F));
        // M63b: Iris draws the terrain pipelines with a shader pack's programs, which take the model-view matrix and the chunk
        // offset from DynamicTransforms (ModelViewMat, ModelOffset) and ignore the terrain transform and ChunkSection: with the
        // default transforms the interior was drawn at full size at the camera (a castle in the sky) and nothing in the tank.
        // The same transform for the plain positions: mv with the camera fraction (chunk position - camera) taken back out.
        com.mojang.renderpearl.api.buffers.GpuBufferSlice irisTransforms = null;
        if (IrisCompat.shaderPackInUse()) {
            Vec3 cam = mc.gameRenderer.mainCamera().position();
            Matrix4f full = new Matrix4f(mv).translate((float) (chunkX - cam.x), (float) (chunkY - cam.y), (float) (chunkZ - cam.z));
            irisTransforms = gpuData.writeTransform(full, new org.joml.Vector4f(1F, 1F, 1F, 1F), new org.joml.Vector3f(), new Matrix4f());
        }
        var iris = irisTransforms;
        int maxIndices = 0;
        for (List<MiniatureMesh.Buffer> l : byLayer.values()) for (MiniatureMesh.Buffer b : l) maxIndices = Math.max(maxIndices, b.firstIndex() + b.indexCount());
        if (plain != null) for (List<MiniatureMesh.Buffer> l : plain.values()) for (MiniatureMesh.Buffer b : l) maxIndices = Math.max(maxIndices, b.firstIndex() + b.indexCount());
        RenderSystem.AutoStorageIndexBuffer quads = RenderSystem.getSequentialBuffer(com.mojang.renderpearl.api.pipeline.PrimitiveTopology.QUADS);
        quads.getBuffer(maxIndices); // sized now, before the pass (a later tank may grow it again: the op takes the current one)
        var sampler = RenderSystem.getSamplerCache().getSampler(com.mojang.renderpearl.api.textures.AddressMode.CLAMP_TO_EDGE,
                com.mojang.renderpearl.api.textures.AddressMode.CLAMP_TO_EDGE, com.mojang.renderpearl.api.textures.FilterMode.LINEAR,
                com.mojang.renderpearl.api.textures.FilterMode.LINEAR, true);
        // M52e: a draw op (into the main pass of 26.3, see LevelDraws); everything above is uploaded before the pass
        var lightmap = mc.gameRenderer.lightmap();
        var lightSampler = RenderSystem.getSamplerCache().getClampToEdge(com.mojang.renderpearl.api.textures.FilterMode.LINEAR);
        org.overengineer.bettacraft.client.render.LevelDraws.add(pass -> {
            if (iris == null) {
                pass.setUniform("TerrainUniform", terrain);
                pass.setUniform("ChunkSection", section);
            } else {
                pass.setUniform("DynamicTransforms", iris);
            }
            if (fog != null) pass.setUniform("Fog", fog); // M67.5: the frame's fog scaled to region units
            pass.setUniform("Sampler0", atlas, sampler);
            pass.setUniform("Sampler2", lightmap, lightSampler);
            pass.setIndexBuffer(quads.getBuffer(), quads.type());
            for (int round = 0; round < 2; round++) {
                java.util.Map<ChunkSectionLayer, List<MiniatureMesh.Buffer>> map = round == 0 ? byLayer : plain;
                if (map == null) continue;
                boolean off = round == 0 && depthOffset;
                for (var e : map.entrySet()) {
                    var pipeline = iris != null ? (off ? OffsetPipelines.block(e.getKey()) : blockPipeline(e.getKey()))
                            : off ? OffsetPipelines.terrain(e.getKey()) : e.getKey().pipeline(false);
                    pass.setPipeline(RenderSystem.getCompiledPipeline(pipeline));
                    for (MiniatureMesh.Buffer b : e.getValue()) {
                        pass.setVertexBuffer(0, b.vertices().slice());
                        pass.drawIndexed(b.indexCount(), 1, b.firstIndex(), 0, 0);
                    }
                }
            }
        });
    }

    /**
     * M63c: the pipeline of a layer while an Iris shader pack is in use: the block pipelines (moving and falling blocks:
     * {@code DynamicTransforms}, no chunk sections), not the terrain ones. Iris 1.11.7 (26.3) draws the terrain pipelines
     * outside its own chunk rendering (Sodium does that) so that only the depth of our draws reached the pack: with BSL the miniature
     * was a black, dark blue or bright green cut-out of its tank (the floor, the plants and every block alike), and a colour
     * modulator changed nothing. The block pipelines take the same vertices and the same transform (the one Iris reads
     * anyway, see the M63b note in drawWithModelView) and come out in colour with every pack.
     */
    /**
     * M67.5 (point 16): the vertex format of the pipeline that draws {@code layer} now: with a shader pack the block pipeline
     * ({@link #blockPipeline}), else the terrain one. The meshes were checked against the terrain layer's format only. Iris
     * extends the block format when a pack is switched on in a running game but the terrain layer keeps its format, so every
     * mesh built after the switch (block format, extended) looked stale against it: it was rebuilt and never drawn, and the
     * miniatures, their substrate and decor stayed away (fine with the pack active from the start, both formats extended then).
     */
    private static com.mojang.renderpearl.api.vertex.VertexFormat drawFormat(ChunkSectionLayer layer) {
        if (IrisCompat.shaderPackInUse()) {
            com.mojang.renderpearl.api.vertex.VertexFormat f = blockPipeline(layer).getVertexFormatBinding(0);
            if (f != null) return f;
        }
        return layer.vertexFormat();
    }

    /**
     * M79.9 (2c): the polygon offset of the miniature's blocks (vanilla's layering of decals): pulls them a few depth steps towards
     * the camera, so a block at the glass wins against the water face in its plane; everything else of the miniature lies at least a
     * sixteenth of a block behind the water's faces, far beyond these few steps. 26.3: reversed depth (near is 1), so +1, +10.
     */
    static final float GLASS_OFFSET_FACTOR = 1F, GLASS_OFFSET_UNITS = 10F;

    /**
     * M79.9 (2c), 26.3: the miniature's pipelines (the terrain ones, and the block ones under Iris) with that polygon offset in their
     * depth-stencil state ({@code glPolygonOffset(factor, units)} while they are bound), built like vanilla's; Iris draws them with
     * the shader pack's programs of those ({@link IrisCompat#copyPipeline}).
     */
    static final class OffsetPipelines {
        private static final com.mojang.renderpearl.api.pipeline.DepthStencilState DEPTH = new com.mojang.renderpearl.api.pipeline.DepthStencilState(
                com.mojang.renderpearl.api.pipeline.DepthStencilState.DEFAULT.depthTest(), true, GLASS_OFFSET_FACTOR, GLASS_OFFSET_UNITS);
        private static final java.util.EnumMap<ChunkSectionLayer, com.mojang.renderpearl.api.pipeline.RenderPipeline> TERRAIN = new java.util.EnumMap<>(ChunkSectionLayer.class);
        private static final java.util.EnumMap<ChunkSectionLayer, com.mojang.renderpearl.api.pipeline.RenderPipeline> BLOCK = new java.util.EnumMap<>(ChunkSectionLayer.class);

        static {
            for (ChunkSectionLayer layer : ChunkSectionLayer.values()) {
                TERRAIN.put(layer, make(net.minecraft.client.renderer.RenderPipelines.TERRAIN_SNIPPET, "terrain", layer, layer.pipeline(false)));
                BLOCK.put(layer, make(net.minecraft.client.renderer.RenderPipelines.BLOCK_SNIPPET, "block", layer, blockPipeline(layer)));
            }
        }

        private OffsetPipelines() {}

        private static com.mojang.renderpearl.api.pipeline.RenderPipeline make(com.mojang.renderpearl.api.pipeline.RenderPipeline.Snippet snippet, String kind,
                                                                             ChunkSectionLayer layer, com.mojang.renderpearl.api.pipeline.RenderPipeline like) {
            var b = com.mojang.renderpearl.api.pipeline.RenderPipeline.builder(snippet)
                    .withLocation(org.overengineer.bettacraft.BettaCraft.id("pipeline/miniature_" + kind + "_" + layer.label()));
            switch (layer) {
                case SOLID -> b.withColorTargetState(com.mojang.renderpearl.api.pipeline.ColorTargetState.DEFAULT);
                case CUTOUT -> b.withShaderDefine("ALPHA_CUTOUT", 0.5F).withColorTargetState(com.mojang.renderpearl.api.pipeline.ColorTargetState.DEFAULT);
                default -> b.withShaderDefine("ALPHA_CUTOUT", 0.1F)
                        .withColorTargetState(new com.mojang.renderpearl.api.pipeline.ColorTargetState(com.mojang.renderpearl.api.pipeline.BlendFunction.TRANSLUCENT));
            }
            var p = b.withDepthStencilState(DEPTH).build();
            IrisCompat.copyPipeline(like, p);
            return p;
        }

        static com.mojang.renderpearl.api.pipeline.RenderPipeline terrain(ChunkSectionLayer layer) {
            return TERRAIN.get(layer);
        }

        static com.mojang.renderpearl.api.pipeline.RenderPipeline block(ChunkSectionLayer layer) {
            return BLOCK.get(layer);
        }
    }

    private static com.mojang.renderpearl.api.pipeline.RenderPipeline blockPipeline(ChunkSectionLayer layer) {
        return switch (layer) {
            case SOLID -> net.minecraft.client.renderer.RenderPipelines.SOLID_BLOCK;
            case CUTOUT -> net.minecraft.client.renderer.RenderPipelines.CUTOUT_BLOCK;
            default -> net.minecraft.client.renderer.RenderPipelines.TRANSLUCENT_BLOCK;
        };
    }

    /**
     * M70 (P4): the Iris shadow pass ({@code view} its model-view matrix, camera-relative like the main pass): the leaves
     * ({@code leaves}; M77: as patched, swaying near) and the swaying foreign water plants at rest ({@code sway}) of a tank from
     * their static buffers, without a frustum (a tank out of view may cast a shadow into it). Returns the plants drawn. 26.3: the same draw as the
     * cells ({@link #drawBuffers}, blaze3d only); outside the main pass it gets a pass of its own like the CPU shadow batches.
     */
    static int drawShadowStatic(ClientRegion region, TankData t, Vec3 cam, Matrix4f view, boolean leaves, boolean sway) {
        BlockPos min = t.min();
        float fx = (t.sizeX() - 2 * MARGIN) / region.sizeX;
        float fy = (t.sizeY() - 2 * MARGIN) / region.sizeY;
        float fz = (t.sizeZ() - 2 * MARGIN) / region.sizeZ;
        int plants = 0;
        java.util.EnumMap<ChunkSectionLayer, List<MiniatureMesh.Buffer>> byLayer = new java.util.EnumMap<>(ChunkSectionLayer.class);
        List<MiniatureMesh.Buffer> entityLeaves = new ArrayList<>();
        for (ChunkSectionLayer rt : OPAQUE) {
            com.mojang.renderpearl.api.vertex.VertexFormat format = drawFormat(rt);
            List<MiniatureMesh.Buffer> l = new ArrayList<>();
            for (MiniatureMesh m : region.meshes.values()) {
                if (!m.formatMatches(rt, format)) continue;
                if (leaves && rt == ChunkSectionLayer.CUTOUT && m.staticPlants != null) {
                    // M77: as before M77 the shader pack's shadow of the near leaves is cast by the leaves at rest, in the block
                    // format with the terrain shadow program (the pack shades the swaying leaves with it: the look of 1.64 under
                    // BSL); without a rest copy the cell's own leaves
                    if (m.restPlants != null) {
                        l.add(m.restPlants);
                        MiniatureStats.staticPlantDrawsShadow++;
                    } else {
                        MiniatureStats.staticPlantDrawsShadow += staticPlants(m, m.entityPlants ? entityLeaves : l);
                    }
                    plants += m.rootKeys.length;
                }
                MiniatureMesh.Buffer sb = sway ? m.swayBuffers.get(rt) : null;
                if (sb != null) l.add(sb);
            }
            if (!l.isEmpty()) byLayer.put(rt, l);
        }
        if (!entityLeaves.isEmpty()) drawEntityLeaves(view, cam, min.getX(), min.getY(), min.getZ(), fx, fy, fz, entityLeaves);
        if (!byLayer.isEmpty()) drawBuffers(view, cam, min.getX(), min.getY(), min.getZ(), fx, fy, fz, byLayer);
        return plants;
    }

    /** The leaves of a cell into a draw list: the whole buffer, one draw (M77: swaying or not). Returns the draws. */
    private static int staticPlants(MiniatureMesh m, List<MiniatureMesh.Buffer> out) {
        out.add(m.staticPlants);
        return 1;
    }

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
        drawTravelling(region, new Travelling(t, origin, pose), new Matrix4f(RenderSystem.getModelViewMatrixCopy()), LAYERS);
    }

    /** M32 part b: a travelling tank's meshes at its recorded pose (no culling per mesh: the pose is not the world's). */
    private static void drawTravelling(ClientRegion region, Travelling tr, Matrix4f modelView, List<ChunkSectionLayer> layers) {
        TankData t = tr.tank();
        BlockPos min = t.min(), o = tr.origin();
        float fx = (t.sizeX() - 2 * MARGIN) / region.sizeX;
        float fy = (t.sizeY() - 2 * MARGIN) / region.sizeY;
        float fz = (t.sizeZ() - 2 * MARGIN) / region.sizeZ;
        java.util.EnumMap<ChunkSectionLayer, List<MiniatureMesh.Buffer>> byLayer = new java.util.EnumMap<>(ChunkSectionLayer.class);
        for (ChunkSectionLayer rt : layers) {
            List<MiniatureMesh.Buffer> l = new ArrayList<>();
            com.mojang.renderpearl.api.vertex.VertexFormat format = drawFormat(rt);
            for (var me : region.meshes.long2ObjectEntrySet()) {
                MiniatureMesh m = me.getValue();
                if (!m.formatMatches(rt, format)) {
                    if (!m.formatStale) region.dirtyCells.add(me.getLongKey());
                    m.formatStale = true;
                    continue;
                }
                for (MiniatureMesh.Buffer vb : new MiniatureMesh.Buffer[]{m.buffers.get(rt), m.plantBuffers.get(rt), m.swayBuffers.get(rt)}) {
                    if (vb != null) l.add(vb);
                }
            }
            if (!l.isEmpty()) byLayer.put(rt, l);
        }
        if (byLayer.isEmpty()) return;
        // the pose is camera-relative at the controller block (pose = T(c) * L): L * (s * p + t) + c = L * s * (p + (t + L^-1 c) / s);
        // M67.5: the camera vector in region units goes to the chunk position (see drawBuffers), the rotation stays in the matrix
        Matrix4f pose = new Matrix4f(tr.pose());
        org.joml.Vector3f c = pose.getTranslation(new org.joml.Vector3f());
        Matrix4f rot = new Matrix4f(pose).setTranslation(0, 0, 0);
        new Matrix4f(rot).invert().transformDirection(c);
        float tx = min.getX() - o.getX() + MARGIN, ty = min.getY() - o.getY() + MARGIN, tz = min.getZ() - o.getZ() + MARGIN;
        Matrix4f lin = new Matrix4f(modelView).mul(rot).scale(fx, fy, fz);
        org.joml.Vector3d offset = new org.joml.Vector3d((tx + c.x) / fx, (ty + c.y) / fy, (tz + c.z) / fz);
        drawAt(lin, offset, Minecraft.getInstance().gameRenderer.mainCamera().position(), (fx + fy + fz) / 3F, byLayer, false, null);
    }

    /** Releases everything of a region (render thread). */
    static void release(ClientRegion region) {
        region.close();
    }
}
