package org.overengineer.bettacraft.config;

import net.neoforged.neoforge.common.ModConfigSpec;

/** Rendering and sound preferences (client only). */
public final class ClientConfig {
    public static final ModConfigSpec SPEC;

    public static final ModConfigSpec.IntValue ANIMATION_DISTANCE;
    /** M80.1: critters further away than this keep their legs at rest, beyond twice as far only their body is drawn (0 = always full detail). */
    public static final ModConfigSpec.IntValue CRITTER_DETAIL_DISTANCE;
    /** M80.8: critters further away than this are not drawn at all (0 = no limit). */
    public static final ModConfigSpec.IntValue CRITTER_RENDER_DISTANCE;
    /** M80.8: how the critters are drawn in the shadow pass of a shader pack (Iris). */
    public static final ModConfigSpec.EnumValue<CritterShadows> CRITTER_SHADOWS;

    /**
     * M80.8: the critters (shrimp, snails, crayfish) in the shadow pass of a shader pack: NONE not at all (they cast no shadow; the
     * shadow of a two-pixel shrimp is next to never seen), SIMPLE only their body and shell (the far form of
     * {@code render.critterDetailDistance}), FULL like in the picture (before M80.8).
     */
    public enum CritterShadows { NONE, SIMPLE, FULL }
    /** M80.9: the critters of a tank beyond the detail distance as one mesh on the graphics card (or drawn one by one as before). */
    public static final ModConfigSpec.EnumValue<CritterMesh> CRITTER_MESH;
    /** M80.9: how often a tank's critter mesh is rebuilt at most while animals move (per second). */
    public static final ModConfigSpec.IntValue CRITTER_MESH_RATE;

