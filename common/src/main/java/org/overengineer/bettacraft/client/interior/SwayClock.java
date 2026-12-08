package org.overengineer.bettacraft.client.interior;

import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;

/**
 * M77: the time the plants sway by, in ticks: the miniature ({@link SwayPatch}, the foreign plants of {@link MiniatureSway}), the
 * interior ({@link PlantMeshRenderer}) and the coral disturbances all read it.
 * <p>
 * The game time plus partial tick is not continuous on the client: the server sends its game time once a second
 * ({@code ClientboundSetTimePacket}) and the client sets its own to it. Client and server tick on their own clocks, so the
 * client's time is set back or forward by a tick or more now and then, every second while the server is slower than 20 ticks
 * (a busy world, plants growing, chunks loading) and once after it caught up. A pose worked out from that time goes back by
 * the same amount: the plants stop for a moment and then move on (and every plant at once, since they all read the same time).
 * <p>
 * This clock follows the game time frame by frame as long as it advances by what the frame advanced
 * ({@code DeltaTracker#getGameTimeDeltaTicks}); when it does not (the server set it, or a frame so long that the client ran
 * fewer ticks than it should), it advances by the frame's own delta instead and keeps the difference. It stands still while
 * the game time stands still (paused, ticks frozen) and is the same for every call within a frame. It starts at 0, so the
 * float a pose is worked out from stays precise also in an old world (a game time of millions of ticks has steps of a
 * quarter tick and more in a float).
 * <p>
 * Render thread only.
 */
public final class SwayClock {
    /** A frame whose game time differs from its own delta by more than this many ticks was set from outside. */
    static final double JUMP = 0.25;
    /** At most this many ticks in one frame (the client runs at most 10 ticks a frame). */
    static final double MAX_STEP = 10;

    private static final SwayClock CLOCK = new SwayClock();

    private double lastRaw = Double.NaN, time;
    /** Frames whose game time jumped (set from outside) since the start. */
    long corrections;

    /**
     * One frame: {@code raw} the game time plus partial tick, {@code delta} the ticks the frame advanced. The same
     * {@code raw} as the last call (the same frame, or the game paused or frozen) gives the same time.
     */
    double advance(double raw, double delta) {
        if (raw == lastRaw) return time;
        if (!Double.isNaN(lastRaw)) {
            double d = raw - lastRaw;
            if (Math.abs(d - delta) <= JUMP) {
                time += d;
            } else {
                time += Math.clamp(delta, 0, MAX_STEP);
                corrections++;
            }
        }
        lastRaw = raw;
        return time;
    }

    double time() {
        return time;
    }

    /** The sway time of this frame (ticks). */
    public static float now(Minecraft mc) {
        if (mc.level == null) return (float) CLOCK.time;
        DeltaTracker dt = mc.getDeltaTracker();
        return (float) CLOCK.advance(mc.level.getGameTime() + (double) dt.getGameTimeDeltaPartialTick(false), dt.getGameTimeDeltaTicks());
    }

    /** The sway time of the last frame (dev scenes: coral disturbances, poses at the time on screen). */
    public static float last() {
        return (float) CLOCK.time;
    }

    /** Frames whose game time was set from outside (the hitch log). */
    public static long corrections() {
        return CLOCK.corrections;
    }
}
