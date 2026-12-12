package org.overengineer.bettacraft.client.screen;

import org.overengineer.bettacraft.config.Features;
import org.overengineer.bettacraft.config.Feature;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import org.overengineer.bettacraft.BettaCraft;
import org.overengineer.bettacraft.equipment.CabinetMenu;
import org.overengineer.bettacraft.equipment.OutletSide;

/**
 * Cabinet menu. M79.5: every cabinet under the tank in one window. The list (three rows at a time, scrolled with the wheel or the
 * bar): per cabinet its number (click: select it), its filter slot with a mark for the intake sponge, the outlet side of that
 * filter (M22.4; greyed out without a filter or air pump) and its nine storage slots. Above it the group strip: the air pumps
 * (M29.1), sumps (M49, each with the button to its chambers) and heaters / coolers of every cabinet, five cabinets a page. At the
 * top the selected cabinet: Create shaft (M41), the power of its filter (M23), the tank's energy (M66), its front and joints
 * (M44, top right); right of the inventory title how many filters of the group have an intake sponge.
 */
public class CabinetScreen extends AbstractContainerScreen<CabinetMenu> {
    private static final Identifier TEXTURE = BettaCraft.id("textures/gui/cabinet.png");
    /** M22.4: the outlet button of the first row (the dev smoke scenes click it). */
    public static final int OUTLET_X = CabinetMenu.ROW_OUTLET_X, OUTLET_Y = CabinetMenu.LIST_Y + 3, OUTLET_W = CabinetMenu.ROW_OUTLET_W, OUTLET_H = 12;
    /** M66: the stored energy under the strip of the selected cabinet. */
    private static final int ENERGY_X = 76, ENERGY_Y = CabinetMenu.DETAIL_Y + 5, ENERGY_W = CabinetMenu.WIDTH - 8 - ENERGY_X;
    /** The number button of a row. */
    public static final int SELECT_X = 7, SELECT_W = 16;
    private static final String NL = "\n";
    private final List<TankScreen.FitButton> outletButtons = new ArrayList<>(), selectButtons = new ArrayList<>(), sumpButtons = new ArrayList<>();
    private TankScreen.FitButton pagePrevious, pageNext;
    private boolean dragging;

    public CabinetScreen(CabinetMenu menu, Inventory inv, Component title) {
        super(menu, inv, title);
        imageWidth = CabinetMenu.WIDTH;
        imageHeight = CabinetMenu.height(menu.visibleRows());
        inventoryLabelX = CabinetMenu.INV_X;
        inventoryLabelY = CabinetMenu.invY(menu.visibleRows()) - 11;
    }

