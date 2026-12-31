package org.overengineer.bettacraft.config;

import net.neoforged.neoforge.common.ModConfigSpec;

/**
 * Per-world game logic (synced to clients). Keys follow PLAN section 11; the comments are what players and pack
 * makers read in {@code serverconfig/bettacraft-server.toml}.
 */
public final class ServerConfig {
    /** When players get the GuideME handbook (PLAN 9). Without GuideME there is no book and the option is ignored. */
    public enum GiveBook { ON_JOIN, ON_FIRST_CATCH_OR_CRAFT, NEVER }

    /** M20: how the salinity of a tank affects animals of other mods and vanilla fish. */
    public enum ForeignSalinity { LENIENT, REALISTIC }

    /** M16: what a tadpole in a tank does when it would turn into a frog. */
    public enum Tadpoles { LEAVE_AS_FROG, STAY_TADPOLE }
    /** M17: what happens to an animal that grew too big for a tank (inhabitants.maxHitbox) while it lived in it. */
    public enum Outgrown { BAG_IN_FRONT, KEEP }
    /** M24: how often the water must be changed (nitrate rises slowly): EASY 25 % every 20 days, NORMAL every 14, REALISTIC every 7. */
    public enum WaterChangeDifficulty { OFF, EASY, NORMAL, REALISTIC }
    /**
     * M33 part c: how hard the care of the animals in tanks and terraria is. NORMAL = as described everywhere; NO_DEATH = the
     * needs, stress and sickness stay, but no animal dies of them or of other animals (at the brink it waits for help);
     * DECOR = no needs at all: never hungry, never sick, nothing dies (decoration tanks). Only a player or /kill kills.
     */
    public enum CareMode { NORMAL, NO_DEATH, DECOR }
    /** M85 (point 10): what the hired aquarist reports in the chat: DAILY = one report a day at work start, CHANGES = that report only when its problems changed, OFF = none. */
    public enum ChatReports { DAILY, CHANGES, OFF }
    /**
     * M67: what the devices cost in FE. OFF = no device needs power (the devices simply run); EASY = a third of the values
     * below (every consumer); HARD = the values below as they are (the consumption before M67).
     */
    public enum PowerCosts { OFF, EASY, HARD }

    public static final ModConfigSpec SPEC;
    public static final ModConfigSpec.BooleanValue PROTECT_FROM_EXPLOSIONS_AND_PISTONS;
    // M33 part c
    public static final ModConfigSpec.EnumValue<CareMode> CARE_MODE;
    public static final ModConfigSpec.EnumValue<ChatReports> AQUARIST_CHAT_REPORTS;

    // tank
    public static final ModConfigSpec.IntValue TANK_MAX_SIZE_X;
    public static final ModConfigSpec.IntValue TANK_MAX_SIZE_Y;
    public static final ModConfigSpec.IntValue TANK_MAX_SIZE_Z;
    public static final ModConfigSpec.IntValue TANK_MAX_ENTITIES;
    public static final ModConfigSpec.BooleanValue TANK_FREE_SHAPES;
    public static final ModConfigSpec.IntValue TANK_HARD_CAP_PER_WATER_BLOCK;
    public static final ModConfigSpec.IntValue TANK_OVERCROWDED_PER_WATER_BLOCK;
    public static final ModConfigSpec.DoubleValue TANK_MIN_FILL_TO_INSERT;
    public static final ModConfigSpec.IntValue TANK_WATER_HEADROOM;

    // animals of other mods in tanks (M16)
    public static final ModConfigSpec.ConfigValue<java.util.List<? extends String>> INHABITANTS_ALLOW;
    public static final ModConfigSpec.ConfigValue<java.util.List<? extends String>> INHABITANTS_DENY;
    public static final ModConfigSpec.DoubleValue INHABITANTS_MAX_HITBOX;
    public static final ModConfigSpec.BooleanValue INHABITANTS_REFUSE_HOSTILE;
    public static final ModConfigSpec.EnumValue<Tadpoles> INHABITANTS_TADPOLES;
    public static final ModConfigSpec.EnumValue<Outgrown> INHABITANTS_OUTGROWN;

    // health
    public static final ModConfigSpec.DoubleValue HEALTH_DAYS_UNTIL_SICK;
    public static final ModConfigSpec.DoubleValue HEALTH_DAYS_SICK_UNTIL_DEATH;
    public static final ModConfigSpec.DoubleValue HEALTH_BOTH_BAD_MULTIPLIER;
    public static final ModConfigSpec.DoubleValue HEALTH_RECOVERY_PER_DAY;
    public static final ModConfigSpec.DoubleValue HEALTH_HUNGRY_AFTER_DAYS;
    public static final ModConfigSpec.DoubleValue TEMPERATURE_TOLERATED_MIN;
    public static final ModConfigSpec.DoubleValue TEMPERATURE_TOLERATED_MAX;
    public static final ModConfigSpec.DoubleValue BREEDING_CONDITIONING_DAYS;
    public static final ModConfigSpec.DoubleValue FROGS_STARVE_DAYS;
    public static final ModConfigSpec.IntValue INTERIOR_PREPARATION_BUDGET_MS;
    public static final ModConfigSpec.BooleanValue HEALTH_OLD_AGE_ENABLED;
    public static final ModConfigSpec.DoubleValue HEALTH_OLD_AGE_YEARS;
    public static final ModConfigSpec.IntValue HEALTH_OLD_AGE_DAYS_PER_YEAR;

    // stages (in-game days)
    public static final ModConfigSpec.DoubleValue STAGE_EGG_DAYS;
    public static final ModConfigSpec.DoubleValue STAGE_LARVA_DAYS;
    public static final ModConfigSpec.DoubleValue STAGE_FRY_DAYS;
    public static final ModConfigSpec.DoubleValue STAGE_JUVENILE_DAYS;
    public static final ModConfigSpec.DoubleValue STAGE_SUBADULT_DAYS;

    // temperature
    public static final ModConfigSpec.DoubleValue TEMPERATURE_TAU_DAYS;

    // breeding (M2)
    public static final ModConfigSpec.DoubleValue BREEDING_MIN_TEMP;
    public static final ModConfigSpec.DoubleValue BREEDING_MAX_TEMP;
    public static final ModConfigSpec.DoubleValue BREEDING_READY_DAYS;
    public static final ModConfigSpec.DoubleValue BREEDING_NEST_BUILD_DAYS;
    public static final ModConfigSpec.IntValue BREEDING_MIN_EGGS;
    public static final ModConfigSpec.IntValue BREEDING_MAX_EGGS;
    public static final ModConfigSpec.DoubleValue BREEDING_MIN_SURVIVAL;
    public static final ModConfigSpec.DoubleValue BREEDING_MAX_SURVIVAL;
    public static final ModConfigSpec.DoubleValue BREEDING_FEMALE_COOLDOWN_DAYS;
    public static final ModConfigSpec.DoubleValue BREEDING_FEMALE_DAMAGE_PER_DAY;
    public static final ModConfigSpec.DoubleValue BREEDING_MALE_EATS_FRY_PER_DAY;
    public static final ModConfigSpec.DoubleValue BREEDING_MUTATION_CHANCE;
    public static final ModConfigSpec.DoubleValue BREEDING_MIRROR_BONUS;

    // combat (M2)
    public static final ModConfigSpec.BooleanValue COMBAT_MALES_FIGHT;
    public static final ModConfigSpec.DoubleValue COMBAT_FIGHT_DAYS;
    public static final ModConfigSpec.DoubleValue COMBAT_PREDATOR_ATTACKS_PER_DAY;
    public static final ModConfigSpec.DoubleValue HEALTH_HEAL_PER_DAY;

    // food (M2)
    public static final ModConfigSpec.IntValue FOOD_FRY_PER_ITEM;
    public static final ModConfigSpec.DoubleValue FOOD_CULTURE_DAYS;

    // interior
    public static final ModConfigSpec.ConfigValue<Integer> INTERIOR_DEFAULT_SCALE;
    public static final ModConfigSpec.BooleanValue INTERIOR_SUBSTRATE_COSTS_BLOCK;
    public static final ModConfigSpec.IntValue INTERIOR_MAX_RENDERED_BLOCKS;
    /** M75: floor blocks one block covers with the substrate trowel. */
    public static final ModConfigSpec.IntValue INTERIOR_TROWEL_FLOORS_PER_BLOCK;
    /** M75: the rectangle a fill of the substrate trowel stays in ("width x depth"). */
    public static final ModConfigSpec.ConfigValue<String> INTERIOR_TROWEL_FILL_AREA;
    public static final ModConfigSpec.IntValue INTERIOR_LEAVE_SNEAK_TICKS;
    /** M15: how steeply up a player has to look (degrees above the horizon) while sneaking to leave the interior. */
    public static final ModConfigSpec.IntValue INTERIOR_LEAVE_LOOK_UP;
    public static final ModConfigSpec.IntValue INTERIOR_SYNC_RANGE;

    // drops
    public static final ModConfigSpec.DoubleValue DROPS_ARTEMIA_FROM_SAND_CHANCE;
    /** M35.1: 0.02 became 0.08 (one jar is one culture now); M46: halved to 0.04. */
    /** M79.9: the minimum fill of a tank with animals (tank.minFillToInsert); 0.5 before (a two-block tank could not take a bucket out). */
    public static final double MIN_FILL = 0.25, MIN_FILL_OLD = 0.5;
    public static final double ARTEMIA_SAND_CHANCE = 0.04, ARTEMIA_SAND_CHANCE_OLD = 0.02, ARTEMIA_SAND_CHANCE_M35 = 0.08;

    // water quality (M9)
    public static final ModConfigSpec.BooleanValue WATER_QUALITY_ENABLED;

    // floating plants (M12)
    public static final ModConfigSpec.DoubleValue PLANTS_GROWTH_SPEED;
    public static final ModConfigSpec.DoubleValue PLANTS_MAX_COVERAGE;
    public static final ModConfigSpec.DoubleValue PLANTS_DENSE_FROM;
    public static final ModConfigSpec.DoubleValue PLANTS_WASTE_UPTAKE;
    public static final ModConfigSpec.DoubleValue PLANTS_BREEDING_BONUS;
    public static final ModConfigSpec.DoubleValue PLANTS_PELLETS_ON_LEAVES;
    public static final ModConfigSpec.IntValue PLANTS_MAX_PER_TANK;
    public static final ModConfigSpec.DoubleValue PLANTS_BOTTLE_CHANCE;
    public static final ModConfigSpec.DoubleValue PLANTS_FISHING_CHANCE;
    public static final ModConfigSpec.DoubleValue AQUATIC_GROWTH_SPEED;
    public static final ModConfigSpec.DoubleValue AQUATIC_WASTE_UPTAKE;
    public static final ModConfigSpec.DoubleValue AQUATIC_BREEDING_BONUS;
    public static final ModConfigSpec.DoubleValue AQUATIC_HIDING;
    public static final ModConfigSpec.IntValue AQUATIC_MAX_PER_TANK;
    /** M38: how strongly a plant of Minecraft or another mod works, relative to a full-grown plant of ours of the same growth form. */
    public static final ModConfigSpec.DoubleValue FOREIGN_PLANT_FACTOR;
    public static final ModConfigSpec.BooleanValue AQUATIC_SPREAD;
    public static final ModConfigSpec.DoubleValue AQUATIC_FISHING_CHANCE;
    public static final ModConfigSpec.DoubleValue AQUATIC_BOTTLE_CHANCE;
    public static final ModConfigSpec.DoubleValue AQUATIC_MOSS_CHANCE;
    // M22.4: plants from the net and the fishing tables
    public static final ModConfigSpec.DoubleValue AQUATIC_NET_SHARE;
    public static final ModConfigSpec.ConfigValue<java.util.List<? extends String>> NET_PLANTS_RIVER, NET_PLANTS_JUNGLE, NET_PLANTS_SWAMP;
    public static final ModConfigSpec.ConfigValue<java.util.List<? extends String>> FISHING_PLANTS_JUNGLE, FISHING_PLANTS_RIVER, FISHING_PLANTS_SWAMP,
            FISHING_PLANTS_MANGROVE;
    public static final ModConfigSpec.DoubleValue WATER_QUALITY_BASE_DECLINE;
    public static final ModConfigSpec.DoubleValue WATER_QUALITY_PER_ANIMAL;
    public static final ModConfigSpec.DoubleValue WATER_QUALITY_PER_OVERFED;
    public static final ModConfigSpec.DoubleValue WATER_QUALITY_FILTER_EFFICIENCY;
    public static final ModConfigSpec.IntValue WATER_QUALITY_EXTERNAL_FILTER_BLOCKS;
    public static final ModConfigSpec.IntValue WATER_QUALITY_INTERNAL_FILTER_BLOCKS;
    public static final ModConfigSpec.DoubleValue WATER_QUALITY_BAD_BELOW;

    // evaporation (M9)
    public static final ModConfigSpec.BooleanValue EVAPORATION_ENABLED;
    public static final ModConfigSpec.DoubleValue EVAPORATION_MB_PER_DAY;

    // power (M9)
    /** M67: one setting for every device (replaces the old *RequiresEnergy switches). */
    public static final ModConfigSpec.EnumValue<PowerCosts> POWER_COSTS;
    public static final ModConfigSpec.DoubleValue POWER_HEATER_FE_PER_BLOCK;
    public static final ModConfigSpec.DoubleValue POWER_COOLER_FE_PER_BLOCK;
    public static final ModConfigSpec.IntValue POWER_FILTER_FE;
    public static final ModConfigSpec.IntValue POWER_LIGHT_FE;
    /** M67: the tank's one energy store: per water block of the tank, per cabinet of it, FE of one click of the crank. */
    public static final ModConfigSpec.IntValue POWER_STORE_PER_BLOCK, POWER_STORE_PER_CABINET, POWER_CRANK_FE;

    // food breeding (M9)
    public static final ModConfigSpec.DoubleValue CULTURE_LARVA_DAYS;
    public static final ModConfigSpec.IntValue CULTURE_LARVA_YIELD;
    public static final ModConfigSpec.DoubleValue CULTURE_ARTEMIA_DAYS;
    public static final ModConfigSpec.IntValue CULTURE_ARTEMIA_YIELD;
    // M26: live food cultures and the live food pump
    public static final ModConfigSpec.DoubleValue LIVE_FOOD_TUBIFEX_DAYS;
    public static final ModConfigSpec.IntValue LIVE_FOOD_TUBIFEX_ROOM;
    public static final ModConfigSpec.DoubleValue LIVE_FOOD_DAPHNIA_DAYS;
    public static final ModConfigSpec.IntValue LIVE_FOOD_DAPHNIA_ROOM;
    public static final ModConfigSpec.DoubleValue LIVE_FOOD_CROWDED_DAYS;
    public static final ModConfigSpec.DoubleValue LIVE_FOOD_TUBIFEX_CONDITIONING;
    public static final ModConfigSpec.DoubleValue LIVE_FOOD_POOR_STRESS;
    public static final ModConfigSpec.DoubleValue LIVE_FOOD_BOTTLE_DAPHNIA_CHANCE;
    /** M84.2 (F9): daphnia in a bottle of plain fresh water, in the net at still fresh water, tubifex in the net over mud or clay. */
    public static final ModConfigSpec.DoubleValue LIVE_FOOD_FRESH_DAPHNIA_CHANCE, LIVE_FOOD_NET_DAPHNIA_CHANCE, LIVE_FOOD_NET_TUBIFEX_CHANCE;
    /** M84.2 (point 8): blocks (also up and down) around his workplace in which the aquarist uses benches, food devices, furnaces and water. */
    public static final ModConfigSpec.IntValue AQUARIST_FOOD_RANGE;
    public static final ModConfigSpec.IntValue LIVE_FOOD_PUMP_FE;
    // M26 part b: the food maker and the food variety
    public static final ModConfigSpec.IntValue FOOD_MAKER_TICKS;
    public static final ModConfigSpec.IntValue FOOD_MAKER_SPRING_TICKS;
    public static final ModConfigSpec.IntValue FOOD_MAKER_WINDS;
    public static final ModConfigSpec.IntValue FOOD_MAKER_FE;
    // M37: winding with the crank, liquid fertilizer and the fertilizer maker
    public static final ModConfigSpec.IntValue WIND_TICKS_PER_CHARGE, WIND_CLICKS_PER_CHARGE;
    public static final ModConfigSpec.DoubleValue WIND_MULTIBLOCK_FILTER, WIND_OSMOSIS, WIND_WATER_CHANGER,
            WIND_WATER_PUMP, WIND_FERTILIZER_MAKER;
    // M41: Create's rotation for the tank's FE buffer (drive adapter, shaft on the cabinet)
    public static final ModConfigSpec.IntValue DRIVE_FULL_SPEED, DRIVE_FE, DRIVE_MAX_FE;
    public static final ModConfigSpec.DoubleValue DRIVE_STRESS_PER_FE, DRIVE_IDLE_STRESS;
    public static final ModConfigSpec.ConfigValue<java.util.List<? extends String>> DRIVE_CABINET_SIDES;
    /** M50: the care of tanks on Create contraptions (features.compat.create.travelCare). */
    public static final ModConfigSpec.DoubleValue TRAVEL_DYNAMO_SPEED;
    public static final ModConfigSpec.IntValue TRAVEL_BATTERY_FE;
    public static final ModConfigSpec.DoubleValue FERT_PORTION_BLOCKS, FERT_DECAY, FERT_PLANT_USE, FERT_BOOST, FERT_OVERDOSE, FERT_ALGAE, FERT_PIPE_UP_TO;
    public static final ModConfigSpec.IntValue FERT_MAKER_TICKS, FERT_MAKER_FE;
    public static final ModConfigSpec.DoubleValue DIET_VARIETY_DAYS;
    public static final ModConfigSpec.IntValue DIET_VARIETY_GROUPS;
    public static final ModConfigSpec.DoubleValue DIET_VARIETY_RECOVERY;
    public static final ModConfigSpec.DoubleValue DIET_POOR_FED_DAYS;
    public static final ModConfigSpec.DoubleValue DIET_SHRIMP_FOOD_FACTOR;
    // M27: the monitors
    public static final ModConfigSpec.IntValue MONITOR_RANGE;
    public static final ModConfigSpec.IntValue MONITOR_FE_PER_BLOCK;

