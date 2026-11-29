package org.overengineer.bettacraft.pond;

import it.unimi.dsi.fastutil.longs.Long2IntOpenHashMap;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.longs.LongArrayFIFOQueue;
import it.unimi.dsi.fastutil.longs.LongArrayList;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.Predicate;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.material.FluidState;
import org.overengineer.bettacraft.registry.ModTags;

/**
 * M71: the flood fill of a pond pump. From the water next to the pump it walks over every joined water block (source and
 * flowing water, waterlogged blocks) and the ice on it (a frozen surface); it stops when it reaches water in a biome of
 * {@code #bettacraft:open_waters} (status {@link PondStatus#OPEN}), more than {@code max} blocks ({@link PondStatus#TOO_BIG}) or
 * an unloaded chunk ({@link PondStatus#UNLOADED}). On the way it collects the surface (the top block of each column, the
 * sky-exposed part by the motion-blocking heightmap), the depth, the plants in and next to the water
 * ({@code #bettacraft:pond_plants} and the water plants of Minecraft), the blocks of the bottom and the other pond pumps at the
 * same water (the lowest position controls the pond, the others are {@link PondStatus#SECONDARY}).
 */
public final class PondScan {
    private PondScan() {}

    /** What the scan found. Positions are {@link BlockPos#asLong} values. */
    public record Result(PondStatus status, LongOpenHashSet blocks, long[] surface, long[] skySurface, int iceBlocks, int depth,
                         @Nullable BlockPos min, @Nullable BlockPos max, LongOpenHashSet plants, Map<String, Integer> substrate,
                         @Nullable BlockPos primary, long nanos) {
        public int waterBlocks() {
            return blocks.size();
        }

        static Result of(PondStatus status, long nanos) {
            return new Result(status, new LongOpenHashSet(), new long[0], new long[0], 0, 0, null, null, new LongOpenHashSet(), Map.of(), null, nanos);
        }
    }

    /** Water of any kind (source, flowing, waterlogged; our sea and RO water too). */
    public static boolean isWater(FluidState f) {
        return !f.isEmpty() && (f.is(FluidTags.WATER) || org.overengineer.bettacraft.registry.ModFluids.isWater(f.getType()));
    }

    /** Ice that a pond surface turns into in the cold (not packed or blue ice: those are building blocks). */
    public static boolean isIce(BlockState s) {
        return s.is(Blocks.ICE) || s.is(Blocks.FROSTED_ICE);
    }

    /** A plant of the pond: the tag, and the water plants of Minecraft. */
    public static boolean isPlant(BlockState s) {
        return s.is(ModTags.POND_PLANTS) || s.is(Blocks.SEAGRASS) || s.is(Blocks.TALL_SEAGRASS) || s.is(Blocks.KELP) || s.is(Blocks.KELP_PLANT)
                || s.is(Blocks.LILY_PAD) || s.is(Blocks.SEA_PICKLE);
    }

    private static boolean pondBlock(BlockState s) {
        return isWater(s.getFluidState()) || isIce(s);
    }

    /**
     * Scans the water at the pump at {@code pump}. {@code openTest}: a test seam for "this block is open water" (null: the
     * biome tag).
     */
    public static Result scan(Level level, BlockPos pump, int max, @Nullable Predicate<BlockPos> openTest) {
        long t0 = System.nanoTime();
        LongOpenHashSet seen = new LongOpenHashSet();
        LongArrayFIFOQueue queue = new LongArrayFIFOQueue();
        BlockPos.MutableBlockPos q = new BlockPos.MutableBlockPos();
        for (Direction d : Direction.values()) {
            q.setWithOffset(pump, d);
            if (!level.isLoaded(q)) return Result.of(PondStatus.UNLOADED, System.nanoTime() - t0);
            if (pondBlock(level.getBlockState(q)) && seen.add(q.asLong())) queue.enqueue(q.asLong());
        }
        if (seen.isEmpty()) return Result.of(PondStatus.NO_WATER, System.nanoTime() - t0);
        Long2ObjectOpenHashMap<Boolean> openQuart = new Long2ObjectOpenHashMap<>();
        LongOpenHashSet plants = new LongOpenHashSet();
        BlockPos primary = null;
        while (!queue.isEmpty()) {
            long l = queue.dequeueLong();
            BlockPos p = BlockPos.of(l);
            if (open(level, p, openQuart, openTest)) return Result.of(PondStatus.OPEN, System.nanoTime() - t0);
            if (isPlant(level.getBlockState(p))) plants.add(l);
            for (Direction d : Direction.values()) {
                q.setWithOffset(p, d);
                long k = q.asLong();
                if (seen.contains(k)) continue;
                if (!level.isLoaded(q)) return Result.of(PondStatus.UNLOADED, System.nanoTime() - t0);
                BlockState s = level.getBlockState(q);
                if (pondBlock(s)) {
                    seen.add(k);
                    if (seen.size() > max) return Result.of(PondStatus.TOO_BIG, System.nanoTime() - t0);
                    queue.enqueue(k);
                } else if (s.getBlock() instanceof PondPumpBlock) {
                    if (!q.equals(pump) && (primary == null || compare(q, primary) < 0)) primary = q.immutable();
                } else if (isPlant(s)) {
                    plants.add(k); // on the bank or floating on the surface (lily pads)
                }
            }
        }
        if (primary != null && compare(primary, pump) < 0) {
            Result r = Result.of(PondStatus.SECONDARY, System.nanoTime() - t0);
            return new Result(r.status(), r.blocks(), r.surface(), r.skySurface(), 0, 0, null, null, r.plants(), r.substrate(), primary, r.nanos());
        }
        return measure(level, seen, plants, t0);
    }

