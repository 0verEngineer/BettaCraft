package org.overengineer.bettacraft.client.screen;

import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import org.overengineer.bettacraft.platform.network.PacketDistributor;
import org.overengineer.bettacraft.filter.FilterMedium;
import org.overengineer.bettacraft.filter.FilterPumpHeadBlockEntity;
import org.overengineer.bettacraft.filter.MultiblockFilter;
import org.overengineer.bettacraft.network.RegulatorPayload;

/**
 * M24: the multiblock external filter (opened on its pump head or a part): size, problem, the tank it cleans, flow,
 * cleaning, every chamber's medium with its dirt, and the power regulator.
 */
public class MultiblockFilterScreen extends Screen {
    private static final int W = 280, H = 214;
    private final BlockPos pos;
    private int left, top;

    public MultiblockFilterScreen(BlockPos pos) {
        super(Component.translatable("block.bettacraft.filter_pump_head"));
        this.pos = pos;
    }

    private FilterPumpHeadBlockEntity be() {
        Minecraft mc = Minecraft.getInstance();
        return mc.level != null && mc.level.getBlockEntity(pos) instanceof FilterPumpHeadBlockEntity h ? h : null;
    }

    @Override
    protected void init() {
        left = (width - W) / 2;
        top = (height - H) / 2;
        // M66: the percentage sits between the two buttons with room to spare (it overlapped them at 100 %)
        addRenderableWidget(Button.builder(Component.literal("-"), b -> PacketDistributor.sendToServer(new RegulatorPayload(pos, -1, true)))
                .bounds(left + W - 90, top + 6, 20, 14).build());
        addRenderableWidget(Button.builder(Component.literal("+"), b -> PacketDistributor.sendToServer(new RegulatorPayload(pos, 1, true)))
                .bounds(left + W - 26, top + 6, 20, 14).build());
    }

