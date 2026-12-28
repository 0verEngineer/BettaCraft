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
    // kept here for the codecs: the recipe's own fields are private, and its placement info looks into tags not bound while
    // recipes load
    private final net.minecraft.world.item.crafting.Recipe.CommonInfo commonInfo;
    private final net.minecraft.world.item.crafting.CraftingRecipe.CraftingBookInfo bookInfo;
    private final net.minecraft.world.item.ItemStackTemplate template;
    private final java.util.List<net.minecraft.world.item.crafting.Ingredient> ingredients;

    public ContainerFillRecipe(net.minecraft.world.item.crafting.Recipe.CommonInfo commonInfo,
            net.minecraft.world.item.crafting.CraftingRecipe.CraftingBookInfo bookInfo, net.minecraft.world.item.ItemStackTemplate template,
            java.util.List<net.minecraft.world.item.crafting.Ingredient> ingredients) {
        super(commonInfo, bookInfo, template, ingredients);
        this.commonInfo = commonInfo;
        this.bookInfo = bookInfo;
        this.template = template;
        this.ingredients = java.util.List.copyOf(ingredients);
    }

    /** For the data generator: the base recipe of the builder and its ingredients. */
    public ContainerFillRecipe(ShapelessRecipe base, java.util.List<net.minecraft.world.item.crafting.Ingredient> ingredients) {
        this(new net.minecraft.world.item.crafting.Recipe.CommonInfo(base.showNotification()),
                new net.minecraft.world.item.crafting.CraftingRecipe.CraftingBookInfo(base.category(), base.group()),
                org.overengineer.bettacraft.crafting.RecipeCompat.resultTemplate(base), ingredients);
    }

    @Override
    public NonNullList<ItemStack> getRemainingItems(CraftingInput input) {
        NonNullList<ItemStack> rest = super.getRemainingItems(input);
        ItemStack result = template.create(); // not made earlier: the item components are not bound while recipes load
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

    // the fields of the game's shapeless recipe (same JSON)
    private static final MapCodec<ContainerFillRecipe> CODEC = com.mojang.serialization.codecs.RecordCodecBuilder.mapCodec(i -> i.group(
            net.minecraft.world.item.crafting.Recipe.CommonInfo.MAP_CODEC.forGetter(r -> r.commonInfo),
            net.minecraft.world.item.crafting.CraftingRecipe.CraftingBookInfo.MAP_CODEC.forGetter(r -> r.bookInfo),
            net.minecraft.world.item.ItemStackTemplate.CODEC.fieldOf("result").forGetter(r -> r.template),
            net.minecraft.world.item.crafting.Ingredient.CODEC.listOf(1, 9).fieldOf("ingredients").forGetter(r -> r.ingredients)
    ).apply(i, ContainerFillRecipe::new));
    private static final StreamCodec<RegistryFriendlyByteBuf, ContainerFillRecipe> STREAM_CODEC = StreamCodec.composite(
            net.minecraft.world.item.crafting.Recipe.CommonInfo.STREAM_CODEC, r -> r.commonInfo,
            net.minecraft.world.item.crafting.CraftingRecipe.CraftingBookInfo.STREAM_CODEC, r -> r.bookInfo,
            net.minecraft.world.item.ItemStackTemplate.STREAM_CODEC, r -> r.template,
            net.minecraft.world.item.crafting.Ingredient.CONTENTS_STREAM_CODEC.apply(net.minecraft.network.codec.ByteBufCodecs.list()), r -> r.ingredients,
            ContainerFillRecipe::new);

    /** M52c (26.1): a recipe serializer is a record of the two codecs. */
    public static RecipeSerializer<ContainerFillRecipe> serializer() {
        return new RecipeSerializer<>(CODEC, STREAM_CODEC);
    }
}
