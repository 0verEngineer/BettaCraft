package org.overengineer.bettacraft.fabric;

import java.util.function.BiFunction;
import net.fabricmc.fabric.api.transfer.v1.fluid.FluidConstants;
import net.fabricmc.fabric.api.transfer.v1.fluid.FluidStorage;
import net.fabricmc.fabric.api.transfer.v1.fluid.FluidVariant;
import net.fabricmc.fabric.api.transfer.v1.fluid.base.FullItemFluidStorage;
import net.fabricmc.fabric.api.transfer.v1.item.ItemStorage;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;
import org.overengineer.bettacraft.fabric.transfer.FabricTransfer;
import org.overengineer.bettacraft.platform.energy.IEnergyStorage;
import org.overengineer.bettacraft.platform.fluid.IFluidHandler;
import org.overengineer.bettacraft.platform.item.IItemHandler;
import org.overengineer.bettacraft.registry.ModBlockEntities;
import org.overengineer.bettacraft.registry.ModBlocks;

/**
 * M52: what our blocks and items offer other mods on Fabric: the transfer API (items, fluids in droplets) and Team Reborn
 * Energy, the same handlers as NeoForge's capabilities (generated from NeoForgeCapabilities, same order).
 * M76: each lookup names its storage (block entity or level, position, side), so the wrappers of two lookups of one block in
 * one transaction share their ledger ({@code FabricTransfer.ledger}).
 */
final class FabricCapabilities {
    private FabricCapabilities() {}

    @FunctionalInterface
    interface BlockFn<T> {
        @Nullable T apply(Level level, BlockPos pos, BlockState state, @Nullable BlockEntity be, @Nullable Direction side);
    }

