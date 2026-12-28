package org.overengineer.bettacraft.gametest;

import java.util.List;
import net.minecraft.core.BlockPos;
import org.overengineer.bettacraft.gametest.framework.GameTest;
import org.overengineer.bettacraft.gametest.framework.GameTestFailure;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.item.alchemy.Potions;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.item.crafting.SingleRecipeInput;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.AbstractFurnaceBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import org.overengineer.bettacraft.gametest.framework.GameTestHolder;
import org.overengineer.bettacraft.gametest.framework.PrefixGameTestTemplate;
import org.overengineer.bettacraft.BettaCraft;
import org.overengineer.bettacraft.aquarist.AquaristCook;
import org.overengineer.bettacraft.aquarist.AquaristEntity;
import org.overengineer.bettacraft.aquarist.AquaristFood;
import org.overengineer.bettacraft.aquarist.AquaristTask;
import org.overengineer.bettacraft.aquarist.AquaristWork;
import org.overengineer.bettacraft.config.Feature;
import org.overengineer.bettacraft.config.FeatureContent;
import org.overengineer.bettacraft.config.Features;
import org.overengineer.bettacraft.food.CultureJarsBlockEntity;
import org.overengineer.bettacraft.food.FoodBenchBlock;
import org.overengineer.bettacraft.platform.item.IItemHandler;
import org.overengineer.bettacraft.registry.ModBlocks;
import org.overengineer.bettacraft.registry.ModItems;
import org.overengineer.bettacraft.registry.ModTags;
import org.overengineer.bettacraft.tank.TankBlockEntity;

/**
 * M84.1: the food bench in every shape (F1), the hay infusion (F2), salt (F3), the plant chest (F4) and the aquarist who makes the
 * food himself (point 5, F5 to F11): furnaces near his workplace, a busy furnace of the player left alone, from raw materials over
 * several rounds, what is missing; each switch off.
 */
@GameTestHolder(BettaCraft.MOD_ID)
@PrefixGameTestTemplate(false)
public final class M841GameTests {
    private static final String EMPTY = "empty_32x10x32";

    private M841GameTests() {}

    private static void check(boolean ok, String what) {
        if (!ok) throw new GameTestFailure(what);
    }

    private static void switchOff(GameTestHelper h, Feature f) {
        boolean was = Features.own(f);
        Features.set(f, false);
        TestGuards.atEnd(h, () -> Features.set(f, was));
    }

    private static void bench(GameTestHelper h, BlockPos p) {
        h.getLevel().setBlockAndUpdate(h.absolutePos(p), ModBlocks.FOOD_BENCH.get().getStateForPlacement(
                new net.minecraft.world.item.context.DirectionalPlaceContext(h.getLevel(), h.absolutePos(p), net.minecraft.core.Direction.DOWN, ItemStack.EMPTY,
                        net.minecraft.core.Direction.UP)));
    }

    private static BlockState at(GameTestHelper h, BlockPos p) {
        return h.getBlockState(p);
    }

    // ------------------------------------------------------------------ F1: the bench in every shape

