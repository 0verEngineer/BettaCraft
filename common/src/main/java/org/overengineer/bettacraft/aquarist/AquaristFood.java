package org.overengineer.bettacraft.aquarist;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Predicate;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.level.block.Block;
import org.overengineer.bettacraft.config.Feature;
import org.overengineer.bettacraft.config.Features;
import org.overengineer.bettacraft.food.CultureItem;
import org.overengineer.bettacraft.food.CultureJarsBlock;
import org.overengineer.bettacraft.food.CultureJarsBlockEntity;
import org.overengineer.bettacraft.food.CultureTubBlock;
import org.overengineer.bettacraft.food.CultureTubBlockEntity;
import org.overengineer.bettacraft.food.FoodBenchBlock;
import org.overengineer.bettacraft.food.FoodMakerBlockEntity;
import org.overengineer.bettacraft.food.FoodMakerRecipe;
import org.overengineer.bettacraft.platform.crafting.SizedIngredient;
import org.overengineer.bettacraft.platform.item.IItemHandler;
import org.overengineer.bettacraft.platform.item.ItemHandlerHelper;
import org.overengineer.bettacraft.registry.ModBlocks;
import org.overengineer.bettacraft.registry.ModItems;
import org.overengineer.bettacraft.registry.ModTags;

/**
 * M84 (F2): the hired aquarist's task Food at the food benches ({@link FoodBenchBlock}) within {@link AquaristWork#range()} of his
 * workplace. A food round is planned at most every {@link #EVERY} ticks when something is due: he fetches what the bench needs from
 * his chests ({@link AquaristWork.Kind#FETCH_FOOD_SUPPLIES}), works at the bench ({@link AquaristWork.Kind#FOOD_WORK}) and puts the
 * harvest into his chests (the round's deposit). What he does by the level of the task:
 * <ol>
 * <li>harvests: the ripe culture jars on the bench (the food), the larvae of the larva tubs (into glass bottles from his chests) and the
 * filled bottles of the tubs and hatcheries on and beside the bench;</li>
 * <li>also refills the tubs: organic matter, water buckets (larva tub), artemia cysts, salt water bottles and glass bottles (hatchery),
 * and works the food makers beside the bench: takes the food out and puts the ingredients of one batch in (the chosen recipe, or
 * the first recipe his chests hold);</li>
 * <li>also puts new culture jars (cultures from his chests) and larva tubs or hatcheries onto the free places of the bench.</li>
 * </ol>
 * He touches nothing but the bench and what stands on and beside it. Without what a refill needs he says so once a day.
 */
public final class AquaristFood {
    public static final int BENCH_RADIUS = 8;
    /** Ticks between two food rounds. */
    public static final long EVERY = 1200;
    static final int ORGANIC_PER_TUB = 4, CYSTS_PER_HATCHERY = 2, SALT_BOTTLES = 3, CULTURES_PER_PLACE = 4;
    /** M84.2 (F8 d): plant trimmings he brings to a composter per visit. */
    static final int COMPOST_PER_VISIT = 16;

    private AquaristFood() {}

    public static boolean on(AquaristEntity npc) {
        return npc.taskLevel(AquaristTask.FOOD) > 0 && Features.enabled(Feature.AQUARIST_FOOD);
    }

    /**
     * The food benches within {@link AquaristWork#range()} of the workplace (M84.2: 16 blocks by default, also up and down; it was 8
     * and 3), each as its blocks (one entry per bench), nearest first.
     */
    public static List<List<BlockPos>> benches(ServerLevel level, @Nullable BlockPos wp) {
        List<List<BlockPos>> out = new ArrayList<>();
        if (wp == null) return out;
        java.util.Set<BlockPos> seen = new java.util.HashSet<>();
        List<BlockPos> found = new ArrayList<>();
        AquaristScan.blocks(level, wp, AquaristWork.range(), s -> s.getBlock() instanceof FoodBenchBlock, (p, s) -> found.add(p.immutable()));
        found.sort(java.util.Comparator.comparingDouble(p -> p.distSqr(wp)));
        for (BlockPos p : found) {
            if (seen.contains(p)) continue;
            List<BlockPos> g = FoodBenchBlock.group(level, p);
            seen.addAll(g);
            out.add(g);
        }
        return out;
    }

