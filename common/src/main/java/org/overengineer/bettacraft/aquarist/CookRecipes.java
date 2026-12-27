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
 * is a culture, a salt water bottle or food (never any other recipe), and the furnace and smoker recipes. This branch's API: the
 * server's recipe manager, the placement info for the ingredients, the result by assembling.
 */
public final class CookRecipes {
    private CookRecipes() {}

    /** A crafting recipe: its ingredients (one item each), its result. */
    public record Craft(Identifier id, List<Ingredient> ingredients, ItemStack result) {}

    /** A furnace ({@code smoker = false}) or smoker recipe: one item in, its result out after {@code ticks}. */
    public record Cook(Identifier id, Ingredient input, ItemStack result, int ticks, boolean smoker) {}

    static List<Craft> crafts(ServerLevel level, java.util.function.Predicate<ItemStack> wanted) {
        List<Craft> out = new ArrayList<>();
        for (RecipeHolder<CraftingRecipe> h : RecipeCompat.byType(RecipeCompat.manager(level), RecipeType.CRAFTING)) {
            Identifier id = h.id().identifier();
            if (!id.getNamespace().equals(org.overengineer.bettacraft.BettaCraft.MOD_ID)) continue;
            ItemStack result;
            try {
                result = h.value().assemble(CraftingInput.EMPTY);
            } catch (RuntimeException e) {
                continue; // a special recipe that needs its input
            }
            if (result.isEmpty() || !wanted.test(result)) continue;
            List<Ingredient> ings = new ArrayList<>(h.value().placementInfo().ingredients());
            if (!ings.isEmpty()) out.add(new Craft(id, ings, result.copy()));
        }
        out.sort(java.util.Comparator.comparing(c -> c.id().toString()));
        return out;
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
    static List<ItemStack> candidates(Ingredient i) {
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