    // misc
    public static final ModConfigSpec.BooleanValue SIMULATE_UNLOADED_TIME;

    // M14: shrimp, crayfish, snails, dwarf clawed frogs, algae, stocking
    public static final ModConfigSpec.IntValue CRITTERS_MAX_PER_TANK;
    public static final ModConfigSpec.DoubleValue CRITTERS_SHRIMP_BREEDING;
    public static final ModConfigSpec.DoubleValue CRITTERS_CRAYFISH_BREEDING;
    public static final ModConfigSpec.DoubleValue CRITTERS_SNAIL_BREEDING;
    public static final ModConfigSpec.BooleanValue CRITTERS_BETTAS_HUNT;
    /** M29 part d: the big crayfish (small animals, fish and plants per day) and the axolotls (breeding, heat). */
    public static final ModConfigSpec.DoubleValue BIG_CRAYFISH_PREY, BIG_CRAYFISH_FISH, BIG_CRAYFISH_PLANTS;
    public static final ModConfigSpec.DoubleValue AXOLOTL_BREEDING, AXOLOTL_EGG_DAYS, AXOLOTL_HEAT_DAMAGE;
    /** M32 part a: animals of other mods with a profile (breeding speed, health timers). */
    public static final ModConfigSpec.DoubleValue FOREIGN_BREEDING_SPEED, FOREIGN_HEALTH_SPEED;
    public static final ModConfigSpec.DoubleValue CRITTERS_BIOFILM;
    public static final ModConfigSpec.DoubleValue CRITTERS_NET_CHANCE;
    public static final ModConfigSpec.IntValue CRITTERS_NET_COOLDOWN;
    public static final ModConfigSpec.DoubleValue CRITTERS_MUD_CHANCE;
    public static final ModConfigSpec.DoubleValue FROGS_FOOD_SHARE;
    public static final ModConfigSpec.DoubleValue FROGS_AIR_MINUTES;
    /** M47 part c: frog breeding. */
    public static final ModConfigSpec.DoubleValue FROGS_BREEDING_SPEED, FROGS_SPAWN_HATCH_DAYS, FROGS_TADPOLE_DAYS, FROGS_FROGLET_DAYS;
    public static final ModConfigSpec.IntValue FROGS_MAX_TADPOLES;
    public static final ModConfigSpec.IntValue STOCKING_SNAILS_PER_FISH;
    public static final ModConfigSpec.IntValue STOCKING_SHRIMP_PER_FISH;
    public static final ModConfigSpec.IntValue STOCKING_CRAYFISH_PER_FISH;
    public static final ModConfigSpec.DoubleValue STOCKING_FROGS_PER_FISH;
    // M18: young animals count in fractions of a fish
    public static final ModConfigSpec.DoubleValue STOCKING_EGG;
    public static final ModConfigSpec.DoubleValue STOCKING_LARVA;
    public static final ModConfigSpec.DoubleValue STOCKING_FRY;
    public static final ModConfigSpec.DoubleValue STOCKING_JUVENILE;
    public static final ModConfigSpec.DoubleValue STOCKING_SUBADULT;
    public static final ModConfigSpec.DoubleValue ALGAE_GROWTH_SPEED;
    public static final ModConfigSpec.DoubleValue ALGAE_CLEANER_STRENGTH;

    // M19: tankmates
    public static final ModConfigSpec.DoubleValue TANKMATES_BREEDING_SPEED;
    public static final ModConfigSpec.DoubleValue TANKMATES_CLUTCH_SPEED;
    public static final ModConfigSpec.DoubleValue TANKMATES_GESTATION_DAYS;
    // M21.8 seahorses
    public static final ModConfigSpec.DoubleValue SEAHORSE_MAX_FLOW, SEAHORSE_FEEDINGS, SEAHORSE_FAST_SHARE, SEAHORSE_POUCH_DAYS;
    public static final ModConfigSpec.BooleanValue SEAHORSE_NEED_POSTS, SEAHORSE_HARASSED;

    public static final ModConfigSpec.IntValue TANKMATES_MAX_FRY;
    public static final ModConfigSpec.IntValue TANKMATES_BOX_CAPACITY;
    public static final ModConfigSpec.DoubleValue TANKMATES_FRY_EATEN;
    public static final ModConfigSpec.DoubleValue TANKMATES_EGGS_EATEN;
    public static final ModConfigSpec.BooleanValue TANKMATES_SHOAL_STRESS;
    public static final ModConfigSpec.DoubleValue TANKMATES_STOCKING;
    public static final ModConfigSpec.DoubleValue TANKMATES_BETTA_AGGRESSION;
    public static final ModConfigSpec.DoubleValue TANKMATES_LOACH_SNAILS;
    /** M29: small fish and shrimp an adult angelfish eats per day; how hard cichlid parents drive intruders off their brood. */
    public static final ModConfigSpec.DoubleValue TANKMATES_PREDATION;
    public static final ModConfigSpec.DoubleValue TANKMATES_BROOD_DEFENCE;
    /** M29 part b: snails a puffer eats per day, days until its teeth overgrow without snails or hard food, fin nipping. */
    public static final ModConfigSpec.DoubleValue TANKMATES_PUFFER_SNAILS;
    public static final ModConfigSpec.DoubleValue TANKMATES_PUFFER_TEETH_DAYS;
    public static final ModConfigSpec.DoubleValue TANKMATES_FIN_NIPPING;
    public static final ModConfigSpec.DoubleValue TANKMATES_BOTTOM_SHARE;
    public static final ModConfigSpec.BooleanValue TANKMATES_WATER_CHANGE_COOLS;
    public static final ModConfigSpec.DoubleValue TANKMATES_COOL_CHANGE_SHARE;
    public static final ModConfigSpec.DoubleValue TANKMATES_COOL_CHANGE_DROP;
    public static final ModConfigSpec.DoubleValue TANKMATES_NET_SHARE;

    // M20: salt water and reef tanks
    public static final ModConfigSpec.DoubleValue SALT_SHOCK_SPEED;
    public static final ModConfigSpec.BooleanValue SALT_REFUSE_DEADLY;
    public static final ModConfigSpec.BooleanValue SALT_OCEAN_BUCKETS;
    public static final ModConfigSpec.EnumValue<ForeignSalinity> SALT_FOREIGN;
    public static final ModConfigSpec.BooleanValue SALT_VANILLA_CORALS;
    public static final ModConfigSpec.IntValue REEF_SKIMMER_BLOCKS;
    public static final ModConfigSpec.DoubleValue REEF_LIVE_ROCK_BLOCKS;
    /** M48 part b: copepods of the live rock (mandarin) and the clownfish larvae. */
    public static final ModConfigSpec.DoubleValue REEF_COPEPODS_PER_LIVE_ROCK, REEF_MANDARIN_COPEPODS, REEF_CLOWN_LARVA_DAYS, REEF_CLOWN_LARVA_SURVIVAL;
    /** M49: the sump, its refugium and the calcium reactor; the brackish water animals and the mangroves. */
    public static final ModConfigSpec.DoubleValue SUMP_WATER_BLOCKS, REFUGIUM_NITRATE, CHAETO_DOUBLING_DAYS, CALCIUM_REACTOR_CA, CALCIUM_REACTOR_RUBBLE;
    public static final ModConfigSpec.DoubleValue ARCHER_INSECTS, ARCHER_SPLASH, AMANO_LARVA_DAYS, AMANO_FRESH_LARVA_DAYS, AMANO_LARVA_SURVIVAL, MANGROVE_STAGE_DAYS;
    // M51: the hired aquarist (features.aquaristNpc.enabled)
    public static final ModConfigSpec.IntValue AQUARIST_MIN_TANKS, AQUARIST_ARRIVAL_RADIUS, AQUARIST_RETURN_MIN, AQUARIST_RETURN_MAX, AQUARIST_MAX_TANKS, AQUARIST_WORK_RADIUS,
            AQUARIST_HOME_RADIUS, AQUARIST_WAGE_EMERALDS, AQUARIST_WAGE_FOOD, AQUARIST_LEAVE_DAYS;
    /** M69: several aquarists per player (features.aquaristNpc.team). */
    public static final ModConfigSpec.IntValue AQUARIST_MAX_COUNT, AQUARIST_FRIEND_DAYS, AQUARIST_TANKS_PER, AQUARIST_CALM_DAYS, AQUARIST_GRACE_DAYS;
    public static final ModConfigSpec.DoubleValue AQUARIST_OFFER_DAYS, AQUARIST_UNPAID_SPEED;
    public static final ModConfigSpec.BooleanValue AQUARIST_WAGE, AQUARIST_FTB_TEAMS;
    public static final ModConfigSpec.IntValue REEF_PUMP_BLOCKS;
    public static final ModConfigSpec.DoubleValue REEF_CORAL_GROWTH;
    public static final ModConfigSpec.DoubleValue REEF_CALCIUM_PER_STAGE;
    public static final ModConfigSpec.DoubleValue REEF_CALCIUM_DOSE;
    public static final ModConfigSpec.DoubleValue REEF_NET_SHARE;

    // guide (M6)
    public static final ModConfigSpec.EnumValue<GiveBook> GUIDE_GIVE_BOOK;
    /** M70 (S1): the miniatures of the interiors are kept on disk and sent from there (no interior chunk loads for them). */
    public static final ModConfigSpec.BooleanValue PERFORMANCE_INTERIOR_SNAPSHOTS;
    // M71: ponds
    public static final ModConfigSpec.IntValue POND_MAX_WATER_BLOCKS;
    public static final ModConfigSpec.IntValue POND_RESCAN_TICKS;
    public static final ModConfigSpec.DoubleValue POND_TEMPERATURE_TAU_DAYS;
    public static final ModConfigSpec.DoubleValue POND_MILD_TEMPERATURE;
    public static final ModConfigSpec.DoubleValue POND_RAIN_PER_DAY;
    public static final ModConfigSpec.DoubleValue POND_EVAPORATION_PER_DAY;
    public static final ModConfigSpec.IntValue POND_LOW_LEVEL_BELOW;
    public static final ModConfigSpec.IntValue POND_PUMP_FILTER_BLOCKS;
    public static final ModConfigSpec.DoubleValue POND_MULTIBLOCK_FILTER_FACTOR;
    /** M74: the water features of a pond. */
    public static final ModConfigSpec.DoubleValue POND_WATER_FEATURE_OXYGEN;
    public static final ModConfigSpec.IntValue POND_WATER_FEATURE_FLOW;
    /** M74 follow-up: no natural spawns in the water of a working pond ({@code pond.PondSpawns}). */
    public static final ModConfigSpec.BooleanValue POND_BLOCK_NATURAL_SPAWNS;
    public static final ModConfigSpec.IntValue POND_WATER_FEATURE_FE;
    public static final ModConfigSpec.DoubleValue POND_NATURAL_CLEANING;
    public static final ModConfigSpec.DoubleValue POND_PLANT_CLEANING;
    public static final ModConfigSpec.DoubleValue POND_BLOCKS_PER_FISH;
    public static final ModConfigSpec.IntValue POND_MAX_ANIMALS;
    /** M70 (F3): fish far from every player decide and look for paths only every 4 ticks (they keep swimming every tick). */
    public static final ModConfigSpec.BooleanValue PERFORMANCE_THROTTLE_FAR_FISH_AI;

    // M22.3 wild animals, wild colours, mutations, the magnifier
    public static final ModConfigSpec.DoubleValue WILD_BEAUTIFUL_CHANCE;
    public static final ModConfigSpec.DoubleValue WILD_MUTATION_CHANCE;
    public static final ModConfigSpec.BooleanValue GENES_ALWAYS_VISIBLE;
    // M36
    public static final ModConfigSpec.EnumValue<AnimalSize> SIZE_BETTA;
    public static final ModConfigSpec.IntValue WILD_FISH_NEARBY;
    public static final ModConfigSpec.IntValue WILD_CRITTERS_NEARBY;
    // M28.1: the own spawn pass of the wild animals
    public static final ModConfigSpec.IntValue WILD_PASS_INTERVAL;
    public static final ModConfigSpec.IntValue WILD_PASS_PER_PLAYER;
    /** M46: the small animals' own limit of the spawn pass (they no longer share {@link #WILD_PASS_PER_PLAYER} with the fish). */
    public static final ModConfigSpec.IntValue WILD_PASS_CRITTERS_PER_PLAYER;
    // M23: aeration, oxygen, internal filters, lights
    public static final ModConfigSpec.DoubleValue POWER_AIR_PUMP_FE;
    public static final ModConfigSpec.IntValue AIR_OUTLETS_PER_PUMP;
    public static final ModConfigSpec.DoubleValue OXYGEN_AIR_STONE;
    public static final ModConfigSpec.DoubleValue OXYGEN_SPONGE_FILTER;
    public static final ModConfigSpec.DoubleValue OXYGEN_FILTER;
    public static final ModConfigSpec.DoubleValue OXYGEN_FLOW_PUMP;
    public static final ModConfigSpec.DoubleValue OXYGEN_SURFACE;
    public static final ModConfigSpec.DoubleValue OXYGEN_PER_ANIMAL;
    public static final ModConfigSpec.DoubleValue OXYGEN_PLANTS;
    public static final ModConfigSpec.DoubleValue OXYGEN_STRESS_BELOW;
    public static final ModConfigSpec.DoubleValue OXYGEN_LABYRINTH_STRESS_BELOW;
    public static final ModConfigSpec.IntValue FILTER_SPONGE_BLOCKS;
    public static final ModConfigSpec.IntValue FILTER_CORNER_BLOCKS;
    public static final ModConfigSpec.DoubleValue FILTER_FRY_INTAKE;
    public static final ModConfigSpec.DoubleValue LIGHT_PANEL_BOOST;
    public static final ModConfigSpec.DoubleValue LIGHT_HIGH_POWER_BOOST;
    // M24: nitrate and water changes, pipes and pumps, the crucible, the multiblock external filter
    public static final ModConfigSpec.EnumValue<WaterChangeDifficulty> WATER_CHANGE_DIFFICULTY;
    public static final ModConfigSpec.DoubleValue NITRATE_STRESS_FROM;
    public static final ModConfigSpec.DoubleValue NITRATE_LETHAL_FROM;
    public static final ModConfigSpec.DoubleValue NITRATE_PLANT_UPTAKE;
    public static final ModConfigSpec.DoubleValue NITRATE_REFERENCE_STOCKING;
    public static final ModConfigSpec.IntValue PIPE_GLASS_RATE;
    // M25: water chemistry
    public static final ModConfigSpec.DoubleValue CHEM_TDS_PER_DAY;
    public static final ModConfigSpec.DoubleValue CHEM_REMINERAL_PPM;
    public static final ModConfigSpec.DoubleValue CHEM_LEAF_TANNIN;
    public static final ModConfigSpec.DoubleValue CHEM_LEAF_HALF_LIFE;
    public static final ModConfigSpec.DoubleValue CO2_PER_BUBBLE, CO2_STRESS_FROM, CO2_LETHAL_FROM, CO2_BREATH, CO2_PLANT_UPTAKE, CO2_BIO_BUBBLES, CO2_BIO_DAYS,
            CO2_CYLINDER_DAYS;
    public static final ModConfigSpec.IntValue CO2_STATION_TICKS, CO2_STATION_FE, CO2_FOREIGN_MB;
    public static final ModConfigSpec.DoubleValue RO_RATE, RO_BOOST, RO_WASTE, RO_MEMBRANE, RO_PREFILTER;
    // M25 part c: reef dosing
    public static final ModConfigSpec.DoubleValue DOSING_CA_PER_ML, DOSING_KH_PER_ML, DOSING_MG_PER_ML, DOSING_TRACE_PER_ML, DOSING_MG_DROP,
            DOSING_TRACE_USE;
    public static final ModConfigSpec.IntValue DOSING_CANISTER_ML, DOSING_MAX_ML;
    public static final ModConfigSpec.IntValue RO_FE;
    public static final ModConfigSpec.IntValue PIPE_STEEL_RATE;
    public static final ModConfigSpec.IntValue PIPE_PUMP_RATE;
    public static final ModConfigSpec.IntValue POWER_PUMP_FE;
    public static final ModConfigSpec.IntValue CRUCIBLE_TICKS;
    public static final ModConfigSpec.IntValue CRUCIBLE_FE;
    public static final ModConfigSpec.IntValue MEDIA_SPONGE_BLOCKS;
    public static final ModConfigSpec.IntValue MEDIA_CERAMIC_BLOCKS;
    public static final ModConfigSpec.IntValue MEDIA_CARBON_BLOCKS;
    public static final ModConfigSpec.IntValue MEDIA_PEAT_BLOCKS;
    public static final ModConfigSpec.DoubleValue MEDIA_DIRT_PER_DAY;
    public static final ModConfigSpec.IntValue MULTIBLOCK_FILTER_MAX_CHAMBERS;

