package org.overengineer.bettacraft.client;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DoublePlantBlock;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.SnowLayerBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.overengineer.bettacraft.command.DevPonds;
import org.overengineer.bettacraft.critters.TankTerrain;
import org.overengineer.bettacraft.entity.tankmate.TankmateEntity;
import org.overengineer.bettacraft.equipment.TankLightBlock;
import org.overengineer.bettacraft.plants.InteriorPlants;
import org.overengineer.bettacraft.plants.PlantSpecies;
import org.overengineer.bettacraft.plumbing.PipeNetwork;
import org.overengineer.bettacraft.plumbing.PipeUpdates;
import org.overengineer.bettacraft.pond.PondFaceRole;
import org.overengineer.bettacraft.pond.PondStatus;
import org.overengineer.bettacraft.pond.feature.WaterFeatureBlock;
import org.overengineer.bettacraft.pond.feature.WaterFeatureBlockEntity;
import org.overengineer.bettacraft.pond.feature.WaterFeatureDisguise;
import org.overengineer.bettacraft.pond.plants.PondPlant;
import org.overengineer.bettacraft.registry.ModBlocks;
import org.overengineer.bettacraft.registry.ModEntities;
import org.overengineer.bettacraft.registry.ModItems;
import org.overengineer.bettacraft.tank.TankBlockEntity;
import org.overengineer.bettacraft.tank.TankData;
import org.overengineer.bettacraft.tank.TankInhabitants;
import org.overengineer.bettacraft.tank.TankMultiblock;
import org.overengineer.bettacraft.tank.interior.InteriorManager;
import org.overengineer.bettacraft.tank.interior.InteriorRegion;
import org.overengineer.bettacraft.tank.interior.InteriorRegions;
import org.overengineer.bettacraft.tank.plants.FloatingPlantType;
import org.overengineer.bettacraft.tank.plants.TankPlants;
import org.overengineer.bettacraft.tankmates.TankmateSpecies;
import org.overengineer.bettacraft.terrarium.HerpEntity;
import org.overengineer.bettacraft.terrarium.HerpSpecies;
import org.overengineer.bettacraft.terrarium.TankClimate;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * 1.63 media (part {@code ponds} of {@code gradlew runClient -Psmoketestm43 -Pmediaparts=...,ponds}): the ponds and the water
 * features of M70-M74 in garden settings, and a turtle paludarium, built beside the README room in the copy of the showcase:
 * <ul>
 *     <li>a garden pond (14 x 10) between cherry trees, flower beds, a hedge and a stone lantern: a rockery at the back with a
 *     cascade of three waterfall stones (disguised as mossy cobblestone, the notches show), a garden wall with two water spouts
 *     (disguised as stone bricks), a garden fountain in the middle, koi, goldfish, shubunkin and orfes, water lilies and the
 *     marsh plants on shelves; every pipe runs under the ground from the pump's lower side (role "water feature");</li>
 *     <li>a salt water pond on sand with corals, garibaldis and clownfish and a fountain;</li>
 *     <li>two winter ponds in a frozen biome between snowy spruces: the one without a heater froze over, the other one stays
 *     open by its pond heater;</li>
 *     <li>a paludarium with red-eared and yellow-bellied sliders basking on a log and the bank under a basking lamp.</li>
 * </ul>
 * Stills {@code readme_ponds_*.png} (with a shader pack {@code _shaders}), frame sequences {@code readme_anim_ponds_*}.
 */
final class DevClientMediaPonds {
    private static final Logger LOGGER = LoggerFactory.getLogger("bettacraft/smoketest");
    private static final int W = 14, D = 10, CX = 9, FX = 6, FZ = 5;
    private static final int[] SPOUTS = {3, 6};

    private final DevClientSmokeReadme r;
    /** The north-west ground block of the garden pond's water, of the salt pond, of the cold winter pond; the paludarium's corner. */
    private BlockPos nw, salt, winter, palu;
    private DevPonds.Pond garden;
    private final List<String> problems = new ArrayList<>();

    private record Hold(Entity e, double x, double y, double z, float yaw) {}
    private final List<Hold> holds = java.util.Collections.synchronizedList(new ArrayList<>());

    DevClientMediaPonds(DevClientSmokeReadme readme) {
        this.r = readme;
    }

    // ------------------------------------------------------------------ building (server thread)

    void build(ServerPlayer p) {
        ServerLevel level = p.serverLevel();
        BlockPos g = r.base.offset(-20, 0, -195);
        nw = g.below();
        buildGarden(level, g);
        // the other scenes far west of the garden, out of each other's pictures
        salt = r.base.offset(-100, -1, -195);
        buildSalt(level);
        winter = r.base.offset(-200, -1, -195);
        buildWinter(level);
        palu = r.base.offset(-150, 1, -130);
        buildPaludarium(level);
        for (String s : problems) LOGGER.error("[smoketest] media ponds: {}", s);
        LOGGER.info("[smoketest] media ponds built at {} ({} problems)", nw, problems.size());
    }

    private static void set(ServerLevel level, BlockPos p, BlockState s) {
        level.setBlock(p, s, Block.UPDATE_ALL);
    }

    private static void quiet(ServerLevel level, BlockPos p, BlockState s) {
        level.setBlock(p, s, 2);
    }

    /** Flat grass (dirt below) cleared above, from {@code min} (the grass layer) {@code sx} x {@code sz}. */
    private static void lawn(ServerLevel level, BlockPos min, int sx, int sz, BlockState top) {
        for (int x = 0; x < sx; x++) for (int z = 0; z < sz; z++) {
            BlockPos c = min.offset(x, 0, z);
            for (int y = 1; y < 18; y++) quiet(level, c.above(y), Blocks.AIR.defaultBlockState());
            quiet(level, c, top);
            for (int y = 1; y < 5; y++) quiet(level, c.below(y), Blocks.DIRT.defaultBlockState());
        }
    }

    private static int hash(int x, int z) {
        int h = x * 73856093 ^ z * 19349663;
        return Math.floorMod(h ^ (h >>> 13), 1000);
    }

    private static BlockState leaves(Block b) {
        return b.defaultBlockState().setValue(LeavesBlock.PERSISTENT, true);
    }

