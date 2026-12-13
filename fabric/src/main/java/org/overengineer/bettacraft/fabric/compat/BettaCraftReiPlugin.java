package org.overengineer.bettacraft.fabric.compat;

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
public final class BettaCraftReiPlugin implements REIClientPlugin {
    static final CategoryIdentifier<Simple> CRUCIBLE = CategoryIdentifier.of("bettacraft", "crucible");
    static final CategoryIdentifier<Simple> FOOD_MAKER = CategoryIdentifier.of("bettacraft", "food_maker");

    @Override
    public void registerCategories(CategoryRegistry registry) {
        registry.add(new Category(CRUCIBLE, ModItems.CRUCIBLE.get().getDefaultInstance(), "block.bettacraft.crucible"));
        registry.add(new Category(FOOD_MAKER, ModItems.FOOD_MAKER.get().getDefaultInstance(), "block.bettacraft.food_maker"));
        registry.addWorkstations(CRUCIBLE, EntryStacks.of(ModItems.CRUCIBLE.get()));
        registry.addWorkstations(FOOD_MAKER, EntryStacks.of(ModItems.FOOD_MAKER.get()));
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
        for (var h : synced.crucible()) registry.add(new Simple(CRUCIBLE, h.value().ingredients(), h.value().result()));
        for (var h : synced.foodMaker()) registry.add(new Simple(FOOD_MAKER, h.value().ingredients(), h.value().result()));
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

    record Simple(CategoryIdentifier<Simple> category, List<EntryIngredient> inputs, List<EntryIngredient> outputs) implements Display {
        Simple(CategoryIdentifier<Simple> category, List<SizedIngredient> in, ItemStack out) {
            this(category, in.stream().map(s -> EntryIngredients.ofItemStacks(List.of(s.getItems()))).toList(), List.of(EntryIngredients.of(out)));
        }

        @Override
        public java.util.Optional<net.minecraft.resources.Identifier> getDisplayLocation() {
            return java.util.Optional.empty();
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
            return 50;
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
            w.add(Widgets.createArrow(new Point(x + 64, y + 9)));
            w.add(Widgets.createResultSlotBackground(new Point(x + 98, y + 9)));
            w.add(Widgets.createSlot(new Point(x + 98, y + 9)).entries(d.outputs().get(0)).disableBackground().markOutput());
            return w;
        }
    }
}
