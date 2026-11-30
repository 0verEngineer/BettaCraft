package org.overengineer.bettacraft.command;

import java.util.ArrayList;
import java.util.List;
import java.util.function.BiFunction;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import org.overengineer.bettacraft.entity.betta.BettaData;
import org.overengineer.bettacraft.entity.betta.BettaEntity;
import org.overengineer.bettacraft.entity.betta.LifeStage;
import org.overengineer.bettacraft.entity.tankmate.TankmateEntity;
import org.overengineer.bettacraft.genetics.BettaGenotype;
import org.overengineer.bettacraft.plants.PlantSpecies;
import org.overengineer.bettacraft.pond.PondCare;
import org.overengineer.bettacraft.pond.PondPumpBlock;
import org.overengineer.bettacraft.pond.PondPumpBlockEntity;
import org.overengineer.bettacraft.pond.plants.PondAquaticPlants;
import org.overengineer.bettacraft.pond.plants.PondPlant;
import org.overengineer.bettacraft.pond.plants.PondPlantBlock;
import org.overengineer.bettacraft.pond.plants.PondPlantLife;
import org.overengineer.bettacraft.registry.ModBlocks;
import org.overengineer.bettacraft.registry.ModEntities;
import org.overengineer.bettacraft.registry.ModItems;
import org.overengineer.bettacraft.tankmates.TankmateGenes;
import org.overengineer.bettacraft.tankmates.TankmateSpecies;

/**
 * M71 part D, development only: building blocks of example ponds for the showcase ({@link DevShowcaseM71}), the overlay scene
 * ({@link DevOverlayScene}) and the M71 client smoke: a pond dug into the ground (deeper ones raised with walls), its pump at the
 * west rim, pond plants, aquarium plants planted in it, fish and bettas put in, an air pump on pipes (M72: an external filter there
 * does nothing for the pond) and a multiblock filter with heaters on the pump.
 */
public final class DevPonds {
    private DevPonds() {}

    /**
     * A pond: water {@code w} x {@code d} (x, z) from {@code nw} (the ground block at the north-west water corner) and {@code
     * depth} blocks deep (the lowest two dug, more raised with walls); the pump in the middle of the west rim.
     */
    public record Pond(PondPumpBlockEntity pump, BlockPos nw, int w, int d, int depth) {
        /** The lowest water block at (dx, dz) of the water. */
        public BlockPos bottom(int dx, int dz) {
            return nw.offset(dx, -1, dz);
        }

        /** The surface water block at (dx, dz). */
        public BlockPos top(int dx, int dz) {
            return nw.offset(dx, depth - 2, dz);
        }

        public BlockPos pumpPos() {
            return pump.getBlockPos();
        }

        public BlockPos center() {
            return nw.offset(w / 2, depth - 2, d / 2);
        }
    }

    /**
     * Builds the pond: the floor of {@code floor(dx, dz)} (substrate; null: dirt), walls of {@code wall} below the ground and of
     * {@code rim} above it and as the ring at the top, the water, and the pump (facing west). The area is cleared above first.
     */
    public static Pond pond(ServerLevel level, BlockPos nw, int w, int d, int depth, @Nullable BiFunction<Integer, Integer, BlockState> floor,
                            BlockState wall, BlockState rim) {
        int top = nw.getY() + depth - 2;
        for (int x = -1; x <= w; x++) {
            for (int z = -1; z <= d; z++) {
                boolean edge = x < 0 || z < 0 || x >= w || z >= d;
                BlockPos col = nw.offset(x, 0, z);
                // clear above the pond up to 4 blocks over its top
                for (int y = top + 1; y <= top + 5; y++) set(level, new BlockPos(col.getX(), y, col.getZ()), Blocks.AIR.defaultBlockState());
                set(level, new BlockPos(col.getX(), nw.getY() - 3, col.getZ()), Blocks.STONE.defaultBlockState());
                for (int y = nw.getY() - 2; y <= top; y++) {
                    BlockPos q = new BlockPos(col.getX(), y, col.getZ());
                    if (edge) set(level, q, y >= nw.getY() ? rim : wall);
                    else if (y == nw.getY() - 2) {
                        BlockState f = floor == null ? null : floor.apply(x, z);
                        set(level, q, f == null ? Blocks.DIRT.defaultBlockState() : f);
                    } else set(level, q, Blocks.WATER.defaultBlockState());
                }
            }
        }
        BlockPos pump = new BlockPos(nw.getX() - 1, top, nw.getZ() + d / 2);
        set(level, pump, ModBlocks.POND_PUMP.get().defaultBlockState().setValue(PondPumpBlock.FACING, Direction.WEST));
        if (!(level.getBlockEntity(pump) instanceof PondPumpBlockEntity be)) throw new IllegalStateException("no pond pump at " + pump);
        be.rescan(level);
        return new Pond(be, nw, w, d, depth);
    }

