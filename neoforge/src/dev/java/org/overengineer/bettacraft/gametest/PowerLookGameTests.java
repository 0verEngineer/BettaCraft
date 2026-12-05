package org.overengineer.bettacraft.gametest;

import org.overengineer.bettacraft.gametest.framework.GameTestFailure;
import java.util.function.BooleanSupplier;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import org.overengineer.bettacraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.material.Fluids;
import org.overengineer.bettacraft.gametest.framework.GameTestHolder;
import org.overengineer.bettacraft.gametest.framework.PrefixGameTestTemplate;
import org.overengineer.bettacraft.BettaCraft;
import org.overengineer.bettacraft.compat.info.InfoData;
import org.overengineer.bettacraft.config.ServerConfig;
import org.overengineer.bettacraft.equipment.AirPumpBlockEntity;
import org.overengineer.bettacraft.equipment.CabinetBlock;
import org.overengineer.bettacraft.equipment.CabinetBlockEntity;
import org.overengineer.bettacraft.equipment.ExternalFilterBlock;
import org.overengineer.bettacraft.equipment.TankLightBlock;
import org.overengineer.bettacraft.filter.FilterChamberBlockEntity;
import org.overengineer.bettacraft.filter.FilterPartBlock;
import org.overengineer.bettacraft.filter.FilterPumpHeadBlockEntity;
import org.overengineer.bettacraft.filter.MultiblockFilter;
import org.overengineer.bettacraft.platform.fluid.FluidStack;
import org.overengineer.bettacraft.platform.fluid.IFluidHandler;
import org.overengineer.bettacraft.plumbing.WaterPumpBlock;
import org.overengineer.bettacraft.plumbing.WaterPumpBlockEntity;
import org.overengineer.bettacraft.registry.ModBlocks;
import org.overengineer.bettacraft.registry.ModItems;
import org.overengineer.bettacraft.tank.PowerLook;
import org.overengineer.bettacraft.tank.TankAeration;
import org.overengineer.bettacraft.tank.TankBlockEntity;
import org.overengineer.bettacraft.tank.TankEquipment;
import org.overengineer.bettacraft.tank.TankPower;
import org.overengineer.bettacraft.tank.interior.InteriorManager;
import org.overengineer.bettacraft.tank.interior.InteriorRegion;
import org.overengineer.bettacraft.tank.interior.Substrate;
import org.overengineer.bettacraft.terrarium.HeatMatBlock;
import org.overengineer.bettacraft.terrarium.MisterBlockEntity;
import org.overengineer.bettacraft.terrarium.TankClimate;

/**
 * M69.5 point 13: a device that does not work for lack of power looks off (no jet, bubbles, sound, glow, running state) and the
 * overlays say "No power"; with FE it runs again; with {@code power.costs} OFF it runs as before. One test per device that runs on
 * the tank's store (external filter, cabinet filter, internal filter and flow pump, air pump and air stone, light, heat mat,
 * mister) and on its own store (water pump, multiblock filter pump head, crucible). The food maker, fertilizer maker, CO2
 * station, monitor and water change controller are checked in their own tests ({@code FoodMakerGameTests},
 * {@code FertilizerGameTests}, {@code Co2GameTests}, {@code MonitorGameTests}, {@code CrankGameTests}). The tank's groups go to
 * the clients in the controller's update tag ({@link PowerLook#MASK_KEY}): the client draws by that.
 */
@GameTestHolder(BettaCraft.MOD_ID)
@PrefixGameTestTemplate(false)
public final class PowerLookGameTests {
    private static final String EMPTY = "empty_32x10x32";

    private PowerLookGameTests() {}

    // ------------------------------------------------------------------ helpers

    private static int sentMask(GameTestHelper h, TankBlockEntity c) {
        return PowerLook.maskOf(c.getUpdateTag(h.getLevel().registryAccess()));
    }

    private static boolean noPowerLine(GameTestHelper h, BlockPos abs) {
        var d = h.getLevel().getBlockState(abs).getBlock() instanceof org.overengineer.bettacraft.tank.TankBlock ? InfoData.tank(h.getLevel(), abs)
                : InfoData.block(h.getLevel(), abs);
        return d != null && (d.getBooleanOr("no_power", false) || d.getBooleanOr("unpowered", false));
    }

