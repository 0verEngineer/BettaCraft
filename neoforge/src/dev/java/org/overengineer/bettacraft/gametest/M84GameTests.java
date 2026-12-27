package org.overengineer.bettacraft.gametest;

import java.util.List;
import net.minecraft.core.BlockPos;
import org.overengineer.bettacraft.gametest.framework.GameTest;
import org.overengineer.bettacraft.gametest.framework.GameTestFailure;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.overengineer.bettacraft.gametest.framework.GameTestHolder;
import org.overengineer.bettacraft.gametest.framework.PrefixGameTestTemplate;
import org.overengineer.bettacraft.BettaCraft;
import org.overengineer.bettacraft.aquarist.AquaristEntity;
import org.overengineer.bettacraft.aquarist.AquaristFood;
import org.overengineer.bettacraft.aquarist.AquaristTask;
import org.overengineer.bettacraft.aquarist.AquaristWork;
import org.overengineer.bettacraft.config.Feature;
import org.overengineer.bettacraft.config.Features;
import org.overengineer.bettacraft.entity.betta.BettaEntity;
import org.overengineer.bettacraft.entity.betta.LifeStage;
import org.overengineer.bettacraft.entity.tankmate.TankmateEntity;
import org.overengineer.bettacraft.food.CultureJarsBlockEntity;
import org.overengineer.bettacraft.food.CultureTubBlockEntity;
import org.overengineer.bettacraft.food.FoodBenchBlock;
import org.overengineer.bettacraft.food.FoodMakerBlockEntity;
import org.overengineer.bettacraft.food.FoodSize;
import org.overengineer.bettacraft.platform.item.IItemHandler;
import org.overengineer.bettacraft.registry.ModBlocks;
import org.overengineer.bettacraft.registry.ModItems;
import org.overengineer.bettacraft.registry.ModTags;
import org.overengineer.bettacraft.tank.TankBlockEntity;
import org.overengineer.bettacraft.tank.TankCare;
import org.overengineer.bettacraft.tankmates.TankmateBreeding;
import org.overengineer.bettacraft.tankmates.TankmateGenes;
import org.overengineer.bettacraft.tankmates.TankmateSpecies;

/**
 * M84: food sizes (F4 b), the granule protein (F5), the hired aquarist's bags (F3) and his food task at the food bench (F2), each
 * feature switch off. The larva tub without bottles (F7) is {@code FoodBottleGameTests.larvaTubWorksWithoutBottles}.
 */
@GameTestHolder(BettaCraft.MOD_ID)
@PrefixGameTestTemplate(false)
public final class M84GameTests {
    private static final String EMPTY = "empty_32x10x32";

    private M84GameTests() {}

    private static void check(boolean ok, String what) {
        if (!ok) throw new GameTestFailure(what);
    }

    private static void switchOff(GameTestHelper h, Feature f) {
        boolean was = Features.own(f);
        Features.set(f, false);
        TestGuards.atEnd(h, () -> Features.set(f, was));
    }

    // ------------------------------------------------------------------ F4 b, F5: food sizes, granules

