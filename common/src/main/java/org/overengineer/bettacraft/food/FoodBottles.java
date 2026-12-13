package org.overengineer.bettacraft.food;

import java.util.ArrayList;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Containers;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import org.overengineer.bettacraft.equipment.CabinetBlockEntity;
import org.overengineer.bettacraft.platform.Platform;
import org.overengineer.bettacraft.platform.item.IItemHandler;
import org.overengineer.bettacraft.platform.item.ItemHandlerHelper;
import org.overengineer.bettacraft.tank.TankBlockEntity;
import org.overengineer.bettacraft.tank.TankEquipment;

/**
 * M79.9: the empty glass a bottled or jarred food leaves behind (infusoria, artemia nauplii, mosquito larvae, daphnia ...: the
 * item's crafting remainder). By hand the bottle goes into the player's inventory (dropped when it is full); a feeder or the
 * hired aquarist puts it into a container below the feeder (the cabinets under its tank) or at the workplace, and drops it
 * when there is no room. Before, every way of feeding but the tank's own right-click let the glass vanish.
 */
public final class FoodBottles {
    private FoodBottles() {}

    /** The empty containers {@code n} items of this food leave (EMPTY for none). Ask before the stack shrinks. */
    public static ItemStack empties(ItemStack food, int n) {
        if (food.isEmpty() || n <= 0) return ItemStack.EMPTY;
        ItemStack r = Platform.get().craftingRemainder(food);
        return r.isEmpty() ? ItemStack.EMPTY : r.copyWithCount(r.getCount() * n);
    }

    /** One item of {@code stack} used by hand: it shrinks and its bottle goes to the player (nothing changes in creative mode). */
    public static void useByHand(Player player, ItemStack stack) {
        if (player.getAbilities().instabuild) return;
        ItemStack e = empties(stack, 1);
        stack.shrink(1);
        give(player, e);
    }

    /**
     * M79.9: takes one empty glass bottle from the player (the hands first, then the inventory) for food he catches by hand
     * (daphnia that come up with swamp water, mosquito larvae in mud); true when there was one. In creative mode none is needed.
     */
    public static boolean takeEmptyBottle(Player player) {
        if (player.getAbilities().instabuild) return true;
        for (ItemStack hand : new ItemStack[]{player.getMainHandItem(), player.getOffhandItem()}) {
            if (hand.is(net.minecraft.world.item.Items.GLASS_BOTTLE)) {
                hand.shrink(1);
                return true;
            }
        }
        var inv = player.getInventory();
        for (int i = 0; i < inv.getContainerSize(); i++) {
            ItemStack s = inv.getItem(i);
            if (s.is(net.minecraft.world.item.Items.GLASS_BOTTLE)) {
                s.shrink(1);
                inv.setChanged();
                return true;
            }
        }
        return false;
    }

    /** Whether this food comes in a glass bottle (its crafting remainder): it needs an empty one where it comes into being. */
    public static boolean bottled(ItemStack food) {
        return !food.isEmpty() && Platform.get().craftingRemainder(food).is(net.minecraft.world.item.Items.GLASS_BOTTLE);
    }

    /** Into the player's inventory, dropped at his feet when it is full. */
    public static void give(Player player, ItemStack empties) {
        if (!empties.isEmpty() && !player.getInventory().add(empties)) player.drop(empties, false, net.minecraft.util.Prediction.SERVER_ONLY);
    }

    /** Into the containers in this order (where there is room), the rest dropped on top of {@code at}. */
    public static void store(ServerLevel level, BlockPos at, ItemStack empties, List<IItemHandler> into) {
        if (empties.isEmpty()) return;
        ItemStack rest = empties;
        for (IItemHandler h : into) {
            if (rest.isEmpty()) return;
            rest = ItemHandlerHelper.insertItemStacked(h, rest, false);
        }
        if (!rest.isEmpty()) Containers.dropItemStack(level, at.getX() + 0.5, at.getY() + 1.05, at.getZ() + 0.5, rest);
    }

    /**
     * A machine's food slots that remember the bottles of what is taken out of them for real (simulated extractions do not count):
     * the feeder hands this to every feeding (its own slots, the cabinets' storage, the land food and foreign food of the
     * terrarium animals) and puts the bottles away once at the end with {@link #store}.
     */
    public static final class Collecting implements IItemHandler {
        private final IItemHandler inner;
        private final List<ItemStack> empties;

        public Collecting(IItemHandler inner, List<ItemStack> empties) {
            this.inner = inner;
            this.empties = empties;
        }

        @Override
        public int getSlots() {
            return inner.getSlots();
        }

        @Override
        public ItemStack getStackInSlot(int slot) {
            return inner.getStackInSlot(slot);
        }

        @Override
        public ItemStack insertItem(int slot, ItemStack stack, boolean simulate) {
            return inner.insertItem(slot, stack, simulate);
        }

        @Override
        public ItemStack extractItem(int slot, int amount, boolean simulate) {
            ItemStack got = inner.extractItem(slot, amount, simulate);
            if (!simulate && !got.isEmpty()) {
                ItemStack e = empties(got, got.getCount());
                if (!e.isEmpty()) empties.add(e);
            }
            return got;
        }

        @Override
        public int getSlotLimit(int slot) {
            return inner.getSlotLimit(slot);
        }

        @Override
        public boolean isItemValid(int slot, ItemStack stack) {
            return inner.isItemValid(slot, stack);
        }
    }

    /** {@link #store} for each stack of the list (the bottles a {@link Collecting} handler gathered); the list is emptied. */
    public static void storeAll(ServerLevel level, BlockPos at, List<ItemStack> empties, List<IItemHandler> into) {
        for (ItemStack e : empties) store(level, at, e, into);
        empties.clear();
    }

    /**
     * Where a feeder puts its empty bottles: the storage of the cabinets under the tank it feeds (where it also takes food from),
     * without a tank the container right below it.
     */
    public static List<IItemHandler> shelvesOf(ServerLevel level, BlockPos feeder, @Nullable TankBlockEntity tank) {
        List<IItemHandler> out = new ArrayList<>();
        if (tank != null) {
            for (CabinetBlockEntity cab : TankEquipment.cabinets(level, tank)) out.add(cab.storage());
        } else {
            IItemHandler below = Platform.get().itemHandler(level, feeder.below(), Direction.UP);
            if (below != null) out.add(below);
        }
        return out;
    }
}
