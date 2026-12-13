package org.overengineer.bettacraft.equipment;

import org.overengineer.bettacraft.config.Features;
import org.overengineer.bettacraft.config.Feature;
import java.util.ArrayList;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.DataSlot;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import org.overengineer.bettacraft.platform.item.IItemHandler;
import org.overengineer.bettacraft.platform.item.IItemHandlerModifiable;
import org.overengineer.bettacraft.platform.item.ItemStackHandler;
import org.overengineer.bettacraft.platform.item.SlotItemHandler;
import org.overengineer.bettacraft.registry.ModItems;
import org.overengineer.bettacraft.registry.ModMenus;

/**
 * Cabinet menu. M79.5: it opens every cabinet of the group ({@link CabinetGroup}: all cabinets under one tank) at once. A list
 * of rows, one per cabinet (scrolled three at a time; M79.5: four before the group strip took their room): its filter slot, the outlet side of that filter and its nine storage
 * slots. Above the list the group strip: the air pump, sump and two heater / cooler slots of every cabinet of the group
 * ({@link #GROUP_PAGE} cabinets at a time, paged), no selection needed. At the top the selected cabinet (the clicked one; the
 * number button of a row selects another): the power regulator of its filter, its Create shaft, front and joints. Each
 * cabinet keeps its own slots; the menu only shows them together.
 * <p>
 * The slots of the rows and of the group strip are fixed menu slots whose content comes from the cabinet at the scroll / page
 * position (server) or from the client's copy of that cabinet; scrolling, paging and selecting are menu buttons, after which
 * the server sends the whole content again.
 */
public class CabinetMenu extends AbstractContainerMenu {
    /** The panel: width, rows shown at once, the strip of the selected cabinet, the group strip and the list. */
    public static final int WIDTH = 274, ROWS = 3, ROW_H = 18, DETAIL_Y = 17, GROUP_Y = 38, LIST_Y = 77;
    /**
     * The group strip, {@link #GROUP_PAGE} cabinets at a time: the first line their air pumps, then their sumps (each with the
     * button that opens its chambers), the second line their heater / cooler slots (two per cabinet), then the pager.
     */
    public static final int GROUP_PAGE = 5, PUMP_X = 8, SUMP_X = 106, SUMP_STEP = 30, HEATER_X = 8, HEATER_Y = GROUP_Y + 18, PAGER_X = 196;
    /** Positions in a row: the filter slot, the outlet button between it and the storage, the storage. */
    public static final int ROW_FILTER_X = 26, ROW_OUTLET_X = 45, ROW_OUTLET_W = 46, STORAGE_X = 93, SCROLL_X = 258, SCROLL_W = 8;
    public static final int INV_X = (WIDTH - 162) / 2;
    /** Menu slot indices: the group strip (air pumps, sumps, heaters of the cabinets of the page), then the rows. */
    public static final int AIR_PUMP0 = 0, SUMP0 = GROUP_PAGE, HEATER0 = 2 * GROUP_PAGE, ROW0 = 4 * GROUP_PAGE, PER_ROW = 1 + CabinetBlockEntity.STORAGE;
    /** M49: the button that opens the sump chambers of cabinet i ({@code BUTTON_SUMP0 + i}). */
    public static final int BUTTON_SUMP0 = 3500;
    /** M79.5: shows page p of the group strip ({@code BUTTON_PAGE0 + p}). */
    public static final int BUTTON_PAGE0 = 3000;
    /** M22.4: menu button ids 0..3 set the outlet side ({@link OutletSide} ordinal) of the selected cabinet's filter. */
    public static final int BUTTON_OUTLET0 = 0;
    /** M41: menu buttons: the next / previous side of the Create shaft that the server allows. */
    public static final int BUTTON_DRIVE_NEXT = 30, BUTTON_DRIVE_PREVIOUS = 31;
    /** M44: menu button ids 40..45 set the front ({@link CabinetFrontSetting} ordinal), 50 switches the joints. */
    public static final int BUTTON_FRONT0 = 40, BUTTON_JOINTS = 50;
    /** M79.5: select cabinet i ({@code BUTTON_SELECT0 + i}), scroll to row i, set the outlet of cabinet i ({@code + i * 4 + side}). */
    public static final int BUTTON_SELECT0 = 1000, BUTTON_SCROLL0 = 2000, BUTTON_ROW_OUTLET0 = 10000;
    /** M79.5: the bits of a cabinet's info data slot: its outlet side (7: switched off), filter, intake sponge, air pump. */
    public static final int INFO_OUTLET = 7, INFO_OFF = 7, INFO_FILTER = 8, INFO_SPONGE = 16, INFO_AIR_PUMP = 32;

