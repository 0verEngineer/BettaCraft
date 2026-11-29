package org.overengineer.bettacraft.gametest;

import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import org.overengineer.bettacraft.gametest.framework.GameTest;
import org.overengineer.bettacraft.gametest.framework.GameTestFailure;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import org.overengineer.bettacraft.gametest.framework.GameTestHolder;
import org.overengineer.bettacraft.gametest.framework.PrefixGameTestTemplate;
import org.overengineer.bettacraft.BettaCraft;
import org.overengineer.bettacraft.config.Feature;
import org.overengineer.bettacraft.config.Features;
import org.overengineer.bettacraft.plants.InteriorPlants;
import org.overengineer.bettacraft.plants.PlantSpecies;
import org.overengineer.bettacraft.plants.wild.WildPlantBlock;
import org.overengineer.bettacraft.plants.wild.WildPlantFeature;
import org.overengineer.bettacraft.pond.Ponds;
import org.overengineer.bettacraft.pond.plants.PondAquaticPlants;
import org.overengineer.bettacraft.pond.plants.PondPlant;
import org.overengineer.bettacraft.pond.plants.PondPlantBlock;
import org.overengineer.bettacraft.pond.plants.PondPlantLife;
import org.overengineer.bettacraft.pond.plants.PondTallPlantBlock;
import org.overengineer.bettacraft.reef.WildCoralBlock;
import org.overengineer.bettacraft.registry.ModBlocks;
import org.overengineer.bettacraft.registry.ModItems;
import org.overengineer.bettacraft.registry.ModTags;

/**
 * M71 part C: the pond plants and our aquarium plants and corals in ponds. Until the pond pump (part A) registers real ponds the
 * tests build small pools and register a fake working pond over their water ({@link Ponds#register}): the placement rules of the
 * four forms (depth, soil, wet bank), growth and spreading only in a registered pond (not in the same pool without one), salt
 * refused, the aquarium plant planted into pond water grows there and is refused outside, corals only in salt ponds, the wild
 * groups of the world generation, and each switch off. Random ticks are driven by hand with fixed seeds and light.
 */
@GameTestHolder(BettaCraft.MOD_ID)
@PrefixGameTestTemplate(false)
public final class PondPlantGameTests {
    private static final String EMPTY = "empty_32x10x32";

    private PondPlantGameTests() {}

    private static void check(boolean ok, String what) {
        if (!ok) throw new GameTestFailure(what);
    }

    /** A pond view with values set by hand over the water blocks of a pool. */
    static final class FakePond implements Ponds.PondView {
        final UUID id = UUID.randomUUID();
        final LongOpenHashSet water = new LongOpenHashSet();
        final BlockPos pump;
        float temp = 22;
        double salt, nitrate = 10, quality = 0.85;
        boolean frozen;
        final List<String> log = new ArrayList<>();

        FakePond(BlockPos pump) {
            this.pump = pump;
        }

        @Override public BlockPos pumpPos() { return pump; }
        @Override public UUID id() { return id; }
        @Override public float waterTemp() { return temp; }
        @Override public double salinityPpt() { return salt; }
        @Override public double nitrate() { return nitrate; }
        @Override public double waterQuality() { return quality; }
        @Override public boolean frozen() { return frozen; }
        @Override public int waterBlocks() { return water.size(); }
        @Override public boolean contains(BlockPos pos) { return water.contains(pos.asLong()); }
        @Override public void log(String key, Object... args) { log.add(key); }
    }

