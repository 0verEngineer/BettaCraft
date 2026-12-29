package org.overengineer.bettacraft.containers;

import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.component.TooltipDisplay;
import java.util.function.Consumer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BucketItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BucketPickup;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.gameevent.GameEvent;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.overengineer.bettacraft.config.Feature;
import org.overengineer.bettacraft.config.Features;
import org.overengineer.bettacraft.registry.ModDataComponents;
import org.overengineer.bettacraft.tank.TankBlock;
import org.overengineer.bettacraft.tank.TankBlockEntity;
import org.overengineer.bettacraft.tank.TankInhabitants;
import org.overengineer.bettacraft.tank.TankInteractions;
import org.overengineer.bettacraft.tank.TankMultiblock;

/**
 * M84.2 (F4, note of the user): the water canister of stainless steel and plastic holds two buckets of water. Right-click on water
 * fills a bucket's worth (as a bucket takes it: a single water block is used up), plain water also in a swamp and at sea; sneaking
 * there fills swamp water or salt water, as with a glass bottle ({@link WaterFill}). Right-click on a tank pours a bucket's worth in
 * (salt water salts it), on another block it places the water like a bucket. One kind of water at a time.
 */
public class WaterCanisterItem extends Item {
    public static final int CAPACITY = 2000, PORTION = 1000;

    public WaterCanisterItem(Properties properties) {
        super(properties);
    }

    public static int water(ItemStack s) {
        Integer mb = s.get(ModDataComponents.CANISTER_MB.get());
        return mb == null ? 0 : Mth.clamp(mb, 0, CAPACITY);
    }

    public static WaterFill.Kind kind(ItemStack s) {
        Integer k = s.get(ModDataComponents.CANISTER_KIND.get());
        WaterFill.Kind[] all = WaterFill.Kind.values();
        return k == null || k < 0 || k >= all.length ? WaterFill.Kind.PLAIN : all[k];
    }

    public static void set(ItemStack s, int mb, WaterFill.Kind kind) {
        if (mb <= 0) {
            s.remove(ModDataComponents.CANISTER_MB.get());
            s.remove(ModDataComponents.CANISTER_KIND.get());
            return;
        }
        s.set(ModDataComponents.CANISTER_MB.get(), Math.min(CAPACITY, mb));
        s.set(ModDataComponents.CANISTER_KIND.get(), kind.ordinal());
    }

