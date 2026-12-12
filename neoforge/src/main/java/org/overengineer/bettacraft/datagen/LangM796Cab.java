package org.overengineer.bettacraft.datagen;

import java.util.function.BiConsumer;

/**
 * M79.6 English texts of the cabinet heaters: a cabinet group holds two heaters or coolers per external filter in its cabinets.
 * de_de.json holds the German ones.
 */
final class LangM796Cab {
    private LangM796Cab() {}

    static final String[][] TEXTS = {
            {"gui.bettacraft.cabinet.heaters.no_place", "No free heater place: the cabinets under a tank hold 2 heaters or coolers per external filter (%1$s filter(s): %2$s of %3$s places used)"},
            {"gui.bettacraft.cabinet.heaters.no_filter", "Needs an external filter: the cabinets under a tank hold 2 heaters or coolers per external filter in them"},
            {"jade.bettacraft.cabinet.heater_places", "Heater / cooler places: %1$s/%2$s (2 per external filter)"},
    };

    static void addAll(BiConsumer<String, String> a) {
        for (String[] t : TEXTS) a.accept(t[0], t[1]);
    }
}
