package org.overengineer.bettacraft.client.interior;

import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.ByteBufferBuilder;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.MeshData;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexFormat;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.longs.LongArrayList;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.overengineer.bettacraft.config.ClientConfig;
import org.overengineer.bettacraft.plants.AquaticPlantBlock;
import org.overengineer.bettacraft.plants.PlantPart;
import org.overengineer.bettacraft.tank.TankData;
import org.overengineer.bettacraft.tank.interior.InteriorRegion;
import org.overengineer.bettacraft.tank.interior.InteriorSnapshot;

/**
 * M21.1: the plant meshes of Rotala, Vallisneria, Anubias and the other mesh plants also in the miniature outside the
 * tank. The miniature builder puts the blocks of these plants into buffers of their own ({@link MiniatureMesh#plantBuffers}),
 * drawn as voxels far away.
 * <p>
 * M70: three stages ({@link PlantStages}). The cell build on the worker threads ({@link MiniatureRenderer}) also builds the
 * meshes of the plants rooted in the cell ({@link #buildCell}, style {@link PlantMeshRenderer.Style#OUTSIDE}, lit with the
 * light of the tank blocks the cell was built with) and bakes them at rest into a static GPU buffer of the cell
 * ({@link MiniatureMesh#staticPlants}): drawn like the voxel cells, no CPU work per frame (the static stage). Near the
 * tank the cell keeps the meshes too ({@link MiniatureMesh#cpu}) and the tank draws them every frame with their sway and
 * the coral motions (this class, the sway stage), within the vertex budget. The voxels give way only once every plant cell
 * of the tank has its leaves. A light change rebuilds the cells (as for the voxels); so does a change of a block of a plant
 * in another cell than its root ({@link #sectionsChanged}).
 * <p>
 * Shadows with an Iris shader pack ({@link #renderShadow}): from the static buffers of the tanks near enough, whether
 * they are in view or not; with {@code render.miniaturePlantSwayingShadows} the swaying tanks cast swaying shadows with the
 * CPU path instead.
 */
public final class MiniaturePlants {
    /** Plants drawn outside in the last frame (both stages), tanks showing meshes, meshes built in total (smoke tests, bench). */
    public static int lastDrawn, lastTanks, builds;
    /** Render-thread time of the last frame for the meshes outside (drawing), for the bench. */
    public static long lastNanos;
    private static final List<Shadow> SHADOW = new ArrayList<>();

    /** A miniature near enough for the shadow pass: where it is drawn and how. */
    private record Shadow(ClientRegion region, TankData tank, double x, double y, double z, float fx, float fy, float fz, boolean cpu) {}

    private MiniaturePlants() {}

    static boolean meshedRoot(BlockState s) {
        return s.getBlock() instanceof AquaticPlantBlock pb && pb.species().meshed() && s.getValue(AquaticPlantBlock.PART) == PlantPart.ROOT;
    }

    /** A block the meshes draw instead of the miniature (the planted cutting stays a voxel). */
    static boolean meshBlock(BlockState s) {
        return s.getBlock() instanceof AquaticPlantBlock pb && pb.species().meshed() && s.getValue(AquaticPlantBlock.PART) != PlantPart.CUTTING;
    }

    // ------------------------------------------------------------------ building (worker thread)

    /** The plants of one cell: the static buffer (or null), per root its data, the CPU meshes (level 2). */
    record CellPlants(MeshData data, ByteBufferBuilder memory, int vertices, float[] bounds, long[] keys, int[] blocks, int[] boxes,
                      int[] quadStart, int[] quadCount, PlantMeshRenderer.Mesh[] cpu, int cpuVertices, float outside) {}

