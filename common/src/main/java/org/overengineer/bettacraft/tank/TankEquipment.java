package org.overengineer.bettacraft.tank;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import org.overengineer.bettacraft.equipment.CabinetBlock;
import org.overengineer.bettacraft.equipment.CabinetBlockEntity;
import org.overengineer.bettacraft.equipment.ExternalFilterBlock;
import org.overengineer.bettacraft.equipment.FilterHeaters;
import org.overengineer.bettacraft.equipment.FilterHost;

/**
 * Equipment around a tank (M4): external filter blocks next to the walls (facing a block of the tank) and cabinets
 * directly below the tank (PLAN 6.2 / 6.5); since M10 along every outer face of a free shape. The positions are cached in the controller and rescanned at most
 * once per second; every use re-checks the block entity. M70 (S3): rescanned only after a neighbour of a tank block changed
 * (or {@link #invalidate}), else every {@link #SAFETY_RESCAN_TICKS}.
 */
public final class TankEquipment {
    private static final long RESCAN_TICKS = 20;
    /**
     * M70 (S3): without a change next to the tank (a neighbour update of a tank block, {@link #invalidate}) the positions are
     * scanned again only this often (for what changes without telling: chunks of neighbours loading, feature switches).
     */
    static final long SAFETY_RESCAN_TICKS = 400;

    private TankEquipment() {}

