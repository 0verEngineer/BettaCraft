package org.overengineer.bettacraft.plants;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.longs.LongArrayList;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import org.junit.jupiter.api.Test;

/** M80.1: the Vallisneria of the miniature per plant ({@link RibbonPlants}) and the ribbons of the shape generator. */
class RibbonPlantsTest {
    /** The blocks of full-grown plants, the first plant first (a block two plants share keeps the first one's part). */
    private static Long2ObjectOpenHashMap<PlantPart> world(List<RibbonPlants.Plant> plants, int scale) {
        Long2ObjectOpenHashMap<PlantPart> w = new Long2ObjectOpenHashMap<>();
        for (RibbonPlants.Plant p : plants) {
            for (PlantShapes.Voxel v : PlantShapes.of(p.species(), p.seed(), scale, p.headroom(), p.version()).at(p.stage())) {
                long k = BlockPos.asLong(p.x() + v.x(), p.y() + v.y(), p.z() + v.z());
                w.putIfAbsent(k, v.part());
            }
        }
        return w;
    }

    private static RibbonPlants.Blocks blocks(Long2ObjectOpenHashMap<PlantPart> w) {
        return (x, y, z, root) -> {
            PlantPart p = w.get(BlockPos.asLong(x, y, z));
            if (p == null) return null;
            if (root) return p == PlantPart.ROOT ? PlantSpecies.VALLISNERIA : null;
            return PlantSpecies.VALLISNERIA;
        };
    }

    @Test
    void ribbonsOfTheShapeCoverItsRibbonBlocks() {
        for (int version = 1; version <= 2; version++) {
            PlantShapes.Shape s = PlantShapes.of(PlantSpecies.VALLISNERIA, 4242L, 16, 40, version);
            assertTrue(s.ribbons().size() >= 4, "4 to 7 ribbons: " + s.ribbons().size());
            java.util.Set<Long> onPath = new java.util.HashSet<>();
            for (int[] path : s.ribbons()) {
                assertEquals(0, path.length % 4);
                for (int i = 0; i < path.length; i += 4) onPath.add(BlockPos.asLong(path[i], path[i + 1], path[i + 2]));
            }
            for (PlantShapes.Voxel v : s.all()) assertTrue(onPath.contains(BlockPos.asLong(v.x(), v.y(), v.z())), "every block on a ribbon (v" + version + "): " + v);
            // the births on the ribbons are the shape's
            for (int[] path : s.ribbons()) {
                for (int i = 0; i < path.length; i += 4) {
                    int x = path[i], y = path[i + 1], z = path[i + 2], b = path[i + 3];
                    PlantShapes.Voxel v = s.all().stream().filter(o -> o.x() == x && o.y() == y && o.z() == z).findFirst().orElseThrow();
                    assertEquals(v.birth(), b);
                }
            }
        }
        assertTrue(PlantShapes.of(PlantSpecies.ROTALA, 1L, 16, 40).ribbons().isEmpty(), "no ribbons for other forms");
    }

    @Test
    void aDenseWallIsDrawnAboutOncePerBlockAndLosesNothing() {
        List<RibbonPlants.Plant> plants = new ArrayList<>();
        int i = 0;
        for (int row = 0; row < 2; row++)
            for (int x = 8 + row; x < 56; x += 2 + (x % 3 == 0 ? 1 : 0)) plants.add(new RibbonPlants.Plant(x, 0, 30 + row * 3, PlantSpecies.VALLISNERIA, 9000L + i++, 8, 40, 2));
        Long2ObjectOpenHashMap<PlantPart> w = world(plants, 16);
        // a plant gone from the index, its blocks left in the world
        List<RibbonPlants.Plant> known = new ArrayList<>(plants);
        known.remove(5);
        RibbonPlants.Layout l = RibbonPlants.layout(known, 16, 64, 48, 48, blocks(w));
        assertEquals(known.size(), l.plants.size());
        int draws = 0;
        for (List<LongArrayList> runs : l.runs.values()) for (LongArrayList r : runs) draws += r.size();
        for (long k : w.keySet()) assertTrue(l.held.contains(k) || l.leftovers.containsKey(k), "not drawn: " + BlockPos.of(k));
        assertFalse(l.leftovers.isEmpty(), "the gone plant's blocks fall to the others");
        assertTrue(draws + l.leftovers.size() <= w.size() * 1.3, "about one draw per block: " + (draws + l.leftovers.size()) + " for " + w.size());
    }

    @Test
    void aPlantWithoutItsRootIsLeftOut() {
        RibbonPlants.Plant p = new RibbonPlants.Plant(10, 0, 10, PlantSpecies.VALLISNERIA, 7L, 8, 30, 2);
        Long2ObjectOpenHashMap<PlantPart> w = world(List.of(p), 16);
        w.remove(p.rootKey());
        RibbonPlants.Layout l = RibbonPlants.layout(List.of(p), 16, 32, 32, 32, blocks(w));
        assertTrue(l.plants.isEmpty() && l.runs.isEmpty(), "no root, no plant");
    }

    @Test
    void encodeAndDecode() {
        List<RibbonPlants.Plant> plants = List.of(new RibbonPlants.Plant(1, 2, 3, PlantSpecies.VALLISNERIA, -5L, 4, 20, 2),
                new RibbonPlants.Plant(40, 0, 7, PlantSpecies.VALLISNERIA, Long.MAX_VALUE, 8, 46, 1));
        assertEquals(plants, RibbonPlants.decode(RibbonPlants.encode(plants), RibbonPlants.seeds(plants)));
        // another species or a malformed entry is left out
        int[] bad = RibbonPlants.encode(plants);
        bad[3] = PlantSpecies.ROTALA.ordinal();
        assertEquals(1, RibbonPlants.decode(bad, RibbonPlants.seeds(plants)).size());
    }
}
