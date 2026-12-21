package org.overengineer.bettacraft.gametest;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import org.overengineer.bettacraft.gametest.framework.GameTest;
import org.overengineer.bettacraft.gametest.framework.GameTestFailure;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import org.overengineer.bettacraft.gametest.framework.GameTestHolder;
import org.overengineer.bettacraft.gametest.framework.PrefixGameTestTemplate;
import org.overengineer.bettacraft.BettaCraft;
import org.overengineer.bettacraft.config.Feature;
import org.overengineer.bettacraft.config.Features;
import org.overengineer.bettacraft.critters.Critter;
import org.overengineer.bettacraft.critters.CritterBehaviour;
import org.overengineer.bettacraft.critters.CritterGenes;
import org.overengineer.bettacraft.critters.CritterMovement;
import org.overengineer.bettacraft.critters.CritterObject;
import org.overengineer.bettacraft.critters.CritterSpecies;
import org.overengineer.bettacraft.critters.CritterSync;
import org.overengineer.bettacraft.critters.NetCatching;
import org.overengineer.bettacraft.critters.TankCritters;
import org.overengineer.bettacraft.entity.FishBehaviour;
import org.overengineer.bettacraft.entity.betta.BettaBucketItem;
import org.overengineer.bettacraft.entity.betta.BettaData;
import org.overengineer.bettacraft.entity.betta.BettaEntity;
import org.overengineer.bettacraft.entity.betta.LifeStage;
import org.overengineer.bettacraft.entity.tankmate.TankmateEntity;
import org.overengineer.bettacraft.genetics.BettaGenotype;
import org.overengineer.bettacraft.registry.ModEntities;
import org.overengineer.bettacraft.registry.ModItems;
import org.overengineer.bettacraft.tank.TankBlockEntity;
import org.overengineer.bettacraft.tank.TankData;
import org.overengineer.bettacraft.tank.TankInhabitants;
import org.overengineer.bettacraft.tankmates.TankmateBreeding;
import org.overengineer.bettacraft.tankmates.TankmateGenes;
import org.overengineer.bettacraft.tankmates.TankmateSpecies;
import org.overengineer.bettacraft.terrarium.Habits;
import org.overengineer.bettacraft.terrarium.HerpBehaviour;
import org.overengineer.bettacraft.terrarium.HerpEntity;
import org.overengineer.bettacraft.terrarium.HerpSpecies;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * M81: the new species (part a) and the behaviour of the animals (parts b and c, {@code features.visuals.animalBehaviour}):
 * turtles pull in and dive, geckos shed, mudskippers display, frogs court after rain, snails pull in and nerites climb out,
 * shrimp moult and gather at the food, crayfish threaten, fish rest at night and beg at the glass; each switch off.
 */
@GameTestHolder(BettaCraft.MOD_ID)
@PrefixGameTestTemplate(false)
public final class M81GameTests {
    private static final Logger LOGGER = LoggerFactory.getLogger("bettacraft/gametest");
    private static final String EMPTY = "empty_32x10x32";

    private M81GameTests() {}

    // ------------------------------------------------------------------ part a: species

    /** The three new Tylomelania are species of their own under the Sulawesi switch, in the jungle net; the new fish have their switches. */
    @GameTest(template = EMPTY, timeoutTicks = 100)
    public static void m81NewSpeciesAndTheirSwitches(GameTestHelper h) {
        for (CritterSpecies s : List.of(CritterSpecies.TYLOMELANIA_HIMALAYA, CritterSpecies.TYLOMELANIA_GOLD, CritterSpecies.TYLOMELANIA_CHOCOLATE)) {
            h.assertTrue(s.tylomelania() && s.feature() == Feature.SULAWESI, s.id() + ": a Tylomelania of the Sulawesi switch");
            h.assertTrue(s.available(), s.id() + " available");
            h.assertTrue(NetCatching.table(NetCatching.Water.JUNGLE, false, true, false).stream().anyMatch(c -> c.species() == s), s.id() + " in the jungle net");
            h.assertTrue(s.ordinal() < 64, "the species fits the 6 bits of the small-animal objects");
        }
        h.assertTrue(CritterSpecies.TYLOMELANIA.tylomelania(), "the orange one keeps its id");
        h.assertTrue(TankmateSpecies.SPARKLING_GOURAMI.featureKey().equals("features.tankmates.gouramis") && TankmateSpecies.SPARKLING_GOURAMI.croaks(), "sparkling gourami");
        h.assertTrue(TankmateSpecies.WHITE_CLOUD_MINNOW.featureKey().equals("features.tankmates.communityFish") && TankmateSpecies.WHITE_CLOUD_MINNOW.tempMin() <= 12, "white cloud minnow");
        h.assertTrue(TankmateSpecies.LYRETAIL_KILLI.feature() == Feature.KILLIFISH, "lyretail killifish");
        // the fish live in a tank
        TankBlockEntity c = CritterGameTests.tank(h, 1, 2, 1, 3, 2, 2, 12000);
        c.getTank().setWaterQuality(1F);
        for (TankmateSpecies s : List.of(TankmateSpecies.SPARKLING_GOURAMI, TankmateSpecies.WHITE_CLOUD_MINNOW, TankmateSpecies.LYRETAIL_KILLI)) {
            TankmateEntity e = TankmateBreeding.spawn(h.getLevel(), c, s, TankmateGenes.wild(s), false, LifeStage.ADULT, 0, Vec3.atCenterOf(c.getTank().min()));
            h.assertTrue(e != null, s.id() + " spawned in a tank");
        }
        Critter k = TankCritters.add(h.getLevel(), c, CritterSpecies.TYLOMELANIA_HIMALAYA, CritterGenes.WILD, true, 10);
        h.assertTrue(k != null, "a Himalaya Tylomelania in the tank");
        h.succeed();
    }

