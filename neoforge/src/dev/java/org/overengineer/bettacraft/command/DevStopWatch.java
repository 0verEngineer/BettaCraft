package org.overengineer.bettacraft.command;

import java.lang.management.ManagementFactory;
import java.lang.management.ThreadInfo;
import net.minecraft.server.MinecraftServer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * M75: every dedicated dev server (the server smokes, the upgrade, cross-load, save/load and clean-up runs, the GameTest servers) must stop in bounded
 * time. Minecraft 1.21.1 could hang for good in "Saving worlds" (an outdated chunk unload that queued itself again, see
 * {@code ChunkMapMixin} there; 26.3 compares the save futures itself); a smoke then waited for Gradle's 15 minute limit or forever. When the stop takes longer than
 * {@link #LIMIT_SECONDS} this logs "[smoketest] STOP HUNG" with the stack of every thread and ends the process with exit code 70,
 * so the run fails at once. Development only (shared by both loaders).
 */
public final class DevStopWatch {
    private static final Logger LOGGER = LoggerFactory.getLogger("bettacraft/smoketest");
    static final int LIMIT_SECONDS = Integer.getInteger("bettacraft.stopLimitSeconds", 180);
    private static volatile Thread watch;

    private DevStopWatch() {}

    /** The server begins to stop. */
    public static void stopping(MinecraftServer server) {
        if (!(server.isDedicatedServer() || server instanceof net.minecraft.gametest.framework.GameTestServer) || watch != null) return;
        long start = System.nanoTime();
        Thread t = new Thread(() -> {
            try {
                Thread.sleep(LIMIT_SECONDS * 1000L);
            } catch (InterruptedException e) {
                return; // stopped in time
            }
            LOGGER.error("[smoketest] STOP HUNG: the server did not stop in {} s; threads:", LIMIT_SECONDS);
            for (ThreadInfo i : ManagementFactory.getThreadMXBean().dumpAllThreads(false, false, 64)) {
                StringBuilder b = new StringBuilder("\"").append(i.getThreadName()).append("\" ").append(i.getThreadState());
                for (StackTraceElement e : i.getStackTrace()) b.append("\n    at ").append(e);
                LOGGER.error(b.toString());
            }
            LOGGER.error("[smoketest] STOP HUNG after {} s", (System.nanoTime() - start) / 1_000_000_000L);
            Runtime.getRuntime().halt(70);
        }, "bettacraft-stop-watch");
        t.setDaemon(true);
        watch = t;
        t.start();
    }

    /** The server stopped (its worlds are saved). */
    public static void stopped(MinecraftServer server) {
        Thread t = watch;
        watch = null;
        if (t != null) {
            t.interrupt();
            LOGGER.info("[smoketest] the server stopped in time");
        }
    }
}
