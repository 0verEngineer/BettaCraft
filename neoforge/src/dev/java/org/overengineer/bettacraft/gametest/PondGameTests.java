package org.overengineer.bettacraft.gametest;

import java.util.List;
import net.minecraft.core.BlockPos;
import org.overengineer.bettacraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import org.overengineer.bettacraft.gametest.framework.GameTestHolder;
import org.overengineer.bettacraft.gametest.framework.PrefixGameTestTemplate;
import org.overengineer.bettacraft.BettaCraft;
import org.overengineer.bettacraft.config.Feature;
import org.overengineer.bettacraft.config.Features;
import org.overengineer.bettacraft.config.ServerConfig;
import org.overengineer.bettacraft.entity.betta.BettaCare;
import org.overengineer.bettacraft.entity.betta.BettaData;
import org.overengineer.bettacraft.entity.betta.BettaEntity;
import org.overengineer.bettacraft.entity.betta.LifeStage;
import org.overengineer.bettacraft.entity.tankmate.TankmateCare;
import org.overengineer.bettacraft.entity.tankmate.TankmateEntity;
import org.overengineer.bettacraft.command.DevPonds;
import org.overengineer.bettacraft.equipment.ExternalFilterBlockEntity;
import org.overengineer.bettacraft.equipment.FilterHeaters;
import org.overengineer.bettacraft.filter.FilterPumpHeadBlockEntity;
import org.overengineer.bettacraft.filter.MultiblockFilter;
import org.overengineer.bettacraft.genetics.BettaGenotype;
import org.overengineer.bettacraft.pond.PondBreeding;
import org.overengineer.bettacraft.pond.PondCare;
import org.overengineer.bettacraft.pond.PondDevices;
import org.overengineer.bettacraft.pond.PondPumpBlockEntity;
import org.overengineer.bettacraft.pond.PondScan;
import org.overengineer.bettacraft.pond.PondStatus;
import org.overengineer.bettacraft.pond.Ponds;
import org.overengineer.bettacraft.registry.ModBlocks;
import org.overengineer.bettacraft.registry.ModEntities;
import org.overengineer.bettacraft.registry.ModItems;
import org.overengineer.bettacraft.tank.TankTemperature;
import org.overengineer.bettacraft.tankmates.TankmateGenes;
import org.overengineer.bettacraft.tankmates.TankmateSpecies;

/**
 * M71 part A GameTests: the pond. A dug and filled basin with a pond pump at its edge is found (water blocks, depth, surface, sky,
 * the index), water behind a wall is not counted and a second pump at the same water is the secondary one; the size limit (too
 * big at the limit + 1, a pond again when made smaller); open water (the biome tag through the pump's test seam; walled off a pond
 * again, the data kept); a betta and a neon tetra in a cold pond are stressed by the temperature, a heater filter on a pipe at
 * the pump warms it; winter (the surface freezes, less oxygen comes in, the heater thaws it); a salt pond (salt shock for the neon,
 * the clownfish is fine); rain and evaporation of the level; breeding of a betta pair and a zebra danio pair into young; every
 * switch of the ponds off; and the time of a 1024-block scan and care step. Deterministic: the weather of each pump is fixed by
 * its test seams, the care and the scans run directly.
 */
@GameTestHolder(BettaCraft.MOD_ID)
@PrefixGameTestTemplate(false)
public final class PondGameTests {
    private static final String EMPTY = "empty_32x10x32";

    private PondGameTests() {}

    /** A pond basin of {@code w} x {@code d} x {@code depth} water at (x0, 2, z0), stone walls and floor; the pump in the wall. */
    record Basin(BlockPos pump, int x0, int z0, int w, int d, int depth) {}

    static Basin basin(GameTestHelper h, int x0, int z0, int w, int d, int depth) {
        for (int x = x0 - 1; x <= x0 + w; x++) {
            for (int z = z0 - 1; z <= z0 + d; z++) {
                for (int y = 1; y <= depth + 1; y++) {
                    boolean wall = x < x0 || x >= x0 + w || z < z0 || z >= z0 + d || y == 1;
                    h.setBlock(new BlockPos(x, y, z), wall ? Blocks.STONE.defaultBlockState() : Blocks.WATER.defaultBlockState());
                }
            }
        }
        BlockPos pump = new BlockPos(x0 - 1, depth + 1, z0);
        h.setBlock(pump, ModBlocks.POND_PUMP.get().defaultBlockState());
        return new Basin(pump, x0, z0, w, d, depth);
    }

    static PondPumpBlockEntity pump(GameTestHelper h, BlockPos rel) {
        if (h.getLevel().getBlockEntity(h.absolutePos(rel)) instanceof PondPumpBlockEntity be) {
            be.overrides.raining = false;
            be.overrides.day = true;
            return be;
        }
        throw new org.overengineer.bettacraft.gametest.framework.GameTestFailure("no pond pump at " + rel);
    }

    static BettaEntity betta(GameTestHelper h, BlockPos rel, boolean female, long seed) {
        ServerLevel level = h.getLevel();
        BettaEntity b = ModEntities.BETTA.get().create(level, net.minecraft.world.entity.EntitySpawnReason.MOB_SUMMONED);
        b.setBettaData(BettaData.create(BettaGenotype.randomDomestic(RandomSource.create(seed)), female, 0));
        BlockPos p = h.absolutePos(rel);
        b.snapTo(p.getX() + 0.5, p.getY() + 0.3, p.getZ() + 0.5, 0F, 0F);
        level.addFreshEntity(b);
        return b;
    }