    /**
     * The cycle of a device on the tank's store: OFF (runs, nothing sent, no line), EASY with an empty store (looks off, its group
     * is sent, the overlay line), EASY with FE (runs again). {@code step} is one care step of the device.
     */
    private static void cycle(GameTestHelper h, TankBlockEntity c, int group, BlockPos device, Runnable step, BooleanSupplier running, String what) {
        PowerSettings.costs(ServerConfig.PowerCosts.OFF);
        c.getTank().setPowerBuffer(0);
        step.run();
        h.assertTrue(running.getAsBoolean(), what + ": runs at costs OFF");
        h.assertTrue((sentMask(h, c) & group) == 0 && !noPowerLine(h, device), what + ": nothing lacks power at costs OFF (sent " + sentMask(h, c) + ")");
        PowerSettings.costs(ServerConfig.PowerCosts.EASY);
        c.getTank().setPowerBuffer(0);
        step.run();
        h.assertTrue(!running.getAsBoolean(), what + ": looks off without power");
        h.assertTrue((sentMask(h, c) & group) != 0, what + ": its group goes to the clients (sent " + sentMask(h, c) + ")");
        h.assertTrue(noPowerLine(h, device), what + ": the overlay says No power");
        c.getTank().setPowerBuffer(500_000);
        step.run();
        h.assertTrue(running.getAsBoolean(), what + ": runs again with FE");
        h.assertTrue((sentMask(h, c) & group) == 0 && !noPowerLine(h, device), what + ": no lack sent with FE (sent " + sentMask(h, c) + ")");
    }

    private static InteriorRegion sandInterior(GameTestHelper h, TankBlockEntity c) {
        InteriorRegion r = InteriorManager.ensureRegion(h.getLevel(), c);
        ServerLevel in = InteriorManager.interiorLevel(h.getLevel().getServer());
        for (int x = 0; x < r.sizeX(); x++) for (int z = 0; z < r.sizeZ(); z++)
            Substrate.set(in, new BlockPos(r.originX() + x, InteriorRegion.FLOOR_Y, r.originZ() + z), Blocks.SAND.defaultBlockState(), false);
        return r;
    }

    // ------------------------------------------------------------------ on the tank's store

    /** The external filter: its jet, bubbles and sound follow the tank's filters ({@link PowerLook#filterRuns}). */
    @GameTest(template = EMPTY, batch = "bettacraft_powerlook_external_filter", timeoutTicks = 100)
    public static void powerLookExternalFilter(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        PowerSettings saved = PowerSettings.current();
        try {
            TankBlockEntity c = AerationGameTests.tank(h, 2, 2, 2, 2, 2, 2);
            h.setBlock(new BlockPos(2, 2, 4), ModBlocks.EXTERNAL_FILTER.get().defaultBlockState().setValue(ExternalFilterBlock.FACING, Direction.NORTH));
            TankEquipment.invalidate(c);
            BlockPos fp = h.absolutePos(new BlockPos(2, 2, 4));
            BlockEntity f = level.getBlockEntity(fp);
            cycle(h, c, PowerLook.FILTER, fp, () -> TankPower.step(level, c, 20), () -> PowerLook.filterRuns(level, f), "external filter");
        } finally {
            saved.apply();
        }
        h.succeed();
    }

    /** A filter in the cabinet under the tank: the same. */
    @GameTest(template = EMPTY, batch = "bettacraft_powerlook_cabinet_filter", timeoutTicks = 100)
    public static void powerLookCabinetFilter(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        PowerSettings saved = PowerSettings.current();
        try {
            for (int x = 2; x <= 3; x++) for (int z = 2; z <= 3; z++)
                h.setBlock(new BlockPos(x, 1, z), ModBlocks.CABINET.get().defaultBlockState().setValue(CabinetBlock.FACING, Direction.NORTH));
            TankBlockEntity c = AerationGameTests.tank(h, 2, 2, 2, 2, 2, 2);
            BlockPos cp = h.absolutePos(new BlockPos(2, 1, 2));
            if (!(level.getBlockEntity(cp) instanceof CabinetBlockEntity cab)) throw new GameTestFailure("no cabinet");
            cab.items().setStackInSlot(CabinetBlockEntity.FILTER_SLOT, new ItemStack(ModItems.EXTERNAL_FILTER.get()));
            TankEquipment.invalidate(c);
            h.assertTrue(TankEquipment.filters(level, c).contains(cab), "the cabinet's filter serves the tank");
            cycle(h, c, PowerLook.FILTER, cp, () -> TankPower.step(level, c, 20), () -> PowerLook.filterRuns(level, cab), "cabinet filter");
        } finally {
            saved.apply();
        }
        h.succeed();
    }