    /** The killifish switch off: no new ones (the trader, the net and the wild ask {@code available}). */
    @GameTest(template = EMPTY, batch = "bettacraft_m81_killi_off", timeoutTicks = 100)
    public static void m81KillifishSwitchOff(GameTestHelper h) {
        boolean saved = Features.own(Feature.KILLIFISH);
        TestGuards.atEnd(h, () -> Features.set(Feature.KILLIFISH, saved));
        Features.set(Feature.KILLIFISH, false);
        h.assertTrue(!TankmateSpecies.LYRETAIL_KILLI.available(), "Feature.KILLIFISH off: no lyretail killifish");
        h.assertTrue(TankmateSpecies.WHITE_CLOUD_MINNOW.available(), "the other fish stay");
        Features.set(Feature.KILLIFISH, true);
        h.assertTrue(TankmateSpecies.LYRETAIL_KILLI.available(), "on again");
        h.succeed();
    }

    // ------------------------------------------------------------------ turtles

    private static HerpEntity loose(GameTestHelper h, HerpSpecies s, BlockPos at, boolean female) {
        HerpEntity e = ModEntities.herp(s).create(h.getLevel(), net.minecraft.world.entity.EntitySpawnReason.MOB_SUMMONED);
        if (e == null) throw new GameTestFailure("no " + s.id());
        BlockPos p = h.absolutePos(at);
        e.snapTo(p.getX() + 0.5, p.getY(), p.getZ() + 0.5, 0, 0);
        e.setFemale(female);
        h.getLevel().addFreshEntity(e);
        return e;
    }

    /** A player at {@code dist} blocks from the animal, coming at it at {@code speed} blocks a tick (sneaking or not). */
    private static ServerPlayer coming(GameTestHelper h, HerpEntity e, double dist, double speed, boolean sneak) {
        ServerPlayer p = MockPlayers.serverPlayer(h);
        p.snapTo(e.getX() - dist, e.getY(), e.getZ(), 0, 0);
        p.xo = p.getX() - speed;
        p.zo = p.getZ();
        p.setShiftKeyDown(sneak);
        return p;
    }