    static void register() {
        // M22.1: a bucket of sea water is a bucket of water for other mods' tanks and pipes (it empties into a bucket)
        // M25: other mods see the fluids of their own (bettacraft:sea_water, bettacraft:ro_water)
        // M25: the reverse osmosis unit (water in, reverse osmosis water out; parts from hoppers; FE for the pressure pump while
        // a power option is on) and the CO2 filling station (cylinders, FE for the compressor, CO2 gas of other mods)
        fluids(ModBlockEntities.RO_UNIT.get(), (be, side) -> be.fluid());
        items(ModBlockEntities.RO_UNIT.get(), (be, side) -> be.parts());
        items(ModBlockEntities.DOSING_PUMP.get(), (be, side) -> be.automation()); // M25c
        items(ModBlockEntities.CALCIUM_REACTOR.get(), (be, side) -> be.items()); // M49
        energy(ModBlockEntities.RO_UNIT.get(),
                (be, side) -> org.overengineer.bettacraft.crucible.CrucibleBlockEntity.energyOffered() ? be.energy() : null);
        items(ModBlockEntities.CO2_STATION.get(), (be, side) -> be.automation());
        fluids(ModBlockEntities.CO2_STATION.get(), (be, side) -> be.gasIn());
        energy(ModBlockEntities.CO2_STATION.get(),
                (be, side) -> org.overengineer.bettacraft.crucible.CrucibleBlockEntity.energyOffered() ? be.energy() : null);
        // M42: hoppers, pipes and ME / RS buses change the filter media (fresh ones in, used-up ones out)
        items(ModBlockEntities.FILTER_CHAMBER.get(),
                (be, side) -> org.overengineer.bettacraft.config.Features.enabled(org.overengineer.bettacraft.config.Feature.FILTER_MEDIA_AUTOMATION) ? be.automation() : null);
        // hoppers, pipes and other mods insert food into the feeder
        items(ModBlockEntities.FEEDER.get(),
                (be, side) -> be.items());
        // cabinet storage (not the filter slot): the feeder and hoppers use it
        items(ModBlockEntities.CABINET.get(),
                (be, side) -> be.storage());
        // M9 live food breeders: ingredients and bottles in, food out; water from pipes into the larva tub
        items(ModBlockEntities.CULTURE_TUB.get(),
                (be, side) -> be.automation());
        fluids(ModBlockEntities.CULTURE_TUB.get(),
                (be, side) -> be.fluid());
        // M79.6: culture jars on a block: hoppers below take the ripe ones
        items(ModBlockEntities.CULTURE_JARS.get(),
                (be, side) -> be.automation());
        // M26: live food cultures (starters, food and mud in; the harvest and empty bottles out; water from pipes) and the
        // live food pump (its empty bottles out; FE while the pumps need it)
        items(ModBlockEntities.LIVE_CULTURE.get(),
                (be, side) -> be.automation());
        fluids(ModBlockEntities.LIVE_CULTURE.get(),
                (be, side) -> be.fluid());
        items(ModBlockEntities.LIVE_FOOD_PUMP.get(),
                (be, side) -> be.bottleHandler());
        energy(ModBlockEntities.LIVE_FOOD_PUMP.get(),
                (be, side) -> org.overengineer.bettacraft.plumbing.DeviceEnergy.required() ? be.energy() : null);
        // M26 part b: the food maker (ingredients in from every side, the food out; FE while a power option is on): hoppers,
        // pipes and AE2 / RS buses, interfaces and pattern providers use it without special code
        items(ModBlockEntities.FOOD_MAKER.get(),
                (be, side) -> be.automation());
        // M37: the fertilizer maker (kelp meal, salt and bottles in, filled bottles out; water in, fertilizer out; FE with a power option)
        items(ModBlockEntities.FERTILIZER_MAKER.get(),
                (be, side) -> be.automation());
        fluids(ModBlockEntities.FERTILIZER_MAKER.get(),
                (be, side) -> be.fluids());
        energy(ModBlockEntities.FERTILIZER_MAKER.get(),
                (be, side) -> org.overengineer.bettacraft.fertilizer.FertilizerMakerBlockEntity.powered() ? be.energy() : null);
        // M27: every block of a monitor screen takes FE into the screen's buffer while a power option is on
        energy(ModBlockEntities.MONITOR.get(),
                (be, side) -> org.overengineer.bettacraft.monitor.MonitorSync.powerRequired() ? be.screenEnergy() : null);
        energy(ModBlockEntities.FOOD_MAKER.get(),
                (be, side) -> org.overengineer.bettacraft.food.FoodMakerBlockEntity.powered() ? be.energy() : null);
        // M9 tank water from pipes (fresh water in, used water out) and FE for the equipment (power.* config):
        // any tank block, an attached external filter, a cabinet under the tank or a light on it; only offered while the
        // server config needs power (no misleading energy bars in info mods otherwise)
        fluids(ModBlockEntities.TANK.get(),
                (be, side) -> new org.overengineer.bettacraft.tank.TankFluid(be.getLevel(), be.getBlockPos(), side)); // M24: a bulkhead from below
        energy(ModBlockEntities.TANK.get(),
                (be, side) -> org.overengineer.bettacraft.tank.TankPower.anyRequired() ? new org.overengineer.bettacraft.tank.TankPower.Storage(be.getLevel(), be.getBlockPos()) : null);
        energy(ModBlockEntities.EXTERNAL_FILTER.get(),
                (be, side) -> org.overengineer.bettacraft.tank.TankPower.anyRequired() ? new org.overengineer.bettacraft.tank.TankPower.Storage(be.getLevel(), be::tankBlockPos) : null);
        energy(ModBlockEntities.CABINET.get(),
                (be, side) -> org.overengineer.bettacraft.tank.TankPower.anyRequired() ? new org.overengineer.bettacraft.tank.TankPower.Storage(be.getLevel(), be.getBlockPos().above()) : null);
        energyBlocks((level, pos, state, be, side) -> org.overengineer.bettacraft.tank.TankPower.anyRequired()
                        ? new org.overengineer.bettacraft.tank.TankPower.Storage(level, pos.below()) : null, ModBlocks.TANK_LIGHT.get(),
                ModBlocks.LED_PANEL.get(), ModBlocks.HIGH_POWER_LED.get(), ModBlocks.BASKING_LAMP.get()); // M23: the stronger lights too; M31 the basking lamp
        // M31: the mister takes water from pipes and other mods; it forwards FE to its tank
        fluids(ModBlockEntities.MISTER.get(),
                (be, side) -> be.fluidHandler());
        energy(ModBlockEntities.MISTER.get(),
                (be, side) -> org.overengineer.bettacraft.tank.TankPower.anyRequired() ? new org.overengineer.bettacraft.tank.TankPower.Storage(be.getLevel(),
                        () -> org.overengineer.bettacraft.equipment.AirPumpBlockEntity.tankBlock(be.getLevel(), be.getBlockPos())) : null);
        // M24: pipes carry water (no block entity: the network does it), the reservoir holds it; FE for the water devices
        fluidBlocks((level, pos, state, be, side) -> new org.overengineer.bettacraft.plumbing.PipeFluid(level, pos, side),
                ModBlocks.GLASS_PIPE.get(), ModBlocks.STAINLESS_STEEL_PIPE.get(), ModBlocks.FILTER_PIPE_BUNDLE.get()); // M68: and the bundle
        fluids(ModBlockEntities.POND_PUMP.get(),
                (be, side) -> be.fluidHandler()); // M71: water from the pipes tops the pond up
        energy(ModBlockEntities.POND_PUMP.get(),
                (be, side) -> org.overengineer.bettacraft.plumbing.DeviceEnergy.required() ? be.energy() : null); // M74: its water features
        fluids(ModBlockEntities.RESERVOIR.get(),
                (be, side) -> be.water());
        items(ModBlockEntities.CRUCIBLE.get(),
                (be, side) -> be.automation(side));
        energy(ModBlockEntities.CRUCIBLE.get(),
                (be, side) -> org.overengineer.bettacraft.crucible.CrucibleBlockEntity.energyOffered() ? be.energy() : null);
        energy(ModBlockEntities.WATER_PUMP.get(),
                (be, side) -> org.overengineer.bettacraft.plumbing.DeviceEnergy.required() ? be.energy() : null);
        energy(ModBlockEntities.FILTER_PUMP_HEAD.get(),
                (be, side) -> org.overengineer.bettacraft.plumbing.DeviceEnergy.required() ? be.energy() : null);
        energy(ModBlockEntities.WATER_CHANGER.get(),
                (be, side) -> org.overengineer.bettacraft.plumbing.DeviceEnergy.required() ? be.energy() : null);
        // M68 part B: the level sensor only measures (no FE); the controller's fresh water inlet and waste water outlet; the drain
        fluids(ModBlockEntities.WATER_CHANGER.get(),
                (be, side) -> be.fluidHandler(side));
        fluidBlocks((level, pos, state, be, side) -> org.overengineer.bettacraft.plumbing.DrainBlock.handler(level, pos, side), ModBlocks.DRAIN.get());
        // M23: the air pump forwards FE to the tank it serves
        energy(ModBlockEntities.AIR_PUMP.get(),
                (be, side) -> org.overengineer.bettacraft.tank.TankPower.anyRequired() ? new org.overengineer.bettacraft.tank.TankPower.Storage(be.getLevel(), be::tankBlockPos) : null);
    }

