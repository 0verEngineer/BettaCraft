package org.overengineer.bettacraft.gametest;

import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import org.overengineer.bettacraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import org.overengineer.bettacraft.gametest.framework.GameTestHolder;
import org.overengineer.bettacraft.gametest.framework.PrefixGameTestTemplate;
import org.overengineer.bettacraft.BettaCraft;
import org.overengineer.bettacraft.config.Feature;
import org.overengineer.bettacraft.config.Features;
import org.overengineer.bettacraft.pond.feature.WaterFeatureBlock;
import org.overengineer.bettacraft.pond.feature.WaterFeatureBlockEntity;
import org.overengineer.bettacraft.pond.feature.WaterFeatureDisguise;
import org.overengineer.bettacraft.registry.ModBlocks;
import org.overengineer.bettacraft.registry.ModItems;

/**
 * M74 follow-up GameTests: the disguise of a water spout and a waterfall stone (put on with a block, swapped, taken off with the
 * wrench or a sneak-click with an empty hand, dropped when broken, saved and synced, refused blocks, creative, the switch
 * {@code features.ponds.waterFeatureDisguise}) and the notch of a cascade's lower waterfall stone (both orders of placing, opened by
 * a block above it, closed when the upper stone goes).
 */
@GameTestHolder(BettaCraft.MOD_ID)
@PrefixGameTestTemplate(false)
public final class WaterFeatureDisguiseGameTests {
    private static final String EMPTY = "empty_32x10x32";

    private WaterFeatureDisguiseGameTests() {}

    private static ServerPlayer player(GameTestHelper h, boolean creative) {
        ServerPlayer p = MockPlayers.serverPlayer(h);
        p.getAbilities().instabuild = creative;
        p.getInventory().clearContent();
        return p;
    }

    /** A right-click on {@code pos} like a player's: block first, then the item. */
    private static InteractionResult click(ServerPlayer p, BlockPos pos, Direction face) {
        Vec3 hit = Vec3.atCenterOf(pos).add(Vec3.atLowerCornerOf(face.getUnitVec3i()).scale(0.5));
        return p.gameMode.useItemOn(p, p.level(), p.getMainHandItem(), InteractionHand.MAIN_HAND, new BlockHitResult(hit, face, pos, false));
    }

    private static WaterFeatureBlockEntity be(GameTestHelper h, BlockPos rel) {
        return h.getBlockEntity(rel, WaterFeatureBlockEntity.class);
    }

    private static BlockState fall(Direction f) {
        return ModBlocks.WATERFALL_STONE.get().defaultBlockState().setValue(WaterFeatureBlock.FACING, f);
    }

