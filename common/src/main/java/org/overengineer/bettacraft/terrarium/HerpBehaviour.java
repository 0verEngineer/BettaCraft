package org.overengineer.bettacraft.terrarium;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import javax.annotation.Nullable;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import org.overengineer.bettacraft.config.Feature;
import org.overengineer.bettacraft.config.Features;
import org.overengineer.bettacraft.tank.TankData;

/**
 * M81: the behaviour of the amphibians and reptiles of the mod ({@code features.visuals.animalBehaviour}), on top of their
 * {@link Habits}:
 * <ul>
 *     <li><b>turtles pull in</b> head and legs ({@link Habits.Action#WITHDRAW}, 3-8 s, then the head comes out again carefully)
 *     when they are hurt, when a player walks or runs up to them (not sneaking, within {@link #NEAR} blocks; checked once a
 *     second per animal) and after they were carried in a bucket or a box; the <b>tortoise sleeps</b> pulled in at night;</li>
 *     <li><b>water turtles dive</b>: a slider, a Reeves' or a musk turtle on the land of its tank slips into the water at once
 *     instead ({@link LandWalker#flee});</li>
 *     <li><b>geckos shed</b> their skin: every {@link #SHED_DAYS} days (a young one every {@link #SHED_DAYS_YOUNG}) half a day
 *     pale and patchy ({@link HerpEntity#isShedding}, a layer of the renderer), hiding more, then they eat the skin; a crested
 *     gecko in air that is too dry sheds badly (a warning in the tank log, it takes longer);</li>
 *     <li><b>geckos lick their eyes</b> ({@link Habits.Action#LICK}, one of their idle actions);</li>
 *     <li><b>mudskippers display</b> to each other ({@link Habits.Action#DISPLAY}): two males close together raise the dorsal
 *     fin and hop at each other;</li>
 *     <li><b>frogs call when it rains</b>: while a mister of the tank sprays or rain falls into the open tank (or onto a wild
 *     frog) they call much more often; with {@code features.terrariums.rainCourtship} the dart frogs lay their eggs twice as
 *     often for a day after it ({@link HerpBreeding}).</li>
 * </ul>
 * Nothing here adds synced data except the shedding flag: the actions are the synced action ordinal of M54.
 */
public final class HerpBehaviour {
    /** Blocks within which a walking or running player startles a turtle. */
    public static final double NEAR = 2.0;
    /** Horizontal speed (blocks per tick) above which a player counts as coming fast (sneaking is about 0.065, walking 0.22). */
    public static final double FAST = 0.1;
    /** Days between two sheds of a grown gecko, of a young one. */
    public static final double SHED_DAYS = 8.0, SHED_DAYS_YOUNG = 3.0;
    /** How long a gecko is pale while it sheds (ticks; half a day). */
    public static final int SHED_TICKS = 12000;
    /** Ticks after the last spray or rain in which frogs still call more (and the courtship of the dart frogs lasts, a day). */
    public static final long CALL_AFTER_RAIN = 600, COURTSHIP_AFTER_RAIN = 24000;

    private HerpBehaviour() {}

    /** The switch {@code features.visuals.animalBehaviour}. */
    public static boolean on() {
        return Features.enabled(Feature.ANIMAL_BEHAVIOUR);
    }

    /**
     * A player within {@link #NEAR} blocks that walks or runs (not sneaking, not a spectator) towards the animal, or null.
     */
    @Nullable
    public static Player fastPlayer(ServerLevel level, HerpEntity e) {
        Player best = null;
        double bestD = NEAR * NEAR;
        for (Player p : level.players()) {
            if (p.isSpectator() || p.isShiftKeyDown()) continue;
            double d = p.distanceToSqr(e);
            if (d > bestD || Math.abs(p.getY() - e.getY()) > NEAR + 1) continue;
            double vx = p.getX() - p.xo, vz = p.getZ() - p.zo;
            if (vx * vx + vz * vz < FAST * FAST) continue;
            // coming closer, not walking away or past it
            if ((e.getX() - p.getX()) * vx + (e.getZ() - p.getZ()) * vz <= 0) continue;
            best = p;
            bestD = d;
        }
        return best;
    }

    /** Once a second per animal (server; public for the GameTests). */
    public static void second(ServerLevel level, HerpEntity e) {
        if (!on() || e.isTadpole()) return;
        HerpSpecies s = e.species();
        long now = level.getGameTime();
        if (s.turtle() && !e.isBrumating()) {
            Player p = fastPlayer(level, e);
            if (p != null) startled(level, e, p);
            // the tortoise sleeps pulled in through the night (once it has settled)
            e.setSleeping(s == HerpSpecies.HERMANN && !level.isBrightOutside() && e.stillTicks() > 40);
        }
        if (s.body() == HerpSpecies.Body.GECKO) shed(level, e, now);
        if (s.body() == HerpSpecies.Body.MUDSKIPPER) display(level, e);
    }

