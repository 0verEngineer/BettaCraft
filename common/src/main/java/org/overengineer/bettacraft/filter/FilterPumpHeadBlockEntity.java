package org.overengineer.bettacraft.filter;

import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.level.storage.ValueInput;
import org.overengineer.bettacraft.util.NbtCompat;
import org.overengineer.bettacraft.config.Features;
import org.overengineer.bettacraft.config.Feature;
import java.util.ArrayList;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import org.overengineer.bettacraft.platform.fluid.IFluidHandler;
import org.overengineer.bettacraft.config.CommonConfig;
import org.overengineer.bettacraft.config.ServerConfig;
import org.overengineer.bettacraft.equipment.Regulator;
import org.overengineer.bettacraft.plumbing.DeviceEnergy;
import org.overengineer.bettacraft.plumbing.FluidMoves;
import org.overengineer.bettacraft.plumbing.PipeNetwork;
import org.overengineer.bettacraft.registry.ModBlockEntities;
import org.overengineer.bettacraft.tank.TankBlockEntity;
import org.overengineer.bettacraft.tank.TankNitrate;

/**
 * M24: the pump head of a multiblock external filter ({@link MultiblockFilter}). Every {@link PipeNetwork#WINDOW} ticks
 * it pulls a batch of water through an inlet and pushes it out of an outlet (half a water pump x regulator, slower with
 * clogged sponges), finds the tank both lead to, cleans it by its media and lets the media clog with the tank's
 * stocking. Shows everything in its screen (synced: chambers, media, flow, tank, problem).
 * <p>
 * M40 ({@code features.pipes.filterLines}): it serves every tank its lines reach ({@link MultiblockFilter#links}); the
 * cleaning and the flow are shared by the tanks' water volumes, a tank without guards (or with a pipe through it) gets
 * nothing and a warning. A pump head from before M40 is marked {@code retrofit} by its schema migration: its warnings say
 * that the update asks for the guards now (D2), until every tank of it is guarded.
 */
