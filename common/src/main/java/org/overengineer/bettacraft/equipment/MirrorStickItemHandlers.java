package org.overengineer.bettacraft.equipment;

import net.minecraft.server.level.ServerPlayer;
import org.overengineer.bettacraft.platform.event.SubscribeEvent;
import org.overengineer.bettacraft.platform.event.PlayerTickEvent;
import org.overengineer.bettacraft.progression.Progress;
import static org.overengineer.bettacraft.equipment.MirrorStickItem.*;

/** M52: the game event handlers of {@link MirrorStickItem} (M52: on the common game events, fired by each loader). */
public final class MirrorStickItemHandlers {
    private MirrorStickItemHandlers() {}

    @SubscribeEvent
    public static void onPlayerTick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer p) || p.isSpectator()) return;
        if ((p.tickCount + p.getId()) % INTERVAL != 0 || !holds(p)) return;
        int n = flareNear(p.serverLevel(), p);
        if (n > 0) Progress.award(p, Progress.MIRROR);
    }
}
