package org.overengineer.bettacraft.food;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.NonNullList;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingBookCategory;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.ShapelessRecipe;
import org.overengineer.bettacraft.platform.Platform;
import org.overengineer.bettacraft.registry.ModRecipes;

/**
 * M84.2 (F18): a shapeless recipe whose result carries the container of one of its ingredients ({@code bettacraft:shapeless_filled}):
 * a water bucket and salt give a bucket of sea water, and the water bucket's own crafting remainder (its empty bucket) is not given
 * back as well, which made one bucket two. The rule is generic: for each result item whose crafting remainder is a container, one
 * ingredient that would leave the same container leaves nothing. Every other remainder (the bottle of a bottle of salt) stays.
 * Works in every crafting grid (crafter, mechanical crafter, storage terminals): they all ask {@link #getRemainingItems}.
 */
public class ContainerFillRecipe extends ShapelessRecipe {
    private final ItemStack result;
    /** Kept here: the recipe's own list is private, and its placement info looks into tags not bound while recipes load. */
    private final java.util.List<Ingredient> ingredients;

    public ContainerFillRecipe(String group, CraftingBookCategory category, ItemStack result, java.util.List<Ingredient> ingredients) {
        super(group, category, result, ingredients);
        this.result = result.copy();
        this.ingredients = java.util.List.copyOf(ingredients);
    }

    @Override
    public NonNullList<ItemStack> getRemainingItems(CraftingInput input) {
        NonNullList<ItemStack> rest = super.getRemainingItems(input);
        ItemStack carried = Platform.get().craftingRemainder(result);
        int left = carried.isEmpty() ? 0 : result.getCount() * carried.getCount();
        for (int i = 0; i < rest.size() && left > 0; i++) {
            ItemStack r = rest.get(i);
            if (!r.isEmpty() && ItemStack.isSameItem(r, carried)) {
                int n = Math.min(left, r.getCount());
                r.shrink(n);
                left -= n;
                if (r.isEmpty()) rest.set(i, ItemStack.EMPTY);
            }
        }
        return rest;
    }

    @Override
    @SuppressWarnings({"unchecked", "rawtypes"})
    public RecipeSerializer<ShapelessRecipe> getSerializer() {
        return (RecipeSerializer) ModRecipes.SHAPELESS_FILLED.get();
    }

    public static class Serializer implements RecipeSerializer<ContainerFillRecipe> {
        // the fields of the game's shapeless recipe (same JSON)
        private static final MapCodec<ContainerFillRecipe> CODEC = com.mojang.serialization.codecs.RecordCodecBuilder.mapCodec(i -> i.group(
                com.mojang.serialization.Codec.STRING.optionalFieldOf("group", "").forGetter(ShapelessRecipe::group),
                CraftingBookCategory.CODEC.fieldOf("category").orElse(CraftingBookCategory.MISC).forGetter(ShapelessRecipe::category),
                ItemStack.STRICT_CODEC.fieldOf("result").forGetter(r -> r.result),
                Ingredient.CODEC.listOf(1, 9).fieldOf("ingredients").forGetter(r -> r.ingredients)
        ).apply(i, ContainerFillRecipe::new));
        private static final StreamCodec<RegistryFriendlyByteBuf, ContainerFillRecipe> STREAM_CODEC = StreamCodec.composite(
                net.minecraft.network.codec.ByteBufCodecs.STRING_UTF8, ShapelessRecipe::group,
                CraftingBookCategory.STREAM_CODEC, ShapelessRecipe::category,
                ItemStack.STREAM_CODEC, r -> r.result,
                Ingredient.CONTENTS_STREAM_CODEC.apply(net.minecraft.network.codec.ByteBufCodecs.list()), r -> r.ingredients,
                ContainerFillRecipe::new);

        @Override
        public MapCodec<ContainerFillRecipe> codec() {
            return CODEC;
        }

        @Override
        public StreamCodec<RegistryFriendlyByteBuf, ContainerFillRecipe> streamCodec() {
            return STREAM_CODEC;
        }
    }
}
