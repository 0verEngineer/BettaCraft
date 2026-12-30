package org.overengineer.bettacraft.aquarist;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Predicate;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.item.alchemy.Potions;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.level.block.entity.AbstractFurnaceBlockEntity;
import net.minecraft.world.level.block.entity.FurnaceBlockEntity;
import net.minecraft.world.level.block.entity.SmokerBlockEntity;
import org.overengineer.bettacraft.config.Feature;
import org.overengineer.bettacraft.config.Features;
import org.overengineer.bettacraft.food.CultureItem;
import org.overengineer.bettacraft.food.CultureJarsBlock;
import org.overengineer.bettacraft.food.CultureJarsBlockEntity;
import org.overengineer.bettacraft.food.FoodBenchBlock;
import org.overengineer.bettacraft.food.FoodDiet;
import org.overengineer.bettacraft.food.FoodMakerBlockEntity;
import org.overengineer.bettacraft.food.FoodMakerRecipe;
import org.overengineer.bettacraft.food.FoodSize;
import org.overengineer.bettacraft.platform.Platform;
import org.overengineer.bettacraft.platform.crafting.SizedIngredient;
import org.overengineer.bettacraft.platform.item.IItemHandler;
import org.overengineer.bettacraft.registry.ModItems;
import org.overengineer.bettacraft.registry.ModTags;
import org.overengineer.bettacraft.tank.TankBlockEntity;
import org.overengineer.bettacraft.tank.TankInhabitants;

/**
 * M84.1 (point 5, F5 b, F6, F9 to F11): the hired aquarist makes the food his tanks need himself, at level 3 of his task Food
 * ({@code features.aquaristNpc.foodMaking}). Each food round he plans from what his chests and his bag hold:
 * <ul>
 * <li><b>what</b>: every food the animals of his tanks eat (their diet, the food size; the young first get the fry food) that his
 * chests hold fewer of than his stock ({@link AquaristEntity#foodStock}, 16 by default, 4 to 64 in his menu), counting what already
 * ripens on the bench, cooks in his furnaces or runs in a food maker;</li>
 * <li><b>how</b>, down to the raw materials: Bettacraft's crafting recipes for cultures, salt water and hay infusions (crafted at the
 * food bench; M85 (F19 e): also the Minecraft recipes of their ingredients, never a recipe of another mod), the culture jars put on the bench, the food makers beside it, the furnace and smoker recipes
 * (empty furnaces and smokers within {@link #FURNACE_RADIUS} of his workplace, fuel from his chests), and bottles and buckets filled
 * at a water source near the bench (swamp or salt water by the biome, as a player gets it);</li>
 * <li><b>what is missing</b> (M84.1 point 12, {@link FoodMissing}): per food, what the closest way to make it lacks (two ways
 * when they tie: "X or Y"; an item of a tag by two examples): shown on the bench (right-click) and in his menu, said once a day.</li>
 * </ul>
 * A furnace of the player is safe (F11): he loads only a furnace whose input and output are empty (fuel already in it he may use),
 * takes out only the results of his own loads and never touches a load of somebody else.
 */
public final class AquaristCook {
    /** F10 (c): how far from his workplace he uses furnaces and smokers (and 4 blocks up and down). */
    public static final int FURNACE_RADIUS = 16, FURNACE_HEIGHT = 4;
    public static final int STOCK_MIN = 4, STOCK_MAX = 64, STOCK_DEFAULT = 16;
    static final int MAX_DEPTH = 5, MAX_CRAFTS = 16, MAX_LOAD = 16, MAX_FILLS = 8;

    private AquaristCook() {}

    /** Whether he makes food himself: his task Food at the highest level and its feature on. */
    public static boolean on(AquaristEntity npc) {
        return AquaristFood.on(npc) && npc.taskLevel(AquaristTask.FOOD) >= AquaristTask.MAX_LEVEL && Features.enabled(Feature.AQUARIST_FOOD_MAKING);
    }

    // ------------------------------------------------------------------ the plan

    /** Bottles or buckets to fill at the water. */
    public record Fill(ItemStack empty, int count, ItemStack result) {}

    /** A load for a furnace: the input (one kind), its result, the fuel to add (empty: none). */
    public record Load(BlockPos furnace, ItemStack input, int count, ItemStack result, ItemStack fuel, int fuelCount) {}

    /**
     * M84.1 (point 10, F13 a): what he does at a daphnia barrel or tubifex dish near his workplace: buckets of water to pour in, items
     * to put in one by one (starter, food, mud), empty bottles for the barrel.
     */
    public static final class Care {
        public int water, bottles;
        public final List<ItemStack> items = new ArrayList<>();

        boolean any() {
            return water > 0 || bottles > 0 || !items.isEmpty();
        }
    }

    /** What one food round does besides the harvest and the refills. */
    public static final class Plan {
        /** M84.1 (point 10): the daphnia barrels and tubifex dishes he looks after this round. */
        public final Map<BlockPos, Care> cultures = new LinkedHashMap<>();
        public final List<CookRecipes.Craft> crafts = new ArrayList<>();
        public final List<Fill> fills = new ArrayList<>();
        /** M84.2 (F20 e): the bottles he fills from water canisters (in his chests or set down near his workplace), by water. */
        public final Map<org.overengineer.bettacraft.containers.WaterFill.Kind, Integer> canisterFills = new java.util.EnumMap<>(org.overengineer.bettacraft.containers.WaterFill.Kind.class);
        @Nullable public BlockPos water;
        public final Map<BlockPos, Load> loads = new LinkedHashMap<>();
        public final Set<BlockPos> collect = new LinkedHashSet<>();
        public final Map<BlockPos, FoodMakerRecipe> makers = new LinkedHashMap<>();
        public int places;
        public final List<AquaristFood.Want> fetch = new ArrayList<>();
        public final List<String> missing = new ArrayList<>();

        public boolean any() {
            return !crafts.isEmpty() || !fills.isEmpty() || !canisterFills.isEmpty() || !loads.isEmpty() || !collect.isEmpty() || !makers.isEmpty() || places > 0 || !cultures.isEmpty();
        }

        /** The furnaces (and, M84.1, the daphnia barrels and tubifex dishes) the round visits. */
        public Set<BlockPos> furnaces() {
            Set<BlockPos> out = new LinkedHashSet<>(collect);
            out.addAll(loads.keySet());
            out.addAll(cultures.keySet());
            return out;
        }

        @Override
        public String toString() {
            return "Plan[crafts=" + crafts.stream().map(c -> c.id().getPath()).toList() + ", fills=" + fills.size() + ", canister=" + canisterFills + ", loads=" + loads.size()
                    + ", collect=" + collect.size() + ", makers=" + makers.size() + ", places=" + places + ", missing=" + missing + "]";
        }
    }

    /** What his chests and bag hold while he plans (nothing is moved): what he takes from a chest becomes a fetch. */
    static final class Inv {
        static final class Entry {
            ItemStack stack;
            /** One of what the entry held at first (the stack itself is empty once all is taken). */
            final ItemStack kind;
            final boolean chest;
            int taken;

            Entry(ItemStack stack, boolean chest) {
                this.stack = stack;
                this.kind = stack.copyWithCount(1);
                this.chest = chest;
            }

            Entry(ItemStack stack, ItemStack kind, boolean chest) {
                this.stack = stack;
                this.kind = kind;
                this.chest = chest;
            }
        }

        List<Entry> entries = new ArrayList<>();

        Inv copy() {
            Inv c = new Inv();
            for (Entry e : entries) {
                Entry n = new Entry(e.stack.copy(), e.kind, e.chest);
                n.taken = e.taken;
                c.entries.add(n);
            }
            return c;
        }

        int count(Predicate<ItemStack> p) {
            int n = 0;
            for (Entry e : entries) if (!e.stack.isEmpty() && p.test(e.stack)) n += e.stack.getCount();
            return n;
        }

        /** Takes one item (from the bag first): its copy, or EMPTY. */
        ItemStack takeOne(Predicate<ItemStack> p) {
            for (int pass = 0; pass < 2; pass++) {
                for (Entry e : entries) {
                    if (e.chest != (pass == 1) || e.stack.isEmpty() || !p.test(e.stack)) continue;
                    ItemStack one = e.stack.copyWithCount(1);
                    e.stack.shrink(1);
                    if (e.chest) e.taken++;
                    return one;
                }
            }
            return ItemStack.EMPTY;
        }

        boolean take(Predicate<ItemStack> p, int n) {
            if (count(p) < n) return false;
            for (int i = 0; i < n; i++) takeOne(p);
            return true;
        }

        void add(ItemStack s) {
            if (!s.isEmpty()) entries.add(new Entry(s.copy(), false));
        }

