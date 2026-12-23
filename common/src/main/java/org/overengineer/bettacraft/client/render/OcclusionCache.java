package org.overengineer.bettacraft.client.render;

import java.util.Map;
import java.util.WeakHashMap;

/**
 * M83.1: the kept results of the occlusion test ({@link OcclusionCull}), free of Minecraft classes (unit tested). One entry per
 * tank or animal: the box last tested, the camera and tick of that test, its answer, the free ray to try first next time and the
 * sample points of the box (kept while the box and the {@link OcclusionRays#side side} of the camera stay the same).
 * <p>
 * Rules: a hidden answer is tested again whenever the camera or the game tick changed (a tank must never appear late); a visible
 * one is kept while the camera stays within {@link #VISIBLE_MOVE} blocks for at most {@link #VISIBLE_TICKS} ticks (it only
 * becomes hidden a little later). A tank's box must be the same; an animal's box (a {@code margin} above zero) only has to lie in
 * the box tested last, which was widened by that margin: a swimming animal keeps its entry until it left that box (M83.1, before
 * its box changed every frame and it was tested every frame).
 */
public final class OcclusionCache {
    /** Block tests of one box at most (then: visible). */
    public static final int BUDGET = 20_000;
    /** A visible result is kept while the camera moved less than this (blocks) ... */
    public static final double VISIBLE_MOVE = 0.75;
    /** ... and for at most this many ticks. */
    public static final int VISIBLE_TICKS = 8;
    /** Our animals' boxes are widened by this much for a test (they move between two tests; the answer is kept while inside). */
    public static final double ANIMAL_MARGIN = 0.25;

    static final class Entry {
        double cx = Double.NaN, cy, cz;
        long tick = Long.MIN_VALUE;
        double minX, minY, minZ, maxX, maxY, maxZ;
        boolean hidden;
        int hint;
        double[] points;
        int side = -1;
    }

    private final Map<Object, Entry> entries = new WeakHashMap<>();
    private final OcclusionRays.Result result = new OcclusionRays.Result();
    /** Counters (the smokes and tests read them). */
    public long tests, rays, steps, nanos, hits, pointLists;

    /**
     * Whether the box of {@code key} is hidden from the camera at tick {@code tick}. {@code margin} 0: the box as given (a tank);
     * above 0: an animal's box, tested widened by the margin and kept while the animal's box stays inside the tested one.
     */
    public boolean hidden(Object key, OcclusionRays.Grid grid, double cx, double cy, double cz, long tick, double minX, double minY,
            double minZ, double maxX, double maxY, double maxZ, double margin) {
        Entry en = entries.get(key);
        if (en == null) entries.put(key, en = new Entry());
        boolean known = !Double.isNaN(en.cx);
        boolean sameBox;
        if (margin > 0) {
            sameBox = known && minX >= en.minX && minY >= en.minY && minZ >= en.minZ && maxX <= en.maxX && maxY <= en.maxY && maxZ <= en.maxZ;
        } else {
            sameBox = known && en.minX == minX && en.minY == minY && en.minZ == minZ && en.maxX == maxX && en.maxY == maxY && en.maxZ == maxZ;
        }
        if (sameBox) {
            if (en.hidden) {
                if (en.cx == cx && en.cy == cy && en.cz == cz && en.tick == tick) {
                    hits++;
                    return true;
                }
            } else {
                double dx = en.cx - cx, dy = en.cy - cy, dz = en.cz - cz;
                if (dx * dx + dy * dy + dz * dz < VISIBLE_MOVE * VISIBLE_MOVE && tick - en.tick >= 0 && tick - en.tick < VISIBLE_TICKS) {
                    hits++;
                    return false;
                }
            }
        } else {
            // a new box: an animal's widened by the margin (it may swim within it), a tank's as it is
            en.minX = minX - margin;
            en.minY = minY - margin;
            en.minZ = minZ - margin;
            en.maxX = maxX + margin;
            en.maxY = maxY + margin;
            en.maxZ = maxZ + margin;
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
        if (result.freeRay >= 0) en.hint = result.freeRay;
        return en.hidden;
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