    // M30: big tanks and big animals
    // M31: terrarium and paludarium
    public static final ModConfigSpec.DoubleValue TERRA_PALUDARIUM_LAND, TERRA_TERRARIUM_LAND, TERRA_MAT_LIFT, TERRA_LAMP_AIR, TERRA_BASK_LIFT,
            TERRA_LAMP_UV, TERRA_SKY_UV, TERRA_MIST_HUMIDITY, TERRA_WATER_HUMIDITY, TERRA_PLANT_HUMIDITY, TERRA_TAU_AIR, TERRA_TAU_HUMIDITY,
            TERRA_MISTER_MB, TERRA_HARM_DAYS, POWER_HEAT_MAT_FE, POWER_MISTER_FE;
    /** M35 (question C1): land animals of other mods without a profile that the terrarium box catches all the same. */
    public static final ModConfigSpec.ConfigValue<java.util.List<? extends String>> TERRA_BOX_ALLOW;
    // M31 part b: turtles
    public static final ModConfigSpec.DoubleValue TERRA_BRUMATION_BELOW, TERRA_INCUBATION_SPEED, TERRA_CLUTCH_DAYS;
    public static final ModConfigSpec.BooleanValue TERRA_BRUMATION;
    // M31 part d: mobs in glass
    public static final ModConfigSpec.DoubleValue TERRA_MOB_CATCH_HEALTH;
    public static final ModConfigSpec.BooleanValue TERRA_MOB_UNDEAD_BURN, TERRA_MOB_BREEDING;
    public static final ModConfigSpec.IntValue BIG_MAX_SIZE_X, BIG_MAX_SIZE_Y, BIG_MAX_SIZE_Z, INTERIOR_SCALE8_ABOVE, INTERIOR_SCALE4_ABOVE;
    public static final ModConfigSpec.DoubleValue BIG_LONG_SIDE, BIG_SHORT_SIDE, BIG_HEIGHT, BIG_WATER, BIG_DOLPHIN_HUNGRY_DAYS, BIG_SPAWN_CHANCE,
            BIG_TUB_SLOWNESS, BIG_NET_CHANCE, BIG_LEADER_CHANCE;
    public static final ModConfigSpec.IntValue BIG_WILD_NEARBY;