    /**
     * M80.9: ON the critters of a tank beyond {@code render.critterDetailDistance} are kept as one mesh on the graphics card, rebuilt
     * only when one of them has visibly moved (at most {@code render.critterMeshRate} times a second); NO_SHADER_PACK the same, but
     * with a shader pack (Iris) in use they are drawn one by one as before; OFF always one by one (before M80.9).
     */
    public enum CritterMesh { ON, NO_SHADER_PACK, OFF }
    /**
     * M79.6: our animals are drawn at least this far away (blocks, times the entity distance of the video settings), also
     * when vanilla's rule (hitbox size x 64) would hide a tiny one (fry) after two or three blocks. 0 = vanilla.
     */
    public static final ModConfigSpec.IntValue SMALL_ANIMAL_RENDER_DISTANCE;
    /**
     * M83: tanks, terraria and paludaria hidden behind full opaque blocks (and our animals hidden there, or in ponds) are not drawn
     * (a ray test from the camera, {@code client/render/OcclusionCull}). Off: drawn as before.
     */
    public static final ModConfigSpec.BooleanValue OCCLUSION_CULLING;
    public static final ModConfigSpec.BooleanValue FILTER_SOUND;
    /** M84 (F6): the handbook shows the config key behind the name of every option it mentions (off: only the name). */
    public static final ModConfigSpec.BooleanValue HANDBOOK_TECHNICAL;
    public static final ModConfigSpec.BooleanValue WATER_SURFACE_ANIMATION;
    public static final ModConfigSpec.IntValue MINIATURE_RENDER_DISTANCE;
    public static final ModConfigSpec.IntValue TANK_DETAIL_DISTANCE;
    /** M21.1: up to this distance the miniature shows the plant meshes (Rotala, Vallisneria, Anubias), further away voxels. */
    public static final ModConfigSpec.IntValue MINIATURE_PLANT_MESH_DISTANCE;
    /** M70: up to this distance the miniature's plants sway, beyond it they stand still (M77: every plant this close sways). */
    public static final ModConfigSpec.IntValue MINIATURE_PLANT_SWAY_DISTANCE;
    /**
     * M77: the frame time (ms) the swaying miniature plants may take; above it every plant is updated a little less often
     * (and only at the limit the sway distance shrinks), none stands still. Replaces the vertex budget of M70.
     */
    public static final ModConfigSpec.DoubleValue MINIATURE_PLANT_SWAY_TIME_BUDGET;
    /**
     * M79.7: with a shader pack, one {@code glFlush} right before the miniatures' draws in the main pass: the driver hands the
     * terrain queued so far to the GPU early instead of holding the frame's commands back (0.5-0.8 ms per frame measured).
     */
    public static final ModConfigSpec.BooleanValue MINIATURE_SHADER_FLUSH;
    /** M79.8: with a shader pack, the rocks, hills, trees and decoration of the miniatures cast shadows (the voxels in the shadow pass). Off by default: about 0.x ms per frame. */
    public static final ModConfigSpec.BooleanValue MINIATURE_SHADOWS;
    /** M79.8: with a shader pack, the plant leaves inside tanks and in the miniatures cast shadows (as before; now switchable). */
    public static final ModConfigSpec.BooleanValue PLANT_SHADOWS;
    public static final ModConfigSpec.BooleanValue LOG_MINIATURE_STATS;
    /** M22.1: this player sees the plants and corals with real shapes (with features.visuals.plantMeshes on), else the old blocks. */
    public static final ModConfigSpec.BooleanValue PLANT_MESHES;
    /** M22.1: Minecraft's and other mods' water plants sway in the miniature outside the tank (with features.visuals.swayingForeignPlants). */
    public static final ModConfigSpec.BooleanValue SWAYING_PLANTS;
    public static final ModConfigSpec.BooleanValue CONNECTED_GLASS;
    public static final ModConfigSpec.DoubleValue TANK_EDGE_WIDTH;
    /** M15: size of the tank name sign (factor on the default height of 0.12 blocks). */
    public static final ModConfigSpec.DoubleValue SIGN_SCALE;
    /** M15: the small hint "sneak + look up: leave" at the bottom left while in a tank interior. */
    public static final ModConfigSpec.BooleanValue INTERIOR_LEAVE_HINT;
    /** M18: how strongly coloured tank lights tint the water (0 = not at all). */
    public static final ModConfigSpec.DoubleValue LIGHT_TINT;
    /** M50: how strongly the water of a travelling tank sloshes (0 = flat like a standing tank). */
    public static final ModConfigSpec.DoubleValue TRAVEL_SLOSHING;
    /** M23: volume of the device sounds per kind (times the power regulator of the device). */
    public static final ModConfigSpec.DoubleValue VOLUME_FILTER, VOLUME_AIR_PUMP, VOLUME_AIR_STONE, VOLUME_FLOW_PUMP, VOLUME_FEEDER;
    /**
     * M29.1: the steady motor sounds of the air pumps and flow pumps are off by default (new keys, so existing client configs
     * get the new default {@code false} without a migration); the volumes above only apply once a switch is on.
     */
    public static final ModConfigSpec.BooleanValue AIR_PUMP_SOUND, FLOW_PUMP_SOUND;
    /**
     * M32 part d: waypoints at tanks with a monitor alarm on this player's map, with features.compat.journeymap. M53: the
     * switch for the alarms of all tanks (each tank has its own in its users tab) and one per map mod.
     */
    public static final ModConfigSpec.BooleanValue ALARM_WAYPOINTS;
    public static final ModConfigSpec.BooleanValue MAP_JOURNEYMAP, MAP_XAERO, MAP_FTB_CHUNKS;
    /** M44: the walk animation of mobs in tanks: "auto", a factor, 0 = vanilla ({@code terrarium.WalkAnimation}). */
    public static final ModConfigSpec.ConfigValue<String> WALK_ANIMATION_BOOST;
    /** M73: once per game start ask GitHub's release list for a newer Bettacraft of this loader and Minecraft version. */
    public static final ModConfigSpec.BooleanValue CHECK_FOR_UPDATES;

