package org.overengineer.bettacraft.pond;

import java.lang.reflect.Method;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import org.overengineer.bettacraft.tank.TankTemperature;

/**
 * M71: the weather at a pond. The air temperature comes from the biome ({@link TankTemperature#ambientFromBiome}), the time of
 * day ({@link TankTemperature#dayNightOffset}) and, with Serene Seasons, the season (read by reflection from
 * {@code sereneseasons.api.season.SeasonHelper}, no compile dependency). Rain and sun from the level. Every value has a test
 * seam ({@link Overrides}, one per pump, so GameTests side by side do not disturb each other; {@link #seasonOverride} for
 * all).
 */
public final class PondClimate {
    private PondClimate() {}

    /** The pump's own test seams (null: the real value). */
    public static final class Overrides {
        /** Air temperature in C (biome, day and season together). */
        @Nullable
        public Float air;
        @Nullable
        public Boolean raining;
        @Nullable
        public Boolean day;
        /** "This block is open water" instead of the biome tag. */
        @Nullable
        public java.util.function.Predicate<BlockPos> open;
    }

    /** Test seam: the Serene Seasons sub-season (e.g. {@code MID_WINTER}) as if the mod were there; null: ask the mod. */
    @Nullable
    public static volatile String seasonOverride;

    private static volatile boolean looked;
    @Nullable
    private static Method stateOf, subSeason;

    /** Degrees the sub-seasons of Serene Seasons add to the air (winter cold enough to freeze a temperate pond). */
    public static float seasonOffset(String subSeason) {
        return switch (subSeason) {
            case "EARLY_SPRING" -> -3;
            case "MID_SPRING" -> 0;
            case "LATE_SPRING" -> 2;
            case "EARLY_SUMMER" -> 4;
            case "MID_SUMMER" -> 6;
            case "LATE_SUMMER" -> 4;
            case "EARLY_AUTUMN" -> 1;
            case "MID_AUTUMN" -> -2;
            case "LATE_AUTUMN" -> -6;
            case "EARLY_WINTER" -> -11;
            case "MID_WINTER" -> -15;
            case "LATE_WINTER" -> -10;
            default -> 0;
        };
    }

    /** The sub-season of Serene Seasons (its enum name), or null without the mod. */
    @Nullable
    public static String subSeason(Level level) {
        String o = seasonOverride;
        if (o != null) return o;
        if (!looked) {
            looked = true;
            try {
                Class<?> helper = Class.forName("sereneseasons.api.season.SeasonHelper");
                stateOf = helper.getMethod("getSeasonState", Level.class);
                subSeason = stateOf.getReturnType().getMethod("getSubSeason");
            } catch (ReflectiveOperationException | LinkageError e) {
                stateOf = null;
            }
        }
        if (stateOf == null) return null;
        try {
            Object state = stateOf.invoke(null, level);
            Object sub = state == null ? null : subSeason.invoke(state);
            return sub instanceof Enum<?> en ? en.name() : null;
        } catch (ReflectiveOperationException | RuntimeException e) {
            return null;
        }
    }

    /** The air over the pond at {@code pos} in C. */
    public static float air(ServerLevel level, BlockPos pos, @Nullable Overrides o) {
        if (o != null && o.air != null) return o.air;
        float t = TankTemperature.ambientFromBiome(level.getBiome(pos).value().getBaseTemperature());
        if (level.dimensionType().hasSkyLight() && !level.dimensionType().hasFixedTime()) t += TankTemperature.dayNightOffset(level.getOverworldClockTime());
        String s = subSeason(level);
        if (s != null) t += seasonOffset(s);
        return t;
    }

    /** Whether it rains on the pond at {@code pos} (an open surface block above it). */
    public static boolean raining(ServerLevel level, BlockPos surfaceAbove, @Nullable Overrides o) {
        if (o != null && o.raining != null) return o.raining;
        return level.isRainingAt(surfaceAbove);
    }

    /** Whether the sun is up over the pond. */
    public static boolean day(ServerLevel level, @Nullable Overrides o) {
        if (o != null && o.day != null) return o.day;
        return level.isBrightOutside();
    }
}
