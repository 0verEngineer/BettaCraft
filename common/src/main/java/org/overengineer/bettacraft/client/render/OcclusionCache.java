package org.overengineer.bettacraft.client.render;

import java.util.Map;
import java.util.WeakHashMap;

/**
 * M83.1: the kept results of the occlusion test ({@link OcclusionCull}), free of Minecraft classes (unit tested). One entry per
 * tank or animal: the box last tested, the camera and tick of that test, its answer, the free ray to try first next time and the
 * sample points of the box (kept while the box and the {@link OcclusionRays#side side} of the camera stay the same).
 * <p>
 * Rules: a hidden answer is kept while the camera stays within {@link #HIDDEN_MOVE} blocks of where it was tested, for at most
 * {@link #HIDDEN_TICKS} ticks, and while no block changed between the camera and the box ({@link #blockChanged}: a wall broken open
 * shows the tank at the next frame). The box is tested widened by {@link #HIDDEN_MOVE} (the safety margin for the camera moving
 * within that distance: a wall at the glass still hides the widened box, the sample points then lie inside the wall). A visible
 * answer is kept while the camera stays within {@link #VISIBLE_MOVE} blocks for at most {@link #VISIBLE_TICKS} ticks (it only
 * becomes hidden a little later). A tank's box must be the same; an animal's box (a {@code margin} above zero) only has to lie
 * within its margin of the box tested last: a swimming animal keeps its entry until it left that (before, its box changed every
 * tick and it was tested every frame).
 * <p>
 * M83.1 knob 8 (the plan's F2 (a)): before, a hidden answer was tested again whenever the camera moved at all, so every hidden
 * tank cost a test per frame while walking.
 */
public final class OcclusionCache {
    /** Block tests of one box at most (then: visible). */
    public static final int BUDGET = 20_000;
    /** A visible result is kept while the camera moved less than this (blocks) ... */
    public static final double VISIBLE_MOVE = 0.75;
    /** ... and for at most this many ticks. */
    public static final int VISIBLE_TICKS = 8;
    /** A hidden result is kept while the camera moved less than this (blocks; the box is tested widened by it) ... */
    public static final double HIDDEN_MOVE = 0.25;
    /** ... and for at most this many ticks (and no block between changed). */
    public static final int HIDDEN_TICKS = 10;
    /** Our animals' boxes are widened by this much for a test (they move between two tests; the answer is kept while inside). */
    public static final double ANIMAL_MARGIN = 0.25;
    /** Block changes remembered (more since a hidden answer: tested again). */
    static final int CHANGES = 256;

    static final class Entry {
        double cx = Double.NaN, cy, cz;
        long tick = Long.MIN_VALUE;
        /** The box as asked (tanks: compared exactly; animals: the box the margin is counted from). */
        double ax0, ay0, az0, ax1, ay1, az1;
        /** The box tested (widened by the margin and {@link #HIDDEN_MOVE}). */
        double minX, minY, minZ, maxX, maxY, maxZ;
        boolean hidden;
        int hint;
        double[] points;
        int side = -1;
        long changeSeq;
    }

    private final Map<Object, Entry> entries = new WeakHashMap<>();
    private final OcclusionRays.Result result = new OcclusionRays.Result();
    private final int[] changes = new int[3 * CHANGES];
    private long changeSeq;
    /** Counters (the smokes and tests read them). */
    public long tests, rays, steps, nanos, hits, pointLists, blockInvalidations;

    /** A block changed (the client level): hidden answers whose rays may pass it are tested again. */
    public void blockChanged(int x, int y, int z) {
        int o = 3 * (int) (changeSeq % CHANGES);
        changes[o] = x;
        changes[o + 1] = y;
        changes[o + 2] = z;
        changeSeq++;
    }