    /** The finest food does not feed a big fish (a stingray) but a betta; with the switch off it feeds both. */
    @GameTest(template = EMPTY, batch = "bettacraft_m84_sizes", timeoutTicks = 200)
    public static void tinyFoodDoesNotFeedBigFish(GameTestHelper h) {
        HiredAquaristGameTests.floor(h);
        ServerPlayer sp = HiredAquaristGameTests.player(h);
        try {
            TankBlockEntity c = HiredAquaristGameTests.tank(h, 4, 4, sp.getUUID());
            BettaEntity betta = HiredAquaristGameTests.betta(h, c, 8401);
            TankmateEntity ray = TankmateBreeding.spawn(h.getLevel(), c, TankmateSpecies.MOTORO_STINGRAY, TankmateGenes.wild(TankmateSpecies.MOTORO_STINGRAY),
                    true, LifeStage.ADULT, 0, h.absoluteVec(new net.minecraft.world.phys.Vec3(5, 1.2, 5)));
            check(ray != null && ray.species().large() != null, "a big fish in the tank");
            ItemStack infusoria = new ItemStack(ModItems.INFUSORIA.get());
            check(FoodSize.of(infusoria) == FoodSize.Size.TINY, "infusoria are tiny food");
            check(FoodSize.fits(betta, infusoria) && !FoodSize.fits(ray, infusoria), "tiny food fits the betta, not the stingray");
            check(FoodSize.of(new ItemStack(ModItems.BETTA_PELLETS.get())) == FoodSize.Size.NORMAL, "pellets are normal food");
            betta.health().feedPoorly(2);
            ray.health().feedPoorly(2);
            TankCare.feed(h.getLevel(), c, new ItemStack(ModItems.INFUSORIA.get(), 8), 8);
            check(ray.health().daysSinceFed() > 1.9, "the stingray did not: " + ray.health().daysSinceFed());
            // switched off: every food fits every animal of its diet
            switchOff(h, Feature.FOOD_SIZES);
            check(FoodSize.fits(ray, infusoria), "off: tiny food fits the stingray");
            h.succeed();
        } finally {
            HiredAquaristGameTests.cleanup(h, sp.getUUID());
        }
    }

    /** Fish of Thieves' earthworms are large food: a betta does not take them, the tags hold them (with the mod only). */
    @GameTest(template = EMPTY, batch = "bettacraft_m84_worms", timeoutTicks = 100)
    public static void wormsAreLargeFood(GameTestHelper h) {
        if (!TestGuards.needs(h, "fishofthieves")) return;
        var item = net.minecraft.core.registries.BuiltInRegistries.ITEM.getValue(net.minecraft.resources.Identifier.fromNamespaceAndPath("fishofthieves", "earthworms"));
        ItemStack worm = new ItemStack(item);
        check(worm.is(ModTags.WORMS) && worm.is(ModTags.FOOD_SIZE_LARGE) && worm.is(ModTags.GRANULE_PROTEIN) && worm.is(ModTags.LARVA_TUB_FOOD), "earthworms in the tags");
        ItemStack grubs = new ItemStack(net.minecraft.core.registries.BuiltInRegistries.ITEM.getValue(net.minecraft.resources.Identifier.fromNamespaceAndPath("fishofthieves", "grubs")));
        check(grubs.is(ModTags.LIVE_FOOD) && grubs.is(ModTags.WORMS), "grubs are live food and worms");
        h.succeed();
    }

    /** F5: the granules take any protein: a raw cod or mosquito larvae instead of the spider eye. */
    @GameTest(template = EMPTY, batch = "bettacraft_m84_granules", timeoutTicks = 100)
    public static void granulesTakeAnyProtein(GameTestHelper h) {
        var rm = h.getLevel().recipeAccess();
        var r = rm.byKey(net.minecraft.resources.ResourceKey.create(net.minecraft.core.registries.Registries.RECIPE, BettaCraft.id("food_maker/food_granules"))).orElseThrow(() -> new GameTestFailure("no granule recipe"));
        var recipe = (org.overengineer.bettacraft.food.FoodMakerRecipe) r.value();
        for (var protein : List.of(Items.SPIDER_EYE, Items.COD, ModItems.MOSQUITO_LARVAE.get())) {
            List<ItemStack> in = List.of(new ItemStack(protein), new ItemStack(Items.WHEAT, 2), new ItemStack(Items.DRIED_KELP), ItemStack.EMPTY);
            check(recipe.take(in) != null, "granules from " + protein);
        }
        h.succeed();
    }

    // ------------------------------------------------------------------ F3: bags

