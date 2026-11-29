package org.overengineer.bettacraft.pond.plants;

import com.mojang.serialization.MapCodec;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.BonemealableBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DoublePlantBlock;
import net.minecraft.world.level.block.SimpleWaterloggedBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * M71 part C: a pond plant two blocks high (cattail, reed, lotus, iris ...): the lower half stands in water one block deep
 * (waterlogged) or on the wet bank, the upper half in the air. A young one is only the lower half's small plant (the upper half
 * is there but empty). Breaking either half gives the plant; a waterlogged foot leaves its water behind.
 */
public class PondTallPlantBlock extends DoublePlantBlock implements SimpleWaterloggedBlock, BonemealableBlock, PondPlantBlock {
    public static final BooleanProperty WATERLOGGED = BlockStateProperties.WATERLOGGED;
    private static final VoxelShape LOWER = Block.box(2, 0, 2, 14, 16, 14);
    private static final VoxelShape YOUNG = Block.box(3, 0, 3, 13, 12, 13);
    private static final VoxelShape UPPER = Block.box(2, 0, 2, 14, 14, 14);

    private final PondPlant plant;
    private final MapCodec<PondTallPlantBlock> codec;

    public PondTallPlantBlock(PondPlant plant, Properties props) {
        super(props);
        this.plant = plant;
        this.codec = simpleCodec(p -> new PondTallPlantBlock(plant, p));
        registerDefaultState(stateDefinition.any().setValue(HALF, DoubleBlockHalf.LOWER).setValue(WATERLOGGED, false).setValue(AGE, 1));
    }

    @Override
    public MapCodec<? extends DoublePlantBlock> codec() {
        return codec;
    }

    @Override
    public PondPlant plant() {
        return plant;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) {
        b.add(HALF, WATERLOGGED, AGE);
    }

    @Override
    public BlockPos root(BlockState state, BlockPos pos) {
        return state.getValue(HALF) == DoubleBlockHalf.UPPER ? pos.below() : pos;
    }

    @Override
    public void setAge(LevelAccessor level, BlockPos pos, BlockState state, int age) {
        BlockPos lower = root(state, pos);
        BlockState lo = level.getBlockState(lower), up = level.getBlockState(lower.above());
        if (lo.is(this)) level.setBlock(lower, lo.setValue(AGE, age), 2);
        if (up.is(this)) level.setBlock(lower.above(), up.setValue(AGE, age), 2);
    }

    @Override
    public void place(LevelAccessor level, BlockPos pos, int age, int flags) {
        placeAt(level, defaultBlockState().setValue(AGE, age), pos, flags);
    }

    @Override
    protected VoxelShape getShape(BlockState s, BlockGetter level, BlockPos pos, CollisionContext ctx) {
        boolean young = s.getValue(AGE) == 0;
        VoxelShape shape = s.getValue(HALF) == DoubleBlockHalf.UPPER ? young ? Shapes.empty() : UPPER : young ? YOUNG : LOWER;
        Vec3 off = s.getOffset(pos);
        return shape.move(off.x, off.y, off.z);
    }

    @Override
    protected FluidState getFluidState(BlockState s) {
        return s.getValue(WATERLOGGED) ? Fluids.WATER.getSource(false) : super.getFluidState(s);
    }

    @Override
    protected boolean mayPlaceOn(BlockState below, BlockGetter level, BlockPos pos) {
        return PondPlantLife.soil(below);
    }

    @Override
    protected boolean canSurvive(BlockState s, LevelReader level, BlockPos pos) {
        if (s.getValue(HALF) == DoubleBlockHalf.UPPER) {
            BlockState below = level.getBlockState(pos.below());
            return below.is(this) && below.getValue(HALF) == DoubleBlockHalf.LOWER;
        }
        return mayPlaceOn(level.getBlockState(pos.below()), level, pos.below());
    }

    @Nullable
    @Override
    public BlockState getStateForPlacement(BlockPlaceContext ctx) {
        BlockPos pos = ctx.getClickedPos();
        Level level = ctx.getLevel();
        if (pos.getY() >= level.getMaxY()) return null;
        String problem = PondPlantLife.placeProblem(level, pos, plant);
        if (problem != null) {
            PondPlantLife.tell(ctx.getPlayer(), level, problem);
            return null;
        }
        return copyWaterloggedFrom(level, pos, defaultBlockState());
    }

    @Override
    protected BlockState updateShape(BlockState s, net.minecraft.world.level.LevelReader level, net.minecraft.world.level.ScheduledTickAccess tickAccess, BlockPos pos, Direction dir, BlockPos otherPos, BlockState other, RandomSource random) {
        if (s.getValue(WATERLOGGED)) tickAccess.scheduleTick(pos, Fluids.WATER, Fluids.WATER.getTickDelay(level));
        BlockState out = super.updateShape(s, level, tickAccess, pos, dir, otherPos, other, random);
        // the foot of a plant in the pond: its water stays when the plant goes
        return out.isAir() && s.getValue(WATERLOGGED) ? Blocks.WATER.defaultBlockState() : out;
    }

    @Override
    protected boolean isRandomlyTicking(BlockState s) {
        return s.getValue(HALF) == DoubleBlockHalf.LOWER;
    }

    @Override
    protected void randomTick(BlockState s, ServerLevel level, BlockPos pos, RandomSource random) {
        PondPlantLife.randomTick(level, pos, s, random);
    }

    /** Each half gives the plant when broken on its own (the other half goes without drops, see DoublePlantBlock). */
    @Override
    protected List<ItemStack> getDrops(BlockState s, LootParams.Builder params) {
        return List.of(new ItemStack(this));
    }

    @Override
    public boolean isValidBonemealTarget(LevelReader level, BlockPos pos, BlockState state) {
        return true;
    }

    @Override
    public boolean isBonemealSuccess(Level level, RandomSource random, BlockPos pos, BlockState state) {
        return true;
    }

    @Override
    public void performBonemeal(ServerLevel level, RandomSource random, BlockPos pos, BlockState state) {
        BlockPos root = root(state, pos);
        PondPlantLife.bonemeal(level, root, level.getBlockState(root));
    }
}
