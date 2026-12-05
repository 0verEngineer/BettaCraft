package org.overengineer.bettacraft.tank.interior;

import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.EmptyBlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockState;
import org.overengineer.bettacraft.BettaCraft;
import org.overengineer.bettacraft.registry.ModBlocks;
import org.overengineer.bettacraft.registry.ModTags;

/**
 * Substrate per floor block (PLAN 7.2): shift + right-click with a block on an interior floor block gives the floor
 * the look of that block (no block is placed on top). It costs one block unless {@code interior.substrateCostsBlock}
 * is off; replacing or removing (shift + right-click with an empty hand) gives a paid block back. M75: a floor remembers
 * what it cost ({@link SubstrateCost}); the substrate trowel covers many floor blocks at once for a share of a block each.
 */
public final class Substrate {
    private Substrate() {}

    /** Whether the block can be a substrate: a full, opaque-ish model block without block entity, not blacklisted. */
    public static boolean isValid(Block block) {
        BlockState s = block.defaultBlockState();
        if (s.is(ModTags.ACTIVE_SOIL) && !(block instanceof EntityBlock)) return true; // M25 part d: the mod's own active soil
        if (block instanceof EntityBlock || BuiltInRegistries.BLOCK.getKey(block).getNamespace().equals(BettaCraft.MOD_ID)) return false;
        if (s.is(ModTags.SUBSTRATE_BLACKLIST) || s.getRenderShape() != RenderShape.MODEL) return false;
        return s.isCollisionShapeFullBlock(EmptyBlockGetter.INSTANCE, BlockPos.ZERO);
    }

    public static boolean isFloor(BlockState s) {
        return s.is(ModBlocks.INTERIOR_FLOOR.get());
    }

    /** M17: the substrate block entity at a floor position, only if the floor really shows a substrate (older worlds can hold stale ones). */
    @org.jetbrains.annotations.Nullable
    public static InteriorFloorBlockEntity active(net.minecraft.world.level.BlockGetter level, BlockPos pos) {
        BlockState s = level.getBlockState(pos);
        return isFloor(s) && s.getValue(InteriorFloorBlock.SUBSTRATE) && level.getBlockEntity(pos) instanceof InteriorFloorBlockEntity be ? be : null;
    }

    /** Handles a shift + right-click on a floor block. Returns true if it was consumed. */
    public static boolean use(ServerPlayer player, InteractionHand hand, BlockPos pos) {
        ServerLevel level = player.serverLevel();
        BlockState floor = level.getBlockState(pos);
        if (!isFloor(floor) || InteriorManager.regionAt(level.getServer(), pos) == null) return false;
        if (!InteriorManager.canBuild(player, pos)) {
            player.displayClientMessage(Component.translatable("message.bettacraft.tank.locked").withStyle(ChatFormatting.RED), true);
            return true;
        }
        ItemStack stack = player.getItemInHand(hand);
        if (stack.isEmpty()) {
            if (!floor.getValue(InteriorFloorBlock.SUBSTRATE)) return false;
            SubstrateCost.Refund refund = new SubstrateCost.Refund();
            clear(level, pos, refund);
            payOut(player, refund);
            return true;
        }
        if (!(stack.getItem() instanceof BlockItem bi)) return false;
        Block block = bi.getBlock();
        if (!isValid(block)) {
            player.displayClientMessage(Component.translatable("message.bettacraft.substrate.invalid", stack.getHoverName())
                    .withStyle(ChatFormatting.RED), true);
            return true;
        }
        BlockState substrate = block.defaultBlockState();
        if (floor.getValue(InteriorFloorBlock.SUBSTRATE) && level.getBlockEntity(pos) instanceof InteriorFloorBlockEntity be
                && be.substrate() == substrate) {
            return true; // already this substrate
        }
        boolean paid = SubstrateCost.costs() && !player.getAbilities().instabuild;
        SubstrateCost.Refund refund = new SubstrateCost.Refund();
        set(level, pos, substrate, paid ? 1 : 0, refund);
        if (paid) stack.shrink(1);
        org.overengineer.bettacraft.progression.Progress.award(player, org.overengineer.bettacraft.progression.Progress.SUBSTRATE);
        payOut(player, refund);
        SoundType sound = org.overengineer.bettacraft.platform.Platform.get().soundType(substrate, level, pos, player);
        level.playSound(null, pos, sound.getPlaceSound(), SoundSource.BLOCKS, (sound.getVolume() + 1) / 2, sound.getPitch() * 0.8F);
        return true;
    }

