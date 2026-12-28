package org.overengineer.bettacraft.food;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

/**
 * M84.2 (F1, F2, point 6): the protein, seafood and plant trimming tags: the items of other mods are optional entries (a missing mod
 * does no harm), the tools and blocks that only share a name with a worm are not in them, and fish is not a must in the dry food.
 */
class M842TagsTest {
    private static Path tags() {
        Path p = Path.of("src/generated/resources/data/bettacraft/tags/item");
        if (!Files.isDirectory(p)) p = Path.of("../common/src/generated/resources/data/bettacraft/tags/item");
        return p;
    }

    private static List<JsonElement> values(String tag) throws Exception {
        JsonObject o = JsonParser.parseString(Files.readString(tags().resolve(tag + ".json"))).getAsJsonObject();
        List<JsonElement> out = new ArrayList<>();
        o.getAsJsonArray("values").forEach(out::add);
        return out;
    }

    private static String id(JsonElement e) {
        return e.isJsonObject() ? e.getAsJsonObject().get("id").getAsString() : e.getAsString();
    }

    @Test
    void foreignEntriesAreOptional() throws Exception {
        for (String tag : List.of("food_protein", "live_protein", "seafood", "worms", "pellet_fish", "plant_trimmings", "salt")) {
            for (JsonElement e : values(tag)) {
                String id = id(e);
                String ns = id.startsWith("#") ? id.substring(1, id.indexOf(':')) : id.substring(0, id.indexOf(':'));
                if (ns.equals("bettacraft") || ns.equals("minecraft")) continue;
                assertTrue(e.isJsonObject() && !e.getAsJsonObject().get("required").getAsBoolean(), tag + ": " + id + " must be optional");
            }
        }
    }

    @Test
    void noToolsThatOnlyShareAName() throws Exception {
        for (String tag : List.of("food_protein", "live_protein", "worms", "seafood")) {
            for (JsonElement e : values(tag)) {
                String id = id(e);
                for (String bad : List.of("createbigcannons:worm", "gnkinetics:worm_gear", "pneumaticcraft:stop_worm", "twilightforest:moonworm",
                        "farmersdelight:earthworm", "#c:eggs")) assertFalse(id.equals(bad), tag + " holds " + bad);
            }
        }
    }

    @Test
    void theDryFoodNeedsNoFish() throws Exception {
        List<String> protein = new ArrayList<>();
        for (JsonElement e : values("food_protein")) protein.add(id(e));
        assertTrue(protein.contains("#bettacraft:insects") && protein.contains("#bettacraft:worms") && protein.contains("minecraft:egg"), "protein: " + protein);
        Path recipes = tags().getParent().getParent().resolve("recipe");
        for (String r : List.of("betta_pellets.json", "food_maker/betta_pellets.json", "food_maker/fish_flakes.json", "food_maker/shell_food.json")) {
            String json = Files.readString(recipes.resolve(r));
            assertFalse(json.contains("bettacraft:pellet_fish"), r + " still needs raw fish");
            assertTrue(json.contains("bettacraft:food_protein"), r + " takes any protein");
        }
    }
}
