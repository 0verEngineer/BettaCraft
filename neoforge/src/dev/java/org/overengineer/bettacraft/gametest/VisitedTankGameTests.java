package org.overengineer.bettacraft.gametest;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import org.overengineer.bettacraft.gametest.framework.GameTest;
import org.overengineer.bettacraft.gametest.framework.GameTestFailure;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.TicketType;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import org.overengineer.bettacraft.gametest.framework.GameTestHolder;
import org.overengineer.bettacraft.gametest.framework.PrefixGameTestTemplate;
import org.overengineer.bettacraft.BettaCraft;
import org.overengineer.bettacraft.equipment.AirPumpBlock;
import org.overengineer.bettacraft.equipment.DeviceSegmentBlock;
import org.overengineer.bettacraft.mixin.interior.ServerLevelEmptyTimeAccessor;
import org.overengineer.bettacraft.registry.ModBlocks;
import org.overengineer.bettacraft.registry.ModItems;
import org.overengineer.bettacraft.tank.TankBlockEntity;
import org.overengineer.bettacraft.tank.TankCare;
import org.overengineer.bettacraft.tank.TankEquipment;
import org.overengineer.bettacraft.tank.TankInteractions;
import org.overengineer.bettacraft.tank.TankMultiblock;
import org.overengineer.bettacraft.tank.TankPower;
import org.overengineer.bettacraft.tank.VisitedTankCare;
import org.overengineer.bettacraft.tank.interior.InteriorManager;
import org.overengineer.bettacraft.tank.interior.InteriorRegion;

/**
 * M79.5: air stones taken up and put down elsewhere while a player is in the tank's interior bubble again, and the care
 * of a tank goes on while players are inside. The user's case: air stones bubbled, were broken and placed elsewhere in
 * the interior, and stayed dead. A player in the interior is in another dimension: the tank's chunk was only held
 * loaded, not ticking, and a level without players stops ticking its block entities after 300 ticks, so the care (the
 * only thing that switches air stones on) stood still for the whole visit.
 * <p>
 * The tanks are built far from the GameTest area (its chunks are forced, they always tick), with a test ticket that
 * makes their chunk tick like a player standing next to it; when the player goes in, that ticket goes, as the player's
 * own does. Everything runs through real ticks and the player's own break and place; no care step is called directly.
 */
@GameTestHolder(BettaCraft.MOD_ID)
@PrefixGameTestTemplate(false)
public final class VisitedTankGameTests {
    private static final String EMPTY = "empty_32x10x32";
    private static final String BATCH = "bettacraft_m795_visited";
    /** Distance 1 = block ticking (level 32), like the chunks around a player. */
    private static final TicketType NEAR = new TicketType(TicketType.NO_TIMEOUT, TicketType.FLAG_LOADING | TicketType.FLAG_SIMULATION); // 1.21.11: not registered, not saved

    private VisitedTankGameTests() {}

    /** A one-block tank with water and an air pump far from the test area, in a chunk only {@link #NEAR} makes tick. */
    private record Setup(ServerLevel level, ChunkPos chunk, TankBlockEntity c, InteriorRegion r, BlockPos stone) {}

