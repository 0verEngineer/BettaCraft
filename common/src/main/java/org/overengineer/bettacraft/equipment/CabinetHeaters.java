package org.overengineer.bettacraft.equipment;

import java.util.ArrayList;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import org.overengineer.bettacraft.tank.TankBlock;
import org.overengineer.bettacraft.tank.TankBlockEntity;
import org.overengineer.bettacraft.tank.TankEquipment;

/**
 * M79.6: the heater and cooler places of a cabinet group ({@link CabinetGroup}). Every cabinet has two heater slots, but the
 * group holds at most {@link #PER_FILTER} heaters or coolers per external filter in its cabinets; without a filter none (this
 * corrects M79.5, where a cabinet's heaters needed no filter). A free slot is allowed while the group has room; inserting
 * (the menu, shift-click, a heater used on a cabinet) is refused when there is none. When a filter leaves (taken out, its
 * cabinet broken, the group changed) and the group holds more than its places, the surplus goes into the storage of its
 * cabinet, and what does not fit there drops out in front of it. The heaters kept are those in cabinets with a filter first,
 * then in menu order. Worlds of M79.5 get the same rule when their cabinets and tanks load.
 */
public final class CabinetHeaters {
    /** Heater / cooler places per external filter in the group. */
    public static final int PER_FILTER = FilterHeaters.SLOTS;

    private CabinetHeaters() {}

    /** The places of a group: {@link #PER_FILTER} per cabinet with a filter. */
    public static int places(List<CabinetBlockEntity> group) {
        return PER_FILTER * CabinetGroup.withFilter(group).size();
    }

    /** The heaters and coolers in the heater slots of a group. */
    public static int count(List<CabinetBlockEntity> group) {
        int n = 0;
        for (CabinetBlockEntity c : group) n += c.ownHeaterCount();
        return n;
    }

    /** Free places of the group of {@code cab} (server; 0 without a level). */
    public static int room(@Nullable Level level, CabinetBlockEntity cab) {
        if (level == null) return 0;
        List<CabinetBlockEntity> group = CabinetGroup.of(level, cab);
        return Math.max(0, places(group) - count(group));
    }

    /**
     * The group of {@code cab} when it is completely known: a cabinet under no tank is a group of its own; under a tank only
     * when the tank is loaded and every position under it is loaded and scanned. Null otherwise (then nothing is ejected).
     */
    @Nullable
    public static List<CabinetBlockEntity> settledGroup(Level level, CabinetBlockEntity cab) {
        BlockPos up = cab.getBlockPos().above();
        if (!level.isLoaded(up)) return null;
        if (!(level.getBlockState(up).getBlock() instanceof TankBlock)) return List.of(cab);
        TankBlockEntity tank = CabinetGroup.tankAbove(level, cab);
        if (tank == null) return null;
        if (!TankEquipment.cabinetsComplete(level, tank)) {
            TankEquipment.invalidate(tank);
            if (!TankEquipment.cabinetsComplete(level, tank)) return null;
        }
        return CabinetGroup.of(level, cab);
    }

    /** Applies the rule to the group of {@code cab} (when it is settled). Returns how many heaters left their slot. */
    public static int enforce(ServerLevel level, CabinetBlockEntity cab) {
        List<CabinetBlockEntity> group = settledGroup(level, cab);
        return group == null ? 0 : enforce(level, group);
    }

    /**
     * The care loop's check of a tank's cabinets (every care step; cheap while the group is within its places): the surplus
     * leaves only when every position under the tank is loaded.
     */
    public static int enforceTank(ServerLevel level, TankBlockEntity tank) {
        List<CabinetBlockEntity> cabs = TankEquipment.cabinets(level, tank);
        if (cabs.isEmpty() || count(cabs) <= places(cabs)) return 0;
        if (!TankEquipment.cabinetsComplete(level, tank)) {
            TankEquipment.invalidate(tank);
            if (!TankEquipment.cabinetsComplete(level, tank)) return 0;
            cabs = TankEquipment.cabinets(level, tank);
        }
        List<CabinetBlockEntity> group = new ArrayList<>();
        for (CabinetBlockEntity c : cabs) if (!c.isRemoved()) group.add(c);
        group.sort(CabinetGroup.ORDER);
        return enforce(level, group);
    }

    /** The heaters beyond the group's places go into their cabinet's storage (else out in front of it). */
    static int enforce(ServerLevel level, List<CabinetBlockEntity> group) {
        int places = places(group);
        if (count(group) <= places) return 0;
        List<CabinetBlockEntity> order = new ArrayList<>();
        for (CabinetBlockEntity c : group) if (c.hasFilter()) order.add(c);
        for (CabinetBlockEntity c : group) if (!c.hasFilter()) order.add(c);
        int kept = 0, moved = 0;
        for (CabinetBlockEntity c : order) {
            for (int i = 0; i < FilterHeaters.SLOTS; i++) {
                int slot = CabinetBlockEntity.HEATER_SLOT0 + i;
                ItemStack h = c.items().getStackInSlot(slot);
                if (h.isEmpty()) continue;
                if (kept < places) {
                    kept++;
                    continue;
                }
                c.items().setStackInSlot(slot, ItemStack.EMPTY);
                ItemStack rest = intoStorage(c, h.copy());
                if (!rest.isEmpty()) {
                    BlockState state = c.getBlockState();
                    Direction front = state.hasProperty(CabinetBlock.FACING) ? state.getValue(CabinetBlock.FACING) : Direction.NORTH;
                    Block.popResourceFromFace(level, c.getBlockPos(), front, rest);
                }
                moved++;
            }
        }
        if (moved > 0 && org.overengineer.bettacraft.debug.LogArea.TANK.debug) {
            org.overengineer.bettacraft.debug.LogArea.TANK.debug("cabinet group at {}: {} heater(s) beyond its {} place(s) left their slots",
                    group.getFirst().getBlockPos(), moved, places);
        }
        return moved;
    }

    /** Into the cabinet's storage, onto stacks of the same item first; returns the rest. */
    private static ItemStack intoStorage(CabinetBlockEntity c, ItemStack s) {
        ItemStack rest = s;
        for (int pass = 0; pass < 2 && !rest.isEmpty(); pass++) {
            for (int k = 1; k <= CabinetBlockEntity.STORAGE && !rest.isEmpty(); k++) {
                boolean empty = c.items().getStackInSlot(k).isEmpty();
                if (empty != (pass == 1)) continue;
                rest = c.items().insertItem(k, rest, false);
            }
        }
        return rest;
    }
}
