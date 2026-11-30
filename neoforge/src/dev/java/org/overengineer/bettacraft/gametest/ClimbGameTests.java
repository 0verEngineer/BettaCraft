package org.overengineer.bettacraft.gametest;

import java.util.Locale;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import org.overengineer.bettacraft.gametest.framework.GameTest;
import org.overengineer.bettacraft.gametest.framework.GameTestFailure;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import org.overengineer.bettacraft.gametest.framework.GameTestHolder;
import org.overengineer.bettacraft.gametest.framework.PrefixGameTestTemplate;
import org.overengineer.bettacraft.BettaCraft;
import org.overengineer.bettacraft.registry.ModEntities;
import org.overengineer.bettacraft.terrarium.HerpEntity;
import org.overengineer.bettacraft.terrarium.HerpSpecies;
import org.overengineer.bettacraft.terrarium.WorldClimbing;

/**
 * M72 point 11: every animal that climbs in the world goes up three blocks of stone (the step climbers a staircase of three
 * one-block steps, the crested gecko a three-block wall, the mudskipper a wall of logs) with its hitbox flat on the face (the
 * renderer lays the belly on the face of the hitbox) and without taking any damage on the way. The frogs hop up the
 * staircase, also without damage.
 */
@GameTestHolder(BettaCraft.MOD_ID)
@PrefixGameTestTemplate(false)
public final class ClimbGameTests {
    private static final String EMPTY = "empty_32x10x32";
    private static final String BATCH = "bettacraft_m72_climb";
    /** How far the hitbox may stand off the face it climbs (blocks). */
    static final double MAX_GAP = 0.02;

    private static final org.slf4j.Logger LOGGER = org.slf4j.LoggerFactory.getLogger("bettacraft/gametest");

    private ClimbGameTests() {}

    private static void check(boolean ok, String what) {
        if (!ok) throw new GameTestFailure(what);
    }

    /** Distance from the hitbox to the next block face in direction {@code d} (0 when it touches it). */
    public static double gap(AABB bb, Direction d) {
        return WorldClimbing.gap(bb, d);
    }

    /** Whether a face stands next to the hitbox in direction {@code d} at the middle of its height (it is beside the wall, not over its top). */
    private static boolean beside(HerpEntity e, Direction d) {
        AABB bb = e.getBoundingBox();
        double y = (bb.minY + bb.maxY) * 0.5, x = (bb.minX + bb.maxX) * 0.5, z = (bb.minZ + bb.maxZ) * 0.5;
        double reach = e.getBbWidth() * 0.5 + 0.5;
        BlockPos p = BlockPos.containing(x + d.getStepX() * reach, y, z + d.getStepZ() * reach);
        return !e.level().getBlockState(p).getCollisionShape(e.level(), p).isEmpty();
    }

    /** Stone floor (y 1) and three one-block steps of stone at x 12, 14 and 16 (tops at y 3, 4, 5 relative). */
    private static void staircase(GameTestHelper h) {
        for (int x = 0; x < 32; x++) for (int z = 0; z < 32; z++) {
            h.setBlock(new BlockPos(x, 1, z), Blocks.STONE.defaultBlockState());
            for (int y = 2; y <= 4; y++) if (x >= 10 + 2 * (y - 1)) h.setBlock(new BlockPos(x, y, z), Blocks.STONE.defaultBlockState());
        }
    }

    /** Stone floor and a three-block wall of {@code wall} at x 12 (its top at y 5 relative). */
    private static void wall(GameTestHelper h, BlockState wall) {
        for (int x = 0; x < 32; x++) for (int z = 0; z < 32; z++) {
            h.setBlock(new BlockPos(x, 1, z), Blocks.STONE.defaultBlockState());
            if (x == 12) for (int y = 2; y <= 4; y++) h.setBlock(new BlockPos(x, y, z), wall);
        }
    }

    private static HerpEntity herp(GameTestHelper h, HerpSpecies s, double x, double y, double z, long seed) {
        HerpEntity e = ModEntities.herp(s).create(h.getLevel(), net.minecraft.world.entity.EntitySpawnReason.MOB_SUMMONED);
        if (e == null) throw new GameTestFailure("no " + s.id());
        BlockPos p = h.absolutePos(BlockPos.ZERO);
        e.snapTo(p.getX() + x, p.getY() + y, p.getZ() + z, 0, 0);
        e.getRandom().setSeed(seed);
        e.setPersistenceRequired();
        h.getLevel().addFreshEntity(e);
        e.stopGoalsForTest();
        return e;
    }

