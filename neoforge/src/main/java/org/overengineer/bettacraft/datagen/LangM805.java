package org.overengineer.bettacraft.datagen;

import java.util.function.BiConsumer;

/** M80.5 English texts (the recipe viewers: the fertilizer maker's page). The German ones are in de_de.json; edit both. */
final class LangM805 {
    private LangM805() {}

    static void addAll(BiConsumer<String, String> a) {
        a.accept("jei.bettacraft.fertilizer_maker.water", "%s mB water");
    }
}