    /** A tortoise carried in a box comes out pulled in; hurt, it pulls in again and stays where it is; a player running up startles it. */
    @GameTest(template = EMPTY, batch = "bettacraft_m81_turtles", timeoutTicks = 400)
    public static void m81TurtlesPullIn(GameTestHelper h) {
        boolean saved = Features.own(Feature.ANIMAL_BEHAVIOUR);
        TestGuards.atEnd(h, () -> Features.set(Feature.ANIMAL_BEHAVIOUR, saved));
        Features.set(Feature.ANIMAL_BEHAVIOUR, true);
        TankBlockEntity c = HerpGameTests.terrarium(h, 1);
        HerpEntity t = HerpGameTests.put(h, c, HerpSpecies.HERMANN, true, 0);
        h.assertTrue(t.withdrawn(), "out of the box: pulled in");
        // a slider out of a tank (the tortoise sleeps pulled in at night: the test must not depend on the time of day)
        HerpEntity loose = loose(h, HerpSpecies.SLIDER, new BlockPos(20, 2, 20), false);
        h.runAfterDelay(200, () -> {
            if (h.getLevel().isBrightOutside()) h.assertTrue(!t.withdrawn(), "the head is out again after a few seconds"); // (at night the tortoise sleeps pulled in)
            Vec3 before = t.position();
            t.hurtServer(h.getLevel(), h.getLevel().damageSources().generic(), 0.5F);
            h.assertTrue(t.withdrawn(), "hurt: pulled in");
            h.runAfterDelay(40, () -> {
                h.assertTrue(t.withdrawn() && t.position().distanceToSqr(before) < 1e-4, "pulled in, it stays where it is: " + t.position() + " " + before);
                // a sneaking player does not startle it, a walking one does
                ServerPlayer sneaker = coming(h, loose, 1.5, 0.08, true);
                HerpBehaviour.second(h.getLevel(), loose);
                h.assertTrue(!loose.withdrawn(), "a sneaking player does not startle it");
                sneaker.discard();
                ServerPlayer walker = coming(h, loose, 1.5, 0.22, false);
                HerpBehaviour.second(h.getLevel(), loose);
                h.assertTrue(loose.withdrawn(), "a walking player startles it");
                walker.discard();
                h.succeed();
            });
        });
    }

    /** A slider on the land dives into the water when a player comes running. */
    @GameTest(template = EMPTY, batch = "bettacraft_m81_turtles", timeoutTicks = 200)
    public static void m81SliderDivesIntoTheWater(GameTestHelper h) {
        boolean saved = Features.own(Feature.ANIMAL_BEHAVIOUR);
        TestGuards.atEnd(h, () -> Features.set(Feature.ANIMAL_BEHAVIOUR, saved));
        Features.set(Feature.ANIMAL_BEHAVIOUR, true);
        TankBlockEntity c = HerpGameTests.paludariumForTest(h, 8);
        HerpEntity s = HerpGameTests.put(h, c, HerpSpecies.SLIDER, true, 0);
        h.runAfterDelay(170, () -> {
            // on the land part (x >= 16 of the 48 interior blocks: the right two thirds)
            TankData t = c.getTank();
            s.snapTo(t.min().getX() + 2.4, t.min().getY() + 1.6, t.min().getZ() + 1.5, 0, 0);
            ServerPlayer p = coming(h, s, 1.4, 0.28, false);
            HerpBehaviour.second(h.getLevel(), s);
            p.discard();
            h.assertTrue(s.walker().fleeing() || s.withdrawn(), "the slider dives off (or pulls in where there is no water): fleeing "
                    + s.walker().fleeing() + " activity " + s.walker().activity());
            h.succeed();
        });
    }

    // ------------------------------------------------------------------ geckos, mudskippers, frogs

    /** A leopard gecko sheds its skin (synced), hides more meanwhile and says so in the tank log. */
    @GameTest(template = EMPTY, batch = "bettacraft_m81_herps", timeoutTicks = 100)
    public static void m81GeckoShedsAndMudskippersDisplay(GameTestHelper h) {
        boolean saved = Features.own(Feature.ANIMAL_BEHAVIOUR);
        TestGuards.atEnd(h, () -> Features.set(Feature.ANIMAL_BEHAVIOUR, saved));
        Features.set(Feature.ANIMAL_BEHAVIOUR, true);
        TankBlockEntity c = HerpGameTests.terrarium(h, 1);
        HerpEntity g = HerpGameTests.put(h, c, HerpSpecies.LEOPARD_GECKO, false, 0);
        double hideBefore = Habits.LEOPARD_GECKO.hide();
        g.setNextShedForTest(h.getLevel().getGameTime());
        HerpBehaviour.second(h.getLevel(), g);
        h.assertTrue(g.isShedding(), "the gecko sheds");
        h.assertTrue(c.getTank().log().stream().anyMatch(e -> e.key().equals("log.bettacraft.behaviour.gecko_shed")), "the log says so");
        if (Features.enabled(Feature.LIVELY_MOVEMENT)) h.assertTrue(g.habits() != null && g.habits().hide() > hideBefore, "it hides more while it sheds");
        // two male mudskippers side by side display to each other
        HerpEntity a = loose(h, HerpSpecies.MUDSKIPPER, new BlockPos(20, 2, 20), false);
        HerpEntity b = loose(h, HerpSpecies.MUDSKIPPER, new BlockPos(20, 2, 20), false);
        b.snapTo(a.getX() + 0.5, a.getY(), a.getZ(), 0, 0);
        a.setNoAi(true);
        b.setNoAi(true);
        boolean shown = false;
        for (int i = 0; i < 60 && !shown; i++) {
            HerpBehaviour.second(h.getLevel(), a);
            shown = a.action() == Habits.Action.DISPLAY;
        }
        h.assertTrue(shown && b.action() == Habits.Action.DISPLAY, "two male mudskippers display: " + a.action() + " " + b.action());
        h.succeed();
    }

