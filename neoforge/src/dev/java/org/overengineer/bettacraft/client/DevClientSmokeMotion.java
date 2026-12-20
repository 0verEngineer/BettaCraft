package org.overengineer.bettacraft.client;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Consumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import org.overengineer.bettacraft.command.DevShowcaseM801;
import org.overengineer.bettacraft.critters.Critter;
import org.overengineer.bettacraft.entity.betta.LifeStage;
import org.overengineer.bettacraft.entity.tankmate.TankmateEntity;
import org.overengineer.bettacraft.platform.client.ClientEvents;
import org.overengineer.bettacraft.platform.client.RenderLevelStageEvent;
import org.overengineer.bettacraft.platform.event.GameEvents;
import org.overengineer.bettacraft.platform.event.ServerTickEvent;
import org.overengineer.bettacraft.registry.ModBlocks;
import org.overengineer.bettacraft.tank.TankBlockEntity;
import org.overengineer.bettacraft.tank.TankInteractions;
import org.overengineer.bettacraft.tank.TankMultiblock;
import org.overengineer.bettacraft.tank.TankStyle;
import org.overengineer.bettacraft.tank.TankWaterVolume;
import org.overengineer.bettacraft.tankmates.TankmateBreeding;
import org.overengineer.bettacraft.tankmates.TankmateGenes;
import org.overengineer.bettacraft.tankmates.TankmateSpecies;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Client smoke of the movement in a densely stocked tank ({@code -Psmoketestmotion}, background window): the dense tank of M80.1
 * ({@link DevShowcaseM801#fillDense}: about 140 shrimp and snails, a school of neon tetras) plus a school of ember tetras, watched
 * from the front for a while at the normal tick rate and again with the integrated server slowed to about 14 ticks a second (a
 * busy modpack server, {@code -Pmotionlag=<ms per tick>}, default 70; 0 = no slow phase).
 * <p>
 * Read out per frame, not from pictures: the drawn position of the small animals (they glide on the client between two care steps)
 * and the positions of the tankmates. Guards per phase: a small animal that walks on from one care step to the next does not stand
 * still before the next step comes in (the glide lasts as long as the steps are apart) and never glides backwards; every tankmate
 * swims (path length) and a school does not sit on one spot. Tables {@code run/motion_<tag>_<phase>.tsv} (frames) and
 * {@code motion_<tag>.tsv} (summary).
 */
final class DevClientSmokeMotion {
    private static final Logger LOGGER = LoggerFactory.getLogger("bettacraft/smoketest");
    private static final String TAG = System.getProperty("bettacraft.smoketest.motiontag", "run");
    private static final int LAG_MS = Integer.getInteger("bettacraft.smoketest.motionlag", 70);
    private static final int SECONDS = Integer.getInteger("bettacraft.smoketest.motionseconds", 20);
    /** The small animals read out per frame (the first ones of the tank). */
    private static final int TRACKED = 40;

    private record Step(int delay, Runnable action) {}

    private final Minecraft mc = Minecraft.getInstance();
    private final Deque<Step> steps = new ArrayDeque<>();
    private int wait, problems;
    private volatile boolean built;
    private volatile BlockPos controller;
    private int[] dense;
    private final List<Integer> fishIds = new ArrayList<>();
    private final List<String> summary = new ArrayList<>();

    /** Server slowdown: each tick lasts at least this long (ms, 0 = off). */
    private static volatile int tickMs;
    private static long lastTick;
    private static boolean listening;

    DevClientSmokeMotion() {
        LOGGER.info("[smoketest] motion scene, tag {}, lag {} ms per tick, {} s per phase", TAG, LAG_MS, SECONDS);
        if (!listening) {
            listening = true;
            GameEvents.listen(ServerTickEvent.Post.class, e -> slow());
        }
        then(1, () -> server(this::build));
        then(1, new Runnable() {
            int n;

            @Override
            public void run() {
                if (!built && n++ < 2400) steps.addFirst(new Step(1, this));
            }
        });
        then(1, () -> {
            org.overengineer.bettacraft.client.DevHud.setHidden(mc, true);
            mc.options.framerateLimit().set(120);
            mc.options.enableVsync().set(false);
            ClientEvents.RENDER_LEVEL.add(frameHook);
            double cx = dense[0] + dense[3] / 2.0, cy = dense[1] + dense[4] / 2.0;
            look(cx, cy + 0.4, dense[2] - 3.5, 0F, 10F);
        });
        then(200, () -> shot("start"));
        phase("normal", 0);
        if (LAG_MS > 0) phase("lag", LAG_MS);
        then(1, () -> {
            tickMs = 0;
            ClientEvents.RENDER_LEVEL.remove(frameHook);
            write(new File(mc.gameDirectory, "motion_" + TAG + ".tsv"), "tag\tphase\ttps\tcritter_packets\tglides\tstall_median_ms\tstall_p90_ms\tstill_share"
                    + "\tbackward_frames\tfish\tfish_min_path\tfish_median_path\tschool_spread", summary);
        });
        then(5, () -> LOGGER.info("[smoketest] motion done: {} problem(s)", problems));
    }

    // ------------------------------------------------------------------ a phase

    private final List<String> rows = new ArrayList<>();
    private boolean recording;
    private long phaseStartNs;
    private int phaseStartTick;
    /** Per tracked critter: the last drawn position, its last frame with movement (ns), the segment it glides in. */
    private final Map<Integer, double[]> last = new HashMap<>();
    private final Map<Integer, Long> lastMoveNs = new HashMap<>();
    private final Map<Integer, double[]> segment = new HashMap<>();
    private final List<Double> stalls = new ArrayList<>();
    private int glides, backward, packets, glideFrames, stillFrames;
    private Object lastFirst;
    private final Map<Integer, Vec3> fishLast = new HashMap<>();
    private final Map<Integer, Double> fishPath = new HashMap<>();
    private final List<Double> spreads = new ArrayList<>();

    private void phase(String name, int lag) {
        then(1, () -> {
            tickMs = lag;
            LOGGER.info("[smoketest] motion phase {} (server tick at least {} ms)", name, lag);
        });
        then(100, () -> {
            rows.clear();
            last.clear();
            lastMoveNs.clear();
            segment.clear();
            stalls.clear();
            fishLast.clear();
            fishPath.clear();
            spreads.clear();
            glides = backward = packets = glideFrames = stillFrames = 0;
            lastFirst = null;
            phaseStartNs = System.nanoTime();
            phaseStartTick = server().getTickCount();
            recording = true;
        });
        then(SECONDS * 20, () -> {
            recording = false;
            double secs = (System.nanoTime() - phaseStartNs) / 1e9;
            double tps = (server().getTickCount() - phaseStartTick) / secs;
            write(new File(mc.gameDirectory, "motion_" + TAG + "_" + name + ".tsv"), "real_ms\tclient_time\tpacket\tkind\tid\tx\ty\tz", rows);
            List<Double> s = new ArrayList<>(stalls);
            s.sort(Double::compare);
            double med = s.isEmpty() ? 0 : s.get(s.size() / 2), p90 = s.isEmpty() ? 0 : s.get(Math.min(s.size() - 1, (int) (s.size() * 0.9)));
            double share = glideFrames == 0 ? 0 : stillFrames / (double) glideFrames;
            List<Double> paths = new ArrayList<>(fishPath.values());
            paths.sort(Double::compare);
            double minPath = paths.isEmpty() ? 0 : paths.getFirst(), medPath = paths.isEmpty() ? 0 : paths.get(paths.size() / 2);
            List<Double> sp = new ArrayList<>(spreads);
            sp.sort(Double::compare);
            double spread = sp.isEmpty() ? 0 : sp.get(sp.size() / 2);
            LOGGER.info("[smoketest] motion {}: {} ticks/s, {} critter packets, {} glides on, stall median {} ms, p90 {} ms, {} of the frames on the way standing still, "
                    + "{} backward frames; {} fish, path min {} median {} blocks, school spread {}", name, f1(tps), packets, glides, f1(med), f1(p90),
                    f3(share), backward, paths.size(), f3(minPath), f3(medPath), f3(spread));
            summary.add(String.join("\t", TAG, name, f1(tps), String.valueOf(packets), String.valueOf(glides), f1(med), f1(p90), f3(share),
                    String.valueOf(backward), String.valueOf(paths.size()), f3(minPath), f3(medPath), f3(spread)));
            check(packets >= SECONDS / 3, name + ": only " + packets + " critter updates in " + SECONDS + " s");
            check(glides >= 20, name + ": only " + glides + " small animals walked on from one care step to the next");
            check(share < 0.1, name + ": small animals on their way stood still in " + f3(share) + " of the frames (stall at the end of a glide: median " + f1(med) + " ms)");
            check(backward <= Math.max(3, glides / 50), name + ": " + backward + " frames with a small animal gliding backwards");
            check(paths.size() >= 20, name + ": only " + paths.size() + " tetras tracked");
            check(minPath > 1.0, name + ": a fish swam only " + f3(minPath) + " blocks in " + SECONDS + " s");
            check(spread > 0.08, name + ": the ember tetras sit on one spot (median distance to their middle " + f3(spread) + ")");
        });
        then(1, () -> shot(name));
    }

    private final Consumer<RenderLevelStageEvent> frameHook = e -> {
        if (!recording || e.getStage() != RenderLevelStageEvent.Stage.AFTER_LEVEL) return;
        if (org.overengineer.bettacraft.client.interior.IrisCompat.renderingShadowPass()) return;
        var level = mc.level;
        if (level == null || controller == null || !(level.getBlockEntity(controller) instanceof TankBlockEntity be) || be.getTank() == null) return;
        float partial = e.getPartialTick().getGameTimeDeltaPartialTick(false);
        double time = level.getGameTime() + partial;
        long now = System.nanoTime();
        long ms = (now - phaseStartNs) / 1_000_000;
        List<Critter> cs = be.getTank().critters();
        boolean packet = !cs.isEmpty() && cs.getFirst() != lastFirst;
        if (packet) {
            if (lastFirst != null) packets++;
            lastFirst = cs.getFirst();
        }
        for (int i = 0; i < Math.min(TRACKED, cs.size()); i++) {
            Critter k = cs.get(i);
            double[] p = CritterMotionProbe.drawn(k, be, time, now);
            if (packet) {
                double[] seg = segment.get(k.id);
                double[] next = {k.px, k.py, k.pz, k.x, k.y, k.z};
                boolean movesNow = dist(next[0], next[1], next[2], next[3], next[4], next[5]) > 0.002;
                if (seg != null && movesNow && dist(seg[0], seg[1], seg[2], seg[3], seg[4], seg[5]) > 0.002) {
                    // walked on from one step to the next: how long it stood at the end of the last glide
                    Long lm = lastMoveNs.get(k.id);
                    if (lm != null) {
                        stalls.add((now - lm) / 1e6);
                        glides++;
                    }
                }
                segment.put(k.id, next);
            }
            double[] q = last.get(k.id);
            if (q != null) {
                double d = dist(q[0], q[1], q[2], p[0], p[1], p[2]);
                double[] sg = segment.get(k.id);
                if (!packet && sg != null && dist(sg[0], sg[1], sg[2], sg[3], sg[4], sg[5]) > 0.002) {
                    // on its way in this care step: a frame where it does not move is a stop
                    glideFrames++;
                    if (d <= 1e-6) stillFrames++;
                }
                if (d > 1e-5) {
                    lastMoveNs.put(k.id, now);
                    double[] seg = segment.get(k.id);
                    if (seg != null && !packet) {
                        double sx = seg[3] - seg[0], sy = seg[4] - seg[1], sz = seg[5] - seg[2];
                        if ((p[0] - q[0]) * sx + (p[1] - q[1]) * sy + (p[2] - q[2]) * sz < -1e-4) backward++;
                    }
                }
            } else lastMoveNs.put(k.id, now);
            last.put(k.id, p);
            if (i < 12) rows.add(ms + "\t" + f3(time) + "\t" + (packet ? 1 : 0) + "\tcritter\t" + k.id + "\t" + f4(p[0]) + "\t" + f4(p[1]) + "\t" + f4(p[2]));
        }
        List<Vec3> ember = new ArrayList<>();
        for (int id : fishIds) {
            Entity f = level.getEntity(id);
            if (f == null) continue;
            Vec3 v = f.getPosition(partial);
            Vec3 q = fishLast.put(id, v);
            // the guard on swimming: the tetras (an otocinclus may rest on the glass for a long time)
            boolean school = f instanceof TankmateEntity t && (t.species() == TankmateSpecies.EMBER_TETRA || t.species() == TankmateSpecies.NEON_TETRA);
            if (school) {
                if (q != null) fishPath.merge(id, q.distanceTo(v), Double::sum);
                else fishPath.putIfAbsent(id, 0.0);
            }
            if (f instanceof TankmateEntity t && t.species() == TankmateSpecies.EMBER_TETRA) ember.add(v);
            rows.add(ms + "\t" + f3(time) + "\t" + (packet ? 1 : 0) + "\tfish_" + (f instanceof TankmateEntity t ? t.species().id() : "?") + "\t" + id + "\t" + f4(v.x)
                    + "\t" + f4(v.y) + "\t" + f4(v.z));
        }
        if (ember.size() > 1) {
            Vec3 mid = Vec3.ZERO;
            for (Vec3 v : ember) mid = mid.add(v);
            mid = mid.scale(1.0 / ember.size());
            double sum = 0;
            for (Vec3 v : ember) sum += v.distanceTo(mid);
            spreads.add(sum / ember.size());
        }
    };

    private static double dist(double ax, double ay, double az, double bx, double by, double bz) {
        double dx = bx - ax, dy = by - ay, dz = bz - az;
        return Math.sqrt(dx * dx + dy * dy + dz * dz);
    }

    private static void slow() {
        int ms = tickMs;
        long now = System.nanoTime();
        if (ms > 0 && lastTick != 0) {
            long left = ms * 1_000_000L - (now - lastTick);
            if (left > 0) {
                try {
                    Thread.sleep(left / 1_000_000L, (int) (left % 1_000_000L));
                } catch (InterruptedException ignored) {
                    Thread.currentThread().interrupt();
                }
            }
            now = System.nanoTime();
        }
        lastTick = now;
    }

    // ------------------------------------------------------------------ the scene

    private void build(ServerPlayer p) {
        ServerLevel level = p.level();
        level.getGameRules().set(net.minecraft.world.level.gamerules.GameRules.ADVANCE_TIME, false, level.getServer());
        org.overengineer.bettacraft.gametest.framework.DevTime.set(level, 6000);
        DevClientWorldTour.clearWeather(level);
        BlockPos origin = p.blockPosition().offset(-20, 0, 70);
        floor(level, origin.offset(-12, 0, -20), 30, 30);
        BlockPos dmin = origin.offset(0, 1, 0);
        TankBlockEntity dc = tank(level, p, dmin, DevShowcaseM801.SX, DevShowcaseM801.SY, DevShowcaseM801.SZ, "Motion dense");
        String what = DevShowcaseM801.fillDense(level, dc, 80100L);
        for (int x = 0; x < DevShowcaseM801.SX; x++) {
            level.setBlockAndUpdate(dmin.offset(x, DevShowcaseM801.SY, 1), ModBlocks.TANK_LIGHT.get().defaultBlockState()
                    .setValue(org.overengineer.bettacraft.equipment.TankLightBlock.AXIS, Direction.Axis.X)
                    .setValue(org.overengineer.bettacraft.equipment.TankLightBlock.NEG, x > 0)
                    .setValue(org.overengineer.bettacraft.equipment.TankLightBlock.POS, x < DevShowcaseM801.SX - 1));
        }
        // a school of ember tetras (the user's report)
        RandomSource r = RandomSource.create(4242L);
        TankWaterVolume w = new TankWaterVolume(dc.getTank());
        for (int i = 0; i < 10; i++) {
            Vec3 at = w.clamp(new Vec3(w.box().minX + r.nextDouble() * (w.box().maxX - w.box().minX), w.box().minY + 0.4 + r.nextDouble() * 0.8,
                    w.box().minZ + r.nextDouble() * (w.box().maxZ - w.box().minZ)), 0.35, 0.1, 0.2);
            var e = TankmateBreeding.spawn(level, dc, TankmateSpecies.EMBER_TETRA, TankmateGenes.wild(TankmateSpecies.EMBER_TETRA), i % 2 == 0, LifeStage.ADULT, 0, at);
            if (e != null) e.health().feed();
        }
        dense = new int[] {dmin.getX(), dmin.getY(), dmin.getZ(), DevShowcaseM801.SX, DevShowcaseM801.SY, DevShowcaseM801.SZ};
        for (TankmateEntity t : level.getEntitiesOfClass(TankmateEntity.class, w.box().inflate(0.5))) fishIds.add(t.getId());
        controller = dc.getBlockPos();
        built = true;
        LOGGER.info("[smoketest] motion scene: dense tank {}: {}; {} fish tracked", dmin, what, fishIds.size());
    }

    private static void floor(ServerLevel level, BlockPos min, int sx, int sz) {
        for (int x = 0; x < sx; x++)
            for (int z = 0; z < sz; z++) {
                for (int y = 1; y < 8; y++) {
                    BlockPos pos = min.offset(x, y, z);
                    if (!level.getBlockState(pos).isAir()) level.setBlock(pos, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
                }
                level.setBlock(min.offset(x, 0, z), Blocks.SMOOTH_STONE.defaultBlockState(), Block.UPDATE_CLIENTS);
            }
    }

    private static TankBlockEntity tank(ServerLevel level, ServerPlayer p, BlockPos min, int sx, int sy, int sz, String name) {
        List<BlockPos> blocks = new ArrayList<>();
        for (int y = 0; y < sy; y++) for (int z = 0; z < sz; z++) for (int x = 0; x < sx; x++) blocks.add(min.offset(x, y, z));
        for (BlockPos pos : blocks) {
            level.setBlockAndUpdate(pos, ModBlocks.TANK.get().defaultBlockState());
            if (level.getBlockEntity(pos) instanceof TankBlockEntity be) {
                be.setGlassId(Identifier.withDefaultNamespace("glass"));
                be.setStyle(TankStyle.CLEAN);
            }
        }
        for (BlockPos pos : blocks) TankMultiblock.onTankBlockAdded(level, pos, null);
        TankBlockEntity c = TankMultiblock.getController(level, min);
        TankInteractions.changeWater(level, c, blocks.size() * 1000L, 0F);
        c.getTank().setName(name);
        c.getTank().setFront(Direction.NORTH);
        c.getTank().setSignVisible(false);
        c.getTank().setOwner(p.getUUID());
        c.getTank().setWaterTemp(25F);
        c.getTank().setTargetTemp(25F);
        c.getTank().setWaterQuality(1F);
        c.markTankChanged();
        return c;
    }

    // ------------------------------------------------------------------ helpers

    private void write(File f, String header, List<String> lines) {
        try {
            List<String> all = new ArrayList<>();
            all.add(header);
            all.addAll(lines);
            Files.write(f.toPath(), all, StandardCharsets.UTF_8);
            LOGGER.info("[smoketest] motion table {}", f.getAbsolutePath());
        } catch (Exception ex) {
            LOGGER.warn("[smoketest] motion table: {}", ex.toString());
        }
    }

    private static String f1(double d) {
        return String.format(Locale.ROOT, "%.1f", d);
    }

    private static String f3(double d) {
        return String.format(Locale.ROOT, "%.3f", d);
    }

    private static String f4(double d) {
        return String.format(Locale.ROOT, "%.4f", d);
    }

    int problems() {
        return problems;
    }

    private void check(boolean ok, String what) {
        if (ok) return;
        problems++;
        LOGGER.error("[smoketest] motion FAIL: {}", what);
    }

    private void look(double x, double eyeY, double z, float yaw, float pitch) {
        server(p -> p.teleportTo(p.level(), x, eyeY - p.getEyeHeight(), z, java.util.Set.of(), yaw, pitch, false));
    }

    private void then(int delay, Runnable action) {
        steps.add(new Step(delay, action));
    }

    boolean tick() {
        if (mc.player != null && !steps.isEmpty()) {
            mc.player.getAbilities().flying = true;
            mc.player.setDeltaMovement(Vec3.ZERO);
        }
        if (mc.gui.screen() instanceof net.minecraft.client.gui.screens.PauseScreen) mc.gui.setScreen(null);
        if (steps.isEmpty()) return true;
        Step s = steps.peek();
        if (wait < s.delay()) {
            wait++;
            return false;
        }
        steps.poll();
        wait = 0;
        try {
            s.action().run();
        } catch (RuntimeException e) {
            problems++;
            LOGGER.error("[smoketest] motion FAIL: step threw", e);
        }
        return steps.isEmpty();
    }

    private net.minecraft.server.MinecraftServer server() {
        return mc.getSingleplayerServer();
    }

    private void server(Consumer<ServerPlayer> action) {
        var server = mc.getSingleplayerServer();
        server.execute(() -> action.accept(server.getPlayerList().getPlayers().getFirst()));
    }

    private void shot(String name) {
        mc.gui.toastManager().clear();
        Screenshot.grab(mc.gameDirectory, "bettacraft_motion_" + TAG + "_" + name + ".png", mc.gameRenderer.mainRenderTarget(), 1,
                c -> LOGGER.info("[smoketest] {}", c.getString()));
    }
}
