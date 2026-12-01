package org.overengineer.bettacraft.command;

import org.overengineer.bettacraft.update.UpdateCheck;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * M73 server smoke (NeoForge {@code DevSmokeTest}, Fabric {@code FabricDevSmoke}): a dedicated server never asks GitHub for
 * updates (only the client registers the update check): no request was sent and no update check thread exists.
 */
public final class DevSmokeM73 {
    private static final Logger LOGGER = LoggerFactory.getLogger("bettacraft/smoketest");

    private DevSmokeM73() {}

    /** Throws if the server asked GitHub or started an update check. */
    public static void check() {
        int requests = UpdateCheck.githubRequests();
        boolean thread = Thread.getAllStackTraces().keySet().stream().anyMatch(t -> t.getName().equals("BettaCraft-UpdateCheck"));
        if (requests != 0 || thread) throw new IllegalStateException("M73: the dedicated server asked GitHub for updates (" + requests + " requests, thread " + thread + ")");
        LOGGER.info("[smoketest] M73: the dedicated server sent no update request (0 requests, no update check thread)");
    }
}