    @Override
    protected void init() {
        super.init();
        outletButtons.clear();
        selectButtons.clear();
        sumpButtons.clear();
        for (int r = 0; r < menu.visibleRows(); r++) {
            int row = r;
            int y = topPos + CabinetMenu.LIST_Y + r * CabinetMenu.ROW_H + 3;
            TankScreen.FitButton sel = addRenderableWidget(new TankScreen.FitButton(leftPos + SELECT_X, y, SELECT_W, 12, Component.empty(), b -> select(menu.offset() + row)));
            selectButtons.add(sel);
            outletButtons.add(addRenderableWidget(new TankScreen.FitButton(leftPos + CabinetMenu.ROW_OUTLET_X, y, CabinetMenu.ROW_OUTLET_W, 12, Component.empty(), b -> {
                int i = menu.offset() + row;
                OutletSide s = menu.outletSide(i);
                if (s == null || minecraft == null || minecraft.gameMode == null) return;
                OutletSide next = Minecraft.getInstance().hasShiftDown() ? OutletSide.byIndex((s.ordinal() + OutletSide.values().length - 1) % OutletSide.values().length) : s.next();
                minecraft.gameMode.handleInventoryButtonClick(menu.containerId, CabinetMenu.BUTTON_ROW_OUTLET0 + i * 4 + next.ordinal());
            })));
        }
        int dy = CabinetMenu.DETAIL_Y;
        powerBtn = addRenderableWidget(powerButton(leftPos + POWER_X, topPos + dy + 3, 40, 12, menu.containerId));
        driveButton = addRenderableWidget(new DriveButton(leftPos + DRIVE_X, topPos + dy - 1)); // M41
        // M44: the front of the selected cabinet (click: next, sneak + click: previous) and the joints
        frontButton = addRenderableWidget(new TankScreen.FitButton(leftPos + FRONT_X, topPos + FRONT_Y, FRONT_W, FRONT_H, Component.empty(), b -> {
            org.overengineer.bettacraft.equipment.CabinetFrontSetting f = menu.frontSetting();
            if (f == null || minecraft == null || minecraft.gameMode == null) return;
            minecraft.gameMode.handleInventoryButtonClick(menu.containerId, CabinetMenu.BUTTON_FRONT0 + (Minecraft.getInstance().hasShiftDown() ? f.previous() : f.next()).ordinal());
        }));
        jointButton = addRenderableWidget(new JointButton(leftPos + JOINT_X, topPos + FRONT_Y));
        // M49: the group strip: right of each sump the button that opens its chambers; M79.5: the pager of the strip
        for (int k = 0; k < CabinetMenu.GROUP_PAGE; k++) {
            int col = k;
            TankScreen.FitButton b = addRenderableWidget(new TankScreen.FitButton(leftPos + CabinetMenu.SUMP_X + k * CabinetMenu.SUMP_STEP + 18,
                    topPos + CabinetMenu.GROUP_Y + 3, 11, 12, Component.translatable("gui.bettacraft.cabinet.sump_open"), btn -> {
                int i = menu.pageCabinet(col);
                if (i >= 0 && minecraft != null && minecraft.gameMode != null) minecraft.gameMode.handleInventoryButtonClick(menu.containerId, CabinetMenu.BUTTON_SUMP0 + i);
            }));
            b.setTooltip(Tooltip.create(Component.translatable("gui.bettacraft.cabinet.sump_open.tooltip")));
            sumpButtons.add(b);
        }
        int py = topPos + CabinetMenu.HEATER_Y + 3;
        pagePrevious = addRenderableWidget(new TankScreen.FitButton(leftPos + CabinetMenu.PAGER_X, py, 12, 12, Component.literal("<"), b -> page(menu.page() - 1)));
        pageNext = addRenderableWidget(new TankScreen.FitButton(leftPos + CabinetMenu.WIDTH - 8 - 12, py, 12, 12, Component.literal(">"), b -> page(menu.page() + 1)));
        pagePrevious.setTooltip(Tooltip.create(Component.translatable("gui.bettacraft.cabinet.page.tooltip")));
        pageNext.setTooltip(Tooltip.create(Component.translatable("gui.bettacraft.cabinet.page.tooltip")));
        shownRows = null;
        shownFront = null; // a new button (also after a language change)
        updateRows();
    }

    /** Selects cabinet {@code i} (the strip above the list shows it). */
    private void select(int i) {
        if (minecraft == null || minecraft.gameMode == null || !menu.selectLocally(i)) return;
        minecraft.gameMode.handleInventoryButtonClick(menu.containerId, CabinetMenu.BUTTON_SELECT0 + i);
    }

    /** M79.5: shows page {@code p} of the group strip. */
    private void page(int p) {
        if (minecraft == null || minecraft.gameMode == null || !menu.pageLocally(p)) return;
        minecraft.gameMode.handleInventoryButtonClick(menu.containerId, CabinetMenu.BUTTON_PAGE0 + menu.page());
    }

    /** Dev smoke test only: shows a page of the group strip as the player would. */
    public void pageForTest(int p) {
        page(p);
    }

    /** Shows the list from row {@code row} on. */
    private void scrollTo(int row) {
        if (minecraft == null || minecraft.gameMode == null || !menu.scrollLocally(row)) return;
        minecraft.gameMode.handleInventoryButtonClick(menu.containerId, CabinetMenu.BUTTON_SCROLL0 + menu.offset());
        updateRows();
    }

