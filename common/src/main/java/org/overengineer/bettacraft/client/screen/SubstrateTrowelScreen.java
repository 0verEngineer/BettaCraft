package org.overengineer.bettacraft.client.screen;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import org.overengineer.bettacraft.BettaCraft;
import org.overengineer.bettacraft.tank.interior.SubstrateCost;
import org.overengineer.bettacraft.tank.interior.trowel.SubstrateTrowelMenu;
import org.overengineer.bettacraft.tank.interior.trowel.TrowelData;

/**
 * M75: the substrate trowel's menu: five link slots with a weight each ("-" / "+", shift: by 10) and the share of the floor
 * each gets, the mode button (click: next, shift-click: back) and a short hint; the player's inventory below. Hovering a link
 * slot tells the block, its weight and share, how many are in the inventory and the trowel's credit of it.
 */
public class SubstrateTrowelScreen extends AbstractContainerScreen<SubstrateTrowelMenu> {
    private static final Identifier TEXTURE = BettaCraft.id("textures/gui/trowel.png");
    /** The frame of a link slot (18 x 18) in the texture. */
    private static final int FRAME_U = 180, FRAME_V = 0;
    private final List<Button> minus = new ArrayList<>(), plus = new ArrayList<>();
    private Button mode;

    public SubstrateTrowelScreen(SubstrateTrowelMenu menu, Inventory inv, Component title) {
        super(menu, inv, title, SubstrateTrowelMenu.WIDTH, SubstrateTrowelMenu.HEIGHT);
        inventoryLabelX = SubstrateTrowelMenu.INV_X;
        inventoryLabelY = SubstrateTrowelMenu.INV_Y - 11;
    }

    @Override
    protected void init() {
        super.init();
        minus.clear();
        plus.clear();
        for (int i = 0; i < SubstrateTrowelMenu.LINKS; i++) {
            int slot = i, x = leftPos + SubstrateTrowelMenu.linkX(i) - 7;
            minus.add(addRenderableWidget(Button.builder(Component.literal("-"), b -> press(slot, false)).bounds(x, topPos + 40, 10, 10).build()));
            plus.add(addRenderableWidget(Button.builder(Component.literal("+"), b -> press(slot, true)).bounds(x + 20, topPos + 40, 10, 10).build()));
            minus.get(i).setTooltip(Tooltip.create(Component.translatable("gui.bettacraft.trowel.weight_minus")));
            plus.get(i).setTooltip(Tooltip.create(Component.translatable("gui.bettacraft.trowel.weight_plus")));
        }
        mode = addRenderableWidget(Button.builder(Component.empty(), b -> button(Minecraft.getInstance().hasShiftDown() ? SubstrateTrowelMenu.BUTTON_MODE_BACK : SubstrateTrowelMenu.BUTTON_MODE_NEXT))
                .bounds(leftPos + 8, topPos + 61, 78, 14).build());
        mode.setTooltip(Tooltip.create(Component.translatable("gui.bettacraft.trowel.mode.tooltip")));
    }

    private void press(int slot, boolean up) {
        int op = (up ? 1 : 0) + (Minecraft.getInstance().hasShiftDown() ? 2 : 0);
        button(SubstrateTrowelMenu.BUTTON_WEIGHT + slot * 4 + op);
    }

    private void button(int id) {
        if (minecraft != null && minecraft.gameMode != null) minecraft.gameMode.handleInventoryButtonClick(menu.containerId, id);
    }

    private int total() {
        int t = 0;
        for (int i = 0; i < SubstrateTrowelMenu.LINKS; i++) t += menu.weight(i);
        return t;
    }

    @Override
    protected void containerTick() {
        super.containerTick();
        for (int i = 0; i < SubstrateTrowelMenu.LINKS; i++) {
            boolean on = !menu.linked(i).isEmpty() && menu.weight(i) > 0;
            minus.get(i).visible = on;
            plus.get(i).visible = on;
            minus.get(i).active = menu.weight(i) > TrowelData.MIN_WEIGHT;
            plus.get(i).active = menu.weight(i) < TrowelData.MAX_WEIGHT;
        }
        mode.setMessage(Component.translatable("gui.bettacraft.trowel.mode", Component.translatable(menu.mode().key())));
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTick) {
        super.extractBackground(g, mouseX, mouseY, partialTick);
        g.blit(net.minecraft.client.renderer.RenderPipelines.GUI_TEXTURED, TEXTURE, leftPos, topPos, 0, 0, imageWidth, imageHeight, 256, 256);
        for (int i = 0; i < SubstrateTrowelMenu.LINKS; i++) {
            g.blit(net.minecraft.client.renderer.RenderPipelines.GUI_TEXTURED, TEXTURE, leftPos + SubstrateTrowelMenu.linkX(i) - 1, topPos + SubstrateTrowelMenu.LINK_Y - 1, FRAME_U, FRAME_V, 18, 18, 256, 256);
        }
    }

