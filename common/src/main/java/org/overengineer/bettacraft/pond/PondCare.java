package org.overengineer.bettacraft.pond;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import javax.annotation.Nullable;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import org.overengineer.bettacraft.config.Feature;
import org.overengineer.bettacraft.config.Features;
import org.overengineer.bettacraft.config.ServerConfig;
import org.overengineer.bettacraft.entity.betta.BettaEntity;
import org.overengineer.bettacraft.entity.betta.LifeStage;
import org.overengineer.bettacraft.entity.tankmate.TankmateEntity;
import org.overengineer.bettacraft.equipment.AirSource;
import org.overengineer.bettacraft.platform.fluid.FluidStack;
import org.overengineer.bettacraft.platform.fluid.IFluidHandler;
import org.overengineer.bettacraft.plumbing.PipeNetwork;
import org.overengineer.bettacraft.registry.ModItems;
import org.overengineer.bettacraft.tank.CareHost;
import org.overengineer.bettacraft.tank.Salinity;
import org.overengineer.bettacraft.tank.TankAeration;
import org.overengineer.bettacraft.tank.TankCare;
import org.overengineer.bettacraft.tank.TankInhabitants;
import org.overengineer.bettacraft.tank.TankNitrate;
import org.overengineer.bettacraft.tank.TankTemperature;
import org.overengineer.bettacraft.tank.TankWater;
import org.overengineer.bettacraft.tank.WaterQuality;
import org.overengineer.bettacraft.tank.WaterValues;

/**
 * M71: the care of a pond, every second for each working pond (status {@link PondStatus#POND}), in the order of a tank's care:
 * <ul>
 * <li><b>Animals:</b> the living water animals in its water (ours, axolotls, the fish of Minecraft and other mods; never one that
 * belongs to a tank) are its inhabitants: they stay (no despawning), count for the stocking ({@code ponds.blocksPerFish}) and the
 * waste. Bettas and tankmates run their needs with the pump as their {@link CareHost} ({@code BettaCare}, {@code TankmateCare}).</li>
 * <li><b>Temperature:</b> towards the air ({@link PondClimate}: biome, day, Serene Seasons) and the pond heater and cooler
 * segments of the multiblock filters on its lines (M72; external filters and the small, medium and large heaters do nothing for a
 * pond), slowly ({@code ponds.temperatureTauDays}); never below 0.5 C (the water under the ice). Without
 * {@code features.ponds.nature} a constant {@code ponds.mildTemperature}.</li>
 * <li><b>Weather</b> ({@code features.ponds.nature}): rain on the open surface raises the virtual level and dilutes salt, waste and
 * nitrate; sun and warmth evaporate it (what is dissolved stays). Below 0 C air the open surface freezes over (vanilla ice on the
 * water blocks with water below them), a heated pond thaws again; ice stops the exchange of oxygen.</li>
 * <li><b>Water:</b> waste of the animals against the pump's own filter, the multiblock filters (M72: their media x
 * {@code ponds.multiblockFilterFactor}, shared with their tanks by water volume), the open surface and the plants
 * (WaterQuality); nitrate (TankNitrate rates: animals, plants); oxygen (surface, air pumps, filters, warm water, plants in
 * light); the water change controller on its lines changes water at its interval; the water of the lines tops the level up.</li>
 * <li>The intake of the pump without an intake sponge takes a fry now and then ({@code features.breeding.fryIntake}).</li>
 * <li>Food thrown into the water is eaten ({@link PondFeeding}), the pairs breed ({@link PondBreeding}), the hooks of {@link Ponds} run.</li>
 * </ul>
 */
public final class PondCare {
    private PondCare() {}

    // ------------------------------------------------------------------ entities

    /** The pond the water at the entity's position belongs to, as the host of its care (null: none working). */
    @Nullable
    public static CareHost hostOf(ServerLevel level, Entity e) {
        if (!Features.enabled(Feature.PONDS)) return null;
        Ponds.PondView v = Ponds.at(level, e.blockPosition());
        return v instanceof PondPumpBlockEntity p && p.status == PondStatus.POND && !p.isRemoved() ? p : null;
    }

    /** Days since {@code last} for an animal's timers (0 the first time, like in a tank: time stood still while unloaded). */
    public static double elapsedDays(boolean started, long last, long now) {
        if (last < 0) return 0;
        if (!started && !ServerConfig.getOr(ServerConfig.SIMULATE_UNLOADED_TIME, false)) return 0;
        return Math.max(0, (now - last) / 24000.0);
    }

