package org.overengineer.bettacraft.tank.interior;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.HashSet;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;
import org.overengineer.bettacraft.tank.interior.trowel.TrowelArea;
import org.overengineer.bettacraft.tank.interior.trowel.TrowelMode;
import org.overengineer.bettacraft.tank.interior.trowel.TrowelShape;

/**
 * M75: the pure parts of the substrate trowel: the fill area parser ({@code interior.trowelFillArea}: valid, spaces, x / X / the
 * multiplication sign, 0, 1025, negative, text, empty; it never throws), the squares and the fill, the spiral order, the weighted
 * pick and the shares of a block ({@link SubstrateCost}).
 */
class TrowelTest {
    @Test
    void parsesTheFillArea() {
        assertEquals(new TrowelArea(64, 64), TrowelArea.parse("64x64"));
        assertEquals(new TrowelArea(80, 48), TrowelArea.parse(" 80 X 48 "));
        assertEquals(new TrowelArea(12, 7), TrowelArea.parse("12×7"));
        assertEquals(new TrowelArea(1, 1024), TrowelArea.parse("1x1024"));
        assertEquals(new TrowelArea(5, 9), TrowelArea.parse("0005x0009"));
        for (Object bad : new Object[]{"0x64", "64x0", "1025x64", "64x1025", "-1x64", "64x-3", "64", "x", "abc", "", "  ", "64x64x64", "64*64",
                "9999x9999", "12345x1", "64 x", null, 64, List.of("64x64")}) {
            assertNull(TrowelArea.parse(bad), "invalid: " + bad);
            assertFalse(TrowelArea.valid(bad));
            assertEquals(TrowelArea.DEFAULT, TrowelArea.of(bad), "falls back to 64x64: " + bad);
        }
        assertEquals("64x64", TrowelArea.DEFAULT.toString());
        assertEquals(TrowelArea.DEFAULT, TrowelArea.parse(TrowelArea.DEFAULT_TEXT));
    }

    @Test
    void areaIsCentred() {
        TrowelArea odd = new TrowelArea(5, 3);
        assertTrue(odd.contains(-2, -1) && odd.contains(2, 1) && !odd.contains(3, 0) && !odd.contains(0, 2) && !odd.contains(-3, 0));
        TrowelArea even = new TrowelArea(4, 64);
        assertTrue(even.contains(-2, -32) && even.contains(1, 31) && !even.contains(2, 0) && !even.contains(0, 32) && !even.contains(0, -33));
        int n = 0;
        for (int x = -40; x < 40; x++) for (int z = -40; z < 40; z++) if (new TrowelArea(64, 64).contains(x, z)) n++;
        assertEquals(4096, n, "64x64 covers 4096 floor blocks");
    }

    @Test
    void squaresOfEveryMode() {
        for (TrowelMode m : TrowelMode.values()) {
            if (m.fill()) continue;
            List<TrowelShape.Offset> sq = TrowelShape.square(m.size());
            assertEquals(m.size() * m.size(), sq.size(), m.name());
            assertEquals(new TrowelShape.Offset(0, 0), sq.getFirst(), "the click first");
            Set<TrowelShape.Offset> unique = new HashSet<>(sq);
            assertEquals(sq.size(), unique.size());
            int r = m.size() / 2;
            for (TrowelShape.Offset o : sq) assertTrue(Math.abs(o.dx()) <= r && Math.abs(o.dz()) <= r);
            // the spiral: never farther than a later one
            for (int i = 1; i < sq.size(); i++) {
                TrowelShape.Offset a = sq.get(i - 1), b = sq.get(i);
                assertTrue(a.dx() * a.dx() + a.dz() * a.dz() <= b.dx() * b.dx() + b.dz() * b.dz());
            }
        }
        assertEquals(TrowelMode.THREE, TrowelMode.ONE.step(1));
        assertEquals(TrowelMode.ONE, TrowelMode.FILL.step(1));
        assertEquals(TrowelMode.FILL, TrowelMode.ONE.step(-1));
    }

    @Test
    void fillFollowsTheSameLookAndStopsAtTheArea() {
        // a 10 x 6 floor (x 0..9, z 0..5 from the click at 2, 2) with a wall of another look at x = 5 (z 0..4, open at z 5)
        TrowelShape.Same same = (dx, dz) -> {
            int x = dx + 2, z = dz + 2;
            if (x < 0 || z < 0 || x >= 10 || z >= 6) return false;
            return !(x == 5 && z <= 4);
        };
        TrowelShape.Fill all = TrowelShape.fill(new TrowelArea(64, 64), same);
        assertEquals(60 - 5, all.offsets().size(), "around the wall through the gap");
        assertFalse(all.limited());
        TrowelShape.Fill small = TrowelShape.fill(new TrowelArea(3, 3), same);
        assertEquals(9, small.offsets().size());
        assertTrue(small.limited(), "more of the same look beyond the area");
        TrowelShape.Fill none = TrowelShape.fill(TrowelArea.DEFAULT, (dx, dz) -> false);
        assertTrue(none.offsets().isEmpty());
        // a 64 x 64 limit of a huge floor: exactly 4096
        TrowelShape.Fill big = TrowelShape.fill(TrowelArea.DEFAULT, (dx, dz) -> true);
        assertEquals(4096, big.offsets().size());
        assertTrue(big.limited());
    }

    @Test
    void weightedPickIsDeterministicAndFollowsTheWeights() {
        int[] w = {1, 3};
        int[] count = new int[2];
        for (int x = 0; x < 100; x++)
            for (int z = 0; z < 100; z++) {
                int a = TrowelShape.pick(w, null, x, z, 42);
                assertEquals(a, TrowelShape.pick(w, null, x, z, 42), "same position, same pick");
                count[a]++;
            }
        double share = count[1] / 10000.0;
        assertTrue(share > 0.72 && share < 0.78, "weight 3 of 4: " + share);
        assertEquals(0, TrowelShape.pick(w, new boolean[]{true, false}, 5, 5, 42), "only the allowed one");
        assertEquals(-1, TrowelShape.pick(w, new boolean[]{false, false}, 5, 5, 42));
        int differ = 0;
        for (int x = 0; x < 50; x++) if (TrowelShape.pick(w, null, x, 0, 1) != TrowelShape.pick(w, null, x, 0, 2)) differ++;
        assertTrue(differ > 5, "another seed, another pattern");
    }

    @Test
    void sharesOfABlockAreExact() {
        for (int n = 1; n <= SubstrateCost.MAX_FACTOR; n++) {
            assertEquals(0, SubstrateCost.UNIT % n, "1/" + n + " is whole");
            assertEquals(SubstrateCost.UNIT, SubstrateCost.units(n) * n);
        }
        assertEquals(0, SubstrateCost.units(0));
        assertEquals("1/2", SubstrateCost.text(SubstrateCost.UNIT / 2));
        assertEquals("1 1/3", SubstrateCost.text(SubstrateCost.UNIT + SubstrateCost.UNIT / 3));
        assertEquals("2", SubstrateCost.text(2L * SubstrateCost.UNIT));
        // 3x3 at 2 floor blocks per block: 9 halves = 5 blocks taken, half a block left
        long need = 9L * SubstrateCost.units(2);
        long blocks = (need + SubstrateCost.UNIT - 1) / SubstrateCost.UNIT;
        assertEquals(5, blocks);
        assertEquals(SubstrateCost.UNIT / 2, blocks * SubstrateCost.UNIT - need);
    }
}
