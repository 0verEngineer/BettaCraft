package org.overengineer.bettacraft.datagen;

import java.util.function.BiConsumer;

/**
 * M72 (point 10) English texts: ponds are filtered by the multiblock filter, external filters do nothing for them; the pond
 * heater and the pond cooler (segment blocks of the multiblock filter, at most six per filter). The German ones are in
 * de_de.json; edit both.
 */
final class LangM72Pond {
    private LangM72Pond() {}

    static void addAll(BiConsumer<String, String> a) {
        a.accept("block.bettacraft.pond_heater", "Pond Heater");
        a.accept("block.bettacraft.pond_cooler", "Pond Cooler");
        a.accept("tooltip.bettacraft.pond_heater.usage", "A segment of the multiblock filter (at most %s per filter): heats its ponds and tanks");
        a.accept("tooltip.bettacraft.pond_cooler.usage", "A segment of the multiblock filter (at most %s per filter): cools its ponds and tanks");
        a.accept("info.bettacraft.pond_heater", "Heats up to 256 water blocks: four large heaters in one block. Place it against a multiblock filter like a chamber (touching a chamber, the pump head or another segment). A filter counts at most six pond heaters and coolers together; a seventh does nothing and the filter's screen and the overlays say so. They work for every pond and tank the filter runs for, shared by their water volume, while its pump runs, and take their FE from the pump head. Four pond heaters keep a pond of 1024 water blocks at its target even in winter. Small, medium and large heaters do nothing for a pond.");
        a.accept("info.bettacraft.pond_cooler", "Cools up to 256 water blocks: four large coolers in one block. Place it against a multiblock filter like a chamber; it cools the ponds and tanks the filter runs for, shared by their water volume. At most six pond heaters and coolers count per filter.");
        // the filter's screen
        a.accept("gui.bettacraft.mb_filter.heaters_none", "No pond heater or cooler segments");
        a.accept("gui.bettacraft.mb_filter.heaters", "Pond heaters %s (%s blocks), pond coolers %s (%s blocks)");
        a.accept("gui.bettacraft.mb_filter.segments_ignored", "%s more segment(s) not counted: a filter takes at most %s pond heaters and coolers");
        a.accept("gui.bettacraft.mb_filter.segments_off", "Pond heaters and coolers are switched off (features.ponds.pondHeaters)");
        a.accept("gui.bettacraft.mb_filter.heat_no_power", "Not enough FE for the pond heaters: they stand still");
        a.accept("gui.bettacraft.mb_filter.pond", "Pond %s: %s %%, cleans %s, heats/cools %s");
        // the pond: log, chat, menu, overlays
        a.accept("log.bettacraft.pond.external_filter", "%s external filter(s) on the lines do nothing for a pond: ponds need a multiblock filter");
        a.accept("message.bettacraft.pond.external_off", "%s external filter(s) on the lines do nothing: ponds need a multiblock filter");
        a.accept("gui.bettacraft.pond.dev.mb_filter", "Multiblock filter (%s chambers): cleans %s water blocks of the pond (%s %% of its flow)");
        a.accept("gui.bettacraft.pond.dev.mb_filter_off", "Multiblock filter (%s chambers) does not run for the pond: %s");
        a.accept("gui.bettacraft.pond.dev.mb_filter_idle", "it starts with its next batch (or it has no power, a redstone signal or its power at 0 %)");
        a.accept("gui.bettacraft.pond.dev.mb_heaters", "Its segments: %s pond heaters (%s blocks), %s pond coolers (%s blocks)");
        a.accept("gui.bettacraft.pond.dev.mb_heat_no_power", "Not enough FE in the filter for the pond heaters");
        a.accept("gui.bettacraft.pond.dev.external_off", "%s external filter(s) on the lines: no effect on a pond (use a multiblock filter)");
        a.accept("jade.bettacraft.pond.external_off", "External filters do nothing here (%s): use a multiblock filter");
        a.accept("jade.bettacraft.filter.pond_off", "No effect on the pond: ponds need a multiblock filter");
        a.accept("jade.bettacraft.mb_filter.size", "Multiblock filter: %s chambers, cleans %s water blocks");
        a.accept("jade.bettacraft.mb_filter.heaters", "Pond heaters %s (%s blocks), pond coolers %s (%s blocks)");
        a.accept("jade.bettacraft.mb_filter.no_heaters", "No pond heater or cooler segments");
        a.accept("jade.bettacraft.mb_filter.ignored", "%s segment(s) not counted (at most %s)");
        a.accept("jade.bettacraft.mb_filter.segment_heater", "This segment heats %s water blocks");
        a.accept("jade.bettacraft.mb_filter.segment_cooler", "This segment cools %s water blocks");
        a.accept("jade.bettacraft.mb_filter.segment_ignored", "Not counted: the filter already has %s pond heaters and coolers");
        a.accept("jade.bettacraft.mb_filter.segment_off", "Switched off (features.ponds.pondHeaters)");
        a.accept("jade.bettacraft.mb_filter.segment_alone", "Not on a multiblock filter: place it against a chamber or the pump head");
        a.accept("jade.bettacraft.mb_filter.heat_no_power", "Pond heaters: not enough FE");
        a.accept("jade.bettacraft.mb_filter.ponds", "Runs for %s pond(s)");
        a.accept("jade.bettacraft.mb_filter.pond", "Pond at %s: %s %%, cleans %s, heats %s blocks");
        a.accept("jade.bettacraft.mb_filter.pond_cool", "Pond at %s: %s %%, cleans %s, cools %s blocks");
        a.accept("jade.bettacraft.mb_filter.tanks", "Tanks: %s");
        // config
        a.accept("bettacraft.configuration.multiblockFilterFactor", "Multiblock filter in a pond");
        a.accept("bettacraft.configuration.multiblockFilterFactor.tooltip", "A multiblock filter on the lines of a pond pump keeps this many times its media's water blocks of the pond clean (a pond is stocked thinner than a tank; 3: a full filter of 16 ceramic chambers covers the biggest pond)");
        // quest
        a.accept("quest.bettacraft.pond_heater.title", "A Warm Pond");
        a.accept("quest.bettacraft.pond_heater.desc", "External filters and heaters do nothing for a pond: build a multiblock filter next to the pond pump or on its pipes and put pond heaters against it (256 water blocks each, at most six per filter): four of them keep the biggest pond warm for tropical fish, even in winter.");
    }
}
