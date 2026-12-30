package org.overengineer.bettacraft.pond;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.overengineer.bettacraft.config.Feature;
import org.overengineer.bettacraft.config.Features;
import org.overengineer.bettacraft.config.ServerConfig;
import org.overengineer.bettacraft.entity.betta.BettaCare;
import org.overengineer.bettacraft.entity.betta.BettaEntity;
import org.overengineer.bettacraft.entity.betta.LifeStage;
import org.overengineer.bettacraft.entity.tankmate.TankmateEntity;
import org.overengineer.bettacraft.equipment.AirSource;
import org.overengineer.bettacraft.tank.TankAeration;
import org.overengineer.bettacraft.tank.TankBreeding;
import org.overengineer.bettacraft.tank.TankCare;
import org.overengineer.bettacraft.tank.TankData;
import org.overengineer.bettacraft.tank.TankNitrate;
import org.overengineer.bettacraft.tank.TankWater;
import org.overengineer.bettacraft.tankmates.TankmateBreeding;
import org.overengineer.bettacraft.tankmates.TankmateSpecies;

/**
 * M71 part D: what the pond menu shows, built on the server ({@link #build}) from the pump's state (the same values as
 * {@link PondSnapshot}, plus the animals, the breeding and the devices as lines) and read on the client ({@link #read}).
 * Lines are translation keys with string arguments (an argument "@key" is translated too, {@link TankCare#argComponent}).
 */
public final class PondMenuView {
    public static final int LOG_LINES = 60;

    /** A line of the breeding or devices tab: a translation key, its arguments and a colour. */
    public record Line(String key, List<String> args, int color) {
        public Component text() {
            return Component.translatable(key, args.stream().map(TankCare::argComponent).toArray());
        }

        CompoundTag save() {
            CompoundTag t = new CompoundTag();
            t.putString("k", key);
            ListTag a = new ListTag();
            for (String s : args) a.add(StringTag.valueOf(s));
            t.put("a", a);
            t.putInt("c", color);
            return t;
        }

        static Line load(CompoundTag t) {
            List<String> a = new ArrayList<>();
            ListTag l = t.getListOrEmpty("a");
            for (int i = 0; i < l.size(); i++) a.add(l.getStringOr(i, ""));
            return new Line(t.getStringOr("k", ""), List.copyOf(a), t.getIntOr("c", 0));
        }
    }

    /** One animal of the pond as the animals tab lists it. */
    public record Animal(UUID id, String typeKey, String name, boolean betta, String sex, String stage, float health, float satiation, float hp,
                         boolean sick, int generation, boolean big, int marks, String group) {
        public Component displayName() {
            return name.isEmpty() ? Component.translatable(typeKey) : Component.literal(name);
        }
    }

    public static final int GOOD = 0x80FF80, WARN = 0xFFE080, BAD = 0xFF7070, INFO = 0xE0E0E0, DIM = 0xA0A0A0, AQUA = 0x80E0FF;

    public BlockPos pos = BlockPos.ZERO;
    public PondStatus status = PondStatus.UNKNOWN;
    @Nullable
    public BlockPos primary;
    public int maxBlocks, waterBlocks, surface, sky, ice, depth, sizeX, sizeY, sizeZ, plants, animals;
    public List<String> substrate = List.of();
    public float waterTemp = Float.NaN, airTemp = Float.NaN, targetTemp, quality, nitrate, oxygen = Float.NaN, salinity;
    public double level, trend, stocking, room, filterBlocks, oxygenExchange, heaterBlocks, coolerBlocks;
    public boolean frozen, raining, crowded, sponge, nature, devicesOn, breedingOn, waterBad, day, salty;
    public float nitrateStress, nitrateLethal;
    public int lowLevel;
    public List<Animal> inhabitants = List.of();
    public List<Line> breeding = List.of();
    public List<Line> devices = List.of();
    public List<TankData.LogEntry> log = List.of();
    /** M74: the role of each pump side ({@link PondFaceRole} ordinal, by {@code Direction.get3DDataValue()}) and the lines at it. */
    public int[] faces = new int[6], faceLanes = new int[6];
    /** M74: the M72 rule still holds for this pump (an older world, no role set yet). */
    public boolean legacyLines;
    /** M85 (2, F8 b): the population limits of the pond by group and whether the switch is on. */
    public final java.util.Map<String, Integer> limits = new java.util.HashMap<>();
    public boolean limitOn;

