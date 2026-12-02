package org.overengineer.bettacraft.pond;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import org.overengineer.bettacraft.config.Feature;
import org.overengineer.bettacraft.config.Features;
import org.overengineer.bettacraft.equipment.AirSource;
import org.overengineer.bettacraft.equipment.FilterHost;
import org.overengineer.bettacraft.filter.FilterPartBlock;
import org.overengineer.bettacraft.filter.FilterPumpHeadBlockEntity;
import org.overengineer.bettacraft.filter.MultiblockFilter;
import org.overengineer.bettacraft.plumbing.LevelSensorBlockEntity;
import org.overengineer.bettacraft.plumbing.PipeNetwork;
import org.overengineer.bettacraft.plumbing.PipePorts;
import org.overengineer.bettacraft.plumbing.Pipes;
import org.overengineer.bettacraft.plumbing.WaterChangerBlockEntity;
import org.overengineer.bettacraft.plumbing.WaterPumpBlockEntity;
import org.overengineer.bettacraft.pond.feature.PondWaterFeatures;

/**
 * M71 ({@code features.ponds.devices}): the devices that work for a pond. A device counts when it touches the pond pump, or a
 * pipe of a plain line at the pump (M74: a side with the role "off" or "water feature", {@link PondFaceRole}): air pumps, water pumps
 * and the water sources at the ends of the lines (reservoirs, other mods' tanks: they top the level up), the water change controller
 * (its interval and share) and level sensors (only at the pump: they give their redstone signal below their target). Found again when
 * a pipe changes ({@link PipeNetwork#version()}) or every 5 seconds.
 * <p>
 * M72: external filters found the same way do nothing for a pond (they are made for one tank); they are listed so that the
 * pond's log, its menu and the overlays can say so ({@link Devices#externalFilters}).
 * <p>
 * M74, the multiblock filters of a pond. A filter works for the pond when both its water ways belong to the pond:
 * <ul>
 * <li>the supply: an inlet touches the pump, faces the pond's water, or its line reaches the pump at a side "to filter" (or a
 * bundle lane at a side of either filter role, {@link PondLines});</li>
 * <li>the return: an outlet touches the pump, faces the pond's water or a water feature of the pond, or its line reaches the pump
 * at a side "from filter" (or a bundle lane), or feeds a water feature of the pond ({@link PondWaterFeatures}).</li>
 * </ul>
 * As before M74 a filter also counts when a part of it touches the pump or a pipe of a plain line; a pump of an older world keeps
 * the M72 rule (a filter on any of its lines counts) until the player sets a role ({@link PondData#legacyLines()}). A filter with only
 * one of its ways is listed as an issue ({@link Devices#issues}). Filters whose inlet and outlet stand in the pond's water without a
 * pipe tell the pump themselves ({@link PondPumpBlockEntity#noteDirectFilter}).
 */
public final class PondDevices {
    private PondDevices() {}

    /** M74: a filter that reaches the pond but does not work for it: {@code key} says why ({@code no_return}, {@code no_supply}). */
    public record Issue(BlockPos head, String key) {}

    /** What works for a pond now. */
    public record Devices(List<FilterPumpHeadBlockEntity> filters, List<FilterHost> externalFilters, List<AirSource> airPumps, List<PipeNetwork> lines,
                          List<WaterPumpBlockEntity> waterPumps, @Nullable WaterChangerBlockEntity changer, List<LevelSensorBlockEntity> sensors,
                          List<PondLines.Lane> lanes, List<Issue> issues, List<PondWaterFeatures.Feed> features) {
        public static final Devices NONE = new Devices(List.of(), List.of(), List.of(), List.of(), List.of(), null, List.of(), List.of(), List.of(), List.of());

        /** M72: heating capacity of the pond heater segments of the multiblock filters (water blocks, before the share of their other tanks). */
        public int heaterBlocks() {
            int n = 0;
            for (FilterPumpHeadBlockEntity f : filters) n += f.heatBlocks();
            return n;
        }

        public int coolerBlocks() {
            int n = 0;
            for (FilterPumpHeadBlockEntity f : filters) n += f.coolBlocks();
            return n;
        }

        /** Pond heater and cooler segments of the multiblock filters (counted ones). */
        public int heaters() {
            int n = 0;
            for (FilterPumpHeadBlockEntity f : filters) n += f.heaterCount() + f.coolerCount();
            return n;
        }
    }

