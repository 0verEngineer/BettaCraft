package org.overengineer.bettacraft.client.render;

/**
 * M83: the ray test of the occlusion culling ({@link OcclusionCull}), free of Minecraft classes (unit tested on a block grid).
 * A box is hidden when every ray from the camera to the sample points on its faces turned towards the camera meets an occluding
 * block (a full, opaque block: stone, wood, dirt; not glass, leaves, fences) before it reaches the box.
 * <p>
 * The points lie a little outside the box ({@link #OUT}), so a ray ends in the block right in front of the face: a wall standing
 * directly against the glass hides the tank (Entity Culling widens its boxes by half a block and never hides that case). The
 * points form a grid of at most {@link #STEP} blocks per face (at most {@link #MAX_SEGMENTS} segments per side), the face's
 * centre first; the ray that was free last time is tried first ({@code hint}), so a visible box costs one ray most of the time.
 * <p>
 * M83.1: a ray tests its blocks from both ends in turn, starting at the box (the wall that hides a tank usually stands right at
 * it: the room it stands in, the wall it stands against). Whether a ray is blocked does not depend on the order in which its blocks
 * are tested, so the answer is the one of a walk from the camera, at a fraction of the block tests (a wall at the glass: one or two
 * per ray instead of the whole distance). The blocks of a ray are its grid crossings in order of their ray parameter (equal
 * parameters: x before y before z); both ends compute the same crossing values, so they walk the same blocks.
 * A hidden box costs one ray per point. When the work of one box passes {@code budget} block tests the answer is "visible"
 * (unsure means drawn). The camera's own block never occludes; a camera inside an occluding block, inside the box or closer to
 * it than {@link #NEAR} sees the box.
 */
public final class OcclusionRays {
    /** The grid of opaque blocks the rays pass. */
    @FunctionalInterface
    public interface Grid {
        boolean occludes(int x, int y, int z);
    }

    /** Spacing of the sample points on a face (blocks). */
    public static final double STEP = 0.5;
    /** Segments per side of a face at most (large ponds and tanks: coarser points). */
    public static final int MAX_SEGMENTS = 24;
    /** The points lie this far outside the box. */
    public static final double OUT = 0.05;
    /** The points stay this far inside the face's edges. */
    public static final double EDGE = 0.02;
    /** A camera this close to the box (or inside it) always sees it. */
    public static final double NEAR = 1.0;

    /** The result of a test, with what it cost. */
    public static final class Result {
        public boolean hidden;
        /** Rays cast and blocks tested. */
        public int rays, steps;
        /** Index of the free ray (the next test starts there), -1 when hidden. */
        public int freeRay = -1;
    }

    private OcclusionRays() {}

    /**
     * Whether the box ({@code min} inclusive, {@code max} exclusive, world coordinates) is hidden from the camera {@code c}.
     * {@code hint}: the ray to try first (the free one of the last test), {@code budget}: block tests at most (then visible).
     */
    public static Result test(Grid g, double cx, double cy, double cz, double minX, double minY, double minZ, double maxX, double maxY,
            double maxZ, int hint, int budget, Result out) {
        return test(g, cx, cy, cz, minX, minY, minZ, maxX, maxY, maxZ, null, hint, budget, out);
    }

    /**
     * The same with the sample points made before ({@link #points}, for the same box and {@link #side} of the camera; null: made
     * here), so a box tested again and again keeps its list.
     */
    public static Result test(Grid g, double cx, double cy, double cz, double minX, double minY, double minZ, double maxX, double maxY,
            double maxZ, double[] points, int hint, int budget, Result out) {
        Result r = out == null ? new Result() : out;
        r.hidden = false;
        r.rays = r.steps = 0;
        r.freeRay = -1;
        if (near(cx, cy, cz, minX, minY, minZ, maxX, maxY, maxZ)) return r;
        int bx = floor(cx), by = floor(cy), bz = floor(cz);
        if (g.occludes(bx, by, bz)) return r; // a camera in a wall (spectator): nothing culled
        double[] pts = points != null ? points : points(cx, cy, cz, minX, minY, minZ, maxX, maxY, maxZ);
        int n = pts.length / 3;
        if (n == 0) return r;
        int start = hint >= 0 && hint < n ? hint : 0;
        int budgetLeft = budget;
        for (int k = 0; k < n; k++) {
            int i = start + k;
            if (i >= n) i -= n;
            r.rays++;
            int s = cast(g, cx, cy, cz, pts[3 * i], pts[3 * i + 1], pts[3 * i + 2], budgetLeft);
            if (s <= 0) { // free (or out of budget)
                r.steps += -s;
                r.freeRay = i;
                return r;
            }
            r.steps += s;
            budgetLeft -= s;
            if (budgetLeft <= 0) { // too much work: unsure, drawn
                r.freeRay = i;
                return r;
            }
        }
        r.hidden = true;
        return r;
    }