    /**
     * Worker thread: the meshes of the plants rooted at {@code roots} (interior-local keys), baked at rest into one buffer
     * in the block format; {@code shade} bakes the entity shader's light directions into the colours (no shader pack).
     * 1.21.11: {@code bb} is made on the render thread with the cell's other builders (M53b: Iris gives it its extended
     * vertex format only there) and its memory belongs to the cell job; every quad is written front and back (the cut-out
     * terrain pipeline culls back faces).
     */
    static CellPlants buildCell(LongArrayList roots, RegionBlockGetter getter, int level, boolean shade, BufferBuilder bb) {
        PlantMeshRenderer.BlockSource src = getter::state;
        int verts = 0;
        float[] bounds = {Float.MAX_VALUE, Float.MAX_VALUE, Float.MAX_VALUE, -Float.MAX_VALUE, -Float.MAX_VALUE, -Float.MAX_VALUE};
        LongArrayList keys = new LongArrayList();
        it.unimi.dsi.fastutil.ints.IntArrayList blocks = new it.unimi.dsi.fastutil.ints.IntArrayList(), boxes = new it.unimi.dsi.fastutil.ints.IntArrayList();
        List<PlantMeshRenderer.Mesh> cpu = level >= 2 ? new ArrayList<>() : null;
        it.unimi.dsi.fastutil.ints.IntArrayList quadStart = new it.unimi.dsi.fastutil.ints.IntArrayList(), quadCount = new it.unimi.dsi.fastutil.ints.IntArrayList();
        int cpuVerts = 0;
        float[] outside = {0};
        for (long key : roots) {
            int x = BlockPos.getX(key), y = BlockPos.getY(key), z = BlockPos.getZ(key);
            BlockState s = getter.state(x, y, z);
            if (!meshedRoot(s)) continue;
            PlantMeshRenderer.Mesh m;
            try {
                m = PlantMeshRenderer.build(src, new BlockPos(x, y, z), ((AquaticPlantBlock) s.getBlock()).species(), PlantMeshRenderer.Style.OUTSIDE);
            } catch (RuntimeException e) {
                org.overengineer.bettacraft.debug.LogArea.RENDER.errorThrottled("plant_mesh_cell", "Plant mesh of the miniature failed at {} {} {}", x, y, z, e);
                continue;
            }
            int[] l = new int[m.lightPos.size()];
            for (int i = 0; i < l.length; i++) {
                long k = m.lightPos.getLong(i);
                l[i] = getter.packedLight(BlockPos.getX(k), BlockPos.getY(k), BlockPos.getZ(k));
            }
            m.lights = l;
            PlantClip area = getter.clipArea(x, y, z);
            m.clip = PlantClip.forMesh(m, area); // M75: the leaves stay in the tank
            int written = PlantMeshRenderer.emitStatic(m, bb, x, y, z, shade, true, area, outside);
            quadStart.add(verts / 4);
            quadCount.add(written / 4);
            verts += written;
            AABB b = m.box;
            bounds[0] = Math.min(bounds[0], (float) b.minX);
            bounds[1] = Math.min(bounds[1], (float) b.minY);
            bounds[2] = Math.min(bounds[2], (float) b.minZ);
            bounds[3] = Math.max(bounds[3], (float) b.maxX);
            bounds[4] = Math.max(bounds[4], (float) b.maxY);
            bounds[5] = Math.max(bounds[5], (float) b.maxZ);
            keys.add(key);
            blocks.add(m.blocks);
            boxes.add(m.minX);
            boxes.add(m.minY);
            boxes.add(m.minZ);
            boxes.add(m.maxX);
            boxes.add(m.maxY);
            boxes.add(m.maxZ);
            if (cpu != null) {
                cpu.add(m);
                cpuVerts += m.vertices();
            }
        }
        MeshData d = verts > 0 ? bb.build() : null;
        return new CellPlants(d, null, verts, bounds, keys.toLongArray(), blocks.toIntArray(), boxes.toIntArray(), quadStart.toIntArray(),
                quadCount.toIntArray(), cpu == null ? null : cpu.toArray(new PlantMeshRenderer.Mesh[0]), cpuVerts, outside[0]);
    }

    /**
     * {@link ClientRegion#apply}: these sections were replaced. A plant reaching into them (one block around) is built
     * again with its cell, also when its root lies in another cell than the change.
     */
    static void sectionsChanged(ClientRegion region, List<InteriorSnapshot.Section> changed) {
        for (var e : region.meshes.long2ObjectEntrySet()) {
            MiniatureMesh m = e.getValue();
            int[] b = m.rootBoxes;
            if (b.length == 0) continue;
            for (InteriorSnapshot.Section s : changed) {
                if (s.sy() == InteriorSnapshot.FLOOR_SY) continue;
                int x0 = (s.sx() << 4) - 1, y0 = (s.sy() << 4) - InteriorRegion.BASE_Y - 1, z0 = (s.sz() << 4) - 1;
                int x1 = x0 + 17, y1 = y0 + 17, z1 = z0 + 17;
                boolean hit = false;
                for (int i = 0; i + 5 < b.length && !hit; i += 6) {
                    hit = b[i + 3] >= x0 && b[i] <= x1 && b[i + 4] >= y0 && b[i + 1] <= y1 && b[i + 5] >= z0 && b[i + 2] <= z1;
                }
                if (hit) {
                    region.dirtyCells.add(e.getLongKey());
                    break;
                }
            }
        }
    }

    // ------------------------------------------------------------------ the region's state

