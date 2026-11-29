package org.overengineer.bettacraft.pond;

import java.util.Locale;

/** M71: what a pond pump found at its water ({@link PondScan}). */
public enum PondStatus {
    /** A working pond: its care runs, it is in the index ({@link Ponds}). */
    POND,
    /** The water reaches a biome of {@code #bettacraft:open_waters} (sea, river, beach): no pond, the care rests. */
    OPEN,
    /** More water blocks than {@code ponds.maxWaterBlocks}: no pond, the care rests. */
    TOO_BIG,
    /** No water next to the pump. */
    NO_WATER,
    /** Another pump at the same water (the lowest position) controls the pond. */
    SECONDARY,
    /** Part of the water lies in chunks that are not loaded: the last result stays. */
    UNLOADED,
    /** Not scanned yet (just placed or loaded). */
    UNKNOWN;

    public String key() {
        return name().toLowerCase(Locale.ROOT);
    }

    public static PondStatus byKey(String key) {
        for (PondStatus s : values()) if (s.key().equals(key)) return s;
        return UNKNOWN;
    }
}
