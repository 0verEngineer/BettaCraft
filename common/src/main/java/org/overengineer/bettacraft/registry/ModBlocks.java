package org.overengineer.bettacraft.registry;

import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;
import org.overengineer.bettacraft.platform.registry.DeferredBlock;
import org.overengineer.bettacraft.platform.registry.DeferredRegister;
import org.overengineer.bettacraft.BettaCraft;
import org.overengineer.bettacraft.equipment.FeederBlock;
import org.overengineer.bettacraft.equipment.TankLightBlock;
import org.overengineer.bettacraft.tank.TankBlock;
import org.overengineer.bettacraft.tank.interior.InteriorFloorBlock;
import org.overengineer.bettacraft.tank.interior.InteriorWallBlock;

public final class ModBlocks {
    public static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(BettaCraft.MOD_ID);

    public static final DeferredBlock<TankBlock> TANK = BLOCKS.register("tank", () -> new TankBlock(BlockBehaviour.Properties.of()
            .mapColor(MapColor.NONE)
            .strength(0.3F) // like glass (hardness and blast resistance)
            .sound(SoundType.GLASS)
            .noOcclusion()
            .pushReaction(PushReaction.IMMOVEABLE)
            .isValidSpawn((s, l, p, e) -> false)
            .isRedstoneConductor((s, l, p) -> false)
            .isSuffocating((s, l, p) -> false)
            .isViewBlocking((s, l, p, box) -> false)));

    /** Automatic feeder on top of a tank. */
    public static final DeferredBlock<FeederBlock> FEEDER = BLOCKS.register("feeder", () -> new FeederBlock(BlockBehaviour.Properties.of()
            .mapColor(MapColor.METAL)
            .strength(1.5F, 6.0F)
            .sound(SoundType.METAL)
            .noOcclusion()));

    /** M21.5: clip-on feeder on the side of the glass (top edge). */
    public static final DeferredBlock<org.overengineer.bettacraft.equipment.ClipFeederBlock> CLIP_FEEDER = BLOCKS.register("clip_feeder",
            () -> new org.overengineer.bettacraft.equipment.ClipFeederBlock(BlockBehaviour.Properties.of()
                    .mapColor(MapColor.METAL).strength(1.0F, 6.0F).sound(SoundType.METAL).noOcclusion().pushReaction(PushReaction.POPPED)));

    /** Light bar for tanks: light level 15, switched off by redstone. */
    public static final DeferredBlock<TankLightBlock> TANK_LIGHT = BLOCKS.register("tank_light", () -> new TankLightBlock(BlockBehaviour.Properties.of()
            .mapColor(MapColor.METAL)
            .strength(0.8F)
            .sound(SoundType.METAL)
            .noOcclusion()
            .lightLevel(TankLightBlock::lightLevel)
            .isRedstoneConductor((s, l, p) -> false)));

    /** Heater rod in a tank interior (PLAN 7.3), one block per segment. */
    public static final DeferredBlock<org.overengineer.bettacraft.equipment.SegmentBlock> HEATER_SEGMENT = BLOCKS.register("heater_segment",
            () -> new org.overengineer.bettacraft.equipment.SegmentBlock(org.overengineer.bettacraft.equipment.SegmentBlock.Kind.HEATER, () -> ModItems.HEATER_SMALL.get(), BlockBehaviour.Properties.of()
                    .mapColor(MapColor.COLOR_ORANGE).strength(0.3F).sound(SoundType.GLASS).noLootTable().lightLevel(s -> 3)
                    .pushReaction(PushReaction.IMMOVEABLE)));

    /** Cooler rod in a tank interior (M9), one block per segment. */
    public static final DeferredBlock<org.overengineer.bettacraft.equipment.SegmentBlock> COOLER_SEGMENT = BLOCKS.register("cooler_segment",
            () -> new org.overengineer.bettacraft.equipment.SegmentBlock(org.overengineer.bettacraft.equipment.SegmentBlock.Kind.COOLER, () -> ModItems.COOLER_SMALL.get(), BlockBehaviour.Properties.of()
                    .mapColor(MapColor.COLOR_LIGHT_BLUE).strength(0.3F).sound(SoundType.GLASS).noLootTable().lightLevel(s -> 2)
                    .pushReaction(PushReaction.IMMOVEABLE)));

    /** Internal filter box in a tank interior (PLAN 7.3). */
    public static final DeferredBlock<org.overengineer.bettacraft.equipment.SegmentBlock> FILTER_SEGMENT = BLOCKS.register("filter_segment",
            () -> new org.overengineer.bettacraft.equipment.DeviceSegmentBlock(org.overengineer.bettacraft.equipment.SegmentBlock.Kind.FILTER, () -> ModItems.INTERNAL_FILTER.get(), BlockBehaviour.Properties.of()
                    .mapColor(MapColor.COLOR_GRAY).strength(0.5F).sound(SoundType.METAL).noLootTable().pushReaction(PushReaction.IMMOVEABLE)));

    /** External filter next to a tank (PLAN 6.2), two heater slots. */
    public static final DeferredBlock<org.overengineer.bettacraft.equipment.ExternalFilterBlock> EXTERNAL_FILTER = BLOCKS.register("external_filter",
            () -> new org.overengineer.bettacraft.equipment.ExternalFilterBlock(BlockBehaviour.Properties.of()
                    .mapColor(MapColor.COLOR_GRAY).strength(1.0F, 6.0F).sound(SoundType.METAL).noOcclusion()
                    .isRedstoneConductor((s, l, p) -> false)));

    /** Aquarium cabinet of any planks (PLAN 6.5). */
    public static final DeferredBlock<org.overengineer.bettacraft.equipment.CabinetBlock> CABINET = BLOCKS.register("cabinet",
            () -> new org.overengineer.bettacraft.equipment.CabinetBlock(BlockBehaviour.Properties.of()
                    .mapColor(MapColor.WOOD).strength(2.5F).sound(SoundType.WOOD).ignitedByLava()));

    /** Glass lid on top of a tank (M9): stops evaporation from the block below. */
    public static final DeferredBlock<org.overengineer.bettacraft.equipment.TankLidBlock> TANK_LID = BLOCKS.register("tank_lid",
            () -> new org.overengineer.bettacraft.equipment.TankLidBlock(BlockBehaviour.Properties.of()
                    .mapColor(MapColor.NONE).strength(0.3F).sound(SoundType.GLASS).noOcclusion()
                    .isRedstoneConductor((s, l, p) -> false).isSuffocating((s, l, p) -> false).isViewBlocking((s, l, p, box) -> false)));

