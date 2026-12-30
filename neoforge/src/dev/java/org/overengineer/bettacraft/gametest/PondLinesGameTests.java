package org.overengineer.bettacraft.gametest;

import java.util.List;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import org.overengineer.bettacraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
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
import org.overengineer.bettacraft.config.ServerConfig;
import org.overengineer.bettacraft.filter.FilterPumpHeadBlockEntity;
import org.overengineer.bettacraft.filter.MultiblockFilter;
import org.overengineer.bettacraft.network.TankActionPayload;
import org.overengineer.bettacraft.plumbing.PipeBundleBlock;
import org.overengineer.bettacraft.plumbing.PipeNetwork;
import org.overengineer.bettacraft.plumbing.PipeUpdates;
import org.overengineer.bettacraft.plumbing.PipeWrenchItem;
import org.overengineer.bettacraft.pond.PondCare;
import org.overengineer.bettacraft.pond.PondDevices;
import org.overengineer.bettacraft.pond.PondFaceRole;
import org.overengineer.bettacraft.pond.PondLines;
import org.overengineer.bettacraft.pond.PondMenu;
import org.overengineer.bettacraft.pond.PondMenuView;
import org.overengineer.bettacraft.pond.PondPumpBlockEntity;
import org.overengineer.bettacraft.pond.feature.PondWaterFeatures;
import org.overengineer.bettacraft.pond.feature.WaterFeatureBlock;
import org.overengineer.bettacraft.pond.feature.WaterFeatureBlockEntity;
import org.overengineer.bettacraft.registry.ModBlocks;
import org.overengineer.bettacraft.registry.ModItems;
import org.overengineer.bettacraft.tank.menu.TankActions;

/**
 * M74 GameTests: the pond pump's sides and the water features. The pond is a 6 x 6 x 2 basin at (10..15, 2..3, 3..8) with its pump
 * in the west wall at (9, 3, 3). A multiblock filter on the land west of it (chambers at (2, 3..4, 3), pump head above, inlet
 * (3, 3, 3) and outlet (3, 4, 3) facing east) is joined by pipes: on two sides (supply to the west side, return over the top), or by
 * one pipe bundle carrying both lanes at the west side. The roles are set with the wrench and the menu; a filter right at the pond
 * (on the pump, or with its inlet and outlet in the water) still works without roles; water features on "water feature" lines and
 * on a filter's return add oxygen, need the pump's FE with power costs, and do nothing with their switch off; a pump of an M72 world
 * gets its roles from its lines and keeps working.
 */
@GameTestHolder(BettaCraft.MOD_ID)
@PrefixGameTestTemplate(false)
public final class PondLinesGameTests {
    private static final String EMPTY = "empty_32x10x32";

    private PondLinesGameTests() {}

    static PondGameTests.Basin basin(GameTestHelper h) {
        return PondGameTests.basin(h, 10, 3, 6, 6, 2);
    }

    private static void pipes(GameTestHelper h, BlockPos... rel) {
        FilterLinesGameTests.pipes(h, ModBlocks.GLASS_PIPE.get(), rel);
    }

    private static void settle(GameTestHelper h) {
        PipeUpdates.flush(h.getLevel());
        PipeNetwork.invalidate(h.getLevel());
    }

    /** The filter west of the pond (inlet (3,3,3), outlet (3,4,3)). */
    static FilterPumpHeadBlockEntity filter(GameTestHelper h) {
        return FilterLinesGameTests.filter(h, new BlockPos(2, 3, 3), Direction.EAST);
    }

    /** The supply from the inlet along y 3 to the pump's west side. */
    static void supply(GameTestHelper h, int toX) {
        for (int x = 4; x <= toX; x++) pipes(h, new BlockPos(x, 3, 3));
    }

    /** The return from the outlet: up one at x 4, along z 2 at y 4 and onto the pump's top (9, 4, 3). */
    static void returnOverTheTop(GameTestHelper h) {
        pipes(h, new BlockPos(4, 4, 3), new BlockPos(4, 4, 2));
        for (int x = 5; x <= 9; x++) pipes(h, new BlockPos(x, 4, 2));
        pipes(h, new BlockPos(9, 4, 3));
        FilterLinesGameTests.apart(h, new BlockPos(4, 3, 3), new BlockPos(4, 4, 3));
    }

    /** {@code n} care steps of a second, the filters on the pond running after each. */
    static void run(GameTestHelper h, PondPumpBlockEntity be, int n, FilterPumpHeadBlockEntity... heads) {
        for (int i = 0; i < n; i++) {
            PondCare.care(h.getLevel(), be, 20);
            for (FilterPumpHeadBlockEntity f : heads) f.run(h.getLevel(), false);
        }
        PondCare.care(h.getLevel(), be, 20);
    }