    /** Dev smoke test only: the panel's corner (NeoForge's getGuiLeft / getGuiTop on both loaders). */
    public int leftForTest() {
        return leftPos;
    }

    public int topForTest() {
        return topPos;
    }

    /** Dev smoke test only: scrolls or selects as the player would. */
    public void scrollForTest(int row) {
        scrollTo(row);
    }

    public void selectForTest(int i) {
        select(i);
    }

    // ------------------------------------------------------------------ the rows

    private String shownRows;

    /** Labels, tooltips and state of the row buttons from the menu's synced values. */
    private void updateRows() {
        StringBuilder key = new StringBuilder().append(menu.offset()).append('/').append(menu.selected());
        for (int r = 0; r < menu.visibleRows(); r++) key.append('/').append(menu.info(menu.offset() + r));
        String k = key.toString();
        if (k.equals(shownRows)) return;
        shownRows = k;
        boolean many = menu.size() > 1;
        for (int r = 0; r < outletButtons.size(); r++) {
            int i = menu.offset() + r;
            int info = menu.info(i);
            TankScreen.FitButton sel = selectButtons.get(r);
            sel.visible = many;
            sel.setMessage(Component.literal(String.valueOf(i + 1)).withStyle(i == menu.selected() ? ChatFormatting.YELLOW : ChatFormatting.WHITE));
            BlockPos p = menu.position(i);
            sel.setTooltip(Tooltip.create(Component.translatable("gui.bettacraft.cabinet.select", i + 1, p.getX(), p.getY(), p.getZ())
                    .append(NL).append(Component.translatable("gui.bettacraft.cabinet.select.tooltip").withStyle(ChatFormatting.GRAY))));
            TankScreen.FitButton out = outletButtons.get(r);
            OutletSide s = menu.outletSide(i);
            out.visible = s != null;
            if (s == null) continue;
            boolean used = (info & (CabinetMenu.INFO_FILTER | CabinetMenu.INFO_AIR_PUMP)) != 0;
            out.active = used;
            out.setMessage(Component.translatable("gui.bettacraft.cabinet.outlet", Component.translatable(s.translationKey())));
            MutableComponent tip = Component.translatable("gui.bettacraft.cabinet.outlet.of", i + 1).append(NL)
                    .append(Component.translatable("gui.bettacraft.cabinet.outlet.tooltip").withStyle(ChatFormatting.GRAY));
            if (!used) tip.append(NL).append(Component.translatable("gui.bettacraft.cabinet.outlet.no_filter").withStyle(ChatFormatting.GOLD));
            out.setTooltip(Tooltip.create(tip));
        }
    }

    // ------------------------------------------------------------------ M44 front

    /** M44: right of the title: the front button and the joint switch (of the selected cabinet). */
    public static final int FRONT_W = 96, FRONT_H = 12, JOINT_W = 12, JOINT_X = CabinetMenu.WIDTH - 8 - JOINT_W, FRONT_X = JOINT_X - 1 - FRONT_W, FRONT_Y = 3;
    private TankScreen.FitButton frontButton;
    private JointButton jointButton;
    private org.overengineer.bettacraft.equipment.CabinetFrontSetting shownFront;

    private void updateFront() {
        if (frontButton == null) return;
        org.overengineer.bettacraft.equipment.CabinetFrontSetting f = menu.frontSetting();
        frontButton.visible = f != null;
        jointButton.visible = f != null;
        if (f == null || f == shownFront) return;
        shownFront = f;
        frontButton.setMessage(Component.translatable("gui.bettacraft.cabinet.front", Component.translatable(f.translationKey() + ".short")));
        frontButton.setTooltip(Tooltip.create(Component.translatable("gui.bettacraft.cabinet.front", Component.translatable(f.translationKey()))
                .append(NL).append(Component.translatable("gui.bettacraft.cabinet.front.tooltip").withStyle(ChatFormatting.GRAY))));
    }

