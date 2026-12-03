package org.overengineer.bettacraft.client;

import java.io.IOException;
import org.overengineer.bettacraft.update.BuildInfo;
import org.overengineer.bettacraft.update.UpdateCheck;
import org.slf4j.LoggerFactory;

/**
 * M73: the update check in development clients. No dev client ever asks GitHub: {@link #early} replaces the start-up
 * check's source before the first client tick (NeoForge: {@code DevClientHooks.init}; Fabric: {@code FabricClientSmoke}'s
 * entrypoint, which may run before Bettacraft's: only fields are set here, nothing of the platform is used). Every dev
 * client gets an empty release list; the M73 smoke ({@code -Psmoketestm73}) gets a newer release of its own combination.
 * {@code -PrealUpdateCheck=<lower version>} (runClient / runFabricClient only) lets the start-up check ask the real GitHub
 * API as if that version were installed (the manual check; the released jar has no such switch).
 */
public final class DevUpdateCheck {
    /** {@code -PrealUpdateCheck}: the mock installed version for the real GitHub check, empty: never the network. */
    static final String REAL = System.getProperty("bettacraft.devtest.realUpdateCheck", "").trim();
    static final String START_INSTALLED = "0.0.1-beta.1";
    static final String START_NEWER = "0.0.2-beta.1";
    static final String CURSEFORGE = "https://www.curseforge.com/minecraft/mc-mods/bettacraft-devtest";
    static final String MODRINTH = "https://modrinth.com/mod/bettacraft-devtest";
    static final String REPO = "https://github.com/0verEngineer/BettaCraft/releases/";

    private DevUpdateCheck() {}

    public static void early() {
        if (!REAL.isEmpty()) {
            LoggerFactory.getLogger("bettacraft/smoketest").info("[smoketest] M73 update check against the real GitHub API as if {} were installed", REAL);
            UpdateNotifier.debugReset(null, REAL, null, null);
        } else if (Boolean.getBoolean("bettacraft.smoketest.m73only")) {
            // built when asked (check thread): the combination needs the platform
            UpdateNotifier.debugReset(url -> canned(release(START_NEWER, combination(), true, false, true)).fetch(url), START_INSTALLED, CURSEFORGE, MODRINTH);
        } else {
            UpdateNotifier.debugReset(canned(), null, null, null); // any other dev client: an empty list, no request
        }
    }

    static String combination() {
        try {
            return UpdateNotifier.combination(BuildInfo.load());
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
    }

    static String installedVersion() {
        try {
            return BuildInfo.load().version();
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
    }

    static String tag(String version, String combination) {
        return "v" + version + "+" + combination;
    }

    /** The tag as GitHub writes it in its links: "+" percent-encoded ({@code v1.60.0-beta.1%2Bneoforge-1.21.1}). */
    static String tagInUrl(String version, String combination) {
        return tag(version, combination).replace("+", "%2B");
    }

    static String page(String version, String combination) {
        return REPO + "tag/" + tagInUrl(version, combination);
    }

    static String jar(String version, String combination) {
        return REPO + "download/" + tagInUrl(version, combination) + "/" + UpdateCheck.jarName(combination, version);
    }

    /**
     * One entry of GitHub's release list with the modpack zip, the jar's checksum and ({@code withJar}) the jar, as the
     * release workflow uploads them.
     */
    static String release(String version, String combination, boolean prerelease, boolean draft, boolean withJar) {
        String name = UpdateCheck.jarName(combination, version);
        String base = REPO + "download/" + tagInUrl(version, combination) + "/";
        String zip = "{\"name\":\"bettacraft-modpack-" + version + ".zip\",\"browser_download_url\":\"" + base + "bettacraft-modpack-" + version + ".zip\"}";
        String sha = "{\"name\":\"" + name + ".sha256\",\"browser_download_url\":\"" + jar(version, combination) + ".sha256\"}";
        String assets = zip + "," + sha + (withJar ? ",{\"name\":\"" + name + "\",\"browser_download_url\":\"" + jar(version, combination) + "\"}" : "");
        return "{\"tag_name\":\"" + tag(version, combination) + "\",\"html_url\":\"" + page(version, combination)
                + "\",\"prerelease\":" + prerelease + ",\"draft\":" + draft + ",\"assets\":[" + assets + "]}";
    }

    static UpdateCheck.Source canned(String... releases) {
        String body = "[" + String.join(",", releases) + "]";
        return url -> new UpdateCheck.Response(200, body);
    }
}