    /** L, T, cross, U and 2x2: the sides join, the inner corners only where the bench diagonally there is one too, also later. */
    @GameTest(template = EMPTY, batch = "bettacraft_m841_bench", timeoutTicks = 100)
    public static void benchShapesJoin(GameTestHelper h) {
        HiredAquaristGameTests.floor(h);
        // L: (2,2) (3,2) (2,3)
        BlockPos l = new BlockPos(2, 1, 2);
        bench(h, l);
        bench(h, l.east());
        bench(h, l.south());
        BlockState c = at(h, l);
        check(c.getValue(FoodBenchBlock.EAST) && c.getValue(FoodBenchBlock.SOUTH) && !c.getValue(FoodBenchBlock.NORTH) && !c.getValue(FoodBenchBlock.WEST), "L corner: east and south");
        check(!c.getValue(FoodBenchBlock.SOUTH_EAST), "L: no inner corner without the bench diagonally there");
        // the fourth block makes a 2x2: every block gets its inner corner (also the ones placed before)
        bench(h, l.east().south());
        check(at(h, l).getValue(FoodBenchBlock.SOUTH_EAST) && at(h, l.east()).getValue(FoodBenchBlock.SOUTH_WEST)
                && at(h, l.south()).getValue(FoodBenchBlock.NORTH_EAST) && at(h, l.east().south()).getValue(FoodBenchBlock.NORTH_WEST), "2x2: four inner corners");
        // breaking it again takes the corners back
        h.setBlock(l.east().south(), Blocks.AIR);
        check(!at(h, l).getValue(FoodBenchBlock.SOUTH_EAST), "back to an L: no inner corner");
        // T: (10,2)(11,2)(12,2) and (11,3)
        BlockPos t = new BlockPos(10, 1, 2);
        for (int i = 0; i < 3; i++) bench(h, t.east(i));
        bench(h, t.east().south());
        BlockState mid = at(h, t.east());
        check(mid.getValue(FoodBenchBlock.EAST) && mid.getValue(FoodBenchBlock.WEST) && mid.getValue(FoodBenchBlock.SOUTH) && !mid.getValue(FoodBenchBlock.NORTH), "T: three sides");
        check(!mid.getValue(FoodBenchBlock.SOUTH_EAST) && !mid.getValue(FoodBenchBlock.SOUTH_WEST), "T: no inner corners");
        // cross: (20,3) and its four neighbours
        BlockPos x = new BlockPos(20, 1, 3);
        bench(h, x);
        for (var d : net.minecraft.core.Direction.Plane.HORIZONTAL) bench(h, x.relative(d));
        BlockState cx = at(h, x);
        check(cx.getValue(FoodBenchBlock.NORTH) && cx.getValue(FoodBenchBlock.EAST) && cx.getValue(FoodBenchBlock.SOUTH) && cx.getValue(FoodBenchBlock.WEST), "cross: four sides");
        check(FoodBenchBlock.group(h.getLevel(), h.absolutePos(x)).size() == 5, "cross: one table of five");
        // U: (2,10)(2,11)(3,11)(4,11)(4,10)
        BlockPos u = new BlockPos(2, 1, 10);
        for (BlockPos p : List.of(u, u.south(), u.south().east(), u.south().east(2), u.east(2))) bench(h, p);
        check(FoodBenchBlock.group(h.getLevel(), h.absolutePos(u)).size() == 5, "U: one table of five");
        check(!at(h, u.south()).getValue(FoodBenchBlock.NORTH_EAST), "U: the gap of the U is no inner corner");
        h.succeed();
    }

    // ------------------------------------------------------------------ F2, F3: hay infusion, salt

    /** The hay infusion takes 1.5 times as long as an infusoria culture, then gives infusoria; its recipe; off: it rests. */
    @GameTest(template = EMPTY, batch = "bettacraft_m841_hay", timeoutTicks = 100)
    public static void hayInfusionRipensSlower(GameTestHelper h) {
        var level = h.getLevel();
        var hay = ModItems.HAY_INFUSION.get();
        check(hay.duration() == Math.round(ModItems.INFUSORIA_CULTURE.get().duration() * 1.5), "1.5 times as long: " + hay.duration());
        long now = level.getGameTime();
        ItemStack s = new ItemStack(hay);
        s.set(org.overengineer.bettacraft.registry.ModDataComponents.CULTURE_START.get(), now - ModItems.INFUSORIA_CULTURE.get().duration() - 10);
        check(hay.ripenAt(s, level, h.absolutePos(new BlockPos(1, 2, 1))) == null, "not ripe after the time of an infusoria culture");
        s.set(org.overengineer.bettacraft.registry.ModDataComponents.CULTURE_START.get(), now - hay.duration() - 10);
        ItemStack ripe = hay.ripenAt(s, level, h.absolutePos(new BlockPos(1, 2, 1)));
        check(ripe != null && ripe.is(ModItems.INFUSORIA.get()), "ripe: infusoria");
        ItemStack water = PotionContents.createItemStack(Items.POTION, Potions.WATER);
        var r = level.recipeAccess().getRecipeFor(RecipeType.CRAFTING, CraftingInput.of(2, 1, List.of(water, new ItemStack(Items.WHEAT))), level);
        check(r.isPresent() && r.get().value().assemble(null, level.registryAccess()).is(hay), "water bottle + wheat = hay infusion");
        switchOff(h, Feature.HAY_INFUSION);
        check(hay.ripenAt(s, level, h.absolutePos(new BlockPos(1, 2, 1))) == null, "off: the hay infusion rests");
        h.succeed();
    }

