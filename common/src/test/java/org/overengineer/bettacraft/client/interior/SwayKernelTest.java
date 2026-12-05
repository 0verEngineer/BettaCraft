package org.overengineer.bettacraft.client.interior;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import it.unimi.dsi.fastutil.longs.Long2IntOpenHashMap;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import net.minecraft.core.BlockPos;
import org.junit.jupiter.api.Test;
import org.overengineer.bettacraft.plants.PlantPart;
import org.overengineer.bettacraft.plants.PlantShapes;
import org.overengineer.bettacraft.plants.PlantSpecies;

/**
 * M77 (A2): the shared pose kernel ({@link SwayKernel}, coral trigonometry once per plant) moves every vertex of every species
 * as the per-vertex formula of {@code drawAt} before M77 did (copied below as the reference), within 1e-4 interior blocks, at
 * full and faded sway and coral motion, with polyps closing.
 */
class SwayKernelTest {
    private static final PlantMeshRenderer.Style OUT = new PlantMeshRenderer.Style(1.25F, 1.5F, 1.8F, 1.35F, 1.18F, false, 1.3F);
    private static final float[] TIMES = new float[20];

    static {
        for (int i = 0; i < TIMES.length; i++) TIMES[i] = i * 1187.3F + 0.37F * i; // up to a day of game time
    }

