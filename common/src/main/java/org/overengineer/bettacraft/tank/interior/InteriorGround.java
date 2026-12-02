package org.overengineer.bettacraft.tank.interior;

import it.unimi.dsi.fastutil.ints.Int2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.longs.Long2LongOpenHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.overengineer.bettacraft.plants.AquaticPlantBlock;
import org.overengineer.bettacraft.plants.PlantPart;

/**
 * Height of the walkable top of every interior column (M14): where shrimp, crayfish and snails walk on substrate,
 * decoration and plants. One value per interior block column, in 1/16 of an interior block above the interior floor (0 =
 * the floor). Solid blocks count with the top of their collision shape, aquarium plants (no collision) with their leaves
 * (the flat carpet low), the invisible walls of a free shape like solid blocks. Computed lazily, cached, invalidated by
 * block changes like {@link InteriorObstacles}; columns in interior chunks that are not loaded get a short ticket and count
 * as floor until they are there.
 */
public final class InteriorGround {
    private static final short UNKNOWN = Short.MIN_VALUE;

    private static final class Map {
        final int sx, sy, sz;
        final short[] top;
        final Long2LongOpenHashMap ticketTime = new Long2LongOpenHashMap();

        Map(InteriorRegion r) {
            sx = r.sizeX();
            sy = r.sizeY();
            sz = r.sizeZ();
            top = new short[sx * sz];
            java.util.Arrays.fill(top, UNKNOWN);
        }
    }

    private static final Int2ObjectOpenHashMap<Map> MAPS = new Int2ObjectOpenHashMap<>();

    /** M70: interior chunks asked for by the walkable-top map (the bench log). */
    public static volatile int tickets;

    private InteriorGround() {}

    static void invalidate(int regionId, int lx, int lz) {
        Map m = MAPS.get(regionId);
        if (m == null || lx < 0 || lz < 0 || lx >= m.sx || lz >= m.sz) return;
        m.top[lz * m.sx + lx] = UNKNOWN;
    }

    public static void forget(int regionId) {
        MAPS.remove(regionId);
    }

    public static void clearAll() {
        MAPS.clear();
    }

    /**
     * Top of the walkable surface of the interior column (lx, lz) in 1/16 interior block above the floor, 0 when the
     * column is empty, the interior is not there or its chunk is not loaded yet.
     */
    public static int top16(MinecraftServer server, InteriorRegion r, int lx, int lz) {
        return Math.max(0, top16Known(server, r, lx, lz));
    }

    /**
     * M74: as {@link #top16}, but -1 while the column is not known yet (its chunk is not loaded and the region's miniature is
     * still being built after a start, M72 {@link InteriorSync#viewComing}). The animals must not take the floor for the ground
     * then: they walked down into the substrate and stayed there.
     */
    public static int top16Known(MinecraftServer server, InteriorRegion r, int lx, int lz) {
        if (lx < 0 || lz < 0 || lx >= r.sizeX() || lz >= r.sizeZ()) return 0;
        ServerLevel interior = InteriorManager.interiorLevel(server);
        if (interior == null || !r.built()) return 0;
        if (unknownForTest(server, r.id())) return -1;
        Map m = MAPS.get(r.id());
        if (m == null || m.sx != r.sizeX() || m.sz != r.sizeZ() || m.sy != r.sizeY()) {
            m = new Map(r);
            MAPS.put(r.id(), m);
        }
        int i = lz * m.sx + lx;
        if (m.top[i] == UNKNOWN) {
            int v = compute(interior, r, m, lx, lz);
            if (v == UNKNOWN) return -1;
            m.top[i] = (short) v;
        }
        return m.top[i];
    }