    /** What happened to a climber during a test. */
    private static final class Watch {
        final HerpEntity e;
        boolean climbed;
        int climbTicks, offTicks;
        double maxGap, sumGap, maxY = -1e9;
        float lastHealth;
        String hurt;

        Watch(HerpEntity e) {
            this.e = e;
            lastHealth = e.getHealth();
        }

        void tick(double ground) {
            Direction d = e.herpPose().wall();
            if (e.climbingInWorld() && d != null && beside(e, d)) {
                climbed = true;
                climbTicks++;
                double g = gap(e.getBoundingBox(), d);
                if (g > MAX_GAP) offTicks++;
                maxGap = Math.max(maxGap, g);
                sumGap += g;
            }
            maxY = Math.max(maxY, e.getY() - ground);
            if (e.getHealth() < lastHealth && hurt == null) {
                var src = e.getLastDamageSource();
                hurt = String.format(Locale.ROOT, "%s at %s (climbing %s, %.2f hp)", src == null ? "?" : src.getMsgId(), e.position(),
                        e.climbingInWorld(), lastHealth - e.getHealth());
            }
            lastHealth = e.getHealth();
        }

        String numbers() {
            return String.format(Locale.ROOT, "%s: climb ticks %d (off the face %d), max gap %.3f, mean gap %.3f, up %.2f, hurt %s", e.species().id(), climbTicks, offTicks,
                    maxGap, climbTicks == 0 ? 0 : sumGap / climbTicks, maxY, hurt);
        }
    }

    /**
     * One climber: walks east (navigation for the step climbers, its move control for the wall climbers) until it stands three
     * blocks up; it climbed on the face, the hitbox stayed on the face, and nothing hurt it.
     */
    private static void climbs(GameTestHelper h, HerpSpecies s, long seed) {
        WorldClimbing.Style style = WorldClimbing.style(s);
        if (style == WorldClimbing.Style.WALL) wall(h, Blocks.STONE.defaultBlockState());
        else if (style == WorldClimbing.Style.ROOTS) wall(h, Blocks.OAK_LOG.defaultBlockState());
        else staircase(h);
        BlockPos base = h.absolutePos(BlockPos.ZERO);
        double ground = base.getY() + 2;
        HerpEntity e = herp(h, s, 9.5, 2, 16.5, seed);
        Watch w = new Watch(e);
        boolean steps = style == WorldClimbing.Style.STEP || style == WorldClimbing.Style.NONE;
        h.onEachTick(() -> {
            w.tick(ground);
            if (e.climbingInWorld() || e.getY() > ground + 2.95) return;
            if (steps) {
                if (e.getNavigation().isDone()) e.getNavigation().moveTo(base.getX() + 20.5, base.getY() + 5, base.getZ() + 16.5, 1.0);
            } else {
                e.getMoveControl().setWantedPosition(base.getX() + 12.5, e.getY(), base.getZ() + 16.5, 1.0);
            }
        });
        h.succeedWhen(() -> {
            check(w.hurt == null, w.numbers());
            check(e.getY() > ground + 2.95 && e.onGround() && !e.climbingInWorld(), "three blocks up: " + e.position() + " / " + w.numbers());
            if (style != WorldClimbing.Style.NONE) {
                check(w.climbed, "climbed on the face: " + w.numbers());
                check(w.maxGap <= MAX_GAP, "hitbox on the face: " + w.numbers());
            }
            check(e.getHealth() >= e.getMaxHealth() - 1e-3, "full health: " + e.getHealth() + " / " + w.numbers());
            LOGGER.info("[climb] {}", w.numbers());
        });
    }

    /**
     * A crested gecko (and a mudskipper on logs) climbs five blocks up a six-block face, holds on and comes down again along the
     * face: the way down is no fall (no fall damage when it reaches the ground).
     */
    private static void comesDown(GameTestHelper h, HerpSpecies s, BlockState face, long seed) {
        comesDown(h, s, face, seed, 6, 5, 20);
    }

