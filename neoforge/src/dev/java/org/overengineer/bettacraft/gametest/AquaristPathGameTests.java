package org.overengineer.bettacraft.gametest;

import static org.overengineer.bettacraft.gametest.HiredAquaristGameTests.betta;
import static org.overengineer.bettacraft.gametest.HiredAquaristGameTests.cleanup;
import static org.overengineer.bettacraft.gametest.HiredAquaristGameTests.floor;
import static org.overengineer.bettacraft.gametest.HiredAquaristGameTests.logged;
import static org.overengineer.bettacraft.gametest.HiredAquaristGameTests.player;

import java.util.Set;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import org.overengineer.bettacraft.gametest.framework.GameTest;
import org.overengineer.bettacraft.gametest.framework.GameTestFailure;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.BedBlock;
import java.util.List;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.FenceBlock;
import net.minecraft.world.level.block.FenceGateBlock;
import net.minecraft.world.level.block.LadderBlock;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.TrapDoorBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BedPart;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.block.state.properties.Half;
import net.minecraft.world.level.pathfinder.Path;
import net.minecraft.world.phys.Vec3;
import org.overengineer.bettacraft.gametest.framework.GameTestHolder;
import org.overengineer.bettacraft.gametest.framework.PrefixGameTestTemplate;
import org.overengineer.bettacraft.BettaCraft;
import org.overengineer.bettacraft.aquarist.AquaristArrival;
import org.overengineer.bettacraft.aquarist.AquaristAssign;
import org.overengineer.bettacraft.aquarist.AquaristEntity;
import org.overengineer.bettacraft.aquarist.AquaristPaths;
import org.overengineer.bettacraft.aquarist.AquaristRecords;
import org.overengineer.bettacraft.aquarist.AquaristTask;
import org.overengineer.bettacraft.aquarist.AquaristWork;
import org.overengineer.bettacraft.entity.betta.BettaEntity;
import org.overengineer.bettacraft.monitor.MonitorAlarms;
import org.overengineer.bettacraft.platform.fluid.FluidStack;
import org.overengineer.bettacraft.platform.fluid.IFluidHandler;
import org.overengineer.bettacraft.registry.ModBlocks;
import org.overengineer.bettacraft.registry.ModItems;
import org.overengineer.bettacraft.tank.TankBlockEntity;
import org.overengineer.bettacraft.tank.TankCare;
import org.overengineer.bettacraft.tank.TankData;
import org.overengineer.bettacraft.tank.TankInteractions;
import org.overengineer.bettacraft.tank.TankMultiblock;

/**
 * M80.3: the hired aquarist finds his way. Part A (pathing): a wall with an opening, a wooden door, a fence gate (opened and shut
 * again), a raised breeding basin at a wall (and one walled in: not reachable when assigned), a detour longer than the first
 * search reaches (the second, bigger search), a ladder up and down (real climbing), a wooden trapdoor on top of a ladder, stairs
 * taken where a ladder leads there too, a blocked ladder (he complains at once and does not hang there). Part B (water): an
 * endless water source three blocks from his workplace, a water-filled slab (used up), a salt tank with only tap water (the salt
 * complaint), the water change of a one-block tank in whole bottles on every level. Part C: the alarm waypoint of his warnings
 * closes after a feeding by the player without a visit of his, and its label follows the warnings still open. Every test has its
 * own batch (an aquarist works in a radius of 32 blocks).
 */
@GameTestHolder(BettaCraft.MOD_ID)
@PrefixGameTestTemplate(false)
public final class AquaristPathGameTests {
    private static final String EMPTY = "empty_32x10x32";

    private AquaristPathGameTests() {}

    private static void check(boolean ok, String what) {
        if (!ok) throw new GameTestFailure(what);
    }

    // ------------------------------------------------------------------ helpers

    /** A hired aquarist of {@code sp} with his breeding basin at {@code basin} and a bed at {@code bedFoot} (head south), AI off. */
    static AquaristEntity hire(GameTestHelper h, ServerPlayer sp, BlockPos basin, BlockPos bedFoot, Vec3 at) {
        h.setBlock(basin, ModBlocks.BREEDING_BASIN.get().defaultBlockState());
        BlockState foot = Blocks.BED.pick(net.minecraft.world.item.DyeColor.RED).defaultBlockState().setValue(BedBlock.FACING, Direction.SOUTH).setValue(BedBlock.PART, BedPart.FOOT);
        h.setBlock(bedFoot, foot);
        h.setBlock(bedFoot.south(), foot.setValue(BedBlock.PART, BedPart.HEAD));
        AquaristEntity npc = AquaristArrival.spawnHiredHomeless(h.getLevel(), sp.getUUID(), "tester", h.absoluteVec(at));
        check(npc.setHome(h.getLevel(), h.absolutePos(basin), h.absolutePos(bedFoot.south())), "his home (basin and bed)");
        npc.alwaysDay = true;
        npc.setNoAi(true);
        npc.setTaskLevel(AquaristTask.WARN, 0);
        return npc;
    }