    /**
     * M84.2 (point 8): the places of a round: what stands on and beside the bench, and the larva tubs, hatcheries and food makers
     * anywhere within {@link AquaristWork#range()} of his workplace (culture jars only on the bench, F10 b).
     */
    static java.util.Set<BlockPos> area(ServerLevel level, AquaristEntity npc, List<BlockPos> bench) {
        java.util.Set<BlockPos> out = new java.util.LinkedHashSet<>(FoodBenchBlock.area(level, bench));
        BlockPos wp = npc.workplace();
        if (wp == null) return out;
        int r = AquaristWork.range();
        for (CultureTubBlockEntity t : AquaristScan.blockEntities(level, wp, r, CultureTubBlockEntity.class)) out.add(t.getBlockPos().immutable());
        for (FoodMakerBlockEntity m : AquaristScan.blockEntities(level, wp, r, FoodMakerBlockEntity.class)) out.add(m.getBlockPos().immutable());
        return out;
    }

    /**
     * What a round at one bench needs: the bench, whether there is something to harvest, the supplies to fetch; M84.1: the food he
     * makes himself this round ({@link AquaristCook}, null: not level 3 or its feature off).
     */
    public record Need(List<BlockPos> bench, boolean harvest, List<Want> fetch, @Nullable AquaristCook.Plan plan, List<BlockPos> remote) {
        public Need(List<BlockPos> bench, boolean harvest, List<Want> fetch) {
            this(bench, harvest, fetch, null, List.of());
        }

        public Need(List<BlockPos> bench, boolean harvest, List<Want> fetch, @Nullable AquaristCook.Plan plan) {
            this(bench, harvest, fetch, plan, List.of());
        }

        public boolean any() {
            return harvest || !fetch.isEmpty() || (plan != null && plan.any());
        }
    }

    /**
     * M84.1 (point 5): for a right-click on the bench: the aquarist who works at it (his workplace within {@link #BENCH_RADIUS}) and
     * what his food making lacks, or that his level makes nothing himself; null: no aquarist works here.
     */
    @Nullable
    public static net.minecraft.network.chat.Component benchStatus(ServerLevel level, List<BlockPos> bench) {
        if (bench.isEmpty()) return null;
        BlockPos at = bench.getFirst();
        for (AquaristEntity npc : level.getEntitiesOfClass(AquaristEntity.class, new net.minecraft.world.phys.AABB(at).inflate(64))) {
            BlockPos wp = npc.workplace();
            if (wp == null || npc.phase() != AquaristEntity.Phase.HIRED) continue;
            boolean his = false;
            for (List<BlockPos> b : benches(level, wp)) if (b.contains(at)) his = true;
            if (!his) continue;
            var name = npc.getName();
            int lvl = npc.taskLevel(AquaristTask.FOOD);
            if (!on(npc)) return net.minecraft.network.chat.Component.translatable("message.bettacraft.food_bench.aquarist_off", name).withStyle(net.minecraft.ChatFormatting.GRAY);
            if (!AquaristCook.on(npc)) return net.minecraft.network.chat.Component.translatable("message.bettacraft.food_bench.aquarist_level", name, lvl).withStyle(net.minecraft.ChatFormatting.GRAY);
            if (npc.foodMissing().isEmpty()) return net.minecraft.network.chat.Component.translatable("message.bettacraft.food_bench.aquarist_ok", name, npc.foodStock()).withStyle(net.minecraft.ChatFormatting.GREEN);
            // M84.1 point 12: a line per food and what the closest way to make it lacks
            net.minecraft.network.chat.MutableComponent out = net.minecraft.network.chat.Component.translatable("message.bettacraft.food_bench.aquarist_missing", name)
                    .withStyle(net.minecraft.ChatFormatting.GOLD);
            for (net.minecraft.network.chat.Component line : AquaristCook.missingLines(npc.foodMissing()))
                out.append(net.minecraft.network.chat.Component.literal("\n - ").append(line).withStyle(net.minecraft.ChatFormatting.GOLD));
            return out;
        }
        return null;
    }

    /** Items of a kind the round needs from the chests: what, how many. */
    public record Want(String what, Predicate<ItemStack> test, int count) {}

