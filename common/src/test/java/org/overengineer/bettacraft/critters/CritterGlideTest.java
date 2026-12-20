package org.overengineer.bettacraft.critters;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import org.junit.jupiter.api.Test;

/** The glide of the small animals between two care steps follows how far apart the steps come in (a slow server). */
class CritterGlideTest {
    @Test
    void startsAtOneSecondAndALittleMore() {
        assertEquals(CritterGlide.DEFAULT_MS * CritterGlide.SLACK, new CritterGlide().duration(), 1e-9);
    }

    @Test
    void slowServerGlidesLonger() {
        CritterGlide g = new CritterGlide();
        long t = 0;
        for (int i = 0; i < 6; i++) g.update(t += 1430); // 14 ticks a second: a care step every 1.43 s
        assertEquals(1430 * CritterGlide.SLACK, g.duration(), 1e-6);
    }

    @Test
    void leftOutStepsAndExtraUpdatesDoNotCount() {
        CritterGlide g = new CritterGlide();
        long t = 0;
        g.update(t);
        g.update(t += 1000);
        g.update(t += 2000); // a step left out (nothing moved)
        g.update(t += 150); // an extra update (a larva hatched)
        g.update(t += 850);
        g.update(t += 9000); // a pause
        assertEquals(1000 * CritterGlide.SLACK, g.duration(), 1e-6);
    }

    @Test
    void neverShorterThanATickRateOfTwenty() {
        CritterGlide g = new CritterGlide();
        long t = 0;
        for (int i = 0; i < 6; i++) g.update(t += 600); // catching up after a lag spike
        assertEquals(CritterGlide.DEFAULT_MS * CritterGlide.SLACK, g.duration(), 1e-6);
    }

    /** With the glide as long as the steps (and a little more), an animal walking on never stands still before the next step. */
    @Test
    void walkingAnimalDoesNotStopBetweenSteps() {
        CritterGlide g = new CritterGlide();
        long gap = 1430, t = 0;
        Critter c = new Critter(1, CritterSpecies.NEOCARIDINA, true, CritterGenes.WILD, 0, 0, 0);
        for (int i = 0; i < 8; i++) g.update(t += gap);
        for (int step = 1; step <= 4; step++) {
            Critter next = new Critter(1, CritterSpecies.NEOCARIDINA, true, CritterGenes.WILD, step * 0.1, 0, 0);
            double before = g.duration();
            g.update(t += gap);
            CritterSync.adopt(List.of(c), List.of(next), t, before);
            c = next;
            // just before the next step comes in, it is still on its way
            double almost = c.renderX(t + gap - 20, g.duration()), later = c.renderX(t + gap - 10, g.duration());
            assertTrue(later > almost, "stands still before the next step at step " + step);
        }
    }
}
