package org.overengineer.bettacraft.compat.emi;

import org.overengineer.bettacraft.compat.rei.RecipeLookup;

import dev.emi.emi.api.EmiPlugin;
import dev.emi.emi.api.EmiRegistry;
import dev.emi.emi.api.recipe.BasicEmiRecipe;
import dev.emi.emi.api.recipe.EmiInfoRecipe;
import dev.emi.emi.api.recipe.EmiRecipeCategory;
import dev.emi.emi.api.stack.EmiIngredient;
import dev.emi.emi.api.stack.EmiStack;
import dev.emi.emi.api.widget.WidgetHolder;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.Ingredient;
import org.overengineer.bettacraft.BettaCraft;
import org.overengineer.bettacraft.compat.info.RecipeViewerInfo;
import org.overengineer.bettacraft.platform.crafting.SizedIngredient;
import org.overengineer.bettacraft.registry.ModItems;
import org.overengineer.bettacraft.registry.ModRecipes;

/**
 * M52: EMI (Fabric): the information pages and the recipes of the crucible and the food maker, like our JEI plugin.
 */
public class BettaCraftEmiPlugin implements EmiPlugin {
    @Override
    public void register(EmiRegistry registry) {
        // M62: the tank menu grows with the screen beyond its slot frame: EMI keeps clear of the whole panel
        registry.addExclusionArea(org.overengineer.bettacraft.client.screen.TankScreen.class, (screen, out) -> {
            int[] p = screen.panelBounds();
            out.accept(new dev.emi.emi.api.widget.Bounds(p[0], p[1], p[2], p[3]));
        });
        // M79.5: tanks, cabinets and lights of different glass, wood or colour are different stacks (the key is shared with JEI and REI)
        var subtypes = dev.emi.emi.api.stack.Comparison.compareData(
                s -> org.overengineer.bettacraft.compat.RecipeViewerSubtypes.key(s.getItemStack()));
        for (var item : org.overengineer.bettacraft.compat.RecipeViewerSubtypes.items()) registry.setDefaultComparison(item, subtypes);
        EmiRecipeCategory crucible = category("crucible", ModItems.CRUCIBLE.get().getDefaultInstance(), "block.bettacraft.crucible");
        EmiRecipeCategory foodMaker = category("food_maker", ModItems.FOOD_MAKER.get().getDefaultInstance(), "block.bettacraft.food_maker");
        registry.addCategory(crucible);
        registry.addCategory(foodMaker);
        registry.addWorkstation(crucible, EmiStack.of(ModItems.CRUCIBLE.get()));
        registry.addWorkstation(foodMaker, EmiStack.of(ModItems.FOOD_MAKER.get()));
        // M80.5: the fertilizer maker's fixed ingredients (no transfer) and the "+" at the food maker and crucible recipes
        EmiRecipeCategory fertilizer = category("fertilizer_maker", ModItems.FERTILIZER_MAKER.get().getDefaultInstance(), "block.bettacraft.fertilizer_maker");
        registry.addCategory(fertilizer);
        registry.addWorkstation(fertilizer, EmiStack.of(ModItems.FERTILIZER_MAKER.get()));
        for (var f : org.overengineer.bettacraft.compat.FertilizerMakerInfo.pages()) registry.addRecipe(new FertilizerPage(fertilizer, f));
        // M84.2 (F21 a): the canister and bottles, for each water (the crafting recipe is a special one EMI does not list)
        EmiRecipeCategory canister = category("canister_bottles", ModItems.WATER_CANISTER.get().getDefaultInstance(), "jei.bettacraft.canister_bottles");
        registry.addCategory(canister);
        registry.addWorkstation(canister, EmiStack.of(net.minecraft.world.item.Items.CRAFTING_TABLE));
        registry.addWorkstation(canister, EmiStack.of(ModItems.WATER_CANISTER.get()));
        int cn = 0;
        for (var c : org.overengineer.bettacraft.compat.CanisterBottleInfo.pages()) registry.addRecipe(new CanisterPage(canister, c, cn++));
        registry.addRecipeHandler(org.overengineer.bettacraft.registry.ModMenus.FOOD_MAKER.get(), new MachineTransfer<>(foodMaker));
        registry.addRecipeHandler(org.overengineer.bettacraft.registry.ModMenus.CRUCIBLE.get(), new MachineTransfer<>(crucible));
        var rm = registry.getRecipeManager();
        for (var h : rm.getAllRecipesFor(ModRecipes.CRUCIBLE_TYPE.get())) {
            registry.addRecipe(new Simple(crucible, h.id(), h.value().ingredients(), h.value().result(), true));
        }
        for (var h : org.overengineer.bettacraft.food.FoodMakerBlockEntity.recipes(rm)) {
            registry.addRecipe(new Simple(foodMaker, h.id(), h.value().ingredients(), h.value().result(), false));
        }
        registerVariants(registry, rm);
        int i = 0;
        for (RecipeViewerInfo.Page p : RecipeViewerInfo.pages()) {
            List<EmiIngredient> stacks = new ArrayList<>();
            for (ItemStack s : p.stacks()) stacks.add(EmiStack.of(s));
            registry.addRecipe(new EmiInfoRecipe(stacks, List.of(Component.translatable(p.key())), BettaCraft.id("/info/" + i++)));
        }
    }

