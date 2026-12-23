package org.overengineer.bettacraft.client.render;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.Arrays;
import java.util.HashMap;
import java.util.Map;
import java.util.SplittableRandom;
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

    // ------------------------------------------------------------------ M83.1: from both ends, the same answer

    /** A grid of random occluders: a block occludes when the hash of its position and the seed falls below the density. */
    record Noise(long seed, double density) implements OcclusionRays.Grid {
        @Override
        public boolean occludes(int x, int y, int z) {
            long h = seed ^ (x * 0x9E3779B97F4A7C15L) ^ (y * 0xC2B2AE3D27D4EB4FL) ^ (z * 0x165667B19E3779F9L);
            h ^= h >>> 31;
            h *= 0xBF58476D1CE4E5B9L;
            h ^= h >>> 29;
            return (h >>> 11) * 0x1.0p-53 < density;
        }
    }

    /** A grid made of other grids (a block occludes in any of them). */
    record Any(OcclusionRays.Grid... grids) implements OcclusionRays.Grid {
        @Override
        public boolean occludes(int x, int y, int z) {
            for (OcclusionRays.Grid g : grids) if (g.occludes(x, y, z)) return true;
            return false;
        }
    }

    /**
     * Thousands of random grids (noise of several densities, walls with holes, rooms around the box), boxes (tanks of every size,
     * animals at odd positions) and cameras: every ray is blocked or free exactly as in the walk from the camera of M83, so the
     * answer of every box is the same. The only exception are rays passing right through a block edge (whole-numbered points of a
     * tank's face, a camera on a block edge): M83 summed its crossing distances, so two crossings at the same place could come in
     * either order, or it stepped past a target on an edge; the new walk computes every crossing afresh and always ends in the
     * target's block.
     */
    @Test
    void bothEndsAgreeWithTheWalkFromTheCamera() {
        SplittableRandom rnd = new SplittableRandom(831L);
        int hiddenCases = 0, raysCompared = 0, grazing = 0, boxesCompared = 0, boxesDiffering = 0;
        final int cases = 6000;
        for (int c = 0; c < cases; c++) {
            boolean animal = rnd.nextInt(4) == 0;
            double minX, minY, minZ, maxX, maxY, maxZ;
            if (animal) {
                minX = rnd.nextDouble(-4, 4);
                minY = rnd.nextDouble(-2, 4);
                minZ = rnd.nextDouble(-4, 4);
                maxX = minX + rnd.nextDouble(0.2, 1.6);
                maxY = minY + rnd.nextDouble(0.2, 1.2);
                maxZ = minZ + rnd.nextDouble(0.2, 1.6);
            } else {
                minX = rnd.nextInt(-4, 4);
                minY = rnd.nextInt(-2, 4);
                minZ = rnd.nextInt(-4, 4);
                maxX = minX + rnd.nextInt(1, 13);
                maxY = minY + rnd.nextInt(1, 6);
                maxZ = minZ + rnd.nextInt(1, 6);
            }
            double dist = rnd.nextDouble(1.5, 48), yaw = rnd.nextDouble(Math.PI * 2), pitch = rnd.nextDouble(-1.2, 1.2);
            double mx = (minX + maxX) / 2, my = (minY + maxY) / 2, mz = (minZ + maxZ) / 2;
            double cx = mx + Math.cos(yaw) * Math.cos(pitch) * (dist + (maxX - minX) / 2);
            double cy = my + Math.sin(pitch) * (dist + (maxY - minY) / 2) + 1.62;
            double cz = mz + Math.sin(yaw) * Math.cos(pitch) * (dist + (maxZ - minZ) / 2);
            if (rnd.nextInt(8) == 0) cx = Math.floor(cx) + 0.5; // block centres and whole numbers: the even cases
            if (rnd.nextInt(8) == 0) cz = Math.floor(cz);
            OcclusionRays.Grid g = grid(rnd, minX, minY, minZ, maxX, maxY, maxZ, cx, cy, cz);
            String what = "case " + c + ": box " + minX + "," + minY + "," + minZ + " .. " + maxX + "," + maxY + "," + maxZ + " camera " + cx + "," + cy + "," + cz;
            double[] pa = OcclusionRaysM83.points(cx, cy, cz, minX, minY, minZ, maxX, maxY, maxZ);
            double[] pb = OcclusionRays.points(cx, cy, cz, minX, minY, minZ, maxX, maxY, maxZ);
            assertTrue(Arrays.equals(pa, pb), what + ": the same points");
            boolean allFaithful = true;
            for (int i = 0; i < pb.length / 3; i++) {
                double px = pb[3 * i], py = pb[3 * i + 1], pz = pb[3 * i + 2];
                int blocks = Math.abs(OcclusionRays.floor(px) - OcclusionRays.floor(cx)) + Math.abs(OcclusionRays.floor(py) - OcclusionRays.floor(cy))
                        + Math.abs(OcclusionRays.floor(pz) - OcclusionRays.floor(cz));
                // the new walk tests one block per grid crossing, the target's block first
                long[] mine = walk(false, cx, cy, cz, px, py, pz);
                assertEquals(blocks, mine.length, what + ": ray " + i + " walks every block once");
                if (blocks > 0) assertEquals(key(OcclusionRays.floor(px), OcclusionRays.floor(py), OcclusionRays.floor(pz)), mine[mine.length - 1], what + ": ends in the target");
                // M83's walk summed its crossing distances: where the ray passes right through a block edge (two crossings at the same
                // place, e.g. whole-numbered points of a tank face) they could come in the other order, and on a target right on an
                // edge it could step past the target's block; such rays graze an edge, both walks are as right: counted, not compared
                long[] theirs = walk(true, cx, cy, cz, px, py, pz);
                if (!Arrays.equals(mine, theirs)) {
                    long target = key(OcclusionRays.floor(px), OcclusionRays.floor(py), OcclusionRays.floor(pz));
                    boolean pastTarget = theirs.length == 0 || theirs[theirs.length - 1] != target;
                    assertTrue(pastTarget && (onEdge(px) || onEdge(py) || onEdge(pz)) || cornerSwaps(mine, theirs),
                            what + ": ray " + i + " differs, but neither past a target on a block edge nor at a corner");
                    grazing++;
                    allFaithful = false;
                    continue;
                }
                int o = OcclusionRaysM83.cast(g, cx, cy, cz, px, py, pz, Integer.MAX_VALUE);
                int n = OcclusionRays.cast(g, cx, cy, cz, px, py, pz, Integer.MAX_VALUE);
                assertEquals(o > 0, n > 0, what + ": ray " + i + " blocked");
                if (o <= 0) assertEquals(o, n, what + ": a free ray tests every block of it");
                raysCompared++;
            }
            OcclusionRays.Result a = OcclusionRaysM83.test(g, cx, cy, cz, minX, minY, minZ, maxX, maxY, maxZ, 0, Integer.MAX_VALUE, null);
            OcclusionRays.Result b = OcclusionRays.test(g, cx, cy, cz, minX, minY, minZ, maxX, maxY, maxZ, 0, Integer.MAX_VALUE, null);
            if (allFaithful) {
                assertEquals(a.hidden, b.hidden, what);
                assertEquals(a.rays, b.rays, what + ": the same rays are cast");
                assertEquals(a.freeRay, b.freeRay, what + ": the same free ray");
                boxesCompared++;
            } else if (a.hidden != b.hidden) {
                boxesDiffering++; // a box seen only past a grazed edge
            }
            if (a.hidden) hiddenCases++;
        }
        String sum = hiddenCases + " hidden, " + boxesCompared + " boxes and " + raysCompared + " rays compared, " + grazing + " rays grazing a block edge, "
                + boxesDiffering + " boxes answered otherwise because of them";
        assertTrue(hiddenCases > cases / 6 && hiddenCases < cases * 5 / 6, "hidden and visible both well covered: " + sum);
        assertTrue(boxesCompared > cases * 3 / 4 && grazing * 50L < raysCompared && boxesDiffering * 200 < cases, sum);
        System.out.println("[OcclusionRaysTest] " + sum);
    }

    /** The blocks of a ray in the camera's order: M83's walk, or the new one (tested from both ends: put back in order). */
    private static long[] walk(boolean m83, double cx, double cy, double cz, double px, double py, double pz) {
        java.util.List<Long> seen = new java.util.ArrayList<>();
        OcclusionRays.Grid rec = (x, y, z) -> {
            seen.add(key(x, y, z));
            return false;
        };
        if (m83) OcclusionRaysM83.cast(rec, cx, cy, cz, px, py, pz, Integer.MAX_VALUE);
        else OcclusionRays.cast(rec, cx, cy, cz, px, py, pz, Integer.MAX_VALUE);
        long[] out = new long[seen.size()];
        if (m83) {
            for (int i = 0; i < out.length; i++) out[i] = seen.get(i);
            return out;
        }
        // tested: target end, camera end, target end, ...
        int n = out.length, f = 0;
        for (int i = 0; i < n; i++) {
            if (i % 2 == 1) out[f++] = seen.get(i);
        }
        int b = n - 1;
        for (int i = 0; i < n; i += 2) out[b--] = seen.get(i);
        return out;
    }

    private static long key(int x, int y, int z) {
        return World.key(x, y, z);
    }

    /** The walks differ only in single blocks between equal ones: the ray passed through a block edge and each took one side. */
    private static boolean cornerSwaps(long[] a, long[] b) {
        if (a.length != b.length) return false;
        for (int i = 0; i < a.length; i++) {
            if (a[i] == b[i]) continue;
            if (i > 0 && a[i - 1] != b[i - 1] || i + 1 < a.length && a[i + 1] != b[i + 1]) return false;
        }
        return true;
    }

    private static boolean onEdge(double d) {
        return Math.abs(d - Math.rint(d)) < 1e-9;
    }

    /** One random grid around the box: noise, a wall between camera and box (with holes), a room around the box, or several. */
    private static OcclusionRays.Grid grid(SplittableRandom rnd, double minX, double minY, double minZ, double maxX, double maxY, double maxZ,
            double cx, double cy, double cz) {
        int kind = rnd.nextInt(5);
        Noise noise = new Noise(rnd.nextLong(), new double[] {0.01, 0.05, 0.15, 0.35, 0.7}[rnd.nextInt(5)]);
        if (kind == 0) return noise;
        World w = new World();
        if (kind == 1 || kind == 3) {
            // a wall across the main axis, somewhere between the camera and the box, with random holes
            double dx = Math.abs(cx - (minX + maxX) / 2), dz = Math.abs(cz - (minZ + maxZ) / 2);
            boolean alongX = dx > dz;
            double t = rnd.nextDouble();
            int at = (int) Math.floor(alongX ? (cx < minX ? minX - 1 - t * (minX - 1 - cx) : maxX + t * (cx - maxX))
                    : (cz < minZ ? minZ - 1 - t * (minZ - 1 - cz) : maxZ + t * (cz - maxZ)));
            double holes = rnd.nextInt(3) == 0 ? 0 : rnd.nextDouble(0.002, 0.08);
            for (int u = -60; u <= 60; u++)
                for (int y = -30; y <= 40; y++) {
                    if (holes > 0 && rnd.nextDouble() < holes) continue;
                    if (alongX) w.set(at, y, u, Kind.STONE);
                    else w.set(u, y, at, Kind.STONE);
                }
        }
        if (kind == 2 || kind == 3) {
            // a room around the box: a shell right at it or a block away, with holes
            int gap = rnd.nextInt(2);
            int x0 = (int) Math.floor(minX) - 1 - gap, y0 = (int) Math.floor(minY) - 1 - gap, z0 = (int) Math.floor(minZ) - 1 - gap;
            int x1 = (int) Math.ceil(maxX) + gap, y1 = (int) Math.ceil(maxY) + gap, z1 = (int) Math.ceil(maxZ) + gap;
            double holes = rnd.nextInt(3) == 0 ? 0 : rnd.nextDouble(0.005, 0.1);
            for (int x = x0; x <= x1; x++)
                for (int y = y0; y <= y1; y++)
                    for (int z = z0; z <= z1; z++) {
                        boolean shell = x == x0 || x == x1 || y == y0 || y == y1 || z == z0 || z == z1;
                        if (shell && !(holes > 0 && rnd.nextDouble() < holes)) w.set(x, y, z, Kind.STONE);
                    }
        }
        if (kind == 4) return new Any(noise, w);
        return kind == 3 && rnd.nextBoolean() ? new Any(w, new Noise(rnd.nextLong(), 0.02)) : w;
    }

    /** A tank of sx x sy x sz at (0, 1, 0), a stone wall right at its glass, seen from straight ahead at a distance. */
    private static OcclusionRays.Result wallAtGlass(int sx, int sy, int sz, double dist, boolean old, int budget) {
        World w = new World();
        for (int x = -6; x <= sx + 6; x++) for (int y = -2; y <= sy + 4; y++) w.set(x, y, -1, Kind.STONE);
        double cx = sx / 2.0 + 0.3, cy = 1 + sy / 2.0 + 0.6, cz = -dist;
        return old ? OcclusionRaysM83.test(w, cx, cy, cz, 0, 1, 0, sx, 1 + sy, sz, 0, budget, null)
                : OcclusionRays.test(w, cx, cy, cz, 0, 1, 0, sx, 1 + sy, sz, 0, budget, null);
    }

    /** The cases of the plan's table: the block tests of a tank behind a wall at its glass no longer grow with the distance. */
    @Test
    void wallAtTheGlassCostsOneTestPerRay() {
        for (int[] t : new int[][] {{6, 3, 3}, {12, 5, 5}}) {
            for (double d : new double[] {10, 40, 80}) {
                OcclusionRays.Result oldR = wallAtGlass(t[0], t[1], t[2], d, true, Integer.MAX_VALUE);
                OcclusionRays.Result newR = wallAtGlass(t[0], t[1], t[2], d, false, Integer.MAX_VALUE);
                String c = t[0] + "x" + t[1] + "x" + t[2] + " at " + d + ": old " + oldR.steps + " / new " + newR.steps + " tests, " + newR.rays + " rays";
                assertTrue(oldR.hidden && newR.hidden, c);
                assertEquals(oldR.rays, newR.rays, c);
                assertEquals(newR.rays, newR.steps, c + ": one test per ray (the wall block at the glass)");
                assertTrue(oldR.steps >= newR.steps * (d >= 40 ? 15L : 4L), c);
            }
        }
    }

    /** A wall right in front of the camera is found as fast (the walk from the camera's end, every second test). */
    @Test
    void wallAtTheCameraIsFoundFast() {
        World w = new World();
        for (int x = -60; x <= 60; x++) for (int y = -40; y <= 40; y++) w.set(x, y, -78, Kind.STONE);
        OcclusionRays.Result r = OcclusionRays.test(w, 6.3, 4.1, -80, 0, 1, 0, 12, 6, 5, 0, OcclusionCache.BUDGET, null);
        assertTrue(r.hidden);
        assertTrue(r.steps <= 4 * r.rays, "tests " + r.steps + " for " + r.rays + " rays");
    }

    /** M83.1 bug 2: a large tank far behind a wall ran out of the budget and was drawn; now it is hidden, well within the budget. */
    @Test
    void largeFarTankBehindAWallIsHidden() {
        OcclusionRays.Result oldR = wallAtGlass(12, 5, 5, 80, true, OcclusionCache.BUDGET);
        assertFalse(oldR.hidden, "M83 ran out of its budget here");
        OcclusionRays.Result r = wallAtGlass(12, 5, 5, 80, false, OcclusionCache.BUDGET);
        assertTrue(r.hidden);
        assertTrue(r.steps < OcclusionCache.BUDGET / 10, "tests " + r.steps);
        // a box at the point grid's cap far away: still well within the budget
        OcclusionRays.Result big = wallAtGlass(40, 24, 40, 300, false, OcclusionCache.BUDGET);
        assertTrue(big.hidden && big.steps < OcclusionCache.BUDGET / 2, "tests " + big.steps + " for " + big.rays + " rays");
    }

    @Test
    void pointsAreTheSameAsBefore() {
        double[] a = OcclusionRays.points(3, 2.6, -4, 0, 1, 0, 6, 4, 3), b = OcclusionRaysM83.points(3, 2.6, -4, 0, 1, 0, 6, 4, 3);
        assertTrue(Arrays.equals(a, b));
        assertEquals(OcclusionRays.side(3, 2.6, -4, 0, 1, 0, 6, 4, 3), OcclusionRays.side(4, 2.0, -9, 0, 1, 0, 6, 4, 3), "the same faces");
        assertTrue(OcclusionRays.side(3, 9, -4, 0, 1, 0, 6, 4, 3) != OcclusionRays.side(3, 2.6, -4, 0, 1, 0, 6, 4, 3), "the top face as well");
    }
}