    /** Salt water bottle and sea water from any salt; sea salt from calcite and dripstone in a furnace; off: the recipe's feature. */
    @GameTest(template = EMPTY, batch = "bettacraft_m841_salt", timeoutTicks = 100)
    public static void saltWithoutTheSea(GameTestHelper h) {
        var level = h.getLevel();
        ItemStack water = PotionContents.createItemStack(Items.POTION, Potions.WATER);
        var r = level.recipeAccess().getRecipeFor(RecipeType.CRAFTING, CraftingInput.of(2, 1, List.of(water, new ItemStack(ModItems.SEA_SALT.get()))), level);
        check(r.isPresent() && r.get().value().assemble(null, level.registryAccess()).is(ModItems.SALT_WATER_BOTTLE.get()), "water bottle + sea salt = salt water bottle");
        var b = level.recipeAccess().getRecipeFor(RecipeType.CRAFTING, CraftingInput.of(2, 1, List.of(new ItemStack(Items.WATER_BUCKET), new ItemStack(ModItems.SEA_SALT.get()))), level);
        check(b.isPresent() && b.get().value().assemble(null, level.registryAccess()).is(ModItems.SEA_WATER_BUCKET.get()), "water bucket + salt = sea water");
        for (var block : List.of(Items.CALCITE, Items.DRIPSTONE_BLOCK)) {
            var s = level.recipeAccess().getRecipeFor(RecipeType.SMELTING, new SingleRecipeInput(new ItemStack(block)), level);
            check(s.isPresent() && s.get().value().assemble(null, level.registryAccess()).is(ModItems.SEA_SALT.get()), block + " in a furnace = sea salt");
        }
        check(FeatureContent.ofRecipe("sea_salt_from_calcite", "sea_salt", "minecraft:smelting").contains(Feature.MINERAL_SALT), "the furnace salt has its switch");
        switchOff(h, Feature.MINERAL_SALT);
        check(!Features.enabled(Feature.MINERAL_SALT), "off");
        h.succeed();
    }

    /** The salt of another mod (Mekanism, in the -Ppower group) is in #bettacraft:salt and makes salt water (skipped without it). */
    @GameTest(template = EMPTY, batch = "bettacraft_m841_salt_mod", timeoutTicks = 100)
    public static void saltOfOtherMods(GameTestHelper h) {
        if (!TestGuards.needs(h, "mekanism")) return;
        var level = h.getLevel();
        var salt = net.minecraft.core.registries.BuiltInRegistries.ITEM.getValue(net.minecraft.resources.Identifier.fromNamespaceAndPath("mekanism", "salt"));
        check(new ItemStack(salt).is(ModTags.SALT), "mekanism:salt is salt");
        ItemStack water = PotionContents.createItemStack(Items.POTION, Potions.WATER);
        var r = level.recipeAccess().getRecipeFor(RecipeType.CRAFTING, CraftingInput.of(2, 1, List.of(water, new ItemStack(salt))), level);
        check(r.isPresent() && r.get().value().assemble(null, level.registryAccess()).is(ModItems.SALT_WATER_BOTTLE.get()), "water bottle + Mekanism salt = salt water bottle");
        h.succeed();
    }

    // ------------------------------------------------------------------ F4: the plant chest

    /** Trimmed plants go into the plant chest; unset or full: into his chest; off: into his chest. */
    @GameTest(template = EMPTY, batch = "bettacraft_m841_plants", timeoutTicks = 200)
    public static void plantChest(GameTestHelper h) {
        HiredAquaristGameTests.floor(h);
        HiredAquaristGameTests.home(h);
        ServerPlayer sp = HiredAquaristGameTests.player(h);
        try {
            AquaristEntity npc = HiredAquaristGameTests.npc(h, sp);
            IItemHandler chest = HiredAquaristGameTests.chest(h);
            BlockPos pc = new BlockPos(10, 1, 4);
            h.setBlock(pc, Blocks.CHEST);
            IItemHandler plants = org.overengineer.bettacraft.platform.Platform.get().itemHandler(h.getLevel(), h.absolutePos(pc), null);
            var plantItem = ModItems.AQUATIC_PLANTS.values().iterator().next().get();
            // unset: into his chest
            npc.bag().setStackInSlot(0, new ItemStack(plantItem, 3));
            AquaristWork.perform(h.getLevel(), npc, new AquaristWork.Job(AquaristWork.Kind.DEPOSIT, null));
            check(HiredAquaristGameTests.count(chest, plantItem) == 3, "unset: the plants in his chest");
            // set: into the plant chest, the food into his chest
            npc.setPlantChest(h.absolutePos(pc));
            npc.bag().setStackInSlot(0, new ItemStack(plantItem, 2));
            npc.bag().setStackInSlot(1, new ItemStack(ModItems.BETTA_PELLETS.get(), 4));
            AquaristWork.perform(h.getLevel(), npc, new AquaristWork.Job(AquaristWork.Kind.DEPOSIT, null));
            check(HiredAquaristGameTests.count(plants, plantItem) == 2 && HiredAquaristGameTests.count(chest, plantItem) == 3, "set: the plants in the plant chest");
            check(HiredAquaristGameTests.count(chest, ModItems.BETTA_PELLETS.get()) == 4 && HiredAquaristGameTests.count(plants, ModItems.BETTA_PELLETS.get()) == 0, "set: the food in his chest");
            // full: into his chest
            for (int i = 0; i < plants.getSlots(); i++) plants.extractItem(i, 64, false);
            for (int i = 0; i < plants.getSlots(); i++) plants.insertItem(i, new ItemStack(Items.COBBLESTONE, 64), false);
            npc.bag().setStackInSlot(0, new ItemStack(plantItem, 1));
            AquaristWork.perform(h.getLevel(), npc, new AquaristWork.Job(AquaristWork.Kind.DEPOSIT, null));
            check(HiredAquaristGameTests.count(chest, plantItem) == 4 && HiredAquaristGameTests.count(plants, plantItem) == 0, "full: into his chest");
            // the menu shows it
            var view = org.overengineer.bettacraft.aquarist.AquaristMenu.view(sp, npc);
            check(view.contains("plant_chest"), "the menu shows the plant chest");
            // off: into his chest again
            for (int i = 0; i < plants.getSlots(); i++) plants.extractItem(i, 64, false);
            switchOff(h, Feature.AQUARIST_PLANT_CHEST);
            npc.bag().setStackInSlot(0, new ItemStack(plantItem, 1));
            AquaristWork.perform(h.getLevel(), npc, new AquaristWork.Job(AquaristWork.Kind.DEPOSIT, null));
            check(HiredAquaristGameTests.count(chest, plantItem) == 5 && HiredAquaristGameTests.count(plants, plantItem) == 0, "off: into his chest");
            h.succeed();
        } finally {
            HiredAquaristGameTests.cleanup(h, sp.getUUID());
        }
    }

