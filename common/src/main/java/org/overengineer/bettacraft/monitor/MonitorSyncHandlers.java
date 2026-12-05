package org.overengineer.bettacraft.monitor;

import java.util.List;
import java.util.Map;
import net.minecraft.server.level.ServerPlayer;
import org.overengineer.bettacraft.platform.event.SubscribeEvent;
import org.overengineer.bettacraft.platform.event.ServerTickEvent;
import org.overengineer.bettacraft.platform.network.PacketDistributor;
import org.overengineer.bettacraft.network.MonitorDataPayload;
import static org.overengineer.bettacraft.monitor.MonitorSync.*;

/** M52: the game event handlers of {@link MonitorSync} (M52: on the common game events, fired by each loader). */
public final class MonitorSyncHandlers {
    private MonitorSyncHandlers() {}

    @SubscribeEvent
    public static void onServerTick(ServerTickEvent.Post event) {
        if (PENDING.isEmpty()) return;
        for (Map.Entry<ServerPlayer, List<MonitorDataPayload.Entry>> e : PENDING.entrySet()) {
            if (e.getKey().hasDisconnected()) continue;
            List<MonitorDataPayload.Entry> list = e.getValue();
            for (int i = 0; i < list.size(); i += MonitorDataPayload.MAX_ENTRIES) {
                PacketDistributor.sendToPlayer(e.getKey(), new MonitorDataPayload(List.copyOf(list.subList(i, Math.min(list.size(), i + MonitorDataPayload.MAX_ENTRIES)))));
                sentPayloads++;
            }
        }
        PENDING.clear();
    }
}