        List<AquaristFood.Want> fetch() {
            List<ItemStack> kinds = new ArrayList<>();
            List<Integer> counts = new ArrayList<>();
            for (Entry e : entries) {
                if (!e.chest || e.taken <= 0) continue;
                int at = -1;
                for (int i = 0; i < kinds.size(); i++) if (ItemStack.isSameItemSameComponents(kinds.get(i), e.kind)) at = i;
                if (at < 0) {
                    kinds.add(e.kind.copy());
                    counts.add(e.taken);
                } else counts.set(at, counts.get(at) + e.taken);
            }
            List<AquaristFood.Want> out = new ArrayList<>();
            for (int i = 0; i < kinds.size(); i++) {
                ItemStack k = kinds.get(i);
                out.add(new AquaristFood.Want("cook", s -> ItemStack.isSameItemSameComponents(s, k), counts.get(i)));
            }
            return out;
        }
    }

    /** A furnace or smoker near the workplace and what he may do with it. */
    record Oven(BlockPos pos, boolean smoker, boolean free, boolean own, boolean ready) {}

    /** The state of one planning (rolled back when a branch fails). */
    private static final class Ctx {
        final ServerLevel level;
        final AquaristEntity npc;
        Inv inv;
        final Plan plan = new Plan();
        final List<CookRecipes.Craft> crafts;
        final List<CookRecipes.Cook> cooks;
        final List<RecipeHolder<FoodMakerRecipe>> makerRecipes;
        final List<Oven> ovens;
        final List<FoodMakerBlockEntity> idleMakers;
        @Nullable final BlockPos water;
        int placesLeft;
        final Set<String> misses = new LinkedHashSet<>();
        /** M84.1 point 12: the food being planned and the cultures that yield it (a starter of it is no ingredient to name). */
        Set<String> self = Set.of();
        /** M84.1 point 12: bench blocks with culture jars on them (they ripen: no room now is no lack). */
        int jarsOnBench;
        /** M84.2 (F20 e): the bottles the water canisters he may use still give, by water (what the plan took is gone). */
        Map<org.overengineer.bettacraft.containers.WaterFill.Kind, Integer> canisters = new java.util.EnumMap<>(org.overengineer.bettacraft.containers.WaterFill.Kind.class);
        /** What a furnace makes that a recipe lacked now (dried kelp, sea salt): started after the food, ready in a later round. */
        final Map<Item, CookRecipes.Cook> later = new LinkedHashMap<>();

        Ctx(ServerLevel level, AquaristEntity npc, Inv inv, List<Oven> ovens, List<FoodMakerBlockEntity> idleMakers, @Nullable BlockPos water, int places) {
            this.level = level;
            this.npc = npc;
            this.inv = inv;
            this.crafts = CookRecipes.crafts(level, AquaristCook::madeAtBench);
            this.cooks = CookRecipes.cooks(level);
            this.makerRecipes = FoodMakerBlockEntity.recipes(level.getRecipeManager());
            this.ovens = ovens;
            this.idleMakers = idleMakers;
            this.water = water;
            this.placesLeft = places;
        }

        record Mark(Inv inv, int crafts, int fills, int places, int placesLeft, Map<org.overengineer.bettacraft.containers.WaterFill.Kind, Integer> canisters,
                    Map<org.overengineer.bettacraft.containers.WaterFill.Kind, Integer> canisterFills) {}

        Mark mark() {
            return new Mark(inv.copy(), plan.crafts.size(), plan.fills.size(), plan.places, placesLeft, new java.util.EnumMap<>(canisters),
                    plan.canisterFills.isEmpty() ? Map.of() : new java.util.EnumMap<>(plan.canisterFills));
        }

        void reset(Mark m) {
            inv = m.inv();
            canisters = m.canisters().isEmpty() ? new java.util.EnumMap<>(org.overengineer.bettacraft.containers.WaterFill.Kind.class) : new java.util.EnumMap<>(m.canisters());
            plan.canisterFills.clear();
            plan.canisterFills.putAll(m.canisterFills());
            while (plan.crafts.size() > m.crafts()) plan.crafts.removeLast();
            while (plan.fills.size() > m.fills()) plan.fills.removeLast();
            plan.places = m.places();
            placesLeft = m.placesLeft();
        }
    }

    /** The crafting recipes he uses at the bench: those of Bettacraft for a culture, a salt water bottle or food. */
    static boolean madeAtBench(ItemStack result) {
        // M84.2: also sea salt (of a bottle or bucket of salt, F14), yeast and the other food of the daphnia barrels and tubifex dishes (F9)
        return result.getItem() instanceof CultureItem || result.is(ModItems.SALT_WATER_BOTTLE.get()) || AquaristWork.isTankFood(result)
                || result.is(ModItems.SEA_SALT.get()) || result.is(ModTags.DAPHNIA_FOOD) || result.is(ModTags.TUBIFEX_FOOD);
    }

    /**
     * Plans the food making of a round at the bench: {@code supplies} are items the refills of the tubs need that his chests lack
     * (salt water bottles, water buckets), made first.
     */
    public static Plan plan(ServerLevel level, AquaristEntity npc, List<BlockPos> bench, List<ItemStack> supplies) {
        Inv inv = new Inv();
        for (int i = 0; i < npc.bag().getSlots(); i++) if (!npc.bag().getStackInSlot(i).isEmpty()) inv.entries.add(new Inv.Entry(npc.bag().getStackInSlot(i).copy(), false));
        for (IItemHandler h : AquaristWork.ingredientChests(level, npc)) // M84.2 (F8 g): his plant chest too
            for (int i = 0; i < h.getSlots(); i++) if (!h.getStackInSlot(i).isEmpty()) inv.entries.add(new Inv.Entry(h.getStackInSlot(i).copy(), true));
        List<Oven> ovens = ovens(level, npc);
        List<FoodMakerBlockEntity> makers = new ArrayList<>();
        int places = 0;
        List<String> full = new ArrayList<>();
        java.util.Set<BlockPos> local = new java.util.HashSet<>(FoodBenchBlock.area(level, FoodBenchBlock.group(level, bench.getFirst())));
        for (BlockPos p : AquaristFood.area(level, npc, bench)) { // M84.2: every food maker within range of his workplace
            if (!(level.getBlockEntity(p) instanceof FoodMakerBlockEntity m) || m.current(level) != null) continue;
            if (makerEmpty(m)) makers.add(m);
            else if (AquaristFood.leftoversFit(level, npc, m)) {
                // M85 (6): he empties it first; the leftovers of a maker at the bench (taken out before he crafts) he may use at once
                makers.add(m);
                if (local.contains(p)) for (int i = 0; i < FoodMakerBlockEntity.INPUTS; i++) {
                    ItemStack s = m.items().getStackInSlot(i);
                    if (!s.isEmpty()) inv.entries.add(new Inv.Entry(s.copy(), false));
                }
            } else FoodMissing.add(full, FoodMissing.entry("item:" + CookRecipes.id(m.getBlockState().getBlock().asItem()), List.of(Set.of("key:chest_room"))));
        }
        if (Features.enabled(Feature.CULTURE_JARS)) for (BlockPos b : bench) if (AquaristFood.freePlace(level, b) && CultureJarsBlock.supports(level, b)) places += CultureJarsBlock.MAX_JARS;
        Ctx ctx = new Ctx(level, npc, inv, ovens, makers, water(level, npc, bench), places);
        ctx.canisters.putAll(canisterBottles(level, npc)); // M84.2 (F20 e)
        for (String f : full) FoodMissing.add(ctx.plan.missing, f);
        for (BlockPos b : bench) if (level.getBlockEntity(b.above()) instanceof CultureJarsBlockEntity j && !j.jars().isEmpty()) ctx.jarsOnBench++;
        ctx.plan.water = ctx.water;
        for (Oven o : ovens) if (o.own() && o.ready()) ctx.plan.collect.add(o.pos());
        // the supplies of the tubs (salt water bottles for a hatchery, water buckets for a larva tub)
        // M84.1 point 12: what they lack is said like a food's
        for (ItemStack s : supplies) {
            FoodMissing.Best best = new FoodMissing.Best(ctx.self);
            for (int i = 0; i < s.getCount(); i++) {
                Ctx.Mark m = ctx.mark();
                if (!attempt(ctx, best, () -> makeNow(ctx, s.copyWithCount(1), 1))) {
                    ctx.reset(m);
                    if (i == 0 && best.any() && !best.solved()) FoodMissing.add(ctx.plan.missing, FoodMissing.entry("item:" + CookRecipes.id(s.getItem()), best.ways()));
                    break;
                }
            }
        }
        // the foods his tanks need, the most needed first
        int stock = npc.foodStock();
        List<ItemStack> foods = targets(level, npc, ctx);
        for (ItemStack food : foods) {
            int have = inv.count(s -> ItemStack.isSameItem(s, food)) + inPipeline(level, npc, bench, food);
            int need = stock - have;
            if (need <= 0) continue;
            ctx.misses.clear();
            ctx.later.clear();
            ctx.self = selfKeys(food);
            FoodMissing.Best best = new FoodMissing.Best(ctx.self);
            int made = produce(ctx, food, need, best);
            // the ingredients a furnace makes are started now (they are under way, not missing)
            for (var e : ctx.later.entrySet()) {
                boolean loading = false;
                for (Load l : ctx.plan.loads.values()) if (l.result().is(e.getKey())) loading = true;
                for (var f : npc.furnaceLoads().values()) if (f.is(e.getKey())) loading = true;
                if (loading || smelt(ctx, e.getValue(), MAX_LOAD / 2) > 0) {
                    best.remove("item:" + CookRecipes.id(e.getKey()));
                    made++;
                }
            }
            if (made <= 0 && best.any() && !best.solved()) FoodMissing.add(ctx.plan.missing, FoodMissing.entry("item:" + CookRecipes.id(food.getItem()), best.report()));
            ctx.self = Set.of();
        }
        // M84.1 (point 10): the daphnia barrels and tubifex dishes near his workplace kept running
        for (org.overengineer.bettacraft.food.LiveCultureBlockEntity lc : liveCultures(level, npc)) {
            ctx.misses.clear();
            ctx.later.clear();
            Care care = care(ctx, lc);
            // M84.2 (F11 a): a daphnia barrel without food: green water cultures on the bench (yeast he crafts in care() of mushroom and sugar)
            if (!lc.tubifex() && lc.model().food < 0.5 && care.items.stream().noneMatch(lc::isFood)) {
                ItemStack green = new ItemStack(ModItems.GREEN_WATER_BOTTLE.get());
                if (inPipeline(level, npc, bench, green) <= 0 && produce(ctx, green, 1, new FoodMissing.Best(ctx.self)) > 0) ctx.misses.add(FoodMissing.LATER);
            }
            if (care.any() || lc.ready() > 0) ctx.plan.cultures.put(lc.getBlockPos().immutable(), care);
            ctx.misses.remove("key:later");
            if (!ctx.misses.isEmpty()) FoodMissing.add(ctx.plan.missing, FoodMissing.entry("item:" + CookRecipes.id(lc.getBlockState().getBlock().asItem()), List.of(ctx.misses)));
        }
        // a food his tanks need is no missing ingredient of another food: its own entry says what it lacks
        for (ItemStack food : foods) FoodMissing.remove(ctx.plan.missing, "item:" + CookRecipes.id(food.getItem()));
        ctx.plan.fetch.addAll(ctx.inv.fetch());
        if (org.overengineer.bettacraft.debug.LogArea.AQUARIST.debug) org.overengineer.bettacraft.debug.LogArea.AQUARIST.debug("aquarist {} food plan {}", npc.getUUID(), ctx.plan);
        return ctx.plan;
    }

