package org.overengineer.bettacraft.food;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.world.Containers;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import org.overengineer.bettacraft.config.Feature;
import org.overengineer.bettacraft.config.Features;
import org.overengineer.bettacraft.data.schema.Schemas;
import org.overengineer.bettacraft.platform.item.IItemHandler;
import org.overengineer.bettacraft.registry.ModBlockEntities;
import org.overengineer.bettacraft.registry.ModDataComponents;

/**
 * M79.6: the jars of a {@link CultureJarsBlock}, in the order they were put down (the order of {@link CultureJarsLayout}). Each
 * jar keeps its culture stack with its start time ({@code culture_start}); every second an unripe one ripens by the rules of the
 * item ({@link CultureItem#ripenAt}: the configured days, light 9+ at this block for those that need it, its feature). With
 * {@link Feature#CULTURE_JARS} off the jars rest: their time stands still. Ripe jars stay jars until taken out (by hand or by a
 * hopper below, {@link #automation}), and then become their food.
 */
public class CultureJarsBlockEntity extends BlockEntity {
    private static final int INTERVAL = 20;

    /** One jar: its culture (count 1, with its start time) and whether it is ripe. */
    public static final class Jar {
        private final ItemStack culture;
        private boolean ripe;

        Jar(ItemStack culture, boolean ripe) {
            this.culture = culture;
            this.ripe = ripe;
        }

        public ItemStack culture() {
            return culture;
        }

        public boolean ripe() {
            return ripe;
        }

        public CultureItem item() {
            return (CultureItem) culture.getItem();
        }

        /** What taking it out gives: the food when it is ripe, else the culture as it is (its time goes on). */
        public ItemStack takeOut() {
            return ripe ? new ItemStack(item().result(), culture.getCount()) : culture.copy();
        }
    }

    private final List<Jar> jars = new ArrayList<>();

    /** Hoppers, pipes and other mods: only the ripe jars come out (as their food); nothing goes in. */
    private final IItemHandler automation = new IItemHandler() {
        @Override
        public int getSlots() {
            return CultureJarsLayout.MAX;
        }

        @Override
        public ItemStack getStackInSlot(int slot) {
            return slot >= 0 && slot < jars.size() && jars.get(slot).ripe ? jars.get(slot).takeOut() : ItemStack.EMPTY;
        }

        @Override
        public ItemStack insertItem(int slot, ItemStack stack, boolean simulate) {
            return stack;
        }

        @Override
        public ItemStack extractItem(int slot, int amount, boolean simulate) {
            if (amount <= 0 || slot < 0 || slot >= jars.size() || !jars.get(slot).ripe) return ItemStack.EMPTY;
            ItemStack out = jars.get(slot).takeOut();
            if (!simulate) remove(slot);
            return out;
        }

        @Override
        public int getSlotLimit(int slot) {
            return 1;
        }

        @Override
        public boolean isItemValid(int slot, ItemStack stack) {
            return false;
        }
    };

