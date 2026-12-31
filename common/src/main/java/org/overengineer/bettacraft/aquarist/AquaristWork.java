package org.overengineer.bettacraft.aquarist;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ItemParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.phys.AABB;
import org.overengineer.bettacraft.platform.fluid.FluidStack;
import org.overengineer.bettacraft.platform.fluid.IFluidHandler;
import org.overengineer.bettacraft.platform.item.IItemHandler;
import org.overengineer.bettacraft.platform.item.ItemHandlerHelper;
import org.overengineer.bettacraft.config.Feature;
import org.overengineer.bettacraft.config.Features;
import org.overengineer.bettacraft.config.ServerConfig;
import org.overengineer.bettacraft.entity.betta.BettaEntity;
import org.overengineer.bettacraft.entity.betta.FishBagItem;
import org.overengineer.bettacraft.entity.betta.LifeStage;
import org.overengineer.bettacraft.plants.InteriorPlant;
import org.overengineer.bettacraft.plants.InteriorPlants;
import org.overengineer.bettacraft.plumbing.FluidMoves;
import org.overengineer.bettacraft.plumbing.WaterChangerBlockEntity;
import org.overengineer.bettacraft.plumbing.WaterSources;
import org.overengineer.bettacraft.registry.ModTags;
import org.overengineer.bettacraft.tank.Salinity;
import org.overengineer.bettacraft.tank.TankBlockEntity;
import org.overengineer.bettacraft.tank.TankCare;
import org.overengineer.bettacraft.tank.TankData;
import org.overengineer.bettacraft.tank.TankInhabitants;
import org.overengineer.bettacraft.tank.TankInteractions;
import org.overengineer.bettacraft.tank.WaterValues;
import org.overengineer.bettacraft.tank.algae.TankAlgae;
import org.overengineer.bettacraft.tank.interior.InteriorManager;
import org.overengineer.bettacraft.tank.interior.InteriorRegion;
import org.overengineer.bettacraft.tank.plants.TankPlants;

/**
 * M51 (question C1): what a hired aquarist does, as jobs he walks to ({@link AquaristEntity} runs them one by one). A
 * round is planned when he has nothing to do: fetch food at the workplace if a tank is due a feeding, then visit every
 * tank with something due (feeding, algae, plants, a look for warnings), then one water change (fetch the water at the
 * workplace, carry it to the tank), then one trip with young into the rearing tank, then back to the workplace to put the
 * cuttings and the food he did not use into the chests. Every job checks right before it touches a tank that it is still
 * loaded, still the same tank and still one he may work at ({@link AquaristRules}); nothing he carries is lost: animals go
 * back into their tank (or as a filled fish bag into a chest), food and cuttings into the chests.
 */
public final class AquaristWork {
    /** M84: FETCH_BAGS (empty fish bags for the young), FETCH_FOOD_SUPPLIES and FOOD_WORK (the task Food at a food bench, {@link AquaristFood}). */
    /** M84.1: FOOD_FILL (bottles and buckets at the water near the bench), FOOD_FURNACE (a furnace near the workplace, {@link AquaristCook}). */
    public enum Kind { FETCH_FOOD, TEND, FETCH_WATER, CHANGE_WATER, TAKE_YOUNG, RELEASE_YOUNG, RETURN_YOUNG, DEPOSIT, FETCH_BAGS, FETCH_FOOD_SUPPLIES, FOOD_WORK,
        FOOD_FILL, FOOD_FURNACE }

    /**
     * One job: what, at which tank (null: at the workplace); M66: {@code to} = the rearing tank the young of a TAKE_YOUNG go to;
     * M80.3: {@code at} = the water source near the workplace a FETCH_WATER goes to (null: the workplace).
     */
    public record Job(Kind kind, @Nullable UUID tank, @Nullable UUID to, @Nullable BlockPos at) {
        public Job(Kind kind, @Nullable UUID tank) {
            this(kind, tank, null, null);
        }

        public Job(Kind kind, @Nullable UUID tank, @Nullable UUID to) {
            this(kind, tank, to, null);
        }

        public boolean atWorkplace() {
            return kind == Kind.FETCH_FOOD || kind == Kind.FETCH_WATER || kind == Kind.DEPOSIT || kind == Kind.FETCH_BAGS || kind == Kind.FETCH_FOOD_SUPPLIES
                    || kind == Kind.FOOD_WORK || kind == Kind.FOOD_FILL || kind == Kind.FOOD_FURNACE; // M84: the food bench is a place near the workplace (its block is at)
        }
    }

    /** Feeding times (time of day) for the levels 1, 2, 3: all in the day, when he works. */
    static final long[][] FEED_TIMES = {{2000}, {2000, 8000}, {1500, 5500, 9500}};
    /** Algae share from which he scrapes, for the levels 1, 2, 3. */
    static final double[] ALGAE_FROM = {0.5, 0.3, 0.15};
    /** Floating plant cover from which he thins them out, for the levels 1, 2, 3. */
    static final double[] FLOATING_FROM = {0.9, 0.75, 0.6};
    /** Stages below full size from which he trims an aquarium plant, for the levels 1, 2, 3. */
    static final int[] TRIM_BELOW_FULL = {0, 1, 2};
    /** Share of the water he changes, for the levels 1, 2, 3. */
    static final double[] WATER_SHARE = {0.15, 0.25, 0.35};
    /** M80.3 (F11): a bottle of water (as the player's, M79.9) and a bucket; a change of less than a bucket goes in whole bottles. */
    public static final int BOTTLE_MB = 250, BUCKET_MB = 1000;
    /** M80.3 (F7): how far from his workplace he fetched water from a water source block (M84.2: {@link #range()}). */
    public static final int WATER_RADIUS = 8;
    /** M84.2 (F13): days between two filter washes of a tank, and the inhabitants from which the filter gives a second mulm. */
    static final long MULM_EVERY = 3 * 24000L;
    static final int MULM_CROWDED = 8;
    /** M84.2 (F9 f): the chance that his gravel vacuum brings up tubifex at a water change. */
    static final double VACUUM_TUBIFEX = 0.05;

    /** M84.2 (point 8): blocks around his workplace, also up and down, in which he uses the food devices, furnaces and water. */
    public static int range() {
        return ServerConfig.getOr(ServerConfig.AQUARIST_FOOD_RANGE, 16);
    }
    /** Young he carries per trip, for the levels 1, 2, 3. */
    static final int[] YOUNG_PER_TRIP = {2, 4, 8};
    /** Most plants he trims at one visit. */
    static final int TRIMS_PER_VISIT = 4;
    /** Ticks between two looks at a tank for warnings. */
    static final long WARN_EVERY = 2400;
    /** Food items of one kind he takes per tank to feed. */
    static final int FOOD_PER_TANK = 3;

    private AquaristWork() {}

    // ------------------------------------------------------------------ the tanks

    /**
     * The tanks he looks after now: loaded, his by the rules, around the workplace, at most {@code hiredAquarist.maxTanksCared};
     * M69: only those of the team that are his ({@link AquaristTeam#responsible}: no tank gets two aquarists).
     */
    public static List<TankBlockEntity> tanks(ServerLevel level, AquaristEntity npc) {
        List<TankBlockEntity> out = new ArrayList<>();
        BlockPos wp = npc.workplace();
        if (wp == null || npc.employer() == null) return out;
        AquaristTeam.note(level, npc); // M69: his workplace as the team sees it, before the tanks are shared out
        int max = ServerConfig.getOr(ServerConfig.AQUARIST_MAX_TANKS, 16);
        int radius = ServerConfig.getOr(ServerConfig.AQUARIST_WORK_RADIUS, 32);
        AquaristRecords rec = AquaristRecords.get(level.getServer());
        for (AquaristRecords.TankEntry e : rec.near(level.dimension(), wp, radius)) {
            if (out.size() >= max) break;
            if (!AquaristTeam.mine(level.getServer(), npc, e)) continue; // M69: another aquarist of the team looks after it
            TankBlockEntity c = rec.resolve(level.getServer(), e);
            if (c != null && AquaristRules.mayWork(c.getTank(), npc.employer())) out.add(c);
        }
        return out;
    }

    /** Every tank of the index around his workplace with what he may do there (for the menu). */
    public static List<AquaristRecords.TankEntry> tanksAround(ServerLevel level, AquaristEntity npc) {
        BlockPos wp = npc.workplace();
        if (wp == null) return List.of(); // M66: without a workplace he cares for no tank, so the menu lists none
        return AquaristRecords.get(level.getServer()).near(level.dimension(), wp, ServerConfig.getOr(ServerConfig.AQUARIST_WORK_RADIUS, 32));
    }

    /** The tank {@code id} if it is loaded, still there and one he may work at; else null. */
    @Nullable
    public static TankBlockEntity tank(ServerLevel level, AquaristEntity npc, @Nullable UUID id) {
        if (id == null) return null;
        AquaristRecords rec = AquaristRecords.get(level.getServer());
        AquaristRecords.TankEntry e = rec.tank(id);
        if (e == null || !e.dimension().equals(level.dimension())) return null;
        TankBlockEntity c = rec.resolve(level.getServer(), e);
        return c != null && AquaristRules.mayWork(c.getTank(), npc.employer()) ? c : null;
    }

    // ------------------------------------------------------------------ what is due

    static long feedKey(long dayTime, int lvl) {
        long[] times = FEED_TIMES[Math.max(1, Math.min(3, lvl)) - 1];
        long day = Math.floorDiv(dayTime, 24000L), t = Math.floorMod(dayTime, 24000L);
        long best = -1;
        for (long x : times) if (x <= t) best = x;
        if (best < 0) {
            day--;
            best = times[times.length - 1];
        }
        return day * 24000L + best;
    }

