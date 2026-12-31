package org.overengineer.bettacraft.gametest;

import net.minecraft.core.BlockPos;
import org.overengineer.bettacraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import org.overengineer.bettacraft.gametest.framework.GameTestHolder;
import org.overengineer.bettacraft.gametest.framework.PrefixGameTestTemplate;
import org.overengineer.bettacraft.BettaCraft;
import org.overengineer.bettacraft.registry.ModEntities;
import org.overengineer.bettacraft.terrarium.HerpEntity;
import org.overengineer.bettacraft.terrarium.HerpSpecies;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * M85 (point 11): "snakes sometimes turn oddly and seem to hang in the turn and the turn back". The yaw of snakes is recorded over
 * time; a snake that turns back and forth without getting anywhere (many reversals of its turning within a short time while it
 * stays on the spot) fails the test.
 */
@GameTestHolder(BettaCraft.MOD_ID)
@PrefixGameTestTemplate(false)
public final class SnakeTurnGameTests {
    private static final Logger LOGGER = LoggerFactory.getLogger(SnakeTurnGameTests.class);
    private static final String EMPTY = "empty_32x10x32";
    /** The window in which a snake may not turn back and forth on the spot (ticks). */
    static final int WINDOW = 40;
    /** Ticks at rest with one heading after which the body must point where it heads. */
    static final int SETTLE = 30;

    private SnakeTurnGameTests() {}

    /** One snake: its yaw, body yaw and place each tick. */
    static final class Track {
        final HerpEntity e;
        final java.util.List<float[]> yaw = new java.util.ArrayList<>();
        final java.util.List<Vec3> pos = new java.util.ArrayList<>();
        final java.util.List<String> why = new java.util.ArrayList<>();

        Track(HerpEntity e) {
            this.e = e;
        }

        void tick() {
            yaw.add(new float[] {e.getYRot(), e.yBodyRot, e.yHeadRot});
            pos.add(e.position());
            var mc = e.getMoveControl();
            StringBuilder g = new StringBuilder();
            for (var w : e.goalSelectorForTest()) if (w.isRunning()) g.append(w.getGoal().getClass().getSimpleName()).append('+');
            why.add(String.format(java.util.Locale.ROOT, "[%s w%s nav%s]", g, mc.hasWanted() ? String.format(java.util.Locale.ROOT, "%.2f", Math.hypot(mc.getWantedX() - e.getX(), mc.getWantedZ() - e.getZ())) : "-",
                    e.getNavigation().isDone() ? "done" : "path"));
        }

        /**
         * The problems of its turning: (a) its body points elsewhere than where it heads although it lay still with the same heading
         * for {@link #SETTLE} ticks (the body turned after the head and back), (b) its heading turns back and forth on the spot
         * (4 or more reversals of steps over 4 degrees within {@link #WINDOW} ticks while it moved less than 0.4 blocks). Empty: none.
         */
        String problems() {
            StringBuilder b = new StringBuilder();
            int still = 0;
            float worstOff = 0;
            int worstAt = -1;
            for (int i = 1; i < yaw.size(); i++) {
                boolean same = Math.abs(Mth.wrapDegrees(yaw.get(i)[0] - yaw.get(i - 1)[0])) < 0.5F && pos.get(i).distanceTo(pos.get(i - 1)) < 0.01;
                still = same ? still + 1 : 0;
                if (still >= SETTLE) {
                    float off = Math.abs(Mth.wrapDegrees(yaw.get(i)[1] - yaw.get(i)[0]));
                    if (off > worstOff) {
                        worstOff = off;
                        worstAt = i;
                    }
                }
            }
            if (worstOff > 10F) b.append(String.format(java.util.Locale.ROOT, "body %.0f degrees off its heading at rest (tick %d: body %.0f, heading %.0f, head %.0f); ",
                    worstOff, worstAt, yaw.get(worstAt)[1], yaw.get(worstAt)[0], yaw.get(worstAt)[2]));
            for (int s = 0; s + WINDOW < yaw.size(); s += 5) {
                if (pos.get(s).distanceTo(pos.get(s + WINDOW)) > 0.4) continue;
                for (int k = 0; k < 2; k++) {
                    int rev = 0, lastSign = 0;
                    for (int i = s + 1; i <= s + WINDOW; i++) {
                        float d = Mth.wrapDegrees(yaw.get(i)[k] - yaw.get(i - 1)[k]);
                        if (Math.abs(d) < 4F) continue;
                        int sign = d > 0 ? 1 : -1;
                        if (lastSign != 0 && sign != lastSign) rev++;
                        lastSign = sign;
                    }
                    if (rev >= 4) {
                        b.append(k == 0 ? "heading" : "body").append(" turned back and forth ").append(rev).append(" times on the spot at ticks ").append(s).append(" (body/heading/head:");
                        for (int i = s; i <= s + WINDOW; i++) b.append(String.format(java.util.Locale.ROOT, " %.0f/%.0f/%.0f", yaw.get(i)[1], yaw.get(i)[0], yaw.get(i)[2])).append(i % 4 == 0 ? why.get(i) : "");
                        b.append("); ");
                        return b.toString();
                    }
                }
            }
            return b.toString();
        }
    }

