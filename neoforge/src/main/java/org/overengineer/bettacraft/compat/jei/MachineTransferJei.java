package org.overengineer.bettacraft.compat.jei;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import javax.annotation.Nullable;
import mezz.jei.api.gui.ingredient.IRecipeSlotView;
import mezz.jei.api.gui.ingredient.IRecipeSlotsView;
import mezz.jei.api.recipe.RecipeIngredientRole;
import mezz.jei.api.recipe.RecipeType;
import mezz.jei.api.recipe.transfer.IRecipeTransferContext;
import mezz.jei.api.recipe.transfer.IRecipeTransferError;
import mezz.jei.api.recipe.transfer.IRecipeTransferHandler;
import mezz.jei.api.recipe.transfer.IRecipeTransferHandlerHelper;
import mezz.jei.api.recipe.transfer.RecipeTransferResult;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.MenuType;
import org.overengineer.bettacraft.compat.RecipeTransfer;

/**
 * M80.5: JEI's "+" at the food maker and crucible recipes (also what Fast Craft Book calls). The check runs on the client
 * ({@link RecipeTransfer#check}: missing ingredients are marked red, shift = as many batches as fit), the transfer itself on the
 * server ({@link RecipeTransfer#transfer}), the same path as REI and EMI: it keeps the recipe amounts (2 dried kelp), leaves the
 * crucible's fuel alone, chooses the recipe in the food maker and works on servers without JEI.
 */
final class MachineTransferJei<C extends AbstractContainerMenu, R> implements IRecipeTransferHandler<C, R> {
    private final Class<C> menuClass;
    private final MenuType<C> menuType;
    private final RecipeType<R> recipeType;
    private final IRecipeTransferHandlerHelper helper;

    MachineTransferJei(Class<C> menuClass, MenuType<C> menuType, RecipeType<R> recipeType, IRecipeTransferHandlerHelper helper) {
        this.menuClass = menuClass;
        this.menuType = menuType;
        this.recipeType = recipeType;
        this.helper = helper;
    }

    @Override
    public Class<? extends C> getContainerClass() {
        return menuClass;
    }

    @Override
    public Optional<MenuType<C>> getMenuType() {
        return Optional.of(menuType);
    }

    @Override
    public RecipeType<R> getRecipeType() {
        return recipeType;
    }

    @Override
    @SuppressWarnings({"deprecation", "removal"})
    @Nullable
    public IRecipeTransferError transferRecipe(C container, R recipe, IRecipeSlotsView slots, Player player, boolean max, boolean doTransfer) {
        return run(container, recipe, slots, player, max, doTransfer, null);
    }

    @Override
    @Nullable
    public IRecipeTransferError transferRecipe(IRecipeTransferContext<R, C> context, boolean doTransfer) {
        return run(context.getContainer(), context.getRecipe(), context.getRecipeSlots(), context.getPlayer(), context.isMaxTransfer(), doTransfer, context);
    }

    @Nullable
    private IRecipeTransferError run(C container, R recipe, IRecipeSlotsView slots, Player player, boolean max, boolean doTransfer,
                                     @Nullable IRecipeTransferContext<R, C> context) {
        if (!RecipeTransfer.enabled() || !RecipeTransfer.fits(container, recipe)) return helper.createInternalError();
        RecipeTransfer.Plan plan = RecipeTransfer.check(container, player, recipe, max);
        if (!plan.ok()) {
            List<IRecipeSlotView> inputs = slots.getSlotViews(RecipeIngredientRole.INPUT);
            List<IRecipeSlotView> missing = new ArrayList<>();
            for (int i : plan.missing()) if (i < inputs.size()) missing.add(inputs.get(i));
            return helper.createUserErrorForMissingSlots(Component.translatable("jei.tooltip.error.recipe.transfer.missing"), missing);
        }
        if (!doTransfer) return null;
        ResourceLocation id = RecipeTransfer.idOf(BettaCraftJeiPlugin.recipesForTransfer(), recipe);
        if (id == null) return helper.createInternalError();
        RecipeTransfer.request(container, id, max);
        if (context != null) context.completeRecipeTransfer(RecipeTransferResult.SUCCESS);
        return null;
    }
}
