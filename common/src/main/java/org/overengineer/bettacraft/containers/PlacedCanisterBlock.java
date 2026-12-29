package org.overengineer.bettacraft.containers;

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
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemUtils;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.level.gameevent.GameEvent;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.overengineer.bettacraft.config.Feature;
import org.overengineer.bettacraft.config.Features;
import org.overengineer.bettacraft.registry.ModItems;

/**
 * M84.2 (F20 d): a water canister set down as a small block (sneak + right-click a block with it). Right-click it with an empty glass
 * bottle: a bottle of its water; with a bottle of water (its kind, or any when it is empty): poured into it; an empty bucket takes a
 * bucket's worth (plain or salt water), a water or sea water bucket is poured in. Empty hand: what it holds; sneaking: picked up.
 * Broken, it drops the canister with its water. One kind of water at a time; no bottle, bucket or canister is made or lost.
 */
public class PlacedCanisterBlock extends BaseEntityBlock {
    public static final MapCodec<PlacedCanisterBlock> CODEC = simpleCodec(PlacedCanisterBlock::new);
    public static final DirectionProperty FACING = BlockStateProperties.HORIZONTAL_FACING;
    private static final VoxelShape SHAPE_NS = box(4, 0, 5, 12, 14, 11), SHAPE_EW = box(5, 0, 4, 11, 14, 12);