    private static PondDevices.Devices devices(GameTestHelper h, PondPumpBlockEntity be) {
        return PondDevices.find(h.getLevel(), be);
    }

    private static List<PondLines.Use> uses(PondDevices.Devices d) {
        return d.lanes().stream().map(PondLines.Lane::use).toList();
    }

    // ------------------------------------------------------------------ roles

    /**
     * The filter on two sides: with the sides "off" (a new pump) its filter lines do nothing and the menu says so; "to filter" on the
     * west side and "from filter" on the top: the filter works for the pond; the supply's side turned to "from filter": a single pipe
     * the wrong way round, the filter no longer counts.
     */
    @GameTest(template = EMPTY, batch = "bettacraft_pond_lines", timeoutTicks = 200)
    public static void pondFilterOnSeparateSides(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        PondGameTests.Basin b = basin(h);
        FilterPumpHeadBlockEntity head = filter(h);
        supply(h, 8);
        returnOverTheTop(h);
        settle(h);
        PondPumpBlockEntity be = PondGameTests.pump(h, b.pump());
        be.rescan(level);
        PondDevices.Devices d = devices(h, be);
        h.assertTrue(d.filters().isEmpty() && d.lanes().size() == 2 && uses(d).stream().allMatch(u -> u == PondLines.Use.UNSET),
                "sides off: the filter lines do nothing: " + d.filters() + " " + uses(d));
        h.assertTrue(!be.data().legacyLines(), "a new pump has no M72 rule");
        be.setRole(Direction.WEST, PondFaceRole.TO_FILTER);
        be.setRole(Direction.UP, PondFaceRole.FROM_FILTER);
        d = devices(h, be);
        h.assertTrue(d.filters().contains(head) && d.issues().isEmpty(), "both sides set: the filter works for the pond: " + d.filters() + " " + d.issues() + " " + uses(d));
        h.assertTrue(uses(d).contains(PondLines.Use.SUPPLY) && uses(d).contains(PondLines.Use.RETURN), "a supply and a return: " + uses(d));
        be.rescan(level);
        head.run(level, true);
        run(h, be, 4, head);
        h.assertTrue(be.multiblockFilters() == 1 && be.multiblockClean() > 0, "it cleans the pond: " + be.multiblockFilters() + " " + be.multiblockClean());
        h.assertTrue(MultiblockFilter.pondFlow(level, h.absolutePos(b.pump()), head.getBlockPos()) > 0, "water moves through its lines");
        // the supply's side the wrong way round
        be.setRole(Direction.WEST, PondFaceRole.FROM_FILTER);
        d = devices(h, be);
        h.assertTrue(!d.filters().contains(head) && uses(d).contains(PondLines.Use.WRONG) && d.issues().stream().anyMatch(i -> i.key().equals("no_supply")),
                "a single pipe the wrong way round: " + d.filters() + " " + uses(d) + " " + d.issues());
        h.succeed();
    }

    /** One pipe bundle at the pump's west side carries both lanes: the supply to the inlet and the return from the outlet. */
    @GameTest(template = EMPTY, batch = "bettacraft_pond_lines", timeoutTicks = 200)
    public static void pondFilterOnOneBundle(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        PondGameTests.Basin b = basin(h);
        FilterPumpHeadBlockEntity head = filter(h);
        supply(h, 8);
        // the return: up at x 4 to y 5, along y 5 and down into the bundle at (8, 3, 3)
        pipes(h, new BlockPos(4, 4, 3), new BlockPos(4, 5, 3), new BlockPos(5, 5, 3), new BlockPos(6, 5, 3), new BlockPos(7, 5, 3),
                new BlockPos(8, 5, 3), new BlockPos(8, 4, 3));
        FilterLinesGameTests.apart(h, new BlockPos(4, 3, 3), new BlockPos(4, 4, 3));
        BlockPos bundle = h.absolutePos(new BlockPos(8, 3, 3));
        h.assertTrue(PipeBundleBlock.addPipe(level, bundle, false, null, null) == 1, "a second pipe in the block next to the pump");
        PipeWrenchItem.setClosed(level, bundle, 0, Direction.UP, true);
        settle(h);
        PondPumpBlockEntity be = PondGameTests.pump(h, b.pump());
        be.rescan(level);
        be.setRole(Direction.WEST, PondFaceRole.TO_FILTER);
        PondDevices.Devices d = devices(h, be);
        long west = d.lanes().stream().filter(l -> l.face() == Direction.WEST && l.bundle()).count();
        h.assertTrue(west == 2, "both lanes of the bundle join the pump: " + d.lanes());
        h.assertTrue(uses(d).contains(PondLines.Use.SUPPLY) && uses(d).contains(PondLines.Use.RETURN), "one side, supply and return: " + uses(d));
        h.assertTrue(d.filters().contains(head) && d.issues().isEmpty(), "the filter works through the bundle: " + d.filters() + " " + d.issues());
        // "from filter" carries both lanes of a bundle too
        be.setRole(Direction.WEST, PondFaceRole.FROM_FILTER);
        h.assertTrue(devices(h, be).filters().contains(head), "a bundle on the other filter role works the same");
        be.rescan(level);
        head.run(level, true);
        run(h, be, 4, head);
        h.assertTrue(be.multiblockFilters() == 1, "it runs for the pond: " + be.multiblockFilters());
        h.succeed();
    }