    /** M84.1 point 12: the keys of a food and of the cultures that yield it ("Rotifer Culture" for rotifers). */
    static Set<String> selfKeys(ItemStack food) {
        Set<String> out = new LinkedHashSet<>();
        out.add("item:" + CookRecipes.id(food.getItem()));
        for (Item ci : cultureItems()) if (((CultureItem) ci).result() == food.getItem()) out.add("item:" + CookRecipes.id(ci));
        return out;
    }

    /** M84.2: empty bottles left in the inputs (frozen food) do not count: he takes them out before he loads the maker. */
    private static boolean makerEmpty(FoodMakerBlockEntity m) {
        return AquaristFood.inputsEmpty(m) && m.items().getStackInSlot(FoodMakerBlockEntity.OUTPUT).isEmpty();
    }

    /** The foods his tanks need, in order: fry food first when there are young, then every food some animal of his tanks eats. */
    static List<ItemStack> targets(ServerLevel level, AquaristEntity npc, Ctx ctx) {
        List<ItemStack> candidates = new ArrayList<>();
        java.util.function.Consumer<ItemStack> add = s -> {
            if (s.isEmpty() || !AquaristWork.isTankFood(s)) return;
            for (ItemStack c : candidates) if (ItemStack.isSameItem(c, s)) return;
            candidates.add(s.copyWithCount(1));
        };
        for (RecipeHolder<FoodMakerRecipe> h : ctx.makerRecipes) add.accept(h.value().result());
        for (Item i : cultureItems()) add.accept(new ItemStack(((CultureItem) i).result()));
        for (CookRecipes.Cook c : ctx.cooks) add.accept(c.result());
        for (CookRecipes.Craft c : ctx.crafts) add.accept(c.result());
        List<Entity> animals = new ArrayList<>();
        boolean young = false;
        for (TankBlockEntity c : AquaristWork.tanks(level, npc)) {
            if (!npc.mayDo(c.getTank().id(), AquaristTask.FEED)) continue;
            for (Entity e : TankInhabitants.liveInhabitants(level, c.getTank())) {
                animals.add(e);
                if (e instanceof net.minecraft.world.entity.LivingEntity l && l.isBaby()) young = true;
            }
        }
        List<ItemStack> fry = new ArrayList<>(), rest = new ArrayList<>();
        for (ItemStack f : candidates) {
            boolean eaten = false;
            for (Entity e : animals) if (eats(e, f)) eaten = true;
            if (!eaten) continue;
            if (young && f.is(ModTags.FRY_FOOD)) fry.add(f);
            else rest.add(f);
        }
        fry.addAll(rest);
        return fry;
    }

    static List<Item> cultureItems() {
        List<Item> out = new ArrayList<>();
        for (Item i : net.minecraft.core.registries.BuiltInRegistries.ITEM) if (i instanceof CultureItem && net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(i).getNamespace().equals(org.overengineer.bettacraft.BettaCraft.MOD_ID)) out.add(i);
        return out;
    }

    /** Whether the animal eats the food: its kind of food, its size, not a food its diet takes badly. */
    static boolean eats(Entity e, ItemStack f) {
        if (!FoodSize.fits(e, f)) return false;
        if (e instanceof org.overengineer.bettacraft.terrarium.TerrariumAnimal) return org.overengineer.bettacraft.terrarium.TerrariumFood.isFood(f);
        if (!f.is(ModTags.BETTA_FOOD)) return false;
        FoodDiet.Diet d = e instanceof org.overengineer.bettacraft.entity.tankmate.TankmateEntity m ? FoodDiet.of(m.species())
                : e instanceof org.overengineer.bettacraft.entity.betta.BettaEntity ? FoodDiet.Diet.BETTA : null;
        return d == null || FoodDiet.fit(d, f) != FoodDiet.Fit.POOR;
    }

    /** What of a food is already on its way: culture jars on the bench, his own furnace loads, food makers at work. */
    static int inPipeline(ServerLevel level, AquaristEntity npc, List<BlockPos> bench, ItemStack food) {
        int n = 0;
        for (BlockPos p : AquaristFood.area(level, npc, bench)) {
            var be = level.getBlockEntity(p);
            if (be instanceof CultureJarsBlockEntity jars) {
                for (var j : jars.jars()) if (j.item().result() == food.getItem()) n++;
            } else if (be instanceof FoodMakerBlockEntity m) {
                FoodMakerRecipe r = m.current(level);
                if (r != null && ItemStack.isSameItem(r.result(), food)) n += r.result().getCount();
            }
        }
        for (var e : npc.furnaceLoads().entrySet()) if (ItemStack.isSameItem(e.getValue(), food)) n += Math.max(1, e.getValue().getCount());
        return n;
    }

    /** Makes up to {@code n} of a food (now or started: jars, furnaces, food makers); returns how many are under way. */
    private static int produce(Ctx ctx, ItemStack food, int n, FoodMissing.Best best) {
        int made = 0;
        // crafted at once at the bench
        while (made < n && ctx.plan.crafts.size() < MAX_CRAFTS && craftable(ctx, food)) {
            Ctx.Mark m = ctx.mark();
            if (!attempt(ctx, best, () -> makeNow(ctx, food, 1))) {
                ctx.reset(m);
                break;
            }
            made++; // made for the stock: it goes with his bag into the chest
        }
        // a food maker beside the bench
        for (RecipeHolder<FoodMakerRecipe> h : ctx.makerRecipes) {
            if (made >= n) break;
            if (!ItemStack.isSameItem(h.value().result(), food)) continue;
            for (FoodMakerBlockEntity maker : ctx.idleMakers) {
                if (ctx.plan.makers.containsKey(maker.getBlockPos())) continue;
                Ctx.Mark m = ctx.mark();
                FoodMakerRecipe recipe = h.value();
                boolean ok = attempt(ctx, best, () -> {
                    boolean all = true; // every ingredient is tried, so the misses are complete (the closest way is chosen by them)
                    for (SizedIngredient si : recipe.ingredients())
                        for (int i = 0; i < si.count(); i++) if (!obtain(ctx, si.ingredient(), CookRecipes.candidates(si.ingredient()), 1)) {
                            all = false;
                            break;
                        }
                    return all;
                });
                if (!ok) {
                    ctx.reset(m);
                    break;
                }
                ctx.plan.makers.put(maker.getBlockPos(), h.value());
                made += h.value().result().getCount();
                break;
            }
        }
        // culture jars on the bench (at most one block of jars per food and round, so several foods get places)
        int jars = 0;
        for (Item ci : Features.enabled(Feature.CULTURE_JARS) ? cultureItems() : List.<Item>of()) {
            if (made >= n) break;
            CultureItem c = (CultureItem) ci;
            if (c.result() != food.getItem()) continue;
            while (made < n && jars < CultureJarsBlock.MAX_JARS) {
                Ctx.Mark m = ctx.mark();
                ItemStack want = new ItemStack(c);
                if (ctx.placesLeft <= 0) {
                    // no room for a jar: said with what the culture itself lacks, so it is not shown as the cheaper way; when jars
                    // ripen on the bench (or were just put there) room comes by itself: then only what the culture lacks, else later
                    boolean busy = ctx.jarsOnBench > 0 || ctx.plan.places > 0;
                    attempt(ctx, best, () -> {
                        boolean ok = obtain(ctx, Ingredient.of(c), List.of(want), 0);
                        if (!busy) ctx.misses.add("key:place");
                        else if (ok) ctx.misses.add(FoodMissing.LATER);
                        return false;
                    });
                    ctx.reset(m);
                    break;
                }
                if (!attempt(ctx, best, () -> obtain(ctx, Ingredient.of(c), List.of(want), 0))) {
                    ctx.reset(m);
                    break;
                }
                ctx.plan.places++;
                ctx.placesLeft--;
                jars++;
                made++;
            }
        }
        // a furnace or a smoker
        for (CookRecipes.Cook cook : ctx.cooks) {
            if (made >= n) break;
            if (!ItemStack.isSameItem(cook.result(), food)) continue;
            int left = n - made;
            int[] k = {0};
            attempt(ctx, best, () -> (k[0] = smelt(ctx, cook, left)) > 0);
            made += k[0] * cook.result().getCount();
        }
        return made;
    }

