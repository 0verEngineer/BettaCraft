package org.overengineer.bettacraft.client.interior;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.mojang.blaze3d.vertex.VertexConsumer;
import it.unimi.dsi.fastutil.longs.Long2IntOpenHashMap;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import net.minecraft.core.BlockPos;
import org.junit.jupiter.api.Test;
import org.overengineer.bettacraft.plants.PlantPart;
import org.overengineer.bettacraft.plants.PlantShapes;
import org.overengineer.bettacraft.plants.PlantSpecies;

/**
 * M70: the plant meshes built on worker threads (P6) are the same as on one thread, the precomputed sway (P5) moves the
 * vertices as the old per-vertex formula did, and the static stage (P1) writes every quad of the mesh at rest.
 */
class PlantMeshWorkerTest {
    private static final PlantMeshRenderer.Style OUT = new PlantMeshRenderer.Style(1.25F, 1.5F, 1.8F, 1.35F, 1.18F, false, 1.3F);

    private static PlantMeshRenderer.Collected collected(PlantSpecies sp, long seed) {
        PlantShapes.Shape shape = PlantShapes.of(sp, seed, 16, 20);
        Long2ObjectOpenHashMap<PlantPart> parts = new Long2ObjectOpenHashMap<>();
        parts.put(BlockPos.asLong(0, 0, 0), PlantPart.ROOT);
        int maxX = 0, maxY = 0, maxZ = 0, minX = 0, minY = 0, minZ = 0;
        for (PlantShapes.Voxel v : shape.at(sp.stages())) {
            if (v.part() == PlantPart.ROOT) continue;
            parts.put(BlockPos.asLong(v.x(), v.y(), v.z()), v.part());
            minX = Math.min(minX, v.x());
            minY = Math.min(minY, v.y());
            minZ = Math.min(minZ, v.z());
            maxX = Math.max(maxX, v.x());
            maxY = Math.max(maxY, v.y());
            maxZ = Math.max(maxZ, v.z());
        }
        BlockPos root = new BlockPos(5, 0, 7);
        return new PlantMeshRenderer.Collected(root, sp, parts, new Long2IntOpenHashMap(), root.getX() + minX, minY, root.getZ() + minZ,
                root.getX() + maxX, maxY, root.getZ() + maxZ);
    }

    private static float[] all(PlantMeshRenderer.Mesh m) {
        it.unimi.dsi.fastutil.floats.FloatArrayList out = new it.unimi.dsi.fastutil.floats.FloatArrayList();
        for (PlantMeshRenderer.Layer l : m.layers) out.addAll(l.v);
        return out.toFloatArray();
    }

    @Test
    void workerBuildsEqualOneThread() throws Exception {
        List<PlantMeshRenderer.Collected> plants = new ArrayList<>();
        for (PlantSpecies sp : PlantSpecies.values()) for (long seed = 1; seed <= 2; seed++) plants.add(collected(sp, seed * 31));
        List<float[]> serial = new ArrayList<>();
        for (PlantMeshRenderer.Collected c : plants) serial.add(all(PlantMeshRenderer.geometry(c, PlantMeshRenderer.Style.INSIDE)));
        ExecutorService pool = Executors.newFixedThreadPool(4);
        try {
            List<Future<float[]>> futures = new ArrayList<>();
            for (int round = 0; round < 2; round++)
                for (PlantMeshRenderer.Collected c : plants) futures.add(pool.submit(() -> all(PlantMeshRenderer.geometry(c, PlantMeshRenderer.Style.INSIDE))));
            for (int i = 0; i < futures.size(); i++) {
                assertArrayEquals(serial.get(i % plants.size()), futures.get(i).get(), plants.get(i % plants.size()).sp() + " differs on a worker");
            }
        } finally {
            pool.shutdownNow();
        }
    }

