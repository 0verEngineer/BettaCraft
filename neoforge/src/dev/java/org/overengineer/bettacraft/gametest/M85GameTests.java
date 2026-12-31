package org.overengineer.bettacraft.gametest;

import java.util.List;
import net.minecraft.core.BlockPos;
import org.overengineer.bettacraft.gametest.framework.GameTest;
import org.overengineer.bettacraft.gametest.framework.GameTestFailure;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import org.overengineer.bettacraft.gametest.framework.GameTestHolder;
import org.overengineer.bettacraft.gametest.framework.PrefixGameTestTemplate;
import org.overengineer.bettacraft.BettaCraft;
import org.overengineer.bettacraft.aquarist.AquaristEntity;
import org.overengineer.bettacraft.aquarist.AquaristTask;
import org.overengineer.bettacraft.aquarist.AquaristWork;
import org.overengineer.bettacraft.aquarist.CookRecipes;
import org.overengineer.bettacraft.config.Feature;
import org.overengineer.bettacraft.config.Features;
import org.overengineer.bettacraft.entity.betta.BettaEntity;
import org.overengineer.bettacraft.entity.betta.LifeStage;
import org.overengineer.bettacraft.equipment.FeederBlockEntity;
import org.overengineer.bettacraft.food.FoodMakerBlockEntity;
import org.overengineer.bettacraft.platform.item.IItemHandler;
import org.overengineer.bettacraft.pond.PondData;
import org.overengineer.bettacraft.pond.plants.PondPlant;
import org.overengineer.bettacraft.pond.plants.PondPlantLife;
import org.overengineer.bettacraft.registry.ModBlocks;
import org.overengineer.bettacraft.registry.ModItems;
import org.overengineer.bettacraft.tank.PopulationLimit;
import org.overengineer.bettacraft.tank.TankBlockEntity;
import org.overengineer.bettacraft.tank.TankCare;
import org.overengineer.bettacraft.tank.TankData;

/**
 * M85: the aquarist gets up in the morning (also after his chunk was loaded by day) and holds what he does, an empty feeder does not
 * stop his feeding, the population limit per species (tanks, the rearing tank, ponds, the menu data, saving), floating plants come
 * off when the water below freezes, the aquarist empties idle food makers and crafts the Minecraft recipes of his ingredients; every
 * new switch off.
 */
@GameTestHolder(BettaCraft.MOD_ID)
@PrefixGameTestTemplate(false)
public final class M85GameTests {
    private static final String EMPTY = "empty_32x10x32";

    private M85GameTests() {}

    private static void check(boolean ok, String what) {
        if (!ok) throw new GameTestFailure(what);
    }

    private static void switchOff(GameTestHelper h, Feature f) {
        boolean was = Features.own(f);
        Features.set(f, false);
        TestGuards.atEnd(h, () -> Features.set(f, was));
    }

    private static void dayTime(GameTestHelper h, long t) {
        long was = org.overengineer.bettacraft.gametest.framework.DevTime.get(h.getLevel());
        org.overengineer.bettacraft.gametest.framework.DevTime.set(h.getLevel(), t);
        TestGuards.atEnd(h, () -> org.overengineer.bettacraft.gametest.framework.DevTime.set(h.getLevel(), was));
    }

    private static int count(IItemHandler h, net.minecraft.world.item.Item item) {
        return HiredAquaristGameTests.count(h, item);
    }

    // ------------------------------------------------------------------ 4: he gets up in the morning

    /**
     * Point 4: asleep at night he stays in bed; by day he gets up, also as a new object loaded from his saved data (Vanilla restores
     * the sleeping pose, his sleep goal does not run by day and never woke him); without his bed he gets up at night too.
     */
    @GameTest(template = EMPTY, batch = "bettacraft_m85_sleep", timeoutTicks = 200)
    public static void aquaristGetsUpInTheMorning(GameTestHelper h) {
        HiredAquaristGameTests.floor(h);
        HiredAquaristGameTests.home(h);
        ServerPlayer sp = HiredAquaristGameTests.player(h);
        try {
            HiredAquaristGameTests.tank(h, 10, 4, sp.getUUID());
            AquaristEntity npc = HiredAquaristGameTests.npc(h, sp);
            npc.alwaysDay = false;
            long day = org.overengineer.bettacraft.gametest.framework.DevTime.get(h.getLevel()) / 24000L * 24000L;
            dayTime(h, day + 13000);
            npc.startSleeping(npc.bed());
            npc.wakeIfWrong(h.getLevel());
            check(npc.isSleeping(), "at night he sleeps");
            // saved and loaded again (a chunk unloaded at night): the copy lies in bed
            boolean[] saved = {false};
            CompoundTag tag = org.overengineer.bettacraft.gametest.framework.DevNbt.save(h.getLevel().registryAccess(), out -> saved[0] = npc.save(out));
            check(saved[0], "saved");
            Entity copy = EntityType.loadEntityRecursive(tag, h.getLevel(), net.minecraft.world.entity.EntitySpawnReason.LOAD, e -> e);
            check(copy instanceof AquaristEntity a && a.isSleeping(), "the loaded copy sleeps: " + copy);
            AquaristEntity loaded = (AquaristEntity) copy;
            loaded.alwaysDay = false;
            dayTime(h, day + 24000 + 1000);
            loaded.wakeIfWrong(h.getLevel());
            check(!loaded.isSleeping(), "the loaded copy got up by day");
            npc.wakeIfWrong(h.getLevel());
            check(!npc.isSleeping() && npc.canWork(), "by day he got up and works");
            // at night without his bed
            dayTime(h, day + 24000 + 13000);
            npc.startSleeping(npc.bed());
            check(npc.isSleeping(), "asleep again");
            h.getLevel().removeBlock(npc.bed(), false);
            npc.wakeIfWrong(h.getLevel());
            check(!npc.isSleeping(), "the bed is gone: he got up");
            h.succeed();
        } finally {
            HiredAquaristGameTests.cleanup(h, sp.getUUID());
        }
    }

