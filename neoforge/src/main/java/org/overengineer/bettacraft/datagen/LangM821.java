package org.overengineer.bettacraft.datagen;

import java.util.function.BiConsumer;

/** M82.1 English texts: the status marks of the animal lists (tooltips). German in {@code de_de.json}. */
final class LangM821 {
    private LangM821() {}

    static void addAll(BiConsumer<String, String> a) {
        a.accept("gui.bettacraft.mark.hungry", "Hungry");
        a.accept("gui.bettacraft.mark.hungry.desc", "A meal is due");
        a.accept("gui.bettacraft.mark.sick", "Sick");
        a.accept("gui.bettacraft.mark.sick.desc", "Needs good conditions to recover");
        a.accept("gui.bettacraft.mark.gravid", "Pregnant / carrying eggs");
        a.accept("gui.bettacraft.mark.gravid.desc", "Young or a clutch are on the way");
        a.accept("gui.bettacraft.mark.stressed", "Stressed");
        a.accept("gui.bettacraft.mark.stressed.desc", "Bad water or climate: check the values");
        a.accept("gui.bettacraft.mark.count", "%s: %s of %s");
    }
}