    public int limit(String key) {
        return limits.getOrDefault(key, -1);
    }

    // ------------------------------------------------------------------ server

    private static float r1(double v) {
        return Math.round(v * 10) / 10.0F;
    }

    private static String f1(double v) {
        return String.format(Locale.ROOT, "%.1f", v);
    }

    private static String pct(double v) {
        return String.valueOf(Math.round(v * 100));
    }

    public static CompoundTag build(ServerPlayer player, PondPumpBlockEntity be) {
        ServerLevel level = player.level();
        PondScan.Result r = be.scan;
        PondData d = be.data;
        CompoundTag out = new CompoundTag();
        out.putLong("pos", be.getBlockPos().asLong());
        out.putString("status", be.status.key());
        if (be.primary != null) out.putLong("primary", be.primary.asLong());
        out.putInt("max", ServerConfig.getOr(ServerConfig.POND_MAX_WATER_BLOCKS, 1024));
        out.putBoolean("nature", Features.enabled(Feature.POND_NATURE));
        out.putBoolean("devices_on", PondDevices.enabled());
        out.putBoolean("breeding_on", Features.enabled(Feature.POND_BREEDING));
        out.putBoolean("salty", Features.enabled(Feature.SALTWATER));
        if (r != null) {
            out.putInt("water", r.waterBlocks());
            out.putInt("surface", r.surface().length);
            out.putInt("sky", r.skySurface().length);
            out.putInt("depth", r.depth());
            if (r.min() != null && r.max() != null) {
                out.putIntArray("size", new int[]{r.max().getX() - r.min().getX() + 1, r.max().getY() - r.min().getY() + 1, r.max().getZ() - r.min().getZ() + 1});
            }
            out.putInt("plants", r.plants().size());
            ListTag sub = new ListTag();
            r.substrate().entrySet().stream().sorted(Map.Entry.<String, Integer>comparingByValue().reversed()).limit(3)
                    .forEach(e -> sub.add(StringTag.valueOf(e.getKey() + "=" + e.getValue())));
            out.put("substrate", sub);
        }
        out.putInt("ice", be.iceBlocks);
        out.putFloat("temp", r1(be.waterTemp()));
        if (!Float.isNaN(be.airTemp)) out.putFloat("air", r1(be.airTemp));
        out.putFloat("target", d.targetTemp);
        out.putFloat("quality", d.quality);
        out.putBoolean("bad", PondCare.waterBad(be));
        out.putFloat("nitrate", r1(d.nitrate));
        out.putFloat("no3_stress", (float) TankNitrate.stressFrom());
        out.putFloat("no3_lethal", (float) TankNitrate.lethalFrom());
        if (TankAeration.enabled() && !Float.isNaN(d.oxygen)) out.putFloat("oxygen", r1(d.oxygen));
        out.putFloat("salinity", r1(d.salinity));
        out.putDouble("level", Math.round(d.levelPct * 10) / 10.0);
        out.putInt("low_level", ServerConfig.getOr(ServerConfig.POND_LOW_LEVEL_BELOW, 40));
        out.putDouble("trend", Math.round(PondCare.levelTrendPerDay(level, be) * 10) / 10.0);
        out.putBoolean("day", PondClimate.day(level, be.overrides));
        out.putBoolean("frozen", be.frozen());
        out.putBoolean("raining", be.rainingNow);
        out.putBoolean("crowded", be.crowded);
        out.putBoolean("sponge", d.intakeSponge);
        out.putDouble("stocking", Math.round(be.stocking * 10) / 10.0);
        double volume = Math.max(1.0, (r == null ? 0 : r.waterBlocks()) * d.levelPct / 100.0);
        out.putDouble("room", Math.round(volume / ServerConfig.getOr(ServerConfig.POND_BLOCKS_PER_FISH, 4.0) * 10) / 10.0);
        out.putDouble("filter", Math.round(be.filterBlocks));
        out.putDouble("o2x", Math.round(be.oxygenExchange * 100) / 100.0);
        PondDevices.Devices dev = be.devices;
        out.putDouble("heater_blocks", dev.heaterBlocks());
        out.putDouble("cooler_blocks", dev.coolerBlocks());

        List<Entity> live = be.status == PondStatus.POND ? PondCare.inhabitants(level, be) : List.of();
        out.putInt("animals", live.size());
        ListTag inh = new ListTag();
        for (Entity e : live) {
            CompoundTag a = animal(e);
            int m = org.overengineer.bettacraft.tank.menu.StatusMarks.of(e, live, level.getGameTime()); // M82.1
            if (m != 0) a.putByte("marks", (byte) m);
            a.putString("pg", org.overengineer.bettacraft.tank.PopulationLimit.key(e)); // M85 (2)
            inh.add(a);
        }
        out.put("inhabitants", inh);
        out.putBoolean("limit_on", org.overengineer.bettacraft.tank.PopulationLimit.on()); // M85 (2, F8 b)
        CompoundTag lims = new CompoundTag();
        d.groupLimits().forEach(lims::putInt);
        out.put("limits", lims);
        out.put("breeding", lines(breedingLines(be, live)));
        out.put("devices", lines(deviceLines(be, dev)));
        int[] faces = new int[6], lanes = new int[6];
        for (net.minecraft.core.Direction dir : net.minecraft.core.Direction.values()) faces[dir.get3DDataValue()] = d.role(dir).ordinal();
        for (PondLines.Lane l : dev.lanes()) lanes[l.face().get3DDataValue()]++;
        out.putIntArray("faces", faces); // M74
        out.putIntArray("face_lanes", lanes);
        out.putBoolean("legacy_lines", d.legacyLines());

        ListTag lg = new ListTag();
        List<TankData.LogEntry> entries = d.log;
        for (int k = Math.max(0, entries.size() - LOG_LINES); k < entries.size(); k++) {
            TankData.LogEntry e = entries.get(k);
            CompoundTag c = new CompoundTag();
            c.putLong("t", e.time());
            c.putString("k", e.key());
            ListTag a = new ListTag();
            for (String s : e.args()) a.add(StringTag.valueOf(s));
            c.put("a", a);
            lg.add(c);
        }
        out.put("log", lg);
        return out;
    }

