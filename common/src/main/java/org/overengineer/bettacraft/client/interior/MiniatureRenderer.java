package org.overengineer.bettacraft.client.interior;

import net.minecraft.client.renderer.chunk.ChunkSectionLayer;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.ByteBufferBuilder;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.MeshData;
import com.mojang.blaze3d.vertex.PoseStack;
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
import net.minecraft.client.renderer.block.BlockRenderDispatcher;
import net.minecraft.client.renderer.block.model.BlockStateModel;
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
 *     the stage of every tank's plants (sway, static, voxel; {@link PlantStages}), the vertex budget of the sway stage and
 *     the VRAM budget of the static leaves are decided once per frame, nearest tanks first ({@link #prepare}). A tank whose
 *     sections the world renderer did not draw is left out ({@link MiniatureOcclusion}).</li>
 * </ul>
 */
public final class MiniatureRenderer {
    static final Logger LOGGER = LoggerFactory.getLogger("bettacraft/miniature");
    private static final List<ChunkSectionLayer> OPAQUE = List.of(ChunkSectionLayer.SOLID, ChunkSectionLayer.CUTOUT);
    private static final List<ChunkSectionLayer> LAYERS = List.of(ChunkSectionLayer.SOLID, ChunkSectionLayer.CUTOUT, ChunkSectionLayer.TRANSLUCENT);
    /** Keeps the miniature 0.5 px inside the glass. */
    static final float MARGIN = 0.5F / 16F;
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

    private record Result(int regionId, long cell, int generation, Map<ChunkSectionLayer, MeshData> data, Map<ChunkSectionLayer, MeshData> plantData,
                          Map<ChunkSectionLayer, MeshData> swayData, MiniatureSway.Data sway, int plantLevel, int plantRoots,
                          MiniaturePlants.CellPlants plants, List<ByteBufferBuilder> memory, int quads, int blocks, long workerNanos,
                          int minX, int minY, int minZ) {
        void free() {
            for (ByteBufferBuilder m : memory) m.close();
        }
    }

    /** M32 part b: a travelling tank drawn this frame by its block entity renderer (pose at its controller block). */
    private record Travelling(TankData tank, BlockPos origin, Matrix4f pose) {}

    private static final List<Travelling> TRAVELLING = new java.util.ArrayList<>();

    /** M70: a tank of this frame's main pass, nearest first. */
    private record Frame(ClientRegion region, TankData tank, double edge, boolean visible) {}

    private static final List<Frame> FRAMES = new ArrayList<>();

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
        boolean opaque = stage == RenderLevelStageEvent.Stage.AFTER_BLOCK_ENTITIES;
        if (!opaque && stage != RenderLevelStageEvent.Stage.AFTER_TRANSLUCENT_BLOCKS) return;
        boolean shadow = IrisCompat.renderingShadowPass();
        if (!opaque && shadow) return;
        if (shadow) MiniatureStats.opaqueStagesInShadow++;
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || hiddenForTest) return;
        long t0 = System.nanoTime();
        Vec3 cam = event.getCamera().position();
        double maxDist = ClientConfig.MINIATURE_RENDER_DISTANCE.get();
        boolean main = opaque && !shadow;
        float time = mc.level.getGameTime() + event.getPartialTick().getGameTimeDeltaPartialTick(false);
        if (main) prepare(mc, event, cam, maxDist);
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
                if (region.plantStage == PlantStages.SWAY) MiniaturePlants.draw(event.getPoseStack(), cam, region, t, buffers, time, event.getFrustum());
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
            MiniaturePlants.endFrame(mc.renderBuffers().bufferSource());
            if (MiniatureStats.cpuSwayVerticesMain > 0) mc.renderBuffers().bufferSource().endBatch(PlantMeshRenderer.Mini.TYPE);
        }
        long dt = System.nanoTime() - t0;
        lastFrameNanos = main ? dt : lastFrameNanos + dt;
        if (!shadow) MiniatureStats.miniatureNanosTotal += dt;
        if (main) MiniatureStats.frames++;
    }

    /**
     * M70: the main pass decides for every tank in range, nearest first: its light (rebuild on a change), the plant resources
     * it keeps (hysteresis, {@link PlantStages#resourceLevel}) within the VRAM budget, what is (re)built, whether it is in
     * view (frustum, occlusion), and the stage of its plants with the vertex budget of the sway stage.
     */
    private static void prepare(Minecraft mc, RenderLevelStageEvent event, Vec3 cam, double maxDist) {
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
        MiniatureStats.tanksOverVertexBudget = 0;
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
        // P2, P3: the stages; the sway stage within the vertex budget, by plants nearest first: a big tank
        // sways where the camera is, the rest of it stays static (only tanks in view count)
        // entries: frame index, cell key (or -1: the tank's foreign swaying plants), plant index, vertices, distance bits
        List<long[]> entries = new ArrayList<>();
        for (int i = 0; i < n; i++) {
            Frame f = FRAMES.get(i);
            ClientRegion r = f.region();
            for (MiniatureMesh m : r.meshes.values()) {
                m.swayNow = false;
                java.util.Arrays.fill(m.swayPlant, false);
            }
            int built = MiniaturePlants.builtLevel(r);
            int st = PlantStages.stage(f.edge(), sway, mesh);
            if (st == PlantStages.SWAY && (built < 2 || r.plantLevel < 2)) st = PlantStages.STATIC;
            if (st == PlantStages.STATIC && (built < 1 || r.plantLevel < 1)) st = PlantStages.VOXEL;
            r.plantStage = st;
            double limit = Math.max(sway, swayForeign);
            r.swayFade = PlantStages.fade(f.edge(), limit);
            r.coralFade = PlantStages.coralFade(f.edge(), sway);
            int foreign = MiniatureSway.vertices(r);
            r.swaying = swayForeign > 0 && f.edge() <= swayForeign && foreign > 0;
            if (!f.visible()) continue;
            if (r.swaying) entries.add(new long[] {i, -1, 0, foreign, Double.doubleToLongBits(f.edge())});
            if (st != PlantStages.SWAY) continue;
            TankData t = f.tank();
            BlockPos min = t.min();
            float fx = (t.sizeX() - 2 * MARGIN) / r.sizeX, fy = (t.sizeY() - 2 * MARGIN) / r.sizeY, fz = (t.sizeZ() - 2 * MARGIN) / r.sizeZ;
            double ox = min.getX() + MARGIN, oy = min.getY() + MARGIN, oz = min.getZ() + MARGIN;
            for (var e : r.meshes.long2ObjectEntrySet()) {
                MiniatureMesh m = e.getValue();
                if (m.cpu == null) continue;
                for (int j = 0; j < m.cpu.length; j++) {
                    AABB b = m.cpu[j].box;
                    double d = PlantStages.distanceToBox(cam.x, cam.y, cam.z, ox + b.minX * fx, oy + b.minY * fy, oz + b.minZ * fz,
                            ox + b.maxX * fx, oy + b.maxY * fy, oz + b.maxZ * fz);
                    entries.add(new long[] {i, e.getLongKey(), j, m.cpu[j].vertices(), Double.doubleToLongBits(d)});
                }
            }
        }
        entries.sort(java.util.Comparator.comparingDouble(a -> Double.longBitsToDouble(a[4])));
        int[] cost = new int[entries.size()];
        for (int k = 0; k < cost.length; k++) cost[k] = (int) entries.get(k)[3];
        boolean[] fit = PlantStages.vertexBudget(cost, ClientConfig.plantVertexBudget());
        boolean[] anySway = new boolean[n], foreignFits = new boolean[n];
        for (int k = 0; k < cost.length; k++) {
            long[] e = entries.get(k);
            if (!fit[k]) continue;
            int i = (int) e[0];
            if (e[1] == -1) {
                foreignFits[i] = true;
            } else {
                MiniatureMesh m = FRAMES.get(i).region().meshes.get(e[1]);
                m.swayPlant[(int) e[2]] = true;
                m.swayNow = true;
                anySway[i] = true;
            }
        }
        for (int i = 0; i < n; i++) {
            Frame f = FRAMES.get(i);
            ClientRegion r = f.region();
            if (!foreignFits[i]) r.swaying = false;
            if (r.plantStage == PlantStages.SWAY && !anySway[i]) {
                r.plantStage = PlantStages.STATIC;
                if (f.visible()) MiniatureStats.tanksOverVertexBudget++;
            }
            int plants = MiniaturePlants.plantCount(r);
            r.shadowCandidate = f.edge() <= PlantMeshRenderer.SHADOW_DISTANCE && (r.plantStage != PlantStages.VOXEL && plants > 0 || MiniatureSway.vertices(r) > 0);
            if (r.shadowCandidate) MiniaturePlants.shadowCandidate(r, f.tank(), r.plantStage == PlantStages.SWAY);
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
     * light later) stayed dark for good when the three checked blocks were lit already (the dark floor stripes).
     */
    private static int lightKey(Minecraft mc, TankData t, ClientRegion region) {
        BlockPos c = t.min().offset(t.sizeX() / 2, t.sizeY() / 2, t.sizeZ() / 2);
        long now = mc.level.getGameTime();
        if (region.lightHashAt < 0 || now - region.lightHashAt >= 20 || now < region.lightHashAt) {
            region.lightHashAt = now;
            region.lightHash = lightHash(mc, t);
        }
        return mc.level.getBrightness(LightLayer.BLOCK, c) * 31 + mc.level.getBrightness(LightLayer.SKY, c)
                + mc.level.getBrightness(LightLayer.BLOCK, t.min()) * 961 + mc.level.getBrightness(LightLayer.SKY, t.max()) * 29791
                + region.lightHash * 923521;
    }

    /** M30 part b: a hash of the block and sky light of all tank blocks. */
    static int lightHash(Minecraft mc, TankData t) {
        int h = 1;
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
        BlockPos min = t.min();
        for (int y = 0; y < t.sizeY(); y++)
            for (int z = 0; z < t.sizeZ(); z++)
                for (int x = 0; x < t.sizeX(); x++) {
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
                    t.sizeX(), t.sizeY(), t.sizeZ(), light, cells);
            int id = region.id;
            Builders out = new Builders(plantLevel >= 1);
            POOL.execute(() -> {
                try {
                    DONE.add(build(id, cell, gen, map, getter, out, plantLevel, shade));
                } catch (Throwable e) {
                    org.overengineer.bettacraft.debug.LogArea.RENDER.errorThrottled("mesh_job", "Miniature mesh job failed for region {} cell {}", id, cell, e); // M57
                    DONE.add(new Result(id, cell, gen, Map.of(), Map.of(), Map.of(), null, 0, 0, null, out.memory(), 0, 0, 0, 0, 0, 0));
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
        /** M70: the leaves at rest of the mesh plants rooted in the cell (plant level 1 and up), or null. */
        final ByteBufferBuilder staticMemory;
        final BufferBuilder staticBuilder;

        Builders(boolean staticPlants) {
            for (ChunkSectionLayer layer : LAYERS) {
                add(memory, builders, layer, 1 << 16);
                add(plantMemory, plantBuilders, layer, 1 << 12);
                add(swayMemory, swayBuilders, layer, 1 << 12);
            }
            staticMemory = staticPlants ? new ByteBufferBuilder(1 << 12) : null;
            staticBuilder = staticPlants ? new BufferBuilder(staticMemory, VertexFormat.Mode.QUADS, DefaultVertexFormat.BLOCK) : null;
        }

        private static void add(Map<ChunkSectionLayer, ByteBufferBuilder> mems, Map<ChunkSectionLayer, BufferBuilder> bbs, ChunkSectionLayer layer, int size) {
            ByteBufferBuilder mem = new ByteBufferBuilder(size);
            mems.put(layer, mem);
            bbs.put(layer, new BufferBuilder(mem, VertexFormat.Mode.QUADS, DefaultVertexFormat.BLOCK));
        }

        List<ByteBufferBuilder> memory() {
            List<ByteBufferBuilder> all = new ArrayList<>(memory.values());
            all.addAll(plantMemory.values());
            all.addAll(swayMemory.values());
            if (staticMemory != null) all.add(staticMemory);
            return all;
        }
    }

    /**
     * Worker thread: meshes all blocks of one cell into the builders made for it on the render thread. M70: with
     * {@code plantLevel} 1 also the leaves of the mesh plants rooted in the cell (static, {@link MiniaturePlants#buildCell};
     * {@code shade} bakes the entity light directions in), with 2 their meshes for the sway stage too.
     */
    private static Result build(int regionId, long cell, int gen, Long2ObjectOpenHashMap<InteriorSnapshot.Section> map, RegionBlockGetter getter,
                                Builders out, int plantLevel, boolean shade) {
        long t0 = System.nanoTime();
        BlockRenderDispatcher brd = Minecraft.getInstance().getBlockRenderer();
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
        for (InteriorSnapshot.Section s : list) {
            boolean floor = s.sy() == InteriorSnapshot.FLOOR_SY;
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
                    BlockStateModel model = brd.getBlockModel(state);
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
                    java.util.function.Function<ChunkSectionLayer, com.mojang.blaze3d.vertex.VertexConsumer> buffers =
                            rt -> bbs.get(LAYERS.contains(rt) ? rt : ChunkSectionLayer.TRANSLUCENT);
                    if (sway) {
                        // the swaying copy (everything but the translucent parts, drawn with their sway)
                        MiniatureSway.Capture cap = capture;
                        ps.pushPose();
                        ps.translate(lx, ly, lz);
                        rand.setSeed(state.getSeed(pos));
                        org.overengineer.bettacraft.platform.client.ClientPlatform.get().tesselate(state, pos, getter, ps,
                                rt -> rt == ChunkSectionLayer.TRANSLUCENT ? com.mojang.blaze3d.vertex.VertexMultiConsumer.create() : cap, true, rand, md, null);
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
        if (plantLevel >= 1 && !roots.isEmpty() && out.staticBuilder != null) plants = MiniaturePlants.buildCell(roots, getter, plantLevel, shade, out.staticBuilder);
        return new Result(regionId, cell, gen, data, plantData, swayStatic, swayData != null && swayData.quads() > 0 ? swayData : null, plantLevel,
                roots.size(), plants, mem, quads, blocks, System.nanoTime() - t0, cx * 32, cy * 32 - InteriorRegion.BASE_Y, cz * 32);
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
            } finally {
                r.free();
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
        mesh.swayPlant = new boolean[p.keys().length];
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
        mesh.staticPlants = MiniatureMesh.Buffer.upload(p.data(), "Bettacraft miniature plants " + r.regionId); // closes the mesh data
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
        List<MiniatureMesh.Buffer> todo = new ArrayList<>();
        java.util.EnumMap<ChunkSectionLayer, List<MiniatureMesh.Buffer>> byLayer = new java.util.EnumMap<>(ChunkSectionLayer.class);
        for (ChunkSectionLayer rt : layers) {
            List<MiniatureMesh.Buffer> l = new ArrayList<>();
            com.mojang.blaze3d.vertex.VertexFormat format = rt.pipeline().getVertexFormat();
            for (var me : region.meshes.long2ObjectEntrySet()) {
                MiniatureMesh m = me.getValue();
                if (!m.formatMatches(rt, format)) {
                    // M53b: built in another vertex format (a shader pack switched on or off meanwhile): not drawn, rebuilt once
                    if (!m.formatStale) region.dirtyCells.add(me.getLongKey());
                    m.formatStale = true;
                    continue;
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
            // M70 (P1): the leaves at rest of the cells in view (their own bounds: they may reach out of the cell), with the cut-out layer
            if (staticLeaves && rt == ChunkSectionLayer.CUTOUT) addStaticLeaves(event.getFrustum(), region, t, fx, fy, fz, format, l);
            if (!l.isEmpty()) byLayer.put(rt, l);
        }
        if (byLayer.isEmpty()) return;
        drawBuffers(event.getModelViewMatrix(), cam, min.getX(), min.getY(), min.getZ(), fx, fy, fz, byLayer);
    }

    /** M70 (P1): the static leaf buffers of the cells in view, without the plants swaying on the CPU this frame. */
    private static void addStaticLeaves(Frustum frustum, ClientRegion region, TankData t, float fx, float fy, float fz,
                                        com.mojang.blaze3d.vertex.VertexFormat format, List<MiniatureMesh.Buffer> out) {
        BlockPos min = t.min();
        double x0 = min.getX() + MARGIN, y0 = min.getY() + MARGIN, z0 = min.getZ() + MARGIN;
        for (MiniatureMesh m : region.meshes.values()) {
            if (m.staticPlants == null) continue;
            if (!m.staticPlants.format().equals(format)) continue; // the cell is rebuilt (formatMatches)
            if (!frustum.isVisible(new AABB(x0 + m.plantMinX * fx, y0 + m.plantMinY * fy, z0 + m.plantMinZ * fz,
                    x0 + m.plantMaxX * fx, y0 + m.plantMaxY * fy, z0 + m.plantMaxZ * fz))) continue;
            MiniatureStats.staticPlantDraws += staticPlants(m, true, out);
        }
    }

    /**
     * M70: the static leaves of a cell: the whole buffer, or with {@code skipSwaying} and plants swaying on the CPU this frame
     * only the quads of the others (the plants lie one after the other in the buffer, so these are a few index ranges of the
     * shared quad index buffer, drawn with a first index like the 1.21.1 draw elements offset). Returns the draws added.
     */
    private static int staticPlants(MiniatureMesh m, boolean skipSwaying, List<MiniatureMesh.Buffer> out) {
        if (!skipSwaying || !m.swayNow) {
            out.add(m.staticPlants);
            return 1;
        }
        int draws = 0, from = -1, to = -1;
        for (int j = 0; j <= m.swayPlant.length; j++) {
            boolean stat = j < m.swayPlant.length && !m.swayPlant[j] && m.rootQuadCount[j] > 0;
            if (stat) {
                if (from < 0) from = m.rootQuadStart[j];
                to = m.rootQuadStart[j] + m.rootQuadCount[j];
            } else if (j == m.swayPlant.length || m.swayPlant[j]) {
                if (from >= 0 && to > from) {
                    out.add(m.staticPlants.range(from, to));
                    draws++;
                }
                from = -1;
            }
        }
        return draws;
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
        Matrix4f lin = new Matrix4f(view).scale(fx, fy, fz);
        org.joml.Vector3d offset = new org.joml.Vector3d((originX - cam.x + MARGIN) / fx, (originY - cam.y + MARGIN) / fy, (originZ - cam.z + MARGIN) / fz);
        drawAt(lin, offset, cam, (fx + fy + fz) / 3F, byLayer);
    }

    /** M67.5: the draw for the linear part {@code lin} and the camera vector {@code offset} (region units). */
    private static void drawAt(Matrix4f lin, org.joml.Vector3d offset, Vec3 cam, float scale, java.util.Map<ChunkSectionLayer, List<MiniatureMesh.Buffer>> byLayer) {
        int test = fogModeForTest;
        if (test == 2) { // M75 test: the fog the old way (chunk position at the camera's block, the region corner in the matrix)
            int bx = net.minecraft.util.Mth.floor(cam.x), by = net.minecraft.util.Mth.floor(cam.y), bz = net.minecraft.util.Mth.floor(cam.z);
            Matrix4f old = new Matrix4f(lin).translate((float) offset.x, (float) offset.y, (float) offset.z)
                    .translate((float) (cam.x - bx), (float) (cam.y - by), (float) (cam.z - bz));
            drawWithModelView(old, bx, by, bz, byLayer, null);
            return;
        }
        org.joml.Vector3d rest = new org.joml.Vector3d();
        int[] chunk = MiniatureFog.chunk(cam, offset, rest);
        if (test == 1) { // M75 test: no fog at all
            Matrix4f mv = new Matrix4f(lin).translate((float) -rest.x, (float) -rest.y, (float) -rest.z);
            drawWithModelView(mv, chunk[0], chunk[1], chunk[2], byLayer, MiniatureFog.none());
            return;
        }
        Matrix4f mv = new Matrix4f(lin).translate((float) -rest.x, (float) -rest.y, (float) -rest.z);
        drawWithModelView(mv, chunk[0], chunk[1], chunk[2], byLayer, IrisCompat.shaderPackInUse() ? null : MiniatureFog.scaled(scale));
    }

    /** The draw itself: one render pass on the main target, a terrain pipeline per layer. */
    static void drawWithModelView(Matrix4f mv, int chunkX, int chunkY, int chunkZ, java.util.Map<ChunkSectionLayer, List<MiniatureMesh.Buffer>> byLayer,
                                  @org.jetbrains.annotations.Nullable com.mojang.blaze3d.buffers.GpuBufferSlice fog) {
        Minecraft mc = Minecraft.getInstance();
        var atlas = mc.getTextureManager().getTexture(net.minecraft.client.renderer.texture.TextureAtlas.LOCATION_BLOCKS).getTextureView();
        var section = RenderSystem.getDynamicUniforms().writeChunkSections(new net.minecraft.client.renderer.DynamicUniforms.ChunkSectionInfo(
                mv, chunkX, chunkY, chunkZ, 1.0F, atlas.getWidth(0), atlas.getHeight(0)))[0];
        // M63b: Iris draws the terrain pipelines with a shader pack's programs, which take the model-view matrix and the chunk
        // offset from DynamicTransforms (ModelViewMat, ModelOffset) and ignore ChunkSection: with the default transforms the
        // interior was drawn at full size at the camera (a castle in the sky) and nothing in the tank. The same transform as
        // ChunkSection's, for the plain positions: mv with the camera fraction (chunk position - camera) taken back out.
        com.mojang.blaze3d.buffers.GpuBufferSlice irisTransforms = null;
        if (IrisCompat.shaderPackInUse()) {
            Vec3 cam = mc.gameRenderer.getMainCamera().position();
            Matrix4f full = new Matrix4f(mv).translate((float) (chunkX - cam.x), (float) (chunkY - cam.y), (float) (chunkZ - cam.z));
            irisTransforms = RenderSystem.getDynamicUniforms().writeTransform(full, new org.joml.Vector4f(1F, 1F, 1F, 1F), new org.joml.Vector3f(),
                    new Matrix4f());
        }
        int maxIndices = 0;
        for (List<MiniatureMesh.Buffer> l : byLayer.values()) for (MiniatureMesh.Buffer b : l) maxIndices = Math.max(maxIndices, b.firstIndex() + b.indexCount());
        RenderSystem.AutoStorageIndexBuffer quads = RenderSystem.getSequentialBuffer(VertexFormat.Mode.QUADS);
        com.mojang.blaze3d.buffers.GpuBuffer indices = quads.getBuffer(maxIndices);
        var target = mc.getMainRenderTarget();
        try (com.mojang.blaze3d.systems.RenderPass pass = RenderSystem.getDevice().createCommandEncoder().createRenderPass(
                () -> "Bettacraft miniature", target.getColorTextureView(), java.util.OptionalInt.empty(),
                target.getDepthTextureView(), java.util.OptionalDouble.empty())) {
            RenderSystem.bindDefaultUniforms(pass);
            if (fog != null) pass.setUniform("Fog", fog); // M67.5: the frame's fog scaled to region units
            if (irisTransforms != null) pass.setUniform("DynamicTransforms", irisTransforms);
            pass.bindTexture("Sampler2", mc.gameRenderer.lightTexture().getTextureView(),
                    RenderSystem.getSamplerCache().getClampToEdge(com.mojang.blaze3d.textures.FilterMode.LINEAR));
            pass.setUniform("ChunkSection", section);
            for (var e : byLayer.entrySet()) {
                pass.setPipeline(e.getKey().pipeline());
                pass.bindTexture("Sampler0", atlas, RenderSystem.getSamplerCache().getSampler(com.mojang.blaze3d.textures.AddressMode.CLAMP_TO_EDGE,
                        com.mojang.blaze3d.textures.AddressMode.CLAMP_TO_EDGE, com.mojang.blaze3d.textures.FilterMode.LINEAR, com.mojang.blaze3d.textures.FilterMode.LINEAR, true));
                pass.setIndexBuffer(indices, quads.type());
                for (MiniatureMesh.Buffer b : e.getValue()) {
                    pass.setVertexBuffer(0, b.vertices());
                    pass.drawIndexed(0, b.firstIndex(), b.indexCount(), 1);
                }
            }
        }
    }

    /**
     * M70 (P4): the Iris shadow pass ({@code view} its model-view matrix, camera-relative like the main pass): the leaves at
     * rest ({@code leaves}) and the swaying foreign water plants at rest ({@code sway}) of a tank from their static buffers,
     * without a frustum (a tank out of view may cast a shadow into it). Returns the plants drawn. 1.21.11: drawn like the
     * voxel cells ({@link #drawBuffers}), the leaves with the cut-out terrain pipeline.
     */
    static int drawShadowStatic(ClientRegion region, TankData t, Vec3 cam, Matrix4f view, boolean leaves, boolean skipSwaying, boolean sway) {
        BlockPos min = t.min();
        float fx = (t.sizeX() - 2 * MARGIN) / region.sizeX;
        float fy = (t.sizeY() - 2 * MARGIN) / region.sizeY;
        float fz = (t.sizeZ() - 2 * MARGIN) / region.sizeZ;
        java.util.EnumMap<ChunkSectionLayer, List<MiniatureMesh.Buffer>> byLayer = new java.util.EnumMap<>(ChunkSectionLayer.class);
        int plants = 0;
        for (ChunkSectionLayer rt : OPAQUE) {
            com.mojang.blaze3d.vertex.VertexFormat format = rt.pipeline().getVertexFormat();
            List<MiniatureMesh.Buffer> l = new ArrayList<>();
            for (MiniatureMesh m : region.meshes.values()) {
                if (!m.formatMatches(rt, format)) continue; // rebuilt by the main pass
                if (sway) {
                    MiniatureMesh.Buffer sb = m.swayBuffers.get(rt);
                    if (sb != null) l.add(sb);
                }
                if (leaves && rt == ChunkSectionLayer.CUTOUT && m.staticPlants != null) {
                    MiniatureStats.staticPlantDrawsShadow += staticPlants(m, skipSwaying, l);
                    plants += m.rootKeys.length;
                }
            }
            if (!l.isEmpty()) byLayer.put(rt, l);
        }
        if (!byLayer.isEmpty()) drawBuffers(view, cam, min.getX(), min.getY(), min.getZ(), fx, fy, fz, byLayer);
        return plants;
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
        drawTravelling(region, new Travelling(t, origin, pose), new Matrix4f(RenderSystem.getModelViewMatrix()), LAYERS);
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
            com.mojang.blaze3d.vertex.VertexFormat format = rt.pipeline().getVertexFormat();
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
        drawAt(lin, offset, Minecraft.getInstance().gameRenderer.getMainCamera().position(), (fx + fy + fz) / 3F, byLayer);
    }

    /** Releases everything of a region (render thread). */
    static void release(ClientRegion region) {
        region.close();
    }
}
