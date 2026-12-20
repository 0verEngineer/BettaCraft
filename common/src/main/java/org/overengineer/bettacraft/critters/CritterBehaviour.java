package org.overengineer.bettacraft.critters;

import java.util.Iterator;
import java.util.List;
import java.util.random.RandomGenerator;
import net.minecraft.server.level.ServerLevel;
import org.overengineer.bettacraft.config.Feature;
import org.overengineer.bettacraft.config.Features;
import org.overengineer.bettacraft.tank.TankBlockEntity;
import org.overengineer.bettacraft.tank.TankCare;
import org.overengineer.bettacraft.tank.TankData;

/**
 * M81: the behaviour of the small animals ({@code features.visuals.animalBehaviour}), within the M80 budget of the small-animal
 * sync (20 bytes an animal; only the last free flag bit, {@link CritterSync#F_THREAT}, is new):
 * <ul>
 *     <li><b>snails pull in</b> ({@link CritterSync#F_RETRACT}: shell only, no foot, no feelers) and stop while the water is bad
 *     for them (near their limit), salty, too warm or chemically far off; <b>racer nerites climb out</b> of bad water up the
 *     glass above the water line (a real warning sign) when the tank has room above the water. A line in the tank log says so;</li>
 *     <li><b>shrimp moult</b> like the crayfish ({@link #SHRIMP_MOLT_DAYS}, the young twice as often) and leave their pale
 *     skin ({@link CritterObject.Kind#MOLT}); at most {@link #MAX_SHRIMP_MOLTS} lie in a tank, each for half a day (a quarter
 *     when other shrimp are there to eat it);</li>
 *     <li><b>shrimp gather at the food</b>: after a feeding they walk to where it sank ({@link TankData#critterFoodSpot});</li>
 *     <li><b>crayfish threaten</b> each other: two crayfish that meet raise their claws at each other for a few seconds.</li>
 * </ul>
 */
public final class CritterBehaviour {
    /** Days between two moults of a grown shrimp (the young: half of it), plus up to a day at random. */
    public static final double SHRIMP_MOLT_DAYS = 5.0;
    /** Shed shrimp skins that lie in one tank at most (the next moult leaves none). */
    public static final int MAX_SHRIMP_MOLTS = 6;
    /** Days a shrimp skin lies there (alone, and with other shrimp that eat it). */
    public static final double SHRIMP_MOLT_LIFE = 0.5, SHRIMP_MOLT_EATEN = 0.25;
    /** Ticks the shrimp keep walking to the food after a feeding. */
    public static final long FOOD_TICKS = 600;
    /** Distance (blocks) at which two crayfish threaten each other. */
    public static final double THREAT_RANGE = 0.4;

    private CritterBehaviour() {}

    public static boolean on() {
        return Features.enabled(Feature.ANIMAL_BEHAVIOUR);
    }

    /** One care step, after the life step (server). */
    static void step(ServerLevel level, TankBlockEntity c, CritterLife.Env env, double days, RandomGenerator rnd) {
        TankData t = c.getTank();
        long now = level.getGameTime();
        if (!on()) {
            for (Critter k : t.critters()) k.climbOut = false;
            return;
        }
        snails(level, c, env, now);
        molts(level, c, days, rnd);
        threats(t.critters(), now);
    }

    // ------------------------------------------------------------------ snails

    /** Whether the water is bad for a snail: near its limit, salty, too warm or chemically far off. */
    static boolean badFor(Critter k, CritterLife.Env env) {
        CritterSpecies s = k.species;
        if (env.qualityEnabled() && env.quality() < s.badWater() + 0.1F) return true;
        if (env.temp() > s.maxTemp()) return true;
        if (org.overengineer.bettacraft.tank.Salinity.shockPerDay(org.overengineer.bettacraft.reef.SaltTolerance.critter(s), env.salinity(), env.saltSpeed()) > 0)
            return true;
        return env.chemDistance(s) >= org.overengineer.bettacraft.chem.ChemTolerance.BAD_FROM;
    }

