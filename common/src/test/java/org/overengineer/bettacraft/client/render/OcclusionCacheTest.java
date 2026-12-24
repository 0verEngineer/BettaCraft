package org.overengineer.bettacraft.client.render;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

/**
 * M83.1: the kept answers of the occlusion test. A pond animal swimming a little keeps its answer (before, its box changed every
 * tick and was tested again); a hidden tank keeps its answer while the camera moves less than a quarter block, for at most 10
 * ticks and while no block between changed; a tank keeps its point list while the camera stays on the same side.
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
        // hidden behind the wall: tested once, then kept while it swims within the margin
        assertTrue(c.hidden(fish, WALL, 3, 2.6, -6, 100, 2.0, 1.2, 1.0, 2.4, 1.5, 1.5, M));
        assertEquals(1, c.tests);
        assertTrue(c.hidden(fish, WALL, 3, 2.6, -6, 100, 2.1, 1.2, 1.05, 2.5, 1.5, 1.55, M));
        assertTrue(c.hidden(fish, WALL, 3, 2.6, -6, 101, 1.9, 1.25, 0.9, 2.3, 1.55, 1.4, M));
        assertEquals(1, c.tests, "the shifted boxes hit the cache");
        assertEquals(2, c.hits);
        // ten ticks later a hidden answer is tested again, with the same box and points
        assertTrue(c.hidden(fish, WALL, 3, 2.6, -6, 110, 2.1, 1.2, 1.05, 2.5, 1.5, 1.55, M));
        assertEquals(2, c.tests);
        assertEquals(1, c.pointLists, "the points are kept");
        // swum out of its margin: a new box
        assertTrue(c.hidden(fish, WALL, 3, 2.6, -6, 110, 2.5, 1.2, 1.0, 2.9, 1.5, 1.5, M));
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
    void hiddenTankIsTestedAgainEveryQuarterBlock() {
        OcclusionCache c = new OcclusionCache();
        Object tank = new Object();
        // the camera walks sideways 0.1 blocks per frame, three frames per tick
        for (int f = 0; f < 30; f++) assertTrue(c.hidden(tank, LOW, 3 + f * 0.1, 2.6, -6, 100 + f / 3, 0, 1, 0, 6, 4, 3, 0));
        assertEquals(10, c.tests, "a test every 0.3 blocks (the first step past a quarter block)");
        assertEquals(1, c.pointLists);
        // standing still: tested again after 10 ticks
        long before = c.tests;
        for (int t = 0; t < 25; t++) assertTrue(c.hidden(tank, LOW, 6, 2.6, -6, 200 + t, 0, 1, 0, 6, 4, 3, 0));
        assertEquals(before + 3, c.tests, "ticks 200, 210, 220");
        // the camera rises above the tank: its top face joins, a new list
        assertFalse(c.hidden(tank, LOW, 3, 12, -6, 300, 0, 1, 0, 6, 4, 3, 0));
        assertEquals(2, c.pointLists);
    }

    @Test
    void blockChangedBetweenTestsAgainAtOnce() {
        OcclusionCache c = new OcclusionCache();
        Object tank = new Object();
        boolean[] hole = {false};
        OcclusionRays.Grid g = (x, y, z) -> WALL.occludes(x, y, z) && !(hole[0] && x == 3 && y == 2 && z == -1);
        assertTrue(c.hidden(tank, g, 3.2, 2.6, -6, 100, 0, 1, 0, 6, 4, 3, 0));
        // a block far away changed: kept
        c.blockChanged(100, 2, 50);
        assertTrue(c.hidden(tank, g, 3.2, 2.6, -6, 100, 0, 1, 0, 6, 4, 3, 0));
        assertEquals(1, c.tests);
        // the wall opened right in front of the camera: tested again in the same tick, now visible
        hole[0] = true;
        c.blockChanged(3, 2, -1);
        assertFalse(c.hidden(tank, g, 3.2, 2.6, -6, 100, 0, 1, 0, 6, 4, 3, 0));
        assertEquals(2, c.tests);
        assertEquals(1, c.blockInvalidations);
    }

    @Test
    void manyBlockChangesTestAgain() {
        OcclusionCache c = new OcclusionCache();
        Object tank = new Object();
        assertTrue(c.hidden(tank, WALL, 3.2, 2.6, -6, 100, 0, 1, 0, 6, 4, 3, 0));
        for (int i = 0; i <= OcclusionCache.CHANGES; i++) c.blockChanged(500 + i, 0, 500);
        assertTrue(c.hidden(tank, WALL, 3.2, 2.6, -6, 100, 0, 1, 0, 6, 4, 3, 0));
        assertEquals(2, c.tests, "more changes than remembered: tested again");
    }

    @Test
    void wallAtTheGlassHidesTheWidenedBox() {
        // the box is tested a quarter block wider; a wall right at the glass still hides it
        OcclusionCache c = new OcclusionCache();
        assertTrue(c.hidden(new Object(), LOW, 3, 2.6, -6, 100, 0, 1, 0, 6, 4, 3, 0));
    }

    @Test
    void tankBoxMustBeTheSame() {
        OcclusionCache c = new OcclusionCache();
        Object tank = new Object();
        assertFalse(c.hidden(tank, NOTHING, 3, 2.6, -6, 100, 0, 1, 0, 6, 4, 3, 0));
        // a tank that grew (a new block): tested again at once
        assertFalse(c.hidden(tank, NOTHING, 3, 2.6, -6, 100, 0, 1, 0, 6, 4, 4, 0));
        assertEquals(2, c.tests);
    }
}
