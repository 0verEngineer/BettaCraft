package org.overengineer.bettacraft.client;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Consumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import org.overengineer.bettacraft.client.interior.IrisCompat;
import org.overengineer.bettacraft.client.render.CritterRenderer;
import org.overengineer.bettacraft.command.DevShowcaseM801;
import org.overengineer.bettacraft.platform.client.ClientEvents;
import org.overengineer.bettacraft.platform.client.RenderLevelStageEvent;
import org.overengineer.bettacraft.registry.ModBlocks;
import org.overengineer.bettacraft.tank.TankBlockEntity;
import org.overengineer.bettacraft.tank.TankInteractions;
import org.overengineer.bettacraft.tank.TankMultiblock;
import org.overengineer.bettacraft.tank.TankStyle;
import org.overengineer.bettacraft.tank.interior.InteriorManager;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * spark bench ({@code -Psmoketestsparkbench}, NeoForge, background window; with {@code -Pspark} for spark and {@code -Pshaders} for
 * Iris): the dense tank of M80.1 ({@link DevShowcaseM801#fillDense}, 140 critters) held in view from fixed camera positions, each
 * position profiled by spark on its own with every thread ({@code /sparkc profiler start --thread *}, run in-process as a client
 * command) and saved to a file ({@code --save-to-file}: nothing is uploaded). Positions ({@code -Psparkbenchparts}, default
 * {@code near,mid,far,wall}): {@code near} 4 blocks in front of the tank, {@code mid} 17 blocks, {@code far} 40 blocks (inside the
 * default 48 of render.tankDetailDistance and render.critterRenderDistance), {@code wall} near with a wall hiding about two thirds of
 * the tank. Each is held {@code -Psparkbenchseconds} (default 65) seconds. Every client option of Bettacraft is set to its default
 * for the run (restored afterwards), so each build runs with its own defaults; the video options are fixed (render distance 12,
 * no VSync, frame rate 260). With a pack ({@code -Psparkbenchpack}, default ComplementaryReimagined_r5.10.zip) Iris is switched to it.
 * Per position the scene writes the frame times, the critters' render-thread time and the counters of the code it runs on (read by
 * reflection: the same scene runs on M80.5, M80.8 and M80.9) to {@code run/sparkbench_<tag>.tsv}; the spark files are the newest
 * {@code .sparkprofile} files of the run (one per position, in this order).
 */
final class DevClientSmokeSparkBench {
    private static final Logger LOGGER = LoggerFactory.getLogger("bettacraft/smoketest");
    private static final String PARTS = System.getProperty("bettacraft.smoketest.sparkbenchparts", "near,mid,far,wall");
    private static final String TAG = System.getProperty("bettacraft.smoketest.sparkbenchtag", "run");
    private static final String PACK = System.getProperty("bettacraft.smoketest.sparkbenchpack", "ComplementaryReimagined_r5.10.zip");
    private static final int HOLD = Integer.getInteger("bettacraft.smoketest.sparkbenchseconds", 65) * 20;
    private static final String CLIENT_CONFIG = "org.overengineer.bettacraft.config.ClientConfig";
    private static final String MESHES = "org.overengineer.bettacraft.client.render.CritterMeshes";

    private record Step(int delay, Runnable action) {}

    private final Minecraft mc = Minecraft.getInstance();
    private final Deque<Step> steps = new ArrayDeque<>();
    private int wait, problems, waited;
    private int[] dense;
    private int denseRegion = -1, critterCount;
    private volatile boolean built;
    private final List<String> table = new ArrayList<>();
    private final Map<Object, Object> configBefore = new LinkedHashMap<>();
    private boolean spark;

    DevClientSmokeSparkBench() {
        LOGGER.info("[smoketest] spark bench, parts {}, tag {}, hold {} s, pack {}", PARTS, TAG, HOLD / 20, PACK);
        then(1, () -> server(this::build));
        then(1, new Runnable() {
            int n;

            @Override
            public void run() {
                if (!built && n++ < 2400) steps.addFirst(new Step(1, this));
            }
        });
        then(1, () -> {
            mc.options.hideGui = true;
            mc.options.renderDistance().set(12);
            mc.options.simulationDistance().set(12);
            mc.options.framerateLimit().set(260);
            mc.options.enableVsync().set(false);
            mc.getWindow().updateVsync(false);
            mc.options.fov().set(70);
            mc.options.fovEffectScale().set(0.0);
            mc.options.cloudStatus().set(net.minecraft.client.CloudStatus.OFF);
            ClientEvents.RENDER_LEVEL.add(frameHook);
            defaults();
            spark = present("me.lucko.spark.common.SparkPlatform");
            LOGGER.info("[smoketest] spark bench: spark {}, window {}x{}", spark ? "loaded" : "MISSING (-Pspark)", mc.getWindow().getWidth(), mc.getWindow().getHeight());
            check(spark, "spark is not loaded (run with -Pspark)");
            if (present("net.irisshaders.iris.Iris") && !PACK.isEmpty() && !PACK.equals("none")) iris(PACK, true);
        });
        then(200, () -> LOGGER.info("[smoketest] spark bench pack {}", IrisCompat.shaderPackInUse() ? PACK : "none"));
        expand(() -> {
            double x = dense[0] + dense[3] / 2.0, y = dense[1] + dense[4] / 2.0;
            for (String p : PARTS.split(",")) {
                switch (p.trim()) {
                    case "near" -> position("near", x, y + 0.4, dense[2] - 4.0, 0F, 8F, false);
                    case "mid" -> position("mid", x, y + 2.0, dense[2] - 17.0, 0F, 6F, false);
                    case "far" -> position("far", x, y + 4.0, dense[2] - 40.0, 0F, 5F, false);
                    case "wall" -> position("wall", x, y + 0.4, dense[2] - 4.0, 0F, 8F, true);
                    default -> LOGGER.warn("[smoketest] spark bench: unknown part {}", p);
                }
            }
        });
        then(1, () -> {
            ClientEvents.RENDER_LEVEL.remove(frameHook);
            restoreDefaults();
            if (oldPack != null) iris(oldPack.isEmpty() ? null : oldPack, oldEnabled);
            write();
        });
        then(5, () -> LOGGER.info("[smoketest] spark bench done: {} problem(s)", problems));
    }

    // ------------------------------------------------------------------ one camera position

    private void position(String what, double x, double eyeY, double z, float yaw, float pitch, boolean wall) {
        then(1, () -> {
            if (wall) server(p -> wall(p.serverLevel(), true));
            look(x, eyeY, z, yaw, pitch);
        });
        then(60, () -> {});
        waitReady(what);
        then(200, () -> {}); // settled: chunks, the critter meshes of M80.9, the shader's buffers
        double[] mark = new double[16];
        then(1, () -> {
            frames.clear();
            mark(mark);
            measuring = true;
            if (spark) sparkc("profiler start --thread *");
        });
        then(HOLD, () -> {
            measuring = false;
            if (spark) sparkc("profiler stop --save-to-file --comment sparkbench_" + TAG + "_" + what);
            double[] now = new double[16];
            mark(now);
            report(what, mark, now);
            shot(what);
        });
        then(100, () -> {
            if (wall) server(p -> wall(p.serverLevel(), false));
        });
    }


    /** Counters: 0 critter ns, 1 considered, 2 shown, 3 culled, 4 far, 5 worker ns, 6 builds, 7 uploads, 8 upload ns, 9 mesh draws, 10 mesh animals, 11 plan ns, 12 draw ns, 13 wall ns. */
    private void mark(double[] m) {
        m[0] = CritterRenderer.nanosTotal;
        m[1] = CritterRenderer.drawnTotal;
        m[2] = counter(CritterRenderer.class.getName(), "shownTotal", CritterRenderer.drawnTotal);
        m[3] = counter(CritterRenderer.class.getName(), "culledTotal", 0);
        m[4] = counter(CritterRenderer.class.getName(), "farTotal", 0);
        m[5] = counter(MESHES, "workerNanosTotal", 0);
        m[6] = counter(MESHES, "buildsTotal", 0);
        m[7] = counter(MESHES, "uploadsTotal", 0);
        m[8] = counter(MESHES, "uploadNanosTotal", 0);
        m[9] = counter(MESHES, "meshDrawsTotal", 0);
        m[10] = counter(MESHES, "meshAnimalsTotal", 0);
        m[11] = counter(MESHES, "planNanosTotal", 0);
        m[12] = counter(MESHES, "drawNanosTotal", 0);
        m[13] = System.nanoTime();
    }

    private void report(String what, double[] a, double[] b) {
        int n = Math.max(1, frames.size());
        double secs = (b[13] - a[13]) / 1e9;
        double[] ms = frames.stream().mapToDouble(l -> l / 1e6).sorted().toArray();
        double mean = 0;
        for (double d : ms) mean += d;
        mean = ms.length == 0 ? Double.NaN : mean / ms.length;
        double median = ms.length == 0 ? Double.NaN : ms[ms.length / 2], p95 = ms.length == 0 ? Double.NaN : ms[(int) (ms.length * 0.95)];
        double fps = frames.size() / secs;
        double critMs = (b[0] - a[0]) / n / 1e6, considered = (b[1] - a[1]) / n, shown = (b[2] - a[2]) / n, culled = (b[3] - a[3]) / n, far = (b[4] - a[4]) / n;
        double workerS = (b[5] - a[5]) / 1e9, builds = b[6] - a[6], uploads = b[7] - a[7], uploadMs = (b[8] - a[8]) / n / 1e6;
        double meshDraws = (b[9] - a[9]) / n, meshAnimals = (b[10] - a[10]) / n, planMs = (b[11] - a[11]) / n / 1e6, drawMs = (b[12] - a[12]) / n / 1e6;
        LOGGER.info("[smoketest] spark bench {} {}: {} s, {} frames, {} fps, frame mean {} / median {} / p95 {} ms; critters {} ms per frame on the render thread "
                        + "({} considered, {} drawn one by one, {} out of view, {} too far per frame); meshes: worker {} s ({} % of the time), {} builds, "
                        + "{} uploads ({} ms per frame), {} mesh draws holding {} animals, plan {} ms, draw {} ms per frame",
                TAG, what, f1(secs), frames.size(), f1(fps), f3(mean), f3(median), f3(p95), f3(critMs), f1(considered), f1(shown), f1(culled), f1(far),
                f3(workerS), f1(workerS / secs * 100), (long) builds, (long) uploads, f3(uploadMs), f1(meshDraws), f1(meshAnimals), f3(planMs), f3(drawMs));
        table.add(String.join("\t", TAG, IrisCompat.shaderPackInUse() ? PACK.replace(".zip", "") : "none", what, f1(secs), String.valueOf(frames.size()), f1(fps),
                f3(mean), f3(median), f3(p95), f3(critMs), f1(considered), f1(shown), f1(culled), f1(far), f3(workerS), String.valueOf((long) builds),
                String.valueOf((long) uploads), f3(uploadMs), f1(meshDraws), f1(meshAnimals), f3(planMs), f3(drawMs)));
        if (what.equals("near") || what.equals("mid") || what.equals("far")) check(frames.size() > 0, what + ": no frame measured");
    }

    private void write() {
        if (table.isEmpty()) return;
        try {
            File f = new File(mc.gameDirectory, "sparkbench_" + TAG + ".tsv");
            List<String> lines = new ArrayList<>();
            lines.add("tag\tpack\tposition\tseconds\tframes\tfps\tframe_mean_ms\tframe_median_ms\tframe_p95_ms\tcritter_ms_per_frame\tconsidered\tdrawn_single"
                    + "\tculled\tfar\tmesh_worker_s\tmesh_builds\tmesh_uploads\tmesh_upload_ms\tmesh_draws\tmesh_animals\tmesh_plan_ms\tmesh_draw_ms");
            lines.addAll(table);
            Files.write(f.toPath(), lines, StandardCharsets.UTF_8);
            LOGGER.info("[smoketest] spark bench table {}", f.getAbsolutePath());
        } catch (Exception e) {
            LOGGER.warn("[smoketest] spark bench table: {}", e.toString());
        }
    }

    // ------------------------------------------------------------------ spark (in-process client command, no upload)

    private void sparkc(String args) {
        String cmd = "sparkc " + args;
        try {
            Class<?> h = Class.forName("net.neoforged.neoforge.client.ClientCommandHandler");
            Object ok = h.getMethod("runCommand", String.class).invoke(null, cmd);
            LOGGER.info("[smoketest] spark bench: /{} ({})", cmd, ok);
            if (Boolean.TRUE.equals(ok)) return;
        } catch (Throwable t) {
            LOGGER.info("[smoketest] spark bench: no NeoForge client command handler ({}), sending /{}", t.toString(), cmd);
        }
        if (mc.player != null) mc.player.connection.sendCommand(cmd);
    }

    private static boolean present(String cls) {
        try {
            Class.forName(cls);
            return true;
        } catch (Throwable t) {
            return false;
        }
    }

    // ------------------------------------------------------------------ the client options at their defaults (every build its own)

    private void defaults() {
        try {
            for (java.lang.reflect.Field f : Class.forName(CLIENT_CONFIG).getFields()) {
                if (!java.lang.reflect.Modifier.isStatic(f.getModifiers())) continue;
                Object v = f.get(null);
                if (v == null) continue;
                try {
                    Object cur = v.getClass().getMethod("get").invoke(v), def = v.getClass().getMethod("getDefault").invoke(v);
                    configBefore.put(v, cur);
                    if (!java.util.Objects.equals(cur, def)) {
                        LOGGER.info("[smoketest] spark bench: {} {} -> default {}", f.getName(), cur, def);
                        v.getClass().getMethod("set", Object.class).invoke(v, def);
                    }
                    if (f.getName().startsWith("CRITTER") || f.getName().equals("TANK_DETAIL_DISTANCE")) LOGGER.info("[smoketest] spark bench: {} = {}", f.getName(), def);
                } catch (NoSuchMethodException e) {
                    // the spec itself
                }
            }
        } catch (ReflectiveOperationException e) {
            LOGGER.warn("[smoketest] spark bench: client options not read: {}", e.toString());
        }
    }

    private void restoreDefaults() {
        configBefore.forEach((v, before) -> {
            try {
                v.getClass().getMethod("set", Object.class).invoke(v, before);
            } catch (ReflectiveOperationException e) {
                // left at the default
            }
        });
    }

    private static double counter(String cls, String field, double fallback) {
        try {
            Object o = Class.forName(cls).getField(field).get(null);
            return o instanceof Number n ? n.doubleValue() : fallback;
        } catch (ReflectiveOperationException e) {
            return fallback;
        }
    }

    // ------------------------------------------------------------------ the scene

    private void build(ServerPlayer p) {
        ServerLevel level = p.serverLevel();
        level.getGameRules().getRule(net.minecraft.world.level.GameRules.RULE_DAYLIGHT).set(false, level.getServer());
        level.setDayTime(4500);
        DevClientWorldTour.clearWeather(level);
        BlockPos origin = p.blockPosition().offset(-20, 0, 70);
        floor(level, origin.offset(-12, 0, -60), 40, 76);
        BlockPos dmin = origin.offset(0, 1, 0);
        List<BlockPos> blocks = new ArrayList<>();
        for (int y = 0; y < DevShowcaseM801.SY; y++)
            for (int z = 0; z < DevShowcaseM801.SZ; z++) for (int x = 0; x < DevShowcaseM801.SX; x++) blocks.add(dmin.offset(x, y, z));
        TankBlockEntity dc = tank(level, p, blocks, dmin);
        String what = DevShowcaseM801.fillDense(level, dc, 80100L);
        for (int x = 0; x < DevShowcaseM801.SX; x++) {
            level.setBlockAndUpdate(dmin.offset(x, DevShowcaseM801.SY, 1), ModBlocks.TANK_LIGHT.get().defaultBlockState()
                    .setValue(org.overengineer.bettacraft.equipment.TankLightBlock.AXIS, Direction.Axis.X)
                    .setValue(org.overengineer.bettacraft.equipment.TankLightBlock.NEG, x > 0)
                    .setValue(org.overengineer.bettacraft.equipment.TankLightBlock.POS, x < DevShowcaseM801.SX - 1));
        }
        dense = new int[] {dmin.getX(), dmin.getY(), dmin.getZ(), DevShowcaseM801.SX, DevShowcaseM801.SY, DevShowcaseM801.SZ};
        denseRegion = InteriorManager.ensureRegion(level, dc).id();
        critterCount = dc.getTank().critters().size();
        built = true;
        LOGGER.info("[smoketest] spark bench scene: dense tank {} region {}: {} ({} critters)", dmin, denseRegion, what, critterCount);
    }

    /** A stone wall one block in front of the glass over the west part of the tank: from the near position it hides about 2/3 of it. */
    private void wall(ServerLevel level, boolean on) {
        for (int x = -1; x < 4; x++)
            for (int y = -1; y <= dense[4] + 1; y++) {
                BlockPos pos = new BlockPos(dense[0] + x, dense[1] + y, dense[2] - 1);
                level.setBlockAndUpdate(pos, on ? Blocks.STONE_BRICKS.defaultBlockState() : y == -1 ? Blocks.SMOOTH_STONE.defaultBlockState() : Blocks.AIR.defaultBlockState());
            }
    }

    private static void floor(ServerLevel level, BlockPos min, int sx, int sz) {
        for (int x = 0; x < sx; x++)
            for (int z = 0; z < sz; z++) {
                for (int y = 1; y < 12; y++) {
                    BlockPos pos = min.offset(x, y, z);
                    if (!level.getBlockState(pos).isAir()) level.setBlock(pos, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
                }
                level.setBlock(min.offset(x, 0, z), Blocks.SMOOTH_STONE.defaultBlockState(), Block.UPDATE_CLIENTS);
            }
    }

    private static TankBlockEntity tank(ServerLevel level, ServerPlayer p, List<BlockPos> blocks, BlockPos min) {
        for (BlockPos pos : blocks) {
            level.setBlockAndUpdate(pos, ModBlocks.TANK.get().defaultBlockState());
            if (level.getBlockEntity(pos) instanceof TankBlockEntity be) {
                be.setGlassId(ResourceLocation.withDefaultNamespace("glass"));
                be.setStyle(TankStyle.CLEAN);
            }
        }
        for (BlockPos pos : blocks) TankMultiblock.onTankBlockAdded(level, pos, null);
        TankBlockEntity c = TankMultiblock.getController(level, min);
        TankInteractions.changeWater(level, c, blocks.size() * 1000L, 0F);
        c.getTank().setName("spark bench");
        c.getTank().setFront(Direction.NORTH);
        c.getTank().setSignVisible(false);
        c.getTank().setOwner(p.getUUID());
        c.getTank().setWaterTemp(25F);
        c.getTank().setTargetTemp(25F);
        c.getTank().setWaterQuality(1F);
        c.markTankChanged();
        return c;
    }

    // ------------------------------------------------------------------ frame times

    private final List<Long> frames = new ArrayList<>();
    private boolean measuring;
    private long lastFrame;
    private final Consumer<RenderLevelStageEvent> frameHook = e -> {
        if (e.getStage() != RenderLevelStageEvent.Stage.AFTER_LEVEL || IrisCompat.renderingShadowPass()) return;
        long now = System.nanoTime();
        if (measuring && lastFrame != 0) frames.add(now - lastFrame);
        lastFrame = now;
    };

    private void waitReady(String what) {
        then(1, () -> waited = 0);
        then(1, new Runnable() {
            int calm;

            @Override
            public void run() {
                boolean ready = idle(denseRegion);
                calm = ready ? calm + 1 : 0;
                if (calm < 20 && waited++ < 2400) {
                    steps.addFirst(new Step(1, this));
                    return;
                }
                LOGGER.info("[smoketest] spark bench {} ready after {} ticks", what, waited);
                check(ready, what + ": the miniature is meshed");
            }
        });
    }

    private static boolean idle(int id) {
        try {
            Object r = Class.forName("org.overengineer.bettacraft.client.interior.ClientInteriorCache").getMethod("get", int.class).invoke(null, id);
            if (r == null) return false;
            Class<?> c = r.getClass();
            java.lang.reflect.Field meshes = c.getDeclaredField("meshes"), dirty = c.getDeclaredField("dirtyCells"), pending = c.getDeclaredField("pendingJobs");
            meshes.setAccessible(true);
            dirty.setAccessible(true);
            pending.setAccessible(true);
            return !((Map<?, ?>) meshes.get(r)).isEmpty() && ((java.util.Set<?>) dirty.get(r)).isEmpty() && pending.getInt(r) == 0;
        } catch (ReflectiveOperationException e) {
            return true;
        }
    }

    // ------------------------------------------------------------------ helpers

    private static String f3(double d) {
        return String.format(Locale.ROOT, "%.3f", d);
    }

    private static String f1(double d) {
        return String.format(Locale.ROOT, "%.1f", d);
    }

    private String oldPack;
    private boolean oldEnabled;

    private void iris(String pack, boolean enabled) {
        try {
            Class<?> c = Class.forName("net.irisshaders.iris.Iris");
            Object cfg = c.getMethod("getIrisConfig").invoke(null);
            if (oldPack == null) {
                Object name = cfg.getClass().getMethod("getShaderPackName").invoke(cfg);
                oldPack = name instanceof java.util.Optional<?> o ? o.map(String::valueOf).orElse("") : String.valueOf(name);
                oldEnabled = (boolean) cfg.getClass().getMethod("areShadersEnabled").invoke(cfg);
            }
            if (pack != null) cfg.getClass().getMethod("setShaderPackName", String.class).invoke(cfg, pack);
            cfg.getClass().getMethod("setShadersEnabled", boolean.class).invoke(cfg, enabled);
            cfg.getClass().getMethod("save").invoke(cfg);
            c.getMethod("reload").invoke(null);
            LOGGER.info("[smoketest] spark bench Iris pack {} ({})", pack, enabled);
        } catch (Throwable t) {
            LOGGER.warn("[smoketest] spark bench could not switch Iris to {}", pack, t);
        }
    }

    int problems() {
        return problems;
    }

    private void check(boolean ok, String what) {
        if (ok) return;
        problems++;
        LOGGER.error("[smoketest] spark bench FAIL: {}", what);
    }

    private void look(double x, double eyeY, double z, float yaw, float pitch) {
        server(p -> {
            if (InteriorManager.isInterior(p.level())) p.teleportTo(p.server.overworld(), x, eyeY - p.getEyeHeight(), z, yaw, pitch);
            else p.teleportTo(p.serverLevel(), x, eyeY - p.getEyeHeight(), z, yaw, pitch);
        });
    }

    private void expand(Runnable planner) {
        then(1, () -> {
            Deque<Step> rest = new ArrayDeque<>(steps);
            steps.clear();
            planner.run();
            steps.addAll(rest);
        });
    }

    private void then(int delay, Runnable action) {
        steps.add(new Step(delay, action));
    }

    boolean tick() {
        if (mc.player != null && !steps.isEmpty()) {
            mc.player.getAbilities().flying = true;
            mc.player.setDeltaMovement(Vec3.ZERO);
        }
        if (mc.screen instanceof net.minecraft.client.gui.screens.PauseScreen) mc.setScreen(null);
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
            LOGGER.error("[smoketest] spark bench FAIL: step threw", e);
        }
        return steps.isEmpty();
    }

    private void server(Consumer<ServerPlayer> action) {
        var server = mc.getSingleplayerServer();
        server.execute(() -> action.accept(server.getPlayerList().getPlayers().getFirst()));
    }

    private void shot(String name) {
        mc.getToasts().clear();
        Screenshot.grab(mc.gameDirectory, "bettacraft_sparkbench_" + TAG + "_" + name + ".png", mc.getMainRenderTarget(),
                c -> LOGGER.info("[smoketest] {}", c.getString()));
    }
}
