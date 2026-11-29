package org.overengineer.bettacraft.datagen;

import java.util.function.BiConsumer;

/**
 * M71 English texts, part D (the pond menu and the pond lines of the info overlays). The German ones are in de_de.json;
 * edit both.
 */
final class LangM71Menu {
    private LangM71Menu() {}

    static void addAll(BiConsumer<String, String> a) {
        a.accept("gui.bettacraft.pond.title", "Pond");
        a.accept("gui.bettacraft.pond.target_tooltip", "Target temperature of the heaters on the pump's lines (shift: 2 °C steps)");
        a.accept("gui.bettacraft.pond.take_bucket", "Bucket");
        a.accept("gui.bettacraft.pond.take_bag", "Fish bag");
        a.accept("gui.bettacraft.pond.take_tub", "Transport tub");
        a.accept("gui.bettacraft.pond.take_tooltip", "Takes the chosen animal out of the pond into an empty container in your inventory");
        a.accept("gui.bettacraft.pond.status.pond", "A working pond");
        a.accept("gui.bettacraft.pond.status.open", "No pond: open water");
        a.accept("gui.bettacraft.pond.status.too_big", "No pond: too big");
        a.accept("gui.bettacraft.pond.status.no_water", "No pond: no water");
        a.accept("gui.bettacraft.pond.status.secondary", "Second pump of a pond");
        a.accept("gui.bettacraft.pond.status.unloaded", "Partly unloaded");
        a.accept("gui.bettacraft.pond.status.unknown", "Not scanned yet");
        a.accept("gui.bettacraft.pond.explain.open", "The water reaches a river, a beach or the sea. Open water has no pond care: wall it off and the pump makes a pond of it again (its values stay).");
        a.accept("gui.bettacraft.pond.explain.too_big", "More than %s water blocks are joined to the pump. Make the pond smaller or wall a part off (ponds.maxWaterBlocks).");
        a.accept("gui.bettacraft.pond.explain.no_water", "No water next to the pump. Place it at the edge of the water you dug and filled.");
        a.accept("gui.bettacraft.pond.explain.secondary", "Another pond pump at the same water controls this pond (at %s); its menu has the values.");
        a.accept("gui.bettacraft.pond.explain.unloaded", "Part of the water lies in chunks that are not loaded: the last scan stays.");
        a.accept("gui.bettacraft.pond.explain.unknown", "The pump has not looked at its water yet.");
        a.accept("gui.bettacraft.pond.size", "Size %s x %s x %s: %s water blocks (at most %s)");
        a.accept("gui.bettacraft.pond.depth", "Depth %s, surface %s blocks (%s under open sky)");
        a.accept("gui.bettacraft.pond.temp", "Water %s °C, air %s °C");
        a.accept("gui.bettacraft.pond.level", "Level %s %% (%s)");
        a.accept("gui.bettacraft.pond.animals", "Animals: %s (stocking %s of %s)");
        a.accept("gui.bettacraft.pond.plants", "Plants in and at the pond: %s");
        a.accept("gui.bettacraft.pond.substrate", "Ground: %s");
        a.accept("gui.bettacraft.pond.frozen", "Frozen over: %s of %s surface blocks are ice");
        a.accept("gui.bettacraft.pond.ice", "Ice on %s surface blocks");
        a.accept("gui.bettacraft.pond.water_bad", "The water is bad for the animals");
        a.accept("gui.bettacraft.pond.hint_open", "The menu opens only at the pond pump. Sneak-click: the values in the chat.");
        a.accept("gui.bettacraft.pond.trend.none", "no weather");
        a.accept("gui.bettacraft.pond.trend.rain", "rain: +%s %%/day");
        a.accept("gui.bettacraft.pond.trend.evaporation", "evaporating: -%s %%/day");
        a.accept("gui.bettacraft.pond.trend.frozen", "frozen, no change");
        a.accept("gui.bettacraft.pond.trend.steady", "steady");
        a.accept("gui.bettacraft.pond.no_care", "The care of the pond rests.");
        a.accept("gui.bettacraft.pond.nothing", "Nothing to show");
        a.accept("gui.bettacraft.pond.no_animals", "No animals in the pond. Release fish into its water (a bucket, a bag, a tub).");
        a.accept("gui.bettacraft.pond.water.quality", "Water quality: %s %%");
        a.accept("gui.bettacraft.pond.water.nitrate", "Nitrate: %s mg/L (stress from %s)");
        a.accept("gui.bettacraft.pond.water.oxygen_off", "Oxygen: off (features.water.aeration)");
        a.accept("gui.bettacraft.pond.water.oxygen", "Oxygen: %s mg/L (%s), exchange %s/day");
        a.accept("gui.bettacraft.pond.water.oxygen.good", "good");
        a.accept("gui.bettacraft.pond.water.oxygen.low", "low");
        a.accept("gui.bettacraft.pond.water.oxygen.critical", "critical");
        a.accept("gui.bettacraft.pond.water.salinity", "Salinity: %s ppt (%s)");
        a.accept("gui.bettacraft.pond.water.salt.fresh", "fresh water");
        a.accept("gui.bettacraft.pond.water.salt.brackish", "brackish water");
        a.accept("gui.bettacraft.pond.water.salt.sea", "sea water");
        a.accept("gui.bettacraft.pond.water.temp", "Temperature: water %s °C, air %s °C");
        a.accept("gui.bettacraft.pond.water.target", "Heaters: target %s °C (%s heating, %s cooling blocks)");
        a.accept("gui.bettacraft.pond.water.no_heater", "No heater on the lines: the water follows the air");
        a.accept("gui.bettacraft.pond.water.raining", "It rains on the pond");
        a.accept("gui.bettacraft.pond.water.nature_off", "Weather and seasons are off (features.ponds.nature)");
        a.accept("gui.bettacraft.pond.water.filter", "Kept clean: %s of %s water blocks");
        a.accept("gui.bettacraft.pond.animal.health", "Health: %s %%");
        a.accept("gui.bettacraft.pond.animal.fed", "Fed: %s %%");
        a.accept("gui.bettacraft.pond.animal.hp", "Life points: %s %%");
        a.accept("gui.bettacraft.pond.animal.generation", "Generation %s");
        a.accept("gui.bettacraft.pond.animal.count", "%s animals");
        a.accept("gui.bettacraft.pond.breed.off", "Breeding in ponds is off (features.ponds.breeding)");
        a.accept("gui.bettacraft.pond.breed.no_pond", "No working pond: no breeding");
        a.accept("gui.bettacraft.pond.breed.water_bad", "Bad water: nobody spawns");
        a.accept("gui.bettacraft.pond.breed.water_ok", "The water is good for breeding");
        a.accept("gui.bettacraft.pond.breed.room", "Animals %s of at most %s (ponds.maxAnimals)");
        a.accept("gui.bettacraft.pond.breed.plants", "Young that survive: %s %% (plants give hiding places)");
        a.accept("gui.bettacraft.pond.breed.bettas", "Bettas: fit males %s of %s, fit females %s of %s");
        a.accept("gui.bettacraft.pond.breed.temp_ok", "Breeding temperature %s-%s °C: right");
        a.accept("gui.bettacraft.pond.breed.temp_off", "Breeding temperature %s-%s °C: not reached");
        a.accept("gui.bettacraft.pond.breed.ready", "Ready to spawn: %s %%");
        a.accept("gui.bettacraft.pond.breed.no_pair", "No fit pair yet");
        a.accept("gui.bettacraft.pond.breed.species_none", "%s: does not breed in captivity");
        a.accept("gui.bettacraft.pond.breed.species", "%s: fit males %s of %s, females %s of %s (breeds at %s-%s °C)");
        a.accept("gui.bettacraft.pond.breed.species_ready", "Ready: %s %%");
        a.accept("gui.bettacraft.pond.breed.species_temp", "The water (%s °C) is outside its breeding temperature");
        a.accept("gui.bettacraft.pond.breed.nobody", "No animals that breed here");
        a.accept("gui.bettacraft.pond.breed.last", "Last young (day %s):");
        a.accept("gui.bettacraft.pond.dev.pump", "Pond pump: keeps %s water blocks clean, %s");
        a.accept("gui.bettacraft.pond.dev.sponge_yes", "intake sponge fitted");
        a.accept("gui.bettacraft.pond.dev.sponge_no", "no intake sponge (it sucks in fry)");
        a.accept("gui.bettacraft.pond.dev.off", "Pond devices are off (features.ponds.devices)");
        a.accept("gui.bettacraft.pond.dev.lines", "Pipe lines at the pump: %s");
        a.accept("gui.bettacraft.pond.dev.filter", "%s: cleans %s water blocks (power %s %%), %s");
        a.accept("gui.bettacraft.pond.dev.heater", "%s heaters: %s heating, %s cooling blocks");
        a.accept("gui.bettacraft.pond.dev.air", "%s: power %s %%, drives %s outlets");
        a.accept("gui.bettacraft.pond.dev.water_pump", "%s: tops the level up");
        a.accept("gui.bettacraft.pond.dev.changer", "Water change controller: %s %% every %s days");
        a.accept("gui.bettacraft.pond.dev.changer_off", "Water change controller (off): %s %% every %s days");
        a.accept("gui.bettacraft.pond.dev.sensor", "Level sensor: signal below %s %%");
        a.accept("gui.bettacraft.pond.dev.none", "No device on the lines. Join external filters, air pumps, water pumps, a water change controller or a level sensor to the pump with pipes.");
        a.accept("gui.bettacraft.pond.dev.total_filter", "Together: %s of %s water blocks kept clean");
        a.accept("gui.bettacraft.pond.dev.total_heat", "Heaters %s (%s heating, %s cooling blocks), target %s °C");
        a.accept("message.bettacraft.pond.not_inside", "This animal is not in the pond any more");
    }
}