    private static void comesDown(GameTestHelper h, HerpSpecies s, BlockState face, long seed, int wall, int up, int hold) {
        for (int x = 0; x < 32; x++) for (int z = 0; z < 32; z++) {
            h.setBlock(new BlockPos(x, 1, z), Blocks.STONE.defaultBlockState());
            if (x == 12) for (int y = 2; y < 2 + wall; y++) h.setBlock(new BlockPos(x, y, z), face);
        }
        BlockPos base = h.absolutePos(BlockPos.ZERO);
        double ground = base.getY() + 2;
        HerpEntity e = herp(h, s, 9.5, 2, 16.5, seed);
        e.climbPart(up, hold);
        Watch w = new Watch(e);
        boolean[] down = {false};
        h.onEachTick(() -> {
            w.tick(ground);
            if (w.maxY > up - 0.1 && !e.climbingInWorld() && e.onGround()) down[0] = true;
            if (!e.climbingInWorld() && w.maxY < 1) e.getMoveControl().setWantedPosition(base.getX() + 12.5, e.getY(), base.getZ() + 16.5, 1.0);
        });
        h.succeedWhen(() -> {
            check(w.maxY > up - 0.1, up + " blocks up: " + w.numbers());
            check(down[0] && e.getY() < ground + 0.1, "down again: " + e.position() + " / " + w.numbers());
            check(w.hurt == null && e.getHealth() >= e.getMaxHealth() - 1e-3, "unhurt: " + w.numbers());
            check(w.maxGap <= MAX_GAP, "hitbox on the face: " + w.numbers());
            LOGGER.info("[climb] down {}", w.numbers());
        });
    }

    @GameTest(template = EMPTY, batch = BATCH, timeoutTicks = 1600)
    public static void climbCrestedGeckoComesDownUnhurt(GameTestHelper h) {
        comesDown(h, HerpSpecies.CRESTED_GECKO, Blocks.STONE.defaultBlockState(), 7211L);
    }

    /** Seven blocks up an eight-block wall and a long hold there: the way down still reaches the ground (it let go high up). */
    @GameTest(template = EMPTY, batch = BATCH, timeoutTicks = 1600)
    public static void climbCrestedGeckoLongHoldComesDownUnhurt(GameTestHelper h) {
        comesDown(h, HerpSpecies.CRESTED_GECKO, Blocks.STONE.defaultBlockState(), 7213L, 8, 7, 500);
    }

    @GameTest(template = EMPTY, batch = BATCH, timeoutTicks = 1600)
    public static void climbMudskipperComesDownUnhurt(GameTestHelper h) {
        comesDown(h, HerpSpecies.MUDSKIPPER, Blocks.OAK_LOG.defaultBlockState(), 7212L);
    }

