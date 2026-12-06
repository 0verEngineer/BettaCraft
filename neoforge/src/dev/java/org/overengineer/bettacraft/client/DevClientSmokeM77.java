package org.overengineer.bettacraft.client;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.Locale;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Vector4f;
import org.overengineer.bettacraft.client.interior.IrisCompat;
import org.overengineer.bettacraft.client.interior.MiniaturePlants;
import org.overengineer.bettacraft.client.interior.PlantMeshRenderer;
import org.overengineer.bettacraft.client.interior.PlantStages;
import org.overengineer.bettacraft.equipment.TankLightBlock;
import org.overengineer.bettacraft.plants.InteriorPlant;
import org.overengineer.bettacraft.plants.InteriorPlants;
import org.overengineer.bettacraft.plants.PlantSpecies;
import org.overengineer.bettacraft.registry.ModBlocks;
import org.overengineer.bettacraft.tank.TankBlockEntity;
import org.overengineer.bettacraft.tank.TankInteractions;
import org.overengineer.bettacraft.tank.TankMultiblock;
import org.overengineer.bettacraft.tank.interior.InteriorManager;
import org.overengineer.bettacraft.tank.interior.InteriorRegion;
import org.overengineer.bettacraft.tank.interior.Substrate;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * M77 client smoke ({@code -Psmoketestm77}, NeoForge and Fabric, background window): the plant sway without the vertex budget.
 * Parts ({@code -Pm77parts=room,reef,inside,governor}, default all):
 * <ul>
 *     <li><b>room</b>: four 6x3x4 tanks densely planted with stem plants, swords and carpets (well over a million plant vertices
 *     within the sway distance of the camera). Over a stretch of frames: every plant in range has a fresh pose in every frame
 *     ({@code swayPlantsInRange == swayPlantsFresh}), no plant stands still nearer than a swaying one, no CPU plant vertices
 *     (main and shadow pass), the mean time of patching and uploading within 2 ms. Two guards on what is drawn: the positions
 *     of every moving plant read back from its GPU buffer change between 8 frames 3 ticks apart, and in 8 pictures the
 *     rectangle of every plant whose sway is over 1 px on screen changes more than in 8 pictures at rest (the water's own
 *     animation); a plant that fails is named.</li>
 *     <li><b>reef</b>: one tank full of corals (polyps, tentacles, discs), the same guards and times.</li>
 *     <li><b>inside</b>: in the reef tank's interior: no plant at rest ({@code interiorPlantsRest == 0}) and the time of the
 *     interior loop.</li>
 *     <li><b>governor</b>: the time budget at 0.5 ms (the governor slows every plant down, all stay fresh), then forced to its
 *     limit (stage 2): the sway distance shrinks, and no plant stands still that is nearer than a swaying one.</li>
 * </ul>
 * Everything of M77 is read by reflection, so the same scene runs on the code before M77 for the numbers to compare (its
 * guards then fail, which is the point). {@code -Pm77pack=none,<pack.zip>,...} runs every part once per pack (with {@code -Pshaders}).
 * Screenshots {@code bettacraft_m77_*}.
 */
final class DevClientSmokeM77 {
    private static final Logger LOGGER = LoggerFactory.getLogger("bettacraft/smoketest");
    private static final int SX = 6, SY = 3, SZ = 4, GAP = 2;
    private static final String PARTS = System.getProperty("bettacraft.smoketest.m77parts", "room,reef,inside,governor");
    private static final String PACK = System.getProperty("bettacraft.smoketest.m77pack", "");
    private static final int STRETCH = Integer.getInteger("bettacraft.smoketest.m77stretch", 200);
    private static final String STATS = "org.overengineer.bettacraft.client.interior.MiniatureStats";

    private record Step(int delay, Runnable action) {}

    private final Minecraft mc = Minecraft.getInstance();
    private final Deque<Step> steps = new ArrayDeque<>();
    /** The four room tanks (row 0: 0 and 1, row 1 behind: 2 and 3) and the reef tank. */
    private final BlockPos[] tanks = new BlockPos[5];
    private final InteriorRegion[] regions = new InteriorRegion[5];
    private int wait, problems, waited;
    private final boolean m77 = has("swayPlantsInRange");
    private String packName = "default";

