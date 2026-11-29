package org.overengineer.bettacraft.tank;

import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import org.overengineer.bettacraft.equipment.FilterHost;
import org.overengineer.bettacraft.equipment.PowerState;

/**
 * M69.5 point 13: whether a device looks like it runs. A device that does not work for lack of power ({@code power.costs} EASY
 * or HARD and its store empty) looks switched off: no jet, no bubbles, no sound, no glow. The truth is the same state the care
 * loop uses: the power groups of a tank ({@link TankPower#step}: filters, air, heaters, lights, misters) and the own state of a
 * device with its own store ({@link PowerState}, its block state such as {@code active} / {@code working}). The groups of a tank
 * that lack power go to the clients with the tank ({@link #MASK_KEY} in the controller's update tag), so the client draws by
 * the server's state. With {@code power.costs} OFF the mask is always 0 and everything looks as before.
 */
public final class PowerLook {
    /** The power groups of a tank (bits of the mask). */
    public static final int FILTER = 1, AIR = 2, HEAT = 4, LIGHT = 8, MIST = 16;
    /** Key of the mask in the tank controller's update tag (never saved). */
    public static final String MASK_KEY = "power_off";

    private PowerLook() {}

    /** The groups of the tank that lack power now (0 while no device needs FE). */
    public static int mask(TankBlockEntity c) {
        int m = 0;
        if (!c.filterPowered) m |= FILTER;
        if (!c.airPowered) m |= AIR;
        if (!c.heatPowered) m |= HEAT;
        if (!c.lightPowered) m |= LIGHT;
        if (!c.misterPowered) m |= MIST;
        return m;
    }

    /** Client: the groups of the mask as the server sent them (the fields the menu and the visuals read). */
    static void apply(TankBlockEntity c, int m) {
        c.filterPowered = (m & FILTER) == 0;
        c.airPowered = (m & AIR) == 0;
        c.heatPowered = (m & HEAT) == 0;
        c.lightPowered = (m & LIGHT) == 0;
        c.misterPowered = (m & MIST) == 0;
    }

    /** The mask in a tank's update tag (what a client gets), -1 when the tag has none (GameTests). */
    public static int maskOf(CompoundTag updateTag) {
        return updateTag.contains(MASK_KEY) ? updateTag.getByteOr(MASK_KEY, (byte) 0) : -1;
    }

    /** The tank's filters (external, cabinet, internal, corner, flow pumps, skimmers) run: they have FE or need none. */
    public static boolean filtersRun(@Nullable TankBlockEntity c) {
        return c == null || c.filterPowered;
    }

    /** The tank's air pumps have FE (or need none). */
    public static boolean airRuns(@Nullable TankBlockEntity c) {
        return c == null || c.airPowered;
    }

    /**
     * An external filter block or a filter in a cabinet looks like it runs (jet, bubbles, sound): fitted, not at 0 % and its
     * tank's filters have power. Client and server.
     */
    public static boolean filterRuns(Level level, BlockEntity be) {
        if (!(be instanceof FilterHost host) || !host.hasFilter() || host.powerShare() <= 0) return false;
        return filtersRun(FilterHost.tankOf(level, host.tankBlockPos()));
    }

    /**
     * Server (the overlays): the device at {@code pos} does not work now for lack of power. A device with its own store says so
     * itself ({@link PowerState}); a light on a tank, a heat mat, an air pump and a mister ask their tank's group.
     */
    public static boolean lacksPower(Level level, BlockPos pos, BlockState state, @Nullable BlockEntity be) {
        if (!TankPower.costsOn()) return false;
        if (be instanceof PowerState p) return p.lacksPower();
        if (state.getBlock() instanceof org.overengineer.bettacraft.filter.FilterPartBlock) { // a part of the multiblock filter: its pump head
            BlockPos head = org.overengineer.bettacraft.filter.MultiblockFilter.headNear(level, pos);
            return head != null && !head.equals(pos) && level.getBlockEntity(head) instanceof PowerState p && p.lacksPower();
        }
        if (be instanceof FilterHost host) { // an external filter or a cabinet: its filter, heaters and air pump
            TankBlockEntity c = FilterHost.tankOf(level, host.tankBlockPos());
            if (c == null) return false;
            if (host.hasFilter() && host.powerShare() > 0 && !c.filterPowered) return true;
            if (host.heaterBlocks() + host.coolerBlocks() > 0 && !c.heatPowered) return true;
            return be instanceof org.overengineer.bettacraft.equipment.AirSource a && a.airShare() > 0 && !c.airPowered;
        }
        if (be instanceof org.overengineer.bettacraft.equipment.AirPumpBlockEntity pump) {
            TankBlockEntity c = org.overengineer.bettacraft.equipment.AirPumpBlockEntity.findTank(level, pos);
            return c != null && pump.airShare() > 0 && !c.airPowered;
        }
        if (be instanceof org.overengineer.bettacraft.terrarium.MisterBlockEntity m) {
            TankBlockEntity c = m.tank();
            return c != null && !c.misterPowered;
        }
        if (state.getBlock() instanceof org.overengineer.bettacraft.equipment.TankLightBlock) {
            if (!state.getValue(org.overengineer.bettacraft.equipment.TankLightBlock.LIT)
                    && org.overengineer.bettacraft.equipment.TankLightBlock.barSwitchedOff(level, pos, state)) return false; // switched off
            TankBlockEntity c = tankAt(level, pos.below());
            return c != null && !c.lightPowered;
        }
        if (state.getBlock() instanceof org.overengineer.bettacraft.terrarium.HeatMatBlock) {
            Direction f = state.getValue(org.overengineer.bettacraft.terrarium.HeatMatBlock.FACING);
            TankBlockEntity c = tankAt(level, pos.relative(f)); // FACING points from the mat to the tank
            return c != null && !c.heatPowered;
        }
        return false;
    }

    @Nullable
    private static TankBlockEntity tankAt(Level level, BlockPos p) {
        return level.isLoaded(p) ? TankMultiblock.getController(level, p) : null;
    }
}
