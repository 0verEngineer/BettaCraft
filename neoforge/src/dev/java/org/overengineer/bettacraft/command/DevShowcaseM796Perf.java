package org.overengineer.bettacraft.command;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.state.BlockState;
import org.overengineer.bettacraft.tank.TankBlockEntity;
import org.overengineer.bettacraft.tank.interior.InteriorManager;
import org.overengineer.bettacraft.tank.interior.InteriorRegion;
import org.overengineer.bettacraft.tank.interior.Substrate;

/**
 * M79.6 in the showcase: after the cabinet group of the row "Lichtfarben" a tank of 6 x 4 x 4 (M79.7; was 6 x 2 x 3) laid out like a landscape: a
 * mixed substrate in patches (sand, gravel, coarse and rooted dirt, red sand, clay, moss), substrate hills, trees of five
 * woods, boulders, an arch and decoration (walls, fences, stairs, slabs, lanterns, pots, chains, candles). The miniature of
 * such a tank was slow (every leaf swayed on the CPU); the same layout fills the bench tanks of {@code DevClientSmokeM796Perf}.
 */
public final class DevShowcaseM796Perf {
    private DevShowcaseM796Perf() {}

    /** Builds the tank with its min corner at {@code at}; returns that corner. */
    static BlockPos build(ServerLevel level, BlockPos at) {
        // M79.7: 6 x 4 x 4 of clear glass (the README picture shows the landscape, not the glass) like the bench row of DevClientSmokeM796Perf (seed 79612 of that row: the trees spread
        // around the arch); the README / gallery picture readme_landscape
        TankBlockEntity c = DevShowcase.tank(level, DevShowcase.cuboid(at, 6, 4, 4), at, 0F, true,
                net.minecraft.resources.ResourceLocation.withDefaultNamespace("glass"), org.overengineer.bettacraft.tank.TankStyle.CLEAN);
        InteriorRegion r = InteriorManager.ensureRegion(level, c);
        decorate(InteriorManager.interiorLevel(level.getServer()), r, RandomSource.create(79612), true);
        // no animals: no filter (its hose would run through the picture), two white lights on top
        if (level.getBlockEntity(at.below()) instanceof org.overengineer.bettacraft.equipment.CabinetBlockEntity cab) {
            cab.items().setStackInSlot(org.overengineer.bettacraft.equipment.CabinetBlockEntity.FILTER_SLOT, net.minecraft.world.item.ItemStack.EMPTY);
            cab.setChanged();
        }
        DevShowcase.light(level, at, 6, 4, 1, net.minecraft.world.item.DyeColor.WHITE);
        DevShowcase.light(level, at, 6, 4, 2, net.minecraft.world.item.DyeColor.WHITE);
        // a light backdrop right behind the glass (the row's dark wall made the landscape grey through the water)
        for (int x = -2; x < 8; x++)
            for (int y = -1; y <= 5; y++) level.setBlockAndUpdate(at.offset(x, y, 4), Blocks.SMOOTH_QUARTZ.defaultBlockState());
        DevShowcase.name(level, at, "Landschaft mit Bäumen");
        return at;
    }

    private static final BlockState[] SUBSTRATES = {
            Blocks.SAND.defaultBlockState(), Blocks.GRAVEL.defaultBlockState(), Blocks.COARSE_DIRT.defaultBlockState(), Blocks.DIRT.defaultBlockState(),
            Blocks.RED_SAND.defaultBlockState(), Blocks.CLAY.defaultBlockState(), Blocks.MOSS_BLOCK.defaultBlockState(), Blocks.ROOTED_DIRT.defaultBlockState(),
    };

    /** A patchy value from cell hashes (smooth patches of {@code size} blocks). */
    private static int patch(int x, int z, int size, long seed) {
        long h = (Math.floorDiv(x, size) * 73856093L) ^ (Math.floorDiv(z, size) * 19349663L) ^ seed;
        h = h * 0x9E3779B97F4A7C15L;
        return (int) ((h >>> 33) & 0x7FFFFFFF);
    }