    /** The first bench that needs something (null: nothing due). M84.1: also remembers what his food making lacks. */
    @Nullable
    public static Need due(ServerLevel level, AquaristEntity npc) {
        if (!on(npc) || npc.workplace() == null || npc.employer() == null) return null;
        List<String> missing = new ArrayList<>();
        Need found = null;
        for (List<BlockPos> bench : benches(level, npc.workplace())) {
            Need n = need(level, npc, bench);
            if (n.plan() != null) for (String m : n.plan().missing) FoodMissing.add(missing, m);
            if (n.any()) {
                found = n;
                break;
            }
        }
        npc.setFoodMissing(missing);
        if (!missing.isEmpty()) npc.complain(level, "food_missing", "food_missing",
                net.minecraft.network.chat.Component.translatable("message.bettacraft.aquarist.complaint.food_missing", AquaristCook.missingText(missing, FoodMissing.CHAT_FOODS)), null);
        return found;
    }

    /** What the bench needs now (pure about the world: nothing is moved). */
    public static Need need(ServerLevel level, AquaristEntity npc, List<BlockPos> bench) {
        int lvl = npc.taskLevel(AquaristTask.FOOD);
        boolean harvest = false;
        List<Want> fetch = new ArrayList<>();
        int bottles = 0, organic = 0, cysts = 0, waterBuckets = 0, salt = 0;
        List<IItemHandler> chests = AquaristWork.ingredientChests(level, npc); // M84.2: the plant trimmings of his plant chest too
        java.util.Set<BlockPos> local = new java.util.HashSet<>(FoodBenchBlock.area(level, bench));
        List<BlockPos> remote = new ArrayList<>();
        for (BlockPos p : area(level, npc, bench)) {
            var be = level.getBlockEntity(p);
            if (!local.contains(p) && (be instanceof CultureTubBlockEntity || be instanceof FoodMakerBlockEntity && lvl >= 2)) remote.add(p); // M84.2: he walks there
            if (be instanceof CultureJarsBlockEntity jars) {
                if (jars.ripeCount() > 0) harvest = true;
            } else if (be instanceof CultureTubBlockEntity tub) {
                if (!tub.items().getStackInSlot(CultureTubBlockEntity.OUTPUT).isEmpty()) harvest = true;
                if (!tub.artemia() && tub.larvae() > 0) bottles += tub.larvae();
                if (lvl >= 2) {
                    if (tub.ingredientUses() == 0) {
                        if (tub.artemia()) cysts += CYSTS_PER_HATCHERY;
                        else organic += ORGANIC_PER_TUB;
                    }
                    if (tub.water() < CultureTubBlockEntity.WATER_PER_BATCH * 2) {
                        if (tub.artemia()) salt += SALT_BOTTLES;
                        else waterBuckets++;
                    }
                    if (tub.artemia() && tub.items().getStackInSlot(CultureTubBlockEntity.BOTTLES).getCount() < tub.batchYield()) bottles += tub.batchYield();
                }
            } else if (be instanceof org.overengineer.bettacraft.food.LiveCultureBlockEntity culture) {
                if (culture.ready() > 0) harvest = true; // a tubifex dish or daphnia barrel beside the bench
            } else if (be instanceof FoodMakerBlockEntity maker && lvl >= 2) {
                if (!maker.items().getStackInSlot(FoodMakerBlockEntity.OUTPUT).isEmpty()) harvest = true;
                if (leftovers(level, maker) && !inputsEmpty(maker) && leftoversFit(level, npc, maker)) harvest = true; // M85 (6): he empties it
                if (!AquaristCook.on(npc) && maker.current(level) == null && (inputsEmpty(maker) || leftoversFit(level, npc, maker))) { // M84.1: else the food making chooses
                    FoodMakerRecipe r = recipeFor(level, maker, chests);
                    if (r != null) for (SizedIngredient si : r.ingredients()) fetch.add(new Want("ingredient", si.ingredient(), si.count()));
                }
            }
        }
        // M84.1: what the refills need and his chests lack he makes himself (salt water bottles, water buckets)
        List<ItemStack> supplies = new ArrayList<>();
        boolean cook = AquaristCook.on(npc);
        if (cook && salt > 0 && count(chests, s -> s.is(ModItems.SALT_WATER_BOTTLE.get())) < salt) supplies.add(new ItemStack(ModItems.SALT_WATER_BOTTLE.get(), salt));
        if (cook && waterBuckets > 0 && count(chests, s -> s.is(Items.WATER_BUCKET)) < waterBuckets) supplies.add(new ItemStack(Items.WATER_BUCKET, waterBuckets));
        // M84.2 (F8 d): the composters within range: the plant trimmings in, the bone meal out
        if (lvl >= 2 && Features.enabled(Feature.AQUARIST_PLANT_FOOD) && npc.workplace() != null) {
            int trimmings = 0;
            List<BlockPos> composters = new ArrayList<>();
            AquaristScan.blocks(level, npc.workplace(), AquaristWork.range(), st -> st.getBlock() instanceof net.minecraft.world.level.block.ComposterBlock,
                    (p, st) -> composters.add(p.immutable()));
            for (BlockPos p : composters) {
                int fill = level.getBlockState(p).getValue(net.minecraft.world.level.block.ComposterBlock.LEVEL);
                if (fill >= net.minecraft.world.level.block.ComposterBlock.READY) {
                    harvest = true;
                    remote.add(p);
                    if (count(chests, s -> s.is(ModTags.PLANT_TRIMMINGS)) > trimmings) trimmings += COMPOST_PER_VISIT; // emptied, it is filled again
                } else if (fill < net.minecraft.world.level.block.ComposterBlock.MAX_LEVEL && count(chests, s -> s.is(ModTags.PLANT_TRIMMINGS)) > trimmings) {
                    trimmings += COMPOST_PER_VISIT;
                    remote.add(p);
                }
            }
            if (trimmings > 0) addIf(fetch, chests, "compost", s -> s.is(ModTags.PLANT_TRIMMINGS), trimmings);
        }
        if (bottles > 0) addIf(fetch, chests, "bottles", s -> s.is(Items.GLASS_BOTTLE), bottles);
        if (organic > 0) addIf(fetch, chests, "organic", s -> s.is(ModTags.LARVA_TUB_FOOD), organic);
        if (cysts > 0) addIf(fetch, chests, "cysts", s -> s.is(ModItems.ARTEMIA_CYSTS.get()), cysts);
        if (waterBuckets > 0) addIf(fetch, chests, "water", s -> s.is(Items.WATER_BUCKET), waterBuckets);
        if (salt > 0) addIf(fetch, chests, "salt_water", s -> s.is(ModItems.SALT_WATER_BOTTLE.get()), salt);
        if (!cook && (organic > 0 || cysts > 0 || waterBuckets > 0 || salt > 0) && fetch.stream().noneMatch(w -> !w.what().equals("bottles") && !w.what().equals("ingredient")))
            npc.complain(level, "no_food_supplies", null);
        AquaristCook.Plan plan = null;
        if (lvl >= 3) {
            int free = 0;
            for (BlockPos b : bench) if (freePlace(level, b)) free++;
            if (free > 0) addIf(fetch, chests, "tubs", AquaristFood::isTub, free);
            if (cook) {
                // M84.1 (point 5): the cultures he puts down are the ones the food making chooses
                plan = AquaristCook.plan(level, npc, bench, supplies);
                fetch.addAll(plan.fetch);
            } else if (free > 0) addIf(fetch, chests, "cultures", s -> s.getItem() instanceof CultureItem, free * CULTURES_PER_PLACE);
        }
        return new Need(bench, harvest, fetch, plan, remote);
    }

