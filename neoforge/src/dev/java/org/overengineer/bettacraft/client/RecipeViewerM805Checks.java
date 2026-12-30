package org.overengineer.bettacraft.client;

import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.resources.ResourceLocation;

/**
 * M80.5 (dev, both loaders since M84.2): the REI and EMI side of {@code DevClientSmokeM805} (called by reflection): the page of a food maker or
 * crucible recipe (or the fertilizer maker's page, {@code bettacraft:fertilizer_maker}) and the "+" through the viewer's own API: REI's
 * transfer handlers with a context like its button's, EMI's filler (what its "+" calls). {@code transfer} with {@code doIt} false only
 * checks. Each viewer in a class of its own (only the loaded one is touched).
 */
final class RecipeViewerM805Checks {
    private RecipeViewerM805Checks() {}

    static String open(String viewer, AbstractContainerScreen<?> screen, ResourceLocation id, boolean doIt) {
        return viewer.equals("rei") ? Rei.open(id) : Emi.open(id);
    }

    static String transfer(String viewer, AbstractContainerScreen<?> screen, ResourceLocation id, boolean doIt) {
        return viewer.equals("rei") ? Rei.transfer(screen, id, doIt) : Emi.transfer(screen, id, doIt);
    }

    private static final class Rei {
        static me.shedaniel.rei.api.common.display.Display display(ResourceLocation id) {
            var registry = me.shedaniel.rei.api.client.registry.display.DisplayRegistry.getInstance();
            boolean fertilizer = id.getPath().equals("fertilizer_maker");
            for (var list : registry.getAll().entrySet()) {
                for (var d : list.getValue()) {
                    if (fertilizer ? d.getCategoryIdentifier().getIdentifier().equals(id)
                            : d.getDisplayLocation().map(id::equals).orElse(false) && d.getCategoryIdentifier().getNamespace().equals("bettacraft")) return d;
                }
            }
            return null;
        }

        static String open(ResourceLocation id) {
            var d = display(id);
            if (d == null) return "nodisplay";
            me.shedaniel.rei.api.client.view.ViewSearchBuilder.builder().addCategory(d.getCategoryIdentifier()).open();
            return "ok";
        }

        static String transfer(AbstractContainerScreen<?> screen, ResourceLocation id, boolean doIt) {
            var d = display(id);
            if (d == null) return "nodisplay";
            var ctx = me.shedaniel.rei.api.client.registry.transfer.TransferHandler.Context.create(doIt, false, screen, d);
            for (var h : me.shedaniel.rei.api.client.registry.transfer.TransferHandlerRegistry.getInstance()) {
                var r = h.handle(ctx);
                if (!r.isApplicable()) continue;
                String by = " (" + h.getClass().getName() + ")";
                return (r.isSuccessful() ? "ok" : "failed:" + (r.getError() == null ? "" : r.getError().getString())) + by;
            }
            return "nohandler";
        }
    }

    private static final class Emi {
        static String open(ResourceLocation id) {
            if (id.getPath().equals("fertilizer_maker")) {
                var r = dev.emi.emi.api.EmiApi.getRecipeManager().getRecipe(ResourceLocation.fromNamespaceAndPath("bettacraft", "/fertilizer_maker"));
                if (r == null) return "norecipe";
                dev.emi.emi.api.EmiApi.displayRecipe(r);
                return "ok";
            }
            var r = dev.emi.emi.api.EmiApi.getRecipeManager().getRecipe(id);
            if (r == null) return "norecipe";
            dev.emi.emi.api.EmiApi.displayRecipe(r);
            return "ok";
        }

        @SuppressWarnings({"unchecked", "rawtypes"})
        static String transfer(AbstractContainerScreen<?> screen, ResourceLocation id, boolean doIt) {
            var r = dev.emi.emi.api.EmiApi.getRecipeManager().getRecipe(id);
            if (r == null) return "norecipe";
            dev.emi.emi.api.recipe.handler.EmiRecipeHandler h = dev.emi.emi.registry.EmiRecipeFiller.getFirstValidHandler(r, (AbstractContainerScreen) screen);
            if (h == null) return "nohandler";
            if (!doIt) {
                var ctx = new dev.emi.emi.api.recipe.handler.EmiCraftContext(screen, h.getInventory((AbstractContainerScreen) screen),
                        dev.emi.emi.api.recipe.handler.EmiCraftContext.Type.FILL_BUTTON);
                return h.canCraft(r, ctx) ? "ok" : "failed:cannot craft";
            }
            return dev.emi.emi.registry.EmiRecipeFiller.performFill(r, (AbstractContainerScreen) screen,
                    dev.emi.emi.api.recipe.handler.EmiCraftContext.Type.FILL_BUTTON, dev.emi.emi.api.recipe.handler.EmiCraftContext.Destination.NONE, 1) ? "ok" : "failed:fill";
        }
    }
}
