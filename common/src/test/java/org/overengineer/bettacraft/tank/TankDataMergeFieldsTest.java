package org.overengineer.bettacraft.tank;

import static org.junit.jupiter.api.Assertions.assertTrue;

import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeSet;
import org.junit.jupiter.api.Test;

/**
 * M76.2 (review finding M5): what happens to every field of {@link TankData} when two tanks join
 * ({@code TankMultiblock.merge}). Every field needs a decision here, so a new field cannot be forgotten again (the clutches,
 * the breeding box, the flies, the mangroves and the log of the smaller tank were lost before). The GameTest
 * {@code TankMoveGameTests.joiningTwoTanksKeepsTheSmallerOnesBreedingAndMore} checks the merge itself.
 */
class TankDataMergeFieldsTest {
    enum Merge {
        /** Worked out from the joined blocks (geometry, caches). */
        GEOMETRY,
        /** Adds up or mixes by water volume over all joined tanks. */
        COMBINE,
        /** The parts of every tank join (lists: new ids where ids could clash; positions moved where they are interior-local). */
        JOIN,
        /** The main (largest) tank's value: settings, identity, bookkeeping of the main tank. */
        MAIN,
        /** Joins when the main tank has none; otherwise what does not fit drops as an item (heaters, the breeding box). */
        MAIN_OR_DROP,
        /** Worked out again by the care or the interior code after the merge, or never saved (transient, client side). */
        DERIVED,
        /** Prepared, unused. */
        UNUSED
    }