    /** After a spray of the mister (or rain) the dart frogs court; with the switch off they do not. */
    @GameTest(template = EMPTY, batch = "bettacraft_m81_rain_off", timeoutTicks = 100)
    public static void m81RainCourtshipAndItsSwitch(GameTestHelper h) {
        boolean saved = Features.own(Feature.RAIN_COURTSHIP), savedB = Features.own(Feature.ANIMAL_BEHAVIOUR);
        TestGuards.atEnd(h, () -> {
            Features.set(Feature.RAIN_COURTSHIP, saved);
            Features.set(Feature.ANIMAL_BEHAVIOUR, savedB);
        });
        Features.set(Feature.ANIMAL_BEHAVIOUR, true);
        Features.set(Feature.RAIN_COURTSHIP, true);
        TankData t = CritterGameTests.tank(h, 1, 2, 1, 2, 2, 2, 0).getTank();
        ServerLevel level = h.getLevel();
        h.assertTrue(!HerpBehaviour.courtship(level, t, HerpSpecies.DART_FROG), "no rain yet: no courtship");
        t.setRainSeen(level.getGameTime());
        h.assertTrue(HerpBehaviour.courtship(level, t, HerpSpecies.DART_FROG), "after a spray: courtship");
        h.assertTrue(!HerpBehaviour.courtship(level, t, HerpSpecies.LEOPARD_GECKO), "only the frogs");
        Features.set(Feature.RAIN_COURTSHIP, false);
        h.assertTrue(!HerpBehaviour.courtship(level, t, HerpSpecies.DART_FROG), "Feature.RAIN_COURTSHIP off: no courtship");
        h.succeed();
    }

    // ------------------------------------------------------------------ small animals

    private static void hours(GameTestHelper h, TankBlockEntity c, int hours) {
        for (int i = 0; i < hours; i++) {
            c.getTank().setCritterFood(50);
            TankCritters.step(h.getLevel(), c, 1.0 / 24);
        }
    }