    private static void snails(ServerLevel level, TankBlockEntity c, CritterLife.Env env, long now) {
        TankData t = c.getTank();
        int pulled = 0, out = 0;
        for (Critter k : t.critters()) {
            if (!k.alive() || !k.species.isSnail() || k.species == CritterSpecies.HERMIT_CRAB) {
                k.climbOut = false;
                continue;
            }
            boolean bad = badFor(k, env);
            // racer nerites climb up the glass and out of the water (with room above it); the others pull in where they are
            k.climbOut = bad && k.species.nerite() && env.air();
            if (bad && !k.climbOut) {
                k.retractUntil = Math.max(k.retractUntil, now + 40);
                k.idle = Math.max(k.idle, 2);
                pulled++;
            }
            if (k.climbOut) out++;
        }
        if (out > 0 && c.logDue("behaviour_nerites_out", now, 12000)) TankCare.log(level, c, "log.bettacraft.behaviour.nerites_out");
        else if (pulled > 0 && c.logDue("behaviour_snails_in", now, 12000)) TankCare.log(level, c, "log.bettacraft.behaviour.snails_retract");
    }

    // ------------------------------------------------------------------ shrimp moults

    private static void molts(ServerLevel level, TankBlockEntity c, double days, RandomGenerator rnd) {
        TankData t = c.getTank();
        List<CritterObject> objects = t.critterObjects();
        boolean shrimp = false;
        for (Critter k : t.critters()) if (k.alive() && k.species.isShrimp()) shrimp = true;
        int skins = 0;
        for (Iterator<CritterObject> it = objects.iterator(); it.hasNext(); ) {
            CritterObject o = it.next();
            if (o.kind != CritterObject.Kind.MOLT || !o.species.isShrimp()) continue;
            if (o.age >= (shrimp ? SHRIMP_MOLT_EATEN : SHRIMP_MOLT_LIFE)) it.remove();
            else skins++;
        }
        boolean moulted = false;
        for (Critter k : t.critters()) {
            if (!k.alive() || !k.species.isShrimp() || k.face == Critter.SWIM) continue;
            k.sinceMolt += days;
            double interval = SHRIMP_MOLT_DAYS * (k.adult() ? 1.0 : 0.5);
            if (k.sinceMolt <= interval || rnd.nextDouble() >= days) continue;
            k.sinceMolt = 0;
            moulted = true;
            if (skins >= MAX_SHRIMP_MOLTS) continue;
            CritterObject o = CritterLife.molt(k, t.nextCritterId());
            if (k.onGlass()) { // the skin falls off the glass onto the floor below
                o.face = Critter.FLOOR;
            }
            objects.add(o);
            skins++;
        }
        if (moulted && c.logDue("behaviour_shrimp_molt", level.getGameTime(), 24000)) TankCare.log(level, c, "log.bettacraft.behaviour.shrimp_molt");
    }

    // ------------------------------------------------------------------ crayfish threaten

    private static void threats(List<Critter> list, long now) {
        for (int i = 0; i < list.size(); i++) {
            Critter a = list.get(i);
            if (!a.alive() || !a.species.isCrayfish() || a.buried || now < a.threatUntil) continue;
            for (int j = i + 1; j < list.size(); j++) {
                Critter b = list.get(j);
                if (!b.alive() || !b.species.isCrayfish() || b.face != a.face || now < b.threatUntil) continue;
                double dx = b.x - a.x, dz = b.z - a.z, dy = b.y - a.y;
                if (dx * dx + dz * dz + dy * dy > THREAT_RANGE * THREAT_RANGE) continue;
                a.threatUntil = b.threatUntil = now + 80;
                a.idle = Math.max(a.idle, 3);
                b.idle = Math.max(b.idle, 3);
                if (!a.onGlass()) a.yaw = CritterMovement.yawOf(dx, dz);
                if (!b.onGlass()) b.yaw = CritterMovement.yawOf(-dx, -dz);
                break;
            }
        }
    }

    /** M81 GameTests: one look for crayfish that meet (they threaten each other). */
    public static void stepForTest(ServerLevel level, TankBlockEntity c, double days) {
        threats(c.getTank().critters(), level.getGameTime());
    }

    /** M81: a feeding: the shrimp gather where the food sank ({@code x}, {@code z}) for {@link #FOOD_TICKS}. */
    public static void foodAt(TankData t, double x, double z, long now) {
        if (on()) t.setCritterFoodSpot(x, z, now + FOOD_TICKS);
    }
}
