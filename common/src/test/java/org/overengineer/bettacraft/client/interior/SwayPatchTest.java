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
 * that never move; the template keeps the rest pose there), and back at rest it is the rest pose again. 26.x: the block format
 * has every quad twice (front, then the back with the corners in the opposite order), the entity format once; both are written.
 */
class SwayPatchTest {
    private static final PlantMeshRenderer.Style OUT = new PlantMeshRenderer.Style(1.25F, 1.5F, 1.8F, 1.35F, 1.18F, false, 1.3F);

    @Test
    void patchWritesTheKernelPose() {
        int fast = 0, general = 0;
        for (PlantSpecies sp : PlantSpecies.values()) for (int clipped = 0; clipped < 2; clipped++) for (int sides = 1; sides <= 2; sides++) {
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
                int n = 0;
                for (PlantMeshRenderer.Layer l : m.layers) {
                    float[] v = l.v.elements();
                    for (int i = 0; i < l.light.size() * 4; i++, n++) {
                        float[] p = {v[i * PlantMeshRenderer.STRIDE], v[i * PlantMeshRenderer.STRIDE + 1], v[i * PlantMeshRenderer.STRIDE + 2]};
                        if (m.clip != null) m.clip.apply(p);
                        for (int side = 0; side < sides; side++) {
                            long r = at(tpl, n, side, stride, pos, sides);
                            MemoryUtil.memPutFloat(r, 40 + p[0]);
                            MemoryUtil.memPutFloat(r + 4, 3 + p[1]);
                            MemoryUtil.memPutFloat(r + 8, 20 + p[2]);
                        }
                    }
                }
                for (float time : new float[] {17.5F, 803.25F, 12001F}) {
                    SwayPatch.patch(mm, 0, tpl, time, 0.8F, 1F);
                    SwayKernel k = new SwayKernel();
                    k.begin(m, time, 0.8F, 1F);
                    double worst = 0;
                    int vi = 0;
                    for (PlantMeshRenderer.Layer l : m.layers) {
                        for (int q = 0; q < l.light.size(); q++) {
                            for (int c = 0; c < 4; c++, vi++) {
                                k.vertex(l, q * 4 + c, l.mode.getInt(q));
                                for (int side = 0; side < sides; side++) {
                                    long a = at(tpl, vi, side, stride, pos, sides);
                                    worst = Math.max(worst, Math.abs(MemoryUtil.memGetFloat(a) - 40 - k.x));
                                    worst = Math.max(worst, Math.abs(MemoryUtil.memGetFloat(a + 4) - 3 - k.y));
                                    worst = Math.max(worst, Math.abs(MemoryUtil.memGetFloat(a + 8) - 20 - k.z));
                                }
                            }
                        }
                    }
                    assertTrue(worst < 1e-4, sp + (clipped == 1 ? " clipped" : "") + " sides " + sides + " at " + time + ": " + worst + " off the kernel");
                }
                // back at rest: the rest pose everywhere
                SwayPatch.patch(mm, 0, tpl, 99F, 0F, 0F);
                n = 0;
                for (PlantMeshRenderer.Layer l : m.layers) {
                    float[] v = l.v.elements();
                    for (int i = 0; i < l.light.size() * 4; i++, n++) {
                        float[] p = {v[i * PlantMeshRenderer.STRIDE], v[i * PlantMeshRenderer.STRIDE + 1], v[i * PlantMeshRenderer.STRIDE + 2]};
                        if (m.clip != null) m.clip.apply(p);
                        for (int side = 0; side < sides; side++) {
                            long b0 = at(tpl, n, side, stride, pos, sides);
                            assertEquals(40 + p[0], MemoryUtil.memGetFloat(b0), 1e-4, sp + " x at rest");
                            assertEquals(3 + p[1], MemoryUtil.memGetFloat(b0 + 4), 1e-4, sp + " y at rest");
                            assertEquals(20 + p[2], MemoryUtil.memGetFloat(b0 + 8), 1e-4, sp + " z at rest");
                        }
                    }
                }
                // nothing before the plant's quads was touched
                for (long b = tpl.address; b < tpl.address + 2L * 4 * stride; b += 4) assertEquals(0F, MemoryUtil.memGetFloat(b), sp + " wrote before its quads");
            } finally {
                tpl.free();
            }
        }
        assertTrue(fast > 10 && general > 3, "both paths: " + fast + " fast, " + general + " general");
    }

    /** Where mesh vertex {@code n} lies in the template (the plant starts at quad 2), on the front or (26.x, block format) the back. */
    private static long at(SwayPatch.Template tpl, int n, int side, int stride, int pos, int sides) {
        int quad = n >> 2, corner = n & 3;
        int vertex = 2 * 4 + quad * 4 * sides + (side == 0 ? corner : 4 + 3 - corner);
        return tpl.address + (long) vertex * stride + pos;
    }
}
