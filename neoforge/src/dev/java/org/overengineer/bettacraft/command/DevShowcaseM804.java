package org.overengineer.bettacraft.command;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import org.overengineer.bettacraft.plants.InteriorPlants;
import org.overengineer.bettacraft.plants.PlantSpecies;
import org.overengineer.bettacraft.tank.TankBlockEntity;
import org.overengineer.bettacraft.tank.interior.InteriorManager;
import org.overengineer.bettacraft.tank.interior.InteriorRegion;
import org.overengineer.bettacraft.tank.interior.Substrate;

/**
 * M80.4 in the showcase (and the scene of {@code -Psmoketestm804}): a tank that gets wider towards the top, "Form: Überhang":
 * one block wide and two deep at the bottom, two by two on top (the overhang on the east side, over the air). The bottom floor
 * has sand, the floor under the overhang (16 interior blocks higher) gravel; a stone and plants on both, a Rotala at the edge of
 * the terrace.
 */
public final class DevShowcaseM804 {
    private DevShowcaseM804() {}

    /** The tank's blocks with the min corner at {@code at}: bottom x 0, z 0..1; top x 0..1, z 0..1. */
    public static List<BlockPos> blocks(BlockPos at) {
        List<BlockPos> l = new ArrayList<>();
        for (int z = 0; z < 2; z++) {
            l.add(at.offset(0, 0, z));
            l.add(at.offset(0, 1, z));
            l.add(at.offset(1, 1, z));
        }
        return l;
    }

    /** Builds the tank with its min corner at {@code at}; returns its controller. */
    public static TankBlockEntity tank(ServerLevel level, BlockPos at) {
        TankBlockEntity c = DevShowcase.tank(level, blocks(at), at, 0F, true, null, null);
        DevShowcase.light(level, at, 2, 2, 1, DyeColor.WHITE); // on top, across both blocks
        InteriorRegion r = InteriorManager.ensureRegion(level, c);
        scene(InteriorManager.interiorLevel(level.getServer()), r);
        return c;
    }

    /** The floors, stones and plants of the scene in the region of the tank (scale 16: 32 x 32 x 32). */
    public static void scene(ServerLevel in, InteriorRegion r) {
        int s = r.scale();
        for (int[] a : r.floorAreas())
            for (int x = a[0]; x <= a[3]; x++)
                for (int z = a[2]; z <= a[4]; z++) {
                    BlockPos p = new BlockPos(x, a[1], z);
                    if (!r.isFloorAt(p)) continue; // the wall under the empty cell
                    Substrate.set(in, p, (a[1] == InteriorRegion.FLOOR_Y ? Blocks.SAND : Blocks.GRAVEL).defaultBlockState(), 0, null);
                }
        // a stone on the bottom floor and one on the terrace
        box(in, r, 3, 0, 20, 8, 3, 25, Blocks.STONE.defaultBlockState());
        box(in, r, s + 8, s, 6, s + 12, s + 4, 10, Blocks.MOSSY_COBBLESTONE.defaultBlockState());
        long seed = 804;
        InteriorPlants.plantAt(in, r, PlantSpecies.CRYPT_GREEN, 8, 0, 10, PlantSpecies.CRYPT_GREEN.stages(), seed++);
        InteriorPlants.plantAt(in, r, PlantSpecies.AMAZON_SWORD, 6, 0, s + 8, PlantSpecies.AMAZON_SWORD.stages(), seed++);
        InteriorPlants.plantAt(in, r, PlantSpecies.ROTALA, s + 2, s, 20, PlantSpecies.ROTALA.stages(), seed++);
        InteriorPlants.plantAt(in, r, PlantSpecies.CRYPT_BROWN, s + 6, s, 26, PlantSpecies.CRYPT_BROWN.stages(), seed++);
    }

    private static void box(ServerLevel in, InteriorRegion r, int x0, int y0, int z0, int x1, int y1, int z1, BlockState s) {
        for (int x = x0; x <= x1; x++) for (int y = y0; y <= y1; y++) for (int z = z0; z <= z1; z++) in.setBlock(r.toWorld(x, y, z), s, 2);
    }

    static BlockPos build(ServerLevel level, BlockPos at) {
        tank(level, at);
        DevShowcase.name(level, at, "Form: Überhang");
        return at;
    }
}
