package org.overengineer.bettacraft.util;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Test;

/**
 * M69.5 points 6 and 7: every message names a place the same way, {@code "Name" (x, y, z)} or {@code (x, y, z)}, and the
 * aquarist's and the multiblock filter's messages read right with it in English and German.
 */
class PlacesTest {
    private static JsonObject lang(String code) throws IOException {
        Path root = Path.of(System.getProperty("bettacraft.projectDir", "."));
        Path p = root.resolve(code.equals("en_us") ? "src/generated/resources/assets/bettacraft/lang/en_us.json"
                : "src/main/resources/assets/bettacraft/lang/" + code + ".json");
        assertTrue(Files.exists(p), "missing " + p);
        return JsonParser.parseString(Files.readString(p, StandardCharsets.UTF_8)).getAsJsonObject();
    }

    private static String text(JsonObject lang, String key, Object... args) {
        assertTrue(lang.has(key), "no " + key);
        return String.format(lang.get(key).getAsString(), args);
    }

    @Test
    void labels() {
        assertEquals("(120, 64, -30)", Places.coords(120, 64, -30));
        assertEquals("\"Team 3\" (120, 64, -30)", Places.label("Team 3", 120, 64, -30));
        assertEquals("(120, 64, -30)", Places.label("", 120, 64, -30));
        assertEquals("(120, 64, -30)", Places.label("  ", 120, 64, -30));
        assertEquals("(120, 64, -30)", Places.label(null, 120, 64, -30));
        assertEquals("\"Riff\" (12, 64, 8), (0, 70, 4)", Places.join(List.of(Places.label("Riff", 12, 64, 8), Places.label("", 0, 70, 4))));
    }

    @Test
    void aquaristMessages() throws IOException {
        JsonObject de = lang("de_de"), en = lang("en_us");
        String named = Places.label("Team 3", 120, 64, -30), plain = Places.label("", 120, 64, -30);
        assertEquals("Ich komme zu Becken \"Team 3\" (120, 64, -30) nicht hin.", text(de, "message.bettacraft.aquarist.complaint.unreachable_tank", named));
        assertEquals("Ich komme zu Becken (120, 64, -30) nicht hin.", text(de, "message.bettacraft.aquarist.complaint.unreachable_tank", plain));
        assertEquals("I can't get to the tank \"Team 3\" (120, 64, -30).", text(en, "message.bettacraft.aquarist.complaint.unreachable_tank", named));
        assertEquals("I can't get to the tank (120, 64, -30).", text(en, "message.bettacraft.aquarist.complaint.unreachable_tank", plain));
        assertEquals("Becken \"Team 3\" (120, 64, -30): die Tiere hungern",
                text(de, "message.bettacraft.aquarist.warning", named, de.get("aquarist.bettacraft.warning.hungry").getAsString()));
        assertEquals("Tank (120, 64, -30): the animals are hungry",
                text(en, "message.bettacraft.aquarist.warning", plain, en.get("aquarist.bettacraft.warning.hungry").getAsString()));
    }

    @Test
    void filterMessages() throws IOException {
        JsonObject de = lang("de_de"), en = lang("en_us");
        String riff = Places.label("Riff", 12, 64, 8);
        assertTrue(text(en, "message.bettacraft.mb_filter.short_circuit.tanks", riff).startsWith("The multiblock filter of \"Riff\" (12, 64, 8) stopped: "));
        assertTrue(text(en, "message.bettacraft.mb_filter.short_circuit", Places.coords(3, 64, 9)).startsWith("The multiblock filter at (3, 64, 9) stopped: "));
        assertTrue(text(de, "message.bettacraft.mb_filter.short_circuit.tanks", riff).startsWith("Der Multiblock-Filter von \"Riff\" (12, 64, 8) steht still: "));
        assertTrue(text(de, "message.bettacraft.mb_filter.short_circuit", Places.coords(3, 64, 9)).startsWith("Der Multiblock-Filter bei (3, 64, 9) steht still: "));
        assertTrue(text(en, "message.bettacraft.mb_filter.retrofit.tanks", riff).contains("the multiblock filter of \"Riff\" (12, 64, 8) stopped filtering"));
        assertTrue(text(de, "message.bettacraft.mb_filter.retrofit.tanks", riff).contains("\"Riff\" (12, 64, 8)"));
    }
}
