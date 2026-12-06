package org.overengineer.bettacraft.client.interior;

/**
 * M77 (A5): how often the patched sway of a miniature plant is worked out ({@link SwayPatch}), as plain logic (unit tested, no
 * GL), and the safety net that keeps its time within {@code render.miniaturePlantSwayTimeBudget}.
 * <ul>
 *     <li><b>Interval.</b> A plant is updated every {@code n} frames, {@code n} a power of two: the largest with
 *     {@code n * step <= T * g} ({@code step} the pixels its fastest vertex moves per frame on screen, {@link #T} 0.75 px,
 *     {@code g} the governor's factor), never more than {@link #maxInterval} (no pose older than {@link #MAX_AGE_NANOS}). So
 *     the pose on screen is never more than {@code T * g} pixels off the pose of this very frame; near plants are updated
 *     every frame, far and hardly moving ones (carpets, most corals) every few. Every plant has its own phase, so the updates
 *     spread evenly over the frames (no frame with all of them); only the written plants' bytes are uploaded.</li>
 *     <li><b>Governor, stage 1.</b> Over the time budget (a running mean of patching plus uploading), {@code g} grows
 *     (x1.25 a step); below 60 % of it, it falls back (/1.1, never below 1). Every plant is then updated a little less
 *     often, evenly; none stands still.</li>
 *     <li><b>Stage 2.</b> Only when every plant in range is at the longest interval already and the time stays over the
 *     budget ({@link #STAGE2_STEPS} steps in a row, so a burst such as a tank coming into view does not trigger it), the sway
 *     distance in effect shrinks in small steps ({@link #range}, never below half of it), with the fade over the last blocks
 *     ({@link PlantStages#FADE}): "further back nothing moves", the same rule as the sway distance itself, never a patchwork
 *     of single plants. It comes back first, as soon as the time is below 85 % of the budget, then {@code g} falls (below
 *     60 %).</li>
 * </ul>
 * This is not the automatic vertex budget turned down in M70 (single tanks switching between swaying and standing still): the
 * governor changes only the update rate below what the eye can tell, and stage 2 fades by distance.
 */
public final class SwaySchedule {
    /** The most a pose may be off on screen at {@code g = 1}, in pixels. */
    public static final double T = 0.75;
    /** No pose is older than this. */
    public static final long MAX_AGE_NANOS = 100_000_000L;
    /** Governor: steps of {@code g}, its ceiling, the share of the budget below which it eases off. */
    public static final double G_UP = 1.25, G_DOWN = 1.1, G_MAX = 256, LOW = 0.6;
    /** Stage 2: steps of the range factor, its floor (half the sway distance), the share of the budget below which it comes back. */
    public static final double RANGE_DOWN = 0.9, RANGE_UP = 1.05, RANGE_MIN = 0.5, RANGE_LOW = 0.85;
    /** Stage 2 starts only after this many governor steps in a row over the budget with every plant at the limit. */
    public static final int STAGE2_STEPS = 3;
    /** Frames between two steps of the governor, and the weight of a new frame in the running mean. */
    public static final int ADJUST_FRAMES = 10;
    public static final double EMA = 0.1;

    /** The governor's factor on {@link #T} (1 = full rate). */
    double g = 1;
    /** The factor on the sway distance (stage 2; 1 = the configured distance). */
    double range = 1;
    /** Running mean of the time per frame (ns). */
    double meanNanos;
    private int cooldown, overAtLimit;
    /** Scenes fix {@code g} and the range here (NaN: automatic). */
    double fixedG = Double.NaN, fixedRange = Double.NaN;

    /** The longest interval in frames at this frame time: a power of two, no pose older than {@link #MAX_AGE_NANOS}. */
    public static int maxInterval(double frameNanos) {
        int n = frameNanos <= 0 ? 1 : (int) Math.max(1, Math.min(1 << 20, Math.floor(MAX_AGE_NANOS / frameNanos)));
        return Integer.highestOneBit(n);
    }

    /**
     * The interval of a plant whose fastest vertex moves {@code pixelsPerFrame} on screen: the largest power of two {@code n}
     * with {@code n * pixelsPerFrame <= T * g}, at least 1, at most {@code max} (itself a power of two).
     */
    public static int interval(double pixelsPerFrame, double g, int max) {
        if (!(pixelsPerFrame > 0)) return max;
        double n = Math.floor(T * g / pixelsPerFrame);
        if (n < 1) return 1;
        return Integer.highestOneBit((int) Math.min(max, n));
    }

    /**
     * Pixels per frame on screen of a vertex moving {@code blocksPerSecond} at {@code distance} blocks from the camera:
     * {@code pixelsPerBlock} is the screen height over {@code 2 tan(fov / 2)} (the pixels of one block at distance 1).
     */
    public static double pixelsPerFrame(double blocksPerSecond, double frameSeconds, double distance, double pixelsPerBlock) {
        return blocksPerSecond * frameSeconds * pixelsPerBlock / Math.max(0.5, distance);
    }

    /** {@code g} in effect. */
    public double g() {
        return Double.isNaN(fixedG) ? g : fixedG;
    }

    /** The range factor in effect. */
    public double range() {
        return Double.isNaN(fixedRange) ? range : fixedRange;
    }

    /**
     * End of a frame: {@code workNanos} the time spent patching and uploading, {@code budgetNanos} the budget,
     * {@code allAtMax} whether every plant in range is at the longest interval (or none is in range).
     */
    public void frame(long workNanos, double budgetNanos, boolean allAtMax) {
        // one heavy frame (every plant of a tank posed at once when it comes into view) counts as at most 3 budgets
        double w = Math.min(workNanos, 3 * budgetNanos);
        meanNanos = meanNanos == 0 ? w : meanNanos + (w - meanNanos) * EMA;
        if (--cooldown > 0) return;
        if (meanNanos > budgetNanos) {
            if (!allAtMax && g < G_MAX) {
                g = Math.min(G_MAX, g * G_UP);
                overAtLimit = 0;
            } else if (++overAtLimit >= STAGE2_STEPS) {
                range = Math.max(RANGE_MIN, range * RANGE_DOWN);
            }
            cooldown = ADJUST_FRAMES;
        } else {
            overAtLimit = 0;
            if (range < 1 && meanNanos < budgetNanos * RANGE_LOW) {
                range = Math.min(1, range * RANGE_UP);
                cooldown = ADJUST_FRAMES;
            } else if (range >= 1 && g > 1 && meanNanos < budgetNanos * LOW) {
                g = Math.max(1, g / G_DOWN);
                cooldown = ADJUST_FRAMES;
            }
        }
    }

    /** Back to full rate and range (a new level). */
    public void reset() {
        g = 1;
        range = 1;
        meanNanos = 0;
        cooldown = 0;
        overAtLimit = 0;
    }
}
