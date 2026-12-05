package org.overengineer.bettacraft.genetics;

import net.minecraft.server.level.ServerPlayer;
import org.overengineer.bettacraft.platform.event.SubscribeEvent;
import org.overengineer.bettacraft.platform.event.AddReloadListenerEvent;
import org.overengineer.bettacraft.platform.event.OnDatapackSyncEvent;
import org.overengineer.bettacraft.platform.network.PacketDistributor;
import org.overengineer.bettacraft.network.GeneticsSyncPayload;
import static org.overengineer.bettacraft.genetics.GeneticsReloadListener.*;

/** M52: the game event handlers of {@link GeneticsReloadListener} (M52: on the common game events, fired by each loader). */
public final class GeneticsReloadListenerHandlers {
    private GeneticsReloadListenerHandlers() {}

    @SubscribeEvent
    static void onAddReloadListeners(AddReloadListenerEvent event) {
        event.addListener(new GeneticsReloadListener());
    }

    @SubscribeEvent
    static void onDatapackSync(OnDatapackSyncEvent event) {
        GeneticsSyncPayload p = new GeneticsSyncPayload(GeneticsData.get().toNbt());
        event.getRelevantPlayers().forEach((ServerPlayer sp) -> {
            // fake and GameTest mock players have no channel
            if (org.overengineer.bettacraft.platform.Platform.get().hasChannel(sp, GeneticsSyncPayload.TYPE)) PacketDistributor.sendToPlayer(sp, p);
        });
    }
}