    private static ListTag lines(List<Line> lines) {
        ListTag l = new ListTag();
        for (Line x : lines) l.add(x.save());
        return l;
    }

    private static CompoundTag animal(Entity e) {
        CompoundTag t = new CompoundTag();
        org.overengineer.bettacraft.util.NbtCompat.putUUID(t, "id", e.getUUID());
        t.putString("type", e.getType().getDescriptionId());
        if (e.hasCustomName()) t.putString("name", e.getCustomName().getString());
        float hp = e instanceof LivingEntity le ? le.getHealth() / Math.max(1F, le.getMaxHealth()) : 1F;
        float health = hp, sat = 1F;
        boolean sick = false;
        String sex = "", stage = e instanceof LivingEntity le && le.isBaby() ? LifeStage.JUVENILE.id() : LifeStage.ADULT.id();
        int gen = 0;
        if (e instanceof BettaEntity b) {
            t.putBoolean("betta", true);
            health = b.health().healthFraction(BettaCare.params());
            sat = b.health().satiation(BettaCare.params());
            sick = b.health().isSick();
            sex = b.isFemale() ? "f" : "m";
            stage = b.lifeStage().id();
            gen = b.getBettaData().generation();
        } else if (e instanceof TankmateEntity m) {
            health = m.health().healthFraction(BettaCare.params());
            sat = m.health().satiation(BettaCare.params());
            sick = m.health().isSick();
            sex = m.isFemale() ? "f" : "m";
            stage = m.lifeStage().id();
            gen = m.generation();
        }
        t.putString("sex", sex);
        t.putString("stage", stage);
        t.putFloat("health", Math.round(health * 100) / 100F);
        t.putFloat("sat", Math.round(sat * 100) / 100F);
        t.putFloat("hp", Math.round(hp * 100) / 100F);
        t.putBoolean("sick", sick);
        t.putInt("gen", gen);
        t.putBoolean("big", org.overengineer.bettacraft.big.BigAnimals.isBig(e));
        return t;
    }