public class FilterPumpHeadBlockEntity extends BlockEntity implements Regulator.Device, org.overengineer.bettacraft.winding.Windable,
        org.overengineer.bettacraft.equipment.PowerState {
    /** M69.5: the last batch stood still for lack of FE (server; the look is {@link FilterPartBlock#ACTIVE}). */
    private boolean noPower;

    @Override
    public boolean lacksPower() {
        return noPower;
    }

    private int power = 10;
    /** M72: the store holds ten batches of the pond heaters of a full-size pond at HARD costs (it was 20000 FE). */
    private final DeviceEnergy energy = new DeviceEnergy(200000, this::setChanged);

    /**
     * M72 synced: the pond heater and cooler segments of the filter that count (at most {@link MultiblockFilter#MAX_SEGMENTS}), the
     * ignored ones beyond that and whether {@code features.ponds.pondHeaters} is off (they do nothing then). Their capacity works for
     * every pond and tank the filter runs for, shared by their water volumes like the cleaning ({@link MultiblockFilter#serve}).
     */
    private int segHeaters, segCoolers;
    private List<BlockPos> ignoredSegments = List.of();
    private boolean segmentsOff;

    /** M72: a pond whose pump found this filter on its lines (refreshed by every care step of the pond, see {@link #claimPond}). */
    public record PondClaim(BlockPos pump, long waterMb, int blocks, @Nullable Boolean heating, double load, long time) {}

    private final java.util.Map<BlockPos, PondClaim> ponds = new java.util.LinkedHashMap<>();
    /** M72 synced: the ponds the filter ran for in its last batch (pump, share in percent, cleaning, heat, cool). */
    private List<PondLink> pondLinks = List.of();
    /** M72 synced: the pond heaters lacked FE in the last batch (power.costs on). */
    private boolean heatNoPower;

    /** M72: one pond of the filter as the screen and the overlays show it. */
    public record PondLink(BlockPos pump, int percent, double clean, double heat, double cool) {}

    /** A claim counts this long after the pond's last care step (a care step every second, the devices found every 5 s). */
    public static final long POND_CLAIM_TICKS = 60;
    // synced state
    private MultiblockFilter.Problem problem = MultiblockFilter.Problem.NONE;
    private int chambers, inlets, outlets, flow;
    private double cleanBlocks;
    @Nullable
    private BlockPos tank;
    /** Per chamber: medium ordinal and dirt in percent. */
    private int[] media = new int[0];
    private long lastScan = Long.MIN_VALUE;
    private MultiblockFilter.Structure structure;
    /** M40: the tanks of the filter (looked up with the structure, and when a filter pipe changed). */
    private List<MultiblockFilter.Link> links = List.of();
    private int linkVersion = -1;
    private boolean linksStale = true;
    /** M68: mB per tick the filter's lines let through at most (synced; -1: no limit by pipes). */
    private int lineLimit = -1;
    /** M40 synced: per tank of the filter its status, flow and cleaning. */
    private List<TankLink> tanks = List.of();
    /** M40 (D2): built before M40 (set by the schema migration); cleared once every tank of the filter is guarded. */
    private boolean retrofit;
    /** M40: the players already told in chat about the missing guards of this pre-M40 filter (once per server run). */
    private final java.util.Set<java.util.UUID> told = new java.util.HashSet<>();

    /** M40: one tank of the filter as the screen shows it. */
    /** M66: {@code blocks} = the water blocks of the tank (what the cleaning is for). */
    public record TankLink(BlockPos tank, MultiblockFilter.LinkStatus status, int flow, double clean, int percent, int blocks) {}

    public FilterPumpHeadBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.FILTER_PUMP_HEAD.get(), pos, state);
    }

    public DeviceEnergy energy() { return energy; }

    /** M72: heating capacity of the counted pond heater segments (water blocks; 0 while the switch is off). */
    public int heatBlocks() {
        return segmentsOff ? 0 : segHeaters * MultiblockFilter.SEGMENT_BLOCKS;
    }

    /** M72: cooling capacity of the counted pond cooler segments (water blocks). */
    public int coolBlocks() {
        return segmentsOff ? 0 : segCoolers * MultiblockFilter.SEGMENT_BLOCKS;
    }

    /** M72: counted pond heater segments. */
    public int heaterCount() {
        return segHeaters;
    }

    /** M72: counted pond cooler segments. */
    public int coolerCount() {
        return segCoolers;
    }

    /** M72: the segments beyond {@link MultiblockFilter#MAX_SEGMENTS} (not counted; the screen and the overlays say so). */
    public List<BlockPos> ignoredSegments() {
        return ignoredSegments;
    }

    /** M72: {@code features.ponds.pondHeaters} is off: the segments do nothing. */
    public boolean segmentsOff() {
        return segmentsOff;
    }

    /** M72: takes the segments of the scanned structure (and the switch); true when that changed what the client shows. */
    private boolean segments(MultiblockFilter.Structure s) {
        int h = s.heaters().size(), c = s.coolers().size();
        boolean off = !Features.enabled(Feature.POND_HEATERS);
        boolean changed = h != segHeaters || c != segCoolers || off != segmentsOff || !s.ignored().equals(ignoredSegments);
        segHeaters = h;
        segCoolers = c;
        segmentsOff = off;
        ignoredSegments = List.copyOf(s.ignored());
        return changed;
    }

    /** M72: the ponds of the last batch (synced). */
    public List<PondLink> pondLinks() { return pondLinks; }

    /** M72: the pond heaters stood still for lack of FE in the last batch. */
    public boolean heatNoPower() { return heatNoPower; }

    /**
     * M72: the pond pump at {@code pump} found this filter on its lines (its care step, every second): the filter runs for that
     * pond from its next batch on, with {@code waterMb} of water ({@code blocks} water blocks) for the share, the heaters when
     * {@code heating} is true (the coolers when false, none when null) and the pond's stocking {@code load} for the clogging.
     */
    public void claimPond(ServerLevel level, BlockPos pump, long waterMb, int blocks, @Nullable Boolean heating, double load) {
        ponds.put(pump.immutable(), new PondClaim(pump.immutable(), waterMb, blocks, heating, load, level.getGameTime()));
    }

    /** M72: the claims of ponds whose care ran lately (older ones are forgotten). */
    private List<PondClaim> freshPonds(long now) {
        if (!Features.enabled(Feature.PONDS) || !Features.enabled(Feature.POND_DEVICES)) {
            ponds.clear();
            return List.of();
        }
        ponds.values().removeIf(c -> now - c.time() > POND_CLAIM_TICKS || now < c.time());
        return List.copyOf(ponds.values());
    }

    /** M37: the spring the crank winds ({@code features.power.winding}): the pump runs on it (six charges) while its FE is short. */
    private final org.overengineer.bettacraft.winding.WindSpring spring =
            org.overengineer.bettacraft.winding.WindSpring.of(org.overengineer.bettacraft.winding.Winding.Device.MULTIBLOCK_FILTER, this::setChanged);

    @Override
    public org.overengineer.bettacraft.winding.WindSpring windSpring() {
        return spring;
    }

    @Override
    public org.overengineer.bettacraft.winding.Winding.Device windDevice() {
        return org.overengineer.bettacraft.winding.Winding.Device.MULTIBLOCK_FILTER;
    }

    public MultiblockFilter.Problem problem() { return problem; }
    public int chambers() { return chambers; }
    public int inlets() { return inlets; }
    public int outlets() { return outlets; }
    /** mB per tick in the last batch. */
    public int flow() { return flow; }
    public double cleanBlocks() { return cleanBlocks; }
    @Nullable public BlockPos servedTank() { return tank; }
    /** M40: every tank of the filter with its status. */
    public List<TankLink> tanks() { return tanks; }
    /** M40 (D2): a filter from before M40 that still lacks guards. */
    public boolean retrofit() { return retrofit; }
    public int[] media() { return media; }
    /** M68: mB per tick the filter's lines let through at most (-1: no limit by pipes, e.g. connectors at the tank). */
    public int lineLimit() { return lineLimit; }

    /** The parts of the filter (scanned again at most every 40 ticks). */
    public MultiblockFilter.Structure structure(ServerLevel level) {
        long now = level.getGameTime();
        if (structure == null || now - lastScan >= 40 || now < lastScan || !connectorsStand(level, structure)) {
            structure = MultiblockFilter.scan(level, worldPosition);
            lastScan = now;
            linksStale = true;
        }
        return structure;
    }

    /**
     * M72: whether the inlets and outlets of the cached structure are still there (another block placed into one, e.g. a plant at a
     * pond, made the filter read a facing that block does not have); false: scan again.
     */
    private static boolean connectorsStand(ServerLevel level, MultiblockFilter.Structure s) {
        for (List<BlockPos> l : List.of(s.inlets(), s.outlets())) {
            for (BlockPos p : l) if (!(level.getBlockState(p).getBlock() instanceof FilterPartBlock)) return false;
        }
        for (List<BlockPos> l : List.of(s.heaters(), s.coolers())) { // M72: a broken segment stops counting at once
            for (BlockPos p : l) if (!MultiblockFilter.isSegment(level.getBlockState(p))) return false;
        }
        return true;
    }

    /** M40: the tanks of the filter, looked up again when the parts were scanned or a filter pipe changed. */
    public List<MultiblockFilter.Link> currentLinks(ServerLevel level) {
        MultiblockFilter.Structure s = structure(level);
        if (linksStale || linkVersion != PipeNetwork.version()) {
            linkVersion = PipeNetwork.version();
            linksStale = false;
            links = s.formed() && Features.enabled(Feature.FILTER_LINES) ? MultiblockFilter.links(level, s) : List.of();
        }
        return links;
    }

    static void serverTick(Level level, BlockPos pos, BlockState state, FilterPumpHeadBlockEntity be) {
        if ((level.getGameTime() + pos.asLong()) % PipeNetwork.WINDOW != 0) return;
        be.run((ServerLevel) level, false);
    }

    /** Forgets the structure so the next run scans again (a part was placed or broken; tests). */
    public void rescan() {
        structure = null;
        linksStale = true;
    }

    /** One batch (public for the GameTests; {@code force} scans the parts again first). */
    public int run(ServerLevel level, boolean force) {
        long now = level.getGameTime();
        if (force) rescan();
        MultiblockFilter.Structure s = structure(level);
        if (segments(s)) changedLinks = true; // M72: the pond heater and cooler segments
        if (s.formed()) notePonds(level, s, now); // M74: an inlet or outlet in a pond's water
        List<FilterChamberBlockEntity> ch = new ArrayList<>();
        for (BlockPos p : s.chambers()) if (level.getBlockEntity(p) instanceof FilterChamberBlockEntity c) ch.add(c);
        if (!Features.enabled(Feature.FILTER_LINES)) {
            links = List.of();
            tanks = List.of();
            return runSingle(level, s, ch);
        }
        currentLinks(level);
        // M68: what the lines carry, and a short circuit (a line that also touches a port of another role) stops the filter
        MultiblockFilter.Flow lineFlow = s.formed() ? MultiblockFilter.flow(level, s) : null;
        boolean shortCircuit = lineFlow != null && lineFlow.shortCircuit();
        // every tank: guarded? water in it?
        List<MultiblockFilter.LinkStatus> st = new ArrayList<>();
        List<MultiblockFilter.Link> working = new ArrayList<>();
        for (MultiblockFilter.Link l : links) {
            MultiblockFilter.LinkStatus x = l.tank().isRemoved() ? MultiblockFilter.LinkStatus.NO_WATER : MultiblockFilter.status(level, l);
            st.add(x);
            if (x == MultiblockFilter.LinkStatus.OK && !shortCircuit) working.add(l);
        }
        // M72: the ponds whose pumps found the filter on their lines (a pond needs no guards)
        List<PondClaim> pondsNow = s.formed() && !shortCircuit ? freshPonds(now) : List.of();
        int nt = working.size(), np = pondsNow.size();
        long[] water = new long[nt + np];
        for (int i = 0; i < nt; i++) water[i] = working.get(i).water();
        for (int j = 0; j < np; j++) water[nt + j] = pondsNow.get(j).waterMb();
        double[] part = MultiblockFilter.shares(water);
        int[] flows = new int[water.length];
        double[] cleans = new double[water.length], heats = new double[water.length], cools = new double[water.length];
        int moved = 0;
        double clean = 0;
        BlockPos served = null;
        boolean any = false;
        double share = Regulator.share(power);
        noPower = false;
        boolean heatPowerShort = false;
        if (s.formed() && Features.enabled(Feature.MULTIBLOCK_FILTER) && share > 0 && water.length > 0 && !level.hasNeighborSignal(worldPosition)) {
            int fe = (int) Math.ceil(DeviceEnergy.pumpFe() * PipeNetwork.WINDOW * share);
            if (DeviceEnergy.required()) energy.drive(level, worldPosition, fe); // M32 part c: Create's rotation
            noPower = DeviceEnergy.required() && !org.overengineer.bettacraft.winding.Winding.canPay(energy, this, fe, DeviceEnergy.pumpFe());
            if (!noPower) {
                int max = maxBatch(ch, share);
                // M68: each line carries at most what its weakest pipe carries; several lines add up
                if (lineFlow != null && lineFlow.limit() < org.overengineer.bettacraft.plumbing.PipePorts.UNLIMITED)
                    max = (int) Math.min(max, lineFlow.limit() * PipeNetwork.WINDOW);
                // A1: the flow is shared by the water volumes (the pump moves each tank's share through the filter and back)
                for (int i = 0; i < flows.length; i++) {
                    flows[i] = (int) Math.round(max * part[i]);
                    moved += flows[i];
                }
                if (moved > 0) {
                    if (DeviceEnergy.required()) org.overengineer.bettacraft.winding.Winding.pay(energy, this, fe, DeviceEnergy.pumpFe()); // M37: FE, else the spring
                    double peat = 0;
                    for (FilterChamberBlockEntity c : ch) {
                        double b = c.kind().blocks() * c.kind().efficiency(c.dirt());
                        clean += b;
                        if (c.kind() == FilterMedium.PEAT) peat += b; // M25: peat softens the water
                    }
                    clean *= share;
                    peat *= share;
                    int heat = heatBlocks(), cool = coolBlocks();
                    // A1: and so is the cleaning (M72: and the pond heater and cooler segments)
                    for (int i = 0; i < nt; i++) {
                        MultiblockFilter.Link l = working.get(i);
                        cleans[i] = clean * part[i];
                        heats[i] = heat * part[i];
                        cools[i] = cool * part[i];
                        if (flows[i] <= 0) continue;
                        if (served == null) served = l.tank().getBlockPos();
                        any = true;
                        MultiblockFilter.serve(level, l.tank().getBlockPos(), worldPosition, cleans[i], peat * part[i], heats[i], cools[i]);
                        for (var d : l.intakes()) org.overengineer.bettacraft.plumbing.interior.TankAnchors.markFlow(level, l.tank(), d.member(), d.face(), d.slot(), true, now);
                        for (var d : l.returns()) org.overengineer.bettacraft.plumbing.interior.TankAnchors.markFlow(level, l.tank(), d.member(), d.face(), d.slot(), false, now);
                    }
                    // M72: a pond: the cleaning counts ponds.multiblockFilterFactor times (thin stocking, shallow water); its heaters
                    // and coolers take their FE from this filter's store (a tank's from the tank's store)
                    double factor = ServerConfig.getOr(ServerConfig.POND_MULTIBLOCK_FILTER_FACTOR, 3.0);
                    for (int j = 0; j < np; j++) {
                        int i = nt + j;
                        PondClaim c = pondsNow.get(j);
                        cleans[i] = clean * part[i] * factor;
                        double h = Boolean.TRUE.equals(c.heating()) ? heat * part[i] : 0, k = Boolean.FALSE.equals(c.heating()) ? cool * part[i] : 0;
                        if (h + k > 0 && flows[i] > 0 && org.overengineer.bettacraft.tank.TankPower.heaterRequired()) {
                            double perBlock = h > 0 ? ServerConfig.getOr(ServerConfig.POWER_HEATER_FE_PER_BLOCK, 8.0) : ServerConfig.getOr(ServerConfig.POWER_COOLER_FE_PER_BLOCK, 8.0);
                            int heatFe = org.overengineer.bettacraft.tank.TankPower.feInt(Math.min(h + k, Math.max(1, c.blocks())) * perBlock) * PipeNetwork.WINDOW;
                            if (!energy.use(heatFe)) {
                                h = 0;
                                k = 0;
                                heatPowerShort = true;
                            }
                        }
                        heats[i] = h;
                        cools[i] = k;
                        if (flows[i] <= 0) continue;
                        any = true;
                        MultiblockFilter.serve(level, c.pump(), worldPosition, cleans[i], 0, h, k, flows[i] / (double) PipeNetwork.WINDOW); // M74: the flow feeds its water features
                    }
                    clog(level, working, pondsNow, part, ch, PipeNetwork.WINDOW / 24000.0);
                    int servedTanks = 0; // M45: one filter for two or more tanks
                    for (int i = 0; i < nt; i++) if (flows[i] > 0) servedTanks++;
                    if (servedTanks >= 2) for (int i = 0; i < nt; i++) {
                        if (flows[i] > 0) org.overengineer.bettacraft.progression.Progress.awardNear(level, working.get(i).tank(), org.overengineer.bettacraft.progression.Progress.SHARED_FILTER, servedTanks);
                    }
                }
            }
        }
        if (!any) MultiblockFilter.stop(level, worldPosition);
        // M68: the overlays show what each line carries now (shared by the lines' throughput)
        if (lineFlow != null) {
            reportFlow(level, lineFlow.intakes(), moved / PipeNetwork.WINDOW);
            reportFlow(level, lineFlow.returns(), moved / PipeNetwork.WINDOW);
        }
        int limit = lineFlow == null || lineFlow.limit() >= org.overengineer.bettacraft.plumbing.PipePorts.UNLIMITED ? -1 : (int) lineFlow.limit();
        if (limit != lineLimit) {
            lineLimit = limit;
            changedLinks = true;
        }
        // the reports for the tank menus and what the screen shows
        List<TankLink> out = new ArrayList<>();
        boolean allOk = !links.isEmpty();
        for (int i = 0; i < links.size(); i++) {
            MultiblockFilter.Link l = links.get(i);
            MultiblockFilter.LinkStatus x = st.get(i);
            MultiblockFilter.report(level, l.tank().getBlockPos(), worldPosition, x);
            allOk &= !x.warning();
            int w = working.indexOf(l);
            out.add(new TankLink(l.tank().getBlockPos(), x, w < 0 ? 0 : flows[w] / PipeNetwork.WINDOW, w < 0 ? 0 : cleans[w],
                    w < 0 ? 0 : (int) Math.round(part[w] * 100), (int) Math.round(l.tank().getTank().waterBlocks())));
        }
        List<PondLink> pl = new ArrayList<>();
        for (int j = 0; j < np; j++) {
            int i = nt + j;
            pl.add(new PondLink(pondsNow.get(j).pump(), (int) Math.round(part[i] * 100), Math.round(cleans[i] * 10) / 10.0, Math.round(heats[i] * 10) / 10.0,
                    Math.round(cools[i] * 10) / 10.0));
        }
        if (!pl.equals(pondLinks) || heatPowerShort != heatNoPower) changedLinks = true;
        pondLinks = List.copyOf(pl);
        heatNoPower = heatPowerShort;
        if (shortCircuit) tellShort(level); // M68: an old filter whose two lines touched, or a new mistake
        if (retrofit && allOk) {
            retrofit = false; // D2: retrofitted
            setChanged();
        } else if (retrofit && !links.isEmpty()) tellRetrofit(level);
        boolean changed = !out.equals(tanks) || changedLinks;
        changedLinks = false;
        tanks = out;
        update(level, s, ch, moved / PipeNetwork.WINDOW, clean, served, changed, shortCircuit);
        return moved;
    }

    private boolean changedLinks;

    /**
     * M74: a pond whose water an inlet or outlet of the filter faces directly hears of the filter (it checks whether the filter's
     * supply and return both belong to it, {@code PondDevices}); so a filter standing at the bank works without a pipe to the pump.
     */
    private void notePonds(ServerLevel level, MultiblockFilter.Structure s, long now) {
        if (!Features.enabled(Feature.PONDS) || !Features.enabled(Feature.POND_DEVICES)) return;
        for (List<BlockPos> l : List.of(s.inlets(), s.outlets())) {
            for (BlockPos p : l) {
                BlockState cs = level.getBlockState(p);
                if (!(cs.getBlock() instanceof FilterPartBlock)) continue;
                BlockPos n = p.relative(cs.getValue(FilterPartBlock.FACING));
                if (!level.isLoaded(n) || !org.overengineer.bettacraft.pond.PondScan.isWater(level.getFluidState(n))) continue;
                if (org.overengineer.bettacraft.pond.Ponds.at(level, n) instanceof org.overengineer.bettacraft.pond.PondPumpBlockEntity pump) pump.noteDirectFilter(this, now);
            }
        }
    }

    /** M68: {@code mbPerTick} through these lines, each by its share of their throughput. */
    private static void reportFlow(ServerLevel level, List<PipeNetwork> nets, int mbPerTick) {
        long sum = 0;
        for (PipeNetwork n : nets) sum += n.rate();
        for (PipeNetwork n : nets) n.reportFlow(level, sum <= 0 ? 0 : (int) Math.round((double) mbPerTick * n.rate() / sum));
    }

    /** mB the pump moves per batch at most: half a water pump x regulator, slower with clogged sponges. */
    private static int maxBatch(List<FilterChamberBlockEntity> ch, double share) {
        double spongeDirt = 0;
        int sponges = 0;
        for (FilterChamberBlockEntity c : ch) {
            if (c.kind() == FilterMedium.SPONGE) {
                spongeDirt += c.dirt();
                sponges++;
            }
        }
        double flowFactor = 1 - 0.6 * (sponges == 0 ? 0 : spongeDirt / sponges);
        return (int) Math.round(ServerConfig.getOr(ServerConfig.PIPE_PUMP_RATE, 200) / 2.0 * PipeNetwork.WINDOW * share * flowFactor);
    }

    /** M68: the players near a filter whose lines make a short circuit hear once (per server run) why it stopped. */
    private void tellShort(ServerLevel level) {
        for (var p : level.players()) {
            if (p.distanceToSqr(net.minecraft.world.phys.Vec3.atCenterOf(worldPosition)) > 32 * 32 || !toldShort.add(p.getUUID())) continue;
            p.sendSystemMessage(placeMessage("message.bettacraft.mb_filter.short_circuit").withStyle(net.minecraft.ChatFormatting.RED));
        }
    }

    private final java.util.Set<java.util.UUID> toldShort = new java.util.HashSet<>();

    /** D2: the players near a filter from before M40 hear once (per server run) why it stopped. */
    private void tellRetrofit(ServerLevel level) {
        for (var p : level.players()) {
            if (p.distanceToSqr(net.minecraft.world.phys.Vec3.atCenterOf(worldPosition)) > 32 * 32 || !told.add(p.getUUID())) continue;
            p.sendSystemMessage(placeMessage("message.bettacraft.mb_filter.retrofit").withStyle(net.minecraft.ChatFormatting.RED));
        }
    }

    /**
     * M69.5: a message about this filter names its tanks ({@code "Riff" (12, 64, 8)}, several in a row) when one of them has a
     * name, else the filter's own coordinates ({@code (x, y, z)}); {@link org.overengineer.bettacraft.util.Places}.
     */
    public net.minecraft.network.chat.MutableComponent placeMessage(String key) {
        List<org.overengineer.bettacraft.tank.TankBlockEntity> served = new ArrayList<>();
        boolean named = false;
        for (MultiblockFilter.Link l : links) {
            if (l.tank().isRemoved() || served.contains(l.tank())) continue;
            served.add(l.tank());
            named |= !l.tank().getTank().name().isBlank();
        }
        return named ? Component.translatable(key + ".tanks", org.overengineer.bettacraft.util.Places.tanks(served))
                : Component.translatable(key, org.overengineer.bettacraft.util.Places.of(worldPosition));
    }

    /** The filter as before M40 ({@code features.pipes.filterLines} off): one tank, no guards. */
    private int runSingle(ServerLevel level, MultiblockFilter.Structure s, List<FilterChamberBlockEntity> ch) {
        int moved = 0;
        double clean = 0;
        BlockPos served = null;
        double share = Regulator.share(power);
        noPower = false;
        if (s.formed() && Features.enabled(Feature.MULTIBLOCK_FILTER) && share > 0 && !level.hasNeighborSignal(worldPosition)) {
            int fe = (int) Math.ceil(DeviceEnergy.pumpFe() * PipeNetwork.WINDOW * share);
            if (DeviceEnergy.required()) energy.drive(level, worldPosition, fe); // M32 part c: Create's rotation
            noPower = DeviceEnergy.required() && !org.overengineer.bettacraft.winding.Winding.canPay(energy, this, fe, DeviceEnergy.pumpFe());
            if (!noPower) {
                moved = pump(level, s, maxBatch(ch, share));
                if (moved > 0) {
                    if (DeviceEnergy.required()) org.overengineer.bettacraft.winding.Winding.pay(energy, this, fe, DeviceEnergy.pumpFe()); // M37: FE, else the spring
                    TankBlockEntity t = tankOf(level, s);
                    if (t != null) {
                        served = t.getBlockPos();
                        double peat = 0;
                        for (FilterChamberBlockEntity c : ch) {
                            double b = c.kind().blocks() * c.kind().efficiency(c.dirt());
                            clean += b;
                            if (c.kind() == FilterMedium.PEAT) peat += b; // M25: peat softens the water
                        }
                        clean *= share;
                        MultiblockFilter.serve(level, served, worldPosition, clean, peat * share);
                        clog(level, t, ch, PipeNetwork.WINDOW / 24000.0);
                    }
                }
            }
        }
        if (served == null) MultiblockFilter.stop(level, worldPosition);
        boolean seg = changedLinks; // M72: the segments changed (they heat only with the filter lines on, but the screen shows them)
        changedLinks = false;
        update(level, s, ch, moved / PipeNetwork.WINDOW, clean, served, seg, false);
        return moved;
    }

    /** M40: the media clog with the stocking of all its tanks (M72: and ponds), weighted by their shares. */
    private void clog(ServerLevel level, List<MultiblockFilter.Link> working, List<PondClaim> ponds, double[] part, List<FilterChamberBlockEntity> ch, double days) {
        double load = 0;
        for (int i = 0; i < working.size(); i++) load += part[i] * Math.max(0.25, Math.min(4.0, TankNitrate.load(level, working.get(i).tank().getTank())));
        for (int j = 0; j < ponds.size(); j++) load += part[working.size() + j] * Math.max(0.25, Math.min(4.0, ponds.get(j).load()));
        double rate = ServerConfig.getOr(ServerConfig.MEDIA_DIRT_PER_DAY, 0.04) * Math.max(0.25, load) * days;
        for (FilterChamberBlockEntity c : ch) c.dirty(rate * c.kind().dirtRate());
    }

    /** Lets the media clog: {@code multiblockFilter.dirtPerDay} x the tank's stocking (at least a quarter) x the medium's rate. */
    public void clog(ServerLevel level, TankBlockEntity t, List<FilterChamberBlockEntity> ch, double days) {
        double load = Math.max(0.25, Math.min(4.0, TankNitrate.load(level, t.getTank())));
        double rate = ServerConfig.getOr(ServerConfig.MEDIA_DIRT_PER_DAY, 0.04) * load * days;
        for (FilterChamberBlockEntity c : ch) c.dirty(rate * c.kind().dirtRate());
    }

    /** Clogs every chamber of this filter by {@code days} at the stocking of its tank (GameTests, catching up). */
    public void clogDays(ServerLevel level, double days) {
        if (structure == null) structure = MultiblockFilter.scan(level, worldPosition);
        if (Features.enabled(Feature.FILTER_LINES)) {
            List<MultiblockFilter.Link> w = new ArrayList<>();
            for (MultiblockFilter.Link l : MultiblockFilter.links(level, structure)) if (MultiblockFilter.status(level, l) == MultiblockFilter.LinkStatus.OK) w.add(l);
            long[] water = new long[w.size()];
            for (int i = 0; i < water.length; i++) water[i] = w.get(i).water();
            List<FilterChamberBlockEntity> ch = new ArrayList<>();
            for (BlockPos p : structure.chambers()) if (level.getBlockEntity(p) instanceof FilterChamberBlockEntity c) ch.add(c);
            if (!w.isEmpty()) clog(level, w, List.of(), MultiblockFilter.shares(water), ch, days);
            return;
        }
        TankBlockEntity t = tankOf(level, structure);
        if (t == null) return;
        List<FilterChamberBlockEntity> ch = new ArrayList<>();
        for (BlockPos p : structure.chambers()) if (level.getBlockEntity(p) instanceof FilterChamberBlockEntity c) ch.add(c);
        clog(level, t, ch, days);
    }

    private static int pump(Level level, MultiblockFilter.Structure s, int max) {
        for (BlockPos in : s.inlets()) {
            Direction fi = level.getBlockState(in).getValue(FilterPartBlock.FACING);
            IFluidHandler from = FluidMoves.neighbour(level, in, fi);
            if (from == null) continue;
            for (BlockPos out : s.outlets()) {
                Direction fo = level.getBlockState(out).getValue(FilterPartBlock.FACING);
                IFluidHandler to = FluidMoves.neighbour(level, out, fo);
                if (to == null) continue;
                int n = FluidMoves.move(from, to, max, true);
                if (n > 0) return n;
            }
        }
        return 0;
    }

    /** The tank both an inlet and an outlet lead to, or null. */
    @Nullable
    private static TankBlockEntity tankOf(Level level, MultiblockFilter.Structure s) {
        List<TankBlockEntity> in = new ArrayList<>();
        for (BlockPos p : s.inlets()) in.addAll(MultiblockFilter.tanksAt(level, p, level.getBlockState(p).getValue(FilterPartBlock.FACING)));
        if (in.isEmpty()) return null;
        for (BlockPos p : s.outlets()) {
            for (TankBlockEntity t : MultiblockFilter.tanksAt(level, p, level.getBlockState(p).getValue(FilterPartBlock.FACING))) {
                for (TankBlockEntity i : in) if (i.getBlockPos().equals(t.getBlockPos())) return t;
            }
        }
        return null;
    }

    private void update(Level level, MultiblockFilter.Structure s, List<FilterChamberBlockEntity> ch, int flowNow, double clean, @Nullable BlockPos served, boolean linksChanged,
                        boolean shortCircuit) {
        int[] m = new int[ch.size()];
        for (int i = 0; i < ch.size(); i++) m[i] = ch.get(i).kind().ordinal() * 1000 + (int) Math.round(ch.get(i).dirt() * 100);
        MultiblockFilter.Problem pr = s.problem() == MultiblockFilter.Problem.NONE && shortCircuit ? MultiblockFilter.Problem.SHORT_CIRCUIT : s.problem();
        boolean dirty = linksChanged || pr != problem || s.chambers().size() != chambers || s.inlets().size() != inlets || s.outlets().size() != outlets
                || flowNow != flow || Math.abs(clean - cleanBlocks) > 0.05 || !java.util.Objects.equals(served, tank) || !java.util.Arrays.equals(m, media);
        problem = pr;
        chambers = s.chambers().size();
        inlets = s.inlets().size();
        outlets = s.outlets().size();
        flow = flowNow;
        cleanBlocks = clean;
        tank = served;
        media = m;
        BlockState st = getBlockState();
        boolean on = flowNow > 0;
        if (st.hasProperty(FilterPartBlock.ACTIVE) && st.getValue(FilterPartBlock.ACTIVE) != on) level.setBlock(worldPosition, st.setValue(FilterPartBlock.ACTIVE, on), Block.UPDATE_CLIENTS);
        if (dirty) {
            setChanged();
            level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
        }
    }

    // ------------------------------------------------------------------ regulator

    @Override
    public BlockPos pos() {
        return worldPosition;
    }

    @Override
    public int power() {
        return power;
    }

    @Override
    public void setPower(int p) {
        p = Math.max(0, Math.min(10, p));
        if (p == power) return;
        power = p;
        setChanged();
        if (level != null && !level.isClientSide()) level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
    }

    @Override
    public Component name() {
        return Component.translatable("block.bettacraft.filter_pump_head");
    }

    @Override
    public Regulator.Sound sound() {
        return Regulator.Sound.FILTER;
    }

    @Override
    public Component note() {
        return Component.translatable("gui.bettacraft.mb_filter.flow", flow, Math.round(cleanBlocks));
    }

    // ------------------------------------------------------------------ save / sync

    private void write(CompoundTag t) {
        t.putInt("power", power);
        t.putString("problem", problem.name());
        t.putInt("chambers", chambers);
        t.putInt("inlets", inlets);
        t.putInt("outlets", outlets);
        t.putInt("flow", flow);
        t.putDouble("clean", cleanBlocks);
        if (tank != null) t.put("tank", NbtCompat.writeBlockPos(tank));
        t.putIntArray("media", media);
        t.putBoolean("retrofit", retrofit);
        net.minecraft.nbt.ListTag l = new net.minecraft.nbt.ListTag();
        for (TankLink k : tanks) {
            CompoundTag e = new CompoundTag();
            e.put("pos", NbtCompat.writeBlockPos(k.tank()));
            e.putString("status", k.status().name());
            e.putInt("flow", k.flow());
            e.putDouble("clean", k.clean());
            e.putInt("percent", k.percent());
            e.putInt("blocks", k.blocks());
            l.add(e);
        }
        t.put("tanks", l);
        t.putInt("line_limit", lineLimit); // M68
        net.minecraft.nbt.ListTag pl = new net.minecraft.nbt.ListTag(); // M72
        for (PondLink k : pondLinks) {
            CompoundTag e = new CompoundTag();
            e.put("pos", org.overengineer.bettacraft.util.NbtCompat.writeBlockPos(k.pump()));
            e.putInt("percent", k.percent());
            e.putDouble("clean", k.clean());
            e.putDouble("heat", k.heat());
            e.putDouble("cool", k.cool());
            pl.add(e);
        }
        t.put("ponds", pl);
        t.putBoolean("heat_no_power", heatNoPower);
        t.putInt("seg_heaters", segHeaters); // M72: the pond heater and cooler segments
        t.putInt("seg_coolers", segCoolers);
        t.putBoolean("seg_off", segmentsOff);
        net.minecraft.nbt.ListTag ig = new net.minecraft.nbt.ListTag();
        for (BlockPos p : ignoredSegments) ig.add(NbtCompat.writeBlockPos(p));
        t.put("seg_ignored", ig);
    }

    private void read(CompoundTag t) {
        power = t.contains("power") ? Math.max(0, Math.min(10, t.getIntOr("power", 0))) : 10;
        try {
            problem = MultiblockFilter.Problem.valueOf(t.getStringOr("problem", ""));
        } catch (IllegalArgumentException e) {
            problem = MultiblockFilter.Problem.NONE;
        }
        chambers = t.getIntOr("chambers", 0);
        inlets = t.getIntOr("inlets", 0);
        outlets = t.getIntOr("outlets", 0);
        flow = t.getIntOr("flow", 0);
        cleanBlocks = t.getDoubleOr("clean", 0d);
        tank = t.contains("tank") ? NbtCompat.readBlockPos(t, "tank").orElse(null) : null;
        media = t.getIntArray("media").orElse(new int[0]);
        retrofit = t.getBooleanOr("retrofit", false);
        List<TankLink> l = new ArrayList<>();
        var list = t.getListOrEmpty("tanks");
        for (int i = 0; i < list.size(); i++) {
            CompoundTag e = list.getCompoundOrEmpty(i);
            MultiblockFilter.LinkStatus st;
            try {
                st = MultiblockFilter.LinkStatus.valueOf(e.getStringOr("status", ""));
            } catch (IllegalArgumentException x) {
                st = MultiblockFilter.LinkStatus.OK;
            }
            BlockPos p = org.overengineer.bettacraft.util.NbtCompat.readBlockPos(e, "pos").orElse(null);
            if (p != null) l.add(new TankLink(p, st, e.getIntOr("flow", 0), e.getDoubleOr("clean", 0d), e.getIntOr("percent", 0), e.getIntOr("blocks", 0)));
        }
        tanks = l;
        lineLimit = t.getIntOr("line_limit", -1);
        List<PondLink> pl = new ArrayList<>(); // M72
        var plist = t.getListOrEmpty("ponds");
        for (int i = 0; i < plist.size(); i++) {
            CompoundTag e = plist.getCompoundOrEmpty(i);
            BlockPos p = org.overengineer.bettacraft.util.NbtCompat.readBlockPos(e, "pos").orElse(null);
            if (p != null) pl.add(new PondLink(p, e.getIntOr("percent", 0), e.getDoubleOr("clean", 0d), e.getDoubleOr("heat", 0d), e.getDoubleOr("cool", 0d)));
        }
        pondLinks = List.copyOf(pl);
        heatNoPower = t.getBooleanOr("heat_no_power", false);
        segHeaters = t.getIntOr("seg_heaters", 0); // M72
        segCoolers = t.getIntOr("seg_coolers", 0);
        segmentsOff = t.getBooleanOr("seg_off", false);
        List<BlockPos> ig = new ArrayList<>();
        var ilist = t.getListOrEmpty("seg_ignored");
        for (int i = 0; i < ilist.size(); i++) {
            int[] a = ilist.getIntArray(i).orElse(new int[0]);
            if (a.length == 3) ig.add(new BlockPos(a[0], a[1], a[2]));
        }
        ignoredSegments = List.copyOf(ig);
    }

    @Override
    protected void saveAdditional(ValueOutput output) {
        CompoundTag tag = new CompoundTag();
        HolderLookup.Provider registries = NbtCompat.registries(this);
        super.saveAdditional(output);
        org.overengineer.bettacraft.data.schema.Schemas.FILTER_PUMP_HEAD.stamp(tag);
        write(tag);
        energy.save(tag);
        spring.save(tag, "spring");
        NbtCompat.write(output, tag);
    }

    @Override
    protected void loadAdditional(ValueInput input) {
        CompoundTag raw = NbtCompat.read(input);
        HolderLookup.Provider registries = input.lookup();
        super.loadAdditional(input);
        // M40: the schema stamp is only on the saved block entity, not on the sync tag (which carries "retrofit" itself)
        CompoundTag tag = level != null && level.isClientSide() ? raw : org.overengineer.bettacraft.data.schema.Schemas.FILTER_PUMP_HEAD.migrate(raw);
        read(tag);
        energy.load(tag);
        spring.load(tag, "spring");
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        CompoundTag t = new CompoundTag();
        write(t);
        return t;
    }

    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }
}