    /** Larva tub (M9): breeds mosquito larvae under the open sky. */
    public static final DeferredBlock<org.overengineer.bettacraft.food.CultureTubBlock> LARVA_TUB = BLOCKS.register("larva_tub",
            () -> new org.overengineer.bettacraft.food.CultureTubBlock(org.overengineer.bettacraft.food.CultureTubBlock.Kind.LARVAE, BlockBehaviour.Properties.of()
                    .mapColor(MapColor.WOOD).strength(1.5F).sound(SoundType.WOOD).noOcclusion().ignitedByLava()));

    /** M84 (F2): the food bench, the hired aquarist's work place for live food (benches side by side join into one table). */
    public static final DeferredBlock<org.overengineer.bettacraft.food.FoodBenchBlock> FOOD_BENCH = BLOCKS.register("food_bench",
            () -> new org.overengineer.bettacraft.food.FoodBenchBlock(BlockBehaviour.Properties.of()
                    .mapColor(MapColor.WOOD).strength(2.0F).sound(SoundType.WOOD).noOcclusion().ignitedByLava()));

    /** Artemia hatchery (M9): hatches artemia nauplii in salt water with light. */
    public static final DeferredBlock<org.overengineer.bettacraft.food.CultureTubBlock> ARTEMIA_HATCHERY = BLOCKS.register("artemia_hatchery",
            () -> new org.overengineer.bettacraft.food.CultureTubBlock(org.overengineer.bettacraft.food.CultureTubBlock.Kind.ARTEMIA, BlockBehaviour.Properties.of()
                    .mapColor(MapColor.COLOR_LIGHT_GRAY).strength(1.0F).sound(SoundType.GLASS).noOcclusion()
                    .isRedstoneConductor((s, l, p) -> false)));

    /** Floor of a tank interior; can carry a substrate look (PLAN 7.2). Unbreakable. */
    public static final DeferredBlock<InteriorFloorBlock> INTERIOR_FLOOR = BLOCKS.register("interior_floor", () -> new InteriorFloorBlock(
            BlockBehaviour.Properties.of()
                    .mapColor(MapColor.SAND)
                    .strength(-1.0F, 3600000.0F)
                    .noLootTable()
                    .isValidSpawn((s, l, p, e) -> false)
                    .pushReaction(PushReaction.IMMOVEABLE)));

    /** Invisible, unbreakable wall bounding a tank interior. */
    public static final DeferredBlock<InteriorWallBlock> INTERIOR_WALL = BLOCKS.register("interior_wall", () -> new InteriorWallBlock(
            BlockBehaviour.Properties.of()
                    .mapColor(MapColor.NONE)
                    .strength(-1.0F, 3600000.0F)
                    .noLootTable()
                    .noOcclusion()
                    .isValidSpawn((s, l, p, e) -> false)
                    .isRedstoneConductor((s, l, p) -> false)
                    .isSuffocating((s, l, p) -> false)
                    .isViewBlocking((s, l, p, box) -> false)
                    .pushReaction(PushReaction.IMMOVEABLE)));

    /** M13: aquarium plants of the tank interior, one block per species (parts and redness as states). */
    public static final java.util.Map<org.overengineer.bettacraft.plants.PlantSpecies,
            DeferredBlock<org.overengineer.bettacraft.plants.AquaticPlantBlock>> AQUATIC_PLANTS = aquaticPlants();

    private static java.util.Map<org.overengineer.bettacraft.plants.PlantSpecies, DeferredBlock<org.overengineer.bettacraft.plants.AquaticPlantBlock>> aquaticPlants() {
        var m = new java.util.EnumMap<org.overengineer.bettacraft.plants.PlantSpecies, DeferredBlock<org.overengineer.bettacraft.plants.AquaticPlantBlock>>(
                org.overengineer.bettacraft.plants.PlantSpecies.class);
        for (var sp : org.overengineer.bettacraft.plants.PlantSpecies.values()) {
            m.put(sp, BLOCKS.register(sp.id(), () -> {
                var props = BlockBehaviour.Properties.of()
                        .mapColor(MapColor.PLANT).strength(0.2F).sound(SoundType.WET_GRASS).noCollision().noOcclusion().noLootTable()
                        .isValidSpawn((s, l, p, e) -> false).isSuffocating((s, l, p) -> false).isViewBlocking((s, l, p, box) -> false)
                        .isRedstoneConductor((s, l, p) -> false).pushReaction(PushReaction.POPPED);
                // M79.6: epiphytes and mosses also know the face they sit on
                return org.overengineer.bettacraft.plants.PlantAttach.attachable(sp) ? new org.overengineer.bettacraft.plants.AttachedPlantBlock(sp, props)
                        : new org.overengineer.bettacraft.plants.AquaticPlantBlock(sp, props);
            }));
        }
        return java.util.Collections.unmodifiableMap(m);
    }

    /** M19: fired clay of a spawning cave (decoration for the tank interior; plecos breed in it). */
    public static final DeferredBlock<net.minecraft.world.level.block.Block> SPAWNING_CAVE = BLOCKS.register("spawning_cave",
            () -> new net.minecraft.world.level.block.Block(BlockBehaviour.Properties.of().mapColor(MapColor.TERRACOTTA_ORANGE)
                    .strength(0.8F).sound(SoundType.DECORATED_POT)));