    // ------------------------------------------------------------------ 1: the feeder, what he holds

    /** F2 (a): an empty feeder on the tank does not count: he feeds; with food in it the feeder feeds and he does not. */
    @GameTest(template = EMPTY, batch = "bettacraft_m85_feeder", timeoutTicks = 200)
    public static void emptyFeederDoesNotStopHisFeeding(GameTestHelper h) {
        HiredAquaristGameTests.floor(h);
        HiredAquaristGameTests.home(h);
        ServerPlayer sp = HiredAquaristGameTests.player(h);
        try {
            TankBlockEntity c = HiredAquaristGameTests.tank(h, 10, 4, sp.getUUID());
            BettaEntity b = HiredAquaristGameTests.betta(h, c, 8501);
            b.health().feedPoorly(3);
            BlockPos top = TankCare.aboveTop(c.getTank()).getFirst();
            h.getLevel().setBlockAndUpdate(top, ModBlocks.FEEDER.get().defaultBlockState());
            check(h.getLevel().getBlockEntity(top) instanceof FeederBlockEntity, "a feeder on the tank");
            FeederBlockEntity f = (FeederBlockEntity) h.getLevel().getBlockEntity(top);
            AquaristEntity npc = HiredAquaristGameTests.npc(h, sp);
            check(!TankCare.feederFeeds(h.getLevel(), c), "the empty feeder feeds nothing");
            check(AquaristWork.feedDue(h.getLevel(), npc, c), "so he feeds");
            f.items().setStackInSlot(0, new ItemStack(ModItems.BETTA_PELLETS.get(), 16));
            check(TankCare.feederFeeds(h.getLevel(), c), "with pellets the feeder feeds");
            check(!AquaristWork.feedDue(h.getLevel(), npc, c), "and he leaves the feeding to it");
            h.succeed();
        } finally {
            HiredAquaristGameTests.cleanup(h, sp.getUUID());
        }
    }

    /** F3 (a): at a tank he holds the food he gives (live food first), nothing when only a look at the warnings is due. */
    @GameTest(template = EMPTY, batch = "bettacraft_m85_tool", timeoutTicks = 200)
    public static void aquaristHoldsWhatHeDoes(GameTestHelper h) {
        HiredAquaristGameTests.floor(h);
        HiredAquaristGameTests.home(h);
        ServerPlayer sp = HiredAquaristGameTests.player(h);
        try {
            TankBlockEntity c = HiredAquaristGameTests.tank(h, 10, 4, sp.getUUID());
            BettaEntity b = HiredAquaristGameTests.betta(h, c, 8502);
            b.health().feedPoorly(3);
            AquaristEntity npc = HiredAquaristGameTests.npc(h, sp);
            for (int i = 0; i < npc.bag().getSlots(); i++) npc.bag().setStackInSlot(i, ItemStack.EMPTY);
            AquaristWork.Job tend = new AquaristWork.Job(AquaristWork.Kind.TEND, c.getTank().id());
            npc.bag().setStackInSlot(0, new ItemStack(ModItems.BETTA_PELLETS.get(), 8));
            check(AquaristWork.tendTool(h.getLevel(), npc, tend).is(ModItems.BETTA_PELLETS.get()), "pellets for the feeding");
            npc.bag().setStackInSlot(1, new ItemStack(ModItems.DAPHNIA.get(), 2));
            check(AquaristWork.tendTool(h.getLevel(), npc, tend).is(ModItems.DAPHNIA.get()), "live food first");
            HiredAquaristGameTests.run(h, npc, AquaristWork.Kind.TEND, c);
            check(!AquaristWork.feedDue(h.getLevel(), npc, c), "fed");
            check(AquaristWork.tendTool(h.getLevel(), npc, tend).isEmpty(), "nothing in hand for a look only: " + AquaristWork.tendTool(h.getLevel(), npc, tend));
            h.succeed();
        } finally {
            HiredAquaristGameTests.cleanup(h, sp.getUUID());
        }
    }

    // ------------------------------------------------------------------ 2: the population limit