    private static Setup build(GameTestHelper h, ServerLevel level, int y) {
        BlockPos origin = h.absolutePos(BlockPos.ZERO);
        // 3000 blocks away: never loaded by another test; the chunk's middle, so the tank and its pump share one chunk
        ChunkPos chunk = new ChunkPos((origin.getX() >> 4) + 190, (origin.getZ() >> 4) + 190);
        level.getChunkSource().addTicketWithRadius(NEAR, chunk, 1);
        level.getChunk(chunk.x(), chunk.z()); // loads it now
        BlockPos base = new BlockPos(chunk.getMinBlockX() + 8, y, chunk.getMinBlockZ() + 8);
        for (BlockPos p : BlockPos.betweenClosed(base.offset(-2, -1, -2), base.offset(2, 3, 2))) level.setBlock(p, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
        for (BlockPos p : BlockPos.betweenClosed(base.offset(-2, -1, -2), base.offset(2, -1, 2))) level.setBlock(p, Blocks.STONE.defaultBlockState(), Block.UPDATE_ALL);
        level.setBlock(base, ModBlocks.TANK.get().defaultBlockState(), Block.UPDATE_ALL);
        TankMultiblock.onTankBlockAdded(level, base, null);
        TankBlockEntity c = TankMultiblock.getController(level, base);
        if (c == null) throw new GameTestFailure("tank did not form");
        TankInteractions.changeWater(level, c, c.getTank().capacityMb(), 0F);
        c.getTank().setWaterTemp(25F);
        c.getTank().setTargetTemp(25F);
        c.getTank().setWaterQuality(1F);
        level.setBlock(base.south(), ModBlocks.AIR_PUMP.get().defaultBlockState().setValue(AirPumpBlock.FACING, Direction.NORTH), Block.UPDATE_ALL);
        TankEquipment.invalidate(c);
        if (InteriorManager.interiorLevel(level.getServer()) == null) throw new GameTestFailure("no interior dimension");
        InteriorRegion r = InteriorManager.ensureRegion(level, c);
        // the first air stone, low in the water
        BlockPos stone = r.toWorld(4, 0, 4);
        interior(h).setBlock(stone, ModBlocks.AIR_STONE.get().defaultBlockState(), Block.UPDATE_ALL);
        return new Setup(level, chunk, c, r, stone);
    }

    /** The tank's controller now (a chunk that unloaded and loaded again has a new block entity). */
    private static TankBlockEntity ctl(Setup s) {
        TankBlockEntity c = TankMultiblock.getController(s.level(), s.c().getBlockPos());
        if (c == null) throw new GameTestFailure("the tank at " + s.c().getBlockPos() + " is not loaded");
        return c;
    }

    private static ServerLevel interior(GameTestHelper h) {
        return InteriorManager.interiorLevel(h.getLevel().getServer());
    }

    private static boolean active(GameTestHelper h, BlockPos p) {
        BlockState s = interior(h).getBlockState(p);
        return s.is(ModBlocks.AIR_STONE.get()) && s.getValue(DeviceSegmentBlock.ACTIVE);
    }

    /** The player's right-click with an air stone on the interior floor below {@code at}. */
    private static void placeStone(ServerPlayer p, ServerLevel in, BlockPos at) {
        ItemStack stack = new ItemStack(ModItems.AIR_STONE.get());
        p.setItemInHand(InteractionHand.MAIN_HAND, stack);
        BlockPos floor = at.below();
        p.gameMode.useItemOn(p, in, stack, InteractionHand.MAIN_HAND, new BlockHitResult(Vec3.atCenterOf(floor).add(0, 0.5, 0), Direction.UP, floor, false));
    }

    /**
     * The user's case: the stone bubbles while the player stands at the tank; the player goes in, the level is left
     * without players (single player) or without anyone near the tank (a server), the player breaks the stone and puts
     * it down elsewhere: it bubbles at once, the care goes on every 20 ticks (no double step, no catch-up burst), the
     * feeder on the tank is ticked along; after leaving it still bubbles.
     */
    private static void visit(GameTestHelper h, ServerLevel level, int y, boolean emptyLevel) {
        Setup s = build(h, level, y);
        level.setBlock(s.c().getBlockPos().above(), ModBlocks.FEEDER.get().defaultBlockState(), Block.UPDATE_ALL);
        ServerPlayer p = MockPlayers.serverPlayer(h);
        BlockPos moved = s.r().toWorld(11, 0, 11);
        long[] careBefore = {0}, devicesBefore = {0};
        List<Long> careTicks = new ArrayList<>();
        Runnable markEmpty = () -> {
            if (emptyLevel) ((ServerLevelEmptyTimeAccessor) level).bettacraft$setEmptyTime(Math.max(301, ((ServerLevelEmptyTimeAccessor) level).bettacraft$emptyTime()));
        };
        Runnable cleanup = () -> {
            if (InteriorManager.isInterior(p.level())) InteriorManager.leave(p);
            p.level().getServer().getPlayerList().remove(p);
            level.getChunkSource().removeTicketWithRadius(NEAR, s.chunk(), 1);
        };
        if (emptyLevel) ((ServerLevelEmptyTimeAccessor) level).bettacraft$setEmptyTime(0); // a player stood there until now
        TestGuards.atEnd(h, cleanup);
        h.startSequence()
                // the player stands at the tank: the care runs, the pump drives the stone
                .thenWaitUntil(() -> {
                    if (emptyLevel) ((ServerLevelEmptyTimeAccessor) level).bettacraft$setEmptyTime(0); // a player stands there: the level ticks
                    h.assertTrue(active(h, s.stone()) && TankCare.lastCareTick(ctl(s)) >= 0, "the first air stone bubbles while the tank ticks itself");
                })
                .thenExecute(() -> {
                    Vec3 front = Vec3.atBottomCenterOf(s.c().getBlockPos().west(2));
                    p.teleportTo(level, front.x, front.y, front.z, java.util.Set.of(), 0, 0, false);
                    InteriorManager.enter(p, s.c().getBlockPos());
                    h.assertTrue(InteriorManager.isInterior(p.level()), "the player is inside");
                    level.getChunkSource().removeTicketWithRadius(NEAR, s.chunk(), 1); // no player near the tank any more
                })
                .thenExecuteAfter(30, () -> { // the ticket levels have settled, the occupants are counted
                    markEmpty.run();
                    h.assertFalse(VisitedTankCare.ticksItself(level, s.c().getBlockPos()), "the level does not tick the tank itself now");
                    h.assertTrue(InteriorManager.occupiedRegions().contains(s.r().id()), "the region counts as occupied");
                    careBefore[0] = TankCare.lastCareTick(ctl(s));
                    devicesBefore[0] = VisitedTankCare.deviceTicks;
                    // the player breaks the bubbling stone and puts it down elsewhere, under water
                    p.gameMode.destroyBlock(s.stone());
                    h.assertTrue(interior(h).getBlockState(s.stone()).isAir(), "the stone was broken");
                    placeStone(p, interior(h), moved);
                    h.assertTrue(interior(h).getBlockState(moved).is(ModBlocks.AIR_STONE.get()), "the stone was placed at " + moved);
                })
                .thenExecuteAfter(2, () -> h.assertTrue(active(h, moved), "the moved air stone bubbles at once"))
                .thenExecuteFor(70, () -> {
                    markEmpty.run();
                    long t = TankCare.lastCareTick(ctl(s));
                    if (careTicks.isEmpty() || careTicks.getLast() != t) careTicks.add(t);
                })
                .thenExecute(() -> {
                    h.assertTrue(TankCare.lastCareTick(ctl(s)) > careBefore[0], "the care ran while the player was inside: "
                            + careBefore[0] + " -> " + TankCare.lastCareTick(ctl(s)));
                    for (int i = 2; i < careTicks.size(); i++) {
                        long d = careTicks.get(i) - careTicks.get(i - 1);
                        h.assertTrue(d == 20, "one care step every 20 ticks: " + careTicks);
                    }
                    h.assertTrue(careTicks.size() >= 4, "three or more care steps in 70 ticks: " + careTicks);
                    h.assertTrue(VisitedTankCare.deviceTicks > devicesBefore[0], "the feeder on the tank was ticked along");
                    h.assertTrue(active(h, moved), "still bubbling");
                    InteriorManager.leave(p);
                    level.getChunkSource().addTicketWithRadius(NEAR, s.chunk(), 1); // the player is back at the tank
                })
                .thenExecuteAfter(45, () -> h.assertTrue(active(h, moved), "after leaving it still bubbles"))
                .thenSucceed();
    }

    /** Single player: the only player is inside, the tank's level has nobody (here: the Nether of the test server). */
    @GameTest(template = EMPTY, batch = BATCH, timeoutTicks = 400)
    public static void airStoneMovedWhileInsideBubblesInALevelWithoutPlayers(GameTestHelper h) {
        visit(h, h.getLevel().getServer().getLevel(Level.NETHER), 70, true);
    }

    /** A server: other players keep the level ticking, but nobody stands near the tank. */
    @GameTest(template = EMPTY, batch = BATCH, timeoutTicks = 400)
    public static void airStoneMovedWhileInsideBubblesFarFromOtherPlayers(GameTestHelper h) {
        visit(h, h.getLevel(), h.absolutePos(BlockPos.ZERO).getY() + 2, false);
    }

    /**
     * Power during a long visit in a level without players: the generators and cables around the tank do not tick, so
     * nothing refills its FE store. A tank with an external filter and a heater on hard power costs keeps both running
     * for 600 driven ticks (30 care steps) on a store that holds only three steps of its demand, and draws nothing from it;
     * back in a ticking level it draws again.
     */
    // ports: 2000 ticks (under the load of the full parallel suite the first care step came late and the 1000 ran out)
    @GameTest(template = EMPTY, batch = BATCH + "_power", timeoutTicks = 2000)
    public static void poweredTankKeepsRunningDuringALongVisit(GameTestHelper h) {
        ServerLevel level = h.getLevel().getServer().getLevel(Level.NETHER);
        PowerSettings saved = PowerSettings.current();
        TestGuards.atEnd(h, saved::apply);
        PowerSettings.hard(true);
        Setup s = build(h, level, 70);
        BlockPos base = s.c().getBlockPos();
        level.setBlock(base.east(), ModBlocks.EXTERNAL_FILTER.get().defaultBlockState()
                .setValue(org.overengineer.bettacraft.equipment.ExternalFilterBlock.FACING, Direction.WEST), Block.UPDATE_ALL);
        // a heater rod and a cooler rod: the Nether is hotter than the 25 degrees wanted, so the cooler works (the heater's
        // power switch, TankBlockEntity#heatPowered, covers both)
        for (var rod : List.of(java.util.Map.entry(s.r().toWorld(8, 0, 8), ModBlocks.HEATER_SEGMENT.get()), java.util.Map.entry(s.r().toWorld(12, 0, 4), ModBlocks.COOLER_SEGMENT.get()))) {
            for (int y = 0; y < 6; y++) {
                org.overengineer.bettacraft.equipment.SegmentBlock.Part part = y == 0 ? org.overengineer.bettacraft.equipment.SegmentBlock.Part.ANCHOR
                        : y == 5 ? org.overengineer.bettacraft.equipment.SegmentBlock.Part.TOP : org.overengineer.bettacraft.equipment.SegmentBlock.Part.MIDDLE;
                interior(h).setBlock(rod.getKey().above(y), rod.getValue().defaultBlockState().setValue(org.overengineer.bettacraft.equipment.SegmentBlock.PART, part)
                        .setValue(org.overengineer.bettacraft.equipment.SegmentBlock.SIZE, org.overengineer.bettacraft.equipment.SegmentBlock.Size.MEDIUM), Block.UPDATE_ALL);
            }
        }
        TankEquipment.invalidate(s.c());
        s.c().getTank().setPowerBuffer(1_000_000);
        ServerPlayer p = MockPlayers.serverPlayer(h);
        Runnable markEmpty = () -> ((ServerLevelEmptyTimeAccessor) level).bettacraft$setEmptyTime(Math.max(301, ((ServerLevelEmptyTimeAccessor) level).bettacraft$emptyTime()));
        TestGuards.atEnd(h, () -> {
            if (InteriorManager.isInterior(p.level())) InteriorManager.leave(p);
            p.level().getServer().getPlayerList().remove(p);
            level.getChunkSource().removeTicketWithRadius(NEAR, s.chunk(), 1);
        });
        ((ServerLevelEmptyTimeAccessor) level).bettacraft$setEmptyTime(0);
        long[] demand = {0}, store = {0}, steps = {0, 0};
        h.startSequence()
                .thenWaitUntil(() -> { // a ticked care step with a full store (a player stands there: the level ticks)
                    ((ServerLevelEmptyTimeAccessor) level).bettacraft$setEmptyTime(0);
                    TankBlockEntity c = ctl(s);
                    h.assertTrue(c.lastDemand() > 0, "the tank uses FE: demand " + c.lastDemand() + ", last care " + TankCare.lastCareTick(c)
                            + ", ticked by the level " + VisitedTankCare.ticksItself(level, base) + ", empty for " + ((ServerLevelEmptyTimeAccessor) level).bettacraft$emptyTime());
                })
                .thenExecute(() -> {
                    TankBlockEntity c = ctl(s);
                    h.assertTrue(TankEquipment.filters(level, c).size() == 1, "the external filter is attached");
                    h.assertTrue(TankPower.heaterDemand(level, c) > 0, "the heater / cooler wants FE: " + TankPower.heaterDemand(level, c));
                    h.assertTrue(c.filterPowered() && c.heatPowered(), "filter and heater / cooler run with FE");
                    demand[0] = c.lastDemand();
                    h.assertTrue(demand[0] > 0, "the tank uses FE");
                    c.getTank().setPowerBuffer(demand[0] * 20 * 3); // three care steps' worth
                    store[0] = c.getTank().powerBuffer();
                    Vec3 front = Vec3.atBottomCenterOf(base.west(2));
                    p.teleportTo(level, front.x, front.y, front.z, java.util.Set.of(), 0, 0, false);
                    InteriorManager.enter(p, base);
                    h.assertTrue(InteriorManager.isInterior(p.level()), "the player is inside");
                    level.getChunkSource().removeTicketWithRadius(NEAR, s.chunk(), 1);
                    markEmpty.run();
                    steps[0] = TankCare.lastCareTick(c);
                })
                .thenExecuteFor(600, () -> {
                    markEmpty.run();
                    TankBlockEntity c = ctl(s);
                    h.assertTrue(c.filterPowered() && c.heatPowered(), "filter and heater keep running during the visit (store "
                            + c.getTank().powerBuffer() + " of " + store[0] + ")");
                })
                .thenExecute(() -> {
                    TankBlockEntity c = ctl(s);
                    h.assertFalse(VisitedTankCare.ticksItself(level, base), "the level did not tick the tank");
                    h.assertTrue(TankCare.lastCareTick(c) - steps[0] >= 560, "the care ran the whole visit: " + steps[0] + " -> " + TankCare.lastCareTick(c));
                    h.assertTrue(c.getTank().powerBuffer() == store[0], "nothing drawn while driven: " + c.getTank().powerBuffer() + " of " + store[0]);
                    InteriorManager.leave(p);
                    level.getChunkSource().addTicketWithRadius(NEAR, s.chunk(), 1);
                })
                .thenExecuteAfter(45, () -> h.assertTrue(ctl(s).getTank().powerBuffer() < store[0], "a ticking level draws again: "
                        + ctl(s).getTank().powerBuffer() + " of " + store[0]))
                .thenSucceed();
    }

    /**
     * The tank's chunk keeps ticking (another player stands next to it, here the GameTest area): the player inside
     * moves the stone, it bubbles at once; the level ticks the tank itself, the care is not run twice.
     */
    @GameTest(template = EMPTY, batch = BATCH, timeoutTicks = 300)
    public static void airStoneMovedWithTheTankTickingBubbles(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        BlockPos base = h.absolutePos(new BlockPos(8, 2, 8));
        level.setBlock(base, ModBlocks.TANK.get().defaultBlockState(), Block.UPDATE_ALL);
        TankMultiblock.onTankBlockAdded(level, base, null);
        TankBlockEntity c = TankMultiblock.getController(level, base);
        if (c == null) throw new GameTestFailure("tank did not form");
        TankInteractions.changeWater(level, c, c.getTank().capacityMb(), 0F);
        c.getTank().setWaterTemp(25F);
        c.getTank().setTargetTemp(25F);
        level.setBlock(base.south(), ModBlocks.AIR_PUMP.get().defaultBlockState().setValue(AirPumpBlock.FACING, Direction.NORTH), Block.UPDATE_ALL);
        TankEquipment.invalidate(c);
        InteriorRegion r = InteriorManager.ensureRegion(level, c);
        BlockPos stone = r.toWorld(4, 0, 4), moved = r.toWorld(12, 0, 3);
        interior(h).setBlock(stone, ModBlocks.AIR_STONE.get().defaultBlockState(), Block.UPDATE_ALL);
        ServerPlayer p = MockPlayers.serverPlayer(h);
        List<Long> careTicks = new ArrayList<>();
        Runnable cleanup = () -> {
            if (InteriorManager.isInterior(p.level())) InteriorManager.leave(p);
            p.level().getServer().getPlayerList().remove(p);
        };
        TestGuards.atEnd(h, cleanup);
        h.startSequence()
                .thenWaitUntil(() -> h.assertTrue(active(h, stone), "the first air stone bubbles"))
                .thenExecute(() -> {
                    Vec3 front = Vec3.atBottomCenterOf(base.west(2));
                    p.teleportTo(level, front.x, front.y, front.z, java.util.Set.of(), 0, 0, false);
                    InteriorManager.enter(p, base);
                    h.assertTrue(InteriorManager.isInterior(p.level()), "the player is inside");
                })
                .thenExecuteAfter(15, () -> {
                    h.assertTrue(VisitedTankCare.ticksItself(level, base), "the GameTest area ticks the tank itself");
                    p.gameMode.destroyBlock(stone);
                    placeStone(p, interior(h), moved);
                    h.assertTrue(interior(h).getBlockState(moved).is(ModBlocks.AIR_STONE.get()), "the stone was placed");
                })
                .thenExecuteAfter(2, () -> h.assertTrue(active(h, moved), "the moved air stone bubbles at once"))
                .thenExecuteFor(65, () -> {
                    long t = TankCare.lastCareTick(TankMultiblock.getController(level, base));
                    if (careTicks.isEmpty() || careTicks.getLast() != t) careTicks.add(t);
                })
                .thenExecute(() -> {
                    careTicks.removeIf(t -> t < 0); // (the stone may have started by its own refresh before the first care step)
                    for (int i = 1; i < careTicks.size(); i++) h.assertTrue(careTicks.get(i) - careTicks.get(i - 1) == 20, "no second care step: " + careTicks);
                    h.assertTrue(careTicks.size() >= 3, "the care ran: " + careTicks);
                    InteriorManager.leave(p);
                })
                .thenExecuteAfter(25, () -> h.assertTrue(active(h, moved), "after leaving it still bubbles"))
                .thenSucceed();
    }

    /**
     * The user's case after leaving: nobody is inside, the interior chunk of the stone is unloaded. The stones must still
     * follow the air (they were skipped in unloaded chunks, so a stone that was off when its chunk unloaded stayed off in
     * the miniature): the pump taken away switches it off, put back on again, each time with the chunk unloaded before.
     */
    @GameTest(template = EMPTY, batch = BATCH, timeoutTicks = 1400)
    public static void airStoneFollowsThePumpWithItsChunkUnloaded(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        Setup s = build(h, level, 70);
        ServerLevel in = interior(h);
        BlockPos pump = s.c().getBlockPos().south();
        BlockState pumpState = level.getBlockState(pump);
        long key = BlockPos.asLong(4, 0, 4);
        java.util.function.Supplier<Boolean> indexed = () -> InteriorManager.equipment(level.getServer(), s.r()).outletActive(key);
        TestGuards.atEnd(h, () -> level.getChunkSource().removeTicketWithRadius(NEAR, s.chunk(), 1));
        h.startSequence()
                .thenWaitUntil(() -> h.assertTrue(Boolean.TRUE.equals(indexed.get()), "the stone bubbles first"))
                .thenWaitUntil(() -> h.assertFalse(in.isLoaded(s.stone()), "the interior chunk of the stone unloads (nobody inside)"))
                .thenExecute(() -> {
                    level.setBlock(pump, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
                    TankEquipment.invalidate(ctl(s));
                })
                .thenWaitUntil(() -> h.assertTrue(Boolean.FALSE.equals(indexed.get()), "without the pump the stone stops though its chunk was unloaded"))
                .thenExecute(() -> h.assertFalse(active(h, s.stone()), "its block is off"))
                .thenWaitUntil(() -> h.assertFalse(in.isLoaded(s.stone()), "the interior chunk unloads again"))
                .thenExecute(() -> {
                    level.setBlock(pump, pumpState, Block.UPDATE_ALL);
                    TankEquipment.invalidate(ctl(s));
                })
                .thenWaitUntil(() -> h.assertTrue(Boolean.TRUE.equals(indexed.get()), "with the pump back the stone bubbles again though its chunk was unloaded"))
                .thenExecute(() -> h.assertTrue(active(h, s.stone()), "its block is on"))
                .thenSucceed();
    }

    /**
     * The cost: four tanks far from everyone, each with a player inside, 100 ticks: the time spent driving their care
     * (written to the log for the report; a generous bound so a slow CI machine does not fail it).
     */
    @GameTest(template = EMPTY, batch = BATCH + "_cost", timeoutTicks = 400)
    public static void visitedCareCostsLittle(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        List<Setup> tanks = new ArrayList<>();
        List<ServerPlayer> players = new ArrayList<>();
        BlockPos origin = h.absolutePos(BlockPos.ZERO);
        Runnable cleanup = () -> {
            for (ServerPlayer p : players) {
                if (InteriorManager.isInterior(p.level())) InteriorManager.leave(p);
                p.level().getServer().getPlayerList().remove(p);
            }
            for (Setup s : tanks) level.getChunkSource().removeTicketWithRadius(NEAR, s.chunk(), 1);
        };
        long[] t0 = new long[5];
        TestGuards.atEnd(h, cleanup);
        for (int i = 0; i < 4; i++) {
            // four tanks in four chunks next to each other, far away
            Setup s = buildAt(h, level, new ChunkPos((origin.getX() >> 4) + 150 + 2 * i, (origin.getZ() >> 4) + 150), origin.getY() + 2);
            tanks.add(s);
            ServerPlayer p = MockPlayers.serverPlayer(h);
            players.add(p);
            Vec3 front = Vec3.atBottomCenterOf(s.c().getBlockPos().west(2));
            p.teleportTo(level, front.x, front.y, front.z, java.util.Set.of(), 0, 0, false);
            InteriorManager.enter(p, s.c().getBlockPos());
            if (!InteriorManager.isInterior(p.level())) throw new GameTestFailure("player " + i + " did not get in");
            level.getChunkSource().removeTicketWithRadius(NEAR, s.chunk(), 1);
        }
        h.startSequence()
                .thenExecuteAfter(30, () -> {
                    t0[0] = VisitedTankCare.nanos;
                    t0[1] = VisitedTankCare.drivenTicks;
                    t0[2] = h.getLevel().getGameTime();
                    t0[3] = TankCare.careNanos;
                    t0[4] = TankCare.careRuns;
                })
                .thenIdle(100)
                .thenExecute(() -> {
                    long ns = VisitedTankCare.nanos - t0[0], driven = VisitedTankCare.drivenTicks - t0[1];
                    long ticks = h.getLevel().getGameTime() - t0[2];
                    double perTick = ns / 1e6 / Math.max(1, ticks);
                    long careRuns = TankCare.careRuns - t0[4];
                    double perCare = careRuns == 0 ? 0 : (TankCare.careNanos - t0[3]) / 1e6 / careRuns;
                    org.slf4j.LoggerFactory.getLogger("bettacraft").info("M79.5 visited care: {} tanks with a player inside, {} ticks, {} tank ticks driven, {} ms in all,"
                            + " {} ms per server tick (of it the care steps themselves: {} runs of all tanks of the server, {} ms each)",
                            tanks.size(), ticks, driven, String.format(java.util.Locale.ROOT, "%.3f", ns / 1e6), String.format(java.util.Locale.ROOT, "%.4f", perTick),
                            careRuns, String.format(java.util.Locale.ROOT, "%.4f", perCare));
                    h.assertTrue(driven >= 4 * (ticks - 5), "every tank driven every tick: " + driven + " in " + ticks);
                    for (Setup s : tanks) h.assertTrue(TankCare.lastCareTick(ctl(s)) > t0[2], "tank " + s.c().getBlockPos() + " cared for: last care "
                            + TankCare.lastCareTick(ctl(s)) + " since " + t0[2] + ", controller " + ctl(s).isController()
                            + ", region " + ctl(s).getTank().regionId() + "/" + s.r().id() + ", occupied " + InteriorManager.occupiedRegions());
                    h.assertTrue(perTick < 2.0, "the visits cost " + perTick + " ms per tick");
                })
                .thenSucceed();
    }

    private static Setup buildAt(GameTestHelper h, ServerLevel level, ChunkPos chunk, int y) {
        level.getChunkSource().addTicketWithRadius(NEAR, chunk, 1);
        level.getChunk(chunk.x(), chunk.z());
        BlockPos base = new BlockPos(chunk.getMinBlockX() + 8, y, chunk.getMinBlockZ() + 8);
        level.setBlock(base, ModBlocks.TANK.get().defaultBlockState(), Block.UPDATE_ALL);
        TankMultiblock.onTankBlockAdded(level, base, null);
        TankBlockEntity c = TankMultiblock.getController(level, base);
        if (c == null) throw new GameTestFailure("tank did not form");
        TankInteractions.changeWater(level, c, c.getTank().capacityMb(), 0F);
        level.setBlock(base.south(), ModBlocks.AIR_PUMP.get().defaultBlockState().setValue(AirPumpBlock.FACING, Direction.NORTH), Block.UPDATE_ALL);
        TankEquipment.invalidate(c);
        InteriorRegion r = InteriorManager.ensureRegion(level, c);
        return new Setup(level, chunk, c, r, r.toWorld(4, 0, 4));
    }
}