    // ------------------------------------------------------------------ point 5: he makes the food himself

    /** One food round as he walks it: chest, water, bench, furnaces, chest. */
    static AquaristFood.Need round(GameTestHelper h, AquaristEntity npc) {
        AquaristFood.Need n = AquaristFood.due(h.getLevel(), npc);
        npc.setFoodRound(n);
        if (n == null) return null;
        AquaristWork.perform(h.getLevel(), npc, new AquaristWork.Job(AquaristWork.Kind.FETCH_FOOD_SUPPLIES, null));
        if (n.plan() != null && n.plan().water != null) AquaristWork.perform(h.getLevel(), npc, new AquaristWork.Job(AquaristWork.Kind.FOOD_FILL, null, null, n.plan().water));
        AquaristWork.perform(h.getLevel(), npc, new AquaristWork.Job(AquaristWork.Kind.FOOD_WORK, null, null, n.bench().getFirst()));
        if (n.plan() != null) for (BlockPos f : n.plan().furnaces()) AquaristWork.perform(h.getLevel(), npc, new AquaristWork.Job(AquaristWork.Kind.FOOD_FURNACE, null, null, f));
        AquaristWork.perform(h.getLevel(), npc, new AquaristWork.Job(AquaristWork.Kind.DEPOSIT, null));
        return n;
    }

    /** A furnace that finished everything in it (the test does not wait ten seconds per item). */
    static void finish(GameTestHelper h, BlockPos p) {
        AbstractFurnaceBlockEntity f = (AbstractFurnaceBlockEntity) h.getLevel().getBlockEntity(h.absolutePos(p));
        ItemStack in = f.getItem(0);
        if (in.isEmpty()) return;
        var r = h.getLevel().recipeAccess().getRecipeFor(RecipeType.SMELTING, new SingleRecipeInput(in), h.getLevel());
        check(r.isPresent(), "a recipe for " + in);
        f.setItem(2, r.get().value().assemble(null, h.getLevel().registryAccess()).copyWithCount(in.getCount()));
        f.setItem(0, ItemStack.EMPTY);
    }