    DevClientSmokeM77() {
        LOGGER.info("[smoketest] M77 scene, parts {}, code {}", PARTS, m77 ? "with the patched sway" : "before M77 (numbers only)");
        then(1, () -> server(this::build));
        then(1, () -> {
            mc.options.hideGui = true;
            // frame times need the frame rate uncapped
            mc.options.framerateLimit().set(260);
            mc.options.enableVsync().set(false);
            // 1.21.11: an unfocused client without input is held at 30 fps after a minute (AFK limit): only when minimized
            mc.options.inactivityFpsLimit().set(net.minecraft.client.InactivityFpsLimit.MINIMIZED);
        });
        // -Pm77pack=none,<pack.zip>,...: every part once per pack (one world, one run)
        for (String pk : PACK.isEmpty() ? new String[] {""} : PACK.split(",")) {
            String pack = pk.trim();
            if (!pack.isEmpty()) then(1, () -> iris(pack.equals("none") ? null : pack, !pack.equals("none")));
            then(60, () -> {
                packName = IrisCompat.shaderPackInUse() ? (pack.isEmpty() || pack.equals("none") ? "pack" : pack.replace(".zip", "")) : "none";
                LOGGER.info("[smoketest] M77 pack {}", packName);
            });
            if (PARTS.contains("room")) room();
            if (PARTS.contains("reef")) reef();
            if (PARTS.contains("inside")) inside();
            if (PARTS.contains("governor")) governor();
        }
        then(1, () -> {
            call("swayGovernorForTest", Double.NaN, Double.NaN, Double.NaN);
            PlantMeshRenderer.swayOffForTest = false;
        });
        then(1, () -> {
            if (oldPack != null) iris(oldPack.isEmpty() ? null : oldPack, oldEnabled);
        });
        then(5, () -> LOGGER.info("[smoketest] M77 done: {} problem(s)", problems));
    }

    // ------------------------------------------------------------------ parts

    private void room() {
        then(1, () -> roomCamera());
        waitReady(new int[] {0, 1, 2, 3}, "room");
        then(40, () -> {});
        stretch("room", true);
        guards("room");
    }

    private void reef() {
        then(1, () -> front(4, 2.5));
        waitReady(new int[] {4}, "reef");
        then(40, () -> {});
        stretch("reef", false);
        guards("reef");
    }

    private void inside() {
        then(1, () -> server(p -> {
            InteriorRegion r = regions[4];
            BlockPos at = r.toWorld(r.sizeX() / 2, 18, 6);
            p.teleportTo(InteriorManager.interiorLevel(p.level().getServer()), at.getX() + 0.5, at.getY(), at.getZ() + 0.5, java.util.Set.of(), 0F, 25F, false);
        }));
        then(300, () -> {});
        then(1, () -> mark());
        for (int i = 0; i < STRETCH; i++) then(1, () -> restMax = Math.max(restMax, (int) stat("interiorPlantsRest")));
        then(1, () -> {
            double frames = stat("frames") - mark[0];
            double interior = (stat("interiorNanosTotal") - markInterior) / Math.max(1, frames) / 1e6;
            LOGGER.info("[smoketest] M77 stretch inside pack {}: frames {}, fps {}, interior loop {} ms/frame, vertices {}, plants sway {} rest (max) {}, frame {}",
                    packName, (long) frames, mc.getFps(), f3(interior), (long) stat("interiorVerticesMain"), (long) stat("interiorPlantsSway"), restMax, frameStats());
            check(stat("interiorVerticesMain") > 0, "inside: plants drawn");
            check(restMax == 0, "inside: no plant at rest (interiorPlantsRest " + restMax + ")");
            shot("inside");
        });
    }

