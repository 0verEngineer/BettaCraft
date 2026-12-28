package org.overengineer.bettacraft.gametest;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import org.overengineer.bettacraft.gametest.framework.GameTest;
import org.overengineer.bettacraft.gametest.framework.GameTestFailure;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import org.overengineer.bettacraft.gametest.framework.GameTestHolder;
import org.overengineer.bettacraft.gametest.framework.PrefixGameTestTemplate;
import org.overengineer.bettacraft.BettaCraft;
import org.overengineer.bettacraft.aquarist.AquaristCook;
import org.overengineer.bettacraft.aquarist.AquaristEntity;
import org.overengineer.bettacraft.aquarist.AquaristFood;
import org.overengineer.bettacraft.aquarist.FoodMissing;
import org.overengineer.bettacraft.food.FoodBenchBlock;
import org.overengineer.bettacraft.platform.item.IItemHandler;
import org.overengineer.bettacraft.registry.ModBlocks;
import org.overengineer.bettacraft.registry.ModItems;
import org.overengineer.bettacraft.tank.TankBlockEntity;

/**
 * M84.1 point 12: what the hired aquarist's food making lacks is told per food, by its closest way and its real reason. The user's
 * setup (plain endless water in a 2x2 pool beside his workplace, glass bottles, no swamp, hay infusion possible) reports nothing
 * about water and no swamp water for the infusoria (only for a food without another way); missing salt says salt, missing bottles say bottles; an ingredient of a tag is named as a group; a
 * pool beside the workplace further than 8 blocks from the bench is found.
 */
@GameTestHolder(BettaCraft.MOD_ID)
@PrefixGameTestTemplate(false)
public final class M8412GameTests {
    private static final String EMPTY = "empty_32x10x32";
    private static final org.slf4j.Logger LOGGER = org.slf4j.LoggerFactory.getLogger("bettacraft/gametest");
    /** The pool beside his workplace (the basin at 4 1 4): more than 8 blocks from every bench block. */
    static final List<BlockPos> POOL = List.of(new BlockPos(1, 1, 1), new BlockPos(2, 1, 1), new BlockPos(1, 1, 2), new BlockPos(2, 1, 2));
    static final BlockPos BENCH = new BlockPos(10, 1, 6);

    private M8412GameTests() {}

    private static void check(boolean ok, String what) {
        if (!ok) throw new GameTestFailure(what);
    }

    private static void bench(GameTestHelper h, BlockPos p) {
        h.getLevel().setBlockAndUpdate(h.absolutePos(p), ModBlocks.FOOD_BENCH.get().getStateForPlacement(
                new net.minecraft.world.item.context.DirectionalPlaceContext(h.getLevel(), h.absolutePos(p), net.minecraft.core.Direction.DOWN, ItemStack.EMPTY,
                        net.minecraft.core.Direction.UP)));
    }

    /** The user's setup with the given chest; returns the entries of what he lacks after planning a round. */
    record Result(List<String> lacks, AquaristEntity npc, AquaristFood.Need need) {}

    static Result plan(GameTestHelper h, ServerPlayer sp, List<ItemStack> items) {
        HiredAquaristGameTests.floor(h);
        HiredAquaristGameTests.home(h);
        TankBlockEntity tank = HiredAquaristGameTests.tank(h, 22, 22, sp.getUUID());
        HiredAquaristGameTests.betta(h, tank, 84121);
        bench(h, BENCH);
        bench(h, BENCH.east());
        for (BlockPos w : POOL) h.setBlock(w, Blocks.WATER);
        IItemHandler chest = HiredAquaristGameTests.chest(h);
        for (ItemStack s : items) HiredAquaristGameTests.put(chest, s.copy());
        AquaristEntity npc = HiredAquaristGameTests.npc(h, sp);
        for (int i = 0; i < npc.bag().getSlots(); i++) npc.bag().setStackInSlot(i, ItemStack.EMPTY);
        AquaristFood.Need n = AquaristFood.due(h.getLevel(), npc);
        List<String> out = new ArrayList<>(npc.foodMissing());
        LOGGER.info("[gametest] M84.1 point 12 lacks {} plan {}", out, n == null ? null : n.plan());
        return new Result(out, npc, n);
    }

