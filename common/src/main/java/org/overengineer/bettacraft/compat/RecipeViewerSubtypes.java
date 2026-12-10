package org.overengineer.bettacraft.compat;

import java.util.List;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import org.overengineer.bettacraft.equipment.CabinetBlockItem;
import org.overengineer.bettacraft.equipment.TankLightItem;
import org.overengineer.bettacraft.tank.TankBlockItem;
import org.overengineer.bettacraft.tank.TankStyle;

/**
 * M79.5: which of our items are told apart by JEI, REI and EMI (their subtype interpreter / comparator / comparison all
 * call {@link #key}). Only the components that make a visibly different item are part of the key: the glass and style of a
 * tank, the wood or stone of a cabinet, the colour of a light. State-like data (animals in a bag or bucket, CO2 left in a
 * cylinder, plant growth, water values, the trowel's mode, the cabinet's outlet / drive side / front settings, culture start)
 * is not: those stacks stay one entry. Without the tank's own component the default counts (textured style, plain glass).
 */
public final class RecipeViewerSubtypes {
    /** The key of a stack without a subtype (JEI: no subtype, REI / EMI: all equal). */
    public static final String NONE = "";

    private RecipeViewerSubtypes() {}

    /** {@link #NONE} for an item without subtypes, else a stable string of the components that matter. */
    public static String key(ItemStack stack) {
        Item item = stack.getItem();
        if (item instanceof TankBlockItem) return tankKey(TankBlockItem.getGlass(stack), TankBlockItem.getStyle(stack));
        if (item instanceof CabinetBlockItem) return cabinetKey(CabinetBlockItem.getWood(stack));
        if (item instanceof TankLightItem) return lightKey(TankLightItem.colorOf(stack));
        return NONE;
    }

    /** Glass id and style; a missing style is textured ({@code null} here, as {@code stack.get} gives it). */
    public static String tankKey(ResourceLocation glass, TankStyle style) {
        return glass + "|" + (style == null ? TankStyle.TEXTURED : style).getSerializedName();
    }

    public static String cabinetKey(ResourceLocation wood) {
        return wood.toString();
    }

    /** White is the plain light (no component), so it has the same key as no colour at all. */
    public static String lightKey(DyeColor color) {
        return color == null || color == DyeColor.WHITE ? NONE : color.getName();
    }

    /** The registered items that have subtypes (what the plugins register their interpreter for). */
    public static List<Item> items() {
        return BuiltInRegistries.ITEM.stream().filter(RecipeViewerSubtypes::hasSubtypes).toList();
    }

    public static boolean hasSubtypes(Item item) {
        return item instanceof TankBlockItem || item instanceof CabinetBlockItem || item instanceof TankLightItem;
    }
}