    private void governor() {
        then(1, () -> roomCamera());
        waitReady(new int[] {0, 1, 2, 3}, "governor");
        // stage 1: a tight budget slows every plant down, none goes stale
        then(1, () -> call("swayGovernorForTest", Double.NaN, Double.NaN, 0.5));
        then(300, () -> {});
        stretch("governor 0.5 ms", false);
        then(1, () -> {
            double g = stat("swayGovernor");
            LOGGER.info("[smoketest] M77 governor at 0.5 ms: g {}, range {}", f3(g), f3(stat("swayRangeFactor")));
            if (m77) check(g > 1, "governor: g grows over the budget (g " + g + ")");
        });
        // stage 2: every plant at the longest interval and still over the budget: the range shrinks from the far end
        then(1, () -> call("swayGovernorForTest", 256.0, Double.NaN, 0.001));
        then(300, () -> {});
        stretch("governor stage 2", false);
        then(1, () -> {
            double range = stat("swayRangeFactor");
            LOGGER.info("[smoketest] M77 governor stage 2: range {}, nearest still {} farthest moving {}", f3(range), f3(stat("swayNearestStill")),
                    f3(stat("swayFarthestMoving")));
            if (m77) {
                check(range < 1, "stage 2: the sway distance shrinks (range " + range + ")");
                check(stat("swayPlantsInRange") > 0, "stage 2: plants near the camera still sway");
            }
            shot("governor_stage2");
        });
        then(1, () -> call("swayGovernorForTest", Double.NaN, Double.NaN, Double.NaN));
    }

    // ------------------------------------------------------------------ measuring

    private final double[] mark = new double[11];
    private double markInterior;
    private int restMax, cpuMax, rangeMax, rangeVertsMax;

    private void mark() {
        String[] f = {"frames", "swayFrames", "swayFramesStale", "swayFramesOrder", "swayWorkNanosTotal", "swayNanosTotal", "miniatureNanosTotal", "swayUploadBytes",
                "swayUploadNanosTotal", "swayUploadBytesTotal", "swayVerticesUpdatedTotal"};
        for (int i = 0; i < f.length; i++) mark[i] = stat(f[i]);
        markInterior = stat("interiorNanosTotal");
        restMax = cpuMax = rangeMax = rangeVertsMax = 0;
        uploadSum = 0;
    }

    private double uploadSum;

