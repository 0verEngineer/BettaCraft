package org.overengineer.bettacraft.client;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.Deque;
import java.util.List;
import java.util.Locale;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.phys.Vec3;
import org.overengineer.bettacraft.platform.client.ClientEvents;
import org.overengineer.bettacraft.tank.TankBlock;
import org.overengineer.bettacraft.tank.TankBlockEntity;
import org.overengineer.bettacraft.tank.TankData;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * M63b: the real-world tour ({@code gradlew runClient -Psmoketestworldtour}, NeoForge and Fabric, background window; the rule
 * "Rendering-Änderungen: Abnahme in einer echten Welt"). Gradle copies a world (default: the showcase, else this branch's upgrade
 * reference world) to {@code saves/Bettacraft Rundgang} and deletes the copy afterwards; the tour opens it, finds every tank
 * within {@code bettacraft.tour.radius} chunks of the spawn and, for every shader pack of {@code bettacraft.tour.packs} (Iris;
 * "none" = without shaders), takes each tank from the front, the side, above and from just below its water surface, then
 * 360 degree sweeps (with sky) at the corners of the tank area and above its middle. Pictures:
 * {@code tour/<tag>/screenshots/<pack>/<tank or sweep>_<view>.png} (same names in every run, so two runs, e.g. this version
 * and the last release, compare picture by picture: {@code py tools/tour/compare.py}).
 * <p>
 * Guards (fail the run): every sweep view is taken again without the miniatures; outside the screen boxes of the tanks both
 * must be the same (no miniature geometry outside its tank, nothing of it in the sky); the top faces of the tanks carry no
 * glass (an open tank must not look closed). With {@code bettacraft.tour.baseline} (a run of an old release) the guards are
 * only logged.
 */
final class DevClientWorldTour {
    private static final Logger LOGGER = LoggerFactory.getLogger("bettacraft/smoketest");
    static final String WORLD = System.getProperty("bettacraft.tour.world", "Bettacraft Rundgang");
    private static final String TAG = System.getProperty("bettacraft.tour.tag", "run");
    private static final String PACKS = System.getProperty("bettacraft.tour.packs", "none,ComplementaryReimagined_r5.10.zip,BSL_v10.1.8.zip");
    private static final String VIEWS = System.getProperty("bettacraft.tour.views", "front,side,top,below");
    private static final int RADIUS = Integer.getInteger("bettacraft.tour.radius", 16);
    private static final int LIMIT = Integer.getInteger("bettacraft.tour.limit", Integer.MAX_VALUE);
    private static final boolean BASELINE = Boolean.getBoolean("bettacraft.tour.baseline");
    /** M63c: only these tanks ({@code -PtourTanks=t105_-59_33,...}, the ids of the picture names; default all). */
    private static final java.util.Set<String> ONLY = java.util.Set.of(System.getProperty("bettacraft.tour.tanks", "").split(",")).stream()
            .map(String::trim).filter(x -> !x.isEmpty()).collect(java.util.stream.Collectors.toUnmodifiableSet());
    /** M63c: the 360 degree sweeps ({@code -PtourSweeps=false} leaves them out, for a quick look at a few tanks). */
    private static final boolean SWEEPS = !"false".equals(System.getProperty("bettacraft.tour.sweeps"));
    /**
     * M63c: the views of every tank that are also taken without the miniatures, for the colour guard ({@code -PtourMiniCheck=side,below};
     * {@code none} for no check). Default the side view.
     */
    private static final java.util.Set<String> MINI_CHECK = java.util.Set.of(System.getProperty("bettacraft.tour.minicheck", "side").split(","));
    /** Ticks after a teleport before the picture (the client follows the server position, the frame is drawn). */
    private static final int SETTLE = Integer.getInteger("bettacraft.tour.settle", 4);
    private static final int WIDTH = 960, HEIGHT = 540;
    /** The world's ticks stand still during the tour ({@code bettacraft.tour.freeze}, default on): the animals do not move. */
    private static final boolean FREEZE = !"false".equals(System.getProperty("bettacraft.tour.freeze"));
    /** M63d: only the tanks whose name contains one of these (comma separated, any case; {@code -PtourNames}), empty = all. */
    private static final String NAMES = System.getProperty("bettacraft.tour.names", "");

    /** {@code atTarget}: the step waits until the client's camera stands where the last {@link #look} put it (at most 60 ticks). */
    private record Step(int delay, Runnable action, boolean atTarget) {
        Step(int delay, Runnable action) {
            this(delay, action, false);
        }
    }

    /** Where the last {@link #look} puts the camera: x, eye y, z, yaw, pitch. */
    private volatile double[] target;
    private int arrivedFor;
    private int idleWait;

    /** A tank: its box (min inclusive, size) and the side its front faces. */
    record Tank(BlockPos min, int sx, int sy, int sz, Direction front, String name) {
        String id() {
            return "t" + min.getX() + "_" + min.getY() + "_" + min.getZ();
        }

        double cx() {
            return min.getX() + sx / 2.0;
        }

        double cz() {
            return min.getZ() + sz / 2.0;
        }

        double top() {
            return min.getY() + sy;
        }
    }

    private static boolean opened;
    private static int waitTicks;
    private static String lastScreen = "";
    private static DevClientWorldTour tour;
    private final Minecraft mc = Minecraft.getInstance();
    private final Deque<Step> steps = new ArrayDeque<>();
    private int wait;
    private int problems;
    private final List<String> summary = new ArrayList<>();
    private volatile List<Tank> tanks = List.of();
    /** M66 v4: the controller of each found tank, by the tank's min corner. */
    private static final java.util.Map<BlockPos, BlockPos> CONTROLLERS = new java.util.concurrent.ConcurrentHashMap<>();
    private String oldPack;
    private boolean oldEnabled;
    private File out;

    static void register() {
        ClientEvents.SCREEN_OPENING.add(screen -> {
            if (opened && tour == null) LOGGER.info("[smoketest] world tour: screen {}", screen == null ? "none" : screen.getClass().getName());
            if (opened || !(screen instanceof TitleScreen)) return;
            opened = true;
            Minecraft mc = Minecraft.getInstance();
            if (!mc.getLevelSource().levelExists(WORLD)) {
                LOGGER.error("[smoketest] FAILED: world tour: the copy {} is missing (made by Gradle from the source world)", WORLD);
                mc.stop();
                return;
            }
            LOGGER.info("[smoketest] world tour: opening {}", WORLD);
            mc.createWorldOpenFlows().openWorld(WORLD, () -> {
                LOGGER.error("[smoketest] FAILED: world tour: {} could not be opened", WORLD);
                mc.stop();
            });
        });
        ClientEvents.TICK_POST.add(DevClientWorldTour::clientTick);
    }