    static TankmateEntity mate(GameTestHelper h, BlockPos rel, TankmateSpecies s, boolean female) {
        ServerLevel level = h.getLevel();
        TankmateEntity m = ModEntities.TANKMATES.get(s).get().create(level, net.minecraft.world.entity.EntitySpawnReason.MOB_SUMMONED);
        m.setup(TankmateGenes.wild(s), female, LifeStage.ADULT, 0);
        BlockPos p = h.absolutePos(rel);
        m.snapTo(p.getX() + 0.5, p.getY() + 0.3, p.getZ() + 0.5, 0F, 0F);
        level.addFreshEntity(m);
        return m;
    }

    /**
     * An external filter with two large heaters beside a glass pipe at the pump (on the land side). M72: it does nothing for the
     * pond.
     */
    static ExternalFilterBlockEntity externalFilter(GameTestHelper h, Basin b) {
        BlockPos p1 = b.pump().west();
        h.setBlock(p1, ModBlocks.GLASS_PIPE.get().defaultBlockState());
        BlockPos f = p1.north();
        h.setBlock(f, ModBlocks.EXTERNAL_FILTER.get().defaultBlockState());
        if (!(h.getLevel().getBlockEntity(h.absolutePos(f)) instanceof ExternalFilterBlockEntity filter)) throw new org.overengineer.bettacraft.gametest.framework.GameTestFailure("no filter");
        filter.insertHeater(new ItemStack(ModItems.HEATER_LARGE.get()));
        filter.insertHeater(new ItemStack(ModItems.HEATER_LARGE.get()));
        return filter;
    }

    /**
     * M72: a multiblock filter on the pump (inlet on the pump, two ceramic chambers over the wall and the water, the outlet into
     * the water, the pump head on top) with these heaters in its slots.
     */
    static FilterPumpHeadBlockEntity mbFilter(GameTestHelper h, Basin b, net.minecraft.world.item.Item... heaters) {
        return DevPonds.multiblockFilter(h.getLevel(), h.absolutePos(b.pump()), net.minecraft.core.Direction.EAST, 2, ModItems.CERAMIC_RINGS.get(), heaters);
    }

    /** {@code days} of care in 20 steps, the multiblock filter running after each (it serves the pond in its next batch). */
    private static void care(GameTestHelper h, PondPumpBlockEntity be, FilterPumpHeadBlockEntity head, double days) {
        for (int i = 0; i < 20; i++) {
            PondCare.care(h.getLevel(), be, Math.round(days / 20 * 24000));
            head.run(h.getLevel(), false);
        }
    }

    private static void care(GameTestHelper h, PondPumpBlockEntity be, double days) {
        for (int i = 0; i < 20; i++) PondCare.care(h.getLevel(), be, Math.round(days / 20 * 24000));
    }

    // ------------------------------------------------------------------ detection

    /** A 5 x 5 x 2 basin is a pond of 50 blocks; water behind the wall is not; a second pump at the same water is secondary. */
    @GameTest(template = EMPTY, batch = "bettacraft_pond", timeoutTicks = 100)
    public static void pondDetectsADugPond(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        Basin b = basin(h, 3, 3, 5, 5, 2);
        // water outside the wall (not joined)
        h.setBlock(new BlockPos(10, 3, 4), Blocks.WATER.defaultBlockState());
        h.setBlock(new BlockPos(3, 2, 4), Blocks.SEAGRASS.defaultBlockState()); // a plant in the water
        PondPumpBlockEntity be = pump(h, b.pump());
        PondScan.Result r = be.rescan(level);
        h.assertTrue(r.status() == PondStatus.POND, "a pond: " + r.status());
        h.assertTrue(r.waterBlocks() == 50, "50 water blocks: " + r.waterBlocks());
        h.assertTrue(r.depth() == 2 && r.surface().length == 25, "2 deep, 25 surface blocks: " + r.depth() + " " + r.surface().length);
        h.assertTrue(r.skySurface().length == 25, "the sky over the whole surface: " + r.skySurface().length);
        h.assertTrue(r.plants().size() == 1, "the seagrass: " + r.plants().size());
        h.assertTrue(r.substrate().getOrDefault("minecraft:stone", 0) == 25, "stone at the bottom: " + r.substrate());
        h.assertTrue(Ponds.at(level, h.absolutePos(new BlockPos(5, 2, 5))) == be, "in the index");
        h.assertTrue(!Ponds.isPondWater(level, h.absolutePos(new BlockPos(10, 3, 4))), "the water behind the wall is not the pond's");
        // a second pump at the opposite wall: the first (lower x) controls
        BlockPos second = new BlockPos(3 + 5, 3, 3 + 4);
        h.setBlock(second, ModBlocks.POND_PUMP.get().defaultBlockState());
        PondPumpBlockEntity be2 = pump(h, second);
        PondScan.Result r2 = be2.rescan(level);
        h.assertTrue(r2.status() == PondStatus.SECONDARY && h.absolutePos(b.pump()).equals(r2.primary()), "the second is secondary: " + r2.status() + " " + r2.primary());
        h.assertTrue(be.rescan(level).status() == PondStatus.POND, "the first stays the pond");
        h.assertTrue(PondCare.hostOf(level, betta(h, new BlockPos(5, 2, 5), false, 1)) == be, "a fish in its water lives with it");
        h.succeed();
    }

    /** Above ponds.maxWaterBlocks: too big; made smaller: a pond again (the data stays). */
    @GameTest(template = EMPTY, batch = "bettacraft_pond_config", timeoutTicks = 100)
    public static void pondSizeLimit(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        int saved = ServerConfig.POND_MAX_WATER_BLOCKS.get();
        try {
            ServerConfig.POND_MAX_WATER_BLOCKS.set(49);
            Basin b = basin(h, 3, 3, 5, 5, 2);
            PondPumpBlockEntity be = pump(h, b.pump());
            h.assertTrue(be.rescan(level).status() == PondStatus.TOO_BIG, "50 blocks at a limit of 49: too big");
            h.assertTrue(!Ponds.isPondWater(level, h.absolutePos(new BlockPos(5, 2, 5))), "not in the index");
            h.setBlock(new BlockPos(7, 2, 7), Blocks.STONE.defaultBlockState());
            PondScan.Result r = be.rescan(level);
            h.assertTrue(r.status() == PondStatus.POND && r.waterBlocks() == 49, "smaller: a pond again: " + r.status() + " " + r.waterBlocks());
        } finally {
            ServerConfig.POND_MAX_WATER_BLOCKS.set(saved);
        }
        h.succeed();
    }

