package org.overengineer.bettacraft.command;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import org.overengineer.bettacraft.critters.CritterSpecies;
import org.overengineer.bettacraft.equipment.CabinetBlockEntity;
import org.overengineer.bettacraft.equipment.FilterHeaters;
import org.overengineer.bettacraft.plants.InteriorPlants;
import org.overengineer.bettacraft.plants.PlantSpecies;
import org.overengineer.bettacraft.registry.ModBlocks;
import org.overengineer.bettacraft.registry.ModItems;
import org.overengineer.bettacraft.tank.TankBlockEntity;
import org.overengineer.bettacraft.tank.TankInteractions;
import org.overengineer.bettacraft.tank.interior.InteriorManager;
import org.overengineer.bettacraft.tank.interior.InteriorRegion;
import org.overengineer.bettacraft.tankmates.TankmateSpecies;
import org.overengineer.bettacraft.terrarium.TankClimate;

/**
 * M70 in the showcase: the row "M70 Leistung", built like the lag rows of the user's world (z = 141/150 of "Bettacraft Test 1.53"):
 * tanks of 5 x 3 x 3 and 4 x 2 x 2 blocks full of grown mesh plants (stem plants and carpets, corals that close when a fish passes,
 * kelp and seagrass that sway, a paludarium and a dry terrarium with land plant meshes), a tank with about a hundred small animals,
 * one with many fish and a long tank on eight cabinets with eight external filters (eight hoses). The plants are placed at their
 * last stage (not grown over ticks). {@code -PshowcaseM70=only} builds a world with only this row. The tank names start with
 * "M70" (the world tour's {@code -PtourNames}).
 */
final class DevShowcaseM70 {
    static final boolean ONLY = "only".equals(System.getProperty("bettacraft.showcase.m70"));
    private static final int GAP = 4;
    private static final PlantSpecies[] STEMS = {PlantSpecies.ROTALA_WALLICHII, PlantSpecies.LIMNOPHILA_SESSILIFLORA, PlantSpecies.MYRIOPHYLLUM_RED,
            PlantSpecies.ROTALA, PlantSpecies.LUDWIGIA, PlantSpecies.ROTALA_HRA};
    private static final PlantSpecies[] CARPETS = {PlantSpecies.HC_CUBA, PlantSpecies.MONTE_CARLO};
    private static final PlantSpecies[] CORALS = {PlantSpecies.HAMMER_CORAL, PlantSpecies.ACROPORA, PlantSpecies.ZOANTHUS, PlantSpecies.GREEN_STAR_POLYPS,
            PlantSpecies.BUBBLE_TIP_ANEMONE};

    private DevShowcaseM70() {}

    static String row(ServerLevel level, BlockPos at) {
        List<String> parts = new ArrayList<>();
        RandomSource r = RandomSource.create(7000);
        parts.add("stems1 " + stemTank(level, at, 5, 3, 3, 30, 7100L, "M70 Stängel 1"));
        at = at.east(5 + GAP);
        parts.add("stems2 " + stemTank(level, at, 4, 2, 2, 21, 7200L, "M70 Stängel 2"));
        at = at.east(4 + GAP);
        parts.add("stems3 " + stemTank(level, at, 5, 3, 3, 25, 7300L, "M70 Stängel 3"));
        at = at.east(5 + GAP);
        parts.add("reef1 " + reefTank(level, at, 5, 3, 3, 25, 7400L, r, "M70 Riff 1"));
        at = at.east(5 + GAP);
        parts.add("reef2 " + reefTank(level, at, 4, 2, 2, 21, 7500L, r, "M70 Riff 2"));
        at = at.east(4 + GAP);
        parts.add("sway " + swayTank(level, at, 7600L));
        at = at.east(4 + GAP);
        parts.add("paludarium " + paludarium(level, at));
        at = at.east(4 + GAP);
        parts.add("dry " + dryTerrarium(level, at));
        at = at.east(4 + GAP);
        parts.add("critters " + critterTank(level, at));
        at = at.east(4 + GAP);
        parts.add("fish " + fishTank(level, at, r));
        at = at.east(4 + GAP);
        parts.add("filters " + filterTank(level, at));
        // M77: a big tank planted wall to wall (well over 300 000 plant vertices): every plant sways near it, none stands still
        at = at.east(8 + GAP);
        parts.add("forest " + stemTank(level, at, 6, 3, 4, 120, 7700L, "M77 Pflanzenwald"));
        return String.join(", ", parts);
    }