    /** The plant level every plant cell of the region was built with (2 when it has no plant cells). */
    static int builtLevel(ClientRegion region) {
        int lvl = 2;
        for (MiniatureMesh m : region.meshes.values()) if (m.plantRoots > 0) lvl = Math.min(lvl, m.plantLevel);
        return lvl;
    }

    /** Mesh plants of the region (rooted in its built cells). */
    static int plantCount(ClientRegion region) {
        int n = 0;
        for (MiniatureMesh m : region.meshes.values()) n += m.plantRoots;
        return n;
    }

    /** Vertices the sway stage of the region writes per frame. */
    static int cpuVertices(ClientRegion region) {
        int n = 0;
        for (MiniatureMesh m : region.meshes.values()) n += m.cpuVertices;
        return n;
    }

    /** Bytes of the region's static leaves on the GPU. */
    static long staticBytes(ClientRegion region) {
        long n = 0;
        for (MiniatureMesh m : region.meshes.values()) n += m.staticBytes;
        return n;
    }

    /** Start of a main frame (before the tanks are drawn). */
    static void beginFrame() {
        lastDrawn = 0;
        lastTanks = 0;
        lastNanos = 0;
        SHADOW.clear();
    }

    /** A tank near enough to cast shadows of its plants (static, or with {@code cpu} its swaying CPU path). */
    static void shadowCandidate(ClientRegion region, TankData t, boolean cpu) {
        BlockPos min = t.min();
        float mg = MiniatureRenderer.MARGIN;
        SHADOW.add(new Shadow(region, t, min.getX() + mg, min.getY() + mg, min.getZ() + mg, (t.sizeX() - 2 * mg) / region.sizeX,
                (t.sizeY() - 2 * mg) / region.sizeY, (t.sizeZ() - 2 * mg) / region.sizeZ, cpu));
    }

    /** Draws the swaying meshes of a tank (main pass, the sway stage); {@code ps} is the event's pose stack. */
    static void draw(PoseStack ps, Vec3 cam, ClientRegion region, TankData t, MultiBufferSource buffers, float time, Frustum frustum) {
        long t0 = System.nanoTime();
        BlockPos min = t.min();
        float mg = MiniatureRenderer.MARGIN;
        float fx = (t.sizeX() - 2 * mg) / region.sizeX, fy = (t.sizeY() - 2 * mg) / region.sizeY, fz = (t.sizeZ() - 2 * mg) / region.sizeZ;
        double x = min.getX() + mg, y = min.getY() + mg, z = min.getZ() + mg;
        if (region.coralFade > 0) sense(region, t, x, y, z, fx, fy, fz, time);
        int[] plants = new int[1];
        MiniatureStats.cpuPlantVerticesMain += drawAll(ps, cam, region, x, y, z, fx, fy, fz, buffers, time, frustum, plants);
        MiniatureStats.plantsSway += plants[0];
        lastNanos += System.nanoTime() - t0;
    }

    /**
     * M22.1: the fish of the tank (real entities in the tank) close the polyps they swim by: their position in the
     * interior's coordinates, every 4 ticks.
     */
    private static void sense(ClientRegion region, TankData t, double sx, double sy, double sz, float fx, float fy, float fz, float time) {
        long now = (long) time;
        if (now - region.lastSense < 4) return;
        region.lastSense = now;
        boolean reactive = false;
        for (MiniatureMesh mm : region.meshes.values()) {
            if (mm.cpu == null) continue;
            for (PlantMeshRenderer.Mesh mesh : mm.cpu) reactive |= mesh.reactive;
        }
        if (!reactive) return;
        ClientLevel level = Minecraft.getInstance().level;
        if (level == null) return;
        BlockPos min = t.min();
        AABB box = new AABB(min.getX(), min.getY(), min.getZ(), min.getX() + t.sizeX(), min.getY() + t.sizeY(), min.getZ() + t.sizeZ());
        for (var e : level.getEntitiesOfClass(net.minecraft.world.entity.LivingEntity.class, box)) {
            if (e instanceof net.minecraft.world.entity.player.Player) continue;
            Vec3 p = e.position();
            float lx = (float) ((p.x - sx) / fx), ly = (float) ((p.y + e.getBbHeight() * 0.5 - sy) / fy), lz = (float) ((p.z - sz) / fz);
            for (MiniatureMesh mm : region.meshes.values()) {
                if (mm.cpu == null) continue;
                for (int j = 0; j < mm.cpu.length; j++) {
                    PlantMeshRenderer.Mesh mesh = mm.cpu[j];
                    if (!mesh.reactive) continue;
                    long k = mm.rootKeys[j];
                    mesh.disturb(lx - BlockPos.getX(k), ly - BlockPos.getY(k), lz - BlockPos.getZ(k), time);
                }
            }
        }
    }

