package org.overengineer.bettacraft.client;

import java.io.IOException;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Predicate;
import javax.annotation.Nullable;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.network.chat.Component;
import org.overengineer.bettacraft.config.ClientConfig;
import org.overengineer.bettacraft.update.UpdateCheck;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import static org.overengineer.bettacraft.client.DevUpdateCheck.*;

/**
 * M73 client smoke ({@code -Psmoketestm73}, NeoForge and Fabric, background window): the update check without the network.
 * {@link DevUpdateCheck#early} gave the start-up check a canned answer (a newer release of the own combination); the scene
 * checks the start-up message (one check, one message at the world join, the new and the installed version, the links
 * CurseForge, Modrinth, jar, release page in that order), takes it in English and German, then runs the check again against
 * canned answers: a newer release without a CurseForge page, without a Modrinth page, without both, without its jar (only the checksum and the modpack zip), only for
 * another loader or Minecraft version, the same and an older version, a beta for a full release install, a draft, HTTP
 * 403 / 429, no network, a broken answer: no message or the right links; with {@code checkForUpdates} off nothing is asked.
 * With {@code -PrealUpdateCheck=<version>} the start-up check asked GitHub: the newest real release of the own combination
 * with its jar and page. Screenshots {@code bettacraft_m73_<lang>_update.png}; log lines "[smoketest] M73 ...".
 */
final class DevClientSmokeM73 {
    private static final Logger LOGGER = LoggerFactory.getLogger("bettacraft/smoketest");

    private record Step(String name, Predicate<Minecraft> until, int timeout, Runnable action) {}

    private final Minecraft mc = Minecraft.getInstance();
    private final Deque<Step> steps = new ArrayDeque<>();
    private int waited, problems;
    @Nullable
    private Component startMessage;
    private boolean reloaded;

    DevClientSmokeM73() {
        String own = combination();
        String installed = installedVersion();
        LOGGER.info("[smoketest] M73 combination {} installed {} real {}", own, installed, REAL.isEmpty() ? "-" : REAL);
        until("start-up check", 20 * 30, m -> UpdateNotifier.debugSettled(), () -> {
            UpdateCheck.Outcome o = UpdateNotifier.debugOutcome();
            Component m = UpdateNotifier.debugLastMessage();
            LOGGER.info("[smoketest] M73 update check at start: {}", o == null ? "-" : o.kind() + " " + o.detail());
            LOGGER.info("[smoketest] M73 update message: {} {}", m == null ? "-" : m.getString(), m == null ? "" : UpdateNotifier.linkUrls(m));
            check(UpdateNotifier.debugChecks() == 1 && UpdateNotifier.debugMessages() == 1,
                    "one check and one chat message at the first world join (" + UpdateNotifier.debugChecks() + ", " + UpdateNotifier.debugMessages() + ")");
            if (!REAL.isEmpty()) {
                String v = o != null && o.update() != null ? o.update().version() : "?";
                check(o != null && o.kind() == UpdateCheck.Kind.FOUND, "GitHub has a release above " + REAL + " for " + own + ": " + v);
                check(m != null && UpdateNotifier.linkUrls(m).equals(List.of("https://www.curseforge.com/minecraft/mc-mods/bettacraft",
                                "https://modrinth.com/mod/bettacraft", jar(v, own), page(v, own))),
                        "the message links CurseForge, Modrinth, the real jar " + jar(v, own) + " and the release page");
            } else {
                check(m != null && m.getString().contains(START_NEWER) && m.getString().contains(START_INSTALLED), "the message names the new and the installed version");
                check(m != null && UpdateNotifier.linkUrls(m).equals(List.of(CURSEFORGE, MODRINTH, jar(START_NEWER, own), page(START_NEWER, own))),
                        "the message links CurseForge, Modrinth, the jar and the release page");
            }
            startMessage = m;
        });
        // the message in English and German (once more: the first one may have faded while the world loaded)
        for (String lang : new String[]{"en_us", "de_de"}) {
            then(1, () -> language(lang));
            until("language " + lang, 20 * 60, m -> reloaded && m.gui.overlay() == null, () -> {}); // the loading screen gone
            then(10, () -> {
                clearChat();
                if (startMessage != null) UpdateNotifier.addToChat(mc, startMessage);
            });
            then(10, () -> {
                LOGGER.info("[smoketest] M73 message ({}): {}", lang, startMessage == null ? "-" : startMessage.getString());
                shot(lang + "_update");
            });
        }
        then(1, () -> language("en_us"));
        until("language en_us", 20 * 60, m -> reloaded && m.gui.overlay() == null, () -> {});

        String newer = "99.0.0-beta.1";
        expect("a newer release of the own combination, no CurseForge page", canned(release(newer, own, true, false, true)), installed, "",
                MODRINTH, List.of(MODRINTH, jar(newer, own), page(newer, own)));
        expect("a newer release of the own combination, no Modrinth page", canned(release(newer, own, true, false, true)), installed,
                CURSEFORGE, "", List.of(CURSEFORGE, jar(newer, own), page(newer, own)));
        expect("a newer release of the own combination, neither CurseForge nor Modrinth page", canned(release(newer, own, true, false, true)),
                installed, "", "", List.of(jar(newer, own), page(newer, own)));
        expect("a release without its jar (checksum and modpack zip only): no direct link", canned(release(newer, own, true, false, false)), installed,
                CURSEFORGE, MODRINTH, List.of(CURSEFORGE, MODRINTH, page(newer, own)));
        String loader = own.substring(0, own.indexOf('-'));
        String minecraft = own.substring(own.indexOf('-') + 1);
        String otherLoader = (loader.equals("fabric") ? "neoforge-" : "fabric-") + minecraft;
        expect("a newer release only for another loader or Minecraft version", canned(release(newer, otherLoader, true, false, true),
                release(newer, loader + "-" + minecraft + "1", true, false, true), release(newer, loader + "-0.0.1", true, false, true)), installed, null, null, null);
        expect("the same version", canned(release(installed, own, true, false, true)), installed, null, null, null);
        expect("an older version", canned(release("0.0.1-beta.1", own, true, false, true), release("0.0.1", own, false, false, true)), installed, null, null, null);
        expect("a newer beta for a full release install", canned(release("99.0.0-beta.1", own, true, false, true), release("99.0.0", own, true, false, true)),
                "98.0.0", null, null, null);
        expect("a newer draft", canned(release("99.0.0", own, false, true, true)), installed, null, null, null);
        expect("rate limit (HTTP 403)", url -> new UpdateCheck.Response(403, "{\"message\":\"API rate limit exceeded\"}"), installed, null, null, null);
        expect("HTTP 429", url -> new UpdateCheck.Response(429, ""), installed, null, null, null);
        expect("no network", url -> {
            throw new IOException("devtest: no network");
        }, installed, null, null, null);
        expect("a broken answer", url -> new UpdateCheck.Response(200, "[{\"tag_name\": "), installed, null, null, null);

        // option off: no request at all, no message
        AtomicInteger asked = new AtomicInteger();
        int[] before = new int[2];
        then(1, () -> {
            before[0] = UpdateNotifier.debugChecks();
            before[1] = UpdateNotifier.debugMessages();
            ClientConfig.CHECK_FOR_UPDATES.set(false);
            UpdateNotifier.debugReset(url -> {
                asked.incrementAndGet();
                return new UpdateCheck.Response(200, "[" + release(newer, own, true, false, true) + "]");
            }, installed, null, null);
        });
        then(40, () -> {
            check(asked.get() == 0 && UpdateNotifier.debugChecks() == before[0] && UpdateNotifier.debugMessages() == before[1],
                    "with checkForUpdates off nothing is asked and nothing is shown (" + asked.get() + " requests)");
            UpdateNotifier.debugReset(canned(), installed, null, null); // the next check finds nothing
            ClientConfig.CHECK_FOR_UPDATES.set(true);
        });
        until("option on again", 20 * 10, m -> UpdateNotifier.debugSettled(), () ->
                check(UpdateNotifier.debugChecks() == before[0] + 1, "with checkForUpdates on again the check runs"));
        then(1, () -> {
            check(UpdateCheck.githubRequests() == (REAL.isEmpty() ? 0 : 1), "requests to GitHub: " + UpdateCheck.githubRequests());
            clearChat();
        });
        then(5, () -> LOGGER.info("[smoketest] M73 done ({} problems)", problems));
    }

