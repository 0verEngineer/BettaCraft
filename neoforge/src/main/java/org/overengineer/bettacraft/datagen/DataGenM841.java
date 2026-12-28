package org.overengineer.bettacraft.datagen;

import java.util.List;
import net.minecraft.core.component.DataComponents;
import net.minecraft.data.recipes.RecipeCategory;
import net.minecraft.data.recipes.RecipeOutput;
import net.minecraft.data.recipes.ShapelessRecipeBuilder;
import net.minecraft.data.recipes.SimpleCookingRecipeBuilder;
import net.minecraft.resources.Identifier;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.item.alchemy.Potions;
import net.minecraft.world.item.crafting.Ingredient;
import net.neoforged.neoforge.common.crafting.DataComponentIngredient;
import org.overengineer.bettacraft.BettaCraft;
import org.overengineer.bettacraft.registry.ModItems;
import org.overengineer.bettacraft.registry.ModTags;

/**
 * M84.1 (F2, F3): infusoria and salt water without a swamp or an ocean: the hay infusion (a water bottle with hay, wheat or leaves),
 * the salt water bottle of a water bottle and any salt ({@code #bettacraft:salt}: our sea salt and the salt of other mods), sea salt
 * smelted from calcite or a dripstone block.
 */
final class DataGenM841 {
    private DataGenM841() {}

    /** Salt of other mods (optional tag entries; checked in the mods of ATM10AA). */
    static final List<Identifier> SALT_TAGS = List.of(Identifier.fromNamespaceAndPath("c", "dusts/salt"),
            Identifier.fromNamespaceAndPath("c", "salt"));
    static final List<Identifier> SALT_ITEMS = List.of(Compat.rl("herbsandharvest", "salt"), Compat.rl("refurbished_furniture", "sea_salt"),
            Compat.rl("petrochem", "salt_dust"));

    /** A bottle of plain water (the potion item with the water potion). */
    static Ingredient waterBottle() {
        return DataComponentIngredient.of(false, DataComponents.POTION_CONTENTS, new PotionContents(Potions.WATER), Items.POTION);
    }

    static void recipes(RecipeOutput out, net.minecraft.advancements.triggers.Criterion<?> hasBottle) {
        ShapelessRecipeBuilder.shapeless(RecipeCompat.items(), RecipeCategory.FOOD, ModItems.HAY_INFUSION.get())
                .requires(waterBottle()).requires(Ingredient.of(Items.WHEAT, Items.HAY_BLOCK))
                .unlockedBy("has_bottle", hasBottle).save(out, RecipeCompat.key(BettaCraft.id("hay_infusion")));
        ShapelessRecipeBuilder.shapeless(RecipeCompat.items(), RecipeCategory.FOOD, ModItems.HAY_INFUSION.get())
                .requires(waterBottle()).requires(ItemTags.LEAVES)
                .unlockedBy("has_bottle", hasBottle).save(out, RecipeCompat.key(BettaCraft.id("hay_infusion_leaves")));
        ShapelessRecipeBuilder.shapeless(RecipeCompat.items(), RecipeCategory.MISC, ModItems.SALT_WATER_BOTTLE.get())
                .requires(waterBottle()).requires(ModTags.SALT)
                .unlockedBy("has_bottle", hasBottle).save(out, RecipeCompat.key(BettaCraft.id("salt_water_bottle")));
        SimpleCookingRecipeBuilder.smelting(Ingredient.of(Items.CALCITE), RecipeCategory.MISC, net.minecraft.world.item.crafting.CookingBookCategory.MISC, ModItems.SEA_SALT.get(), 0.1F, 200)
                .unlockedBy("has_bottle", hasBottle).save(out, RecipeCompat.key(BettaCraft.id("sea_salt_from_calcite")));
        SimpleCookingRecipeBuilder.smelting(Ingredient.of(Items.DRIPSTONE_BLOCK), RecipeCategory.MISC, net.minecraft.world.item.crafting.CookingBookCategory.MISC, ModItems.SEA_SALT.get(), 0.1F, 200)
                .unlockedBy("has_bottle", hasBottle).save(out, RecipeCompat.key(BettaCraft.id("sea_salt_from_dripstone")));
        // M84.1 (point 9, F12 a): boiling sea water: 4 sea salt from a bucket, 1 from a bottle (the empty container comes back:
        // FurnaceContainers); furnaces only, the smoker is for food
        seaSalt(out, "sea_salt_from_sea_water_bucket", Ingredient.of(ModItems.SEA_WATER_BUCKET.get()), 4, hasBottle);
        seaSalt(out, "sea_salt_from_salt_water_bottle", Ingredient.of(ModItems.SALT_WATER_BOTTLE.get()), 1, hasBottle);
    }

    /** A furnace recipe with a stack of sea salt as its result (the builder makes only one). */
    private static void seaSalt(RecipeOutput out, String id, Ingredient in, int count, net.minecraft.advancements.triggers.Criterion<?> has) {
        SimpleCookingRecipeBuilder.smelting(in, RecipeCategory.MISC, net.minecraft.world.item.crafting.CookingBookCategory.MISC,
                new net.minecraft.world.item.ItemStackTemplate(ModItems.SEA_SALT.get(), count), 0.1F, 200)
                .unlockedBy("has_bottle", has).save(out, RecipeCompat.key(BettaCraft.id(id)));
    }
}
