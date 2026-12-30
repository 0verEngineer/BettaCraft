package org.overengineer.bettacraft.compat.guideme;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import org.overengineer.bettacraft.progression.GuideBook;

/**
 * M85 (M97): the handbook backend of both loaders: a GuideME guide (NeoForge: GuideME, Fabric: GuideME-Fabric, both embedded in the
 * jar). Compiled into both jars (Fabric: integrationSources).
 */
public final class GuideMEBackend implements GuideBook.Backend {
    @Override
    public String modId() {
        return "guideme";
    }

    @Override
    public ItemStack createBook(ResourceLocation guideId) {
        return GuideMECompat.createBook(guideId);
    }

    @Override
    public boolean isBook(ItemStack stack, ResourceLocation guideId) {
        return GuideMECompat.isBook(stack, guideId);
    }
}
