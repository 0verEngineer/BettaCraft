package org.overengineer.bettacraft.gametest;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestAssertException;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import org.overengineer.bettacraft.BettaCraft;
import org.overengineer.bettacraft.config.Feature;
import org.overengineer.bettacraft.config.Features;
import org.overengineer.bettacraft.critters.Critter;
import org.overengineer.bettacraft.critters.CritterGenes;
import org.overengineer.bettacraft.critters.CritterSpecies;
import org.overengineer.bettacraft.critters.TankCritters;
import org.overengineer.bettacraft.entity.betta.BettaBucketItem;
import org.overengineer.bettacraft.entity.betta.BettaCare;
import org.overengineer.bettacraft.entity.betta.BettaData;
import org.overengineer.bettacraft.entity.betta.BettaEntity;
import org.overengineer.bettacraft.entity.betta.BettaHealth;
import org.overengineer.bettacraft.entity.tankmate.TankmateEntity;
import org.overengineer.bettacraft.genetics.BettaGenotype;
import org.overengineer.bettacraft.pond.PondCare;
import org.overengineer.bettacraft.pond.PondMenuView;
import org.overengineer.bettacraft.pond.PondPumpBlockEntity;
import org.overengineer.bettacraft.pond.PondStatus;
import org.overengineer.bettacraft.registry.ModEntities;
import org.overengineer.bettacraft.registry.ModItems;
import org.overengineer.bettacraft.tank.TankBlockEntity;
import org.overengineer.bettacraft.tank.TankInhabitants;
import org.overengineer.bettacraft.tank.menu.StatusMarks;
import org.overengineer.bettacraft.tank.menu.TankView;
import org.overengineer.bettacraft.tankmates.TankmateBreeding;
import org.overengineer.bettacraft.tankmates.TankmateSpecies;
import org.overengineer.bettacraft.terrarium.HerpEntity;
import org.overengineer.bettacraft.terrarium.HerpSpecies;
import org.overengineer.bettacraft.terrarium.TerrariumNeeds;

/**
 * M82.1: the status marks of the animal lists ({@code features.visuals.statusMarks}): worked out on the server and read back from
 * the menu view the client gets (the same tag the payload carries). Bettas fed, hungry, sick, hungry and sick, stressed by bad water
 * and in the breeding mood; a pregnant guppy; small animals one by one and as a kind (counts); a leopard gecko carrying eggs and one
 * stressed by the cold; pond fish. With the switch off nobody has a mark (the red name of a sick fish stays).
 */
@GameTestHolder(BettaCraft.MOD_ID)
@PrefixGameTestTemplate(false)
public final class StatusMarkGameTests {
    private static final String EMPTY = "empty_32x10x32";

    private StatusMarkGameTests() {}

    // ------------------------------------------------------------------ helpers

    private static BettaEntity betta(GameTestHelper h, TankBlockEntity c, boolean female, long seed) {
        ServerLevel level = h.getLevel();
        List<Entity> before = TankInhabitants.liveInhabitants(level, c.getTank());
        BettaData d = BettaData.create(BettaGenotype.randomDomestic(RandomSource.create(seed)), female, 0);
        var err = TankInhabitants.insert(level, c, BettaBucketItem.withFish(new ItemStack(ModItems.BETTA_BUCKET.get()), d), ModEntities.BETTA.get(), null, false);
        if (err != null) throw new GameTestAssertException("betta not inserted: " + err.getString());
        for (Entity e : TankInhabitants.liveInhabitants(level, c.getTank())) if (e instanceof BettaEntity b && !before.contains(e)) return b;
        throw new GameTestAssertException("no new betta in the tank");
    }

    private static TankmateEntity guppy(GameTestHelper h, TankBlockEntity c, boolean female) {
        var w = new org.overengineer.bettacraft.tank.TankWaterVolume(c.getTank());
        net.minecraft.world.phys.Vec3 p = w.clamp(w.box().getCenter(), 0.35, 0.1, 0.2);
        TankmateEntity e = TankmateBreeding.spawn(h.getLevel(), c, TankmateSpecies.GUPPY,
                org.overengineer.bettacraft.tankmates.TankmateGenes.wild(TankmateSpecies.GUPPY), female,
                org.overengineer.bettacraft.entity.betta.LifeStage.ADULT, 0, p);
        if (e == null) throw new GameTestAssertException("no guppy");
        e.health().feed();
        return e;
    }

