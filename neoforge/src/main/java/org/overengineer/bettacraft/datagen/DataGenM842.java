package org.overengineer.bettacraft.datagen;

import javax.annotation.Nullable;
import net.minecraft.advancements.Advancement;
import net.minecraft.advancements.AdvancementHolder;
import net.minecraft.data.recipes.RecipeCategory;
import net.minecraft.data.recipes.RecipeOutput;
import net.minecraft.data.recipes.ShapelessRecipeBuilder;
import net.minecraft.data.recipes.SimpleCookingRecipeBuilder;
import net.minecraft.resources.Identifier;
import java.util.function.Function;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.ShapelessRecipe;
import org.overengineer.bettacraft.datagen.model.ItemModelProvider;
import net.neoforged.neoforge.common.conditions.ICondition;
import org.overengineer.bettacraft.BettaCraft;
import org.overengineer.bettacraft.food.ContainerFillRecipe;
import org.overengineer.bettacraft.registry.ModItems;
import org.overengineer.bettacraft.registry.ModTags;

/**
 * M84.2: the salt boiled out of salt water stays in its bottle or bucket (F14), the sea water recipe without a second bucket (F18),
 * food of any protein instead of raw fish (F1, F2), the plant trimmings in the food chain (point 6), green water of plain water (F11)
 * and more tubifex food (F12).
 */
final class DataGenM842 {
    private DataGenM842() {}

    /** Turns the shapeless recipe of the builder into {@link ContainerFillRecipe} (the result carries an ingredient's container). */
    static RecipeOutput filled(RecipeOutput parent) {
        return new RecipeOutput() {
            @Override
            public void accept(net.minecraft.resources.ResourceKey<Recipe<?>> id, Recipe<?> recipe, @Nullable AdvancementHolder advancement, ICondition... conditions) {
                // the ingredients straight from the recipe: its placement info would look into the tags, which datagen cannot
                ShapelessRecipe sr = (ShapelessRecipe) recipe;
                java.util.List<Ingredient> ings;
                try {
                    java.lang.reflect.Field f = ShapelessRecipe.class.getDeclaredField("ingredients");
                    f.setAccessible(true);
                    @SuppressWarnings("unchecked") java.util.List<Ingredient> l = (java.util.List<Ingredient>) f.get(sr);
                    ings = l;
                } catch (ReflectiveOperationException e) {
                    throw new IllegalStateException(e);
                }
                parent.accept(id, new ContainerFillRecipe(sr, ings), advancement, conditions);
            }

            @Override
            public Advancement.Builder advancement() {
                return parent.advancement();
            }

            @Override
            public <S> net.minecraft.core.HolderGetter<S> lookup(net.minecraft.resources.ResourceKey<? extends net.minecraft.core.Registry<? extends S>> key) {
                return parent.lookup(key);
            }

            @Deprecated
            @Override
            public <S> java.util.stream.Stream<net.minecraft.core.Holder.Reference<S>> listContextElements(
                    net.minecraft.resources.ResourceKey<? extends net.minecraft.core.Registry<? extends S>> key) {
                return parent.listContextElements(key);
            }
        };
    }

    /** F20 d: the placed water canister: a steel-capped plastic can with a handle and a spout (front: north). */
    static void blockStates(net.neoforged.neoforge.client.model.generators.BlockStateProvider p) {
        var m = p.models().getBuilder("placed_water_canister").texture("side", p.modLoc("block/water_canister_side"))
                .texture("top", p.modLoc("block/water_canister_top")).texture("particle", p.modLoc("block/water_canister_side")).renderType("cutout");
        m.element().from(4, 0, 5).to(12, 11, 11).allFaces((d, f) -> f.texture(d.getAxis().isVertical() ? "#top" : "#side")).end();
        m.element().from(6, 11, 7).to(10, 12, 9).allFaces((d, f) -> f.texture("#top")).end();
        m.element().from(5, 12, 7.5F).to(11, 14, 8.5F).allFaces((d, f) -> f.texture("#top")).end();
        m.element().from(9.5F, 11, 5.5F).to(11, 13.5F, 7).allFaces((d, f) -> f.texture("#top")).end();
        p.getVariantBuilder(org.overengineer.bettacraft.registry.ModBlocks.PLACED_CANISTER.get()).forAllStates(s -> net.neoforged.neoforge.client.model.generators.ConfiguredModel.builder()
                .modelFile(m).rotationY(((int) s.getValue(org.overengineer.bettacraft.containers.PlacedCanisterBlock.FACING).toYRot() + 180) % 360).build());
    }

