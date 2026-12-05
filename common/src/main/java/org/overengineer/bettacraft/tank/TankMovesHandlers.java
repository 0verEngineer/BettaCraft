package org.overengineer.bettacraft.tank;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.server.level.ServerLevel;
import org.overengineer.bettacraft.platform.event.SubscribeEvent;
import org.overengineer.bettacraft.platform.event.ServerStoppedEvent;
import org.overengineer.bettacraft.platform.event.ServerTickEvent;
import static org.overengineer.bettacraft.tank.TankMoves.*;

/** M52: the game event handlers of {@link TankMoves} (M52: on the common game events, fired by each loader). */
public final class TankMovesHandlers {
    private TankMovesHandlers() {}

    @SubscribeEvent
    public static void onServerTick(ServerTickEvent.Post event) {
        if (LIFTS.isEmpty()) return;
        List<Lift> todo = new ArrayList<>(LIFTS);
        LIFTS.clear();
        Map<String, List<Lift>> byTank = new HashMap<>();
        for (Lift l : todo) byTank.computeIfAbsent(l.dim().identifier() + "|" + l.tank(), k -> new ArrayList<>()).add(l);
        for (List<Lift> group : byTank.values()) {
            ServerLevel level = event.getServer().getLevel(group.getFirst().dim());
            if (level == null) continue;
            try {
                settle(level, group);
            } catch (RuntimeException ex) {
                LOGGER.error("Could not tidy up after a tank left on a contraption", ex);
            }
        }
    }

    @SubscribeEvent
    public static void onServerStopped(ServerStoppedEvent event) {
        LIFTS.clear();
        TRAVELLING_REGIONS.clear();
    }
}
