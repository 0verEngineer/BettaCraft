package org.overengineer.bettacraft;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Properties;
import java.util.function.IntPredicate;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.overengineer.bettacraft.config.Feature;

/**
 * M76 (D1-D5, D7, D19): the numbers the docs state are counted from the sources, so they cannot drift silently. Scanned:
 * {@code README.md}, {@code FEATURES.md}, {@code CLAUDE.md}, {@code docs/description.md} and every handbook page (en, de).
 * <ul>
 * <li>exact: "N handbook pages" / "N Handbuchseiten" (pages per language), "N advancements" / "N Fortschritte" (without the
 * root), "N quests" / "N Quests" (the chapter; the 33 frozen quests of 1.25.0 may be named too), "N feature switches" /
 * "N Feature-Schalter" ({@link Feature} constants);</li>
 * <li>rounded, because the exact number changes with nearly every milestone: "over N GameTests" / "over N tests" /
 * "über N GameTests": N is a multiple of 100, at most the normal NeoForge suite (the {@code @GameTest} methods outside
 * {@code integration/} and {@code zoo/} plus one generated test per feature switch; a lower bound of the run) and less
 * than 200 below it;</li>
 * <li>the Fabric minimums of this branch's row in the version tables of README and description match {@code fabric.mod.json}.</li>
 * </ul>
 */
class DocNumbersTest {
    private static Path root() {
        return Path.of(System.getProperty("bettacraft.rootDir", "..")).toAbsolutePath();
    }

    private static Path common() {
        return Path.of(System.getProperty("bettacraft.projectDir", ".")).toAbsolutePath();
    }

    private static Path guide() {
        return common().resolve("src/main/resources/assets/bettacraft/guides/bettacraft/guide");
    }

    private static long count(Path dir, String suffix, boolean recursive) throws IOException {
        try (Stream<Path> s = recursive ? Files.walk(dir) : Files.list(dir)) {
            return s.filter(p -> Files.isRegularFile(p) && p.getFileName().toString().endsWith(suffix)).count();
        }
    }

    static int pages() throws IOException {
        Path g = guide();
        try (Stream<Path> s = Files.walk(g)) {
            int en = (int) s.filter(p -> p.toString().endsWith(".md") && !g.relativize(p).toString().replace('\\', '/').startsWith("_de_de/")).count();
            int de = (int) count(g.resolve("_de_de"), ".md", true);
            assertEquals(en, de, "the handbook has as many pages in German as in English");
            return en;
        }
    }

    static int advancements() throws IOException {
        Path dir = common().resolve("src/generated/resources/data/bettacraft/advancement");
        int n = (int) count(dir, ".json", false);
        return Files.exists(dir.resolve("root.json")) ? n - 1 : n;
    }

    static int quests() throws IOException {
        // 26.x: FTB Quests writes the chapter as JSON5 (bettacraft.json5); a quest's title is three tabs in as in the SNBT
        String chapter = Files.readString(root().resolve("modpack/config/ftbquests/quests/chapters/bettacraft.json5"), StandardCharsets.UTF_8);
        Matcher m = Pattern.compile("(?m)^\\t\\t\\ttitle: ").matcher(chapter);
        int n = 0;
        while (m.find()) n++;
        return n;
    }

    static int frozenQuests() throws IOException {
        return (int) Files.readAllLines(common().resolve("src/test/resources/quests/chapter_1.25.0.txt"), StandardCharsets.UTF_8).stream()
                .filter(l -> !l.isBlank() && !l.startsWith("#")).count();
    }

    /** The normal NeoForge suite, counted from the sources (a lower bound: generators with slices are not counted). */
    static int gameTests() throws IOException {
        Path dir = root().resolve("neoforge/src/dev/java/org/overengineer/bettacraft/gametest");
        Pattern ann = Pattern.compile("@GameTest\\b(?!Holder|Generator|Helper|Info|Assert)");
        int n = 0;
        try (Stream<Path> s = Files.walk(dir)) {
            for (Path p : (Iterable<Path>) s.filter(p -> p.toString().endsWith(".java"))::iterator) {
                String rel = dir.relativize(p).toString().replace('\\', '/');
                if (rel.startsWith("integration/") || rel.startsWith("zoo/")) continue;
                Matcher m = ann.matcher(Files.readString(p, StandardCharsets.UTF_8));
                while (m.find()) n++;
            }
        }
        return n + Feature.values().length;
    }

