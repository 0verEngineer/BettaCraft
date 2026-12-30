package org.overengineer.bettacraft.client.screen;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.UUID;
import javax.annotation.Nullable;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Inventory;
import org.overengineer.bettacraft.entity.betta.BettaTooltip;
import org.overengineer.bettacraft.entity.betta.LifeStage;
import org.overengineer.bettacraft.network.TankActionPayload;
import org.overengineer.bettacraft.platform.network.PacketDistributor;
import org.overengineer.bettacraft.pond.PondMenu;
import org.overengineer.bettacraft.pond.PondMenuView;
import org.overengineer.bettacraft.pond.PondStatus;
import org.overengineer.bettacraft.tank.TankCare;
import org.overengineer.bettacraft.tank.TankData;
import org.overengineer.bettacraft.tank.TankTemperature;
import org.overengineer.bettacraft.tank.menu.TankActions;

/**
 * M71 part D: the pond menu (at the pond pump): six tabs like the tank menu (overview, water, animals, breeding, devices, log),
 * drawn in code with the tank menu's panel, tab buttons and fitting buttons. Long lines wrap; a tab with more lines than room
 * scrolls with the mouse wheel. Everything comes from {@link PondMenuView}.
 */
public class PondScreen extends AbstractContainerScreen<PondMenu> {
    private static final int W = 248, H = 172, CX = 7, CY = 17, CW = 234, CH = 148, ROW = 10;
    private static final int TEXT = 0xE0E0E0, DIM = 0xA0A0A0;
    /** Width of the list of the animals tab. */
    private static final int LIST_W = 118;
    /** Width of a take-out button (the tub button of a big animal takes both). */
    private int bw;

    private enum Tab { OVERVIEW, WATER, INHABITANTS, BREEDING, DEVICES, LOG }

    private Tab tab = Tab.OVERVIEW;
    private int scroll;
    private int listScroll;
    /** M80: the scroll bars of the text tabs and of the animal list (drag the thumb, click the track; the wheel as before). */
    private final ScrollBar textBar = ScrollBar.thin(0xFF202020, 0xFF9AA4AE, 8, () -> scroll, v -> scroll = v);
    private final ScrollBar listBar = ScrollBar.thin(0xFF202020, 0xFF9AA4AE, 8, () -> listScroll, v -> listScroll = v);
    private final List<ScrollBar> bars = List.of(textBar, listBar);
    @Nullable
    private UUID selected;
    /** M85 (2, F8 b): the chosen group (species) of the animal list (null: an animal is chosen) and its limit widgets. */
    @Nullable
    private String selectedGroup;
    private net.minecraft.client.gui.components.EditBox limitBox;
    private Button limitMinus, limitPlus;
    @Nullable
    private String limitKey;
    private boolean limitDirty, limitSetting;
    private int limitRowY = -1;
    private final List<Button> tabs = new ArrayList<>();
    private Button targetDown, targetUp, bucketButton, bagButton;
    /** M74: the six side buttons of the devices tab (north, east, south, west, up, down): a click gives the side its next role. */
    private final List<Button> faceButtons = new ArrayList<>();
    private static final net.minecraft.core.Direction[] FACE_ORDER = {net.minecraft.core.Direction.NORTH, net.minecraft.core.Direction.EAST,
            net.minecraft.core.Direction.SOUTH, net.minecraft.core.Direction.WEST, net.minecraft.core.Direction.UP, net.minecraft.core.Direction.DOWN};
    /** Rows of the panel the side buttons take on the devices tab. */
    private static final int FACE_ROWS_PX = 30;
    /** The rows of the last frame of a text tab (for the scroll limits). */
    private int rowsDrawn;
    private final List<String> fitProblems = new ArrayList<>();
    @Nullable
    private List<Component> pendingTooltip;

    public PondScreen(PondMenu menu, Inventory inv, Component title) {
        super(menu, inv, title, W, H);
        inventoryLabelY = 10000;
        titleLabelY = 10000;
    }

    @Nullable
    private PondMenuView view() {
        return menu.view();
    }

    private void send(int action, int value, @Nullable UUID target) {
        send(action, value, "", target);
    }

    private void send(int action, int value, String text, @Nullable UUID target) {
        PacketDistributor.sendToServer(new TankActionPayload(menu.containerId, action, value, text, Optional.ofNullable(target)));
    }

