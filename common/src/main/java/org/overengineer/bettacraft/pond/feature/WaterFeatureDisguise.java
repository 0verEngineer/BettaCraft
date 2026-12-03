package org.overengineer.bettacraft.pond.feature;

import javax.annotation.Nullable;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockState;
import org.overengineer.bettacraft.BettaCraft;
import org.overengineer.bettacraft.config.Feature;
import org.overengineer.bettacraft.config.Features;
import org.overengineer.bettacraft.plumbing.PipeCovers;

/**
 * M74 follow-up: a water spout or waterfall stone takes the look of a block (any stone, planks, bricks, also of other mods): a
 * right-click with the block item puts it on (one is used up, not in creative); another block swaps it and gives the old one back;
 * the pipe wrench or a sneak-click with an empty hand takes it off; breaking the feature drops it. The shape stays ours, the model
 * draws it with that block's textures face by face ({@code client.model.WaterFeatureModel}). Only full, opaque, solid blocks
 * without a block entity and not of this mod ({@link #fits}). Feature {@code ponds.waterFeatureDisguise}.
 */
public final class WaterFeatureDisguise {
    private WaterFeatureDisguise() {}

    /** Whether a feature of this block may be disguised (the spout and the waterfall stone; the fountain stands free in the pond). */
    public static boolean supports(BlockState state) {
        return state.getBlock() instanceof WaterFeatureBlock b && b.kind() != WaterFeatureKind.FOUNTAIN;
    }

    /**
     * Whether {@code s} may be a disguise: a pipe cover ({@link PipeCovers#fits}: a full cube drawn by its model, no block entity, no
     * fluid) that is also opaque (no glass, leaves, ice) and not of this mod.
     */
    public static boolean fits(BlockState s) {
        if (!PipeCovers.fits(s) || !s.canOcclude()) return false;
        return !BettaCraft.MOD_ID.equals(BuiltInRegistries.BLOCK.getKey(s.getBlock()).getNamespace());
    }

    /** The disguise a held item would give, or null (no block item). */
    @Nullable
    public static BlockState of(ItemStack stack) {
        return !stack.isEmpty() && stack.getItem() instanceof BlockItem bi ? bi.getBlock().defaultBlockState() : null;
    }

    /**
     * The use of an item on a spout or waterfall stone: the wrench takes a disguise off, a fitting block puts one on (null: the item
     * does what it always does, e.g. a block that does not fit is placed against the feature).
     */
    @Nullable
    public static ItemInteractionResult use(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player) {
        if (!supports(state) || !(level.getBlockEntity(pos) instanceof WaterFeatureBlockEntity be)) return null;
        if (stack.getItem() instanceof org.overengineer.bettacraft.plumbing.PipeWrenchItem) {
            if (be.disguise() == null) return null;
            if (!level.isClientSide) give(level, pos, player, remove(level, pos));
            return ItemInteractionResult.sidedSuccess(level.isClientSide);
        }
        BlockState d = of(stack);
        if (d == null || !fits(d)) return null;
        if (d.equals(be.disguise())) return ItemInteractionResult.CONSUME; // already that block: nothing used up
        if (apply(level, pos, d, stack, player) && !level.isClientSide && !player.getAbilities().instabuild) stack.shrink(1);
        return ItemInteractionResult.sidedSuccess(level.isClientSide);
    }

    /** A sneak-click with an empty hand: takes the disguise off (false: none on). */
    public static boolean takeOff(Level level, BlockPos pos, Player player) {
        if (!(level.getBlockEntity(pos) instanceof WaterFeatureBlockEntity be) || be.disguise() == null) return false;
        if (!level.isClientSide) give(level, pos, player, remove(level, pos));
        return true;
    }

    /**
     * Puts the disguise {@code d} on the feature at {@code pos}, keeping one {@code from}; one already on comes off first (to the
     * player, or dropped). Public for the GameTests.
     */
    public static boolean apply(Level level, BlockPos pos, BlockState d, ItemStack from, @Nullable Player player) {
        if (!Features.enabled(Feature.POND_FEATURE_DISGUISE)) {
            if (player != null) player.displayClientMessage(Component.translatable("message.bettacraft.feature_off").withStyle(ChatFormatting.GOLD), true);
            return false;
        }
        if (!supports(level.getBlockState(pos)) || !(level.getBlockEntity(pos) instanceof WaterFeatureBlockEntity be) || !fits(d)) return false;
        if (level.isClientSide) return true;
        ItemStack old = be.disguise() != null ? be.disguiseItem().copy() : ItemStack.EMPTY;
        be.setDisguise(d, from);
        give(level, pos, player, old);
        SoundType st = d.getSoundType();
        level.playSound(null, pos, st.getPlaceSound(), SoundSource.BLOCKS, (st.getVolume() + 1) / 2, st.getPitch() * 0.8F);
        return true;
    }

    /** Takes the disguise off the feature at {@code pos}; returns the item it came from (empty without one). Public for the GameTests. */
    public static ItemStack remove(Level level, BlockPos pos) {
        if (!(level.getBlockEntity(pos) instanceof WaterFeatureBlockEntity be) || be.disguise() == null) return ItemStack.EMPTY;
        BlockState d = be.disguise();
        ItemStack out = be.disguiseItem().copy();
        be.setDisguise(null, ItemStack.EMPTY);
        SoundType st = d.getSoundType();
        level.playSound(null, pos, st.getBreakSound(), SoundSource.BLOCKS, (st.getVolume() + 1) / 2, st.getPitch() * 0.8F);
        return out;
    }

    /** Gives {@code it} to the player (creative: nothing) or drops it at {@code pos}. */
    static void give(Level level, BlockPos pos, @Nullable Player player, ItemStack it) {
        if (it.isEmpty()) return;
        if (player != null) {
            if (player.getAbilities().instabuild) return;
            if (!player.addItem(it)) player.drop(it, false);
        } else {
            Block.popResource(level, pos, it);
        }
    }

    /** What breaking the feature gives besides itself: the item its disguise came from. */
    public static void addDrops(java.util.List<ItemStack> drops, @Nullable net.minecraft.world.level.block.entity.BlockEntity be) {
        if (be instanceof WaterFeatureBlockEntity f && f.disguise() != null && !f.disguiseItem().isEmpty()) drops.add(f.disguiseItem().copy());
    }
}
