package org.overengineer.bettacraft.equipment;

import net.minecraft.core.component.DataComponentGetter;
import org.overengineer.bettacraft.util.NbtCompat;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.level.storage.ValueInput;
import org.overengineer.bettacraft.config.Features;
import org.overengineer.bettacraft.config.Feature;
import java.util.Collections;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.NonNullList;
import net.minecraft.core.component.DataComponentMap;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.Connection;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.resources.Identifier;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import org.overengineer.bettacraft.platform.item.ItemStackHandler;
import org.overengineer.bettacraft.platform.item.RangedWrapper;
import org.overengineer.bettacraft.data.schema.Schemas;
import org.overengineer.bettacraft.registry.ModBlockEntities;
import org.overengineer.bettacraft.registry.ModDataComponents;
import org.overengineer.bettacraft.registry.ModItems;

/**
 * Cabinet block entity: the planks it is made of, slot 0 for an external filter, nine storage slots (hoppers / pipes reach
 * the storage slots only), (M29.1) slot 10 for an air pump that drives the air stones and sponge filters of the tank above
 * (its hose goes up with the filter hose), (M49) slot 11 for a sump and (M79.5) slots 12 and 13 for two heaters or coolers.
 * M79.5: the heaters belong to the cabinet, not to its filter; heaters a filter item brings along move into the cabinet's free
 * heater slots when it is put in (and when an older cabinet loads). M79.6: the group holds two heaters per external filter in
 * its cabinets ({@link CabinetHeaters}); a cabinet without a filter can hold heaters while the group has places left.
 */
public class CabinetBlockEntity extends BlockEntity implements MenuProvider, FilterHost, AirSource, org.overengineer.bettacraft.winding.Windable, org.overengineer.bettacraft.platform.model.ModelDataSource, org.overengineer.bettacraft.platform.BlockEntityLifecycle, org.overengineer.bettacraft.platform.ClientSyncedBlockEntity {
    public static final Identifier DEFAULT_WOOD = Identifier.withDefaultNamespace("oak_planks");
    public static final org.overengineer.bettacraft.platform.model.ModelKey<BlockState> WOOD_STATE = new org.overengineer.bettacraft.platform.model.ModelKey<>("wood_state");
    public static final int FILTER_SLOT = 0, STORAGE = 9, AIR_PUMP_SLOT = 1 + STORAGE, SUMP_SLOT = 2 + STORAGE, HEATER_SLOT0 = 3 + STORAGE,
            SLOTS = HEATER_SLOT0 + FilterHeaters.SLOTS;
    /** Client-side cabinets currently loaded with a filter (bubbles and sound; never touched on the server). */
    public static final Set<CabinetBlockEntity> CLIENT_FILTERS = Collections.newSetFromMap(new ConcurrentHashMap<>());
    /** M29.1: client-side cabinets currently loaded with an air pump (hum; never touched on the server). */
    public static final Set<CabinetBlockEntity> CLIENT_AIR_PUMPS = Collections.newSetFromMap(new ConcurrentHashMap<>());
    /** M44.1: the cabinets loaded on the server, so a changed {@code cabinetFronts} switch reaches them at once. */
    private static final Set<CabinetBlockEntity> SERVER_LOADED = Collections.synchronizedSet(Collections.newSetFromMap(new java.util.WeakHashMap<>())); // weak: also copies in other mods' virtual levels

    /**
     * M44.1: every loaded cabinet sets its front again (the feature switch {@code features.equipment.cabinetFronts} or a
     * preset changed in the config file or the config screen). Server thread only.
     */
    public static void refreshAllFronts() {
        java.util.List<CabinetBlockEntity> loaded;
        synchronized (SERVER_LOADED) {
            loaded = java.util.List.copyOf(SERVER_LOADED);
        }
        for (CabinetBlockEntity c : loaded) {
            if (c.isRemoved() || c.level == null || c.level.isClientSide() || !c.level.isLoaded(c.worldPosition)) {
                SERVER_LOADED.remove(c);
                continue;
            }
            CabinetBlock.refresh(c.level, c.worldPosition);
        }
    }

