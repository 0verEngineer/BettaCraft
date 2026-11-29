package org.overengineer.bettacraft.datagen;

import java.util.function.BiConsumer;

/**
 * M72 (point 10) English texts: ponds are filtered by the multiblock filter, external filters do nothing for them; the six
 * heater slots of the multiblock filter, the pond heater and the pond cooler. The German ones are in de_de.json; edit both.
 */
final class LangM72Pond {
    private LangM72Pond() {}

    static void addAll(BiConsumer<String, String> a) {
        a.accept("item.bettacraft.pond_heater", "Pond Heater");
        a.accept("item.bettacraft.pond_cooler", "Pond Cooler");
        a.accept("tooltip.bettacraft.pond_heater.usage", "Only for the heater slots of a multiblock filter: heats its ponds and tanks");
        a.accept("tooltip.bettacraft.pond_cooler.usage", "Only for the heater slots of a multiblock filter: cools its ponds and tanks");
        a.accept("info.bettacraft.pond_heater", "Heats up to 256 water blocks: four large heaters in one. Too big for a tank or an external filter: it goes into one of the six heater slots of a multiblock filter (right-click a part of the filter with it, or the Heaters button of its screen). The slots work for every pond and tank the filter runs for, shared by their water volume. Four pond heaters keep a pond of 1024 water blocks at its target even in winter.");
        a.accept("info.bettacraft.pond_cooler", "Cools up to 256 water blocks: four large coolers in one. It goes into one of the six heater slots of a multiblock filter and cools the ponds and tanks the filter runs for, shared by their water volume.");
        a.accept("message.bettacraft.pond_heater.slots_only", "Too big for a tank: put it into a heater slot of a multiblock filter");
        a.accept("message.bettacraft.mb_filter.heater_in", "Into the filter's heater slots: %s heating, %s cooling blocks now");
        a.accept("message.bettacraft.mb_filter.heaters_full", "The six heater slots of the filter are full");
        // the filter's screen and its heater menu
        a.accept("gui.bettacraft.mb_filter.heaters_title", "Filter Heaters and Coolers");
        a.accept("gui.bettacraft.mb_filter.heaters_sum", "Heats %s, cools %s water blocks");
        a.accept("gui.bettacraft.mb_filter.heaters_hint", "For every pond and tank of the filter, shared by water volume, while its pump runs. Pond heaters fit only here.");
        a.accept("gui.bettacraft.mb_filter.heaters_button", "Heaters...");
        a.accept("gui.bettacraft.mb_filter.heaters_button_tooltip", "The six heater slots of the filter (any heater or cooler, the pond heater and pond cooler too)");
        a.accept("gui.bettacraft.mb_filter.heaters_none", "No heaters or coolers in the slots");
        a.accept("gui.bettacraft.mb_filter.heaters", "Heaters %s (%s blocks), coolers %s (%s blocks)");
        a.accept("gui.bettacraft.mb_filter.heat_no_power", "Not enough FE for the pond heaters: they stand still");
        a.accept("gui.bettacraft.mb_filter.pond", "Pond at %s: %s %%, cleans %s, heats or cools %s blocks");
        // the pond: log, chat, menu, overlays
        a.accept("log.bettacraft.pond.external_filter", "%s external filter(s) on the lines do nothing for a pond: ponds need a multiblock filter");
        a.accept("message.bettacraft.pond.external_off", "%s external filter(s) on the lines do nothing: ponds need a multiblock filter");
        a.accept("gui.bettacraft.pond.dev.mb_filter", "Multiblock filter (%s chambers): cleans %s water blocks of the pond (%s %% of its flow)");
        a.accept("gui.bettacraft.pond.dev.mb_filter_off", "Multiblock filter (%s chambers) does not run for the pond: %s");
        a.accept("gui.bettacraft.pond.dev.mb_filter_idle", "it starts with its next batch (or it has no power, a redstone signal or its power at 0 %)");
        a.accept("gui.bettacraft.pond.dev.mb_heaters", "Its slots: %s heaters (%s blocks), %s coolers (%s blocks)");
        a.accept("gui.bettacraft.pond.dev.mb_heat_no_power", "Not enough FE in the filter for the pond heaters");
        a.accept("gui.bettacraft.pond.dev.external_off", "%s external filter(s) on the lines: no effect on a pond (use a multiblock filter)");
        a.accept("jade.bettacraft.pond.external_off", "External filters do nothing here (%s): use a multiblock filter");
        a.accept("jade.bettacraft.filter.pond_off", "No effect on the pond: ponds need a multiblock filter");
        a.accept("jade.bettacraft.mb_filter.size", "Multiblock filter: %s chambers, cleans %s water blocks");
        a.accept("jade.bettacraft.mb_filter.heaters", "Heaters %s (%s blocks), coolers %s (%s blocks)");
        a.accept("jade.bettacraft.mb_filter.no_heaters", "No heaters in the slots");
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
        a.accept("quest.bettacraft.pond_heater.desc", "External filters do nothing for a pond: build a multiblock filter next to the pond pump or on its pipes. Its six heater slots take pond heaters (256 water blocks each): four of them keep the biggest pond warm for tropical fish, even in winter.");
    }
}
