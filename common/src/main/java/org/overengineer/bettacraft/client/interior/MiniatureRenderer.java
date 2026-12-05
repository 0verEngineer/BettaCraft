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
    private static final List<RenderType> OPAQUE = List.of(RenderType.solid(), RenderType.cutoutMipped(), RenderType.cutout());
    private static final List<RenderType> LAYERS = List.of(RenderType.solid(), RenderType.cutoutMipped(), RenderType.cutout(), RenderType.translucent());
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

    private record Result(int regionId, long cell, int generation, Map<RenderType, MeshData> data, Map<RenderType, MeshData> plantData,
                          Map<RenderType, MeshData> swayData, MiniatureSway.Data sway, int plantLevel, int plantRoots,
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
        Vec3 cam = event.getCamera().getPosition();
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
            POOL.execute(() -> {
                try {
                    DONE.add(build(id, cell, gen, map, getter, plantLevel, shade));
                } catch (Throwable e) {
                    org.overengineer.bettacraft.debug.LogArea.RENDER.errorThrottled("mesh_job", "Miniature mesh job failed for region {} cell {}", id, cell, e); // M57: at most once a minute
                    DONE.add(new Result(id, cell, gen, Map.of(), Map.of(), Map.of(), null, 0, 0, null, List.of(), 0, 0, 0, 0, 0, 0));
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
                            // substrate: flattened to 1/16 of an interior block just below the floor
                            ps.translate(lx, -1F / 16F, lz);
                            ps.scale(1F, 1F / 16F, 1F);
                        } else {
                            ps.translate(lx, ly, lz);
                        }
                        org.overengineer.bettacraft.platform.client.ClientPlatform.get().renderBatched(brd, state, pos, getter, ps, bb, true, rand, md, rt);
                        ps.popPose();
                    }
                    blocks++;
                } catch (RuntimeException e) {
                    // a broken model of another mod must not kill the whole miniature
                }
            }
        }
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
            plants = MiniaturePlants.buildCell(roots, getter, plantLevel, shade);
            if (plants.memory() != null) mem.add(plants.memory());
        }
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
        VertexBuffer vb = new VertexBuffer(VertexBuffer.Usage.STATIC);
        vb.bind();
        vb.upload(p.data()); // closes the mesh data
        VertexBuffer.unbind();
        mesh.staticPlants = vb;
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
            rt.clearRenderState();
        }
        if (staticLeaves) drawStaticLeaves(event, region, t, fog, proj, fx, fy, fz);
    }

    /** M70 (P1): the leaves at rest of the cells in view, one draw per cell. */
    private static void drawStaticLeaves(RenderLevelStageEvent event, ClientRegion region, TankData t, FogSafe fog, Matrix4f proj, float fx, float fy, float fz) {
        boolean any = false;
        for (MiniatureMesh m : region.meshes.values()) any |= m.staticPlants != null;
        if (!any) return;
        BlockPos min = t.min();
        double x0 = min.getX() + MARGIN, y0 = min.getY() + MARGIN, z0 = min.getZ() + MARGIN;
        RenderType rt = PlantMeshRenderer.Static.TYPE;
        rt.setupRenderState();
        ShaderInstance shader = RenderSystem.getShader();
        if (shader != null) {
            fog.apply(shader, proj);
            shader.apply();
            for (MiniatureMesh m : region.meshes.values()) {
                if (m.staticPlants == null) continue;
                if (!event.getFrustum().isVisible(new AABB(x0 + m.plantMinX * fx, y0 + m.plantMinY * fy, z0 + m.plantMinZ * fz,
                        x0 + m.plantMaxX * fx, y0 + m.plantMaxY * fy, z0 + m.plantMaxZ * fz))) continue;
                MiniatureStats.staticPlantDraws += drawStaticPlants(m, true);
            }
            shader.clear();
            VertexBuffer.unbind();
        }
        rt.clearRenderState();
    }

    /**
     * M70 (P4): the Iris shadow pass ({@code view} its model-view matrix, camera-relative like the main pass): the leaves at
     * rest ({@code leaves}) and the swaying foreign water plants at rest ({@code sway}) of a tank from their static buffers,
     * without a frustum (a tank out of view may cast a shadow into it). Returns the plants drawn.
     */
    static int drawShadowStatic(ClientRegion region, TankData t, Vec3 cam, Matrix4f view, boolean leaves, boolean skipSwaying, boolean sway) {
        BlockPos min = t.min();
        float fx = (t.sizeX() - 2 * MARGIN) / region.sizeX;
        float fy = (t.sizeY() - 2 * MARGIN) / region.sizeY;
        float fz = (t.sizeZ() - 2 * MARGIN) / region.sizeZ;
        FogSafe fog = new FogSafe(new Matrix4f(view), null,
                (float) (min.getX() - cam.x) + MARGIN, (float) (min.getY() - cam.y) + MARGIN, (float) (min.getZ() - cam.z) + MARGIN, fx, fy, fz);
        Matrix4f proj = RenderSystem.getProjectionMatrix();
        int plants = 0;
        if (leaves) {
            RenderType rt = PlantMeshRenderer.Static.TYPE;
            rt.setupRenderState();
            ShaderInstance shader = RenderSystem.getShader();
            if (shader != null) {
                fog.apply(shader, proj);
                shader.apply();
                for (MiniatureMesh m : region.meshes.values()) {
                    if (m.staticPlants == null) continue;
                    MiniatureStats.staticPlantDrawsShadow += drawStaticPlants(m, skipSwaying);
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

    /**
     * The static leaves of a cell (its render type and shader set up): the whole buffer, or with {@code skipSwaying} and
     * plants swaying on the CPU this frame only the quads of the others (the plants lie one after the other in the buffer,
     * so these are a few ranges of the shared quad index buffer). Returns the draws.
     */
    private static int drawStaticPlants(MiniatureMesh m, boolean skipSwaying) {
        m.staticPlants.bind();
        if (!skipSwaying || !m.swayNow) {
            m.staticPlants.draw();
            return 1;
        }
        VertexFormat.IndexType type = RenderSystem.getSequentialBuffer(VertexFormat.Mode.QUADS).type();
        int draws = 0, from = -1, to = -1;
        for (int j = 0; j <= m.swayPlant.length; j++) {
            boolean stat = j < m.swayPlant.length && !m.swayPlant[j] && m.rootQuadCount[j] > 0;
            if (stat) {
                if (from < 0) from = m.rootQuadStart[j];
                to = m.rootQuadStart[j] + m.rootQuadCount[j];
            } else if (j == m.swayPlant.length || m.swayPlant[j]) {
                if (from >= 0 && to > from) {
                    // 6 indices (two triangles) per quad
                    com.mojang.blaze3d.platform.GlStateManager._drawElements(org.lwjgl.opengl.GL11.GL_TRIANGLES, (to - from) * 6, type.asGLType,
                            (long) from * 6 * type.bytes);
                    draws++;
                }
                from = -1;
            }
        }
        return draws;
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