    /**
     * A pool of {@code size} x {@code size} water {@code depth} deep at relative (x0, 2, z0): a floor of {@code floor} at y 1,
     * dirt walls up to the water level (their top is the bank). Returns the absolute positions of its water.
     */
    static LongOpenHashSet pool(GameTestHelper h, int x0, int z0, int size, int depth, Block floor) {
        LongOpenHashSet water = new LongOpenHashSet();
        for (int x = x0 - 1; x <= x0 + size; x++) {
            for (int z = z0 - 1; z <= z0 + size; z++) {
                boolean inside = x >= x0 && x < x0 + size && z >= z0 && z < z0 + size;
                h.setBlock(new BlockPos(x, 1, z), inside ? floor.defaultBlockState() : Blocks.DIRT.defaultBlockState());
                for (int y = 2; y < 2 + depth; y++) {
                    BlockPos p = new BlockPos(x, y, z);
                    h.setBlock(p, inside ? Blocks.WATER.defaultBlockState() : Blocks.DIRT.defaultBlockState());
                    if (inside) water.add(h.absolutePos(p).asLong());
                }
            }
        }
        return water;
    }

    static FakePond register(GameTestHelper h, LongOpenHashSet water) {
        FakePond p = new FakePond(h.absolutePos(new BlockPos(0, 2, 0)));
        p.water.addAll(water);
        Ponds.register(h.getLevel(), p, water);
        return p;
    }

    static Block block(PondPlant p) {
        return ModBlocks.POND_PLANTS.get(p).get();
    }

    static void place(GameTestHelper h, PondPlant p, BlockPos abs, int age) {
        ((PondPlantBlock) block(p)).place(h.getLevel(), abs, age, 3);
    }

    /** Random ticks with full light until something changed {@code times} times (or {@code max} ticks). Returns the changes. */
    static int tick(ServerLevel level, BlockPos root, int max, int light, long seed) {
        RandomSource r = RandomSource.create(seed);
        int changes = 0;
        for (int i = 0; i < max; i++) if (PondPlantLife.step(level, root, level.getBlockState(root), r, light)) changes++;
        return changes;
    }

    static int count(ServerLevel level, BlockPos centre, Block block, int radius) {
        int n = 0;
        for (BlockPos q : BlockPos.betweenClosed(centre.offset(-radius, -1, -radius), centre.offset(radius, 2, radius))) {
            BlockState s = level.getBlockState(q);
            if (s.is(block) && (!(s.getBlock() instanceof PondTallPlantBlock) || s.getValue(PondTallPlantBlock.HALF) == DoubleBlockHalf.LOWER)) n++;
        }
        return n;
    }

    static ItemStack use(GameTestHelper h, ServerPlayer sp, ItemStack stack, BlockPos absClicked, Direction face) {
        sp.setItemInHand(InteractionHand.MAIN_HAND, stack);
        stack.useOn(new UseOnContext(sp, InteractionHand.MAIN_HAND, new BlockHitResult(Vec3.atCenterOf(absClicked), face, absClicked, false)));
        return stack;
    }

    private static Map<Feature, Boolean> off(Feature... features) {
        Map<Feature, Boolean> saved = new EnumMap<>(Feature.class);
        for (Feature f : features) {
            saved.put(f, Features.own(f));
            Features.set(f, false);
        }
        return saved;
    }

    // ------------------------------------------------------------------ placement

