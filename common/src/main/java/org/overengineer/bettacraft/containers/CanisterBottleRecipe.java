package org.overengineer.bettacraft.containers;

import net.minecraft.core.NonNullList;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.CustomRecipe;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.level.Level;
import org.overengineer.bettacraft.config.Feature;
import org.overengineer.bettacraft.config.Features;
import org.overengineer.bettacraft.registry.ModItems;
import org.overengineer.bettacraft.registry.ModRecipes;

/**
 * M84.2 (F20 c): the water canister and glass bottles in a crafting grid ({@code bettacraft:canister_bottles}).
 * <ul>
 * <li>A canister and 1 to 8 empty bottles: each bottle is filled with the canister's water (250 mB each, as far as it holds); the
 * result is one of the filled bottles, the others stay filled in their slots and the canister stays in its slot with less water.</li>
 * <li>A canister and 1 to 8 bottles of one water (the canister's kind, or any kind when it is empty): they are poured into it if all
 * of them fit; the result is the canister, the empty bottles stay in their slots.</li>
 * </ul>
 * No bottle and no canister is made or lost: every remainder is set here, none comes from the items themselves.
 */
public class CanisterBottleRecipe extends CustomRecipe {
    public static final int BOTTLE_MB = 250;

    public static final CanisterBottleRecipe INSTANCE = new CanisterBottleRecipe();
    /** 26.x: a recipe serializer is a record of its two codecs (this recipe has no fields). */
    public static final RecipeSerializer<CanisterBottleRecipe> SERIALIZER = new RecipeSerializer<>(com.mojang.serialization.MapCodec.unit(INSTANCE),
            net.minecraft.network.codec.StreamCodec.unit(INSTANCE));

    public CanisterBottleRecipe() {
    }

    /** What the grid holds: the canister's slot, the bottles' slots, whether they are empty, the water of the filled ones. */
    record Grid(int canister, int[] bottles, boolean empty, WaterFill.Kind kind) {}

    static Grid read(CraftingInput input) {
        int canister = -1;
        int[] bottles = new int[input.size()];
        int n = 0;
        Boolean empty = null;
        WaterFill.Kind kind = null;
        for (int i = 0; i < input.size(); i++) {
            ItemStack s = input.getItem(i);
            if (s.isEmpty()) continue;
            if (s.is(ModItems.WATER_CANISTER.get())) {
                if (canister >= 0 || s.getCount() != 1) return null;
                canister = i;
                continue;
            }
            boolean isEmpty = s.is(Items.GLASS_BOTTLE);
            WaterFill.Kind k = isEmpty ? null : WaterFill.bottleKind(s);
            if (!isEmpty && k == null) return null;
            if (empty != null && empty != isEmpty) return null;
            if (k != null && kind != null && k != kind) return null;
            empty = isEmpty;
            if (k != null) kind = k;
            bottles[n++] = i;
        }
        if (canister < 0 || n == 0) return null;
        int[] b = new int[n];
        System.arraycopy(bottles, 0, b, 0, n);
        return new Grid(canister, b, empty, kind);
    }

    /** The grid as a crafting that works (enough water, room for the poured water, one kind), or null. */
    static Grid valid(CraftingInput input) {
        if (!Features.enabled(Feature.CANISTER_BOTTLES)) return null;
        Grid g = read(input);
        if (g == null) return null;
        ItemStack can = input.getItem(g.canister());
        int have = WaterCanisterItem.water(can), n = g.bottles().length;
        if (g.empty()) return have >= n * BOTTLE_MB ? g : null;
        if (have > 0 && WaterCanisterItem.kind(can) != g.kind()) return null;
        return have + n * BOTTLE_MB <= WaterCanisterItem.CAPACITY ? g : null;
    }

    @Override
    public boolean matches(CraftingInput input, Level level) {
        return valid(input) != null;
    }

    @Override
    public ItemStack assemble(CraftingInput input) {
        Grid g = valid(input);
        if (g == null) return ItemStack.EMPTY;
        ItemStack can = input.getItem(g.canister());
        if (g.empty()) return WaterFill.bottle(WaterCanisterItem.kind(can));
        ItemStack out = can.copyWithCount(1);
        WaterCanisterItem.set(out, WaterCanisterItem.water(can) + g.bottles().length * BOTTLE_MB, g.kind());
        return out;
    }

    @Override
    public NonNullList<ItemStack> getRemainingItems(CraftingInput input) {
        NonNullList<ItemStack> rest = NonNullList.withSize(input.size(), ItemStack.EMPTY);
        Grid g = valid(input);
        if (g == null) return rest;
        ItemStack can = input.getItem(g.canister());
        int n = g.bottles().length;
        if (g.empty()) {
            // the result is one filled bottle; the others stay filled, the canister stays with less water
            WaterFill.Kind kind = WaterCanisterItem.kind(can);
            for (int i = 1; i < n; i++) rest.set(g.bottles()[i], WaterFill.bottle(kind));
            ItemStack left = can.copyWithCount(1);
            WaterCanisterItem.set(left, WaterCanisterItem.water(can) - n * BOTTLE_MB, kind);
            rest.set(g.canister(), left);
        } else {
            // the result is the canister; every bottle stays empty in its slot
            for (int i : g.bottles()) rest.set(i, new ItemStack(Items.GLASS_BOTTLE));
        }
        return rest;
    }

    @Override
    public RecipeSerializer<? extends CustomRecipe> getSerializer() {
        return ModRecipes.CANISTER_BOTTLES.get();
    }
}
