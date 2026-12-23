package org.overengineer.bettacraft.client.render;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

/**
 * M83.1: the kept answers of the occlusion test. A pond animal swimming a little keeps its answer (before, its box changed every
 * frame and every frame tested again); a tank keeps its point list while the camera stays on the same side.
 */
class OcclusionCacheTest {
    /** A stone wall at z = -1 from x -10 to 20, y -5 to 10. */
    private static final OcclusionRays.Grid WALL = (x, y, z) -> z == -1 && x >= -10 && x <= 20 && y >= -5 && y <= 10;
    /** The same wall only up to y = 4 (as high as the tank: its top is seen from above). */
    private static final OcclusionRays.Grid LOW = (x, y, z) -> z == -1 && x >= -10 && x <= 20 && y >= -5 && y <= 4;
    private static final OcclusionRays.Grid NOTHING = (x, y, z) -> false;
    private static final double M = OcclusionCache.ANIMAL_MARGIN;

    @Test
    void swimmingAnimalHitsTheCache() {
        OcclusionCache c = new OcclusionCache();
        Object fish = new Object();
        // hidden behind the wall: tested once, then kept for the same camera and tick while it swims within the margin
        assertTrue(c.hidden(fish, WALL, 3, 2.6, -6, 100, 2.0, 1.2, 1.0, 2.4, 1.5, 1.5, M));
        assertEquals(1, c.tests);
        assertTrue(c.hidden(fish, WALL, 3, 2.6, -6, 100, 2.1, 1.2, 1.05, 2.5, 1.5, 1.55, M));
        assertTrue(c.hidden(fish, WALL, 3, 2.6, -6, 100, 1.9, 1.25, 0.9, 2.3, 1.55, 1.4, M));
        assertEquals(1, c.tests, "the shifted boxes hit the cache");
        assertEquals(2, c.hits);
        // the next tick: a hidden answer is tested again (never late), with the same box and points
        assertTrue(c.hidden(fish, WALL, 3, 2.6, -6, 101, 2.1, 1.2, 1.05, 2.5, 1.5, 1.55, M));
        assertEquals(2, c.tests);
        assertEquals(1, c.pointLists, "the points are kept");
        // swum out of the widened box: a new box
        assertTrue(c.hidden(fish, WALL, 3, 2.6, -6, 101, 2.5, 1.2, 1.0, 2.9, 1.5, 1.5, M));
        assertEquals(3, c.tests);
        assertEquals(2, c.pointLists);
    }

    @Test
    void visibleAnimalKeepsItsAnswerWhileSwimming() {
        OcclusionCache c = new OcclusionCache();
        Object fish = new Object();
        assertFalse(c.hidden(fish, NOTHING, 3, 2.6, -6, 100, 2.0, 1.2, 1.0, 2.4, 1.5, 1.5, M));
        for (int f = 1; f <= 30; f++) {
            double dx = 0.2 * Math.sin(f * 0.3), dz = 0.2 * Math.cos(f * 0.3);
            assertFalse(c.hidden(fish, NOTHING, 3, 2.6, -6, 100 + f / 3, 2.0 + dx, 1.2, 1.0 + dz, 2.4 + dx, 1.5, 1.5 + dz, M));
        }
        assertEquals(2, c.tests, "30 frames of swimming: the first test and the one after " + OcclusionCache.VISIBLE_TICKS + " ticks");
    }

    @Test
    void tankKeepsItsPointsWhileTheCameraStaysOnOneSide() {
        OcclusionCache c = new OcclusionCache();
        Object tank = new Object();
        for (int f = 0; f < 20; f++) assertTrue(c.hidden(tank, LOW, 3 + f * 0.1, 2.6, -6 - f * 0.05, 100 + f, 0, 1, 0, 6, 4, 3, 0));
        assertEquals(20, c.tests, "a hidden tank is tested whenever the camera moved");
        assertEquals(1, c.pointLists);
        // the camera rises above the tank: its top face joins, a new list
        assertFalse(c.hidden(tank, LOW, 3, 12, -6, 200, 0, 1, 0, 6, 4, 3, 0));
        assertEquals(2, c.pointLists);
        // the same camera and tick: kept
        assertFalse(c.hidden(tank, LOW, 3, 12, -6, 200, 0, 1, 0, 6, 4, 3, 0));
        assertEquals(21, c.tests);
    }

    @Test
    void tankBoxMustBeTheSame() {
        OcclusionCache c = new OcclusionCache();
        Object tank = new Object();
        assertFalse(c.hidden(tank, NOTHING, 3, 2.6, -6, 100, 0, 1, 0, 6, 4, 3, 0));
        // a tank that grew (a new block): tested again at once, the box is not widened
        assertFalse(c.hidden(tank, NOTHING, 3, 2.6, -6, 100, 0, 1, 0, 6, 4, 4, 0));
        assertEquals(2, c.tests);
    }
}