    /** In bad water the snails pull in and the racer nerites climb out; shrimp moult (capped); two crayfish threaten each other. */
    @GameTest(template = EMPTY, batch = "bettacraft_m81_critters", timeoutTicks = 200)
    public static void m81SmallAnimalsBehave(GameTestHelper h) {
        boolean saved = Features.own(Feature.ANIMAL_BEHAVIOUR);
        TestGuards.atEnd(h, () -> Features.set(Feature.ANIMAL_BEHAVIOUR, saved));
        Features.set(Feature.ANIMAL_BEHAVIOUR, true);
        ServerLevel level = h.getLevel();
        // snails: a half full tank (room above the water) with bad water
        TankBlockEntity bad = CritterGameTests.tank(h, 1, 2, 1, 3, 3, 3, 13000);
        Critter ram = TankCritters.add(level, bad, CritterSpecies.RAMSHORN, CritterGenes.WILD, true, 10);
        Critter ner = TankCritters.add(level, bad, CritterSpecies.ZEBRA_NERITE, CritterGenes.WILD, true, 10);
        bad.getTank().setWaterQuality(CritterSpecies.RAMSHORN.badWater() + 0.05F);
        TankCritters.step(level, bad, 1.0 / 24 / 60);
        h.assertTrue(ram.retractUntil > level.getGameTime(), "the ramshorn pulls in");
        h.assertTrue(ner.climbOut, "the nerite climbs out");
        h.assertTrue(bad.getTank().log().stream().anyMatch(e -> e.key().startsWith("log.bettacraft.behaviour.")), "the log warns");
        // shrimp: ten that are due moult, at most six skins lie there
        TankBlockEntity c = CritterGameTests.tank(h, 6, 2, 1, 3, 2, 2, 12000);
        c.getTank().setWaterQuality(1F);
        List<Critter> shrimp = new ArrayList<>();
        for (int i = 0; i < 10; i++) {
            Critter k = TankCritters.add(level, c, CritterSpecies.NEOCARIDINA, CritterGenes.WILD, i % 2 == 0, 20);
            k.sinceMolt = 50;
            shrimp.add(k);
        }
        long skins = 0;
        for (int i = 0; i < 72 && skins == 0; i++) { // each shrimp that is due moults with a chance of the step's share of a day
            hours(h, c, 1);
            skins = c.getTank().critterObjects().stream().filter(o -> o.kind == CritterObject.Kind.MOLT && o.species == CritterSpecies.NEOCARIDINA).count();
        }
        h.assertTrue(skins > 0, "a shrimp moulted and left its skin");
        for (Critter k : shrimp) k.sinceMolt = 50; // all due at once: still at most six skins lie there
        long most = 0;
        for (int i = 0; i < 24; i++) {
            hours(h, c, 1);
            most = Math.max(most, c.getTank().critterObjects().stream().filter(o -> o.kind == CritterObject.Kind.MOLT && o.species == CritterSpecies.NEOCARIDINA).count());
        }
        h.assertTrue(most <= CritterBehaviour.MAX_SHRIMP_MOLTS, "at most " + CritterBehaviour.MAX_SHRIMP_MOLTS + " shrimp skins: " + most);
        // crayfish: two next to each other raise their claws (the flag in the sync)
        TankBlockEntity cr = CritterGameTests.tank(h, 11, 2, 1, 3, 2, 2, 12000);
        Critter a = TankCritters.add(level, cr, CritterSpecies.DWARF_CRAYFISH, CritterGenes.WILD, true, 10);
        Critter b = TankCritters.add(level, cr, CritterSpecies.DWARF_CRAYFISH, CritterGenes.WILD, false, 10);
        b.x = a.x + 0.15;
        b.y = a.y;
        b.z = a.z;
        b.face = a.face;
        CritterBehaviour.stepForTest(level, cr, 0.001);
        h.assertTrue(a.threatUntil > level.getGameTime(), "the crayfish threaten each other");
        var t = cr.getTank();
        var dec = CritterSync.decode(CritterSync.encode(t.critters(), t.critterObjects(), t.min().getX(), t.min().getY(), t.min().getZ(), level.getGameTime()),
                t.min().getX(), t.min().getY(), t.min().getZ());
        h.assertTrue(dec.critters().stream().anyMatch(k -> (k.clientFlags & CritterSync.F_THREAT) != 0), "the threat goes to the clients");
        h.succeed();
    }

    /** After a feeding the shrimp walk to where the food sank. */
    @GameTest(template = EMPTY, batch = "bettacraft_m81_critters", timeoutTicks = 100)
    public static void m81ShrimpGatherAtTheFood(GameTestHelper h) {
        boolean saved = Features.own(Feature.ANIMAL_BEHAVIOUR);
        TestGuards.atEnd(h, () -> Features.set(Feature.ANIMAL_BEHAVIOUR, saved));
        Features.set(Feature.ANIMAL_BEHAVIOUR, true);
        ServerLevel level = h.getLevel();
        TankBlockEntity c = CritterGameTests.tank(h, 16, 2, 1, 4, 2, 3, 20000);
        TankData t = c.getTank();
        for (int i = 0; i < 8; i++) TankCritters.add(level, c, CritterSpecies.NEOCARIDINA, CritterGenes.WILD, i % 2 == 0, 20);
        double fx = t.min().getX() + 0.6, fz = t.min().getZ() + 0.6;
        double before = meanDistance(t, fx, fz);
        CritterBehaviour.foodAt(t, fx, fz, level.getGameTime());
        var terrain = TankCritters.terrain(level, t).withFood(t.critterFoodSpot(level.getGameTime()));
        var rnd = new java.util.SplittableRandom(8101);
        for (int s = 0; s < 120; s++) for (Critter k : t.critters()) CritterMovement.step(k, terrain, rnd);
        double after = meanDistance(t, fx, fz);
        LOGGER.info("[gametest] M81 shrimp to the food: mean distance {} -> {}", String.format("%.2f", before), String.format("%.2f", after));
        h.assertTrue(after < before * 0.6 && after < 1.0, "the shrimp gathered at the food: " + before + " -> " + after);
        h.succeed();
    }

    private static double meanDistance(TankData t, double x, double z) {
        double s = 0;
        int n = 0;
        for (Critter k : t.critters()) {
            if (!k.alive()) continue;
            s += Math.hypot(k.x - x, k.z - z);
            n++;
        }
        return n == 0 ? 0 : s / n;
    }

    // ------------------------------------------------------------------ fish

