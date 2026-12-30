package org.overengineer.bettacraft.critters;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Test;

/** M85 (2): the population limit per species of small animals in their breeding logic (pure, no Minecraft world). */
class CritterLimitTest {
    private static CritterLife.Env env(Map<CritterSpecies, Integer> limits) {
        Map<CritterSpecies.Group, Double> b = new EnumMap<>(CritterSpecies.Group.class);
        for (CritterSpecies.Group g : CritterSpecies.Group.values()) b.put(g, 1.0);
        return new CritterLife.Env(0.9F, true, 25, 0, 0, 200, b, true, true).withLimits(limits);
    }

    private static Critter adult(int id, CritterSpecies s, boolean female) {
        Critter c = new Critter(id, s, female, CritterGenes.WILD, 1.5, 1.0 / 32, 1.0);
        c.age = s.juvenileDays() + 1;
        return c;
    }

    private static long alive(List<Critter> l, CritterSpecies s) {
        return l.stream().filter(c -> c.alive() && c.species == s).count();
    }

    /** Twenty days of a pair of shrimp: without a limit they breed; with a limit of 6 they never pass it; at the limit no female gets eggs. */
    @Test
    void shrimpStayAtTheirLimit() {
        for (int lim : new int[]{-1, 6, 2}) {
            Random rnd = new Random(85);
            List<Critter> l = new ArrayList<>(List.of(adult(1, CritterSpecies.NEOCARIDINA, true), adult(2, CritterSpecies.NEOCARIDINA, false)));
            AtomicInteger ids = new AtomicInteger(10);
            Map<CritterSpecies, Integer> limits = lim < 0 ? Map.of() : Map.of(CritterSpecies.NEOCARIDINA, lim);
            int lost = 0;
            boolean berried = false;
            for (int i = 0; i < 24 * 20; i++) {
                CritterLife.Result r = CritterLife.step(l, new ArrayList<>(), env(limits), 1.0 / 24, new double[]{100}, rnd, ids::getAndIncrement);
                int[] n = r.limitLost.get(CritterSpecies.NEOCARIDINA);
                if (n != null) lost += n[0];
                berried |= l.get(0).berried();
                if (lim >= 0) assertTrue(alive(l, CritterSpecies.NEOCARIDINA) <= lim, "never above " + lim + ": " + alive(l, CritterSpecies.NEOCARIDINA));
            }
            if (lim < 0) assertTrue(alive(l, CritterSpecies.NEOCARIDINA) > 6, "without a limit they breed: " + alive(l, CritterSpecies.NEOCARIDINA));
            if (lim == 6) assertTrue(alive(l, CritterSpecies.NEOCARIDINA) >= 3, "they breed up to it: " + alive(l, CritterSpecies.NEOCARIDINA));
            if (lim == 2) {
                assertEquals(2, alive(l, CritterSpecies.NEOCARIDINA), "at the limit");
                assertTrue(!berried && lost == 0, "at the limit no brood starts");
            }
        }
    }

    /** The limit of one species does not touch another. */
    @Test
    void aLimitIsPerSpecies() {
        CritterLife.Env e = env(Map.of(CritterSpecies.NEOCARIDINA, 0));
        List<Critter> l = List.of(adult(1, CritterSpecies.NEOCARIDINA, true), adult(2, CritterSpecies.RAMSHORN, true));
        assertEquals(0, e.room(l, CritterSpecies.NEOCARIDINA));
        assertTrue(e.room(l, CritterSpecies.RAMSHORN) > 1000);
    }
}
