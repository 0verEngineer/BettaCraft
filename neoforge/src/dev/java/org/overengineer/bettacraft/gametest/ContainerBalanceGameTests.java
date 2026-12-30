package org.overengineer.bettacraft.gametest;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.NonNullList;
import net.minecraft.core.registries.BuiltInRegistries;
import org.overengineer.bettacraft.gametest.framework.GameTest;
import org.overengineer.bettacraft.gametest.framework.GameTestFailure;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.item.alchemy.Potions;
import net.minecraft.world.item.crafting.AbstractCookingRecipe;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.item.crafting.ShapedRecipe;
import net.minecraft.world.item.crafting.SingleRecipeInput;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.AbstractFurnaceBlockEntity;
import net.minecraft.world.phys.AABB;
import org.overengineer.bettacraft.gametest.framework.GameTestHolder;
import org.overengineer.bettacraft.gametest.framework.PrefixGameTestTemplate;
import org.overengineer.bettacraft.BettaCraft;
import org.overengineer.bettacraft.aquarist.AquaristEntity;
import org.overengineer.bettacraft.aquarist.AquaristFood;
import org.overengineer.bettacraft.aquarist.AquaristTask;
import org.overengineer.bettacraft.food.CultureItem;
import org.overengineer.bettacraft.food.CultureTubBlockEntity;
import org.overengineer.bettacraft.food.FoodMakerBlockEntity;
import org.overengineer.bettacraft.food.FoodMakerRecipe;
import org.overengineer.bettacraft.platform.Platform;
import org.overengineer.bettacraft.registry.ModBlocks;
import org.overengineer.bettacraft.registry.ModItems;
import org.overengineer.bettacraft.registry.ModTags;

/**
 * M84.2 (Grundsatz: no container is lost or duplicated): glass bottles, buckets and bowls are counted through every recipe of the
 * mod (crafting, furnace, smoker, campfire, food maker), the cultures, the salt chain and the aquarist's ways at the hatchery and the
 * food maker. A container is an empty bottle, bucket or bowl, or an item whose crafting remainder is one (larvae, daphnia, water and
 * sea water buckets, honey bottles ...), a water, swamp water or salt water bottle, or a culture (the container of what it becomes).
 */
@GameTestHolder(BettaCraft.MOD_ID)
@PrefixGameTestTemplate(false)
public final class ContainerBalanceGameTests {
    private static final String EMPTY = "empty_32x10x32";

    /**
     * Crafting recipes that use a container as a building material (the block keeps the glass or the bucket; it has no content and
     * no way back), each with its reason. A recipe missing here that loses or makes a container fails the test, and so does an
     * entry without its recipe.
     */
    static final Map<String, String> ALLOWED = new LinkedHashMap<>();

    static {
        for (String id : List.of("mister", "lily_pipe", "food_bench", "ph_test_kit")) ALLOWED.put(id, "glass bottle as a building material");
        for (String id : List.of("calcium_reactor", "fertilizer_maker", "ro_unit", "transport_tub"))
            ALLOWED.put(id, "bucket as a building material");
        ALLOWED.put("decor_coconut_cave", "bowl as a building material (the coconut shell)");
    }

    private ContainerBalanceGameTests() {}

    private static void check(boolean ok, String what) {
        if (!ok) throw new GameTestFailure(what);
    }

    /** Containers of a stack: {glass, bucket, bowl}. */
    static int[] of(ItemStack s) {
        int[] c = new int[3];
        add(c, s, s.getCount(), 0);
        return c;
    }

    private static void add(int[] c, ItemStack s, int n, int depth) {
        if (s.isEmpty() || n <= 0 || depth > 3) return;
        Item i = s.getItem();
        if (i == Items.GLASS_BOTTLE || i == Items.POTION || i == Items.SPLASH_POTION || i == Items.LINGERING_POTION
                || i == ModItems.SWAMP_WATER_BOTTLE.get() || i == ModItems.SALT_WATER_BOTTLE.get()) c[0] += n;
        else if (i == Items.BUCKET) c[1] += n;
        else if (i == Items.BOWL) c[2] += n;
        else if (i instanceof CultureItem ci) add(c, new ItemStack(ci.result()), n, depth + 1);
        else {
            ItemStack r = Platform.get().craftingRemainder(s.copyWithCount(1));
            if (!r.isEmpty()) add(c, r, n * r.getCount(), depth + 1);
        }
    }

    static int[] sum(List<ItemStack> stacks) {
        int[] c = new int[3];
        for (ItemStack s : stacks) {
            int[] o = of(s);
            for (int k = 0; k < 3; k++) c[k] += o[k];
        }
        return c;
    }

    static String str(int[] c) {
        return c[0] + " glass, " + c[1] + " buckets, " + c[2] + " bowls";
    }

