package org.overengineer.bettacraft.gametest;

import java.util.List;
import net.minecraft.core.BlockPos;
import org.overengineer.bettacraft.gametest.framework.GameTest;
import org.overengineer.bettacraft.gametest.framework.GameTestFailure;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import org.overengineer.bettacraft.gametest.framework.GameTestHolder;
import org.overengineer.bettacraft.gametest.framework.PrefixGameTestTemplate;
import org.overengineer.bettacraft.BettaCraft;
import org.overengineer.bettacraft.config.Feature;
import org.overengineer.bettacraft.config.Features;
import org.overengineer.bettacraft.entity.FishSpacing;
import org.overengineer.bettacraft.entity.betta.BettaBucketItem;
import org.overengineer.bettacraft.entity.betta.BettaData;
import org.overengineer.bettacraft.entity.betta.BettaEntity;
import org.overengineer.bettacraft.entity.betta.LifeStage;
import org.overengineer.bettacraft.entity.tankmate.TankmateEntity;
import org.overengineer.bettacraft.genetics.BettaGenotype;
import org.overengineer.bettacraft.plants.AquaticPlantBlock;
import org.overengineer.bettacraft.plants.InteriorPlant;
import org.overengineer.bettacraft.plants.InteriorPlants;
import org.overengineer.bettacraft.plants.MossCover;
import org.overengineer.bettacraft.plants.PlantPart;
import org.overengineer.bettacraft.plants.PlantSpecies;
import org.overengineer.bettacraft.plants.RibbonPlants;
import org.overengineer.bettacraft.pond.PondCare;
import org.overengineer.bettacraft.pond.PondPumpBlockEntity;
import org.overengineer.bettacraft.pond.PondStatus;
import org.overengineer.bettacraft.registry.ModEntities;
import org.overengineer.bettacraft.registry.ModItems;
import org.overengineer.bettacraft.tank.TankBlockEntity;
import org.overengineer.bettacraft.tank.TankInhabitants;
import org.overengineer.bettacraft.tank.interior.InteriorManager;
import org.overengineer.bettacraft.tank.interior.InteriorRegion;
import org.overengineer.bettacraft.tankmates.TankmateSpecies;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * M80.1: the fish in a tank and in a pond no longer push each other ({@code features.visuals.fishSpacing}) and push again with the
 * switch off; the miniature's Vallisneria per plant loses no block ({@link RibbonPlants}); the moss blocks hidden all round are found,
 * the visible ones kept ({@link MossCover}).
 */
@GameTestHolder(BettaCraft.MOD_ID)
@PrefixGameTestTemplate(false)
public final class M801GameTests {
    private static final Logger LOGGER = LoggerFactory.getLogger("bettacraft/gametest");
    private static final String EMPTY = "empty_32x10x32";

    private M801GameTests() {}

    // ------------------------------------------------------------------ no pushing

    /** Two bettas (no AI) side by side in a tank and two goldfish in a pond: with the switch on they stay where they are. */
    @GameTest(template = EMPTY, batch = "bettacraft_m801_spacing", timeoutTicks = 200)
    public static void fishSpacingNoPushInTankAndPond(GameTestHelper h) {
        boolean saved = Features.own(Feature.FISH_SPACING);
        TestGuards.atEnd(h, () -> Features.set(Feature.FISH_SPACING, saved));
        Features.set(Feature.FISH_SPACING, true);
        pushRun(h, false);
    }

    /** The switch off: the same fish push each other apart (vanilla). */
    @GameTest(template = EMPTY, batch = "bettacraft_m801_spacing_off", timeoutTicks = 200)
    public static void fishSpacingOffPushesAgain(GameTestHelper h) {
        boolean saved = Features.own(Feature.FISH_SPACING);
        TestGuards.atEnd(h, () -> Features.set(Feature.FISH_SPACING, saved));
        Features.set(Feature.FISH_SPACING, false);
        pushRun(h, true);
    }

