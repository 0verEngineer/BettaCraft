package org.overengineer.bettacraft.client.render;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.HashMap;
import java.util.Map;
import org.junit.jupiter.api.Test;

/**
 * M83: the ray test of the occlusion culling on a block grid. The tank is 6 x 3 x 3 blocks at (0, 1, 0)..(6, 4, 3), its front
 * (north, z = 0) seen by a camera at (3, 2.6, -4); a wall is a plane of blocks at z = -1 (right against the glass) or z = -2.
 */
class OcclusionRaysTest {
    enum Kind { STONE, LEAVES, GLASS }

    /** Only full opaque blocks occlude (stone); leaves and glass do not (the rule of {@code isSolidRender}). */
    static final class World implements OcclusionRays.Grid {
        final Map<Long, Kind> blocks = new HashMap<>();
        int tests;

        void set(int x, int y, int z, Kind k) {
            blocks.put(key(x, y, z), k);
        }

        /** A wall at z, x from x0 to x1, y from -1 to 6. */
        void wall(int z, int x0, int x1, Kind k) {
            for (int x = x0; x <= x1; x++) for (int y = -1; y <= 6; y++) set(x, y, z, k);
        }

        static long key(int x, int y, int z) {
            return ((long) x & 0xFFFFF) << 40 | ((long) y & 0xFFFFF) << 20 | ((long) z & 0xFFFFF);
        }

        @Override
        public boolean occludes(int x, int y, int z) {
            tests++;
            return blocks.get(key(x, y, z)) == Kind.STONE;
        }
    }

    static boolean hidden(World w, double cx, double cy, double cz) {
        return OcclusionRays.test(w, cx, cy, cz, 0, 1, 0, 6, 4, 3, 0, 20_000, null).hidden;
    }

    @Test
    void freeTankIsVisible() {
        World w = new World();
        OcclusionRays.Result r = OcclusionRays.test(w, 3, 2.6, -4, 0, 1, 0, 6, 4, 3, 0, 20_000, null);
        assertFalse(r.hidden);
        assertEquals(1, r.rays, "a free tank costs one ray");
    }

    @Test
    void wallTwoBlocksInFrontHides() {
        World w = new World();
        w.wall(-2, -5, 11, Kind.STONE);
        assertTrue(hidden(w, 3, 2.6, -4));
    }

    @Test
    void wallRightAgainstTheGlassHides() {
        // Entity Culling widens its boxes by half a block and never hides this case
        World w = new World();
        w.wall(-1, -5, 11, Kind.STONE);
        assertTrue(hidden(w, 3, 2.6, -4));
    }

    @Test
    void twoThirdsWallLeavesItVisible() {
        World w = new World();
        w.wall(-1, -1, 3, Kind.STONE);
        assertFalse(hidden(w, 3, 2.6, -4));
    }

    @Test
    void oneHoleInTheWallLeavesItVisible() {
        World w = new World();
        w.wall(-2, -5, 11, Kind.STONE);
        w.blocks.remove(World.key(3, 2, -2)); // straight ahead (an oblique hole through a thick wall shows nothing of the tank)
        assertFalse(hidden(w, 3, 2.6, -4));
    }

    @Test
    void leavesAndGlassDoNotHide() {
        World w = new World();
        w.wall(-2, -5, 11, Kind.LEAVES);
        assertFalse(hidden(w, 3, 2.6, -4));
        World g = new World();
        g.wall(-1, -5, 11, Kind.GLASS);
        assertFalse(hidden(g, 3, 2.6, -4));
    }

    @Test
    void cameraInOrAtTheTankSeesIt() {
        World w = new World();
        w.wall(-1, -5, 11, Kind.STONE);
        for (int x = -1; x <= 7; x++) for (int y = 0; y <= 5; y++) for (int z = -1; z <= 4; z++)
            if (x < 0 || x > 5 || y < 1 || y > 3 || z < 0 || z > 2) w.set(x, y, z, Kind.STONE);
        assertFalse(hidden(w, 3, 2.6, 1.5), "camera inside the tank");
        assertFalse(hidden(w, 3, 2.6, -0.5), "camera right at the glass");
    }

    @Test
    void cameraInsideAWallCullsNothing() {
        World w = new World();
        w.wall(-2, -5, 11, Kind.STONE);
        assertFalse(hidden(w, 3, 2.6, -1.5));
    }

    @Test
    void sideAndTopAreTestedFromAbove() {
        // camera above and to the side: the front wall alone does not hide the top
        World w = new World();
        for (int x = -5; x <= 11; x++) for (int y = -1; y <= 4; y++) w.set(x, y, -1, Kind.STONE); // as high as the tank
        assertTrue(OcclusionRays.test(w, 3, 2.6, -4, 0, 1, 0, 6, 4, 3, 0, 20_000, null).hidden, "hidden from the front");
        assertFalse(hidden(w, 3, 9, -4), "the top seen from above");
        // a roof over the tank as well hides it
        for (int x = -5; x <= 11; x++) for (int z = -1; z <= 4; z++) w.set(x, 5, z, Kind.STONE);
        for (int y = -1; y <= 5; y++) for (int z = -1; z <= 4; z++) {
            w.set(-1, y, z, Kind.STONE);
            w.set(6, y, z, Kind.STONE);
        }
        assertTrue(hidden(w, 3, 9, -4));
    }

    @Test
    void hintStartsWithTheFreeRay() {
        World w = new World();
        w.wall(-1, -1, 3, Kind.STONE); // the centre ray is blocked, a ray on the right is free
        OcclusionRays.Result r = OcclusionRays.test(w, 3, 2.6, -4, 0, 1, 0, 6, 4, 3, 0, 20_000, null);
        assertFalse(r.hidden);
        int free = r.freeRay;
        OcclusionRays.Result again = OcclusionRays.test(w, 3, 2.6, -4, 0, 1, 0, 6, 4, 3, free, 20_000, null);
        assertEquals(1, again.rays);
    }

    @Test
    void overBudgetCountsAsVisible() {
        World w = new World();
        w.wall(-2, -5, 11, Kind.STONE);
        assertFalse(OcclusionRays.test(w, 3, 2.6, -4, 0, 1, 0, 6, 4, 3, 0, 5, null).hidden);
    }

    @Test
    void largeFacesAreCapped() {
        double[] p = OcclusionRays.points(0, 50, -10, -100, 0, 0, 100, 10, 200);
        // the top face and the north face only, at most (24 + 1)^2 + 1 points each
        assertTrue(p.length / 3 <= 2 * (25 * 25 + 1), "points: " + p.length / 3);
    }
}