    /** A feeding is due (and no feeder on the tank does it). */
    public static boolean feedDue(ServerLevel level, AquaristEntity npc, TankBlockEntity c) {
        int lvl = npc.taskLevel(AquaristTask.FEED);
        if (lvl <= 0 || !npc.mayDo(c.getTank().id(), AquaristTask.FEED) || TankCare.feederFeeds(level, c)) return false;
        if (TankInhabitants.liveInhabitants(level, c.getTank()).isEmpty() && c.getTank().critters().isEmpty()) return false;
        return c.getTank().aquaristDone(AquaristTask.FEED.id()) < feedKey(level.getOverworldClockTime(), lvl);
    }

    public static boolean algaeDue(AquaristEntity npc, TankBlockEntity c) {
        int lvl = npc.taskLevel(AquaristTask.ALGAE);
        return lvl > 0 && npc.mayDo(c.getTank().id(), AquaristTask.ALGAE) && Features.enabled(Feature.ALGAE) && TankAlgae.mean(c.getTank()) >= ALGAE_FROM[lvl - 1];
    }

    public static boolean plantsDue(ServerLevel level, AquaristEntity npc, TankBlockEntity c) {
        int lvl = npc.taskLevel(AquaristTask.PLANTS);
        if (lvl <= 0 || !npc.mayDo(c.getTank().id(), AquaristTask.PLANTS)) return false;
        if (!c.getTank().plants().isEmpty() && TankPlants.coverage(c.getTank()) >= FLOATING_FROM[lvl - 1]) return true;
        return !trimmable(level, c, lvl).isEmpty();
    }

    /** The aquarium plants of the interior that are big enough to trim at this level. */
    static List<InteriorPlant> trimmable(ServerLevel level, TankBlockEntity c, int lvl) {
        List<InteriorPlant> out = new ArrayList<>();
        if (!Features.enabled(Feature.INTERIOR)) return out;
        InteriorRegion r = InteriorPlants.region(level.getServer(), c.getTank());
        if (r == null) return out;
        for (InteriorPlant p : r.plants().all()) {
            if (p.stage < p.species.stages() - TRIM_BELOW_FULL[lvl - 1] || p.stage != p.target) continue;
            if (Math.min(p.species.trimStages(), p.stage - p.species.trimFloor()) <= 0) continue;
            out.add(p);
        }
        return out;
    }

    public static boolean warnDue(ServerLevel level, AquaristEntity npc, TankBlockEntity c) {
        return npc.taskLevel(AquaristTask.WARN) > 0 && npc.mayDo(c.getTank().id(), AquaristTask.WARN) && level.getGameTime() - npc.lastWarnLook(c.getTank().id()) >= WARN_EVERY;
    }

    /** A water change is due: the interval of the water change controller has passed, or the water is bad (once a day). */
    public static boolean waterDue(ServerLevel level, AquaristEntity npc, TankBlockEntity c) {
        if (npc.taskLevel(AquaristTask.WATER) <= 0 || !npc.mayDo(c.getTank().id(), AquaristTask.WATER)) return false;
        TankData t = c.getTank();
        if (t.waterMb() <= 0 || waterAmount(t, npc.taskLevel(AquaristTask.WATER)) <= 0) return false;
        long now = level.getGameTime();
        long mine = t.aquaristDone(AquaristTask.WATER.id());
        if (mine != Long.MIN_VALUE && now - mine < 24000L) return false;
        long last = t.lastWaterChange() >= 0 ? t.lastWaterChange() : t.lastFreshWater();
        long interval = WaterChangerBlockEntity.defaultInterval() * 24000L;
        return last < 0 || now - last >= interval || t.waterQuality() < 0.5F;
    }

    /** M84.2 (point 3): the key of his top-up in the tank's record of his work. */
    static final String TOP_UP = "water_top_up";

    /**
     * M84.2 (point 3, F5): the mB he tops this tank up today (0: not due): once a day, when the level is more than 2 % (at least a
     * bottle) below its {@link org.overengineer.bettacraft.tank.TankWaterTarget target}; never above it; not where a water change
     * controller tops it off through a level sensor; whole bottles in a small tank.
     */
    public static long topUpDue(ServerLevel level, AquaristEntity npc, TankBlockEntity c) {
        if (!Features.enabled(Feature.AQUARIST_TOP_UP) || npc.taskLevel(AquaristTask.WATER) <= 0 || !npc.mayDo(c.getTank().id(), AquaristTask.WATER)) return 0;
        TankData t = c.getTank();
        if (t.waterMb() <= 0 || t.capacityMb() <= 0) return 0;
        long now = level.getGameTime(), mine = t.aquaristDone(TOP_UP);
        if (mine != Long.MIN_VALUE && now - mine < 24000L && now >= mine) return 0;
        if (org.overengineer.bettacraft.tank.TankWaterTarget.toppedByController(level, c)) return 0;
        long missing = Math.min(org.overengineer.bettacraft.tank.TankWaterTarget.mb(level, c) - t.waterMb(),
                org.overengineer.bettacraft.terrarium.WaterLimit.room(level, c));
        if (missing < Math.max(BOTTLE_MB, Math.round(t.capacityMb() * 0.02))) return 0;
        if (inBottles(t, npc.taskLevel(AquaristTask.WATER))) missing = missing / BOTTLE_MB * BOTTLE_MB;
        return Math.max(0, missing);
    }

    /**
     * M84.2: what one water trip does at a tank: {@code change} mB out and in again (a water change), {@code top} mB more in (the
     * top-up); {@code fresh}: plain water (tap water, a water source); else water of the tank's salinity from a store. A salt tank
     * gets its water change with salt water and its top-up with plain water on a trip of its own (the salt stays in the tank).
     */
    public record WaterTrip(long change, long top, boolean fresh) {
        public boolean any() {
            return change > 0 || top > 0;
        }

        public long total() {
            return change + top;
        }
    }

    public static WaterTrip waterTrip(ServerLevel level, AquaristEntity npc, TankBlockEntity c) {
        TankData t = c.getTank();
        long change = waterDue(level, npc, c) ? waterAmount(t, npc.taskLevel(AquaristTask.WATER)) : 0;
        long top = topUpDue(level, npc, c);
        boolean tap = takesTapWater(t);
        if (change > 0 && !tap) top = 0;
        return new WaterTrip(change, top, change <= 0 || tap);
    }

    /**
     * mB he changes at this level (never below the minimum fill while animals live in the tank). M80.3 (F11): in a small tank (less
     * than a bucket at this level) whole bottles, at least one: rounded to bottles, fewer when the minimum fill needs it.
     */
    public static long waterAmount(TankData t, int lvl) {
        long amount = Math.round(t.capacityMb() * WATER_SHARE[Math.max(1, Math.min(3, lvl)) - 1]);
        long min = !TankInhabitants.needsWater(t) ? 0 : Math.round(ServerConfig.getOr(ServerConfig.TANK_MIN_FILL_TO_INSERT, 0.25) * t.capacityMb());
        long room = Math.max(0, t.waterMb() - min);
        if (inBottles(t, lvl)) {
            long bottles = Math.min(Math.max(1, Math.round(amount / (double) BOTTLE_MB)), room / BOTTLE_MB);
            return Math.max(0, bottles) * BOTTLE_MB;
        }
        return Math.min(amount, room);
    }

    /** M80.3 (F11): whether he changes the water of this tank in bottles (less than a bucket at his level). */
    public static boolean inBottles(TankData t, int lvl) {
        return t.capacityMb() * WATER_SHARE[Math.max(1, Math.min(3, lvl)) - 1] < BUCKET_MB - 0.5;
    }

    /** M80.3: whether the water job {@code job} goes in bottles (what he holds). */
    static boolean inBottles(ServerLevel level, AquaristEntity npc, Job job) {
        TankBlockEntity c = tank(level, npc, job.tank());
        return c != null && inBottles(c.getTank(), npc.taskLevel(AquaristTask.WATER));
    }

    /** The young of a tank he would move (juvenile and half-grown bettas, young tankmates, froglets), at most {@code max}. */
    public static List<Entity> young(ServerLevel level, TankBlockEntity c, int max) {
        List<Entity> out = new ArrayList<>();
        for (Entity e : TankInhabitants.liveInhabitants(level, c.getTank())) {
            if (out.size() >= max) break;
            boolean young = e instanceof BettaEntity b ? b.lifeStage() == LifeStage.JUVENILE || b.lifeStage() == LifeStage.SUBADULT
                    : e instanceof org.overengineer.bettacraft.entity.tankmate.TankmateEntity m ? !m.isAdult()
                    : e instanceof org.overengineer.bettacraft.entity.frog.DwarfFrogEntity f && !f.isAdult();
            if (young && TankInhabitants.bagTakes(e)) out.add(e);
        }
        return out;
    }

    /** Whether the rearing tank takes this animal (the salt suits it, the tank is not full, M85 (F8 c): its species is below the limit). */
    static boolean rearingTakes(ServerLevel level, TankBlockEntity rearing, Entity e) {
        return rearingRoom(level, rearing, e) && !org.overengineer.bettacraft.tank.PopulationLimit.full(level, rearing.getTank(),
                org.overengineer.bettacraft.tank.PopulationLimit.key(e));
    }

    /** The rearing tank's salt and room suit the animal (without the population limit). */
    static boolean rearingRoom(ServerLevel level, TankBlockEntity rearing, Entity e) {
        var salt = org.overengineer.bettacraft.reef.SaltTolerance.of(e.getType());
        if (org.overengineer.bettacraft.reef.SaltTolerance.refuse(salt, rearing.getTank())) return false;
        TankData t = rearing.getTank();
        List<Entity> live = TankInhabitants.liveInhabitants(level, t);
        int cap = TankInhabitants.hardCap(t.waterMb() / (double) TankData.MB_PER_BLOCK);
        return TankInhabitants.stocking(live, t) + TankInhabitants.weight(e) <= cap + 1e-6;
    }

    /** M66: the key of an animal's species for the rearing tanks' filters: "betta", the tankmate species id, "dwarf_frog", else the type id. */
    public static String speciesKey(Entity e) {
        if (e instanceof BettaEntity) return "betta";
        if (e instanceof org.overengineer.bettacraft.entity.tankmate.TankmateEntity m) return m.species().id();
        if (e instanceof org.overengineer.bettacraft.entity.frog.DwarfFrogEntity) return "dwarf_frog";
        return net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE.getKey(e.getType()).toString();
    }

