package org.overengineer.bettacraft.client.render;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

/** M80.9: when the critter mesh of a tank counts as stale (the animals it shows, how far they may move before it is rebuilt). */
class CritterMeshesTest {
    @Test
    void staleDistanceIsAQuarterPixelAtTheAnimalsDistance() {
        // a quarter of a pixel of a 1080p screen at 70 degrees is about 0.00032 rad; 0.00025 blocks per block of distance, at least 0.0005
        assertEquals(0.0005, CritterRenderer.staleDistance(1), 1e-9);
        assertEquals(0.004, CritterRenderer.staleDistance(16 * 16), 1e-9);
        assertEquals(0.012, CritterRenderer.staleDistance(48 * 48), 1e-9);
    }

    @Test
    void anAnimalIsStaleWhenItMovedTurnedOrChanged() {
        CritterMeshes.Plan p = new CritterMeshes.Plan(false, 0xF000F0, false, null);
        for (int i = 0; i < 100; i++) p.animal(i + 7, i, 64, 2 * i, i * 3F, 1, 42 + i); // grows past its first capacity
        CritterMeshes.Batch b = new CritterMeshes.Batch();
        assertFalse(b.usable(false));
        b.adopt(p);
        assertTrue(b.usable(false));
        assertFalse(b.usable(true), "built without a shader pack: not drawn with one");
        assertEquals(100, b.count());
        assertEquals(-1, b.slot(6));
        int s = b.slot(57);
        assertEquals(50, s);
        double eps = 0.004;
        assertFalse(b.stale(s, 50, 64, 100, 150F, 1, 92, eps), "where it was built");
        assertFalse(b.stale(s, 50.003, 64, 100, 151.5F, 1, 92, eps), "below the thresholds");
        assertTrue(b.stale(s, 50.005, 64, 100, 150F, 1, 92, eps), "moved");
        assertTrue(b.stale(s, 50, 64, 100, 152.5F, 1, 92, eps), "turned");
        assertTrue(b.stale(s, 50, 64, 100, 150F, 2, 92, eps), "another level of detail");
        assertTrue(b.stale(s, 50, 64, 100, 150F, 1, 93, eps), "another look");
        assertFalse(b.stale(s, 50, 64, 100, 150F + 360F, 1, 92, eps), "the same heading");
    }

    @Test
    void rebuildsAreThrottled() {
        CritterMeshes.Batch b = new CritterMeshes.Batch();
        assertTrue(b.canSubmit(10_000_000_000L, 20));
        b.adopt(new CritterMeshes.Plan(true, 0, false, null));
        assertTrue(b.usable(true));
    }
}