    /** F6/F7: a brood is cut to the room below the limit (the rest said in the log), 0 lets nothing hatch; off: no limit. */
    @GameTest(template = EMPTY, batch = "bettacraft_m85_limit", timeoutTicks = 200)
    public static void populationLimitCutsTheYoung(GameTestHelper h) {
        HiredAquaristGameTests.floor(h);
        ServerPlayer sp = HiredAquaristGameTests.player(h);
        try {
            TankBlockEntity c = HiredAquaristGameTests.tank(h, 10, 4, sp.getUUID());
            HiredAquaristGameTests.betta(h, c, 8503);
            HiredAquaristGameTests.betta(h, c, 8504);
            TankData t = c.getTank();
            check(PopulationLimit.room(h.getLevel(), t, "betta") == Integer.MAX_VALUE, "no limit at first");
            t.setGroupLimit("betta", 3);
            check(PopulationLimit.count(h.getLevel(), t, "betta") == 2, "two bettas count");
            check(PopulationLimit.cut(h.getLevel(), c, "betta", 5) == 1, "one more may hatch");
            check(HiredAquaristGameTests.logged(t, "log.bettacraft.population_limit.lost"), "the lost young in the log");
            t.setGroupLimit("betta", 2);
            check(PopulationLimit.full(h.getLevel(), t, "betta"), "at the limit: no new brood");
            t.setGroupLimit("betta", 0);
            check(PopulationLimit.cut(h.getLevel(), c, "betta", 4) == 0, "0: no breeding");
            check(t.groupLimit("guppy") == -1 && PopulationLimit.room(h.getLevel(), t, "guppy") == Integer.MAX_VALUE, "other species have no limit");
            switchOff(h, Feature.POPULATION_LIMIT);
            check(PopulationLimit.room(h.getLevel(), t, "betta") == Integer.MAX_VALUE && !PopulationLimit.full(h.getLevel(), t, "betta"), "off: no limit");
            h.succeed();
        } finally {
            HiredAquaristGameTests.cleanup(h, sp.getUUID());
        }
    }

    /** The limits are saved with the tank (an old tank without them loads), go along when a tank is split or merged, and reach the menu. */
    @GameTest(template = EMPTY, batch = "bettacraft_m85_limit_save", timeoutTicks = 200)
    public static void populationLimitIsSavedAndShown(GameTestHelper h) {
        HiredAquaristGameTests.floor(h);
        ServerPlayer sp = HiredAquaristGameTests.player(h);
        try {
            TankBlockEntity c = HiredAquaristGameTests.tank(h, 10, 4, sp.getUUID());
            HiredAquaristGameTests.betta(h, c, 8505);
            TankData t = c.getTank();
            CompoundTag old = t.save();
            check(!old.contains("group_limits"), "no key without limits");
            check(TankData.load(old).groupLimits().isEmpty(), "an old tank loads without limits");
            t.setGroupLimit("betta", 7);
            t.setGroupLimit(PopulationLimit.critterKey(org.overengineer.bettacraft.critters.CritterSpecies.values()[0]), 250);
            t.setGroupLimit("guppy", 99999);
            TankData back = TankData.load(t.save());
            check(back.groupLimit("betta") == 7 && back.groupLimit("guppy") == PopulationLimit.MAX, "saved: " + back.groupLimits());
            check(back.groupLimit(PopulationLimit.critterKey(org.overengineer.bettacraft.critters.CritterSpecies.values()[0])) == 250, "more than 99 for small animals");
            TankData other = TankData.load(new TankData().save());
            other.copySettingsFrom(t);
            check(other.groupLimit("betta") == 7, "a split or merged tank keeps them");
            CompoundTag view = org.overengineer.bettacraft.tank.menu.TankView.build(sp, c);
            check(view.getCompoundOrEmpty("limits").getIntOr("betta", 0) == 7 && view.getBooleanOr("limit_on", false), "the menu gets the limits");
            check("betta".equals(view.getListOrEmpty("inhabitants").getCompoundOrEmpty(0).getStringOr("pg", "")), "and the group of each animal");
            h.succeed();
        } finally {
            HiredAquaristGameTests.cleanup(h, sp.getUUID());
        }
    }

    /** F8 (c): he takes young only into a rearing tank below the limit of their species. */
    @GameTest(template = EMPTY, batch = "bettacraft_m85_limit_rearing", timeoutTicks = 200)
    public static void rearingTankRespectsTheLimit(GameTestHelper h) {
        HiredAquaristGameTests.floor(h);
        HiredAquaristGameTests.home(h);
        ServerPlayer sp = HiredAquaristGameTests.player(h);
        try {
            TankBlockEntity from = HiredAquaristGameTests.tank(h, 10, 4, sp.getUUID()), rear = HiredAquaristGameTests.tank(h, 10, 12, sp.getUUID());
            HiredAquaristGameTests.betta(h, from, 8506);
            BettaEntity young = HiredAquaristGameTests.betta(h, from, 8507);
            young.setBettaData(young.getBettaData().withStage(LifeStage.JUVENILE));
            HiredAquaristGameTests.betta(h, rear, 8508);
            AquaristEntity npc = HiredAquaristGameTests.npc(h, sp);
            HiredAquaristGameTests.bags(npc);
            npc.setRearingTank(rear.getTank().id());
            check(AquaristWork.rearingFor(h.getLevel(), npc, young) == rear, "the rearing tank takes it");
            rear.getTank().setGroupLimit("betta", 1);
            check(AquaristWork.rearingFor(h.getLevel(), npc, young) == null, "at its limit it does not");
            check(npc.planNow(h.getLevel()).stream().noneMatch(j -> j.kind() == AquaristWork.Kind.TAKE_YOUNG), "no trip");
            rear.getTank().setGroupLimit("betta", 2);
            HiredAquaristGameTests.run(h, npc, AquaristWork.Kind.TAKE_YOUNG, from);
            check(npc.carriedAnimals().size() == 1, "one place: one young");
            h.succeed();
        } finally {
            HiredAquaristGameTests.cleanup(h, sp.getUUID());
        }
    }