    private static List<Path> docs() throws IOException {
        List<Path> out = new ArrayList<>(List.of(root().resolve("README.md"), root().resolve("FEATURES.md"), root().resolve("CLAUDE.md"),
                root().resolve("docs/description.md")));
        try (Stream<Path> s = Files.walk(guide())) {
            s.filter(p -> p.toString().endsWith(".md")).sorted().forEach(out::add);
        }
        return out;
    }

    private record Rule(String what, Pattern pattern, IntPredicate ok, String expected) {}

    @Test
    void docsStateTheRealNumbers() throws IOException {
        int pages = pages(), adv = advancements(), quests = quests(), frozen = frozenQuests(), features = Feature.values().length,
                tests = gameTests();
        assertTrue(pages > 300 && adv > 50 && quests > 100 && tests > 900, "counting works: " + pages + " " + adv + " " + quests + " " + tests);
        List<Rule> rules = List.of(
                new Rule("handbook pages", Pattern.compile("(\\d+) (?:handbook pages|Handbuchseiten)"), n -> n == pages, String.valueOf(pages)),
                new Rule("advancements", Pattern.compile("(\\d+) (?:advancements|Fortschritte)"), n -> n == adv, String.valueOf(adv)),
                new Rule("quests", Pattern.compile("(\\d+) (?:[Qq]uests)\\b"), n -> n == quests || n == frozen, quests + " (or the " + frozen + " frozen ones)"),
                new Rule("feature switches", Pattern.compile("(\\d+) (?:feature switches|Feature-Schalter)"), n -> n == features, String.valueOf(features)),
                new Rule("GameTests", Pattern.compile("(?:over|über) (\\d+) (?:GameTests|tests|Tests)"),
                        n -> n % 100 == 0 && n <= tests && n > tests - 200, "over " + (tests / 100 * 100) + " (counted " + tests + ")"));
        List<String> problems = new ArrayList<>();
        for (Path doc : docs()) {
            String[] lines = Files.readString(doc, StandardCharsets.UTF_8).split("\n", -1);
            for (int i = 0; i < lines.length; i++) {
                // a number at the end of one line and its noun on the next
                String line = lines[i] + (i + 1 < lines.length ? " " + lines[i + 1].stripLeading() : "");
                for (Rule r : rules) {
                    Matcher m = r.pattern.matcher(line);
                    while (m.find()) {
                        if (m.start(1) >= lines[i].length()) break; // belongs to the next line
                        int n = Integer.parseInt(m.group(1));
                        if (!r.ok.test(n)) problems.add(root().relativize(doc) + ":" + (i + 1) + ": " + n + " " + r.what + ", should be " + r.expected);
                    }
                }
            }
        }
        assertTrue(problems.isEmpty(), "numbers in the docs:\n" + String.join("\n", problems));
    }

    /** D7: the Fabric minimums in the version tables of README and description are those of fabric.mod.json. */
    @Test
    void fabricMinimumsMatchTheModJson() throws IOException {
        Properties gp = new Properties();
        try (var in = Files.newInputStream(root().resolve("gradle.properties"))) {
            gp.load(in);
        }
        String mc = gp.getProperty("minecraft_version");
        String json = Files.readString(root().resolve("fabric/src/main/resources/fabric.mod.json"), StandardCharsets.UTF_8);
        Matcher loader = Pattern.compile("\"fabricloader\": \">=([0-9.]+)\"").matcher(json);
        Matcher api = Pattern.compile("\"fabric-api\": \">=([0-9]+\\.[0-9]+)[0-9.]*[^\"]*\"").matcher(json);
        assertTrue(loader.find(), "fabric.mod.json names a minimum Fabric Loader");
        assertTrue(api.find(), "fabric.mod.json names a minimum Fabric API (not \"*\")");
        String loaderMin = loader.group(1).replaceAll("\\.0$", ""), apiMin = api.group(1);
        for (String doc : List.of("README.md", "docs/description.md")) {
            String row = Files.readAllLines(root().resolve(doc), StandardCharsets.UTF_8).stream()
                    .filter(l -> l.startsWith("| " + mc + " ")).findFirst().orElse(null);
            assertTrue(row != null, doc + " has a row for " + mc);
            assertTrue(row.contains("Loader " + loaderMin + "+") || row.contains("Loader " + loader.group(1) + "+"),
                    doc + ": the row of " + mc + " says Loader " + loaderMin + "+ like fabric.mod.json: " + row);
            assertTrue(row.contains("Fabric API " + apiMin + "+"), doc + ": the row of " + mc + " says Fabric API " + apiMin + "+ like fabric.mod.json: " + row);
        }
    }
}