    /** The internal filter and the flow pump in the interior: their jets in the miniature follow the tank's filters. */
    @GameTest(template = EMPTY, batch = "bettacraft_powerlook_internal_filter", timeoutTicks = 100)
    public static void powerLookInternalFilterAndFlowPump(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        PowerSettings saved = PowerSettings.current();
        try {
            TankBlockEntity c = AerationGameTests.tank(h, 2, 2, 2, 2, 2, 2);
            InteriorRegion r = AerationGameTests.region(h, c);
            AerationGameTests.put(h, r, 4, 0, 4, AerationGameTests.anchor(ModBlocks.FILTER_SEGMENT.get()));
            c.getTank().setSalinity(35F);
            AerationGameTests.put(h, r, 12, 2, 12, AerationGameTests.anchor(ModBlocks.PUMP_SEGMENT.get()));
            PowerSettings.costs(ServerConfig.PowerCosts.EASY);
            h.assertTrue(org.overengineer.bettacraft.tank.TankWater.filterLoad(level, c) > 0, "the internal devices need FE");
            cycle(h, c, PowerLook.FILTER, c.getBlockPos(), () -> TankPower.step(level, c, 20), () -> PowerLook.filtersRun(c), "internal filter and flow pump");
        } finally {
            saved.apply();
        }
        h.succeed();
    }

    /** The air pump (its hum) and its air stones (their bubbles, the ACTIVE state) stand still without power. */
    @GameTest(template = EMPTY, batch = "bettacraft_powerlook_air", timeoutTicks = 100)
    public static void powerLookAirPumpAndStone(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        PowerSettings saved = PowerSettings.current();
        try {
            TankBlockEntity c = AerationGameTests.tank(h, 2, 2, 2, 2, 2, 2);
            InteriorRegion r = AerationGameTests.region(h, c);
            BlockPos stone = AerationGameTests.put(h, r, 4, 0, 4, ModBlocks.AIR_STONE.get().defaultBlockState());
            AirPumpBlockEntity p = AerationGameTests.pump(h, c, new BlockPos(2, 2, 1));
            cycle(h, c, PowerLook.AIR, p.getBlockPos(), () -> {
                TankPower.step(level, c, 20);
                TankAeration.step(level, c, 0.05);
            }, () -> p.airRunning() && AerationGameTests.active(h, stone) && PowerLook.airRuns(c), "air pump and air stone");
        } finally {
            saved.apply();
        }
        h.succeed();
    }

    /** A light on the tank goes dark without power. */
    @GameTest(template = EMPTY, batch = "bettacraft_powerlook_light", timeoutTicks = 100)
    public static void powerLookLight(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        PowerSettings saved = PowerSettings.current();
        try {
            TankBlockEntity c = AerationGameTests.tank(h, 2, 2, 2, 2, 2, 2);
            h.setBlock(new BlockPos(2, 4, 2), ModBlocks.TANK_LIGHT.get().defaultBlockState());
            BlockPos light = h.absolutePos(new BlockPos(2, 4, 2));
            cycle(h, c, PowerLook.LIGHT, light, () -> {
                TankPower.step(level, c, 20);
                level.getBlockState(light).tick(level, light, level.getRandom());
            }, () -> level.getBlockState(light).getValue(TankLightBlock.LIT), "light");
        } finally {
            saved.apply();
        }
        h.succeed();
    }

