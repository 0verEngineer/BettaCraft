package org.overengineer.bettacraft.food;

import com.mojang.serialization.MapCodec;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * M84 (F2): the food bench, the hired aquarist's work place for live food (culture jars, larva tubs, hatcheries, tubifex dishes and
 * daphnia barrels, food makers). Benches standing side by side join into one table (the
 * top runs through, legs only at the outer corners), up to {@link #MAX_BLOCKS} blocks. With his task Food the aquarist works at every
 * bench within {@code AquaristFood.BENCH_RADIUS} of his workplace: he harvests the culture jars, larva tubs and hatcheries that stand on
 * it or beside it, refills them, works the food makers beside it and (level 3) puts new jars and tubs on its free places. Nothing
 * outside the bench is touched. A right-click shows the bench: its size and what stands on and beside it.
 */
public class FoodBenchBlock extends Block {
    public static final MapCodec<FoodBenchBlock> CODEC = simpleCodec(FoodBenchBlock::new);
    public static final BooleanProperty NORTH = BooleanProperty.create("north"), EAST = BooleanProperty.create("east"),
            SOUTH = BooleanProperty.create("south"), WEST = BooleanProperty.create("west");
    /**
     * M84.1 (F1): the inner corners: true when both sides of the corner and the bench diagonally there are benches, so the green mat of
     * the top runs through the corner (in an L the corner keeps the mat's rim). Only set together with both sides.
     */
    public static final BooleanProperty NORTH_EAST = BooleanProperty.create("north_east"), SOUTH_EAST = BooleanProperty.create("south_east"),
            SOUTH_WEST = BooleanProperty.create("south_west"), NORTH_WEST = BooleanProperty.create("north_west");
    /** Most blocks of one bench (a bigger group still works, as several benches). */
    public static final int MAX_BLOCKS = 16;
    private static final VoxelShape TOP = Block.box(0, 13, 0, 16, 16, 16);
    private static final VoxelShape[] LEGS = {Block.box(1, 0, 1, 3, 13, 3), Block.box(13, 0, 1, 15, 13, 3), Block.box(13, 0, 13, 15, 13, 15),
            Block.box(1, 0, 13, 3, 13, 15)};

    public FoodBenchBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(NORTH, false).setValue(EAST, false).setValue(SOUTH, false).setValue(WEST, false)
                .setValue(NORTH_EAST, false).setValue(SOUTH_EAST, false).setValue(SOUTH_WEST, false).setValue(NORTH_WEST, false));
    }

    @Override
    protected MapCodec<? extends Block> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) {
        b.add(NORTH, EAST, SOUTH, WEST, NORTH_EAST, SOUTH_EAST, SOUTH_WEST, NORTH_WEST);
    }

    public static BooleanProperty side(Direction d) {
        return switch (d) {
            case NORTH -> NORTH;
            case EAST -> EAST;
            case SOUTH -> SOUTH;
            default -> WEST;
        };
    }

    /** M84.1: the corner property between a side and the side clockwise after it (north -> north-east ...). */
    public static BooleanProperty corner(Direction d) {
        return switch (d) {
            case NORTH -> NORTH_EAST;
            case EAST -> SOUTH_EAST;
            case SOUTH -> SOUTH_WEST;
            default -> NORTH_WEST;
        };
    }

    private static boolean bench(BlockGetter level, BlockPos p) {
        return level.getBlockState(p).getBlock() instanceof FoodBenchBlock;
    }

    /** The state with its four sides and (M84.1) its four inner corners as the benches around it are. */
    public static BlockState connected(BlockGetter level, BlockPos pos, BlockState s) {
        for (Direction d : Direction.Plane.HORIZONTAL) s = s.setValue(side(d), bench(level, pos.relative(d)));
        for (Direction d : Direction.Plane.HORIZONTAL) {
            Direction cw = d.getClockWise();
            s = s.setValue(corner(d), s.getValue(side(d)) && s.getValue(side(cw)) && bench(level, pos.relative(d).relative(cw)));
        }
        return s;
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext ctx) {
        return connected(ctx.getLevel(), ctx.getClickedPos(), defaultBlockState());
    }

    @Override
    protected BlockState updateShape(BlockState state, net.minecraft.world.level.LevelReader level, net.minecraft.world.level.ScheduledTickAccess tickAccess, BlockPos pos, Direction dir,
                                     BlockPos neighbourPos, BlockState neighbour, net.minecraft.util.RandomSource random) {
        // M84.1: a bench placed or broken diagonally changes the side of a neighbour bench, whose new state updates this one
        if (dir.getAxis().isHorizontal()) return connected(level, pos, state);
        return state;
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext ctx) {
        VoxelShape s = TOP;
        // a leg at a corner whose two sides are open (the outer corners of the table)
        boolean n = state.getValue(NORTH), e = state.getValue(EAST), so = state.getValue(SOUTH), w = state.getValue(WEST);
        if (!n && !w) s = Shapes.or(s, LEGS[0]);
        if (!n && !e) s = Shapes.or(s, LEGS[1]);
        if (!so && !e) s = Shapes.or(s, LEGS[2]);
        if (!so && !w) s = Shapes.or(s, LEGS[3]);
        return s;
    }

    /** Mobs (and the aquarist) walk around the table, not through it (its legs leave gaps). */
    @Override
    protected boolean isPathfindable(BlockState state, net.minecraft.world.level.pathfinder.PathComputationType type) {
        return type != net.minecraft.world.level.pathfinder.PathComputationType.LAND && super.isPathfindable(state, type);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (level.isClientSide()) return InteractionResult.SUCCESS;
        List<BlockPos> group = group(level, pos);
        int devices = 0, free = 0;
        for (BlockPos p : area(level, group)) if (isDevice(level, p)) devices++;
        for (BlockPos b : group) if (level.getBlockState(b.above()).isAir()) free++;
        player.sendOverlayMessage(Component.translatable("message.bettacraft.food_bench.status", group.size(), devices, free).withStyle(ChatFormatting.GRAY));
        // M84.1 (point 5): the aquarist who works here and what his food making lacks
        if (level instanceof net.minecraft.server.level.ServerLevel sl) {
            Component who = org.overengineer.bettacraft.aquarist.AquaristFood.benchStatus(sl, group);
            if (who != null && player instanceof net.minecraft.server.level.ServerPlayer sp) sp.sendSystemMessage(who);
        }
        return InteractionResult.CONSUME;
    }

    /** The blocks of the bench {@code pos} belongs to (side by side, at most {@link #MAX_BLOCKS}), in a fixed order. */
    public static List<BlockPos> group(BlockGetter level, BlockPos pos) {
        List<BlockPos> out = new ArrayList<>();
        if (!(level.getBlockState(pos).getBlock() instanceof FoodBenchBlock)) return out;
        Set<BlockPos> seen = new HashSet<>();
        Deque<BlockPos> todo = new ArrayDeque<>();
        todo.add(pos.immutable());
        seen.add(pos.immutable());
        while (!todo.isEmpty() && out.size() < MAX_BLOCKS) {
            BlockPos p = todo.poll();
            out.add(p);
            for (Direction d : Direction.Plane.HORIZONTAL) {
                BlockPos q = p.relative(d);
                if (seen.add(q) && level.getBlockState(q).getBlock() instanceof FoodBenchBlock) todo.add(q);
            }
        }
        out.sort(java.util.Comparator.comparingLong(BlockPos::asLong));
        return out;
    }

    /** The work area of a bench: the place on top of each of its blocks and the places beside it (at its height). */
    public static Set<BlockPos> area(BlockGetter level, List<BlockPos> group) {
        Set<BlockPos> out = new LinkedHashSet<>();
        for (BlockPos b : group) {
            out.add(b.above());
            for (Direction d : Direction.Plane.HORIZONTAL) {
                BlockPos q = b.relative(d);
                if (!(level.getBlockState(q).getBlock() instanceof FoodBenchBlock)) out.add(q);
            }
        }
        return out;
    }

    /** A food device the aquarist looks after: culture jars, a larva tub or hatchery, a food maker. */
    public static boolean isDevice(BlockGetter level, BlockPos p) {
        var be = level.getBlockEntity(p);
        return be instanceof CultureJarsBlockEntity || be instanceof CultureTubBlockEntity || be instanceof FoodMakerBlockEntity
                || be instanceof LiveCultureBlockEntity;
    }
}