    /** The wrench: a click on a side gives it the next role (off, to filter, from filter, water feature, off), sneaking the one before; the menu stays shut. */
    @GameTest(template = EMPTY, batch = "bettacraft_pond_lines", timeoutTicks = 100)
    public static void pondWrenchCyclesSideRoles(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        PondGameTests.Basin b = basin(h);
        PondPumpBlockEntity be = PondGameTests.pump(h, b.pump());
        ServerPlayer sp = MockPlayers.serverPlayer(h);
        BlockPos at = h.absolutePos(b.pump());
        sp.snapTo(at.getX() + 0.5, at.getY() + 1, at.getZ() - 1.5);
        ItemStack wrench = new ItemStack(ModItems.PIPE_WRENCH.get());
        sp.setItemInHand(InteractionHand.MAIN_HAND, wrench);
        BlockHitResult hit = new BlockHitResult(Vec3.atCenterOf(at).add(0, 0.5, 0), Direction.UP, at, false);
        BlockState s = level.getBlockState(at);
        h.assertTrue(s.useItemOn(wrench, level, sp, InteractionHand.MAIN_HAND, hit) == net.minecraft.world.InteractionResult.PASS,
                "the pump leaves the wrench to its own use (no menu)");
        PondFaceRole[] expect = {PondFaceRole.TO_FILTER, PondFaceRole.FROM_FILTER, PondFaceRole.FEATURE, PondFaceRole.OFF};
        for (PondFaceRole r : expect) {
            wrench.useOn(new UseOnContext(sp, InteractionHand.MAIN_HAND, hit));
            h.assertTrue(be.role(Direction.UP) == r, "the top is now " + r + ": " + be.role(Direction.UP));
        }
        h.assertTrue(be.role(Direction.NORTH) == PondFaceRole.OFF, "the other sides stay");
        sp.setShiftKeyDown(true);
        wrench.useOn(new UseOnContext(sp, InteractionHand.MAIN_HAND, hit));
        h.assertTrue(be.role(Direction.UP) == PondFaceRole.FEATURE, "sneaking: back to the one before: " + be.role(Direction.UP));
        h.assertTrue(!(sp.containerMenu instanceof PondMenu), "no menu opened");
        h.succeed();
    }

    /** The pond menu sets the role of every side (the payload of its side buttons); the view shows the roles and the lines. */
    @GameTest(template = EMPTY, batch = "bettacraft_pond_lines", timeoutTicks = 100)
    public static void pondMenuSetsSideRoles(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        PondGameTests.Basin b = basin(h);
        filter(h);
        supply(h, 8);
        settle(h);
        PondPumpBlockEntity be = PondGameTests.pump(h, b.pump());
        be.rescan(level);
        ServerPlayer sp = MockPlayers.serverPlayer(h);
        BlockPos at = h.absolutePos(b.pump());
        sp.snapTo(at.getX() + 0.5, at.getY() + 1, at.getZ() - 1.5);
        PondMenu menu = new PondMenu(9, sp.getInventory(), be);
        sp.containerMenu = menu;
        Direction[] all = Direction.values();
        for (int i = 0; i < all.length; i++) {
            PondFaceRole r = PondFaceRole.byIndex((i + 1) % 4);
            TankActions.handle(sp, new TankActionPayload(menu.containerId, TankActions.POND_FACE_ROLE, all[i].get3DDataValue() * 4 + r.ordinal(), "", Optional.empty()));
            h.assertTrue(be.role(all[i]) == r, all[i] + " set to " + r + ": " + be.role(all[i]));
        }
        be.devices(); // the view reads the last found devices
        PondDevices.find(level, be);
        PondMenuView v = PondMenuView.read(PondMenuView.build(sp, be));
        for (Direction dir : all) h.assertTrue(v.faces[dir.get3DDataValue()] == be.role(dir).ordinal(), "the view shows " + dir);
        h.succeed();
    }