    private Identifier wood = DEFAULT_WOOD;
    /** M22.4: the side the filter hose goes up (server: as set; client: the effective side the server sent). */
    private OutletSide outlet = OutletSide.BACK;
    /** M41: the side that takes a Create shaft (server: as set; client: the effective side the server sent). */
    private DriveSide drive = DriveSide.NONE;
    /** M44: the front chosen in the menu (AUTO: from the row) and the dark joints between leaves and drawers. */
    private CabinetFrontSetting front = CabinetFrontSetting.AUTO;
    private boolean joints = true;
    /** Client copy: whether the filter slot is filled (the slot itself is not synced outside the menu). */
    private boolean clientHasFilter;
    /** M29.1: client copy of whether the air pump slot is filled. */
    private boolean clientHasAirPump;
    /** M49: client copy of whether the sump slot is filled. */
    private boolean clientHasSump;
    /** M29.1: air stones and sponge filters the air pump in the cabinet drives right now (server: set by the care step; synced). */
    private int airDriven;

    private final ItemStackHandler items = new ItemStackHandler(SLOTS) {
        @Override
        public boolean isItemValid(int slot, ItemStack stack) {
            // M79.6: a heater only while the group has a free place (2 per external filter)
            return validFor(slot, stack) && (!isHeaterSlot(slot) || level == null || level.isClientSide() || CabinetHeaters.room(level, CabinetBlockEntity.this) > 0);
        }

        @Override
        public int getSlotLimit(int slot) {
            return slotLimit(slot);
        }

        @Override
        protected void onContentsChanged(int slot) {
            setChanged();
            if (slot == FILTER_SLOT && level != null && !level.isClientSide()) {
                takeFilterHeaters(); // M79.5
                // M79.6: without this filter the group may hold more heaters than its places: checked a tick later
                if (getStackInSlot(FILTER_SLOT).isEmpty() && level instanceof net.minecraft.server.level.ServerLevel sl) sl.scheduleTick(worldPosition, getBlockState().getBlock(), 1);
            }
            if (slot == AIR_PUMP_SLOT && getStackInSlot(AIR_PUMP_SLOT).isEmpty()) airDriven = 0;
            if ((slot == FILTER_SLOT || slot == AIR_PUMP_SLOT || slot == SUMP_SLOT) && level != null && !level.isClientSide()) {
                boolean had = slot == SUMP_SLOT && clientHasSump; // M49: the chambers change every few seconds: update the client only when it comes or goes
                clientHasSump = !getStackInSlot(SUMP_SLOT).isEmpty();
                if (slot != SUMP_SLOT || had != clientHasSump) level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
                if (slot == AIR_PUMP_SLOT || slot == SUMP_SLOT) {
                    var tank = FilterHost.tankOf(level, tankBlockPos());
                    if (tank != null) org.overengineer.bettacraft.tank.TankEquipment.invalidate(tank);
                }
            }
        }
    };
    private final RangedWrapper storage = new RangedWrapper(items, 1, 1 + STORAGE);

    /** Whether {@code slot} is one of the two heater slots (M79.5). */
    public static boolean isHeaterSlot(int slot) {
        return slot >= HEATER_SLOT0 && slot < HEATER_SLOT0 + FilterHeaters.SLOTS;
    }

    /** What a slot of the cabinet takes (M79.5: also the client copies of the group menu). */
    public static boolean validFor(int slot, ItemStack stack) {
        if (isHeaterSlot(slot)) return FilterHeaters.isHeater(stack); // M79.5
        if (slot == AIR_PUMP_SLOT) return stack.is(ModItems.AIR_PUMP.get()); // M29.1
        if (slot == SUMP_SLOT) return Sump.isSump(stack); // M49
        return slot != FILTER_SLOT || stack.is(ModItems.EXTERNAL_FILTER.get());
    }

    /** How many items a slot of the cabinet holds. */
    public static int slotLimit(int slot) {
        return slot == FILTER_SLOT || slot == AIR_PUMP_SLOT || slot == SUMP_SLOT || isHeaterSlot(slot) ? 1 : 64;
    }

    /** M66.5: the render box of the hose (client), see {@link FilterHost#renderBoxCache}. */
    private final org.overengineer.bettacraft.util.RenderBoxCache renderBox = new org.overengineer.bettacraft.util.RenderBoxCache();

    @Override
    public org.overengineer.bettacraft.util.RenderBoxCache renderBoxCache() {
        return renderBox;
    }

