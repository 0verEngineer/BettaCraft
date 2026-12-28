package org.overengineer.bettacraft.gametest;

import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import org.overengineer.bettacraft.gametest.framework.GameTest;
import org.overengineer.bettacraft.gametest.framework.GameTestFailure;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.item.alchemy.Potions;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ComposterBlock;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoorHingeSide;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.phys.Vec3;
import org.overengineer.bettacraft.gametest.framework.GameTestHolder;
import org.overengineer.bettacraft.gametest.framework.PrefixGameTestTemplate;
import org.overengineer.bettacraft.BettaCraft;
import org.overengineer.bettacraft.aquarist.AquaristEntity;
import org.overengineer.bettacraft.aquarist.AquaristFood;
import org.overengineer.bettacraft.aquarist.AquaristScan;
import org.overengineer.bettacraft.aquarist.AquaristTask;
import org.overengineer.bettacraft.aquarist.AquaristWork;
import org.overengineer.bettacraft.config.Feature;
import org.overengineer.bettacraft.config.Features;
import org.overengineer.bettacraft.config.ServerConfig;
import org.overengineer.bettacraft.containers.WaterCanisterItem;
import org.overengineer.bettacraft.containers.WaterFill;
import org.overengineer.bettacraft.platform.event.PlayerInteractEvent;
import org.overengineer.bettacraft.platform.item.IItemHandler;
import org.overengineer.bettacraft.registry.ModBlocks;
import org.overengineer.bettacraft.registry.ModDataComponents;
import org.overengineer.bettacraft.registry.ModItems;
import org.overengineer.bettacraft.registry.ModTags;
import org.overengineer.bettacraft.tank.Salinity;
import org.overengineer.bettacraft.tank.TankBlockEntity;
import org.overengineer.bettacraft.tank.TankData;
import org.overengineer.bettacraft.tank.TankInteractions;
import org.overengineer.bettacraft.tank.TankWaterTarget;
import org.overengineer.bettacraft.terrarium.TankModeSetting;

/**
 * M84.2: food of any protein, plain water in swamps and at sea (and the water canister), the aquarist's top-up to the water target, his
 * food messages, the food range of 16 blocks, the daphnia of a stack of bottles, the plant trimmings, the wild starters, yeast and
 * green water, the filter mulm and the doors he closes behind him; every new switch off.
 */
@GameTestHolder(BettaCraft.MOD_ID)
@PrefixGameTestTemplate(false)
public final class M842GameTests {
    private static final String EMPTY = "empty_32x10x32";

    private M842GameTests() {}

    private static void check(boolean ok, String what) {
        if (!ok) throw new GameTestFailure(what);
    }

    private static void switchOff(GameTestHelper h, Feature f) {
        boolean was = Features.own(f);
        Features.set(f, false);
        TestGuards.atEnd(h, () -> Features.set(f, was));
    }

    @SuppressWarnings("unchecked")
    private static <T> void config(GameTestHelper h, net.neoforged.neoforge.common.ModConfigSpec.ConfigValue<T> cv, T value) {
        T was = cv.get();
        cv.set(value);
        TestGuards.atEnd(h, () -> cv.set(was));
    }

    /** The water of the corner of the template (10 x 10) for this test, as if it lay in that biome (WaterFill.testPlace). */
    private static void biome(GameTestHelper h, String biome) {
        BlockPos a = h.absolutePos(new BlockPos(0, 0, 0)), b = h.absolutePos(new BlockPos(10, 6, 10));
        WaterFill.Kind kind = biome.contains("ocean") ? WaterFill.Kind.SALT : biome.contains("swamp") ? WaterFill.Kind.SWAMP : WaterFill.Kind.PLAIN;
        var before = WaterFill.testPlace;
        WaterFill.testPlace = (level, pos) -> level == h.getLevel() && pos.getX() >= a.getX() && pos.getX() <= b.getX() && pos.getY() >= a.getY()
                && pos.getY() <= b.getY() && pos.getZ() >= a.getZ() && pos.getZ() <= b.getZ() ? kind : before == null ? null : before.apply(level, pos);
        TestGuards.atEnd(h, () -> WaterFill.testPlace = null);
    }

    private static void pool(GameTestHelper h, int x, int z) {
        for (int dx = 0; dx < 2; dx++) for (int dz = 0; dz < 2; dz++) h.setBlock(new BlockPos(x + dx, 1, z + dz), Blocks.WATER);
    }

    /** A player standing over the pool at x,z looking straight down at its water. */
    private static ServerPlayer lookingAtWater(GameTestHelper h, int x, int z) {
        ServerPlayer p = MockPlayers.serverPlayer(h);
        p.getAbilities().instabuild = false; // a creative player keeps his bottles and gets each filled kind once
        p.snapTo(h.absoluteVec(new Vec3(x + 0.5, 2.0, z + 0.5)), 0F, 90F);
        return p;
    }

    private static int count(ServerPlayer p, net.minecraft.world.item.Item item) {
        int n = 0;
        for (int i = 0; i < p.getInventory().getContainerSize(); i++) if (p.getInventory().getItem(i).is(item)) n += p.getInventory().getItem(i).getCount();
        return n;
    }

    private static void click(ServerPlayer p) {
        org.overengineer.bettacraft.world.SwampWaterEventsHandlers.onRightClickItem(new PlayerInteractEvent.RightClickItem(p, InteractionHand.MAIN_HAND));
    }