    /** Sets a block without neighbour or shape updates (doors, fences: their states as given). */
    static void put(GameTestHelper h, BlockPos rel, BlockState s) {
        h.getLevel().setBlock(h.absolutePos(rel), s, 2 | 16);
    }

    /** A wall of {@code block} from x0,z0 to x1,z1 (inclusive), {@code height} high on the floor. */
    static void wall(GameTestHelper h, int x0, int z0, int x1, int z1, int height, BlockState block) {
        for (int x = Math.min(x0, x1); x <= Math.max(x0, x1); x++)
            for (int z = Math.min(z0, z1); z <= Math.max(z0, z1); z++)
                for (int y = 1; y <= height; y++) put(h, new BlockPos(x, y, z), block);
    }

    /** A platform of stone at {@code y} over x0..x1, z0..z1. */
    static void platform(GameTestHelper h, int y, int x0, int z0, int x1, int z1) {
        for (int x = x0; x <= x1; x++) for (int z = z0; z <= z1; z++) put(h, new BlockPos(x, y, z), Blocks.STONE.defaultBlockState());
    }

    /** A ladder at x,z from y 1 to {@code top}, on a stone pillar east of it (facing west). */
    static void ladder(GameTestHelper h, int x, int z, int top, int pillarTop) {
        for (int y = 1; y <= pillarTop; y++) put(h, new BlockPos(x + 1, y, z), Blocks.STONE.defaultBlockState());
        for (int y = 1; y <= top; y++) put(h, new BlockPos(x, y, z), Blocks.LADDER.defaultBlockState().setValue(LadderBlock.FACING, Direction.WEST));
    }

    /** A 3x2x2 tank at relative x,z with a hungry betta, his bag with pellets, the job to tend it. */
    static TankBlockEntity hungryTank(GameTestHelper h, ServerPlayer sp, AquaristEntity npc, int x, int z, long seed) {
        TankBlockEntity c = HiredAquaristGameTests.tank(h, x, z, sp.getUUID());
        BettaEntity b = betta(h, c, seed);
        b.health().feedPoorly(3);
        npc.bag().setStackInSlot(0, new ItemStack(ModItems.BETTA_PELLETS.get(), 16));
        return c;
    }

    /** A one-block tank at relative {@code p}, full, owned, in the index. */
    static TankBlockEntity smallTank(GameTestHelper h, BlockPos p, UUID owner) {
        ServerLevel level = h.getLevel();
        h.setBlock(p, ModBlocks.TANK.get().defaultBlockState());
        TankMultiblock.onTankBlockAdded(level, h.absolutePos(p), null);
        TankBlockEntity c = TankMultiblock.getController(level, h.absolutePos(p));
        if (c == null) throw new GameTestFailure("the one-block tank did not form");
        TankInteractions.changeWater(level, c, c.getTank().capacityMb(), 0F);
        c.getTank().setWaterTemp(26F);
        c.getTank().setTargetTemp(26F);
        c.getTank().setWaterQuality(1F);
        c.getTank().setOwner(owner);
        AquaristRecords.get(level.getServer()).noteTank(level, c);
        return c;
    }

    private static boolean complainedUnreachable(AquaristEntity npc) {
        return npc.complaints().stream().anyMatch(k -> k.startsWith("unreachable"));
    }

    static boolean open(GameTestHelper h, BlockPos rel) {
        BlockState s = h.getBlockState(rel);
        return s.hasProperty(BlockStateProperties.OPEN) && s.getValue(BlockStateProperties.OPEN);
    }

    /** The wall at x 12 (z 0..31, three high) between his home (west) and the tank (east), with {@code gap} at z 26. */
    static void wallWithGap(GameTestHelper h, Runnable gap) {
        wall(h, 12, 0, 12, 31, 3, Blocks.STONE.defaultBlockState());
        gap.run();
    }

    /** He walks from his home west of the wall to the tank east of it and feeds; {@code after} checks more at the end. */
    static void walkThroughTheWall(GameTestHelper h, Runnable gap, java.util.function.Consumer<AquaristEntity> after) {
        floor(h);
        ServerPlayer sp = player(h);
        wallWithGap(h, gap);
        AquaristEntity npc = hire(h, sp, new BlockPos(4, 1, 4), new BlockPos(4, 1, 8), new Vec3(6.5, 1, 6.5));
        TankBlockEntity c = hungryTank(h, sp, npc, 18, 4, 80301);
        npc.startJob(new AquaristWork.Job(AquaristWork.Kind.TEND, c.getTank().id()));
        npc.setNoAi(false);
        h.succeedWhen(() -> {
            check(!complainedUnreachable(npc), "he says he cannot get there: " + npc.complaints() + " (at " + npc.blockPosition() + ")");
            check(logged(c.getTank(), "log.bettacraft.aquarist.fed"), "fed the tank behind the wall (he is at " + npc.blockPosition() + ", job " + npc.currentJob() + ")");
            after.accept(npc);
            cleanup(h, sp.getUUID());
        });
    }