    /** The cabinets of the group (server only; null on the client). */
    @Nullable
    private final List<CabinetBlockEntity> group;
    /** The cabinet the menu was opened at (server only). */
    @Nullable
    private final CabinetBlockEntity cabinet;
    private final int size, visible;
    private final List<BlockPos> positions;
    /** Client: a copy of every cabinet's slots (filled by the server's slot updates of the rows shown). */
    private final ItemStackHandler[] client;
    private final DataSlot offset = DataSlot.standalone(), selected = DataSlot.standalone(), page = DataSlot.standalone();
    private final int[] clientInfo;

    /** Client: reads the group the server wrote ({@link #open}); a plain position (or nothing) is a group of one. */
    public CabinetMenu(int id, Inventory inv, @Nullable RegistryFriendlyByteBuf buf) {
        this(id, inv, ClientData.read(buf));
    }

    private CabinetMenu(int id, Inventory inv, ClientData d) {
        this(id, inv, null, null, d.positions(), d.selected());
    }

    /** Server: the menu of {@code group} (which contains {@code opened}, the selected cabinet at first). */
    public CabinetMenu(int id, Inventory inv, List<CabinetBlockEntity> group, CabinetBlockEntity opened) {
        this(id, inv, group, opened, positionsOf(group), Math.max(0, group.indexOf(opened)));
    }

    /** Opens the menu of the whole group of {@code cab} (the cabinet block's right-click). */
    public static void open(ServerPlayer player, CabinetBlockEntity cab) {
        List<CabinetBlockEntity> group = CabinetGroup.of(player.level(), cab);
        Component title = group.size() > 1 ? Component.translatable("gui.bettacraft.cabinet.group", group.size()) : cab.getDisplayName();
        int sel = Math.max(0, group.indexOf(cab));
        org.overengineer.bettacraft.platform.Platform.get().openMenu(player, new SimpleMenuProvider((id, inv, p) -> new CabinetMenu(id, inv, group, cab), title), buf -> {
            buf.writeBlockPos(cab.getBlockPos());
            buf.writeVarInt(group.size());
            for (CabinetBlockEntity c : group) buf.writeBlockPos(c.getBlockPos());
            buf.writeVarInt(sel);
        });
    }

    private static List<BlockPos> positionsOf(List<CabinetBlockEntity> group) {
        List<BlockPos> out = new ArrayList<>();
        for (CabinetBlockEntity c : group) out.add(c.getBlockPos());
        return out;
    }

    /** What the client reads when the menu opens: the cabinets' positions and the selected one. */
    private record ClientData(List<BlockPos> positions, int selected) {
        static ClientData read(@Nullable RegistryFriendlyByteBuf buf) {
            if (buf == null || buf.readableBytes() == 0) return new ClientData(List.of(BlockPos.ZERO), 0);
            BlockPos at = buf.readBlockPos();
            if (buf.readableBytes() == 0) return new ClientData(List.of(at), 0);
            int n = Math.max(1, Math.min(CabinetGroup.MAX, buf.readVarInt()));
            List<BlockPos> out = new ArrayList<>();
            for (int i = 0; i < n; i++) out.add(buf.readBlockPos());
            int sel = buf.readableBytes() > 0 ? Math.max(0, Math.min(n - 1, buf.readVarInt())) : 0;
            return new ClientData(out, sel);
        }
    }

