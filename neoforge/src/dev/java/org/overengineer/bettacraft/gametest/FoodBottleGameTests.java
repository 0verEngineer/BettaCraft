package org.overengineer.bettacraft.gametest;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestAssertException;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import org.overengineer.bettacraft.BettaCraft;
import org.overengineer.bettacraft.equipment.CabinetBlock;
import org.overengineer.bettacraft.equipment.CabinetBlockEntity;
import org.overengineer.bettacraft.equipment.FeederBlockEntity;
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
        if (!ok) throw new GameTestAssertException(what);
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
            sp.moveTo(h.absoluteVec(new Vec3(2, 1, 6)));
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
            for (int i = 0; i < sp.getInventory().items.size(); i++) {
                if (i != sp.getInventory().selected) sp.getInventory().items.set(i, new ItemStack(Items.STONE, 64));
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
        if (!(level.getBlockEntity(h.absolutePos(new BlockPos(1, 4, 1))) instanceof FeederBlockEntity feeder)) throw new GameTestAssertException("no feeder");
        feeder.items().setStackInSlot(0, new ItemStack(ModItems.MOSQUITO_LARVAE.get(), 8));
        int used = feeder.feedNow(level, c);
        check(used > 0, "the feeder fed larvae");
        int stored = 0;
        for (int x = 1; x <= 2; x++) {
            for (int z = 1; z <= 2; z++) {
                if (!(level.getBlockEntity(h.absolutePos(new BlockPos(x, 1, z))) instanceof CabinetBlockEntity cab)) throw new GameTestAssertException("no cabinet");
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
}
