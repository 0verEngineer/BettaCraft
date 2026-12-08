package org.overengineer.bettacraft.client.interior;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Random;
import org.junit.jupiter.api.Test;

/**
 * M77: the clock the plants sway by. The client's game time is set by the server once a second and goes back or forward by a
 * tick or more then; the sway time must run on without a step.
 */
class SwayClockTest {
    /** A client at {@code fps} frames a second for {@code seconds}: game time + partial tick, the server's set-time every 20 ticks. */
    private static double[] run(SwayClock c, double fps, int seconds, double serverTps, long gameTimeStart) {
        double delta = 20 / fps;
        long gameTime = gameTimeStart;
        double residual = 0, serverTicks = gameTimeStart, minStep = Double.MAX_VALUE, maxStep = 0;
        double last = c.advance(gameTime, delta);
        int frames = (int) (fps * seconds);
        for (int f = 0; f < frames; f++) {
            residual += delta;
            int ticks = (int) residual;
            residual -= ticks;
            gameTime += ticks;
            double before = serverTicks;
            serverTicks += serverTps / fps;
            // the server's time packet once every 20 of its ticks: the client's game time is set to the server's
            if ((long) (serverTicks / 20) != (long) (before / 20)) gameTime = (long) serverTicks;
            double t = c.advance(gameTime + residual, delta);
            double step = t - last;
            minStep = Math.min(minStep, step);
            maxStep = Math.max(maxStep, step);
            last = t;
        }
        return new double[] {minStep, maxStep, last};
    }

    @Test
    void serverTimeCorrectionsDoNotStepTheSway() {
        for (double tps : new double[] {20, 19.7, 15, 8, 20.4}) {
            for (double fps : new double[] {30, 60, 144}) {
                SwayClock c = new SwayClock();
                double[] r = run(c, fps, 30, tps, 4136);
                double delta = 20 / fps;
                // every frame advances by its own delta (float rounding aside), never back, never more
                assertEquals(delta, r[0], 1e-6, tps + " tps, " + fps + " fps: smallest step");
                assertEquals(delta, r[1], 1e-6, tps + " tps, " + fps + " fps: largest step");
                if (tps < 19.5 || tps > 20.2) assertTrue(c.corrections > 0, tps + " tps: the server set the time");
            }
        }
    }

    @Test
    void sameFramePausedOrFrozenStandsStill() {
        SwayClock c = new SwayClock();
        c.advance(100.25, 0.33);
        double t = c.advance(100.58, 0.33);
        assertEquals(t, c.advance(100.58, 0.33), "a second call in the same frame");
        // paused: the game time and the partial tick stand still while the frames go on (delta keeps its value)
        for (int i = 0; i < 50; i++) assertEquals(t, c.advance(100.58, 0.33), "paused");
        // and on again
        assertEquals(t + 0.33, c.advance(100.91, 0.33), 1e-9, "after the pause");
    }

    @Test
    void startsSmallInAnOldWorld() {
        // ten million ticks (almost six days of play): a float of that has steps of a whole tick; the clock starts at 0
        SwayClock c = new SwayClock();
        double[] r = run(c, 60, 10, 18, 10_000_000L);
        assertTrue(r[2] < 700, "time " + r[2]);
        float f = (float) r[2];
        assertTrue(Math.ulp(f) < 1e-3, "float steps " + Math.ulp(f));
    }

    @Test
    void longFramesAndLevelChangesAdvanceByTheFrame() {
        SwayClock c = new SwayClock();
        c.advance(500, 0.3);
        // another level: its game time is somewhere else entirely
        assertEquals(0.3, c.advance(9_000_000.4, 0.3), 1e-9);
        // a frame of a second and a half: the client ran only 10 ticks, the frame says 30; at most 10
        assertEquals(10.3, c.advance(9_000_010.4, 30), 1e-9);
        Random rnd = new Random(77);
        double t = c.time(), raw = 9_000_010.4;
        for (int i = 0; i < 1000; i++) {
            double d = rnd.nextDouble() * 2;
            raw += rnd.nextInt(10) == 0 ? rnd.nextInt(7) - 3 + d : d;
            double n = c.advance(raw, d);
            assertTrue(n >= t, "never back");
            t = n;
        }
    }
}
