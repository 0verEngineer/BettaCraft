package org.overengineer.bettacraft.pond.plants;

import javax.annotation.Nullable;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluids;
import org.overengineer.bettacraft.config.Feature;
import org.overengineer.bettacraft.config.Features;
import org.overengineer.bettacraft.plants.InteriorPlants;
import org.overengineer.bettacraft.pond.Ponds;
import org.overengineer.bettacraft.registry.ModTags;

/**
 * M71 part C: where a pond plant may be planted (water depth, soil, the wet bank, salt) and how it lives: in a working pond
 * ({@link Ponds}) a random tick may let it grow a stage (young, grown, flowering) and a flowering plant spread to free shallow
 * water or bank next to it, at a pace from the pond's water temperature, the light, its nitrate and salt. Outside a pond (or with
 * {@code ponds.pondPlants} off) it is a decoration that does not grow; bone meal still lets it grow and gives a flowering one a
 * second plant (the item), like the tall flowers.
 */
public final class PondPlantLife {
    private PondPlantLife() {}

    /** Random ticks a block gets per in-game day at the default {@code randomTickSpeed} (3 per 4096 blocks per tick, 24000 ticks). */
    public static final double RANDOM_TICKS_PER_DAY = 24000.0 * 3 / 4096;
    /** No new plant where this many of the same plant stand within two blocks. */
    public static final int CROWDED = 6;

    // ------------------------------------------------------------------ the water around a plant

    /** Still or source water of the vanilla fluid at {@code pos} (also a waterlogged block). */
    public static boolean water(BlockGetter level, BlockPos pos) {
        return level.getFluidState(pos).isSourceOfType(Fluids.WATER);
    }

    /** A plain water source block (a plant can be put into it). */
    public static boolean waterBlock(BlockGetter level, BlockPos pos) {
        return level.getBlockState(pos).is(Blocks.WATER) && water(level, pos);
    }

    /** Water blocks from {@code pos} up to the surface (at most 16). */
    public static int depthUp(BlockGetter level, BlockPos pos) {
        int d = 0;
        BlockPos.MutableBlockPos m = pos.mutable();
        while (d < 16 && water(level, m)) {
            d++;
            m.move(Direction.UP);
        }
        return d;
    }

    /** Water blocks from {@code pos} down to the floor (at most 16). */
    public static int depthDown(BlockGetter level, BlockPos pos) {
        int d = 0;
        BlockPos.MutableBlockPos m = pos.mutable();
        while (d < 16 && water(level, m)) {
            d++;
            m.move(Direction.DOWN);
        }
        return d;
    }

    /** Wet bank: water next to the block or next to the soil under it. */
    public static boolean wetBank(BlockGetter level, BlockPos pos) {
        for (Direction d : Direction.Plane.HORIZONTAL) {
            if (water(level, pos.relative(d)) || water(level, pos.below().relative(d))) return true;
        }
        return false;
    }

    public static boolean soil(BlockState s) {
        return s.is(ModTags.POND_PLANT_SOIL);
    }

    /**
     * Why {@code plant} cannot be planted at {@code pos} (a message key under {@code message.bettacraft.pond_plant.}), or null.
     * The rule of its form: a floating plant on still water of its depth with nothing above, a submerged one on soil under
     * water of its depth, a tall or low one on soil with its foot in water one block deep (the top in the air) or on the wet
     * bank. The salt of a pond is checked too ({@link #saltProblem}).
     */
    @Nullable
    public static String placeProblem(Level level, BlockPos pos, PondPlant plant) {
        String p = shapeProblem(level, pos, plant);
        return p != null ? p : saltProblem(level, pos, plant);
    }

