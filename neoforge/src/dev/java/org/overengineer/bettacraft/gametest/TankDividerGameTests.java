package org.overengineer.bettacraft.gametest;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import org.overengineer.bettacraft.gametest.framework.GameTest;
import org.overengineer.bettacraft.gametest.framework.GameTestFailure;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import org.overengineer.bettacraft.gametest.framework.GameTestHolder;
import org.overengineer.bettacraft.gametest.framework.PrefixGameTestTemplate;
import org.overengineer.bettacraft.BettaCraft;
import org.overengineer.bettacraft.config.Feature;
import org.overengineer.bettacraft.config.Features;
import org.overengineer.bettacraft.critters.CritterGenes;
import org.overengineer.bettacraft.critters.CritterSpecies;
import org.overengineer.bettacraft.critters.TankCritters;
import org.overengineer.bettacraft.registry.ModBlocks;
import org.overengineer.bettacraft.registry.ModEntities;
import org.overengineer.bettacraft.registry.ModItems;
import org.overengineer.bettacraft.tank.TankBlock;
import org.overengineer.bettacraft.tank.TankBlockEntity;
import org.overengineer.bettacraft.tank.TankInhabitants;
import org.overengineer.bettacraft.tank.TankInteractions;
import org.overengineer.bettacraft.tank.TankMultiblock;
import org.overengineer.bettacraft.tank.TankSeparation;
import org.overengineer.bettacraft.tank.interior.InteriorManager;
import org.overengineer.bettacraft.tank.interior.InteriorRegion;
import org.overengineer.bettacraft.tankmates.TankmateSpecies;

/**
 * M80: the tank divider. A click near an edge separates the whole plane of an empty tank (two tanks, the water by volume, the
 * interior's blocks where they are: nothing lost or doubled); a tank with animals is refused; the same click joins the two
 * again (also with animals in them); blocks placed later at the separated plane never join across it (F16), also after the
 * chunk unloaded and loaded; the divider never opens the tank menu; the switch off makes it do nothing.
 */
@GameTestHolder(BettaCraft.MOD_ID)
@PrefixGameTestTemplate(false)
public final class TankDividerGameTests {
    private static final String EMPTY = "empty_32x10x32";

    private TankDividerGameTests() {}

    private static void check(boolean ok, String what) {
        if (!ok) throw new GameTestFailure(what);
    }

    /** A tank of sx x sy x sz blocks at absolute {@code min}, full of water. */
    static TankBlockEntity tank(ServerLevel level, BlockPos min, int sx, int sy, int sz) {
        List<BlockPos> blocks = new ArrayList<>();
        for (int y = 0; y < sy; y++) for (int z = 0; z < sz; z++) for (int x = 0; x < sx; x++) blocks.add(min.offset(x, y, z));
        for (BlockPos p : blocks) level.setBlock(p, ModBlocks.TANK.get().defaultBlockState(), 3);
        TankMultiblock.formAll(level, blocks);
        TankBlockEntity c = TankMultiblock.getController(level, min);
        if (c == null) throw new GameTestFailure("no tank at " + min);
        TankInteractions.changeWater(level, c, (long) blocks.size() * 1000);
        return c;
    }

    static TankBlockEntity controller(ServerLevel level, BlockPos pos) {
        TankBlockEntity c = TankMultiblock.getController(level, pos);
        if (c == null) throw new GameTestFailure("no tank at " + pos);
        return c;
    }

    private static String key(Component c) {
        return c.getContents() instanceof TranslatableContents t ? t.getKey() : c.getString();
    }

    /** The interior blocks (not air) of the tank. */
    private static int interiorBlocks(ServerLevel level, TankBlockEntity c) {
        InteriorRegion r = InteriorManager.regionFor(level, c);
        if (r == null) return 0;
        ServerLevel in = InteriorManager.interiorLevel(level.getServer());
        int n = 0;
        for (int x = 0; x < r.sizeX(); x++) for (int y = 0; y < r.sizeY(); y++) for (int z = 0; z < r.sizeZ(); z++) if (!in.getBlockState(r.toWorld(x, y, z)).isAir()) n++;
        return n;
    }

