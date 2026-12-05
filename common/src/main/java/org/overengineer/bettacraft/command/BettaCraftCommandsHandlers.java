package org.overengineer.bettacraft.command;

import org.overengineer.bettacraft.platform.event.SubscribeEvent;
import org.overengineer.bettacraft.platform.event.RegisterCommandsEvent;
import static org.overengineer.bettacraft.command.BettaCraftCommands.*;

/** M52: the game event handlers of {@link BettaCraftCommands} (M52: on the common game events, fired by each loader). */
public final class BettaCraftCommandsHandlers {
    private BettaCraftCommandsHandlers() {}

    @SubscribeEvent
    public static void onRegister(RegisterCommandsEvent event) {
        register(event.getDispatcher());
    }
}
