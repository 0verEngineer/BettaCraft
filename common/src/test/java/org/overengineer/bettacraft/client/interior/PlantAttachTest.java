package org.overengineer.bettacraft.client.interior;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import it.unimi.dsi.fastutil.longs.Long2IntOpenHashMap;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import org.joml.Vector3f;
import org.junit.jupiter.api.Test;
import org.overengineer.bettacraft.plants.PlantAttach;
import org.overengineer.bettacraft.plants.PlantPart;
import org.overengineer.bettacraft.plants.PlantShapes;
import org.overengineer.bettacraft.plants.PlantSpecies;

/**
 * M79.6: the turns of a plant on a side of a block ({@link PlantAttach}) and the mesh of such a plant: the world and the
 * upright frame are inverse proper rotations whose up is the face; the mesh of a plant on a side is the upright mesh turned
 * (vertices, normals, lights) and lies on the far side of its face, for every epiphyte and moss and every face.
 */
class PlantAttachTest {
    @Test
    void turnsAreInverseRotationsWithUpOnTheFace() {
        for (Direction f : Direction.values()) {
            BlockPos up = PlantAttach.toWorld(f, 0, 1, 0);
            assertEquals(f.getUnitVec3i(), up, "up of " + f);
            for (int x = -3; x <= 3; x++)
                for (int y = -3; y <= 3; y++)
                    for (int z = -3; z <= 3; z++) {
                        int wx = PlantAttach.wx(f, x, y, z), wy = PlantAttach.wy(f, x, y, z), wz = PlantAttach.wz(f, x, y, z);
                        assertEquals(x, PlantAttach.cx(f, wx, wy, wz));
                        assertEquals(y, PlantAttach.cy(f, wx, wy, wz));
                        assertEquals(z, PlantAttach.cz(f, wx, wy, wz));
                        Vector3f v = PlantAttach.toWorld(f, new Vector3f(x, y, z));
                        assertEquals(wx, v.x, 1e-6);
                        assertEquals(wy, v.y, 1e-6);
                        assertEquals(wz, v.z, 1e-6);
                    }
            // a proper rotation: x cross y = z (no mirror, so the quads keep their winding)
            Vector3f ex = PlantAttach.toWorld(f, new Vector3f(1, 0, 0)), ey = PlantAttach.toWorld(f, new Vector3f(0, 1, 0)),
                    ez = PlantAttach.toWorld(f, new Vector3f(0, 0, 1));
            Vector3f cross = new Vector3f(ex).cross(ey);
            assertEquals(ez.x, cross.x, 1e-6, f + " is a rotation");
            assertEquals(ez.y, cross.y, 1e-6, f + " is a rotation");
            assertEquals(ez.z, cross.z, 1e-6, f + " is a rotation");
        }
        assertTrue(PlantAttach.attachable(PlantSpecies.JAVA_FERN) && PlantAttach.attachable(PlantSpecies.JAVA_MOSS)
                && PlantAttach.attachable(PlantSpecies.TILLANDSIA) && PlantAttach.attachable(PlantSpecies.CUSHION_MOSS));
        assertFalse(PlantAttach.attachable(PlantSpecies.MARIMO) || PlantAttach.attachable(PlantSpecies.ROTALA)
                || PlantAttach.attachable(PlantSpecies.ZOANTHUS));
    }

    /** The collected blocks of a plant on face {@code f} as the renderer collects them (parts in the upright frame). */
    private static PlantMeshRenderer.Collected collected(PlantSpecies sp, long seed, Direction f) {
        PlantShapes.Shape shape = PlantShapes.of(sp, seed, 16, f == Direction.UP ? 20 : PlantAttach.sideRoom(16));
        Long2ObjectOpenHashMap<PlantPart> parts = new Long2ObjectOpenHashMap<>();
        parts.put(BlockPos.asLong(0, 0, 0), PlantPart.ROOT);
        int minX = 0, minY = 0, minZ = 0, maxX = 0, maxY = 0, maxZ = 0;
        for (PlantShapes.Voxel v : shape.at(sp.stages())) {
            if (v.part() == PlantPart.ROOT || f != Direction.UP && v.y() < 0) continue;
            parts.put(BlockPos.asLong(v.x(), v.y(), v.z()), v.part());
            BlockPos w = PlantAttach.toWorld(f, v.x(), v.y(), v.z());
            minX = Math.min(minX, w.getX());
            minY = Math.min(minY, w.getY());
            minZ = Math.min(minZ, w.getZ());
            maxX = Math.max(maxX, w.getX());
            maxY = Math.max(maxY, w.getY());
            maxZ = Math.max(maxZ, w.getZ());
        }
        BlockPos root = new BlockPos(40, 30, 50);
        return new PlantMeshRenderer.Collected(root, sp, parts, new Long2IntOpenHashMap(), root.getX() + minX, root.getY() + minY, root.getZ() + minZ,
                root.getX() + maxX, root.getY() + maxY, root.getZ() + maxZ, f);
    }