    @Override
    protected void init() {
        super.init();
        tabs.clear();
        Tab[] order = Tab.values();
        int[] labels = new int[order.length];
        int sum = 0;
        for (int i = 0; i < order.length; i++) sum += labels[i] = font.width(tabLabel(order[i]));
        int tabsW = CW + 2;
        TankScreen.TAB_LABEL_SCALE = TankScreen.tabScale(sum, order.length, tabsW);
        int[] widths = TankScreen.tabWidths(labels, TankScreen.TAB_LABEL_SCALE, tabsW);
        int tx = leftPos + 5;
        for (int i = 0; i < order.length; i++) {
            Tab t = order[i];
            tabs.add(addRenderableWidget(new TankScreen.TabButton(tx, topPos + 3, widths[i], 13, tabLabel(t), b -> setTab(t))));
            tx += widths[i];
        }
        int x = leftPos + CX, y = topPos + CY;
        targetDown = addRenderableWidget(Button.builder(Component.literal("-"), b -> target(-1)).bounds(x + CW - 34, y + 4 + 5 * ROW - 2, 14, 12).build());
        targetUp = addRenderableWidget(Button.builder(Component.literal("+"), b -> target(1)).bounds(x + CW - 18, y + 4 + 5 * ROW - 2, 14, 12).build());
        targetDown.setTooltip(Tooltip.create(Component.translatable("gui.bettacraft.pond.target_tooltip")));
        targetUp.setTooltip(Tooltip.create(Component.translatable("gui.bettacraft.pond.target_tooltip")));
        bw = (CW - LIST_W - 8 - 12) / 2;
        bucketButton = addRenderableWidget(new TankScreen.FitButton(x + LIST_W + 4, y + CH - 18, bw, 14, Component.translatable("gui.bettacraft.pond.take_bucket"),
                b -> takeOut(false)));
        bagButton = addRenderableWidget(new TankScreen.FitButton(x + LIST_W + 8 + bw, y + CH - 18, bw, 14, Component.translatable("gui.bettacraft.pond.take_bag"),
                b -> takeOut(true)));
        bucketButton.setTooltip(Tooltip.create(Component.translatable("gui.bettacraft.pond.take_tooltip")));
        bagButton.setTooltip(Tooltip.create(Component.translatable("gui.bettacraft.pond.take_tooltip")));
        // M85 (2, F8 b): the population limit of the chosen group
        limitBox = new net.minecraft.client.gui.components.EditBox(font, x, y, 36, 12, Component.translatable("gui.bettacraft.limit.box"));
        limitBox.setMaxLength(4);
        limitBox.setHint(Component.translatable("gui.bettacraft.limit.none_short").withStyle(ChatFormatting.DARK_GRAY));
        limitBox.setResponder(s -> { // digits only (this EditBox has no filter)
            String d = s.replaceAll("[^0-9]", "");
            if (!d.equals(s)) limitBox.setValue(d);
            else if (!limitSetting) limitDirty = true;
        });
        limitBox.setTooltip(Tooltip.create(Component.translatable("gui.bettacraft.limit.tooltip")));
        addRenderableWidget(limitBox);
        limitMinus = addRenderableWidget(Button.builder(Component.literal("-"), b -> stepLimit(-1)).bounds(x, y, 14, 12).build());
        limitPlus = addRenderableWidget(Button.builder(Component.literal("+"), b -> stepLimit(1)).bounds(x, y, 14, 12).build());
        limitMinus.setTooltip(Tooltip.create(Component.translatable("gui.bettacraft.limit.step_tooltip")));
        limitPlus.setTooltip(Tooltip.create(Component.translatable("gui.bettacraft.limit.step_tooltip")));
        faceButtons.clear();
        int fw = (CW - 8 - 4) / 3;
        for (int i = 0; i < FACE_ORDER.length; i++) {
            net.minecraft.core.Direction d = FACE_ORDER[i];
            int fx = x + 4 + (i % 3) * (fw + 2), fy = y + CH - FACE_ROWS_PX + 1 + (i / 3) * 14;
            faceButtons.add(addRenderableWidget(new TankScreen.FitButton(fx, fy, fw, 13, Component.empty(), b -> faceRole(d))));
        }
        updateWidgets();
    }

    private static Component tabLabel(Tab t) {
        return Component.translatable("gui.bettacraft.tab." + t.name().toLowerCase(Locale.ROOT));
    }

    private void setTab(Tab t) {
        if (tab != t) scroll = 0;
        tab = t;
        setFocused(null);
        updateWidgets();
    }

    private void target(int dir) {
        PondMenuView v = view();
        if (v == null) return;
        float step = net.minecraft.client.Minecraft.getInstance().hasShiftDown() ? 2.0F : 0.5F;
        float t = TankTemperature.clampTarget(v.targetTemp + dir * step);
        send(TankActions.SET_TARGET, Math.round(t * 2), null);
    }

    /** M74: the next role of a pump side (shift: the one before). */
    private void faceRole(net.minecraft.core.Direction d) {
        PondMenuView v = view();
        if (v == null) return;
        org.overengineer.bettacraft.pond.PondFaceRole r = org.overengineer.bettacraft.pond.PondFaceRole.byIndex(v.faces[d.get3DDataValue()]).next(net.minecraft.client.Minecraft.getInstance().hasShiftDown());
        send(TankActions.POND_FACE_ROLE, d.get3DDataValue() * 4 + r.ordinal(), null);
    }

    private void takeOut(boolean bag) {
        PondMenuView.Animal a = selectedAnimal();
        if (a != null) send(TankActions.TAKE_OUT, bag ? 1 : 0, a.id());
    }

    @Nullable
    private PondMenuView.Animal selectedAnimal() {
        PondMenuView v = view();
        if (v == null || v.inhabitants.isEmpty()) return null;
        if (selectedGroup != null && selected == null) return null; // M85: a group is chosen
        for (PondMenuView.Animal a : v.inhabitants) if (a.id().equals(selected)) return a;
        return v.inhabitants.getFirst();
    }

    /** M85 (2, F8 b): a row of the animal list: a group header (animal null) or one animal under it. */
    private record ARow(String group, @Nullable PondMenuView.Animal animal, int count) {}

