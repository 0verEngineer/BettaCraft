package org.overengineer.bettacraft.equipment;

import java.util.Objects;
import javax.annotation.Nullable;
import net.minecraft.core.NonNullList;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.ItemContainerContents;
import org.overengineer.bettacraft.registry.ModMenus;

/**
 * M49 part a: the window of the sump in a cabinet: its seven chambers (two heaters, the protein skimmer, two filter media, the
 * refugium with Chaetomorpha and its light) over the player inventory. The chambers live in the sump item of the cabinet
 * ({@link Sump#read}); this menu edits them in place, like the heaters of the filter in the cabinet menu.
 */
public class SumpMenu extends AbstractContainerMenu {
    public static final int INV_Y = 96, PLAYER0 = Sump.CHAMBERS;
    /** x, y of each chamber slot. */
    public static final int[][] POS = {{17, 22}, {35, 22}, {71, 22}, {17, 52}, {35, 52}, {107, 52}, {143, 52}};
    @Nullable
    private final CabinetBlockEntity cabinet;

    public SumpMenu(int id, Inventory inv, RegistryFriendlyByteBuf buf) {
        this(id, inv, null, new SimpleContainer(Sump.CHAMBERS));
        buf.readBlockPos();
    }

    public SumpMenu(int id, Inventory inv, CabinetBlockEntity cabinet) {
        this(id, inv, cabinet, null);
    }

    private SumpMenu(int id, Inventory inv, @Nullable CabinetBlockEntity cabinet, @Nullable Container client) {
        super(ModMenus.SUMP.get(), id);
        this.cabinet = cabinet;
        Container chambers = client != null ? client : new Chambers();
        for (int i = 0; i < Sump.CHAMBERS; i++) addSlot(new ChamberSlot(chambers, i, POS[i][0], POS[i][1]));
        for (int r = 0; r < 3; r++)
            for (int c = 0; c < 9; c++)
                addSlot(new Slot(inv, c + r * 9 + 9, 8 + c * 18, INV_Y + r * 18));
        for (int c = 0; c < 9; c++) addSlot(new Slot(inv, c, 8 + c * 18, INV_Y + 58));
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        Slot slot = slots.get(index);
        if (!slot.hasItem()) return ItemStack.EMPTY;
        ItemStack s = slot.getItem();
        ItemStack copy = s.copy();
        if (index < PLAYER0) {
            if (!moveItemStackTo(s, PLAYER0, slots.size(), true)) return ItemStack.EMPTY;
        } else {
            boolean moved = false;
            for (int i = 0; i < Sump.CHAMBERS && !moved; i++) {
                if (Sump.fits(i, s) && (!slots.get(i).hasItem() || ItemStack.isSameItemSameComponents(slots.get(i).getItem(), s))) {
                    moved = moveItemStackTo(s, i, i + 1, false);
                }
            }
            if (!moved) return ItemStack.EMPTY;
        }
        if (s.isEmpty()) slot.setByPlayer(ItemStack.EMPTY);
        else slot.setChanged();
        return copy;
    }

    @Override
    public boolean stillValid(Player player) {
        return cabinet == null || (!cabinet.isRemoved() && cabinet.hasSump() && player.distanceToSqr(net.minecraft.world.phys.Vec3.atCenterOf(cabinet.getBlockPos())) <= 64.0);
    }

    private static final class ChamberSlot extends Slot {
        ChamberSlot(Container c, int index, int x, int y) {
            super(c, index, x, y);
        }

        @Override
        public boolean mayPlace(ItemStack stack) {
            return Sump.fits(getContainerSlot(), stack);
        }

        @Override
        public int getMaxStackSize() {
            return Sump.limit(getContainerSlot());
        }

        @Override
        public int getMaxStackSize(ItemStack stack) {
            return Math.min(stack.getMaxStackSize(), Sump.limit(getContainerSlot()));
        }
    }

    /**
     * The chambers of the sump item in the cabinet (component in and out). M76: the chambers are a working list read once from the
     * item and kept while the item is unchanged, so {@link #getItem} hands out the same stacks; vanilla's shift-click and merging
     * grow or shrink those stacks and then call {@link #setChanged}, which writes the list back into the item. (Before, every
     * {@code getItem} was a fresh copy and those changes were lost: Chaetomorpha was duplicated or lost by shift-clicks.)
     */
    private final class Chambers implements Container {
        @Nullable
        private NonNullList<ItemStack> list;
        private ItemStack seenSump = ItemStack.EMPTY;
        @Nullable
        private ItemContainerContents seen;

        private ItemStack sump() {
            return cabinet == null ? ItemStack.EMPTY : cabinet.sumpItem();
        }

        /** The working list; read again only when the sump item was swapped or its chambers changed elsewhere (growth). */
        private NonNullList<ItemStack> list() {
            ItemStack s = sump();
            ItemContainerContents c = s.isEmpty() ? null : s.get(DataComponents.CONTAINER);
            if (list == null || s != seenSump || !Objects.equals(c, seen)) {
                list = Sump.read(s);
                seenSump = s;
                seen = c;
            }
            return list;
        }

        private void store(NonNullList<ItemStack> chambers) {
            ItemStack s = sump();
            if (s.isEmpty() || cabinet == null) return;
            ItemStack n = s.copy();
            Sump.write(n, chambers);
            cabinet.setSumpItem(n);
            list = chambers;
            seenSump = sump();
            seen = seenSump.get(DataComponents.CONTAINER);
        }

        @Override
        public int getContainerSize() {
            return Sump.CHAMBERS;
        }

        @Override
        public boolean isEmpty() {
            if (sump().isEmpty()) return true;
            for (ItemStack s : list()) if (!s.isEmpty()) return false;
            return true;
        }

        @Override
        public ItemStack getItem(int slot) {
            return sump().isEmpty() ? ItemStack.EMPTY : list().get(slot);
        }

        @Override
        public ItemStack removeItem(int slot, int amount) {
            if (sump().isEmpty() || amount <= 0) return ItemStack.EMPTY;
            NonNullList<ItemStack> l = list();
            ItemStack out = l.get(slot).split(amount);
            if (!out.isEmpty()) store(l);
            return out;
        }

        @Override
        public ItemStack removeItemNoUpdate(int slot) {
            return removeItem(slot, 64);
        }

        @Override
        public void setItem(int slot, ItemStack stack) {
            if (sump().isEmpty()) return;
            NonNullList<ItemStack> l = list();
            l.set(slot, stack);
            store(l);
        }

        @Override
        public int getMaxStackSize() {
            return Sump.MAX_ALGAE;
        }

        @Override
        public void setChanged() {
            // a stack handed out by getItem was changed in place (merge, partial move): write the working list back
            if (list != null && !sump().isEmpty() && sump() == seenSump && Objects.equals(seenSump.get(DataComponents.CONTAINER), seen)) store(list);
            if (cabinet != null) cabinet.setChanged();
        }

        @Override
        public boolean stillValid(Player player) {
            return true;
        }

        @Override
        public boolean canPlaceItem(int slot, ItemStack stack) {
            return !sump().isEmpty() && Sump.fits(slot, stack);
        }

        @Override
        public void clearContent() {
            if (!sump().isEmpty()) store(NonNullList.withSize(Sump.CHAMBERS, ItemStack.EMPTY));
        }
    }
}
