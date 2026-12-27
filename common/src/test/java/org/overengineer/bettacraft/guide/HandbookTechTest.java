package org.overengineer.bettacraft.guide;

import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;

/**
 * M84.1 (point 6): technical details only with the client option "Technical details in the handbook": no item, block or entity id, no
 * tag and no data pack path outside a {@code <Tech>} span (en and de); things are named with {@code <Name id="..."/>} (or the
 * GuideME item tags). Commands ({@code /bettacraft ...}) stay visible (F8). {@code <Tech>} spans are closed.
 */
class HandbookTechTest {
    private static final Pattern TECH = Pattern.compile("(?s)<Tech>.*?</Tech>");
    private static final Pattern CODE = Pattern.compile("`([^`\n]+)`");
    private static final Pattern ID = Pattern.compile("#?[a-z0-9_.-]+:[a-z0-9_/.*<>-]+");
    private static final Pattern PATH = Pattern.compile("(?<![\\w/])data/[a-z<]");

    static List<String> problems(String rel, String text) {
        List<String> out = new ArrayList<>();
        int open = count(text, "<Tech>"), close = count(text, "</Tech>");
        if (open != close) out.add(rel + ": " + open + " <Tech> but " + close + " </Tech>");
        String body = text.startsWith("---") ? text.substring(text.indexOf("\n---", 3) + 4) : text;
        body = TECH.matcher(body).replaceAll("");
        boolean fence = false;
        StringBuilder block = new StringBuilder();
        int n = 0;
        for (String line : body.split("\n")) {
            n++;
            if (line.trim().startsWith("```")) {
                if (fence && !block.toString().lines().allMatch(l -> l.isBlank() || l.trim().startsWith("/")) && ID.matcher(block).find())
                    out.add(rel + ": a code block with ids outside <Tech> (before line " + n + ")");
                fence = !fence;
                block.setLength(0);
                continue;
            }
            if (fence) {
                block.append(line).append('\n');
                continue;
            }
            Matcher m = CODE.matcher(line);
            while (m.find()) {
                String c = m.group(1);
                if (c.startsWith("/")) continue; // a command (F8)
                if (ID.matcher(c).matches() || c.contains("data/") || c.endsWith(".json")) out.add(rel + ": `" + c + "` outside <Tech>");
            }
            if (PATH.matcher(CODE.matcher(line).replaceAll("")).find()) out.add(rel + ": a data pack path outside <Tech>: " + line.trim());
        }
        return out;
    }

    @Test
    void noTechnicalDetailsOutsideTech() throws IOException {
        List<String> problems = new ArrayList<>();
        Path root = GuideGen.guide();
        try (Stream<Path> s = Files.walk(root)) {
            for (Path f : (Iterable<Path>) s.filter(p -> p.toString().endsWith(".md"))::iterator) {
                String rel = root.relativize(f).toString().replace('\\', '/');
                problems.addAll(problems(rel, Files.readString(f, StandardCharsets.UTF_8).replace("\r\n", "\n")));
            }
        }
        assertTrue(problems.isEmpty(), "technical details outside <Tech> (" + problems.size() + "):\n" + String.join("\n", problems));
    }

    @Test
    void theCheckFindsThem() {
        assertTrue(problems("x.md", "Feed `fishofthieves:earthworms`.").size() == 1);
        assertTrue(problems("x.md", "The tag `#bettacraft:worms` is there.").size() == 1);
        assertTrue(problems("x.md", "Files in data/bettacraft/bettacraft/foreign_animals.").size() == 1);
        assertTrue(problems("x.md", "Worms<Tech> (`#bettacraft:worms`)</Tech> and <Name id=\"fishofthieves:grubs\"/>; `/bettacraft pond`.").isEmpty());
        assertTrue(problems("x.md", "<Tech>open").size() == 1);
    }

    private static int count(String s, String what) {
        int n = 0;
        for (int i = s.indexOf(what); i >= 0; i = s.indexOf(what, i + 1)) n++;
        return n;
    }
}