    private static void pushRun(GameTestHelper h, boolean pushes) {
        ServerLevel level = h.getLevel();
        TankBlockEntity c = BigTankGameTests.tank(h, 1, 2, 1, 3, 2, 2, 0F);
        BettaEntity[] bettas = new BettaEntity[2];
        for (int i = 0; i < 2; i++) {
            BettaData d = BettaData.create(BettaGenotype.randomDomestic(net.minecraft.util.RandomSource.create(80100 + i)), i == 0, 0).withStage(LifeStage.SUBADULT);
            var err = TankInhabitants.insert(level, c, BettaBucketItem.withFish(new ItemStack(ModItems.BETTA_BUCKET.get()), d), ModEntities.BETTA.get(), null, false);
            if (err != null) throw new GameTestFailure("betta not inserted: " + err.getString());
        }
        List<BettaEntity> in = level.getEntitiesOfClass(BettaEntity.class, new net.minecraft.world.phys.AABB(c.getTank().min()).inflate(4));
        if (in.size() != 2) throw new GameTestFailure("2 bettas in the tank: " + in.size());
        bettas[0] = in.get(0);
        bettas[1] = in.get(1);
        // the pond: 6 x 6 x 2 with its pump, two goldfish
        PondGameTests.Basin b = PondGameTests.basin(h, 14, 4, 6, 6, 2);
        PondPumpBlockEntity pump = PondGameTests.pump(h, b.pump());
        if (pump.rescan(level).status() != PondStatus.POND) throw new GameTestFailure("no pond");
        TankmateEntity g0 = PondGameTests.mate(h, new BlockPos(16, 2, 6), TankmateSpecies.GOLDFISH, true);
        TankmateEntity g1 = PondGameTests.mate(h, new BlockPos(16, 2, 6), TankmateSpecies.GOLDFISH, false);
        Mob[] fish = {bettas[0], bettas[1], g0, g1};
        double cx = c.getTank().min().getX() + 1.5, cy = c.getTank().min().getY() + 0.6, cz = c.getTank().min().getZ() + 1.0;
        h.runAfterDelay(10, () -> {
            // the bettas know their tank by now (their care), the pond's care marks its animals
            PondCare.care(level, pump, 20);
            h.assertTrue(FishSpacing.housed(bettas[0]) && FishSpacing.housed(bettas[1]), "the bettas live in the tank");
            h.assertTrue(FishSpacing.housed(g0) && FishSpacing.housed(g1), "the goldfish live in the pond");
            // side by side, at rest; then one push step of the first of each pair (what its tick does after its move)
            bettas[0].snapTo(cx, cy, cz, 0, 0);
            bettas[1].snapTo(cx + 0.06, cy, cz, 0, 0);
            BlockPos p = h.absolutePos(new BlockPos(16, 2, 6));
            g0.snapTo(p.getX() + 0.5, p.getY() + 0.5, p.getZ() + 0.5, 0, 0);
            g1.snapTo(p.getX() + 0.56, p.getY() + 0.5, p.getZ() + 0.5, 0, 0);
            for (Mob m : fish) m.setDeltaMovement(net.minecraft.world.phys.Vec3.ZERO);
            pushStep(bettas[0]);
            pushStep(g0);
            double tank = Math.abs(bettas[1].getDeltaMovement().x) + Math.abs(bettas[0].getDeltaMovement().x);
            double pond = Math.abs(g1.getDeltaMovement().x) + Math.abs(g0.getDeltaMovement().x);
            LOGGER.info("[gametest] M80.1 pushing {}: push given in the tank {}, in the pond {}", pushes ? "on" : "off", String.format("%.4f", tank),
                    String.format("%.4f", pond));
            if (pushes) {
                h.assertTrue(tank > 0.01, "vanilla pushing: the bettas push each other apart: " + tank);
                h.assertTrue(pond > 0.01, "vanilla pushing: the goldfish push each other apart: " + pond);
            } else {
                h.assertTrue(tank == 0, "no pushing in a tank: " + tank);
                h.assertTrue(pond == 0, "no pushing in a pond: " + pond);
            }
            h.succeed();
        });
    }

    /** One {@code LivingEntity#pushEntities} of {@code e} (protected: by reflection; the dev runtimes use the Mojang names). */
    private static void pushStep(Mob e) {
        try {
            java.lang.reflect.Method m = net.minecraft.world.entity.LivingEntity.class.getDeclaredMethod("pushEntities");
            m.setAccessible(true);
            m.invoke(e);
        } catch (ReflectiveOperationException ex) {
            throw new GameTestFailure("pushEntities: " + ex);
        }
    }

    // ------------------------------------------------------------------ Vallisneria per plant