    // ------------------------------------------------------------------ part A: walls, doors, gates

    /** A wall between him and the tank, a gap far from the straight line: he walks through the gap (no complaint, no wall walk). */
    @GameTest(template = EMPTY, batch = "bettacraft_m803_gap", timeoutTicks = 1600)
    public static void wallWithAnOpening(GameTestHelper h) {
        walkThroughTheWall(h, () -> {
            put(h, new BlockPos(12, 1, 26), Blocks.AIR.defaultBlockState());
            put(h, new BlockPos(12, 2, 26), Blocks.AIR.defaultBlockState());
        }, npc -> {});
    }

    /** The gap holds a closed wooden door: he opens it, goes through and shuts it behind him. */
    @GameTest(template = EMPTY, batch = "bettacraft_m803_door", timeoutTicks = 1600)
    public static void throughAWoodenDoor(GameTestHelper h) {
        BlockPos door = new BlockPos(12, 1, 26);
        walkThroughTheWall(h, () -> {
            BlockState d = Blocks.OAK_DOOR.defaultBlockState().setValue(DoorBlock.FACING, Direction.EAST);
            put(h, door.above(), d.setValue(DoorBlock.HALF, DoubleBlockHalf.UPPER));
            put(h, door, d.setValue(DoorBlock.HALF, DoubleBlockHalf.LOWER));
        }, npc -> {
            check(npc.doors.openedCount >= 1, "he opened the door");
            check(!open(h, door), "and shut it behind him");
        });
    }

    /** A fence with a closed fence gate (too high to jump): he opens the gate, goes through and shuts it. */
    @GameTest(template = EMPTY, batch = "bettacraft_m803_gate", timeoutTicks = 1600)
    public static void throughAFenceGate(GameTestHelper h) {
        BlockPos gate = new BlockPos(12, 1, 26);
        floor(h);
        ServerPlayer sp = player(h);
        BlockState fence = Blocks.OAK_FENCE.defaultBlockState().setValue(FenceBlock.NORTH, true).setValue(FenceBlock.SOUTH, true);
        wall(h, 12, 0, 12, 31, 1, fence);
        put(h, gate, Blocks.OAK_FENCE_GATE.defaultBlockState().setValue(FenceGateBlock.FACING, Direction.EAST).setValue(FenceGateBlock.OPEN, false));
        AquaristEntity npc = hire(h, sp, new BlockPos(4, 1, 4), new BlockPos(4, 1, 8), new Vec3(6.5, 1, 6.5));
        TankBlockEntity c = hungryTank(h, sp, npc, 18, 4, 80302);
        npc.startJob(new AquaristWork.Job(AquaristWork.Kind.TEND, c.getTank().id()));
        npc.setNoAi(false);
        h.succeedWhen(() -> {
            check(!complainedUnreachable(npc), "he says he cannot get there: " + npc.complaints());
            check(logged(c.getTank(), "log.bettacraft.aquarist.fed"), "fed the tank behind the fence (he is at " + npc.blockPosition() + ")");
            check(npc.doors.openedCount >= 1, "he opened the gate");
            check(!open(h, gate), "and shut it behind him");
            cleanup(h, sp.getUUID());
        });
    }

    /**
     * His breeding basin raised on a block against a wall: he walks to a place in front of it (not on top of it, not to the nearest
     * point in a straight line). A second basin walled in on every side is not reachable (what the assignment tells the player).
     */
    @GameTest(template = EMPTY, batch = "bettacraft_m803_raised", timeoutTicks = 1200)
    public static void raisedBasinAtAWall(GameTestHelper h) {
        floor(h);
        ServerPlayer sp = player(h);
        BlockPos basin = new BlockPos(10, 2, 10);
        put(h, basin.below(), Blocks.STONE.defaultBlockState());
        wall(h, 11, 8, 11, 12, 4, Blocks.STONE.defaultBlockState());
        AquaristEntity npc = hire(h, sp, basin, new BlockPos(4, 1, 20), new Vec3(4.5, 1, 4.5));
        // a walled-in basin elsewhere: no way there
        BlockPos shut = new BlockPos(24, 1, 24);
        h.setBlock(shut, ModBlocks.BREEDING_BASIN.get().defaultBlockState());
        wall(h, 22, 22, 26, 22, 3, Blocks.STONE.defaultBlockState());
        wall(h, 22, 26, 26, 26, 3, Blocks.STONE.defaultBlockState());
        wall(h, 22, 23, 22, 25, 3, Blocks.STONE.defaultBlockState());
        wall(h, 26, 23, 26, 25, 3, Blocks.STONE.defaultBlockState());
        check(AquaristAssign.reachable(h.getLevel(), npc, h.absolutePos(basin)), "the raised basin is reachable");
        check(!AquaristAssign.reachable(h.getLevel(), npc, h.absolutePos(shut)), "the walled-in basin is not");
        npc.startJob(new AquaristWork.Job(AquaristWork.Kind.DEPOSIT, null));
        npc.setNoAi(false);
        h.succeedWhen(() -> {
            check(!complainedUnreachable(npc), "he says he cannot get to his workplace: " + npc.complaints());
            check(npc.jobsDone >= 1, "he got to the basin (he is at " + npc.blockPosition() + ")");
            check(npc.position().distanceTo(Vec3.atCenterOf(h.absolutePos(basin))) <= 2.7, "next to it: " + npc.position());
            cleanup(h, sp.getUUID());
        });
    }