    /**
     * Three of every climber roam with their own goals over a field of random steps and walls (fixed layout): whenever one is on a
     * face its hitbox lies on it (before the fix a Reeves' turtle that bumped into one face climbed another 0.5-0.6 off it),
     * and none gets hurt. An invariant test: how often they climb varies with the batch.
     */
    @GameTest(template = EMPTY, batch = BATCH, timeoutTicks = 2500)
    public static void climbRoamingAnimalsStayOnTheFace(GameTestHelper h) {
        java.util.Random r = new java.util.Random(72);
        for (int x = 0; x < 32; x++) for (int z = 0; z < 32; z++) h.setBlock(new BlockPos(x, 1, z), Blocks.GRASS_BLOCK.defaultBlockState());
        // a fence of iron bars round the field (no face to climb, too high to step over): nobody walks off to the next test
        for (int i = 0; i < 32; i++) for (int y = 2; y <= 3; y++) for (BlockPos b : new BlockPos[] {new BlockPos(i, y, 0), new BlockPos(i, y, 31), new BlockPos(0, y, i), new BlockPos(31, y, i)})
            h.setBlock(b, Blocks.IRON_BARS.defaultBlockState());
        for (int i = 0; i < 40; i++) {
            int x = 2 + r.nextInt(27), z = 2 + r.nextInt(27), w = 1 + r.nextInt(4), d = 1 + r.nextInt(4), ht = r.nextInt(3) == 0 ? 3 : 1;
            for (int a2 = x; a2 < Math.min(31, x + w); a2++) for (int b = z; b < Math.min(31, z + d); b++) for (int y = 2; y < 2 + ht; y++)
                h.setBlock(new BlockPos(a2, y, b), Blocks.STONE.defaultBlockState());
        }
        java.util.List<Watch> ws = new java.util.ArrayList<>();
        HerpSpecies[] sp = {HerpSpecies.MUSK, HerpSpecies.SLIDER, HerpSpecies.HERMANN, HerpSpecies.REEVES, HerpSpecies.LEOPARD_GECKO, HerpSpecies.CRESTED_GECKO,
                HerpSpecies.CORN_SNAKE, HerpSpecies.MUDSKIPPER};
        int n = 0;
        for (HerpSpecies s : sp) for (int k = 0; k < 3; k++) {
            int x, z;
            do {
                x = 1 + r.nextInt(30);
                z = 1 + r.nextInt(30);
            } while (!h.getBlockState(new BlockPos(x, 2, z)).isAir() || !h.getBlockState(new BlockPos(x, 3, z)).isAir());
            HerpEntity e = ModEntities.herp(s).create(h.getLevel(), net.minecraft.world.entity.EntitySpawnReason.MOB_SUMMONED);
            BlockPos p = h.absolutePos(new BlockPos(x, 2, z));
            e.snapTo(p.getX() + 0.5, p.getY(), p.getZ() + 0.5, r.nextFloat() * 360, 0);
            e.getRandom().setSeed(7300L + n++);
            e.setPersistenceRequired();
            h.getLevel().addFreshEntity(e);
            ws.add(new Watch(e));
        }
        double ground = h.absolutePos(BlockPos.ZERO).getY() + 2;
        java.util.Map<String, double[]> starts = new java.util.TreeMap<>();
        boolean[] was = new boolean[ws.size()];
        h.onEachTick(() -> {
            for (int i = 0; i < ws.size(); i++) {
                Watch w = ws.get(i);
                w.tick(ground);
                boolean c = w.e.climbingInWorld();
                if (c && !was[i] && w.e.herpPose().wall() != null) {
                    double g = gap(w.e.getBoundingBox(), w.e.herpPose().wall());
                    double[] st = starts.computeIfAbsent(w.e.species().id(), k -> new double[2]);
                    st[0]++;
                    st[1] = Math.max(st[1], g);
                }
                was[i] = c;
            }
        });
        h.runAtTickTime(2400, () -> {
            int climbs = 0;
            for (Watch w : ws) {
                check(w.hurt == null, "unhurt: " + w.numbers());
                check(w.maxGap <= MAX_GAP, "hitbox on the face: " + w.numbers());
                climbs += w.climbTicks > 0 ? 1 : 0;
            }
            starts.forEach((k, v) -> LOGGER.info(String.format(Locale.ROOT, "[climbroam] %s: %d climbs, gap at the start max %.3f", k, (int) v[0], v[1])));
            // (how many climb depends on the level's random in the batch: the climbing itself is proven by the tests above)
            LOGGER.info("[climbroam] {} of {} climbed", climbs, ws.size());
            h.succeed();
        });
    }

