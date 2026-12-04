package org.overengineer.bettacraft.command;

import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.server.ServerStoppingEvent;
import org.overengineer.bettacraft.BettaCraft;

/** The NeoForge events of {@link DevStopWatch} (the class itself is shared with the Fabric dev runs). */
@EventBusSubscriber(modid = BettaCraft.MOD_ID)
final class DevStopWatchNeoForge {
    private DevStopWatchNeoForge() {}

    @SubscribeEvent
    public static void onStopping(ServerStoppingEvent event) {
        DevStopWatch.stopping(event.getServer());
    }

    @SubscribeEvent
    public static void onStopped(ServerStoppedEvent event) {
        DevStopWatch.stopped(event.getServer());
    }
}