    /**
     * M79.6: one crafting recipe per variant of the cabinet (planks), stone cabinet (stone) and tank (glass) recipes, so every
     * cabinet and tank of the index finds its recipe; EMI's own recipe of those (one result only) is removed.
     */
    private static void registerVariants(EmiRegistry registry, net.minecraft.world.item.crafting.RecipeManager rm) {
        var level = net.minecraft.client.Minecraft.getInstance().level;
        var registries = level == null ? null : level.registryAccess();
        for (var h : rm.getAllRecipesFor(net.minecraft.world.item.crafting.RecipeType.CRAFTING)) {
            var layout = org.overengineer.bettacraft.compat.RecipeViewerVariants.layout(h.value(), rm, registries);
            if (layout == null) continue;
            registry.removeRecipes(h.id());
            for (var v : layout.variants()) {
                List<EmiIngredient> in = new ArrayList<>();
                for (int k = 0; k < 9; k++) in.add(EmiIngredient.of(Ingredient.of(layout.slot(v, k).stream())));
                ResourceLocation id = ResourceLocation.fromNamespaceAndPath(h.id().getNamespace(),
                        "/" + h.id().getPath() + "/" + v.material().getNamespace() + "/" + v.material().getPath());
                registry.addRecipe(new dev.emi.emi.api.recipe.EmiCraftingRecipe(in, EmiStack.of(v.output()), id, false));
            }
        }
    }

    /**
     * M80.5: the "+" of EMI at the food maker and crucible recipes: checked on the client, transferred by the server
     * ({@link org.overengineer.bettacraft.compat.RecipeTransfer}), the same path as JEI and REI. Shift (an amount above one): as many
     * batches as fit.
     */
    static final class MachineTransfer<T extends net.minecraft.world.inventory.AbstractContainerMenu> implements dev.emi.emi.api.recipe.handler.StandardRecipeHandler<T> {
        private final EmiRecipeCategory category;

        MachineTransfer(EmiRecipeCategory category) {
            this.category = category;
        }

        @Override
        public List<net.minecraft.world.inventory.Slot> getInputSources(T menu) {
            List<net.minecraft.world.inventory.Slot> l = new ArrayList<>();
            for (int i = 0; i < org.overengineer.bettacraft.compat.RecipeTransfer.INPUTS; i++) l.add(menu.slots.get(i));
            var inv = net.minecraft.client.Minecraft.getInstance().player.getInventory();
            for (var s : menu.slots) if (s.container == inv && s.getContainerSlot() < net.minecraft.world.entity.player.Inventory.INVENTORY_SIZE) l.add(s);
            return l;
        }

        @Override
        public List<net.minecraft.world.inventory.Slot> getCraftingSlots(T menu) {
            List<net.minecraft.world.inventory.Slot> l = new ArrayList<>();
            for (int i = 0; i < org.overengineer.bettacraft.compat.RecipeTransfer.INPUTS; i++) l.add(menu.slots.get(i));
            return l;
        }

        @Override
        public boolean supportsRecipe(dev.emi.emi.api.recipe.EmiRecipe recipe) {
            return recipe.getCategory() == category && recipe.getId() != null && org.overengineer.bettacraft.compat.RecipeTransfer.enabled();
        }

        @Override
        public boolean canCraft(dev.emi.emi.api.recipe.EmiRecipe recipe, dev.emi.emi.api.recipe.handler.EmiCraftContext<T> context) {
            Object r = RecipeLookup.recipe(recipe.getId());
            var player = net.minecraft.client.Minecraft.getInstance().player;
            return r != null && player != null && org.overengineer.bettacraft.compat.RecipeTransfer.check(context.getScreenHandler(), player, r, context.getAmount() > 1).ok();
        }