    /**
     * Unchanged without roles: a filter right on the pump (the M72 build: inlet on the pump, outlet over the water) and a filter on the
     * bank with its inlet and outlet in the pond's water (no pump, no pipe) both work for the pond.
     */
    @GameTest(template = EMPTY, batch = "bettacraft_pond_lines", timeoutTicks = 200)
    public static void pondFilterRightAtThePondStillWorks(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        PondGameTests.Basin b = basin(h);
        FilterPumpHeadBlockEntity onPump = PondGameTests.mbFilter(h, b);
        // the bank filter: chambers at (17, 2..3, 5) east of the wall, inlet and outlet in the wall facing the water
        FilterPumpHeadBlockEntity bank = FilterLinesGameTests.filter(h, new BlockPos(17, 2, 5), Direction.WEST);
        settle(h);
        PondPumpBlockEntity be = PondGameTests.pump(h, b.pump());
        be.rescan(level);
        h.assertTrue(be.status() == org.overengineer.bettacraft.pond.PondStatus.POND, "still a pond: " + be.status());
        onPump.run(level, true);
        bank.run(level, true); // it tells the pond that its inlet and outlet are in its water
        PondDevices.Devices d = devices(h, be);
        h.assertTrue(d.filters().contains(onPump), "the filter on the pump works: " + d.filters());
        h.assertTrue(d.filters().contains(bank) && d.issues().isEmpty(), "the filter with its inlet and outlet in the water works: " + d.filters() + " " + d.issues());
        h.assertTrue(java.util.Arrays.stream(Direction.values()).allMatch(x -> be.role(x) == PondFaceRole.OFF), "no role set");
        be.rescan(level);
        run(h, be, 4, onPump, bank);
        h.assertTrue(be.multiblockFilters() == 2, "both run for the pond: " + be.multiblockFilters());
        h.succeed();
    }

    // ------------------------------------------------------------------ water features

    /**
     * The features of {@link #pondWaterFeaturesAerate}: a spout on the north wall (12, 4, 2), a cascade of two waterfall stones
     * (14, 5, 1) and (14, 4, 2), fed over the pump's top; a fountain in the pond (12, 2, 6) fed from below through the floor, over the
     * pump's bottom.
     */
    record Features3(BlockPos spout, BlockPos fall1, BlockPos fall2, BlockPos fountain) {}

    static Features3 features(GameTestHelper h) {
        BlockState spout = ModBlocks.WATER_SPOUT.get().defaultBlockState().setValue(WaterFeatureBlock.FACING, Direction.SOUTH);
        BlockState fall = ModBlocks.WATERFALL_STONE.get().defaultBlockState().setValue(WaterFeatureBlock.FACING, Direction.SOUTH);
        h.setBlock(new BlockPos(12, 4, 2), spout);
        h.setBlock(new BlockPos(14, 5, 1), fall);
        h.setBlock(new BlockPos(14, 4, 1), Blocks.STONE.defaultBlockState());
        h.setBlock(new BlockPos(14, 4, 2), fall);
        h.setBlock(new BlockPos(12, 2, 6), ModBlocks.GARDEN_FOUNTAIN.get().defaultBlockState().setValue(WaterFeatureBlock.WATERLOGGED, true));
        // over the top: (9,4,3) north to (9,4,1), east to (12,4,1) behind the spout, on along z 0 and up behind the first stone
        pipes(h, new BlockPos(9, 4, 3), new BlockPos(9, 4, 2), new BlockPos(9, 4, 1), new BlockPos(10, 4, 1), new BlockPos(11, 4, 1), new BlockPos(12, 4, 1),
                new BlockPos(12, 4, 0), new BlockPos(13, 4, 0), new BlockPos(14, 4, 0), new BlockPos(14, 5, 0));
        // under the floor: (9,2,3) below the pump, (9,1,3) and along y 1 under the fountain
        pipes(h, new BlockPos(9, 2, 3), new BlockPos(9, 1, 3), new BlockPos(10, 1, 3), new BlockPos(11, 1, 3), new BlockPos(12, 1, 3), new BlockPos(12, 1, 4),
                new BlockPos(12, 1, 5), new BlockPos(12, 1, 6));
        settle(h);
        return new Features3(new BlockPos(12, 4, 2), new BlockPos(14, 5, 1), new BlockPos(14, 4, 2), new BlockPos(12, 2, 6));
    }