    /** M44: a small switch with a picture of two doors: a dark joint between them while the joints are on. */
    private final class JointButton extends net.minecraft.client.gui.components.Button {
        private Boolean shown;

        JointButton(int x, int y) {
            super(x, y, JOINT_W, FRONT_H, Component.translatable("gui.bettacraft.cabinet.joints"), b -> {
                if (minecraft == null || minecraft.gameMode == null) return;
                minecraft.gameMode.handleInventoryButtonClick(menu.containerId, CabinetMenu.BUTTON_JOINTS);
            }, DEFAULT_NARRATION);
        }

        @Override
        protected void extractContents(GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTick) { // M52b
            boolean on = menu.joints();
            if (shown == null || shown != on) {
                shown = on;
                setTooltip(Tooltip.create(Component.translatable(on ? "gui.bettacraft.cabinet.joints.on" : "gui.bettacraft.cabinet.joints.off")
                        .append(NL).append(Component.translatable("gui.bettacraft.cabinet.joints.tooltip").withStyle(ChatFormatting.GRAY))));
            }
            extractDefaultSprite(g); // the picture instead of the label
            int x = getX() + 3, y = getY() + 3, w = getWidth() - 6, h = getHeight() - 6;
            g.fill(x, y, x + w, y + h, 0xFFB08A58); // two doors in planks colour
            if (on) g.fill(x + w / 2, y, x + w / 2 + 1, y + h, 0xFF2A2320); // the joint
            else g.fill(x + w / 2, y + h / 2 - 1, x + w / 2 + 1, y + h / 2 + 1, 0xFF6A5236); // only the handles
        }

    }

    // ------------------------------------------------------------------ M41 Create shaft

    /** M41: at the left of the selected cabinet's strip: the side of the Create shaft (Create's shaft icon; click: next side, sneak: back). */
    public static final int DRIVE_X = 8, DRIVE_S = 18, POWER_X = DRIVE_X + DRIVE_S + 4;
    private DriveButton driveButton;

    private final class DriveButton extends net.minecraft.client.gui.components.Button {
        private org.overengineer.bettacraft.equipment.DriveSide shown;
        private boolean allowed = true;

        DriveButton(int x, int y) {
            super(x, y, DRIVE_S, DRIVE_S, Component.empty(), b -> {
                if (minecraft == null || minecraft.gameMode == null) return;
                minecraft.gameMode.handleInventoryButtonClick(menu.containerId, Minecraft.getInstance().hasShiftDown() ? CabinetMenu.BUTTON_DRIVE_PREVIOUS : CabinetMenu.BUTTON_DRIVE_NEXT);
            }, DEFAULT_NARRATION);
        }

        void update() {
            org.overengineer.bettacraft.equipment.DriveSide s = menu.driveSide();
            visible = s != null;
            boolean ok = menu.driveAllowed();
            if (s == null || (s == shown && ok == allowed)) return;
            shown = s;
            allowed = ok;
            Component side = Component.translatable(s.translationKey());
            MutableComponent tip = Component.translatable("gui.bettacraft.cabinet.drive", side);
            tip.append(NL).append(Component.translatable("gui.bettacraft.cabinet.drive.tooltip").withStyle(ChatFormatting.GRAY));
            if (!ok) tip.append(NL).append(Component.translatable("gui.bettacraft.cabinet.drive.not_allowed").withStyle(ChatFormatting.RED));
            setTooltip(Tooltip.create(tip));
            setMessage(Component.translatable("gui.bettacraft.cabinet.drive", side));
        }

        @Override
        protected void extractContents(GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTick) { // M52b
            extractDefaultSprite(g); // the picture instead of the label
            if (shown == null) return;
            net.minecraft.world.item.Item shaft = net.minecraft.core.registries.BuiltInRegistries.ITEM.getValue(
                    Identifier.fromNamespaceAndPath("create", "shaft"));
            g.item(new ItemStack(shaft), getX() + 1, getY() + 1);
            g.nextStratum(); // M52b: above the item (the GUI draws in strata since 1.21.6)
            if (shown == org.overengineer.bettacraft.equipment.DriveSide.NONE) {
                g.fill(getX() + 1, getY() + 1, getX() + DRIVE_S - 1, getY() + DRIVE_S - 1, 0x99404040); // greyed: no shaft
            } else {
                String letter = Component.translatable(shown.translationKey() + ".short").getString();
                g.text(font, letter, getX() + DRIVE_S - 1 - font.width(letter), getY() + DRIVE_S - 9, allowed ? 0xFFFFFFFF : 0xFFFF5555, true);
            }
        }

    }