    /** M22.1, M25: full buckets of sea water and reverse osmosis water hold 1000 mB of their fluid (empty: a bucket). */
    static void buckets() {
        FluidStorage.ITEM.registerForItems((stack, ctx) -> new FullItemFluidStorage(ctx, Items.BUCKET,
                FluidVariant.of(org.overengineer.bettacraft.registry.ModFluids.SEA_WATER.get()), FluidConstants.BUCKET),
                org.overengineer.bettacraft.registry.ModItems.SEA_WATER_BUCKET.get());
        FluidStorage.ITEM.registerForItems((stack, ctx) -> new FullItemFluidStorage(ctx, Items.BUCKET,
                FluidVariant.of(org.overengineer.bettacraft.registry.ModFluids.RO_WATER.get()), FluidConstants.BUCKET),
                org.overengineer.bettacraft.registry.ModItems.RO_WATER_BUCKET.get());
        // an empty bucket takes them (NeoForge: the fluid types' buckets; Fabric registers this for vanilla fluids only)
        FluidStorage.combinedItemApiProvider(Items.BUCKET).register(ctx -> new net.fabricmc.fabric.api.transfer.v1.fluid.base.EmptyItemFluidStorage(ctx,
                org.overengineer.bettacraft.registry.ModItems.SEA_WATER_BUCKET.get(), org.overengineer.bettacraft.registry.ModFluids.SEA_WATER.get(), FluidConstants.BUCKET));
        FluidStorage.combinedItemApiProvider(Items.BUCKET).register(ctx -> new net.fabricmc.fabric.api.transfer.v1.fluid.base.EmptyItemFluidStorage(ctx,
                org.overengineer.bettacraft.registry.ModItems.RO_WATER_BUCKET.get(), org.overengineer.bettacraft.registry.ModFluids.RO_WATER.get(), FluidConstants.BUCKET));
    }

    private static <B extends BlockEntity> void items(BlockEntityType<B> type, BiFunction<B, Direction, @Nullable IItemHandler> f) {
        ItemStorage.SIDED.registerForBlockEntity((be, side) -> FabricTransfer.toFabric(f.apply(be, side),
                new FabricTransfer.LookupKey("items", be, be.getBlockPos().asLong(), side)), type);
    }

    private static <B extends BlockEntity> void fluids(BlockEntityType<B> type, BiFunction<B, Direction, @Nullable IFluidHandler> f) {
        FluidStorage.SIDED.registerForBlockEntity((be, side) -> FabricTransfer.toFabric(f.apply(be, side),
                new FabricTransfer.LookupKey("fluids", be, be.getBlockPos().asLong(), side)), type);
    }

    private static <B extends BlockEntity> void energy(BlockEntityType<B> type, BiFunction<B, Direction, @Nullable IEnergyStorage> f) {
        team.reborn.energy.api.EnergyStorage.SIDED.registerForBlockEntity((be, side) -> FabricTransfer.toFabric(f.apply(be, side),
                new FabricTransfer.LookupKey("energy", be, be.getBlockPos().asLong(), side)), type);
    }

    private static void fluidBlocks(BlockFn<IFluidHandler> f, Block... blocks) {
        FluidStorage.SIDED.registerForBlocks((level, pos, state, be, side) -> FabricTransfer.toFabric(f.apply(level, pos, state, be, side),
                new FabricTransfer.LookupKey("fluids", level, pos.asLong(), side)), blocks);
    }

    private static void energyBlocks(BlockFn<IEnergyStorage> f, Block... blocks) {
        team.reborn.energy.api.EnergyStorage.SIDED.registerForBlocks((level, pos, state, be, side) -> FabricTransfer.toFabric(f.apply(level, pos, state, be, side),
                new FabricTransfer.LookupKey("energy", level, pos.asLong(), side)), blocks);
    }
}
