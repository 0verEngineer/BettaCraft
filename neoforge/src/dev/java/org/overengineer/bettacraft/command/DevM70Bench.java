package org.overengineer.bettacraft.command;

import net.minecraft.server.MinecraftServer;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import org.overengineer.bettacraft.BettaCraft;
import org.overengineer.bettacraft.tank.TankCare;
import org.overengineer.bettacraft.tank.interior.InteriorRegions;
import org.overengineer.bettacraft.tank.interior.InteriorSnapshots;
import org.overengineer.bettacraft.tank.interior.InteriorSync;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * M70 bench (dev only, {@code gradlew runServer -Pm70bench=<world>}): two seconds after the start every interior region is
 * asked for as a joining player's client would ask for the miniatures of its tanks; every 5 s a line
 * {@code [m70] t=... interior chunks loaded=...} with the background encoding and the care time, then the server stops (its
 * save writes the snapshots, so a second run shows the start from them). M72: {@code -Pm70benchTick} lets the tanks tick (their
 * chunks force-loaded, as with a player next to them), {@code -Pm70benchNoRequest} leaves the miniature requests out (a player
 * who looks at none), every 10 s the interior's tickets by type and its chunk holders ({@link DevChunkStats}). On 26.x the
 * dedicated server pauses after {@code pause-when-empty-seconds} without players: set it to 0 in the run's server.properties.
 */
@EventBusSubscriber(modid = BettaCraft.MOD_ID)
public final class DevM70Bench {
    private static final Logger LOGGER = LoggerFactory.getLogger("bettacraft/m70bench");
    private static final boolean ENABLED = Boolean.getBoolean("bettacraft.m70bench");
    /** M72: force-load the tanks' own chunks (radius 2) so they tick as with a player next to them. */
    private static final boolean TICK_TANKS = Boolean.getBoolean("bettacraft.m70bench.tick");
    /** M72: skip asking for every miniature (only the tanks' own ticking). */
    private static final boolean NO_REQUEST = Boolean.getBoolean("bettacraft.m70bench.norequest");
    /** M72: seconds the bench runs after the encoding drained (default 60). */
    private static final int SECONDS = Integer.getInteger("bettacraft.m70bench.seconds", 60);
    private static int ticks, doneAt = -1, peak;
    private static long care0;
    private static int runs0;

    private DevM70Bench() {}

    @SubscribeEvent
    public static void onTick(ServerTickEvent.Post event) {
        if (!ENABLED) return;
        MinecraftServer server = event.getServer();
        ticks++;
        int loaded = InteriorSync.loadedInteriorChunks(server);
        peak = Math.max(peak, loaded);
        if (ticks == 20 && TICK_TANKS) {
            int forced = 0;
            for (var r : InteriorRegions.get(server).all()) {
                var level = server.getLevel(r.tankDimension());
                if (level == null) continue;
                // 1.21.1: as /forceload (a level without players and without forced chunks stops ticking its block entities)
                level.setChunkForced(r.tankMin().getX() >> 4, r.tankMin().getZ() >> 4, true);
                forced++;
            }
            LOGGER.info("[m70] forced the chunks of {} tanks", forced);
        }
        if (ticks == 40) {
            int regions = InteriorRegions.get(server).count();
            long t0 = System.nanoTime();
            int asked = NO_REQUEST ? 0 : InteriorSync.requestAll(server);
            care0 = TankCare.careNanos;
            runs0 = TankCare.careRuns;
            LOGGER.info("[m70] start: regions={} asked={} from snapshot={} interior chunks loaded={} (ground {} obstacles {} plants {}) request ms={}", regions, asked,
                    InteriorSnapshots.loaded, loaded, org.overengineer.bettacraft.tank.interior.InteriorGround.tickets,
                    org.overengineer.bettacraft.tank.interior.InteriorObstacles.tickets, org.overengineer.bettacraft.plants.InteriorPlants.chunkLoads, String.format(java.util.Locale.ROOT, "%.1f", (System.nanoTime() - t0) / 1e6));
        }
        if (ticks > 40 && ticks % 100 == 0) {
            int runs = TankCare.careRuns - runs0;
            LOGGER.info("[m70] t={}s interior chunks loaded={} peak={} jobs pending={} done={} (for scans {}) tickets={} (ground {} obstacles {} plants {}) encode ms={} care runs={} care ms/run={} mspt={}",
                    ticks / 20, loaded, peak, InteriorSync.pendingJobs(), InteriorSync.jobsDone, InteriorSync.viewEncodes, InteriorSync.jobTickets,
                    org.overengineer.bettacraft.tank.interior.InteriorGround.tickets, org.overengineer.bettacraft.tank.interior.InteriorObstacles.tickets,
                    org.overengineer.bettacraft.plants.InteriorPlants.chunkLoads,
                    String.format(java.util.Locale.ROOT, "%.1f", InteriorSync.jobNanos / 1e6), runs,
                    String.format(java.util.Locale.ROOT, "%.3f", runs == 0 ? 0 : (TankCare.careNanos - care0) / 1e6 / runs),
                    String.format(java.util.Locale.ROOT, "%.2f", server.getAverageTickTimeNanos() / 1e6));
            var interior = org.overengineer.bettacraft.tank.interior.InteriorManager.interiorLevel(server);
            if (interior != null && ticks % 200 == 0) {
                LOGGER.info("[m70] interior tickets {}", DevChunkStats.tickets(interior));
                LOGGER.info("[m70] interior holders {}", DevChunkStats.holders(interior));
            }
        }
        if (ticks > 40 && doneAt < 0 && InteriorSync.pendingJobs() == 0) doneAt = ticks;
        if (doneAt > 0 && ticks == doneAt + SECONDS * 20) {
            LOGGER.info("[m70] end: interior chunks loaded={} peak={} snapshots loaded={} rejected={}", loaded, peak, InteriorSnapshots.loaded, InteriorSnapshots.rejected);
            server.halt(false);
        }
    }
}