    public CabinetBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.CABINET.get(), pos, state);
    }

    public ItemStackHandler items() {
        return items;
    }

    /**
     * M37: the spring of a cabinet. M67: only what an older world had wound is left in it; the next care step of the tank
     * moves it into the tank's store ({@link org.overengineer.bettacraft.tank.TankStore#migrateSprings}). The crank at the
     * cabinet charges that store directly.
     */
    private final org.overengineer.bettacraft.winding.WindSpring spring =
            org.overengineer.bettacraft.winding.WindSpring.of(org.overengineer.bettacraft.winding.Winding.Device.CABINET, this::setChanged);

    @Override
    public org.overengineer.bettacraft.winding.WindSpring windSpring() {
        return spring;
    }

    @Override
    public org.overengineer.bettacraft.winding.Winding.Device windDevice() {
        return org.overengineer.bettacraft.winding.Winding.Device.CABINET;
    }

    /** Storage slots only (capability for hoppers and pipes). */
    public RangedWrapper storage() {
        return storage;
    }

    public Identifier woodId() {
        return wood;
    }

    public void setWood(Identifier wood) {
        this.wood = wood;
        setChanged();
    }

    /** The planks block (oak for unknown ids; the id itself is kept). */
    public BlockState woodState() {
        Block b = BuiltInRegistries.BLOCK.getValue(wood);
        return b == Blocks.AIR ? Blocks.OAK_PLANKS.defaultBlockState() : b.defaultBlockState();
    }

    /**
     * M22.4: the side the hose of the filter goes up. On the server BACK while {@code features.equipment.cabinetOutletSide} is off (the
     * setting is kept); on the client the side the server sent.
     */
    public OutletSide outletSide() {
        if (level != null && level.isClientSide()) return outlet;
        return Features.enabled(Feature.CABINET_OUTLET_SIDE) ? outlet : OutletSide.BACK;
    }

    /** M22.4: the stored setting (also while the feature is off). */
    public OutletSide outletSetting() {
        return outlet;
    }

    public void setOutletSide(OutletSide side) {
        if (side == null || side == outlet) return;
        outlet = side;
        setChanged();
        if (level != null && !level.isClientSide()) {
            level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
            var tank = FilterHost.tankOf(level, tankBlockPos());
            if (tank != null) org.overengineer.bettacraft.tank.TankCurrents.invalidate(tank);
        }
    }

    // ------------------------------------------------------------------ M44 front

    /** M44: the front set in the menu (kept while {@code features.equipment.cabinetFronts} is off). */
    public CabinetFrontSetting frontSetting() {
        return front;
    }

    /** M44: whether the front shows the dark joints (menu setting). */
    public boolean joints() {
        return joints;
    }

    public void setFrontSetting(CabinetFrontSetting setting) {
        if (setting == null || setting == front) return;
        front = setting;
        frontChanged();
    }

    public void setJoints(boolean on) {
        if (on == joints) return;
        joints = on;
        frontChanged();
    }

    private void frontChanged() {
        setChanged();
        if (level != null && !level.isClientSide()) {
            CabinetBlock.refresh(level, worldPosition);
            level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
        }
    }

    // ------------------------------------------------------------------ M41 Create shaft

    /**
     * M41: the side that takes a Create shaft. On the server NONE while Create is missing, {@code
     * features.compat.create.cabinetDrive} is off or {@code createDrive.cabinetSides} does not list the side (the setting is
     * kept); on the client the side the server sent.
     */
    public DriveSide driveSide() {
        if (level != null && level.isClientSide()) return drive;
        if (drive == DriveSide.NONE || !org.overengineer.bettacraft.tank.TankDrive.cabinetsEnabled()
                || !org.overengineer.bettacraft.tank.TankDrive.sideAllowed(drive)) return DriveSide.NONE;
        return drive;
    }

    /** M41: the stored setting (also while the feature is off). */
    public DriveSide driveSetting() {
        return drive;
    }

    /** M41: the face of the cabinet the shaft goes into (pointing away from it), or null. */
    @Nullable
    public net.minecraft.core.Direction driveFace() {
        BlockState s = getBlockState();
        if (!s.hasProperty(CabinetBlock.FACING)) return null;
        return driveSide().face(s.getValue(CabinetBlock.FACING));
    }

    public void setDriveSide(DriveSide side) {
        if (side == null || side == drive) return;
        drive = side;
        setChanged();
        if (level != null && !level.isClientSide()) {
            level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
            org.overengineer.bettacraft.tank.TankDrive.Bridge b = org.overengineer.bettacraft.tank.TankDrive.BRIDGE;
            if (b != null) b.release(level, this); // the next care step charges the new side
        }
    }

    public ItemStack filterItem() {
        return items.getStackInSlot(FILTER_SLOT);
    }

    // ------------------------------------------------------------------ M49 sump

    /** The sump item in the cabinet (empty if none). */
    public ItemStack sumpItem() {
        return items.getStackInSlot(SUMP_SLOT);
    }

    public void setSumpItem(ItemStack stack) {
        items.setStackInSlot(SUMP_SLOT, stack);
    }

    /** Whether a sump sits in the cabinet (client: as the server sent it). */
    public boolean hasSump() {
        return level != null && level.isClientSide() ? clientHasSump : !sumpItem().isEmpty();
    }

    // ------------------------------------------------------------------ M29.1 air pump

    /** Whether an air pump sits in the cabinet (client: as the server sent it). */
    public boolean hasAirPump() {
        return level != null && level.isClientSide() ? clientHasAirPump : !items.getStackInSlot(AIR_PUMP_SLOT).isEmpty();
    }

    @Override
    public double airShare() {
        return hasAirPump() ? 1.0 : 0.0;
    }

    @Override
    public boolean airRunning() {
        return hasAirPump() && airDriven > 0;
    }

    /** Outlets the air pump in the cabinet drives right now. */
    public int airDriven() {
        return airDriven;
    }

    @Override
    public void setAirDriven(int n) {
        if (n == airDriven) return;
        airDriven = n;
        setChanged();
        if (level != null && !level.isClientSide()) level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
    }

    // ------------------------------------------------------------------ M23 regulator and intake sponge

    private int regulator = 10;
    private boolean intakeSponge;

    @Override
    public int regulator() {
        return regulator;
    }

    @Override
    public void setRegulator(int v) {
        v = Math.max(0, Math.min(10, v));
        if (v == regulator) return;
        regulator = v;
        m23Changed();
    }

    @Override
    public boolean intakeSponge() {
        return intakeSponge;
    }

    @Override
    public void setIntakeSponge(boolean on) {
        if (on == intakeSponge) return;
        intakeSponge = on;
        m23Changed();
    }

    private void m23Changed() {
        setChanged();
        if (level != null && !level.isClientSide()) level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), net.minecraft.world.level.block.Block.UPDATE_CLIENTS);
    }

    private void saveM23(CompoundTag tag) {
        if (regulator != 10) tag.putInt("regulator", regulator);
        if (intakeSponge) tag.putBoolean("intake_sponge", true);
    }

    private void loadM23(CompoundTag tag) {
        regulator = tag.contains("regulator") ? Math.max(0, Math.min(10, tag.getIntOr("regulator", 0))) : 10;
        intakeSponge = tag.getBooleanOr("intake_sponge", false);
    }

    // ------------------------------------------------------------------ FilterHost

    @Override
    public boolean hasFilter() {
        return level != null && level.isClientSide() ? clientHasFilter : !filterItem().isEmpty();
    }

    /** M79.5: the cabinet's own heater slots (slot 0..1). */
    @Override
    public ItemStack heater(int slot) {
        return items.getStackInSlot(HEATER_SLOT0 + slot);
    }

    /** M79.5: into a free heater slot of the cabinet; M79.6: only while the group has a free place (2 per external filter). */
    @Override
    public boolean insertHeater(ItemStack heater) {
        if (!FilterHeaters.isHeater(heater)) return false;
        if (level != null && !level.isClientSide() && CabinetHeaters.room(level, this) <= 0) return false;
        for (int i = 0; i < FilterHeaters.SLOTS; i++) {
            if (items.getStackInSlot(HEATER_SLOT0 + i).isEmpty()) {
                items.setStackInSlot(HEATER_SLOT0 + i, heater.copyWithCount(1));
                return true;
            }
        }
        return false;
    }

    /**
     * M79.5: the heaters work without a filter in this cabinet; M79.6: as long as the group has the places for them (the care
     * loop moves the surplus out before it heats, {@link CabinetHeaters#enforceTank}).
     */
    @Override
    public boolean heatersNeedFilter() {
        return false;
    }

    /** M79.6: the heaters and coolers in this cabinet's heater slots. */
    public int ownHeaterCount() {
        int n = 0;
        for (int i = 0; i < FilterHeaters.SLOTS; i++) if (!items.getStackInSlot(HEATER_SLOT0 + i).isEmpty()) n++;
        return n;
    }

    /** M79.6: the empty heater slots of this cabinet that the group may still fill (server; the own slots on the client). */
    @Override
    public int freeHeaterSlots() {
        int own = FilterHeaters.SLOTS - ownHeaterCount();
        return level == null || level.isClientSide() ? own : Math.min(own, CabinetHeaters.room(level, this));
    }

    /**
     * M79.5: heaters inside the filter item in the filter slot (put there before, when they lived in the filter) move into the
     * cabinet's free heater slots; what does not fit stays in the filter item. Returns how many moved.
     */
    public int takeFilterHeaters() {
        ItemStack f = items.getStackInSlot(FILTER_SLOT);
        if (f.isEmpty()) return 0;
        NonNullList<ItemStack> list = FilterHeaters.read(f);
        int moved = 0;
        // M79.6: at runtime only into the group's free places (this filter brings two); while loading the cabinet's own two
        // (its filter is there; a surplus of the group is moved out later, CabinetHeaters)
        int room = level == null || level.isClientSide() ? FilterHeaters.SLOTS : CabinetHeaters.room(level, this);
        for (int k = 0; k < list.size(); k++) {
            ItemStack h = list.get(k);
            if (h.isEmpty()) continue;
            if (moved >= room) break;
            for (int i = 0; i < FilterHeaters.SLOTS; i++) {
                if (!items.getStackInSlot(HEATER_SLOT0 + i).isEmpty()) continue;
                items.setStackInSlot(HEATER_SLOT0 + i, h.copyWithCount(1));
                list.set(k, ItemStack.EMPTY);
                moved++;
                break;
            }
        }
        if (moved > 0) {
            ItemStack nf = f.copy();
            FilterHeaters.write(nf, list);
            items.setStackInSlot(FILTER_SLOT, nf); // again here: nothing left to move, ends
        }
        return moved;
    }

    @Nullable
    @Override
    public BlockPos tankBlockPos() {
        return worldPosition.above();
    }

    // ------------------------------------------------------------------ menu

    @Override
    public Component getDisplayName() {
        return CabinetBlockItem.nameFor(wood);
    }

    @Nullable
    @Override
    public AbstractContainerMenu createMenu(int id, Inventory inv, Player player) {
        // M79.5: this cabinet alone (a client opened by a plain position reads a group of one); the block opens the whole
        // group with CabinetMenu.open
        return new CabinetMenu(id, inv, java.util.List.of(this), this);
    }

    // ------------------------------------------------------------------ NBT / sync / components

    @Override
    protected void saveAdditional(ValueOutput output) {
        CompoundTag tag = new CompoundTag();
        HolderLookup.Provider registries = NbtCompat.registries(this);
        super.saveAdditional(output);
        Schemas.CABINET.stamp(tag);
        tag.putString("wood", wood.toString());
        if (outlet != OutletSide.BACK) tag.putString("outlet", outlet.id()); // M22.4
        tag.putString("drive", drive.id()); // M41
        if (front != CabinetFrontSetting.AUTO) tag.putString("front", front.id()); // M44
        if (!joints) tag.putBoolean("joints", false);
        tag.put("items", items.serializeNBT(registries));
        if (airDriven > 0) tag.putInt("air_driven", airDriven); // M29.1
        saveM23(tag);
        spring.save(tag, "spring"); // M37
        NbtCompat.write(output, tag);
    }

    @Override
    protected void loadAdditional(ValueInput input) {
        CompoundTag raw = NbtCompat.read(input);
        HolderLookup.Provider registries = input.lookup();
        super.loadAdditional(input);
        CompoundTag tag = Schemas.CABINET.migrate(raw);
        Identifier w = Identifier.tryParse(tag.getStringOr("wood", ""));
        Identifier old = wood;
        wood = w == null ? DEFAULT_WOOD : w;
        outlet = OutletSide.byId(tag.getStringOr("outlet", "")); // M22.4: old cabinets keep the back wall
        drive = DriveSide.byId(tag.getStringOr("drive", "")); // M41: old cabinets take no shaft
        front = CabinetFrontSetting.byId(tag.getStringOr("front", "")); // M44: old cabinets: AUTO, with joints
        joints = !tag.contains("joints") || tag.getBooleanOr("joints", false);
        if (tag.contains("items")) {
            items.deserializeNBT(registries, tag.getCompoundOrEmpty("items"));
            if (items.getSlots() != SLOTS) {
                // M29.1: cabinets of older versions have no air pump slot (M79.5: no heater slots): keep their items, add the slots
                java.util.List<ItemStack> kept = new java.util.ArrayList<>();
                for (int i = 0; i < items.getSlots(); i++) kept.add(items.getStackInSlot(i));
                items.setSize(SLOTS);
                for (int i = 0; i < Math.min(kept.size(), SLOTS); i++) items.setStackInSlot(i, kept.get(i));
            }
            if (level == null || !level.isClientSide()) takeFilterHeaters(); // M79.5: heaters of a filter of an older version
        }
        airDriven = Math.max(0, tag.getIntOr("air_driven", 0));
        if (tag.contains("has_filter")) clientHasFilter = tag.getBooleanOr("has_filter", false);
        if (tag.contains("has_air_pump")) clientHasAirPump = tag.getBooleanOr("has_air_pump", false);
        clientHasSump = tag.contains("has_sump") ? tag.getBooleanOr("has_sump", false) : !items.getStackInSlot(SUMP_SLOT).isEmpty(); // M49
        loadM23(tag);
        if (level == null || !level.isClientSide()) spring.load(tag, "spring"); // M37 (not in the client copy)
        if (level != null && level.isClientSide()) afterClientUpdate(old);
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        CompoundTag tag = new CompoundTag();
        Schemas.CABINET.stamp(tag);
        tag.putString("wood", wood.toString());
        tag.putBoolean("has_filter", !filterItem().isEmpty());
        tag.putBoolean("has_air_pump", hasAirPump()); // M29.1
        tag.putBoolean("has_sump", hasSump()); // M49
        tag.putInt("air_driven", airDriven);
        tag.putString("outlet", outletSide().id()); // M22.4: the effective side
        tag.putString("drive", driveSide().id()); // M41: the effective side
        tag.putString("front", front.id()); // M44 (the client predicts its state with it)
        tag.putBoolean("joints", joints);
        saveM23(tag);
        tag.putInt("regulator", regulator());
        return tag;
    }

    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }

    public void onDataPacket(Connection net, ClientboundBlockEntityDataPacket pkt, HolderLookup.Provider registries) {
        handleUpdateTag(pkt.getTag(), registries);
    }

    public void handleUpdateTag(CompoundTag tag, HolderLookup.Provider registries) {
        Identifier old = wood;
        Identifier w = Identifier.tryParse(tag.getStringOr("wood", ""));
        wood = w == null ? DEFAULT_WOOD : w;
        clientHasFilter = tag.getBooleanOr("has_filter", false);
        clientHasAirPump = tag.getBooleanOr("has_air_pump", false); // M29.1
        clientHasSump = tag.getBooleanOr("has_sump", false); // M49
        airDriven = Math.max(0, tag.getIntOr("air_driven", 0));
        outlet = OutletSide.byId(tag.getStringOr("outlet", ""));
        drive = DriveSide.byId(tag.getStringOr("drive", "")); // M41
        front = CabinetFrontSetting.byId(tag.getStringOr("front", "")); // M44
        joints = !tag.contains("joints") || tag.getBooleanOr("joints", false);
        loadM23(tag);
        afterClientUpdate(old);
    }

    /** M52b: NeoForge 21.11 hands the client update over as a value input (the same handling as the compound). */
    public void handleUpdateTag(net.minecraft.world.level.storage.ValueInput input) {
        handleUpdateTag(org.overengineer.bettacraft.util.NbtCompat.read(input), org.overengineer.bettacraft.util.NbtCompat.registries(this));
    }

    /** M52b: NeoForge 21.11 hands the update packet's data over as a value input. */
    public void onDataPacket(Connection net, net.minecraft.world.level.storage.ValueInput input) {
        net.minecraft.nbt.CompoundTag tag = org.overengineer.bettacraft.util.NbtCompat.read(input);
        if (!tag.isEmpty()) handleUpdateTag(tag, org.overengineer.bettacraft.util.NbtCompat.registries(this));
    }

    private void afterClientUpdate(Identifier oldWood) {
        if (level == null || !level.isClientSide()) return;
        if (clientHasFilter && !isRemoved()) CLIENT_FILTERS.add(this);
        else CLIENT_FILTERS.remove(this);
        if (clientHasAirPump && !isRemoved()) CLIENT_AIR_PUMPS.add(this);
        else CLIENT_AIR_PUMPS.remove(this);
        if (!oldWood.equals(wood)) {
            org.overengineer.bettacraft.platform.Platform.get().requestModelDataUpdate(this);
            level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_ALL_IMMEDIATE);
        }
    }

    public void onLoad() {
        org.overengineer.bettacraft.platform.Platform.get().requestModelDataUpdate(this); // NeoForge's default onLoad
        if (level != null && level.isClientSide() && clientHasFilter) CLIENT_FILTERS.add(this);
        if (level != null && level.isClientSide() && clientHasAirPump) CLIENT_AIR_PUMPS.add(this);
        // M44: the front of a cabinet of an older version (or after the feature switch changed) is set a tick later
        if (level instanceof net.minecraft.server.level.ServerLevel sl) sl.scheduleTick(worldPosition, getBlockState().getBlock(), 1);
        if (level != null && !level.isClientSide()) SERVER_LOADED.add(this);
    }

    @Override
    public void setLevel(net.minecraft.world.level.Level level) {
        super.setLevel(level);
        if (!level.isClientSide()) SERVER_LOADED.add(this); // M44.1: also a cabinet placed in this tick
    }

    @Override
    public void setRemoved() {
        super.setRemoved();
        // M41: a shaft at this cabinet stops costing stress
        org.overengineer.bettacraft.tank.TankDrive.Bridge b = org.overengineer.bettacraft.tank.TankDrive.BRIDGE;
        if (b != null && level != null && !level.isClientSide()) b.release(level, this);
        CLIENT_FILTERS.remove(this);
        CLIENT_AIR_PUMPS.remove(this);
        SERVER_LOADED.remove(this);
    }

    public void onChunkUnloaded() {
        CLIENT_FILTERS.remove(this);
        CLIENT_AIR_PUMPS.remove(this);
        SERVER_LOADED.remove(this);
    }

    @Override
    public org.overengineer.bettacraft.platform.model.ModelValues modelValues() {
        return org.overengineer.bettacraft.platform.model.ModelValues.builder().with(WOOD_STATE, woodState()).build();
    }

    @Override
    protected void applyImplicitComponents(DataComponentGetter input) {
        super.applyImplicitComponents(input);
        Identifier w = input.get(ModDataComponents.WOOD.get());
        if (w != null) wood = w;
        outlet = OutletSide.byId(input.get(ModDataComponents.OUTLET_SIDE.get())); // M22.4
        drive = DriveSide.byId(input.get(ModDataComponents.DRIVE_SIDE.get())); // M41
        front = CabinetFrontSetting.byId(input.get(ModDataComponents.CABINET_FRONT.get())); // M44
        joints = !Boolean.FALSE.equals(input.get(ModDataComponents.CABINET_JOINTS.get()));
    }

    @Override
    protected void collectImplicitComponents(DataComponentMap.Builder components) {
        super.collectImplicitComponents(components);
        components.set(ModDataComponents.WOOD.get(), wood);
        if (outlet != OutletSide.BACK) components.set(ModDataComponents.OUTLET_SIDE.get(), outlet.id()); // M22.4: only when set
        if (drive != DriveSide.NONE) components.set(ModDataComponents.DRIVE_SIDE.get(), drive.id()); // M41: only when set
        if (front != CabinetFrontSetting.AUTO) components.set(ModDataComponents.CABINET_FRONT.get(), front.id()); // M44: only when set
        if (!joints) components.set(ModDataComponents.CABINET_JOINTS.get(), false);
    }

    @Override
    public void removeComponentsFromTag(ValueOutput output) {
        output.discard("wood");
        output.discard("outlet");
        output.discard("drive");
        output.discard("front");
        output.discard("joints");
    }
}
