package org.overengineer.bettacraft.command;

import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.HopperBlock;
import org.overengineer.bettacraft.food.CultureJarsBlockEntity;
import org.overengineer.bettacraft.registry.ModBlocks;
import org.overengineer.bettacraft.registry.ModDataComponents;
import org.overengineer.bettacraft.registry.ModItems;

/**
 * M79.6 in the showcase: culture jars set down on a shelf of stone bricks: one to four jars per block (the candle layout), every kind
 * of culture, fresh ones beside ripe ones (cloudy, full, teeming), and a hopper under a block of ripe and fresh jars (it takes the
 * ripe ones). A sign names them.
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
 * M79.6 in the showcase: after the cabinet group of the row "Lichtfarben" a tank of 6 x 2 x 3 laid out like a landscape: a
 * mixed substrate in patches (sand, gravel, coarse and rooted dirt, red sand, clay, moss), substrate hills, trees of five
 * woods, boulders, an arch and decoration (walls, fences, stairs, slabs, lanterns, pots, chains, candles). The miniature of
 * such a tank was slow (every leaf swayed on the CPU); the same layout fills the bench tanks of {@code DevClientSmokeM796Perf}.
 */
public final class DevShowcaseM796 {
    private DevShowcaseM796() {}

    /** The cultures of the shelf, block by block. */
    static List<List<Item>> shelf() {
        return List.of(List.of(ModItems.INFUSORIA_CULTURE.get()),
                List.of(ModItems.ARTEMIA_CULTURE.get(), ModItems.ROTIFER_CULTURE.get()),
                List.of(ModItems.PHYTOPLANKTON_CULTURE.get(), ModItems.GREEN_WATER_CULTURE.get(), ModItems.CRICKET_CULTURE.get()),
                List.of(ModItems.FRUIT_FLY_CULTURE.get(), ModItems.INFUSORIA_CULTURE.get(), ModItems.ARTEMIA_CULTURE.get(), ModItems.ROTIFER_CULTURE.get()));
    }

    /** Builds the shelf with its first jar block at {@code at} (the height of a tank's min corner); returns {@code at}. */
    public static BlockPos build(ServerLevel level, BlockPos at) {
        List<List<Item>> shelf = shelf();
        for (int i = 0; i < shelf.size() * 2; i++) {
            BlockPos b = at.offset(i, -1, 0);
            level.setBlockAndUpdate(b, Blocks.STONE_BRICKS.defaultBlockState());
            boolean ripe = i % 2 == 1; // fresh and ripe of the same jars side by side
            jars(level, b.above(), shelf.get(i / 2), ripe ? 2 : 0);
        }
        // a hopper under two ripe and two fresh jars: it takes the ripe ones
        BlockPos hopper = at.offset(shelf.size() * 2 + 1, -1, 0);
        level.setBlockAndUpdate(hopper, Blocks.HOPPER.defaultBlockState().setValue(HopperBlock.FACING, Direction.DOWN));
        jars(level, hopper.above(), List.of(ModItems.CRICKET_CULTURE.get(), ModItems.PHYTOPLANKTON_CULTURE.get(), ModItems.FRUIT_FLY_CULTURE.get(),
                ModItems.GREEN_WATER_CULTURE.get()), 2);
        DevShowcase.sign(level, at.offset(-1, 0, -1), "Kulturgläser", "Schleichen +", "Rechtsklick", "(bis zu 4)");
        return at;
    }

    /** Puts {@code cultures} down at {@code at}; the first {@code ripe} of them long started (ripe within a second, in light). */
    public static void jars(ServerLevel level, BlockPos at, List<Item> cultures, int ripe) {
        level.setBlockAndUpdate(at, ModBlocks.CULTURE_JARS.get().defaultBlockState());
        if (!(level.getBlockEntity(at) instanceof CultureJarsBlockEntity be)) return;
        for (int i = 0; i < cultures.size(); i++) {
            ItemStack s = new ItemStack(cultures.get(i));
            if (i < ripe || ripe >= cultures.size()) s.set(ModDataComponents.CULTURE_START.get(), level.getGameTime() - 10_000_000L);
            be.add(s, level.getGameTime());
        }
        be.ripen(level);
    }
    /** Builds the tank with its min corner at {@code at}; returns that corner. */
    static BlockPos build(ServerLevel level, BlockPos at) {
        TankBlockEntity c = DevShowcase.tank(level, at, 6, 2, 3, 0F, true);
        InteriorRegion r = InteriorManager.ensureRegion(level, c);
        decorate(InteriorManager.interiorLevel(level.getServer()), r, RandomSource.create(79600), true);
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