    /** The health states of the test: fed, hungry, sick (crowded, fed), hungry and sick, stressed (bad water, fed). */
    enum State { FED, HUNGRY, SICK, HUNGRY_SICK, STRESSED }

    static void setState(BettaHealth h, State s) {
        BettaHealth.Params p = BettaCare.params();
        h.feed();
        switch (s) {
            case FED -> {}
            case HUNGRY -> h.step(p.hungryAfterDays() + 0.25, BettaHealth.Conditions.GOOD, p);
            case SICK, HUNGRY_SICK -> {
                for (double d = 0; d < p.daysUntilSick() + 1 && !h.isSick(); d += 0.5) {
                    h.step(0.5, new BettaHealth.Conditions(false, true), p);
                    if (s == State.SICK) h.feed();
                }
                if (s == State.HUNGRY_SICK) h.step(p.hungryAfterDays() + 0.25, new BettaHealth.Conditions(false, true), p);
            }
            case STRESSED -> {
                h.step(0.5, new BettaHealth.Conditions(false, false, true), p);
                h.feed();
            }
        }
    }

    private static ServerPlayer player(GameTestHelper h) {
        return MockPlayers.serverPlayer(h);
    }

    private static TankView view(GameTestHelper h, TankBlockEntity c) {
        return TankView.read(TankView.build(player(h), c));
    }

    private static TankView.Inhabitant inhabitant(GameTestHelper h, TankView v, Entity e) {
        for (TankView.Inhabitant i : v.inhabitants) if (i.uuid().equals(e.getUUID())) return i;
        throw new GameTestAssertException("not in the menu: " + e);
    }

    private static String names(int marks) {
        List<String> out = new ArrayList<>();
        for (int i = 0; i < StatusMarks.ALL.length; i++) if ((marks & StatusMarks.ALL[i]) != 0) out.add(StatusMarks.KEYS[i]);
        return out.toString();
    }

    private static void expect(GameTestHelper h, String what, int got, int want) {
        h.assertTrue(got == want, what + ": marks " + names(got) + ", expected " + names(want));
    }

    // ------------------------------------------------------------------ fish

    /** Five bettas, each in another state, a betta female in the breeding mood and a pregnant guppy: their marks in the menu. */
    @GameTest(template = EMPTY, batch = "bettacraft_m821_marks", timeoutTicks = 200)
    public static void statusMarksOfTheFish(GameTestHelper h) {
        boolean saved = Features.own(Feature.STATUS_MARKS);
        TestGuards.atEnd(h, () -> Features.set(Feature.STATUS_MARKS, saved));
        Features.set(Feature.STATUS_MARKS, true);
        TankBlockEntity c = CritterGameTests.tank(h, 2, 2, 2, 4, 3, 3, 36000);
        c.getTank().setWaterQuality(1F);
        Map<State, BettaEntity> bettas = new java.util.EnumMap<>(State.class);
        long seed = 82100;
        for (State s : State.values()) bettas.put(s, betta(h, c, true, seed++));
        BettaEntity mood = betta(h, c, true, seed);
        TankmateEntity gravid = guppy(h, c, true);
        h.runAfterDelay(5, () -> mood.showBreedingMood(h.getLevel().getGameTime() + 4000));
        h.runAfterDelay(15, () -> {
            // in one tick: no care step in between (a sick fish without trouble would start to recover)
            for (var e : bettas.entrySet()) setState(e.getValue().health(), e.getKey());
            mood.health().feed();
            gravid.health().feed();
            gravid.setGravid(0.5, null);
            TankView v = view(h, c);
            expect(h, "fed betta", inhabitant(h, v, bettas.get(State.FED)).marks(), 0);
            expect(h, "hungry betta", inhabitant(h, v, bettas.get(State.HUNGRY)).marks(), StatusMarks.HUNGRY);
            expect(h, "sick betta", inhabitant(h, v, bettas.get(State.SICK)).marks(), StatusMarks.SICK);
            expect(h, "hungry and sick betta", inhabitant(h, v, bettas.get(State.HUNGRY_SICK)).marks(), StatusMarks.HUNGRY | StatusMarks.SICK);
            expect(h, "stressed betta", inhabitant(h, v, bettas.get(State.STRESSED)).marks(), StatusMarks.STRESSED);
            expect(h, "betta in the breeding mood", inhabitant(h, v, mood).marks(), StatusMarks.GRAVID);
            expect(h, "pregnant guppy", inhabitant(h, v, gravid).marks(), StatusMarks.GRAVID);
            h.assertTrue(inhabitant(h, v, bettas.get(State.SICK)).sick(), "the sick one keeps its red name (sick flag)");
            h.succeed();
        });
    }