    /** F8 (b): a pond's limits are saved (version 4); a pump of version 3 loads without. */
    @GameTest(template = EMPTY, batch = "bettacraft_m85_limit_pond", timeoutTicks = 100)
    public static void pondKeepsItsLimits(GameTestHelper h) {
        PondData d = PondData.load(new CompoundTag());
        d.setGroupLimit("betta", 4);
        d.setGroupLimit("guppy", -1);
        CompoundTag saved = d.save();
        check(saved.getIntOr("v", 0) == PondData.VERSION && PondData.VERSION >= 4, "version 4");
        check(PondData.load(saved).groupLimit("betta") == 4 && PondData.load(saved).groupLimits().size() == 1, "saved");
        saved.putInt("v", 3);
        check(PondData.load(saved).groupLimits().isEmpty(), "a version 3 pump has none");
        h.succeed();
    }

    // ------------------------------------------------------------------ 5: no floating plants on ice

    private static void plantComesOffTheIce(GameTestHelper h, BlockState plant, net.minecraft.world.item.Item drop) {
        BlockPos water = new BlockPos(4, 1, 4), at = water.above();
        for (int x = 3; x <= 5; x++) for (int z = 3; z <= 5; z++) h.setBlock(new BlockPos(x, 0, z), Blocks.STONE);
        h.setBlock(water, Blocks.WATER);
        h.setBlock(at, plant);
        check(h.getBlockState(at).is(plant.getBlock()), "the plant lies on the water");
        check(h.getBlockState(at).canSurvive(h.getLevel(), h.absolutePos(at)), "it may lie there");
        h.setBlock(water, Blocks.ICE);
        h.succeedWhen(() -> {
            h.assertBlockNotPresent(plant.getBlock(), at);
            List<ItemEntity> items = h.getLevel().getEntitiesOfClass(ItemEntity.class, new AABB(h.absolutePos(at)).inflate(2));
            check(items.stream().anyMatch(i -> i.getItem().is(drop)), "its item dropped: " + items);
        });
    }

    /** F16 (a): the water under a pond lily freezes: the plant comes off as its item (no plant on ice). */
    @GameTest(template = EMPTY, batch = "bettacraft_m85_ice", timeoutTicks = 100)
    public static void pondLilyComesOffWhenTheWaterFreezes(GameTestHelper h) {
        var block = PondPlantLife.blockOf(PondPlant.YELLOW_POND_LILY);
        plantComesOffTheIce(h, block.defaultBlockState(), block.asItem());
    }

    /** F16 (a): the same for a wild floating plant (duckweed). */
    @GameTest(template = EMPTY, batch = "bettacraft_m85_ice", timeoutTicks = 100)
    public static void wildFloatingPlantComesOffWhenTheWaterFreezes(GameTestHelper h) {
        BlockState s = ModBlocks.WILD_FLOATING_PLANT.get().defaultBlockState().setValue(org.overengineer.bettacraft.plants.wild.WildFloatingPlantBlock.TYPE,
                org.overengineer.bettacraft.tank.plants.FloatingPlantType.DUCKWEED);
        plantComesOffTheIce(h, s, org.overengineer.bettacraft.tank.plants.TankPlants.item(org.overengineer.bettacraft.tank.plants.FloatingPlantType.DUCKWEED).getItem());
    }

    /** A plant left on ice (an older world) takes no bone meal and cannot stay; worldgen keeps off water that freezes. */
    @GameTest(template = EMPTY, batch = "bettacraft_m85_ice", timeoutTicks = 100)
    public static void noPondPlantOnIce(GameTestHelper h) {
        BlockPos ice = new BlockPos(8, 1, 8), at = ice.above();
        h.setBlock(ice, Blocks.ICE);
        var block = PondPlantLife.blockOf(PondPlant.YELLOW_POND_LILY);
        h.getLevel().setBlock(h.absolutePos(at), block.defaultBlockState(), 2 | 16); // as an older version left it (no updates)
        BlockState s = h.getBlockState(at);
        check(!s.canSurvive(h.getLevel(), h.absolutePos(at)), "it cannot stay on ice");
        check(!((net.minecraft.world.level.block.BonemealableBlock) block).isValidBonemealTarget(h.getLevel(), h.absolutePos(at), s), "no bone meal on ice");
        h.succeed();
    }

    // ------------------------------------------------------------------ 6: he empties idle food makers

    private static FoodMakerBlockEntity benchAndMaker(GameTestHelper h) {
        BlockPos b0 = new BlockPos(8, 1, 4);
        h.setBlock(b0, ModBlocks.FOOD_BENCH.get().defaultBlockState());
        BlockPos makerAt = b0.south();
        h.setBlock(makerAt, ModBlocks.FOOD_MAKER.get().defaultBlockState());
        return (FoodMakerBlockEntity) h.getLevel().getBlockEntity(h.absolutePos(makerAt));
    }

