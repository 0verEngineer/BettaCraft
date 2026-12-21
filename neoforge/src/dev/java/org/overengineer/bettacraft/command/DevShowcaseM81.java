package org.overengineer.bettacraft.command;

import java.util.LinkedHashMap;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.level.block.Blocks;
import org.overengineer.bettacraft.critters.CritterSpecies;
import org.overengineer.bettacraft.plants.InteriorPlants;
import org.overengineer.bettacraft.plants.PlantSpecies;
import org.overengineer.bettacraft.registry.ModBlocks;
import org.overengineer.bettacraft.tank.TankBlockEntity;
import org.overengineer.bettacraft.tank.interior.InteriorManager;
import org.overengineer.bettacraft.tank.interior.InteriorRegion;
import org.overengineer.bettacraft.tankmates.TankmateGenes;
import org.overengineer.bettacraft.tankmates.TankmateSpecies;
import org.overengineer.bettacraft.terrarium.HerpSpecies;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * M81 in the showcase (and the scenes of {@code -Psmoketestm81}): the new species and the behaviour of the animals, four tanks in
 * a row: "Tylomelania" (the orange, Himalaya, gold and chocolate ones with cardinal shrimp on limestone), "Neue Kleinfische"
 * (sparkling gouramis, white cloud mountain minnows wild and gold, a lyretail killifish trio, a betta hammock), "Verhalten:
 * Aquarium" (rams, a dwarf puffer, a betta and its hammock, shrimp, dwarf crayfish and racer nerites) and "Verhalten: Terrarium"
 * (a Hermann's tortoise, leopard geckos, a slider on the land of a paludarium beside it).
 */
public final class DevShowcaseM81 {
    private static final Logger LOGGER = LoggerFactory.getLogger("bettacraft/showcase");

    private DevShowcaseM81() {}

    /** The Tylomelania tank (3 x 2 x 2) with its min corner at {@code at}. */
    public static TankBlockEntity tylos(ServerLevel level, BlockPos at) {
        TankBlockEntity c = DevShowcase.tank(level, at, 3, 2, 2, 0F, true);
        InteriorRegion r = DevShowcase.region(level, c, Blocks.SAND.defaultBlockState());
        ServerLevel in = InteriorManager.interiorLevel(level.getServer());
        DevShowcase.rock(in, r, 12, 20, 7, 9, Blocks.CALCITE.defaultBlockState());
        DevShowcase.rock(in, r, 36, 10, 6, 7, Blocks.DRIPSTONE_BLOCK.defaultBlockState());
        InteriorPlants.plantAt(in, r, PlantSpecies.JAVA_FERN, 30, 0, 24, PlantSpecies.JAVA_FERN.stages(), 8101);
        c.getTank().setWaterTemp(27F);
        c.getTank().setTargetTemp(27F);
        for (CritterSpecies s : new CritterSpecies[]{CritterSpecies.TYLOMELANIA, CritterSpecies.TYLOMELANIA_HIMALAYA, CritterSpecies.TYLOMELANIA_GOLD,
                CritterSpecies.TYLOMELANIA_CHOCOLATE}) {
            DevShowcase.critters(level, c, s, 2);
        }
        DevShowcase.critters(level, c, CritterSpecies.SULAWESI_SHRIMP, 4);
        DevShowcase.light(level, at, 3, 2, 1, DyeColor.WHITE);
        return c;
    }

    /** The new small fish (4 x 2 x 2): sparkling gouramis, white cloud minnows (wild and gold), a lyretail killifish trio, a hammock. */
    public static TankBlockEntity fish(ServerLevel level, BlockPos at) {
        TankBlockEntity c = DevShowcase.tank(level, at, 4, 2, 2, 0F, true);
        InteriorRegion r = DevShowcase.region(level, c, Blocks.GRAVEL.defaultBlockState());
        ServerLevel in = InteriorManager.interiorLevel(level.getServer());
        long seed = 8110;
        for (int i = 0; i < 6; i++) InteriorPlants.plantAt(in, r, i % 2 == 0 ? PlantSpecies.ROTALA : PlantSpecies.LUDWIGIA, 6 + i * 9, 0, 26, 3, seed++);
        InteriorPlants.plantAt(in, r, PlantSpecies.JAVA_MOSS, 40, 0, 8, PlantSpecies.JAVA_MOSS.stages(), seed++);
        hammock(level, r, 20, 12);
        c.getTank().setWaterTemp(23F);
        c.getTank().setTargetTemp(23F);
        RandomSource rnd = RandomSource.create(8111);
        DevShowcase.fish(level, c, TankmateSpecies.SPARKLING_GOURAMI, 4, rnd);
        for (int i = 0; i < 6; i++) {
            DevShowcase.fish(level, c, TankmateSpecies.WHITE_CLOUD_MINNOW, i < 3 ? TankmateGenes.wild(TankmateSpecies.WHITE_CLOUD_MINNOW)
                    : TankmateGenes.pure(TankmateSpecies.WHITE_CLOUD_MINNOW, "gold"), i % 2 == 0, rnd);
        }
        DevShowcase.fish(level, c, TankmateSpecies.LYRETAIL_KILLI, TankmateGenes.wild(TankmateSpecies.LYRETAIL_KILLI), false, rnd);
        DevShowcase.fish(level, c, TankmateSpecies.LYRETAIL_KILLI, TankmateGenes.pure(TankmateSpecies.LYRETAIL_KILLI, "gold"), false, rnd);
        DevShowcase.fish(level, c, TankmateSpecies.LYRETAIL_KILLI, TankmateGenes.wild(TankmateSpecies.LYRETAIL_KILLI), true, rnd);
        DevShowcase.light(level, at, 4, 2, 1, DyeColor.WHITE);
        return c;
    }

    /** The aquarium of the behaviour (4 x 2 x 2): rams, a dwarf puffer, a betta on its hammock, shrimp, dwarf crayfish, nerites. */
    public static TankBlockEntity aquarium(ServerLevel level, BlockPos at) {
        TankBlockEntity c = DevShowcase.tank(level, at, 4, 2, 2, 0F, true);
        InteriorRegion r = DevShowcase.region(level, c, Blocks.SAND.defaultBlockState());
        ServerLevel in = InteriorManager.interiorLevel(level.getServer());
        DevShowcase.rock(in, r, 48, 22, 6, 6, Blocks.MOSSY_COBBLESTONE.defaultBlockState());
        InteriorPlants.plantAt(in, r, PlantSpecies.AMAZON_SWORD, 10, 0, 24, PlantSpecies.AMAZON_SWORD.stages(), 8120);
        hammock(level, r, 30, 10);
        RandomSource rnd = RandomSource.create(8121);
        // two males: a pair would spawn and guard its eggs instead of begging
        for (int i = 0; i < 2; i++) DevShowcase.fish(level, c, TankmateSpecies.RAM_CICHLID, TankmateGenes.wild(TankmateSpecies.RAM_CICHLID), false, rnd);
        DevShowcase.fish(level, c, TankmateSpecies.DWARF_PUFFER, 1, rnd);
        DevShowcase.betta(level, c, Map.of(), false);
        DevShowcase.critters(level, c, CritterSpecies.NEOCARIDINA, 8);
        DevShowcase.critters(level, c, CritterSpecies.DWARF_CRAYFISH, 2);
        DevShowcase.critters(level, c, CritterSpecies.ZEBRA_NERITE, 3);
        DevShowcase.light(level, at, 4, 2, 1, DyeColor.WHITE);
        return c;
    }

    /** The terrarium of the behaviour (4 x 2 x 3): a Hermann's tortoise and two leopard geckos on sand under a basking lamp. */
    public static TankBlockEntity terrarium(ServerLevel level, BlockPos at) {
        TankBlockEntity c = DevShowcase.tank(level, at, 4, 2, 3, 0F, false);
        InteriorRegion r = DevShowcase.region(level, c, Blocks.SAND.defaultBlockState());
        ServerLevel in = InteriorManager.interiorLevel(level.getServer());
        DevShowcase.rock(in, r, 48, 30, 8, 8, Blocks.SANDSTONE.defaultBlockState());
        level.setBlockAndUpdate(at.offset(1, 2, 1), ModBlocks.BASKING_LAMP.get().defaultBlockState());
        org.overengineer.bettacraft.terrarium.TankClimate.refreshMode(level, c);
        DevShowcase.herp(level, c, HerpSpecies.HERMANN, true, 0);
        DevShowcase.herp(level, c, HerpSpecies.LEOPARD_GECKO, false, 0);
        DevShowcase.herp(level, c, HerpSpecies.LEOPARD_GECKO, true, 1);
        return c;
    }

    /** A betta hammock (the decoration: a leaf on a post) at interior x, z; its leaf just below the water of a two-high tank. */
    static void hammock(ServerLevel level, InteriorRegion r, int x, int z) {
        ServerLevel in = InteriorManager.interiorLevel(level.getServer());
        // the post as high as the water: a few blocks under the surface of 2 blocks (32 interior blocks)
        for (int y = 0; y < 24; y++) in.setBlock(r.toWorld(x + 1, y, z + 1), Blocks.OAK_FENCE.defaultBlockState(), 2);
        for (int dx = 0; dx < 3; dx++) for (int dz = 0; dz < 2; dz++)
            in.setBlock(r.toWorld(x + dx, 24, z + dz + 1), Blocks.OAK_LEAVES.defaultBlockState().setValue(net.minecraft.world.level.block.LeavesBlock.PERSISTENT, true), 2);
    }

    /** The row of the showcase at {@code at}. */
    static Map<String, BlockPos> build(ServerLevel level, BlockPos at) {
        Map<String, BlockPos> out = new LinkedHashMap<>();
        tylos(level, at);
        DevShowcase.name(level, at, "Tylomelania (M81)");
        out.put("tylos", at);
        BlockPos f = at.east(3 + 4);
        fish(level, f);
        DevShowcase.name(level, f, "Neue Kleinfische (M81)");
        out.put("fish", f);
        BlockPos a = f.east(4 + 4);
        aquarium(level, a);
        DevShowcase.name(level, a, "Verhalten: Aquarium");
        out.put("aquarium", a);
        BlockPos t = a.east(4 + 4);
        terrarium(level, t);
        DevShowcase.name(level, t, "Verhalten: Terrarium");
        out.put("terrarium", t);
        LOGGER.info("[showcase] M81 row: {}", out);
        return out;
    }

}
