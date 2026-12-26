package org.overengineer.bettacraft.datagen;

import java.util.function.BiConsumer;

/** M84 English texts: the larva tub without bottles, food sizes, the aquarist's food work and bags, the food bench, the handbook settings. German in {@code de_de.json}. */
final class LangM84 {
    private LangM84() {}

    static void addAll(BiConsumer<String, String> a) {
        a.accept("bettacraft.configuration.handbook", "Handbook");
        a.accept("bettacraft.configuration.technicalDetails", "Technical details in the handbook");
        a.accept("bettacraft.configuration.technicalDetails.tooltip", "Show the config key behind the name of every option the handbook mentions (off: only the name, as in this config screen; the settings page always lists every key)");
        a.accept("block.bettacraft.food_bench", "Food Bench");
        a.accept("message.bettacraft.food_bench.status", "Food bench: %s blocks, %s food devices on and beside it, %s free places");
        a.accept("gui.bettacraft.aquarist.task.food", "Food");
        a.accept("gui.bettacraft.aquarist.task.food.tooltip", "Breeds live food at the food benches near his workplace: harvests the culture jars, larva tubs and hatcheries on and beside the bench into his chests; at higher levels he also refills them, works the food makers beside the bench and sets up new jars and tubs");
        a.accept("gui.bettacraft.aquarist.task.food.level1", "Level 1: Harvest");
        a.accept("gui.bettacraft.aquarist.task.food.level2", "Level 2: Harvest, refill, food makers");
        a.accept("gui.bettacraft.aquarist.task.food.level3", "Level 3: Also sets up new jars and tubs on the bench");
        a.accept("message.bettacraft.aquarist.complaint.no_bags", "There are no empty fish bags or buckets in my chests to move the young in.");
        a.accept("log.bettacraft.aquarist.complaint.no_bags", "%s: There are no empty fish bags or buckets in my chests to move the young in.");
        a.accept("message.bettacraft.aquarist.complaint.no_food_supplies", "The food bench needs refilling, but my chests have no organic matter, cysts, water buckets or salt water bottles.");
        a.accept("log.bettacraft.aquarist.complaint.no_food_supplies", "%s: The food bench needs refilling, but my chests have nothing for it.");
        a.accept("message.bettacraft.aquarist.complaint.unreachable_bench_from", "I can't get to the food bench at %s (no way from %s).");
        a.accept("advancements.bettacraft.aquarist_food.title", "Kitchen Help");
        a.accept("advancements.bettacraft.aquarist_food.description", "Let your aquarist breed live food at a food bench");
        a.accept("quest.bettacraft.aquarist_food.title", "Kitchen Help");
        a.accept("quest.bettacraft.aquarist_food.desc", "Put a food bench within eight blocks of your aquarist's workplace (benches side by side make one table) and put culture jars, a larva tub or a hatchery on it, a food maker beside it. With his task Food he harvests them into his chests; on level 2 he refills them from his chests and works the food maker, on level 3 he sets up new jars and tubs himself.");
        a.accept("message.bettacraft.culture.larvae_bottle", "%s bottles of larvae ready: take them with a glass bottle in hand (or put bottles into the tub)");
    }
}
