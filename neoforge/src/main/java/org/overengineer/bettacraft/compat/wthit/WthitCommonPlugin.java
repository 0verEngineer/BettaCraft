package org.overengineer.bettacraft.compat.wthit;

import mcp.mobius.waila.api.ICommonRegistrar;
import mcp.mobius.waila.api.IDataProvider;
import mcp.mobius.waila.api.IWailaCommonPlugin;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.overengineer.bettacraft.compat.info.InfoData;
import org.overengineer.bettacraft.entity.betta.BettaEntity;
import org.overengineer.bettacraft.equipment.CabinetBlockEntity;
import org.overengineer.bettacraft.equipment.ExternalFilterBlockEntity;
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
        // M66: no WTHIT fluid bar for the tank (its pipe connection would show as stored water; the water is in the menu)
        IDataProvider<BlockEntity> tank = (data, accessor, config) -> {
            data.blockAll(mcp.mobius.waila.api.data.FluidData.TYPE);
            put(data, InfoData.tank(accessor.getLevel(), accessor.getTarget().getBlockPos()));
        };
        IDataProvider<BlockEntity> filter = (data, accessor, config) -> put(data, InfoData.filter(accessor.getLevel(), accessor.getTarget()));
        IDataProvider<BettaEntity> betta = (data, accessor, config) -> put(data, InfoData.betta(accessor.getTarget()));
        registrar.blockData(tank, TankBlockEntity.class, 0);
        // M69.5: no WTHIT energy or fluid bar on any block of ours (it read our capabilities and showed the tank's store unsneaked);
        // water and energy are our own lines, only while sneaking
        IDataProvider<BlockEntity> ours = (data, accessor, config) -> {
            if (org.overengineer.bettacraft.BettaCraft.MOD_ID.equals(net.minecraft.core.registries.BuiltInRegistries.BLOCK
                    .getKey(accessor.getTarget().getBlockState().getBlock()).getNamespace())) {
                data.blockAll(mcp.mobius.waila.api.data.FluidData.TYPE);
                data.blockAll(mcp.mobius.waila.api.data.EnergyData.TYPE);
            }
        };
        registrar.blockData(ours, BlockEntity.class, 0);
        registrar.blockData(filter, ExternalFilterBlockEntity.class);
        registrar.blockData(filter, CabinetBlockEntity.class);
        IDataProvider<BlockEntity> culture = (data, accessor, config) -> put(data, InfoData.culture(accessor.getLevel(), accessor.getTarget()));
        registrar.blockData(culture, org.overengineer.bettacraft.food.CultureTubBlockEntity.class);
        registrar.entityData(betta, BettaEntity.class);
        IDataProvider<BlockEntity> spring = (data, accessor, config) -> put(data, InfoData.spring(accessor.getLevel(), accessor.getTarget())); // M37
        registrar.blockData(spring, org.overengineer.bettacraft.food.FoodMakerBlockEntity.class);
        registrar.blockData(spring, org.overengineer.bettacraft.fertilizer.FertilizerMakerBlockEntity.class);
        registrar.blockData(spring, org.overengineer.bettacraft.osmosis.RoUnitBlockEntity.class);
        registrar.blockData(spring, org.overengineer.bettacraft.plumbing.WaterChangerBlockEntity.class);
        registrar.blockData(spring, org.overengineer.bettacraft.plumbing.LevelSensorBlockEntity.class); // M68 part B
        registrar.blockData(spring, org.overengineer.bettacraft.plumbing.WaterPumpBlockEntity.class);
        registrar.blockData(spring, org.overengineer.bettacraft.plumbing.ReservoirBlockEntity.class); // M69.5: its water
        registrar.blockData(spring, org.overengineer.bettacraft.filter.FilterPumpHeadBlockEntity.class);
        registrar.blockData(spring, org.overengineer.bettacraft.filter.FilterChamberBlockEntity.class); // M69.5: the head's lines on every chamber
        IDataProvider<BlockEntity> pipe = (data, accessor, config) -> put(data, InfoData.pipe(accessor.getLevel(), accessor.getTarget().getBlockPos())); // M68
        registrar.blockData(pipe, org.overengineer.bettacraft.plumbing.PipeBlockEntity.class);
    }
}