    static void check(boolean ok, String what) {
        if (!ok) throw new org.overengineer.bettacraft.gametest.framework.GameTestFailure(what);
    }

    private static java.util.List<Track> snakes(GameTestHelper h, int count, long seed, java.util.Random r) {
        java.util.List<Track> ts = new java.util.ArrayList<>();
        for (int k = 0; k < count; k++) {
            int x = 4 + r.nextInt(24), z = 4 + r.nextInt(24);
            HerpEntity e = ModEntities.herp(HerpSpecies.CORN_SNAKE).create(h.getLevel(), net.minecraft.world.entity.EntitySpawnReason.MOB_SUMMONED);
            BlockPos p = h.absolutePos(new BlockPos(x, 2, z));
            e.snapTo(p.getX() + 0.5, p.getY(), p.getZ() + 0.5, r.nextFloat() * 360, 0);
            e.getRandom().setSeed(seed + k);
            e.setPersistenceRequired();
            h.getLevel().addFreshEntity(e);
            ts.add(new Track(e));
        }
        return ts;
    }

    /** Snakes in the open world on a fenced field with a few steps: none turns back and forth on the spot. */
    @GameTest(template = EMPTY, batch = "bettacraft_m85_snake", timeoutTicks = 1400)
    public static void snakesDoNotHangInATurn(GameTestHelper h) {
        java.util.Random r = new java.util.Random(85);
        for (int x = 0; x < 32; x++) for (int z = 0; z < 32; z++) h.setBlock(new BlockPos(x, 1, z), Blocks.GRASS_BLOCK.defaultBlockState());
        for (int i = 0; i < 32; i++) for (int y = 2; y <= 3; y++) for (BlockPos b : new BlockPos[] {new BlockPos(i, y, 0), new BlockPos(i, y, 31), new BlockPos(0, y, i), new BlockPos(31, y, i)})
            h.setBlock(b, Blocks.IRON_BARS.defaultBlockState());
        for (int i = 0; i < 12; i++) {
            int x = 3 + r.nextInt(25), z = 3 + r.nextInt(25);
            h.setBlock(new BlockPos(x, 2, z), Blocks.STONE.defaultBlockState());
        }
        java.util.List<Track> ts = snakes(h, 8, 8500L, r);
        h.onEachTick(() -> ts.forEach(Track::tick));
        h.runAtTickTime(1300, () -> {
            StringBuilder bad = new StringBuilder();
            for (int k = 0; k < ts.size(); k++) {
                String p = ts.get(k).problems();
                LOGGER.info("[gametest] M85 snake {} in the world: {}", k, p.isEmpty() ? "turns cleanly" : p);
                if (!p.isEmpty()) bad.append(" snake ").append(k).append(": ").append(p);
            }
            check(bad.length() == 0, "a snake hangs in a turn:" + bad);
            h.succeed();
        });
    }
}
