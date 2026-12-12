package org.overengineer.bettacraft.client;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.Locale;
import java.util.function.Consumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.overengineer.bettacraft.client.interior.IrisCompat;
import org.overengineer.bettacraft.client.interior.MiniatureRenderer;
import org.overengineer.bettacraft.platform.client.ClientEvents;
import org.overengineer.bettacraft.platform.client.RenderLevelStageEvent;
import org.overengineer.bettacraft.registry.ModBlocks;
import org.overengineer.bettacraft.tank.TankBlockEntity;
import org.overengineer.bettacraft.tank.TankInteractions;
import org.overengineer.bettacraft.tank.TankMultiblock;
import org.overengineer.bettacraft.tank.TankStyle;
import org.overengineer.bettacraft.tank.interior.InteriorManager;
import org.overengineer.bettacraft.tank.interior.InteriorRegion;
import org.overengineer.bettacraft.tank.interior.Substrate;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * M79.6 part "perf" client smoke ({@code -Psmoketestm796perf}, NeoForge and Fabric, background window). Parts
 * ({@code -Pm796parts=inset,bench}, default both):
 * <ul>
 *     <li><b>inset</b>: tanks of pink stained glass (textured), clear glass (clean), tinted glass and an L-shaped tank of vanilla
 *     glass, each with a mixed substrate and blocks standing against the glass; views from just above the rim at a corner
 *     (the user's screenshot), at the floor through the front glass and at a bottom corner. Pictures only (the substrate and
 *     the blocks must end at the inner face of the glass, like the water).</li>
 *     <li><b>bench</b>: the biggest tank (32 x 8 x 32, interior scale 8) with a big mixed substrate, substrate hills, trees,
 *     boulders, arches, walls, fences and lanterns, and a row of four 6 x 4 x 4 tanks decorated the same way. At every view
 *     the frame time with the miniatures and without them (their cost, GPU included), the render-thread time of the miniature
 *     passes and the cells rebuilt while measuring; {@code m796perf_<tag>.tsv} in the game directory.</li>
 * </ul>
 * Everything of M79.6 is read by reflection, so the same scene runs on 1.66.0 for the numbers to compare. {@code -Pm796packs=none,<pack.zip>,...}
 * runs the parts once per shader pack (with {@code -Pshaders}); {@code -Pm796tag=<name>} names the pictures and the table;
 * {@code -Pm796jfr=true} records a Java Flight Recording of the first bench stretch ({@code m796perf_<tag>.jfr}).
 * Screenshots {@code bettacraft_m796perf_<tag>_<pack>_<view>.png}.
 */
final class DevClientSmokeM796Perf {
    private static final Logger LOGGER = LoggerFactory.getLogger("bettacraft/smoketest");
    private static final String PARTS = System.getProperty("bettacraft.smoketest.m796parts", "inset,bench");
    private static final String PACKS = System.getProperty("bettacraft.smoketest.m796packs", "");
    private static final String TAG = System.getProperty("bettacraft.smoketest.m796tag", "run");
    private static final boolean JFR = Boolean.getBoolean("bettacraft.smoketest.m796jfr");
    private static final int STRETCH = Integer.getInteger("bettacraft.smoketest.m796stretch", 320);
    private static final String STATS = "org.overengineer.bettacraft.client.interior.MiniatureStats";

    private record Step(int delay, Runnable action) {}

    private final Minecraft mc = Minecraft.getInstance();
    private final Deque<Step> steps = new ArrayDeque<>();
    private int wait, problems, waited;
    private String packName = "default";
    private BlockPos origin;
    /** The inset tanks: min corner, size; the L tank's box. */
    private final List<int[]> insetTanks = new ArrayList<>();
    /** Bench: the big tank (index 0) and the row of four; min corner and size. */
    private final List<int[]> benchTanks = new ArrayList<>();
    private final List<Integer> regionIds = new ArrayList<>();
    /** Per region of {@link #regionIds}: the middle of its tank (x, y, z). */
    private final List<double[]> regionCentres = new ArrayList<>();
    private final List<String> table = new ArrayList<>();
    private boolean jfrDone;
    /** Set by the server thread when the scene is built (the lists above are complete then). */
    private volatile boolean built;