    private static void addIf(List<Want> fetch, List<IItemHandler> chests, String what, Predicate<ItemStack> p, int n) {
        if (n > 0 && count(chests, p) > 0) fetch.add(new Want(what, p, n));
    }

    static int count(List<IItemHandler> hs, Predicate<ItemStack> p) {
        int n = 0;
        for (IItemHandler h : hs) for (int i = 0; i < h.getSlots(); i++) if (!h.getStackInSlot(i).isEmpty() && p.test(h.getStackInSlot(i))) n += h.getStackInSlot(i).getCount();
        return n;
    }

    static boolean isTub(ItemStack s) {
        return s.getItem() instanceof BlockItem b && b.getBlock() instanceof CultureTubBlock;
    }

    /** A bench block with nothing on it (air above): a jar or a tub may go there. */
    public static boolean freePlace(ServerLevel level, BlockPos bench) {
        return level.getBlockState(bench.above()).isAir();
    }

    /** M84.2: inputs that hold nothing but the empty bottles a recipe left there count as empty (he takes the bottles out first). */
    static boolean inputsEmpty(FoodMakerBlockEntity maker) {
        for (int i = 0; i < FoodMakerBlockEntity.INPUTS; i++) {
            ItemStack s = maker.items().getStackInSlot(i);
            if (!s.isEmpty() && !s.is(Items.GLASS_BOTTLE)) return false;
        }
        return true;
    }

