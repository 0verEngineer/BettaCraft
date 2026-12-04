package org.overengineer.bettacraft.gametest;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.function.Consumer;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import org.overengineer.bettacraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestAssertException;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.animal.frog.Frog;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.phys.AABB;
import org.overengineer.bettacraft.gametest.framework.GameTestHolder;
import org.overengineer.bettacraft.gametest.framework.PrefixGameTestTemplate;
import org.overengineer.bettacraft.BettaCraft;
import org.overengineer.bettacraft.decor.DecorItem;
import org.overengineer.bettacraft.decor.DecorType;
import org.overengineer.bettacraft.entity.betta.LifeStage;
import org.overengineer.bettacraft.equipment.TankLightBlock;
import org.overengineer.bettacraft.gametest.framework.DevTime;
import org.overengineer.bettacraft.plants.Mangroves;
import org.overengineer.bettacraft.registry.ModBlocks;
import org.overengineer.bettacraft.registry.ModEntities;
import org.overengineer.bettacraft.tank.TankBlockEntity;
import org.overengineer.bettacraft.tank.TankData;
import org.overengineer.bettacraft.tank.TankInhabitants;
import org.overengineer.bettacraft.tank.interior.InteriorManager;
import org.overengineer.bettacraft.tank.interior.InteriorRegion;
import org.overengineer.bettacraft.tank.interior.Substrate;
import org.overengineer.bettacraft.tankmates.TankmateSpecies;
import org.overengineer.bettacraft.terrarium.Climate;
import org.overengineer.bettacraft.terrarium.HerpEntity;
import org.overengineer.bettacraft.terrarium.HerpSpecies;
import org.overengineer.bettacraft.terrarium.LandWalker;
import org.overengineer.bettacraft.terrarium.TankClimate;
import org.overengineer.bettacraft.terrarium.TerrariumAnimalEntity;
import org.overengineer.bettacraft.terrarium.TerrariumBoxItem;
import org.overengineer.bettacraft.terrarium.TerrariumNeeds;

/**
 * M75 part 5: the "escaped" mudskipper of the media pictures of the mangrove paludarium ({@code DevClientMediaM58}). The land
 * animals of a tank with an open top and a slope of land up to two blocks at one glass stay in their tank through a whole day:
 * every tick each is still its tank's animal and inside the tank's box. The mudskipper of the pictures was one of the three in
 * the tank, clinging high up the east glass over the beach (it climbs the glass like the crested gecko): from the front of the
 * scene it stands before the wall behind the tank, over the beach and above the tank's frameless top edge.
 */
@GameTestHolder(BettaCraft.MOD_ID)
@PrefixGameTestTemplate(false)
public final class MudskipperEscapeGameTests {
    private static final String EMPTY = "empty_32x10x32";
    private static final org.slf4j.Logger LOGGER = org.slf4j.LoggerFactory.getLogger("bettacraft/gametest");
    private static final int TICKS = 6000;

    private MudskipperEscapeGameTests() {}