    /**
     * Point 6: an idle maker with leftovers in its inputs (and food in its output): he takes everything out (the bottles too) into his
     * bag and chest; nothing is lost or made (ContainerBalance: the bottles).
     */
    @GameTest(template = EMPTY, batch = "bettacraft_m85_maker", timeoutTicks = 200)
    public static void aquaristEmptiesAnIdleFoodMaker(GameTestHelper h) {
        HiredAquaristGameTests.floor(h);
        HiredAquaristGameTests.home(h);
        ServerPlayer sp = HiredAquaristGameTests.player(h);
        try {
            HiredAquaristGameTests.tank(h, 20, 20, sp.getUUID());
            FoodMakerBlockEntity maker = benchAndMaker(h);
            maker.items().setStackInSlot(0, new ItemStack(Items.STICK, 3));
            maker.items().setStackInSlot(1, new ItemStack(Items.GLASS_BOTTLE, 2));
            maker.items().setStackInSlot(FoodMakerBlockEntity.OUTPUT, new ItemStack(ModItems.FISH_FLAKES.get(), 4));
            check(maker.current(h.getLevel()) == null, "no recipe runs");
            IItemHandler chest = HiredAquaristGameTests.chest(h);
            HiredAquaristGameTests.put(chest, new ItemStack(Items.GLASS_BOTTLE, 5));
            AquaristEntity npc = HiredAquaristGameTests.npc(h, sp);
            for (int i = 0; i < npc.bag().getSlots(); i++) npc.bag().setStackInSlot(i, ItemStack.EMPTY);
            switchOff(h, Feature.AQUARIST_FOOD_MAKING);
            npc.setTaskLevel(AquaristTask.FOOD, 2);
            var need = org.overengineer.bettacraft.aquarist.AquaristFood.due(h.getLevel(), npc);
            check(need != null, "a visit is due");
            AquaristWork.perform(h.getLevel(), npc, new AquaristWork.Job(AquaristWork.Kind.FOOD_WORK, null, null, need.bench().getFirst()));
            AquaristWork.perform(h.getLevel(), npc, new AquaristWork.Job(AquaristWork.Kind.DEPOSIT, null));
            int sticksIn = 0, bottlesIn = 0;
            for (int i = 0; i < FoodMakerBlockEntity.INPUTS; i++) {
                if (maker.items().getStackInSlot(i).is(Items.STICK)) sticksIn += maker.items().getStackInSlot(i).getCount();
                if (maker.items().getStackInSlot(i).is(Items.GLASS_BOTTLE)) bottlesIn += maker.items().getStackInSlot(i).getCount();
            }
            check(sticksIn == 0 && count(chest, Items.STICK) + count(npc.bag(), Items.STICK) == 3, "the leftovers went to his chest");
            check(count(chest, Items.GLASS_BOTTLE) + count(npc.bag(), Items.GLASS_BOTTLE) + bottlesIn == 7, "no bottle lost or made");
            check(count(chest, ModItems.FISH_FLAKES.get()) + count(npc.bag(), ModItems.FISH_FLAKES.get()) == 4, "the flakes too");
            h.succeed();
        } finally {
            HiredAquaristGameTests.cleanup(h, sp.getUUID());
        }
    }

    /** Point 6: his chests are full: he leaves the leftovers where they are (nothing dropped, nothing lost) and says so. */
    @GameTest(template = EMPTY, batch = "bettacraft_m85_maker_full", timeoutTicks = 200)
    public static void aquaristLeavesTheMakerWhenHisChestIsFull(GameTestHelper h) {
        HiredAquaristGameTests.floor(h);
        HiredAquaristGameTests.home(h);
        ServerPlayer sp = HiredAquaristGameTests.player(h);
        try {
            HiredAquaristGameTests.tank(h, 20, 20, sp.getUUID());
            FoodMakerBlockEntity maker = benchAndMaker(h);
            maker.items().setStackInSlot(0, new ItemStack(Items.STICK, 3));
            IItemHandler chest = HiredAquaristGameTests.chest(h);
            for (int i = 0; i < chest.getSlots(); i++) chest.insertItem(i, new ItemStack(Items.COBBLESTONE, 64), false);
            AquaristEntity npc = HiredAquaristGameTests.npc(h, sp);
            for (int i = 0; i < npc.bag().getSlots(); i++) npc.bag().setStackInSlot(i, ItemStack.EMPTY);
            switchOff(h, Feature.AQUARIST_FOOD_MAKING);
            npc.setTaskLevel(AquaristTask.FOOD, 2);
            AquaristWork.perform(h.getLevel(), npc, new AquaristWork.Job(AquaristWork.Kind.FOOD_WORK, null, null, h.absolutePos(new BlockPos(8, 1, 4))));
            check(maker.items().getStackInSlot(0).is(Items.STICK) && maker.items().getStackInSlot(0).getCount() == 3, "the leftovers stay");
            check(count(npc.bag(), Items.STICK) == 0, "nothing in his bag");
            check(h.getLevel().getEntitiesOfClass(ItemEntity.class, new AABB(h.absolutePos(BlockPos.ZERO)).inflate(40)).isEmpty(), "nothing dropped");
            h.succeed();
        } finally {
            HiredAquaristGameTests.cleanup(h, sp.getUUID());
        }
    }

    // ------------------------------------------------------------------ F19 (e): Minecraft recipes of the ingredients