    /**
     * M21: the walkable surface of the column (lx, lz) at or below the interior height {@code from16} (1/16 interior
     * block above the floor): under an overhang or in a cave the floor there, not the top of the rock above. Not cached
     * (a short scan of one column); -1 when the column is not known. M74: a column whose chunk is not loaded is read from
     * the region's miniature (as {@link #top16}) instead of giving up.
     */
    public static int floor16(MinecraftServer server, InteriorRegion r, int lx, int lz, int from16) {
        if (lx < 0 || lz < 0 || lx >= r.sizeX() || lz >= r.sizeZ()) return 0;
        ServerLevel interior = InteriorManager.interiorLevel(server);
        if (interior == null || !r.built()) return 0;
        if (unknownForTest(server, r.id())) return -1;
        int x = r.originX() + lx, z = r.originZ() + lz;
        LevelChunk chunk = interior.getChunkSource().getChunkNow(x >> 4, z >> 4);
        InteriorSync.View view = null;
        if (chunk == null) {
            view = InteriorSync.pendingAt(r, lx, lz) ? null : InteriorSync.view(server, r);
            if (view == null) return -1;
        }
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
        int start = Math.min(r.sizeY() - 1, Math.max(0, Math.floorDiv(from16, 16)));
        for (int ly = start; ly >= 0; ly--) {
            int top = surface(interior, chunk, view, p, x, z, lx, lz, ly);
            if (top < 0) continue;
            // M22.5: the height lies inside a solid block: the ground is the top of the whole solid stack, not of the
            // block it was found in (a crayfish beside a pillar under a table stood inside the pillar's next block)
            if (ly == start && top > from16) {
                for (int up = ly + 1; up < r.sizeY(); up++) {
                    int above = surface(interior, chunk, view, p, x, z, lx, lz, up);
                    if (above < 0 || above <= top) break;
                    top = above;
                }
            }
            return top;
        }
        return 0;
    }

    /**
     * M74 tests: the ground of these regions counts as not known (as after a start while their miniature is rebuilt) until the
     * server tick given (it expires by itself, also when a test fails).
     */
    private static final it.unimi.dsi.fastutil.ints.Int2IntOpenHashMap UNKNOWN_FOR_TEST = new it.unimi.dsi.fastutil.ints.Int2IntOpenHashMap();

    public static void unknownForTest(MinecraftServer server, int regionId, int ticks) {
        if (ticks > 0) UNKNOWN_FOR_TEST.put(regionId, server.getTickCount() + ticks);
        else UNKNOWN_FOR_TEST.remove(regionId);
    }

    private static boolean unknownForTest(MinecraftServer server, int regionId) {
        if (UNKNOWN_FOR_TEST.isEmpty()) return false;
        int until = UNKNOWN_FOR_TEST.getOrDefault(regionId, Integer.MIN_VALUE);
        if (until == Integer.MIN_VALUE) return false;
        if (server.getTickCount() < until) return true;
        UNKNOWN_FOR_TEST.remove(regionId);
        return false;
    }

    /**
     * Top of the walkable surface of one block in 1/16 above the interior floor, -1 when it is passable; from the loaded
     * chunk or (M74, {@code chunk} null) from the region's miniature.
     */
    private static int surface(ServerLevel interior, @javax.annotation.Nullable LevelChunk chunk, @javax.annotation.Nullable InteriorSync.View view,
                               BlockPos.MutableBlockPos p, int x, int z, int lx, int lz, int ly) {
        p.set(x, InteriorRegion.BASE_Y + ly, z);
        BlockState s = chunk != null ? chunk.getBlockState(p) : view.get(lx, ly, lz);
        if (s.isAir()) return -1;
        if (InteriorManager.isShellBlock(s)) return (ly + 1) * 16;
        if (s.getBlock() instanceof AquaticPlantBlock) {
            PlantPart part = s.getValue(AquaticPlantBlock.PART);
            if (part == PlantPart.CUTTING) return -1;
            return ly * 16 + (part == PlantPart.MAT ? 6 : 16);
        }
        VoxelShape shape = chunk != null ? s.getCollisionShape(interior, p)
                : s.getCollisionShape(net.minecraft.world.level.EmptyBlockGetter.INSTANCE, p);
        if (shape.isEmpty()) return -1;
        return ly * 16 + (int) Math.round(Math.max(1, Math.min(16, shape.max(Direction.Axis.Y) * 16)));
    }

