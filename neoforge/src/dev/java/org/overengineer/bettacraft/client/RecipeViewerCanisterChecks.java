package org.overengineer.bettacraft.client;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import net.minecraft.client.Minecraft;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.RecipeType;
import org.overengineer.bettacraft.compat.CanisterBottleInfo;
import org.overengineer.bettacraft.registry.ModItems;

/**
 * M84.2 (dev, both loaders): the "Water Canister and Bottles" page of JEI, REI and EMI. Reads what each viewer shows through its own
 * API (the six examples: plain, swamp and salt water, filled and poured), compares the inputs and the output with the real crafting
 * recipe (crafted on the integrated server) and the line under each page with what really stays in the grid; opens the page for the
 * picture. Each viewer in a class of its own (only a loaded one is touched).
 */
final class RecipeViewerCanisterChecks {
    private RecipeViewerCanisterChecks() {}

    /** One shown example: its inputs, its output, the key of its line. */
    record Shown(List<ItemStack> inputs, ItemStack output, String note) {}

    /** Checks the page of a viewer ("jei", "rei", "emi"); returns the number of problems (each is logged). */
    static int check(String viewer, Consumer<String> log) {
        List<Shown> shown;
        try {
            shown = switch (viewer) {
                case "jei" -> Jei.shown();
                case "rei" -> Rei.shown();
                default -> Emi.shown();
            };
        } catch (RuntimeException e) {
            log.accept(viewer + ": reading the page failed: " + e);
            return 1;
        }
        if (shown == null) {
            log.accept(viewer + ": no page \"Water Canister and Bottles\"");
            return 1;
        }
        int problems = 0;
        List<CanisterBottleInfo> pages = CanisterBottleInfo.pages();
        if (shown.size() != pages.size()) {
            log.accept(viewer + ": " + shown.size() + " examples shown, " + pages.size() + " expected");
            problems++;
        }
        for (CanisterBottleInfo p : pages) {
            Shown s = shown.stream().filter(x -> same(x.inputs(), p.inputs()) && ItemStack.isSameItemSameComponents(x.output(), p.result())).findFirst().orElse(null);
            if (s == null) {
                log.accept(viewer + ": example missing: " + p.inputs() + " -> " + p.result());
                problems++;
                continue;
            }
            String real = realProblem(s);
            if (real != null) {
                log.accept(viewer + ": " + real);
                problems++;
            }
        }
        log.accept(viewer + ": " + shown.size() + " examples read, " + problems + " problems");
        return problems;
    }

    /** Opens the page of a viewer (for the picture). */
    static void open(String viewer) {
        switch (viewer) {
            case "jei" -> Jei.open();
            case "rei" -> Rei.open();
            default -> Emi.open();
        }
    }

    private static boolean same(List<ItemStack> a, List<ItemStack> b) {
        if (a.size() != b.size()) return false;
        for (int i = 0; i < a.size(); i++) if (!ItemStack.isSameItemSameComponents(a.get(i), b.get(i))) return false;
        return true;
    }

    /** What the real recipe crafts from the shown inputs and what stays in the grid, against the page; null: the same. */
    private static String realProblem(Shown s) {
        var server = Minecraft.getInstance().getSingleplayerServer();
        if (server == null) return "no integrated server to craft on";
        var level = server.overworld();
        List<ItemStack> grid = new ArrayList<>(s.inputs());
        while (grid.size() < 4) grid.add(ItemStack.EMPTY);
        CraftingInput in = CraftingInput.of(2, 2, grid);
        var r = level.getRecipeManager().getRecipeFor(RecipeType.CRAFTING, in, level);
        if (r.isEmpty()) return "no recipe crafts " + s.inputs();
        ItemStack out = r.get().value().assemble(in, level.registryAccess());
        if (!ItemStack.isSameItemSameComponents(out, s.output())) return "shown " + s.output() + ", the recipe crafts " + out + " from " + s.inputs();
        var rest = r.get().value().getRemainingItems(in);
        boolean canisterStays = rest.stream().anyMatch(x -> x.is(ModItems.WATER_CANISTER.get()));
        boolean bottleStays = rest.stream().anyMatch(x -> x.is(Items.GLASS_BOTTLE));
        String want = canisterStays ? "jei.bettacraft.canister_bottles.fill" : bottleStays ? "jei.bettacraft.canister_bottles.pour" : "?";
        return want.equals(s.note()) ? null : "the line says " + s.note() + ", the grid keeps " + rest;
    }