    static WaterFeatureBlockEntity feature(GameTestHelper h, BlockPos rel) {
        if (h.getLevel().getBlockEntity(h.absolutePos(rel)) instanceof WaterFeatureBlockEntity f) return f;
        throw new org.overengineer.bettacraft.gametest.framework.GameTestFailure("no water feature at " + rel);
    }

    /** Features on "water feature" sides run (a cascade of two stones as one), share the pipe's rate and add oxygen to the pond. */
    @GameTest(template = EMPTY, batch = "bettacraft_pond_lines", timeoutTicks = 200)
    public static void pondWaterFeaturesAerate(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        PondGameTests.Basin b = basin(h);
        Features3 f = features(h);
        PondPumpBlockEntity be = PondGameTests.pump(h, b.pump());
        be.overrides.air = 20F;
        be.rescan(level);
        run(h, be, 3);
        double before = be.oxygenExchange();
        h.assertTrue(feature(h, f.spout()).state() == WaterFeatureBlockEntity.State.IDLE, "sides off: no feed: " + feature(h, f.spout()).state());
        be.setRole(Direction.UP, PondFaceRole.FEATURE);
        be.setRole(Direction.DOWN, PondFaceRole.FEATURE);
        be.rescan(level);
        run(h, be, 3);
        PondDevices.Devices d = be.devices();
        h.assertTrue(d.features().size() == 3, "three feeds (the cascade is one): " + d.features().size());
        for (BlockPos p : List.of(f.spout(), f.fall1(), f.fall2(), f.fountain())) {
            WaterFeatureBlockEntity x = feature(h, p);
            h.assertTrue(x.running() && x.source() == WaterFeatureBlockEntity.Source.PUMP, p + " runs from the pump: " + x.state() + " " + x.flow());
        }
        h.assertTrue(feature(h, f.fall2()).cascade() == 1, "the lower stone is the cascade's second step");
        int glass = org.overengineer.bettacraft.plumbing.PipeBlock.rate(false);
        h.assertTrue(feature(h, f.spout()).flow() == Math.min(40, glass / 2) && feature(h, f.fountain()).flow() == Math.min(40, glass),
                "the pipe's rate shared: " + feature(h, f.spout()).flow() + " " + feature(h, f.fountain()).flow());
        double after = be.oxygenExchange();
        double bonus = be.waterFeatures().oxygen();
        h.assertTrue(bonus > 0 && after > before + 1e-6, "more oxygen exchange: " + before + " -> " + after + " (+" + bonus + ")");
        PondWaterFeatures.Feed cascade = d.features().stream().filter(x -> x.chain().size() == 2).findFirst().orElse(null);
        h.assertTrue(cascade != null && Math.abs(PondWaterFeatures.weight(cascade) - 1.5) < 1e-9, "a cascade of two weighs 1.5");
        // stones where the spout's water would land: it does not reach the pond
        h.setBlock(new BlockPos(12, 3, 3), Blocks.STONE.defaultBlockState());
        h.setBlock(new BlockPos(12, 3, 4), Blocks.STONE.defaultBlockState());
        settle(h);
        be.rescan(level);
        run(h, be, 2);
        h.assertTrue(feature(h, f.spout()).state() == WaterFeatureBlockEntity.State.NOT_AT_POND && !feature(h, f.spout()).running(),
                "its water lands on stone: not at the pond: " + feature(h, f.spout()).state());
        h.succeed();
    }

    /** With power costs the pump pays FE for its features: none in its store, they stand still and add nothing; charged, they run. */
    @GameTest(template = EMPTY, batch = "bettacraft_pond_lines_power", timeoutTicks = 200)
    public static void pondWaterFeaturesNeedPower(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        ServerConfig.PowerCosts saved = ServerConfig.POWER_COSTS.get();
        boolean power = Features.own(Feature.POWER);
        try {
            ServerConfig.POWER_COSTS.set(ServerConfig.PowerCosts.HARD);
            Features.set(Feature.POWER, true);
            PondGameTests.Basin b = basin(h);
            Features3 f = features(h);
            PondPumpBlockEntity be = PondGameTests.pump(h, b.pump());
            be.rescan(level);
            be.setRole(Direction.UP, PondFaceRole.FEATURE);
            be.energy().set(0);
            run(h, be, 2);
            h.assertTrue(feature(h, f.spout()).state() == WaterFeatureBlockEntity.State.NO_POWER && !feature(h, f.spout()).running(), "no FE: dry: " + feature(h, f.spout()).state());
            h.assertTrue(be.waterFeatures().oxygen() == 0 && be.waterFeatures().noPower(), "no oxygen from them");
            be.energy().set(20000);
            run(h, be, 2);
            h.assertTrue(feature(h, f.spout()).running(), "charged: it runs");
            h.assertTrue(be.energy().getEnergyStored() < 20000 && be.waterFeatures().fePerTick() > 0, "the pump paid: " + be.energy().getEnergyStored() + " " + be.waterFeatures().fePerTick());
        } finally {
            ServerConfig.POWER_COSTS.set(saved);
            Features.set(Feature.POWER, power);
        }
        h.succeed();
    }

