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
 * A hidden box costs one ray per point, each ending at its first occluder (usually a few blocks away). When the work of one box
 * passes {@code budget} block tests the answer is "visible" (unsure means drawn). The camera's own block never occludes; a
 * camera inside an occluding block, inside the box or closer to it than {@link #NEAR} sees the box.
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
        Result r = out == null ? new Result() : out;
        r.hidden = false;
        r.rays = r.steps = 0;
        r.freeRay = -1;
        if (cx > minX - NEAR && cx < maxX + NEAR && cy > minY - NEAR && cy < maxY + NEAR && cz > minZ - NEAR && cz < maxZ + NEAR) return r;
        int bx = floor(cx), by = floor(cy), bz = floor(cz);
        if (g.occludes(bx, by, bz)) return r; // a camera in a wall (spectator): nothing culled
        double[] pts = points(cx, cy, cz, minX, minY, minZ, maxX, maxY, maxZ);
        int n = pts.length / 3;
        if (n == 0) return r;
        int start = hint >= 0 && hint < n ? hint : 0;
        int budgetLeft = budget;
        for (int k = 0; k < n; k++) {
            int i = (start + k) % n;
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

    /**
     * The sample points on the faces of the box turned towards the camera (x, y, z triples): per face its centre first, then a
     * grid of at most {@link #STEP} spacing, {@link #OUT} outside the face.
     */
    static double[] points(double cx, double cy, double cz, double minX, double minY, double minZ, double maxX, double maxY, double maxZ) {
        double[] buf = new double[3 * 64];
        int[] len = {0};
        for (int axis = 0; axis < 3; axis++) {
            double c = axis == 0 ? cx : axis == 1 ? cy : cz;
            double lo = axis == 0 ? minX : axis == 1 ? minY : minZ, hi = axis == 0 ? maxX : axis == 1 ? maxY : maxZ;
            double plane;
            if (c < lo) plane = lo - OUT;
            else if (c > hi) plane = hi + OUT;
            else continue;
            // the two other axes of the face
            int ua = axis == 0 ? 1 : 0, va = axis == 2 ? 1 : 2;
            double u0 = lo(ua, minX, minY, minZ) + EDGE, u1 = hi(ua, maxX, maxY, maxZ) - EDGE;
            double v0 = lo(va, minX, minY, minZ) + EDGE, v1 = hi(va, maxX, maxY, maxZ) - EDGE;
            int nu = segments(u1 - u0), nv = segments(v1 - v0);
            buf = add(buf, len, axis, plane, ua, (u0 + u1) / 2, va, (v0 + v1) / 2);
            for (int i = 0; i <= nu; i++)
                for (int j = 0; j <= nv; j++)
                    buf = add(buf, len, axis, plane, ua, u0 + (u1 - u0) * i / nu, va, v0 + (v1 - v0) * j / nv);
        }
        return java.util.Arrays.copyOf(buf, len[0]);
    }

    private static int segments(double extent) {
        return Math.max(1, Math.min(MAX_SEGMENTS, (int) Math.ceil(extent / STEP)));
    }

    private static double lo(int a, double x, double y, double z) {
        return a == 0 ? x : a == 1 ? y : z;
    }

    private static double hi(int a, double x, double y, double z) {
        return a == 0 ? x : a == 1 ? y : z;
    }

    private static double[] add(double[] buf, int[] len, int axis, double plane, int ua, double u, int va, double v) {
        if (len[0] + 3 > buf.length) buf = java.util.Arrays.copyOf(buf, buf.length * 2);
        double[] p = new double[3];
        p[axis] = plane;
        p[ua] = u;
        p[va] = v;
        buf[len[0]++] = p[0];
        buf[len[0]++] = p[1];
        buf[len[0]++] = p[2];
        return buf;
    }

    /**
     * One ray through the block grid (Amanatides-Woo), from the camera's block (not tested) to the target's block (tested).
     * Returns the blocks tested as a positive number when an occluder was met, as zero or a negative number when the ray reached
     * the target free (or ran out of {@code budget}: counted as free).
     */
    static int cast(Grid g, double x0, double y0, double z0, double x1, double y1, double z1, int budget) {
        int x = floor(x0), y = floor(y0), z = floor(z0);
        int tx = floor(x1), ty = floor(y1), tz = floor(z1);
        double dx = x1 - x0, dy = y1 - y0, dz = z1 - z0;
        int sx = dx > 0 ? 1 : dx < 0 ? -1 : 0, sy = dy > 0 ? 1 : dy < 0 ? -1 : 0, sz = dz > 0 ? 1 : dz < 0 ? -1 : 0;
        double ddx = sx == 0 ? Double.POSITIVE_INFINITY : Math.abs(1 / dx);
        double ddy = sy == 0 ? Double.POSITIVE_INFINITY : Math.abs(1 / dy);
        double ddz = sz == 0 ? Double.POSITIVE_INFINITY : Math.abs(1 / dz);
        double mx = sx == 0 ? Double.POSITIVE_INFINITY : (sx > 0 ? (x + 1 - x0) : (x0 - x)) * ddx;
        double my = sy == 0 ? Double.POSITIVE_INFINITY : (sy > 0 ? (y + 1 - y0) : (y0 - y)) * ddy;
        double mz = sz == 0 ? Double.POSITIVE_INFINITY : (sz > 0 ? (z + 1 - z0) : (z0 - z)) * ddz;
        int tested = 0;
        int guard = Math.abs(tx - x) + Math.abs(ty - y) + Math.abs(tz - z) + 1;
        for (int k = 0; k < guard; k++) {
            if (x == tx && y == ty && z == tz) break;
            if (mx <= my && mx <= mz) {
                x += sx;
                mx += ddx;
            } else if (my <= mz) {
                y += sy;
                my += ddy;
            } else {
                z += sz;
                mz += ddz;
            }
            tested++;
            if (g.occludes(x, y, z)) return tested;
            if (tested >= budget) return -tested;
        }
        return -tested;
    }

    private static int floor(double d) {
        int i = (int) d;
        return d < i ? i - 1 : i;
    }
}