    @Override
    protected void extractLabels(GuiGraphicsExtractor g, int mouseX, int mouseY) {
        super.extractLabels(g, mouseX, mouseY);
        int total = total();
        for (int i = 0; i < SubstrateTrowelMenu.LINKS; i++) {
            int cx = SubstrateTrowelMenu.linkX(i) + 8;
            if (menu.linked(i).isEmpty()) continue;
            String w = Integer.toString(menu.weight(i));
            small(g, w, cx, 42, 0x404040, true);
            small(g, Math.round(100F * menu.weight(i) / Math.max(1, total)) + "%", cx, 53, 0x606060, true);
        }
        // the hint right of the mode button and under it, small and grey
        Component hint = Component.translatable(menu.linked(0).isEmpty() ? "gui.bettacraft.trowel.hint_empty" : "gui.bettacraft.trowel.hint");
        List<FormattedCharSequence> lines = font.split(hint, (int) ((imageWidth - 98) / 0.75F));
        g.pose().pushMatrix();
        g.pose().translate(90F, 62F);
        g.pose().scale(0.75F, 0.75F);
        int y = 0;
        for (FormattedCharSequence l : lines) {
            if (y > 9) break;
            g.text(font, l, 0, y, org.overengineer.bettacraft.client.ClientCompat.textColor(0x505050), false);
            y += 9;
        }
        g.pose().popMatrix();
        List<FormattedCharSequence> drag = font.split(Component.translatable("gui.bettacraft.trowel.drag"), (int) ((imageWidth - 16) / 0.75F));
        g.pose().pushMatrix();
        g.pose().translate(8F, 79F);
        g.pose().scale(0.75F, 0.75F);
        y = 0;
        for (FormattedCharSequence l : drag) {
            if (y > 2 * 9) break;
            g.text(font, l, 0, y, org.overengineer.bettacraft.client.ClientCompat.textColor(0x606060), false);
            y += 9;
        }
        g.pose().popMatrix();
    }

    private void small(GuiGraphicsExtractor g, String s, int cx, int y, int color, boolean center) {
        g.pose().pushMatrix();
        g.pose().translate((float) cx, (float) y);
        g.pose().scale(0.75F, 0.75F);
        g.text(font, s, center ? -font.width(s) / 2 : 0, 0, org.overengineer.bettacraft.client.ClientCompat.textColor(color), false);
        g.pose().popMatrix();
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTick) {
        super.extractRenderState(g, mouseX, mouseY, partialTick);
    }

    @Override
    protected void extractTooltip(GuiGraphicsExtractor g, int mouseX, int mouseY) {
        for (int i = 0; i < SubstrateTrowelMenu.LINKS; i++) {
            int x = leftPos + SubstrateTrowelMenu.linkX(i), y = topPos + SubstrateTrowelMenu.LINK_Y;
            if (mouseX >= x - 1 && mouseX < x + 17 && mouseY >= y - 1 && mouseY < y + 17) {
                List<FormattedCharSequence> lines = new ArrayList<>();
                for (Component c : linkTooltip(i)) lines.add(c.getVisualOrderText());
                g.setTooltipForNextFrame(font, lines, mouseX, mouseY);
                return;
            }
        }
        super.extractTooltip(g, mouseX, mouseY);
    }

    /** What hovering link slot {@code i} tells (with a block on the cursor: whether it can be linked). */
    public List<Component> linkTooltip(int i) {
        List<Component> out = new ArrayList<>();
        ItemStack carried = menu.getCarried();
        if (!carried.isEmpty()) {
            if (SubstrateTrowelMenu.linkable(carried)) out.add(Component.translatable("gui.bettacraft.trowel.link_this", carried.getHoverName()).withStyle(ChatFormatting.GREEN));
            else out.add(Component.translatable("gui.bettacraft.trowel.not_substrate", carried.getHoverName()).withStyle(ChatFormatting.RED));
            return out;
        }
        ItemStack linked = menu.linked(i);
        if (linked.isEmpty()) {
            out.add(Component.translatable("gui.bettacraft.trowel.slot_empty").withStyle(ChatFormatting.GRAY));
            return out;
        }
        out.add(linked.getHoverName());
        int total = total();
        out.add(Component.translatable("gui.bettacraft.trowel.slot_weight", menu.weight(i), Math.round(100F * menu.weight(i) / Math.max(1, total))).withStyle(ChatFormatting.GRAY));
        int have = 0;
        if (minecraft != null && minecraft.player != null) {
            Inventory inv = minecraft.player.getInventory();
            for (int k = 0; k < inv.getContainerSize(); k++) if (inv.getItem(k).is(linked.getItem())) have += inv.getItem(k).getCount();
        }
        out.add(Component.translatable("gui.bettacraft.trowel.slot_stock", have).withStyle(have > 0 ? ChatFormatting.GRAY : ChatFormatting.GOLD));
        if (linked.getItem() instanceof BlockItem bi) {
            int credit = TrowelData.of(menu.trowel()).credit(BuiltInRegistries.BLOCK.getKey(bi.getBlock()));
            if (credit > 0) out.add(Component.translatable("gui.bettacraft.trowel.slot_credit", SubstrateCost.text(credit)).withStyle(ChatFormatting.DARK_GREEN));
        }
        out.add(Component.translatable("gui.bettacraft.trowel.slot_remove").withStyle(ChatFormatting.DARK_GRAY));
        return out;
    }
}