    /** A stretch of {@link #STRETCH} ticks with the camera still: the per-frame guards and the times. */
    private void stretch(String what, boolean bigRoom) {
        then(1, this::mark);
        for (int i = 0; i < STRETCH; i++) {
            int tick = i;
            then(1, () -> {
                if (tick % 20 == 0) LOGGER.info("[smoketest] M77 governor {} tick {}: mean {} ms, this frame {} ms, g {}, range {}, below the longest interval {} of {}, interval max {}, this frame {} plants ({} fast) {} vertices",
                        what, tick, f3(stat("swayGovernorMeanNanos") / 1e6), f3((stat("swayPatchNanos") + stat("swayUploadNanos")) / 1e6), f3(stat("swayGovernor")),
                        f3(stat("swayRangeFactor")), (long) stat("swayNotAtMax"), (long) stat("swayPlantsInRange"), (long) stat("swayMaxInterval"),
                        (long) stat("swayPlantsUpdated"), (long) stat("swayFastPlants"), (long) stat("swayVerticesUpdated"));
                cpuMax = Math.max(cpuMax, (int) (stat("cpuPlantVerticesMain") + stat("cpuPlantVerticesShadow")));
                rangeMax = Math.max(rangeMax, (int) stat("swayPlantsInRange"));
                rangeVertsMax = Math.max(rangeVertsMax, (int) stat("swayVerticesInRange"));
            });
        }
        then(1, () -> {
            double frames = stat("frames") - mark[0];
            double swayFrames = stat("swayFrames") - mark[1];
            double stale = stat("swayFramesStale") - mark[2], order = stat("swayFramesOrder") - mark[3];
            double work = (stat("swayWorkNanosTotal") - mark[4]) / Math.max(1, swayFrames) / 1e6;
            double old = (stat("swayNanosTotal") - mark[5]) / Math.max(1, frames) / 1e6;
            double mini = (stat("miniatureNanosTotal") - mark[6]) / Math.max(1, frames) / 1e6;
            double up = (stat("swayUploadNanosTotal") - mark[8]) / Math.max(1, swayFrames) / 1e6;
            uploadSum = (stat("swayUploadBytesTotal") - mark[9]) / Math.max(1, swayFrames);
            double verts = (stat("swayVerticesUpdatedTotal") - mark[10]) / Math.max(1, swayFrames);
            LOGGER.info("[smoketest] M77 stretch {} pack {}: {} vertices written per frame, {} ns per vertex (patch and upload)", what, packName, (long) verts,
                    f3(verts > 0 ? (stat("swayWorkNanosTotal") - mark[4]) / Math.max(1, swayFrames) / verts : 0));
            LOGGER.info("[smoketest] M77 stretch {} pack {}: frames {}, fps {}, frame {}, sway time {} ms/frame (patch+upload {}, of it upload {}), miniature {} ms/frame, "
                            + "plants in range {} ({} vertices), fresh {}/{}, stale frames {}, order frames {}, cpu vertices {} (old path: {} swaying), "
                            + "upload {} MB/frame, g {}, range {}, interval max {}, oldest pose {} ms, templates {} MB, refused cells {}",
                    what, packName, (long) frames, mc.getFps(), frameStats(), f3(old), f3(work), f3(up), f3(mini), rangeMax, rangeVertsMax,
                    (long) stat("swayPlantsFresh"), (long) stat("swayPlantsInRange"), (long) stale, (long) order, cpuMax, (long) stat("cpuPlantVerticesMain"),
                    f3(uploadSum / 1e6), f3(stat("swayGovernor")), f3(stat("swayRangeFactor")), (long) stat("swayMaxInterval"),
                    f3(stat("swayMaxAgeNanos") / 1e6), f3(stat("swayTemplateBytes") / 1e6), (long) stat("swayBadCells"));
            if (!m77) return;
            check(swayFrames > 0, what + ": frames patched");
            check(stale == 0, what + ": in " + (long) stale + " of " + (long) swayFrames + " frames a plant in range had no fresh pose");
            check(order == 0, what + ": in " + (long) order + " frames a plant stood still nearer than a swaying one");
            check(cpuMax == 0, what + ": CPU plant vertices " + cpuMax);
            check(stat("swayBadCells") == 0, what + ": cells refused for patching " + (long) stat("swayBadCells"));
            if (bigRoom) {
                check(rangeVertsMax >= 1_000_000, what + ": at least a million plant vertices in sway range (" + rangeVertsMax + ")");
                check(work <= 2.0, what + ": patching and uploading " + f3(work) + " ms per frame (budget 2 ms)");
            }
        });
    }