    static PlantMeshRenderer.Collected collected(PlantSpecies sp, long seed, int scale) {
        PlantShapes.Shape shape = PlantShapes.of(sp, seed, scale, 20);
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

    /** The per-vertex formula of drawAt before M77 (P5 sway, coral trigonometry per vertex), without the clip. */
    private static float[] old(PlantMeshRenderer.Mesh m, PlantMeshRenderer.Layer l, int q, int k, float time, float sway, float anim, float closedScale) {
        double w = 0.045 * Math.PI * 2;
        boolean swaying = m.swayMax > 0 && sway > 0;
        float sA = 0, cA = 0, sC = 0, cC = 0;
        if (swaying) {
            double a = time * w + m.phase, c = time * w * 0.8 + m.phase * 1.3;
            sA = (float) Math.sin(a);
            cA = (float) Math.cos(a);
            sC = (float) Math.sin(c);
            cC = (float) Math.cos(c);
        }
        boolean animate = anim > 0;
        float[] v = l.v.elements();
        int mode = l.mode.getInt(q);
        int o = (q * 4 + k) * PlantMeshRenderer.STRIDE;
        float x = v[o], y = v[o + 1], z = v[o + 2];
        if (mode != PlantMeshRenderer.ANIM_NONE && animate) {
            float ax = v[o + 9], ay = v[o + 10], az = v[o + 11], wt = v[o + 12] * anim, ph = v[o + 13];
            float scale = 1, amp = 0, f = 0.3F;
            switch (mode) {
                case PlantMeshRenderer.ANIM_WIGGLE -> amp = 0.12F;
                case PlantMeshRenderer.ANIM_TUFT -> {
                    amp = 0.06F;
                    f = 0.45F;
                }
                case PlantMeshRenderer.ANIM_POLYP -> {
                    amp = 0.08F;
                    scale = closedScale;
                }
                case PlantMeshRenderer.ANIM_PULSE -> {
                    amp = 0.22F;
                    f = 0.09F;
                    scale = 1 + 0.12F * wt * (float) Math.sin(time * 0.06F + ph);
                }
                case PlantMeshRenderer.ANIM_RISE -> {
                    y += wt * 0.28F * (float) Math.sin(time * 0.025F + ph);
                    x += wt * 0.05F * (float) Math.sin(time * 0.02F + ph * 2);
                }
                default -> { }
            }
            if (scale != 1) {
                x = ax + (x - ax) * scale;
                y = ay + (y - ay) * scale;
                z = az + (z - az) * scale;
            }
            if (amp > 0) {
                x += wt * amp * (float) Math.sin(time * f + ph);
                z += wt * amp * (float) Math.cos(time * f * 0.83F + ph * 1.3F);
                y += wt * amp * 0.3F * (float) Math.sin(time * f * 1.3F + ph);
            }
        }
        if (swaying) {
            int p = (q * 4 + k) * PlantMeshRenderer.PRE;
            float[] pre = l.pre;
            float amp = pre[p] * sway;
            x += amp * (sA * pre[p + 2] + cA * pre[p + 1]);
            z += amp * 0.6F * (cC * pre[p + 4] - sC * pre[p + 3]);
        }
        return new float[] {x, y, z};
    }

    private static double worst(PlantMeshRenderer.Mesh m, float time, float sway, float anim, int[] count) {
        SwayKernel kernel = new SwayKernel();
        kernel.begin(m, time, sway, anim);
        boolean polyps = anim > 0 && m.anyDisturbance(time);
        double worst = 0;
        for (PlantMeshRenderer.Layer l : m.layers) {
            float[] v = l.v.elements();
            for (int q = 0; q < l.light.size(); q++) {
                for (int k = 0; k < 4; k++) {
                    int o = (q * 4 + k) * PlantMeshRenderer.STRIDE;
                    float closed = polyps ? m.closed(v[o + 9], v[o + 10], v[o + 11], time) : 0;
                    float[] ref = old(m, l, q, k, time, sway, anim, 1 - 0.8F * anim * closed);
                    kernel.vertex(l, q * 4 + k, l.mode.getInt(q));
                    worst = Math.max(worst, Math.max(Math.abs(ref[0] - kernel.x), Math.max(Math.abs(ref[1] - kernel.y), Math.abs(ref[2] - kernel.z))));
                    count[0]++;
                }
            }
        }
        return worst;
    }

    @Test
    void kernelMatchesTheOldFormulaForEverySpecies() {
        int[] count = new int[1];
        int corals = 0;
        for (PlantSpecies sp : PlantSpecies.values()) {
            for (PlantMeshRenderer.Style style : new PlantMeshRenderer.Style[] {OUT, PlantMeshRenderer.Style.INSIDE}) {
                PlantMeshRenderer.Mesh m = PlantMeshRenderer.geometry(collected(sp, 31, 16), style);
                if (m.coralModes != 0) corals++;
                double worst = 0;
                for (float t : TIMES) {
                    worst = Math.max(worst, worst(m, t, 1F, 1F, count));
                    worst = Math.max(worst, worst(m, t, 0.4F, 0.7F, count));
                }
                assertTrue(worst < 1e-4, sp + " " + (style == OUT ? "outside" : "inside") + ": " + worst + " interior blocks off the old formula");
            }
        }
        assertTrue(corals > 0, "no coral mesh among the species");
        assertTrue(count[0] > 100_000, "too few vertices compared: " + count[0]);
    }

    @Test
    void closingPolypsMatchTheOldFormula() {
        int reactive = 0;
        int[] count = new int[1];
        for (PlantSpecies sp : PlantSpecies.values()) {
            PlantMeshRenderer.Mesh m = PlantMeshRenderer.geometry(collected(sp, 7, 16), OUT);
            if (!m.reactive) continue;
            reactive++;
            float[] e = m.extent();
            m.disturb((e[0] + e[3]) / 2, (e[1] + e[4]) / 2, (e[2] + e[5]) / 2, 100F);
            for (float t : new float[] {101F, 103F, 110F, 150F}) assertTrue(worst(m, t, 1F, 1F, count) < 1e-4, sp + " at " + t);
        }
        assertTrue(reactive > 0, "no species with reactive polyps");
    }

    @Test
    void restPoseIsTheMeshAtRest() {
        SwayKernel kernel = new SwayKernel();
        for (PlantSpecies sp : PlantSpecies.values()) {
            PlantMeshRenderer.Mesh m = PlantMeshRenderer.geometry(collected(sp, 3, 16), OUT);
            assertEquals(false, kernel.begin(m, 1234F, 0F, 0F), sp + " moves at rest");
            for (PlantMeshRenderer.Layer l : m.layers) {
                float[] v = l.v.elements();
                for (int i = 0; i < l.light.size() * 4; i++) {
                    kernel.vertex(l, i, l.mode.getInt(i / 4));
                    int o = i * PlantMeshRenderer.STRIDE;
                    assertEquals(v[o], kernel.x, 0F);
                    assertEquals(v[o + 1], kernel.y, 0F);
                    assertEquals(v[o + 2], kernel.z, 0F);
                }
            }
        }
    }

    @Test
    void speedsFollowTheAmplitudes() {
        for (PlantSpecies sp : PlantSpecies.values()) {
            PlantMeshRenderer.Mesh m = PlantMeshRenderer.geometry(collected(sp, 11, 16), OUT);
            assertEquals(m.swayMax * SwayKernel.W * 20, m.swaySpeed, 1e-4, sp + " sway speed");
            if (m.coralModes == 0) assertEquals(0F, m.coralSpeed, sp + " coral speed without corals");
        }
    }
}
