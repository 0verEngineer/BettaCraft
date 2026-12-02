package org.overengineer.bettacraft.gametest;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import org.overengineer.bettacraft.gametest.framework.GameTest;
import org.overengineer.bettacraft.gametest.framework.GameTestFailure;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.overengineer.bettacraft.gametest.framework.GameTestHolder;
import org.overengineer.bettacraft.gametest.framework.PrefixGameTestTemplate;
import org.overengineer.bettacraft.BettaCraft;
import org.overengineer.bettacraft.critters.TankTerrain;
import org.overengineer.bettacraft.tank.TankBlockEntity;
import org.overengineer.bettacraft.tank.TankData;
import org.overengineer.bettacraft.tank.TankInhabitants;
import org.overengineer.bettacraft.tank.TankInteractions;
import org.overengineer.bettacraft.tank.interior.InteriorGround;
import org.overengineer.bettacraft.tank.interior.InteriorManager;
import org.overengineer.bettacraft.tank.interior.InteriorRegion;
import org.overengineer.bettacraft.tank.interior.Substrate;
import org.overengineer.bettacraft.terrarium.Climate;
import org.overengineer.bettacraft.terrarium.HerpEntity;
import org.overengineer.bettacraft.terrarium.HerpSpecies;
import org.overengineer.bettacraft.terrarium.TankClimate;
import org.overengineer.bettacraft.terrarium.TerrariumMode;
import org.overengineer.bettacraft.terrarium.TerrariumNeeds;

/**
 * M74 point 1: the animals of the terrariums and paludariums never end up inside the substrate. After a start the interior's
 * ground was not known for a while (the miniature is rebuilt in the background when its snapshot was dropped); the walker took
 * the floor of the tank for the ground then, the animals walked down into the land and stayed there (2 of 3 turtles of the
 * showcase's slider paludarium). The ground counts as not known here by the test hook {@link InteriorGround#unknownForTest}
 * (the same state as such a start), the animals are saved and loaded again as with a chunk.
 */
@GameTestHolder(BettaCraft.MOD_ID)
@PrefixGameTestTemplate(false)
public final class SubstrateGameTests {
    private static final String EMPTY = "empty_32x10x32";
    /** Ticks the ground stays unknown after the reload (the background rebuild took about 30 s in the user's world). */
    private static final int UNKNOWN_TICKS = 120;

    private SubstrateGameTests() {}

    private static ServerLevel interiorLevel(GameTestHelper h) {
        ServerLevel in = InteriorManager.interiorLevel(h.getLevel().getServer());
        if (in == null) throw new GameTestFailure("no interior dimension");
        return in;
    }

    /** A 3x3x3 tank with a sand floor and land of dirt with {@code surface} on top over the interior columns x0..47, {@code top} high. */
    private static TankBlockEntity tank(GameTestHelper h, int x, int z, int x0, int top, BlockState surface, long water, TerrariumMode want) {
        TankBlockEntity c = CritterGameTests.tank(h, x, 2, z, 3, 3, 3, 0);
        InteriorRegion r = InteriorManager.ensureRegion(h.getLevel(), c);
        ServerLevel in = interiorLevel(h);
        for (int lx = 0; lx < r.sizeX(); lx++) for (int lz = 0; lz < r.sizeZ(); lz++) {
            Substrate.set(in, new BlockPos(r.originX() + lx, InteriorRegion.FLOOR_Y, r.originZ() + lz), Blocks.SAND.defaultBlockState(), false);
        }
        for (int lx = x0; lx < r.sizeX(); lx++) for (int lz = 0; lz < r.sizeZ(); lz++) for (int ly = 0; ly < top; ly++) {
            in.setBlock(r.toWorld(lx, ly, lz), ly == top - 1 ? surface : Blocks.DIRT.defaultBlockState(), 3);
        }
        if (water > 0) TankInteractions.changeWater(h.getLevel(), c, water);
        TankClimate.step(h.getLevel(), c, 0.01);
        TankData t = c.getTank();
        if (t.terrariumMode() != want) throw new GameTestFailure("no " + want + ": " + t.terrariumMode() + " land " + t.landShare());
        t.setClimate(new Climate.State(25, 25, 37, 60, 5, 0));
        t.setWaterTemp(25F);
        return c;
    }

    private static TankBlockEntity paludarium(GameTestHelper h, int x, int z) {
        return tank(h, x, z, 24, 24, Blocks.GRASS_BLOCK.defaultBlockState(), 9000, TerrariumMode.PALUDARIUM);
    }

