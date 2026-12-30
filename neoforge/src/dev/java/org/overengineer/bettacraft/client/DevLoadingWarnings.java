package org.overengineer.bettacraft.client;

import java.lang.reflect.Field;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * M84.2 (dev, NeoForge): background and smoke clients (bettacraft.background) get past NeoForge's loading warning screen by
 * themselves. A foreign mod can raise warnings there (REI 21.x+ uses {@code @OnlyIn}, which NeoForge 21.11+ no longer strips; the
 * screen waited for "Proceed to main menu" and a smoke client sat there until its timeout). Warnings only: they are logged and the
 * screen goes on as its button does. With loading errors, or when the screen is still open after 15 s, the client logs
 * {@code [smoketest] FAILED: stuck on the loading warning screen} and quits (the test matrix stops the step at once).
 */
final class DevLoadingWarnings {
    private static final Logger LOGGER = LoggerFactory.getLogger("bettacraft/smoketest");

    private DevLoadingWarnings() {}

    static void register() {
        org.overengineer.bettacraft.platform.client.ClientEvents.SCREEN_OPENING.add(DevLoadingWarnings::opening);
    }

    private static void opening(Screen screen) {
        if (!(screen instanceof net.neoforged.neoforge.client.gui.LoadingErrorScreen)) return;
        Minecraft mc = Minecraft.getInstance();
        List<?> errors = list(screen, "modLoadErrors"), warnings = list(screen, "modLoadWarnings");
        if (errors == null || warnings == null) {
            fail(mc, "the loading warning screen could not be read");
            return;
        }
        if (!errors.isEmpty()) {
            fail(mc, "stuck on the loading error screen: " + errors.size() + " error(s)");
            return;
        }
        LOGGER.warn("[smoketest] loading warning screen: {} warning(s) of foreign mods, going on to the main menu (dev only)", warnings.size());
        mc.execute(() -> {
            try {
                Field f = net.neoforged.neoforge.client.gui.LoadingErrorScreen.class.getDeclaredField("nextScreenTask");
                f.setAccessible(true);
                ((Runnable) f.get(screen)).run();
            } catch (ReflectiveOperationException | RuntimeException e) {
                fail(mc, "the loading warning screen could not be passed: " + e);
            }
        });
        // a watchdog: the screen must be gone after 15 s
        Thread t = new Thread(() -> {
            try {
                Thread.sleep(15_000);
            } catch (InterruptedException e) {
                return;
            }
            mc.execute(() -> {
                if (mc.gui.screen() instanceof net.neoforged.neoforge.client.gui.LoadingErrorScreen) fail(mc, "stuck on the loading warning screen");
            });
        }, "bettacraft-loading-warnings-watchdog");
        t.setDaemon(true);
        t.start();
    }

    private static List<?> list(Screen screen, String name) {
        try {
            Field f = net.neoforged.neoforge.client.gui.LoadingErrorScreen.class.getDeclaredField(name);
            f.setAccessible(true);
            return (List<?>) f.get(screen);
        } catch (ReflectiveOperationException | RuntimeException e) {
            return null;
        }
    }

    private static void fail(Minecraft mc, String why) {
        LOGGER.error("[smoketest] FAILED: {}", why);
        mc.execute(mc::stop);
    }
}
