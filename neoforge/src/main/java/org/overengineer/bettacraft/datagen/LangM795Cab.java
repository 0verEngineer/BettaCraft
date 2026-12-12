package org.overengineer.bettacraft.datagen;

import java.util.function.BiConsumer;

/**
 * M79.5 English texts of the cabinet group (every cabinet under a tank in one menu, the outlet side per filter, the intake
 * sponge on the next filter of the group). de_de.json holds the German ones.
 */
final class LangM795Cab {
    private LangM795Cab() {}

    static final String[][] TEXTS = {
            {"gui.bettacraft.cabinet.group", "%s Cabinets under the Tank"},
            {"gui.bettacraft.cabinet.select", "Cabinet %1$s (at %2$s %3$s %4$s)"},
            {"gui.bettacraft.cabinet.select.tooltip", "Click: show its filter power, shaft and front at the top."},
            {"gui.bettacraft.cabinet.heaters.tooltip", "Heater or cooler: works on the tank above. The cabinets under a tank hold 2 per external filter in them (%1$s of %2$s places used)"},
            {"gui.bettacraft.cabinet.page.tooltip", "More cabinets: their air pumps, sumps and heaters"},
            {"gui.bettacraft.cabinet.selected", "Cabinet %s"},
            {"gui.bettacraft.cabinet.outlet.of", "Outlet side of the filter in cabinet %s"},
            {"gui.bettacraft.cabinet.outlet.no_filter", "This cabinet has no filter and no air pump: the side counts once one goes in."},
            {"gui.bettacraft.cabinet.no_filters", "No filter in the cabinets yet"},
            {"gui.bettacraft.cabinet.sponges", "Intake sponge: %1$s/%2$s filters protected"},
            {"message.bettacraft.intake_sponge.no_filter", "No filter in these cabinets: put an external filter in first"},
            {"message.bettacraft.intake_sponge.already_all", "Every filter here already has an intake sponge (%1$s/%2$s filters protected)"},
            {"message.bettacraft.intake_sponge.fitted_group", "Intake sponge fitted (%1$s/%2$s filters protected)"},
            {"jade.bettacraft.cabinet.group", "%1$s cabinets under the tank, %2$s filters"},
            {"jade.bettacraft.cabinet.group_sponges", "Intake sponge: %1$s/%2$s filters"},
    };

    static void addAll(BiConsumer<String, String> a) {
        for (String[] t : TEXTS) a.accept(t[0], t[1]);
    }
}