    private TankScreen.FitButton powerBtn;

    /** M23: the power regulator button of the selected cabinet's filter: click +10 %, sneak + click -10 % (tooltip explains). */
    private TankScreen.FitButton powerButton(int x, int y, int w, int h, int containerId) {
        TankScreen.FitButton b = new TankScreen.FitButton(x, y, w, h, Component.empty(), btn -> {
            if (minecraft == null || minecraft.gameMode == null) return;
            minecraft.gameMode.handleInventoryButtonClick(containerId, Minecraft.getInstance().hasShiftDown() ? CabinetMenu.BUTTON_POWER_DOWN : CabinetMenu.BUTTON_POWER_UP);
        });
        b.setTooltip(Tooltip.create(Component.translatable("gui.bettacraft.regulator.button_tooltip")));
        b.visible = Features.enabled(Feature.POWER_REGULATOR);
        return b;
    }

    @Override
    protected void containerTick() {
        super.containerTick();
        updateRows();
        updateFront();
        if (driveButton != null) driveButton.update();
    }

    // ------------------------------------------------------------------ scrolling

    private int trackTop() {
        return topPos + CabinetMenu.LIST_Y;
    }

    private int trackHeight() {
        return menu.visibleRows() * CabinetMenu.ROW_H;
    }

    private boolean scrolls() {
        return menu.size() > menu.visibleRows();
    }

    private boolean overList(double mx, double my) {
        return mx >= leftPos && mx < leftPos + imageWidth && my >= trackTop() && my < trackTop() + trackHeight();
    }

    private boolean overBar(double mx, double my) {
        int x = leftPos + CabinetMenu.SCROLL_X;
        return scrolls() && mx >= x && mx < x + CabinetMenu.SCROLL_W && my >= trackTop() && my < trackTop() + trackHeight();
    }

    private void dragTo(double my) {
        int rows = menu.size() - menu.visibleRows();
        double t = (my - trackTop() - thumbHeight() / 2.0) / Math.max(1, trackHeight() - thumbHeight());
        scrollTo((int) Math.round(Math.max(0, Math.min(1, t)) * rows));
    }

    private int thumbHeight() {
        return Math.max(10, trackHeight() * menu.visibleRows() / Math.max(1, menu.size()));
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        if (scrolls() && overList(mouseX, mouseY) && scrollY != 0) {
            scrollTo(menu.offset() + (scrollY > 0 ? -1 : 1));
            return true;
        }
        return super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
    }

    @Override
    public boolean mouseClicked(net.minecraft.client.input.MouseButtonEvent event, boolean doubleClick) {
        double mouseX = event.x(), mouseY = event.y();
        int button = event.button();
        if (button == 0 && overBar(mouseX, mouseY)) {
            dragging = true;
            dragTo(mouseY);
            return true;
        }
        return super.mouseClicked(event, doubleClick);
    }

    @Override
    public boolean mouseDragged(net.minecraft.client.input.MouseButtonEvent event, double dragX, double dragY) {
        double mouseX = event.x(), mouseY = event.y();
        if (dragging) {
            dragTo(mouseY);
            return true;
        }
        return super.mouseDragged(event, dragX, dragY);
    }

    @Override
    public boolean mouseReleased(net.minecraft.client.input.MouseButtonEvent event) {
        dragging = false;
        return super.mouseReleased(event);
    }

    // ------------------------------------------------------------------ drawing

