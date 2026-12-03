package org.overengineer.bettacraft.update;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;

/**
 * Build constants from {@code assets/bettacraft/build.json}, which Gradle fills in from
 * {@code gradle.properties} ({@code common/build.gradle}, processResources): the mod version, the
 * Minecraft version the jar is built for (the {@code <mc>} of the release tags), the CurseForge
 * project page ({@code curseforge_url}) and the Modrinth project page ({@code modrinth_url}); a page
 * that is empty has no link in the update message. No Minecraft classes.
 */
public record BuildInfo(String version, String minecraft, String curseforge, String modrinth) {
    public static final String RESOURCE = "/assets/bettacraft/build.json";

    /** Parses the file's text; a missing value is "". */
    public static BuildInfo parse(String json) {
        JsonObject o = JsonParser.parseString(json).getAsJsonObject();
        return new BuildInfo(string(o, "version"), string(o, "minecraft"), string(o, "curseforge"), string(o, "modrinth"));
    }

    /** The jar's own file. */
    public static BuildInfo load() throws IOException {
        try (InputStream in = BuildInfo.class.getResourceAsStream(RESOURCE)) {
            if (in == null) {
                throw new IOException(RESOURCE + " not found");
            }
            return parse(new String(in.readAllBytes(), StandardCharsets.UTF_8));
        } catch (RuntimeException e) {
            throw new IOException(RESOURCE + ": " + e, e);
        }
    }

    /** The CurseForge link, or null while none is set (or it is not https). */
    public @javax.annotation.Nullable String curseforgeUrl() {
        return https(curseforge);
    }

    /** The Modrinth link, or null while none is set (or it is not https). */
    public @javax.annotation.Nullable String modrinthUrl() {
        return https(modrinth);
    }

    private static @javax.annotation.Nullable String https(String url) {
        return url.startsWith("https://") ? url : null;
    }

    private static String string(JsonObject o, String key) {
        JsonElement e = o.get(key);
        return e != null && e.isJsonPrimitive() ? e.getAsString().trim() : "";
    }
}
