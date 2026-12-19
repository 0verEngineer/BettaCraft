package org.overengineer.bettacraft.tank.interior;

import it.unimi.dsi.fastutil.ints.Int2ObjectLinkedOpenHashMap;
import it.unimi.dsi.fastutil.ints.Int2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.ints.IntSet;
import it.unimi.dsi.fastutil.longs.Long2IntOpenHashMap;
import it.unimi.dsi.fastutil.longs.LongArrayList;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.TicketType;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.LevelChunkSection;
import org.overengineer.bettacraft.platform.network.PacketDistributor;
import org.overengineer.bettacraft.config.ServerConfig;
import org.overengineer.bettacraft.network.InteriorDataPayload;
import org.overengineer.bettacraft.network.InteriorDeltaPayload;
import org.overengineer.bettacraft.network.InteriorRequestPayload;
import org.overengineer.bettacraft.tank.TankBlockEntity;
import org.overengineer.bettacraft.tank.TankMultiblock;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Server side of the miniature sync (PLAN 7.4).
 * <ul>
 *     <li>Full sync: all non-air blocks of a region (palette sections), cached per version, sent on request.</li>
 *     <li>Delta sync (M3): every block change in the interior marks its 16^3 section dirty ({@link #onBlockUpdated},
 *     hooked into {@code ServerLevel#sendBlockUpdated}); every 5 ticks only the dirty sections are re-encoded and
 *     pushed to players near the tank as a delta from version n to n+1. Clients that miss a version request a full
 *     resync.</li>
 *     <li>The render limit ({@code interior.maxRenderedBlocks}) is enforced on the full sync (truncation); a delta that
 *     would exceed it falls back to a full sync.</li>
 *     <li>M70 (S1): the full encoding of every region is kept on disk ({@link InteriorSnapshots}) and read when the region is
 *     first needed after a start, so a joining player's requests load no interior chunk. Without a snapshot (old worlds, the
 *     first start, a region that changed and was not encoded again) the region is encoded in the background: its chunk
 *     columns are loaded with own short tickets (a window of {@link #WINDOW} at a time), encoded within a time budget per
 *     tick and let go at once ({@link #tickJobs}); the players who asked get it when it is done. A region that changed is
 *     encoded again in the background a while later ({@link #REFRESH_TICKS}), so the next save can write its snapshot.</li>
 * </ul>
 */
public final class InteriorSync {
    private static final Logger LOGGER = LoggerFactory.getLogger("bettacraft/interior-sync");
    /** More dirty sections than this in one flush: send the region in full instead. */
    static final int MAX_DELTA_SECTIONS = 96;
    /** M17: ticks between two full sends a client may ask for (per player and region). */
    public static final int REQUEST_COOLDOWN = 40;

    private record Encoded(int version, List<byte[]> parts, InteriorSnapshot.Stats stats, boolean truncated, Long2IntOpenHashMap crcs) {}

    /** M70: own tickets of the background encoding (released right after a column is encoded; the lifespan only in case). */
    public static final TicketType<ChunkPos> ENCODE_TICKET = TicketType.create("bettacraft_miniature", java.util.Comparator.comparingLong(ChunkPos::toLong), 100);
    /** M70: chunk columns holding a ticket of the background encoding at once (all regions together). */
    static final int WINDOW = 48;
    /**
     * M76: the tickets of a job are added again this often (below the lifespan of {@link #ENCODE_TICKET}): a job that waited
     * longer than the lifespan (another region held the time budget) kept dead tickets, its chunks unloaded, and the window of
     * all regions filled up with them until no miniature was encoded any more.
     */
    static final int RENEW_TICKS = 50;
    /** M76: renewals of encode tickets so far (tests). */
    public static volatile int ticketRenewals;
    /** M76: GameTests hold the encoding of the jobs (their tickets go on) to see the tickets renewed. */
    public static volatile boolean holdJobsForTests;

    /** M70: main-thread time per tick for the background encoding. */
    static final long BUDGET_NANOS = 3_000_000L;
    /** M70: a region that changed is encoded again (for its snapshot) this many ticks after its last change. */
    static final int REFRESH_TICKS = 1200;
    /** M70: at most this many regions encoded again for their snapshots at once. */
    static final int REFRESH_JOBS = 4;

    /** Per-region sync state. */
    private static final class State {
        int version = 1;
        boolean all;
        final LongOpenHashSet dirty = new LongOpenHashSet();
        /** Non-air blocks per section key (valid after the first full encode). */
        final Long2IntOpenHashMap counts = new Long2IntOpenHashMap();
        boolean countsValid;
        boolean truncated;
        Encoded cache;
        /** M17: game time of the last full send per player that asked for it (requests are rate-limited). */
        final it.unimi.dsi.fastutil.objects.Object2LongOpenHashMap<UUID> lastRequested = new it.unimi.dsi.fastutil.objects.Object2LongOpenHashMap<>();
        /** M70: the version of this region's snapshot on disk (-1: none or not current). */
        int diskVersion = -1;
        /** M70: the state came from the snapshot on disk and nothing changed since (loaded chunks are checked against it). */
        boolean fromDisk;
        /** M70: server tick when the region is encoded again in the background for its snapshot (-1: not due). */
        long refreshAt = -1;
        /** M80.1: the hash of the ribbon plants last sent to the viewers ({@link #sendRibbons}). */
        int ribbonHash = Integer.MIN_VALUE;

        int total() {
            int t = 0;
            for (int v : counts.values()) t += v;
            return t;
        }
    }

    /** M70: a background encoding of one region (S1-C). */
    private static final class Job {
        final int regionId;
        int version;
        final LongArrayList columns = new LongArrayList();
        final LongOpenHashSet ticketed = new LongOpenHashSet();
        /** M76: server tick of the last renewal of {@link #ticketed} (-1: not yet). */
        int renewedAt = -1;
        final LinkedHashSet<UUID> players = new LinkedHashSet<>();
        InteriorSnapshot snap = new InteriorSnapshot();
        Long2IntOpenHashMap counts = new Long2IntOpenHashMap();
        int next;
        boolean truncated;
        long mainNanos;
        final long startNanos = System.nanoTime();

        Job(InteriorRegion r, int version) {
            this.regionId = r.id();
            this.version = version;
            int x0 = r.originX(), z0 = r.originZ(), x1 = x0 + r.sizeX() - 1, z1 = z0 + r.sizeZ() - 1;
            // the order of the synchronous encoding (the parts come out the same)
            for (int cx = x0 >> 4; cx <= x1 >> 4; cx++)
                for (int cz = z0 >> 4; cz <= z1 >> 4; cz++) columns.add(ChunkPos.asLong(cx, cz));
        }

        void restart(int version) {
            this.version = version;
            snap = new InteriorSnapshot();
            counts = new Long2IntOpenHashMap();
            next = 0;
            truncated = false;
        }
    }

    private static final Int2ObjectOpenHashMap<State> STATES = new Int2ObjectOpenHashMap<>();
    private static final Int2ObjectLinkedOpenHashMap<Job> JOBS = new Int2ObjectLinkedOpenHashMap<>();
    /** Bytes of the last delta / full sync sent (bench, menu). */
    public static volatile int lastDeltaBytes, lastFullBytes;
    /** Full sends to single players so far (M17 tests of the request limit). */
    public static volatile int fullSends;
    /** M70: regions encoded in the background, their columns, the columns that needed a ticket (tests, the bench log). */
    public static volatile int jobsDone, jobColumns, jobTickets;
    /** M70: main-thread nanoseconds of the background encoding so far. */
    public static volatile long jobNanos;
    /** M70: chunks checked against a snapshot, and how many did not match (tests). */
    public static volatile int crossChecks, crossMismatches;

    private InteriorSync() {}

    /** M53c: the last version of a forgotten region (its id is handed out again: the clients' old copy must not count). */
    private static final it.unimi.dsi.fastutil.ints.Int2IntOpenHashMap LAST_VERSION = new it.unimi.dsi.fastutil.ints.Int2IntOpenHashMap();

    private static State state(int regionId) {
        return STATES.computeIfAbsent(regionId, k -> fresh(regionId));
    }

    private static State fresh(int regionId) {
        State st = new State();
        st.version = LAST_VERSION.getOrDefault(regionId, 0) + 1;
        return st;
    }

    /** M70: the region's state; a new one starts from the region's snapshot on disk if there is a current one. */
    private static State state(MinecraftServer server, InteriorRegion r) {
        State st = STATES.get(r.id());
        if (st != null) return st;
        st = fresh(r.id());
        InteriorSnapshots.Data d = LAST_VERSION.containsKey(r.id()) ? null : InteriorSnapshots.load(server, r);
        if (d != null) {
            st.version = d.version();
            st.counts.putAll(d.counts());
            st.countsValid = true;
            st.truncated = d.truncated();
            int bytes = 0, nonAir = 0;
            for (byte[] p : d.parts()) bytes += p.length;
            for (int v : d.counts().values()) nonAir += v;
            st.cache = new Encoded(d.version(), d.parts(), new InteriorSnapshot.Stats(d.crcs().size(), nonAir, bytes, 0), d.truncated(), d.crcs());
            st.diskVersion = d.version();
            st.fromDisk = true;
        }
        STATES.put(r.id(), st);
        return st;
    }

    /** Whole region changed (merge, split, bulk writes, commands). */
    public static void markAllDirty(int regionId) {
        if (regionId >= 0) {
            State st = state(regionId);
            touch(regionId);
            st.all = true;
            st.fromDisk = false;
            InteriorObstacles.forget(regionId);
            InteriorGround.forget(regionId);
        }
    }

    /** Kept for callers of the M0 API: resends the whole region. */
    public static void markDirty(int regionId) {
        markAllDirty(regionId);
    }

    public static void forget(int regionId) {
        State old = STATES.remove(regionId);
        if (old != null) LAST_VERSION.put(regionId, Math.max(old.version, LAST_VERSION.getOrDefault(regionId, 0)));
        Job job = JOBS.remove(regionId);
        if (job != null) job.ticketed.clear(); // their lifespan runs out
        InteriorSnapshots.drop(regionId);
        InteriorObstacles.forget(regionId);
        InteriorGround.forget(regionId);
    }

    public static void clearAll() {
        CHANGES.clear();
        VIEWS.clear();
        STATES.clear();
        LAST_VERSION.clear();
        JOBS.clear(); // the tickets went with the level
        stopping = false;
    }

    /** M72: the server is stopping: no background encoding is started or continued any more. */
    private static volatile boolean stopping;

    /**
     * M72: the server stops (before it saves the worlds and drops every chunk ticket). The interior chunks still loading
     * (a background encoding's window, a preparation, a scan's ticket) are waited for, then the encodings are dropped with
     * their tickets, so the stop saves finished chunks. M75: the hang of Minecraft 1.21.1 in its stop loop that this was
     * first meant to avoid (an outdated unload task of a chunk holder that a generation under way claims, queued again and
     * again by {@code ChunkMap.scheduleUnload}) is fixed where it happens ({@code ChunkMapMixin}): this wait only covered the
     * holders near the regions, not those a generation claims further out or in other dimensions.
     */
    public static void onServerStopping(MinecraftServer server) {
        stopping = true;
        ServerLevel in = InteriorManager.interiorLevel(server);
        if (in == null) {
            JOBS.clear();
            return;
        }
        long t0 = System.nanoTime();
        int[] waited = awaitChunkWork(server, 30_000);
        for (Job job : JOBS.values()) releaseAll(job, in);
        JOBS.clear();
        if (waited[0] > 0 || waited[1] > 0) {
            LOGGER.info("[m72] server stopping: waited {} ms for {} interior chunks still loading{}", (System.nanoTime() - t0) / 1_000_000, waited[0],
                    waited[1] > 0 ? " (" + waited[1] + " not ready after the limit)" : "");
        }
    }

    /**
     * M72: runs the interior level's chunk tasks on this (the server) thread until every chunk holder around the regions is
     * ready for saving (no load or generation under way that references it), at most {@code limitMs}. Returns the holders
     * that were not ready at first and those still not ready at the end.
     */
    public static int[] awaitChunkWork(MinecraftServer server, long limitMs) {
        ServerLevel in = InteriorManager.interiorLevel(server);
        if (in == null) return new int[]{0, 0};
        var map = in.getChunkSource().chunkMap;
        int reach = net.minecraft.server.level.ChunkLevel.RADIUS_AROUND_FULL_CHUNK + 1;
        LongOpenHashSet seen = new LongOpenHashSet();
        List<net.minecraft.server.level.ChunkHolder> waiting = new ArrayList<>();
        for (InteriorRegion r : InteriorRegions.get(server).all()) {
            int x0 = ((r.originX() - 1) >> 4) - reach, x1 = ((r.originX() + r.sizeX()) >> 4) + reach;
            int z0 = ((r.originZ() - 1) >> 4) - reach, z1 = ((r.originZ() + r.sizeZ()) >> 4) + reach;
            for (int cx = x0; cx <= x1; cx++) {
                for (int cz = z0; cz <= z1; cz++) {
                    long c = ChunkPos.asLong(cx, cz);
                    if (!seen.add(c)) continue;
                    var holder = map.getVisibleChunkIfPresent(c);
                    if (holder != null && !holder.isReadyForSaving()) waiting.add(holder);
                }
            }
        }
        int first = waiting.size();
        long deadline = System.nanoTime() + limitMs * 1_000_000L;
        while (!waiting.isEmpty() && System.nanoTime() < deadline) {
            if (!in.getChunkSource().pollTask()) java.util.concurrent.locks.LockSupport.parkNanos(200_000L);
            waiting.removeIf(net.minecraft.server.level.ChunkHolder::isReadyForSaving);
        }
        if (!waiting.isEmpty()) LOGGER.warn("[m72] {} interior chunk holders still not ready for saving after {} ms (first {})", waiting.size(), limitMs, waiting.get(0).getPos());
        return new int[]{first, waiting.size()};
    }

    /** M17: a player logged out: forget their request times. */
    public static void forgetPlayer(UUID player) {
        for (State st : STATES.values()) st.lastRequested.removeLong(player);
    }

    public static int version(int regionId) {
        State s = STATES.get(regionId);
        return s == null ? 1 : s.version;
    }

    /** Non-air blocks synced for the region (-1 if not encoded yet) and whether the render limit cut it off. */
    public static int syncedBlocks(int regionId) {
        State s = STATES.get(regionId);
        return s == null || !s.countsValid ? -1 : s.total();
    }

    public static boolean truncated(int regionId) {
        State s = STATES.get(regionId);
        return s != null && s.truncated;
    }

    /** M70: whether the region's current encoding came from its snapshot on disk (tests). */
    public static boolean fromDisk(int regionId) {
        State s = STATES.get(regionId);
        return s != null && s.fromDisk && s.cache != null && s.cache.version == s.version;
    }

    /** M70: whether the region has a current encoding in memory (tests). */
    public static boolean encoded(int regionId) {
        State s = STATES.get(regionId);
        return s != null && s.cache != null && s.cache.version == s.version && !s.all && s.dirty.isEmpty();
    }

    /** M70: the version of the region's snapshot on disk, -1 if none is current (tests). */
    public static int diskVersion(int regionId) {
        State s = STATES.get(regionId);
        return s == null ? -1 : s.diskVersion;
    }

    /** M70 (S3): a counter per region id that goes up with every change of its interior blocks (scan caches compare it). */
    private static final it.unimi.dsi.fastutil.ints.Int2IntOpenHashMap CHANGES = new it.unimi.dsi.fastutil.ints.Int2IntOpenHashMap();

    private static void touch(int regionId) {
        CHANGES.addTo(regionId, 1);
    }

    /** M70 (S3): the change counter of the region's interior blocks (equal: nothing in it changed since). */
    public static int changes(int regionId) {
        return CHANGES.get(regionId);
    }

    static long sectionKey(int sx, int sy, int sz) {
        return SectionPos.asLong(sx, sy, sz);
    }

    /** Hook from {@code ServerLevel#sendBlockUpdated}: a block of the interior dimension changed. */
    public static void onBlockUpdated(ServerLevel level, BlockPos pos, BlockState oldState, BlockState newState) {
        if (!InteriorManager.isInterior(level)) return;
        int id = InteriorRegion.idAt(pos.getX(), pos.getZ());
        InteriorRegion r = InteriorRegions.get(level.getServer()).get(id);
        if (r == null || !r.built()) return;
        int sx = (pos.getX() >> 4) - (r.originX() >> 4), sz = (pos.getZ() >> 4) - (r.originZ() >> 4);
        // M80.4: a floor block (the bottom floor, or the floor under an overhang, which lies inside the interior volume)
        boolean floor = r.isFloorAt(pos);
        if (!floor && r.containsInterior(pos)) {
            if (oldState == newState) return;
            State st = state(level.getServer(), r);
            st.dirty.add(sectionKey(sx, pos.getY() >> 4, sz));
            st.fromDisk = false;
            touch(id);
            r.equipment().onChange(r.localX(pos.getX()), r.localY(pos.getY()), r.localZ(pos.getZ()), oldState, newState);
            org.overengineer.bettacraft.tank.TankAeration.onInteriorBlockChanged(id, oldState, newState); // M79.5
            InteriorObstacles.invalidate(id, r.localX(pos.getX()), r.localY(pos.getY()), r.localZ(pos.getZ()));
            InteriorGround.invalidate(id, r.localX(pos.getX()), r.localZ(pos.getZ())); // M14: where the small animals walk
            // M13: the root of an aquarium plant vanished (not by a player breaking it): forget the plant
            if (oldState.getBlock() instanceof org.overengineer.bettacraft.plants.AquaticPlantBlock
                    && oldState.getValue(org.overengineer.bettacraft.plants.AquaticPlantBlock.PART).ordinal() <= org.overengineer.bettacraft.plants.PlantPart.ROOT.ordinal()
                    && newState.getBlock() != oldState.getBlock()) {
                org.overengineer.bettacraft.plants.InteriorPlants.onRootGone(r, r.localX(pos.getX()), r.localY(pos.getY()), r.localZ(pos.getZ()));
            }
            InteriorRegions.get(level.getServer()).setDirty();
        } else if (floor) {
            State st = state(level.getServer(), r);
            st.dirty.add(sectionKey(sx, InteriorSnapshot.floorSectionY(pos.getY()), sz));
            st.fromDisk = false;
            touch(id);
            if (pos.getY() != InteriorRegion.FLOOR_Y) { // the ground of the small animals on the terrace
                InteriorObstacles.invalidate(id, r.localX(pos.getX()), r.localY(pos.getY()), r.localZ(pos.getZ()));
                InteriorGround.invalidate(id, r.localX(pos.getX()), r.localZ(pos.getZ()));
            }
            if (Substrate.isFloor(oldState) && Substrate.isFloor(newState)) {
                boolean was = oldState.getValue(InteriorFloorBlock.SUBSTRATE), is = newState.getValue(InteriorFloorBlock.SUBSTRATE);
                if (was != is) {
                    r.equipment().substrate += is ? 1 : -1;
                    InteriorRegions.get(level.getServer()).setDirty();
                }
            }
        }
    }

    /** Hook from {@code ServerLevel#sendBlockUpdated} with an unchanged state: block entity data changed (floor substrate). */
    public static void onBlockEntityUpdated(ServerLevel level, BlockPos pos) {
        if (!InteriorManager.isInterior(level)) return;
        int id = InteriorRegion.idAt(pos.getX(), pos.getZ());
        InteriorRegion r = InteriorRegions.get(level.getServer()).get(id);
        if (r == null || !r.built() || !r.isFloorAt(pos)) return; // M80.4: any floor layer
        State st = state(level.getServer(), r);
        st.dirty.add(sectionKey((pos.getX() >> 4) - (r.originX() >> 4), InteriorSnapshot.floorSectionY(pos.getY()), (pos.getZ() >> 4) - (r.originZ() >> 4)));
        st.fromDisk = false;
        touch(id);
    }

    /** Encodes the full region now (as a first client request would, but on the spot); used by tests and the bench. */
    public static int prepareFull(MinecraftServer server, int regionId) {
        InteriorRegion r = InteriorRegions.get(server).get(regionId);
        if (r == null) return -1;
        State st = state(server, r);
        Job job = JOBS.remove(regionId);
        ServerLevel in = InteriorManager.interiorLevel(server);
        if (job != null && in != null) releaseAll(job, in);
        if (st.all || !st.dirty.isEmpty()) full(st);
        if (st.cache == null || st.cache.version != st.version) encodeNow(server, r, st);
        return st.cache == null ? -1 : st.cache.stats().bytes();
    }

    /** Called every few server ticks: push changes to nearby players (delta if possible). */
    public static void flush(MinecraftServer server) {
        if (STATES.isEmpty()) return;
        ServerLevel interior = InteriorManager.interiorLevel(server);
        for (var e : STATES.int2ObjectEntrySet()) {
            State st = e.getValue();
            if (!st.all && st.dirty.isEmpty()) continue;
            InteriorRegion r = InteriorRegions.get(server).get(e.getIntKey());
            if (r == null || interior == null) {
                st.dirty.clear();
                st.all = false;
                continue;
            }
            List<ServerPlayer> viewers = viewers(server, r);
            sendRibbons(r, st, viewers, false); // M80.1: before the blocks (a grown plant comes with its new blocks)
            st.fromDisk = false;
            st.refreshAt = server.getTickCount() + REFRESH_TICKS;
            Job job = JOBS.get(e.getIntKey());
            if (job != null) {
                // M70: the region is being encoded: a rebuilt region starts over, other changes wait for it (then a delta)
                if (st.all) {
                    full(st);
                    for (ServerPlayer p : viewers) job.players.add(p.getUUID());
                }
                continue;
            }
            if (st.all || !st.countsValid || st.dirty.size() > MAX_DELTA_SECTIONS) {
                full(st);
            } else if (!delta(interior, r, st, viewers)) {
                full(st);
            } else {
                continue;
            }
            for (ServerPlayer p : viewers) send(server, r, p);
        }
    }

    private static void full(State st) {
        st.version++;
        st.cache = null;
        st.all = false;
        st.dirty.clear();
    }

    /** Encodes and sends the dirty sections. False if a full sync is needed instead. */
    private static boolean delta(ServerLevel interior, InteriorRegion r, State st, List<ServerPlayer> viewers) {
        int limit = ServerConfig.getOr(ServerConfig.INTERIOR_MAX_RENDERED_BLOCKS, 262144);
        if (st.truncated) return false;
        InteriorSnapshot snap = new InteriorSnapshot();
        Long2IntOpenHashMap newCounts = new Long2IntOpenHashMap();
        BlockState[] buf = new BlockState[InteriorSnapshot.SECTION_VOLUME];
        for (long key : st.dirty) {
            int sx = SectionPos.x(key), sy = SectionPos.y(key), sz = SectionPos.z(key);
            int before = snap.nonAir();
            encodeSection(interior, r, sx, sy, sz, buf, snap, true);
            newCounts.put(key, snap.nonAir() - before);
        }
        int total = st.total();
        for (var c : newCounts.long2IntEntrySet()) total += c.getIntValue() - st.counts.get(c.getLongKey());
        if (total > limit) return false;
        byte[] data = snap.bytes();
        if (data.length > InteriorDataPayload.MAX_PART_BYTES) return false;
        for (var c : newCounts.long2IntEntrySet()) {
            if (c.getIntValue() == 0) st.counts.remove(c.getLongKey());
            else st.counts.put(c.getLongKey(), c.getIntValue());
        }
        int from = st.version;
        st.version++;
        st.cache = null;
        st.dirty.clear();
        lastDeltaBytes = data.length;
        InteriorDeltaPayload payload = new InteriorDeltaPayload(r.id(), from, st.version, data);
        for (ServerPlayer p : viewers) PacketDistributor.sendToPlayer(p, payload);
        if (org.overengineer.bettacraft.debug.LogArea.NETWORK.debug) org.overengineer.bettacraft.debug.LogArea.NETWORK.debug("Delta region {} v{}->v{}: {} sections, {} bytes, {} viewers", r.id(), from, st.version, newCounts.size(), data.length, viewers.size());
        return true;
    }

    private static List<ServerPlayer> viewers(MinecraftServer server, InteriorRegion r) {
        List<ServerPlayer> out = new ArrayList<>();
        ServerLevel tankLevel = server.getLevel(r.tankDimension());
        if (tankLevel == null) return out;
        double range = ServerConfig.getOr(ServerConfig.INTERIOR_SYNC_RANGE, 96);
        for (ServerPlayer p : tankLevel.players()) {
            // players without our channel (e.g. vanilla clients on a server that allows them, test players) get nothing
            if (p.blockPosition().distSqr(r.tankMin()) <= range * range && org.overengineer.bettacraft.platform.Platform.get().hasChannel(p, InteriorDataPayload.TYPE)) out.add(p);
        }
        return out;
    }

    public static void handleRequest(ServerPlayer player, InteriorRequestPayload req) {
        MinecraftServer server = player.server;
        InteriorRegion r = InteriorRegions.get(server).get(req.regionId());
        if (r == null || !r.built() || player.level().dimension() != r.tankDimension()) return;
        double range = ServerConfig.getOr(ServerConfig.INTERIOR_SYNC_RANGE, 96) + 32;
        // M32 part b: the miniature of a tank travelling on a contraption or an airship
        if (!org.overengineer.bettacraft.tank.TankMoves.travellingRegionNear(player, r.id(), req.controller(), range)) {
            if (player.blockPosition().distSqr(req.controller()) > range * range) return;
            // M17: never load a chunk for a client request (getBlockEntity loads it synchronously on the server)
            if (!player.level().isLoaded(req.controller())) return;
            TankBlockEntity c = TankMultiblock.getController(player.level(), req.controller());
            if (c == null || c.getTank().regionId() != r.id()) return;
        }
        State st = state(server, r);
        if (req.knownVersion() == st.version && !st.all && st.dirty.isEmpty()) return;
        // M17: one full send per player and region per REQUEST_COOLDOWN ticks; a client asking again and again (or with a
        // made-up version) cannot make the server send megabytes every tick. Changes still arrive through flush().
        // M67.5: in real time (ticks of 50 ms), not game time: with the ticks frozen (/tick freeze, the dev tour) the game time stands
        // still and a region the client had dropped and asked for again was never sent (its miniature stayed away)
        long now = System.nanoTime() / 50_000_000L;
        long last = st.lastRequested.getOrDefault(player.getUUID(), Long.MIN_VALUE);
        if (last != Long.MIN_VALUE && now - last >= 0 && now - last < REQUEST_COOLDOWN) return;
        st.lastRequested.put(player.getUUID(), now);
        send(server, r, player);
    }

    private static void send(MinecraftServer server, InteriorRegion r, @javax.annotation.Nullable ServerPlayer player) {
        State st = state(server, r);
        Encoded e = st.cache;
        if (e == null || e.version != st.version) {
            if (InteriorSnapshots.enabled() && !loadedSmall(server, r)) {
                // M70 (S1-C): in the background, the player gets it when it is done
                Job job = enqueue(r, st);
                if (player != null) job.players.add(player.getUUID());
                return;
            }
            e = encodeNow(server, r, st);
            if (e == null) return;
        }
        if (player != null) sendParts(r, e, player);
    }

    /** M70: columns of a region that is encoded on the spot when all its chunks are loaded anyway (no chunk is loaded for it). */
    static final int SMALL_COLUMNS = 64;
    /** M70 tests: every encoding without a snapshot goes through the background, also of small loaded regions. */
    private static boolean background;

    public static void backgroundForTests(boolean on) {
        background = on;
    }

    /** M70: whether the region is small and every chunk of it is loaded (then it is encoded at once, without loading anything). */
    private static boolean loadedSmall(MinecraftServer server, InteriorRegion r) {
        ServerLevel in = InteriorManager.interiorLevel(server);
        if (in == null || background) return false;
        int x0 = r.originX() >> 4, z0 = r.originZ() >> 4, x1 = (r.originX() + r.sizeX() - 1) >> 4, z1 = (r.originZ() + r.sizeZ() - 1) >> 4;
        if ((x1 - x0 + 1) * (z1 - z0 + 1) > SMALL_COLUMNS) return false;
        for (int cx = x0; cx <= x1; cx++)
            for (int cz = z0; cz <= z1; cz++) if (in.getChunkSource().getChunkNow(cx, cz) == null) return false;
        return true;
    }

    /**
     * M80.1: the region's grown ribbon plants to {@code players} ({@link InteriorRibbonsPayload}); without {@code force} only when they
     * changed since the last send.
     */
    private static void sendRibbons(InteriorRegion r, @javax.annotation.Nullable State st, List<ServerPlayer> players, boolean force) {
        List<org.overengineer.bettacraft.plants.RibbonPlants.Plant> plants = org.overengineer.bettacraft.plants.RibbonPlants.of(r);
        int[] data = org.overengineer.bettacraft.plants.RibbonPlants.encode(plants);
        long[] seeds = org.overengineer.bettacraft.plants.RibbonPlants.seeds(plants);
        int hash = java.util.Arrays.hashCode(data) * 31 + java.util.Arrays.hashCode(seeds);
        if (!force && st != null && st.ribbonHash == hash) return;
        if (st != null) st.ribbonHash = hash;
        if (players.isEmpty()) return;
        org.overengineer.bettacraft.network.InteriorRibbonsPayload payload = new org.overengineer.bettacraft.network.InteriorRibbonsPayload(r.id(), data, seeds);
        for (ServerPlayer p : players) PacketDistributor.sendToPlayer(p, payload);
    }

    private static void sendParts(InteriorRegion r, Encoded e, ServerPlayer player) {
        fullSends++;
        sendRibbons(r, null, List.of(player), true); // M80.1
        for (int i = 0; i < e.parts.size(); i++) {
            PacketDistributor.sendToPlayer(player, new InteriorDataPayload(r.id(), e.version, i, e.parts.size(),
                    r.sizeX(), r.sizeY(), r.sizeZ(), r.scale(), e.truncated, e.parts.get(i)));
        }
    }

    /** Encodes the whole region now on the main thread (loads its chunks; tests, the bench, the switch off). */
    @javax.annotation.Nullable
    private static Encoded encodeNow(MinecraftServer server, InteriorRegion r, State st) {
        ServerLevel interior = InteriorManager.interiorLevel(server);
        if (interior == null) return null;
        int limit = ServerConfig.getOr(ServerConfig.INTERIOR_MAX_RENDERED_BLOCKS, 262144);
        InteriorSnapshot snap = new InteriorSnapshot();
        st.counts.clear();
        boolean truncated = encodeRegion(interior, r, snap, limit, st.counts);
        return cache(r, st, snap, truncated);
    }

    private static Encoded cache(InteriorRegion r, State st, InteriorSnapshot snap, boolean truncated) {
        st.countsValid = true;
        st.truncated = truncated;
        Encoded e = new Encoded(st.version, snap.toParts(InteriorDataPayload.MAX_PART_BYTES), snap.stats(), truncated, snap.sectionCrcs());
        st.cache = e;
        st.refreshAt = -1;
        lastFullBytes = e.stats.bytes();
        if (org.overengineer.bettacraft.debug.LogArea.NETWORK.debug) org.overengineer.bettacraft.debug.LogArea.NETWORK.debug("Encoded interior region {} ({}x{}x{}) v{}: {} non-air blocks in {} sections -> {} bytes in {} part(s), {} ms{}",
                r.id(), r.sizeX(), r.sizeY(), r.sizeZ(), st.version, e.stats.nonAir(), e.stats.sections(), e.stats.bytes(), e.parts.size(),
                e.stats.encodeNanos() / 1_000_000.0, truncated ? " (TRUNCATED by maxRenderedBlocks)" : "");
        return e;
    }

    // ------------------------------------------------------------------ M70: background encoding (S1-C)

    private static Job enqueue(InteriorRegion r, State st) {
        Job job = JOBS.get(r.id());
        if (job == null) {
            job = new Job(r, st.version);
            JOBS.put(r.id(), job);
        }
        return job;
    }

    /** M70: whether the region is being encoded in the background (tests). */
    public static boolean encoding(int regionId) {
        return JOBS.containsKey(regionId);
    }

    /** M70: regions waiting for their background encoding (tests, the bench log). */
    public static int pendingJobs() {
        return JOBS.size();
    }

    /** M70: every tick: the background encodings (S1-C) and the re-encodings of changed regions for their snapshots. */
    public static void tick(MinecraftServer server) {
        if (stopping) return;
        if (server.getTickCount() % 20 == 0 && InteriorSnapshots.enabled() && JOBS.size() < REFRESH_JOBS) refresh(server);
        if (!JOBS.isEmpty()) tickJobs(server);
    }

    private static void refresh(MinecraftServer server) {
        long now = server.getTickCount();
        InteriorRegions regions = InteriorRegions.get(server);
        for (var e : STATES.int2ObjectEntrySet()) {
            State st = e.getValue();
            if (st.refreshAt < 0 || now < st.refreshAt || st.all || !st.dirty.isEmpty() || JOBS.containsKey(e.getIntKey())) continue;
            st.refreshAt = -1;
            if (st.cache != null && st.cache.version == st.version) continue;
            InteriorRegion r = regions.get(e.getIntKey());
            if (r == null || !r.built()) continue;
            enqueue(r, st);
            if (JOBS.size() >= REFRESH_JOBS) return;
        }
    }

    private static void tickJobs(MinecraftServer server) {
        ServerLevel in = InteriorManager.interiorLevel(server);
        if (in == null) {
            JOBS.clear();
            return;
        }
        long t0 = System.nanoTime(), deadline = t0 + BUDGET_NANOS;
        InteriorRegions regions = InteriorRegions.get(server);
        int limit = ServerConfig.getOr(ServerConfig.INTERIOR_MAX_RENDERED_BLOCKS, 262144);
        int inFlight = 0;
        for (Job j : JOBS.values()) inFlight += j.ticketed.size();
        // M76: renew the tickets of every job (also those this tick's budget does not reach) before they run out
        int now = server.getTickCount();
        for (Job j : JOBS.values()) {
            if (j.renewedAt < 0) j.renewedAt = now;
            if (now - j.renewedAt < RENEW_TICKS) continue;
            j.renewedAt = now;
            for (long c : j.ticketed) {
                ChunkPos cp = new ChunkPos(c);
                in.getChunkSource().addRegionTicket(ENCODE_TICKET, cp, 0, cp); // adding it again renews its lifespan
                ticketRenewals++;
            }
        }
        BlockState[] buf = new BlockState[InteriorSnapshot.SECTION_VOLUME];
        var it = JOBS.values().iterator();
        while (it.hasNext()) {
            Job job = it.next();
            InteriorRegion r = regions.get(job.regionId);
            State st = STATES.get(job.regionId);
            if (r == null || st == null || !r.built()) {
                inFlight -= job.ticketed.size();
                releaseAll(job, in);
                it.remove();
                continue;
            }
            if (st.all) full(st);
            if (job.version != st.version) job.restart(st.version);
            long j0 = System.nanoTime();
            // tickets for the next columns that are not loaded (the window of all regions together)
            for (int k = job.next; k < job.columns.size() && inFlight < WINDOW; k++) {
                long c = job.columns.getLong(k);
                if (job.ticketed.contains(c) || in.getChunkSource().getChunkNow(ChunkPos.getX(c), ChunkPos.getZ(c)) != null) continue;
                ChunkPos cp = new ChunkPos(c);
                in.getChunkSource().addRegionTicket(ENCODE_TICKET, cp, 0, cp);
                job.ticketed.add(c);
                inFlight++;
                jobTickets++;
            }
            // the loaded columns in order, as long as there is time; a column on its way stops this region for this tick
            while (!holdJobsForTests && job.next < job.columns.size() && System.nanoTime() < deadline) {
                long c = job.columns.getLong(job.next);
                LevelChunk chunk = in.getChunkSource().getChunkNow(ChunkPos.getX(c), ChunkPos.getZ(c));
                if (chunk == null) break;
                job.truncated = encodeColumn(chunk, r, job.snap, buf, limit, job.counts);
                if (job.ticketed.remove(c)) {
                    release(in, c);
                    inFlight--;
                }
                job.next++;
                jobColumns++;
                if (job.truncated) {
                    while (job.next < job.columns.size()) {
                        long rest = job.columns.getLong(job.next++);
                        if (job.ticketed.remove(rest)) {
                            release(in, rest);
                            inFlight--;
                        }
                    }
                }
            }
            job.mainNanos += System.nanoTime() - j0;
            if (job.next >= job.columns.size()) {
                it.remove();
                finish(server, r, st, job);
            }
            if (System.nanoTime() >= deadline) break;
        }
        jobNanos += System.nanoTime() - t0;
        if (JOBS.isEmpty()) {
            // M76 (N12): every drained queue (each join, each batch of changed tanks): the debug log, not the normal log
            if (org.overengineer.bettacraft.debug.LogArea.INTERIOR.debug) org.overengineer.bettacraft.debug.LogArea.INTERIOR.debug("[m70] interior encode queue drained: jobs={} columns={} tickets={} main thread ms={} interior chunks loaded={}",
                    jobsDone, jobColumns, jobTickets, String.format(java.util.Locale.ROOT, "%.1f", jobNanos / 1e6), loadedInteriorChunks(server));
        }
    }

    private static void finish(MinecraftServer server, InteriorRegion r, State st, Job job) {
        st.counts.clear();
        st.counts.putAll(job.counts);
        Encoded e = cache(r, st, job.snap, job.truncated);
        jobsDone++;
        if (org.overengineer.bettacraft.debug.LogArea.NETWORK.debug) org.overengineer.bettacraft.debug.LogArea.NETWORK.debug("Encoded interior region {} in the background: {} columns, {} ms main thread, {} ms in all, {} players waiting",
                r.id(), job.columns.size(), job.mainNanos / 1e6, (System.nanoTime() - job.startNanos) / 1e6, job.players.size());
        for (UUID id : job.players) {
            ServerPlayer p = server.getPlayerList().getPlayer(id);
            if (p != null && p.level().dimension() == r.tankDimension()) sendParts(r, e, p);
        }
    }

    private static void release(ServerLevel in, long c) {
        ChunkPos cp = new ChunkPos(c);
        in.getChunkSource().removeRegionTicket(ENCODE_TICKET, cp, 0, cp);
    }

    private static void releaseAll(Job job, ServerLevel in) {
        for (long c : job.ticketed) release(in, c);
        job.ticketed.clear();
    }

    /** M70: chunks the interior dimension holds right now (the bench log: {@code [m70] ... interior chunks loaded=}). */
    public static int loadedInteriorChunks(MinecraftServer server) {
        ServerLevel in = InteriorManager.interiorLevel(server);
        return in == null ? 0 : in.getChunkSource().getLoadedChunksCount();
    }

    /** M70 bench and tests: every built region without a current encoding is encoded as if a player had asked for it (nothing is sent). */
    public static int requestAll(MinecraftServer server) {
        int n = 0;
        for (InteriorRegion r : InteriorRegions.get(server).all()) {
            if (!r.built()) continue;
            State st = state(server, r);
            if (st.cache != null && st.cache.version == st.version) continue;
            if (InteriorSnapshots.enabled() && !loadedSmall(server, r)) enqueue(r, st);
            else encodeNow(server, r, st);
            n++;
        }
        return n;
    }

    /** M70 tests: as a client request of this region (nothing is sent; with snapshots on it waits for the background). */
    public static void request(MinecraftServer server, int regionId) {
        InteriorRegion r = InteriorRegions.get(server).get(regionId);
        if (r != null && r.built()) send(server, r, null);
    }

    /** M70 tests: the region's state is dropped as at a restart (the next use reads its snapshot on disk). */
    public static void forgetForTest(int regionId) {
        STATES.remove(regionId);
        JOBS.remove(regionId);
        // a restart also forgets the versions of removed regions (a region id used by an earlier test would never read its file)
        LAST_VERSION.remove(regionId);
    }

    // ------------------------------------------------------------------ M70: the interior from the miniature

    /**
     * M70: the blocks of a region read from its current miniature encoding (from the snapshot on disk after a start), for
     * scans of interior columns whose chunks are not loaded (the land of a terrarium, the walkable tops): they need not load
     * them. Shell blocks are not in it, so only for cuboid tanks; null without a current, complete encoding.
     */
    public static final class View {
        private final int version;
        private final it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap<InteriorSnapshot.Section> sections = new it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap<>();
        private final InteriorRegion region;

        View(InteriorRegion r, Encoded e) {
            this.region = r;
            this.version = e.version;
            for (byte[] part : e.parts) for (InteriorSnapshot.Section s : InteriorSnapshot.decode(part)) sections.put(sectionKey(s.sx(), s.sy(), s.sz()), s);
        }

        /** The block at interior-local coordinates (air where nothing is). */
        public BlockState get(int lx, int ly, int lz) {
            int wx = region.originX() + lx, wy = InteriorRegion.BASE_Y + ly, wz = region.originZ() + lz;
            InteriorSnapshot.Section s = sections.get(sectionKey((wx >> 4) - (region.originX() >> 4), wy >> 4, (wz >> 4) - (region.originZ() >> 4)));
            if (s == null) return net.minecraft.world.level.block.Blocks.AIR.defaultBlockState();
            return s.palette()[s.indices()[InteriorSnapshot.index(wx & 15, wy & 15, wz & 15)]];
        }
    }

    /** The last views (a few regions; a scan goes through one region at a time). */
    private static final Int2ObjectLinkedOpenHashMap<View> VIEWS = new Int2ObjectLinkedOpenHashMap<>();
    /** M70: scans answered from the miniature instead of loading a chunk (tests, the bench log). */
    public static volatile int viewReads;

    /** M70: the region's blocks from its miniature, or null (not cuboid, no current or a truncated encoding, the switch off). */
    @javax.annotation.Nullable
    public static View view(MinecraftServer server, InteriorRegion r) {
        if (!InteriorSnapshots.enabled() || !r.built() || !r.fullBox()) return null;
        State st = state(server, r);
        Encoded e = st.cache;
        if (e == null || e.version != st.version || e.truncated || st.all) return null;
        View v = VIEWS.getAndMoveToLast(r.id());
        if (v != null && v.version == e.version && v.region == r) return v;
        v = new View(r, e);
        VIEWS.put(r.id(), v);
        while (VIEWS.size() > 8) VIEWS.removeFirst();
        return v;
    }

    /** M72: background encodings started by {@link #viewComing} (the bench log, tests). */
    public static volatile int viewEncodes;

    /**
     * M72: for a scan that found no {@link #view} and an unloaded column: whether a view of the region is on its way, so the
     * scan may wait for it instead of loading the chunk. A cuboid region that was never encoded (no snapshot on disk: a world
     * saved before M70, a rejected snapshot, or no player ever looked at it since) gets a background encoding here, without
     * a player; before, the fish and small animals of every ticking tank kept the chunks of such interiors loaded with their
     * own tickets until a client asked for the miniature (an old showcase on 26.2: about 60 000 interior chunks with one
     * player). False (load the chunk, as before) for regions with an encoding (stale or cut off), non-cuboid ones and the
     * switch off.
     */
    public static boolean viewComing(MinecraftServer server, InteriorRegion r) {
        if (!InteriorSnapshots.enabled() || !r.built() || !r.fullBox()) return false;
        if (JOBS.containsKey(r.id())) return true;
        if (stopping) return true; // M72: nothing is loaded or encoded any more, the scan waits
        State st = state(server, r);
        if (st.cache != null) return false;
        enqueue(r, st);
        viewEncodes++;
        return true;
    }

    /** M70: whether the region's column (local x/z) has changes the encoding does not have yet (then the view is not used for it). */
    public static boolean pendingAt(InteriorRegion r, int lx, int lz) {
        State st = STATES.get(r.id());
        if (st == null || st.dirty.isEmpty()) return false;
        int sx = ((r.originX() + lx) >> 4) - (r.originX() >> 4), sz = ((r.originZ() + lz) >> 4) - (r.originZ() >> 4);
        for (long k : st.dirty) if (SectionPos.x(k) == sx && SectionPos.z(k) == sz) return true;
        return false;
    }

    // ------------------------------------------------------------------ M70: snapshots on disk

    /**
     * At a save ({@link InteriorSnapshots#worldSaved}): every region whose encoding is current is written (unless its file is
     * current already), the others are added to {@code gone} (their old file goes).
     */
    static void saveSnapshots(InteriorRegions regions, boolean write, IntSet gone) throws java.io.IOException {
        int limit = ServerConfig.getOr(ServerConfig.INTERIOR_MAX_RENDERED_BLOCKS, 262144);
        for (var en : STATES.int2ObjectEntrySet()) {
            int id = en.getIntKey();
            State st = en.getValue();
            InteriorRegion r = regions.get(id);
            if (r == null) {
                gone.add(id);
                continue;
            }
            boolean clean = !st.all && st.dirty.isEmpty() && !JOBS.containsKey(id);
            if (clean && st.diskVersion == st.version && !gone.contains(id)) continue;
            Encoded e = st.cache;
            if (write && clean && r.built() && st.countsValid && e != null && e.version == st.version && e.crcs != null) {
                InteriorSnapshots.store(new InteriorSnapshots.Data(id, r.serial(), r.sizeX(), r.sizeY(), r.sizeZ(), r.scale(), InteriorSnapshots.shapeCrc(r),
                        st.version, e.truncated, limit, new Long2IntOpenHashMap(st.counts), e.crcs, e.parts));
                st.diskVersion = st.version;
                gone.remove(id);
            } else {
                st.diskVersion = -1;
                gone.add(id);
            }
        }
    }

    /**
     * M70: an interior chunk was loaded (mixin on {@code LevelChunk#runPostLoad}): if its region's miniature came from the
     * snapshot on disk and nothing changed since, its sections must match the snapshot's; if not (the world was changed in
     * another way, e.g. a region file put back from a backup), the region is encoded again.
     */
    public static void crossCheck(ServerLevel level, LevelChunk chunk) {
        if (STATES.isEmpty() || !InteriorManager.isInterior(level)) return;
        int cx = chunk.getPos().x, cz = chunk.getPos().z;
        int id = InteriorRegion.idAt((cx << 4) + 8, (cz << 4) + 8);
        State st = STATES.get(id);
        if (st == null || !st.fromDisk || st.cache == null || st.cache.crcs == null || st.cache.version != st.version) return;
        InteriorRegion r = InteriorRegions.get(level.getServer()).get(id);
        if (r == null) return;
        int x0 = r.originX(), z0 = r.originZ(), x1 = x0 + r.sizeX() - 1, z1 = z0 + r.sizeZ() - 1;
        if (cx < x0 >> 4 || cx > x1 >> 4 || cz < z0 >> 4 || cz > z1 >> 4) return;
        InteriorSnapshot snap = new InteriorSnapshot();
        encodeColumn(chunk, r, snap, new BlockState[InteriorSnapshot.SECTION_VOLUME], Integer.MAX_VALUE, new Long2IntOpenHashMap());
        int sx = cx - (x0 >> 4), sz = cz - (z0 >> 4);
        Long2IntOpenHashMap now = snap.sectionCrcs();
        boolean same = true;
        for (var e : st.cache.crcs.long2IntEntrySet()) {
            long k = e.getLongKey();
            if (SectionPos.x(k) != sx || SectionPos.z(k) != sz) continue;
            if (!now.containsKey(k) || now.get(k) != e.getIntValue()) same = false;
        }
        for (long k : now.keySet()) if (!st.cache.crcs.containsKey(k)) same = false;
        crossChecks++;
        if (same) return;
        crossMismatches++;
        if (org.overengineer.bettacraft.debug.LogArea.INTERIOR.debug) org.overengineer.bettacraft.debug.LogArea.INTERIOR.debug("[m70] interior region {}: chunk {} differs from its snapshot, encoding it again", id, chunk.getPos()); // M76 (N12): per chunk
        st.fromDisk = false;
        st.all = true;
        InteriorSnapshots.drop(id);
    }

    // ------------------------------------------------------------------ encoding

    /** Encodes all interior blocks (shell excluded) and the floor substrate. Returns true if the block limit cut it off. */
    public static boolean encodeRegion(ServerLevel level, InteriorRegion r, InteriorSnapshot snap, int limit) {
        return encodeRegion(level, r, snap, limit, new Long2IntOpenHashMap());
    }

    static boolean encodeRegion(ServerLevel level, InteriorRegion r, InteriorSnapshot snap, int limit, Long2IntOpenHashMap counts) {
        int x0 = r.originX(), z0 = r.originZ();
        int x1 = x0 + r.sizeX() - 1, z1 = z0 + r.sizeZ() - 1;
        BlockState[] buf = new BlockState[InteriorSnapshot.SECTION_VOLUME];
        for (int cx = x0 >> 4; cx <= x1 >> 4; cx++) {
            for (int cz = z0 >> 4; cz <= z1 >> 4; cz++) {
                LevelChunk chunk = level.getChunkSource().getChunkNow(cx, cz);
                if (encodeColumn(chunk != null ? chunk : level.getChunk(cx, cz), r, snap, buf, limit, counts)) return true;
            }
        }
        return false;
    }

    /** M70: the floor and every section of one loaded chunk column of the region; true if the block limit cut it off. */
    static boolean encodeColumn(LevelChunk chunk, InteriorRegion r, InteriorSnapshot snap, BlockState[] buf, int limit, Long2IntOpenHashMap counts) {
        int x0 = r.originX(), z0 = r.originZ();
        int y1 = InteriorRegion.BASE_Y + r.sizeY() - 1;
        int sx = chunk.getPos().x - (x0 >> 4), sz = chunk.getPos().z - (z0 >> 4);
        int before;
        for (int fsy : floorSections(r, chunk.getPos().x, chunk.getPos().z)) { // M80.4: the floors under overhangs too
            before = snap.nonAir();
            encodeSection(chunk, r, sx, fsy, sz, buf, snap, false);
            if (snap.nonAir() > before) counts.put(sectionKey(sx, fsy, sz), snap.nonAir() - before);
        }
        for (int sy = InteriorRegion.BASE_Y >> 4; sy <= y1 >> 4; sy++) {
            before = snap.nonAir();
            encodeSection(chunk, r, sx, sy, sz, buf, snap, false);
            if (snap.nonAir() > before) counts.put(sectionKey(sx, sy, sz), snap.nonAir() - before);
            if (snap.nonAir() > limit) return true;
        }
        return false;
    }

    /**
     * M80.4: the floor pseudo sections of one chunk column (world chunk cx/cz): the bottom floor's ({@link InteriorSnapshot#FLOOR_SY})
     * and the ones of the floors under overhangs in it.
     */
    static int[] floorSections(InteriorRegion r, int cx, int cz) {
        java.util.List<int[]> areas = r.floorAreas();
        if (areas.size() == 1) return new int[]{InteriorSnapshot.FLOOR_SY};
        it.unimi.dsi.fastutil.ints.IntRBTreeSet out = new it.unimi.dsi.fastutil.ints.IntRBTreeSet();
        out.add(InteriorSnapshot.FLOOR_SY);
        for (int i = 1; i < areas.size(); i++) {
            int[] a = areas.get(i);
            if (a[3] >> 4 < cx || a[0] >> 4 > cx || a[4] >> 4 < cz || a[2] >> 4 > cz) continue;
            out.add(InteriorSnapshot.floorSectionY(a[1]));
        }
        return out.toIntArray();
    }

    /** Encodes one section (region-relative chunk sx/sz, world section sy or a floor section, {@link InteriorSnapshot#isFloorSection}). */
    static void encodeSection(ServerLevel level, InteriorRegion r, int sx, int sy, int sz, BlockState[] buf, InteriorSnapshot snap, boolean keepEmpty) {
        encodeSection(level.getChunk((r.originX() >> 4) + sx, (r.originZ() >> 4) + sz), r, sx, sy, sz, buf, snap, keepEmpty);
    }

    /** As above, from the region's chunk of the column sx/sz. */
    static void encodeSection(LevelChunk chunk, InteriorRegion r, int sx, int sy, int sz, BlockState[] buf, InteriorSnapshot snap, boolean keepEmpty) {
        int x0 = r.originX(), z0 = r.originZ();
        int x1 = x0 + r.sizeX() - 1, y0 = InteriorRegion.BASE_Y, y1 = y0 + r.sizeY() - 1, z1 = z0 + r.sizeZ() - 1;
        int cx = (x0 >> 4) + sx, cz = (z0 >> 4) + sz;
        java.util.Arrays.fill(buf, null);
        if (InteriorSnapshot.isFloorSection(sy)) {
            int ws = InteriorSnapshot.worldSection(sy); // M80.4: the floors of this world section (the bottom one: y 0)
            for (BlockEntity be : chunk.getBlockEntities().values()) {
                BlockPos p = be.getBlockPos();
                if (p.getY() >> 4 != ws || !(be instanceof InteriorFloorBlockEntity f)) continue;
                if (p.getX() < x0 || p.getX() > x1 || p.getZ() < z0 || p.getZ() > z1 || !r.isFloorAt(p)) continue;
                if (!f.getBlockState().is(org.overengineer.bettacraft.registry.ModBlocks.INTERIOR_FLOOR.get())
                        || !f.getBlockState().getValue(InteriorFloorBlock.SUBSTRATE)) continue; // M17: stale block entity
                buf[InteriorSnapshot.index(p.getX() & 15, p.getY() & 15, p.getZ() & 15)] = f.substrate();
            }
            snap.addSection(sx, sy, sz, buf, keepEmpty);
            return;
        }
        if (sy < chunk.getMinSection() || sy >= chunk.getMaxSection()) return;
        LevelChunkSection section = chunk.getSection(chunk.getSectionIndexFromSectionY(sy));
        if (!section.hasOnlyAir()) {
            for (int y = 0; y < 16; y++) {
                int wy = (sy << 4) + y;
                if (wy < y0 || wy > y1) continue;
                for (int z = 0; z < 16; z++) {
                    int wz = (cz << 4) + z;
                    if (wz < z0 || wz > z1) continue;
                    for (int x = 0; x < 16; x++) {
                        int wx = (cx << 4) + x;
                        if (wx < x0 || wx > x1) continue;
                        BlockState s = section.getBlockState(x, y, z);
                        if (s.isAir() || InteriorManager.isShellBlock(s)) continue;
                        buf[InteriorSnapshot.index(x, y, z)] = s;
                    }
                }
            }
        }
        snap.addSection(sx, sy, sz, buf, keepEmpty);
    }
}
