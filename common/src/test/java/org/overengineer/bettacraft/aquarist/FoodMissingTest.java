package org.overengineer.bettacraft.aquarist;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

/** M84.1 point 12: the closest way of making a food, ties as "or", the cap of a round is no miss, entries per food. */
class FoodMissingTest {
    @Test
    void theClosestWayIsKept() {
        FoodMissing.Best b = new FoodMissing.Best();
        b.offer(List.of("key:place", "item:minecraft:wheat"));
        b.offer(List.of("key:salt"));
        assertEquals(List.of(List.of("key:salt")), b.ways().stream().map(List::copyOf).toList());
        assertEquals(List.of("key:salt"), b.asNeeds());
    }

    @Test
    void twoEqualWaysAreAlternatives() {
        FoodMissing.Best b = new FoodMissing.Best();
        b.offer(List.of("item:a:x"));
        b.offer(List.of("item:a:y"));
        b.offer(List.of("item:a:z")); // a third one is not kept
        assertEquals(2, b.ways().size());
        assertEquals(List.of("or:item:a:x~item:a:y"), b.asNeeds());
        assertEquals("item:a:food item:a:x | item:a:y", FoodMissing.entry("item:a:food", b.ways()));
    }

    @Test
    void waterOfAnotherBiomeOnlyWithoutAnotherWay() {
        FoodMissing.Best b = new FoodMissing.Best();
        b.offer(List.of("key:water_swamp_bottle"));
        b.offer(List.of("item:minecraft:wheat", "key:place"));
        assertEquals(List.of("item:minecraft:wheat", "key:place"), b.asNeeds(), "the hay infusion way, not swamp water");
        FoodMissing.Best only = new FoodMissing.Best();
        only.offer(List.of("key:water_swamp_bottle", "key:furnace"));
        assertEquals(List.of("key:water_swamp_bottle", "key:furnace"), only.asNeeds(), "no other way: swamp water is said");
    }

    @Test
    void theCapOfARoundIsNoMiss() {
        FoodMissing.Best b = new FoodMissing.Best();
        b.offer(List.of("key:water"));
        b.offer(List.of(FoodMissing.LATER));
        assertTrue(b.solved(), "the rest comes next round");
        assertEquals(List.of(FoodMissing.LATER), b.asNeeds());
    }

    @Test
    void entriesPerFood() {
        String e = FoodMissing.entry("item:bettacraft:betta_pellets", List.of(List.of("any:minecraft:cod,minecraft:salmon,47", "key:fuel", "key:furnace", "key:salt")));
        FoodMissing.Entry p = FoodMissing.parse(e);
        assertEquals("item:bettacraft:betta_pellets", p.subject());
        assertEquals(1, p.ways().size());
        assertEquals(FoodMissing.MAX_NEEDS, p.ways().getFirst().size(), "at most three needs a way");
        List<String> entries = new ArrayList<>();
        FoodMissing.add(entries, e);
        FoodMissing.add(entries, e.replace("key:fuel", "key:place"));
        assertEquals(1, entries.size(), "a food once");
        for (int i = 0; i < 10; i++) FoodMissing.add(entries, "item:a:f" + i + " key:fuel");
        assertEquals(FoodMissing.MAX_FOODS, entries.size());
    }

    @Test
    void aFoodOfItsOwnIsNoIngredient() {
        List<String> entries = new ArrayList<>(List.of("item:a:pellets item:a:infusoria", "item:a:daphnia item:a:infusoria key:place", "item:a:infusoria key:bottles"));
        FoodMissing.remove(entries, "item:a:infusoria");
        assertEquals(List.of("item:a:daphnia key:place", "item:a:infusoria key:bottles"), entries);
        assertFalse(entries.stream().anyMatch(s -> s.startsWith("item:a:pellets")), "its own entry tells what the infusoria lack");
        List<String> grown = new ArrayList<>(List.of("item:a:rotifers grown:a:phyto,a:phyto_culture grown:a:infusoria,a:infusoria_culture"));
        FoodMissing.remove(grown, "item:a:infusoria");
        assertEquals(List.of("item:a:rotifers grown:a:phyto,a:phyto_culture"), grown, "a food he makes himself, also where it grows");
    }

    @Test
    void aStarterOfTheFoodIsNamedAsStarterAndTheWayWithoutItWins() {
        java.util.Set<String> self = java.util.Set.of("item:b:rotifers", "item:b:rotifer_culture");
        FoodMissing.Best b = new FoodMissing.Best(self);
        b.offer(List.of("item:b:rotifers", "grown:b:phyto,b:phyto_culture"));
        b.offer(List.of("grown:b:phyto,b:phyto_culture"));
        assertEquals(List.of("grown:b:phyto,b:phyto_culture"), b.asNeeds(), "the start recipe without rotifers");
        FoodMissing.Best only = new FoodMissing.Best(self);
        only.offer(List.of("item:b:rotifers"));
        assertEquals(List.of(List.of("starter:item:b:rotifers")), only.report().stream().map(List::copyOf).toList());
    }

    @Test
    void whatBothWaysLackComesFirst() {
        FoodMissing.Best b = new FoodMissing.Best();
        b.offer(List.of("item:a:phyto", "item:a:x"));
        b.offer(List.of("item:a:phyto", "item:a:y"));
        assertEquals(List.of(List.of("item:a:phyto", "or:item:a:x~item:a:y")), b.report().stream().map(List::copyOf).toList());
    }

    /** M84.2: an "or" of an "or" is one flat "or" (nested ones could not be read back: a part was read as an item id and failed). */
    @Test
    void anOrOfAnOrIsFlat() {
        assertEquals("or:item:a:x~item:a:y~item:a:z", FoodMissing.or("or:item:a:x~item:a:y", "item:a:z"));
        assertEquals("or:item:a:x~item:a:y~any:a:p,a:q,3", FoodMissing.or("item:a:x", "or:item:a:y~any:a:p,a:q,3"));
        assertEquals(List.of("item:a:x", "item:a:y", "item:a:z"), List.of(FoodMissing.orParts("or:item:a:x~item:a:y~item:a:z")));
        assertEquals("or:starter:item:b:r~item:a:y", FoodMissing.starter("or:item:b:r~item:a:y", java.util.Set.of("item:b:r")));
    }
}
