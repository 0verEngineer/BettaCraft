package org.overengineer.bettacraft.gametest;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Predicate;
import net.minecraft.core.BlockPos;
import org.overengineer.bettacraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestAssertException;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.animal.fish.AbstractFish;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import org.overengineer.bettacraft.gametest.framework.GameTestHolder;
import org.overengineer.bettacraft.gametest.framework.PrefixGameTestTemplate;
import org.overengineer.bettacraft.BettaCraft;
import org.overengineer.bettacraft.big.BigAnimals;
import org.overengineer.bettacraft.big.TransportTubItem;
import org.overengineer.bettacraft.containers.CatchGuard;
import org.overengineer.bettacraft.critters.NetCatching;
import org.overengineer.bettacraft.entity.betta.FishBagItem;
import org.overengineer.bettacraft.entity.tankmate.TankmateEntity;
import org.overengineer.bettacraft.pond.PondActions;
import org.overengineer.bettacraft.pond.PondPumpBlockEntity;
import org.overengineer.bettacraft.registry.ModItems;
import org.overengineer.bettacraft.tank.TankBlockEntity;
import org.overengineer.bettacraft.tank.TankInhabitants;
import org.overengineer.bettacraft.tankmates.TankmateGenes;
import org.overengineer.bettacraft.tankmates.TankmateItems;
import org.overengineer.bettacraft.tankmates.TankmateSpecies;

/**
 * M72 item 8: catching never loses a container or an animal. Every pond fish and a few others are caught by a click with the
 * fish bag, the water bucket, the large net and the transport tub ({@code Player#interactOn}, the whole path of a real click:
 * the interaction events, the animal's own interaction, the item's), in open water, in a pond and in a tank, in survival and
 * creative, with one empty container and a stack, in the main and the off hand and with a full inventory; the pond menu takes
 * them out into bag, bucket and tub, the aquarium net's catch goes into an empty bag. After every catch: the animal is gone
 * only when exactly one more filled container of its kind is in the inventory or dropped at the player, survival used up one
 * empty container (creative none), and an animal that is not caught leaves everything as it was.
 * <p>
 * The bug found: the last empty fish bag (and the mob jar) put the filled one into the hand and used the empty one up; vanilla's
 * {@code Player#interactOn} then saw the empty stack it had handed over and emptied the hand: bag and fish were gone.
 */
@GameTestHolder(BettaCraft.MOD_ID)
@PrefixGameTestTemplate(false)
public final class CatchingGameTests {
    private static final String EMPTY = "empty_32x10x32";
    private static final String BATCH = "bettacraft_m72_catching";

    private CatchingGameTests() {}

    /** The nine pond fish and a selection of the others (small and big, fresh and salt water). */
    private static List<TankmateSpecies> species() {
        List<TankmateSpecies> out = new ArrayList<>();
        for (TankmateSpecies s : TankmateSpecies.values()) if (s.pondFish()) out.add(s);
        check(out.size() == 9, "nine pond fish: " + out);
        out.addAll(List.of(TankmateSpecies.NEON_TETRA, TankmateSpecies.GUPPY, TankmateSpecies.ZEBRA_DANIO, TankmateSpecies.OCELLARIS_CLOWNFISH,
                TankmateSpecies.PANGASIUS));
        return out;
    }

    private enum Place { WORLD, POND, TANK }

    /** One way of holding the container: survival or creative, how many, which hand, a full inventory. */
    private record Way(String name, boolean creative, int count, InteractionHand hand, boolean full) {}

    private static final List<Way> WAYS = List.of(
            new Way("survival, one, main hand", false, 1, InteractionHand.MAIN_HAND, false),
            new Way("survival, one, off hand", false, 1, InteractionHand.OFF_HAND, false),
            new Way("survival, a stack, main hand", false, 4, InteractionHand.MAIN_HAND, false),
            new Way("survival, a stack, off hand, full inventory", false, 4, InteractionHand.OFF_HAND, true),
            new Way("survival, a stack, main hand, full inventory", false, 4, InteractionHand.MAIN_HAND, true),
            new Way("survival, one, main hand, full inventory", false, 1, InteractionHand.MAIN_HAND, true),
            new Way("creative, one, main hand", true, 1, InteractionHand.MAIN_HAND, false),
            new Way("creative, one, main hand, full inventory", true, 1, InteractionHand.MAIN_HAND, true));