    private static TankBlockEntity terrarium(GameTestHelper h, int x, int z) {
        return tank(h, x, z, 0, 12, Blocks.SAND.defaultBlockState(), 0, TerrariumMode.TERRARIUM);
    }

    /** Deepest an animal may be in the land without being buried: a step up it is just taking (the walker rises 0.08 a tick). */
    static final double STEP = 0.32;

    /**
     * How deep the animal's feet lie inside solid interior blocks (tank blocks from the feet up to the top of the solid stack
     * they are in, 0 in free space), read from the interior blocks themselves, not through the walker's terrain.
     */
    static double depth(GameTestHelper h, TankData t, Entity e) {
        InteriorRegion r = org.overengineer.bettacraft.tank.interior.InteriorRegions.get(h.getLevel().getServer()).get(t.regionId());
        if (r == null) return 0;
        ServerLevel in = interiorLevel(h);
        double m = TankTerrain.MARGIN;
        double fx = (t.sizeX() - 2 * m) / r.sizeX(), fy = (t.sizeY() - 2 * m) / r.sizeY(), fz = (t.sizeZ() - 2 * m) / r.sizeZ();
        double y16 = (e.getY() + 0.005 - t.min().getY() - m) / fy; // a hair above the feet, in interior blocks
        int lx = Math.max(0, Math.min(r.sizeX() - 1, (int) Math.floor((e.getX() - t.min().getX() - m) / fx)));
        int lz = Math.max(0, Math.min(r.sizeZ() - 1, (int) Math.floor((e.getZ() - t.min().getZ() - m) / fz)));
        int ly = (int) Math.floor(y16);
        if (ly < 0) return -y16 * fy + 1;
        double top = -1;
        for (int y = ly; y < r.sizeY(); y++) {
            BlockPos p = r.toWorld(lx, y, lz);
            VoxelShape shape = in.getBlockState(p).getCollisionShape(in, p);
            if (shape.isEmpty()) break;
            double t16 = y + shape.max(Direction.Axis.Y);
            if (y == ly && t16 <= y16) break; // below the feet (a slab under it)
            top = t16;
            if (shape.max(Direction.Axis.Y) < 1) break;
        }
        return top < 0 ? 0 : (top - y16) * fy;
    }

    static String where(GameTestHelper h, TankData t, Entity e) {
        return String.format(java.util.Locale.ROOT, "%s at %.3f/%.3f/%.3f, %.3f deep in the land", e.getType().getDescriptionId(), e.getX(), e.getY(), e.getZ(), depth(h, t, e));
    }

    /** Saves the animal and loads it again (as a chunk unloaded and loaded); returns the loaded one. */
    static Entity reload(GameTestHelper h, Entity e) {
        ServerLevel level = h.getLevel();
        EntityType<?> type = e.getType();
        CompoundTag tag = org.overengineer.bettacraft.util.NbtCompat.saveEntityWithoutId(e);
        e.remove(Entity.RemovalReason.UNLOADED_TO_CHUNK);
        Entity again = type.create(level, net.minecraft.world.entity.EntitySpawnReason.LOAD);
        h.assertTrue(again != null, "the animal comes back from its data");
        again.load(org.overengineer.bettacraft.util.NbtCompat.input(level.registryAccess(), tag));
        h.assertTrue(level.addFreshEntity(again), "the animal is added again");
        return again;
    }

    private static List<HerpEntity> herps(GameTestHelper h, TankData t) {
        List<HerpEntity> out = new ArrayList<>();
        for (Entity e : TankInhabitants.liveInhabitants(h.getLevel(), t)) if (e instanceof HerpEntity he) out.add(he);
        return out;
    }

