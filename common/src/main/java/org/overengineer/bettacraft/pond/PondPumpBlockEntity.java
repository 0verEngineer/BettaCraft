package org.overengineer.bettacraft.pond;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import org.overengineer.bettacraft.config.Feature;
import org.overengineer.bettacraft.config.Features;
import org.overengineer.bettacraft.config.ServerConfig;
import org.overengineer.bettacraft.equipment.FeederBlockEntity;
import org.overengineer.bettacraft.platform.fluid.FluidStack;
import org.overengineer.bettacraft.platform.fluid.IFluidHandler;
import org.overengineer.bettacraft.registry.ModBlockEntities;
import org.overengineer.bettacraft.tank.CareHost;
import org.overengineer.bettacraft.tank.TankData;

/**
 * M71: the pond pump's block entity: the pond's data ({@link PondData}, saved), the last scan of its water ({@link PondScan},
 * not saved: the pump scans again after loading) and what the care step worked out. While its status is
 * {@link PondStatus#POND} it is in the index ({@link Ponds}) as the pond's {@link Ponds.PondView}, and the animals in its water
 * live with it as their {@link CareHost}.
 */
public class PondPumpBlockEntity extends BlockEntity implements Ponds.PondView, CareHost, net.minecraft.world.MenuProvider {
    static final int CARE_INTERVAL = 20;
    /** M71: the bench log: time of the scans and care steps of every pump, and how often. */
    public static volatile long scanNanos, careNanos;
    public static volatile int scanRuns, careRuns;

    PondData data = new PondData();
    PondStatus status = PondStatus.UNKNOWN;
    @Nullable
    BlockPos primary;
    @Nullable
    PondScan.Result scan;
    long lastScan = Long.MIN_VALUE;
    boolean rescanSoon;
    long lastCareTick = -1;
    boolean registered;
    /** Test seams of this pump (null: the real weather). */
    public final PondClimate.Overrides overrides = new PondClimate.Overrides();

    // worked out by the care step (the snapshot, the animals' care)
    float airTemp = Float.NaN;
    boolean crowded;
    double stocking, filterBlocks, oxygenExchange;
    /** M72: what the multiblock filters on the lines did for the pond in their last batch (count, cleaning, heating, cooling). */
    int mbFilters;
    double mbClean, heatBlocks, coolBlocks;
    int iceBlocks, plants;
    /** M76 (N7): where the pond froze its surface (only that ice thaws again; a player's ice on the water stays). Saved. */
    final it.unimi.dsi.fastutil.longs.LongLinkedOpenHashSet frozenIce = new it.unimi.dsi.fastutil.longs.LongLinkedOpenHashSet();
    /** M76: loaded from a pump saved before M76 (its ice was only counted): the first care step takes the ice there as its own. */
    boolean frozenIceUnknown;
    boolean rainingNow;
    final List<UUID> inhabitants = new ArrayList<>();
    PondDevices.Devices devices = PondDevices.Devices.NONE;
    long devicesAt = Long.MIN_VALUE;
    int devicesVersion = -1;
    /** M74: what the water features did in the last care step. */
    org.overengineer.bettacraft.pond.feature.PondWaterFeatures.Result features = org.overengineer.bettacraft.pond.feature.PondWaterFeatures.Result.NONE;
    /** M74: multiblock filters whose inlet or outlet faces the pond's water (they tell the pump every batch), with the time. */
    private final java.util.Map<org.overengineer.bettacraft.filter.FilterPumpHeadBlockEntity, Long> direct = new java.util.LinkedHashMap<>();
    /** M74: the FE store for the water features the pump feeds ({@code power.costs} on; a capability then). */
    private final org.overengineer.bettacraft.plumbing.DeviceEnergy energy = new org.overengineer.bettacraft.plumbing.DeviceEnergy(20000, this::setChanged);

