package org.overengineer.bettacraft.util;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;

/** M17 review H1: entries of an unloaded client level must leave the static block entity sets. */
class ClientBlockEntitySetsTest {
    record Be(Object level) {}

    @Test
    void unloadingALevelRemovesOnlyItsEntries() {
        Object a = new Object(), b = new Object();
        List<Be> set = new ArrayList<>(List.of(new Be(a), new Be(a), new Be(b)));
        assertEquals(2, ClientBlockEntitySets.purge(set, Be::level, a));
        assertEquals(List.of(new Be(b)), set);
    }

    @Test
    void logoutClearsEverything() {
        List<Be> set = new ArrayList<>(List.of(new Be(new Object()), new Be(new Object())));
        assertEquals(2, ClientBlockEntitySets.purge(set, Be::level, null));
        assertTrue(set.isEmpty());
    }

    /**
     * M76: every static {@code CLIENT_*} set of the mod (block entities the client keeps in a static set) is purged with its
     * level; a new set that is not listed in {@code ClientBlockEntitySets.purgeLevel} keeps old client levels alive.
     */
    @Test
    void everyStaticClientSetIsPurged() throws IOException {
        Path main = Path.of(System.getProperty("bettacraft.projectDir", "."), "src", "main", "java", "org", "overengineer", "bettacraft");
        String purger = Files.readString(main.resolve("util/ClientBlockEntitySets.java"));
        Pattern field = Pattern.compile("static\\s+final\\s+(?:java\\.util\\.)?Set<\\w+>\\s+(CLIENT_\\w+)\\s*=");
        List<String> found = new ArrayList<>(), missing = new ArrayList<>();
        try (Stream<Path> files = Files.walk(main)) {
            for (Path f : files.filter(p -> p.toString().endsWith(".java")).toList()) {
                String cls = f.getFileName().toString().replace(".java", "");
                Matcher m = field.matcher(Files.readString(f));
                while (m.find()) {
                    String ref = cls + "." + m.group(1);
                    found.add(ref);
                    if (!purger.contains("purge(" + ref + ",")) missing.add(ref);
                }
            }
        }
        assertTrue(found.size() >= 6, "the scan finds the sets: " + found);
        assertTrue(missing.isEmpty(), "static client sets not purged on a level change: " + missing);
    }
}
