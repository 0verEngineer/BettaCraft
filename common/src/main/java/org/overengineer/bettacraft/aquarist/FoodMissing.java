package org.overengineer.bettacraft.aquarist;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Iterator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * M84.1 point 12: what the hired aquarist's food making lacks, <b>per food</b>. Of the ways to make a food (crafting, a food maker,
 * culture jars, a furnace; each ingredient again by its ways) only the closest failed one is told (the fewest things missing), two
 * when they tie ("X or Y"), so alternatives never read as requirements. No Minecraft classes (unit-tested); the text is built by
 * {@link AquaristCook#missingText} and {@link AquaristCook#missingLines}.
 * <p>
 * An entry is one string (it goes to the menu as it is): the food's key ({@code item:<id>}), then its needs separated by spaces, the
 * ways separated by {@code |}. A need is {@code key:<what>} (water, fuel, a place ...), {@code item:<id>}, {@code any:<id>,<id>,<n>}
 * (one of n items, e.g. any raw fish, named by two examples) or {@code or:<need>~<need>} (one of two, from an ingredient).
 */
public final class FoodMissing {
    /** At most this many foods are kept, needs per way, and foods said in the chat. */
    public static final int MAX_FOODS = 5, MAX_NEEDS = 3, CHAT_FOODS = 3;
    static final String OR = "|", LATER = "key:later";
    static final Set<String> BIOME_WATER = Set.of("key:water_swamp_bottle", "key:water_salt_bottle", "key:water_sea_bucket", "key:water_water_bottle");

    private FoodMissing() {}

    /** The failed ways of making one thing: keeps those with the fewest misses (two when they tie). */
    public static final class Best {
        private final List<Set<String>> ways = new ArrayList<>();
        private boolean later;

        /** A failed way and what it lacks; {@code key:later} (a cap of one round reached) is no miss: the thing comes next round. */
        public void offer(Collection<String> misses) {
            if (misses.contains(LATER)) later = true;
            if (later || misses.isEmpty()) return;
            Set<String> m = new LinkedHashSet<>(misses);
            if (ways.isEmpty() || weight(m) < weight(ways.getFirst())) {
                ways.clear();
                ways.add(m);
            } else if (weight(m) == weight(ways.getFirst()) && ways.size() < 2 && !ways.contains(m)) ways.add(m);
        }

        /**
         * How far a way is: what it lacks; a way that needs water of another biome (swamp water away from a swamp, salt water away
         * from the sea) only counts when no other way exists (the hay infusion instead of swamp water).
         */
        static int weight(Set<String> m) {
            int w = m.size();
            for (String s : m) if (BIOME_WATER.contains(s)) w += 100;
            return w;
        }

        public boolean any() {
            return !ways.isEmpty();
        }

        /** A way only waits for the next round. */
        public boolean later() {
            return later;
        }

        public List<Set<String>> ways() {
            return ways;
        }

        /** What an outer recipe lacks for this ingredient: the closest way; two ways of one thing each as "or". */
        public List<String> asNeeds() {
            if (later) return List.of(LATER);
            if (ways.isEmpty()) return List.of();
            if (ways.size() == 2 && ways.get(0).size() == 1 && ways.get(1).size() == 1)
                return List.of("or:" + ways.get(0).iterator().next() + "~" + ways.get(1).iterator().next());
            return new ArrayList<>(ways.getFirst());
        }

        /** A thing that is under way after all (a furnace makes it): no longer missing. */
        public void remove(String key) {
            for (Set<String> w : ways) w.remove(key);
        }

        /** One way lacks nothing any more. */
        public boolean solved() {
            if (later) return true;
            for (Set<String> w : ways) if (w.isEmpty()) return true;
            return false;
        }
    }

    /** One entry: the thing ({@code item:<id>}) and the ways it lacks something on. */
    public static String entry(String subject, Collection<? extends Collection<String>> ways) {
        StringBuilder sb = new StringBuilder(subject);
        int k = 0;
        for (Collection<String> w : ways) {
            if (w.isEmpty()) continue;
            if (k++ > 0) sb.append(' ').append(OR);
            int n = 0;
            for (String s : w) {
                if (n++ >= MAX_NEEDS) break;
                sb.append(' ').append(s);
            }
        }
        return sb.toString();
    }

    public record Entry(String subject, List<List<String>> ways) {}

    public static Entry parse(String entry) {
        String[] t = entry.trim().split(" ");
        List<List<String>> ways = new ArrayList<>();
        List<String> way = new ArrayList<>();
        for (int i = 1; i < t.length; i++) {
            if (t[i].equals(OR)) {
                if (!way.isEmpty()) ways.add(way);
                way = new ArrayList<>();
            } else if (!t[i].isEmpty()) way.add(t[i]);
        }
        if (!way.isEmpty()) ways.add(way);
        return new Entry(t.length == 0 ? "" : t[0], ways);
    }

    /**
     * A food his tanks need is no missing ingredient of another food (its own entry says what it lacks): {@code key} leaves every
     * way of the other entries; an entry with a way that lacks nothing else any more is dropped (the other entry tells it).
     */
    public static void remove(List<String> entries, String key) {
        for (int i = entries.size() - 1; i >= 0; i--) {
            Entry e = parse(entries.get(i));
            if (e.subject().equals(key)) continue;
            boolean touched = false, empty = false;
            for (List<String> w : e.ways()) {
                if (w.remove(key)) touched = true;
                if (w.isEmpty()) empty = true;
            }
            if (!touched) continue;
            if (empty) entries.remove(i);
            else entries.set(i, entry(e.subject(), e.ways()));
        }
    }

    /** Adds an entry (the same food from another bench once) and keeps at most {@link #MAX_FOODS}. */
    public static void add(List<String> entries, String entry) {
        String subject = parse(entry).subject();
        for (Iterator<String> it = entries.iterator(); it.hasNext(); ) if (parse(it.next()).subject().equals(subject)) return;
        if (entries.size() < MAX_FOODS) entries.add(entry);
    }
}
