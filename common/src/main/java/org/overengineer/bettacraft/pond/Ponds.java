package org.overengineer.bettacraft.pond;

import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.longs.LongSet;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.WeakHashMap;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;

/**
 * M71: the index of the working ponds of every level (server side) and the hooks other parts of the mod (pond plants, the new
 * pond animals) use. A pond is a water body found by a pond pump ({@code pond/}); while its status is a working pond, its pump
 * registers it here with the positions of its water blocks, and takes it out again when it is open, too big, broken or unloaded.
 */
public final class Ponds {
    private Ponds() {}

    /** What the rest of the mod may read of a working pond. */
    public interface PondView {
        /** The pump that controls the pond (the menu opens there). */
        BlockPos pumpPos();

        UUID id();

        /** Water temperature in degrees Celsius. */
        float waterTemp();

        /** Salinity in ppt (0 fresh water, about 35 sea water). */
        double salinityPpt();

        /** Nitrate in mg/l. */
        double nitrate();

        /** Water quality 0 (foul) to 1 (clean). */
        double waterQuality();

        /** Whether the surface is frozen over. */
        boolean frozen();

        /** Number of water blocks of the pond. */
        int waterBlocks();

        /** Whether this position is one of the pond's water blocks. */
        boolean contains(BlockPos pos);

        /** Writes a line into the pond's log (translation key and arguments, like the tank log). */
        void log(String key, Object... args);
    }

    /** Called by the pond care once per care step of a working pond (plants growing, animals of other parts). */
    @FunctionalInterface
    public interface PondHook {
        void step(ServerLevel level, PondView pond, double days);
    }

    private static final List<PondHook> HOOKS = new ArrayList<>();
    private static final Map<Level, Index> INDEX = new WeakHashMap<>();

    private static final class Index {
        final Long2ObjectOpenHashMap<PondView> byPos = new Long2ObjectOpenHashMap<>();
        final Map<UUID, LongSet> blocks = new java.util.HashMap<>();
    }

    /** Adds a hook that runs in every care step of every working pond. */
    public static synchronized void addHook(PondHook hook) {
        HOOKS.add(hook);
    }

    public static synchronized List<PondHook> hooks() {
        return List.copyOf(HOOKS);
    }

    /** The working pond whose water contains {@code pos}, or null. */
    @Nullable
    public static synchronized PondView at(Level level, BlockPos pos) {
        Index i = INDEX.get(level);
        return i == null ? null : i.byPos.get(pos.asLong());
    }

    /** Whether {@code pos} is water of a working pond. */
    public static boolean isPondWater(Level level, BlockPos pos) {
        return at(level, pos) != null;
    }

    /** All working ponds of a level. */
    public static synchronized List<PondView> all(Level level) {
        Index i = INDEX.get(level);
        if (i == null) return List.of();
        List<PondView> out = new ArrayList<>();
        java.util.Set<UUID> seen = new java.util.HashSet<>();
        for (PondView v : i.byPos.values()) if (seen.add(v.id())) out.add(v);
        return out;
    }

    /** Registers (or updates) a working pond with the positions of its water blocks (pond pump only). */
    public static synchronized void register(Level level, PondView pond, LongSet water) {
        Index i = INDEX.computeIfAbsent(level, l -> new Index());
        unregister(level, pond.id());
        for (long l : water) i.byPos.put(l, pond);
        i.blocks.put(pond.id(), water);
    }

    /** Takes a pond out of the index (open, too big, pump broken or unloaded). */
    public static synchronized void unregister(Level level, UUID id) {
        Index i = INDEX.get(level);
        if (i == null) return;
        LongSet old = i.blocks.remove(id);
        if (old != null) for (long l : old) {
            PondView v = i.byPos.get(l);
            if (v != null && v.id().equals(id)) i.byPos.remove(l);
        }
    }

    /** Forgets every pond (tests, server stop). */
    public static synchronized void forgetAll() {
        INDEX.clear();
    }
}