    /** Water that reaches open water (a river biome, here the pump's test seam) is no pond; walled off it is, with its data. */
    @GameTest(template = EMPTY, batch = "bettacraft_pond", timeoutTicks = 100)
    public static void pondOpenWater(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        Basin b = basin(h, 3, 3, 5, 5, 2);
        PondPumpBlockEntity be = pump(h, b.pump());
        h.assertTrue(be.rescan(level).status() == PondStatus.POND, "a pond first");
        be.data().setQuality(0.7F);
        int riverX = h.absolutePos(new BlockPos(7, 0, 0)).getX();
        be.overrides.open = p -> p.getX() == riverX; // the column x = 7 is "river"
        h.assertTrue(be.rescan(level).status() == PondStatus.OPEN, "open water");
        h.assertTrue(!Ponds.isPondWater(level, h.absolutePos(new BlockPos(5, 2, 5))), "out of the index");
        for (int z = 3; z < 8; z++) for (int y = 2; y <= 3; y++) h.setBlock(new BlockPos(7, y, z), Blocks.STONE.defaultBlockState());
        PondScan.Result r = be.rescan(level);
        h.assertTrue(r.status() == PondStatus.POND && r.waterBlocks() == 40, "walled off: a pond of 40: " + r.status() + " " + r.waterBlocks());
        h.assertTrue(Math.abs(be.data().quality() - 0.7F) < 1e-4, "its data stayed: " + be.data().quality());
        h.assertTrue(be.data().log().stream().anyMatch(e -> e.key().equals("log.bettacraft.pond.open")), "the log says it was open");
        h.succeed();
    }

    // ------------------------------------------------------------------ care

    /** Tropical fish in a cold pond: temperature stress (the betta gets sick); a heater filter on a pipe warms the pond. */
    @GameTest(template = EMPTY, batch = "bettacraft_pond", timeoutTicks = 100)
    public static void pondColdNeedsHeater(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        Basin b = basin(h, 3, 3, 5, 5, 2);
        PondPumpBlockEntity be = pump(h, b.pump());
        be.overrides.air = 8.0F;
        be.rescan(level);
        be.data().setWaterTemp(8.0F);
        BettaEntity fish = betta(h, new BlockPos(5, 2, 5), false, 2);
        TankmateEntity neon = mate(h, new BlockPos(4, 2, 4), TankmateSpecies.NEON_TETRA, true);
        care(h, be, 0.1);
        h.assertTrue(be.waterTemp() < 10, "a cold pond: " + be.waterTemp());
        h.assertTrue(!TankTemperature.isTolerable(be.careWaterTemp()), "too cold for a betta");
        TankmateCare.advance(level, be, neon, 0.05);
        h.assertTrue((neon.stressBits() & TankmateCare.STRESS_TEMP) != 0, "the neon is cold: " + Integer.toBinaryString(neon.stressBits()));
        for (int i = 0; i < 8; i++) {
            fish.health().feed();
            BettaCare.advance(level, be, fish, 1.0);
        }
        h.assertTrue(fish.health().isSick(), "eight cold days: the betta is sick");
        // M72: a multiblock filter with two large heaters on the pump: the pond warms up to its target
        FilterPumpHeadBlockEntity head = mbFilter(h, b, ModItems.HEATER_LARGE.get(), ModItems.HEATER_LARGE.get());
        PondDevices.Devices dev = PondDevices.find(level, h.absolutePos(b.pump()));
        h.assertTrue(dev.filters().size() == 1 && dev.heaterBlocks() == 128, "the multiblock filter on the pump works for the pond: " + dev.filters().size() + " " + dev.heaterBlocks());
        be.data().setTargetTemp(26);
        care(h, be, head, 10.0);
        h.assertTrue(be.waterTemp() > 24.5, "heated: " + be.waterTemp());
        TankmateCare.advance(level, be, neon, 0.05);
        h.assertTrue((neon.stressBits() & TankmateCare.STRESS_TEMP) == 0, "the neon is warm now");
        h.succeed();
    }

    /** Winter: below 0 C the open surface freezes over (less oxygen comes in); a heater keeps the water warm and thaws it. */
    @GameTest(template = EMPTY, batch = "bettacraft_pond", timeoutTicks = 100)
    public static void pondWinterFreezesAndHeaterThaws(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        Basin b = basin(h, 3, 3, 5, 5, 2);
        PondPumpBlockEntity be = pump(h, b.pump());
        be.overrides.air = -10.0F;
        be.rescan(level);
        be.data().setWaterTemp(2.0F);
        PondCare.care(level, be, 20);
        double open = be.oxygenExchange();
        for (int i = 0; i < 20; i++) PondCare.care(level, be, 20);
        h.assertTrue(be.frozen(), "frozen over: " + be.iceBlocks());
        h.assertTrue(level.getBlockState(h.absolutePos(new BlockPos(5, 3, 5))).is(Blocks.ICE), "vanilla ice on the surface");
        h.assertTrue(level.getBlockState(h.absolutePos(new BlockPos(5, 2, 5))).is(Blocks.WATER), "water under the ice");
        h.assertTrue(be.rescan(level).status() == PondStatus.POND, "still the same pond under the ice");
        PondCare.care(level, be, 20);
        h.assertTrue(be.oxygenExchange() < open * 0.5, "the ice stops the oxygen exchange: " + open + " -> " + be.oxygenExchange());
        h.assertTrue(be.waterTemp() >= 0.5F, "the water stays liquid: " + be.waterTemp());
        FilterPumpHeadBlockEntity head = mbFilter(h, b, ModItems.HEATER_LARGE.get(), ModItems.HEATER_LARGE.get());
        be.data().setTargetTemp(26);
        care(h, be, head, 10.0);
        for (int i = 0; i < 10; i++) {
            PondCare.care(level, be, 20);
            head.run(level, false);
        }
        h.assertTrue(be.waterTemp() > 20 && !be.frozen() && be.iceBlocks() == 0, "heated: thawed: " + be.waterTemp() + " ice " + be.iceBlocks());
        h.assertTrue(be.data().log().stream().anyMatch(e -> e.key().equals("log.bettacraft.pond.thawed")), "the log says it thawed");
        h.succeed();
    }