    /**
     * M72 point 11 (ports): the user saw a turtle take damage in a 26.x client. Two of every turtle walk four minutes over a fenced
     * course of one-block steps (they climb them) and two- and three-block blocks and the fence (they bump into them), always to
     * a new target (fixed random): none takes any damage (fall, wall, suffocation), none dies.
     */
    @GameTest(template = EMPTY, batch = BATCH, timeoutTicks = 5000)
    public static void climbTurtlesWanderUnhurt(GameTestHelper h) {
        java.util.Random r = new java.util.Random(7272);
        for (int x = 0; x < 32; x++) for (int z = 0; z < 32; z++) {
            h.setBlock(new BlockPos(x, 1, z), Blocks.GRASS_BLOCK.defaultBlockState());
            if (x == 0 || z == 0 || x == 31 || z == 31) for (int y = 2; y <= 4; y++) h.setBlock(new BlockPos(x, y, z), Blocks.STONE.defaultBlockState());
        }
        for (int i = 0; i < 36; i++) {
            int x = 3 + r.nextInt(25), z = 3 + r.nextInt(25), w = 1 + r.nextInt(4), d = 1 + r.nextInt(4), ht = i % 4 == 0 ? 3 : i % 4 == 1 ? 2 : 1;
            for (int a = x; a < Math.min(30, x + w); a++) for (int b = z; b < Math.min(30, z + d); b++) for (int y = 2; y < 2 + ht; y++)
                h.setBlock(new BlockPos(a, y, b), Blocks.STONE.defaultBlockState());
        }
        BlockPos base = h.absolutePos(BlockPos.ZERO);
        double ground = base.getY() + 2;
        java.util.List<Watch> ws = new java.util.ArrayList<>();
        int n = 0;
        for (HerpSpecies s : HerpSpecies.TURTLES) for (int k = 0; k < 2; k++) {
            int x, z;
            do {
                x = 2 + r.nextInt(28);
                z = 2 + r.nextInt(28);
            } while (!h.getBlockState(new BlockPos(x, 2, z)).isAir() || !h.getBlockState(new BlockPos(x, 3, z)).isAir());
            ws.add(new Watch(herp(h, s, x + 0.5, 2, z + 0.5, 7400L + n++)));
        }
        java.util.Random targets = new java.util.Random(7373);
        int[] climbs = new int[1];
        h.onEachTick(() -> {
            for (Watch w : ws) {
                boolean was = w.climbed;
                w.tick(ground);
                if (w.climbed && !was) climbs[0]++;
                if (!w.e.climbingInWorld() && w.e.getNavigation().isDone())
                    w.e.getNavigation().moveTo(base.getX() + 1.5 + targets.nextInt(29), base.getY() + 2, base.getZ() + 1.5 + targets.nextInt(29), 1.0);
            }
        });
        h.runAtTickTime(4800, () -> {
            for (Watch w : ws) {
                LOGGER.info("[turtlewander] {}, health {}/{}", w.numbers(), w.e.getHealth(), w.e.getMaxHealth());
                check(w.e.isAlive(), "alive: " + w.numbers());
                check(w.hurt == null && w.e.getHealth() >= w.e.getMaxHealth() - 1e-3, "unhurt: " + w.numbers());
            }
            check(climbs[0] >= 2, "some of them climbed a step: " + climbs[0]);
            h.succeed();
        });
    }

    /**
     * M72 point 11 (ports): turtles in their tanks (slider, Reeves' and musk turtle in a paludarium, the tortoise in a dry
     * terrarium) for two minutes: no damage (suffocation, walls, falls; the care's slow harm needs days).
     */
    @GameTest(template = EMPTY, batch = BATCH, timeoutTicks = 2600)
    public static void climbTurtlesInTanksUnhurt(GameTestHelper h) {
        var palu = TurtleGameTests.paludarium(h, 2, Blocks.MOSS_BLOCK.defaultBlockState());
        var dry = TurtleGameTests.terrarium(h, 14);
        java.util.List<Watch> ws = new java.util.ArrayList<>();
        for (HerpSpecies s : new HerpSpecies[] {HerpSpecies.SLIDER, HerpSpecies.REEVES, HerpSpecies.MUSK}) ws.add(new Watch(TurtleGameTests.put(h, palu, s, true)));
        ws.add(new Watch(TurtleGameTests.put(h, dry, HerpSpecies.HERMANN, true)));
        ws.add(new Watch(TurtleGameTests.put(h, dry, HerpSpecies.HERMANN, false)));
        h.onEachTick(() -> {
            for (Watch w : ws) w.tick(0);
        });
        h.runAtTickTime(2400, () -> {
            for (Watch w : ws) {
                LOGGER.info("[turtletank] {}, health {}/{}, in tank {}", w.numbers(), w.e.getHealth(), w.e.getMaxHealth(), w.e.inTank());
                check(w.e.isAlive() && w.e.inTank(), "alive in its tank: " + w.numbers());
                check(w.hurt == null && w.e.getHealth() >= w.e.getMaxHealth() - 1e-3, "unhurt: " + w.numbers());
            }
            h.succeed();
        });
    }