    /** Whether an entity can live in a pond (and is no tank's). */
    public static boolean pondAnimal(Entity e) {
        if (!e.isAlive() || e instanceof Player || TankInhabitants.hasTankRef(e)) return false;
        return e instanceof BettaEntity || e instanceof TankmateEntity || e instanceof org.overengineer.bettacraft.entity.frog.DwarfFrogEntity
                || TankInhabitants.isWaterAnimal(e);
    }

    /** The animals in the pond's water now. */
    public static List<Entity> inhabitants(ServerLevel level, PondPumpBlockEntity be) {
        PondScan.Result r = be.scan;
        if (r == null || r.min() == null) return List.of();
        AABB box = new AABB(r.min().getX(), r.min().getY(), r.min().getZ(), r.max().getX() + 1, r.max().getY() + 1, r.max().getZ() + 1);
        List<Entity> out = new ArrayList<>(level.getEntities((Entity) null, box, e -> pondAnimal(e) && r.blocks().contains(e.blockPosition().asLong())));
        out.sort(java.util.Comparator.comparing(Entity::getUUID));
        return out;
    }

    // ------------------------------------------------------------------ the care step

    /** One care step of {@code dt} ticks (also used by GameTests). */
    public static void care(ServerLevel level, PondPumpBlockEntity be, long dt) {
        PondScan.Result r = be.scan;
        if (r == null || be.status != PondStatus.POND) return;
        double days = dt / 24000.0;
        PondData d = be.data;
        int wb = Math.max(1, r.waterBlocks());
        List<Entity> live = inhabitants(level, be);
        org.overengineer.bettacraft.entity.FishSpacing.markPond(level, live, dt); // M80.1: the pond's animals push nobody
        be.inhabitants.clear();
        double stock = 0;
        for (Entity e : live) {
            be.inhabitants.add(e.getUUID());
            if (e instanceof Mob m && !m.isPersistenceRequired()) m.setPersistenceRequired(); // pond animals stay
            stock += TankInhabitants.weight(e);
        }
        be.stocking = stock;
        // M71 part D: "Koi Pond" for the players near a pond with a koi in it
        for (Entity e : live) {
            if (!(e instanceof TankmateEntity m) || m.species() != org.overengineer.bettacraft.tankmates.TankmateSpecies.KOI) continue;
            for (var p : level.players()) {
                if (p.distanceToSqr(net.minecraft.world.phys.Vec3.atCenterOf(be.getBlockPos())) <= 32 * 32) org.overengineer.bettacraft.progression.Progress.award(p, org.overengineer.bettacraft.progression.Progress.POND_KOI);
            }
            break;
        }
        double volume = Math.max(1.0, wb * d.levelPct / 100.0);
        be.crowded = stock >= 2 - 1e-6 && stock > volume / ServerConfig.getOr(ServerConfig.POND_BLOCKS_PER_FISH, 4.0) + 1e-6;
        PondDevices.Devices dev = be.devices(level);
        boolean nature = Features.enabled(Feature.POND_NATURE);
        BlockPos center = r.surface().length > 0 ? BlockPos.of(r.surface()[0]) : be.getBlockPos();
        be.iceBlocks = countIce(level, r);
        adoptOldIce(level, be, r); // M76
        be.plants = r.plants().size();

        // temperature
        float air = nature ? PondClimate.air(level, center, be.overrides) : (float) (double) ServerConfig.getOr(ServerConfig.POND_MILD_TEMPERATURE, 18.0);
        be.airTemp = air;
        // M72: the multiblock filters on the lines run for this pond (their next batch); what they did in their last one counts now
        multiblockFilters(level, be, dev, live, air, volume, wb);
        // M74: the water features on the pump's lines and the filters' returns (with water in the pond)
        boolean wet = d.levelPct >= ServerConfig.getOr(ServerConfig.POND_LOW_LEVEL_BELOW, 40);
        be.features = org.overengineer.bettacraft.pond.feature.PondWaterFeatures.step(level, be, dev.features(), wet, (int) Math.max(1, Math.min(dt, 100)));
        float eq = TankTemperature.equilibrium(air, d.targetTemp, be.heatBlocks, be.coolBlocks, volume);
        eq = Math.max(0.5F, eq);
        if (Float.isNaN(d.waterTemp)) d.waterTemp = eq;
        else d.waterTemp = TankTemperature.approach(d.waterTemp, eq, days, ServerConfig.getOr(ServerConfig.POND_TEMPERATURE_TAU_DAYS, 1.0));

        // weather: rain, evaporation, frost
        be.rainingNow = false;
        if (nature && days > 0) {
            weather(level, be, r, wb, days, center);
            frost(level, be, r, air);
        } else if (!be.frozenIce.isEmpty() && !nature) {
            frost(level, be, r, 10.0F); // nature off: the ice of the pond thaws
        }
        // the water of the lines tops it up
        refill(level, be, dev, wb);
        volume = Math.max(1.0, wb * d.levelPct / 100.0);

        // waste, nitrate
        double animals = TankWater.animals(live);
        double filter = ServerConfig.getOr(ServerConfig.POND_PUMP_FILTER_BLOCKS, 16) + be.mbClean;
        int open = Math.max(0, r.skySurface().length - be.iceBlocks);
        filter += open * ServerConfig.getOr(ServerConfig.POND_NATURAL_CLEANING, 0.25) + be.plants * ServerConfig.getOr(ServerConfig.POND_PLANT_CLEANING, 2.0);
        be.filterBlocks = filter;
        if (TankWater.qualityEnabled()) {
            boolean wasBad = WaterQuality.isBad(d.quality, TankWater.params());
            d.quality = WaterQuality.step(d.quality, days, animals, volume, filter, TankWater.params());
            if (!wasBad && WaterQuality.isBad(d.quality, TankWater.params()) && !live.isEmpty()) log(level, be, "log.bettacraft.pond.water_bad");
        }
        if (TankNitrate.enabled()) {
            double ref = ServerConfig.getOr(ServerConfig.NITRATE_REFERENCE_STOCKING, 0.5);
            double plantShare = Math.min(1.0, be.plants / Math.max(1.0, r.surface().length * 0.25));
            double rate = TankNitrate.ratePerDay(TankNitrate.difficulty(), animals / volume / ref, plantShare, ServerConfig.getOr(ServerConfig.NITRATE_PLANT_UPTAKE, 1.2));
            float before = d.nitrate;
            d.nitrate = TankNitrate.step(before, days, rate);
            if (before < TankNitrate.lethalFrom() && d.nitrate >= TankNitrate.lethalFrom()) log(level, be, "log.bettacraft.nitrate_lethal", String.valueOf(Math.round(d.nitrate)));
            else if (before < TankNitrate.stressFrom() && d.nitrate >= TankNitrate.stressFrom()) log(level, be, "log.bettacraft.nitrate_high", String.valueOf(Math.round(d.nitrate)));
        }
        waterChange(level, be, dev);

        // oxygen
        oxygen(level, be, r, dev, live, wb, days);
        // the intake of the pump and the filters
        if (Features.enabled(Feature.FRY_INTAKE) && days > 0) fryIntake(level, be, dev, live, days);
        PondFeeding.thrown(level, be, live);
        if (Features.enabled(Feature.POND_BREEDING) && days > 0) PondBreeding.step(level, be, live, days);
        for (Ponds.PondHook h : Ponds.hooks()) {
            try {
                h.step(level, be, days);
            } catch (RuntimeException ex) {
                org.overengineer.bettacraft.debug.LogArea.CARE.warnThrottled("pond_hook", "a pond hook failed at {}: {}", be.getBlockPos(), ex.toString());
            }
        }
        be.setChanged();
    }

