package org.overengineer.bettacraft.villager;

import org.overengineer.bettacraft.platform.event.SubscribeEvent;
import org.overengineer.bettacraft.platform.event.AddReloadListenerEvent;
import static org.overengineer.bettacraft.villager.AquaristPrices.*;

/** M52: the game event handlers of {@link AquaristPrices} (M52: on the common game events, fired by each loader). */
public final class AquaristPricesHandlers {
    private AquaristPricesHandlers() {}

    @SubscribeEvent
    static void onAddReloadListeners(AddReloadListenerEvent event) {
        event.addListener(new Listener());
    }
}