    /** The lines of the breeding tab: the conditions, each pair and its readiness, the last young. */
    static List<Line> breedingLines(PondPumpBlockEntity be, List<Entity> live) {
        List<Line> out = new ArrayList<>();
        String k = "gui.bettacraft.pond.breed.";
        if (!Features.enabled(Feature.POND_BREEDING)) {
            out.add(new Line(k + "off", List.of(), DIM));
            return out;
        }
        if (be.status != PondStatus.POND) {
            out.add(new Line(k + "no_pond", List.of(), WARN));
            return out;
        }
        boolean bad = PondCare.waterBad(be);
        out.add(new Line(k + (bad ? "water_bad" : "water_ok"), List.of(), bad ? BAD : GOOD));
        int max = ServerConfig.getOr(ServerConfig.POND_MAX_ANIMALS, 96);
        out.add(new Line(k + "room", List.of(String.valueOf(live.size()), String.valueOf(max)), live.size() >= max ? BAD : INFO));
        out.add(new Line(k + "plants", List.of(pct(PondBreeding.survival(be))), INFO));
        float t = be.waterTemp();
        // bettas
        int males = 0, females = 0, fitM = 0, fitF = 0;
        for (Entity e : live) {
            if (!(e instanceof BettaEntity b) || !b.isAdult()) continue;
            boolean fit = TankBreeding.fit(b);
            if (b.isFemale()) {
                females++;
                if (fit && b.breeding().cooldown() <= 0) fitF++;
            } else {
                males++;
                if (fit) fitM++;
            }
        }
        if (males + females > 0) {
            out.add(new Line(k + "bettas", List.of(String.valueOf(fitM), String.valueOf(males), String.valueOf(fitF), String.valueOf(females)), AQUA));
            boolean tempOk = t >= TankBreeding.minTemp() - 1e-4 && t <= TankBreeding.maxTemp() + 1e-4;
            out.add(new Line(k + (tempOk ? "temp_ok" : "temp_off"), List.of(f1(TankBreeding.minTemp()), f1(TankBreeding.maxTemp())), tempOk ? GOOD : WARN));
            if (fitM > 0 && fitF > 0 && tempOk && !bad) {
                out.add(new Line(k + "ready", List.of(pct(Math.min(1.0, be.data.bettaReady / PondBreeding.bettaDays()))), GOOD));
            } else {
                out.add(new Line(k + "no_pair", List.of(), DIM));
            }
        }
        // tankmates by species
        Map<TankmateSpecies, List<TankmateEntity>> by = new EnumMap<>(TankmateSpecies.class);
        for (Entity e : live) if (e instanceof TankmateEntity m) by.computeIfAbsent(m.species(), x -> new ArrayList<>()).add(m);
        for (var en : by.entrySet()) {
            TankmateSpecies s = en.getKey();
            String name = "@" + s.translationKey();
            if (s.breeding() == TankmateSpecies.Breeding.NONE) {
                out.add(new Line(k + "species_none", List.of(name), DIM));
                continue;
            }
            int m = 0, f = 0, fm = 0, ff = 0;
            double ready = 0;
            for (TankmateEntity x : en.getValue()) {
                if (!x.isAdult()) continue;
                boolean fit = TankmateBreeding.fit(x);
                if (x.isFemale()) {
                    f++;
                    if (fit && x.breeding().cooldown() <= 0) {
                        ff++;
                        ready = Math.max(ready, x.breeding().ready());
                    }
                } else {
                    m++;
                    if (fit) fm++;
                }
            }
            boolean tempOk = s.breedingTemp(t);
            int color = fm > 0 && ff > 0 && tempOk && !bad ? GOOD : WARN;
            out.add(new Line(k + "species", List.of(name, String.valueOf(fm), String.valueOf(m), String.valueOf(ff), String.valueOf(f),
                    f1(s.breedMin()), f1(s.breedMax())), color));
            if (fm > 0 && ff > 0 && tempOk && !bad) out.add(new Line(k + "species_ready", List.of(pct(Math.min(1.0, ready / PondBreeding.TANKMATE_DAYS))), GOOD));
            else if (!tempOk) out.add(new Line(k + "species_temp", List.of(f1(t)), WARN));
        }
        if (males + females == 0 && by.isEmpty()) out.add(new Line(k + "nobody", List.of(), DIM));
        // the last young
        for (int i = be.data.log.size() - 1; i >= 0; i--) {
            TankData.LogEntry e = be.data.log.get(i);
            if (e.key().endsWith("pond.betta_young") || e.key().endsWith("pond.tm_young")) {
                List<String> args = new ArrayList<>();
                args.add(String.valueOf(e.time() / 24000L + 1));
                args.add("@" + e.key());
                out.add(new Line(k + "last", args, AQUA));
                out.add(new Line(e.key(), e.args(), AQUA));
                break;
            }
        }
        return out;
    }

