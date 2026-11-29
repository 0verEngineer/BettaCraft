package org.overengineer.bettacraft.command;

import java.lang.reflect.Field;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ChunkHolder;
import net.minecraft.server.level.ChunkMap;
import net.minecraft.server.level.ServerChunkCache;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.Ticket;
import net.minecraft.world.level.TicketStorage;

/**
 * M72 (dev only): what keeps the chunks of a level loaded. {@link #tickets} counts the chunk tickets by type (with the number
 * of chunks holding one), {@link #holders} the chunk holders by full status and ticket level, both by reflection (the ticket
 * storage and the chunk map keep them private). Loader-free, used by the M70 bench and the world tour's stroll.
 */
public final class DevChunkStats {
    private DevChunkStats() {}

    /** Tickets by type name, e.g. {@code {bettacraft:interior=12, player_loading=1}}; "?" plus the error when reflection fails. */
    public static String tickets(ServerLevel level) {
        try {
            TicketStorage storage = null;
            for (Field f : ServerChunkCache.class.getDeclaredFields()) {
                if (f.getType() != TicketStorage.class) continue;
                f.setAccessible(true);
                storage = (TicketStorage) f.get(level.getChunkSource());
            }
            if (storage == null) return "?no ticket storage";
            Map<String, Integer> byType = new TreeMap<>();
            for (Field f : TicketStorage.class.getDeclaredFields()) {
                if (!f.getName().equals("tickets")) continue;
                f.setAccessible(true);
                var map = (it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap<?>) f.get(storage);
                for (Object list : map.values()) {
                    for (Object o : (List<?>) list) {
                        if (!(o instanceof Ticket t)) continue;
                        var key = BuiltInRegistries.TICKET_TYPE.getKey(t.getType());
                        byType.merge((key == null ? t.getType().toString() : key.toString()) + "@" + t.getTicketLevel(), 1, Integer::sum);
                    }
                }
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