    /**
     * A dense wall of full-grown Vallisneria (plants 2 to 3 blocks apart, as their runners grow them) and a plant gone from the index
     * with its blocks left: every Vallisneria block is held by a plant's ribbons or falls to the nearest plant; drawn about once.
     */
    @GameTest(template = EMPTY, batch = "bettacraft_m801_ribbons", timeoutTicks = 200)
    public static void ribbonLayoutKeepsEveryBlock(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        TankBlockEntity c = BigTankGameTests.tank(h, 1, 2, 1, 4, 3, 3, 0F);
        ServerLevel in = InteriorManager.interiorLevel(level.getServer());
        InteriorRegion r = InteriorManager.ensureRegion(level, c);
        int planted = 0;
        InteriorPlant gone = null;
        for (int row = 0; row < 2; row++) {
            for (int x = 6 + row; x < r.sizeX() - 6; x += 2 + (x % 3 == 0 ? 1 : 0)) {
                InteriorPlant p = InteriorPlants.plantAt(in, r, PlantSpecies.VALLISNERIA, x, 0, r.sizeZ() * 2 / 3 + row * 3, PlantSpecies.VALLISNERIA.stages(), 801000L + x * 7L + row);
                if (p != null) {
                    planted++;
                    if (planted == 5) gone = p;
                }
            }
        }
        h.assertTrue(planted >= 12, "a dense wall: " + planted + " plants");
        if (gone != null) r.plants().remove(gone); // its blocks stay: nobody's ribbons hold them
        List<RibbonPlants.Plant> plants = RibbonPlants.of(r);
        RibbonPlants.Layout l = RibbonPlants.layout(plants, r.scale(), r.sizeX(), r.sizeY(), r.sizeZ(), (x, y, z, root) -> {
            BlockState s = in.getBlockState(r.toWorld(x, y, z));
            if (!(s.getBlock() instanceof AquaticPlantBlock pb)) return null;
            PlantPart part = s.getValue(AquaticPlantBlock.PART);
            if (root) return part == PlantPart.ROOT ? pb.species() : null;
            return part == PlantPart.CUTTING ? null : pb.species();
        });
        int blocks = 0, missing = 0, draws = 0, ribbons = 0;
        for (var runs : l.runs.values()) for (var run : runs) {
            draws += run.size();
            ribbons++;
        }
        for (int x = 0; x < r.sizeX(); x++)
            for (int y = 0; y < r.sizeY(); y++)
                for (int z = 0; z < r.sizeZ(); z++) {
                    BlockState s = in.getBlockState(r.toWorld(x, y, z));
                    if (!(s.getBlock() instanceof AquaticPlantBlock pb) || pb.species() != PlantSpecies.VALLISNERIA) continue;
                    if (s.getValue(AquaticPlantBlock.PART) == PlantPart.CUTTING) continue; // a cutting stays a voxel in the miniature
                    blocks++;
                    long k = BlockPos.asLong(x, y, z);
                    if (!l.held.contains(k) && !l.leftovers.containsKey(k)) {
                        missing++;
                        if (missing <= 5) LOGGER.warn("[gametest] M80.1 ribbons: not drawn {} {} {} ({})", x, y, z, s.getValue(AquaticPlantBlock.PART));
                    }
                }
        LOGGER.info("[gametest] M80.1 ribbons: {} plants ({} in the layout), {} Vallisneria blocks, {} ribbons over {} cells, {} held, {} left to the nearest plant, {} missing",
                planted, l.plants.size(), blocks, ribbons, draws, l.held.size(), l.leftovers.size(), missing);
        h.assertTrue(missing == 0, "no block lost: " + missing + " of " + blocks);
        h.assertTrue(!l.leftovers.isEmpty(), "the blocks of the plant gone from the index fall to the others");
        h.assertTrue(draws + l.leftovers.size() <= blocks * 1.3, "about one draw per block: " + (draws + l.leftovers.size()) + " for " + blocks);
        h.succeed();
    }

    // ------------------------------------------------------------------ moss

    /**
     * A 3 x 3 x 3 cube of Java moss on stone: only its middle block and the middle of its bottom layer (stone below) are hidden; a moss
     * block in a stone pit under more moss is hidden, the one on top of it is seen.
     */
    @GameTest(template = EMPTY, batch = "bettacraft_m801_moss", timeoutTicks = 60)
    public static void mossCoverKeepsVisibleMoss(GameTestHelper h) {
        BlockState moss = InteriorPlants.state(PlantSpecies.JAVA_MOSS, PlantPart.MOSS, 0);
        for (int x = 3; x <= 7; x++) for (int z = 3; z <= 7; z++) h.setBlock(new BlockPos(x, 1, z), Blocks.STONE.defaultBlockState());
        for (int x = 4; x <= 6; x++) for (int y = 2; y <= 4; y++) for (int z = 4; z <= 6; z++) h.setBlock(new BlockPos(x, y, z), moss);
        // a moss block in a stone pit: stone on four sides and below, moss above (hidden too)
        BlockPos base = new BlockPos(10, 2, 10);
        for (int x = 9; x <= 11; x++) for (int z = 9; z <= 11; z++) for (int y = 1; y <= 2; y++) h.setBlock(new BlockPos(x, y, z), Blocks.STONE.defaultBlockState());
        h.setBlock(base, moss);
        h.setBlock(base.above(), moss);
        MossCover.Source src = (x, y, z) -> h.getLevel().getBlockState(new BlockPos(x, y, z));
        int hidden = 0, seen = 0;
        for (int x = 4; x <= 6; x++)
            for (int y = 2; y <= 4; y++)
                for (int z = 4; z <= 6; z++) {
                    BlockPos p = h.absolutePos(new BlockPos(x, y, z));
                    boolean cov = MossCover.covered(src, p.getX(), p.getY(), p.getZ());
                    boolean middle = x == 5 && z == 5 && (y == 3 || y == 2);
                    h.assertTrue(cov == middle, (middle ? "a middle block is hidden" : "an outer block is seen") + " at " + x + " " + y + " " + z);
                    if (cov) hidden++;
                    else seen++;
                }
        BlockPos pit = h.absolutePos(base), top = h.absolutePos(base.above());
        h.assertTrue(MossCover.covered(src, pit.getX(), pit.getY(), pit.getZ()), "the moss in the pit under more moss is hidden");
        h.assertTrue(!MossCover.covered(src, top.getX(), top.getY(), top.getZ()), "the moss on top of it is seen");
        h.assertTrue(MossCover.applies(PlantSpecies.JAVA_MOSS) && !MossCover.applies(PlantSpecies.VALLISNERIA), "only the mosses");
        LOGGER.info("[gametest] M80.1 moss cube: {} hidden, {} seen", hidden, seen);
        h.succeed();
    }
}