    /** A salt pond: salt shock for the neon (fresh water), none for the clownfish (sea water). */
    @GameTest(template = EMPTY, batch = "bettacraft_pond", timeoutTicks = 100)
    public static void pondSaltWater(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        Basin b = basin(h, 3, 3, 5, 5, 2);
        PondPumpBlockEntity be = pump(h, b.pump());
        be.overrides.air = 26.0F;
        be.rescan(level);
        be.data().setWaterTemp(26.0F);
        be.data().setSalinity(35.0F);
        TankmateEntity neon = mate(h, new BlockPos(4, 2, 4), TankmateSpecies.NEON_TETRA, true);
        TankmateEntity clown = mate(h, new BlockPos(6, 2, 6), TankmateSpecies.OCELLARIS_CLOWNFISH, true);
        PondCare.care(level, be, 20);
        neon.health().feed();
        clown.health().feed();
        TankmateCare.advance(level, be, neon, 0.05);
        TankmateCare.advance(level, be, clown, 0.05);
        var p = BettaCare.params();
        h.assertTrue((neon.stressBits() & TankmateCare.STRESS_WATER) != 0 && neon.health().healthFraction(p) < 0.95F,
                "salt shock for the neon: " + neon.health().healthFraction(p));
        h.assertTrue((clown.stressBits() & TankmateCare.STRESS_WATER) == 0 && clown.health().healthFraction(p) > 0.99F,
                "the clownfish is fine: " + clown.health().healthFraction(p) + " " + Integer.toBinaryString(clown.stressBits()));
        h.succeed();
    }

    /** Rain tops the level up and dilutes the nitrate; sun and warmth evaporate it again (the nitrate stays behind). */
    @GameTest(template = EMPTY, batch = "bettacraft_pond", timeoutTicks = 100)
    public static void pondRainAndEvaporation(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        Basin b = basin(h, 3, 3, 5, 5, 2);
        PondPumpBlockEntity be = pump(h, b.pump());
        be.overrides.air = 25.0F;
        be.rescan(level);
        be.data().setWaterTemp(25.0F);
        be.data().setLevelPct(70);
        be.data().setNitrate(40);
        be.overrides.raining = true;
        care(h, be, 1.0);
        double rained = be.data().levelPct();
        h.assertTrue(rained > 80, "a day of rain tops it up: " + rained);
        h.assertTrue(be.data().nitrate() < 40, "and dilutes the nitrate: " + be.data().nitrate());
        float n = be.data().nitrate();
        be.overrides.raining = false;
        be.overrides.air = 32.0F;
        be.data().setWaterTemp(32.0F);
        care(h, be, 2.0);
        h.assertTrue(be.data().levelPct() < rained - 2, "sun and warmth evaporate it: " + rained + " -> " + be.data().levelPct());
        h.assertTrue(be.data().nitrate() > n - 1e-3, "the nitrate stays behind");
        h.succeed();
    }

    /** A fit betta pair and a zebra danio pair at their breeding temperature among plants: young hatch in the pond. */
    @GameTest(template = EMPTY, batch = "bettacraft_pond", timeoutTicks = 100)
    public static void pondBreedsYoung(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        Basin b = basin(h, 3, 3, 6, 6, 3);
        PondPumpBlockEntity be = pump(h, b.pump());
        be.overrides.air = 26.5F;
        for (int x = 3; x < 9; x += 2) h.setBlock(new BlockPos(x, 2, 4), Blocks.SEAGRASS.defaultBlockState());
        be.rescan(level);
        be.data().setWaterTemp(26.5F);
        BettaEntity male = betta(h, new BlockPos(5, 3, 5), false, 3), female = betta(h, new BlockPos(6, 3, 6), true, 4);
        TankmateEntity dm = mate(h, new BlockPos(4, 3, 7), TankmateSpecies.ZEBRA_DANIO, false), df = mate(h, new BlockPos(5, 3, 7), TankmateSpecies.ZEBRA_DANIO, true);
        PondCare.care(level, be, 20);
        for (Entity e : List.of(male, female)) ((BettaEntity) e).health().feed();
        dm.health().feed();
        df.health().feed();
        List<Entity> live = PondCare.inhabitants(level, be);
        h.assertTrue(live.size() == 4, "four animals in the pond: " + live.size());
        PondBreeding.step(level, be, live, 2.0);
        live = PondCare.inhabitants(level, be);
        long bettas = live.stream().filter(e -> e instanceof BettaEntity).count();
        long danios = live.stream().filter(e -> e instanceof TankmateEntity m && m.species() == TankmateSpecies.ZEBRA_DANIO).count();
        h.assertTrue(bettas > 2, "betta fry hatched: " + bettas);
        h.assertTrue(danios > 2, "danio young hatched: " + danios);
        h.assertTrue(live.stream().anyMatch(e -> e instanceof BettaEntity f && f.lifeStage() == LifeStage.FRY
                && f.getBettaData().mother().isPresent() && f.getBettaData().generation() == 1), "the fry have their parents");
        h.assertTrue(be.data().log().stream().anyMatch(e -> e.key().equals("log.bettacraft.pond.betta_young")), "the log");
        h.assertTrue(female.breeding().cooldown() > 0, "the female rests");
        h.succeed();
    }

