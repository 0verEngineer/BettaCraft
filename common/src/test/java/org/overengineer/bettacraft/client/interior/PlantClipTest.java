package org.overengineer.bettacraft.client.interior;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.mojang.blaze3d.vertex.VertexConsumer;
import it.unimi.dsi.fastutil.floats.FloatArrayList;
import it.unimi.dsi.fastutil.longs.Long2IntOpenHashMap;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import java.util.ArrayDeque;
import java.util.Locale;
import net.minecraft.core.BlockPos;
import org.junit.jupiter.api.Test;
import org.overengineer.bettacraft.plants.PlantPart;
import org.overengineer.bettacraft.plants.PlantShapes;
import org.overengineer.bettacraft.plants.PlantSpecies;

/**
 * M75: the plant meshes of a miniature stay in their tank. A plant by the glass has its blocks cut off by the wall, its mesh
 * did not stop there (the bubble tip anemone's round oral disc reached 6 interior blocks, a third of a tank block, out of
 * the tank into the world). Every mesh species, full grown, rooted 0 to 6 blocks from two walls (a corner), in the style of
 * the miniature: what the static leaves write lies in the tank; a plant in the middle gets no clip and stays exactly as it was.
 */
class PlantClipTest {
    /** The miniature's style without the atlas (no game in a unit test). */
    private static final PlantMeshRenderer.Style OUTSIDE = new PlantMeshRenderer.Style(1.25F, 1.5F, 1.8F, 1.35F, 1.18F, false, 1.3F);
    /** An interior of 4 x 2 x 4 tank blocks at scale 16. */
    private static final int SX = 64, SY = 32, SZ = 64;

    @Test
    void meshesByTheGlassStayInTheTank() {
        StringBuilder table = new StringBuilder();
        float worstBefore = 0;
        for (PlantSpecies sp : PlantSpecies.values()) {
            if (!sp.meshed()) continue;
            float before = 0, after = 0;
            for (long seed = 1; seed <= 6; seed++) {
                PlantShapes.Shape shape = PlantShapes.of(sp, seed * 7919L, 16, 24);
                for (int d = 0; d <= 6; d += 2) {
                    PlantMeshRenderer.Mesh m = mesh(sp, shape, d);
                    PlantClip area = PlantClip.region(SX, SY, SZ, 4, 2, 4, null, d, 0, d);
                    before = Math.max(before, written(m, area));
                    m.clip = PlantClip.forMesh(m, area);
                    after = Math.max(after, written(m, area));
                }
            }
            worstBefore = Math.max(worstBefore, before);
            table.append(String.format(Locale.ROOT, "%-24s out of the tank before %.2f, after %.2f%n", sp.name(), before, after));
            assertEquals(0F, after, 1e-4F, sp + " reaches out of the tank by the glass");
        }
        System.out.println("M75 plant meshes by the glass (interior blocks out of the tank):\n" + table);
        // the guard of the test itself: without the clip the meshes did reach out (the anemone's disc the furthest)
        assertTrue(worstBefore > 4, "the test no longer puts plants by the glass");
    }

    @Test
    void plantsInTheMiddleKeepTheirMesh() {
        for (PlantSpecies sp : new PlantSpecies[] {PlantSpecies.BUBBLE_TIP_ANEMONE, PlantSpecies.MUSHROOM_CORAL, PlantSpecies.AMAZON_SWORD, PlantSpecies.JAVA_FERN}) {
            PlantShapes.Shape shape = PlantShapes.of(sp, 4242L, 16, 24);
            PlantMeshRenderer.Mesh m = mesh(sp, shape, 32);
            assertNull(PlantClip.forMesh(m, PlantClip.region(SX, SY, SZ, 4, 2, 4, null, 32, 0, 32)), sp + " in the middle got a clip " + java.util.Arrays.toString(m.extent()) + " sway " + m.swayMax);
        }
    }