    private static ItemStack first(Ingredient ing) {
        List<ItemStack> items = org.overengineer.bettacraft.crafting.RecipeCompat.stacks(ing);
        return items.isEmpty() ? ItemStack.EMPTY : items.getFirst().copyWithCount(1);
    }

    // ------------------------------------------------------------------ crafting

    /** Every crafting recipe of the mod: containers in = containers of the result + of what stays in the grid; a list of reasons for the rest. */
    @GameTest(template = EMPTY, batch = "bettacraft_m842_containers", timeoutTicks = 100)
    public static void craftingRecipesKeepTheirContainers(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        List<String> bad = new ArrayList<>();
        Set<String> seen = new java.util.HashSet<>();
        int checked = 0;
        for (RecipeHolder<CraftingRecipe> holder : org.overengineer.bettacraft.crafting.RecipeCompat.byType(level.recipeAccess(), RecipeType.CRAFTING)) {
            if (!holder.id().identifier().getNamespace().equals(BettaCraft.MOD_ID)) continue;
            CraftingRecipe r = holder.value();
            List<ItemStack> in = new ArrayList<>();
            CraftingInput input;
            if (r instanceof ShapedRecipe sr) {
                for (java.util.Optional<Ingredient> ing : sr.getIngredients()) in.add(ing.map(ContainerBalanceGameTests::first).orElse(ItemStack.EMPTY));
                input = CraftingInput.of(sr.getWidth(), sr.getHeight(), in);
            } else {
                for (Ingredient ing : r.placementInfo().ingredients()) in.add(first(ing));
                if (in.isEmpty() || in.size() > 9) continue;
                int w = Math.min(3, in.size());
                List<ItemStack> grid = new ArrayList<>(in);
                while (grid.size() % w != 0) grid.add(ItemStack.EMPTY);
                input = CraftingInput.of(w, grid.size() / w, grid);
            }
            if (!r.matches(input, level)) continue; // a special recipe (tank, cabinet of stone ...) that needs other items
            String path = holder.id().identifier().getPath();
            seen.add(path);
            checked++;
            ItemStack result = r.assemble(input, level.registryAccess());
            NonNullList<ItemStack> rest = r.getRemainingItems(input);
            int[] a = sum(in), out = of(result), left = sum(rest);
            boolean ok = true;
            for (int k = 0; k < 3; k++) if (a[k] != out[k] + left[k]) ok = false;
            if (!ok && !ALLOWED.containsKey(path)) bad.add(path + ": in " + str(a) + ", result " + str(out) + ", left " + str(left));
            if (ok && ALLOWED.containsKey(path)) bad.add(path + " keeps its containers: remove it from the list");
        }
        for (String id : ALLOWED.keySet()) if (!seen.contains(id)) bad.add("listed but no recipe: " + id);
        check(checked > 50, "recipes checked: " + checked);
        check(bad.isEmpty(), "containers lost or made: " + bad);
        h.succeed();
    }

    /** A water canister with {@code mb} of {@code kind}. */
    static ItemStack canister(int mb, org.overengineer.bettacraft.containers.WaterFill.Kind kind) {
        ItemStack c = new ItemStack(ModItems.WATER_CANISTER.get());
        org.overengineer.bettacraft.containers.WaterCanisterItem.set(c, mb, kind);
        return c;
    }

    /** The grid of a canister and {@code bottles} (3 x 3, the canister first). */
    private static CraftingInput grid(ItemStack can, List<ItemStack> bottles) {
        List<ItemStack> g = new ArrayList<>();
        g.add(can);
        g.addAll(bottles);
        while (g.size() < 9) g.add(ItemStack.EMPTY);
        return CraftingInput.of(3, 3, g);
    }

    /** Glass bottles (empty and filled) and canisters of a crafting: in, result, remainders; true when both stay the same. */
    private static String balance(CraftingInput in, ItemStack result, List<ItemStack> rest) {
        int glassIn = 0, glassOut = 0, canIn = 0, canOut = 0, waterIn = 0, waterOut = 0;
        for (int i = 0; i < in.size(); i++) {
            ItemStack s = in.getItem(i);
            glassIn += of(s)[0];
            if (s.is(ModItems.WATER_CANISTER.get())) {
                canIn++;
                waterIn += org.overengineer.bettacraft.containers.WaterCanisterItem.water(s);
            } else if (org.overengineer.bettacraft.containers.WaterFill.bottleKind(s) != null) waterIn += 250;
        }
        List<ItemStack> outs = new ArrayList<>(rest);
        outs.add(result);
        for (ItemStack s : outs) {
            glassOut += of(s)[0];
            if (s.is(ModItems.WATER_CANISTER.get())) {
                canOut += s.getCount();
                waterOut += org.overengineer.bettacraft.containers.WaterCanisterItem.water(s);
            } else if (org.overengineer.bettacraft.containers.WaterFill.bottleKind(s) != null) waterOut += 250 * s.getCount();
        }
        return glassIn == glassOut && canIn == canOut && waterIn == waterOut ? null
                : "glass " + glassIn + " -> " + glassOut + ", canisters " + canIn + " -> " + canOut + ", water " + waterIn + " -> " + waterOut + " mB";
    }

