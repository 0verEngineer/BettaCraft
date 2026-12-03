package org.overengineer.bettacraft.pond.feature;

import com.mojang.serialization.MapCodec;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import javax.annotation.Nullable;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.SimpleWaterloggedBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.overengineer.bettacraft.plumbing.PipeConnectable;
import org.overengineer.bettacraft.plumbing.PipeNetwork;
import org.overengineer.bettacraft.registry.ModBlockEntities;

/**
 * M74 ({@code features.ponds.waterFeatures}): a water feature of a pond ({@link WaterFeatureKind}): the spout, the waterfall stone
 * and the fountain. {@link #FACING}: where its water goes (the spout and the waterfall stone; the fountain ignores it). Pipes join
 * it on its pipe sides ({@link WaterFeatureKind#pipeSide}); the pond pump feeds it through a line at a side with the role "water
 * feature", or a multiblock filter of the pond through its outlet ({@link PondWaterFeatures}). Waterloggable (the fountain stands
 * in the pond). Shows its water only while it runs (its block entity, synced).
 */
public class WaterFeatureBlock extends BaseEntityBlock implements PipeConnectable, SimpleWaterloggedBlock, org.overengineer.bettacraft.util.BlockRemoval, org.overengineer.bettacraft.util.BlockTooltip {
    public static final EnumProperty<Direction> FACING = BlockStateProperties.HORIZONTAL_FACING;
    public static final BooleanProperty WATERLOGGED = BlockStateProperties.WATERLOGGED;
    /**
     * M74: a waterfall stone that another one feeds from behind and above (a cascade) has a notch in its back rim, so the upper sheet
     * falls through into its channel. A connection state like a fence's, set from the neighbours ({@link #notchFor}).
     */
    public static final BooleanProperty NOTCH = BooleanProperty.create("notch");

    private final WaterFeatureKind kind;
    private final MapCodec<WaterFeatureBlock> codec;
    private final Map<Direction, VoxelShape> shapes = new EnumMap<>(Direction.class), notched = new EnumMap<>(Direction.class);