    static List<String> tokens(List<String> entries) {
        List<String> out = new ArrayList<>();
        for (String e : entries) for (List<String> w : FoodMissing.parse(e).ways()) out.addAll(w);
        return out;
    }

    /**
     * Plain water reported missing (no water, a bucket at a single source, plain water in a swamp): never with the pool. Swamp water
     * stays allowed for a food that has no other way here (mosquito larvae are boiled out of swamp water).
     */
    static boolean anyWater(List<String> entries) {
        for (String t : tokens(entries)) for (String k : List.of("key:water", "key:water_water_bottle", "key:water_water_bucket"))
            if (t.equals(k) || t.contains(k + "~") || t.endsWith("~" + k)) return true;
        return false;
    }

    /** The food has an entry that names swamp water although the hay infusion makes it without. */
    static boolean swampFor(List<String> entries, String food) {
        for (String e : entries) if (e.startsWith("item:" + food + " ") && e.contains("water_swamp_bottle")) return true;
        return false;
    }

    static List<ItemStack> all() {
        return new ArrayList<>(List.of(new ItemStack(Items.GLASS_BOTTLE, 16), new ItemStack(Items.WHEAT, 16), new ItemStack(Items.KELP, 16),
                new ItemStack(ModItems.ARTEMIA_CYSTS.get(), 4), new ItemStack(ModItems.SEA_SALT.get(), 8), new ItemStack(Items.COAL, 8),
                new ItemStack(Items.COD, 8), new ItemStack(Items.BUCKET, 4)));
    }

    static List<ItemStack> without(net.minecraft.world.item.Item item) {
        List<ItemStack> out = all();
        out.removeIf(s -> s.is(item));
        return out;
    }

    /** The user's setup: the pool beside the workplace is his water, nothing about water or swamp water, the hay infusion is made. */
    @GameTest(template = EMPTY, batch = "bettacraft_m8412_user", timeoutTicks = 100)
    public static void userSetupReportsNoWater(GameTestHelper h) {
        ServerPlayer sp = HiredAquaristGameTests.player(h);
        try {
            Result r = plan(h, sp, without(Items.COD));
            List<String> lacks = r.lacks();
            AquaristEntity npc = r.npc();
            var bench = FoodBenchBlock.group(h.getLevel(), h.absolutePos(BENCH));
            BlockPos water = AquaristCook.water(h.getLevel(), npc, bench);
            List<BlockPos> pool = POOL.stream().map(h::absolutePos).toList();
            check(water != null && pool.contains(water), "the pool beside his workplace is his water: " + water);
            for (BlockPos b : bench) for (BlockPos w : pool) check(b.distSqr(w) > 64, "the test pool is more than 8 blocks from the bench");
            check(!anyWater(lacks), "nothing about water: " + lacks);
            check(!swampFor(lacks, "bettacraft:infusoria") && lacks.stream().noneMatch(e -> e.startsWith("item:bettacraft:infusoria ")), "infusoria: no swamp water, the hay infusion makes them: " + lacks);
            var n = r.need();
            check(n != null && n.plan() != null && n.plan().crafts.stream().anyMatch(c -> c.result().is(ModItems.HAY_INFUSION.get())), "the hay infusion is made: " + (n == null ? null : n.plan()));
            h.succeed();
        } finally {
            HiredAquaristGameTests.cleanup(h, sp.getUUID());
        }
    }

    /** No salt: the salt water food lacks salt, not water. */
    @GameTest(template = EMPTY, batch = "bettacraft_m8412_salt", timeoutTicks = 100)
    public static void missingSaltSaysSalt(GameTestHelper h) {
        ServerPlayer sp = HiredAquaristGameTests.player(h);
        try {
            List<String> lacks = plan(h, sp, without(ModItems.SEA_SALT.get())).lacks();
            check(tokens(lacks).stream().anyMatch(t -> t.contains("key:salt")), "salt is missing: " + lacks);
            check(!anyWater(lacks), "not water: " + lacks);
            h.succeed();
        } finally {
            HiredAquaristGameTests.cleanup(h, sp.getUUID());
        }
    }

