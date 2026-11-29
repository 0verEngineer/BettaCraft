package org.overengineer.bettacraft.gametest;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import org.overengineer.bettacraft.gametest.framework.GameTest;
import org.overengineer.bettacraft.gametest.framework.GameTestFailure;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import org.overengineer.bettacraft.gametest.framework.GameTestHolder;
import org.overengineer.bettacraft.gametest.framework.PrefixGameTestTemplate;
import org.overengineer.bettacraft.BettaCraft;
import org.overengineer.bettacraft.config.Feature;
import org.overengineer.bettacraft.config.Features;
import org.overengineer.bettacraft.critters.NetCatching;
import org.overengineer.bettacraft.entity.betta.LifeStage;
import org.overengineer.bettacraft.entity.tankmate.TankmateCare;
import org.overengineer.bettacraft.entity.tankmate.TankmateEntity;
import org.overengineer.bettacraft.registry.ModItems;
import org.overengineer.bettacraft.sources.Target;
import org.overengineer.bettacraft.sources.TraderOffers;
import org.overengineer.bettacraft.tank.TankBlockEntity;
import org.overengineer.bettacraft.tank.TankWaterVolume;
import org.overengineer.bettacraft.tankmates.Clutch;
import org.overengineer.bettacraft.tankmates.TankmateBreeding;
import org.overengineer.bettacraft.tankmates.TankmateBucketItem;
import org.overengineer.bettacraft.tankmates.TankmateGenes;
import org.overengineer.bettacraft.tankmates.TankmateSpecies;
import org.overengineer.bettacraft.world.TankmateTrades;
import org.overengineer.bettacraft.world.Wildlife;

/**
 * M71 part b: the pond fish. Each species goes into a tank by its container (a bucket, the koi in its transport tub) and is
 * cared for there without stress from the temperature or the water (cold water for the cold-water fish, cool sea water for the
 * garibaldi); a tank one block too small refuses the koi by the size rule; a red and a calico goldfish spawn and their colours
 * follow the variety locus (F1 red carrying calico, a quarter calico in the F2); with {@code features.ponds.pondFish} off the
 * trader, the net and the wild bring none.
 */
@GameTestHolder(BettaCraft.MOD_ID)
@PrefixGameTestTemplate(false)
public final class PondFishGameTests {
    private static final String EMPTY = "empty_32x10x32";
    private static final int BAD = TankmateCare.STRESS_TEMP | TankmateCare.STRESS_WATER | TankmateCare.STRESS_CHEMISTRY;

    private PondFishGameTests() {}

    private static TankBlockEntity tank(GameTestHelper h, int x, int z, int sx, int sy, int sz, float temp, float salt) {
        TankBlockEntity c = BigTankGameTests.tank(h, x, 1, z, sx, sy, sz, salt);
        c.getTank().setWaterTemp(temp);
        c.getTank().setTargetTemp(temp);
        c.getTank().setWaterQuality(1F);
        return c;
    }

    private static List<TankmateEntity> mates(GameTestHelper h, TankBlockEntity c, TankmateSpecies s) {
        List<TankmateEntity> out = new ArrayList<>();
        for (TankmateEntity m : TankmateBreeding.tankmates(h.getLevel(), c.getTank())) if (m.species() == s) out.add(m);
        return out;
    }

    private static TankmateEntity add(GameTestHelper h, TankBlockEntity c, TankmateSpecies s, TankmateGenes g, boolean female) {
        TankWaterVolume w = new TankWaterVolume(c.getTank());
        var b = w.box();
        Vec3 p = w.clamp(new Vec3((b.minX + b.maxX) / 2, b.minY + 0.4, (b.minZ + b.maxZ) / 2), 0.4, 0.1, 0.2);
        TankmateEntity e = TankmateBreeding.spawn(h.getLevel(), c, s, g, female, LifeStage.ADULT, 0, p);
        if (e == null) throw new GameTestFailure("could not spawn " + s.id());
        e.health().feed();
        return e;
    }