    /**
     * A detour longer than the first search reaches (a walled yard whose gate is on the far side, the workplace just outside the
     * wall next to him): the first search finds no way to the end, the second, bigger one does; then he walks it.
     */
    @GameTest(template = EMPTY, batch = "bettacraft_m803_detour", timeoutTicks = 2400)
    public static void longDetour(GameTestHelper h) {
        floor(h);
        ServerPlayer sp = player(h);
        BlockState stone = Blocks.STONE.defaultBlockState();
        wall(h, 2, 2, 29, 2, 3, stone);
        wall(h, 2, 29, 29, 29, 3, stone);
        wall(h, 2, 3, 2, 28, 3, stone);
        wall(h, 29, 3, 29, 28, 3, stone);
        put(h, new BlockPos(15, 1, 2), Blocks.AIR.defaultBlockState()); // the gate of the yard, on the far side
        put(h, new BlockPos(15, 2, 2), Blocks.AIR.defaultBlockState());
        BlockPos basin = new BlockPos(31, 1, 27);
        AquaristEntity npc = hire(h, sp, basin, new BlockPos(5, 1, 20), new Vec3(27.5, 1, 27.5));
        AquaristPaths.Result r = AquaristPaths.find(h.getLevel(), npc, AquaristPaths.spotsAt(h.getLevel(), npc, h.absolutePos(basin)));
        org.slf4j.LoggerFactory.getLogger("bettacraft/gametest").info("[gametest] M80.3 detour: complete {}, {} nodes, {} visited, retried {}",
                r.complete(), r.nodes(), r.visited(), r.retried());
        check(r.complete(), "a way around the yard: " + r);
        check(r.retried(), "only the second, bigger search finds it: " + r);
        npc.startJob(new AquaristWork.Job(AquaristWork.Kind.DEPOSIT, null));
        npc.setNoAi(false);
        h.succeedWhen(() -> {
            check(!complainedUnreachable(npc), "he says he cannot get to his workplace: " + npc.complaints());
            check(npc.jobsDone >= 1, "he walked around the yard to the basin (he is at " + npc.blockPosition() + ")");
            cleanup(h, sp.getUUID());
        });
    }

    // ------------------------------------------------------------------ part D: ladders

    /** His basin on a platform four blocks up, only a ladder leads there: he climbs up, and down again to a chest on the ground. */
    @GameTest(template = EMPTY, batch = "bettacraft_m803_ladder", timeoutTicks = 2400)
    public static void ladderUpAndDown(GameTestHelper h) {
        floor(h);
        ServerPlayer sp = player(h);
        platform(h, 4, 10, 10, 20, 20);
        ladder(h, 9, 15, 4, 3);
        BlockPos basin = new BlockPos(15, 5, 15), chest = new BlockPos(4, 1, 22);
        h.setBlock(chest, Blocks.CHEST.defaultBlockState());
        AquaristEntity npc = hire(h, sp, basin, new BlockPos(17, 5, 11), new Vec3(4.5, 1, 15.5));
        boolean[] climbed = new boolean[1];
        int[] phase = new int[1];
        h.onEachTick(() -> {
            if (npc.onClimbable()) climbed[0] = true;
            if (phase[0] == 0 && npc.jobsDone >= 1) { // up there: now down to the chest
                phase[0] = 1;
                npc.setChest(h.absolutePos(chest));
                npc.startJob(new AquaristWork.Job(AquaristWork.Kind.DEPOSIT, null));
            }
        });
        npc.startJob(new AquaristWork.Job(AquaristWork.Kind.DEPOSIT, null));
        npc.setNoAi(false);
        h.succeedWhen(() -> {
            check(!complainedUnreachable(npc), "he says he cannot get there: " + npc.complaints() + " (at " + npc.blockPosition() + ")");
            check(phase[0] == 1, "up at the basin on the platform (he is at " + npc.blockPosition() + ")");
            check(npc.jobsDone >= 2, "down again at the chest (he is at " + npc.blockPosition() + ")");
            check(climbed[0], "he climbed the ladder");
            check(npc.getY() < h.absoluteVec(new Vec3(0, 2, 0)).y, "on the ground again: " + npc.position());
            cleanup(h, sp.getUUID());
        });
    }

