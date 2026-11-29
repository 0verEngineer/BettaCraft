package org.overengineer.bettacraft.filter;

import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import org.overengineer.bettacraft.equipment.FilterHeaters;
import org.overengineer.bettacraft.platform.item.IItemHandler;
import org.overengineer.bettacraft.platform.item.ItemStackHandler;
import org.overengineer.bettacraft.platform.item.SlotItemHandler;
import org.overengineer.bettacraft.registry.ModMenus;

/**
 * M72: the six shared heater slots of a multiblock filter (any heater or cooler, the pond heater and cooler too) and the player
 * inventory; opened from the filter's screen ({@code FilterHeatersPayload}).
 */
public class FilterHeatersMenu extends AbstractContainerMenu {
    public static final int SLOT_X = 35, SLOT_Y = 20, INV_X = 8, INV_Y = 112, WIDTH = 176, HEIGHT = 194;
    @Nullable
    private final FilterPumpHeadBlockEntity head;
    private final BlockPos pos;

    public FilterHeatersMenu(int id, Inventory inv, RegistryFriendlyByteBuf buf) {
        this(id, inv, null, buf.readBlockPos(), new ItemStackHandler(FilterHeaters.MULTIBLOCK_SLOTS));
    }

    public FilterHeatersMenu(int id, Inventory inv, FilterPumpHeadBlockEntity head) {
        this(id, inv, head, head.getBlockPos(), head.heaters());
    }

    private FilterHeatersMenu(int id, Inventory inv, @Nullable FilterPumpHeadBlockEntity head, BlockPos pos, IItemHandler heaters) {
        super(ModMenus.FILTER_HEATERS.get(), id);
        this.head = head;
        this.pos = pos;
        for (int i = 0; i < FilterHeaters.MULTIBLOCK_SLOTS; i++) {
            addSlot(new SlotItemHandler(heaters, i, SLOT_X + i * 18, SLOT_Y) {
                @Override
                public boolean mayPlace(ItemStack stack) {
                    return FilterHeaters.fitsMultiblock(stack);
                }

                @Override
                public int getMaxStackSize() {
                    return 1;
                }
            });
        }
        for (int r = 0; r < 3; r++)
            for (int c = 0; c < 9; c++)
                addSlot(new Slot(inv, c + r * 9 + 9, INV_X + c * 18, INV_Y + r * 18));
        for (int c = 0; c < 9; c++) addSlot(new Slot(inv, c, INV_X + c * 18, INV_Y + 58));
    }

    /** The pump head's position. */
    public BlockPos pos() {
        return pos;
    }

    /** Heating capacity of the slots now (water blocks; what the client sees). */
    public int heatBlocks() {
        int n = 0;
        for (int i = 0; i < FilterHeaters.MULTIBLOCK_SLOTS; i++) n += FilterHeaters.slotCapacity(getSlot(i).getItem(), false);
        return n;
    }

    /** Cooling capacity of the slots now (water blocks). */
    public int coolBlocks() {
        int n = 0;
        for (int i = 0; i < FilterHeaters.MULTIBLOCK_SLOTS; i++) n += FilterHeaters.slotCapacity(getSlot(i).getItem(), true);
        return n;
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        Slot slot = slots.get(index);
        if (!slot.hasItem()) return ItemStack.EMPTY;
        ItemStack s = slot.getItem();
        ItemStack copy = s.copy();
        int end = FilterHeaters.MULTIBLOCK_SLOTS;
        if (index < end) {
            if (!moveItemStackTo(s, end, slots.size(), true)) return ItemStack.EMPTY;
        } else {
            if (!FilterHeaters.fitsMultiblock(s) || !moveItemStackTo(s, 0, end, false)) return ItemStack.EMPTY;
        }
        if (s.isEmpty()) slot.setByPlayer(ItemStack.EMPTY);
        else slot.setChanged();
        return copy;
    }

    @Override
    public boolean stillValid(Player player) {
        return head == null || (!head.isRemoved() && player.distanceToSqr(net.minecraft.world.phys.Vec3.atCenterOf(head.getBlockPos())) <= 64.0);
    }

    /** Opens the menu of the filter whose part is at {@code pos} for {@code player} (server; within 8 blocks). */
    public static void open(net.minecraft.server.level.ServerPlayer player, BlockPos pos) {
        var level = player.level();
        if (!level.isLoaded(pos) || player.distanceToSqr(net.minecraft.world.phys.Vec3.atCenterOf(pos)) > 100) return;
        BlockPos h = MultiblockFilter.headNear(level, pos);
        if (h == null || !(level.getBlockEntity(h) instanceof FilterPumpHeadBlockEntity head)) return;
        org.overengineer.bettacraft.platform.Platform.get().openMenu(player, new net.minecraft.world.SimpleMenuProvider(
                (id, inv, p) -> new FilterHeatersMenu(id, inv, head), net.minecraft.network.chat.Component.translatable("gui.bettacraft.mb_filter.heaters_title")), h);
    }
}
