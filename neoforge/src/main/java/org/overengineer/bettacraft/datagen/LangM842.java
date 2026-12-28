package org.overengineer.bettacraft.datagen;

import java.util.function.BiConsumer;

/**
 * M84.2 English texts: salt in its bottle or bucket, food of any protein, plain water in swamps and seas, the water canister, the
 * aquarist's top-up, food messages, food range, yeast and green water, filter mulm, doors. German in {@code de_de.json}.
 */
final class LangM842 {
    private LangM842() {}

    static void addAll(BiConsumer<String, String> a) {
        a.accept("item.bettacraft.salt_bottle", "Bottle of Salt");
        a.accept("item.bettacraft.salt_bucket", "Bucket of Salt");
        a.accept("tooltip.bettacraft.salt_bottle", "Counts as one salt in recipes; the bottle comes back. Crafted alone: one sea salt and the bottle");
        a.accept("tooltip.bettacraft.salt_bucket", "Crafted alone: four sea salt, the bucket stays in the grid");
        a.accept("info.bettacraft.salt_bottle", "The salt of a salt water bottle boiled in any furnace stays in its bottle.\nIt counts as salt in every recipe that takes salt, and the bottle comes back. Crafted on its own it gives one sea salt and the empty bottle.");
        a.accept("info.bettacraft.salt_bucket", "The salt of a bucket of sea water boiled in any furnace stays in its bucket.\nCrafted on its own it gives four sea salt; the empty bucket stays in the crafting grid.");
            a.accept("item.bettacraft.water_canister", "Water Canister");
        a.accept("tooltip.bettacraft.water_canister.content", "%s: %s / %s mB");
        a.accept("tooltip.bettacraft.water_canister.empty", "Empty (holds %s mB)");
        a.accept("tooltip.bettacraft.water_canister.use", "Right-click water: fill a bucket's worth (plain water; sneak in a swamp or at sea: swamp or salt water). Right-click a tank: pour it in");
        a.accept("info.bettacraft.water_canister", "Holds two buckets of water. Right-click water to fill a bucket's worth: plain water everywhere, also in a swamp and at sea; sneak there for swamp water or salt water. One kind of water at a time.\nRight-click a tank to pour a bucket's worth in, or another block to place it as water.\nStainless steel and plastic (dried kelp blocks while no mod has plastic).");
        a.accept("message.bettacraft.water_canister.filled", "%s: %s / %s mB");
        a.accept("message.bettacraft.water_canister.full", "The canister is full");
        a.accept("message.bettacraft.water_canister.other_water", "The canister holds %s: empty it first");
        a.accept("gui.bettacraft.water_kind.plain", "Plain water");
        a.accept("gui.bettacraft.water_kind.swamp", "Swamp water");
        a.accept("gui.bettacraft.water_kind.salt", "Salt water");
        a.accept("message.bettacraft.water.plain_in_swamp", "Plain water. Sneak to fill swamp water");
        a.accept("message.bettacraft.water.plain_at_sea", "Plain water. Sneak to fill salt water");
        a.accept("message.bettacraft.water.plain_bucket_at_sea", "Plain water. Sneak to fill sea water");
        a.accept("message.bettacraft.aquarist.complaint.no_food_chest", "In my chest at %s there is no food for the tanks at all.");
        a.accept("message.bettacraft.aquarist.complaint.food_unsuited", "Nothing in my chest suits the animals of %s. %s.");
        a.accept("log.bettacraft.aquarist.complaint.food_unsuited", "%s: nothing in the chest suits the animals of this tank");
        a.accept("message.bettacraft.aquarist.complaint.no_food_for", "There is no food for %s in my chest. %s.");
        a.accept("log.bettacraft.aquarist.complaint.no_food_chest", "%s: there is no food in the chest");
        a.accept("message.bettacraft.aquarist.complaint.food_making_hint", " I make what I can myself; the bench says what I lack.");
        a.accept("message.bettacraft.aquarist.wants.kind", "%s %s want %s");
        a.accept("message.bettacraft.aquarist.wants.more", "; and %s more kinds");
        a.accept("message.bettacraft.aquarist.wants.unknown", "food I do not know");
        a.accept("message.bettacraft.aquarist.wants.too_big", " (too big for them: %s)");
        a.accept("message.bettacraft.aquarist.complaint.no_water_single", "The only water near my workplace is a single water block at %s: I do not use it up. I need endless water (a pool of at least 2 x 2 blocks) within %s blocks.");
        a.accept("log.bettacraft.aquarist.complaint.no_water_single", "%s: only a single water block near the workplace (endless water needed)");
        a.accept("log.bettacraft.aquarist.topped_up", "%1$s topped the water up: %3$s mB");
        a.accept("log.bettacraft.aquarist.topped_up_bottles", "%s topped the water up: %s bottles (%s mB)");
        a.accept("log.bettacraft.aquarist.filter_mulm", "%s washed the filter out: %s mulm");
        a.accept("log.bettacraft.aquarist.vacuum_tubifex", "%s found tubifex in the gravel vacuum");
        a.accept("gui.bettacraft.water.target", "Water target: %s mB (%s %%, %s)");
        a.accept("gui.bettacraft.water.target.auto", "automatic");
        a.accept("gui.bettacraft.water.target.menu", "set here");
        a.accept("gui.bettacraft.water.target.mark", "last filled level");
        a.accept("gui.bettacraft.water.target.sensor", "level sensor");
        a.accept("gui.bettacraft.water.target_set", "Use level now");
        a.accept("gui.bettacraft.water.target_set.tooltip", "The aquarist tops the water up to this level. Sets the level now as the target (rounded up to whole bottles). Automatic: full, a paludarium up to its water part, or the level last filled by hand or pipes");
        a.accept("gui.bettacraft.water.target_auto", "Automatic");
        a.accept("gui.bettacraft.water.target_auto.tooltip", "The target was set here: back to automatic (full, a paludarium up to its water part, or the level last filled by hand or pipes)");
        a.accept("log.bettacraft.water_target.set", "%s set the water target to %s mB");
        a.accept("log.bettacraft.water_target.auto", "%s set the water target to automatic");
        a.accept("message.bettacraft.aquarist.complaint.unreachable_device_from", "I can't get to the food device at %s (no way from %s).");
        a.accept("message.bettacraft.net.daphnia", "Daphnia in the net: into one of your empty bottles");
        a.accept("message.bettacraft.net.tubifex", "Tubifex from the mud in the net");
        a.accept("bettacraft.configuration.freshBottleDaphniaChance", "Daphnia in plain fresh water");
        a.accept("bettacraft.configuration.freshBottleDaphniaChance.tooltip", "M84.2: chance that a bottle of plain water from a river, a pond or a lake brings up a few daphnia (features.liveFood.wildStarters)");
        a.accept("bettacraft.configuration.netDaphniaChance", "Daphnia in the net");
        a.accept("bettacraft.configuration.netDaphniaChance.tooltip", "M84.2: chance that a catch of the net at still fresh water brings daphnia into an empty bottle of the player (features.liveFood.wildStarters)");
        a.accept("bettacraft.configuration.netTubifexChance", "Tubifex in the net");
        a.accept("bettacraft.configuration.netTubifexChance.tooltip", "M84.2: chance that a catch of the net over mud or clay brings tubifex (features.liveFood.wildStarters)");
        a.accept("bettacraft.configuration.foodRange", "Range of the food devices");
        a.accept("bettacraft.configuration.foodRange.tooltip", "M84.2: blocks around his workplace, also up and down, in which an aquarist uses food benches, larva tubs, food makers, daphnia barrels, tubifex dishes, composters, furnaces and water");
    }
}