    @GameTest(template = EMPTY, batch = BATCH, timeoutTicks = 1200)
    public static void climbMuskTurtle(GameTestHelper h) {
        climbs(h, HerpSpecies.MUSK, 7201L);
    }

    @GameTest(template = EMPTY, batch = BATCH, timeoutTicks = 1200)
    public static void climbSlider(GameTestHelper h) {
        climbs(h, HerpSpecies.SLIDER, 7202L);
    }

    @GameTest(template = EMPTY, batch = BATCH, timeoutTicks = 1600)
    public static void climbHermannTortoise(GameTestHelper h) {
        climbs(h, HerpSpecies.HERMANN, 7203L);
    }

    @GameTest(template = EMPTY, batch = BATCH, timeoutTicks = 1200)
    public static void climbReevesTurtle(GameTestHelper h) {
        climbs(h, HerpSpecies.REEVES, 7204L);
    }

    @GameTest(template = EMPTY, batch = BATCH, timeoutTicks = 1200)
    public static void climbLeopardGecko(GameTestHelper h) {
        climbs(h, HerpSpecies.LEOPARD_GECKO, 7205L);
    }

    @GameTest(template = EMPTY, batch = BATCH, timeoutTicks = 1200)
    public static void climbCrestedGecko(GameTestHelper h) {
        climbs(h, HerpSpecies.CRESTED_GECKO, 7206L);
    }

    @GameTest(template = EMPTY, batch = BATCH, timeoutTicks = 1200)
    public static void climbCornSnake(GameTestHelper h) {
        climbs(h, HerpSpecies.CORN_SNAKE, 7207L);
    }

    @GameTest(template = EMPTY, batch = BATCH, timeoutTicks = 1200)
    public static void climbMudskipper(GameTestHelper h) {
        climbs(h, HerpSpecies.MUDSKIPPER, 7208L);
    }

    @GameTest(template = EMPTY, batch = BATCH, timeoutTicks = 1200)
    public static void climbHornedFrogHops(GameTestHelper h) {
        climbs(h, HerpSpecies.HORNED_FROG, 7209L);
    }

    @GameTest(template = EMPTY, batch = BATCH, timeoutTicks = 1200)
    public static void climbDartFrogHops(GameTestHelper h) {
        climbs(h, HerpSpecies.DART_FROG, 7210L);
    }

    // ------------------------------------------------------------------ the turtles over a long time (M72 port, 26.1.2)

    /** The turtles: they took damage in the user's 26.1.2 client. */
    private static final HerpSpecies[] TURTLES = {HerpSpecies.MUSK, HerpSpecies.SLIDER, HerpSpecies.HERMANN, HerpSpecies.REEVES};

    /** Every hurt of the animals watched: what, where, climbing, in a wall, air (logged and returned for the failure). */
    private static final class Hurts {
        final java.util.List<HerpEntity> es = new java.util.ArrayList<>();
        final java.util.Map<HerpEntity, Float> last = new java.util.HashMap<>();
        final java.util.List<String> hurts = new java.util.ArrayList<>();
        int inWall, climbTicks, minAir = Integer.MAX_VALUE;

        void add(HerpEntity e) {
            es.add(e);
            last.put(e, e.getHealth());
        }

        void tick() {
            for (HerpEntity e : es) {
                if (e.isInWall()) inWall++;
                if (e.climbingInWorld()) climbTicks++;
                minAir = Math.min(minAir, e.getAirSupply());
                float before = last.get(e);
                if (!e.isRemoved() && e.getHealth() < before) {
                    var src = e.getLastDamageSource();
                    String s = String.format(Locale.ROOT, "%s %.2f hp by %s at %s (climbing %s, in wall %s, in water %s, air %d, fall %.2f, pose %s)", e.species().id(),
                            before - e.getHealth(), src == null ? "?" : src.getMsgId(), e.position(), e.climbingInWorld(), e.isInWall(), e.isInWater(),
                            e.getAirSupply(), e.fallDistance, e.herpPose());
                    hurts.add(s);
                    LOGGER.info("[turtles] HURT {}", s);
                }
                last.put(e, e.getHealth());
            }
        }

