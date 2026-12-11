package org.overengineer.bettacraft.tank;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.FullChunkStatus;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import org.overengineer.bettacraft.BettaCraft;
import org.overengineer.bettacraft.mixin.interior.ServerLevelEmptyTimeAccessor;
import org.overengineer.bettacraft.tank.interior.InteriorManager;
import org.overengineer.bettacraft.tank.interior.InteriorRegion;
import org.overengineer.bettacraft.tank.interior.InteriorRegions;

/**
 * M79.5: the care of a tank goes on while players are in its interior.
 * <p>
 * A player in the interior is in another dimension: the tank's chunk is held loaded ({@link InteriorManager#OCCUPIED_TICKET})
 * but not ticking, and a level without players (single player: the player is inside) stops ticking all its block
 * entities 300 ticks after the last player left it. Before, the tank's care (water, food, breeding, the air of its air
 * stones, timers) stood still for the whole visit, and new air stones never started bubbling.
 * <p>
 * Every server tick, for every occupied tank whose own ticker did not run in this game tick, this runs the tank's ticker
 * and the server tickers of the Bettacraft block entities next to it (feeders, filters, CO2, dosing pumps ...), only
 * those the level did not tick itself. Nothing else of the level ticks (no mobs, no random ticks, no other mods' blocks),
 * so a visit costs about what the care of the tank costs anyway. The game time of the level runs on during the visit, so
 * each care step is the usual 20 ticks, no catch-up burst.
 * <p>
 * <b>Power while driven:</b> the generators, cables and Create networks around the tank do not tick, so nothing refills
 * the stores. While a tick is driven here ({@link #driving()}) the tank and its devices keep the power state they had
 * and draw nothing: the tank powers what its store can afford (as in a ticked care step) but takes no FE from it
 * ({@code TankPower.step}); a device's FE store ({@code DeviceEnergy.use}) and
 * spring ({@code WindSpring.use}) pay a step they can afford without losing it. So a visit never leaves a powered tank
 * worse off than a ticking level would (an unpowered one stays unpowered).
 */
public final class VisitedTankCare {
    /** How far around the tank the block entities of its devices are ticked along (feeders on top, cabinets below ...). */
    public static final int REACH = 2;
    /** For the bench and the GameTests: tank care steps driven here, block entities ticked along, time spent. */
    public static volatile long drivenTicks, deviceTicks, nanos;
    /** Whether a driven tick runs right now (server thread only). */
    private static boolean driving;

    private VisitedTankCare() {}

    public static void tick(MinecraftServer server) {
        var ids = InteriorManager.occupiedRegions();
        if (ids.isEmpty()) return;
        long t0 = System.nanoTime();
        for (int id : ids.toIntArray()) {
            InteriorRegion r = InteriorRegions.get(server).get(id);
            if (r == null || !r.built()) continue;
            ServerLevel level = server.getLevel(r.tankDimension());
            if (level == null || !level.isLoaded(r.tankMin())) continue;
            TankBlockEntity c = TankMultiblock.getController(level, r.tankMin());
            if (c == null || c.isRemoved() || c.getTank().regionId() != id) continue;
            drive(level, c);
        }
        nanos += System.nanoTime() - t0;
    }

    /** Runs the tank's ticker (and its devices') if the level did not in this game tick. */
    static void drive(ServerLevel level, TankBlockEntity c) {
        long now = level.getGameTime();
        if (c.lastServerTick == now) return; // the level ticks the tank itself
        TankData t = c.getTank();
        BoundingBox box = new BoundingBox(t.min().getX() - REACH, t.min().getY() - REACH, t.min().getZ() - REACH,
                t.max().getX() + REACH, t.max().getY() + REACH, t.max().getZ() + REACH);
        // the whole tank with its animals must be there (the inhabitant check would miss animals of an unloaded chunk)
        for (int cx = t.min().getX() >> 4; cx <= t.max().getX() >> 4; cx++)
            for (int cz = t.min().getZ() >> 4; cz <= t.max().getZ() >> 4; cz++)
                if (level.getChunkSource().getChunkNow(cx, cz) == null || !level.areEntitiesLoaded(ChunkPos.asLong(cx, cz))) return;
        List<BlockEntity> devices = new ArrayList<>();
        boolean levelTicks = levelTicksBlockEntities(level);
        for (int cx = box.minX() >> 4; cx <= box.maxX() >> 4; cx++)
            for (int cz = box.minZ() >> 4; cz <= box.maxZ() >> 4; cz++) {
                LevelChunk chunk = level.getChunkSource().getChunkNow(cx, cz);
                if (chunk == null) continue;
                if (levelTicks && chunk.getFullStatus().isOrAfter(FullChunkStatus.BLOCK_TICKING) && level.shouldTickBlocksAt(ChunkPos.asLong(cx, cz))) continue;
                for (BlockEntity be : chunk.getBlockEntities().values()) {
                    if (be instanceof TankBlockEntity || be.isRemoved() || !box.isInside(be.getBlockPos())) continue;
                    ResourceLocation key = BuiltInRegistries.BLOCK_ENTITY_TYPE.getKey(be.getType());
                    if (key != null && BettaCraft.MOD_ID.equals(key.getNamespace())) devices.add(be);
                }
            }
        driving = true;
        try {
            TankCare.serverTick(level, c.getBlockPos(), c.getBlockState(), c);
            drivenTicks++;
            if (org.overengineer.bettacraft.debug.LogArea.CARE.trace && (now + c.getBlockPos().asLong()) % 20 == 0)
                org.overengineer.bettacraft.debug.LogArea.CARE.trace("tank {} at {} cared for while players are inside", t.id(), c.getBlockPos());
            for (BlockEntity be : devices) {
                if (be.isRemoved()) continue;
                tickOne(level, be);
                deviceTicks++;
            }
        } finally {
            driving = false;
        }
    }

    /** Whether the current tick of a tank or device is driven by a visit (then it keeps its power and draws none). */
    public static boolean driving() {
        return driving;
    }

    /**
     * Whether the level ticked its block entities in this tick (called after the levels ticked): it does while it has
     * players or forced chunks and for 300 ticks after the last player left ({@code ServerLevel#tick}).
     */
    public static boolean levelTicksBlockEntities(ServerLevel level) {
        return !level.players().isEmpty() || ((ServerLevelEmptyTimeAccessor) level).bettacraft$emptyTime() <= 300;
    }

    @SuppressWarnings("unchecked")
    private static <T extends BlockEntity> void tickOne(ServerLevel level, T be) {
        BlockEntityTicker<T> ticker = be.getBlockState().getTicker(level, (BlockEntityType<T>) be.getType());
        if (ticker != null) ticker.tick(level, be.getBlockPos(), be.getBlockState(), be);
    }

    /** Whether a position of the tank is in a chunk the level ticks right now (for the GameTests). */
    public static boolean ticksItself(ServerLevel level, BlockPos pos) {
        LevelChunk chunk = level.getChunkSource().getChunkNow(pos.getX() >> 4, pos.getZ() >> 4);
        return chunk != null && levelTicksBlockEntities(level) && chunk.getFullStatus().isOrAfter(FullChunkStatus.BLOCK_TICKING)
                && level.shouldTickBlocksAt(ChunkPos.asLong(pos.getX() >> 4, pos.getZ() >> 4));
    }
}
