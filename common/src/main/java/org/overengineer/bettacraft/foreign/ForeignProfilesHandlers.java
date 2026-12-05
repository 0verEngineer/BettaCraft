package org.overengineer.bettacraft.foreign;

import org.overengineer.bettacraft.platform.event.SubscribeEvent;
import org.overengineer.bettacraft.platform.event.AddReloadListenerEvent;
import static org.overengineer.bettacraft.foreign.ForeignProfiles.*;

/** M52: the game event handlers of {@link ForeignProfiles} (M52: on the common game events, fired by each loader). */
public final class ForeignProfilesHandlers {
    private ForeignProfilesHandlers() {}

    @SubscribeEvent
    static void onAddReloadListeners(AddReloadListenerEvent event) {
        event.addListener(new ForeignProfiles());
    }
}