    /** A tree: a trunk of {@code log} {@code h} high, a round crown of {@code leaves} of radius {@code rad} on top. */
    private static void tree(ServerLevel level, BlockPos foot, Block log, Block leaves, int h, double rad) {
        int rr = (int) Math.ceil(rad);
        BlockPos top = foot.above(h);
        for (int x = -rr; x <= rr; x++) for (int y = -rr + 1; y <= rr; y++) for (int z = -rr; z <= rr; z++) {
            double d = Math.sqrt(x * x + y * y * 1.6 + z * z);
            if (d > rad || hash(foot.getX() + x * 3 + y, foot.getZ() + z * 5 - y) < 120 && d > rad - 1) continue;
            quiet(level, top.offset(x, y, z), leaves(leaves));
        }
        for (int y = 0; y < h + 1; y++) quiet(level, foot.above(y), log.defaultBlockState());
        // two side branches into the crown
        quiet(level, top.offset(1, -1, 0), log.defaultBlockState().setValue(RotatedPillarBlock.AXIS, Direction.Axis.X));
        quiet(level, top.offset(0, 0, -1), log.defaultBlockState().setValue(RotatedPillarBlock.AXIS, Direction.Axis.Z));
    }

    /** A spruce: a trunk and cone-shaped layers of needles, snow on top of every layer when {@code snow}. */
    private static void spruce(ServerLevel level, BlockPos foot, int h, boolean snow) {
        for (int y = 0; y < h; y++) quiet(level, foot.above(y), Blocks.SPRUCE_LOG.defaultBlockState());
        for (int y = 2; y <= h; y++) {
            int rad = Math.min(3, (h - y + 1) / 2);
            if ((h - y) % 3 == 2) rad = Math.max(1, rad - 1); // tiers
            if (y == h) rad = 0;
            for (int x = -rad; x <= rad; x++) for (int z = -rad; z <= rad; z++) {
                if (Math.abs(x) + Math.abs(z) > rad + 1 || x == 0 && z == 0 && y < h) continue;
                quiet(level, foot.offset(x, y, z), leaves(Blocks.SPRUCE_LEAVES));
            }
        }
        quiet(level, foot.above(h), leaves(Blocks.SPRUCE_LEAVES));
        if (!snow) return;
        for (int x = -4; x <= 4; x++) for (int z = -4; z <= 4; z++) {
            for (int y = h + 1; y >= 1; y--) {
                BlockPos q = foot.offset(x, y, z);
                if (!level.getBlockState(q).isAir()) {
                    if (level.getBlockState(q).is(Blocks.SPRUCE_LEAVES)) set(level, q.above(), Blocks.SNOW.defaultBlockState().setValue(SnowLayerBlock.LAYERS, 2));
                    break;
                }
            }
        }
    }

    private static void flower(ServerLevel level, BlockPos at, Block b) {
        BlockState s = b.defaultBlockState();
        if (b instanceof DoublePlantBlock) {
            if (level.getBlockState(at).isAir() && level.getBlockState(at.above()).isAir()) DoublePlantBlock.placeAt(level, s, at, 2);
        } else if (level.getBlockState(at).isAir() && s.canSurvive(level, at)) quiet(level, at, s);
    }

    private static void pipe(ServerLevel level, BlockPos... ps) {
        for (BlockPos q : ps) set(level, q, ModBlocks.GLASS_PIPE.get().defaultBlockState());
    }

    private BlockPos rel(int x, int y, int z) {
        return nw.offset(x, y, z);
    }