    private CabinetMenu(int id, Inventory inv, @Nullable List<CabinetBlockEntity> group, @Nullable CabinetBlockEntity opened,
                        List<BlockPos> positions, int selectedAtStart) {
        super(ModMenus.CABINET.get(), id);
        this.group = group;
        this.cabinet = opened;
        this.positions = List.copyOf(positions);
        this.size = positions.size();
        this.visible = Math.min(ROWS, size);
        this.client = new ItemStackHandler[size];
        for (int i = 0; i < size; i++) client[i] = clientCopy();
        this.clientInfo = new int[size];
        selected.set(Math.max(0, Math.min(size - 1, selectedAtStart)));
        offset.set(Math.max(0, Math.min(size - visible, selected.get() - visible + 1)));
        page.set(selected.get() / GROUP_PAGE); // the page with the selected cabinet
        // the group strip: air pumps (M29.1), sumps (M49), heaters and coolers (M79.5) of the cabinets of the page
        for (int k = 0; k < GROUP_PAGE; k++) {
            int col = k;
            addSlot(new StripSlot(() -> pageItems(col), () -> pageCabinet(col) >= 0, CabinetBlockEntity.AIR_PUMP_SLOT, PUMP_X + k * 18, GROUP_Y));
        }
        for (int k = 0; k < GROUP_PAGE; k++) {
            int col = k;
            addSlot(new StripSlot(() -> pageItems(col), () -> pageCabinet(col) >= 0 && (Sump.enabled() || hasSump(pageCabinet(col))),
                    CabinetBlockEntity.SUMP_SLOT, SUMP_X + k * SUMP_STEP, GROUP_Y));
        }
        for (int k = 0; k < GROUP_PAGE; k++) {
            int col = k;
            for (int h = 0; h < FilterHeaters.SLOTS; h++) {
                int hh = h;
                addSlot(new StripSlot(() -> pageItems(col), () -> pageCabinet(col) >= 0, CabinetBlockEntity.HEATER_SLOT0 + h,
                        HEATER_X + (k * FilterHeaters.SLOTS + h) * 18, HEATER_Y) {
                    @Override
                    public boolean mayPlace(ItemStack stack) {
                        return super.mayPlace(stack) && heaterPlaceAllowed(col, hh); // M79.6: 2 per external filter of the group
                    }
                });
            }
        }
        // the rows
        for (int r = 0; r < visible; r++) {
            int row = r;
            int y = LIST_Y + r * ROW_H + 1;
            addSlot(new GroupSlot(() -> rowItems(row), CabinetBlockEntity.FILTER_SLOT, ROW_FILTER_X, y));
            for (int c = 0; c < CabinetBlockEntity.STORAGE; c++) addSlot(new GroupSlot(() -> rowItems(row), 1 + c, STORAGE_X + c * 18, y));
        }
        int invY = invY(visible);
        for (int r = 0; r < 3; r++)
            for (int c = 0; c < 9; c++)
                addSlot(new Slot(inv, c + r * 9 + 9, INV_X + c * 18, invY + r * 18));
        for (int c = 0; c < 9; c++) addSlot(new Slot(inv, c, INV_X + c * 18, invY + 58));
        addPowerSlot();
        energy = new MenuEnergy(cabinet); // M66: the tank's store
        for (var s : energy.slots()) addDataSlot(s);
        addDataSlot(serverValue(frontSlot, () -> frontValue(selectedCabinet()))); // M44
        addDataSlot(serverValue(drive, () -> driveValue(selectedCabinet()))); // M41
        addDataSlot(serverValue(offset, offset::get));
        addDataSlot(serverValue(selected, selected::get));
        addDataSlot(serverValue(page, page::get));
        addDataSlot(serverValue(heaters, () -> CabinetHeaters.count(live()))); // M79.6
        for (int i = 0; i < size; i++) {
            int k = i;
            addDataSlot(new DataSlot() {
                @Override
                public int get() {
                    return group == null ? clientInfo[k] : info(group.get(k));
                }

                @Override
                public void set(int v) {
                    clientInfo[k] = v;
                }
            });
        }
    }

    /** The y of the player inventory below {@code rows} rows. */
    public static int invY(int rows) {
        return LIST_Y + rows * ROW_H + 15;
    }

    /** The height of the panel with {@code rows} rows. */
    public static int height(int rows) {
        return invY(rows) + 58 + 18 + 7;
    }

    /** A data slot that sends {@code value} (server) and keeps what arrives in {@code store} (client). */
    private DataSlot serverValue(DataSlot store, java.util.function.IntSupplier value) {
        return new DataSlot() {
            @Override
            public int get() {
                return group == null ? store.get() : value.getAsInt();
            }

            @Override
            public void set(int v) {
                store.set(v);
            }
        };
    }

