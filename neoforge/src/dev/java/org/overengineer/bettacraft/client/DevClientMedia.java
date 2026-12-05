package org.overengineer.bettacraft.client;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Comparator;
import java.util.stream.Stream;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.TitleScreen;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.ScreenEvent;
import net.neoforged.neoforge.common.NeoForge;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * M43: the release media ({@code gradlew runClient -Psmoketestm43}, background window): copies the showcase world
 * "Bettacraft Schaukasten" (made by {@code gradlew buildShowcase}) to a fresh "Bettacraft Medien" (the showcase itself stays
 * untouched), opens it and runs {@link DevClientSmokeReadme} in its media mode: the README room built beside the showcase,
 * the extra tanks and the fixed camera scenes of the showcase rows, at a fixed time of day and clear weather. With
 * {@code -Pshaders} the stills are taken with the shader pack (suffix {@code _shaders}). Then the client quits.
 */
final class DevClientMedia {
    private static final Logger LOGGER = LoggerFactory.getLogger("bettacraft/smoketest");
    /** M58: {@code -PmediaSource} / {@code -PmediaWorld} pick other worlds (a showcase built under another name, a copy that is not the user's). */
    static final String SOURCE = System.getProperty("bettacraft.media.source", "Bettacraft Schaukasten"),
            COPY = System.getProperty("bettacraft.media.world", "Bettacraft Medien");
    private static boolean opened;
    private static int ticks;
    private static DevClientSmokeReadme scene;
    private static boolean done;

    private DevClientMedia() {}

    static void register() {
        NeoForge.EVENT_BUS.addListener((ScreenEvent.Opening e) -> {
            if (opened || !(e.getNewScreen() instanceof TitleScreen)) return;
            opened = true;
            Minecraft mc = Minecraft.getInstance();
            Path saves = mc.gameDirectory.toPath().resolve("saves");
            if (!Files.isDirectory(saves.resolve(SOURCE))) {
                LOGGER.error("[smoketest] media: showcase world missing: run gradlew buildShowcase first");
                mc.stop();
                return;
            }
            // M76: the build checks both names (gradle/dev-runs.gradle); here again, since this deletes a folder: a plain folder
            // directly in saves, never the source and never the showcase
            Path copy = saves.resolve(COPY).normalize();
            if (COPY.isBlank() || COPY.contains("/") || COPY.contains("\\") || COPY.contains("..") || !saves.normalize().equals(copy.getParent())
                    || COPY.equals(SOURCE) || COPY.equals("Bettacraft Schaukasten")) {
                LOGGER.error("[smoketest] media: refusing to replace the world '{}' (not a plain copy name of its own)", COPY);
                mc.stop();
                return;
            }
            try {
                delete(copy);
                copy(saves.resolve(SOURCE), copy);
                // M76: marks the folder as the media run's own copy (the next run may replace it, gradle/dev-runs.gradle)
                Files.writeString(copy.resolve("bettacraft_media_copy.txt"), "copied from " + SOURCE + " by the media run\n");
            } catch (IOException ex) {
                LOGGER.error("[smoketest] media: copying the showcase world failed", ex);
                mc.stop();
                return;
            }
            LOGGER.info("[smoketest] media: opening {}", COPY);
            mc.createWorldOpenFlows().openWorld(COPY, () -> mc.gui.setScreen(new TitleScreen()));
        });
        // a world made by a dedicated server: the client offers a backup before opening it; just load it
        NeoForge.EVENT_BUS.addListener((ScreenEvent.Init.Post e) -> {
            if (!opened || scene != null || !(e.getScreen() instanceof net.minecraft.client.gui.screens.BackupConfirmScreen
                    || e.getScreen() instanceof net.minecraft.client.gui.screens.ConfirmScreen)) return;
            String skip = net.minecraft.network.chat.Component.translatable("selectWorld.backupJoinSkipButton").getString();
            net.minecraft.client.gui.components.Button pick = null;
            for (var w : e.getListenersList()) {
                if (!(w instanceof net.minecraft.client.gui.components.Button b) || !b.isActive()) continue;
                if (pick == null || b.getMessage().getString().equals(skip)) pick = b;
            }
            if (pick != null) {
                var b = pick;
                Minecraft.getInstance().execute(() -> b.onPress(new net.minecraft.client.input.MouseButtonInfo(com.mojang.blaze3d.platform.InputConstants.MOUSE_BUTTON_LEFT, 0)));
            }
        });
        NeoForge.EVENT_BUS.addListener((ClientTickEvent.Post e) -> {
            Minecraft mc = Minecraft.getInstance();
            if (done || mc.player == null || mc.getSingleplayerServer() == null) return;
            mc.options.pauseOnLostFocus = false;
            if (mc.gui.screen() instanceof net.minecraft.client.gui.screens.PauseScreen) mc.gui.setScreen(null);
            ticks++;
            if (ticks > 20) mc.player.getAbilities().flying = true;
            try {
                if (ticks == 100) scene = new DevClientSmokeReadme(true);
                if (scene != null && scene.tick()) {
                    done = true;
                    LOGGER.info("[smoketest] media finished");
                    mc.stop();
                }
            } catch (RuntimeException ex) {
                LOGGER.error("[smoketest] media FAILED", ex);
                done = true;
                mc.stop();
            }
        });
    }

    private static void copy(Path from, Path to) throws IOException {
        try (Stream<Path> files = Files.walk(from)) {
            for (Path f : (Iterable<Path>) files::iterator) {
                if (f.getFileName().toString().equals("session.lock")) continue;
                Path t = to.resolve(from.relativize(f).toString());
                if (Files.isDirectory(f)) Files.createDirectories(t);
                else Files.copy(f, t);
            }
        }
    }

    private static void delete(Path dir) throws IOException {
        if (!Files.exists(dir)) return;
        try (Stream<Path> files = Files.walk(dir)) {
            for (Path f : files.sorted(Comparator.reverseOrder()).toList()) Files.delete(f);
        }
    }
}
