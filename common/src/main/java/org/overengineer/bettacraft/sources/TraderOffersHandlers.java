package org.overengineer.bettacraft.sources;

import org.overengineer.bettacraft.platform.event.SubscribeEvent;
import org.overengineer.bettacraft.platform.event.WandererTradesEvent;
import static org.overengineer.bettacraft.sources.TraderOffers.*;

/** M52: the game event handlers of {@link TraderOffers} (M52: on the common game events, fired by each loader). */
public final class TraderOffersHandlers {
    private TraderOffersHandlers() {}

    @SubscribeEvent
    public static void onWandererTrades(WandererTradesEvent event) {
        for (Offer o : all()) (o.slot() == Slot.USUAL ? event.getGenericTrades() : event.getRareTrades()).add(o.gatedListing());
    }
}
