package org.overengineer.bettacraft.pond;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import org.overengineer.bettacraft.tank.TankData;

/**
 * M71: the water values of a pond, saved in its pump. Like a tank's data: temperature, quality, nitrate, oxygen, salt and
 * the log; besides them the virtual water level (percent of the dug water; rain tops it up, the sun lets it evaporate, no
 * blocks are added or taken away) and the target of its heaters.
 * <p>
 * Saved as a compound with a version ({@link #VERSION}); every field is read with a default, so older or newer pumps load
 * (a newer version keeps what it knows).
 */
public final class PondData {
    /** Version of the saved compound (1: M71; 2: M72, {@code ext_told}). */
    public static final int VERSION = 2;
    public static final int MAX_LOG = TankData.MAX_LOG;

    UUID id = UUID.randomUUID();
    /** Water temperature (C); NaN until the first care step sets it to the air. */
    float waterTemp = Float.NaN;
    float targetTemp = 26.0F;
    float quality = 1.0F;
    float nitrate = 0.0F;
    /** Oxygen in mg/L; NaN until the first care step sets it to saturation. */
    float oxygen = Float.NaN;
    float salinity = 0.0F;
    /** Water level in percent of the dug water (0..100). */
    double levelPct = 100.0;
    boolean intakeSponge;
    /** Game time of the last water change of the controller (Long.MIN_VALUE: none yet). */
    long lastChange = Long.MIN_VALUE;
    /** Breeding readiness of the pond's pairs (bettas, days). */
    double bettaReady;
    /** Whether the pond was a working pond once (the advancement, the "formed" log line). */
    boolean formed;
    /**
     * M72: the log said that the external filters on the lines do nothing for a pond (once, again after they were gone). A pond of
     * M71 (version 1) has not been told: its first care step with an external filter on its lines logs it.
     */
    boolean externalTold;
    final List<TankData.LogEntry> log = new ArrayList<>();

    public UUID id() {
        return id;
    }

    public float waterTemp() {
        return waterTemp;
    }

    public void setWaterTemp(float t) {
        waterTemp = t;
    }

    public float targetTemp() {
        return targetTemp;
    }

    public void setTargetTemp(float t) {
        targetTemp = org.overengineer.bettacraft.tank.TankTemperature.clampTarget(t);
    }

    public float quality() {
        return quality;
    }

    public void setQuality(float q) {
        quality = Math.max(0, Math.min(1, q));
    }

    public float nitrate() {
        return nitrate;
    }

    public void setNitrate(float n) {
        nitrate = Math.max(0, Math.min(1000, n));
    }

    public float oxygen() {
        return oxygen;
    }

    public void setOxygen(float o) {
        oxygen = o;
    }

    public float salinity() {
        return salinity;
    }

    public void setSalinity(float s) {
        salinity = org.overengineer.bettacraft.tank.Salinity.clampSalinity(s);
    }

    public double levelPct() {
        return levelPct;
    }

    public void setLevelPct(double l) {
        levelPct = Math.max(0, Math.min(100, l));
    }

    public boolean intakeSponge() {
        return intakeSponge;
    }

    public List<TankData.LogEntry> log() {
        return log;
    }

    public void addLog(long time, String key, String... args) {
        log.add(new TankData.LogEntry(time, key, List.of(args)));
        while (log.size() > MAX_LOG) log.removeFirst();
    }

    public CompoundTag save() {
        CompoundTag t = new CompoundTag();
        t.putInt("v", VERSION);
        org.overengineer.bettacraft.util.NbtCompat.putUUID(t, "id", id);
        if (!Float.isNaN(waterTemp)) t.putFloat("temp", waterTemp);
        t.putFloat("target", targetTemp);
        t.putFloat("quality", quality);
        t.putFloat("nitrate", nitrate);
        if (!Float.isNaN(oxygen)) t.putFloat("oxygen", oxygen);
        t.putFloat("salinity", salinity);
        t.putDouble("level", levelPct);
        t.putBoolean("sponge", intakeSponge);
        if (lastChange != Long.MIN_VALUE) t.putLong("last_change", lastChange);
        t.putDouble("betta_ready", bettaReady);
        t.putBoolean("formed", formed);
        t.putBoolean("ext_told", externalTold); // M72
        ListTag lg = new ListTag();
        for (TankData.LogEntry e : log) {
            CompoundTag x = new CompoundTag();
            x.putLong("t", e.time());
            x.putString("k", e.key());
            ListTag a = new ListTag();
            for (String s : e.args()) a.add(StringTag.valueOf(s));
            x.put("a", a);
            lg.add(x);
        }
        t.put("log", lg);
        return t;
    }

    public static PondData load(CompoundTag t) {
        PondData d = new PondData();
        if (org.overengineer.bettacraft.util.NbtCompat.hasUUID(t, "id")) d.id = org.overengineer.bettacraft.util.NbtCompat.getUUID(t, "id");
        d.waterTemp = t.contains("temp") ? t.getFloatOr("temp", 0f) : Float.NaN;
        if (t.contains("target")) d.targetTemp = t.getFloatOr("target", 0f);
        if (t.contains("quality")) d.quality = t.getFloatOr("quality", 0f);
        d.nitrate = t.getFloatOr("nitrate", 0f);
        d.oxygen = t.contains("oxygen") ? t.getFloatOr("oxygen", 0f) : Float.NaN;
        d.salinity = t.getFloatOr("salinity", 0f);
        d.levelPct = t.contains("level") ? t.getDoubleOr("level", 0.0) : 100.0;
        d.intakeSponge = t.getBooleanOr("sponge", false);
        d.lastChange = t.contains("last_change") ? t.getLongOr("last_change", 0L) : Long.MIN_VALUE;
        d.bettaReady = t.getDoubleOr("betta_ready", 0.0);
        d.formed = t.getBooleanOr("formed", false);
        d.externalTold = t.getIntOr("v", 0) >= 2 && t.getBooleanOr("ext_told", false); // M72: an M71 pond (v1) is told once
        ListTag lg = t.getListOrEmpty("log");
        for (int i = Math.max(0, lg.size() - MAX_LOG); i < lg.size(); i++) {
            CompoundTag x = lg.getCompoundOrEmpty(i);
            List<String> args = new ArrayList<>();
            ListTag a = x.getListOrEmpty("a");
            for (int j = 0; j < a.size(); j++) args.add(a.getStringOr(j, ""));
            d.log.add(new TankData.LogEntry(x.getLongOr("t", 0L), x.getStringOr("k", ""), List.copyOf(args)));
        }
        return d;
    }
}