    private static void scanIfNeeded(Level level, TankBlockEntity c) {
        long now = level.getGameTime();
        long last = c.equipmentScanTime;
        if (last != Long.MIN_VALUE && now >= last && c.equipmentFacesOf == c.getTank()
                && (now - last < RESCAN_TICKS || !c.equipmentDirty && now - last < SAFETY_RESCAN_TICKS)) return;
        c.equipmentScanTime = now;
        c.equipmentDirty = false;
        c.equipmentScans++;
        TankData t = c.getTank();
        List<BlockPos> filters = new ArrayList<>(), cabinets = new ArrayList<>(), skimmers = new ArrayList<>(), pumps = new ArrayList<>(), co2 = new ArrayList<>();
        List<BlockPos> mats = new ArrayList<>(), misters = new ArrayList<>(); // M31
        List<BlockPos> drives = new ArrayList<>(); // M41
        TankDrive.Bridge drive = TankDrive.BRIDGE;
        // M10: every outer side face of the shape (also the walls of a notch), and below every block without a tank
        // block under it (the bottom layer of a cuboid; for a free shape also under raised parts)
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
        // M17: the outer faces are worked out once per tank (its members never change), not every second for every member
        if (c.equipmentFacesOf != t) {
            it.unimi.dsi.fastutil.longs.LongArrayList faces = new it.unimi.dsi.fastutil.longs.LongArrayList();
            it.unimi.dsi.fastutil.bytes.ByteArrayList dirs = new it.unimi.dsi.fastutil.bytes.ByteArrayList();
            for (long l : t.members()) {
                for (Direction d : Direction.values()) {
                    if (d == Direction.UP || t.contains(BlockPos.offset(l, d))) continue;
                    faces.add(BlockPos.offset(l, d));
                    dirs.add((byte) d.get3DDataValue());
                }
            }
            c.equipmentFaces = faces.toLongArray();
            c.equipmentFaceDirs = dirs.toByteArray();
            c.equipmentFacesOf = t;
        }
        for (int i = 0; i < c.equipmentFaces.length; i++) {
            Direction d = Direction.from3DDataValue(c.equipmentFaceDirs[i]);
            p.set(c.equipmentFaces[i]);
            // M41: a drive adapter with its back on this face (on a wall or under the tank)
            if (drive != null && level.isLoaded(p) && drive.isAdapter(level.getBlockState(p), d)) drives.add(p.immutable());
            if (d == Direction.DOWN) {
                if (level.isLoaded(p) && level.getBlockState(p).getBlock() instanceof CabinetBlock) cabinets.add(p.immutable());
                if (level.isLoaded(p) && isMat(level.getBlockState(p), Direction.UP)) mats.add(p.immutable()); // M31: a heat mat under the floor
            } else {
                // M31: a heat mat stuck to the wall, a mister beside the tank
                if (level.isLoaded(p) && isMat(level.getBlockState(p), d.getOpposite())) mats.add(p.immutable());
                if (level.isLoaded(p) && level.getBlockState(p).getBlock() instanceof org.overengineer.bettacraft.terrarium.MisterBlock) misters.add(p.immutable());
                check(level, t, p, d.getOpposite(), filters, skimmers);
                checkBelow(level, t, p, d.getOpposite(), filters); // M62
                // M23: an air pump beside the tank (it serves the first tank it touches)
                if (level.isLoaded(p) && level.getBlockState(p).getBlock() instanceof org.overengineer.bettacraft.equipment.AirPumpBlock) pumps.add(p.immutable());
                if (level.isLoaded(p) && level.getBlockState(p).getBlock() instanceof org.overengineer.bettacraft.co2.Co2SourceBlock) co2.add(p.immutable()); // M25
            }
        }
        for (BlockPos top : t.openTops()) {
            if (level.isLoaded(top) && level.getBlockState(top).getBlock() instanceof org.overengineer.bettacraft.terrarium.MisterBlock) misters.add(top.immutable()); // M31
            if (level.isLoaded(top) && level.getBlockState(top).getBlock() instanceof org.overengineer.bettacraft.equipment.AirPumpBlock) pumps.add(top.immutable());
            if (level.isLoaded(top) && level.getBlockState(top).getBlock() instanceof org.overengineer.bettacraft.co2.Co2SourceBlock) co2.add(top.immutable()); // M25
        }
        filters.sort(java.util.Comparator.comparingLong(BlockPos::asLong));
        cabinets.sort(java.util.Comparator.comparingLong(BlockPos::asLong));
        c.filterCache = List.copyOf(filters);
        c.cabinetCache = List.copyOf(cabinets);
        if (drive != null) cabinetAdapters(level, c, cabinets, drive, drives); // M69.5 point 14
        drives.sort(java.util.Comparator.comparingLong(BlockPos::asLong));
        c.driveCache = List.copyOf(new java.util.LinkedHashSet<>(drives));
        skimmers.sort(java.util.Comparator.comparingLong(BlockPos::asLong));
        c.skimmerCache = List.copyOf(skimmers);
        List<BlockPos> mine = new ArrayList<>();
        for (BlockPos ap : new java.util.LinkedHashSet<>(pumps)) {
            BlockPos tb = org.overengineer.bettacraft.equipment.AirPumpBlockEntity.tankBlock(level, ap);
            if (tb != null && t.contains(tb)) mine.add(ap);
        }
        mine.sort(java.util.Comparator.comparingLong(BlockPos::asLong));
        c.airPumpCache = List.copyOf(mine);
        // M25: CO2 sources serve the first tank they touch, like the air pumps
        List<BlockPos> gas = new ArrayList<>();
        for (BlockPos sp : new java.util.LinkedHashSet<>(co2)) {
            BlockPos tb = org.overengineer.bettacraft.equipment.AirPumpBlockEntity.tankBlock(level, sp);
            if (tb != null && t.contains(tb)) gas.add(sp);
        }
        gas.sort(java.util.Comparator.comparingLong(BlockPos::asLong));
        c.co2Cache = List.copyOf(gas);
        // M31: heat mats (deduplicated: a mat on an inner corner touches two faces) and the misters that serve this tank
        c.heatMatCache = List.copyOf(new java.util.LinkedHashSet<>(mats));
        List<BlockPos> mist = new ArrayList<>();
        for (BlockPos mp : new java.util.LinkedHashSet<>(misters)) {
            BlockPos tb = org.overengineer.bettacraft.equipment.AirPumpBlockEntity.tankBlock(level, mp);
            if (tb != null && t.contains(tb)) mist.add(mp);
        }
        mist.sort(java.util.Comparator.comparingLong(BlockPos::asLong));
        c.misterCache = List.copyOf(mist);
    }

