package org.overengineer.bettacraft.client;

import java.awt.image.BufferedImage;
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
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import org.overengineer.bettacraft.client.interior.IrisCompat;
import org.overengineer.bettacraft.client.render.CritterRenderer;
import org.overengineer.bettacraft.command.DevShowcaseM801;
import org.overengineer.bettacraft.critters.Critter;
import org.overengineer.bettacraft.critters.CritterGenes;
import org.overengineer.bettacraft.critters.CritterSpecies;
import org.overengineer.bettacraft.critters.TankCritters;
import org.overengineer.bettacraft.critters.TankTerrain;
import org.overengineer.bettacraft.platform.client.ClientEvents;
import org.overengineer.bettacraft.platform.client.RenderLevelStageEvent;
import org.overengineer.bettacraft.registry.ModBlocks;
import org.overengineer.bettacraft.tank.TankBlockEntity;
import org.overengineer.bettacraft.tank.TankData;
import org.overengineer.bettacraft.tank.TankInteractions;
import org.overengineer.bettacraft.tank.TankMultiblock;
import org.overengineer.bettacraft.tank.TankStyle;
import org.overengineer.bettacraft.tank.interior.InteriorManager;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * M80.9 client smoke ({@code -Psmoketestm809}, NeoForge and Fabric, background window): the critters of a tank beyond the detail
 * distance as one mesh on the graphics card ({@code render.critterMesh}). Parts ({@code -Pm809parts=...}, default
 * {@code bench,compare,frames}):
 * <ul>
 *     <li><b>bench</b>: the dense tank of M80.1 ({@link DevShowcaseM801#fillDense}, 140 critters) from in front of it (4.5 blocks: every
 *     animal within the detail distance, nothing for the mesh), from 16 and 24 blocks, and from in front with
 *     {@code render.critterDetailDistance} 4; rounds of three windows (mesh on, mesh off = the code before M80.9, no critters; the
 *     order rotating), per view the median frame time, the critters' render-thread time per frame and the mesh's own counters
 *     (rebuilds, uploads, plan and draw time, worker time per build) ({@code m809perf_<tag>.tsv}).</li>
 *     <li><b>compare</b>: the ticks frozen and {@code render.critterDetailDistance} at 1 (every animal in the mesh), the close-up tank with
 *     one animal of every model and the dense tank pictured with the mesh off and on: the share of differing pixels, the pairs with
 *     their difference ({@code screenshots/m809_compare_*.png}); a tank at rest is not rebuilt.</li>
 *     <li><b>frames</b>: the ticks running, the dense tank from 16 blocks zoomed in, 48 consecutive frames with the mesh on and off (strips
 *     {@code screenshots/m809_frames_*.png}); per frame the largest step of an animal on screen and how far a meshed one lags behind
 *     where it is (in pixels of a 1080p screen at 70 degrees): the mesh must not make them jump.</li>
 * </ul>
 * The mesh option is set by reflection: on the code before M80.9 the scene measures the animals one by one only.
 * {@code -Pm809packs=none,<pack.zip>,...} runs the parts once per shader pack (with {@code -Pshaders}).
 */
final class DevClientSmokeM809 {
    private static final Logger LOGGER = LoggerFactory.getLogger("bettacraft/smoketest");
    private static final String PARTS = System.getProperty("bettacraft.smoketest.m809parts", "bench,compare,frames");
    private static final String PACKS = System.getProperty("bettacraft.smoketest.m809packs", "");
    private static final String TAG = System.getProperty("bettacraft.smoketest.m809tag", "run");
    private static final int ROUNDS = Integer.getInteger("bettacraft.smoketest.m809rounds", 6);
    private static final int WINDOW = Integer.getInteger("bettacraft.smoketest.m809window", 40);
    private static final String CLIENT_CONFIG = "org.overengineer.bettacraft.config.ClientConfig";

    private record Step(int delay, Runnable action) {}

    private final Minecraft mc = Minecraft.getInstance();
    private final Deque<Step> steps = new ArrayDeque<>();
    private int wait, problems, waited;
    private String packName = "default";
    private BlockPos origin;
    /** The dense tank, the close-up tank (min corner, size). */
    private int[] dense, closeup, pool;
    private int denseRegion = -1;
    private int critterCount;
    private final List<String> table = new ArrayList<>(), compareRows = new ArrayList<>(), frameRows = new ArrayList<>();
    private volatile boolean built;
    private Object meshBefore;
    private int tankDetailBefore = -1, detailBefore = 12, fovBefore = 70;

    DevClientSmokeM809() {
        LOGGER.info("[smoketest] M80.9 scene, parts {}, tag {}, critterMesh {}", PARTS, TAG, configValue("CRITTER_MESH"));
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
            mc.options.fovEffectScale().set(0.0);
            mc.options.cloudStatus().set(net.minecraft.client.CloudStatus.OFF);
            fovBefore = mc.options.fov().get();
            ClientEvents.RENDER_LEVEL.add(frameHook);
            meshBefore = configValue("CRITTER_MESH");
            Object td = configValue("TANK_DETAIL_DISTANCE");
            tankDetailBefore = td instanceof Integer i ? i : 48;
            Object dd = configValue("CRITTER_DETAIL_DISTANCE");
            detailBefore = dd instanceof Integer i ? i : 12;
        });
        for (String pk : PACKS.isEmpty() ? new String[] {""} : PACKS.split(",")) {
            String pack = pk.trim();
            if (!pack.isEmpty()) then(1, () -> iris(pack.equals("none") ? null : pack, !pack.equals("none")));
            then(80, () -> {
                packName = IrisCompat.shaderPackInUse() ? (pack.isEmpty() || pack.equals("none") ? "pack" : pack.replace(".zip", "")) : "none";
                LOGGER.info("[smoketest] M80.9 pack {}", packName);
            });
            if (PARTS.contains("bench")) expand(this::bench);
            if (PARTS.contains("compare")) expand(this::compare);
            if (PARTS.contains("frames")) expand(this::frames);
        }
        then(1, () -> {
            if (oldPack != null) iris(oldPack.isEmpty() ? null : oldPack, oldEnabled);
        });
        then(1, () -> {
            ClientEvents.RENDER_LEVEL.remove(frameHook);
            CritterRenderer.hiddenForTest = false;
            restore();
            server(p -> p.level().getServer().tickRateManager().setFrozen(false));
            write("m809perf_", "tag\tpack\tview\tvariant\tframe_ms\tcritter_thread_ms\tcritter_cost_ms\tdirect_per_frame\tmeshed_per_frame\tbuilds_per_s\tuploads_per_s"
                    + "\tplan_ms_per_frame\tupload_ms_per_frame\tdraw_ms_per_frame\tdraws_per_frame\tworker_ms_per_build\tvertices_per_build", table);
            write("m809compare_", "tag\tpack\tview\tdiffering_share\tdiffering_pixels\tnoise_share\tbuilds_at_rest", compareRows);
            write("m809frames_", "tag\tpack\tvariant\tframes\tfps\tmax_step_px\tp95_step_px\tmax_lag_px\tp95_lag_px\tmeshed_per_frame\tbuilds", frameRows);
        });
        then(5, () -> LOGGER.info("[smoketest] M80.9 done: {} problem(s)", problems));
    }

    private void restore() {
        if (meshBefore != null) setConfig("CRITTER_MESH", meshBefore);
        setConfig("TANK_DETAIL_DISTANCE", tankDetailBefore);
        setConfig("CRITTER_DETAIL_DISTANCE", detailBefore);
        mc.options.fov().set(fovBefore);
        setStatic("trackForTest", false);
    }

    private boolean hasMesh() {
        return configField("CRITTER_MESH") != null;
    }

    private void mesh(boolean on) {
        if (hasMesh()) setConfig("CRITTER_MESH", enumValue("CRITTER_MESH", on ? "ON" : "OFF"));
    }

    // ------------------------------------------------------------------ bench

    private void bench() {
        double cx = dense[0] + dense[3] / 2.0, cy = dense[1] + dense[4] / 2.0;
        stretch("front", cx, cy + 0.4, dense[2] - 4.5, 0F, 8F, -1);
        stretch("mid16", cx, cy + 1.5, dense[2] - 16, 0F, 5F, -1);
        stretch("room24", cx, cy + 2.5, dense[2] - 24, 0F, 6F, -1);
        stretch("front_detail4", cx, cy + 0.4, dense[2] - 4.5, 0F, 8F, 4);
    }

    /** One view: rounds of the windows mesh on, mesh off and no critters (the order rotating). {@code detail}: critterDetailDistance for it. */
    private void stretch(String what, double x, double eyeY, double z, float yaw, float pitch, int detail) {
        String[] variants = hasMesh() ? new String[] {"mesh", "direct", "nocrit"} : new String[] {"direct", "nocrit"};
        then(1, () -> {
            if (detail > 0) setConfig("CRITTER_DETAIL_DISTANCE", detail);
            look(x, eyeY, z, yaw, pitch);
        });
        then(60, () -> {});
        waitReady(what, denseRegion);
        then(40, () -> {});
        java.util.Map<String, List<Double>> frameMs = new java.util.HashMap<>();
        java.util.Map<String, double[]> sums = new java.util.HashMap<>();
        for (String v : variants) {
            frameMs.put(v, new ArrayList<>());
            sums.put(v, new double[16]);
        }
        for (int round = 0; round < ROUNDS; round++) {
            for (int k = 0; k < variants.length; k++) {
                String v = variants[(k + round) % variants.length];
                double[] mark = new double[16];
                then(1, () -> {
                    CritterRenderer.hiddenForTest = v.equals("nocrit");
                    if (!v.equals("nocrit")) mesh(v.equals("mesh"));
                });
                then(8, () -> {
                    frames.clear();
                    counters(mark);
                    measuring = true;
                });
                then(WINDOW, () -> {
                    measuring = false;
                    frameMs.get(v).add(mean(frames));
                    double[] now = new double[16];
                    counters(now);
                    double[] s = sums.get(v);
                    for (int i = 0; i < 15; i++) s[i] += now[i] - mark[i];
                    s[15] += frames.size();
                });
            }
        }
        then(1, () -> {
            CritterRenderer.hiddenForTest = false;
            mesh(true);
            double nocrit = median(frameMs.get("nocrit"));
            for (String v : variants) {
                if (v.equals("nocrit")) continue;
                double[] s = sums.get(v);
                double fr = Math.max(1, s[15]), sec = fr / Math.max(1, 1000.0 / Math.max(0.001, median(frameMs.get(v))));
                double frame = median(frameMs.get(v));
                double builds = Math.max(1, s[3]);
                String row = String.join("\t", TAG, packName, what, v, f3(frame), f3(s[0] / fr / 1e6), f3(frame - nocrit), f1(s[1] / fr), f1(s[2] / fr),
                        f1(s[3] / Math.max(0.001, sec)), f1(s[4] / Math.max(0.001, sec)), f3(s[5] / fr / 1e6), f3(s[6] / fr / 1e6), f3(s[7] / fr / 1e6), f1(s[8] / fr),
                        f3(s[9] / builds / 1e6), f1(s[10] / builds));
                table.add(row);
                LOGGER.info("[smoketest] M80.9 bench {} {} {}: frame {} ms (no critters {}), critters {} ms render thread; per frame {} one by one, {} from the mesh; "
                                + "{} rebuilds/s, plan {} ms, upload {} ms, draw {} ms per frame; worker {} ms and {} vertices per build", packName, what, v, f3(frame),
                        f3(nocrit), f3(s[0] / fr / 1e6), f1(s[1] / fr), f1(s[2] / fr), f1(s[3] / Math.max(0.001, sec)), f3(s[5] / fr / 1e6), f3(s[6] / fr / 1e6),
                        f3(s[7] / fr / 1e6), f3(s[9] / builds / 1e6), f1(s[10] / builds));
                if (v.equals("mesh") && (what.startsWith("mid") || what.startsWith("room"))) {
                    check(s[2] / fr > critterCount * 0.5, what + ": too few critters from the mesh (" + f1(s[2] / fr) + " of " + critterCount + ")");
                }
                if (v.equals("mesh") && what.equals("front")) check(s[2] / fr < 1, "front: critters within the detail distance drawn from the mesh (" + f1(s[2] / fr) + ")");
            }
            shot("bench_" + what);
            if (detail > 0) setConfig("CRITTER_DETAIL_DISTANCE", detailBefore);
        });
    }

    /**
     * The counters of a window: [0] critter render-thread ns, [1] drawn one by one, [2] drawn from the mesh, [3] rebuilds, [4] uploads,
     * [5] plan ns, [6] upload ns, [7] draw ns, [8] mesh draws, [9] worker ns, [10] vertices written.
     */
    private static void counters(double[] c) {
        c[0] = CritterRenderer.nanosTotal;
        c[1] = counter(CritterRenderer.class, "shownTotal");
        c[2] = meshCounter("meshAnimalsTotal");
        c[3] = meshCounter("buildsTotal");
        c[4] = meshCounter("uploadsTotal");
        c[5] = meshCounter("planNanosTotal");
        c[6] = meshCounter("uploadNanosTotal");
        c[7] = meshCounter("drawNanosTotal");
        c[8] = meshCounter("meshDrawsTotal");
        c[9] = meshCounter("workerNanosTotal");
        c[10] = meshCounter("verticesTotal");
    }

    private static double meshCounter(String field) {
        try {
            return counter(Class.forName(MESHES), field);
        } catch (ClassNotFoundException e) {
            return 0;
        }
    }

    private static final String MESHES = "org.overengineer.bettacraft.client.render.CritterMeshes";

    // ------------------------------------------------------------------ compare

    /** Mesh off and on, the ticks frozen, every animal in the mesh (detail 1): the pictures must be (nearly) the same. */
    private void compare() {
        if (!hasMesh()) return;
        int[] t = closeup;
        double cx = t[0] + t[3] / 2.0;
        then(1, () -> {
            setConfig("CRITTER_DETAIL_DISTANCE", 1);
            look(cx, t[1] + 1.2, t[2] - 1.0, 0F, 45F);
        });
        then(40, () -> server(p -> p.level().getServer().tickRateManager().setFrozen(true)));
        then(20, () -> {});
        pair("closeup_above", cx, t[1] + 1.2, t[2] - 1.0, 0F, 45F);
        pair("closeup_front", cx, t[1] + 0.4, t[2] - 0.9, 0F, 15F);
        pair("closeup_glass", cx, t[1] + 0.5, t[2] - 1.6, 0F, 5F);
        behaviourRebuilds(cx, t[1] + 1.2, t[2] - 1.0);
        double dx = dense[0] + dense[3] / 2.0, dy = dense[1] + dense[4] / 2.0;
        pair("dense_front", dx, dy + 0.4, dense[2] - 4.5, 0F, 8F);
        pair("dense_close", dx - 1.0, dy, dense[2] - 1.3, 10F, 12F);
        then(1, () -> {
            setConfig("CRITTER_DETAIL_DISTANCE", detailBefore);
            mesh(true);
        });
        then(1, () -> server(p -> p.level().getServer().tickRateManager().setFrozen(false)));
    }

    /**
     * M81 on the mesh: a crayfish raising its claws, a snail pulling into its shell and a Himalaya Tylomelania growing its dots change
     * no place or heading, but they must rebuild the mesh (the ticks frozen: each is switched on the client's copy of the animal).
     */
    private void behaviourRebuilds(double x, double eyeY, double z) {
        for (String what : new String[] {"threat", "retract", "dots"}) {
            double[] b = new double[2];
            then(1, () -> {
                mesh(true);
                look(x, eyeY, z, 0F, 45F);
            });
            then(20, () -> {
                b[0] = meshCounter("buildsTotal");
                check(toggle(what, true), "behaviour " + what + ": no such animal in the close-up tank");
            });
            then(10, () -> {
                b[1] = meshCounter("buildsTotal") - b[0];
                toggle(what, false);
            });
            then(10, () -> {
                double back = meshCounter("buildsTotal") - b[0] - b[1];
                LOGGER.info("[smoketest] M80.9 behaviour {} {}: {} rebuild(s) when it changes, {} when it changes back", packName, what, (long) b[1], (long) back);
                check(b[1] >= 1 && back >= 1, "behaviour " + what + ": the mesh was not rebuilt (" + (long) b[1] + ", " + (long) back + ")");
            });
        }
    }

    /** Switches a behaviour of the close-up tank's animals on the client ({@code on}) or back. */
    private boolean toggle(String what, boolean on) {
        TankData t = null;
        for (TankBlockEntity be : TankBlockEntity.CLIENT_CONTROLLERS) {
            TankData d = be.getTank();
            if (d != null && d.min().getX() == closeup[0] && d.min().getY() == closeup[1] && d.min().getZ() == closeup[2]) t = d;
        }
        if (t == null) return false;
        for (Critter k : t.critters()) {
            if (k.z < closeup[2] + 0.6) continue; // the second row
            switch (what) {
                case "threat" -> {
                    if (k.species != CritterSpecies.DWARF_CRAYFISH) continue;
                    k.clientFlags = (byte) (on ? k.clientFlags & ~org.overengineer.bettacraft.critters.CritterSync.F_THREAT : k.clientFlags | org.overengineer.bettacraft.critters.CritterSync.F_THREAT);
                }
                case "retract" -> {
                    if (k.species != CritterSpecies.ZEBRA_NERITE) continue;
                    k.clientFlags = (byte) (on ? k.clientFlags & ~org.overengineer.bettacraft.critters.CritterSync.F_RETRACT : k.clientFlags | org.overengineer.bettacraft.critters.CritterSync.F_RETRACT);
                }
                default -> {
                    if (k.species != CritterSpecies.TYLOMELANIA_HIMALAYA) continue;
                    k.clientSize = on ? 0.4F : 1F; // young (black) and grown (golden dots)
                }
            }
            return true;
        }
        return false;
    }

    private void pair(String name, double x, double eyeY, double z, float yaw, float pitch) {
        BufferedImage[] img = new BufferedImage[5];
        double[] builds = new double[2];
        // the mesh first, then one by one a few frames later (the world around can change over longer waits: the water, the light)
        then(1, () -> {
            mesh(true);
            look(x, eyeY, z, yaw, pitch);
        });
        then(30, () -> builds[0] = meshCounter("buildsTotal"));
        then(40, () -> {
            builds[1] = meshCounter("buildsTotal");
            DevWaterFrames.start(1);
        });
        then(3, () -> {
            img[1] = DevWaterFrames.frames().isEmpty() ? null : DevWaterFrames.frames().getLast().img();
            mesh(false);
        });
        then(4, () -> DevWaterFrames.start(1));
        then(3, () -> img[0] = DevWaterFrames.frames().isEmpty() ? null : DevWaterFrames.frames().getLast().img());
        // the same picture one by one again: what changes on its own (a shader pack's water, the sun's glare) between two frames
        then(4, () -> DevWaterFrames.start(1));
        then(3, () -> {
            img[2] = DevWaterFrames.frames().isEmpty() ? null : DevWaterFrames.frames().getLast().img();
            CritterRenderer.hiddenForTest = true;
        });
        // and without the critters: where they are in the picture (the compare counts only there, a pack's water and the sun's
        // glare change the rest of the picture from frame to frame)
        then(4, () -> DevWaterFrames.start(1));
        then(3, () -> img[3] = DevWaterFrames.frames().isEmpty() ? null : DevWaterFrames.frames().getLast().img());
        then(4, () -> DevWaterFrames.start(1));
        then(3, () -> {
            img[4] = DevWaterFrames.frames().isEmpty() ? null : DevWaterFrames.frames().getLast().img();
            CritterRenderer.hiddenForTest = false;
            mesh(true);
        });
        then(1, () -> {
            if (img[0] == null || img[1] == null) {
                check(false, "compare " + name + ": no picture");
                return;
            }
            boolean[] mask = critterMask(img[0], img[1], img[3], img[4]);
            double share = masked(img[0], img[1], mask, 24);
            double noise = img[2] == null ? 0 : masked(img[0], img[2], mask, 24);
            int px = (int) Math.round(share * img[0].getWidth() * img[0].getHeight());
            long rest = (long) (builds[1] - builds[0]);
            compareRows.add(String.join("	", TAG, packName, name, String.format(Locale.ROOT, "%.5f", share), String.valueOf(px), String.format(Locale.ROOT, "%.5f", noise),
                    String.valueOf(rest)));
            LOGGER.info("[smoketest] M80.9 compare {} {}: {} pixels ({}) differ between one by one and the mesh, {} between two frames one by one; {} rebuilds over 40 "
                    + "frozen ticks", packName, name, px, String.format(Locale.ROOT, "%.4f%%", share * 100), String.format(Locale.ROOT, "%.4f%%", noise * 100), rest);
            check(rest == 0, "compare " + name + ": a tank at rest rebuilt its mesh " + rest + " times");
            // a shader pack changes the picture on its own between frames (its water, the sun's glare): measured by the second picture
            if (packName.equals("none")) {
                // (0.4 %: the dots of an Amano shrimp show stronger from the mesh at some distances, one animal, see the M80.9 notes)
                check(share < 0.004 + 1.5 * noise, "compare " + name + ": " + px + " pixels differ between one by one and the mesh");
            } else {
                // with a pack the frames differ on their own (temporal anti-aliasing at every edge, the water): an animal missing in
                // the mesh or one too many shows against both pictures without the critters in one picture and not in the other
                // (the critters cover a few per cent of the close-up pictures; edges and the water line add some tenths)
                double missing = img[3] == null || img[4] == null ? 0 : missing(img[0], img[1], img[3], img[4]);
                double noiseMissing = img[2] == null || img[3] == null || img[4] == null ? 0 : missing(img[0], img[2], img[3], img[4]);
                LOGGER.info("[smoketest] M80.9 compare {} {}: {} shown in one picture only (one by one against one by one: {})", packName, name,
                        String.format(Locale.ROOT, "%.4f%%", missing * 100), String.format(Locale.ROOT, "%.4f%%", noiseMissing * 100));
                check(missing < Math.max(0.006, 0.001 + 3 * noiseMissing), "compare " + name + ": animals missing or extra in the mesh (" + String.format(Locale.ROOT, "%.4f%%", missing * 100) + ")");
            }
            savePair(name, img[0], img[1]);
        });
    }

    /**
     * Where the critters are in either picture ({@code a} one by one, {@code b} the mesh): the pixels that differ from the picture
     * without them ({@code none}) by more than 24, widened by 2 pixels, less those that change between two pictures without them
     * ({@code none2}: a shader pack's water surface and glare); null (everything) without those pictures.
     */
    private static boolean[] critterMask(BufferedImage a, BufferedImage b, BufferedImage none, BufferedImage none2) {
        if (none == null || none2 == null) return null;
        int w = a.getWidth(), h = a.getHeight();
        boolean[] core = new boolean[w * h], mask = new boolean[w * h];
        for (int y = 0; y < h; y++)
            for (int x = 0; x < w; x++) core[y * w + x] = diff(a.getRGB(x, y), none.getRGB(x, y)) > 24 || diff(b.getRGB(x, y), none.getRGB(x, y)) > 24;
        for (int y = 0; y < h; y++)
            for (int x = 0; x < w; x++) {
                if (!core[y * w + x]) continue;
                for (int yy = Math.max(0, y - 2); yy <= Math.min(h - 1, y + 2); yy++)
                    for (int xx = Math.max(0, x - 2); xx <= Math.min(w - 1, x + 2); xx++) mask[yy * w + xx] = true;
            }
        for (int y = 0; y < h; y++)
            for (int x = 0; x < w; x++) if (diff(none.getRGB(x, y), none2.getRGB(x, y)) > 24) mask[y * w + x] = false;
        return mask;
    }

    /** The share of pixels where one picture shows an animal (differs from both pictures without them) and the other shows none. */
    private static double missing(BufferedImage a, BufferedImage b, BufferedImage none, BufferedImage none2) {
        int w = a.getWidth(), h = a.getHeight(), n = 0;
        for (int y = 0; y < h; y++)
            for (int x = 0; x < w; x++) {
                int pn = none.getRGB(x, y), pn2 = none2.getRGB(x, y);
                // what moves on its own (the water, the sun's glare: it changes between the two pictures without the critters) and the
                // glare itself (near white) are left out
                if (diff(pn, pn2) > 24 || bright(pn) || bright(pn2) || bright(a.getRGB(x, y)) || bright(b.getRGB(x, y))) continue;
                boolean inA = diff(a.getRGB(x, y), pn) > 48 && diff(a.getRGB(x, y), pn2) > 48;
                boolean inB = diff(b.getRGB(x, y), pn) > 48 && diff(b.getRGB(x, y), pn2) > 48;
                boolean noneA = diff(a.getRGB(x, y), pn) <= 8 || diff(a.getRGB(x, y), pn2) <= 8;
                boolean noneB = diff(b.getRGB(x, y), pn) <= 8 || diff(b.getRGB(x, y), pn2) <= 8;
                if (inA && noneB || inB && noneA) n++;
            }
        return n / (double) Math.max(1, w * h);
    }

    private static boolean bright(int p) {
        return (p >> 16 & 255) > 215 && (p >> 8 & 255) > 215 && (p & 255) > 215;
    }

    private static int diff(int p, int q) {
        return (Math.abs((p >> 16 & 255) - (q >> 16 & 255)) + Math.abs((p >> 8 & 255) - (q >> 8 & 255)) + Math.abs((p & 255) - (q & 255))) / 3;
    }

    /** The share of the whole picture that differs by more than {@code limit} inside {@code mask} (null: everywhere). */
    private static double masked(BufferedImage a, BufferedImage b, boolean[] mask, int limit) {
        int w = a.getWidth(), h = a.getHeight(), n = 0;
        for (int y = 0; y < h; y++)
            for (int x = 0; x < w; x++) if ((mask == null || mask[y * w + x]) && diff(a.getRGB(x, y), b.getRGB(x, y)) > limit) n++;
        return n / (double) Math.max(1, w * h);
    }

    private void savePair(String name, BufferedImage a, BufferedImage b) {
        int w = a.getWidth(), h = a.getHeight();
        BufferedImage out = new BufferedImage(w * 3 + 8, h, BufferedImage.TYPE_INT_RGB);
        java.awt.Graphics2D g = out.createGraphics();
        g.setColor(java.awt.Color.DARK_GRAY);
        g.fillRect(0, 0, out.getWidth(), h);
        g.drawImage(a, 0, 0, null);
        g.drawImage(b, w + 4, 0, null);
        g.dispose();
        for (int y = 0; y < h; y++)
            for (int x = 0; x < w; x++) {
                int p = a.getRGB(x, y), q = b.getRGB(x, y);
                int d = ((Math.abs((p >> 16 & 255) - (q >> 16 & 255)) + Math.abs((p >> 8 & 255) - (q >> 8 & 255)) + Math.abs((p & 255) - (q & 255))) * 4);
                out.setRGB(2 * w + 8 + x, y, d > 288 ? 0xFF2020 : Math.min(255, d) << 16 | Math.min(255, d) << 8 | Math.min(255, d));
            }
        DevWaterFrames.save(out, new File(mc.gameDirectory, "screenshots/m809_compare_" + TAG + "_" + packName + "_" + name + ".png"));
    }

    // ------------------------------------------------------------------ frames

    /** 48 consecutive frames of the dense tank from 16 blocks (zoomed in), the ticks running, the mesh on and off. */
    private void frames() {
        double cx = dense[0] + dense[3] / 2.0, cy = dense[1] + dense[4] / 2.0;
        then(1, () -> {
            look(cx, cy + 0.2, dense[2] - 16, 0F, 0F);
            mc.options.fov().set(30); // the smallest the option takes
        });
        then(60, () -> {});
        waitReady("frames", denseRegion);
        for (String v : hasMesh() ? new String[] {"mesh", "direct"} : new String[] {"direct"}) {
            double[] b0 = new double[2];
            then(1, () -> mesh(v.equals("mesh")));
            then(30, () -> {
                setStatic("trackForTest", true);
                trackReset();
                b0[0] = meshCounter("buildsTotal");
                b0[1] = meshCounter("meshAnimalsTotal");
                DevWaterFrames.start(48);
            });
            then(1, new Runnable() {
                int n;

                @Override
                public void run() {
                    if (!DevWaterFrames.done() && n++ < 600) steps.addFirst(new Step(1, this));
                }
            });
            then(1, () -> {
                setStatic("trackForTest", false);
                List<DevWaterFrames.Frame> fs = DevWaterFrames.frames();
                float[] steps = trackArray("stepsForTest"), lags = trackArray("lagsForTest"), real = trackArray("trueStepsForTest");
                double builds = meshCounter("buildsTotal") - b0[0];
                double secs = fs.size() < 2 ? 1 : (fs.getLast().nanos() - fs.getFirst().nanos()) / 1e9;
                double fps = fs.size() < 2 ? 0 : (fs.size() - 1) / Math.max(1e-3, secs);
                double meshed = steps.length == 0 ? 0 : (meshCounter("meshAnimalsTotal") - b0[1]) / steps.length;
                frameRows.add(String.join("\t", TAG, packName, v, String.valueOf(fs.size()), f1(fps), f3(max(steps)), f3(pct(steps, 0.95)), f3(max(lags)),
                        f3(pct(lags, 0.95)), f1(meshed), String.valueOf((long) builds)));
                LOGGER.info("[smoketest] M80.9 frames {} {}: {} frames at {} fps; largest step of an animal {} px (p95 {}; where they really are {} px), lag of a meshed one {} px (p95 {}) "
                                + "(1080p, 70 degrees); {} from the mesh per frame, {} rebuilds", packName, v, fs.size(), f1(fps), f3(max(steps)), f3(pct(steps, 0.95)), f3(max(real)),
                        f3(max(lags)), f3(pct(lags, 0.95)), f1(meshed), (long) builds);
                try {
                    LOGGER.info("[smoketest] M80.9 frames worst lag: {}", Class.forName(MESHES).getField("worstLagForTest").get(null));
                } catch (ReflectiveOperationException ignored) {
                    // the code before M80.9
                }
                if (v.equals("mesh")) {
                    // a mesh at most 20 times a second: an animal at 16 blocks must not jump by more than a pixel or two on a 1080p screen
                    // beyond the jumps it really makes (a shrimp darting off: those are seen one by one too)
                    check(max(steps) < max(real) * Math.max(1.0, Math.ceil(fps / 20.0)) + 2.0, "frames: an animal jumped " + f3(max(steps)) + " px in one frame with the mesh (really " + f3(max(real)) + ")");
                    // at a low frame rate (a shader pack) the animals move more per frame anyway: against their real steps
                    // the mesh is rebuilt at most render.critterMeshRate (20) times a second: above that frame rate one step of the mesh
                    // holds the moves of several frames
                    double perBuild = Math.max(1.0, Math.ceil(fps / 20.0));
                    check(pct(steps, 0.95) < Math.max(2.5, pct(real, 0.95) * perBuild + 1.5), "frames: the animals step " + f3(pct(steps, 0.95)) + " px (p95) in one frame with the mesh (really "
                            + f3(pct(real, 0.95)) + ")");
                    check(meshed > critterCount * 0.5, "frames: too few critters from the mesh (" + f1(meshed) + ")");
                }
                List<BufferedImage> imgs = new ArrayList<>();
                for (DevWaterFrames.Frame f : fs) imgs.add(f.img());
                DevWaterFrames.strip(imgs, new DevWaterFrames.Box(0.22, 0.30, 0.78, 0.70), java.util.Set.of(),
                        new File(mc.gameDirectory, "screenshots/m809_frames_" + TAG + "_" + packName + "_" + v + ".png"));
            });
        }
        then(1, () -> {
            mc.options.fov().set(fovBefore);
            mesh(true);
        });
    }

    private static void trackReset() {
        try {
            Class.forName(MESHES).getMethod("trackReset").invoke(null);
        } catch (ReflectiveOperationException e) {
            // the code before M80.9
        }
    }

    private static float[] trackArray(String field) {
        try {
            Object o = Class.forName(MESHES).getMethod(field).invoke(null);
            return o instanceof float[] f ? f : new float[0];
        } catch (ReflectiveOperationException e) {
            return new float[0];
        }
    }

    private static double max(float[] a) {
        double m = 0;
        for (float f : a) m = Math.max(m, f);
        return m;
    }

    private static double pct(float[] a, double q) {
        if (a.length == 0) return 0;
        float[] s = a.clone();
        java.util.Arrays.sort(s);
        return s[Math.min(s.length - 1, (int) (q * s.length))];
    }

    private boolean packActive() {
        return !"none".equals(packName) && IrisCompat.shaderPackInUse();
    }

    // ------------------------------------------------------------------ the scene

    private void build(ServerPlayer p) {
        ServerLevel level = p.level();
        level.getGameRules().set(net.minecraft.world.level.gamerules.GameRules.ADVANCE_TIME, false, level.getServer());
        org.overengineer.bettacraft.gametest.framework.DevTime.set(level, 4500); // the sun at an angle: the shadows of the animals beside them
        DevClientWorldTour.clearWeather(level);
        origin = p.blockPosition().offset(-20, 0, 70);
        floor(level, origin.offset(-12, 0, -60), 40, 76);
        BlockPos dmin = origin.offset(0, 1, 0);
        TankBlockEntity dc = tank(level, p, boxBlocks(dmin, DevShowcaseM801.SX, DevShowcaseM801.SY, DevShowcaseM801.SZ), dmin, "M80.9 dense");
        String what = DevShowcaseM801.fillDense(level, dc, 80100L);
        light(level, dmin, DevShowcaseM801.SX, DevShowcaseM801.SY);
        dense = new int[] {dmin.getX(), dmin.getY(), dmin.getZ(), DevShowcaseM801.SX, DevShowcaseM801.SY, DevShowcaseM801.SZ};
        denseRegion = InteriorManager.ensureRegion(level, dc).id();
        critterCount = dc.getTank().critters().size();
        BlockPos cmin = origin.offset(-10, 1, 0);
        TankBlockEntity cc = tank(level, p, boxBlocks(cmin, 3, 1, 1), cmin, "M80.9 close-up");
        closeup = new int[] {cmin.getX(), cmin.getY(), cmin.getZ(), 3, 1, 1};
        InteriorManager.ensureRegion(level, cc);
        arrange(level, cc);
        // a pool in front of the close-up tank with wild critters (entities, no AI): their shadows with a pack
        BlockPos pmin = origin.offset(-10, 1, -4);
        pool = new int[] {pmin.getX(), pmin.getY(), pmin.getZ()};
        for (int x = 0; x < 4; x++) for (int z = 0; z < 2; z++) level.setBlockAndUpdate(pmin.offset(x, 0, z), Blocks.WATER.defaultBlockState());
        CritterSpecies[] wild = {CritterSpecies.NEOCARIDINA, CritterSpecies.AMANO_SHRIMP, CritterSpecies.DWARF_CRAYFISH, CritterSpecies.ZEBRA_NERITE,
                CritterSpecies.APPLE_SNAIL, CritterSpecies.RAMSHORN};
        for (int i = 0; i < wild.length; i++) {
            Critter k = new Critter(0, wild[i], true, CritterGenes.WILD, 0, 0, 0);
            k.age = wild[i].juvenileDays() + 2;
            var e = org.overengineer.bettacraft.entity.critter.WildCritterEntity.of(level, k.saveAnimal());
            if (e == null) continue;
            e.snapTo(pmin.getX() + 0.5 + i * 0.6, pmin.getY() + 0.02, pmin.getZ() + 0.6 + (i % 2) * 0.6, i * 50F, 0);
            e.setNoAi(true);
            e.setPersistenceRequired();
            level.addFreshEntity(e);
        }
        built = true;
        LOGGER.info("[smoketest] M80.9 scene at {}: dense tank {} region {}: {} ({} critters)", origin, dmin, denseRegion, what, critterCount);
    }

    /** One animal of every model in a line on the floor of the close-up tank and a few on the north glass. */
    private void arrange(ServerLevel level, TankBlockEntity c) {
        TankData t = c.getTank();
        t.critters().clear();
        TankTerrain terrain = TankCritters.terrain(level, t);
        double x0 = t.min().getX(), z0 = t.min().getZ();
        CritterSpecies[] line = {CritterSpecies.NEOCARIDINA, CritterSpecies.CARIDINA, CritterSpecies.AMANO_SHRIMP, CritterSpecies.DWARF_CRAYFISH, CritterSpecies.ZEBRA_NERITE,
                CritterSpecies.APPLE_SNAIL, CritterSpecies.RAMSHORN, CritterSpecies.BLADDER_SNAIL, CritterSpecies.TRUMPET_SNAIL, CritterSpecies.ASSASSIN_SNAIL,
                CritterSpecies.TURBO_SNAIL, CritterSpecies.TYLOMELANIA, CritterSpecies.HORNED_NERITE};
        for (int i = 0; i < line.length; i++) {
            place(t, terrain, line[i], line[i] == CritterSpecies.CARIDINA ? CritterGenes.pure(0, 0.6F) : CritterGenes.WILD, x0 + 0.25 + i * 0.2, z0 + 0.45, i * 37F);
        }
        // M81 in the mesh: the new Tylomelania (the Himalaya grown, with its golden dots), a crayfish threatening with raised claws and
        // a nerite pulled into its shell (no foot), in a second row (the flags held for the whole scene)
        CritterSpecies[] m81 = {CritterSpecies.TYLOMELANIA_HIMALAYA, CritterSpecies.TYLOMELANIA_GOLD, CritterSpecies.TYLOMELANIA_CHOCOLATE,
                CritterSpecies.DWARF_CRAYFISH, CritterSpecies.ZEBRA_NERITE};
        for (int i = 0; i < m81.length; i++) {
            Critter k = place(t, terrain, m81[i], CritterGenes.WILD, x0 + 0.4 + i * 0.5, z0 + 0.75, 180F + i * 41F);
            k.age = m81[i].juvenileDays() + 30;
            if (m81[i] == CritterSpecies.DWARF_CRAYFISH) k.threatUntil = Long.MAX_VALUE;
            if (m81[i] == CritterSpecies.ZEBRA_NERITE) k.retractUntil = Long.MAX_VALUE;
        }
        for (int i = 0; i < 4; i++) {
            CritterSpecies s = i % 2 == 0 ? CritterSpecies.AMANO_SHRIMP : CritterSpecies.ZEBRA_NERITE;
            Critter k = place(t, terrain, s, CritterGenes.WILD, x0 + 0.5 + i * 0.6, z0 + org.overengineer.bettacraft.critters.CritterMovement.GLASS_INSET, i * 60F);
            k.face = Critter.GLASS_NORTH;
            k.y = t.min().getY() + 0.45 + (i % 2) * 0.15;
            k.ty = k.y;
        }
        c.markTankChanged();
    }

    private static Critter place(TankData t, TankTerrain terrain, CritterSpecies s, CritterGenes g, double x, double z, float yaw) {
        double gy = terrain.ground(x, z);
        Critter k = new Critter(t.nextCritterId(), s, true, g, x, Double.isFinite(gy) ? gy : t.min().getY() + 0.05, z);
        k.age = s.juvenileDays() + 2;
        k.yaw = yaw;
        k.idle = 1_000_000;
        k.tx = k.x;
        k.ty = k.y;
        k.tz = k.z;
        t.critters().add(k);
        return k;
    }

    private static void light(ServerLevel level, BlockPos min, int sx, int sy) {
        for (int x = 0; x < sx; x++) {
            level.setBlockAndUpdate(min.offset(x, sy, 1), ModBlocks.TANK_LIGHT.get().defaultBlockState()
                    .setValue(org.overengineer.bettacraft.equipment.TankLightBlock.AXIS, Direction.Axis.X)
                    .setValue(org.overengineer.bettacraft.equipment.TankLightBlock.NEG, x > 0).setValue(org.overengineer.bettacraft.equipment.TankLightBlock.POS, x < sx - 1));
        }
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

    private static TankBlockEntity tank(ServerLevel level, ServerPlayer p, List<BlockPos> blocks, BlockPos min, String name) {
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

    private static double mean(List<Long> l) {
        return l.isEmpty() ? Double.NaN : l.stream().mapToLong(Long::longValue).average().orElse(0) / 1e6;
    }

    private static double median(List<Double> l) {
        if (l.isEmpty()) return Double.NaN;
        double[] s = l.stream().mapToDouble(Double::doubleValue).sorted().toArray();
        return s[s.length / 2];
    }

    /** Median of the differences a - b of the same round. */
    private static double pairedMedian(List<Double> a, List<Double> b) {
        List<Double> d = new ArrayList<>();
        for (int i = 0; i < Math.min(a.size(), b.size()); i++) d.add(a.get(i) - b.get(i));
        return median(d);
    }

    // ------------------------------------------------------------------ reflection (the scene runs on the code before M80.9 too)

    private static Object configField(String name) {
        try {
            return Class.forName(CLIENT_CONFIG).getField(name).get(null);
        } catch (ReflectiveOperationException e) {
            return null;
        }
    }

    private static Object configValue(String name) {
        Object v = configField(name);
        if (v == null) return null;
        try {
            return v.getClass().getMethod("get").invoke(v);
        } catch (ReflectiveOperationException e) {
            return null;
        }
    }

    private static void setConfig(String name, Object value) {
        Object v = configField(name);
        if (v == null || value == null) return;
        try {
            v.getClass().getMethod("set", Object.class).invoke(v, value);
        } catch (ReflectiveOperationException e) {
            LOGGER.warn("[smoketest] M80.9 could not set {} to {}: {}", name, value, e.toString());
        }
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    private static Object enumValue(String field, String name) {
        Object cur = configValue(field);
        if (!(cur instanceof Enum<?> e)) return null;
        return Enum.valueOf((Class) e.getDeclaringClass(), name);
    }

    private void waitReady(String what, int regionId) {
        then(1, () -> waited = 0);
        then(1, new Runnable() {
            int calm;

            @Override
            public void run() {
                boolean ready = idle(regionId);
                calm = ready ? calm + 1 : 0;
                if (calm < 20 && waited++ < 2400) {
                    steps.addFirst(new Step(1, this));
                    return;
                }
                LOGGER.info("[smoketest] M80.9 {} ready after {} ticks", what, waited);
                check(ready, what + ": the miniature is meshed");
            }
        });
    }

    private static Object region(int id) {
        try {
            return Class.forName("org.overengineer.bettacraft.client.interior.ClientInteriorCache").getMethod("get", int.class).invoke(null, id);
        } catch (ReflectiveOperationException e) {
            return null;
        }
    }

    private static boolean idle(int id) {
        Object r = region(id);
        if (r == null) return false;
        try {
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

    private static double counter(Class<?> c, String field) {
        try {
            Object o = c.getField(field).get(null);
            return o instanceof Number n ? n.doubleValue() : 0;
        } catch (ReflectiveOperationException e) {
            return field.equals("shownTotal") ? CritterRenderer.drawnTotal : 0;
        }
    }

    /** A static field of CritterMeshes (nothing on the code before M80.9). */
    private static void setStatic(String field, Object value) {
        try {
            Class.forName(MESHES).getField(field).set(null, value);
        } catch (ReflectiveOperationException e) {
            // the code before M80.9: nothing to switch
        }
    }

    // ------------------------------------------------------------------ helpers

    private void write(String prefix, String header, List<String> rows) {
        if (rows.isEmpty()) return;
        try {
            File f = new File(mc.gameDirectory, prefix + TAG + ".tsv");
            List<String> lines = new ArrayList<>();
            lines.add(header);
            lines.addAll(rows);
            Files.write(f.toPath(), lines, StandardCharsets.UTF_8);
            LOGGER.info("[smoketest] M80.9 table {}", f.getAbsolutePath());
        } catch (Exception e) {
            LOGGER.warn("[smoketest] M80.9 table: {}", e.toString());
        }
    }

    private static String f3(double d) {
        return String.format(Locale.ROOT, "%.3f", d);
    }

    private static String f1(double d) {
        return String.format(Locale.ROOT, "%.1f", d);
    }

    private String oldPack;
    private boolean oldEnabled;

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
            LOGGER.info("[smoketest] M80.9 Iris pack {} ({})", pack, enabled);
        } catch (Throwable t) {
            LOGGER.warn("[smoketest] M80.9 could not switch Iris to {}", pack, t);
        }
    }

    int problems() {
        return problems;
    }

    private void check(boolean ok, String what) {
        if (ok) return;
        problems++;
        LOGGER.error("[smoketest] M80.9 FAIL: {}", what);
    }

    private void look(double x, double eyeY, double z, float yaw, float pitch) {
        server(p -> {
            if (InteriorManager.isInterior(p.level())) p.teleportTo(p.level().getServer().overworld(), x, eyeY - p.getEyeHeight(), z, java.util.Set.of(), yaw, pitch, false);
            else p.teleportTo(p.level(), x, eyeY - p.getEyeHeight(), z, java.util.Set.of(), yaw, pitch, false);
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
            LOGGER.error("[smoketest] M80.9 FAIL: step threw", e);
        }
        return steps.isEmpty();
    }

    private void server(Consumer<ServerPlayer> action) {
        var server = mc.getSingleplayerServer();
        server.execute(() -> action.accept(server.getPlayerList().getPlayers().getFirst()));
    }

    private void shot(String name) {
        mc.gui.toastManager().clear();
        Screenshot.grab(mc.gameDirectory, "bettacraft_m809_" + TAG + "_" + packName + "_" + name + ".png", mc.gameRenderer.mainRenderTarget(), 1,
                c -> LOGGER.info("[smoketest] {}", c.getString()));
    }
}
