package org.overengineer.bettacraft.food;

/**
 * M79.6: where the jars of a {@link CultureJarsBlock} stand, like Minecraft's candles: one in the middle, two side by side, three
 * in a triangle, four in a square. Centres in pixels (0..16) on the block's top; pure (unit tested), used by the shape, the
 * renderer and the click that picks a jar.
 */
public final class CultureJarsLayout {
    public static final int MAX = 4;
    /** Half the width of a jar and its height with the lid, in pixels. */
    public static final double RADIUS = 2.5, HEIGHT = 8.5;

    private static final double[][][] CENTERS = {
            {{8, 8}},
            {{5, 7}, {11, 9}},
            {{8, 5}, {5, 11}, {11, 10.5}},
            {{5, 5}, {11, 5}, {5, 11}, {11, 11}},
    };

    private CultureJarsLayout() {}

    /** The centre {x, z} in pixels of jar {@code i} of {@code count} jars. */
    public static double[] center(int count, int i) {
        double[][] c = CENTERS[Math.max(1, Math.min(MAX, count)) - 1];
        return c[Math.max(0, Math.min(c.length - 1, i))].clone();
    }

    /** The jar of {@code count} nearest to the point ({@code x}, {@code z}) in pixels of the block's top (a click). */
    public static int pick(int count, double x, double z) {
        int n = Math.max(1, Math.min(MAX, count)), best = 0;
        double bestD = Double.MAX_VALUE;
        for (int i = 0; i < n; i++) {
            double[] c = center(n, i);
            double d = (c[0] - x) * (c[0] - x) + (c[1] - z) * (c[1] - z);
            if (d < bestD) {
                bestD = d;
                best = i;
            }
        }
        return best;
    }
}