    private void buildGarden(ServerLevel level, BlockPos g) {
        lawn(level, g.offset(-14, -1, -16), 48, 42, Blocks.GRASS_BLOCK.defaultBlockState());
        // the pond: 14 x 10, two deep, a floor of gravel, sand and clay patches, a grass rim
        garden = DevPonds.pond(level, nw, W, D, 2, (dx, dz) -> {
            int h = hash(dx / 3, dz / 3);
            return (h < 450 ? Blocks.GRAVEL : h < 800 ? Blocks.SAND : Blocks.CLAY).defaultBlockState();
        }, Blocks.DIRT.defaultBlockState(), Blocks.GRASS_BLOCK.defaultBlockState());
        // stones in the rim (west and south) for a natural edge
        for (int x = -1; x <= W; x++) for (int z = -1; z <= D; z++) {
            boolean ring = x == -1 || z == -1 || x == W || z == D;
            if (!ring || x == -1 && z == D / 2 || x == W) continue;
            int h = hash(x * 7, z * 11);
            if (h < 380) quiet(level, rel(x, 0, z), (h < 150 ? Blocks.MOSSY_COBBLESTONE : h < 260 ? Blocks.STONE : Blocks.ANDESITE).defaultBlockState());
        }
        // shelves for the marsh plants: the west side north and south of the pump, the south-east corner
        for (int dz = 0; dz < D; dz++) {
            if (dz >= 4 && dz <= 6) continue;
            for (int dx = 0; dx < 2; dx++) DevPonds.shelf(level, garden, dx, dz, Blocks.MUD.defaultBlockState());
        }
        for (int dx = 11; dx < 13; dx++) for (int dz = 8; dz < D; dz++) DevPonds.shelf(level, garden, dx, dz, Blocks.MUD.defaultBlockState());
        rockery(level);
        gardenWall(level);
        // the water features: the cascade at the back, two spouts in the wall, the fountain in the middle
        BlockState south = ModBlocks.WATERFALL_STONE.get().defaultBlockState().setValue(WaterFeatureBlock.FACING, Direction.SOUTH);
        BlockPos fallA = rel(CX, 3, -3), fallB = rel(CX, 2, -2), fallC = rel(CX, 1, -1);
        set(level, fallA, south);
        set(level, fallB, south);
        set(level, fallC, south);
        for (int zs : SPOUTS) set(level, rel(W, 1, zs), ModBlocks.WATER_SPOUT.get().defaultBlockState().setValue(WaterFeatureBlock.FACING, Direction.WEST));
        BlockPos fountain = rel(FX, 0, FZ);
        set(level, fountain, ModBlocks.GARDEN_FOUNTAIN.get().defaultBlockState().setValue(WaterFeatureBlock.WATERLOGGED, true));
        // the pipes, all under the ground: from the pump's lower side west, north along the west, east behind the rockery (up to the
        // top stone's back), south behind the wall (up to the spouts' backs); and down under the floor to the fountain
        pipe(level, rel(-1, -1, D / 2));
        for (int z = D / 2; z >= -4; z--) pipe(level, rel(-2, -1, z));
        for (int x = -1; x <= W + 1; x++) pipe(level, rel(x, -1, -4));
        for (int y = 0; y <= 3; y++) pipe(level, rel(CX, y, -4));
        for (int z = -3; z <= SPOUTS[SPOUTS.length - 1]; z++) pipe(level, rel(W + 1, -1, z));
        for (int zs : SPOUTS) pipe(level, rel(W + 1, 0, zs), rel(W + 1, 1, zs));
        pipe(level, rel(-1, -2, D / 2), rel(-1, -3, D / 2));
        for (int x = 0; x <= FX; x++) pipe(level, rel(x, -3, D / 2));
        for (int z = D / 2; z != FZ; z += Integer.signum(FZ - D / 2)) pipe(level, rel(FX, -3, z));
        pipe(level, rel(FX, -2, FZ), rel(FX, -1, FZ));
        PipeUpdates.flush(level);
        PipeNetwork.invalidate(level);
        garden.pump().setRole(Direction.DOWN, PondFaceRole.FEATURE);
        // the disguises, as a player's click would put them on
        for (BlockPos q : List.of(fallA, fallB, fallC))
            if (!WaterFeatureDisguise.apply(level, q, Blocks.MOSSY_COBBLESTONE.defaultBlockState(), new ItemStack(Blocks.MOSSY_COBBLESTONE), null)) problems.add("no disguise at " + q);
        for (int zs : SPOUTS)
            if (!WaterFeatureDisguise.apply(level, rel(W, 1, zs), Blocks.STONE_BRICKS.defaultBlockState(), new ItemStack(Blocks.STONE_BRICKS), null)) problems.add("no disguise at spout " + zs);
        gardenPlants(level);
        // the fish
        Object[][] fish = {{TankmateSpecies.KOI, "kohaku"}, {TankmateSpecies.KOI, "showa"}, {TankmateSpecies.KOI, "taisho_sanke"}, {TankmateSpecies.KOI, "ogon"},
                {TankmateSpecies.KOI, "tancho"}, {TankmateSpecies.KOI, "asagi"}, {TankmateSpecies.KOI, "chagoi"}, {TankmateSpecies.GOLDFISH, "red"},
                {TankmateSpecies.GOLDFISH, "calico"}, {TankmateSpecies.GOLDFISH, "comet"}, {TankmateSpecies.SHUBUNKIN, null}, {TankmateSpecies.SHUBUNKIN, null},
                {TankmateSpecies.GOLDEN_ORFE, "golden"}, {TankmateSpecies.GOLDEN_ORFE, "golden"}};
        for (int i = 0; i < fish.length; i++) {
            if (DevPonds.fish(level, garden.bottom(3 + (i * 5) % 9, 2 + (i * 3) % 6), (TankmateSpecies) fish[i][0], (String) fish[i][1], i % 2 == 0, i * 47F) == null)
                problems.add("garden: no " + fish[i][0]);
        }
        DevPonds.settle(level, garden, 4);
        if (garden.pump().status() != PondStatus.POND) problems.add("garden: " + garden.pump().status() + " (" + garden.pump().waterBlocks() + " water blocks)");
        for (BlockPos q : List.of(fallB, fallC))
            if (!level.getBlockState(q).getValue(WaterFeatureBlock.NOTCH)) problems.add("garden: no notch at " + q);
        List<BlockPos> features = new ArrayList<>(List.of(fallA, fallB, fallC, fountain));
        for (int zs : SPOUTS) features.add(rel(W, 1, zs));
        for (BlockPos q : features)
            if (!(level.getBlockEntity(q) instanceof WaterFeatureBlockEntity f) || !f.running())
                problems.add("garden: the feature at " + q + " does not run: " + (level.getBlockEntity(q) instanceof WaterFeatureBlockEntity f ? f.state() : "no block entity"));
    }

    /** The rockery behind the cascade: stone, andesite and mossy cobblestone, moss, ferns and azaleas on top. */
    private void rockery(ServerLevel level) {
        Map<Integer, Integer> high = Map.of(-1, 1, -2, 2, -3, 3, -4, 4, -5, 4, -6, 3, -7, 2, -8, 1);
        for (int z = -8; z <= -1; z++)
            for (int dx = -5; dx <= 5; dx++) {
                int x = CX + dx;
                if (dx == 0 && z >= -3) {
                    // under the stones of the cascade: their supports
                    for (int y = 1; y < -z; y++) quiet(level, rel(x, y, z), Blocks.MOSSY_COBBLESTONE.defaultBlockState());
                    continue;
                }
                int h = high.get(z) - Math.max(0, Math.abs(dx) - 1) + (hash(x, z) < 250 ? 1 : 0);
                if (z == -1 && Math.abs(dx) > 2) h = 0;
                for (int y = 1; y <= h; y++) {
                    int k = hash(x * 3 + y, z * 7 - y);
                    BlockState s = (k < 300 ? Blocks.STONE : k < 550 ? Blocks.ANDESITE : k < 850 ? Blocks.MOSSY_COBBLESTONE : Blocks.COBBLESTONE).defaultBlockState();
                    if (y == h && z < -2 && k % 3 == 0) s = Blocks.MOSS_BLOCK.defaultBlockState();
                    quiet(level, rel(x, y, z), s);
                }
                if (h <= 0) continue;
                BlockPos top = rel(x, h + 1, z);
                if (!level.getBlockState(top.below()).is(Blocks.MOSS_BLOCK)) continue;
                int k = hash(x * 5, z * 3);
                if (k < 350) quiet(level, top, Blocks.FERN.defaultBlockState());
                else if (k < 550) flower(level, top, Blocks.LARGE_FERN);
                else if (k < 650) quiet(level, top, Blocks.LILY_OF_THE_VALLEY.defaultBlockState());
                else if (k < 850) quiet(level, top, Blocks.MOSS_CARPET.defaultBlockState());
            }
    }