    private static boolean isMat(BlockState s, Direction towardsTank) {
        return s.getBlock() instanceof org.overengineer.bettacraft.terrarium.HeatMatBlock
                && s.getValue(org.overengineer.bettacraft.terrarium.HeatMatBlock.FACING) == towardsTank;
    }

    /** M31: heat mats on this tank (under its floor or on its walls). */
    public static List<BlockPos> heatMats(Level level, TankBlockEntity c) {
        scanIfNeeded(level, c);
        List<BlockPos> out = new ArrayList<>();
        for (BlockPos p : c.heatMatCache) if (level.isLoaded(p) && level.getBlockState(p).getBlock() instanceof org.overengineer.bettacraft.terrarium.HeatMatBlock) out.add(p);
        return out;
    }

    /** M31: misters on or beside this tank. */
    public static List<org.overengineer.bettacraft.terrarium.MisterBlockEntity> misters(Level level, TankBlockEntity c) {
        scanIfNeeded(level, c);
        List<org.overengineer.bettacraft.terrarium.MisterBlockEntity> out = new ArrayList<>();
        for (BlockPos p : c.misterCache) if (level.isLoaded(p) && level.getBlockEntity(p) instanceof org.overengineer.bettacraft.terrarium.MisterBlockEntity m) out.add(m);
        return out;
    }

    /** M25: CO2 sources (bio CO2 bottles, gas cylinders) that serve this tank. */
    public static List<BlockPos> co2Sources(Level level, TankBlockEntity c) {
        scanIfNeeded(level, c);
        List<BlockPos> out = new ArrayList<>();
        for (BlockPos p : c.co2Cache) if (level.isLoaded(p) && level.getBlockState(p).getBlock() instanceof org.overengineer.bettacraft.co2.Co2SourceBlock) out.add(p);
        return out;
    }

    /** M23: air pumps that serve this tank (M29.1: also the air pumps in the cabinets under it). */
    public static List<org.overengineer.bettacraft.equipment.AirSource> airPumps(Level level, TankBlockEntity c) {
        scanIfNeeded(level, c);
        List<org.overengineer.bettacraft.equipment.AirSource> out = new ArrayList<>();
        for (BlockPos p : c.airPumpCache) {
            if (level.isLoaded(p) && level.getBlockEntity(p) instanceof org.overengineer.bettacraft.equipment.AirPumpBlockEntity a) out.add(a);
        }
        for (BlockPos p : c.cabinetCache) {
            if (level.isLoaded(p) && level.getBlockEntity(p) instanceof org.overengineer.bettacraft.equipment.CabinetBlockEntity cab && cab.hasAirPump()) out.add(cab);
        }
        return out;
    }

    private static void check(Level level, TankData t, BlockPos p, Direction towardsTank, List<BlockPos> out, List<BlockPos> skimmers) {
        if (!level.isLoaded(p)) return;
        BlockState s = level.getBlockState(p);
        if (s.getBlock() instanceof ExternalFilterBlock && feeds(level, p, s, towardsTank, t)) {
            out.add(p.immutable());
        } else if (s.getBlock() instanceof org.overengineer.bettacraft.reef.ProteinSkimmerBlock
                && s.getValue(org.overengineer.bettacraft.reef.ProteinSkimmerBlock.FACING) == towardsTank && t.contains(p.relative(towardsTank))) {
            skimmers.add(p.immutable()); // M20
        }
    }

    /**
     * Whether the external filter at {@code p} (state {@code s}) feeds tank {@code t} through the wall block in direction
     * {@code towardsTank} at its own height: the tank in front of it, or (M62) the tank chosen for it.
     */
    private static boolean feeds(Level level, BlockPos p, BlockState s, Direction towardsTank, TankData t) {
        BlockPos wall = p.relative(towardsTank);
        if (level.getBlockEntity(p) instanceof org.overengineer.bettacraft.equipment.ExternalFilterBlockEntity f && f.link() != null) {
            return f.link().equals(wall) && t.contains(wall);
        }
        return s.getValue(ExternalFilterBlock.FACING) == towardsTank && t.contains(wall);
    }