    private static ItemStackHandler clientCopy() {
        return new ItemStackHandler(CabinetBlockEntity.SLOTS) {
            @Override
            public boolean isItemValid(int slot, ItemStack stack) {
                return CabinetBlockEntity.validFor(slot, stack);
            }

            @Override
            public int getSlotLimit(int slot) {
                return CabinetBlockEntity.slotLimit(slot);
            }
        };
    }

    /** A cabinet's info bits ({@link #INFO_FILTER} ...). */
    static int info(CabinetBlockEntity c) {
        int v = Features.enabled(Feature.CABINET_OUTLET_SIDE) ? c.outletSetting().ordinal() : INFO_OFF;
        if (c.isRemoved()) return v;
        if (c.hasFilter()) v |= INFO_FILTER;
        if (c.intakeSponge()) v |= INFO_SPONGE;
        if (c.hasAirPump()) v |= INFO_AIR_PUMP;
        return v;
    }

    // ------------------------------------------------------------------ the group

    /** Number of cabinets in the group. */
    public int size() {
        return size;
    }

    /** Rows shown at once. */
    public int visibleRows() {
        return visible;
    }

    /** The first row shown (scroll position). */
    public int offset() {
        return Math.max(0, Math.min(size - visible, offset.get()));
    }

    /** The selected cabinet (index in the group). */
    public int selected() {
        return Math.max(0, Math.min(size - 1, selected.get()));
    }

    /** Pages of the group strip. */
    public int pages() {
        return Math.max(1, (size + GROUP_PAGE - 1) / GROUP_PAGE);
    }

    /** The page of the group strip shown. */
    public int page() {
        return Math.max(0, Math.min(pages() - 1, page.get()));
    }

    /** Client: shows page {@code p} of the group strip at once (the screen then tells the server with {@link #BUTTON_PAGE0}). */
    public boolean pageLocally(int p) {
        int q = Math.max(0, Math.min(pages() - 1, p));
        if (q == page()) return false;
        page.set(q);
        return true;
    }

    /** The group index of column {@code col} of the group strip, or -1 when the page has no cabinet there. */
    public int pageCabinet(int col) {
        int i = page() * GROUP_PAGE + col;
        return i < size ? i : -1;
    }

    /** Client: shows rows from {@code row} on at once (the screen then tells the server with {@link #BUTTON_SCROLL0}). */
    public boolean scrollLocally(int row) {
        int o = Math.max(0, Math.min(size - visible, row));
        if (o == offset()) return false;
        offset.set(o);
        return true;
    }

    /** Client: selects cabinet {@code i} at once (the screen then tells the server with {@link #BUTTON_SELECT0}). */
    public boolean selectLocally(int i) {
        if (i < 0 || i >= size || i == selected()) return false;
        selected.set(i);
        return true;
    }

    /** The position of cabinet {@code i}. */
    public BlockPos position(int i) {
        return positions.get(i);
    }

    /** The info bits of cabinet {@code i}. */
    public int info(int i) {
        if (i < 0 || i >= size) return 0;
        return group == null ? clientInfo[i] : info(group.get(i));
    }

    /** The outlet side of cabinet {@code i}'s filter, or null while the setting is switched off on the server. */
    @Nullable
    public OutletSide outletSide(int i) {
        int v = info(i) & INFO_OUTLET;
        return v == INFO_OFF ? null : OutletSide.byIndex(v);
    }

    /** M79.6: the heaters and coolers in the heater slots of the whole group (synced). */
    private final DataSlot heaters = DataSlot.standalone();

    /** Server: the cabinets of the group that are still there. */
    private List<CabinetBlockEntity> live() {
        List<CabinetBlockEntity> out = new ArrayList<>();
        if (group != null) for (CabinetBlockEntity c : group) if (!c.isRemoved()) out.add(c);
        return out;
    }

    /** M79.6: the heaters and coolers in the group. */
    public int heaterCount() {
        return group == null ? heaters.get() : CabinetHeaters.count(live());
    }

    /** M79.6: the heater / cooler places of the group (two per external filter). */
    public int heaterPlaces() {
        return CabinetHeaters.PER_FILTER * filters();
    }

