package org.overengineer.bettacraft.plants;

import it.unimi.dsi.fastutil.longs.Long2LongOpenHashMap;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.longs.LongArrayList;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import java.util.ArrayList;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;

/**
 * M80.1: the ribbon plants (Vallisneria) of an interior as the miniature draws them: per plant, along the ribbons its shape grew
 * ({@link PlantShapes.Shape#ribbons}), only the blocks that are there. Before, the miniature took every connected Vallisneria block
 * from each root (a dense wall of runners is one connected piece) and found new ribbons in it: in a wall every root drew most of the
 * wall again (the user's tank: about 17 ribbons on every block). Blocks no plant's ribbons hold (a plant gone, its blocks left) belong
 * to the nearest plant and are drawn once, by it; no block is lost.
 * <p>
 * Plain data and pure functions (unit tested; the server sends the plants with {@link #encode}, the client meshes them).
 * Coordinates are interior-local (0, 0, 0 = the first block above the floor at the min corner).
 */
public final class RibbonPlants {
    private RibbonPlants() {}

    /** How far (blocks, horizontally) from its root a plant takes the blocks no ribbon holds (the miniature's plant reach). */
    public static final int REACH = 10;

    /** One grown ribbon plant: root, species, the seed and generator version of its shape, its stage and its headroom. */
    public record Plant(int x, int y, int z, PlantSpecies species, long seed, int stage, int headroom, int version) {
        public long rootKey() {
            return BlockPos.asLong(x, y, z);
        }
    }

    /** The species drawn as ribbons in the miniature (Vallisneria). */
    public static boolean ribbonSpecies(PlantSpecies s) {
        return s.form() == PlantSpecies.Form.RIBBON && !s.land();
    }

    /** The interior's blocks as the layout needs them. */
    public interface Blocks {
        /** The species of the plant block at (x, y, z) (null: none); {@code root}: only a root block. */
        @Nullable
        PlantSpecies plantAt(int x, int y, int z, boolean root);
    }

    // ------------------------------------------------------------------ the plants of a region (server)

    /** The grown ribbon plants standing upright in a region (with the sizes the shapes were made for). */
    public static List<Plant> of(org.overengineer.bettacraft.tank.interior.InteriorRegion r) {
        List<Plant> out = new ArrayList<>();
        for (InteriorPlant p : r.plants().all()) {
            if (!ribbonSpecies(p.species) || p.stage <= 0 || p.face != Direction.UP) continue;
            int headroom = Math.max(2, p.room == 0 ? r.sizeY() - p.y : p.room);
            out.add(new Plant(p.x, p.y, p.z, p.species, p.seed, p.stage, headroom, p.shapeVersion));
        }
        return out;
    }

    /** Per plant x, y, z, species ordinal, stage, headroom, version (the seeds apart). */
    public static int[] encode(List<Plant> plants) {
        int[] out = new int[plants.size() * 7];
        for (int i = 0; i < plants.size(); i++) {
            Plant p = plants.get(i);
            int o = i * 7;
            out[o] = p.x;
            out[o + 1] = p.y;
            out[o + 2] = p.z;
            out[o + 3] = p.species.ordinal();
            out[o + 4] = p.stage;
            out[o + 5] = p.headroom;
            out[o + 6] = p.version;
        }
        return out;
    }

    public static long[] seeds(List<Plant> plants) {
        long[] out = new long[plants.size()];
        for (int i = 0; i < out.length; i++) out[i] = plants.get(i).seed;
        return out;
    }

    /** The plants of {@link #encode} and {@link #seeds}; malformed entries are left out. */
    public static List<Plant> decode(int[] data, long[] seeds) {
        List<Plant> out = new ArrayList<>();
        PlantSpecies[] all = PlantSpecies.values();
        int n = Math.min(data.length / 7, seeds.length);
        for (int i = 0; i < n; i++) {
            int o = i * 7;
            int sp = data[o + 3];
            if (sp < 0 || sp >= all.length || !ribbonSpecies(all[sp]) || data[o + 4] <= 0 || data[o + 5] < 2) continue;
            out.add(new Plant(data[o], data[o + 1], data[o + 2], all[sp], seeds[i], data[o + 4], data[o + 5], data[o + 6]));
        }
        return out;
    }

    // ------------------------------------------------------------------ the layout (client mesh build, tests)

