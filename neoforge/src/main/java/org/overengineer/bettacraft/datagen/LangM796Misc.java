package org.overengineer.bettacraft.datagen;

import java.util.function.BiConsumer;

/**
 * M79.6 English texts: the client option for the minimum render distance of small animals and the question before an
 * empty bucket takes the last water of a tank. de_de.json holds the German ones.
 */
final class LangM796Misc {
    private LangM796Misc() {}

    static final String[][] TEXTS = {
            {"bettacraft.configuration.smallAnimalRenderDistance", "Small animals visible up to"},
            {"bettacraft.configuration.smallAnimalRenderDistance.tooltip", "Minimum distance (blocks) up to which small animals such as fry are drawn, "
                    + "times the entity distance of the video settings. 0 = vanilla (tiny animals vanish after a few blocks)"},
            {"message.bettacraft.tank.last_water", "Taking %1$s out would scoop the last water of the tank, %2$s other animals would be left dry"},
            {"gui.bettacraft.last_water.title", "Take the last water?"},
            {"gui.bettacraft.last_water.text", "Taking %1$s out scoops the last water of the tank (an empty bucket takes 1000 mB with it): %2$s other "
                    + "animals stay behind without water. A bucket of water takes it out without the tank's water."},
            {"gui.bettacraft.last_water.confirm", "Take it out"},
    };

    static void addAll(BiConsumer<String, String> a) {
        for (String[] t : TEXTS) a.accept(t[0], t[1]);
    }
}