    /** The switch off: the same states, no marks at all; the sick flag (the red name) stays. */
    @GameTest(template = EMPTY, batch = "bettacraft_m821_marks_off", timeoutTicks = 200)
    public static void statusMarksOff(GameTestHelper h) {
        boolean saved = Features.own(Feature.STATUS_MARKS);
        TestGuards.atEnd(h, () -> Features.set(Feature.STATUS_MARKS, saved));
        Features.set(Feature.STATUS_MARKS, false);
        TankBlockEntity c = CritterGameTests.tank(h, 2, 2, 2, 4, 3, 3, 36000);
        Map<State, BettaEntity> bettas = new java.util.EnumMap<>(State.class);
        long seed = 82200;
        for (State s : State.values()) bettas.put(s, betta(h, c, true, seed++));
        Critter k = TankCritters.add(h.getLevel(), c, CritterSpecies.NEOCARIDINA, CritterGenes.WILD, true, CritterSpecies.NEOCARIDINA.juvenileDays() + 1);
        if (k == null) throw new GameTestAssertException("no shrimp");
        h.runAfterDelay(15, () -> {
            for (var e : bettas.entrySet()) setState(e.getValue().health(), e.getKey());
            k.hunger = 3;
            k.eggs = 1;
            c.getTank().setWaterTemp(40F);
            TankView v = view(h, c);
            for (TankView.Inhabitant i : v.inhabitants) expect(h, "switch off: " + i.typeKey(), i.marks(), 0);
            for (TankView.CritterGroup g : v.critters.groups) expect(h, "switch off: kind " + g.key(), g.marks(), 0);
            for (TankView.CritterInfo i : v.critters.animals) expect(h, "switch off: shrimp " + i.id(), i.marks(), 0);
            h.assertTrue(inhabitant(h, v, bettas.get(State.SICK)).sick(), "the red name of the sick betta stays");
            h.succeed();
        });
    }

    // ------------------------------------------------------------------ small animals

    /**
     * Neocaridina: one hungry, one berried, the others fine; then too warm water: all stressed. The kind shows a mark when at least
     * one has it and counts them; every single animal has its own.
     */
    @GameTest(template = EMPTY, batch = "bettacraft_m821_marks", timeoutTicks = 200)
    public static void statusMarksOfTheSmallAnimals(GameTestHelper h) {
        boolean saved = Features.own(Feature.STATUS_MARKS);
        TestGuards.atEnd(h, () -> Features.set(Feature.STATUS_MARKS, saved));
        Features.set(Feature.STATUS_MARKS, true);
        TankBlockEntity c = CritterGameTests.tank(h, 2, 2, 2, 3, 2, 2, 12000);
        c.getTank().setWaterQuality(1F);
        List<Critter> shrimp = new ArrayList<>();
        for (int i = 0; i < 5; i++) {
            Critter k = TankCritters.add(h.getLevel(), c, CritterSpecies.NEOCARIDINA, CritterGenes.WILD, i % 2 == 0, CritterSpecies.NEOCARIDINA.juvenileDays() + 1);
            if (k == null) throw new GameTestAssertException("tank full");
            shrimp.add(k);
        }
        h.runAfterDelay(5, () -> {
            float temp = (CritterSpecies.NEOCARIDINA.minTemp() + CritterSpecies.NEOCARIDINA.maxTemp()) / 2;
            c.getTank().setWaterTemp(temp);
            c.getTank().setWaterQuality(1F);
            for (Critter k : shrimp) {
                k.hunger = 0;
                k.eggs = -1;
            }
            Critter hungry = shrimp.get(1), berried = shrimp.get(2);
            hungry.hunger = 2;
            berried.eggs = 1;
            TankView v = view(h, c);
            h.assertTrue(v.critters.groups.size() == 1, "one kind: " + v.critters.groups);
            TankView.CritterGroup g = v.critters.groups.getFirst();
            expect(h, "the kind (one hungry, one berried)", g.marks(), StatusMarks.HUNGRY | StatusMarks.GRAVID);
            h.assertTrue(g.count(StatusMarks.HUNGRY) == 1 && g.count(StatusMarks.GRAVID) == 1 && g.count(StatusMarks.STRESSED) == 0,
                    "counted: hungry " + g.hungry() + ", eggs " + g.gravid() + ", stressed " + g.stressed());
            for (TankView.CritterInfo i : v.critters.animals) {
                int want = i.id() == hungry.id ? StatusMarks.HUNGRY : i.id() == berried.id ? StatusMarks.GRAVID : 0;
                expect(h, "shrimp " + i.id(), i.marks(), want);
            }
            // too warm for them: everyone stressed
            c.getTank().setWaterTemp(CritterSpecies.NEOCARIDINA.maxTemp() + 4);
            v = view(h, c);
            g = v.critters.groups.getFirst();
            h.assertTrue((g.marks() & StatusMarks.STRESSED) != 0 && g.count(StatusMarks.STRESSED) == 5, "all five stressed: " + g.stressed());
            for (TankView.CritterInfo i : v.critters.animals) h.assertTrue((i.marks() & StatusMarks.STRESSED) != 0, "shrimp " + i.id() + " stressed");
            h.succeed();
        });
    }

