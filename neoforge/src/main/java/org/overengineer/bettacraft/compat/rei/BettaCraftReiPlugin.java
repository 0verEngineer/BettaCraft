package org.overengineer.bettacraft.compat.rei;

import java.util.ArrayList;
import java.util.List;
import me.shedaniel.math.Point;
import me.shedaniel.math.Rectangle;
import me.shedaniel.rei.api.client.gui.Renderer;
import me.shedaniel.rei.api.client.gui.widgets.Widget;
import me.shedaniel.rei.api.client.gui.widgets.Widgets;
import me.shedaniel.rei.api.client.plugins.REIClientPlugin;
import me.shedaniel.rei.api.client.registry.category.CategoryRegistry;
import me.shedaniel.rei.api.client.registry.display.DisplayCategory;
import me.shedaniel.rei.api.client.registry.display.DisplayRegistry;
import me.shedaniel.rei.api.common.category.CategoryIdentifier;
import me.shedaniel.rei.api.common.display.Display;
import me.shedaniel.rei.api.common.entry.EntryIngredient;
import me.shedaniel.rei.api.common.util.EntryIngredients;
import me.shedaniel.rei.api.common.util.EntryStacks;
import me.shedaniel.rei.plugin.client.BuiltinClientPlugin;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.overengineer.bettacraft.compat.info.RecipeViewerInfo;
import org.overengineer.bettacraft.platform.crafting.SizedIngredient;
import org.overengineer.bettacraft.registry.ModItems;
import org.overengineer.bettacraft.registry.ModRecipes;

/** M52: REI (Fabric): the information pages and the recipes of the crucible and the food maker, like our JEI plugin. */
public class BettaCraftReiPlugin implements REIClientPlugin {
    static final CategoryIdentifier<Simple> CRUCIBLE = CategoryIdentifier.of("bettacraft", "crucible");
    static final CategoryIdentifier<Simple> FOOD_MAKER = CategoryIdentifier.of("bettacraft", "food_maker");
    static final CategoryIdentifier<Simple> FERTILIZER_MAKER = CategoryIdentifier.of("bettacraft", "fertilizer_maker"); // M80.5
    static final CategoryIdentifier<Simple> CANISTER_BOTTLES = CategoryIdentifier.of("bettacraft", "canister_bottles"); // M84.2 (F21 a)

    @Override
    public void registerCategories(CategoryRegistry registry) {
        registry.add(new Category(CRUCIBLE, ModItems.CRUCIBLE.get().getDefaultInstance(), "block.bettacraft.crucible"));
        registry.add(new Category(FOOD_MAKER, ModItems.FOOD_MAKER.get().getDefaultInstance(), "block.bettacraft.food_maker"));
        registry.addWorkstations(CRUCIBLE, EntryStacks.of(ModItems.CRUCIBLE.get()));
        registry.addWorkstations(FOOD_MAKER, EntryStacks.of(ModItems.FOOD_MAKER.get()));
        registry.add(new Category(FERTILIZER_MAKER, ModItems.FERTILIZER_MAKER.get().getDefaultInstance(), "block.bettacraft.fertilizer_maker"));
        registry.addWorkstations(FERTILIZER_MAKER, EntryStacks.of(ModItems.FERTILIZER_MAKER.get()));
        registry.add(new Category(CANISTER_BOTTLES, ModItems.WATER_CANISTER.get().getDefaultInstance(), "jei.bettacraft.canister_bottles"));
        registry.addWorkstations(CANISTER_BOTTLES, EntryStacks.of(net.minecraft.world.item.Items.CRAFTING_TABLE), EntryStacks.of(ModItems.WATER_CANISTER.get()));
    }

    /**
     * M80.5: the "+" at the food maker and crucible recipes. REI's own simple transfer counts every ingredient once (no "2 dried
     * kelp") and needs REI on the server, so ours checks on the client and lets the server transfer
     * ({@link org.overengineer.bettacraft.compat.RecipeTransfer}), the same path as JEI and EMI.
     */
    @Override
    public void registerTransferHandlers(me.shedaniel.rei.api.client.registry.transfer.TransferHandlerRegistry registry) {
        registry.register(new MachineTransfer());
    }

    static final class MachineTransfer implements me.shedaniel.rei.api.client.registry.transfer.TransferHandler {
        /** Before REI's own handlers (called highest first): its generic one would take our displays and fill the wrong slots. */
        @Override
        public double getPriority() {
            return 100;
        }

