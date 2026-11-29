package org.overengineer.bettacraft.datagen;

import java.util.function.BiConsumer;

/**
 * M71 English texts, part A (the pond core: the pond pump, the pond's status, its log, the config, the advancement and the
 * quest). The German ones are in de_de.json; edit both.
 */
final class LangM71 {
    private LangM71() {}

    static void addAll(BiConsumer<String, String> a) {
        a.accept("block.bettacraft.pond_pump", "Pond Pump");
        a.accept("info.bettacraft.pond_pump", "Place the pond pump at the edge of a water body you dug and filled yourself (up to ponds.maxWaterBlocks water blocks, 1024 by default). It finds all the water joined to it and makes it a pond: temperature, water quality, nitrate, oxygen and salt like a tank, and the animals in it are cared for. Water that reaches a river, a beach or the sea is open water, no pond. Pipes join it on every side: the multiblock filters (with the heaters and coolers in their slots), air pumps, water sources, the water change controller and level sensors that touch it or its lines work for the pond; external filters do nothing for a pond. Right-click: the pond's state. Sea salt or salt water: salts the pond. An intake sponge: protects the fry.");
        // status (chat)
        a.accept("message.bettacraft.pond.status.pond", "Pond: %s water blocks, %s deep, %s animals");
        a.accept("message.bettacraft.pond.status.open", "No pond: this water is joined to a river, a beach or the sea (open water). Wall it off and it becomes a pond.");
        a.accept("message.bettacraft.pond.status.too_big", "No pond: more than %s water blocks. Make it smaller (or wall a part off).");
        a.accept("message.bettacraft.pond.status.no_water", "No water next to the pump: place it at the edge of the water.");
        a.accept("message.bettacraft.pond.status.secondary", "Another pond pump controls this pond (at %s); this one does nothing.");
        a.accept("message.bettacraft.pond.status.unloaded", "Part of the water is in unloaded chunks: the last scan stays.");
        a.accept("message.bettacraft.pond.status.unknown", "The pump has not looked at its water yet.");
        a.accept("message.bettacraft.pond.values", "Water %s °C (air %s °C), quality %s %%, nitrate %s mg/L, oxygen %s mg/L, salt %s ppt, level %s %%");
        a.accept("message.bettacraft.pond.devices", "Filters %s, heaters %s, air pumps %s, lines %s; keeps %s water blocks clean");
        a.accept("message.bettacraft.pond.frozen", "The surface is frozen over: no oxygen comes through the ice");
        a.accept("message.bettacraft.pond.crowded", "Too many animals for the water (ponds.blocksPerFish)");
        a.accept("message.bettacraft.pond.disabled", "Ponds are switched off (features.ponds.enabled)");
        a.accept("message.bettacraft.pond.not_working", "This pump runs no pond");
        a.accept("message.bettacraft.pond.no_salt", "Salt water is switched off (features.saltwater)");
        a.accept("message.bettacraft.pond.salinity", "Salinity of the pond: %s ppt");
        a.accept("message.bettacraft.pond.sponge_fitted", "Intake sponge fitted: the pump no longer sucks in fry");
        a.accept("message.bettacraft.pond.sponge_already", "The pump has an intake sponge already");
        // log
        a.accept("log.bettacraft.pond.formed", "A pond: %s water blocks");
        a.accept("log.bettacraft.pond.working", "A pond again: %s water blocks");
        a.accept("log.bettacraft.pond.open", "Joined to open water: the care rests");
        a.accept("log.bettacraft.pond.too_big", "More than %s water blocks: the care rests");
        a.accept("log.bettacraft.pond.secondary", "Another pump controls the pond now");
        a.accept("log.bettacraft.pond.no_water", "The water is gone");
        a.accept("log.bettacraft.pond.frozen", "The surface froze over (air %s °C)");
        a.accept("log.bettacraft.pond.thawed", "The ice has thawed");
        a.accept("log.bettacraft.pond.level_low", "The level is low: %s %%");
        a.accept("log.bettacraft.pond.water_bad", "The water is bad");
        a.accept("log.bettacraft.pond.water_change", "Water change: %s %% (%s mB)");
        a.accept("log.bettacraft.pond.salted", "Salted: %s ppt");
        a.accept("log.bettacraft.pond.fed", "%s fish ate %s");
        a.accept("log.bettacraft.pond.feeder", "The feeder fed %s fish");
        a.accept("log.bettacraft.pond.fry_intake", "The intake sucked in %s (an intake sponge protects the fry)");
        a.accept("log.bettacraft.pond.betta_young", "%s and %s spawned among the plants: %s fry");
        a.accept("log.bettacraft.pond.tm_young", "%s: %s young hatched among the plants");
        // command
        a.accept("command.bettacraft.pond.pump", "Pond pump at %s (last scan %s µs):");
        a.accept("command.bettacraft.pond.total", "%s ponds; scans: %s (%s µs each), care steps: %s (%s µs each)");
        // advancement, quest
        a.accept("advancements.bettacraft.pond_formed.title", "A Pond of Your Own");
        a.accept("advancements.bettacraft.pond_formed.description", "A pond pump at the edge of water you dug makes it a pond");
        a.accept("quest.bettacraft.pond.title", "A Pond of Your Own");
        a.accept("quest.bettacraft.pond.desc", "Dig a pond, fill it with water and place a pond pump at its edge. As long as it is not joined to a river or the sea and not too big, its water is cared for like a tank: temperature, water, oxygen and the animals in it. Pipes bring filters, heaters and air pumps.");
        // config
        a.accept("bettacraft.configuration.ponds", "Ponds");
        a.accept("bettacraft.configuration.ponds.tooltip", "Ponds: a pond pump at the edge of a water body you dug makes it a pond with the care of a tank");
        a.accept("bettacraft.configuration.maxWaterBlocks", "Largest pond");
        a.accept("bettacraft.configuration.maxWaterBlocks.tooltip", "Most water blocks of a pond (more: the pump says the water is too big and its care rests)");
        a.accept("bettacraft.configuration.rescanTicks", "Scan interval");
        a.accept("bettacraft.configuration.rescanTicks.tooltip", "Ticks between two scans of a pond's water by its pump (a change of its water is noticed within a second anyway)");
        a.accept("bettacraft.configuration.temperatureTauDays", "Thermal inertia of ponds");
        a.accept("bettacraft.configuration.temperatureTauDays.tooltip", "Time constant (in-game days) of the approach of a pond to the temperature of its air and heaters");
        a.accept("bettacraft.configuration.mildTemperature", "Temperature without weather");
        a.accept("bettacraft.configuration.mildTemperature.tooltip", "Water temperature (°C) of every pond while features.ponds.nature is off");
        a.accept("bettacraft.configuration.rainPerDay", "Rain");
        a.accept("bettacraft.configuration.rainPerDay.tooltip", "Percent of the level a day of rain adds to a pond whose every water block is open surface (deeper ponds: less)");
        a.accept("bettacraft.configuration.evaporationPerDay", "Evaporation");
        a.accept("bettacraft.configuration.evaporationPerDay.tooltip", "Percent of the level a sunny day at 25 °C takes from a pond whose every water block is open surface (deeper ponds: less)");
        a.accept("bettacraft.configuration.lowLevelBelow", "Low level");
        a.accept("bettacraft.configuration.lowLevelBelow.tooltip", "Below this level (percent) the water of a pond counts as bad for its animals");
        a.accept("bettacraft.configuration.pumpFilterBlocks", "Pump filter");
        a.accept("bettacraft.configuration.pumpFilterBlocks.tooltip", "Water blocks the pond pump itself keeps clean (multiblock filters on its lines add their capacity)");
        a.accept("bettacraft.configuration.naturalCleaning", "Self-cleaning");
        a.accept("bettacraft.configuration.naturalCleaning.tooltip", "Water blocks each open surface block of a pond keeps clean by itself");
        a.accept("bettacraft.configuration.plantCleaning", "Cleaning by plants");
        a.accept("bettacraft.configuration.plantCleaning.tooltip", "Water blocks each plant in or at a pond keeps clean");
        a.accept("bettacraft.configuration.blocksPerFish", "Water per fish");
        a.accept("bettacraft.configuration.blocksPerFish.tooltip", "Water blocks a pond needs per adult fish (fewer: overcrowded; young fish count by their stage)");
        a.accept("bettacraft.configuration.maxAnimals", "Most animals per pond");
        a.accept("bettacraft.configuration.maxAnimals.tooltip", "Most animals in one pond (no young are born above it)");
    }
}