    static {
        ModConfigSpec.Builder b = new ModConfigSpec.Builder();
        CHECK_FOR_UPDATES = b.comment("Once per game start, ask GitHub (api.github.com, the release list of Bettacraft) whether a newer version for this",
                        "loader and Minecraft version is out, and say so in the chat with links to CurseForge, Modrinth, the jar and the release page.",
                        "Nothing about you or your computer is sent. Off: no request and no message")
                .define("checkForUpdates", true);
        b.comment("Rendering of tanks, fish and interior miniatures").push("render");
        ANIMATION_DISTANCE = b.comment("Fish further away than this (blocks) are not animated").defineInRange("animationDistance", 48, 8, 256);
        SMALL_ANIMAL_RENDER_DISTANCE = b.comment("Minimum distance (blocks) up to which small animals (fry, tiny fish, frogs) are drawn, times the entity distance",
                        "of the video settings (vanilla hides an animal with a tiny hitbox after a few blocks). 0 = vanilla")
                .defineInRange("smallAnimalRenderDistance", 8, 0, 64);
        CRITTER_DETAIL_DISTANCE = b.comment("Shrimp, snails and crayfish in tanks further away than this (blocks) keep their legs and feelers at rest; beyond twice",
                        "this distance only their body and shell are drawn (a few pixels then). 0 = always full detail")
                .defineInRange("critterDetailDistance", 12, 0, 64);
        CRITTER_RENDER_DISTANCE = b.comment("Shrimp, snails and crayfish in tanks further away than this (blocks) are not drawn at all (smaller than a pixel there).",
                        "0 = no limit (tankDetailDistance still applies to the whole tank)")
                .defineInRange("critterRenderDistance", 48, 0, 256);
        CRITTER_SHADOWS = b.comment("With a shader pack (Iris): how shrimp, snails and crayfish in tanks and in the wild are drawn in the shadow pass.",
                        "NONE = not at all (they cast no shadow, the fastest), SIMPLE = only their body and shell, FULL = in full like in the picture")
                .defineEnum("critterShadows", CritterShadows.NONE);
        CRITTER_MESH = b.comment("Shrimp, snails and crayfish in tanks beyond critterDetailDistance as one ready mesh per tank on the graphics card, rebuilt only",
                        "when an animal has visibly moved (ON); NO_SHADER_PACK = the same, but drawn one by one while a shader pack is in use; OFF = always one by one")
                .defineEnum("critterMesh", CritterMesh.ON);
        CRITTER_MESH_RATE = b.comment("How often per second the critter mesh of a tank is rebuilt at most while animals in it move")
                .defineInRange("critterMeshRate", 20, 2, 60);
        OCCLUSION_CULLING = b.comment("Do not draw tanks, terraria and paludaria (miniature, small animals, floating plants, sign, our fish and reptiles in them)",
                        "nor our animals in ponds and in the world while full opaque blocks (stone, wood, dirt; not glass or leaves) hide them completely.",
                        "Off = drawn as before")
                .define("occlusionCulling", true);
        WATER_SURFACE_ANIMATION = b.comment("Animated glitter on the tank water surface").define("waterSurfaceAnimation", true);
        MINIATURE_RENDER_DISTANCE = b.comment("Distance (blocks) up to which tank interiors are rendered as miniature").defineInRange("miniatureRenderDistance", 64, 8, 512);
        MINIATURE_PLANT_MESH_DISTANCE = b.comment("Distance (blocks) up to which the miniature of a tank shows the plants with real leaves (like inside, features.visuals.plantMeshes); further away they are drawn as pixels again. 0 = always as pixels")
                .defineInRange("miniaturePlantMeshDistance", 32, 0, 256); // M70: 32 (M67.5: 12), beyond the sway distance the leaves are static GPU buffers
        MINIATURE_PLANT_SWAY_DISTANCE = b.comment("Distance (blocks) to a plant up to which the real leaves in a miniature sway and the corals move (every plant this close); "
                        + "further away (up to miniaturePlantMeshDistance) they stand still. 0 = never sway")
                .defineInRange("miniaturePlantSwayDistance", 12, 0, 64);
        MINIATURE_PLANT_SWAY_TIME_BUDGET = b.comment("Frame time (milliseconds) the swaying plants of the miniatures may take. Over it, every plant is updated a "
                        + "little less often (and only at the limit the sway distance shrinks from the far end); no plant stands still")
                .defineInRange("miniaturePlantSwayTimeBudget", 2.0, 0.5, 10.0);
        MINIATURE_SHADER_FLUSH = b.comment("With a shader pack (Iris): send the commands of the frame so far to the graphics card right before the tank miniatures "
                        + "are drawn, so it does not sit idle (faster frames with a pack; no effect without one). Turn off if it makes your frames slower")
                .define("miniatureShaderFlush", true);
        MINIATURE_SHADOWS = b.comment("With a shader pack (Iris): the rocks, hills, trees and decoration of the tank miniatures cast shadows, like the plant leaves do. "
                        + "Costs frame time in the shadow pass (off by default)")
                .define("miniatureShadows", false);
        PLANT_SHADOWS = b.comment("With a shader pack (Iris): the plant leaves inside tanks and in the tank miniatures cast shadows. Off: they cast none (a little faster)")
                .define("miniaturePlantShadows", true);
        PLANT_MESHES = b.comment("Aquarium plants and corals with real leaves, polyps and tentacles that move in the water, inside the tank and in the "
                + "miniature (off: the old block look, only for you; the pack switch features.visuals.plantMeshes turns it off for everyone)").define("plantMeshes", true);
        SWAYING_PLANTS = b.comment("Kelp, seagrass, corals and the water plants of other mods sway in the miniature outside the tank, the roots of the floating plants in the water (off: they stand still, only "
                + "for you; the pack switch features.visuals.swayingForeignPlants turns it off for everyone)").define("swayingPlants", true);
        TANK_DETAIL_DISTANCE = b.comment("Distance (blocks) up to which the name sign, bubble nest, floating plants, small animals, algae and filter hoses of a tank are drawn")
                .defineInRange("tankDetailDistance", 48, 8, 256);
        CONNECTED_GLASS = b.comment("Connected glass textures on textured tanks: the frame of the glass texture only along the outer edges of the whole tank (off: every block shows its own frame)")
                .define("connectedGlass", true);
        TANK_EDGE_WIDTH = b.comment("Width of the dark edge lines along the outer edges of a tank, in pixels (1/16 block): 0 = no edge lines, otherwise 0.1 to 1")
                .defineInRange("tankEdgeWidth", 0.25, 0.0, 1.0);
        SIGN_SCALE = b.comment("Size of the tank name sign: factor on the default text height of 0.12 blocks (0.5 to 2)")
                .defineInRange("signScale", 1.0, 0.5, 2.0);
        LIGHT_TINT = b.comment("How strongly coloured aquarium lights tint the water of their tank: 0 = not at all (the light colour only shows at the lamp), 1 = water in the light colour")
                .defineInRange("lightTint", 0.6, 0.0, 1.0);
        TRAVEL_SLOSHING = b.comment("How strongly the water of a tank on a Create contraption or an airship sloshes when it speeds up, brakes or takes",
                        "a curve: the surface tilts and waves run over it (0 = off: flat water as in a standing tank, 1 = natural, 2 = twice as much)")
                .defineInRange("travelSloshing", 1.0, 0.0, 2.0);
        WALK_ANIMATION_BOOST = b.comment("Leg movement of mobs and animals walking in tanks and terraria: they walk slowly there and the mobs in glass are shrunk, "
                + "so vanilla barely moves their legs (they glide). auto = matched to their size (1.5 for shrunk mobs, 3 for animals in real size), "
                + "a number from 0.1 to 10 = that factor for all, 0 = like vanilla")
                .define("walkAnimationBoost", "auto", o -> o instanceof String str && org.overengineer.bettacraft.terrarium.WalkAnimation.parse(str) != null);
        LOG_MINIATURE_STATS = b.comment("Write mesh build and sync statistics of tank miniatures to the log (for debugging)").define("logMiniatureStats", false);
        b.pop();
        b.comment("On-screen hints").push("hud");
        INTERIOR_LEAVE_HINT = b.comment("Show the small hint how to leave (sneak + look up) at the bottom left while you are in a tank interior; the progress bar while you hold it is always shown")
                .define("interiorLeaveHint", true);
        b.pop();
        b.comment("Sounds").push("sound");
        FILTER_SOUND = b.comment("Play the filter bubbling sound").define("filterSound", true);
        VOLUME_FILTER = b.comment("Volume of the filters (external, cabinet, internal, corner filter) from 0 to 1").defineInRange("filterVolume", 1.0, 0.0, 1.0);
        VOLUME_AIR_PUMP = b.comment("Volume of the air pump hum from 0 to 1").defineInRange("airPumpVolume", 1.0, 0.0, 1.0);
        VOLUME_AIR_STONE = b.comment("Volume of the air stones and sponge filters from 0 to 1").defineInRange("airStoneVolume", 1.0, 0.0, 1.0);
        VOLUME_FLOW_PUMP = b.comment("Volume of the flow pumps from 0 to 1").defineInRange("flowPumpVolume", 1.0, 0.0, 1.0);
        VOLUME_FEEDER = b.comment("Volume of the feeder clicks from 0 to 1").defineInRange("feederVolume", 1.0, 0.0, 1.0);
        AIR_PUMP_SOUND = b.comment("Play the hum of the air pumps (off by default; its volume is airPumpVolume)").define("airPumpSound", false);
        FLOW_PUMP_SOUND = b.comment("Play the whir of the flow pumps (off by default; its volume is flowPumpVolume)").define("flowPumpSound", false);
        b.pop();
        b.comment("Map mods: the alarm waypoints in JourneyMap, Xaero's Minimap and FTB Chunks").push("map");
        ALARM_WAYPOINTS = b.comment("Alarm waypoints of all tanks: a waypoint at a tank of yours (or one you are a user of) whose monitor alarm went off",
                "or whose hired aquarist warns, until it clears. Off: none from any tank. Each tank also has its own switch in the users tab",
                "of its menu; the pack switch features.compat.journeymap turns them off for everyone").define("showAlarmWaypoints", true);
        MAP_JOURNEYMAP = b.comment("Put the alarm waypoints into JourneyMap (when it is installed)").define("journeyMap", true);
        MAP_XAERO = b.comment("Put the alarm waypoints into Xaero's Minimap / World Map (when it is installed)").define("xaerosMinimap", true);
        MAP_FTB_CHUNKS = b.comment("Put the alarm waypoints into FTB Chunks (when it is installed)").define("ftbChunks", true);
        b.pop();
        b.comment("The handbook (GuideME)").push("handbook");
        HANDBOOK_TECHNICAL = b.comment("Technical details in the handbook: the config key behind the name of every option the handbook mentions",
                "(off: only the name, as in this config screen; the settings page always lists every key)").define("technicalDetails", false);
        b.pop();
        SPEC = b.build();
    }