        String numbers() {
            return String.format(Locale.ROOT, "%d animals, climb ticks %d, ticks in a wall %d, min air %d, hurts %d %s", es.size(), climbTicks, inWall, minAir,
                    hurts.size(), hurts.size() > 3 ? hurts.subList(0, 3) : hurts);
        }
    }

    /**
     * Three of each turtle wander five minutes with their own goals over a fenced course of steps, two- and three-block walls,
     * slabs, stairs, a two-block ledge, gravel, a hole and a shallow pool: none gets hurt (fall, suffocation in a wall, a wall bump,
     * drowning), none stands in a wall.
     */
    @GameTest(template = EMPTY, batch = BATCH, timeoutTicks = 6200)
    public static void climbTurtlesWanderTheWorldUnhurt(GameTestHelper h) {
        java.util.Random r = new java.util.Random(7272);
        BlockState stone = Blocks.STONE.defaultBlockState();
        for (int x = 0; x < 32; x++) for (int z = 0; z < 32; z++) h.setBlock(new BlockPos(x, 1, z), Blocks.GRASS_BLOCK.defaultBlockState());
        for (int i = 0; i < 32; i++) for (int y = 2; y <= 3; y++) for (BlockPos b : new BlockPos[] {new BlockPos(i, y, 0), new BlockPos(i, y, 31), new BlockPos(0, y, i), new BlockPos(31, y, i)})
            h.setBlock(b, Blocks.IRON_BARS.defaultBlockState());
        // a raised plateau (two blocks, its edge a ledge to step down from in two one-block steps or to drop off)
        for (int x = 22; x < 31; x++) for (int z = 22; z < 31; z++) for (int y = 2; y <= 3; y++) h.setBlock(new BlockPos(x, y, z), stone);
        for (int z = 22; z < 31; z++) h.setBlock(new BlockPos(21, 2, z), stone);
        // a shallow pool (one deep) and a hole (one deep, dry)
        for (int x = 3; x < 8; x++) for (int z = 22; z < 28; z++) h.setBlock(new BlockPos(x, 1, z), Blocks.WATER.defaultBlockState());
        for (int x = 12; x < 14; x++) for (int z = 24; z < 26; z++) h.setBlock(new BlockPos(x, 1, z), Blocks.AIR.defaultBlockState());
        // random obstacles: steps, walls, slabs, stairs, gravel
        for (int i = 0; i < 45; i++) {
            int x = 2 + r.nextInt(18), z = 2 + r.nextInt(18), w = 1 + r.nextInt(3), d = 1 + r.nextInt(3), k = r.nextInt(6);
            BlockState b = switch (k) {
                case 0 -> Blocks.STONE_SLAB.defaultBlockState();
                case 1 -> Blocks.STONE_STAIRS.defaultBlockState().setValue(net.minecraft.world.level.block.StairBlock.FACING, Direction.from2DDataValue(r.nextInt(4)));
                case 2 -> Blocks.GRAVEL.defaultBlockState();
                default -> stone;
            };
            int ht = k >= 3 ? (r.nextInt(3) == 0 ? 3 : r.nextInt(2) == 0 ? 2 : 1) : 1;
            for (int a2 = x; a2 < Math.min(31, x + w); a2++) for (int c = z; c < Math.min(31, z + d); c++) for (int y = 2; y < 2 + ht; y++)
                h.setBlock(new BlockPos(a2, y, c), b);
        }
        Hurts hs = new Hurts();
        int n = 0;
        for (HerpSpecies s : TURTLES) for (int k = 0; k < 3; k++) {
            int x, z;
            do {
                x = 2 + r.nextInt(28);
                z = 2 + r.nextInt(28);
            } while (!h.getBlockState(new BlockPos(x, 2, z)).isAir() || !h.getBlockState(new BlockPos(x, 3, z)).isAir() || !h.getBlockState(new BlockPos(x, 1, z)).is(Blocks.GRASS_BLOCK));
            HerpEntity e = ModEntities.herp(s).create(h.getLevel(), net.minecraft.world.entity.EntitySpawnReason.MOB_SUMMONED);
            BlockPos p = h.absolutePos(new BlockPos(x, 2, z));
            e.snapTo(p.getX() + 0.5, p.getY(), p.getZ() + 0.5, r.nextFloat() * 360, 0);
            e.getRandom().setSeed(7400L + n++);
            e.setPersistenceRequired();
            h.getLevel().addFreshEntity(e);
            hs.add(e);
        }
        h.onEachTick(hs::tick);
        h.runAtTickTime(6000, () -> {
            LOGGER.info("[turtles] world: {}", hs.numbers());
            check(hs.hurts.isEmpty(), "unhurt: " + hs.numbers());
            check(hs.inWall == 0, "never in a wall: " + hs.numbers());
            h.succeed();
        });
    }

