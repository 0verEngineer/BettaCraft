package org.overengineer.bettacraft.food;

import com.mojang.serialization.MapCodec;
import javax.annotation.Nullable;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.level.gameevent.GameEvent;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.overengineer.bettacraft.config.Feature;
import org.overengineer.bettacraft.config.Features;
import org.overengineer.bettacraft.registry.ModBlockEntities;
import org.overengineer.bettacraft.registry.ModBlocks;

/**
 * M79.6: up to four culture jars ({@link CultureItem}: infusoria, artemia, rotifers, phytoplankton, green water, crickets, fruit
 * flies, mixed) set down on the top of a block with sneak + right-click, arranged like candles ({@link CultureJarsLayout}). They
 * ripen there by the rules of the item ({@link CultureJarsBlockEntity}); a right-click takes out the jar under the cursor (ripe:
 * its food), hoppers below take the ripe ones. No item of its own; breaking it drops the jars.
 */
public class CultureJarsBlock extends BaseEntityBlock implements org.overengineer.bettacraft.util.BlockRemoval {
    public static final int MAX_JARS = CultureJarsLayout.MAX;
    public static final IntegerProperty JARS = IntegerProperty.create("jars", 1, MAX_JARS);
    private static final VoxelShape[] SHAPES = new VoxelShape[MAX_JARS + 1];

    static {
        SHAPES[0] = Shapes.empty();
        for (int n = 1; n <= MAX_JARS; n++) {
            VoxelShape s = Shapes.empty();
            for (int i = 0; i < n; i++) {
                double[] c = CultureJarsLayout.center(n, i);
                double r = CultureJarsLayout.RADIUS;
                s = Shapes.or(s, box(c[0] - r, 0, c[1] - r, c[0] + r, CultureJarsLayout.HEIGHT, c[1] + r));
            }
            SHAPES[n] = s.optimize();
        }
    }