    /** Whether the camera is inside the box or closer to it than {@link #NEAR} (then the box is seen). */
    public static boolean near(double cx, double cy, double cz, double minX, double minY, double minZ, double maxX, double maxY, double maxZ) {
        return cx > minX - NEAR && cx < maxX + NEAR && cy > minY - NEAR && cy < maxY + NEAR && cz > minZ - NEAR && cz < maxZ + NEAR;
    }

    /**
     * The side of the box the camera is on, per axis (below, inside, above as 0, 1, 2; x + 3 y + 9 z): the faces the points lie on.
     * The points of a box stay the same while this does.
     */
    public static int side(double cx, double cy, double cz, double minX, double minY, double minZ, double maxX, double maxY, double maxZ) {
        int sx = cx < minX ? 0 : cx > maxX ? 2 : 1, sy = cy < minY ? 0 : cy > maxY ? 2 : 1, sz = cz < minZ ? 0 : cz > maxZ ? 2 : 1;
        return sx + 3 * sy + 9 * sz;
    }

    /**
     * The sample points on the faces of the box turned towards the camera (x, y, z triples): per face its centre first, then a
     * grid of at most {@link #STEP} spacing, {@link #OUT} outside the face.
     */
    public static double[] points(double cx, double cy, double cz, double minX, double minY, double minZ, double maxX, double maxY, double maxZ) {
        double[] buf = null;
        for (int pass = 0; pass < 2; pass++) { // count, then fill
            int len = 0;
            for (int axis = 0; axis < 3; axis++) {
                double c = axis == 0 ? cx : axis == 1 ? cy : cz;
                double lo = axis == 0 ? minX : axis == 1 ? minY : minZ, hi = axis == 0 ? maxX : axis == 1 ? maxY : maxZ;
                double plane;
                if (c < lo) plane = lo - OUT;
                else if (c > hi) plane = hi + OUT;
                else continue;
                // the two other axes of the face
                int ua = axis == 0 ? 1 : 0, va = axis == 2 ? 1 : 2;
                double u0 = coord(ua, minX, minY, minZ) + EDGE, u1 = coord(ua, maxX, maxY, maxZ) - EDGE;
                double v0 = coord(va, minX, minY, minZ) + EDGE, v1 = coord(va, maxX, maxY, maxZ) - EDGE;
                int nu = segments(u1 - u0), nv = segments(v1 - v0);
                if (buf == null) {
                    len += 1 + (nu + 1) * (nv + 1);
                    continue;
                }
                len = put(buf, len, axis, plane, ua, (u0 + u1) / 2, va, (v0 + v1) / 2);
                for (int i = 0; i <= nu; i++)
                    for (int j = 0; j <= nv; j++)
                        len = put(buf, len, axis, plane, ua, u0 + (u1 - u0) * i / nu, va, v0 + (v1 - v0) * j / nv);
            }
            if (buf == null) buf = new double[3 * len];
        }
        return buf;
    }

    private static int segments(double extent) {
        return Math.max(1, Math.min(MAX_SEGMENTS, (int) Math.ceil(extent / STEP)));
    }

    private static double coord(int a, double x, double y, double z) {
        return a == 0 ? x : a == 1 ? y : z;
    }

    /** One point into {@code buf} at point index {@code len}; returns the next index. */
    private static int put(double[] buf, int len, int axis, double plane, int ua, double u, int va, double v) {
        int o = 3 * len;
        buf[o + axis] = plane;
        buf[o + ua] = u;
        buf[o + va] = v;
        return len + 1;
    }

