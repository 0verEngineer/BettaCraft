package org.overengineer.bettacraft.update;

import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;

import static org.junit.jupiter.api.Assertions.*;

/** M73: version order, tag filter, beta rule, jar link, paging and failures of the update check, without network. */
class UpdateCheckTest {
    private static final String NEO = "neoforge-1.21.1";

    private static SemVer v(String s) {
        SemVer v = SemVer.parse(s);
        assertNotNull(v, s);
        return v;
    }

    private static void assertNewer(String higher, String lower) {
        assertTrue(v(higher).compareTo(v(lower)) > 0, higher + " > " + lower);
        assertTrue(v(lower).compareTo(v(higher)) < 0, lower + " < " + higher);
    }

    @Test
    void semverOrder() {
        assertNewer("0.2.12-beta.1", "0.2.11-beta.1");
        assertNewer("0.2.10", "0.2.9");
        assertNewer("0.3.0", "0.3.0-beta.2");
        assertNewer("0.2.11-beta.2", "0.2.11-beta.1");
        assertNewer("0.2.11-beta.10", "0.2.11-beta.9"); // numerically, not as text
        assertNewer("0.2.11-beta.1", "0.2.11-alpha.3");
        assertNewer("0.2.11-rc.1", "0.2.11-beta.5");
        assertNewer("0.2.11-beta.1.1", "0.2.11-beta.1");
        assertNewer("0.2.11-beta", "0.2.11-1"); // numeric identifiers sort below text
        assertNewer("1.0.0", "0.99.99");
        assertNewer("0.2.12-beta.1", "0.2.11");
        assertEquals(0, v("0.2.11-beta.1").compareTo(v("0.2.11-beta.1+build.5")));
        assertEquals(0, v("1.2").compareTo(v("1.2.0")));
        assertTrue(v("0.2.11-beta.1").isPreRelease());
        assertFalse(v("0.2.11").isPreRelease());
    }

    @Test
    void malformedVersionsAreNull() {
        for (String s : new String[]{"", "v0.2.11", "0.2.x", "0.2.11-", "0.2.11-beta..1", "${mod_version}", "1.2.3.4.5", "beta"}) {
            assertNull(SemVer.parse(s), s);
        }
        assertNull(SemVer.parse(null));
    }

    @Test
    void tagsOfOtherCombinationsAndMalformedTagsAreIgnored() {
        assertEquals(v("0.2.11-beta.1"), UpdateCheck.versionOf("v0.2.11-beta.1+neoforge-1.21.1", NEO));
        assertNull(UpdateCheck.versionOf("v0.2.11-beta.1+fabric-1.21.1", NEO));
        assertNull(UpdateCheck.versionOf("v0.2.11-beta.1+neoforge-1.21.11", NEO)); // not a prefix match
        assertNull(UpdateCheck.versionOf("v0.2.11-beta.1+forge-1.20.1", NEO));
        assertNull(UpdateCheck.versionOf("0.2.11-beta.1+neoforge-1.21.1", NEO)); // no "v"
        assertNull(UpdateCheck.versionOf("v+neoforge-1.21.1", NEO));
        assertNull(UpdateCheck.versionOf("vbanana+neoforge-1.21.1", NEO));
        assertNull(UpdateCheck.versionOf("v0.2.11+x+neoforge-1.21.1", NEO));
        assertNull(UpdateCheck.versionOf("v0.2.11-beta.1", NEO));
        assertEquals(v("0.2.11"), UpdateCheck.versionOf("v0.2.11+forge-1.20.1", "forge-1.20.1"));
    }

    private static UpdateCheck.Release rel(String version, String combination, boolean prerelease) {
        String tag = "v" + version + "+" + combination;
        String name = UpdateCheck.jarName(combination, version);
        return new UpdateCheck.Release(tag, "https://github.com/o/r/releases/tag/" + tag, prerelease, false, List.of(
                new UpdateCheck.Asset(name, "https://github.com/o/r/releases/download/" + tag + "/" + name),
                new UpdateCheck.Asset(name + ".sha256", "https://github.com/o/r/releases/download/" + tag + "/" + name + ".sha256")));
    }

    private static String newest(List<UpdateCheck.Release> releases, String installed) {
        UpdateCheck.Update u = UpdateCheck.newest(releases, v(installed), NEO);
        return u == null ? null : u.version();
    }

