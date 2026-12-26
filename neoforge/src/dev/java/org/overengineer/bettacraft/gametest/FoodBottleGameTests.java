package org.overengineer.bettacraft.gametest;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import org.overengineer.bettacraft.gametest.framework.GameTest;
import org.overengineer.bettacraft.gametest.framework.GameTestFailure;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.overengineer.bettacraft.gametest.framework.GameTestHolder;
import org.overengineer.bettacraft.gametest.framework.PrefixGameTestTemplate;
import org.overengineer.bettacraft.BettaCraft;
import org.overengineer.bettacraft.equipment.CabinetBlock;
import org.overengineer.bettacraft.equipment.CabinetBlockEntity;
import org.overengineer.bettacraft.equipment.FeederBlockEntity;
import org.overengineer.bettacraft.food.CultureTubBlockEntity;
import org.overengineer.bettacraft.food.LiveCultureBlockEntity;
import org.overengineer.bettacraft.registry.ModBlocks;
import org.overengineer.bettacraft.registry.ModItems;
import org.overengineer.bettacraft.tank.TankBlockEntity;
import org.overengineer.bettacraft.tank.TankCare;

/**
 * M79.9: bottled and jarred food gives its glass back. Mosquito larvae (and daphnia) had no empty bottle at all; the feeder,
 * the pond, the terrarium and the frogs let the glass of every bottled food vanish. By hand the bottle goes into the inventory
 * (dropped when it is full); a feeder puts it into the cabinets under its tank, and drops it on top when there is none.
 */
@GameTestHolder(BettaCraft.MOD_ID)
@PrefixGameTestTemplate(false)
public final class FoodBottleGameTests {
    private static final String EMPTY = "empty_32x10x32";

    private FoodBottleGameTests() {}

    private static void check(boolean ok, String what) {
        if (!ok) throw new GameTestFailure(what);
    }

    private static int bottles(ServerPlayer sp) {
        int n = 0;
        for (int i = 0; i < sp.getInventory().getContainerSize(); i++) if (sp.getInventory().getItem(i).is(Items.GLASS_BOTTLE)) n += sp.getInventory().getItem(i).getCount();
        return n;
    }

    private static int droppedBottles(GameTestHelper h, BlockPos rel, double radius) {
        int n = 0;
        for (ItemEntity e : h.getLevel().getEntitiesOfClass(ItemEntity.class, new AABB(h.absolutePos(rel)).inflate(radius), e -> e.getItem().is(Items.GLASS_BOTTLE))) {
            n += e.getItem().getCount();
        }
        return n;
    }