    /**
     * M79.6: whether heater slot {@code h} of the cabinet in column {@code col} of the group strip may take a heater: a filled
     * one always (it is one of the group's places), an empty one while the group has a free place.
     */
    public boolean heaterPlaceAllowed(int col, int h) {
        int i = pageCabinet(col);
        if (i < 0) return false;
        if (!items(i).getStackInSlot(CabinetBlockEntity.HEATER_SLOT0 + h).isEmpty()) return true;
        return heaterCount() < heaterPlaces();
    }

    /** Filters in the group and how many of them have an intake sponge. */
    public int filters() {
        int n = 0;
        for (int i = 0; i < size; i++) if ((info(i) & INFO_FILTER) != 0) n++;
        return n;
    }

    public int sponged() {
        int n = 0;
        for (int i = 0; i < size; i++) if ((info(i) & (INFO_FILTER | INFO_SPONGE)) == (INFO_FILTER | INFO_SPONGE)) n++;
        return n;
    }

    /** The cabinet of group index {@code i} (server), or null when it is gone. */
    @Nullable
    private CabinetBlockEntity at(int i) {
        if (group == null || i < 0 || i >= size) return null;
        CabinetBlockEntity c = group.get(i);
        return c.isRemoved() ? null : c;
    }

    @Nullable
    private CabinetBlockEntity selectedCabinet() {
        return at(selected());
    }

    /** The cabinet shown in row {@code r} (server), or null. */
    @Nullable
    public CabinetBlockEntity rowCabinet(int r) {
        return at(offset() + r);
    }

    private static final ItemStackHandler NONE = new ItemStackHandler(CabinetBlockEntity.SLOTS) {
        @Override
        public boolean isItemValid(int slot, ItemStack stack) {
            return false;
        }

        @Override
        public void setStackInSlot(int slot, ItemStack stack) {
            // a cabinet that is gone takes nothing
        }
    };

    private IItemHandlerModifiable rowItems(int r) {
        int i = offset() + r;
        if (group == null) return i < size ? client[i] : NONE;
        CabinetBlockEntity c = at(i);
        return c == null ? NONE : c.items();
    }

    private IItemHandlerModifiable selectedItems() {
        if (group == null) return client[selected()];
        CabinetBlockEntity c = selectedCabinet();
        return c == null ? NONE : c.items();
    }

    /** The slots of the cabinet in column {@code col} of the group strip. */
    private IItemHandlerModifiable pageItems(int col) {
        int i = pageCabinet(col);
        if (i < 0) return NONE;
        if (group == null) return client[i];
        CabinetBlockEntity c = at(i);
        return c == null ? NONE : c.items();
    }

    /** The items of cabinet {@code i} as the menu sees them (client: its copy). */
    private IItemHandler items(int i) {
        if (i < 0 || i >= size) return NONE;
        if (group == null) return client[i];
        CabinetBlockEntity c = at(i);
        return c == null ? NONE : c.items();
    }

    /** M49: a sump sits in cabinet {@code i}. */
    public boolean hasSump(int i) {
        return !items(i).getStackInSlot(CabinetBlockEntity.SUMP_SLOT).isEmpty();
    }

    /** M79.5: a slot of the group strip: shown only where the page has a cabinet (and, for the sumps, where they are on). */
    private static class StripSlot extends GroupSlot {
        private final java.util.function.BooleanSupplier active;

        StripSlot(java.util.function.Supplier<IItemHandlerModifiable> handler, java.util.function.BooleanSupplier active, int index, int x, int y) {
            super(handler, index, x, y);
            this.active = active;
        }

        @Override
        public boolean isActive() {
            return active.getAsBoolean();
        }

        @Override
        public boolean mayPlace(ItemStack stack) {
            return isActive() && super.mayPlace(stack);
        }
    }

    /** A slot whose cabinet follows the scroll position or the selection. */
    private static class GroupSlot extends SlotItemHandler {
        private final java.util.function.Supplier<IItemHandlerModifiable> handler;
        private final int index;

        GroupSlot(java.util.function.Supplier<IItemHandlerModifiable> handler, int index, int x, int y) {
            super(NONE, index, x, y);
            this.handler = handler;
            this.index = index;
        }

        @Override
        public IItemHandler getItemHandler() {
            return handler.get();
        }

        @Override
        public boolean mayPlace(ItemStack stack) {
            return !stack.isEmpty() && getItemHandler() != NONE && getItemHandler().isItemValid(index, stack);
        }

