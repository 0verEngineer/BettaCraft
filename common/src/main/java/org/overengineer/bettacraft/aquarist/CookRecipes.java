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
 * is a culture, a salt water bottle or food, M85 (F19 e) the Minecraft crafting recipes of their ingredients (never a recipe of another
 * mod), and the furnace and smoker recipes.
 */
public final class CookRecipes {
    private CookRecipes() {}

    /** A crafting recipe: its ingredients (one item each), its result. */
    public record Craft(ResourceLocation id, List<Ingredient> ingredients, ItemStack result) {}

    /** A furnace ({@code smoker = false}) or smoker recipe: one item in, its result out after {@code ticks}. */
    public record Cook(ResourceLocation id, Ingredient input, ItemStack result, int ticks, boolean smoker) {}

    private static final java.util.Map<Object, Object[]> CACHE = new java.util.WeakHashMap<>();

    /**
     * The crafting recipes of Bettacraft whose result {@code wanted} takes, and (M85, F19 e) every crafting recipe of Minecraft whose result
     * one of them could need: an ingredient of those recipes, of the food maker recipes or of a furnace recipe that makes food or such
     * an ingredient, again down to the raw materials (sugar of sugar cane, bone meal of bones, bottles of glass, bowls of planks).
     * Recipes of other mods never. Two Minecraft recipes that undo each other (a storage block and its items) are left out.
     */
    public static List<Craft> crafts(ServerLevel level, java.util.function.Predicate<ItemStack> wanted) {
        var rm = level.getRecipeManager();
        Object marker = rm.getRecipes();
        boolean vanillaOn = org.overengineer.bettacraft.config.Features.enabled(org.overengineer.bettacraft.config.Feature.AQUARIST_VANILLA_RECIPES);
        synchronized (CACHE) {
            Object[] k = CACHE.get(rm);
            if (k != null && k[0] == marker && k[1] == (Object) wanted.getClass() && k[3] == (Object) vanillaOn) {
                @SuppressWarnings("unchecked") List<Craft> l = (List<Craft>) k[2];
                return l;
            }
        }
        List<Craft> out = new ArrayList<>();
        List<Craft> vanilla = new ArrayList<>();
        for (RecipeHolder<CraftingRecipe> h : rm.getAllRecipesFor(RecipeType.CRAFTING)) {
            String ns = h.id().getNamespace();
            boolean ours = ns.equals(org.overengineer.bettacraft.BettaCraft.MOD_ID);
            if (!ours && !ns.equals("minecraft")) continue;
            ItemStack result = h.value().getResultItem(level.registryAccess());
            if (result.isEmpty() || ours && !wanted.test(result)) continue;
            List<Ingredient> ings = new ArrayList<>();
            for (Ingredient i : h.value().getIngredients()) if (!i.isEmpty()) ings.add(i);
            if (ings.isEmpty()) continue;
            (ours ? out : vanilla).add(new Craft(h.id(), ings, result.copy()));
        }
        out.sort(java.util.Comparator.comparing(c -> c.id().toString()));
        if (vanillaOn) out.addAll(vanillaFor(level, out, vanilla));
        synchronized (CACHE) {
            CACHE.put(rm, new Object[]{marker, wanted.getClass(), out, vanillaOn});
        }
        return out;
    }

    /** M85 (F19 e): the Minecraft recipes of {@code vanilla} that make something {@code ours}, the food makers or the furnaces could need. */
    static List<Craft> vanillaFor(ServerLevel level, List<Craft> ours, List<Craft> vanilla) {
        java.util.Set<Item> need = new java.util.HashSet<>();
        for (Craft c : ours) for (Ingredient i : c.ingredients()) addItems(need, i);
        for (var h : org.overengineer.bettacraft.food.FoodMakerBlockEntity.recipes(level.getRecipeManager()))
            for (var si : h.value().ingredients()) addItems(need, si.ingredient());
        List<Cook> cooks = cooks(level);
        List<Craft> picked = new ArrayList<>();
        java.util.Set<Craft> left = new java.util.LinkedHashSet<>(vanilla);
        boolean changed = true;
        while (changed) {
            changed = false;
            for (Cook c : cooks) {
                if ((need.contains(c.result().getItem()) || AquaristWork.isTankFood(c.result())) && addItems(need, c.input())) changed = true;
            }
            for (java.util.Iterator<Craft> it = left.iterator(); it.hasNext(); ) {
                Craft c = it.next();
                if (!need.contains(c.result().getItem())) continue;
                it.remove();
                picked.add(c);
                for (Ingredient i : c.ingredients()) addItems(need, i);
                changed = true;
            }
        }
        // a storage block and its items (bone block and bone meal, hay bale and wheat): neither way, they only undo each other
        List<Craft> out = new ArrayList<>();
        for (Craft r : picked) {
            boolean undone = false;
            for (Craft r2 : vanilla) {
                if (r2 == r) continue;
                boolean intoIngredient = false;
                for (Ingredient i : r.ingredients()) if (i.test(r2.result())) intoIngredient = true;
                if (!intoIngredient) continue;
                boolean ofResult = true;
                for (Ingredient i : r2.ingredients()) if (!i.test(r.result())) ofResult = false;
                if (ofResult) undone = true;
            }
            if (!undone) out.add(r);
        }
        out.sort(java.util.Comparator.comparing(c -> c.id().toString()));
        return out;
    }

    private static boolean addItems(java.util.Set<Item> into, Ingredient i) {
        boolean added = false;
        for (ItemStack s : i.getItems()) added |= into.add(s.getItem());
        return added;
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
    public static List<ItemStack> candidates(Ingredient i) {
        List<ItemStack> out = new ArrayList<>();
        for (ItemStack s : i.getItems()) out.add(s.copyWithCount(1));
        return out;
    }

    static String id(Item item) {
        return BuiltInRegistries.ITEM.getKey(item).toString();
    }
}
