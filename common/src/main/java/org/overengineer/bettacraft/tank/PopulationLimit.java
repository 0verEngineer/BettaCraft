package org.overengineer.bettacraft.tank;

import java.util.List;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import org.overengineer.bettacraft.config.Feature;
import org.overengineer.bettacraft.config.Features;
import org.overengineer.bettacraft.critters.Critter;
import org.overengineer.bettacraft.critters.CritterSpecies;

/**
 * M85 (2): the population limit per group of animals of a tank (set in the menu's animal lists, kept in {@link TankData#groupLimit}).
 * A group is a species (F5 a): the bettas, a tankmate species, the dwarf clawed frogs, a dart frog variety (they do not cross), a
 * species of small animals (all its colour varieties: the young can change the variety) or the entity type of any other animal.
 * Everything alive counts, adults and young (F6 a). No new brood starts while the group has as many animals as its limit, and a brood
 * that hatches gives at most the missing number (F7 a: the rest is lost, as with a full tank). Animals put in by hand, net, bucket or
 * trader are never refused or removed: the limit only stops breeding. {@code features.breeding.populationLimit}.
 */
public final class PopulationLimit {
    /** The highest limit that can be set (big tanks hold more than 200 small animals). */
    public static final int MAX = 9999;
    public static final String CRITTER = "critter:";

    private PopulationLimit() {}

    public static boolean on() {
        return Features.enabled(Feature.POPULATION_LIMIT);
    }

    /** The group of an animal in a tank. */
    public static String key(Entity e) {
        if (e instanceof org.overengineer.bettacraft.terrarium.HerpEntity h) return herpKey(h.species(), h.variety());
        return org.overengineer.bettacraft.aquarist.AquaristWork.speciesKey(e);
    }

    /** The group of an amphibian or reptile of ours: its entity type; a dart frog by its variety (the three species do not cross). */
    public static String herpKey(org.overengineer.bettacraft.terrarium.HerpSpecies s, int variety) {
        String type = BuiltInRegistries.ENTITY_TYPE.getKey(org.overengineer.bettacraft.registry.ModEntities.herp(s)).toString();
        if (s != org.overengineer.bettacraft.terrarium.HerpSpecies.DART_FROG || s.varieties().size() <= 1) return type;
        return type + "/" + s.varieties().get(Math.floorMod(variety, s.varieties().size()));
    }

    /** The group of a species of small animals. */
    public static String critterKey(CritterSpecies s) {
        return CRITTER + s.id();
    }

    /** The translation key of a group's name (works on both sides: from the key alone). */
    public static String nameKey(String key) {
        if (key.equals("betta")) return "entity.bettacraft.betta";
        if (key.startsWith(CRITTER)) {
            CritterSpecies s = CritterSpecies.byIdOrNull(key.substring(CRITTER.length()));
            return s == null ? key : s.translationKey();
        }
        var tm = org.overengineer.bettacraft.tankmates.TankmateSpecies.byId(key);
        if (tm != null) return tm.translationKey();
        int slash = key.indexOf('/');
        if (slash > 0) return org.overengineer.bettacraft.terrarium.HerpSpecies.DART_FROG.translationKey() + "." + key.substring(slash + 1);
        if (key.equals("dwarf_frog")) key = "bettacraft:dwarf_frog";
        ResourceLocation id = ResourceLocation.tryParse(key);
        if (id != null && BuiltInRegistries.ENTITY_TYPE.containsKey(id)) return BuiltInRegistries.ENTITY_TYPE.get(id).getDescriptionId();
        return key;
    }

    /** The limit of a group in force (-1: none, or the switch is off). */
    public static int limit(TankData t, String key) {
        return on() ? t.groupLimit(key) : -1;
    }

    /** How many animals of the group live in the tank: its entities among {@code live} and, for small animals, its living ones. */
    public static int count(List<? extends Entity> live, TankData t, String key) {
        int n = 0;
        if (key.startsWith(CRITTER)) {
            for (Critter c : t.critters()) if (c.alive() && key.equals(critterKey(c.species))) n++;
            return n;
        }
        for (Entity e : live) if (key.equals(key(e))) n++;
        if (key.equals("dwarf_frog")) n += t.tadpoles().size(); // their tadpoles are young frogs (kept in the tank data)
        return n;
    }

    public static int count(ServerLevel level, TankData t, String key) {
        return count(key.startsWith(CRITTER) ? List.of() : TankInhabitants.liveInhabitants(level, t), t, key);
    }

    /** How many more animals of the group may be bred ({@link Integer#MAX_VALUE}: no limit). */
    public static int room(List<? extends Entity> live, TankData t, String key) {
        int lim = limit(t, key);
        return lim < 0 ? Integer.MAX_VALUE : Math.max(0, lim - count(live, t, key));
    }

    public static int room(ServerLevel level, TankData t, String key) {
        int lim = limit(t, key);
        return lim < 0 ? Integer.MAX_VALUE : Math.max(0, lim - count(level, t, key));
    }

    /** M85 (F8 b): how many more of the group a pond may breed: its entities among {@code live} against {@code limit} (-1: none). */
    public static int room(List<? extends Entity> live, int limit, String key) {
        if (!on() || limit < 0) return Integer.MAX_VALUE;
        int n = 0;
        for (Entity e : live) if (key.equals(key(e))) n++;
        return Math.max(0, limit - n);
    }

    /** Whether the group is at its limit (no new brood). */
    public static boolean full(List<? extends Entity> live, TankData t, String key) {
        return room(live, t, key) <= 0;
    }

    public static boolean full(ServerLevel level, TankData t, String key) {
        return room(level, t, key) <= 0;
    }

    /** At most {@code wanted}, cut to the room of the group; the young that do not hatch are said in the tank log (F7 a). */
    public static int cut(ServerLevel level, TankBlockEntity c, List<? extends Entity> live, String key, int wanted) {
        int room = room(live, c.getTank(), key);
        if (wanted <= room) return wanted;
        lost(level, c, key, wanted - room);
        return room;
    }

    public static int cut(ServerLevel level, TankBlockEntity c, String key, int wanted) {
        return cut(level, c, key.startsWith(CRITTER) ? List.of() : TankInhabitants.liveInhabitants(level, c.getTank()), key, wanted);
    }

    /** The log line "3 young of X did not hatch (population limit)". */
    public static void lost(ServerLevel level, TankBlockEntity c, String key, int n) {
        if (n <= 0) return;
        TankCare.log(level, c, "log.bettacraft.population_limit.lost", String.valueOf(n), "@" + nameKey(key), String.valueOf(c.getTank().groupLimit(key)));
        if (org.overengineer.bettacraft.debug.LogArea.BREEDING.debug) org.overengineer.bettacraft.debug.LogArea.BREEDING.debug(
                "tank {}: {} young of {} not hatched (population limit {})", c.getTank().id(), n, key, c.getTank().groupLimit(key));
    }
}
