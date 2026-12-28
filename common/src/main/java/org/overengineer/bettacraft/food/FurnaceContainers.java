package org.overengineer.bettacraft.food;

import net.minecraft.core.BlockPos;
import net.minecraft.world.Containers;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.AbstractFurnaceBlockEntity;
import org.overengineer.bettacraft.registry.ModItems;

/**
 * M84.1 (point 9): a furnace that cooks a bucket of sea water, a bottle of salt water or of swamp water uses up the item in its input;
 * the empty bucket or bottle comes back (Minecraft's furnace only gives back the container of its fuel): into the input when it is
 * empty, else dropped on top of the furnace. Called by {@code FurnaceContainerMixin} before and after each furnace tick.
 */
public final class FurnaceContainers {
    private static final ThreadLocal<ItemStack> BEFORE = new ThreadLocal<>(), OUT = new ThreadLocal<>();
    /** F12 (a): sea salt from a bucket of sea water (the recipe says 4; a furnace whose recipes give one item makes up the rest). */
    public static final int SALT_PER_BUCKET = 4;

    private FurnaceContainers() {}

    /** The empty container of an input that has one (EMPTY: none of ours). */
    public static ItemStack container(ItemStack input) {
        if (input.is(ModItems.SEA_WATER_BUCKET.get())) return new ItemStack(Items.BUCKET);
        if (input.is(ModItems.SALT_WATER_BOTTLE.get()) || input.is(ModItems.SWAMP_WATER_BOTTLE.get())) return new ItemStack(Items.GLASS_BOTTLE);
        return ItemStack.EMPTY;
    }

    public static void before(AbstractFurnaceBlockEntity be) {
        ItemStack in = be.getItem(0);
        BEFORE.set(container(in).isEmpty() ? null : in.copy());
        OUT.set(be.getItem(2).copy());
    }

    public static void after(Level level, BlockPos pos, AbstractFurnaceBlockEntity be) {
        ItemStack before = BEFORE.get(), out = OUT.get();
        BEFORE.remove();
        OUT.remove();
        if (before == null || level.isClientSide()) return;
        ItemStack now = be.getItem(0);
        int used = now.isEmpty() ? before.getCount() : ItemStack.isSameItemSameComponents(now, before) ? before.getCount() - now.getCount() : 0;
        if (used <= 0) return;
        // the cooking recipes of Minecraft (Fabric) give a single item: the bucket's other salt comes here
        ItemStack res = be.getItem(2);
        if (before.is(ModItems.SEA_WATER_BUCKET.get()) && res.is(ModItems.SEA_SALT.get())) {
            int made = res.getCount() - (out != null && out.is(ModItems.SEA_SALT.get()) ? out.getCount() : 0);
            int extra = used * SALT_PER_BUCKET - made;
            if (made > 0 && extra > 0) {
                int fit = Math.min(extra, res.getMaxStackSize() - res.getCount());
                res.grow(fit);
                if (extra > fit) Containers.dropItemStack(level, pos.getX() + 0.5, pos.getY() + 1.05, pos.getZ() + 0.5, new ItemStack(ModItems.SEA_SALT.get(), extra - fit));
            }
        }
        ItemStack back = container(before).copyWithCount(used);
        if (now.isEmpty()) {
            be.setItem(0, back.split(1));
            be.setChanged();
        }
        if (!back.isEmpty()) Containers.dropItemStack(level, pos.getX() + 0.5, pos.getY() + 1.05, pos.getZ() + 0.5, back);
    }
}