    static void itemModels(ItemModelProvider p) {
        p.basicItem(ModItems.SALT_BOTTLE.get());
        p.basicItem(ModItems.SALT_BUCKET.get());
        p.basicItem(ModItems.WATER_CANISTER.get());
    }

    /** F2: seafood of other mods (all optional; ids read in the jars of ATM10AA or of the mods on Modrinth). */
    static final java.util.List<Identifier> SEAFOOD = java.util.List.of(Compat.rl("crabbersdelight", "raw_clam_meat"),
            Compat.rl("crabbersdelight", "shrimp"), Compat.rl("crabbersdelight", "crab"), Compat.rl("crabbersdelight", "raw_squid_tentacles"),
            Compat.rl(Compat.NATURALIST, "crab_meat"), Compat.rl(Compat.NATURALIST, "clam_meat"), Compat.rl("ecologics", "crab_meat"),
            Compat.rl("sushigocrafting", "shrimp"), Compat.rl("alexscaves", "mussel"), Compat.rl(Compat.FISH_EGGS, "squid_eggs"));
    /** F2: more worms and bait fish of other mods. */
    static final java.util.List<Identifier> MORE_WORMS = java.util.List.of(Compat.rl("crabbersdelight", "worm"), Compat.rl(Compat.AQUACULTURE, "leech"));
    static final java.util.List<Identifier> MORE_FISH = java.util.List.of(Compat.rl(Compat.FINTASTIC, "raw_fish"), Compat.rl(Compat.AQUACULTURE, "minnow"));
    /** F1: live food of other mods for the live part of the pellets. */
    static final java.util.List<Identifier> LIVE_PROTEIN = java.util.List.of(Compat.rl(Compat.FINTASTIC, "copepod"), Compat.rl(Compat.FINTASTIC, "daphnia"),
            Compat.rl(Compat.FINTASTIC, "artemia"), Compat.rl(Compat.BFT, "raw_minishrimp"));

    private static TagKey<Item> c(String path) {
        return TagKey.create(net.minecraft.core.registries.Registries.ITEM, Identifier.fromNamespaceAndPath("c", path));
    }