    /** The placement rule of the form alone (no salt). */
    @Nullable
    public static String shapeProblem(LevelReader level, BlockPos pos, PondPlant plant) {
        BlockState at = level.getBlockState(pos);
        switch (plant.form()) {
            case FLOATING -> {
                if (!water(level, pos.below()) || !level.getFluidState(pos).isEmpty() || !at.canBeReplaced()) return "needs_water";
                int d = depthDown(level, pos.below());
                return d > plant.maxDepth() ? "too_deep" : null;
            }
            case SUBMERGED -> {
                if (!waterBlock(level, pos)) return "needs_water";
                if (!soil(level.getBlockState(pos.below()))) return "needs_soil";
                return depthUp(level, pos) > plant.maxDepth() ? "too_deep" : null;
            }
            default -> {
                if (!soil(level.getBlockState(pos.below()))) return "needs_soil";
                boolean tall = plant.form() == PondPlant.Form.TALL;
                BlockPos up = pos.above();
                if (waterBlock(level, pos)) {
                    if (!level.getFluidState(up).isEmpty()) return "too_deep";
                    if (tall && !level.getBlockState(up).canBeReplaced()) return "no_room";
                    return null;
                }
                if (!level.getFluidState(pos).isEmpty() || !at.canBeReplaced() || at.getBlock() instanceof PondPlantBlock) return "no_room";
                if (tall && (!level.getBlockState(up).canBeReplaced() || !level.getFluidState(up).isEmpty())) return "no_room";
                if (!plant.bank()) return "needs_water";
                return wetBank(level, pos) ? null : "needs_wet_bank";
            }
        }
    }

    /** A fresh-water plant in a pond saltier than it bears: "salt". */
    @Nullable
    public static String saltProblem(Level level, BlockPos pos, PondPlant plant) {
        Ponds.PondView pond = pondOf(level, pos, plant);
        return pond != null && pond.salinityPpt() > plant.saltMax() ? "salt" : null;
    }

    /** Sends the problem to the player (server side) as the action bar line. */
    public static void tell(@Nullable Player player, Level level, String problem) {
        if (player != null && !level.isClientSide()) {
            player.displayClientMessage(Component.translatable("message.bettacraft.pond_plant." + problem).withStyle(ChatFormatting.GOLD), true);
        }
    }

    /**
     * The working pond of a plant rooted at {@code root}: the water under a floating plant, the water the plant stands in, or for
     * a plant on the bank the pond water next to it.
     */
    @Nullable
    public static Ponds.PondView pondOf(Level level, BlockPos root, PondPlant plant) {
        if (plant.form() == PondPlant.Form.FLOATING) return Ponds.at(level, root.below());
        if (water(level, root)) return Ponds.at(level, root);
        for (Direction d : Direction.Plane.HORIZONTAL) {
            Ponds.PondView v = Ponds.at(level, root.relative(d));
            if (v == null) v = Ponds.at(level, root.below().relative(d));
            if (v != null) return v;
        }
        return null;
    }

    // ------------------------------------------------------------------ growth

    /** Temperature factor: full in the plant's range, half within 3 degrees outside, else none (it rests). */
    public static double temperatureFactor(PondPlant p, double celsius) {
        if (celsius >= p.tempMin() && celsius <= p.tempMax()) return 1;
        if (celsius >= p.tempMin() - 3 && celsius <= p.tempMax() + 3) return 0.5;
        return 0;
    }

    /** Nitrate feeds the plants: 0.6 in clean water, full from 20 mg/l. */
    public static double nutrientFactor(double nitrate) {
        return 0.6 + 0.4 * Math.min(1, Math.max(0, nitrate) / 20);
    }

    /** Growth rate 0..1 of a pond plant in a pond at the given light (0..15). Nothing under ice and in water saltier than it bears. */
    public static double rate(PondPlant p, Ponds.PondView pond, int light) {
        if (pond.frozen() || pond.salinityPpt() > p.saltMax()) return 0;
        return temperatureFactor(p, pond.waterTemp()) * InteriorPlants.lightFactor(light, p.light()) * nutrientFactor(pond.nitrate());
    }

    /** The light a plant gets: daylight (with the time of day) or a lamp, at its leaves. */
    public static int light(Level level, BlockPos root, PondPlant p) {
        BlockPos at = p.form() == PondPlant.Form.TALL || p.form() == PondPlant.Form.LOW && water(level, root) ? root.above() : root;
        return level.getMaxLocalRawBrightness(at);
    }

