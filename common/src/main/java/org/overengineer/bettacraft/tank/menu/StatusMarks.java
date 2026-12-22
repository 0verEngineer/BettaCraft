package org.overengineer.bettacraft.tank.menu;

import java.util.List;
import net.minecraft.world.entity.Entity;
import org.overengineer.bettacraft.config.Feature;
import org.overengineer.bettacraft.config.Features;
import org.overengineer.bettacraft.critters.Critter;
import org.overengineer.bettacraft.critters.CritterLife;
import org.overengineer.bettacraft.entity.betta.BettaCare;
import org.overengineer.bettacraft.entity.betta.BettaEntity;
import org.overengineer.bettacraft.entity.betta.BettaHealth;
import org.overengineer.bettacraft.entity.tankmate.TankmateCare;
import org.overengineer.bettacraft.entity.tankmate.TankmateEntity;

/**
 * M82.1 ({@code features.visuals.statusMarks}): the status marks of the animal lists (tank menu: animals and small animals of
 * aquariums, terraria and paludaria; pond menu: animals), worked out on the server and sent as bits with the menu view. The
 * client draws a small icon per bit behind the name ({@code client/screen/StatusMarkIcons}).
 * <ul>
 *     <li><b>hungry:</b> the threshold the care already uses. Bettas, tankmates and animals of other mods with a profile:
 *     {@link BettaHealth#isHungry} with their own parameters (a meal is due: from here they eat from the feeder, do not breed
 *     and do not grow); terrarium animals and the dwarf frog: less than half of their satiation (what the info overlays call
 *     hungry since M79.9); small animals: {@link CritterLife#hungry} (a day without enough food: they stop breeding).</li>
 *     <li><b>sick:</b> {@link BettaHealth#isSick} (and the profiles of other mods); terrarium animals with a stress of 0.5 or
 *     more, the dwarf frog starving: what the menu already showed in red. Small animals have no sickness.</li>
 *     <li><b>carrying eggs:</b> a pregnant livebearer ({@link TankmateEntity#isGravid}), a betta female in the breeding mood
 *     (ready to spawn into the male's nest), a reptile or amphibian female whose clutch is due
 *     ({@link org.overengineer.bettacraft.terrarium.HerpBreeding#carryingEggs}), a berried shrimp or crayfish.</li>
 *     <li><b>stressed:</b> bad water or climate. Fish: the stress counters the hired aquarist warns about (water quality,
 *     chemistry and oxygen {@link #WATER_STRESS}, temperature {@link #TEMP_STRESS}, a salinity shock {@link #SALT_SHOCK});
 *     terrarium animals: any unmet need of their climate; small animals: {@link CritterLife#stressed}.</li>
 * </ul>
 */
public final class StatusMarks {
    public static final int HUNGRY = 1, SICK = 2, GRAVID = 4, STRESSED = 8;
    /** The marks in drawing order and their keys ({@code gui.bettacraft.mark.<key>}). */
    public static final int[] ALL = {HUNGRY, SICK, GRAVID, STRESSED};
    public static final String[] KEYS = {"hungry", "sick", "gravid", "stressed"};
    /** The stress counters (days) from which a fish counts as stressed: the hired aquarist's warnings. */
    public static final double WATER_STRESS = 0.25, TEMP_STRESS = 0.25, SALT_SHOCK = 0.1;
    /** Terrarium animals and the dwarf frog: hungry below half of their satiation. */
    public static final float HUNGRY_BELOW = 0.5F;

    private StatusMarks() {}

    public static boolean enabled() {
        return Features.enabled(Feature.STATUS_MARKS);
    }

    public static String key(int mark) {
        for (int i = 0; i < ALL.length; i++) if (ALL[i] == mark) return KEYS[i];
        return "";
    }

    /** The marks of a living animal of a tank or a pond ({@code live}: the animals with it, for the mates of the reptiles). */
    public static int of(Entity e, List<? extends Entity> live, long now) {
        if (!enabled()) return 0;
        if (e instanceof BettaEntity b) {
            int m = fish(b.health(), BettaCare.params());
            if (b.isFemale() && b.isAdult() && b.inBreedingMoodAt(now)) m |= GRAVID;
            return m;
        }
        if (e instanceof TankmateEntity t) {
            int m = fish(t.health(), TankmateCare.params(t.species()));
            if (t.isFemale() && t.isGravid()) m |= GRAVID;
            return m;
        }
        if (e instanceof org.overengineer.bettacraft.entity.frog.DwarfFrogEntity f) {
            int m = f.satiation() < HUNGRY_BELOW ? HUNGRY : 0;
            if (f.daysSinceFed() > org.overengineer.bettacraft.entity.frog.DwarfFrogEntity.STARVE_DAYS) m |= SICK;
            return m;
        }
        if (e instanceof org.overengineer.bettacraft.terrarium.TerrariumAnimalEntity a) {
            int m = a.satiation() < HUNGRY_BELOW ? HUNGRY : 0;
            if (a.stress() >= 0.5F) m |= SICK;
            if (a.stress() > 0F) m |= STRESSED;
            if (a instanceof org.overengineer.bettacraft.terrarium.HerpEntity h
                    && org.overengineer.bettacraft.terrarium.HerpBreeding.carryingEggs(h, live, now)) m |= GRAVID;
            return m;
        }
        var profile = org.overengineer.bettacraft.foreign.ForeignProfiles.cared(e);
        if (profile == null) return 0;
        return fish(org.overengineer.bettacraft.foreign.ForeignCare.health(e), org.overengineer.bettacraft.foreign.ForeignCare.params(profile));
    }

    /** Hungry, sick and stressed by the health timers of a fish (bettas, tankmates, the animals of other mods). */
    public static int fish(BettaHealth h, BettaHealth.Params p) {
        int m = 0;
        if (h.isHungry(p)) m |= HUNGRY;
        if (h.isSick()) m |= SICK;
        if (h.waterStress() > WATER_STRESS || h.tempStress() > TEMP_STRESS || h.saltShock() > SALT_SHOCK) m |= STRESSED;
        return m;
    }

    /** The marks of a small animal in water of these conditions ({@link org.overengineer.bettacraft.critters.TankCritters#env}). */
    public static int critter(Critter c, CritterLife.Env env) {
        if (!enabled() || !c.alive()) return 0;
        int m = 0;
        if (env.needs() && CritterLife.hungry(c)) m |= HUNGRY;
        if (c.berried()) m |= GRAVID;
        if (CritterLife.stressed(c, env)) m |= STRESSED;
        return m;
    }
}