    @Test
    void freeShapesKeepTheMeshOutOfTheirMissingCells() {
        // an L of 2 x 1 x 2 tank blocks without the cell (1, 0, 1); the anemone rooted in cell (1, 0, 0) by that notch
        boolean[] cells = {true, true, true, false};
        PlantClip area = PlantClip.region(32, 16, 32, 2, 1, 2, cells, 24, 0, 13);
        PlantShapes.Shape shape = PlantShapes.of(PlantSpecies.BUBBLE_TIP_ANEMONE, 99L, 16, 14);
        PlantMeshRenderer.Mesh m = mesh(PlantSpecies.BUBBLE_TIP_ANEMONE, shape, 64);
        assertTrue(written(m, area) > 0.5F, "the anemone does not reach into the notch");
        m.clip = PlantClip.forMesh(m, area);
        assertEquals(0F, written(m, area), 1e-4F);
        // a point in the notch goes back to the nearest face of the root's cell
        float[] p = {4F, 3F, 6F}; // interior-local (28, 3, 19): in the missing cell
        area.apply(p);
        assertArrayEquals(new float[] {4F, 3F, 3F}, p, 1e-4F);
    }

    @Test
    void theDiscOfAnAnemoneByTheGlassIsFlattenedOnlyWhereItLeaves() {
        PlantShapes.Shape shape = PlantShapes.of(PlantSpecies.BUBBLE_TIP_ANEMONE, 7L, 16, 24);
        PlantMeshRenderer.Mesh m = mesh(PlantSpecies.BUBBLE_TIP_ANEMONE, shape, 1);
        PlantClip area = PlantClip.region(SX, SY, SZ, 4, 2, 4, null, 1, 0, 1);
        FloatArrayList free = positions(m);
        m.clip = PlantClip.forMesh(m, area);
        FloatArrayList clipped = positions(m);
        int moved = 0, inside = 0;
        for (int i = 0; i < free.size(); i += 3) {
            boolean in = area.outside(free.getFloat(i), free.getFloat(i + 1), free.getFloat(i + 2)) == 0;
            boolean same = free.getFloat(i) == clipped.getFloat(i) && free.getFloat(i + 1) == clipped.getFloat(i + 1) && free.getFloat(i + 2) == clipped.getFloat(i + 2);
            if (in) {
                inside++;
                assertTrue(same, "a vertex inside the tank was moved");
            } else if (!same) {
                moved++;
            }
        }
        assertTrue(moved > 0 && inside > moved, "moved " + moved + ", inside " + inside);
    }

    /**
     * The anemones of the showcase's reef rows stand 9 to 10 blocks apart: their discs touch, the renderer collects the blocks
     * of the neighbour's disc with the plant (same block), and the oral disc became 10 blocks wide around every root (over the
     * other anemones and out of the tank). With a neighbour the anemone reaches no further away from it than alone.
     */
    @Test
    void anemonesSideBySideKeepTheirOwnDisc() {
        PlantShapes.Shape a = PlantShapes.of(PlantSpecies.BUBBLE_TIP_ANEMONE, 5007L, 16, 24), b = PlantShapes.of(PlantSpecies.BUBBLE_TIP_ANEMONE, 5012L, 16, 24);
        Long2ObjectOpenHashMap<PlantPart> alone = new Long2ObjectOpenHashMap<>(), both = new Long2ObjectOpenHashMap<>();
        alone.put(0L, PlantPart.ROOT);
        for (PlantShapes.Voxel v : a.all()) if (v.part() != PlantPart.ROOT) alone.put(BlockPos.asLong(v.x(), v.y(), v.z()), v.part());
        both.putAll(alone);
        for (PlantShapes.Voxel v : b.all()) {
            long k = BlockPos.asLong(v.x() + 10, v.y(), v.z());
            if (v.part() == PlantPart.ROOT) both.put(k, PlantPart.ROOT);
            else both.putIfAbsent(k, v.part());
        }
        // the renderer's search: stops at the neighbour's root, at most 10 blocks to the side
        Long2ObjectOpenHashMap<PlantPart> seen = new Long2ObjectOpenHashMap<>();
        ArrayDeque<Long> q = new ArrayDeque<>();
        q.add(0L);
        seen.put(0L, PlantPart.ROOT);
        while (!q.isEmpty()) {
            long c = q.poll();
            for (int dy = -1; dy <= 1; dy++)
                for (int dz = -1; dz <= 1; dz++)
                    for (int dx = -1; dx <= 1; dx++) {
                        int nx = BlockPos.getX(c) + dx, ny = BlockPos.getY(c) + dy, nz = BlockPos.getZ(c) + dz;
                        long n = BlockPos.asLong(nx, ny, nz);
                        if (Math.abs(nx) > 10 || Math.abs(nz) > 10 || seen.containsKey(n) || !both.containsKey(n) || both.get(n) == PlantPart.ROOT) continue;
                        seen.put(n, both.get(n));
                        q.add(n);
                    }
        }
        float lone = build(PlantSpecies.BUBBLE_TIP_ANEMONE, alone).extent()[0], merged = build(PlantSpecies.BUBBLE_TIP_ANEMONE, seen).extent()[0];
        assertTrue(seen.size() > connected(alone).size(), "the neighbour's disc is not collected: the test no longer covers it");
        assertEquals(lone, merged, 0.05F, "the anemone reaches further with a neighbour on the other side");
    }