    /** Stone bricks on a waterfall stone, swapped for deepslate bricks, off with the wrench, andesite on, off by a sneak-click; drops. */
    @GameTest(template = EMPTY, timeoutTicks = 100)
    public static void waterFeatureDisguiseOnSwapOff(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        BlockPos rel = new BlockPos(4, 2, 4);
        h.setBlock(rel, fall(Direction.NORTH));
        BlockPos pos = h.absolutePos(rel);
        ServerPlayer p = player(h, false);
        try {
            p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.STONE_BRICKS, 4));
            click(p, pos, Direction.UP);
            h.assertTrue(Blocks.STONE_BRICKS.defaultBlockState().equals(be(h, rel).disguise()), "stone bricks on: " + be(h, rel).disguise());
            h.assertTrue(p.getMainHandItem().getCount() == 3, "one used: " + p.getMainHandItem());
            h.assertTrue(h.getBlockState(rel).is(ModBlocks.WATERFALL_STONE.get()), "still the waterfall stone (its shape stays)");
            click(p, pos, Direction.UP);
            h.assertTrue(p.getMainHandItem().getCount() == 3, "the same block again: nothing used");
            // another block swaps it and gives the old one back
            p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.DEEPSLATE_BRICKS, 2));
            click(p, pos, Direction.UP);
            h.assertTrue(Blocks.DEEPSLATE_BRICKS.defaultBlockState().equals(be(h, rel).disguise()), "swapped: " + be(h, rel).disguise());
            h.assertTrue(p.getMainHandItem().getCount() == 1 && p.getInventory().countItem(Items.STONE_BRICKS) == 1,
                    "one deepslate brick used, the stone brick back: " + p.getInventory().countItem(Items.STONE_BRICKS));
            // the wrench takes it off
            p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ModItems.PIPE_WRENCH.get()));
            click(p, pos, Direction.UP);
            h.assertTrue(be(h, rel).disguise() == null && p.getInventory().countItem(Items.DEEPSLATE_BRICKS) == 1, "off with the wrench, the deepslate brick back");
            // andesite on, then a sneak-click with an empty hand
            p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.ANDESITE, 1));
            click(p, pos, Direction.NORTH);
            h.assertTrue(Blocks.ANDESITE.defaultBlockState().equals(be(h, rel).disguise()) && p.getMainHandItem().isEmpty(), "andesite on");
            p.setShiftKeyDown(true);
            click(p, pos, Direction.UP);
            p.setShiftKeyDown(false);
            h.assertTrue(be(h, rel).disguise() == null && p.getInventory().countItem(Items.ANDESITE) == 1, "off by a sneak-click, the andesite back");
            // the spout too; breaking drops the spout and its oak planks
            BlockPos srel = new BlockPos(8, 2, 4);
            h.setBlock(srel, ModBlocks.WATER_SPOUT.get().defaultBlockState());
            BlockPos spos = h.absolutePos(srel);
            h.assertTrue(WaterFeatureDisguise.apply(level, spos, Blocks.OAK_PLANKS.defaultBlockState(), new ItemStack(Items.OAK_PLANKS), null), "oak planks on the spout");
            List<ItemStack> drops = Block.getDrops(level.getBlockState(spos), level, spos, level.getBlockEntity(spos));
            h.assertTrue(drops.size() == 2 && drops.stream().anyMatch(s -> s.is(Items.OAK_PLANKS)) && drops.stream().anyMatch(s -> s.is(ModItems.WATER_SPOUT.get())),
                    "drops of a disguised spout: " + drops);
            // the fountain takes none
            BlockPos frel = new BlockPos(12, 2, 4);
            h.setBlock(frel, ModBlocks.GARDEN_FOUNTAIN.get().defaultBlockState());
            h.assertFalse(WaterFeatureDisguise.apply(level, h.absolutePos(frel), Blocks.STONE.defaultBlockState(), new ItemStack(Items.STONE), null), "no disguise on a fountain");
        } finally {
            p.level().getServer().getPlayerList().remove(p);
        }
        h.succeed();
    }

    /** Glass, leaves, a chest, a slab, a torch and our own blocks are refused (the item stays a block to place). */
    @GameTest(template = EMPTY, timeoutTicks = 100)
    public static void waterFeatureDisguiseRefusesBlocks(GameTestHelper h) {
        for (Block b : List.of(Blocks.GLASS, Blocks.OAK_LEAVES, Blocks.CHEST, Blocks.STONE_SLAB, Blocks.TORCH, Blocks.ICE, Blocks.FURNACE,
                ModBlocks.WATERFALL_STONE.get(), ModBlocks.FILTER_PIPE_BUNDLE.get())) {
            h.assertFalse(WaterFeatureDisguise.fits(b.defaultBlockState()), "refused: " + b);
        }
        for (Block b : List.of(Blocks.STONE, Blocks.ANDESITE, Blocks.DEEPSLATE_BRICKS, Blocks.OAK_PLANKS, Blocks.OAK_LOG, Blocks.BRICKS)) {
            h.assertTrue(WaterFeatureDisguise.fits(b.defaultBlockState()), "fits: " + b);
        }
        BlockPos rel = new BlockPos(4, 2, 4);
        h.setBlock(rel, fall(Direction.NORTH));
        ServerPlayer p = player(h, false);
        try {
            p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.GLASS, 4));
            click(p, h.absolutePos(rel), Direction.EAST);
            h.assertTrue(be(h, rel).disguise() == null, "no glass disguise");
            h.assertTrue(h.getBlockState(rel.east()).is(Blocks.GLASS), "the glass is placed beside it as usual");
        } finally {
            p.level().getServer().getPlayerList().remove(p);
        }
        h.succeed();
    }

    /** In creative nothing is used up; saved and loaded, and in the update tag. */
    @GameTest(template = EMPTY, timeoutTicks = 100)
    public static void waterFeatureDisguiseCreativeAndSaved(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        BlockPos rel = new BlockPos(4, 2, 4);
        h.setBlock(rel, ModBlocks.WATER_SPOUT.get().defaultBlockState());
        BlockPos pos = h.absolutePos(rel);
        ServerPlayer p = player(h, true);
        try {
            p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.MOSSY_COBBLESTONE, 5));
            click(p, pos, Direction.UP);
            h.assertTrue(Blocks.MOSSY_COBBLESTONE.defaultBlockState().equals(be(h, rel).disguise()), "on in creative");
            h.assertTrue(p.getMainHandItem().getCount() == 5, "creative: nothing used: " + p.getMainHandItem());
        } finally {
            p.level().getServer().getPlayerList().remove(p);
        }
        WaterFeatureBlockEntity be = be(h, rel);
        CompoundTag upd = be.getUpdateTag(level.registryAccess());
        h.assertTrue(upd.contains("disguise"), "synced: " + upd);
        CompoundTag saved = be.saveWithFullMetadata(level.registryAccess());
        WaterFeatureBlockEntity copy = new WaterFeatureBlockEntity(pos, h.getBlockState(rel));
        copy.loadWithComponents(org.overengineer.bettacraft.util.NbtCompat.input(level.registryAccess(), saved));
        h.assertTrue(Blocks.MOSSY_COBBLESTONE.defaultBlockState().equals(copy.disguise()) && copy.disguiseItem().is(Items.MOSSY_COBBLESTONE),
                "saved and loaded: " + copy.disguise() + " " + copy.disguiseItem());
        h.succeed();
    }

    /** {@code features.ponds.waterFeatureDisguise} off: no new disguise; one already on stays and comes off (own batch). */
    @GameTest(template = EMPTY, batch = "bettacraft_water_feature_disguise_off", timeoutTicks = 100)
    public static void waterFeatureDisguiseSwitchOff(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        boolean on = Features.own(Feature.POND_FEATURE_DISGUISE);
        BlockPos rel = new BlockPos(4, 2, 4), other = new BlockPos(8, 2, 4);
        h.setBlock(rel, fall(Direction.NORTH));
        h.setBlock(other, fall(Direction.NORTH));
        try {
            h.assertTrue(WaterFeatureDisguise.apply(level, h.absolutePos(other), Blocks.BRICKS.defaultBlockState(), new ItemStack(Items.BRICKS), null), "on while switched on");
            Features.set(Feature.POND_FEATURE_DISGUISE, false);
            h.assertFalse(WaterFeatureDisguise.apply(level, h.absolutePos(rel), Blocks.STONE.defaultBlockState(), new ItemStack(Items.STONE), null), "off: refused");
            h.assertTrue(be(h, rel).disguise() == null, "no disguise");
            h.assertTrue(Blocks.BRICKS.defaultBlockState().equals(be(h, other).disguise()), "the one already on stays");
            h.assertTrue(WaterFeatureDisguise.remove(level, h.absolutePos(other)).is(Items.BRICKS), "and comes off");
        } finally {
            Features.set(Feature.POND_FEATURE_DISGUISE, on);
        }
        h.succeed();
    }

    private static boolean notch(GameTestHelper h, BlockPos rel) {
        return h.getBlockState(rel).getValue(WaterFeatureBlock.NOTCH);
    }

    /**
     * A cascade's lower stone has a notch: the upper one placed after it or before it, up to four blocks higher; a block on the lower
     * stone, another facing or the upper stone gone close it.
     */
    @GameTest(template = EMPTY, timeoutTicks = 100)
    public static void waterfallCascadeNotch(GameTestHelper h) {
        BlockPos low = new BlockPos(4, 2, 4), up = new BlockPos(4, 3, 5);
        h.setBlock(low, fall(Direction.NORTH));
        h.assertFalse(notch(h, low), "alone: no notch");
        h.setBlock(up, fall(Direction.NORTH));
        h.assertTrue(notch(h, low), "upper placed after: notch");
        h.assertFalse(notch(h, up), "the upper stone has none");
        h.setBlock(up, Blocks.AIR.defaultBlockState());
        h.assertFalse(notch(h, low), "upper gone: closed");
        // the other order: the upper first
        BlockPos low2 = new BlockPos(10, 2, 4), up2 = new BlockPos(10, 4, 5);
        h.setBlock(up2, fall(Direction.NORTH));
        h.setBlock(low2, fall(Direction.NORTH));
        h.assertTrue(notch(h, low2), "lower placed after, two blocks below: notch");
        // a block on the lower stone stops the water: no notch; gone again: notch
        h.setBlock(low2.above(), Blocks.STONE.defaultBlockState());
        h.assertFalse(notch(h, low2), "a block in between: closed");
        h.setBlock(low2.above(), Blocks.AIR.defaultBlockState());
        h.assertTrue(notch(h, low2), "free again: notch");
        // turned the other way, or too high: none
        h.setBlock(up2, fall(Direction.EAST));
        h.assertFalse(notch(h, low2), "the upper stone faces east: closed");
        BlockPos low3 = new BlockPos(16, 2, 4), up3 = new BlockPos(16, 7, 5);
        h.setBlock(up3, fall(Direction.NORTH));
        h.setBlock(low3, fall(Direction.NORTH));
        h.assertFalse(notch(h, low3), "five blocks higher: no cascade, no notch");
        // broken (not removed by the test helper): the notch closes too
        h.setBlock(up, fall(Direction.NORTH));
        h.assertTrue(notch(h, low), "again: notch");
        h.getLevel().destroyBlock(h.absolutePos(up), true);
        h.assertFalse(notch(h, low), "upper broken: closed");
        h.succeed();
    }
}