    /** M66: the species a rearing tank can be limited to (the animals that grow up in a tank): key and translation key. */
    public static List<String[]> speciesOptions() {
        List<String[]> out = new ArrayList<>();
        out.add(new String[]{"betta", org.overengineer.bettacraft.registry.ModEntities.BETTA.get().getDescriptionId()});
        for (var sp : org.overengineer.bettacraft.tankmates.TankmateSpecies.values()) out.add(new String[]{sp.id(), sp.translationKey()});
        out.add(new String[]{"dwarf_frog", org.overengineer.bettacraft.registry.ModEntities.DWARF_FROG.get().getDescriptionId()});
        return out;
    }

    /** M66: the first of his rearing tanks (in order) that takes this animal (species switched on, salt suits, room), or null. */
    @Nullable
    public static TankBlockEntity rearingFor(ServerLevel level, AquaristEntity npc, Entity e) {
        String key = speciesKey(e);
        for (AquaristEntity.RearingTank r : npc.rearingTanks()) {
            if (!r.takes(key)) continue;
            TankBlockEntity c = tank(level, npc, r.tank());
            if (c != null && rearingTakes(level, c, e)) return c;
        }
        return null;
    }

    /** M85 (F8 c): a rearing tank of his for this animal has room but is at the population limit of its species. */
    static boolean limitBlocks(ServerLevel level, AquaristEntity npc, Entity e) {
        String key = speciesKey(e);
        for (AquaristEntity.RearingTank r : npc.rearingTanks()) {
            if (!r.takes(key)) continue;
            TankBlockEntity c = tank(level, npc, r.tank());
            if (c != null && rearingRoom(level, c, e) && !rearingTakes(level, c, e)) return true;
        }
        return false;
    }

    static boolean isRearing(AquaristEntity npc, TankBlockEntity c) {
        for (AquaristEntity.RearingTank r : npc.rearingTanks()) if (r.tank().equals(c.getTank().id())) return true;
        return false;
    }

    // ------------------------------------------------------------------ planning

    /** The next round of jobs (empty: nothing to do now). */
    public static List<Job> plan(ServerLevel level, AquaristEntity npc) {
        List<Job> jobs = planJobs(level, npc);
        if (org.overengineer.bettacraft.debug.LogArea.AQUARIST.trace) org.overengineer.bettacraft.debug.LogArea.AQUARIST.trace("aquarist {} plans {}", npc.getUUID(), jobs); // M57
        return jobs;
    }

    private static List<Job> planJobs(ServerLevel level, AquaristEntity npc) {
        List<Job> jobs = new ArrayList<>();
        // things he still carries come first
        if (!npc.carriedAnimals().isEmpty()) {
            jobs.add(new Job(Kind.RELEASE_YOUNG, npc.carriedTo() != null ? npc.carriedTo() : npc.rearingTank()));
            return jobs;
        }
        if (npc.waterMb() > 0 && npc.waterFor() != null) {
            jobs.add(new Job(Kind.CHANGE_WATER, npc.waterFor()));
            jobs.add(new Job(Kind.DEPOSIT, null));
            return jobs;
        }
        // M80.3: no way to his workplace or his chest a short while ago: no round until he tries again
        if (npc.unreachableNow(level, "workplace") || npc.unreachableNow(level, "chest")) return jobs;
        List<Job> food = foodJobs(level, npc); // M84: the task Food at a food bench
        List<TankBlockEntity> tanks = tanks(level, npc);
        tanks.removeIf(c -> npc.unreachableNow(level, String.valueOf(c.getTank().id()))); // M80.3: no way there a short while ago
        if (tanks.isEmpty()) {
            jobs.addAll(food);
            if (!jobs.isEmpty() || npc.hasCarriedItems()) jobs.add(new Job(Kind.DEPOSIT, null));
            return jobs;
        }
        boolean anyFeed = false;
        List<TankBlockEntity> tend = new ArrayList<>();
        for (TankBlockEntity c : tanks) {
            boolean feed = feedDue(level, npc, c);
            anyFeed |= feed;
            if (feed || algaeDue(npc, c) || plantsDue(level, npc, c) || warnDue(level, npc, c)) tend.add(c);
        }
        if (anyFeed && !npc.hasFood()) jobs.add(new Job(Kind.FETCH_FOOD, null));
        // the tanks in a chain of nearest neighbours from the workplace
        BlockPos at = npc.workplace();
        while (!tend.isEmpty()) {
            TankBlockEntity best = null;
            double bd = Double.MAX_VALUE;
            for (TankBlockEntity c : tend) {
                double d = c.getBlockPos().distSqr(at);
                if (d < bd) {
                    bd = d;
                    best = c;
                }
            }
            tend.remove(best);
            jobs.add(new Job(Kind.TEND, best.getTank().id()));
            at = best.getBlockPos();
        }
        // one water trip per round (M84.2: a water change, a top-up or both): water at the workplace, else (M80.3, F7) a water source
        // within range() of it (M84.2: endless water only, a single water block is not used up)
        for (TankBlockEntity c : tanks) {
            WaterTrip trip = waterTrip(level, npc, c);
            if (!trip.any()) continue;
            BlockPos source = null;
            if (sourceWater(level, npc, trip.fresh(), c.getTank().salinity(), 1, false) <= 0) {
                source = trip.fresh() ? nearWater(level, npc) : null;
                if (source == null) {
                    complainNoWater(level, npc, c, trip.fresh());
                    break;
                }
                if (npc.unreachableNow(level, "water")) break;
            }
            jobs.add(new Job(Kind.FETCH_WATER, c.getTank().id(), null, source));
            jobs.add(new Job(Kind.CHANGE_WATER, c.getTank().id()));
            break;
        }
        // one trip with young: from the first tank that has some a rearing tank takes (M66: the first of several that takes the animal)
        int perTrip = npc.taskLevel(AquaristTask.YOUNG);
        if (perTrip > 0 && !npc.rearingTanks().isEmpty()) {
            for (TankBlockEntity c : tanks) {
                if (isRearing(npc, c) || !npc.mayDo(c.getTank().id(), AquaristTask.YOUNG)) continue;
                TankBlockEntity target = null;
                for (Entity e : young(level, c, 64)) {
                    target = rearingFor(level, npc, e);
                    if (target != null) break;
                }
                if (target == null) {
                    // M85 (F8 c): a rearing tank would take the young but is at its population limit for them: he says so
                    for (Entity e : young(level, c, 64)) if (limitBlocks(level, npc, e)) {
                        npc.complain(level, "rearing_limit", c);
                        break;
                    }
                    continue;
                }
                // M84 (F3): empty fish bags (or buckets) from his chests; without any he says so and the young stay
                if (bagsNeeded()) {
                    int have = containers(List.of(npc.bag())), inChests = containers(chests(level, npc));
                    if (have + inChests <= 0) {
                        npc.complain(level, "no_bags", c);
                        break;
                    }
                    if (have < YOUNG_PER_TRIP[perTrip - 1] && inChests > 0) jobs.add(new Job(Kind.FETCH_BAGS, null));
                }
                jobs.add(new Job(Kind.TAKE_YOUNG, c.getTank().id(), target.getTank().id()));
                jobs.add(new Job(Kind.RELEASE_YOUNG, target.getTank().id()));
                break;
            }
        }
        jobs.addAll(food);
        if (!jobs.isEmpty() || npc.hasCarriedItems()) jobs.add(new Job(Kind.DEPOSIT, null));
        return jobs;
    }

    /** M84 (F2): a food round when one is due (at most every AquaristFood.EVERY ticks): fetch the supplies, work at the bench. */
    static List<Job> foodJobs(ServerLevel level, AquaristEntity npc) {
        List<Job> out = new ArrayList<>();
        if (!AquaristFood.on(npc) || npc.unreachableNow(level, "bench")) return out;
        long now = level.getGameTime();
        if (now - npc.lastFoodRound() < AquaristFood.EVERY && now >= npc.lastFoodRound()) return out;
        npc.setLastFoodRound(now);
        AquaristFood.Need n = AquaristFood.due(level, npc);
        npc.setFoodRound(n);
        if (n == null) return out;
        if (!n.fetch().isEmpty()) out.add(new Job(Kind.FETCH_FOOD_SUPPLIES, null));
        // M84.1: the water near the bench, the bench, the furnaces
        if (n.plan() != null && !n.plan().fills.isEmpty() && n.plan().water != null) out.add(new Job(Kind.FOOD_FILL, null, null, n.plan().water));
        out.add(new Job(Kind.FOOD_WORK, null, null, n.bench().getFirst()));
        if (n.plan() != null) for (BlockPos f : n.plan().furnaces()) out.add(new Job(Kind.FOOD_FURNACE, null, null, f));
        for (BlockPos d : n.remote()) out.add(new Job(Kind.FOOD_FURNACE, null, null, d)); // M84.2: tubs and food makers away from the bench
        return out;
    }

    // ------------------------------------------------------------------ doing