    static void itemTags(Function<TagKey<Item>, ObjTags.Appender<Item>> tag) {
        // F1, F2: the protein of the dry food
        var seafood = tag.apply(ModTags.SEAFOOD).addOptionalTag(TagKey.create(net.minecraft.core.registries.Registries.ITEM, Identifier.fromNamespaceAndPath("crabbersdelight", "raw_seafood")));
        for (var f : SEAFOOD) seafood.add(net.minecraft.tags.TagEntry.optionalElement(f));
        for (var f : MORE_WORMS) tag.apply(ModTags.WORMS).add(net.minecraft.tags.TagEntry.optionalElement(f));
        var fish = tag.apply(ModTags.PELLET_FISH).addOptionalTag(c("raw_fishes"));
        for (var f : MORE_FISH) fish.add(net.minecraft.tags.TagEntry.optionalElement(f));
        tag.apply(ModTags.INSECTS).add(ModItems.MOSQUITO_LARVAE.get(), ModItems.CRICKETS.get(), ModItems.FRUIT_FLIES.get());
        tag.apply(ModTags.FOOD_PROTEIN).addTag(ModTags.PELLET_FISH).addTag(ModTags.SEAFOOD).addTag(ModTags.WORMS).addTag(ModTags.INSECTS)
                .add(ModItems.TUBIFEX.get(), ModItems.DAPHNIA.get(), ModItems.ARTEMIA_NAUPLII.get(), Items.EGG);
        var live = tag.apply(ModTags.LIVE_PROTEIN).add(ModItems.MOSQUITO_LARVAE.get(), ModItems.TUBIFEX.get(), ModItems.CRICKETS.get(),
                ModItems.FRUIT_FLIES.get(), ModItems.DAPHNIA.get(), ModItems.ARTEMIA_NAUPLII.get()).addTag(ModTags.WORMS);
        for (var f : LIVE_PROTEIN) live.add(net.minecraft.tags.TagEntry.optionalElement(f));
        tag.apply(ModTags.GRANULE_PROTEIN).addTag(ModTags.FOOD_PROTEIN);
        // point 6: the plant trimmings (aquarium plants, floating plants, Chaetomorpha)
        var floating = tag.apply(ModTags.FLOATING_PLANT_ITEMS);
        for (var f : ModItems.FLOATING_PLANTS.values()) floating.add(f.get());
        tag.apply(ModTags.PLANT_TRIMMINGS).addTag(ModTags.AQUATIC_PLANT_ITEMS).addTag(ModTags.FLOATING_PLANT_ITEMS).add(ModItems.CHAETOMORPHA.get());
        tag.apply(ModTags.LARVA_TUB_FOOD).addTag(ModTags.PLANT_TRIMMINGS); // F8 a
        // F8 b, F12 a: decaying plants, wheat and leftover dry food feed the tubifex
        tag.apply(ModTags.TUBIFEX_FOOD).addTag(ModTags.PLANT_TRIMMINGS).add(Items.WHEAT, ModItems.BETTA_PELLETS.get(), ModItems.FISH_FLAKES.get(),
                ModItems.ALGAE_WAFER.get(), ModItems.SHRIMP_FOOD.get());
        tag.apply(ModTags.TURTLE_GREENS).addTag(ModTags.FLOATING_PLANT_ITEMS); // F8 f
    }