    @Test
    void betaRule() {
        List<UpdateCheck.Release> r = List.of(rel("0.2.12-beta.1", NEO, true), rel("0.2.11", NEO, false));
        assertEquals("0.2.12-beta.1", newest(r, "0.2.11-beta.1"), "a beta install gets newer betas");
        assertEquals("0.2.11", newest(List.of(rel("0.2.11", NEO, false)), "0.2.11-beta.1"), "and full releases");
        assertNull(newest(r, "0.2.11"), "a full release install gets no betas");
        assertEquals("0.2.13", newest(List.of(rel("0.2.12-beta.1", NEO, true), rel("0.2.13", NEO, false)), "0.2.11"));
        // a release GitHub marks as pre-release counts as a beta even without a suffix
        assertNull(newest(List.of(rel("0.2.12", NEO, true)), "0.2.11"));
        assertEquals("0.2.12", newest(List.of(rel("0.2.12", NEO, true)), "0.2.11-beta.1"));
    }

    @Test
    void newerBetaWinsOverOlderFullReleaseForABetaInstall() {
        List<UpdateCheck.Release> r = List.of(rel("0.2.12", NEO, false), rel("0.2.13-beta.1", NEO, true));
        assertEquals("0.2.13-beta.1", newest(r, "0.2.12-beta.3"));
        assertEquals("0.2.12", newest(r, "0.2.11"), "a full release install skips the beta");
    }

    @Test
    void sameOrOlderVersionIsNoUpdate() {
        List<UpdateCheck.Release> r = List.of(rel("0.2.11-beta.1", NEO, true), rel("0.2.10-beta.1", NEO, true));
        assertNull(newest(r, "0.2.11-beta.1"));
        assertNull(newest(r, "0.2.12-beta.1"));
    }

    @Test
    void highestVersionWinsWhateverTheOrder() {
        List<UpdateCheck.Release> r = new ArrayList<>(List.of(rel("0.2.12-beta.1", NEO, true), rel("0.2.14-beta.1", NEO, true),
                rel("0.2.13-beta.1", NEO, true), rel("0.2.10-beta.1", NEO, true)));
        for (int i = 0; i < r.size(); i++) {
            java.util.Collections.rotate(r, 1);
            assertEquals("0.2.14-beta.1", newest(r, "0.2.11-beta.1"), "order " + r);
        }
    }

    @Test
    void onlyTheOwnCombinationCounts() {
        List<UpdateCheck.Release> r = List.of(rel("0.2.13-beta.1", "fabric-1.21.1", true), rel("0.2.13-beta.1", "neoforge-1.21.11", true),
                rel("0.2.12-beta.1", NEO, true));
        assertEquals("0.2.12-beta.1", newest(r, "0.2.11-beta.1"));
        assertNull(newest(List.of(rel("0.2.13-beta.1", "fabric-1.21.1", true)), "0.2.11-beta.1"),
                "a newer version only for another loader is no update");
    }

    @Test
    void draftsAndMalformedTagsAreIgnored() {
        UpdateCheck.Release draft = new UpdateCheck.Release("v0.3.0+" + NEO, "https://x/draft", false, true);
        UpdateCheck.Release bad = new UpdateCheck.Release("v0.3.0.banana+" + NEO, "https://x/bad", false, false);
        UpdateCheck.Release http = new UpdateCheck.Release("v0.3.0+" + NEO, "http://x/plain", false, false);
        assertEquals("0.2.12-beta.1", newest(List.of(draft, bad, http, rel("0.2.12-beta.1", NEO, true)), "0.2.11-beta.1"));
    }