    /** The rule of each form: depth, soil, the wet bank; a tall plant takes two blocks with its foot waterlogged and leaves the water when broken. */
    @GameTest(template = EMPTY, batch = "bettacraft_pondplant", timeoutTicks = 100)
    public static void placementRulesOfTheForms(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        pool(h, 2, 2, 5, 1, Blocks.DIRT);   // shallow: water at y 2, bank on the walls at y 3
        pool(h, 10, 2, 5, 3, Blocks.DIRT);  // 3 deep: water y 2..4
        pool(h, 18, 2, 5, 5, Blocks.MUD);   // 5 deep: water y 2..6
        pool(h, 10, 10, 3, 2, Blocks.STONE); // stone floor
        BlockPos shallow = h.absolutePos(new BlockPos(4, 2, 4)), bank = h.absolutePos(new BlockPos(1, 3, 4));
        h.setBlock(new BlockPos(26, 1, 26), Blocks.DIRT.defaultBlockState());
        BlockPos dry = h.absolutePos(new BlockPos(26, 2, 26));
        check(PondPlantLife.shapeProblem(level, shallow, PondPlant.CATTAIL) == null, "cattail in shallow water");
        check(PondPlantLife.shapeProblem(level, shallow, PondPlant.SACRED_LOTUS) == null, "lotus in shallow water");
        check(PondPlantLife.shapeProblem(level, bank, PondPlant.CATTAIL) == null, "cattail on the wet bank");
        check("needs_water".equals(PondPlantLife.shapeProblem(level, bank, PondPlant.SACRED_LOTUS)), "the lotus only in water");
        check(PondPlantLife.shapeProblem(level, bank, PondPlant.MARSH_MARIGOLD) == null, "marsh marigold on the bank");
        check(PondPlantLife.shapeProblem(level, shallow, PondPlant.MARSH_MARIGOLD) == null, "marsh marigold in the shallowest water");
        check("needs_wet_bank".equals(PondPlantLife.shapeProblem(level, dry, PondPlant.CATTAIL)), "no cattail on dry land: "
                + PondPlantLife.shapeProblem(level, dry, PondPlant.CATTAIL));
        check("too_deep".equals(PondPlantLife.shapeProblem(level, h.absolutePos(new BlockPos(12, 2, 4)), PondPlant.CATTAIL)), "no cattail in 3 deep water");
        // floating: on the surface (the block above the water), the depth of the water under it
        check(PondPlantLife.shapeProblem(level, h.absolutePos(new BlockPos(12, 5, 4)), PondPlant.WATER_LILY_WHITE) == null, "lily on 3 deep water");
        check("too_deep".equals(PondPlantLife.shapeProblem(level, h.absolutePos(new BlockPos(20, 7, 4)), PondPlant.WATER_LILY_WHITE)), "no lily on 5 deep water");
        check(PondPlantLife.shapeProblem(level, h.absolutePos(new BlockPos(20, 7, 4)), PondPlant.YELLOW_POND_LILY) == null, "the yellow pond lily on 5 deep water");
        check("needs_water".equals(PondPlantLife.shapeProblem(level, bank, PondPlant.WATER_LILY_WHITE)), "no lily on land");
        // submerged: on the bottom under water of its depth, on soil
        check(PondPlantLife.shapeProblem(level, h.absolutePos(new BlockPos(12, 2, 4)), PondPlant.WATER_SOLDIER) == null, "water soldier 3 deep");
        check("too_deep".equals(PondPlantLife.shapeProblem(level, h.absolutePos(new BlockPos(20, 2, 4)), PondPlant.WATER_SOLDIER)), "water soldier not 5 deep");
        check("needs_soil".equals(PondPlantLife.shapeProblem(level, h.absolutePos(new BlockPos(11, 2, 11)), PondPlant.WATER_SOLDIER)), "not on stone");
        // the item: a cattail on the floor of the shallow water, both halves, the foot waterlogged
        ServerPlayer sp = MockPlayers.serverPlayer(h);
        sp.gameMode.changeGameModeForPlayer(GameType.SURVIVAL);
        ItemStack st = use(h, sp, new ItemStack(ModItems.POND_PLANTS.get(PondPlant.CATTAIL).get(), 2), shallow.below(), Direction.UP);
        BlockState lower = level.getBlockState(shallow), upper = level.getBlockState(shallow.above());
        check(lower.is(block(PondPlant.CATTAIL)) && lower.getValue(PondTallPlantBlock.WATERLOGGED) && lower.getValue(PondTallPlantBlock.HALF) == DoubleBlockHalf.LOWER,
                "the foot in the water: " + lower);
        check(upper.is(block(PondPlant.CATTAIL)) && upper.getValue(PondTallPlantBlock.HALF) == DoubleBlockHalf.UPPER && !upper.getValue(PondTallPlantBlock.WATERLOGGED),
                "the top in the air: " + upper);
        check(st.getCount() == 1, "one used");
        // into 3 deep water: refused
        use(h, sp, st, h.absolutePos(new BlockPos(12, 1, 4)), Direction.UP);
        check(level.getBlockState(h.absolutePos(new BlockPos(12, 2, 4))).is(Blocks.WATER) && st.getCount() == 1, "no cattail in deep water");
        // the top broken: the foot goes, its water stays; it gives the plant
        var drops = Block.getDrops(upper, level, shallow.above(), null, null, ItemStack.EMPTY);
        check(drops.size() == 1 && drops.getFirst().is(ModItems.POND_PLANTS.get(PondPlant.CATTAIL).get()), "the plant back: " + drops);
        level.destroyBlock(shallow.above(), false);
        check(level.getBlockState(shallow).is(Blocks.WATER) && level.getFluidState(shallow).isSource(), "the water stays: " + level.getBlockState(shallow));
        sp.discard();
        h.succeed();
    }