    public CultureJarsBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.CULTURE_JARS.get(), pos, state);
    }

    public List<Jar> jars() {
        return Collections.unmodifiableList(jars);
    }

    public IItemHandler automation() {
        return automation;
    }

    public int ripeCount() {
        int n = 0;
        for (Jar j : jars) if (j.ripe) n++;
        return n;
    }

    /** Puts one culture jar down (stamps its start time if it has none); false when it is full or no culture. */
    public boolean add(ItemStack culture, long now) {
        if (jars.size() >= CultureJarsLayout.MAX || !(culture.getItem() instanceof CultureItem)) return false;
        ItemStack one = culture.copyWithCount(1);
        if (!one.has(ModDataComponents.CULTURE_START.get())) one.set(ModDataComponents.CULTURE_START.get(), now);
        jars.add(new Jar(one, false));
        changed();
        return true;
    }

    /** Takes jar {@code i} out (ripe: its food); the block goes when it was the last one. */
    public ItemStack takeOut(int i) {
        if (i < 0 || i >= jars.size()) return ItemStack.EMPTY;
        ItemStack out = jars.get(i).takeOut();
        remove(i);
        return out;
    }

    private void remove(int i) {
        jars.remove(i);
        if (level == null) return;
        if (jars.isEmpty()) {
            setChanged();
            level.removeBlock(worldPosition, false);
            return;
        }
        changed();
    }

    /** The block state follows the number of jars; the clients get the jars. */
    private void changed() {
        setChanged();
        if (level == null || level.isClientSide()) return;
        BlockState s = getBlockState();
        if (s.hasProperty(CultureJarsBlock.JARS) && !jars.isEmpty() && s.getValue(CultureJarsBlock.JARS) != jars.size()) {
            level.setBlock(worldPosition, s.setValue(CultureJarsBlock.JARS, jars.size()), Block.UPDATE_ALL);
        } else {
            level.sendBlockUpdated(worldPosition, s, s, Block.UPDATE_CLIENTS);
        }
    }

    public static void serverTick(Level level, BlockPos pos, BlockState state, CultureJarsBlockEntity be) {
        if (level.getGameTime() % INTERVAL != 0 || be.jars.isEmpty()) return;
        be.ripen(level);
    }

    /** One step of every unripe jar (public for the GameTests). */
    public void ripen(Level level) {
        boolean on = Features.enabled(Feature.CULTURE_JARS), ripened = false;
        for (Jar j : jars) {
            if (j.ripe) continue;
            if (!on) { // the jars rest: their time stands still
                Long start = j.culture.get(ModDataComponents.CULTURE_START.get());
                if (start != null) j.culture.set(ModDataComponents.CULTURE_START.get(), start + INTERVAL);
                continue;
            }
            if (j.item().ripenAt(j.culture, level, worldPosition) != null) {
                j.ripe = true;
                ripened = true;
            }
        }
        if (ripened) changed();
        else setChanged();
    }

    /** Game ticks until jar {@code j} is ripe (0: ripe, or only waiting for light). */
    public long remaining(Jar j, long now) {
        return j.ripe ? 0 : CultureItem.remainingTicks(j.culture, now);
    }

    /** True while jar {@code j} has its time but waits for light at this block. */
    public boolean waitsForLight(Jar j, long now) {
        return !j.ripe && j.item().needsLight() && remaining(j, now) <= 0 && level != null
                && level.getMaxLocalRawBrightness(worldPosition) < CultureItem.MIN_LIGHT;
    }

    public void dropContents(Level level, BlockPos pos) {
        for (Jar j : jars) Containers.dropItemStack(level, pos.getX() + 0.5, pos.getY() + 0.3, pos.getZ() + 0.5, j.takeOut());
        jars.clear();
    }

    // ------------------------------------------------------------------ NBT

    @Override
    protected void saveAdditional(net.minecraft.world.level.storage.ValueOutput output) {
        CompoundTag tag = new CompoundTag();
        HolderLookup.Provider registries = org.overengineer.bettacraft.util.NbtCompat.registries(this);
        super.saveAdditional(output);
        Schemas.CULTURE_JARS.stamp(tag);
        ListTag list = new ListTag();
        for (Jar j : jars) {
            CompoundTag t = new CompoundTag();
            t.put("item", org.overengineer.bettacraft.util.NbtCompat.saveStack(registries, j.culture));
            t.putBoolean("ripe", j.ripe);
            list.add(t);
        }
        tag.put("jars", list);
        org.overengineer.bettacraft.util.NbtCompat.write(output, tag);
    }

    @Override
    protected void loadAdditional(net.minecraft.world.level.storage.ValueInput input) {
        CompoundTag raw = org.overengineer.bettacraft.util.NbtCompat.read(input);
        HolderLookup.Provider registries = input.lookup();
        super.loadAdditional(input);
        CompoundTag tag = Schemas.CULTURE_JARS.migrate(raw);
        jars.clear();
        ListTag list = tag.getListOrEmpty("jars");
        for (int i = 0; i < list.size() && jars.size() < CultureJarsLayout.MAX; i++) {
            CompoundTag t = list.getCompoundOrEmpty(i);
            ItemStack s = org.overengineer.bettacraft.util.NbtCompat.parseOptionalStack(registries, t.getCompoundOrEmpty("item"));
            if (s.getItem() instanceof CultureItem) jars.add(new Jar(s, t.getBooleanOr("ripe", false)));
        }
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        return saveWithoutMetadata(registries);
    }

    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }
}