    static void recipes(RecipeOutput out, net.minecraft.advancements.triggers.Criterion<?> hasBottle) {
        // F20 c: the water canister fills bottles and takes their water in a crafting grid
        net.minecraft.data.recipes.SpecialRecipeBuilder.special(org.overengineer.bettacraft.containers.CanisterBottleRecipe::new)
                .save(out, BettaCraft.id("canister_bottles").toString());
        // F8 c: plant trimmings start a hay infusion and an infusoria culture
        ShapelessRecipeBuilder.shapeless(RecipeCompat.items(), RecipeCategory.FOOD, ModItems.HAY_INFUSION.get())
                .requires(DataGenM841.waterBottle()).requires(ModTags.PLANT_TRIMMINGS)
                .unlockedBy("has_bottle", hasBottle).save(out, RecipeCompat.key(BettaCraft.id("hay_infusion_plants")));
        ShapelessRecipeBuilder.shapeless(RecipeCompat.items(), RecipeCategory.FOOD, ModItems.INFUSORIA_CULTURE.get())
                .requires(ModItems.SWAMP_WATER_BOTTLE.get()).requires(ModTags.PLANT_TRIMMINGS)
                .unlockedBy("has_bottle", hasBottle).save(out, RecipeCompat.key(BettaCraft.id("infusoria_culture_plants")));
        // F11 a: green water of plain water and bone meal (it ripens 1.5 times as long as one of swamp water)
        var green = org.overengineer.bettacraft.crafting.RecipeCompat.withDefault(new net.minecraft.world.item.ItemStackTemplate(ModItems.GREEN_WATER_CULTURE.get()),
                org.overengineer.bettacraft.registry.ModDataComponents.CULTURE_SLOWNESS.get(), 1.5F);
        out.accept(RecipeCompat.key(BettaCraft.id("green_water_culture_plain")), new ShapelessRecipe(new Recipe.CommonInfo(true),
                new net.minecraft.world.item.crafting.CraftingRecipe.CraftingBookInfo(net.minecraft.world.item.crafting.CraftingBookCategory.MISC, ""), green,
                java.util.List.of(DataGenM841.waterBottle(), Ingredient.of(Items.BONE_MEAL))), null);
        // F4 (note of the user): the water canister of stainless steel and plastic (dried kelp while no mod has plastic, as the fish bag)
        net.neoforged.neoforge.common.conditions.ICondition noPlastic = new net.neoforged.neoforge.common.conditions.TagEmptyCondition(ModTags.PLASTIC_SHEETS);
        net.minecraft.data.recipes.ShapedRecipeBuilder.shaped(RecipeCompat.items(), RecipeCategory.TOOLS, ModItems.WATER_CANISTER.get())
                .pattern(" S ").pattern("P P").pattern("SPS").define('S', ModItems.STAINLESS_STEEL_INGOT.get()).define('P', ModTags.PLASTIC_SHEETS)
                .unlockedBy("has_steel", net.minecraft.advancements.triggers.InventoryChangeTrigger.TriggerInstance.hasItems(ModItems.STAINLESS_STEEL_INGOT.get()))
                .save(out.withConditions(new net.neoforged.neoforge.common.conditions.NotCondition(noPlastic)), RecipeCompat.key(BettaCraft.id("water_canister")));
        net.minecraft.data.recipes.ShapedRecipeBuilder.shaped(RecipeCompat.items(), RecipeCategory.TOOLS, ModItems.WATER_CANISTER.get())
                .pattern(" S ").pattern("K K").pattern("SKS").define('S', ModItems.STAINLESS_STEEL_INGOT.get()).define('K', Items.DRIED_KELP_BLOCK)
                .unlockedBy("has_steel", net.minecraft.advancements.triggers.InventoryChangeTrigger.TriggerInstance.hasItems(ModItems.STAINLESS_STEEL_INGOT.get()))
                .save(out.withConditions(noPlastic), RecipeCompat.key(BettaCraft.id("water_canister_kelp")));
        // F14: boiled in any furnace the salt stays in its container (no furnace loses or drops one)
        SimpleCookingRecipeBuilder.smelting(Ingredient.of(ModItems.SALT_WATER_BOTTLE.get()), RecipeCategory.MISC, net.minecraft.world.item.crafting.CookingBookCategory.MISC, ModItems.SALT_BOTTLE.get(), 0.1F, 200)
                .unlockedBy("has_bottle", hasBottle).save(out, RecipeCompat.key(BettaCraft.id("salt_bottle")));
        SimpleCookingRecipeBuilder.smelting(Ingredient.of(ModItems.SEA_WATER_BUCKET.get()), RecipeCategory.MISC, net.minecraft.world.item.crafting.CookingBookCategory.MISC, ModItems.SALT_BUCKET.get(), 0.1F, 200)
                .unlockedBy("has_bottle", hasBottle).save(out, RecipeCompat.key(BettaCraft.id("salt_bucket")));
        // the container stays in the grid (its crafting remainder)
        ShapelessRecipeBuilder.shapeless(RecipeCompat.items(), RecipeCategory.MISC, ModItems.SEA_SALT.get(), 4).requires(ModItems.SALT_BUCKET.get())
                .unlockedBy("has_bottle", hasBottle).save(out, RecipeCompat.key(BettaCraft.id("sea_salt_from_salt_bucket")));
        ShapelessRecipeBuilder.shapeless(RecipeCompat.items(), RecipeCategory.MISC, ModItems.SEA_SALT.get(), 1).requires(ModItems.SALT_BOTTLE.get())
                .unlockedBy("has_bottle", hasBottle).save(out, RecipeCompat.key(BettaCraft.id("sea_salt_from_salt_bottle")));
    }
}