    /**
     * M72: the multiblock filters on the lines: each is told of the pond (its water, whether its heaters or coolers are wanted,
     * the stocking for the clogging) and runs for it from its next batch; what they did in their last batch sets the pond's
     * cleaning and its heating and cooling capacity. External filters on the lines do nothing: the log says so once.
     */
    private static void multiblockFilters(ServerLevel level, PondPumpBlockEntity be, PondDevices.Devices dev, List<Entity> live, float air, double volume, int wb) {
        PondData d = be.data;
        Boolean heating = TankTemperature.heating(air, d.targetTemp);
        double perFish = ServerConfig.getOr(ServerConfig.POND_BLOCKS_PER_FISH, 4.0);
        double load = be.stocking / Math.max(1.0, volume / perFish);
        long mb = Math.round(volume * 1000);
        for (org.overengineer.bettacraft.filter.FilterPumpHeadBlockEntity f : dev.filters()) {
            if (!f.isRemoved()) f.claimPond(level, be.getBlockPos(), mb, wb, heating, load);
        }
        double[] s = org.overengineer.bettacraft.filter.MultiblockFilter.servingAt(level, be.getBlockPos());
        be.mbFilters = (int) s[0];
        be.mbClean = s[1];
        be.heatBlocks = s[2];
        be.coolBlocks = s[3];
        if (!dev.externalFilters().isEmpty()) {
            if (!d.externalTold) {
                d.externalTold = true;
                log(level, be, "log.bettacraft.pond.external_filter", String.valueOf(dev.externalFilters().size()));
            }
        } else d.externalTold = false;
    }