    private static void set(ServerLevel level, BlockPos p, BlockState s) {
        if (level.getBlockState(p) != s) level.setBlock(p, s, Block.UPDATE_CLIENTS);
    }

    /** A shallow shelf: the floor raised by one block of {@code soil} at (dx, dz) (1 water block above it in a 2 deep pond). */
    public static void shelf(ServerLevel level, Pond p, int dx, int dz, BlockState soil) {
        set(level, p.bottom(dx, dz), soil);
    }

    /** A pond plant at {@code pos} (its root: the block on the water for a floating one, the foot for a tall one). */
    public static boolean plant(ServerLevel level, BlockPos pos, PondPlant plant, int age) {
        if (!(PondPlantLife.blockOf(plant) instanceof PondPlantBlock b)) return false;
        b.place(level, pos, age, Block.UPDATE_CLIENTS);
        return level.getBlockState(pos).getBlock() instanceof PondPlantBlock;
    }

    /** An aquarium plant or coral planted at {@code pos} (a water block on the floor). */
    public static void aquatic(ServerLevel level, BlockPos pos, PlantSpecies s, boolean small) {
        level.setBlock(pos, PondAquaticPlants.state(s, small), Block.UPDATE_CLIENTS);
    }

    /** A tankmate (adult, of the variety; null: wild) in the pond's water at {@code pos}. */
    @Nullable
    public static TankmateEntity fish(ServerLevel level, BlockPos pos, TankmateSpecies s, @Nullable String variety, boolean female, float yaw) {
        TankmateEntity m = ModEntities.TANKMATES.get(s).get().create(level, net.minecraft.world.entity.EntitySpawnReason.MOB_SUMMONED);
        if (m == null) return null;
        m.setup(variety == null ? TankmateGenes.wild(s) : TankmateGenes.pure(s, variety), female, LifeStage.ADULT, 0);
        m.snapTo(pos.getX() + 0.5, pos.getY() + 0.3, pos.getZ() + 0.5, yaw, 0F);
        m.setPersistenceRequired();
        return level.addFreshEntity(m) ? m : null;
    }

    /** A domestic betta in the pond's water at {@code pos}. */
    @Nullable
    public static BettaEntity betta(ServerLevel level, BlockPos pos, boolean female, long seed) {
        BettaEntity b = ModEntities.BETTA.get().create(level, net.minecraft.world.entity.EntitySpawnReason.MOB_SUMMONED);
        if (b == null) return null;
        b.setBettaData(BettaData.create(BettaGenotype.randomDomestic(RandomSource.create(seed)), female, 0));
        b.snapTo(pos.getX() + 0.5, pos.getY() + 0.3, pos.getZ() + 0.5, 0F, 0F);
        b.setPersistenceRequired();
        return level.addFreshEntity(b) ? b : null;
    }