    /** The ladder ends under a closed wooden trapdoor in the floor above: he opens it, climbs through and shuts it again. */
    @GameTest(template = EMPTY, batch = "bettacraft_m803_trapdoor", timeoutTicks = 2400)
    public static void trapdoorOnTopOfALadder(GameTestHelper h) {
        floor(h);
        ServerPlayer sp = player(h);
        platform(h, 4, 8, 10, 20, 20);
        ladder(h, 9, 15, 3, 3);
        BlockPos hatch = new BlockPos(9, 4, 15);
        put(h, hatch, Blocks.OAK_TRAPDOOR.defaultBlockState().setValue(TrapDoorBlock.FACING, Direction.WEST).setValue(TrapDoorBlock.HALF, Half.TOP)
                .setValue(TrapDoorBlock.OPEN, false));
        BlockPos basin = new BlockPos(15, 5, 15);
        AquaristEntity npc = hire(h, sp, basin, new BlockPos(17, 5, 11), new Vec3(4.5, 1, 15.5));
        npc.startJob(new AquaristWork.Job(AquaristWork.Kind.DEPOSIT, null));
        npc.setNoAi(false);
        h.succeedWhen(() -> {
            check(!complainedUnreachable(npc), "he says he cannot get there: " + npc.complaints() + " (at " + npc.blockPosition() + ")");
            check(npc.jobsDone >= 1, "up at the basin (he is at " + npc.blockPosition() + ")");
            check(npc.doors.openedCount >= 1, "he opened the trapdoor");
            check(!open(h, hatch), "and shut it behind him");
            cleanup(h, sp.getUUID());
        });
    }

    /** A ladder right next to him and stairs a little further: the way goes up the stairs (a climbing step costs more). */
    @GameTest(template = EMPTY, batch = "bettacraft_m803_stairs", timeoutTicks = 100)
    public static void stairsBeforeALadder(GameTestHelper h) {
        floor(h);
        ServerPlayer sp = player(h);
        try {
            platform(h, 4, 10, 10, 20, 20);
            ladder(h, 9, 12, 4, 3);
            BlockState stair = Blocks.OAK_STAIRS.defaultBlockState().setValue(StairBlock.FACING, Direction.EAST);
            put(h, new BlockPos(7, 1, 18), stair);
            put(h, new BlockPos(8, 2, 18), stair);
            put(h, new BlockPos(9, 3, 18), stair);
            put(h, new BlockPos(8, 1, 18), Blocks.STONE.defaultBlockState());
            put(h, new BlockPos(9, 1, 18), Blocks.STONE.defaultBlockState());
            put(h, new BlockPos(9, 2, 18), Blocks.STONE.defaultBlockState());
            BlockPos basin = new BlockPos(14, 5, 15);
            AquaristEntity npc = hire(h, sp, basin, new BlockPos(17, 5, 11), new Vec3(5.5, 1, 12.5));
            AquaristPaths.Result r = AquaristPaths.find(h.getLevel(), npc, AquaristPaths.spotsAt(h.getLevel(), npc, h.absolutePos(basin)));
            check(r.complete(), "a way up: " + r);
            Path p = r.path();
            boolean ladder = false, stairs = false;
            BlockPos ladderCol = h.absolutePos(new BlockPos(9, 0, 12)), stairCol = h.absolutePos(new BlockPos(8, 0, 18));
            for (int i = 0; i < p.getNodeCount(); i++) {
                BlockPos n = p.getNodePos(i);
                if (n.getX() == ladderCol.getX() && n.getZ() == ladderCol.getZ() && n.getY() > ladderCol.getY() + 1) ladder = true;
                if (n.getZ() == stairCol.getZ() && n.getX() >= stairCol.getX() - 1 && n.getX() <= stairCol.getX() + 2) stairs = true;
            }
            check(stairs && !ladder, "up the stairs, not the ladder (ladder " + ladder + ", stairs " + stairs + ")");
            h.succeed();
        } finally {
            cleanup(h, sp.getUUID());
        }
    }