    private static int countIce(ServerLevel level, PondScan.Result r) {
        int n = 0;
        BlockPos.MutableBlockPos q = new BlockPos.MutableBlockPos();
        for (long l : r.surface()) {
            q.set(l);
            if (PondScan.isIce(level.getBlockState(q))) n++;
        }
        return n;
    }

    /** Rain on the open surface tops the level up (and dilutes); sun and warmth evaporate it (what is dissolved stays). */
    private static void weather(ServerLevel level, PondPumpBlockEntity be, PondScan.Result r, int wb, double days, BlockPos center) {
        PondData d = be.data;
        int sky = r.skySurface().length;
        if (sky <= 0) return;
        double share = sky / (double) wb;
        BlockPos above = BlockPos.of(r.skySurface()[sky / 2]).above();
        long mb = Math.round(wb * 1000L * d.levelPct / 100.0);
        if (PondClimate.raining(level, above, be.overrides)) {
            be.rainingNow = true;
            double pct = ServerConfig.getOr(ServerConfig.POND_RAIN_PER_DAY, 30.0) * share * days * (level.isThundering() ? 1.5 : 1.0);
            long added = Math.round(Math.min(100 - d.levelPct, pct) / 100.0 * wb * 1000L);
            if (added > 0) {
                mixIn(d, mb, added, 0F, 1F, 0F);
                d.setLevelPct(d.levelPct + added * 100.0 / (wb * 1000.0));
            }
        } else if (PondClimate.day(level, be.overrides) && be.iceBlocks * 2 < Math.max(1, r.surface().length)) {
            double factor = Math.max(0.25, Math.min(3.0, 1.0 + (d.waterTemp - 25.0) / 20.0));
            double pct = ServerConfig.getOr(ServerConfig.POND_EVAPORATION_PER_DAY, 4.0) * share * factor * days;
            long lost = Math.round(Math.min(d.levelPct, pct) / 100.0 * wb * 1000L);
            if (lost > 0 && mb - lost > 0) {
                double before = d.levelPct;
                d.quality = WaterQuality.concentrate(d.quality, mb, lost);
                d.nitrate = TankNitrate.concentrate(d.nitrate, mb, lost);
                d.salinity = Salinity.concentrate(d.salinity, mb, lost, Salinity.MAX);
                d.setLevelPct(d.levelPct - lost * 100.0 / (wb * 1000.0));
                int low = ServerConfig.getOr(ServerConfig.POND_LOW_LEVEL_BELOW, 40);
                if (before >= low && d.levelPct < low) log(level, be, "log.bettacraft.pond.level_low", String.valueOf(Math.round(d.levelPct)));
            }
        }
    }

    /**
     * M71 part D: how the level changes now, percent per day (rain: up, sun: down by evaporation, 0 at night, under ice or without
     * the nature switch), the same rates as {@link #weather}; for the menu.
     */
    public static double levelTrendPerDay(ServerLevel level, PondPumpBlockEntity be) {
        PondScan.Result r = be.scan;
        if (r == null || be.status != PondStatus.POND || !Features.enabled(Feature.POND_NATURE)) return 0;
        int sky = r.skySurface().length, wb = Math.max(1, r.waterBlocks());
        if (sky <= 0) return 0;
        double share = sky / (double) wb;
        PondData d = be.data;
        if (be.rainingNow) return ServerConfig.getOr(ServerConfig.POND_RAIN_PER_DAY, 30.0) * share * (level.isThundering() ? 1.5 : 1.0);
        if (PondClimate.day(level, be.overrides) && be.iceBlocks * 2 < Math.max(1, r.surface().length)) {
            double t = Float.isNaN(d.waterTemp) ? 20 : d.waterTemp;
            double factor = Math.max(0.25, Math.min(3.0, 1.0 + (t - 25.0) / 20.0));
            return -ServerConfig.getOr(ServerConfig.POND_EVAPORATION_PER_DAY, 4.0) * share * factor;
        }
        return 0;
    }

    /** {@code addedMb} of water with these values poured into {@code mb} of the pond's water. */
    static void mixIn(PondData d, long mb, long addedMb, float salinity, float quality, float nitrate) {
        if (addedMb <= 0) return;
        d.salinity = Salinity.mix(d.salinity, mb, salinity, addedMb);
        // quality: the added water's waste mixed by volume
        double waste = (1 - d.quality) * mb + (1 - quality) * addedMb;
        d.setQuality((float) (1 - waste / Math.max(1, mb + addedMb)));
        d.nitrate = TankNitrate.mix(d.nitrate, mb, nitrate, addedMb);
    }