    /** F19 (e): his crafting knows sugar of sugar cane (yeast needs sugar), never a storage block pair; off: only Bettacraft's recipes. */
    @GameTest(template = EMPTY, batch = "bettacraft_m85_vanilla", timeoutTicks = 100)
    public static void aquaristKnowsTheVanillaRecipesOfHisIngredients(GameTestHelper h) {
        List<CookRecipes.Craft> all = CookRecipes.crafts(h.getLevel(), s -> true);
        check(all.stream().anyMatch(c -> c.id().toString().equals("minecraft:sugar_from_sugar_cane")), "sugar of sugar cane");
        check(all.stream().noneMatch(c -> c.id().toString().equals("minecraft:bone_meal_from_bone_block") || c.id().toString().equals("minecraft:bone_block")),
                "no storage block pair");
        check(all.stream().allMatch(c -> c.id().getNamespace().equals("minecraft") || c.id().getNamespace().equals(BettaCraft.MOD_ID)), "no recipe of another mod");
        switchOff(h, Feature.AQUARIST_VANILLA_RECIPES);
        check(CookRecipes.crafts(h.getLevel(), s -> true).stream().noneMatch(c -> c.id().getNamespace().equals("minecraft")), "off: none of Minecraft");
        h.succeed();
    }

    /**
     * Point 9: the alarm waypoints switched off in the settings (pack switch) leave at once, also the aquarist's; on again, the
     * alarms still open come back (also one that went off while they were off).
     */
    @GameTest(template = EMPTY, batch = "bettacraft_m85_waypoints", timeoutTicks = 200)
    public static void waypointsSwitchedOffLeaveAtOnce(GameTestHelper h) {
        net.minecraft.server.level.ServerLevel level = h.getLevel();
        org.overengineer.bettacraft.tank.TankBlockEntity t = AerationGameTests.tank(h, 2, 1, 2, 2, 2, 2);
        org.overengineer.bettacraft.tank.TankData d = t.getTank();
        d.setWaterTemp(30F);
        ServerPlayer owner = MockPlayers.serverPlayer(h);
        d.setOwner(owner.getUUID());
        BlockPos tl = new BlockPos(9, 2, 8);
        h.setBlock(tl, ModBlocks.MONITOR.get().defaultBlockState().setValue(org.overengineer.bettacraft.monitor.MonitorBlock.FACING, net.minecraft.core.Direction.NORTH));
        var m = (org.overengineer.bettacraft.monitor.MonitorBlockEntity) level.getBlockEntity(h.absolutePos(tl));
        var l = new org.overengineer.bettacraft.monitor.DashboardLayout();
        l.auto = false;
        l.tiles.add(org.overengineer.bettacraft.monitor.DashboardTile.alarm(l.nextId++, 0, 0, 4, 2, d.id(), org.overengineer.bettacraft.monitor.MonitorValue.TEMPERATURE, false, 28F, false));
        m.setLayout(l);
        org.overengineer.bettacraft.monitor.MonitorSync.cycle(level, m);
        check(org.overengineer.bettacraft.monitor.MonitorAlarms.waypointHolders(d.id()).equals(java.util.Set.of(owner.getUUID())), "the owner has the waypoint");
        switchOff(h, Feature.ALARM_WAYPOINTS);
        h.runAfterDelay(30, () -> {
            check(org.overengineer.bettacraft.monitor.MonitorAlarms.waypointHolders(d.id()).isEmpty(),
                    "switched off: gone at once, not " + org.overengineer.bettacraft.monitor.MonitorAlarms.waypointHolders(d.id()));
            // an aquarist warning while they are off: opened for nobody
            org.overengineer.bettacraft.monitor.MonitorAlarms.external(level, d.id(), "aquarist:test:water_low", t.getBlockPos(), "", "aquarist:warning.water_low", true, owner.getUUID());
            check(org.overengineer.bettacraft.monitor.MonitorAlarms.waypointHolders(d.id()).isEmpty(), "a warning while off: nobody gets it");
            check(String.valueOf(org.overengineer.bettacraft.monitor.MonitorAlarms.waypointValue(d.id())).contains("water_low"), "the warning is open (for nobody): "
                    + org.overengineer.bettacraft.monitor.MonitorAlarms.openKeys(d.id(), "") + " " + org.overengineer.bettacraft.monitor.MonitorAlarms.waypointValue(d.id()));
            Features.set(Feature.ALARM_WAYPOINTS, true);
            h.runAfterDelay(30, () -> {
                check(org.overengineer.bettacraft.monitor.MonitorAlarms.waypointHolders(d.id()).equals(java.util.Set.of(owner.getUUID())),
                        "on again: back, not " + org.overengineer.bettacraft.monitor.MonitorAlarms.waypointHolders(d.id()));
                org.overengineer.bettacraft.monitor.MonitorAlarms.external(level, d.id(), "aquarist:test:water_low", t.getBlockPos(), "", "aquarist:warning.water_low", false, owner.getUUID());
                d.setWaterTemp(24F);
                org.overengineer.bettacraft.monitor.MonitorSync.cycle(level, m);
                check(!org.overengineer.bettacraft.monitor.MonitorAlarms.waypointOpen(d.id()), "cleared");
                h.succeed();
            });
        });
    }

