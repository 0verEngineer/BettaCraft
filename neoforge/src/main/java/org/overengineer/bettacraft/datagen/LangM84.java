package org.overengineer.bettacraft.datagen;

import java.util.function.BiConsumer;

/** M84 English texts: the larva tub without bottles, food sizes, the aquarist's food work and bags, the food bench, the handbook settings. German in {@code de_de.json}. */
final class LangM84 {
    private LangM84() {}

    static void addAll(BiConsumer<String, String> a) {
        a.accept("message.bettacraft.culture.larvae_bottle", "%s bottles of larvae ready: take them with a glass bottle in hand (or put bottles into the tub)");
    }
}