    @Test
    void jarLinkIsOnlyTheOwnJar() {
        UpdateCheck.Update u = UpdateCheck.newest(List.of(rel("0.2.12-beta.1", NEO, true)), v("0.2.11-beta.1"), NEO);
        assertNotNull(u);
        assertTrue(u.jarUrl().endsWith("/bettacraft-neoforge-1.21.1-0.2.12-beta.1.jar"), u.jarUrl());
        assertTrue(u.pageUrl().endsWith("/tag/v0.2.12-beta.1+neoforge-1.21.1"), u.pageUrl());
        // a release with only other jars (wrong loader or version) and the checksum: no direct link
        String tag = "v0.2.12-beta.1+" + NEO;
        UpdateCheck.Release wrong = new UpdateCheck.Release(tag, "https://github.com/o/r/releases/tag/" + tag, true, false, List.of(
                new UpdateCheck.Asset("bettacraft-fabric-1.21.1-0.2.12-beta.1.jar", "https://x/a.jar"),
                new UpdateCheck.Asset("bettacraft-neoforge-1.21.1-0.2.11-beta.1.jar", "https://x/b.jar"),
                new UpdateCheck.Asset("bettacraft-neoforge-1.21.1-0.2.12-beta.1.jar.sha256", "https://x/c")));
        UpdateCheck.Update w = UpdateCheck.newest(List.of(wrong), v("0.2.11-beta.1"), NEO);
        assertNotNull(w);
        assertNull(w.jarUrl());
    }

    private static String json(String version, String combination, boolean prerelease, boolean draft) {
        String tag = "v" + version + "+" + combination;
        String jar = UpdateCheck.jarName(combination, version);
        return "{\"tag_name\":\"" + tag + "\",\"html_url\":\"https://github.com/o/r/releases/tag/" + tag
                + "\",\"prerelease\":" + prerelease + ",\"draft\":" + draft + ",\"body\":\"text\",\"assets\":[{\"name\":\"" + jar
                + "\",\"browser_download_url\":\"https://github.com/o/r/releases/download/" + tag + "/" + jar + "\"}]}";
    }

    @Test
    void runParsesGitHubsJson() {
        String body = "[" + json("0.2.13-beta.1", NEO, true, true) + "," + json("0.2.12-beta.1", NEO, true, false) + ","
                + json("0.2.14-beta.1", "fabric-1.21.1", true, false) + ",{\"tag_name\":null},42]";
        UpdateCheck.Outcome o = UpdateCheck.run(url -> new UpdateCheck.Response(200, body), "https://api", "0.2.11-beta.1", NEO);
        assertEquals(UpdateCheck.Kind.FOUND, o.kind(), o.detail());
        assertEquals("0.2.12-beta.1", o.update().version());
        assertEquals("https://github.com/o/r/releases/download/v0.2.12-beta.1+neoforge-1.21.1/bettacraft-neoforge-1.21.1-0.2.12-beta.1.jar",
                o.update().jarUrl());
        assertEquals(UpdateCheck.Kind.NONE, UpdateCheck.run(url -> new UpdateCheck.Response(200, body), "https://api", "0.2.12-beta.1", NEO).kind());
    }

    @Test
    void failuresAreOutcomesNotExceptions() {
        String installed = "0.2.11-beta.1";
        assertFails(url -> new UpdateCheck.Response(403, "{\"message\":\"API rate limit exceeded\"}"), installed, "403");
        assertFails(url -> new UpdateCheck.Response(429, ""), installed, "429");
        assertFails(url -> new UpdateCheck.Response(500, ""), installed, "500");
        assertFails(url -> new UpdateCheck.Response(200, "{\"not\":\"an array\"}"), installed, "bad response");
        assertFails(url -> new UpdateCheck.Response(200, "[{broken"), installed, "bad response");
        assertFails(url -> new UpdateCheck.Response(200, ""), installed, "bad response");
        assertFails(url -> {
            throw new IOException("no network");
        }, installed, "no network");
        assertFails(url -> {
            throw new IllegalStateException("boom");
        }, installed, "boom");
        assertFails(url -> new UpdateCheck.Response(200, "[]"), "${mod_version}", "not a version");
    }

    private static void assertFails(UpdateCheck.Source source, String installed, String reason) {
        UpdateCheck.Outcome o = UpdateCheck.run(source, "https://api", installed, NEO);
        assertEquals(UpdateCheck.Kind.FAILED, o.kind(), o.detail());
        assertNull(o.update());
        assertTrue(o.detail().contains(reason), o.detail());
    }