    /**
     * The two pictures guards: the GPU buffers of the moving plants change between 8 frames 3 ticks apart; in 8 pictures the
     * rectangle of every plant whose sway is over 1 px changes more than in 8 pictures at rest.
     */
    private void guards(String what) {
        // 1.21.11: the pictures arrive in a callback (a frame or two later), copied out of the image (Shot)
        List<Shot> rest = java.util.Collections.synchronizedList(new ArrayList<>()), sway = java.util.Collections.synchronizedList(new ArrayList<>());
        List<double[]> sums = new ArrayList<>();
        List<Object[]> probes = new ArrayList<>();
        Matrix4f[] vp = new Matrix4f[1];
        Vec3[] cam = new Vec3[1];
        then(1, () -> PlantMeshRenderer.swayOffForTest = true);
        for (int i = 0; i < 8; i++) then(3, () -> grab(rest));
        then(1, () -> PlantMeshRenderer.swayOffForTest = false);
        then(10, () -> {});
        for (int i = 0; i < 8; i++) {
            int shot = i;
            then(3, () -> {
                grab(sway);
                List<Object[]> p = probes();
                if (shot == 0) {
                    probes.addAll(p);
                    Object m = call("swayViewProjection");
                    vp[0] = m instanceof Matrix4f mm ? mm : null;
                    cam[0] = mc.gameRenderer.getMainCamera().position();
                    shot(what + "_sway");
                }
                double[] s = new double[p.size()];
                for (int k = 0; k < s.length; k++) s[k] = p.get(k)[3] instanceof Double d ? d : Double.NaN;
                sums.add(s);
            });
        }
        then(5, () -> {
            try {
                if (!m77 || probes.isEmpty()) {
                    LOGGER.info("[smoketest] M77 guards {}: no probes ({})", what, m77 ? "no plant in the sway stage" : "code before M77");
                    if (m77) check(false, what + ": no plant probed");
                    return;
                }
                int moving = 0, still = 0, checkedPic = 0, failedPic = 0;
                List<String> stillNames = new ArrayList<>(), picNames = new ArrayList<>();
                check(rest.size() == 8 && sway.size() == 8, what + ": all 16 pictures arrived (" + rest.size() + " + " + sway.size() + ")");
                if (rest.isEmpty() || sway.isEmpty()) return;
                int w = sway.getFirst().width(), h = sway.getFirst().height();
                for (int k = 0; k < probes.size(); k++) {
                    Object[] pr = probes.get(k);
                    boolean moves = (Boolean) pr[4];
                    double amp = (Double) pr[2];
                    if (!moves) continue;
                    // the GPU buffer: the plant's positions differ between the frames
                    double min = Double.MAX_VALUE, max = -Double.MAX_VALUE;
                    for (double[] s : sums) {
                        if (k >= s.length || Double.isNaN(s[k])) continue;
                        min = Math.min(min, s[k]);
                        max = Math.max(max, s[k]);
                    }
                    moving++;
                    if (!(max - min > 1e-4)) {
                        still++;
                        if (stillNames.size() < 12) stillNames.add(pr[0] + "@" + f3((Double) pr[5]));
                    }
                    // the picture: only plants whose sway is over 1 px and whose rectangle is on screen
                    if (amp <= 1 || vp[0] == null) continue;
                    int[] rect = rect(vp[0], cam[0], (double[]) pr[1], w, h);
                    if (rect == null || (rect[2] - rect[0]) * (rect[3] - rect[1]) < 16) continue;
                    checkedPic++;
                    int atRest = changed(rest, rect), swaying = changed(sway, rect);
                    if (swaying <= atRest * 1.2 + 2) {
                        failedPic++;
                        if (picNames.size() < 12) picNames.add(pr[0] + " rest " + atRest + " sway " + swaying);
                    }
                }
                LOGGER.info("[smoketest] M77 guards {} pack {}: {} plants probed, {} moving, {} with an unchanged GPU buffer {}; pictures: {} plants over 1 px checked, {} unchanged {}",
                        what, packName, probes.size(), moving, still, stillNames, checkedPic, failedPic, picNames);
                check(moving > 0, what + ": moving plants");
                check(still == 0, what + ": moving plants whose GPU buffer stands still: " + stillNames);
                check(failedPic == 0, what + ": plants standing still in the pictures: " + picNames);
            } finally {
                rest.clear();
                sway.clear();
            }
        });
    }

    /** 1.21.11: a picture's pixels, copied in the screenshot callback. */
    private record Shot(int width, int height, int[] px) {
        int getPixel(int x, int y) {
            return px[y * width + x];
        }
    }

    /** A picture of the main target into {@code into} (1.21.11: it arrives in a callback, a frame or two later). */
    private void grab(List<Shot> into) {
        Screenshot.takeScreenshot(mc.getMainRenderTarget(), 1, img -> {
            int w = img.getWidth(), h = img.getHeight();
            int[] px = new int[w * h];
            for (int y = 0; y < h; y++) for (int x = 0; x < w; x++) px[y * w + x] = img.getPixel(x, y);
            into.add(new Shot(w, h, px));
        });
    }

    /** The screen rectangle of a world box (x0, y0, x1, y1 in pixels of the picture), or null when it is not in front of the camera. */
    private static int[] rect(Matrix4f vp, Vec3 cam, double[] b, int w, int h) {
        double x0 = Double.MAX_VALUE, y0 = Double.MAX_VALUE, x1 = -Double.MAX_VALUE, y1 = -Double.MAX_VALUE;
        for (int c = 0; c < 8; c++) {
            Vector4f v = new Vector4f((float) ((c & 1) == 0 ? b[0] - cam.x : b[3] - cam.x), (float) ((c & 2) == 0 ? b[1] - cam.y : b[4] - cam.y),
                    (float) ((c & 4) == 0 ? b[2] - cam.z : b[5] - cam.z), 1F);
            vp.transform(v);
            if (v.w <= 0.05F) return null;
            double sx = (v.x / v.w * 0.5 + 0.5) * w, sy = (1 - (v.y / v.w * 0.5 + 0.5)) * h;
            x0 = Math.min(x0, sx);
            y0 = Math.min(y0, sy);
            x1 = Math.max(x1, sx);
            y1 = Math.max(y1, sy);
        }
        int[] r = {(int) Math.max(0, x0), (int) Math.max(0, y0), (int) Math.min(w, x1), (int) Math.min(h, y1)};
        return r[2] > r[0] && r[3] > r[1] ? r : null;
    }

