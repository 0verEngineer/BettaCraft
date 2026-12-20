package org.overengineer.bettacraft.tank.interior;

import it.unimi.dsi.fastutil.ints.Int2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.longs.Long2LongOpenHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.phys.Vec3;
import org.overengineer.bettacraft.tank.TankData;

/**
 * Coarse occupancy of a tank interior for our bettas (PLAN 4.2: "Bettas weichen der Innenraum-Deko aus"). One cell is
 * a quarter of a tank block ({@code scale / 4} interior blocks, at least one); a cell is solid if any interior block in
 * it has a collision shape (plants without collision stay passable). Cells are computed lazily from the interior
 * dimension and cached; block changes invalidate their cell. Interior chunks that are not loaded are requested with a
 * short ticket and count as free until they are there.
 */
public final class InteriorObstacles {
    private static final byte UNKNOWN = 0, FREE = 1, SOLID = 2;

    private static final class Grid {
        final int cell, nx, ny, nz;
        final byte[] cells;
        final Long2LongOpenHashMap ticketTime = new Long2LongOpenHashMap();

        Grid(InteriorRegion r) {
            this(r, Math.max(1, r.scale() / 4));
        }

        Grid(InteriorRegion r, int cell) {
            this.cell = cell;
            nx = (r.sizeX() + cell - 1) / cell;
            ny = (r.sizeY() + cell - 1) / cell;
            nz = (r.sizeZ() + cell - 1) / cell;
            cells = new byte[nx * ny * nz];
        }
    }

    private static final Int2ObjectOpenHashMap<Grid> GRIDS = new Int2ObjectOpenHashMap<>();
    /** M21: the finer grid of the path finding ({@link InteriorPaths}): an eighth of a tank block (two tank pixels). */
    private static final Int2ObjectOpenHashMap<Grid> FINE = new Int2ObjectOpenHashMap<>();

    /** Cell size of the path finding grid in interior blocks. */
    public static int fineCell(InteriorRegion r) {
        return Math.max(1, r.scale() / 8);
    }

    /** M70: interior chunks asked for by the obstacle grid (the bench log). */
    public static volatile int tickets;

    private InteriorObstacles() {}

    static void invalidate(int regionId, int lx, int ly, int lz) {
        invalidate(GRIDS.get(regionId), lx, ly, lz);
        invalidate(FINE.get(regionId), lx, ly, lz);
    }

    private static void invalidate(Grid g, int lx, int ly, int lz) {
        if (g == null) return;
        int cx = lx / g.cell, cy = ly / g.cell, cz = lz / g.cell;
        if (cx >= 0 && cy >= 0 && cz >= 0 && cx < g.nx && cy < g.ny && cz < g.nz) g.cells[(cy * g.nz + cz) * g.nx + cx] = UNKNOWN;
    }

    public static void forget(int regionId) {
        GRIDS.remove(regionId);
        FINE.remove(regionId);
    }

    public static void clearAll() {
        GRIDS.clear();
        FINE.clear();
    }

    /**
     * M21: whether the cell (cx, cy, cz) of the path finding grid ({@link #fineCell}) is solid. Cells outside the interior
     * count as solid, cells in chunks that are not loaded yet as free.
     */
    static boolean fineSolid(ServerLevel interior, InteriorRegion r, int cx, int cy, int cz) {
        Grid g = FINE.get(r.id());
        int cell = fineCell(r);
        if (g == null || g.cell != cell || g.nx != (r.sizeX() + cell - 1) / cell || g.ny != (r.sizeY() + cell - 1) / cell
                || g.nz != (r.sizeZ() + cell - 1) / cell) {
            g = new Grid(r, cell);
            FINE.put(r.id(), g);
        }
        if (cx < 0 || cy < 0 || cz < 0 || cx >= g.nx || cy >= g.ny || cz >= g.nz) return true;
        int i = (cy * g.nz + cz) * g.nx + cx;
        if (g.cells[i] == UNKNOWN) g.cells[i] = compute(interior, r, g, cx, cy, cz);
        return g.cells[i] == SOLID;
    }

    /** Whether a world position inside the tank lies in solid interior decoration. */
    public static boolean blocked(MinecraftServer server, TankData tank, Vec3 world) {
        InteriorRegion r = InteriorRegions.get(server).get(tank.regionId());
        if (r == null || !r.built()) return false;
        ServerLevel interior = InteriorManager.interiorLevel(server);
        if (interior == null) return false;
        Grid g = GRIDS.get(r.id());
        if (g == null || g.cells.length != ((r.sizeY() + g.cell - 1) / g.cell) * ((r.sizeZ() + g.cell - 1) / g.cell) * ((r.sizeX() + g.cell - 1) / g.cell)) {
            g = new Grid(r);
            GRIDS.put(r.id(), g);
        }
        BlockPos min = tank.min();
        int s = r.scale();
        int lx = (int) Math.floor((world.x - min.getX()) * s), ly = (int) Math.floor((world.y - min.getY()) * s),
                lz = (int) Math.floor((world.z - min.getZ()) * s);
        if (lx < 0 || ly < 0 || lz < 0 || lx >= r.sizeX() || ly >= r.sizeY() || lz >= r.sizeZ()) return false;
        int cx = lx / g.cell, cy = ly / g.cell, cz = lz / g.cell;
        int i = (cy * g.nz + cz) * g.nx + cx;
        if (g.cells[i] == UNKNOWN) g.cells[i] = compute(interior, r, g, cx, cy, cz);
        return g.cells[i] == SOLID;
    }