    /**
     * From raw materials (water near the bench, glass bottles, wheat, kelp, cod, artemia cysts, sea salt, coal) over several rounds:
     * bottles filled, salt water and cultures crafted and put on the bench, kelp smelted in a furnace 14 blocks from his basin (not at
     * the bench) with coal from his chest, the dried kelp taken out and the food maker loaded with pellets; a busy furnace of the
     * player is not touched; a missing thing is reported; off: level 3 makes nothing.
     */
    @GameTest(template = EMPTY, batch = "bettacraft_m841_cook", timeoutTicks = 400)
    public static void aquaristMakesFoodFromRawMaterials(GameTestHelper h) {
        HiredAquaristGameTests.floor(h);
        HiredAquaristGameTests.home(h);
        ServerPlayer sp = HiredAquaristGameTests.player(h);
        try {
            TankBlockEntity tank = HiredAquaristGameTests.tank(h, 22, 22, sp.getUUID());
            HiredAquaristGameTests.betta(h, tank, 84101);
            BlockPos b0 = new BlockPos(8, 1, 10);
            for (int i = 0; i < 3; i++) bench(h, b0.east(i));
            BlockPos makerAt = b0.north();
            h.setBlock(makerAt, ModBlocks.FOOD_MAKER.get().defaultBlockState());
            // water near the bench (2x2: endless), a furnace 14 blocks from the basin, a busy furnace of the player
            for (BlockPos w : List.of(new BlockPos(13, 1, 12), new BlockPos(14, 1, 12), new BlockPos(13, 1, 13), new BlockPos(14, 1, 13))) h.setBlock(w, Blocks.WATER);
            BlockPos furnace = new BlockPos(18, 1, 4), busy = new BlockPos(18, 1, 7);
            h.setBlock(furnace, Blocks.FURNACE);
            h.setBlock(busy, Blocks.FURNACE);
            AbstractFurnaceBlockEntity player = (AbstractFurnaceBlockEntity) h.getLevel().getBlockEntity(h.absolutePos(busy));
            player.setItem(0, new ItemStack(Items.RAW_IRON, 3));
            IItemHandler chest = HiredAquaristGameTests.chest(h);
            HiredAquaristGameTests.put(chest, new ItemStack(Items.GLASS_BOTTLE, 16));
            HiredAquaristGameTests.put(chest, new ItemStack(Items.WHEAT, 16));
            HiredAquaristGameTests.put(chest, new ItemStack(Items.KELP, 16));
            HiredAquaristGameTests.put(chest, new ItemStack(Items.COD, 8));
            HiredAquaristGameTests.put(chest, new ItemStack(ModItems.ARTEMIA_CYSTS.get(), 4));
            HiredAquaristGameTests.put(chest, new ItemStack(ModItems.SEA_SALT.get(), 4));
            HiredAquaristGameTests.put(chest, new ItemStack(Items.COAL, 8));
            AquaristEntity npc = HiredAquaristGameTests.npc(h, sp);
            for (int i = 0; i < npc.bag().getSlots(); i++) npc.bag().setStackInSlot(i, ItemStack.EMPTY);
            check(npc.taskLevel(AquaristTask.FOOD) == 3, "F7: the task Food starts on level 3");
            check(AquaristCook.on(npc), "he makes food himself");
            // round 1
            AquaristFood.Need n1 = round(h, npc);
            check(n1 != null && n1.plan() != null, "a food round with a plan");
            var p1 = n1.plan();
            check(!p1.fills.isEmpty(), "he fills bottles at the water: " + p1);
            check(p1.crafts.stream().anyMatch(c -> c.result().is(ModItems.SALT_WATER_BOTTLE.get())), "he crafts salt water: " + p1);
            check(p1.crafts.stream().anyMatch(c -> c.result().is(ModItems.HAY_INFUSION.get()) || c.result().is(ModItems.ARTEMIA_CULTURE.get())), "he crafts cultures: " + p1);
            check(p1.loads.containsKey(h.absolutePos(furnace)), "he loads the furnace 14 blocks away: " + p1);
            AbstractFurnaceBlockEntity f = (AbstractFurnaceBlockEntity) h.getLevel().getBlockEntity(h.absolutePos(furnace));
            check(f.getItem(0).is(Items.KELP) && f.getItem(1).is(Items.COAL), "kelp and coal in the furnace: " + f.getItem(0) + " " + f.getItem(1));
            check(player.getItem(0).is(Items.RAW_IRON) && player.getItem(0).getCount() == 3 && player.getItem(1).isEmpty(), "the busy furnace of the player is untouched");
            check(!p1.loads.containsKey(h.absolutePos(busy)), "no load for the busy furnace");
            boolean jars = false;
            for (int i = 0; i < 3; i++) if (h.getLevel().getBlockEntity(h.absolutePos(b0.east(i).above())) instanceof CultureJarsBlockEntity j && !j.jars().isEmpty()) jars = true;
            check(jars, "cultures stand on the bench");
            // the furnace finishes; round 2 takes the dried kelp out (his own result), round 3 loads the food maker
            finish(h, furnace);
            npc.setLastFoodRound(Long.MIN_VALUE / 2);
            round(h, npc);
            check(f.getItem(2).isEmpty(), "he took his dried kelp out");
            check(HiredAquaristGameTests.count(chest, Items.DRIED_KELP) > 0, "the dried kelp is in his chest");
            round(h, npc);
            var maker = (org.overengineer.bettacraft.food.FoodMakerBlockEntity) h.getLevel().getBlockEntity(h.absolutePos(makerAt));
            boolean loaded = false;
            for (int i = 0; i < org.overengineer.bettacraft.food.FoodMakerBlockEntity.INPUTS; i++) if (!maker.items().getStackInSlot(i).isEmpty()) loaded = true;
            check(loaded, "the food maker is loaded with a food his tanks need");
            check(player.getItem(0).getCount() == 3, "still untouched");
            // nothing for the swamp: he says what is missing (no swamp water here), the bench says it too
            check(!npc.foodMissing().isEmpty(), "he knows what is missing: " + npc.foodMissing());
            check(AquaristFood.benchStatus(h.getLevel(), FoodBenchBlock.group(h.getLevel(), h.absolutePos(b0))) != null, "the bench names him");
            // F6: the stock in his menu
            npc.setFoodStock(100);
            check(npc.foodStock() == AquaristCook.STOCK_MAX, "the stock is at most 64");
            // level 2: he makes nothing himself; off: level 3 makes nothing either
            npc.setTaskLevel(AquaristTask.FOOD, 2);
            check(!AquaristCook.on(npc), "level 2 makes nothing");
            npc.setTaskLevel(AquaristTask.FOOD, 3);
            switchOff(h, Feature.AQUARIST_FOOD_MAKING);
            check(!AquaristCook.on(npc), "off: level 3 makes nothing");
            AquaristFood.Need off = AquaristFood.due(h.getLevel(), npc);
            check(off == null || off.plan() == null, "off: no plan");
            h.succeed();
        } finally {
            HiredAquaristGameTests.cleanup(h, sp.getUUID());
        }
    }

