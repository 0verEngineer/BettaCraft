package org.overengineer.bettacraft.plants.foreign;

import org.overengineer.bettacraft.platform.event.SubscribeEvent;
import org.overengineer.bettacraft.platform.event.AddReloadListenerEvent;
import org.overengineer.bettacraft.platform.event.TagsUpdatedEvent;
import static org.overengineer.bettacraft.plants.foreign.ForeignPlants.*;

/** M52: the game event handlers of {@link ForeignPlants} (M52: on the common game events, fired by each loader). */
public final class ForeignPlantsHandlers {
    private ForeignPlantsHandlers() {}

    @SubscribeEvent
    static void onAddReloadListeners(AddReloadListenerEvent event) {
        event.addListener(new ForeignPlants());
    }

    @SubscribeEvent
    static void onTags(TagsUpdatedEvent event) {
        if (event.getUpdateCause() == TagsUpdatedEvent.UpdateCause.SERVER_DATA_LOAD) changed();
    }
}