    private static final class Jei {
        static List<Shown> shown() {
            var rt = org.overengineer.bettacraft.compat.jei.BettaCraftJeiPlugin.runtime();
            if (rt == null) return null;
            var type = org.overengineer.bettacraft.compat.jei.CanisterJei.TYPE;
            if (rt.getRecipeManager().getRecipeCategory(type) == null) return null;
            List<Shown> out = new ArrayList<>();
            rt.getRecipeManager().createRecipeLookup(type).get().forEach(c -> out.add(new Shown(c.inputs(), c.result(), c.noteKey())));
            return out;
        }

        static void open() {
            var rt = org.overengineer.bettacraft.compat.jei.BettaCraftJeiPlugin.runtime();
            if (rt != null) rt.getRecipesGui().showTypes(List.of(org.overengineer.bettacraft.compat.jei.CanisterJei.TYPE));
        }
    }

    private static final class Rei {
        static final me.shedaniel.rei.api.common.category.CategoryIdentifier<?> ID = me.shedaniel.rei.api.common.category.CategoryIdentifier.of("bettacraft", "canister_bottles");

        static List<Shown> shown() {
            var registry = me.shedaniel.rei.api.client.registry.display.DisplayRegistry.getInstance();
            var displays = registry.get(ID);
            if (displays == null || displays.isEmpty()) return null;
            List<Shown> out = new ArrayList<>();
            for (var d : displays) {
                List<ItemStack> in = new ArrayList<>();
                for (var e : d.getInputEntries()) in.add(first(e));
                ItemStack res = d.getOutputEntries().isEmpty() ? ItemStack.EMPTY : first(d.getOutputEntries().get(0));
                out.add(new Shown(in, res, org.overengineer.bettacraft.compat.rei.BettaCraftReiPlugin.canisterNoteKey(d.getInputEntries())));
            }
            return out;
        }

        private static ItemStack first(me.shedaniel.rei.api.common.entry.EntryIngredient e) {
            for (var st : e) if (st.getValue() instanceof ItemStack s) return s;
            return ItemStack.EMPTY;
        }

        static void open() {
            me.shedaniel.rei.api.client.view.ViewSearchBuilder.builder().addCategory(ID).open();
        }
    }

    private static final class Emi {
        static dev.emi.emi.api.recipe.EmiRecipeCategory category() {
            for (var c : dev.emi.emi.api.EmiApi.getRecipeManager().getCategories())
                if (c.getId().equals(org.overengineer.bettacraft.BettaCraft.id("canister_bottles"))) return c;
            return null;
        }

        static List<Shown> shown() {
            var cat = category();
            if (cat == null) return null;
            List<Shown> out = new ArrayList<>();
            for (var r : dev.emi.emi.api.EmiApi.getRecipeManager().getRecipes(cat)) {
                List<ItemStack> in = new ArrayList<>();
                for (var i : r.getInputs()) in.add(i.getEmiStacks().isEmpty() ? ItemStack.EMPTY : i.getEmiStacks().get(0).getItemStack());
                ItemStack res = r.getOutputs().isEmpty() ? ItemStack.EMPTY : r.getOutputs().get(0).getItemStack();
                String note = r instanceof org.overengineer.bettacraft.compat.emi.BettaCraftEmiPlugin.CanisterPage p ? p.noteKey() : "?";
                out.add(new Shown(in, res, note));
            }
            return out;
        }

        static void open() {
            var cat = category();
            if (cat == null) return;
            var recipes = dev.emi.emi.api.EmiApi.getRecipeManager().getRecipes(cat);
            if (!recipes.isEmpty()) dev.emi.emi.api.EmiApi.displayRecipe(recipes.get(0));
        }
    }
}