    public WaterFeatureBlock(WaterFeatureKind kind, Properties properties) {
        super(properties);
        this.kind = kind;
        this.codec = simpleCodec(p -> new WaterFeatureBlock(kind, p));
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(WATERLOGGED, false).setValue(NOTCH, false));
        for (Direction d : Direction.Plane.HORIZONTAL) {
            shapes.put(d, shape(kind, d, false));
            notched.put(d, shape(kind, d, true));
        }
    }

    public WaterFeatureKind kind() {
        return kind;
    }

    @Override
    protected MapCodec<? extends BaseEntityBlock> codec() {
        return codec;
    }

    /** The boxes of a north-facing feature (sixteenths), turned to {@code d}; {@code notch}: a waterfall stone with its back rim cut. */
    static VoxelShape shape(WaterFeatureKind kind, Direction d, boolean notch) {
        double[][] boxes = switch (kind) {
            case SPOUT -> new double[][]{{3, 2, 10, 13, 14, 16}, {4, 3, 4, 12, 12, 10}, {6, 5, 1, 10, 9, 4}};
            case WATERFALL -> notch
                    ? new double[][]{{0, 0, 0, 16, 10, 16}, {0, 10, 11, 3, 14, 16}, {13, 10, 11, 16, 14, 16}, {0, 10, 0, 2, 13, 11}, {14, 10, 0, 16, 13, 11}}
                    : new double[][]{{0, 0, 0, 16, 10, 16}, {0, 10, 11, 16, 14, 16}, {0, 10, 0, 2, 13, 11}, {14, 10, 0, 16, 13, 11}};
            case FOUNTAIN -> new double[][]{{2, 0, 2, 14, 4, 14}, {6, 4, 6, 10, 11, 10}, {7, 11, 7, 9, 13, 9}};
        };
        VoxelShape out = Shapes.empty();
        for (double[] b : boxes) {
            net.minecraft.world.phys.Vec3 a = WaterFeatureKind.at(new net.minecraft.world.phys.Vec3(b[0] / 16, b[1] / 16, b[2] / 16), d);
            net.minecraft.world.phys.Vec3 c = WaterFeatureKind.at(new net.minecraft.world.phys.Vec3(b[3] / 16, b[4] / 16, b[5] / 16), d);
            out = Shapes.or(out, Shapes.box(Math.min(a.x, c.x), b[1] / 16, Math.min(a.z, c.z), Math.max(a.x, c.x), b[4] / 16, Math.max(a.z, c.z)));
        }
        return out.optimize();
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext ctx) {
        return (state.getValue(NOTCH) ? notched : shapes).get(state.getValue(FACING));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) {
        b.add(FACING, WATERLOGGED, NOTCH);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext ctx) {
        Direction f = ctx.getHorizontalDirection();
        // a spout set against a wall faces out of the wall
        if (kind == WaterFeatureKind.SPOUT && ctx.getClickedFace().getAxis().isHorizontal()) f = ctx.getClickedFace();
        boolean water = ctx.getLevel().getFluidState(ctx.getClickedPos()).getType() == Fluids.WATER;
        BlockState s = defaultBlockState().setValue(FACING, f).setValue(WATERLOGGED, water);
        return s.setValue(NOTCH, notchFor(ctx.getLevel(), ctx.getClickedPos(), s));
    }

    /**
     * M74: whether the waterfall stone {@code state} at {@code pos} gets a notch: a waterfall stone facing the same way stands behind it
     * and up to {@link WaterFeatureKind#CASCADE_DROP} higher, with only air between its lip and this stone (its water falls here).
     */
    public static boolean notchFor(net.minecraft.world.level.LevelReader level, BlockPos pos, BlockState state) {
        if (!(state.getBlock() instanceof WaterFeatureBlock b) || b.kind != WaterFeatureKind.WATERFALL) return false;
        Direction f = state.getValue(FACING);
        for (int k = 1; k <= WaterFeatureKind.CASCADE_DROP; k++) {
            BlockPos above = pos.above(k);
            if (!level.hasChunkAt(above) || !level.getBlockState(above).isAir()) return false; // the water would stop on that block
            BlockState u = level.getBlockState(above.relative(f.getOpposite()));
            if (u.getBlock() instanceof WaterFeatureBlock ub && ub.kind == WaterFeatureKind.WATERFALL && u.getValue(FACING) == f) return true;
        }
        return false;
    }

    /** M74: sets the notch of the waterfall stone at {@code pos} as its neighbours want it (no update of other neighbours). */
    static void refreshNotch(Level level, BlockPos pos) {
        BlockState s = level.getBlockState(pos);
        if (!(s.getBlock() instanceof WaterFeatureBlock)) return;
        boolean n = notchFor(level, pos, s);
        if (s.getValue(NOTCH) != n) level.setBlock(pos, s.setValue(NOTCH, n), Block.UPDATE_CLIENTS);
    }

    /** M74: after a waterfall stone came or went at {@code pos} (facing {@code f}): the stone its water falls on looks at its notch again. */
    static void refreshBelowFront(Level level, BlockPos pos, Direction f) {
        BlockPos col = pos.relative(f);
        for (int dy = 0; dy <= WaterFeatureKind.CASCADE_DROP; dy++) {
            BlockPos q = col.below(dy);
            if (!level.hasChunkAt(q)) return;
            BlockState s = level.getBlockState(q);
            if (s.isAir()) continue;
            if (s.getBlock() instanceof WaterFeatureBlock) refreshNotch(level, q);
            return;
        }
    }

    @Override
    protected FluidState getFluidState(BlockState state) {
        return state.getValue(WATERLOGGED) ? Fluids.WATER.getSource(false) : super.getFluidState(state);
    }

    @Override
    protected BlockState updateShape(BlockState state, net.minecraft.world.level.LevelReader level, net.minecraft.world.level.ScheduledTickAccess tickAccess, BlockPos pos, Direction dir,
                                     BlockPos neighborPos, BlockState neighbor, net.minecraft.util.RandomSource random) {
        if (state.getValue(WATERLOGGED)) tickAccess.scheduleTick(pos, Fluids.WATER, Fluids.WATER.getTickDelay(level));
        // M74: the block above came or went (air between this stone and the one above it decides the notch)
        if (dir == Direction.UP && kind == WaterFeatureKind.WATERFALL) state = state.setValue(NOTCH, notchFor(level, pos, state));
        return super.updateShape(state, level, tickAccess, pos, dir, neighborPos, neighbor, random);
    }

    /** Not a path for mobs on land (it is no full block; they would try to walk through it). */
    @Override
    protected boolean isPathfindable(BlockState state, net.minecraft.world.level.pathfinder.PathComputationType type) {
        return type != net.minecraft.world.level.pathfinder.PathComputationType.LAND && super.isPathfindable(state, type);
    }

    @Override
    protected BlockState rotate(BlockState state, net.minecraft.world.level.block.Rotation rot) {
        return state.setValue(FACING, rot.rotate(state.getValue(FACING)));
    }

    @Override
    protected BlockState mirror(BlockState state, net.minecraft.world.level.block.Mirror mirror) {
        return state.rotate(mirror.getRotation(state.getValue(FACING)));
    }

    @Override
    protected RenderShape getRenderShape(BlockState state) {
        return RenderShape.MODEL;
    }

    @Override
    public boolean pipeConnects(BlockState state, Direction face) {
        return kind.pipeSide(state.getValue(FACING), face);
    }

    @Override
    protected void onPlace(BlockState state, Level level, BlockPos pos, BlockState old, boolean moving) {
        super.onPlace(state, level, pos, old, moving);
        if (!old.is(state.getBlock())) PipeNetwork.invalidate(level, pos);
        if (!level.isClientSide() && kind == WaterFeatureKind.WATERFALL && (!old.is(state.getBlock()) || old.getValue(FACING) != state.getValue(FACING))) {
            refreshNotch(level, pos); // M74: placed in front of and below a stone: notched
            refreshBelowFront(level, pos, state.getValue(FACING)); // and the stone its water falls on
            if (old.is(state.getBlock())) refreshBelowFront(level, pos, old.getValue(FACING)); // turned: the stone it fed before
        }
    }

    @Override
    public void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean moving) {
        if (!state.is(newState.getBlock())) {
            PipeNetwork.invalidate(level, pos);
            if (!level.isClientSide() && kind == WaterFeatureKind.WATERFALL) refreshBelowFront(level, pos, state.getValue(FACING)); // M74: its notch closes
        }
    }

    /** M74 follow-up: a block item disguises a spout or waterfall stone, the wrench takes the disguise off ({@link WaterFeatureDisguise}). */
    @Override
    protected net.minecraft.world.InteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, net.minecraft.world.entity.player.Player player,
            net.minecraft.world.InteractionHand hand, net.minecraft.world.phys.BlockHitResult hit) {
        net.minecraft.world.InteractionResult r = WaterFeatureDisguise.use(stack, state, level, pos, player);
        return r != null ? r : super.useItemOn(stack, state, level, pos, player, hand, hit);
    }

    /** M74 follow-up: a sneak-click with an empty hand takes the disguise off. */
    @Override
    protected net.minecraft.world.InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, net.minecraft.world.entity.player.Player player,
            net.minecraft.world.phys.BlockHitResult hit) {
        if (player.isSecondaryUseActive() && WaterFeatureDisguise.supports(state) && WaterFeatureDisguise.takeOff(level, pos, player))
            return net.minecraft.world.InteractionResult.SUCCESS;
        return super.useWithoutItem(state, level, pos, player, hit);
    }

    /** Itself from the loot table, and the block its disguise came from. */
    @Override
    protected List<ItemStack> getDrops(BlockState state, net.minecraft.world.level.storage.loot.LootParams.Builder params) {
        List<ItemStack> out = new java.util.ArrayList<>(super.getDrops(state, params));
        WaterFeatureDisguise.addDrops(out, params.getOptionalParameter(net.minecraft.world.level.storage.loot.parameters.LootContextParams.BLOCK_ENTITY));
        return out;
    }

    @Override
    public void appendHoverText(ItemStack stack, net.minecraft.world.item.Item.TooltipContext ctx, net.minecraft.world.item.component.TooltipDisplay display,
                                java.util.function.Consumer<Component> tooltip, TooltipFlag flag) {
        tooltip.accept(Component.translatable("tooltip.bettacraft." + id() + ".usage").withStyle(ChatFormatting.DARK_GRAY));
    }

    /** The registry name ({@code water_spout}, {@code waterfall_stone}, {@code garden_fountain}). */
    public String id() {
        return id(kind);
    }

    public static String id(WaterFeatureKind kind) {
        return switch (kind) {
            case SPOUT -> "water_spout";
            case WATERFALL -> "waterfall_stone";
            case FOUNTAIN -> "garden_fountain";
        };
    }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new WaterFeatureBlockEntity(pos, state);
    }

    @Nullable
    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        return level.isClientSide() ? null : createTickerHelper(type, ModBlockEntities.WATER_FEATURE.get(), WaterFeatureBlockEntity::serverTick);
    }
}
