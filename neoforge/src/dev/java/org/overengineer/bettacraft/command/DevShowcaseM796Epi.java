package org.overengineer.bettacraft.command;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import org.overengineer.bettacraft.plants.InteriorPlant;
import org.overengineer.bettacraft.plants.InteriorPlants;
import org.overengineer.bettacraft.plants.PlantSpecies;
import org.overengineer.bettacraft.tank.TankBlockEntity;
import org.overengineer.bettacraft.tank.interior.InteriorManager;
import org.overengineer.bettacraft.tank.interior.InteriorRegion;
import org.overengineer.bettacraft.tank.interior.Substrate;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * M79.6 in the showcase (and the scene of {@code -Psmoketestm796epi}): a 4 x 2 x 3 tank "Aufsitzer an Seiten" with a gravel
 * floor, a blocky stone in the middle with a Java fern and an Anubias on its north face, a Bucephalandra on its east face, an
 * Anubias 'Petite' on its west face and flame moss on top; a log with Java moss on its north and east faces; a plank roof on a
 * stone column with Christmas moss hanging under it and a Java fern on the column's side; a Bucephalandra on the side of a heap
 * of gravel; and for comparison a Java fern on top of a small stone (upright as before).
 */
public final class DevShowcaseM796Epi {
    private static final Logger LOGGER = LoggerFactory.getLogger("bettacraft/showcase");

    private DevShowcaseM796Epi() {}

    /** One plant of the scene: species, interior-local root, the face it sits on. */
    public record Spot(PlantSpecies species, int x, int y, int z, Direction face) {}

    /** The plants of the scene (interior of a 4 x 2 x 3 tank at scale 16: 64 x 32 x 48). */
    public static final List<Spot> SPOTS = List.of(
            new Spot(PlantSpecies.JAVA_FERN, 25, 9, 19, Direction.NORTH),
            new Spot(PlantSpecies.ANUBIAS_NANA, 22, 3, 19, Direction.NORTH),
            new Spot(PlantSpecies.BUCE_BROWNIE_RED, 32, 7, 24, Direction.EAST),
            new Spot(PlantSpecies.ANUBIAS_PETITE, 19, 10, 25, Direction.WEST),
            new Spot(PlantSpecies.FLAME_MOSS, 26, 18, 25, Direction.UP),
            new Spot(PlantSpecies.JAVA_MOSS, 6, 11, 7, Direction.NORTH),
            new Spot(PlantSpecies.JAVA_MOSS, 9, 15, 9, Direction.EAST),
            new Spot(PlantSpecies.CHRISTMAS_MOSS, 46, 21, 22, Direction.DOWN),
            new Spot(PlantSpecies.JAVA_FERN, 55, 10, 23, Direction.NORTH),
            new Spot(PlantSpecies.BUCE_GREEN_WAVY, 43, 1, 5, Direction.NORTH),
            new Spot(PlantSpecies.JAVA_FERN, 12, 4, 34, Direction.UP));

    /** Builds the tank with its min corner at {@code at}; returns its controller. */
    public static TankBlockEntity tank(ServerLevel level, BlockPos at) {
        TankBlockEntity c = DevShowcase.tank(level, at, 4, 2, 3, 0F, true);
        DevShowcase.light(level, at, 4, 2, 1, DyeColor.WHITE);
        InteriorRegion r = InteriorManager.ensureRegion(level, c);
        ServerLevel in = InteriorManager.interiorLevel(level.getServer());
        scene(in, r);
        return c;
    }

    /** The blocks and plants of the scene in a region of 64 x 32 x 48; returns the plants in the order of {@link #SPOTS}. */
    public static List<InteriorPlant> scene(ServerLevel in, InteriorRegion r) {
        for (int x = 0; x < r.sizeX(); x++)
            for (int z = 0; z < r.sizeZ(); z++) Substrate.set(in, new BlockPos(r.originX() + x, InteriorRegion.FLOOR_Y, r.originZ() + z), Blocks.GRAVEL.defaultBlockState(), 0, null);
        box(in, r, 20, 0, 20, 31, 17, 29, Blocks.STONE.defaultBlockState()); // the stone
        box(in, r, 4, 0, 8, 8, 20, 9, Blocks.OAK_LOG.defaultBlockState()); // the log
        box(in, r, 54, 0, 24, 57, 21, 27, Blocks.COBBLESTONE.defaultBlockState()); // the column
        box(in, r, 40, 22, 18, 57, 22, 30, Blocks.SPRUCE_PLANKS.defaultBlockState()); // the roof on it
        box(in, r, 40, 0, 6, 47, 1, 12, Blocks.GRAVEL.defaultBlockState()); // a heap of substrate
        box(in, r, 10, 0, 32, 14, 3, 36, Blocks.STONE.defaultBlockState()); // a small stone
        List<InteriorPlant> out = new ArrayList<>();
        long seed = 796;
        for (Spot s : SPOTS) {
            InteriorPlant p = InteriorPlants.plantAt(in, r, s.species(), s.x(), s.y(), s.z(), s.species().stages(), seed++, s.face());
            if (p == null) LOGGER.warn("[showcase] M79.6 {} on {} not placed", s.species().id(), s.face());
            out.add(p);
        }
        return out;
    }

    private static void box(ServerLevel in, InteriorRegion r, int x0, int y0, int z0, int x1, int y1, int z1, BlockState s) {
        for (int x = x0; x <= x1; x++) for (int y = y0; y <= y1; y++) for (int z = z0; z <= z1; z++) in.setBlock(r.toWorld(x, y, z), s, 2);
    }

    static BlockPos build(ServerLevel level, BlockPos at) {
        tank(level, at);
        DevShowcase.name(level, at, "Aufsitzer an Seiten");
        return at;
    }
}