    /**
     * Whether the straight line from {@code a} to {@code b} (world positions in the tank) is free of decoration, sampled every 1/8
     * block. An animal that is in the decoration itself (a plant grew round it, it followed its school in there) may swim out of it:
     * the samples are only checked from where the line has left the decoration it starts in. Before, every line out of it counted as
     * blocked, so the fish never picked a new spot and stayed there for good, and its school gathered on it.
     */
    public static boolean lineFree(MinecraftServer server, TankData tank, Vec3 a, Vec3 b) {
        double len = a.distanceTo(b);
        int steps = Math.max(1, (int) Math.ceil(len * 8));
        boolean leaving = blocked(server, tank, a);
        for (int i = 1; i <= steps; i++) {
            if (blocked(server, tank, a.lerp(b, i / (double) steps))) {
                if (!leaving) return false;
            } else {
                leaving = false;
            }
        }
        return true;
    }

    private static byte compute(ServerLevel interior, InteriorRegion r, Grid g, int cx, int cy, int cz) {
        int x0 = r.originX() + cx * g.cell, y0 = InteriorRegion.BASE_Y + cy * g.cell, z0 = r.originZ() + cz * g.cell;
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
        for (int x = x0; x < x0 + g.cell; x++)
            for (int z = z0; z < z0 + g.cell; z++) {
                LevelChunk chunk = interior.getChunkSource().getChunkNow(x >> 4, z >> 4);
                if (chunk == null) {
                    // M70: from the miniature (the snapshot on disk after a start) instead of loading the chunk: swimming
                    // fish near a player kept every interior chunk of their tank loaded with these tickets
                    int lx = x - r.originX(), lz = z - r.originZ();
                    InteriorSync.View view = InteriorSync.pendingAt(r, lx, lz) ? null : InteriorSync.view(interior.getServer(), r);
                    if (view != null) {
                        InteriorSync.viewReads++;
                        if (solid(view, r, p, lx, y0 - InteriorRegion.BASE_Y, lz, g.cell)) return SOLID;
                        continue;
                    }
                    // M72: a region never encoded gets its miniature in the background (no chunk loaded for it); free until then
                    if (InteriorSync.viewComing(interior.getServer(), r)) return UNKNOWN;
                    long key = ChunkPos.pack(x >> 4, z >> 4);
                    long now = interior.getGameTime();
                    if (now - g.ticketTime.getOrDefault(key, -1000L) > 200) {
                        g.ticketTime.put(key, now);
                        interior.getChunkSource().addTicketWithRadius(org.overengineer.bettacraft.registry.ModTickets.INTERIOR.get(), ChunkPos.unpack(key), 0);
                        tickets++; // M70: the bench log
                    }
                    return UNKNOWN;
                }
                for (int y = y0; y < y0 + g.cell; y++) {
                    BlockState s = chunk.getBlockState(p.set(x, y, z));
                    if (s.isAir() || InteriorManager.isShellBlock(s)) continue;
                    // M13: aquarium plants have no collision (players walk through) but bettas swim around them
                    if (s.getBlock() instanceof org.overengineer.bettacraft.plants.AquaticPlantBlock
                            && s.getValue(org.overengineer.bettacraft.plants.AquaticPlantBlock.PART).obstacle()) return SOLID;
                    if (!s.getCollisionShape(interior, p).isEmpty()) return SOLID;
                }
            }
        return FREE;
    }

    /** M70 tests: whether the interior block {@code lx, ly, lz} counts as solid, from the loaded chunk or from the region's miniature. */
    public static boolean solidForTest(MinecraftServer server, InteriorRegion r, int lx, int ly, int lz, boolean fromMiniature) {
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
        if (fromMiniature) {
            InteriorSync.View view = InteriorSync.view(server, r);
            if (view == null) throw new IllegalStateException("no miniature of region " + r.id());
            return solid(view, r, p, lx, ly, lz, 1);
        }
        ServerLevel interior = InteriorManager.interiorLevel(server);
        BlockState s = interior.getBlockState(p.set(r.originX() + lx, InteriorRegion.BASE_Y + ly, r.originZ() + lz));
        if (s.isAir() || InteriorManager.isShellBlock(s)) return false;
        if (s.getBlock() instanceof org.overengineer.bettacraft.plants.AquaticPlantBlock
                && s.getValue(org.overengineer.bettacraft.plants.AquaticPlantBlock.PART).obstacle()) return true;
        return !s.getCollisionShape(interior, p).isEmpty();
    }

    /** M70: whether the column {@code lx, lz} of a cell holds a solid block in the region's miniature (shapes against an empty world). */
    private static boolean solid(InteriorSync.View view, InteriorRegion r, BlockPos.MutableBlockPos p, int lx, int ly0, int lz, int cell) {
        for (int ly = Math.max(0, ly0); ly < Math.min(r.sizeY(), ly0 + cell); ly++) {
            BlockState s = view.get(lx, ly, lz);
            if (s.isAir() || InteriorManager.isShellBlock(s)) continue;
            if (s.getBlock() instanceof org.overengineer.bettacraft.plants.AquaticPlantBlock
                    && s.getValue(org.overengineer.bettacraft.plants.AquaticPlantBlock.PART).obstacle()) return true;
            if (!s.getCollisionShape(net.minecraft.world.level.EmptyBlockGetter.INSTANCE, p.set(r.originX() + lx, InteriorRegion.BASE_Y + ly, r.originZ() + lz)).isEmpty()) return true;
        }
        return false;
    }
}