    /** Does the job (he is there). Returns follow-up jobs to put in front of the queue (usually none). */
    public static List<Job> perform(ServerLevel level, AquaristEntity npc, Job job) {
        if (org.overengineer.bettacraft.debug.LogArea.AQUARIST.debug) org.overengineer.bettacraft.debug.LogArea.AQUARIST.debug("aquarist {} at {}: {} (tank {})", npc.getUUID(), npc.blockPosition(), job.kind(), job.tank()); // M57
        List<Job> next = new ArrayList<>();
        switch (job.kind()) {
            case FETCH_FOOD -> fetchFood(level, npc);
            case TEND -> {
                TankBlockEntity c = tank(level, npc, job.tank());
                if (c != null) tend(level, npc, c);
            }
            case FETCH_WATER -> {
                TankBlockEntity c = tank(level, npc, job.tank());
                if (c != null) fetchWater(level, npc, c, job.at());
            }
            case CHANGE_WATER -> {
                TankBlockEntity c = tank(level, npc, job.tank());
                if (c != null) changeWater(level, npc, c);
                else npc.pourBackWater(level);
            }
            case TAKE_YOUNG -> {
                TankBlockEntity c = tank(level, npc, job.tank());
                if (c != null) takeYoung(level, npc, c, job.to());
            }
            case RELEASE_YOUNG, RETURN_YOUNG -> {
                TankBlockEntity c = tank(level, npc, job.tank());
                int left = c == null ? npc.carriedAnimals().size() : releaseYoung(level, npc, c, job.kind() == Kind.RETURN_YOUNG);
                if (left > 0) {
                    // the rearing tank did not take them (full, gone, locked): back into the tank they came from
                    if (job.kind() == Kind.RELEASE_YOUNG && npc.carriedFrom() != null && !npc.carriedFrom().equals(job.tank())) {
                        next.add(new Job(Kind.RETURN_YOUNG, npc.carriedFrom()));
                    } else {
                        npc.storeCarriedAnimals(level); // nowhere to go: as filled fish bags into a chest at the workplace
                    }
                }
            }
            case DEPOSIT -> deposit(level, npc);
            case FETCH_BAGS -> fetchBags(level, npc);
            case FETCH_FOOD_SUPPLIES -> {
                AquaristFood.Need n = npc.foodRound() != null ? npc.foodRound() : AquaristFood.due(level, npc);
                if (n != null) AquaristFood.fetch(level, npc, n);
            }
            case FOOD_WORK -> {
                AquaristFood.Need n = npc.foodRound();
                if (job.at() != null) AquaristFood.work(level, npc, List.of(job.at()), n == null ? null : n.plan());
            }
            case FOOD_FILL -> {
                AquaristFood.Need n = npc.foodRound();
                if (n != null && n.plan() != null) AquaristCook.fill(level, npc, n.plan());
            }
            case FOOD_FURNACE -> {
                AquaristFood.Need n = npc.foodRound();
                if (job.at() != null) AquaristCook.furnace(level, npc, n == null || n.plan() == null ? new AquaristCook.Plan() : n.plan(), job.at());
            }
        }
        return next;
    }

    // ---- food

    /** Whether he would take this stack as food for the tanks. */
    static boolean isTankFood(ItemStack s) {
        return !s.isEmpty() && (s.is(ModTags.BETTA_FOOD) || org.overengineer.bettacraft.terrarium.TerrariumFood.isFood(s));
    }

    /**
     * Takes food from the chests at the workplace: a few items of each kind, up to four kinds. M84.2 (F6 a): first the kinds an animal of
     * a tank due for feeding eats (live food first), then the rest; it took the first four kinds before (four kinds of live food left
     * the turtle food in the chest). No food at all: he says where his chest is.
     */
    static void fetchFood(ServerLevel level, AquaristEntity npc) {
        List<TankBlockEntity> all = tanks(level, npc);
        int tanks = Math.max(1, all.size());
        List<Entity> eaters = new ArrayList<>();
        for (TankBlockEntity c : all) if (feedDue(level, npc, c)) eaters.addAll(eaters(level, c));
        java.util.function.Predicate<ItemStack> wanted = s -> eaters.stream().anyMatch(e -> AquaristCook.eats(e, s));
        int kinds = 0;
        Set<net.minecraft.world.item.Item> seen = new HashSet<>();
        for (int pass = 0; pass < 4; pass++) {
            boolean live = pass % 2 == 0, needed = pass < 2;
            for (IItemHandler h : chests(level, npc)) {
                for (int i = 0; i < h.getSlots() && kinds < 4; i++) {
                    ItemStack s = h.getStackInSlot(i);
                    if (!isTankFood(s) || s.is(ModTags.LIVE_FOOD) != live || seen.contains(s.getItem())) continue;
                    if (!eaters.isEmpty() && wanted.test(s) != needed) continue;
                    if (eaters.isEmpty() && !needed) continue;
                    int want = Math.min(s.getCount(), FOOD_PER_TANK * tanks);
                    ItemStack sim = h.extractItem(i, want, true);
                    if (sim.isEmpty()) continue;
                    ItemStack rest = ItemHandlerHelper.insertItemStacked(npc.bag(), sim, true);
                    int fits = sim.getCount() - rest.getCount();
                    if (fits <= 0) continue;
                    ItemStack got = h.extractItem(i, fits, false);
                    ItemStack left = ItemHandlerHelper.insertItemStacked(npc.bag(), got, false);
                    if (!left.isEmpty()) ItemHandlerHelper.insertItemStacked(h, left, false); // never lost
                    seen.add(s.getItem());
                    kinds++;
                }
            }
        }
        if (kinds == 0) {
            BlockPos at = npc.chest() != null ? npc.chest() : npc.workplace() != null ? npc.workplace() : npc.blockPosition();
            npc.complain(level, "no_food_chest", "no_food", net.minecraft.network.chat.Component.translatable("message.bettacraft.aquarist.complaint.no_food_chest",
                    org.overengineer.bettacraft.util.Places.of(at)), null);
        } else npc.swingWork(level, npc.workplace());
    }

    /** M84.2 (F6 a): the animals of a tank that eat from his hand: fish and terrarium animals living in it. */
    static List<Entity> eaters(ServerLevel level, TankBlockEntity c) {
        return TankInhabitants.liveInhabitants(level, c.getTank());
    }

    /** M84.2 (F6 a): examples of the food of each kind, by which he names what an animal wants. */
    static List<ItemStack> foodExamples() {
        List<ItemStack> out = new ArrayList<>();
        for (var it : List.of(org.overengineer.bettacraft.registry.ModItems.BETTA_PELLETS, org.overengineer.bettacraft.registry.ModItems.FISH_FLAKES,
                org.overengineer.bettacraft.registry.ModItems.FOOD_GRANULES, org.overengineer.bettacraft.registry.ModItems.ALGAE_WAFER,
                org.overengineer.bettacraft.registry.ModItems.SHELL_FOOD, org.overengineer.bettacraft.registry.ModItems.FROZEN_MOSQUITO_LARVAE,
                org.overengineer.bettacraft.registry.ModItems.FROZEN_DAPHNIA, org.overengineer.bettacraft.registry.ModItems.MOSQUITO_LARVAE,
                org.overengineer.bettacraft.registry.ModItems.DAPHNIA, org.overengineer.bettacraft.registry.ModItems.INFUSORIA,
                org.overengineer.bettacraft.registry.ModItems.FRY_POWDER, org.overengineer.bettacraft.registry.ModItems.CRICKETS,
                org.overengineer.bettacraft.registry.ModItems.FRUIT_FLIES)) out.add(new ItemStack(it.get()));
        for (var it : List.of(net.minecraft.world.item.Items.DANDELION, net.minecraft.world.item.Items.COD)) out.add(new ItemStack(it));
        return out;
    }

    /**
     * M84.2 (F6 a): what the animals of a tank want, per kind of animal (up to three, "and n more"): "2 Leopard Geckos: Crickets, Fruit
     * Flies; 3 Corydoras: Food Granules, Algae Wafer, Frozen Daphnia", and what he has that is too big for them.
     */
    public static net.minecraft.network.chat.Component wants(List<Entity> animals, List<ItemStack> has) {
        java.util.Map<EntityType<?>, List<Entity>> byKind = new java.util.LinkedHashMap<>();
        for (Entity e : animals) byKind.computeIfAbsent(e.getType(), k -> new ArrayList<>()).add(e);
        net.minecraft.network.chat.MutableComponent out = net.minecraft.network.chat.Component.empty();
        int shown = 0;
        List<ItemStack> examples = foodExamples();
        for (var e : byKind.entrySet()) {
            if (shown == 3) {
                out.append(net.minecraft.network.chat.Component.translatable("message.bettacraft.aquarist.wants.more", byKind.size() - 3));
                break;
            }
            Entity one = e.getValue().getFirst();
            net.minecraft.network.chat.MutableComponent foods = net.minecraft.network.chat.Component.empty();
            int n = 0;
            for (ItemStack f : examples) {
                if (n >= 4 || !AquaristCook.eats(one, f)) continue;
                if (n > 0) foods.append(", ");
                foods.append(f.getHoverName().plainCopy());
                n++;
            }
            net.minecraft.network.chat.MutableComponent big = net.minecraft.network.chat.Component.empty();
            int b = 0;
            for (ItemStack f : has) {
                if (b >= 2 || f.isEmpty() || org.overengineer.bettacraft.food.FoodSize.fits(one, f) || !isTankFood(f)) continue;
                if (b > 0) big.append(", ");
                big.append(f.getHoverName().plainCopy());
                b++;
            }
            if (shown > 0) out.append("; ");
            out.append(wantsLine(one.getType(), e.getValue().size(), n > 0 ? foods : net.minecraft.network.chat.Component.translatable("message.bettacraft.aquarist.wants.unknown")));
            if (b > 0) out.append(net.minecraft.network.chat.Component.translatable("message.bettacraft.aquarist.wants.too_big", big));
            shown++;
        }
        return out;
    }

    /** Vanilla animals with a name for several of them ({@code bettacraft.wants_name.minecraft.<id>}, made by the data generator). */
    public static final java.util.Set<String> WANTS_NAMES_VANILLA = java.util.Set.of("axolotl", "tropical_fish", "cod", "salmon", "pufferfish",
            "turtle", "frog", "tadpole", "dolphin", "squid", "glow_squid");

