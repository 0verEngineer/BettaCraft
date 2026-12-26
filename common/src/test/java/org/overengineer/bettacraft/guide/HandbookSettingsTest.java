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
import org.overengineer.bettacraft.config.SettingNames;

/**
 * M84 (F6): the handbook names options by their name in the config screen ({@code <Setting key="..."/>}): every key of every page
 * is a real option or section; outside the settings pages no option key is written as code any more ({@code `tank.maxEntities`});
 * {@code <IfMod id="...">} blocks are closed.
 */
class HandbookSettingsTest {
    private static final Pattern SETTING = Pattern.compile("<Setting\\s+key=\"([^\"]+)\"\\s*/>");
    private static final Pattern CODE_KEY = Pattern.compile("`([a-zA-Z][a-zA-Z0-9]*(?:\\.[a-zA-Z0-9*]+)+)`");

    @Test
    void settingKeysResolveAndNoBareKeys() throws IOException {
        List<String> problems = new ArrayList<>();
        Path root = GuideGen.guide();
        try (Stream<Path> s = Files.walk(root)) {
            for (Path f : (Iterable<Path>) s.filter(p -> p.toString().endsWith(".md"))::iterator) {
                String rel = root.relativize(f).toString().replace('\\', '/');
                String text = Files.readString(f, StandardCharsets.UTF_8);
                Matcher m = SETTING.matcher(text);
                while (m.find()) if (SettingNames.find(m.group(1)) == null) problems.add(rel + ": unknown setting " + m.group(1));
                boolean settingsPage = rel.matches("(_de_de/)?settings(\\.md|/.*)");
                if (!settingsPage) {
                    boolean code = false;
                    for (String line : text.split("\n")) {
                        if (line.startsWith("```")) code = !code;
                        if (code) continue;
                        Matcher c = CODE_KEY.matcher(line);
                        while (c.find()) if (SettingNames.find(c.group(1)) != null) problems.add(rel + ": option key as code (use <Setting key=\"" + c.group(1) + "\"/>)");
                    }
                }
                int open = count(text, "<IfMod "), close = count(text, "</IfMod>");
                if (open != close) problems.add(rel + ": " + open + " <IfMod> but " + close + " </IfMod>");
            }
        }
        assertTrue(problems.isEmpty(), "handbook settings:\n" + String.join("\n", problems));
    }

    private static int count(String s, String what) {
        int n = 0;
        for (int i = s.indexOf(what); i >= 0; i = s.indexOf(what, i + 1)) n++;
        return n;
    }
}