    /** Freezes an animal where it is, turned to {@code yaw} (smoke pictures). */
    public static void freeze(Entity e, float yaw) {
        e.setYRot(yaw);
        e.setYHeadRot(yaw);
        if (e instanceof Mob m) {
            m.setYBodyRot(yaw);
            org.overengineer.bettacraft.client.SmokeFreeze.freeze(m, true);
        }
    }

    /**
     * Technology on pipes at the pump: a glass pipe west of it and an external filter beyond (with {@code heaters} large heaters),
     * and with {@code airPump} an air pump next to the pipe. Returns the filter position.
     */
    public static BlockPos devices(ServerLevel level, Pond p, int heaters, boolean airPump) {
        BlockPos pump = p.pumpPos();
        BlockPos pipe = pump.west(), pipe2 = pipe.west();
        set(level, pipe.below(), Blocks.STONE_BRICKS.defaultBlockState());
        set(level, pipe2.below(), Blocks.STONE_BRICKS.defaultBlockState());
        set(level, pipe, ModBlocks.GLASS_PIPE.get().defaultBlockState());
        set(level, pipe2, ModBlocks.GLASS_PIPE.get().defaultBlockState());
        BlockPos f = pipe2.west();
        set(level, f.below(), Blocks.POLISHED_ANDESITE.defaultBlockState());
        set(level, f, ModBlocks.EXTERNAL_FILTER.get().defaultBlockState());
        if (level.getBlockEntity(f) instanceof org.overengineer.bettacraft.equipment.ExternalFilterBlockEntity filter) {
            for (int i = 0; i < heaters; i++) filter.insertHeater(new ItemStack(ModItems.HEATER_LARGE.get()));
        }
        if (airPump) {
            BlockPos a = pipe2.north();
            set(level, a.below(), Blocks.POLISHED_ANDESITE.defaultBlockState());
            set(level, a, ModBlocks.AIR_PUMP.get().defaultBlockState());
        }
        org.overengineer.bettacraft.plumbing.PipeUpdates.flush(level);
        org.overengineer.bettacraft.plumbing.PipeNetwork.invalidate(level);
        return f;
    }

    /**
     * M72: a multiblock filter on the pump: the inlet right on top of the pump (facing down into it), a row of {@code chambers}
     * (at least 2) above it reaching over the water with {@code media} in each, the outlet under the last one (facing down into the
     * pond's water) and the pump head on the first; the {@code segments} (pond heater and cooler blocks) on top of the chambers
     * ({@link #segmentSpots}). Returns the pump head.
     */
    public static org.overengineer.bettacraft.filter.FilterPumpHeadBlockEntity multiblockFilter(ServerLevel level, Pond p, int chambers,
                                                                                                net.minecraft.world.item.Item media, net.minecraft.world.level.block.Block... segments) {
        return multiblockFilter(level, p.pumpPos(), Direction.EAST, chambers, media, segments);
    }

    /**
     * M72: where the segments of {@link #multiblockFilter} go, in order: on the chambers beside the pump head, then a layer above
     * the head and those, and so on (each touches the filter below it).
     */
    public static List<BlockPos> segmentSpots(BlockPos pump, Direction toWater, int chambers, int count) {
        int n = Math.max(2, chambers);
        List<BlockPos> out = new ArrayList<>();
        for (int layer = 3; out.size() < count; layer++) {
            for (int i = 0; i < n && out.size() < count; i++) {
                if (layer == 3 && i == 0) continue; // the pump head
                out.add(pump.above(layer).relative(toWater, i));
            }
        }
        return out;
    }

