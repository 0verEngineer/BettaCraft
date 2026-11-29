package org.overengineer.bettacraft.entity.tankmate;

import net.minecraft.server.level.ServerLevel;
import org.overengineer.bettacraft.config.ServerConfig;

/**
 * M70 (F3): fish in tanks far from every player ({@link #RANGE} blocks) choose their next move and look for their way around
 * the decoration only every {@link #PERIOD} ticks, on a fixed slot per fish (game time plus entity id); their swimming (the
 * move control, the physics, the hold in the water) still runs every tick, so they move as smoothly as before, they only
 * turn to a new goal up to three ticks later. Switch {@code performance.throttleFarFishAi}. GameTest servers run without
 * it (their timings stay as they were) unless a test asks for it ({@link #forTests}).
 */
public final class FishAiThrottle {
    public static final int PERIOD = 4;
    public static final double RANGE = 64;
    /** Ticks between two looks for a player near the fish (per fish, on its own slot). */
    static final int CHECK_TICKS = 20;
    /** GameTests: null = as configured (off on a GameTest server), else on or off. */
    @javax.annotation.Nullable
    private static Boolean forTests;
    /** Decisions and path searches put off by the throttle so far (tests, the bench). */
    public static volatile long skipped;

    private FishAiThrottle() {}

    public static void forTests(@javax.annotation.Nullable Boolean on) {
        forTests = on;
    }

    /**
     * GameTests with the throttle on: every fish counts as far (the mock players of other tests stay on the server until it
     * stops and may stand within {@link #RANGE} blocks of the test's tank).
     */
    static boolean everyFishFar() {
        return Boolean.TRUE.equals(forTests);
    }

    /** Whether far fish are throttled on this level. */
    static boolean active(ServerLevel level) {
        if (forTests != null) return forTests;
        if (level.getServer() instanceof net.minecraft.gametest.framework.GameTestServer) return false;
        return ServerConfig.getOr(ServerConfig.PERFORMANCE_THROTTLE_FAR_FISH_AI, true);
    }

    /** Whether this game tick is the fish's slot (every {@link #PERIOD} ticks). */
    public static boolean slot(long gameTime, int entityId) {
        return Math.floorMod(gameTime + entityId, PERIOD) == 0;
    }
}