    /** M62: an external filter one or two blocks below the wall face {@code p} that was chosen for this tank. */
    private static void checkBelow(Level level, TankData t, BlockPos p, Direction towardsTank, List<BlockPos> out) {
        if (!org.overengineer.bettacraft.equipment.FilterLinks.belowAllowed()) return;
        BlockPos wall = p.relative(towardsTank);
        for (int dy = 1; dy <= org.overengineer.bettacraft.equipment.FilterLinks.MAX_BELOW; dy++) {
            BlockPos q = p.below(dy);
            if (!level.isLoaded(q) || !(level.getBlockState(q).getBlock() instanceof ExternalFilterBlock)) continue;
            if (level.getBlockEntity(q) instanceof org.overengineer.bettacraft.equipment.ExternalFilterBlockEntity f && wall.equals(f.link()) && t.contains(wall)) {
                out.add(q.immutable());
            }
        }
    }

    /** M20: protein skimmers hanging on the tank. */
    public static List<BlockPos> skimmers(Level level, TankBlockEntity c) {
        scanIfNeeded(level, c);
        List<BlockPos> out = new ArrayList<>();
        for (BlockPos p : c.skimmerCache) {
            if (level.isLoaded(p) && level.getBlockState(p).getBlock() instanceof org.overengineer.bettacraft.reef.ProteinSkimmerBlock) out.add(p);
        }
        return out;
    }

    /** Forget the cached positions (after placing / breaking equipment, so a test or menu sees it at once). */
    public static void invalidate(TankBlockEntity c) {
        c.equipmentScanTime = Long.MIN_VALUE;
    }

    /** Filters attached to the tank: filter blocks and cabinets below the tank that hold a filter. */
    public static List<FilterHost> filters(Level level, TankBlockEntity c) {
        scanIfNeeded(level, c);
        List<FilterHost> out = new ArrayList<>();
        for (BlockPos p : c.filterCache) {
            if (level.isLoaded(p) && level.getBlockEntity(p) instanceof FilterHost f && f.hasFilter()) out.add(f);
        }
        for (CabinetBlockEntity cab : cabinets(level, c)) if (cab.hasFilter()) out.add(cab);
        out.addAll(org.overengineer.bettacraft.equipment.Sump.hosts(level, c)); // M49: the return pumps of the sumps
        return out;
    }

    /**
     * M79.5: everything attached to the tank that holds heaters or coolers: the filters ({@link #filters}) and every cabinet under
     * it (a cabinet's heaters work without a filter in it).
     */
    public static List<FilterHost> heaterHosts(Level level, TankBlockEntity c) {
        List<FilterHost> out = filters(level, c);
        for (CabinetBlockEntity cab : cabinets(level, c)) if (!out.contains(cab)) out.add(cab);
        return out;
    }

    /** M41: the drive adapters on this tank (only with Create). */
    /**
     * M69.5 point 14: drive adapters with their plate on a cabinet of the tank: on any block of a row of joined cabinets under it
     * (also a block of the row that sticks out beside the tank) and on stone cabinets. An adapter belongs to one tank only: the
     * tank on the cabinet block it sits on, else the first tank on its row (from the left), so no tank counts it twice and two
     * tanks never share it. The cabinet's own shaft ({@code CreateDrive.shaftAt}) never takes an adapter, so they do not double.
     */
    private static void cabinetAdapters(Level level, TankBlockEntity c, List<BlockPos> cabinets, TankDrive.Bridge drive, List<BlockPos> drives) {
        java.util.Set<BlockPos> seen = new java.util.HashSet<>();
        for (BlockPos cp : cabinets) {
            if (!level.isLoaded(cp) || !(level.getBlockEntity(cp) instanceof CabinetBlockEntity cab)) continue;
            List<CabinetBlockEntity> row = org.overengineer.bettacraft.compat.info.InfoData.cabinetRow(level, cab);
            for (CabinetBlockEntity x : row) {
                BlockPos xp = x.getBlockPos();
                if (!seen.add(xp) || cabinetTank(level, x, row) != c) continue;
                for (Direction d : Direction.values()) {
                    BlockPos q = xp.relative(d);
                    if (level.isLoaded(q) && drive.isAdapter(level.getBlockState(q), d)) drives.add(q.immutable());
                }
            }
        }
    }