    /**
     * The user's tank: a paludarium with 3 red-eared sliders, two on the land and one in the water. Saved and loaded while the
     * interior's ground is not known yet: they keep their height (nobody walks down to the floor), and when it is known all
     * three stand or swim in free space, alive and visible.
     */
    @GameTest(template = EMPTY, timeoutTicks = 600)
    public static void slidersStayOutOfTheSubstrateOverAReload(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        TankBlockEntity c = paludarium(h, 2, 2);
        TankData t = c.getTank();
        List<HerpEntity> put = new ArrayList<>();
        for (int i = 0; i < 3; i++) put.add(TurtleGameTests.put(h, c, HerpSpecies.SLIDER, i != 1));
        TankTerrain ter = new TankTerrain(t, level.getServer(), org.overengineer.bettacraft.tank.interior.InteriorRegions.get(level.getServer()).get(t.regionId()), true);
        double[][] spots = {{2.3, 0.8}, {2.6, 2.1}, {0.8, 1.5}}; // land, land, water
        for (int i = 0; i < 3; i++) {
            double x = t.min().getX() + spots[i][0], z = t.min().getZ() + spots[i][1];
            put.get(i).snapTo(x, ter.ground(x, z) + 0.001, z, 0F, 0F);
        }
        List<Entity> back = new ArrayList<>();
        double[] lowest = new double[3], at = new double[3];
        h.onEachTick(() -> {
            for (int i = 0; i < back.size(); i++) lowest[i] = Math.min(lowest[i], back.get(i).getY());
        });
        h.runAfterDelay(40, () -> {
            List<HerpEntity> now = herps(h, t);
            h.assertTrue(now.size() == 3, "3 sliders before the reload: " + now.size());
            for (HerpEntity e : now) h.assertTrue(depth(h, t, e) <= STEP, "a slider in free space before the reload: " + where(h, t, e));
            InteriorGround.unknownForTest(level.getServer(), t.regionId(), UNKNOWN_TICKS);
            InteriorGround.forget(t.regionId());
            for (int i = 0; i < 3; i++) {
                Entity e = reload(h, now.get(i));
                at[i] = lowest[i] = e.getY();
                back.add(e);
            }
        });
        h.runAfterDelay(40 + UNKNOWN_TICKS - 10, () -> {
            for (int i = 0; i < 3; i++) {
                h.assertTrue(lowest[i] > at[i] - 0.01, "slider " + i + " did not go down while the ground was not known: "
                        + String.format(java.util.Locale.ROOT, "%.3f -> %.3f", at[i], lowest[i]));
            }
        });
        h.runAfterDelay(40 + UNKNOWN_TICKS + 120, () -> {
            List<HerpEntity> after = herps(h, t);
            h.assertTrue(after.size() == 3, "3 sliders after the reload: " + after.size());
            for (HerpEntity e : after) {
                h.assertTrue(e.isAlive() && !e.isInvisible(), "a slider alive and visible");
                h.assertTrue(depth(h, t, e) <= STEP, "a slider in free space after the reload: " + where(h, t, e));
            }
            h.succeed();
        });
    }

    /**
     * Worlds saved before M74: every terrarium and paludarium animal of the mod put inside the land (on the tank's floor under
     * the substrate) and loaded again climbs out onto the ground within a second, alive and visible.
     */
    @GameTest(template = EMPTY, timeoutTicks = 400)
    public static void animalsInsideTheSubstrateComeOutOfIt(GameTestHelper h) {
        List<HerpEntity> animals = new ArrayList<>();
        List<TankData> tanks = new ArrayList<>();
        int i = 0;
        for (HerpSpecies s : HerpSpecies.ALL) {
            int x = 1 + (i % 5) * 6, z = 2 + (i / 5) * 7;
            i++;
            boolean palu = s.needs().habitat() == TerrariumNeeds.Habitat.PALUDARIUM;
            TankBlockEntity c = palu ? paludarium(h, x, z) : terrarium(h, x, z);
            TankData t = c.getTank();
            HerpEntity e = TurtleGameTests.put(h, c, s, true);
            // on the floor of the tank under the land (x of the land half in a paludarium)
            e.snapTo(t.min().getX() + (palu ? 2.3 : 1.5), t.min().getY() + TankTerrain.MARGIN, t.min().getZ() + 1.5, 0F, 0F);
            animals.add(e);
            tanks.add(t);
        }
        List<Entity> back = new ArrayList<>();
        // one tick after they were put in: their saved motion still holds the fall of their first tick (before the tank was found)
        h.runAfterDelay(1, () -> {
            for (int k = 0; k < animals.size(); k++) {
                h.assertTrue(depth(h, tanks.get(k), animals.get(k)) > 0.5, HerpSpecies.ALL.get(k).id() + " starts inside the land: " + where(h, tanks.get(k), animals.get(k)));
                back.add(reload(h, animals.get(k)));
            }
        });
        h.runAfterDelay(41, () -> {
            StringBuilder bad = new StringBuilder();
            for (int k = 0; k < back.size(); k++) {
                Entity e = back.get(k);
                if (!e.isAlive() || e.isInvisible() || depth(h, tanks.get(k), e) > STEP) bad.append(' ').append(HerpSpecies.ALL.get(k).id()).append(": ").append(e.isAlive() ? where(h, tanks.get(k), e) : "gone");
            }
            h.assertTrue(back.size() == HerpSpecies.ALL.size() && bad.isEmpty(), "every animal out of the substrate:" + bad);
            h.succeed();
        });
    }
}