    private static void slotFrame(GuiGraphicsExtractor g, int x, int y) {
        g.fill(x, y, x + 18, y + 18, 0xFF373737);
        g.fill(x + 1, y + 1, x + 18, y + 18, 0xFFFFFFFF);
        g.fill(x + 1, y + 1, x + 17, y + 17, 0xFF8B8B8B);
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTick) {
        super.extractBackground(g, mouseX, mouseY, partialTick);
        TankScreen.panel(g, leftPos, topPos, imageWidth, imageHeight);
        // M79.5: the group strip: air pumps, sumps, heaters / coolers of the cabinets of the page
        int gy = topPos + CabinetMenu.GROUP_Y, hy = topPos + CabinetMenu.HEATER_Y;
        g.fill(leftPos + 6, gy - 3, leftPos + CabinetMenu.WIDTH - 6, gy - 2, 0xFF9A9A9A);
        for (int k = 0; k < CabinetMenu.GROUP_PAGE; k++) {
            if (menu.pageCabinet(k) < 0) continue;
            int px = leftPos + CabinetMenu.PUMP_X + k * 18;
            slotFrame(g, px - 1, gy - 1);
            if (!menu.getSlot(CabinetMenu.AIR_PUMP0 + k).hasItem()) g.blit(net.minecraft.client.renderer.RenderPipelines.GUI_TEXTURED, TEXTURE, px, gy, 220, 50, 16, 16, 256, 256);
            if (menu.getSlot(CabinetMenu.SUMP0 + k).isActive()) {
                int sx = leftPos + CabinetMenu.SUMP_X + k * CabinetMenu.SUMP_STEP;
                slotFrame(g, sx - 1, gy - 1);
                if (!menu.getSlot(CabinetMenu.SUMP0 + k).hasItem()) g.fill(sx + 2, gy + 5, sx + 14, gy + 13, 0x557AA8C0); // a hint of water
            }
            for (int h = 0; h < 2; h++) {
                int hx = leftPos + CabinetMenu.HEATER_X + (k * 2 + h) * 18;
                slotFrame(g, hx - 1, hy - 1);
                if (!menu.getSlot(CabinetMenu.HEATER0 + k * 2 + h).hasItem()) g.blit(net.minecraft.client.renderer.RenderPipelines.GUI_TEXTURED, TEXTURE, hx, hy, 220, 18, 16, 16, 256, 256);
                // M79.6: a place the group has no filter for (2 per external filter) is greyed out
                if (!menu.heaterPlaceAllowed(k, h)) g.fill(hx, hy, hx + 16, hy + 16, 0xB0606060);
            }
        }
        // the list
        for (int r = 0; r < menu.visibleRows(); r++) {
            int i = menu.offset() + r;
            int y = topPos + CabinetMenu.LIST_Y + r * CabinetMenu.ROW_H;
            if (i == menu.selected() && menu.size() > 1) g.fill(leftPos + 5, y, leftPos + CabinetMenu.SCROLL_X - 2, y + CabinetMenu.ROW_H, 0xFFE8D9A8); // the selected row
            slotFrame(g, leftPos + CabinetMenu.ROW_FILTER_X - 1, y);
            if (!menu.getSlot(CabinetMenu.ROW0 + r * CabinetMenu.PER_ROW).hasItem()) g.blit(net.minecraft.client.renderer.RenderPipelines.GUI_TEXTURED, TEXTURE, leftPos + CabinetMenu.ROW_FILTER_X, y + 1, 220, 34, 16, 16, 256, 256);
            for (int c = 0; c < 9; c++) slotFrame(g, leftPos + CabinetMenu.STORAGE_X - 1 + c * 18, y);
        }
        if (scrolls()) {
            int x = leftPos + CabinetMenu.SCROLL_X, top = trackTop(), h = trackHeight();
            g.fill(x, top, x + CabinetMenu.SCROLL_W, top + h, 0xFF373737);
            int th = thumbHeight();
            int ty = top + (int) Math.round((h - th) * menu.offset() / (double) Math.max(1, menu.size() - menu.visibleRows()));
            g.fill(x + 1, ty, x + CabinetMenu.SCROLL_W - 1, ty + th, 0xFFC6C6C6);
            g.fill(x + 1, ty, x + CabinetMenu.SCROLL_W - 2, ty + 1, 0xFFFFFFFF);
            g.fill(x + 1, ty + th - 1, x + CabinetMenu.SCROLL_W - 1, ty + th, 0xFF555555);
        }
        for (int r = 0; r < 4; r++) for (int c = 0; c < 9; c++) slotFrame(g, leftPos + CabinetMenu.INV_X - 1 + c * 18,
                topPos + CabinetMenu.invY(menu.visibleRows()) - 1 + r * 18 + (r == 3 ? 4 : 0));
    }

