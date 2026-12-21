package org.overengineer.bettacraft.client.render;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;
import org.overengineer.bettacraft.critters.Critter;
import org.overengineer.bettacraft.critters.CritterGenes;
import org.overengineer.bettacraft.critters.CritterSpecies;
import org.overengineer.bettacraft.critters.CritterSync;

/** M80.9: when the critter mesh of a tank counts as stale (the animals it shows, how far they may move before it is rebuilt). */
class CritterMeshesTest {
    @Test
    void staleDistanceIsAQuarterPixelAtTheAnimalsDistance() {
        // a quarter of a pixel of a 1080p screen at 70 degrees is about 0.00032 rad; 0.00025 blocks per block of distance, at least 0.0005
        assertEquals(0.0005, CritterRenderer.staleDistance(1), 1e-9);
        assertEquals(0.004, CritterRenderer.staleDistance(16 * 16), 1e-9);
        assertEquals(0.012, CritterRenderer.staleDistance(48 * 48), 1e-9);
    }

    @Test
    void anAnimalIsStaleWhenItMovedTurnedOrChanged() {
        CritterMeshes.Plan p = new CritterMeshes.Plan(false, 0xF000F0, false, null);
        for (int i = 0; i < 100; i++) p.animal(i + 7, i, 64, 2 * i, i * 3F, 1, 42 + i); // grows past its first capacity
        CritterMeshes.Batch b = new CritterMeshes.Batch();
        assertFalse(b.usable(false));
        b.adopt(p);
        assertTrue(b.usable(false));
        assertFalse(b.usable(true), "built without a shader pack: not drawn with one");
        assertEquals(100, b.count());
        assertEquals(-1, b.slot(6));
        int s = b.slot(57);
        assertEquals(50, s);
        double eps = 0.004;
        assertFalse(b.stale(s, 50, 64, 100, 150F, 1, 92, eps), "where it was built");
        assertFalse(b.stale(s, 50.003, 64, 100, 151.5F, 1, 92, eps), "below the thresholds");
        assertTrue(b.stale(s, 50.005, 64, 100, 150F, 1, 92, eps), "moved");
        assertTrue(b.stale(s, 50, 64, 100, 152.5F, 1, 92, eps), "turned");
        assertTrue(b.stale(s, 50, 64, 100, 150F, 2, 92, eps), "another level of detail");
        assertTrue(b.stale(s, 50, 64, 100, 150F, 1, 93, eps), "another look");
        assertFalse(b.stale(s, 50, 64, 100, 150F + 360F, 1, 92, eps), "the same heading");
    }

    @Test
    void rebuildsAreThrottled() {
        CritterMeshes.Batch b = new CritterMeshes.Batch();
        assertTrue(b.canSubmit(10_000_000_000L, 20));
        b.adopt(new CritterMeshes.Plan(true, 0, false, null));
        assertTrue(b.usable(true));
    }

    @Test
    void theBehaviourOfM81RebuildsTheMesh() {
        // M81: a crayfish raising its claws, a snail pulling into its shell, a Himalaya Tylomelania growing its dots: a new signature,
        // so the tank's mesh is rebuilt (the place and the heading may stay the same)
        Critter crayfish = new Critter(1, CritterSpecies.DWARF_CRAYFISH, false, CritterGenes.WILD, 0, 64, 0);
        int calm = CritterRenderer.signature(crayfish);
        crayfish.clientFlags |= CritterSync.F_THREAT;
        assertTrue(calm != CritterRenderer.signature(crayfish), "threat pose");
        Critter snail = new Critter(2, CritterSpecies.ZEBRA_NERITE, false, CritterGenes.WILD, 0, 64, 0);
        int out = CritterRenderer.signature(snail);
        assertTrue(CritterRenderer.footShown(snail, true, false));
        snail.clientFlags |= CritterSync.F_RETRACT;
        assertTrue(out != CritterRenderer.signature(snail), "pulled in");
        assertFalse(CritterRenderer.footShown(snail, true, true), "no foot when pulled in");
        Critter apple = new Critter(3, CritterSpecies.APPLE_SNAIL, false, CritterGenes.WILD, 0, 64, 0);
        assertTrue(CritterRenderer.footShown(apple, true, true), "an apple snail keeps its foot");
        Critter tylo = new Critter(4, CritterSpecies.TYLOMELANIA_HIMALAYA, false, CritterGenes.WILD, 0, 64, 0);
        tylo.clientSize = 0.4F;
        int young = CritterRenderer.signature(tylo);
        tylo.clientSize = 0.7F;
        assertTrue(young != CritterRenderer.signature(tylo), "dots come with the size");
        Critter gold = new Critter(5, CritterSpecies.TYLOMELANIA_GOLD, false, CritterGenes.WILD, 0, 64, 0);
        gold.clientSize = 0.7F;
        assertTrue(CritterRenderer.signature(tylo) != CritterRenderer.signature(gold), "another species");
    }
}