    /** Fills at water (the block under the crosshair). */
    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (!Features.enabled(Feature.PLAIN_WATER)) return InteractionResult.PASS;
        Vec3 eye = player.getEyePosition();
        Vec3 end = eye.add(player.getViewVector(1.0F).scale(player.blockInteractionRange()));
        BlockHitResult hit = level.clip(new ClipContext(eye, end, ClipContext.Block.OUTLINE, ClipContext.Fluid.SOURCE_ONLY, player));
        if (hit.getType() != HitResult.Type.BLOCK) return InteractionResult.PASS;
        BlockPos pos = hit.getBlockPos();
        BlockState state = level.getBlockState(pos);
        if (state.getBlock() instanceof TankBlock || !level.getFluidState(pos).is(FluidTags.WATER) || !level.getFluidState(pos).isSource())
            return InteractionResult.PASS;
        if (!level.mayInteract(player, pos) || !(state.getBlock() instanceof BucketPickup pickup)) return InteractionResult.FAIL;
        WaterFill.Kind kind = WaterFill.kind(level, pos, player.isShiftKeyDown());
        int have = water(stack);
        if (have > 0 && kind(stack) != kind) {
            if (!level.isClientSide()) player.displayClientMessage(Component.translatable("message.bettacraft.water_canister.other_water",
                    Component.translatable(kind(stack).key())).withStyle(ChatFormatting.GOLD), true);
            return InteractionResult.FAIL;
        }
        if (have + PORTION > CAPACITY) {
            if (!level.isClientSide()) player.displayClientMessage(Component.translatable("message.bettacraft.water_canister.full"), true);
            return InteractionResult.FAIL;
        }
        if (level.isClientSide()) return InteractionResult.SUCCESS;
        if (pickup.pickupBlock(player, level, pos, state).isEmpty()) return InteractionResult.FAIL;
        set(stack, have + PORTION, kind);
        level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.BUCKET_FILL, SoundSource.PLAYERS, 1.0F, 1.0F);
        level.gameEvent(player, GameEvent.FLUID_PICKUP, pos);
        player.displayClientMessage(Component.translatable("message.bettacraft.water_canister.filled", Component.translatable(kind.key()),
                String.valueOf(water(stack)), String.valueOf(CAPACITY)), true);
        return InteractionResult.SUCCESS;
    }

    /** Pours a bucket's worth into a tank, or places it as water on another block. */
    @Override
    public InteractionResult useOn(UseOnContext ctx) {
        ItemStack stack = ctx.getItemInHand();
        Player player = ctx.getPlayer();
        Level level = ctx.getLevel();
        if (player == null || !Features.enabled(Feature.PLAIN_WATER)) return InteractionResult.PASS;
        // M84.2 (F20 d): sneaking sets it down as a block (not at water: there sneaking fills swamp or salt water)
        if (player.isShiftKeyDown() && Features.enabled(Feature.CANISTER_BOTTLES) && !(level.getBlockState(ctx.getClickedPos()).getBlock() instanceof TankBlock)
                && !aimsAtWater(level, player)) {
            InteractionResult placed = place(ctx);
            if (placed != InteractionResult.PASS) return placed;
        }
        // empty: it fills at water (use); aimed at water, use fills first
        if (water(stack) < PORTION) return InteractionResult.PASS;
        BlockPos pos = ctx.getClickedPos();
        if (level.getBlockState(pos).getBlock() instanceof TankBlock) {
            if (level.isClientSide()) return InteractionResult.SUCCESS;
            return pourIntoTank((ServerLevel) level, pos, player, stack);
        }
        if (level.isClientSide()) return InteractionResult.SUCCESS;
        BlockHitResult hit = new BlockHitResult(ctx.getClickLocation(), ctx.getClickedFace(), pos, ctx.isInside());
        BlockPos at = level.getBlockState(pos).canBeReplaced() ? pos : pos.relative(ctx.getClickedFace());
        if (!level.mayInteract(player, at) || !player.mayUseItemAt(at, ctx.getClickedFace(), stack)) return InteractionResult.FAIL;
        if (((BucketItem) Items.WATER_BUCKET).emptyContents(player, level, at, hit)) {
            set(stack, water(stack) - PORTION, kind(stack));
            return InteractionResult.CONSUME;
        }
        return InteractionResult.FAIL;
    }

    /** Whether the player looks at a water source (the canister fills there) before any block. */
    private static boolean aimsAtWater(Level level, Player player) {
        Vec3 eye = player.getEyePosition();
        Vec3 end = eye.add(player.getViewVector(1.0F).scale(player.blockInteractionRange()));
        BlockHitResult hit = level.clip(new ClipContext(eye, end, ClipContext.Block.OUTLINE, ClipContext.Fluid.ANY, player));
        return hit.getType() == HitResult.Type.BLOCK && !level.getFluidState(hit.getBlockPos()).isEmpty();
    }

    /** M84.2 (F20 d): the canister set down as a block with its water (the item is gone once the block is there). */
    private static InteractionResult place(UseOnContext ctx) {
        var bctx = new net.minecraft.world.item.context.BlockPlaceContext(ctx);
        Level level = ctx.getLevel();
        Player player = ctx.getPlayer();
        BlockPos at = bctx.getClickedPos();
        if (!bctx.canPlace() || !level.getFluidState(at).isEmpty()) return InteractionResult.PASS;
        BlockState state = org.overengineer.bettacraft.registry.ModBlocks.PLACED_CANISTER.get().getStateForPlacement(bctx);
        if (state == null || !state.canSurvive(level, at) || !level.isUnobstructed(state, at, net.minecraft.world.phys.shapes.CollisionContext.empty()))
            return InteractionResult.PASS;
        if (level.isClientSide()) return InteractionResult.SUCCESS;
        if (player != null && (!level.mayInteract(player, at) || !player.mayUseItemAt(at, ctx.getClickedFace(), ctx.getItemInHand()))) return InteractionResult.FAIL;
        ItemStack stack = ctx.getItemInHand();
        if (!level.setBlock(at, state, net.minecraft.world.level.block.Block.UPDATE_ALL)) return InteractionResult.FAIL;
        if (level.getBlockEntity(at) instanceof PlacedCanisterBlockEntity be) be.set(water(stack), kind(stack));
        level.playSound(null, at, SoundEvents.METAL_PLACE, SoundSource.BLOCKS, 1.0F, 1.0F);
        level.gameEvent(player, GameEvent.BLOCK_PLACE, at);
        if (player == null || !player.getAbilities().instabuild) stack.shrink(1);
        return InteractionResult.CONSUME;
    }

    public static InteractionResult pourIntoTank(ServerLevel level, BlockPos pos, Player player, ItemStack stack) {
        TankBlockEntity c = TankMultiblock.getController(level, pos);
        if (c == null) return InteractionResult.CONSUME;
        var t = c.getTank();
        if (!TankInhabitants.canModify(player, t)) {
            player.displayClientMessage(Component.translatable("message.bettacraft.tank.locked"), true);
            return InteractionResult.CONSUME;
        }
        if (org.overengineer.bettacraft.terrarium.WaterLimit.blocks(level, c, PORTION)) {
            org.overengineer.bettacraft.terrarium.WaterLimit.tell(level, c, player);
            return InteractionResult.CONSUME;
        }
        if (t.waterMb() + PORTION > t.capacityMb()) {
            player.displayClientMessage(Component.translatable("message.bettacraft.tank.full"), true);
            return InteractionResult.CONSUME;
        }
        TankInteractions.changeWater(level, c, PORTION, kind(stack) == WaterFill.Kind.SALT ? org.overengineer.bettacraft.tank.Salinity.SEA : 0.0F);
        t.setFillMark(t.waterMb()); // M84.2 (F5 a): filled by hand
        if (!player.getAbilities().instabuild) set(stack, water(stack) - PORTION, kind(stack));
        level.playSound(null, pos, org.overengineer.bettacraft.registry.ModSounds.TANK_FILL.get(), SoundSource.BLOCKS, 1.0F, 1.0F);
        level.gameEvent(player, GameEvent.FLUID_PLACE, pos);
        return InteractionResult.CONSUME;
    }

    @Override
    public boolean isBarVisible(ItemStack stack) {
        return water(stack) > 0;
    }

    @Override
    public int getBarWidth(ItemStack stack) {
        return Math.round(13.0F * water(stack) / CAPACITY);
    }

    @Override
    public int getBarColor(ItemStack stack) {
        return switch (kind(stack)) {
            case SWAMP -> 0x6E8A3A;
            case SALT -> 0x3AB0E8;
            default -> 0x4A80FF;
        };
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay tooltipDisplay, Consumer<Component> tooltipAdder, TooltipFlag flag) {
        List<Component> tooltip = new org.overengineer.bettacraft.util.SinkList<>(tooltipAdder);
        int mb = water(stack);
        tooltip.add((mb > 0 ? Component.translatable("tooltip.bettacraft.water_canister.content", Component.translatable(kind(stack).key()),
                String.valueOf(mb), String.valueOf(CAPACITY)) : Component.translatable("tooltip.bettacraft.water_canister.empty", String.valueOf(CAPACITY)))
                .withStyle(ChatFormatting.AQUA));
        tooltip.add(Component.translatable("tooltip.bettacraft.water_canister.use").withStyle(ChatFormatting.GRAY));
        if (Features.enabled(Feature.CANISTER_BOTTLES))
            tooltip.add(Component.translatable("tooltip.bettacraft.water_canister.bottles").withStyle(ChatFormatting.GRAY)); // M84.2 (F20)
    }
}