    @Test
    void sideMeshIsTheUprightMeshTurned() {
        int checked = 0;
        for (PlantSpecies sp : PlantSpecies.values()) {
            if (!PlantAttach.attachable(sp)) continue;
            PlantMeshRenderer.Mesh upright = PlantMeshRenderer.geometry(collected(sp, 99, Direction.UP), PlantMeshRenderer.Style.INSIDE);
            for (Direction f : Direction.values()) {
                if (f == Direction.UP) continue;
                // the same upright blocks (without those below the root) turned: compare with the upright mesh of those blocks
                PlantMeshRenderer.Collected c = collected(sp, 99, f);
                PlantMeshRenderer.Collected flat = new PlantMeshRenderer.Collected(c.root(), sp, c.parts(), c.tints(), 0, 0, 0, 1, 1, 1);
                PlantMeshRenderer.Mesh up = PlantMeshRenderer.geometry(flat, PlantMeshRenderer.Style.INSIDE);
                PlantMeshRenderer.Mesh side = PlantMeshRenderer.geometry(c, PlantMeshRenderer.Style.INSIDE);
                assertEquals(up.quads, side.quads, sp + " on " + f);
                Vector3f t = new Vector3f();
                for (int l = 0; l < up.layers.length; l++) {
                    float[] a = up.layers[l].v.toFloatArray(), b = side.layers[l].v.toFloatArray();
                    assertEquals(a.length, b.length);
                    for (int o = 0; o < a.length; o += PlantMeshRenderer.STRIDE) {
                        PlantAttach.toWorld(f, t.set(a[o] - 0.5F, a[o + 1] - 0.5F, a[o + 2] - 0.5F));
                        assertEquals(t.x + 0.5F, b[o], 1e-4, sp + " " + f + " x");
                        assertEquals(t.y + 0.5F, b[o + 1], 1e-4, sp + " " + f + " y");
                        assertEquals(t.z + 0.5F, b[o + 2], 1e-4, sp + " " + f + " z");
                        PlantAttach.toWorld(f, t.set(a[o + 5], a[o + 6], a[o + 7]));
                        assertEquals(t.x, b[o + 5], 1e-4, sp + " " + f + " normal");
                        assertEquals(t.y, b[o + 6], 1e-4, sp + " " + f + " normal");
                        assertEquals(t.z, b[o + 7], 1e-4, sp + " " + f + " normal");
                    }
                }
                // the plant stands away from its face: its vertices reach out along the face's normal, hardly behind it
                float[] e = side.extent();
                Vector3f n = new Vector3f(f.getStepX(), f.getStepY(), f.getStepZ());
                float out = Math.max(Math.max(e[0] * n.x, e[3] * n.x), 0) + Math.max(Math.max(e[1] * n.y, e[4] * n.y), 0) + Math.max(Math.max(e[2] * n.z, e[5] * n.z), 0);
                float back = 0;
                for (int k = 0; k < 3; k++) {
                    float nk = k == 0 ? n.x : k == 1 ? n.y : n.z;
                    if (nk > 0) back = Math.max(back, -e[k]);
                    if (nk < 0) back = Math.max(back, e[k + 3] - 1);
                }
                assertTrue(out > 1.5F, sp + " on " + f + " reaches out " + out);
                assertTrue(back < 0.6F, sp + " on " + f + " reaches " + back + " behind its face");
                // the lights are those of its blocks in the world
                for (int i = 0; i < side.lightPos.size(); i++) {
                    long k = side.lightPos.getLong(i);
                    int dx = BlockPos.getX(k) - 40, dy = BlockPos.getY(k) - 30, dz = BlockPos.getZ(k) - 50;
                    long upright0 = BlockPos.asLong(PlantAttach.cx(f, dx, dy, dz), PlantAttach.cy(f, dx, dy, dz), PlantAttach.cz(f, dx, dy, dz));
                    assertTrue(c.parts().containsKey(upright0) || upright0 == BlockPos.asLong(0, 0, 0), sp + " " + f + " light at a block of the plant");
                }
                checked++;
            }
            assertTrue(upright.quads > 0, sp + " has a mesh");
        }
        assertTrue(checked >= 5 * 20, "checked " + checked);
    }
}