    /** A player came fast: a water turtle on the land dives into the water, any other turtle pulls in. */
    static void startled(ServerLevel level, HerpEntity e, Player by) {
        boolean dived = false;
        if (e.species().needs().habitat() == TerrariumNeeds.Habitat.PALUDARIUM && e.inTank() && !e.isInWater() && e.tankForBehaviour() != null) {
            dived = e.walker().flee(e, level, e.tankForBehaviour(), e.gait());
        }
        if (!dived) e.withdraw(80 + e.getRandom().nextInt(80));
        org.overengineer.bettacraft.progression.Progress.award(by, org.overengineer.bettacraft.progression.Progress.ANIMAL_WATCHER);
    }

    /** Hurt: a turtle pulls in. */
    static void hurt(HerpEntity e) {
        if (on() && e.species().turtle()) e.withdraw(120 + e.getRandom().nextInt(80));
    }

    // ------------------------------------------------------------------ geckos shed

    private static void shed(ServerLevel level, HerpEntity e, long now) {
        if (e.nextShed() < 0) {
            e.setShedTimes(now + Math.round(interval(e) * (0.3 + 0.7 * e.getRandom().nextDouble()) * 24000), -1);
            return;
        }
        if (e.isShedding()) {
            if (now >= e.shedUntil()) {
                e.setShedding(false);
                e.setShedTimes(now + Math.round(interval(e) * 24000), -1);
            }
            return;
        }
        if (now < e.nextShed()) return;
        int ticks = SHED_TICKS;
        TankData t = e.tankForBehaviour();
        boolean dry = t != null && t.hasClimate() && t.humidity() < e.terrariumNeeds().humidity().min();
        if (dry && e.species() == HerpSpecies.CRESTED_GECKO) ticks = ticks * 3 / 2;
        e.setShedTimes(now, now + ticks);
        e.setShedding(true);
        var c = org.overengineer.bettacraft.tank.TankInhabitants.resolveController(level, e);
        if (c != null) {
            org.overengineer.bettacraft.tank.TankCare.log(level, c, dry && e.species() == HerpSpecies.CRESTED_GECKO ? "log.bettacraft.behaviour.gecko_shed_dry"
                    : "log.bettacraft.behaviour.gecko_shed", org.overengineer.bettacraft.tank.TankCare.nameArg(e));
        }
    }

    private static double interval(HerpEntity e) {
        return e.isBaby() ? SHED_DAYS_YOUNG : SHED_DAYS;
    }

    private static final Map<Habits, Habits> SHY = new HashMap<>();

    /** A shedding gecko hides three times as much. */
    static synchronized Habits shy(Habits h) {
        return SHY.computeIfAbsent(h, k -> new Habits(k.rhythm(), k.tempo(), k.dashChance(), k.dashFactor(), k.dashTicks(), k.perch() * 0.5,
                Math.min(0.8, k.hide() * 3), k.climb(), k.idle(), k.coils()));
    }

    // ------------------------------------------------------------------ mudskippers display

    private static void display(ServerLevel level, HerpEntity e) {
        if (e.isFemale() || e.isBaby() || e.syncedActionNow() != Habits.Action.NONE || e.getRandom().nextInt(5) != 0) return;
        List<HerpEntity> near = level.getEntitiesOfClass(HerpEntity.class, e.getBoundingBox().inflate(1.2),
                o -> o != e && o.isAlive() && o.species() == e.species() && !o.isFemale() && !o.isBaby());
        if (near.isEmpty()) return;
        HerpEntity rival = near.get(0);
        int ticks = Habits.Action.DISPLAY.ticks(e.getRandom()::nextLong);
        e.startAction(Habits.Action.DISPLAY, ticks, rival.position());
        rival.startAction(Habits.Action.DISPLAY, ticks, e.position());
    }

    // ------------------------------------------------------------------ frogs call in the rain

    /** Whether rain or a mister keeps the frog calling now (its tank's last spray or rain, or rain on a wild one). */
    static boolean raining(ServerLevel level, HerpEntity e) {
        TankData t = e.tankForBehaviour();
        if (t != null) return level.getGameTime() - t.rainSeen() < CALL_AFTER_RAIN;
        return level.isRainingAt(e.blockPosition().above());
    }

    /** M81: rain courtship: the dart frogs of this tank lay twice as often within a day after a spray or rain. */
    public static boolean courtship(ServerLevel level, TankData t, HerpSpecies s) {
        return on() && s.body() == HerpSpecies.Body.FROG && Features.enabled(Feature.RAIN_COURTSHIP)
                && level.getGameTime() - t.rainSeen() < COURTSHIP_AFTER_RAIN;
    }

    /** Faces {@code at} (an animal displaying turns to its rival). */
    static float yawTo(Vec3 from, Vec3 at) {
        return (float) (Math.atan2(at.z - from.z, at.x - from.x) * (180 / Math.PI)) - 90F;
    }
}