    /**
     * Frost: below 0 C air the open water at the surface with water below it freezes into vanilla ice, a few blocks per step;
     * while the water is warm (a heater keeps it at 4 C or more) or the air above 2 C, the ice of the pond thaws again. M76 (N7): only
     * the ice the pond froze itself ({@link PondPumpBlockEntity#frozenIce}); ice a player put on the water stays.
     */
    static void frost(ServerLevel level, PondPumpBlockEntity be, PondScan.Result r, float air) {
        PondData d = be.data;
        int per = Math.max(4, r.surface().length / 8);
        BlockPos.MutableBlockPos q = new BlockPos.MutableBlockPos();
        boolean freeze = air < 0 && d.waterTemp < 4.0F;
        boolean thaw = d.waterTemp >= 4.0F || air > 2.0F;
        int before = be.iceBlocks;
        int changed = 0;
        if (freeze) {
            for (long l : r.skySurface()) {
                if (changed >= per) break;
                q.set(l);
                BlockState s = level.getBlockState(q);
                if (!s.is(Blocks.WATER) || !s.getFluidState().isSource()) continue;
                if (!r.blocks().contains(BlockPos.asLong(q.getX(), q.getY() - 1, q.getZ()))) continue; // never the whole column
                level.setBlock(q, Blocks.ICE.defaultBlockState(), 3);
                changed++;
                be.iceBlocks++;
                be.frozenIce.add(q.asLong());
                be.setChanged();
            }
            if (before == 0 && be.iceBlocks > 0) log(level, be, "log.bettacraft.pond.frozen", String.format(Locale.ROOT, "%.1f", air));
        } else if (thaw && !be.frozenIce.isEmpty()) {
            var it = be.frozenIce.iterator();
            while (it.hasNext() && changed < per) {
                q.set(it.nextLong());
                it.remove();
                be.setChanged();
                if (!level.isLoaded(q) || !PondScan.isIce(level.getBlockState(q))) continue; // broken or melted meanwhile
                level.setBlock(q, Blocks.WATER.defaultBlockState(), 3);
                changed++;
                be.iceBlocks = Math.max(0, be.iceBlocks - 1);
            }
            if (be.frozenIce.isEmpty()) log(level, be, "log.bettacraft.pond.thawed");
        }
    }

    /**
     * M76 (N7): a pump saved before M76 counted its ice but did not note where it was: its ice on the surface now is taken as its own
     * once (that was the old rule; it thaws as before).
     */
    static void adoptOldIce(ServerLevel level, PondPumpBlockEntity be, PondScan.Result r) {
        if (!be.frozenIceUnknown) return;
        be.frozenIceUnknown = false;
        BlockPos.MutableBlockPos q = new BlockPos.MutableBlockPos();
        for (long l : r.surface()) {
            q.set(l);
            if (PondScan.isIce(level.getBlockState(q))) be.frozenIce.add(l);
        }
        be.setChanged();
    }

    /** The water of the pump's lines (reservoirs, other mods' tanks) tops the level up. */
    private static void refill(ServerLevel level, PondPumpBlockEntity be, PondDevices.Devices dev, int wb) {
        PondData d = be.data;
        if (dev.lines().isEmpty() || d.levelPct >= 99.95) return;
        long want = Math.round((100 - d.levelPct) / 100.0 * wb * 1000L);
        for (PipeNetwork net : dev.lines()) {
            for (int i = 0; i < 4 && want > 0; i++) {
                FluidStack got = net.drain(level, (int) Math.min(want, Integer.MAX_VALUE), null, IFluidHandler.FluidAction.EXECUTE, be.getBlockPos(), true);
                if (got.isEmpty()) break;
                want -= fill(be, got, true);
            }
        }
    }

    /** The capacity of the pond in mB (its dug water). */
    public static long capacityMb(PondPumpBlockEntity be) {
        return be.scan == null ? 0 : be.scan.waterBlocks() * 1000L;
    }

    /** Water poured into the pond (pipes, pumps): it raises the level, with its values. Returns the mB taken. */
    public static int fill(PondPumpBlockEntity be, FluidStack stack, boolean execute) {
        if (stack.isEmpty() || be.status != PondStatus.POND || be.scan == null || !PondDevices.enabled()
                || !org.overengineer.bettacraft.registry.ModFluids.isWater(stack.getFluid())) return 0;
        PondData d = be.data;
        long cap = capacityMb(be);
        long mb = Math.round(cap * d.levelPct / 100.0);
        int take = (int) Math.max(0, Math.min(stack.getAmount(), cap - mb));
        if (take <= 0) return 0;
        if (execute) {
            WaterValues v = WaterValues.from(stack);
            mixIn(d, mb, take, v == null ? 0F : v.salinity(), v == null ? 1F : v.quality(), v == null ? 0F : v.nitrate());
            d.setLevelPct((mb + take) * 100.0 / cap);
            be.setChanged();
        }
        return take;
    }

