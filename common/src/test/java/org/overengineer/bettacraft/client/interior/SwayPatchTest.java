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
 * that never move; the template keeps the rest pose there), and back at rest it is the rest pose again.
 */
class SwayPatchTest {
    private static final PlantMeshRenderer.Style OUT = new PlantMeshRenderer.Style(1.25F, 1.5F, 1.8F, 1.35F, 1.18F, false, 1.3F);

    @Test
    void patchWritesTheKernelPose() {
        int fast = 0, general = 0;
        for (PlantSpecies sp : PlantSpecies.values()) for (int clipped = 0; clipped < 2; clipped++) {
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
            mm.rootQuadCount = new int[] {m.quads};
            int stride = 52, pos = 0; // an extended (shader pack) format: the stride is not 32
            SwayPatch.Template tpl = SwayPatch.Template.forTest((m.quads + 4) * 4, stride, pos);
            try {
                // the template as uploaded: the rest pose plus the root (what emitStatic wrote)
                long r = tpl.address + 2L * 4 * stride + pos;
                for (PlantMeshRenderer.Layer l : m.layers) {
                    float[] v = l.v.elements();
                    for (int i = 0; i < l.light.size() * 4; i++, r += stride) {
                        float[] p = {v[i * PlantMeshRenderer.STRIDE], v[i * PlantMeshRenderer.STRIDE + 1], v[i * PlantMeshRenderer.STRIDE + 2]};
                        if (m.clip != null) m.clip.apply(p);
                        MemoryUtil.memPutFloat(r, 40 + p[0]);
                        MemoryUtil.memPutFloat(r + 4, 3 + p[1]);
                        MemoryUtil.memPutFloat(r + 8, 20 + p[2]);
                    }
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
                                worst = Math.max(worst, Math.abs(MemoryUtil.memGetFloat(a) - 40 - k.x));
                                worst = Math.max(worst, Math.abs(MemoryUtil.memGetFloat(a + 4) - 3 - k.y));
                                worst = Math.max(worst, Math.abs(MemoryUtil.memGetFloat(a + 8) - 20 - k.z));
                                a += stride;
                            }
                        }
                    }
                    assertTrue(worst < 1e-4, sp + (clipped == 1 ? " clipped" : "") + " at " + time + ": " + worst + " off the kernel");
                }
                // back at rest: the rest pose everywhere
                SwayPatch.patch(mm, 0, tpl, 99F, 0F, 0F);
                long b0 = tpl.address + 2L * 4 * stride + pos;
                for (PlantMeshRenderer.Layer l : m.layers) {
                    float[] v = l.v.elements();
                    for (int i = 0; i < l.light.size() * 4; i++, b0 += stride) {
                        float[] p = {v[i * PlantMeshRenderer.STRIDE], v[i * PlantMeshRenderer.STRIDE + 1], v[i * PlantMeshRenderer.STRIDE + 2]};
                        if (m.clip != null) m.clip.apply(p);
                        assertEquals(40 + p[0], MemoryUtil.memGetFloat(b0), 1e-4, sp + " x at rest");
                        assertEquals(3 + p[1], MemoryUtil.memGetFloat(b0 + 4), 1e-4, sp + " y at rest");
                        assertEquals(20 + p[2], MemoryUtil.memGetFloat(b0 + 8), 1e-4, sp + " z at rest");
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

    /**
     * 1.21.11: the cut-out terrain pipeline culls back faces, so the block-format leaves hold every quad twice (front, then the
     * back with the corners in reverse order); the patch writes both with the kernel's pose, the fast path and the general one.
     */
    @Test
    void patchWritesBothSidesOfTwoSidedQuads() {
        int fast = 0, general = 0;
        for (PlantSpecies sp : PlantSpecies.values()) for (int clipped = 0; clipped < 2; clipped++) {
            PlantMeshRenderer.Mesh m = PlantMeshRenderer.geometry(SwayKernelTest.collected(sp, 13, 16), OUT);
            if (m.quads == 0) continue;
            if (clipped == 1) m.clip = PlantClip.box(-1.5F, -0.2F, -1.5F, 2.5F, 5F, 2.5F);
            if (m.coralModes == 0) fast++;
            else general++;
            MiniatureMesh mm = new MiniatureMesh();
            mm.cpu = new PlantMeshRenderer.Mesh[] {m};
            mm.rootKeys = new long[] {BlockPos.asLong(40, 3, 20)};
            mm.rootQuadStart = new int[] {2};
            mm.rootQuadCount = new int[] {m.quads * 2};
            int stride = 52, pos = 0;
            SwayPatch.Template tpl = SwayPatch.Template.forTest((m.quads * 2 + 4) * 4, stride, pos, 2);
            try {
                // the template as uploaded: the rest pose plus the root, every quad front and back (what emitStatic two-sided wrote)
                long r = tpl.address + 2L * 4 * stride + pos;
                for (PlantMeshRenderer.Layer l : m.layers) {
                    float[] v = l.v.elements();
                    for (int q = 0; q < l.light.size(); q++, r += 8L * stride) {
                        for (int k = 0; k < 8; k++) {
                            int i = q * 4 + (k < 4 ? k : 7 - k);
                            float[] p = {v[i * PlantMeshRenderer.STRIDE], v[i * PlantMeshRenderer.STRIDE + 1], v[i * PlantMeshRenderer.STRIDE + 2]};
                            if (m.clip != null) m.clip.apply(p);
                            MemoryUtil.memPutFloat(r + (long) k * stride, 40 + p[0]);
                            MemoryUtil.memPutFloat(r + (long) k * stride + 4, 3 + p[1]);
                            MemoryUtil.memPutFloat(r + (long) k * stride + 8, 20 + p[2]);
                        }
                    }
                }
                for (float time : new float[] {17.5F, 803.25F}) {
                    SwayPatch.patch(mm, 0, tpl, time, 0.8F, 1F);
                    SwayKernel kn = new SwayKernel();
                    kn.begin(m, time, 0.8F, 1F);
                    long a = tpl.address + 2L * 4 * stride + pos;
                    double worst = 0;
                    for (PlantMeshRenderer.Layer l : m.layers) {
                        for (int q = 0; q < l.light.size(); q++, a += 8L * stride) {
                            for (int c = 0; c < 4; c++) {
                                kn.vertex(l, q * 4 + c, l.mode.getInt(q));
                                for (long w : new long[] {a + (long) c * stride, a + (long) (7 - c) * stride}) {
                                    worst = Math.max(worst, Math.abs(MemoryUtil.memGetFloat(w) - 40 - kn.x));
                                    worst = Math.max(worst, Math.abs(MemoryUtil.memGetFloat(w + 4) - 3 - kn.y));
                                    worst = Math.max(worst, Math.abs(MemoryUtil.memGetFloat(w + 8) - 20 - kn.z));
                                }
                            }
                        }
                    }
                    assertTrue(worst < 1e-4, sp + (clipped == 1 ? " clipped" : "") + " two-sided at " + time + ": " + worst + " off the kernel");
                }
                // nothing before or after the plant's quads was touched
                for (long b = tpl.address; b < tpl.address + 2L * 4 * stride; b += 4) assertEquals(0F, MemoryUtil.memGetFloat(b), sp + " wrote before its quads");
                long end = tpl.address + (2L + m.quads * 2L) * 4 * stride;
                for (long b = end; b < tpl.address + tpl.size(); b += 4) assertEquals(0F, MemoryUtil.memGetFloat(b), sp + " wrote after its quads");
            } finally {
                tpl.free();
            }
        }
        assertTrue(fast > 10 && general > 3, "both paths: " + fast + " fast, " + general + " general");
    }
}