    /** No glass bottles: bottles are missing, nothing else about the water. */
    @GameTest(template = EMPTY, batch = "bettacraft_m8412_bottles", timeoutTicks = 100)
    public static void missingBottlesSaysBottles(GameTestHelper h) {
        ServerPlayer sp = HiredAquaristGameTests.player(h);
        try {
            List<String> lacks = plan(h, sp, without(Items.GLASS_BOTTLE)).lacks();
            check(tokens(lacks).stream().anyMatch(t -> t.contains("key:bottles")), "bottles are missing: " + lacks);
            check(!anyWater(lacks), "not water: " + lacks);
            h.succeed();
        } finally {
            HiredAquaristGameTests.cleanup(h, sp.getUUID());
        }
    }

    /** No raw fish: the ingredient is named as a group (two examples and how many), per food, each food once, at most two ways. */
    @GameTest(template = EMPTY, batch = "bettacraft_m8412_group", timeoutTicks = 100)
    public static void tagIngredientNamedAsGroup(GameTestHelper h) {
        ServerPlayer sp = HiredAquaristGameTests.player(h);
        try {
            List<String> lacks = plan(h, sp, without(Items.COD)).lacks();
            List<String> groups = tokens(lacks).stream().filter(t -> t.startsWith("any:") || t.contains("~any:")).toList();
            check(!groups.isEmpty(), "a group of items is named: " + lacks);
            check(tokens(lacks).stream().noneMatch(t -> t.equals("item:minecraft:cod")), "not just Raw Cod: " + lacks);
            List<String> subjects = new ArrayList<>();
            for (String e : lacks) {
                FoodMissing.Entry en = FoodMissing.parse(e);
                check(en.subject().startsWith("item:"), "an entry is a food: " + e);
                check(!subjects.contains(en.subject()), "each food once: " + lacks);
                subjects.add(en.subject());
                check(!en.ways().isEmpty() && en.ways().size() <= 2, "one or two ways: " + e);
            }
            check(lacks.size() <= FoodMissing.MAX_FOODS, "at most " + FoodMissing.MAX_FOODS + " foods");
            h.succeed();
        } finally {
            HiredAquaristGameTests.cleanup(h, sp.getUUID());
        }
    }

    /**
     * Rotifers: the two recipes of the rotifer culture (with rotifers and phytoplankton, or as a start from phytoplankton and
     * infusoria) both lack phytoplankton; that is said (with where it grows), never "rotifers" for rotifers, and no room on a bench
     * whose jars ripen is no lack.
     */
    @GameTest(template = EMPTY, batch = "bettacraft_m8412_rotifers", timeoutTicks = 100)
    public static void rotifersNotTheirOwnIngredient(GameTestHelper h) {
        ServerPlayer sp = HiredAquaristGameTests.player(h);
        try {
            List<String> lacks = plan(h, sp, all()).lacks();
            String rot = lacks.stream().filter(e -> e.startsWith("item:bettacraft:rotifers ")).findFirst().orElse(null);
            check(rot != null, "rotifers lack something: " + lacks);
            FoodMissing.Entry e = FoodMissing.parse(rot);
            check(e.ways().size() == 1, "one way (what both recipes lack): " + rot);
            List<String> w = e.ways().getFirst();
            check(w.contains("grown:bettacraft:phytoplankton,bettacraft:phytoplankton_culture"), "phytoplankton first, with where it grows: " + rot);
            for (String t : w) check(!t.contains("item:bettacraft:rotifers") || t.contains("starter:"), "rotifers are not their own ingredient: " + rot);
            check(!w.contains("key:place"), "the bench is full of ripening jars: no lack: " + rot);
            check(w.stream().noneMatch(x -> x.startsWith("grown:bettacraft:infusoria,")), "infusoria he makes himself (hay infusion): not missing: " + rot);
            for (String x : lacks) {
                FoodMissing.Entry en = FoodMissing.parse(x);
                for (List<String> way : en.ways()) for (String t : way) check(!t.equals(en.subject()) && !t.contains("~" + en.subject()) && !t.startsWith("or:" + en.subject() + "~"),
                        "no food is its own ingredient: " + x);
            }
            h.succeed();
        } finally {
            HiredAquaristGameTests.cleanup(h, sp.getUUID());
        }
    }