        @Override
        public Result handle(Context ctx) {
            if (!(ctx.getDisplay() instanceof Simple d) || d.id() == null || d.category() == FERTILIZER_MAKER) return Result.createNotApplicable();
            var menu = ctx.getMenu();
            Object recipe = RecipeLookup.recipe(d.id());
            if (!org.overengineer.bettacraft.compat.RecipeTransfer.enabled() || recipe == null
                    || !org.overengineer.bettacraft.compat.RecipeTransfer.fits(menu, recipe)) {
                return Result.createNotApplicable();
            }
            var plan = org.overengineer.bettacraft.compat.RecipeTransfer.check(menu, ctx.getMinecraft().player, recipe, ctx.isStackedCrafting());
            if (!plan.ok()) {
                List<EntryIngredient> missing = new ArrayList<>();
                for (int i : plan.missing()) if (i < d.inputs().size()) missing.add(d.inputs().get(i));
                return Result.createFailed(Component.translatable("error.rei.not.enough.materials")).tooltipMissing(missing);
            }
            if (!ctx.isActuallyCrafting()) return Result.createSuccessful();
            ctx.getMinecraft().gui.setScreen(ctx.getContainerScreen());
            org.overengineer.bettacraft.compat.RecipeTransfer.request(menu, d.id(), ctx.isStackedCrafting());
            return Result.createSuccessful();
        }
    }

    /** M62: the tank menu grows with the screen beyond its slot frame: REI keeps clear of the whole panel. */
    @Override
    public void registerExclusionZones(me.shedaniel.rei.api.client.registry.screen.ExclusionZones zones) {
        zones.register(org.overengineer.bettacraft.client.screen.TankScreen.class, screen -> {
            int[] p = screen.panelBounds();
            return List.of(new Rectangle(p[0], p[1], p[2], p[3]));
        });
    }

    @Override
    public void registerDisplays(DisplayRegistry registry) {
        // M52b: clients have no recipe manager since 1.21.2: the recipes our recipe sync sent (crafting.RecipeSync)
        var synced = org.overengineer.bettacraft.crafting.RecipeSync.client();
        for (var h : synced.crucible()) registry.add(new Simple(CRUCIBLE, h.id().identifier(), h.value().ingredients(), h.value().result()));
        for (var h : synced.foodMaker()) registry.add(new Simple(FOOD_MAKER, h.id().identifier(), h.value().ingredients(), h.value().result()));
        for (var f : org.overengineer.bettacraft.compat.FertilizerMakerInfo.pages()) { // M80.5
            registry.add(new Simple(FERTILIZER_MAKER, null, f.inputs().stream().map(EntryIngredients::of).toList(), List.of(EntryIngredients.of(f.result()))));
        }
        // M84.2 (F21 a): the canister and bottles, for each water (the crafting recipe is a special one REI does not list)
        for (var c : org.overengineer.bettacraft.compat.CanisterBottleInfo.pages()) {
            registry.add(new Simple(CANISTER_BOTTLES, null, c.inputs().stream().map(EntryIngredients::of).toList(), List.of(EntryIngredients.of(c.result()))));
        }
        registerVariants(registry, synced.variants());
        for (RecipeViewerInfo.Page p : RecipeViewerInfo.pages()) {
            BuiltinClientPlugin.getInstance().registerInformation(EntryIngredients.ofItemStacks(p.stacks()), p.stacks().get(0).getHoverName(),
                    lines -> {
                        lines.add(Component.translatable(p.key()));
                        return lines;
                    });
        }
    }

    /**
     * M79.6: one crafting display per variant of the cabinet (planks), stone cabinet (stone) and tank (glass) recipes, so every
     * cabinet and tank of the list finds its recipe; REI's own display of those recipes (one result only) is hidden. 1.21.11: the
     * recipes come with our recipe sync; REI's own displays come from the server, told apart by their recipe id.
     */
    private static void registerVariants(DisplayRegistry registry, List<net.minecraft.world.item.crafting.RecipeHolder<?>> recipes) {
        java.util.Set<net.minecraft.resources.Identifier> plain = new java.util.HashSet<>();
        for (var h : recipes) {
            var layout = org.overengineer.bettacraft.compat.RecipeViewerVariants.layout(h.value(), null, null);
            if (layout == null) continue;
            net.minecraft.resources.Identifier id = h.id().identifier();
            plain.add(id);
            for (var v : layout.variants()) {
                List<EntryIngredient> in = new ArrayList<>();
                for (int i = 0; i < 9; i++) in.add(EntryIngredients.ofItemStacks(layout.slot(v, i)));
                net.minecraft.resources.Identifier vid = net.minecraft.resources.Identifier.fromNamespaceAndPath(id.getNamespace(),
                        id.getPath() + "/" + v.material().getNamespace() + "/" + v.material().getPath());
                registry.add(new me.shedaniel.rei.plugin.common.displays.crafting.DefaultCustomShapedDisplay(in, List.of(EntryIngredients.of(v.output())),
                        java.util.Optional.of(vid), 3, 3));
            }
        }
        registry.registerVisibilityPredicate((category, display) -> display instanceof me.shedaniel.rei.plugin.common.displays.crafting.DefaultCraftingDisplay
                && display.getDisplayLocation().map(plain::contains).orElse(false)
                ? dev.architectury.event.EventResult.interruptFalse() : dev.architectury.event.EventResult.pass());
    }

