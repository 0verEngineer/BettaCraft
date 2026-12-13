package org.overengineer.bettacraft.gametest;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestAssertException;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import org.overengineer.bettacraft.BettaCraft;
import org.overengineer.bettacraft.config.Feature;
import org.overengineer.bettacraft.config.Features;
import org.overengineer.bettacraft.registry.ModItems;
import org.overengineer.bettacraft.tank.TankBlock;
import org.overengineer.bettacraft.tank.TankBlockEntity;
import org.overengineer.bettacraft.tank.TankMultiblock;
import org.overengineer.bettacraft.tank.TankSeparation;

/**
 * M80: two equal tanks side by side. A tank block placed (sneaking, through the player's own path) with the key "Do not join
 * tanks" held joins none of its neighbours; the tank grows on from it with blocks placed normally; a block placed against both
 * tanks joins only one; the separation survives the chunk unloading and loading; breaking the block lets a new one join; the
 * switch {@code features.equipment.separateTanks} off makes the key do nothing.
 */
@GameTestHolder(BettaCraft.MOD_ID)
@PrefixGameTestTemplate(false)
public final class SeparateTanksGameTests {
    private static final String EMPTY = "empty_32x10x32";

    private SeparateTanksGameTests() {}

    /**
     * Places a tank block at absolute {@code pos} like a sneaking player with the tank in the hand: a click on the top of the
     * block below (stone or a tank block), with the key held or not.
     */
    static void place(ServerLevel level, ServerPlayer sp, BlockPos pos, boolean held) {
        BlockPos below = pos.below();
        if (level.getBlockState(below).isAir()) level.setBlockAndUpdate(below, Blocks.STONE.defaultBlockState());
        TankSeparation.setHeld(sp, held);
        try {
            sp.setShiftKeyDown(true);
            ItemStack stack = new ItemStack(ModItems.TANK.get());
            sp.setItemInHand(InteractionHand.MAIN_HAND, stack);
            sp.gameMode.useItemOn(sp, level, stack, InteractionHand.MAIN_HAND,
                    new BlockHitResult(Vec3.atCenterOf(below).add(0, 0.5, 0), Direction.UP, below, false));
        } finally {
            TankSeparation.setHeld(sp, false);
            sp.setShiftKeyDown(false);
        }
        if (TankMultiblock.getBE(level, pos) == null) throw new GameTestAssertException("no tank block placed at " + pos);
    }

    static TankBlockEntity controller(ServerLevel level, BlockPos pos) {
        TankBlockEntity c = TankMultiblock.getController(level, pos);
        if (c == null) throw new GameTestAssertException("no tank at " + pos);
        return c;
    }

    private static void check(boolean ok, String what) {
        if (!ok) throw new GameTestAssertException(what);
    }

    private static void remove(ServerPlayer sp) {
        sp.getServer().getPlayerList().remove(sp);
    }

    /** Two 2 x 2 x 2 tanks of the same glass right next to each other: the wall of the second placed with the key, the rest normally. */
    @GameTest(template = EMPTY, timeoutTicks = 100)
    public static void twoEqualTanksSideBySideStaySeparate(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        ServerPlayer sp = MockPlayers.serverPlayer(h);
        try {
            BlockPos a = h.absolutePos(new BlockPos(4, 2, 4));
            // tank A: x 0..1, normally; tank B: x 2..3, its wall (x 2) with the key, its back (x 3) normally
            for (int y = 0; y < 2; y++) for (int z = 0; z < 2; z++) for (int x = 0; x < 2; x++) place(level, sp, a.offset(x, y, z), false);
            for (int y = 0; y < 2; y++) for (int z = 0; z < 2; z++) place(level, sp, a.offset(2, y, z), true);
            for (int y = 0; y < 2; y++) for (int z = 0; z < 2; z++) place(level, sp, a.offset(3, y, z), false);
            TankBlockEntity ca = controller(level, a), cb = controller(level, a.offset(2, 0, 0));
            check(ca != cb, "the two tanks are one");
            check(ca.getTank().memberCount() == 8 && cb.getTank().memberCount() == 8,
                    "8 + 8 blocks: " + ca.getTank().memberCount() + " + " + cb.getTank().memberCount());
            for (int y = 0; y < 2; y++)
                for (int z = 0; z < 2; z++) {
                    BlockPos wall = a.offset(2, y, z);
                    check(controller(level, a.offset(3, y, z)) == cb, "the back of B belongs to B at " + wall);
                    check((TankMultiblock.getBE(level, wall).separatedFaces() & TankSeparation.bit(Direction.WEST)) != 0, "the wall block faces A apart at " + wall);
                    check(!level.getBlockState(wall).getValue(TankBlock.CONNECTION.get(Direction.WEST)), "a glass wall between the tanks (B) at " + wall);
                    check(!level.getBlockState(wall.west()).getValue(TankBlock.CONNECTION.get(Direction.EAST)), "a glass wall between the tanks (A) at " + wall);
                }
            // a block put on top of both (over A's and B's wall) joins one of them, never both
            place(level, sp, a.offset(1, 2, 0), false);
            place(level, sp, a.offset(2, 2, 0), false);
            check(controller(level, a) != controller(level, a.offset(2, 0, 0)), "a block over both made them one");
            h.succeed();
        } finally {
            remove(sp);
        }
    }