    @Override
    protected void extractLabels(GuiGraphicsExtractor g, int mouseX, int mouseY) {
        // M44: the title leaves room for the front button (long names are cut)
        boolean room = frontButton != null && frontButton.visible;
        String t = room ? font.plainSubstrByWidth(title.getString(), FRONT_X - titleLabelX - 2) : title.getString();
        g.text(font, t, titleLabelX, titleLabelY, org.overengineer.bettacraft.client.ClientCompat.textColor(0x404040), false);
        g.text(font, playerInventoryTitle, inventoryLabelX, inventoryLabelY, org.overengineer.bettacraft.client.ClientCompat.textColor(0x404040), false);
        EnergyRow.draw(g, font, ENERGY_X, ENERGY_Y, ENERGY_W, menu.energy()); // M66
        // M79.5: the page of the group strip
        if (menu.pages() > 1) {
            String pg = (menu.page() + 1) + "/" + menu.pages();
            int mid = (CabinetMenu.PAGER_X + 12 + CabinetMenu.WIDTH - 8 - 12) / 2;
            g.text(font, pg, mid - font.width(pg) / 2, CabinetMenu.HEATER_Y + 5, org.overengineer.bettacraft.client.ClientCompat.textColor(0x404040), false);
        }
        int filters = menu.filters();
        if (filters == 0 && menu.size() == 1) return; // one cabinet without a filter: nothing to count
        Component info = filters == 0 ? Component.translatable("gui.bettacraft.cabinet.no_filters")
                : Component.translatable("gui.bettacraft.cabinet.sponges", menu.sponged(), filters);
        g.pose().pushMatrix();
        int ix = inventoryLabelX + font.width(playerInventoryTitle) + 8, infoRoom = CabinetMenu.WIDTH - 8 - ix;
        float s = Math.min(0.75F, infoRoom / (float) Math.max(1, font.width(info)));
        g.pose().translate(ix + infoRoom - font.width(info) * s, inventoryLabelY + 1);
        g.pose().scale(s, s);
        g.text(font, info, 0, 0, filters > 0 && menu.sponged() < filters ? 0xFF8A5A00 : 0xFF404040, false);
        g.pose().popMatrix();
    }

    @Override
    protected void extractTooltip(GuiGraphicsExtractor g, int mouseX, int mouseY) {
        super.extractTooltip(g, mouseX, mouseY);
        if (hoveredSlot == null || !menu.getCarried().isEmpty()) return;
        int i = hoveredSlot.index;
        if (hoveredSlot.hasItem()) return;
        boolean rowFilter = i >= CabinetMenu.ROW0 && i < menu.player0() && (i - CabinetMenu.ROW0) % CabinetMenu.PER_ROW == 0;
        // M79.5: a slot of the group strip says whose cabinet it is
        int col = i < CabinetMenu.SUMP0 ? i - CabinetMenu.AIR_PUMP0 : i < CabinetMenu.HEATER0 ? i - CabinetMenu.SUMP0
                : i < CabinetMenu.ROW0 ? (i - CabinetMenu.HEATER0) / 2 : -1;
        String key = i < CabinetMenu.SUMP0 ? "gui.bettacraft.cabinet.air_pump.tooltip"
                : i < CabinetMenu.HEATER0 ? "gui.bettacraft.cabinet.sump.tooltip"
                : i < CabinetMenu.ROW0 ? "gui.bettacraft.cabinet.heaters.tooltip"
                : rowFilter ? "gui.bettacraft.cabinet.filter" : null;
        if (key == null) return;
        MutableComponent tip = Component.translatable(key);
        if (i >= CabinetMenu.HEATER0 && i < CabinetMenu.ROW0) tip = heaterTip(col, (i - CabinetMenu.HEATER0) % 2); // M79.6
        if (col >= 0 && menu.size() > 1) tip = Component.translatable("gui.bettacraft.cabinet.selected", menu.pageCabinet(col) + 1)
                .withStyle(ChatFormatting.YELLOW).append(NL).append(tip.withStyle(ChatFormatting.WHITE));
        g.setTooltipForNextFrame(font, font.split(tip, 180), mouseX, mouseY);
    }