    /** Stem plants on a grid, the front row a carpet; {@code n} plants. Returns the number that grew. */
    private static int stemTank(ServerLevel level, BlockPos at, int sx, int sy, int sz, int n, long seed, String name) {
        TankBlockEntity c = DevShowcase.tank(level, at, sx, sy, sz, 0F, true);
        DevShowcase.light(level, at, sx, sy, 0, DyeColor.WHITE);
        InteriorRegion ir = DevShowcase.region(level, c, Blocks.GRAVEL.defaultBlockState());
        ServerLevel in = InteriorManager.interiorLevel(level.getServer());
        int rows = sz >= 3 ? 5 : 3, cols = (n + rows - 1) / rows, ok = 0;
        for (int i = 0; i < n; i++) {
            int col = i % cols, row = i / cols;
            int x = (int) ((col + 0.5) * ir.sizeX() / cols), z = (int) ((row + 0.5) * ir.sizeZ() / rows);
            PlantSpecies s = row == 0 ? CARPETS[col % CARPETS.length] : STEMS[(i + row) % STEMS.length];
            if (InteriorPlants.plantAt(in, ir, s, x, 0, z, s.stages(), seed + i) != null) ok++;
        }
        InteriorPlants.settleTint(level, c);
        DevShowcase.plants += ok;
        DevShowcase.name(level, at, name);
        return ok;
    }

    /** Corals on a low plate of live rock, a few reef fish (the polyps close when one swims past). */
    private static int reefTank(ServerLevel level, BlockPos at, int sx, int sy, int sz, int n, long seed, RandomSource r, String name) {
        TankBlockEntity c = DevShowcase.tank(level, at, sx, sy, sz, 35F, true);
        DevShowcase.light(level, at, sx, sy, 0, DyeColor.BLUE);
        InteriorRegion ir = DevShowcase.region(level, c, Blocks.SAND.defaultBlockState());
        ServerLevel in = InteriorManager.interiorLevel(level.getServer());
        for (int x = 0; x < ir.sizeX(); x++)
            for (int z = 0; z < ir.sizeZ(); z++) in.setBlock(ir.toWorld(x, 0, z), ModBlocks.LIVE_ROCK.get().defaultBlockState(), 2);
        int rows = sz >= 3 ? 5 : 3, cols = (n + rows - 1) / rows, before = DevShowcase.plants;
        for (int i = 0; i < n; i++) {
            int col = i % cols, row = i / cols;
            int x = (int) ((col + 0.5) * ir.sizeX() / cols), z = (int) ((row + 0.5) * ir.sizeZ() / rows);
            DevShowcase.coral(in, ir, CORALS[i % CORALS.length], x, z, seed + i);
        }
        DevShowcase.fish(level, c, TankmateSpecies.OCELLARIS_CLOWNFISH, 2, r);
        DevShowcase.fish(level, c, TankmateSpecies.GREEN_CHROMIS, 3, r);
        DevShowcase.name(level, at, name);
        return DevShowcase.plants - before;
    }

    /** Kelp, seagrass and Vallisneria: the swaying plants of Minecraft (MiniatureSway) beside mesh plants. */
    private static int swayTank(ServerLevel level, BlockPos at, long seed) {
        TankBlockEntity c = DevShowcase.tank(level, at, 4, 3, 3, 0F, true);
        DevShowcase.light(level, at, 4, 3, 0, DyeColor.WHITE);
        InteriorRegion ir = DevShowcase.region(level, c, Blocks.SAND.defaultBlockState());
        ServerLevel in = InteriorManager.interiorLevel(level.getServer());
        DevShowcase.seagrass(in, ir);
        int top = Math.min(ir.sizeY() - 6, 36);
        for (int k = 0; k < 6; k++) {
            int kx = 6 + k * (ir.sizeX() - 12) / 5, kz = ir.sizeZ() - 8;
            for (int y = 0; y < top - k * 3; y++) in.setBlock(ir.toWorld(kx, y, kz), (y == top - k * 3 - 1 ? Blocks.KELP : Blocks.KELP_PLANT).defaultBlockState(), 2);
        }
        int ok = 0;
        for (int i = 0; i < 8; i++) {
            PlantSpecies s = i % 2 == 0 ? PlantSpecies.VALLISNERIA : PlantSpecies.SAGITTARIA;
            if (InteriorPlants.plantAt(in, ir, s, 8 + i * (ir.sizeX() - 16) / 7, 0, 30, s.stages(), seed + i) != null) ok++;
        }
        InteriorPlants.settleTint(level, c);
        DevShowcase.plants += ok;
        DevShowcase.name(level, at, "M70 Seegras und Kelp");
        return ok;
    }