    static {
        ModConfigSpec.Builder b = new ModConfigSpec.Builder();

        b.comment("Aquarium tank (multiblock) settings").push("tank");
        TANK_MAX_SIZE_X = b.comment("Maximum tank size along X in blocks").defineInRange("maxSizeX", 16, 1, 64);
        TANK_MAX_SIZE_Y = b.comment("Maximum tank size along Y in blocks").defineInRange("maxSizeY", 16, 1, 64);
        TANK_MAX_SIZE_Z = b.comment("Maximum tank size along Z in blocks").defineInRange("maxSizeZ", 16, 1, 64);
        TANK_FREE_SHAPES = b.comment("Allow any face-connected tank shape (L, T, steps ...) within the maximum size; false = cuboids only (as before 1.2)").define("freeShapes", true);
        TANK_MAX_ENTITIES = b.comment("Maximum number of inhabitant entities per tank").defineInRange("maxEntities", 64, 1, 1024);
        TANK_HARD_CAP_PER_WATER_BLOCK = b.comment("Hard limit of adult animals per water block").defineInRange("hardCapPerWaterBlock", 6, 1, 64);
        TANK_OVERCROWDED_PER_WATER_BLOCK = b.comment("Adults per water block from which health starts to drop").defineInRange("overcrowdedPerWaterBlock", 2, 1, 64);
        TANK_MIN_FILL_TO_INSERT = b.comment("Minimum fill fraction before inhabitants can be inserted; a tank with animals is not drained below it (M79.9: 0.25, was 0.5)")
                .defineInRange("minFillToInsert", MIN_FILL, 0.0, 1.0);
        TANK_WATER_HEADROOM = b.comment("Air gap below the top glass of a full tank in 1/16 block (the top layer holds the same water, it only looks less full); 0 = water up to the rim").defineInRange("waterHeadroom", 1, 0, 8);
        // M21.5
        PROTECT_FROM_EXPLOSIONS_AND_PISTONS = b.comment("Break protection (switch in the tank menu) also stops explosions and pistons (false: it only stops players breaking the tank)")
                .define("protectFromExplosionsAndPistons", true);
        b.pop();

        b.comment("Which animals live in tanks (M16). Order: deny, allow, tag #bettacraft:tank_blacklist, tag #bettacraft:tank_inhabitants,",
                "bosses (#c:bosses), size, hostile mobs, no water animal").push("inhabitants");
        INHABITANTS_ALLOW = b.comment("Entity ids that always go into tanks, whatever their size: \"modid:name\", \"modid:*\" for all animals of a mod")
                .defineListAllowEmpty("allow", java.util.List.of(), () -> "modid:name", org.overengineer.bettacraft.tank.InhabitantRules::validPattern);
        INHABITANTS_DENY = b.comment("Entity ids that never go into tanks (wins over everything): \"modid:name\", \"modid:*\"")
                .defineListAllowEmpty("deny", java.util.List.of(), () -> "modid:name", org.overengineer.bettacraft.tank.InhabitantRules::validPattern);
        INHABITANTS_MAX_HITBOX = b.comment("Largest hitbox width and height in blocks of an animal in a tank (unless listed in allow or the tag)")
                .defineInRange("maxHitbox", 0.8, 0.1, 4.0);
        INHABITANTS_REFUSE_HOSTILE = b.comment("Refuse hostile mobs (spawn category monster, e.g. the Cataclysm lionfish) unless they are allowed")
                .define("refuseHostile", true);
        INHABITANTS_TADPOLES = b.comment("A tadpole in a tank that grows up: LEAVE_AS_FROG = the frog hops out in front of the tank, STAY_TADPOLE = it",
                        "never grows up while it lives in a tank")
                .defineEnum("tadpoles", Tadpoles.LEAVE_AS_FROG);
        INHABITANTS_OUTGROWN = b.comment("An animal of another mod that grew bigger than maxHitbox while it lived in a tank (a young animal of a big",
                        "species): BAG_IN_FRONT = it is put into a fish bag that drops in front of the tank, KEEP = it stays")
                .defineEnum("outgrown", Outgrown.BAG_IN_FRONT);
        b.pop();

        // M33 part c
        b.comment("Care of every animal in tanks and terraria (M33)").push("care");
        CARE_MODE = b.comment("NORMAL = needs, sickness and death as described in the handbook; NO_DEATH = the needs and sickness stay, but no animal",
                        "in a tank or terrarium dies of hunger, illness, water, temperature, salt, oxygen, drowning or heat, nor is it eaten or killed by",
                        "another animal (at the brink it waits for help); DECOR = no needs at all: never hungry, never sick, nothing dies (decoration",
                        "tanks). A player and /kill still kill; the preset \"decor\" sets DECOR")
                .translation("bettacraft.configuration.careMode").defineEnum("mode", CareMode.NORMAL);
        b.pop();

        b.comment("Health of bettas").push("health");
        HEALTH_DAYS_UNTIL_SICK = b.comment("Days without food, or with a wrong temperature or overcrowding, until a betta gets sick").defineInRange("daysUntilSick", 7.0, 0.1, 1000.0);
        HEALTH_DAYS_SICK_UNTIL_DEATH = b.comment("Days of sickness until death").defineInRange("daysSickUntilDeath", 14.0, 0.1, 1000.0);
        HEALTH_HUNGRY_AFTER_DAYS = b.comment("Days after a meal until a betta is hungry again (and eats from the feeder or the player's hand)")
                .defineInRange("hungryAfterDays", 1.0, 0.1, 30.0);
        HEALTH_BOTH_BAD_MULTIPLIER = b.comment("Speed multiplier of all health timers while two or more conditions (food, temperature, stocking) are bad").defineInRange("bothBadMultiplier", 2.0, 1.0, 10.0);
        HEALTH_RECOVERY_PER_DAY = b.comment("Sick days removed per good day").defineInRange("recoveryPerDay", 2.0, 0.0, 100.0);
        b.push("oldAge");
        HEALTH_OLD_AGE_ENABLED = b.comment("Whether bettas and tankmates die of old age after the lifespan (not in care.mode NO_DEATH or DECOR)").define("enabled", false);
        HEALTH_OLD_AGE_YEARS = b.comment("Lifespan in in-game years").defineInRange("years", 2.0, 0.1, 100.0);
        HEALTH_OLD_AGE_DAYS_PER_YEAR = b.comment("In-game days per year (Serene Seasons default: 96)").defineInRange("daysPerYear", 96, 1, 10000);
        b.pop();
        b.pop();

        b.comment("Water temperature").push("temperature");
        TEMPERATURE_TAU_DAYS = b.comment("Time constant (in-game days) of the exponential approach of the water to its equilibrium temperature")
                .defineInRange("tauDays", 0.1, 0.0, 10.0);
        TEMPERATURE_TOLERATED_MIN = b.comment("Lowest water temperature (C) bettas tolerate; colder water stresses them (the best range is breeding.minTemp to maxTemp)")
                .defineInRange("toleratedMin", 24.0, 0.0, 50.0);
        TEMPERATURE_TOLERATED_MAX = b.comment("Highest water temperature (C) bettas tolerate; warmer water stresses them")
                .defineInRange("toleratedMax", 30.0, 0.0, 50.0);
        b.pop();

        b.comment("Breeding in Bettacraft tanks: conditioning, bubble nest, spawning, eggs and fry").push("breeding");
        BREEDING_MIN_TEMP = b.comment("Lowest water temperature for nest building and spawning").defineInRange("minTemp", 26.0, 0.0, 50.0);
        BREEDING_MAX_TEMP = b.comment("Highest water temperature for nest building and spawning").defineInRange("maxTemp", 28.0, 0.0, 50.0);
        BREEDING_CONDITIONING_DAYS = b.comment("Days a betta stays conditioned (ready for breeding sooner) after a portion of live food")
                .defineInRange("conditioningDays", 2.0, 0.0, 100.0);
        BREEDING_READY_DAYS = b.comment("Days a healthy, fed pair needs in breeding conditions before the male starts a nest (live food halves it)")
                .defineInRange("readyDays", 0.25, 0.0, 100.0);
        BREEDING_NEST_BUILD_DAYS = b.comment("Days the male needs to build the bubble nest").defineInRange("nestBuildDays", 0.25, 0.0, 100.0);
        BREEDING_MIN_EGGS = b.comment("Minimum eggs per spawning").defineInRange("minEggs", 8, 1, 64);
        BREEDING_MAX_EGGS = b.comment("Maximum eggs per spawning").defineInRange("maxEggs", 20, 1, 64);
        BREEDING_MIN_SURVIVAL = b.comment("Share of larvae that become fry with poor care").defineInRange("minSurvival", 0.6, 0.0, 1.0);
        BREEDING_MAX_SURVIVAL = b.comment("Share of larvae that become fry with perfect care (temperature, stocking, fed male)").defineInRange("maxSurvival", 0.9, 0.0, 1.0);
        BREEDING_FEMALE_COOLDOWN_DAYS = b.comment("Days before a female can spawn again").defineInRange("femaleCooldownDays", 3.0, 0.0, 100.0);
        BREEDING_FEMALE_DAMAGE_PER_DAY = b.comment("Health points per day a female loses while the male guards the nest and chases her (bettas have 6)")
                .defineInRange("femaleDamagePerDay", 2.0, 0.0, 100.0);
        BREEDING_MALE_EATS_FRY_PER_DAY = b.comment("Chance per day and free-swimming fry that an adult male in the tank eats it")
                .defineInRange("maleEatsFryPerDay", 0.3, 0.0, 10.0);
        BREEDING_MUTATION_CHANCE = b.comment("Chance per allele that it mutates into a random allele").defineInRange("mutationChance", 0.01, 0.0, 1.0);
        BREEDING_MIRROR_BONUS = b.comment("Mirror training: a male that flared at a mirror stick during the last in-game day gets ready for a nest this many times faster (1 = no bonus, the mirror is then purely cosmetic)")
                .defineInRange("mirrorReadinessBonus", 1.25, 1.0, 4.0);
        b.pop();

        b.comment("Fights between males and predators (#bettacraft:predators) in tanks").push("combat");
        COMBAT_MALES_FIGHT = b.comment("Adult males in the same tank fight until one dies").define("malesFight", true);
        COMBAT_FIGHT_DAYS = b.comment("In-game days a fight between two males lasts (until the loser dies)").defineInRange("fightDays", 1.0, 0.01, 100.0);
        COMBAT_PREDATOR_ATTACKS_PER_DAY = b.comment("Attacks per in-game day of a predator (#bettacraft:predators) on small inhabitants")
                .defineInRange("predatorAttacksPerDay", 4.0, 0.0, 1000.0);
        HEALTH_HEAL_PER_DAY = b.comment("Health points per day a fed, healthy betta in a tank regains (wounds from fights and chasing)")
                .defineInRange("healPerDay", 2.0, 0.0, 100.0);
        b.pop();

        b.comment("Food").push("food");
        FOOD_FRY_PER_ITEM = b.comment("Fry fed by one portion of fry food (infusoria, artemia nauplii)").defineInRange("fryPerItem", 20, 1, 256);
        FOOD_CULTURE_DAYS = b.comment("Days an infusoria or artemia culture needs to become ready").defineInRange("cultureDays", 1.0, 0.0, 100.0);
        // M21.8 artemiaCystStackSize: gone in M35.1 (jars always stack to 64; FeatureMigration removes the old key)
        b.pop();

        b.comment("Duration of the life stages in in-game days").push("stages");
        STAGE_EGG_DAYS = b.comment("Egg in the bubble nest").defineInRange("eggDays", 0.5, 0.01, 100.0);
        STAGE_LARVA_DAYS = b.comment("Larva hanging in the bubble nest").defineInRange("larvaDays", 0.5, 0.01, 100.0);
        STAGE_FRY_DAYS = b.comment("Free-swimming fry (needs fry food)").defineInRange("fryDays", 2.0, 0.01, 100.0);
        STAGE_JUVENILE_DAYS = b.comment("Juvenile").defineInRange("juvenileDays", 2.5, 0.01, 100.0);
        STAGE_SUBADULT_DAYS = b.comment("Subadult, then the betta is adult").defineInRange("subadultDays", 3.5, 0.01, 100.0);
        b.pop();

        b.comment("Tank interior dimension").push("interior");
        INTERIOR_DEFAULT_SCALE = b.comment("Interior blocks per tank block for NEW tanks (4, 8 or 16). Existing tanks keep their scale.")
                .defineInList("defaultScale", 16, java.util.Arrays.asList(4, 8, 16)); // not List.of: NPE on null check
        INTERIOR_SUBSTRATE_COSTS_BLOCK = b.comment("Setting a floor texture consumes one block").define("substrateCostsBlock", true);
        INTERIOR_TROWEL_FLOORS_PER_BLOCK = b.comment("Substrate trowel: floor blocks one block covers (the use is rounded up, the rest stays as credit in the trowel;",
                        "removing gives back what each floor block cost)").defineInRange("trowelFloorsPerBlock", 2, 1, 16);
        INTERIOR_TROWEL_FILL_AREA = b.comment("Substrate trowel: the fill stays in a rectangle of this size around the clicked floor block, \"width x depth\"",
                        "(e.g. 64x64; each 1 to 1024; an invalid value becomes 64x64)")
                .define("trowelFillArea", org.overengineer.bettacraft.tank.interior.trowel.TrowelArea.DEFAULT_TEXT,
                        org.overengineer.bettacraft.tank.interior.trowel.TrowelArea::valid);
        INTERIOR_MAX_RENDERED_BLOCKS = b.comment("Maximum number of non-air interior blocks synced/rendered as miniature per tank")
                .defineInRange("maxRenderedBlocks", 262144, 0, 16777216);
        INTERIOR_LEAVE_SNEAK_TICKS = b.comment("Ticks you have to hold sneak to leave the interior").defineInRange("leaveSneakTicks", 60, 10, 1200);
        INTERIOR_LEAVE_LOOK_UP = b.comment("While sneaking you also have to look up at least this many degrees above the horizon to leave the interior (0 = sneaking alone is enough)")
                .defineInRange("leaveLookUpDegrees", 60, 0, 89);
        INTERIOR_SYNC_RANGE = b.comment("Players within this many blocks of a tank receive its miniature").defineInRange("syncRange", 96, 16, 512);
        INTERIOR_PREPARATION_BUDGET_MS = b.comment("Server time per tick (ms) for building new interiors in the background (more = ready sooner, less = smoother ticks)")
                .defineInRange("preparationBudgetMs", 8, 1, 50);
        b.pop();

        b.comment("Drops").push("drops");
        DROPS_ARTEMIA_FROM_SAND_CHANCE = b.comment("Chance that breaking sand (#bettacraft:artemia_sand) drops a jar of artemia cysts").defineInRange("artemiaFromSandChance", ARTEMIA_SAND_CHANCE, 0.0, 1.0);
        b.pop();

        b.comment("Water quality of tanks: waste of the animals and of uneaten food lowers it, filters slow that down, fresh water",
                "(a water change: drain buckets, pour fresh water in) brings it back. 100% = clean water.").push("waterQuality");
        WATER_QUALITY_ENABLED = b.comment("Whether the water quality changes at all and stresses bettas when it is bad").define("qualityEnabled", true);
        WATER_QUALITY_BASE_DECLINE = b.comment("Water quality lost per in-game day in every tank, even without animals (0.01 = 1%)")
                .defineInRange("baseDeclinePerDay", 0.01, 0.0, 1.0);
        WATER_QUALITY_PER_ANIMAL = b.comment("Additional water quality lost per in-game day for each animal per water block",
                        "(two bettas in four water blocks: 0.5 x this value)")
                .defineInRange("declinePerAnimalPerDay", 0.04, 0.0, 10.0);
        WATER_QUALITY_PER_OVERFED = b.comment("Water quality lost per water block for each portion a fish gets that is not hungry",
                        "(fed again within half a day: the food rots)")
                .defineInRange("declinePerOverfedPortion", 0.01, 0.0, 1.0);
        WATER_QUALITY_FILTER_EFFICIENCY = b.comment("Share of the waste that a filter removes when it is large enough for the tank",
                        "(smaller filters remove a matching part of it)")
                .defineInRange("filterEfficiency", 0.8, 0.0, 1.0);
        WATER_QUALITY_EXTERNAL_FILTER_BLOCKS = b.comment("Water blocks one external filter (block or in a cabinet) keeps clean")
                .defineInRange("externalFilterBlocks", 32, 0, 4096);
        WATER_QUALITY_INTERNAL_FILTER_BLOCKS = b.comment("Water blocks one internal filter (in the interior) keeps clean")
                .defineInRange("internalFilterBlocks", 16, 0, 4096);
        WATER_QUALITY_BAD_BELOW = b.comment("Below this water quality bettas are stressed (like by a wrong temperature)")
                .defineInRange("badBelow", 0.35, 0.0, 1.0);
        b.pop();

        b.comment("Floating plants on the water surface of tanks (duckweed, Amazon frogbit, salvinia, red root floater; lily pads stay",
                "as they are). With light and nutrients (the waste in the water) they grow, form offshoots and take up waste.").push("floatingPlants");
        PLANTS_GROWTH_SPEED = b.comment("Growth speed of floating plants (1 = normal, 0 = they never grow or multiply)")
                .defineInRange("growthSpeed", 1.0, 0.0, 20.0);
        PLANTS_MAX_COVERAGE = b.comment("Share of the water surface covered by leaves above which no new offshoots form (0.6 = 60%)")
                .defineInRange("maxCoverage", 0.6, 0.0, 1.0);
        PLANTS_DENSE_FROM = b.comment("From this coverage the cover is dense: the menu warns, the plants shade each other (slower growth)",
                        "and some pellets of the feeder stay on the leaves")
                .defineInRange("denseCoverFrom", 0.5, 0.0, 1.0);
        PLANTS_WASTE_UPTAKE = b.comment("Water quality per in-game day the plants take up for each block of leaf area per water block,",
                        "while they have light (0 = plants do not clean the water)")
                .defineInRange("wasteUptake", 0.04, 0.0, 1.0);
        PLANTS_BREEDING_BONUS = b.comment("Floating plants (at least 10% cover) make a male ready for a nest this many times faster (1 = off)")
                .defineInRange("breedingBonus", 1.15, 1.0, 4.0);
        PLANTS_PELLETS_ON_LEAVES = b.comment("Share of the feeder's food that stays on the leaves under a full cover (rots in the water;",
                        "starts at denseCoverFrom, 0 = off)")
                .defineInRange("pelletsOnLeaves", 0.25, 0.0, 1.0);
        PLANTS_MAX_PER_TANK = b.comment("Most floating plants one tank holds").defineInRange("maxPerTank", 256, 1, 4096);
        PLANTS_BOTTLE_CHANCE = b.comment("Chance that filling a glass bottle with swamp water also brings up duckweed")
                .defineInRange("bottleDuckweedChance", 0.15, 0.0, 1.0);
        PLANTS_FISHING_CHANCE = b.comment("Chance that fishing in a swamp or mangrove swamp brings up a floating plant instead of the catch")
                .defineInRange("fishingChance", 0.06, 0.0, 1.0);
        b.pop();

        b.comment("Aquarium plants in the tank interior (M13: Java fern, Anubias, Bucephalandra, Java moss, Cryptocoryne, Amazon sword,",
                "stem plants, Vallisneria, Monte Carlo, tiger lotus). They grow from a cutting into plants of many blocks with light,",
                "nutrients (the waste in the water) and a fitting temperature, also while nobody is in the interior.").push("interiorPlants");
        AQUATIC_GROWTH_SPEED = b.comment("Growth speed of aquarium plants (1 = normal, 0 = they never grow or spread)")
                .defineInRange("plantGrowthSpeed", 1.0, 0.0, 50.0);
        AQUATIC_WASTE_UPTAKE = b.comment("Water quality per in-game day the plants take up per tank block of plant mass (4096 plant blocks",
                        "at scale 16) and water block, while they have light (0 = plants do not clean the water)")
                .defineInRange("plantWasteUptake", 0.5, 0.0, 10.0);
        AQUATIC_BREEDING_BONUS = b.comment("A well planted tank (plants of at least 3% of the water volume) makes a male ready for a nest",
                        "this many times faster (1 = off)")
                .defineInRange("plantBreedingBonus", 1.1, 1.0, 4.0);
        AQUATIC_HIDING = b.comment("Share of the chases after spawning a female escapes by hiding in dense plants (reached at 8% of",
                        "the water volume; 0 = plants give no hiding spots)")
                .defineInRange("hidingSpots", 0.6, 0.0, 1.0);
        AQUATIC_MAX_PER_TANK = b.comment("Most aquarium plants (roots) one tank interior holds; side shoots and runners stop there")
                .defineInRange("maxPlantsPerTank", 48, 1, 1024);
        FOREIGN_PLANT_FACTOR = b.comment("M38: a plant or coral of Minecraft or another mod in the interior (features.aquaticPlants.foreignPlants)",
                        "works like a full-grown plant of ours of the same growth form times this (nitrate, waste, breeding, hiding;",
                        "live rock of other mods: times our live rock). They do not grow and have no needs, so a little less (0 = no effect)")
                .defineInRange("foreignPlantFactor", 0.6, 0.0, 2.0);
        AQUATIC_SPREAD = b.comment("Whether full-grown stem plants, Vallisneria, Monte Carlo and Cryptocoryne form side shoots and runners")
                .define("plantsSpread", true);
        AQUATIC_FISHING_CHANCE = b.comment("Chance that fishing in a jungle, river or swamp brings up an aquarium plant instead of the catch")
                .defineInRange("plantFishingChance", 0.05, 0.0, 1.0);
        AQUATIC_BOTTLE_CHANCE = b.comment("Chance that filling a glass bottle with swamp water also brings up a cutting (Cryptocoryne,",
                        "Ludwigia, Rotala)")
                .defineInRange("bottleCuttingChance", 0.05, 0.0, 1.0);
        AQUATIC_MOSS_CHANCE = b.comment("Chance that shears on a moss block next to water give Java moss")
                .defineInRange("mossChance", 0.5, 0.0, 1.0);
        // M22.4: no plant only at the wandering trader
        AQUATIC_NET_SHARE = b.comment("Share of the aquarium net's catches in rivers, jungle water and swamps that is an aquarium plant from the",
                        "bottom (times critters.netChance; features.aquaticPlants.netCatches; 0 = the net brings up no plants)")
                .defineInRange("netPlantShare", org.overengineer.bettacraft.sources.WildTables.NET_PLANT_SHARE, 0.0, 1.0);
        NET_PLANTS_RIVER = plantList(b, "netPlantsRiver", "Plants the net brings up in rivers", org.overengineer.bettacraft.sources.WildTables.NET_PLANTS_RIVER);
        NET_PLANTS_JUNGLE = plantList(b, "netPlantsJungle", "Plants the net brings up in jungle water", org.overengineer.bettacraft.sources.WildTables.NET_PLANTS_JUNGLE);
        NET_PLANTS_SWAMP = plantList(b, "netPlantsSwamp", "Plants the net brings up in swamps", org.overengineer.bettacraft.sources.WildTables.NET_PLANTS_SWAMP);
        FISHING_PLANTS_JUNGLE = plantList(b, "fishingPlantsJungle", "Plants fishing brings up in jungles (plantFishingChance)",
                org.overengineer.bettacraft.sources.WildTables.FISHING_PLANTS_JUNGLE);
        FISHING_PLANTS_RIVER = plantList(b, "fishingPlantsRiver", "Plants fishing brings up in rivers (plantFishingChance)",
                org.overengineer.bettacraft.sources.WildTables.FISHING_PLANTS_RIVER);
        FISHING_PLANTS_SWAMP = plantList(b, "fishingPlantsSwamp", "Plants fishing brings up in swamps (plantFishingChance)",
                org.overengineer.bettacraft.sources.WildTables.FISHING_PLANTS_SWAMP);
        FISHING_PLANTS_MANGROVE = plantList(b, "fishingPlantsMangrove", "Plants fishing brings up in mangrove swamps (plantFishingChance)",
                org.overengineer.bettacraft.sources.WildTables.FISHING_PLANTS_MANGROVE);
        b.pop();

        b.comment("Evaporation: open tanks slowly lose water. A lid, the feeder or a light on a top block covers that block.").push("evaporation");
        EVAPORATION_ENABLED = b.comment("Whether open tanks lose water").define("evaporationEnabled", true);
        EVAPORATION_MB_PER_DAY = b.comment("Water (mB) one uncovered top block loses per in-game day at 25 C (warmer water evaporates faster)")
                .defineInRange("mbPerBlockPerDay", 20.0, 0.0, 1000.0);
        b.pop();

        b.comment("Power: the devices can need Forge Energy (FE). Every tank has one energy store for all its devices; it is charged by",
                "any FE cable or generator at a tank block, an external filter, a cabinet under the tank or a light on it, or with the crank",
                "at a cabinet under the tank or an attached external filter (no power mod needed).").push("power");
        POWER_COSTS = b.comment("What the devices cost: OFF = no device needs power, EASY = a third of the FE values (all consumers),",
                "HARD = the FE values as they are. Replaces the old switches heaterRequiresEnergy, filterRequiresEnergy, lightRequiresEnergy,",
                "airPumpRequiresEnergy, pumpsRequireEnergy and misterRequiresEnergy (an old config with any of them on becomes HARD)")
                .defineEnum("costs", PowerCosts.OFF);
        POWER_HEATER_FE_PER_BLOCK = b.comment("FE per tick a heater needs for each water block it heats (only while it heats;",
                        "heating water costs far more than running a filter or a light)")
                .defineInRange("heaterFePerBlock", 8.0, 0.0, 1000.0);
        POWER_COOLER_FE_PER_BLOCK = b.comment("FE per tick a cooler needs for each water block it cools (only while it cools)")
                .defineInRange("coolerFePerBlock", 8.0, 0.0, 1000.0);
        POWER_FILTER_FE = b.comment("FE per tick of each filter").defineInRange("filterFePerTick", 10, 0, 100000);
        POWER_LIGHT_FE = b.comment("FE per tick of each lit light block on a tank").defineInRange("lightFePerTick", 4, 0, 100000);
        POWER_STORE_PER_BLOCK = b.comment("FE the tank's store holds per water block of the tank (80000: a full store runs a 2x2x2 tank with filter,",
                        "light and a heater that heats one in-game day on EASY)").defineInRange("storePerWaterBlock", 80000, 1000, 100000000);
        POWER_STORE_PER_CABINET = b.comment("FE every cabinet block under the tank (and every cabinet joined to them) adds to the tank's store")
                .defineInRange("storePerCabinet", 20000, 0, 100000000);
        POWER_CRANK_FE = b.comment("FE one click of the crank at a cabinet or an attached external filter puts into the tank's store",
                        "(holding the crank clicks about five times a second: 6500 = about 20 seconds for one day of a 2x2x2 tank on EASY)")
                .defineInRange("crankFePerClick", 6500, 1, 10000000);
        b.pop();

        // M23
        b.comment("Air pumps, air stones and the oxygen in the water (features.equipment.aeration, features.waterChemistry.oxygen)").push("aeration");
        POWER_AIR_PUMP_FE = b.comment("FE per tick an air pump needs for each air stone or sponge filter it drives (times its power regulator)")
                .defineInRange("airPumpFePerOutlet", 2.0, 0.0, 10000.0);
        AIR_OUTLETS_PER_PUMP = b.comment("Air stones and sponge filters one air pump drives at full strength (more share its air and bubble less)")
                .defineInRange("outletsPerPump", 4, 1, 64);
        OXYGEN_AIR_STONE = b.comment("Oxygen exchange of one air stone at 100 %, in water blocks per day (like the filters' cleaning: a stone keeps that much water",
                "near saturation)").defineInRange("airStoneExchange", 30.0, 0.0, 10000.0);
        OXYGEN_SPONGE_FILTER = b.comment("Oxygen exchange of one running sponge filter (its air lift), in water blocks per day")
                .defineInRange("spongeFilterExchange", 15.0, 0.0, 10000.0);
        OXYGEN_FILTER = b.comment("Oxygen exchange of one motor filter (its outlet moves the surface), in water blocks per day")
                .defineInRange("filterExchange", 6.0, 0.0, 10000.0);
        OXYGEN_FLOW_PUMP = b.comment("Oxygen exchange of one flow pump, in water blocks per day").defineInRange("flowPumpExchange", 8.0, 0.0, 10000.0);
        OXYGEN_SURFACE = b.comment("Oxygen exchange of the still water surface per day, times top blocks / water blocks")
                .defineInRange("surfaceExchange", 2.0, 0.0, 1000.0);
        OXYGEN_PER_ANIMAL = b.comment("Oxygen one adult fish uses per day, in mg/L for one water block (at 25 °C; warmer water doubles it every 10 °C)")
                .defineInRange("oxygenPerAnimal", 6.0, 0.0, 1000.0);
        OXYGEN_PLANTS = b.comment("Oxygen a densely planted tank makes per day in full light, in mg/L (at night the plants use a quarter of it)")
                .defineInRange("plantOxygen", 8.0, 0.0, 1000.0);
        OXYGEN_STRESS_BELOW = b.comment("Below this oxygen (mg/L) fish, shrimp and crayfish are stressed (snails a little, frogs not at all)")
                .defineInRange("oxygenStressBelow", 3.5, 0.0, 20.0);
        OXYGEN_LABYRINTH_STRESS_BELOW = b.comment("Below this oxygen (mg/L) bettas and dwarf gouramis are stressed (labyrinth fish breathe air at the surface)")
                .defineInRange("labyrinthStressBelow", 1.0, 0.0, 20.0);
        b.pop();
        b.comment("Internal filters (features.equipment.moreInternalFilters, features.breeding.fryIntake)").push("internalFilters");
        FILTER_SPONGE_BLOCKS = b.comment("Water blocks one sponge filter keeps clean (it needs air from an air pump)")
                .defineInRange("spongeFilterBlocks", 12, 0, 10000);
        FILTER_CORNER_BLOCKS = b.comment("Water blocks one corner filter keeps clean").defineInRange("cornerFilterBlocks", 20, 0, 10000);
        FILTER_FRY_INTAKE = b.comment("Share of the young animals (fish fry, young shrimp, tadpoles) a running motor filter without intake sponge sucks in per day (internal, corner and external filters;",
                "the sponge filter never does; 0 = never)").defineInRange("fryIntakePerDay", 0.15, 0.0, 1000.0);
        b.pop();
        b.comment("Light strength of the aquarium lights (features.equipment.ledTiers): the light bar gives light 15, the stronger lights more").push("lights");
        LIGHT_PANEL_BOOST = b.comment("Extra light of an LED panel over the light bar (light 15 + this, on the share of the tank it covers)")
                .defineInRange("panelBoost", 2.5, 0.0, 15.0);
        LIGHT_HIGH_POWER_BOOST = b.comment("Extra light of a high-power LED over the light bar (light 15 + this, on the share of the tank it covers)")
                .defineInRange("highPowerBoost", 5.0, 0.0, 15.0);
        b.pop();

        // M24
        b.comment("Water changes (M24): nitrate (dissolved waste) rises slowly even with a good filter; only water changes and plants lower it").push("waterchange");
        WATER_CHANGE_DIFFICULTY = b.comment("How often the water must be changed: OFF = never (no nitrate), EASY = 25 % about every 20 days, NORMAL = 25 % about",
                "every 14 days, REALISTIC = 25 % about every 7 days (for a normally stocked tank without plants; more fish need more, plants less)")
                .defineEnum("difficulty", WaterChangeDifficulty.NORMAL);
        NITRATE_STRESS_FROM = b.comment("From this nitrate (mg/L) the fish breed less, the algae grow faster and the tank log warns (the recommended water",
                "changes keep a normally stocked tank below 40)").defineInRange("nitrateStressFrom", 50.0, 1.0, 10000.0);
        NITRATE_LETHAL_FROM = b.comment("From this nitrate (mg/L) the water counts as bad: the animals get sick and in the end die (only after many weeks",
                "without a water change)").defineInRange("nitrateLethalFrom", 120.0, 1.0, 10000.0);
        NITRATE_PLANT_UPTAKE = b.comment("How much nitrate a densely planted tank in good light takes up, times the nitrate a normally stocked tank makes",
                "(1.2: dense plants keep such a tank clean on their own)").defineInRange("plantUptake", 1.2, 0.0, 100.0);
        NITRATE_REFERENCE_STOCKING = b.comment("Adult fish per water block of a normally stocked tank (more fish make nitrate faster, fewer slower)")
                .defineInRange("referenceFishPerBlock", 0.5, 0.01, 100.0);
        b.pop();
        // M25
        b.comment("Water chemistry (M25, features.waterChemistry.enabled): TDS, pH and hardness of the water").push("chemistry");
        CHEM_TDS_PER_DAY = b.comment("TDS (ppm) a normally stocked tank gains per day from food and waste (water changes bring it back towards the normal",
                "water's 250)").defineInRange("tdsPerDay", org.overengineer.bettacraft.chem.WaterChemistry.WASTE_TDS_PER_DAY, 0.0, 1000.0);
        CHEM_REMINERAL_PPM = b.comment("TDS (ppm) one remineralising salt adds to 1000 mB of water").defineInRange("remineraliserPpm", 400.0, 1.0, 100000.0);
        CHEM_LEAF_TANNIN = b.comment("Water blocks one almond leaf colours fully with its tannins (they lower the pH)").defineInRange("leafBlocks", 1.0, 0.01, 1000.0);
        CHEM_LEAF_HALF_LIFE = b.comment("Days until half of the tannins of the almond leaves have faded").defineInRange("leafHalfLifeDays", 7.0, 0.1, 1000.0);
        b.pop();
        b.comment("CO2 dosing (M25, features.co2.enabled): bio CO2, gas cylinders and the filling station").push("co2Dosing");
        CO2_PER_BUBBLE = b.comment("mg/L per day one bubble per second gives one block of water (a bigger tank needs more bubbles)")
                .defineInRange("co2PerBubble", 150.0, 0.0, 100000.0);
        CO2_STRESS_FROM = b.comment("CO2 (mg/L) from which the animals are stressed").defineInRange("co2StressFrom", 35.0, 1.0, 200.0);
        CO2_LETHAL_FROM = b.comment("CO2 (mg/L) from which the water is bad for the animals (sick, in the end dead; bettas and gouramis breathe air and",
                "bear a little more, shrimp less)").defineInRange("co2LethalFrom", 50.0, 1.0, 200.0);
        CO2_BREATH = b.comment("mg/L per day one adult animal per water block breathes out").defineInRange("co2Breath", 2.0, 0.0, 1000.0);
        CO2_PLANT_UPTAKE = b.comment("mg/L per day a densely planted tank in strong light takes up").defineInRange("co2PlantUptake", 30.0, 0.0, 10000.0);
        CO2_BIO_BUBBLES = b.comment("Bubbles per second of a bio CO2 bottle at its best (it starts slowly, varies and fades at the end)")
                .defineInRange("bioCo2Bubbles", 1.0, 0.0, 10.0);
        CO2_BIO_DAYS = b.comment("Days a bio CO2 bottle with four sugar ferments (less sugar: shorter)").defineInRange("bioCo2Days", 4.0, 0.1, 1000.0);
        CO2_CYLINDER_DAYS = b.comment("Days a full CO2 cylinder lasts at one bubble per second").defineInRange("cylinderBubbleDays", 60.0, 0.1, 100000.0);
        CO2_STATION_TICKS = b.comment("Ticks a CO2 filling station needs to fill a cylinder from the flue gas of one burning furnace, smoker, blast",
                "furnace or campfire (more burning fires fill faster)").defineInRange("stationTicksPerCylinder", 24000, 20, 10000000);
        CO2_STATION_FE = b.comment("FE per tick of the compressor of the CO2 filling station while it fills (only while a power option is on)")
                .defineInRange("stationFe", 20, 0, 100000);
        CO2_FOREIGN_MB = b.comment("mB of another mod's CO2 gas (fluid tag #bettacraft:co2_gas) for a full cylinder").defineInRange("foreignCo2Mb", 1000, 1, 1000000);
        b.pop();
        b.comment("Reverse osmosis unit (M25, features.osmosis.enabled)").push("osmosis");
        RO_RATE = b.comment("mB of reverse osmosis water per tick without a pressure pump (it simply runs on the water it gets)")
                .defineInRange("roRate", 1.0, 0.01, 10000.0);
        RO_BOOST = b.comment("How much faster the FE pressure pump makes it (only while a power option is on and it has FE)")
                .defineInRange("roPumpBoost", 4.0, 1.0, 100.0);
        RO_FE = b.comment("FE per tick of the pressure pump").defineInRange("roPumpFe", 20, 0, 100000);
        RO_WASTE = b.comment("Parts of waste water for each part of reverse osmosis water (it leaves through a pipe or the drain)")
                .defineInRange("roWastePerPart", 3.0, 0.0, 100.0);
        RO_MEMBRANE = b.comment("Buckets of reverse osmosis water a membrane makes before it is worn out").defineInRange("roMembraneBuckets", 128.0, 1.0, 100000.0);
        RO_PREFILTER = b.comment("Buckets of reverse osmosis water a prefilter cartridge lasts").defineInRange("roPrefilterBuckets", 32.0, 1.0, 100000.0);
        b.pop();
        b.comment("Reef dosing (M25, features.corals.reefDosing): alkalinity, magnesium and trace elements of salt water and the dosing pump").push("dosing");
        DOSING_CA_PER_ML = b.comment("Calcium (mg/L in one water block) one mL of calcium solution adds (a bigger tank needs more)")
                .defineInRange("calciumPerMl", 2.0, 0.0, 10000.0);
        DOSING_KH_PER_ML = b.comment("Alkalinity (dKH in one water block) one mL of alkalinity solution adds (2 mg/L calcium match 0.07 dKH)")
                .defineInRange("alkalinityPerMl", 0.07, 0.0, 1000.0);
        DOSING_MG_PER_ML = b.comment("Magnesium (mg/L in one water block) one mL of magnesium solution adds").defineInRange("magnesiumPerMl", 4.0, 0.0, 10000.0);
        DOSING_TRACE_PER_ML = b.comment("Trace elements (share of the full level in one water block) one mL of trace element solution adds")
                .defineInRange("tracePerMl", 0.15, 0.0, 100.0);
        DOSING_MG_DROP = b.comment("Magnesium (mg/L) a salt water tank loses per day besides what the stony corals use (it falls out with the",
                "calcium; 0 = only the corals use it)").defineInRange("magnesiumDropPerDay", 1.0, 0.0, 1000.0);
        DOSING_TRACE_USE = b.comment("Trace elements (share of the full level) a salt water tank uses up per day").defineInRange("traceUsePerDay", 0.04, 0.0, 1.0);
        DOSING_CANISTER_ML = b.comment("mL of solution in one canister of the dosing pump").defineInRange("canisterMl", 500, 1, 1000000);
        DOSING_MAX_ML = b.comment("Most mL per day one channel of the dosing pump can be set to").defineInRange("maxMlPerDay", 100, 1, 100000);
        b.pop();
        b.comment("Pipes and pumps (M24, features.pipes.enabled): they carry water with all its values (temperature, salt, quality, nitrate)").push("pipes");
        PIPE_GLASS_RATE = b.comment("mB per tick a glass pipe network carries").defineInRange("glassPipeRate", 50, 1, 1000000);
        PIPE_STEEL_RATE = b.comment("mB per tick a stainless steel pipe network carries (a network of both kinds carries what its weakest pipe carries)")
                .defineInRange("steelPipeRate", 250, 1, 1000000);
        PIPE_PUMP_RATE = b.comment("mB per tick a water pump moves at 100 %").defineInRange("pumpRate", 200, 1, 1000000);
        POWER_PUMP_FE = b.comment("FE per tick of a running water pump or filter pump head at 100 % (a water change costs this per 100 mB)")
                .defineInRange("pumpFePerTick", 8, 0, 100000);
        b.pop();
        b.comment("Crucible (M24, features.equipment.stainlessSteel): stainless steel from iron, coal and nether quartz").push("crucible");
        CRUCIBLE_TICKS = b.comment("Ticks one melt takes").defineInRange("meltTicks", 200, 1, 100000);
        CRUCIBLE_FE = b.comment("FE per tick the crucible uses instead of fuel while FE is available (power mods)").defineInRange("fePerTick", 20, 0, 100000);
        b.pop();
        b.comment("Multiblock external filter (M24, features.equipment.multiblockFilter): water blocks one filter chamber keeps clean with its medium").push("multiblockFilter");
        MEDIA_SPONGE_BLOCKS = b.comment("Water blocks a chamber with a filter sponge (mechanical) keeps clean").defineInRange("spongeBlocks", 12, 0, 10000);
        MEDIA_CERAMIC_BLOCKS = b.comment("Water blocks a chamber with ceramic rings (bacteria) keeps clean").defineInRange("ceramicBlocks", 24, 0, 10000);
        MEDIA_CARBON_BLOCKS = b.comment("Water blocks a chamber with activated carbon keeps clean (it is used up, not cleaned)").defineInRange("carbonBlocks", 16, 0, 10000);
        MEDIA_PEAT_BLOCKS = b.comment("Water blocks a chamber with filter peat keeps clean (peat softens the water later, M25)").defineInRange("peatBlocks", 6, 0, 10000);
        MEDIA_DIRT_PER_DAY = b.comment("How fast the media clog per day in a normally stocked tank (1 = clogged; sponges fastest, ceramic at half the rate)")
                .defineInRange("dirtPerDay", 0.04, 0.0, 100.0);
        MULTIBLOCK_FILTER_MAX_CHAMBERS = b.comment("Most filter chambers one multiblock filter may have").defineInRange("maxChambers", 16, 1, 64);
        b.pop();

        b.comment("Breeding live food: larva tub (mosquito larvae) and artemia hatchery (artemia nauplii)").push("foodBreeding");
        CULTURE_LARVA_DAYS = b.comment("In-game days a larva tub needs for one batch (faster at night, in swamps and in the rain)")
                .defineInRange("larvaTubDays", 2.0, 0.01, 100.0);
        CULTURE_LARVA_YIELD = b.comment("Mosquito larvae per batch (uses one piece of organic matter and 250 mB of water)").defineInRange("larvaTubYield", 3, 1, 16);
        CULTURE_ARTEMIA_DAYS = b.comment("In-game days an artemia hatchery needs for one batch (needs light)").defineInRange("hatcheryDays", 1.0, 0.01, 100.0);
        CULTURE_ARTEMIA_YIELD = b.comment("Bottles of artemia nauplii per batch (uses one jar of cysts, 250 mB of salt water and one glass bottle per bottle)")
                .defineInRange("hatcheryYield", 2, 1, 16);
        b.pop();

        b.comment("M26: live food cultures (tubifex dish, daphnia barrel, features.liveFood.cultures) and the live food pump (features.liveFood.pump)")
                .push("liveFood");
        LIVE_FOOD_TUBIFEX_DAYS = b.comment("In-game days a fed tubifex dish needs to grow from a tenth to nine tenths of its room")
                .defineInRange("tubifexDays", 4.0, 0.1, 100.0);
        LIVE_FOOD_TUBIFEX_ROOM = b.comment("Portions of tubifex a full dish holds").defineInRange("tubifexRoom", 8, 2, 64);
        LIVE_FOOD_DAPHNIA_DAYS = b.comment("In-game days a fed and lit daphnia barrel needs to grow from a tenth to nine tenths of its room")
                .defineInRange("daphniaDays", 3.0, 0.1, 100.0);
        LIVE_FOOD_DAPHNIA_ROOM = b.comment("Portions of daphnia a full barrel holds").defineInRange("daphniaRoom", 16, 2, 64);
        LIVE_FOOD_CROWDED_DAYS = b.comment("In-game days a daphnia barrel stays crowded (90 % of its room) before the culture collapses (harvest in time)")
                .defineInRange("crowdedDays", 1.0, 0.05, 100.0);
        LIVE_FOOD_TUBIFEX_CONDITIONING = b.comment("How many times as long as other live food tubifex condition a breeding fish")
                .defineInRange("tubifexConditioning", 2.0, 1.0, 10.0);
        LIVE_FOOD_POOR_STRESS = b.comment("Days of bad-water stress a fish gets from one meal of tubifex from a foul dish (0 = harmless)")
                .defineInRange("poorTubifexStress", 0.5, 0.0, 10.0);
        LIVE_FOOD_BOTTLE_DAPHNIA_CHANCE = b.comment("Chance that a bottle of swamp water brings up a few daphnia as well")
                .defineInRange("bottleDaphniaChance", 0.12, 0.0, 1.0);
        LIVE_FOOD_FRESH_DAPHNIA_CHANCE = b.comment("M84.2: chance that a bottle of plain water from a river, a pond or a lake brings up a few daphnia",
                "(features.liveFood.wildStarters)").defineInRange("freshBottleDaphniaChance", 0.02, 0.0, 1.0);
        LIVE_FOOD_NET_DAPHNIA_CHANCE = b.comment("M84.2: chance that a catch of the net at still fresh water brings daphnia into an empty bottle of the player",
                "(features.liveFood.wildStarters)").defineInRange("netDaphniaChance", 0.10, 0.0, 1.0);
        LIVE_FOOD_NET_TUBIFEX_CHANCE = b.comment("M84.2: chance that a catch of the net over mud or clay brings tubifex (features.liveFood.wildStarters)")
                .defineInRange("netTubifexChance", 0.08, 0.0, 1.0);
        LIVE_FOOD_PUMP_FE = b.comment("FE the live food pump needs per portion while pipes.pumpsRequireEnergy is on")
                .defineInRange("pumpFePerPortion", 200, 0, 100000);
        b.pop();

        b.comment("M26 part b: the food maker (features.foodMachine.enabled): a spring wound by hand, or FE while a power option is on")
                .push("foodMaking");
        FOOD_MAKER_TICKS = b.comment("Ticks the food maker needs for one batch").defineInRange("ticksPerBatch", 200, 1, 72000);
        FOOD_MAKER_SPRING_TICKS = b.comment("Ticks of work a fully wound spring gives (24000 = one in-game day)")
                .defineInRange("springTicks", 24000, 20, 1000000);
        FOOD_MAKER_WINDS = b.comment("Clicks with the crank that wind the spring fully (holding the crank clicks about five times a second)")
                .defineInRange("windsToFull", 25, 1, 1000);
        FOOD_MAKER_FE = b.comment("FE per tick the food maker takes while it works and a power option is on (it takes FE first, then its spring)")
                .defineInRange("makerFePerTick", 10, 0, 100000);
        b.pop();

        b.comment("M37: winding with the crank (features.power.winding). With power.costs OFF only the food maker and the fertilizer maker",
                "have a spring; with EASY or HARD also the multiblock filter, reverse osmosis unit, water change controller and water pump",
                "(devices without a tank). The cabinet under a tank and an attached external filter charge the tank's store instead",
                "(power.crankFePerClick). FE goes first. One charge is one in-game day of one device's work; the spring stands still in",
                "unloaded chunks").push("winding");
        WIND_TICKS_PER_CHARGE = b.comment("Ticks of one device's work in one charge (24000 = one in-game day)")
                .defineInRange("ticksPerCharge", 24000, 20, 1000000);
        WIND_CLICKS_PER_CHARGE = b.comment("Clicks with the crank for one charge (holding the crank clicks about five times a second: 25 = 5 seconds)")
                .defineInRange("clicksPerCharge", 25, 1, 1000);
        WIND_MULTIBLOCK_FILTER = b.comment("Charges the spring of a multiblock filter (its pump head) holds")
                .defineInRange("multiblockFilterCharges", 6.0, 0.05, 64.0);
        WIND_OSMOSIS = b.comment("Charges the spring of the pressure pump of a reverse osmosis unit holds")
                .defineInRange("osmosisCharges", 1.0, 0.05, 64.0);
        WIND_WATER_CHANGER = b.comment("Charges the spring of a water change controller holds (a charge is a day of a pump's work)")
                .defineInRange("waterChangerCharges", 1.0, 0.05, 64.0);
        WIND_WATER_PUMP = b.comment("Charges the spring of a water pump holds")
                .defineInRange("waterPumpCharges", 1.0, 0.05, 64.0);
        WIND_FERTILIZER_MAKER = b.comment("Charges the spring of the fertilizer maker holds (it needs its spring without the power options)")
                .defineInRange("fertilizerMakerCharges", 1.0, 0.05, 64.0);
        b.pop();

        b.comment("M41: Create's rotation charges the FE buffer of a tank (features.compat.create.drive, only with Create): a drive adapter on",
                "a tank wall or under the tank, or a shaft on the side of a cabinet under the tank set in its menu. The inputs of a tank give",
                "what its devices need and what fills the buffer, and they cost Create stress (SU) by that load").push("createDrive");
        DRIVE_FULL_SPEED = b.comment("RPM at which one input gives its full power (slower proportionally, faster no more)")
                .defineInRange("fullSpeedRpm", 64, 1, 256);
        DRIVE_FE = b.comment("FE per tick one input gives at full speed")
                .defineInRange("fePerTickPerInput", 256, 1, 1000000);
        DRIVE_MAX_FE = b.comment("FE per tick all inputs of one tank give together at most (several adapters add up to this)")
                .defineInRange("maxFePerTickPerTank", 1024, 1, 10000000);
        DRIVE_STRESS_PER_FE = b.comment("Stress units (SU) an input costs for every FE per tick it gives (2: 128 FE/t cost 256 SU)")
                .defineInRange("stressPerFe", 2.0, 0.0, 1000000.0);
        DRIVE_IDLE_STRESS = b.comment("Stress units per RPM an input costs while it turns without load (0.5: 32 SU at 64 RPM)")
                .defineInRange("idleStressPerRpm", 0.5, 0.0, 1000000.0);
        DRIVE_CABINET_SIDES = b.comment("Sides of a cabinet that may take the shaft (back, left, right, front, bottom; seen from the cabinet's door).",
                        "Empty: no cabinet takes a shaft (features.compat.create.cabinetDrive switches it off as a whole)")
                .defineListAllowEmpty("cabinetSides", java.util.List.of("back", "left", "right", "front", "bottom"), () -> "back",
                        o -> o instanceof String str && org.overengineer.bettacraft.equipment.DriveSide.byIdOrNull(str) != null
                                && org.overengineer.bettacraft.equipment.DriveSide.byIdOrNull(str) != org.overengineer.bettacraft.equipment.DriveSide.NONE);
        b.pop();

        b.comment("M50: tanks on Create contraptions (features.compat.create.travelCare): their data is simulated during the trip, the filters,",
                "heaters and coolers that travel along take the tank's FE (its buffer, FE batteries of the contraption next to the tank, drive",
                "adapters of the contraption at the tank that turn with the trip)").push("createTravel");
        TRAVEL_DYNAMO_SPEED = b.comment("Speed of the contraption (blocks per second) at which a drive adapter travelling at the tank gives the full",
                        "power of an input (createDrive.fePerTickPerInput; slower proportionally)")
                .defineInRange("dynamoFullSpeed", 8.0, 0.1, 1000.0);
        TRAVEL_BATTERY_FE = b.comment("FE per tick the tank takes at most from each FE battery of the contraption next to it (0: none)")
                .defineInRange("batteryFePerTick", 256, 0, 10000000);
        b.pop();

        b.comment("M37: liquid fertilizer (features.fertilizer.enabled): it speeds up the growth of the aquarium and floating plants of",
                "Bettacraft (never the plants of other mods); the plants use it up, water changes dilute it, too much feeds the algae").push("fertilizer");
        FERT_PORTION_BLOCKS = b.comment("Water blocks one portion (a fifth of a bottle, 50 mB) brings to the right level (100 %)")
                .defineInRange("portionWaterBlocks", 4.0, 0.1, 1000.0);
        FERT_DECAY = b.comment("Share of the fertilizer that is lost per in-game day by itself (also without plants)")
                .defineInRange("fertilizerDecayPerDay", 0.05, 0.0, 10.0);
        FERT_PLANT_USE = b.comment("Level the plants use per day for each block of growing plants per water block (dense tanks use it faster)")
                .defineInRange("plantUsePerDay", 0.5, 0.0, 100.0);
        FERT_BOOST = b.comment("Extra growth of the plants at the right level (0.5 = 1.5 times as fast; less fertilizer gives less)")
                .defineInRange("growthBoost", 0.5, 0.0, 10.0);
        FERT_OVERDOSE = b.comment("Level from which the tank is overdosed (1.5 = 150 %): more brings no more growth, but the algae grow faster")
                .defineInRange("overdoseAt", 1.5, 1.0, 10.0);
        FERT_ALGAE = b.comment("Algae growth at twice the overdose level (3 = three times as fast; in between it rises smoothly)")
                .defineInRange("overdoseAlgae", 3.0, 1.0, 50.0);
        FERT_PIPE_UP_TO = b.comment("Fertilizer that comes in through a pipe (from the fertilizer maker) fills the tank only up to this level")
                .defineInRange("pipeUpTo", 1.0, 0.1, 10.0);
        FERT_MAKER_TICKS = b.comment("Ticks the fertilizer maker needs for one batch (250 mB, a bottle)")
                .defineInRange("fertilizerTicksPerBatch", 200, 1, 72000);
        FERT_MAKER_FE = b.comment("FE per tick the fertilizer maker takes while it works and a power option is on (FE first, then its spring)")
                .defineInRange("fertilizerFePerTick", 10, 0, 100000);
        b.pop();

        b.comment("M26 part b: food variety (features.foodVariety.enabled): food groups, favourite and poor food of each diet (item tags",
                "#bettacraft:diet/<diet>/favourite and /poor)").push("diet");
        DIET_VARIETY_DAYS = b.comment("In-game days a fish remembers what it ate").defineInRange("varietyDays", 3.0, 0.1, 30.0);
        DIET_VARIETY_GROUPS = b.comment("Food groups (pellets, flakes, granules, wafers, frozen, live) a fish must have eaten in that time for a varied diet")
                .defineInRange("varietyGroups", 3, 1, 6);
        DIET_VARIETY_RECOVERY = b.comment("How many times as fast a fish with a varied diet recovers from stress and sickness")
                .defineInRange("varietyRecovery", 1.5, 1.0, 10.0);
        DIET_POOR_FED_DAYS = b.comment("A meal of a food that suits the species badly counts as eaten this many days ago (it is hungry again sooner)")
                .defineInRange("poorFoodFedDays", 0.5, 0.0, 10.0);
        DIET_SHRIMP_FOOD_FACTOR = b.comment("Shrimp food gives the shrimp, crayfish and snails this many times the food of a leftover pellet")
                .defineInRange("shrimpFoodFactor", 2.0, 0.1, 20.0);
        b.pop();

        b.comment("M27: the monitors (features.monitors.enabled): screens of monitor blocks that show every tank in range").push("monitor");
        MONITOR_RANGE = b.comment("Blocks from a monitor within which it finds the tanks (nearest point of the tank)")
                .defineInRange("range", 32, 4, 128);
        MONITOR_FE_PER_BLOCK = b.comment("FE per tick of each monitor block while a power option is on (power.* or pipes.pumpsRequireEnergy)")
                .defineInRange("fePerBlock", 1, 0, 10000);
        b.pop();

        b.comment("Shrimp, dwarf crayfish and snails: small animals that live in a tank as data (no entities)").push("invertebrates");
        CRITTERS_MAX_PER_TANK = b.comment("Most shrimp, crayfish and snails one tank holds (they stop breeding there)")
                .defineInRange("maxCrittersPerTank", 200, 1, 2000);
        CRITTERS_SHRIMP_BREEDING = b.comment("Breeding speed of the Neocaridina shrimp (1 = normal, 0 = they never breed)")
                .defineInRange("shrimpBreeding", 1.0, 0.0, 10.0);
        CRITTERS_CRAYFISH_BREEDING = b.comment("Breeding speed of the dwarf crayfish (1 = normal, 0 = they never breed)")
                .defineInRange("crayfishBreeding", 1.0, 0.0, 10.0);
        CRITTERS_SNAIL_BREEDING = b.comment("Breeding speed of the snails that breed in fresh water (apple, ramshorn, bladder, trumpet and",
                        "assassin snails; nerites never breed in fresh water)")
                .defineInRange("snailBreeding", 1.0, 0.0, 10.0);
        CRITTERS_BETTAS_HUNT = b.comment("Whether bettas hunt young shrimp and crayfish (now and then an adult shrimp); plants and Java moss hide them")
                .define("bettasHuntShrimp", true);
        // M29 part d
        BIG_CRAYFISH_PREY = b.comment("Small animals (shrimp, small snails, dwarf crayfish) one big crayfish (Florida, marbled) catches per day;",
                "plants, moss and shelters hide them (0 = never)").defineInRange("bigCrayfishPreyPerDay", 0.4, 0.0, 50.0);
        BIG_CRAYFISH_FISH = b.comment("Fish one big crayfish goes for per day: it eats fry and young fish and small bottom fish, and pinches bettas",
                "and other slow fish resting near the floor (plants hide them; 0 = never)").defineInRange("bigCrayfishFishPerDay", 0.15, 0.0, 50.0);
        BIG_CRAYFISH_PLANTS = b.comment("Plants one big crayfish damages per day: it eats a grown plant back by a stage or digs a young rooted plant",
                "out of the substrate (epiphytes and moss on wood and stone are safe; 0 = never)").defineInRange("bigCrayfishPlantsPerDay", 0.3, 0.0, 50.0);
        AXOLOTL_BREEDING = b.comment("Breeding speed of vanilla axolotls in a tank: a pair in cool water (15-20 °C) with plants lays eggs on the",
                "plants (1 = normal, 0 = they never breed there)").defineInRange("axolotlBreeding", 1.0, 0.0, 10.0);
        AXOLOTL_EGG_DAYS = b.comment("Days the axolotl eggs on the plants need to hatch into larvae (baby axolotls)")
                .defineInRange("axolotlEggDays", 1.5, 0.05, 30.0);
        AXOLOTL_HEAT_DAMAGE = b.comment("Damage (hit points per day) an axolotl takes per degree above 23 °C; from 21 °C it is stressed and does not",
                "breed (0 = warm water only stops the breeding)").defineInRange("axolotlHeatDamage", 1.0, 0.0, 100.0);
        CRITTERS_BIOFILM = b.comment("Food (portions per day) one water block grows on its own as biofilm for the small animals; plants and",
                        "algae add to it, leftovers of the fish food too")
                .defineInRange("biofilmPerWaterBlock", 0.03, 0.0, 10.0);
        CRITTERS_NET_CHANCE = b.comment("Chance that the aquarium net catches something alive in fitting water (river, swamp, mangrove,",
                        "beach, jungle, lush caves); the catch goes into an empty fish bag")
                .defineInRange("netCatchChance", 0.3, 0.0, 1.0);
        CRITTERS_NET_COOLDOWN = b.comment("Ticks the aquarium net needs before the next try in open water")
                .defineInRange("netCooldownTicks", 40, 0, 1200);
        CRITTERS_MUD_CHANCE = b.comment("Chance that a shovel on mud in a swamp turns up a Malaysian trumpet snail (into an empty fish bag)")
                .defineInRange("mudSnailChance", 0.08, 0.0, 1.0);
        b.pop();

        b.comment("Dwarf clawed frogs (entities): they breathe at the surface and are slow eaters").push("frogs");
        FROGS_FOOD_SHARE = b.comment("Chance that a frog gets its share of the food while bettas are in the tank (they snatch it away);",
                        "sneak + right-click with food feeds the frogs directly")
                .defineInRange("frogFoodShareWithBettas", 0.4, 0.0, 1.0);
        FROGS_AIR_MINUTES = b.comment("Real minutes a frog can stay under water before it has to breathe at the surface")
                .defineInRange("frogAirMinutes", 2.0, 0.25, 60.0);
        FROGS_STARVE_DAYS = b.comment("Days without food after which a frog starts to starve (loses health now and then)")
                .defineInRange("frogStarveDays", 4.0, 0.5, 100.0);
        FROGS_BREEDING_SPEED = b.comment("M47: how readily a frog pair goes into amplexus after a cool water change at 24-28 °C (1 = normal, 0 = never;",
                        "features.frogs.breeding)")
                .defineInRange("frogBreedingSpeed", 1.0, 0.0, 10.0);
        FROGS_SPAWN_HATCH_DAYS = b.comment("Days the frog spawn floats at the surface until the tadpoles hatch")
                .defineInRange("frogSpawnHatchDays", 2.0, 0.1, 30.0);
        FROGS_TADPOLE_DAYS = b.comment("Days a tadpole needs (with fine food: infusoria, artemia nauplii, fry food) to become a froglet")
                .defineInRange("tadpoleDays", 6.0, 0.5, 100.0);
        FROGS_FROGLET_DAYS = b.comment("Days a froglet needs to grow up (it breeds only then)")
                .defineInRange("frogletDays", 4.0, 0.1, 100.0);
        FROGS_MAX_TADPOLES = b.comment("Most tadpoles in one tank (eggs beyond that do not hatch)")
                .defineInRange("maxTadpoles", 40, 0, 500);
        b.pop();

        b.comment("Stocking: how many small animals count as one fish for the stocking limits (tank.hardCapPerWaterBlock ...)").push("stocking");
        STOCKING_SNAILS_PER_FISH = b.comment("Snails that count as one fish").defineInRange("snailsPerFish", 50, 1, 10000);
        STOCKING_SHRIMP_PER_FISH = b.comment("Shrimp that count as one fish").defineInRange("shrimpPerFish", 25, 1, 10000);
        STOCKING_CRAYFISH_PER_FISH = b.comment("Dwarf crayfish that count as one fish (they are twice the size of a shrimp)")
                .defineInRange("crayfishPerFish", 12, 1, 10000);
        STOCKING_FROGS_PER_FISH = b.comment("Dwarf clawed frogs that count as one fish").defineInRange("frogsPerFish", 1.0, 0.1, 100.0);
        STOCKING_EGG = b.comment("M18: how much of a fish one egg in the bubble nest counts").defineInRange("eggStocking", 0.0, 0.0, 1.0);
        STOCKING_LARVA = b.comment("How much of a fish one larva in the bubble nest counts").defineInRange("larvaStocking", 0.0, 0.0, 1.0);
        STOCKING_FRY = b.comment("How much of a fish one fry counts").defineInRange("fryStocking", 0.02, 0.0, 1.0);
        STOCKING_JUVENILE = b.comment("How much of a fish one juvenile counts (also young animals of other mods, and young",
                "shrimp, crayfish and snails in their share of a fish)").defineInRange("juvenileStocking", 0.1, 0.0, 1.0);
        STOCKING_SUBADULT = b.comment("How much of a fish one subadult counts").defineInRange("subadultStocking", 0.3, 0.0, 1.0);
        b.pop();

        b.comment("Green algae on the inside of the glass").push("algae");
        ALGAE_GROWTH_SPEED = b.comment("How fast algae grow on the glass with light and waste (1 face fully green in about 4 days at 0.25;",
                        "0 = no algae)")
                .defineInRange("algaeGrowthSpeed", 0.25, 0.0, 10.0);
        ALGAE_CLEANER_STRENGTH = b.comment("How much algae the snails and shrimp graze (1 = normal: a few nerites keep a tank clean, 0 = they",
                        "eat none)")
                .defineInRange("cleanerStrength", 1.0, 0.0, 10.0);
        b.pop();

        b.comment("M19: tankmate fish (tetras, rasboras, corydoras, plecos, otocinclus, loaches, livebearers, dwarf gourami)").push("tankmates");
        b.comment("Breeding").push("breeding");
        TANKMATES_BREEDING_SPEED = b.comment("How readily the tankmates spawn or get pregnant (1 = normal, 0 = never)")
                .defineInRange("tankmateBreedingSpeed", 1.0, 0.0, 20.0);
        TANKMATES_CLUTCH_SPEED = b.comment("How fast eggs and larvae develop (2 = twice as fast; corydoras eggs need 1.5 days at 1)")
                .defineInRange("clutchSpeed", 1.0, 0.05, 20.0);
        TANKMATES_GESTATION_DAYS = b.comment("Days a guppy, endler or platy female carries her young")
                .defineInRange("gestationDays", 3.0, 0.1, 60.0);
        TANKMATES_MAX_FRY = b.comment("Most fry that swim free from one clutch (the rest do not make it; tank.maxEntities still applies)")
                .defineInRange("maxFryPerClutch", 20, 1, 200);
        TANKMATES_BOX_CAPACITY = b.comment("Young livebearers that fit into a breeding box").defineInRange("breedingBoxCapacity", 20, 1, 200);
        TANKMATES_WATER_CHANGE_COOLS = b.comment("Fresh water has the ambient temperature: a water change cools a heated tank down a little")
                .define("waterChangeCools", true);
        TANKMATES_COOL_CHANGE_SHARE = b.comment("Share of the tank volume of fresh water (within a quarter of a day) that counts as a large water change",
                        "for the corydoras").defineInRange("coolChangeShare", 0.25, 0.01, 1.0);
        TANKMATES_COOL_CHANGE_DROP = b.comment("Degrees the water change must cool the tank by to set the corydoras off")
                .defineInRange("coolChangeDrop", 1.5, 0.0, 20.0);
        b.pop();
        b.comment("Eating and getting along").push("behaviour");
        TANKMATES_FRY_EATEN = b.comment("How fast the adults (bettas and tankmates) hunt the fry of the tankmates; plants, moss and floating",
                        "plants hide them (0 = never)").defineInRange("fryEatenPerDay", 0.5, 0.0, 20.0);
        TANKMATES_EGGS_EATEN = b.comment("How fast the adults eat eggs they can reach (scattered eggs, eggs on the glass); a spawning mop and",
                        "dense plants protect them (0 = never)").defineInRange("eggsEatenPerDay", 1.5, 0.0, 50.0);
        TANKMATES_SHOAL_STRESS = b.comment("Shoaling fish in a group smaller than their species' minimum are stressed (and get sick after a while)")
                .define("shoalStress", true);
        TANKMATES_BETTA_AGGRESSION = b.comment("How hard male bettas go for male guppies and dwarf gouramis (hit points per day; 0 = peaceful)")
                .defineInRange("bettaAggression", 1.0, 0.0, 20.0);
        TANKMATES_LOACH_SNAILS = b.comment("Snails one loach (clown loach, dwarf chain loach, reticulated loach) eats per day (not the big apple snails;",
                "nerites are hard to crack)")
                .defineInRange("clownLoachSnailsPerDay", 0.5, 0.0, 50.0);
        TANKMATES_PREDATION = b.comment("Small fish (neons, embers, mosquito rasboras ...) and shrimp one adult angelfish eats per day; plants hide them",
                "(0 = never)").defineInRange("angelfishPreyPerDay", 0.3, 0.0, 20.0);
        TANKMATES_BROOD_DEFENCE = b.comment("How hard cichlid parents drive other fish away from their eggs and young (hit points per day; 0 = they",
                "only chase)").defineInRange("broodDefence", 1.0, 0.0, 20.0);
        // M29 part b
        TANKMATES_PUFFER_SNAILS = b.comment("Snails one puffer eats per day; it prefers bladder and ramshorn snails (0 = never)")
                .defineInRange("pufferSnailsPerDay", 1.0, 0.0, 50.0);
        TANKMATES_PUFFER_TEETH_DAYS = b.comment("Days a puffer goes without snails or hard food (shell food) before its teeth overgrow: it is stressed and",
                "refuses soft food until it cracks a snail or hard food again (0 = off)").defineInRange("pufferTeethDays", 8.0, 0.0, 365.0);
        TANKMATES_FIN_NIPPING = b.comment("How hard fin nippers (puffers, tiger barbs) go for long-finned fish (bettas, angelfish, male guppies, gouramis;",
                "hit points per day; 0 = never)").defineInRange("finNipping", 0.6, 0.0, 20.0);
        TANKMATES_BOTTOM_SHARE = b.comment("Chance that a bottom fish (corydoras, pleco, otocinclus, loach) gets its share of food that sinks past",
                        "faster fish; algae wafers go to the bottom fish directly").defineInRange("bottomFoodShare", 0.6, 0.0, 1.0);
        TANKMATES_STOCKING = b.comment("Multiplies how much each tankmate counts for the stocking (a neon 0.35, a bristlenose 1.2, a clown loach",
                        "2.5 fish at 1)").defineInRange("tankmateStockingFactor", 1.0, 0.0, 10.0);
        TANKMATES_NET_SHARE = b.comment("Share of the catches of the aquarium net in jungle, swamp and river water that are tankmate fish",
                        "instead of small animals (0 = no fish)").defineInRange("netFishShare", 0.4, 0.0, 1.0);
        b.pop();
        b.pop();

        b.comment("M20: salt water tanks: salinity, protein skimmers, flow pumps, live rock, corals").push("saltwater");
        SALT_SHOCK_SPEED = b.comment("How fast the wrong salinity harms animals (1 = a freshwater fish dies within a few hours in sea water,",
                        "a few ppt too much only stress it; 0 = salinity does no harm)").defineInRange("salinityShock", 1.0, 0.0, 20.0);
        SALT_REFUSE_DEADLY = b.comment("Refuse to put an animal into water whose salinity would kill it (a message tells why)")
                .define("refuseDeadlyWater", true);
        SALT_OCEAN_BUCKETS = b.comment("An empty bucket filled in an ocean or at a beach gives a bucket of sea water (for reef tanks; it pours",
                        "like water)").define("oceanWaterIsSalty", true);
        SALT_FOREIGN = b.comment("Fish and water animals of vanilla and other mods: LENIENT = the salinity does not matter to them,",
                        "REALISTIC = vanilla sea animals (cod, tropical fish, pufferfish, squid) need salt water, axolotls and tadpoles",
                        "fresh water, salmon both; animals of other mods by their profile (M32), without one they stay lenient").defineEnum("foreignAnimals", ForeignSalinity.LENIENT);
        SALT_VANILLA_CORALS = b.comment("Vanilla corals and coral fans in a tank interior die in fresh water (off: they live in every tank, as",
                        "before)").define("vanillaCoralsNeedSalt", false);
        REEF_SKIMMER_BLOCKS = b.comment("Water blocks one protein skimmer keeps clean in salt water (it does nothing in fresh water)")
                .defineInRange("skimmerBlocks", 48, 0, 4096);
        REEF_LIVE_ROCK_BLOCKS = b.comment("Water blocks that live rock keeps clean in salt water, per tank block of live rock (16x16x16 interior",
                        "blocks at scale 16)").defineInRange("liveRockBlocks", 24.0, 0.0, 4096.0);
        REEF_PUMP_BLOCKS = b.comment("Water blocks one flow pump moves enough for the corals that need strong flow")
                .defineInRange("pumpFlowBlocks", 24, 1, 4096);
        REEF_CORAL_GROWTH = b.comment("How fast the corals grow (1 = normal, 0 = they do not grow)").defineInRange("coralGrowthSpeed", 1.0, 0.0, 20.0);
        REEF_CALCIUM_PER_STAGE = b.comment("Calcium (mg/L in one water block) a stony coral uses per growth stage; in bigger tanks it is shared",
                        "by more water").defineInRange("calciumPerStage", 40.0, 0.0, 10000.0);
        REEF_CALCIUM_DOSE = b.comment("Calcium (mg/L in one water block) one calcium additive adds").defineInRange("calciumPerDose", 200.0, 0.0, 10000.0);
        REEF_NET_SHARE = b.comment("Share of the catches of the aquarium net in warm and lukewarm oceans that are reef fish instead of small",
                        "animals (0 = no fish)").defineInRange("reefNetFishShare", 0.4, 0.0, 1.0);
        // M48 part b
        REEF_COPEPODS_PER_LIVE_ROCK = b.comment("Copepods (food portions) the live rock holds at most in salt water, per tank block of live rock (16x16x16",
                        "interior blocks at scale 16); they grow back by themselves, about a fifth of this per day at half the stock").defineInRange("copepodsPerLiveRock", 24.0, 0.0, 4096.0);
        REEF_MANDARIN_COPEPODS = b.comment("Copepod portions a grown mandarin eats per day (it takes no other food)").defineInRange("mandarinCopepodsPerDay", 1.0, 0.0, 100.0);
        REEF_CLOWN_LARVA_DAYS = b.comment("Days the clownfish larvae drift after hatching before they settle as young fish (with",
                        "features.saltwater.larvaRearing; they need rotifers, later also artemia nauplii)").defineInRange("clownLarvaDays", 3.0, 0.1, 30.0);
        REEF_CLOWN_LARVA_SURVIVAL = b.comment("Share of the clownfish larvae that survive the larva days without any food in the tank (with food",
                        "about 80 %)").defineInRange("clownLarvaSurvival", 0.05, 0.0, 1.0);
        b.pop();

        b.comment("M21.8: seahorses (lined and dwarf seahorse)").push("seahorses");
        SEAHORSE_MAX_FLOW = b.comment("Water movement above which seahorses are stressed (1 = the strong flow stony corals need; one external",
                        "filter in a tank of 16 water blocks gives 0.5; 0 = flow never stresses them)").defineInRange("maxFlow", 0.6, 0.0, 3.0);
        SEAHORSE_NEED_POSTS = b.comment("Seahorses are stressed without a hitching post (aquarium plants, corals or decoration that stick up in the",
                        "tank interior) to hold on to with their tail").define("needHitchingPosts", true);
        SEAHORSE_FEEDINGS = b.comment("Feedings a day a seahorse needs (they have no stomach; 1 = like the other fish)")
                .defineInRange("feedingsPerDay", 2.0, 1.0, 8.0);
        SEAHORSE_FAST_SHARE = b.comment("Chance that a slow seahorse gets its share of the food while fast fish are in the tank")
                .defineInRange("foodShareWithFastFish", 0.35, 0.0, 1.0);
        SEAHORSE_HARASSED = b.comment("Fast or pushy reef fish (tangs, damselfish, chromis, clownfish) stress seahorses").define("harassedByFastFish", true);
        SEAHORSE_POUCH_DAYS = b.comment("Days a male seahorse carries the eggs in his brood pouch before the fry are born")
                .defineInRange("pouchDays", 4.0, 0.05, 100.0);
        b.pop();

        b.comment("M22.3: wild animals in the world, their colours, mutations and the magnifier").push("wildlife");
        WILD_BEAUTIFUL_CHANCE = b.comment("Chance that a wild animal (spawned in the world or caught with the net) shows a bred colour openly (pure-bred);",
                        "most are wild-coloured, some carry a bred colour hidden (features.breeding.wildColors)")
                .defineInRange("beautifulWildChance", 0.03, 0.0, 1.0);
        WILD_MUTATION_CHANCE = b.comment("Chance per gene and birth that a shrimp, crayfish, snail or a tankmate without its own genetics mutates",
                        "(bettas: breeding.mutationChance, guppies and endlers 0.4 %; features.breeding.mutations)")
                .defineInRange("otherMutationChance", 0.003, 0.0, 1.0);
        GENES_ALWAYS_VISIBLE = b.comment("Hidden genes of every animal are always visible, without analysing them with the magnifier")
                .define("genesAlwaysVisible", false);
        WILD_FISH_NEARBY = b.comment("Wild tankmate fish and frogs only spawn while fewer than this many of them live within 32 blocks",
                        "(keeps them rare, in small shoals; features.tankmates.wildSpawns)")
                .defineInRange("wildFishNearby", 6, 0, 256);
        WILD_CRITTERS_NEARBY = b.comment("Wild shrimp, crayfish, snails and hermit crabs only spawn while fewer than this many of them live within",
                        "32 blocks (features.invertebrates.wildSpawns)")
                .defineInRange("wildCrittersNearby", 8, 0, 256);
        WILD_PASS_INTERVAL = b.comment("Ticks between two tries of the own spawn pass per player (20 ticks = 1 second; features.wildSpawnPass.enabled)")
                .defineInRange("spawnPassInterval", 200, 20, 72000);
        WILD_PASS_PER_PLAYER = b.comment("The own spawn pass only spawns fish, frogs and turtles while fewer than this many of them (wild, of the mod)",
                        "live within 48 blocks of the player (features.wildSpawnPass.enabled; 0 = it spawns none; the small animals have their own limit)")
                .defineInRange("spawnPassPerPlayer", 10, 0, 256);
        WILD_PASS_CRITTERS_PER_PLAYER = b.comment("The own spawn pass only spawns shrimp, snails, crayfish and hermit crabs while fewer than this many wild ones",
                        "live within 48 blocks of the player (one own try per pass, preferring shallow water; 0 = it spawns none)")
                .defineInRange("spawnPassCrittersPerPlayer", 12, 0, 256);
        b.pop();

        b.comment("M30: big tanks (features.bigTanks.enabled): larger tanks and a smaller interior scale for them").push("bigTankRules");
        BIG_MAX_SIZE_X = b.comment("Maximum tank size along X with features.bigTanks.enabled (the larger of this and tank.maxSizeX applies)")
                .defineInRange("bigMaxSizeX", 32, 1, 64);
        BIG_MAX_SIZE_Y = b.comment("Maximum tank size along Y with features.bigTanks.enabled (the larger of this and tank.maxSizeY applies)")
                .defineInRange("bigMaxSizeY", 16, 1, 64);
        BIG_MAX_SIZE_Z = b.comment("Maximum tank size along Z with features.bigTanks.enabled (the larger of this and tank.maxSizeZ applies)")
                .defineInRange("bigMaxSizeZ", 32, 1, 64);
        INTERIOR_SCALE8_ABOVE = b.comment("A tank whose longest side is longer than this many blocks gets interior scale 8 instead of 16 (its interior",
                        "stays at most 256 blocks long); an existing interior is shrunk when the tank grows past it, see the handbook")
                .defineInRange("interiorScale8Above", 16, 1, 64);
        INTERIOR_SCALE4_ABOVE = b.comment("A tank whose longest side is longer than this many blocks gets interior scale 4")
                .defineInRange("interiorScale4Above", 32, 1, 64);
        b.pop();

        b.comment("M30: big animals in tanks (features.bigTanks.bigAnimals): the giant catfish, sharks, rays and dolphins. An animal of known length",
                "(the big species, the vanilla dolphin, #bettacraft:big_tank_animals) goes into a tank whose longer side is at least",
                "longSidePerMetre times its length in metres, the shorter side shortSidePerMetre and the height heightPerMetre times it,",
                "with waterPerCubicMetre water blocks per animal and cubic metre of its length").push("bigAnimalRules");
        BIG_LONG_SIDE = b.comment("Blocks of the longer horizontal side of a tank per metre of the animal's length (a 1 m shark: 12)")
                .defineInRange("longSidePerMetre", 12.0, 0.0, 100.0);
        BIG_SHORT_SIDE = b.comment("Blocks of the shorter horizontal side of a tank per metre of the animal's length (a 1 m shark: 6)")
                .defineInRange("shortSidePerMetre", 6.0, 0.0, 100.0);
        BIG_HEIGHT = b.comment("Blocks of the tank height per metre of the animal's length (a 1 m shark: 3)")
                .defineInRange("heightPerMetre", 3.0, 0.0, 100.0);
        BIG_WATER = b.comment("Water blocks of the full tank per big animal and cubic metre of its length (a 1 m shark 100, a 2.6 m dolphin 1758)")
                .defineInRange("waterPerCubicMetre", 100.0, 0.0, 100000.0);
        BIG_DOLPHIN_HUNGRY_DAYS = b.comment("Days a dolphin in a tank goes without raw fish (fed by hand) before it starts to lose health")
                .defineInRange("dolphinHungryDays", 2.0, 0.1, 100.0);
        BIG_WILD_NEARBY = b.comment("Wild big animals only spawn while fewer than this many of them live within 64 blocks (0 = none spawn)")
                .defineInRange("bigWildNearby", 1, 0, 64);
        BIG_SPAWN_CHANCE = b.comment("Chance that a spawn of a wild big animal that passed all other rules really happens (keeps them rare)")
                .defineInRange("bigSpawnChance", 0.25, 0.0, 1.0);
        BIG_TUB_SLOWNESS = b.comment("How much slower a player walks while carrying a transport tub with an animal (0.35 = 35 % slower)")
                .defineInRange("tubSlowness", 0.35, 0.0, 0.95);
        BIG_NET_CHANCE = b.comment("Chance per swing of the large net in open water to catch a big animal of that water (an empty transport tub",
                        "must be in the inventory)")
                .defineInRange("largeNetChance", 0.04, 0.0, 1.0);
        BIG_LEADER_CHANCE = b.comment("Chance per catch with a fishing rod and a steel leader in the other hand to hook a big animal of that",
                        "water instead (an empty transport tub must be in the inventory)")
                .defineInRange("steelLeaderChance", 0.05, 0.0, 1.0);
        b.pop();

        b.comment("M31: terrarium and paludarium (features.terrariums.enabled, features.terrariums.devices): the mode of a tank comes from its water and the land",
                "built in its interior above the water line; terraria and paludaria get air temperature, humidity and UV").push("terrarium");
        TERRA_PALUDARIUM_LAND = b.comment("A tank with water is a paludarium from this share of land on (interior columns whose top is above the water)")
                .defineInRange("paludariumLandShare", 0.15, 0.01, 1.0);
        TERRA_TERRARIUM_LAND = b.comment("A tank with water is a terrarium (the water is only a dish) from this share of land on; without water it is",
                        "always a terrarium")
                .defineInRange("terrariumLandShare", 0.9, 0.01, 1.0);
        TERRA_MAT_LIFT = b.comment("Kelvin the ground rises over heat mats covering half the floor or more (the air gets 40 % of it); they run while",
                        "the air is below the tank's target temperature")
                .defineInRange("heatMatLift", 8.0, 0.0, 40.0);
        TERRA_LAMP_AIR = b.comment("Kelvin the air rises under basking lamps over a quarter of the top or more")
                .defineInRange("baskingLampAir", 4.0, 0.0, 40.0);
        TERRA_BASK_LIFT = b.comment("Kelvin the basking spot under a lit basking lamp is warmer than the air")
                .defineInRange("baskingSpotLift", 12.0, 0.0, 60.0);
        TERRA_LAMP_UV = b.comment("UV index at the basking spot of a lit basking lamp").defineInRange("baskingLampUv", 5.0, 0.0, 20.0);
        TERRA_SKY_UV = b.comment("UV index of sunlight through an open top (glass and lids block it)").defineInRange("sunUv", 3.0, 0.0, 20.0);
        TERRA_MIST_HUMIDITY = b.comment("Percent humidity a spraying mister adds in a closed tank (an open top lets most of it out)")
                .defineInRange("misterHumidity", 40.0, 0.0, 100.0);
        TERRA_WATER_HUMIDITY = b.comment("Percent humidity a closed tank full of water surface adds (more when the water is warm)")
                .defineInRange("waterHumidity", 35.0, 0.0, 100.0);
        TERRA_PLANT_HUMIDITY = b.comment("Percent humidity land fully covered with plants adds in a closed tank")
                .defineInRange("plantHumidity", 15.0, 0.0, 100.0);
        TERRA_TAU_AIR = b.comment("In-game days in which the air temperature gets 63 % of the way to its equilibrium")
                .defineInRange("airTauDays", 0.05, 0.0, 10.0);
        TERRA_TAU_HUMIDITY = b.comment("In-game days in which the humidity gets 63 % of the way to its equilibrium")
                .defineInRange("humidityTauDays", 0.03, 0.0, 10.0);
        TERRA_MISTER_MB = b.comment("mB of water a mister uses per second while it sprays (its tank holds 4000 mB)")
                .defineInRange("misterMbPerSecond", 2.0, 0.0, 1000.0);
        TERRA_HARM_DAYS = b.comment("In-game days a terrarium animal bears a harmful problem (wrong tank, too cold or hot) before it loses health")
                .defineInRange("harmAfterDays", 1.0, 0.0, 100.0);
        TERRA_BRUMATION = b.comment("M31 part b: Hermann's tortoises brumate (rest without food or harm) while the air of their tank is below",
                        "brumationBelow (off: the cold harms them like the other turtles)").define("brumation", true);
        TERRA_BRUMATION_BELOW = b.comment("Air temperature (°C) below which a tortoise brumates (it wakes up 2 K above; frost below 2 °C still harms)")
                .defineInRange("brumationBelow", 12.0, 3.0, 25.0);
        TERRA_INCUBATION_SPEED = b.comment("Speed of the incubation of turtle eggs (2 = twice as fast; at the pivotal temperature a clutch takes 3-4 in-game days)")
                .defineInRange("incubationSpeed", 1.0, 0.05, 50.0);
        TERRA_CLUTCH_DAYS = b.comment("In-game days a female turtle waits after laying before she lays again")
                .defineInRange("clutchIntervalDays", 4.0, 0.1, 100.0);
        TERRA_MOB_CATCH_HEALTH = b.comment("M31 part d: share of its health a mob may have at most to go into the mob jar (0.25 = weakened to a quarter)")
                .defineInRange("mobCatchHealth", 0.25, 0.01, 1.0);
        TERRA_MOB_UNDEAD_BURN = b.comment("Undead mobs in glass (zombies, skeletons ...) burn in daylight in a tank without a lid (off: the glass protects them)")
                .define("mobUndeadBurn", false);
        TERRA_MOB_BREEDING = b.comment("Mobs in glass breed: two fed drowned, zombies or husks (rotten flesh) a baby, spiders (crickets) spiderlings,",
                        "small slimes and magma cubes (slime ball, magma cream) a new small one; bred mobs drop nothing either").define("mobBreeding", true);
        TERRA_BOX_ALLOW = b.comment("M35: land animals of other mods without a terrarium profile that the terrarium box catches all the same (\"modid:name\",",
                        "\"modid:*\"); they live in terraria and paludaria without our care, moved by our walker, small ones only (inhabitants.maxHitbox)")
                .defineListAllowEmpty("boxAllow", java.util.List.of(), () -> "modid:name", org.overengineer.bettacraft.tank.InhabitantRules::validPattern);
        POWER_HEAT_MAT_FE = b.comment("FE per tick a heat mat needs while it heats (with power.costs EASY or HARD)")
                .defineInRange("heatMatFePerTick", 4.0, 0.0, 100000.0);
        POWER_MISTER_FE = b.comment("FE per tick a mister needs while it sprays (with power.costs EASY or HARD)")
                .defineInRange("misterFePerTick", 6.0, 0.0, 100000.0);
        b.pop();

        b.comment("Animals of other mods in our tanks (M32, features.foreignAnimals.care / foreignBreeding; profiles in",
                "data/<ns>/bettacraft/foreign_animals)").push("foreign");
        FOREIGN_BREEDING_SPEED = b.comment("Breeding speed of the animals of other mods with a profile (1 = by the profile, 0 = they never breed in a tank)")
                .defineInRange("foreignBreedingSpeed", 1.0, 0.0, 10.0);
        FOREIGN_HEALTH_SPEED = b.comment("Speed of their health timers against the bettas' (hunger, sickness, death; 0.5 = they last twice as long)")
                .defineInRange("foreignHealthSpeed", 1.0, 0.1, 10.0);
        b.pop();

        b.comment("M36: how big the animals are drawn, with their hitbox (only the look and the hitbox: no data changes, the stocking stays the same;",
                "a change works at once, also for the players on the server)").push("sizes");
        SIZE_BETTA = b.comment("Size of the bettas (all species, every life stage in proportion): NORMAL = smaller, about halfway between",
                        "DragN's Just Bettas and the size before Bettacraft 1.28 (0.77 of it); LARGE = the size before 1.28")
                .defineEnum("betta", AnimalSize.NORMAL);
        b.pop();
        b.comment("M49 part a: the sump in the cabinet (features.sump.enabled), its refugium and the calcium reactor").push("sump");
        SUMP_WATER_BLOCKS = b.comment("Water blocks a sump in a cabinet adds to the tank above (the waste, the nitrate and the dosed values spread",
                        "over it, and it counts for the stocking)").defineInRange("sumpWaterBlocks", 0.5, 0.0, 8.0);
        REFUGIUM_NITRATE = b.comment("Nitrate (mg/L in one water block) one Chaetomorpha in a lit refugium takes up per day").defineInRange("refugiumNitratePerAlgae", 0.6, 0.0, 100.0);
        CHAETO_DOUBLING_DAYS = b.comment("Days in which the Chaetomorpha of a lit refugium doubles while it is young (it slows down towards a",
                        "full chamber of 16)").defineInRange("chaetoDoublingDays", 4.0, 0.1, 100.0);
        CALCIUM_REACTOR_CA = b.comment("Calcium (mg/L in one water block) a running calcium reactor adds per day; the alkalinity follows in the ratio",
                        "the stony corals use up").defineInRange("calciumReactorCalciumPerDay", 40.0, 0.0, 10000.0);
        CALCIUM_REACTOR_RUBBLE = b.comment("Coral rubble a running calcium reactor dissolves per day").defineInRange("calciumReactorRubblePerDay", 2.0, 0.0, 64.0);
        b.pop();
        b.comment("M49 part b: the brackish water animals and the mangroves (features.brackish.enabled)").push("brackish");
        ARCHER_INSECTS = b.comment("Insects per day that come to the plants above an open tank with an archerfish (the plants of a paludarium,",
                        "a mangrove over the water, leaves or flowers on top of the tank) by day").defineInRange("archerfishInsectsPerDay", 6.0, 0.0, 200.0);
        ARCHER_SPLASH = b.comment("Chance per second that an archerfish splashes a player whose head is over its open tank (harmless)")
                .defineInRange("archerfishSplashChance", 0.02, 0.0, 1.0);
        AMANO_LARVA_DAYS = b.comment("Days the Amano larvae drift in brackish water before they settle as young shrimp").defineInRange("amanoLarvaDays", 3.0, 0.1, 30.0);
        AMANO_FRESH_LARVA_DAYS = b.comment("Days the Amano larvae live in fresh water (time to net them into a brackish tank)").defineInRange("amanoFreshLarvaDays", 1.0, 0.0, 30.0);
        AMANO_LARVA_SURVIVAL = b.comment("Share of the Amano larvae that come through in brackish water without phytoplankton in the tank (with",
                        "phytoplankton about twice as many, at most 80 %)").defineInRange("amanoLarvaSurvival", 0.35, 0.0, 1.0);
        MANGROVE_STAGE_DAYS = b.comment("Days between two growth stages of a mangrove in a tank interior (in light; brackish water a third faster)")
                .defineInRange("mangroveStageDays", 1.5, 0.05, 100.0);
        b.pop();
        b.comment("M51: the hired aquarist (features.aquaristNpc.enabled): a man or woman who comes to each player with tanks and a first",
                "breeding, and works for that player when hired (feeding, water changes, algae, plants, moving young, warnings)").push("hiredAquarist");
        AQUARIST_MIN_TANKS = b.comment("Own tanks a player needs (besides a first breeding) before an aquarist comes by").defineInRange("minOwnTanks", 3, 1, 1000);
        AQUARIST_ARRIVAL_RADIUS = b.comment("M79.9: an aquarist comes only to a player with one of his own tanks within this many blocks (same dimension,",
                "at most 16 blocks above or below him: not in a cave under the base)").defineInRange("arrivalRadius", 32, 4, 256);
        AQUARIST_RETURN_MIN = b.comment("Fewest in-game days after a refusal (or after an aquarist left) until the next one comes; another breeding",
                "is needed too").defineInRange("returnDaysMin", 5, 0, 1000);
        AQUARIST_RETURN_MAX = b.comment("Most in-game days after a refusal until the next aquarist comes (a random day between the two)")
                .defineInRange("returnDaysMax", 10, 0, 1000);
        AQUARIST_OFFER_DAYS = b.comment("In-game days an aquarist waits for an answer before he leaves again (counts as a refusal)")
                .defineInRange("offerDays", 1.0, 0.05, 100.0);
        AQUARIST_MAX_TANKS = b.comment("Tanks one aquarist looks after at most (the nearest to his workplace first)").defineInRange("maxTanksCared", 16, 1, 256);
        AQUARIST_WORK_RADIUS = b.comment("Blocks around his workplace (the breeding basin) in which an aquarist looks after tanks").defineInRange("workRadius", 32, 4, 128);
        AQUARIST_FOOD_RANGE = b.comment("M84.2: blocks around his workplace, also up and down, in which an aquarist uses food benches, larva tubs,",
                "food makers, daphnia barrels, tubifex dishes, composters, furnaces and water").defineInRange("foodRange", 16, 8, 32);
        AQUARIST_HOME_RADIUS = b.comment("Blocks around him in which an aquarist looks for a free bed and a free breeding basin").defineInRange("homeRadius", 32, 4, 128);
        AQUARIST_WAGE = b.comment("Whether an aquarist wants a wage each in-game day (emeralds or food from a chest next to his workplace); without it",
                "he works for nothing and never leaves for lack of pay").define("wage", true);
        AQUARIST_WAGE_EMERALDS = b.comment("Emeralds an aquarist takes as his wage each in-game day (0: he takes only food)").defineInRange("wageEmeralds", 1, 0, 64);
        AQUARIST_WAGE_FOOD = b.comment("Food items (bread, cooked fish ...) an aquarist takes instead each in-game day when there are no emeralds",
                "(0: emeralds only)").defineInRange("wageFood", 3, 0, 64);
        AQUARIST_LEAVE_DAYS = b.comment("In-game days without wage (or without a bed and a workplace) after which an aquarist leaves")
                .defineInRange("unpaidDaysUntilLeave", 3, 1, 100);
        AQUARIST_UNPAID_SPEED = b.comment("How fast an aquarist works while his wage is missing (1 = as fast as when paid)").defineInRange("unpaidWorkSpeed", 0.5, 0.05, 1.0);
        AQUARIST_CHAT_REPORTS = b.comment("M85: what the hired aquarist says in the chat about missing food, water, bags, full chests ...: DAILY = one",
                "short report a day at work start for all of his tanks (the first 3 points, the same problem of several tanks once), CHANGES = that",
                "report only when its problems changed since the last one, OFF = none (the menu, the food bench and the monitor still show them).",
                "A way he does not find is said at once, at most once a day; the warnings of a tank stay single and immediate")
                .defineEnum("chatReports", ChatReports.DAILY);
        AQUARIST_FTB_TEAMS = b.comment("With FTB Teams: the tanks of the members of the employer's team count as his own (off: only the employer's",
                "tanks and the tanks released for every aquarist)").define("ftbTeams", true);
        AQUARIST_MAX_COUNT = b.comment("M69: aquarists one player can have at most (features.aquaristNpc.team): the first comes by himself, every",
                "further one is a friend the first recommends in his menu (1: only one, as before M69)").defineInRange("maxAquarists", 3, 1, 10);
        AQUARIST_FRIEND_DAYS = b.comment("In-game days the aquarist who recommends a friend must have worked without a break (his wage paid every",
                "morning), and the days since the last hiring, before he offers the next friend").defineInRange("friendAfterDays", 7, 1, 1000);
        AQUARIST_TANKS_PER = b.comment("Own tanks per aquarist for a friend (enough work): the second from 2 x this, the third from 3 x this")
                .defineInRange("tanksPerAquarist", 3, 1, 1000);
        AQUARIST_CALM_DAYS = b.comment("In-game days without trouble (no unpaid day, no tank in an aquarist's care with bad water) before a friend",
                "is recommended (0: no such condition)").defineInRange("friendCalmDays", 3, 0, 100);
        AQUARIST_GRACE_DAYS = b.comment("In-game days a hired friend waits next to the one who recommended him for a free bed and breeding basin",
                "before days without a home count (he does not work while he waits)").defineInRange("friendHomeGraceDays", 5, 0, 1000);
        b.pop();
        b.comment("Handbook (needs the GuideME mod; without it there is no book)").push("guide");
        GUIDE_GIVE_BOOK = b.comment("When each player gets the handbook, once: ON_JOIN = on the first join, ON_FIRST_CATCH_OR_CRAFT = with the",
                        "first caught betta or the first crafted Bettacraft item, NEVER = not at all (craft it from a book and betta pellets)")
                .defineEnum("giveBook", GiveBook.ON_FIRST_CATCH_OR_CRAFT);
        b.pop();
        b.comment("Ponds (M71, features.ponds.enabled): a pond pump at the edge of a water body you dug makes it a pond with the care of a tank").push("ponds");
        POND_MAX_WATER_BLOCKS = b.comment("Most water blocks of a pond (more: the pump says the water is too big and its care rests)")
                .defineInRange("maxWaterBlocks", 1024, 16, 8192);
        POND_RESCAN_TICKS = b.comment("Ticks between two scans of a pond's water by its pump (a change of its water is noticed within a second anyway)")
                .defineInRange("rescanTicks", 100, 20, 2400);
        POND_TEMPERATURE_TAU_DAYS = b.comment("Time constant (in-game days) of the approach of a pond to the temperature of its air and heaters (much",
                "water changes its temperature slowly; tanks: temperature.tauDays)").defineInRange("temperatureTauDays", 1.0, 0.0, 100.0);
        POND_MILD_TEMPERATURE = b.comment("Water temperature (C) of every pond while features.ponds.nature is off (no weather, no seasons)")
                .defineInRange("mildTemperature", 18.0, -10.0, 40.0);
        POND_RAIN_PER_DAY = b.comment("Percent of the level a day of rain adds to a pond whose every water block is open surface (deeper ponds: less)")
                .defineInRange("rainPerDay", 30.0, 0.0, 1000.0);
        POND_EVAPORATION_PER_DAY = b.comment("Percent of the level a sunny day at 25 C takes from a pond whose every water block is open surface (deeper",
                "ponds: less; warm water more, cold water less)").defineInRange("evaporationPerDay", 4.0, 0.0, 1000.0);
        POND_LOW_LEVEL_BELOW = b.comment("Below this level (percent) the water of a pond counts as bad for its animals")
                .defineInRange("lowLevelBelow", 40, 0, 100);
        POND_PUMP_FILTER_BLOCKS = b.comment("Water blocks the pond pump itself keeps clean (multiblock filters on its lines add their capacity)")
                .defineInRange("pumpFilterBlocks", 16, 0, 100000);
        POND_MULTIBLOCK_FILTER_FACTOR = b.comment("A multiblock filter on the lines of a pond pump keeps this many times its media's water blocks of the pond",
                "clean (a pond is stocked thinner than a tank and its surface and plants help; 3: one full filter of 16 ceramic chambers",
                "covers a pond of the most water blocks, 1152 of 1024)").defineInRange("multiblockFilterFactor", 3.0, 0.0, 100.0);
        POND_WATER_FEATURE_OXYGEN = b.comment("Oxygen exchange a running water feature adds to its pond at full flow (a spout; a fountain 1.5 times,",
                "each further stone of a waterfall cascade half of it; for comparison the pond pump itself adds 6, an air stone 30)")
                .defineInRange("waterFeatureOxygen", 5.0, 0.0, 1000.0);
        POND_WATER_FEATURE_FLOW = b.comment("mB per tick a water feature needs for its full effect (a pump line shares its pipe's rate among its features)")
                .defineInRange("waterFeatureFlow", 40, 1, 100000);
        POND_WATER_FEATURE_FE = b.comment("FE per tick the pond pump needs for each water feature it feeds (only with power.costs on; scaled like the",
                "other devices). Features fed by a multiblock filter run on the filter's own pump")
                .defineInRange("waterFeatureFe", 4, 0, 100000);
        POND_BLOCK_NATURAL_SPAWNS = b.comment("No mob spawns by itself (natural spawning and world generation) in the water of a working pond or on its",
                "surface, so no wild fish, squid, drowned or other mod's predator joins the pond. Spawn eggs, buckets, tubs, bags, breeding,",
                "spawners and commands still work").define("blockNaturalSpawns", true);
        POND_NATURAL_CLEANING = b.comment("Water blocks each open surface block of a pond keeps clean by itself (its natural self-cleaning)")
                .defineInRange("naturalCleaning", 0.25, 0.0, 100.0);
        POND_PLANT_CLEANING = b.comment("Water blocks each plant in or at a pond keeps clean").defineInRange("plantCleaning", 2.0, 0.0, 1000.0);
        POND_BLOCKS_PER_FISH = b.comment("Water blocks a pond needs per adult fish (fewer: overcrowded; young fish count by their stage)")
                .defineInRange("blocksPerFish", 4.0, 0.25, 1000.0);
        POND_MAX_ANIMALS = b.comment("Most animals in one pond (no young are born above it)").defineInRange("maxAnimals", 96, 1, 1024);
        b.pop();
        b.comment("Server performance (M70): optimisations that change nothing in the game; switch one off only to rule it out").push("performance");
        PERFORMANCE_INTERIOR_SNAPSHOTS = b.comment("Keep a snapshot of every tank interior's miniature on disk (saved with the world) and answer the",
                        "players' miniature requests from it instead of loading the interior chunks (off: every miniature is encoded from",
                        "the interior chunks again after each start, as before)")
                .define("interiorSnapshots", true);
        PERFORMANCE_THROTTLE_FAR_FISH_AI = b.comment("Fish in tanks with no player within 64 blocks choose their next move and look for their way around the",
                        "decoration only every 4 ticks (they keep swimming every tick)")
                .define("throttleFarFishAi", true);
        b.pop();

        SIMULATE_UNLOADED_TIME = b.comment("If true, time passes for tanks in unloaded chunks (catch-up on load). Default: time stands still.")
                .define("simulateUnloadedTime", false);

        SPEC = b.build();
    }