    /** Without empty bags in his bag and chest he does not plan a trip and says so; with bags in the chest he fetches them first. */
    @GameTest(template = EMPTY, batch = "bettacraft_m84_bags", timeoutTicks = 200)
    public static void aquaristNeedsBagsForTheYoung(GameTestHelper h) {
        HiredAquaristGameTests.floor(h);
        HiredAquaristGameTests.home(h);
        ServerPlayer sp = HiredAquaristGameTests.player(h);
        try {
            TankBlockEntity from = HiredAquaristGameTests.tank(h, 10, 4, sp.getUUID()), rear = HiredAquaristGameTests.tank(h, 10, 12, sp.getUUID());
            BettaEntity young = HiredAquaristGameTests.betta(h, from, 8411);
            young.setBettaData(young.getBettaData().withStage(LifeStage.JUVENILE));
            HiredAquaristGameTests.betta(h, from, 8412);
            AquaristEntity npc = HiredAquaristGameTests.npc(h, sp);
            for (int i = 0; i < npc.bag().getSlots(); i++) npc.bag().setStackInSlot(i, ItemStack.EMPTY); // no bags at all
            npc.setRearingTank(rear.getTank().id());
            check(npc.planNow(h.getLevel()).stream().noneMatch(j -> j.kind() == AquaristWork.Kind.TAKE_YOUNG), "no bags: no trip");
            check(npc.complaints().contains("no_bags"), "he says he has no bags: " + npc.complaints());
            IItemHandler chest = HiredAquaristGameTests.chest(h);
            HiredAquaristGameTests.put(chest, new ItemStack(ModItems.FISH_BAG.get(), 3));
            var plan = npc.planNow(h.getLevel());
            check(plan.stream().anyMatch(j -> j.kind() == AquaristWork.Kind.FETCH_BAGS) && plan.stream().anyMatch(j -> j.kind() == AquaristWork.Kind.TAKE_YOUNG),
                    "bags in the chest: fetch them, then the trip: " + plan);
            AquaristWork.perform(h.getLevel(), npc, new AquaristWork.Job(AquaristWork.Kind.FETCH_BAGS, null));
            check(HiredAquaristGameTests.count(chest, ModItems.FISH_BAG.get()) == 0, "the bags left the chest");
            HiredAquaristGameTests.run(h, npc, AquaristWork.Kind.TAKE_YOUNG, from);
            check(npc.carriedAnimals().size() == 1 && npc.usedContainers().size() == 1, "one young in one of his bags");
            HiredAquaristGameTests.run(h, npc, AquaristWork.Kind.RELEASE_YOUNG, rear);
            check(npc.carriedAnimals().isEmpty() && npc.usedContainers().isEmpty(), "let out");
            int bags = 0;
            for (int i = 0; i < npc.bag().getSlots(); i++) if (npc.bag().getStackInSlot(i).is(ModItems.FISH_BAG.get())) bags += npc.bag().getStackInSlot(i).getCount();
            check(bags == 3, "the empty bag came back: " + bags);
            h.succeed();
        } finally {
            HiredAquaristGameTests.cleanup(h, sp.getUUID());
        }
    }

    /** Switched off: the bags come from nowhere as before (a trip without any bag). */
    @GameTest(template = EMPTY, batch = "bettacraft_m84_bags_off", timeoutTicks = 200)
    public static void aquaristBagsOff(GameTestHelper h) {
        switchOff(h, Feature.AQUARIST_BAGS);
        HiredAquaristGameTests.floor(h);
        HiredAquaristGameTests.home(h);
        ServerPlayer sp = HiredAquaristGameTests.player(h);
        try {
            TankBlockEntity from = HiredAquaristGameTests.tank(h, 10, 4, sp.getUUID()), rear = HiredAquaristGameTests.tank(h, 10, 12, sp.getUUID());
            BettaEntity young = HiredAquaristGameTests.betta(h, from, 8413);
            young.setBettaData(young.getBettaData().withStage(LifeStage.JUVENILE));
            AquaristEntity npc = HiredAquaristGameTests.npc(h, sp);
            for (int i = 0; i < npc.bag().getSlots(); i++) npc.bag().setStackInSlot(i, ItemStack.EMPTY);
            npc.setRearingTank(rear.getTank().id());
            check(npc.planNow(h.getLevel()).stream().anyMatch(j -> j.kind() == AquaristWork.Kind.TAKE_YOUNG), "off: a trip without bags");
            HiredAquaristGameTests.run(h, npc, AquaristWork.Kind.TAKE_YOUNG, from);
            check(npc.carriedAnimals().size() == 1, "off: he carries the young");
            h.succeed();
        } finally {
            HiredAquaristGameTests.cleanup(h, sp.getUUID());
        }
    }

