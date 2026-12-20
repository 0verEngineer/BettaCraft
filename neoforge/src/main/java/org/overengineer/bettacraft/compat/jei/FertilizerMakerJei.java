package org.overengineer.bettacraft.compat.jei;

import java.util.List;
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
import org.overengineer.bettacraft.compat.FertilizerMakerInfo;
import org.overengineer.bettacraft.registry.ModItems;

/**
 * M80.5: the fertilizer maker in JEI: kelp meal + nutrient salt + 250 mB of water (and an empty bottle) give a bottle of liquid
 * fertilizer. Its ingredients are fixed (no recipes), so the page has no "+".
 */
final class FertilizerMakerJei implements IRecipeCategory<FertilizerMakerInfo> {
    static final RecipeType<FertilizerMakerInfo> TYPE = RecipeType.create(BettaCraft.MOD_ID, "fertilizer_maker", FertilizerMakerInfo.class);
    private final IDrawable icon;
    private final IDrawable arrow;

    FertilizerMakerJei(IGuiHelper gui) {
        this.icon = gui.createDrawableItemStack(new ItemStack(ModItems.FERTILIZER_MAKER.get()));
        this.arrow = gui.getRecipeArrow();
    }

    @Override
    public RecipeType<FertilizerMakerInfo> getRecipeType() {
        return TYPE;
    }

    @Override
    public Component getTitle() {
        return Component.translatable("block.bettacraft.fertilizer_maker");
    }

    @Override
    public int getWidth() {
        return 120;
    }

    @Override
    public int getHeight() {
        return 48;
    }

    @Override
    public IDrawable getIcon() {
        return icon;
    }

    @Override
    public void setRecipe(IRecipeLayoutBuilder b, FertilizerMakerInfo r, IFocusGroup focuses) {
        List<ItemStack> in = r.inputs();
        for (int i = 0; i < in.size(); i++) {
            var slot = b.addSlot(RecipeIngredientRole.INPUT, 1 + (i % 2) * 18, 1 + (i / 2) * 18).setStandardSlotBackground().addItemStack(in.get(i));
            if (i == FertilizerMakerInfo.WATER) slot.addRichTooltipCallback((view, tooltip) -> tooltip.add(Component.translatable("jei.bettacraft.fertilizer_maker.water", r.waterMb())));
        }
        b.addSlot(RecipeIngredientRole.OUTPUT, 98, 11).setOutputSlotBackground().addItemStack(r.result());
    }

    @Override
    public void draw(FertilizerMakerInfo recipe, mezz.jei.api.gui.ingredient.IRecipeSlotsView slots, net.minecraft.client.gui.GuiGraphicsExtractor g, double mouseX, double mouseY) {
        arrow.draw(g, 66, 12);
        var font = net.minecraft.client.Minecraft.getInstance().font;
        g.text(font, Component.translatable("jei.bettacraft.fertilizer_maker.water", recipe.waterMb()), 1, 39, 0xFF404040, false);
    }
}
