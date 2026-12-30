package org.overengineer.bettacraft.client;

import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.resources.Identifier;

/**
 * M80.5 (dev, both loaders since M84.2): the REI side (ports: EMI has no build after Minecraft 1.21.1, a documented gap) of {@code DevClientSmokeM805}
 * (called by reflection): the page of a food maker or crucible recipe (or the fertilizer maker's page, {@code bettacraft:fertilizer_maker})
 * and the "+" through REI's transfer handlers with a context like its button's. {@code transfer} with {@code doIt} false only checks.
 */
final class RecipeViewerM805Checks {
    private RecipeViewerM805Checks() {}

    static String open(String viewer, AbstractContainerScreen<?> screen, Identifier id, boolean doIt) {
        return viewer.equals("rei") ? Rei.open(id) : "no " + viewer + " on this Minecraft version";
    }

    static String transfer(String viewer, AbstractContainerScreen<?> screen, Identifier id, boolean doIt) {
        return viewer.equals("rei") ? Rei.transfer(screen, id, doIt) : "no " + viewer + " on this Minecraft version";
    }

    private static final class Rei {
        static me.shedaniel.rei.api.common.display.Display display(Identifier id) {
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

        static String open(Identifier id) {
            var d = display(id);
            if (d == null) return "nodisplay";
            me.shedaniel.rei.api.client.view.ViewSearchBuilder.builder().addCategory(d.getCategoryIdentifier()).open();
            return "ok";
        }

        static String transfer(AbstractContainerScreen<?> screen, Identifier id, boolean doIt) {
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
}