    /**
     * The tank of the media scene at (x, 2, z) of the test: 5 x 3 x 3 with an open top (lights on the back row), a slope of mud
     * rising to two blocks at the east glass, stilt roots. {@code mangrove}: brackish (12 ppt) with a grown mangrove and three
     * archerfish (the scene), else fresh water; {@code waterShare} 0: a dry terrarium with a hill rising to two blocks instead.
     */
    static TankBlockEntity slopeTank(GameTestHelper h, int x, int z, boolean mangrove, int waterShare) {
        ServerLevel level = h.getLevel();
        TankBlockEntity c = SeahorseGameTests.tank(h, x, 2, z, 5, 3, 3, waterShare > 0 ? 5 * 3 * 3 * 1000L : 0, mangrove ? 12F : 0F, 27F);
        TankData t = c.getTank();
        t.setFront(Direction.NORTH);
        if (waterShare > 0) t.setWaterMb(5 * 3 * 3 * 1000L * waterShare / 100);
        ServerLevel in = InteriorManager.interiorLevel(level.getServer());
        if (in == null) throw new org.overengineer.bettacraft.gametest.framework.GameTestFailure("no interior dimension");
        InteriorRegion ir = InteriorManager.ensureRegion(level, c);
        for (int lx = 0; lx < ir.sizeX(); lx++) for (int lz = 0; lz < ir.sizeZ(); lz++) {
            Substrate.set(in, new BlockPos(ir.originX() + lx, InteriorRegion.FLOOR_Y, ir.originZ() + lz), Blocks.MUD.defaultBlockState(), false);
        }
        for (int lx = waterShare > 0 ? 46 : 0; lx < ir.sizeX(); lx++) for (int lz = 0; lz < ir.sizeZ(); lz++) {
            int wave = (int) Math.round(1.5 * Math.sin(lz * 0.35));
            int top = waterShare > 0 ? 14 + (lx - 46) / 2 + wave : 4 + lx * 26 / ir.sizeX() + wave;
            for (int y = 0; y < top; y++) in.setBlock(ir.toWorld(lx, y, lz), y >= top - 2 ? Blocks.MUD.defaultBlockState() : Blocks.PACKED_MUD.defaultBlockState(), 2);
        }
        if (waterShare > 0) DecorItem.place(in, DecorType.MANGROVE_STILT_ROOTS, ir.toWorld(40, 0, 30), Rotation.NONE, null);
        for (int i = 0; i < 5; i++) {
            h.setBlock(new BlockPos(x + i, 5, z + 2), ModBlocks.TANK_LIGHT.get().defaultBlockState().setValue(TankLightBlock.AXIS, Direction.Axis.X)
                    .setValue(TankLightBlock.NEG, i > 0).setValue(TankLightBlock.POS, i < 4).setValue(TankLightBlock.LIT, true)
                    .setValue(TankLightBlock.COLOR, DyeColor.WHITE));
        }
        TankClimate.step(level, c, 0.01);
        t.setClimate(new Climate.State(28, 28, 28, waterShare > 0 ? 90 : 60, 0, 0));
        if (mangrove) {
            String err = Mangroves.plant(level, c, 24, 22);
            if (err != null) throw new org.overengineer.bettacraft.gametest.framework.GameTestFailure("mangrove not planted: " + err);
            Mangroves.grow(level, c, ir, in, t.mangroves().getFirst(), Mangroves.STAGES);
            TankClimate.step(level, c, 0.01);
            for (int i = 0; i < 3; i++) SeahorseGameTests.add(h, c, TankmateSpecies.ARCHERFISH, i == 1, LifeStage.ADULT);
        }
        c.markTankChanged();
        return c;
    }

    /** One of our land animals into the tank by its box (as a player puts it in); null when the tank refuses it. */
    @Nullable
    static Entity herp(GameTestHelper h, TankBlockEntity c, HerpSpecies s, boolean female, long seed) {
        HerpEntity e = ModEntities.herp(s).create(h.getLevel(), net.minecraft.world.entity.EntitySpawnReason.MOB_SUMMONED);
        if (e == null) throw new org.overengineer.bettacraft.gametest.framework.GameTestFailure("no " + s.id());
        e.setFemale(female);
        ItemStack box = e.getBucketItemStack();
        e.saveToBucketTag(box);
        e.discard();
        return insert(h, c, box, ModEntities.herp(s), seed);
    }

    @Nullable
    private static Entity insert(GameTestHelper h, TankBlockEntity c, ItemStack box, EntityType<?> type, long seed) {
        List<Entity> before = TankInhabitants.liveInhabitants(h.getLevel(), c.getTank());
        var err = TankInhabitants.insert(h.getLevel(), c, box, type, null, 0L);
        if (err != null) {
            LOGGER.info("[m75 escape] {} refused: {}", type.toShortString(), err.getString());
            return null;
        }
        for (Entity x : TankInhabitants.liveInhabitants(h.getLevel(), c.getTank())) {
            if (!before.contains(x) && x instanceof Mob m) {
                m.getRandom().setSeed(seed);
                return m;
            }
        }
        throw new org.overengineer.bettacraft.gametest.framework.GameTestFailure("no " + type.toShortString() + " in the tank");
    }

    private static String f(double d) {
        return String.format(Locale.ROOT, "%.3f", d);
    }

    private static String state(Entity m, TankData t) {
        String w = m instanceof TerrariumAnimalEntity a ? a.walker().activity() + " " + a.walker().pose() + " inTank " + a.inTank() : "";
        return "(" + f(m.getX() - t.min().getX()) + ", " + f(m.getY() - t.min().getY()) + ", " + f(m.getZ() - t.min().getZ()) + ") ref "
                + TankInhabitants.hasTankRef(m) + " " + w + " v " + m.getDeltaMovement();
    }