    /** A block put down with the key next to a tank, then broken and put down normally: it joins the tank. */
    @GameTest(template = EMPTY, timeoutTicks = 100)
    public static void breakingTheSeparatedBlockLetsItJoin(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        ServerPlayer sp = MockPlayers.serverPlayer(h);
        try {
            BlockPos a = h.absolutePos(new BlockPos(4, 2, 4));
            place(level, sp, a, false);
            place(level, sp, a.east(), false);
            place(level, sp, a.east(2), true);
            check(controller(level, a) != controller(level, a.east(2)), "the block placed with the key joined");
            check(controller(level, a).getTank().memberCount() == 2, "the tank keeps its 2 blocks");
            level.destroyBlock(a.east(2), false);
            check(TankMultiblock.getBE(level, a.east(2)) == null, "the block is gone");
            check(controller(level, a).getTank().memberCount() == 2, "the tank is unchanged by the break");
            place(level, sp, a.east(2), false);
            check(controller(level, a) == controller(level, a.east(2)) && controller(level, a).getTank().memberCount() == 3,
                    "placed again normally it joins (" + controller(level, a).getTank().memberCount() + " blocks)");
            check(TankMultiblock.getBE(level, a.east(2)).separatedFaces() == 0, "no separation left");
            h.succeed();
        } finally {
            remove(sp);
        }
    }

    /** {@code features.equipment.separateTanks} off: the key does nothing, the block joins. */
    @GameTest(template = EMPTY, batch = "bettacraft_m80_separate_off", timeoutTicks = 100)
    public static void separateTanksSwitchedOff(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        boolean was = Features.own(Feature.SEPARATE_TANKS);
        ServerPlayer sp = MockPlayers.serverPlayer(h);
        try {
            Features.set(Feature.SEPARATE_TANKS, false);
            BlockPos a = h.absolutePos(new BlockPos(4, 2, 4));
            place(level, sp, a, false);
            place(level, sp, a.east(), true);
            check(controller(level, a) == controller(level, a.east()), "with the switch off the key keeps nothing apart");
            check(TankMultiblock.getBE(level, a.east()).separatedFaces() == 0, "no separation is marked");
            h.succeed();
        } finally {
            Features.set(Feature.SEPARATE_TANKS, was);
            remove(sp);
        }
    }

    // ------------------------------------------------------------------ the chunk unloads and loads

    private static void force(ServerLevel level, BlockPos min, boolean on) {
        ChunkPos a = new ChunkPos(min), b = new ChunkPos(min.offset(4, 0, 2));
        for (int x = a.x; x <= b.x; x++) for (int z = a.z; z <= b.z; z++) level.setChunkForced(x, z, on);
    }

    private static final long MIN_WAIT_NANOS = 60_000_000_000L;

    private static void await(GameTestHelper h, int max, long start, java.util.function.BooleanSupplier done, String what, Runnable then) {
        if (done.getAsBoolean()) {
            then.run();
            return;
        }
        if (max <= 0) {
            if (System.nanoTime() - start >= MIN_WAIT_NANOS) throw new GameTestAssertException("timed out: " + what);
            try {
                Thread.sleep(20);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
        }
        h.runAfterDelay(1, () -> await(h, max - 1, start, done, what, then));
    }

    /**
     * An L-shaped tank A and a block B put down with the key against it (3000 blocks away, the chunk forced by the test): after the
     * chunk unloaded and loaded again B is still its own tank with its marked face, and a block placed against both A and B
     * joins only A.
     */
    @GameTest(template = EMPTY, batch = "bettacraft_m80_separate_reload", timeoutTicks = 20000)
    public static void separatedBlockStaysApartAfterReload(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        BlockPos min = h.absolutePos(new BlockPos(2, 2, 2)).offset(3000, 0, 0);
        ServerPlayer sp = MockPlayers.serverPlayer(h);
        force(level, min, true);
        await(h, 2400, System.nanoTime(), () -> level.isPositionEntityTicking(min) && level.isPositionEntityTicking(min.offset(4, 0, 2)), "the far chunks load", () -> {
            // A: (0,0,0), (1,0,0), (1,0,1); B: (2,0,0) with the key
            place(level, sp, min, false);
            place(level, sp, min.offset(1, 0, 0), false);
            place(level, sp, min.offset(1, 0, 1), false);
            place(level, sp, min.offset(2, 0, 0), true);
            check(controller(level, min) != controller(level, min.offset(2, 0, 0)), "B joined A");
            ChunkPos cp = new ChunkPos(min);
            force(level, min, false);
            await(h, 1200, System.nanoTime(), () -> !level.hasChunk(cp.x, cp.z), "the chunk unloads", () -> {
                force(level, min, true);
                await(h, 600, System.nanoTime(), () -> level.isPositionEntityTicking(min) && TankMultiblock.getController(level, min) != null
                        && TankMultiblock.getController(level, min.offset(2, 0, 0)) != null, "the tanks come back", () ->
                        // past the orphan check of the loaded blocks (40 ticks)
                        h.runAfterDelay(60, () -> {
                            try {
                                TankBlockEntity ca = controller(level, min), cb = controller(level, min.offset(2, 0, 0));
                                check(ca != cb, "after loading B is part of A");
                                check(ca.getTank().memberCount() == 3 && cb.getTank().memberCount() == 1, "3 + 1 blocks after loading: "
                                        + ca.getTank().memberCount() + " + " + cb.getTank().memberCount());
                                check((TankMultiblock.getBE(level, min.offset(2, 0, 0)).separatedFaces() & TankSeparation.bit(Direction.WEST)) != 0,
                                        "B's marked face was not saved");
                                // (2,0,1) touches B (north) and A (west): placed normally it joins A only
                                place(level, sp, min.offset(2, 0, 1), false);
                                TankBlockEntity cc = controller(level, min.offset(2, 0, 1));
                                check(cc == controller(level, min) && controller(level, min) != controller(level, min.offset(2, 0, 0)),
                                        "a block against both joined " + (cc == controller(level, min.offset(2, 0, 0)) ? "B" : "both"));
                                h.succeed();
                            } finally {
                                force(level, min, false);
                                remove(sp);
                            }
                        }));
            });
        });
    }
}
