package org.overengineer.bettacraft.client.screen;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import org.overengineer.bettacraft.equipment.FilterHeaters;
import org.overengineer.bettacraft.filter.FilterHeatersMenu;

/**
 * M72: the six heater slots of a multiblock filter: the slots, what they heat and cool together (water blocks) and a hint that
 * they work for every pond and tank of the filter, shared by water volume; the player inventory below.
 */
public class FilterHeatersScreen extends AbstractContainerScreen<FilterHeatersMenu> {
    public FilterHeatersScreen(FilterHeatersMenu menu, Inventory inv, Component title) {
        super(menu, inv, title, FilterHeatersMenu.WIDTH, FilterHeatersMenu.HEIGHT);
        inventoryLabelX = FilterHeatersMenu.INV_X;
        inventoryLabelY = FilterHeatersMenu.INV_Y - 11;
    }

    @Override
    protected void init() {
        super.init();
        titleLabelX = (imageWidth - font.width(title)) / 2;
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTick) {
        super.extractBackground(g, mouseX, mouseY, partialTick);
        TankScreen.panel(g, leftPos, topPos, imageWidth, imageHeight);
        for (int i = 0; i < menu.slots.size(); i++) {
            var s = menu.getSlot(i);
            slot(g, leftPos + s.x - 1, topPos + s.y - 1, i < FilterHeaters.MULTIBLOCK_SLOTS);
        }
    }

    /** A vanilla-style slot frame (an amber tint for the heater slots). */
    private static void slot(GuiGraphicsExtractor g, int x, int y, boolean heater) {
        g.fill(x, y, x + 18, y + 18, 0xFF373737);
        g.fill(x + 1, y + 1, x + 18, y + 18, 0xFFFFFFFF);
        g.fill(x + 1, y + 1, x + 17, y + 17, heater ? 0xFF9A8A78 : 0xFF8B8B8B);
    }

    @Override
    protected void extractLabels(GuiGraphicsExtractor g, int mouseX, int mouseY) {
        super.extractLabels(g, mouseX, mouseY);
        int y = FilterHeatersMenu.SLOT_Y + 22;
        Component sum = Component.translatable("gui.bettacraft.mb_filter.heaters_sum", menu.heatBlocks(), menu.coolBlocks());
        drawCentered(g, sum, y, 0x404040);
        y += 11;
        for (var l : font.split(Component.translatable("gui.bettacraft.mb_filter.heaters_hint"), imageWidth - 16)) {
            if (y + 9 > FilterHeatersMenu.INV_Y - 12) break;
            g.text(font, l, (imageWidth - font.width(l)) / 2, y, org.overengineer.bettacraft.client.ClientCompat.textColor(0x606060), false);
            y += 9;
        }
    }

    private void drawCentered(GuiGraphicsExtractor g, Component c, int y, int color) {
        g.text(font, c, (imageWidth - font.width(c)) / 2, y, org.overengineer.bettacraft.client.ClientCompat.textColor(color), false);
    }
}
