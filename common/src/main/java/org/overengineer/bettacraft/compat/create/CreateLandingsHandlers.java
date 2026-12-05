package org.overengineer.bettacraft.compat.create;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import org.overengineer.bettacraft.platform.event.SubscribeEvent;
import org.overengineer.bettacraft.platform.event.ServerStoppedEvent;
import org.overengineer.bettacraft.platform.event.ServerTickEvent;
import static org.overengineer.bettacraft.compat.create.CreateLandings.*;

/** M52: the game event handlers of {@link CreateLandings} (M52: on the common game events, fired by each loader). */
public final class CreateLandingsHandlers {
    private CreateLandingsHandlers() {}

    @SubscribeEvent
    public static void onServerTick(ServerTickEvent.Post event) {
        if (STOPS.isEmpty()) {
            LANDED.clear();
            MEMBERS.clear();
            return;
        }
        List<Stop> todo = new ArrayList<>(STOPS);
        STOPS.clear();
        try {
            for (Stop s : todo) {
                ServerLevel level = event.getServer().getLevel(s.dim());
                if (level == null || LANDED.contains(s.tank())) continue;
                Entity e = s.contraption();
                if (e == null || !e.isRemoved()) continue;
                Entity.RemovalReason why = e.getRemovalReason();
                Boolean putDown = putDown(e);
                try {
                    if (why == Entity.RemovalReason.DISCARDED && Boolean.TRUE.equals(putDown)) {
                        notPlaced(level, s);
                    } else if (putDown != null && (why == Entity.RemovalReason.KILLED
                            || why == Entity.RemovalReason.DISCARDED && CREATE_OWN.contains(e.getClass().getName()))) {
                        destroyed(level, s);
                    }
                } catch (RuntimeException ex) {
                    LOGGER.error("Could not look after tank {} whose contraption ended", s.tank(), ex);
                }
            }
        } finally {
            LANDED.clear();
            MEMBERS.clear();
        }
    }

    @SubscribeEvent
    public static void onServerStopped(ServerStoppedEvent event) {
        STOPS.clear();
        LANDED.clear();
        MEMBERS.clear();
        CreateCompat.forgetMessages(); // M33 part d
    }
}