    /**
     * One kind of animal and what it wants, in the right number: "1 Betta wants ..." / "3 Bettas want ...". The name for several is the
     * key {@code bettacraft.wants_name.<namespace>.<id>} (English: the plural; German says "3 Tiere der Art Betta" and keeps the name);
     * animals of other mods without such a key say "3 animals of the kind ...".
     */
    static net.minecraft.network.chat.Component wantsLine(EntityType<?> type, int count, net.minecraft.network.chat.Component foods) {
        var name = type.getDescription().plainCopy();
        if (count == 1) return net.minecraft.network.chat.Component.translatable("message.bettacraft.aquarist.wants.one", 1, name, foods);
        var id = net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE.getKey(type);
        boolean named = org.overengineer.bettacraft.BettaCraft.MOD_ID.equals(id.getNamespace())
                || "minecraft".equals(id.getNamespace()) && WANTS_NAMES_VANILLA.contains(id.getPath());
        if (!named) return net.minecraft.network.chat.Component.translatable("message.bettacraft.aquarist.wants.many_other", count, name, foods);
        return net.minecraft.network.chat.Component.translatable("message.bettacraft.aquarist.wants.many", count, name, foods,
                net.minecraft.network.chat.Component.translatable("bettacraft.wants_name." + id.getNamespace() + "." + id.getPath()));
    }

    /**
     * M85 (F3 a): what he holds at a tank: the food he gives first when a feeding is due (live food first, like {@link #feed}), else the
     * algae scraper for algae, the shears for plants, nothing for a look at the warnings.
     */
    public static ItemStack tendTool(ServerLevel level, AquaristEntity npc, Job job) {
        TankBlockEntity c = tank(level, npc, job.tank());
        if (c == null) return ItemStack.EMPTY;
        if (feedDue(level, npc, c)) {
            for (boolean live : new boolean[]{true, false}) {
                for (int i = 0; i < npc.bag().getSlots(); i++) {
                    ItemStack s = npc.bag().getStackInSlot(i);
                    if (!s.isEmpty() && s.is(ModTags.BETTA_FOOD) && s.is(ModTags.LIVE_FOOD) == live) return s.copyWithCount(1);
                }
            }
        }
        if (algaeDue(npc, c)) return new ItemStack(org.overengineer.bettacraft.registry.ModItems.ALGAE_SCRAPER.get());
        if (plantsDue(level, npc, c)) return new ItemStack(net.minecraft.world.item.Items.SHEARS);
        return ItemStack.EMPTY;
    }

    /** At a tank: the feeding, the algae, the plants and the look for warnings that are due. */
    static void tend(ServerLevel level, AquaristEntity npc, TankBlockEntity c) {
        TankData t = c.getTank();
        if (feedDue(level, npc, c)) feed(level, npc, c);
        if (algaeDue(npc, c)) {
            int n = 0;
            for (Direction d : Direction.Plane.HORIZONTAL) n += TankAlgae.scrape(level, c, t.anchor(), d, true);
            if (n > 0) {
                t.setAquaristDone(AquaristTask.ALGAE.id(), level.getGameTime());
                TankCare.log(level, c, "log.bettacraft.aquarist.algae", npc.logName(), String.valueOf(n));
                level.playSound(null, c.getBlockPos(), SoundEvents.BRUSH_GENERIC, SoundSource.NEUTRAL, 0.6F, 1.2F);
            }
        }
        if (plantsDue(level, npc, c)) trimPlants(level, npc, c);
        if (npc.taskLevel(AquaristTask.WARN) > 0 && npc.mayDo(t.id(), AquaristTask.WARN)) {
            npc.markWarnLook(t.id(), level.getGameTime());
            npc.reportWarnings(level, c, warnings(level, c, npc.taskLevel(AquaristTask.WARN)));
        }
        c.setChanged();
    }

    /** Feeds from his bag like a feeder does (live food first; every fish once). */
    static void feed(ServerLevel level, AquaristEntity npc, TankBlockEntity c) {
        // M79.9: the bottles of bottled food go into the chests at his workplace (dropped at the tank when they are full)
        java.util.List<ItemStack> empties = new java.util.ArrayList<>();
        IItemHandler items = new org.overengineer.bettacraft.food.FoodBottles.Collecting(npc.bag(), empties);
        Set<UUID> fed = new HashSet<>();
        int used = 0;
        for (boolean live : new boolean[]{true, false}) {
            for (int i = 0; i < items.getSlots(); i++) {
                ItemStack s = items.getStackInSlot(i);
                if (s.isEmpty() || !s.is(ModTags.BETTA_FOOD) || s.is(ModTags.LIVE_FOOD) != live) continue;
                int n = TankCare.feed(level, c, s, s.getCount(), fed);
                if (n > 0) {
                    ItemStack shown = s.copyWithCount(1);
                    items.extractItem(i, n, false);
                    used += n;
                    level.sendParticles(new ItemParticleOption(ParticleTypes.ITEM, net.minecraft.world.item.ItemStackTemplate.fromNonEmptyStack(shown)), c.getTank().anchor().getX() + 0.5,
                            c.getTank().max().getY() + 0.9, c.getTank().anchor().getZ() + 0.5, 6, 0.3, 0.05, 0.3, 0.02);
                }
            }
        }
        used += org.overengineer.bettacraft.terrarium.TerrariumFood.feedFromFeeder(level, c, items);
        used += org.overengineer.bettacraft.foreign.ForeignFood.feedFromFeeder(level, c, items);
        org.overengineer.bettacraft.food.FoodBottles.storeAll(level, c.getTank().max(), empties, chests(level, npc));
        if (used > 0) {
            c.getTank().setAquaristDone(AquaristTask.FEED.id(), feedKey(level.getOverworldClockTime(), npc.taskLevel(AquaristTask.FEED)));
            TankCare.log(level, c, "log.bettacraft.aquarist.fed", npc.logName(), String.valueOf(used));
            level.playSound(null, c.getBlockPos(), SoundEvents.GENERIC_SPLASH, SoundSource.NEUTRAL, 0.3F, 1.6F);
        } else if (eaters(level, c).isEmpty()) {
            // nobody here eats from his hand (small animals only, an empty tank): nothing to say
            c.getTank().setAquaristDone(AquaristTask.FEED.id(), feedKey(level.getOverworldClockTime(), npc.taskLevel(AquaristTask.FEED)));
        } else {
            // M84.2 (F6 a): nothing he has (or nothing at all) suits the animals: he says which animals want what, once a day per tank;
            // counts as done for this feeding (he does not walk back and forth)
            c.getTank().setAquaristDone(AquaristTask.FEED.id(), feedKey(level.getOverworldClockTime(), npc.taskLevel(AquaristTask.FEED)));
            List<ItemStack> has = new ArrayList<>();
            for (int i = 0; i < npc.bag().getSlots(); i++) if (!npc.bag().getStackInSlot(i).isEmpty()) has.add(npc.bag().getStackInSlot(i));
            String msgKey = npc.hasFood() ? "message.bettacraft.aquarist.complaint.food_unsuited" : "message.bettacraft.aquarist.complaint.no_food_for";
            net.minecraft.network.chat.Component want = wants(eaters(level, c), has);
            boolean hint = AquaristCook.on(npc);
            // M85 (point 10): the same text for several tanks (the report says it once)
            java.util.function.Function<net.minecraft.network.chat.Component, net.minecraft.network.chat.Component> rebuild = where -> {
                net.minecraft.network.chat.MutableComponent m = net.minecraft.network.chat.Component.translatable(msgKey, where, want);
                if (hint) m.append(net.minecraft.network.chat.Component.translatable("message.bettacraft.aquarist.complaint.food_making_hint"));
                return m;
            };
            net.minecraft.network.chat.Component place = org.overengineer.bettacraft.util.Places.tank(c);
            npc.complain(level, npc.hasFood() ? "food_unsuited" : "no_food", "food:" + c.getTank().id(), rebuild.apply(place), c, place, rebuild);
        }
    }

    /** Thins the floating plants and trims the grown aquarium plants; the plants and cuttings go into his bag. */
    static void trimPlants(ServerLevel level, AquaristEntity npc, TankBlockEntity c) {
        int lvl = npc.taskLevel(AquaristTask.PLANTS);
        int got = 0;
        TankData t = c.getTank();
        if (!t.plants().isEmpty() && TankPlants.coverage(t) >= FLOATING_FROM[lvl - 1] && npc.bagFreeSlots() >= 3) {
            List<ItemStack> items = TankPlants.thin(level, c);
            for (ItemStack s : items) {
                got += s.getCount();
                npc.putInBag(level, s);
            }
            if (!items.isEmpty()) TankCare.log(level, c, "log.bettacraft.plants_thinned", npc.logName(), String.valueOf(got));
        }
        ServerLevel interior = InteriorManager.interiorLevel(level.getServer());
        InteriorRegion r = InteriorPlants.region(level.getServer(), t);
        if (interior != null && r != null) {
            int trims = 0;
            for (InteriorPlant p : trimmable(level, c, lvl)) {
                if (trims >= TRIMS_PER_VISIT || npc.bagFreeSlots() < 1) break;
                int n = InteriorPlants.trimBy(interior, r, p, npc.logName());
                if (n <= 0) continue;
                npc.putInBag(level, InteriorPlants.item(p.species, 0).copyWithCount(n));
                got += n;
                trims++;
            }
        }
        if (got > 0) {
            t.setAquaristDone(AquaristTask.PLANTS.id(), level.getGameTime());
            level.playSound(null, c.getBlockPos(), SoundEvents.SHEEP_SHEAR, SoundSource.NEUTRAL, 0.6F, 1.4F);
        }
    }

    /** Puts what he carries (cuttings, the food he did not use) into the chests at the workplace. */
    static void deposit(ServerLevel level, AquaristEntity npc) {
        boolean full = false;
        IItemHandler plants = plantChest(level, npc);
        for (int i = 0; i < npc.bag().getSlots(); i++) {
            ItemStack s = npc.bag().getStackInSlot(i);
            if (s.isEmpty()) continue;
            ItemStack rest = s.copy();
            // M84.1 (F4): the plants he trimmed go into his plant chest first (full: into his normal chest)
            if (plants != null && isCutting(rest)) rest = ItemHandlerHelper.insertItemStacked(plants, rest, false);
            for (IItemHandler h : chests(level, npc)) {
                rest = ItemHandlerHelper.insertItemStacked(h, rest, false);
                if (rest.isEmpty()) break;
            }
            npc.bag().setStackInSlot(i, rest);
            if (!rest.isEmpty()) full = true;
        }
        if (full) npc.complain(level, "chest_full", null);
        npc.pourBackWater(level);
    }