    /** M69.5 point 14: the tank a cabinet block powers: the tank on it, else the first tank on its row; null without one. */
    @javax.annotation.Nullable
    public static TankBlockEntity cabinetTank(Level level, CabinetBlockEntity cab, List<CabinetBlockEntity> row) {
        TankBlockEntity on = tankOn(level, cab.getBlockPos());
        if (on != null) return on;
        for (CabinetBlockEntity x : row) {
            TankBlockEntity t = tankOn(level, x.getBlockPos());
            if (t != null) return t;
        }
        return null;
    }

    @javax.annotation.Nullable
    private static TankBlockEntity tankOn(Level level, BlockPos cabinet) {
        BlockPos up = cabinet.above();
        if (!level.isLoaded(up) || !(level.getBlockState(up).getBlock() instanceof TankBlock)) return null;
        return TankMultiblock.getController(level, up);
    }

    public static List<BlockPos> driveAdapters(Level level, TankBlockEntity c) {
        scanIfNeeded(level, c);
        return c.driveCache;
    }

    /** Cabinets directly below the tank. */
    public static List<CabinetBlockEntity> cabinets(Level level, TankBlockEntity c) {
        scanIfNeeded(level, c);
        List<CabinetBlockEntity> out = new ArrayList<>();
        for (BlockPos p : c.cabinetCache) {
            if (level.isLoaded(p) && level.getBlockEntity(p) instanceof CabinetBlockEntity cab) out.add(cab);
        }
        return out;
    }

    /**
     * M79.6: whether every position under the tank is loaded and every cabinet there is in the scan (a cabinet of a chunk that
     * loaded after the last scan is not): only then is the cabinet group complete (the heater rule ejects nothing otherwise).
     */
    public static boolean cabinetsComplete(Level level, TankBlockEntity c) {
        scanIfNeeded(level, c);
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
        for (int i = 0; i < c.equipmentFaces.length; i++) {
            if (c.equipmentFaceDirs[i] != Direction.DOWN.get3DDataValue()) continue;
            p.set(c.equipmentFaces[i]);
            if (!level.isLoaded(p)) return false;
            if (level.getBlockState(p).getBlock() instanceof CabinetBlock && !c.cabinetCache.contains(p)) return false;
        }
        return true;
    }

    /** Number of filter blocks next to the tank (without cabinet filters). */
    public static int filterBlockCount(Level level, TankBlockEntity c) {
        int n = 0;
        for (FilterHost f : filters(level, c)) if (!(f instanceof CabinetBlockEntity)) n++;
        return n;
    }

    /**
     * Migration of the old heater slots (schema v3): heaters left in them move into free heater slots of attached
     * filters. Returns the number moved. Nothing is lost: what does not fit stays in the old slots.
     */
    public static int moveLegacyHeaters(ServerLevel level, TankBlockEntity c) {
        TankData t = c.getTank();
        if (!t.hasLegacyHeaters()) return 0;
        List<FilterHost> filters = heaterHosts(level, c); // M79.5: also cabinets without a filter
        if (filters.isEmpty()) return 0;
        int moved = 0;
        var legacy = t.legacyHeaters();
        for (int i = 0; i < legacy.getContainerSize(); i++) {
            ItemStack s = legacy.getItem(i);
            if (s.isEmpty() || !FilterHeaters.isHeater(s)) continue;
            for (FilterHost f : filters) {
                while (!s.isEmpty() && f.freeHeaterSlots() > 0 && f.insertHeater(s.copyWithCount(1))) {
                    s.shrink(1);
                    moved++;
                }
            }
            legacy.setItem(i, s.isEmpty() ? ItemStack.EMPTY : s);
        }
        if (moved > 0) {
            TankCare.log(level, c, "log.bettacraft.heaters_moved", String.valueOf(moved));
            c.setChanged();
        }
        return moved;
    }
}