    private static void check(boolean ok, String what) {
        if (!ok) throw new org.overengineer.bettacraft.gametest.framework.GameTestFailure(what);
    }

    private static ServerPlayer player(GameTestHelper h) {
        ServerPlayer sp = MockPlayers.serverPlayer(h, true);
        sp.gameMode.changeGameModeForPlayer(GameType.SURVIVAL);
        return sp;
    }

    private static void prepare(GameTestHelper h, ServerPlayer sp, Way w, ItemStack container, BlockPos at) {
        sp.gameMode.changeGameModeForPlayer(w.creative() ? GameType.CREATIVE : GameType.SURVIVAL);
        sp.getInventory().clearContent();
        sp.getInventory().setSelectedSlot(0);
        CatchGuard.reset(sp);
        sp.getCooldowns().removeCooldown(sp.getCooldowns().getCooldownGroup(container));
        sp.getCooldowns().removeCooldown(sp.getCooldowns().getCooldownGroup(new net.minecraft.world.item.ItemStack(ModItems.LARGE_NET.get())));
        BlockPos p = h.absolutePos(at);
        sp.teleportTo(h.getLevel(), p.getX() + 0.5, p.getY() + 2, p.getZ() + 0.5, java.util.Set.of(), 0F, 0F, false);
        if (w.full()) for (int i = 0; i < sp.getInventory().getContainerSize(); i++) sp.getInventory().setItem(i, new ItemStack(Items.COBBLESTONE, 64));
        sp.setItemInHand(w.hand(), container.copyWithCount(w.count()));
        clearDrops(h);
    }

    private static void clearDrops(GameTestHelper h) {
        for (ItemEntity e : h.getLevel().getEntitiesOfClass(ItemEntity.class, area(h))) e.discard();
    }

    private static AABB area(GameTestHelper h) {
        return new AABB(net.minecraft.world.phys.Vec3.atCenterOf(h.absolutePos(new BlockPos(-4, -2, -4))), net.minecraft.world.phys.Vec3.atCenterOf(h.absolutePos(new BlockPos(36, 14, 36))));
    }

    /** Every stack the player has (inventory, both hands, armour) and every item dropped near the test. */
    private static List<ItemStack> everything(GameTestHelper h, ServerPlayer sp) {
        List<ItemStack> out = new ArrayList<>();
        for (int i = 0; i < sp.getInventory().getContainerSize(); i++) out.add(sp.getInventory().getItem(i));
        for (ItemEntity e : h.getLevel().getEntitiesOfClass(ItemEntity.class, area(h))) if (e.isAlive()) out.add(e.getItem());
        return out;
    }

    private static int count(List<ItemStack> stacks, Predicate<ItemStack> p) {
        int n = 0;
        for (ItemStack s : stacks) if (!s.isEmpty() && p.test(s)) n += s.getCount();
        return n;
    }

    /**
     * The check of one catch: {@code empty} the empty containers of the tool, the animal of {@code type} gone only into one
     * new filled container; returns whether it was caught.
     */
    private static boolean caughtSafely(GameTestHelper h, ServerPlayer sp, Entity fish, EntityType<?> type, Predicate<ItemStack> empty,
                                        int emptyBefore, int filledBefore, boolean creative, String what) {
        List<ItemStack> all = everything(h, sp);
        int emptyAfter = count(all, empty), filledAfter = count(all, s -> TankInhabitants.containedType(s) == type);
        boolean gone = fish.isRemoved();
        if (gone) {
            check(filledAfter == filledBefore + 1, what + ": the animal is gone, but " + (filledAfter - filledBefore) + " filled containers came (hand "
                    + sp.getMainHandItem() + " / " + sp.getOffhandItem() + ")");
            if (creative) check(emptyAfter <= emptyBefore && emptyAfter >= emptyBefore - 1, what + ": creative: empty containers " + emptyBefore + " -> " + emptyAfter);
            else check(emptyAfter == emptyBefore - 1, what + ": one empty container used: " + emptyBefore + " -> " + emptyAfter);
        } else {
            check(filledAfter == filledBefore && emptyAfter == emptyBefore, what + ": not caught, but the containers changed: empty "
                    + emptyBefore + " -> " + emptyAfter + ", filled " + filledBefore + " -> " + filledAfter);
        }
        return gone;
    }