    // ---- water

    /** Takes (or with {@code simulate} only counts) up to {@code mb} of water that suits the tank from the workplace. */
    static long sourceWater(ServerLevel level, AquaristEntity npc, TankData t, long mb, boolean execute) {
        return sourceWater(level, npc, takesTapWater(t), t.salinity(), mb, execute);
    }

    /** M84.2: {@code fresh}: plain water (a top-up, also of a salt tank); else water of {@code salinity} from a store. */
    static long sourceWater(ServerLevel level, AquaristEntity npc, boolean fresh, float salinity, long mb, boolean execute) {
        BlockPos wp = npc.workplace();
        if (wp == null || mb <= 0) return 0;
        long got = 0;
        for (IFluidHandler h : WaterSources.handlers(level, wp)) {
            if (got >= mb) break;
            FluidStack peek = FluidMoves.peekWater(h, (int) Math.min(Integer.MAX_VALUE, mb - got));
            if (peek.isEmpty()) continue;
            WaterValues v = WaterValues.from(peek);
            float salt = v == null ? 0F : v.salinity();
            if (fresh ? salt >= Salinity.BRACKISH_FROM : Math.abs(salt - salinity) > 5F) continue;
            if (!execute) {
                got += peek.getAmount();
                continue;
            }
            FluidStack drained = h.drain(peek, IFluidHandler.FluidAction.EXECUTE);
            if (drained.isEmpty()) continue;
            npc.addWater(drained.getAmount(), WaterValues.from(drained));
            got += drained.getAmount();
        }
        // a water source block next to the workplace: endless tap water (fresh tanks only)
        if (got < mb && fresh && WaterSources.endless(level, wp)) {
            if (execute) npc.addWater((int) (mb - got), null);
            got = mb;
        }
        // M84.2 (F20 e, F21 b): else the water of his canisters that matches the tank, in whole bottles: fresh water (a top-up, a
        // fresh tank) plain or swamp water, a sea water tank salt water
        var kinds = fresh ? List.of(org.overengineer.bettacraft.containers.WaterFill.Kind.PLAIN, org.overengineer.bettacraft.containers.WaterFill.Kind.SWAMP)
                : Math.abs(Salinity.SEA - salinity) <= 5F ? List.of(org.overengineer.bettacraft.containers.WaterFill.Kind.SALT) : List.<org.overengineer.bettacraft.containers.WaterFill.Kind>of();
        for (var kind : kinds) {
            if (got >= mb) break;
            if (!execute) {
                got += Math.min(mb - got, AquaristCook.canisterWater(level, npc, kind, Long.MAX_VALUE, false));
                continue;
            }
            long c = AquaristCook.canisterWater(level, npc, kind, (mb - got) / BOTTLE_MB * BOTTLE_MB, true);
            if (c > 0) npc.addWater((int) c, kind == org.overengineer.bettacraft.containers.WaterFill.Kind.SALT ? WaterValues.sea(WaterValues.FLUID_TEMP) : null);
            got += c;
        }
        return got;
    }

    /** Whether tap water suits the tank (fresh water; salt and brackish tanks need water of their salinity from a store). */
    static boolean takesTapWater(TankData t) {
        return Salinity.kind(t.salinity()) == Salinity.Kind.FRESH || t.salinity() < Salinity.BRACKISH_FROM;
    }

    /**
     * M80.3 (F7): the water source block nearest to his workplace within {@link #WATER_RADIUS} (an endless one first: a water
     * block with two more sources next to it), for a tank that takes tap water; null: none. Water blocks and water-filled blocks
     * (a slab, a fence with water) count; the glass of a tank and our filter parts do not.
     */
    @Nullable
    public static BlockPos nearWater(ServerLevel level, AquaristEntity npc, TankData t) {
        return takesTapWater(t) ? nearWater(level, npc) : null;
    }

    /**
     * M84.2 (F5 d, point 8): the endless water source nearest to his workplace within {@link #range()} (also up and down); a single
     * water block he does not use up (null then). Remembered per aquarist: the last one is checked first (one block), a new search at
     * most every five minutes or when it is gone; sections of the world without water are skipped at once.
     */
    @Nullable
    public static BlockPos nearWater(ServerLevel level, AquaristEntity npc) {
        BlockPos wp = npc.workplace();
        if (wp == null) return null;
        return AquaristScan.water(level, npc, wp, range());
    }

    /** A water source (a water block or a water-filled block), not the glass of a tank and not a filter part. */
    static boolean isWaterSource(net.minecraft.world.level.block.state.BlockState s) {
        if (s.getBlock() instanceof org.overengineer.bettacraft.tank.TankBlock || s.getBlock() instanceof org.overengineer.bettacraft.filter.FilterPartBlock) return false;
        var f = s.getFluidState();
        return f.is(net.minecraft.tags.FluidTags.WATER) && f.isSource();
    }

    /**
     * An endless water source: a water block with two more sources next to it (endless water of vanilla, when the game rule lets
     * water make new sources). A single water block or a water-filled block is used up, as a bucket of a player would use it up.
     */
    static boolean endlessWater(ServerLevel level, BlockPos p) {
        if (!level.getBlockState(p).is(net.minecraft.world.level.block.Blocks.WATER)) return false;
        if (!level.getGameRules().get(net.minecraft.world.level.gamerules.GameRules.WATER_SOURCE_CONVERSION)) return false;
        int n = 0;
        for (Direction d : Direction.Plane.HORIZONTAL) {
            BlockPos q = p.relative(d);
            if (level.isLoaded(q) && isWaterSource(level.getBlockState(q))) n++;
        }
        return n >= 2;
    }

    /** Takes up to {@code mb} of tap water from the water source at {@code at} (an endless one stays, a single one is used up). */
    static long sourceAt(ServerLevel level, AquaristEntity npc, TankData t, BlockPos at, long mb) {
        return takesTapWater(t) ? sourceAt(level, npc, at, mb) : 0;
    }

    /** M84.2 (F5 d): plain water from the endless water source at {@code at}; a single water block he leaves (it was used up before). */
    static long sourceAt(ServerLevel level, AquaristEntity npc, BlockPos at, long mb) {
        if (mb <= 0 || !level.isLoaded(at) || !isWaterSource(level.getBlockState(at)) || !endlessWater(level, at)) return 0;
        npc.addWater((int) mb, null);
        return mb;
    }

    /** M80.3 (F9): the complaint without water, saying what is missing (fresh: where to put water; salt: salt water from a store). */
    static void complainNoWater(ServerLevel level, AquaristEntity npc, @Nullable TankBlockEntity c) {
        complainNoWater(level, npc, c, c == null || takesTapWater(c.getTank()));
    }

    /** M84.2: {@code fresh}: he needed plain water; a single water block near his workplace is named (he does not use it up). */
    static void complainNoWater(ServerLevel level, AquaristEntity npc, @Nullable TankBlockEntity c, boolean fresh) {
        BlockPos wp = npc.workplace() != null ? npc.workplace() : npc.blockPosition();
        net.minecraft.network.chat.Component where = org.overengineer.bettacraft.util.Places.of(wp);
        BlockPos single = fresh ? AquaristScan.singleWater(level, wp, range()) : null;
        if (single != null) {
            npc.complain(level, "no_water_single", "no_water", net.minecraft.network.chat.Component.translatable("message.bettacraft.aquarist.complaint.no_water_single",
                    org.overengineer.bettacraft.util.Places.of(single), String.valueOf(range())), c);
        } else if (!fresh) {
            npc.complain(level, "no_water_salt", "no_water", net.minecraft.network.chat.Component.translatable("message.bettacraft.aquarist.complaint.no_water_salt",
                    org.overengineer.bettacraft.util.Places.tank(c), where), c);
        } else {
            npc.complain(level, "no_water_fresh", "no_water", net.minecraft.network.chat.Component.translatable("message.bettacraft.aquarist.complaint.no_water_fresh",
                    where, String.valueOf(range())), c);
        }
    }

    static void fetchWater(ServerLevel level, AquaristEntity npc, TankBlockEntity c, @Nullable BlockPos at) {
        WaterTrip trip = waterTrip(level, npc, c);
        long want = trip.total();
        if (want <= 0) return;
        npc.pourBackWater(level);
        long got = at != null ? trip.fresh() ? sourceAt(level, npc, at, want) : 0 : sourceWater(level, npc, trip.fresh(), c.getTank().salinity(), want, true);
        if (got <= 0) {
            complainNoWater(level, npc, c, trip.fresh());
            return;
        }
        npc.setWaterFor(c.getTank().id());
        BlockPos from = at != null ? at : npc.workplace();
        npc.swingWork(level, from);
        boolean bottles = inBottles(c.getTank(), npc.taskLevel(AquaristTask.WATER));
        level.playSound(null, from, bottles ? SoundEvents.BOTTLE_FILL : SoundEvents.BUCKET_FILL, SoundSource.NEUTRAL, 0.6F, 1.0F);
    }