    /** The lines of the devices tab: the pump itself, every device on its lines and what it gives. */
    static List<Line> deviceLines(PondPumpBlockEntity be, PondDevices.Devices dev) {
        List<Line> out = new ArrayList<>();
        String k = "gui.bettacraft.pond.dev.";
        out.add(new Line(k + "pump", List.of(String.valueOf(ServerConfig.getOr(ServerConfig.POND_PUMP_FILTER_BLOCKS, 16)),
                be.data.intakeSponge ? "@gui.bettacraft.pond.dev.sponge_yes" : "@gui.bettacraft.pond.dev.sponge_no"), be.data.intakeSponge ? INFO : WARN));
        if (!PondDevices.enabled()) {
            out.add(new Line(k + "off", List.of(), DIM));
            return out;
        }
        out.add(new Line(k + "lines", List.of(String.valueOf(dev.lines().size())), dev.lines().isEmpty() ? DIM : INFO));
        // M72: the multiblock filters (their share of the pond, the cleaning and their pond heater and cooler segments)
        for (org.overengineer.bettacraft.filter.FilterPumpHeadBlockEntity f : dev.filters()) {
            org.overengineer.bettacraft.filter.FilterPumpHeadBlockEntity.PondLink link = null;
            for (var l : f.pondLinks()) if (l.pump().equals(be.getBlockPos())) link = l;
            if (link == null || f.problem() != org.overengineer.bettacraft.filter.MultiblockFilter.Problem.NONE) {
                String why = f.problem() != org.overengineer.bettacraft.filter.MultiblockFilter.Problem.NONE
                        ? "@gui.bettacraft.mb_filter.problem." + f.problem().name().toLowerCase(java.util.Locale.ROOT) : "@gui.bettacraft.pond.dev.mb_filter_idle";
                out.add(new Line(k + "mb_filter_off", List.of(String.valueOf(f.chambers()), why), WARN));
            } else {
                out.add(new Line(k + "mb_filter", List.of(String.valueOf(f.chambers()), String.valueOf(Math.round(link.clean())), String.valueOf(link.percent())), INFO));
            }
            if (f.heaterCount() + f.coolerCount() > 0) {
                out.add(new Line(k + "mb_heaters", List.of(String.valueOf(f.heaterCount()), String.valueOf(f.heatBlocks()), String.valueOf(f.coolerCount()),
                        String.valueOf(f.coolBlocks())), AQUA));
            }
            if (f.heatNoPower()) out.add(new Line(k + "mb_heat_no_power", List.of(), WARN));
        }
        // M72: external filters do nothing for a pond
        if (!dev.externalFilters().isEmpty()) out.add(new Line(k + "external_off", List.of(String.valueOf(dev.externalFilters().size())), WARN));
        for (AirSource a : dev.airPumps()) {
            String name = a instanceof BlockEntity b ? "@" + b.getBlockState().getBlock().getDescriptionId() : "@block.bettacraft.air_pump";
            out.add(new Line(k + "air", List.of(name, pct(a.airShare()), String.valueOf(ServerConfig.getOr(ServerConfig.AIR_OUTLETS_PER_PUMP, 4))),
                    a.airShare() > 0 ? INFO : WARN));
        }
        for (var p : dev.waterPumps()) out.add(new Line(k + "water_pump", List.of("@" + p.getBlockState().getBlock().getDescriptionId()), INFO));
        var c = dev.changer();
        if (c != null) {
            out.add(new Line(k + (c.enabled() ? "changer" : "changer_off"), List.of(String.valueOf(c.share()), String.valueOf(c.intervalDays())), c.enabled() ? INFO : DIM));
        }
        for (var s : dev.sensors()) out.add(new Line(k + "sensor", List.of(String.valueOf(s.target())), INFO));
        // M74: filters that reach the pond with only one of their ways, the water features
        for (PondDevices.Issue i : dev.issues()) {
            out.add(new Line(k + "mb_filter_" + i.key(), List.of(i.head().getX() + ", " + i.head().getY() + ", " + i.head().getZ()), WARN));
        }
        for (PondLines.Lane l : dev.lanes()) {
            if (l.use() == PondLines.Use.WRONG || l.use() == PondLines.Use.UNSET) {
                out.add(new Line(k + "lane_" + l.use().key(), List.of("@direction.bettacraft." + l.face().getSerializedName(), "@" + be.data.role(l.face()).nameKey()), WARN));
            }
        }
        var fr = be.waterFeatures();
        for (org.overengineer.bettacraft.pond.feature.PondWaterFeatures.Feed f : dev.features()) {
            var x = f.first();
            String name = "@" + x.getBlockState().getBlock().getDescriptionId();
            String src = f.source() == org.overengineer.bettacraft.pond.feature.WaterFeatureBlockEntity.Source.PUMP ? "@gui.bettacraft.pond.dev.feature_by_pump" : "@gui.bettacraft.pond.dev.feature_by_filter";
            boolean run = x.running();
            out.add(new Line(k + "feature_" + x.state().key(), List.of(name, src, String.valueOf(x.flow()), String.valueOf(f.chain().size())), run ? AQUA : WARN));
        }
        if (!dev.features().isEmpty()) {
            out.add(new Line(k + "features_total", List.of(String.valueOf(fr.running()), String.valueOf(fr.total()), f1(fr.oxygen()), String.valueOf(fr.fePerTick())),
                    fr.noPower() ? WARN : INFO));
        }
        if (dev.filters().isEmpty() && dev.externalFilters().isEmpty() && dev.airPumps().isEmpty() && dev.waterPumps().isEmpty() && c == null && dev.sensors().isEmpty()
                && dev.features().isEmpty() && dev.issues().isEmpty()) {
            out.add(new Line(k + "none", List.of(), DIM));
        }
        out.add(new Line(k + "total_filter", List.of(String.valueOf(Math.round(be.filterBlocks)), String.valueOf(be.scan == null ? 0 : be.scan.waterBlocks())),
                be.scan != null && be.filterBlocks < be.scan.waterBlocks() ? WARN : GOOD));
        out.add(new Line(k + "total_heat", List.of(String.valueOf(dev.heaters()), String.valueOf(Math.round(be.heatBlocks)), String.valueOf(Math.round(be.coolBlocks)),
                f1(be.data.targetTemp)), INFO));
        return out;
    }