    /** The garden wall on the east rim: a low wall with the two spouts, a higher one behind it, a hedge behind that. */
    private void gardenWall(ServerLevel level) {
        for (int z = -1; z <= D; z++) {
            boolean spout = false;
            for (int zs : SPOUTS) spout |= z == zs;
            int k = hash(z, 99);
            BlockState brick = (k < 300 ? Blocks.MOSSY_STONE_BRICKS : k < 420 ? Blocks.CRACKED_STONE_BRICKS : Blocks.STONE_BRICKS).defaultBlockState();
            if (!spout && z >= 0 && z < D) quiet(level, rel(W, 1, z), brick);
            if (!spout) quiet(level, rel(W + 1, 1, z), brick);
            quiet(level, rel(W + 1, 2, z), (k % 2 == 0 ? Blocks.STONE_BRICKS : Blocks.MOSSY_STONE_BRICKS).defaultBlockState());
            quiet(level, rel(W + 1, 3, z), Blocks.STONE_BRICK_SLAB.defaultBlockState());
            for (int y = 1; y <= 3; y++) quiet(level, rel(W + 2, y, z), leaves(Blocks.AZALEA_LEAVES));
        }
    }

    private void gardenPlants(ServerLevel level) {
        // marsh plants on the shelves (standing in the top water layer) and on the bank
        PondPlant[] marsh = {PondPlant.CATTAIL, PondPlant.YELLOW_FLAG_IRIS, PondPlant.COMMON_REED, PondPlant.PICKERELWEED, PondPlant.FLOWERING_RUSH,
                PondPlant.ARROWHEAD, PondPlant.MARSH_MARIGOLD, PondPlant.YELLOW_FLAG_IRIS, PondPlant.PICKERELWEED, PondPlant.CATTAIL, PondPlant.MARES_TAIL,
                PondPlant.MARSH_MARIGOLD};
        int[][] spots = {{0, 0}, {1, 1}, {0, 2}, {1, 3}, {0, 7}, {1, 8}, {0, 9}, {1, 7}, {0, 3}, {11, 9}, {12, 8}, {12, 9}};
        for (int i = 0; i < spots.length; i++) {
            if (!DevPonds.plant(level, garden.top(spots[i][0], spots[i][1]), marsh[i], 2)) problems.add("garden: " + marsh[i] + " not placed");
        }
        DevPonds.plant(level, garden.top(11, 8), PondPlant.SACRED_LOTUS, 2);
        // floating: water lilies in four colours and the yellow pond lily, away from the features' splashes
        Object[][] lilies = {{PondPlant.WATER_LILY_WHITE, 3, 8}, {PondPlant.WATER_LILY_PINK, 9, 7}, {PondPlant.WATER_LILY_RED, 3, 2}, {PondPlant.WATER_LILY_YELLOW, 11, 2},
                {PondPlant.YELLOW_POND_LILY, 5, 9}, {PondPlant.WATER_LILY_PINK, 2, 5}, {PondPlant.WATER_LILY_WHITE, 8, 9}};
        for (Object[] l : lilies) {
            if (!DevPonds.plant(level, garden.top((Integer) l[1], (Integer) l[2]).above(), (PondPlant) l[0], 2)) problems.add("garden: " + l[0] + " not placed");
        }
        DevPonds.plant(level, garden.bottom(10, 5), PondPlant.WATER_SOLDIER, 2);
        DevPonds.plant(level, garden.bottom(4, 6), PondPlant.WATER_VIOLET, 2);
        DevPonds.plant(level, nw.offset(-2, 1, 1), PondPlant.YELLOW_FLAG_IRIS, 2);
        DevPonds.plant(level, nw.offset(-2, 1, 8), PondPlant.MARSH_MARIGOLD, 2);
        // the garden: two cherry trees, a birch, stepping stones, a stone lantern, flower beds, grass and bushes
        tree(level, nw.offset(-6, 1, -4), Blocks.CHERRY_LOG, Blocks.CHERRY_LEAVES, 5, 3.6);
        tree(level, nw.offset(19, 1, -6), Blocks.CHERRY_LOG, Blocks.CHERRY_LEAVES, 6, 3.8);
        tree(level, nw.offset(-9, 1, 9), Blocks.BIRCH_LOG, Blocks.BIRCH_LEAVES, 6, 2.8);
        for (int x = -10; x <= W + 8; x++) for (int y = 1; y <= 2; y++) quiet(level, nw.offset(x, y, -11), leaves(Blocks.AZALEA_LEAVES));
        for (int z = D + 1; z <= D + 13; z++) {
            if (z % 2 == 1) continue;
            int x = 5 + (int) Math.round(Math.sin(z * 0.45) * 1.5);
            quiet(level, nw.offset(x, 0, z), Blocks.SMOOTH_STONE.defaultBlockState());
            quiet(level, nw.offset(x + 1, 0, z), Blocks.SMOOTH_STONE.defaultBlockState());
        }
        BlockPos lantern = nw.offset(-3, 1, D + 1);
        quiet(level, lantern, Blocks.STONE_BRICK_WALL.defaultBlockState());
        quiet(level, lantern.above(), Blocks.STONE_BRICK_WALL.defaultBlockState());
        set(level, lantern.above(2), Blocks.LANTERN.defaultBlockState());
        set(level, lantern, Block.updateFromNeighbourShapes(level.getBlockState(lantern), level, lantern));
        set(level, lantern.above(), Block.updateFromNeighbourShapes(level.getBlockState(lantern.above()), level, lantern.above()));
        Block[] beds = {Blocks.POPPY, Blocks.CORNFLOWER, Blocks.OXEYE_DAISY, Blocks.ALLIUM, Blocks.AZURE_BLUET, Blocks.LILY_OF_THE_VALLEY, Blocks.PINK_TULIP,
                Blocks.WHITE_TULIP, Blocks.PEONY, Blocks.LILAC, Blocks.ROSE_BUSH};
        RandomSource rnd = RandomSource.create(1630);
        for (int x = -12; x <= W + 10; x++)
            for (int z = -9; z <= D + 14; z++) {
                boolean nearPond = x >= -2 && x <= W + 2 && z >= -8 && z <= D + 1;
                BlockPos at = nw.offset(x, 1, z);
                if (nearPond || !level.getBlockState(at.below()).is(Blocks.GRASS_BLOCK) || !level.getBlockState(at).isAir()) continue;
                boolean bed = x < -3 && z > 0 && z < D + 2 || x > W + 3 && z > D - 3;
                double roll = rnd.nextDouble();
                if (bed && roll < 0.55) flower(level, at, beds[rnd.nextInt(beds.length)]);
                else if (roll < 0.16) quiet(level, at, Blocks.SHORT_GRASS.defaultBlockState());
                else if (roll < 0.19) flower(level, at, beds[rnd.nextInt(8)]);
                else if (roll < 0.2) quiet(level, at, leaves(Blocks.FLOWERING_AZALEA_LEAVES));
            }
    }