    /**
     * M85 (6): an idle food maker (no recipe running) that still holds something he may take out: leftovers in the inputs (more than
     * the empty bottles of {@link #inputsEmpty}) or food in the output.
     */
    static boolean leftovers(ServerLevel level, FoodMakerBlockEntity maker) {
        return maker.current(level) == null && (!inputsEmpty(maker) || !maker.items().getStackInSlot(FoodMakerBlockEntity.OUTPUT).isEmpty());
    }

    /**
     * M85 (6): whether everything in the maker (inputs and output) fits into his chests (where his bag goes at the end of the round);
     * simulated on copies, nothing is moved. A maker whose things do not fit is left as it is ("chests full" in his food message).
     */
    static boolean leftoversFit(ServerLevel level, AquaristEntity npc, FoodMakerBlockEntity maker) {
        List<org.overengineer.bettacraft.platform.item.ItemStackHandler> copies = new ArrayList<>();
        for (IItemHandler h : AquaristWork.chests(level, npc)) {
            var c = new org.overengineer.bettacraft.platform.item.ItemStackHandler(h.getSlots());
            for (int i = 0; i < h.getSlots(); i++) c.setStackInSlot(i, h.getStackInSlot(i).copy());
            copies.add(c);
        }
        for (int i = 0; i <= FoodMakerBlockEntity.OUTPUT; i++) {
            if (i >= FoodMakerBlockEntity.INPUTS && i != FoodMakerBlockEntity.OUTPUT) continue;
            ItemStack rest = maker.items().getStackInSlot(i).copy();
            for (var c : copies) {
                if (rest.isEmpty()) break;
                rest = ItemHandlerHelper.insertItemStacked(c, rest, false);
            }
            if (!rest.isEmpty()) return false;
        }
        return true;
    }

    /**
     * M85 (6): everything in the inputs of an idle maker into his bag (what suits the food he makes now he loads again at once, the rest
     * goes into his chest with his bag): only when it all fits into his chests. 1 if he took anything.
     */
    static int takeLeftovers(ServerLevel level, AquaristEntity npc, FoodMakerBlockEntity maker) {
        if (maker.current(level) != null || inputsEmpty(maker)) return 0;
        if (!leftoversFit(level, npc, maker)) {
            npc.complain(level, "maker_full", null);
            return 0;
        }
        int n = 0;
        for (int i = 0; i < FoodMakerBlockEntity.INPUTS; i++) {
            ItemStack s = maker.items().extractItem(i, 64, false);
            if (s.isEmpty()) continue;
            npc.putInBag(level, s);
            n++;
        }
        if (n > 0 && org.overengineer.bettacraft.debug.LogArea.AQUARIST.debug) org.overengineer.bettacraft.debug.LogArea.AQUARIST.debug(
                "aquarist {} emptied the food maker at {}", npc.getUUID(), maker.getBlockPos());
        return n > 0 ? 1 : 0;
    }

    /** M84.2: the empty bottles in the inputs of a maker into his bag (before he loads it); 1 if he took any. */
    static int takeBottles(ServerLevel level, AquaristEntity npc, FoodMakerBlockEntity maker) {
        int n = 0;
        for (int i = 0; i < FoodMakerBlockEntity.INPUTS; i++) {
            if (!maker.items().getStackInSlot(i).is(Items.GLASS_BOTTLE)) continue;
            ItemStack b = maker.items().extractItem(i, 64, false);
            if (!b.isEmpty()) {
                npc.putInBag(level, b);
                n++;
            }
        }
        return n > 0 ? 1 : 0;
    }

    /** The recipe he loads into the maker: the chosen one, or (automatic) the first whose ingredients his chests hold. */
    @Nullable
    static FoodMakerRecipe recipeFor(ServerLevel level, FoodMakerBlockEntity maker, List<IItemHandler> chests) {
        List<RecipeHolder<FoodMakerRecipe>> all = FoodMakerBlockEntity.recipes(level.getRecipeManager());
        for (RecipeHolder<FoodMakerRecipe> h : all) {
            if (maker.selected() != null && !h.id().equals(maker.selected())) continue;
            boolean ok = true;
            for (SizedIngredient si : h.value().ingredients()) if (count(chests, si.ingredient()) < si.count()) ok = false;
            if (ok) return h.value();
        }
        return null;
    }