    // ------------------------------------------------------------------ F2: the food bench

    /** Two benches side by side join (the top runs through); the group and its work area. */
    @GameTest(template = EMPTY, batch = "bettacraft_m84_bench", timeoutTicks = 100)
    public static void benchesJoinIntoOneTable(GameTestHelper h) {
        HiredAquaristGameTests.floor(h);
        BlockPos a = new BlockPos(6, 1, 6), b = a.east();
        h.setBlock(a, ModBlocks.FOOD_BENCH.get().defaultBlockState());
        h.getLevel().setBlockAndUpdate(h.absolutePos(b), ModBlocks.FOOD_BENCH.get().getStateForPlacement(
                new net.minecraft.world.item.context.DirectionalPlaceContext(h.getLevel(), h.absolutePos(b), net.minecraft.core.Direction.DOWN, ItemStack.EMPTY, net.minecraft.core.Direction.UP)));
        check(h.getBlockState(a).getValue(FoodBenchBlock.EAST) && h.getBlockState(b).getValue(FoodBenchBlock.WEST), "the benches join");
        List<BlockPos> g = FoodBenchBlock.group(h.getLevel(), h.absolutePos(a));
        check(g.size() == 2, "one table of two: " + g);
        check(FoodBenchBlock.area(h.getLevel(), g).size() == 2 + 6, "two places on top, six beside");
        h.succeed();
    }

