package org.overengineer.bettacraft.compat.jei;

import java.util.ArrayList;
import java.util.List;
import mezz.jei.api.gui.builder.IRecipeLayoutBuilder;
import mezz.jei.api.gui.builder.IRecipeSlotBuilder;
import mezz.jei.api.gui.ingredient.ICraftingGridHelper;
import mezz.jei.api.recipe.IFocusGroup;
import mezz.jei.api.recipe.category.extensions.vanilla.crafting.ICraftingCategoryExtension;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import org.overengineer.bettacraft.compat.RecipeViewerVariants;

/**
 * M21.7 (stone cabinet), M79.6 (also the wooden cabinet and the tank): our crafting recipes whose result depends on the
 * material, in JEI's crafting category. The material slots and the result cycle together (focus link), so the grid always
 * shows a valid recipe and every variant of the result (a cherry cabinet, a tank of tinted glass) finds its recipe; the other
 * slots show the recipe's own ingredients. The variants come from {@link RecipeViewerVariants} (shared with REI and EMI).
 */
final class VariantCraftingJei<R extends CraftingRecipe> implements ICraftingCategoryExtension<R> {
    @Override
    public List<net.minecraft.world.item.crafting.display.SlotDisplay> getIngredients(RecipeHolder<R> holder) {
        List<net.minecraft.world.item.crafting.display.SlotDisplay> out = new ArrayList<>();
        if (!(holder.value() instanceof net.minecraft.world.item.crafting.ShapedRecipe shaped)) return out;
        for (var o : shaped.getIngredients()) out.add(o.map(net.minecraft.world.item.crafting.Ingredient::display)
                .orElse(net.minecraft.world.item.crafting.display.SlotDisplay.Empty.INSTANCE));
        return out;
    }

    @Override
    public void setRecipe(RecipeHolder<R> holder, IRecipeLayoutBuilder builder, ICraftingGridHelper grid, IFocusGroup focuses) {
        // 1.21.11: the client has no recipe manager; the stone pairs come with our recipe sync (RecipeViewerVariants)
        var layout = RecipeViewerVariants.layout(holder.value(), null, null);
        if (layout == null) return;
        List<List<ItemStack>> inputs = new ArrayList<>();
        for (int i = 0; i < 9; i++) {
            if (!layout.linked(i)) {
                inputs.add(layout.base().get(i));
                continue;
            }
            List<ItemStack> cycle = new ArrayList<>();
            for (var v : layout.variants()) cycle.add(v.slots().get(i));
            inputs.add(cycle);
        }
        List<ItemStack> outputs = new ArrayList<>();
        for (var v : layout.variants()) outputs.add(v.output());
        List<IRecipeSlotBuilder> in = grid.createAndSetInputs(builder, inputs, 3, 3);
        IRecipeSlotBuilder out = grid.createAndSetOutputs(builder, outputs);
        List<IRecipeSlotBuilder> linked = new ArrayList<>();
        for (int i = 0; i < in.size(); i++) if (layout.linked(i)) linked.add(in.get(i));
        linked.add(out);
        builder.createFocusLink(linked);
    }

    @Override
    public int getWidth(RecipeHolder<R> holder) {
        return 3;
    }

    @Override
    public int getHeight(RecipeHolder<R> holder) {
        return 3;
    }
}