    // ------------------------------------------------------------------ reptiles

    /** A leopard gecko female whose clutch is due with a male: carrying eggs; a gecko troubled by the cold: stressed. */
    @GameTest(template = EMPTY, batch = "bettacraft_m821_marks", timeoutTicks = 300)
    public static void statusMarksOfTheReptiles(GameTestHelper h) {
        boolean saved = Features.own(Feature.STATUS_MARKS);
        TestGuards.atEnd(h, () -> Features.set(Feature.STATUS_MARKS, saved));
        Features.set(Feature.STATUS_MARKS, true);
        TankBlockEntity c = HerpGameTests.terrarium(h, 2);
        HerpEntity f = HerpGameTests.put(h, c, HerpSpecies.LEOPARD_GECKO, true, 0);
        HerpEntity m = HerpGameTests.put(h, c, HerpSpecies.LEOPARD_GECKO, false, 0);
        h.runAfterDelay(5, () -> {
            f.feed();
            m.feed();
            f.setNextLayForTest(0);
            f.onTerrariumCare(h.getLevel(), c, TerrariumNeeds.Assessment.FINE, 0);
            m.onTerrariumCare(h.getLevel(), c, new TerrariumNeeds.Assessment(EnumSet.of(TerrariumNeeds.Problem.TOO_COLD), 0.05), 0);
            TankView v = view(h, c);
            expect(h, "female, clutch due, male there", inhabitant(h, v, f).marks(), StatusMarks.GRAVID);
            expect(h, "male in the cold", inhabitant(h, v, m).marks(), StatusMarks.STRESSED);
            h.succeed();
        });
    }

    // ------------------------------------------------------------------ pond

    /** Two goldfish in a pond: a hungry one and a sick, hungry one; the pond menu's list has their marks. */
    @GameTest(template = EMPTY, batch = "bettacraft_m821_marks", timeoutTicks = 200)
    public static void statusMarksInThePond(GameTestHelper h) {
        boolean saved = Features.own(Feature.STATUS_MARKS);
        TestGuards.atEnd(h, () -> Features.set(Feature.STATUS_MARKS, saved));
        Features.set(Feature.STATUS_MARKS, true);
        ServerLevel level = h.getLevel();
        PondGameTests.Basin b = PondGameTests.basin(h, 4, 4, 6, 6, 2);
        PondPumpBlockEntity pump = PondGameTests.pump(h, b.pump());
        if (pump.rescan(level).status() != PondStatus.POND) throw new GameTestAssertException("no pond");
        TankmateEntity g0 = PondGameTests.mate(h, new BlockPos(6, 2, 6), TankmateSpecies.GOLDFISH, true);
        TankmateEntity g1 = PondGameTests.mate(h, new BlockPos(7, 2, 7), TankmateSpecies.GOLDFISH, false);
        h.runAfterDelay(10, () -> {
            PondCare.care(level, pump, 20);
            setState(g0.health(), State.HUNGRY);
            setState(g1.health(), State.HUNGRY_SICK);
            PondMenuView v = PondMenuView.read(PondMenuView.build(player(h), pump));
            h.assertTrue(v.inhabitants.size() == 2, "two goldfish in the list: " + v.inhabitants.size());
            for (PondMenuView.Animal a : v.inhabitants) {
                int want = a.id().equals(g0.getUUID()) ? StatusMarks.HUNGRY : StatusMarks.HUNGRY | StatusMarks.SICK;
                expect(h, "goldfish " + a.sex(), a.marks(), want);
            }
            h.succeed();
        });
    }
}