    /** The most pixels of the rectangle that differ clearly (a channel by more than 20) between the first picture and any other. */
    private static int changed(List<Shot> pics, int[] r) {
        Shot a = pics.getFirst();
        int best = 0;
        for (int i = 1; i < pics.size(); i++) {
            Shot b = pics.get(i);
            int n = 0;
            for (int y = r[1]; y < r[3]; y++) {
                for (int x = r[0]; x < r[2]; x++) {
                    int p = a.getPixel(x, y), q = b.getPixel(x, y);
                    if (Math.abs((p & 255) - (q & 255)) > 20 || Math.abs((p >> 8 & 255) - (q >> 8 & 255)) > 20 || Math.abs((p >> 16 & 255) - (q >> 16 & 255)) > 20) n++;
                }
            }
            best = Math.max(best, n);
        }
        return best;
    }

    /** Waits until the tanks' plants are in the sway stage (their buffers built), at most 1200 ticks. */
    private void waitReady(int[] which, String what) {
        then(1, () -> waited = 0);
        then(1, new Runnable() {
            @Override
            public void run() {
                boolean ready = true;
                for (int t : which) ready &= regions[t] != null && MiniaturePlants.stage(regions[t].id()) == PlantStages.SWAY;
                if (!ready && waited++ < 1200) {
                    steps.addFirst(new Step(1, this));
                    return;
                }
                LOGGER.info("[smoketest] M77 {} ready after {} ticks", what, waited);
                check(ready, what + ": the tanks reach the sway stage");
            }
        });
    }

    // ------------------------------------------------------------------ reflection (the scene also runs on the code before M77)

    private static boolean has(String field) {
        try {
            Class.forName(STATS).getField(field);
            return true;
        } catch (ReflectiveOperationException e) {
            return false;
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

    private static Object call(String method, Object... args) {
        for (var m : MiniaturePlants.class.getMethods()) {
            if (!m.getName().equals(method) || m.getParameterCount() != args.length) continue;
            try {
                return m.invoke(null, args);
            } catch (ReflectiveOperationException e) {
                LOGGER.warn("[smoketest] M77 {}: {}", method, e.toString());
                return null;
            }
        }
        return null;
    }

    @SuppressWarnings("unchecked")
    private static List<Object[]> probes() {
        Object o = call("swayProbes");
        return o instanceof List<?> l ? (List<Object[]>) l : List.of();
    }

    // ------------------------------------------------------------------ helpers

    private String frameStats() {
        long[] ft;
        try {
            net.minecraft.util.debugchart.LocalSampleLogger log = null;
            for (var f : net.minecraft.client.gui.components.DebugScreenOverlay.class.getDeclaredFields()) {
                if (f.getType() != net.minecraft.util.debugchart.LocalSampleLogger.class) continue;
                f.setAccessible(true);
                log = (net.minecraft.util.debugchart.LocalSampleLogger) f.get(mc.getDebugOverlay());
                break;
            }
            if (log == null) return "-";
            int n = Math.min(log.size(), Math.max(1, mc.getFps() * 5));
            ft = new long[n];
            for (int i = 0; i < n; i++) ft[i] = log.get(log.size() - n + i);
        } catch (ReflectiveOperationException | RuntimeException e) {
            return "-";
        }
        if (ft.length == 0) return "-";
        long[] s = ft.clone();
        java.util.Arrays.sort(s);
        double mean = java.util.Arrays.stream(s).average().orElse(0) / 1e6;
        return String.format(Locale.ROOT, "mean %.2f p99 %.2f max %.2f ms", mean, s[Math.min(s.length - 1, (int) (s.length * 0.99))] / 1e6, s[s.length - 1] / 1e6);
    }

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
            LOGGER.info("[smoketest] M77 Iris pack {} ({})", pack, enabled);
        } catch (Throwable t) {
            LOGGER.warn("[smoketest] M77 could not switch Iris to {}", pack, t);
        }
    }

