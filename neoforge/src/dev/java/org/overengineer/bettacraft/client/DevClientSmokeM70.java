package org.overengineer.bettacraft.client;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.overengineer.bettacraft.client.interior.IrisCompat;
import org.overengineer.bettacraft.client.interior.MiniaturePlants;
import org.overengineer.bettacraft.client.interior.MiniatureRenderer;
import org.overengineer.bettacraft.client.interior.MiniatureStats;
import org.overengineer.bettacraft.client.interior.PlantMeshRenderer;
import org.overengineer.bettacraft.client.interior.PlantStages;
import org.overengineer.bettacraft.config.ClientConfig;
import org.overengineer.bettacraft.equipment.TankLightBlock;
import org.overengineer.bettacraft.plants.InteriorPlant;
import org.overengineer.bettacraft.plants.InteriorPlants;
import org.overengineer.bettacraft.plants.PlantSpecies;
import org.overengineer.bettacraft.registry.ModBlocks;
import org.overengineer.bettacraft.tank.TankBlockEntity;
import org.overengineer.bettacraft.tank.TankInteractions;
import org.overengineer.bettacraft.tank.TankMultiblock;
import org.overengineer.bettacraft.tank.interior.InteriorManager;
import org.overengineer.bettacraft.tank.interior.InteriorRegion;
import org.overengineer.bettacraft.tank.interior.Substrate;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * M70 client smoke ({@code -Psmoketestm70}, NeoForge and Fabric, background window): the plant stages of the miniature.
 * Three 5x3x3 tanks full of grown mesh plants (stem plants and carpets; corals; stem plants with kelp and seagrass) are
 * looked at near (the sway stage), mid (the static GPU stage), far (voxels); near once more at rest ({@link
 * PlantMeshRenderer#swayOffForTest}) and in the static stage (sway distance 0) for the comparison of the leaves; the vertex
 * budget; inside the stem tank (worker builds, the budget inside); with a shader pack the shadow pass (no CPU plant
 * vertices unless {@code render.miniaturePlantSwayingShadows}); last the occlusion test (the camera in a sealed stone
 * room). Assertions on the counters of {@link MiniatureStats}; screenshots {@code bettacraft_m70_*}.
 */
final class DevClientSmokeM70 {
    private static final Logger LOGGER = LoggerFactory.getLogger("bettacraft/smoketest");
    private static final int SX = 5, SY = 3, SZ = 3, GAP = 3;

    private record Step(int delay, Runnable action) {}

    private final Minecraft mc = Minecraft.getInstance();
    private final Deque<Step> steps = new ArrayDeque<>();
    private final BlockPos[] tanks = new BlockPos[3];
    private final InteriorRegion[] regions = new InteriorRegion[3];
    private int wait, problems;
    private final int savedSway = ClientConfig.plantSwayDistance(), savedBudget = ClientConfig.plantVertexBudget(), savedMesh = ClientConfig.plantMeshDistance();
    private final boolean savedShadows = ClientConfig.plantSwayingShadows();
    private BlockPos room;

    /** Set in the shadow step: the shader pack's shadow pass never reaches the miniatures (Minecraft 26.x). */
    private boolean noShadowPass;

    DevClientSmokeM70() {
        then(1, () -> server(this::build));
        then(1, () -> { if (!mc.gui.hud.isHidden()) mc.gui.hud.toggle(); });
        // with -Pshaders: Complementary Reimagined (or -Dbettacraft.smoketest.m70pack), restored at the end
        then(1, () -> iris(System.getProperty("bettacraft.smoketest.m70pack", "ComplementaryReimagined_r5.10.zip"), true));
        then(1, () -> {
            ClientConfig.MINIATURE_PLANT_SWAY_DISTANCE.set(12);
            ClientConfig.MINIATURE_PLANT_VERTEX_BUDGET.set(60000);
            ClientConfig.MINIATURE_PLANT_MESH_DISTANCE.set(32);
            ClientConfig.MINIATURE_PLANT_SWAYING_SHADOWS.set(false);
        });
        // near: in front of the stem tank (2.5 blocks from its glass): it sways, the CPU vertices stay within the budget
        then(1, () -> front(0, 2.5));
        then(300, () -> {
            log("near");
            check(MiniatureStats.tanksSway >= 1, "near: a tank in the sway stage");
            check(MiniatureStats.cpuPlantVerticesMain > 0, "near: CPU plant vertices");
            check(MiniatureStats.cpuPlantVerticesMain + MiniatureStats.cpuSwayVerticesMain <= 60000, "near: CPU vertices within the budget");
            check(MiniaturePlants.stage(regions[0].id()) == PlantStages.SWAY, "near: the stem tank sways");
            shot("near_stems");
        });
        then(1, () -> front(1, 2.5));
        then(80, () -> shot("near_reef"));
        then(1, () -> front(2, 2.5));
        then(80, () -> {
            log("near mixed");
            check(MiniatureStats.cpuSwayVerticesMain > 0, "near: kelp and seagrass sway");
            shot("near_mixed");
        });
        // the comparison: the same view at rest (sway stage, amplitude 0) and in the static stage
        then(1, () -> front(0, 2.5));
        then(40, () -> {
            PlantMeshRenderer.swayOffForTest = true;
            org.overengineer.bettacraft.client.interior.MiniatureSway.swayOffForTest = true;
        });
        then(20, () -> shot("near_stems_rest"));
        then(1, () -> ClientConfig.MINIATURE_PLANT_SWAY_DISTANCE.set(0));
        then(40, () -> {
            log("near static");
            check(MiniaturePlants.stage(regions[0].id()) == PlantStages.STATIC, "sway distance 0: the static stage");
            check(MiniatureStats.cpuPlantVerticesMain == 0, "static: no CPU plant vertices");
            check(MiniatureStats.staticPlantDraws > 0, "static: static plant draws");
            shot("near_stems_static");
        });
        then(1, () -> {
            ClientConfig.MINIATURE_PLANT_SWAY_DISTANCE.set(12);
            PlantMeshRenderer.swayOffForTest = false;
            org.overengineer.bettacraft.client.interior.MiniatureSway.swayOffForTest = false;
        });
        // the vertex budget: 2000 vertices are less than one tank, so nothing sways
        then(1, () -> ClientConfig.MINIATURE_PLANT_VERTEX_BUDGET.set(2000));
        then(40, () -> {
            log("budget 2000");
            check(MiniatureStats.cpuPlantVerticesMain + MiniatureStats.cpuSwayVerticesMain <= 2000, "budget: CPU vertices within 2000");
            check(MiniatureStats.tanksOverVertexBudget >= 1, "budget: a tank left static");
        });
        then(1, () -> ClientConfig.MINIATURE_PLANT_VERTEX_BUDGET.set(60000));
        // mid: 20 blocks away, every tank static
        then(1, () -> back(20));
        then(120, () -> {
            log("mid");
            check(MiniatureStats.tanksSway == 0 && MiniatureStats.cpuPlantVerticesMain == 0, "mid: nothing on the CPU");
            check(MiniatureStats.staticPlantDraws > 0 && MiniatureStats.tanksStatic >= 2, "mid: static plant draws");
            check(MiniatureStats.staticPlantBytes > 0, "mid: static plant buffers on the GPU");
            // D1: only the controllers are in the level's list of block entities extracted every frame
            long global = mc.level.getGloballyRenderedBlockEntities().stream().filter(b -> b instanceof TankBlockEntity).count();
            LOGGER.info("[smoketest] M70 always extracted tank block entities: {} ({} controllers)", global, TankBlockEntity.CLIENT_CONTROLLERS.size());
            check(global >= 3 && global <= TankBlockEntity.CLIENT_CONTROLLERS.size(), "D1: only tank controllers always extracted: " + global);
            shot("mid");
        });
        // far: 44 blocks away, voxels
        then(1, () -> back(44));
        then(120, () -> {
            log("far");
            check(MiniatureStats.staticPlantDraws == 0 && MiniatureStats.tanksVoxel >= 1, "far: voxels");
            shot("far");
        });
        // the walk in (a picture sequence: no jump at the switch)
        for (int d = 16; d >= 8; d -= 2) {
            int dd = d;
            then(1, () -> back(dd));
            then(40, () -> shot("walk_" + dd));
        }
        // with a shader pack: the shadow pass takes the static leaves, no CPU vertices; with the option the swaying ones
        then(1, () -> front(0, 4));
        then(100, () -> {
            if (!IrisCompat.shaderPackInUse()) return;
            log("shadow off");
            check(MiniatureStats.cpuPlantVerticesShadow == 0, "shadow: no CPU plant vertices in the shadow pass");
            // Minecraft 26.x: Iris' shadow pass fires none of our render stages, the miniatures cast no shadows there (a known gap)
            noShadowPass = PlantMeshRenderer.shadowPasses == 0 && MiniatureStats.opaqueStagesInShadow == 0;
            if (noShadowPass) LOGGER.warn("[smoketest] M70 the shader pack's shadow pass draws no miniatures on this version (known gap): shadow checks skipped");
            else check(MiniatureStats.staticPlantDrawsShadow > 0, "shadow: the static leaves cast shadows");
            shot("near_stems_shaders");
            ClientConfig.MINIATURE_PLANT_SWAYING_SHADOWS.set(true);
        });
        then(60, () -> {
            if (!IrisCompat.shaderPackInUse()) return;
            log("shadow on");
            if (!noShadowPass) check(MiniatureStats.cpuPlantVerticesShadow > 0, "swaying shadows: CPU plant vertices in the shadow pass");
            ClientConfig.MINIATURE_PLANT_SWAYING_SHADOWS.set(false);
        });
        then(1, () -> back(20));
        then(80, () -> {
            if (IrisCompat.shaderPackInUse()) shot("mid_shaders");
        });
        // inside the stem tank: worker builds, the budget inside
        then(1, () -> server(p -> {
            InteriorRegion r = regions[0];
            BlockPos at = r.toWorld(r.sizeX() / 2, 16, 2);
            p.teleportTo(InteriorManager.interiorLevel(p.level().getServer()), at.getX() + 0.5, at.getY(), at.getZ() + 0.5, java.util.Set.of(), 0F, 20F, false);
        }));
        then(200, () -> {
            log("inside");
            check(MiniatureStats.interiorWorkerBuilds > 0, "inside: meshes built on the workers");
            check(MiniatureStats.interiorVerticesMain > 0, "inside: plants drawn");
            shot("inside");
            ClientConfig.MINIATURE_PLANT_VERTEX_BUDGET.set(3000);
        });
        then(20, () -> {
            log("inside budget 3000");
            check(MiniatureStats.interiorPlantsRest > 0, "inside: plants beyond the budget at rest");
            ClientConfig.MINIATURE_PLANT_VERTEX_BUDGET.set(60000);
        });
        // occlusion: the camera in a sealed stone room above the tanks, looking at them
        then(1, () -> back(20));
        then(40, () -> server(this::room));
        // the sections compile first, then the camera moves in (vanilla builds its occlusion graph anew when the camera changes section)
        then(100, () -> server(p -> p.teleportTo(p.level().getServer().overworld(), room.getX() + 8.5, room.getY() + 6, room.getZ() + 8.5, java.util.Set.of(), 180F, -60F, false)));
        // newer versions compile only the sections in view: look behind and up first, so all six walls are compiled; then a step
        // into another 8-block cell of the room (the graph is built anew only when the camera moves that far)
        then(60, () -> server(p -> p.teleportTo(p.level().getServer().overworld(), room.getX() + 3.5, room.getY() + 6, room.getZ() + 8.5, java.util.Set.of(), 0F, 35F, false)));
        then(160, () -> {
            log("occlusion");
            LOGGER.info("[smoketest] M70 occlusion: the world renderer draws {} sections", mc.levelRenderer.visibleSections().size());
            if (MiniatureStats.occlusionSource.equals("none")) LOGGER.warn("[smoketest] M70 occlusion test not available here");
            else check(MiniatureStats.tanksOccluded >= 1, "occlusion: the tanks behind the stone are left out");
        });
        then(1, () -> {
            ClientConfig.MINIATURE_PLANT_SWAY_DISTANCE.set(savedSway);
            ClientConfig.MINIATURE_PLANT_VERTEX_BUDGET.set(savedBudget);
            ClientConfig.MINIATURE_PLANT_MESH_DISTANCE.set(savedMesh);
            ClientConfig.MINIATURE_PLANT_SWAYING_SHADOWS.set(savedShadows);
        });
        then(1, () -> {
            if (oldPack != null) iris(oldPack.isEmpty() ? null : oldPack, oldEnabled);
        });
        then(5, () -> LOGGER.info("[smoketest] M70 done: {} problem(s)", problems));
    }

    private String oldPack;
    private boolean oldEnabled;

    /** Switches Iris (when installed) to a pack; the first call remembers the old settings. */
    private void iris(String pack, boolean enabled) {
        Class<?> c;
        try {
            c = Class.forName("net.irisshaders.iris.Iris");
        } catch (Throwable t) {
            return;
        }
        try {
            Object cfg = c.getMethod("getIrisConfig").invoke(null);
            if (oldPack == null) {
                Object name = cfg.getClass().getMethod("getShaderPackName").invoke(cfg);
                oldPack = name instanceof java.util.Optional<?> o ? o.map(String::valueOf).orElse("") : String.valueOf(name);
                oldEnabled = (boolean) cfg.getClass().getMethod("areShadersEnabled").invoke(cfg);
            }
            if (pack != null) cfg.getClass().getMethod("setShaderPackName", String.class).invoke(cfg, pack);
            cfg.getClass().getMethod("setShadersEnabled", boolean.class).invoke(cfg, enabled);
            cfg.getClass().getMethod("save").invoke(cfg);
            c.getMethod("reload").invoke(null);
            LOGGER.info("[smoketest] M70 Iris pack {} ({})", pack, enabled);
        } catch (Throwable t) {
            LOGGER.warn("[smoketest] M70 could not switch Iris to {}", pack, t);
        }
    }

    int problems() {
        return problems;
    }

    private void log(String what) {
        LOGGER.info("[smoketest] M70 {}: sway {} static {} voxel {} tanks, plants sway {} static {}, cpu main {} shadow {}, sway main {} shadow {}, "
                        + "static draws {} shadow {}, static {} KiB {} verts, over budget {} vram {}, occluded {} ({}), inside {} verts {} sway {} rest, "
                        + "worker builds {}, frame {} ms, opaque in shadow {}",
                what, MiniatureStats.tanksSway, MiniatureStats.tanksStatic, MiniatureStats.tanksVoxel, MiniatureStats.plantsSway, MiniatureStats.plantsStatic,
                MiniatureStats.cpuPlantVerticesMain, MiniatureStats.cpuPlantVerticesShadow, MiniatureStats.cpuSwayVerticesMain, MiniatureStats.cpuSwayVerticesShadow,
                MiniatureStats.staticPlantDraws, MiniatureStats.staticPlantDrawsShadow, MiniatureStats.staticPlantBytes / 1024, MiniatureStats.staticPlantVertices,
                MiniatureStats.tanksOverVertexBudget, MiniatureStats.tanksOverVramBudget, MiniatureStats.tanksOccluded, MiniatureStats.occlusionSource,
                MiniatureStats.interiorVerticesMain, MiniatureStats.interiorPlantsSway, MiniatureStats.interiorPlantsRest, MiniatureStats.interiorWorkerBuilds,
                String.format(java.util.Locale.ROOT, "%.2f", MiniatureRenderer.lastFrameNanos / 1e6), MiniatureStats.opaqueStagesInShadow);
    }

    private void check(boolean ok, String what) {
        if (ok) return;
        problems++;
        LOGGER.error("[smoketest] M70 FAIL: {}", what);
    }

    // ------------------------------------------------------------------ camera

    /** In front of tank {@code t}, {@code d} blocks from its glass, at its middle height. */
    private void front(int t, double d) {
        look(tanks[t].getX() + SX / 2.0, tanks[t].getY() + 1.6, tanks[t].getZ() - d, 0F, 12F);
    }

    /** In front of the middle tank, {@code d} blocks from the glass, a little higher. */
    private void back(double d) {
        look(tanks[1].getX() + SX / 2.0, tanks[1].getY() + 1.5 + d * 0.25, tanks[1].getZ() - d, 0F, 14F);
    }

    // ------------------------------------------------------------------ the scene

    private TankBlockEntity tank(ServerLevel level, ServerPlayer p, BlockPos min, float salt) {
        List<BlockPos> blocks = new ArrayList<>();
        for (int y = 0; y < SY; y++) for (int z = 0; z < SZ; z++) for (int x = 0; x < SX; x++) blocks.add(min.offset(x, y, z));
        for (BlockPos pos : blocks) level.setBlockAndUpdate(pos, ModBlocks.TANK.get().defaultBlockState());
        for (BlockPos pos : blocks) TankMultiblock.onTankBlockAdded(level, pos, null);
        TankBlockEntity c = TankMultiblock.getController(level, min);
        TankInteractions.changeWater(level, c, (long) SX * SY * SZ * 1000, 0F);
        c.getTank().setFront(Direction.NORTH);
        c.getTank().setSignVisible(false);
        c.getTank().setOwner(p.getUUID());
        c.getTank().setWaterTemp(25F);
        c.getTank().setTargetTemp(25F);
        if (salt > 0) c.getTank().setSalinity(salt);
        c.markTankChanged();
        for (int x = 0; x < SX; x++) {
            level.setBlockAndUpdate(min.offset(x, SY, 1), ModBlocks.TANK_LIGHT.get().defaultBlockState().setValue(TankLightBlock.AXIS, Direction.Axis.X)
                    .setValue(TankLightBlock.NEG, x > 0).setValue(TankLightBlock.POS, x < SX - 1).setValue(TankLightBlock.LIT, true)
                    .setValue(TankLightBlock.COLOR, DyeColor.WHITE));
        }
        return c;
    }

    private static int topAt(ServerLevel in, InteriorRegion r, int x, int z) {
        int y = 0;
        while (y < r.sizeY() && !in.getBlockState(r.toWorld(x, y, z)).isAir() && !in.getBlockState(r.toWorld(x, y, z)).is(Blocks.WATER)) y++;
        return y;
    }

    private void plant(ServerLevel in, InteriorRegion r, PlantSpecies s, int x, int z, long seed) {
        InteriorPlant pl = InteriorPlants.plantAt(in, r, s, x, topAt(in, r, x, z), z, s.stages(), seed);
        if (pl == null) LOGGER.warn("[smoketest] M70 {} not planted at {} {}", s.id(), x, z);
    }

    private void build(ServerPlayer p) {
        ServerLevel level = p.level();
        ServerLevel in = InteriorManager.interiorLevel(p.level().getServer());
        org.overengineer.bettacraft.gametest.framework.DevTime.set(level, 6000);
        BlockPos base = p.blockPosition().offset(-8, 2, 60);
        for (int t = 0; t < 3; t++) {
            tanks[t] = base.offset(t * (SX + GAP), 0, 0);
            TankBlockEntity c = tank(level, p, tanks[t], t == 1 ? 35F : 0F);
            InteriorRegion r = InteriorManager.ensureRegion(level, c);
            regions[t] = r;
            BlockState floor = t == 1 ? Blocks.SAND.defaultBlockState() : Blocks.DIRT.defaultBlockState();
            for (int x = 0; x < r.sizeX(); x++)
                for (int z = 0; z < r.sizeZ(); z++) Substrate.set(in, new BlockPos(r.originX() + x, InteriorRegion.FLOOR_Y, r.originZ() + z), floor, false);
        }
        long seed = 70100;
        // the stem tank: stem plants at the back, carpets in front
        PlantSpecies[] stems = {PlantSpecies.ROTALA_WALLICHII, PlantSpecies.LIMNOPHILA_SESSILIFLORA, PlantSpecies.MYRIOPHYLLUM_RED, PlantSpecies.ROTALA,
                PlantSpecies.LUDWIGIA, PlantSpecies.ROTALA_HRA, PlantSpecies.BACOPA_CAROLINIANA};
        InteriorRegion r0 = regions[0];
        for (int i = 0; i < stems.length; i++) {
            plant(in, r0, stems[i], 6 + i * 11, 34, seed++);
            plant(in, r0, stems[(i + 3) % stems.length], 10 + i * 10, 24, seed++);
        }
        for (int i = 0; i < 6; i++) plant(in, r0, i % 2 == 0 ? PlantSpecies.HC_CUBA : PlantSpecies.MONTE_CARLO, 8 + i * 12, 10, seed++);
        // the reef tank
        PlantSpecies[] reef = {PlantSpecies.HAMMER_CORAL, PlantSpecies.ACROPORA, PlantSpecies.ZOANTHUS, PlantSpecies.GREEN_STAR_POLYPS,
                PlantSpecies.BUBBLE_TIP_ANEMONE, PlantSpecies.ACROPORA, PlantSpecies.HAMMER_CORAL};
        InteriorRegion r1 = regions[1];
        for (int i = 0; i < reef.length; i++) {
            plant(in, r1, reef[i], 6 + i * 11, 30, seed++);
            plant(in, r1, reef[(i + 2) % reef.length], 10 + i * 10, 14, seed++);
        }
        // the mixed tank: stem plants, kelp and seagrass (the foreign swaying plants)
        InteriorRegion r2 = regions[2];
        for (int i = 0; i < 5; i++) plant(in, r2, stems[i], 8 + i * 15, 34, seed++);
        for (int i = 0; i < 12; i++) {
            int x = 5 + i * 6, z = 14 + (i % 3) * 4;
            int y = topAt(in, r2, x, z);
            if (i % 2 == 0) {
                for (int h = 0; h < 18; h++) in.setBlock(r2.toWorld(x, y + h, z), (h < 17 ? Blocks.KELP_PLANT : Blocks.KELP).defaultBlockState(), 2);
            } else {
                in.setBlock(r2.toWorld(x, y, z), Blocks.SEAGRASS.defaultBlockState(), 2);
            }
        }
        for (int t = 0; t < 3; t++) InteriorPlants.settleTint(level, TankMultiblock.getController(level, tanks[t]));
        int blocks = 0, plants = 0;
        for (InteriorRegion r : regions) {
            blocks += r.plants().blocks();
            plants += r.plants().size();
        }
        LOGGER.info("[smoketest] M70 scene at {}: {} plants, {} plant blocks", base, plants, blocks);
    }

    /** A sealed stone room above and in front of the tanks: the six sections around the camera's section are solid. */
    private void room(ServerPlayer p) {
        ServerLevel level = p.level();
        int sx = (tanks[1].getX() >> 4), sy = (tanks[1].getY() >> 4) + 2, sz = (tanks[1].getZ() >> 4) - 2;
        room = new BlockPos(sx << 4, sy << 4, sz << 4);
        BlockState stone = Blocks.STONE.defaultBlockState();
        int[][] dirs = {{1, 0, 0}, {-1, 0, 0}, {0, 1, 0}, {0, -1, 0}, {0, 0, 1}, {0, 0, -1}};
        BlockPos.MutableBlockPos m = new BlockPos.MutableBlockPos();
        for (int[] d : dirs) {
            int x0 = (sx + d[0]) << 4, y0 = (sy + d[1]) << 4, z0 = (sz + d[2]) << 4;
            for (int x = 0; x < 16; x++)
                for (int y = 0; y < 16; y++)
                    for (int z = 0; z < 16; z++) level.setBlock(m.set(x0 + x, y0 + y, z0 + z), stone, 2 | 16);
        }
    }

    // ------------------------------------------------------------------ steps

    private void look(double x, double eyeY, double z, float yaw, float pitch) {
        server(p -> {
            if (InteriorManager.isInterior(p.level())) p.teleportTo(p.level().getServer().overworld(), x, eyeY - p.getEyeHeight(), z, java.util.Set.of(), yaw, pitch, false);
            else p.teleportTo(p.level(), x, eyeY - p.getEyeHeight(), z, java.util.Set.of(), yaw, pitch, false);
        });
    }

    private void then(int delay, Runnable action) {
        steps.add(new Step(delay, action));
    }

    boolean tick() {
        if (mc.player != null && !steps.isEmpty()) {
            mc.player.getAbilities().flying = true;
            mc.player.setDeltaMovement(Vec3.ZERO);
        }
        if (mc.gui.screen() instanceof net.minecraft.client.gui.screens.PauseScreen) mc.gui.setScreen(null);
        if (steps.isEmpty()) return true;
        Step s = steps.peek();
        if (wait < s.delay()) {
            wait++;
            return false;
        }
        steps.poll();
        wait = 0;
        try {
            s.action().run();
        } catch (RuntimeException e) {
            problems++;
            LOGGER.error("[smoketest] M70 FAIL: step threw", e);
        }
        return steps.isEmpty();
    }

    private void server(java.util.function.Consumer<ServerPlayer> action) {
        var server = mc.getSingleplayerServer();
        server.execute(() -> action.accept(server.getPlayerList().getPlayers().getFirst()));
    }

    private void shot(String name) {
        mc.gui.toastManager().clear();
        Screenshot.grab(mc.gameDirectory, "bettacraft_m70_" + name + (IrisCompat.shaderPackInUse() && !name.contains("shaders") ? "_shaders" : "") + ".png",
                mc.gameRenderer.mainRenderTarget(), 1, c -> LOGGER.info("[smoketest] {}", c.getString()));
    }
}