    @Test
    void followsPagesUpToTheCap() {
        List<String> asked = new ArrayList<>();
        UpdateCheck.Source pages = url -> {
            asked.add(url);
            int n = Integer.parseInt(url.substring(url.lastIndexOf('=') + 1));
            // the highest version is on page 2 (an older release created later, e.g. a re-run)
            String body = n == 2 ? "[" + json("0.2.15-beta.1", NEO, true, false) + "]" : "[" + json("0.2.12-beta.1", NEO, true, false) + "]";
            return new UpdateCheck.Response(200, body, "https://api/releases?page=" + (n + 1));
        };
        UpdateCheck.Outcome o = UpdateCheck.run(pages, "https://api/releases?page=1", "0.2.11-beta.1", NEO);
        assertEquals("0.2.15-beta.1", o.update().version());
        assertEquals(UpdateCheck.MAX_PAGES, asked.size(), "stops after " + UpdateCheck.MAX_PAGES + " pages: " + asked);
    }

    /** M76 (N11): links of the answer only on GitHub's hosts; a too large answer is refused. */
    @Test
    void linksStayOnGitHub() throws Exception {
        String tag = "v0.2.12-beta.1+" + NEO, name = UpdateCheck.jarName(NEO, "0.2.12-beta.1");
        for (String page : List.of("https://evil.example/o/r/releases/tag/" + tag, "https://github.com.evil.example/x",
                "https://user@github.com/o/r", "https://github.com:8443/o/r", "http://github.com/o/r", "not a url")) {
            assertNull(newest(List.of(new UpdateCheck.Release(tag, page, true, false)), "0.2.11-beta.1"), page);
        }
        UpdateCheck.Release foreignJar = new UpdateCheck.Release(tag, "https://github.com/o/r/releases/tag/" + tag, true, false,
                List.of(new UpdateCheck.Asset(name, "https://evil.example/" + name)));
        UpdateCheck.Update u = UpdateCheck.newest(List.of(foreignJar), v("0.2.11-beta.1"), NEO);
        assertNotNull(u);
        assertNull(u.jarUrl(), "a jar link off GitHub is not shown");
        assertTrue(UpdateCheck.onHost("https://GitHub.com/o/r", "github.com"));
        assertNull(UpdateCheck.nextPage("<https://evil.example/releases?page=2>; rel=\"next\""));
        assertEquals("abc", UpdateCheck.readLimited(new java.io.ByteArrayInputStream("abc".getBytes()), 3));
        org.junit.jupiter.api.Assertions.assertThrows(java.io.IOException.class,
                () -> UpdateCheck.readLimited(new java.io.ByteArrayInputStream("abcd".getBytes()), 3));
    }

    @Test
    void nextPageFromLinkHeader() {
        assertEquals("https://api.github.com/repositories/1/releases?per_page=100&page=2", UpdateCheck.nextPage(
                "<https://api.github.com/repositories/1/releases?per_page=100&page=2>; rel=\"next\", "
                        + "<https://api.github.com/repositories/1/releases?per_page=100&page=5>; rel=\"last\""));
        assertNull(UpdateCheck.nextPage("<https://api.github.com/x?page=1>; rel=\"prev\""));
        assertNull(UpdateCheck.nextPage(null));
        assertNull(UpdateCheck.nextPage("<http://plain/x>; rel=\"next\""));
    }

    @Test
    void buildInfo() throws IOException {
        BuildInfo b = BuildInfo.parse("{\"version\":\"0.2.12-beta.1\",\"minecraft\":\"1.21.1\",\"curseforge\":\"\",\"modrinth\":\"\"}");
        assertEquals("0.2.12-beta.1", b.version());
        assertEquals("1.21.1", b.minecraft());
        assertNull(b.curseforgeUrl(), "no CurseForge link while the property is empty");
        assertNull(b.modrinthUrl(), "no Modrinth link while the property is empty");
        assertNull(BuildInfo.parse("{\"version\":\"1\"}").modrinthUrl(), "no Modrinth link in a build.json without the key");
        assertNull(BuildInfo.parse("{\"modrinth\":\"http://modrinth.com/mod/x\"}").modrinthUrl(), "only https links");
        assertEquals("https://www.curseforge.com/minecraft/mc-mods/x",
                BuildInfo.parse("{\"curseforge\":\"https://www.curseforge.com/minecraft/mc-mods/x\"}").curseforgeUrl());
        BuildInfo both = BuildInfo.parse("{\"curseforge\":\"https://www.curseforge.com/minecraft/mc-mods/x\",\"modrinth\":\" https://modrinth.com/mod/x \"}");
        assertEquals("https://modrinth.com/mod/x", both.modrinthUrl());
        assertEquals("https://www.curseforge.com/minecraft/mc-mods/x", both.curseforgeUrl());
        // the source file has the placeholders Gradle fills in
        String src = Files.readString(Path.of("src/main/resources/assets/bettacraft/build.json"), StandardCharsets.UTF_8);
        assertTrue(src.contains("${mod_version}") && src.contains("${minecraft_version}") && src.contains("${curseforge_url}")
                && src.contains("${modrinth_url}"), src);
    }