    /** A heat mat under a terrarium stops glowing without power. */
    @GameTest(template = EMPTY, batch = "bettacraft_powerlook_heat_mat", timeoutTicks = 100)
    public static void powerLookHeatMat(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        PowerSettings saved = PowerSettings.current();
        try {
            TankBlockEntity c = CritterGameTests.tank(h, 2, 2, 2, 2, 2, 2, 0);
            sandInterior(h, c);
            for (int x = 2; x <= 3; x++) for (int z = 2; z <= 3; z++) {
                h.setBlock(new BlockPos(x, 4, z), ModBlocks.TANK_LID.get().defaultBlockState());
                h.setBlock(new BlockPos(x, 1, z), ModBlocks.HEAT_MAT.get().defaultBlockState().setValue(HeatMatBlock.FACING, Direction.UP));
            }
            TankEquipment.invalidate(c);
            c.getTank().setTargetTemp(34F);
            BlockPos mat = h.absolutePos(new BlockPos(2, 1, 2));
            // the climate step sets the mats' duty (their FE), the power step decides, the next climate step shows it
            cycle(h, c, PowerLook.HEAT, mat, () -> {
                TankClimate.step(level, c, 1.0);
                TankPower.step(level, c, 20);
                TankClimate.step(level, c, 1.0);
            }, () -> level.getBlockState(mat).getValue(HeatMatBlock.HEATING), "heat mat");
        } finally {
            saved.apply();
        }
        h.succeed();
    }

    /** A mister does not spray (no mist particles) without power. */
    @GameTest(template = EMPTY, batch = "bettacraft_powerlook_mister", timeoutTicks = 300)
    public static void powerLookMister(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        PowerSettings saved = PowerSettings.current();
        TestGuards.atEnd(h, saved::apply); // M76: restored however the test ends
        TankBlockEntity c = CritterGameTests.tank(h, 2, 2, 2, 2, 2, 2, 0);
        sandInterior(h, c);
        for (int x = 2; x <= 3; x++) for (int z = 2; z <= 3; z++) if (x != 2 || z != 2) h.setBlock(new BlockPos(x, 4, z), ModBlocks.TANK_LID.get().defaultBlockState());
        h.setBlock(new BlockPos(2, 4, 2), ModBlocks.MISTER.get().defaultBlockState());
        TankEquipment.invalidate(c);
        BlockPos mp = h.absolutePos(new BlockPos(2, 4, 2));
        if (!(level.getBlockEntity(mp) instanceof MisterBlockEntity m)) throw new GameTestFailure("no mister");
        m.water().fill(new FluidStack(Fluids.WATER, 4000), IFluidHandler.FluidAction.EXECUTE);
        m.setSetting(95);
        try {
            PowerSettings.costs(ServerConfig.PowerCosts.EASY);
            c.getTank().setPowerBuffer(0);
            TankClimate.step(level, c, 0.005); // it wants to spray (and sprays once: the group is decided by the power step)
            TankPower.step(level, c, 20);
            h.assertTrue(!c.misterPowered() && (sentMask(h, c) & PowerLook.MIST) != 0, "no FE for the mister, sent");
            h.assertTrue(noPowerLine(h, mp), "the overlay says No power");
        } catch (RuntimeException e) {
            saved.apply();
            throw e;
        }
        int water = m.amount();
        // its spray of the first step ends (30 ticks), its block entity shows it (every 20 ticks)
        h.runAfterDelay(80, () -> {
            try {
                TankClimate.step(level, c, 0.005);
                TankPower.step(level, c, 20);
                h.assertTrue(m.amount() == water, "no water used without power: " + m.amount() + " / " + water);
                h.assertTrue(!level.getBlockState(mp).getValue(org.overengineer.bettacraft.terrarium.MisterBlock.MISTING), "no mist without power");
                c.getTank().setPowerBuffer(500_000);
                TankPower.step(level, c, 20);
                TankClimate.step(level, c, 0.005);
                h.assertTrue(c.misterPowered() && level.getBlockState(mp).getValue(org.overengineer.bettacraft.terrarium.MisterBlock.MISTING), "it mists with FE");
                PowerSettings.costs(ServerConfig.PowerCosts.OFF);
                c.getTank().setPowerBuffer(0);
                TankPower.step(level, c, 20);
                TankClimate.step(level, c, 0.005);
                h.assertTrue(c.misterPowered() && sentMask(h, c) == 0 && !noPowerLine(h, mp), "at costs OFF it mists as before");
            } finally {
                saved.apply();
            }
            h.succeed();
        });
    }

