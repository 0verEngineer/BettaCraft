package org.overengineer.bettacraft.client;

import net.minecraft.client.Minecraft;
import net.minecraft.world.item.ItemStack;
import org.overengineer.bettacraft.BettaCraft;
import org.overengineer.bettacraft.registry.ModItems;
import org.overengineer.bettacraft.tank.TankBlockEntity;
import org.overengineer.bettacraft.tank.TankBlockItem;
import org.overengineer.bettacraft.tank.TankStyle;
import org.slf4j.Logger;

/**
 * M79.5 (dev, both loaders since M84.2): the REI and EMI side of the subtype scene ({@code DevClientSmokeM795Jei} calls {@link #run} by
 * reflection): a clear tank is not a textured one, a tank without style component is a textured one, the ingredient of
 * "textured to clean" matches the textured but not the clear tank. Each viewer in a class of its own. Returns the failures.
 */
final class RecipeViewerSubtypeChecks {
    private RecipeViewerSubtypeChecks() {}

    static int run(Logger log) {
        int fails = 0;
        if (org.overengineer.bettacraft.platform.Platform.get().isModLoaded("roughlyenoughitems")) fails += Rei.run(log);
        if (org.overengineer.bettacraft.platform.Platform.get().isModLoaded("emi")) fails += Emi.run(log);
        return fails;
    }

    private static ItemStack tank(TankStyle style) {
        return TankBlockItem.of(ModItems.TANK.get(), TankBlockEntity.DEFAULT_GLASS, style, 1);
    }

    /** A cabinet or tank stack (the items whose recipe result depends on the material, M79.6). */
    private static boolean variant(ItemStack s) {
        return s.getItem() instanceof TankBlockItem || s.getItem() instanceof org.overengineer.bettacraft.equipment.CabinetBlockItem;
    }

    private static net.minecraft.world.item.crafting.Ingredient toCleanIngredient() {
        var holder = Minecraft.getInstance().level.getRecipeManager().byKey(BettaCraft.id("tank_textured_to_clean")).orElseThrow();
        return holder.value().getIngredients().get(0);
    }

    private static int check(Logger log, String viewer, boolean ok, String what) {
        if (ok) {
            log.info("[smoketest] M795 {} ok: {}", viewer, what);
            return 0;
        }
        log.error("[smoketest] M795 {} FAIL: {}", viewer, what);
        return 1;
    }

    private static final class Rei {
        static int run(Logger log) {
            int f = 0;
            var textured = me.shedaniel.rei.api.common.util.EntryStacks.of(tank(TankStyle.TEXTURED));
            var clean = me.shedaniel.rei.api.common.util.EntryStacks.of(tank(TankStyle.CLEAN));
            var old = me.shedaniel.rei.api.common.util.EntryStacks.of(new ItemStack(ModItems.TANK.get()));
            f += check(log, "REI", !me.shedaniel.rei.api.common.util.EntryStacks.equalsFuzzy(textured, clean), "a clear tank is not a textured one (fuzzy)");
            f += check(log, "REI", !me.shedaniel.rei.api.common.util.EntryStacks.equalsExact(textured, clean), "a clear tank is not a textured one (exact)");
            f += check(log, "REI", me.shedaniel.rei.api.common.util.EntryStacks.equalsFuzzy(textured, old), "a tank without style is a textured one");
            var in = me.shedaniel.rei.api.common.util.EntryIngredients.ofIngredient(toCleanIngredient());
            f += check(log, "REI", me.shedaniel.rei.api.common.util.EntryIngredients.testFuzzy(in, textured), "the ingredient of textured_to_clean matches a textured tank");
            f += check(log, "REI", !me.shedaniel.rei.api.common.util.EntryIngredients.testFuzzy(in, clean), "the ingredient of textured_to_clean does not match a clear tank");
            long tanks = me.shedaniel.rei.api.client.registry.entry.EntryRegistry.getInstance().getEntryStacks()
                    .filter(e -> e.getValue() instanceof ItemStack s && s.getItem() instanceof TankBlockItem).count();
            log.info("[smoketest] M795 REI tank entries in the list: {}", tanks);
            f += check(log, "REI", tanks > 1, "REI lists more than one tank entry");
            // M79.6: every cabinet and tank entry of the list has a visible display whose output is that variant
            var registry = me.shedaniel.rei.api.client.registry.display.DisplayRegistry.getInstance();
            java.util.List<me.shedaniel.rei.api.common.display.Display> displays = new java.util.ArrayList<>();
            for (var list : registry.getAll().values()) for (var d : list) if (registry.isDisplayVisible(d)) displays.add(d);
            java.util.List<String> missing = new java.util.ArrayList<>();
            int checked = 0;
            for (var e : me.shedaniel.rei.api.client.registry.entry.EntryRegistry.getInstance().getEntryStacks().toList()) {
                if (!(e.getValue() instanceof ItemStack s) || !variant(s)) continue;
                checked++;
                boolean found = displays.stream().anyMatch(d -> d.getOutputEntries().stream()
                        .anyMatch(out -> me.shedaniel.rei.api.common.util.EntryIngredients.testFuzzy(out, e)));
                if (!found) missing.add(s.getHoverName().getString() + " [" + org.overengineer.bettacraft.compat.RecipeViewerSubtypes.key(s) + "]");
            }
            log.info("[smoketest] M795 REI variant recipes: {} cabinet / tank entries checked, {} without a recipe {}", checked, missing.size(), missing);
            f += check(log, "REI", checked >= 4 && missing.isEmpty(), "every cabinet and tank variant of the list has a display with that output");
            return f;
        }
    }

    private static final class Emi {
        static int run(Logger log) {
            int f = 0;
            var textured = dev.emi.emi.api.stack.EmiStack.of(tank(TankStyle.TEXTURED));
            var clean = dev.emi.emi.api.stack.EmiStack.of(tank(TankStyle.CLEAN));
            var old = dev.emi.emi.api.stack.EmiStack.of(new ItemStack(ModItems.TANK.get()));
            f += check(log, "EMI", !textured.isEqual(clean), "a clear tank is not a textured one");
            f += check(log, "EMI", textured.isEqual(old), "a tank without style is a textured one");
            var in = dev.emi.emi.api.stack.EmiIngredient.of(toCleanIngredient());
            f += check(log, "EMI", in.getEmiStacks().stream().anyMatch(s -> s.isEqual(textured)), "the ingredient of textured_to_clean matches a textured tank");
            f += check(log, "EMI", in.getEmiStacks().stream().noneMatch(s -> s.isEqual(clean)), "the ingredient of textured_to_clean does not match a clear tank");
            // M79.6: every cabinet and tank of the index has a recipe whose output is that variant
            java.util.List<String> missing = new java.util.ArrayList<>();
            int checked = 0;
            for (var e : dev.emi.emi.api.EmiApi.getIndexStacks()) {
                ItemStack s = e.getItemStack();
                if (!variant(s)) continue;
                checked++;
                if (dev.emi.emi.api.EmiApi.getRecipeManager().getRecipesByOutput(e).isEmpty()) {
                    missing.add(s.getHoverName().getString() + " [" + org.overengineer.bettacraft.compat.RecipeViewerSubtypes.key(s) + "]");
                }
            }
            log.info("[smoketest] M795 EMI variant recipes: {} cabinet / tank stacks checked, {} without a recipe {}", checked, missing.size(), missing);
            f += check(log, "EMI", checked >= 4 && missing.isEmpty(), "every cabinet and tank variant of the index has a recipe with that output");
            return f;
        }
    }
}
