package org.overengineer.bettacraft.equipment;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.world.level.Level;
import org.overengineer.bettacraft.tank.TankBlockEntity;
import org.overengineer.bettacraft.tank.TankEquipment;

/**
 * M79.5: the cabinets that act as one under-cabinet: every cabinet directly under a block of the same tank, whatever its shape
 * (an L, normal blocks between them), facing or texture row. The cabinet menu opens all of them together, the intake sponge
 * goes on the next filter of the group without one and the overlays count the whole group. Every cabinet still keeps its own
 * nine storage slots, filter slot (with its own outlet side), air pump and sump; breaking one drops only its own content.
 * A cabinet under no tank is a group of its own; cabinets under two different tanks are two groups even when they touch.
 */
public final class CabinetGroup {
    /** Most cabinets one group menu lists (a huge tank stays cheap to sync). */
    public static final int MAX = 256;
    /** The order of the menu: bottom to top, then north to south, then west to east. */
    public static final Comparator<CabinetBlockEntity> ORDER = Comparator
            .<CabinetBlockEntity>comparingInt(c -> c.getBlockPos().getY())
            .thenComparingInt(c -> c.getBlockPos().getZ())
            .thenComparingInt(c -> c.getBlockPos().getX());

    private CabinetGroup() {}

    /** The tank directly above this cabinet (the tank the group belongs to), or null. */
    @Nullable
    public static TankBlockEntity tankAbove(Level level, CabinetBlockEntity cab) {
        return level == null ? null : FilterHost.tankOf(level, cab.tankBlockPos());
    }

    /**
     * The group of {@code cab} in menu order (always contains {@code cab}; at most {@link #MAX}): the cabinets under the tank
     * above it, or only {@code cab} without a tank.
     */
    public static List<CabinetBlockEntity> of(Level level, CabinetBlockEntity cab) {
        TankBlockEntity tank = tankAbove(level, cab);
        if (tank == null) return List.of(cab);
        List<CabinetBlockEntity> all = TankEquipment.cabinets(level, tank);
        if (!all.contains(cab)) { // placed since the last scan of the tank's equipment
            TankEquipment.invalidate(tank);
            all = TankEquipment.cabinets(level, tank);
        }
        List<CabinetBlockEntity> out = new ArrayList<>();
        for (CabinetBlockEntity c : all) if (!c.isRemoved()) out.add(c);
        if (!out.contains(cab)) out.add(cab);
        out.sort(ORDER);
        if (out.size() > MAX) {
            List<CabinetBlockEntity> cut = new ArrayList<>(out.subList(0, MAX));
            if (!cut.contains(cab)) cut.set(MAX - 1, cab);
            cut.sort(ORDER);
            out = cut;
        }
        return out;
    }

    /** The cabinets of the group that hold a filter. */
    public static List<CabinetBlockEntity> withFilter(List<CabinetBlockEntity> group) {
        List<CabinetBlockEntity> out = new ArrayList<>();
        for (CabinetBlockEntity c : group) if (c.hasFilter()) out.add(c);
        return out;
    }

    /** How many filters of the group have an intake sponge. */
    public static int sponged(List<CabinetBlockEntity> group) {
        int n = 0;
        for (CabinetBlockEntity c : group) if (c.hasFilter() && c.intakeSponge()) n++;
        return n;
    }

    /**
     * The cabinet whose filter takes the next intake sponge: {@code clicked} when its filter has none, else the first filter of
     * the group without one; null when every filter has one (or there is none).
     */
    @Nullable
    public static CabinetBlockEntity nextWithoutSponge(List<CabinetBlockEntity> group, CabinetBlockEntity clicked) {
        if (clicked.hasFilter() && !clicked.intakeSponge()) return clicked;
        for (CabinetBlockEntity c : group) if (c.hasFilter() && !c.intakeSponge()) return c;
        return null;
    }

    /**
     * The cabinet that takes a heater: {@code clicked} when it has a free heater slot the group may fill, else the first of the
     * group with one (M79.6: none while the group's places, 2 per external filter, are used).
     */
    @Nullable
    public static CabinetBlockEntity nextWithHeaterRoom(List<CabinetBlockEntity> group, CabinetBlockEntity clicked) {
        if (clicked.freeHeaterSlots() > 0) return clicked;
        for (CabinetBlockEntity c : group) if (c.freeHeaterSlots() > 0) return c;
        return null;
    }
}
