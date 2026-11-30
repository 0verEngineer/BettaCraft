package org.overengineer.bettacraft.client.render;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.overengineer.bettacraft.config.Feature;
import org.overengineer.bettacraft.config.Features;

/**
 * M72: the line of the ground along a snake's body, so that the body lies on it instead of standing stiffly off a step. The
 * ground is sampled along the heading from before the head to behind the tail (a step it walks onto, the floor under a
 * ledge: {@link Ground}); a step becomes a vertical piece of the line, the foot of a face a gentle curve (the body bends up the
 * face) and its top edge a sharp kink (the body lies over it). The snake's own position is laid onto the line at the nearest
 * point (on the face while it climbs, on the top or the floor before and after), and every part of the body sits as far along
 * the line from there as it lies along the straight body: the head and the front already flat on top, a piece on the face, the
 * rest flat on the floor, the kink moving along the body as it climbs; down a step the same in reverse.
 * <p>
 * Everything is in model pixels of the snake (forward = model -z, up = model -y), relative to the entity's position.
 */
public final class SnakeProfile {
    /** The ground at or below a height under a point (NaN: unknown, outside). */
    public interface Ground {
        double floorAt(double x, double y, double z);
    }

    /** Highest step the line goes up (blocks; a higher wall is left out: the body stays at its height). */
    static final double MAX_RISE = 1.1;
    /** Lowest drop the line follows (blocks). */
    static final double MAX_DROP = 3.0;
    /** Distance of the samples along the heading (blocks). */
    static final double STEP = 1.0 / 16;
    /** Radius of the curve at the foot of a face (blocks) and of the edge over the top. */
    static final double FOOT = 0.4, EDGE = 0.05;
    /** The body lies on the line while the snake is at most this far from it (blocks), fading out up to {@link #FADE_OUT}. */
    static final double FADE_IN = 0.4, FADE_OUT = 0.6;

    private static final int MAX = 256;
    private final double[] sf = new double[MAX], sg = new double[MAX], tf = new double[MAX], tg = new double[MAX];
    private final float[] pf = new float[MAX], pu = new float[MAX], arc = new float[MAX];
    private int n;
    private float anchor, weight;
    private boolean bent;

    /** Whether snakes lay their body over steps (switch {@code visuals.snakeOnSteps}; off: the stiff pose up a face of 1.60). */
    public static boolean enabled() {
        return Features.enabled(Feature.SNAKE_ON_STEPS);
    }

    /** The ground in the world under (x, z) at or below y (NaN: none within 4 blocks). */
    public static double worldFloorAt(BlockGetter level, double x, double y, double z) {
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
        int bx = (int) Math.floor(x), by = (int) Math.floor(y), bz = (int) Math.floor(z);
        for (int k = 0; k <= 4; k++) {
            int yy = by - k;
            VoxelShape sh = level.getBlockState(p.set(bx, yy, bz)).getCollisionShape(level, p);
            if (sh.isEmpty()) continue;
            double top = yy + sh.max(Direction.Axis.Y), bottom = yy + sh.min(Direction.Axis.Y);
            if (k == 0 && top > y + 1e-4 && bottom <= y + 1e-4) {
                // inside a solid block: the top of the solid stack (at most two more blocks)
                for (int up = 1; up <= 2; up++) {
                    VoxelShape above = level.getBlockState(p.set(bx, yy + up, bz)).getCollisionShape(level, p);
                    if (above.isEmpty() || above.min(Direction.Axis.Y) > 1e-3) break;
                    top = yy + up + above.max(Direction.Axis.Y);
                }
                return top;
            }
            if (top <= y + 1e-4) return top;
        }
        return Double.NaN;
    }

    /** How much the body follows the line (0: plain, the snake is in the water or far off the ground). */
    public float weight() {
        return weight;
    }

    /** Whether the line is not flat under the snake (else the plain pose is the same). */
    public boolean bent() {
        return bent && weight > 0;
    }

