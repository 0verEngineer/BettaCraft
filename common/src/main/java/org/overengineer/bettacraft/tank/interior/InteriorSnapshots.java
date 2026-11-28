package org.overengineer.bettacraft.tank.interior;

import it.unimi.dsi.fastutil.ints.IntOpenHashSet;
import it.unimi.dsi.fastutil.ints.IntSet;
import it.unimi.dsi.fastutil.longs.Long2IntOpenHashMap;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.List;
import java.util.zip.CRC32;
import java.util.zip.DeflaterOutputStream;
import java.util.zip.InflaterInputStream;
import javax.annotation.Nullable;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.dimension.DimensionType;
import net.minecraft.world.level.storage.LevelResource;
import org.overengineer.bettacraft.config.ServerConfig;
import org.overengineer.bettacraft.registry.ModDimensions;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * M70 (S1): the miniature of every interior region on disk, so the server answers the players' miniature requests after a
 * start without loading the interior chunks (M66.5: 33-41 thousand chunks after joining a world with many tanks).
 * <p>
 * One file per region ({@code <interior dimension>/data/bettacraft_snapshots/<id>.bin}, deflated, with a CRC32 of its content):
 * the encoded parts exactly as {@link InteriorSync} sends them, its version, the non-air count and a CRC per section, and what
 * the region was (id, serial, size, scale, shape) when it was written. The files are written when the world is saved
 * ({@link #worldSaved}), for every region whose miniature is current then; a region that changed and has no current encoding
 * loses its file (the next start encodes it again from the chunks).
 * <p>
 * Trust: block changes of the interior happen in loaded chunks and all go through {@link InteriorSync#onBlockUpdated} (or a
 * {@code markAllDirty} for the bulk writes), so a file written at a save stays right until the region changes again. It is not
 * trusted when
 * <ul>
 *     <li>the last session did not end cleanly ({@code session.lock} still there: a crash; the chunks on disk may be newer or
 *     older than the files), all files go;</li>
 *     <li>the block state ids differ (another mod set, a version of Minecraft or of Bettacraft: a data migration may change
 *     chunks when they load), all files go ({@code meta.bin});</li>
 *     <li>the region is not the same any more (id handed out again: other serial; rebuilt: other size, scale or shape) or the file
 *     is damaged (checksum), that file goes;</li>
 *     <li>a chunk of the region is loaded anyway and does not match a section CRC ({@link InteriorSync#crossCheck}): the region
 *     is encoded again.</li>
 * </ul>
 * Without a file the miniature is encoded as before, but spread over ticks with own short tickets (S1-C, {@link InteriorSync}).
 */
public final class InteriorSnapshots {
    private static final Logger LOGGER = LoggerFactory.getLogger("bettacraft/interior-sync");
    static final int FORMAT = 1;
    private static final int MAGIC = 0x42434953; // "BCIS"
    private static final int META_MAGIC = 0x4243534D; // "BCSM"
    static final String FOLDER = "bettacraft_snapshots", LOCK = "session.lock", META = "meta.bin";

    /** What a file holds. {@code parts} are the encoded parts as sent ({@link InteriorSnapshot#toParts}). */
    public record Data(int regionId, long serial, int sizeX, int sizeY, int sizeZ, int scale, int shape, int version, boolean truncated,
                       int limit, Long2IntOpenHashMap counts, Long2IntOpenHashMap crcs, List<byte[]> parts) {
        /** Whether the file was written for this region as it is now. */
        public boolean matches(InteriorRegion r) {
            return regionId == r.id() && serial == r.serial() && sizeX == r.sizeX() && sizeY == r.sizeY() && sizeZ == r.sizeZ()
                    && scale == r.scale() && shape == shapeCrc(r);
        }
    }

    private static MinecraftServer openFor;
    private static Path folder;
    private static final IntOpenHashSet ON_DISK = new IntOpenHashSet();
    /** Ids whose file goes at the next save (the region was removed or rebuilt). */
    private static final IntOpenHashSet TO_DELETE = new IntOpenHashSet();
    /** Counters of this session (tests, log). */
    public static volatile int loaded, written, deleted, rejected, purged;

    private InteriorSnapshots() {}

    public static boolean enabled() {
        return ServerConfig.getOr(ServerConfig.PERFORMANCE_INTERIOR_SNAPSHOTS, true);
    }

    static Path folder(MinecraftServer server) {
        return DimensionType.getStorageFolder(ModDimensions.TANK_INTERIOR, server.getWorldPath(LevelResource.ROOT)).resolve("data").resolve(FOLDER);
    }

    static Path file(Path folder, int id) {
        return folder.resolve(id + ".bin");
    }

    // ------------------------------------------------------------------ session

    /**
     * Opens the store of this server (once, at the start; again if asked for another server): files of a session that did not
     * end cleanly or of other block state ids go, then {@code session.lock} marks this session as running.
     */
    public static void open(MinecraftServer server) {
        if (openFor == server) return;
        openFor = server;
        ON_DISK.clear();
        TO_DELETE.clear();
        loaded = written = deleted = rejected = purged = 0;
        folder = folder(server);
        try {
            Files.createDirectories(folder);
            Path lock = folder.resolve(LOCK), meta = folder.resolve(META);
            byte[] want = meta(fingerprint(), modVersion());
            String purge = null;
            if (Files.exists(lock)) purge = "the last session did not end cleanly";
            else if (!Files.exists(meta) || !java.util.Arrays.equals(Files.readAllBytes(meta), want)) purge = "other block state ids or versions";
            List<Path> files = regionFiles(folder);
            if (purge != null && !files.isEmpty()) {
                for (Path p : files) Files.deleteIfExists(p);
                purged = files.size();
                LOGGER.info("[m70] interior snapshots: {} files dropped ({})", files.size(), purge);
                files = List.of();
            }
            Files.write(meta, want);
            Files.write(lock, new byte[0]);
            for (Path p : files) {
                int id = idOf(p.getFileName().toString());
                if (id >= 0) ON_DISK.add(id);
            }
            if (org.overengineer.bettacraft.debug.LogArea.NETWORK.debug) org.overengineer.bettacraft.debug.LogArea.NETWORK.debug("Interior snapshots: {} files in {}", ON_DISK.size(), folder);
        } catch (IOException | RuntimeException e) {
            LOGGER.warn("Could not open the interior snapshots in {}; the miniatures are encoded from the chunks", folder, e);
            folder = null;
        }
    }

    /** The server stopped (after its last save): the session ended cleanly. */
    public static void close(MinecraftServer server) {
        if (openFor != server) return;
        try {
            if (folder != null) Files.deleteIfExists(folder.resolve(LOCK));
        } catch (IOException e) {
            LOGGER.warn("Could not remove the interior snapshot lock", e);
        }
        if (loaded + written + deleted + rejected > 0) {
            LOGGER.info("[m70] interior snapshots this session: loaded={} written={} deleted={} rejected={}", loaded, written, deleted, rejected);
        }
        openFor = null;
        folder = null;
        ON_DISK.clear();
        TO_DELETE.clear();
    }

    /** Whether the region's file is on disk (tests). */
    public static boolean onDisk(MinecraftServer server, int id) {
        if (openFor != server) open(server);
        return folder != null && Files.exists(file(folder, id));
    }

    static boolean isOpen(MinecraftServer server) {
        return openFor == server && folder != null;
    }

    private static List<Path> regionFiles(Path folder) throws IOException {
        List<Path> out = new ArrayList<>();
        try (var s = Files.list(folder)) {
            s.filter(p -> idOf(p.getFileName().toString()) >= 0).forEach(out::add);
        }
        return out;
    }

    static int idOf(String name) {
        if (!name.endsWith(".bin")) return -1;
        try {
            int id = Integer.parseInt(name.substring(0, name.length() - 4));
            return id >= 0 ? id : -1;
        } catch (NumberFormatException e) {
            return -1;
        }
    }

    // ------------------------------------------------------------------ files

    /** The file of the region if there is one for it as it is now (null otherwise; a file of another region goes). */
    @Nullable
    static Data load(MinecraftServer server, InteriorRegion r) {
        if (!enabled()) return null;
        if (openFor != server) open(server);
        if (folder == null || !ON_DISK.contains(r.id()) || TO_DELETE.contains(r.id())) return null;
        Path f = file(folder, r.id());
        try {
            Data d = read(Files.readAllBytes(f));
            if (d != null && d.matches(r) && d.limit() == ServerConfig.getOr(ServerConfig.INTERIOR_MAX_RENDERED_BLOCKS, 262144)) {
                loaded++;
                return d;
            }
        } catch (IOException | RuntimeException e) {
            if (org.overengineer.bettacraft.debug.LogArea.NETWORK.debug) org.overengineer.bettacraft.debug.LogArea.NETWORK.debug("Interior snapshot {} unreadable", f, e);
        }
        rejected++;
        TO_DELETE.add(r.id());
        return null;
    }

    /** The region's file is wrong from now on (it goes at the next save; it is never read again). */
    static void drop(int id) {
        if (ON_DISK.contains(id)) TO_DELETE.add(id);
    }

    static void store(Data d) throws IOException {
        Path f = file(folder, d.regionId()), tmp = folder.resolve(d.regionId() + ".tmp");
        Files.write(tmp, write(d));
        Files.move(tmp, f, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
        ON_DISK.add(d.regionId());
        TO_DELETE.remove(d.regionId());
        written++;
    }

    static void delete(int id) throws IOException {
        if (folder != null && Files.deleteIfExists(file(folder, id))) deleted++;
        ON_DISK.remove(id);
        TO_DELETE.remove(id);
    }

    /**
     * After a complete save of the world (mixin on {@code MinecraftServer.saveAllChunks}): every region with a current
     * encoding is written, files of removed or changed regions go.
     */
    public static void worldSaved(MinecraftServer server, boolean forcedSave) {
        if (server.overworld() == null) return;
        if (openFor != server) open(server);
        if (folder == null) return;
        try {
            for (var l : server.getAllLevels()) if (l.noSave && !forcedSave) return;
            long t0 = System.nanoTime();
            int before = written;
            InteriorRegions regions = InteriorRegions.get(server);
            IntSet gone = new IntOpenHashSet();
            for (int id : ON_DISK) if (!regions.living(id)) gone.add(id);
            gone.addAll(TO_DELETE);
            InteriorSync.saveSnapshots(regions, enabled(), gone);
            for (int id : gone.toIntArray()) delete(id);
            if (written > before && org.overengineer.bettacraft.debug.LogArea.NETWORK.debug) org.overengineer.bettacraft.debug.LogArea.NETWORK.debug("Interior snapshots: {} written, {} deleted in {} ms", written - before, gone.size(),
                    (System.nanoTime() - t0) / 1_000_000.0);
        } catch (IOException | RuntimeException e) {
            LOGGER.warn("Could not write the interior snapshots", e);
        }
    }

    // ------------------------------------------------------------------ format

    static byte[] write(Data d) throws IOException {
        ByteArrayOutputStream raw = new ByteArrayOutputStream();
        try (DataOutputStream out = new DataOutputStream(raw)) {
            out.writeInt(MAGIC);
            out.writeInt(FORMAT);
            out.writeInt(d.regionId());
            out.writeLong(d.serial());
            out.writeInt(d.sizeX());
            out.writeInt(d.sizeY());
            out.writeInt(d.sizeZ());
            out.writeInt(d.scale());
            out.writeInt(d.shape());
            out.writeInt(d.version());
            out.writeBoolean(d.truncated());
            out.writeInt(d.limit());
            writeMap(out, d.counts());
            writeMap(out, d.crcs());
            out.writeInt(d.parts().size());
            for (byte[] p : d.parts()) {
                out.writeInt(p.length);
                out.write(p);
            }
        }
        byte[] body = raw.toByteArray();
        CRC32 crc = new CRC32();
        crc.update(body);
        ByteArrayOutputStream file = new ByteArrayOutputStream(body.length / 3 + 64);
        try (DataOutputStream out = new DataOutputStream(new DeflaterOutputStream(file))) {
            out.writeInt(body.length);
            out.write(body);
            out.writeInt((int) crc.getValue());
        }
        return file.toByteArray();
    }

    /** The data of a file, null if it is not one of ours, of another format or damaged. */
    @Nullable
    static Data read(byte[] file) throws IOException {
        byte[] body;
        try (DataInputStream in = new DataInputStream(new InflaterInputStream(new ByteArrayInputStream(file)))) {
            int n = in.readInt();
            if (n < 0 || n > 512 * 1024 * 1024) return null;
            body = new byte[n];
            in.readFully(body);
            CRC32 crc = new CRC32();
            crc.update(body);
            if (in.readInt() != (int) crc.getValue()) return null;
        }
        try (DataInputStream in = new DataInputStream(new ByteArrayInputStream(body))) {
            if (in.readInt() != MAGIC || in.readInt() != FORMAT) return null;
            int id = in.readInt();
            long serial = in.readLong();
            int sx = in.readInt(), sy = in.readInt(), sz = in.readInt(), scale = in.readInt(), shape = in.readInt();
            int version = in.readInt();
            boolean truncated = in.readBoolean();
            int limit = in.readInt();
            Long2IntOpenHashMap counts = readMap(in), crcs = readMap(in);
            int np = in.readInt();
            if (np < 0 || np > 1 << 16) return null;
            List<byte[]> parts = new ArrayList<>(np);
            for (int i = 0; i < np; i++) {
                int len = in.readInt();
                if (len < 0 || len > body.length) return null;
                byte[] p = new byte[len];
                in.readFully(p);
                parts.add(p);
            }
            return new Data(id, serial, sx, sy, sz, scale, shape, version, truncated, limit, counts, crcs, parts);
        }
    }

    private static void writeMap(DataOutputStream out, Long2IntOpenHashMap m) throws IOException {
        out.writeInt(m.size());
        for (var e : m.long2IntEntrySet()) {
            out.writeLong(e.getLongKey());
            out.writeInt(e.getIntValue());
        }
    }

    private static Long2IntOpenHashMap readMap(DataInputStream in) throws IOException {
        int n = in.readInt();
        if (n < 0 || n > 1 << 24) throw new IOException("bad map size " + n);
        Long2IntOpenHashMap m = new Long2IntOpenHashMap(n);
        for (int i = 0; i < n; i++) m.put(in.readLong(), in.readInt());
        return m;
    }

    static byte[] meta(long fingerprint, String modVersion) {
        ByteArrayOutputStream raw = new ByteArrayOutputStream();
        try (DataOutputStream out = new DataOutputStream(raw)) {
            out.writeInt(META_MAGIC);
            out.writeInt(FORMAT);
            out.writeLong(fingerprint);
            out.writeUTF(modVersion);
            out.writeUTF(net.minecraft.SharedConstants.getCurrentVersion().getName());
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
        return raw.toByteArray();
    }

    /** CRC32 of the region's shape (which tank blocks of its bounding box belong to it). */
    static int shapeCrc(InteriorRegion r) {
        CRC32 c = new CRC32();
        c.update(r.cells());
        return (int) c.getValue();
    }

    private static String modVersion() {
        try {
            return org.overengineer.bettacraft.platform.Platform.get().modVersion(org.overengineer.bettacraft.BettaCraft.MOD_ID);
        } catch (RuntimeException e) {
            return "?";
        }
    }

    private static long fingerprint;

    /**
     * The block state ids of this game in one number: every block in id order with its name, its properties and their numbers of
     * values (the state ids follow from these). Files written with other ids are dropped.
     */
    static long fingerprint() {
        if (fingerprint != 0) return fingerprint;
        long h = 1125899906842597L;
        for (net.minecraft.world.level.block.Block b : net.minecraft.core.registries.BuiltInRegistries.BLOCK) {
            h = 31 * h + net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(b).toString().hashCode();
            for (var p : b.getStateDefinition().getProperties()) {
                h = 31 * h + p.getName().hashCode();
                h = 31 * h + p.getPossibleValues().size();
            }
        }
        h = 31 * h + net.minecraft.world.level.block.Block.BLOCK_STATE_REGISTRY.size();
        fingerprint = h == 0 ? 1 : h;
        return fingerprint;
    }
}