    // ------------------------------------------------------------------ switches

    /** features.ponds.* off: no pond (index, care host), no weather, no devices, no breeding. */
    @GameTest(template = EMPTY, batch = "bettacraft_pond_switches", timeoutTicks = 100)
    public static void pondSwitchesOff(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        boolean ponds = Features.own(Feature.PONDS), nature = Features.own(Feature.POND_NATURE), devices = Features.own(Feature.POND_DEVICES),
                breeding = Features.own(Feature.POND_BREEDING);
        try {
            Basin b = basin(h, 3, 3, 6, 6, 3);
            PondPumpBlockEntity be = pump(h, b.pump());
            be.overrides.air = 26.5F;
            be.rescan(level);
            BettaEntity fish = betta(h, new BlockPos(5, 3, 5), false, 5);
            // devices off: the multiblock filter does not count
            mbFilter(h, b, ModItems.HEATER_LARGE.get());
            Features.set(Feature.POND_DEVICES, false);
            h.assertTrue(PondDevices.find(level, h.absolutePos(b.pump())).filters().isEmpty(), "devices off: no filter");
            Features.set(Feature.POND_DEVICES, true);
            h.assertTrue(!PondDevices.find(level, h.absolutePos(b.pump())).filters().isEmpty(), "devices on: the filter");
            // nature off: the mild temperature, no rain
            Features.set(Feature.POND_NATURE, false);
            be.overrides.raining = true;
            be.data().setLevelPct(60);
            be.data().setTargetTemp(TankTemperature.MIN_TARGET);
            Features.set(Feature.POND_DEVICES, false);
            for (int i = 0; i < 20; i++) PondCare.care(level, be, 1200);
            h.assertTrue(Math.abs(be.data().levelPct() - 60) < 1e-6, "nature off: no rain: " + be.data().levelPct());
            h.assertTrue(Math.abs(be.airTemp() - ServerConfig.POND_MILD_TEMPERATURE.get()) < 1e-4, "nature off: the mild temperature: " + be.airTemp());
            Features.set(Feature.POND_NATURE, true);
            Features.set(Feature.POND_DEVICES, true);
            // breeding off: a ready pair has no young
            Features.set(Feature.POND_BREEDING, false);
            be.overrides.raining = false;
            be.data().setLevelPct(100);
            be.data().setWaterTemp(26.5F);
            BettaEntity female = betta(h, new BlockPos(6, 3, 6), true, 6);
            fish.health().feed();
            female.health().feed();
            PondCare.care(level, be, 48000);
            h.assertTrue(PondCare.inhabitants(level, be).size() == 2, "breeding off: no young");
            // ponds off: out of the index, no host
            Features.set(Feature.PONDS, false);
            h.assertTrue(PondCare.hostOf(level, fish) == null, "ponds off: no care host");
        } finally {
            Features.set(Feature.PONDS, ponds);
            Features.set(Feature.POND_NATURE, nature);
            Features.set(Feature.POND_DEVICES, devices);
            Features.set(Feature.POND_BREEDING, breeding);
        }
        h.succeed();
    }

    // ------------------------------------------------------------------ M72: the multiblock filter, the pond heaters

    /**
     * M72: the pond heater and cooler hold 256 water blocks each and fit only the six slots of a multiblock filter (not an
     * external filter, a cabinet or a sump); the small, medium and large ones fit there too; a seventh is refused.
     */
    @GameTest(template = EMPTY, batch = "bettacraft_pond", timeoutTicks = 100)
    public static void pondHeaterCapacity(GameTestHelper h) {
        ItemStack heater = new ItemStack(ModItems.POND_HEATER.get()), cooler = new ItemStack(ModItems.POND_COOLER.get());
        h.assertTrue(FilterHeaters.slotCapacity(heater, false) == 256 && FilterHeaters.slotCapacity(heater, true) == 0, "the pond heater heats 256 blocks");
        h.assertTrue(FilterHeaters.slotCapacity(cooler, true) == 256 && FilterHeaters.slotCapacity(cooler, false) == 0, "the pond cooler cools 256 blocks");
        h.assertTrue(!FilterHeaters.isHeater(heater) && !FilterHeaters.isHeater(cooler), "not for the two-slot filters");
        h.assertTrue(FilterHeaters.fitsMultiblock(heater) && FilterHeaters.fitsMultiblock(new ItemStack(ModItems.HEATER_SMALL.get())), "every heater fits the multiblock filter");
        Basin b = basin(h, 3, 3, 5, 5, 2);
        FilterPumpHeadBlockEntity head = mbFilter(h, b, ModItems.POND_HEATER.get(), ModItems.POND_HEATER.get(), ModItems.HEATER_LARGE.get(), ModItems.POND_COOLER.get(),
                ModItems.HEATER_SMALL.get(), ModItems.COOLER_MEDIUM.get());
        h.assertTrue(head.heatBlocks() == 256 + 256 + 64 + 16 && head.coolBlocks() == 256 + 32, "6 slots: " + head.heatBlocks() + " heating, " + head.coolBlocks() + " cooling");
        h.assertTrue(head.heaterCount() == 4 && head.coolerCount() == 2, "4 heaters, 2 coolers");
        h.assertTrue(!head.insertHeater(new ItemStack(ModItems.POND_HEATER.get())), "a seventh does not fit");
        h.assertTrue(!head.heaters().isItemValid(0, new ItemStack(Items.STONE)), "automation: only heaters and coolers");
        // the external filter refuses the pond heater by the hand (its block) and by automation (its slots)
        ExternalFilterBlockEntity ef = externalFilter(h, b);
        h.assertTrue(!ef.heaters().isItemValid(0, heater), "the external filter's slots refuse the pond heater");
        h.succeed();
    }