    private List<ARow> rows(PondMenuView v) {
        java.util.LinkedHashMap<String, List<PondMenuView.Animal>> by = new java.util.LinkedHashMap<>();
        for (PondMenuView.Animal a : v.inhabitants) by.computeIfAbsent(a.group().isEmpty() ? a.typeKey() : a.group(), k -> new ArrayList<>()).add(a);
        List<ARow> out = new ArrayList<>();
        for (var e : by.entrySet()) {
            out.add(new ARow(e.getKey(), null, e.getValue().size()));
            for (PondMenuView.Animal a : e.getValue()) out.add(new ARow(e.getKey(), a, 1));
        }
        return out;
    }

    private int groupCount(PondMenuView v, String key) {
        int n = 0;
        for (PondMenuView.Animal a : v.inhabitants) if (key.equals(a.group())) n++;
        return n;
    }

    private void updateLimit(@Nullable PondMenuView v) {
        if (limitBox == null) return;
        String key = v != null && v.limitOn && tab == Tab.INHABITANTS && selected == null ? selectedGroup : null;
        boolean show = key != null && limitRowY >= 0;
        if (!java.util.Objects.equals(key, limitKey)) {
            if (limitDirty) commitLimit();
            limitKey = key;
            limitDirty = false;
            if (limitBox.isFocused()) limitBox.setFocused(false);
        }
        limitBox.visible = show;
        limitMinus.visible = show;
        limitPlus.visible = show;
        if (!show) return;
        int x = leftPos + CX + LIST_W + 9, y = topPos + limitRowY;
        limitMinus.setX(x);
        limitMinus.setY(y);
        limitBox.setX(x + 16);
        limitBox.setY(y);
        limitPlus.setX(x + 54);
        limitPlus.setY(y);
        if (!limitDirty && !limitBox.isFocused()) {
            int lim = v.limit(key);
            String want = lim < 0 ? "" : String.valueOf(lim);
            if (!want.equals(limitBox.getValue())) {
                limitSetting = true;
                limitBox.setValue(want);
                limitSetting = false;
            }
        }
    }

    private int limitValue() {
        String t = limitBox.getValue().trim();
        if (t.isEmpty()) return -1;
        try {
            return Math.min(org.overengineer.bettacraft.tank.PopulationLimit.MAX, Integer.parseInt(t));
        } catch (NumberFormatException e) {
            return -1;
        }
    }

    private void commitLimit() {
        limitDirty = false;
        PondMenuView v = view();
        if (limitKey == null || v == null) return;
        int lim = limitValue();
        if (lim != v.limit(limitKey)) {
            send(TankActions.SET_GROUP_LIMIT, lim, limitKey, null);
            v.limits.remove(limitKey);
            if (lim >= 0) v.limits.put(limitKey, lim);
        }
    }

    private void stepLimit(int dir) {
        PondMenuView v = view();
        if (limitKey == null || v == null || dir == 0) return;
        int step = net.minecraft.client.Minecraft.getInstance().hasShiftDown() ? 10 : 1;
        int lim = limitValue();
        int next = lim < 0 ? (dir > 0 ? groupCount(v, limitKey) : -1) : lim + dir * step;
        if (next < 0) next = -1;
        next = Math.min(next, org.overengineer.bettacraft.tank.PopulationLimit.MAX);
        limitSetting = true;
        limitBox.setValue(next < 0 ? "" : String.valueOf(next));
        limitSetting = false;
        limitDirty = true;
        commitLimit();
    }

    @Override
    public boolean keyPressed(net.minecraft.client.input.KeyEvent event) {
        int key = event.key();
        if (limitBox != null && limitBox.isVisible() && limitBox.isFocused() && key != com.mojang.blaze3d.platform.InputConstants.KEY_ESCAPE) { // M85: typing stays in the field
            if (key == com.mojang.blaze3d.platform.InputConstants.KEY_RETURN || key == com.mojang.blaze3d.platform.InputConstants.KEY_NUMPADENTER) {
                commitLimit();
                limitBox.setFocused(false);
                return true;
            }
            limitBox.keyPressed(event);
            return true;
        }
        return super.keyPressed(event);
    }

    private void updateWidgets() {
        PondMenuView v = view();
        boolean pond = v != null && v.status == PondStatus.POND;
        boolean heat = pond && v.devicesOn && (v.heaterBlocks > 0 || v.coolerBlocks > 0);
        targetDown.visible = targetUp.visible = tab == Tab.WATER && heat && anchorY >= 0;
        if (anchorY >= 0) {
            targetDown.setY(topPos + anchorY - 2);
            targetUp.setY(topPos + anchorY - 2);
        }
        boolean faces = tab == Tab.DEVICES && v != null && v.devicesOn;
        for (int i = 0; i < faceButtons.size(); i++) {
            Button b = faceButtons.get(i);
            b.visible = faces;
            if (!faces) continue;
            net.minecraft.core.Direction d = FACE_ORDER[i];
            org.overengineer.bettacraft.pond.PondFaceRole r = org.overengineer.bettacraft.pond.PondFaceRole.byIndex(v.faces[d.get3DDataValue()]);
            int lanes = v.faceLanes[d.get3DDataValue()];
            Component dir = Component.translatable("direction.bettacraft." + d.getSerializedName());
            b.setMessage(Component.translatable("gui.bettacraft.pond.face_button", Component.translatable("gui.bettacraft.pond.face_dir." + d.getSerializedName()),
                    Component.translatable("gui.bettacraft.pond.face_short." + r.key()))
                    .withStyle(lanes > 0 ? net.minecraft.ChatFormatting.AQUA : net.minecraft.ChatFormatting.WHITE));
            b.setTooltip(Tooltip.create(Component.translatable("gui.bettacraft.pond.face_tooltip", dir, Component.translatable(r.nameKey()), lanes)
                    .append(Component.literal("\n")).append(Component.translatable("gui.bettacraft.pond.face_role." + r.key() + ".tooltip"))));
        }
        boolean animals = tab == Tab.INHABITANTS && pond && !v.inhabitants.isEmpty();
        if (selectedGroup != null && v != null && v.inhabitants.stream().noneMatch(an -> selectedGroup.equals(an.group()))) selectedGroup = null;
        updateLimit(v);
        bucketButton.visible = bagButton.visible = animals && selectedAnimal() != null;
        PondMenuView.Animal a = animals ? selectedAnimal() : null;
        if (a != null) {
            bucketButton.setMessage(Component.translatable(a.big() ? "gui.bettacraft.pond.take_tub" : "gui.bettacraft.pond.take_bucket"));
            bagButton.visible = !a.big();
            bucketButton.setWidth(a.big() ? 2 * bw + 4 : bw);
        }
    }