    /**
     * Samples the ground for a snake at (x, y, z) heading {@code yawDeg}, its model {@code blocksPerPx} blocks per pixel long,
     * reaching {@code aheadPx} pixels in front of its position and {@code behindPx} behind. False: no ground under it.
     */
    public boolean build(Ground ground, double x, double y, double z, float yawDeg, float blocksPerPx, float aheadPx, float behindPx) {
        weight = 0;
        bent = false;
        n = 0;
        double yaw = yawDeg * Mth.DEG_TO_RAD;
        double hx = -Math.sin(yaw), hz = Math.cos(yaw);
        double g0 = ground.floorAt(x, y + 0.05, z);
        if (!Double.isFinite(g0) || y - g0 > MAX_DROP) return false;
        int ahead = Math.min(MAX / 2 - 8, (int) Math.ceil((aheadPx * blocksPerPx + 0.3) / STEP));
        int behind = Math.min(MAX / 2 - 8, (int) Math.ceil((behindPx * blocksPerPx + 0.3) / STEP));
        // the samples from the front to the back
        int k0 = ahead;
        tf[k0] = 0;
        tg[k0] = g0;
        for (int k = 1; k <= ahead; k++) {
            tf[k0 - k] = k * STEP;
            tg[k0 - k] = next(ground, tg[k0 - k + 1], x + hx * k * STEP, z + hz * k * STEP);
        }
        for (int k = 1; k <= behind; k++) {
            tf[k0 + k] = -k * STEP;
            tg[k0 + k] = next(ground, tg[k0 + k - 1], x - hx * k * STEP, z - hz * k * STEP);
        }
        // the line: a step between two samples becomes a vertical piece at the face (found by halving)
        int m = 0;
        sf[m] = tf[0];
        sg[m++] = tg[0];
        for (int i = 1; i <= ahead + behind && m < MAX - 3; i++) {
            double ga = tg[i - 1], gb = tg[i];
            if (Math.abs(ga - gb) > 0.02) {
                double fa = tf[i - 1], fb = tf[i], low = Math.min(ga, gb);
                for (int it = 0; it < 5; it++) {
                    double fm = (fa + fb) / 2;
                    double v = ground.floorAt(x + hx * fm, low + 0.05, z + hz * fm);
                    boolean likeA = Double.isFinite(v) && Math.abs(v - ga) < Math.abs(v - gb);
                    if (likeA) fa = fm;
                    else fb = fm;
                }
                double fe = (fa + fb) / 2;
                add(m++, fe, ga);
                add(m++, fe, gb);
            }
            add(m++, tf[i], gb);
        }
        // only the corners stay (straight runs of samples are one piece)
        int w = 1;
        for (int i = 1; i < m - 1; i++) {
            double cross = (sf[i] - sf[w - 1]) * (sg[i + 1] - sg[i]) - (sg[i] - sg[w - 1]) * (sf[i + 1] - sf[i]);
            if (Math.abs(cross) < 1e-6 && (sf[i] - sf[w - 1]) * (sf[i + 1] - sf[i]) + (sg[i] - sg[w - 1]) * (sg[i + 1] - sg[i]) > 0) continue;
            sf[w] = sf[i];
            sg[w++] = sg[i];
        }
        sf[w] = sf[m - 1];
        sg[w++] = sg[m - 1];
        m = w;
        // rounded corners: a curve at the foot of a face, a small one over an edge; to pixels relative to the position
        double minG = Double.MAX_VALUE, maxG = -Double.MAX_VALUE;
        for (int i = 0; i < m; i++) {
            minG = Math.min(minG, sg[i]);
            maxG = Math.max(maxG, sg[i]);
        }
        bent = maxG - minG > 0.02;
        float inv = 1F / blocksPerPx;
        n = 0;
        point(sf[0], sg[0], y, inv);
        for (int i = 1; i < m - 1 && n < MAX - 10; i++) {
            double ax = sf[i] - sf[i - 1], ay = sg[i] - sg[i - 1], bx = sf[i + 1] - sf[i], by = sg[i + 1] - sg[i];
            double la = Math.hypot(ax, ay), lb = Math.hypot(bx, by);
            if (la < 1e-6 || lb < 1e-6) continue;
            // the line runs from the front to the back: a turn to the right of it (cross < 0) is the foot of a face
            double cross = ax * by - ay * bx;
            double r = Math.min(cross < 0 ? FOOT : EDGE, Math.min(la, lb) * 0.5);
            double p0x = sf[i] - ax / la * r, p0y = sg[i] - ay / la * r, p1x = sf[i] + bx / lb * r, p1y = sg[i] + by / lb * r;
            for (int j = 0; j <= 6; j++) {
                double t = j / 6.0, u = 1 - t;
                point(u * u * p0x + 2 * u * t * sf[i] + t * t * p1x, u * u * p0y + 2 * u * t * sg[i] + t * t * p1y, y, inv);
            }
        }
        point(sf[m - 1], sg[m - 1], y, inv);
        arc[0] = 0;
        for (int i = 1; i < n; i++) arc[i] = arc[i - 1] + (float) Math.hypot(pf[i] - pf[i - 1], pu[i] - pu[i - 1]);
        // where the snake is on the line: the nearest point to its position (0, 0)
        float best = Float.MAX_VALUE;
        for (int i = 0; i < n - 1; i++) {
            float dx = pf[i + 1] - pf[i], du = pu[i + 1] - pu[i];
            float len2 = dx * dx + du * du;
            float t = len2 < 1e-9F ? 0 : Mth.clamp(-(pf[i] * dx + pu[i] * du) / len2, 0F, 1F);
            float qx = pf[i] + dx * t, qu = pu[i] + du * t;
            float d = qx * qx + qu * qu;
            if (d < best) {
                best = d;
                anchor = arc[i] + (arc[i + 1] - arc[i]) * t;
            }
        }
        double dist = Math.sqrt(best) * blocksPerPx;
        weight = (float) Mth.clamp((FADE_OUT - dist) / (FADE_OUT - FADE_IN), 0, 1);
        return n >= 2;
    }