    /**
     * Fills a region: a mixed substrate on the whole floor, substrate hills ({@code dense}: also trees, boulders, an arch, walls,
     * fences and lanterns). Returns the interior blocks placed above the floor.
     */
    public static int decorate(ServerLevel in, InteriorRegion r, RandomSource rand, boolean dense) {
        int sx = r.sizeX(), sy = r.sizeY(), sz = r.sizeZ();
        long seed = rand.nextLong();
        int blocks = 0;
        for (int x = 0; x < sx; x++)
            for (int z = 0; z < sz; z++) {
                // patches of 6..12 blocks with a ragged border
                int jx = x + (patch(x, z, 3, seed + 1) % 5) - 2, jz = z + (patch(x, z, 3, seed + 2) % 5) - 2;
                BlockState s = SUBSTRATES[patch(jx, jz, 9, seed) % SUBSTRATES.length];
                BlockPos fp = new BlockPos(r.originX() + x, InteriorRegion.FLOOR_Y, r.originZ() + z);
                if (!Substrate.isFloor(in.getBlockState(fp))) continue; // a free shape's wall
                Substrate.set(in, fp, s, false);
                if (!dense) continue;
                // hills: up to 5 blocks of the same substrate
                double hv = Math.sin(x * 0.07 + seed % 7) * Math.cos(z * 0.05 + seed % 5) + Math.sin((x + z) * 0.11) * 0.4;
                int h = (int) Math.max(0, Math.min(5, hv * 4));
                for (int y = 0; y < h; y++) {
                    in.setBlock(r.toWorld(x, y, z), s, 2);
                    blocks++;
                }
            }
        if (!dense) return blocks;
        int area = sx * sz;
        // trees
        BlockState[][] woods = {
                {Blocks.OAK_LOG.defaultBlockState(), Blocks.OAK_LEAVES.defaultBlockState()},
                {Blocks.SPRUCE_LOG.defaultBlockState(), Blocks.SPRUCE_LEAVES.defaultBlockState()},
                {Blocks.BIRCH_LOG.defaultBlockState(), Blocks.BIRCH_LEAVES.defaultBlockState()},
                {Blocks.JUNGLE_LOG.defaultBlockState(), Blocks.JUNGLE_LEAVES.defaultBlockState()},
                {Blocks.MANGROVE_ROOTS.defaultBlockState(), Blocks.AZALEA_LEAVES.defaultBlockState()},
        };
        int trees = Math.max(2, area / 1300);
        for (int t = 0; t < trees; t++) {
            int x = 6 + rand.nextInt(Math.max(1, sx - 12)), z = 6 + rand.nextInt(Math.max(1, sz - 12));
            BlockState[] w = woods[rand.nextInt(woods.length)];
            int height = Math.min(sy - 8, 12 + rand.nextInt(14));
            int radius = 3 + rand.nextInt(3);
            for (int y = 0; y < height; y++) {
                in.setBlock(r.toWorld(x, y, z), w[0], 2);
                if (y < 3) { // flared roots
                    for (Direction d : Direction.Plane.HORIZONTAL) if (rand.nextInt(3) == 0) in.setBlock(r.toWorld(x + d.getStepX(), y, z + d.getStepZ()), w[0], 2);
                }
                blocks++;
            }
            BlockState leaves = w[1].hasProperty(LeavesBlock.PERSISTENT) ? w[1].setValue(LeavesBlock.PERSISTENT, true) : w[1];
            int cy = height - 1;
            for (int dx = -radius; dx <= radius; dx++)
                for (int dy = -radius; dy <= radius; dy++)
                    for (int dz = -radius; dz <= radius; dz++) {
                        if (dx * dx + dy * dy * 2 + dz * dz > radius * radius + rand.nextInt(3)) continue;
                        int lx = x + dx, ly = cy + dy, lz = z + dz;
                        if (lx < 0 || lz < 0 || lx >= sx || lz >= sz || ly < 0 || ly >= sy) continue;
                        if (dx == 0 && dz == 0 && dy <= 0) continue;
                        in.setBlock(r.toWorld(lx, ly, lz), leaves, 2);
                        blocks++;
                    }
        }
        // boulders
        BlockState[] stones = {Blocks.ANDESITE.defaultBlockState(), Blocks.MOSSY_COBBLESTONE.defaultBlockState(), Blocks.STONE.defaultBlockState(),
                Blocks.TUFF.defaultBlockState(), Blocks.DEEPSLATE.defaultBlockState(), Blocks.CALCITE.defaultBlockState()};
        int boulders = Math.max(3, area / 1200);
        for (int b = 0; b < boulders; b++) {
            int x = 4 + rand.nextInt(Math.max(1, sx - 8)), z = 4 + rand.nextInt(Math.max(1, sz - 8));
            int rad = 2 + rand.nextInt(3);
            for (int dx = -rad; dx <= rad; dx++)
                for (int dy = 0; dy <= rad; dy++)
                    for (int dz = -rad; dz <= rad; dz++) {
                        if (dx * dx + dy * dy * 2 + dz * dz > rad * rad) continue;
                        int lx = x + dx, lz = z + dz;
                        if (lx < 0 || lz < 0 || lx >= sx || lz >= sz || dy >= sy) continue;
                        in.setBlock(r.toWorld(lx, dy, lz), stones[Math.floorMod(b + dx + dz, stones.length)], 2);
                        blocks++;
                    }
        }
        // decoration: walls, fences, stairs, slabs, lanterns, flower pots, chains, candles
        BlockState[] deco = {Blocks.COBBLESTONE_WALL.defaultBlockState(), Blocks.OAK_FENCE.defaultBlockState(), Blocks.STONE_BRICK_STAIRS.defaultBlockState(),
                Blocks.MOSSY_STONE_BRICK_SLAB.defaultBlockState(), Blocks.LANTERN.defaultBlockState(), Blocks.FLOWER_POT.defaultBlockState(),
                Blocks.POTTED_FERN.defaultBlockState(), Blocks.CHAIN.defaultBlockState(), Blocks.CANDLE.defaultBlockState(), Blocks.BRICK_WALL.defaultBlockState(),
                Blocks.SPRUCE_FENCE.defaultBlockState(), Blocks.POLISHED_ANDESITE_STAIRS.defaultBlockState(), Blocks.BAMBOO_MOSAIC.defaultBlockState()};
        int pieces = Math.max(20, area / 40);
        for (int d = 0; d < pieces; d++) {
            int x = 1 + rand.nextInt(Math.max(1, sx - 2)), z = 1 + rand.nextInt(Math.max(1, sz - 2));
            BlockState s = deco[rand.nextInt(deco.length)];
            int h = 1 + rand.nextInt(4);
            int y0 = 0;
            while (y0 < sy - 1 && !in.getBlockState(r.toWorld(x, y0, z)).isAir() && !in.getBlockState(r.toWorld(x, y0, z)).is(Blocks.WATER)) y0++;
            for (int y = y0; y < Math.min(sy, y0 + h); y++) {
                in.setBlock(r.toWorld(x, y, z), s, 2);
                blocks++;
            }
        }
        // an arch of stone bricks across the middle
        int ax = sx / 2, az = sz / 3, span = Math.max(6, sx / 4), ah = Math.min(sy - 4, span);
        for (int i = -span; i <= span; i++)
            for (int t = 0; t < 2; t++) {
                int y = (int) Math.round(Math.sqrt(Math.max(0, span * span - i * i)) * ah / span);
                for (int yy = Math.max(0, y - 2); yy <= y; yy++) {
                    if (ax + i < 0 || ax + i >= sx || yy >= sy) continue;
                    in.setBlock(r.toWorld(ax + i, yy, az + t), (i + yy) % 3 == 0 ? Blocks.MOSSY_STONE_BRICKS.defaultBlockState() : Blocks.STONE_BRICKS.defaultBlockState(), 2);
                    blocks++;
                }
            }
        return blocks;
    }

}