        @Override
        public int getMaxStackSize() {
            return getItemHandler().getSlotLimit(index);
        }
    }

    // ------------------------------------------------------------------ M44 front

    /** M44: the front setting (ordinal) + 16 with joints, -1 while {@code features.equipment.cabinetFronts} is off on the server. */
    private final DataSlot frontSlot = DataSlot.standalone();

    private static int frontValue(@Nullable CabinetBlockEntity c) {
        if (c == null) return -1;
        return Features.enabled(Feature.CABINET_FRONTS) ? c.frontSetting().ordinal() + (c.joints() ? 16 : 0) : -1;
    }

    private int frontNow() {
        return group == null ? frontSlot.get() : frontValue(selectedCabinet());
    }

    /** M44: the front setting shown in the menu, or null while the fronts are switched off. */
    @Nullable
    public CabinetFrontSetting frontSetting() {
        int v = frontNow();
        return v < 0 ? null : CabinetFrontSetting.byIndex(v & 15);
    }

    /** M44: whether the front shows its joints (false while the fronts are switched off). */
    public boolean joints() {
        int v = frontNow();
        return v >= 0 && (v & 16) != 0;
    }

    // ------------------------------------------------------------------ M41 Create shaft

    /** M41: the side of the Create shaft (ordinal), -1 while the server has no Create or the shaft on cabinets is off. */
    private final DataSlot drive = DataSlot.standalone();

    /** The setting's ordinal, + 16 when the server does not allow that side ({@code createDrive.cabinetSides}); -1: not available. */
    private static int driveValue(@Nullable CabinetBlockEntity c) {
        if (c == null || !org.overengineer.bettacraft.tank.TankDrive.cabinetsEnabled()) return -1;
        DriveSide s = c.driveSetting();
        return s.ordinal() + (org.overengineer.bettacraft.tank.TankDrive.sideAllowed(s) ? 0 : 16);
    }

    private int driveNow() {
        return group == null ? drive.get() : driveValue(selectedCabinet());
    }

    /** M41: the drive side shown in the menu, or null while the setting is not available. */
    @Nullable
    public DriveSide driveSide() {
        int v = driveNow();
        return v < 0 ? null : DriveSide.byIndex(v & 15);
    }

    /** M41: whether the server allows the side shown. */
    public boolean driveAllowed() {
        int v = driveNow();
        return v >= 0 && v < 16;
    }

    /** The next side from {@code from} the server allows (none is always allowed). */
    static DriveSide nextAllowed(DriveSide from, boolean forward) {
        DriveSide s = from;
        for (int i = 0; i < DriveSide.values().length; i++) {
            s = forward ? s.next() : s.previous();
            if (org.overengineer.bettacraft.tank.TankDrive.sideAllowed(s)) return s;
        }
        return DriveSide.NONE;
    }

    /** M22.4: the outlet side of the selected cabinet's filter, or null while the setting is switched off. */
    @Nullable
    public OutletSide outletSide() {
        return outletSide(selected());
    }

