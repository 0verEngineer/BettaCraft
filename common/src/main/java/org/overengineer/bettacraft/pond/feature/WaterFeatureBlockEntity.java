package org.overengineer.bettacraft.pond.feature;

import java.util.Collections;
import java.util.Locale;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import org.overengineer.bettacraft.platform.model.ModelKey;
import org.overengineer.bettacraft.platform.model.ModelValues;
import org.overengineer.bettacraft.registry.ModBlockEntities;

/**
 * M74: the state of a water feature, set by the pond that feeds it ({@link PondWaterFeatures}, every care step of the pond) and
 * synced to the clients, which draw its water and play its sound only while it runs. Not fed for {@link #FEED_TICKS}: idle.
 * M74 follow-up: also the block a spout or waterfall stone is disguised as ({@link WaterFeatureDisguise}) and the item it came
 * from, saved, synced and handed to the model ({@link #DISGUISE}).
 */
public class WaterFeatureBlockEntity extends BlockEntity implements org.overengineer.bettacraft.platform.BlockEntityLifecycle,
        org.overengineer.bettacraft.platform.model.ModelDataSource {
    /** The block whose textures the model takes (a disguised spout or waterfall stone). */
    public static final ModelKey<BlockState> DISGUISE = new ModelKey<>("water_feature_disguise");
    /** The features loaded on the client (their particles and sounds; never touched on the server). */
    public static final Set<WaterFeatureBlockEntity> CLIENT_LOADED = Collections.newSetFromMap(new ConcurrentHashMap<>());
    /** A feed counts this long after the pond's last care step (one a second). */
    public static final long FEED_TICKS = 60;

    /** What the feature does now. */
    public enum State {
        /** No line of a pond pump or filter feeds it. */
        IDLE,
        /** Water runs. */
        RUNNING,
        /** Fed, but its water does not fall into the pond of its pump. */
        NOT_AT_POND,
        /** Fed by the pump, which lacks the FE for it. */
        NO_POWER,
        /** Fed, but the pond has too little water (or the filter feeding it does not pump now). */
        NO_WATER,
        /** {@code features.ponds.waterFeatures} is off. */
        OFF;

        private static final State[] VALUES = values();

        public String key() {
            return name().toLowerCase(Locale.ROOT);
        }

        static State byIndex(int i) {
            return i >= 0 && i < VALUES.length ? VALUES[i] : IDLE;
        }
    }

    /** Where its water comes from. */
    public enum Source { NONE, PUMP, FILTER }

    private State state = State.IDLE;
    private Source source = Source.NONE;
    /** mB per tick through it (0 unless running). */
    private int flow;
    /** The pump of its pond; with a filter source also the filter's pump head. */
    @Nullable
    private BlockPos pump, filter;
    /** World height of the water surface its water falls onto (the spout, the waterfall) or rises from (the fountain); NaN: unknown. */
    private double surfaceY = Double.NaN;
    /** Its place in a cascade (0: the first stone, fed by a line). */
    private int cascade;
    private long fedAt = Long.MIN_VALUE;
    /** The disguise and the item it came from (given back), or null / empty. */
    @Nullable
    private BlockState disguise;
    private ItemStack disguiseItem = ItemStack.EMPTY;

    public WaterFeatureBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.WATER_FEATURE.get(), pos, state);
    }

    public WaterFeatureKind kind() {
        return getBlockState().getBlock() instanceof WaterFeatureBlock b ? b.kind() : WaterFeatureKind.SPOUT;
    }

    public State state() { return state; }
    public Source source() { return source; }
    public int flow() { return flow; }
    @Nullable public BlockPos pump() { return pump; }
    @Nullable public BlockPos filter() { return filter; }
    public double surfaceY() { return surfaceY; }
    public int cascade() { return cascade; }

    @Nullable
    public BlockState disguise() { return disguise; }

    public ItemStack disguiseItem() { return disguiseItem; }

    /** Sets the disguise and the item it came from (one of it is kept), or clears both ({@code null}); synced. */
    public void setDisguise(@Nullable BlockState s, ItemStack from) {
        disguise = s == null || s.isAir() ? null : s;
        disguiseItem = disguise == null || from.isEmpty() ? ItemStack.EMPTY : from.copyWithCount(1);
        sync();
        if (level != null && level.isClientSide()) org.overengineer.bettacraft.platform.Platform.get().requestModelDataUpdate(this);
    }

    @Override
    public ModelValues modelValues() {
        return disguise == null ? ModelValues.EMPTY : ModelValues.builder().with(DISGUISE, disguise).build();
    }

    /** Whether its water runs (the client draws it). */
    public boolean running() {
        return state == State.RUNNING && flow > 0;
    }

    /**
     * The pond at {@code pump} feeds it this care step ({@code flow} mB per tick when running, else 0); syncs when anything a client
     * shows changed.
     */
    public void feed(Level level, State st, Source src, @Nullable BlockPos pump, @Nullable BlockPos filter, int flow, double surfaceY, int cascade) {
        fedAt = level.getGameTime();
        int f = st == State.RUNNING ? Math.max(0, flow) : 0;
        boolean changed = st != state || src != source || f != flow || !java.util.Objects.equals(pump, this.pump) || !java.util.Objects.equals(filter, this.filter)
                || cascade != this.cascade || Math.abs((Double.isNaN(surfaceY) ? -9999 : surfaceY) - (Double.isNaN(this.surfaceY) ? -9999 : this.surfaceY)) > 1e-3;
        state = st;
        source = src;
        this.flow = f;
        this.pump = pump == null ? null : pump.immutable();
        this.filter = filter == null ? null : filter.immutable();
        this.surfaceY = surfaceY;
        this.cascade = cascade;
        if (changed) sync();
    }

    /** The feed of the last care step (this tick) — a second pond's step must not take a running feature over. */
    public boolean fedThisTick(Level level) {
        return fedAt == level.getGameTime() && state == State.RUNNING;
    }

    static void serverTick(Level level, BlockPos pos, BlockState s, WaterFeatureBlockEntity be) {
        if ((level.getGameTime() + pos.asLong()) % 20 != 0) return;
        long now = level.getGameTime();
        if (be.state != State.IDLE && (be.fedAt == Long.MIN_VALUE || now - be.fedAt > FEED_TICKS || now < be.fedAt)) {
            be.state = State.IDLE;
            be.source = Source.NONE;
            be.flow = 0;
            be.pump = null;
            be.filter = null;
            be.sync();
        }
    }

    private void sync() {
        setChanged();
        if (level != null && !level.isClientSide()) level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
    }

    // ------------------------------------------------------------------ client

    @Override
    public void onLoad() {
        org.overengineer.bettacraft.platform.Platform.get().requestModelDataUpdate(this);
        if (level != null && level.isClientSide()) CLIENT_LOADED.add(this);
    }

    @Override
    public void onChunkUnloaded() {
        CLIENT_LOADED.remove(this);
    }

    @Override
    public void setRemoved() {
        super.setRemoved();
        CLIENT_LOADED.remove(this);
    }

    // ------------------------------------------------------------------ persistence and sync

    private void write(CompoundTag t, HolderLookup.Provider registries) {
        if (disguise != null) t.put("disguise", NbtUtils.writeBlockState(disguise));
        if (disguise != null && !disguiseItem.isEmpty()) t.put("disguise_item", org.overengineer.bettacraft.util.NbtCompat.saveStack(registries, disguiseItem));
        t.putInt("state", state.ordinal());
        t.putInt("source", source.ordinal());
        t.putInt("flow", flow);
        if (pump != null) t.putLong("pump", pump.asLong());
        if (filter != null) t.putLong("filter", filter.asLong());
        if (!Double.isNaN(surfaceY)) t.putDouble("surface", surfaceY);
        t.putInt("cascade", cascade);
    }

    private void read(CompoundTag t, HolderLookup.Provider registries) {
        BlockState was = disguise;
        disguise = t.contains("disguise") ? NbtUtils.readBlockState(registries.lookupOrThrow(Registries.BLOCK), t.getCompoundOrEmpty("disguise")) : null;
        if (disguise != null && disguise.isAir()) disguise = null;
        disguiseItem = disguise != null && t.contains("disguise_item") ? org.overengineer.bettacraft.util.NbtCompat.parseOptionalStack(registries, t.getCompoundOrEmpty("disguise_item")) : ItemStack.EMPTY;
        if (level != null && level.isClientSide() && !java.util.Objects.equals(was, disguise)) {
            // a new look: the model data and the chunk mesh again (the feeds' syncs leave the mesh alone)
            org.overengineer.bettacraft.platform.Platform.get().requestModelDataUpdate(this);
            level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_ALL_IMMEDIATE);
        }
        state = State.byIndex(t.getIntOr("state", 0));
        int s = t.getIntOr("source", 0);
        source = s >= 0 && s < Source.values().length ? Source.values()[s] : Source.NONE;
        flow = t.getIntOr("flow", 0);
        pump = t.contains("pump") ? BlockPos.of(t.getLongOr("pump", 0L)) : null;
        filter = t.contains("filter") ? BlockPos.of(t.getLongOr("filter", 0L)) : null;
        surfaceY = t.contains("surface") ? t.getDoubleOr("surface", Double.NaN) : Double.NaN;
        cascade = t.getIntOr("cascade", 0);
    }

    @Override
    protected void saveAdditional(net.minecraft.world.level.storage.ValueOutput output) {
        CompoundTag tag = new CompoundTag();
        HolderLookup.Provider registries = org.overengineer.bettacraft.util.NbtCompat.registries(this);
        super.saveAdditional(output);
        write(tag, registries);
        org.overengineer.bettacraft.util.NbtCompat.write(output, tag);
    }

    @Override
    protected void loadAdditional(net.minecraft.world.level.storage.ValueInput input) {
        CompoundTag tag = org.overengineer.bettacraft.util.NbtCompat.read(input);
        HolderLookup.Provider registries = input.lookup();
        super.loadAdditional(input);
        read(tag, registries);
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        CompoundTag t = new CompoundTag();
        write(t, registries);
        return t;
    }

    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }
}