    /** Puts one fish in by its bucket, fills up its shoal and lets the care run: no stress from temperature or water. */
    private static void caredFor(GameTestHelper h, TankBlockEntity c, TankmateSpecies s, ItemStack container) {
        BigTankGameTests.ok(BigTankGameTests.insert(h, c, container));
        List<TankmateEntity> in = mates(h, c, s);
        h.assertTrue(in.size() == 1, s.id() + " went in: " + in.size());
        for (int i = 1; i < s.shoal(); i++) add(h, c, s, TankmateGenes.wild(s), i % 2 == 0);
        for (TankmateEntity m : mates(h, c, s)) {
            m.health().feed();
            TankmateCare.advance(h.getLevel(), c, m, 0.2);
            h.assertTrue(m.isAlive(), s.id() + " alive");
            h.assertTrue((m.stressBits() & BAD) == 0, s.id() + " at " + c.getTank().waterTemp() + " C: stress bits " + Integer.toBinaryString(m.stressBits()));
        }
    }

    private static ItemStack bucket(TankmateSpecies s) {
        return TankmateBucketItem.withFish(new ItemStack(ModItems.TANKMATE_BUCKETS.get(s).get()), s, TankmateGenes.wild(s), false, LifeStage.ADULT);
    }

    /** Every small pond fish in a bucket into its own tank: the cold-water ones at 8 C, the garibaldi in sea water at 18 C. */
    @GameTest(template = EMPTY, batch = "bettacraft_pondfish", timeoutTicks = 200)
    public static void pondFishAreCaredForInTheirTanks(GameTestHelper h) {
        int i = 0;
        for (TankmateSpecies s : TankmateSpecies.values()) {
            if (!s.pondFish() || s.isLarge()) continue;
            boolean sea = s.marine();
            float temp = sea ? 18F : s == TankmateSpecies.GOLDFISH || s == TankmateSpecies.SHUBUNKIN || s == TankmateSpecies.STICKLEBACK ? 6F : 10F;
            int x = (i % 4) * 7, z = (i / 4) * 6;
            TankBlockEntity c = tank(h, x, z, 5, 3, 4, temp, sea ? 35F : 0F);
            caredFor(h, c, s, bucket(s));
            i++;
        }
        h.assertTrue(i == 8, "eight small pond fish: " + i);
        h.succeed();
    }

    /** The koi (0.8 m) goes in its transport tub into a 10 x 5 x 3 tank at 6 C; one block shorter is too small. */
    @GameTest(template = EMPTY, batch = "bettacraft_pondfish", timeoutTicks = 200)
    public static void koiNeedsABigTankAndTakesTheCold(GameTestHelper h) {
        TankmateSpecies koi = TankmateSpecies.KOI;
        h.assertTrue(koi.isLarge() && koi.feature() == Feature.POND_FISH, "a big pond fish");
        TankBlockEntity big = tank(h, 0, 0, 10, 3, 5, 6F, 0F);
        BigTankGameTests.ok(BigTankGameTests.insert(h, big, BigFreshwaterGameTests.tub(h, koi)));
        TankmateEntity k = mates(h, big, koi).getFirst();
        k.health().feed();
        TankmateCare.advance(h.getLevel(), big, k, 0.2);
        h.assertTrue((k.stressBits() & BAD) == 0, "the koi at 6 C: stress bits " + Integer.toBinaryString(k.stressBits()));
        TankBlockEntity small = tank(h, 0, 8, 9, 3, 5, 6F, 0F);
        Component e = BigTankGameTests.insert(h, small, BigFreshwaterGameTests.tub(h, koi));
        h.assertTrue(BigTankGameTests.says(e, "message.bettacraft.big.too_small"), "the koi refused by 9 x 3 x 5: " + (e == null ? "accepted" : e.getString()));
        h.assertTrue(mates(h, small, koi).isEmpty(), "no koi in the small tank");
        // the trader sells koi of bred colours in a transport tub
        var trader = net.minecraft.world.entity.EntityTypes.WANDERING_TRADER.create(h.getLevel(), net.minecraft.world.entity.EntitySpawnReason.MOB_SUMMONED);
        var offer = TankmateTrades.koi(h.getLevel(), trader, RandomSource.create(71));
        h.assertTrue(offer != null && !offer.getResult().isEmpty(), "a koi offer");
        h.succeed();
    }

