package org.overengineer.bettacraft.client.interior;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import net.minecraft.core.BlockPos;
import org.junit.jupiter.api.Test;
import org.lwjgl.system.MemoryUtil;
import org.overengineer.bettacraft.plants.PlantSpecies;

/**
 * M77: what the patch writes into a cell's template is the pose of {@link SwayKernel} plus the root offset, for every species,
 * in the format's stride (the fast path for plants without coral motions and clip writes only x and z and skips the vertices
 * that never move; the template keeps the rest pose there), and back at rest it is the rest pose again. 26.x: the static leaves
 * carry every quad twice (front, then the back with the corners in reverse order) except in the entity format; both sides get
 * the same pose.
 */
class SwayPatchTest {
    private static final PlantMeshRenderer.Style OUT = new PlantMeshRenderer.Style(1.25F, 1.5F, 1.8F, 1.35F, 1.18F, false, 1.3F);

    @Test
    void patchWritesTheKernelPose() {
        int fast = 0, general = 0;
        for (int sides = 1; sides <= 2; sides++) for (PlantSpecies sp : PlantSpecies.values()) for (int clipped = 0; clipped < 2; clipped++) {
            PlantMeshRenderer.Mesh m = PlantMeshRenderer.geometry(SwayKernelTest.collected(sp, 13, 16), OUT);
            if (m.quads == 0) continue;
            // a tight tank around the plant: the sway pushes leaves against its walls, the clip keeps them in
            if (clipped == 1) m.clip = PlantClip.box(-1.5F, -0.2F, -1.5F, 2.5F, 5F, 2.5F);
            if (m.coralModes == 0) fast++;
            else general++;
            MiniatureMesh mm = new MiniatureMesh();
            mm.cpu = new PlantMeshRenderer.Mesh[] {m};
            mm.rootKeys = new long[] {BlockPos.asLong(40, 3, 20)};
            mm.rootQuadStart = new int[] {2};
            mm.rootQuadCount = new int[] {m.quads * sides};
            int stride = 52, pos = 0; // an extended (shader pack) format: the stride is not 32
            SwayPatch.Template tpl = SwayPatch.Template.forTest((m.quads * sides + 4) * 4, stride, pos, sides);
            try {
                // the template as uploaded: the rest pose plus the root (what emitStatic wrote)
                long r = tpl.address + 2L * 4 * stride + pos;
                for (PlantMeshRenderer.Layer l : m.layers) {
                    float[] v = l.v.elements();
                    for (int i = 0; i < l.light.size() * 4; i++) {
                        float[] p = {v[i * PlantMeshRenderer.STRIDE], v[i * PlantMeshRenderer.STRIDE + 1], v[i * PlantMeshRenderer.STRIDE + 2]};
                        if (m.clip != null) m.clip.apply(p);
                        for (int side = 0; side < sides; side++) {
                            long w = vertex(r, i, side, sides, stride);
                            MemoryUtil.memPutFloat(w, 40 + p[0]);
                            MemoryUtil.memPutFloat(w + 4, 3 + p[1]);
                            MemoryUtil.memPutFloat(w + 8, 20 + p[2]);
                        }
                    }
                    r += (long) l.light.size() * 4 * sides * stride;
                }
                for (float time : new float[] {17.5F, 803.25F, 12001F}) {
                    SwayPatch.patch(mm, 0, tpl, time, 0.8F, 1F);
                    SwayKernel k = new SwayKernel();
                    k.begin(m, time, 0.8F, 1F);
                    long a = tpl.address + 2L * 4 * stride + pos;
                    double worst = 0;
                    for (PlantMeshRenderer.Layer l : m.layers) {
                        for (int q = 0; q < l.light.size(); q++) {
                            for (int c = 0; c < 4; c++) {
                                k.vertex(l, q * 4 + c, l.mode.getInt(q));
                                for (int side = 0; side < sides; side++) {
                                    long w = vertex(a, q * 4 + c, side, sides, stride);
                                    worst = Math.max(worst, Math.abs(MemoryUtil.memGetFloat(w) - 40 - k.x));
                                    worst = Math.max(worst, Math.abs(MemoryUtil.memGetFloat(w + 4) - 3 - k.y));
                                    worst = Math.max(worst, Math.abs(MemoryUtil.memGetFloat(w + 8) - 20 - k.z));
                                }
                            }
                        }
                        a += (long) l.light.size() * 4 * sides * stride;
                    }
                    assertTrue(worst < 1e-4, sp + (clipped == 1 ? " clipped" : "") + " (" + sides + " sides) at " + time + ": " + worst + " off the kernel");
                }
                // back at rest: the rest pose everywhere
                SwayPatch.patch(mm, 0, tpl, 99F, 0F, 0F);
                long b0 = tpl.address + 2L * 4 * stride + pos;
                for (PlantMeshRenderer.Layer l : m.layers) {
                    float[] v = l.v.elements();
                    for (int i = 0; i < l.light.size() * 4; i++) {
                        float[] p = {v[i * PlantMeshRenderer.STRIDE], v[i * PlantMeshRenderer.STRIDE + 1], v[i * PlantMeshRenderer.STRIDE + 2]};
                        if (m.clip != null) m.clip.apply(p);
                        for (int side = 0; side < sides; side++) {
                            long w = vertex(b0, i, side, sides, stride);
                            assertEquals(40 + p[0], MemoryUtil.memGetFloat(w), 1e-4, sp + " x at rest");
                            assertEquals(3 + p[1], MemoryUtil.memGetFloat(w + 4), 1e-4, sp + " y at rest");
                            assertEquals(20 + p[2], MemoryUtil.memGetFloat(w + 8), 1e-4, sp + " z at rest");
                        }
                    }
                    b0 += (long) l.light.size() * 4 * sides * stride;
                }
                // nothing before the plant's quads was touched
                for (long b = tpl.address; b < tpl.address + 2L * 4 * stride; b += 4) assertEquals(0F, MemoryUtil.memGetFloat(b), sp + " wrote before its quads");
            } finally {
                tpl.free();
            }
        }
        assertTrue(fast > 10 && general > 3, "both paths: " + fast + " fast, " + general + " general");
    }

    /**
     * Where vertex {@code i} of a layer (from the layer's first quad at {@code layer}) lies for {@code side}: the front corners
     * in order, the back corners (26.x, the second side) in reverse order after them.
     */
    private static long vertex(long layer, int i, int side, int sides, int stride) {
        int q = i / 4, c = i % 4;
        long quad = layer + (long) q * 4 * sides * stride;
        return side == 0 ? quad + (long) c * stride : quad + (long) (7 - c) * stride;
    }
}
