package org.overengineer.bettacraft.fabric.compat;

import javax.annotation.Nullable;
import net.minecraft.resources.ResourceLocation;

/** M80.5: the recipe value of a recipe id in the client's recipes (REI and EMI displays carry the id), or null. */
final class RecipeLookup {
    private RecipeLookup() {}

    @Nullable
    static Object recipe(@Nullable ResourceLocation id) {
        var connection = net.minecraft.client.Minecraft.getInstance().getConnection();
        if (id == null || connection == null) return null;
        return connection.getRecipeManager().byKey(id).map(h -> (Object) h.value()).orElse(null);
    }
}