    /** The random tick of a pond plant (its root block). */
    public static void randomTick(ServerLevel level, BlockPos root, BlockState state, RandomSource r) {
        if (state.getBlock() instanceof PondPlantBlock b) step(level, root, state, r, light(level, root, b.plant()));
    }

    /**
     * One random tick of the plant rooted at {@code root} with the given light: in a working pond (and with {@code
     * ponds.pondPlants} on) it may grow a stage, a flowering one may spread. Returns true when something changed.
     */
    public static boolean step(ServerLevel level, BlockPos root, BlockState state, RandomSource r, int light) {
        if (!(state.getBlock() instanceof PondPlantBlock b) || !Features.enabled(Feature.POND_PLANTS)) return false;
        PondPlant p = b.plant();
        Ponds.PondView pond = pondOf(level, root, p);
        if (pond == null) return false;
        double rate = rate(p, pond, light);
        if (rate <= 0 || r.nextDouble() >= rate / (RANDOM_TICKS_PER_DAY * p.daysPerStage())) return false;
        int age = state.getValue(PondPlantBlock.AGE);
        if (age < PondPlantBlock.MAX_AGE) {
            b.setAge(level, root, state, age + 1);
            return true;
        }
        BlockPos to = spread(level, root, p, pond, r);
        if (to == null) return false;
        if (org.overengineer.bettacraft.debug.LogArea.WORLD.debug) org.overengineer.bettacraft.debug.LogArea.WORLD.debug("pond plant {} spread {} -> {}", p.id(), root, to);
        return true;
    }

    /** A young plant next to {@code root} (free shallow water or bank of the same pond, not crowded), or null. */
    @Nullable
    public static BlockPos spread(ServerLevel level, BlockPos root, PondPlant p, Ponds.PondView pond, RandomSource r) {
        if (crowded(level, root, p)) return null;
        for (int t = 0; t < 8; t++) {
            int dx = r.nextInt(5) - 2, dz = r.nextInt(5) - 2;
            if (dx == 0 && dz == 0) continue;
            for (int dy : new int[]{0, -1, 1}) {
                BlockPos to = root.offset(dx, dy, dz);
                if (shapeProblem(level, to, p) != null) continue;
                Ponds.PondView there = pondOf(level, to, p);
                if (there == null || !there.id().equals(pond.id())) continue;
                if (!(blockOf(p) instanceof PondPlantBlock nb)) return null;
                nb.place(level, to, 0, Block.UPDATE_ALL);
                return to;
            }
        }
        return null;
    }

    /** Whether {@link #CROWDED} plants of this kind stand within two blocks (one up or down). */
    public static boolean crowded(Level level, BlockPos root, PondPlant p) {
        Block block = blockOf(p);
        int n = 0;
        for (BlockPos q : BlockPos.betweenClosed(root.offset(-2, -1, -2), root.offset(2, 1, 2))) {
            BlockState s = level.getBlockState(q);
            if (s.is(block) && (!(s.getBlock() instanceof PondTallPlantBlock) || s.getValue(PondTallPlantBlock.HALF)
                    == net.minecraft.world.level.block.state.properties.DoubleBlockHalf.LOWER) && ++n >= CROWDED) return true;
        }
        return false;
    }

    public static Block blockOf(PondPlant p) {
        return org.overengineer.bettacraft.registry.ModBlocks.POND_PLANTS.get(p).get();
    }

    // ------------------------------------------------------------------ bone meal

    /** Bone meal: a young or grown plant grows a stage; a flowering one gives a second plant (its item), anywhere. */
    public static void bonemeal(ServerLevel level, BlockPos root, BlockState state) {
        if (!(state.getBlock() instanceof PondPlantBlock b)) return;
        int age = state.getValue(PondPlantBlock.AGE);
        if (age < PondPlantBlock.MAX_AGE) b.setAge(level, root, state, age + 1);
        else Block.popResource(level, root, new ItemStack(state.getBlock()));
    }
}