    public PlacedCanisterBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH));
    }

    @Override
    protected MapCodec<? extends BaseEntityBlock> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) {
        b.add(FACING);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext ctx) {
        return defaultBlockState().setValue(FACING, ctx.getHorizontalDirection().getOpposite());
    }

    @Override
    protected RenderShape getRenderShape(BlockState state) {
        return RenderShape.MODEL;
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return state.getValue(FACING).getAxis() == Direction.Axis.Z ? SHAPE_NS : SHAPE_EW;
    }

    @Override
    public Item asItem() {
        return ModItems.WATER_CANISTER.get();
    }

    @Override
    public ItemStack getCloneItemStack(LevelReader level, BlockPos pos, BlockState state) {
        return level.getBlockEntity(pos) instanceof PlacedCanisterBlockEntity be ? be.asItem() : new ItemStack(ModItems.WATER_CANISTER.get());
    }

    /** What a stack does at a placed canister (shared with the GameTests): the stack the hand holds afterwards, or null: nothing. */
    @Nullable
    public static ItemStack use(PlacedCanisterBlockEntity be, ItemStack stack, Player player) {
        int mb = be.water();
        WaterFill.Kind kind = be.kind();
        if (stack.is(Items.GLASS_BOTTLE)) {
            if (mb < CanisterBottleRecipe.BOTTLE_MB) return tell(player, "message.bettacraft.placed_canister.empty_now");
            be.set(mb - CanisterBottleRecipe.BOTTLE_MB, kind);
            return ItemUtils.createFilledResult(stack, player, WaterFill.bottle(kind));
        }
        WaterFill.Kind bottle = WaterFill.bottleKind(stack);
        if (bottle != null) {
            if (mb > 0 && bottle != kind) return other(player, kind);
            if (mb + CanisterBottleRecipe.BOTTLE_MB > WaterCanisterItem.CAPACITY) return tell(player, "message.bettacraft.water_canister.full");
            be.set(mb + CanisterBottleRecipe.BOTTLE_MB, bottle);
            return ItemUtils.createFilledResult(stack, player, new ItemStack(Items.GLASS_BOTTLE));
        }
        if (stack.is(Items.BUCKET)) {
            if (mb < WaterCanisterItem.PORTION) return tell(player, "message.bettacraft.placed_canister.empty_now");
            Item full = kind == WaterFill.Kind.PLAIN ? Items.WATER_BUCKET : kind == WaterFill.Kind.SALT ? ModItems.SEA_WATER_BUCKET.get() : null;
            if (full == null) return tell(player, "message.bettacraft.placed_canister.no_swamp_bucket");
            be.set(mb - WaterCanisterItem.PORTION, kind);
            return ItemUtils.createFilledResult(stack, player, new ItemStack(full));
        }
        WaterFill.Kind bucket = stack.is(Items.WATER_BUCKET) ? WaterFill.Kind.PLAIN : stack.is(ModItems.SEA_WATER_BUCKET.get()) ? WaterFill.Kind.SALT : null;
        if (bucket != null) {
            if (mb > 0 && bucket != kind) return other(player, kind);
            if (mb + WaterCanisterItem.PORTION > WaterCanisterItem.CAPACITY) return tell(player, "message.bettacraft.water_canister.full");
            be.set(mb + WaterCanisterItem.PORTION, bucket);
            return ItemUtils.createFilledResult(stack, player, new ItemStack(Items.BUCKET));
        }
        return null;
    }

    @Nullable
    private static ItemStack tell(Player player, String key) {
        player.displayClientMessage(Component.translatable(key).withStyle(ChatFormatting.GOLD), true);
        return null;
    }

    @Nullable
    private static ItemStack other(Player player, WaterFill.Kind kind) {
        player.displayClientMessage(Component.translatable("message.bettacraft.water_canister.other_water", Component.translatable(kind.key()))
                .withStyle(ChatFormatting.GOLD), true);
        return null;
    }

    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
        if (!Features.enabled(Feature.CANISTER_BOTTLES) || !(level.getBlockEntity(pos) instanceof PlacedCanisterBlockEntity be))
            return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        boolean known = stack.is(Items.GLASS_BOTTLE) || stack.is(Items.BUCKET) || stack.is(Items.WATER_BUCKET) || stack.is(ModItems.SEA_WATER_BUCKET.get())
                || WaterFill.bottleKind(stack) != null;
        if (!known) return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        if (level.isClientSide) return ItemInteractionResult.SUCCESS;
        int before = be.water();
        ItemStack after = use(be, stack, player);
        if (after == null) return ItemInteractionResult.CONSUME;
        player.setItemInHand(hand, after);
        boolean filled = be.water() > before;
        level.playSound(null, pos, filled ? SoundEvents.BOTTLE_EMPTY : SoundEvents.BOTTLE_FILL, SoundSource.BLOCKS, 1.0F, 1.0F);
        level.gameEvent(player, filled ? GameEvent.FLUID_PLACE : GameEvent.FLUID_PICKUP, pos);
        content(player, be);
        return ItemInteractionResult.CONSUME;
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!(level.getBlockEntity(pos) instanceof PlacedCanisterBlockEntity be)) return InteractionResult.PASS;
        if (level.isClientSide) return InteractionResult.SUCCESS;
        if (player.isShiftKeyDown()) {
            // picked up with its water (the block is gone before the item exists: never two)
            ItemStack item = be.asItem();
            level.removeBlock(pos, false);
            if (!player.getInventory().add(item)) player.drop(item, false);
            level.playSound(null, pos, SoundEvents.ARMOR_EQUIP_IRON.value(), SoundSource.BLOCKS, 0.6F, 1.2F);
            return InteractionResult.CONSUME;
        }
        content(player, be);
        return InteractionResult.CONSUME;
    }

    private static void content(Player player, PlacedCanisterBlockEntity be) {
        player.displayClientMessage((be.water() > 0 ? Component.translatable("tooltip.bettacraft.water_canister.content", Component.translatable(be.kind().key()),
                String.valueOf(be.water()), String.valueOf(WaterCanisterItem.CAPACITY))
                : Component.translatable("tooltip.bettacraft.water_canister.empty", String.valueOf(WaterCanisterItem.CAPACITY))).withStyle(ChatFormatting.AQUA), true);
    }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new PlacedCanisterBlockEntity(pos, state);
    }

    @Override
    protected boolean isPathfindable(BlockState state, net.minecraft.world.level.pathfinder.PathComputationType type) {
        return false;
    }
}