    // ------------------------------------------------------------------ doing

    /** At the chest: takes what the round needs into his bag. */
    public static void fetch(ServerLevel level, AquaristEntity npc, Need need) {
        List<IItemHandler> chests = AquaristWork.ingredientChests(level, npc); // M84.2 (F8 g): his plant chest too
        int got = 0;
        for (Want w : need.fetch()) {
            int left = w.count();
            for (IItemHandler h : chests) {
                for (int i = 0; i < h.getSlots() && left > 0; i++) {
                    ItemStack s = h.getStackInSlot(i);
                    if (s.isEmpty() || !w.test().test(s)) continue;
                    ItemStack sim = h.extractItem(i, left, true);
                    ItemStack rest = ItemHandlerHelper.insertItemStacked(npc.bag(), sim, true);
                    int fits = sim.getCount() - rest.getCount();
                    if (fits <= 0) continue;
                    ItemStack taken = h.extractItem(i, fits, false);
                    ItemStack back = ItemHandlerHelper.insertItemStacked(npc.bag(), taken, false);
                    if (!back.isEmpty()) ItemHandlerHelper.insertItemStacked(h, back, false); // never lost
                    left -= taken.getCount() - back.getCount();
                    got += taken.getCount() - back.getCount();
                }
            }
        }
        if (got > 0) npc.swingWork(level, npc.workplace());
    }

    /** At the bench: harvest, refill, the food makers, new jars and tubs. Returns how many things he did. */
    public static int work(ServerLevel level, AquaristEntity npc, List<BlockPos> bench) {
        return work(level, npc, bench, null);
    }

    /** M84.1: with the food making of the round: first the crafting at the bench, then the rest. */
    public static int work(ServerLevel level, AquaristEntity npc, List<BlockPos> bench, @Nullable AquaristCook.Plan plan) {
        int lvl = npc.taskLevel(AquaristTask.FOOD), done = 0;
        if (bench.isEmpty() || !(level.getBlockState(bench.getFirst()).getBlock() instanceof FoodBenchBlock)) return 0;
        bench = FoodBenchBlock.group(level, bench.getFirst());
        // M85 (6): the leftovers of the idle makers at the bench first: the food making may use them in what it crafts now
        if (lvl >= 2) for (BlockPos p : FoodBenchBlock.area(level, bench))
            if (level.getBlockEntity(p) instanceof FoodMakerBlockEntity maker) done += takeLeftovers(level, npc, maker);
        if (plan != null && AquaristCook.on(npc)) done += AquaristCook.craft(level, npc, plan);
        for (BlockPos p : FoodBenchBlock.area(level, bench)) { // M84.2: the tubs and makers away from the bench are visits of their own
            var be = level.getBlockEntity(p);
            if (be instanceof CultureJarsBlockEntity jars) done += harvestJars(level, npc, jars);
            else if (be instanceof CultureTubBlockEntity tub) done += tub(level, npc, tub, lvl);
            else if (be instanceof FoodMakerBlockEntity maker && lvl >= 2) done += maker(level, npc, maker, plan == null ? null : plan.makers.get(p));
            else if (be instanceof org.overengineer.bettacraft.food.LiveCultureBlockEntity culture) {
                ItemStack got = culture.automation().extractItem(org.overengineer.bettacraft.food.LiveCultureBlockEntity.OUTPUT, 64, false);
                if (!got.isEmpty()) {
                    npc.putInBag(level, got);
                    done++;
                }
            }
        }
        if (lvl >= 3) for (BlockPos b : bench) if (freePlace(level, b)) done += place(level, npc, b);
        if (done > 0) {
            npc.swingWork(level, bench.getFirst());
            if (npc.employer() != null) org.overengineer.bettacraft.progression.Progress.award(level.getServer().getPlayerList().getPlayer(npc.employer()),
                    org.overengineer.bettacraft.progression.Progress.AQUARIST_FOOD);
        }
        return done;
    }

    private static int harvestJars(ServerLevel level, AquaristEntity npc, CultureJarsBlockEntity jars) {
        int n = 0;
        for (int i = jars.jars().size() - 1; i >= 0; i--) {
            if (!jars.jars().get(i).ripe()) continue;
            npc.putInBag(level, jars.takeOut(i));
            n++;
        }
        if (n > 0) level.playSound(null, jars.getBlockPos(), SoundEvents.BOTTLE_FILL, SoundSource.NEUTRAL, 0.6F, 1.2F);
        return n;
    }

