package org.overengineer.bettacraft.tank.interior.trowel;

import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * M75: which floor blocks one click of the substrate trowel covers, as offsets from the clicked one (pure geometry, no level;
 * unit tested): the square of a mode, the fill (4-connected floor blocks of the same look, inside the {@link TrowelArea}),
 * the spiral order from the click (the order material is spent in) and the weighted pick of a mixed floor.
 */
public final class TrowelShape {
    private TrowelShape() {}

    public record Offset(int dx, int dz) {}

    /** Answers whether the floor block at an offset belongs to the fill (a floor block of the same look). */
    @FunctionalInterface
    public interface Same {
        boolean test(int dx, int dz);
    }

    /** A fill: the offsets in spiral order, and whether it stopped at the edge of the area (more of that look lies beyond). */
    public record Fill(List<Offset> offsets, boolean limited) {}

    /** The {@code size} x {@code size} square around the click (odd sizes), in spiral order. */
    public static List<Offset> square(int size) {
        int r = Math.max(0, (size - 1) / 2);
        List<Offset> out = new ArrayList<>((2 * r + 1) * (2 * r + 1));
        for (int dx = -r; dx <= r; dx++)
            for (int dz = -r; dz <= r; dz++) out.add(new Offset(dx, dz));
        return spiral(out);
    }

    /** The floor blocks of the same look connected to the click (sides only), inside {@code area}; in spiral order. */
    public static Fill fill(TrowelArea area, Same same) {
        List<Offset> out = new ArrayList<>();
        LongOpenHashSet seen = new LongOpenHashSet();
        ArrayDeque<Offset> queue = new ArrayDeque<>();
        boolean limited = false;
        if (!same.test(0, 0)) return new Fill(out, false);
        queue.add(new Offset(0, 0));
        seen.add(key(0, 0));
        int[][] sides = {{1, 0}, {-1, 0}, {0, 1}, {0, -1}};
        while (!queue.isEmpty()) {
            Offset o = queue.poll();
            out.add(o);
            for (int[] s : sides) {
                int x = o.dx() + s[0], z = o.dz() + s[1];
                if (!seen.add(key(x, z))) continue;
                if (!same.test(x, z)) continue;
                if (!area.contains(x, z)) {
                    limited = true;
                    continue;
                }
                queue.add(new Offset(x, z));
            }
        }
        return new Fill(spiral(out), limited);
    }

    private static long key(int x, int z) {
        return ((long) x << 32) ^ (z & 0xFFFFFFFFL);
    }

    /** Sorted from the click outwards: by distance, then by angle (a spiral; deterministic). */
    public static List<Offset> spiral(List<Offset> in) {
        List<Offset> out = new ArrayList<>(in);
        out.sort(Comparator.<Offset>comparingInt(o -> o.dx() * o.dx() + o.dz() * o.dz())
                .thenComparingDouble(o -> Math.atan2(o.dz(), o.dx())));
        return out;
    }

    /**
     * The weighted pick of a mixed floor at world {@code (x, z)}: index into {@code weights} (each at least 1), from the position
     * and the trowel's {@code seed} only (the same floor block always gets the same block: painting over it again changes nothing).
     * Only entries with {@code allowed[i]} take part (null: all); -1 if none is allowed.
     */
    public static int pick(int[] weights, boolean[] allowed, int x, int z, long seed) {
        long total = 0;
        for (int i = 0; i < weights.length; i++) if (allowed == null || allowed[i]) total += Math.max(1, weights[i]);
        if (total <= 0) return -1;
        long h = mix(seed ^ (x * 0x9E3779B97F4A7C15L) ^ (z * 0xC2B2AE3D27D4EB4FL));
        long roll = Math.floorMod(h, total);
        for (int i = 0; i < weights.length; i++) {
            if (allowed != null && !allowed[i]) continue;
            roll -= Math.max(1, weights[i]);
            if (roll < 0) return i;
        }
        return -1;
    }

    /** SplitMix64 finaliser. */
    static long mix(long z) {
        z = (z ^ (z >>> 30)) * 0xBF58476D1CE4E5B9L;
        z = (z ^ (z >>> 27)) * 0x94D049BB133111EBL;
        return z ^ (z >>> 31);
    }
}