    private void buildSalt(ServerLevel level) {
        lawn(level, salt.offset(-8, 0, -8), 26, 24, Blocks.SAND.defaultBlockState());
        DevPonds.Pond p = DevPonds.pond(level, salt, 9, 7, 2, (dx, dz) -> Blocks.SAND.defaultBlockState(), Blocks.SANDSTONE.defaultBlockState(),
                Blocks.SMOOTH_SANDSTONE.defaultBlockState());
        p.pump().data().setSalinity(35F);
        DevPonds.multiblockFilter(level, p, 2, ModItems.CERAMIC_RINGS.get(), ModBlocks.POND_HEATER.get());
        p.pump().data().setTargetTemp(25F);
        // the fountain on the pump's lower side, through a pipe under the floor
        BlockPos pump = p.pumpPos();
        int fx = 5, fz = 3;
        set(level, salt.offset(fx, 0, fz), ModBlocks.GARDEN_FOUNTAIN.get().defaultBlockState().setValue(WaterFeatureBlock.WATERLOGGED, true));
        pipe(level, pump.below(), pump.below(2), pump.below(3));
        for (int x = 0; x <= fx + 1; x++) pipe(level, pump.offset(x, -3, 0));
        pipe(level, salt.offset(fx, -2, fz), salt.offset(fx, -1, fz));
        PipeUpdates.flush(level);
        PipeNetwork.invalidate(level);
        p.pump().setRole(Direction.DOWN, PondFaceRole.FEATURE);
        PlantSpecies[] corals = {PlantSpecies.ZOANTHUS, PlantSpecies.MUSHROOM_CORAL, PlantSpecies.LEATHER_CORAL, PlantSpecies.HAMMER_CORAL, PlantSpecies.ACROPORA,
                PlantSpecies.GREEN_STAR_POLYPS};
        int[][] at = {{1, 5}, {3, 5}, {5, 5}, {7, 5}, {7, 1}, {2, 1}, {6, 6}, {1, 2}, {4, 6}};
        for (int i = 0; i < at.length; i++) {
            PlantSpecies s = corals[i % corals.length];
            if (!ModBlocks.WILD_CORALS.containsKey(s)) continue;
            DevPonds.aquatic(level, p.bottom(at[i][0], at[i][1]), s, false);
        }
        for (int i = 0; i < 4; i++) quiet(level, p.bottom(8, 2 + i), (i % 2 == 0 ? ModBlocks.LIVE_ROCK.get() : Blocks.SANDSTONE).defaultBlockState());
        // vanilla coral blocks and fans as colour on the floor
        Block[] reef = {Blocks.BRAIN_CORAL_BLOCK, Blocks.TUBE_CORAL_BLOCK, Blocks.FIRE_CORAL_BLOCK, Blocks.HORN_CORAL_BLOCK};
        int[][] rb = {{0, 0}, {8, 0}, {0, 6}, {8, 6}};
        for (int i = 0; i < rb.length; i++) quiet(level, p.bottom(rb[i][0], rb[i][1]), reef[i].defaultBlockState());
        Block[] fans = {Blocks.BRAIN_CORAL, Blocks.TUBE_CORAL, Blocks.FIRE_CORAL, Blocks.HORN_CORAL};
        int[][] fp = {{1, 0}, {7, 0}, {1, 6}, {7, 6}, {3, 0}, {6, 4}};
        for (int i = 0; i < fp.length; i++) quiet(level, p.bottom(fp[i][0], fp[i][1]), fans[i % fans.length].defaultBlockState()
                .setValue(net.minecraft.world.level.block.BaseCoralPlantTypeBlock.WATERLOGGED, true));
        // a low wall of cut sandstone behind the pond, sea grass tufts on the sand
        for (int x = -2; x <= 10; x++) {
            quiet(level, salt.offset(x, 1, -2), Blocks.CUT_SANDSTONE.defaultBlockState());
            if (x % 3 == 0) quiet(level, salt.offset(x, 2, -2), Blocks.CHISELED_SANDSTONE.defaultBlockState());
        }
        for (int i = 0; i < 14; i++) {
            BlockPos q = salt.offset(-6 + hash(i, 5) % 22, 1, -6 + hash(i, 9) % 20);
            if (level.getBlockState(q.below()).is(Blocks.SAND) && level.getBlockState(q).isAir())
                quiet(level, q, (i % 3 == 0 ? Blocks.DEAD_BUSH : Blocks.SHORT_GRASS).defaultBlockState());
        }
        DevPonds.fish(level, p.bottom(2, 2), TankmateSpecies.GARIBALDI, null, false, 0F);
        DevPonds.fish(level, p.bottom(6, 2), TankmateSpecies.GARIBALDI, null, true, 90F);
        DevPonds.fish(level, p.bottom(3, 4), TankmateSpecies.GARIBALDI, null, true, 200F);
        DevPonds.fish(level, p.bottom(4, 3), TankmateSpecies.OCELLARIS_CLOWNFISH, null, false, 0F);
        DevPonds.fish(level, p.bottom(5, 3), TankmateSpecies.OCELLARIS_CLOWNFISH, null, true, 0F);
        DevPonds.fish(level, p.bottom(4, 1), TankmateSpecies.YELLOW_TANG, null, true, 30F);
        // palms of jungle wood on the sand
        palm(level, salt.offset(-4, 1, -3), 6);
        palm(level, salt.offset(12, 1, 8), 5);
        palm(level, salt.offset(13, 1, -2), 7);
        DevPonds.settle(level, p, 4);
        if (p.pump().status() != PondStatus.POND) problems.add("salt: " + p.pump().status());
    }

    private static void palm(ServerLevel level, BlockPos foot, int h) {
        BlockPos top = foot;
        for (int y = 0; y < h; y++) {
            top = foot.offset(y > h / 2 ? 1 : 0, y, 0);
            quiet(level, top, Blocks.JUNGLE_LOG.defaultBlockState());
        }
        BlockPos c = top.above();
        quiet(level, c, leaves(Blocks.JUNGLE_LEAVES));
        for (Direction d : Direction.Plane.HORIZONTAL) {
            for (int i = 1; i <= 3; i++) quiet(level, c.relative(d, i).below(i == 3 ? 1 : 0), leaves(Blocks.JUNGLE_LEAVES));
        }
        quiet(level, top.offset(0, 0, 1), Blocks.COCOA.defaultBlockState().setValue(net.minecraft.world.level.block.CocoaBlock.FACING, Direction.NORTH)
                .setValue(net.minecraft.world.level.block.CocoaBlock.AGE, 2));
    }