    /** M22.4: a list of "plant_id=weight" entries (an aquarium plant and its weight), default from a table of {@code WildTables}. */
    private static ModConfigSpec.ConfigValue<java.util.List<? extends String>> plantList(ModConfigSpec.Builder b, String key, String what,
                                                                                        org.overengineer.bettacraft.sources.WeightedTable<org.overengineer.bettacraft.plants.PlantSpecies> def) {
        return b.comment(what + ": entries \"plant_id=weight\" (the item ids of the aquarium plants without \"bettacraft:\");",
                        "an empty list brings up none")
                .defineListAllowEmpty(key, org.overengineer.bettacraft.sources.PlantTables.toList(def), () -> "amazon_sword=10",
                        org.overengineer.bettacraft.sources.PlantTables::validEntry);
    }

    /** Safe accessor: config values are unavailable before the server config is loaded (e.g. in GameTests early). */
    public static int defaultScale() {
        try {
            int s = INTERIOR_DEFAULT_SCALE.get();
            return (s == 4 || s == 8 || s == 16) ? s : 16;
        } catch (IllegalStateException e) {
            return 16;
        }
    }

    /** Largest tank size along an axis; M30: with features.bigTanks.enabled the larger of tank.maxSize* and bigTankRules.bigMaxSize*. */
    public static int maxSize(int axis) {
        int base;
        try {
            base = switch (axis) {
                case 0 -> TANK_MAX_SIZE_X.get();
                case 1 -> TANK_MAX_SIZE_Y.get();
                default -> TANK_MAX_SIZE_Z.get();
            };
        } catch (IllegalStateException e) {
            base = 16;
        }
        if (!Features.enabled(Feature.BIG_TANKS)) return base;
        int big = getOr(switch (axis) {
            case 0 -> BIG_MAX_SIZE_X;
            case 1 -> BIG_MAX_SIZE_Y;
            default -> BIG_MAX_SIZE_Z;
        }, axis == 1 ? 16 : 32);
        return Math.max(base, big);
    }

    /** The value (M33 part c: the active preset's where it sets one, {@link Presets#effective}); the fallback before the config loads. */
    public static <T> T getOr(ModConfigSpec.ConfigValue<T> value, T fallback) {
        try {
            return Presets.effective(value, value.get());
        } catch (IllegalStateException e) {
            return fallback;
        }
    }

    private ServerConfig() {}
}