    /**
     * One ray through the block grid, from the camera's block (not tested) to the target's block (tested). The blocks are those of
     * an Amanatides-Woo walk from the camera; they are tested from both ends in turn, the target's end first. Returns the blocks
     * tested as a positive number when an occluder was met, as zero or a negative number when the ray reached the target free (or
     * ran out of {@code budget}: counted as free).
     */
    static int cast(Grid g, double x0, double y0, double z0, double x1, double y1, double z1, int budget) {
        int x = floor(x0), y = floor(y0), z = floor(z0);
        int tx = floor(x1), ty = floor(y1), tz = floor(z1);
        double dx = x1 - x0, dy = y1 - y0, dz = z1 - z0;
        int sx = dx > 0 ? 1 : dx < 0 ? -1 : 0, sy = dy > 0 ? 1 : dy < 0 ? -1 : 0, sz = dz > 0 ? 1 : dz < 0 ? -1 : 0;
        // crossings per axis (no direction along an axis: the same block column, none)
        int nx = sx == 0 ? 0 : Math.abs(tx - x), ny = sy == 0 ? 0 : Math.abs(ty - y), nz = sz == 0 ? 0 : Math.abs(tz - z);
        int n = nx + ny + nz;
        if (n == 0) return 0;
        double ddx = sx == 0 ? 0 : Math.abs(1 / dx), ddy = sy == 0 ? 0 : Math.abs(1 / dy), ddz = sz == 0 ? 0 : Math.abs(1 / dz);
        // distance along the axis from the camera to its first crossing; crossing k (from 0) lies at the ray parameter (o + k) * dd
        double ox = sx > 0 ? x + 1 - x0 : x0 - x, oy = sy > 0 ? y + 1 - y0 : y0 - y, oz = sz > 0 ? z + 1 - z0 : z0 - z;
        final double inf = Double.POSITIVE_INFINITY;
        // the walk from the camera: its block and the next crossing per axis
        int fx = x, fy = y, fz = z, fix = 0, fiy = 0, fiz = 0;
        double ftx = nx > 0 ? ox * ddx : inf, fty = ny > 0 ? oy * ddy : inf, ftz = nz > 0 ? oz * ddz : inf;
        // the walk from the target: its block and the last crossing per axis not yet undone
        int bx = tx, by = ty, bz = tz, bix = nx - 1, biy = ny - 1, biz = nz - 1;
        double btx = nx > 0 ? (ox + bix) * ddx : -inf, bty = ny > 0 ? (oy + biy) * ddy : -inf, btz = nz > 0 ? (oz + biz) * ddz : -inf;
        int lo = 0, hi = n; // block i lies after crossing i (1..n); the camera's walk tests block lo + 1 next, the target's walk block hi
        int tested = 0;
        boolean back = true;
        while (lo < hi) {
            if (back) {
                tested++;
                if (g.occludes(bx, by, bz)) return tested;
                hi--;
                // undo the latest crossing (equal parameters: z, then y, then x, the camera's order backwards)
                if (btz >= bty && btz >= btx) {
                    bz -= sz;
                    btz = --biz >= 0 ? (oz + biz) * ddz : -inf;
                } else if (bty >= btx) {
                    by -= sy;
                    bty = --biy >= 0 ? (oy + biy) * ddy : -inf;
                } else {
                    bx -= sx;
                    btx = --bix >= 0 ? (ox + bix) * ddx : -inf;
                }
            } else {
                // take the earliest crossing (equal parameters: x, then y, then z)
                if (ftx <= fty && ftx <= ftz) {
                    fx += sx;
                    ftx = ++fix < nx ? (ox + fix) * ddx : inf;
                } else if (fty <= ftz) {
                    fy += sy;
                    fty = ++fiy < ny ? (oy + fiy) * ddy : inf;
                } else {
                    fz += sz;
                    ftz = ++fiz < nz ? (oz + fiz) * ddz : inf;
                }
                lo++;
                tested++;
                if (g.occludes(fx, fy, fz)) return tested;
            }
            if (tested >= budget) return -tested;
            back = !back;
        }
        return -tested;
    }

    static int floor(double d) {
        int i = (int) d;
        return d < i ? i - 1 : i;
    }
}