    /** Each turtle in its tank (the tortoise in a dry terrarium, the others in paludaria) for three minutes: no hurt at all. */
    @GameTest(template = EMPTY, batch = BATCH, timeoutTicks = 3800)
    public static void climbTurtlesInTheirTanksUnhurt(GameTestHelper h) {
        Hurts hs = new Hurts();
        int x = 2;
        for (HerpSpecies s : TURTLES) {
            var c = s == HerpSpecies.HERMANN ? TurtleGameTests.terrarium(h, x) : TurtleGameTests.paludarium(h, x, Blocks.SAND.defaultBlockState());
            HerpEntity e = TurtleGameTests.put(h, c, s, (x & 1) == 0);
            e.setLastFedForTest(h.getLevel().getGameTime());
            hs.add(e);
            x += 6;
        }
        h.onEachTick(hs::tick);
        h.runAtTickTime(3600, () -> {
            LOGGER.info("[turtles] tanks: {}", hs.numbers());
            check(hs.hurts.isEmpty(), "unhurt: " + hs.numbers());
            h.succeed();
        });
    }

    /**
     * Three of each turtle and one of every other animal of the world put into a pond three blocks deep (grass banks one block
     * above the water) for two minutes: nobody drowns (they sank to the bottom and drowned: the water turtles now breathe under
     * water, the others swim up).
     */
    @GameTest(template = EMPTY, batch = BATCH, timeoutTicks = 2600)
    public static void climbTurtlesInADeepPondDoNotDrown(GameTestHelper h) {
        for (int x = 0; x < 32; x++) for (int z = 0; z < 32; z++) {
            h.setBlock(new BlockPos(x, 1, z), Blocks.STONE.defaultBlockState());
            boolean pond = x >= 4 && x < 20 && z >= 4 && z < 20;
            for (int y = 2; y <= 4; y++) h.setBlock(new BlockPos(x, y, z), pond ? Blocks.WATER.defaultBlockState() : y < 4 ? Blocks.STONE.defaultBlockState() : Blocks.GRASS_BLOCK.defaultBlockState());
            if (x == 0 || x == 31 || z == 0 || z == 31) for (int y = 5; y <= 6; y++) h.setBlock(new BlockPos(x, y, z), Blocks.IRON_BARS.defaultBlockState());
        }
        Hurts hs = new Hurts();
        java.util.List<HerpSpecies> sp = new java.util.ArrayList<>();
        for (HerpSpecies s : TURTLES) for (int k = 0; k < 3; k++) sp.add(s);
        for (HerpSpecies s : HerpSpecies.ALL) if (!s.turtle()) sp.add(s);
        int n = 0;
        for (HerpSpecies s : sp) {
            HerpEntity e = ModEntities.herp(s).create(h.getLevel(), net.minecraft.world.entity.EntitySpawnReason.MOB_SUMMONED);
            BlockPos p = h.absolutePos(new BlockPos(6 + 3 * (n % 5), 2, 6 + 3 * (n / 5)));
            e.snapTo(p.getX() + 0.5, p.getY(), p.getZ() + 0.5, n * 40F, 0);
            e.getRandom().setSeed(7500L + n++);
            e.setPersistenceRequired();
            h.getLevel().addFreshEntity(e);
            hs.add(e);
        }
        h.onEachTick(hs::tick);
        h.runAtTickTime(2400, () -> {
            LOGGER.info("[turtles] deep pond: {}", hs.numbers());
            check(hs.hurts.isEmpty(), "nobody drowned: " + hs.numbers());
            h.succeed();
        });
    }
}
