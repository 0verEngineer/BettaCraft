package org.overengineer.bettacraft.client;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.StandardOpenOption;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashMap;
import java.util.LinkedHashMap;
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
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.overengineer.bettacraft.client.interior.IrisCompat;
import org.overengineer.bettacraft.client.interior.MiniatureStats;
import org.overengineer.bettacraft.client.render.BlockEntityCull;
import org.overengineer.bettacraft.client.render.CritterRenderer;
import org.overengineer.bettacraft.client.render.OcclusionCull;
import org.overengineer.bettacraft.client.render.RenderCost;
import org.overengineer.bettacraft.command.DevShowcaseM801;
import org.overengineer.bettacraft.entity.betta.BettaEntity;
import org.overengineer.bettacraft.platform.client.ClientEvents;
import org.overengineer.bettacraft.platform.client.RenderLevelStageEvent;
import org.overengineer.bettacraft.registry.ModBlocks;
import org.overengineer.bettacraft.registry.ModEntities;
import org.overengineer.bettacraft.tank.TankBlockEntity;
import org.overengineer.bettacraft.tank.TankInhabitants;
import org.overengineer.bettacraft.tank.TankInteractions;
import org.overengineer.bettacraft.tank.TankMultiblock;
import org.overengineer.bettacraft.tank.TankStyle;
import org.overengineer.bettacraft.tank.interior.InteriorManager;
import org.overengineer.bettacraft.terrarium.HerpEntity;
import org.overengineer.bettacraft.terrarium.HerpSpecies;
import org.overengineer.bettacraft.terrarium.TankModeSetting;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * M83 ({@code -Psmoketestm83}, NeoForge and Fabric, background window): the occlusion culling of hidden tanks
 * ({@link OcclusionCull}, client option {@code render.occlusionCulling}). Step 1 measured whether Entity Culling ({@code -Pperf})
 * skips a hidden tank (it does not); step 2 checks and measures our own test.
 * <p>
 * Scenes: the dense tank of M80.1 ({@link DevShowcaseM801#fillDense}, 140 critters, 15 fish) plus five bettas; a dry terrarium
 * (4 x 2 x 3, two leopard geckos) 30 blocks to the west; a pond (an open basin with six bettas) 40 blocks to the east. Cases
 * ({@code -Pm83parts}): {@code free} nothing in between, {@code wall23} a stone wall one block in front of the glass hiding about
 * two thirds (the spark bench's), {@code hidden} a wall over the whole front right against the glass, {@code hidden2} the same
 * wall a block before the glass, {@code leaves} a wall of leaves (they never occlude), {@code terrFree} / {@code terrHidden} the
 * terrarium free / behind a wall at the glass, {@code pondFree} / {@code pondHidden} the pond seen from above / behind a high wall,
 * {@code oracle} like {@code hidden2} with everything the tank draws itself switched off by its distance options (the most our
 * test can save), {@code control} the wall 16 blocks east with no tank behind it.
 * <p>
 * Every case runs in each mode of {@code -Pm83modes} (default {@code on,off}; with Entity Culling {@code on-ecOn,off-ecOn}; a mode
 * with {@code ecOff} switches Entity Culling's culling off through its config): {@code on} / {@code off} is our option. Per case:
 * frame times, the controllers drawn and skipped by our test, the miniatures and animals skipped, the cost of the test, the fish
 * in view and hidden by Entity Culling. Guards: a visible tank / terrarium / pond animal is drawn every frame in every mode, and
 * its picture with the test on matches the one with it off; a hidden one is skipped every frame with the test on and drawn with
 * it off. Writes {@code run/m83_<tag>.tsv} (appends) and {@code run/screenshots/bettacraft_m83_<tag>_<case>_<mode>.png}.
 */
final class DevClientSmokeM83 {
    static final Logger LOGGER = LoggerFactory.getLogger("bettacraft/smoketest");
    private static final String PARTS = System.getProperty("bettacraft.smoketest.m83parts",
            "free,wall23,hidden,hidden2,leaves,terrFree,terrHidden,pondFree,pondHidden,oracle,control,multi,sweep,breakwall,pondswim,travel");
    static final String TAG = System.getProperty("bettacraft.smoketest.m83tag", "run");
    private static final String PACK = System.getProperty("bettacraft.smoketest.m83pack", "ComplementaryReimagined_r5.10.zip");
    static final int HOLD = Integer.getInteger("bettacraft.smoketest.m83seconds", 6) * 20;
    private static final String CLIENT_CONFIG = "org.overengineer.bettacraft.config.ClientConfig";
    private static final String EC_BASE = "dev.tr7zw.entityculling.EntityCullingModBase";
    private static final String EC_CULLABLE = "dev.tr7zw.entityculling.access.Cullable";
    private static final int CONTROL_DX = 16, TERR_DX = -30, POND_DX = 40;
    /**
     * The share of picture blocks ({@link #imageDiff}) that may differ between the pictures with the test on and off: the dense tank's
     * 140 small animals and swaying plants still move (measured up to 0.04; behind waving leaves of a shader pack 0.08; a vanished tank changes about half), the terrarium and the pond stand still (0.001).
     */
    static final double IMAGE_LIMIT_DENSE = 0.15, IMAGE_LIMIT_STILL = 0.03;

    record Step(int delay, Runnable action) {}

    final Minecraft mc = Minecraft.getInstance();
    final Deque<Step> steps = new ArrayDeque<>();
    private int wait, problems, waited;
    int[] dense, terr, pond;
    /** M83.1: the scene's origin (the dense tank's corner on the floor) and the new parts. */
    volatile BlockPos origin;
    private final DevClientSmokeM831 m831 = new DevClientSmokeM831(this);
    private BlockPos controller;
    private int denseRegion = -1, terrRegion = -1;
    private volatile boolean built;
    final List<String> table = new ArrayList<>();
    private final Map<Object, Object> configBefore = new LinkedHashMap<>();
    private final boolean ec = present(EC_BASE);
    final String loader = present("net.fabricmc.loader.api.FabricLoader") ? "fabric" : "neoforge";
    private final String modes = System.getProperty("bettacraft.smoketest.m83modes", ec ? "on-ecOn,off-ecOn" : "on,off");
    /** The picture of each case and mode (for the compare). */
    private final Map<String, String> shots = new HashMap<>();

    DevClientSmokeM83() {
        LOGGER.info("[smoketest] M83 occlusion, parts {}, modes {}, tag {}, hold {} s, Entity Culling {}", PARTS, modes, TAG, HOLD / 20, ec ? "loaded" : "absent");
        then(1, () -> server(this::build));
        then(1, new Runnable() {
            int n;

            @Override
            public void run() {
                if (!built && n++ < 2400) steps.addFirst(new Step(1, this));
            }
        });
        then(60, () -> server(this::freeze));
        then(1, () -> {
            org.overengineer.bettacraft.client.DevHud.setHidden(mc, true);
            mc.options.renderDistance().set(12);
            mc.options.simulationDistance().set(12);
            mc.options.framerateLimit().set(260);
            mc.options.inactivityFpsLimit().set(net.minecraft.client.InactivityFpsLimit.MINIMIZED); // 26.x: an unfocused background window counts as AFK after a minute (30 fps)
            mc.options.enableVsync().set(false);
            mc.options.fov().set(70);
            mc.options.fovEffectScale().set(0.0);
            mc.options.cloudStatus().set(net.minecraft.client.CloudStatus.OFF);
            ClientEvents.RENDER_LEVEL.add(frameHook);
            defaults();
            if (ec) LOGGER.info("[smoketest] M83 Entity Culling config: {}", ecConfigDump());
            if (present("net.irisshaders.iris.Iris") && !PACK.isEmpty() && !PACK.equals("none")) iris(PACK, true);
        });
        then(200, () -> LOGGER.info("[smoketest] M83 pack {}", IrisCompat.shaderPackInUse() ? PACK : "none"));
        expand(() -> {
            for (String p : PARTS.split(",")) {
                String c = p.trim();
                switch (c) {
                    case "free", "wall23", "hidden", "hidden2", "leaves", "terrFree", "terrHidden", "pondFree", "pondHidden", "control" -> {
                        for (String m : modes.split(",")) position(c, m.trim());
                        compare(c);
                    }
                    case "oracle" -> position(c, ec ? "off-ecOn" : "off");
                    case "multi", "sweep", "breakwall", "pondswim", "travel" -> m831.part(c); // M83.1
                    default -> LOGGER.warn("[smoketest] M83: unknown part {}", p);
                }
            }
        });
        then(1, () -> {
            ClientEvents.RENDER_LEVEL.remove(frameHook);
            m831.end();
            restoreDefaults();
            ecSkip(false);
            if (oldPack != null) iris(oldPack.isEmpty() ? null : oldPack, oldEnabled);
            write();
        });
        then(5, () -> LOGGER.info("[smoketest] M83 done: {} problem(s)", problems));
    }

    /** The scene a case looks at: 0 the dense tank, 1 the control wall, 2 the terrarium, 3 the pond. */
    private static int scene(String what) {
        return what.equals("control") ? 1 : what.startsWith("terr") ? 2 : what.startsWith("pond") ? 3 : 0;
    }

    private void lookAt(String what) {
        switch (scene(what)) {
            case 1 -> look(dense[0] + dense[3] / 2.0 + CONTROL_DX, dense[1] + dense[4] / 2.0 + 0.4, dense[2] - 4.0, 0F, 8F);
            case 2 -> look(terr[0] + terr[3] / 2.0, terr[1] + terr[4] / 2.0 + 0.4, terr[2] - 4.0, 0F, 8F);
            case 3 -> look(pond[0] + pond[3] / 2.0, pond[1] + 4.5, pond[2] - 5.0, 0F, 35F);
            default -> look(dense[0] + dense[3] / 2.0, dense[1] + dense[4] / 2.0 + 0.4, dense[2] - 4.0, 0F, 8F);
        }
    }

    // ------------------------------------------------------------------ one case

    private void position(String what, String mode) {
        then(1, () -> {
            server(p -> walls(p.level(), what));
            occlusion(mode.startsWith("on"));
            if (ec) ecSkip(mode.contains("ecOff"));
            oracle(what.equals("oracle"));
            lookAt(what);
        });
        then(60, () -> {});
        int s = scene(what);
        if (s == 0 || s == 2) waitReady(what, s == 0 ? denseRegion : terrRegion);
        then(120, () -> {}); // settled: chunks, Entity Culling's thread, the critter meshes, the shader's buffers
        Snap a = new Snap();
        then(1, () -> {
            frames.clear();
            a.take();
            samples = 0;
            fishSum = fishView = fishEcCulled = ctrlEcCulled = 0;
            measuring = true;
        });
        for (int i = 0; i < HOLD; i += 10) then(10, () -> sample(what));
        then(1, () -> {
            measuring = false;
            Snap b = new Snap();
            b.take();
            report(what, mode, a, b);
            shot(what, mode);
        });
        then(40, () -> {});
    }

    /** Running totals at one moment; per frame = difference / main frames. */
    private final class Snap {
        long time, levelFrames, critNs, considered, shown, culled, far, miniNs, miniFrames;
        long tankNs, tankDraws, tankCulled, tankRepeats;
        long occTests, occNs, occRays, occSkipped, occMini, occEnt, occShadow;
        long ecRendE = -1, ecSkipE = -1, ecRendBE = -1, ecSkipBE = -1;

        void take() {
            time = System.nanoTime();
            levelFrames = BlockEntityCull.levelFrames;
            critNs = CritterRenderer.nanosTotal;
            considered = CritterRenderer.drawnTotal;
            shown = CritterRenderer.shownTotal;
            culled = CritterRenderer.culledTotal;
            far = CritterRenderer.farTotal;
            miniNs = MiniatureStats.miniatureNanosTotal;
            miniFrames = MiniatureStats.frames;
            int k = RenderCost.Kind.TANK.ordinal();
            tankNs = RenderCost.NANOS[k];
            tankDraws = RenderCost.DRAWS[k];
            tankCulled = RenderCost.CULLED[k];
            tankRepeats = RenderCost.REPEATS[k];
            occTests = OcclusionCull.tests;
            occNs = OcclusionCull.nanos;
            occRays = OcclusionCull.rays;
            occSkipped = OcclusionCull.tankDrawsSkipped;
            occMini = OcclusionCull.miniaturesSkipped;
            occEnt = OcclusionCull.entitiesSkipped;
            occShadow = OcclusionCull.tankDrawsInShadow;
            if (ec) {
                ecRendE = ecInt("renderedEntities");
                ecSkipE = ecInt("skippedEntities");
                ecRendBE = ecInt("renderedBlockEntities");
                ecSkipBE = ecInt("skippedBlockEntities");
            }
        }
    }

    // fish and controller samples every 10 ticks of the measured stretch
    private int samples;
    private double fishSum, fishView, fishEcCulled, ctrlEcCulled;
    private int miniOccludedFrames, miniFramesSeen;

    private AABB box(String what) {
        int[] b = switch (scene(what)) {
            case 2 -> terr;
            case 3 -> pond;
            default -> dense;
        };
        return new AABB(b[0], b[1], b[2], b[0] + b[3], b[1] + b[4], b[2] + b[5]);
    }

    private void sample(String what) {
        if (mc.level == null || dense == null) return;
        List<Entity> fish = mc.level.getEntities((Entity) null, box(what), e -> !(e instanceof Player));
        var cam = mc.gameRenderer.mainCamera().position();
        net.minecraft.client.renderer.culling.Frustum f = BlockEntityCull.current();
        int inView = 0, ecHidden = 0;
        for (Entity e : fish) {
            boolean view = f == null || f.isVisible(e.getBoundingBox().inflate(0.5));
            if (view && e.shouldRender(cam.x, cam.y, cam.z)) inView++;
            if (ec && culled(e)) ecHidden++;
        }
        samples++;
        fishSum += fish.size();
        fishView += inView;
        fishEcCulled += ecHidden;
        if (ec && controller != null && mc.level.getBlockEntity(controller) instanceof TankBlockEntity be && culled(be)) ctrlEcCulled++;
    }

    private void report(String what, String mode, Snap a, Snap b) {
        long frames = Math.max(1, b.levelFrames - a.levelFrames);
        double secs = (b.time - a.time) / 1e9;
        double[] ms = this.frames.stream().mapToDouble(l -> l / 1e6).sorted().toArray();
        double mean = 0;
        for (double d : ms) mean += d;
        mean = ms.length == 0 ? Double.NaN : mean / ms.length;
        double median = ms.length == 0 ? Double.NaN : ms[ms.length / 2], p95 = ms.length == 0 ? Double.NaN : ms[(int) (ms.length * 0.95)];
        double fps = ms.length / secs;
        double tankDraws = (double) (b.tankDraws - a.tankDraws) / frames, tankCulled = (double) (b.tankCulled - a.tankCulled) / frames;
        double tankMs = (b.tankNs - a.tankNs) / 1e6 / frames, critMs = (b.critNs - a.critNs) / 1e6 / frames;
        double considered = (double) (b.considered - a.considered) / frames, shown = (double) (b.shown - a.shown) / frames;
        double critCulled = (double) (b.culled - a.culled) / frames;
        long mf = Math.max(1, b.miniFrames - a.miniFrames);
        double miniMs = (b.miniNs - a.miniNs) / 1e6 / mf;
        double miniOcc = miniFramesSeen == 0 ? Double.NaN : (double) miniOccludedFrames / miniFramesSeen;
        double occSkip = (double) (b.occSkipped - a.occSkipped) / frames, occMini = (double) (b.occMini - a.occMini) / frames;
        double occEnt = (double) (b.occEnt - a.occEnt) / frames, occTests = (double) (b.occTests - a.occTests) / frames;
        double occMs = (b.occNs - a.occNs) / 1e6 / frames, occRays = (double) (b.occRays - a.occRays) / frames;
        // the shader pack's shadow pass draws the tank as before (a hidden tank still casts its shadow): the main pass alone counts
        double mainDraws = tankDraws - (double) (b.occShadow - a.occShadow) / frames;
        int n = Math.max(1, samples);
        double fishN = fishSum / n, fishV = fishView / n, fishEc = fishEcCulled / n, ctrlEc = ctrlEcCulled / n;
        double ecRE = ec ? (double) (b.ecRendE - a.ecRendE) / frames : Double.NaN, ecSE = ec ? (double) (b.ecSkipE - a.ecSkipE) / frames : Double.NaN;
        double ecRB = ec ? (double) (b.ecRendBE - a.ecRendBE) / frames : Double.NaN, ecSB = ec ? (double) (b.ecSkipBE - a.ecSkipBE) / frames : Double.NaN;
        String pack = IrisCompat.shaderPackInUse() ? PACK.replace(".zip", "") : "none";
        LOGGER.info("[smoketest] M83 {} {} {} [{}]: {} s, {} frames, {} fps, frame mean {} / median {} / p95 {} ms; tank controller {} draws + {} frustum-culled "
                        + "+ {} skipped as hidden per frame, {} ms per frame (critters {} ms: {} considered, {} drawn one by one, {} out of view); miniature {} ms "
                        + "per frame, {} skipped as hidden, occluded in {} of the frames; our animals skipped {} per frame; the test {} per frame ({} rays, {} ms); "
                        + "fish {} in the box, {} in view, {} hidden by Entity Culling; Entity Culling per frame: entities {} drawn / {} skipped, block entities "
                        + "{} drawn / {} skipped; tank controller marked hidden by Entity Culling in {} of the samples",
                TAG, what, mode, pack, f1(secs), ms.length, f1(fps), f3(mean), f3(median), f3(p95), f2(tankDraws), f2(tankCulled), f2(occSkip), f3(tankMs),
                f3(critMs), f1(considered), f1(shown), f1(critCulled), f3(miniMs), f2(occMini), f2(miniOcc), f2(occEnt), f2(occTests), f1(occRays), f3(occMs),
                f1(fishN), f1(fishV), f1(fishEc), f1(ecRE), f1(ecSE), f1(ecRB), f1(ecSB), f2(ctrlEc));
        table.add(String.join("\t", TAG, loader, pack, what, mode, f1(secs), String.valueOf(ms.length), f1(fps), f3(mean), f3(median), f3(p95),
                f2(tankDraws), f2(tankCulled), f2(occSkip), f3(tankMs), f3(critMs), f1(considered), f1(shown), f1(critCulled), f3(miniMs), f2(occMini),
                f2(miniOcc), f2(occEnt), f2(occTests), f1(occRays), f3(occMs), f1(fishN), f1(fishV), f1(fishEc), f1(ecRE), f1(ecSE), f1(ecRB), f1(ecSB),
                f2(ctrlEc)));
        check(ms.length > 0, what + " " + mode + ": no frame measured");
        boolean on = mode.startsWith("on");
        String c = what + " " + mode + ": ";
        switch (what) {
            case "free", "wall23", "leaves", "terrFree" -> {
                // the guard: a tank that can be seen is drawn every frame, whatever skips the hidden one
                check(tankDraws > 0.9, c + "the visible tank was not drawn every frame (" + f2(tankDraws) + ")");
                check(occSkip < 0.01 && occMini < 0.01, c + "the visible tank was skipped as hidden (" + f2(occSkip) + " / " + f2(occMini) + ")");
                check(occEnt < 0.01, c + "animals of the visible tank were skipped (" + f2(occEnt) + ")");
                if (scene(what) == 0) check(shown + (b.far - a.far) / (double) frames > 0 || considered > 0, c + "no critter considered");
            }
            case "hidden", "hidden2", "terrHidden" -> {
                if (on) {
                    check(occSkip > 0.9 && mainDraws < 0.1, c + "the hidden tank was not skipped (" + f2(occSkip) + " skipped, " + f2(mainDraws) + " drawn in the main pass)");
                    check(scene(what) != 0 || occMini > 0.9, c + "the hidden miniature was not skipped (" + f2(occMini) + ")");
                    check(occEnt > 0.5, c + "the animals of the hidden tank were not skipped (" + f2(occEnt) + ")");
                } else {
                    check(tankDraws > 0.9 && occSkip < 0.01, c + "with the test off the tank was not drawn (" + f2(tankDraws) + ")");
                }
            }
            case "pondFree" -> {
                check(occEnt < 0.01, c + "the visible pond fish were skipped (" + f2(occEnt) + ")");
                check(fishV > 0.5, c + "no pond fish in view (" + f1(fishV) + ")");
            }
            case "pondHidden" -> {
                if (on) check(occEnt > 0.5, c + "the hidden pond fish were not skipped (" + f2(occEnt) + ")");
                else check(occEnt < 0.01, c + "with the test off pond fish were skipped (" + f2(occEnt) + ")");
            }
            default -> {
            }
        }
        if (!on) check(occSkip < 0.01 && occMini < 0.01 && occEnt < 0.01, c + "the test is off but skipped something");
        miniOccludedFrames = miniFramesSeen = 0;
    }

    /** The pictures of a case with the test on and off: a visible scene looks the same (the hidden ones show the wall either way). */
    private void compare(String what) {
        then(30, () -> {
            String[] ms = modes.split(",");
            for (String m : ms) {
                if (!m.trim().startsWith("on")) continue;
                String off = m.trim().replaceFirst("^on", "off");
                String a = shots.get(what + "_" + m.trim()), b = shots.get(what + "_" + off);
                if (a == null || b == null) continue;
                double d = imageDiff(new File(mc.gameDirectory, "screenshots/" + a), new File(mc.gameDirectory, "screenshots/" + b));
                LOGGER.info("[smoketest] M83 {} picture {} vs {}: {} of the picture differs", what, m.trim(), off, f3(d));
                table.add(String.join("\t", TAG, loader, IrisCompat.shaderPackInUse() ? PACK.replace(".zip", "") : "none", what, "image " + m.trim() + "/" + off,
                        "diff", f3(d)));
                check(d >= 0, what + ": the pictures could not be compared");
                double limit = scene(what) == 0 ? IMAGE_LIMIT_DENSE : IMAGE_LIMIT_STILL;
                check(d <= limit, what + ": the picture with the test on differs from the one with it off (" + f3(d) + " of the picture)");
            }
        });
    }

    /**
     * Share of 16 x 16 pixel blocks below the top quarter (the sky with its clouds) whose mean colour differs by more than 24 in a
     * channel; -1 when a picture is missing. The block means smooth out the small animals and plants that still move; a tank that
     * vanished changes every block it covered (the dense tank about half the picture, the terrarium's sand alone 5 %).
     */
    static double imageDiff(File a, File b) {
        try {
            java.awt.image.BufferedImage ia = javax.imageio.ImageIO.read(a), ib = javax.imageio.ImageIO.read(b);
            if (ia == null || ib == null || ia.getWidth() != ib.getWidth() || ia.getHeight() != ib.getHeight()) return -1;
            int bw = ia.getWidth() / 16, bh = ia.getHeight() / 16;
            long diff = 0, all = 0;
            for (int by = bh / 4; by < bh; by++)
                for (int bx = 0; bx < bw; bx++) {
                    long[] sa = new long[3], sb = new long[3];
                    for (int y = by * 16; y < by * 16 + 16; y++)
                        for (int x = bx * 16; x < bx * 16 + 16; x++) {
                            int p = ia.getRGB(x, y), q = ib.getRGB(x, y);
                            sa[0] += p >> 16 & 255; sa[1] += p >> 8 & 255; sa[2] += p & 255;
                            sb[0] += q >> 16 & 255; sb[1] += q >> 8 & 255; sb[2] += q & 255;
                        }
                    long m = 0;
                    for (int c = 0; c < 3; c++) m = Math.max(m, Math.abs(sa[c] - sb[c]) / 256);
                    if (m > 24) diff++;
                    all++;
                }
            return all == 0 ? -1 : (double) diff / all;
        } catch (Exception e) {
            LOGGER.warn("[smoketest] M83 picture compare: {}", e.toString());
            return -1;
        }
    }

    private void write() {
        if (table.isEmpty()) return;
        try {
            File f = new File(mc.gameDirectory, "m83_" + TAG + ".tsv");
            List<String> lines = new ArrayList<>();
            if (!f.exists()) lines.add("tag\tloader\tpack\tcase\tmode\tseconds\tframes\tfps\tframe_mean_ms\tframe_median_ms\tframe_p95_ms\ttank_draws"
                    + "\ttank_frustum_culled\ttank_occlusion_skipped\ttank_ms\tcritter_ms\tcritters_considered\tcritters_drawn_single\tcritters_out_of_view"
                    + "\tminiature_ms\tminiature_occlusion_skipped\tminiature_occluded\tanimals_occlusion_skipped\tocclusion_tests\tocclusion_rays\tocclusion_ms"
                    + "\tfish\tfish_in_view\tfish_ec_hidden\tec_entities_drawn\tec_entities_skipped\tec_be_drawn\tec_be_skipped\ttank_ec_marked_hidden");
            lines.addAll(table);
            Files.write(f.toPath(), lines, StandardCharsets.UTF_8, StandardOpenOption.CREATE, StandardOpenOption.APPEND);
            LOGGER.info("[smoketest] M83 table {}", f.getAbsolutePath());
        } catch (Exception e) {
            LOGGER.warn("[smoketest] M83 table: {}", e.toString());
        }
    }

    // ------------------------------------------------------------------ Entity Culling (by reflection, no compile dependency)

    private Object ecInstance() {
        try {
            return Class.forName(EC_BASE).getField("instance").get(null);
        } catch (ReflectiveOperationException e) {
            return null;
        }
    }

    private long ecInt(String field) {
        try {
            Object inst = ecInstance();
            Object v = inst.getClass().getField(field).get(inst);
            return ((Number) v).longValue();
        } catch (ReflectiveOperationException | RuntimeException e) {
            return -1;
        }
    }

    /** Entity Culling's culling of entities and block entities off ({@code true}) or on, through its own config switches. */
    private void ecSkip(boolean off) {
        if (!ec) return;
        try {
            Object inst = ecInstance();
            Object cfg = inst.getClass().getField("config").get(inst);
            cfg.getClass().getField("skipEntityCulling").setBoolean(cfg, off);
            cfg.getClass().getField("skipBlockEntityCulling").setBoolean(cfg, off);
        } catch (ReflectiveOperationException | RuntimeException e) {
            problems++;
            LOGGER.error("[smoketest] M83 FAIL: Entity Culling could not be switched: {}", e.toString());
        }
    }

    private String ecConfigDump() {
        try {
            Object inst = ecInstance();
            Object cfg = inst.getClass().getField("config").get(inst);
            StringBuilder sb = new StringBuilder();
            for (String k : new String[] {"tracingDistance", "hitboxLimit", "sleepDelay", "captureRate", "skipEntityCulling", "skipBlockEntityCulling",
                    "blockEntityFrustumCulling", "safeMode"}) {
                try {
                    sb.append(k).append('=').append(cfg.getClass().getField(k).get(cfg)).append(' ');
                } catch (NoSuchFieldException e) {
                    sb.append(k).append("=? ");
                }
            }
            return sb.toString().trim();
        } catch (ReflectiveOperationException | RuntimeException e) {
            return e.toString();
        }
    }

    private static boolean culled(Object o) {
        try {
            Class<?> c = Class.forName(EC_CULLABLE);
            if (!c.isInstance(o)) return false;
            return (boolean) c.getMethod("isCulled").invoke(o);
        } catch (ReflectiveOperationException e) {
            return false;
        }
    }

    static boolean present(String cls) {
        try {
            Class.forName(cls, false, DevClientSmokeM83.class.getClassLoader());
            return true;
        } catch (Throwable t) {
            return false;
        }
    }

    /** The client option {@code render.occlusionCulling}. */
    void occlusion(boolean on) {
        try {
            Object v = Class.forName(CLIENT_CONFIG).getField("OCCLUSION_CULLING").get(null);
            v.getClass().getMethod("set", Object.class).invoke(v, on);
        } catch (ReflectiveOperationException e) {
            check(false, "option occlusionCulling: " + e);
        }
    }

    /** The oracle case: the tank's own drawing off by its distance options (set past their range on purpose, restored after). */
    private void oracle(boolean on) {
        for (String k : new String[] {"TANK_DETAIL_DISTANCE", "MINIATURE_RENDER_DISTANCE"}) {
            try {
                Object v = Class.forName(CLIENT_CONFIG).getField(k).get(null);
                Object val = on ? (Object) 1 : v.getClass().getMethod("getDefault").invoke(v);
                v.getClass().getMethod("set", Object.class).invoke(v, val);
            } catch (ReflectiveOperationException e) {
                check(false, "oracle option " + k + ": " + e);
            }
        }
    }

    // ------------------------------------------------------------------ the client options at their defaults

    private void defaults() {
        try {
            for (java.lang.reflect.Field f : Class.forName(CLIENT_CONFIG).getFields()) {
                if (!java.lang.reflect.Modifier.isStatic(f.getModifiers())) continue;
                Object v = f.get(null);
                if (v == null) continue;
                try {
                    Object cur = v.getClass().getMethod("get").invoke(v), def = v.getClass().getMethod("getDefault").invoke(v);
                    configBefore.put(v, cur);
                    if (!java.util.Objects.equals(cur, def)) v.getClass().getMethod("set", Object.class).invoke(v, def);
                } catch (NoSuchMethodException e) {
                    // the spec itself
                }
            }
        } catch (ReflectiveOperationException e) {
            LOGGER.warn("[smoketest] M83: client options not read: {}", e.toString());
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

    // ------------------------------------------------------------------ the scene

    private void build(ServerPlayer p) {
        ServerLevel level = p.level();
        level.getGameRules().set(net.minecraft.world.level.gamerules.GameRules.ADVANCE_TIME, false, level.getServer());
        org.overengineer.bettacraft.gametest.framework.DevTime.set(level, 4500);
        DevClientWorldTour.clearWeather(level);
        BlockPos origin = p.blockPosition().offset(-20, 0, 70);
        this.origin = origin;
        floor(level, origin.offset(-44, 0, -60), 104, 76);
        BlockPos dmin = origin.offset(0, 1, 0);
        List<BlockPos> blocks = new ArrayList<>();
        for (int y = 0; y < DevShowcaseM801.SY; y++)
            for (int z = 0; z < DevShowcaseM801.SZ; z++) for (int x = 0; x < DevShowcaseM801.SX; x++) blocks.add(dmin.offset(x, y, z));
        TankBlockEntity dc = tank(level, p, blocks, dmin);
        String what = DevShowcaseM801.fillDense(level, dc, 80100L);
        int bettas = DevShowcaseM801.fillBettas(level, dc, 5, 8300L);
        for (int x = 0; x < DevShowcaseM801.SX; x++) {
            level.setBlockAndUpdate(dmin.offset(x, DevShowcaseM801.SY, 1), ModBlocks.TANK_LIGHT.get().defaultBlockState()
                    .setValue(org.overengineer.bettacraft.equipment.TankLightBlock.AXIS, Direction.Axis.X)
                    .setValue(org.overengineer.bettacraft.equipment.TankLightBlock.NEG, x > 0)
                    .setValue(org.overengineer.bettacraft.equipment.TankLightBlock.POS, x < DevShowcaseM801.SX - 1));
        }
        dense = new int[] {dmin.getX(), dmin.getY(), dmin.getZ(), DevShowcaseM801.SX, DevShowcaseM801.SY, DevShowcaseM801.SZ};
        controller = dc.getBlockPos();
        denseRegion = InteriorManager.ensureRegion(level, dc).id();
        // the control wall: the same wall as "hidden", 16 blocks to the east, nothing behind it
        wall(level, dense, CONTROL_DX - 3, CONTROL_DX + DevShowcaseM801.SX + 2, 1, Blocks.STONE_BRICKS.defaultBlockState(), 2);
        // the terrarium: 4 x 2 x 3, sand, two leopard geckos
        BlockPos tmin = dmin.offset(TERR_DX, 0, 0);
        List<BlockPos> tb = new ArrayList<>();
        for (int y = 0; y < 2; y++) for (int z = 0; z < 3; z++) for (int x = 0; x < 4; x++) tb.add(tmin.offset(x, y, z));
        TankBlockEntity tc = tank(level, p, tb, tmin);
        TankInteractions.changeWater(level, tc, -tc.getTank().waterMb());
        tc.getTank().setTankMode(TankModeSetting.TERRARIUM);
        tc.getTank().setName("M83 terrarium");
        ServerLevel in = InteriorManager.interiorLevel(level.getServer());
        var ir = InteriorManager.ensureRegion(level, tc);
        for (int x = 0; x < ir.sizeX(); x++)
            for (int z = 0; z < ir.sizeZ(); z++)
                org.overengineer.bettacraft.tank.interior.Substrate.set(in, new BlockPos(ir.originX() + x, org.overengineer.bettacraft.tank.interior.InteriorRegion.FLOOR_Y,
                        ir.originZ() + z), Blocks.SAND.defaultBlockState(), false);
        tc.markTankChanged();
        terr = new int[] {tmin.getX(), tmin.getY(), tmin.getZ(), 4, 2, 3};
        terrRegion = InteriorManager.ensureRegion(level, tc).id();
        int herps = 0;
        for (int i = 0; i < 2; i++) {
            HerpEntity e = ModEntities.herp(HerpSpecies.LEOPARD_GECKO).create(level, net.minecraft.world.entity.EntitySpawnReason.COMMAND);
            if (e == null) continue;
            e.setFemale(i == 0);
            ItemStack box = e.getBucketItemStack();
            e.saveToBucketTag(box);
            e.discard();
            if (TankInhabitants.insert(level, tc, box, ModEntities.herp(HerpSpecies.LEOPARD_GECKO), null, 0L) == null) herps++;
        }
        // the pond: an open basin of stone, 6 x 2 x 5 of water, six bettas
        BlockPos pmin = dmin.offset(POND_DX, 0, 0);
        pond = new int[] {pmin.getX(), pmin.getY(), pmin.getZ(), 6, 2, 5};
        for (int x = -1; x <= 6; x++)
            for (int z = -1; z <= 5; z++)
                for (int y = 0; y < 2; y++) {
                    boolean rim = x < 0 || x > 5 || z < 0 || z > 4;
                    level.setBlockAndUpdate(pmin.offset(x, y, z), rim ? Blocks.STONE.defaultBlockState() : Blocks.WATER.defaultBlockState());
                }
        int pondFish = 0;
        for (int i = 0; i < 6; i++) {
            BettaEntity b = ModEntities.BETTA.get().create(level, net.minecraft.world.entity.EntitySpawnReason.COMMAND);
            if (b == null) continue;
            b.snapTo(pmin.getX() + 0.8 + i % 3 * 2.0, pmin.getY() + 0.6, pmin.getZ() + 1.2 + i / 3 * 2.4, i * 60F, 0F);
            b.setPersistenceRequired(); // a wild betta far from the player would despawn
            SmokeFreeze.freeze(b, true);
            level.addFreshEntity(b);
            pondFish++;
        }
        built = true;
        LOGGER.info("[smoketest] M83 scene: dense tank {} (controller {}) region {}: {}, {} bettas; terrarium {} with {} geckos; pond {} with {} bettas",
                dmin, controller, denseRegion, what, bettas, tmin, herps, pmin, pondFish);
    }

    /** Steady pictures: every animal of the three scenes stands still. */
    private void freeze(ServerPlayer p) {
        int n = 0;
        for (int[] b : new int[][] {dense, terr, pond}) {
            AABB box = new AABB(b[0], b[1], b[2], b[0] + b[3], b[1] + b[4], b[2] + b[5]).inflate(0.5);
            for (Mob m : p.level().getEntitiesOfClass(Mob.class, box)) {
                SmokeFreeze.freeze(m, true);
                n++;
            }
        }
        LOGGER.info("[smoketest] M83 froze {} animals", n);
    }

    /** The walls of a case: first every case wall goes, then the case's own (stone bricks, leaves). */
    private void walls(ServerLevel level, String what) {
        BlockState air = Blocks.AIR.defaultBlockState(), stone = Blocks.STONE_BRICKS.defaultBlockState();
        for (int[] b : new int[][] {dense, terr}) {
            wall(level, b, -3, b[3] + 2, 1, air, 2);
            wall(level, b, -3, b[3] + 2, 2, air, 2);
        }
        wall(level, pond, -3, pond[3] + 2, 2, air, 7);
        switch (what) {
            case "wall23" -> wall(level, dense, -1, 3, 1, stone, 2);
            case "hidden" -> wall(level, dense, -3, dense[3] + 2, 1, stone, 2);
            case "hidden2", "oracle" -> wall(level, dense, -3, dense[3] + 2, 2, stone, 2);
            case "leaves" -> wall(level, dense, -3, dense[3] + 2, 1, Blocks.OAK_LEAVES.defaultBlockState().setValue(LeavesBlock.PERSISTENT, true), 2);
            case "terrHidden" -> wall(level, terr, -3, terr[3] + 2, 1, stone, 2);
            case "pondHidden" -> wall(level, pond, -3, pond[3] + 2, 2, stone, 7);
            default -> {
            }
        }
    }

    /** A wall {@code before} blocks in front of a scene's front (north), x from {@code fromX} to {@code toX}, {@code above} rows over its top. */
    static void wall(ServerLevel level, int[] at, int fromX, int toX, int before, BlockState state, int above) {
        for (int x = fromX; x <= toX; x++)
            for (int y = -1; y <= at[4] + above; y++) {
                BlockPos pos = new BlockPos(at[0] + x, at[1] + y, at[2] - before);
                level.setBlock(pos, y == -1 && state.isAir() ? Blocks.SMOOTH_STONE.defaultBlockState() : state, Block.UPDATE_ALL);
            }
    }

    static void floor(ServerLevel level, BlockPos min, int sx, int sz) {
        for (int x = 0; x < sx; x++)
            for (int z = 0; z < sz; z++) {
                for (int y = 1; y < 12; y++) {
                    BlockPos pos = min.offset(x, y, z);
                    if (!level.getBlockState(pos).isAir()) level.setBlock(pos, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
                }
                level.setBlock(min.offset(x, 0, z), Blocks.SMOOTH_STONE.defaultBlockState(), Block.UPDATE_CLIENTS);
            }
    }

    static TankBlockEntity tank(ServerLevel level, ServerPlayer p, List<BlockPos> blocks, BlockPos min) {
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
        c.getTank().setName("M83");
        c.getTank().setFront(Direction.NORTH);
        c.getTank().setSignVisible(true);
        c.getTank().setOwner(p.getUUID());
        c.getTank().setWaterTemp(25F);
        c.getTank().setTargetTemp(25F);
        c.getTank().setWaterQuality(1F);
        c.markTankChanged();
        return c;
    }

    // ------------------------------------------------------------------ frame times

    final List<Long> frames = new ArrayList<>();
    boolean measuring;
    private long lastFrame;
    private final Consumer<RenderLevelStageEvent> frameHook = e -> {
        if (e.getStage() != RenderLevelStageEvent.Stage.AFTER_LEVEL || IrisCompat.renderingShadowPass()) return;
        long now = System.nanoTime();
        if (measuring && lastFrame != 0) {
            frames.add(now - lastFrame);
            miniFramesSeen++;
            if (MiniatureStats.tanksOccluded > 0) miniOccludedFrames++;
        }
        lastFrame = now;
    };

    void waitReady(String what, int region) {
        then(1, () -> waited = 0);
        then(1, new Runnable() {
            int calm;

            @Override
            public void run() {
                boolean ready = idle(region);
                calm = ready ? calm + 1 : 0;
                if (calm < 20 && waited++ < 2400) {
                    steps.addFirst(new Step(1, this));
                    return;
                }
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

    static String f3(double d) {
        return String.format(Locale.ROOT, "%.3f", d);
    }

    static String f2(double d) {
        return String.format(Locale.ROOT, "%.2f", d);
    }

    static String f1(double d) {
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
            LOGGER.info("[smoketest] M83 Iris pack {} ({})", pack, enabled);
        } catch (Throwable t) {
            LOGGER.warn("[smoketest] M83 could not switch Iris to {}", pack, t);
        }
    }

    int problems() {
        return problems;
    }

    void check(boolean ok, String what) {
        if (ok) return;
        problems++;
        LOGGER.error("[smoketest] M83 FAIL: {}", what);
    }

    void look(double x, double eyeY, double z, float yaw, float pitch) {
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

    void then(int delay, Runnable action) {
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
            LOGGER.error("[smoketest] M83 FAIL: step threw", e);
        }
        return steps.isEmpty();
    }

    void server(Consumer<ServerPlayer> action) {
        var server = mc.getSingleplayerServer();
        server.execute(() -> action.accept(server.getPlayerList().getPlayers().getFirst()));
    }

    void shot(String what, String mode) {
        mc.gui.toastManager().clear();
        String name = "bettacraft_m83_" + TAG + "_" + what + "_" + mode + ".png";
        shots.put(what + "_" + mode, name);
        Screenshot.grab(mc.gameDirectory, name, mc.gameRenderer.mainRenderTarget(), 1, c -> LOGGER.info("[smoketest] {}", c.getString()));
    }
}
