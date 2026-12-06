package org.overengineer.bettacraft.client.interior;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

/** M77 (A5): the update interval of the patched sway and the governor that keeps it within the time budget. */
class SwayScheduleTest {
    @Test
    void noPoseOlderThanTheLimit() {
        for (double fps : new double[] {5, 10, 20, 30, 59.9, 60, 75, 144, 240, 1000}) {
            double frame = 1e9 / fps;
            int max = SwaySchedule.maxInterval(frame);
            assertTrue(max >= 1, "at least every frame");
            assertEquals(Integer.bitCount(max), 1, "a power of two");
            assertTrue(max == 1 || max * frame <= SwaySchedule.MAX_AGE_NANOS, fps + " fps: " + max + " frames are older than 100 ms");
        }
    }

    @Test
    void intervalKeepsThePoseWithinThreshold() {
        for (int max : new int[] {1, 2, 4, 8, 16}) {
            for (double g : new double[] {1, 1.25, 3, 40}) {
                for (double px = 0.001; px < 40; px *= 1.37) {
                    int n = SwaySchedule.interval(px, g, max);
                    assertTrue(n >= 1 && n <= max, "within 1.." + max);
                    assertEquals(1, Integer.bitCount(n), "a power of two");
                    // never further off than T * g pixels, unless it is updated every frame already
                    assertTrue(n == 1 || n * px <= SwaySchedule.T * g + 1e-9, px + " px/frame, g " + g + ": interval " + n);
                    // and as long as allowed: twice the interval would be too far off or too old
                    assertTrue(n == max || 2 * n * px > SwaySchedule.T * g, px + " px/frame, g " + g + ": interval " + n + " could be longer");
                }
                assertEquals(max, SwaySchedule.interval(0, g, max), "a plant that does not move waits the longest");
            }
        }
    }

    @Test
    void stemsNearAreUpdatedEveryFrameAndCarpetsFarSeldom() {
        double ppb = 1080 / (2 * Math.tan(Math.toRadians(70) / 2)); // 771 px per block at distance 1
        double frame = 1 / 60.0;
        int max = SwaySchedule.maxInterval(1e9 / 60);
        // a stem (swayMax 0.9 interior blocks) of a tank at scale 16, 2 blocks away: about 2 px per frame
        double stem = 0.9 * SwayKernel.W * 20 / 16;
        assertEquals(1, SwaySchedule.interval(SwaySchedule.pixelsPerFrame(stem, frame, 2, ppb), 1, max));
        // the same at 12 blocks: every other frame or less often
        assertTrue(SwaySchedule.interval(SwaySchedule.pixelsPerFrame(stem, frame, 12, ppb), 1, max) >= 2);
        // Anubias (swayMax 0.08) at 4 blocks: the longest interval
        double anubias = 0.08 * SwayKernel.W * 20 / 16;
        assertEquals(max, SwaySchedule.interval(SwaySchedule.pixelsPerFrame(anubias, frame, 4, ppb), 1, max));
    }

    @Test
    void governorSlowsEveryPlantDownThenShrinksTheRangeOnlyAtTheLimit() {
        SwaySchedule s = new SwaySchedule();
        double budget = 2e6;
        for (int i = 0; i < 200; i++) s.frame(5_000_000, budget, false);
        assertTrue(s.g() > 1, "g grows over the budget");
        assertEquals(1, s.range(), 0, "the range stays while plants can wait longer");
        double g = s.g();
        for (int i = 0; i < 200; i++) s.frame(5_000_000, budget, true);
        assertEquals(g, s.g(), 0, "at the limit g stays");
        assertTrue(s.range() < 1, "stage 2: the range shrinks at the limit");
        assertTrue(s.range() >= SwaySchedule.RANGE_MIN, "never below its floor");
        // inside the hysteresis band nothing changes
        for (int i = 0; i < 60; i++) s.frame(1_800_000, budget, true); // the running mean settles
        double r = s.range();
        for (int i = 0; i < 300; i++) s.frame(1_800_000, budget, true);
        assertEquals(r, s.range(), 1e-12, "no pumping between 60 % and 100 % of the budget");
        // time again: first the range comes back (below 85 %), then g falls to 1 (below 60 %)
        for (int i = 0; i < 300; i++) s.frame(1_500_000, budget, true);
        assertEquals(1, s.range(), 0, "the range comes back below 85 % of the budget");
        assertEquals(g, s.g(), 0, "g stays above 60 %");
        int frames = 0;
        while (s.range() < 1 && frames < 10_000) {
            s.frame(100_000, budget, true);
            frames++;
            assertEquals(g, s.g(), 0, "g waits for the range");
        }
        assertEquals(1, s.range(), 0);
        for (int i = 0; i < 10_000; i++) s.frame(100_000, budget, false);
        assertEquals(1, s.g(), 0, "back to full rate");
    }

    @Test
    void aBurstAtTheLimitDoesNotShrinkTheRange() {
        SwaySchedule s = new SwaySchedule();
        // one heavy frame (every plant posed at once when a tank comes into view), then well within the budget
        s.frame(40_000_000, 2e6, true);
        for (int i = 0; i < 25; i++) s.frame(500_000, 2e6, true);
        assertEquals(1, s.range(), 0, "a single burst is no reason for stage 2");
    }

    @Test
    void fixedValuesWinAndResetGoesBack() {
        SwaySchedule s = new SwaySchedule();
        s.fixedG = 4;
        s.fixedRange = 0.5;
        for (int i = 0; i < 100; i++) s.frame(10_000_000, 1e6, true);
        assertEquals(4, s.g(), 0);
        assertEquals(0.5, s.range(), 0);
        s.fixedG = Double.NaN;
        s.fixedRange = Double.NaN;
        s.reset();
        assertEquals(1, s.g(), 0);
        assertEquals(1, s.range(), 0);
    }
}