    @Test
    void updatePackageHasNoMinecraftImports() throws IOException {
        Pattern mc = Pattern.compile("^import (net\\.minecraft|com\\.mojang|net\\.neoforged|net\\.fabricmc|net\\.minecraftforge)", Pattern.MULTILINE);
        try (var files = Files.list(Path.of("src/main/java/org/overengineer/bettacraft/update"))) {
            for (Path f : files.toList()) {
                assertFalse(mc.matcher(Files.readString(f, StandardCharsets.UTF_8)).find(), f + " imports Minecraft or loader classes");
            }
        }
    }

    @Test
    void bettacraftReleasesAsGitHubListsThem() {
        // the real form: "+" as %2B in the links, the jar beside its checksum and the modpack zip of the same version
        String fabric = "fabric-26.1.2";
        String tag = "v1.62.0-beta.1+" + fabric;
        String enc = tag.replace("+", "%2B");
        String base = "https://github.com/0verEngineer/BettaCraft/releases/download/" + enc + "/";
        String body = "[{\"tag_name\":\"" + tag + "\",\"html_url\":\"https://github.com/0verEngineer/BettaCraft/releases/tag/" + enc
                + "\",\"prerelease\":true,\"draft\":false,\"assets\":["
                + "{\"name\":\"bettacraft-modpack-1.62.0-beta.1.zip\",\"browser_download_url\":\"" + base + "bettacraft-modpack-1.62.0-beta.1.zip\"},"
                + "{\"name\":\"bettacraft-fabric-26.1.2-1.62.0-beta.1.jar.sha256\",\"browser_download_url\":\"" + base + "bettacraft-fabric-26.1.2-1.62.0-beta.1.jar.sha256\"},"
                + "{\"name\":\"bettacraft-fabric-26.1.2-1.62.0-beta.1.jar\",\"browser_download_url\":\"" + base + "bettacraft-fabric-26.1.2-1.62.0-beta.1.jar\"}]}]";
        UpdateCheck.Outcome o = UpdateCheck.run(url -> new UpdateCheck.Response(200, body), "https://api", "1.61.0-beta.1", fabric);
        assertEquals(UpdateCheck.Kind.FOUND, o.kind(), o.detail());
        assertEquals("1.62.0-beta.1", o.update().version());
        assertEquals(base + "bettacraft-fabric-26.1.2-1.62.0-beta.1.jar", o.update().jarUrl());
        assertEquals("https://github.com/0verEngineer/BettaCraft/releases/tag/" + enc, o.update().pageUrl());
        // a release with only the modpack zip and the checksum: no direct link (never the zip)
        String noJar = body.replace("bettacraft-fabric-26.1.2-1.62.0-beta.1.jar\",\"browser", "other.jar\",\"browser");
        UpdateCheck.Outcome z = UpdateCheck.run(url -> new UpdateCheck.Response(200, noJar), "https://api", "1.61.0-beta.1", fabric);
        assertEquals(UpdateCheck.Kind.FOUND, z.kind(), z.detail());
        assertNull(z.update().jarUrl(), z.detail());
        // the other branches' combinations do not match each other
        assertNull(UpdateCheck.versionOf("v1.62.0-beta.1+neoforge-26.1.2", fabric));
        assertNull(UpdateCheck.versionOf("v1.62.0-beta.1+fabric-26.1", fabric));
        assertNull(UpdateCheck.versionOf("v1.62.0-beta.1+fabric-26.2", fabric));
        assertEquals("bettacraft-neoforge-1.21.1-1.62.0-beta.1.jar", UpdateCheck.jarName(NEO, "1.62.0-beta.1"));
        assertTrue(UpdateCheck.GITHUB_RELEASES.startsWith("https://api.github.com/repos/0verEngineer/BettaCraft/releases?"));
    }