    /**
     * M79.6: the tooltip of an empty heater place: what it does and how many of the group's places (2 per external filter) are
     * used; a greyed place says why it takes nothing.
     */
    private MutableComponent heaterTip(int col, int h) {
        int places = menu.heaterPlaces(), used = menu.heaterCount();
        if (menu.heaterPlaceAllowed(col, h)) return Component.translatable("gui.bettacraft.cabinet.heaters.tooltip", used, places);
        if (places == 0) return Component.translatable("gui.bettacraft.cabinet.heaters.no_filter").withStyle(ChatFormatting.GOLD);
        return Component.translatable("gui.bettacraft.cabinet.heaters.no_place", menu.filters(), used, places).withStyle(ChatFormatting.GOLD);
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTick) {
        updateRows();
        updateFront();
        if (driveButton != null) driveButton.update();
        for (int k = 0; k < sumpButtons.size(); k++) {
            int c = menu.pageCabinet(k);
            sumpButtons.get(k).visible = c >= 0 && menu.hasSump(c) && org.overengineer.bettacraft.equipment.Sump.enabled();
        }
        if (pagePrevious != null) {
            pagePrevious.visible = pageNext.visible = menu.pages() > 1;
            pagePrevious.active = menu.page() > 0;
            pageNext.active = menu.page() < menu.pages() - 1;
        }
        if (powerBtn != null) {
            powerBtn.visible = Features.enabled(Feature.POWER_REGULATOR) && menu.hasFilter();
            powerBtn.setMessage(Component.literal(menu.power() * 10 + "%"));
        }
        super.extractRenderState(g, mouseX, mouseY, partialTick);
        // M79.5: the intake sponge on the filters of the rows (a small sponge at the slot's corner)
        ItemStack sponge = new ItemStack(org.overengineer.bettacraft.registry.ModItems.INTAKE_SPONGE.get());
        for (int r = 0; r < menu.visibleRows(); r++) {
            int info = menu.info(menu.offset() + r);
            if ((info & CabinetMenu.INFO_FILTER) == 0 || (info & CabinetMenu.INFO_SPONGE) == 0) continue;
            int x = leftPos + CabinetMenu.ROW_FILTER_X + 9, y = topPos + CabinetMenu.LIST_Y + r * CabinetMenu.ROW_H + 1;
            g.pose().pushMatrix();
            g.pose().translate(x, y);
            g.pose().scale(0.5F, 0.5F);
            g.item(sponge, 0, 0);
            g.pose().popMatrix();
        }
        renderTooltip(g, mouseX, mouseY);
        if (energyTipForTest || EnergyRow.over(mouseX - leftPos, mouseY - topPos, ENERGY_X, ENERGY_Y, ENERGY_W)) EnergyRow.tooltip(g, font, energyTipForTest ? leftPos + 10 : mouseX, energyTipForTest ? topPos + 60 : mouseY, menu.energy(), "gui.bettacraft.filter.energy_tooltip.cabinet");
    }

    private boolean energyTipForTest;

    /** Dev smoke test only: shows the tooltip of the energy row. */
    public void showEnergyTipForTest() {
        energyTipForTest = true;
    }
}
