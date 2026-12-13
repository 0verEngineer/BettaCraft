package org.overengineer.bettacraft.gametest;

import java.util.Optional;
import org.overengineer.bettacraft.gametest.framework.GameTest;
import org.overengineer.bettacraft.gametest.framework.GameTestFailure;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;
import org.overengineer.bettacraft.gametest.framework.GameTestHolder;
import org.overengineer.bettacraft.gametest.framework.PrefixGameTestTemplate;
import org.overengineer.bettacraft.BettaCraft;
import org.overengineer.bettacraft.critters.Critter;
import org.overengineer.bettacraft.critters.CritterGenes;
import org.overengineer.bettacraft.critters.CritterSpecies;
import org.overengineer.bettacraft.critters.TankCritters;
import org.overengineer.bettacraft.entity.betta.BettaEntity;
import org.overengineer.bettacraft.network.TankActionPayload;
import org.overengineer.bettacraft.registry.ModItems;
import org.overengineer.bettacraft.tank.LastWater;
import org.overengineer.bettacraft.tank.TankBlockEntity;
import org.overengineer.bettacraft.tank.menu.TankActions;
import org.overengineer.bettacraft.tank.menu.TankMenu;

/**
 * M79.6: an empty bucket that would take the last water of a tank out with an animal while other animals stay asks first
 * ({@link LastWater}). Through the player's path: the take-out buttons of the tank menu ({@link TankActions}), unconfirmed
 * and confirmed (the flag the client's question sends).
 */
@GameTestHolder(BettaCraft.MOD_ID)
@PrefixGameTestTemplate(false)
public final class LastWaterGameTests {
    private static final String EMPTY = "empty_32x10x32";

    private LastWaterGameTests() {}

    private static void check(boolean ok, String what) {
        if (!ok) throw new GameTestFailure(what);
    }

    /** A player at the tank with its menu open and only {@code container} in the inventory. */
    private static TankMenu menu(GameTestHelper h, ServerPlayer sp, TankBlockEntity c, ItemStack container) {
        Vec3 at = Vec3.atBottomCenterOf(c.getBlockPos().west());
        sp.teleportTo(h.getLevel(), at.x, at.y, at.z, java.util.Set.of(), 0, 0, false);
        TankMenu menu = new TankMenu(1234, sp.getInventory(), c);
        sp.containerMenu = menu;
        sp.setGameMode(net.minecraft.world.level.GameType.SURVIVAL); // creative keeps the empty bucket
        sp.getInventory().clearContent();
        sp.getInventory().setItem(0, container);
        return menu;
    }

    private static void takeOut(ServerPlayer sp, TankMenu menu, Entity e, boolean confirmed) {
        TankActions.handle(sp, new TankActionPayload(menu.containerId, TankActions.TAKE_OUT | (confirmed ? TankActions.CONFIRMED : 0), 0, "",
                Optional.of(e.getUUID())));
    }

    private static boolean inside(TankBlockEntity c, Entity e) {
        return e.isAlive() && c.getTank().inhabitants().contains(e.getUUID());
    }

    private static int count(ServerPlayer sp, net.minecraft.world.item.Item item) {
        int n = 0;
        for (ItemStack s : sp.getInventory().getNonEquipmentItems()) if (s.is(item)) n += s.getCount();
        return n;
    }

    /** The rule itself: only a take-out that leaves no water with animals still inside asks. */
    @GameTest(template = EMPTY, timeoutTicks = 40)
    public static void lastWaterRule(GameTestHelper h) {
        check(LastWater.warns(1000, 1000, 1), "the last bucket with one animal left asks");
        check(!LastWater.warns(1000, 1000, 0), "the last animal goes without a question");
        check(!LastWater.warns(2000, 1000, 3), "water left: no question");
        check(!LastWater.warns(1000, 0, 3), "a bucket of water takes no tank water");
        check(LastWater.warns(100, 100, 2), "the last water in a fish bag asks too");
        h.succeed();
    }