    /** M84.1 (point 10): what a daphnia barrel or tubifex dish needs now, taken from what he has or can make; what it lacks is a miss. */
    private static Care care(Ctx ctx, org.overengineer.bettacraft.food.LiveCultureBlockEntity lc) {
        Care care = new Care();
        if (lc.water() < lc.capacity() / 2) {
            int buckets = Math.max(1, (lc.capacity() - lc.water()) / 1000);
            ItemStack bucket = new ItemStack(Items.WATER_BUCKET);
            for (int i = 0; i < buckets; i++) {
                Ctx.Mark m = ctx.mark();
                if (!obtain(ctx, s -> s.is(Items.WATER_BUCKET), List.of(bucket), 1)) {
                    ctx.reset(m);
                    break;
                }
                care.water++;
            }
        }
        if (lc.tubifex() && !lc.mud()) careItem(ctx, care, s -> s.is(Items.MUD), List.of(new ItemStack(Items.MUD)));
        if (!lc.model().alive()) careItem(ctx, care, lc::isStarter, lc.tubifex() ? List.of(new ItemStack(ModItems.TUBIFEX.get())) : tagItems(ModTags.DAPHNIA_STARTERS));
        if (lc.model().food < 0.5) careItem(ctx, care, lc::isFood, tagItems(lc.tubifex() ? ModTags.TUBIFEX_FOOD : ModTags.DAPHNIA_FOOD));
        if (lc.bottled() && lc.bottles() < 4) {
            int n = 8 - lc.bottles();
            for (int i = 0; i < n && !ctx.inv.takeOne(s -> s.is(Items.GLASS_BOTTLE)).isEmpty(); i++) care.bottles++;
            if (care.bottles == 0) ctx.misses.add("key:bottles");
        }
        if (!lc.tubifex() && !lc.lit(ctx.level)) ctx.misses.add("key:light");
        return care;
    }

    private static void careItem(Ctx ctx, Care care, Predicate<ItemStack> test, List<ItemStack> candidates) {
        ItemStack before = firstMatch(ctx.inv, test);
        Ctx.Mark m = ctx.mark();
        if (!obtain(ctx, test, candidates, 1)) {
            ctx.reset(m);
            return;
        }
        care.items.add(before.isEmpty() ? candidates.isEmpty() ? ItemStack.EMPTY : candidates.getFirst() : before);
    }

    /** The items of a tag (each one). */
    static List<ItemStack> tagItems(net.minecraft.tags.TagKey<Item> tag) {
        List<ItemStack> out = new ArrayList<>();
        for (net.minecraft.core.Holder<Item> h : net.minecraft.core.registries.BuiltInRegistries.ITEM.getTagOrEmpty(tag)) out.add(new ItemStack(h.value()));
        return out;
    }

    /** M84.1 (point 10): the daphnia barrels and tubifex dishes within {@link #FURNACE_RADIUS} of his workplace. */
    static List<org.overengineer.bettacraft.food.LiveCultureBlockEntity> liveCultures(ServerLevel level, AquaristEntity npc) {
        List<org.overengineer.bettacraft.food.LiveCultureBlockEntity> out = new ArrayList<>();
        BlockPos wp = npc.workplace();
        if (wp == null || !Features.enabled(Feature.LIVE_FOOD_CULTURES)) return out;
        int r = AquaristWork.range(), hgt = AquaristWork.range(); // M84.2 (point 8)
        for (int cx = (wp.getX() - r) >> 4; cx <= (wp.getX() + r) >> 4; cx++) {
            for (int cz = (wp.getZ() - r) >> 4; cz <= (wp.getZ() + r) >> 4; cz++) {
                if (!level.hasChunk(cx, cz)) continue;
                for (var be : level.getChunk(cx, cz).getBlockEntities().values()) {
                    if (!(be instanceof org.overengineer.bettacraft.food.LiveCultureBlockEntity lc)) continue;
                    BlockPos p = be.getBlockPos();
                    if (Math.abs(p.getX() - wp.getX()) <= r && Math.abs(p.getZ() - wp.getZ()) <= r && Math.abs(p.getY() - wp.getY()) <= hgt) out.add(lc);
                }
            }
        }
        out.sort(java.util.Comparator.comparingDouble(c -> c.getBlockPos().distSqr(wp)));
        return out;
    }

    /** M84.1 (point 10): at a daphnia barrel or tubifex dish: harvest, water, the items, bottles. */
    static int careCulture(ServerLevel level, AquaristEntity npc, @Nullable Care care, org.overengineer.bettacraft.food.LiveCultureBlockEntity lc) {
        int n = 0;
        ItemStack got = lc.automation().extractItem(org.overengineer.bettacraft.food.LiveCultureBlockEntity.OUTPUT, 64, false);
        if (!got.isEmpty()) {
            npc.putInBag(level, got);
            n++;
        }
        if (care != null) {
            for (int i = 0; i < care.water; i++) {
                if (lc.addWater(1000, null, true) <= 0 || !AquaristFood.takeFromBag(npc, s -> s.is(Items.WATER_BUCKET), 1)) break;
                lc.addWater(1000, null, false);
                npc.putInBag(level, new ItemStack(Items.BUCKET));
                n++;
            }
            for (ItemStack want : care.items) {
                var bag = npc.bag();
                for (int i = 0; i < bag.getSlots(); i++) {
                    ItemStack s = bag.getStackInSlot(i);
                    if (s.isEmpty() || !ItemStack.isSameItem(s, want) || !lc.insertOne(s, true)) continue;
                    lc.insertOne(s, false);
                    bag.extractItem(i, 1, false);
                    n++;
                    break;
                }
            }
            if (care.bottles > 0) {
                int k = lc.addBottles(care.bottles, true);
                if (k > 0 && AquaristFood.takeFromBag(npc, s -> s.is(Items.GLASS_BOTTLE), k)) {
                    lc.addBottles(k, false);
                    n++;
                }
            }
        }
        if (n > 0) {
            level.playSound(null, lc.getBlockPos(), SoundEvents.BUCKET_EMPTY, SoundSource.NEUTRAL, 0.4F, 1.1F);
            npc.swingWork(level, lc.getBlockPos());
        }
        return n;
    }

    /** Whether one of his crafting recipes makes the item. */
    private static boolean craftable(Ctx ctx, ItemStack want) {
        for (CookRecipes.Craft c : ctx.crafts) if (ItemStack.isSameItem(c.result(), want)) return true;
        return false;
    }

