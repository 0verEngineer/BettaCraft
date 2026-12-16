package org.overengineer.bettacraft.command;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import org.overengineer.bettacraft.critters.CritterGenes;
import org.overengineer.bettacraft.critters.CritterSpecies;
import org.overengineer.bettacraft.critters.TankCritters;
import org.overengineer.bettacraft.entity.betta.BettaBucketItem;
import org.overengineer.bettacraft.entity.betta.BettaData;
import org.overengineer.bettacraft.entity.betta.LifeStage;
import org.overengineer.bettacraft.genetics.BettaGenotype;
import org.overengineer.bettacraft.plants.InteriorPlant;
import org.overengineer.bettacraft.plants.InteriorPlants;
import org.overengineer.bettacraft.plants.PlantSpecies;
import org.overengineer.bettacraft.registry.ModEntities;
import org.overengineer.bettacraft.registry.ModItems;
import org.overengineer.bettacraft.tank.TankBlockEntity;
import org.overengineer.bettacraft.tank.TankInhabitants;
import org.overengineer.bettacraft.tank.TankStyle;
import org.overengineer.bettacraft.tank.interior.InteriorManager;
import org.overengineer.bettacraft.tank.interior.InteriorRegion;
import org.overengineer.bettacraft.tank.plants.FloatingPlantType;
import org.overengineer.bettacraft.tank.plants.TankPlants;
import org.overengineer.bettacraft.tankmates.TankmateSpecies;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * M80.1: a tank like the user's big, densely stocked one (the spark profiles of the critters, the plant sway and the dense plants
 * came from it): 6 x 3 x 3 of clear glass with about 140 shrimp and snails (also on the glass), a school of tetras and a few
 * otocinclus, a dense wall of Vallisneria (many full-grown plants close together, as their runners grow them), floating plants with
 * roots and a mossy hardscape. Next to it a small 3 x 2 x 2 tank full of betta subadults (the fish pushing each other). Its own row
 * at the end of the showcase; the same filling is the bench of {@code DevClientSmokeM801}.
 */
public final class DevShowcaseM801 {
    private static final Logger LOGGER = LoggerFactory.getLogger("bettacraft/showcase");

    private DevShowcaseM801() {}

    /** The dense tank's size in tank blocks. */
    public static final int SX = 6, SY = 3, SZ = 3;

    /** Builds the row at {@code at}: the dense tank, then the betta tank. Returns the two tanks' min corners. */
    static List<BlockPos> build(ServerLevel level, BlockPos at) {
        TankBlockEntity c = DevShowcase.tank(level, DevShowcase.cuboid(at, SX, SY, SZ), at, 0F, true, ResourceLocation.withDefaultNamespace("glass"), TankStyle.CLEAN);
        String dense = fillDense(level, c, 80100L);
        DevShowcase.light(level, at, SX, SY, 1, DyeColor.WHITE);
        DevShowcase.name(level, at, "Dicht besetzt (M80.1)");
        BlockPos small = at.east(SX + 3);
        TankBlockEntity b = DevShowcase.tank(level, DevShowcase.cuboid(small, 3, 2, 2), small, 0F, true, ResourceLocation.withDefaultNamespace("glass"), TankStyle.CLEAN);
        int bettas = fillBettas(level, b, 14, 80110L);
        DevShowcase.name(level, small, "Betta-Jungfische (M80.1)");
        LOGGER.info("[showcase] M80.1 dense tank at {}: {}; betta tank at {}: {} subadults", at, dense, small, bettas);
        return List.of(at, small);
    }