    /** Safe accessors (the client config may not be loaded yet, e.g. in unit tests). */
    public static boolean plantMeshes() {
        return CommonConfig.getOr(PLANT_MESHES, true);
    }

    public static boolean swayingPlants() {
        return CommonConfig.getOr(SWAYING_PLANTS, true);
    }

    /** M79.6: the minimum render distance of our animals in blocks (8 while the client config is not loaded). */
    public static int smallAnimalRenderDistance() {
        return CommonConfig.getOr(SMALL_ANIMAL_RENDER_DISTANCE, 8);
    }

    /** M70: the plant distances and the budget (defaults while the client config is not loaded). */
    public static int plantMeshDistance() {
        return CommonConfig.getOr(MINIATURE_PLANT_MESH_DISTANCE, 32);
    }

    public static int plantSwayDistance() {
        return CommonConfig.getOr(MINIATURE_PLANT_SWAY_DISTANCE, 12);
    }

    /** M77: the time budget of the swaying miniature plants, in milliseconds. */
    /** M80.1: the critters' detail distance (12 while the client config is not loaded). */
    public static int critterDetailDistance() {
        return CommonConfig.getOr(CRITTER_DETAIL_DISTANCE, 12);
    }

    /** M80.8: the distance beyond which critters are not drawn (48 while the client config is not loaded; 0 = no limit). */
    public static int critterRenderDistance() {
        return CommonConfig.getOr(CRITTER_RENDER_DISTANCE, 48);
    }