    /**
     * Whether the box of {@code key} is hidden from the camera at tick {@code tick}. {@code margin} 0: the box as given (a tank);
     * above 0: an animal's box, tested widened by the margin and kept while the animal stays within it.
     */
    public boolean hidden(Object key, OcclusionRays.Grid grid, double cx, double cy, double cz, long tick, double minX, double minY,
            double minZ, double maxX, double maxY, double maxZ, double margin) {
        Entry en = entries.get(key);
        if (en == null) entries.put(key, en = new Entry());
        boolean known = !Double.isNaN(en.cx);
        boolean sameBox;
        if (margin > 0) {
            sameBox = known && minX >= en.ax0 - margin && minY >= en.ay0 - margin && minZ >= en.az0 - margin && maxX <= en.ax1 + margin
                    && maxY <= en.ay1 + margin && maxZ <= en.az1 + margin;
        } else {
            sameBox = known && en.ax0 == minX && en.ay0 == minY && en.az0 == minZ && en.ax1 == maxX && en.ay1 == maxY && en.az1 == maxZ;
        }
        if (sameBox) {
            double dx = en.cx - cx, dy = en.cy - cy, dz = en.cz - cz, d2 = dx * dx + dy * dy + dz * dz;
            long age = tick - en.tick;
            if (en.hidden) {
                if (d2 < HIDDEN_MOVE * HIDDEN_MOVE && age >= 0 && age < HIDDEN_TICKS) {
                    if (!changedBetween(en, cx, cy, cz)) {
                        hits++;
                        return true;
                    }
                    blockInvalidations++;
                }
            } else if (d2 < VISIBLE_MOVE * VISIBLE_MOVE && age >= 0 && age < VISIBLE_TICKS) {
                hits++;
                return false;
            }
        } else {
            // a new box: an animal's widened by the margin (it may swim within it), both by the camera's safety margin
            en.ax0 = minX;
            en.ay0 = minY;
            en.az0 = minZ;
            en.ax1 = maxX;
            en.ay1 = maxY;
            en.az1 = maxZ;
            double w = margin + HIDDEN_MOVE;
            en.minX = minX - w;
            en.minY = minY - w;
            en.minZ = minZ - w;
            en.maxX = maxX + w;
            en.maxY = maxY + w;
            en.maxZ = maxZ + w;
            en.points = null;
        }
        int side = OcclusionRays.side(cx, cy, cz, en.minX, en.minY, en.minZ, en.maxX, en.maxY, en.maxZ);
        if (en.points == null || en.side != side) {
            en.points = OcclusionRays.points(cx, cy, cz, en.minX, en.minY, en.minZ, en.maxX, en.maxY, en.maxZ);
            en.side = side;
            pointLists++;
        }
        long t0 = System.nanoTime();
        OcclusionRays.test(grid, cx, cy, cz, en.minX, en.minY, en.minZ, en.maxX, en.maxY, en.maxZ, en.points, en.hint, BUDGET, result);
        nanos += System.nanoTime() - t0;
        tests++;
        rays += result.rays;
        steps += result.steps;
        en.cx = cx;
        en.cy = cy;
        en.cz = cz;
        en.tick = tick;
        en.hidden = result.hidden;
        en.changeSeq = changeSeq;
        if (result.freeRay >= 0) en.hint = result.freeRay;
        return en.hidden;
    }

    /** Whether a block changed since the entry's test within the hull of the camera (with its margin) and the tested box. */
    private boolean changedBetween(Entry en, double cx, double cy, double cz) {
        if (en.changeSeq == changeSeq) return false;
        if (changeSeq - en.changeSeq > CHANGES) return true; // too many to tell
        double m = HIDDEN_MOVE + 1;
        double x0 = Math.min(Math.min(en.cx, cx) - m, en.minX - 1), x1 = Math.max(Math.max(en.cx, cx) + m, en.maxX + 1);
        double y0 = Math.min(Math.min(en.cy, cy) - m, en.minY - 1), y1 = Math.max(Math.max(en.cy, cy) + m, en.maxY + 1);
        double z0 = Math.min(Math.min(en.cz, cz) - m, en.minZ - 1), z1 = Math.max(Math.max(en.cz, cz) + m, en.maxZ + 1);
        for (long s = en.changeSeq; s < changeSeq; s++) {
            int o = 3 * (int) (s % CHANGES);
            int x = changes[o], y = changes[o + 1], z = changes[o + 2];
            if (x + 1 > x0 && x < x1 && y + 1 > y0 && y < y1 && z + 1 > z0 && z < z1) return true;
        }
        return false;
    }

    /** The result of the last test run (not of a kept answer). */
    public OcclusionRays.Result lastResult() {
        return result;
    }

    /** Forget everything (a new level). */
    public void clear() {
        entries.clear();
    }

    /** Entries kept (tests). */
    public int size() {
        return entries.size();
    }
}