    /** The only ladder up is blocked at its top: he says at once that he does not get to his workplace and does not hang there. */
    @GameTest(template = EMPTY, batch = "bettacraft_m803_blocked", timeoutTicks = 400)
    public static void blockedLadderComplainsAtOnce(GameTestHelper h) {
        floor(h);
        ServerPlayer sp = player(h);
        platform(h, 4, 10, 10, 20, 20);
        ladder(h, 9, 15, 4, 3);
        put(h, new BlockPos(9, 5, 15), Blocks.STONE.defaultBlockState()); // a block on top of the ladder
        BlockPos basin = new BlockPos(15, 5, 15);
        AquaristEntity npc = hire(h, sp, basin, new BlockPos(17, 5, 11), new Vec3(4.5, 1, 15.5));
        npc.startJob(new AquaristWork.Job(AquaristWork.Kind.DEPOSIT, null));
        npc.setNoAi(false);
        h.runAtTickTime(100, () -> {
            try {
                check(npc.complaints().contains("unreachable_workplace"), "he says at once that he does not get there: " + npc.complaints());
                check(npc.lastSaid != null && npc.lastSaid.getContents() instanceof TranslatableContents t
                        && t.getKey().equals("message.bettacraft.aquarist.complaint.unreachable_workplace_from"), "with where he stands: " + npc.lastSaid);
                check(npc.currentJob() == null, "the job is dropped: " + npc.currentJob());
                check(npc.pathSearches <= 2, "one search (and its bigger second try), not one after another: " + npc.pathSearches);
                check(npc.jobsDone == 0, "nothing done up there");
                h.succeed();
            } finally {
                cleanup(h, sp.getUUID());
            }
        });
    }

    // ------------------------------------------------------------------ part B: water

    /** An endless pool three blocks from his workplace (nothing at the basin): he walks there, fetches the water and changes it. */
    @GameTest(template = EMPTY, batch = "bettacraft_m803_pool", timeoutTicks = 1600)
    public static void waterFromAPoolThreeBlocksAway(GameTestHelper h) {
        floor(h);
        ServerPlayer sp = player(h);
        BlockState stone = Blocks.STONE.defaultBlockState();
        for (int x = 6; x <= 9; x++) for (int z = 6; z <= 9; z++) put(h, new BlockPos(x, 1, z), stone); // the rim
        for (int x = 7; x <= 8; x++) for (int z = 7; z <= 8; z++) h.setBlock(new BlockPos(x, 1, z), Blocks.WATER.defaultBlockState());
        AquaristEntity npc = hire(h, sp, new BlockPos(4, 1, 4), new BlockPos(4, 1, 12), new Vec3(3.5, 1, 6.5));
        npc.setTaskLevel(AquaristTask.FEED, 0);
        TankBlockEntity c = HiredAquaristGameTests.tank(h, 14, 14, sp.getUUID());
        betta(h, c, 80310);
        c.getTank().setWaterQuality(0.3F);
        var jobs = npc.planNow(h.getLevel());
        AquaristWork.Job fetch = jobs.stream().filter(j -> j.kind() == AquaristWork.Kind.FETCH_WATER).findFirst().orElse(null);
        check(fetch != null && fetch.at() != null, "a water change with water from the pool: " + jobs);
        boolean pool = false;
        for (int x = 7; x <= 8; x++) for (int z = 7; z <= 8; z++) pool |= h.absolutePos(new BlockPos(x, 1, z)).equals(fetch.at());
        check(pool, "from the pool: " + fetch.at() + " (the basin at " + h.absolutePos(new BlockPos(4, 1, 4)) + ")");
        npc.setNoAi(false);
        h.succeedWhen(() -> {
            check(logged(c.getTank(), "log.bettacraft.aquarist.water"), "changed the water (he is at " + npc.blockPosition() + ", job " + npc.currentJob() + ")");
            check(!npc.complaints().contains("no_water") && !complainedUnreachable(npc), "no complaint: " + npc.complaints());
            for (int x = 7; x <= 8; x++)
                for (int z = 7; z <= 8; z++) check(h.getBlockState(new BlockPos(x, 1, z)).is(Blocks.WATER), "the endless pool stays");
            cleanup(h, sp.getUUID());
        });
    }

    /** A single water-filled slab near the workplace counts as a source; it is used up like a bucket of a player would use it up. */
    @GameTest(template = EMPTY, batch = "bettacraft_m803_waterlogged", timeoutTicks = 100)
    public static void waterFromAWaterloggedSlab(GameTestHelper h) {
        floor(h);
        ServerPlayer sp = player(h);
        try {
            BlockPos slab = new BlockPos(7, 1, 4);
            put(h, slab, Blocks.OAK_SLAB.defaultBlockState().setValue(SlabBlock.WATERLOGGED, true));
            AquaristEntity npc = hire(h, sp, new BlockPos(4, 1, 4), new BlockPos(4, 1, 12), new Vec3(6.5, 1, 6.5));
            npc.setTaskLevel(AquaristTask.FEED, 0);
            TankBlockEntity c = HiredAquaristGameTests.tank(h, 14, 14, sp.getUUID());
            betta(h, c, 80311);
            c.getTank().setWaterQuality(0.3F);
            // M84.2 (F5 d): a single water block (a waterlogged slab) is never used up: no water job, the complaint names it
            var jobs = npc.planNow(h.getLevel());
            check(jobs.stream().noneMatch(j -> j.kind() == AquaristWork.Kind.FETCH_WATER), "no water from a single slab: " + jobs);
            check(h.getBlockState(slab).getValue(SlabBlock.WATERLOGGED), "the slab keeps its water");
            check(AquaristWork.nearWater(h.getLevel(), npc, c.getTank()) == null, "a single source is no source for him");
            // a pool of 2 x 2 beside it: endless water, he takes it
            for (BlockPos w : List.of(new BlockPos(9, 1, 4), new BlockPos(10, 1, 4), new BlockPos(9, 1, 5), new BlockPos(10, 1, 5))) put(h, w, Blocks.WATER.defaultBlockState());
            var jobs2 = npc.planNow(h.getLevel());
            AquaristWork.Job fetch = jobs2.stream().filter(j -> j.kind() == AquaristWork.Kind.FETCH_WATER).findFirst().orElse(null);
            check(fetch != null && fetch.at() != null && !h.absolutePos(slab).equals(fetch.at()), "water from the pool: " + jobs2);
            h.succeed();
        } finally {
            cleanup(h, sp.getUUID());
        }
    }