    /** {@code features.ponds.waterFeatures} off: the features stand dry (state off) and add nothing. */
    @GameTest(template = EMPTY, batch = "bettacraft_pond_lines_switch", timeoutTicks = 200)
    public static void pondWaterFeaturesSwitchOff(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        boolean on = Features.own(Feature.POND_WATER_FEATURES);
        try {
            Features.set(Feature.POND_WATER_FEATURES, false);
            PondGameTests.Basin b = basin(h);
            Features3 f = features(h);
            PondPumpBlockEntity be = PondGameTests.pump(h, b.pump());
            be.rescan(level);
            be.setRole(Direction.UP, PondFaceRole.FEATURE);
            run(h, be, 2);
            WaterFeatureBlockEntity x = feature(h, f.spout());
            h.assertTrue(!x.running() && x.state() == WaterFeatureBlockEntity.State.OFF, "switched off: " + x.state());
            h.assertTrue(be.waterFeatures().oxygen() == 0, "no oxygen from them");
            Features.set(Feature.POND_WATER_FEATURES, true);
            run(h, be, 2);
            h.assertTrue(feature(h, f.spout()).running(), "on again: it runs");
        } finally {
            Features.set(Feature.POND_WATER_FEATURES, on);
        }
        h.succeed();
    }

    /** A filter's return through a water feature: supply to "to filter", the outlet's line to a spout at the pond; the spout runs on the filter's flow. */
    @GameTest(template = EMPTY, batch = "bettacraft_pond_lines", timeoutTicks = 200)
    public static void pondFilterReturnsThroughAFeature(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        PondGameTests.Basin b = basin(h);
        FilterPumpHeadBlockEntity head = filter(h);
        supply(h, 8);
        // the return: (4,4,3) north to (4,4,1), east along z 1 to (12,4,1) behind the spout
        h.setBlock(new BlockPos(12, 4, 2), ModBlocks.WATER_SPOUT.get().defaultBlockState().setValue(WaterFeatureBlock.FACING, Direction.SOUTH));
        pipes(h, new BlockPos(4, 4, 3), new BlockPos(4, 4, 2), new BlockPos(4, 4, 1));
        for (int x = 5; x <= 12; x++) pipes(h, new BlockPos(x, 4, 1));
        FilterLinesGameTests.apart(h, new BlockPos(4, 3, 3), new BlockPos(4, 4, 3));
        settle(h);
        PondPumpBlockEntity be = PondGameTests.pump(h, b.pump());
        be.rescan(level);
        be.setRole(Direction.WEST, PondFaceRole.TO_FILTER);
        PondDevices.Devices d = devices(h, be);
        h.assertTrue(d.filters().contains(head) && d.issues().isEmpty(), "the return comes back through the spout: " + d.filters() + " " + d.issues());
        h.assertTrue(d.features().size() == 1 && d.features().getFirst().source() == WaterFeatureBlockEntity.Source.FILTER, "the spout is fed by the filter: " + d.features());
        head.run(level, true);
        run(h, be, 4, head);
        WaterFeatureBlockEntity x = feature(h, new BlockPos(12, 4, 2));
        h.assertTrue(x.running() && x.source() == WaterFeatureBlockEntity.Source.FILTER && x.flow() > 0, "it runs on the filter's flow: " + x.state() + " " + x.flow());
        h.succeed();
    }