    // ------------------------------------------------------------------ client

    public static PondMenuView read(CompoundTag t) {
        PondMenuView v = new PondMenuView();
        v.pos = BlockPos.of(t.getLongOr("pos", 0L));
        v.status = PondStatus.byKey(t.getStringOr("status", ""));
        v.primary = t.contains("primary") ? BlockPos.of(t.getLongOr("primary", 0L)) : null;
        v.maxBlocks = t.getIntOr("max", 0);
        v.nature = t.getBooleanOr("nature", false);
        v.devicesOn = t.getBooleanOr("devices_on", false);
        v.breedingOn = t.getBooleanOr("breeding_on", false);
        v.salty = t.getBooleanOr("salty", false);
        v.waterBlocks = t.getIntOr("water", 0);
        v.surface = t.getIntOr("surface", 0);
        v.sky = t.getIntOr("sky", 0);
        v.depth = t.getIntOr("depth", 0);
        int[] size = t.getIntArray("size").orElse(new int[0]);
        if (size.length == 3) {
            v.sizeX = size[0];
            v.sizeY = size[1];
            v.sizeZ = size[2];
        }
        v.plants = t.getIntOr("plants", 0);
        List<String> sub = new ArrayList<>();
        ListTag sl = t.getListOrEmpty("substrate");
        for (int i = 0; i < sl.size(); i++) sub.add(sl.getStringOr(i, ""));
        v.substrate = List.copyOf(sub);
        v.ice = t.getIntOr("ice", 0);
        v.waterTemp = t.getFloatOr("temp", 0f);
        v.airTemp = t.contains("air") ? t.getFloatOr("air", 0f) : Float.NaN;
        v.targetTemp = t.getFloatOr("target", 0f);
        v.quality = t.getFloatOr("quality", 0f);
        v.waterBad = t.getBooleanOr("bad", false);
        v.nitrate = t.getFloatOr("nitrate", 0f);
        v.nitrateStress = t.getFloatOr("no3_stress", 0f);
        v.nitrateLethal = t.getFloatOr("no3_lethal", 0f);
        v.oxygen = t.contains("oxygen") ? t.getFloatOr("oxygen", 0f) : Float.NaN;
        v.salinity = t.getFloatOr("salinity", 0f);
        v.level = t.getDoubleOr("level", 0.0);
        v.lowLevel = t.getIntOr("low_level", 0);
        v.trend = t.getDoubleOr("trend", 0.0);
        v.day = t.getBooleanOr("day", false);
        v.frozen = t.getBooleanOr("frozen", false);
        v.raining = t.getBooleanOr("raining", false);
        v.crowded = t.getBooleanOr("crowded", false);
        v.sponge = t.getBooleanOr("sponge", false);
        v.stocking = t.getDoubleOr("stocking", 0.0);
        v.room = t.getDoubleOr("room", 0.0);
        v.filterBlocks = t.getDoubleOr("filter", 0.0);
        v.oxygenExchange = t.getDoubleOr("o2x", 0.0);
        v.heaterBlocks = t.getDoubleOr("heater_blocks", 0.0);
        v.coolerBlocks = t.getDoubleOr("cooler_blocks", 0.0);
        v.animals = t.getIntOr("animals", 0);
        List<Animal> inh = new ArrayList<>();
        ListTag il = t.getListOrEmpty("inhabitants");
        for (int i = 0; i < il.size(); i++) {
            CompoundTag a = il.getCompoundOrEmpty(i);
            inh.add(new Animal(org.overengineer.bettacraft.util.NbtCompat.getUUID(a, "id"), a.getStringOr("type", ""), a.getStringOr("name", ""), a.getBooleanOr("betta", false), a.getStringOr("sex", ""), a.getStringOr("stage", ""),
                    a.getFloatOr("health", 0f), a.getFloatOr("sat", 0f), a.getFloatOr("hp", 0f), a.getBooleanOr("sick", false), a.getIntOr("gen", 0), a.getBooleanOr("big", false),
                    a.getByteOr("marks", (byte) 0) & 0xFF, a.getStringOr("pg", "")));
        }
        v.inhabitants = List.copyOf(inh);
        v.limitOn = t.getBooleanOr("limit_on", false); // M85
        CompoundTag lims = t.getCompoundOrEmpty("limits");
        for (String k : lims.keySet()) v.limits.put(k, lims.getIntOr(k, 0));
        v.breeding = readLines(t.getListOrEmpty("breeding"));
        v.devices = readLines(t.getListOrEmpty("devices"));
        int[] faces = t.getIntArray("faces").orElse(new int[0]), lanes = t.getIntArray("face_lanes").orElse(new int[0]); // M74
        if (faces.length == 6) v.faces = faces;
        if (lanes.length == 6) v.faceLanes = lanes;
        v.legacyLines = t.getBooleanOr("legacy_lines", false);
        List<TankData.LogEntry> log = new ArrayList<>();
        ListTag lg = t.getListOrEmpty("log");
        for (int i = 0; i < lg.size(); i++) {
            CompoundTag c = lg.getCompoundOrEmpty(i);
            List<String> args = new ArrayList<>();
            ListTag a = c.getListOrEmpty("a");
            for (int j = 0; j < a.size(); j++) args.add(a.getStringOr(j, ""));
            log.add(new TankData.LogEntry(c.getLongOr("t", 0L), c.getStringOr("k", ""), List.copyOf(args)));
        }
        v.log = List.copyOf(log);
        return v;
    }

    private static List<Line> readLines(ListTag l) {
        List<Line> out = new ArrayList<>();
        for (int i = 0; i < l.size(); i++) out.add(Line.load(l.getCompoundOrEmpty(i)));
        return List.copyOf(out);
    }

    /** The name of a substrate block id ("minecraft:sand=12" -> its block name and the count). */
    public static Component substrateName(String entry) {
        int eq = entry.lastIndexOf('=');
        String id = eq < 0 ? entry : entry.substring(0, eq);
        var rl = net.minecraft.resources.Identifier.tryParse(id);
        var block = rl == null ? null : BuiltInRegistries.BLOCK.getOptional(rl).orElse(null);
        return block == null ? Component.literal(id) : block.getName();
    }
}