    /**
     * M72: a pond of 1024 water blocks at 0 C air: four pond heaters in the slots of a multiblock filter on the pump bring it from
     * 0.5 C to its target of 26 C (ten days of care with the filter running); three are too few (19.5 C at most).
     */
    @GameTest(template = EMPTY, batch = "bettacraft_pond", timeoutTicks = 400)
    public static void pondHeatersWarm1024Blocks(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        Basin b = basin(h, 2, 2, 16, 16, 4);
        PondPumpBlockEntity be = pump(h, b.pump());
        be.overrides.air = 0.0F;
        be.overrides.day = false; // no evaporation: the 1024 blocks stay
        h.assertTrue(be.rescan(level).waterBlocks() == 1024, "1024 water blocks");
        be.data().setWaterTemp(0.5F);
        be.data().setTargetTemp(26);
        FilterPumpHeadBlockEntity head = mbFilter(h, b, ModItems.POND_HEATER.get(), ModItems.POND_HEATER.get(), ModItems.POND_HEATER.get());
        care(h, be, head, 10.0);
        float three = be.waterTemp();
        h.assertTrue(three > 18.5 && three < 20.0, "three pond heaters (768 of 1024 blocks): about 19.5 C: " + three);
        head.insertHeater(new ItemStack(ModItems.POND_HEATER.get()));
        care(h, be, head, 10.0);
        float four = be.waterTemp();
        String msg = String.format(java.util.Locale.ROOT, "M72 pond heaters: 1024 blocks at 0 C air: 3 heaters %.2f C, 4 heaters %.2f C (heat %s blocks, clean %s)",
                three, four, Math.round(be.heatBlocks()), Math.round(be.multiblockClean()));
        org.slf4j.LoggerFactory.getLogger("bettacraft/pond").info(msg);
        h.assertTrue(four >= 25.5F && four <= 26.01F, "four pond heaters keep 1024 blocks at 26 C: " + msg);
        h.assertTrue(be.heatBlocks() >= 1023.9 && be.multiblockFilters() == 1, "the filter runs for the pond with all its heaters: " + msg);
        h.assertTrue(head.pondLinks().size() == 1 && head.pondLinks().get(0).percent() == 100, "the filter shows the pond: " + head.pondLinks());
        // two ceramic chambers (48 blocks) count three times in a pond: 144 of the pump's 16 + the surface
        h.assertTrue(Math.abs(be.multiblockClean() - 144) < 0.5, "the cleaning in the pond: " + be.multiblockClean());
        h.succeed();
    }

    /**
     * M72: an external filter (with two large heaters) on a pipe of the pump does nothing for the pond: the cold stays, the pump
     * keeps only its own cleaning; the log says so once, the chat, the menu and the overlays say so too. The filter block stays.
     */
    @GameTest(template = EMPTY, batch = "bettacraft_pond", timeoutTicks = 100)
    public static void pondExternalFilterHasNoEffect(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        Basin b = basin(h, 3, 3, 5, 5, 2);
        PondPumpBlockEntity be = pump(h, b.pump());
        be.overrides.air = 8.0F;
        be.rescan(level);
        be.data().setWaterTemp(8.0F);
        be.data().setTargetTemp(26);
        ExternalFilterBlockEntity ef = externalFilter(h, b);
        PondDevices.Devices dev = PondDevices.find(level, h.absolutePos(b.pump()));
        h.assertTrue(dev.filters().isEmpty() && dev.externalFilters().size() == 1, "found, but as an external filter: " + dev);
        care(h, be, 5.0);
        h.assertTrue(be.waterTemp() < 9, "its heaters do nothing: " + be.waterTemp());
        h.assertTrue(Math.abs(be.filterBlocks() - (ServerConfig.POND_PUMP_FILTER_BLOCKS.get() + 25 * ServerConfig.POND_NATURAL_CLEANING.get())) < 0.01,
                "no cleaning of it: " + be.filterBlocks());
        long told = be.data().log().stream().filter(e -> e.key().equals("log.bettacraft.pond.external_filter")).count();
        h.assertTrue(told == 1, "the log says so once: " + told);
        h.assertTrue(org.overengineer.bettacraft.pond.PondSnapshot.of(be).chatLines().stream().anyMatch(c -> c.getContents() instanceof net.minecraft.network.chat.contents.TranslatableContents t
                && t.getKey().equals("message.bettacraft.pond.external_off")), "the chat line");
        h.assertTrue(org.overengineer.bettacraft.compat.info.InfoData.pond(level, be).getIntOr("pond_ext_off", -1) == 1, "the pump's overlay");
        h.assertTrue(org.overengineer.bettacraft.compat.info.InfoData.block(level, ef.getBlockPos()).getBooleanOr("pond_ext", false), "the filter's overlay");
        h.assertTrue(level.getBlockState(ef.getBlockPos()).is(ModBlocks.EXTERNAL_FILTER.get()), "the filter stays");
        // gone: told again when one comes back
        level.removeBlock(ef.getBlockPos(), false);
        be.rescan(level);
        org.overengineer.bettacraft.plumbing.PipeNetwork.invalidate(level);
        care(h, be, 0.1);
        h.assertTrue(be.devices().externalFilters().isEmpty() && org.overengineer.bettacraft.compat.info.InfoData.pond(level, be).getIntOr("pond_ext_off", -1) == 0, "no external filter now");
        h.succeed();
    }