    // ------------------------------------------------------------------ point 5: a stack of bottles

    /**
     * Point 5: 64 bottles of swamp water from one stack: every bottle rolls the daphnia (at chance 1 each fill gives daphnia into a
     * second bottle); before only the last bottle of a stack did (the filled stack was empty when the finds were rolled).
     */
    @GameTest(template = EMPTY, batch = "bettacraft_m842_bottles", timeoutTicks = 100)
    public static void bottleFindsWithAStackOfBottles(GameTestHelper h) {
        HiredAquaristGameTests.floor(h);
        biome(h, "minecraft:swamp");
        pool(h, 4, 4);
        config(h, ServerConfig.LIVE_FOOD_BOTTLE_DAPHNIA_CHANCE, 1.0);
        config(h, ServerConfig.PLANTS_BOTTLE_CHANCE, 0.0);
        config(h, ServerConfig.AQUATIC_BOTTLE_CHANCE, 0.0);
        ServerPlayer p = lookingAtWater(h, 4, 4);
        p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.GLASS_BOTTLE, 64));
        p.setShiftKeyDown(true); // M84.2 (F4): sneaking fills swamp water in a swamp
        for (int i = 0; i < 10; i++) click(p);
        check(count(p, ModItems.SWAMP_WATER_BOTTLE.get()) == 10, "10 bottles of swamp water: " + count(p, ModItems.SWAMP_WATER_BOTTLE.get()));
        check(count(p, ModItems.DAPHNIA.get()) == 10, "daphnia with every bottle of the stack: " + count(p, ModItems.DAPHNIA.get()));
        check(p.getMainHandItem().getCount() == 44, "two bottles per fill (water and daphnia): " + p.getMainHandItem().getCount());
        h.succeed();
    }

    // ------------------------------------------------------------------ point 2 (F4): plain water in swamps and at sea

    /** F4: a normal click in a swamp gives plain water (the game's own, with a hint), sneaking swamp water; off: swamp water always. */
    @GameTest(template = EMPTY, batch = "bettacraft_m842_plain", timeoutTicks = 100)
    public static void plainWaterInASwamp(GameTestHelper h) {
        HiredAquaristGameTests.floor(h);
        biome(h, "minecraft:swamp");
        pool(h, 4, 4);
        config(h, ServerConfig.LIVE_FOOD_FRESH_DAPHNIA_CHANCE, 0.0);
        ServerLevel level = h.getLevel();
        BlockPos w = h.absolutePos(new BlockPos(4, 1, 4));
        check(WaterFill.kind(level, w, false) == WaterFill.Kind.PLAIN && WaterFill.kind(level, w, true) == WaterFill.Kind.SWAMP, "plain, sneaking swamp");
        ServerPlayer p = lookingAtWater(h, 4, 4);
        p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.GLASS_BOTTLE, 4));
        var e = new PlayerInteractEvent.RightClickItem(p, InteractionHand.MAIN_HAND);
        org.overengineer.bettacraft.world.SwampWaterEventsHandlers.onRightClickItem(e);
        check(!e.isCanceled() && count(p, ModItems.SWAMP_WATER_BOTTLE.get()) == 0, "a normal click: the game fills plain water");
        // the aquarist gets plain water there too ("sneaks" for swamp water)
        check(TankInteractions.waterBottle(org.overengineer.bettacraft.aquarist.AquaristCook.filled(level, w, false,
                PotionContents.createItemStack(Items.POTION, Potions.WATER))), "the aquarist fills plain water in the swamp");
        check(org.overengineer.bettacraft.aquarist.AquaristCook.filled(level, w, false, new ItemStack(ModItems.SWAMP_WATER_BOTTLE.get()))
                .is(ModItems.SWAMP_WATER_BOTTLE.get()), "and swamp water when he wants it");
        switchOff(h, Feature.PLAIN_WATER);
        check(WaterFill.kind(level, w, false) == WaterFill.Kind.SWAMP, "off: swamp water always");
        h.succeed();
    }

    /** F4: at sea an empty bucket gives plain water (the game's), sneaking sea water; the canister fills plain water, sneaking salt water. */
    @GameTest(template = EMPTY, batch = "bettacraft_m842_plain", timeoutTicks = 100)
    public static void seaWaterOnlySneaking(GameTestHelper h) {
        HiredAquaristGameTests.floor(h);
        biome(h, "minecraft:ocean");
        pool(h, 4, 4);
        ServerPlayer p = lookingAtWater(h, 4, 4);
        p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.BUCKET));
        var e = new PlayerInteractEvent.RightClickItem(p, InteractionHand.MAIN_HAND);
        org.overengineer.bettacraft.reef.ReefEventsHandlers.onRightClickItem(e);
        check(!e.isCanceled() && p.getMainHandItem().is(Items.BUCKET), "a normal click: left to the game (plain water)");
        p.setShiftKeyDown(true);
        org.overengineer.bettacraft.reef.ReefEventsHandlers.onRightClickItem(new PlayerInteractEvent.RightClickItem(p, InteractionHand.MAIN_HAND));
        check(p.getMainHandItem().is(ModItems.SEA_WATER_BUCKET.get()), "sneaking: sea water: " + p.getMainHandItem());
        // the water canister: plain water with a normal click, salt water when sneaking, not mixed
        p.setShiftKeyDown(false);
        ItemStack can = new ItemStack(ModItems.WATER_CANISTER.get());
        p.setItemInHand(InteractionHand.MAIN_HAND, can);
        pool(h, 4, 4); // the sea water bucket took a source
        can.getItem().use(h.getLevel(), p, InteractionHand.MAIN_HAND);
        check(WaterCanisterItem.water(can) == 1000 && WaterCanisterItem.kind(can) == WaterFill.Kind.PLAIN, "a bucket of plain water: " + WaterCanisterItem.water(can));
        p.setShiftKeyDown(true);
        pool(h, 4, 4);
        can.getItem().use(h.getLevel(), p, InteractionHand.MAIN_HAND);
        check(WaterCanisterItem.water(can) == 1000, "no salt water into plain water");
        p.setShiftKeyDown(false);
        pool(h, 4, 4);
        can.getItem().use(h.getLevel(), p, InteractionHand.MAIN_HAND);
        check(WaterCanisterItem.water(can) == 2000, "two buckets: " + WaterCanisterItem.water(can));
        pool(h, 4, 4);
        can.getItem().use(h.getLevel(), p, InteractionHand.MAIN_HAND);
        check(WaterCanisterItem.water(can) == 2000, "full at two buckets");
        // poured into a tank: a bucket's worth, the fill mark set
        HiredAquaristGameTests.floor(h);
        TankBlockEntity c = HiredAquaristGameTests.tank(h, 20, 20, p.getUUID());
        TankData t = c.getTank();
        TankInteractions.changeWater(h.getLevel(), c, -2000);
        long before = t.waterMb();
        WaterCanisterItem.pourIntoTank(h.getLevel(), c.getBlockPos(), p, can);
        check(t.waterMb() == before + 1000 && WaterCanisterItem.water(can) == 1000, "a bucket's worth into the tank: " + t.waterMb());
        check(t.fillMark() == t.waterMb(), "the fill mark: " + t.fillMark());
        h.succeed();
    }

    // ------------------------------------------------------------------ point 3: the top-up

    private static AquaristEntity waterNpc(GameTestHelper h, ServerPlayer sp) {
        AquaristEntity npc = HiredAquaristGameTests.npc(h, sp);
        for (AquaristTask k : AquaristTask.values()) if (k != AquaristTask.WATER) npc.setTaskLevel(k, 0);
        npc.setTaskLevel(AquaristTask.WATER, 2);
        return npc;
    }

    /** One water trip as he walks it (fetch, pour). */
    private static void trip(GameTestHelper h, AquaristEntity npc, TankBlockEntity c) {
        BlockPos at = AquaristWork.nearWater(h.getLevel(), npc);
        AquaristWork.perform(h.getLevel(), npc, new AquaristWork.Job(AquaristWork.Kind.FETCH_WATER, c.getTank().id(), null, at));
        AquaristWork.perform(h.getLevel(), npc, new AquaristWork.Job(AquaristWork.Kind.CHANGE_WATER, c.getTank().id()));
    }

    /**
     * Point 3: an aquarium that lost 30 % (evaporation) is topped up to full the next day, without a water change being due; a salt
     * tank with plain water (its salt comes back down); the target set in the menu holds (never above it); off: nothing.
     */
    @GameTest(template = EMPTY, batch = "bettacraft_m842_topup", timeoutTicks = 200)
    public static void aquaristTopsUpToTheTarget(GameTestHelper h) {
        HiredAquaristGameTests.floor(h);
        HiredAquaristGameTests.home(h);
        ServerPlayer sp = HiredAquaristGameTests.player(h);
        try {
            pool(h, 10, 10);
            TankBlockEntity c = HiredAquaristGameTests.tank(h, 20, 20, sp.getUUID());
            HiredAquaristGameTests.betta(h, c, 84201);
            TankData t = c.getTank();
            long cap = t.capacityMb();
            t.setLastWaterChange(h.getLevel().getGameTime()); // no water change due
            TankInteractions.changeWater(h.getLevel(), c, -Math.round(cap * 0.3));
            AquaristEntity npc = waterNpc(h, sp);
            check(!AquaristWork.waterDue(h.getLevel(), npc, c), "no water change due");
            long due = AquaristWork.topUpDue(h.getLevel(), npc, c);
            check(due > 0, "a top-up is due: " + due + " (" + t.waterMb() + " of " + cap + ")");
            check(npc.planNow(h.getLevel()).stream().anyMatch(j -> j.kind() == AquaristWork.Kind.FETCH_WATER), "a water trip planned");
            trip(h, npc, c);
            check(t.waterMb() == cap, "full again: " + t.waterMb() + " of " + cap);
            check(HiredAquaristGameTests.logged(t, "log.bettacraft.aquarist.topped_up") || HiredAquaristGameTests.logged(t, "log.bettacraft.aquarist.topped_up_bottles"), "logged");
            check(AquaristWork.topUpDue(h.getLevel(), npc, c) == 0, "once a day");
            // the target set in the menu (half): never above it
            t.setAquaristDone("water_top_up", Long.MIN_VALUE);
            t.setWaterTarget(TankWaterTarget.roundUp(cap / 2, cap));
            check(AquaristWork.topUpDue(h.getLevel(), npc, c) == 0, "above the target: nothing to do");
            TankInteractions.changeWater(h.getLevel(), c, -(t.waterMb() - cap / 4));
            trip(h, npc, c);
            check(t.waterMb() <= t.waterTarget() && t.waterMb() > cap / 4, "up to the target, not above: " + t.waterMb() + " target " + t.waterTarget());
            // a salt tank: topped up with plain water (the salt that the evaporation left comes back down)
            t.setWaterTarget(-1);
            t.setAquaristDone("water_top_up", Long.MIN_VALUE);
            t.setSalinity(Salinity.SEA * 1.3F);
            float salt = t.salinity();
            TankInteractions.changeWater(h.getLevel(), c, -(t.waterMb() - Math.round(cap * 0.7)));
            check(AquaristWork.topUpDue(h.getLevel(), npc, c) > 0, "the salt tank is due");
            trip(h, npc, c);
            check(t.salinity() < salt - 0.5F && t.waterMb() == cap, "salt down with plain water: " + salt + " -> " + t.salinity() + ", " + t.waterMb());
            // off
            switchOff(h, Feature.AQUARIST_TOP_UP);
            TankInteractions.changeWater(h.getLevel(), c, -Math.round(cap * 0.3));
            t.setAquaristDone("water_top_up", Long.MIN_VALUE);
            check(AquaristWork.topUpDue(h.getLevel(), npc, c) == 0, "off: no top-up");
            h.succeed();
        } finally {
            HiredAquaristGameTests.cleanup(h, sp.getUUID());
        }
    }

    /** F5 e: a paludarium (automatic type, land in the interior) is topped up only to the top of its water part: the land stays dry. */
    @GameTest(template = EMPTY, batch = "bettacraft_m842_topup", timeoutTicks = 200)
    public static void paludariumKeepsItsLandDry(GameTestHelper h) {
        TankBlockEntity c = TankModeGameTests.tank(h, true);
        TankData t = c.getTank();
        TankModeGameTests.set(h, c, TankModeSetting.PALUDARIUM);
        long limit = org.overengineer.bettacraft.terrarium.WaterLimit.maxWaterMb(h.getLevel(), c);
        TankModeGameTests.set(h, c, TankModeSetting.AUTO);
        TankInteractions.changeWater(h.getLevel(), c, limit);
        org.overengineer.bettacraft.terrarium.TankClimate.refreshMode(h.getLevel(), c);
        check(t.terrariumMode().hasLand(), "a paludarium by its land: " + t.terrariumMode());
        long auto = TankWaterTarget.automatic(h.getLevel(), c);
        check(auto < t.capacityMb() && Math.abs(auto - limit) <= TankWaterTarget.BOTTLE_MB, "automatic target = the water part: " + auto + " (limit " + limit + ", capacity " + t.capacityMb() + ")");
        check(TankWaterTarget.mb(h.getLevel(), c) <= TankWaterTarget.roundUp(limit, t.capacityMb()), "never above it (whole bottles)");
        h.succeed();
    }

    // ------------------------------------------------------------------ point 4: the food message

    /** F6 a: what the animals want, by kind; a bag with only crickets at a betta tank: the tank is named and logged, nothing fed. */
    @GameTest(template = EMPTY, batch = "bettacraft_m842_food_msg", timeoutTicks = 200)
    public static void foodMessageNamesAnimalsAndFood(GameTestHelper h) {
        HiredAquaristGameTests.floor(h);
        HiredAquaristGameTests.home(h);
        ServerPlayer sp = HiredAquaristGameTests.player(h);
        try {
            TankBlockEntity c = HiredAquaristGameTests.tank(h, 20, 20, sp.getUUID());
            var betta = HiredAquaristGameTests.betta(h, c, 84202);
            betta.health().feedPoorly(3);
            String wants = AquaristWork.wants(List.of(betta), List.of()).getString();
            check(wants.contains("1 ") && wants.contains(betta.getType().getDescription().getString()) && wants.contains(new ItemStack(ModItems.BETTA_PELLETS.get()).getHoverName().getString()),
                    "1 betta wants pellets ...: " + wants);
            AquaristEntity npc = HiredAquaristGameTests.npc(h, sp);
            for (int i = 0; i < npc.bag().getSlots(); i++) npc.bag().setStackInSlot(i, ItemStack.EMPTY);
            npc.bag().setStackInSlot(0, new ItemStack(ModItems.CRICKETS.get(), 8));
            AquaristWork.perform(h.getLevel(), npc, new AquaristWork.Job(AquaristWork.Kind.TEND, c.getTank().id()));
            check(HiredAquaristGameTests.logged(c.getTank(), "log.bettacraft.aquarist.complaint.food_unsuited"), "the tank says nothing suits its animals");
            check(npc.complaints().contains("food_unsuited") || npc.complaints().stream().anyMatch(k -> k.startsWith("food")), "he said it: " + npc.complaints());
            // an empty chest: where it is
            IItemHandler chest = HiredAquaristGameTests.chest(h);
            for (int i = 0; i < chest.getSlots(); i++) chest.extractItem(i, 64, false);
            AquaristWork.perform(h.getLevel(), npc, new AquaristWork.Job(AquaristWork.Kind.FETCH_FOOD, null));
            check(npc.complaints().contains("no_food_chest") || npc.complaints().contains("no_food"), "no food at all: " + npc.complaints());
            h.succeed();
        } finally {
            HiredAquaristGameTests.cleanup(h, sp.getUUID());
        }
    }

    // ------------------------------------------------------------------ point 8: the range

    /**
     * Point 8: a bench 14 blocks from his workplace, a food maker 12 blocks away and a larva tub 12 blocks up: all his; with the range
     * at 8 none of them. The searches stay cheap (measured).
     */
    @GameTest(template = EMPTY, batch = "bettacraft_m842_range", timeoutTicks = 200)
    public static void foodDevicesWithinSixteenBlocks(GameTestHelper h) {
        HiredAquaristGameTests.floor(h);
        HiredAquaristGameTests.home(h);
        ServerPlayer sp = HiredAquaristGameTests.player(h);
        try {
            HiredAquaristGameTests.tank(h, 20, 20, sp.getUUID());
            AquaristEntity npc = HiredAquaristGameTests.npc(h, sp);
            BlockPos wp = npc.workplace();
            BlockPos bench = wp.offset(14, 0, 2), maker = wp.offset(-2, 0, 12), tub = wp.offset(3, 12, 3);
            h.getLevel().setBlockAndUpdate(bench, ModBlocks.FOOD_BENCH.get().defaultBlockState());
            h.getLevel().setBlockAndUpdate(maker, ModBlocks.FOOD_MAKER.get().defaultBlockState());
            h.getLevel().setBlockAndUpdate(tub, ModBlocks.LARVA_TUB.get().defaultBlockState());
            var benches = AquaristFood.benches(h.getLevel(), wp);
            check(benches.stream().anyMatch(b -> b.contains(bench)), "the bench 14 blocks away: " + benches);
            check(AquaristScan.lastNanos < 50_000_000L, "the bench search is cheap: " + AquaristScan.lastNanos / 1000 + " µs");
            org.overengineer.bettacraft.debug.LogArea.AQUARIST.info("M84.2 bench search over 33^3 blocks: {} µs", AquaristScan.lastNanos / 1000);
            var tubs = AquaristScan.blockEntities(h.getLevel(), wp, AquaristWork.range(), org.overengineer.bettacraft.food.CultureTubBlockEntity.class);
            var makers = AquaristScan.blockEntities(h.getLevel(), wp, AquaristWork.range(), org.overengineer.bettacraft.food.FoodMakerBlockEntity.class);
            check(tubs.size() == 1 && makers.size() == 1, "the tub 12 above (a first floor) and the maker 12 away: " + tubs.size() + " " + makers.size());
            config(h, ServerConfig.AQUARIST_FOOD_RANGE, 8);
            check(AquaristFood.benches(h.getLevel(), wp).stream().noneMatch(b -> b.contains(bench)), "range 8: not the bench");
            check(AquaristScan.blockEntities(h.getLevel(), wp, AquaristWork.range(), org.overengineer.bettacraft.food.CultureTubBlockEntity.class).isEmpty(), "range 8: not the tub");
            h.succeed();
        } finally {
            HiredAquaristGameTests.cleanup(h, sp.getUUID());
        }
    }

    // ------------------------------------------------------------------ point 1: protein

    /** F1: betta pellets at the crafting table from two mosquito larvae (no fish), the bottles come back; any protein in the food maker. */
    @GameTest(template = EMPTY, batch = "bettacraft_m842_protein", timeoutTicks = 100)
    public static void pelletsWithoutFish(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        List<ItemStack> grid = List.of(new ItemStack(ModItems.MOSQUITO_LARVAE.get()), new ItemStack(ModItems.MOSQUITO_LARVAE.get()),
                new ItemStack(Items.BONE_MEAL), new ItemStack(Items.DRIED_KELP));
        CraftingInput in = CraftingInput.of(2, 2, grid);
        var r = level.recipeAccess().getRecipeFor(RecipeType.CRAFTING, in, level);
        check(r.isPresent() && r.get().value().assemble(in, level.registryAccess()).is(ModItems.BETTA_PELLETS.get()), "pellets of two larvae");
        check(r.get().value().getRemainingItems(in).stream().filter(s -> s.is(Items.GLASS_BOTTLE)).count() == 2, "the two bottles come back");
        CraftingInput in2 = CraftingInput.of(2, 2, List.of(new ItemStack(ModItems.CRICKETS.get()), new ItemStack(ModItems.TUBIFEX.get()),
                new ItemStack(Items.BONE_MEAL), new ItemStack(Items.DRIED_KELP)));
        check(level.recipeAccess().getRecipeFor(RecipeType.CRAFTING, in2, level).isPresent(), "pellets of crickets and tubifex");
        for (var it : List.of(Items.EGG, ModItems.CRICKETS.get(), ModItems.FRUIT_FLIES.get(), Items.COD))
            check(new ItemStack(it).is(ModTags.FOOD_PROTEIN), it + " is protein");
        check(!new ItemStack(Items.WHEAT).is(ModTags.FOOD_PROTEIN), "wheat is no protein");
        // the food maker's pellets and flakes take any protein
        boolean flakes = false;
        for (var holder : org.overengineer.bettacraft.food.FoodMakerBlockEntity.recipes(level.recipeAccess())) {
            if (!holder.value().result().is(ModItems.FISH_FLAKES.get())) continue;
            for (var si : holder.value().ingredients()) if (si.ingredient().test(new ItemStack(ModItems.CRICKETS.get()))) flakes = true;
        }
        check(flakes, "flakes of crickets in the food maker");
        h.succeed();
    }

    // ------------------------------------------------------------------ point 6: the plant trimmings

    /** F8: plant trimmings in the larva tub, the tubifex dish, the hay infusion and the food maker (four for one vegetable). */
    @GameTest(template = EMPTY, batch = "bettacraft_m842_plants", timeoutTicks = 100)
    public static void plantTrimmingsInTheFoodChain(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        ItemStack plant = new ItemStack(ModItems.AQUATIC_PLANTS.values().iterator().next().get());
        check(plant.is(ModTags.PLANT_TRIMMINGS) && plant.is(ModTags.LARVA_TUB_FOOD) && plant.is(ModTags.TUBIFEX_FOOD), "trimmings feed the tub and the dish");
        ItemStack duck = org.overengineer.bettacraft.tank.plants.TankPlants.item(org.overengineer.bettacraft.tank.plants.FloatingPlantType.DUCKWEED);
        check(duck.is(ModTags.PLANT_TRIMMINGS) && duck.is(ModTags.TURTLE_GREENS), "duckweed: trimming and turtle greens");
        CraftingInput hay = CraftingInput.of(2, 1, List.of(PotionContents.createItemStack(Items.POTION, Potions.WATER), plant));
        check(level.recipeAccess().getRecipeFor(RecipeType.CRAFTING, hay, level).map(r -> r.value().assemble(hay, level.registryAccess()).is(ModItems.HAY_INFUSION.get())).orElse(false),
                "a hay infusion of a trimming");
        boolean wafer = false;
        for (var holder : org.overengineer.bettacraft.food.FoodMakerBlockEntity.recipes(level.recipeAccess()))
            for (var si : holder.value().ingredients()) if (holder.value().result().is(ModItems.ALGAE_WAFER.get()) && si.ingredient().test(plant) && si.count() == 4) wafer = true;
        check(wafer, "algae wafers of four trimmings");
        // the composter takes them
        HiredAquaristGameTests.floor(h);
        BlockPos cp = new BlockPos(4, 1, 4);
        h.setBlock(cp, Blocks.COMPOSTER);
        BlockState st = h.getBlockState(cp);
        for (int i = 0; i < 40 && st.getValue(ComposterBlock.LEVEL) == 0; i++) st = ComposterBlock.insertItem(null, st, level, plant.copy(), h.absolutePos(cp));
        check(st.getValue(ComposterBlock.LEVEL) > 0, "the composter takes trimmings");
        h.succeed();
    }

    /** F8 d, g: the aquarist empties a ready composter and fills it with the trimmings of his plant chest; off: neither. */
    @GameTest(template = EMPTY, batch = "bettacraft_m842_plants", timeoutTicks = 200)
    public static void aquaristWorksTheComposter(GameTestHelper h) {
        HiredAquaristGameTests.floor(h);
        HiredAquaristGameTests.home(h);
        ServerPlayer sp = HiredAquaristGameTests.player(h);
        try {
            HiredAquaristGameTests.tank(h, 20, 20, sp.getUUID());
            BlockPos b0 = new BlockPos(8, 1, 10);
            h.setBlock(b0, ModBlocks.FOOD_BENCH.get().defaultBlockState());
            BlockPos cp = new BlockPos(12, 1, 4);
            h.setBlock(cp, Blocks.COMPOSTER.defaultBlockState().setValue(ComposterBlock.LEVEL, ComposterBlock.READY));
            BlockPos plantChest = new BlockPos(2, 1, 2);
            h.setBlock(plantChest, Blocks.CHEST);
            AquaristEntity npc = HiredAquaristGameTests.npc(h, sp);
            npc.setTaskLevel(AquaristTask.FOOD, 2);
            npc.setPlantChest(h.absolutePos(plantChest));
            IItemHandler plants = org.overengineer.bettacraft.platform.Platform.get().itemHandler(h.getLevel(), h.absolutePos(plantChest), null);
            ItemStack plant = new ItemStack(ModItems.AQUATIC_PLANTS.values().iterator().next().get(), 32);
            plants.insertItem(0, plant, false);
            for (int i = 0; i < npc.bag().getSlots(); i++) npc.bag().setStackInSlot(i, ItemStack.EMPTY);
            AquaristFood.Need n = AquaristFood.due(h.getLevel(), npc);
            check(n != null && n.remote().contains(h.absolutePos(cp)), "the composter is a visit: " + (n == null ? null : n.remote()));
            AquaristFood.fetch(h.getLevel(), npc, n);
            AquaristWork.perform(h.getLevel(), npc, new AquaristWork.Job(AquaristWork.Kind.FOOD_FURNACE, null, null, h.absolutePos(cp)));
            int bone = 0;
            for (int i = 0; i < npc.bag().getSlots(); i++) if (npc.bag().getStackInSlot(i).is(Items.BONE_MEAL)) bone += npc.bag().getStackInSlot(i).getCount();
            check(bone == 1, "the bone meal in his bag: " + bone);
            check(plants.getStackInSlot(0).getCount() < 32, "trimmings taken from the plant chest: " + plants.getStackInSlot(0));
            switchOff(h, Feature.AQUARIST_PLANT_FOOD);
            check(!AquaristWork.ingredientChests(h.getLevel(), npc).contains(plants), "off: not his ingredient chest");
            h.succeed();
        } finally {
            HiredAquaristGameTests.cleanup(h, sp.getUUID());
        }
    }

    // ------------------------------------------------------------------ point 7: wild starters

    /** F9 a: the net at river water brings daphnia into an empty bottle, over mud tubifex; off: neither. */
    @GameTest(template = EMPTY, batch = "bettacraft_m842_starters", timeoutTicks = 100)
    public static void netCatchesStarters(GameTestHelper h) {
        HiredAquaristGameTests.floor(h);
        biome(h, "minecraft:river");
        h.setBlock(new BlockPos(4, 0, 4), Blocks.MUD);
        h.setBlock(new BlockPos(4, 1, 4), Blocks.WATER);
        config(h, ServerConfig.LIVE_FOOD_NET_DAPHNIA_CHANCE, 1.0);
        ServerPlayer p = lookingAtWater(h, 4, 4);
        p.getInventory().add(new ItemStack(Items.GLASS_BOTTLE, 2));
        var rnd = new java.util.Random(842); // not RandomGenerator.of: its service lookup fails in the module layers of NeoForge 1.21.11
        BlockPos w = h.absolutePos(new BlockPos(4, 1, 4));
        check(org.overengineer.bettacraft.critters.NetCatching.starters(h.getLevel(), p, w, org.overengineer.bettacraft.critters.NetCatching.Water.RIVER, false, rnd),
                "daphnia from the net");
        check(count(p, ModItems.DAPHNIA.get()) == 1 && count(p, Items.GLASS_BOTTLE) == 1, "in one of his bottles");
        config(h, ServerConfig.LIVE_FOOD_NET_DAPHNIA_CHANCE, 0.0);
        config(h, ServerConfig.LIVE_FOOD_NET_TUBIFEX_CHANCE, 1.0);
        check(org.overengineer.bettacraft.critters.NetCatching.starters(h.getLevel(), p, w, org.overengineer.bettacraft.critters.NetCatching.Water.RIVER, false, rnd)
                && count(p, ModItems.TUBIFEX.get()) == 1, "tubifex over mud");
        switchOff(h, Feature.WILD_STARTERS);
        check(!org.overengineer.bettacraft.critters.NetCatching.starters(h.getLevel(), p, w, org.overengineer.bettacraft.critters.NetCatching.Water.RIVER, false, rnd), "off: none");
        h.succeed();
    }

    // ------------------------------------------------------------------ point 9: yeast, green water, mulm

    /** F11 a: green water culture of a plain water bottle (1.5 times as long); F9: yeast is something he crafts. */
    @GameTest(template = EMPTY, batch = "bettacraft_m842_yeast", timeoutTicks = 100)
    public static void greenWaterWithoutASwamp(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        CraftingInput in = CraftingInput.of(2, 1, List.of(PotionContents.createItemStack(Items.POTION, Potions.WATER), new ItemStack(Items.BONE_MEAL)));
        var r = level.recipeAccess().getRecipeFor(RecipeType.CRAFTING, in, level);
        check(r.isPresent(), "a green water culture of plain water");
        ItemStack g = r.get().value().assemble(in, level.registryAccess());
        var culture = (org.overengineer.bettacraft.food.CultureItem) ModItems.GREEN_WATER_CULTURE.get();
        check(g.is(culture) && culture.duration(g) == Math.round(culture.duration() * 1.5), "1.5 times as long: " + culture.duration(g) + " / " + culture.duration());
        g.set(ModDataComponents.CULTURE_START.get(), level.getGameTime() - culture.duration() - 10);
        check(culture.ripenAt(g, level, h.absolutePos(new BlockPos(1, 5, 1))) == null, "not ripe after the time of swamp water");
        h.succeed();
    }

    /** F13 a: a tank with an external filter and no filter of its own media: he washes the filter out (mulm into his chest); off: none. */
    @GameTest(template = EMPTY, batch = "bettacraft_m842_mulm", timeoutTicks = 200)
    public static void aquaristWashesTheFilter(GameTestHelper h) {
        HiredAquaristGameTests.floor(h);
        HiredAquaristGameTests.home(h);
        ServerPlayer sp = HiredAquaristGameTests.player(h);
        try {
            pool(h, 10, 10);
            TankBlockEntity c = HiredAquaristGameTests.tank(h, 20, 20, sp.getUUID());
            HiredAquaristGameTests.betta(h, c, 84203);
            h.setBlock(new BlockPos(19, 1, 20), ModBlocks.EXTERNAL_FILTER.get().defaultBlockState()
                    .setValue(org.overengineer.bettacraft.equipment.ExternalFilterBlock.FACING, Direction.EAST));
            org.overengineer.bettacraft.tank.TankEquipment.invalidate(c);
            check(!org.overengineer.bettacraft.tank.TankEquipment.filters(h.getLevel(), c).isEmpty(), "the external filter serves the tank");
            AquaristEntity npc = waterNpc(h, sp);
            c.getTank().setWaterQuality(0.3F); // a water change is due
            trip(h, npc, c);
            IItemHandler chest = HiredAquaristGameTests.chest(h);
            check(HiredAquaristGameTests.count(chest, ModItems.MULM.get()) >= 1, "mulm in his chest: " + HiredAquaristGameTests.count(chest, ModItems.MULM.get()));
            check(HiredAquaristGameTests.logged(c.getTank(), "log.bettacraft.aquarist.filter_mulm"), "logged");
            int before = HiredAquaristGameTests.count(chest, ModItems.MULM.get());
            c.getTank().setAquaristDone(AquaristTask.WATER.id(), Long.MIN_VALUE);
            c.getTank().setWaterQuality(0.3F);
            trip(h, npc, c);
            check(HiredAquaristGameTests.count(chest, ModItems.MULM.get()) == before, "at most every three days");
            switchOff(h, Feature.AQUARIST_FILTER_MULM);
            c.getTank().setAquaristDone("filter_mulm", Long.MIN_VALUE);
            c.getTank().setAquaristDone(AquaristTask.WATER.id(), Long.MIN_VALUE);
            c.getTank().setWaterQuality(0.3F);
            trip(h, npc, c);
            check(HiredAquaristGameTests.count(chest, ModItems.MULM.get()) == before, "off: no mulm");
            h.succeed();
        } finally {
            HiredAquaristGameTests.cleanup(h, sp.getUUID());
        }
    }

    // ------------------------------------------------------------------ point 11: doors

    /** Point 11: an open door on his way is closed behind him (it stayed open before). */
    @GameTest(template = EMPTY, batch = "bettacraft_m842_door_open", timeoutTicks = 1600)
    public static void closesAnOpenDoorBehindHim(GameTestHelper h) {
        BlockPos door = new BlockPos(12, 1, 26);
        AquaristPathGameTests.walkThroughTheWall(h, () -> {
            BlockState d = Blocks.OAK_DOOR.defaultBlockState().setValue(DoorBlock.FACING, Direction.EAST).setValue(DoorBlock.OPEN, true);
            AquaristPathGameTests.put(h, door.above(), d.setValue(DoorBlock.HALF, DoubleBlockHalf.UPPER));
            AquaristPathGameTests.put(h, door, d.setValue(DoorBlock.HALF, DoubleBlockHalf.LOWER));
        }, npc -> check(!AquaristPathGameTests.open(h, door), "the door that was open is shut behind him"));
    }

    /** F15 a: both wings of a double door open and shut together. */
    @GameTest(template = EMPTY, batch = "bettacraft_m842_door_double", timeoutTicks = 1600)
    public static void doubleDoorBothWings(GameTestHelper h) {
        BlockPos left = new BlockPos(12, 1, 26), right = new BlockPos(12, 1, 27);
        AquaristPathGameTests.walkThroughTheWall(h, () -> {
            BlockState d = Blocks.OAK_DOOR.defaultBlockState().setValue(DoorBlock.FACING, Direction.EAST);
            for (BlockPos p : List.of(left, right)) {
                DoorHingeSide hinge = p.equals(left) ? DoorHingeSide.LEFT : DoorHingeSide.RIGHT;
                AquaristPathGameTests.put(h, p.above(), d.setValue(DoorBlock.HALF, DoubleBlockHalf.UPPER).setValue(DoorBlock.HINGE, hinge));
                AquaristPathGameTests.put(h, p, d.setValue(DoorBlock.HALF, DoubleBlockHalf.LOWER).setValue(DoorBlock.HINGE, hinge));
            }
        }, npc -> {
            check(!AquaristPathGameTests.open(h, left) && !AquaristPathGameTests.open(h, right), "both wings shut behind him");
            check(npc.doors.openedCount >= 2, "he opened both wings: " + npc.doors.openedCount);
        });
    }

    /** Point 11: the doors he holds open are saved with him; after a load he shuts them at once. */
    @GameTest(template = EMPTY, batch = "bettacraft_m842_door_save", timeoutTicks = 200)
    public static void openDoorsAreSavedWithHim(GameTestHelper h) {
        HiredAquaristGameTests.floor(h);
        ServerPlayer sp = HiredAquaristGameTests.player(h);
        try {
            BlockPos door = new BlockPos(20, 1, 20);
            BlockState d = Blocks.OAK_DOOR.defaultBlockState().setValue(DoorBlock.FACING, Direction.EAST).setValue(DoorBlock.OPEN, true);
            AquaristPathGameTests.put(h, door.above(), d.setValue(DoorBlock.HALF, DoubleBlockHalf.UPPER));
            AquaristPathGameTests.put(h, door, d.setValue(DoorBlock.HALF, DoubleBlockHalf.LOWER));
            AquaristEntity npc = AquaristPathGameTests.hire(h, sp, new BlockPos(4, 1, 4), new BlockPos(4, 1, 8), new Vec3(6.5, 1, 6.5));
            npc.doors.open().add(h.absolutePos(door));
            var tag = npc.doors.save();
            AquaristEntity other = AquaristPathGameTests.hire(h, sp, new BlockPos(8, 1, 4), new BlockPos(8, 1, 8), new Vec3(8.5, 1, 6.5));
            other.doors.load(tag);
            check(other.doors.open().contains(h.absolutePos(door)), "loaded");
            other.setNoAi(false);
            h.succeedWhen(() -> check(!AquaristPathGameTests.open(h, door), "shut after the load"));
        } finally {
            TestGuards.atEnd(h, () -> HiredAquaristGameTests.cleanup(h, sp.getUUID()));
        }
    }
}