    // ------------------------------------------------------------------ on its own store

    /** The water pump stands still (ACTIVE off) without FE, also for the overlay; at costs OFF it pumps. */
    @GameTest(template = EMPTY, batch = "bettacraft_powerlook_water_pump", timeoutTicks = 100)
    public static void powerLookWaterPump(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        PowerSettings saved = PowerSettings.current();
        try {
            PlumbingGameTests.reservoir(h, new BlockPos(2, 2, 2), 16000, null);
            WaterPumpBlockEntity p = PlumbingGameTests.pump(h, new BlockPos(3, 2, 2), Direction.EAST);
            PlumbingGameTests.reservoir(h, new BlockPos(4, 2, 2), 0, null);
            BooleanSupplier active = () -> level.getBlockState(p.getBlockPos()).getValue(WaterPumpBlock.ACTIVE);
            PowerSettings.costs(ServerConfig.PowerCosts.OFF);
            h.assertTrue(PlumbingGameTests.batch(h, p) > 0 && active.getAsBoolean() && !p.lacksPower() && !noPowerLine(h, p.getBlockPos()), "pumps at costs OFF");
            PowerSettings.costs(ServerConfig.PowerCosts.EASY);
            p.energy().set(0);
            h.assertTrue(PlumbingGameTests.batch(h, p) == 0 && !active.getAsBoolean(), "stands still without FE");
            h.assertTrue(p.lacksPower() && noPowerLine(h, p.getBlockPos()), "the overlay says No power");
            p.energy().set(20000);
            h.assertTrue(PlumbingGameTests.batch(h, p) > 0 && active.getAsBoolean() && !p.lacksPower(), "pumps again with FE");
        } finally {
            saved.apply();
        }
        h.succeed();
    }

    /** The pump head of the multiblock filter: ACTIVE off without FE. */
    @GameTest(template = EMPTY, batch = "bettacraft_powerlook_pump_head", timeoutTicks = 100)
    public static void powerLookFilterPumpHead(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        PowerSettings saved = PowerSettings.current();
        try {
            MultiblockFilter.forget();
            TankBlockEntity c = PlumbingGameTests.tank(h, 0, 2, 0, 2, 2, 2);
            h.setBlock(new BlockPos(3, 2, 0), ModBlocks.FILTER_CHAMBER.get().defaultBlockState());
            h.setBlock(new BlockPos(3, 3, 0), ModBlocks.FILTER_CHAMBER.get().defaultBlockState());
            h.setBlock(new BlockPos(3, 4, 0), ModBlocks.FILTER_PUMP_HEAD.get().defaultBlockState());
            h.setBlock(new BlockPos(2, 2, 0), ModBlocks.FILTER_INLET.get().defaultBlockState().setValue(FilterPartBlock.FACING, Direction.WEST));
            h.setBlock(new BlockPos(2, 3, 0), ModBlocks.FILTER_OUTLET.get().defaultBlockState().setValue(FilterPartBlock.FACING, Direction.WEST));
            ((FilterChamberBlockEntity) level.getBlockEntity(h.absolutePos(new BlockPos(3, 2, 0)))).setMedium(new ItemStack(ModItems.FILTER_FOAM.get()));
            ((FilterChamberBlockEntity) level.getBlockEntity(h.absolutePos(new BlockPos(3, 3, 0)))).setMedium(new ItemStack(ModItems.CERAMIC_RINGS.get()));
            FilterPumpHeadBlockEntity head = (FilterPumpHeadBlockEntity) level.getBlockEntity(h.absolutePos(new BlockPos(3, 4, 0)));
            FilterLinesGameTests.guardAll(level, head.getBlockPos());
            BooleanSupplier active = () -> level.getBlockState(head.getBlockPos()).getValue(FilterPartBlock.ACTIVE);
            PowerSettings.costs(ServerConfig.PowerCosts.OFF);
            h.assertTrue(head.run(level, true) > 0 && active.getAsBoolean() && !head.lacksPower(), "runs at costs OFF: " + head.problem());
            PowerSettings.costs(ServerConfig.PowerCosts.EASY);
            head.energy().set(0);
            h.assertTrue(head.run(level, true) == 0 && !active.getAsBoolean(), "stands still without FE");
            h.assertTrue(head.lacksPower() && noPowerLine(h, head.getBlockPos()), "the overlay says No power");
            h.assertTrue(noPowerLine(h, h.absolutePos(new BlockPos(3, 2, 0))), "on its chamber too (the parts show the pump head)");
            head.energy().set(20000);
            h.assertTrue(head.run(level, true) > 0 && active.getAsBoolean() && !head.lacksPower(), "runs again with FE");
            h.assertTrue(c.getTank() != null, "tank");
        } finally {
            saved.apply();
        }
        h.succeed();
    }