    @Override
    public boolean clickMenuButton(Player player, int id) {
        if (group == null) return false;
        if (id >= BUTTON_ROW_OUTLET0) { // M79.5: the outlet side of the filter in cabinet i
            int i = (id - BUTTON_ROW_OUTLET0) / 4, side = (id - BUTTON_ROW_OUTLET0) % 4;
            CabinetBlockEntity c = at(i);
            if (c == null || !Features.enabled(Feature.CABINET_OUTLET_SIDE)) return false;
            c.setOutletSide(OutletSide.byIndex(side));
            return true;
        }
        if (id >= BUTTON_SUMP0 && id < BUTTON_SUMP0 + size) { // M49: the chambers of cabinet i's sump in their own window
            CabinetBlockEntity sc = at(id - BUTTON_SUMP0);
            if (sc == null || !Sump.enabled() || !sc.hasSump() || !(player instanceof ServerPlayer sp)) return false;
            BlockPos pos = sc.getBlockPos();
            org.overengineer.bettacraft.platform.Platform.get().openMenu(sp, new SimpleMenuProvider((cid, pinv, p) -> new SumpMenu(cid, pinv, sc),
                    Component.translatable("gui.bettacraft.sump.title")), b -> b.writeBlockPos(pos));
            return true;
        }
        if (id >= BUTTON_PAGE0 && id < BUTTON_SUMP0) { // M79.5: another page of the group strip
            int p = id - BUTTON_PAGE0;
            if (p >= pages()) return false;
            page.set(p);
            sendAllDataToRemote(); // the strip shows other cabinets now
            return true;
        }
        if (id >= BUTTON_SCROLL0) { // M79.5: the list scrolled
            int o = id - BUTTON_SCROLL0;
            if (o > size - visible) return false;
            offset.set(o);
            sendAllDataToRemote(); // the rows show other cabinets now
            return true;
        }
        if (id >= BUTTON_SELECT0) { // M79.5: another cabinet selected
            int i = id - BUTTON_SELECT0;
            if (at(i) == null) return false;
            selected.set(i);
            sendAllDataToRemote();
            return true;
        }
        CabinetBlockEntity cab = selectedCabinet();
        if (cab == null) return false;
        if (powerButton(id, cab)) return true;
        if (id == BUTTON_DRIVE_NEXT || id == BUTTON_DRIVE_PREVIOUS) { // M41
            if (!org.overengineer.bettacraft.tank.TankDrive.cabinetsEnabled()) return false;
            cab.setDriveSide(nextAllowed(cab.driveSetting(), id == BUTTON_DRIVE_NEXT));
            return true;
        }
        if (id == BUTTON_JOINTS || (id >= BUTTON_FRONT0 && id < BUTTON_FRONT0 + CabinetFrontSetting.values().length)) { // M44
            if (!Features.enabled(Feature.CABINET_FRONTS)) return false;
            if (id == BUTTON_JOINTS) cab.setJoints(!cab.joints());
            else cab.setFrontSetting(CabinetFrontSetting.byIndex(id - BUTTON_FRONT0));
            return true;
        }
        if (id < BUTTON_OUTLET0 || id >= BUTTON_OUTLET0 + OutletSide.values().length) return false;
        if (!Features.enabled(Feature.CABINET_OUTLET_SIDE)) return false;
        cab.setOutletSide(OutletSide.byIndex(id - BUTTON_OUTLET0));
        return true;
    }

    // ------------------------------------------------------------------ M23 power regulator

    /** Button ids of the power regulator: up / down by 10 %. */
    public static final int BUTTON_POWER_UP = 20, BUTTON_POWER_DOWN = 21;
    private final DataSlot power = DataSlot.standalone();

    private void addPowerSlot() {
        power.set(10);
        addDataSlot(new DataSlot() {
            @Override
            public int get() {
                if (group == null) return power.get();
                CabinetBlockEntity c = selectedCabinet();
                return c == null ? 10 : c.regulator();
            }

            @Override
            public void set(int v) {
                power.set(v);
            }
        });
    }

    private MenuEnergy energy;

    /** M66: the energy of the tank this cabinet feeds. */
    public MenuEnergy energy() {
        return energy;
    }

    /** Regulator 0..10 of the selected cabinet's filter as the menu sees it. */
    public int power() {
        if (group == null) return power.get();
        CabinetBlockEntity c = selectedCabinet();
        return c == null ? 10 : c.regulator();
    }

    private static boolean powerButton(int id, FilterHost host) {
        if (id != BUTTON_POWER_UP && id != BUTTON_POWER_DOWN) return false;
        if (!Features.enabled(Feature.POWER_REGULATOR)) return false;
        host.setRegulator(Math.max(0, Math.min(10, host.regulator() + (id == BUTTON_POWER_UP ? 1 : -1))));
        return true;
    }

    /** Whether the selected cabinet has a filter (its power regulator is shown). */
    public boolean hasFilter() {
        return !selectedItems().getStackInSlot(CabinetBlockEntity.FILTER_SLOT).isEmpty();
    }

    /** The first player inventory slot. */
    public int player0() {
        return ROW0 + visible * PER_ROW;
    }

