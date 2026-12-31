package org.overengineer.bettacraft.aquarist;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.regex.Pattern;
import org.junit.jupiter.api.Test;

/** M85 (point 8): she or he by the name, and every text about one aquarist for her and for him (en and de). */
class AquaristWordsTest {
    private static JsonObject read(String rel) throws Exception {
        Path root = Path.of(System.getProperty("bettacraft.projectDir", "."));
        return JsonParser.parseString(Files.readString(root.resolve(rel), StandardCharsets.UTF_8)).getAsJsonObject();
    }

    @Test
    void everyNameOfTheListHasAGender() {
        Set<String> all = new HashSet<>(AquaristWords.FEMALE_NAMES);
        all.addAll(AquaristWords.MALE_NAMES);
        assertEquals(Set.of(AquaristWords.NAMES), all, "the women's and men's names are exactly the names of the list");
        assertTrue(AquaristWords.femaleName("Ana"), "Ana is a woman's name");
        assertFalse(AquaristWords.femaleName("Paul"), "Paul is a man's name");
        assertNull(AquaristWords.femaleName("Bubbles"), "another name says nothing");
        assertEquals("gui.bettacraft.aquarist.chest_food.she", AquaristWords.key("gui.bettacraft.aquarist.chest_food", true));
        assertEquals("gui.bettacraft.aquarist.chest_food", AquaristWords.key("gui.bettacraft.aquarist.chest_food", false));
        assertEquals("gui.bettacraft.aquarist.tab.tanks", AquaristWords.key("gui.bettacraft.aquarist.tab.tanks", true), "a key without a she form");
    }

    @Test
    void sheTurnsTheEnglishText() {
        assertEquals("She gives up her bed; she looks for one herself.", AquaristWords.she("He gives up his bed; he looks for one himself."));
        assertEquals("someone else's: not hers", AquaristWords.she("someone else's: not his"));
        assertEquals("Hire her", AquaristWords.she("Hire him"));
        assertEquals("the male carries the eggs", AquaristWords.she("the male carries the eggs"), "nothing else changes");
    }

    @Test
    void everyGenderedKeyHasItsSheFormInEnglishAndGerman() throws Exception {
        JsonObject en = read("src/generated/resources/assets/bettacraft/lang/en_us.json");
        JsonObject de = read("src/main/resources/assets/bettacraft/lang/de_de.json");
        Pattern enHe = Pattern.compile("\\b(he|his|him|himself)\\b", Pattern.CASE_INSENSITIVE);
        Pattern deHe = Pattern.compile("\\b(er|Er|sein|seine|seinen|seinem|seiner|seines|seins|ihm|Ihm|ihn|Ihn)\\b");
        List<String> problems = new ArrayList<>();
        for (String k : AquaristWords.GENDERED) {
            for (JsonObject lang : List.of(en, de)) {
                String name = lang == en ? "en" : "de";
                if (!lang.has(k)) problems.add(name + ": no " + k);
                if (!lang.has(k + ".she")) problems.add(name + ": no " + k + ".she");
            }
            if (en.has(k + ".she") && enHe.matcher(en.get(k + ".she").getAsString()).find()) problems.add("en: " + k + ".she still says he/his");
            if (de.has(k + ".she") && deHe.matcher(de.get(k + ".she").getAsString()).find()) problems.add("de: " + k + ".she still says er/sein/ihm/ihn");
        }
        // every English text about one aquarist that says he/his has a she form (not one forgotten in GENDERED)
        for (String k : en.keySet()) {
            boolean one = k.startsWith("gui.bettacraft.aquarist.") || k.startsWith("message.bettacraft.aquarist.") || k.startsWith("message.bettacraft.food_bench.aquarist");
            if (one && !k.endsWith(".she") && enHe.matcher(en.get(k).getAsString()).find() && !AquaristWords.GENDERED.contains(k)) problems.add("en: " + k + " says he/his but has no she form");
        }
        assertTrue(problems.isEmpty(), String.join("\n", problems));
    }
}
