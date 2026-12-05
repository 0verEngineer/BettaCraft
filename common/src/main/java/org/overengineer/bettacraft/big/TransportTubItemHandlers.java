package org.overengineer.bettacraft.big;

import net.minecraft.server.level.ServerPlayer;
import org.overengineer.bettacraft.platform.event.SubscribeEvent;
import org.overengineer.bettacraft.platform.event.PlayerTickEvent;
import static org.overengineer.bettacraft.big.TransportTubItem.*;

/** M52: the game event handlers of {@link TransportTubItem} (M52: on the common game events, fired by each loader). */
public final class TransportTubItemHandlers {
    private TransportTubItemHandlers() {}

    @SubscribeEvent
    public static void onPlayerTick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer p) || p.tickCount % 10 != 0) return;
        updateSlowness(p);
    }
}
