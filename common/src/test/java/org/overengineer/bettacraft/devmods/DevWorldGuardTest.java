package org.overengineer.bettacraft.devmods;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.junit.jupiter.api.Test;

/**
 * M76 (H5): no dev task can delete a world of the user. {@code buildShowcase -PshowcaseWorld=} (empty) used to resolve to
 * {@code run/saves} itself and delete every world. Every world name that comes from a property goes through
 * {@code devWorlds.dir} of {@code gradle/dev-runs.gradle} (plain folder name directly in the saves folder; the rules themselves are
 * checked by the Gradle task {@code checkDevRunGuards} against a table of names), every {@code deleteDir()} of the build scripts
 * deletes one of the folders the build owns (logs, fixed test worlds) or goes through {@code deleteWorlds}, and the reference
 * scripts check the name before their {@code rm -rf}. A new {@code deleteDir()} fails here until it is added to the list below
 * after a look at what it deletes.
 */
class DevWorldGuardTest {
    private static Path root() {
        return Path.of(System.getProperty("bettacraft.rootDir", ".."));
    }

    private static String read(String rel) throws IOException {
        return Files.readString(root().resolve(rel), StandardCharsets.UTF_8);
    }

    /** Receivers of deleteDir() that are log / output folders or fixed test-world folders the build makes itself. */
    private static final Set<String> OWNED = Set.of("logs", "logRoot", "out", "dir", "d", "world",
            "File(sdir, 'world')", "rootProject.file('run-fabric/gametest/world')",
            // 1.21.11: the upgrade logs of several reference worlds and the Fabric GameTest world under this branch's run folder
            "rootProject.file('build/upgrade')", "rootProject.file(\"${fabricRunRoot}/gametest/world\")");
    private static final Pattern DELETE_DIR = Pattern.compile("([\\w.]+(?:\\([^()]*\\))?)\\.deleteDir\\(\\)");

    @Test
    void bothLoadersApplyTheGuards() throws IOException {
        for (String f : List.of("neoforge/build.gradle", "fabric/build.gradle")) {
            assertTrue(read(f).contains("apply from: rootProject.file('gradle/dev-runs.gradle')"), f + " must apply gradle/dev-runs.gradle");
        }
        String guards = read("gradle/dev-runs.gradle");
        assertTrue(guards.contains("tasks.register('checkDevRunGuards')") && guards.contains("dependsOn 'checkDevRunGuards'"),
                "the guard rules are checked as part of check");
        for (String user : List.of("Bettacraft Schaukasten", "Bettacraft Medien")) {
            assertTrue(guards.contains("'" + user + "'"), "the user's world " + user + " is protected");
        }
    }

    @Test
    void everyDeleteDirIsReviewed() throws IOException {
        List<String> bad = new ArrayList<>();
        for (String f : List.of("neoforge/build.gradle", "fabric/build.gradle", "build.gradle", "gradle/dev-mods.gradle")) {
            String[] lines = read(f).split("\n");
            for (int i = 0; i < lines.length; i++) {
                if (lines[i].trim().startsWith("//")) continue;
                Matcher m = DELETE_DIR.matcher(lines[i]);
                while (m.find()) if (!OWNED.contains(m.group(1))) bad.add(f + ":" + (i + 1) + ": " + m.group(1) + ".deleteDir()");
            }
        }
        assertEquals(List.of(), bad, "a deleteDir() of a folder that is not one of the build's own (use deleteWorlds / devWorlds.dir)");
    }

    @Test
    void worldDeletesAreGuarded() throws IOException {
        String nf = read("neoforge/build.gradle"), fb = read("fabric/build.gradle");
        // deleteWorlds of both loaders refuses the user's worlds and saves folders
        assertTrue(nf.contains("def refused = devWorlds.deletable(d)"), "neoforge deleteWorlds is guarded");
        assertTrue(fb.contains("def refused = devWorlds.deletable(d)"), "fabric deleteWorlds is guarded");
        // buildShowcase: the name is checked, the replace rule applied, and nothing is deleted before the port check
        int name = nf.indexOf("devWorlds.dir(saves, worldName, 'buildShowcase -PshowcaseWorld')");
        int guard = nf.indexOf("devWorlds.guardReplace(world, 'buildShowcase'");
        int port = nf.indexOf("checkServerPort(dir, 'buildShowcase')");
        int delete = nf.indexOf("!world.deleteDir()) throw new GradleException(\"buildShowcase");
        assertTrue(name > 0 && guard > name && port > guard && delete > port, "buildShowcase: name check, replace guard, port check, then delete");
        // every world name read from a property goes through devWorlds.dir
        for (String what : List.of("'-PtourSource'", "'-PoldWorld'", "'smoketestUpgrade'", "'-PmediaSource'", "'-PmediaWorld'", "'reference world'")) {
            assertTrue(nf.contains(what + ")") && nf.contains("devWorlds.dir("), "neoforge: the world name of " + what + " is checked");
        }
        assertTrue(fb.contains("devWorlds.dir(srcSaves, name, '-PtourSource')"), "fabric: the tour source name is checked");
    }

    @Test
    void referenceScriptsCheckTheNameBeforeDeleting() throws IOException {
        assertTrue(read("tools/upgrade/world_name.sh").contains("check_world_name()"), "tools/upgrade/world_name.sh defines check_world_name");
        for (String sh : List.of("tools/upgrade/build_reference.sh", "tools/upgrade/chain.sh")) {
            String s = read(sh);
            int check = s.indexOf("check_world_name \"$NAME\"");
            // 1.21.11: build_reference.sh copies into this branch's saves folder ($DEST, run/1.21.11/saves by default)
            int rm = Math.max(s.indexOf("rm -rf \"$REPO/run/saves/$NAME\""), s.indexOf("rm -rf \"$DEST/$NAME\""));
            assertTrue(check > 0 && rm > check, sh + ": check_world_name \"$NAME\" must come before rm -rf of run/saves/$NAME");
        }
    }
}