    /** M70 tests: the walkable top of a column from the region's miniature (-1 without one). */
    public static int topFromMiniature(MinecraftServer server, InteriorRegion r, int lx, int lz) {
        InteriorSync.View view = InteriorSync.view(server, r);
        return view == null ? -1 : compute(view, r, lx, lz);
    }

    /** M70: as below from the region's miniature (shapes against an empty world: the chunk is not there). */
    static int compute(InteriorSync.View view, InteriorRegion r, int lx, int lz) {
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
        for (int ly = r.sizeY() - 1; ly >= 0; ly--) {
            BlockState s = view.get(lx, ly, lz);
            if (s.isAir()) continue;
            if (s.getBlock() instanceof AquaticPlantBlock) {
                PlantPart part = s.getValue(AquaticPlantBlock.PART);
                if (part == PlantPart.CUTTING) continue;
                return ly * 16 + (part == PlantPart.MAT ? 6 : 16);
            }
            VoxelShape shape = s.getCollisionShape(net.minecraft.world.level.EmptyBlockGetter.INSTANCE, p.set(r.originX() + lx, InteriorRegion.BASE_Y + ly, r.originZ() + lz));
            if (shape.isEmpty()) continue;
            return ly * 16 + (int) Math.round(Math.max(1, Math.min(16, shape.max(Direction.Axis.Y) * 16)));
        }
        return 0;
    }

    private static int compute(ServerLevel interior, InteriorRegion r, Map m, int lx, int lz) {
        int x = r.originX() + lx, z = r.originZ() + lz;
        LevelChunk chunk = interior.getChunkSource().getChunkNow(x >> 4, z >> 4);
        if (chunk == null) {
            // M70: from the miniature (the snapshot on disk after a start) instead of loading the chunk
            InteriorSync.View view = InteriorSync.pendingAt(r, lx, lz) ? null : InteriorSync.view(interior.getServer(), r);
            if (view != null) {
                InteriorSync.viewReads++;
                return compute(view, r, lx, lz);
            }
            // M72: a region never encoded gets its miniature in the background (no chunk loaded for it); unknown until then
            if (InteriorSync.viewComing(interior.getServer(), r)) return UNKNOWN;
            long key = ChunkPos.pack(x >> 4, z >> 4);
            long now = interior.getGameTime();
            if (now - m.ticketTime.getOrDefault(key, -1000L) > 200) {
                m.ticketTime.put(key, now);
                interior.getChunkSource().addTicketWithRadius(org.overengineer.bettacraft.registry.ModTickets.INTERIOR.get(), ChunkPos.unpack(key), 0);
                tickets++; // M70: the bench log
            }
            return UNKNOWN;
        }
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
        for (int ly = r.sizeY() - 1; ly >= 0; ly--) {
            p.set(x, InteriorRegion.BASE_Y + ly, z);
            BlockState s = chunk.getBlockState(p);
            if (s.isAir()) continue;
            if (InteriorManager.isShellBlock(s)) return (ly + 1) * 16;
            if (s.getBlock() instanceof AquaticPlantBlock) {
                PlantPart part = s.getValue(AquaticPlantBlock.PART);
                if (part == PlantPart.CUTTING) continue;
                return ly * 16 + (part == PlantPart.MAT ? 6 : 16);
            }
            VoxelShape shape = s.getCollisionShape(interior, p);
            if (shape.isEmpty()) continue;
            return ly * 16 + (int) Math.round(Math.max(1, Math.min(16, shape.max(Direction.Axis.Y) * 16)));
        }
        return 0;
    }
}
