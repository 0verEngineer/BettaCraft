package org.overengineer.bettacraft.gametest;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import net.minecraft.core.BlockPos;
import org.overengineer.bettacraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestAssertException;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import org.overengineer.bettacraft.gametest.framework.GameTestHolder;
import org.overengineer.bettacraft.gametest.framework.PrefixGameTestTemplate;
import org.overengineer.bettacraft.BettaCraft;
import org.overengineer.bettacraft.entity.SwimPose;
import org.overengineer.bettacraft.entity.betta.LifeStage;
import org.overengineer.bettacraft.entity.tankmate.TankmateEntity;
import org.overengineer.bettacraft.registry.ModEntities;
import org.overengineer.bettacraft.tank.TankBlockEntity;
import org.overengineer.bettacraft.tank.TankWaterVolume;
import org.overengineer.bettacraft.tankmates.TankmateBreeding;
import org.overengineer.bettacraft.tankmates.TankmateGenes;
import org.overengineer.bettacraft.tankmates.TankmateSpecies;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * M72: how the fish move, measured over a minute (1200 ticks after a short start):
 * <ul>
 *     <li>points 7: how often they jump: a <b>rush</b> is a rise faster than 0.08 blocks a tick in the water (the fish shot up
 *     through the water), a <b>leap</b> is leaving the water into the air, a <b>landing</b> is lying on the ground out of the
 *     water; in a tank (plecos, corydoras, tetras, goldfish) and in a pond in the world (koi, goldfish, golden orfe, plecos);</li>
 *     <li>point 9: how fast the big fish (koi, bamboo shark) get on and how fast their tail beats: blocks a second, beats a
 *     second (the client's swimming pose, run on the server) and the stride (blocks per beat, in body lengths).</li>
 * </ul>
 * The numbers go to the log ("[m72] ..."); the checks hold the new behaviour (jumps rare, the beat matching the speed).
 */
@GameTestHolder(BettaCraft.MOD_ID)
@PrefixGameTestTemplate(false)
public final class FishMotionGameTests {
    private static final Logger LOGGER = LoggerFactory.getLogger("bettacraft/gametest");
    private static final String EMPTY = "empty_32x10x32";
    private static final String BATCH = "bettacraft_m72_fishmotion";
    private static final int START = 60, TICKS = 1200;

    private FishMotionGameTests() {}

    /** What one fish did. */
    static final class Track {
        final TankmateEntity e;
        final SwimPose pose = new SwimPose();
        Vec3 last;
        boolean wasIn = true, wasGround, rushing;
        int rushes, leaps, landings, ticks, outTicks, movingTicks;
        double dist, beat, movingDist, movingBeat, restBeat, maxRise;
        float phaseLast = Float.NaN;

        Track(TankmateEntity e) {
            this.e = e;
            this.last = e.position();
        }

        void tick(boolean measure) {
            if (!e.isAlive()) return;
            e.tickSwimPose(pose);
            float ph = pose.phase(1F);
            Vec3 p = e.position();
            if (measure) {
                boolean in = e.isInWater();
                double vy = p.y - last.y;
                if (in && vy > 0.08 && !rushing) {
                    rushes++;
                    rushing = true;
                } else if (vy < 0.04) {
                    rushing = false;
                }
                if (wasIn && !in && !e.onGround()) leaps++;
                if (!in && e.onGround() && !wasGround) landings++;
                if (!in) outTicks++;
                double step = Math.hypot(p.x - last.x, p.z - last.z);
                dist += step;
                if (in) maxRise = Math.max(maxRise, vy);
                if (Float.isFinite(phaseLast)) {
                    float d = ph - phaseLast;
                    if (d < -1000F) d += 1000F * (float) (2 * Math.PI); // the pose keeps its phase small
                    beat += d;
                    // moving: faster than 0.2 blocks a second
                    if (step > 0.01) {
                        movingBeat += d;
                        movingDist += step;
                        movingTicks++;
                    } else {
                        restBeat += d;
                    }
                }
                ticks++;
                wasIn = in;
                wasGround = e.onGround();
            }
            phaseLast = ph;
            last = p;
        }

        double minutes() {
            return Math.max(1, ticks) / 1200.0;
        }

        /** Blocks a second. */
        double speed() {
            return dist / Math.max(1, ticks) * 20;
        }

        /** Tail beats a second (a beat is a full sine of the phase). */
        double hz() {
            return beat / (2 * Math.PI) / Math.max(1, ticks) * 20;
        }

        /** Beats a second while it swims (faster than 0.2 blocks a second), NaN when it hardly did. */
        double movingHz() {
            return movingTicks < 40 ? Double.NaN : movingBeat / (2 * Math.PI) / movingTicks * 20;
        }

        /** Blocks a second while it swims. */
        double movingSpeed() {
            return movingTicks < 40 ? Double.NaN : movingDist / movingTicks * 20;
        }

        /** Beats a second while it hardly moves, NaN when it always swam. */
        double restHz() {
            int rest = ticks - movingTicks;
            return rest < 40 ? Double.NaN : restBeat / (2 * Math.PI) / rest * 20;
        }
    }

    /** Per species: rushes, leaps and landings per fish and minute, speed, beat, stride. */
    record Sum(String species, int fish, double rushes, double leaps, double landings, double out, double maxRise, double speed, double hz,
               double movingSpeed, double movingHz, double stride, double restHz) {
        @Override
        public String toString() {
            return String.format(Locale.ROOT, "%s x%d: rushes %.2f/min, leaps %.2f/min, landings %.2f/min, out of water %.0f %%, fastest rise %.3f blocks/tick, "
                            + "%.3f blocks/s, beat %.2f Hz; swimming %.3f blocks/s at %.2f Hz = stride %.2f body lengths; at rest %.2f Hz",
                    species, fish, rushes, leaps, landings, out * 100, maxRise, speed, hz, movingSpeed, movingHz, stride, restHz);
        }
    }

    /** Mean of the finite values (NaN without one). */
    private static double mean(List<Double> v) {
        double s = 0;
        int n = 0;
        for (double d : v) if (Double.isFinite(d)) {
            s += d;
            n++;
        }
        return n == 0 ? Double.NaN : s / n;
    }

    static Map<TankmateSpecies, Sum> sums(List<Track> tracks) {
        Map<TankmateSpecies, List<Track>> by = new LinkedHashMap<>();
        for (Track t : tracks) by.computeIfAbsent(t.e.species(), k -> new ArrayList<>()).add(t);
        Map<TankmateSpecies, Sum> out = new LinkedHashMap<>();
        for (var en : by.entrySet()) {
            double r = 0, l = 0, g = 0, o = 0, v = 0, hz = 0, rise = 0;
            List<Double> mv = new ArrayList<>(), mh = new ArrayList<>(), rh = new ArrayList<>();
            int n = en.getValue().size();
            for (Track t : en.getValue()) {
                r += t.rushes / t.minutes();
                l += t.leaps / t.minutes();
                g += t.landings / t.minutes();
                o += t.outTicks / (double) Math.max(1, t.ticks);
                v += t.speed();
                hz += t.hz();
                rise = Math.max(rise, t.maxRise);
                mv.add(t.movingSpeed());
                mh.add(t.movingHz());
                rh.add(t.restHz());
            }
            double len = en.getKey().length();
            double ms = mean(mv), mhz = mean(mh);
            double stride = Double.isFinite(ms) && mhz > 1e-6 ? ms / mhz / len : Double.NaN;
            out.put(en.getKey(), new Sum(en.getKey().id(), n, r / n, l / n, g / n, o / n, rise, v / n, hz / n, ms, mhz, stride, mean(rh)));
        }
        return out;
    }

    private static void measure(GameTestHelper h, String where, List<Track> tracks, java.util.function.Consumer<Map<TankmateSpecies, Sum>> check) {
        int[] tick = {0};
        h.onEachTick(() -> {
            tick[0]++;
            for (Track t : tracks) t.tick(tick[0] > START);
        });
        h.runAtTickTime(START + TICKS + 2, () -> {
            Map<TankmateSpecies, Sum> s = sums(tracks);
            for (Sum x : s.values()) LOGGER.info("[m72] {}: {}", where, x);
            check.accept(s);
            h.succeed();
        });
    }

    private static TankmateEntity inTank(GameTestHelper h, TankBlockEntity c, TankmateSpecies s, int i) {
        TankWaterVolume w = new TankWaterVolume(c.getTank());
        var b = w.box();
        double fx = 0.2 + 0.6 * ((i * 37) % 10) / 10.0, fz = 0.2 + 0.6 * ((i * 53) % 10) / 10.0;
        Vec3 p = w.clamp(new Vec3(b.minX + (b.maxX - b.minX) * fx, b.minY + 0.4, b.minZ + (b.maxZ - b.minZ) * fz), 0.4, 0.1, 0.2);
        TankmateEntity e = TankmateBreeding.spawn(h.getLevel(), c, s, TankmateGenes.wild(s), i % 2 == 0, LifeStage.ADULT, 0, p);
        if (e == null) throw new org.overengineer.bettacraft.gametest.framework.GameTestFailure("could not spawn " + s.id());
        e.getRandom().setSeed(7200L + i);
        e.health().feed();
        return e;
    }

    /** A wild fish in the water of the world at (x, y, z) of the test. */
    private static TankmateEntity wild(GameTestHelper h, TankmateSpecies s, double x, double y, double z, int i) {
        TankmateEntity e = ModEntities.TANKMATES.get(s).get().create(h.getLevel(), net.minecraft.world.entity.EntitySpawnReason.MOB_SUMMONED);
        if (e == null) throw new org.overengineer.bettacraft.gametest.framework.GameTestFailure("no " + s.id());
        Vec3 p = h.absoluteVec(new Vec3(x, y, z));
        e.snapTo(p.x, p.y, p.z, i * 47F, 0F);
        e.getRandom().setSeed(7300L + i);
        e.setPersistenceRequired();
        h.getLevel().addFreshEntity(e);
        return e;
    }

    /** A pond in the ground: grass up to y 3, the water 2 deep (y 2 and 3) over sand from x, z 2 to 2 + size - 1. */
    private static void pond(GameTestHelper h, int size) {
        for (int x = 0; x < size + 4; x++) for (int z = 0; z < size + 4; z++) {
            boolean water = x >= 2 && z >= 2 && x < size + 2 && z < size + 2;
            h.setBlock(new BlockPos(x, 1, z), water ? Blocks.SAND.defaultBlockState() : Blocks.DIRT.defaultBlockState());
            for (int y = 2; y <= 3; y++) h.setBlock(new BlockPos(x, y, z), water ? Blocks.WATER.defaultBlockState() : y == 3 ? Blocks.GRASS_BLOCK.defaultBlockState() : Blocks.DIRT.defaultBlockState());
        }
    }

    // ------------------------------------------------------------------ point 7: jumps

    /** Plecos, corydoras, neon tetras and goldfish in a 6 x 3 x 4 tank for a minute: no rushes up through the water. */
    @GameTest(template = EMPTY, batch = BATCH, timeoutTicks = START + TICKS + 200)
    public static void fishSeldomRushUpInATank(GameTestHelper h) {
        TankBlockEntity c = BigTankGameTests.tank(h, 1, 1, 1, 6, 3, 4, 0F);
        c.getTank().setWaterTemp(24F);
        c.getTank().setTargetTemp(24F);
        List<Track> tracks = new ArrayList<>();
        int i = 0;
        for (TankmateSpecies s : List.of(TankmateSpecies.BRISTLENOSE_PLECO, TankmateSpecies.BRISTLENOSE_PLECO, TankmateSpecies.ZEBRA_PLECO,
                TankmateSpecies.LEOPARD_FROG_PLECO, TankmateSpecies.PANDA_CORY, TankmateSpecies.PANDA_CORY, TankmateSpecies.PANDA_CORY,
                TankmateSpecies.NEON_TETRA, TankmateSpecies.NEON_TETRA, TankmateSpecies.NEON_TETRA, TankmateSpecies.NEON_TETRA,
                TankmateSpecies.GOLDFISH, TankmateSpecies.GOLDFISH)) {
            tracks.add(new Track(inTank(h, c, s, i++)));
        }
        measure(h, "tank", tracks, s -> {
            for (Sum x : s.values()) {
                if (x.rushes() > 0.5) throw new org.overengineer.bettacraft.gametest.framework.GameTestFailure("rushes up through the water: " + x);
                if (x.leaps() > 0.01) throw new org.overengineer.bettacraft.gametest.framework.GameTestFailure("out of a tank's water: " + x);
            }
        });
    }

    /** Koi, goldfish, golden orfes and plecos in a pond in the world (2 deep, flush with the grass) for a minute. */
    @GameTest(template = EMPTY, batch = BATCH, timeoutTicks = START + TICKS + 200)
    public static void fishSeldomLeapOutOfAPond(GameTestHelper h) {
        pond(h, 14);
        List<Track> tracks = new ArrayList<>();
        int i = 0;
        for (TankmateSpecies s : List.of(TankmateSpecies.KOI, TankmateSpecies.KOI, TankmateSpecies.KOI, TankmateSpecies.GOLDFISH, TankmateSpecies.GOLDFISH,
                TankmateSpecies.GOLDFISH, TankmateSpecies.GOLDEN_ORFE, TankmateSpecies.GOLDEN_ORFE, TankmateSpecies.GOLDEN_ORFE,
                TankmateSpecies.BRISTLENOSE_PLECO, TankmateSpecies.BRISTLENOSE_PLECO)) {
            tracks.add(new Track(wild(h, s, 4.5 + (i % 4) * 3, 2.6, 4.5 + (i / 4) * 3, i)));
            i++;
        }
        measure(h, "pond", tracks, s -> {
            for (Sum x : s.values()) {
                if (x.rushes() > 0.5) throw new org.overengineer.bettacraft.gametest.framework.GameTestFailure("rushes up through the water: " + x);
                if (x.leaps() > 0.5) throw new org.overengineer.bettacraft.gametest.framework.GameTestFailure("leaps out of the pond: " + x);
            }
        });
    }

    // ------------------------------------------------------------------ point 9: the big fish

    /** Two koi in a 10 x 3 x 5 tank and two in a pond, two bamboo sharks in a 12 x 3 x 6 sea water tank: speed, beat, stride. */
    @GameTest(template = EMPTY, batch = BATCH, timeoutTicks = START + TICKS + 200)
    public static void bigFishBeatMatchesTheirSpeed(GameTestHelper h) {
        TankBlockEntity koiTank = BigTankGameTests.tank(h, 1, 1, 1, 10, 3, 5, 0F);
        koiTank.getTank().setWaterTemp(18F);
        koiTank.getTank().setTargetTemp(18F);
        TankBlockEntity sharkTank = BigTankGameTests.tank(h, 1, 1, 8, 12, 3, 6, 35F);
        List<Track> tracks = new ArrayList<>();
        tracks.add(new Track(inTank(h, koiTank, TankmateSpecies.KOI, 0)));
        tracks.add(new Track(inTank(h, koiTank, TankmateSpecies.KOI, 1)));
        tracks.add(new Track(inTank(h, sharkTank, TankmateSpecies.BAMBOO_SHARK, 2)));
        tracks.add(new Track(inTank(h, sharkTank, TankmateSpecies.BAMBOO_SHARK, 3)));
        measure(h, "big tanks", tracks, s -> {
            for (Sum x : s.values()) check(x);
        });
    }

    /** Three koi in a pond in the world: speed, beat, stride. */
    @GameTest(template = EMPTY, batch = BATCH, timeoutTicks = START + TICKS + 200)
    public static void koiInAPondGetOn(GameTestHelper h) {
        pond(h, 16);
        List<Track> tracks = new ArrayList<>();
        for (int i = 0; i < 3; i++) tracks.add(new Track(wild(h, TankmateSpecies.KOI, 6.5 + i * 3, 2.6, 9.5, 10 + i)));
        measure(h, "koi pond", tracks, s -> {
            for (Sum x : s.values()) check(x);
        });
    }

    /**
     * A big fish: while it swims at most 2.5 beats a second and at least 0.3 body lengths a beat, at rest at most one beat a
     * second; a koi (it never rests) gets on at 0.15 blocks a second at least.
     */
    private static void check(Sum x) {
        if (x.species().equals("koi") && x.speed() < 0.15) throw new org.overengineer.bettacraft.gametest.framework.GameTestFailure("hardly gets on: " + x);
        if (Double.isFinite(x.movingHz()) && x.movingHz() > 2.5) throw new org.overengineer.bettacraft.gametest.framework.GameTestFailure("beats too fast: " + x);
        if (Double.isFinite(x.stride()) && x.stride() < 0.3) throw new org.overengineer.bettacraft.gametest.framework.GameTestFailure("beats much for the way: " + x);
        if (Double.isFinite(x.restHz()) && x.restHz() > 1.0) throw new org.overengineer.bettacraft.gametest.framework.GameTestFailure("beats fast at rest: " + x);
    }
}