    /** Lays a floor of stone over the whole interior (the first layer). */
    private static int floor(ServerLevel level, TankBlockEntity c) {
        InteriorRegion r = InteriorManager.ensureRegion(level, c);
        ServerLevel in = InteriorManager.interiorLevel(level.getServer());
        for (int x = 0; x < r.sizeX(); x++) for (int z = 0; z < r.sizeZ(); z++) in.setBlockAndUpdate(r.toWorld(x, 0, z), Blocks.STONE.defaultBlockState());
        return r.sizeX() * r.sizeZ();
    }

    /** An empty 4 x 2 x 2 tank with a stone floor inside separated between x 1 and 2: two tanks, water and floor shared, nothing lost. */
    @GameTest(template = EMPTY, timeoutTicks = 200)
    public static void dividerSeparatesAnEmptyTank(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        BlockPos a = h.absolutePos(new BlockPos(4, 2, 4));
        TankBlockEntity c = tank(level, a, 4, 2, 2);
        int floor = floor(level, c);
        long water = c.getTank().waterMb();
        check(interiorBlocks(level, c) == floor, "the floor is laid");
        Component msg = TankSeparation.toggle(level, a.offset(1, 0, 0), Direction.EAST);
        check(key(msg).equals("message.bettacraft.tank_divider.separated"), "message " + key(msg));
        TankBlockEntity w = controller(level, a), e = controller(level, a.offset(2, 0, 0));
        check(w != e, "still one tank");
        check(w.getTank().memberCount() == 8 && e.getTank().memberCount() == 8, "8 + 8 blocks: " + w.getTank().memberCount() + " + " + e.getTank().memberCount());
        check(w.getTank().waterMb() + e.getTank().waterMb() == water, "water " + w.getTank().waterMb() + " + " + e.getTank().waterMb() + " of " + water);
        check(Math.abs(w.getTank().waterMb() - e.getTank().waterMb()) <= 1, "the water is shared by volume");
        int fw = interiorBlocks(level, w), fe = interiorBlocks(level, e);
        check(fw + fe == floor && fw == fe, "the interior floor " + fw + " + " + fe + " of " + floor);
        for (int y = 0; y < 2; y++)
            for (int z = 0; z < 2; z++) {
                BlockPos p = a.offset(1, y, z);
                check(TankSeparation.blocked(level, p, Direction.EAST), "the seam at " + p + " is marked");
                check(!level.getBlockState(p).getValue(TankBlock.CONNECTION.get(Direction.EAST)), "a glass wall at " + p);
            }
        // the same click joins them again: one tank, the water and the floor all there, no mark left
        msg = TankSeparation.toggle(level, a.offset(2, 1, 1), Direction.WEST);
        check(key(msg).equals("message.bettacraft.tank_divider.joined"), "message " + key(msg));
        TankBlockEntity j = controller(level, a);
        check(j == controller(level, a.offset(3, 1, 1)) && j.getTank().memberCount() == 16, "joined: " + j.getTank().memberCount());
        check(j.getTank().waterMb() == water, "water after joining " + j.getTank().waterMb());
        check(interiorBlocks(level, j) == floor, "the floor after joining " + interiorBlocks(level, j));
        check(!TankSeparation.blocked(level, a.offset(1, 0, 0), Direction.EAST), "the mark is gone");
        h.succeed();
    }