    /** The task Food: harvest (level 1), refill and the food maker (2), new jars on the free places (3); off: nothing due. */
    @GameTest(template = EMPTY, batch = "bettacraft_m84_food", timeoutTicks = 200)
    public static void aquaristWorksTheFoodBench(GameTestHelper h) {
        HiredAquaristGameTests.floor(h);
        HiredAquaristGameTests.home(h);
        ServerPlayer sp = HiredAquaristGameTests.player(h);
        try {
            HiredAquaristGameTests.tank(h, 20, 20, sp.getUUID()); // a tank of his (he looks after something)
            BlockPos b0 = new BlockPos(8, 1, 4);
            for (int i = 0; i < 3; i++) h.setBlock(b0.east(i), ModBlocks.FOOD_BENCH.get().defaultBlockState());
            // a ripe jar on the first block, a larva tub with larvae on the second, a food maker beside the bench with food in it
            BlockPos jarAt = b0.above();
            h.setBlock(jarAt, ModBlocks.CULTURE_JARS.get().defaultBlockState());
            CultureJarsBlockEntity jars = (CultureJarsBlockEntity) h.getLevel().getBlockEntity(h.absolutePos(jarAt));
            ItemStack ripeCulture = new ItemStack(ModItems.INFUSORIA_CULTURE.get());
            ripeCulture.set(org.overengineer.bettacraft.registry.ModDataComponents.CULTURE_START.get(), h.getLevel().getGameTime() - 10_000_000L);
            check(jars.add(ripeCulture, h.getLevel().getGameTime()), "a jar");
            jars.ripen(h.getLevel());
            BlockPos tubAt = b0.east().above();
            h.setBlock(tubAt, ModBlocks.LARVA_TUB.get().defaultBlockState());
            CultureTubBlockEntity tub = (CultureTubBlockEntity) h.getLevel().getBlockEntity(h.absolutePos(tubAt));
            tub.setLarvae(3);
            BlockPos makerAt = b0.south();
            h.setBlock(makerAt, ModBlocks.FOOD_MAKER.get().defaultBlockState());
            FoodMakerBlockEntity maker = (FoodMakerBlockEntity) h.getLevel().getBlockEntity(h.absolutePos(makerAt));
            maker.items().setStackInSlot(FoodMakerBlockEntity.OUTPUT, new ItemStack(ModItems.FISH_FLAKES.get(), 5));
            IItemHandler chest = HiredAquaristGameTests.chest(h);
            HiredAquaristGameTests.put(chest, new ItemStack(Items.GLASS_BOTTLE, 8));
            HiredAquaristGameTests.put(chest, new ItemStack(Items.WHEAT, 8));
            HiredAquaristGameTests.put(chest, new ItemStack(ModItems.ROTIFER_CULTURE.get(), 2));
            AquaristEntity npc = HiredAquaristGameTests.npc(h, sp);
            for (int i = 0; i < npc.bag().getSlots(); i++) npc.bag().setStackInSlot(i, ItemStack.EMPTY);
            // level 1: harvest only
            npc.setTaskLevel(AquaristTask.FOOD, 1);
            AquaristFood.Need need = AquaristFood.due(h.getLevel(), npc);
            check(need != null && need.harvest(), "a harvest is due");
            var plan = npc.planNow(h.getLevel());
            check(plan.stream().anyMatch(j -> j.kind() == AquaristWork.Kind.FOOD_WORK), "a food round: " + plan);
            AquaristFood.Need n1 = AquaristFood.due(h.getLevel(), npc);
            AquaristWork.perform(h.getLevel(), npc, new AquaristWork.Job(AquaristWork.Kind.FETCH_FOOD_SUPPLIES, null));
            AquaristWork.perform(h.getLevel(), npc, new AquaristWork.Job(AquaristWork.Kind.FOOD_WORK, null, null, n1.bench().getFirst()));
            check(jars.isRemoved() || h.getBlockState(jarAt).isAir(), "the ripe jar was taken");
            check(tub.larvae() == 0, "the larvae were bottled: " + tub.larvae());
            check(bag(npc, ModItems.INFUSORIA.get()) == 1 && bag(npc, ModItems.MOSQUITO_LARVAE.get()) == 3, "the harvest is in his bag");
            check(!maker.items().getStackInSlot(FoodMakerBlockEntity.OUTPUT).isEmpty(), "level 1 does not touch the food maker");
            check(HiredAquaristGameTests.count(chest, ModItems.ROTIFER_CULTURE.get()) == 2, "level 1 sets up nothing");
            AquaristWork.perform(h.getLevel(), npc, new AquaristWork.Job(AquaristWork.Kind.DEPOSIT, null));
            check(HiredAquaristGameTests.count(chest, ModItems.MOSQUITO_LARVAE.get()) == 3, "the larvae in the chest");
            // level 3: the food maker's output, organic matter into the tub, jars onto the free places
            switchOff(h, Feature.AQUARIST_FOOD_MAKING); // M84.1: level 3 as in M84 (he makes nothing himself)
            npc.setTaskLevel(AquaristTask.FOOD, 3);
            AquaristFood.Need n3 = AquaristFood.due(h.getLevel(), npc);
            check(n3 != null, "level 3: work due");
            AquaristFood.fetch(h.getLevel(), npc, n3);
            AquaristWork.perform(h.getLevel(), npc, new AquaristWork.Job(AquaristWork.Kind.FOOD_WORK, null, null, n3.bench().getFirst()));
            check(maker.items().getStackInSlot(FoodMakerBlockEntity.OUTPUT).isEmpty() && bag(npc, ModItems.FISH_FLAKES.get()) == 5, "the flakes taken out");
            check(tub.ingredientUses() > 0, "organic matter in the tub");
            check(h.getLevel().getBlockEntity(h.absolutePos(jarAt)) instanceof CultureJarsBlockEntity j && j.jars().size() >= 1
                    || h.getLevel().getBlockEntity(h.absolutePos(b0.east(2).above())) instanceof CultureJarsBlockEntity, "new jars on a free place");
            // off: nothing is due
            switchOff(h, Feature.AQUARIST_FOOD);
            check(AquaristFood.due(h.getLevel(), npc) == null && !AquaristFood.on(npc), "off: no food work");
            h.succeed();
        } finally {
            HiredAquaristGameTests.cleanup(h, sp.getUUID());
        }
    }

    private static int bag(AquaristEntity npc, net.minecraft.world.item.Item item) {
        int n = 0;
        for (int i = 0; i < npc.bag().getSlots(); i++) if (npc.bag().getStackInSlot(i).is(item)) n += npc.bag().getStackInSlot(i).getCount();
        return n;
    }
}
