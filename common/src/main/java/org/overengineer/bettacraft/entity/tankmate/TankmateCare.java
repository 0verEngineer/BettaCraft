package org.overengineer.bettacraft.entity.tankmate;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import org.overengineer.bettacraft.config.ServerConfig;
import org.overengineer.bettacraft.entity.betta.BettaCare;
import org.overengineer.bettacraft.entity.betta.BettaEntity;
import org.overengineer.bettacraft.entity.betta.BettaHealth;
import org.overengineer.bettacraft.entity.betta.LifeStage;
import org.overengineer.bettacraft.tank.CareHost;
import org.overengineer.bettacraft.tank.TankBlockEntity;
import org.overengineer.bettacraft.tank.TankCare;
import org.overengineer.bettacraft.tank.TankData;
import org.overengineer.bettacraft.tank.TankInhabitants;
import org.overengineer.bettacraft.tank.TankWater;
import org.overengineer.bettacraft.tank.TankWaterVolume;
import org.overengineer.bettacraft.tankmates.TankmateSpecies;

/**
 * M19: the needs of a tankmate in a Bettacraft tank, every second from the game time like {@link BettaCare}: the health
 * timers (the bettas' rules: hunger, temperature outside the species' range, water below its quality, and stress -
 * overcrowding, a shoal that is too small, being chased), growth through the stages (fed, tolerable temperature, not
 * sick), the breeding timers and healing. Grazers (otocinclus, bristlenose) also live on the algae on the glass.
 */
public final class TankmateCare {
    private static final int INTERVAL = 20;
    /** Stress bits (menu). */
    public static final int STRESS_SHOAL = 1, STRESS_CHASED = 2, STRESS_TEMP = 4, STRESS_WATER = 8, STRESS_CROWDED = 16;
    /** M21.8 seahorses: the water moves too much, no hitching post. */
    public static final int STRESS_FLOW = 32, STRESS_NO_POSTS = 64;
    /** M23: too little oxygen in the water. */
    public static final int STRESS_OXYGEN = 128;
    /** M24: much nitrate (they breed less; only from the lethal level it is bad water). */
    public static final int STRESS_NITRATE = 256;
    /** M25: pH or TDS out of the species' range ({@link org.overengineer.bettacraft.chem.ChemTolerance}). */
    public static final int STRESS_CHEMISTRY = 512;
    /** M29 part b: a puffer's teeth have overgrown (no snails or hard food for too long): it refuses soft food. */
    public static final int STRESS_TEETH = 1024;
    /** M29 part b: fin nippers (puffers, tiger barbs) go for its long fins. */
    public static final int STRESS_NIPPED = 2048;
    /** Algae on the glass (mean share) from which grazers find enough to eat. */
    public static final double GRAZING_FROM = 0.04;

    private TankmateCare() {}

    static void serverTick(ServerLevel level, TankmateEntity fish) {
        if (fish.simStarted && (fish.tickCount + fish.getId()) % INTERVAL != 0) return;
        long now = level.getGameTime();
        TankBlockEntity controller = TankInhabitants.resolveController(level, fish);
        if (controller == null) {
            // M71: in the water of a working pond its needs run with the pond as their host
            CareHost pond = org.overengineer.bettacraft.pond.PondCare.hostOf(level, fish);
            if (pond != null) {
                fish.tankWater = null;
                double days = Math.min(5.0, org.overengineer.bettacraft.pond.PondCare.elapsedDays(fish.simStarted, fish.lastSimTime, now));
                fish.simStarted = true;
                fish.lastSimTime = now;
                if (days > 0) advance(level, pond, fish, days);
                return;
            }
            fish.tankWater = null;
            fish.lastSimTime = now;
            fish.simStarted = true;
            fish.careFlags = fish.health.isSick() ? TankmateEntity.FLAG_SICK : 0;
            return;
        }
        TankData tank = controller.getTank();
        fish.tankWater = new TankWaterVolume(tank);
        if (!fish.simStarted) {
            fish.simStarted = true;
            if (fish.lastSimTime < 0 || !ServerConfig.getOr(ServerConfig.SIMULATE_UNLOADED_TIME, false)) {
                fish.lastSimTime = now;
                return;
            }
        }
        if (fish.lastSimTime < 0) fish.lastSimTime = now;
        double days = Math.min(5.0, (now - fish.lastSimTime) / TankmateEntity.TICKS_PER_DAY);
        fish.lastSimTime = now;
        if (days > 0) advance(level, controller, fish, days);
    }

