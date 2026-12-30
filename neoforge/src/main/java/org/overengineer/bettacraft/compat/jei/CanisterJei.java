package org.overengineer.bettacraft.compat.jei;

import mezz.jei.api.gui.builder.IRecipeLayoutBuilder;
import mezz.jei.api.gui.drawable.IDrawable;
import mezz.jei.api.helpers.IGuiHelper;
import mezz.jei.api.recipe.IFocusGroup;
import mezz.jei.api.recipe.RecipeIngredientRole;
import mezz.jei.api.recipe.RecipeType;
import mezz.jei.api.recipe.category.IRecipeCategory;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import org.overengineer.bettacraft.BettaCraft;
import org.overengineer.bettacraft.compat.CanisterBottleInfo;
import org.overengineer.bettacraft.registry.ModItems;

/**
 * M84.2 (F21 a): the water canister and bottles in JEI: for each water a full canister and an empty bottle give a bottle of it, an
 * empty canister and a bottle of it give the canister with 250 mB (the crafting recipe is a special one JEI does not list).
 */
public final class CanisterJei implements IRecipeCategory<CanisterBottleInfo> {
    public static final RecipeType<CanisterBottleInfo> TYPE = RecipeType.create(BettaCraft.MOD_ID, "canister_bottles", CanisterBottleInfo.class);
    private final IDrawable icon;
    private final IDrawable arrow;

    CanisterJei(IGuiHelper gui) {
        this.icon = gui.createDrawableItemStack(new ItemStack(ModItems.WATER_CANISTER.get()));
        this.arrow = gui.getRecipeArrow();
    }

    @Override
    public RecipeType<CanisterBottleInfo> getRecipeType() {
        return TYPE;
    }

    @Override
    public Component getTitle() {
        return Component.translatable("jei.bettacraft.canister_bottles");
    }

    @Override
    public int getWidth() {
        return 150;
    }

    @Override
    public int getHeight() {
        return 40;
    }

    @Override
    public IDrawable getIcon() {
        return icon;
    }

    @Override
    public void setRecipe(IRecipeLayoutBuilder b, CanisterBottleInfo r, IFocusGroup focuses) {
        for (int i = 0; i < r.inputs().size(); i++) b.addSlot(RecipeIngredientRole.INPUT, 1 + i * 18, 1).setStandardSlotBackground().addItemStack(r.inputs().get(i));
        b.addSlot(RecipeIngredientRole.OUTPUT, 98, 1).setOutputSlotBackground().addItemStack(r.result());
    }

    @Override
    public void draw(CanisterBottleInfo recipe, mezz.jei.api.gui.ingredient.IRecipeSlotsView slots, net.minecraft.client.gui.GuiGraphicsExtractor g, double mouseX, double mouseY) {
        arrow.draw(g, 66, 2);
        var font = net.minecraft.client.Minecraft.getInstance().font;
        g.text(font, Component.translatable(recipe.noteKey()), 1, 24, 0xFF404040, false);
    }
}
