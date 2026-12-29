package org.overengineer.bettacraft.tank;

import net.minecraft.server.level.ServerLevel;
import org.overengineer.bettacraft.config.Feature;
import org.overengineer.bettacraft.config.Features;
import org.overengineer.bettacraft.plumbing.LevelSensorBlockEntity;
import org.overengineer.bettacraft.plumbing.WaterChangerBlockEntity;
import org.overengineer.bettacraft.terrarium.TankClimate;
import org.overengineer.bettacraft.terrarium.TerrariumMode;
import org.overengineer.bettacraft.terrarium.WaterLimit;

/**
 * M84.2 (point 3, F5): the water level a tank is topped up to (by the hired aquarist), in mB:
 * <ol>
 *   <li>the target set in the Water tab of the menu ("use the level now"),</li>
 *   <li>the target of a level sensor at the tank,</li>
 *   <li>the fill mark: the level after the last filling or draining by hand, pipes or a water change controller,</li>
 *   <li>else automatic: full; a paludarium or terrarium up to the top of its water part (the land stays dry).</li>
 * </ol>
 * Never above the capacity or the limit of a fixed terrarium or paludarium, and in a tank with land (automatic paludarium or terrarium)
 * never above its water part, whatever the source. A target is always whole bottles (rounded up, a full tank
 * stays full), so it can be reached.
 */
public final class TankWaterTarget {
    public static final long BOTTLE_MB = TankInteractions.BOTTLE_MB;

    private TankWaterTarget() {}

    /** Where the target comes from (the menu says it). */
    public enum Source { MENU, SENSOR, MARK, AUTO }

    public record Target(long mb, Source source) {}

    public static Target of(ServerLevel level, TankBlockEntity c) {
        TankData t = c.getTank();
        long want;
        Source src;
        long sensor = sensorTarget(level, c);
        if (t.waterTarget() >= 0) {
            want = t.waterTarget();
            src = Source.MENU;
        } else if (sensor >= 0) {
            want = sensor;
            src = Source.SENSOR;
        } else if (t.fillMark() >= 0) {
            want = t.fillMark();
            src = Source.MARK;
        } else {
            want = automatic(level, c);
            src = Source.AUTO;
        }
        if (WaterLimit.limits(t)) want = Math.min(want, Math.max(0, WaterLimit.maxWaterMb(level, c)));
        else if (hasLand(t)) {
            // M84.2 follow-up: a paludarium or terrarium keeps its land dry whatever the target says: at most its water part, in
            // whole bottles below it (never rounded up over the land)
            long part = src == Source.AUTO ? want : automatic(level, c);
            if (want >= part) return new Target(Math.max(0, part / BOTTLE_MB * BOTTLE_MB), src);
        }
        return new Target(roundUp(Math.max(0, want), t.capacityMb()), src);
    }

    public static long mb(ServerLevel level, TankBlockEntity c) {
        return of(level, c).mb();
    }

    /** A tank whose land the climate sees (an automatic paludarium or terrarium). */
    private static boolean hasLand(TankData t) {
        TerrariumMode mode = t.terrariumMode();
        return mode != null && mode.hasLand() && TankClimate.enabled();
    }

    /** Automatic: full, a tank with land up to the top of its water part (the highest surface that leaves its land dry). */
    public static long automatic(ServerLevel level, TankBlockEntity c) {
        TankData t = c.getTank();
        if (WaterLimit.limits(t)) return Math.max(0, WaterLimit.maxWaterMb(level, c));
        TerrariumMode mode = t.terrariumMode();
        if (mode == null || !mode.hasLand() || !TankClimate.enabled()) return t.capacityMb();
        if (c.climateTops == null) TankClimate.scanNow(level, c);
        int[] tops = c.climateTops == null ? new int[0] : c.climateTops;
        var th = TankClimate.thresholds();
        double share = mode == TerrariumMode.TERRARIUM ? th.terrarium() : th.paludarium();
        var r = org.overengineer.bettacraft.tank.interior.InteriorRegions.get(level.getServer()).get(t.regionId());
        long mb = WaterLimit.waterFor(t, WaterLimit.maxSurface(tops, share), r != null ? r.scale() : t.scale());
        return Math.max(0, Math.min(t.capacityMb(), mb));
    }

    /** The highest target of the level sensors at the tank (-1: none, or top-off off). */
    public static long sensorTarget(ServerLevel level, TankBlockEntity c) {
        if (!Features.enabled(Feature.TOP_OFF)) return -1;
        long best = -1;
        for (LevelSensorBlockEntity s : WaterChangerBlockEntity.sensorsOf(level, c)) best = Math.max(best, c.getTank().capacityMb() * s.target() / 100);
        return best;
    }

    /** Whether a water change controller tops this tank off through a level sensor (then the aquarist leaves it to the controller). */
    public static boolean toppedByController(ServerLevel level, TankBlockEntity c) {
        if (!Features.enabled(Feature.TOP_OFF)) return false;
        for (LevelSensorBlockEntity s : WaterChangerBlockEntity.sensorsOf(level, c)) if (s.served()) return true;
        return false;
    }

    /** {@code mb} rounded up to whole bottles; a level within a bottle of the capacity is the capacity. */
    public static long roundUp(long mb, long capacity) {
        if (mb >= capacity) return capacity;
        long r = (mb + BOTTLE_MB - 1) / BOTTLE_MB * BOTTLE_MB;
        return Math.min(r, capacity);
    }
}
