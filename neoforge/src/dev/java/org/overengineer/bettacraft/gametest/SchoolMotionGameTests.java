package org.overengineer.bettacraft.gametest;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import org.overengineer.bettacraft.gametest.framework.GameTest;
import org.overengineer.bettacraft.gametest.framework.GameTestFailure;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import org.overengineer.bettacraft.gametest.framework.GameTestHolder;
import org.overengineer.bettacraft.gametest.framework.PrefixGameTestTemplate;
import org.overengineer.bettacraft.BettaCraft;
import org.overengineer.bettacraft.entity.betta.LifeStage;
import org.overengineer.bettacraft.entity.tankmate.TankmateEntity;
import org.overengineer.bettacraft.tank.TankBlockEntity;
import org.overengineer.bettacraft.tank.TankData;
import org.overengineer.bettacraft.tank.interior.InteriorManager;
import org.overengineer.bettacraft.tank.interior.InteriorObstacles;
import org.overengineer.bettacraft.tank.interior.InteriorRegion;
import org.overengineer.bettacraft.tankmates.TankmateBreeding;
import org.overengineer.bettacraft.tankmates.TankmateGenes;
import org.overengineer.bettacraft.tankmates.TankmateSpecies;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * A school of fish that is in the decoration (a plant grew round it, it followed its leader in there) swims out again. Before, every
 * way out of the decoration counted as blocked: the leader never picked a new spot, its school swam right onto its spot, and with no
 * pushing in tanks (M80.1) all of them sat on that one point for good (a user's ember tetras in a dense Vallisneria wall).
 */
@GameTestHolder(BettaCraft.MOD_ID)
@PrefixGameTestTemplate(false)
public final class SchoolMotionGameTests {
    private static final Logger LOGGER = LoggerFactory.getLogger("bettacraft/gametest");
    private static final String EMPTY = "empty_32x10x32";

    private SchoolMotionGameTests() {}

    /** The way out of the decoration an animal is in is free; a way into or through decoration is not. */
    @GameTest(template = EMPTY, batch = "bettacraft_school_motion", timeoutTicks = 200)
    public static void wayOutOfDecorationIsFree(GameTestHelper h) {
        TankBlockEntity c = BigTankGameTests.tank(h, 2, 2, 2, 2, 2, 4, 0F);
        TankData t = c.getTank();
        stone(h, c);
        var server = h.getLevel().getServer();
        Vec3 inside = at(t, 1.0, 0.75, 2.0), before = at(t, 1.0, 0.75, 0.5), behind = at(t, 1.0, 0.75, 3.5);
        h.assertTrue(blocked(h, t, inside), "the stone is an obstacle");
        h.assertFalse(blocked(h, t, before), "in front of the stone is free");
        h.assertTrue(InteriorObstacles.lineFree(server, t, inside, before), "out of the stone it is in: free");
        h.assertFalse(InteriorObstacles.lineFree(server, t, before, inside), "into the stone: blocked");
        h.assertFalse(InteriorObstacles.lineFree(server, t, before, behind), "through the stone: blocked");
        h.assertTrue(InteriorObstacles.lineFree(server, t, inside, at(t, 0.2, 0.75, 2.0)), "sideways out of the stone: free");
        h.succeed();
    }

    /** Ten ember tetras put into the middle of a block of decoration swim out and do not sit on one spot. */
    @GameTest(template = EMPTY, batch = "bettacraft_school_motion", timeoutTicks = 1100)
    public static void schoolSwimsOutOfDecoration(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        TankBlockEntity c = BigTankGameTests.tank(h, 2, 2, 2, 2, 2, 4, 0F);
        TankData t = c.getTank();
        stone(h, c);
        Vec3 start = at(t, 1.0, 0.75, 2.0);
        h.assertTrue(blocked(h, t, start), "the stone is an obstacle");
        List<TankmateEntity> fish = new ArrayList<>();
        Vec3 free = at(t, 1.0, 0.75, 0.5);
        for (int i = 0; i < 10; i++) {
            Vec3 p = free.add((i % 3 - 1) * 0.1, 0, (i / 3 - 1) * 0.05);
            TankmateEntity e = TankmateBreeding.spawn(level, c, TankmateSpecies.EMBER_TETRA, TankmateGenes.wild(TankmateSpecies.EMBER_TETRA), i % 2 == 0,
                    LifeStage.ADULT, 0, p);
            if (e == null) throw new GameTestFailure("ember tetra " + i + " not spawned");
            e.health().feed();
            fish.add(e);
        }
        // they know their tank first (their care), then the whole school is in the stone, as if it had followed its leader in
        // (held there for 6 seconds: every fish picks its next move in there, none swims on to a spot it picked outside)
        for (int k = 60; k <= 180; k += 2) h.runAfterDelay(k, () -> {
            for (int i = 0; i < fish.size(); i++) {
                TankmateEntity e = fish.get(i);
                h.assertTrue(e.isInTank(), "the ember tetras know their tank");
                Vec3 p = start.add((i % 3 - 1) * 0.02, 0, (i / 3 - 1) * 0.02);
                e.snapTo(p.x, p.y, p.z, e.getYRot(), 0);
                e.setDeltaMovement(Vec3.ZERO);
            }
        });
        h.runAfterDelay(900, () -> {
            int inStone = 0;
            double moved = 0;
            Vec3 mid = Vec3.ZERO;
            for (TankmateEntity e : fish) {
                if (blocked(h, t, e.position())) inStone++;
                moved += e.position().distanceTo(start);
                mid = mid.add(e.position());
            }
            mid = mid.scale(1.0 / fish.size());
            double spread = 0;
            for (TankmateEntity e : fish) spread += e.position().distanceTo(mid);
            spread /= fish.size();
            moved /= fish.size();
            LOGGER.info("[gametest] school motion: {} of {} still in the stone, mean distance from the start {}, spread {}", inStone, fish.size(),
                    String.format("%.3f", moved), String.format("%.3f", spread));
            // the leader of the school (the lowest id) is out: in the stone it never found a way out, and the others followed it in
            TankmateEntity lead = fish.stream().min(java.util.Comparator.comparingInt(TankmateEntity::getId)).orElseThrow();
            h.assertFalse(blocked(h, t, lead.position()), "the leader of the school is still in the decoration at " + lead.position());
            h.assertTrue(inStone <= 3, inStone + " of " + fish.size() + " ember tetras still in the decoration");
            h.assertTrue(moved > 0.5, "the school stayed where it was put (mean " + moved + " blocks)");
            h.assertTrue(spread > 0.05, "the school sits on one spot (spread " + spread + ")");
            h.succeed();
        });
    }

    /** A block of stone in the middle of a 2 x 2 x 4 tank: interior x 8..23, y 0..23, z 24..39 (a tank block wide and deep). */
    private static void stone(GameTestHelper h, TankBlockEntity c) {
        if (InteriorManager.interiorLevel(h.getLevel().getServer()) == null) throw new GameTestFailure("no interior dimension");
        InteriorRegion r = InteriorManager.ensureRegion(h.getLevel(), c);
        ServerLevel in = InteriorManager.interiorLevel(h.getLevel().getServer());
        for (int x = 8; x <= 23; x++) for (int y = 0; y <= 23; y++) for (int z = 24; z <= 39; z++) {
            in.setBlock(r.toWorld(x, y, z), Blocks.STONE.defaultBlockState(), 3);
        }
    }

    private static Vec3 at(TankData t, double x, double y, double z) {
        BlockPos m = t.min();
        return new Vec3(m.getX() + x, m.getY() + y, m.getZ() + z);
    }

    private static boolean blocked(GameTestHelper h, TankData t, Vec3 p) {
        boolean b = false;
        for (int i = 0; i < 4 && !b; i++) b = InteriorObstacles.blocked(h.getLevel().getServer(), t, p); // the first calls may load chunks
        return b;
    }
}