    static int tub(ServerLevel level, AquaristEntity npc, CultureTubBlockEntity tub, int lvl) {
        int n = 0;
        // the larvae into the glass bottles he brought (one bottle each)
        while (!tub.artemia() && tub.larvae() > 0 && takeFromBag(npc, s -> s.is(Items.GLASS_BOTTLE), 1)) {
            tub.fillOneBottle();
            npc.putInBag(level, tub.result().copyWithCount(1));
            n++;
        }
        ItemStack out = tub.items().extractItem(CultureTubBlockEntity.OUTPUT, CultureTubBlockEntity.OUTPUT_MAX, false);
        if (!out.isEmpty()) {
            npc.putInBag(level, out);
            n++;
        }
        if (lvl >= 2) {
            // organic matter / cysts into the input
            n += moveFromBag(npc, s -> tub.isIngredient(s), stack -> tub.items().insertItem(CultureTubBlockEntity.INPUT, stack, false), tub.artemia() ? CYSTS_PER_HATCHERY : ORGANIC_PER_TUB);
            if (tub.artemia()) {
                // M84.2: only what the hatchery takes (it refuses salt water when its bottle slot is full); the rest stays in his bag
                ItemStack one = new ItemStack(ModItems.SALT_WATER_BOTTLE.get());
                while (tub.water() + CultureTubBlockEntity.SALT_WATER_BOTTLE_MB <= CultureTubBlockEntity.WATER_CAPACITY
                        && tub.water() < CultureTubBlockEntity.WATER_PER_BATCH * 2
                        && tub.automation().insertItem(CultureTubBlockEntity.INPUT, one.copy(), true).isEmpty()
                        && takeFromBag(npc, s -> s.is(ModItems.SALT_WATER_BOTTLE.get()), 1)) {
                    ItemStack rest = tub.automation().insertItem(CultureTubBlockEntity.INPUT, one.copy(), false);
                    if (!rest.isEmpty()) {
                        npc.putInBag(level, rest);
                        break;
                    }
                    n++;
                }
                n += moveFromBag(npc, s -> s.is(Items.GLASS_BOTTLE), stack -> tub.items().insertItem(CultureTubBlockEntity.BOTTLES, stack, false), tub.batchYield());
            } else if (tub.water() + 1000 <= CultureTubBlockEntity.WATER_CAPACITY && tub.water() < CultureTubBlockEntity.WATER_PER_BATCH * 2
                    && takeFromBag(npc, s -> s.is(Items.WATER_BUCKET), 1)) {
                tub.setWater(tub.water() + 1000);
                npc.putInBag(level, new ItemStack(Items.BUCKET));
                level.playSound(null, tub.getBlockPos(), SoundEvents.BUCKET_EMPTY, SoundSource.NEUTRAL, 0.6F, 1.0F);
                n++;
            }
        }
        return n;
    }

    static int maker(ServerLevel level, AquaristEntity npc, FoodMakerBlockEntity maker, @Nullable FoodMakerRecipe chosen) {
        int n = takeLeftovers(level, npc, maker); // M85 (6): leftovers no longer block the maker for ever
        ItemStack out = maker.items().extractItem(FoodMakerBlockEntity.OUTPUT, 64, false);
        if (!out.isEmpty()) {
            npc.putInBag(level, out);
            n++;
        }
        if (maker.current(level) == null && inputsEmpty(maker)) {
            n += takeBottles(level, npc, maker);
            FoodMakerRecipe r = chosen != null ? chosen : recipeFor(level, maker, List.of(npc.bag()));
            if (r != null) {
                int slot = 0;
                for (SizedIngredient si : r.ingredients()) {
                    if (slot >= FoodMakerBlockEntity.INPUTS) break;
                    int s = slot++;
                    moveFromBag(npc, si.ingredient(), stack -> maker.items().insertItem(s, stack, false), si.count());
                }
                n++;
            }
        }
        return n;
    }