    private static void clientTick() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.getSingleplayerServer() == null) {
            String cls = mc.gui.screen() == null ? "none" : mc.gui.screen().getClass().getSimpleName();
            if (opened && !cls.equals(lastScreen)) {
                lastScreen = cls;
                LOGGER.info("[smoketest] world tour: tick sees screen {}", cls);
            }
            if (opened && ++waitTicks % 100 == 0) {
                StringBuilder b = new StringBuilder();
                if (mc.gui.screen() != null) for (var w : mc.gui.screen().children()) if (w instanceof net.minecraft.client.gui.components.AbstractWidget aw) b.append('[').append(aw.getMessage().getString()).append(']');
                LOGGER.info("[smoketest] world tour: waiting for the world, screen {} {}", mc.gui.screen() == null ? "none" : mc.gui.screen().getClass().getName(), b);
            }
            confirmScreens(mc);
            return;
        }
        mc.options.pauseOnLostFocus = false;
        // no screen during the tour: the level loading screen of a copied world can stay open, and an open screen pauses the
        // integrated server (the teleports wait)
        if (mc.gui.screen() != null) mc.gui.setScreen(null);
        if (tour == null) {
            mc.getWindow().setWindowed(WIDTH, HEIGHT);
            tour = new DevClientWorldTour();
        }
        try {
            if (tour.tick()) {
                tour.finish();
                mc.stop();
            }
        } catch (RuntimeException e) {
            LOGGER.error("[smoketest] FAILED: world tour", e);
            mc.stop();
        }
    }

    /**
     * After a screen got its widgets (NeoForge: ScreenEvent.Init.Post in DevClientHooks; Fabric: ScreenEvents.AFTER_INIT in
     * FabricClientSmoke): the questions before a world opens are answered at once.
     */
    static void afterInit(net.minecraft.client.gui.screens.Screen screen) {
        if (opened && tour == null && (screen instanceof net.minecraft.client.gui.screens.BackupConfirmScreen
                || screen instanceof net.minecraft.client.gui.screens.ConfirmScreen)) confirmScreens(Minecraft.getInstance(), screen);
    }

    /** A world saved by another version or loader: the client asks first (backup, experimental settings): go on without. */
    private static void confirmScreens(Minecraft mc) {
        if (mc.gui.screen() != null) confirmScreens(mc, mc.gui.screen());
    }

    /** The last screen answered: Fabric initialises a screen several times (resizes); its answer must run once. */
    private static net.minecraft.client.gui.screens.Screen answered;

    private static void confirmScreens(Minecraft mc, net.minecraft.client.gui.screens.Screen screen) {
        if (!(screen instanceof net.minecraft.client.gui.screens.BackupConfirmScreen || screen instanceof net.minecraft.client.gui.screens.ConfirmScreen)) return;
        if (screen == answered) return;
        String skip = net.minecraft.network.chat.Component.translatable("selectWorld.backupJoinSkipButton").getString();
        String proceed = net.minecraft.network.chat.Component.translatable("gui.proceed").getString();
        String yes = net.minecraft.network.chat.Component.translatable("gui.yes").getString();
        net.minecraft.client.gui.components.Button pick = null;
        StringBuilder all = new StringBuilder();
        for (var w : screen.children()) if (w instanceof net.minecraft.client.gui.components.AbstractWidget aw) all.append('[').append(aw.getMessage().getString()).append(']');
        LOGGER.info("[smoketest] world tour: {} with {}", screen.getClass().getSimpleName(), all);
        for (var w : screen.children()) {
            if (!(w instanceof net.minecraft.client.gui.components.Button b) || !b.isActive()) continue;
            String m = b.getMessage().getString();
            if (m.equals(skip) || m.equals(proceed) || m.equals(yes)) pick = b;
        }
        if (pick != null) {
            LOGGER.info("[smoketest] world tour: pressing {} on {}", pick.getMessage().getString(), screen.getClass().getSimpleName());
            answered = screen;
            press(pick);
        }
    }

    private DevClientWorldTour() {
        out = new File(mc.gameDirectory, "tour/" + TAG);
        then(40, () -> {
            org.overengineer.bettacraft.client.DevHud.setHidden(mc, true);
            // M66 v6: -PtourAlgaeMode=off: no algae film drawn (the algae stay in the data): frame times with and without it
            if ("off".equals(System.getProperty("bettacraft.tour.algaemode"))) setStatic("org.overengineer.bettacraft.client.tank.AlgaeFilm", "hiddenForTest", true);
            // M72: -PtourShadows=off: the miniatures cast no shadows in a shader pack's shadow pass (frame times with and without them)
            if ("off".equals(System.getProperty("bettacraft.tour.shadows"))) setStatic("org.overengineer.bettacraft.client.interior.PlantMeshRenderer", "shadows", false);
            // M75: -PtourClipOff=true: the plant meshes are not kept in their tanks (the old code), to prove the plants guard fails then
            if (Boolean.getBoolean("bettacraft.tour.clipoff")) {
                setStatic("org.overengineer.bettacraft.client.interior.PlantClip", "offForTest", true);
                org.overengineer.bettacraft.client.interior.ClientInteriorCache.markAllDirty();
            }
            if (VIEWS.contains("perf") || VIEWS.contains("stroll")) { // M66: frame times need the frame rate uncapped (M66.5: the stroll too)
                mc.options.framerateLimit().set(260);
                mc.options.enableVsync().set(false);
                // M72: since 1.21.2 an unfocused client without input is held at 30 fps after a minute (AFK limit): only when minimized
                mc.options.inactivityFpsLimit().set(net.minecraft.client.InactivityFpsLimit.MINIMIZED);
            }
            mc.options.fovEffectScale().set(0.0);
            mc.options.cloudStatus().set(net.minecraft.client.CloudStatus.OFF);
        });
        then(1, () -> server(p -> {
            ServerLevel level = p.level();
            org.overengineer.bettacraft.gametest.framework.DevTime.set(level, 6000);
            gameRules(level);
            clearWeather(level);
            p.getAbilities().flying = true;
            p.onUpdateAbilities();
            // the animals stand still (the same picture in every run; and the server has less to do)
            if (FREEZE) p.level().getServer().tickRateManager().setFrozen(true);
        }));
        then(1, () -> tanks = findTanks());
        then(1, this::rememberIris);
        then(1, this::plan);
    }

    // ------------------------------------------------------------------ the tour

    private void plan() {
        List<Tank> list = tanks;
        LOGGER.info("[smoketest] world tour: {} tanks within {} chunks of the spawn, packs {}, views {}", list.size(), RADIUS, packs(), VIEWS);
        if (list.isEmpty()) {
            problems++;
            summary.add("FAIL no tanks found");
            return;
        }
        int minX = Integer.MAX_VALUE, minZ = Integer.MAX_VALUE, maxX = Integer.MIN_VALUE, maxZ = Integer.MIN_VALUE, ground = Integer.MAX_VALUE;
        for (Tank t : list) {
            minX = Math.min(minX, t.min().getX());
            minZ = Math.min(minZ, t.min().getZ());
            maxX = Math.max(maxX, t.min().getX() + t.sx());
            maxZ = Math.max(maxZ, t.min().getZ() + t.sz());
            ground = Math.min(ground, t.min().getY());
        }
        int x0 = minX, z0 = minZ, x1 = maxX, z1 = maxZ, gy = ground;
        boolean firstPack = true;
        for (String pack : packs()) {
            String pn = shortName(pack);
            boolean first = firstPack;
            firstPack = false;
            then(1, () -> switchPack(pack));
            String algaeProp = System.getProperty("bettacraft.tour.algae"); // M66: -PtourAlgae=<0..1>: every wet glass face of every tank (client copy) at that level, 0 = none
            if (algaeProp != null) {
                float lvl = Float.parseFloat(algaeProp);
                then(1, () -> {
                    for (Tank t : list) {
                        if (mc.level != null && org.overengineer.bettacraft.tank.TankMultiblock.getController(mc.level, t.min()) instanceof TankBlockEntity be) {
                            be.getTank().algae().clear();
                            if (lvl != 0) { // a negative level: every face at a random level (seeded), the stages mixed like in a grown tank
                                java.util.Random rnd = new java.util.Random(7);
                                for (var f : org.overengineer.bettacraft.tank.algae.TankAlgae.wetFaces(be.getTank())) if (algaeWall(t, f.dir())) org.overengineer.bettacraft.tank.algae.AlgaeSim.set(be.getTank().algae(), f.pos(), f.dir(), lvl > 0 ? lvl : 0.15F + 0.85F * rnd.nextFloat());
                            }
                            callStatic("org.overengineer.bettacraft.client.tank.AlgaeFilm", "update", be); // M66 v6: the film is in the chunk mesh
                        }
                    }
                });
                // M66 v4: the server's copy too, or its next update takes the algae away again (v6: always; on Fabric the client gets
                // the tanks' block entity data again after the tour set its algae)
                then(1, () -> server(p -> {
                    for (Tank t : list) {
                        if (org.overengineer.bettacraft.tank.TankMultiblock.getController(p.level(), t.min()) instanceof TankBlockEntity be && be.getTank() != null) {
                            be.getTank().algae().clear();
                            java.util.Random rnd = new java.util.Random(7);
                            if (lvl != 0) for (var f : org.overengineer.bettacraft.tank.algae.TankAlgae.wetFaces(be.getTank())) org.overengineer.bettacraft.tank.algae.AlgaeSim.set(be.getTank().algae(), f.pos(), f.dir(), lvl > 0 ? lvl : 0.15F + 0.85F * rnd.nextFloat());
                            be.markTankChanged();
                        }
                    }
                }));
            }
            then(1, () -> look(x0 - 6, gy + 4, z0 - 6, -45F, 10F));
            // shader compile and the rebuild of the chunks and miniatures
            then(240, () -> logPack(pack));
            if (first) then(0, () -> {});
            if (VIEWS.contains("stroll")) strollViews(pn, list, gy);
            if (VIEWS.contains("linger")) lingerViews(pn, list);
            for (Tank t : list) {
                if (!ONLY.isEmpty() && !ONLY.contains(t.id())) continue;
                for (String v : VIEWS.split(",")) {
                    String view = v.trim();
                    if (view.equals("break")) {
                        breakViews(pn, t, list);
                        continue;
                    }
                    if (view.equals("stroll") || view.equals("linger")) continue; // M66.5: one walk through all rows, see strollViews
                    if (view.equals("perf")) { // M66: the frame rate in front of the tank (three one second samples), perf.tsv
                        double[] pc = clear(camera(t, "front"), list, t);
                        if (pc == null) continue;
                        then(1, () -> lookAt(pc[0], pc[1], pc[2], new Vec3(pc[3], pc[4], pc[5])));
                        thenAt(SETTLE, () -> {});
                        then(40, () -> {});
                        int[] fps = new int[3];
                        long[][] ft = new long[3][];
                        for (int k = 0; k < 3; k++) {
                            int kk = k;
                            then(22, () -> fps[kk] = mc.getFps());
                            // M66 v4: the frame times of the last 240 frames too (spikes; the frame rate is a mean)
                            then(44, () -> ft[kk] = frameTimes());
                        }
                        // M66 v4: the same view without the miniatures (what they cost) and a picture of the view
                        int[] noMini = new int[1];
                        then(1, () -> hideMiniatures(true, false));
                        then(44, () -> noMini[0] = mc.getFps());
                        then(1, () -> hideMiniatures(false, false));
                        thenAt(SETTLE, () -> shot(pn, t.id() + "_perf"));
                        then(1, () -> perf(pn, t, fps, ft, noMini[0]));
                        continue;
                    }
                    if (view.equals("plants") || view.equals("approach")) { // M70: the plant comparison (fixed distances) and the walk towards a tank
                        plantViews(pn, t, list, view.equals("approach"));
                        continue;
                    }
                    if (view.equals("pop")) { // M66 v4: the camera walks away from the tank on the side away from its controller, a picture every 2 blocks of controller distance 36..60
                        popViews(pn, t);
                        continue;
                    }
                    if (view.startsWith("walk")) { // M66: "walk<distance factor>": the camera walks 4 m sideways in 40 steps of 10 cm, a picture each (flicker: single pictures that differ from both neighbours)
                        double[] wc = clear(camera(t, "front"), list, t);
                        if (wc == null) continue;
                        double dist = view.length() > 4 ? Double.parseDouble(view.substring(4)) : 1.0;
                        Direction wf = t.front() == null || t.front().getAxis() == Direction.Axis.Y ? Direction.NORTH : t.front();
                        Direction ws = wf.getClockWise();
                        for (int k = 0; k < 40; k++) {
                            double o = (k - 20) * 0.1;
                            double px = t.cx() + (wc[0] - t.cx()) * dist + ws.getStepX() * o, pz = t.cz() + (wc[2] - t.cz()) * dist + ws.getStepZ() * o;
                            int kk = k;
                            then(1, () -> lookAt(px, wc[1], pz, new Vec3(wc[3], wc[4], wc[5])));
                            thenAt(2, () -> shot(pn, t.id() + "_walk" + (int) Math.round(dist * 10) + "_" + String.format("%02d", kk)));
                        }
                        continue;
                    }
                    if (view.startsWith("edge")) { // M66 v6: "edge<distance factor>": the camera looks at the front right edge of the tank across the corner and walks 2 m sideways in 40 steps of 5 cm, a picture each
                        Direction ef = t.front() == null || t.front().getAxis() == Direction.Axis.Y ? Direction.NORTH : t.front();
                        Direction es = ef.getClockWise();
                        double dist = view.length() > 4 ? Double.parseDouble(view.substring(4)) : 1.0;
                        int width = ef.getAxis() == Direction.Axis.Z ? t.sx() : t.sz(), depth = ef.getAxis() == Direction.Axis.Z ? t.sz() : t.sx();
                        // the vertical edge between the front and the right side
                        double ex = t.cx() + ef.getStepX() * depth / 2.0 + es.getStepX() * width / 2.0, ez = t.cz() + ef.getStepZ() * depth / 2.0 + es.getStepZ() * width / 2.0;
                        double ey = t.min().getY() + t.sy() / 2.0;
                        double d = (Math.max(Math.max(width, depth), t.sy()) * 0.7 + 2) * dist / Math.sqrt(2);
                        double bx = ex + (ef.getStepX() + es.getStepX()) * d, bz = ez + (ef.getStepZ() + es.getStepZ()) * d;
                        // sideways = across the diagonal view
                        double sx = (ef.getStepX() - es.getStepX()) / Math.sqrt(2), sz = (ef.getStepZ() - es.getStepZ()) / Math.sqrt(2);
                        double[] ec = clear(new double[]{bx, ey + 0.4, bz, ex, ey, ez}, list, t);
                        for (int k = 0; k < 40; k++) {
                            double o = (k - 20) * 0.05;
                            int kk = k;
                            then(1, () -> lookAt(ec[0] + sx * o, ec[1], ec[2] + sz * o, new Vec3(ec[3] + sx * o, ec[4], ec[5] + sz * o)));
                            thenAt(2, () -> shot(pn, t.id() + "_edge" + (int) Math.round(dist * 10) + "_" + String.format("%02d", kk)));
                        }
                        continue;
                    }
                    if (view.startsWith("jitter")) { // M66: the same view five times, the camera moved 3 cm sideways each time (flicker: the pictures differ), "jitter<distance factor>"
                        double[] jc = clear(camera(t, "front"), list, t);
                        if (jc == null) continue;
                        double dist = view.length() > 6 ? Double.parseDouble(view.substring(6)) : 1.0;
                        Direction jf = t.front() == null || t.front().getAxis() == Direction.Axis.Y ? Direction.NORTH : t.front();
                        Direction js = jf.getClockWise();
                        double cx0 = t.cx(), cz0 = t.cz();
                        for (int k = 0; k < 5; k++) {
                            double o = k * 0.03;
                            double px = cx0 + (jc[0] - cx0) * dist + js.getStepX() * o, pz = cz0 + (jc[2] - cz0) * dist + js.getStepZ() * o;
                            int kk = k;
                            then(1, () -> lookAt(px, jc[1], pz, new Vec3(jc[3], jc[4], jc[5])));
                            thenAt(SETTLE, () -> shot(pn, t.id() + "_jit" + (int) Math.round(dist * 10) + "_" + kk));
                        }
                        continue;
                    }
                    double[] cam = clear(camera(t, view), list, t);
                    if (cam == null) continue;
                    then(1, () -> lookAt(cam[0], cam[1], cam[2], new Vec3(cam[3], cam[4], cam[5])));
                    thenAt(SETTLE, () -> shot(pn, t.id() + "_" + view));
                    if (MINI_CHECK.contains(view) && hideMiniatures(true, true)) {
                        // M63c: the same view without the miniatures: the miniature must show in colour (see miniatureColourGuard)
                        then(1, () -> hideMiniatures(true, false));
                        then(SETTLE, () -> shot(pn, t.id() + "_" + view + "_nomini"));
                        then(1, () -> hideMiniatures(false, false));
                        then(SETTLE, () -> shot(pn, t.id() + "_" + view + "_again"));
                        then(1, () -> measureMiniature(pn, t, view, cam));
                    }
                    if (first && view.equals(VIEWS.split(",")[0].trim())) then(0, () -> checkTop(t));
                    then(0, () -> checkPlants(t, pn + " " + view));
                }
            }
            // 360 degree sweeps (pitch -20: sky; 25: ground) at the four corners outside the tank area and high above its middle
            double[][] spots = {{x0 - 10, gy + 4, z0 - 10}, {x1 + 10, gy + 4, z0 - 10}, {x0 - 10, gy + 4, z1 + 10}, {x1 + 10, gy + 4, z1 + 10},
                    {(x0 + x1) / 2.0, gy + 40, (z0 + z1) / 2.0}};
            // M63d: a run of only the break view leaves out the sweeps
            for (int s = 0; SWEEPS && s < (VIEWS.trim().equals("break") || VIEWS.trim().equals("perf") || VIEWS.trim().equals("stroll") || VIEWS.trim().equals("pop") || VIEWS.trim().equals("plants") || VIEWS.trim().equals("approach") || VIEWS.trim().equals("plants,approach") || VIEWS.trim().startsWith("jitter") || VIEWS.trim().startsWith("walk") || VIEWS.trim().startsWith("edge") ? 0 : spots.length); s++) {
                double[] sp = spots[s];
                for (int yaw = 0; yaw < 360; yaw += 45) {
                    for (float pitch : new float[]{-20F, 25F}) {
                        String view = "sweep" + s + "_y" + yaw + "_p" + (int) pitch;
                        float fy = yaw;
                        boolean firstAtSpot = yaw == 0 && pitch < 0;
                        then(1, () -> look(sp[0], sp[1], sp[2], fy, pitch));
                        // a new spot: the chunks around it load and fade in first
                        thenAt(firstAtSpot ? 100 : SETTLE + 6, () -> shot(pn, view));
                        if (hideMiniatures(true, true)) {
                            then(1, () -> hideMiniatures(true, false));
                            then(SETTLE, () -> shot(pn, view + "_nomini"));
                            then(1, () -> hideMiniatures(false, false));
                            then(SETTLE, () -> shot(pn, view + "_again"));
                            then(4, () -> miniatureGuard(pn, view, sp[0], sp[1], sp[2], fy, pitch));
                        }
                    }
                }
            }
        }
        then(1, this::openTopGuard);
        then(40, this::miniatureColourGuard); // the last screenshots are written meanwhile
        then(1, this::plantsGuard);
        then(1, this::restoreIris);
    }

    /** M66 v5: -PtourAlgaeWalls=front|back|all: the walls that get algae (front: the glass the front camera looks through; back: the opposite one). */
    private static boolean algaeWall(Tank t, int dir) {
        String w = System.getProperty("bettacraft.tour.algaewalls", "all");
        if (w.equals("all")) return true;
        Direction f = t.front() == null || t.front().getAxis() == Direction.Axis.Y ? Direction.NORTH : t.front();
        boolean front = org.overengineer.bettacraft.tank.algae.AlgaeSim.stepX(dir) == f.getStepX() && org.overengineer.bettacraft.tank.algae.AlgaeSim.stepZ(dir) == f.getStepZ();
        boolean back = org.overengineer.bettacraft.tank.algae.AlgaeSim.stepX(dir) == -f.getStepX() && org.overengineer.bettacraft.tank.algae.AlgaeSim.stepZ(dir) == -f.getStepZ();
        return w.equals("front") ? front : w.equals("back") ? back : true;
    }

    /** {x, eyeY, z, targetX, targetY, targetZ} of one view of a tank, null when it has no such view. */
    static double[] camera(Tank t, String view) {
        Direction f = t.front() == null || t.front().getAxis() == Direction.Axis.Y ? Direction.NORTH : t.front();
        // width along the front, depth away from it
        int width = f.getAxis() == Direction.Axis.Z ? t.sx() : t.sz(), depth = f.getAxis() == Direction.Axis.Z ? t.sz() : t.sx();
        double cx = t.cx(), cz = t.cz(), cy = t.min().getY() + t.sy() / 2.0;
        // the outer face of the front and the centre of the box
        double fx = cx + f.getStepX() * (depth / 2.0), fz = cz + f.getStepZ() * (depth / 2.0);
        Direction side = f.getClockWise();
        double sideHalf = width / 2.0;
        switch (view) {
            case "front" -> {
                double d = Math.max(width * 0.95, t.sy() * 1.6) + 1.5;
                return new double[]{fx + f.getStepX() * d, cy + 0.4, fz + f.getStepZ() * d, cx, cy, cz};
            }
            case "side" -> {
                // close to the side face (the showcase tanks stand a few blocks apart: farther away the camera is in the next one)
                double d = Math.min(Math.max(depth * 0.9, t.sy() * 1.2) + 1.0, 2.6);
                return new double[]{cx + side.getStepX() * (sideHalf + d), cy + 0.4, cz + side.getStepZ() * (sideHalf + d), cx, cy, cz};
            }
            case "top" -> {
                double d = Math.max(width, depth) * 0.55 + 1.5;
                return new double[]{fx + f.getStepX() * d * 0.6, t.top() + d, fz + f.getStepZ() * d * 0.6, cx, t.top() - 0.2, cz};
            }
            case "below" -> {
                // just below the water surface, outside the front glass, looking slightly up across the surface
                double d = Math.max(1.4, width * 0.25);
                double far = depth / 2.0;
                return new double[]{fx + f.getStepX() * d, t.top() - 0.35, fz + f.getStepZ() * d, cx - f.getStepX() * far, t.top() + 0.15, cz - f.getStepZ() * far};
            }
            default -> {
                return null;
            }
        }
    }

    /** A camera inside another tank (its water would fill the picture) goes up to just above that tank's top. */
    static double[] clear(double[] cam, List<Tank> all, Tank own) {
        if (cam == null) return null;
        for (int pass = 0; pass < 3; pass++) {
            boolean moved = false;
            for (Tank o : all) {
                if (o == own) continue;
                if (cam[0] > o.min().getX() - 0.3 && cam[0] < o.min().getX() + o.sx() + 0.3 && cam[2] > o.min().getZ() - 0.3
                        && cam[2] < o.min().getZ() + o.sz() + 0.3 && cam[1] > o.min().getY() - 0.3 && cam[1] < o.top() + 0.3) {
                    cam[1] = o.top() + 0.6;
                    moved = true;
                }
            }
            if (!moved) break;
        }
        return cam;
    }

    /** The tank controllers in the chunks within {@link #RADIUS} of the spawn (loaded on the server), sorted by position. */
    private List<Tank> findTanks() {
        var server = mc.getSingleplayerServer();
        return server.submit(() -> {
            ServerLevel level = server.overworld();
            BlockPos spawn = spawn(level);
            List<Tank> found = new ArrayList<>();
            int cx = spawn.getX() >> 4, cz = spawn.getZ() >> 4;
            for (int x = cx - RADIUS; x <= cx + RADIUS; x++)
                for (int z = cz - RADIUS; z <= cz + RADIUS; z++) {
                    LevelChunk chunk = level.getChunk(x, z);
                    for (BlockEntity be : chunk.getBlockEntities().values()) {
                        if (!(be instanceof TankBlockEntity tb) || !tb.isController() || tb.getTank() == null) continue;
                        TankData t = tb.getTank();
                        found.add(new Tank(t.min(), t.sizeX(), t.sizeY(), t.sizeZ(), t.front(), t.name()));
                        CONTROLLERS.put(t.min().immutable(), tb.getBlockPos().immutable());
                    }
                }
            int minVol = Integer.getInteger("bettacraft.tour.minvolume", 0);
            found.removeIf(t -> t.sx() * t.sy() * t.sz() < minVol);
            if (!NAMES.isBlank()) found.removeIf(t -> java.util.Arrays.stream(NAMES.split(",")).map(String::trim).filter(n -> !n.isEmpty())
                    .noneMatch(n -> t.name() != null && t.name().toLowerCase(Locale.ROOT).contains(n.toLowerCase(Locale.ROOT))));
            found.sort(Comparator.comparingInt((Tank t) -> t.min().getZ()).thenComparingInt(t -> t.min().getX()).thenComparingInt(t -> t.min().getY()));
            return found.size() > LIMIT ? new ArrayList<>(found.subList(0, LIMIT)) : found;
        }).join();
    }

    // ------------------------------------------------------------------ M63d: the refused break

    /** M63d: the block the player is breaking (every client tick, like holding the attack key), or null. */
    private volatile BlockPos breaking;
    private Direction breakFace = Direction.NORTH;
    private int breakAttempts, breakStage = -1;
    private Object breakEntity;
    /** M63d: the server's block states and tank block entity data around the target before the break. */
    private volatile java.util.Map<BlockPos, String> breakBefore = java.util.Map.of();

    /**
     * M63d (view {@code break}, {@code -PtourViews=break}): the report of M63d in the real world. The tank from the front with
     * and without the miniatures; then the player, in survival and close to it, holds the attack key on the lower right block
     * of the front (as seen from the front) until the client has finished two attempts (the server refuses: break protection
     * of the showcase, animals); back at the front the same two pictures. Guard: the pictures equal the ones before, and the
     * client's block states and tank block entity data of the blocks around the target equal the server's.
     */
    private void breakViews(String pn, Tank t, List<Tank> all) {
        Direction f = t.front() == null || t.front().getAxis() == Direction.Axis.Y ? Direction.NORTH : t.front();
        // the viewer looks against the front; his right hand side is the front's counter-clockwise neighbour
        Direction right = f.getCounterClockWise();
        int width = f.getAxis() == Direction.Axis.Z ? t.sx() : t.sz(), depth = f.getAxis() == Direction.Axis.Z ? t.sz() : t.sx();
        // the box's lower front right corner block
        int bx = f == Direction.EAST ? t.sx() - 1 : f == Direction.WEST ? 0 : right == Direction.EAST ? t.sx() - 1 : 0;
        int bz = f == Direction.SOUTH ? t.sz() - 1 : f == Direction.NORTH ? 0 : right == Direction.SOUTH ? t.sz() - 1 : 0;
        BlockPos target = t.min().offset(bx, 0, bz);
        double[] cam = clear(camera(t, "front"), all, t);
        String id = t.id() + "_break";
        then(1, () -> lookAt(cam[0], cam[1], cam[2], new Vec3(cam[3], cam[4], cam[5])));
        thenAt(SETTLE + 10, () -> shot(pn, id + "_before"));
        if (hideMiniatures(true, true)) {
            then(1, () -> hideMiniatures(true, false));
            then(SETTLE, () -> shot(pn, id + "_before_nomini"));
            then(1, () -> hideMiniatures(false, false));
        }
        then(1, () -> breakBefore = around(target, true));
        then(1, () -> server(p -> {
            p.setGameMode(net.minecraft.world.level.GameType.SURVIVAL);
            p.getAbilities().mayfly = true;
            p.getAbilities().flying = true;
            p.onUpdateAbilities();
        }));
        // 2.2 blocks in front of the target block, at its height, looking at it
        double ex = target.getX() + 0.5 + f.getStepX() * 2.7, ez = target.getZ() + 0.5 + f.getStepZ() * 2.7;
        then(1, () -> lookAt(ex, target.getY() + 0.6, ez, new Vec3(target.getX() + 0.5, target.getY() + 0.5, target.getZ() + 0.5)));
        thenAt(SETTLE, () -> {
            breakFace = f;
            breakAttempts = 0;
            breakStage = -1;
            breakEntity = mc.level.getBlockEntity(target);
            breaking = target;
        });
        then(140, () -> {
            breaking = null;
            if (mc.gameMode != null) mc.gameMode.stopDestroyBlock();
            // the crack of the last attempt stays drawn otherwise (stopDestroyBlock leaves it when the client is between attempts)
            mc.level.destroyBlockProgress(mc.player.getId(), target, -1);
        });
        then(40, () -> server(p -> {
            p.setGameMode(net.minecraft.world.level.GameType.CREATIVE);
            p.getAbilities().flying = true;
            p.onUpdateAbilities();
        }));
        then(1, () -> lookAt(cam[0], cam[1], cam[2], new Vec3(cam[3], cam[4], cam[5])));
        thenAt(SETTLE + 10, () -> shot(pn, id + "_after"));
        if (hideMiniatures(true, true)) {
            then(1, () -> hideMiniatures(true, false));
            then(SETTLE, () -> shot(pn, id + "_after_nomini"));
            then(1, () -> hideMiniatures(false, false));
        }
        then(4, () -> breakGuard(pn, t, id, target, cam));
    }

    /** One client tick of the attack key held on {@link #breaking}. */
    private void breakTick() {
        BlockPos pos = breaking;
        if (pos == null || mc.gameMode == null || mc.player == null || mc.level == null) return;
        if (mc.level.getBlockState(pos).getBlock() instanceof TankBlock && mc.gameMode.continueDestroyBlock(pos, breakFace))
            mc.player.swing(net.minecraft.world.InteractionHand.MAIN_HAND, net.minecraft.world.item.component.SwingAnimation.DEFAULT, false);
        int stage = mc.gameMode.getDestroyStage();
        if (breakStage >= 7 && stage < 0) breakAttempts++;
        breakStage = stage;
    }

    /** The block states and tank block entity data (controller, glass, style) of the 3 x 3 x 3 blocks around a block, server or client. */
    private java.util.Map<BlockPos, String> around(BlockPos c, boolean onServer) {
        java.util.function.Supplier<java.util.Map<BlockPos, String>> read = () -> {
            net.minecraft.world.level.Level level = onServer ? mc.getSingleplayerServer().overworld() : mc.level;
            java.util.Map<BlockPos, String> m = new java.util.LinkedHashMap<>();
            for (BlockPos p : BlockPos.betweenClosed(c.offset(-1, -1, -1), c.offset(1, 1, 1))) {
                StringBuilder b = new StringBuilder(level.getBlockState(p).toString());
                if (level.getBlockEntity(p) instanceof TankBlockEntity be)
                    b.append(" controller ").append(be.getControllerPos()).append(" glass ").append(be.getGlassId()).append(" style ").append(be.getStyle());
                m.put(p.immutable(), b.toString());
            }
            return m;
        };
        return onServer ? mc.getSingleplayerServer().submit(read::get).join() : read.get();
    }

    private void breakGuard(String pack, Tank t, String id, BlockPos target, double[] cam) {
        java.util.Map<BlockPos, String> server = around(target, true), client = around(target, false);
        List<String> wrong = new ArrayList<>();
        for (var e : server.entrySet()) if (!e.getValue().equals(client.get(e.getKey()))) wrong.add(e.getKey().toShortString() + " client " + client.get(e.getKey()) + " server " + e.getValue());
        boolean kept = server.equals(breakBefore);
        boolean recreated = mc.level.getBlockEntity(target) != breakEntity;
        // the pictures inside the tank's screen box only
        double dx = cam[3] - cam[0], dy = cam[4] - cam[1], dz = cam[5] - cam[2];
        float yaw = (float) (Math.toDegrees(Math.atan2(dz, dx)) - 90.0), pitch = (float) -Math.toDegrees(Math.atan2(dy, Math.sqrt(dx * dx + dz * dz)));
        double with = differ(pack, id + "_before", id + "_after", t, cam, yaw, pitch),
                without = hideMiniatures(true, true) ? differ(pack, id + "_before_nomini", id + "_after_nomini", t, cam, yaw, pitch) : 0;
        boolean ok = kept && wrong.isEmpty() && breakAttempts > 0 && with >= 0 && without >= 0 && with <= BREAK_PICTURE_LIMIT && without <= BREAK_PICTURE_LIMIT;
        guard(ok, String.format(Locale.ROOT, "break %s %s (%s) at %s: %d attempts, server kept it %s, client block entity recreated %s, %d client/server differences%s; "
                        + "pictures differ %.2f %% (with the miniatures) and %.2f %% (without) in the tank's box", pack, t.id(), t.name(), target.toShortString(), breakAttempts, kept, recreated,
                wrong.size(), wrong.isEmpty() ? "" : " " + wrong, with, without));
    }

    /**
     * M63d: at most this share (percent) of the pixels in the tank's screen box may differ after the refused break (the world's
     * ticks stand still, players and the network go on: the break particles; a lost block entity took the miniature and the
     * sign: about 5 %).
     */
    private static final double BREAK_PICTURE_LIMIT = 1.0;

    /** The share (percent) of clearly different pixels of two pictures of this pack in a tank's screen box, -1 when one is missing. */
    private double differ(String pack, String a, String b, Tank t, double[] cam, float yaw, float pitch) {
        File dir = new File(out, "screenshots/" + pack);
        try {
            java.awt.image.BufferedImage ia = javax.imageio.ImageIO.read(new File(dir, a + ".png")), ib = javax.imageio.ImageIO.read(new File(dir, b + ".png"));
            if (ia == null || ib == null || ia.getWidth() != ib.getWidth() || ia.getHeight() != ib.getHeight()) return -1;
            int w = ia.getWidth(), h = ia.getHeight();
            boolean[] mask = new boolean[w * h];
            if (maskBox(mask, w, h, t, cam[0], cam[1], cam[2], yaw, pitch, mc.options.fov().get()) == 0) java.util.Arrays.fill(mask, true);
            long differ = 0, total = 0;
            for (int y = 0; y < h; y++) for (int x = 0; x < w; x++) {
                if (!mask[y * w + x]) continue;
                total++;
                if (delta(ia.getRGB(x, y), ib.getRGB(x, y)) > 48) differ++;
            }
            return total == 0 ? -1 : differ * 100.0 / total;
        } catch (IOException e) {
            return -1;
        }
    }

    // ------------------------------------------------------------------ guards

    private int topBlocks, topsWithGlass, frontsChecked, frontsWithGlass, tanksTopChecked;
    private final List<String> topsBad = new ArrayList<>(), topsMissing = new ArrayList<>();

    /**
     * Guard, per tank while the camera is at it (its chunks are loaded on the client): the top faces carry no glass. The model's
     * quads of the up side of every top block (no tank block above; without block entity data the model draws the textured
     * style with vanilla glass) may only be the edge lines; the front faces must have glass (the check sees glass at all).
     */
    private void checkTop(Tank t) {
        RandomSource rand = RandomSource.create(42);
        Direction f = t.front() == null || t.front().getAxis() == Direction.Axis.Y ? Direction.NORTH : t.front();
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
        int found = 0;
        for (int x = 0; x < t.sx(); x++)
            for (int z = 0; z < t.sz(); z++)
                for (int y = t.sy() - 1; y >= 0; y--) {
                    p.set(t.min().getX() + x, t.min().getY() + y, t.min().getZ() + z);
                    BlockState s = mc.level.getBlockState(p);
                    if (!(s.getBlock() instanceof TankBlock)) continue;
                    found++;
                    if (mc.level.getBlockState(p.above()).getBlock() instanceof TankBlock) break;
                    topBlocks++;
                    if (glassQuads(s, Direction.UP, rand) > 0) {
                        topsWithGlass++;
                        if (topsBad.size() < 5) topsBad.add(t.name() + " " + p.toShortString());
                    }
                    if (!(mc.level.getBlockState(p.relative(f)).getBlock() instanceof TankBlock)) {
                        frontsChecked++;
                        if (glassQuads(s, f, rand) > 0) frontsWithGlass++;
                    }
                    break;
                }
        if (found == 0) {
            if (topsMissing.size() < 5) topsMissing.add(t.id());
        } else {
            tanksTopChecked++;
        }
    }

    // M75: the plant meshes of the miniatures stay in their tanks
    private int plantTanks, plantStatic, plantSway;
    private float plantWorstStatic, plantWorstSway;
    private final java.util.Map<String, String> plantsBad = new java.util.LinkedHashMap<>();

    /**
     * M75 guard, per tank at every view: how far the plant meshes of its miniature reach out of the tank, measured on the
     * vertices themselves (the static leaves as written into their buffers, the swaying meshes as drawn, at full sway and coral
     * motion). The picture guard of the sweeps did not see the anemone's disc a third of a block out of the glass: its mask is
     * the tank's whole screen box with half a block and 12 pixels around it, and from ten blocks away the rest was far below 0.3 %.
     */
    private void checkPlants(Tank t, String where) {
        for (TankBlockEntity be : TankBlockEntity.CLIENT_CONTROLLERS) {
            TankData td = be.getTank();
            if (td == null || be.getLevel() != mc.level || !td.min().equals(t.min())) continue;
            float[] o = org.overengineer.bettacraft.client.interior.MiniaturePlants.outside(td, org.overengineer.bettacraft.client.interior.SwayClock.last());
            if (o == null || o[2] + o[3] == 0) return;
            plantTanks++;
            plantStatic += (int) o[2];
            plantSway += (int) o[3];
            plantWorstStatic = Math.max(plantWorstStatic, o[0]);
            plantWorstSway = Math.max(plantWorstSway, o[1]);
            if ((o[0] > PLANT_TOLERANCE || o[1] > PLANT_TOLERANCE) && plantsBad.size() < 12) {
                plantsBad.putIfAbsent(t.id(), String.format(Locale.ROOT, "%s (%s, %s): static %.2f, swaying %.2f", t.id(), t.name(), where, o[0], o[1]));
            }
            return;
        }
    }

    /** M75: interior blocks a plant mesh may lie out of its tank (rounding). */
    private static final float PLANT_TOLERANCE = 0.01F;

    private void plantsGuard() {
        if (plantTanks == 0) {
            String l = "SKIP plants in their tanks: no miniature with mesh plants was looked at";
            summary.add(l);
            LOGGER.info("[smoketest] world tour guard {}", l);
            return;
        }
        guard(plantsBad.isEmpty(), String.format(Locale.ROOT, "plants in their tanks: %d looks at tanks with mesh plants (%d static plants, %d swaying meshes), "
                + "furthest out of the tank: static %.3f, swaying %.3f interior blocks %s", plantTanks, plantStatic, plantSway, plantWorstStatic, plantWorstSway, plantsBad.values()));
    }

    private void openTopGuard() {
        // the tops are looked at with the first view of every tank: a tour whose first view is none of the ordinary ones
        // (break, perf, stroll, jitter ...) looks at no top, the guard does not apply (skipped with the reason, never a pass)
        String firstView = VIEWS.split(",")[0].trim();
        if (tanksTopChecked == 0 && topsMissing.isEmpty() && !List.of("front", "side", "top", "below").contains(firstView)) {
            String l = "SKIP open tops: the first view '" + firstView + "' of -PtourViews " + VIEWS + " is no ordinary view, no top was looked at";
            summary.add(l);
            LOGGER.info("[smoketest] world tour guard {}", l);
            return;
        }
        // otherwise nothing checked is no pass: at least one top block, and a front face to show that the check sees glass at all
        boolean ok = topBlocks > 0 && frontsChecked > 0 && topsWithGlass == 0 && topsMissing.isEmpty() && frontsWithGlass > 0;
        guard(ok, String.format(Locale.ROOT, "open tops: %d top blocks of %d tanks (%d not loaded %s), %d with glass on top %s; front faces with glass %d of %d",
                topBlocks, tanksTopChecked, tanks.size() - tanksTopChecked, topsMissing, topsWithGlass, topsBad, frontsWithGlass, frontsChecked));
    }

    /** The quads of one side of a tank block state that are not the edge lines (the glass). */
    private int glassQuads(BlockState s, Direction side, RandomSource rand) {
        int n = 0;
        for (var q : modelQuads(s, side, rand)) {
            if (!spriteName(q).contains("tank_edge")) n++;
        }
        return n;
    }

    /** Our model's quads of one side of a tank block state, all layers, without block entity data. */
    private List<net.minecraft.client.resources.model.geometry.BakedQuad> modelQuads(BlockState s, Direction side, RandomSource rand) {
        // the loader's adapter (NeoDynamicModel, FabricDynamicModel) holds our model: dynamic() on every version and loader
        Object model = mc.getModelManager().getBlockStateModelSet().get(s);
        org.overengineer.bettacraft.platform.client.DynamicModel dm;
        try {
            dm = (org.overengineer.bettacraft.platform.client.DynamicModel) model.getClass().getMethod("dynamic").invoke(model);
        } catch (NoSuchMethodException e) {
            // 1.21.1: the block state's model wraps ours (a multipart model of the tank's states): its quads without render data
            return org.overengineer.bettacraft.platform.client.ClientPlatform.get().quads(mc.getModelManager().getBlockStateModelSet().get(s), s, side, rand, null);
        } catch (ReflectiveOperationException | ClassCastException e) {
            throw new IllegalStateException("the tank block has no Bettacraft model: " + model.getClass().getName(), e);
        }
        return dm.quads(s, side, rand, org.overengineer.bettacraft.platform.model.ModelValues.EMPTY, null);
    }

    private static String spriteName(net.minecraft.client.resources.model.geometry.BakedQuad q) {
        return q.materialInfo().sprite().contents().name().toString();
    }

    /** Shows or hides the miniatures (by reflection: an old release has no switch); {@code probe}: only whether it can. */
    private static boolean hideMiniatures(boolean hide, boolean probe) {
        if (BASELINE && probe) return false;
        return setStatic("org.overengineer.bettacraft.client.interior.MiniatureRenderer", "hiddenForTest", hide, probe);
    }

    /** M66.5: sets a static boolean switch by reflection (an old release may lack it); {@code probe}: only whether it exists. */
    private static boolean setStatic(String cls, String field, boolean value) {
        return setStatic(cls, field, value, false);
    }

    private static boolean setStatic(String cls, String field, boolean value, boolean probe) {
        try {
            var f = Class.forName(cls).getField(field);
            if (!probe) f.setBoolean(null, value);
            return true;
        } catch (ReflectiveOperationException e) {
            return false;
        }
    }

    /** M66.5: calls a static one-argument method by reflection when it exists (an old release may lack it). */
    private static void callStatic(String cls, String method, Object arg) {
        try {
            for (var m : Class.forName(cls).getMethods())
                if (m.getName().equals(method) && m.getParameterCount() == 1 && m.getParameterTypes()[0].isInstance(arg)) {
                    m.invoke(null, arg);
                    return;
                }
        } catch (ReflectiveOperationException e) {
            LOGGER.warn("[smoketest] world tour: {}.{}: {}", cls, method, e.toString());
        }
    }


    /**
     * Guard: the view with the miniatures, without them and with them again; outside the screen boxes of the tanks (with a margin),
     * where the first and the third picture agree (no chunk loading in between), at most 0.3 % of the pixels may differ clearly
     * without the miniatures.
     */
    private void miniatureGuard(String pack, String view, double x, double eyeY, double z, float yaw, float pitch) {
        File dir = new File(out, "screenshots/" + pack);
        try {
            java.awt.image.BufferedImage a = javax.imageio.ImageIO.read(new File(dir, view + ".png")), b = javax.imageio.ImageIO.read(new File(dir, view + "_nomini.png")),
                    c = javax.imageio.ImageIO.read(new File(dir, view + "_again.png"));
            if (a == null || b == null || c == null || a.getWidth() != b.getWidth() || a.getHeight() != b.getHeight() || a.getWidth() != c.getWidth()
                    || a.getHeight() != c.getHeight()) {
                guard(false, "miniature " + pack + " " + view + ": pictures missing");
                return;
            }
            int w = a.getWidth(), h = a.getHeight();
            boolean[] mask = new boolean[w * h];
            double fov = mc.options.fov().get();
            int masked = 0;
            // every tank the client knows (also those outside the tour's radius or limit)
            for (TankBlockEntity be : TankBlockEntity.CLIENT_CONTROLLERS) {
                TankData td = be.getTank();
                if (td == null || be.getLevel() != mc.level) continue;
                masked += maskBox(mask, w, h, new Tank(td.min(), td.sizeX(), td.sizeY(), td.sizeZ(), td.front(), td.name()), x, eyeY, z, yaw, pitch, fov);
            }
            long differ = 0, total = 0;
            for (int py = 0; py < h; py++)
                for (int px = 0; px < w; px++) {
                    if (mask[py * w + px]) continue;
                    total++;
                    int pa = a.getRGB(px, py), pb = b.getRGB(px, py), pc = c.getRGB(px, py);
                    // only where the picture is steady (the same before and after: no chunk loading or fading in between)
                    if (delta(pa, pc) > 24) continue;
                    if (delta(pa, pb) > 48) differ++;
                }
            if (total == 0) {
                // a tank partly behind the camera masks the whole picture: nothing left to check here
                String l = "SKIP miniature " + pack + " " + view + ": every pixel within a tank box (a tank partly behind the camera)";
                summary.add(l);
                LOGGER.info("[smoketest] world tour guard {}", l);
                return;
            }
            double share = differ * 100.0 / total;
            guard(share <= 0.3, String.format(Locale.ROOT, "miniature %s %s: %d of %d pixels outside the %d tank boxes differ (%.2f %%)", pack, view, differ,
                    total, masked, share));
        } catch (IOException e) {
            guard(false, "miniature " + pack + " " + view + ": " + e);
        }
    }

    /** M63c: no miniature mesh job waiting or running (reflection: the tour also runs in the worktree of an old release). */
    private static boolean miniaturesIdle() {
        return miniaturesBusy() == null;
    }

    /** Why the miniatures around are not meshed yet, null when they are. */
    private static String miniaturesBusy() {
        try {
            return (String) org.overengineer.bettacraft.client.interior.MiniatureRenderer.class.getMethod("busyForTest").invoke(null);
        } catch (ReflectiveOperationException e) {
            return null;
        }
    }

    /** M63c: the miniature's pixels of one tank view (the steady ones): how many change without it and how bright they are with it. */
    private record MiniLook(int changed, double luma, boolean meshed) {}

    private final java.util.Map<String, java.util.Map<String, MiniLook>> miniLooks = new java.util.LinkedHashMap<>();
    /** Per pack: the views whose three pictures could not be read (they are not measured). */
    private final java.util.Map<String, Integer> miniMissing = new java.util.LinkedHashMap<>();
    /** The views to measure at the end (a screenshot is written a little later than it is taken). */
    private final List<Runnable> miniMeasures = new ArrayList<>();

    private void measureMiniature(String pack, Tank t, String view, double[] cam) {
        Boolean meshed = miniatureMeshed(t); // now: the miniature as it was when the pictures were taken
        miniMeasures.add(() -> measureMiniatureNow(pack, t, view, cam, meshed == null || meshed));
    }

    /** Whether the client has miniature meshes for the tank (its interior has blocks to draw); null when unknown (an old release). */
    private static Boolean miniatureMeshed(Tank t) {
        try {
            for (TankBlockEntity be : TankBlockEntity.CLIENT_CONTROLLERS) {
                TankData td = be.getTank();
                if (td == null || be.getLevel() != Minecraft.getInstance().level || !td.min().equals(t.min())) continue;
                Object region = Class.forName("org.overengineer.bettacraft.client.interior.ClientInteriorCache").getMethod("get", int.class).invoke(null, td.regionId());
                if (region == null) return false;
                var f = region.getClass().getDeclaredField("meshes");
                f.setAccessible(true);
                return !((java.util.Map<?, ?>) f.get(region)).isEmpty();
            }
            return false;
        } catch (ReflectiveOperationException | RuntimeException e) {
            return null;
        }
    }

    private void measureMiniatureNow(String pack, Tank t, String view, double[] cam, boolean meshed) {
        File dir = new File(out, "screenshots/" + pack);
        try {
            java.awt.image.BufferedImage a = javax.imageio.ImageIO.read(new File(dir, t.id() + "_" + view + ".png")),
                    b = javax.imageio.ImageIO.read(new File(dir, t.id() + "_" + view + "_nomini.png")),
                    c = javax.imageio.ImageIO.read(new File(dir, t.id() + "_" + view + "_again.png"));
            if (a == null || b == null || c == null || a.getWidth() != b.getWidth() || a.getHeight() != b.getHeight() || a.getWidth() != c.getWidth()
                    || a.getHeight() != c.getHeight()) {
                miniMissing.merge(pack, 1, Integer::sum); // counted: a view without its pictures is not silently left out
                return;
            }
            int w = a.getWidth(), h = a.getHeight();
            boolean[] mask = new boolean[w * h];
            double dx = cam[3] - cam[0], dy = cam[4] - cam[1], dz = cam[5] - cam[2];
            float yaw = (float) (Math.toDegrees(Math.atan2(dz, dx)) - 90.0);
            float pitch = (float) -Math.toDegrees(Math.atan2(dy, Math.sqrt(dx * dx + dz * dz)));
            maskBox(mask, w, h, t, cam[0], cam[1], cam[2], yaw, pitch, mc.options.fov().get());
            int changed = 0;
            double luma = 0;
            for (int py = 0; py < h; py++)
                for (int px = 0; px < w; px++) {
                    if (!mask[py * w + px]) continue;
                    int pa = a.getRGB(px, py);
                    // only where the picture is steady (the same before and after: a chunk at the edge of the world fading in)
                    if (delta(pa, c.getRGB(px, py)) > 24 || delta(pa, b.getRGB(px, py)) <= 24) continue;
                    changed++;
                    luma += 0.2126 * (pa >> 16 & 255) + 0.7152 * (pa >> 8 & 255) + 0.0722 * (pa & 255);
                }
            miniLooks.computeIfAbsent(pack, k -> new java.util.LinkedHashMap<>()).put(t.id() + "_" + view, new MiniLook(changed, changed == 0 ? 0 : luma / changed, meshed));
        } catch (IOException e) {
            guard(false, "miniature colour " + pack + " " + t.id() + "_" + view + ": " + e);
        }
    }

    /**
     * M63c guard: with a shader pack every miniature shows, and in colour. Against the run without shaders (pack {@code none}):
     * a tank view whose miniature changes at least 300 pixels there (and is not dark itself) fails when with the pack its
     * miniature changes less than 15 % of those pixels (not drawn) or comes out at less than 35 % of the brightness (the 26.3
     * Iris/BSL miniature was a black, dark blue or green cut-out). A guard that compares no view does not pass: it is skipped
     * with its reason when the tour has nothing to compare (no shader pack, no run without shaders, no view of
     * {@code -PtourMiniCheck}, or only tanks without interior blocks: their animals are no part of the miniature), and it fails
     * when views were taken but none of them could be compared (pictures missing, or not one miniature drawn without shaders
     * although the tanks have one).
     */
    private void miniatureColourGuard() {
        for (Runnable r : miniMeasures) r.run();
        miniMeasures.clear();
        List<String> shaderPacks = packs().stream().filter(p -> !p.equals("none")).map(DevClientWorldTour::shortName).toList();
        if (shaderPacks.isEmpty()) return; // no pack to compare: the guard does not apply (no line, as for the other pack guards)
        java.util.Map<String, MiniLook> none = miniLooks.get("noshader");
        if (!packs().contains("none")) {
            skip("miniature colour: no run without shaders to compare with (packs " + packs() + ")");
            return;
        }
        int noneViews = none == null ? 0 : none.size(), noneMissing = miniMissing.getOrDefault("noshader", 0);
        long noneDrawn = none == null ? 0 : none.values().stream().filter(n -> n.changed() >= 300 && n.luma() >= 60).count();
        long noneMeshed = none == null ? 0 : none.values().stream().filter(MiniLook::meshed).count();
        String noneStats = String.format(Locale.ROOT, "without shaders %d views measured (%d without their pictures, %d of tanks with a miniature mesh), %d with a miniature of at least 300 px and luma 60%s",
                noneViews, noneMissing, noneMeshed, noneDrawn, none == null || none.isEmpty() ? ""
                        : String.format(Locale.ROOT, " (most %d px, brightest luma %.0f)", none.values().stream().mapToInt(MiniLook::changed).max().orElse(0),
                        none.values().stream().mapToDouble(MiniLook::luma).max().orElse(0)));
        if (noneViews + noneMissing == 0) {
            skip("miniature colour: no view of " + MINI_CHECK + " was taken without the miniatures (views " + VIEWS + ", -PtourMiniCheck"
                    + (BASELINE ? ", a baseline run" : "") + "), nothing to compare");
            return;
        }
        for (String pn : shaderPacks) {
            java.util.Map<String, MiniLook> looks = miniLooks.getOrDefault(pn, java.util.Map.of());
            int checked = 0;
            List<String> bad = new ArrayList<>();
            for (var te : looks.entrySet()) {
                MiniLook n = none == null ? null : none.get(te.getKey()), p = te.getValue();
                if (n == null || n.changed() < 300 || n.luma() < 60) continue;
                checked++;
                if (p.changed() < n.changed() * 0.15) bad.add(String.format(Locale.ROOT, "%s not drawn (%d of %d px)", te.getKey(), p.changed(), n.changed()));
                else if (p.luma() < n.luma() * 0.35) bad.add(String.format(Locale.ROOT, "%s dark (luma %.0f, without shaders %.0f)", te.getKey(), p.luma(), n.luma()));
            }
            int missing = miniMissing.getOrDefault(pn, 0);
            if (checked == 0 && missing == 0 && noneMissing == 0 && noneMeshed == 0) {
                // the tanks looked at have no interior blocks (only animals, which are no part of the miniature): nothing to compare
                skip(String.format(Locale.ROOT, "miniature colour %s: none of the %d tank views shows a tank with a miniature (no interior blocks on the client), nothing to compare",
                        pn, noneViews));
                continue;
            }
            guard(bad.isEmpty() && checked > 0 && missing == 0, String.format(Locale.ROOT, "miniature colour %s: %d tank views checked, %d without colour %s; %d views without their pictures; %s",
                    pn, checked, bad.size(), bad, missing, noneStats));
        }
    }

    private void skip(String line) {
        String l = "SKIP " + line;
        summary.add(l);
        LOGGER.info("[smoketest] world tour guard {}", l);
    }

    private static int delta(int pa, int pb) {
        return Math.max(Math.abs((pa >> 16 & 255) - (pb >> 16 & 255)), Math.max(Math.abs((pa >> 8 & 255) - (pb >> 8 & 255)), Math.abs((pa & 255) - (pb & 255))));
    }

    /** Marks the screen box of a tank (inflated by half a block, 12 px margin); a tank partly behind the camera masks all. */
    private static int maskBox(boolean[] mask, int w, int h, Tank t, double x, double eyeY, double z, float yaw, float pitch, double fovDeg) {
        double yr = Math.toRadians(yaw), pr = Math.toRadians(pitch);
        double fX = -Math.sin(yr) * Math.cos(pr), fY = -Math.sin(pr), fZ = Math.cos(yr) * Math.cos(pr);
        double rX = -Math.cos(yr), rY = 0, rZ = -Math.sin(yr);
        // up = right x forward
        double uX = rY * fZ - rZ * fY, uY = rZ * fX - rX * fZ, uZ = rX * fY - rY * fX;
        double k = (h / 2.0) / Math.tan(Math.toRadians(fovDeg) / 2);
        double minSx = Double.MAX_VALUE, minSy = Double.MAX_VALUE, maxSx = -Double.MAX_VALUE, maxSy = -Double.MAX_VALUE;
        int behind = 0;
        for (int i = 0; i < 8; i++) {
            double px = t.min().getX() - 0.5 + ((i & 1) != 0 ? t.sx() + 1 : 0), py = t.min().getY() - 0.5 + ((i & 2) != 0 ? t.sy() + 1 : 0),
                    pz = t.min().getZ() - 0.5 + ((i & 4) != 0 ? t.sz() + 1 : 0);
            double dx = px - x, dy = py - eyeY, dz = pz - z;
            double zc = dx * fX + dy * fY + dz * fZ;
            if (zc < 0.05) {
                behind++;
                continue;
            }
            double sx = w / 2.0 + (dx * rX + dy * rY + dz * rZ) / zc * k, sy = h / 2.0 - (dx * uX + dy * uY + dz * uZ) / zc * k;
            minSx = Math.min(minSx, sx);
            maxSx = Math.max(maxSx, sx);
            minSy = Math.min(minSy, sy);
            maxSy = Math.max(maxSy, sy);
        }
        if (behind == 8) return 0;
        if (behind > 0) {
            java.util.Arrays.fill(mask, true);
            return 1;
        }
        int x0 = (int) Math.max(0, Math.floor(minSx - 12)), x1 = (int) Math.min(w - 1, Math.ceil(maxSx + 12));
        int y0 = (int) Math.max(0, Math.floor(minSy - 12)), y1 = (int) Math.min(h - 1, Math.ceil(maxSy + 12));
        if (x0 > x1 || y0 > y1) return 0;
        for (int py = y0; py <= y1; py++) for (int px = x0; px <= x1; px++) mask[py * w + px] = true;
        return 1;
    }

    private void guard(boolean ok, String line) {
        String l = (ok ? "PASS " : BASELINE ? "DIFF " : "FAIL ") + line;
        summary.add(l);
        if (!ok && !BASELINE) problems++;
        LOGGER.info("[smoketest] world tour guard {}", l);
    }

    private void finish() {
        // M63d: the world ticks again before the client leaves it (a frozen server could spin for minutes in its last chunk unloads)
        var server = mc.getSingleplayerServer();
        if (FREEZE && server != null) server.submit(() -> server.tickRateManager().setFrozen(false)).join();
        try {
            Files.createDirectories(out.toPath());
            Files.write(new File(out, "summary.txt").toPath(), summary, StandardCharsets.UTF_8);
        } catch (IOException e) {
            LOGGER.warn("[smoketest] world tour: summary not written", e);
        }
        org.overengineer.bettacraft.client.DevHud.setHidden(mc, false);
        LOGGER.info(problems == 0 ? "[smoketest] PASSED (world tour, {} guard lines)" : "[smoketest] FAILED: world tour, {} guard lines, see summary.txt", summary.size());
    }

    // ------------------------------------------------------------------ shader packs (Iris, by reflection; dev only)

    private static List<String> packs() {
        List<String> list = new ArrayList<>();
        boolean iris = irisClass() != null;
        File dir = new File(Minecraft.getInstance().gameDirectory, "shaderpacks");
        for (String s : PACKS.split(",")) {
            String pack = s.trim();
            if (pack.isEmpty()) continue;
            if (pack.equals("none")) list.add(pack);
            else if (!iris) LOGGER.info("[smoketest] world tour: pack {} skipped: no Iris", pack);
            else if (!new File(dir, pack).exists()) LOGGER.info("[smoketest] world tour: pack {} skipped: not in {}", pack, dir);
            else list.add(pack);
        }
        return list;
    }

    private static Class<?> irisClass() {
        try {
            return Class.forName("net.irisshaders.iris.Iris");
        } catch (Throwable t) {
            return null;
        }
    }

    private void rememberIris() {
        if (irisClass() == null) return;
        try {
            Object cfg = irisClass().getMethod("getIrisConfig").invoke(null);
            Object name = cfg.getClass().getMethod("getShaderPackName").invoke(cfg);
            oldPack = name instanceof java.util.Optional<?> o ? o.map(String::valueOf).orElse("") : String.valueOf(name);
            oldEnabled = (boolean) cfg.getClass().getMethod("areShadersEnabled").invoke(cfg);
        } catch (Throwable t) {
            LOGGER.warn("[smoketest] world tour: could not read the Iris config", t);
        }
    }

    private void restoreIris() {
        if (irisClass() == null || oldPack == null) return;
        apply(oldPack.isEmpty() ? null : oldPack, oldEnabled);
    }

    private void switchPack(String pack) {
        if (irisClass() == null) return;
        apply(pack.equals("none") ? null : pack, !pack.equals("none"));
    }

    private void apply(String pack, boolean enabled) {
        try {
            Object cfg = irisClass().getMethod("getIrisConfig").invoke(null);
            if (pack != null) cfg.getClass().getMethod("setShaderPackName", String.class).invoke(cfg, pack);
            cfg.getClass().getMethod("setShadersEnabled", boolean.class).invoke(cfg, enabled);
            cfg.getClass().getMethod("save").invoke(cfg);
            irisClass().getMethod("reload").invoke(null);
        } catch (Throwable t) {
            problems++;
            LOGGER.error("[smoketest] world tour FAIL: could not switch Iris to {} ({})", pack, enabled, t);
        }
    }

    private void logPack(String pack) {
        boolean inUse = org.overengineer.bettacraft.client.interior.IrisCompat.shaderPackInUse();
        boolean ok = pack.equals("none") ? !inUse : inUse;
        guard(ok, "pack " + pack + ": shader pack in use " + inUse);
    }

    private static String shortName(String pack) {
        if (pack.equals("none")) return "noshader";
        String s = pack.replace(".zip", "").toLowerCase(Locale.ROOT);
        if (s.startsWith("complementaryreimagined")) return "reimagined";
        if (s.startsWith("complementaryunbound")) return "unbound";
        if (s.startsWith("bsl")) return "bsl";
        if (s.startsWith("makeup")) return "makeup";
        return s.replaceAll("[^a-z0-9]+", "_");
    }

    // ------------------------------------------------------------------ helpers

    private void look(double x, double eyeY, double z, float yaw, float pitch) {
        target = new double[]{x, eyeY, z, yaw, pitch};
        arrivedFor = 0;
        server(p -> teleport(p, x, eyeY - p.getEyeHeight(), z, yaw, pitch));
    }

    private void lookAt(double x, double eyeY, double z, Vec3 target) {
        double dx = target.x - x, dy = target.y - eyeY, dz = target.z - z;
        float yaw = (float) (Math.toDegrees(Math.atan2(dz, dx)) - 90.0);
        float pitch = (float) -Math.toDegrees(Math.atan2(dy, Math.sqrt(dx * dx + dz * dz)));
        look(x, eyeY, z, yaw, pitch);
    }

    private void then(int delay, Runnable action) {
        steps.add(new Step(delay, action));
    }

    /** After the camera arrived where the last look put it and stood there {@code ticks} ticks. */
    private void thenAt(int ticks, Runnable action) {
        steps.add(new Step(ticks, action, true));
    }

    private boolean arrived() {
        double[] t = target;
        if (t == null || mc.player == null) return true;
        double dx = mc.player.getX() - t[0], dy = mc.player.getEyeY() - t[1], dz = mc.player.getZ() - t[2];
        float dyaw = net.minecraft.util.Mth.wrapDegrees(mc.player.getYRot() - (float) t[3]);
        return dx * dx + dy * dy + dz * dz < 0.01 && Math.abs(dyaw) < 0.5F && Math.abs(mc.player.getXRot() - (float) t[4]) < 0.5F;
    }

    /** Returns true when all steps are done. */
    private boolean tick() {
        breakTick();
        if (mc.player != null) {
            mc.player.getAbilities().flying = true;
            mc.player.setDeltaMovement(Vec3.ZERO);
        }
        if (steps.isEmpty()) return true;
        Step s = steps.peek();
        if (s.atTarget()) {
            // the picture only once the camera is there (a busy server answers a teleport late: the picture showed the last place)
            if (arrived()) arrivedFor++;
            else arrivedFor = 0;
            if (arrivedFor < s.delay() && wait < 60) {
                wait++;
                return false;
            }
            if (arrivedFor < s.delay()) LOGGER.warn("[smoketest] world tour: the camera did not reach {} in 60 ticks (pushed out of a block?)", java.util.Arrays.toString(target));
            // M63c: and once the miniatures around are meshed (a tank whose chunks just loaded was taken without its miniature)
            if (!miniaturesIdle() && idleWait < 200) {
                idleWait++;
                return false;
            }
            if (idleWait >= 200) LOGGER.warn("[smoketest] world tour: the miniatures were still being meshed after 200 ticks at {} ({})", java.util.Arrays.toString(target), miniaturesBusy());
            idleWait = 0;
        } else if (wait < s.delay()) {
            wait++;
            return false;
        }
        steps.poll();
        wait = 0;
        s.action().run();
        return steps.isEmpty();
    }

    private void server(java.util.function.Consumer<ServerPlayer> action) {
        var server = mc.getSingleplayerServer();
        server.execute(() -> action.accept(server.getPlayerList().getPlayers().getFirst()));
    }

    /** M66 v4: the durations (ns) of the last frames the client drew (vanilla's frame time chart, 240 frames, always fed). */
    private long[] frameTimes() {
        net.minecraft.util.debugchart.LocalSampleLogger log = null;
        try {
            for (var f : net.minecraft.client.gui.components.DebugScreenOverlay.class.getDeclaredFields()) {
                if (f.getType() != net.minecraft.util.debugchart.LocalSampleLogger.class) continue;
                f.setAccessible(true);
                log = (net.minecraft.util.debugchart.LocalSampleLogger) f.get(mc.getDebugOverlay()); // the first one is the frame time logger
                break;
            }
        } catch (ReflectiveOperationException e) {
            return new long[0];
        }
        if (log == null) return new long[0];
        long[] r = new long[log.size()];
        for (int i = 0; i < r.length; i++) r[i] = log.get(i);
        return r;
    }

    /** M66 v4: mean / 99th percentile / max frame time in ms of one sample of {@link #frameTimes}. */
    private static String frameStats(long[] ft) {
        if (ft == null || ft.length == 0) return "-";
        long[] s = ft.clone();
        java.util.Arrays.sort(s);
        double mean = java.util.Arrays.stream(s).average().orElse(0) / 1e6;
        return String.format(Locale.ROOT, "%.1f/%.1f/%.1f", mean, s[Math.min(s.length - 1, (int) (s.length * 0.99))] / 1e6, s[s.length - 1] / 1e6);
    }

    /**
     * M66 v4 (view {@code pop}): the tank's block entity renderer (algae, floating plants, small animals, nest, sign) is drawn
     * up to {@code render.tankDetailDistance} blocks away. The camera stands on the line from the controller through the middle
     * of the tank, beyond the middle, and walks away in steps of 2 blocks of controller distance (36..60), looking at the middle.
     */
    private void popViews(String pn, Tank t) {
        BlockPos c = CONTROLLERS.get(t.min());
        if (c == null) return;
        double ccx = c.getX() + 0.5, ccz = c.getZ() + 0.5, mx = t.cx(), mz = t.cz();
        double dx = mx - ccx, dz = mz - ccz, len = Math.sqrt(dx * dx + dz * dz);
        if (len < 1) {
            dx = 0;
            dz = 1;
        } else {
            dx /= len;
            dz /= len;
        }
        double eye = t.top() + 3, ddx = dx, ddz = dz;
        Vec3 target = new Vec3(mx, t.min().getY() + t.sy() / 2.0, mz);
        for (int d = 36; d <= 60; d += 2) {
            int dd = d;
            // the horizontal distance from the controller's centre that gives a 3d distance of d at this eye height
            double dy = eye - (c.getY() + 0.5), h = Math.sqrt(Math.max(0, (double) d * d - dy * dy));
            double px = ccx + ddx * h, pz = ccz + ddz * h;
            double nx = Math.max(0, Math.max(t.min().getX() - px, px - (t.min().getX() + t.sx()))), nz = Math.max(0, Math.max(t.min().getZ() - pz, pz - (t.min().getZ() + t.sz())));
            double ny = Math.max(0, eye - t.top());
            double near = Math.sqrt(nx * nx + ny * ny + nz * nz);
            then(1, () -> lookAt(px, eye, pz, target));
            thenAt(SETTLE, () -> {
                LOGGER.info("[smoketest] world tour pop: {} controller distance {} nearest point of the tank {}", t.id(), dd, String.format(Locale.ROOT, "%.1f", near));
                shot(pn, t.id() + "_pop" + dd + "_near" + Math.round(near));
            });
        }
    }

    /** M66: one line per tank and pack in perf.tsv: pack, tank, size, algae faces, the three fps samples (v4: and frame times mean/p99/max ms). */
    private void perf(String pack, Tank t, int[] fps, long[][] ft, int noMini) {
        int algae = 0;
        if (mc.level != null && org.overengineer.bettacraft.tank.TankMultiblock.getController(mc.level, t.min()) instanceof TankBlockEntity be) {
            var data = be.getTank();
            algae = data == null ? 0 : data.algae().size();
        }
        String line = pack + "	" + t.id() + "	" + t.sx() + "x" + t.sy() + "x" + t.sz() + "	" + algae + "	" + fps[0] + "	" + fps[1] + "	" + fps[2]
                + "	" + frameStats(ft[0]) + "	" + frameStats(ft[1]) + "	" + frameStats(ft[2]) + "	nomini " + noMini;
        LOGGER.info("[smoketest] world tour perf: {}", line);
        try {
            out.mkdirs();
            Files.writeString(new File(out, "perf.tsv").toPath(), line + "\n", StandardCharsets.UTF_8,
                    java.nio.file.StandardOpenOption.CREATE, java.nio.file.StandardOpenOption.APPEND);
        } catch (IOException e) {
            LOGGER.warn("[smoketest] perf.tsv: {}", e.toString());
        }
    }

    private void shot(String pack, String view) {
        File dir = new File(out, "screenshots/" + pack);
        dir.mkdirs();
        mc.gui.toastManager().clear();
        Screenshot.grab(out, pack + "/" + view + ".png", mc.gameRenderer.mainRenderTarget(), 1, c -> {});
    }

    private static void press(net.minecraft.client.gui.components.Button b) {
        Minecraft.getInstance().execute(() -> b.onPress(new net.minecraft.client.input.MouseButtonInfo(com.mojang.blaze3d.platform.InputConstants.MOUSE_BUTTON_LEFT, 0)));
    }

    // ------------------------------------------------------------------ version specific

    private static BlockPos spawn(ServerLevel level) {
        return level.getRespawnData().pos();
    }

    private static void teleport(ServerPlayer p, double x, double y, double z, float yaw, float pitch) {
        p.teleportTo(p.level(), x, y, z, java.util.Set.of(), yaw, pitch, false);
    }

    /** Clear weather for long (a copied world may have rain; the frozen ticks keep it so). */
    static void clearWeather(ServerLevel level) {
        var server = level.getServer();
        server.getCommands().performPrefixedCommand(server.createCommandSourceStack().withSuppressedOutput(), "weather clear 1000000");
    }

    private static void gameRules(ServerLevel level) {
        level.getGameRules().set(net.minecraft.world.level.gamerules.GameRules.ADVANCE_TIME, false, level.getServer());
        level.getGameRules().set(net.minecraft.world.level.gamerules.GameRules.ADVANCE_WEATHER, false, level.getServer());
    }

    // ------------------------------------------------------------------ M77: lingering at the plant tanks

    /**
     * M77 hitch hunt (view {@code linger}, {@code -PtourViews=linger}, best with {@code -PtourFreeze=false}): the camera stands
     * like a player 2.5 blocks before the front glass of the {@code bettacraft.tour.lingertanks} tanks with the most plants
     * (default 4), {@code bettacraft.tour.linger} ticks each (default 600), with the render debug log on; per spot the totals of
     * {@code SwayHitch} (game time jumps, sway time jumps, plants posed back, governor and interval changes, rebuilt cells, stage
     * flips, long frames) go to the log and to {@code linger.tsv}.
     */
    private void lingerViews(String pn, List<Tank> list) {
        int ticks = Integer.getInteger("bettacraft.tour.linger", 600), count = Integer.getInteger("bettacraft.tour.lingertanks", 4);
        var server = mc.getSingleplayerServer();
        java.util.Map<Tank, Integer> plants = new java.util.HashMap<>();
        try {
            server.submit(() -> {
                ServerLevel level = server.overworld();
                for (Tank t : list) {
                    BlockPos c = CONTROLLERS.getOrDefault(t.min(), t.min());
                    if (level.getBlockEntity(c) instanceof TankBlockEntity be) {
                        var r = org.overengineer.bettacraft.tank.interior.InteriorManager.regionFor(level, be);
                        if (r != null) plants.put(t, r.plants().size());
                    }
                }
            }).get();
        } catch (Exception e) {
            LOGGER.warn("[smoketest] world tour linger: {}", e.toString());
        }
        List<Tank> best = new ArrayList<>(plants.keySet());
        best.sort((a, b) -> Integer.compare(plants.get(b), plants.get(a)));
        if (best.size() > count) best = best.subList(0, count);
        LOGGER.info("[smoketest] world tour linger: {} spots of {} ticks: {}", best.size(), ticks, best.stream().map(t -> t.id() + " (" + plants.get(t) + " plants)").toList());
        then(1, () -> org.overengineer.bettacraft.debug.DebugLog.override(org.overengineer.bettacraft.debug.LogArea.RENDER, org.overengineer.bettacraft.debug.DebugLog.Level.DEBUG));
        for (Tank t : best) {
            Direction f = t.front() == null || t.front().getAxis() == Direction.Axis.Y ? Direction.NORTH : t.front();
            int depth = f.getAxis() == Direction.Axis.Z ? t.sz() : t.sx();
            double cx = t.cx(), cz = t.cz(), cy = t.min().getY() + t.sy() / 2.0;
            double d = depth / 2.0 + 2.5;
            double[] cam = clear(new double[]{cx + f.getStepX() * d, cy + 0.6, cz + f.getStepZ() * d, cx, cy - 0.2, cz}, list, t);
            then(1, () -> lookAt(cam[0], cam[1], cam[2], new Vec3(cam[3], cam[4], cam[5])));
            thenAt(SETTLE + 100, () -> {
                org.overengineer.bettacraft.client.interior.SwayHitch.reset();
                LOGGER.info("[smoketest] world tour linger {} {}: start", pn, t.id());
            });
            for (int i = 0; i < ticks / 100; i++) then(100, () -> {});
            then(1, () -> {
                var s = mc.getSingleplayerServer();
                String line = org.overengineer.bettacraft.client.interior.SwayHitch.summary();
                double mspt = s == null ? -1 : s.getAverageTickTimeNanos() / 1e6;
                LOGGER.info("[smoketest] world tour linger {} {} ({} plants): {}, mspt {}, fps {}", pn, t.id(), plants.get(t), line, String.format(Locale.ROOT, "%.1f", mspt), mc.getFps());
                try {
                    out.mkdirs();
                    String row = String.join("\t", pn, t.id(), String.valueOf(plants.get(t)), String.format(Locale.ROOT, "%.1f", mspt), String.valueOf(mc.getFps()), line);
                    Files.writeString(new File(out, "linger.tsv").toPath(), row + System.lineSeparator(),
                            StandardCharsets.UTF_8, java.nio.file.StandardOpenOption.CREATE, java.nio.file.StandardOpenOption.APPEND);
                } catch (IOException e) {
                    LOGGER.warn("[smoketest] linger.tsv: {}", e.toString());
                }
            });
        }
    }

    // ------------------------------------------------------------------ M66.5: the stroll

    /**
     * M66.5 (view {@code stroll}, {@code -PtourViews=stroll}): the camera walks like a player through the whole tank area, row by
     * row (rows = tanks whose min z lies within 3 blocks), at eye height in the aisle 2.5 blocks before each row, looking half
     * ahead and half at the row, {@code bettacraft.tour.strollspeed} blocks per tick (default 0.4 = 8 blocks a second, flying). The
     * client moves itself (like a player; the server follows its movement packets). Every 20 ticks a line in stroll.tsv: pack,
     * row, x, z, fps, frame time mean/p99/max ms of the last second, server tick ms (mean of the last 100 ticks), client tick
     * ms. With {@code -PtourFreeze=false} the world ticks like in a game.
     */
    private void strollViews(String pn, List<Tank> list, int gy) {
        java.util.TreeMap<Integer, int[]> rows = new java.util.TreeMap<>();
        for (Tank t : list) {
            Integer key = null;
            for (Integer z : rows.keySet()) if (Math.abs(z - t.min().getZ()) <= 3) { key = z; break; }
            if (key == null) rows.put(t.min().getZ(), new int[]{t.min().getX(), t.min().getX() + t.sx()});
            else {
                int[] r = rows.get(key);
                r[0] = Math.min(r[0], t.min().getX());
                r[1] = Math.max(r[1], t.min().getX() + t.sx());
            }
        }
        double speed = Double.parseDouble(System.getProperty("bettacraft.tour.strollspeed", "0.4"));
        double eye = gy + 1.62 + 0.2;
        List<double[]> path = new ArrayList<>(); // x, z, yaw, row
        boolean east = true;
        Double lastX = null, lastZ = null;
        for (var e : rows.entrySet()) {
            double z = e.getKey() - 2.5;
            double xa = e.getValue()[0] - 4, xb = e.getValue()[1] + 4;
            double from = east ? xa : xb, to = east ? xb : xa;
            if (lastX != null) { // across to the next aisle, looking ahead
                double dz = z - lastZ;
                int n = (int) Math.ceil(Math.abs(dz) / speed);
                for (int i = 1; i <= n; i++) path.add(new double[]{lastX + (from - lastX) * i / n, lastZ + dz * i / n, 0, e.getKey()});
            }
            int n = (int) Math.ceil(Math.abs(to - from) / speed);
            for (int i = 0; i <= n; i++) path.add(new double[]{from + (to - from) * i / n, z, east ? -45 : 45, e.getKey()});
            lastX = to;
            lastZ = z;
            east = !east;
        }
        LOGGER.info("[smoketest] world tour stroll: {} rows {}, {} steps", rows.size(), rows.keySet(), path.size());
        if (path.isEmpty()) return;
        double[] p0 = path.getFirst();
        then(1, () -> look(p0[0], eye, p0[1], (float) p0[2], 15F));
        thenAt(SETTLE + 40, () -> {});
        then(0, () -> strollColumns());
        then(0, () -> strollHeader());
        for (int i = 0; i < path.size(); i++) {
            double[] p = path.get(i);
            boolean sample = i % 20 == 19;
            if (i == path.size() - 1) then(0, this::strollHeader);
            then(0, () -> {
                if (mc.player == null) return;
                target = null;
                mc.player.setPos(p[0], eye - mc.player.getEyeHeight(), p[1]);
                mc.player.setYRot((float) p[2]);
                mc.player.setYHeadRot((float) p[2]);
                mc.player.setXRot(15F);
                if (sample) strollSample(pn, (int) p[3], p[0], p[1]);
            });
        }
    }

    private long strollLastClientTick = System.nanoTime();
    private int strollSamples;

    /**
     * M70 (X1): the counters of the miniature renderer read by reflection (an old release lacks most of them: "-"), the
     * {@code bettacraft.tour.counters} list of {@code Class.field} (classes in {@code org.overengineer.bettacraft.client.interior}
     * unless qualified), and the loaded chunks of the interior dimension. Appended to every stroll.tsv line; the names are in
     * the "#" header line the stroll writes first.
     */
    static final String COUNTERS = System.getProperty("bettacraft.tour.counters", "MiniatureRenderer.lastFrameNanos,MiniaturePlants.lastNanos,"
            + "MiniatureStats.cpuPlantVerticesMain,MiniatureStats.cpuPlantVerticesShadow,MiniatureStats.cpuSwayVerticesMain,MiniatureStats.staticPlantDraws,"
            + "MiniatureStats.staticPlantBytes,MiniatureStats.tanksSway,MiniatureStats.tanksStatic,MiniatureStats.tanksVoxel,MiniatureStats.tanksOccluded,"
            + "IrisShadowStage.lastNanos,MiniatureStats.staticPlantDrawsShadow,"
            // M77 (A1): the end of the sway batch, the interior, the static vertices, running totals (mean per frame = difference of
            // two lines / difference of frames), and the counters of the patched sway (M77; "-" before it)
            + "MiniatureStats.swayEndBatchNanos,MiniatureStats.staticPlantVertices,MiniatureStats.interiorVerticesMain,MiniatureStats.interiorNanos,"
            + "MiniatureStats.frames,MiniatureStats.swayNanosTotal,MiniatureStats.interiorNanosTotal,MiniatureStats.miniatureNanosTotal,"
            + "MiniatureStats.swayPatchNanos,MiniatureStats.swayUploadNanos,MiniatureStats.swayUploadBytes,MiniatureStats.swayPlantsUpdated,"
            + "MiniatureStats.swayPlantsInRange,MiniatureStats.swayPlantsFresh,MiniatureStats.swayGovernor,MiniatureStats.swayRangeFactor,"
            + "MiniatureStats.swayTemplateBytes");

    private static String counters(net.minecraft.server.MinecraftServer server) {
        StringBuilder b = new StringBuilder();
        for (String spec : COUNTERS.split(",")) {
            spec = spec.trim();
            if (spec.isEmpty()) continue;
            int dot = spec.lastIndexOf('.');
            String cls = spec.substring(0, dot), field = spec.substring(dot + 1);
            if (cls.indexOf('.') < 0) cls = "org.overengineer.bettacraft.client.interior." + cls;
            String v;
            try {
                Object o = Class.forName(cls).getField(field).get(null);
                v = o instanceof java.util.concurrent.atomic.AtomicLong al ? Long.toString(al.get())
                        : o instanceof java.util.concurrent.atomic.AtomicInteger ai ? Integer.toString(ai.get()) : String.valueOf(o);
            } catch (ReflectiveOperationException | RuntimeException e) {
                v = "-";
            }
            b.append('\t').append(v);
        }
        int interior = -1;
        if (server != null) {
            for (ServerLevel l : server.getAllLevels()) if (l.dimension().identifier().getPath().contains("interior")) interior = l.getChunkSource().getLoadedChunksCount();
        }
        return b.append('\t').append(interior).toString();
    }

    private void strollColumns() {
        try {
            out.mkdirs();
            Files.writeString(new File(out, "stroll.tsv").toPath(), "#pack\trow\tx\tz\tfps\tframe mean/p99/max ms\tmspt\tclient tick ms\t"
                    + COUNTERS.replace(",", "\t") + "\tinterior chunks\n", StandardCharsets.UTF_8,
                    java.nio.file.StandardOpenOption.CREATE, java.nio.file.StandardOpenOption.APPEND);
        } catch (IOException e) {
            LOGGER.warn("[smoketest] stroll.tsv: {}", e.toString());
        }
    }

    /**
     * M70: {@code plants}: the tank from the front at 6, 12, 20 and 30 blocks (distance to the front glass; from 20 on the camera
     * rises at 30 degrees to look over the rows in between), the sway switched off by reflection ({@code swayOffForTest}: rest pose
     * on both sides of a comparison). {@code approach}: the camera walks from 20 to 4 blocks in steps of half a block with the
     * sway on (the change from the static to the swaying plants must not jump).
     */
    private void plantViews(String pn, Tank t, List<Tank> list, boolean approach) {
        Direction f = t.front() == null || t.front().getAxis() == Direction.Axis.Y ? Direction.NORTH : t.front();
        int depth = f.getAxis() == Direction.Axis.Z ? t.sz() : t.sx();
        double cx = t.cx(), cz = t.cz(), cy = t.min().getY() + t.sy() / 2.0;
        double fx = cx + f.getStepX() * (depth / 2.0), fz = cz + f.getStepZ() * (depth / 2.0);
        boolean off = !approach;
        then(1, () -> {
            setStatic("org.overengineer.bettacraft.client.interior.PlantMeshRenderer", "swayOffForTest", off);
            setStatic("org.overengineer.bettacraft.client.interior.MiniatureSway", "swayOffForTest", off);
        });
        double[] ds = approach ? new double[33] : new double[]{6, 12, 20, 30};
        if (approach) for (int i = 0; i < ds.length; i++) ds[i] = 20 - i * 0.5;
        for (int i = 0; i < ds.length; i++) {
            double d = ds[i];
            double rise = d >= 20 && !approach ? Math.toRadians(30) : 0;
            double h = d * Math.cos(rise), up = d * Math.sin(rise);
            double[] cam = clear(new double[]{fx + f.getStepX() * h, cy + 0.4 + up, fz + f.getStepZ() * h, cx, cy, cz}, list, t);
            if (cam == null) continue;
            String name = t.id() + (approach ? String.format(Locale.ROOT, "_approach%02d", i) : "_plants" + (int) d);
            then(1, () -> lookAt(cam[0], cam[1], cam[2], new Vec3(cam[3], cam[4], cam[5])));
            thenAt(approach ? 3 : SETTLE + 8, () -> shot(pn, name));
        }
        then(1, () -> {
            setStatic("org.overengineer.bettacraft.client.interior.PlantMeshRenderer", "swayOffForTest", false);
            setStatic("org.overengineer.bettacraft.client.interior.MiniatureSway", "swayOffForTest", false);
        });
    }

    private void strollHeader() {
        strollLastClientTick = System.nanoTime();
        // the loaded chunks of every level (the server ticks them all), the block entities ticking there and the entities
        server(p -> {
            for (ServerLevel l : p.level().getServer().getAllLevels()) {
                int entities = 0;
                for (var e : l.getAllEntities()) entities++;
                LOGGER.info("[smoketest] world tour stroll: level {}: {} chunks loaded, {} entities, tickets {}", l.dimension().identifier(), l.getChunkSource().getLoadedChunksCount(), entities, tickets(l));
            }
        });
    }

    /** M66.5: the chunk tickets of a level by type (M72: through DevChunkStats, the 26.x ticket storage; before it read nothing). */
    private static String tickets(ServerLevel l) {
        return org.overengineer.bettacraft.command.DevChunkStats.tickets(l) + ", holders " + org.overengineer.bettacraft.command.DevChunkStats.holders(l);
    }

    private void strollSample(String pn, int row, double x, double z) {
        int fps = mc.getFps();
        long[] ft = frameTimes();
        int n = Math.min(ft.length, Math.max(1, fps));
        long[] last = ft.length == 0 ? ft : java.util.Arrays.copyOfRange(ft, ft.length - n, ft.length);
        var server = mc.getSingleplayerServer();
        double mspt = server == null ? -1 : server.getAverageTickTimeNanos() / 1e6;
        long now = System.nanoTime();
        double wall = (now - strollLastClientTick) / 1e6 / 20.0; // ms per client tick over the last 20 ticks (50 = on time)
        strollLastClientTick = now;
        String line = String.format(Locale.ROOT, "%s\t%d\t%.1f\t%.1f\t%d\t%s\t%.2f\t%.1f", pn, row, x, z, fps, frameStats(last), mspt, wall) + counters(server);
        if (server != null && strollSamples++ % 15 == 0) { // M72: what holds the interior chunks, every 15 s on the server thread
            server.execute(() -> {
                for (ServerLevel l : server.getAllLevels()) if (l.dimension().identifier().getPath().contains("interior"))
                    LOGGER.info("[smoketest] world tour stroll: row {} interior tickets {}", row, tickets(l));
            });
        }
        try {
            out.mkdirs();
            Files.writeString(new File(out, "stroll.tsv").toPath(), line + "\n", StandardCharsets.UTF_8,
                    java.nio.file.StandardOpenOption.CREATE, java.nio.file.StandardOpenOption.APPEND);
        } catch (IOException e) {
            LOGGER.warn("[smoketest] stroll.tsv: {}", e.toString());
        }
    }

}
