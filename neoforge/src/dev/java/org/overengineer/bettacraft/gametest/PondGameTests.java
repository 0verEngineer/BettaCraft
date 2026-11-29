package org.overengineer.bettacraft.gametest;

import java.util.List;
import net.minecraft.core.BlockPos;
import org.overengineer.bettacraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;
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
import org.overengineer.bettacraft.equipment.ExternalFilterBlockEntity;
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

    /** A heater filter (two large heaters) at the end of a glass pipe from the pump (two pipes out of the pond, on the land side). */
    static void heaterFilter(GameTestHelper h, Basin b) {
        BlockPos p1 = b.pump().above(), p2 = p1.west();
        h.setBlock(p1, ModBlocks.GLASS_PIPE.get().defaultBlockState());
        h.setBlock(p2, ModBlocks.GLASS_PIPE.get().defaultBlockState());
        BlockPos f = p2.west();
        h.setBlock(f, ModBlocks.EXTERNAL_FILTER.get().defaultBlockState());
        if (!(h.getLevel().getBlockEntity(h.absolutePos(f)) instanceof ExternalFilterBlockEntity filter)) throw new org.overengineer.bettacraft.gametest.framework.GameTestFailure("no filter");
        filter.insertHeater(new ItemStack(ModItems.HEATER_LARGE.get()));
        filter.insertHeater(new ItemStack(ModItems.HEATER_LARGE.get()));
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
        // a heater filter through pipes: the pond warms up to its target
        heaterFilter(h, b);
        PondDevices.Devices dev = PondDevices.find(level, h.absolutePos(b.pump()));
        h.assertTrue(dev.filters().size() == 1 && dev.heaterBlocks() == 128, "the filter on the pipe works for the pond: " + dev.filters().size() + " " + dev.heaterBlocks());
        be.data().setTargetTemp(26);
        care(h, be, 10.0);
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
        heaterFilter(h, b);
        be.data().setTargetTemp(26);
        care(h, be, 10.0);
        for (int i = 0; i < 10; i++) PondCare.care(level, be, 20);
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
            // devices off: the heater filter does not count
            heaterFilter(h, b);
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
            care(h, be, 1.0);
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