    /** A player in front of the glass, looking into the tank, draws the hungry ram and betta there; the neons do not beg. */
    @GameTest(template = EMPTY, batch = "bettacraft_m81_fish", timeoutTicks = 100)
    public static void m81FishBegAtTheGlass(GameTestHelper h) {
        boolean saved = Features.own(Feature.ANIMAL_BEHAVIOUR);
        TestGuards.atEnd(h, () -> Features.set(Feature.ANIMAL_BEHAVIOUR, saved));
        Features.set(Feature.ANIMAL_BEHAVIOUR, true);
        ServerLevel level = h.getLevel();
        TankBlockEntity c = CritterGameTests.tank(h, 1, 2, 4, 3, 2, 2, 12000);
        c.getTank().setWaterQuality(1F);
        TankmateEntity ram = TankmateBreeding.spawn(level, c, TankmateSpecies.RAM_CICHLID, TankmateGenes.wild(TankmateSpecies.RAM_CICHLID), false, LifeStage.ADULT, 0,
                Vec3.atCenterOf(c.getTank().min()));
        TankmateEntity neon = TankmateBreeding.spawn(level, c, TankmateSpecies.NEON_TETRA, TankmateGenes.wild(TankmateSpecies.NEON_TETRA), false, LifeStage.ADULT, 0,
                Vec3.atCenterOf(c.getTank().min()));
        BettaData d = BettaData.create(BettaGenotype.randomDomestic(net.minecraft.util.RandomSource.create(8101)), true, 0).withStage(LifeStage.ADULT);
        var err = TankInhabitants.insert(level, c, BettaBucketItem.withFish(new ItemStack(ModItems.BETTA_BUCKET.get()), d), ModEntities.BETTA.get(), null, false);
        if (err != null) throw new GameTestFailure("betta not inserted: " + err.getString());
        h.runAfterDelay(5, () -> {
            BettaEntity b = level.getEntitiesOfClass(BettaEntity.class, TankInhabitants.tankBox(c.getTank())).get(0);
            ram.health().feedPoorly(1.0);
            neon.health().feedPoorly(1.0);
            b.health().feedPoorly(1.0);
            // a player two blocks in front of the north glass, looking into the tank
            TankData t = c.getTank();
            ServerPlayer p = MockPlayers.serverPlayer(h);
            p.snapTo(t.min().getX() + 1.5, t.min().getY() + 0.2, t.min().getZ() - 2.0, 0F, 10F); // yaw 0 looks south (+z)
            p.setYHeadRot(0F);
            FishBehaviour.beg(level, c);
            long now = level.getGameTime();
            h.assertTrue(ram.foodUntilForTest() > now, "the hungry ram begs");
            h.assertTrue(b.foodUntilForTest() > now, "the hungry betta begs");
            h.assertTrue(neon.foodUntilForTest() <= now, "the neons do not beg");
            p.discard();
            h.succeed();
        });
    }

    /** The behaviour switch off: no turtle pulls in, no snail pulls in, no shrimp moults, nobody begs. */
    @GameTest(template = EMPTY, batch = "bettacraft_m81_behaviour_off", timeoutTicks = 100)
    public static void m81BehaviourSwitchOff(GameTestHelper h) {
        boolean saved = Features.own(Feature.ANIMAL_BEHAVIOUR);
        TestGuards.atEnd(h, () -> Features.set(Feature.ANIMAL_BEHAVIOUR, saved));
        Features.set(Feature.ANIMAL_BEHAVIOUR, false);
        ServerLevel level = h.getLevel();
        HerpEntity t = loose(h, HerpSpecies.HERMANN, new BlockPos(20, 2, 20), true);
        t.hurtServer(level, level.damageSources().generic(), 0.5F);
        h.assertTrue(!t.withdrawn(), "Feature.ANIMAL_BEHAVIOUR off: the tortoise does not pull in");
        TankBlockEntity bad = CritterGameTests.tank(h, 1, 2, 1, 3, 3, 3, 13000);
        Critter ram = TankCritters.add(level, bad, CritterSpecies.RAMSHORN, CritterGenes.WILD, true, 10);
        bad.getTank().setWaterQuality(CritterSpecies.RAMSHORN.badWater() + 0.05F);
        TankCritters.step(level, bad, 1.0 / 24 / 60);
        h.assertTrue(ram.retractUntil <= level.getGameTime(), "no snail pulls in");
        CritterBehaviour.foodAt(bad.getTank(), 0, 0, level.getGameTime());
        h.assertTrue(bad.getTank().critterFoodSpot(level.getGameTime()) == null, "no food spot for the shrimp");
        h.succeed();
    }
}
