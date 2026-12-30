package org.overengineer.bettacraft.pond.plants;

import com.mojang.serialization.MapCodec;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.vehicle.boat.Boat;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.BonemealableBlock;
import net.minecraft.world.level.block.VegetationBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * M71 part C: a floating-leaf pond plant (water lilies, yellow pond lily): its leaves lie on the water like a lily pad, the
 * flowers stand on them; it may be walked on like the lily pad and boats break it. Placed with the item on the water surface
 * (like the lily pad) where the water is not deeper than the plant's depth.
 */
public class PondFloatingPlantBlock extends VegetationBlock implements BonemealableBlock, PondPlantBlock {
    private static final VoxelShape SHAPE = Block.box(1, 0, 1, 15, 1.5, 15);
    private static final VoxelShape YOUNG = Block.box(4, 0, 4, 12, 1.5, 12);

    private final PondPlant plant;
    private final MapCodec<PondFloatingPlantBlock> codec;

    public PondFloatingPlantBlock(PondPlant plant, Properties props) {
        super(props);
        this.plant = plant;
        this.codec = simpleCodec(p -> new PondFloatingPlantBlock(plant, p));
        registerDefaultState(stateDefinition.any().setValue(AGE, 1));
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
        b.add(AGE);
    }

    @Override
    public void place(LevelAccessor level, BlockPos pos, int age, int flags) {
        level.setBlock(pos, defaultBlockState().setValue(AGE, age), flags);
    }

    @Override
    protected VoxelShape getShape(BlockState s, BlockGetter level, BlockPos pos, CollisionContext ctx) {
        return s.getValue(AGE) == 0 ? YOUNG : SHAPE;
    }

    /** On still water with nothing fluid above (M85 (5): not on ice, unlike the lily pad). */
    @Override
    protected boolean mayPlaceOn(BlockState below, BlockGetter level, BlockPos pos) {
        FluidState f = level.getFluidState(pos);
        return f.getType() == Fluids.WATER && level.getFluidState(pos.above()).getType() == Fluids.EMPTY;
    }

    @Override
    protected boolean canSurvive(BlockState s, LevelReader level, BlockPos pos) {
        BlockPos below = pos.below();
        return mayPlaceOn(level.getBlockState(below), level, below);
    }

    /**
     * M85 (5, F16 a): when the water below freezes (weather, a pond's frost) or is gone, the plant comes off: the block goes and its item
     * drops (one tick later; {@code updateShape} cannot drop items itself).
     */
    @Override
    protected BlockState updateShape(BlockState s, LevelReader level, net.minecraft.world.level.ScheduledTickAccess ticks, BlockPos pos,
            net.minecraft.core.Direction dir, BlockPos otherPos, BlockState other, net.minecraft.util.RandomSource random) {
        if (!s.canSurvive(level, pos)) ticks.scheduleTick(pos, this, 1);
        return s;
    }

    @Override
    protected void tick(BlockState s, ServerLevel level, BlockPos pos, net.minecraft.util.RandomSource random) {
        if (!s.canSurvive(level, pos)) level.destroyBlock(pos, true);
    }

    @Nullable
    @Override
    public BlockState getStateForPlacement(BlockPlaceContext ctx) {
        Level level = ctx.getLevel();
        String problem = PondPlantLife.placeProblem(level, ctx.getClickedPos(), plant);
        if (problem != null) {
            PondPlantLife.tell(ctx.getPlayer(), level, problem);
            return null;
        }
        return defaultBlockState();
    }

    @Override
    protected void entityInside(BlockState s, Level level, BlockPos pos, Entity entity, net.minecraft.world.entity.InsideBlockEffectApplier effectApplier, boolean pastEdges) {
        super.entityInside(s, level, pos, entity, effectApplier, pastEdges);
        if (level instanceof ServerLevel && entity instanceof Boat) level.destroyBlock(pos, true, entity);
    }

    @Override
    protected boolean isRandomlyTicking(BlockState s) {
        return true;
    }

    @Override
    protected void randomTick(BlockState s, ServerLevel level, BlockPos pos, RandomSource random) {
        if (!s.canSurvive(level, pos)) { // M85 (5): a plant left on ice by an older version comes off
            level.destroyBlock(pos, true);
            return;
        }
        PondPlantLife.randomTick(level, pos, s, random);
    }

    @Override
    protected List<ItemStack> getDrops(BlockState s, LootParams.Builder params) {
        return List.of(new ItemStack(this));
    }

    @Override
    public boolean isValidBonemealTarget(LevelReader level, BlockPos pos, BlockState state) {
        return state.canSurvive(level, pos); // M85 (5): not on ice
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