    /**
     * M72 migration: an M71 pond (data version 1) with an external filter on its lines: the filter stays, does nothing, and the
     * first care step logs why; a pond saved by M72 (version 2, already told) is not told again.
     */
    @GameTest(template = EMPTY, batch = "bettacraft_pond", timeoutTicks = 100)
    public static void pondMigrationM71ExternalFilter(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        Basin b = basin(h, 3, 3, 5, 5, 2);
        PondPumpBlockEntity be = pump(h, b.pump());
        be.overrides.air = 8.0F;
        ExternalFilterBlockEntity ef = externalFilter(h, b);
        // the pump as M71 saved it: data version 1, a heated pond (26 C) whose heaters were the external filter's
        net.minecraft.nbt.CompoundTag pond = new net.minecraft.nbt.CompoundTag();
        pond.putInt("v", 1);
        org.overengineer.bettacraft.util.NbtCompat.putUUID(pond, "id", java.util.UUID.nameUUIDFromBytes("m71 pond".getBytes(java.nio.charset.StandardCharsets.UTF_8)));
        pond.putFloat("temp", 26.0F);
        pond.putFloat("target", 26.0F);
        pond.putFloat("quality", 0.9F);
        pond.putDouble("level", 100.0);
        pond.putBoolean("formed", true);
        net.minecraft.nbt.CompoundTag tag = new net.minecraft.nbt.CompoundTag();
        tag.put("pond", pond);
        tag.putString("status", "pond");
        be.loadCustomOnly(org.overengineer.bettacraft.util.NbtCompat.input(level.registryAccess(), tag));
        h.assertTrue(be.data().log().isEmpty() && Math.abs(be.data().waterTemp() - 26) < 1e-4, "the M71 pond loaded");
        be.rescan(level);
        care(h, be, 3.0);
        h.assertTrue(be.data().log().stream().anyMatch(e -> e.key().equals("log.bettacraft.pond.external_filter")), "the first care step says why: " + be.data().log());
        h.assertTrue(be.waterTemp() < 16, "its heaters no longer heat the pond: " + be.waterTemp());
        h.assertTrue(level.getBlockState(ef.getBlockPos()).is(ModBlocks.EXTERNAL_FILTER.get()) && ef.heaterBlocks() == 128, "the filter stays with its heaters");
        // saved by M72 (version 2, told): loaded again, not told twice
        net.minecraft.nbt.CompoundTag saved = be.saveCustomOnly(level.registryAccess());
        h.assertTrue(saved.getCompoundOrEmpty("pond").getIntOr("v", 0) == 2 && saved.getCompoundOrEmpty("pond").getBooleanOr("ext_told", false), "saved as version 2, told: " + saved.getCompoundOrEmpty("pond"));
        be.loadCustomOnly(org.overengineer.bettacraft.util.NbtCompat.input(level.registryAccess(), saved));
        be.rescan(level);
        care(h, be, 1.0);
        long told = be.data().log().stream().filter(e -> e.key().equals("log.bettacraft.pond.external_filter")).count();
        h.assertTrue(told == 1, "told once: " + told);
        h.succeed();
    }

    /**
     * M72 question: does the pump with the self-cleaning (open surface, plants) still do for a small pond without a filter? A pond of
     * 6 x 6 x 2 (72 blocks, 36 open) with four zebra danios, at night (no rain, no evaporation): the days until the water is poor
     * (below 60 %) and bad (below 35 %), against the same pond with a multiblock filter of two ceramic chambers. Logged; the small
     * pond keeps good water about seven weeks without a filter (measured: poor after 50 d, bad after 82 d), with the filter almost four times as long (184 d, 298 d).
     */
    @GameTest(template = EMPTY, batch = "bettacraft_pond", timeoutTicks = 300)
    public static void pondSmallWithoutFilter(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        Basin b = basin(h, 3, 3, 6, 6, 2);
        PondPumpBlockEntity be = pump(h, b.pump());
        be.overrides.air = 24.0F;
        be.overrides.day = false;
        be.rescan(level);
        for (int i = 0; i < 4; i++) mate(h, new BlockPos(4 + i, 2, 5), TankmateSpecies.ZEBRA_DANIO, i % 2 == 0);
        int[] without = daysUntilPoorAndBad(h, be, null);
        double cleanWithout = be.filterBlocks();
        be.data().setQuality(1.0F);
        FilterPumpHeadBlockEntity head = mbFilter(h, b);
        int[] with = daysUntilPoorAndBad(h, be, head);
        String msg = String.format(java.util.Locale.ROOT,
                "M72 small pond (72 blocks, 4 fish): without a filter clean %.0f blocks, poor after %d d, bad after %d d; with a 2-chamber multiblock filter clean %.0f, poor after %d d, bad after %d d",
                cleanWithout, without[0], without[1], be.filterBlocks(), with[0], with[1]);
        org.slf4j.LoggerFactory.getLogger("bettacraft/pond").info(msg);
        h.assertTrue(without[0] >= 30, "a month of good water without a filter: " + msg);
        h.assertTrue(with[0] > without[0] * 2, "the filter keeps it far longer: " + msg);
        h.succeed();
    }

    /** Days of care (a day per step, up to 400) until the pond's water is poor and bad. */
    private static int[] daysUntilPoorAndBad(GameTestHelper h, PondPumpBlockEntity be, FilterPumpHeadBlockEntity head) {
        int poor = -1, bad = -1;
        for (int d = 1; d <= 400 && bad < 0; d++) {
            for (int i = 0; i < 4; i++) {
                PondCare.care(h.getLevel(), be, 6000);
                if (head != null) head.run(h.getLevel(), false);
            }
            if (poor < 0 && be.data().quality() < org.overengineer.bettacraft.tank.WaterQuality.POOR_BELOW) poor = d;
            if (be.data().quality() < org.overengineer.bettacraft.tank.TankWater.params().badBelow()) bad = d;
        }
        return new int[]{poor < 0 ? 400 : poor, bad < 0 ? 400 : bad};
    }