    static void changeWater(ServerLevel level, AquaristEntity npc, TankBlockEntity c) {
        TankData t = c.getTank();
        int lvl = npc.taskLevel(AquaristTask.WATER);
        boolean bottles = inBottles(t, lvl);
        WaterTrip trip = waterTrip(level, npc, c);
        long amount = Math.min(npc.waterMb(), trip.change());
        if (bottles) amount = amount / BOTTLE_MB * BOTTLE_MB; // M80.3 (F11): whole bottles only
        long top = Math.min(npc.waterMb() - amount, trip.top()); // M84.2 (point 3): the top-up comes with it
        if (bottles) top = top / BOTTLE_MB * BOTTLE_MB;
        if (amount <= 0 && top <= 0) {
            npc.pourBackWater(level);
            return;
        }
        WaterValues v = npc.waterValues();
        if (amount > 0) TankInteractions.changeWater(level, c, -amount);
        if (v == null) TankInteractions.changeWater(level, c, amount + top);
        else TankInteractions.addWater(level, c, amount + top, v);
        npc.useWater((int) (amount + top));
        if (top > 0) {
            t.setAquaristDone(TOP_UP, level.getGameTime());
            TankCare.log(level, c, bottles ? "log.bettacraft.aquarist.topped_up_bottles" : "log.bettacraft.aquarist.topped_up", npc.logName(),
                    String.valueOf(top / BOTTLE_MB), String.valueOf(top));
        }
        filterMulm(level, npc, c);
        if (amount <= 0) {
            level.playSound(null, c.getBlockPos(), bottles ? SoundEvents.BOTTLE_EMPTY : SoundEvents.BUCKET_EMPTY, SoundSource.NEUTRAL, 0.7F, 1.0F);
            if (npc.waterMb() > 0) npc.pourBackWater(level);
            return;
        }
        vacuum(level, npc, c);
        if (t.lastWaterChange() != level.getGameTime()) t.setLastWaterChange(level.getGameTime()); // water with values: still a change
        t.setAquaristDone(AquaristTask.WATER.id(), level.getGameTime());
        if (bottles) {
            long n = amount / BOTTLE_MB;
            TankCare.log(level, c, n == 1 ? "log.bettacraft.aquarist.water_bottle" : "log.bettacraft.aquarist.water_bottles", npc.logName(),
                    String.valueOf(n), String.valueOf(amount));
        } else {
            TankCare.log(level, c, "log.bettacraft.aquarist.water", npc.logName(), String.valueOf(Math.round(amount * 100.0 / Math.max(1, t.capacityMb()))),
                    String.valueOf(amount));
        }
        level.playSound(null, c.getBlockPos(), bottles ? SoundEvents.BOTTLE_EMPTY : SoundEvents.BUCKET_EMPTY, SoundSource.NEUTRAL, 0.7F, 1.0F);
        if (npc.waterMb() > 0) npc.pourBackWater(level);
    }

    /**
     * M84.2 (F13 a): a tank with internal, corner, sponge or external filters and no filter of its own media (multi-block filter,
     * sump): at most every three days he washes them out: one mulm, two when many animals live in it; into his chest.
     */
    static void filterMulm(ServerLevel level, AquaristEntity npc, TankBlockEntity c) {
        if (!Features.enabled(Feature.AQUARIST_FILTER_MULM)) return;
        TankData t = c.getTank();
        long now = level.getGameTime(), last = t.aquaristDone("filter_mulm");
        if (last != Long.MIN_VALUE && now - last < MULM_EVERY && now >= last) return;
        boolean simple = org.overengineer.bettacraft.tank.TankWater.internalFilters(level, t) > 0 || org.overengineer.bettacraft.tank.TankWater.cornerFilters(level, t) > 0
                || !org.overengineer.bettacraft.tank.TankEquipment.filters(level, c).isEmpty();
        boolean media = org.overengineer.bettacraft.filter.MultiblockFilter.serving(level, c)[0] > 0
                || !org.overengineer.bettacraft.equipment.Sump.hosts(level, c).isEmpty();
        if (!simple || media) return;
        int n = TankInhabitants.liveInhabitants(level, t).size() + org.overengineer.bettacraft.critters.TankCritters.alive(t) >= MULM_CROWDED ? 2 : 1;
        t.setAquaristDone("filter_mulm", now);
        ItemStack mulm = new ItemStack(org.overengineer.bettacraft.registry.ModItems.MULM.get(), n);
        org.overengineer.bettacraft.food.FoodBottles.store(level, c.getTank().max(), mulm, chests(level, npc));
        TankCare.log(level, c, "log.bettacraft.aquarist.filter_mulm", npc.logName(), String.valueOf(n));
    }

    /** M84.2 (F9 f): his gravel vacuum at a water change now and then brings up tubifex (into his chest). */
    static void vacuum(ServerLevel level, AquaristEntity npc, TankBlockEntity c) {
        if (!Features.enabled(Feature.WILD_STARTERS) || level.getRandom().nextDouble() >= VACUUM_TUBIFEX) return;
        org.overengineer.bettacraft.food.FoodBottles.store(level, c.getTank().max(), new ItemStack(org.overengineer.bettacraft.registry.ModItems.TUBIFEX.get()), chests(level, npc));
        TankCare.log(level, c, "log.bettacraft.aquarist.vacuum_tubifex", npc.logName());
    }

    // ---- young

    static void takeYoung(ServerLevel level, AquaristEntity npc, TankBlockEntity c, @Nullable UUID to) {
        int lvl = npc.taskLevel(AquaristTask.YOUNG);
        TankBlockEntity rearing = tank(level, npc, to != null ? to : npc.rearingTank());
        if (lvl <= 0 || rearing == null) return;
        TankData t = c.getTank();
        int n = 0;
        java.util.Map<String, Integer> taken = new java.util.HashMap<>(); // M85 (F8 c): the young he carries count for the limit
        for (Entity e : young(level, c, 64)) {
            if (n >= YOUNG_PER_TRIP[lvl - 1]) break;
            String group = org.overengineer.bettacraft.tank.PopulationLimit.key(e);
            if (org.overengineer.bettacraft.tank.PopulationLimit.room(level, rearing.getTank(), group) - taken.getOrDefault(group, 0) <= 0) continue;
            AquaristEntity.RearingTank r = null;
            for (AquaristEntity.RearingTank x : npc.rearingTanks()) if (x.tank().equals(rearing.getTank().id())) r = x;
            if ((r != null && !r.takes(speciesKey(e))) || !rearingTakes(level, rearing, e) || t.waterMb() < TankInhabitants.BAG_MB) continue;
            ItemStack bag = FishBagItem.fillWith(e);
            if (TankInhabitants.containedType(bag) != e.getType()) continue;
            if (bagsNeeded()) { // M84 (F3): one empty bag or bucket of his for each animal
                ItemStack used = takeContainer(npc);
                if (used.isEmpty()) {
                    npc.complain(level, "no_bags", c);
                    break;
                }
                npc.usedContainers().add(used);
            }
            TankInhabitants.release(e);
            TankCare.log(level, c, "log.bettacraft.aquarist.young_out", npc.logName(), TankCare.nameArg(e));
            t.inhabitants().remove(e.getUUID());
            e.discard();
            TankInteractions.changeWater(level, c, -TankInhabitants.BAG_MB);
            npc.carry(bag, t.id());
            taken.merge(group, 1, Integer::sum);
            n++;
        }
        if (n > 0) {
            npc.setCarriedTo(rearing.getTank().id());
            TankInhabitants.reconcile(level, c);
            level.playSound(null, c.getBlockPos(), SoundEvents.BUCKET_FILL_FISH, SoundSource.NEUTRAL, 0.8F, 1.1F);
        }
    }

    /** Puts the carried young into {@code c}; returns how many he still carries (refused). */
    static int releaseYoung(ServerLevel level, AquaristEntity npc, TankBlockEntity c, boolean back) {
        List<ItemStack> left = new ArrayList<>();
        int in = 0;
        for (ItemStack bag : npc.carriedAnimals()) {
            EntityType<?> type = TankInhabitants.containedType(bag);
            net.minecraft.network.chat.Component err = type == null ? net.minecraft.network.chat.Component.literal("?")
                    : TankInhabitants.insert(level, c, bag, type, null, TankInhabitants.BAG_MB);
            if (err == null) in++;
            else left.add(bag);
        }
        npc.setCarried(left);
        // M84 (F3): an empty bag (or bucket) back into his bag for every animal let out
        for (int k = 0; k < in && !npc.usedContainers().isEmpty(); k++) npc.putInBag(level, npc.usedContainers().removeLast());
        if (in > 0) {
            if (!back) c.getTank().setAquaristDone(AquaristTask.YOUNG.id(), level.getGameTime());
            TankCare.log(level, c, back ? "log.bettacraft.aquarist.young_back" : "log.bettacraft.aquarist.young_in", npc.logName(), String.valueOf(in));
            level.playSound(null, c.getBlockPos(), SoundEvents.BUCKET_EMPTY_FISH, SoundSource.NEUTRAL, 0.8F, 1.0F);
        }
        return left.size();
    }

    // ---- M84 (F3): the bags for the young

    static boolean bagsNeeded() {
        return Features.enabled(Feature.AQUARIST_BAGS);
    }

    /** An empty fish bag, an empty bucket or a water bucket: what he carries a young animal in. */
    public static boolean isContainer(ItemStack s) {
        return (s.getItem() instanceof FishBagItem && !FishBagItem.isFilled(s)) || s.is(net.minecraft.world.item.Items.BUCKET)
                || s.is(net.minecraft.world.item.Items.WATER_BUCKET);
    }

    static int containers(List<IItemHandler> hs) {
        return AquaristFood.count(hs, AquaristWork::isContainer);
    }

    /** At the chest: empty bags (or buckets) for one trip into his bag. */
    static void fetchBags(ServerLevel level, AquaristEntity npc) {
        int want = YOUNG_PER_TRIP[Math.max(1, npc.taskLevel(AquaristTask.YOUNG)) - 1] - containers(List.of(npc.bag()));
        for (boolean bags : new boolean[]{true, false}) { // fish bags first, then buckets
            for (IItemHandler h : chests(level, npc)) {
                for (int i = 0; i < h.getSlots() && want > 0; i++) {
                    ItemStack s = h.getStackInSlot(i);
                    if (!isContainer(s) || (s.getItem() instanceof FishBagItem) != bags) continue;
                    ItemStack got = h.extractItem(i, want, false);
                    ItemStack rest = ItemHandlerHelper.insertItemStacked(npc.bag(), got, false);
                    if (!rest.isEmpty()) ItemHandlerHelper.insertItemStacked(h, rest, false);
                    want -= got.getCount() - rest.getCount();
                }
            }
        }
        npc.swingWork(level, npc.workplace());
    }