    private static PlantMeshRenderer.Mesh build(PlantSpecies sp, Long2ObjectOpenHashMap<PlantPart> parts) {
        PlantMeshBuilder b = new PlantMeshBuilder(BlockPos.ZERO, sp, parts, new Long2IntOpenHashMap(), OUTSIDE);
        b.build();
        b.m.prepareSway();
        return b.m;
    }

    // ------------------------------------------------------------------ helpers

    /** The mesh of a full-grown plant rooted {@code d} blocks from the walls at x = 0 and z = 0 (blocks beyond them cut off). */
    private static PlantMeshRenderer.Mesh mesh(PlantSpecies sp, PlantShapes.Shape shape, int d) {
        Long2ObjectOpenHashMap<PlantPart> all = new Long2ObjectOpenHashMap<>();
        all.put(0L, PlantPart.ROOT);
        for (PlantShapes.Voxel v : shape.all()) {
            if (v.part() == PlantPart.ROOT || v.x() + d < 0 || v.z() + d < 0 || v.y() >= SY) continue;
            all.put(BlockPos.asLong(v.x(), v.y(), v.z()), v.part());
        }
        PlantMeshBuilder b = new PlantMeshBuilder(BlockPos.ZERO, sp, connected(all), new Long2IntOpenHashMap(), OUTSIDE);
        b.build();
        b.m.prepareSway();
        return b.m;
    }

    /** The furthest a vertex the static leaves write lies out of the area (relative to the root corner). */
    private static float written(PlantMeshRenderer.Mesh m, PlantClip area) {
        float[] worst = {0};
        PlantMeshRenderer.emitStatic(m, new Sink(null), 0, 0, 0, false, area, worst);
        return worst[0];
    }

    private static FloatArrayList positions(PlantMeshRenderer.Mesh m) {
        FloatArrayList out = new FloatArrayList();
        PlantMeshRenderer.emitStatic(m, new Sink(out), 0, 0, 0, false);
        return out;
    }

    /** The 26-neighbourhood of the root, like the renderer collects a plant. */
    private static Long2ObjectOpenHashMap<PlantPart> connected(Long2ObjectOpenHashMap<PlantPart> all) {
        Long2ObjectOpenHashMap<PlantPart> out = new Long2ObjectOpenHashMap<>();
        ArrayDeque<Long> q = new ArrayDeque<>();
        q.add(0L);
        out.put(0L, PlantPart.ROOT);
        while (!q.isEmpty()) {
            long c = q.poll();
            for (int dy = -1; dy <= 1; dy++)
                for (int dz = -1; dz <= 1; dz++)
                    for (int dx = -1; dx <= 1; dx++) {
                        long n = BlockPos.asLong(BlockPos.getX(c) + dx, BlockPos.getY(c) + dy, BlockPos.getZ(c) + dz);
                        if (all.containsKey(n) && !out.containsKey(n)) {
                            out.put(n, all.get(n));
                            q.add(n);
                        }
                    }
        }
        return out;
    }

    private record Sink(FloatArrayList out) implements VertexConsumer {
        @Override
        public VertexConsumer addVertex(float x, float y, float z) {
            if (out != null) {
                out.add(x);
                out.add(y);
                out.add(z);
            }
            return this;
        }

        @Override
        public VertexConsumer setColor(int r, int g, int b, int a) {
            return this;
        }

        @Override
        public VertexConsumer setUv(float u, float v) {
            return this;
        }

        @Override
        public VertexConsumer setUv1(int u, int v) {
            return this;
        }

        @Override
        public VertexConsumer setUv2(int u, int v) {
            return this;
        }

        @Override
        public VertexConsumer setNormal(float x, float y, float z) {
            return this;
        }

        @Override
        public VertexConsumer setColor(int argb) {
            return this;
        }

        @Override
        public VertexConsumer setUv3(float u, float v) {
            return this;
        }

        @Override
        public VertexConsumer setLineWidth(float width) {
            return this;
        }
    }
}