    public PondPumpBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.POND_PUMP.get(), pos, state);
    }

    public PondData data() {
        return data;
    }

    public PondStatus status() {
        return status;
    }

    @Nullable
    public BlockPos primary() {
        return primary;
    }

    @Nullable
    public PondScan.Result scan() {
        return scan;
    }

    public List<UUID> inhabitantIds() {
        return List.copyOf(inhabitants);
    }

    public float airTemp() {
        return airTemp;
    }

    public boolean crowded() {
        return crowded;
    }

    public PondDevices.Devices devices() {
        return devices;
    }

    /** M74: the FE store of the pump (its water features). */
    public org.overengineer.bettacraft.plumbing.DeviceEnergy energy() {
        return energy;
    }

    /** M74: what the water features did in the last care step. */
    public org.overengineer.bettacraft.pond.feature.PondWaterFeatures.Result waterFeatures() {
        return features;
    }

    /** M74: a multiblock filter with an inlet or outlet in the pond's water (a candidate for the pond, checked by {@link PondDevices}). */
    public void noteDirectFilter(org.overengineer.bettacraft.filter.FilterPumpHeadBlockEntity head, long now) {
        if (direct.put(head, now) == null) devicesAt = Long.MIN_VALUE; // a new one: look at the devices again
    }

    /** M74: the filters that told the pump within the last {@link org.overengineer.bettacraft.filter.FilterPumpHeadBlockEntity#POND_CLAIM_TICKS}. */
    List<org.overengineer.bettacraft.filter.FilterPumpHeadBlockEntity> directFilters(long now) {
        direct.entrySet().removeIf(e -> e.getKey().isRemoved() || now - e.getValue() > org.overengineer.bettacraft.filter.FilterPumpHeadBlockEntity.POND_CLAIM_TICKS || now < e.getValue());
        return List.copyOf(direct.keySet());
    }

    /** M74: the role of the side {@code d}. */
    public PondFaceRole role(net.minecraft.core.Direction d) {
        return data.role(d);
    }

    /**
     * M74: sets the role of side {@code d} (the wrench, the menu); the player's choice ends the M72 rule of a pump from an older world.
     * The devices are looked for again at once.
     */
    public void setRole(net.minecraft.core.Direction d, PondFaceRole r) {
        data.setRole(d, r);
        data.legacyLines = false;
        data.rolesPending = false;
        devicesAt = Long.MIN_VALUE;
        setChanged();
        if (level != null && !level.isClientSide()) level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
    }

    /** M74: the next role of side {@code d} ({@code back}: the one before); returns it. */
    public PondFaceRole cycleRole(net.minecraft.core.Direction d, boolean back) {
        PondFaceRole r = data.role(d).next(back);
        setRole(d, r);
        return r;
    }

    /** The oxygen exchange per day of the last care step (surface without ice, devices). */
    public double oxygenExchange() {
        return oxygenExchange;
    }

    /** Ice blocks on the surface at the last care step. */
    public int iceBlocks() {
        return iceBlocks;
    }

    /** Water blocks the filters, the pump, the surface and the plants keep clean (last care step). */
    public double filterBlocks() {
        return filterBlocks;
    }

    /** M72: the multiblock filters that ran for the pond in their last batch. */
    public int multiblockFilters() {
        return mbFilters;
    }

    /** M72: water blocks the multiblock filters keep clean in the pond (their share, x ponds.multiblockFilterFactor). */
    public double multiblockClean() {
        return mbClean;
    }

    /** M72: heating capacity (water blocks) that works for the pond now (its share of the filters' pond heater segments, powered). */
    public double heatBlocks() {
        return heatBlocks;
    }

    /** M72: cooling capacity (water blocks) that works for the pond now. */
    public double coolBlocks() {
        return coolBlocks;
    }

    /** The stocking of the pond in adult fish (last care step). */
    public double stocking() {
        return stocking;
    }

    /** Scan again within a quarter of a second (a block next to the pump or in the water changed). */
    public void rescanSoon() {
        rescanSoon = true;
    }

    static void serverTick(Level level, BlockPos pos, BlockState state, PondPumpBlockEntity be) {
        if (!(level instanceof ServerLevel server)) return;
        if (!Features.enabled(Feature.PONDS)) {
            if (be.registered) be.unregister();
            return;
        }
        long now = level.getGameTime();
        int every = ServerConfig.getOr(ServerConfig.POND_RESCAN_TICKS, 100);
        if (be.lastScan == Long.MIN_VALUE || be.rescanSoon && now - be.lastScan >= 5 || now - be.lastScan >= every || now < be.lastScan) {
            be.rescan(server);
        }
        if ((now + pos.asLong()) % CARE_INTERVAL != 0) return;
        long dt = be.lastCareTick < 0 ? CARE_INTERVAL : Math.max(0, now - be.lastCareTick);
        if (!ServerConfig.getOr(ServerConfig.SIMULATE_UNLOADED_TIME, false)) dt = Math.min(dt, CARE_INTERVAL * 5L);
        be.lastCareTick = now;
        if (be.status != PondStatus.POND) return;
        if (!be.verify(server)) {
            be.rescan(server);
            if (be.status != PondStatus.POND) return;
        }
        long t0 = System.nanoTime();
        PondCare.care(server, be, dt);
        careNanos += System.nanoTime() - t0;
        careRuns++;
    }

    /** Scans the water now (also used by GameTests and the command). */
    public PondScan.Result rescan(ServerLevel level) {
        lastScan = level.getGameTime();
        rescanSoon = false;
        PondScan.Result r = PondScan.scan(level, worldPosition, ServerConfig.getOr(ServerConfig.POND_MAX_WATER_BLOCKS, 1024), overrides.open);
        scanNanos += r.nanos();
        scanRuns++;
        if (r.status() == PondStatus.UNLOADED) return r; // keep the last result
        PondStatus before = status;
        status = r.status();
        primary = r.primary();
        scan = r.status() == PondStatus.POND ? r : null;
        if (status == PondStatus.POND) {
            Ponds.register(level, this, r.blocks());
            registered = true;
            devicesAt = Long.MIN_VALUE;
        } else if (registered) {
            unregister();
        }
        if (before != status) PondCare.statusChanged(level, this, before);
        BlockState s = getBlockState();
        if (s.hasProperty(PondPumpBlock.ACTIVE) && s.getValue(PondPumpBlock.ACTIVE) != (status == PondStatus.POND)) {
            level.setBlock(worldPosition, s.setValue(PondPumpBlock.ACTIVE, status == PondStatus.POND), Block.UPDATE_CLIENTS);
        }
        setChanged();
        return r;
    }

    /** Whether every block of the last scan is still water or ice (cheap: no walk); false: scan again. */
    boolean verify(ServerLevel level) {
        if (scan == null) return false;
        BlockPos.MutableBlockPos q = new BlockPos.MutableBlockPos();
        for (long l : scan.blocks()) {
            q.set(l);
            if (!level.isLoaded(q)) continue;
            BlockState s = level.getBlockState(q);
            if (!PondScan.isWater(s.getFluidState()) && !PondScan.isIce(s)) return false;
        }
        return true;
    }

    /** The devices on the pump's lines (found again when a pipe changed or after 5 seconds). */
    PondDevices.Devices devices(ServerLevel level) {
        long now = level.getGameTime();
        int v = org.overengineer.bettacraft.plumbing.PipeNetwork.version();
        if (devicesAt == Long.MIN_VALUE || v != devicesVersion || now - devicesAt >= 100 || now < devicesAt) {
            devices = PondDevices.find(level, this);
            devicesAt = now;
            devicesVersion = v;
        }
        return devices;
    }

    void unregister() {
        if (level != null) Ponds.unregister(level, data.id());
        registered = false;
    }

    /** The pump was broken: out of the index. */
    void forget() {
        unregister();
    }

    @Override
    public void setRemoved() {
        super.setRemoved();
        unregister();
    }

    /** Fill-only water handler for the pipes (water pumps, other mods): tops the level up. */
    public IFluidHandler fluidHandler() {
        return new IFluidHandler() {
            @Override public int getTanks() { return 1; }
            @Override public FluidStack getFluidInTank(int tank) { return FluidStack.EMPTY; }
            @Override public int getTankCapacity(int tank) { return (int) Math.min(Integer.MAX_VALUE, PondCare.capacityMb(PondPumpBlockEntity.this)); }
            @Override public boolean isFluidValid(int tank, FluidStack stack) { return org.overengineer.bettacraft.registry.ModFluids.isWater(stack.getFluid()); }
            @Override public int fill(FluidStack resource, FluidAction action) { return PondCare.fill(PondPumpBlockEntity.this, resource, action.execute()); }
            @Override public FluidStack drain(FluidStack resource, FluidAction action) { return FluidStack.EMPTY; }
            @Override public FluidStack drain(int maxDrain, FluidAction action) { return FluidStack.EMPTY; }
        };
    }

    // ------------------------------------------------------------------ menu (M71 part D)

    @Override
    public net.minecraft.network.chat.Component getDisplayName() {
        return net.minecraft.network.chat.Component.translatable("gui.bettacraft.pond.title");
    }

    @Override
    public net.minecraft.world.inventory.AbstractContainerMenu createMenu(int id, net.minecraft.world.entity.player.Inventory inv, net.minecraft.world.entity.player.Player player) {
        return new PondMenu(id, inv, this);
    }

    // ------------------------------------------------------------------ PondView

    @Override
    public BlockPos pumpPos() {
        return worldPosition;
    }

    @Override
    public UUID id() {
        return data.id();
    }

    @Override
    public float waterTemp() {
        return Float.isNaN(data.waterTemp) ? 20.0F : data.waterTemp;
    }

    @Override
    public double salinityPpt() {
        return data.salinity;
    }

    @Override
    public double nitrate() {
        return data.nitrate;
    }

    @Override
    public double waterQuality() {
        return data.quality;
    }

    @Override
    public boolean frozen() {
        return scan != null && iceBlocks > 0 && iceBlocks * 2 >= Math.max(1, scan.surface().length);
    }

    @Override
    public int waterBlocks() {
        return scan == null ? 0 : scan.waterBlocks();
    }

    @Override
    public boolean contains(BlockPos pos) {
        return status == PondStatus.POND && scan != null && scan.blocks().contains(pos.asLong());
    }

    @Override
    public void log(String key, Object... args) {
        String[] a = new String[args.length];
        for (int i = 0; i < args.length; i++) a[i] = String.valueOf(args[i]);
        if (level instanceof ServerLevel s) PondCare.log(s, this, key, a);
    }

    // ------------------------------------------------------------------ CareHost

    @Override
    public float careWaterTemp() {
        return waterTemp();
    }

    @Override
    public double careSalinity() {
        return data.salinity;
    }

    @Override
    public double careQuality() {
        return data.quality;
    }

    @Override
    public boolean careWaterBad() {
        return PondCare.waterBad(this);
    }

    @Override
    public boolean careCrowded() {
        return crowded;
    }

    @Override
    public boolean careLowOxygen(boolean labyrinth) {
        return PondCare.lowOxygen(this, labyrinth);
    }

    @Override
    public boolean careNitrateHigh() {
        return org.overengineer.bettacraft.tank.TankNitrate.enabled() && data.nitrate >= org.overengineer.bettacraft.tank.TankNitrate.stressFrom();
    }

    @Override
    public boolean careCleaners() {
        return false;
    }

    @Nullable
    @Override
    public TankData careTank() {
        return null;
    }

    @Nullable
    @Override
    public FeederBlockEntity careFeeder(ServerLevel level) {
        return PondFeeding.feederOver(level, this);
    }

    @Override
    public void careLog(ServerLevel level, String key, String... args) {
        PondCare.log(level, this, key, args);
    }

    @Override
    public void careChanged() {
        setChanged();
    }

    @Override
    public void careDirty() {
        setChanged();
    }

    @Override
    public void careGrownUp(ServerLevel level, Entity animal) {
        // no tank advancements for pond animals
    }

    @Override
    public void careDied(ServerLevel level, Entity animal, String cause) {
        inhabitants.remove(animal.getUUID());
    }

    // ------------------------------------------------------------------ persistence

    @Override
    protected void saveAdditional(net.minecraft.world.level.storage.ValueOutput output) {
        super.saveAdditional(output);
        CompoundTag tag = new CompoundTag();
        tag.put("pond", data.save());
        energy.save(tag); // M74
        tag.putString("status", status.key());
        if (primary != null) tag.put("primary", org.overengineer.bettacraft.util.NbtCompat.writeBlockPos(primary));
        tag.putLongArray("frozenIce", frozenIce.toLongArray()); // M76
        org.overengineer.bettacraft.util.NbtCompat.write(output, tag);
    }

    @Override
    protected void loadAdditional(net.minecraft.world.level.storage.ValueInput input) {
        super.loadAdditional(input);
        CompoundTag tag = org.overengineer.bettacraft.util.NbtCompat.read(input);
        if (tag.contains("pond")) data = PondData.load(tag.getCompoundOrEmpty("pond"));
        energy.load(tag); // M74
        devicesAt = Long.MIN_VALUE;
        status = PondStatus.byKey(tag.getStringOr("status", ""));
        if (status == PondStatus.POND) status = PondStatus.UNKNOWN; // scanned again before it works
        primary = org.overengineer.bettacraft.util.NbtCompat.readBlockPos(tag, "primary").orElse(null);
        frozenIce.clear();
        tag.getLongArray("frozenIce").ifPresent(a -> { for (long l : a) frozenIce.add(l); });
        frozenIceUnknown = tag.contains("pond") && !tag.contains("frozenIce"); // M76: saved before M76
    }

    /** M76: the surface blocks the pond froze itself (tests, overlays). */
    public java.util.Set<BlockPos> frozenIce() {
        java.util.Set<BlockPos> out = new java.util.HashSet<>();
        for (long l : frozenIce) out.add(BlockPos.of(l));
        return out;
    }
}