    /**
     * M84.2 (F20 c): the water canister and glass bottles in a crafting grid: 1 to 8 empty bottles are filled (as far as the water
     * goes), filled bottles are poured in (if all fit, one kind); no bottle, canister or water is made or lost; off: no recipe.
     */
    @GameTest(template = EMPTY, batch = "bettacraft_m842_canister_grid", timeoutTicks = 100)
    public static void canisterFillsAndEmptiesBottles(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        var PLAIN = org.overengineer.bettacraft.containers.WaterFill.Kind.PLAIN;
        var SWAMP = org.overengineer.bettacraft.containers.WaterFill.Kind.SWAMP;
        var SALT = org.overengineer.bettacraft.containers.WaterFill.Kind.SALT;
        List<String> bad = new ArrayList<>();
        // filling: a full canister fills 1..8 bottles of its water
        for (var kind : List.of(PLAIN, SWAMP, SALT)) for (int n = 1; n <= 8; n++) {
            List<ItemStack> bottles = new ArrayList<>();
            for (int i = 0; i < n; i++) bottles.add(new ItemStack(Items.GLASS_BOTTLE));
            CraftingInput in = grid(canister(2000, kind), bottles);
            var r = level.recipeAccess().getRecipeFor(RecipeType.CRAFTING, in, level);
            if (r.isEmpty()) {
                bad.add(kind + " x" + n + ": no recipe");
                continue;
            }
            ItemStack result = r.get().value().assemble(in, level.registryAccess());
            List<ItemStack> rest = r.get().value().getRemainingItems(in);
            if (org.overengineer.bettacraft.containers.WaterFill.bottleKind(result) != kind) bad.add(kind + " x" + n + ": result " + result);
            String b = balance(in, result, rest);
            if (b != null) bad.add(kind + " x" + n + ": " + b);
            long left = rest.stream().filter(s -> s.is(ModItems.WATER_CANISTER.get())).mapToInt(org.overengineer.bettacraft.containers.WaterCanisterItem::water).sum();
            if (left != 2000 - 250L * n) bad.add(kind + " x" + n + ": the canister keeps " + left);
        }
        // not enough water, a full canister, two kinds, another water than the canister's: no crafting
        List<CraftingInput> none = List.of(
                grid(canister(500, PLAIN), List.of(new ItemStack(Items.GLASS_BOTTLE), new ItemStack(Items.GLASS_BOTTLE), new ItemStack(Items.GLASS_BOTTLE))),
                grid(canister(0, PLAIN), List.of(new ItemStack(Items.GLASS_BOTTLE))),
                grid(canister(1900, PLAIN), List.of(org.overengineer.bettacraft.containers.WaterFill.bottle(PLAIN))),
                grid(canister(250, SALT), List.of(org.overengineer.bettacraft.containers.WaterFill.bottle(SWAMP))),
                grid(canister(0, PLAIN), List.of(org.overengineer.bettacraft.containers.WaterFill.bottle(SWAMP), org.overengineer.bettacraft.containers.WaterFill.bottle(SALT))),
                grid(canister(1000, PLAIN), List.of(new ItemStack(Items.GLASS_BOTTLE), org.overengineer.bettacraft.containers.WaterFill.bottle(PLAIN))));
        for (int i = 0; i < none.size(); i++) {
            var in = none.get(i);
            if (level.recipeAccess().getRecipeFor(RecipeType.CRAFTING, in, level)
                    .filter(r -> r.value() instanceof org.overengineer.bettacraft.containers.CanisterBottleRecipe).isPresent()) bad.add("case " + i + " crafts");
        }
        // emptying: bottles of one water into an empty or a same canister
        for (var kind : List.of(PLAIN, SWAMP, SALT)) for (int start : new int[]{0, 1000}) {
            List<ItemStack> bottles = new ArrayList<>();
            for (int i = 0; i < 4; i++) bottles.add(org.overengineer.bettacraft.containers.WaterFill.bottle(kind));
            CraftingInput in = grid(canister(start, kind), bottles);
            var r = level.recipeAccess().getRecipeFor(RecipeType.CRAFTING, in, level);
            if (r.isEmpty()) {
                bad.add("pour " + kind + " into " + start + ": no recipe");
                continue;
            }
            ItemStack result = r.get().value().assemble(in, level.registryAccess());
            List<ItemStack> rest = r.get().value().getRemainingItems(in);
            if (!result.is(ModItems.WATER_CANISTER.get()) || org.overengineer.bettacraft.containers.WaterCanisterItem.water(result) != start + 1000
                    || org.overengineer.bettacraft.containers.WaterCanisterItem.kind(result) != kind) bad.add("pour " + kind + " into " + start + ": result " + result);
            String b = balance(in, result, rest);
            if (b != null) bad.add("pour " + kind + " into " + start + ": " + b);
        }
        check(bad.isEmpty(), "canister and bottles: " + bad);
        boolean was = org.overengineer.bettacraft.config.Features.own(org.overengineer.bettacraft.config.Feature.CANISTER_BOTTLES);
        org.overengineer.bettacraft.config.Features.set(org.overengineer.bettacraft.config.Feature.CANISTER_BOTTLES, false);
        TestGuards.atEnd(h, () -> org.overengineer.bettacraft.config.Features.set(org.overengineer.bettacraft.config.Feature.CANISTER_BOTTLES, was));
        CraftingInput in = grid(canister(2000, PLAIN), List.of(new ItemStack(Items.GLASS_BOTTLE)));
        check(level.recipeAccess().getRecipeFor(RecipeType.CRAFTING, in, level).isEmpty(), "off: no crafting");
        h.succeed();
    }

