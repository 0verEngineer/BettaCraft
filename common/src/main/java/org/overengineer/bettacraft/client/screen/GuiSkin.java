package org.overengineer.bettacraft.client.screen;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.resources.ResourceLocation;
import org.joml.Matrix4f;
import org.overengineer.bettacraft.BettaCraft;

/**
 * M84 (F8): the frames of our windows as textures. Panels, slot fields, frames, list backgrounds and separators used to be flat
 * rectangles ({@link GuiGraphics#fill}); a mod that darkens the GUI by swapping the shaders of textured draws (Dark Mode Everywhere)
 * left them light while it turned their text white. Drawn here as textures they darken with the vanilla windows. Without such a
 * mod the pixels are the same as the rectangles' (the sprites of {@code tools/assetgen/gui_skin.py} are drawn with the same
 * rectangles; {@link #fill} tints a white texture). Gauges, coloured marks and hover highlights stay {@code fill} on purpose.
 * No dependency and no detection of any mod.
 */
public final class GuiSkin {
    private static final ResourceLocation WHITE = BettaCraft.id("textures/gui/skin_white.png");
    private static final ResourceLocation PANEL = BettaCraft.id("skin/panel");
    private static final ResourceLocation PANEL_FLAT = BettaCraft.id("skin/panel_flat");
    private static final ResourceLocation SLOT = BettaCraft.id("skin/slot");
    private static final ResourceLocation SLOT_FLAT = BettaCraft.id("skin/slot_flat");

    private GuiSkin() {}

    /** A rectangle like {@link GuiGraphics#fill(int, int, int, int, int)}, drawn as a tinted texture. */
    public static void fill(GuiGraphics g, int x0, int y0, int x1, int y1, int argb) {
        if (x0 > x1) {
            int t = x0;
            x0 = x1;
            x1 = t;
        }
        if (y0 > y1) {
            int t = y0;
            y0 = y1;
            y1 = t;
        }
        if (x0 == x1 || y0 == y1) return;
        g.flush(); // what fill and the text queued before is drawn first (the order of the rectangles stays as it was)
        Matrix4f m = g.pose().last().pose();
        RenderSystem.setShaderTexture(0, WHITE);
        RenderSystem.setShader(GameRenderer::getPositionTexColorShader);
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        BufferBuilder b = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX_COLOR);
        b.addVertex(m, x0, y0, 0).setUv(0F, 0F).setColor(argb);
        b.addVertex(m, x0, y1, 0).setUv(0F, 1F).setColor(argb);
        b.addVertex(m, x1, y1, 0).setUv(1F, 1F).setColor(argb);
        b.addVertex(m, x1, y0, 0).setUv(1F, 0F).setColor(argb);
        BufferUploader.drawWithShader(b.buildOrThrow());
        RenderSystem.disableBlend();
    }

    /** The vanilla-style panel (black rounded outline, white light edge, grey face, dark shadow edge), {@code w x h} at x, y. */
    public static void panel(GuiGraphics g, int x, int y, int w, int h) {
        sprite(g, PANEL, x, y, w, h);
    }

    /** The flat device panel: grey face, 1 px white top and left edge, 1 px dark bottom and right edge. */
    public static void flatPanel(GuiGraphics g, int x, int y, int w, int h) {
        sprite(g, PANEL_FLAT, x, y, w, h);
    }

    /** The vanilla slot field ({@code size} square, usually 18) at x, y. */
    public static void slot(GuiGraphics g, int x, int y, int size) {
        sprite(g, SLOT, x, y, size, size);
    }

    /** The slot field of the device windows (the corners top right and bottom left grey), {@code size} square at x, y. */
    public static void flatSlot(GuiGraphics g, int x, int y, int size) {
        sprite(g, SLOT_FLAT, x, y, size, size);
    }

    private static void sprite(GuiGraphics g, ResourceLocation id, int x, int y, int w, int h) {
        if (w <= 0 || h <= 0) return;
        g.blitSprite(id, x, y, w, h);
    }
}