    /** A tank with a shrimp or a fish in it is not separated (F11). */
    @GameTest(template = EMPTY, timeoutTicks = 200)
    public static void dividerRefusesATankWithAnimals(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        BlockPos a = h.absolutePos(new BlockPos(4, 2, 4)), b = h.absolutePos(new BlockPos(4, 2, 10));
        TankBlockEntity c = tank(level, a, 2, 1, 1);
        TankCritters.add(level, c, CritterSpecies.NEOCARIDINA, CritterGenes.WILD, true, 30);
        Component msg = TankSeparation.toggle(level, a, Direction.EAST);
        check(key(msg).equals("message.bettacraft.tank_divider.animals"), "with a shrimp: " + key(msg));
        check(controller(level, a) == controller(level, a.east()), "with a shrimp it stays one tank");
        TankBlockEntity f = tank(level, b, 2, 1, 1);
        Entity fish = ModEntities.TANKMATES.get(TankmateSpecies.values()[0]).get().create(level, net.minecraft.world.entity.EntitySpawnReason.COMMAND);
        fish.snapTo(b.getX() + 0.5, b.getY() + 0.4, b.getZ() + 0.5, 0F, 0F);
        TankInhabitants.adopt(fish, f);
        level.addFreshEntity(fish);
        f.getTank().inhabitants().add(fish.getUUID());
        msg = TankSeparation.toggle(level, b, Direction.EAST);
        check(key(msg).equals("message.bettacraft.tank_divider.animals"), "with a fish: " + key(msg));
        check(controller(level, b) == controller(level, b.east()), "with a fish it stays one tank");
        fish.discard();
        h.succeed();
    }

    /** Two separated tanks that got animals afterwards join again with all of them (F14, the normal merge). */
    @GameTest(template = EMPTY, timeoutTicks = 200)
    public static void dividerJoinsTanksWithAnimals(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        BlockPos a = h.absolutePos(new BlockPos(4, 2, 4));
        tank(level, a, 2, 1, 1);
        TankSeparation.toggle(level, a, Direction.EAST);
        TankBlockEntity w = controller(level, a), e = controller(level, a.east());
        check(w != e, "separated");
        for (int i = 0; i < 3; i++) TankCritters.add(level, w, CritterSpecies.NEOCARIDINA, CritterGenes.WILD, i % 2 == 0, 30);
        for (int i = 0; i < 2; i++) TankCritters.add(level, e, CritterSpecies.RAMSHORN, CritterGenes.WILD, i % 2 == 0, 30);
        Component msg = TankSeparation.toggle(level, a, Direction.EAST);
        check(key(msg).equals("message.bettacraft.tank_divider.joined"), "message " + key(msg));
        TankBlockEntity j = controller(level, a);
        check(j == controller(level, a.east()) && TankCritters.alive(j.getTank()) == 5, "joined with " + TankCritters.alive(j.getTank()) + " small animals of 5");
        h.succeed();
    }

    /**
     * F16: two separated tanks grow upwards along the plane (a block placed on top of each, sneaking with a tank, the player's own
     * path): the new blocks touch across the plane and stay apart, each joins its own tank.
     */
    @GameTest(template = EMPTY, timeoutTicks = 200)
    public static void blocksAddedAtASeparatedPlaneStayApart(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        ServerPlayer sp = MockPlayers.serverPlayer(h);
        try {
            BlockPos a = h.absolutePos(new BlockPos(4, 2, 4));
            tank(level, a, 4, 1, 1);
            TankSeparation.toggle(level, a.offset(1, 0, 0), Direction.EAST);
            TankBlockEntity w = controller(level, a), e = controller(level, a.offset(2, 0, 0));
            check(w != e, "separated");
            place(level, sp, a.offset(1, 1, 0));
            place(level, sp, a.offset(2, 1, 0));
            TankBlockEntity w2 = controller(level, a.offset(1, 1, 0)), e2 = controller(level, a.offset(2, 1, 0));
            check(w2 != e2, "the two new blocks joined across the plane");
            check(w2 == controller(level, a) && e2 == controller(level, a.offset(3, 0, 0)), "each new block joined the tank it was placed on");
            check(TankSeparation.blocked(level, a.offset(1, 1, 0), Direction.EAST), "the new seam is marked");
            // and one more in the corner over both (placed against the west tank's new block): joins only one
            place(level, sp, a.offset(1, 2, 0));
            place(level, sp, a.offset(2, 2, 0));
            check(controller(level, a) != controller(level, a.offset(3, 0, 0)), "the tanks became one");
            h.succeed();
        } finally {
            sp.level().getServer().getPlayerList().remove(sp);
        }
    }