    /** F21 a: every example the recipe viewers show for the canister is what the real recipe crafts (six: fill and pour, three waters). */
    @GameTest(template = EMPTY, batch = "bettacraft_m842_containers", timeoutTicks = 100)
    public static void canisterViewerExamplesCraft(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        var pages = org.overengineer.bettacraft.compat.CanisterBottleInfo.pages();
        check(pages.size() == 6, "six examples: " + pages.size());
        for (var c : pages) {
            CraftingInput in = grid(c.inputs().get(0), List.of(c.inputs().get(1)));
            var r = level.recipeAccess().getRecipeFor(RecipeType.CRAFTING, in, level);
            check(r.isPresent(), "a recipe for " + c.inputs());
            ItemStack out = r.get().value().assemble(in, level.registryAccess());
            check(ItemStack.isSameItemSameComponents(out, c.result()), "the example's result " + c.result() + " is what it crafts: " + out);
        }
        h.succeed();
    }

    /** F18: water bucket + salt = sea water; the water bucket's bucket is in the result, not given back as well; a bottle of salt gives its bottle. */
    @GameTest(template = EMPTY, batch = "bettacraft_m842_containers", timeoutTicks = 100)
    public static void seaWaterBucketGivesNoSecondBucket(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        for (ItemStack salt : List.of(new ItemStack(ModItems.SEA_SALT.get()), new ItemStack(ModItems.SALT_BOTTLE.get()))) {
            CraftingInput in = CraftingInput.of(2, 1, List.of(new ItemStack(Items.WATER_BUCKET), salt));
            var r = level.recipeAccess().getRecipeFor(RecipeType.CRAFTING, in, level);
            check(r.isPresent() && r.get().value().assemble(in, level.registryAccess()).is(ModItems.SEA_WATER_BUCKET.get()), "sea water from " + salt);
            List<ItemStack> rest = r.get().value().getRemainingItems(in);
            int buckets = 0, bottles = 0;
            for (ItemStack s : rest) {
                if (s.is(Items.BUCKET)) buckets += s.getCount();
                if (s.is(Items.GLASS_BOTTLE)) bottles += s.getCount();
            }
            check(buckets == 0, "no second bucket with " + salt + ": " + rest);
            check(bottles == (salt.is(ModItems.SALT_BOTTLE.get()) ? 1 : 0), "the bottle of the salt bottle comes back: " + rest);
        }
        h.succeed();
    }

