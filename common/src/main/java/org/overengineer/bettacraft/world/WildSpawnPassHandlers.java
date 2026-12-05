package org.overengineer.bettacraft.world;

import org.overengineer.bettacraft.config.Features;
import org.overengineer.bettacraft.config.Feature;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.gamerules.GameRules;
import org.overengineer.bettacraft.platform.event.SubscribeEvent;
import org.overengineer.bettacraft.platform.event.LevelTickEvent;
import org.overengineer.bettacraft.tank.interior.InteriorManager;
import static org.overengineer.bettacraft.world.WildSpawnPass.*;

/** M52: the game event handlers of {@link WildSpawnPass} (M52: on the common game events, fired by each loader). */
public final class WildSpawnPassHandlers {
    private WildSpawnPassHandlers() {}

    @SubscribeEvent
    public static void onLevelTick(LevelTickEvent.Post event) {
        if (!(event.getLevel() instanceof ServerLevel level) || !Features.enabled(Feature.WILD_SPAWN_PASS)) return;
        if (InteriorManager.isInterior(level) || !level.getGameRules().get(GameRules.SPAWN_MOBS)) return;
        int every = interval();
        long t = level.getGameTime();
        for (ServerPlayer p : level.players()) {
            if (p.isSpectator() || (t + p.getId()) % every != 0) continue;
            tryFor(level, p.blockPosition(), level.getRandom());
            tryCrittersFor(level, p.blockPosition(), level.getRandom()); // M46: the small animals' own try
            // M31 part b: now and then a turtle on the shore or a tortoise on dry grassland
            org.overengineer.bettacraft.terrarium.HerpSpawns.tryFor(level, p.blockPosition(), level.getRandom(), room(level, p.blockPosition()));
        }
    }
}
