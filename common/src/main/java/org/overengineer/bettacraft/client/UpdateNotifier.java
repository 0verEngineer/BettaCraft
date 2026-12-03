package org.overengineer.bettacraft.client;

import java.util.ArrayList;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.HoverEvent;
import net.minecraft.network.chat.MutableComponent;
import org.overengineer.bettacraft.config.ClientConfig;
import org.overengineer.bettacraft.debug.LogArea;
import org.overengineer.bettacraft.platform.Platform;
import org.overengineer.bettacraft.update.BuildInfo;
import org.overengineer.bettacraft.update.UpdateCheck;

/**
 * M73: the update check (client option {@code checkForUpdates}). Once per game start, on a background thread, asks GitHub's
 * release list for a newer release of this loader and Minecraft version ({@link UpdateCheck}) and, if there is one, writes
 * one chat message when the player is in a world (the first world join, or later if the answer comes later): the new and
 * the installed version and up to four links, [CurseForge] (the project page, {@code curseforge_url} of the build),
 * [Modrinth] (the project page, {@code modrinth_url} of the build), [Direct] (the release's jar of this loader and Minecraft
 * version, only if it has one) and [GitHub] (the release page).
 * Failures stay quiet: one DEBUG line in the debug log (area {@code update}), no message. Only the client registers it
 * ({@code ClientSetup}): a dedicated server never asks. Client thread except the check itself.
 */
public final class UpdateNotifier {
    public static final String KEY_AVAILABLE = "bettacraft.update.available";
    public static final String KEY_CURSEFORGE = "bettacraft.update.curseforge";
    public static final String KEY_MODRINTH = "bettacraft.update.modrinth";
    public static final String KEY_DIRECT = "bettacraft.update.direct";
    public static final String KEY_GITHUB = "bettacraft.update.github";
    public static final String KEY_LINK_TOOLTIP = "bettacraft.update.link.tooltip";

    private static boolean started;
    private static boolean shown;
    @Nullable
    private static volatile UpdateCheck.Outcome outcome;
    private static volatile int generation; // a reset drops the answer of a check still running
    private static String installed = "?";
    @Nullable
    private static String curseforge;
    @Nullable
    private static String modrinth;

    // test hooks (only the dev source set sets them)
    @Nullable
    private static UpdateCheck.Source testSource;
    @Nullable
    private static String testInstalled;
    @Nullable
    private static String testCurseforge;
    @Nullable
    private static String testModrinth;
    private static int messages;
    @Nullable
    private static Component lastMessage;
    private static int checks;

    private UpdateNotifier() {}

    /** End of every client tick. Waits for the client config (before it the option is not read). */
    public static void tick() {
        if (!ClientConfig.SPEC.isLoaded() || !ClientConfig.CHECK_FOR_UPDATES.get()) {
            return; // off: no request, no message
        }
        if (!started) {
            started = true;
            start();
            return;
        }
        UpdateCheck.Outcome o = outcome;
        Minecraft mc = Minecraft.getInstance();
        if (!shown && o != null && mc.player != null && mc.level != null) {
            shown = true;
            if (o.kind() == UpdateCheck.Kind.FOUND && o.update() != null) {
                show(mc, o.update());
            }
        }
    }

    private static void start() {
        BuildInfo build;
        try {
            build = BuildInfo.load();
        } catch (java.io.IOException e) {
            finish(UpdateCheck.Outcome.failed(e.getMessage()));
            return;
        }
        installed = testInstalled != null ? testInstalled : build.version();
        curseforge = testCurseforge != null ? (testCurseforge.isEmpty() ? null : testCurseforge) : build.curseforgeUrl();
        modrinth = testModrinth != null ? (testModrinth.isEmpty() ? null : testModrinth) : build.modrinthUrl();
        String version = installed;
        String combination = combination(build);
        UpdateCheck.Source source = testSource != null ? testSource : UpdateCheck.github(build.version());
        checks++;
        int gen = generation;
        Thread t = new Thread(() -> {
            UpdateCheck.Outcome o;
            try {
                o = UpdateCheck.run(source, UpdateCheck.GITHUB_RELEASES, version, combination);
            } catch (Throwable e) { // never let the check thread die loudly
                o = UpdateCheck.Outcome.failed(e.toString());
            }
            if (gen == generation) {
                finish(o);
            }
        }, "BettaCraft-UpdateCheck");
        t.setDaemon(true);
        t.start();
    }