    /** F14: salt water bottle and sea water bucket boil in a furnace to a bottle and a bucket of salt; crafted to 1 and 4 sea salt, the container stays. */
    @GameTest(template = EMPTY, batch = "bettacraft_m842_containers", timeoutTicks = 100)
    public static void saltStaysInItsContainer(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        HiredAquaristGameTests.floor(h);
        BlockPos fp = new BlockPos(4, 1, 4), fp2 = new BlockPos(8, 1, 4);
        h.setBlock(fp, Blocks.FURNACE);
        h.setBlock(fp2, Blocks.FURNACE);
        AbstractFurnaceBlockEntity f = (AbstractFurnaceBlockEntity) level.getBlockEntity(h.absolutePos(fp));
        AbstractFurnaceBlockEntity f2 = (AbstractFurnaceBlockEntity) level.getBlockEntity(h.absolutePos(fp2));
        f.setItem(0, new ItemStack(ModItems.SALT_WATER_BOTTLE.get(), 16));
        f.setItem(1, new ItemStack(Items.COAL, 4));
        f2.setItem(0, new ItemStack(ModItems.SEA_WATER_BUCKET.get()));
        f2.setItem(1, new ItemStack(Items.COAL, 1));
        cook(level, f, 16 * 220);
        cook(level, f2, 220);
        check(f.getItem(2).is(ModItems.SALT_BOTTLE.get()) && f.getItem(2).getCount() == 16 && f.getItem(0).isEmpty(), "16 bottles of salt: " + f.getItem(0) + " / " + f.getItem(2));
        check(f2.getItem(2).is(ModItems.SALT_BUCKET.get()) && f2.getItem(0).isEmpty(), "a bucket of salt: " + f2.getItem(2));
        check(level.getEntitiesOfClass(ItemEntity.class, new AABB(h.absolutePos(fp)).inflate(6)).isEmpty(), "nothing lies on the furnaces");
        // crafting: a bucket of salt = 4 sea salt and the bucket in the grid; a bottle of salt = 1 and the bottle
        for (var e : Map.of(ModItems.SALT_BUCKET.get(), 4, ModItems.SALT_BOTTLE.get(), 1).entrySet()) {
            CraftingInput in = CraftingInput.of(1, 1, List.of(new ItemStack(e.getKey())));
            var r = level.recipeAccess().getRecipeFor(RecipeType.CRAFTING, in, level);
            check(r.isPresent(), "a recipe for " + e.getKey());
            ItemStack out = r.get().value().assemble(in, level.registryAccess());
            check(out.is(ModItems.SEA_SALT.get()) && out.getCount() == e.getValue(), e.getKey() + " gives " + e.getValue() + " sea salt: " + out);
            ItemStack left = r.get().value().getRemainingItems(in).get(0);
            check(left.is(e.getKey() == ModItems.SALT_BUCKET.get() ? Items.BUCKET : Items.GLASS_BOTTLE), "the container stays: " + left);
        }
        // the bottle of salt is salt: a salt water bottle of it gives the bottle back; the bucket is not salt (it is worth 4)
        check(new ItemStack(ModItems.SALT_BOTTLE.get()).is(ModTags.SALT) && !new ItemStack(ModItems.SALT_BUCKET.get()).is(ModTags.SALT), "salt tag");
        ItemStack water = PotionContents.createItemStack(Items.POTION, Potions.WATER);
        CraftingInput in = CraftingInput.of(2, 1, List.of(water, new ItemStack(ModItems.SALT_BOTTLE.get())));
        var r = level.recipeAccess().getRecipeFor(RecipeType.CRAFTING, in, level);
        check(r.isPresent() && r.get().value().assemble(in, level.registryAccess()).is(ModItems.SALT_WATER_BOTTLE.get()), "salt water of a bottle of salt");
        check(r.get().value().getRemainingItems(in).stream().anyMatch(s -> s.is(Items.GLASS_BOTTLE)), "its bottle comes back");
        h.succeed();
    }

    /** Runs a furnace's server tick {@code ticks} times at once (the test does not wait ten seconds per item). */
    static void cook(ServerLevel level, AbstractFurnaceBlockEntity f, int ticks) {
        for (int i = 0; i < ticks; i++) AbstractFurnaceBlockEntity.serverTick(level, f.getBlockPos(), level.getBlockState(f.getBlockPos()), f);
    }

    /** Every furnace and smoker recipe of the mod with a container in its input, in a real furnace: the containers stay together, nothing drops. */
    @GameTest(template = EMPTY, batch = "bettacraft_m842_containers", timeoutTicks = 100)
    public static void cookingRecipesKeepTheirContainers(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        HiredAquaristGameTests.floor(h);
        List<String> bad = new ArrayList<>();
        int x = 1, n = 0;
        for (var type : List.of(RecipeType.SMELTING, RecipeType.SMOKING)) {
            for (RecipeHolder<? extends AbstractCookingRecipe> holder : org.overengineer.bettacraft.crafting.RecipeCompat.byType(level.recipeAccess(), type)) {
                if (!holder.id().identifier().getNamespace().equals(BettaCraft.MOD_ID)) continue;
                ItemStack input = first(holder.value().input());
                if (sum(List.of(input))[0] + sum(List.of(input))[1] + sum(List.of(input))[2] == 0) continue;
                BlockPos at = new BlockPos(x, 1, 2);
                x += 2;
                h.setBlock(at, type == RecipeType.SMOKING ? Blocks.SMOKER : Blocks.FURNACE);
                AbstractFurnaceBlockEntity f = (AbstractFurnaceBlockEntity) level.getBlockEntity(h.absolutePos(at));
                int count = Math.min(4, input.getMaxStackSize());
                f.setItem(0, input.copyWithCount(count));
                f.setItem(1, new ItemStack(Items.COAL, 2));
                int[] before = of(input.copyWithCount(count));
                cook(level, f, count * 420);
                int[] after = sum(List.of(f.getItem(0), f.getItem(1), f.getItem(2)));
                for (ItemEntity e : level.getEntitiesOfClass(ItemEntity.class, new AABB(h.absolutePos(at)).inflate(2))) {
                    int[] o = of(e.getItem());
                    for (int k = 0; k < 3; k++) after[k] += o[k];
                    e.discard();
                }
                n++;
                if (before[0] != after[0] || before[1] != after[1] || before[2] != after[2]) bad.add(holder.id() + ": " + str(before) + " -> " + str(after));
                if (x > 30) break;
            }
        }
        check(n >= 3, "recipes checked: " + n);
        check(bad.isEmpty(), "containers lost or made: " + bad);
        h.succeed();
    }