    @Test
    void precomputedSwayMatchesTheOldFormula() {
        double w = 0.045 * Math.PI * 2;
        int checked = 0;
        for (PlantSpecies sp : PlantSpecies.values()) {
            PlantMeshRenderer.Mesh m = PlantMeshRenderer.geometry(collected(sp, 77), OUT);
            if (m.swayMax <= 0) continue;
            for (PlantMeshRenderer.Layer l : m.layers) {
                int verts = l.light.size() * 4;
                float[] v = l.v.elements();
                for (int i = 0; i < verts; i += 7) {
                    float h = v[i * PlantMeshRenderer.STRIDE + 8];
                    for (float time : new float[] {0F, 13.37F, 4711.5F}) {
                        double amp = Math.min(m.swayMax, m.swayPerBlock * Math.pow(h, 1.25));
                        double oldX = amp * Math.sin(time * w + m.phase + h * 0.12);
                        double oldZ = amp * 0.6 * Math.cos(time * w * 0.8 + m.phase * 1.3 + h * 0.1);
                        double a = time * w + m.phase, c = time * w * 0.8 + m.phase * 1.3;
                        int p = i * PlantMeshRenderer.PRE;
                        float[] pre = l.pre;
                        double newX = pre[p] * (Math.sin(a) * pre[p + 2] + Math.cos(a) * pre[p + 1]);
                        double newZ = pre[p] * 0.6 * (Math.cos(c) * pre[p + 4] - Math.sin(c) * pre[p + 3]);
                        assertEquals(oldX, newX, 1e-4, sp + " x");
                        assertEquals(oldZ, newZ, 1e-4, sp + " z");
                        checked++;
                    }
                }
            }
        }
        assertTrue(checked > 1000);
    }

    /** Counts what the static stage writes. */
    private static final class Capture implements VertexConsumer {
        int vertices;
        float minY = Float.MAX_VALUE, minX = Float.MAX_VALUE;
        boolean finite = true;

        @Override
        public VertexConsumer addVertex(float x, float y, float z) {
            vertices++;
            minX = Math.min(minX, x);
            minY = Math.min(minY, y);
            finite &= Float.isFinite(x) && Float.isFinite(y) && Float.isFinite(z);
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
        public VertexConsumer setLineWidth(float width) {
            return this;
        }

        @Override
        public VertexConsumer setColor(int argb) {
            return this;
        }
    }

    @Test
    void staticStageWritesEveryQuadAtTheRoot() {
        for (PlantSpecies sp : PlantSpecies.values()) {
            PlantMeshRenderer.Mesh m = PlantMeshRenderer.geometry(collected(sp, 5), OUT);
            Capture c = new Capture();
            int n = PlantMeshRenderer.emitStatic(m, c, 100, 50, 200, true);
            assertEquals(m.vertices(), n, sp.toString());
            assertEquals(m.vertices(), c.vertices, sp.toString());
            assertTrue(c.finite, sp + " finite");
            if (n > 0) assertTrue(c.minY > 50 - 6 && c.minX > 100 - 15, sp + " offset by the root");
            // 1.21.11: two-sided for the cut-out terrain pipeline (it culls back faces)
            Capture two = new Capture();
            assertEquals(2 * m.vertices(), PlantMeshRenderer.emitStatic(m, two, 100, 50, 200, true, true), sp + " two-sided");
            assertEquals(2 * m.vertices(), two.vertices, sp + " two-sided");
        }
    }

    @Test
    void bakedShadeIsTheEntityLight() {
        // straight up: both lights from above, (y0 + y1) * 0.6 + 0.4 is above 1, so the colour stays
        int up = PlantMeshRenderer.shade(0xFF808080, 0, 1, 0);
        assertEquals(0x80, up & 255);
        // straight down: only the ambient 0.4
        int down = PlantMeshRenderer.shade(0xFFFFFFFF, 0, -1, 0);
        assertEquals(Math.round(255 * 0.4F), down & 255);
        assertEquals(0xFF000000, down & 0xFF000000, "alpha kept");
    }
}
