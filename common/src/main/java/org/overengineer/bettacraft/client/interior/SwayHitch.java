package org.overengineer.bettacraft.client.interior;

import java.util.Locale;
import org.overengineer.bettacraft.debug.LogArea;

/**
 * M77 hitch hunt: what can make the patched sway ({@link SwayPatch}) stop or jump on screen, frame by frame. Written only
 * while the {@code render} area of the debug log is on ({@code if (LogArea.RENDER.debug)} at every call site, nothing is
 * counted otherwise): the time the poses are worked out from (the raw game time plus partial tick and the sway clock in use,
 * {@link SwayClock}) against the time the frame advanced, the governor ({@code g}, the longest interval, the range), the cells
 * rebuilt with a template, the plants whose new pose is older than their last one, the tanks switching between the sway and
 * the static stage, long frames and the oldest pose on screen. Events go to the debug log as they happen, a summary once a
 * second; the totals since {@link #reset} are public for the dev scenes.
 * <p>
 * Render thread only.
 */
public final class SwayHitch {
    private SwayHitch() {}

    /** A frame's time advanced by more than this many ticks away from the frame's own delta: a jump. */
    public static final double JUMP_TICKS = 0.25;

    // totals since reset (dev scenes read them)
    public static long frames, rawJumps, rawBack, usedJumps, usedBack, posesBack, posesBackPlants, gChanges, intervalChanges, rangeChanges,
            installs, installPlants, stageFlips, frameSpikes, hitchFrames;
    public static double rawJumpMax, usedJumpMax, frameSpikeMaxMs, poseLagMaxTicks;

    // the current second
    private static long secStart, secFrames, secRawJumps, secUsedJumps, secPosesBack, secG, secInterval, secInstalls, secInstallPlants, secFlips, secSpikes;
    private static double secRawMin, secRawMax, secLagMax, secSpikeMax, secGMin = Double.MAX_VALUE, secGMax;
    private static int secIntMin = Integer.MAX_VALUE, secIntMax;

    // the last frame
    private static double lastRaw = Double.NaN, lastUsed = Double.NaN, lastG = Double.NaN, lastRange = Double.NaN, frameEma;
    private static int lastInterval = -1;
    private static long lastNanos;
    private static boolean frameHitch;
    private static double frameLagMax;

    /** Everything back to zero (a dev scene's measuring stretch starts). */
    public static void reset() {
        frames = rawJumps = rawBack = usedJumps = usedBack = posesBack = posesBackPlants = gChanges = intervalChanges = rangeChanges = 0;
        installs = installPlants = stageFlips = frameSpikes = hitchFrames = 0;
        rawJumpMax = usedJumpMax = frameSpikeMaxMs = poseLagMaxTicks = 0;
    }

    /**
     * Start of a main frame: {@code raw} the game time plus partial tick, {@code used} the time the poses are worked out
     * from, {@code delta} the ticks the frame advanced ({@code DeltaTracker#getGameTimeDeltaTicks}), {@code still} the game
     * paused or its ticks frozen (no time should pass).
     */
    static void frame(double raw, double used, double delta, boolean still) {
        long now = System.nanoTime();
        if (secStart == 0) secStart = now;
        if (lastNanos != 0) {
            double ms = (now - lastNanos) / 1e6;
            if (frameEma > 0 && (ms > 50 || ms > 4 * frameEma)) {
                frameSpikes++;
                secSpikes++;
                secSpikeMax = Math.max(secSpikeMax, ms);
                frameSpikeMaxMs = Math.max(frameSpikeMaxMs, ms);
                LogArea.RENDER.debug("sway hitch: long frame {} ms (mean {} ms)", f2(ms), f2(frameEma));
            }
            frameEma = frameEma == 0 ? ms : frameEma + (Math.min(ms, 100) - frameEma) * 0.05;
        }
        lastNanos = now;
        frames++;
        secFrames++;
        frameHitch = false;
        frameLagMax = 0;
        if (!Double.isNaN(lastRaw) && raw != lastRaw && !still) {
            double off = raw - lastRaw - delta;
            if (Math.abs(off) > JUMP_TICKS) {
                rawJumps++;
                secRawJumps++;
                if (raw < lastRaw) rawBack++;
                rawJumpMax = Math.max(rawJumpMax, Math.abs(off));
                secRawMin = Math.min(secRawMin, off);
                secRawMax = Math.max(secRawMax, off);
                LogArea.RENDER.debug("sway hitch: game time jumped {} ticks (from {} to {}, the frame advanced {})", f2(off), f2(lastRaw), f2(raw), f2(delta));
            }
        }
        if (!Double.isNaN(lastUsed) && used != lastUsed && !still) {
            double off = used - lastUsed - delta;
            if (Math.abs(off) > JUMP_TICKS) {
                usedJumps++;
                secUsedJumps++;
                if (used < lastUsed) usedBack++;
                usedJumpMax = Math.max(usedJumpMax, Math.abs(off));
                frameHitch = true;
                LogArea.RENDER.debug("sway hitch: the sway time jumped {} ticks (from {} to {}, the frame advanced {})", f2(off), f2(lastUsed), f2(used), f2(delta));
            }
        }
        lastRaw = raw;
        lastUsed = used;
    }