    /** M19: wool strands of a spawning mop (tetras and rasboras spawn into it; the adults do not reach the eggs). */
    public static final DeferredBlock<org.overengineer.bettacraft.tankmates.SpawningMopBlock> SPAWNING_MOP = BLOCKS.register("spawning_mop",
            () -> new org.overengineer.bettacraft.tankmates.SpawningMopBlock(BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_GREEN)
                    .strength(0.2F).sound(SoundType.WOOL).noCollision().noOcclusion()
                    .isValidSpawn((s, l, p, e) -> false).isSuffocating((s, l, p) -> false).isViewBlocking((s, l, p, box) -> false)
                    .isRedstoneConductor((s, l, p) -> false).pushReaction(PushReaction.POPPED)));

    // ------------------------------------------------------------------ M20 reef tanks

    /** M20: flow pump in a tank interior (a small box with a jet like the internal filter): water movement for the corals. */
    public static final DeferredBlock<org.overengineer.bettacraft.equipment.SegmentBlock> PUMP_SEGMENT = BLOCKS.register("flow_pump_segment",
            () -> new org.overengineer.bettacraft.equipment.DeviceSegmentBlock(org.overengineer.bettacraft.equipment.SegmentBlock.Kind.PUMP, () -> ModItems.FLOW_PUMP.get(), BlockBehaviour.Properties.of()
                    .mapColor(MapColor.COLOR_BLACK).strength(0.5F).sound(SoundType.METAL).noLootTable().pushReaction(PushReaction.IMMOVEABLE)));

    /** M20: protein skimmer hanging on a tank like the external filter: cleans salt water (no effect in fresh water). */
    public static final DeferredBlock<org.overengineer.bettacraft.reef.ProteinSkimmerBlock> PROTEIN_SKIMMER = BLOCKS.register("protein_skimmer",
            () -> new org.overengineer.bettacraft.reef.ProteinSkimmerBlock(BlockBehaviour.Properties.of()
                    .mapColor(MapColor.COLOR_GRAY).strength(1.0F, 6.0F).sound(SoundType.METAL).noOcclusion()
                    .isRedstoneConductor((s, l, p) -> false)));

    /** M20: porous reef rock (aragonite) for the rock work of a reef tank; corals are glued onto it. */
    public static final DeferredBlock<net.minecraft.world.level.block.Block> REEF_ROCK = BLOCKS.register("reef_rock",
            () -> new net.minecraft.world.level.block.Block(BlockBehaviour.Properties.of().mapColor(MapColor.TERRACOTTA_WHITE)
                    .strength(1.2F, 3.0F).sound(SoundType.CALCITE).requiresCorrectToolForDrops()));

    /** M20: live rock: reef rock with coralline algae and bacteria; in salt water it cleans like a filter. */
    public static final DeferredBlock<net.minecraft.world.level.block.Block> LIVE_ROCK = BLOCKS.register("live_rock",
            () -> new net.minecraft.world.level.block.Block(BlockBehaviour.Properties.of().mapColor(MapColor.TERRACOTTA_MAGENTA)
                    .strength(1.2F, 3.0F).sound(SoundType.CALCITE).requiresCorrectToolForDrops()));

    /** M22.3: the corals of the mod growing wild in warm ocean reefs (full size, waterlogged; shears cut a frag). */
    public static final java.util.Map<org.overengineer.bettacraft.plants.PlantSpecies,
            DeferredBlock<org.overengineer.bettacraft.reef.WildCoralBlock>> WILD_CORALS = wildCorals();

    private static java.util.Map<org.overengineer.bettacraft.plants.PlantSpecies, DeferredBlock<org.overengineer.bettacraft.reef.WildCoralBlock>> wildCorals() {
        var m = new java.util.EnumMap<org.overengineer.bettacraft.plants.PlantSpecies, DeferredBlock<org.overengineer.bettacraft.reef.WildCoralBlock>>(
                org.overengineer.bettacraft.plants.PlantSpecies.class);
        for (var sp : org.overengineer.bettacraft.plants.PlantSpecies.values()) {
            if (!sp.form().coral()) continue;
            m.put(sp, BLOCKS.register("wild_" + sp.id(), () -> new org.overengineer.bettacraft.reef.WildCoralBlock(sp, BlockBehaviour.Properties.of()
                    .mapColor(net.minecraft.world.level.material.MapColor.COLOR_PINK).noCollision().instabreak().randomTicks()
                    .sound(net.minecraft.world.level.block.SoundType.WET_GRASS).pushReaction(net.minecraft.world.level.material.PushReaction.POPPED))));
        }
        return java.util.Collections.unmodifiableMap(m);
    }

    /**
     * M28.1: the aquarium plants growing wild in the world, one block per growth form with the species as state (shears
     * cut a cutting, it grows back; no items).
     */
    public static final java.util.Map<org.overengineer.bettacraft.plants.wild.WildPlantKind,
            DeferredBlock<org.overengineer.bettacraft.plants.wild.WildPlantBlock>> WILD_PLANTS = wildPlants();

    private static java.util.Map<org.overengineer.bettacraft.plants.wild.WildPlantKind, DeferredBlock<org.overengineer.bettacraft.plants.wild.WildPlantBlock>> wildPlants() {
        var m = new java.util.EnumMap<org.overengineer.bettacraft.plants.wild.WildPlantKind, DeferredBlock<org.overengineer.bettacraft.plants.wild.WildPlantBlock>>(
                org.overengineer.bettacraft.plants.wild.WildPlantKind.class);
        for (var k : org.overengineer.bettacraft.plants.wild.WildPlantKind.values()) {
            m.put(k, BLOCKS.register(k.id(), () -> {
                var p = BlockBehaviour.Properties.of().mapColor(MapColor.PLANT).noCollision().instabreak().randomTicks()
                        .sound(SoundType.WET_GRASS).pushReaction(PushReaction.POPPED).noLootTable();
                if (k != org.overengineer.bettacraft.plants.wild.WildPlantKind.MOSS && k != org.overengineer.bettacraft.plants.wild.WildPlantKind.CARPET) {
                    p = p.offsetType(BlockBehaviour.OffsetType.XZ);
                }
                return switch (k) {
                    case EPIPHYTE -> new org.overengineer.bettacraft.plants.wild.WildPlantBlock.Epiphyte(p);
                    case MOSS -> new org.overengineer.bettacraft.plants.wild.WildPlantBlock.Moss(p);
                    case ROSETTE -> new org.overengineer.bettacraft.plants.wild.WildPlantBlock.Rosette(p);
                    case STEM -> new org.overengineer.bettacraft.plants.wild.WildPlantBlock.Stem(p);
                    case CARPET -> new org.overengineer.bettacraft.plants.wild.WildPlantBlock.Carpet(p);
                };
            }));
        }
        return java.util.Collections.unmodifiableMap(m);
    }

    /**
     * M56: the terrarium plants in the world, one block per species: wild in their biomes or planted as decoration (no item:
     * the plant item plants it outside a tank; shears cut a cutting, it grows back).
     */
    public static final java.util.Map<org.overengineer.bettacraft.plants.PlantSpecies,
            DeferredBlock<org.overengineer.bettacraft.plants.wild.WildLandPlantBlock>> WILD_LAND_PLANTS = wildLandPlants();

    private static java.util.Map<org.overengineer.bettacraft.plants.PlantSpecies, DeferredBlock<org.overengineer.bettacraft.plants.wild.WildLandPlantBlock>> wildLandPlants() {
        var m = new java.util.EnumMap<org.overengineer.bettacraft.plants.PlantSpecies, DeferredBlock<org.overengineer.bettacraft.plants.wild.WildLandPlantBlock>>(
                org.overengineer.bettacraft.plants.PlantSpecies.class);
        for (var sp : org.overengineer.bettacraft.plants.PlantSpecies.values()) {
            if (!sp.land()) continue;
            var look = org.overengineer.bettacraft.plants.wild.LandLook.of(sp);
            m.put(sp, BLOCKS.register("wild_" + sp.id(), () -> {
                var p = BlockBehaviour.Properties.of().mapColor(sp.form() == org.overengineer.bettacraft.plants.PlantSpecies.Form.CACTUS ? MapColor.COLOR_GREEN : MapColor.PLANT)
                        .noCollision().instabreak().randomTicks().sound(sp.form() == org.overengineer.bettacraft.plants.PlantSpecies.Form.MOSS ? SoundType.MOSS : SoundType.GRASS)
                        .pushReaction(PushReaction.POPPED).noLootTable();
                if (look.model != org.overengineer.bettacraft.plants.wild.LandLook.Model.MOSS && look.model != org.overengineer.bettacraft.plants.wild.LandLook.Model.CARPET) {
                    p = p.offsetType(BlockBehaviour.OffsetType.XZ);
                }
                return new org.overengineer.bettacraft.plants.wild.WildLandPlantBlock(sp, p);
            }));
        }
        return java.util.Collections.unmodifiableMap(m);
    }

    /** M28.1: a patch of a floating plant on calm water (like a lily pad; the type as state, no item). */
    public static final DeferredBlock<org.overengineer.bettacraft.plants.wild.WildFloatingPlantBlock> WILD_FLOATING_PLANT = BLOCKS.register(
            "wild_floating_plant", () -> new org.overengineer.bettacraft.plants.wild.WildFloatingPlantBlock(BlockBehaviour.Properties.of()
                    .mapColor(MapColor.PLANT).instabreak().sound(SoundType.LILY_PAD).noOcclusion().noLootTable().pushReaction(PushReaction.POPPED)));

    /**
     * M71 part C: the pond plants, one block per {@link org.overengineer.bettacraft.pond.plants.PondPlant} (its item places it):
     * floating leaves on the water, tall plants with the foot in shallow water or on the bank, low and submerged ones.
     */
    public static final java.util.Map<org.overengineer.bettacraft.pond.plants.PondPlant, DeferredBlock<Block>> POND_PLANTS = pondPlants();

    private static java.util.Map<org.overengineer.bettacraft.pond.plants.PondPlant, DeferredBlock<Block>> pondPlants() {
        var m = new java.util.EnumMap<org.overengineer.bettacraft.pond.plants.PondPlant, DeferredBlock<Block>>(org.overengineer.bettacraft.pond.plants.PondPlant.class);
        for (var pp : org.overengineer.bettacraft.pond.plants.PondPlant.values()) {
            m.put(pp, BLOCKS.register(pp.id(), () -> {
                var p = BlockBehaviour.Properties.of().mapColor(MapColor.PLANT).instabreak().randomTicks().noLootTable().pushReaction(PushReaction.POPPED);
                return switch (pp.form()) {
                    case FLOATING -> new org.overengineer.bettacraft.pond.plants.PondFloatingPlantBlock(pp, p.sound(SoundType.LILY_PAD).noOcclusion());
                    case TALL -> new org.overengineer.bettacraft.pond.plants.PondTallPlantBlock(pp, p.noCollision().sound(SoundType.GRASS)
                            .offsetType(BlockBehaviour.OffsetType.XZ).ignitedByLava());
                    case LOW -> new org.overengineer.bettacraft.pond.plants.PondLowPlantBlock(pp, p.noCollision().sound(SoundType.GRASS)
                            .offsetType(BlockBehaviour.OffsetType.XZ));
                    case SUBMERGED -> new org.overengineer.bettacraft.pond.plants.PondLowPlantBlock(pp, p.noCollision().sound(SoundType.WET_GRASS)
                            .offsetType(BlockBehaviour.OffsetType.XZ));
                };
            }));
        }
        return java.util.Collections.unmodifiableMap(m);
    }

    // ------------------------------------------------------------------ M23 aeration, internal filters, LED tiers

    /** M23: air-driven sponge filter in a tank interior (needs an air pump). */
    public static final DeferredBlock<org.overengineer.bettacraft.equipment.DeviceSegmentBlock> SPONGE_FILTER_SEGMENT = BLOCKS.register("sponge_filter_segment",
            () -> new org.overengineer.bettacraft.equipment.DeviceSegmentBlock(org.overengineer.bettacraft.equipment.SegmentBlock.Kind.SPONGE_FILTER, () -> ModItems.SPONGE_FILTER.get(), BlockBehaviour.Properties.of()
                    .mapColor(MapColor.COLOR_BLACK).strength(0.4F).sound(SoundType.WOOL).noLootTable().pushReaction(PushReaction.IMMOVEABLE)));

    /** M23: motor corner filter in a tank interior. */
    public static final DeferredBlock<org.overengineer.bettacraft.equipment.DeviceSegmentBlock> CORNER_FILTER_SEGMENT = BLOCKS.register("corner_filter_segment",
            () -> new org.overengineer.bettacraft.equipment.DeviceSegmentBlock(org.overengineer.bettacraft.equipment.SegmentBlock.Kind.CORNER_FILTER, () -> ModItems.CORNER_FILTER.get(), BlockBehaviour.Properties.of()
                    .mapColor(MapColor.COLOR_GRAY).strength(0.5F).sound(SoundType.METAL).noLootTable().pushReaction(PushReaction.IMMOVEABLE)));

    /** M23: air stone in a tank interior. */
    public static final DeferredBlock<org.overengineer.bettacraft.equipment.AirStoneBlock> AIR_STONE = BLOCKS.register("air_stone",
            () -> new org.overengineer.bettacraft.equipment.AirStoneBlock(BlockBehaviour.Properties.of()
                    .mapColor(MapColor.STONE).strength(0.3F).sound(SoundType.STONE).noOcclusion().pushReaction(PushReaction.POPPED)));

    /** M23: air pump next to a tank. */
    public static final DeferredBlock<org.overengineer.bettacraft.equipment.AirPumpBlock> AIR_PUMP = BLOCKS.register("air_pump",
            () -> new org.overengineer.bettacraft.equipment.AirPumpBlock(BlockBehaviour.Properties.of()
                    .mapColor(MapColor.METAL).strength(0.8F).sound(SoundType.METAL).noOcclusion().pushReaction(PushReaction.POPPED)));

    /** M23: LED panel (2 blocks wide), the middle light tier. */
    public static final DeferredBlock<org.overengineer.bettacraft.equipment.LedPanelBlock> LED_PANEL = BLOCKS.register("led_panel",
            () -> new org.overengineer.bettacraft.equipment.LedPanelBlock(BlockBehaviour.Properties.of()
                    .mapColor(MapColor.METAL).strength(0.8F).sound(SoundType.METAL).noOcclusion()
                    .lightLevel(TankLightBlock::lightLevel).isRedstoneConductor((s, l, p) -> false)));

    /** M23: high-power LED, the strongest light tier. */
    public static final DeferredBlock<org.overengineer.bettacraft.equipment.HighPowerLedBlock> HIGH_POWER_LED = BLOCKS.register("high_power_led",
            () -> new org.overengineer.bettacraft.equipment.HighPowerLedBlock(BlockBehaviour.Properties.of()
                    .mapColor(MapColor.METAL).strength(1.0F).sound(SoundType.METAL).noOcclusion()
                    .lightLevel(TankLightBlock::lightLevel).isRedstoneConductor((s, l, p) -> false)));

    // ------------------------------------------------------------------ M24 pipes, stainless steel, multiblock filter, water changes

    /** M24: the crucible for stainless steel. */
    public static final DeferredBlock<org.overengineer.bettacraft.crucible.CrucibleBlock> CRUCIBLE = BLOCKS.register("crucible",
            () -> new org.overengineer.bettacraft.crucible.CrucibleBlock(BlockBehaviour.Properties.of()
                    .mapColor(MapColor.NETHER).strength(2.5F, 6.0F).sound(SoundType.NETHER_BRICKS).requiresCorrectToolForDrops().noOcclusion()
                    .lightLevel(s -> s.getValue(org.overengineer.bettacraft.crucible.CrucibleBlock.LIT) ? 9 : 0)));
    public static final DeferredBlock<org.overengineer.bettacraft.plumbing.PipeBlock> GLASS_PIPE = BLOCKS.register("glass_pipe",
            () -> new org.overengineer.bettacraft.plumbing.PipeBlock(false, BlockBehaviour.Properties.of()
                    .mapColor(MapColor.NONE).strength(0.3F).sound(SoundType.GLASS).noOcclusion().dynamicShape().isRedstoneConductor((s, l, p) -> false)));
    public static final DeferredBlock<org.overengineer.bettacraft.plumbing.PipeBlock> STAINLESS_STEEL_PIPE = BLOCKS.register("stainless_steel_pipe",
            () -> new org.overengineer.bettacraft.plumbing.PipeBlock(true, BlockBehaviour.Properties.of()
                    .mapColor(MapColor.METAL).strength(1.5F, 6.0F).sound(SoundType.METAL).noOcclusion().dynamicShape().isRedstoneConductor((s, l, p) -> false)));
    public static final DeferredBlock<org.overengineer.bettacraft.plumbing.WaterPumpBlock> WATER_PUMP = BLOCKS.register("water_pump",
            () -> new org.overengineer.bettacraft.plumbing.WaterPumpBlock(BlockBehaviour.Properties.of()
                    .mapColor(MapColor.METAL).strength(1.5F, 6.0F).sound(SoundType.METAL)));
    public static final DeferredBlock<org.overengineer.bettacraft.plumbing.WaterDeviceBlock> RESERVOIR = BLOCKS.register("reservoir",
            () -> new org.overengineer.bettacraft.plumbing.WaterDeviceBlock(org.overengineer.bettacraft.plumbing.WaterDeviceBlock.Kind.RESERVOIR,
                    BlockBehaviour.Properties.of().mapColor(MapColor.METAL).strength(1.0F).sound(SoundType.GLASS).noOcclusion()));
    public static final DeferredBlock<org.overengineer.bettacraft.plumbing.WaterDeviceBlock> LEVEL_SENSOR = BLOCKS.register("level_sensor",
            () -> new org.overengineer.bettacraft.plumbing.WaterDeviceBlock(org.overengineer.bettacraft.plumbing.WaterDeviceBlock.Kind.LEVEL_SENSOR,
                    BlockBehaviour.Properties.of().mapColor(MapColor.METAL).strength(1.0F).sound(SoundType.METAL).noOcclusion()));
    public static final DeferredBlock<org.overengineer.bettacraft.plumbing.WaterDeviceBlock> WATER_CHANGE_CONTROLLER = BLOCKS.register("water_change_controller",
            () -> new org.overengineer.bettacraft.plumbing.WaterDeviceBlock(org.overengineer.bettacraft.plumbing.WaterDeviceBlock.Kind.WATER_CHANGER,
                    BlockBehaviour.Properties.of().mapColor(MapColor.METAL).strength(1.5F).sound(SoundType.METAL).noOcclusion()));
    /** M71: the pond pump at the edge of a dug water body: the water becomes a pond with the care of a tank. */
    public static final DeferredBlock<org.overengineer.bettacraft.pond.PondPumpBlock> POND_PUMP = BLOCKS.register("pond_pump",
            () -> new org.overengineer.bettacraft.pond.PondPumpBlock(BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_GREEN).strength(1.5F, 6.0F).sound(SoundType.METAL)));
    /** M74: the water features of a pond: the spout, the waterfall stone and the garden fountain. */
    public static final DeferredBlock<org.overengineer.bettacraft.pond.feature.WaterFeatureBlock> WATER_SPOUT = waterFeature(org.overengineer.bettacraft.pond.feature.WaterFeatureKind.SPOUT);
    public static final DeferredBlock<org.overengineer.bettacraft.pond.feature.WaterFeatureBlock> WATERFALL_STONE = waterFeature(org.overengineer.bettacraft.pond.feature.WaterFeatureKind.WATERFALL);
    public static final DeferredBlock<org.overengineer.bettacraft.pond.feature.WaterFeatureBlock> GARDEN_FOUNTAIN = waterFeature(org.overengineer.bettacraft.pond.feature.WaterFeatureKind.FOUNTAIN);

    private static DeferredBlock<org.overengineer.bettacraft.pond.feature.WaterFeatureBlock> waterFeature(org.overengineer.bettacraft.pond.feature.WaterFeatureKind kind) {
        return BLOCKS.register(org.overengineer.bettacraft.pond.feature.WaterFeatureBlock.id(kind),
                () -> new org.overengineer.bettacraft.pond.feature.WaterFeatureBlock(kind, BlockBehaviour.Properties.of().mapColor(MapColor.STONE)
                        .strength(1.5F, 6.0F).sound(SoundType.STONE).requiresCorrectToolForDrops().noOcclusion()));
    }

    /** M68 part B: the drain: discards the water of the pipe that ends at it. */
    public static final DeferredBlock<org.overengineer.bettacraft.plumbing.DrainBlock> DRAIN = BLOCKS.register("drain",
            () -> new org.overengineer.bettacraft.plumbing.DrainBlock(BlockBehaviour.Properties.of().mapColor(MapColor.METAL).strength(1.5F, 6.0F).sound(SoundType.METAL)));
    // the plumbing of the tank interior
    public static final DeferredBlock<org.overengineer.bettacraft.plumbing.interior.PlumbingBlock> BULKHEAD = plumbing("bulkhead", org.overengineer.bettacraft.plumbing.interior.Plumb.PORT);
    /** M68: a glass pipe placed in a tank interior (no item of its own: it drops the glass pipe). */
    public static final DeferredBlock<org.overengineer.bettacraft.plumbing.interior.PlumbingBlock> INTERIOR_PIPE = plumbing("interior_pipe", org.overengineer.bettacraft.plumbing.interior.Plumb.PIPE);
    /** M68: a stainless steel pipe placed in a tank interior (drops the stainless steel pipe). */
    public static final DeferredBlock<org.overengineer.bettacraft.plumbing.interior.PlumbingBlock> INTERIOR_STEEL_PIPE = plumbing("interior_steel_pipe", org.overengineer.bettacraft.plumbing.interior.Plumb.PIPE);
    public static final DeferredBlock<org.overengineer.bettacraft.plumbing.interior.PlumbingBlock> INTAKE_STRAINER = plumbing("intake_strainer", org.overengineer.bettacraft.plumbing.interior.Plumb.STRAINER);
    public static final DeferredBlock<org.overengineer.bettacraft.plumbing.interior.PlumbingBlock> LILY_PIPE = plumbing("lily_pipe", org.overengineer.bettacraft.plumbing.interior.Plumb.LILY);
    public static final DeferredBlock<org.overengineer.bettacraft.plumbing.interior.PlumbingBlock> NOZZLE = plumbing("nozzle", org.overengineer.bettacraft.plumbing.interior.Plumb.NOZZLE);
    public static final DeferredBlock<org.overengineer.bettacraft.plumbing.interior.PlumbingBlock> SPRAY_BAR = plumbing("spray_bar", org.overengineer.bettacraft.plumbing.interior.Plumb.SPRAY_BAR);
    // the multiblock external filter
    public static final DeferredBlock<org.overengineer.bettacraft.filter.FilterPartBlock> FILTER_CHAMBER = filterPart("filter_chamber", org.overengineer.bettacraft.filter.FilterPartBlock.Part.CHAMBER);
    public static final DeferredBlock<org.overengineer.bettacraft.filter.FilterPartBlock> FILTER_PUMP_HEAD = filterPart("filter_pump_head", org.overengineer.bettacraft.filter.FilterPartBlock.Part.PUMP_HEAD);
    public static final DeferredBlock<org.overengineer.bettacraft.filter.FilterPartBlock> FILTER_INLET = filterPart("filter_inlet", org.overengineer.bettacraft.filter.FilterPartBlock.Part.INLET);
    public static final DeferredBlock<org.overengineer.bettacraft.filter.FilterPartBlock> FILTER_OUTLET = filterPart("filter_outlet", org.overengineer.bettacraft.filter.FilterPartBlock.Part.OUTLET);
    /** M72: the pond heater and cooler: segments of the multiblock filter (256 water blocks each, at most six per filter). */
    public static final DeferredBlock<org.overengineer.bettacraft.filter.FilterPartBlock> POND_HEATER = filterPart("pond_heater", org.overengineer.bettacraft.filter.FilterPartBlock.Part.POND_HEATER);
    public static final DeferredBlock<org.overengineer.bettacraft.filter.FilterPartBlock> POND_COOLER = filterPart("pond_cooler", org.overengineer.bettacraft.filter.FilterPartBlock.Part.POND_COOLER);
    // M40 part b: the pipe bundle (2 to 4 pipes in one block, no item); M68: any glass and steel pipes, the id stays
    public static final DeferredBlock<org.overengineer.bettacraft.plumbing.PipeBundleBlock> FILTER_PIPE_BUNDLE = BLOCKS.register("filter_pipe_bundle",
            () -> new org.overengineer.bettacraft.plumbing.PipeBundleBlock(BlockBehaviour.Properties.of()
                    .mapColor(MapColor.METAL).strength(1.0F, 6.0F).sound(SoundType.METAL).noOcclusion().dynamicShape().isRedstoneConductor((s, l, p) -> false)));
    public static final DeferredBlock<org.overengineer.bettacraft.plumbing.interior.PipeAnchorBlock> PIPE_ANCHOR = BLOCKS.register("pipe_anchor",
            () -> new org.overengineer.bettacraft.plumbing.interior.PipeAnchorBlock(BlockBehaviour.Properties.of()
                    .mapColor(MapColor.METAL).strength(-1.0F, 3600000.0F).noLootTable().sound(SoundType.METAL).noOcclusion()
                    .pushReaction(PushReaction.IMMOVEABLE).isRedstoneConductor((s, l, p) -> false)));
    /** M68 part C: two to four glass (or steel) pipes in one block of a tank interior: an interior bundle (no item: made of pipes). */
    public static final DeferredBlock<org.overengineer.bettacraft.plumbing.interior.InteriorBundleBlock> INTERIOR_PIPE_BUNDLE = interiorBundle("interior_pipe_bundle", false);
    public static final DeferredBlock<org.overengineer.bettacraft.plumbing.interior.InteriorBundleBlock> INTERIOR_STEEL_PIPE_BUNDLE = interiorBundle("interior_steel_pipe_bundle", true);
    public static final DeferredBlock<org.overengineer.bettacraft.plumbing.interior.PlumbingBlock> INTAKE_GUARD = plumbing("intake_guard", org.overengineer.bettacraft.plumbing.interior.Plumb.INTAKE_GUARD);
    public static final DeferredBlock<org.overengineer.bettacraft.plumbing.interior.PlumbingBlock> OUTLET_GUARD = plumbing("outlet_guard", org.overengineer.bettacraft.plumbing.interior.Plumb.OUTLET_GUARD);

    // ------------------------------------------------------------------ M25 CO2 and reverse osmosis

    public static final DeferredBlock<org.overengineer.bettacraft.co2.BioCo2Block> BIO_CO2 = BLOCKS.register("bio_co2",
            () -> new org.overengineer.bettacraft.co2.BioCo2Block(BlockBehaviour.Properties.of()
                    .mapColor(MapColor.NONE).strength(0.3F).sound(SoundType.GLASS).noOcclusion().pushReaction(PushReaction.POPPED)));
    /** M84.2 (F20 d): a water canister set down as a block (no item of its own: it drops the canister with its water). */
    public static final DeferredBlock<org.overengineer.bettacraft.containers.PlacedCanisterBlock> PLACED_CANISTER = BLOCKS.register("placed_water_canister",
            () -> new org.overengineer.bettacraft.containers.PlacedCanisterBlock(BlockBehaviour.Properties.of()
                    .mapColor(MapColor.METAL).strength(0.8F, 3.0F).sound(SoundType.METAL).noOcclusion().pushReaction(net.minecraft.world.level.material.PushReaction.POPPED)));
    public static final DeferredBlock<org.overengineer.bettacraft.co2.Co2CylinderBlock> CO2_CYLINDER = BLOCKS.register("co2_cylinder",
            () -> new org.overengineer.bettacraft.co2.Co2CylinderBlock(BlockBehaviour.Properties.of()
                    .mapColor(MapColor.METAL).strength(1.5F, 6.0F).sound(SoundType.METAL).noOcclusion()));
    public static final DeferredBlock<org.overengineer.bettacraft.co2.Co2StationBlock> CO2_STATION = BLOCKS.register("co2_station",
            () -> new org.overengineer.bettacraft.co2.Co2StationBlock(BlockBehaviour.Properties.of()
                    .mapColor(MapColor.METAL).strength(2.0F, 6.0F).sound(SoundType.METAL).requiresCorrectToolForDrops()));
    public static final DeferredBlock<org.overengineer.bettacraft.osmosis.RoUnitBlock> RO_UNIT = BLOCKS.register("ro_unit",
            () -> new org.overengineer.bettacraft.osmosis.RoUnitBlock(BlockBehaviour.Properties.of()
                    .mapColor(MapColor.METAL).strength(1.5F, 6.0F).sound(SoundType.METAL).noOcclusion()));

    // ------------------------------------------------------------------ M31 terrarium devices

    /** M31: heat mat stuck under or onto a tank. */
    /** M31 part b: a turtle clutch half buried in the land of a tank's interior (no item; the tank incubates it). */
    public static final DeferredBlock<org.overengineer.bettacraft.terrarium.TurtleEggsBlock> TURTLE_EGGS = BLOCKS.register("turtle_eggs",
            () -> new org.overengineer.bettacraft.terrarium.TurtleEggsBlock(BlockBehaviour.Properties.of().mapColor(MapColor.SAND)
                    .strength(0.5F).sound(SoundType.METAL).noOcclusion().noCollision().pushReaction(PushReaction.POPPED)));
    /** M31 part c: a dart frog clutch: clear jelly with dark embryos on the land of a tank's interior (no item). */
    public static final DeferredBlock<org.overengineer.bettacraft.terrarium.TurtleEggsBlock> FROG_EGGS = BLOCKS.register("frog_eggs",
            () -> new org.overengineer.bettacraft.terrarium.TurtleEggsBlock(BlockBehaviour.Properties.of().mapColor(MapColor.NONE)
                    .strength(0.1F).sound(SoundType.FROGSPAWN).noOcclusion().noCollision().pushReaction(PushReaction.POPPED)));
    public static final DeferredBlock<org.overengineer.bettacraft.terrarium.HeatMatBlock> HEAT_MAT = BLOCKS.register("heat_mat",
            () -> new org.overengineer.bettacraft.terrarium.HeatMatBlock(BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_BLACK)
                    .strength(0.3F).sound(SoundType.WOOL).noOcclusion().noCollision().pushReaction(PushReaction.POPPED)
                    .lightLevel(s -> s.getValue(org.overengineer.bettacraft.terrarium.HeatMatBlock.HEATING) ? 3 : 0)));
    /** M31: basking lamp (heat and UV) on a tank. */
    public static final DeferredBlock<org.overengineer.bettacraft.terrarium.BaskingLampBlock> BASKING_LAMP = BLOCKS.register("basking_lamp",
            () -> new org.overengineer.bettacraft.terrarium.BaskingLampBlock(BlockBehaviour.Properties.of()
                    .mapColor(MapColor.METAL).strength(0.8F).sound(SoundType.METAL).noOcclusion()
                    .lightLevel(TankLightBlock::lightLevel).isRedstoneConductor((s, l, p) -> false)));
    /** M31: mister (fogger) on or beside a tank. */
    public static final DeferredBlock<org.overengineer.bettacraft.terrarium.MisterBlock> MISTER = BLOCKS.register("mister",
            () -> new org.overengineer.bettacraft.terrarium.MisterBlock(BlockBehaviour.Properties.of()
                    .mapColor(MapColor.QUARTZ).strength(0.8F).sound(SoundType.METAL).noOcclusion().pushReaction(PushReaction.POPPED)));
    /** M31: thermo-hygrometer on a tank wall. */
    public static final DeferredBlock<org.overengineer.bettacraft.terrarium.ThermoHygrometerBlock> THERMO_HYGROMETER = BLOCKS.register("thermo_hygrometer",
            () -> new org.overengineer.bettacraft.terrarium.ThermoHygrometerBlock(BlockBehaviour.Properties.of()
                    .mapColor(MapColor.COLOR_LIGHT_GRAY).strength(0.3F).sound(SoundType.METAL).noOcclusion().noCollision().pushReaction(PushReaction.POPPED)));

    /** M25 part c: the dosing pump of a reef tank. */
    /** M49 part a: the calcium reactor. */
    public static final DeferredBlock<org.overengineer.bettacraft.reef.CalciumReactorBlock> CALCIUM_REACTOR = BLOCKS.register("calcium_reactor",
            () -> new org.overengineer.bettacraft.reef.CalciumReactorBlock(BlockBehaviour.Properties.of()
                    .mapColor(MapColor.METAL).strength(1.5F, 6.0F).sound(SoundType.GLASS).noOcclusion()));
    public static final DeferredBlock<org.overengineer.bettacraft.reef.DosingPumpBlock> DOSING_PUMP = BLOCKS.register("dosing_pump",
            () -> new org.overengineer.bettacraft.reef.DosingPumpBlock(BlockBehaviour.Properties.of()
                    .mapColor(MapColor.METAL).strength(1.5F, 6.0F).sound(SoundType.METAL).noOcclusion()));

    /** M47 part a: the breeding basin, the workplace of the aquarist villager (decoration). */
    public static final DeferredBlock<org.overengineer.bettacraft.villager.BreedingBasinBlock> BREEDING_BASIN = BLOCKS.register("breeding_basin",
            () -> new org.overengineer.bettacraft.villager.BreedingBasinBlock(BlockBehaviour.Properties.of().mapColor(MapColor.WOOD)
                    .strength(1.0F).sound(SoundType.GLASS).noOcclusion()));

    /** M25 part d: active soil, fired clay granules with humic acids: as interior substrate it keeps the water soft and acidic. */
    public static final DeferredBlock<net.minecraft.world.level.block.Block> ACTIVE_SOIL = BLOCKS.register("active_soil",
            () -> new net.minecraft.world.level.block.Block(BlockBehaviour.Properties.of().mapColor(MapColor.TERRACOTTA_BLACK)
                    .strength(0.6F).sound(SoundType.GRAVEL)));

    /** M28: Indian almond leaves lying on the floor (placed with the almond leaf item; tannins, food for the shrimp). */
    public static final DeferredBlock<org.overengineer.bettacraft.decor.LitterBlock> ALMOND_LEAF_LITTER = BLOCKS.register("almond_leaf_litter",
            () -> new org.overengineer.bettacraft.decor.LitterBlock(BlockBehaviour.Properties.of().mapColor(MapColor.TERRACOTTA_BROWN)
                    .instabreak().noCollision().noOcclusion().sound(SoundType.AZALEA_LEAVES).pushReaction(PushReaction.POPPED),
                    ModItems.ALMOND_LEAF, Block.box(0, 0, 0, 16, 1, 16)));
    /** M28: alder cones lying on the floor (placed with the alder cone item; a few tannins, food for the shrimp). */
    public static final DeferredBlock<org.overengineer.bettacraft.decor.LitterBlock> ALDER_CONES = BLOCKS.register("alder_cones",
            () -> new org.overengineer.bettacraft.decor.LitterBlock(BlockBehaviour.Properties.of().mapColor(MapColor.TERRACOTTA_BROWN)
                    .instabreak().noCollision().noOcclusion().sound(SoundType.WOOD).pushReaction(PushReaction.POPPED),
                    ModItems.ALDER_CONE, Block.box(3, 0, 3, 13, 9, 13)));

    /** M26 part a: tubifex worms in mud and stale water. */
    public static final DeferredBlock<org.overengineer.bettacraft.food.LiveCultureBlock> TUBIFEX_DISH = BLOCKS.register("tubifex_dish",
            () -> new org.overengineer.bettacraft.food.LiveCultureBlock(org.overengineer.bettacraft.food.LiveCultureBlock.Kind.TUBIFEX, BlockBehaviour.Properties.of()
                    .mapColor(MapColor.TERRACOTTA_ORANGE).strength(1.0F).sound(SoundType.DECORATED_POT).noOcclusion()));
    /** M26 part a: daphnia (water fleas) in a barrel with a glass top. */
    public static final DeferredBlock<org.overengineer.bettacraft.food.LiveCultureBlock> DAPHNIA_BARREL = BLOCKS.register("daphnia_barrel",
            () -> new org.overengineer.bettacraft.food.LiveCultureBlock(org.overengineer.bettacraft.food.LiveCultureBlock.Kind.DAPHNIA, BlockBehaviour.Properties.of()
                    .mapColor(MapColor.WOOD).strength(2.0F).sound(SoundType.WOOD).noOcclusion().ignitedByLava()));
    /** M79.6: up to four culture jars set down on a block (no item: the cultures are put down with sneak + right-click). */
    public static final DeferredBlock<org.overengineer.bettacraft.food.CultureJarsBlock> CULTURE_JARS = BLOCKS.register("culture_jars",
            () -> new org.overengineer.bettacraft.food.CultureJarsBlock(BlockBehaviour.Properties.of().mapColor(MapColor.NONE)
                    .strength(0.3F).sound(SoundType.GLASS).noOcclusion().noLootTable().pushReaction(PushReaction.POPPED)));
    /** M26 part a: pumps live food from a breeder through the pipes into tanks. */
    public static final DeferredBlock<org.overengineer.bettacraft.food.LiveFoodPumpBlock> LIVE_FOOD_PUMP = BLOCKS.register("live_food_pump",
            () -> new org.overengineer.bettacraft.food.LiveFoodPumpBlock(BlockBehaviour.Properties.of()
                    .mapColor(MapColor.METAL).strength(1.5F, 6.0F).sound(SoundType.METAL).noOcclusion()));

    /** M26 part b: makes fish food from vanilla ingredients and live food (wound spring or FE). */
    public static final DeferredBlock<org.overengineer.bettacraft.food.FoodMakerBlock> FOOD_MAKER = BLOCKS.register("food_maker",
            () -> new org.overengineer.bettacraft.food.FoodMakerBlock(BlockBehaviour.Properties.of()
                    .mapColor(MapColor.METAL).strength(2.0F, 6.0F).sound(SoundType.METAL).noOcclusion()));

    /** M37: makes liquid fertilizer from kelp meal, nutrient salt and water (wound spring or FE). */
    public static final DeferredBlock<org.overengineer.bettacraft.fertilizer.FertilizerMakerBlock> FERTILIZER_MAKER = BLOCKS.register("fertilizer_maker",
            () -> new org.overengineer.bettacraft.fertilizer.FertilizerMakerBlock(BlockBehaviour.Properties.of()
                    .mapColor(MapColor.METAL).strength(2.0F, 6.0F).sound(SoundType.METAL).noOcclusion()));

    /** M27: a monitor block; next to each other they join into screens that show the tanks in range. */
    public static final DeferredBlock<org.overengineer.bettacraft.monitor.MonitorBlock> MONITOR = BLOCKS.register("monitor",
            () -> new org.overengineer.bettacraft.monitor.MonitorBlock(BlockBehaviour.Properties.of()
                    .mapColor(MapColor.COLOR_BLACK).strength(1.5F, 6.0F).sound(SoundType.METAL).pushReaction(PushReaction.IMMOVEABLE)));

    private static DeferredBlock<org.overengineer.bettacraft.plumbing.interior.PlumbingBlock> plumbing(String id, org.overengineer.bettacraft.plumbing.interior.Plumb kind) {
        return BLOCKS.register(id, () -> new org.overengineer.bettacraft.plumbing.interior.PlumbingBlock(kind, BlockBehaviour.Properties.of()
                .mapColor(MapColor.METAL).strength(0.3F).sound(SoundType.GLASS).noOcclusion().pushReaction(PushReaction.POPPED)
                .isRedstoneConductor((s, l, p) -> false)));
    }

    private static DeferredBlock<org.overengineer.bettacraft.plumbing.interior.InteriorBundleBlock> interiorBundle(String id, boolean steel) {
        return BLOCKS.register(id, () -> new org.overengineer.bettacraft.plumbing.interior.InteriorBundleBlock(steel, BlockBehaviour.Properties.of()
                .mapColor(MapColor.METAL).strength(0.3F).sound(steel ? SoundType.METAL : SoundType.GLASS).noOcclusion().pushReaction(PushReaction.POPPED)
                .isRedstoneConductor((s, l, p) -> false)));
    }

    private static DeferredBlock<org.overengineer.bettacraft.filter.FilterPartBlock> filterPart(String id, org.overengineer.bettacraft.filter.FilterPartBlock.Part part) {
        return BLOCKS.register(id, () -> new org.overengineer.bettacraft.filter.FilterPartBlock(part, BlockBehaviour.Properties.of()
                .mapColor(MapColor.METAL).strength(1.5F, 6.0F).sound(SoundType.METAL).noOcclusion()));
    }

    public static void register() {
        // M68: the M40 filter pipes (all four lines) and the filter's fresh and waste water ports are stainless steel pipes now: placed
        // ones load as such with their sides (PipeBlockEntity keeps exactly their old connections)
        for (String old : java.util.List.of("filter_inlet_pipe", "filter_outlet_pipe", "filter_fresh_pipe", "filter_waste_pipe", "filter_fresh_port", "filter_waste_port"))
            BLOCKS.addAlias(old, "stainless_steel_pipe");
        BLOCKS.register();
    }

    private ModBlocks() {}
}