    /** The places: a pool of open water, a pond (basin with its pump) and a 3 x 2 x 3 tank. */
    private record Places(BlockPos pool, PondPumpBlockEntity pond, BlockPos pondAt, TankBlockEntity tank) {}

    private static Places places(GameTestHelper h) {
        // open water: a 6 x 6 pool, 3 deep
        for (int x = 1; x <= 8; x++)
            for (int z = 1; z <= 8; z++)
                for (int y = 1; y <= 4; y++) {
                    boolean wall = x == 1 || x == 8 || z == 1 || z == 8 || y == 1;
                    h.setBlock(new BlockPos(x, y, z), wall ? Blocks.STONE.defaultBlockState() : Blocks.WATER.defaultBlockState());
                }
        PondGameTests.Basin b = PondGameTests.basin(h, 14, 3, 8, 8, 3);
        PondPumpBlockEntity pump = PondGameTests.pump(h, b.pump());
        pump.rescan(h.getLevel());
        TankBlockEntity tank = InteriorGameTests.tank(h, 25, 1, 25, 3, 2, 3, 0);
        org.overengineer.bettacraft.tank.TankInteractions.changeWater(h.getLevel(), tank, tank.getTank().capacityMb());
        return new Places(new BlockPos(4, 3, 4), pump, new BlockPos(18, 3, 7), tank);
    }

    private static TankmateEntity fish(GameTestHelper h, TankmateSpecies s, BlockPos rel) {
        TankmateEntity m = PondGameTests.mate(h, rel, s, true);
        m.setNoAi(true);
        return m;
    }

    /** A fish of {@code s} at the place (in the tank: put in by a filled bag, as a player does). */
    private static Entity at(GameTestHelper h, ServerPlayer sp, Places pl, Place place, TankmateSpecies s) {
        return switch (place) {
            case WORLD -> fish(h, s, pl.pool());
            case POND -> fish(h, s, pl.pondAt());
            case TANK -> {
                TankmateEntity f = fish(h, s, pl.pool());
                ItemStack bag = FishBagItem.fillWith(f);
                f.discard();
                yield GenerationsGameTests.putIn(h, sp, pl.tank(), bag);
            }
        };
    }

    private static boolean fitsTank(TankmateSpecies s) {
        return !s.isLarge() && !s.marine() && s != TankmateSpecies.GARIBALDI;
    }

    /** One click on the fish with the container held the given way; true when it was caught. */
    private static boolean click(GameTestHelper h, ServerPlayer sp, Entity fish, Way w, ItemStack container, Predicate<ItemStack> empty, String what) {
        List<ItemStack> before = everything(h, sp);
        int e0 = count(before, empty), f0 = count(before, s -> TankInhabitants.containedType(s) == fish.getType());
        if (w.hand() == InteractionHand.OFF_HAND) sp.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        sp.interactOn(fish, w.hand(), net.minecraft.world.phys.Vec3.ZERO);
        return caughtSafely(h, sp, fish, fish.getType(), empty, e0, f0, w.creative(), what);
    }

    private static void done(GameTestHelper h, Entity fish) {
        if (!fish.isRemoved()) fish.discard();
        clearDrops(h);
    }

    // ------------------------------------------------------------------ the tools

    private static final Predicate<ItemStack> EMPTY_BAG = s -> s.getItem() instanceof FishBagItem && !FishBagItem.isFilled(s);
    private static final Predicate<ItemStack> WATER_BUCKET = s -> s.is(Items.WATER_BUCKET);
    private static final Predicate<ItemStack> EMPTY_TUB = s -> s.getItem() instanceof TransportTubItem && !TransportTubItem.isFilled(s);