    public static boolean enabled() {
        return Features.enabled(Feature.POND_DEVICES);
    }

    /** The devices of the pump at {@code pump} (none without one, or without {@code features.ponds.devices}). */
    public static Devices find(Level level, BlockPos pump) {
        return level.getBlockEntity(pump) instanceof PondPumpBlockEntity be ? find(level, be) : Devices.NONE;
    }

    /** The devices of the pump {@code be} (none without {@code features.ponds.devices}). */
    public static Devices find(Level level, PondPumpBlockEntity be) {
        if (!enabled()) return Devices.NONE;
        BlockPos pump = be.getBlockPos();
        PondData data = be.data;
        if (data.rolesPending && PondLines.migrate(level, pump, data)) be.setChanged(); // M74: a pump of an older world
        List<PondLines.Lane> lanes = PondLines.lanes(level, pump, data);
        List<FilterPumpHeadBlockEntity> filters = new ArrayList<>();
        List<FilterHost> external = new ArrayList<>();
        List<AirSource> air = new ArrayList<>();
        List<PipeNetwork> lines = new ArrayList<>();
        List<WaterPumpBlockEntity> pumps = new ArrayList<>();
        List<LevelSensorBlockEntity> sensors = new ArrayList<>();
        WaterChangerBlockEntity[] changer = new WaterChangerBlockEntity[1];
        Set<BlockPos> seen = new HashSet<>();
        seen.add(pump);
        // the pump's own neighbours
        for (Direction d : Direction.values()) {
            BlockPos n = pump.relative(d);
            if (!level.isLoaded(n) || Pipes.isPipe(level.getBlockState(n))) continue;
            if (level.getBlockEntity(n) instanceof LevelSensorBlockEntity s) sensors.add(s);
            device(level, n, seen, filters, external, air, pumps, changer);
        }
        // the plain lines (and with the M72 rule every line): the devices beside their pipes
        for (PondLines.Lane l : lanes) {
            boolean plain = l.use() == PondLines.Use.PLAIN || l.use() == PondLines.Use.FEATURE;
            if (plain && !lines.contains(l.network())) lines.add(l.network());
            if (!plain && !data.legacyLines()) continue;
            besides(level, l.network(), q -> device(level, q, seen, filters, external, air, pumps, changer));
        }
        // M74: the filters on the filter lines and those standing in the pond's water; each needs its supply and its return
        Map<BlockPos, FilterPumpHeadBlockEntity> candidates = new LinkedHashMap<>();
        Set<PipeNetwork> supply = new HashSet<>(), ret = new HashSet<>();
        for (PondLines.Lane l : lanes) {
            if (l.use() == PondLines.Use.SUPPLY) supply.add(l.network());
            else if (l.use() == PondLines.Use.RETURN) ret.add(l.network());
            else continue;
            for (PipeNetwork.Port p : l.network().ports()) {
                if (!(level.getBlockState(p.pos()).getBlock() instanceof FilterPartBlock)) continue;
                BlockPos head = MultiblockFilter.headNear(level, p.pos());
                if (head != null && level.getBlockEntity(head) instanceof FilterPumpHeadBlockEntity h) candidates.putIfAbsent(head, h);
            }
        }
        for (FilterPumpHeadBlockEntity h : be.directFilters(level.getGameTime())) candidates.putIfAbsent(h.getBlockPos(), h);
        List<Issue> issues = new ArrayList<>();
        for (FilterPumpHeadBlockEntity h : candidates.values()) {
            if (filters.contains(h) || h.isRemoved() || !(level instanceof net.minecraft.server.level.ServerLevel sl)) continue;
            MultiblockFilter.Structure s = h.structure(sl);
            boolean in = false, out = false;
            for (BlockPos p : s.inlets()) in |= reaches(level, be, p, supply, false);
            for (BlockPos p : s.outlets()) out |= reaches(level, be, p, ret, true);
            if (in && out) filters.add(h);
            else issues.add(new Issue(h.getBlockPos(), in ? "no_return" : "no_supply"));
        }
        List<PondWaterFeatures.Feed> features = PondWaterFeatures.find(level, be, lanes, filters);
        return new Devices(List.copyOf(filters), List.copyOf(external), List.copyOf(air), List.copyOf(lines), List.copyOf(pumps), changer[0], List.copyOf(sensors),
                List.copyOf(lanes), List.copyOf(issues), List.copyOf(features));
    }

