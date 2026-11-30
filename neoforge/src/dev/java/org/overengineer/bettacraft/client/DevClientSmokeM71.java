package org.overengineer.bettacraft.client;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.LinkedHashMap;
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
import org.overengineer.bettacraft.client.screen.PondScreen;
import org.overengineer.bettacraft.command.DevShowcaseM71;
import org.overengineer.bettacraft.pond.PondCare;
import org.overengineer.bettacraft.pond.PondMenu;
import org.overengineer.bettacraft.pond.PondPumpBlockEntity;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * M71 client smoke ({@code -Psmoketestm71}, NeoForge and Fabric, background window): the showcase row of ponds
 * ({@link DevShowcaseM71}): every pond from above and from the side under water, the pond plants close (all ages, the tall
 * halves, the lilies and their flowers), every new fish close (frozen), the frozen winter pond beside the heated one, every tab of
 * the pond menu (en and de; the open and the too big pond's overview too) and the info overlay at the pump. Checks: the ponds'
 * statuses ({@link DevShowcaseM71#PROBLEMS}), that the menu opens at the pump with a view, that its text fits. Screenshots
 * {@code run/screenshots/bettacraft_m71_<shot>.png}.
 */
final class DevClientSmokeM71 {
    private static final Logger LOGGER = LoggerFactory.getLogger("bettacraft/smoketest");

    private record Step(int delay, Runnable action) {}

    private final Minecraft mc = Minecraft.getInstance();
    private final Deque<Step> steps = new ArrayDeque<>();
    private final Map<String, BlockPos> at = new java.util.concurrent.ConcurrentHashMap<>();
    private int wait;
    private int problems;
    private String lang;
    private int guiScale;

    DevClientSmokeM71() {
        then(1, () -> {
            mc.getTutorial().setStep(net.minecraft.client.tutorial.TutorialSteps.NONE);
            lang = mc.options.languageCode;
            guiScale = mc.options.guiScale().get();
            org.overengineer.bettacraft.client.DevHud.setHidden(mc, true);
            server(this::build);
        });
        then(80, () -> {
            if (at.isEmpty()) problem("the scene was not built");
        });
        // the ponds from above and from the side under water
        for (String pond : List.of("garden", "tropic", "salt", "open", "big", "cold", "warm")) {
            then(1, () -> lookAt(at.get(pond), 0, 9, -10));
            then(25, () -> shot("pond_" + pond + "_above"));
            then(1, () -> underWater(pond));
            then(25, () -> shot("pond_" + pond + "_under"));
        }
        then(1, () -> lookAt(midpoint(at.get("cold"), at.get("warm")), 0, 9, -9));
        then(25, () -> shot("winter_heater_hole"));
        // the plants close
        List<String> plants = List.of("plant_water_lily_white", "plant_water_lily_pink", "plant_water_lily_red", "plant_water_lily_yellow",
                "plant_yellow_pond_lily", "plant_sacred_lotus", "plant_mares_tail", "plant_cattail", "plant_common_reed", "plant_flowering_rush",
                "plant_pickerelweed", "plant_yellow_flag_iris", "plant_arrowhead", "plant_marsh_marigold", "plant_water_soldier", "plant_water_violet",
                "bank");
        for (String k : plants) {
            then(1, () -> {
                BlockPos p = at.get(k);
                if (p == null) problem("no position " + k);
                else if (k.contains("lily")) lookAt(p, 0.4, 1.6, -1.9);
                else if (k.contains("soldier") || k.contains("violet")) lookAt(p, 0.3, 0.9, -1.5);
                // M72: the marsh marigold on the north bank, from above the pond's water south of it (the plant on its bank, above the water)
                else if (k.equals("plant_marsh_marigold")) eyeAt(Vec3.atCenterOf(p).add(0.35, 0.75, 1.45), Vec3.atCenterOf(p).add(0, -0.1, 0));
                // M72: close, from the east along the plant's row and a little above it, looking down onto its upper half: the plant
                // alone (from 2.8 blocks away the plants of the other shelf row stood in front of it, the mare's tail, young then,
                // showed nothing above the water), the feet clear of the water
                else eyeAt(Vec3.atCenterOf(p.above()).add(1.2, 1.1, 0.25), Vec3.atCenterOf(p.above()).add(0, -0.15, 0));
            });
            then(20, () -> {
                if (mc.player != null) {
                    LOGGER.info("[smoketest] M71 {}: eye {} in water {}, pose {}", k, mc.player.getEyePosition(),
                            mc.player.isEyeInFluid(net.minecraft.tags.FluidTags.WATER), mc.player.getPose());
                    if (!k.contains("soldier") && !k.contains("violet") && mc.player.isEyeInFluid(net.minecraft.tags.FluidTags.WATER)) problem(k + ": the camera is under water");
                }
                shot(k);
            });
        }
        then(1, () -> lookAt(at.get("plant_cattail"), 2.6, 1.2, -1.2));
        then(20, () -> shot("plant_cattail_ages"));
        // M72: the tropical pond's multiblock filter with its two pond heater segments (from the land side, a little above)
        then(1, () -> lookAt(at.get("tropic_filter"), -2.2, 1.4, -3.0));
        then(25, () -> shot("filter_segments"));
        for (String k : List.of("aquatic_amazon_sword", "aquatic_cryptocoryne_flamingo", "aquatic_rotala_rotundifolia", "coral_zoanthus", "coral_acropora")) {
            then(1, () -> {
                BlockPos p = at.get(k);
                if (p != null) eyeAt(Vec3.atCenterOf(p).add(0, 0.6, -1.6), Vec3.atCenterOf(p));
            });
            then(20, () -> shot(k));
        }
        // the new fish close (frozen, under water)
        for (String id : List.of("koi", "goldfish", "shubunkin", "sunbleak", "bitterling", "stickleback", "golden_orfe", "pumpkinseed", "garibaldi")) {
            then(1, () -> fish(id));
            then(20, () -> shot("fish_" + id));
        }
        // the menu, en and de
        for (String code : List.of("en_us", "de_de")) {
            then(1, () -> {
                language(code);
                scale(4); // the default GUI scale of the 1280 x 960 window (and the handbook's crops)
                org.overengineer.bettacraft.client.DevHud.setHidden(mc, false);
            });
            then(5, () -> {});
            menu("garden_pump");
            for (int i = 0; i < PondScreen.tabCountForTest(); i++) {
                final int tab = i;
                then(1, () -> {
                    if (mc.gui.screen() instanceof PondScreen s) {
                        s.selectTabForTest(tab);
                        if (tab == 2) s.selectAnimalForTest(0);
                    }
                });
                then(6, () -> {
                    shot(code + "_menu_" + tab);
                    if (mc.gui.screen() instanceof PondScreen s) {
                        for (String f : s.textFitForTest()) problem(code + " tab " + tab + ": text too small: " + f);
                        for (String f : s.overflowForTest()) problem(code + " tab " + tab + ": " + f);
                    }
                });
            }
            closeAll();
            menu("tropic_pump");
            then(1, () -> {
                if (mc.gui.screen() instanceof PondScreen s) s.selectTabForTest(3);
            });
            then(6, () -> shot(code + "_menu_tropic_breeding"));
            then(1, () -> {
                if (mc.gui.screen() instanceof PondScreen s) s.selectTabForTest(1);
            });
            then(6, () -> shot(code + "_menu_tropic_water"));
            closeAll();
            // M72: the tropical pond's multiblock filter: its screen (its pond heater segments, the pond it runs for); then a filter
            // with seven segments above it (the seventh is not counted: the screen says so), taken down again
            then(1, () -> server(p -> {
                BlockPos head = at.get("tropic_filter");
                if (head != null) p.teleportTo(p.level(), head.getX() - 1.5, head.getY() - 1, head.getZ() + 0.5, java.util.Set.of(), -90F, 20F, true);
            }));
            then(3, () -> {
                BlockPos head = at.get("tropic_filter");
                if (head == null) problem("no tropical pond filter");
                else mc.gui.setScreen(new org.overengineer.bettacraft.client.screen.MultiblockFilterScreen(head));
            });
            then(8, () -> shot(code + "_filter_screen"));
            then(1, () -> mc.gui.setScreen(null));
            then(1, () -> server(p -> {
                BlockPos base = at.get("tropic_filter").above(5);
                var seven = org.overengineer.bettacraft.command.DevPonds.multiblockFilter(p.level(), base, net.minecraft.core.Direction.EAST, 2,
                        org.overengineer.bettacraft.registry.ModItems.FILTER_FOAM.get(), org.overengineer.bettacraft.command.DevOverlayScene.sevenSegments());
                if (seven.ignoredSegments().size() != 1 || seven.heaterCount() + seven.coolerCount() != 6)
                    problem("seven segments: " + seven.heaterCount() + " heaters, " + seven.coolerCount() + " coolers, ignored " + seven.ignoredSegments());
                p.teleportTo(p.level(), base.getX() - 1.5, base.getY() + 2, base.getZ() + 0.5, java.util.Set.of(), -90F, 20F, true);
            }));
            then(3, () -> {
                BlockPos head = at.get("tropic_filter");
                if (head != null) mc.gui.setScreen(new org.overengineer.bettacraft.client.screen.MultiblockFilterScreen(head.above(8)));
            });
            then(8, () -> shot(code + "_filter_screen_seven"));
            then(1, () -> mc.gui.setScreen(null));
            then(1, () -> server(p -> {
                BlockPos base = at.get("tropic_filter").above(5);
                for (BlockPos q : BlockPos.betweenClosed(base.above(), base.offset(1, 10, 0)))
                    p.level().setBlock(q, net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), 3);
            }));
            closeAll();
            for (String k : List.of("open_pump", "big_pump", "cold_pump")) {
                menu(k);
                then(6, () -> shot(code + "_menu_" + k));
                closeAll();
            }
        }
        then(1, () -> {
            language(lang);
            scale(guiScale);
        });
        // the overlay at the pump (the overlay mod of the run, if any)
        // M72: the tropical pond's pump from its open water (its multiblock filter stands on top, the rim beside it; the garden
        // pond's shelf plants stand in front of its pump)
        then(1, () -> lookAt(at.get("tropic_pump"), 1.4, 0.1, 0.0));
        then(30, () -> shot("overlay_pump"));
        then(1, () -> lookAt(at.get("plant_water_lily_white"), 0.3, 1.5, -1.5));
        then(30, () -> shot("overlay_lily"));
        then(5, () -> {
            org.overengineer.bettacraft.client.DevHud.setHidden(mc, false);
            LOGGER.info("[smoketest] M71 done: {} problem(s)", problems);
        });
    }

    int problems() {
        return problems;
    }

    // ------------------------------------------------------------------ the scene

    private void build(ServerPlayer p) {
        ServerLevel level = p.level();
        level.getGameRules().set(net.minecraft.world.level.gamerules.GameRules.ADVANCE_TIME, false, level.getServer());
        DevClientWorldTour.clearWeather(level);
        org.overengineer.bettacraft.gametest.framework.DevTime.set(level, 6000);
        p.getAbilities().flying = true;
        BlockPos base = p.blockPosition().offset(12, 1, 24);
        clear(level, base.offset(-8, 0, -5), 150, 32);
        Map<String, BlockPos> row = DevShowcaseM71.row(level, base);
        for (String problem : DevShowcaseM71.PROBLEMS) problem("pond: " + problem);
        // every animal of the row stands still
        for (Entity e : level.getEntities((Entity) null, new AABB(net.minecraft.world.phys.Vec3.atCenterOf(base.offset(-8, -6, -5)), net.minecraft.world.phys.Vec3.atCenterOf(base.offset(150, 8, 32))), e -> e instanceof Mob)) {
            if (e instanceof Mob m) org.overengineer.bettacraft.client.SmokeFreeze.freeze(m, true);
        }
        at.putAll(row);
        LOGGER.info("[smoketest] M71 scene at {}: {}", base, row.keySet());
    }

    /** Air from y-1 up, the ground (grass over dirt) at y-2 and below, over x 0..sx, z 0..sz from {@code min}. */
    private static void clear(ServerLevel level, BlockPos min, int sx, int sz) {
        for (int x = 0; x < sx; x++)
            for (int z = 0; z < sz; z++) {
                level.setBlock(min.offset(x, -2, z), Blocks.GRASS_BLOCK.defaultBlockState(), Block.UPDATE_CLIENTS);
                for (int y = -5; y < -2; y++) level.setBlock(min.offset(x, y, z), Blocks.DIRT.defaultBlockState(), Block.UPDATE_CLIENTS);
                for (int y = -1; y < 12; y++) {
                    BlockPos q = min.offset(x, y, z);
                    if (!level.getBlockState(q).isAir()) level.setBlock(q, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
                }
            }
    }

    private static BlockPos midpoint(BlockPos a, BlockPos b) {
        if (a == null || b == null) return a == null ? b : a;
        return new BlockPos((a.getX() + b.getX()) / 2, a.getY(), (a.getZ() + b.getZ()) / 2);
    }

    /** The eye under water, just inside the west wall at the pump's height, looking east across the pond. */
    private void underWater(String pond) {
        BlockPos pump = at.get(pond + "_pump"), c = at.get(pond);
        if (pump == null || c == null) return;
        Vec3 eye = new Vec3(pump.getX() + 3.3, pump.getY() - 0.45, pump.getZ() + 0.5); // past the shallow shelf, in the lower water
        eyeAt(eye, new Vec3(c.getX() + 0.5, pump.getY() - 0.3, c.getZ() + 0.5));
    }

    /** Close to the first fish of the species: the eye in the water 1.4 blocks south of it. */
    private void fish(String id) {
        server(p -> {
            BlockPos at0 = at.get("fish_" + id);
            if (at0 == null) {
                problem("no fish " + id);
                return;
            }
            Entity best = null;
            for (Entity e : p.level().getEntities((Entity) null, new AABB(at0).inflate(4),
                    e -> e instanceof org.overengineer.bettacraft.entity.tankmate.TankmateEntity m && m.species().id().equals(id))) {
                if (best == null || e.distanceToSqr(Vec3.atCenterOf(at0)) < best.distanceToSqr(Vec3.atCenterOf(at0))) best = e;
            }
            if (best == null) {
                problem("fish " + id + " not found");
                return;
            }
            best.setYRot(90F);
            best.setYHeadRot(90F);
            if (best instanceof Mob m) m.setYBodyRot(90F);
            Vec3 c = best.position().add(0, best.getBbHeight() / 2, 0);
            double far = Math.max(1.3, best.getBbWidth() * 3.2);
            // the first side whose eye is in the open water (not in a wall or the ground)
            Vec3 eye = c.add(0, 0.05, -far);
            for (Vec3 off : new Vec3[]{new Vec3(0, 0.05, -far), new Vec3(far, 0.05, 0), new Vec3(-far, 0.05, 0), new Vec3(0, 0.05, far)}) {
                Vec3 q = c.add(off);
                var st = p.level().getBlockState(BlockPos.containing(q));
                if (st.getCollisionShape(p.level(), BlockPos.containing(q)).isEmpty() && st.getFluidState().is(net.minecraft.tags.FluidTags.WATER)) {
                    eye = q;
                    break;
                }
            }
            if (Math.abs(eye.x - c.x) > 0.5) { // seen along x: the fish turned to show its side
                best.setYRot(0F);
                best.setYHeadRot(0F);
                if (best instanceof Mob m) m.setYBodyRot(0F);
            }
            float yaw = (float) Math.toDegrees(Math.atan2(-(c.x - eye.x), c.z - eye.z));
            p.teleportTo(p.level(), eye.x, eye.y - p.getEyeHeight(), eye.z, java.util.Set.of(), yaw, 0F, false);
        });
    }

    private void menu(String pumpKey) {
        then(1, () -> server(p -> {
            BlockPos pos = at.get(pumpKey);
            if (pos == null || !(p.level().getBlockEntity(pos) instanceof PondPumpBlockEntity be)) {
                problem("no pump " + pumpKey);
                return;
            }
            p.teleportTo(p.level(), pos.getX() - 1.5, pos.getY() + 1, pos.getZ() + 0.5, java.util.Set.of(), -90F, 30F, false);
            p.setShiftKeyDown(false);
            PondCare.use(p, be);
            if (!(p.containerMenu instanceof PondMenu)) problem("the pond menu did not open at " + pumpKey);
        }));
        then(20, () -> {
            if (!(mc.gui.screen() instanceof PondScreen s)) problem("no pond screen: " + mc.gui.screen());
            else if (s.getMenu().view() == null) problem("the pond menu has no view at " + pumpKey);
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
        LOGGER.error("[smoketest] M71 FAIL: {}", what);
    }

    private void lookAt(BlockPos target, double dx, double dy, double dz) {
        if (target == null) {
            problem("no target");
            return;
        }
        Vec3 c = Vec3.atCenterOf(target);
        eyeAt(c.add(dx, dy, dz), c);
    }

    private void eyeAt(Vec3 eye, Vec3 target) {
        Vec3 d = target.subtract(eye);
        float yaw = (float) Math.toDegrees(Math.atan2(-d.x, d.z));
        float pitch = (float) -Math.toDegrees(Math.atan2(d.y, Math.hypot(d.x, d.z)));
        server(p -> p.teleportTo(p.level(), eye.x, eye.y - p.getEyeHeight(), eye.z, java.util.Set.of(), yaw, pitch, false));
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
        mc.gui.toastManager().clear(); // no advancement or recipe toasts over the pictures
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
        Screenshot.grab(mc.gameDirectory, "bettacraft_m71_" + name + ".png", mc.gameRenderer.mainRenderTarget(), 1, c -> {});
    }
}