    /** Water on the left, land on the right with papyrus and umbrella sedge (land plant meshes). */
    private static int paludarium(ServerLevel level, BlockPos at) {
        TankBlockEntity c = DevShowcase.tank(level, at, 4, 3, 3, 0F, false);
        InteriorRegion ir = DevShowcase.region(level, c, Blocks.SAND.defaultBlockState());
        ServerLevel in = InteriorManager.interiorLevel(level.getServer());
        for (int x = 24; x < ir.sizeX(); x++) for (int z = 0; z < ir.sizeZ(); z++) {
            int h = Math.min(20, 2 + (x - 24) * 2);
            for (int y = 0; y < h; y++) in.setBlock(ir.toWorld(x, y, z), y == h - 1 ? Blocks.GRASS_BLOCK.defaultBlockState() : Blocks.DIRT.defaultBlockState(), 2);
        }
        TankInteractions.changeWater(level, c, 12000);
        TankClimate.refreshMode(level, c);
        int before = DevShowcase.plants;
        DevShowcase.landPlants(level, c, ir, new PlantSpecies[]{PlantSpecies.PAPYRUS, PlantSpecies.UMBRELLA_SEDGE, PlantSpecies.PAPYRUS, PlantSpecies.UMBRELLA_SEDGE,
                PlantSpecies.PAPYRUS, PlantSpecies.UMBRELLA_SEDGE, PlantSpecies.PAPYRUS, PlantSpecies.UMBRELLA_SEDGE, PlantSpecies.PAPYRUS}, 34, ir.sizeX() - 4, 6,
                ir.sizeZ() - 6, 7700);
        DevShowcase.name(level, at, "M70 Papyrus");
        return DevShowcase.plants - before;
    }

    /** Prickly pears (Opuntia), agaves and aloes on sand. */
    private static int dryTerrarium(ServerLevel level, BlockPos at) {
        TankBlockEntity c = DevShowcase.tank(level, at, 4, 2, 3, 0F, false);
        InteriorRegion ir = DevShowcase.region(level, c, Blocks.SAND.defaultBlockState());
        level.setBlockAndUpdate(at.offset(1, 2, 1), ModBlocks.BASKING_LAMP.get().defaultBlockState());
        TankClimate.refreshMode(level, c);
        int before = DevShowcase.plants;
        DevShowcase.landPlants(level, c, ir, new PlantSpecies[]{PlantSpecies.PRICKLY_PEAR, PlantSpecies.AGAVE, PlantSpecies.PRICKLY_PEAR, PlantSpecies.ALOE,
                PlantSpecies.PRICKLY_PEAR, PlantSpecies.AGAVE, PlantSpecies.PRICKLY_PEAR, PlantSpecies.ALOE, PlantSpecies.PRICKLY_PEAR}, 4, ir.sizeX() - 4, 4,
                ir.sizeZ() - 4, 7800);
        DevShowcase.name(level, at, "M70 Opuntien");
        return DevShowcase.plants - before;
    }

    /** About a hundred shrimp and snails (the small animals' distance levels). */
    private static int critterTank(ServerLevel level, BlockPos at) {
        TankBlockEntity c = DevShowcase.tank(level, at, 4, 2, 2, 0F, true);
        DevShowcase.region(level, c, Blocks.GRAVEL.defaultBlockState());
        int before = c.getTank().critters().size();
        DevShowcase.critters(level, c, CritterSpecies.NEOCARIDINA, 50);
        DevShowcase.critters(level, c, CritterSpecies.AMANO_SHRIMP, 10);
        DevShowcase.critters(level, c, CritterSpecies.RAMSHORN, 20);
        DevShowcase.critters(level, c, CritterSpecies.ZEBRA_NERITE, 20);
        DevShowcase.name(level, at, "M70 Kleintiere");
        return c.getTank().critters().size() - before;
    }

    /** A school of small fish (the fish animation distance). */
    private static int fishTank(ServerLevel level, BlockPos at, RandomSource r) {
        TankBlockEntity c = DevShowcase.tank(level, at, 4, 2, 2, 0F, true);
        DevShowcase.region(level, c, Blocks.GRAVEL.defaultBlockState());
        DevShowcase.fish(level, c, TankmateSpecies.NEON_TETRA, 16, r);
        DevShowcase.fish(level, c, TankmateSpecies.HARLEQUIN_RASBORA, 10, r);
        DevShowcase.fish(level, c, TankmateSpecies.PYGMY_CORY, 8, r);
        DevShowcase.name(level, at, "M70 Fischschwarm");
        return 34;
    }

    /** A long tank on eight cabinets, an external filter with a heater in every cabinet: eight hoses (the hose cache). */
    private static int filterTank(ServerLevel level, BlockPos at) {
        DevShowcase.tank(level, at, 8, 2, 1, 0F, true);
        int filters = 0;
        for (int x = 0; x < 8; x++) {
            if (level.getBlockEntity(at.offset(x, -1, 0)) instanceof CabinetBlockEntity cab) {
                ItemStack f = new ItemStack(ModItems.EXTERNAL_FILTER.get());
                FilterHeaters.write(f, List.of(new ItemStack(ModItems.HEATER_MEDIUM.get()), ItemStack.EMPTY));
                cab.items().setStackInSlot(CabinetBlockEntity.FILTER_SLOT, f);
                cab.setChanged();
                filters++;
            }
        }
        DevShowcase.name(level, at, "M70 Acht Filter");
        return filters;
    }
}
