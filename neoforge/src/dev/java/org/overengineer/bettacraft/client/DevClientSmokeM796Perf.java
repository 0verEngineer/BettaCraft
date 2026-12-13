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
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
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
 *     <li><b>flush</b> (M79.7): the same views; per round one window each of: miniatures hidden, shown without the flush
 *     ({@code base}), shown with the flush before their draws ({@code flush}), hidden with the flush ({@code hiddenflush}), the
 *     order rotated every round. Cost = median over the rounds of (window - hidden window of the same round); the flush
 *     only acts with a shader pack. {@code m797flush_<tag>.tsv}.</li>
 *     <li><b>shadow</b> (M79.8): the same views and rounds with hidden, {@code base} (no voxel shadows) and {@code shadow} (the voxels
 *     in the Iris shadow pass); {@code m798shadow_<tag>.tsv} and before / after pictures.</li>
 *     <li><b>m0</b> (M79.11, step M0): where the voxel shadows' time goes and whether it reaches the frame. The same views and
 *     rounds with {@code hidden}, {@code base} (no voxel shadows), {@code shadow}, {@code s_setup} (only the layer setups and the
 *     applies, no bind or draw), {@code s_nodraw} (+ the binds), {@code s_spin} (base + a busy wait of {@code -Pm7911spin} µs,
 *     default 300, in the shadow hook) and {@code s_flush} (shadow + {@code glFlush} at its end, option A); per variant the
 *     shadow passes per frame and per pass the draws, quads, applies and render-thread time (setup/apply part and the rest).
 *     {@code -Pm7911variants=a,b,...} picks variants; {@code -Pm7911gpu=true} adds GPU timer queries around the stage of the
 *     voxel shadows in the shadow pass (a separate run: the queries act like a flush). {@code m7911m0_<tag>.tsv}.</li>
 *     <li><b>row</b>: each decorated tank of the bench row from the front (pictures only).</li>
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
            org.overengineer.bettacraft.client.DevHud.setHidden(mc, true);
            mc.options.framerateLimit().set(260);
            mc.options.enableVsync().set(false);
            mc.options.enableVsync().set(false);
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
            if (PARTS.contains("flush")) expand(this::flushBench);
            if (PARTS.contains("shadow")) expand(this::shadowBench);
            if (PARTS.contains("m0")) expand(this::m0Bench);
            if (PARTS.contains("row")) expand(this::rowViews);
            if (PARTS.contains("pictures")) expand(this::shadowPictures);
        }
        then(1, () -> {
            if (oldPack != null) iris(oldPack.isEmpty() ? null : oldPack, oldEnabled);
        });
        then(1, () -> {
            ClientEvents.RENDER_LEVEL.remove(frameHook);
            ClientEvents.RENDER_LEVEL.remove(beginHook);
            MiniatureRenderer.hiddenForTest = false;
            flushMode(0);
            shadowMode(0);
            m0Reset();
            writeTable();
            if (PARTS.contains("flush") || PARTS.contains("shadow")) writeFlushTable(tableName);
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

    // ------------------------------------------------------------------ the decorated row tanks one by one

    /** {@code -Pm796parts=row}: each decorated 6 x 4 x 4 tank of the bench row from the front, slightly from above (seed {@code 79610 + i}). */
    private void rowViews() {
        int[] row = benchTanks.get(1);
        then(1, () -> look(row[0] + 3, row[1] + 5.5, row[2] - 4.5, 0F, 26F));
        then(40, () -> {});
        waitReady("row", false);
        for (int i = 0; i < 4; i++) view("row" + i + "_seed" + (79610 + i), row[0] + i * 7 + 3, row[1] + 5.5, row[2] - 4.5, 0F, 26F);
    }

    // ------------------------------------------------------------------ M79.8 shadow pictures

    /**
     * {@code -Pm796parts=pictures}: the planted, decorated tank from the front and from above, each with no shadows of ours, with
     * the plant shadows only (the default) and with the plant and the voxel shadows ({@code m798_<view>_<case>}).
     */
    private void shadowPictures() {
        int[] t = benchTanks.get(2);
        then(1, () -> look(t[0] + 2, t[1] + 3.4, t[2] - 2.6, 0F, 32F));
        then(40, () -> {});
        waitReady("pictures", false);
        double[][] views = {{t[0] + 2, t[1] + 3.4, t[2] - 2.6, 0, 32}, {t[0] + 2, t[1] + 5.5, t[2] + 1.5, 0, 89.9}};
        String[] names = {"front", "above"};
        for (int v = 0; v < views.length; v++) {
            double[] w = views[v];
            String n = names[v];
            then(1, () -> look(w[0], w[1], w[2], (float) w[3], (float) w[4]));
            then(30, () -> {});
            then(1, () -> {
                org.overengineer.bettacraft.client.interior.PlantMeshRenderer.shadows = false;
                shadowMode(1);
            });
            then(12, () -> shot("m798_" + n + "_none"));
            then(1, () -> org.overengineer.bettacraft.client.interior.PlantMeshRenderer.shadows = true);
            then(12, () -> shot("m798_" + n + "_plants"));
            then(1, () -> shadowMode(2));
            then(12, () -> shot("m798_" + n + "_both"));
            then(1, () -> shadowMode(0));
        }
        then(1, () -> LOGGER.info("[smoketest] M79.8 shadow pictures: plant shadow passes {}, voxel shadow draws {}", plantShadowPasses(), stat("shadowVoxelDraws")));
    }

    // ------------------------------------------------------------------ M79.11 M0: where the voxel shadows' time goes

    private static final String[] M0_VARIANTS = System.getProperty("bettacraft.smoketest.m7911variants",
            "hidden,base,shadow,s_setup,s_nodraw,s_spin,s_flush").split(",");
    private static final boolean M0_GPU = Boolean.getBoolean("bettacraft.smoketest.m7911gpu");
    private static final long M0_SPIN = Long.getLong("bettacraft.smoketest.m7911spin", 300L) * 1000L;
    private static final String[] M0_STATS = {"shadowVoxelPasses", "shadowVoxelDraws", "shadowVoxelQuads", "shadowVoxelApplies", "shadowVoxelNanos",
            "shadowVoxelSetupNanos"};
    private final List<String> m0Table = new ArrayList<>();

    private void m0Bench() {
        int[] big = benchTanks.get(0);
        int[] row = benchTanks.get(1);
        m0Stretch("big_front", big[0] + big[3] / 2.0, big[1] + big[4] + 3, big[2] - 14, 0F, 22F);
        m0Stretch("big_above", big[0] + big[3] / 2.0, big[1] + big[4] + 22, big[2] + big[5] / 2.0 - 10, 0F, 62F);
        m0Stretch("big_far", big[0] + big[3] / 2.0, big[1] + big[4] + 8, big[2] - 44, 0F, 12F);
        m0Stretch("row_front", row[0] + 13, row[1] + 2.4, row[2] - 5, 0F, 18F);
    }

    private static void m0Apply(String v) {
        MiniatureRenderer.hiddenForTest = v.equals("hidden");
        flushMode(0);
        shadowMode(v.equals("hidden") || v.equals("base") || v.equals("s_spin") ? 1 : 2);
        setStatic("shadowBenchDraw", v.equals("s_setup") ? 2 : v.equals("s_nodraw") ? 1 : 0);
        setStatic("shadowBenchSpinNanos", v.equals("s_spin") ? M0_SPIN : 0L);
        setStatic("shadowBenchFlush", v.equals("s_flush"));
    }

    private static void m0Reset() {
        setStatic("shadowBenchDraw", 0);
        setStatic("shadowBenchSpinNanos", 0L);
        setStatic("shadowBenchFlush", false);
    }

    /** A static field of the miniature renderer by reflection (older jars lack the M0 hooks: then nothing happens). */
    private static void setStatic(String field, Object value) {
        try {
            MiniatureRenderer.class.getField(field).set(null, value);
        } catch (ReflectiveOperationException e) {
            // a version without the M79.11 hooks
        }
    }

    private void m0Stretch(String what, double x, double eyeY, double z, float yaw, float pitch) {
        then(1, () -> look(x, eyeY, z, yaw, pitch));
        then(60, () -> {});
        waitReady(what, false);
        then(40, () -> {});
        String[] vs = M0_VARIANTS;
        java.util.Map<String, List<double[]>> results = new java.util.LinkedHashMap<>();
        // per variant: the sums of the counters of M0_STATS over its windows, then the GPU time of the shadow stage and its queries
        java.util.Map<String, double[]> sums = new java.util.LinkedHashMap<>();
        for (String v : vs) {
            results.put(v, new ArrayList<>());
            sums.put(v, new double[M0_STATS.length + 2]);
        }
        double[] mark = new double[M0_STATS.length];
        for (int round = 0; round < ROUNDS; round++) {
            for (int k = 0; k < vs.length; k++) {
                String v = vs[(k + round) % vs.length];
                then(1, () -> m0Apply(v));
                then(6, () -> {
                    for (int i = 0; i < M0_STATS.length; i++) mark[i] = stat(M0_STATS[i]);
                    shadowGpuNanos = 0;
                    shadowGpuCount = 0;
                    frames.clear();
                    measuring = true;
                });
                then(FLUSH_WINDOW, () -> {
                    measuring = false;
                    results.get(v).add(new double[] {summary(frames)[0], frames.size()});
                    double[] s = sums.get(v);
                    for (int i = 0; i < M0_STATS.length; i++) s[i] += stat(M0_STATS[i]) - mark[i];
                    s[M0_STATS.length] += shadowGpuNanos;
                    s[M0_STATS.length + 1] += shadowGpuCount;
                });
            }
        }
        then(1, () -> {
            m0Apply("base");
            MiniatureRenderer.hiddenForTest = false;
            shadowMode(0);
            m0Reset();
            List<double[]> hidden = results.get("hidden");
            List<double[]> base = results.get("base");
            for (String v : vs) {
                List<double[]> ws = results.get(v);
                double[] dh = diffs(ws, hidden), db = diffs(ws, base);
                long n = ws.stream().mapToLong(w -> (long) w[1]).sum();
                double[] s = sums.get(v);
                double passes = s[0], perPass = Math.max(1, passes);
                double cpu = s[4] / perPass / 1e6, setup = s[5] / perPass / 1e6;
                double gpu = s[M0_STATS.length + 1] == 0 ? Double.NaN : s[M0_STATS.length] / s[M0_STATS.length + 1] / 1e6;
                m0Table.add(String.join("\t", TAG, packName, what, v, f3(median(ws, 0)), f3(dh[0]), f3(dh[1]), f3(dh[2]), f3(db[0]), f3(db[1]), f3(db[2]),
                        String.valueOf(n), f3(passes / Math.max(1, n)), f3(s[1] / perPass), f3(s[2] / perPass), f3(s[3] / perPass), f3(cpu), f3(setup),
                        f3(cpu - setup), f3(gpu)));
                LOGGER.info("[smoketest] M79.11 M0 {} {} {}: frame {} ms, cost vs hidden {} (IQR {}..{}), vs base {} (IQR {}..{}); per shadow pass {} draws, "
                                + "{} applies, CPU {} ms (setup/apply {} ms, rest {} ms), GPU {} ms; {} passes / {} frames", packName, what, v, f3(median(ws, 0)),
                        f3(dh[0]), f3(dh[1]), f3(dh[2]), f3(db[0]), f3(db[1]), f3(db[2]), f3(s[1] / perPass), f3(s[3] / perPass), f3(cpu), f3(setup),
                        f3(cpu - setup), f3(gpu), (long) passes, n);
            }
            writeM0Table();
        });
        then(5, () -> shot(what + "_m0"));
    }

    /** Median, first and third quartile of the per-round differences of two variants' windows (NaN without the other one). */
    private static double[] diffs(List<double[]> ws, List<double[]> other) {
        if (other == null || other.size() != ws.size() || ws.isEmpty()) return new double[] {Double.NaN, Double.NaN, Double.NaN};
        double[] d = new double[ws.size()];
        for (int r = 0; r < ws.size(); r++) d[r] = ws.get(r)[0] - other.get(r)[0];
        java.util.Arrays.sort(d);
        return new double[] {d[d.length / 2], d[d.length / 4], d[Math.min(d.length - 1, d.length * 3 / 4)]};
    }

    private void writeM0Table() {
        try {
            File f = new File(mc.gameDirectory, "m7911m0_" + TAG + ".tsv");
            List<String> lines = new ArrayList<>();
            lines.add("tag\tpack\tview\tvariant\tframe_ms\tcost_vs_hidden\tq1_h\tq3_h\tcost_vs_base\tq1_b\tq3_b\tframes\tpasses_per_frame"
                    + "\tdraws_per_pass\tquads_per_pass\tapplies_per_pass\tcpu_ms_per_pass\tsetup_ms_per_pass\trest_ms_per_pass\tgpu_ms_per_pass");
            lines.addAll(m0Table);
            Files.write(f.toPath(), lines, StandardCharsets.UTF_8);
        } catch (Exception e) {
            LOGGER.warn("[smoketest] M79.11 M0 table: {}", e.toString());
        }
    }

    // ------------------------------------------------------------------ M79.7 flush bench

    private static final String[] FLUSH_VARIANTS = {"hidden", "base", "flush", "hiddenflush"};
    private static final int FLUSH_WINDOW = Integer.getInteger("bettacraft.smoketest.m797window", 30);
    private final List<String> flushTable = new ArrayList<>();

    /** M79.8: hidden, shown without the voxel shadows, shown with them (the flush as the config says, on). */
    private void shadowBench() {
        variants = new String[] {"hidden", "base", "shadow"};
        apply = v -> {
            MiniatureRenderer.hiddenForTest = v.equals("hidden");
            flushMode(0);
            shadowMode(v.equals("shadow") ? 2 : 1);
        };
        tableName = "m798shadow_";
        flushViews();
    }

    private void flushBench() {
        variants = FLUSH_VARIANTS;
        apply = v -> {
            MiniatureRenderer.hiddenForTest = v.startsWith("hidden");
            flushMode(v.endsWith("flush") ? 2 : 1);
            shadowMode(1);
        };
        tableName = "m797flush_";
        flushViews();
    }

    private String[] variants = FLUSH_VARIANTS;
    private java.util.function.Consumer<String> apply = v -> {};
    private String tableName = "m797flush_";

    private void flushViews() {
        int[] big = benchTanks.get(0);
        int[] row = benchTanks.get(1);
        flushStretch("big_front", big[0] + big[3] / 2.0, big[1] + big[4] + 3, big[2] - 14, 0F, 22F);
        flushStretch("big_above", big[0] + big[3] / 2.0, big[1] + big[4] + 22, big[2] + big[5] / 2.0 - 10, 0F, 62F);
        flushStretch("big_far", big[0] + big[3] / 2.0, big[1] + big[4] + 8, big[2] - 44, 0F, 12F);
        flushStretch("row_front", row[0] + 13, row[1] + 2.4, row[2] - 5, 0F, 18F);
    }

    /** M79.7: {@code MiniatureRenderer.flushMode} (0 = as the client config says, 1 = off, 2 = on), by reflection (older jars lack it). */
    /** M79.8: the Iris shadow passes the plant leaves were drawn in ({@code PlantMeshRenderer.shadowPasses}; NaN without). */
    private static double plantShadowPasses() {
        try {
            return ((Number) Class.forName("org.overengineer.bettacraft.client.interior.PlantMeshRenderer").getField("shadowPasses").get(null)).doubleValue();
        } catch (ReflectiveOperationException e) {
            return Double.NaN;
        }
    }

    private static void shadowMode(int mode) {
        try {
            MiniatureRenderer.class.getField("shadowMode").setInt(null, mode);
        } catch (ReflectiveOperationException e) {
            // a version without the voxel shadows
        }
    }

    private static void flushMode(int mode) {
        try {
            MiniatureRenderer.class.getField("flushMode").setInt(null, mode);
        } catch (ReflectiveOperationException e) {
            // a version without the flush
        }
    }

    private void flushStretch(String what, double x, double eyeY, double z, float yaw, float pitch) {
        then(1, () -> look(x, eyeY, z, yaw, pitch));
        then(60, () -> {});
        waitReady(what, false);
        then(40, () -> {});
        String[] vs = variants;
        java.util.function.Consumer<String> ap = apply;
        String tn = tableName;
        java.util.Map<String, List<double[]>> results = new java.util.LinkedHashMap<>();
        for (String v : vs) results.put(v, new ArrayList<>());
        double[] flushMark = new double[1];
        double[] shadowMark = new double[4];
        then(1, () -> {
            flushMark[0] = stat("shaderFlushes");
            shadowMark[0] = stat("shadowVoxelDraws");
            shadowMark[1] = stat("shadowVoxelNanos");
            shadowMark[2] = stat("shadowVoxelQuads");
            shadowMark[3] = plantShadowPasses();
        });
        for (int round = 0; round < ROUNDS; round++) {
            for (int k = 0; k < vs.length; k++) {
                String v = vs[(k + round) % vs.length];
                then(1, () -> ap.accept(v));
                then(6, () -> {
                    frames.clear();
                    measuring = true;
                });
                then(FLUSH_WINDOW, () -> {
                    measuring = false;
                    results.get(v).add(new double[] {summary(frames)[0], frames.size()});
                });
            }
        }
        then(1, () -> {
            MiniatureRenderer.hiddenForTest = false;
            flushMode(0);
            shadowMode(0);
            List<double[]> hidden = results.get("hidden");
            double hiddenMs = median(hidden, 0);
            double flushes = stat("shaderFlushes") - flushMark[0];
            double sDraws = stat("shadowVoxelDraws") - shadowMark[0], sMs = (stat("shadowVoxelNanos") - shadowMark[1]) / 1e6;
            double sQuads = stat("shadowVoxelQuads") - shadowMark[2], plantPasses = plantShadowPasses() - shadowMark[3];
            for (String v : vs) {
                List<double[]> ws = results.get(v);
                double[] diffs = new double[ws.size()];
                for (int r = 0; r < ws.size(); r++) diffs[r] = ws.get(r)[0] - hidden.get(r)[0];
                java.util.Arrays.sort(diffs);
                double cost = diffs[diffs.length / 2], q1 = diffs[diffs.length / 4], q3 = diffs[Math.min(diffs.length - 1, diffs.length * 3 / 4)];
                long n = ws.stream().mapToLong(w -> (long) w[1]).sum();
                flushTable.add(String.join("\t", TAG, packName, what, v, f3(median(ws, 0)), f3(hiddenMs), f3(cost), f3(q1), f3(q3), String.valueOf(n),
                        String.valueOf((long) flushes), String.valueOf((long) sDraws), f3(sMs), String.valueOf((long) sQuads), String.valueOf((long) plantPasses)));
                LOGGER.info("[smoketest] M79.7 flush {} {} {}: frame {} ms, cost {} ms (IQR {}..{}) against hidden {} ms", packName, what, v,
                        f3(median(ws, 0)), f3(cost), f3(q1), f3(q3), f3(hiddenMs));
            }
            writeFlushTable(tn);
        });
        if (tn.startsWith("m798")) {
            // before / after pictures of the voxel shadows
            then(1, () -> shadowMode(1));
            then(8, () -> shot(what + "_noshadow"));
            then(1, () -> shadowMode(2));
            then(8, () -> shot(what + "_shadow"));
            then(1, () -> shadowMode(0));
        } else {
            then(5, () -> shot(what + "_flush"));
        } // a few frames later: the last window may have hidden the miniatures
    }

    private static double median(List<double[]> ws, int i) {
        double[] a = ws.stream().mapToDouble(w -> w[i]).sorted().toArray();
        return a.length == 0 ? Double.NaN : a[a.length / 2];
    }

    private void writeFlushTable(String name) {
        try {
            File f = new File(mc.gameDirectory, name + TAG + ".tsv");
            List<String> lines = new ArrayList<>();
            lines.add("tag\tpack\tview\tvariant\tframe_ms\thidden_ms\tcost_ms\tcost_q1\tcost_q3\tframes\tflushes\tshadow_voxel_draws\tshadow_voxel_cpu_ms\tshadow_voxel_quads\tplant_shadow_passes");
            lines.addAll(flushTable);
            Files.write(f.toPath(), lines, StandardCharsets.UTF_8);
        } catch (Exception e) {
            LOGGER.warn("[smoketest] M79.7 flush table: {}", e.toString());
        }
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
    /** M79.11 M0: the GPU time of the stage of the voxel shadows in the shadow pass (with {@code -Pm7911gpu=true}). */
    private long shadowGpuNanos, shadowGpuCount;
    private int activeShadowQuery;
    private final ArrayDeque<Integer> pendingShadowQueries = new ArrayDeque<>();

    private final Consumer<RenderLevelStageEvent> frameHook = e -> {
        RenderLevelStageEvent.Stage st = e.getStage();
        if (st == RenderLevelStageEvent.Stage.AFTER_CUTOUT_BLOCKS) {
            if (activeShadowQuery != 0) {
                org.lwjgl.opengl.GL15.glEndQuery(org.lwjgl.opengl.GL33.GL_TIME_ELAPSED);
                pendingShadowQueries.add(activeShadowQuery);
                activeShadowQuery = 0;
            }
            return;
        }
        if (st == RenderLevelStageEvent.Stage.AFTER_BLOCK_ENTITIES || st == RenderLevelStageEvent.Stage.AFTER_TRANSLUCENT_BLOCKS) {
            endQuery();
            return;
        }
        if (st != RenderLevelStageEvent.Stage.AFTER_LEVEL || IrisCompat.renderingShadowPass()) return;
        long now = System.nanoTime();
        if (measuring && lastFrame != 0) frames.add(now - lastFrame);
        lastFrame = now;
        // the finished queries of earlier frames (AFTER_LEVEL: the stage both loaders post once a frame)
        while (!pendingQueries.isEmpty()) {
            int id = pendingQueries.peek();
            if (org.lwjgl.opengl.GL15.glGetQueryObjecti(id, org.lwjgl.opengl.GL15.GL_QUERY_RESULT_AVAILABLE) == 0) break;
            pendingQueries.poll();
            long ns = org.lwjgl.opengl.GL33.glGetQueryObjecti64(id, org.lwjgl.opengl.GL15.GL_QUERY_RESULT);
            if (measuring) gpuNanos += ns;
            queryPool.add(id);
        }
        while (!pendingShadowQueries.isEmpty()) {
            int id = pendingShadowQueries.peek();
            if (org.lwjgl.opengl.GL15.glGetQueryObjecti(id, org.lwjgl.opengl.GL15.GL_QUERY_RESULT_AVAILABLE) == 0) break;
            pendingShadowQueries.poll();
            long ns = org.lwjgl.opengl.GL33.glGetQueryObjecti64(id, org.lwjgl.opengl.GL15.GL_QUERY_RESULT);
            if (measuring) {
                shadowGpuNanos += ns;
                shadowGpuCount++;
            }
            queryPool.add(id);
        }
        if (measuring) gpuFrames++;
    };
    /** Runs before the miniature renderer's own listener: starts a timer query around its pass. */
    private final Consumer<RenderLevelStageEvent> beginHook = e -> {
        RenderLevelStageEvent.Stage st = e.getStage();
        if (st == RenderLevelStageEvent.Stage.AFTER_CUTOUT_BLOCKS) {
            // M79.11 M0: a timer query around the voxel shadows (the stage's listeners) in the shadow pass
            if (!M0_GPU || activeShadowQuery != 0 || activeQuery != 0 || pendingShadowQueries.size() > 64 || !IrisCompat.renderingShadowPass()) return;
            Integer id = queryPool.poll();
            activeShadowQuery = id != null ? id : org.lwjgl.opengl.GL15.glGenQueries();
            org.lwjgl.opengl.GL15.glBeginQuery(org.lwjgl.opengl.GL33.GL_TIME_ELAPSED, activeShadowQuery);
            return;
        }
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
                Vec3 cam = mc.gameRenderer.mainCamera().position();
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
        ServerLevel level = p.level();
        ServerLevel in = InteriorManager.interiorLevel(p.level().getServer());
        level.getGameRules().set(net.minecraft.world.level.gamerules.GameRules.ADVANCE_TIME, false, level.getServer());
        org.overengineer.bettacraft.gametest.framework.DevTime.set(level, 6000);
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
            TankBlockEntity c = tank(level, p, boxBlocks(min, 3, 2, 3), min, Identifier.withDefaultNamespace((String) kinds[i][0]), (TankStyle) kinds[i][1],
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
        TankBlockEntity lc = tank(level, p, lblocks, lmin, Identifier.withDefaultNamespace("glass"), TankStyle.TEXTURED, 1.0F, "M796 inset L");
        InteriorRegion lr = InteriorManager.ensureRegion(level, lc);
        reg(lr, lmin, 4, 2, 4);
        insetTanks.add(new int[] {lmin.getX(), lmin.getY(), lmin.getZ(), 4, 2, 4});
        decorate(in, lr, RandomSource.create(7969), false);
        againstGlass(in, lr);

        // the bench: the biggest tank and a row of four
        BlockPos bmin = origin.offset(0, 1, 40);
        TankBlockEntity bc = tank(level, p, boxBlocks(bmin, 32, 8, 32), bmin, Identifier.withDefaultNamespace("glass"), TankStyle.CLEAN, 1.0F, "M796 bench big");
        InteriorRegion br = InteriorManager.ensureRegion(level, bc);
        reg(br, bmin, 32, 8, 32);
        benchTanks.add(new int[] {bmin.getX(), bmin.getY(), bmin.getZ(), 32, 8, 32});
        int bigBlocks = decorate(in, br, RandomSource.create(79600), true);
        BlockPos rmin = origin.offset(0, 1, 16);
        for (int i = 0; i < 4; i++) {
            BlockPos m = rmin.offset(i * 7, 0, 0);
            TankBlockEntity c = tank(level, p, boxBlocks(m, 6, 4, 4), m, Identifier.withDefaultNamespace("glass"), TankStyle.TEXTURED, 1.0F, "M796 bench row " + i);
            InteriorRegion r = InteriorManager.ensureRegion(level, c);
            reg(r, m, 6, 4, 4);
            decorate(in, r, RandomSource.create(79610 + i), true);
        }
        benchTanks.add(new int[] {rmin.getX(), rmin.getY(), rmin.getZ(), 27, 4, 4});
        // M79.8: a planted, decorated tank away from the bench views, for the pictures of the plant and voxel shadows (only for them:
        // the timed parts keep their scene)
        if (PARTS.contains("pictures")) buildPictureTank(level, p, in);
        built = true;
        LOGGER.info("[smoketest] M79.6 perf scene at {}: {} tanks, big tank region {} ({}x{}x{}, scale {}), {} interior blocks placed in it",
                origin, regionIds.size(), br.id(), br.sizeX(), br.sizeY(), br.sizeZ(), br.scale(), bigBlocks);
    }

    private void buildPictureTank(ServerLevel level, ServerPlayer p, ServerLevel in) {
        BlockPos pmin = origin.offset(-24, 1, 16);
        TankBlockEntity pc = tank(level, p, boxBlocks(pmin, 4, 3, 3), pmin, Identifier.withDefaultNamespace("glass"), TankStyle.CLEAN, 1.0F, "M798 shadows");
        InteriorRegion pr = InteriorManager.ensureRegion(level, pc);
        reg(pr, pmin, 4, 3, 3);
        decorate(in, pr, RandomSource.create(79612), true);
        org.overengineer.bettacraft.plants.PlantSpecies[] species = {org.overengineer.bettacraft.plants.PlantSpecies.VALLISNERIA,
                org.overengineer.bettacraft.plants.PlantSpecies.AMAZON_SWORD, org.overengineer.bettacraft.plants.PlantSpecies.ROTALA,
                org.overengineer.bettacraft.plants.PlantSpecies.JAVA_FERN};
        for (int k = 0; k < 10; k++) {
            int px = 6 + (k * 23) % 52, pz = 8 + (k * 17) % 34;
            int py = 0;
            while (py < pr.sizeY() && !in.getBlockState(pr.toWorld(px, py, pz)).isAir()) py++;
            var sp = species[k % species.length];
            org.overengineer.bettacraft.plants.InteriorPlants.plantAt(in, pr, sp, px, py, pz, sp.stages(), 79800 + k);
        }
        benchTanks.add(new int[] {pmin.getX(), pmin.getY(), pmin.getZ(), 4, 3, 3});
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

    private static TankBlockEntity tank(ServerLevel level, ServerPlayer p, List<BlockPos> blocks, BlockPos min, Identifier glassId, TankStyle style,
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

    private static int decorate(ServerLevel in, InteriorRegion r, RandomSource rand, boolean dense) {
        return org.overengineer.bettacraft.command.DevShowcaseM796Perf.decorate(in, r, rand, dense);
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
            if (InteriorManager.isInterior(p.level())) p.teleportTo(p.level().getServer().overworld(), x, eyeY - p.getEyeHeight(), z, java.util.Set.of(), yaw, pitch, false);
            else p.teleportTo(p.level(), x, eyeY - p.getEyeHeight(), z, java.util.Set.of(), yaw, pitch, false);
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
            LOGGER.error("[smoketest] M79.6 perf FAIL: step threw", e);
        }
        return steps.isEmpty();
    }

    private void server(Consumer<ServerPlayer> action) {
        var server = mc.getSingleplayerServer();
        server.execute(() -> action.accept(server.getPlayerList().getPlayers().getFirst()));
    }

    private void shot(String name) {
        mc.gui.toastManager().clear();
        Screenshot.grab(mc.gameDirectory, "bettacraft_m796perf_" + TAG + "_" + packName + "_" + name + ".png", mc.gameRenderer.mainRenderTarget(), 1, c -> LOGGER.info("[smoketest] {}", c.getString()));
    }
}