    /**
     * In a swamp a bottle filled at water gives swamp water (as for a player): the infusoria take the swamp water way (the hay
     * infusion's plain water bottle is not offered as the alternative), swamp water and water are never missing.
     */
    @GameTest(template = EMPTY, batch = "bettacraft_m8412_swamp", timeoutTicks = 100)
    public static void swampGivesSwampWater(GameTestHelper h) {
        ServerPlayer sp = HiredAquaristGameTests.player(h);
        try {
            BlockPos a = h.absolutePos(new BlockPos(0, 0, 0)), b = h.absolutePos(new BlockPos(31, 9, 31));
            // M84.2: the water of the place by the test hook (fillbiome is not reliable next to tests that change biomes)
            var before = org.overengineer.bettacraft.containers.WaterFill.testPlace;
            org.overengineer.bettacraft.containers.WaterFill.testPlace = (level, pos) -> level == h.getLevel() && pos.getX() >= a.getX() && pos.getX() <= b.getX()
                    && pos.getY() >= a.getY() && pos.getY() <= b.getY() && pos.getZ() >= a.getZ() && pos.getZ() <= b.getZ()
                    ? org.overengineer.bettacraft.containers.WaterFill.Kind.SWAMP : before == null ? null : before.apply(level, pos);
            TestGuards.atEnd(h, () -> org.overengineer.bettacraft.containers.WaterFill.testPlace = null);
            // the food range of 16 would find the water of a neighbouring test; the pool of this one is within 8
            var range = org.overengineer.bettacraft.config.ServerConfig.AQUARIST_FOOD_RANGE;
            int wasRange = range.get();
            range.set(8);
            TestGuards.atEnd(h, () -> range.set(wasRange));
            check(org.overengineer.bettacraft.containers.WaterFill.place(h.getLevel(), h.absolutePos(POOL.getFirst())) == org.overengineer.bettacraft.containers.WaterFill.Kind.SWAMP,
                    "the pool is in a swamp");
            Result r = plan(h, sp, without(Items.WHEAT));
            // without leaves or wheat the infusoria lack only what the swamp water culture needs besides the water (no "plain water")
            for (String e : r.lacks()) if (e.startsWith("item:bettacraft:infusoria ")) check(!e.contains("key:water"), "infusoria: the swamp water way, no water: " + e);
            check(r.lacks().stream().noneMatch(e -> e.contains("water_swamp_bottle")), "swamp water is there: " + r.lacks());
            check(tokens(r.lacks()).stream().noneMatch(t -> t.equals("key:water")), "water is there: " + r.lacks());
            h.succeed();
        } finally {
            HiredAquaristGameTests.cleanup(h, sp.getUUID());
        }
    }

    static void biome(GameTestHelper h, BlockPos a, BlockPos b, String biome) {
        // fillbiome does nothing when a chunk of the box is not loaded (M84.2: load them first)
        for (int x = Math.min(a.getX(), b.getX()); x <= Math.max(a.getX(), b.getX()) + 15; x += 16)
            for (int z = Math.min(a.getZ(), b.getZ()); z <= Math.max(a.getZ(), b.getZ()) + 15; z += 16) h.getLevel().getChunk(x >> 4, z >> 4);
        var server = h.getLevel().getServer();
        server.getCommands().performPrefixedCommand(server.createCommandSourceStack().withSuppressedOutput().withLevel(h.getLevel()),
                "fillbiome " + a.getX() + " " + a.getY() + " " + a.getZ() + " " + b.getX() + " " + b.getY() + " " + b.getZ() + " " + biome);
    }
}
