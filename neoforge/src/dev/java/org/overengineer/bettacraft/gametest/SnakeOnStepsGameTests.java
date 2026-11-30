package org.overengineer.bettacraft.gametest;

import java.util.Locale;
import net.minecraft.core.BlockPos;
import org.overengineer.bettacraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestAssertException;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import org.overengineer.bettacraft.gametest.framework.GameTestHolder;
import org.overengineer.bettacraft.gametest.framework.PrefixGameTestTemplate;
import org.overengineer.bettacraft.BettaCraft;
import org.overengineer.bettacraft.client.render.SnakeProfile;
import org.overengineer.bettacraft.config.Feature;
import org.overengineer.bettacraft.config.Features;

/**
 * M72 point 6: the corn snake lays its body over a step ({@link SnakeProfile}, switch {@code visuals.snakeOnSteps}). The ground
 * line is built from real blocks of the test world (the same lookup the client uses in the world): halfway up a one-block step
 * the head lies flat on top, the middle hangs straight down the face, the tail lies on the floor; on flat ground nothing bends;
 * down a step the other way round; with the switch off the plain pose is drawn.
 */
@GameTestHolder(BettaCraft.MOD_ID)
@PrefixGameTestTemplate(false)
public final class SnakeOnStepsGameTests {
    private static final String EMPTY = "empty_32x10x32";
    /** The model of the corn snake: 0.88 blocks per 16 px; the head pivot and the tail tip segment (model z). */
    private static final float BPP = 0.88F / 16F, HEAD = -13.8F, TAIL = 20.4F, MID = 0F;

    private SnakeOnStepsGameTests() {}

    /** Grass floor (top at y 2), a stone step one block high from z 8 on. */
    private static void step(GameTestHelper h) {
        for (int x = 0; x < 8; x++) for (int z = 0; z < 16; z++) {
            h.setBlock(new BlockPos(x, 1, z), Blocks.GRASS_BLOCK.defaultBlockState());
            h.setBlock(new BlockPos(x, 2, z), z >= 8 ? Blocks.STONE.defaultBlockState() : Blocks.AIR.defaultBlockState());
            h.setBlock(new BlockPos(x, 3, z), Blocks.AIR.defaultBlockState());
        }
    }

    /** A part's place in blocks relative to the snake (forward, up) and its pitch in degrees. */
    private static double[] part(SnakeProfile p, float z, float h) {
        float[] out = new float[3];
        p.map(z, h, 1.9F, 1.9F, out);
        return new double[] {-out[0] * BPP, -out[1] * BPP, Math.toDegrees(out[2])};
    }

    private static String f(double[] v) {
        return String.format(Locale.ROOT, "forward %.2f up %.2f pitch %.0f", v[0], v[1], v[2]);
    }

    private static SnakeProfile build(GameTestHelper h, Vec3 at, float yaw) {
        Vec3 a = h.absoluteVec(at);
        SnakeProfile p = new SnakeProfile();
        boolean ok = p.build((x, y, z) -> SnakeProfile.worldFloorAt(h.getLevel(), x, y, z), a.x, a.y, a.z, yaw, BPP, 19.5F, 22.5F);
        if (!ok) throw new org.overengineer.bettacraft.gametest.framework.GameTestFailure("no ground line at " + at);
        return p;
    }

    @GameTest(template = EMPTY, batch = "bettacraft_m72_snake")
    public static void snakeLiesOverAStep(GameTestHelper h) {
        step(h);
        // flat ground away from the step: nothing bends
        SnakeProfile flat = build(h, new Vec3(4.5, 2.0, 3.0), 180F);
        if (flat.bent()) throw new org.overengineer.bettacraft.gametest.framework.GameTestFailure("bent on flat ground");
        // halfway up the face (facing south, +z; the face at z 8, the snake 0.25 off it)
        SnakeProfile up = build(h, new Vec3(4.5, 2.5, 7.75), 0F);
        if (!up.bent() || up.weight() < 0.99F) throw new org.overengineer.bettacraft.gametest.framework.GameTestFailure("not laid on the step: weight " + up.weight());
        double[] head = part(up, HEAD, 0.9F), mid = part(up, MID, 1.0F), tail = part(up, TAIL, 0.4F);
        h.assertTrue(Math.abs(head[1] - 0.5) < 0.1 && Math.abs(head[2]) < 15, "the head flat on top: " + f(head));
        h.assertTrue(Math.abs(mid[2] + 90) < 20 && Math.abs(mid[0] - 0.25) < 0.1, "the middle down the face: " + f(mid));
        h.assertTrue(Math.abs(tail[1] + 0.5) < 0.1 && Math.abs(tail[2]) < 15, "the tail on the floor: " + f(tail));
        // down the step: on top, facing north to the edge, the head over it hangs down to the floor
        SnakeProfile down = build(h, new Vec3(4.5, 3.0, 8.3), 180F);
        double[] dHead = part(down, HEAD, 0.9F), dTail = part(down, TAIL, 0.4F);
        h.assertTrue(dHead[1] < -0.3 && dTail[1] > -0.1, "down: the head below the top, the tail on it: head " + f(dHead) + ", tail " + f(dTail));
        h.succeed();
    }

    @GameTest(template = EMPTY, batch = "bettacraft_m72_snake_off")
    public static void snakeOnStepsSwitchOff(GameTestHelper h) {
        boolean saved = Features.own(Feature.SNAKE_ON_STEPS);
        try {
            h.assertTrue(SnakeProfile.enabled(), "on by default");
            Features.set(Feature.SNAKE_ON_STEPS, false);
            h.assertTrue(!SnakeProfile.enabled(), "off: the plain pose");
        } finally {
            Features.set(Feature.SNAKE_ON_STEPS, saved);
        }
        h.succeed();
    }
}