    /**
     * Watches the animals for {@link #TICKS} ticks through a whole day: every tick each must still be its tank's animal and inside
     * the tank's box, else the test fails with the last positions of the first that left; then {@code report} and success.
     */
    private static void watch(GameTestHelper h, List<Entity> all, Map<Entity, TankData> home, Runnable perTick, Runnable report) {
        ServerLevel level = h.getLevel();
        long time = level.getOverworldClockTime();
        Map<Entity, ArrayDeque<String>> hist = new HashMap<>();
        List<String> out = new ArrayList<>();
        Set<Entity> gone = new HashSet<>();
        int[] tick = {0};
        h.onEachTick(() -> {
            tick[0]++;
            // a whole day in the run: the animals keep their hours (rests and hides at night, the climbs by day)
            if (tick[0] % 20 == 0) DevTime.set(level, (6000L + tick[0] * 24000L / TICKS) % 24000L);
            for (Entity m : all) {
                if (gone.contains(m)) continue;
                TankData t = home.get(m);
                ArrayDeque<String> q = hist.computeIfAbsent(m, k -> new ArrayDeque<>());
                q.addLast(tick[0] + ": " + state(m, t));
                if (q.size() > 12) q.removeFirst();
                AABB box = TankInhabitants.tankBox(t).inflate(1e-3);
                if (!m.isAlive() || !TankInhabitants.hasTankRef(m) || !box.contains(m.position())) {
                    gone.add(m);
                    String s = m.getType().toShortString() + " " + all.indexOf(m) + " left its tank at tick " + tick[0] + ":\n  " + String.join("\n  ", q);
                    out.add(s);
                    LOGGER.warn("[m75 escape] {}", s);
                }
            }
            perTick.run();
            if (tick[0] == TICKS) {
                DevTime.set(level, time);
                // (the whole way of each one is in the log; the message stays short enough for the test's lectern)
                if (!out.isEmpty()) throw new org.overengineer.bettacraft.gametest.framework.GameTestFailure(out.size() + " of " + all.size() + " animals left their tank; first: "
                        + out.getFirst().lines().limit(4).reduce((a, b) -> a + " | " + b.strip()).orElse(""));
                report.run();
                h.succeed();
            }
        });
    }

    /**
     * The mangrove paludarium of the media scene, six times with three mudskippers each, five minutes through a whole day: no
     * mudskipper leaves its tank. They climb high up the glass (to just under the open top), also the east glass over the beach,
     * where the picture showed the "escaped" one.
     */
    @GameTest(template = EMPTY, batch = "bettacraft_m75_escape", timeoutTicks = TICKS + 600)
    public static void mudskippersStayInTheMangrovePaludarium(GameTestHelper h) {
        List<Entity> all = new ArrayList<>();
        Map<Entity, TankData> home = new HashMap<>();
        long seed = 7500L;
        for (int ix = 0; ix < 3; ix++) for (int iz = 0; iz < 2; iz++) {
            TankBlockEntity c = slopeTank(h, 1 + ix * 10, 2 + iz * 14, true, 45);
            for (int i = 0; i < 3; i++) {
                Entity m = herp(h, c, HerpSpecies.MUDSKIPPER, i % 2 == 0, seed++);
                if (m == null) throw new org.overengineer.bettacraft.gametest.framework.GameTestFailure("the paludarium refused a mudskipper");
                all.add(m);
                home.put(m, c.getTank());
            }
        }
        int[] high = {0}, highEast = {0};
        double[] top = {0};
        watch(h, all, home, () -> {
            for (Entity e : all) {
                HerpEntity m = (HerpEntity) e;
                double y = m.getY() - home.get(m).min().getY();
                top[0] = Math.max(top[0], y);
                if (m.walker().onWall() && y > 2.3) {
                    high[0]++;
                    if (m.walker().pose() == LandWalker.Pose.WALL_E) highEast[0]++;
                }
            }
        }, () -> {
            LOGGER.info("[m75 escape] mudskippers: {} of {} animal ticks high (> 2.3 blocks) on the glass, {} on the east glass over the beach, highest {} of 3",
                    high[0], all.size() * TICKS, highEast[0], f(top[0]));
            if (high[0] == 0) throw new org.overengineer.bettacraft.gametest.framework.GameTestFailure("no mudskipper climbed high up the glass");
            if (top[0] >= 3.0) throw new org.overengineer.bettacraft.gametest.framework.GameTestFailure("over the top: " + f(top[0]));
        });
    }

