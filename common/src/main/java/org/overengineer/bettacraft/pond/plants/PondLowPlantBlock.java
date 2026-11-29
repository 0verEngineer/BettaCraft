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
import net.minecraft.world.level.block.VegetationBlock;
import net.minecraft.world.level.block.SimpleWaterloggedBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * M71 part C: a low pond plant (one block): on the wet bank or in the shallowest water (waterlogged), like the marsh marigold;
 * also the submerged plants (water soldier, water violet) on the bottom under water ({@code submerged}: always waterlogged, out
 * of the water it dries up).
 */
public class PondLowPlantBlock extends VegetationBlock implements SimpleWaterloggedBlock, BonemealableBlock, PondPlantBlock {
    public static final BooleanProperty WATERLOGGED = BlockStateProperties.WATERLOGGED;
    private static final VoxelShape SHAPE = Block.box(2, 0, 2, 14, 12, 14);
    private static final VoxelShape YOUNG = Block.box(4, 0, 4, 12, 7, 12);

    private final PondPlant plant;
    private final MapCodec<PondLowPlantBlock> codec;

    public PondLowPlantBlock(PondPlant plant, Properties props) {
        super(props);
        this.plant = plant;
        this.codec = simpleCodec(p -> new PondLowPlantBlock(plant, p));
        registerDefaultState(stateDefinition.any().setValue(WATERLOGGED, submerged()).setValue(AGE, 1));
    }

    private boolean submerged() {
        return plant.form() == PondPlant.Form.SUBMERGED;
    }

    @Override
    protected MapCodec<? extends VegetationBlock> codec() {
        return codec;
    }

    @Override
    public PondPlant plant() {
        return plant;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) {
        b.add(WATERLOGGED, AGE);
    }

    @Override
    public void place(LevelAccessor level, BlockPos pos, int age, int flags) {
        level.setBlock(pos, defaultBlockState().setValue(AGE, age).setValue(WATERLOGGED, level.isWaterAt(pos)), flags);
    }

    @Override
    protected VoxelShape getShape(BlockState s, BlockGetter level, BlockPos pos, CollisionContext ctx) {
        VoxelShape shape = s.getValue(AGE) == 0 ? YOUNG : SHAPE;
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
        return mayPlaceOn(level.getBlockState(pos.below()), level, pos.below());
    }

    @Nullable
    @Override
    public BlockState getStateForPlacement(BlockPlaceContext ctx) {
        Level level = ctx.getLevel();
        BlockPos pos = ctx.getClickedPos();
        String problem = PondPlantLife.placeProblem(level, pos, plant);
        if (problem != null) {
            PondPlantLife.tell(ctx.getPlayer(), level, problem);
            return null;
        }
        return defaultBlockState().setValue(WATERLOGGED, level.isWaterAt(pos));
    }

    @Override
    protected BlockState updateShape(BlockState s, net.minecraft.world.level.LevelReader level, net.minecraft.world.level.ScheduledTickAccess tickAccess, BlockPos pos, Direction dir, BlockPos otherPos, BlockState other, RandomSource random) {
        if (s.getValue(WATERLOGGED)) tickAccess.scheduleTick(pos, Fluids.WATER, Fluids.WATER.getTickDelay(level));
        if (!canSurvive(s, level, pos)) return s.getValue(WATERLOGGED) ? Blocks.WATER.defaultBlockState() : Blocks.AIR.defaultBlockState();
        return s;
    }

    @Override
    protected void tick(BlockState s, ServerLevel level, BlockPos pos, RandomSource random) {
        if (submerged() && !s.getValue(WATERLOGGED)) level.destroyBlock(pos, true); // out of the water: it dries up
    }

    @Override
    public ItemStack pickupBlock(@Nullable net.minecraft.world.entity.LivingEntity player, LevelAccessor level, BlockPos pos, BlockState s) {
        ItemStack out = SimpleWaterloggedBlock.super.pickupBlock(player, level, pos, s);
        if (!out.isEmpty() && submerged()) level.scheduleTick(pos, this, 1);
        return out;
    }

    @Override
    protected boolean propagatesSkylightDown(BlockState s) {
        return !s.getValue(WATERLOGGED);
    }

    @Override
    protected boolean isRandomlyTicking(BlockState s) {
        return true;
    }

    @Override
    protected void randomTick(BlockState s, ServerLevel level, BlockPos pos, RandomSource random) {
        PondPlantLife.randomTick(level, pos, s, random);
    }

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
        PondPlantLife.bonemeal(level, pos, state);
    }
}