    int problems() {
        return problems;
    }

    /**
     * Runs the check once more against {@code source} with these CurseForge and Modrinth pages (null or "": none); {@code links}
     * null: no message expected, else the message's click URLs in order.
     */
    private void expect(String what, UpdateCheck.Source source, String installed, @Nullable String curseforge, @Nullable String modrinth,
            @Nullable List<String> links) {
        int[] before = new int[1];
        then(1, () -> {
            before[0] = UpdateNotifier.debugMessages();
            UpdateNotifier.debugReset(source, installed, curseforge == null ? "" : curseforge, modrinth == null ? "" : modrinth);
        });
        until(what, 20 * 10, m -> UpdateNotifier.debugSettled(), () -> {
            UpdateCheck.Outcome o = UpdateNotifier.debugOutcome();
            int shown = UpdateNotifier.debugMessages() - before[0];
            Component m = UpdateNotifier.debugLastMessage();
            List<String> urls = shown == 1 && m != null ? UpdateNotifier.linkUrls(m) : new ArrayList<>();
            String detail = o == null ? "-" : o.kind() + " " + o.detail();
            if (links == null) check(shown == 0, "no message for " + what + " (" + detail + ")");
            else check(shown == 1 && urls.equals(links), "a message for " + what + " with the links " + urls + " (" + detail + ")");
        });
    }

    private void check(boolean ok, String what) {
        if (ok) LOGGER.info("[smoketest] M73 ok: {}", what);
        else {
            problems++;
            LOGGER.error("[smoketest] M73 PROBLEM: {}", what);
        }
    }

    private void then(int delay, Runnable action) {
        int[] left = {delay};
        steps.add(new Step("wait", m -> --left[0] <= 0, Integer.MAX_VALUE, action));
    }

    private void until(String what, int timeout, Predicate<Minecraft> until, Runnable action) {
        // a timeout is a problem; the step's action still runs (it reports what is missing)
        steps.add(new Step(what, until, timeout, action));
    }

    boolean tick() {
        Step s = steps.peek();
        if (s == null) return true;
        if (s.until().test(mc)) {
            steps.poll();
            waited = 0;
            s.action().run();
        } else if (++waited > s.timeout()) {
            steps.poll();
            check(false, "timed out waiting for " + s.name() + " (" + waited + " ticks)");
            waited = 0;
            s.action().run();
        }
        return false;
    }

    private void language(String code) {
        reloaded = false;
        if (code.equals(mc.options.languageCode)) {
            reloaded = true;
            return;
        }
        mc.options.languageCode = code;
        mc.getLanguageManager().setSelected(code);
        mc.reloadResourcePacks().thenRun(() -> reloaded = true);
    }

    private void clearChat() {
        mc.gui.hud.getChat().clearMessages(false);
    }

    private void shot(String name) {
        mc.gui.toastManager().clear();
        Screenshot.grab(mc.gameDirectory, "bettacraft_m73_" + name + ".png", mc.gameRenderer.mainRenderTarget(), 1, c -> {});
    }
}