    /** F11: a furnace with fuel in it and empty input and output: he uses its fuel and adds none of his. */
    @GameTest(template = EMPTY, batch = "bettacraft_m841_fuel", timeoutTicks = 200)
    public static void aquaristUsesTheFuelInAFurnace(GameTestHelper h) {
        HiredAquaristGameTests.floor(h);
        HiredAquaristGameTests.home(h);
        ServerPlayer sp = HiredAquaristGameTests.player(h);
        try {
            TankBlockEntity tank = HiredAquaristGameTests.tank(h, 22, 22, sp.getUUID());
            HiredAquaristGameTests.betta(h, tank, 84102);
            BlockPos b0 = new BlockPos(8, 1, 10);
            bench(h, b0);
            h.setBlock(b0.north(), ModBlocks.FOOD_MAKER.get().defaultBlockState());
            BlockPos furnace = new BlockPos(16, 1, 4);
            h.setBlock(furnace, Blocks.FURNACE);
            AbstractFurnaceBlockEntity f = (AbstractFurnaceBlockEntity) h.getLevel().getBlockEntity(h.absolutePos(furnace));
            f.setItem(1, new ItemStack(Items.COAL, 4));
            IItemHandler chest = HiredAquaristGameTests.chest(h);
            HiredAquaristGameTests.put(chest, new ItemStack(Items.KELP, 8));
            HiredAquaristGameTests.put(chest, new ItemStack(Items.WHEAT, 8));
            HiredAquaristGameTests.put(chest, new ItemStack(Items.COD, 4));
            HiredAquaristGameTests.put(chest, new ItemStack(Items.CHARCOAL, 8));
            AquaristEntity npc = HiredAquaristGameTests.npc(h, sp);
            for (int i = 0; i < npc.bag().getSlots(); i++) npc.bag().setStackInSlot(i, ItemStack.EMPTY);
            AquaristFood.Need n = round(h, npc);
            check(f.getItem(0).is(Items.KELP), "kelp in the furnace: " + f.getItem(0) + " " + (n == null ? "no round" : n.plan()) + " missing " + npc.foodMissing() + " chest kelp " + HiredAquaristGameTests.count(chest, Items.KELP) + " loads " + (n == null ? "" : n.plan().loads) + " furnace at " + h.absolutePos(furnace) + " fetch " + (n == null ? "" : n.fetch().size()));
            check(f.getItem(1).is(Items.COAL) && f.getItem(1).getCount() == 4, "the coal in it is used, nothing added: " + f.getItem(1));
            check(HiredAquaristGameTests.count(chest, Items.CHARCOAL) == 8, "his charcoal stays in the chest");
            h.succeed();
        } finally {
            HiredAquaristGameTests.cleanup(h, sp.getUUID());
        }
    }

    // ------------------------------------------------------------------ M84.1 additions: points 9 to 11