    // ------------------------------------------------------------------ shift-click

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        Slot slot = slots.get(index);
        if (!slot.hasItem()) return ItemStack.EMPTY;
        ItemStack s = slot.getItem();
        ItemStack copy = s.copy();
        int p0 = player0();
        if (index < p0) { // out of the cabinets into the player's inventory
            if (!moveItemStackTo(s, p0, p0 + 36, true)) return ItemStack.EMPTY;
            if (s.isEmpty()) slot.setByPlayer(ItemStack.EMPTY);
            else slot.setChanged();
            return copy;
        }
        // M79.5: air pumps, sumps and heaters / coolers into the first free slot of the group strip (the cabinets of the page
        // shown first), filters into the free filter slots of the group (the selected cabinet first), the rest into the group's
        // storage (onto stacks first, like a large chest); the client guesses nothing, the server sends the result
        if (group == null) return ItemStack.EMPTY;
        ItemStack rest = s.copy();
        if (rest.is(ModItems.AIR_PUMP.get())) rest = intoGroupSlots(rest, CabinetBlockEntity.AIR_PUMP_SLOT, 1, pageFirst());
        else if (Sump.isSump(rest)) rest = Sump.enabled() ? intoGroupSlots(rest, CabinetBlockEntity.SUMP_SLOT, 1, pageFirst()) : rest;
        boolean heater = FilterHeaters.isHeater(rest);
        if (heater) rest = intoGroupSlots(rest, CabinetBlockEntity.HEATER_SLOT0, FilterHeaters.SLOTS, pageFirst());
        else if (rest.is(ModItems.EXTERNAL_FILTER.get())) rest = intoGroupSlots(rest, CabinetBlockEntity.FILTER_SLOT, 1, selectedFirst());
        // M79.6: a heater without a free place (2 per external filter of the group) is refused, not stored away
        if (!rest.isEmpty() && !heater) rest = intoStorage(rest);
        if (rest.getCount() == s.getCount()) return ItemStack.EMPTY;
        slot.setByPlayer(rest.isEmpty() ? ItemStack.EMPTY : rest);
        return copy;
    }

    /** Server: the cabinets of the group, those of the group strip's page first. */
    private List<CabinetBlockEntity> pageFirst() {
        List<CabinetBlockEntity> order = new ArrayList<>();
        for (int k = 0; k < GROUP_PAGE; k++) {
            CabinetBlockEntity c = at(pageCabinet(k));
            if (c != null) order.add(c);
        }
        for (int i = 0; i < size; i++) if (at(i) != null && !order.contains(at(i))) order.add(at(i));
        return order;
    }

    /** Server: the cabinets of the group, the selected one first. */
    private List<CabinetBlockEntity> selectedFirst() {
        List<CabinetBlockEntity> order = new ArrayList<>();
        CabinetBlockEntity sel = selectedCabinet();
        if (sel != null) order.add(sel);
        for (int i = 0; i < size; i++) if (at(i) != null && at(i) != sel) order.add(at(i));
        return order;
    }

    /** Server: into the empty slots {@code first .. first + n - 1} of the cabinets in {@code order}; returns the rest. */
    private static ItemStack intoGroupSlots(ItemStack s, int first, int n, List<CabinetBlockEntity> order) {
        ItemStack rest = s.copy();
        for (CabinetBlockEntity c : order) {
            for (int k = first; k < first + n && !rest.isEmpty(); k++) {
                if (c.items().getStackInSlot(k).isEmpty()) rest = c.items().insertItem(k, rest, false);
            }
            if (rest.isEmpty()) break;
        }
        return rest;
    }

    /** Server: into the storage of the group in menu order, onto stacks of the same item first, then into empty slots. */
    private ItemStack intoStorage(ItemStack s) {
        ItemStack rest = s.copy();
        for (int pass = 0; pass < 2 && !rest.isEmpty(); pass++) {
            for (int i = 0; i < size && !rest.isEmpty(); i++) {
                CabinetBlockEntity c = at(i);
                if (c == null) continue;
                for (int k = 1; k <= CabinetBlockEntity.STORAGE && !rest.isEmpty(); k++) {
                    boolean empty = c.items().getStackInSlot(k).isEmpty();
                    if (empty != (pass == 1)) continue;
                    rest = c.items().insertItem(k, rest, false);
                }
            }
        }
        return rest;
    }

    @Override
    public boolean stillValid(Player player) {
        if (group == null) return true;
        boolean near = false;
        for (CabinetBlockEntity c : group) {
            if (c.isRemoved()) return false; // a cabinet of the group was broken: its slots dropped, the menu closes
            if (player.distanceToSqr(net.minecraft.world.phys.Vec3.atCenterOf(c.getBlockPos())) <= 64.0) near = true;
        }
        return near;
    }
}
