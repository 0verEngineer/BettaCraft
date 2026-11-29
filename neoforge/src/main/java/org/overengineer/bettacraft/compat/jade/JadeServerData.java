package org.overengineer.bettacraft.compat.jade;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import org.overengineer.bettacraft.compat.info.InfoData;
import org.overengineer.bettacraft.entity.betta.BettaEntity;
import snownee.jade.api.BlockAccessor;
import snownee.jade.api.EntityAccessor;
import snownee.jade.api.IServerDataProvider;

/** Server side of the Jade integration (no client classes); the data comes from {@link InfoData}. */
final class JadeServerData {
    private JadeServerData() {}

    private static void put(CompoundTag data, CompoundTag out) {
        if (out != null) data.put(InfoData.KEY, out);
    }

    static final class Tank implements IServerDataProvider<BlockAccessor> {
        static final Tank INSTANCE = new Tank();

        @Override
        public void appendServerData(CompoundTag data, BlockAccessor accessor) {
            if (accessor.getLevel() instanceof ServerLevel level) put(data, InfoData.tank(level, accessor.getPosition()));
        }

        @Override
        public ResourceLocation getUid() {
            return BettaCraftJadePlugin.TANK;
        }
    }

    /** M69.5: every block of ours but the tank (filters, cabinets, devices, pipes, the parts of the multiblock filter). */
    static final class Block implements IServerDataProvider<BlockAccessor> {
        static final Block INSTANCE = new Block();

        @Override
        public void appendServerData(CompoundTag data, BlockAccessor accessor) {
            if (accessor.getLevel() instanceof ServerLevel level && InfoData.ours(accessor.getBlockState())) put(data, InfoData.block(level, accessor.getPosition()));
        }

        @Override
        public ResourceLocation getUid() {
            return BettaCraftJadePlugin.BLOCK;
        }
    }

    static final class Betta implements IServerDataProvider<EntityAccessor> {
        static final Betta INSTANCE = new Betta();

        @Override
        public void appendServerData(CompoundTag data, EntityAccessor accessor) {
            if (accessor.getEntity() instanceof BettaEntity b) put(data, InfoData.betta(b));
        }

        @Override
        public ResourceLocation getUid() {
            return BettaCraftJadePlugin.BETTA;
        }
    }

    /** M69.5: every animal but the betta and the aquarist (ours, or living in a tank). */
    static final class Animal implements IServerDataProvider<EntityAccessor> {
        static final Animal INSTANCE = new Animal();

        @Override
        public void appendServerData(CompoundTag data, EntityAccessor accessor) {
            put(data, InfoData.animal(accessor.getEntity()));
        }

        @Override
        public ResourceLocation getUid() {
            return BettaCraftJadePlugin.ANIMAL;
        }
    }
}
