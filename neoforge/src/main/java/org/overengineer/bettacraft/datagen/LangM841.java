package org.overengineer.bettacraft.datagen;

import java.util.function.BiConsumer;

/** M84.1 English texts: the hay infusion, the food making of the aquarist, his plant chest and food stock. German in {@code de_de.json}. */
final class LangM841 {
    private LangM841() {}

    static void addAll(BiConsumer<String, String> a) {
        a.accept("item.bettacraft.hay_infusion", "Hay Infusion");
        a.accept("info.bettacraft.hay_infusion", "Infusoria without a swamp: a water bottle with wheat, a hay bale or leaves. Turns into a bottle of infusoria after one and a half in-game days, in your inventory, a chest, on the ground or as a culture jar on a block.");
        a.accept("gui.bettacraft.aquarist.task.food.level3", "Level 3: Also sets up new jars and tubs and makes the food himself");
        a.accept("gui.bettacraft.aquarist.task.food.tooltip", "Breeds live food at the food benches near his workplace: harvests the culture jars, larva tubs and hatcheries on and beside the bench into his chests; level 2 also refills them and works the food makers beside the bench; level 3 also sets up new jars and tubs and makes every food his tanks need from the raw materials in his chests (water, bottles, salt, kelp, wheat, fuel ...), with furnaces within 16 blocks");
        a.accept("message.bettacraft.aquarist.complaint.food_missing", "I can't make all the food the tanks need. %s.");
        a.accept("message.bettacraft.aquarist.complaint.unreachable_furnace_from", "I can't get to the furnace at %s (no way from %s).");
        a.accept("gui.bettacraft.aquarist.food_missing", "Food making lacks something for: %s (point here)");
        a.accept("gui.bettacraft.aquarist.food_no_making", "Food level %s: he makes no food himself (level 3 does).");
        a.accept("gui.bettacraft.aquarist.food_missing.salt", "salt (sea salt or the salt of another mod)");
        a.accept("gui.bettacraft.aquarist.food_missing.bottles", "empty glass bottles in his chest");
        a.accept("gui.bettacraft.aquarist.food_missing.buckets", "empty buckets in his chest");
        a.accept("gui.bettacraft.aquarist.food_missing.water", "no water within %s blocks of his workplace or the bench");
        a.accept("gui.bettacraft.aquarist.food_missing.water_swamp_bottle", "swamp water (only water in a swamp gives it)");
        a.accept("gui.bettacraft.aquarist.food_missing.water_salt_bottle", "salt water (water in the sea gives it)");
        a.accept("gui.bettacraft.aquarist.food_missing.water_water_bucket", "endless water near the bench for buckets (a pool of at least 2×2 blocks)");
        a.accept("gui.bettacraft.aquarist.food_missing.water_sea_bucket", "sea water for buckets (endless water in the sea)");
        a.accept("gui.bettacraft.aquarist.food_missing.fuel", "fuel in his chest (coal, charcoal, wood ...)");
        a.accept("gui.bettacraft.aquarist.food_missing.furnace", "an empty furnace or smoker within 16 blocks of his workplace");
        a.accept("gui.bettacraft.aquarist.food_missing.place", "room on the food bench for culture jars (a bench block with air above it)");
        a.accept("gui.bettacraft.aquarist.food_missing.item", "an ingredient");
        a.accept("gui.bettacraft.aquarist.food_stock", "Food stock: %s each");
        a.accept("gui.bettacraft.aquarist.food_stock.tooltip", "How many of each food his tanks need he keeps in his chests (level 3 of the task Food). Click: more, shift-click: less (4 to 64).");
        a.accept("gui.bettacraft.aquarist.plant_chest_assigned", "Plant chest: %s");
        a.accept("gui.bettacraft.aquarist.plant_chest_none", "Plant chest: none (plants go into his chest)");
        a.accept("gui.bettacraft.aquarist.plant_chest_off", "Plant chest: switched off");
        a.accept("gui.bettacraft.aquarist.assign.plant_chest.tooltip", "Then right-click the chest or barrel for the plants he trims and thins out (within %s blocks of his breeding basin).");
        a.accept("gui.bettacraft.aquarist.auto.plant_chest.tooltip", "No plant chest: the plants go into his chest again.");
        a.accept("message.bettacraft.aquarist.assign_plant_chest", "Right-click the chest for his plants (within %s blocks of his breeding basin).");
        a.accept("message.bettacraft.aquarist.assigned_plant_chest", "The plants he trims go into this chest.");
        a.accept("message.bettacraft.food_bench.aquarist_off", "%s works here, but his task Food is off.");
        a.accept("message.bettacraft.food_bench.aquarist_level", "%s works here on level %s of his task Food: he harvests and refills, but makes no food himself (level 3 does).");
        a.accept("message.bettacraft.food_bench.aquarist_ok", "%s works here and keeps %s of each food his tanks need.");
        a.accept("message.bettacraft.food_bench.aquarist_missing", "%s works here; for the food his tanks need he lacks:");
        a.accept("quest.bettacraft.aquarist_food.desc", "Put a food bench within eight blocks of your aquarist's workplace (benches side by side make one table) and put culture jars, a larva tub or a hatchery on it, a food maker beside it. With his task Food he harvests them into his chests; on level 2 he refills them and works the food maker; on level 3 (the default) he sets up new jars and tubs and makes every food his tanks need himself from the raw materials in his chests: bottles, wheat, kelp, salt, cysts and fuel, water near the bench and a furnace within 16 blocks.");
        a.accept("gui.bettacraft.aquarist.food_missing.light", "light (daylight or a lamp at the barrel)");
        a.accept("gui.bettacraft.aquarist.food_missing.water_water_bottle", "plain water (the water near the bench gives swamp or salt water here)");
        a.accept("gui.bettacraft.aquarist.food_missing.entry", "%s: %s");
        a.accept("gui.bettacraft.aquarist.food_missing.or", "%s or %s");
        a.accept("gui.bettacraft.aquarist.food_missing.any_more", "%s, %s or a similar item");
        a.accept("gui.bettacraft.aquarist.food_missing.and_more", "(and %s more)");
        a.accept("gui.bettacraft.aquarist.food_missing_title", "What his food making lacks, per food:");
        a.accept("gui.bettacraft.aquarist.food_missing.starter", "a starter (%s)");
        a.accept("gui.bettacraft.aquarist.food_missing.grown", "%s (grows from: %s)");
    }
}