    static final Map<String, Merge> DECISIONS = Map.ofEntries(
            Map.entry("id", Merge.MAIN),
            Map.entry("members", Merge.GEOMETRY),
            Map.entry("minX", Merge.GEOMETRY), Map.entry("minY", Merge.GEOMETRY), Map.entry("minZ", Merge.GEOMETRY),
            Map.entry("maxX", Merge.GEOMETRY), Map.entry("maxY", Merge.GEOMETRY), Map.entry("maxZ", Merge.GEOMETRY),
            Map.entry("scale", Merge.GEOMETRY), // the finest scale, smaller for big tanks (mergedScale)
            Map.entry("waterMb", Merge.COMBINE),
            Map.entry("regionId", Merge.DERIVED), // a new region with the interiors of all tanks (InteriorManager.onTanksMerged)
            Map.entry("owner", Merge.MAIN),
            Map.entry("waterQuality", Merge.COMBINE),
            Map.entry("evaporationCarry", Merge.DERIVED), // under 10 mB, starts again
            Map.entry("zones", Merge.UNUSED),
            Map.entry("powerBuffer", Merge.COMBINE),
            Map.entry("lastFreshWater", Merge.MAIN),
            Map.entry("targetTemp", Merge.MAIN),
            Map.entry("waterTemp", Merge.COMBINE),
            Map.entry("legacyHeaters", Merge.MAIN_OR_DROP),
            Map.entry("unknownHeaters", Merge.MAIN),
            Map.entry("name", Merge.MAIN), Map.entry("signVisible", Merge.MAIN), Map.entry("signPos", Merge.MAIN), Map.entry("front", Merge.MAIN),
            Map.entry("locked", Merge.MAIN), Map.entry("breakProtected", Merge.MAIN),
            Map.entry("users", Merge.MAIN), // never the other owner's users: they would get rights on the main tank
            Map.entry("inhabitants", Merge.JOIN),
            Map.entry("log", Merge.JOIN),
            Map.entry("nest", Merge.MAIN_OR_DROP), // the main tank's, else one with eggs (one nest per tank); the rest stays as bubbles
            Map.entry("plants", Merge.JOIN), Map.entry("nextPlantId", Merge.MAIN),
            Map.entry("critters", Merge.JOIN), Map.entry("critterObjects", Merge.JOIN), Map.entry("nextCritterId", Merge.MAIN),
            Map.entry("critterFood", Merge.COMBINE),
            // M81: transient (not saved): the food spot of the shrimp and the last rain or spray of the frogs start again after a merge
            Map.entry("critterFoodX", Merge.DERIVED), Map.entry("critterFoodZ", Merge.DERIVED), Map.entry("critterFoodUntil", Merge.DERIVED),
            Map.entry("rainSeen", Merge.DERIVED),
            Map.entry("algae", Merge.JOIN),
            Map.entry("clutches", Merge.JOIN), Map.entry("nextClutchId", Merge.MAIN),
            Map.entry("breedingBox", Merge.MAIN_OR_DROP),
            Map.entry("freshWindowStart", Merge.MAIN), Map.entry("freshWindowMb", Merge.MAIN), Map.entry("freshWindowTemp", Merge.MAIN),
            Map.entry("lastCoolChange", Merge.MAIN),
            Map.entry("fishGrazing", Merge.DERIVED),
            Map.entry("salinity", Merge.COMBINE), Map.entry("calcium", Merge.COMBINE), Map.entry("oxygen", Merge.COMBINE),
            Map.entry("nitrate", Merge.COMBINE), Map.entry("tds", Merge.COMBINE), Map.entry("ph", Merge.COMBINE),
            Map.entry("tannin", Merge.COMBINE), Map.entry("co2", Merge.COMBINE), Map.entry("kh", Merge.COMBINE),
            Map.entry("magnesium", Merge.COMBINE), Map.entry("trace", Merge.COMBINE),
            Map.entry("lastWaterChange", Merge.MAIN),
            Map.entry("fillMark", Merge.DERIVED), // M84.2: starts over (a level in mB of a tank of another size), set by the next filling
            Map.entry("waterTarget", Merge.DERIVED), // M84.2: automatic again after a merge or a split
            Map.entry("groupLimits", Merge.MAIN), // M85: the population limits of the main tank (copySettingsFrom)
            Map.entry("fertilizer", Merge.COMBINE),
            Map.entry("lightDimmer", Merge.MAIN), Map.entry("lightTimer", Merge.MAIN), Map.entry("lightOn", Merge.MAIN), Map.entry("lightOff", Merge.MAIN),
            Map.entry("terrariumMode", Merge.DERIVED), Map.entry("tankMode", Merge.MAIN),
            Map.entry("landShare", Merge.DERIVED), Map.entry("airTemp", Merge.MAIN), Map.entry("groundTemp", Merge.MAIN),
            Map.entry("baskTemp", Merge.MAIN), Map.entry("humidity", Merge.MAIN), Map.entry("uv", Merge.MAIN), Map.entry("matDuty", Merge.MAIN),
            Map.entry("herpClutches", Merge.JOIN), Map.entry("nextHerpClutchId", Merge.MAIN),
            Map.entry("frogSpawn", Merge.JOIN), Map.entry("tadpoles", Merge.JOIN), Map.entry("nextFrogBroodId", Merge.MAIN),
            Map.entry("tadpoleFood", Merge.COMBINE),
            Map.entry("copepods", Merge.COMBINE), Map.entry("rotifers", Merge.COMBINE), Map.entry("phytoplankton", Merge.COMBINE),
            Map.entry("nauplii", Merge.COMBINE), Map.entry("flies", Merge.COMBINE),
            Map.entry("mangroves", Merge.JOIN),
            Map.entry("aquaristAccess", Merge.MAIN), Map.entry("aquaristWork", Merge.MAIN),
            Map.entry("sumpBlocks", Merge.DERIVED),
            Map.entry("clientView", Merge.DERIVED), Map.entry("layerCounts", Merge.DERIVED), Map.entry("surfaceCacheMb", Merge.DERIVED),
            Map.entry("surfaceCache", Merge.DERIVED), Map.entry("surfaceCacheHeadroom", Merge.DERIVED),
            Map.entry("clientMemberCount", Merge.DERIVED), Map.entry("clientInhabitants", Merge.DERIVED), Map.entry("occupants", Merge.DERIVED));

    @Test
    void everyFieldHasAMergeDecision() {
        List<String> missing = new ArrayList<>();
        TreeSet<String> fields = new TreeSet<>();
        for (Field f : TankData.class.getDeclaredFields()) {
            if (Modifier.isStatic(f.getModifiers()) || f.isSynthetic()) continue;
            fields.add(f.getName());
            if (!DECISIONS.containsKey(f.getName())) missing.add(f.getName());
        }
        assertTrue(missing.isEmpty(), "TankData fields without a merge decision (TankMultiblock.merge, then add them here): " + missing);
        List<String> stale = new ArrayList<>();
        for (String k : DECISIONS.keySet()) if (!fields.contains(k)) stale.add(k);
        assertTrue(stale.isEmpty(), "merge decisions for fields TankData does not have any more: " + stale);
    }
}