    /** A tank block placed like a player (sneaking, a click on the top of the block below), the tank item in the hand. */
    static void place(ServerLevel level, ServerPlayer sp, BlockPos pos) {
        BlockPos below = pos.below();
        if (level.getBlockState(below).isAir()) level.setBlockAndUpdate(below, Blocks.STONE.defaultBlockState());
        sp.setShiftKeyDown(true);
        try {
            ItemStack stack = new ItemStack(ModItems.TANK.get());
            sp.setItemInHand(InteractionHand.MAIN_HAND, stack);
            sp.gameMode.useItemOn(sp, level, stack, InteractionHand.MAIN_HAND, new BlockHitResult(Vec3.atCenterOf(below).add(0, 0.5, 0), Direction.UP, below, false));
        } finally {
            sp.setShiftKeyDown(false);
        }
        if (TankMultiblock.getBE(level, pos) == null) throw new GameTestFailure("no tank block placed at " + pos);
    }

    /**
     * The divider through the player's own path: a click near the east edge of the north face separates (no menu opens), a click
     * in the middle of the face does nothing.
     */
    @GameTest(template = EMPTY, timeoutTicks = 200)
    public static void dividerClickedLikeAPlayer(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        ServerPlayer sp = MockPlayers.serverPlayer(h);
        try {
            BlockPos a = h.absolutePos(new BlockPos(4, 2, 4));
            tank(level, a, 2, 1, 1);
            ItemStack divider = new ItemStack(ModItems.TANK_DIVIDER.get());
            sp.setItemInHand(InteractionHand.MAIN_HAND, divider);
            // the middle of the north face of the west block: nothing
            sp.gameMode.useItemOn(sp, level, divider, InteractionHand.MAIN_HAND, new BlockHitResult(new Vec3(a.getX() + 0.5, a.getY() + 0.5, a.getZ()), Direction.NORTH, a, false));
            check(controller(level, a) == controller(level, a.east()), "a click in the middle separated");
            check(sp.containerMenu == sp.inventoryMenu, "the divider opened the tank menu");
            // near its east edge: the seam to the east block
            sp.gameMode.useItemOn(sp, level, divider, InteractionHand.MAIN_HAND, new BlockHitResult(new Vec3(a.getX() + 0.95, a.getY() + 0.5, a.getZ()), Direction.NORTH, a, false));
            check(controller(level, a) != controller(level, a.east()), "a click near the edge did not separate");
            check(sp.containerMenu == sp.inventoryMenu, "the divider opened the tank menu");
            check(sp.getMainHandItem().is(ModItems.TANK_DIVIDER.get()), "the divider is used up");
            h.succeed();
        } finally {
            sp.level().getServer().getPlayerList().remove(sp);
        }
    }

    /** {@code features.equipment.separateTanks} off: the divider does nothing and a separated seam is ignored by a new block. */
    @GameTest(template = EMPTY, batch = "bettacraft_m80_divider_off", timeoutTicks = 200)
    public static void dividerSwitchedOff(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        boolean was = Features.own(Feature.SEPARATE_TANKS);
        try {
            BlockPos a = h.absolutePos(new BlockPos(4, 2, 4));
            tank(level, a, 2, 1, 1);
            TankSeparation.toggle(level, a, Direction.EAST);
            check(controller(level, a) != controller(level, a.east()), "separated with the switch on");
            Features.set(Feature.SEPARATE_TANKS, false);
            Component msg = TankSeparation.toggle(level, a, Direction.EAST);
            check(key(msg).equals("message.bettacraft.feature_off"), "switched off: " + key(msg));
            check(controller(level, a) != controller(level, a.east()), "switched off, the click joined");
            check(!TankSeparation.blocked(level, a, Direction.EAST), "switched off, the mark still counts");
            h.succeed();
        } finally {
            Features.set(Feature.SEPARATE_TANKS, was);
        }
    }