    private void buildWinter(ServerLevel level) {
        lawn(level, winter.offset(-10, 0, -10), 40, 26, Blocks.GRASS_BLOCK.defaultBlockState());
        // fillbiome needs loaded chunks: keep them loaded (the copy of the showcase is thrown away after the run)
        for (int cx = (winter.getX() - 14) >> 4; cx <= (winter.getX() + 32) >> 4; cx++)
            for (int cz = (winter.getZ() - 14) >> 4; cz <= (winter.getZ() + 18) >> 4; cz++) level.setChunkForced(cx, cz, true);
        DevPonds.biome(level, winter.offset(-12, -2, -12), winter.offset(30, 12, 16), "minecraft:frozen_peaks");
        LOGGER.info("[smoketest] media ponds winter biome {}", level.getBiome(winter).getRegisteredName());
        DevPonds.Pond cold = DevPonds.pond(level, winter, 6, 5, 2, (dx, dz) -> Blocks.GRAVEL.defaultBlockState(), Blocks.DIRT.defaultBlockState(),
                Blocks.STONE.defaultBlockState());
        DevPonds.fish(level, cold.bottom(2, 2), TankmateSpecies.GOLDFISH, "red", true, 0F);
        DevPonds.Pond warm = DevPonds.pond(level, winter.offset(13, 0, 0), 6, 5, 2, (dx, dz) -> Blocks.GRAVEL.defaultBlockState(), Blocks.DIRT.defaultBlockState(),
                Blocks.STONE.defaultBlockState());
        var warmFilter = DevPonds.multiblockFilter(level, warm, 2, ModItems.FILTER_FOAM.get(), ModBlocks.POND_HEATER.get());
        warm.pump().data().setTargetTemp(12F);
        DevPonds.fish(level, warm.bottom(2, 2), TankmateSpecies.GOLDFISH, "red_white", false, 0F);
        DevPonds.fish(level, warm.bottom(3, 3), TankmateSpecies.KOI, "kohaku", true, 90F);
        DevPonds.fish(level, warm.bottom(4, 1), TankmateSpecies.GOLDFISH, "red", true, 200F);
        for (int i = 0; i < 40; i++) {
            org.overengineer.bettacraft.pond.PondCare.care(level, cold.pump(), 200);
            org.overengineer.bettacraft.pond.PondCare.care(level, warm.pump(), 200);
            warmFilter.run(level, false);
        }
        cold.pump().rescan(level);
        warm.pump().rescan(level);
        if (!cold.pump().frozen()) problems.add("winter: the cold pond did not freeze (" + cold.pump().waterTemp() + " °C)");
        if (warm.pump().frozen()) problems.add("winter: the heated pond froze");
        spruce(level, winter.offset(-5, 1, -4), 9, true);
        spruce(level, winter.offset(9, 1, -6), 11, true);
        spruce(level, winter.offset(23, 1, -3), 8, true);
        spruce(level, winter.offset(-7, 1, 6), 7, true);
        for (int x = -8; x <= 28; x += 5) spruce(level, winter.offset(x + hash(x, 1) % 3, 1, -9 + hash(x, 2) % 2), 8 + hash(x, 3) % 5, true);
        spruce(level, winter.offset(27, 1, 5), 9, true);
        // snow on the ground (not on the ponds and the filter)
        for (int x = -10; x < 30; x++) for (int z = -10; z < 16; z++) {
            BlockPos q = winter.offset(x, 1, z);
            BlockState below = level.getBlockState(q.below());
            if (!level.getBlockState(q).isAir()) continue;
            if (below.is(Blocks.GRASS_BLOCK) || below.is(Blocks.STONE))
                set(level, q, Blocks.SNOW.defaultBlockState());
        }
    }