    /** The health parameters of a species: the bettas', seahorses and (M48 part b) the anthias hungry again sooner. */
    public static BettaHealth.Params params(TankmateSpecies s) {
        BettaHealth.Params p = BettaCare.params();
        if (s.seahorse()) p = org.overengineer.bettacraft.tankmates.Seahorses.params(p); // M21.8: they need food more often
        if (s.feedingsPerDay() > 1.0) { // M48 part b: the anthias are hungry again after a third of a day
            p = new BettaHealth.Params(p.daysUntilSick(), p.daysSickUntilDeath(), p.bothBadMultiplier(), p.recoveryPerDay(),
                    p.hungryAfterDays() / s.feedingsPerDay(), p.diet(), p.care());
        }
        return p;
    }

    /** Advances the needs of a tankmate by {@code days} (also used by GameTests). */
    public static void advance(ServerLevel level, TankBlockEntity controller, TankmateEntity fish, double days) {
        // M33 part b: the species' feature off (tankmates, its group, reef fish ...): its care rests, nothing dies
        if (!org.overengineer.bettacraft.config.Features.enabled(fish.species().feature())) return;
        TankData tank = controller.getTank();
        TankmateSpecies s = fish.species();
        BettaHealth.Params p = params(s);
        boolean tempOk = s.tolerates(tank.waterTemp());
        double salt = org.overengineer.bettacraft.reef.SaltTolerance.shock(s.salinity(), tank); // M20
        boolean waterBad = TankWater.qualityEnabled() && tank.waterQuality() < s.minQuality() || salt >= org.overengineer.bettacraft.tank.Salinity.STRESS_FROM;
        // M25: pH and TDS: a little out of the range only stresses, far out the water is bad for the species
        var chem = org.overengineer.bettacraft.chem.TankChemistry.fit(tank, org.overengineer.bettacraft.chem.ChemTolerance.tankmate(s));
        int stress = fish.stress & (STRESS_SHOAL | STRESS_CHASED | STRESS_NIPPED);
        // M29 part b: without snails or hard food the teeth of a puffer overgrow
        if (s.puffer() && fish.stage != LifeStage.FRY) fish.teethDays += days;
        if (org.overengineer.bettacraft.tankmates.Puffers.overgrown(fish)) stress |= STRESS_TEETH;
        boolean crowded = controller.isCrowded() && fish.isAdult();
        if (crowded) stress |= STRESS_CROWDED;
        if (!tempOk) stress |= STRESS_TEMP;
        if (waterBad) stress |= STRESS_WATER;
        if (chem != org.overengineer.bettacraft.chem.ChemTolerance.Fit.OK) stress |= STRESS_CHEMISTRY;
        // M23: low oxygen (the dwarf gourami breathes air like the bettas)
        boolean lowO2 = org.overengineer.bettacraft.tank.TankAeration.lowFor(tank, org.overengineer.bettacraft.tank.TankAeration.labyrinth(fish));
        if (lowO2) stress |= STRESS_OXYGEN;
        if (org.overengineer.bettacraft.tank.TankNitrate.high(tank)) stress |= STRESS_NITRATE;
        if (s.seahorse()) {
            // M21.8: strong flow, nothing to hold on to
            if (org.overengineer.bettacraft.tankmates.Seahorses.flowTooStrong(org.overengineer.bettacraft.tankmates.Seahorses.flowAt(level, controller, fish.getX(), fish.getZ()))) stress |= STRESS_FLOW;
            if (ServerConfig.getOr(ServerConfig.SEAHORSE_NEED_POSTS, true) && !org.overengineer.bettacraft.tankmates.Seahorses.hasPosts(level, tank)) stress |= STRESS_NO_POSTS;
        }
        fish.stress = stress;
        boolean social = ServerConfig.getOr(ServerConfig.TANKMATES_SHOAL_STRESS, true) && (stress & STRESS_SHOAL) != 0;
        BettaHealth.Conditions c = new BettaHealth.Conditions(!tempOk, crowded || social || (stress & (STRESS_CHASED | STRESS_FLOW | STRESS_NO_POSTS | STRESS_TEETH | STRESS_NIPPED)) != 0, waterBad || lowO2 || chem == org.overengineer.bettacraft.chem.ChemTolerance.Fit.BAD, salt);
        // grazers find their food on the glass
        if (s.grazer() && fish.health.daysSinceFed() > 0.3 && org.overengineer.bettacraft.tank.algae.TankAlgae.mean(tank) >= GRAZING_FROM) {
            fish.health.feed();
        }
        run(level, CareHost.of(controller), fish, days, c, p, tempOk, stress);
    }