        @Override
        public boolean craft(dev.emi.emi.api.recipe.EmiRecipe recipe, dev.emi.emi.api.recipe.handler.EmiCraftContext<T> context) {
            if (!canCraft(recipe, context)) return false;
            net.minecraft.client.Minecraft.getInstance().setScreen(context.getScreen());
            org.overengineer.bettacraft.compat.RecipeTransfer.request(context.getScreenHandler(), recipe.getId(), context.getAmount() > 1);
            return true;
        }
    }

    /** M80.5: kelp meal, nutrient salt, 250 mB of water (a water bucket in the picture) and a bottle give a bottle of liquid fertilizer. */
    private static final class FertilizerPage extends BasicEmiRecipe {
        private final int waterMb;

        FertilizerPage(EmiRecipeCategory cat, org.overengineer.bettacraft.compat.FertilizerMakerInfo f) {
            super(cat, BettaCraft.id("/fertilizer_maker"), 120, 48);
            for (ItemStack s : f.inputs()) inputs.add(EmiStack.of(s));
            outputs.add(EmiStack.of(f.result()));
            waterMb = f.waterMb();
        }

        @Override
        public void addWidgets(WidgetHolder w) {
            for (int i = 0; i < inputs.size(); i++) w.addSlot(inputs.get(i), (i % 2) * 18, (i / 2) * 18);
            w.addText(Component.translatable("jei.bettacraft.fertilizer_maker.water", waterMb), 0, 39, 0xFF404040, false);
            w.addTexture(dev.emi.emi.api.render.EmiTexture.EMPTY_ARROW, 64, 10);
            w.addSlot(outputs.get(0), 94, 6).large(true).recipeContext(this);
        }

        @Override
        public boolean supportsRecipeTree() {
            return false;
        }
    }

    /** M84.2 (F21 a): a canister and a bottle and what they give, with what stays in the grid. */
    public static final class CanisterPage extends BasicEmiRecipe {
        private final String note;

        /** The line under it (what stays in the grid), for the viewer smoke. */
        public String noteKey() {
            return note;
        }

        CanisterPage(EmiRecipeCategory cat, org.overengineer.bettacraft.compat.CanisterBottleInfo c, int n) {
            super(cat, BettaCraft.id("/canister_bottles/" + n), 140, 40);
            for (ItemStack s : c.inputs()) inputs.add(EmiStack.of(s));
            outputs.add(EmiStack.of(c.result()));
            note = c.noteKey();
        }

        @Override
        public void addWidgets(WidgetHolder w) {
            for (int i = 0; i < inputs.size(); i++) w.addSlot(inputs.get(i), i * 18, 0);
            w.addTexture(dev.emi.emi.api.render.EmiTexture.EMPTY_ARROW, 64, 1);
            w.addSlot(outputs.get(0), 98, 0).recipeContext(this);
            w.addText(Component.translatable(note), 0, 24, 0xFF404040, false);
        }

        @Override
        public boolean supportsRecipeTree() {
            return false;
        }
    }

    private static EmiRecipeCategory category(String id, ItemStack icon, String title) {
        return new EmiRecipeCategory(BettaCraft.id(id), EmiStack.of(icon)) {
            @Override
            public Component getName() {
                return Component.translatable(title);
            }
        };
    }

    private static EmiIngredient ingredient(SizedIngredient s) {
        return EmiIngredient.of(Ingredient.of(s.getItems()), s.count());
    }

    /** Up to four inputs in a 2x2 grid, the heat sources of the crucible, the result. */
    private static final class Simple extends BasicEmiRecipe {
        private final boolean heat;

        Simple(EmiRecipeCategory cat, ResourceLocation id, List<SizedIngredient> in, ItemStack out, boolean heat) {
            super(cat, id, 120, 38);
            this.heat = heat;
            for (SizedIngredient s : in) inputs.add(ingredient(s));
            outputs.add(EmiStack.of(out));
            if (heat) catalysts.add(EmiIngredient.of(Ingredient.of(Items.LAVA_BUCKET, Items.MAGMA_BLOCK, Items.BLAZE_ROD, Items.BLAZE_POWDER)));
        }

        @Override
        public void addWidgets(WidgetHolder w) {
            for (int i = 0; i < inputs.size(); i++) w.addSlot(inputs.get(i), (i % 2) * 18, (i / 2) * 18);
            if (heat) w.addSlot(catalysts.get(0), 43, 20).catalyst(true);
            w.addTexture(dev.emi.emi.api.render.EmiTexture.EMPTY_ARROW, 64, 10);
            w.addSlot(outputs.get(0), 94, 6).large(true).recipeContext(this);
        }
    }
}
