package org.overengineer.bettacraft.compat;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import javax.annotation.Nullable;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeManager;
import org.overengineer.bettacraft.equipment.CabinetBlockItem;
import org.overengineer.bettacraft.equipment.CabinetRecipe;
import org.overengineer.bettacraft.equipment.CabinetStones;
import org.overengineer.bettacraft.equipment.StoneCabinetRecipe;
import org.overengineer.bettacraft.registry.ModItems;
import org.overengineer.bettacraft.tank.TankBlockItem;
import org.overengineer.bettacraft.tank.TankRecipe;
import org.overengineer.bettacraft.tank.TankStyle;

/**
 * M79.6: the variants of our crafting recipes whose result depends on the material (the wooden cabinet: its planks, the stone
 * cabinet: its stone and slab, the tank: its glass). The recipe JSON has one result only (an oak cabinet, a stone brick cabinet,
 * a plain glass tank); since M79.5 the recipe viewers tell the variants apart ({@link RecipeViewerSubtypes}), so a cherry cabinet
 * had no recipe in JEI, REI or EMI. JEI shows each recipe once with the material and the result cycling together (a focus
 * link); REI and EMI get one recipe per variant. Shared by the three plugins.
 */
public final class RecipeViewerVariants {
    /** The cabinet's planks / stones and the tank's glass in the 3x3 grid (pattern {@code SSS/PCP/PPP}, {@code GGG/GIG/III}). */
    private static final int[] CABINET_MATERIAL = {3, 5, 6, 7, 8}, CABINET_SLABS = {0, 1, 2}, TANK_GLASS = {0, 1, 2, 3, 5};

    private RecipeViewerVariants() {}

    /** One variant: the stack of each material slot (grid index 0..8) and the result. */
    public record Variant(Map<Integer, ItemStack> slots, ItemStack output, Identifier material) {}

    /**
     * The grid of a recipe of ours with material variants: {@code base} has the items of every slot (the recipe's own
     * ingredients, for the slots no variant sets), {@code variants} at least one entry. Null for every other recipe.
     */
    public record Layout(List<List<ItemStack>> base, List<Variant> variants) {
        /** The stacks a viewer shows in slot {@code i} of variant {@code v}. */
        public List<ItemStack> slot(Variant v, int i) {
            ItemStack s = v.slots().get(i);
            return s != null ? List.of(s) : base.get(i);
        }

        /** Whether some variant sets slot {@code i} (JEI links those slots with the result). */
        public boolean linked(int i) {
            return variants.getFirst().slots().containsKey(i);
        }
    }

    /** Whether the recipe is one of ours with variants (the plugins replace its plain entry). */
    public static boolean hasVariants(Recipe<?> recipe) {
        return recipe instanceof CabinetRecipe || recipe instanceof StoneCabinetRecipe || recipe instanceof TankRecipe;
    }

    @Nullable
    public static Layout layout(Recipe<?> recipe, @Nullable RecipeManager recipes, @Nullable HolderLookup.Provider registries) {
        if (!hasVariants(recipe)) return null;
        if (!(recipe instanceof net.minecraft.world.item.crafting.ShapedRecipe shaped)) return null;
        var ing = shaped.getIngredients();
        if (ing.size() != 9) return null;
        List<List<ItemStack>> base = new ArrayList<>();
        for (java.util.Optional<Ingredient> in : ing) base.add(org.overengineer.bettacraft.crafting.RecipeCompat.stacks(in));
        List<Variant> variants = new ArrayList<>();
        if (recipe instanceof StoneCabinetRecipe) {
            // 1.21.11: a client has no recipes; the stones came with our recipe sync (crafting.RecipeSync)
            List<CabinetStones.Pair> pairs = recipes != null && registries != null ? CabinetStones.all(recipes, registries)
                    : org.overengineer.bettacraft.crafting.RecipeSync.client().stones();
            if (pairs.isEmpty()) pairs = CabinetStones.VANILLA;
            for (CabinetStones.Pair p : pairs) {
                if (!(p.stone() instanceof BlockItem bi)) continue;
                Identifier id = BuiltInRegistries.BLOCK.getKey(bi.getBlock());
                Map<Integer, ItemStack> slots = new LinkedHashMap<>();
                for (int i : CABINET_SLABS) slots.put(i, new ItemStack(p.slab()));
                for (int i : CABINET_MATERIAL) slots.put(i, new ItemStack(p.stone()));
                variants.add(new Variant(slots, CabinetBlockItem.setWood(new ItemStack(ModItems.CABINET.get()), id), id));
            }
        } else if (recipe instanceof CabinetRecipe) {
            for (Item planks : blockItems(ing.get(CABINET_MATERIAL[0]))) {
                Identifier id = BuiltInRegistries.BLOCK.getKey(((BlockItem) planks).getBlock());
                Map<Integer, ItemStack> slots = new LinkedHashMap<>();
                for (int i : CABINET_MATERIAL) slots.put(i, new ItemStack(planks));
                variants.add(new Variant(slots, CabinetBlockItem.setWood(new ItemStack(ModItems.CABINET.get()), id), id));
            }
        } else {
            int count = resultCount(shaped);
            for (Item glass : blockItems(ing.get(TANK_GLASS[0]))) {
                Identifier id = BuiltInRegistries.BLOCK.getKey(((BlockItem) glass).getBlock());
                Map<Integer, ItemStack> slots = new LinkedHashMap<>();
                for (int i : TANK_GLASS) slots.put(i, new ItemStack(glass));
                variants.add(new Variant(slots, TankBlockItem.of(ModItems.TANK.get(), id, TankStyle.TEXTURED, Math.max(1, count)), id));
            }
        }
        return variants.isEmpty() ? null : new Layout(base, variants);
    }

    /** The count of the recipe's result (1.21.11: from its display; the result field is not public). */
    private static int resultCount(net.minecraft.world.item.crafting.ShapedRecipe recipe) {
        for (var d : recipe.display()) {
            if (d.result() instanceof net.minecraft.world.item.crafting.display.SlotDisplay.ItemStackSlotDisplay s) return s.stack().getCount();
        }
        return 1;
    }

    /** The block items of an ingredient, vanilla first, then by id, each once. */
    private static List<Item> blockItems(java.util.Optional<Ingredient> in) {
        List<Item> out = new ArrayList<>();
        for (ItemStack s : org.overengineer.bettacraft.crafting.RecipeCompat.stacks(in)) if (s.getItem() instanceof BlockItem && !out.contains(s.getItem())) out.add(s.getItem());
        out.sort(Comparator.comparing((Item i) -> !BuiltInRegistries.ITEM.getKey(i).getNamespace().equals("minecraft"))
                .thenComparing(i -> BuiltInRegistries.ITEM.getKey(i).toString()));
        return out;
    }
}