    /**
     * M75: gives a refund to the player: the whole blocks into the inventory (dropped when it is full), the shares of a block
     * left over as credit of a substrate trowel in the inventory ({@link org.overengineer.bettacraft.tank.interior.trowel.SubstrateTrowel#keepCredit});
     * without one they are lost (never more than the share of one floor block of each kind).
     */
    public static void payOut(ServerPlayer player, SubstrateCost.Refund refund) {
        if (refund.isEmpty()) return;
        org.overengineer.bettacraft.tank.interior.trowel.SubstrateTrowel.keepCredit(player, refund);
        for (ItemStack back : refund.whole()) {
            org.overengineer.bettacraft.containers.AnimalContainers.addOrDrop(player, back); // M76: never lost in a full creative inventory
        }
    }

    /** Sets the substrate of a floor block. Returns the whole paid block of the previous substrate (or empty; a share of a block is lost). */
    public static ItemStack set(ServerLevel level, BlockPos pos, BlockState substrate, boolean paid) {
        SubstrateCost.Refund refund = new SubstrateCost.Refund();
        set(level, pos, substrate, paid ? 1 : 0, refund);
        List<ItemStack> back = refund.whole();
        return back.isEmpty() ? ItemStack.EMPTY : back.getFirst();
    }

    /**
     * M75: sets the substrate of a floor block that cost {@code 1/costPer} of a block (0 = free); what the previous substrate
     * cost goes into {@code refund} (may be null: it is dropped).
     */
    public static void set(ServerLevel level, BlockPos pos, BlockState substrate, int costPer, @org.jetbrains.annotations.Nullable SubstrateCost.Refund refund) {
        BlockState floor = level.getBlockState(pos);
        BlockState before = null;
        if (floor.getValue(InteriorFloorBlock.SUBSTRATE) && level.getBlockEntity(pos) instanceof InteriorFloorBlockEntity old) {
            before = old.substrate();
            if (refund != null) refund.add(old.substrate().getBlock(), old.costUnits());
        }
        if (!floor.getValue(InteriorFloorBlock.SUBSTRATE)) {
            level.setBlock(pos, floor.setValue(InteriorFloorBlock.SUBSTRATE, true), Block.UPDATE_CLIENTS);
        }
        if (level.getBlockEntity(pos) instanceof InteriorFloorBlockEntity be) be.set(substrate, costPer);
        chemistry(level, pos, before, substrate); // M25
    }

    /** M25: the region's soil / limestone counts follow a substrate change. */
    private static void chemistry(ServerLevel level, BlockPos pos, @org.jetbrains.annotations.Nullable BlockState old, @org.jetbrains.annotations.Nullable BlockState neu) {
        InteriorRegion r = InteriorManager.regionAt(level.getServer(), pos);
        if (r != null) {
            r.equipment().onSubstrate(old, neu);
            InteriorRegions.get(level.getServer()).setDirty();
        }
    }

    /** Removes the substrate. Returns the whole paid block (or empty; a share of a block is lost: use {@link #clear(ServerLevel, BlockPos, SubstrateCost.Refund)}). */
    public static ItemStack clear(ServerLevel level, BlockPos pos) {
        SubstrateCost.Refund refund = new SubstrateCost.Refund();
        clear(level, pos, refund);
        List<ItemStack> back = refund.whole();
        return back.isEmpty() ? ItemStack.EMPTY : back.getFirst();
    }

    /** M75: removes the substrate; what it cost goes into {@code refund}. Returns whether there was one. */
    public static boolean clear(ServerLevel level, BlockPos pos, SubstrateCost.Refund refund) {
        BlockState floor = level.getBlockState(pos);
        if (!isFloor(floor) || !floor.getValue(InteriorFloorBlock.SUBSTRATE)) return false;
        if (level.getBlockEntity(pos) instanceof InteriorFloorBlockEntity be) {
            refund.add(be.substrate().getBlock(), be.costUnits());
            chemistry(level, pos, be.substrate(), null); // M25
        }
        level.setBlock(pos, floor.setValue(InteriorFloorBlock.SUBSTRATE, false), Block.UPDATE_CLIENTS);
        level.removeBlockEntity(pos); // M17: no stale (paid) substrate left behind
        return true;
    }
}
