package org.overengineer.bettacraft.client;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.function.Consumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.components.AbstractButton;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import org.overengineer.bettacraft.command.DevOverlayScene;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * M84 client smoke ({@code -Psmoketestm84 [-Pm84parts=menus,...] [-Pm84tag=before|after|dark]}, NeoForge and Fabric, background
 * window). Parts:
 * <ul>
 * <li>{@code menus}: the overlay scene ({@link DevOverlayScene}: every block of ours, tanks, ponds, an aquarist); every block is
 * clicked with an empty hand, every window that opens is photographed (the tank's window once per tab), then the aquarist's
 * windows. The server's ticks are frozen first, so the numbers stay the same from run to run: {@code tools/assetgen/compare_menus.py}
 * compares the runs (before / after M84 without Dark Mode Everywhere: the same pixels; with it: dark).</li>
 * </ul>
 * Screenshots {@code run/screenshots/bettacraft_m84_<tag>_*.png}.
 */
final class DevClientSmokeM84 {
    private static final Logger LOGGER = LoggerFactory.getLogger("bettacraft/smoketest");

    private record Step(int delay, Runnable action) {}

    private final Minecraft mc = Minecraft.getInstance();
    private final Deque<Step> steps = new ArrayDeque<>();
    private final Set<String> parts;
    private final String tag = System.getProperty("bettacraft.smoketest.m84tag", "after");
    private int wait;
    private int problems;
    private volatile List<DevOverlayScene.Target> targets;
    private volatile BlockPos sceneAt;
    private volatile java.util.UUID tankId;
    private final List<String> opened = new ArrayList<>();

    DevClientSmokeM84() {
        parts = new LinkedHashSet<>(List.of(System.getProperty("bettacraft.smoketest.m84parts", "menus").split(",")));
        then(1, () -> {
            mc.getTutorial().setStep(net.minecraft.client.tutorial.TutorialSteps.NONE);
            mc.options.guiScale().set(2);
            mc.resizeDisplay();
            server(p -> p.serverLevel().setDayTime(6000));
            darkMode();
        });
        if (parts.contains("menus")) menus();
    }

    // ------------------------------------------------------------------ part menus

    private void menus() {
        then(1, () -> server(p -> {
            // a fixed place (not the spawn, which differs from world to world), so the views of two runs are the same
            sceneAt = new BlockPos(4, p.blockPosition().getY() + 2, 12);
            p.teleportTo(p.serverLevel(), 0.5, p.getY(), 0.5, 0F, 0F);
            targets = DevOverlayScene.build(p.serverLevel(), sceneAt);
        }));
        then(120, () -> {
            if (targets == null) {
                problem("the scene was not built");
                return;
            }
            server(p -> p.getServer().tickRateManager().setFrozen(true));
            List<BlockPos> seen = new ArrayList<>();
            for (DevOverlayScene.Target t : targets) {
                if (t.entity != null || seen.contains(t.pos)) continue;
                // the tank window: three tanks (named with cabinets, unnamed with animals, the paludarium with its climate tab)
                if (t.id.startsWith("tank_") || t.id.startsWith("nopower_tank")) {
                    if (!List.of("tank_named_front_low", "tank_unnamed", "tank_paludarium").contains(t.id)) continue;
                }
                seen.add(t.pos);
                menuAt(t);
            }
            aquarist();
            clientWindows();
            then(1, () -> server(p -> p.getServer().tickRateManager().setFrozen(false)));
            then(1, () -> {
                if (opened.size() < 15) problem("only " + opened.size() + " windows opened: " + opened);
            });
        });
    }

    /** Clicks the block of {@code t} with an empty hand from in front of it; photographs the window that opens (if any). */
    private void menuAt(DevOverlayScene.Target t) {
        Direction from = t.from == null ? Direction.NORTH : t.from;
        then(1, () -> {
            mc.setScreen(null);
            server(p -> {
                Vec3 eye = Vec3.atCenterOf(t.pos).relative(from, 2.2);
                p.teleportTo(p.serverLevel(), eye.x, eye.y - p.getEyeHeight(), eye.z, p.getYRot(), p.getXRot());
                p.lookAt(net.minecraft.commands.arguments.EntityAnchorArgument.Anchor.EYES, Vec3.atCenterOf(t.pos));
                p.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
                p.setShiftKeyDown(false);
                Vec3 hit = Vec3.atCenterOf(t.pos).relative(from, 0.5);
                p.gameMode.useItemOn(p, p.serverLevel(), ItemStack.EMPTY, InteractionHand.MAIN_HAND, new BlockHitResult(hit, from, t.pos, false));
            });
        });
        then(12, () -> {
            Screen s = mc.screen;
            if (s == null || s instanceof net.minecraft.client.gui.screens.PauseScreen) return;
            String name = t.id + "_" + s.getClass().getSimpleName();
            if (opened.stream().anyMatch(o -> o.endsWith("_" + s.getClass().getSimpleName())) && !s.getClass().getSimpleName().equals("TankScreen")) {
                // one picture per kind of window (the second tank window is the same kind, kept: the tanks differ)
                return;
            }
            opened.add(name);
            mouseAway();
            if (s instanceof org.overengineer.bettacraft.client.screen.TankScreen) tankTabs(t.id);
            shotNext("menu_" + name);
        });
        then(1, () -> {
            if (mc.player != null) mc.player.closeContainer();
            mc.setScreen(null);
        });
    }

    /** Presses each tab of the open tank window and photographs it. */
    private void tankTabs(String id) {
        if (!(mc.screen instanceof org.overengineer.bettacraft.client.screen.TankScreen ts)) return;
        List<AbstractButton> tabs = new ArrayList<>();
        for (var c : ts.children()) if (c instanceof org.overengineer.bettacraft.client.screen.TankScreen.TabButton b) tabs.add(b);
        for (int i = 1; i < tabs.size(); i++) {
            int k = i;
            stepsFront(List.of(new Step(1, () -> {
                if (mc.screen == ts) tabs.get(k).onPress();
            }), new Step(6, () -> {
                mouseAway();
                shot("menu_" + id + "_TankScreen_tab" + k);
            })));
        }
    }

    /** The aquarist of the scene: hired by the player, his window and the window of one species. */
    private void aquarist() {
        then(1, () -> {
            mc.setScreen(null);
            server(p -> {
                Entity aq = null;
                for (DevOverlayScene.Target t : targets) if (t.id.equals("aquarist") && t.entity != null) aq = p.serverLevel().getEntity(t.entity);
                if (!(aq instanceof org.overengineer.bettacraft.aquarist.AquaristEntity a)) {
                    problem("no aquarist in the scene");
                    return;
                }
                p.teleportTo(p.serverLevel(), a.getX(), a.getY(), a.getZ() - 2.0, 0F, 10F);
                var tc = org.overengineer.bettacraft.tank.TankMultiblock.getController(p.serverLevel(), pos("tank_unnamed"));
                if (tc != null) tankId = tc.getTank().id();
                p.interactOn(a, InteractionHand.MAIN_HAND);
            });
        });
        then(15, () -> {
            if (mc.screen == null) {
                problem("the aquarist's window did not open");
                return;
            }
            opened.add("aquarist_" + mc.screen.getClass().getSimpleName());
            mouseAway();
            shot("menu_aquarist_" + mc.screen.getClass().getSimpleName());
        });
        then(1, () -> {
            if (mc.screen instanceof org.overengineer.bettacraft.client.screen.AquaristScreen as && tankId != null)
                mc.setScreen(new org.overengineer.bettacraft.client.screen.AquaristSpeciesScreen(as, tankId));
            else problem("no aquarist species window (tank " + tankId + ")");
        });
        then(8, () -> photograph("aquarist_species"));
        then(1, () -> {
            if (mc.player != null) mc.player.closeContainer();
            mc.setScreen(null);
        });
    }

    /** The windows that open on the client alone (their blocks open them by a packet) and the sump's window. */
    private void clientWindows() {
        clientWindow("regulator", () -> new org.overengineer.bettacraft.client.screen.RegulatorScreen(pos("external_filter")));
        clientWindow("water_changer", () -> new org.overengineer.bettacraft.client.screen.WaterChangerScreen(pos("water_change_controller")));
        clientWindow("multiblock_filter", () -> new org.overengineer.bettacraft.client.screen.MultiblockFilterScreen(pos("filter_pump_head")));
        clientWindow("monitor_editor", () -> new org.overengineer.bettacraft.client.screen.MonitorEditorScreen(pos("device_monitor")));
        clientWindow("filter_link", () -> new org.overengineer.bettacraft.client.screen.FilterLinkScreen(new org.overengineer.bettacraft.network.FilterLinkPayload(
                pos("external_filter"), List.of(new org.overengineer.bettacraft.network.FilterLinkPayload.Option(pos("external_filter").east(), pos("tank_unnamed"),
                        "Aquarium", 0, 3, 2, 2)), 0)));
        then(1, () -> {
            mc.setScreen(null);
            org.overengineer.bettacraft.client.screen.ConfirmEmptyScreen.open(InteractionHand.MAIN_HAND, new ItemStack(net.minecraft.world.item.Items.WATER_BUCKET));
        });
        then(8, () -> photograph("confirm_empty"));
        // the sump's chambers (a cabinet's window opens it by a button; here directly)
        then(1, () -> nearTo(pos("cabinet_front_0")));
        then(6, () -> {
            mc.setScreen(null);
            server(p -> {
                BlockPos c = pos("cabinet_front_0");
                if (p.serverLevel().getBlockEntity(c) instanceof org.overengineer.bettacraft.equipment.CabinetBlockEntity cab) {
                    if (!cab.hasSump()) cab.setSumpItem(new ItemStack(org.overengineer.bettacraft.registry.ModItems.SUMP.get()));
                    org.overengineer.bettacraft.platform.Platform.get().openMenu(p, new net.minecraft.world.SimpleMenuProvider(
                            (cid, inv, pl) -> new org.overengineer.bettacraft.equipment.SumpMenu(cid, inv, cab),
                            net.minecraft.network.chat.Component.translatable("gui.bettacraft.sump.title")), b -> b.writeBlockPos(c));
                } else problem("no cabinet for the sump window");
            });
        });
        then(12, () -> photograph("sump"));
        then(1, () -> {
            if (mc.player != null) mc.player.closeContainer();
            mc.setScreen(null);
        });
    }

    private void clientWindow(String name, java.util.function.Supplier<Screen> make) {
        then(1, () -> nearTo(pos(name.equals("regulator") || name.equals("filter_link") ? "external_filter" : name.equals("water_changer") ? "water_change_controller"
                : name.equals("multiblock_filter") ? "filter_chamber_low" : "device_monitor")));
        then(6, () -> {
            mc.setScreen(null);
            try {
                mc.setScreen(make.get());
            } catch (RuntimeException e) {
                problem("the window " + name + " did not open: " + e);
            }
        });
        then(8, () -> photograph(name));
        then(1, () -> mc.setScreen(null));
    }

    /** The player two blocks north of {@code at}, looking at it (the windows close beyond eight blocks). */
    private void nearTo(BlockPos at) {
        server(p -> {
            p.teleportTo(p.serverLevel(), at.getX() + 0.5, at.getY(), at.getZ() - 1.5, 0F, 20F);
        });
    }

    private void photograph(String name) {
        if (mc.screen == null) {
            problem("no window for " + name);
            return;
        }
        opened.add(name + "_" + mc.screen.getClass().getSimpleName());
        mouseAway();
        shot("menu_" + name + "_" + mc.screen.getClass().getSimpleName());
    }

    private BlockPos pos(String id) {
        for (DevOverlayScene.Target t : targets) if (t.id.equals(id)) return t.pos;
        problem("no target " + id);
        return sceneAt;
    }

    /**
     * With {@code -Pdarkmode} in the run: switches Dark Mode Everywhere to its first dark shader ("Perfect Dark"), as its inventory
     * button would (dev code only, by reflection; the mod itself never looks for it).
     */
    private void darkMode() {
        try {
            Class<?> c = Class.forName("com.buuz135.darkmodeeverywhere.ClientProxy");
            List<?> values = (List<?>) c.getField("SHADER_VALUES").get(null);
            Object dark = values.stream().filter(java.util.Objects::nonNull).findFirst().orElse(null);
            c.getField("SELECTED_SHADER_VALUE").set(null, dark);
            LOGGER.info("[smoketest] M84 Dark Mode Everywhere: shader {} of {}", values.indexOf(dark), values.size());
        } catch (ReflectiveOperationException | RuntimeException e) {
            if (tag.contains("dark")) problem("Dark Mode Everywhere could not be switched on: " + e);
        }
    }

    // ------------------------------------------------------------------ helpers

    int problems() {
        return problems;
    }

    private void problem(String what) {
        problems++;
        LOGGER.error("[smoketest] M84 FAIL: {}", what);
    }

    private void mouseAway() {
        org.lwjgl.glfw.GLFW.glfwSetCursorPos(mc.getWindow().getWindow(), 0, 0);
        try {
            for (String f : new String[]{"xpos", "ypos"}) {
                java.lang.reflect.Field fld = net.minecraft.client.MouseHandler.class.getDeclaredField(f);
                fld.setAccessible(true);
                fld.setDouble(mc.mouseHandler, 0);
            }
        } catch (ReflectiveOperationException e) {
            // the obfuscated runtime (prod Fabric) has other names: the cursor stays where GLFW put it
        }
    }

    private void then(int delay, Runnable action) {
        steps.add(new Step(delay, action));
    }

    /** Puts steps at the front of the queue (in their order), to run before what is queued already. */
    private void stepsFront(List<Step> list) {
        for (int i = list.size() - 1; i >= 0; i--) steps.addFirst(list.get(i));
    }

    boolean tick() {
        if (mc.player != null && !steps.isEmpty()) {
            mc.player.getAbilities().flying = true;
            mc.player.setDeltaMovement(Vec3.ZERO);
        }
        if (mc.screen instanceof net.minecraft.client.gui.screens.PauseScreen) mc.setScreen(null);
        mc.getToasts().clear();
        if (steps.isEmpty()) return true;
        Step st = steps.peek();
        if (wait < st.delay()) {
            wait++;
            return false;
        }
        steps.poll();
        wait = 0;
        st.action().run();
        if (steps.isEmpty()) LOGGER.info("[smoketest] M84 done ({}), {} windows {}, {} problems", tag, opened.size(), opened, problems);
        return steps.isEmpty();
    }

    private void server(Consumer<ServerPlayer> action) {
        var server = mc.getSingleplayerServer();
        server.execute(() -> action.accept(server.getPlayerList().getPlayers().getFirst()));
    }

    /** A screenshot in the next step (the frame of this tick shows the window). */
    private void shotNext(String name) {
        stepsFront(List.of(new Step(3, () -> shot(name))));
    }

    private void shot(String name) {
        Screenshot.grab(mc.gameDirectory, "bettacraft_m84_" + tag + "_" + name + ".png", mc.getMainRenderTarget(), c -> {});
    }

    @SuppressWarnings("unused")
    private static ServerLevel level(ServerPlayer p) {
        return p.serverLevel();
    }
}
