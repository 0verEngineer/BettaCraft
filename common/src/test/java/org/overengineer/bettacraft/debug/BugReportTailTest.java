package org.overengineer.bettacraft.debug;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** M76 (N10): the report reads only the end of the debug log and names no absolute path. */
class BugReportTailTest {
    @TempDir
    Path dir;

    @Test
    void tailReadsOnlyTheLastLines() throws Exception {
        Path log = dir.resolve("bettacraft-debug.log");
        List<String> lines = new ArrayList<>();
        for (int i = 0; i < 20000; i++) lines.add("line " + i + " ü " + "x".repeat(40));
        Files.write(log, lines, StandardCharsets.UTF_8);
        assertTrue(Files.size(log) > 64 * 1024, "the file is bigger than the window");

        List<String> tail = BugReport.tail(log, 200, 64 * 1024);
        assertEquals(200, tail.size());
        assertEquals(lines.get(19800), tail.get(0));
        assertEquals(lines.get(19999), tail.get(199));

        // a window smaller than the lines asked for: only whole lines, the cut one is left out
        List<String> small = BugReport.tail(log, 200, 1000);
        assertFalse(small.isEmpty());
        assertTrue(small.size() < 200);
        for (String l : small) assertTrue(lines.contains(l), "a whole line: " + l);
        assertEquals(lines.get(19999), small.get(small.size() - 1));

        // a short file is read whole
        Path shortLog = dir.resolve("short.log");
        Files.write(shortLog, List.of("a", "b", "c"), StandardCharsets.UTF_8);
        assertEquals(List.of("a", "b", "c"), BugReport.tail(shortLog, 200, 64 * 1024));
    }

    @Test
    void pathsAreNotAbsolute() {
        String shown = BugReport.shown(dir.resolve("logs").resolve("bettacraft-debug.log"));
        assertFalse(shown.contains(dir.toAbsolutePath().toString()), "no absolute path: " + shown);
        assertTrue(shown.endsWith("bettacraft-debug.log"), shown);
    }
}