    /**
     * A red goldfish male and a calico female (both pure) spawn at 21 C; the clutch carries their genes, the young all look red
     * and carry calico, and two of them give a quarter calico (fixed seed).
     */
    @GameTest(template = EMPTY, batch = "bettacraft_pondfish", timeoutTicks = 200)
    public static void goldfishColoursFollowTheLocus(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        TankmateSpecies g = TankmateSpecies.GOLDFISH;
        TankBlockEntity c = tank(h, 0, 0, 6, 3, 4, 21F, 0F);
        TankmateGenes red = TankmateGenes.pure(g, "red"), calico = TankmateGenes.pure(g, "calico");
        TankmateEntity m = add(h, c, g, red, false);
        TankmateEntity f = add(h, c, g, calico, true);
        add(h, c, g, red, false);
        Clutch clutch = null;
        for (int i = 0; i < 80 && clutch == null; i++) {
            for (TankmateEntity x : mates(h, c, g)) x.health().feed();
            TankmateBreeding.step(level, c, 0.25);
            for (Clutch k : c.getTank().clutches()) if (k.species == g) clutch = k;
        }
        h.assertTrue(clutch != null, "the goldfish spawned");
        h.assertTrue(clutch.mother.phenotype(g).equals("calico") && clutch.father.phenotype(g).equals("red"), "the clutch has the parents' genes");
        Random r = new Random(7101);
        List<TankmateGenes> f1 = new ArrayList<>();
        for (int i = 0; i < 20; i++) f1.add(TankmateGenes.cross(clutch.mother, clutch.father, r::nextLong));
        for (TankmateGenes y : f1) h.assertTrue(y.phenotype(g).equals("red") && y.carries("calico"), "F1 red carrying calico: " + y.text());
        // a young of the clutch in the tank looks red
        TankmateEntity young = TankmateBreeding.spawn(level, c, g, f1.getFirst(), true, LifeStage.FRY, 1, f.position());
        h.assertTrue(young != null && young.genes().phenotype(g).equals("red"), "the young looks red");
        int cal = 0, n = 400;
        for (int i = 0; i < n; i++) if (TankmateGenes.cross(f1.get(0), f1.get(1), r::nextLong).phenotype(g).equals("calico")) cal++;
        h.assertTrue(cal > n * 0.17 && cal < n * 0.33, "F2: about a quarter calico: " + cal + " of " + n);
        h.assertTrue(m.isAlive(), "the parents live");
        h.succeed();
    }

    /** The switch off: no pond fish at the trader, in the net, in the wild spawns; the koi offer is gone. */
    @GameTest(template = EMPTY, batch = "bettacraft_pondfish_off", timeoutTicks = 100)
    public static void pondFishSwitchOffRemovesTheSources(GameTestHelper h) {
        h.assertTrue(NetCatching.fishTable(NetCatching.Water.RIVER).containsKey(TankmateSpecies.STICKLEBACK), "sticklebacks in rivers");
        h.assertTrue(Wildlife.fishWeight(TankmateSpecies.SUNBLEAK, NetCatching.Water.SWAMP) > 0, "wild sunbleak in swamps");
        h.assertTrue(TraderOffers.fishPool(TankmateSpecies.Trade.COMMON, false).stream().anyMatch(p -> p.target().equals(Target.tankmate(TankmateSpecies.GOLDFISH))),
                "goldfish at the trader");
        try {
            Features.set(Feature.POND_FISH, false);
            for (TankmateSpecies s : TankmateSpecies.values()) {
                if (!s.pondFish()) continue;
                h.assertTrue(!s.available(), s.id() + " not available");
                for (NetCatching.Water w : NetCatching.Water.values()) {
                    h.assertTrue(!NetCatching.fishTable(w).containsKey(s), s.id() + " not in the net in " + w);
                    h.assertTrue(Wildlife.fishWeight(s, w) == 0, s.id() + " not wild in " + w);
                }
                for (TankmateSpecies.Trade t : TankmateSpecies.Trade.values()) {
                    for (boolean sea : new boolean[]{false, true}) {
                        h.assertTrue(TraderOffers.fishPool(t, sea).stream().noneMatch(p -> p.target().equals(Target.tankmate(s))), s.id() + " not at the trader");
                    }
                }
            }
            var trader = net.minecraft.world.entity.EntityTypes.WANDERING_TRADER.create(h.getLevel(), net.minecraft.world.entity.EntitySpawnReason.MOB_SUMMONED);
            h.assertTrue(TankmateTrades.koi(h.getLevel(), trader, RandomSource.create(1)) == null, "no koi offer");
            h.assertTrue(Features.enabled(Feature.TANKMATES), "the other tankmates stay");
        } finally {
            Features.set(Feature.POND_FISH, true);
        }
        h.succeed();
    }
}