    /** M84.2 (F8 d): at a composter: the bone meal out when it is ready, the plant trimmings of his bag in. */
    static int composter(ServerLevel level, AquaristEntity npc, BlockPos pos) {
        var state = level.getBlockState(pos);
        if (!(state.getBlock() instanceof net.minecraft.world.level.block.ComposterBlock) || !Features.enabled(Feature.AQUARIST_PLANT_FOOD)) return 0;
        int n = 0;
        if (state.getValue(net.minecraft.world.level.block.ComposterBlock.LEVEL) >= net.minecraft.world.level.block.ComposterBlock.READY) {
            level.setBlock(pos, state.setValue(net.minecraft.world.level.block.ComposterBlock.LEVEL, 0), net.minecraft.world.level.block.Block.UPDATE_ALL);
            npc.putInBag(level, new ItemStack(Items.BONE_MEAL));
            level.playSound(null, pos, SoundEvents.COMPOSTER_EMPTY, SoundSource.BLOCKS, 1.0F, 1.0F);
            n++;
        }
        var bag = npc.bag();
        for (int i = 0; i < bag.getSlots(); i++) {
            while (bag.getStackInSlot(i).is(ModTags.PLANT_TRIMMINGS)) {
                var st = level.getBlockState(pos);
                if (st.getValue(net.minecraft.world.level.block.ComposterBlock.LEVEL) >= net.minecraft.world.level.block.ComposterBlock.MAX_LEVEL) return n;
                ItemStack one = bag.extractItem(i, 1, false);
                net.minecraft.world.level.block.ComposterBlock.insertItem(npc, st, level, one, pos);
                n++;
            }
        }
        if (n > 0) npc.swingWork(level, pos);
        return n;
    }

    /** Level 3: a tub from his bag, else up to four cultures as jars, on the free bench block {@code b}. */
    private static int place(ServerLevel level, AquaristEntity npc, BlockPos b) {
        BlockPos at = b.above();
        for (int i = 0; i < npc.bag().getSlots(); i++) {
            ItemStack s = npc.bag().getStackInSlot(i);
            if (!isTub(s)) continue;
            Block block = ((BlockItem) s.getItem()).getBlock();
            level.setBlock(at, block.defaultBlockState(), Block.UPDATE_ALL);
            npc.bag().extractItem(i, 1, false);
            level.playSound(null, at, SoundEvents.WOOD_PLACE, SoundSource.NEUTRAL, 0.8F, 1.0F);
            return 1;
        }
        if (!Features.enabled(Feature.CULTURE_JARS) || !CultureJarsBlock.supports(level, b)) return 0;
        int n = 0;
        for (int i = 0; i < npc.bag().getSlots() && n < CultureJarsBlock.MAX_JARS; i++) {
            while (n < CultureJarsBlock.MAX_JARS && npc.bag().getStackInSlot(i).getItem() instanceof CultureItem) {
                if (n == 0 && !level.getBlockState(at).is(ModBlocks.CULTURE_JARS.get())) level.setBlock(at, ModBlocks.CULTURE_JARS.get().defaultBlockState(), Block.UPDATE_ALL);
                if (!(level.getBlockEntity(at) instanceof CultureJarsBlockEntity jars) || !jars.add(npc.bag().getStackInSlot(i).copyWithCount(1), level.getGameTime())) return n;
                npc.bag().extractItem(i, 1, false);
                n++;
            }
        }
        if (n > 0) level.playSound(null, at, SoundEvents.GLASS_PLACE, SoundSource.NEUTRAL, 0.8F, 1.2F);
        return n;
    }

    /** Takes {@code n} items of a kind out of his bag (all or nothing). */
    static boolean takeFromBag(AquaristEntity npc, Predicate<ItemStack> p, int n) {
        return AquaristEntity.takeExactly(List.of(npc.bag()), p, n);
    }

    /** Moves up to {@code max} items of a kind from his bag into a place; what does not fit stays in the bag. Returns 1 if any moved. */
    private static int moveFromBag(AquaristEntity npc, Predicate<ItemStack> p, java.util.function.UnaryOperator<ItemStack> into, int max) {
        int moved = 0;
        for (int i = 0; i < npc.bag().getSlots() && moved < max; i++) {
            ItemStack s = npc.bag().getStackInSlot(i);
            if (s.isEmpty() || !p.test(s)) continue;
            ItemStack offer = npc.bag().extractItem(i, max - moved, false);
            ItemStack rest = into.apply(offer);
            moved += offer.getCount() - rest.getCount();
            if (!rest.isEmpty()) ItemHandlerHelper.insertItemStacked(npc.bag(), rest, false);
        }
        return moved > 0 ? 1 : 0;
    }
}