    /** The fish bag on every fish, everywhere, every way: a small one goes in and nothing is lost; a big one stays out. */
    @GameTest(template = EMPTY, batch = BATCH, timeoutTicks = 200)
    public static void theFishBagNeverLosesABagOrAFish(GameTestHelper h) {
        ServerPlayer sp = player(h);
        try {
            Places pl = places(h);
            int caught = 0;
            for (TankmateSpecies s : species()) {
                for (Place place : Place.values()) {
                    if (place == Place.TANK && !fitsTank(s)) continue;
                    for (Way w : WAYS) {
                        Entity fish = at(h, sp, pl, place, s);
                        prepare(h, sp, w, new ItemStack(ModItems.FISH_BAG.get()), place == Place.POND ? pl.pondAt() : pl.pool());
                        String what = s.id() + " " + place + " " + w.name();
                        boolean in = click(h, sp, fish, w, new ItemStack(ModItems.FISH_BAG.get()), EMPTY_BAG, what);
                        check(in == !BigAnimals.isBig(fish), what + ": " + (in ? "a big fish went into the bag" : "the bag did not catch it"));
                        if (in) caught++;
                        done(h, fish);
                    }
                }
            }
            // a betta too (its own entity and bag data)
            for (Way w : WAYS) {
                Entity b = PondGameTests.betta(h, new BlockPos(4, 3, 4), true, 7L);
                prepare(h, sp, w, new ItemStack(ModItems.FISH_BAG.get()), new BlockPos(4, 3, 4));
                check(click(h, sp, b, w, new ItemStack(ModItems.FISH_BAG.get()), EMPTY_BAG, "betta " + w.name()), "betta " + w.name() + ": not caught");
                done(h, b);
            }
            org.slf4j.LoggerFactory.getLogger("bettacraft/gametest").info("M72: the fish bag caught {} fish, nothing lost", caught);
        } finally {
            sp.level().getServer().getPlayerList().remove(sp);
        }
        h.succeed();
    }

    /** The mob jar (same swap as the fish bag): a weak zombie into the last jar, the full jar stays in the hand. */
    @GameTest(template = EMPTY, batch = BATCH, timeoutTicks = 100)
    public static void theMobJarNeverLosesAJarOrAMob(GameTestHelper h) {
        ServerPlayer sp = player(h);
        try {
            Predicate<ItemStack> emptyJar = st -> st.getItem() instanceof org.overengineer.bettacraft.mobs.MobJarItem
                    && org.overengineer.bettacraft.mobs.MobJarItem.containedType(st) == null;
            for (Way w : WAYS) {
                var z = h.spawn(net.minecraft.world.entity.EntityTypes.ZOMBIE, new BlockPos(12, 2, 12));
                z.setNoAi(true);
                z.setHealth(4F);
                prepare(h, sp, w, new ItemStack(ModItems.MOB_JAR.get()), new BlockPos(12, 2, 12));
                check(click(h, sp, z, w, new ItemStack(ModItems.MOB_JAR.get()), emptyJar, "zombie " + w.name()), "zombie " + w.name() + ": not caught");
                done(h, z);
            }
        } finally {
            sp.level().getServer().getPlayerList().remove(sp);
        }
        h.succeed();
    }

    /** The water bucket (vanilla bucket pick-up of the fish): the small ones go into their bucket, the big ones refuse it. */
    @GameTest(template = EMPTY, batch = BATCH, timeoutTicks = 200)
    public static void theWaterBucketNeverLosesABucketOrAFish(GameTestHelper h) {
        ServerPlayer sp = player(h);
        try {
            Places pl = places(h);
            for (TankmateSpecies s : species()) {
                for (Place place : Place.values()) {
                    if (place == Place.TANK && !fitsTank(s)) continue;
                    for (Way w : WAYS) {
                        if (w.count() > 1) continue; // buckets do not stack
                        // vanilla's bucket pick-up in creative puts the fish bucket into the inventory, which deletes what does
                        // not fit (a cod is lost the same way): left as vanilla does it (M72 decision)
                        if (w.creative() && w.full()) continue;
                        Entity fish = at(h, sp, pl, place, s);
                        prepare(h, sp, w, new ItemStack(Items.WATER_BUCKET), place == Place.POND ? pl.pondAt() : pl.pool());
                        String what = s.id() + " " + place + " " + w.name();
                        // a reef fish needs sea water: the plain bucket leaves it (checked as "not caught, nothing changed")
                        boolean in = click(h, sp, fish, w, new ItemStack(Items.WATER_BUCKET), WATER_BUCKET, what);
                        boolean expected = !BigAnimals.isBig(fish) && !s.marine();
                        check(in == expected, what + ": " + (in ? "went into the bucket" : "the bucket did not catch it"));
                        done(h, fish);
                    }
                }
            }
            // a vanilla cod into a vanilla bucket, both hands
            for (Way w : WAYS) {
                if (w.count() > 1 || w.creative() && w.full()) continue;
                Entity cod = net.minecraft.world.entity.EntityTypes.COD.spawn(h.getLevel(), h.absolutePos(new BlockPos(4, 3, 4)), net.minecraft.world.entity.EntitySpawnReason.SPAWN_ITEM_USE);
                prepare(h, sp, w, new ItemStack(Items.WATER_BUCKET), new BlockPos(4, 3, 4));
                check(click(h, sp, cod, w, new ItemStack(Items.WATER_BUCKET), WATER_BUCKET, "cod " + w.name()), "cod " + w.name() + ": not caught");
                done(h, cod);
            }
        } finally {
            sp.level().getServer().getPlayerList().remove(sp);
        }
        h.succeed();
    }

