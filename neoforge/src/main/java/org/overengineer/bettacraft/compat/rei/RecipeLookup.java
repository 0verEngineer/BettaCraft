package org.overengineer.bettacraft.compat.rei;

import javax.annotation.Nullable;
import net.minecraft.resources.Identifier;

/** M80.5: the recipe value of a recipe id in the client's recipes (REI and EMI displays carry the id; ports: our recipe sync), or null. */
public final class RecipeLookup {
    private RecipeLookup() {}

    @Nullable
    public static Object recipe(@Nullable Identifier id) {
        return org.overengineer.bettacraft.compat.RecipeTransfer.clientRecipe(id);
    }
}
