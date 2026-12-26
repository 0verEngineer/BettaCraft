package org.overengineer.bettacraft.client.screen;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.resources.Identifier;
import org.overengineer.bettacraft.BettaCraft;

/**
 * M84 (F8): the frames of our windows as textures. Panels, slot fields, frames, list backgrounds and separators used to be flat
 * rectangles ({@code fill}); a mod that darkens the GUI by swapping the shaders of textured draws (Dark Mode Everywhere)
 * left them light while it turned their text white. Drawn here as textures they darken with the vanilla windows. Without such a
 * mod the pixels are the same as the rectangles' (the sprites of {@code tools/assetgen/gui_skin.py} are drawn with the same
 * rectangles; {@link #fill} tints a white texture). Gauges, coloured marks and hover highlights stay {@code fill} on purpose.
 * No dependency and no detection of any mod.
 */
public final class GuiSkin {
    private static final Identifier WHITE = BettaCraft.id("textures/gui/skin_white.png");
    private static final Identifier PANEL = BettaCraft.id("skin/panel");
    private static final Identifier PANEL_FLAT = BettaCraft.id("skin/panel_flat");
    private static final Identifier SLOT = BettaCraft.id("skin/slot");
    private static final Identifier SLOT_FLAT = BettaCraft.id("skin/slot_flat");

    private GuiSkin() {}

    /** A rectangle like {@code fill}, drawn as a tinted texture. */
    public static void fill(GuiGraphicsExtractor g, int x0, int y0, int x1, int y1, int argb) {
        int ax = Math.min(x0, x1), bx = Math.max(x0, x1), ay = Math.min(y0, y1), by = Math.max(y0, y1);
        if (ax == bx || ay == by) return;
        g.blit(net.minecraft.client.renderer.RenderPipelines.GUI_TEXTURED, WHITE, ax, ay, 0F, 0F, bx - ax, by - ay, bx - ax, by - ay, argb);
    }

    /** The vanilla-style panel (black rounded outline, white light edge, grey face, dark shadow edge), {@code w x h} at x, y. */
    public static void panel(GuiGraphicsExtractor g, int x, int y, int w, int h) {
        sprite(g, PANEL, x, y, w, h);
    }

    /** The flat device panel: grey face, 1 px white top and left edge, 1 px dark bottom and right edge. */
    public static void flatPanel(GuiGraphicsExtractor g, int x, int y, int w, int h) {
        sprite(g, PANEL_FLAT, x, y, w, h);
    }

    /** The vanilla slot field ({@code size} square, usually 18) at x, y. */
    public static void slot(GuiGraphicsExtractor g, int x, int y, int size) {
        sprite(g, SLOT, x, y, size, size);
    }

    /** The slot field of the device windows (the corners top right and bottom left grey), {@code size} square at x, y. */
    public static void flatSlot(GuiGraphicsExtractor g, int x, int y, int size) {
        sprite(g, SLOT_FLAT, x, y, size, size);
    }

    private static void sprite(GuiGraphicsExtractor g, Identifier id, int x, int y, int w, int h) {
        if (w <= 0 || h <= 0) return;
        g.blitSprite(net.minecraft.client.renderer.RenderPipelines.GUI_TEXTURED, id, x, y, w, h);
    }
}