    @Override
    public void containerTick() {
        super.containerTick();
        if (limitDirty && limitBox != null && !limitBox.isFocused()) commitLimit(); // M85
        updateWidgets();
    }

    // ------------------------------------------------------------------ input

    @Override
    public boolean mouseScrolled(double mx, double my, double sx, double sy) {
        int d = sy > 0 ? -1 : sy < 0 ? 1 : 0;
        if (limitBox != null && limitBox.visible && mx >= limitMinus.getX() && mx < limitPlus.getX() + limitPlus.getWidth()
                && my >= limitBox.getY() && my < limitBox.getY() + limitBox.getHeight()) { // M85: the wheel on the limit
            stepLimit(-d);
            return true;
        }
        if (tab == Tab.INHABITANTS && mx < leftPos + CX + LIST_W + 4) listScroll = Math.max(0, listScroll + d);
        else scroll = Math.max(0, scroll + d);
        return true;
    }

    @Override
    public boolean mouseClicked(net.minecraft.client.input.MouseButtonEvent event, boolean doubleClick) {
        double mx = event.x(), my = event.y();
        int button = event.button();
        if (getChildAt(mx, my).isEmpty() && ScrollBar.press(bars, mx, my, button)) return true; // M80
        PondMenuView v = view();
        if (v != null && tab == Tab.INHABITANTS && button == com.mojang.blaze3d.platform.InputConstants.MOUSE_BUTTON_LEFT) {
            int lx = (int) mx - leftPos - CX, ly = (int) my - topPos - CY;
            if (lx >= 2 && lx < LIST_W + 2 && ly >= 3) {
                int row = (ly - 3) / ROW + listScroll;
                List<ARow> rows = rows(v);
                if (row >= 0 && row < rows.size() && (ly - 3) / ROW < listRows()) {
                    ARow r = rows.get(row);
                    if (r.animal() != null) {
                        selected = r.animal().id();
                        selectedGroup = null;
                    } else { // M85 (F8 b): the group and its limit
                        selected = null;
                        selectedGroup = r.group();
                    }
                    updateWidgets();
                    return true;
                }
            }
        }
        return super.mouseClicked(event, doubleClick);
    }

    @Override
    public boolean mouseDragged(net.minecraft.client.input.MouseButtonEvent event, double dx, double dy) {
        double mx = event.x(), my = event.y();
        int button = event.button();
        if (ScrollBar.drag(bars, my)) return true; // M80
        return super.mouseDragged(event, dx, dy);
    }

    @Override
    public boolean mouseReleased(net.minecraft.client.input.MouseButtonEvent event) {
        double mx = event.x(), my = event.y();
        int button = event.button();
        if (ScrollBar.release(bars)) return true; // M80
        return super.mouseReleased(event);
    }

    /** M80 dev smoke test only: the panel on the screen (x, y, w, h). */
    public int[] panelBoundsForTest() {
        return new int[]{leftPos, topPos, imageWidth, imageHeight};
    }

    /** M80 dev smoke test only: the scroll bar of the open tab that has something to scroll (null if none). */
    public ScrollBar scrollBarForTest() {
        for (ScrollBar b : bars) if (b.active()) return b;
        return null;
    }

    private static int listRows() {
        return (CH - 6) / ROW;
    }

    // ------------------------------------------------------------------ drawing

    @Override
    public void extractBackground(GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTick) {
        super.extractBackground(g, mouseX, mouseY, partialTick);
        TankScreen.panel(g, leftPos, topPos, W, H);
        int cx = leftPos + CX, cy = topPos + CY;
        GuiSkin.fill(g, cx, cy, cx + CW, cy + CH, 0xFF373737);
        GuiSkin.fill(g, cx + 1, cy + 1, cx + CW, cy + CH, 0xFFFFFFFF);
        GuiSkin.fill(g, cx + 1, cy + 1, cx + CW - 1, cy + CH - 1, 0xFF2E3339);
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTick) {
        pendingTooltip = null;
        ScrollBar.beginFrame(bars); // M80
        StatusMarkIcons.beginFrame(); // M82.1
        super.extractRenderState(g, mouseX, mouseY, partialTick);
        if (pendingTooltip != null) g.setComponentTooltipForNextFrame(font, pendingTooltip, mouseX, mouseY);
    }