    /** Every food maker recipe: its result and the bottles the maker gives back (one per used bottled ingredient) hold the containers it took. */
    @GameTest(template = EMPTY, batch = "bettacraft_m842_containers", timeoutTicks = 100)
    public static void foodMakerRecipesKeepTheirContainers(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        List<String> bad = new ArrayList<>();
        int n = 0;
        for (RecipeHolder<FoodMakerRecipe> holder : FoodMakerBlockEntity.recipes(level.recipeAccess())) {
            int[] in = new int[3], back = new int[3];
            for (var si : holder.value().ingredients()) {
                ItemStack s = first(si.ingredient()).copyWithCount(si.count());
                int[] o = of(s);
                ItemStack r = Platform.get().craftingRemainder(s.copyWithCount(1));
                int[] b = r.isEmpty() ? new int[3] : of(r.copyWithCount(r.getCount() * si.count()));
                for (int k = 0; k < 3; k++) {
                    in[k] += o[k];
                    back[k] += b[k];
                }
            }
            int[] out = of(holder.value().result().copy());
            n++;
            for (int k = 0; k < 3; k++) if (in[k] != out[k] + back[k]) bad.add(holder.id() + ": in " + str(in) + ", result " + str(out) + ", back " + str(back));
        }
        check(n > 3, "recipes checked: " + n);
        check(bad.isEmpty(), "containers lost or made: " + bad);
        h.succeed();
    }

    /** Every culture ripens 1:1 into its food (the bottle of the culture is the bottle of the food). */
    @GameTest(template = EMPTY, batch = "bettacraft_m842_containers", timeoutTicks = 100)
    public static void culturesRipenOneToOne(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        List<String> bad = new ArrayList<>();
        for (Item i : BuiltInRegistries.ITEM) {
            if (!(i instanceof CultureItem ci) || !BuiltInRegistries.ITEM.getKey(i).getNamespace().equals(BettaCraft.MOD_ID)) continue;
            ItemStack s = new ItemStack(i, 3);
            s.set(org.overengineer.bettacraft.registry.ModDataComponents.CULTURE_START.get(), level.getGameTime() - 100_000_000L);
            ItemStack ripe = ci.ripenAt(s, level, h.absolutePos(new BlockPos(1, 5, 1)));
            if (ci.needsLight() && ripe == null) continue; // light is checked elsewhere
            if (ripe == null || ripe.getCount() != 3 || ripe.getItem() != ci.result()) bad.add(i + " -> " + ripe);
        }
        check(bad.isEmpty(), "cultures: " + bad);
        h.succeed();
    }

    /** F17 b: the fruit fly culture takes a bottle per culture and the fruit flies give it back; yeast is a plain item, 8 of a mushroom and sugar. */
    @GameTest(template = EMPTY, batch = "bettacraft_m842_containers", timeoutTicks = 100)
    public static void fruitFliesAndYeastLoseNoContainer(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        check(Platform.get().craftingRemainder(new ItemStack(ModItems.FRUIT_FLIES.get())).is(Items.GLASS_BOTTLE), "fruit flies leave their bottle");
        CraftingInput yeast = CraftingInput.of(2, 1, List.of(new ItemStack(Items.BROWN_MUSHROOM), new ItemStack(Items.SUGAR)));
        var r = level.recipeAccess().getRecipeFor(RecipeType.CRAFTING, yeast, level);
        check(r.isPresent() && r.get().value().assemble(yeast, level.registryAccess()).is(ModItems.YEAST.get())
                && r.get().value().assemble(yeast, level.registryAccess()).getCount() == 8, "8 yeast without a bowl");
        check(Platform.get().craftingRemainder(new ItemStack(ModItems.YEAST.get())).isEmpty(), "yeast has no container");
        h.succeed();
    }

    // ------------------------------------------------------------------ the aquarist