    /** One empty container out of his bag (fish bags first); EMPTY when he has none. */
    static ItemStack takeContainer(AquaristEntity npc) {
        for (boolean bags : new boolean[]{true, false}) {
            for (int i = 0; i < npc.bag().getSlots(); i++) {
                ItemStack s = npc.bag().getStackInSlot(i);
                if (isContainer(s) && (s.getItem() instanceof FishBagItem) == bags) return npc.bag().extractItem(i, 1, false);
            }
        }
        return ItemStack.EMPTY;
    }

    // ---- warnings

    /**
     * M69.5: whether the aquarist (the team: every tank has exactly one) solves this warning himself, so it is no news for the
     * player: hunger while his feeding task is on for the tank, no feeder does it instead and there is food in his bag or chest;
     * bad water while his water change task is on and there is water at his workplace. Never when he said that he does not get
     * to the tank. Every other warning (sick animals, too little water, temperature, crowding, breeding) needs the player.
     */
    public static boolean teamSolves(ServerLevel level, AquaristEntity npc, TankBlockEntity c, String warning) {
        TankData t = c.getTank();
        if (npc.cannotReach(level, t.id()) || !AquaristRules.mayWork(t, npc.employer())) return false;
        return switch (warning) {
            case "hungry" -> npc.taskLevel(AquaristTask.FEED) > 0 && npc.mayDo(t.id(), AquaristTask.FEED) && !TankCare.feederFeeds(level, c)
                    && (npc.hasFood() || chestsHaveFood(level, npc));
            case "water_quality" -> npc.taskLevel(AquaristTask.WATER) > 0 && npc.mayDo(t.id(), AquaristTask.WATER) && t.waterMb() > 0
                    && (npc.waterMb() > 0 || sourceWater(level, npc, t, 1, false) > 0 || nearWater(level, npc, t) != null);
            default -> false;
        };
    }

    /**
     * M80.3 (F12): looks at the warnings of the aquarists still open at this tank (their waypoint) and closes the ones that are gone:
     * after every feeding (by hand, a feeder, an aquarist: {@link TankCare#feed}) and in the care cycle of the tank. Opening stays
     * with the aquarist (he has to see it). Nothing to do (one map lookup) while no warning is open.
     */
    public static void recheckWarnings(ServerLevel level, TankBlockEntity c) {
        UUID id = c.getTank().id();
        List<String> keys = org.overengineer.bettacraft.monitor.MonitorAlarms.openKeys(id, "aquarist:");
        if (keys.isEmpty()) return;
        Set<String> now = warnings(level, c, 3); // every warning of the highest level: a lower level sees fewer, never others
        for (String key : keys) {
            int a = key.indexOf(':'), b = key.indexOf(':', a + 1);
            if (b < 0) continue;
            String w = key.substring(b + 1);
            if (now.contains(w)) continue;
            org.overengineer.bettacraft.monitor.MonitorAlarms.external(level, id, key, c.getBlockPos(), c.getTank().name(), "aquarist:warning." + w, false, null);
            try {
                if (level.getEntity(UUID.fromString(key.substring(a + 1, b))) instanceof AquaristEntity npc) npc.forgetWarning(id, w);
            } catch (IllegalArgumentException ignored) {
                // not an aquarist id
            }
            if (org.overengineer.bettacraft.debug.LogArea.AQUARIST.debug) org.overengineer.bettacraft.debug.LogArea.AQUARIST.debug(
                    "warning {} of tank {} is gone: its waypoint closed ({})", w, id, key);
        }
    }

    /** The warnings of a tank at this level (keys below {@code aquarist.bettacraft.warning.}). */
    public static Set<String> warnings(ServerLevel level, TankBlockEntity c, int lvl) {
        Set<String> out = new LinkedHashSet<>();
        TankData t = c.getTank();
        List<Entity> live = TankInhabitants.liveInhabitants(level, t);
        boolean sick = false, hungry = false, temp = false, water = false, crowded = false;
        var p = org.overengineer.bettacraft.entity.betta.BettaCare.params();
        for (Entity e : live) {
            org.overengineer.bettacraft.entity.betta.BettaHealth h = e instanceof BettaEntity b ? b.health()
                    : e instanceof org.overengineer.bettacraft.entity.tankmate.TankmateEntity m ? m.health() : null;
            if (h == null) continue;
            sick |= h.isSick();
            hungry |= h.isHungry(p) && h.foodStress() > 0.5;
            temp |= h.tempStress() > 0.25;
            water |= h.waterStress() > 0.25 || h.saltShock() > 0.1;
            crowded |= h.crowdStress() > 0.25;
        }
        if (sick) out.add("sick");
        if (!live.isEmpty() && t.capacityMb() > 0 && t.waterMb() < 0.5 * t.capacityMb() && !t.terrariumMode().hasLand()) out.add("water_low");
        if (lvl >= 2) {
            if (temp) out.add("temperature");
            if (water || !live.isEmpty() && t.waterQuality() < 0.4F) out.add("water_quality");
            if (hungry) out.add("hungry");
            if (crowded) out.add("crowded");
        }
        if (lvl >= 3) for (String w : org.overengineer.bettacraft.tank.TankBreeding.warnings(level, c)) out.add("breeding." + w);
        return out;
    }

    // ------------------------------------------------------------------ the workplace

    /** The item handlers of the blocks around the workplace (chests, barrels, other mods' storage). */
    public static List<IItemHandler> chests(ServerLevel level, @Nullable BlockPos wp) {
        List<IItemHandler> out = new ArrayList<>();
        if (wp == null) return out;
        for (BlockPos p : BlockPos.betweenClosed(wp.offset(-1, -1, -1), wp.offset(1, 1, 1))) {
            if (p.equals(wp) || !level.isLoaded(p)) continue;
            BlockEntity be = level.getBlockEntity(p);
            if (be == null || be instanceof TankBlockEntity) continue;
            IItemHandler h = org.overengineer.bettacraft.platform.Platform.get().itemHandler(level, p.immutable(), null);
            if (h != null) out.add(h);
        }
        return out;
    }

    /** M66: his chest: the assigned one when there is one (and it is still a container), else the blocks around the workplace. */
    public static List<IItemHandler> chests(ServerLevel level, AquaristEntity npc) {
        BlockPos c = npc.chest();
        if (c != null && level.isLoaded(c)) {
            IItemHandler h = org.overengineer.bettacraft.platform.Platform.get().itemHandler(level, c, null);
            if (h != null) return new ArrayList<>(List.of(h));
        }
        return chests(level, npc.workplace());
    }

    /**
     * M84.2 (F8 g): where he takes the ingredients of his food making from: his chests, then his plant chest (the plant trimmings),
     * the kind he has most of first.
     */
    public static List<IItemHandler> ingredientChests(ServerLevel level, AquaristEntity npc) {
        List<IItemHandler> out = chests(level, npc);
        IItemHandler plants = Features.enabled(Feature.AQUARIST_PLANT_FOOD) ? plantChest(level, npc) : null;
        if (plants != null && !out.contains(plants)) out.add(sortedByCount(plants));
        return out;
    }

    /** A view of a container whose slots come in the order of how much of their kind it holds (most first); extracting goes through. */
    static IItemHandler sortedByCount(IItemHandler h) {
        java.util.Map<net.minecraft.world.item.Item, Integer> total = new java.util.HashMap<>();
        for (int i = 0; i < h.getSlots(); i++) {
            ItemStack s = h.getStackInSlot(i);
            if (!s.isEmpty()) total.merge(s.getItem(), s.getCount(), Integer::sum);
        }
        Integer[] order = new Integer[h.getSlots()];
        for (int i = 0; i < order.length; i++) order[i] = i;
        java.util.Arrays.sort(order, java.util.Comparator.comparingInt(i -> -total.getOrDefault(h.getStackInSlot(i).getItem(), 0)));
        return new IItemHandler() {
            @Override
            public int getSlots() {
                return order.length;
            }

            @Override
            public ItemStack getStackInSlot(int slot) {
                return h.getStackInSlot(order[slot]);
            }

            @Override
            public ItemStack insertItem(int slot, ItemStack stack, boolean simulate) {
                return h.insertItem(order[slot], stack, simulate);
            }

            @Override
            public ItemStack extractItem(int slot, int amount, boolean simulate) {
                return h.extractItem(order[slot], amount, simulate);
            }

            @Override
            public int getSlotLimit(int slot) {
                return h.getSlotLimit(order[slot]);
            }

            @Override
            public boolean isItemValid(int slot, ItemStack stack) {
                return h.isItemValid(order[slot], stack);
            }
        };
    }

    /** M84.1 (F4): his plant chest (null: none assigned, not a container any more, or its feature off). */
    @Nullable
    public static IItemHandler plantChest(ServerLevel level, AquaristEntity npc) {
        BlockPos c = npc.plantChest();
        if (c == null || !level.isLoaded(c) || !Features.enabled(org.overengineer.bettacraft.config.Feature.AQUARIST_PLANT_CHEST)) return null;
        return org.overengineer.bettacraft.platform.Platform.get().itemHandler(level, c, null);
    }

    /** M84.1 (F4): an aquarium plant, a cutting or a floating plant (what his task Plants brings). */
    public static boolean isCutting(ItemStack s) {
        if (s.isEmpty()) return false;
        if (s.is(net.minecraft.world.item.Items.LILY_PAD)) return true;
        for (var h : org.overengineer.bettacraft.registry.ModItems.AQUATIC_PLANTS.values()) if (s.is(h.get())) return true;
        for (var h : org.overengineer.bettacraft.registry.ModItems.FLOATING_PLANTS.values()) if (s.is(h.get())) return true;
        return false;
    }

    /** Whether his chests hold food for the tanks. */
    public static boolean chestsHaveFood(ServerLevel level, AquaristEntity npc) {
        for (IItemHandler h : chests(level, npc)) for (int i = 0; i < h.getSlots(); i++) if (isTankFood(h.getStackInSlot(i))) return true;
        return false;
    }

    /** The box around a tank he works from (one block out). */
    public static AABB reach(TankData t) {
        return TankInhabitants.tankBox(t).inflate(2.2, 1.5, 2.2);
    }
}
