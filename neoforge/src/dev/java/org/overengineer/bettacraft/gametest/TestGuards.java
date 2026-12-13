package org.overengineer.bettacraft.gametest;

import org.overengineer.bettacraft.gametest.framework.GameTestFailure;

import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.stream.Collectors;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.GameTestInfo;
import net.minecraft.gametest.framework.GameTestListener;
import net.minecraft.gametest.framework.GameTestRunner;
import org.overengineer.bettacraft.platform.Platform;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * M76: two guards every GameTest that depends on something outside itself uses (both loaders).
 * <ul>
 * <li>{@link #atEnd}: a config change is undone when the test ends, passed, failed or timed out (a failed assertion in the
 * set-up or in a delayed callback no longer leaves the config changed for the following batches).</li>
 * <li>{@link #needs}: a test that needs a foreign mod. Without the mod it is skipped (passes), but only when the run did not
 * ask for the mod's dev group: {@code -Ppower} without Mekanism fails instead of being silently green. Every skip is logged
 * and counted; the count is printed when the server stops ({@code [gametest] N GameTests skipped ...}).</li>
 * </ul>
 * The dev groups of the run come from the system property {@code bettacraft.devgroups} (set by both build scripts).
 */
public final class TestGuards {
    private static final Logger LOGGER = LoggerFactory.getLogger("bettacraft/gametest");
    /** The dev mod groups of this run (NeoForge: {@code compat} unless -PnoCompat, plus every group flag). */
    public static final Set<String> GROUPS = Arrays.stream(System.getProperty("bettacraft.devgroups", "").toLowerCase(Locale.ROOT).split(","))
            .map(String::trim).filter(s -> !s.isEmpty()).collect(Collectors.toUnmodifiableSet());
    /** Mod id -> the dev group that brings it, NeoForge. */
    private static final Map<String, String> NEOFORGE = Map.ofEntries(
            Map.entry("betterfishtanks", "compat"), Map.entry("fintastic", "compat"), Map.entry("fishofthieves", "compat"),
            Map.entry("aquaculture", "compat"), Map.entry("naturalist", "compat"),
            Map.entry("crittersandcompanions", "aquatic"), Map.entry("livingthings", "aquatic"), Map.entry("shiny", "aquatic"),
            Map.entry("alexscaves", "aquatic"), Map.entry("iceandfire", "aquatic"), Map.entry("fisheggs", "aquatic"),
            Map.entry("mekanism", "power"), Map.entry("enderio", "power"), Map.entry("powah", "power"), Map.entry("pipez", "power"),
            Map.entry("fluxnetworks", "power"), Map.entry("mekanismcovers", "power"),
            Map.entry("ae2", "storage"), Map.entry("refinedstorage", "storage"), Map.entry("sophisticatedcore", "storage"),
            Map.entry("create", "create"), Map.entry("sable", "create"),
            Map.entry("ftbquests", "quests"), Map.entry("ftbteams", "quests"), Map.entry("kubejs", "kubejs"),
            Map.entry("cable_facades", "facades"), Map.entry("moderndynamics", "pipes"));
    /** Mod id -> the dev group that brings it, Fabric. */
    private static final Map<String, String> FABRIC = Map.ofEntries(
            Map.entry("betterfishtanks", "fabricintegration"), Map.entry("crittersandcompanions", "fabricintegration"),
            Map.entry("fishofthieves", "fabricintegration"), Map.entry("naturalist", "fabricintegration"),
            Map.entry("refinedstorage", "fabricintegration"), Map.entry("ftbquests", "quests"), Map.entry("ftbteams", "quests"));
    private static final Map<String, List<String>> SKIPPED = new TreeMap<>();
    private static final AtomicBoolean HOOK = new AtomicBoolean();

    private TestGuards() {}

    /** The dev group that brings a mod on this loader, null when no group does. */
    static String group(String mod) {
        boolean fabric = Platform.available() && "fabric".equalsIgnoreCase(Platform.get().loader());
        return (fabric ? FABRIC : NEOFORGE).get(mod);
    }

    /**
     * True when every mod is loaded. Otherwise: fails when the run asked for the group of a missing mod, else the test is
     * skipped ({@code h.succeed()}, logged, counted) and the caller returns.
     */
    public static boolean needs(GameTestHelper h, String... mods) {
        List<String> missing = new ArrayList<>();
        for (String m : mods) if (!Platform.get().isModLoaded(m)) missing.add(m);
        if (missing.isEmpty()) return true;
        for (String m : missing) {
            String g = group(m);
            // 1.21.11: a mod without a build for this version is a documented gap (VersionGaps), never a failure of its group
            if (g != null && GROUPS.contains(g) && !gap(m)) {
                throw new org.overengineer.bettacraft.gametest.framework.GameTestFailure("the run asked for the dev group " + g + " but " + m + " is not loaded (manifest gap or download failed?)");
            }
        }
        skipped(h, String.join("+", missing));
        h.succeed();
        return false;
    }

    /**
     * For a part of a test that needs a mod (the test goes on without it): true when the mod is loaded; fails when the run asked
     * for its dev group; otherwise false (the part is left out, logged).
     */
    public static boolean optional(String mod, String what) {
        if (Platform.get().isModLoaded(mod)) return true;
        String g = group(mod);
        if (g != null && GROUPS.contains(g) && !gap(mod)) throw new org.overengineer.bettacraft.gametest.framework.GameTestFailure("the run asked for the dev group " + g + " but " + mod + " is not loaded (" + what + ")");
        LOGGER.info("[gametest] {} not loaded: {} left out", mod, what);
        return false;
    }

    /** 1.21.11: the mod has no build for this Minecraft version (on this loader). */
    static boolean gap(String mod) {
        boolean fabric = Platform.available() && "fabric".equalsIgnoreCase(Platform.get().loader());
        return org.overengineer.bettacraft.gametest.framework.VersionGaps.NO_BUILD.contains(mod)
                || fabric && org.overengineer.bettacraft.gametest.framework.VersionGaps.FABRIC_NO_BUILD.contains(mod);
    }

    /** Records a skip of the current test (for a test that decides itself, e.g. a group that has no mod id). */
    public static synchronized void skipped(GameTestHelper h, String why) {
        String test = testInfo(h).id().toString();
        SKIPPED.computeIfAbsent(why, k -> new ArrayList<>()).add(test);
        LOGGER.info("[gametest] {} skipped: {} not loaded", test, why);
        if (HOOK.compareAndSet(false, true)) {
            // the summary when the GameTest server stops (both loaders exit the JVM after the run)
            Runtime.getRuntime().addShutdownHook(new Thread(TestGuards::printSummary, "bettacraft-gametest-skips"));
        }
    }

    private static synchronized void printSummary() {
        int n = SKIPPED.values().stream().mapToInt(List::size).sum();
        StringBuilder b = new StringBuilder("[gametest] ").append(n).append(" GameTests skipped because their mods are not loaded (dev groups of the run: ")
                .append(GROUPS.isEmpty() ? "none" : String.join(",", new java.util.TreeSet<>(GROUPS))).append(')');
        SKIPPED.forEach((why, tests) -> b.append(System.lineSeparator()).append("  ").append(why).append(": ").append(tests.size())
                .append(' ').append(tests));
        System.out.println(b);
    }

    /**
     * Runs {@code r} once when the test ends (passed, failed, timed out). For config changes: set the value, then
     * {@code atEnd(h, () -> X.set(saved))}; nothing else needs a finally.
     */
    public static void atEnd(GameTestHelper h, Runnable r) {
        AtomicBoolean done = new AtomicBoolean();
        Runnable once = () -> {
            if (done.compareAndSet(false, true)) r.run();
        };
        testInfo(h).addListener(new GameTestListener() {
            @Override
            public void testStructureLoaded(GameTestInfo info) {}

            @Override
            public void testPassed(GameTestInfo info, GameTestRunner runner) {
                once.run();
            }

            @Override
            public void testFailed(GameTestInfo info, GameTestRunner runner) {
                once.run();
            }

            @Override
            public void testAddedForRerun(GameTestInfo a, GameTestInfo b, GameTestRunner runner) {}
        });
    }

    /** The test info of a helper (NeoForge's access transformer opens the field, Fabric's dev runtime does not). */
    private static GameTestInfo testInfo(GameTestHelper h) {
        try {
            for (Field f : GameTestHelper.class.getDeclaredFields()) {
                if (f.getType() == GameTestInfo.class) {
                    f.setAccessible(true);
                    return (GameTestInfo) f.get(h);
                }
            }
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
        throw new IllegalStateException("GameTestHelper has no GameTestInfo");
    }
}
