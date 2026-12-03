package org.overengineer.bettacraft.client;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.overengineer.bettacraft.client.render.WaterFeatureRenderer;
import org.overengineer.bettacraft.client.screen.PondScreen;
import org.overengineer.bettacraft.command.DevShowcaseM74;
import org.overengineer.bettacraft.config.Feature;
import org.overengineer.bettacraft.config.Features;
import org.overengineer.bettacraft.pond.PondCare;
import org.overengineer.bettacraft.pond.PondMenu;
import org.overengineer.bettacraft.pond.PondPumpBlockEntity;
import org.overengineer.bettacraft.pond.feature.WaterFeatureBlockEntity;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * M74 client smoke ({@code -Psmoketestm74}, NeoForge and Fabric, background window): the showcase pond of the water features
 * ({@link DevShowcaseM74}): the pond from above, the spout, the cascade and the fountain close, the filter standing away with its
 * pipes, the pond with the features switched off (dry), the devices tab of the pond menu with the six side buttons (en and de, text
 * fit checked) and the overlays at the pump and a feature. Checks: the scene's problems, every feature runs on the client (synced),
 * none runs with the switch off, and the render cost of the features ({@link WaterFeatureRenderer#nanos}; a problem above 0.5 ms a
 * frame; measured 0.19-0.28 ms with the jets, rings and foam of four features). Screenshots {@code run/screenshots/bettacraft_m74_<shot>.png}.
 */
final class DevClientSmokeM74 {
    private static final Logger LOGGER = LoggerFactory.getLogger("bettacraft/smoketest");

    private record Step(int delay, Runnable action) {}

    private final Minecraft mc = Minecraft.getInstance();
    private final Deque<Step> steps = new ArrayDeque<>();
    private final Map<String, BlockPos> at = new java.util.concurrent.ConcurrentHashMap<>();
    private int wait;
    private int problems;
    private String lang;
    private int guiScale;
    private long frames0, levelFrames0;

    DevClientSmokeM74() {
        then(1, () -> {
            mc.getTutorial().setStep(net.minecraft.client.tutorial.TutorialSteps.NONE);
            lang = mc.options.languageCode;
            guiScale = mc.options.guiScale().get();
            org.overengineer.bettacraft.client.DevHud.setHidden(mc, true);
            server(this::build);
        });
        then(100, () -> {
            if (at.isEmpty()) problem("the scene was not built");
            for (String k : List.of("spout", "fall1", "fall2", "fountain", "spout2", "fallA", "fallB", "fallC")) {
                BlockPos p = at.get(k);
                if (p == null || !(mc.level.getBlockEntity(p) instanceof WaterFeatureBlockEntity f) || !f.running())
                    problem(k + " does not run on the client: " + (p != null && mc.level.getBlockEntity(p) instanceof WaterFeatureBlockEntity f ? f.state() : "none"));
            }
        });
        if (PARTS.contains("shaders")) shaders();
        if (!PARTS.contains("all")) {
            then(5, () -> LOGGER.info("[smoketest] M74 done: {} problem(s)", problems));
            return;
        }
        then(1, () -> lookFrom("pond", 3.5, 7.5, 9.5));
        then(30, () -> {
            shot("pond");
            WaterFeatureRenderer.nanos = 0;
            WaterFeatureRenderer.draws = 0;
            WaterFeatureRenderer.repeats = 0;
            frames0 = frames();
            levelFrames0 = org.overengineer.bettacraft.client.render.BlockEntityCull.levelFrames;
        });
        // the render cost over 5 seconds with all eight in view
        then(100, () -> {
            long ticks = Math.max(1, frames() - frames0);
            long frames = Math.max(1, org.overengineer.bettacraft.client.render.BlockEntityCull.levelFrames - levelFrames0); // the level frames drawn
            double perFrameMs = WaterFeatureRenderer.nanos / 1e6 / frames, perDrawUs = WaterFeatureRenderer.draws == 0 ? 0 : WaterFeatureRenderer.nanos / 1e3 / WaterFeatureRenderer.draws;
            LOGGER.info("[smoketest] M74 render cost: {} ticks, {} frames, {} feature draws, {} ms per frame, {} us per draw, {} fps, {} repeated draws in one frame", ticks, frames, WaterFeatureRenderer.draws,
                    String.format(java.util.Locale.ROOT, "%.4f", perFrameMs), String.format(java.util.Locale.ROOT, "%.1f", perDrawUs), mc.getFps(), WaterFeatureRenderer.repeats);
            if (WaterFeatureRenderer.draws == 0) problem("no feature was drawn");
            // M74 follow-up: eight features in view now (a second spout and cascade): the limit is per feature drawn, 0.1 ms each
            double perFeature = perFrameMs / Math.max(1.0, WaterFeatureRenderer.draws / (double) frames);
            if (perFeature > 0.1) problem("the water features cost " + perFrameMs + " ms a frame (" + perFeature + " ms per feature)");
        });
        then(1, () -> lookFrom("spout", 1.6, 1.2, 2.6));
        then(25, () -> shot("spout"));
        then(1, () -> lookFrom("fall2", 2.4, 1.3, 3.2));
        then(25, () -> shot("cascade"));
        then(1, () -> lookFrom("fountain", 2.0, 3.0, 3.0));
        then(25, () -> shot("fountain"));
        // close: the water in the stones' channels and over their lips, the foam and rings below; the fountain's rings
        then(1, () -> lookFrom("fall2", 1.4, 1.9, 1.5));
        then(25, () -> shot("cascade_close"));
        then(1, () -> lookFrom("fountain", 0.9, 2.2, 1.3));
        then(25, () -> shot("fountain_close"));
        // M74 follow-up: the notch of the lower stone (the upper sheet falls through it into the channel), the landing in the pond
        // without foam, the disguised cascade beside the plain one and the disguised spout
        then(1, () -> lookFrom("fall2", 0.7, 1.7, 1.3));
        then(25, () -> shot("notch_close"));
        then(1, () -> lookFrom("fall2", 0.4, 2.0, 2.6));
        then(25, () -> shot("landing"));
        then(1, () -> lookFrom("fallB", -1.2, 1.5, 4.2));
        then(25, () -> shot("disguised"));
        then(1, () -> lookFrom("fallB", 0.9, 1.4, 1.6));
        then(25, () -> shot("disguised_close"));
        then(1, () -> lookFrom("spout2", 1.0, 1.0, 2.2));
        then(25, () -> shot("spout_disguised"));
        then(1, () -> lookFrom("filter", 3.5, 3.5, 4.5));
        then(25, () -> shot("filter"));
        // the features switched off: dry
        then(1, () -> server(p -> Features.set(Feature.POND_WATER_FEATURES, false)));
        then(60, () -> {
            for (String k : List.of("spout", "fall1", "fall2", "fountain")) {
                if (mc.level.getBlockEntity(at.get(k)) instanceof WaterFeatureBlockEntity f && f.running()) problem(k + " runs with the switch off");
            }
        });
        then(1, () -> lookFrom("pond", 3.5, 7.5, 9.5));
        then(25, () -> shot("pond_off"));
        then(1, () -> server(p -> Features.set(Feature.POND_WATER_FEATURES, true)));
        then(60, () -> {});
        // the menu's devices tab, en and de
        for (String code : List.of("en_us", "de_de")) {
            then(1, () -> {
                language(code);
                scale(4);
                org.overengineer.bettacraft.client.DevHud.setHidden(mc, false);
            });
            then(5, () -> {});
            menu();
            then(1, () -> {
                if (mc.gui.screen() instanceof PondScreen s) s.selectTabForTest(4);
            });
            then(6, () -> {
                shot(code + "_menu_devices");
                if (mc.gui.screen() instanceof PondScreen s) {
                    for (String f : s.textFitForTest()) problem(code + " devices tab: text too small: " + f);
                    for (String f : s.overflowForTest()) problem(code + " devices tab: " + f);
                }
            });
            closeAll();
        }
        then(1, () -> {
            language(lang);
            scale(guiScale);
        });
        // the overlays (the overlay mod of the run, if any)
        then(1, () -> lookFrom("pump", 1.6, 1.1, 1.2));
        then(30, () -> shot("overlay_pump"));
        then(1, () -> lookFrom("spout", 0.5, 1.4, 1.6));
        then(30, () -> shot("overlay_spout"));
        then(5, () -> {
            org.overengineer.bettacraft.client.DevHud.setHidden(mc, false);
            LOGGER.info("[smoketest] M74 done: {} problem(s)", problems);
        });
    }

    /** {@code -Pm74parts}: {@code all} (the scene) and {@code shaders} (the water with every pack of {@code -Pm74packs}); default both. */
    private static final java.util.Set<String> PARTS = java.util.Set.of(System.getProperty("bettacraft.smoketest.m74parts", "all,shaders").split(","));

    // ------------------------------------------------------------------ the water with and without shader packs

    /**
     * The jets, rings and the waterfall with every pack of {@code -Pm74packs} (default: none, and with Iris Complementary Reimagined
     * and BSL): the pack is switched in Iris (as the M63 smoke does), the jet views are taken with the water features shown and twice
     * hidden ({@link WaterFeatureRenderer#hiddenForTest}); in the middle of the picture (where the jet is) the shown picture must
     * differ from the hidden one at least twice as much as the two hidden ones differ from each other (and in 4 % of its pixels);
     * the particles and the shaders' water move between pictures. The jets and rings queued by the
     * block entities must also be drawn after the translucent blocks. Pictures {@code bettacraft_m74_<pack>_<view>[_hidden|_hidden2].png}.
     */
    private void shaders() {
        boolean iris = irisClass() != null;
        String wanted = System.getProperty("bettacraft.smoketest.m74packs", iris ? "none,ComplementaryReimagined_r5.10.zip,BSL_v10.1.8.zip" : "none");
        List<String> packs = new java.util.ArrayList<>();
        java.io.File dir = new java.io.File(mc.gameDirectory, "shaderpacks");
        for (String w : wanted.split(",")) {
            String pk = w.trim();
            if (pk.isEmpty()) continue;
            if (pk.equals("none") || iris && new java.io.File(dir, pk).exists()) packs.add(pk);
            else LOGGER.info("[smoketest] M74 pack {} skipped ({})", pk, iris ? "not in " + dir : "no Iris");
        }
        LOGGER.info("[smoketest] M74 shader packs: {} (Iris {})", packs, iris);
        then(1, this::rememberIris);
        for (String pack : packs) {
            String name = (iris ? "iris_" : "") + shortName(pack);
            then(1, () -> switchPack(pack));
            then(200, () -> logPack(pack));
            // the fountain's jet from the side and a little above (the pond behind it), the spout's arc, the cascade, the rings
            view(name, "jet", () -> lookAtFeature("fountain", true));
            view(name, "spoutjet", () -> lookAtFeature("spout", false));
            then(1, () -> lookFrom("fall2", 2.4, 1.3, 3.2));
            then(40, () -> shot(name + "_cascade"));
            then(1, () -> lookFrom("fountain", 0.9, 2.2, 1.3));
            then(40, () -> shot(name + "_fountain_close"));
            then(1, () -> {
                org.overengineer.bettacraft.client.render.LevelDraws.DROPPED.clear();
                WaterFeatureRenderer.jetsQueued = 0;
                WaterFeatureRenderer.jetsDrawn = 0;
                WaterFeatureRenderer.ringSetsDrawn = 0;
            });
            then(40, () -> {
                int q = WaterFeatureRenderer.jetsQueued, d = WaterFeatureRenderer.jetsDrawn, r = WaterFeatureRenderer.ringSetsDrawn;
                boolean ok = q > 0 && d > 0 && r > 0;
                LOGGER.info("[smoketest] M74 pack {}: level draws never drawn by their stage: {}", name, org.overengineer.bettacraft.client.render.LevelDraws.DROPPED);
                LOGGER.info("[smoketest] M74 pack {}: {} jets queued, {} jets and {} ring sets drawn after the translucent blocks in 2 s {}", name, q, d, r, ok ? "PASS" : "FAIL");
                if (!ok) problem("pack " + name + ": the jets or rings were not drawn after the translucent blocks (" + q + " queued, " + d + " jets, " + r + " ring sets drawn)");
            });
        }
        then(1, this::restoreIris);
        then(100, () -> {});
    }

    /** A view taken shown, hidden and hidden again; then the middle of the pictures is compared. */
    private void view(String pack, String view, Runnable look) {
        then(1, look);
        then(40, () -> shot(pack + "_" + view));
        then(1, () -> WaterFeatureRenderer.hiddenForTest = true);
        then(10, () -> shot(pack + "_" + view + "_hidden"));
        then(5, () -> shot(pack + "_" + view + "_hidden2"));
        then(1, () -> WaterFeatureRenderer.hiddenForTest = false);
        then(15, () -> compare(pack, view));
    }

    /** Eye beside the fountain's jet (or the spout's arc), a little above, looking at its middle. */
    private void lookAtFeature(String key, boolean fountain) {
        BlockPos p = at.get(key);
        if (p == null || !(mc.level.getBlockEntity(p) instanceof WaterFeatureBlockEntity be)) {
            problem("no feature " + key);
            return;
        }
        Vec3 target, side;
        if (fountain) {
            target = org.overengineer.bettacraft.client.render.WaterFeatureLook.fountainFoot(be).add(0, org.overengineer.bettacraft.client.render.WaterFeatureLook.fountainHeight(be) * 0.6, 0);
            side = new Vec3(2.2, 1.0, 1.1);
        } else {
            List<Vec3> arc = org.overengineer.bettacraft.client.render.WaterFeatureLook.spoutArc(be, 10);
            target = arc.get(arc.size() / 2);
            net.minecraft.core.Direction f = org.overengineer.bettacraft.client.render.WaterFeatureLook.facing(be);
            side = new Vec3(-f.getStepZ() * 2.0 + f.getStepX() * 0.6, 0.9, f.getStepX() * 2.0 + f.getStepZ() * 0.6);
        }
        Vec3 eye = target.add(side);
        Vec3 d = target.subtract(eye);
        float yaw = (float) Math.toDegrees(Math.atan2(-d.x, d.z));
        float pitch = (float) -Math.toDegrees(Math.atan2(d.y, Math.hypot(d.x, d.z)));
        server(pl -> pl.teleportTo(pl.level(), eye.x, eye.y - pl.getEyeHeight(), eye.z, java.util.Set.of(), yaw, pitch, true));
    }

    /** Share of the pixels in the middle box (16 % wide, 36 % high) that differ by more than 24 (mean of R, G, B). */
    private static double differ(java.awt.image.BufferedImage a, java.awt.image.BufferedImage b) {
        int w = a.getWidth(), h = a.getHeight(), x0 = (int) (w * 0.42), x1 = (int) (w * 0.58), y0 = (int) (h * 0.32), y1 = (int) (h * 0.68);
        int n = 0, diff = 0;
        for (int y = y0; y < y1; y++)
            for (int x = x0; x < x1; x++) {
                int p = a.getRGB(x, y), q = b.getRGB(x, y);
                int dd = Math.abs((p >> 16 & 255) - (q >> 16 & 255)) + Math.abs((p >> 8 & 255) - (q >> 8 & 255)) + Math.abs((p & 255) - (q & 255));
                n++;
                if (dd / 3 > 24) diff++;
            }
        return diff / (double) Math.max(1, n);
    }

    private void compare(String pack, String view) {
        java.io.File dir = new java.io.File(mc.gameDirectory, "screenshots");
        try {
            var shown = javax.imageio.ImageIO.read(new java.io.File(dir, "bettacraft_m74_" + pack + "_" + view + ".png"));
            var hidden = javax.imageio.ImageIO.read(new java.io.File(dir, "bettacraft_m74_" + pack + "_" + view + "_hidden.png"));
            var hidden2 = javax.imageio.ImageIO.read(new java.io.File(dir, "bettacraft_m74_" + pack + "_" + view + "_hidden2.png"));
            if (shown == null || hidden == null || hidden2 == null || shown.getWidth() != hidden.getWidth() || hidden.getWidth() != hidden2.getWidth()) {
                problem("pack " + pack + " " + view + ": pictures missing or of different sizes");
                return;
            }
            double water = differ(shown, hidden), noise = differ(hidden, hidden2);
            boolean ok = water >= 0.04 && water > 2 * noise;
            LOGGER.info("[smoketest] M74 pack {} {}: {} of the middle differs with the water shown, {} between two hidden pictures {}", pack, view,
                    String.format(java.util.Locale.ROOT, "%.4f", water), String.format(java.util.Locale.ROOT, "%.4f", noise), ok ? "PASS" : "FAIL");
            if (!ok) problem("pack " + pack + " " + view + ": the water features are not visible (" + water + " vs " + noise + ")");
        } catch (Exception e) {
            problem("pack " + pack + " " + view + ": " + e);
        }
    }

    // Iris by reflection (dev only), as in DevClientSmokeM63
    private String oldPack;
    private boolean oldEnabled;

    private static Class<?> irisClass() {
        try {
            return Class.forName("net.irisshaders.iris.Iris");
        } catch (Throwable t) {
            return null;
        }
    }

    private static Object irisConfig() throws ReflectiveOperationException {
        return irisClass().getMethod("getIrisConfig").invoke(null);
    }

    private void rememberIris() {
        if (irisClass() == null) return;
        try {
            Object cfg = irisConfig();
            Object name = cfg.getClass().getMethod("getShaderPackName").invoke(cfg);
            oldPack = name instanceof java.util.Optional<?> o ? o.map(String::valueOf).orElse("") : String.valueOf(name);
            oldEnabled = (boolean) cfg.getClass().getMethod("areShadersEnabled").invoke(cfg);
        } catch (Throwable t) {
            LOGGER.warn("[smoketest] M74 could not read the Iris config", t);
        }
    }

    private void restoreIris() {
        if (irisClass() == null || oldPack == null) return;
        applyIris(oldPack.isEmpty() ? null : oldPack, oldEnabled);
    }

    private void switchPack(String pack) {
        if (irisClass() == null) return;
        applyIris(pack.equals("none") ? null : pack, !pack.equals("none"));
    }

    private void applyIris(String pack, boolean enabled) {
        try {
            Object cfg = irisConfig();
            if (pack != null) cfg.getClass().getMethod("setShaderPackName", String.class).invoke(cfg, pack);
            cfg.getClass().getMethod("setShadersEnabled", boolean.class).invoke(cfg, enabled);
            cfg.getClass().getMethod("save").invoke(cfg);
            irisClass().getMethod("reload").invoke(null);
        } catch (Throwable t) {
            problem("could not switch Iris to " + pack + " (" + enabled + "): " + t);
        }
    }

    private void logPack(String pack) {
        boolean inUse = org.overengineer.bettacraft.client.interior.IrisCompat.shaderPackInUse();
        boolean ok = pack.equals("none") ? !inUse : inUse;
        LOGGER.info("[smoketest] M74 pack {}: shader pack in use {} {}", pack, inUse, ok ? "PASS" : "FAIL");
        if (!ok) problem("pack " + pack + " not in use as asked (in use: " + inUse + ")");
    }

    private static String shortName(String pack) {
        if (pack.equals("none")) return "noshader";
        String s = pack.replace(".zip", "").toLowerCase(java.util.Locale.ROOT);
        if (s.startsWith("complementaryreimagined")) return "reimagined";
        if (s.startsWith("complementaryunbound")) return "unbound";
        if (s.startsWith("bsl")) return "bsl";
        if (s.startsWith("makeup")) return "makeup";
        return s.replaceAll("[^a-z0-9]+", "_");
    }


    int problems() {
        return problems;
    }

    private long frames() {
        return mc.levelRenderer == null ? 0 : FRAMES.get();
    }

    /** Client ticks of the scene (the frames are worked out from them and the frame rate). */
    private static final java.util.concurrent.atomic.AtomicLong FRAMES = new java.util.concurrent.atomic.AtomicLong();

    // ------------------------------------------------------------------ the scene

    private void build(ServerPlayer p) {
        ServerLevel level = p.level();
        level.getGameRules().set(net.minecraft.world.level.gamerules.GameRules.ADVANCE_TIME, false, level.getServer());
        DevClientWorldTour.clearWeather(level);
        org.overengineer.bettacraft.gametest.framework.DevTime.set(level, 6000);
        p.getAbilities().flying = true;
        BlockPos base = p.blockPosition().offset(6, 1, 18);
        clear(level, base.offset(-4, 0, -6), 40, 24);
        Map<String, BlockPos> scene = DevShowcaseM74.pond(level, base);
        for (String problem : DevShowcaseM74.PROBLEMS) problem("scene: " + problem);
        for (Entity e : level.getEntities((Entity) null, new AABB(net.minecraft.world.phys.Vec3.atCenterOf(base.offset(-4, -6, -6)), net.minecraft.world.phys.Vec3.atCenterOf(base.offset(40, 8, 24))), e -> e instanceof Mob)) {
            if (e instanceof Mob m) SmokeFreeze.freeze(m, true);
        }
        at.putAll(scene);
        LOGGER.info("[smoketest] M74 scene at {}: {}", base, scene.keySet());
    }

    /** Air from y-1 up, the ground (grass over dirt) at y-2 and below, over x 0..sx, z 0..sz from {@code min}. */
    private static void clear(ServerLevel level, BlockPos min, int sx, int sz) {
        for (int x = 0; x < sx; x++)
            for (int z = 0; z < sz; z++) {
                level.setBlock(min.offset(x, -2, z), Blocks.GRASS_BLOCK.defaultBlockState(), Block.UPDATE_CLIENTS);
                for (int y = -6; y < -2; y++) level.setBlock(min.offset(x, y, z), Blocks.DIRT.defaultBlockState(), Block.UPDATE_CLIENTS);
                for (int y = -1; y < 12; y++) {
                    BlockPos q = min.offset(x, y, z);
                    if (!level.getBlockState(q).isAir()) level.setBlock(q, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
                }
            }
    }

    private void menu() {
        then(1, () -> server(p -> {
            BlockPos pos = at.get("pump");
            if (pos == null || !(p.level().getBlockEntity(pos) instanceof PondPumpBlockEntity be)) {
                problem("no pump");
                return;
            }
            p.teleportTo(p.level(), pos.getX() - 1.5, pos.getY() + 1, pos.getZ() + 0.5, java.util.Set.of(), -90F, 30F, true);
            p.setShiftKeyDown(false);
            PondCare.use(p, be);
            if (!(p.containerMenu instanceof PondMenu)) problem("the pond menu did not open");
        }));
        then(20, () -> {
            if (!(mc.gui.screen() instanceof PondScreen s)) problem("no pond screen: " + mc.gui.screen());
            else if (s.getMenu().view() == null) problem("the pond menu has no view");
        });
    }

    private void closeAll() {
        then(1, () -> server(ServerPlayer::closeContainer));
        then(3, () -> mc.gui.setScreen(null));
    }

    private void language(String code) {
        mc.options.languageCode = code;
        mc.getLanguageManager().setSelected(code);
        mc.getLanguageManager().onResourceManagerReload(mc.getResourceManager());
        if (mc.gui.screen() != null) mc.gui.screen().resize(mc.getWindow().getGuiScaledWidth(), mc.getWindow().getGuiScaledHeight());
    }

    private void scale(int s) {
        mc.options.guiScale().set(s);
        mc.resizeGui();
    }

    private void problem(String what) {
        problems++;
        LOGGER.error("[smoketest] M74 FAIL: {}", what);
    }

    /** The eye {@code (dx, dy, dz)} from the block {@code key}, looking at it. */
    private void lookFrom(String key, double dx, double dy, double dz) {
        BlockPos target = at.get(key);
        if (target == null) {
            problem("no position " + key);
            return;
        }
        Vec3 c = Vec3.atCenterOf(target);
        Vec3 eye = c.add(dx, dy, dz);
        Vec3 d = c.subtract(eye);
        float yaw = (float) Math.toDegrees(Math.atan2(-d.x, d.z));
        float pitch = (float) -Math.toDegrees(Math.atan2(d.y, Math.hypot(d.x, d.z)));
        server(p -> p.teleportTo(p.level(), eye.x, eye.y - p.getEyeHeight(), eye.z, java.util.Set.of(), yaw, pitch, true));
    }

    private void then(int delay, Runnable action) {
        steps.add(new Step(delay, action));
    }

    boolean tick() {
        FRAMES.incrementAndGet();
        if (mc.player != null && !steps.isEmpty()) {
            mc.player.getAbilities().flying = true;
            mc.player.setDeltaMovement(Vec3.ZERO);
        }
        if (mc.gui.screen() instanceof net.minecraft.client.gui.screens.PauseScreen) mc.gui.setScreen(null);
        mc.gui.toastManager().clear();
        if (steps.isEmpty()) return true;
        Step st = steps.peek();
        if (wait < st.delay()) {
            wait++;
            return false;
        }
        steps.poll();
        wait = 0;
        st.action().run();
        return steps.isEmpty();
    }

    private void server(Consumer<ServerPlayer> action) {
        var server = mc.getSingleplayerServer();
        server.execute(() -> action.accept(server.getPlayerList().getPlayers().getFirst()));
    }

    private void shot(String name) {
        Screenshot.grab(mc.gameDirectory, "bettacraft_m74_" + name + ".png", mc.gameRenderer.mainRenderTarget(), 1, c -> {});
    }
}
