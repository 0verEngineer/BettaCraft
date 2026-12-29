package org.overengineer.bettacraft.registry;

import java.util.function.Supplier;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.level.block.entity.BlockEntityType;
import org.overengineer.bettacraft.platform.registry.DeferredRegister;
import org.overengineer.bettacraft.BettaCraft;
import org.overengineer.bettacraft.tank.TankBlockEntity;

public final class ModBlockEntities {
    public static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES =
            DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, BettaCraft.MOD_ID);

    @SuppressWarnings("DataFlowIssue")
    public static final Supplier<BlockEntityType<TankBlockEntity>> TANK = BLOCK_ENTITIES.register("tank",
            () -> BlockEntityType.Builder.of(TankBlockEntity::new, ModBlocks.TANK.get()).build(null));

    @SuppressWarnings("DataFlowIssue")
    public static final Supplier<BlockEntityType<org.overengineer.bettacraft.equipment.FeederBlockEntity>> FEEDER = BLOCK_ENTITIES.register("feeder",
            () -> BlockEntityType.Builder.of(org.overengineer.bettacraft.equipment.FeederBlockEntity::new, ModBlocks.FEEDER.get()).build(null));

    @SuppressWarnings("DataFlowIssue")
    public static final Supplier<BlockEntityType<org.overengineer.bettacraft.equipment.ClipFeederBlockEntity>> CLIP_FEEDER = BLOCK_ENTITIES.register("clip_feeder",
            () -> BlockEntityType.Builder.of(org.overengineer.bettacraft.equipment.ClipFeederBlockEntity::new, ModBlocks.CLIP_FEEDER.get()).build(null));

    @SuppressWarnings("DataFlowIssue")
    public static final Supplier<BlockEntityType<org.overengineer.bettacraft.tank.interior.InteriorFloorBlockEntity>> INTERIOR_FLOOR = BLOCK_ENTITIES.register("interior_floor",
            () -> BlockEntityType.Builder.of(org.overengineer.bettacraft.tank.interior.InteriorFloorBlockEntity::new, ModBlocks.INTERIOR_FLOOR.get()).build(null));

    @SuppressWarnings("DataFlowIssue")
    public static final Supplier<BlockEntityType<org.overengineer.bettacraft.equipment.ExternalFilterBlockEntity>> EXTERNAL_FILTER = BLOCK_ENTITIES.register("external_filter",
            () -> BlockEntityType.Builder.of(org.overengineer.bettacraft.equipment.ExternalFilterBlockEntity::new, ModBlocks.EXTERNAL_FILTER.get()).build(null));

    @SuppressWarnings("DataFlowIssue")
    public static final Supplier<BlockEntityType<org.overengineer.bettacraft.equipment.CabinetBlockEntity>> CABINET = BLOCK_ENTITIES.register("cabinet",
            () -> BlockEntityType.Builder.of(org.overengineer.bettacraft.equipment.CabinetBlockEntity::new, ModBlocks.CABINET.get()).build(null));

    @SuppressWarnings("DataFlowIssue")
    public static final Supplier<BlockEntityType<org.overengineer.bettacraft.food.CultureTubBlockEntity>> CULTURE_TUB = BLOCK_ENTITIES.register("culture_tub",
            () -> BlockEntityType.Builder.of(org.overengineer.bettacraft.food.CultureTubBlockEntity::new, ModBlocks.LARVA_TUB.get(),
                    ModBlocks.ARTEMIA_HATCHERY.get()).build(null));

    @SuppressWarnings("DataFlowIssue")
    public static final Supplier<BlockEntityType<org.overengineer.bettacraft.equipment.AirStoneBlockEntity>> AIR_STONE = BLOCK_ENTITIES.register("air_stone",
            () -> BlockEntityType.Builder.of(org.overengineer.bettacraft.equipment.AirStoneBlockEntity::new, ModBlocks.AIR_STONE.get()).build(null));

    @SuppressWarnings("DataFlowIssue")
    public static final Supplier<BlockEntityType<org.overengineer.bettacraft.equipment.AirPumpBlockEntity>> AIR_PUMP = BLOCK_ENTITIES.register("air_pump",
            () -> BlockEntityType.Builder.of(org.overengineer.bettacraft.equipment.AirPumpBlockEntity::new, ModBlocks.AIR_PUMP.get()).build(null));

    // M24
    @SuppressWarnings("DataFlowIssue")
    public static final Supplier<BlockEntityType<org.overengineer.bettacraft.crucible.CrucibleBlockEntity>> CRUCIBLE = BLOCK_ENTITIES.register("crucible",
            () -> BlockEntityType.Builder.of(org.overengineer.bettacraft.crucible.CrucibleBlockEntity::new, ModBlocks.CRUCIBLE.get()).build(null));
    @SuppressWarnings("DataFlowIssue")
    public static final Supplier<BlockEntityType<org.overengineer.bettacraft.plumbing.WaterPumpBlockEntity>> WATER_PUMP = BLOCK_ENTITIES.register("water_pump",
            () -> BlockEntityType.Builder.of(org.overengineer.bettacraft.plumbing.WaterPumpBlockEntity::new, ModBlocks.WATER_PUMP.get()).build(null));
    @SuppressWarnings("DataFlowIssue")
    public static final Supplier<BlockEntityType<org.overengineer.bettacraft.plumbing.ReservoirBlockEntity>> RESERVOIR = BLOCK_ENTITIES.register("reservoir",
            () -> BlockEntityType.Builder.of(org.overengineer.bettacraft.plumbing.ReservoirBlockEntity::new, ModBlocks.RESERVOIR.get()).build(null));
    @SuppressWarnings("DataFlowIssue")
    public static final Supplier<BlockEntityType<org.overengineer.bettacraft.plumbing.LevelSensorBlockEntity>> LEVEL_SENSOR = BLOCK_ENTITIES.register("level_sensor",
            () -> BlockEntityType.Builder.of(org.overengineer.bettacraft.plumbing.LevelSensorBlockEntity::new, ModBlocks.LEVEL_SENSOR.get()).build(null));
    @SuppressWarnings("DataFlowIssue")
    public static final Supplier<BlockEntityType<org.overengineer.bettacraft.plumbing.WaterChangerBlockEntity>> WATER_CHANGER = BLOCK_ENTITIES.register("water_change_controller",
            () -> BlockEntityType.Builder.of(org.overengineer.bettacraft.plumbing.WaterChangerBlockEntity::new, ModBlocks.WATER_CHANGE_CONTROLLER.get()).build(null));
    @SuppressWarnings("DataFlowIssue")
    public static final Supplier<BlockEntityType<org.overengineer.bettacraft.filter.FilterChamberBlockEntity>> FILTER_CHAMBER = BLOCK_ENTITIES.register("filter_chamber",
            () -> BlockEntityType.Builder.of(org.overengineer.bettacraft.filter.FilterChamberBlockEntity::new, ModBlocks.FILTER_CHAMBER.get()).build(null));
    @SuppressWarnings("DataFlowIssue")
    public static final Supplier<BlockEntityType<org.overengineer.bettacraft.filter.FilterPumpHeadBlockEntity>> FILTER_PUMP_HEAD = BLOCK_ENTITIES.register("filter_pump_head",
            () -> BlockEntityType.Builder.of(org.overengineer.bettacraft.filter.FilterPumpHeadBlockEntity::new, ModBlocks.FILTER_PUMP_HEAD.get()).build(null));

    @SuppressWarnings("DataFlowIssue")
    /** M68: every pipe and the bundle; the id of the M40 filter pipes' block entity, so their data loads (the water ports' too). */
    public static final Supplier<BlockEntityType<org.overengineer.bettacraft.plumbing.PipeBlockEntity>> PIPE = BLOCK_ENTITIES.register("filter_pipe",
            () -> BlockEntityType.Builder.of(org.overengineer.bettacraft.plumbing.PipeBlockEntity::new, ModBlocks.GLASS_PIPE.get(),
                    ModBlocks.STAINLESS_STEEL_PIPE.get(), ModBlocks.FILTER_PIPE_BUNDLE.get()).build(null));

    // M25
    @SuppressWarnings("DataFlowIssue")
    public static final Supplier<BlockEntityType<org.overengineer.bettacraft.co2.BioCo2BlockEntity>> BIO_CO2 = BLOCK_ENTITIES.register("bio_co2",
            () -> BlockEntityType.Builder.of(org.overengineer.bettacraft.co2.BioCo2BlockEntity::new, ModBlocks.BIO_CO2.get()).build(null));
    @SuppressWarnings("DataFlowIssue")
    public static final Supplier<BlockEntityType<org.overengineer.bettacraft.containers.PlacedCanisterBlockEntity>> PLACED_CANISTER = BLOCK_ENTITIES.register("placed_water_canister",
            () -> BlockEntityType.Builder.of(org.overengineer.bettacraft.containers.PlacedCanisterBlockEntity::new, ModBlocks.PLACED_CANISTER.get()).build(null)); // M84.2 (F20 d)
    @SuppressWarnings("DataFlowIssue")
    public static final Supplier<BlockEntityType<org.overengineer.bettacraft.co2.Co2CylinderBlockEntity>> CO2_CYLINDER = BLOCK_ENTITIES.register("co2_cylinder",
            () -> BlockEntityType.Builder.of(org.overengineer.bettacraft.co2.Co2CylinderBlockEntity::new, ModBlocks.CO2_CYLINDER.get()).build(null));
    @SuppressWarnings("DataFlowIssue")
    public static final Supplier<BlockEntityType<org.overengineer.bettacraft.co2.Co2StationBlockEntity>> CO2_STATION = BLOCK_ENTITIES.register("co2_station",
            () -> BlockEntityType.Builder.of(org.overengineer.bettacraft.co2.Co2StationBlockEntity::new, ModBlocks.CO2_STATION.get()).build(null));
    @SuppressWarnings("DataFlowIssue")
    public static final Supplier<BlockEntityType<org.overengineer.bettacraft.osmosis.RoUnitBlockEntity>> RO_UNIT = BLOCK_ENTITIES.register("ro_unit",
            () -> BlockEntityType.Builder.of(org.overengineer.bettacraft.osmosis.RoUnitBlockEntity::new, ModBlocks.RO_UNIT.get()).build(null));

    @SuppressWarnings("DataFlowIssue")
    public static final Supplier<BlockEntityType<org.overengineer.bettacraft.terrarium.MisterBlockEntity>> MISTER = BLOCK_ENTITIES.register("mister",
            () -> BlockEntityType.Builder.of(org.overengineer.bettacraft.terrarium.MisterBlockEntity::new, ModBlocks.MISTER.get()).build(null)); // M31
    @SuppressWarnings("DataFlowIssue")
    public static final Supplier<BlockEntityType<org.overengineer.bettacraft.terrarium.ThermoHygrometerBlockEntity>> THERMO_HYGROMETER = BLOCK_ENTITIES.register("thermo_hygrometer",
            () -> BlockEntityType.Builder.of(org.overengineer.bettacraft.terrarium.ThermoHygrometerBlockEntity::new, ModBlocks.THERMO_HYGROMETER.get()).build(null));

    @SuppressWarnings("DataFlowIssue")
    public static final Supplier<BlockEntityType<org.overengineer.bettacraft.reef.DosingPumpBlockEntity>> DOSING_PUMP = BLOCK_ENTITIES.register("dosing_pump",
            () -> BlockEntityType.Builder.of(org.overengineer.bettacraft.reef.DosingPumpBlockEntity::new, ModBlocks.DOSING_PUMP.get()).build(null));

    @SuppressWarnings("DataFlowIssue")
    public static final Supplier<BlockEntityType<org.overengineer.bettacraft.reef.CalciumReactorBlockEntity>> CALCIUM_REACTOR = BLOCK_ENTITIES.register("calcium_reactor",
            () -> BlockEntityType.Builder.of(org.overengineer.bettacraft.reef.CalciumReactorBlockEntity::new, ModBlocks.CALCIUM_REACTOR.get()).build(null)); // M49

    @SuppressWarnings("DataFlowIssue")
    public static final Supplier<BlockEntityType<org.overengineer.bettacraft.food.LiveCultureBlockEntity>> LIVE_CULTURE = BLOCK_ENTITIES.register("live_culture",
            () -> BlockEntityType.Builder.of(org.overengineer.bettacraft.food.LiveCultureBlockEntity::new, ModBlocks.TUBIFEX_DISH.get(), ModBlocks.DAPHNIA_BARREL.get()).build(null));
    /** M79.6: culture jars on a block. */
    @SuppressWarnings("DataFlowIssue")
    public static final Supplier<BlockEntityType<org.overengineer.bettacraft.food.CultureJarsBlockEntity>> CULTURE_JARS = BLOCK_ENTITIES.register("culture_jars",
            () -> BlockEntityType.Builder.of(org.overengineer.bettacraft.food.CultureJarsBlockEntity::new, ModBlocks.CULTURE_JARS.get()).build(null));
    @SuppressWarnings("DataFlowIssue")
    public static final Supplier<BlockEntityType<org.overengineer.bettacraft.food.LiveFoodPumpBlockEntity>> LIVE_FOOD_PUMP = BLOCK_ENTITIES.register("live_food_pump",
            () -> BlockEntityType.Builder.of(org.overengineer.bettacraft.food.LiveFoodPumpBlockEntity::new, ModBlocks.LIVE_FOOD_PUMP.get()).build(null));

    @SuppressWarnings("DataFlowIssue")
    public static final Supplier<BlockEntityType<org.overengineer.bettacraft.food.FoodMakerBlockEntity>> FOOD_MAKER = BLOCK_ENTITIES.register("food_maker",
            () -> BlockEntityType.Builder.of(org.overengineer.bettacraft.food.FoodMakerBlockEntity::new, ModBlocks.FOOD_MAKER.get()).build(null));

    @SuppressWarnings("DataFlowIssue")
    public static final Supplier<BlockEntityType<org.overengineer.bettacraft.fertilizer.FertilizerMakerBlockEntity>> FERTILIZER_MAKER = BLOCK_ENTITIES.register("fertilizer_maker",
            () -> BlockEntityType.Builder.of(org.overengineer.bettacraft.fertilizer.FertilizerMakerBlockEntity::new, ModBlocks.FERTILIZER_MAKER.get()).build(null)); // M37

    @SuppressWarnings("DataFlowIssue")
    public static final Supplier<BlockEntityType<org.overengineer.bettacraft.monitor.MonitorBlockEntity>> MONITOR = BLOCK_ENTITIES.register("monitor",
            () -> BlockEntityType.Builder.of(org.overengineer.bettacraft.monitor.MonitorBlockEntity::new, ModBlocks.MONITOR.get()).build(null)); // M27

    @SuppressWarnings("DataFlowIssue")
    public static final Supplier<BlockEntityType<org.overengineer.bettacraft.pond.PondPumpBlockEntity>> POND_PUMP = BLOCK_ENTITIES.register("pond_pump",
            () -> BlockEntityType.Builder.of(org.overengineer.bettacraft.pond.PondPumpBlockEntity::new, ModBlocks.POND_PUMP.get()).build(null)); // M71

    /** M74: the water features of a pond (spout, waterfall stone, garden fountain). */
    @SuppressWarnings("DataFlowIssue")
    public static final Supplier<BlockEntityType<org.overengineer.bettacraft.pond.feature.WaterFeatureBlockEntity>> WATER_FEATURE = BLOCK_ENTITIES.register("water_feature",
            () -> BlockEntityType.Builder.of(org.overengineer.bettacraft.pond.feature.WaterFeatureBlockEntity::new,
                    ModBlocks.WATER_SPOUT.get(), ModBlocks.WATERFALL_STONE.get(), ModBlocks.GARDEN_FOUNTAIN.get()).build(null));

    public static void register() {
        BLOCK_ENTITIES.addAlias("filter_port", "filter_pipe"); // M68: the filter's water ports are steel pipes now
        BLOCK_ENTITIES.register();
    }

    private ModBlockEntities() {}
}
