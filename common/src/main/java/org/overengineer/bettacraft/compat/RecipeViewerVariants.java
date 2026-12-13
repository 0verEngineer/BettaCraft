package org.overengineer.bettacraft.compat;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import javax.annotation.Nullable;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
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
 * had no recipe in JEI, REI or EMI. M80: all three show one crafting recipe per material (each planks, stone, glass) and hide
 * the recipe itself; the wooden cabinet shows the slab of its own wood (found through the world's recipes like the stone
 * cabinet's, {@link CabinetStones#slabFor}; a wood without a slab recipe shows any wooden slab). Only the display: the real
 * recipe still takes any wooden slab with any planks. Shared by the three plugins.
 */
public final class RecipeViewerVariants {
    /** The cabinet's planks / stones and the tank's glass in the 3x3 grid (pattern {@code SSS/PCP/PPP}, {@code GGG/GIG/III}). */
    private static final int[] CABINET_MATERIAL = {3, 5, 6, 7, 8}, CABINET_SLABS = {0, 1, 2}, TANK_GLASS = {0, 1, 2, 3, 5};

    private RecipeViewerVariants() {}

    /** One variant: the stack of each material slot (grid index 0..8) and the result. */
    public record Variant(Map<Integer, ItemStack> slots, ItemStack output, ResourceLocation material) {}

    /**
     * The grid of a recipe of ours with material variants: {@code base} has the items of every slot (the recipe's own
     * ingredients, for the slots no variant sets), {@code variants} at least one entry. Null for every other recipe.
     */
    public record Layout(List<Ingredient> ingredients, List<List<ItemStack>> base, List<Variant> variants) {
        /** The stacks a viewer shows in slot {@code i} of variant {@code v}. */
        public List<ItemStack> slot(Variant v, int i) {
            ItemStack s = v.slots().get(i);
            return s != null ? List.of(s) : base.get(i);
        }

        /** M80: the nine ingredients of variant {@code v}: its own stacks, the recipe's ingredient in the other slots. */
        public net.minecraft.core.NonNullList<Ingredient> grid(Variant v) {
            net.minecraft.core.NonNullList<Ingredient> out = net.minecraft.core.NonNullList.withSize(9, Ingredient.EMPTY);
            for (int i = 0; i < 9; i++) {
                ItemStack s = v.slots().get(i);
                out.set(i, s != null ? Ingredient.of(s) : ingredients.get(i));
            }
            return out;
        }
    }

    /**
     * M80: the recipe of each variant as a plain shaped crafting recipe (JEI shows those in its crafting category, its
     * transfer fills the grid with them; the real recipe crafts them). Ids {@code <recipe>/<material namespace>/<material path>}
     * under the {@code bettacraft} namespace of the recipe viewer ({@code jei/...}).
     */
    public static List<net.minecraft.world.item.crafting.RecipeHolder<net.minecraft.world.item.crafting.CraftingRecipe>> displayRecipes(
            RecipeManager recipes, @Nullable HolderLookup.Provider registries) {
        List<net.minecraft.world.item.crafting.RecipeHolder<net.minecraft.world.item.crafting.CraftingRecipe>> out = new ArrayList<>();
        for (var h : recipes.getAllRecipesFor(net.minecraft.world.item.crafting.RecipeType.CRAFTING)) {
            Layout layout = layout(h.value(), recipes, registries);
            if (layout == null) continue;
            for (Variant v : layout.variants()) {
                var pattern = new net.minecraft.world.item.crafting.ShapedRecipePattern(3, 3, layout.grid(v), java.util.Optional.empty());
                var recipe = new net.minecraft.world.item.crafting.ShapedRecipe(h.value().getGroup(), h.value().category(), pattern, v.output());
                out.add(new net.minecraft.world.item.crafting.RecipeHolder<>(displayId(h.id(), v), recipe));
            }
        }
        return out;
    }

    /** M80: the id of a variant's display recipe. */
    public static ResourceLocation displayId(ResourceLocation recipe, Variant v) {
        return ResourceLocation.fromNamespaceAndPath(recipe.getNamespace(),
                "viewer/" + recipe.getPath() + "/" + v.material().getNamespace() + "/" + v.material().getPath());
    }

    /** Whether the recipe is one of ours with variants (the plugins replace its plain entry). */
    public static boolean hasVariants(Recipe<?> recipe) {
        return recipe instanceof CabinetRecipe || recipe instanceof StoneCabinetRecipe || recipe instanceof TankRecipe;
    }

    @Nullable
    public static Layout layout(Recipe<?> recipe, @Nullable RecipeManager recipes, @Nullable HolderLookup.Provider registries) {
        if (!hasVariants(recipe)) return null;
        var ing = recipe.getIngredients();
        if (ing.size() != 9) return null;
        List<List<ItemStack>> base = new ArrayList<>();
        for (Ingredient in : ing) base.add(List.of(in.getItems()));
        List<Ingredient> ingredients = List.copyOf(ing);
        List<Variant> variants = new ArrayList<>();
        if (recipe instanceof StoneCabinetRecipe) {
            List<CabinetStones.Pair> pairs = recipes == null || registries == null ? CabinetStones.VANILLA : CabinetStones.all(recipes, registries);
            if (pairs.isEmpty()) pairs = CabinetStones.VANILLA;
            for (CabinetStones.Pair p : pairs) {
                if (!(p.stone() instanceof BlockItem bi)) continue;
                ResourceLocation id = BuiltInRegistries.BLOCK.getKey(bi.getBlock());
                Map<Integer, ItemStack> slots = new LinkedHashMap<>();
                for (int i : CABINET_SLABS) slots.put(i, new ItemStack(p.slab()));
                for (int i : CABINET_MATERIAL) slots.put(i, new ItemStack(p.stone()));
                variants.add(new Variant(slots, CabinetBlockItem.setWood(new ItemStack(ModItems.CABINET.get()), id), id));
            }
        } else if (recipe instanceof CabinetRecipe) {
            Ingredient slabs = ing.get(CABINET_SLABS[0]);
            for (Item planks : blockItems(ing.get(CABINET_MATERIAL[0]))) {
                ResourceLocation id = BuiltInRegistries.BLOCK.getKey(((BlockItem) planks).getBlock());
                Map<Integer, ItemStack> slots = new LinkedHashMap<>();
                // M80: the slab of this wood (that the recipe takes); none: the recipe's own slab slots (any wooden slab)
                Item slab = recipes == null ? null : CabinetStones.slabFor(recipes, registries, planks);
                if (slab != null && slabs.test(new ItemStack(slab))) for (int i : CABINET_SLABS) slots.put(i, new ItemStack(slab));
                for (int i : CABINET_MATERIAL) slots.put(i, new ItemStack(planks));
                variants.add(new Variant(slots, CabinetBlockItem.setWood(new ItemStack(ModItems.CABINET.get()), id), id));
            }
        } else {
            int count = recipe.getResultItem(registries).getCount();
            for (Item glass : blockItems(ing.get(TANK_GLASS[0]))) {
                ResourceLocation id = BuiltInRegistries.BLOCK.getKey(((BlockItem) glass).getBlock());
                Map<Integer, ItemStack> slots = new LinkedHashMap<>();
                for (int i : TANK_GLASS) slots.put(i, new ItemStack(glass));
                variants.add(new Variant(slots, TankBlockItem.of(ModItems.TANK.get(), id, TankStyle.TEXTURED, Math.max(1, count)), id));
            }
        }
        return variants.isEmpty() ? null : new Layout(ingredients, base, variants);
    }

    /** The block items of an ingredient, vanilla first, then by id, each once. */
    private static List<Item> blockItems(Ingredient in) {
        List<Item> out = new ArrayList<>();
        for (ItemStack s : in.getItems()) if (s.getItem() instanceof BlockItem && !out.contains(s.getItem())) out.add(s.getItem());
        out.sort(Comparator.comparing((Item i) -> !BuiltInRegistries.ITEM.getKey(i).getNamespace().equals("minecraft"))
                .thenComparing(i -> BuiltInRegistries.ITEM.getKey(i).toString()));
        return out;
    }
}