    /** Fault 3: at a hatchery whose bottle slot is full he keeps his salt water bottles (they were thrown away one by one). */
    @GameTest(template = EMPTY, batch = "bettacraft_m842_containers_npc", timeoutTicks = 200)
    public static void aquaristKeepsSaltWaterAtFullHatchery(GameTestHelper h) {
        HiredAquaristGameTests.floor(h);
        HiredAquaristGameTests.home(h);
        ServerPlayer sp = HiredAquaristGameTests.player(h);
        try {
            HiredAquaristGameTests.tank(h, 20, 20, sp.getUUID());
            BlockPos b0 = new BlockPos(8, 1, 4);
            h.setBlock(b0, ModBlocks.FOOD_BENCH.get().defaultBlockState());
            BlockPos tubAt = b0.above();
            h.setBlock(tubAt, ModBlocks.ARTEMIA_HATCHERY.get().defaultBlockState());
            CultureTubBlockEntity tub = (CultureTubBlockEntity) h.getLevel().getBlockEntity(h.absolutePos(tubAt));
            tub.items().setStackInSlot(CultureTubBlockEntity.BOTTLES, new ItemStack(Items.GLASS_BOTTLE, 64));
            AquaristEntity npc = HiredAquaristGameTests.npc(h, sp);
            for (int i = 0; i < npc.bag().getSlots(); i++) npc.bag().setStackInSlot(i, ItemStack.EMPTY);
            npc.bag().setStackInSlot(0, new ItemStack(ModItems.SALT_WATER_BOTTLE.get(), 8));
            npc.setTaskLevel(AquaristTask.FOOD, 2);
            AquaristFood.work(h.getLevel(), npc, List.of(h.absolutePos(b0)));
            int bottles = 0;
            for (int i = 0; i < npc.bag().getSlots(); i++) if (npc.bag().getStackInSlot(i).is(ModItems.SALT_WATER_BOTTLE.get())) bottles += npc.bag().getStackInSlot(i).getCount();
            check(bottles == 8, "he kept his 8 salt water bottles: " + bottles + ", water " + tub.water());
            h.succeed();
        } finally {
            HiredAquaristGameTests.cleanup(h, sp.getUUID());
        }
    }

    /** Fault 6: the empty bottles of frozen food in a maker's inputs: he takes them out and loads the maker again, twice in a row. */
    @GameTest(template = EMPTY, batch = "bettacraft_m842_containers_npc", timeoutTicks = 200)
    public static void aquaristClearsMakerBottles(GameTestHelper h) {
        HiredAquaristGameTests.floor(h);
        HiredAquaristGameTests.home(h);
        ServerPlayer sp = HiredAquaristGameTests.player(h);
        try {
            HiredAquaristGameTests.tank(h, 20, 20, sp.getUUID());
            BlockPos b0 = new BlockPos(8, 1, 4);
            h.setBlock(b0, ModBlocks.FOOD_BENCH.get().defaultBlockState());
            BlockPos makerAt = b0.south();
            h.setBlock(makerAt, ModBlocks.FOOD_MAKER.get().defaultBlockState());
            FoodMakerBlockEntity maker = (FoodMakerBlockEntity) h.getLevel().getBlockEntity(h.absolutePos(makerAt));
            AquaristEntity npc = HiredAquaristGameTests.npc(h, sp);
            npc.setTaskLevel(AquaristTask.FOOD, 2);
            for (int round = 0; round < 2; round++) {
                maker.items().setStackInSlot(0, new ItemStack(Items.GLASS_BOTTLE, 4));
                for (int i = 1; i < FoodMakerBlockEntity.INPUTS; i++) maker.items().setStackInSlot(i, ItemStack.EMPTY);
                for (int i = 0; i < npc.bag().getSlots(); i++) npc.bag().setStackInSlot(i, ItemStack.EMPTY);
                npc.bag().setStackInSlot(0, new ItemStack(Items.COD, 4));
                npc.bag().setStackInSlot(1, new ItemStack(Items.WHEAT, 4));
                npc.bag().setStackInSlot(2, new ItemStack(Items.DRIED_KELP, 8));
                AquaristFood.work(h.getLevel(), npc, List.of(h.absolutePos(b0)));
                int glass = 0;
                for (int i = 0; i < npc.bag().getSlots(); i++) if (npc.bag().getStackInSlot(i).is(Items.GLASS_BOTTLE)) glass += npc.bag().getStackInSlot(i).getCount();
                boolean loaded = false;
                for (int i = 0; i < FoodMakerBlockEntity.INPUTS; i++) if (!maker.items().getStackInSlot(i).isEmpty() && !maker.items().getStackInSlot(i).is(Items.GLASS_BOTTLE)) loaded = true;
                check(glass == 4, "round " + round + ": the 4 bottles are in his bag: " + glass);
                check(loaded, "round " + round + ": the maker is loaded again");
            }
            h.succeed();
        } finally {
            HiredAquaristGameTests.cleanup(h, sp.getUUID());
        }
    }