    /**
     * An M72 pond: a pump saved with data version 2 whose filter has its supply on the west side and its return over the top gets the
     * roles "to filter" and "from filter" from its lines and keeps its filter; one whose return goes nowhere keeps it too (the M72 rule)
     * until the player sets a role. Saved again as version 3 with its roles.
     */
    @GameTest(template = EMPTY, batch = "bettacraft_pond_lines", timeoutTicks = 200)
    public static void pondMigrationM72PipedFilter(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        PondGameTests.Basin b = basin(h);
        FilterPumpHeadBlockEntity head = filter(h);
        supply(h, 8);
        returnOverTheTop(h);
        settle(h);
        PondPumpBlockEntity be = PondGameTests.pump(h, b.pump());
        CompoundTag pond = new CompoundTag();
        pond.putInt("v", 2);
        org.overengineer.bettacraft.util.NbtCompat.putUUID(pond, "id", java.util.UUID.nameUUIDFromBytes("m72 pond".getBytes(java.nio.charset.StandardCharsets.UTF_8)));
        pond.putFloat("temp", 20.0F);
        pond.putBoolean("formed", true);
        pond.putBoolean("ext_told", false);
        CompoundTag tag = new CompoundTag();
        tag.put("pond", pond);
        tag.putString("status", "pond");
        be.loadCustomOnly(org.overengineer.bettacraft.util.NbtCompat.input(level.registryAccess(), tag));
        h.assertTrue(be.data().legacyLines(), "an M72 pump keeps the M72 rule");
        be.rescan(level);
        PondDevices.Devices d = devices(h, be);
        h.assertTrue(be.role(Direction.WEST) == PondFaceRole.TO_FILTER && be.role(Direction.UP) == PondFaceRole.FROM_FILTER,
                "the roles from its lines: " + be.role(Direction.WEST) + " " + be.role(Direction.UP));
        h.assertTrue(d.filters().contains(head), "its filter works: " + d.filters());
        CompoundTag saved = be.saveCustomOnly(level.registryAccess());
        h.assertTrue(saved.getCompoundOrEmpty("pond").getIntOr("v", 0) == org.overengineer.bettacraft.pond.PondData.VERSION && saved.getCompoundOrEmpty("pond").getByteArray("faces").orElse(new byte[0]).length == 6, "saved as the current version: " + saved.getCompoundOrEmpty("pond"));
        // the return cut off: still counted by the M72 rule (the supply line touches the filter) until a role is set
        level.setBlock(h.absolutePos(new BlockPos(9, 4, 3)), Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
        settle(h);
        h.assertTrue(devices(h, be).filters().contains(head), "the M72 rule: a filter on a line counts");
        be.setRole(Direction.UP, PondFaceRole.OFF);
        d = devices(h, be);
        h.assertTrue(!be.data().legacyLines() && !d.filters().contains(head) && d.issues().stream().anyMatch(i -> i.key().equals("no_return")),
                "a role set: the M74 rule, the filter has no return: " + d.filters() + " " + d.issues());
        h.succeed();
    }

    /**
     * The showcase pond of the water features ({@link org.overengineer.bettacraft.command.DevShowcaseM74}): built, then left to the world's
     * own ticks for 12 seconds: its filter still works through the bundle and all four features still run.
     */
    @GameTest(template = EMPTY, batch = "bettacraft_pond_lines", timeoutTicks = 400)
    public static void pondShowcaseKeepsRunning(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        for (BlockPos q : BlockPos.betweenClosed(h.absolutePos(new BlockPos(0, 1, 0)), h.absolutePos(new BlockPos(31, 4, 31)))) level.setBlock(q, Blocks.DIRT.defaultBlockState(), 2);
        java.util.Map<String, BlockPos> at = org.overengineer.bettacraft.command.DevShowcaseM74.pond(level, h.absolutePos(new BlockPos(1, 7, 2)));
        h.assertTrue(org.overengineer.bettacraft.command.DevShowcaseM74.PROBLEMS.isEmpty(), "built: " + org.overengineer.bettacraft.command.DevShowcaseM74.PROBLEMS);
        h.runAfterDelay(240, () -> {
            for (String k : List.of("spout", "fall1", "fall2", "fountain")) {
                WaterFeatureBlockEntity f = level.getBlockEntity(at.get(k)) instanceof WaterFeatureBlockEntity x ? x : null;
                h.assertTrue(f != null && f.running(), k + " still runs: " + (f == null ? "none" : f.state()) + " lanes " +
                        ((PondPumpBlockEntity) level.getBlockEntity(at.get("pump"))).devices().lanes() + " below " + level.getBlockState(at.get("pump").below())
                        + " " + java.util.Arrays.toString(org.overengineer.bettacraft.plumbing.Pipes.slotsAt(level, at.get("pump").below())) + " south " + level.getBlockState(at.get("pump").south()));
            }
            PondPumpBlockEntity be = (PondPumpBlockEntity) level.getBlockEntity(at.get("pump"));
            h.assertTrue(be.multiblockFilters() == 1, "the filter runs through the bundle: " + be.devices().filters() + " " + be.devices().issues());
            h.succeed();
        });
    }

    // ------------------------------------------------------------------ M76

    /**
     * M76 (N6): the lower stone of a cascade with a pipe of its own is fed with the cascade and not a second time on its own (it was
     * fed twice and its oxygen counted twice): still three feeds, the cascade of two, every stone in exactly one feed.
     */
    @GameTest(template = EMPTY, batch = "bettacraft_pond_lines", timeoutTicks = 200)
    public static void pondCascadeStoneWithItsOwnPipeCountsOnce(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        PondGameTests.Basin b = basin(h);
        Features3 f = features(h);
        // the lower stone's own pipe: at its back (14, 4, 1), joined to the line at (14, 4, 0)
        pipes(h, new BlockPos(14, 4, 1));
        settle(h);
        PondPumpBlockEntity be = PondGameTests.pump(h, b.pump());
        be.overrides.air = 20F;
        be.setRole(Direction.UP, PondFaceRole.FEATURE);
        be.setRole(Direction.DOWN, PondFaceRole.FEATURE);
        be.rescan(level);
        run(h, be, 3);
        PondDevices.Devices d = be.devices();
        WaterFeatureBlockEntity lower = feature(h, f.fall2());
        boolean onLine = d.lanes().stream().anyMatch(l -> l.use() == PondLines.Use.FEATURE && PondWaterFeatures.on(level, l.network()).contains(lower));
        h.assertTrue(onLine, "the lower stone has a pipe of its own on the feature line");
        long times = d.features().stream().mapToLong(x -> x.chain().stream().filter(s -> s == lower).count()).sum();
        h.assertTrue(times == 1, "the lower stone is in one feed: " + times);
        java.util.Set<WaterFeatureBlockEntity> all = new java.util.HashSet<>();
        int stones = 0;
        for (PondWaterFeatures.Feed x : d.features()) {
            stones += x.chain().size();
            all.addAll(x.chain());
        }
        h.assertTrue(all.size() == stones && stones == 4, "every feature in one feed: " + stones + " in feeds, " + all.size() + " different");
        h.assertTrue(d.features().size() == 3, "three feeds (the cascade is one): " + d.features().size());
        h.assertTrue(lower.running() && lower.cascade() == 1, "the lower stone runs as the cascade's second step: " + lower.state() + " " + lower.cascade());
        PondWaterFeatures.Feed cascade = d.features().stream().filter(x -> x.chain().size() == 2).findFirst().orElse(null);
        h.assertTrue(cascade != null && Math.abs(PondWaterFeatures.weight(cascade) - 1.5) < 1e-9, "a cascade of two weighs 1.5");
        h.succeed();
    }

    /**
     * M76 (U3, Prüfweg): the pump does not look for its devices every care step: they are kept (five seconds, or until a pipe changes).
     * Logs how long one search takes with a line of 512 pipes (the review's worry was long pond lines).
     */
    @GameTest(template = EMPTY, batch = "bettacraft_pond_lines", timeoutTicks = 200)
    public static void pondDevicesAreKeptBetweenCareSteps(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        PondGameTests.Basin b = basin(h);
        features(h);
        // a long line: up from behind the first stone and a field of 16 x 32 pipes at y 7 (above the pond)
        pipes(h, new BlockPos(14, 6, 0));
        for (int z = 0; z < 16; z++) for (int x = 0; x < 32; x++) pipes(h, new BlockPos(x, 7, z));
        settle(h);
        PondPumpBlockEntity be = PondGameTests.pump(h, b.pump());
        be.overrides.air = 20F;
        be.setRole(Direction.UP, PondFaceRole.FEATURE);
        be.rescan(level);
        PondCare.care(level, be, 20);
        PondDevices.Devices first = be.devices();
        int nodes = first.lanes().stream().mapToInt(l -> l.network().size()).max().orElse(0);
        h.assertTrue(nodes > 512, "the long line: " + nodes + " pipes");
        for (int i = 0; i < 5; i++) PondCare.care(level, be, 20);
        h.assertTrue(be.devices() == first, "the devices are kept between care steps");
        PondDevices.find(level, be);
        long t0 = System.nanoTime();
        int n = 20;
        for (int i = 0; i < n; i++) PondDevices.find(level, be);
        double us = (System.nanoTime() - t0) / 1e3 / n;
        org.slf4j.LoggerFactory.getLogger("bettacraft/gametest").info("[gametest] M76 U3: one device search of a pond with a line of {} pipes: {} us",
                nodes, String.format(java.util.Locale.ROOT, "%.1f", us));
        h.succeed();
    }
}
