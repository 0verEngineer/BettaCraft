package org.overengineer.bettacraft.client.interior;

import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.MeshData;
import it.unimi.dsi.fastutil.longs.LongArrayList;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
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
 * tank the cell keeps the meshes too ({@link MiniatureMesh#cpu}) and, M77, a copy of the buffer: the sway and the coral
 * motions are written into it and uploaded again ({@link SwayPatch}, the sway stage; no vertex budget, every plant within the
 * sway distance sways). The voxels give way only once every plant cell of the tank has its leaves. A light change rebuilds the
 * cells (as for the voxels); so does a change of a block of a plant in another cell than its root ({@link #sectionsChanged}).
 * <p>
 * Shadows with an Iris shader pack ({@link #renderShadow}): from the static buffers of the tanks near enough, whether
 * they are in view or not (M77: the patched buffers, so the shadows sway with the plants).
 */
public final class MiniaturePlants {
    /** Plants drawn outside in the last frame (both stages), tanks showing meshes, meshes built in total (smoke tests, bench). */
    public static int lastDrawn, lastTanks, builds;
    /** Render-thread time of the last frame for the swaying meshes outside (M77: patching and uploading), for the bench. */
    public static long lastNanos;
    private static final List<Shadow> SHADOW = new ArrayList<>();

    /** A miniature near enough for the shadow pass: where it is drawn and how. */
    private record Shadow(ClientRegion region, TankData tank) {}

    private MiniaturePlants() {}

    /** M80.1: the ribbon layout of the getter's region (worker thread). */
    static org.overengineer.bettacraft.plants.RibbonPlants.Layout ribbonLayout(RegionBlockGetter getter) {
        return org.overengineer.bettacraft.plants.RibbonPlants.layout(getter.ribbons, getter.scale(), getter.sizeX(), getter.sizeY(), getter.sizeZ(), (x, y, z, root) -> {
            BlockState st = getter.state(x, y, z);
            if (!(st.getBlock() instanceof AquaticPlantBlock pb)) return null;
            PlantPart part = st.getValue(AquaticPlantBlock.PART);
            if (root) return part == PlantPart.ROOT ? pb.species() : null;
            return part == PlantPart.CUTTING ? null : pb.species();
        });
    }

    static boolean meshedRoot(BlockState s) {
        return s.getBlock() instanceof AquaticPlantBlock pb && pb.species().meshed() && s.getValue(AquaticPlantBlock.PART) == PlantPart.ROOT;
    }

    /** A block the meshes draw instead of the miniature (the planted cutting stays a voxel). */
    static boolean meshBlock(BlockState s) {
        return s.getBlock() instanceof AquaticPlantBlock pb && pb.species().meshed() && s.getValue(AquaticPlantBlock.PART) != PlantPart.CUTTING;
    }

    // ------------------------------------------------------------------ building (worker thread)

    /**
     * The plants of one cell: the static buffer (or null), per root its data, the CPU meshes and (M77) the template to patch their
     * sway into (level 2; {@code templateBad}: level 2 but the buffer was refused, the cell stays static). M77 under a shader
     * pack near the tank: {@code entity} (the buffer is in the entity format) and {@code rest}, the same leaves at rest in the
     * cut-out layer's format for the pack's shadow pass (see MiniatureMesh#restPlants).
     */
    record CellPlants(MeshData data, int vertices, float[] bounds, long[] keys, int[] blocks, int[] boxes,
                      int[] quadStart, int[] quadCount, PlantMeshRenderer.Mesh[] cpu, int cpuVertices, float outside,
                      @javax.annotation.Nullable SwayPatch.Template template, boolean templateBad, boolean entity,
                      @javax.annotation.Nullable MeshData rest) {}

    /**
     * Worker thread: the meshes of the plants rooted at {@code roots} (interior-local keys), baked at rest into one buffer
     * in the block format; {@code shade} bakes the entity shader's light directions into the colours (no shader pack).
     * 26.3: {@code bb} is the cell job's builder of the static leaves, made on the render thread in the vertex format of
     * the cut-out layer's pipeline (see MiniatureRenderer.Builders); its memory belongs to the job. M77: {@code entityBb} (near
     * tanks under a shader pack, else null) is a builder in the entity format (made on the render thread too): the leaves go
     * there (drawn with the entity cut-out pipeline like the swaying leaves before M77) and once more at rest into {@code bb}
     * for the pack's shadow pass.
     */
    static CellPlants buildCell(LongArrayList roots, RegionBlockGetter getter, int level, boolean shade, BufferBuilder bb,
                                @javax.annotation.Nullable BufferBuilder entityBb) {
        boolean entity = entityBb != null;
        BufferBuilder main = entity ? entityBb : bb;
        PlantMeshRenderer.BlockSource src = getter::state;
        int verts = 0;
        float[] bounds = {Float.MAX_VALUE, Float.MAX_VALUE, Float.MAX_VALUE, -Float.MAX_VALUE, -Float.MAX_VALUE, -Float.MAX_VALUE};
        LongArrayList keys = new LongArrayList();
        it.unimi.dsi.fastutil.ints.IntArrayList blocks = new it.unimi.dsi.fastutil.ints.IntArrayList(), boxes = new it.unimi.dsi.fastutil.ints.IntArrayList();
        List<PlantMeshRenderer.Mesh> cpu = level >= 2 ? new ArrayList<>() : null;
        it.unimi.dsi.fastutil.ints.IntArrayList quadStart = new it.unimi.dsi.fastutil.ints.IntArrayList(), quadCount = new it.unimi.dsi.fastutil.ints.IntArrayList();
        int cpuVerts = 0;
        float[] outside = {0};
        org.overengineer.bettacraft.plants.RibbonPlants.Layout ribbons = null;
        for (long key : roots) {
            int x = BlockPos.getX(key), y = BlockPos.getY(key), z = BlockPos.getZ(key);
            BlockState s = getter.state(x, y, z);
            if (!meshedRoot(s)) continue;
            org.overengineer.bettacraft.plants.PlantSpecies species = ((AquaticPlantBlock) s.getBlock()).species();
            PlantMeshRenderer.Mesh m;
            try {
                // M80.1: a Vallisneria the server told us about: along the ribbons it grew
                if (org.overengineer.bettacraft.plants.RibbonPlants.ribbonSpecies(species) && !getter.ribbons.isEmpty()) {
                    if (ribbons == null) ribbons = ribbonLayout(getter);
                }
                if (ribbons != null && ribbons.runs.containsKey(key)) {
                    m = PlantMeshRenderer.buildGrown(src, new BlockPos(x, y, z), species, ribbons, PlantMeshRenderer.Style.OUTSIDE);
                } else {
                    m = PlantMeshRenderer.build(src, new BlockPos(x, y, z), species, PlantMeshRenderer.Style.OUTSIDE);
                }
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
            int written = PlantMeshRenderer.emitStatic(m, main, x, y, z, shade, area, outside, !entity);
            // M77: near tanks under a pack keep the leaves at rest in the block format for the shadow pass, the buffer the pack's
            // shadow of these leaves came from before M77 (see MiniatureMesh#restPlants)
            if (entity) PlantMeshRenderer.emitStatic(m, bb, x, y, z, false);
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
        MeshData d = verts > 0 ? main.build() : null;
        MeshData rest = entity && verts > 0 ? bb.build() : null;
        if (d != null && entity) {
            clearEntityIds(d);
            faceNormals(d);
        }
        PlantMeshRenderer.Mesh[] meshes = cpu == null ? null : cpu.toArray(new PlantMeshRenderer.Mesh[0]);
        int[] qs = quadStart.toIntArray(), qc = quadCount.toIntArray();
        // M77: near the tank (level 2) a copy of the buffer to patch the sway into
        SwayPatch.Template template = d != null && meshes != null ? SwayPatch.Template.of(d, verts, qs, qc, meshes, entity ? 1 : 2) : null;
        return new CellPlants(d, verts, bounds, keys.toLongArray(), blocks.toIntArray(), boxes.toIntArray(), qs, qc, meshes, cpuVerts, outside[0],
                template, d != null && meshes != null && template == null, entity, rest);
    }

    /**
     * M77: Iris extends the entity format with {@code iris_Entity} (entity, block entity, item: shorts) and fills it from the
     * render thread's state of the moment ({@code CapturedRenderingState}, a global), which on this worker thread is whatever is
     * being drawn right then. Every vertex gets "none" (-1), as Iris starts with. 26.3: the same in Iris 1.11.7.
     */
    private static void clearEntityIds(MeshData d) {
        com.mojang.renderpearl.api.vertex.VertexFormat f = d.drawState().format();
        com.mojang.renderpearl.api.vertex.VertexFormatElement e = f.getElement("iris_Entity");
        if (e == null) return;
        int off = e.offset(), stride = f.getVertexSize();
        long a = org.lwjgl.system.MemoryUtil.memAddress(d.vertexBuffer()) + off;
        for (int v = 0, n = d.drawState().vertexCount(); v < n; v++, a += stride) {
            org.lwjgl.system.MemoryUtil.memPutShort(a, (short) -1);
            org.lwjgl.system.MemoryUtil.memPutShort(a + 2, (short) -1);
            org.lwjgl.system.MemoryUtil.memPutShort(a + 4, (short) -1);
        }
    }

    /**
     * M77: the normal of every vertex the face normal of its quad, as Iris writes it while it renders the level (it extends the
     * entity format of a quad and puts {@code (p2 - p0) x (p3 - p1)} into its normals; the leaves swaying on the CPU before M77
     * got them so). Built on a worker thread, the buffer would get them only when Iris' level flag happens to be set at that
     * moment, else the smooth mesh normals, and a pack that lights entities by their normal (BSL) drew the near leaves lighter.
     * 26.3: Iris 1.11.7 does the same ({@code MixinBufferBuilder.fillExtendedData}: the face normal only with
     * {@code ImmediateState.isRenderingLevel}).
     */
    static void faceNormals(MeshData d) {
        com.mojang.renderpearl.api.vertex.VertexFormat f = d.drawState().format();
        com.mojang.renderpearl.api.vertex.VertexFormatElement normal = f.getElement(com.mojang.blaze3d.vertex.DefaultVertexFormat.NORMAL_SEMANTIC_NAME);
        com.mojang.renderpearl.api.vertex.VertexFormatElement position = f.getElement(com.mojang.blaze3d.vertex.DefaultVertexFormat.POSITION_SEMANTIC_NAME);
        if (normal == null || position == null) return;
        int stride = f.getVertexSize(), pos = position.offset(), nrm = normal.offset();
        long base = org.lwjgl.system.MemoryUtil.memAddress(d.vertexBuffer());
        int quads = d.drawState().vertexCount() / 4;
        for (int q = 0; q < quads; q++) {
            long a = base + (long) q * 4 * stride;
            int packed = faceNormal(get(a + pos), get(a + pos + 4), get(a + pos + 8),
                    get(a + stride + pos), get(a + stride + pos + 4), get(a + stride + pos + 8),
                    get(a + 2L * stride + pos), get(a + 2L * stride + pos + 4), get(a + 2L * stride + pos + 8),
                    get(a + 3L * stride + pos), get(a + 3L * stride + pos + 4), get(a + 3L * stride + pos + 8));
            if (packed == Integer.MIN_VALUE) continue; // a degenerate quad keeps its normals
            for (int k = 0; k < 4; k++) org.lwjgl.system.MemoryUtil.memPutInt(a + (long) k * stride + nrm, packed);
        }
    }

    private static float get(long address) {
        return org.lwjgl.system.MemoryUtil.memGetFloat(address);
    }

    /** Iris' face normal ({@code NormalHelper.computeFaceNormalManual}) packed like {@code NormI8.pack(x, y, z, 0)}; MIN_VALUE when degenerate. */
    static int faceNormal(float x0, float y0, float z0, float x1, float y1, float z1, float x2, float y2, float z2, float x3, float y3, float z3) {
        float dx0 = x2 - x0, dy0 = y2 - y0, dz0 = z2 - z0, dx1 = x3 - x1, dy1 = y3 - y1, dz1 = z3 - z1;
        float nx = dy0 * dz1 - dz0 * dy1, ny = dz0 * dx1 - dx0 * dz1, nz = dx0 * dy1 - dy0 * dx1;
        float len = (float) Math.sqrt(nx * nx + ny * ny + nz * nz);
        if (!(len > 0)) return Integer.MIN_VALUE;
        nx /= len;
        ny /= len;
        nz /= len;
        return ((int) (nx * 127) & 255) | ((int) (ny * 127) & 255) << 8 | ((int) (nz * 127) & 255) << 16;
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
                if (InteriorSnapshot.isFloorSection(s.sy())) continue;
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

    /** A tank near enough to cast shadows of its plants (from its static buffers, M77: with the patched sway). */
    static void shadowCandidate(ClientRegion region, TankData t) {
        SHADOW.add(new Shadow(region, t));
    }

    /**
     * M22.1: the fish of the tank (real entities in the tank) close the polyps they swim by: their position in the
     * interior's coordinates, every 4 ticks.
     */
    static void sense(ClientRegion region, TankData t, double sx, double sy, double sz, float fx, float fy, float fz, float time) {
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
     * The Iris shadow pass ({@code view} its model-view matrix): the plants of the miniatures near enough, from their static
     * buffers (the leaves, M77 with the patched sway, and the foreign water plants at rest). Returns the plants drawn.
     */
    static int renderShadow(Matrix4f view, Vec3 cam, double maxDist) {
        int n = 0;
        for (Shadow sh : SHADOW) {
            ClientRegion r = sh.region;
            if (r.meshes.isEmpty()) continue;
            if (r.edgeDist > maxDist) continue;
            n += MiniatureRenderer.drawShadowStatic(r, sh.tank, cam, view, r.plantStage != PlantStages.VOXEL, true);
        }
        return n;
    }

    /**
     * M75 guard (smoke tests, world tour): how far the plant meshes of a tank's miniature reach out of the tank, in interior
     * blocks (0: nowhere). {@code [0]} the static leaves as they were written into their buffers, {@code [1]} the swaying
     * meshes as the patch ({@link SwayKernel}) writes them, sampled at full sway and coral motion over a minute from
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
                // the mesh relative to its root corner, as the patch writes it (M77, the same kernel; without the scale to the tank)
                SwayKernel kn = new SwayKernel();
                PlantMeshRenderer.Mesh mesh = mm.cpu[j];
                float worst = 0;
                for (int s = 0; s < 12; s++) {
                    kn.begin(mesh, time + s * 107.3F, 1F, 1F);
                    for (PlantMeshRenderer.Layer l : mesh.layers) {
                        for (int q = 0; q < l.light.size(); q++) {
                            int mode = l.mode.getInt(q);
                            for (int c = 0; c < 4; c++) {
                                kn.vertex(l, q * 4 + c, mode);
                                worst = Math.max(worst, area.outside(kn.x, kn.y, kn.z));
                            }
                        }
                    }
                }
                out[1] = Math.max(out[1], worst);
                out[3]++;
            }
        }
        return out;
    }

    /**
     * M77, smoke tests: fixes the governor of the swaying plants ({@code g} on the threshold, {@code range} on the sway distance)
     * and overrides the time budget (ms); NaN = automatic / the config.
     */
    public static void swayGovernorForTest(double g, double range, double budgetMs) {
        SwayPatch.SCHEDULE.fixedG = g;
        SwayPatch.SCHEDULE.fixedRange = range;
        SwayPatch.budgetForTest = budgetMs;
        if (Double.isNaN(g) && Double.isNaN(range)) SwayPatch.SCHEDULE.reset();
    }

    /**
     * M77, smoke tests: the plants of the tanks in view in the sway stage, each {@code {species id, double[6] world box, amplitude
     * on screen in px, sum of its positions in the GPU buffer (NaN without), moving now, distance}}. Render thread (reads the
     * buffers back).
     */
    public static List<Object[]> swayProbes() {
        return MiniatureRenderer.swayProbes();
    }

    /** M77, smoke tests: projection times view of the last main pass (camera-relative), and the camera; for the picture guard. */
    public static org.joml.Matrix4f swayViewProjection() {
        return new org.joml.Matrix4f(MiniatureRenderer.VIEW_PROJ);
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