    @Override
    public void tick() {
        Minecraft mc = Minecraft.getInstance();
        if (be() == null || mc.player == null || mc.player.distanceToSqr(net.minecraft.world.phys.Vec3.atCenterOf(pos)) > 100) onClose();
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTick) {
        super.extractRenderState(g, mouseX, mouseY, partialTick);
        linkTip = null;
        FilterPumpHeadBlockEntity h = be();
        if (h == null) return;
        int x = left + 10, y = top + 8;
        g.text(font, title, x, y, org.overengineer.bettacraft.client.ClientCompat.textColor(0xFFFFFF));
        g.centeredText(font, Component.literal(h.power() * 10 + " %"), left + W - 48, top + 9, org.overengineer.bettacraft.client.ClientCompat.textColor(0xFFE0E0E0));
        y += 16;
        MultiblockFilter.Problem p = h.problem();
        if (p != MultiblockFilter.Problem.NONE) {
            // M68 part E: wrapped (the short circuit warning is longer than the window)
            for (var line : font.split(Component.translatable("gui.bettacraft.mb_filter.problem." + p.name().toLowerCase(java.util.Locale.ROOT),
                    MultiblockFilter.maxChambers()).withStyle(ChatFormatting.GOLD), W - 20)) {
                g.text(font, line, x, y, org.overengineer.bettacraft.client.ClientCompat.textColor(0xFFFFFF));
                y += 10;
            }
            y += 2;
        }
        g.text(font, Component.translatable("gui.bettacraft.mb_filter.size", h.chambers(), h.inlets(), h.outlets()), x, y, 0xFFE0E0E0);
        y += 12;
        // M72: the pond heater and cooler segments (a seventh is not counted), and the ponds the filter runs for
        Component heat = h.heaterCount() + h.coolerCount() == 0 ? Component.translatable("gui.bettacraft.mb_filter.heaters_none").withStyle(ChatFormatting.GRAY)
                : Component.translatable("gui.bettacraft.mb_filter.heaters", h.heaterCount(), h.heatBlocks(), h.coolerCount(), h.coolBlocks())
                .withStyle(h.segmentsOff() ? ChatFormatting.GRAY : ChatFormatting.GOLD);
        for (var line : font.split(heat, W - 20)) {
            g.text(font, line, x, y, org.overengineer.bettacraft.client.ClientCompat.textColor(0xFFFFFF));
            y += 10;
        }
        y += 2;
        if (h.segmentsOff() && h.heaterCount() + h.coolerCount() > 0) {
            g.text(font, Component.translatable("gui.bettacraft.mb_filter.segments_off").withStyle(ChatFormatting.GRAY), x, y, org.overengineer.bettacraft.client.ClientCompat.textColor(0xFFFFFF));
            y += 12;
        }
        if (!h.ignoredSegments().isEmpty()) {
            for (var line : font.split(Component.translatable("gui.bettacraft.mb_filter.segments_ignored", h.ignoredSegments().size(), MultiblockFilter.MAX_SEGMENTS)
                    .withStyle(ChatFormatting.RED), W - 20)) {
                g.text(font, line, x, y, org.overengineer.bettacraft.client.ClientCompat.textColor(0xFFFFFF));
                y += 10;
            }
            y += 2;
        }
        if (h.heatNoPower()) {
            g.text(font, Component.translatable("gui.bettacraft.mb_filter.heat_no_power").withStyle(ChatFormatting.RED), x, y, org.overengineer.bettacraft.client.ClientCompat.textColor(0xFFFFFF));
            y += 12;
        }
        for (var pl : h.pondLinks()) {
            String at = pl.pump().getX() + " " + pl.pump().getY() + " " + pl.pump().getZ();
            for (var line : font.split(Component.translatable("gui.bettacraft.mb_filter.pond", at, pl.percent(), Math.round(pl.clean()), Math.round(pl.heat() + pl.cool()))
                    .withStyle(ChatFormatting.GREEN), W - 20)) {
                g.text(font, line, x, y, org.overengineer.bettacraft.client.ClientCompat.textColor(0xFFFFFF));
                y += 10;
            }
        }
        if (!h.pondLinks().isEmpty()) y += 2;
        // M66: with several tanks listed below, say how many (the single tank line only for the old one-tank filter)
        var tanks = h.tanks();
        if (tanks.size() > 1) {
            g.text(font, Component.translatable("gui.bettacraft.mb_filter.tanks_header", tanks.size()).withStyle(ChatFormatting.GREEN), x, y, org.overengineer.bettacraft.client.ClientCompat.textColor(0xFFFFFF));
            y += 12;
        } else if (tanks.isEmpty() && h.pondLinks().isEmpty()) {
            Component tank = h.servedTank() == null ? Component.translatable("gui.bettacraft.mb_filter.no_tank").withStyle(ChatFormatting.GOLD)
                    : Component.translatable("gui.bettacraft.mb_filter.tank", org.overengineer.bettacraft.util.Places.of(h.servedTank())).withStyle(ChatFormatting.GREEN);
            for (var line : font.split(tank, W - 20)) {
                g.text(font, line, x, y, org.overengineer.bettacraft.client.ClientCompat.textColor(0xFFFFFF));
                y += 10;
            }
            y += 2;
        }
        g.text(font, Component.translatable("gui.bettacraft.mb_filter.flow", h.flow(), Math.round(h.cleanBlocks())).withStyle(ChatFormatting.AQUA), x, y, org.overengineer.bettacraft.client.ClientCompat.textColor(0xFFFFFF));
        y += 12;
        if (h.lineLimit() >= 0) { // M68: the lines carry at most what their weakest pipes carry
            for (var line : font.split(Component.translatable("gui.bettacraft.mb_filter.line_limit", h.lineLimit()).withStyle(ChatFormatting.DARK_AQUA), W - 20)) {
                g.text(font, line, x, y, org.overengineer.bettacraft.client.ClientCompat.textColor(0xFFFFFF));
                y += 10;
            }
        }
        // M40: every tank of the filter (A1: its share by water volume), or why the filter does not work for it
        if (h.retrofit() && tanks.stream().anyMatch(t -> t.status().warning())) {
            g.text(font, Component.translatable("gui.bettacraft.mb_filter.retrofit").withStyle(ChatFormatting.RED), x, y, org.overengineer.bettacraft.client.ClientCompat.textColor(0xFFFFFF));
            y += 11;
        }
        for (int i = 0; i < tanks.size() && i < 4; i++) {
            var t = tanks.get(i);
            String at = t.tank().getX() + " " + t.tank().getY() + " " + t.tank().getZ();
            Component line = t.status() == MultiblockFilter.LinkStatus.OK
                    ? Component.translatable("gui.bettacraft.mb_filter.link", at, t.percent(), t.flow(), Math.round(t.clean())).withStyle(ChatFormatting.GREEN)
                    : Component.translatable("gui.bettacraft.mb_filter.link_off", at, Component.translatable("gui.bettacraft.mb_filter.link." + t.status().key()))
                    .withStyle(t.status().warning() ? ChatFormatting.RED : ChatFormatting.GOLD);
            g.text(font, line, x, y, org.overengineer.bettacraft.client.ClientCompat.textColor(0xFFFFFF));
            // M66: what the numbers of the line mean
            if (mouseX >= x && mouseX < left + W - 10 && mouseY >= y - 1 && mouseY < y + 9 || tipForTest && i == 0) {
                linkTip = t.status() == MultiblockFilter.LinkStatus.OK
                        ? List.of(Component.translatable("gui.bettacraft.mb_filter.link_tip", Math.round(t.clean()), t.blocks(), t.percent(), t.flow()))
                        : List.of(Component.translatable("gui.bettacraft.mb_filter.link_tip_off", Component.translatable("gui.bettacraft.mb_filter.link." + t.status().key())));
            }
            y += 10;
        }
        if (tanks.size() > 4) {
            g.text(font, Component.translatable("gui.bettacraft.mb_filter.more_tanks", tanks.size() - 4).withStyle(ChatFormatting.GRAY), x, y, org.overengineer.bettacraft.client.ClientCompat.textColor(0xFFFFFF));
            y += 10;
        }
        y += 6;
        int[] m = h.media();
        int col = 0;
        for (int i = 0; i < m.length && i < 16; i++) {
            FilterMedium md = FilterMedium.values()[Math.max(0, Math.min(FilterMedium.values().length - 1, m[i] / 1000))];
            int dirt = m[i] % 1000;
            int cx = x + col * 132, cy = y + (i / 2) * 11;
            Component name = Component.translatable("gui.bettacraft.mb_filter.medium." + md.getSerializedName());
            Component line = md == FilterMedium.NONE ? Component.translatable("gui.bettacraft.mb_filter.chamber_empty", i + 1)
                    : Component.translatable(md.cleanable() ? "gui.bettacraft.mb_filter.chamber_dirt" : "gui.bettacraft.mb_filter.chamber_used", i + 1, name, dirt);
            ChatFormatting c = md == FilterMedium.NONE ? ChatFormatting.DARK_GRAY : dirt >= 80 ? ChatFormatting.RED : dirt >= 40 ? ChatFormatting.GOLD : ChatFormatting.GRAY;
            g.text(font, line.copy().withStyle(c), cx, cy, org.overengineer.bettacraft.client.ClientCompat.textColor(0xFFFFFF));
            col = 1 - col;
        }
        int hy = top + H + 4;
        for (var line : font.split(Component.translatable("gui.bettacraft.mb_filter.hint").withStyle(ChatFormatting.GRAY), W)) {
            g.text(font, line, left + (W - font.width(line)) / 2, hy, org.overengineer.bettacraft.client.ClientCompat.textColor(0xA0A0A0));
            hy += 10;
        }
        if (linkTip != null) {
            List<net.minecraft.util.FormattedCharSequence> lines = new java.util.ArrayList<>();
            for (Component c : linkTip) lines.addAll(font.split(c, 220));
            g.setTooltipForNextFrame(font, lines, tipForTest ? left + 20 : mouseX, tipForTest ? top + 150 : mouseY);
        }
    }

    @Nullable
    private List<Component> linkTip;
    private boolean tipForTest;

    /** Dev smoke test only: shows the tooltip of the first tank row. */
    public void showTipForTest() {
        tipForTest = true;
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTick) {
        super.extractBackground(g, mouseX, mouseY, partialTick);
        GuiSkin.fill(g, left, top, left + W, top + H, 0xE0101418);
        g.outline(left, top, W, H, 0xFF6080A0);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