    /** Two bettas in a one-block tank: the empty bucket asks, takes nothing; confirmed it takes the betta and the water. */
    @GameTest(template = EMPTY, timeoutTicks = 100)
    public static void emptyBucketAsksBeforeTheLastWater(GameTestHelper h) {
        TankBlockEntity c = CritterGameTests.tank(h, 2, 1, 2, 1, 1, 1, 1000);
        ServerPlayer sp = MockPlayers.serverPlayer(h, true);
        try {
            BettaEntity a = LiveFoodGameTests.betta(h, c, false, 11), b = LiveFoodGameTests.betta(h, c, true, 12);
            c.getTank().setOwner(sp.getUUID());
            TankMenu menu = menu(h, sp, c, new ItemStack(Items.BUCKET));
            check(c.getTank().waterMb() == 1000, "one bucket of water: " + c.getTank().waterMb());
            takeOut(sp, menu, a, false);
            check(inside(c, a) && inside(c, b), "the question comes first: nothing taken");
            check(c.getTank().waterMb() == 1000, "no water taken: " + c.getTank().waterMb());
            check(count(sp, Items.BUCKET) == 1 && count(sp, ModItems.BETTA_BUCKET.get()) == 0, "the empty bucket stays empty");
            check(LastWater.takeQuestion(sp) == null, "the menu took the question to the client");
            takeOut(sp, menu, a, true);
            check(!inside(c, a) && inside(c, b), "confirmed: the betta comes out, the other stays");
            check(c.getTank().waterMb() == 0, "with the last water: " + c.getTank().waterMb());
            check(count(sp, ModItems.BETTA_BUCKET.get()) == 1 && count(sp, Items.BUCKET) == 0, "a betta bucket instead of the empty one");
            h.succeed();
        } finally {
            sp.level().getServer().getPlayerList().remove(sp);
        }
    }

    /** No question: the last animal, water left over, or a bucket of water (no tank water). */
    @GameTest(template = EMPTY, timeoutTicks = 100)
    public static void noQuestionWithoutOthersOrWithWaterLeft(GameTestHelper h) {
        ServerPlayer sp = MockPlayers.serverPlayer(h, true);
        try {
            // the last animal
            TankBlockEntity one = CritterGameTests.tank(h, 2, 1, 2, 1, 1, 1, 1000);
            one.getTank().setOwner(sp.getUUID());
            BettaEntity alone = LiveFoodGameTests.betta(h, one, false, 21);
            takeOut(sp, menu(h, sp, one, new ItemStack(Items.BUCKET)), alone, false);
            check(!inside(one, alone) && one.getTank().waterMb() == 0, "the last animal goes with the last water at once");
            // water left over
            TankBlockEntity two = CritterGameTests.tank(h, 6, 1, 2, 1, 2, 1, 2000);
            two.getTank().setOwner(sp.getUUID());
            BettaEntity a = LiveFoodGameTests.betta(h, two, false, 22), b = LiveFoodGameTests.betta(h, two, true, 23);
            takeOut(sp, menu(h, sp, two, new ItemStack(Items.BUCKET)), a, false);
            check(!inside(two, a) && inside(two, b) && two.getTank().waterMb() == 1000, "a bucket of two: taken at once, 1000 mB left");
            // a bucket of water takes the betta without tank water
            TankBlockEntity three = CritterGameTests.tank(h, 10, 1, 2, 1, 1, 1, 1000);
            three.getTank().setOwner(sp.getUUID());
            BettaEntity x = LiveFoodGameTests.betta(h, three, false, 24), y = LiveFoodGameTests.betta(h, three, true, 25);
            takeOut(sp, menu(h, sp, three, new ItemStack(Items.WATER_BUCKET)), x, false);
            check(!inside(three, x) && inside(three, y) && three.getTank().waterMb() == 1000, "a water bucket: taken, the tank keeps its water");
            check(LastWater.takeQuestion(sp) == null, "no question pending");
            h.succeed();
        } finally {
            sp.level().getServer().getPlayerList().remove(sp);
        }
    }