    private void buildPaludarium(ServerLevel level) {
        ServerLevel in = InteriorManager.interiorLevel(level.getServer());
        // a room corner: plank floor, a wall behind
        for (int x = -8; x < 14; x++) for (int z = -10; z < 6; z++) {
            for (int y = 0; y < 10; y++) quiet(level, palu.offset(x, y - 1, z), Blocks.AIR.defaultBlockState());
            quiet(level, palu.offset(x, -2, z), Blocks.DARK_OAK_PLANKS.defaultBlockState());
        }
        for (int x = -8; x < 14; x++) for (int y = -1; y < 7; y++) quiet(level, palu.offset(x, y, 4), Blocks.DEEPSLATE_TILES.defaultBlockState());
        for (int x = 0; x < 5; x++) for (int z = 0; z < 3; z++) DevClientSmokeReadme.cabinet(level, palu.offset(x, -1, z));
        TankBlockEntity c = DevClientSmokeReadme.tank(level, palu, 5, 3, 3, 0F);
        TankData t = c.getTank();
        t.setWaterTemp(26F);
        t.setTargetTemp(26F);
        InteriorRegion ir = DevClientSmokeReadme.region(level, c, Blocks.SAND.defaultBlockState());
        // the bank on the right, a log half out of the water as the basking spot, a rock at the back left
        for (int x = 46; x < ir.sizeX(); x++) for (int z = 0; z < ir.sizeZ(); z++) {
            int h = Math.min(24, 2 + (x - 46) * 2 + (int) Math.round(Math.sin(z * 0.3) * 1.5));
            for (int y = 0; y < h; y++) in.setBlock(ir.toWorld(x, y, z), y == h - 1 ? Blocks.MOSS_BLOCK.defaultBlockState() : Blocks.DIRT.defaultBlockState(), 2);
        }
        for (int x = 22; x <= 52; x++) for (int y = 13; y <= 18; y++) for (int z = 20; z <= 27; z++) {
            double dy = (y - 15.5) / 2.6, dz = (z - 23.5) / 3.6;
            if (dy * dy + dz * dz <= 1.0) in.setBlock(ir.toWorld(x, y + (x - 22) / 10, z), Blocks.STRIPPED_OAK_LOG.defaultBlockState()
                    .setValue(RotatedPillarBlock.AXIS, Direction.Axis.X), 2);
        }
        DevClientSmokeReadme.rock(in, ir, 12, 34, 8, 12, Blocks.MOSSY_COBBLESTONE.defaultBlockState());
        t.setWaterMb(t.capacityMb() * 34 / 100);
        long seed = 16300;
        PlantSpecies[] water = {PlantSpecies.VALLISNERIA, PlantSpecies.VALLISNERIA, PlantSpecies.CRYPT_GREEN, PlantSpecies.VALLISNERIA, PlantSpecies.CRYPT_BROWN};
        for (int i = 0; i < water.length; i++) DevClientSmokeReadme.plant(in, ir, water[i], 4 + i * 8, 0, 40 - (i % 2) * 4, seed++);
        DevClientSmokeReadme.plant(in, ir, PlantSpecies.JAVA_FERN, 12, -1, 34, seed++);
        PlantSpecies[] land = {PlantSpecies.SOFT_RUSH, PlantSpecies.BOSTON_FERN, PlantSpecies.SARRACENIA, PlantSpecies.CUSHION_MOSS, PlantSpecies.SOFT_RUSH,
                PlantSpecies.BOSTON_FERN};
        int[][] lp = {{70, 40}, {74, 30}, {64, 42}, {60, 10}, {76, 8}, {68, 20}};
        for (int i = 0; i < land.length; i++) DevClientSmokeReadme.plant(in, ir, land[i], lp[i][0], -1, lp[i][1], seed++);
        InteriorPlants.settleTint(level, c);
        RandomSource fr = RandomSource.create(1631);
        for (int i = 0; i < 6; i++) TankPlants.add(c, FloatingPlantType.FROGBIT, palu.getX() + 0.3 + fr.nextDouble() * 1.4, palu.getZ() + 0.3 + fr.nextDouble() * 2.2,
                0.7F + fr.nextFloat() * 0.3F, fr.nextFloat() * 6.28F);
        for (int x = 0; x < 4; x++)
            level.setBlockAndUpdate(palu.offset(x, 3, 2), ModBlocks.TANK_LIGHT.get().defaultBlockState().setValue(TankLightBlock.AXIS, Direction.Axis.X)
                    .setValue(TankLightBlock.NEG, x > 0).setValue(TankLightBlock.POS, x < 3).setValue(TankLightBlock.LIT, true).setValue(TankLightBlock.COLOR, DyeColor.WHITE));
        level.setBlockAndUpdate(palu.offset(3, 3, 1), ModBlocks.BASKING_LAMP.get().defaultBlockState());
        c.markTankChanged();
        loadInterior(level, c);
        TankClimate.refreshMode(level, c);
        herp(level, c, HerpSpecies.SLIDER, true, 0);
        herp(level, c, HerpSpecies.SLIDER, false, 0);
        herp(level, c, HerpSpecies.SLIDER, true, 1);
        herp(level, c, HerpSpecies.REEVES, false, 0);
        LOGGER.info("[smoketest] media ponds paludarium mode {} land {}", t.terrariumMode(), t.landShare());
    }

    private static void loadInterior(ServerLevel level, TankBlockEntity c) {
        InteriorRegion ir = InteriorRegions.get(level.getServer()).get(c.getTank().regionId());
        ServerLevel in = InteriorManager.interiorLevel(level.getServer());
        for (int cx = ir.originX() >> 4; cx <= (ir.originX() + ir.sizeX()) >> 4; cx++)
            for (int cz = ir.originZ() >> 4; cz <= (ir.originZ() + ir.sizeZ()) >> 4; cz++) in.getChunk(cx, cz);
    }

    private void herp(ServerLevel level, TankBlockEntity c, HerpSpecies s, boolean female, int variety) {
        HerpEntity e = ModEntities.herp(s).create(level);
        if (e == null) return;
        e.setFemale(female);
        e.setVariety(variety);
        ItemStack box = e.getBucketItemStack();
        e.saveToBucketTag(box);
        e.discard();
        Component err = TankInhabitants.insert(level, c, box, ModEntities.herp(s), null, 0L);
        if (err != null) problems.add("paludarium: " + s.id() + " refused: " + err.getString());
    }

    // ------------------------------------------------------------------ holding animals for a still

    void tickHolds() {
        if (holds.isEmpty()) return;
        List<Hold> now;
        synchronized (holds) {
            now = List.copyOf(holds);
        }
        r.server(p -> {
            for (Hold h : now) {
                place(h.e(), h.x(), h.y(), h.z(), h.yaw());
                h.e().setDeltaMovement(Vec3.ZERO);
            }
        });
    }

    private void hold(Mob m, double x, double y, double z, float yaw) {
        place(m, x, y, z, yaw);
        m.setDeltaMovement(Vec3.ZERO);
        SmokeFreeze.freeze(m, true);
        holds.add(new Hold(m, x, y, z, yaw));
    }

    private static void place(Entity e, double x, double y, double z, float yaw) {
        e.moveTo(x, y, z, yaw, 0F);
        e.setYRot(yaw);
        e.yRotO = yaw;
        e.setYHeadRot(yaw);
        if (e instanceof LivingEntity le) {
            le.yBodyRot = yaw;
            le.yBodyRotO = yaw;
            le.yHeadRotO = yaw;
        }
    }

    private void release() {
        List<Hold> now;
        synchronized (holds) {
            now = List.copyOf(holds);
            holds.clear();
        }
        r.server(p -> {
            for (Hold h : now) if (h.e() instanceof Mob m) {
                m.setNoAi(false);
                m.setNoGravity(false);
                m.removeTag(SmokeFreeze.TAG);
            }
        });
    }

    /** The koi and goldfish of the garden pond in a loose group between the lilies (seen from above). */
    private void arrangeKoi(ServerLevel level) {
        List<TankmateEntity> fish = level.getEntitiesOfClass(TankmateEntity.class, AABB.encapsulatingFullBlocks(nw.offset(-1, -3, -1), nw.offset(W + 1, 2, D + 1)));
        fish.sort(java.util.Comparator.comparingInt(Entity::getId));
        double[][] spots = {{4.2, 6.2, 30}, {5.6, 7.4, 110}, {7.4, 7.0, 75}, {4.8, 4.0, -20}, {8.6, 3.4, 160}, {9.8, 5.6, 220}, {3.4, 3.6, 60},
                {6.4, 2.6, 140}, {2.8, 7.2, 260}, {8.0, 8.4, 300}, {10.6, 7.6, 20}, {3.6, 5.0, 190}, {7.0, 4.2, 250}, {9.6, 2.4, 95}};
        for (int i = 0; i < fish.size() && i < spots.length; i++) {
            double y = nw.getY() - 0.55 + (i % 3) * 0.12;
            hold(fish.get(i), nw.getX() + spots[i][0], y, nw.getZ() + spots[i][1], (float) spots[i][2]);
        }
    }