    /**
     * The other land animals in the same tank (a paludarium with the beach for the water species and the vanilla frog, a dry
     * terrarium with a hill rising to two blocks for the others): three of each, five minutes through a whole day, none leaves
     * its tank.
     */
    @GameTest(template = EMPTY, batch = "bettacraft_m75_escape", timeoutTicks = TICKS + 600)
    public static void landAnimalsStayInTanksWithASlope(GameTestHelper h) {
        List<Entity> all = new ArrayList<>();
        Map<Entity, TankData> home = new HashMap<>();
        List<String> refused = new ArrayList<>();
        long seed = 7600L;
        int k = 0;
        for (HerpSpecies s : HerpSpecies.ALL) {
            if (s == HerpSpecies.MUDSKIPPER) continue;
            boolean wet = s.needs().habitat() != TerrariumNeeds.Habitat.DRY;
            TankBlockEntity c = slopeTank(h, 1 + (k % 3) * 10, 1 + (k / 3) * 8, false, wet ? 45 : 0);
            k++;
            for (int i = 0; i < 3; i++) {
                Entity m = herp(h, c, s, i % 2 == 0, seed++);
                if (m == null) {
                    refused.add(s.id());
                    continue;
                }
                all.add(m);
                home.put(m, c.getTank());
            }
        }
        TankBlockEntity swamp = slopeTank(h, 1 + (k % 3) * 10, 1 + (k / 3) * 8, false, 45);
        for (int i = 0; i < 3; i++) {
            Frog f = net.minecraft.world.entity.EntityTypes.FROG.create(h.getLevel(), net.minecraft.world.entity.EntitySpawnReason.MOB_SUMMONED);
            if (f == null) throw new org.overengineer.bettacraft.gametest.framework.GameTestFailure("no frog");
            ItemStack box = TerrariumBoxItem.fillWith(f);
            f.discard();
            Entity m = insert(h, swamp, box, net.minecraft.world.entity.EntityTypes.FROG, seed++);
            if (m == null) {
                refused.add("minecraft:frog");
                continue;
            }
            all.add(m);
            home.put(m, swamp.getTank());
        }
        LOGGER.info("[m75 escape] {} land animals in {} tanks, refused: {}", all.size(), k + 1, refused);
        if (all.size() < 24) throw new org.overengineer.bettacraft.gametest.framework.GameTestFailure("too few animals went in: " + all.size() + ", refused " + refused);
        watch(h, all, home, () -> {}, () -> LOGGER.info("[m75 escape] all {} land animals stayed in their tanks", all.size()));
    }

    /**
     * Found with the test above: the walker holds a land animal of another mod or of vanilla in its tank (no vanilla movement),
     * but a frog in the tank's water moved by its own {@code Frog#travel} (which does not call the held {@code LivingEntity#travel}
     * there) with the motion the other frogs pushed into it, and drifted out through the glass (2 of 3 frogs in a five-minute run).
     * Here every frog of the tank gets a push towards the front glass every tick for three seconds: none moves by it.
     */
    @GameTest(template = EMPTY, batch = "bettacraft_m75_escape", timeoutTicks = 400)
    public static void pushedFrogStaysInItsTank(GameTestHelper h) {
        TankBlockEntity c = slopeTank(h, 2, 2, false, 45);
        List<Entity> frogs = new ArrayList<>();
        Map<Entity, TankData> home = new HashMap<>();
        for (int i = 0; i < 3; i++) {
            Frog f = net.minecraft.world.entity.EntityTypes.FROG.create(h.getLevel(), net.minecraft.world.entity.EntitySpawnReason.MOB_SUMMONED);
            if (f == null) throw new org.overengineer.bettacraft.gametest.framework.GameTestFailure("no frog");
            ItemStack box = TerrariumBoxItem.fillWith(f);
            f.discard();
            Entity m = insert(h, c, box, net.minecraft.world.entity.EntityTypes.FROG, 7700L + i);
            if (m == null) throw new org.overengineer.bettacraft.gametest.framework.GameTestFailure("the paludarium refused a frog");
            frogs.add(m);
            home.put(m, c.getTank());
        }
        AABB box = TankInhabitants.tankBox(c.getTank()).inflate(1e-3);
        int[] tick = {0};
        h.onEachTick(() -> {
            tick[0]++;
            if (tick[0] < 40) return; // the walker holds them from the first resolve on
            for (Entity m : frogs) {
                // its hitbox into the front glass, as the frog of the run above stood in the east glass when it drifted out (the
                // collision of the glass does not hold a box that is already in it)
                if (tick[0] == 40) m.setPos(m.getX(), m.getY(), home.get(m).min().getZ() + 0.2);
                if (tick[0] < 100) m.setDeltaMovement(0, 0, -0.08); // a push towards the front glass (z min)
                if (!m.isAlive() || !TankInhabitants.hasTankRef(m) || !box.contains(m.position())) {
                    throw new org.overengineer.bettacraft.gametest.framework.GameTestFailure("a pushed frog left its tank at tick " + tick[0] + ": " + state(m, home.get(m)) + " in water " + m.isInWater());
                }
            }
            if (tick[0] == 120) h.succeed();
        });
    }
}