    @Override
    protected void extractLabels(GuiGraphicsExtractor g, int mouseX, int mouseY) {
        fitProblems.clear();
        int before = anchorY;
        anchorY = -1;
        PondMenuView v = view();
        int mx = mouseX - leftPos, my = mouseY - topPos;
        if (v == null) {
            g.text(font, Component.translatable("gui.bettacraft.loading"), CX + 4, CY + 4, org.overengineer.bettacraft.client.ClientCompat.textColor(TEXT), false);
            return;
        }
        switch (tab) {
            case OVERVIEW -> drawRows(g, overviewRows(v));
            case WATER -> drawRows(g, waterRows(v));
            case INHABITANTS -> drawAnimals(g, v, mx, my);
            case BREEDING -> drawRows(g, lineRows(v.breeding));
            case DEVICES -> {
                bottomReserve = v.devicesOn ? FACE_ROWS_PX : 0; // M74: the side buttons below the lines
                drawRows(g, lineRows(v.devices));
                bottomReserve = 0;
            }
            case LOG -> drawRows(g, logRows(v));
        }
        if (anchorY != before) updateWidgets();
    }

    /** A line of a text tab with its colour (wrapped into rows when drawn). */
    private record Row(Component text, int color, boolean indent, boolean anchor) {
        Row(Component text, int color) {
            this(text, color, false, false);
        }

        Row(Component text, int color, boolean indent) {
            this(text, color, indent, false);
        }
    }

    /** The y (in the panel) of the row that carries the target buttons in the last frame, or -1 when it is not visible. */
    private int anchorY = -1;

    /** M74: pixels at the bottom of the panel the rows leave free (the side buttons of the devices tab). */
    private int bottomReserve;

    private void drawRows(GuiGraphicsExtractor g, List<Row> rows) {
        int width = CW - 12;
        List<FormattedCharSequence> wrapped = new ArrayList<>();
        List<Integer> colors = new ArrayList<>();
        List<Integer> indents = new ArrayList<>();
        int anchorRow = -1;
        for (Row r : rows) {
            int ind = r.indent() ? 8 : 0;
            if (r.anchor()) anchorRow = wrapped.size();
            List<FormattedCharSequence> parts = font.split(r.text(), width - ind - (r.anchor() ? 36 : 0));
            for (int i = 0; i < parts.size(); i++) {
                wrapped.add(parts.get(i));
                colors.add(r.color());
                indents.add(ind + (i > 0 ? 6 : 0));
            }
        }
        int visible = (CH - 6 - bottomReserve) / ROW;
        rowsDrawn = wrapped.size();
        scroll = Mth.clamp(scroll, 0, Math.max(0, wrapped.size() - visible));
        int x = CX + 5, y = CY + 4;
        anchorY = anchorRow >= scroll && anchorRow < scroll + visible ? y + (anchorRow - scroll) * ROW : -1;
        for (int i = 0; i < visible && i + scroll < wrapped.size(); i++) {
            int k = i + scroll;
            g.text(font, wrapped.get(k), x + indents.get(k), y + i * ROW, org.overengineer.bettacraft.client.ClientCompat.textColor(colors.get(k)), false);
        }
        scrollbar(g, wrapped.size(), visible);
    }

    private void scrollbar(GuiGraphicsExtractor g, int total, int rows) {
        textBar.layoutAndDraw(g, leftPos, topPos, CX + CW - 4, CY + 2, 2, CH - 4, total, rows, false);
    }

    private static String f1(double v) {
        return String.format(Locale.ROOT, "%.1f", v);
    }

    private static int tempColor(float t) {
        return TankTemperature.isTolerable(t) ? (TankTemperature.isOptimal(t) ? 0x80FF80 : 0xFFE080) : 0x80C8FF;
    }

    private static Component statusLine(PondMenuView v) {
        ChatFormatting c = switch (v.status) {
            case POND -> ChatFormatting.AQUA;
            case OPEN, TOO_BIG, NO_WATER -> ChatFormatting.GOLD;
            default -> ChatFormatting.YELLOW;
        };
        return Component.translatable("gui.bettacraft.pond.status." + v.status.key()).withStyle(c, ChatFormatting.BOLD);
    }