    /** mB the pond is below {@code targetPct} of its level (for a level sensor at the pump). */
    public static long missingMb(PondPumpBlockEntity be, int targetPct) {
        long cap = capacityMb(be);
        return Math.max(0, Math.round(cap * (targetPct - be.data.levelPct) / 100.0));
    }

    /** The water change controller on the lines changes its share of the water at its interval (fresh water, the salt stays). */
    private static void waterChange(ServerLevel level, PondPumpBlockEntity be, PondDevices.Devices dev) {
        var c = dev.changer();
        if (c == null || !c.enabled() || !Features.enabled(Feature.AUTO_WATER_CHANGE)) return;
        PondData d = be.data;
        long now = level.getGameTime();
        if (d.lastChange == Long.MIN_VALUE || now < d.lastChange) {
            d.lastChange = now;
            return;
        }
        if (now - d.lastChange < c.intervalDays() * 24000L) return;
        d.lastChange = now;
        double share = c.share() / 100.0;
        long mb = Math.round(capacityMb(be) * d.levelPct / 100.0);
        long changed = Math.round(mb * share);
        if (changed <= 0) return;
        float sal = d.salinity;
        mixIn(d, mb - changed, changed, sal, 1F, 0F);
        d.salinity = sal;
        log(level, be, "log.bettacraft.pond.water_change", String.valueOf(c.share()), String.valueOf(changed));
    }

    private static void oxygen(ServerLevel level, PondPumpBlockEntity be, PondScan.Result r, PondDevices.Devices dev, List<Entity> live, int wb, double days) {
        PondData d = be.data;
        if (!TankAeration.enabled()) {
            d.oxygen = Float.NaN;
            return;
        }
        double sat = TankAeration.saturation(d.waterTemp, d.salinity);
        int open = Math.max(0, r.surface().length - be.iceBlocks);
        double k = ServerConfig.getOr(ServerConfig.OXYGEN_SURFACE, 2.0) * open / wb;
        double devices = 0;
        if (Features.enabled(Feature.AERATION)) {
            int per = ServerConfig.getOr(ServerConfig.AIR_OUTLETS_PER_PUMP, 4);
            for (AirSource a : dev.airPumps()) {
                devices += per * a.airShare() * ServerConfig.getOr(ServerConfig.OXYGEN_AIR_STONE, 30.0);
                a.setAirDriven(a.airShare() > 0 ? per : 0);
            }
        }
        double motors = 1 + be.mbFilters; // the pump moves the water (M72: and the multiblock filters running for the pond)
        devices += motors * ServerConfig.getOr(ServerConfig.OXYGEN_FILTER, 6.0);
        devices += be.features.oxygen(); // M74: the water features splash air into the water
        k += devices / wb;
        be.oxygenExchange = k;
        double animals = TankWater.animals(live);
        double use = ServerConfig.getOr(ServerConfig.OXYGEN_PER_ANIMAL, 6.0) * animals / wb * TankAeration.warmth(d.waterTemp);
        double plants = Math.min(1.0, be.plants / Math.max(1.0, r.surface().length * 0.25));
        double p = ServerConfig.getOr(ServerConfig.OXYGEN_PLANTS, 8.0) * plants;
        double photo = PondClimate.day(level, be.overrides) ? p * (be.frozen() ? 0.5 : 1.0) : 0;
        double rot = TankWater.qualityEnabled() ? 1.5 * Math.max(0, 1 - d.quality) : 0;
        double target = TankAeration.target(sat, k, use + rot + 0.25 * p - photo);
        float before = d.oxygen;
        double o = Float.isNaN(before) ? sat : TankAeration.approach(before, target, k, days);
        d.oxygen = (float) o;
        if (!Float.isNaN(before)) {
            String s0 = TankAeration.state(before), s1 = TankAeration.state(o);
            if (!s0.equals(s1) && !s1.equals("good")) {
                log(level, be, s1.equals("critical") ? "log.bettacraft.oxygen_critical" : "log.bettacraft.oxygen_low", String.format(Locale.ROOT, "%.1f", o));
            }
        }
    }