    // ------------------------------------------------------------------ growth

    /** In a registered pond a young cattail grows to flowering and spreads; in the same pool without a pond nothing happens; no light, ice: rest. */
    @GameTest(template = EMPTY, batch = "bettacraft_pondplant", timeoutTicks = 100)
    public static void pondPlantsGrowOnlyInAPond(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        FakePond pond = register(h, pool(h, 2, 2, 7, 1, Blocks.DIRT));
        pool(h, 14, 2, 7, 1, Blocks.DIRT);
        try {
            BlockPos in = h.absolutePos(new BlockPos(5, 2, 5)), out = h.absolutePos(new BlockPos(17, 2, 5));
            place(h, PondPlant.CATTAIL, in, 0);
            place(h, PondPlant.CATTAIL, out, 0);
            check(level.getBlockState(in).getValue(PondTallPlantBlock.WATERLOGGED), "waterlogged foot");
            check(Ponds.at(level, in) == pond, "the fake pond is the pond of the water");
            check(tick(level, out, 3000, 15, 11) == 0 && level.getBlockState(out).getValue(PondPlantBlock.AGE) == 0, "no growth outside a pond");
            check(count(level, out, block(PondPlant.CATTAIL), 3) == 1, "no spreading outside a pond");
            // no light, ice: it rests
            check(tick(level, in, 2000, 0, 12) == 0, "no growth in the dark");
            pond.frozen = true;
            check(tick(level, in, 2000, 15, 13) == 0, "no growth under ice");
            pond.frozen = false;
            pond.temp = 0;
            check(tick(level, in, 2000, 15, 14) == 0, "no growth in ice-cold water");
            pond.temp = 20;
            tick(level, in, 3000, 15, 15);
            BlockState s = level.getBlockState(in);
            check(s.getValue(PondPlantBlock.AGE) == 2 && level.getBlockState(in.above()).getValue(PondPlantBlock.AGE) == 2, "grown and flowering: " + s);
            int n = count(level, in, block(PondPlant.CATTAIL), 3);
            check(n >= 3, "it spread in the pond: " + n);
            // a bank plant grows by the pond water next to it, a floating one on the pond
            BlockPos bank = h.absolutePos(new BlockPos(1, 3, 5));
            place(h, PondPlant.MARSH_MARIGOLD, bank, 0);
            check(!level.getBlockState(bank).getValue(org.overengineer.bettacraft.pond.plants.PondLowPlantBlock.WATERLOGGED), "on the dry bank");
            check(PondPlantLife.pondOf(level, bank, PondPlant.MARSH_MARIGOLD) == pond, "the bank belongs to the pond");
            check(tick(level, bank, 3000, 15, 16) >= 2, "the marsh marigold grows on the bank");
            h.succeed();
        } finally {
            Ponds.unregister(level, pond.id());
        }
    }