    /**
     * Point 9 (F12 a), M84.2 (F14): a bucket of sea water boils to a bucket of salt (four sea salt at the crafting table), a salt water
     * bottle to a bottle of salt; the container stays in the result, nothing lies on the furnace (the M84.1 furnace rule is gone).
     */
    @GameTest(template = EMPTY, batch = "bettacraft_m841_boil", timeoutTicks = 500)
    public static void seaWaterBoilsToSalt(GameTestHelper h) {
        var level = h.getLevel();
        var bucket = level.recipeAccess().getRecipeFor(RecipeType.SMELTING, new SingleRecipeInput(new ItemStack(ModItems.SEA_WATER_BUCKET.get())), level);
        check(bucket.isPresent() && bucket.get().value().assemble(null, level.registryAccess()).is(ModItems.SALT_BUCKET.get()), "a bucket of sea water gives a bucket of salt");
        var bottle = level.recipeAccess().getRecipeFor(RecipeType.SMELTING, new SingleRecipeInput(new ItemStack(ModItems.SALT_WATER_BOTTLE.get())), level);
        check(bottle.isPresent() && bottle.get().value().assemble(null, level.registryAccess()).is(ModItems.SALT_BOTTLE.get()), "a salt water bottle gives a bottle of salt");
        check(FeatureContent.ofRecipe("salt_bucket", "salt_bucket", "minecraft:smelting").contains(Feature.MINERAL_SALT), "its switch");
        HiredAquaristGameTests.floor(h);
        BlockPos fp = new BlockPos(4, 1, 4), fp2 = new BlockPos(8, 1, 4);
        h.setBlock(fp, Blocks.FURNACE);
        h.setBlock(fp2, Blocks.FURNACE);
        AbstractFurnaceBlockEntity f = (AbstractFurnaceBlockEntity) level.getBlockEntity(h.absolutePos(fp));
        f.setItem(0, new ItemStack(ModItems.SEA_WATER_BUCKET.get()));
        f.setItem(1, new ItemStack(Items.COAL));
        // two bottles: two bottles of salt, nothing dropped
        AbstractFurnaceBlockEntity f2 = (AbstractFurnaceBlockEntity) level.getBlockEntity(h.absolutePos(fp2));
        f2.setItem(0, new ItemStack(ModItems.SALT_WATER_BOTTLE.get(), 2));
        f2.setItem(1, new ItemStack(Items.COAL));
        h.succeedWhen(() -> {
            check(f.getItem(2).is(ModItems.SALT_BUCKET.get()) && f.getItem(0).isEmpty(), "a bucket of salt out, the input empty: " + f.getItem(2) + " " + f.getItem(0));
            check(f2.getItem(2).is(ModItems.SALT_BOTTLE.get()) && f2.getItem(2).getCount() == 2 && f2.getItem(0).isEmpty(), "two bottles of salt: " + f2.getItem(2));
            var drops = level.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class, new net.minecraft.world.phys.AABB(h.absolutePos(fp2)).inflate(6));
            check(drops.isEmpty(), "nothing on the furnaces: " + drops);
        });
    }

    /** Point 10 (F13 a): a tubifex dish and a daphnia barrel 12 blocks from his workplace: water, mud, starters, food. */
    @GameTest(template = EMPTY, batch = "bettacraft_m841_cultures", timeoutTicks = 300)
    public static void aquaristKeepsLiveCulturesRunning(GameTestHelper h) {
        HiredAquaristGameTests.floor(h);
        HiredAquaristGameTests.home(h);
        ServerPlayer sp = HiredAquaristGameTests.player(h);
        try {
            TankBlockEntity tank = HiredAquaristGameTests.tank(h, 22, 22, sp.getUUID());
            HiredAquaristGameTests.betta(h, tank, 84103);
            bench(h, new BlockPos(8, 1, 10));
            for (BlockPos w : List.of(new BlockPos(13, 1, 12), new BlockPos(14, 1, 12), new BlockPos(13, 1, 13), new BlockPos(14, 1, 13))) h.setBlock(w, Blocks.WATER);
            BlockPos dish = new BlockPos(16, 1, 4), barrel = new BlockPos(16, 1, 7);
            h.setBlock(dish, ModBlocks.TUBIFEX_DISH.get());
            h.setBlock(barrel, ModBlocks.DAPHNIA_BARREL.get());
            var d = (org.overengineer.bettacraft.food.LiveCultureBlockEntity) h.getLevel().getBlockEntity(h.absolutePos(dish));
            var b = (org.overengineer.bettacraft.food.LiveCultureBlockEntity) h.getLevel().getBlockEntity(h.absolutePos(barrel));
            IItemHandler chest = HiredAquaristGameTests.chest(h);
            HiredAquaristGameTests.put(chest, new ItemStack(Items.BUCKET, 4));
            HiredAquaristGameTests.put(chest, new ItemStack(Items.MUD, 2));
            HiredAquaristGameTests.put(chest, new ItemStack(ModItems.TUBIFEX.get(), 2));
            HiredAquaristGameTests.put(chest, new ItemStack(ModItems.MULM.get(), 4));
            HiredAquaristGameTests.put(chest, new ItemStack(ModItems.DAPHNIA.get(), 2));
            HiredAquaristGameTests.put(chest, new ItemStack(ModItems.YEAST.get(), 4));
            HiredAquaristGameTests.put(chest, new ItemStack(Items.GLASS_BOTTLE, 8));
            AquaristEntity npc = HiredAquaristGameTests.npc(h, sp);
            for (int i = 0; i < npc.bag().getSlots(); i++) npc.bag().setStackInSlot(i, ItemStack.EMPTY);
            AquaristFood.Need n = round(h, npc);
            check(n != null && n.plan() != null && n.plan().cultures.containsKey(h.absolutePos(dish)), "the dish is looked after: " + (n == null ? null : n.plan()));
            check(d.water() > 0 && d.mud() && d.model().alive() && d.model().food > 0, "the dish: water " + d.water() + ", mud " + d.mud() + ", alive " + d.model().alive());
            check(b.water() > 0 && b.model().alive() && b.model().food > 0, "the barrel: water " + b.water() + ", alive " + b.model().alive() + " plan " + n.plan() + " care " + n.plan().cultures.get(h.absolutePos(barrel)).water + " fills " + n.plan().fills + " water " + n.plan().water + " dishwater " + d.water() + " fetch " + n.fetch().stream().map(w -> w.what() + w.count()).toList() + " chest buckets " + HiredAquaristGameTests.count(chest, Items.BUCKET) + "/" + HiredAquaristGameTests.count(chest, Items.WATER_BUCKET));
            check(HiredAquaristGameTests.count(chest, Items.BUCKET) + HiredAquaristGameTests.count(chest, Items.WATER_BUCKET) == 4, "the buckets came back");
            switchOff(h, Feature.AQUARIST_FOOD_MAKING);
            check(!AquaristCook.on(npc), "off: he keeps no cultures running");
            h.succeed();
        } finally {
            HiredAquaristGameTests.cleanup(h, sp.getUUID());
        }
    }

    /** Point 11 (F15 b, F16 a): a cow in the transport tub is a land animal, let out onto the ground and into water; a dolphin only into water. */
    @GameTest(template = EMPTY, batch = "bettacraft_m841_tub", timeoutTicks = 100)
    public static void transportTubTakesLandAnimals(GameTestHelper h) {
        HiredAquaristGameTests.floor(h);
        var level = h.getLevel();
        var cow = net.minecraft.world.entity.EntityType.COW.create(level, net.minecraft.world.entity.EntitySpawnReason.COMMAND);
        var dolphin = net.minecraft.world.entity.EntityType.DOLPHIN.create(level, net.minecraft.world.entity.EntitySpawnReason.COMMAND);
        ItemStack cowTub = org.overengineer.bettacraft.big.TransportTubItem.fillWith(cow);
        ItemStack dolphinTub = org.overengineer.bettacraft.big.TransportTubItem.fillWith(dolphin);
        check(org.overengineer.bettacraft.big.TransportTubItem.holdsLand(cowTub), "the cow is a land animal");
        check(!org.overengineer.bettacraft.big.TransportTubItem.holdsLand(dolphinTub), "the dolphin is a water animal");
        ItemStack old = cowTub.copy();
        var tag = old.get(net.minecraft.core.component.DataComponents.CUSTOM_DATA).copyTag();
        tag.remove(org.overengineer.bettacraft.big.TransportTubItem.LAND_KEY);
        old.set(net.minecraft.core.component.DataComponents.CUSTOM_DATA, net.minecraft.world.item.component.CustomData.of(tag));
        check(org.overengineer.bettacraft.big.TransportTubItem.holdsLand(old), "an older tub with a cow: land");
        BlockPos ground = h.absolutePos(new BlockPos(4, 0, 4));
        h.setBlock(new BlockPos(10, 1, 10), Blocks.WATER);
        BlockPos water = h.absolutePos(new BlockPos(10, 1, 10));
        check(ground.above().equals(org.overengineer.bettacraft.big.TransportTubItem.releaseAt(level, ground, true)), "the cow onto the ground");
        check(water.equals(org.overengineer.bettacraft.big.TransportTubItem.releaseAt(level, water, true)), "the cow into water too (F15 b)");
        check(org.overengineer.bettacraft.big.TransportTubItem.releaseAt(level, ground, false) == null, "the dolphin not onto the ground");
        check(water.equals(org.overengineer.bettacraft.big.TransportTubItem.releaseAt(level, water, false)), "the dolphin into water");
        cow.discard();
        dolphin.discard();
        h.succeed();
    }
}