    /** Polyps of a region's miniature closed right now (smoke tests). */
    public static int closedMeshes(int regionId, float time) {
        ClientRegion r = ClientInteriorCache.get(regionId);
        if (r == null) return 0;
        int n = 0;
        for (MiniatureMesh mm : r.meshes.values()) {
            if (mm.cpu == null) continue;
            for (PlantMeshRenderer.Mesh m : mm.cpu) if (m.anyClosed(time)) n++;
        }
        return n;
    }

    /**
     * The CPU meshes of a tank with its sway and coral factors; {@code frustum} (main pass) skips plants out of view (P5).
     * Returns the vertices written; {@code plants[0]} counts the plants drawn.
     */
    private static int drawAll(PoseStack ps, Vec3 cam, ClientRegion region, double x, double y, double z, float fx, float fy, float fz,
                               MultiBufferSource buffers, float time, @javax.annotation.Nullable Frustum frustum, int[] plants) {
        ps.pushPose();
        ps.translate(x - cam.x, y - cam.y, z - cam.z);
        ps.scale(fx, fy, fz);
        int n = 0;
        for (MiniatureMesh mm : region.meshes.values()) {
            if (mm.cpu == null || !mm.swayNow) continue;
            for (int j = 0; j < mm.cpu.length; j++) {
                if (!mm.swayPlant[j]) continue;
                PlantMeshRenderer.Mesh mesh = mm.cpu[j];
                if (frustum != null) {
                    AABB b = mesh.box;
                    if (!frustum.isVisible(new AABB(x + b.minX * fx, y + b.minY * fy, z + b.minZ * fz, x + b.maxX * fx, y + b.maxY * fy, z + b.maxZ * fz))) continue;
                }
                long k = mm.rootKeys[j];
                ps.pushPose();
                ps.translate(BlockPos.getX(k), BlockPos.getY(k), BlockPos.getZ(k));
                n += PlantMeshRenderer.drawAt(mesh, ps, buffers, time, PlantMeshRenderer.Mini.TYPE, region.swayFade, region.coralFade);
                ps.popPose();
                plants[0]++;
            }
        }
        ps.popPose();
        return n;
    }

    /**
     * The Iris shadow pass ({@code ps} carries the shadow model-view, {@code view} is that matrix): the plants of the
     * miniatures near enough. The static leaves (and the static foreign water plants) from their GPU buffers; with
     * {@code render.miniaturePlantSwayingShadows} a swaying tank draws its CPU path here instead (never both). Returns
     * the plants drawn.
     */
    static int renderShadow(PoseStack ps, Matrix4f view, Vec3 cam, MultiBufferSource buffers, float time, double maxDist) {
        int n = 0;
        boolean swayingShadows = ClientConfig.plantSwayingShadows();
        for (Shadow sh : SHADOW) {
            ClientRegion r = sh.region;
            if (r.meshes.isEmpty()) continue;
            if (r.edgeDist > maxDist) continue;
            boolean cpu = swayingShadows && sh.cpu;
            boolean swayCpu = swayingShadows && r.swaying;
            if (cpu) {
                int[] plants = new int[1];
                MiniatureStats.cpuPlantVerticesShadow += drawAll(ps, cam, r, sh.x, sh.y, sh.z, sh.fx, sh.fy, sh.fz, buffers, time, null, plants);
                n += plants[0];
            }
            if (swayCpu) MiniatureStats.cpuSwayVerticesShadow += MiniatureSway.drawCpu(ps, cam, r, sh.x, sh.y, sh.z, sh.fx, sh.fy, sh.fz, buffers, time, null, r.swayFade);
            boolean leaves = r.plantStage != PlantStages.VOXEL;
            if (leaves || !swayCpu) n += MiniatureRenderer.drawShadowStatic(r, sh.tank, cam, view, leaves, cpu, !swayCpu);
        }
        return n;
    }

    /** Flushes the meshes drawn this frame (one render type for all of them). */
    static void endFrame(MultiBufferSource.BufferSource buffers) {
        long t0 = System.nanoTime();
        if (MiniatureStats.cpuPlantVerticesMain > 0) buffers.endBatch(PlantMeshRenderer.Mini.TYPE);
        MiniatureStats.swayEndBatchNanos = System.nanoTime() - t0;
        MiniatureStats.swayNanosTotal += lastNanos + MiniatureStats.swayEndBatchNanos;
    }

