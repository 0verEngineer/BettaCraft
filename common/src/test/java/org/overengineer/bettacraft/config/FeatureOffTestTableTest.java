package org.overengineer.bettacraft.config;

import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;

/**
 * M76 (M15): the rule "every feature switch gets a GameTest that turns it off", checked. A switch passes when a GameTest file
 * ({@code neoforge/src/dev/java/.../gametest}) names it ({@code Feature.X}: its own test, or a probe of
 * {@code FeatureRestGameTests}); every other switch needs an entry in {@link #TABLE} with the reason why the generated
 * {@code FeatureRestGameTests.everySwitch} test (it turns every switch off: recipes, trader offers, loot, net and item gates gone,
 * no animal lost) is all it gets. A new switch without either fails here, and an entry for a switch that has a test of its own
 * now fails too (the table stays honest).
 */
class FeatureOffTestTableTest {
    /** What the generated test covers for a switch without a test of its own, and why that is enough or what is missing. */
    enum Kind {
        /** Content only: items, recipes, trader offers, net catches and loot; everySwitch checks that all of it is gone. */
        CONTENT,
        /** Wild spawns and world generation in new chunks only (spawn rules and features ask Features; no GameTest makes chunks). */
        WORLD,
        /** Client only (rendering, menu); checked by the client smoke scenes, not by GameTests. */
        CLIENT,
        /** Recipes of another mod's machines only; everySwitch checks that they are gone. */
        RECIPES,
        /** Behaviour of its own that no GameTest turns off yet (a known gap, M76 result doc). */
        GAP
    }

    record Entry(Kind kind, String why) {}

    static final Map<Feature, Entry> TABLE = new EnumMap<>(Feature.class);

    private static void put(Kind k, String why, Feature... fs) {
        for (Feature f : fs) TABLE.put(f, new Entry(k, why));
    }

    static {
        put(Kind.CONTENT, "a species group: the trader, the net and the wild bring no new ones; animals already caught stay",
                Feature.GREEN_NEON, Feature.PUFFERS, Feature.BARBS_AND_LOACHES, Feature.COMMUNITY_FISH, Feature.GOURAMIS, Feature.MORE_BOTTOM_FISH,
                Feature.REEF_FISH, Feature.SEAHORSES, Feature.REEF_ANIMALS);
        put(Kind.CONTENT, "the plants from the net, fishing, bottles, shears and the trader", Feature.AQUATIC_PLANTS);
        put(Kind.CONTENT, "a device that cannot be placed (its item is gated)", Feature.CLIP_FEEDER, Feature.LED_TIERS, Feature.DECOR);
        put(Kind.CONTENT, "the crucible and the steel recipes", Feature.STAINLESS_STEEL);
        put(Kind.WORLD, "wild spawns / plants in new chunks only", Feature.FLOATING_WILD, Feature.AQUATIC_WILD, Feature.FROGS_WILD,
                Feature.TANKMATES_WILD, Feature.WILD_CORALS, Feature.WILD_HERPS, Feature.WILD_TURTLES, Feature.WILD_SPAWN_PASS);
        put(Kind.CLIENT, "the look of the plants in the interior and the miniature", Feature.PLANT_MESHES, Feature.SWAYING_PLANTS);
        put(Kind.CLIENT, "the menu list of single small animals", Feature.ANIMAL_LIST);
        put(Kind.CLIENT, "JEI categories and info pages", Feature.COMPAT_JEI);
        put(Kind.RECIPES, "the stainless steel recipe of the mod's machine", Feature.COMPAT_MEKANISM, Feature.COMPAT_ENDERIO, Feature.COMPAT_THERMAL);
        put(Kind.GAP, "Create only (no Create on Fabric 1.21.1; -Pcreate runs): no off test of the parent switch", Feature.CREATE);
        put(Kind.GAP, "Create only: the devices on a shaft without the switch", Feature.CREATE_ROTATION);
        put(Kind.GAP, "Create only: the Display Link sources without the switch", Feature.CREATE_DISPLAY_LINKS);
        put(Kind.GAP, "Better Fish Tanks only: the release into its tank without the switch", Feature.COMPAT_BETTER_FISH_TANKS);
        put(Kind.GAP, "genes shown without the magnifier", Feature.MAGNIFIER);
        put(Kind.GAP, "snail shades and bands of new snails", Feature.SNAIL_COLORS);
        put(Kind.GAP, "marimo balls staying put", Feature.MARIMO_ROLLING);
        put(Kind.GAP, "fish movement (curves, tilt), mostly client", Feature.SMOOTH_SWIMMING);
        put(Kind.GAP, "the parent of the foreign animal switches (children have tests)", Feature.FOREIGN_ANIMALS);
        put(Kind.GAP, "births and eggs of foreign animals", Feature.FOREIGN_BREEDING);
        put(Kind.GAP, "axolotl temperature and breeding", Feature.AXOLOTL_CARE);
        put(Kind.GAP, "land animals of other mods refused", Feature.FOREIGN_TERRARIUM);
        put(Kind.GAP, "air stones and the air pump doing nothing", Feature.AERATION);
        put(Kind.GAP, "sponge, corner filter and intake sponge doing nothing", Feature.MORE_INTERNAL_FILTERS);
        put(Kind.GAP, "lights at full strength without the timer", Feature.LIGHT_TIMER);
        put(Kind.GAP, "interior pipes doing nothing", Feature.INTERIOR_PIPES);
        put(Kind.GAP, "the water change controller doing nothing", Feature.AUTO_WATER_CHANGE);
        put(Kind.GAP, "the level sensor and top-off", Feature.TOP_OFF);
        put(Kind.GAP, "the water change at a multiblock filter", Feature.FILTER_WATER);
        put(Kind.GAP, "big animals refused", Feature.BIG_ANIMALS);
        put(Kind.GAP, "terrarium devices doing nothing", Feature.TERRARIUM_DEVICES);
        put(Kind.GAP, "amphibians and reptiles refused", Feature.HERPS);
        put(Kind.GAP, "no eggs of amphibians and reptiles", Feature.HERP_BREEDING);
        put(Kind.GAP, "no turtle eggs", Feature.TURTLE_BREEDING);
        put(Kind.GAP, "sea turtles refused", Feature.SEA_TURTLES);
        put(Kind.GAP, "mobs in glass refused", Feature.MOBS_IN_GLASS);
    }