    /**
     * Who draws which ribbon block: per plant root its ribbons (runs of blocks that are there, each from its base towards its tip,
     * interior keys), every block a ribbon holds, and the blocks no ribbon holds with the root of the plant that draws them.
     */
    public static final class Layout {
        public final Long2ObjectOpenHashMap<List<LongArrayList>> runs = new Long2ObjectOpenHashMap<>();
        public final LongOpenHashSet held = new LongOpenHashSet();
        public final Long2LongOpenHashMap leftovers = new Long2LongOpenHashMap();
        /** The plants whose root block is there (only they are drawn). */
        public final List<Plant> plants = new ArrayList<>();

        /** The plant at {@code rootKey}, or null. */
        @Nullable
        public Plant plant(long rootKey) {
            for (Plant p : plants) if (p.rootKey() == rootKey) return p;
            return null;
        }
    }

    /**
     * The layout of {@code plants} in an interior of {@code scale} and {@code sizeX} x {@code sizeY} x {@code sizeZ} interior blocks.
     * Only plants whose root block is there count.
     */
    public static Layout layout(List<Plant> plants, int scale, int sizeX, int sizeY, int sizeZ, Blocks blocks) {
        Layout l = new Layout();
        if (plants.isEmpty()) return l;
        int minX = Integer.MAX_VALUE, minZ = Integer.MAX_VALUE, maxX = Integer.MIN_VALUE, maxZ = Integer.MIN_VALUE, minY = Integer.MAX_VALUE;
        java.util.EnumSet<PlantSpecies> species = java.util.EnumSet.noneOf(PlantSpecies.class);
        for (Plant p : plants) {
            if (blocks.plantAt(p.x, p.y, p.z, true) != p.species) continue;
            l.plants.add(p);
            species.add(p.species);
            List<LongArrayList> runs = new ArrayList<>();
            PlantShapes.Shape shape = PlantShapes.of(p.species, p.seed, scale, p.headroom, p.version);
            for (int[] path : shape.ribbons()) {
                LongArrayList run = new LongArrayList();
                for (int i = 0; i < path.length; i += 4) {
                    int x = p.x + path[i], y = p.y + path[i + 1], z = p.z + path[i + 2];
                    boolean there = path[i + 3] <= p.stage && path[i + 1] >= 0 && (i == 0 && path[i] == 0 && path[i + 1] == 0 && path[i + 2] == 0
                            || blocks.plantAt(x, y, z, false) == p.species);
                    if (there) {
                        run.add(BlockPos.asLong(x, y, z));
                    } else if (!run.isEmpty()) {
                        runs.add(run);
                        run = new LongArrayList();
                    }
                }
                if (!run.isEmpty()) runs.add(run);
            }
            for (LongArrayList run : runs) l.held.addAll(run);
            l.runs.put(p.rootKey(), runs);
            // the box to look for blocks no ribbon holds in: the reach around the root and the whole shape (its runs along the
            // surface may go further)
            minX = Math.min(minX, p.x - REACH);
            maxX = Math.max(maxX, p.x + REACH);
            minZ = Math.min(minZ, p.z - REACH);
            maxZ = Math.max(maxZ, p.z + REACH);
            minY = Math.min(minY, p.y - 4);
            for (int[] path : shape.ribbons()) {
                for (int i = 0; i < path.length; i += 4) {
                    minX = Math.min(minX, p.x + path[i] - 1);
                    maxX = Math.max(maxX, p.x + path[i] + 1);
                    minZ = Math.min(minZ, p.z + path[i + 2] - 1);
                    maxZ = Math.max(maxZ, p.z + path[i + 2] + 1);
                }
            }
        }
        if (l.plants.isEmpty()) return l;
        // the blocks no ribbon holds, within the reach and the shapes of the plants: each to the nearest plant of its species
        for (int x = Math.max(0, minX); x <= Math.min(sizeX - 1, maxX); x++)
            for (int z = Math.max(0, minZ); z <= Math.min(sizeZ - 1, maxZ); z++)
                for (int y = Math.max(0, minY); y < sizeY; y++) {
                    PlantSpecies s = blocks.plantAt(x, y, z, false);
                    if (s == null || !species.contains(s)) continue;
                    long k = BlockPos.asLong(x, y, z);
                    if (l.held.contains(k)) continue;
                    long best = Long.MIN_VALUE;
                    long bestD = Long.MAX_VALUE;
                    for (Plant p : l.plants) {
                        if (p.species != s) continue;
                        long dx = x - p.x, dy = y - p.y, dz = z - p.z, d = dx * dx + dy * dy + dz * dz;
                        if (d < bestD || d == bestD && p.rootKey() < best) {
                            bestD = d;
                            best = p.rootKey();
                        }
                    }
                    if (best != Long.MIN_VALUE) l.leftovers.put(k, best);
                }
        return l;
    }
}
