package org.overengineer.bettacraft.tank.interior;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import org.overengineer.bettacraft.config.ServerConfig;

/**
 * M75: what floor substrate costs, in exact shares of a block. One block covers {@link #factor()} floor blocks with the substrate
 * trowel ({@code interior.trowelFloorsPerBlock}, 1..{@link #MAX_FACTOR}); the single click costs a whole block. Shares are counted
 * in {@link #UNIT}s (the least common multiple of 1..16, so every share 1/n is a whole number of units): a floor stores its
 * share ({@code cost_per} n = 1/n of a block, 0 = free) and gives exactly that back, so setting and removing never make more
 * blocks than were paid.
 */
public final class SubstrateCost {
    private SubstrateCost() {}

    /** The largest number of floor blocks one block may cover. */
    public static final int MAX_FACTOR = 16;
    /** One block in units: lcm(1..16), so that 1/n of a block is whole for every n up to {@link #MAX_FACTOR}. */
    public static final int UNIT = 720720;

    /** A share {@code 1/per} of a block in units (0 for free). */
    public static int units(int per) {
        return per <= 0 ? 0 : UNIT / clampPer(per);
    }

    public static int clampPer(int per) {
        return per <= 0 ? 0 : Math.min(MAX_FACTOR, per);
    }

    /** Floor blocks one block covers with the trowel (the server config; 2 before it loads). */
    public static int factor() {
        return Math.max(1, Math.min(MAX_FACTOR, ServerConfig.getOr(ServerConfig.INTERIOR_TROWEL_FLOORS_PER_BLOCK, 2)));
    }

    /** Whether substrate costs blocks at all ({@code interior.substrateCostsBlock}). */
    public static boolean costs() {
        return ServerConfig.getOr(ServerConfig.INTERIOR_SUBSTRATE_COSTS_BLOCK, true);
    }

    /** A share in units as a short text: "1", "1/2", "3/4", "1 1/2" (reduced). */
    public static String text(long units) {
        long whole = units / UNIT, rest = units % UNIT;
        if (rest == 0) return Long.toString(whole);
        long g = gcd(rest, UNIT);
        String frac = (rest / g) + "/" + (UNIT / g);
        return whole == 0 ? frac : whole + " " + frac;
    }

    private static long gcd(long a, long b) {
        while (b != 0) {
            long t = a % b;
            a = b;
            b = t;
        }
        return a;
    }

    /**
     * Shares of blocks given back by removed or replaced floor blocks, per block. {@link #whole()} takes the whole blocks out; what
     * is left is less than one block of each kind (the trowel keeps it as credit, a broken tank loses it).
     */
    public static final class Refund {
        private final Map<Block, Long> units = new LinkedHashMap<>();

        public void add(Block block, long u) {
            if (u > 0) units.merge(block, u, Long::sum);
        }

        public long units(Block block) {
            return units.getOrDefault(block, 0L);
        }

        /** Takes {@code u} units of this block back out (a floor that stays paid); false if there are not that many. */
        public boolean take(Block block, long u) {
            long have = units(block);
            if (have < u) return false;
            if (have == u) units.remove(block);
            else units.put(block, have - u);
            return true;
        }

        public boolean isEmpty() {
            return units.isEmpty();
        }

        public Map<Block, Long> all() {
            return units;
        }

        /** The whole blocks as items (they leave the refund); the fractions stay. */
        public List<ItemStack> whole() {
            List<ItemStack> out = new ArrayList<>();
            for (var it = units.entrySet().iterator(); it.hasNext(); ) {
                var e = it.next();
                long n = e.getValue() / UNIT;
                Item item = e.getKey().asItem();
                if (n > 0 && item != net.minecraft.world.item.Items.AIR) {
                    while (n > 0) {
                        int c = (int) Math.min(n, item.getDefaultMaxStackSize());
                        out.add(new ItemStack(item, c));
                        n -= c;
                    }
                    long rest = e.getValue() % UNIT;
                    if (rest == 0) it.remove();
                    else e.setValue(rest);
                }
            }
            return out;
        }
    }
}