    /** The live food pump: no dose without FE, "No power"; at costs OFF it pumps without FE. */
    @GameTest(template = EMPTY, batch = "bettacraft_powerlook_live_food_pump", timeoutTicks = 100)
    public static void powerLookLiveFoodPump(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        PowerSettings saved = PowerSettings.current();
        try {
            AerationGameTests.tank(h, 1, 2, 1, 2, 2, 2);
            PlumbingGameTests.pipe(h, true, new BlockPos(3, 2, 1), new BlockPos(4, 2, 1), new BlockPos(5, 2, 1));
            var b = LiveFoodGameTests.culture(h, new BlockPos(7, 2, 1), false);
            var p = LiveFoodGameTests.pump(h, new BlockPos(6, 2, 1));
            b.setWater(4000);
            b.model().population = 0.6;
            p.setDoses(0);
            p.setPortions(1);
            PowerSettings.costs(ServerConfig.PowerCosts.EASY);
            p.energy().set(0);
            p.doseNow();
            p.step(level);
            h.assertTrue(p.status() == org.overengineer.bettacraft.food.LiveFoodPumpBlockEntity.NO_POWER && p.lacksPower() && noPowerLine(h, p.getBlockPos()),
                    "no FE: " + p.status());
            PowerSettings.costs(ServerConfig.PowerCosts.OFF);
            p.doseNow();
            p.step(level);
            h.assertTrue(!p.lacksPower() && !noPowerLine(h, p.getBlockPos()), "at costs OFF no lack: " + p.status());
        } finally {
            saved.apply();
        }
        h.succeed();
    }

    /** The crucible on FE only (no lava, no fuel): not lit without FE, "No power". */
    @GameTest(template = EMPTY, batch = "bettacraft_powerlook_crucible", timeoutTicks = 100)
    public static void powerLookCrucible(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        PowerSettings saved = PowerSettings.current();
        try {
            h.setBlock(new BlockPos(2, 2, 2), ModBlocks.CRUCIBLE.get().defaultBlockState());
            BlockPos pos = h.absolutePos(new BlockPos(2, 2, 2));
            if (!(level.getBlockEntity(pos) instanceof org.overengineer.bettacraft.crucible.CrucibleBlockEntity be)) throw new GameTestFailure("no crucible");
            be.items().setStackInSlot(0, new ItemStack(net.minecraft.world.item.Items.IRON_INGOT, 4));
            be.items().setStackInSlot(1, new ItemStack(net.minecraft.world.item.Items.COAL, 1));
            be.items().setStackInSlot(2, new ItemStack(net.minecraft.world.item.Items.QUARTZ, 1));
            BooleanSupplier lit = () -> level.getBlockState(pos).getValue(org.overengineer.bettacraft.crucible.CrucibleBlock.LIT);
            PowerSettings.costs(ServerConfig.PowerCosts.EASY);
            be.energy().set(0);
            be.tick(level, pos, level.getBlockState(pos));
            h.assertTrue(!lit.getAsBoolean() && be.lacksPower() && noPowerLine(h, pos), "cold without FE, No power");
            be.energy().set(50000);
            be.tick(level, pos, level.getBlockState(pos));
            h.assertTrue(lit.getAsBoolean() && !be.lacksPower(), "lit with FE");
            PowerSettings.costs(ServerConfig.PowerCosts.OFF);
            be.tick(level, pos, level.getBlockState(pos));
            h.assertTrue(!be.lacksPower() && !noPowerLine(h, pos), "no lack at costs OFF (it needs lava or fuel as before)");
        } finally {
            saved.apply();
        }
        h.succeed();
    }
}