    /** {@code <loader>-<mc>} as in the release tags: the running loader and the Minecraft version the jar is built for. */
    public static String combination(BuildInfo build) {
        return Platform.get().loader() + "-" + build.minecraft();
    }

    private static void finish(UpdateCheck.Outcome o) {
        if (LogArea.UPDATE.debug) {
            LogArea.UPDATE.debug("update check: {} {}", o.kind() == UpdateCheck.Kind.FAILED ? "failed, no message:"
                    : o.kind() == UpdateCheck.Kind.FOUND ? "newer version" : "up to date:", o.detail());
        }
        outcome = o;
    }

    private static void show(Minecraft mc, UpdateCheck.Update u) {
        Component message = message(u, installed, curseforge, modrinth);
        addToChat(mc, message);
        messages++;
        lastMessage = message;
    }

    /** Puts a message into the chat (the chat API differs per Minecraft version). */
    public static void addToChat(Minecraft mc, Component message) {
        mc.gui.hud.getChat().addClientSystemMessage(message);
    }

    /**
     * "Bettacraft 1.62.0-beta.1 is available (installed: 1.61.0-beta.1): [CurseForge] [Modrinth] [Direct] [GitHub]"; a link
     * without a URL is left out.
     */
    static Component message(UpdateCheck.Update u, String installed, @Nullable String curseforge, @Nullable String modrinth) {
        MutableComponent m = Component.translatable(KEY_AVAILABLE, u.version(), installed).withStyle(ChatFormatting.YELLOW);
        appendLink(m, KEY_CURSEFORGE, curseforge);
        appendLink(m, KEY_MODRINTH, modrinth);
        appendLink(m, KEY_DIRECT, u.jarUrl());
        appendLink(m, KEY_GITHUB, u.pageUrl());
        return m;
    }

    private static void appendLink(MutableComponent m, String key, @Nullable String url) {
        MutableComponent link = url == null ? null : link(key, url);
        if (link != null) m.append(Component.literal(" ")).append(link);
    }

    /** "[label]", aqua and underlined, opens {@code url} on click and shows it on hover (null if the URL is not usable). */
    @Nullable
    private static MutableComponent link(String key, String url) {
        java.net.URI uri;
        try {
            uri = java.net.URI.create(url); // since 1.21.5 the click event takes a URI
        } catch (IllegalArgumentException e) {
            return null;
        }
        return Component.literal("[").append(Component.translatable(key)).append("]").withStyle(s -> s
                .withColor(ChatFormatting.AQUA)
                .withUnderlined(true)
                .withClickEvent(new ClickEvent.OpenUrl(uri))
                .withHoverEvent(new HoverEvent.ShowText(Component.translatable(KEY_LINK_TOOLTIP, url))));
    }

    /** The click URLs of a message, in order (client smoke). */
    public static List<String> linkUrls(Component message) {
        List<String> out = new ArrayList<>();
        collect(message, out);
        return out;
    }

    private static void collect(Component c, List<String> out) {
        ClickEvent e = c.getStyle().getClickEvent();
        if (e instanceof ClickEvent.OpenUrl open) {
            out.add(open.uri().toString());
        }
        for (Component sibling : c.getSiblings()) {
            collect(sibling, out);
        }
    }

    // ---- test hooks (dev source set only)

    /**
     * Dev clients: checks against {@code source} instead of GitHub (null: GitHub), as if {@code installed} were the installed
     * version (null: the real one), {@code curseforge} the CurseForge page and {@code modrinth} the Modrinth page (null: the
     * build's, "": none), and allows the check and the message once more. Called before the first tick it replaces the
     * start-up check. Sets fields only (on Fabric the dev mod's entrypoint may run before Bettacraft's: nothing of the
     * platform may be used here).
     */
    public static void debugReset(@Nullable UpdateCheck.Source source, @Nullable String installed, @Nullable String curseforge,
            @Nullable String modrinth) {
        testSource = source;
        testInstalled = installed;
        testCurseforge = curseforge;
        testModrinth = modrinth;
        generation++;
        started = false;
        shown = false;
        outcome = null;
    }

    /** The outcome of the last check, null while it runs. */
    @Nullable
    public static UpdateCheck.Outcome debugOutcome() {
        return outcome;
    }

    /** True once the last check's outcome was handled in a world (message shown or not). */
    public static boolean debugSettled() {
        return shown;
    }

    public static int debugMessages() {
        return messages;
    }

    /** Checks started so far (none while the option is off). */
    public static int debugChecks() {
        return checks;
    }

    @Nullable
    public static Component debugLastMessage() {
        return lastMessage;
    }
}