    /** Loads a free furnace (or smoker) with up to {@code n} inputs and the fuel they need; returns how many. */
    private static int smelt(Ctx ctx, CookRecipes.Cook cook, int n) {
        Oven oven = null;
        for (Oven o : ctx.ovens) if (o.free() && o.smoker() == cook.smoker() && !ctx.plan.loads.containsKey(o.pos())) {
            oven = o;
            break;
        }
        if (oven == null) {
            // M84.1 point 12: what else this way lacks (the input) is said with it, so it is not shown as the cheaper way
            Ctx.Mark none = ctx.mark();
            obtain(ctx, cook.input(), CookRecipes.candidates(cook.input()), 1);
            ctx.reset(none);
            ctx.misses.add("key:furnace");
            return 0;
        }
        Ctx.Mark m = ctx.mark();
        int count = 0;
        ItemStack input = ItemStack.EMPTY;
        List<ItemStack> cands = CookRecipes.candidates(cook.input());
        while (count < Math.min(n, MAX_LOAD)) {
            Ctx.Mark one = ctx.mark();
            ItemStack before = firstMatch(ctx.inv, cook.input());
            if (!obtain(ctx, input.isEmpty() ? cook.input() : Ingredient.of(input.getItem()), input.isEmpty() ? cands : List.of(input.copyWithCount(1)), 1)) {
                ctx.reset(one);
                break;
            }
            if (input.isEmpty()) input = before.isEmpty() ? cands.isEmpty() ? ItemStack.EMPTY : cands.getFirst() : before;
            count++;
            if (input.getMaxStackSize() <= count) break; // a bucket of sea water: one at a time
        }
        if (count == 0) {
            ctx.reset(m);
            return 0;
        }
        // fuel: what is in the furnace already, else coal or charcoal from his chests, else other fuel
        var be = ctx.level.getBlockEntity(oven.pos());
        ItemStack inFurnace = be instanceof AbstractFurnaceBlockEntity f ? f.getItem(1) : ItemStack.EMPTY;
        int burn = inFurnace.getCount() * Platform.get().burnTime(inFurnace);
        int needTicks = count * cook.ticks() - burn;
        ItemStack fuel = ItemStack.EMPTY;
        int fuelCount = 0;
        if (needTicks > 0) {
            Predicate<ItemStack> fuelOk = inFurnace.isEmpty() ? AquaristCook::goodFuel : s -> ItemStack.isSameItemSameComponents(s, inFurnace);
            ItemStack pick = firstMatch(ctx.inv, s -> fuelOk.test(s) && (s.is(Items.COAL) || s.is(Items.CHARCOAL)));
            if (pick.isEmpty()) pick = firstMatch(ctx.inv, fuelOk);
            if (pick.isEmpty()) {
                ctx.misses.add("key:fuel");
                ctx.reset(m);
                return 0;
            }
            int per = Math.max(1, Platform.get().burnTime(pick));
            fuelCount = Math.min(pick.getMaxStackSize() - inFurnace.getCount(), (needTicks + per - 1) / per);
            ItemStack p0 = pick.copyWithCount(1);
            int have = ctx.inv.count(s -> ItemStack.isSameItemSameComponents(s, p0));
            fuelCount = Math.min(fuelCount, have);
            if (fuelCount <= 0) {
                ctx.misses.add("key:fuel");
                ctx.reset(m);
                return 0;
            }
            ctx.inv.take(s -> ItemStack.isSameItemSameComponents(s, p0), fuelCount);
            fuel = p0;
        }
        ItemStack result = cook.result().copyWithCount(cook.result().getCount() * count);
        ctx.plan.loads.put(oven.pos(), new Load(oven.pos(), input.copyWithCount(1), count, result, fuel, fuelCount));
        return count;
    }

    private static ItemStack firstMatch(Inv inv, Predicate<ItemStack> p) {
        for (int pass = 0; pass < 2; pass++) for (Inv.Entry e : inv.entries) if (e.chest == (pass == 1) && !e.stack.isEmpty() && p.test(e.stack)) return e.stack.copyWithCount(1);
        return ItemStack.EMPTY;
    }

    /** Fuel he burns from his chests: anything that burns, but no bucket (lava) and nothing of Bettacraft. */
    static boolean goodFuel(ItemStack s) {
        if (s.isEmpty() || Platform.get().burnTime(s) <= 0 || s.getItem() instanceof net.minecraft.world.item.BucketItem) return false;
        return !net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(s.getItem()).getNamespace().equals(org.overengineer.bettacraft.BettaCraft.MOD_ID);
    }

    /**
     * Takes one item of the ingredient from what he has, or makes it now (crafting, filling); false: says what is missing, M84.1
     * point 12: what the closest way to make it lacks (each candidate is a way), else the ingredient itself.
     */
    private static boolean obtain(Ctx ctx, Predicate<ItemStack> test, List<ItemStack> candidates, int depth) {
        if (!ctx.inv.takeOne(test).isEmpty()) return true;
        FoodMissing.Best best = new FoodMissing.Best(ctx.self);
        if (depth < MAX_DEPTH) {
            for (ItemStack c : candidates) {
                Ctx.Mark m = ctx.mark();
                if (attempt(ctx, best, () -> makeNow(ctx, c, depth + 1) && !ctx.inv.takeOne(test).isEmpty())) return true;
                ctx.reset(m);
            }
        }
        if (best.any() || best.later()) ctx.misses.addAll(best.asNeeds());
        else ctx.misses.add(describe(candidates));
        for (ItemStack c : candidates) for (CookRecipes.Cook cook : ctx.cooks) if (ItemStack.isSameItem(cook.result(), c)) ctx.later.putIfAbsent(c.getItem(), cook);
        return false;
    }

    /**
     * M84.1 point 12: tries one way with misses of its own; a failed way offers them to {@code best}, the misses of the ways around
     * stay as they were.
     */
    private static boolean attempt(Ctx ctx, FoodMissing.Best best, java.util.function.BooleanSupplier way) {
        Set<String> outer = new LinkedHashSet<>(ctx.misses);
        ctx.misses.clear();
        boolean ok = way.getAsBoolean();
        if (!ok) best.offer(ctx.misses);
        ctx.misses.clear();
        ctx.misses.addAll(outer);
        return ok;
    }

    /** Makes one of {@code want} now (into the plan and his virtual bag): filled at the water or crafted at the bench. */
    private static boolean makeNow(Ctx ctx, ItemStack want, int depth) {
        FoodMissing.Best best = new FoodMissing.Best(ctx.self);
        Fillable fill = fillable(want);
        if (fill != null) {
            Ctx.Mark m = ctx.mark();
            if (attempt(ctx, best, () -> fill(ctx, want, fill))) return true;
            ctx.reset(m); // that water does not give it here: perhaps a recipe does (salt water of a water bottle and salt)
        }
        boolean recipe = false;
        for (CookRecipes.Craft c : ctx.crafts) {
            if (!ItemStack.isSameItem(c.result(), want)) continue;
            if (ctx.plan.crafts.size() >= MAX_CRAFTS) {
                best.offer(List.of("key:later")); // enough crafting for one round: the rest next time
                break;
            }
            recipe = true;
            Ctx.Mark m = ctx.mark();
            if (attempt(ctx, best, () -> craftNow(ctx, c, depth))) return true;
            ctx.reset(m);
        }
        ctx.misses.addAll(best.asNeeds());
        return false;
    }

    /** Crafts {@code c} once now when he has or can make its ingredients. */
    private static boolean craftNow(Ctx ctx, CookRecipes.Craft c, int depth) {
        List<ItemStack> used = new ArrayList<>();
        boolean all = true; // M84.1 point 12: every ingredient is tried, so the misses of this way are complete
        for (Ingredient ing : c.ingredients()) {
            ItemStack before = firstMatch(ctx.inv, ing);
            if (!obtain(ctx, ing, CookRecipes.candidates(ing), depth)) {
                all = false;
                continue;
            }
            used.add(before.isEmpty() ? CookRecipes.candidates(ing).stream().findFirst().orElse(ItemStack.EMPTY) : before);
        }
        if (!all) return false;
        ctx.plan.crafts.add(c);
        ctx.inv.add(c.result());
        for (ItemStack u : used) ctx.inv.add(Platform.get().craftingRemainder(u));
        return true;
    }

    /** The containers he fills at water: a bottle (water, swamp water, salt water) or a bucket (water, sea water). */
    enum Fillable { WATER_BOTTLE, SWAMP_BOTTLE, SALT_BOTTLE, WATER_BUCKET, SEA_BUCKET }

    @Nullable
    static Fillable fillable(ItemStack s) {
        if (s.is(Items.POTION)) {
            PotionContents pc = s.get(net.minecraft.core.component.DataComponents.POTION_CONTENTS);
            return pc != null && pc.is(Potions.WATER) ? Fillable.WATER_BOTTLE : null;
        }
        if (s.is(ModItems.SWAMP_WATER_BOTTLE.get())) return Fillable.SWAMP_BOTTLE;
        if (s.is(ModItems.SALT_WATER_BOTTLE.get())) return Fillable.SALT_BOTTLE;
        if (s.is(Items.WATER_BUCKET)) return Fillable.WATER_BUCKET;
        if (s.is(ModItems.SEA_WATER_BUCKET.get())) return Fillable.SEA_BUCKET;
        return null;
    }