    /** M80.8: the critters in the shadow pass (NONE while the client config is not loaded). */
    public static CritterShadows critterShadows() {
        return CommonConfig.getOr(CRITTER_SHADOWS, CritterShadows.NONE);
    }

    /** M80.9: the critter mesh (ON while the client config is not loaded). */
    /** M83: whether hidden tanks and animals are left out ({@code render.occlusionCulling}; on while the client config is not loaded). */
    public static boolean occlusionCulling() {
        return CommonConfig.getOr(OCCLUSION_CULLING, true);
    }

    public static CritterMesh critterMesh() {
        return CommonConfig.getOr(CRITTER_MESH, CritterMesh.ON);
    }

    /** M80.9: the most rebuilds of a tank's critter mesh per second (20 while the client config is not loaded). */
    public static int critterMeshRate() {
        return CommonConfig.getOr(CRITTER_MESH_RATE, 20);
    }

    public static double plantSwayTimeBudget() {
        return CommonConfig.getOr(MINIATURE_PLANT_SWAY_TIME_BUDGET, 2.0);
    }

    /** M79.7: the flush before the miniatures with a shader pack (on while the client config is not loaded). */
    public static boolean miniatureShaderFlush() {
        return CommonConfig.getOr(MINIATURE_SHADER_FLUSH, true);
    }