    /** The large net with an empty tub in the inventory catches a big fish into the tub (wild ones too); small fish stay out. */
    @GameTest(template = EMPTY, batch = BATCH, timeoutTicks = 200)
    public static void theLargeNetNeverLosesATubOrAFish(GameTestHelper h) {
        ServerPlayer sp = player(h);
        try {
            Places pl = places(h);
            for (TankmateSpecies s : species()) {
                for (Place place : List.of(Place.WORLD, Place.POND)) {
                    for (Way w : WAYS) {
                        if (w.count() > 1) continue; // the net does not stack
                        Entity fish = at(h, sp, pl, place, s);
                        prepare(h, sp, w, new ItemStack(ModItems.LARGE_NET.get()), place == Place.POND ? pl.pondAt() : pl.pool());
                        // the tub in the inventory (with a full inventory in the place of one stack)
                        sp.getInventory().setItem(w.full() ? 5 : 1, new ItemStack(ModItems.TRANSPORT_TUB.get()));
                        String what = s.id() + " " + place + " " + w.name() + " (large net)";
                        boolean in = click(h, sp, fish, w, new ItemStack(ModItems.TRANSPORT_TUB.get()), EMPTY_TUB, what);
                        check(in == BigAnimals.isBig(fish), what + ": " + (in ? "a small fish went into the tub" : "the net did not catch it"));
                        check(sp.getItemInHand(w.hand()).is(ModItems.LARGE_NET.get()), what + ": the net is still in the hand");
                        done(h, fish);
                    }
                }
            }
        } finally {
            sp.level().getServer().getPlayerList().remove(sp);
        }
        h.succeed();
    }

    /** The transport tub in the hand on a big fish that was caught once (a wild one needs the large net first). */
    @GameTest(template = EMPTY, batch = BATCH, timeoutTicks = 200)
    public static void theTransportTubNeverLosesATubOrAFish(GameTestHelper h) {
        ServerPlayer sp = player(h);
        try {
            Places pl = places(h);
            for (TankmateSpecies s : species()) {
                for (Place place : List.of(Place.WORLD, Place.POND)) {
                    for (Way w : WAYS) {
                        if (w.count() > 1) continue; // tubs do not stack
                        Entity fish = at(h, sp, pl, place, s);
                        if (fish instanceof AbstractFish f) f.setFromBucket(true); // caught once
                        prepare(h, sp, w, new ItemStack(ModItems.TRANSPORT_TUB.get()), place == Place.POND ? pl.pondAt() : pl.pool());
                        String what = s.id() + " " + place + " " + w.name() + " (tub)";
                        boolean in = click(h, sp, fish, w, new ItemStack(ModItems.TRANSPORT_TUB.get()), EMPTY_TUB, what);
                        check(in == BigAnimals.isBig(fish), what + ": " + (in ? "a small fish went into the tub" : "the tub did not take it"));
                        done(h, fish);
                    }
                }
            }
            // a wild one: the tub refuses it, nothing changes
            Entity wild = fish(h, TankmateSpecies.KOI, new BlockPos(4, 3, 4));
            Way w = WAYS.getFirst();
            prepare(h, sp, w, new ItemStack(ModItems.TRANSPORT_TUB.get()), new BlockPos(4, 3, 4));
            check(!click(h, sp, wild, w, new ItemStack(ModItems.TRANSPORT_TUB.get()), EMPTY_TUB, "wild koi (tub)") || !((TankmateEntity) wild).isWild(),
                    "a wild koi went into the tub without the net");
            done(h, wild);
        } finally {
            sp.level().getServer().getPlayerList().remove(sp);
        }
        h.succeed();
    }