    /** features.ponds.pondHeaters off: a pond heater in the slots does nothing (the large heater still heats). */
    @GameTest(template = EMPTY, batch = "bettacraft_pond_switches", timeoutTicks = 100)
    public static void pondHeatersSwitchOff(GameTestHelper h) {
        boolean saved = Features.own(Feature.POND_HEATERS);
        try {
            Basin b = basin(h, 3, 3, 5, 5, 2);
            FilterPumpHeadBlockEntity head = mbFilter(h, b, ModItems.POND_HEATER.get(), ModItems.HEATER_LARGE.get(), ModItems.POND_COOLER.get());
            h.assertTrue(head.heatBlocks() == 320 && head.coolBlocks() == 256, "on: " + head.heatBlocks() + " " + head.coolBlocks());
            Features.set(Feature.POND_HEATERS, false);
            h.assertTrue(head.heatBlocks() == 64 && head.coolBlocks() == 0, "off: only the large heater: " + head.heatBlocks() + " " + head.coolBlocks());
            h.assertTrue(org.overengineer.bettacraft.config.FeatureContent.ofItem("pond_heater").contains(Feature.POND_HEATERS), "its recipe goes with the switch");
        } finally {
            Features.set(Feature.POND_HEATERS, saved);
        }
        h.succeed();
    }

    /**
     * M72 decision: the heaters in the slots of a multiblock filter also heat the tanks the filter runs for (their share by water
     * volume, paid from the tank's store like the heaters of an external filter).
     */
    @GameTest(template = EMPTY, batch = "bettacraft_pond", timeoutTicks = 100)
    public static void multiblockFilterHeatersWarmItsTank(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        org.overengineer.bettacraft.tank.TankBlockEntity c = AerationGameTests.tank(h, 0, 2, 0, 2, 2, 2);
        h.setBlock(new BlockPos(3, 2, 0), ModBlocks.FILTER_CHAMBER.get().defaultBlockState());
        h.setBlock(new BlockPos(3, 3, 0), ModBlocks.FILTER_CHAMBER.get().defaultBlockState());
        h.setBlock(new BlockPos(3, 4, 0), ModBlocks.FILTER_PUMP_HEAD.get().defaultBlockState());
        h.setBlock(new BlockPos(2, 2, 0), ModBlocks.FILTER_INLET.get().defaultBlockState().setValue(org.overengineer.bettacraft.filter.FilterPartBlock.FACING, net.minecraft.core.Direction.WEST));
        h.setBlock(new BlockPos(2, 3, 0), ModBlocks.FILTER_OUTLET.get().defaultBlockState().setValue(org.overengineer.bettacraft.filter.FilterPartBlock.FACING, net.minecraft.core.Direction.WEST));
        FilterPumpHeadBlockEntity head = (FilterPumpHeadBlockEntity) level.getBlockEntity(h.absolutePos(new BlockPos(3, 4, 0)));
        FilterLinesGameTests.guardAll(level, head.getBlockPos());
        double before = org.overengineer.bettacraft.tank.TankCare.rawHeaterBlocks(level, c.getTank());
        head.insertHeater(new ItemStack(ModItems.HEATER_LARGE.get()));
        head.insertHeater(new ItemStack(ModItems.COOLER_SMALL.get()));
        h.assertTrue(head.run(level, true) > 0, "the filter runs for its tank");
        double heat = org.overengineer.bettacraft.tank.TankCare.rawHeaterBlocks(level, c.getTank()) - before;
        double cool = MultiblockFilter.heating(level, c)[1];
        h.assertTrue(Math.abs(heat - 64) < 0.01 && Math.abs(cool - 16) < 0.01, "the tank gets the slots' heating and cooling: " + heat + " " + cool);
        h.succeed();
    }

    // ------------------------------------------------------------------ performance

    /** A pond of 1024 water blocks (16 x 16 x 4) with 24 fish: the scan and a care step stay well below a millisecond budget each. */
    @GameTest(template = EMPTY, batch = "bettacraft_pond", timeoutTicks = 200)
    public static void pondPerformance1024(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        Basin b = basin(h, 2, 2, 16, 16, 4);
        PondPumpBlockEntity be = pump(h, b.pump());
        be.overrides.air = 26.0F;
        h.assertTrue(be.rescan(level).waterBlocks() == 1024, "1024 water blocks");
        for (int i = 0; i < 24; i++) {
            if (i % 2 == 0) betta(h, new BlockPos(3 + i % 14, 2 + i % 4, 4 + i / 2), i % 4 == 0, 100 + i);
            else mate(h, new BlockPos(3 + i % 14, 2 + i % 4, 4 + i / 2), TankmateSpecies.ZEBRA_DANIO, i % 3 == 0);
        }
        for (int i = 0; i < 3; i++) { // warm up
            be.rescan(level);
            PondCare.care(level, be, 20);
        }
        int n = 20;
        long t0 = System.nanoTime();
        for (int i = 0; i < n; i++) be.rescan(level);
        long scan = (System.nanoTime() - t0) / n;
        t0 = System.nanoTime();
        for (int i = 0; i < n; i++) PondCare.care(level, be, 20);
        long care = (System.nanoTime() - t0) / n;
        String msg = String.format(java.util.Locale.ROOT, "M71 pond bench: 1024 water blocks, %d animals: scan %.3f ms, care step %.3f ms",
                PondCare.inhabitants(level, be).size(), scan / 1e6, care / 1e6);
        System.out.println(msg);
        org.slf4j.LoggerFactory.getLogger("bettacraft/pond").info(msg);
        h.assertTrue(scan < 50_000_000L, "a 1024-block scan within 50 ms: " + msg);
        h.assertTrue(care < 50_000_000L, "a care step within 50 ms: " + msg);
        h.succeed();
    }
}