    /** M84.2: the line under a canister display (what stays in the grid): an empty bottle as its second input fills, else it pours. */
    public static String canisterNoteKey(List<EntryIngredient> inputs) {
        boolean fill = inputs.size() > 1 && inputs.get(1).stream().anyMatch(e -> e.getValue() instanceof ItemStack st && st.is(net.minecraft.world.item.Items.GLASS_BOTTLE));
        return fill ? "jei.bettacraft.canister_bottles.fill" : "jei.bettacraft.canister_bottles.pour";
    }

    /** {@code id}: the recipe (M80.5, the transfer sends it), null for the fertilizer maker's page. */
    record Simple(CategoryIdentifier<Simple> category, @javax.annotation.Nullable net.minecraft.resources.Identifier id,
                  List<EntryIngredient> inputs, List<EntryIngredient> outputs) implements Display {
        Simple(CategoryIdentifier<Simple> category, net.minecraft.resources.Identifier id, List<SizedIngredient> in, ItemStack out) {
            this(category, id, in.stream().map(s -> EntryIngredients.ofItemStacks(List.of(s.getItems()))).toList(), List.of(EntryIngredients.of(out)));
        }

        @Override
        public java.util.Optional<net.minecraft.resources.Identifier> getDisplayLocation() {
            return java.util.Optional.ofNullable(id);
        }

        /** Client-side displays only (made from the synced recipes, never sent by REI). */
        @Override
        public me.shedaniel.rei.api.common.display.DisplaySerializer<? extends Display> getSerializer() {
            return null;
        }

        @Override
        public List<EntryIngredient> getInputEntries() {
            return inputs;
        }

        @Override
        public List<EntryIngredient> getOutputEntries() {
            return outputs;
        }

        @Override
        public CategoryIdentifier<?> getCategoryIdentifier() {
            return category;
        }
    }

    private record Category(CategoryIdentifier<Simple> id, ItemStack icon, String title) implements DisplayCategory<Simple> {
        @Override
        public CategoryIdentifier<? extends Simple> getCategoryIdentifier() {
            return id;
        }

        @Override
        public Component getTitle() {
            return Component.translatable(title);
        }

        @Override
        public Renderer getIcon() {
            return EntryStacks.of(icon);
        }

        @Override
        public int getDisplayHeight() {
            return id == FERTILIZER_MAKER || id == CANISTER_BOTTLES ? 58 : 50;
        }

        @Override
        public List<Widget> setupDisplay(Simple d, Rectangle bounds) {
            List<Widget> w = new ArrayList<>();
            w.add(Widgets.createRecipeBase(bounds));
            int x = bounds.getCenterX() - 60, y = bounds.y + 7;
            for (int i = 0; i < d.inputs().size(); i++) {
                w.add(Widgets.createSlot(new Point(x + (i % 2) * 18, y + (i / 2) * 18)).entries(d.inputs().get(i)).markInput());
            }
            if (id == CRUCIBLE) {
                w.add(Widgets.createSlot(new Point(x + 43, y + 20)).entries(EntryIngredients.ofItemStacks(List.of(new ItemStack(Items.LAVA_BUCKET),
                        new ItemStack(Items.MAGMA_BLOCK), new ItemStack(Items.BLAZE_ROD), new ItemStack(Items.BLAZE_POWDER)))));
            }
            if (id == FERTILIZER_MAKER) { // M80.5: the water is 250 mB, not a bucket
                w.add(Widgets.createLabel(new Point(x, y + 38), Component.translatable("jei.bettacraft.fertilizer_maker.water",
                        org.overengineer.bettacraft.fertilizer.Fertilizer.BATCH_MB)).leftAligned().noShadow().color(0xFF404040, 0xFFBBBBBB));
            }
            if (id == CANISTER_BOTTLES) { // M84.2: what stays in the grid
                w.add(Widgets.createLabel(new Point(x, y + 38), Component.translatable(canisterNoteKey(d.inputs())))
                        .leftAligned().noShadow().color(0xFF404040, 0xFFBBBBBB));
            }
            w.add(Widgets.createArrow(new Point(x + 64, y + 9)));
            w.add(Widgets.createResultSlotBackground(new Point(x + 98, y + 9)));
            w.add(Widgets.createSlot(new Point(x + 98, y + 9)).entries(d.outputs().get(0)).disableBackground().markOutput());
            return w;
        }
    }
}
