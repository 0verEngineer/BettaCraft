package org.overengineer.bettacraft.client;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.item.ItemStack;
import org.overengineer.bettacraft.compat.RecipeViewerSubtypes;
import org.slf4j.Logger;

/**
 * M80 (dev, both loaders since M84.2): the REI and EMI side of the recipe part of {@code DevClientSmokeM80} (called by reflection): the cabinet or
 * tank of one material has exactly one crafting recipe, with the slab of its own wood or stone; and the recipe page of it opened
 * for the screenshot. Each viewer in a class of its own. {@code check} returns the failures.
 */
final class RecipeViewerM80Checks {
    private RecipeViewerM80Checks() {}

    static int check(String viewer, ItemStack out, String slab, Logger log) {
        return viewer.equals("rei") ? Rei.check(out, slab, log) : Emi.check(out, slab, log);
    }

    static int open(String viewer, ItemStack out, String slab, Logger log) {
        if (viewer.equals("rei")) Rei.open(out);
        else Emi.open(out);
        return 0;
    }

    private static int verdict(Logger log, String viewer, ItemStack out, int recipes, List<String> slabs, String slab) {
        String key = RecipeViewerSubtypes.key(out);
        if (recipes != 1) {
            log.error("[smoketest] M80 FAIL: {} shows {} crafting recipes for {} [{}] (want 1)", viewer, recipes, out, key);
            return 1;
        }
        if (slab != null && !(slabs.size() == 1 && slabs.getFirst().equals(slab))) {
            log.error("[smoketest] M80 FAIL: {}'s recipe of {} [{}] shows the slab {} (want {})", viewer, out, key, slabs, slab);
            return 1;
        }
        log.info("[smoketest] M80 {} ok: {} [{}] has one recipe, slab {}", viewer, out.getHoverName().getString(), key, slabs);
        return 0;
    }

    private static final class Rei {
        static int check(ItemStack out, String slab, Logger log) {
            var registry = me.shedaniel.rei.api.client.registry.display.DisplayRegistry.getInstance();
            var entry = me.shedaniel.rei.api.common.util.EntryStacks.of(out);
            int n = 0;
            List<String> slabs = new ArrayList<>();
            for (var list : registry.getAll().values()) {
                for (var d : list) {
                    if (!registry.isDisplayVisible(d)) continue;
                    if (d.getOutputEntries().stream().noneMatch(o -> me.shedaniel.rei.api.common.util.EntryIngredients.testFuzzy(o, entry))) continue;
                    n++;
                    slabs.clear();
                    for (var e : d.getInputEntries().getFirst()) {
                        if (e.getValue() instanceof ItemStack s) slabs.add(BuiltInRegistries.ITEM.getKey(s.getItem()).toString());
                    }
                }
            }
            return verdict(log, "REI", out, n, slabs, slab);
        }

        static void open(ItemStack out) {
            me.shedaniel.rei.api.client.view.ViewSearchBuilder.builder().addRecipesFor(me.shedaniel.rei.api.common.util.EntryStacks.of(out)).open();
        }
    }

    private static final class Emi {
        static int check(ItemStack out, String slab, Logger log) {
            var recipes = dev.emi.emi.api.EmiApi.getRecipeManager().getRecipesByOutput(dev.emi.emi.api.stack.EmiStack.of(out)).stream()
                    .filter(r -> r.getCategory() == dev.emi.emi.api.recipe.VanillaEmiRecipeCategories.CRAFTING).toList();
            List<String> slabs = new ArrayList<>();
            if (!recipes.isEmpty()) {
                for (var s : recipes.getFirst().getInputs().getFirst().getEmiStacks()) slabs.add(BuiltInRegistries.ITEM.getKey(s.getItemStack().getItem()).toString());
            }
            return verdict(log, "EMI", out, recipes.size(), slabs, slab);
        }

        static void open(ItemStack out) {
            dev.emi.emi.api.EmiApi.displayRecipes(dev.emi.emi.api.stack.EmiStack.of(out));
        }
    }
}