    private static boolean fill(Ctx ctx, ItemStack want, Fillable kind) {
        // M84.2 (F20 e): a bottle comes from a water canister of his first (no walk to the water)
        var water = switch (kind) {
            case WATER_BOTTLE -> org.overengineer.bettacraft.containers.WaterFill.Kind.PLAIN;
            case SWAMP_BOTTLE -> org.overengineer.bettacraft.containers.WaterFill.Kind.SWAMP;
            case SALT_BOTTLE -> org.overengineer.bettacraft.containers.WaterFill.Kind.SALT;
            default -> null;
        };
        if (water != null && ctx.canisters.getOrDefault(water, 0) > 0 && !ctx.inv.takeOne(s -> s.is(Items.GLASS_BOTTLE)).isEmpty()) {
            ctx.canisters.merge(water, -1, Integer::sum);
            ctx.plan.canisterFills.merge(water, 1, Integer::sum);
            ctx.inv.add(org.overengineer.bettacraft.containers.WaterFill.bottle(water));
            return true;
        }
        if (ctx.water == null) {
            ctx.misses.add("key:water");
            return false;
        }
        ItemStack got = filled(ctx.level, ctx.water, kind == Fillable.WATER_BUCKET || kind == Fillable.SEA_BUCKET, want);
        if (got.isEmpty() || !ItemStack.isSameItemSameComponents(got, want.copyWithCount(1))) {
            // that water does not give this (salt water outside the sea, swamp water outside a swamp, plain water in a swamp or
            // the sea, a bucket at a single source): M84.1 point 12 says so, also for a plain water bottle
            ctx.misses.add("key:water_" + kind.name().toLowerCase(java.util.Locale.ROOT));
            return false;
        }
        int fills = 0;
        for (Fill f : ctx.plan.fills) fills += f.count();
        if (fills >= MAX_FILLS * 4) {
            ctx.misses.add("key:later"); // enough filling for one round: no miss, the rest next time
            return false;
        }
        boolean bucket = kind == Fillable.WATER_BUCKET || kind == Fillable.SEA_BUCKET;
        if (ctx.inv.takeOne(s -> s.is(bucket ? Items.BUCKET : Items.GLASS_BOTTLE)).isEmpty()) {
            ctx.misses.add(bucket ? "key:buckets" : "key:bottles");
            return false;
        }
        ItemStack empty = new ItemStack(bucket ? Items.BUCKET : Items.GLASS_BOTTLE);
        if (!ctx.plan.fills.isEmpty() && ItemStack.isSameItem(ctx.plan.fills.getLast().empty(), empty)
                && ItemStack.isSameItemSameComponents(ctx.plan.fills.getLast().result(), got)) {
            Fill last = ctx.plan.fills.removeLast();
            ctx.plan.fills.add(new Fill(empty, last.count() + 1, got.copyWithCount(1)));
        } else ctx.plan.fills.add(new Fill(empty, 1, got.copyWithCount(1)));
        ctx.inv.add(got);
        return true;
    }

    /** What a bottle or a bucket filled at the water block {@code at} gives (as a player gets it there); EMPTY: nothing. */
    public static ItemStack filled(ServerLevel level, BlockPos at, boolean bucket) {
        return filled(level, at, bucket, ItemStack.EMPTY);
    }

    /**
     * M84.2 (F4): what he gets there when he wants {@code want}: plain water also in a swamp or at sea (he "sneaks" for the water of
     * the place, as a player does), the water of the place when he wants that; else what the place gives.
     */
    public static ItemStack filled(ServerLevel level, BlockPos at, boolean bucket, ItemStack want) {
        if (!AquaristWork.isWaterSource(level.getBlockState(at))) return ItemStack.EMPTY;
        if (bucket && !AquaristWork.endlessWater(level, at)) return ItemStack.EMPTY; // he does not use up a single source
        var place = org.overengineer.bettacraft.containers.WaterFill.place(level, at);
        boolean plainWanted = bucket ? want.is(Items.WATER_BUCKET) : org.overengineer.bettacraft.tank.TankInteractions.waterBottle(want);
        var kind = plainWanted && Features.enabled(Feature.PLAIN_WATER) ? org.overengineer.bettacraft.containers.WaterFill.Kind.PLAIN : place;
        return switch (kind) {
            case SALT -> new ItemStack(bucket ? ModItems.SEA_WATER_BUCKET.get() : ModItems.SALT_WATER_BOTTLE.get());
            case SWAMP -> bucket ? new ItemStack(Items.WATER_BUCKET) : new ItemStack(ModItems.SWAMP_WATER_BOTTLE.get());
            case PLAIN -> bucket ? new ItemStack(Items.WATER_BUCKET) : PotionContents.createItemStack(Items.POTION, Potions.WATER);
        };
    }

    /**
     * What is missing when no way to make it is known: salt, bottles, an item, M84.1 point 12: one of several items (any raw fish) by
     * two examples and their number. A water bottle or bucket is no longer "water" here: its way (filling) names its own reason.
     */
    static String describe(List<ItemStack> candidates) {
        for (ItemStack c : candidates) if (c.is(ModTags.SALT)) return "key:salt";
        for (ItemStack c : candidates) if (c.is(Items.GLASS_BOTTLE)) return "key:bottles";
        if (candidates.isEmpty()) return "key:item";
        List<String> ids = new ArrayList<>();
        for (ItemStack c : candidates) {
            String id = CookRecipes.id(c.getItem()).toString();
            if (!ids.contains(id)) ids.add(id);
        }
        if (ids.size() == 1) {
            // M84.1 point 12: an ingredient that grows (a culture on the bench, a daphnia barrel, a tubifex dish) says where
            Item item = candidates.getFirst().getItem();
            for (Item ci : cultureItems()) if (((CultureItem) ci).result() == item) return "grown:" + ids.getFirst() + "," + CookRecipes.id(ci);
            if (item == ModItems.DAPHNIA.get()) return "grown:" + ids.getFirst() + "," + CookRecipes.id(ModItems.DAPHNIA_BARREL.get());
            if (item == ModItems.TUBIFEX.get()) return "grown:" + ids.getFirst() + "," + CookRecipes.id(ModItems.TUBIFEX_DISH.get());
            return "item:" + ids.getFirst();
        }
        return "any:" + ids.get(0) + "," + ids.get(1) + "," + ids.size();
    }

    /** M84.1 point 12: the lacks of up to {@code max} foods in one line ("Betta Pellets: Raw Cod, Raw Salmon or similar; ..."). */
    public static Component missingText(List<String> entries, int max) {
        MutableComponent out = Component.empty();
        int n = Math.min(max, entries.size());
        for (int i = 0; i < n; i++) {
            if (i > 0) out.append("; ");
            out.append(missingLine(entries.get(i)));
        }
        if (entries.size() > n) out.append(" ").append(Component.translatable(MISSING + "and_more", entries.size() - n));
        return out;
    }

    /** The foods that lack something, by name ("Bottle of Rotifers, Mosquito Larvae"): the line of his menu (the rest on hover). */
    public static Component missingFoods(List<String> entries) {
        MutableComponent out = Component.empty();
        for (int i = 0; i < entries.size(); i++) {
            if (i > 0) out.append(", ");
            out.append(missingNeed(FoodMissing.parse(entries.get(i)).subject()));
        }
        return out;
    }

    /** Every food that lacks something, a line each (the bench, the tooltip in his menu). */
    public static List<Component> missingLines(List<String> entries) {
        List<Component> out = new ArrayList<>();
        for (String e : entries) out.add(missingLine(e));
        return out;
    }

    /** One food: "Betta Pellets: Raw Cod, Raw Salmon or similar" (ways joined by "or"). */
    public static Component missingLine(String entry) {
        FoodMissing.Entry e = FoodMissing.parse(entry);
        Component ways = null;
        for (List<String> w : e.ways()) {
            MutableComponent way = Component.empty();
            for (int i = 0; i < w.size(); i++) {
                if (i > 0) way.append(", ");
                way.append(missingNeed(w.get(i)));
            }
            ways = ways == null ? way : Component.translatable(MISSING + "or", ways, way);
        }
        return Component.translatable(MISSING + "entry", missingNeed(e.subject()), ways == null ? Component.empty() : ways);
    }

    static final String MISSING = "gui.bettacraft.aquarist.food_missing.";

    /** One need of an entry as text. */
    static Component missingNeed(String k) {
        if (k.startsWith("or:")) {
            String[] p = FoodMissing.orParts(k); // M84.2: flat, any number of parts: "a, b or c"
            Component out = missingNeed(p[p.length - 1]);
            if (p.length == 1) return out;
            MutableComponent head = Component.empty();
            for (int i = 0; i < p.length - 1; i++) {
                if (i > 0) head.append(", ");
                head.append(missingNeed(p[i]));
            }
            return Component.translatable(MISSING + "or", head, out);
        }
        if (k.startsWith("item:")) return itemName(k.substring(5));
        if (k.startsWith("starter:")) return Component.translatable(MISSING + "starter", missingNeed(k.substring(8)));
        if (k.startsWith("grown:")) {
            String[] p = k.substring(6).split(",");
            return Component.translatable(MISSING + "grown", itemName(p[0]), p.length > 1 ? itemName(p[1]) : Component.empty());
        }
        if (k.startsWith("any:")) {
            String[] p = k.substring(4).split(",");
            int n = p.length > 2 ? Integer.parseInt(p[2]) : 2;
            return Component.translatable(MISSING + (n > 2 ? "any_more" : "or"), itemName(p[0]), itemName(p[1]));
        }
        String key = k.startsWith("key:") ? k.substring(4) : k;
        if (key.equals("water")) return Component.translatable(MISSING + key, AquaristWork.range());
        return Component.translatable(MISSING + key);
    }

