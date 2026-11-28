package org.overengineer.bettacraft.client.interior;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

/** M70: the stage choice of the miniature plants, the sway fade, the vertex budget and the VRAM budget (pure logic). */
class PlantStagesTest {
    @Test
    void swayDistanceNeverBeyondTheMeshDistance() {
        assertEquals(12, PlantStages.swayDistance(12, 32));
        assertEquals(8, PlantStages.swayDistance(24, 8));
        assertEquals(0, PlantStages.swayDistance(12, 0), "no meshes, no sway");
        assertEquals(0, PlantStages.swayDistance(0, 32), "sway off");
    }

    @Test
    void stageByDistance() {
        assertEquals(PlantStages.SWAY, PlantStages.stage(0, 12, 32));
        assertEquals(PlantStages.SWAY, PlantStages.stage(12, 12, 32));
        assertEquals(PlantStages.STATIC, PlantStages.stage(12.01, 12, 32));
        assertEquals(PlantStages.STATIC, PlantStages.stage(32, 12, 32));
        assertEquals(PlantStages.VOXEL, PlantStages.stage(32.01, 12, 32));
        assertEquals(PlantStages.VOXEL, PlantStages.stage(1, 12, 0), "mesh distance 0: always voxels");
        assertEquals(PlantStages.STATIC, PlantStages.stage(1, 0, 32), "sway distance 0: never sway");
    }

    @Test
    void swayFadesOutBeforeTheSwitch() {
        assertEquals(1F, PlantStages.fade(0, 12));
        assertEquals(1F, PlantStages.fade(10, 12));
        assertEquals(0.5F, PlantStages.fade(11, 12), 1e-6);
        assertEquals(0F, PlantStages.fade(12, 12), "at the switch the plant is at rest: no jump to the static stage");
        assertEquals(0F, PlantStages.fade(20, 12));
        float last = 2;
        for (double d = 9; d <= 13; d += 0.05) {
            float f = PlantStages.fade(d, 12);
            assertTrue(f <= last + 1e-6 && f >= 0 && f <= 1, "monotone");
            last = f;
        }
        // the corals stop moving at 8 blocks (or the sway distance when that is shorter)
        assertEquals(0F, PlantStages.coralFade(8, 12));
        assertEquals(1F, PlantStages.coralFade(6, 12));
        assertEquals(0F, PlantStages.coralFade(5, 5));
    }

    @Test
    void resourcesHaveHysteresis() {
        // coming closer: static from mesh + 4, CPU meshes from sway + 6
        assertEquals(0, PlantStages.resourceLevel(0, 36.5, 12, 32));
        assertEquals(1, PlantStages.resourceLevel(0, 36, 12, 32));
        assertEquals(1, PlantStages.resourceLevel(1, 18.5, 12, 32));
        assertEquals(2, PlantStages.resourceLevel(1, 18, 12, 32));
        // going away: kept until mesh + 8 / sway + 10
        assertEquals(1, PlantStages.resourceLevel(1, 40, 12, 32));
        assertEquals(0, PlantStages.resourceLevel(1, 40.5, 12, 32));
        assertEquals(2, PlantStages.resourceLevel(2, 22, 12, 32));
        assertEquals(1, PlantStages.resourceLevel(2, 22.5, 12, 32));
        assertEquals(0, PlantStages.resourceLevel(2, 1, 12, 0), "meshes off: nothing");
        assertEquals(1, PlantStages.resourceLevel(2, 1, 0, 32), "sway off: no CPU meshes");
    }

    @Test
    void vertexBudgetNearestFirstSkipsWhatDoesNotFit() {
        assertArrayEquals(new boolean[] {true, true, false, true}, PlantStages.vertexBudget(new int[] {20000, 30000, 20000, 5000}, 60000));
        assertArrayEquals(new boolean[] {false, true}, PlantStages.vertexBudget(new int[] {70000, 1000}, 60000), "a tank bigger than the budget stays static");
        assertArrayEquals(new boolean[] {true, true}, PlantStages.vertexBudget(new int[] {0, 0}, 0), "nothing to sway always fits");
        assertArrayEquals(new boolean[] {false}, PlantStages.vertexBudget(new int[] {1}, 0), "budget 0: nothing sways");
        int[] v = new int[50];
        java.util.Random r = new java.util.Random(70);
        for (int i = 0; i < v.length; i++) v[i] = r.nextInt(40000);
        boolean[] fit = PlantStages.vertexBudget(v, 60000);
        long sum = 0;
        for (int i = 0; i < v.length; i++) if (fit[i]) sum += v[i];
        assertTrue(sum <= 60000, "the swaying vertices never exceed the budget");
    }

    @Test
    void vramReleasesTheFarthestFirst() {
        long mb = 1024 * 1024;
        assertArrayEquals(new boolean[] {true, true, false, false}, PlantStages.vram(new long[] {100 * mb, 100 * mb, 100 * mb, 1}, 256 * mb),
                "from the first tank that does not fit on, every further one falls back to voxels");
        assertArrayEquals(new boolean[] {true, true, true}, PlantStages.vram(new long[] {0, 0, 0}, 256 * mb), "unknown sizes build");
        assertArrayEquals(new boolean[] {true, true}, PlantStages.vram(new long[] {256 * mb, 0}, 256 * mb));
    }

    @Test
    void distanceToTheNearestEdge() {
        assertEquals(0, PlantStages.distanceToBox(1, 1, 1, 0, 0, 0, 2, 2, 2), "inside");
        assertEquals(3, PlantStages.distanceToBox(5, 1, 1, 0, 0, 0, 2, 2, 2), 1e-9);
        assertEquals(5, PlantStages.distanceToBox(-3, -4, 1, 0, 0, 0, 2, 2, 2), 1e-9);
    }
}
