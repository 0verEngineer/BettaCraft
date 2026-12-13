package org.overengineer.bettacraft.fabric.compat;

import me.shedaniel.rei.api.common.entry.comparison.ItemComparatorRegistry;
import me.shedaniel.rei.api.common.plugins.REICommonPlugin;

/**
 * M79.5 (REI 21.x, Minecraft 1.21.11): the item comparators moved from the client plugin to the common one. Tanks, cabinets and
 * lights of different glass, wood or colour are different entries (the key is shared with JEI and EMI).
 */
public final class BettaCraftReiCommonPlugin implements REICommonPlugin {
    @Override
    public void registerItemComparators(ItemComparatorRegistry registry) {
        for (var item : org.overengineer.bettacraft.compat.RecipeViewerSubtypes.items()) {
            registry.register((context, stack) -> org.overengineer.bettacraft.compat.RecipeViewerSubtypes.key(stack).hashCode(), item);
        }
    }
}