    List<Row> overviewRows(PondMenuView v) {
        List<Row> out = new ArrayList<>();
        out.add(new Row(statusLine(v), TEXT));
        String k = "gui.bettacraft.pond.";
        switch (v.status) {
            case POND -> {
                out.add(new Row(Component.translatable(k + "size", v.sizeX, v.sizeZ, v.waterBlocks, v.maxBlocks), TEXT));
                out.add(new Row(Component.translatable(k + "depth", v.depth, v.surface, v.sky), TEXT));
                MutableComponent temp = Component.translatable(k + "temp", Component.literal(f1(v.waterTemp)).withColor(tempColor(v.waterTemp)),
                        Float.isNaN(v.airTemp) ? Component.literal("-") : Component.literal(f1(v.airTemp)));
                out.add(new Row(temp, TEXT));
                int lc = v.nature && v.level < v.lowLevel ? 0xFF7070 : v.level < 80 ? 0xFFE080 : TEXT;
                out.add(new Row(Component.translatable(k + "level", f1(v.level), trend(v)), lc));
                out.add(new Row(Component.translatable(k + "animals", v.animals, f1(v.stocking), f1(v.room)), v.crowded ? 0xFFC060 : TEXT));
                if (v.crowded) out.add(new Row(Component.translatable("message.bettacraft.pond.crowded"), 0xFFC060, true));
                out.add(new Row(Component.translatable(k + "plants", v.plants), TEXT));
                if (!v.substrate.isEmpty()) {
                    MutableComponent sub = Component.empty();
                    for (int i = 0; i < v.substrate.size(); i++) {
                        if (i > 0) sub.append(", ");
                        sub.append(PondMenuView.substrateName(v.substrate.get(i)));
                    }
                    out.add(new Row(Component.translatable(k + "substrate", sub), DIM));
                }
                if (v.frozen) out.add(new Row(Component.translatable(k + "frozen", v.ice, v.surface), 0x80E0FF));
                else if (v.ice > 0) out.add(new Row(Component.translatable(k + "ice", v.ice), 0x80E0FF));
                if (v.waterBad) out.add(new Row(Component.translatable(k + "water_bad"), 0xFF7070));
                out.add(new Row(Component.translatable(k + "hint_open"), DIM));
            }
            case SECONDARY -> {
                String at = v.primary == null ? "?" : v.primary.getX() + " " + v.primary.getY() + " " + v.primary.getZ();
                out.add(new Row(Component.translatable(k + "explain.secondary", at), TEXT));
            }
            case TOO_BIG -> out.add(new Row(Component.translatable(k + "explain.too_big", v.maxBlocks), TEXT));
            default -> out.add(new Row(Component.translatable(k + "explain." + v.status.key()), TEXT));
        }
        return out;
    }

    private static Component trend(PondMenuView v) {
        String k = "gui.bettacraft.pond.trend.";
        if (!v.nature) return Component.translatable(k + "none");
        if (v.trend > 0.05) return Component.translatable(k + "rain", f1(v.trend)).withStyle(ChatFormatting.AQUA);
        if (v.trend < -0.05) return Component.translatable(k + "evaporation", f1(-v.trend)).withStyle(ChatFormatting.GOLD);
        if (v.frozen) return Component.translatable(k + "frozen");
        return Component.translatable(k + "steady");
    }

    List<Row> waterRows(PondMenuView v) {
        List<Row> out = new ArrayList<>();
        String k = "gui.bettacraft.pond.water.";
        if (v.status != PondStatus.POND) {
            out.add(new Row(statusLine(v), TEXT));
            out.add(new Row(Component.translatable("gui.bettacraft.pond.no_care"), DIM));
            return out;
        }
        int q = Math.round(v.quality * 100);
        out.add(new Row(Component.translatable(k + "quality", q), v.waterBad ? 0xFF7070 : q < 60 ? 0xFFE080 : 0x80FF80));
        int nc = v.nitrate >= v.nitrateLethal ? 0xFF7070 : v.nitrate >= v.nitrateStress ? 0xFFE080 : TEXT;
        out.add(new Row(Component.translatable(k + "nitrate", f1(v.nitrate), Math.round(v.nitrateStress)), nc));
        if (Float.isNaN(v.oxygen)) out.add(new Row(Component.translatable(k + "oxygen_off"), DIM));
        else {
            String state = v.oxygen >= org.overengineer.bettacraft.tank.TankAeration.GOOD_FROM ? "good" : v.oxygen >= org.overengineer.bettacraft.tank.TankAeration.CRITICAL_BELOW ? "low" : "critical";
            int oc = "good".equals(state) ? 0x80FF80 : "low".equals(state) ? 0xFFE080 : 0xFF7070;
            out.add(new Row(Component.translatable(k + "oxygen", f1(v.oxygen), Component.translatable(k + "oxygen." + state), f1(v.oxygenExchange)), oc));
        }
        String salt = v.salinity < 0.5 ? "fresh" : v.salinity < 20 ? "brackish" : "sea";
        out.add(new Row(Component.translatable(k + "salinity", f1(v.salinity), Component.translatable(k + "salt." + salt)), TEXT));
        out.add(new Row(Component.translatable(k + "temp", Component.literal(f1(v.waterTemp)).withColor(tempColor(v.waterTemp)),
                Float.isNaN(v.airTemp) ? Component.literal("-") : Component.literal(f1(v.airTemp))), TEXT));
        if (v.devicesOn && (v.heaterBlocks > 0 || v.coolerBlocks > 0)) {
            out.add(new Row(Component.translatable(k + "target", f1(v.targetTemp), Math.round(v.heaterBlocks), Math.round(v.coolerBlocks)), 0x80E0FF, false, true));
        } else {
            out.add(new Row(Component.translatable(k + "no_heater"), DIM));
        }
        out.add(new Row(Component.translatable("gui.bettacraft.pond.level", f1(v.level), trend(v)), v.nature && v.level < v.lowLevel ? 0xFF7070 : TEXT));
        if (v.raining) out.add(new Row(Component.translatable(k + "raining"), 0x80E0FF, true));
        if (v.frozen) out.add(new Row(Component.translatable("gui.bettacraft.pond.frozen", v.ice, v.surface), 0x80E0FF, true));
        if (!v.nature) out.add(new Row(Component.translatable(k + "nature_off"), DIM));
        out.add(new Row(Component.translatable(k + "filter", Math.round(v.filterBlocks), v.waterBlocks), v.filterBlocks < v.waterBlocks ? 0xFFE080 : TEXT));
        return out;
    }

