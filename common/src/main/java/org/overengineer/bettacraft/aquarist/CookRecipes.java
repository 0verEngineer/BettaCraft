package org.overengineer.bettacraft.aquarist;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.AbstractCookingRecipe;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeType;

/**
 * M84.1 (point 5): the recipes the aquarist's food making ({@link AquaristCook}) knows, read from the game's recipes in a plain form
 * (the only place that touches the recipe API, which differs between Minecraft versions): crafting recipes of Bettacraft whose result
 * is a culture, a salt water bottle or food (never any other recipe), and the furnace and smoker recipes.
 */
public final class CookRecipes {
    private CookRecipes() {}

    /** A crafting recipe: its ingredients (one item each), its result. */
    public record Craft(ResourceLocation id, List<Ingredient> ingredients, ItemStack result) {}

    /** A furnace ({@code smoker = false}) or smoker recipe: one item in, its result out after {@code ticks}. */
    public record Cook(ResourceLocation id, Ingredient input, ItemStack result, int ticks, boolean smoker) {}

    static List<Craft> crafts(ServerLevel level, java.util.function.Predicate<ItemStack> wanted) {
        List<Craft> out = new ArrayList<>();
        for (RecipeHolder<CraftingRecipe> h : level.getRecipeManager().getAllRecipesFor(RecipeType.CRAFTING)) {
            if (!h.id().getNamespace().equals(org.overengineer.bettacraft.BettaCraft.MOD_ID)) continue;
            ItemStack result = h.value().getResultItem(level.registryAccess());
            if (result.isEmpty() || !wanted.test(result)) continue;
            List<Ingredient> ings = new ArrayList<>();
            for (Ingredient i : h.value().getIngredients()) if (!i.isEmpty()) ings.add(i);
            if (!ings.isEmpty()) out.add(new Craft(h.id(), ings, result.copy()));
        }
        out.sort(java.util.Comparator.comparing(c -> c.id().toString()));
        return out;
    }

    static List<Cook> cooks(ServerLevel level) {
        List<Cook> out = new ArrayList<>();
        add(out, level, level.getRecipeManager().getAllRecipesFor(RecipeType.SMELTING), false);
        add(out, level, level.getRecipeManager().getAllRecipesFor(RecipeType.SMOKING), true);
        out.sort(java.util.Comparator.comparing(c -> c.id().toString()));
        return out;
    }

    private static <T extends AbstractCookingRecipe> void add(List<Cook> out, ServerLevel level, List<RecipeHolder<T>> all, boolean smoker) {
        for (RecipeHolder<T> h : all) {
            ItemStack result = h.value().getResultItem(level.registryAccess());
            if (result.isEmpty() || h.value().getIngredients().isEmpty()) continue;
            out.add(new Cook(h.id(), h.value().getIngredients().getFirst(), result.copy(), h.value().getCookingTime(), smoker));
        }
    }

    /** The items an ingredient takes (each as a stack of one, with its components: a water bottle is a potion with water). */
    static List<ItemStack> candidates(Ingredient i) {
        List<ItemStack> out = new ArrayList<>();
        for (ItemStack s : i.getItems()) out.add(s.copyWithCount(1));
        return out;
    }

    static String id(Item item) {
        return BuiltInRegistries.ITEM.getKey(item).toString();
    }
}