    static Component itemName(String id) {
        Item item = net.minecraft.core.registries.BuiltInRegistries.ITEM.get(ResourceLocation.parse(id));
        // the name without the style of the item (a coloured name of a mod would be hard to read in the gold line)
        return new ItemStack(item).getHoverName().copy().setStyle(net.minecraft.network.chat.Style.EMPTY);
    }

    // ------------------------------------------------------------------ the world

    /**
     * The water source the round fills at: the nearest within {@link AquaristWork#WATER_RADIUS} blocks of his workplace or of the
     * bench (any of its blocks; 4 up and down), an endless one first. M84.1 point 12: it used to look only around the first block of
     * the bench, so a pool beside his workplace further away from that block was "no water".
     */
    @Nullable
    public static BlockPos water(ServerLevel level, AquaristEntity npc, List<BlockPos> bench) {
        // M84.2 (point 8): any water within range() of his workplace (also up and down); the nearest to the bench or the workplace,
        // an endless one first (buckets only fill there; a bottle uses up nothing)
        BlockPos wp = npc.workplace();
        if (wp == null) return null;
        List<BlockPos> centres = new ArrayList<>(bench);
        centres.add(wp);
        BlockPos[] best = {null};
        double[] bd = {Double.MAX_VALUE};
        AquaristScan.blocks(level, wp, AquaristWork.range(), st -> st.getFluidState().isSource() && st.getFluidState().is(net.minecraft.tags.FluidTags.WATER), (p, st) -> {
            if (!AquaristWork.isWaterSource(st)) return;
            double d = Double.MAX_VALUE;
            for (BlockPos c : centres) d = Math.min(d, p.distSqr(c));
            if (!AquaristWork.endlessWater(level, p)) d += 1_000_000;
            if (d < bd[0]) {
                bd[0] = d;
                best[0] = p.immutable();
            }
        });
        return best[0];
    }

    /** The furnaces and smokers within {@link #FURNACE_RADIUS} of his workplace (no blast furnaces, no campfires: F9). */
    static List<Oven> ovens(ServerLevel level, AquaristEntity npc) {
        List<Oven> out = new ArrayList<>();
        BlockPos wp = npc.workplace();
        if (wp == null) return out;
        npc.furnaceLoads().keySet().removeIf(p -> !(level.getBlockEntity(p) instanceof AbstractFurnaceBlockEntity));
        int r = AquaristWork.range(), hgt = AquaristWork.range(); // M84.2 (point 8)
        for (int cx = (wp.getX() - r) >> 4; cx <= (wp.getX() + r) >> 4; cx++) {
            for (int cz = (wp.getZ() - r) >> 4; cz <= (wp.getZ() + r) >> 4; cz++) {
                if (!level.hasChunk(cx, cz)) continue;
                for (var be : level.getChunk(cx, cz).getBlockEntities().values()) {
                    if (!(be instanceof FurnaceBlockEntity) && !(be instanceof SmokerBlockEntity)) continue;
                    BlockPos p = be.getBlockPos();
                    if (Math.abs(p.getX() - wp.getX()) > r || Math.abs(p.getZ() - wp.getZ()) > r || Math.abs(p.getY() - wp.getY()) > hgt) continue;
                    AbstractFurnaceBlockEntity f = (AbstractFurnaceBlockEntity) be;
                    ItemStack in = f.getItem(0), fuel = f.getItem(1), outS = f.getItem(2);
                    ItemStack mine = npc.furnaceLoads().get(p);
                    boolean own = mine != null;
                    if (own && in.isEmpty() && outS.isEmpty()) {
                        npc.furnaceLoads().remove(p); // done and emptied (by him or somebody)
                        own = false;
                    } else if (own && !outS.isEmpty() && !ItemStack.isSameItem(outS, mine)) {
                        npc.furnaceLoads().remove(p); // somebody put something else in: not his any more
                        own = false;
                    }
                    // free: input and output empty, or his own finished load (he takes it out first on the same visit)
                    boolean free = in.isEmpty() && (outS.isEmpty() || own) && (fuel.isEmpty() || Platform.get().burnTime(fuel) > 0);
                    out.add(new Oven(p.immutable(), be instanceof SmokerBlockEntity, free, own, own && !outS.isEmpty()));
                }
            }
        }
        out.sort(java.util.Comparator.comparingDouble(o -> o.pos().distSqr(wp)));
        return out;
    }

    // ------------------------------------------------------------------ doing

    /** At the water: fills the bottles and buckets of the plan. */
    public static int fill(ServerLevel level, AquaristEntity npc, Plan plan) {
        if (plan.water == null) return 0;
        int n = 0;
        for (Fill f : plan.fills) {
            boolean bucket = f.empty().is(Items.BUCKET);
            for (int i = 0; i < f.count(); i++) {
                ItemStack got = filled(level, plan.water, bucket, f.result());
                if (got.isEmpty() || !AquaristFood.takeFromBag(npc, s -> ItemStack.isSameItem(s, f.empty()), 1)) break;
                // M84.2 (F9 g): swamp water now and then brings up daphnia for him too (into a second bottle of his)
                if (got.is(ModItems.SWAMP_WATER_BOTTLE.get()) && Features.enabled(Feature.LIVE_FOOD_CULTURES) && level.getRandom().nextDouble()
                        < org.overengineer.bettacraft.config.ServerConfig.getOr(org.overengineer.bettacraft.config.ServerConfig.LIVE_FOOD_BOTTLE_DAPHNIA_CHANCE, 0.12)
                        && AquaristFood.takeFromBag(npc, s -> s.is(Items.GLASS_BOTTLE), 1)) {
                    npc.putInBag(level, new ItemStack(ModItems.DAPHNIA.get()));
                }
                npc.putInBag(level, got);
                n++;
            }
        }
        if (n > 0) {
            level.playSound(null, plan.water, SoundEvents.BOTTLE_FILL, SoundSource.NEUTRAL, 0.6F, 1.0F);
            npc.swingWork(level, plan.water);
        }
        return n;
    }

    /** M84.2 (F20 e): the bottles the water canisters he may use give, by water (in his ingredient chests, set down within his range). */
    public static Map<org.overengineer.bettacraft.containers.WaterFill.Kind, Integer> canisterBottles(ServerLevel level, AquaristEntity npc) {
        Map<org.overengineer.bettacraft.containers.WaterFill.Kind, Integer> out = new java.util.EnumMap<>(org.overengineer.bettacraft.containers.WaterFill.Kind.class);
        if (!Features.enabled(Feature.CANISTER_BOTTLES)) return out;
        int per = org.overengineer.bettacraft.containers.CanisterBottleRecipe.BOTTLE_MB;
        for (IItemHandler h : AquaristWork.ingredientChests(level, npc))
            for (int i = 0; i < h.getSlots(); i++) {
                ItemStack c = h.getStackInSlot(i);
                if (c.is(ModItems.WATER_CANISTER.get()) && org.overengineer.bettacraft.containers.WaterCanisterItem.water(c) >= per)
                    out.merge(org.overengineer.bettacraft.containers.WaterCanisterItem.kind(c), org.overengineer.bettacraft.containers.WaterCanisterItem.water(c) / per * c.getCount(), Integer::sum);
            }
        if (npc.workplace() != null)
            for (var be : AquaristScan.blockEntities(level, npc.workplace(), AquaristWork.range(), org.overengineer.bettacraft.containers.PlacedCanisterBlockEntity.class))
                if (be.water() >= per) out.merge(be.kind(), be.water() / per, Integer::sum);
        return out;
    }

    /**
     * M84.2 (F20 e): fills up to {@code n} glass bottles of his bag with water {@code kind} from the canisters (set down ones first,
     * then those in his chests); returns how many. A bottle is taken from the bag only when the water is there: none is lost or made.
     */
    public static int drawFromCanisters(ServerLevel level, AquaristEntity npc, org.overengineer.bettacraft.containers.WaterFill.Kind kind, int n) {
        int per = org.overengineer.bettacraft.containers.CanisterBottleRecipe.BOTTLE_MB, done = 0;
        if (n <= 0 || !Features.enabled(Feature.CANISTER_BOTTLES)) return 0;
        if (npc.workplace() != null)
            for (var be : AquaristScan.blockEntities(level, npc.workplace(), AquaristWork.range(), org.overengineer.bettacraft.containers.PlacedCanisterBlockEntity.class)) {
                while (done < n && be.kind() == kind && be.water() >= per && AquaristFood.takeFromBag(npc, s -> s.is(Items.GLASS_BOTTLE), 1)) {
                    be.set(be.water() - per, kind);
                    npc.putInBag(level, org.overengineer.bettacraft.containers.WaterFill.bottle(kind));
                    done++;
                }
            }
        for (IItemHandler h : AquaristWork.ingredientChests(level, npc))
            for (int i = 0; i < h.getSlots() && done < n; i++) {
                ItemStack c = h.getStackInSlot(i);
                if (!c.is(ModItems.WATER_CANISTER.get()) || org.overengineer.bettacraft.containers.WaterCanisterItem.kind(c) != kind
                        || org.overengineer.bettacraft.containers.WaterCanisterItem.water(c) < per) continue;
                ItemStack can = h.extractItem(i, 1, false);
                if (can.isEmpty()) continue;
                while (done < n && org.overengineer.bettacraft.containers.WaterCanisterItem.water(can) >= per && AquaristFood.takeFromBag(npc, s -> s.is(Items.GLASS_BOTTLE), 1)) {
                    org.overengineer.bettacraft.containers.WaterCanisterItem.set(can, org.overengineer.bettacraft.containers.WaterCanisterItem.water(can) - per, kind);
                    npc.putInBag(level, org.overengineer.bettacraft.containers.WaterFill.bottle(kind));
                    done++;
                }
                ItemStack rest = h.insertItem(i, can, false);
                for (int j = 0; j < h.getSlots() && !rest.isEmpty(); j++) rest = h.insertItem(j, rest, false);
                if (!rest.isEmpty()) npc.putInBag(level, rest); // never lost: into his bag (he brings it back with the rest)
            }
        return done;
    }