    /** A plant got a pose older than the one it showed ({@code back} ticks). */
    static void poseBack(String species, double back) {
        posesBackPlants++;
        if (!frameHitch) frameHitch = true;
        secPosesBack++;
        if (secPosesBack <= 3) LogArea.RENDER.debug("sway hitch: {} went {} ticks back", species, f2(back));
    }

    /** The pose a plant shows lags this many ticks behind the frame's time (negative: ahead). */
    static void lag(double ticks) {
        frameLagMax = Math.max(frameLagMax, Math.abs(ticks));
    }

    /** A cell with a template (its plants at rest) was installed. */
    static void install(int plants) {
        installs++;
        installPlants += plants;
        secInstalls++;
        secInstallPlants += plants;
    }

    /** A tank in view went between the sway stage and another one. */
    static void stageFlip(int region, int from, int to, double edge) {
        stageFlips++;
        secFlips++;
        frameHitch = true;
        LogArea.RENDER.debug("sway hitch: tank {} stage {} -> {} at {} blocks", region, from, to, f2(edge));
    }

    /** End of the main frame's patching: the governor's state. */
    static void endFrame(double g, int maxInterval, double range, long backThisFrame) {
        if (backThisFrame > 0) posesBack++;
        if (!Double.isNaN(lastG) && g != lastG) {
            gChanges++;
            secG++;
        }
        if (lastInterval >= 0 && maxInterval != lastInterval) {
            intervalChanges++;
            secInterval++;
            LogArea.RENDER.debug("sway hitch: longest interval {} -> {}", lastInterval, maxInterval);
        }
        if (!Double.isNaN(lastRange) && range != lastRange) rangeChanges++;
        lastG = g;
        lastInterval = maxInterval;
        lastRange = range;
        secGMin = Math.min(secGMin, g);
        secGMax = Math.max(secGMax, g);
        secIntMin = Math.min(secIntMin, maxInterval);
        secIntMax = Math.max(secIntMax, maxInterval);
        secLagMax = Math.max(secLagMax, frameLagMax);
        poseLagMaxTicks = Math.max(poseLagMaxTicks, frameLagMax);
        if (frameHitch) hitchFrames++;
        long now = System.nanoTime();
        if (now - secStart >= 1_000_000_000L) {
            LogArea.RENDER.debug("sway hitch 1s: {} frames, game time jumps {} ({}..{} ticks), sway time jumps {}, poses back {}, g {}..{} ({} changes), "
                            + "longest interval {}..{} ({} changes), range {}, cells rebuilt {} ({} plants), stage flips {}, long frames {} (max {} ms), "
                            + "oldest pose {} ticks behind",
                    secFrames, secRawJumps, f2(secRawMin), f2(secRawMax), secUsedJumps, secPosesBack, f2(secGMin), f2(secGMax), secG,
                    secIntMin, secIntMax, secInterval, f2(range), secInstalls, secInstallPlants, secFlips, secSpikes, f2(secSpikeMax), f2(secLagMax));
            secStart = now;
            secFrames = secRawJumps = secUsedJumps = secPosesBack = secG = secInterval = secInstalls = secInstallPlants = secFlips = secSpikes = 0;
            secRawMin = secRawMax = secLagMax = secSpikeMax = secGMax = 0;
            secGMin = Double.MAX_VALUE;
            secIntMin = Integer.MAX_VALUE;
            secIntMax = 0;
        }
    }

    /** The totals as one line (dev scenes). */
    public static String summary() {
        return String.format(Locale.ROOT, "frames %d, game time jumps %d (back %d, max %.2f ticks), sway time jumps %d (back %d, max %.2f ticks), "
                        + "frames with a plant posed back %d (%d plants), hitch frames %d, g changes %d, longest interval changes %d, range changes %d, "
                        + "cells rebuilt %d (%d plants), stage flips %d, long frames %d (max %.1f ms), oldest pose %.2f ticks behind",
                frames, rawJumps, rawBack, rawJumpMax, usedJumps, usedBack, usedJumpMax, posesBack, posesBackPlants, hitchFrames, gChanges,
                intervalChanges, rangeChanges, installs, installPlants, stageFlips, frameSpikes, frameSpikeMaxMs, poseLagMaxTicks);
    }

    private static String f2(double d) {
        return String.format(Locale.ROOT, "%.2f", d);
    }
}