    /** A floating lily and a submerged plant grow on and in the pond (a deeper pool). */
    @GameTest(template = EMPTY, batch = "bettacraft_pondplant", timeoutTicks = 100)
    public static void floatingAndSubmergedGrowInAPond(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        FakePond pond = register(h, pool(h, 2, 2, 7, 3, Blocks.DIRT));
        try {
            BlockPos lily = h.absolutePos(new BlockPos(5, 5, 5)), soldier = h.absolutePos(new BlockPos(4, 2, 4));
            place(h, PondPlant.WATER_LILY_PINK, lily, 0);
            place(h, PondPlant.WATER_SOLDIER, soldier, 0);
            check(level.getFluidState(soldier).isSource(), "the water soldier is waterlogged");
            tick(level, lily, 3000, 15, 21);
            tick(level, soldier, 3000, 15, 22);
            check(level.getBlockState(lily).getValue(PondPlantBlock.AGE) == 2, "the lily flowers");
            check(count(level, lily, block(PondPlant.WATER_LILY_PINK), 3) >= 2, "the lily spread");
            check(level.getBlockState(soldier).getValue(PondPlantBlock.AGE) == 2, "the water soldier grew");
            // bone meal on a flowering one: a second plant (anywhere, also outside a pond)
            level.getBlockState(lily).getBlock();
            ((net.minecraft.world.level.block.BonemealableBlock) block(PondPlant.WATER_LILY_PINK)).performBonemeal(level, RandomSource.create(1), lily, level.getBlockState(lily), net.minecraft.world.level.block.BonemealSource.INTERACTION);
            var items = level.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class, new net.minecraft.world.phys.AABB(lily).inflate(2));
            check(items.size() == 1 && items.getFirst().getItem().is(ModItems.POND_PLANTS.get(PondPlant.WATER_LILY_PINK).get()), "bone meal gave a lily: " + items);
            items.forEach(net.minecraft.world.entity.Entity::discard);
            h.succeed();
        } finally {
            Ponds.unregister(level, pond.id());
        }
    }

    /** A fresh-water plant refuses a salt pond: not planted, no growth; the reed bears brackish water. */
    @GameTest(template = EMPTY, batch = "bettacraft_pondplant", timeoutTicks = 100)
    public static void freshWaterPlantsRefuseSaltPonds(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        FakePond pond = register(h, pool(h, 2, 2, 7, 1, Blocks.DIRT));
        pond.salt = 10;
        try {
            BlockPos at = h.absolutePos(new BlockPos(5, 2, 5));
            check("salt".equals(PondPlantLife.placeProblem(level, at, PondPlant.CATTAIL)), "cattail (8 ppt) refuses 10 ppt");
            check(PondPlantLife.placeProblem(level, at, PondPlant.COMMON_REED) == null, "the reed (15 ppt) bears it");
            ServerPlayer sp = MockPlayers.serverPlayer(h);
            sp.gameMode.changeGameModeForPlayer(GameType.SURVIVAL);
            ItemStack st = use(h, sp, new ItemStack(ModItems.POND_PLANTS.get(PondPlant.CATTAIL).get()), at.below(), Direction.UP);
            check(level.getBlockState(at).is(Blocks.WATER) && st.getCount() == 1, "the item is refused");
            sp.discard();
            place(h, PondPlant.CATTAIL, at, 0);
            check(tick(level, at, 3000, 15, 31) == 0, "no growth in salt water");
            BlockPos reed = h.absolutePos(new BlockPos(3, 2, 3));
            place(h, PondPlant.COMMON_REED, reed, 0);
            check(tick(level, reed, 3000, 15, 32) >= 2, "the reed grows");
            h.succeed();
        } finally {
            Ponds.unregister(level, pond.id());
        }
    }

    // ------------------------------------------------------------------ our aquarium plants and corals

    /** Vallisneria planted into pond water grows to its full look and spreads; refused outside a pond and in a salt pond. */
    @GameTest(template = EMPTY, batch = "bettacraft_pondplant", timeoutTicks = 100)
    public static void aquariumPlantsGrowInPonds(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        FakePond pond = register(h, pool(h, 2, 2, 7, 2, Blocks.SAND));
        pool(h, 14, 2, 7, 2, Blocks.SAND);
        FakePond salt = register(h, pool(h, 2, 14, 7, 2, Blocks.SAND));
        salt.salt = 35;
        salt.temp = 26;
        ServerPlayer sp = MockPlayers.serverPlayer(h);
        sp.gameMode.changeGameModeForPlayer(GameType.SURVIVAL);
        try {
            BlockPos at = h.absolutePos(new BlockPos(5, 2, 5));
            ItemStack vall = use(h, sp, InteriorPlants.item(PlantSpecies.VALLISNERIA, 0).copyWithCount(2), at.below(), Direction.UP);
            BlockState s = level.getBlockState(at);
            check(s.getBlock() instanceof WildPlantBlock b && b.species(s) == PlantSpecies.VALLISNERIA && s.getValue(WildPlantBlock.PLANTED)
                    && s.getValue(WildPlantBlock.TRIMMED) && s.getValue(WildPlantBlock.WATERLOGGED), "planted as a small plant: " + s);
            check(vall.getCount() == 1, "the cutting was used");
            check(pond.log.contains("log.bettacraft.pond_plant.planted"), "the pond log: " + pond.log);
            check(s.isRandomlyTicking(), "it ticks");
            RandomSource r = RandomSource.create(41);
            int changes = 0;
            for (int i = 0; i < 6000; i++) {
                BlockState now = level.getBlockState(at);
                if (PondAquaticPlants.step(level, at, now, r, 15)) changes++;
            }
            check(!level.getBlockState(at).getValue(WildPlantBlock.TRIMMED), "grown to its full look");
            int n = 0;
            for (BlockPos q : BlockPos.betweenClosed(at.offset(-2, -1, -2), at.offset(2, 1, 2))) {
                BlockState o = level.getBlockState(q);
                if (o.getBlock() instanceof WildPlantBlock && o.getValue(WildPlantBlock.PLANTED)) n++;
            }
            check(n >= 2, "it spread: " + n + " (" + changes + " changes)");
            var back = Block.getDrops(level.getBlockState(at), level, at, null, null, ItemStack.EMPTY);
            check(back.size() == 1 && back.getFirst().is(ModItems.AQUATIC_PLANTS.get(PlantSpecies.VALLISNERIA).get()), "the plant back: " + back);
            // outside a pond: refused as before
            BlockPos outside = h.absolutePos(new BlockPos(17, 2, 5));
            use(h, sp, vall, outside.below(), Direction.UP);
            check(level.getBlockState(outside).is(Blocks.WATER) && vall.getCount() == 1, "refused outside a pond");
            // a fresh-water plant refuses the salt pond, a coral refuses the fresh one and lives in the salt one
            BlockPos saltAt = h.absolutePos(new BlockPos(5, 2, 17));
            use(h, sp, vall, saltAt.below(), Direction.UP);
            check(level.getBlockState(saltAt).is(Blocks.WATER) && vall.getCount() == 1, "no Vallisneria in salt water");
            ItemStack coral = InteriorPlants.item(PlantSpecies.ZOANTHUS, 0).copyWithCount(2);
            use(h, sp, coral, h.absolutePos(new BlockPos(3, 1, 3)), Direction.UP);
            check(level.getBlockState(h.absolutePos(new BlockPos(3, 2, 3))).is(Blocks.WATER) && coral.getCount() == 2, "no coral in fresh water");
            use(h, sp, coral, saltAt.below(), Direction.UP);
            BlockState c = level.getBlockState(saltAt);
            check(c.getBlock() instanceof WildCoralBlock w && w.species() == PlantSpecies.ZOANTHUS && c.getValue(WildCoralBlock.PLANTED) && c.getValue(WildCoralBlock.TRIMMED),
                    "a coral in the salt pond: " + c);
            RandomSource r2 = RandomSource.create(42);
            for (int i = 0; i < 6000 && level.getBlockState(saltAt).getValue(WildCoralBlock.TRIMMED); i++) PondAquaticPlants.step(level, saltAt, level.getBlockState(saltAt), r2, 15);
            check(!level.getBlockState(saltAt).getValue(WildCoralBlock.TRIMMED), "the coral grew");
            h.succeed();
        } finally {
            sp.discard();
            Ponds.unregister(level, pond.id());
            Ponds.unregister(level, salt.id());
        }
    }

    // ------------------------------------------------------------------ world generation and tags

    /** The wild group puts cattails into shallow water and on the bank; every pond plant block counts as a plant of a pond. */
    @GameTest(template = EMPTY, batch = "bettacraft_pondplant", timeoutTicks = 100)
    public static void wildGroupsAndTheTag(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        pool(h, 4, 4, 9, 1, Blocks.DIRT);
        boolean placed = WildPlantFeature.placePond(level, h.absolutePos(new BlockPos(8, 2, 8)), RandomSource.create(5), PondPlant.CATTAIL);
        int n = count(level, h.absolutePos(new BlockPos(8, 2, 8)), block(PondPlant.CATTAIL), 7);
        BlockPos c = h.absolutePos(new BlockPos(8, 2, 8));
        check(placed && n >= 2, "a wild group of cattails: " + n + " (surface at y " + level.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.WORLD_SURFACE, c.getX(), c.getZ())
                + ", water at " + c.getY() + ", " + PondPlantLife.shapeProblem(level, c, PondPlant.CATTAIL) + ")");
        for (PondPlant p : PondPlant.values()) check(block(p).defaultBlockState().is(ModTags.POND_PLANTS), p.id() + " in #bettacraft:pond_plants");
        check(Blocks.LILY_PAD.defaultBlockState().is(ModTags.POND_PLANTS), "the lily pad counts too");
        h.succeed();
    }

    // ------------------------------------------------------------------ switches

    /** ponds.pondPlants off: they stay but do not grow; ponds.aquaticPlants off: the item is refused in a pond, a planted one rests. */
    @GameTest(template = EMPTY, batch = "bettacraft_pondplant_switches", timeoutTicks = 100)
    public static void pondPlantSwitchesOff(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        FakePond pond = register(h, pool(h, 2, 2, 7, 2, Blocks.SAND));
        ServerPlayer sp = MockPlayers.serverPlayer(h);
        sp.gameMode.changeGameModeForPlayer(GameType.SURVIVAL);
        Map<Feature, Boolean> saved = off(Feature.POND_PLANTS);
        try {
            BlockPos lily = h.absolutePos(new BlockPos(5, 4, 5));
            place(h, PondPlant.WATER_LILY_WHITE, lily, 0);
            check(level.getBlockState(lily).is(block(PondPlant.WATER_LILY_WHITE)), "still placeable as decoration");
            check(tick(level, lily, 3000, 15, 51) == 0, "pondPlants off: no growth");
            saved.forEach(Features::set);
            saved = off(Feature.POND_AQUATIC_PLANTS);
            check(tick(level, lily, 3000, 15, 52) >= 2, "pondPlants on again: it grows");
            BlockPos at = h.absolutePos(new BlockPos(3, 2, 3));
            ItemStack vall = use(h, sp, InteriorPlants.item(PlantSpecies.VALLISNERIA, 0).copyWithCount(1), at.below(), Direction.UP);
            check(level.getBlockState(at).is(Blocks.WATER) && vall.getCount() == 1, "aquaticPlants off: refused in a pond");
            level.setBlock(at, PondAquaticPlants.state(PlantSpecies.VALLISNERIA, true), 3);
            RandomSource r = RandomSource.create(53);
            for (int i = 0; i < 4000; i++) PondAquaticPlants.step(level, at, level.getBlockState(at), r, 15);
            check(level.getBlockState(at).getValue(WildPlantBlock.TRIMMED), "aquaticPlants off: a planted one rests");
            saved.forEach(Features::set);
            saved = Map.of();
            for (int i = 0; i < 6000 && level.getBlockState(at).getValue(WildPlantBlock.TRIMMED); i++) PondAquaticPlants.step(level, at, level.getBlockState(at), r, 15);
            check(!level.getBlockState(at).getValue(WildPlantBlock.TRIMMED), "on again: it grows");
            h.succeed();
        } finally {
            saved.forEach(Features::set);
            sp.discard();
            Ponds.unregister(level, pond.id());
        }
    }
}
