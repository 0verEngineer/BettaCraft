package org.overengineer.bettacraft.compat.wthit;

import mcp.mobius.waila.api.ICommonRegistrar;
import mcp.mobius.waila.api.IDataProvider;
import mcp.mobius.waila.api.IWailaCommonPlugin;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.overengineer.bettacraft.compat.info.InfoData;
import org.overengineer.bettacraft.entity.betta.BettaEntity;
import org.overengineer.bettacraft.tank.TankBlockEntity;

/**
 * WTHIT integration, server side (optional, PLAN 10, M8): sends the tags of {@link InfoData} to the client. Declared
 * in {@code waila_plugins.json}, so WTHIT only loads it when it is installed.
 */
public final class WthitCommonPlugin implements IWailaCommonPlugin {
    private static void put(mcp.mobius.waila.api.IDataWriter data, CompoundTag out) {
        if (out != null) data.raw().put(InfoData.KEY, out);
    }

    @Override
    public void register(ICommonRegistrar registrar) {
        IDataProvider<BlockEntity> tank = (data, accessor, config) -> put(data, InfoData.tank(accessor.getLevel(), accessor.getTarget().getBlockPos()));
        registrar.blockData(tank, TankBlockEntity.class, 0);
        // M69.5: every other block of ours (also without a block entity: the inlet and outlet of the multiblock filter); and no WTHIT
        // energy or fluid bar on any block of ours (it read our capabilities and showed the tank's store unsneaked): water and energy
        // are our own lines, only while sneaking
        IDataProvider<BlockEntity> ours = (data, accessor, config) -> {
            net.minecraft.world.phys.BlockHitResult hit = accessor.getHitResult();
            if (hit == null || !InfoData.ours(accessor.getLevel().getBlockState(hit.getBlockPos()))) return;
            data.blockAll(mcp.mobius.waila.api.data.FluidData.TYPE);
            data.blockAll(mcp.mobius.waila.api.data.EnergyData.TYPE);
            put(data, InfoData.block(accessor.getLevel(), hit.getBlockPos()));
        };
        registrar.blockData(ours, net.minecraft.world.level.block.Block.class, 0);
        IDataProvider<BettaEntity> betta = (data, accessor, config) -> put(data, InfoData.betta(accessor.getTarget()));
        registrar.entityData(betta, BettaEntity.class);
        IDataProvider<net.minecraft.world.entity.Entity> animal = (data, accessor, config) -> put(data, InfoData.animal(accessor.getTarget())); // M69.5
        registrar.entityData(animal, net.minecraft.world.entity.Entity.class);
    }
}
