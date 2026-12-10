package org.overengineer.bettacraft.compat;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.DyeColor;
import org.junit.jupiter.api.Test;
import org.overengineer.bettacraft.tank.TankStyle;

class RecipeViewerSubtypesTest {
    private static final ResourceLocation GLASS = ResourceLocation.parse("minecraft:glass");
    private static final ResourceLocation TINTED = ResourceLocation.parse("minecraft:tinted_glass");

    @Test
    void textured_and_clean_tanks_differ() {
        assertNotEquals(RecipeViewerSubtypes.tankKey(GLASS, TankStyle.TEXTURED), RecipeViewerSubtypes.tankKey(GLASS, TankStyle.CLEAN));
    }

    @Test
    void a_tank_without_style_is_textured() {
        assertEquals(RecipeViewerSubtypes.tankKey(GLASS, TankStyle.TEXTURED), RecipeViewerSubtypes.tankKey(GLASS, null));
    }

    @Test
    void the_glass_makes_a_subtype() {
        assertNotEquals(RecipeViewerSubtypes.tankKey(GLASS, TankStyle.TEXTURED), RecipeViewerSubtypes.tankKey(TINTED, TankStyle.TEXTURED));
    }

    @Test
    void cabinets_differ_by_wood() {
        assertNotEquals(RecipeViewerSubtypes.cabinetKey(ResourceLocation.parse("minecraft:oak_planks")),
                RecipeViewerSubtypes.cabinetKey(ResourceLocation.parse("minecraft:stone_bricks")));
    }

    @Test
    void lights_differ_by_colour_and_white_is_plain() {
        assertEquals(RecipeViewerSubtypes.NONE, RecipeViewerSubtypes.lightKey(DyeColor.WHITE));
        assertEquals(RecipeViewerSubtypes.NONE, RecipeViewerSubtypes.lightKey(null));
        assertNotEquals(RecipeViewerSubtypes.lightKey(DyeColor.RED), RecipeViewerSubtypes.lightKey(DyeColor.BLUE));
        assertNotEquals(RecipeViewerSubtypes.NONE, RecipeViewerSubtypes.lightKey(DyeColor.RED));
    }
}