    /**
     * Point 8: an aquarist named Ana is a woman (she/her in the menu, the food bench and the overlay), a name tag with another name
     * keeps it, Paul is a man; saved and loaded she stays a woman.
     */
    @GameTest(template = EMPTY, batch = "bettacraft_m85_gender", timeoutTicks = 100)
    public static void aquaristNamedAnaIsAWoman(GameTestHelper h) {
        HiredAquaristGameTests.floor(h);
        HiredAquaristGameTests.home(h);
        ServerPlayer sp = HiredAquaristGameTests.player(h);
        try {
            AquaristEntity npc = HiredAquaristGameTests.npc(h, sp);
            npc.setCustomName(net.minecraft.network.chat.Component.literal("Ana"));
            check(npc.female(), "Ana is a woman");
            var view = org.overengineer.bettacraft.aquarist.AquaristMenu.view(sp, npc);
            check(view.getBooleanOr("female", false), "the menu knows it");
            check(org.overengineer.bettacraft.aquarist.AquaristWords.tr(npc, "gui.bettacraft.aquarist.chest_food").getContents()
                    instanceof net.minecraft.network.chat.contents.TranslatableContents t && t.getKey().equals("gui.bettacraft.aquarist.chest_food.she"), "her text");
            npc.setCustomName(net.minecraft.network.chat.Component.literal("Bubbles"));
            check(npc.female(), "a name tag with another name keeps her a woman");
            boolean[] savedF = {false};
            CompoundTag tag = org.overengineer.bettacraft.gametest.framework.DevNbt.save(h.getLevel().registryAccess(), out -> savedF[0] = npc.save(out));
            check(savedF[0], "saved");
            Entity copy = EntityType.loadEntityRecursive(tag, h.getLevel(), net.minecraft.world.entity.EntitySpawnReason.LOAD, e -> e);
            check(copy instanceof AquaristEntity a && a.female(), "loaded, she is still a woman");
            npc.setCustomName(net.minecraft.network.chat.Component.literal("Paul"));
            check(!npc.female(), "Paul is a man");
            check(org.overengineer.bettacraft.aquarist.AquaristWords.tr(npc, "gui.bettacraft.aquarist.chest_food").getContents()
                    instanceof net.minecraft.network.chat.contents.TranslatableContents t2 && t2.getKey().equals("gui.bettacraft.aquarist.chest_food"), "his text");
            h.succeed();
        } finally {
            HiredAquaristGameTests.cleanup(h, sp.getUUID());
        }
    }

    // ------------------------------------------------------------------ 10: the daily report

    private static void reportMode(GameTestHelper h, org.overengineer.bettacraft.config.ServerConfig.ChatReports mode) {
        var was = org.overengineer.bettacraft.config.ServerConfig.AQUARIST_CHAT_REPORTS.get();
        org.overengineer.bettacraft.config.ServerConfig.AQUARIST_CHAT_REPORTS.set(mode);
        TestGuards.atEnd(h, () -> org.overengineer.bettacraft.config.ServerConfig.AQUARIST_CHAT_REPORTS.set(was));
    }

    /** A food complaint of a tank (as AquaristWork makes it), for the report tests. */
    private static void foodComplaint(GameTestHelper h, AquaristEntity npc, int tank, String wants) {
        net.minecraft.network.chat.Component place = net.minecraft.network.chat.Component.literal("(" + tank + ", 64, 0)");
        java.util.function.Function<net.minecraft.network.chat.Component, net.minecraft.network.chat.Component> rebuild = where ->
                net.minecraft.network.chat.Component.translatable("message.bettacraft.aquarist.complaint.food_unsuited", where, net.minecraft.network.chat.Component.literal(wants));
        npc.complain(h.getLevel(), "food_unsuited", "food:t" + tank, rebuild.apply(place), null, place, rebuild);
    }

    private static String saidText(AquaristEntity npc) {
        return npc.lastSaid == null ? "" : AquaristEntity.sig(npc.lastSaid);
    }

    /**
     * Point 10 (F20 a, F21 a): many tanks with problems give ONE message at work start; the same problem of several tanks is said
     * once ("3 tanks"), at most 3 points and "(and N more)".
     */
    @GameTest(template = EMPTY, batch = "bettacraft_m85_report", timeoutTicks = 100)
    public static void aquaristReportsOnceADayForAllTanks(GameTestHelper h) {
        reportMode(h, org.overengineer.bettacraft.config.ServerConfig.ChatReports.DAILY);
        HiredAquaristGameTests.floor(h);
        HiredAquaristGameTests.home(h);
        ServerPlayer sp = HiredAquaristGameTests.player(h);
        try {
            AquaristEntity npc = HiredAquaristGameTests.npc(h, sp);
            int said0 = npc.said;
            for (int t = 1; t <= 3; t++) foodComplaint(h, npc, t, "1 Betta wants Betta Pellets");
            check(npc.said == said0, "nothing said at once: " + (npc.said - said0));
            npc.sayReport(h.getLevel());
            check(npc.said == said0 + 1 && npc.reportsSaid == 1, "one message for three tanks: " + (npc.said - said0));
            String text = saidText(npc);
            check(text.contains("message.bettacraft.aquarist.report.tanks(3,") && !text.contains("report.more"), "grouped: " + text);
            // five different problems: three points and "(and 2 more)"
            for (int t = 1; t <= 5; t++) foodComplaint(h, npc, 10 + t, t + " Bettas want Fish Flakes");
            npc.sayReport(h.getLevel());
            text = saidText(npc);
            check(npc.reportsSaid == 2 && text.contains("message.bettacraft.aquarist.report.more(2,"), "3 points and 2 more: " + text);
            check(npc.reportSize() == 0, "the report is said and empty");
            h.succeed();
        } finally {
            HiredAquaristGameTests.cleanup(h, sp.getUUID());
        }
    }

