package org.overengineer.bettacraft.client.render;

/**
 * M76: what our block entity renderers that draw off screen cost (the filters' hoses and jets, the air hoses, the monitors, the tank
 * controllers): per kind the draws, the second draws of a block entity in the same level frame that were skipped
 * ({@link BlockEntityCull#firstDrawThisFrame}; Fabric draws such a block entity twice), the ones left out by the view test, and
 * the time spent drawing. Only counted (a few nanoseconds); the M76 client smoke reads and resets them.
 */
public final class RenderCost {
    public enum Kind { FILTER, AIR_HOSE, MONITOR, TANK }

    private static final int N = Kind.values().length;
    public static final long[] NANOS = new long[N];
    public static final int[] DRAWS = new int[N], REPEATS = new int[N], CULLED = new int[N];

    private RenderCost() {}

    /** Whether {@code be} may draw now: in view and its first draw of this frame (counted either way). */
    public static boolean admit(Kind k, Object be, boolean outside) {
        if (outside) {
            CULLED[k.ordinal()]++;
            return false;
        }
        if (!BlockEntityCull.firstDrawThisFrame(be)) {
            REPEATS[k.ordinal()]++;
            return false;
        }
        return true;
    }

    public static void drawn(Kind k, long t0) {
        NANOS[k.ordinal()] += System.nanoTime() - t0;
        DRAWS[k.ordinal()]++;
    }

    public static void reset() {
        java.util.Arrays.fill(NANOS, 0);
        java.util.Arrays.fill(DRAWS, 0);
        java.util.Arrays.fill(REPEATS, 0);
        java.util.Arrays.fill(CULLED, 0);
    }
}