    int problems() {
        return problems;
    }

    private void check(boolean ok, String what) {
        if (ok) return;
        problems++;
        LOGGER.error("[smoketest] M77 FAIL: {}", what);
    }

    // ------------------------------------------------------------------ camera

    /** In front of the room: before the gap between the two front tanks, above them, looking down over both rows. */
    private void roomCamera() {
        look(tanks[0].getX() + SX + GAP / 2.0, tanks[0].getY() + SY + 1.5, tanks[0].getZ() - 3.0, 0F, 30F);
    }

    /** In front of tank {@code t}, {@code d} blocks from its glass, at its middle height. */
    private void front(int t, double d) {
        look(tanks[t].getX() + SX / 2.0, tanks[t].getY() + 1.8, tanks[t].getZ() - d, 0F, 14F);
    }

    private void look(double x, double eyeY, double z, float yaw, float pitch) {
        server(p -> {
            if (InteriorManager.isInterior(p.level())) p.teleportTo(p.level().getServer().overworld(), x, eyeY - p.getEyeHeight(), z, java.util.Set.of(), yaw, pitch, false);
            else p.teleportTo(p.level(), x, eyeY - p.getEyeHeight(), z, java.util.Set.of(), yaw, pitch, false);
        });
    }

    // ------------------------------------------------------------------ the scene

    private TankBlockEntity tank(ServerLevel level, ServerPlayer p, BlockPos min, float salt) {
        List<BlockPos> blocks = new ArrayList<>();
        for (int y = 0; y < SY; y++) for (int z = 0; z < SZ; z++) for (int x = 0; x < SX; x++) blocks.add(min.offset(x, y, z));
        for (BlockPos pos : blocks) level.setBlockAndUpdate(pos, ModBlocks.TANK.get().defaultBlockState());
        for (BlockPos pos : blocks) TankMultiblock.onTankBlockAdded(level, pos, null);
        TankBlockEntity c = TankMultiblock.getController(level, min);
        TankInteractions.changeWater(level, c, (long) SX * SY * SZ * 1000, 0F);
        c.getTank().setFront(Direction.NORTH);
        c.getTank().setSignVisible(false);
        c.getTank().setOwner(p.getUUID());
        c.getTank().setWaterTemp(25F);
        c.getTank().setTargetTemp(25F);
        if (salt > 0) c.getTank().setSalinity(salt);
        c.markTankChanged();
        for (int z = 1; z < SZ; z += 2) {
            for (int x = 0; x < SX; x++) {
                level.setBlockAndUpdate(min.offset(x, SY, z), ModBlocks.TANK_LIGHT.get().defaultBlockState().setValue(TankLightBlock.AXIS, Direction.Axis.X)
                        .setValue(TankLightBlock.NEG, x > 0).setValue(TankLightBlock.POS, x < SX - 1).setValue(TankLightBlock.LIT, true)
                        .setValue(TankLightBlock.COLOR, DyeColor.WHITE));
            }
        }
        return c;
    }

    private static int topAt(ServerLevel in, InteriorRegion r, int x, int z) {
        int y = 0;
        while (y < r.sizeY() && !in.getBlockState(r.toWorld(x, y, z)).isAir() && !in.getBlockState(r.toWorld(x, y, z)).is(Blocks.WATER)) y++;
        return y;
    }

    private int planted, failed;

    private void plant(ServerLevel in, InteriorRegion r, PlantSpecies s, int x, int z, long seed) {
        InteriorPlant pl = InteriorPlants.plantAt(in, r, s, x, topAt(in, r, x, z), z, s.stages(), seed);
        if (pl == null) failed++;
        else planted++;
    }