    /** M79.8: the voxel shadows of the miniatures with a shader pack (on while the client config is not loaded). */
    public static boolean miniatureShadows() {
        return CommonConfig.getOr(MINIATURE_SHADOWS, false);
    }

    /** M79.8: the plant leaf shadows with a shader pack (on while the client config is not loaded). */
    public static boolean plantShadows() {
        return CommonConfig.getOr(PLANT_SHADOWS, true);
    }

    private static String boostText;
    private static float boostValue = org.overengineer.bettacraft.terrarium.WalkAnimation.AUTO;

    /** M44: the walk animation setting ({@code WalkAnimation.AUTO}, a factor, 0 = vanilla); auto while the config is not loaded. */
    public static float walkAnimationBoost() {
        String t = CommonConfig.getOr(WALK_ANIMATION_BOOST, "auto");
        if (!t.equals(boostText)) {
            Float v = org.overengineer.bettacraft.terrarium.WalkAnimation.parse(t);
            boostValue = v == null ? org.overengineer.bettacraft.terrarium.WalkAnimation.AUTO : v;
            boostText = t;
        }
        return boostValue;
    }

    public static boolean alarmWaypoints() {
        return CommonConfig.getOr(ALARM_WAYPOINTS, true);
    }

    /** M53: whether the alarm waypoints go into this map mod ({@code journeymap}, {@code xaero}, {@code ftbchunks}). */
    public static boolean mapMod(String id) {
        return switch (id) {
            case "journeymap" -> CommonConfig.getOr(MAP_JOURNEYMAP, true);
            case "xaero" -> CommonConfig.getOr(MAP_XAERO, true);
            case "ftbchunks" -> CommonConfig.getOr(MAP_FTB_CHUNKS, true);
            default -> false;
        };
    }

    private ClientConfig() {}
}