    private static Path gameTests() {
        return Path.of(System.getProperty("bettacraft.rootDir", ".."), "neoforge", "src", "dev", "java", "org", "overengineer", "bettacraft", "gametest");
    }

    private static String sources() throws IOException {
        StringBuilder b = new StringBuilder();
        try (Stream<Path> s = Files.walk(gameTests())) {
            for (Path p : s.filter(p -> p.toString().endsWith(".java")).toList()) b.append(Files.readString(p, StandardCharsets.UTF_8)).append('\n');
        }
        return b.toString();
    }

    private static boolean named(String src, Feature f) {
        Matcher m = Pattern.compile("Feature\\." + f.name() + "\\b").matcher(src);
        return m.find();
    }

    @Test
    void everySwitchHasAnOffTestOrATableEntry() throws IOException {
        String src = sources();
        assertTrue(src.length() > 100_000, "no GameTest sources at " + gameTests().toAbsolutePath());
        List<String> missing = new ArrayList<>(), stale = new ArrayList<>();
        for (Feature f : Feature.values()) {
            boolean test = named(src, f);
            if (!test && !TABLE.containsKey(f)) missing.add(f.name() + " (" + f.path() + ")");
            if (test && TABLE.containsKey(f)) stale.add(f.name());
        }
        assertTrue(missing.isEmpty(), "switches without a GameTest that turns them off and without an entry in FeatureOffTestTableTest.TABLE: " + missing);
        assertTrue(stale.isEmpty(), "switches with a GameTest of their own still listed in FeatureOffTestTableTest.TABLE (remove them): " + stale);
    }

    @Test
    void theGapsAreCounted() {
        long gaps = TABLE.values().stream().filter(e -> e.kind() == Kind.GAP).count();
        // M76: 26 switches with behaviour of their own and no off test; lower the number as tests are added, never raise it
        assertTrue(gaps <= 26, "new switches need a GameTest that turns them off, not a GAP entry: " + gaps + " gaps");
    }
}
