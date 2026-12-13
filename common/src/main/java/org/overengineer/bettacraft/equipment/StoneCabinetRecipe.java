package org.overengineer.bettacraft.equipment;

import org.overengineer.bettacraft.config.Features;
import org.overengineer.bettacraft.config.Feature;
import com.mojang.serialization.MapCodec;
import javax.annotation.Nullable;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingBookCategory;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.RecipeManager;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.ShapedRecipe;
import net.minecraft.world.item.crafting.ShapedRecipePattern;
import net.minecraft.world.level.Level;
import org.overengineer.bettacraft.platform.Tags;
import org.overengineer.bettacraft.config.CommonConfig;
import org.overengineer.bettacraft.registry.ModRecipes;

/**
 * M21.7: cabinet of stone, {@code SSS / PCP / PPP} (P = five identical stone blocks, S = three slabs of the same stone,
 * C = wooden chest). Which blocks count as stone and which slab belongs to them is decided live by {@link CabinetStones}
 * (tags and the game's own slab recipes), so stones of every mod work. The ingredient lists in the JSON (vanilla stones
 * and their slabs in the same order) are only for JEI, the recipe book and the handbook. The result remembers the stone
 * in {@code bettacraft:wood}, like the planks of a wooden cabinet. Off with {@code features.equipment.stoneCabinets}.
 */
public class StoneCabinetRecipe extends ShapedRecipe {
    public StoneCabinetRecipe(String group, CraftingBookCategory category, ShapedRecipePattern pattern, ItemStack result, boolean showNotification) {
        super(group, category, pattern, result, showNotification);
    }

    /** The shown result is a cabinet of stone bricks (JEI without the extension, recipe book, handbook); {@link #assemble} sets the real stone. */
    public static StoneCabinetRecipe of(ShapedRecipe base) {
        ItemStack shown = base.assemble(net.minecraft.world.item.crafting.CraftingInput.EMPTY, null);
        if (!shown.has(org.overengineer.bettacraft.registry.ModDataComponents.WOOD.get())) {
            CabinetBlockItem.setWood(shown, net.minecraft.resources.Identifier.withDefaultNamespace("stone_bricks"));
        }
        return new StoneCabinetRecipe(base.group(), base.category(), base.pattern, shown, base.showNotification());
    }

    /**
     * M79.6: works in every crafting grid (crafting table, crafter, backpack and storage crafting upgrades, crafting terminals,
     * mechanical crafters): only the grid's items and the recipes are read; a mod that asks without a level gets the recipes
     * the slab table was last built from.
     */
    @Override
    public boolean matches(CraftingInput input, @Nullable Level level) {
        RecipeManager recipes = level instanceof net.minecraft.server.level.ServerLevel sl ? sl.recipeAccess() : CabinetStones.lastRecipes();
        return recipes != null && findStone(input, recipes, level != null ? level.registryAccess() : null) != null;
    }

    @Override
    public ItemStack assemble(CraftingInput input, HolderLookup.Provider registries) {
        ItemStack result = super.assemble(input, registries);
        Item stone = input.width() == 3 && input.height() == 3 ? input.getItem(0, 2).getItem() : null;
        if (stone instanceof BlockItem bi) CabinetBlockItem.setWood(result, BuiltInRegistries.BLOCK.getKey(bi.getBlock()));
        return result;
    }

    /** The stone of a matching grid (five identical stones, three of their own slabs, a chest), or null. */
    @Nullable
    public static Item findStone(CraftingInput input, RecipeManager recipes, @Nullable HolderLookup.Provider registries) {
        if (!Features.enabled(Feature.STONE_CABINETS) || input.width() != 3 || input.height() != 3) return null;
        Item stone = null, slab = null;
        for (int y = 0; y < 3; y++) {
            for (int x = 0; x < 3; x++) {
                ItemStack s = input.getItem(x, y);
                if (s.isEmpty()) return null;
                if (y == 0) {
                    if (slab == null) slab = s.getItem();
                    else if (slab != s.getItem()) return null;
                } else if (y == 1 && x == 1) {
                    if (!s.is(Tags.Items.CHESTS_WOODEN)) return null;
                } else {
                    if (stone == null) {
                        if (!CabinetStones.isStone(s)) return null;
                        stone = s.getItem();
                    } else if (stone != s.getItem()) return null;
                }
            }
        }
        return slab == CabinetStones.slabFor(recipes, registries, stone) ? stone : null;
    }

    @Override
    public RecipeSerializer<StoneCabinetRecipe> getSerializer() {
        return ModRecipes.STONE_CABINET.get();
    }

    public static class Serializer implements RecipeSerializer<StoneCabinetRecipe> {
        private static final MapCodec<StoneCabinetRecipe> CODEC = ShapedRecipe.Serializer.CODEC.xmap(StoneCabinetRecipe::of, r -> r);
        private static final StreamCodec<RegistryFriendlyByteBuf, StoneCabinetRecipe> STREAM_CODEC =
                ShapedRecipe.Serializer.STREAM_CODEC.map(StoneCabinetRecipe::of, r -> r);

        @Override
        public MapCodec<StoneCabinetRecipe> codec() {
            return CODEC;
        }

        @Override
        public StreamCodec<RegistryFriendlyByteBuf, StoneCabinetRecipe> streamCodec() {
            return STREAM_CODEC;
        }
    }
}