    /** Surface, sky, depth, bounds and bottom of a pond that was found. */
    private static Result measure(Level level, LongOpenHashSet blocks, LongOpenHashSet plants, long t0) {
        LongArrayList surface = new LongArrayList(), sky = new LongArrayList();
        Long2IntOpenHashMap columns = new Long2IntOpenHashMap();
        Map<String, Integer> substrate = new LinkedHashMap<>();
        int ice = 0;
        int minX = Integer.MAX_VALUE, minY = Integer.MAX_VALUE, minZ = Integer.MAX_VALUE, maxX = Integer.MIN_VALUE, maxY = Integer.MIN_VALUE, maxZ = Integer.MIN_VALUE;
        BlockPos.MutableBlockPos q = new BlockPos.MutableBlockPos();
        for (long l : blocks) {
            int x = BlockPos.getX(l), y = BlockPos.getY(l), z = BlockPos.getZ(l);
            minX = Math.min(minX, x);
            minY = Math.min(minY, y);
            minZ = Math.min(minZ, z);
            maxX = Math.max(maxX, x);
            maxY = Math.max(maxY, y);
            maxZ = Math.max(maxZ, z);
            columns.addTo(BlockPos.asLong(x, 0, z), 1);
            q.set(x, y, z);
            if (isIce(level.getBlockState(q))) ice++;
            if (!blocks.contains(BlockPos.asLong(x, y + 1, z))) {
                surface.add(l);
                int top = level.getHeight(Heightmap.Types.MOTION_BLOCKING, x, z);
                if (top <= y + 1 || openAbove(level, x, y, z, top)) sky.add(l);
            }
            if (!blocks.contains(BlockPos.asLong(x, y - 1, z))) {
                q.set(x, y - 1, z);
                BlockState below = level.getBlockState(q);
                if (!below.isAir()) substrate.merge(BuiltInRegistries.BLOCK.getKey(below.getBlock()).toString(), 1, Integer::sum);
            }
        }
        int depth = 0;
        for (int n : columns.values()) depth = Math.max(depth, n);
        return new Result(PondStatus.POND, blocks, surface.toLongArray(), sky.toLongArray(), ice, depth, new BlockPos(minX, minY, minZ),
                new BlockPos(maxX, maxY, maxZ), plants, substrate, null, System.nanoTime() - t0);
    }

    /**
     * Whether nothing but air and invisible blocks (barriers, structure voids, light blocks) is above the surface block up to the
     * heightmap's top (the heightmap counts barriers; a GameTest area has a ceiling of them).
     */
    private static boolean openAbove(Level level, int x, int y, int z, int top) {
        if (top - y > 48) return false;
        BlockPos.MutableBlockPos q = new BlockPos.MutableBlockPos();
        for (int yy = y + 1; yy < top; yy++) {
            BlockState s = level.getBlockState(q.set(x, yy, z));
            if (s.isAir() || s.is(Blocks.BARRIER) || s.is(Blocks.STRUCTURE_VOID) || s.is(Blocks.LIGHT)) continue;
            if ((s.isSolid() && !s.is(Blocks.COBWEB) && !s.is(Blocks.BAMBOO_SAPLING)) || !s.getFluidState().isEmpty()) return false;
        }
        return true;
    }

    private static boolean open(Level level, BlockPos p, Long2ObjectOpenHashMap<Boolean> cache, @Nullable Predicate<BlockPos> openTest) {
        if (openTest != null) return openTest.test(p);
        long quart = BlockPos.asLong(p.getX() >> 2, p.getY() >> 2, p.getZ() >> 2);
        Boolean b = cache.get(quart);
        if (b == null) {
            b = level.getBiome(p).is(ModTags.OPEN_WATERS);
            cache.put(quart, b);
        }
        return b;
    }

    /** The order of the pumps at one water: the lowest y, then x, then z controls. */
    static int compare(BlockPos a, BlockPos b) {
        if (a.getY() != b.getY()) return Integer.compare(a.getY(), b.getY());
        if (a.getX() != b.getX()) return Integer.compare(a.getX(), b.getX());
        return Integer.compare(a.getZ(), b.getZ());
    }
}