    private List<Row> lineRows(List<PondMenuView.Line> lines) {
        List<Row> out = new ArrayList<>();
        for (PondMenuView.Line l : lines) out.add(new Row(l.text(), l.color(), l.key().startsWith("log.")));
        if (out.isEmpty()) out.add(new Row(Component.translatable("gui.bettacraft.pond.nothing"), DIM));
        return out;
    }

    private List<Row> logRows(PondMenuView v) {
        List<Row> out = new ArrayList<>();
        for (int i = v.log.size() - 1; i >= 0; i--) {
            TankData.LogEntry e = v.log.get(i);
            Component text = Component.translatable(e.key(), e.args().stream().map(TankCare::argComponent).toArray());
            out.add(new Row(Component.translatable("gui.bettacraft.log.line", e.time() / 24000L + 1, text), LogStyle.color(e.key())));
        }
        if (out.isEmpty()) out.add(new Row(Component.translatable("gui.bettacraft.log.empty"), DIM));
        return out;
    }

    private void drawAnimals(GuiGraphicsExtractor g, PondMenuView v, int mx, int my) {
        if (v.status != PondStatus.POND) {
            drawRows(g, List.of(new Row(statusLine(v), TEXT), new Row(Component.translatable("gui.bettacraft.pond.no_care"), DIM)));
            return;
        }
        if (v.inhabitants.isEmpty()) {
            drawRows(g, List.of(new Row(Component.translatable("gui.bettacraft.pond.no_animals"), DIM)));
            return;
        }
        int rows = listRows();
        List<ARow> list = rows(v);
        listScroll = Mth.clamp(listScroll, 0, Math.max(0, list.size() - rows));
        PondMenuView.Animal sel = selectedAnimal();
        int x = CX + 3, y = CY + 3;
        GuiSkin.fill(g, CX + LIST_W + 4, CY + 2, CX + LIST_W + 5, CY + CH - 2, 0xFF505860);
        for (int i = 0; i < rows && i + listScroll < list.size(); i++) {
            ARow row = list.get(i + listScroll);
            int ry = y + i * ROW;
            if (row.animal() == null) { // M85 (F8 b): the group header with its number and limit
                if (row.group().equals(selectedGroup) && sel == null) g.fill(x - 1, ry - 1, x + LIST_W - 1, ry + 9, 0xFF44505C);
                int lim = v.limitOn ? v.limit(row.group()) : -1;
                String count = " " + row.count() + (lim >= 0 ? "/" + lim : "");
                Component gname = Component.translatable(org.overengineer.bettacraft.tank.PopulationLimit.nameKey(row.group()));
                String gcut = StatusMarkIcons.cut(font, gname.getString(), LIST_W - 4 - font.width(count));
                g.text(font, gcut, x + 1, ry, org.overengineer.bettacraft.client.ClientCompat.textColor(0xFFE8A0), false);
                g.text(font, count, x + LIST_W - 3 - font.width(count), ry, org.overengineer.bettacraft.client.ClientCompat.textColor(lim >= 0 && row.count() >= lim ? 0xFFC060 : DIM), false);
                continue;
            }
            PondMenuView.Animal a = row.animal();
            if (sel != null && a.id().equals(sel.id())) g.fill(x - 1, ry - 1, x + LIST_W - 1, ry + 9, 0xFF44505C);
            MutableComponent name = Component.empty();
            if (!a.sex().isEmpty()) name.append(a.sex().equals("f") ? "♀ " : "♂ ");
            name.append(a.displayName());
            int color = a.sick() ? 0xFF7070 : a.health() < 0.5F ? 0xFFE080 : TEXT;
            // M82.1: the status marks right behind the name; a long name is cut shorter for them
            int room = LIST_W - 9 - StatusMarkIcons.width(a.marks());
            String full = name.getString(), cut = StatusMarkIcons.cut(font, full, room);
            g.text(font, cut.equals(full) ? name : Component.literal(cut), x + 7, ry, org.overengineer.bettacraft.client.ClientCompat.textColor(color), false);
            boolean hover = mx >= x && mx < x + LIST_W - 2 && my >= ry - 1 && my < ry + 9;
            if (hover && !cut.equals(full)) pendingTooltip = List.of(name);
            List<Component> tip = StatusMarkIcons.draw(g, a.marks(), x + 7 + font.width(cut), ry, mx, my, null, 1);
            if (tip != null) pendingTooltip = tip;
        }
        listBar.layoutAndDraw(g, leftPos, topPos, CX + LIST_W + 1, CY + 2, 2, CH - 4, list.size(), rows, false);
        if (sel == null) {
            limitRowY = -1;
            if (selectedGroup == null) return;
            // M85 (2, F8 b): the group: its name and number, the population limit and its widgets
            int gx = CX + LIST_W + 9, gw = CW - LIST_W - 13, gy = CY + 4;
            int n = groupCount(v, selectedGroup);
            fitLine(g, Component.translatable(org.overengineer.bettacraft.tank.PopulationLimit.nameKey(selectedGroup)).withStyle(ChatFormatting.BOLD), gx, gy, TEXT, gw);
            gy += ROW;
            fitLine(g, Component.translatable("gui.bettacraft.limit.pond_count", n), gx, gy, TEXT, gw);
            gy += ROW + 2;
            if (v.limitOn) {
                int lim = v.limit(selectedGroup);
                fitLine(g, lim < 0 ? Component.translatable("gui.bettacraft.limit.line_none", n) : Component.translatable("gui.bettacraft.limit.line", lim, n), gx, gy,
                        lim >= 0 && n >= lim ? 0xFFC060 : TEXT, gw);
                gy += ROW;
                limitRowY = gy;
                gy += 16;
                for (FormattedCharSequence s : font.split(Component.translatable("gui.bettacraft.limit.hint"), gw)) {
                    if (gy > CY + CH - 12) break;
                    g.text(font, s, gx, gy, org.overengineer.bettacraft.client.ClientCompat.textColor(DIM), false);
                    gy += ROW;
                }
            }
            return;
        }
        limitRowY = -1;
        int dx = CX + LIST_W + 9, dw = CW - LIST_W - 13;
        int dy = CY + 4;
        String k = "gui.bettacraft.pond.animal.";
        List<Component> lines = new ArrayList<>();
        lines.add(sel.displayName().copy().withStyle(ChatFormatting.BOLD));
        if (!sel.name().isEmpty()) lines.add(Component.translatable(sel.typeKey()).withStyle(ChatFormatting.GRAY));
        Component stage = Component.translatable(LifeStage.byId(sel.stage().isEmpty() ? LifeStage.ADULT.id() : sel.stage()).translationKey());
        lines.add(sel.sex().isEmpty() ? stage : Component.translatable("gui.bettacraft.fish.sex_stage", BettaTooltip.sex(sel.sex().equals("f")), stage));
        lines.add(Component.translatable(k + "health", Math.round(sel.health() * 100)));
        lines.add(Component.translatable(k + "fed", Math.round(sel.satiation() * 100)));
        lines.add(Component.translatable(k + "hp", Math.round(sel.hp() * 100)));
        if (sel.sick()) lines.add(Component.translatable("gui.bettacraft.fish.sick").withStyle(ChatFormatting.RED));
        if (sel.generation() > 0) lines.add(Component.translatable(k + "generation", sel.generation()));
        for (Component c : lines) {
            for (FormattedCharSequence s : font.split(c, dw)) {
                if (dy > CY + CH - 32) break;
                g.text(font, s, dx, dy, org.overengineer.bettacraft.client.ClientCompat.textColor(TEXT), false);
                dy += ROW;
            }
        }
        g.text(font, Component.translatable(k + "count", v.inhabitants.size()), dx, CY + CH - 30, org.overengineer.bettacraft.client.ClientCompat.textColor(DIM), false);
    }