    /** The turtles: two sliders basking on the log and the bank, one on the bank's top, the Reeves' turtle swimming. */
    private void arrangeTurtles(ServerLevel level) {
        TankBlockEntity c = TankMultiblock.getController(level, palu);
        if (c == null) return;
        loadInterior(level, c);
        TankData t = c.getTank();
        TankTerrain ter = new TankTerrain(t, level.getServer(), InteriorRegions.get(level.getServer()).get(t.regionId()), true);
        List<HerpEntity> herps = new ArrayList<>();
        for (Entity e : TankInhabitants.liveInhabitants(level, t)) if (e instanceof HerpEntity h) herps.add(h);
        herps.sort(java.util.Comparator.comparingInt(Entity::getId));
        double[][] spots = {{2.3, 1.45, 200, 0}, {3.55, 0.75, 160, 0}, {4.4, 1.9, 235, 0}, {1.0, 1.0, 100, 1}};
        for (int i = 0; i < herps.size() && i < spots.length; i++) {
            double x = palu.getX() + spots[i][0], z = palu.getZ() + spots[i][1];
            double y = spots[i][3] > 0 ? t.waterSurfaceY() - 0.32 : ter.ground(x, z) + 0.01;
            hold(herps.get(i), x, y, z, (float) spots[i][2]);
        }
        LOGGER.info("[smoketest] media ponds turtles held: {} (mode {})", herps.size(), t.terrariumMode());
    }

    // ------------------------------------------------------------------ the camera

    /** The camera at the eye position, looking at the target. */
    private void aim(double ex, double ey, double ez, double tx, double ty, double tz) {
        double dx = tx - ex, dy = ty - ey, dz = tz - ez;
        float yaw = (float) Math.toDegrees(Math.atan2(-dx, dz));
        float pitch = (float) -Math.toDegrees(Math.atan2(dy, Math.hypot(dx, dz)));
        r.look(ex, ey, ez, yaw, pitch);
    }

    /** {@link #aim} with both points relative to the garden pond's north-west ground block. */
    private void aimG(double ex, double ey, double ez, double tx, double ty, double tz) {
        aim(nw.getX() + ex, nw.getY() + ey, nw.getZ() + ez, nw.getX() + tx, nw.getY() + ty, nw.getZ() + tz);
    }

    void scenes() {
        r.then(1, () -> r.server(p -> p.serverLevel().getServer().tickRateManager().setTickRate(20F)));
        // the garden pond from the south, above the stepping stones
        r.then(1, () -> aimG(5.0, 6.8, D + 9.0, 7.5, 0.3, 2.5));
        r.then(240, () -> r.shot("ponds_garden"));
        // the garden from the south-west, low over the flowers
        r.then(1, () -> aimG(-7.5, 4.2, D + 6.5, 8.0, 0.8, 2.0));
        r.then(100, () -> r.shot("ponds_garden_low"));
        // the cascade in the rockery (the notches) with the fountain in front
        r.then(1, () -> aimG(CX + 4.5, 3.6, 4.0, CX + 0.5, 1.6, -1.8));
        r.then(100, () -> r.shot("ponds_cascade"));
        // M75: the pond sequences also with the shader pack (the mod page shows the ponds with shaders)
        r.then(1, () -> r.sequence(r.shaders ? "ponds_cascade_shaders" : "ponds_cascade", 80));
        r.then(20, () -> {});
        // the fountain close up, a little above the water
        r.then(1, () -> aimG(FX + 2.6, 1.9, FZ + 3.2, FX + 0.5, 1.2, FZ + 0.5));
        r.then(100, () -> r.shot("ponds_fountain"));
        r.then(1, () -> r.sequence(r.shaders ? "ponds_fountain_shaders" : "ponds_fountain", 60));
        r.then(20, () -> {});
        // the garden wall with the two spouts, seen from across the pond
        r.then(1, () -> aimG(W - 6.0, 3.4, 4.6, W + 0.5, 1.0, 4.6));
        r.then(100, () -> r.shot("ponds_spouts"));
        // the koi from above between the lilies
        r.then(1, () -> r.server(p -> arrangeKoi(p.serverLevel())));
        r.then(1, () -> aimG(6.2, 6.4, 9.8, 6.2, 0.0, 5.0));
        r.then(100, () -> r.shot("ponds_koi"));
        r.then(1, this::release);
        // under water in the garden pond, towards the fountain's foot and the cascade
        r.then(1, () -> r.server(p -> p.addEffect(new MobEffectInstance(MobEffects.CONDUIT_POWER, 4000, 0, false, false, false))));
        r.then(1, () -> aimG(2.5, -0.35, 8.6, 8.0, -0.4, 2.0));
        r.then(20, () -> aimG(2.5, -0.35, 8.6, 8.0, -0.4, 2.0));
        r.then(20, () -> aimG(2.5, -0.35, 8.6, 8.0, -0.4, 2.0));
        r.then(5, () -> r.shot("ponds_under_water"));
        r.then(1, () -> r.server(p -> p.removeEffect(MobEffects.CONDUIT_POWER)));
        // the salt water pond
        r.then(1, () -> aim(salt.getX() + 7.0, salt.getY() + 2.8, salt.getZ() + 8.6, salt.getX() + 4.0, salt.getY() - 0.8, salt.getZ() + 3.0));
        r.then(200, () -> r.shot("ponds_salt"));
        // the winter ponds
        r.then(1, () -> aim(winter.getX() + 9.5, winter.getY() + 5.0, winter.getZ() + 12.5, winter.getX() + 9.5, winter.getY() + 0.8, winter.getZ() + 1.0));
        r.then(200, () -> r.shot("ponds_winter"));
        // the turtle paludarium
        r.then(1, () -> r.lookAt(new DevClientSmokeReadme.Box("turtles", palu.below(), palu.offset(4, 2, 2)), 0F, 12F, 0.72));
        r.then(80, () -> r.server(p -> arrangeTurtles(p.serverLevel())));
        r.then(100, () -> r.shot("ponds_turtles"));
        r.then(1, this::release);
        r.then(1, () -> LOGGER.info("[smoketest] media ponds scenes done"));
    }
}