    /** A salt tank with only tap water around (a water block at the basin, a pool): no water change, the salt complaint. */
    @GameTest(template = EMPTY, batch = "bettacraft_m803_salt", timeoutTicks = 100)
    public static void saltTankWithOnlyTapWater(GameTestHelper h) {
        floor(h);
        ServerPlayer sp = player(h);
        try {
            AquaristEntity npc = hire(h, sp, new BlockPos(4, 1, 4), new BlockPos(4, 1, 12), new Vec3(6.5, 1, 6.5));
            npc.setTaskLevel(AquaristTask.FEED, 0);
            h.setBlock(new BlockPos(3, 1, 4), Blocks.WATER.defaultBlockState());
            TankBlockEntity c = HiredAquaristGameTests.tank(h, 14, 14, sp.getUUID());
            c.getTank().setSalinity(35F);
            c.getTank().setWaterQuality(0.3F);
            check(AquaristWork.waterDue(h.getLevel(), npc, c), "a water change is due");
            var jobs = npc.planNow(h.getLevel());
            check(jobs.stream().noneMatch(j -> j.kind() == AquaristWork.Kind.FETCH_WATER), "no tap water for a salt tank: " + jobs);
            check(npc.complaints().contains("no_water"), "he complains: " + npc.complaints());
            check(npc.lastSaid != null && npc.lastSaid.getContents() instanceof TranslatableContents t
                    && t.getKey().equals("message.bettacraft.aquarist.complaint.no_water_salt"), "that the salt tank needs salt water: " + npc.lastSaid);
            h.succeed();
        } finally {
            cleanup(h, sp.getUUID());
        }
    }

    /** A one-block tank with a betta: on every level he changes whole bottles (250 mB), the tank never goes below the minimum fill. */
    @GameTest(template = EMPTY, batch = "bettacraft_m803_bottles", timeoutTicks = 100)
    public static void bottleChangeInAOneBlockTank(GameTestHelper h) {
        floor(h);
        ServerPlayer sp = player(h);
        try {
            AquaristEntity npc = hire(h, sp, new BlockPos(4, 1, 4), new BlockPos(4, 1, 12), new Vec3(6.5, 1, 6.5));
            npc.setTaskLevel(AquaristTask.FEED, 0);
            BlockPos res = new BlockPos(3, 1, 4);
            h.setBlock(res, ModBlocks.RESERVOIR.get().defaultBlockState());
            IFluidHandler store = org.overengineer.bettacraft.platform.Platform.get().fluidHandler(h.getLevel(), h.absolutePos(res), null);
            check(store != null, "a reservoir");
            store.fill(new FluidStack(net.minecraft.world.level.material.Fluids.WATER, 10000), IFluidHandler.FluidAction.EXECUTE);
            TankBlockEntity c = smallTank(h, new BlockPos(14, 1, 14), sp.getUUID());
            betta(h, c, 80312);
            TankData t = c.getTank();
            long min = Math.round(org.overengineer.bettacraft.config.ServerConfig.getOr(org.overengineer.bettacraft.config.ServerConfig.TANK_MIN_FILL_TO_INSERT, 0.25) * t.capacityMb());
            for (int lvl = 1; lvl <= 3; lvl++) {
                npc.setTaskLevel(AquaristTask.WATER, lvl);
                t.setAquaristDone(AquaristTask.WATER.id(), Long.MIN_VALUE);
                t.setWaterQuality(0.3F);
                check(AquaristWork.inBottles(t, lvl), "level " + lvl + ": in bottles");
                long amount = AquaristWork.waterAmount(t, lvl);
                check(amount > 0 && amount % AquaristWork.BOTTLE_MB == 0 && t.waterMb() - amount >= min, "level " + lvl + ": whole bottles above the minimum fill: " + amount);
                check(AquaristWork.waterDue(h.getLevel(), npc, c), "level " + lvl + ": due");
                int logs = t.log().size();
                AquaristWork.perform(h.getLevel(), npc, new AquaristWork.Job(AquaristWork.Kind.FETCH_WATER, t.id()));
                check(npc.waterMb() == amount, "level " + lvl + ": he took " + npc.waterMb() + " of " + amount);
                long water = t.waterMb();
                AquaristWork.perform(h.getLevel(), npc, new AquaristWork.Job(AquaristWork.Kind.CHANGE_WATER, t.id()));
                check(npc.waterMb() == 0 && t.waterMb() == water, "level " + lvl + ": all poured in, the level stays");
                check(t.lastWaterChange() == h.getLevel().getGameTime(), "level " + lvl + ": the change counts");
                var last = t.log().get(t.log().size() - 1);
                check(t.log().size() > logs && last.key().startsWith("log.bettacraft.aquarist.water_bottle")
                        && last.args().get(2).equals(String.valueOf(amount)) && last.args().get(1).equals(String.valueOf(amount / AquaristWork.BOTTLE_MB)),
                        "level " + lvl + ": logged in bottles: " + last);
            }
            h.succeed();
        } finally {
            cleanup(h, sp.getUUID());
        }
    }

