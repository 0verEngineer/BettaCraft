package org.overengineer.bettacraft.datagen;

import java.util.function.BiConsumer;

/**
 * M79.6 English texts of the culture jars set down on a block (placing, the time left in the tooltip and the overlays).
 * de_de.json holds the German ones.
 */
final class LangM796Cult {
    private LangM796Cult() {}

    static final String[][] TEXTS = {
            {"block.bettacraft.culture_jars", "Culture Jars"},
            {"tooltip.bettacraft.culture.time", "%1$s days (%2$s min)"},
            {"tooltip.bettacraft.culture.left", "Ripe in %s"},
            {"tooltip.bettacraft.culture.ready", "Ripe: turns into its food in an inventory"},
            {"tooltip.bettacraft.culture.ready_light", "Ripe: turns into its food in an inventory with light %s+"},
            {"tooltip.bettacraft.culture.place", "Sneak + right-click on top of a block:"},
            {"tooltip.bettacraft.culture.place2", "puts the jar down (up to %s per block)"},
            {"message.bettacraft.culture_jars.full", "There are already %s jars on this block"},
            {"jade.bettacraft.culture_jars.left", "%1$s: ripe in %2$s"},
            {"jade.bettacraft.culture_jars.ripe", "%s: ripe"},
            {"jade.bettacraft.culture_jars.light", "%1$s: ripe once it has light %2$s+"},
            {"jade.bettacraft.culture_jars.off", "%s: resting (culture jars switched off)"},
            {"advancements.bettacraft.culture_jars.title", "Jar Shelf"},
            {"advancements.bettacraft.culture_jars.description", "Set four culture jars down on one block (sneak + right-click on its top)"},
            {"quest.bettacraft.culture_jars.title", "Jar Shelf"},
            {"quest.bettacraft.culture_jars.desc", "Cultures need not be carried around: sneak and right-click the top of a block to set an infusoria, artemia, rotifer, phytoplankton, green water, cricket or fruit fly culture down. Four fit on one block. They ripen there (the light-needing ones in light), a right-click takes the jar you point at, and a hopper below takes the ripe ones."},
    };

    static void addAll(BiConsumer<String, String> a) {
        for (String[] t : TEXTS) a.accept(t[0], t[1]);
    }
}
