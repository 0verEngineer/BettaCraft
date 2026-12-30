package org.overengineer.bettacraft.devmods;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;

/**
 * M85 (M97): gradle/embedded-libs.json, the libraries embedded in the jars (GuideME on NeoForge, GuideME-Fabric on Fabric): each
 * entry has its version, an official source, size and SHA-256 in the right form and the link to the source of exactly that version
 * (LGPL-3.0); the Fabric port is one release of the same upstream GuideME version (version {@code <upstream>+fabric.<n>}).
 */
class EmbeddedLibsTest {
    private static JsonObject manifest() throws Exception {
        Path root = Path.of(System.getProperty("bettacraft.rootDir", ".."));
        return JsonParser.parseString(Files.readString(root.resolve("gradle/embedded-libs.json"), StandardCharsets.UTF_8)).getAsJsonObject();
    }

    @Test
    void everyEntryIsPinned() throws Exception {
        JsonObject m = manifest();
        for (String loader : new String[]{"neoforge", "fabric"}) {
            JsonObject l = m.getAsJsonObject(loader).getAsJsonObject("guideme");
            String v = l.get("version").getAsString();
            assertTrue(l.get("sha256").getAsString().matches("[0-9a-f]{64}"), loader + ": SHA-256");
            assertTrue(l.get("size").getAsLong() > 1_000_000, loader + ": size");
            assertEquals("LGPL-3.0", l.get("license").getAsString(), loader + ": licence");
            assertTrue(l.get("sourceUrl").getAsString().contains(v), loader + ": the source link names the version " + v);
            String src = l.get("source").getAsString();
            assertTrue(src.equals("maven") || src.equals("cursemaven") || src.equals("github"), loader + ": source " + src);
            if (src.equals("cursemaven")) assertTrue(l.get("fileId").getAsLong() > 0 && l.get("curseforgeProject").getAsLong() == 1913639, loader + ": CurseForge file");
            if (src.equals("maven")) assertEquals("org.appliedenergistics:guideme", l.get("coordinate").getAsString(), loader + ": Maven Central coordinate");
        }
        String nv = m.getAsJsonObject("neoforge").getAsJsonObject("guideme").get("version").getAsString();
        JsonObject f = m.getAsJsonObject("fabric").getAsJsonObject("guideme");
        assertTrue(f.get("version").getAsString().matches(java.util.regex.Pattern.quote(nv) + "\\+fabric\\.\\d+"),
                "GuideME-Fabric is the same upstream version as the NeoForge GuideME: " + f.get("version").getAsString() + " / " + nv);
        assertEquals("fabric-v" + f.get("version").getAsString(), f.get("tag").getAsString(), "the GitHub tag of the Fabric port");
        assertEquals("GuideME", m.getAsJsonObject("neoforge").getAsJsonObject("guideme").get("name").getAsString());
        assertEquals("GuideME-Fabric", f.get("name").getAsString());
    }
}
