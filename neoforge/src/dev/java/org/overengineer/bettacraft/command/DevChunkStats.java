package org.overengineer.bettacraft.command;

import java.lang.reflect.Field;
import java.util.Map;
import java.util.TreeMap;
import net.minecraft.server.level.ChunkHolder;
import net.minecraft.server.level.ChunkMap;
import net.minecraft.server.level.DistanceManager;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.Ticket;

/**
 * M72 (dev only): what keeps the chunks of a level loaded. {@link #tickets} counts the chunk tickets by type (with the number
 * of chunks holding one), {@link #holders} the chunk holders by full status and ticket level, both by reflection (the ticket
 * storage and the chunk map keep them private). Loader-free, used by the M70 bench and the world tour's stroll.
 */
public final class DevChunkStats {
    private DevChunkStats() {}

    /** Tickets by type name and level, e.g. {@code {bettacraft_interior@33=12, player@31=1}}; "?" plus the error when reflection fails. */
    public static String tickets(ServerLevel level) {
        try {
            Field df = null;
            for (Field f : ChunkMap.class.getDeclaredFields()) if (DistanceManager.class.isAssignableFrom(f.getType())) df = f;
            if (df == null) return "?no distance manager";
            df.setAccessible(true);
            Object dm = df.get(level.getChunkSource().chunkMap);
            Field tf = DistanceManager.class.getDeclaredField("tickets");
            tf.setAccessible(true);
            Map<String, Integer> byType = new TreeMap<>();
            for (Object set : ((it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap<?>) tf.get(dm)).values()) {
                for (Object o : (Iterable<?>) set) if (o instanceof Ticket<?> t) byType.merge(t.getType() + "@" + t.getTicketLevel(), 1, Integer::sum);
            }
            return byType.toString();
        } catch (ReflectiveOperationException | RuntimeException e) {
            return "?" + e;
        }
    }

    /** Chunk holders of the visible chunk map by full status and ticket level buckets. */
    public static String holders(ServerLevel level) {
        try {
            Field vf = ChunkMap.class.getDeclaredField("visibleChunkMap");
            vf.setAccessible(true);
            var map = (it.unimi.dsi.fastutil.longs.Long2ObjectLinkedOpenHashMap<?>) vf.get(level.getChunkSource().chunkMap);
            Map<String, Integer> by = new TreeMap<>();
            for (Object o : map.values()) {
                ChunkHolder h = (ChunkHolder) o;
                int lvl = h.getTicketLevel();
                String b = lvl <= 33 ? "<=33" : lvl <= 44 ? "34-44" : ">44";
                by.merge(h.getFullStatus() + "/" + b + "/" + (h.getLatestStatus() == null ? "none" : h.getLatestStatus().getName()), 1, Integer::sum);
            }
            return map.size() + " " + by;
        } catch (ReflectiveOperationException | RuntimeException e) {
            return "?" + e;
        }
    }
}