    public CultureJarsBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(JARS, 1));
    }

    @Override
    protected MapCodec<? extends BaseEntityBlock> codec() {
        return simpleCodec(CultureJarsBlock::new);
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) {
        b.add(JARS);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPES[state.getValue(JARS)];
    }

    /** The jars are drawn by their renderer (one model per kind, ripe or not). */
    @Override
    protected RenderShape getRenderShape(BlockState state) {
        return RenderShape.INVISIBLE;
    }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new CultureJarsBlockEntity(pos, state);
    }

    @Nullable
    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        return level.isClientSide() ? null : createTickerHelper(type, ModBlockEntities.CULTURE_JARS.get(), CultureJarsBlockEntity::serverTick);
    }

    @Override
    protected boolean canSurvive(BlockState state, LevelReader level, BlockPos pos) {
        return supports(level, pos.below());
    }

    /** A block the jars can stand on: a firm middle (a post) or a firm rim (a hopper, which takes the ripe jars out). */
    public static boolean supports(LevelReader level, BlockPos below) {
        return Block.canSupportCenter(level, below, Direction.UP)
                || level.getBlockState(below).isFaceSturdy(level, below, Direction.UP, net.minecraft.world.level.block.SupportType.RIGID);
    }

    @Override
    protected BlockState updateShape(BlockState state, LevelReader level, net.minecraft.world.level.ScheduledTickAccess tickAccess, BlockPos pos, Direction dir,
                                     BlockPos neighbourPos, BlockState neighbour, net.minecraft.util.RandomSource random) {
        return dir == Direction.DOWN && !canSurvive(state, level, pos) ? Blocks.AIR.defaultBlockState()
                : super.updateShape(state, level, tickAccess, pos, dir, neighbourPos, neighbour, random);
    }

    /** A right-click with anything in hand (not sneaking) takes out a jar too ({@link #useWithoutItem}). */
    @Override
    protected InteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand,
                                              BlockHitResult hit) {
        return InteractionResult.TRY_WITH_EMPTY_HAND;
    }

    /** Takes out the jar under the cursor: its culture as it is, or its food when it is ripe. */
    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!(level.getBlockEntity(pos) instanceof CultureJarsBlockEntity be) || be.jars().isEmpty()) return InteractionResult.PASS;
        if (level.isClientSide()) return InteractionResult.SUCCESS;
        Vec3 at = hit.getLocation();
        int i = CultureJarsLayout.pick(be.jars().size(), (at.x - pos.getX()) * 16.0, (at.z - pos.getZ()) * 16.0);
        ItemStack out = be.takeOut(i);
        if (!out.isEmpty()) {
            if (!player.getInventory().add(out)) player.drop(out, false);
            level.playSound(null, pos, SoundEvents.BOTTLE_FILL, SoundSource.BLOCKS, 0.6F, 1.3F);
            level.gameEvent(player, GameEvent.BLOCK_CHANGE, pos);
        }
        return InteractionResult.CONSUME;
    }

    @Override
    public void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean moving) { // M52b: BlockRemoval
        if (!state.is(newState.getBlock()) && level.getBlockEntity(pos) instanceof CultureJarsBlockEntity be) be.dropContents(level, pos);
    }

    @Override
    public ItemStack getCloneItemStack(LevelReader level, BlockPos pos, BlockState state, boolean includeData) {
        if (level.getBlockEntity(pos) instanceof CultureJarsBlockEntity be && !be.jars().isEmpty())
            return new ItemStack(be.jars().getFirst().culture().getItem());
        return ItemStack.EMPTY;
    }

    @Override
    protected boolean hasAnalogOutputSignal(BlockState state) {
        return true;
    }

    /** The number of ripe jars times 3 (four ripe jars: 12). */
    @Override
    protected int getAnalogOutputSignal(BlockState state, Level level, BlockPos pos, Direction direction) {
        return level.getBlockEntity(pos) instanceof CultureJarsBlockEntity be ? be.ripeCount() * 3 : 0;
    }

    /**
     * Sneak + right-click with a culture on the top of a block (or on a block of jars) puts one jar down; null when this is no such
     * click (the item does what it did before). Not with the feature off, not in water, not on a block without a firm middle.
     */
    @Nullable
    public static InteractionResult place(UseOnContext ctx) {
        Player player = ctx.getPlayer();
        ItemStack stack = ctx.getItemInHand();
        if (player == null || !player.isSecondaryUseActive() || !(stack.getItem() instanceof CultureItem)) return null;
        if (!Features.enabled(Feature.CULTURE_JARS)) return null;
        Level level = ctx.getLevel();
        BlockPos clicked = ctx.getClickedPos();
        BlockState there = level.getBlockState(clicked);
        BlockPos target;
        if (there.getBlock() instanceof CultureJarsBlock || (there.canBeReplaced() && there.getFluidState().isEmpty())) target = clicked;
        else if (ctx.getClickedFace() == Direction.UP) target = clicked.above();
        else return null;
        BlockState at = level.getBlockState(target);
        boolean adding = at.getBlock() instanceof CultureJarsBlock;
        if (adding) {
            if (at.getValue(JARS) >= MAX_JARS) {
                if (!level.isClientSide()) player.displayClientMessage(Component.translatable("message.bettacraft.culture_jars.full", MAX_JARS)
                        .withStyle(ChatFormatting.GOLD), true);
                return InteractionResult.FAIL;
            }
        } else if (!at.canBeReplaced() || !at.getFluidState().isEmpty() || !supports(level, target.below())) {
            return null;
        }
        if (!level.mayInteract(player, target) || !player.mayUseItemAt(target, ctx.getClickedFace(), stack)) return null;
        if (level.isClientSide()) return InteractionResult.SUCCESS;
        if (!adding) level.setBlock(target, ModBlocks.CULTURE_JARS.get().defaultBlockState(), Block.UPDATE_ALL);
        if (!(level.getBlockEntity(target) instanceof CultureJarsBlockEntity be) || !be.add(stack.copyWithCount(1), level.getGameTime())) {
            return InteractionResult.FAIL;
        }
        stack.consume(1, player);
        if (be.jars().size() >= MAX_JARS) org.overengineer.bettacraft.progression.Progress.award(player, org.overengineer.bettacraft.progression.Progress.CULTURE_JARS);
        level.playSound(null, target, SoundEvents.GLASS_PLACE, SoundSource.BLOCKS, 0.8F, 1.2F);
        level.gameEvent(player, GameEvent.BLOCK_PLACE, target);
        return InteractionResult.CONSUME;
    }
}