    /**
     * M71: advances the needs of a tankmate living in a pond (a {@link CareHost} without a tank's chemistry, algae film or
     * current) by {@code days}: the species' temperature range (tropical fish need a heater in a cold pond), its salinity
     * (salt shock of fresh water fish in a salt pond), the water, crowding, oxygen and nitrate of the pond.
     */
    public static void advance(ServerLevel level, CareHost host, TankmateEntity fish, double days) {
        if (!org.overengineer.bettacraft.config.Features.enabled(fish.species().feature())) return;
        TankmateSpecies s = fish.species();
        BettaHealth.Params p = params(s);
        boolean tempOk = s.tolerates(host.careWaterTemp());
        double salt = s.salinity() == null ? 0 : org.overengineer.bettacraft.tank.Salinity.shockPerDay(s.salinity(), host.careSalinity(),
                org.overengineer.bettacraft.reef.SaltTolerance.speed());
        boolean waterBad = TankWater.qualityEnabled() && host.careQuality() < s.minQuality() || host.careWaterBad()
                || salt >= org.overengineer.bettacraft.tank.Salinity.STRESS_FROM;
        int stress = fish.stress & (STRESS_SHOAL | STRESS_CHASED | STRESS_NIPPED);
        if (s.puffer() && fish.stage != LifeStage.FRY) fish.teethDays += days;
        if (org.overengineer.bettacraft.tankmates.Puffers.overgrown(fish)) stress |= STRESS_TEETH;
        boolean crowded = host.careCrowded() && fish.isAdult();
        if (crowded) stress |= STRESS_CROWDED;
        if (!tempOk) stress |= STRESS_TEMP;
        if (waterBad) stress |= STRESS_WATER;
        boolean lowO2 = host.careLowOxygen(org.overengineer.bettacraft.tank.TankAeration.labyrinth(fish));
        if (lowO2) stress |= STRESS_OXYGEN;
        if (host.careNitrateHigh()) stress |= STRESS_NITRATE;
        fish.stress = stress;
        boolean social = ServerConfig.getOr(ServerConfig.TANKMATES_SHOAL_STRESS, true) && (stress & STRESS_SHOAL) != 0;
        BettaHealth.Conditions c = new BettaHealth.Conditions(!tempOk, crowded || social || (stress & (STRESS_CHASED | STRESS_TEETH | STRESS_NIPPED)) != 0,
                waterBad || lowO2, salt);
        run(level, host, fish, days, c, p, tempOk, stress);
    }

    /** The health timers, growth, breeding timers, healing and the menu flags with the conditions of its home (tank or pond). */
    private static void run(ServerLevel level, CareHost host, TankmateEntity fish, double days, BettaHealth.Conditions c, BettaHealth.Params p,
                            boolean tempOk, int stress) {
        boolean wasSick = fish.health.isSick();
        org.overengineer.bettacraft.entity.betta.OldAge.start(fish.health, fish.stage, fish.stageDays, fish::stageDuration); // M33 part d
        BettaHealth.Event event = fish.health.step(days, c, p);
        switch (event) {
            case GOT_SICK -> host.careLog(level, "log.bettacraft.sick", TankCare.nameArg(fish));
            case RECOVERED -> host.careLog(level, "log.bettacraft.recovered", TankCare.nameArg(fish));
            case DIED -> {
                dieOfIllness(level, host, fish, c, p);
                return;
            }
            default -> {}
        }
        if (org.overengineer.bettacraft.entity.betta.OldAge.due(fish.health)) { // M33 part d
            dieOfOldAge(level, host, fish);
            return;
        }
        fish.breeding.tick(days);
        if (fish.gravidDays >= 0) fish.gravidDays += days;
        boolean fed = !fish.health.isHungry(p);
        if (fish.stage != LifeStage.ADULT && fed && tempOk && !fish.health.isSick()) grow(level, host, fish, days);
        double heal = ServerConfig.getOr(ServerConfig.HEALTH_HEAL_PER_DAY, 2.0);
        if (host.careCleaners()) heal *= 1.5; // M20: a cleaner shrimp picks the wounds clean
        if (fed && !fish.health.isSick() && fish.getHealth() < fish.getMaxHealth() && heal > 0) fish.heal((float) (heal * days));
        int flags = 0;
        if (fish.health.isSick()) flags |= TankmateEntity.FLAG_SICK;
        if (fish.gravidDays >= 0) flags |= TankmateEntity.FLAG_GRAVID;
        if (fish.guarding) flags |= TankmateEntity.FLAG_GUARD;
        if (stress != 0) flags |= TankmateEntity.FLAG_STRESS;
        fish.careFlags = flags;
        if (wasSick != fish.health.isSick()) host.careDirty();
    }

