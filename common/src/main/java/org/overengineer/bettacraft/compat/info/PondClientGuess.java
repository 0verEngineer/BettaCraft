package org.overengineer.bettacraft.compat.info;

import it.unimi.dsi.fastutil.longs.LongArrayFIFOQueue;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import org.overengineer.bettacraft.pond.PondPumpBlock;

/**
 * M71 part D: the client's guess whether a plant stands in a working pond, for the overlays without server data for blocks
 * without a block entity (WTHIT): the water joined to the plant (at most a little more than the largest pond) touches a pond
 * pump that runs a pond (its {@link PondPumpBlock#ACTIVE} state, synced with the block). Cached a second per position.
 */
public final class PondClientGuess {
    private static final int LIMIT = 1100;
    private static long cachedPos = Long.MIN_VALUE, cachedAt;
    private static boolean cached;

    private PondClientGuess() {}

    public static boolean inPond(Level level, BlockPos plant) {
        long now = level.getGameTime();
        if (plant.asLong() == cachedPos && now - cachedAt < 20 && now >= cachedAt) return cached;
        cachedPos = plant.asLong();
        cachedAt = now;
        cached = search(level, plant);
        return cached;
    }

    private static boolean search(Level level, BlockPos plant) {
        LongArrayFIFOQueue queue = new LongArrayFIFOQueue();
        LongOpenHashSet seen = new LongOpenHashSet();
        BlockPos.MutableBlockPos q = new BlockPos.MutableBlockPos();
        // the plant's own block (waterlogged), the water under a floating one and next to one on the bank
        for (BlockPos start : new BlockPos[]{plant, plant.below(), plant.north(), plant.south(), plant.east(), plant.west(),
                plant.below().north(), plant.below().south(), plant.below().east(), plant.below().west()}) {
            if (water(level, start) && seen.add(start.asLong())) queue.enqueue(start.asLong());
        }
        while (!queue.isEmpty()) {
            if (seen.size() > LIMIT) return false;
            long l = queue.dequeueLong();
            BlockPos p = BlockPos.of(l);
            for (Direction d : Direction.values()) {
                q.setWithOffset(p, d);
                if (!level.isLoaded(q)) continue;
                BlockState s = level.getBlockState(q);
                if (s.getBlock() instanceof PondPumpBlock && s.getValue(PondPumpBlock.ACTIVE)) return true;
                if (water(level, q) && seen.add(q.asLong())) queue.enqueue(q.asLong());
            }
        }
        return false;
    }

    private static boolean water(Level level, BlockPos p) {
        return level.isLoaded(p) && level.getFluidState(p).is(net.minecraft.tags.FluidTags.WATER);
    }
}