    /**
     * Fills a tank like the user's: sand, a mossy hardscape (stones with Java moss and Christmas moss on them), a Vallisneria wall
     * along the back (plants 2 to 3 interior blocks apart, full-grown: up to the surface and along it), floating plants with roots,
     * about 140 shrimp and snails and a dozen fish. Returns a short summary.
     */
    public static String fillDense(ServerLevel level, TankBlockEntity c, long seed) {
        ServerLevel in = InteriorManager.interiorLevel(level.getServer());
        RandomSource r = RandomSource.create(seed);
        DevShowcaseM80.floor(level, in, c, Blocks.SAND.defaultBlockState());
        InteriorRegion ir = InteriorManager.ensureRegion(level, c);
        int sx = ir.sizeX(), sz = ir.sizeZ();
        // the hardscape: stones in the front left and right and one in the middle, moss on them
        BlockState[] stones = {Blocks.STONE.defaultBlockState(), Blocks.ANDESITE.defaultBlockState(), Blocks.TUFF.defaultBlockState()};
        int[][] rocks = {{sx / 6, sz / 3, sz / 6, 7}, {sx * 5 / 6, sz / 3, sz / 6, 6}, {sx / 2, sz / 4, sz / 8, 4}, {sx / 3, sz / 2, sz / 9, 5}, {sx * 2 / 3, sz / 2, sz / 9, 5}};
        for (int i = 0; i < rocks.length; i++) DevShowcase.rock(in, ir, rocks[i][0], rocks[i][1], rocks[i][2], rocks[i][3] + DevShowcase.topAt(in, ir, rocks[i][0], rocks[i][1]), stones[i % stones.length]);
        int moss = 0;
        for (int i = 0; i < rocks.length; i++) {
            for (int k = 0; k < 4; k++) {
                int x = rocks[i][0] + r.nextInt(rocks[i][2] + 1) - rocks[i][2] / 2, z = rocks[i][1] + r.nextInt(rocks[i][2] + 1) - rocks[i][2] / 2;
                PlantSpecies s = k % 3 == 2 ? PlantSpecies.CHRISTMAS_MOSS : PlantSpecies.JAVA_MOSS;
                if (InteriorPlants.plantAt(in, ir, s, x, DevShowcase.topAt(in, ir, x, z), z, s.stages(), seed + 100 + i * 10 + k) != null) moss++;
            }
        }
        // moss carpets on the sand between the stones
        for (int k = 0; k < 6; k++) {
            int x = sx / 8 + r.nextInt(sx * 3 / 4), z = sz / 8 + r.nextInt(sz / 3);
            if (InteriorPlants.plantAt(in, ir, PlantSpecies.JAVA_MOSS, x, DevShowcase.topAt(in, ir, x, z), z, PlantSpecies.JAVA_MOSS.stages(), seed + 200 + k) != null) moss++;
        }
        // the Vallisneria wall: two staggered rows along the back, 2 to 3 interior blocks apart (the closest runners grow them)
        int valli = 0;
        for (int row = 0; row < 2; row++) {
            int z = sz * 3 / 4 + row * 3;
            for (int x = sx / 5 + row; x < sx * 4 / 5; x += 2 + r.nextInt(2)) {
                int zz = z + r.nextInt(2);
                InteriorPlant p = InteriorPlants.plantAt(in, ir, PlantSpecies.VALLISNERIA, x, DevShowcase.topAt(in, ir, x, zz), zz, PlantSpecies.VALLISNERIA.stages(), seed + 300 + valli);
                if (p != null) valli++;
            }
        }
        InteriorPlants.settleTint(level, c);
        // floating plants with roots
        var t = c.getTank();
        double x0 = t.min().getX(), z0 = t.min().getZ();
        int floating = 0;
        for (int i = 0; i < 70; i++) {
            FloatingPlantType ft = i % 3 == 2 ? FloatingPlantType.FROGBIT : FloatingPlantType.RED_ROOT_FLOATER;
            TankPlants.add(c, ft, x0 + 0.3 + r.nextDouble() * (SX - 0.6), z0 + 0.3 + r.nextDouble() * (SZ - 0.6), 0.6F + r.nextFloat() * 0.4F, r.nextFloat() * 6.28F);
            floating++;
        }
        // about 140 shrimp and snails
        int critters = 0;
        Object[][] crit = {{CritterSpecies.NEOCARIDINA, 40}, {CritterSpecies.AMANO_SHRIMP, 40}, {CritterSpecies.CARIDINA, 20}, {CritterSpecies.RAMSHORN, 20},
                {CritterSpecies.ZEBRA_NERITE, 10}, {CritterSpecies.TRUMPET_SNAIL, 10}};
        for (Object[] cs : crit) {
            CritterSpecies s = (CritterSpecies) cs[0];
            CritterGenes g = s == CritterSpecies.CARIDINA ? CritterGenes.pure(0, 0.6F) : CritterGenes.WILD;
            for (int i = 0; i < (int) cs[1]; i++) if (TankCritters.add(level, c, s, g, i % 2 == 0, s.juvenileDays() + 1) != null) critters++;
        }
        // a school of neon tetras and a few otocinclus
        for (int i = 0; i < 12; i++) DevShowcase.fish(level, c, TankmateSpecies.NEON_TETRA, org.overengineer.bettacraft.tankmates.TankmateGenes.wild(TankmateSpecies.NEON_TETRA), i % 2 == 0, r);
        for (int i = 0; i < 3; i++) DevShowcase.fish(level, c, TankmateSpecies.OTOCINCLUS, org.overengineer.bettacraft.tankmates.TankmateGenes.wild(TankmateSpecies.OTOCINCLUS), i % 2 == 0, r);
        c.markTankChanged();
        return valli + " Vallisneria, " + moss + " moss plants, " + floating + " floating plants, " + critters + " critters, 15 fish (interior " + sx + "x" + ir.sizeY() + "x" + sz + ")";
    }

    /** {@code n} betta subadults (random domestic genotypes, mixed sexes) into a tank; returns how many went in. */
    public static int fillBettas(ServerLevel level, TankBlockEntity c, int n, long seed) {
        int in = 0;
        List<String> errors = new ArrayList<>();
        for (int i = 0; i < n; i++) {
            BettaData d = BettaData.create(BettaGenotype.randomDomestic(RandomSource.create(seed + i)), i % 2 == 0, level.getGameTime()).withStage(LifeStage.SUBADULT);
            Component err = TankInhabitants.insert(level, c, BettaBucketItem.withFish(new ItemStack(ModItems.BETTA_BUCKET.get()), d), ModEntities.BETTA.get(), null, false);
            if (err == null) in++;
            else errors.add(err.getString());
        }
        if (!errors.isEmpty()) LOGGER.warn("[showcase] M80.1 bettas refused: {}", errors);
        return in;
    }
}