    // ------------------------------------------------------------------ part C: the alarm waypoint

    /** He reported hunger (waypoint at the tank); the player feeds by hand: the waypoint closes without a visit of his. */
    @GameTest(template = EMPTY, batch = "bettacraft_m803_waypoint", timeoutTicks = 100)
    public static void waypointClosesAfterTheplayerFeeds(GameTestHelper h) {
        floor(h);
        ServerPlayer sp = player(h);
        try {
            AquaristEntity npc = hire(h, sp, new BlockPos(4, 1, 4), new BlockPos(4, 1, 12), new Vec3(6.5, 1, 6.5));
            npc.setTaskLevel(AquaristTask.FEED, 0); // he does not feed himself: hunger is news for the player
            npc.setTaskLevel(AquaristTask.WARN, 2);
            TankBlockEntity c = HiredAquaristGameTests.tank(h, 14, 14, sp.getUUID());
            betta(h, c, 80313).health().feedPoorly(3);
            UUID id = c.getTank().id();
            AquaristWork.perform(h.getLevel(), npc, new AquaristWork.Job(AquaristWork.Kind.TEND, id));
            check(npc.reported().getOrDefault(id, Set.of()).contains("hungry"), "hunger reported: " + npc.reported());
            check(MonitorAlarms.waypointOpen(id), "a waypoint at the tank");
            int used = TankCare.feed(h.getLevel(), c, new ItemStack(ModItems.BETTA_PELLETS.get()), 1);
            check(used > 0, "the player fed");
            check(!MonitorAlarms.waypointOpen(id), "the waypoint closed at once");
            check(!npc.reported().containsKey(id), "he no longer counts it: " + npc.reported());
            h.succeed();
        } finally {
            cleanup(h, sp.getUUID());
        }
    }

    /** Two warnings open (too little water, hunger): one clears after the feeding, the waypoint stays and names the other only. */
    @GameTest(template = EMPTY, batch = "bettacraft_m803_label", timeoutTicks = 100)
    public static void waypointLabelFollowsTheOpenWarnings(GameTestHelper h) {
        floor(h);
        ServerPlayer sp = player(h);
        try {
            AquaristEntity npc = hire(h, sp, new BlockPos(4, 1, 4), new BlockPos(4, 1, 12), new Vec3(6.5, 1, 6.5));
            npc.setTaskLevel(AquaristTask.FEED, 0);
            npc.setTaskLevel(AquaristTask.WARN, 2);
            TankBlockEntity c = HiredAquaristGameTests.tank(h, 14, 14, sp.getUUID());
            betta(h, c, 80314).health().feedPoorly(3);
            TankInteractions.changeWater(h.getLevel(), c, -(long) (c.getTank().capacityMb() * 0.6));
            UUID id = c.getTank().id();
            AquaristWork.perform(h.getLevel(), npc, new AquaristWork.Job(AquaristWork.Kind.TEND, id));
            check("aquarist:warning.water_low,aquarist:warning.hungry".equals(MonitorAlarms.waypointValue(id)), "both on the waypoint: " + MonitorAlarms.waypointValue(id));
            TankCare.feed(h.getLevel(), c, new ItemStack(ModItems.BETTA_PELLETS.get()), 1);
            check(MonitorAlarms.waypointOpen(id), "the low water keeps the waypoint");
            check("aquarist:warning.water_low".equals(MonitorAlarms.waypointValue(id)), "it names only the low water now: " + MonitorAlarms.waypointValue(id));
            TankInteractions.changeWater(h.getLevel(), c, c.getTank().capacityMb());
            AquaristWork.recheckWarnings(h.getLevel(), c); // the care cycle of the tank
            check(!MonitorAlarms.waypointOpen(id), "the water is back: the waypoint closed");
            h.succeed();
        } finally {
            cleanup(h, sp.getUUID());
        }
    }
}
