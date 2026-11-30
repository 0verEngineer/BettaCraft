package org.overengineer.bettacraft.pond;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.overengineer.bettacraft.config.Feature;
import org.overengineer.bettacraft.config.Features;
import org.overengineer.bettacraft.equipment.AirSource;
import org.overengineer.bettacraft.equipment.FilterHost;
import org.overengineer.bettacraft.filter.FilterPumpHeadBlockEntity;
import org.overengineer.bettacraft.plumbing.LevelSensorBlockEntity;
import org.overengineer.bettacraft.plumbing.PipeNetwork;
import org.overengineer.bettacraft.plumbing.Pipes;
import org.overengineer.bettacraft.plumbing.WaterChangerBlockEntity;
import org.overengineer.bettacraft.plumbing.WaterPumpBlockEntity;

/**
 * M71 ({@code features.ponds.devices}): the devices that work for a pond. A device counts when it touches the pond pump, or a
 * pipe of a network that joins the pump (the pump's lines: glass or steel pipes, bundles; the devices beside such a pipe, the
 * fluid handlers at its ends): multiblock filters (any part of one: its cleaning and its pond heater and cooler segments,
 * M72), air pumps, water pumps and the water sources at the ends of the lines (reservoirs, other mods' tanks: they top the level
 * up), the water change controller (its interval and share) and level sensors (only at the pump: they give their redstone signal
 * below their target). Found again when a pipe changes ({@link PipeNetwork#version()}) or every 5 seconds.
 * <p>
 * M72: external filters found the same way do nothing for a pond (they are made for one tank); they are listed so that the
 * pond's log, its menu and the overlays can say so ({@link Devices#externalFilters}).
 */
public final class PondDevices {
    private PondDevices() {}

    /** What works for a pond now. */
    public record Devices(List<FilterPumpHeadBlockEntity> filters, List<FilterHost> externalFilters, List<AirSource> airPumps, List<PipeNetwork> lines,
                          List<WaterPumpBlockEntity> waterPumps, @Nullable WaterChangerBlockEntity changer, List<LevelSensorBlockEntity> sensors) {
        public static final Devices NONE = new Devices(List.of(), List.of(), List.of(), List.of(), List.of(), null, List.of());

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

    /** The devices of the pump at {@code pump} (none without {@code features.ponds.devices}). */
    public static Devices find(Level level, BlockPos pump) {
        if (!enabled()) return Devices.NONE;
        List<FilterPumpHeadBlockEntity> filters = new ArrayList<>();
        List<FilterHost> external = new ArrayList<>();
        List<AirSource> air = new ArrayList<>();
        List<PipeNetwork> lines = new ArrayList<>();
        List<WaterPumpBlockEntity> pumps = new ArrayList<>();
        List<LevelSensorBlockEntity> sensors = new ArrayList<>();
        WaterChangerBlockEntity[] changer = new WaterChangerBlockEntity[1];
        Set<BlockPos> seen = new HashSet<>();
        seen.add(pump);
        for (Direction d : Direction.values()) {
            BlockPos n = pump.relative(d);
            if (!level.isLoaded(n)) continue;
            if (Pipes.isPipe(level.getBlockState(n))) {
                PipeNetwork net = Pipes.networkNextTo(level, pump, d);
                if (net != null && !lines.contains(net)) lines.add(net);
                continue;
            }
            if (level.getBlockEntity(n) instanceof LevelSensorBlockEntity s) sensors.add(s);
            device(level, n, seen, filters, external, air, pumps, changer);
        }
        BlockPos.MutableBlockPos q = new BlockPos.MutableBlockPos();
        for (PipeNetwork net : lines) {
            for (int i = 0; i < net.size(); i++) {
                BlockPos node = net.node(i);
                for (Direction d : Direction.values()) {
                    q.setWithOffset(node, d);
                    if (!level.isLoaded(q) || Pipes.isPipe(level.getBlockState(q))) continue;
                    device(level, q.immutable(), seen, filters, external, air, pumps, changer);
                }
            }
        }
        return new Devices(List.copyOf(filters), List.copyOf(external), List.copyOf(air), List.copyOf(lines), List.copyOf(pumps), changer[0], List.copyOf(sensors));
    }

    private static void device(Level level, BlockPos p, Set<BlockPos> seen, List<FilterPumpHeadBlockEntity> filters, List<FilterHost> external,
                               List<AirSource> air, List<WaterPumpBlockEntity> pumps, WaterChangerBlockEntity[] changer) {
        if (!seen.add(p)) return;
        BlockEntity be = level.getBlockEntity(p);
        // M72: any part of a multiblock filter (its inlet and outlet have no block entity) counts with its pump head, once
        if (level.getBlockState(p).getBlock() instanceof org.overengineer.bettacraft.filter.FilterPartBlock) {
            BlockPos head = org.overengineer.bettacraft.filter.MultiblockFilter.headNear(level, p);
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