    DevClientSmokeM796Perf() {
        LOGGER.info("[smoketest] M79.6 perf scene, parts {}, tag {}", PARTS, TAG);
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
            mc.options.framerateLimit().set(260);
            mc.options.enableVsync().set(false);
            mc.getWindow().updateVsync(false);
            mc.options.fovEffectScale().set(0.0);
            mc.options.cloudStatus().set(net.minecraft.client.CloudStatus.OFF);
        });
        then(1, () -> {
            ClientEvents.RENDER_LEVEL.add(0, beginHook);
            ClientEvents.RENDER_LEVEL.add(frameHook);
        });
        for (String pk : PACKS.isEmpty() ? new String[] {""} : PACKS.split(",")) {
            String pack = pk.trim();
            if (!pack.isEmpty()) then(1, () -> iris(pack.equals("none") ? null : pack, !pack.equals("none")));
            then(80, () -> {
                packName = IrisCompat.shaderPackInUse() ? (pack.isEmpty() || pack.equals("none") ? "pack" : pack.replace(".zip", "")) : "none";
                LOGGER.info("[smoketest] M79.6 perf pack {}", packName);
            });
            if (PARTS.contains("inset")) expand(this::inset);
            if (PARTS.contains("bench")) expand(this::bench);
        }
        then(1, () -> {
            if (oldPack != null) iris(oldPack.isEmpty() ? null : oldPack, oldEnabled);
        });
        then(1, () -> {
            ClientEvents.RENDER_LEVEL.remove(frameHook);
            ClientEvents.RENDER_LEVEL.remove(beginHook);
            MiniatureRenderer.hiddenForTest = false;
            writeTable();
        });
        then(5, () -> LOGGER.info("[smoketest] M79.6 perf done: {} problem(s)", problems));
    }

    // ------------------------------------------------------------------ inset

    private void inset() {
        int[] first = insetTanks.get(0);
        then(1, () -> look(first[0] + 12, first[1] + 6, first[2] - 8, 0F, 30F));
        then(40, () -> {});
        waitReady("inset", true);
        String[] names = {"pink", "clean", "tinted", "lshape"};
        for (int i = 0; i < insetTanks.size(); i++) {
            int[] t = insetTanks.get(i);
            String n = names[i];
            double x0 = t[0], y0 = t[1], z0 = t[2], sx = t[3], sy = t[4], sz = t[5];
            // just above the north-west rim, looking down steeply along the west glass (the user's screenshot)
            view(n + "_rim", x0 + 0.35, y0 + sy + 0.45, z0 + 0.6, 150F, 70F);
            // above the middle of the north rim, looking down at the substrate along the north glass
            view(n + "_rim_north", x0 + sx / 2.0, y0 + sy + 0.5, z0 - 0.1, 0F, 75F);
            // straight down onto the north rim from 0.35 above it (the edge line, the glass plane and where the substrate starts)
            view(n + "_rim_down", x0 + sx / 2.0, y0 + sy + 0.35, z0 + 0.01, 0F, 89.9F);
            // straight down onto the north-west corner
            view(n + "_corner_down", x0 + 0.05, y0 + sy + 0.45, z0 + 0.05, 0F, 89.9F);
            // in front of the north glass at the floor, looking at the bottom edge
            view(n + "_floor", x0 + sx / 2.0, y0 + 0.35, z0 - 0.9, 0F, 12F);
            // the north-west bottom corner from outside
            view(n + "_corner", x0 - 0.7, y0 + 0.5, z0 - 0.7, -45F, 22F);
            // the whole tank from above at an angle
            view(n + "_top", x0 + sx / 2.0, y0 + sy + 2.2, z0 - 1.6, 0F, 50F);
        }
    }

    private void view(String name, double x, double eyeY, double z, float yaw, float pitch) {
        then(1, () -> look(x, eyeY, z, yaw, pitch));
        then(12, () -> shot(name));
    }

    // ------------------------------------------------------------------ bench

    private void bench() {
        int[] big = benchTanks.get(0);
        int[] row = benchTanks.get(1);
        // the big tank: from the front (all of it), from above, from far away; the row: from the front at a player's distance
        stretch("big_front", big[0] + big[3] / 2.0, big[1] + big[4] + 3, big[2] - 14, 0F, 22F);
        stretch("big_above", big[0] + big[3] / 2.0, big[1] + big[4] + 22, big[2] + big[5] / 2.0 - 10, 0F, 62F);
        stretch("big_far", big[0] + big[3] / 2.0, big[1] + big[4] + 8, big[2] - 44, 0F, 12F);
        stretch("row_front", row[0] + 13, row[1] + 2.4, row[2] - 5, 0F, 18F);
    }

    /**
     * At the view: {@link #ROUNDS} rounds of {@link #STRETCH} / {@link #ROUNDS} ticks with the miniatures and as many without them,
     * alternating (the machine's load drifts; the pairs cancel it). Per round the mean frame time; the cost is the median of the
     * differences of the pairs. The GPU time of the miniature passes comes from timer queries around them.
     */
    private void stretch(String what, double x, double eyeY, double z, float yaw, float pitch) {
        then(1, () -> look(x, eyeY, z, yaw, pitch));
        then(60, () -> {});
        waitReady(what, false);
        then(40, () -> {});
        double[] mark = new double[4];
        List<double[]> pairs = new ArrayList<>();
        List<Long> allShown = new ArrayList<>();
        long[] gpu = new long[2];
        then(1, () -> {
            mark[0] = stat("frames");
            mark[1] = stat("miniatureNanosTotal");
            mark[2] = stat("cellsUploaded");
            mark[3] = stat("uploadNanosTotal");
            gpuNanos = 0;
            gpuFrames = 0;
            if (JFR && !jfrDone) jfr(true);
        });
        int window = Math.max(10, STRETCH / ROUNDS);
        for (int i = 0; i < ROUNDS; i++) {
            double[] pair = new double[2];
            then(1, () -> {
                MiniatureRenderer.hiddenForTest = false;
                frames.clear();
                measuring = true;
            });
            then(window, () -> {
                measuring = false;
                pair[0] = summary(frames)[0];
                allShown.addAll(frames);
                gpu[0] += gpuNanos;
                gpu[1] += gpuFrames;
                gpuNanos = 0;
                gpuFrames = 0;
                MiniatureRenderer.hiddenForTest = true;
            });
            then(5, () -> {
                frames.clear();
                measuring = true;
            });
            then(window, () -> {
                measuring = false;
                pair[1] = summary(frames)[0];
                pairs.add(pair);
                MiniatureRenderer.hiddenForTest = false;
            });
            then(5, () -> {});
        }
        then(1, () -> {
            if (JFR && !jfrDone) {
                jfr(false);
                jfrDone = true;
            }
            double n = Math.max(1, stat("frames") - mark[0]);
            double mini = (stat("miniatureNanosTotal") - mark[1]) / n / 1e6;
            double cells = stat("cellsUploaded") - mark[2];
            double upload = (stat("uploadNanosTotal") - mark[3]) / n / 1e6;
            double[] diffs = pairs.stream().mapToDouble(pp -> pp[0] - pp[1]).sorted().toArray();
            double cost = diffs.length == 0 ? Double.NaN : diffs[diffs.length / 2];
            double shown = pairs.stream().mapToDouble(pp -> pp[0]).average().orElse(Double.NaN);
            double hidden = pairs.stream().mapToDouble(pp -> pp[1]).average().orElse(Double.NaN);
            double gpuMs = gpu[1] == 0 ? Double.NaN : gpu[0] / (double) gpu[1] / 1e6;
            double[] s = summary(allShown);
            LOGGER.info("[smoketest] M79.6 perf {} {}: frame {} ms with, {} ms without the miniatures (p99 with {} ms); cost {} ms (median of {} pairs); "
                            + "GPU of the miniature passes {} ms/frame; render thread {} ms/frame, uploads {} ms/frame, cells rebuilt {}",
                    packName, what, f3(shown), f3(hidden), f3(s[2]), f3(cost), diffs.length, f3(gpuMs), f3(mini), f3(upload), Double.isNaN(cells) ? "-" : (long) cells);
            table.add(String.join("\t", TAG, packName, what, f3(shown), f3(hidden), f3(s[2]), f3(cost), f3(gpuMs), f3(mini), f3(upload),
                    Double.isNaN(cells) ? "-" : String.valueOf((long) cells)));
            shot(what);
        });
    }

    // ------------------------------------------------------------------ frame times and GPU timer queries

    private static final int ROUNDS = Integer.getInteger("bettacraft.smoketest.m796rounds", 8);
    private volatile boolean measuring;
    private final List<Long> frames = new ArrayList<>();
    private long lastFrame;
    private long gpuNanos, gpuFrames;
    private final ArrayDeque<Integer> queryPool = new ArrayDeque<>();
    private final ArrayDeque<Integer> pendingQueries = new ArrayDeque<>();
    private int activeQuery;
    private final Consumer<RenderLevelStageEvent> frameHook = e -> {
        RenderLevelStageEvent.Stage st = e.getStage();
        if (st == RenderLevelStageEvent.Stage.AFTER_BLOCK_ENTITIES || st == RenderLevelStageEvent.Stage.AFTER_TRANSLUCENT_BLOCKS) {
            endQuery();
            return;
        }
        if (st != RenderLevelStageEvent.Stage.AFTER_SKY || IrisCompat.renderingShadowPass()) return;
        long now = System.nanoTime();
        if (measuring && lastFrame != 0) frames.add(now - lastFrame);
        lastFrame = now;
        // the finished queries of earlier frames
        while (!pendingQueries.isEmpty()) {
            int id = pendingQueries.peek();
            if (org.lwjgl.opengl.GL15.glGetQueryObjecti(id, org.lwjgl.opengl.GL15.GL_QUERY_RESULT_AVAILABLE) == 0) break;
            pendingQueries.poll();
            long ns = org.lwjgl.opengl.GL33.glGetQueryObjecti64(id, org.lwjgl.opengl.GL15.GL_QUERY_RESULT);
            if (measuring) gpuNanos += ns;
            queryPool.add(id);
        }
        if (measuring) gpuFrames++;
    };
    /** Runs before the miniature renderer's own listener: starts a timer query around its pass. */
    private final Consumer<RenderLevelStageEvent> beginHook = e -> {
        RenderLevelStageEvent.Stage st = e.getStage();
        if (st != RenderLevelStageEvent.Stage.AFTER_BLOCK_ENTITIES && st != RenderLevelStageEvent.Stage.AFTER_TRANSLUCENT_BLOCKS) return;
        if (activeQuery != 0 || pendingQueries.size() > 64) return;
        Integer id = queryPool.poll();
        activeQuery = id != null ? id : org.lwjgl.opengl.GL15.glGenQueries();
        org.lwjgl.opengl.GL15.glBeginQuery(org.lwjgl.opengl.GL33.GL_TIME_ELAPSED, activeQuery);
    };

    private void endQuery() {
        if (activeQuery == 0) return;
        org.lwjgl.opengl.GL15.glEndQuery(org.lwjgl.opengl.GL33.GL_TIME_ELAPSED);
        pendingQueries.add(activeQuery);
        activeQuery = 0;
    }

    /** mean, p50, p99, max in ms. */
    private static double[] summary(List<Long> list) {
        if (list.isEmpty()) return new double[] {Double.NaN, Double.NaN, Double.NaN, Double.NaN};
        long[] s = list.stream().mapToLong(Long::longValue).sorted().toArray();
        double mean = java.util.Arrays.stream(s).average().orElse(0) / 1e6;
        return new double[] {mean, s[s.length / 2] / 1e6, s[Math.min(s.length - 1, (int) (s.length * 0.99))] / 1e6, s[s.length - 1] / 1e6};
    }

    private void writeTable() {
        try {
            File f = new File(mc.gameDirectory, "m796perf_" + TAG + ".tsv");
            List<String> lines = new ArrayList<>();
            lines.add("tag\tpack\tview\tframe_with_ms\tframe_without_ms\tp99_with_ms\tcost_ms\tgpu_ms\trender_thread_ms\tupload_ms\tcells_rebuilt");
            lines.addAll(table);
            Files.write(f.toPath(), lines, StandardCharsets.UTF_8);
            LOGGER.info("[smoketest] M79.6 perf table {}", f.getAbsolutePath());
        } catch (Exception e) {
            LOGGER.warn("[smoketest] M79.6 perf table: {}", e.toString());
        }
    }

    private Object recording;

    private void jfr(boolean start) {
        try {
            if (start) {
                Class<?> conf = Class.forName("jdk.jfr.Configuration");
                Object c = conf.getMethod("getConfiguration", String.class).invoke(null, "profile");
                Class<?> rec = Class.forName("jdk.jfr.Recording");
                recording = rec.getConstructor(conf).newInstance(c);
                rec.getMethod("start").invoke(recording);
                LOGGER.info("[smoketest] M79.6 perf JFR started");
            } else if (recording != null) {
                Class<?> rec = recording.getClass();
                rec.getMethod("stop").invoke(recording);
                File f = new File(mc.gameDirectory, "m796perf_" + TAG + ".jfr");
                rec.getMethod("dump", java.nio.file.Path.class).invoke(recording, f.toPath());
                rec.getMethod("close").invoke(recording);
                LOGGER.info("[smoketest] M79.6 perf JFR {}", f.getAbsolutePath());
            }
        } catch (Throwable t) {
            LOGGER.warn("[smoketest] M79.6 perf JFR: {}", t.toString());
        }
    }

    // ------------------------------------------------------------------ readiness (reflection: the scene runs on 1.66.0 too)

    /** Waits until every miniature of the scene is meshed and nothing is rebuilt any more (at most 2400 ticks). */
    private void waitReady(String what, boolean inset) {
        then(1, () -> waited = 0);
        then(1, new Runnable() {
            int calm;

            @Override
            public void run() {
                // the tanks within the miniature distance of the camera (the others are not meshed)
                boolean ready = !regionIds.isEmpty();
                Vec3 cam = mc.gameRenderer.getMainCamera().getPosition();
                int near = 0;
                for (int i = 0; i < regionIds.size(); i++) {
                    double[] c = regionCentres.get(i);
                    if (cam.distanceToSqr(c[0], c[1], c[2]) >= 56 * 56) continue;
                    near++;
                    ready &= idle(regionIds.get(i));
                }
                ready &= near > 0;
                calm = ready ? calm + 1 : 0;
                if (calm < 20 && waited++ < 2400) {
                    steps.addFirst(new Step(1, this));
                    return;
                }
                LOGGER.info("[smoketest] M79.6 perf {} ready after {} ticks", what, waited);
                check(ready, what + ": the miniatures are meshed");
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
            return !((java.util.Map<?, ?>) meshes.get(r)).isEmpty() && ((java.util.Set<?>) dirty.get(r)).isEmpty() && pending.getInt(r) == 0;
        } catch (ReflectiveOperationException e) {
            return true;
        }
    }

    private static double stat(String field) {
        try {
            Object o = Class.forName(STATS).getField(field).get(null);
            return o instanceof Number n ? n.doubleValue() : Double.NaN;
        } catch (ReflectiveOperationException e) {
            return Double.NaN;
        }
    }

    // ------------------------------------------------------------------ the scene

    private void build(ServerPlayer p) {
        ServerLevel level = p.serverLevel();
        ServerLevel in = InteriorManager.interiorLevel(p.server);
        level.getGameRules().getRule(net.minecraft.world.level.GameRules.RULE_DAYLIGHT).set(false, level.getServer());
        level.setDayTime(6000);
        DevClientWorldTour.clearWeather(level);
        origin = p.blockPosition().offset(-30, 0, 60);
        // one stone floor under everything, cleared above (first: it must not clear the tanks)
        floor(level, origin.offset(-6, 0, -12), 50, 100);
        // the inset tanks: 3 x 2 x 3, 6 blocks apart, on a stone floor
        Object[][] kinds = {
                {"pink_stained_glass", TankStyle.TEXTURED, 0.0F},
                {"glass", TankStyle.CLEAN, 0.6F},
                {"tinted_glass", TankStyle.TEXTURED, 1.0F},
        };
        for (int i = 0; i < kinds.length; i++) {
            BlockPos min = origin.offset(i * 7, 1, 0);
            TankBlockEntity c = tank(level, p, boxBlocks(min, 3, 2, 3), min, ResourceLocation.withDefaultNamespace((String) kinds[i][0]), (TankStyle) kinds[i][1],
                    (float) kinds[i][2], "M796 inset " + kinds[i][0]);
            InteriorRegion r = InteriorManager.ensureRegion(level, c);
            reg(r, min, 3, 2, 3);
            insetTanks.add(new int[] {min.getX(), min.getY(), min.getZ(), 3, 2, 3});
            decorate(in, r, RandomSource.create(7960 + i), false);
            againstGlass(in, r);
        }
        // a free shape: an L of vanilla glass (4 x 2 x 4 box without its north-east 2 x 2 quarter)
        BlockPos lmin = origin.offset(kinds.length * 7, 1, 0);
        List<BlockPos> lblocks = new ArrayList<>();
        for (BlockPos b : boxBlocks(lmin, 4, 2, 4)) if (!(b.getX() - lmin.getX() >= 2 && b.getZ() - lmin.getZ() < 2)) lblocks.add(b);
        TankBlockEntity lc = tank(level, p, lblocks, lmin, ResourceLocation.withDefaultNamespace("glass"), TankStyle.TEXTURED, 1.0F, "M796 inset L");
        InteriorRegion lr = InteriorManager.ensureRegion(level, lc);
        reg(lr, lmin, 4, 2, 4);
        insetTanks.add(new int[] {lmin.getX(), lmin.getY(), lmin.getZ(), 4, 2, 4});
        decorate(in, lr, RandomSource.create(7969), false);
        againstGlass(in, lr);

        // the bench: the biggest tank and a row of four
        BlockPos bmin = origin.offset(0, 1, 40);
        TankBlockEntity bc = tank(level, p, boxBlocks(bmin, 32, 8, 32), bmin, ResourceLocation.withDefaultNamespace("glass"), TankStyle.CLEAN, 1.0F, "M796 bench big");
        InteriorRegion br = InteriorManager.ensureRegion(level, bc);
        reg(br, bmin, 32, 8, 32);
        benchTanks.add(new int[] {bmin.getX(), bmin.getY(), bmin.getZ(), 32, 8, 32});
        int bigBlocks = decorate(in, br, RandomSource.create(79600), true);
        BlockPos rmin = origin.offset(0, 1, 16);
        for (int i = 0; i < 4; i++) {
            BlockPos m = rmin.offset(i * 7, 0, 0);
            TankBlockEntity c = tank(level, p, boxBlocks(m, 6, 4, 4), m, ResourceLocation.withDefaultNamespace("glass"), TankStyle.TEXTURED, 1.0F, "M796 bench row " + i);
            InteriorRegion r = InteriorManager.ensureRegion(level, c);
            reg(r, m, 6, 4, 4);
            decorate(in, r, RandomSource.create(79610 + i), true);
        }
        benchTanks.add(new int[] {rmin.getX(), rmin.getY(), rmin.getZ(), 27, 4, 4});
        built = true;
        LOGGER.info("[smoketest] M79.6 perf scene at {}: {} tanks, big tank region {} ({}x{}x{}, scale {}), {} interior blocks placed in it",
                origin, regionIds.size(), br.id(), br.sizeX(), br.sizeY(), br.sizeZ(), br.scale(), bigBlocks);
    }

    private void reg(InteriorRegion r, BlockPos min, int sx, int sy, int sz) {
        regionIds.add(r.id());
        regionCentres.add(new double[] {min.getX() + sx / 2.0, min.getY() + sy / 2.0, min.getZ() + sz / 2.0});
    }

    private static List<BlockPos> boxBlocks(BlockPos min, int sx, int sy, int sz) {
        List<BlockPos> out = new ArrayList<>();
        for (int y = 0; y < sy; y++) for (int z = 0; z < sz; z++) for (int x = 0; x < sx; x++) out.add(min.offset(x, y, z));
        return out;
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

    private static TankBlockEntity tank(ServerLevel level, ServerPlayer p, List<BlockPos> blocks, BlockPos min, ResourceLocation glassId, TankStyle style,
                                        float fill, String name) {
        for (BlockPos pos : blocks) {
            level.setBlockAndUpdate(pos, ModBlocks.TANK.get().defaultBlockState());
            if (level.getBlockEntity(pos) instanceof TankBlockEntity be) {
                be.setGlassId(glassId);
                be.setStyle(style);
            }
        }
        for (BlockPos pos : blocks) TankMultiblock.onTankBlockAdded(level, pos, null);
        TankBlockEntity c = TankMultiblock.getController(level, min);
        TankInteractions.changeWater(level, c, (long) (blocks.size() * 1000L * fill), 0F);
        c.getTank().setName(name);
        c.getTank().setFront(Direction.NORTH);
        c.getTank().setSignVisible(false);
        c.getTank().setOwner(p.getUUID());
        c.getTank().setWaterTemp(25F);
        c.getTank().setTargetTemp(25F);
        c.markTankChanged();
        return c;
    }

    private static final BlockState[] SUBSTRATES = {
            Blocks.SAND.defaultBlockState(), Blocks.GRAVEL.defaultBlockState(), Blocks.COARSE_DIRT.defaultBlockState(), Blocks.DIRT.defaultBlockState(),
            Blocks.RED_SAND.defaultBlockState(), Blocks.CLAY.defaultBlockState(), Blocks.MOSS_BLOCK.defaultBlockState(), Blocks.ROOTED_DIRT.defaultBlockState(),
    };

    /** A patchy value from cell hashes (smooth patches of {@code size} blocks). */
    private static int patch(int x, int z, int size, long seed) {
        long h = (Math.floorDiv(x, size) * 73856093L) ^ (Math.floorDiv(z, size) * 19349663L) ^ seed;
        h = h * 0x9E3779B97F4A7C15L;
        return (int) ((h >>> 33) & 0x7FFFFFFF);
    }

    /**
     * Fills a region: a mixed substrate on the whole floor, substrate hills ({@code dense}: also trees, boulders, an arch, walls,
     * fences and lanterns). Returns the interior blocks placed above the floor.
     */
    private static int decorate(ServerLevel in, InteriorRegion r, RandomSource rand, boolean dense) {
        int sx = r.sizeX(), sy = r.sizeY(), sz = r.sizeZ();
        long seed = rand.nextLong();
        int blocks = 0;
        for (int x = 0; x < sx; x++)
            for (int z = 0; z < sz; z++) {
                // patches of 6..12 blocks with a ragged border
                int jx = x + (patch(x, z, 3, seed + 1) % 5) - 2, jz = z + (patch(x, z, 3, seed + 2) % 5) - 2;
                BlockState s = SUBSTRATES[patch(jx, jz, 9, seed) % SUBSTRATES.length];
                BlockPos fp = new BlockPos(r.originX() + x, InteriorRegion.FLOOR_Y, r.originZ() + z);
                if (!Substrate.isFloor(in.getBlockState(fp))) continue; // a free shape's wall
                Substrate.set(in, fp, s, false);
                if (!dense) continue;
                // hills: up to 5 blocks of the same substrate
                double hv = Math.sin(x * 0.07 + seed % 7) * Math.cos(z * 0.05 + seed % 5) + Math.sin((x + z) * 0.11) * 0.4;
                int h = (int) Math.max(0, Math.min(5, hv * 4));
                for (int y = 0; y < h; y++) {
                    in.setBlock(r.toWorld(x, y, z), s, 2);
                    blocks++;
                }
            }
        if (!dense) return blocks;
        int area = sx * sz;
        // trees
        BlockState[][] woods = {
                {Blocks.OAK_LOG.defaultBlockState(), Blocks.OAK_LEAVES.defaultBlockState()},
                {Blocks.SPRUCE_LOG.defaultBlockState(), Blocks.SPRUCE_LEAVES.defaultBlockState()},
                {Blocks.BIRCH_LOG.defaultBlockState(), Blocks.BIRCH_LEAVES.defaultBlockState()},
                {Blocks.JUNGLE_LOG.defaultBlockState(), Blocks.JUNGLE_LEAVES.defaultBlockState()},
                {Blocks.MANGROVE_ROOTS.defaultBlockState(), Blocks.AZALEA_LEAVES.defaultBlockState()},
        };
        int trees = Math.max(2, area / 1300);
        for (int t = 0; t < trees; t++) {
            int x = 6 + rand.nextInt(Math.max(1, sx - 12)), z = 6 + rand.nextInt(Math.max(1, sz - 12));
            BlockState[] w = woods[rand.nextInt(woods.length)];
            int height = Math.min(sy - 8, 12 + rand.nextInt(14));
            int radius = 3 + rand.nextInt(3);
            for (int y = 0; y < height; y++) {
                in.setBlock(r.toWorld(x, y, z), w[0], 2);
                if (y < 3) { // flared roots
                    for (Direction d : Direction.Plane.HORIZONTAL) if (rand.nextInt(3) == 0) in.setBlock(r.toWorld(x + d.getStepX(), y, z + d.getStepZ()), w[0], 2);
                }
                blocks++;
            }
            BlockState leaves = w[1].hasProperty(LeavesBlock.PERSISTENT) ? w[1].setValue(LeavesBlock.PERSISTENT, true) : w[1];
            int cy = height - 1;
            for (int dx = -radius; dx <= radius; dx++)
                for (int dy = -radius; dy <= radius; dy++)
                    for (int dz = -radius; dz <= radius; dz++) {
                        if (dx * dx + dy * dy * 2 + dz * dz > radius * radius + rand.nextInt(3)) continue;
                        int lx = x + dx, ly = cy + dy, lz = z + dz;
                        if (lx < 0 || lz < 0 || lx >= sx || lz >= sz || ly < 0 || ly >= sy) continue;
                        if (dx == 0 && dz == 0 && dy <= 0) continue;
                        in.setBlock(r.toWorld(lx, ly, lz), leaves, 2);
                        blocks++;
                    }
        }
        // boulders
        BlockState[] stones = {Blocks.ANDESITE.defaultBlockState(), Blocks.MOSSY_COBBLESTONE.defaultBlockState(), Blocks.STONE.defaultBlockState(),
                Blocks.TUFF.defaultBlockState(), Blocks.DEEPSLATE.defaultBlockState(), Blocks.CALCITE.defaultBlockState()};
        int boulders = Math.max(3, area / 1200);
        for (int b = 0; b < boulders; b++) {
            int x = 4 + rand.nextInt(Math.max(1, sx - 8)), z = 4 + rand.nextInt(Math.max(1, sz - 8));
            int rad = 2 + rand.nextInt(3);
            for (int dx = -rad; dx <= rad; dx++)
                for (int dy = 0; dy <= rad; dy++)
                    for (int dz = -rad; dz <= rad; dz++) {
                        if (dx * dx + dy * dy * 2 + dz * dz > rad * rad) continue;
                        int lx = x + dx, lz = z + dz;
                        if (lx < 0 || lz < 0 || lx >= sx || lz >= sz || dy >= sy) continue;
                        in.setBlock(r.toWorld(lx, dy, lz), stones[Math.floorMod(b + dx + dz, stones.length)], 2);
                        blocks++;
                    }
        }
        // decoration: walls, fences, stairs, slabs, lanterns, flower pots, chains, candles
        BlockState[] deco = {Blocks.COBBLESTONE_WALL.defaultBlockState(), Blocks.OAK_FENCE.defaultBlockState(), Blocks.STONE_BRICK_STAIRS.defaultBlockState(),
                Blocks.MOSSY_STONE_BRICK_SLAB.defaultBlockState(), Blocks.LANTERN.defaultBlockState(), Blocks.FLOWER_POT.defaultBlockState(),
                Blocks.POTTED_FERN.defaultBlockState(), Blocks.CHAIN.defaultBlockState(), Blocks.CANDLE.defaultBlockState(), Blocks.BRICK_WALL.defaultBlockState(),
                Blocks.SPRUCE_FENCE.defaultBlockState(), Blocks.POLISHED_ANDESITE_STAIRS.defaultBlockState(), Blocks.BAMBOO_MOSAIC.defaultBlockState()};
        int pieces = Math.max(20, area / 40);
        for (int d = 0; d < pieces; d++) {
            int x = 1 + rand.nextInt(Math.max(1, sx - 2)), z = 1 + rand.nextInt(Math.max(1, sz - 2));
            BlockState s = deco[rand.nextInt(deco.length)];
            int h = 1 + rand.nextInt(4);
            int y0 = 0;
            while (y0 < sy - 1 && !in.getBlockState(r.toWorld(x, y0, z)).isAir() && !in.getBlockState(r.toWorld(x, y0, z)).is(Blocks.WATER)) y0++;
            for (int y = y0; y < Math.min(sy, y0 + h); y++) {
                in.setBlock(r.toWorld(x, y, z), s, 2);
                blocks++;
            }
        }
        // an arch of stone bricks across the middle
        int ax = sx / 2, az = sz / 3, span = Math.max(6, sx / 4), ah = Math.min(sy - 4, span);
        for (int i = -span; i <= span; i++)
            for (int t = 0; t < 2; t++) {
                int y = (int) Math.round(Math.sqrt(Math.max(0, span * span - i * i)) * ah / span);
                for (int yy = Math.max(0, y - 2); yy <= y; yy++) {
                    if (ax + i < 0 || ax + i >= sx || yy >= sy) continue;
                    in.setBlock(r.toWorld(ax + i, yy, az + t), (i + yy) % 3 == 0 ? Blocks.MOSSY_STONE_BRICKS.defaultBlockState() : Blocks.STONE_BRICKS.defaultBlockState(), 2);
                    blocks++;
                }
            }
        return blocks;
    }

    /** Blocks standing inside against the glass: a stone brick wall along the north glass, a log column in the north-west corner. */
    private static void againstGlass(ServerLevel in, InteriorRegion r) {
        for (int x = 4; x < Math.min(r.sizeX(), 20); x++)
            for (int y = 0; y < 6; y++) in.setBlock(r.toWorld(x, y, 0), Blocks.STONE_BRICKS.defaultBlockState(), 2);
        for (int y = 0; y < 14; y++) in.setBlock(r.toWorld(0, y, 0), Blocks.OAK_LOG.defaultBlockState(), 2);
        for (int z = 6; z < Math.min(r.sizeZ(), 22); z++)
            for (int y = 0; y < 3; y++) in.setBlock(r.toWorld(0, y, z), Blocks.MOSSY_COBBLESTONE.defaultBlockState(), 2);
    }

    // ------------------------------------------------------------------ helpers

    private static String f3(double d) {
        return String.format(Locale.ROOT, "%.3f", d);
    }

    private String oldPack;
    private boolean oldEnabled;

    /** Switches Iris (when installed) to a pack; the first call remembers the old settings. */
    private void iris(String pack, boolean enabled) {
        Class<?> c;
        try {
            c = Class.forName("net.irisshaders.iris.Iris");
        } catch (Throwable t) {
            return;
        }
        try {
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
            LOGGER.info("[smoketest] M79.6 perf Iris pack {} ({})", pack, enabled);
        } catch (Throwable t) {
            LOGGER.warn("[smoketest] M79.6 perf could not switch Iris to {}", pack, t);
        }
    }

    int problems() {
        return problems;
    }

    private void check(boolean ok, String what) {
        if (ok) return;
        problems++;
        LOGGER.error("[smoketest] M79.6 perf FAIL: {}", what);
    }

    private void look(double x, double eyeY, double z, float yaw, float pitch) {
        server(p -> {
            if (InteriorManager.isInterior(p.level())) p.teleportTo(p.server.overworld(), x, eyeY - p.getEyeHeight(), z, yaw, pitch);
            else p.teleportTo(p.serverLevel(), x, eyeY - p.getEyeHeight(), z, yaw, pitch);
        });
    }

    /** A step that plans its steps when it runs (the scene's tanks exist only then), in front of the steps still waiting. */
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
            LOGGER.error("[smoketest] M79.6 perf FAIL: step threw", e);
        }
        return steps.isEmpty();
    }

    private void server(Consumer<ServerPlayer> action) {
        var server = mc.getSingleplayerServer();
        server.execute(() -> action.accept(server.getPlayerList().getPlayers().getFirst()));
    }

    private void shot(String name) {
        mc.getToasts().clear();
        Screenshot.grab(mc.gameDirectory, "bettacraft_m796perf_" + TAG + "_" + packName + "_" + name + ".png", mc.getMainRenderTarget(),
                c -> LOGGER.info("[smoketest] {}", c.getString()));
    }
}