    private static void grow(ServerLevel level, CareHost host, TankmateEntity fish, double days) {
        fish.stageDays += days;
        double need = fish.stageDuration(fish.stage);
        while (fish.stage != LifeStage.ADULT && fish.stageDays >= need) {
            double rest = fish.stageDays - need;
            fish.setStage(fish.stage.next());
            fish.stageDays = rest;
            need = fish.stageDuration(fish.stage);
            if (fish.stage == LifeStage.ADULT) {
                host.careLog(level, "log.bettacraft.grown_up", TankCare.nameArg(fish));
                host.careChanged();
                host.careGrownUp(level, fish);
            }
        }
    }

    private static void dieOfIllness(ServerLevel level, CareHost host, TankmateEntity fish, BettaHealth.Conditions c, BettaHealth.Params p) {
        TankData tank = host.careTank(); // M71: null in a pond (no pH, TDS or CO2 there)
        String key = c.saltBad() ? "salinity" : fish.health.isHungry(p) ? ((fish.stress & STRESS_TEETH) != 0 ? "teeth" : "hunger") : c.tempBad() ? "temperature"
                : c.waterBad() && (fish.stress & STRESS_WATER) == 0 && (fish.stress & STRESS_OXYGEN) != 0 ? "oxygen"
                : c.waterBad() && (fish.stress & STRESS_WATER) == 0 && (fish.stress & STRESS_CHEMISTRY) != 0
                        ? (tank != null && org.overengineer.bettacraft.chem.TankChemistry.co2Bad(tank, org.overengineer.bettacraft.chem.ChemTolerance.tankmate(fish.species())) ? "co2" : "water_chemistry")
                        : c.waterBad() ? "water_quality"
                : (fish.stress & STRESS_TEETH) != 0 ? "teeth" : (fish.stress & STRESS_NIPPED) != 0 ? "fin_nipping"
                : (fish.stress & STRESS_SHOAL) != 0 ? "lonely" : (fish.stress & STRESS_FLOW) != 0 ? "flow"
                : (fish.stress & STRESS_NO_POSTS) != 0 ? "no_posts" : c.crowdBad() ? "overcrowding" : "illness";

        host.careLog(level, "log.bettacraft.died", TankCare.nameArg(fish), "@cause.bettacraft." + key);
        if (org.overengineer.bettacraft.debug.LogArea.CARE.debug) org.overengineer.bettacraft.debug.LogArea.CARE.debug("{} {} died of {}: {}, hungry {}, stress bits {}", fish.species(), fish.getUUID(), key, c,
                fish.health.isHungry(p), Integer.toBinaryString(fish.stress)); // M57
        host.careDied(level, fish, key); // M32 part d: the KubeJS event
        host.careChanged();
        fish.discard();
    }

    /** M33 part d: old age: the tank log and the KubeJS event with the cause {@code old_age} (no chat message, like illness). */
    private static void dieOfOldAge(ServerLevel level, CareHost host, TankmateEntity fish) {
        String key = org.overengineer.bettacraft.entity.betta.OldAge.CAUSE;
        host.careLog(level, "log.bettacraft.died", TankCare.nameArg(fish), "@cause.bettacraft." + key);
        host.careDied(level, fish, key);
        host.careChanged();
        fish.discard();
    }

    /** Death by damage (a betta, a rival, a predator): the tank log. */
    static void onDeath(ServerLevel level, TankmateEntity fish, DamageSource source) {
        TankBlockEntity controller = TankInhabitants.resolveController(level, fish);
        if (controller == null) {
            org.overengineer.bettacraft.pond.PondCare.onDeath(level, fish, source); // M71: a pond animal: the pond log
            return;
        }
        Entity attacker = source.getEntity();
        if (attacker != null) {
            TankCare.log(level, controller, attacker instanceof BettaEntity ? "log.bettacraft.killed_by_betta" : "log.bettacraft.killed_predator",
                    TankCare.nameArg(fish), TankCare.nameArg(attacker));
        } else {
            TankCare.log(level, controller, "log.bettacraft.died", TankCare.nameArg(fish), "@cause.bettacraft.injuries");
        }
        controller.getTank().inhabitants().remove(fish.getUUID());
        controller.markTankChanged();
    }
}
