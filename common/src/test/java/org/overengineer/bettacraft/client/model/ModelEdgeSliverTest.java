package org.overengineer.bettacraft.client.model;

import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;

/**
 * M79.5: no face of our block models (generated and hand-written) maps to a strip that lies wholly within one texel of the
 * edge of its texture. Iris (with a shader pack) stores texture coordinates rounded to 1/32768 of the atlas and pushes each
 * corner towards the middle of its face; on such a strip the far corner lands past the edge and half of the face shows the
 * next texture of the atlas (the wood-coloured line between the doors of two stone cabinets in a big modpack).
 */
class ModelEdgeSliverTest {
    private static Path root() {
        return Path.of(System.getProperty("bettacraft.projectDir", "."));
    }

    @Test
    void noFaceHugsTheEdgeOfItsTexture() throws IOException {
        List<String> bad = new ArrayList<>();
        int faces = 0;
        for (String dir : new String[] {"src/generated/resources/assets/bettacraft/models/block", "src/main/resources/assets/bettacraft/models/block"}) {
            Path p = root().resolve(dir);
            if (!Files.isDirectory(p)) continue;
            List<Path> files;
            try (Stream<Path> s = Files.walk(p)) {
                files = s.filter(f -> f.toString().endsWith(".json")).sorted().toList();
            }
            for (Path f : files) {
                JsonObject m = JsonParser.parseString(Files.readString(f, StandardCharsets.UTF_8)).getAsJsonObject();
                if (!m.has("elements")) continue;
                for (JsonElement e : m.getAsJsonArray("elements")) {
                    JsonObject el = e.getAsJsonObject();
                    if (!el.has("faces")) continue;
                    for (Map.Entry<String, JsonElement> face : el.getAsJsonObject("faces").entrySet()) {
                        JsonObject fc = face.getValue().getAsJsonObject();
                        if (!fc.has("uv")) continue;
                        faces++;
                        JsonArray uv = fc.getAsJsonArray("uv");
                        for (int k = 0; k < 2; k++) {
                            float a = uv.get(k).getAsFloat(), b = uv.get(k + 2).getAsFloat();
                            float lo = Math.min(a, b), hi = Math.max(a, b);
                            if (hi < 1 || lo > 15) bad.add(root().relativize(f) + " " + face.getKey() + " " + uv);
                        }
                    }
                }
            }
        }
        assertTrue(faces > 1000, "too few faces read (" + faces + "): wrong project dir?");
        assertTrue(bad.isEmpty(), bad.size() + " faces map to a strip within one texel of the texture's edge, e.g. " + bad.subList(0, Math.min(10, bad.size())));
    }
}