    /** A shrimp taken with an empty bucket from the critter list asks too while a betta stays; confirmed it comes out. */
    @GameTest(template = EMPTY, timeoutTicks = 100)
    public static void critterBucketAsksBeforeTheLastWater(GameTestHelper h) {
        TankBlockEntity c = CritterGameTests.tank(h, 2, 1, 2, 1, 1, 1, 1000);
        ServerPlayer sp = MockPlayers.serverPlayer(h, true);
        try {
            c.getTank().setOwner(sp.getUUID());
            BettaEntity betta = LiveFoodGameTests.betta(h, c, false, 31);
            Critter k = TankCritters.add(h.getLevel(), c, CritterSpecies.NEOCARIDINA, CritterGenes.pure(0, 0.5F), true, CritterSpecies.NEOCARIDINA.juvenileDays() + 1);
            check(k != null, "a shrimp in the tank");
            TankMenu menu = menu(h, sp, c, new ItemStack(Items.BUCKET));
            TankActions.handle(sp, new TankActionPayload(menu.containerId, TankActions.TAKE_CRITTER_ONE, k.id, "bucket", Optional.empty()));
            check(c.getTank().critters().contains(k) && c.getTank().waterMb() == 1000, "asked first: the shrimp and the water stay");
            TankActions.handle(sp, new TankActionPayload(menu.containerId, TankActions.TAKE_CRITTER_ONE | TankActions.CONFIRMED, k.id, "bucket", Optional.empty()));
            check(!c.getTank().critters().contains(k) && c.getTank().waterMb() == 0, "confirmed: the shrimp comes out with the water");
            check(inside(c, betta), "the betta stays");
            check(count(sp, ModItems.CRITTER_BUCKET.get()) == 1, "a critter bucket");
            h.succeed();
        } finally {
            sp.level().getServer().getPlayerList().remove(sp);
        }
    }

    /**
     * A tank with only small animals (a snail, no entity) keeps its minimum fill: the empty bucket used on the tank (the
     * player's right-click) and a pipe or pump (the tank's fluid handler) stop there. Before, only entity inhabitants
     * counted and such a tank could be drained dry.
     */
    @GameTest(template = EMPTY, timeoutTicks = 100)
    public static void smallAnimalsAloneKeepTheMinimumFill(GameTestHelper h) {
        TankBlockEntity c = CritterGameTests.tank(h, 14, 1, 2, 1, 2, 1, 2000);
        ServerPlayer sp = MockPlayers.serverPlayer(h, true);
        try {
            c.getTank().setOwner(sp.getUUID());
            Critter k = TankCritters.add(h.getLevel(), c, CritterSpecies.ZEBRA_NERITE, CritterGenes.pure(0, 0.5F), true, CritterSpecies.ZEBRA_NERITE.juvenileDays() + 1);
            check(k != null && c.getTank().inhabitants().isEmpty(), "only a snail in the tank");
            check(org.overengineer.bettacraft.tank.TankInhabitants.needsWater(c.getTank()), "a snail needs the water");
            sp.setGameMode(net.minecraft.world.level.GameType.SURVIVAL);
            net.minecraft.core.BlockPos top = h.absolutePos(new net.minecraft.core.BlockPos(14, 2, 2));
            for (int i = 0; i < 2; i++) {
                sp.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, new ItemStack(Items.BUCKET));
                sp.gameMode.useItemOn(sp, h.getLevel(), sp.getMainHandItem(), net.minecraft.world.InteractionHand.MAIN_HAND,
                        new net.minecraft.world.phys.BlockHitResult(Vec3.atCenterOf(top).add(0, 0.5, 0), net.minecraft.core.Direction.UP, top, false));
            }
            check(c.getTank().waterMb() == 1000, "the second bucket would go below the minimum fill (a quarter): " + c.getTank().waterMb());
            check(sp.getMainHandItem().is(Items.BUCKET), "the second bucket stays empty");
            org.overengineer.bettacraft.platform.fluid.IFluidHandler f =
                    org.overengineer.bettacraft.platform.Platform.get().fluidHandler(h.getLevel(), top, net.minecraft.core.Direction.UP);
            check(f != null, "the tank has a fluid handler");
            org.overengineer.bettacraft.platform.fluid.FluidStack got = f.drain(1000, org.overengineer.bettacraft.platform.fluid.IFluidHandler.FluidAction.EXECUTE);
            check(got.getAmount() == 500 && c.getTank().waterMb() == 500, "a pipe takes down to the minimum fill (M79.9: a quarter): " + got.getAmount());
            got = f.drain(1000, org.overengineer.bettacraft.platform.fluid.IFluidHandler.FluidAction.EXECUTE);
            check(got.isEmpty() && c.getTank().waterMb() == 500, "and nothing below it: " + got.getAmount());
            check(c.getTank().critters().contains(k) && k.alive(), "the snail is still in water");
            // without the snail the tank may be emptied
            c.getTank().critters().clear();
            got = f.drain(1000, org.overengineer.bettacraft.platform.fluid.IFluidHandler.FluidAction.EXECUTE);
            check(got.getAmount() == 500 && c.getTank().waterMb() == 0, "an empty tank drains dry: " + got.getAmount());
            h.succeed();
        } finally {
            sp.level().getServer().getPlayerList().remove(sp);
        }
    }
}
