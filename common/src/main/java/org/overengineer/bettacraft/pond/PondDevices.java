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
import org.overengineer.bettacraft.plumbing.LevelSensorBlockEntity;
import org.overengineer.bettacraft.plumbing.PipeNetwork;
import org.overengineer.bettacraft.plumbing.Pipes;
import org.overengineer.bettacraft.plumbing.WaterChangerBlockEntity;
import org.overengineer.bettacraft.plumbing.WaterPumpBlockEntity;

/**
 * M71 ({@code features.ponds.devices}): the devices that work for a pond. A device counts when it touches the pond pump, or a
 * pipe of a network that joins the pump (the pump's lines: glass or steel pipes, bundles; the devices beside such a pipe, the
 * fluid handlers at its ends): external filters (their filter capacity, heaters, coolers and intake sponge), air pumps, water
 * pumps and the water sources at the ends of the lines (reservoirs, other mods' tanks: they top the level up), the water change
 * controller (its interval and share) and level sensors (only at the pump: they give their redstone signal below their target).
 * Found again when a pipe changes ({@link PipeNetwork#version()}) or every 5 seconds.
 */
public final class PondDevices {
    private PondDevices() {}

    /** What works for a pond now. */
    public record Devices(List<FilterHost> filters, List<AirSource> airPumps, List<PipeNetwork> lines, List<WaterPumpBlockEntity> waterPumps,
                          @Nullable WaterChangerBlockEntity changer, List<LevelSensorBlockEntity> sensors) {
        public static final Devices NONE = new Devices(List.of(), List.of(), List.of(), List.of(), null, List.of());

        public int heaterBlocks() {
            int n = 0;
            for (FilterHost f : filters) n += f.heaterBlocks();
            return n;
        }

        public int coolerBlocks() {
            int n = 0;
            for (FilterHost f : filters) n += f.coolerBlocks();
            return n;
        }

        public int heaters() {
            int n = 0;
            for (FilterHost f : filters) n += f.heaterCount();
            return n;
        }
    }

    public static boolean enabled() {
        return Features.enabled(Feature.POND_DEVICES);
    }

    /** The devices of the pump at {@code pump} (none without {@code features.ponds.devices}). */
    public static Devices find(Level level, BlockPos pump) {
        if (!enabled()) return Devices.NONE;
        List<FilterHost> filters = new ArrayList<>();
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
            device(level, n, seen, filters, air, pumps, changer);
        }
        BlockPos.MutableBlockPos q = new BlockPos.MutableBlockPos();
        for (PipeNetwork net : lines) {
            for (int i = 0; i < net.size(); i++) {
                BlockPos node = net.node(i);
                for (Direction d : Direction.values()) {
                    q.setWithOffset(node, d);
                    if (!level.isLoaded(q) || Pipes.isPipe(level.getBlockState(q))) continue;
                    device(level, q.immutable(), seen, filters, air, pumps, changer);
                }
            }
        }
        return new Devices(List.copyOf(filters), List.copyOf(air), List.copyOf(lines), List.copyOf(pumps), changer[0], List.copyOf(sensors));
    }

    private static void device(Level level, BlockPos p, Set<BlockPos> seen, List<FilterHost> filters, List<AirSource> air,
                               List<WaterPumpBlockEntity> pumps, WaterChangerBlockEntity[] changer) {
        if (!seen.add(p)) return;
        BlockEntity be = level.getBlockEntity(p);
        if (be instanceof org.overengineer.bettacraft.equipment.ExternalFilterBlockEntity f) filters.add(f);
        else if (be instanceof org.overengineer.bettacraft.equipment.AirPumpBlockEntity a) air.add(a);
        else if (be instanceof WaterPumpBlockEntity w) pumps.add(w);
        else if (be instanceof WaterChangerBlockEntity c && changer[0] == null) changer[0] = c;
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
