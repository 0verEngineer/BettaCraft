package org.overengineer.bettacraft.aquarist;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.BiConsumer;
import java.util.function.Predicate;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.LevelChunkSection;

/**
 * M84.2 (point 8): the searches of the hired aquarist in the cube of {@link AquaristWork#range()} around his workplace (16 blocks,
 * also up and down; 33 x 33 x 33 blocks). Kept cheap: block entities come from the block entity lists of the chunks; blocks without
 * one (benches, composters, water) are looked for only in the 16 x 16 x 16 sections whose palette may hold them (all other sections
 * are skipped at once), and the last water source found is checked first (one block) and searched again at most every five minutes.
 */
public final class AquaristScan {
    /** Ticks between two full searches for his water while the last one is still there. */
    static final long WATER_AGAIN = 6000;
    private static final Map<UUID, Long> WATER_AT = new ConcurrentHashMap<>(), WATER_TIME = new ConcurrentHashMap<>();
    /** Nanoseconds of the last searches (the GameTest measures them). */
    public static volatile long lastNanos;

    private AquaristScan() {}

    /** Whether {@code p} lies in the cube of radius {@code r} around {@code c}. */
    public static boolean within(BlockPos c, BlockPos p, int r) {
        return Math.abs(p.getX() - c.getX()) <= r && Math.abs(p.getY() - c.getY()) <= r && Math.abs(p.getZ() - c.getZ()) <= r;
    }

    /** The block entities of a kind in the cube, nearest first. */
    public static <T> List<T> blockEntities(ServerLevel level, BlockPos c, int r, Class<T> kind) {
        List<T> out = new ArrayList<>();
        for (int cx = (c.getX() - r) >> 4; cx <= (c.getX() + r) >> 4; cx++) {
            for (int cz = (c.getZ() - r) >> 4; cz <= (c.getZ() + r) >> 4; cz++) {
                if (!level.hasChunk(cx, cz)) continue;
                for (BlockEntity be : level.getChunk(cx, cz).getBlockEntities().values()) {
                    if (kind.isInstance(be) && !be.isRemoved() && within(c, be.getBlockPos(), r)) out.add(kind.cast(be));
                }
            }
        }
        out.sort(java.util.Comparator.comparingDouble(b -> ((BlockEntity) b).getBlockPos().distSqr(c)));
        return out;
    }

    /**
     * Every block of the cube whose state passes {@code test}, nearest sections first; sections whose palette has no such state are
     * skipped. {@code found} gets each position (mutable: copy it) and state.
     */
    public static void blocks(ServerLevel level, BlockPos c, int r, Predicate<BlockState> test, BiConsumer<BlockPos, BlockState> found) {
        long t0 = System.nanoTime();
        int minSy = level.getSectionIndex(Math.max(level.getMinBuildHeight(), c.getY() - r)), maxSy = level.getSectionIndex(Math.min(level.getMaxBuildHeight() - 1, c.getY() + r));
        BlockPos.MutableBlockPos m = new BlockPos.MutableBlockPos();
        for (int cx = (c.getX() - r) >> 4; cx <= (c.getX() + r) >> 4; cx++) {
            for (int cz = (c.getZ() - r) >> 4; cz <= (c.getZ() + r) >> 4; cz++) {
                if (!level.hasChunk(cx, cz)) continue;
                LevelChunk chunk = level.getChunk(cx, cz);
                LevelChunkSection[] sections = chunk.getSections();
                for (int si = Math.max(0, minSy); si <= Math.min(sections.length - 1, maxSy); si++) {
                    LevelChunkSection s = sections[si];
                    if (s == null || s.hasOnlyAir() || !s.maybeHas(test)) continue;
                    int baseY = level.getSectionYFromSectionIndex(si) << 4;
                    for (int y = 0; y < 16; y++) {
                        int wy = baseY + y;
                        if (Math.abs(wy - c.getY()) > r) continue;
                        for (int z = 0; z < 16; z++) {
                            int wz = (cz << 4) + z;
                            if (Math.abs(wz - c.getZ()) > r) continue;
                            for (int x = 0; x < 16; x++) {
                                int wx = (cx << 4) + x;
                                if (Math.abs(wx - c.getX()) > r) continue;
                                BlockState st = s.getBlockState(x, y, z);
                                if (test.test(st)) found.accept(m.set(wx, wy, wz), st);
                            }
                        }
                    }
                }
            }
        }
        lastNanos = System.nanoTime() - t0;
    }

    /** The endless water source nearest to {@code c} within {@code r} (remembered per aquarist); null: none. */
    @Nullable
    public static BlockPos water(ServerLevel level, AquaristEntity npc, BlockPos c, int r) {
        Long at = WATER_AT.get(npc.getUUID()), when = WATER_TIME.get(npc.getUUID());
        long now = level.getGameTime();
        if (at != null && when != null && now - when < WATER_AGAIN && now >= when) {
            BlockPos p = BlockPos.of(at);
            if (within(c, p, r) && level.isLoaded(p) && AquaristWork.isWaterSource(level.getBlockState(p)) && AquaristWork.endlessWater(level, p)) return p;
        }
        BlockPos best = endlessNear(level, c, r);
        if (best != null) {
            WATER_AT.put(npc.getUUID(), best.asLong());
            WATER_TIME.put(npc.getUUID(), now);
        } else {
            WATER_AT.remove(npc.getUUID());
            WATER_TIME.remove(npc.getUUID());
        }
        return best;
    }

    /** The endless water source nearest to {@code c} within {@code r} (no memory). */
    @Nullable
    public static BlockPos endlessNear(ServerLevel level, BlockPos c, int r) {
        BlockPos[] best = {null};
        double[] bd = {Double.MAX_VALUE};
        blocks(level, c, r, s -> s.getFluidState().isSource() && s.getFluidState().is(net.minecraft.tags.FluidTags.WATER), (p, s) -> {
            double d = p.distSqr(c);
            if (d >= bd[0] || !AquaristWork.isWaterSource(s) || !AquaristWork.endlessWater(level, p)) return;
            bd[0] = d;
            best[0] = p.immutable();
        });
        return best[0];
    }

    /** A water source within {@code r} that is not endless (for the complaint that he does not use it up); null: none. */
    @Nullable
    public static BlockPos singleWater(ServerLevel level, BlockPos c, int r) {
        BlockPos[] best = {null};
        double[] bd = {Double.MAX_VALUE};
        blocks(level, c, r, s -> s.getFluidState().isSource() && s.getFluidState().is(net.minecraft.tags.FluidTags.WATER), (p, s) -> {
            double d = p.distSqr(c);
            if (d >= bd[0] || !AquaristWork.isWaterSource(s)) return;
            bd[0] = d;
            best[0] = p.immutable();
        });
        return best[0];
    }

    /** Forgets the water of an aquarist (he moved his workplace, he left). */
    public static void forget(UUID npc) {
        WATER_AT.remove(npc);
        WATER_TIME.remove(npc);
    }
}