    private static void fryIntake(ServerLevel level, PondPumpBlockEntity be, PondDevices.Devices dev, List<Entity> live, double days) {
        if (!org.overengineer.bettacraft.config.Care.canDie()) return;
        double rate = ServerConfig.getOr(ServerConfig.FILTER_FRY_INTAKE, 0.15);
        if (rate <= 0) return;
        double motors = be.data.intakeSponge ? 0 : 1; // M72: external filters do nothing for a pond (their intake neither)
        if (motors <= 0) return;
        double p = 1 - Math.exp(-rate * motors * days);
        for (Entity e : live) {
            boolean fry = e instanceof BettaEntity b && b.lifeStage() == LifeStage.FRY || e instanceof TankmateEntity m && m.lifeStage() == LifeStage.FRY;
            if (!fry || level.getRandom().nextDouble() >= p) continue;
            log(level, be, "log.bettacraft.pond.fry_intake", TankCare.nameArg(e));
            be.inhabitants.remove(e.getUUID());
            e.discard();
        }
    }

    // ------------------------------------------------------------------ values

    /** Whether the water is bad for the bettas: quality, deadly nitrate, a level far too low. */
    public static boolean waterBad(PondPumpBlockEntity be) {
        PondData d = be.data;
        if (TankNitrate.enabled() && d.nitrate >= TankNitrate.lethalFrom()) return true;
        if (Features.enabled(Feature.POND_NATURE) && d.levelPct < ServerConfig.getOr(ServerConfig.POND_LOW_LEVEL_BELOW, 40)) return true;
        return TankWater.qualityEnabled() && WaterQuality.isBad(d.quality, TankWater.params());
    }

    /** Whether the oxygen stresses a fish (labyrinth fish only far lower). */
    public static boolean lowOxygen(PondPumpBlockEntity be, boolean labyrinth) {
        float o = be.data.oxygen;
        if (!TankAeration.enabled() || Float.isNaN(o)) return false;
        double below = labyrinth ? ServerConfig.getOr(ServerConfig.OXYGEN_LABYRINTH_STRESS_BELOW, 1.0) : ServerConfig.getOr(ServerConfig.OXYGEN_STRESS_BELOW, 3.5);
        return o < below;
    }

    // ------------------------------------------------------------------ log, status

    public static void log(ServerLevel level, PondPumpBlockEntity be, String key, String... args) {
        if (org.overengineer.bettacraft.debug.LogArea.CARE.debug) org.overengineer.bettacraft.debug.LogArea.CARE.debug("pond {} log: {} {}", be.getBlockPos(), key, java.util.Arrays.toString(args));
        be.data.addLog(level.getGameTime(), key, args);
        be.setChanged();
    }

    /** The status of the pump changed (a scan): the log, the advancement of the first pond. */
    static void statusChanged(ServerLevel level, PondPumpBlockEntity be, PondStatus before) {
        PondStatus now = be.status;
        if (now == PondStatus.POND) {
            if (!be.data.formed) {
                be.data.formed = true;
                log(level, be, "log.bettacraft.pond.formed", String.valueOf(be.waterBlocks()));
                for (ServerPlayer p : level.players()) {
                    if (p.distanceToSqr(net.minecraft.world.phys.Vec3.atCenterOf(be.getBlockPos())) <= 48 * 48) org.overengineer.bettacraft.progression.Progress.award(p, org.overengineer.bettacraft.progression.Progress.POND_FORMED);
                }
            } else if (before != PondStatus.UNKNOWN) {
                log(level, be, "log.bettacraft.pond.working", String.valueOf(be.waterBlocks()));
            }
        } else if (before == PondStatus.POND) {
            switch (now) {
                case OPEN -> log(level, be, "log.bettacraft.pond.open");
                case TOO_BIG -> log(level, be, "log.bettacraft.pond.too_big", String.valueOf(ServerConfig.getOr(ServerConfig.POND_MAX_WATER_BLOCKS, 1024)));
                case SECONDARY -> log(level, be, "log.bettacraft.pond.secondary");
                case NO_WATER -> log(level, be, "log.bettacraft.pond.no_water");
                default -> {}
            }
        }
    }

    /**
     * M71 part D: right-click without an item opens the pond menu (a second pump at the same pond opens the one of the pump that
     * controls it); sneaking: the pond's state in the chat.
     */
    public static void use(Player player, PondPumpBlockEntity be) {
        if (!(player instanceof net.minecraft.server.level.ServerPlayer sp) || !(player.level() instanceof ServerLevel s)) return;
        if (!Features.enabled(Feature.PONDS) || player.isShiftKeyDown()) {
            tellStatus(player, be);
            return;
        }
        if (be.status != PondStatus.POND) be.rescan(s);
        PondPumpBlockEntity target = menuTarget(s, be);
        org.overengineer.bettacraft.platform.Platform.get().openMenu(sp, target, target.getBlockPos());
    }

