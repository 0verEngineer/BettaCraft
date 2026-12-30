package org.overengineer.bettacraft.aquarist;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.item.alchemy.Potions;
import net.minecraft.world.item.crafting.AbstractCookingRecipe;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.item.crafting.SingleRecipeInput;
import org.overengineer.bettacraft.crafting.RecipeCompat;

/**
 * M84.1 (point 5): the recipes the aquarist's food making ({@link AquaristCook}) knows, read from the game's recipes in a plain form
 * (the only place that touches the recipe API, which differs between Minecraft versions): crafting recipes of Bettacraft whose result
 * is a culture, a salt water bottle or food, M85 (F19 e) the Minecraft crafting recipes of their ingredients (never a recipe of another
 * mod), and the furnace and smoker recipes. This branch's API: the
 * server's recipe manager, the placement info for the ingredients, the result by assembling.
 */
public final class CookRecipes {
    private CookRecipes() {}

    /** A crafting recipe: its ingredients (one item each), its result. */
    public record Craft(Identifier id, List<Ingredient> ingredients, ItemStack result) {}

    /** A furnace ({@code smoker = false}) or smoker recipe: one item in, its result out after {@code ticks}. */
    public record Cook(Identifier id, Ingredient input, ItemStack result, int ticks, boolean smoker) {}

    private static final java.util.Map<Object, Object[]> CACHE = new java.util.WeakHashMap<>();

    /**
     * The crafting recipes of Bettacraft whose result {@code wanted} takes, and (M85, F19 e) every crafting recipe of Minecraft whose result
     * one of them could need: an ingredient of those recipes, of the food maker recipes or of a furnace recipe that makes food or such
     * an ingredient, again down to the raw materials (sugar of sugar cane, bone meal of bones, bottles of glass, bowls of planks).
     * Recipes of other mods never. Two Minecraft recipes that undo each other (a storage block and its items) are left out.
     */
    /**
     * The crafting recipes of Bettacraft whose result {@code wanted} takes, and (M85, F19 e) every crafting recipe of Minecraft whose result
     * one of them could need: an ingredient of those recipes, of the food maker recipes or of a furnace recipe that makes food or such
     * an ingredient, again down to the raw materials (sugar of sugar cane, bone meal of bones, bottles of glass, bowls of planks).
     * Recipes of other mods never. Two Minecraft recipes that undo each other (a storage block and its items) are left out.
     */
    public static List<Craft> crafts(ServerLevel level, java.util.function.Predicate<ItemStack> wanted) {
        boolean vanillaOn = org.overengineer.bettacraft.config.Features.enabled(org.overengineer.bettacraft.config.Feature.AQUARIST_VANILLA_RECIPES);
        List<Craft> out = new ArrayList<>();
        List<Craft> vanilla = new ArrayList<>();
        for (RecipeHolder<CraftingRecipe> h : RecipeCompat.byType(RecipeCompat.manager(level), RecipeType.CRAFTING)) {
            Identifier id = h.id().identifier();
            boolean ours = id.getNamespace().equals(org.overengineer.bettacraft.BettaCraft.MOD_ID);
            if (!ours && !id.getNamespace().equals("minecraft")) continue;
            ItemStack result;
            try {
                result = h.value().assemble(CraftingInput.EMPTY);
            } catch (RuntimeException e) {
                continue; // a special recipe that needs its input
            }
            if (result.isEmpty() || ours && !wanted.test(result)) continue;
            List<Ingredient> ings = new ArrayList<>(h.value().placementInfo().ingredients());
            if (ings.isEmpty()) continue;
            (ours ? out : vanilla).add(new Craft(id, ings, result.copy()));
        }
        out.sort(java.util.Comparator.comparing(c -> c.id().toString()));
        if (vanillaOn) out.addAll(vanillaFor(level, out, vanilla));
        return out;
    }

    /** M85 (F19 e): the Minecraft recipes of {@code vanilla} that make something {@code ours}, the food makers or the furnaces could need. */
    static List<Craft> vanillaFor(ServerLevel level, List<Craft> ours, List<Craft> vanilla) {
        java.util.Set<Item> need = new java.util.HashSet<>();
        for (Craft c : ours) for (Ingredient i : c.ingredients()) addItems(need, i);
        for (var h : org.overengineer.bettacraft.food.FoodMakerBlockEntity.recipes(RecipeCompat.manager(level)))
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
        for (ItemStack s : RecipeCompat.stacks(i)) added |= into.add(s.getItem());
        return added;
    }

    static List<Cook> cooks(ServerLevel level) {
        List<Cook> out = new ArrayList<>();
        add(out, level, RecipeCompat.byType(RecipeCompat.manager(level), RecipeType.SMELTING), false);
        add(out, level, RecipeCompat.byType(RecipeCompat.manager(level), RecipeType.SMOKING), true);
        out.sort(java.util.Comparator.comparing(c -> c.id().toString()));
        return out;
    }

    private static <T extends AbstractCookingRecipe> void add(List<Cook> out, ServerLevel level, List<RecipeHolder<T>> all, boolean smoker) {
        for (RecipeHolder<T> h : all) {
            ItemStack result = h.value().assemble(new SingleRecipeInput(ItemStack.EMPTY));
            if (result.isEmpty()) continue;
            out.add(new Cook(h.id().identifier(), h.value().input(), result.copy(), h.value().cookingTime(), smoker));
        }
    }

    /** The items an ingredient takes (each as a stack of one; a water bottle is a potion with water). */
    public static List<ItemStack> candidates(Ingredient i) {
        List<ItemStack> out = new ArrayList<>();
        for (ItemStack s : RecipeCompat.stacks(i)) {
            ItemStack one = s.copyWithCount(1);
            if (one.is(Items.POTION) && !i.test(one)) one = PotionContents.createItemStack(Items.POTION, Potions.WATER);
            out.add(one);
        }
        return out;
    }

    /**
     * The ticks an item burns in a furnace (0: no fuel). This branch: fuel is the data component {@code cooking_fuel} whose burn time
     * is a number resolved by the furnace; estimated from the vanilla values (coal and charcoal 1600, a coal block 16000, a blaze rod
     * 2400, wood 300, sticks and saplings 100, any other fuel 200).
     */
    public static int fuelTicks(ItemStack s) {
        if (s.isEmpty() || !s.has(net.minecraft.core.component.DataComponents.COOKING_FUEL)) return 0;
        if (s.is(Items.COAL) || s.is(Items.CHARCOAL)) return 1600;
        if (s.is(Items.COAL_BLOCK)) return 16000;
        if (s.is(Items.BLAZE_ROD)) return 2400;
        if (s.is(Items.DRIED_KELP_BLOCK)) return 4000;
        if (s.is(Items.LAVA_BUCKET)) return 20000;
        if (s.is(net.minecraft.tags.ItemTags.LOGS) || s.is(net.minecraft.tags.ItemTags.PLANKS)) return 300;
        if (s.is(Items.STICK) || s.is(net.minecraft.tags.ItemTags.SAPLINGS)) return 100;
        return 200;
    }

    static String id(Item item) {
        return BuiltInRegistries.ITEM.getKey(item).toString();
    }
}
