package org.overengineer.bettacraft.villager;

import java.util.ArrayList;
import org.overengineer.bettacraft.platform.event.SubscribeEvent;
import org.overengineer.bettacraft.platform.event.VillagerTradesEvent;
import static org.overengineer.bettacraft.villager.AquaristTrades.*;

/** M52: the game event handlers of {@link AquaristTrades} (M52: on the common game events, fired by each loader). */
public final class AquaristTradesHandlers {
    private AquaristTradesHandlers() {}

    @SubscribeEvent
    public static void onVillagerTrades(VillagerTradesEvent event) {
        if (event.getType() != ModVillagers.AQUARIST.get()) return;
        for (Offer o : all()) event.getTrades().computeIfAbsent(o.level(), k -> new ArrayList<>()).add(o.listing());
    }
}
