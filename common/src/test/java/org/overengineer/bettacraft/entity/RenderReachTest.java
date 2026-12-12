package org.overengineer.bettacraft.entity;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

/** M79.6: the minimum render distance of our animals ({@link RenderReach}). */
class RenderReachTest {
    /** A fry: hitbox about 0.04 blocks, vanilla draws it only up to 2.56 blocks. */
    private static final double FRY = 0.04;

    @Test
    void zeroIsVanilla() {
        assertEquals(FRY * 64, RenderReach.reach(FRY, 1.0, 0), 1e-9);
        assertFalse(RenderReach.shouldRender(3 * 3, FRY, 1.0, 0));
        assertTrue(RenderReach.shouldRender(2.5 * 2.5, FRY, 1.0, 0));
    }

    @Test
    void aFryIsDrawnUpToTheMinimum() {
        assertEquals(8, RenderReach.reach(FRY, 1.0, 8), 1e-9);
        assertTrue(RenderReach.shouldRender(7 * 7, FRY, 1.0, 8));
        assertFalse(RenderReach.shouldRender(8.5 * 8.5, FRY, 1.0, 8));
    }

    @Test
    void theMinimumScalesWithTheEntityDistance() {
        assertEquals(4, RenderReach.reach(FRY, 0.5, 8), 1e-9);
        assertEquals(40, RenderReach.reach(FRY, 5.0, 8), 1e-9);
        assertFalse(RenderReach.shouldRender(7 * 7, FRY, 0.5, 8));
    }

    @Test
    void biggerAnimalsKeepVanillasLongerDistance() {
        // a betta of 0.3 blocks: 19.2 blocks by vanilla, more than the minimum
        assertEquals(0.3 * 64, RenderReach.reach(0.3, 1.0, 8), 1e-9);
        assertTrue(RenderReach.shouldRender(19 * 19, 0.3, 1.0, 8));
    }

    @Test
    void anUnknownSizeCountsAsOneBlock() {
        assertEquals(64, RenderReach.reach(Double.NaN, 1.0, 8), 1e-9);
    }
}