    private void fitLine(GuiGraphicsExtractor g, Component c, int x, int y, int color, int maxWidth) {
        int w = font.width(c);
        if (w <= maxWidth || w <= 0) {
            g.text(font, c, x, y, org.overengineer.bettacraft.client.ClientCompat.textColor(color), false);
            return;
        }
        float s = Math.max(0.5F, maxWidth / (float) w);
        if (s < 0.75F) fitProblems.add("'" + c.getString() + "' " + w + " > " + maxWidth + " (" + Math.round(s * 100) + " %)");
        g.pose().pushMatrix();
        g.pose().translate(x, y + (1 - s) * 4);
        g.pose().scale(s, s);
        g.text(font, c, 0, 0, org.overengineer.bettacraft.client.ClientCompat.textColor(color), false);
        g.pose().popMatrix();
    }

    // ------------------------------------------------------------------ dev smoke tests

    /** Dev smoke test only: shows the tab with this index (0 overview .. 5 log). */
    public void selectTabForTest(int index) {
        setTab(Tab.values()[Mth.clamp(index, 0, Tab.values().length - 1)]);
    }

    public static int tabCountForTest() {
        return Tab.values().length;
    }

    /** Dev smoke test only: the lines of text of the last frame that were drawn at less than 75 % of their size. */
    public List<String> textFitForTest() {
        return List.copyOf(fitProblems);
    }

    /** Dev smoke test only: the visible buttons whose label is wider than their room (a fitting button counts below 75 %). */
    public List<String> overflowForTest() {
        List<String> out = new ArrayList<>();
        for (var r : children()) {
            if (!(r instanceof net.minecraft.client.gui.components.AbstractWidget w) || !w.visible) continue;
            int tw = font.width(w.getMessage());
            if (w instanceof TankScreen.TabButton) {
                int room = (int) ((w.getWidth() - 3) / TankScreen.TAB_LABEL_SCALE);
                if (tw > room) out.add("tab '" + w.getMessage().getString() + "' " + tw + " > " + room);
                continue;
            }
            int room = w.getWidth() - 4;
            if (tw <= room) continue;
            if (w instanceof TankScreen.FitButton && room / (float) tw >= 0.75F) continue;
            out.add("'" + w.getMessage().getString() + "' " + tw + " > " + room);
        }
        return out;
    }

    /** Dev smoke test only: the rows the last text tab had (wrapped). */
    public int rowsForTest() {
        return rowsDrawn;
    }

    /** Dev smoke test only: selects the nth animal of the list. */
    public void selectAnimalForTest(int index) {
        PondMenuView v = view();
        if (v != null && index < v.inhabitants.size()) selected = v.inhabitants.get(index).id();
        selectedGroup = null;
        updateWidgets();
    }

    /** Dev smoke test only (M85): chooses the group of the first animal (its limit on the right). */
    public boolean selectFirstGroupForTest() {
        PondMenuView v = view();
        if (v == null || v.inhabitants.isEmpty()) return false;
        selected = null;
        selectedGroup = v.inhabitants.getFirst().group();
        updateWidgets();
        return true;
    }
}
