package org.overengineer.bettacraft.client.screen;

import java.util.ArrayList;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.overengineer.bettacraft.network.FilterLinkPayload;
import org.overengineer.bettacraft.platform.client.RenderLevelStageEvent;
import org.overengineer.bettacraft.platform.network.PacketDistributor;

/**
 * M62: the choice of the tank an external filter feeds (sneak-right-click on the filter). One button per tank in reach: its
 * name, position, side and how far below it the filter stands; the current one is marked. The tank under the mouse (else the
 * current one) is outlined in the world behind the screen; after a choice the outline stays a few seconds.
 */
public final class FilterLinkScreen extends Screen {
    private static final int W = 260, ROW = 22;
    private final FilterLinkPayload data;
    private final List<Button> rows = new ArrayList<>();
    /** The last screen opened (smoke scenes press its buttons). */
    @Nullable
    public static FilterLinkScreen last;
    private int hovered = -1;

    /** The outline drawn in the world (client thread). */
    @Nullable
    private static AABB outline, wallBox;
    private static long outlineUntil;

    public FilterLinkScreen(FilterLinkPayload data) {
        super(Component.translatable("gui.bettacraft.filter_link.title"));
        this.data = data;
        last = this;
    }

    /** The server sent the tanks in reach. */
    public static void accept(FilterLinkPayload p) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.gui.screen() == null) mc.gui.setScreen(new FilterLinkScreen(p));
    }

    private int height() {
        return 44 + data.options().size() * ROW + 28;
    }

    /** In the upper part of the window: the tanks in the middle of the view stay visible with their outline. */
    private int top() {
        return Math.max(4, Math.min(height / 12, height - height() - 4));
    }

    @Override
    protected void init() {
        rows.clear();
        int left = (width - W) / 2, top = top();
        for (int i = 0; i < data.options().size(); i++) {
            int idx = i;
            Button b = Button.builder(label(i), x -> choose(idx)).bounds(left + 10, top + 36 + i * ROW, W - 20, 20).build();
            rows.add(addRenderableWidget(b));
        }
        addRenderableWidget(Button.builder(Component.translatable("gui.cancel"), x -> onClose())
                .bounds(left + W / 2 - 50, top + height() - 26, 100, 20).build());
    }

    private Component label(int i) {
        FilterLinkPayload.Option o = data.options().get(i);
        Direction side = side(o);
        Component where = Component.translatable(o.below() == 0 ? "gui.bettacraft.filter_link.beside" : "gui.bettacraft.filter_link.below",
                Component.translatable("gui.bettacraft.filter_link.dir." + side.getSerializedName()), o.below());
        Component line = Component.translatable("gui.bettacraft.filter_link.option", org.overengineer.bettacraft.util.Places.of(o.name(), o.tank()), where);
        return i == data.chosen() ? Component.literal("> ").append(line) : line;
    }

    /** The side of the filter the tank is on. */
    private Direction side(FilterLinkPayload.Option o) {
        BlockPos f = data.filter();
        int dx = o.wall().getX() - f.getX(), dz = o.wall().getZ() - f.getZ();
        return Direction.getApproximateNearest(dx, 0, dz);
    }

    /** Chooses option {@code i} (smoke scenes call it too). */
    public void choose(int i) {
        if (i < 0 || i >= data.options().size()) return;
        PacketDistributor.sendToServer(new FilterLinkPayload(data.filter(), data.options(), i));
        show(data.options().get(i), 60);
        onClose();
    }

    private static void show(FilterLinkPayload.Option o, int ticks) {
        outline = new AABB(o.tank().getX(), o.tank().getY(), o.tank().getZ(), o.tank().getX() + o.sizeX(), o.tank().getY() + o.sizeY(), o.tank().getZ() + o.sizeZ()).inflate(0.02);
        wallBox = new AABB(o.wall()).inflate(0.03);
        Minecraft mc = Minecraft.getInstance();
        outlineUntil = mc.level == null ? 0 : mc.level.getGameTime() + ticks;
    }

    /** M76 (U8): the player left the world: no outline or screen of it stays (the next world's time is another). */
    public static void forget() {
        outline = null;
        wallBox = null;
        outlineUntil = 0;
        last = null;
    }

    /** Smoke scenes: shows the outline of option {@code i} as if the mouse were over it. */
    public void hover(int i) {
        hovered = i;
    }

    @Override
    public void tick() {
        int over = hovered;
        if (over < 0) {
            for (int i = 0; i < rows.size(); i++) if (rows.get(i).isHovered()) over = i;
        }
        if (over < 0) over = data.chosen();
        if (over >= 0 && over < data.options().size()) show(data.options().get(over), 2);
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTick) {
        // no blur: the outlined tank in the world stays visible
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTick) {
        int left = (width - W) / 2, top = top();
        GuiSkin.fill(g, left, top, left + W, top + height(), 0xD0101820);
        g.outline(left, top, W, height(), 0xFF6A8CA8);
        g.centeredText(font, title, width / 2, top + 8, org.overengineer.bettacraft.client.ClientCompat.textColor(0xFFFFFF));
        g.centeredText(font, Component.translatable("gui.bettacraft.filter_link.help"), width / 2, top + 21, org.overengineer.bettacraft.client.ClientCompat.textColor(0xA0B0C0));
        super.extractRenderState(g, mouseX, mouseY, partialTick);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    /** Draws the outline of the tank under the mouse (or just chosen) in the world. */
    public static void onRenderStage(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_TRANSLUCENT_BLOCKS || outline == null) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.level.getGameTime() > outlineUntil) {
            outline = null;
            return;
        }
        Vec3 cam = event.getCamera().position();
        var ps = event.getPoseStack();
        var buffers = org.overengineer.bettacraft.client.render.ImmediateBuffers.shared();
        float w = mc.getWindow().getAppropriateLineWidth();
        ps.pushPose();
        ps.translate(-cam.x, -cam.y, -cam.z);
        var lines = net.minecraft.client.renderer.rendertype.RenderTypes.lines();
        box(ps, buffers.getBuffer(lines), outline, net.minecraft.util.ARGB.colorFromFloat(1F, 0.3F, 0.95F, 1F), w);
        if (wallBox != null) box(ps, buffers.getBuffer(lines), wallBox, net.minecraft.util.ARGB.colorFromFloat(1F, 1F, 0.85F, 0.2F), w);
        ps.popPose();
        buffers.endBatch(lines);
    }

    /** The edges of a box as lines (26.x has no LevelRenderer.renderLineBox). */
    private static void box(com.mojang.blaze3d.vertex.PoseStack ps, com.mojang.blaze3d.vertex.VertexConsumer vc, AABB b, int color, float width) {
        com.mojang.blaze3d.vertex.PoseStack.Pose pose = ps.last();
        net.minecraft.world.phys.shapes.Shapes.create(b.move(-b.minX, -b.minY, -b.minZ)).forAllEdges((x1, y1, z1, x2, y2, z2) -> {
            org.joml.Vector3f n = new org.joml.Vector3f((float) (x2 - x1), (float) (y2 - y1), (float) (z2 - z1)).normalize();
            vc.addVertex(pose, (float) (x1 + b.minX), (float) (y1 + b.minY), (float) (z1 + b.minZ)).setColor(color).setNormal(pose, n).setLineWidth(width);
            vc.addVertex(pose, (float) (x2 + b.minX), (float) (y2 + b.minY), (float) (z2 + b.minZ)).setColor(color).setNormal(pose, n).setLineWidth(width);
        });
    }

    /** GameTests / smoke: the options shown. */
    public FilterLinkPayload data() {
        return data;
    }
}