    /** The pump whose menu a click on {@code be} opens: itself, or for a second pump the one that controls the pond. */
    public static PondPumpBlockEntity menuTarget(ServerLevel s, PondPumpBlockEntity be) {
        if (be.status == PondStatus.SECONDARY && be.primary != null && s.isLoaded(be.primary)
                && s.getBlockEntity(be.primary) instanceof PondPumpBlockEntity p) {
            return p;
        }
        return be;
    }

    /** Sneak right-click without an item: the pond's state in the chat. */
    public static void tellStatus(Player player, PondPumpBlockEntity be) {
        if (!Features.enabled(Feature.PONDS)) {
            player.sendSystemMessage(Component.translatable("message.bettacraft.pond.disabled").withStyle(ChatFormatting.GRAY));
            return;
        }
        if (player.level() instanceof ServerLevel s && be.status != PondStatus.POND) be.rescan(s);
        PondSnapshot snap = PondSnapshot.of(be);
        for (Component c : snap.chatLines()) player.sendSystemMessage(c);
    }

    /** Items the pump takes: sea salt, salt water, the intake sponge. */
    public static boolean usable(ItemStack stack) {
        return stack.is(ModItems.SEA_SALT.get()) || stack.is(ModItems.SALT_WATER_BOTTLE.get()) || stack.is(ModItems.INTAKE_SPONGE.get());
    }

    public static void useItem(Player player, InteractionHand hand, ItemStack stack, PondPumpBlockEntity be) {
        PondData d = be.data;
        if (stack.is(ModItems.INTAKE_SPONGE.get())) {
            if (d.intakeSponge) {
                player.sendOverlayMessage(Component.translatable("message.bettacraft.pond.sponge_already"));
                return;
            }
            d.intakeSponge = true;
            if (!player.getAbilities().instabuild) stack.shrink(1);
            be.setChanged();
            player.sendOverlayMessage(Component.translatable("message.bettacraft.pond.sponge_fitted").withStyle(ChatFormatting.AQUA));
            return;
        }
        if (be.status != PondStatus.POND || be.scan == null) {
            player.sendOverlayMessage(Component.translatable("message.bettacraft.pond.not_working"));
            return;
        }
        if (!Features.enabled(Feature.SALTWATER)) {
            player.sendOverlayMessage(Component.translatable("message.bettacraft.pond.no_salt"));
            return;
        }
        long mb = Math.max(1, Math.round(capacityMb(be) * d.levelPct / 100.0));
        if (stack.is(ModItems.SEA_SALT.get())) {
            int items = player.isShiftKeyDown() ? stack.getCount() : 1;
            d.setSalinity(Salinity.addSalt(d.salinity, mb, items));
            if (!player.getAbilities().instabuild) stack.shrink(items);
        } else {
            long cap = capacityMb(be);
            long add = Math.min(250, Math.max(0, cap - mb));
            mixIn(d, mb, Math.max(1, add), Salinity.SEA, 1F, 0F);
            if (add > 0) d.setLevelPct((mb + add) * 100.0 / cap);
            if (!player.getAbilities().instabuild) {
                stack.shrink(1);
                ItemStack bottle = new ItemStack(Items.GLASS_BOTTLE);
                if (!player.getInventory().add(bottle)) player.drop(bottle, false, net.minecraft.util.Prediction.SERVER_ONLY);
            }
        }
        be.setChanged();
        if (player.level() instanceof ServerLevel s) log(s, be, "log.bettacraft.pond.salted", String.format(Locale.ROOT, "%.1f", d.salinity));
        player.sendOverlayMessage(Component.translatable("message.bettacraft.pond.salinity", String.format(Locale.ROOT, "%.1f", d.salinity)).withStyle(ChatFormatting.AQUA));
    }

    /** Death by damage of a pond animal: the pond log. */
    public static void onDeath(ServerLevel level, Entity e, DamageSource source) {
        CareHost h = hostOf(level, e);
        if (!(h instanceof PondPumpBlockEntity be)) return;
        Entity attacker = source.getEntity();
        if (attacker != null) log(level, be, "log.bettacraft.killed_predator", TankCare.nameArg(e), TankCare.nameArg(attacker));
        else log(level, be, "log.bettacraft.died", TankCare.nameArg(e), "@cause.bettacraft.injuries");
        be.inhabitants.remove(e.getUUID());
    }
}