    @Test
    void sharedReleaseOfEveryCombination() {
        // M78: one release v<version> with every combination's jar; it counts only once the own jar is attached
        String tag = "v1.66.0";
        String page = "https://github.com/0verEngineer/BettaCraft/releases/tag/" + tag;
        String base = "https://github.com/0verEngineer/BettaCraft/releases/download/" + tag + "/";
        String fabric = "fabric-26.1.2";
        UpdateCheck.Release shared = new UpdateCheck.Release(tag, page, false, false, List.of(
                new UpdateCheck.Asset("bettacraft-modpack-1.66.0.zip", base + "bettacraft-modpack-1.66.0.zip"),
                new UpdateCheck.Asset(UpdateCheck.jarName(NEO, "1.66.0"), base + UpdateCheck.jarName(NEO, "1.66.0")),
                new UpdateCheck.Asset(UpdateCheck.jarName(NEO, "1.66.0") + ".sha256", base + UpdateCheck.jarName(NEO, "1.66.0") + ".sha256"),
                new UpdateCheck.Asset(UpdateCheck.jarName("neoforge-1.21.11", "1.66.0"), base + UpdateCheck.jarName("neoforge-1.21.11", "1.66.0"))));
        UpdateCheck.Update u = UpdateCheck.newest(List.of(shared, rel("1.65.0", NEO, false)), v("1.64.0"), NEO);
        assertEquals("1.66.0", u.version());
        assertEquals(page, u.pageUrl());
        assertEquals(base + UpdateCheck.jarName(NEO, "1.66.0"), u.jarUrl());
        assertEquals("1.65.0", newest(List.of(rel("1.65.0", NEO, false)), "1.64.0"), "the old per-combination releases still count");
        // no jar of the combination (not attached yet, or a gap): the release does not count for it
        assertNull(UpdateCheck.newest(List.of(shared), v("1.65.0"), fabric));
        assertNull(UpdateCheck.newest(List.of(shared), v("1.66.0"), NEO), "same version");
        // the beta rule as before (the suffix or GitHub's pre-release flag)
        UpdateCheck.Release beta = new UpdateCheck.Release("v1.67.0-beta.1", page, true, false, List.of(
                new UpdateCheck.Asset(UpdateCheck.jarName(NEO, "1.67.0-beta.1"), base + UpdateCheck.jarName(NEO, "1.67.0-beta.1"))));
        assertNull(newest(List.of(beta), "1.66.0"));
        assertEquals("1.67.0-beta.1", newest(List.of(beta), "1.66.0-beta.1"));
        assertEquals(v("1.66.0"), UpdateCheck.sharedVersionOf("v1.66.0"));
        assertNull(UpdateCheck.sharedVersionOf("v1.66.0+neoforge-1.21.1"));
        assertNull(UpdateCheck.sharedVersionOf("1.66.0"));
        assertNull(UpdateCheck.sharedVersionOf("v"));
        assertNull(UpdateCheck.sharedVersionOf("vbanana"));
    }

    @Test
    void curseforgePageIsSetForTheBuild() throws IOException {
        // the [CurseForge] link comes from gradle.properties (curseforge_url, baked into build.json)
        String props = Files.readString(Path.of("../gradle.properties"), StandardCharsets.UTF_8);
        assertTrue(props.lines().anyMatch(l -> l.trim().equals("curseforge_url=https://www.curseforge.com/minecraft/mc-mods/bettacraft")),"curseforge_url in gradle.properties");
    }

    @Test
    void modrinthPageIsSetForTheBuild() throws IOException {
        // the [Modrinth] link comes from gradle.properties (modrinth_url, baked into build.json); both loader builds expand it
        String props = Files.readString(Path.of("../gradle.properties"), StandardCharsets.UTF_8);
        assertTrue(props.lines().anyMatch(l -> l.trim().equals("modrinth_url=https://modrinth.com/mod/bettacraft")), "modrinth_url in gradle.properties");
        for (String loader : new String[]{"neoforge", "fabric"}) {
            String gradle = Files.readString(Path.of("../" + loader + "/build.gradle"), StandardCharsets.UTF_8);
            assertTrue(gradle.contains("modrinth_url     : project.findProperty('modrinth_url')"), loader + "/build.gradle expands modrinth_url");
        }
    }
}