    /** The pond menu's take-out into a bag, a bucket or (big fish) a tub, every way of holding them. */
    @GameTest(template = EMPTY, batch = BATCH, timeoutTicks = 200)
    public static void thePondMenuNeverLosesAContainerOrAFish(GameTestHelper h) {
        ServerPlayer sp = player(h);
        try {
            Places pl = places(h);
            for (TankmateSpecies s : species()) {
                for (int kind = 0; kind < 2; kind++) {
                    boolean bag = kind == 0;
                    for (Way w : WAYS) {
                        if (w.hand() == InteractionHand.OFF_HAND) continue; // the menu looks through the whole inventory
                        TankmateEntity fish = fish(h, s, pl.pondAt());
                        boolean big = BigAnimals.isBig(fish);
                        ItemStack container = big ? new ItemStack(ModItems.TRANSPORT_TUB.get()) : bag ? new ItemStack(ModItems.FISH_BAG.get()) : new ItemStack(Items.BUCKET);
                        Predicate<ItemStack> empty = big ? EMPTY_TUB : bag ? EMPTY_BAG : st -> st.is(Items.BUCKET);
                        int n = container.getMaxStackSize() > 1 ? w.count() : 1;
                        prepare(h, sp, new Way(w.name(), w.creative(), n, w.hand(), w.full()), container, pl.pondAt());
                        pl.pond().rescan(h.getLevel());
                        String what = s.id() + " pond menu " + (big ? "tub" : bag ? "bag" : "bucket") + " " + w.name();
                        List<ItemStack> before = everything(h, sp);
                        int e0 = count(before, empty), f0 = count(before, st -> TankInhabitants.containedType(st) == fish.getType());
                        Component err = PondActions.takeOut(sp, pl.pond(), fish.getUUID(), bag);
                        boolean in = caughtSafely(h, sp, fish, fish.getType(), empty, e0, f0, w.creative(), what);
                        check(in == (err == null), what + ": taken out " + in + " but the answer was " + (err == null ? "done" : err.getString()));
                        check(in, what + ": not taken out: " + (err == null ? "?" : err.getString()));
                        done(h, fish);
                    }
                }
            }
        } finally {
            sp.level().getServer().getPlayerList().remove(sp);
        }
        h.succeed();
    }

    /** The aquarium net's catch (a group of fish) goes into an empty fish bag, or is dropped with a full inventory. */
    @GameTest(template = EMPTY, batch = BATCH, timeoutTicks = 200)
    public static void theAquariumNetsCatchNeverLosesABag(GameTestHelper h) {
        ServerPlayer sp = player(h);
        try {
            var rnd = NetCatching.random(h.getLevel());
            for (TankmateSpecies s : species()) {
                if (s.isLarge()) continue; // the large net's table
                for (Way w : WAYS) {
                    prepare(h, sp, w, new ItemStack(ModItems.FISH_BAG.get()), new BlockPos(4, 3, 4));
                    ItemStack catchBag = TankmateItems.groupBag(s, 2, () -> TankmateGenes.wild(s), rnd, false);
                    String what = s.id() + " aquarium net " + w.name();
                    List<ItemStack> before = everything(h, sp);
                    int e0 = count(before, EMPTY_BAG), f0 = count(before, st -> TankmateItems.bagSpecies(st) == s);
                    NetCatching.give(sp, catchBag, Component.literal(s.id()));
                    List<ItemStack> after = everything(h, sp);
                    int e1 = count(after, EMPTY_BAG), f1 = count(after, st -> TankmateItems.bagSpecies(st) == s);
                    check(f1 == f0 + 1, what + ": the catch is not in a bag: " + f0 + " -> " + f1);
                    check(w.creative() ? e1 == e0 : e1 == e0 - 1, what + ": empty bags " + e0 + " -> " + e1);
                    clearDrops(h);
                }
            }
            // without an empty bag the catch gets away (it never was an animal in the world): nothing changes
            prepare(h, sp, WAYS.getFirst(), new ItemStack(Items.COBBLESTONE), new BlockPos(4, 3, 4));
            NetCatching.give(sp, TankmateItems.groupBag(TankmateSpecies.GOLDEN_ORFE, 1, () -> TankmateGenes.wild(TankmateSpecies.GOLDEN_ORFE), rnd, false),
                    Component.literal("orfe"));
            check(count(everything(h, sp), st -> TankmateItems.bagSpecies(st) != null) == 0, "no bag, no catch");
        } finally {
            sp.level().getServer().getPlayerList().remove(sp);
        }
        h.succeed();
    }
}