    /**
     * M84.2 (F20 e): water of {@code kind} from his canisters (set down within his range first, then those in his chests), up to
     * {@code mb} in whole bottles of 250 mB; {@code execute} false only counts. Returns the mB.
     */
    public static long canisterWater(ServerLevel level, AquaristEntity npc, org.overengineer.bettacraft.containers.WaterFill.Kind kind, long mb, boolean execute) {
        int per = org.overengineer.bettacraft.containers.CanisterBottleRecipe.BOTTLE_MB;
        long got = 0;
        if (mb < per || !Features.enabled(Feature.CANISTER_BOTTLES)) return 0;
        if (npc.workplace() != null)
            for (var be : AquaristScan.blockEntities(level, npc.workplace(), AquaristWork.range(), org.overengineer.bettacraft.containers.PlacedCanisterBlockEntity.class)) {
                if (be.kind() != kind) continue;
                long take = Math.min(mb - got, be.water()) / per * per;
                if (take <= 0) continue;
                if (execute) be.set((int) (be.water() - take), kind);
                got += take;
            }
        for (IItemHandler h : AquaristWork.ingredientChests(level, npc))
            for (int i = 0; i < h.getSlots() && got + per <= mb; i++) {
                ItemStack c = h.getStackInSlot(i);
                if (!c.is(ModItems.WATER_CANISTER.get()) || org.overengineer.bettacraft.containers.WaterCanisterItem.kind(c) != kind) continue;
                long take = Math.min(mb - got, org.overengineer.bettacraft.containers.WaterCanisterItem.water(c)) / per * per;
                if (take <= 0) continue;
                if (execute) {
                    ItemStack can = h.extractItem(i, 1, false);
                    if (can.isEmpty()) continue;
                    org.overengineer.bettacraft.containers.WaterCanisterItem.set(can, (int) (org.overengineer.bettacraft.containers.WaterCanisterItem.water(can) - take), kind);
                    ItemStack rest = h.insertItem(i, can, false);
                    for (int j = 0; j < h.getSlots() && !rest.isEmpty(); j++) rest = h.insertItem(j, rest, false);
                    if (!rest.isEmpty()) npc.putInBag(level, rest);
                }
                got += take;
            }
        return got;
    }

    /** At the bench: crafts the recipes of the plan in order with what is in his bag; returns how many. */
    public static int craft(ServerLevel level, AquaristEntity npc, Plan plan) {
        int n = 0;
        // M84.2 (F20 e): first the bottles from the water canisters
        int drawn = 0;
        for (var e : plan.canisterFills.entrySet()) drawn += drawFromCanisters(level, npc, e.getKey(), e.getValue());
        if (drawn > 0 && npc.workplace() != null) level.playSound(null, npc.workplace(), SoundEvents.BOTTLE_FILL, SoundSource.NEUTRAL, 0.6F, 1.0F);
        for (CookRecipes.Craft c : plan.crafts) if (craftOnce(level, npc, c)) n++;
        return n;
    }

    static boolean craftOnce(ServerLevel level, AquaristEntity npc, CookRecipes.Craft c) {
        var bag = npc.bag();
        List<int[]> taken = new ArrayList<>(); // slot, count
        List<ItemStack> used = new ArrayList<>();
        for (Ingredient ing : c.ingredients()) {
            boolean found = false;
            for (int i = 0; i < bag.getSlots() && !found; i++) {
                ItemStack s = bag.getStackInSlot(i);
                int already = 0;
                for (int[] t : taken) if (t[0] == i) already += t[1];
                if (s.getCount() - already <= 0 || !ing.test(s)) continue;
                taken.add(new int[] {i, 1});
                used.add(s.copyWithCount(1));
                found = true;
            }
            if (!found) return false;
        }
        for (int[] t : taken) bag.extractItem(t[0], t[1], false);
        npc.putInBag(level, c.result().copy());
        for (ItemStack u : used) {
            ItemStack rem = Platform.get().craftingRemainder(u);
            if (!rem.isEmpty()) npc.putInBag(level, rem);
        }
        return true;
    }

    /** At a furnace: takes out his own results, loads it as planned (only when its input and output are empty). */
    public static int furnace(ServerLevel level, AquaristEntity npc, Plan plan, BlockPos pos) {
        if (level.getBlockEntity(pos) instanceof org.overengineer.bettacraft.food.LiveCultureBlockEntity lc) return careCulture(level, npc, plan.cultures.get(pos), lc);
        if (level.getBlockState(pos).getBlock() instanceof net.minecraft.world.level.block.ComposterBlock) return AquaristFood.composter(level, npc, pos); // M84.2 (F8 d)
        // M84.2 (point 8): a larva tub, hatchery or food maker away from the bench
        if (level.getBlockEntity(pos) instanceof org.overengineer.bettacraft.food.CultureTubBlockEntity tub) return AquaristFood.tub(level, npc, tub, npc.taskLevel(AquaristTask.FOOD));
        if (level.getBlockEntity(pos) instanceof FoodMakerBlockEntity maker) return npc.taskLevel(AquaristTask.FOOD) >= 2 ? AquaristFood.maker(level, npc, maker, plan.makers.get(pos)) : 0;
        if (!(level.getBlockEntity(pos) instanceof AbstractFurnaceBlockEntity f)) return 0;
        int n = 0;
        ItemStack mine = npc.furnaceLoads().get(pos);
        if (mine != null && !f.getItem(2).isEmpty() && ItemStack.isSameItem(f.getItem(2), mine)) {
            npc.putInBag(level, f.getItem(2).copy());
            f.setItem(2, ItemStack.EMPTY);
            n++;
            if (f.getItem(0).isEmpty()) npc.furnaceLoads().remove(pos);
        }
        Load load = plan.loads.get(pos);
        ItemStack fuelNow = f.getItem(1);
        if (load != null && f.getItem(0).isEmpty() && f.getItem(2).isEmpty() && (fuelNow.isEmpty() || Platform.get().burnTime(fuelNow) > 0)) {
            int moved = 0;
            var bag = npc.bag();
            for (int i = 0; i < bag.getSlots() && moved < load.count(); i++) {
                ItemStack s = bag.getStackInSlot(i);
                if (s.isEmpty() || !ItemStack.isSameItemSameComponents(s, load.input())) continue;
                ItemStack got = bag.extractItem(i, load.count() - moved, false);
                ItemStack in = f.getItem(0);
                f.setItem(0, in.isEmpty() ? got : in.copyWithCount(in.getCount() + got.getCount()));
                moved += got.getCount();
            }
            if (moved > 0) {
                if (!load.fuel().isEmpty() && load.fuelCount() > 0) {
                    int fuelMoved = 0;
                    for (int i = 0; i < bag.getSlots() && fuelMoved < load.fuelCount(); i++) {
                        ItemStack s = bag.getStackInSlot(i);
                        ItemStack cur = f.getItem(1);
                        if (s.isEmpty() || !ItemStack.isSameItemSameComponents(s, load.fuel()) || (!cur.isEmpty() && !ItemStack.isSameItemSameComponents(cur, s))) continue;
                        int room = s.getMaxStackSize() - cur.getCount();
                        ItemStack got = bag.extractItem(i, Math.min(room, load.fuelCount() - fuelMoved), false);
                        f.setItem(1, cur.isEmpty() ? got : cur.copyWithCount(cur.getCount() + got.getCount()));
                        fuelMoved += got.getCount();
                    }
                }
                npc.furnaceLoads().put(pos.immutable(), load.result().copyWithCount(Math.max(1, load.result().getCount() / Math.max(1, load.count()) * moved)));
                f.setChanged();
                level.playSound(null, pos, SoundEvents.STONE_PLACE, SoundSource.NEUTRAL, 0.5F, 1.2F);
                n++;
            }
        }
        if (n > 0) npc.swingWork(level, pos);
        return n;
    }
}