    /**
     * M74: whether the filter connector at {@code connector} works for the pond of {@code be}: it touches the pump or faces the pond's
     * water ({@code outlet}: or a water feature of the pond), or its line is one of {@code lines} ({@code outlet}: or it feeds a water
     * feature of the pond).
     */
    static boolean reaches(Level level, PondPumpBlockEntity be, BlockPos connector, Set<PipeNetwork> lines, boolean outlet) {
        BlockState cs = level.getBlockState(connector);
        if (!(cs.getBlock() instanceof FilterPartBlock)) return false;
        PipePorts.Line l = PipePorts.line(level, connector, cs.getValue(FilterPartBlock.FACING));
        if (l.shortCircuit()) return false;
        if (l.direct() != null) {
            if (l.direct().equals(be.getBlockPos()) || be.contains(l.direct())) return true;
            return outlet && PondWaterFeatures.featureOfPond(level, be, l.direct());
        }
        if (l.network() == null) return false;
        if (lines.contains(l.network())) return true;
        return outlet && PondWaterFeatures.feedsPond(level, be, l.network());
    }

    /** Calls {@code at} for every block beside a pipe of {@code net} that is no pipe. */
    public static void besides(Level level, PipeNetwork net, java.util.function.Consumer<BlockPos> at) {
        BlockPos.MutableBlockPos q = new BlockPos.MutableBlockPos();
        for (int i = 0; i < net.size(); i++) {
            BlockPos node = net.node(i);
            for (Direction d : Direction.values()) {
                q.setWithOffset(node, d);
                if (!level.isLoaded(q) || Pipes.isPipe(level.getBlockState(q))) continue;
                at.accept(q.immutable());
            }
        }
    }

    private static void device(Level level, BlockPos p, Set<BlockPos> seen, List<FilterPumpHeadBlockEntity> filters, List<FilterHost> external,
                               List<AirSource> air, List<WaterPumpBlockEntity> pumps, WaterChangerBlockEntity[] changer) {
        if (!seen.add(p)) return;
        BlockEntity be = level.getBlockEntity(p);
        // M72: any part of a multiblock filter (its inlet and outlet have no block entity) counts with its pump head, once
        if (level.getBlockState(p).getBlock() instanceof FilterPartBlock) {
            BlockPos head = MultiblockFilter.headNear(level, p);
            if (head != null && level.getBlockEntity(head) instanceof FilterPumpHeadBlockEntity h && !filters.contains(h)) filters.add(h);
            return;
        }
        if (be instanceof org.overengineer.bettacraft.equipment.ExternalFilterBlockEntity f) external.add(f); // M72: no effect, listed
        else if (be instanceof org.overengineer.bettacraft.equipment.AirPumpBlockEntity a) air.add(a);
        else if (be instanceof WaterPumpBlockEntity w) pumps.add(w);
        else if (be instanceof WaterChangerBlockEntity c && changer[0] == null) changer[0] = c;
    }

    /**
     * M72: the working pond pump whose lines reach the external filter at {@code filter} (it does nothing there: the overlays say
     * so), or null. Looks through the ponds of the index (their last found devices).
     */
    @Nullable
    public static PondPumpBlockEntity pondOfExternalFilter(Level level, BlockPos filter) {
        if (!Features.enabled(Feature.PONDS) || !enabled()) return null;
        for (Ponds.PondView v : Ponds.all(level)) {
            if (!(v instanceof PondPumpBlockEntity p) || p.isRemoved()) continue;
            for (FilterHost f : p.devices().externalFilters()) {
                if (f instanceof BlockEntity b && b.getBlockPos().equals(filter)) return p;
            }
        }
        return null;
    }

    /** The pond pump a level sensor at {@code sensor} watches (one touching it), or null. */
    @Nullable
    public static PondPumpBlockEntity pumpNextTo(Level level, BlockPos sensor) {
        if (!Features.enabled(Feature.PONDS) || !enabled()) return null;
        for (Direction d : Direction.values()) {
            BlockPos n = sensor.relative(d);
            if (level.isLoaded(n) && level.getBlockEntity(n) instanceof PondPumpBlockEntity p) return p;
        }
        return null;
    }
}