    /** Point 10 (F23 a): CHANGES says the report only when its problems changed; OFF says none. */
    @GameTest(template = EMPTY, batch = "bettacraft_m85_report_modes", timeoutTicks = 100)
    public static void aquaristReportModes(GameTestHelper h) {
        reportMode(h, org.overengineer.bettacraft.config.ServerConfig.ChatReports.CHANGES);
        HiredAquaristGameTests.floor(h);
        HiredAquaristGameTests.home(h);
        ServerPlayer sp = HiredAquaristGameTests.player(h);
        try {
            AquaristEntity npc = HiredAquaristGameTests.npc(h, sp);
            foodComplaint(h, npc, 1, "1 Betta wants Betta Pellets");
            npc.sayReport(h.getLevel());
            check(npc.reportsSaid == 1, "CHANGES: the first report");
            npc.forgetComplaints();
            foodComplaint(h, npc, 1, "1 Betta wants Betta Pellets");
            npc.sayReport(h.getLevel());
            check(npc.reportsSaid == 1, "CHANGES: the same problems again: no report");
            npc.forgetComplaints();
            foodComplaint(h, npc, 1, "1 Betta wants Fish Flakes");
            npc.sayReport(h.getLevel());
            check(npc.reportsSaid == 2, "CHANGES: changed: a report");
            org.overengineer.bettacraft.config.ServerConfig.AQUARIST_CHAT_REPORTS.set(org.overengineer.bettacraft.config.ServerConfig.ChatReports.OFF);
            npc.forgetComplaints();
            int said0 = npc.said;
            foodComplaint(h, npc, 2, "1 Betta wants Shell Food");
            npc.sayReport(h.getLevel());
            npc.complain(h.getLevel(), "unreachable_furnace", "unreachable_furnace", net.minecraft.network.chat.Component.literal("no way"), null);
            check(npc.said == said0 && npc.reportsSaid == 2, "OFF: nothing in the chat");
            h.succeed();
        } finally {
            HiredAquaristGameTests.cleanup(h, sp.getUUID());
        }
    }

    /** Point 10 (F24 b): a missing way is said at once, but at most once a day in total (not per kind). */
    @GameTest(template = EMPTY, batch = "bettacraft_m85_report_path", timeoutTicks = 100)
    public static void aquaristSaysAMissingWayOnceADay(GameTestHelper h) {
        reportMode(h, org.overengineer.bettacraft.config.ServerConfig.ChatReports.DAILY);
        HiredAquaristGameTests.floor(h);
        HiredAquaristGameTests.home(h);
        ServerPlayer sp = HiredAquaristGameTests.player(h);
        try {
            AquaristEntity npc = HiredAquaristGameTests.npc(h, sp);
            int said0 = npc.said;
            npc.complain(h.getLevel(), "unreachable_furnace", "unreachable_furnace", net.minecraft.network.chat.Component.literal("no way to the furnace"), null);
            check(npc.said == said0 + 1, "said at once");
            npc.complain(h.getLevel(), "unreachable_bench", "unreachable_bench", net.minecraft.network.chat.Component.literal("no way to the bench"), null);
            npc.complain(h.getLevel(), "unreachable_tank", "unreachable_tank:x", net.minecraft.network.chat.Component.literal("no way to a tank"), null);
            check(npc.said == said0 + 1, "another kind the same day: not said again: " + (npc.said - said0));
            check(npc.reportSize() == 0, "and not in the report");
            long was = org.overengineer.bettacraft.gametest.framework.DevTime.get(h.getLevel());
            org.overengineer.bettacraft.gametest.framework.DevTime.set(h.getLevel(), was + 24000);
            TestGuards.atEnd(h, () -> org.overengineer.bettacraft.gametest.framework.DevTime.set(h.getLevel(), was));
            npc.forgetComplaints();
            npc.complain(h.getLevel(), "unreachable_bench", "unreachable_bench", net.minecraft.network.chat.Component.literal("no way to the bench"), null);
            check(npc.said == said0 + 2, "the next day: said again");
            h.succeed();
        } finally {
            HiredAquaristGameTests.cleanup(h, sp.getUUID());
        }
    }

    /** Point 10 (F25 b): the warnings of a tank stay single and immediate (also with the reports off). */
    @GameTest(template = EMPTY, batch = "bettacraft_m85_report_warn", timeoutTicks = 200)
    public static void aquaristWarningsStayImmediate(GameTestHelper h) {
        reportMode(h, org.overengineer.bettacraft.config.ServerConfig.ChatReports.OFF);
        HiredAquaristGameTests.floor(h);
        HiredAquaristGameTests.home(h);
        ServerPlayer sp = HiredAquaristGameTests.player(h);
        try {
            org.overengineer.bettacraft.tank.TankBlockEntity c = HiredAquaristGameTests.tank(h, 10, 4, sp.getUUID());
            HiredAquaristGameTests.betta(h, c, 5105);
            AquaristEntity npc = HiredAquaristGameTests.npc(h, sp);
            org.overengineer.bettacraft.tank.TankInteractions.changeWater(h.getLevel(), c, -(long) (c.getTank().capacityMb() * 0.7));
            int said0 = npc.said;
            HiredAquaristGameTests.run(h, npc, AquaristWork.Kind.TEND, c);
            check(npc.said == said0 + 1 && saidText(npc).contains("message.bettacraft.aquarist.warning("), "the warning at once: " + saidText(npc));
            check(npc.reportsSaid == 0 && npc.reportSize() == 0, "not in a report");
            h.succeed();
        } finally {
            HiredAquaristGameTests.cleanup(h, sp.getUUID());
        }
    }
}