    /** M72: the same at a pump at {@code pump} with its water towards {@code toWater} (also used by the GameTests). */
    public static org.overengineer.bettacraft.filter.FilterPumpHeadBlockEntity multiblockFilter(ServerLevel level, BlockPos pump, Direction toWater, int chambers,
                                                                                                net.minecraft.world.item.Item media, net.minecraft.world.level.block.Block... segments) {
        int n = Math.max(2, chambers);
        set(level, pump.above(), ModBlocks.FILTER_INLET.get().defaultBlockState().setValue(org.overengineer.bettacraft.filter.FilterPartBlock.FACING, Direction.DOWN));
        for (int i = 0; i < n; i++) {
            BlockPos c = pump.above(2).relative(toWater, i);
            set(level, c, ModBlocks.FILTER_CHAMBER.get().defaultBlockState());
            if (media != null && level.getBlockEntity(c) instanceof org.overengineer.bettacraft.filter.FilterChamberBlockEntity ch) ch.setMedium(new ItemStack(media));
        }
        set(level, pump.above().relative(toWater, n - 1),
                ModBlocks.FILTER_OUTLET.get().defaultBlockState().setValue(org.overengineer.bettacraft.filter.FilterPartBlock.FACING, Direction.DOWN));
        BlockPos h = pump.above(3);
        set(level, h, ModBlocks.FILTER_PUMP_HEAD.get().defaultBlockState());
        if (!(level.getBlockEntity(h) instanceof org.overengineer.bettacraft.filter.FilterPumpHeadBlockEntity head)) throw new IllegalStateException("no pump head at " + h);
        List<BlockPos> spots = segmentSpots(pump, toWater, n, segments.length);
        for (int i = 0; i < segments.length; i++) set(level, spots.get(i), segments[i].defaultBlockState());
        org.overengineer.bettacraft.plumbing.PipeUpdates.flush(level);
        org.overengineer.bettacraft.plumbing.PipeNetwork.invalidate(level);
        head.run(level, true);
        return head;
    }

    /**
     * M72: an air pump on pipes at the pump (a glass pipe west of it, a second beyond, the air pump north of that), without the
     * external filter of {@link #devices}.
     */
    public static void airPump(ServerLevel level, Pond p) {
        BlockPos pump = p.pumpPos();
        BlockPos pipe = pump.west(), pipe2 = pipe.west();
        set(level, pipe.below(), Blocks.STONE_BRICKS.defaultBlockState());
        set(level, pipe2.below(), Blocks.STONE_BRICKS.defaultBlockState());
        set(level, pipe, ModBlocks.GLASS_PIPE.get().defaultBlockState());
        set(level, pipe2, ModBlocks.GLASS_PIPE.get().defaultBlockState());
        BlockPos a = pipe2.north();
        set(level, a.below(), Blocks.POLISHED_ANDESITE.defaultBlockState());
        set(level, a, ModBlocks.AIR_PUMP.get().defaultBlockState());
        org.overengineer.bettacraft.plumbing.PipeUpdates.flush(level);
        org.overengineer.bettacraft.plumbing.PipeNetwork.invalidate(level);
    }

    /**
     * Scans again and runs {@code steps} care steps of a second each (the values settle, the animals are found); M72: the
     * multiblock filters on the pump run after each step (they serve the pond from their next batch).
     */
    public static void settle(ServerLevel level, Pond p, int steps) {
        p.pump().rescan(level);
        for (int i = 0; i < steps; i++) {
            PondCare.care(level, p.pump(), 20);
            for (var f : p.pump().devices().filters()) f.run(level, false);
        }
    }

    /** Sets the biome of the box (fillbiome), e.g. a river for open water or snowy plains for a winter pond. */
    public static void biome(ServerLevel level, BlockPos a, BlockPos b, String biome) {
        var server = level.getServer();
        String cmd = String.format(java.util.Locale.ROOT, "fillbiome %d %d %d %d %d %d %s", a.getX(), a.getY(), a.getZ(), b.getX(), b.getY(), b.getZ(), biome);
        server.getCommands().performPrefixedCommand(server.createCommandSourceStack().withSuppressedOutput().withLevel(level).withPermission(net.minecraft.server.permissions.LevelBasedPermissionSet.OWNER), cmd);
    }
}