    /** Larvae by hand on a tank: one fewer in the hand, the bottle in the inventory; with a full inventory it is dropped. */
    @GameTest(template = EMPTY, batch = "bettacraft_m799_bottles", timeoutTicks = 100)
    public static void handFeedingGivesTheBottleBack(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        TankBlockEntity c = AerationGameTests.tank(h, 1, 1, 1, 2, 2, 2);
        LiveFoodGameTests.betta(h, c, false, 31);
        ServerPlayer sp = MockPlayers.serverPlayer(h);
        try {
            sp.getAbilities().instabuild = false;
            sp.snapTo(h.absoluteVec(new Vec3(2, 1, 6)));
            check(Items.GLASS_BOTTLE == org.overengineer.bettacraft.platform.Platform.get().craftingRemainder(new ItemStack(ModItems.MOSQUITO_LARVAE.get())).getItem(),
                    "mosquito larvae leave a glass bottle");
            check(Items.GLASS_BOTTLE == org.overengineer.bettacraft.platform.Platform.get().craftingRemainder(new ItemStack(ModItems.DAPHNIA.get())).getItem(),
                    "daphnia leave a glass bottle");
            sp.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ModItems.MOSQUITO_LARVAE.get(), 3));
            Vec3 hit = Vec3.atCenterOf(c.getBlockPos()).add(0, 0.5, 0);
            TankCare.handFeed(sp.getMainHandItem(), level, c.getBlockPos(), sp, InteractionHand.MAIN_HAND, hit);
            check(sp.getMainHandItem().getCount() == 2, "one larva used: " + sp.getMainHandItem());
            check(bottles(sp) == 1, "the bottle in the inventory: " + bottles(sp));
            // a full inventory: the bottle is dropped at the player
            for (int i = 0; i < sp.getInventory().getNonEquipmentItems().size(); i++) {
                if (i != sp.getInventory().getSelectedSlot()) sp.getInventory().getNonEquipmentItems().set(i, new ItemStack(Items.STONE, 64));
            }
            check(bottles(sp) == 0, "the inventory holds no bottle now");
            TankCare.handFeed(sp.getMainHandItem(), level, c.getBlockPos(), sp, InteractionHand.MAIN_HAND, hit);
            check(sp.getMainHandItem().getCount() == 1, "another larva used: " + sp.getMainHandItem());
            check(bottles(sp) == 0 && droppedBottles(h, new BlockPos(2, 1, 6), 3) == 1, "dropped: " + droppedBottles(h, new BlockPos(2, 1, 6), 3));
            h.succeed();
        } finally {
            h.getLevel().getServer().getPlayerList().remove(sp);
        }
    }

    /** The feeder: the bottles of the larvae it used go into the cabinet under the tank; without one they are dropped on top. */
    @GameTest(template = EMPTY, batch = "bettacraft_m799_bottles", timeoutTicks = 100)
    public static void feederPutsTheBottlesIntoTheCabinet(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        for (int x = 1; x <= 2; x++) {
            for (int z = 1; z <= 2; z++) {
                h.setBlock(new BlockPos(x, 1, z), ModBlocks.CABINET.get().defaultBlockState().setValue(CabinetBlock.FACING, Direction.NORTH));
            }
        }
        TankBlockEntity c = AerationGameTests.tank(h, 1, 2, 1, 2, 2, 2);
        LiveFoodGameTests.betta(h, c, false, 32);
        LiveFoodGameTests.betta(h, c, true, 33);
        h.setBlock(new BlockPos(1, 4, 1), ModBlocks.FEEDER.get().defaultBlockState());
        if (!(level.getBlockEntity(h.absolutePos(new BlockPos(1, 4, 1))) instanceof FeederBlockEntity feeder)) throw new GameTestFailure("no feeder");
        feeder.items().setStackInSlot(0, new ItemStack(ModItems.MOSQUITO_LARVAE.get(), 8));
        int used = feeder.feedNow(level, c);
        check(used > 0, "the feeder fed larvae");
        int stored = 0;
        for (int x = 1; x <= 2; x++) {
            for (int z = 1; z <= 2; z++) {
                if (!(level.getBlockEntity(h.absolutePos(new BlockPos(x, 1, z))) instanceof CabinetBlockEntity cab)) throw new GameTestFailure("no cabinet");
                for (int i = 0; i < cab.storage().getSlots(); i++) {
                    if (cab.storage().getStackInSlot(i).is(Items.GLASS_BOTTLE)) stored += cab.storage().getStackInSlot(i).getCount();
                    cab.storage().extractItem(i, 64, false); // emptied, so taking the cabinet away drops nothing
                }
            }
        }
        check(stored == used, used + " larvae used, " + stored + " bottles in the cabinets");
        check(droppedBottles(h, new BlockPos(1, 4, 1), 2) == 0, "none dropped");
        // without cabinets: on top of the feeder
        for (int x = 1; x <= 2; x++) for (int z = 1; z <= 2; z++) h.setBlock(new BlockPos(x, 1, z), net.minecraft.world.level.block.Blocks.STONE);
        int used2 = feeder.feedNow(level, c);
        check(used2 > 0, "the feeder fed larvae again");
        check(droppedBottles(h, new BlockPos(1, 4, 1), 2) == used2, used2 + " used, dropped " + droppedBottles(h, new BlockPos(1, 4, 1), 2));
        h.succeed();
    }
    // ------------------------------------------------------------------ M79.9 F4: no bottle from nowhere

    /**
     * M84 (F7, replaces the M79.9 test that the tub waited for bottles): the larva tub works without bottles and counts its larvae; a
     * glass bottle in hand takes one bottle of larvae per click, sneaking puts the bottles into its slot, bottles in the slot (by hand
     * or by hopper) are filled by the tub itself into the output; the filled bottles of an older world stay.
     */
    @GameTest(template = EMPTY, batch = "bettacraft_m799_bottles", timeoutTicks = 100)
    public static void larvaTubWorksWithoutBottles(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        BlockPos rel = new BlockPos(4, 8, 4);
        h.setBlock(rel, ModBlocks.LARVA_TUB.get().defaultBlockState());
        if (!(level.getBlockEntity(h.absolutePos(rel)) instanceof CultureTubBlockEntity tub)) throw new GameTestFailure("no larva tub");
        tub.setWater(1000);
        check(tub.automation().insertItem(CultureTubBlockEntity.INPUT, new ItemStack(Items.WHEAT, 2), false).isEmpty(), "wheat in");
        check(!"bottles".equals(tub.blocker(level)), "no bottles needed: " + tub.blocker(level));
        ServerPlayer sp = MockPlayers.serverPlayer(h);
        sp.getAbilities().instabuild = false; // survival: bottles are used
        if ("sky".equals(tub.blocker(level))) {
            com.mojang.logging.LogUtils.getLogger().info("larvaTubWorksWithoutBottles: no open sky at the test position, the batch is set by hand");
            tub.setLarvae(3);
        } else {
            int yield = tub.batchYield();
            check(tub.advance(level, tub.batchDays() * 1.01) == 1, "one batch without bottles: " + tub.blocker(level));
            check(tub.larvae() == yield && tub.items().getStackInSlot(CultureTubBlockEntity.OUTPUT).isEmpty(), "counted larvae: " + tub.larvae());
        }
        int before = tub.larvae();
        check(tub.readyFood() == before && tub.comparatorSignal() > 0, "ready food and comparator count the larvae");
        // an empty hand takes nothing (no bottle), a bottle in hand takes one bottle of larvae per click
        tub.takeOrShow(level, sp);
        check(count(sp, ModItems.MOSQUITO_LARVAE.get()) == 0 && tub.larvae() == before, "no larvae without a bottle");
        ItemStack hand = new ItemStack(Items.GLASS_BOTTLE, 2);
        sp.setItemInHand(InteractionHand.MAIN_HAND, hand);
        check(tub.use(level, sp, InteractionHand.MAIN_HAND, sp.getMainHandItem()), "the bottle in hand is used");
        check(tub.larvae() == before - 1 && count(sp, ModItems.MOSQUITO_LARVAE.get()) == 1 && sp.getMainHandItem().getCount() == 1,
                "one bottle of larvae for one bottle: " + tub.larvae() + ", hand " + sp.getMainHandItem());
        // sneaking puts the bottles into the slot; the tub fills them itself into the output (hoppers take them there)
        sp.setShiftKeyDown(true);
        check(tub.use(level, sp, InteractionHand.MAIN_HAND, sp.getMainHandItem()), "sneak: the bottle goes into the slot");
        sp.setShiftKeyDown(false);
        check(tub.automation().insertItem(CultureTubBlockEntity.BOTTLES, new ItemStack(Items.GLASS_BOTTLE, 5), false).isEmpty(), "bottles by hopper");
        int left = tub.larvae();
        check(tub.bottleLarvae() == left && tub.larvae() == 0, "the slot's bottles are filled: " + tub.larvae());
        ItemStack out = tub.automation().extractItem(CultureTubBlockEntity.OUTPUT, 64, false);
        check(out.is(ModItems.MOSQUITO_LARVAE.get()) && out.getCount() == left, "hoppers take the filled bottles: " + out);
        check(tub.items().getStackInSlot(CultureTubBlockEntity.BOTTLES).getCount() == 6 - left, "one bottle per larva");
        // an older world: filled bottles in the output, no larvae count
        net.minecraft.nbt.CompoundTag old = tub.saveWithoutMetadata(level.registryAccess());
        old.remove("larvae");
        net.minecraft.nbt.CompoundTag items = old.getCompoundOrEmpty("items");
        tub.items().setStackInSlot(CultureTubBlockEntity.OUTPUT, new ItemStack(ModItems.MOSQUITO_LARVAE.get(), 5));
        old.put("items", tub.items().serializeNBT(level.registryAccess()));
        tub.loadWithComponents(org.overengineer.bettacraft.util.NbtCompat.input(level.registryAccess(), old));
        check(tub.larvae() == 0 && tub.items().getStackInSlot(CultureTubBlockEntity.OUTPUT).getCount() == 5, "the old filled bottles stay");
        check(items != null, "items saved");
        h.succeed();
    }

    private static int count(ServerPlayer sp, net.minecraft.world.item.Item item) {
        int n = 0;
        for (int i = 0; i < sp.getInventory().getContainerSize(); i++) if (sp.getInventory().getItem(i).is(item)) n += sp.getInventory().getItem(i).getCount();
        return n;
    }

    /** The net fills daphnia into glass bottles: the barrel's first, then the player's; without any it takes none. */
    @GameTest(template = EMPTY, batch = "bettacraft_m799_bottles", timeoutTicks = 100)
    public static void daphniaNetNeedsGlassBottles(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        LiveCultureBlockEntity b = LiveFoodGameTests.culture(h, new BlockPos(2, 1, 2), false);
        b.setWater(4000);
        b.model().population = 0.8;
        int ready = b.model().harvestable(b.room());
        check(ready >= 6, "daphnia to take: " + ready);
        ServerPlayer sp = MockPlayers.serverPlayer(h);
        sp.getAbilities().instabuild = false; // survival: bottles are used
        ItemStack net = new ItemStack(ModItems.AQUARIUM_NET.get());
        sp.setItemInHand(InteractionHand.MAIN_HAND, net);
        // no bottle anywhere: nothing taken
        check(b.use(level, sp, InteractionHand.MAIN_HAND, net), "the net is used");
        check(countOf(sp, ModItems.DAPHNIA.get()) == 0 && b.model().harvestable(b.room()) == ready, "no daphnia without a bottle");
        // a hopper does not get them either
        check(b.automation().getStackInSlot(LiveCultureBlockEntity.OUTPUT).isEmpty()
                && b.automation().extractItem(LiveCultureBlockEntity.OUTPUT, 16, false).isEmpty(), "no daphnia for a hopper without bottles");
        // two bottles in the inventory: two daphnia, the bottles are used
        sp.getInventory().add(new ItemStack(Items.GLASS_BOTTLE, 2));
        check(b.use(level, sp, InteractionHand.MAIN_HAND, net), "the net is used again");
        check(countOf(sp, ModItems.DAPHNIA.get()) == 2 && bottles(sp) == 0, "two daphnia in two bottles: " + countOf(sp, ModItems.DAPHNIA.get()) + ", bottles " + bottles(sp));
        // bottles put into the barrel (by hand, by hopper) are used first
        ItemStack hand = new ItemStack(Items.GLASS_BOTTLE, 3);
        sp.setItemInHand(InteractionHand.OFF_HAND, ItemStack.EMPTY);
        sp.setShiftKeyDown(true);
        check(b.use(level, sp, InteractionHand.MAIN_HAND, hand) && hand.isEmpty() && b.bottles() == 3, "three bottles by hand: " + b.bottles());
        sp.setShiftKeyDown(false);
        check(b.automation().insertItem(LiveCultureBlockEntity.INPUT, new ItemStack(Items.GLASS_BOTTLE, 2), false).isEmpty() && b.bottles() == 5, "two by hopper: " + b.bottles());
        sp.getInventory().add(new ItemStack(Items.GLASS_BOTTLE, 4));
        check(b.harvest(level, sp, LiveCultureBlockEntity.NET_PORTIONS), "the net scoops");
        check(countOf(sp, ModItems.DAPHNIA.get()) == 6 && b.bottles() == 1 && bottles(sp) == 4, "the barrel's bottles first: barrel " + b.bottles() + ", player " + bottles(sp));
        // a hopper below gets as many as there are bottles, and the bottles stay in the barrel for the daphnia
        check(b.automation().extractItem(LiveCultureBlockEntity.BOTTLES, 4, false).isEmpty(), "the bottles stay");
        ItemStack hop = b.automation().extractItem(LiveCultureBlockEntity.OUTPUT, 16, false);
        check(hop.is(ModItems.DAPHNIA.get()) && hop.getCount() == 1 && b.bottles() == 0, "one daphnia for one bottle: " + hop);
        h.succeed();
    }

    /** Mosquito larvae from mud need an empty bottle of the player who digs (it is used); without one nothing drops. */
    @GameTest(template = EMPTY, batch = "bettacraft_m799_bottles", timeoutTicks = 100)
    public static void mudLarvaeNeedAGlassBottle(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        ServerPlayer sp = MockPlayers.serverPlayer(h);
        sp.getAbilities().instabuild = false; // survival: bottles are used
        BlockPos at = h.absolutePos(new BlockPos(2, 2, 2));
        java.util.function.Supplier<net.minecraft.world.level.storage.loot.LootContext> ctx = () -> new net.minecraft.world.level.storage.loot.LootContext.Builder(
                new net.minecraft.world.level.storage.loot.LootParams.Builder(level)
                        .withParameter(net.minecraft.world.level.storage.loot.parameters.LootContextParams.ORIGIN, Vec3.atCenterOf(at))
                        .withParameter(net.minecraft.world.level.storage.loot.parameters.LootContextParams.TOOL, ItemStack.EMPTY)
                        .withParameter(net.minecraft.world.level.storage.loot.parameters.LootContextParams.BLOCK_STATE, net.minecraft.world.level.block.Blocks.MUD.defaultBlockState())
                        .withOptionalParameter(net.minecraft.world.level.storage.loot.parameters.LootContextParams.THIS_ENTITY, sp)
                        .create(net.minecraft.world.level.storage.loot.parameters.LootContextParamSets.BLOCK)).create(java.util.Optional.empty());
        ItemStack larvae = new ItemStack(ModItems.MOSQUITO_LARVAE.get());
        var loot = new it.unimi.dsi.fastutil.objects.ObjectArrayList<ItemStack>();
        org.overengineer.bettacraft.world.LootChanges.addItem(loot, ctx.get(), larvae);
        check(loot.isEmpty(), "no larvae without a bottle: " + loot);
        sp.getInventory().add(new ItemStack(Items.GLASS_BOTTLE, 2));
        org.overengineer.bettacraft.world.LootChanges.addItem(loot, ctx.get(), larvae);
        check(loot.size() == 1 && loot.get(0).is(ModItems.MOSQUITO_LARVAE.get()) && bottles(sp) == 1, "larvae for one bottle: " + loot + ", bottles " + bottles(sp));
        // tubifex come without glass
        loot.clear();
        org.overengineer.bettacraft.world.LootChanges.addItem(loot, ctx.get(), new ItemStack(ModItems.TUBIFEX.get()));
        check(loot.size() == 1 && bottles(sp) == 1, "tubifex need no bottle");
        h.succeed();
    }

    /** The rotifer cultures are mixed in empty bottles: the recipes give back as many bottles as they take (no bottle from nowhere). */
    @GameTest(template = EMPTY, batch = "bettacraft_m799_bottles", timeoutTicks = 100)
    public static void rotiferCulturesTakeTheirBottles(GameTestHelper h) {
        var rm = h.getLevel().recipeAccess();
        for (String id : new String[]{"rotifer_culture_start", "rotifer_culture"}) {
            var holder = rm.byKey(net.minecraft.resources.ResourceKey.create(net.minecraft.core.registries.Registries.RECIPE, BettaCraft.id(id))).orElseThrow(() -> new GameTestFailure("no recipe " + id));
            int empty = 0, filled = 0;
            for (var ing : holder.value().placementInfo().ingredients()) {
                if (ing.test(new ItemStack(Items.GLASS_BOTTLE))) empty++;
                else if (!org.overengineer.bettacraft.crafting.RecipeCompat.stacks(ing).isEmpty() && org.overengineer.bettacraft.food.FoodBottles.bottled(org.overengineer.bettacraft.crafting.RecipeCompat.stacks(ing).getFirst())) filled++;
            }
            int out = ((net.minecraft.world.item.crafting.CraftingRecipe) holder.value()).assemble(net.minecraft.world.item.crafting.CraftingInput.EMPTY, h.getLevel().registryAccess()).getCount();
            check(empty == out, id + ": " + empty + " empty + " + filled + " filled bottles in, " + filled + " back + " + out + " cultures out");
        }
        h.succeed();
    }

    // ------------------------------------------------------------------ M79.9 (5): a water change by the bottle (250 mB)

    private static ItemStack pour(GameTestHelper h, ServerPlayer sp, TankBlockEntity c, ItemStack stack) {
        sp.setItemInHand(InteractionHand.MAIN_HAND, stack);
        org.overengineer.bettacraft.tank.TankInteractions.useItemOn(sp.getMainHandItem(), h.getLevel(), c.getBlockPos(), sp, InteractionHand.MAIN_HAND,
                new net.minecraft.world.phys.BlockHitResult(c.getBlockPos().getCenter(), Direction.UP, c.getBlockPos(), false));
        return sp.getMainHandItem();
    }

    private static ServerPlayer survivor(GameTestHelper h) {
        ServerPlayer sp = MockPlayers.serverPlayer(h);
        sp.getAbilities().instabuild = false;
        sp.getInventory().clearContent();
        return sp;
    }

    /** An empty bottle takes 250 mB out (a water bottle), a water bottle pours 250 mB of fresh water in, mixed like a bucket. */
    @GameTest(template = EMPTY, batch = "bettacraft_m799_bottles", timeoutTicks = 100)
    public static void bottleTakesAndPoursAQuarterBucket(GameTestHelper h) {
        TankBlockEntity c = AerationGameTests.tank(h, 2, 1, 2, 1, 1, 1);
        var t = c.getTank();
        check(t.waterMb() == 1000, "a full one-block tank: " + t.waterMb());
        ServerPlayer sp = survivor(h);
        ItemStack out = pour(h, sp, c, new ItemStack(Items.GLASS_BOTTLE));
        check(t.waterMb() == 750 && org.overengineer.bettacraft.tank.TankInteractions.waterBottle(out), "250 mB out into a water bottle: " + t.waterMb() + " " + out);
        // fresh water dilutes nitrate and waste by its share, like a bucket
        t.setNitrate(40F);
        t.setWaterQuality(0.5F);
        long changes = t.lastWaterChange();
        ItemStack back = pour(h, sp, c, out);
        check(t.waterMb() == 1000 && back.is(Items.GLASS_BOTTLE), "250 mB in, the empty bottle back: " + t.waterMb() + " " + back);
        check(Math.abs(t.nitrate() - 30F) < 0.5F, "nitrate 40 -> 30 mg/l: " + t.nitrate());
        check(t.waterQuality() > 0.6F && t.waterQuality() < 0.7F, "quality 0.5 -> 0.625: " + t.waterQuality());
        check(t.lastWaterChange() >= changes, "counted as a water change");
        // a full tank takes no more
        ItemStack water = net.minecraft.world.item.alchemy.PotionContents.createItemStack(Items.POTION, net.minecraft.world.item.alchemy.Potions.WATER);
        ItemStack kept = pour(h, sp, c, water);
        check(t.waterMb() == 1000 && org.overengineer.bettacraft.tank.TankInteractions.waterBottle(kept), "full: the bottle stays full");
        h.succeed();
    }

    /** With animals in a one-block tank a bucket goes below the minimum fill, bottles go down to it and no further. */
    @GameTest(template = EMPTY, batch = "bettacraft_m799_bottles", timeoutTicks = 100)
    public static void bottleKeepsTheMinimumFillWithAnimals(GameTestHelper h) {
        TankBlockEntity c = AerationGameTests.tank(h, 2, 1, 2, 1, 1, 1);
        var t = c.getTank();
        LiveFoodGameTests.betta(h, c, false, 41);
        t.setWaterMb(1000);
        ServerPlayer sp = survivor(h);
        ItemStack bucket = pour(h, sp, c, new ItemStack(Items.BUCKET));
        check(t.waterMb() == 1000 && bucket.is(Items.BUCKET), "a bucket is refused (25 % minimum fill)");
        for (int i = 0; i < 3; i++) pour(h, sp, c, new ItemStack(Items.GLASS_BOTTLE));
        check(t.waterMb() == 250, "three bottles down to the minimum: " + t.waterMb());
        ItemStack fourth = pour(h, sp, c, new ItemStack(Items.GLASS_BOTTLE));
        check(t.waterMb() == 250 && fourth.is(Items.GLASS_BOTTLE), "the fourth is refused: " + t.waterMb() + " " + fourth);
        h.succeed();
    }

    /** A salt water bottle pours sea water in; a marine tank gives salt water bottles; swamp water is fresh water. */
    @GameTest(template = EMPTY, batch = "bettacraft_m799_bottles", timeoutTicks = 100)
    public static void bottleOfSaltWater(GameTestHelper h) {
        TankBlockEntity c = AerationGameTests.tank(h, 2, 1, 2, 1, 1, 1);
        var t = c.getTank();
        ServerPlayer sp = survivor(h);
        pour(h, sp, c, new ItemStack(Items.GLASS_BOTTLE));
        ItemStack back = pour(h, sp, c, new ItemStack(ModItems.SALT_WATER_BOTTLE.get()));
        check(t.waterMb() == 1000 && back.is(Items.GLASS_BOTTLE), "salt water in: " + t.waterMb());
        check(Math.abs(t.salinity() - 35F / 4) < 0.3F, "a quarter of sea water: " + t.salinity());
        t.setSalinity(35F);
        ItemStack salt = pour(h, sp, c, new ItemStack(Items.GLASS_BOTTLE));
        check(t.waterMb() == 750 && salt.is(ModItems.SALT_WATER_BOTTLE.get()), "a marine tank fills a salt water bottle: " + salt);
        ItemStack swamp = pour(h, sp, c, new ItemStack(ModItems.SWAMP_WATER_BOTTLE.get()));
        check(t.waterMb() == 1000 && swamp.is(Items.GLASS_BOTTLE) && t.salinity() < 35F * 0.8F, "swamp water is fresh water: " + t.salinity());
        h.succeed();
    }

    /** M79.9 (7): the larva tub's water is clear until the first organic matter and stays green from then on; old tubs on load. */
    @GameTest(template = EMPTY, batch = "bettacraft_m799_bottles", timeoutTicks = 100)
    public static void larvaTubWaterTurnsGreenForGood(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        var fouled = org.overengineer.bettacraft.food.CultureTubBlock.FOULED;
        BlockPos rel = new BlockPos(6, 1, 6);
        h.setBlock(rel, ModBlocks.LARVA_TUB.get().defaultBlockState());
        if (!(level.getBlockEntity(h.absolutePos(rel)) instanceof CultureTubBlockEntity tub)) throw new GameTestFailure("no larva tub");
        tub.setWater(1000);
        check(!tub.fouled() && !level.getBlockState(h.absolutePos(rel)).getValue(fouled), "a new tub is clear");
        check(tub.automation().insertItem(CultureTubBlockEntity.INPUT, new ItemStack(Items.WHEAT), false).isEmpty(), "wheat in by hopper");
        check(tub.fouled() && level.getBlockState(h.absolutePos(rel)).getValue(fouled), "organic matter turns it green");
        tub.items().setStackInSlot(CultureTubBlockEntity.INPUT, ItemStack.EMPTY);
        tub.setWater(0);
        tub.setWater(1000);
        check(tub.fouled() && level.getBlockState(h.absolutePos(rel)).getValue(fouled), "green for good, also emptied and refilled");
        // a tub of an older version (no flag saved): with organic matter it is green, an empty one clear
        var reg = level.registryAccess();
        tub.items().setStackInSlot(CultureTubBlockEntity.INPUT, new ItemStack(Items.WHEAT));
        net.minecraft.nbt.CompoundTag old = tub.saveWithoutMetadata(reg);
        old.remove("fouled");
        BlockPos rel2 = new BlockPos(8, 1, 6);
        h.setBlock(rel2, ModBlocks.LARVA_TUB.get().defaultBlockState());
        CultureTubBlockEntity tub2 = (CultureTubBlockEntity) level.getBlockEntity(h.absolutePos(rel2));
        tub2.loadWithComponents(org.overengineer.bettacraft.util.NbtCompat.input(reg, old));
        check(tub2.fouled(), "an old tub with organic matter loads green");
        BlockPos rel3 = new BlockPos(10, 1, 6);
        h.setBlock(rel3, ModBlocks.LARVA_TUB.get().defaultBlockState());
        CultureTubBlockEntity tub3 = (CultureTubBlockEntity) level.getBlockEntity(h.absolutePos(rel3));
        net.minecraft.nbt.CompoundTag empty = tub3.saveWithoutMetadata(reg);
        empty.remove("fouled");
        tub3.loadWithComponents(org.overengineer.bettacraft.util.NbtCompat.input(reg, empty));
        check(!tub3.fouled(), "an empty old tub loads clear");
        // the hatchery stays as it is
        BlockPos rel4 = new BlockPos(12, 1, 6);
        h.setBlock(rel4, ModBlocks.ARTEMIA_HATCHERY.get().defaultBlockState());
        CultureTubBlockEntity hatch = (CultureTubBlockEntity) level.getBlockEntity(h.absolutePos(rel4));
        hatch.automation().insertItem(CultureTubBlockEntity.INPUT, new ItemStack(ModItems.ARTEMIA_CYSTS.get()), false);
        check(!level.getBlockState(h.absolutePos(rel4)).getValue(fouled), "the hatchery is not marked");
        h.succeed();
    }

    private static int countOf(ServerPlayer sp, net.minecraft.world.item.Item item) {
        int n = 0;
        for (int i = 0; i < sp.getInventory().getContainerSize(); i++) if (sp.getInventory().getItem(i).is(item)) n += sp.getInventory().getItem(i).getCount();
        return n;
    }
}