    /**
     * M75 guard (smoke tests, world tour): how far the plant meshes of a tank's miniature reach out of the tank, in interior
     * blocks (0: nowhere). {@code [0]} the static leaves as they were written into their buffers, {@code [1]} the swaying
     * meshes as {@link PlantMeshRenderer#drawAt} draws them, sampled at full sway and coral motion over a minute from
     * {@code time}; {@code [2]} the plants looked at (static), {@code [3]} the swaying meshes looked at. Null without a miniature.
     */
    @javax.annotation.Nullable
    public static float[] outside(TankData t, float time) {
        ClientRegion r = ClientInteriorCache.get(t.regionId());
        if (r == null) return null;
        boolean[] cells = RegionBlockGetter.cells(t);
        float[] out = new float[4];
        for (MiniatureMesh mm : r.meshes.values()) {
            if (mm.plantLevel < 1) continue;
            out[0] = Math.max(out[0], mm.plantOutside);
            out[2] += mm.rootKeys.length;
            if (mm.cpu == null) continue;
            for (int j = 0; j < mm.cpu.length; j++) {
                long k = mm.rootKeys[j];
                int x = BlockPos.getX(k), y = BlockPos.getY(k), z = BlockPos.getZ(k);
                PlantClip area = PlantClip.region(r.sizeX, r.sizeY, r.sizeZ, t.sizeX(), t.sizeY(), t.sizeZ(), cells, x, y, z);
                Measure me = new Measure(area);
                // the mesh relative to its root corner, as drawAll draws it (without the scale to the tank)
                for (int s = 0; s < 12; s++) PlantMeshRenderer.drawAt(mm.cpu[j], new PoseStack(), rt -> me, time + s * 107.3F, PlantMeshRenderer.Mini.TYPE, 1F, 1F);
                out[1] = Math.max(out[1], me.worst);
                out[3]++;
            }
        }
        return out;
    }

    /** M75: a vertex sink that notes how far the vertices lie outside an area (the guard). */
    private static final class Measure implements com.mojang.blaze3d.vertex.VertexConsumer {
        final PlantClip area;
        float worst;

        Measure(PlantClip area) {
            this.area = area;
        }

        @Override
        public com.mojang.blaze3d.vertex.VertexConsumer addVertex(float x, float y, float z) {
            worst = Math.max(worst, area.outside(x, y, z));
            return this;
        }

        @Override
        public com.mojang.blaze3d.vertex.VertexConsumer setColor(int r, int g, int b, int a) {
            return this;
        }

        @Override
        public com.mojang.blaze3d.vertex.VertexConsumer setUv(float u, float v) {
            return this;
        }

        @Override
        public com.mojang.blaze3d.vertex.VertexConsumer setUv1(int u, int v) {
            return this;
        }

        @Override
        public com.mojang.blaze3d.vertex.VertexConsumer setUv2(int u, int v) {
            return this;
        }

        @Override
        public com.mojang.blaze3d.vertex.VertexConsumer setNormal(float x, float y, float z) {
            return this;
        }

        @Override
        public com.mojang.blaze3d.vertex.VertexConsumer setLineWidth(float width) {
            return this;
        }

        @Override
        public com.mojang.blaze3d.vertex.VertexConsumer setColor(int argb) {
            return this;
        }
    }

    /** Meshes known for a region (smoke tests): plants with built leaves, or -1 without any. */
    public static int meshes(int regionId) {
        ClientRegion r = ClientInteriorCache.get(regionId);
        if (r == null) return -1;
        int n = 0;
        boolean any = false;
        for (MiniatureMesh m : r.meshes.values()) {
            if (m.plantLevel < 1) continue;
            any = true;
            n += m.rootKeys.length;
        }
        return any ? n : -1;
    }

    /** Blocks in the mesh of the plant whose root is at the interior-local position, or -1 (smoke tests). */
    public static int meshBlocks(int regionId, int lx, int ly, int lz) {
        ClientRegion r = ClientInteriorCache.get(regionId);
        if (r == null) return -1;
        long key = BlockPos.asLong(lx, ly, lz);
        for (MiniatureMesh m : r.meshes.values()) {
            for (int i = 0; i < m.rootKeys.length; i++) if (m.rootKeys[i] == key) return m.rootBlocks[i];
        }
        return -1;
    }

    /** Roots of mesh plants known for a region, or -1 without a miniature (smoke tests). */
    public static int roots(int regionId) {
        ClientRegion r = ClientInteriorCache.get(regionId);
        return r == null ? -1 : plantCount(r);
    }

    /** The stage a region's plants are drawn in right now ({@link PlantStages}), or -1 (smoke tests, tour). */
    public static int stage(int regionId) {
        ClientRegion r = ClientInteriorCache.get(regionId);
        return r == null ? -1 : r.plantStage;
    }
}