    /** The container table itself: honey bottle, water bucket, salt in its bottle and bucket, cultures by what they become. */
    @GameTest(template = EMPTY, batch = "bettacraft_m842_containers", timeoutTicks = 100)
    public static void containerOfKnownItems(GameTestHelper h) {
        check(of(new ItemStack(Items.HONEY_BOTTLE))[0] == 1, "honey bottle = glass");
        check(of(new ItemStack(Items.WATER_BUCKET))[1] == 1, "water bucket = bucket");
        check(of(new ItemStack(ModItems.SALT_BUCKET.get()))[1] == 1 && of(new ItemStack(ModItems.SALT_BOTTLE.get()))[0] == 1, "salt in its container");
        check(of(new ItemStack(ModItems.FRUIT_FLY_CULTURE.get()))[0] == 1, "a fruit fly culture = its bottle");
        check(of(new ItemStack(ModItems.CRICKET_CULTURE.get()))[0] == 0, "a cricket culture has no bottle");
        h.succeed();
    }

    // ------------------------------------------------------------------ M85: the aquarist's new ways with containers

    /**
     * M85 (F19 e): a Minecraft crafting recipe with a container in it (a bottle, a bucket), crafted by the aquarist's food making for
     * an ingredient of ours: the container comes back, nothing is lost or made.
     */
    @GameTest(template = EMPTY, batch = "bettacraft_m85_containers", timeoutTicks = 200)
    public static void m85VanillaRecipeKeepsItsContainer(GameTestHelper h) {
        HiredAquaristGameTests.floor(h);
        HiredAquaristGameTests.home(h);
        ServerPlayer sp = HiredAquaristGameTests.player(h);
        try {
            var npc = HiredAquaristGameTests.npc(h, sp);
            for (int i = 0; i < npc.bag().getSlots(); i++) npc.bag().setStackInSlot(i, ItemStack.EMPTY);
            org.overengineer.bettacraft.aquarist.CookRecipes.Craft pick = null;
            List<ItemStack> inputs = new ArrayList<>();
            Map<Item, Integer> back = new LinkedHashMap<>();
            for (String ns : new String[]{"minecraft", null}) {
                for (var c : org.overengineer.bettacraft.aquarist.CookRecipes.crafts(h.getLevel(), s -> true)) {
                    if (pick != null || (ns != null && !ns.equals(c.id().getNamespace()))) continue;
                    List<ItemStack> in = new ArrayList<>();
                    Map<Item, Integer> rem = new LinkedHashMap<>();
                    for (Ingredient ing : c.ingredients()) {
                        var cands = org.overengineer.bettacraft.aquarist.CookRecipes.candidates(ing);
                        if (cands.isEmpty()) { in = null; break; }
                        ItemStack s = cands.getFirst().copyWithCount(1);
                        in.add(s);
                        ItemStack r = Platform.get().craftingRemainder(s);
                        if (!r.isEmpty()) rem.merge(r.getItem(), r.getCount(), Integer::sum);
                    }
                    if (in == null || rem.isEmpty() || rem.containsKey(c.result().getItem())) continue;
                    pick = c; inputs = in; back = rem;
                }
            }
            check(pick != null, "one of his recipes has a container in it");
            for (int i = 0; i < inputs.size(); i++) npc.bag().setStackInSlot(i, inputs.get(i));
            var plan = new org.overengineer.bettacraft.aquarist.AquaristCook.Plan();
            plan.crafts.add(pick);
            org.overengineer.bettacraft.aquarist.AquaristCook.craft(h.getLevel(), npc, plan);
            for (var e : back.entrySet()) {
                int n = HiredAquaristGameTests.count(npc.bag(), e.getKey()) + HiredAquaristGameTests.count(HiredAquaristGameTests.chest(h), e.getKey());
                check(n == e.getValue(), pick.id() + ": " + e.getValue() + " x " + BuiltInRegistries.ITEM.getKey(e.getKey()) + " back, found " + n);
            }
            check(HiredAquaristGameTests.count(npc.bag(), pick.result().getItem()) >= pick.result().getCount(), pick.id() + ": crafted");
            h.succeed();
        } finally {
            HiredAquaristGameTests.cleanup(h, sp.getUUID());
        }
    }

    /** M85 (point 6): an idle food maker emptied by the aquarist keeps its bottles (the test of M85GameTests, in this suite too). */
    @GameTest(template = EMPTY, batch = "bettacraft_m85_containers_maker", timeoutTicks = 200)
    public static void m85EmptiedFoodMakerKeepsItsBottles(GameTestHelper h) {
        M85GameTests.aquaristEmptiesAnIdleFoodMaker(h);
    }
}