    private void add(int i, double f, double g) {
        sf[i] = f;
        sg[i] = g;
    }

    private void point(double f, double g, double y, float inv) {
        if (n > 0 && Math.abs(pf[n - 1] - f * inv) < 1e-4F && Math.abs(pu[n - 1] - (g - y) * inv) < 1e-4F) return;
        pf[n] = (float) (f * inv);
        pu[n] = (float) ((g - y) * inv);
        n++;
    }

    /** The next sample of the ground from the one before (a step up to {@link #MAX_RISE}, a drop to {@link #MAX_DROP}). */
    private static double next(Ground ground, double prev, double x, double z) {
        double v = ground.floorAt(x, prev + 0.05, z);
        if (!Double.isFinite(v) || v - prev > MAX_RISE) return prev;
        return Math.max(v, prev - MAX_DROP);
    }

    // ------------------------------------------------------------------ the parts

    /** Index of the piece of the line holding arc {@code s} (the first or the last for a point beyond the ends). */
    private int piece(float s) {
        int lo = 0, hi = n - 2;
        while (lo < hi) {
            int mid = (lo + hi + 1) >>> 1;
            if (arc[mid] <= s) lo = mid;
            else hi = mid - 1;
        }
        return lo;
    }

    /** Point on the line at arc s (out[0] forward, out[1] up), carried on straight beyond the ends. */
    private void at(float s, float[] out) {
        int i = piece(s);
        float len = arc[i + 1] - arc[i];
        float t = len < 1e-6F ? 0 : (s - arc[i]) / len;
        out[0] = pf[i] + (pf[i + 1] - pf[i]) * t;
        out[1] = pu[i] + (pu[i + 1] - pu[i]) * t;
    }

    private final float[] a = new float[2], b = new float[2];

    /**
     * Where a part of the body goes: {@code zPx} along the body from the position (towards the tail), {@code hPx} above the
     * ground, {@code backPx} / {@code frontPx} the reach of the part behind and in front of its pivot (for its slope).
     * out[0] model z, out[1] model y, out[2] the pitch (model x rotation, radians) of the line there.
     */
    public void map(float zPx, float hPx, float frontPx, float backPx, float[] out) {
        float s = anchor + zPx;
        at(s - frontPx, a);
        at(s + backPx, b);
        float df = b[0] - a[0], du = b[1] - a[1];
        float l = Mth.sqrt(df * df + du * du);
        if (l < 1e-6F) {
            df = -1;
            du = 0;
        } else {
            df /= l;
            du /= l;
        }
        at(s, a);
        // the normal on the side away from the ground (the line runs backwards: (du, -df))
        float f = a[0] + du * hPx, u = a[1] - df * hPx;
        out[0] = -f;
        out[1] = -u;
        out[2] = (float) Math.atan2(du, -df);
    }
}