    // ------------------------------------------------------------------ the chunk unloads and loads

    private static void force(ServerLevel level, BlockPos min, boolean on) {
        ChunkPos a = ChunkPos.containing(min), b = ChunkPos.containing(min.offset(4, 0, 2));
        for (int x = a.x(); x <= b.x(); x++) for (int z = a.z(); z <= b.z(); z++) level.setChunkForced(x, z, on);
    }

    private static final long MIN_WAIT_NANOS = 60_000_000_000L;

    private static void await(GameTestHelper h, int max, long start, java.util.function.BooleanSupplier done, String what, Runnable then) {
        if (done.getAsBoolean()) {
            then.run();
            return;
        }
        if (max <= 0) {
            if (System.nanoTime() - start >= MIN_WAIT_NANOS) throw new GameTestFailure("timed out: " + what);
            try {
                Thread.sleep(20);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
        }
        h.runAfterDelay(1, () -> await(h, max - 1, start, done, what, then));
    }

    /**
     * A 4 x 1 x 1 tank separated in the middle (3000 blocks away, the chunk forced by the test): after the chunk unloaded and
     * loaded again it is still two tanks with the marks, and a block placed on top over the plane joins only one of them.
     */
    @GameTest(template = EMPTY, batch = "bettacraft_m80_divider_reload", timeoutTicks = 20000)
    public static void separationSurvivesTheChunkReloading(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        BlockPos min = h.absolutePos(new BlockPos(2, 2, 2)).offset(3000, 0, 0);
        ServerPlayer sp = MockPlayers.serverPlayer(h);
        force(level, min, true);
        await(h, 2400, System.nanoTime(), () -> level.isPositionEntityTicking(min) && level.isPositionEntityTicking(min.offset(4, 0, 2)), "the far chunks load", () -> {
            tank(level, min, 4, 1, 1);
            TankSeparation.toggle(level, min.offset(1, 0, 0), Direction.EAST);
            check(controller(level, min) != controller(level, min.offset(2, 0, 0)), "separated");
            ChunkPos cp = ChunkPos.containing(min);
            force(level, min, false);
            await(h, 1200, System.nanoTime(), () -> !level.hasChunk(cp.x(), cp.z()), "the chunk unloads", () -> {
                force(level, min, true);
                await(h, 600, System.nanoTime(), () -> level.isPositionEntityTicking(min) && TankMultiblock.getController(level, min) != null
                        && TankMultiblock.getController(level, min.offset(2, 0, 0)) != null, "the tanks come back", () ->
                        h.runAfterDelay(60, () -> { // past the orphan check of the loaded blocks (40 ticks)
                            try {
                                TankBlockEntity w = controller(level, min), e = controller(level, min.offset(2, 0, 0));
                                check(w != e && w.getTank().memberCount() == 2 && e.getTank().memberCount() == 2, "after loading: "
                                        + w.getTank().memberCount() + " + " + e.getTank().memberCount() + (w == e ? " (one tank)" : ""));
                                check(TankSeparation.blocked(level, min.offset(1, 0, 0), Direction.EAST), "the marks were not saved");
                                place(level, sp, min.offset(1, 1, 0));
                                place(level, sp, min.offset(2, 1, 0));
                                check(controller(level, min) != controller(level, min.offset(2, 0, 0)), "a block over the plane made them one");
                                h.succeed();
                            } finally {
                                force(level, min, false);
                                sp.level().getServer().getPlayerList().remove(sp);
                            }
                        }));
            });
        });
    }
}