    private void build(ServerPlayer p) {
        ServerLevel level = p.level();
        ServerLevel in = InteriorManager.interiorLevel(p.level().getServer());
        level.setDayTime(6000);
        BlockPos base = p.blockPosition().offset(-10, 2, 40);
        // the room: two rows of two tanks, the reef tank far to the side (out of the sway distance of the room's camera)
        tanks[0] = base;
        tanks[1] = base.offset(SX + GAP, 0, 0);
        tanks[2] = base.offset(0, 0, SZ + GAP);
        tanks[3] = base.offset(SX + GAP, 0, SZ + GAP);
        tanks[4] = base.offset(2 * (SX + GAP) + 24, 0, 0);
        for (int t = 0; t < 5; t++) {
            TankBlockEntity c = tank(level, p, tanks[t], t == 4 ? 35F : 0F);
            InteriorRegion r = InteriorManager.ensureRegion(level, c);
            regions[t] = r;
            var floor = t == 4 ? Blocks.SAND.defaultBlockState() : Blocks.DIRT.defaultBlockState();
            for (int x = 0; x < r.sizeX(); x++)
                for (int z = 0; z < r.sizeZ(); z++) Substrate.set(in, new BlockPos(r.originX() + x, InteriorRegion.FLOOR_Y, r.originZ() + z), floor, false);
        }
        long seed = 77100;
        PlantSpecies[] stems = {PlantSpecies.ROTALA_WALLICHII, PlantSpecies.LIMNOPHILA_SESSILIFLORA, PlantSpecies.MYRIOPHYLLUM_RED, PlantSpecies.ROTALA,
                PlantSpecies.LUDWIGIA, PlantSpecies.ROTALA_HRA, PlantSpecies.BACOPA_CAROLINIANA};
        PlantSpecies[] front = {PlantSpecies.HC_CUBA, PlantSpecies.MONTE_CARLO, PlantSpecies.CRYPT_GREEN, PlantSpecies.ANUBIAS_NANA};
        for (int t = 0; t < 4; t++) {
            InteriorRegion r = regions[t];
            int i = 0;
            for (int z = 4; z < r.sizeZ() - 2; z += 12) {
                for (int x = 4; x < r.sizeX() - 2; x += 11) {
                    // carpets and small plants in the front rows, stem plants (with a sword now and then) behind
                    PlantSpecies s = z < 10 ? front[i % front.length] : i % 9 == 4 ? PlantSpecies.AMAZON_SWORD : stems[i % stems.length];
                    plant(in, r, s, x + (z / 12 % 2) * 5, z, seed++);
                    i++;
                }
            }
        }
        PlantSpecies[] reef = {PlantSpecies.HAMMER_CORAL, PlantSpecies.ACROPORA, PlantSpecies.ZOANTHUS, PlantSpecies.GREEN_STAR_POLYPS,
                PlantSpecies.BUBBLE_TIP_ANEMONE, PlantSpecies.MUSHROOM_CORAL, PlantSpecies.LEATHER_CORAL, PlantSpecies.LOBOPHYLLIA};
        InteriorRegion rr = regions[4];
        int i = 0;
        for (int z = 5; z < rr.sizeZ() - 3; z += 9) {
            for (int x = 5; x < rr.sizeX() - 3; x += 9) plant(in, rr, reef[i++ % reef.length], x, z, seed++);
        }
        for (int t = 0; t < 5; t++) InteriorPlants.settleTint(level, TankMultiblock.getController(level, tanks[t]));
        int blocks = 0;
        for (InteriorRegion r : regions) blocks += r.plants().blocks();
        LOGGER.info("[smoketest] M77 scene at {}: {} plants planted ({} failed), {} plant blocks", base, planted, failed, blocks);
    }

    // ------------------------------------------------------------------ steps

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
            LOGGER.error("[smoketest] M77 FAIL: step threw", e);
        }
        return steps.isEmpty();
    }

    private void server(java.util.function.Consumer<ServerPlayer> action) {
        var server = mc.getSingleplayerServer();
        server.execute(() -> action.accept(server.getPlayerList().getPlayers().getFirst()));
    }

    private void shot(String name) {
        mc.getToastManager().clear();
        Screenshot.grab(mc.gameDirectory, "bettacraft_m77_" + name.replace(' ', '_') + "_" + packName + ".png", mc.getMainRenderTarget(), 1,
                c -> LOGGER.info("[smoketest] {}", c.getString()));
    }
}
