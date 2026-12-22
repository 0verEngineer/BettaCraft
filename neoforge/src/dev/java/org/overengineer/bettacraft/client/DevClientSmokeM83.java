package org.overengineer.bettacraft.client;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.StandardOpenOption;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Consumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.overengineer.bettacraft.client.interior.IrisCompat;
import org.overengineer.bettacraft.client.interior.MiniatureStats;
import org.overengineer.bettacraft.client.render.BlockEntityCull;
import org.overengineer.bettacraft.client.render.CritterRenderer;
import org.overengineer.bettacraft.client.render.RenderCost;
import org.overengineer.bettacraft.command.DevShowcaseM801;
import org.overengineer.bettacraft.platform.client.ClientEvents;
import org.overengineer.bettacraft.platform.client.RenderLevelStageEvent;
import org.overengineer.bettacraft.registry.ModBlocks;
import org.overengineer.bettacraft.tank.TankBlockEntity;
import org.overengineer.bettacraft.tank.TankInteractions;
import org.overengineer.bettacraft.tank.TankMultiblock;
import org.overengineer.bettacraft.tank.TankStyle;
import org.overengineer.bettacraft.tank.interior.InteriorManager;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * M83 step 1 ({@code -Psmoketestm83}, NeoForge and Fabric, background window; measurement only, nothing of the mod changes): does
 * Entity Culling ({@code -Pperf}) already skip a tank hidden behind a wall? The dense tank of M80.1 ({@link DevShowcaseM801#fillDense},
 * 140 critters, 15 fish) plus five bettas, seen from 4 blocks in front of the glass in four cases ({@code -Pm83parts}, default
 * {@code free,wall23,hidden,control}): {@code free} nothing in between, {@code wall23} a stone wall one block in front of the glass
 * hiding about two thirds (the wall of the spark bench), {@code hidden} a wall hiding the whole tank, {@code hidden2} the same wall
 * two blocks in front of the glass (a gap of one block: Entity Culling widens every box by half a block, so a fish at the glass
 * "reaches" into a wall standing right at it, whose front it sees), {@code oracle} like {@code hidden2} with everything the tank
 * draws itself switched off (the client options {@code render.tankDetailDistance} and {@code miniatureRenderDistance} set to 1 for
 * the case: no controller draw, no critters, no miniature; the fish stay with Entity Culling): what an occlusion check of our own
 * (M83 step 2, F4 a) could save at most, {@code control} the same wall
 * with no tank behind it (16 blocks to the east; the tank is out of view there): the frame time a hidden tank would cost if it
 * cost nothing. With Entity Culling loaded every case runs twice, its culling on and off (its config switches
 * {@code skipEntityCulling} / {@code skipBlockEntityCulling}, set by reflection), so the rest of the mod list stays the same.
 * Per case: frame times, the tank controller's draws (RenderCost TANK: draws, frustum-culled), the critter time, the miniature
 * time and how often it was left out by the world's section occlusion (M70), the fish in the tank, in the camera's view and
 * marked hidden by Entity Culling, Entity Culling's own counters and its verdict on the tank controller. Writes
 * {@code run/m83_<tag>.tsv} (appends) and {@code run/screenshots/bettacraft_m83_<tag>_<case>_<ec>.png}.
 */
final class DevClientSmokeM83 {
    private static final Logger LOGGER = LoggerFactory.getLogger("bettacraft/smoketest");
    private static final String PARTS = System.getProperty("bettacraft.smoketest.m83parts", "free,wall23,hidden,hidden2,oracle,control");
    private static final String TAG = System.getProperty("bettacraft.smoketest.m83tag", "run");
    private static final String PACK = System.getProperty("bettacraft.smoketest.m83pack", "ComplementaryReimagined_r5.10.zip");
    private static final int HOLD = Integer.getInteger("bettacraft.smoketest.m83seconds", 15) * 20;
    private static final String CLIENT_CONFIG = "org.overengineer.bettacraft.config.ClientConfig";
    private static final String EC_BASE = "dev.tr7zw.entityculling.EntityCullingModBase";
    private static final String EC_CULLABLE = "dev.tr7zw.entityculling.access.Cullable";
    private static final int CONTROL_DX = 16;

    private record Step(int delay, Runnable action) {}

    private final Minecraft mc = Minecraft.getInstance();
    private final Deque<Step> steps = new ArrayDeque<>();
    private int wait, problems, waited;
    private int[] dense;
    private BlockPos controller;
    private int denseRegion = -1;
    private volatile boolean built;
    private final List<String> table = new ArrayList<>();
    private final Map<Object, Object> configBefore = new LinkedHashMap<>();
    private final boolean ec = present(EC_BASE);
    private final String loader = present("net.fabricmc.loader.api.FabricLoader") ? "fabric" : "neoforge";

    DevClientSmokeM83() {
        LOGGER.info("[smoketest] M83 occlusion, parts {}, tag {}, hold {} s, Entity Culling {}", PARTS, TAG, HOLD / 20, ec ? "loaded" : "absent");
        then(1, () -> server(this::build));
        then(1, new Runnable() {
            int n;

            @Override
            public void run() {
                if (!built && n++ < 2400) steps.addFirst(new Step(1, this));
            }
        });
        then(1, () -> {
            org.overengineer.bettacraft.client.DevHud.setHidden(mc, true);
            mc.options.renderDistance().set(12);
            mc.options.simulationDistance().set(12);
            mc.options.framerateLimit().set(260);
            mc.options.inactivityFpsLimit().set(net.minecraft.client.InactivityFpsLimit.MINIMIZED); // 26.x: an unfocused background window counts as AFK after a minute (30 fps)
            mc.options.enableVsync().set(false);
            mc.options.fov().set(70);
            mc.options.fovEffectScale().set(0.0);
            mc.options.cloudStatus().set(net.minecraft.client.CloudStatus.OFF);
            ClientEvents.RENDER_LEVEL.add(frameHook);
            defaults();
            if (ec) LOGGER.info("[smoketest] M83 Entity Culling config: {}", ecConfigDump());
            if (present("net.irisshaders.iris.Iris") && !PACK.isEmpty() && !PACK.equals("none")) iris(PACK, true);
        });
        then(200, () -> LOGGER.info("[smoketest] M83 pack {}", IrisCompat.shaderPackInUse() ? PACK : "none"));
        expand(() -> {
            double x = dense[0] + dense[3] / 2.0, y = dense[1] + dense[4] / 2.0;
            for (String p : PARTS.split(",")) {
                String c = p.trim();
                switch (c) {
                    case "free", "wall23", "hidden", "hidden2" -> forModes(c, x, y);
                    case "oracle" -> position(c, ec ? "ecOn" : "noEC", x, y);
                    case "control" -> forModes(c, x + CONTROL_DX, y);
                    default -> LOGGER.warn("[smoketest] M83: unknown part {}", p);
                }
            }
        });
        then(1, () -> {
            ClientEvents.RENDER_LEVEL.remove(frameHook);
            restoreDefaults();
            ecSkip(false);
            if (oldPack != null) iris(oldPack.isEmpty() ? null : oldPack, oldEnabled);
            write();
        });
        then(5, () -> LOGGER.info("[smoketest] M83 done: {} problem(s)", problems));
    }

    private void forModes(String what, double x, double y) {
        if (ec) {
            position(what, "ecOn", x, y);
            position(what, "ecOff", x, y);
        } else position(what, "noEC", x, y);
    }

    // ------------------------------------------------------------------ one case

    private void position(String what, String mode, double x, double y) {
        then(1, () -> {
            server(p -> walls(p.level(), what));
            if (ec) ecSkip(mode.equals("ecOff"));
            oracle(what.equals("oracle"));
            look(x, y + 0.4, dense[2] - 4.0, 0F, 8F);
        });
        then(60, () -> {});
        waitReady(what);
        then(160, () -> {}); // settled: chunks, Entity Culling's thread, the critter meshes, the shader's buffers
        Snap a = new Snap();
        then(1, () -> {
            frames.clear();
            a.take();
            samples = 0;
            fishSum = fishView = fishEcCulled = ctrlEcCulled = 0;
            measuring = true;
        });
        for (int i = 0; i < HOLD; i += 10) then(10, this::sample);
        then(1, () -> {
            measuring = false;
            Snap b = new Snap();
            b.take();
            report(what, mode, a, b);
            shot(what + "_" + mode);
        });
        then(40, () -> {});
    }

    /** Running totals at one moment; per frame = difference / main frames. */
    private final class Snap {
        long time, levelFrames, critNs, considered, shown, culled, far, miniNs, miniFrames;
        long tankNs, tankDraws, tankCulled, tankRepeats;
        long ecRendE = -1, ecSkipE = -1, ecRendBE = -1, ecSkipBE = -1;

        void take() {
            time = System.nanoTime();
            levelFrames = BlockEntityCull.levelFrames;
            critNs = CritterRenderer.nanosTotal;
            considered = CritterRenderer.drawnTotal;
            shown = CritterRenderer.shownTotal;
            culled = CritterRenderer.culledTotal;
            far = CritterRenderer.farTotal;
            miniNs = MiniatureStats.miniatureNanosTotal;
            miniFrames = MiniatureStats.frames;
            int k = RenderCost.Kind.TANK.ordinal();
            tankNs = RenderCost.NANOS[k];
            tankDraws = RenderCost.DRAWS[k];
            tankCulled = RenderCost.CULLED[k];
            tankRepeats = RenderCost.REPEATS[k];
            if (ec) {
                ecRendE = ecInt("renderedEntities");
                ecSkipE = ecInt("skippedEntities");
                ecRendBE = ecInt("renderedBlockEntities");
                ecSkipBE = ecInt("skippedBlockEntities");
            }
        }
    }

    // fish and controller samples every 10 ticks of the measured stretch
    private int samples;
    private double fishSum, fishView, fishEcCulled, ctrlEcCulled;
    private int miniOccludedFrames, miniFramesSeen;

    private void sample() {
        if (mc.level == null || dense == null) return;
        AABB box = new AABB(dense[0], dense[1], dense[2], dense[0] + dense[3], dense[1] + dense[4], dense[2] + dense[5]);
        List<Entity> fish = mc.level.getEntities((Entity) null, box, e -> !(e instanceof Player));
        var cam = mc.gameRenderer.mainCamera().position();
        net.minecraft.client.renderer.culling.Frustum f = BlockEntityCull.current();
        int inView = 0, ecHidden = 0;
        for (Entity e : fish) {
            boolean view = f == null || f.isVisible(e.getBoundingBox().inflate(0.5));
            if (view && e.shouldRender(cam.x, cam.y, cam.z)) inView++;
            if (ec && culled(e)) ecHidden++;
        }
        if (samples == 0 && ec) {
            StringBuilder sb = new StringBuilder();
            for (Entity e : fish) sb.append(String.format(Locale.ROOT, " %s@%.2f%s", e.getType().toShortString(), e.getBoundingBox().inflate(0.5).minZ - dense[2], culled(e) ? "H" : "V"));
            LOGGER.info("[smoketest] M83 fish (type@distance behind the front glass, H hidden / V visible for Entity Culling):{}", sb);
        }
        samples++;
        fishSum += fish.size();
        fishView += inView;
        fishEcCulled += ecHidden;
        if (ec && controller != null && mc.level.getBlockEntity(controller) instanceof TankBlockEntity be && culled(be)) ctrlEcCulled++;
    }

    private void report(String what, String mode, Snap a, Snap b) {
        long frames = Math.max(1, b.levelFrames - a.levelFrames);
        double secs = (b.time - a.time) / 1e9;
        double[] ms = this.frames.stream().mapToDouble(l -> l / 1e6).sorted().toArray();
        double mean = 0;
        for (double d : ms) mean += d;
        mean = ms.length == 0 ? Double.NaN : mean / ms.length;
        double median = ms.length == 0 ? Double.NaN : ms[ms.length / 2], p95 = ms.length == 0 ? Double.NaN : ms[(int) (ms.length * 0.95)];
        double fps = ms.length / secs;
        double tankDraws = (double) (b.tankDraws - a.tankDraws) / frames, tankCulled = (double) (b.tankCulled - a.tankCulled) / frames;
        double tankMs = (b.tankNs - a.tankNs) / 1e6 / frames, critMs = (b.critNs - a.critNs) / 1e6 / frames;
        double considered = (double) (b.considered - a.considered) / frames, shown = (double) (b.shown - a.shown) / frames;
        double critCulled = (double) (b.culled - a.culled) / frames;
        long mf = Math.max(1, b.miniFrames - a.miniFrames);
        double miniMs = (b.miniNs - a.miniNs) / 1e6 / mf;
        double miniOcc = miniFramesSeen == 0 ? Double.NaN : (double) miniOccludedFrames / miniFramesSeen;
        int n = Math.max(1, samples);
        double fishN = fishSum / n, fishV = fishView / n, fishEc = fishEcCulled / n, ctrlEc = ctrlEcCulled / n;
        double ecRE = ec ? (double) (b.ecRendE - a.ecRendE) / frames : Double.NaN, ecSE = ec ? (double) (b.ecSkipE - a.ecSkipE) / frames : Double.NaN;
        double ecRB = ec ? (double) (b.ecRendBE - a.ecRendBE) / frames : Double.NaN, ecSB = ec ? (double) (b.ecSkipBE - a.ecSkipBE) / frames : Double.NaN;
        String pack = IrisCompat.shaderPackInUse() ? PACK.replace(".zip", "") : "none";
        LOGGER.info("[smoketest] M83 {} {} {} [{}]: {} s, {} frames, {} fps, frame mean {} / median {} / p95 {} ms; tank controller {} draws + {} frustum-culled "
                        + "per frame, {} ms per frame (critters {} ms: {} considered, {} drawn one by one, {} out of view); miniature {} ms per frame, occluded in {} of "
                        + "the frames; fish {} in the tank, {} in view, {} hidden by Entity Culling; Entity Culling per frame: entities {} drawn / {} skipped, "
                        + "block entities {} drawn / {} skipped; tank controller marked hidden by Entity Culling in {} of the samples",
                TAG, what, mode, pack, f1(secs), ms.length, f1(fps), f3(mean), f3(median), f3(p95), f2(tankDraws), f2(tankCulled), f3(tankMs), f3(critMs),
                f1(considered), f1(shown), f1(critCulled), f3(miniMs), f2(miniOcc), f1(fishN), f1(fishV), f1(fishEc), f1(ecRE), f1(ecSE), f1(ecRB), f1(ecSB), f2(ctrlEc));
        table.add(String.join("\t", TAG, loader, pack, what, mode, f1(secs), String.valueOf(ms.length), f1(fps), f3(mean), f3(median), f3(p95),
                f2(tankDraws), f2(tankCulled), f3(tankMs), f3(critMs), f1(considered), f1(shown), f1(critCulled), f3(miniMs), f2(miniOcc),
                f1(fishN), f1(fishV), f1(fishEc), f1(ecRE), f1(ecSE), f1(ecRB), f1(ecSB), f2(ctrlEc)));
        check(ms.length > 0, what + " " + mode + ": no frame measured");
        // the guard: a tank that can be seen is drawn (whatever skips the hidden one must never skip it)
        if (what.equals("free") || what.equals("wall23")) {
            check(tankDraws > 0.9, what + " " + mode + ": the visible tank was not drawn every frame (" + f2(tankDraws) + ")");
            check(shown + (b.far - a.far) / (double) frames > 0 || considered > 0, what + " " + mode + ": no critter considered");
        }
        miniOccludedFrames = miniFramesSeen = 0;
    }

    private void write() {
        if (table.isEmpty()) return;
        try {
            File f = new File(mc.gameDirectory, "m83_" + TAG + ".tsv");
            List<String> lines = new ArrayList<>();
            if (!f.exists()) lines.add("tag\tloader\tpack\tcase\tec\tseconds\tframes\tfps\tframe_mean_ms\tframe_median_ms\tframe_p95_ms\ttank_draws\ttank_frustum_culled"
                    + "\ttank_ms\tcritter_ms\tcritters_considered\tcritters_drawn_single\tcritters_out_of_view\tminiature_ms\tminiature_occluded\tfish\tfish_in_view"
                    + "\tfish_ec_hidden\tec_entities_drawn\tec_entities_skipped\tec_be_drawn\tec_be_skipped\ttank_ec_marked_hidden");
            lines.addAll(table);
            Files.write(f.toPath(), lines, StandardCharsets.UTF_8, StandardOpenOption.CREATE, StandardOpenOption.APPEND);
            LOGGER.info("[smoketest] M83 table {}", f.getAbsolutePath());
        } catch (Exception e) {
            LOGGER.warn("[smoketest] M83 table: {}", e.toString());
        }
    }

    // ------------------------------------------------------------------ Entity Culling (by reflection, no compile dependency)

    private Object ecInstance() {
        try {
            return Class.forName(EC_BASE).getField("instance").get(null);
        } catch (ReflectiveOperationException e) {
            return null;
        }
    }

    private long ecInt(String field) {
        try {
            Object inst = ecInstance();
            Object v = inst.getClass().getField(field).get(inst);
            return ((Number) v).longValue();
        } catch (ReflectiveOperationException | RuntimeException e) {
            return -1;
        }
    }

    /** Entity Culling's culling of entities and block entities off ({@code true}) or on, through its own config switches. */
    private void ecSkip(boolean off) {
        if (!ec) return;
        try {
            Object inst = ecInstance();
            Object cfg = inst.getClass().getField("config").get(inst);
            cfg.getClass().getField("skipEntityCulling").setBoolean(cfg, off);
            cfg.getClass().getField("skipBlockEntityCulling").setBoolean(cfg, off);
            LOGGER.info("[smoketest] M83 Entity Culling culling {}", off ? "OFF" : "ON");
        } catch (ReflectiveOperationException | RuntimeException e) {
            problems++;
            LOGGER.error("[smoketest] M83 FAIL: Entity Culling could not be switched: {}", e.toString());
        }
    }

    private String ecConfigDump() {
        try {
            Object inst = ecInstance();
            Object cfg = inst.getClass().getField("config").get(inst);
            StringBuilder sb = new StringBuilder();
            for (String k : new String[] {"tracingDistance", "hitboxLimit", "sleepDelay", "captureRate", "skipEntityCulling", "skipBlockEntityCulling",
                    "blockEntityFrustumCulling", "safeMode"}) {
                try {
                    sb.append(k).append('=').append(cfg.getClass().getField(k).get(cfg)).append(' ');
                } catch (NoSuchFieldException e) {
                    sb.append(k).append("=? ");
                }
            }
            return sb.toString().trim();
        } catch (ReflectiveOperationException | RuntimeException e) {
            return e.toString();
        }
    }

    private static boolean culled(Object o) {
        try {
            Class<?> c = Class.forName(EC_CULLABLE);
            if (!c.isInstance(o)) return false;
            return (boolean) c.getMethod("isCulled").invoke(o);
        } catch (ReflectiveOperationException e) {
            return false;
        }
    }

    private static boolean present(String cls) {
        try {
            Class.forName(cls, false, DevClientSmokeM83.class.getClassLoader());
            return true;
        } catch (Throwable t) {
            return false;
        }
    }

    /** The oracle case: the tank's own drawing off by its distance options (set past their range on purpose, restored after). */
    private void oracle(boolean on) {
        for (String k : new String[] {"TANK_DETAIL_DISTANCE", "MINIATURE_RENDER_DISTANCE"}) {
            try {
                Object v = Class.forName(CLIENT_CONFIG).getField(k).get(null);
                Object val = on ? (Object) 1 : v.getClass().getMethod("getDefault").invoke(v);
                v.getClass().getMethod("set", Object.class).invoke(v, val);
                if (on) LOGGER.info("[smoketest] M83 oracle: {} = {}", k, v.getClass().getMethod("get").invoke(v));
            } catch (ReflectiveOperationException e) {
                check(false, "oracle option " + k + ": " + e);
            }
        }
    }

    // ------------------------------------------------------------------ the client options at their defaults

    private void defaults() {
        try {
            for (java.lang.reflect.Field f : Class.forName(CLIENT_CONFIG).getFields()) {
                if (!java.lang.reflect.Modifier.isStatic(f.getModifiers())) continue;
                Object v = f.get(null);
                if (v == null) continue;
                try {
                    Object cur = v.getClass().getMethod("get").invoke(v), def = v.getClass().getMethod("getDefault").invoke(v);
                    configBefore.put(v, cur);
                    if (!java.util.Objects.equals(cur, def)) v.getClass().getMethod("set", Object.class).invoke(v, def);
                } catch (NoSuchMethodException e) {
                    // the spec itself
                }
            }
        } catch (ReflectiveOperationException e) {
            LOGGER.warn("[smoketest] M83: client options not read: {}", e.toString());
        }
    }

    private void restoreDefaults() {
        configBefore.forEach((v, before) -> {
            try {
                v.getClass().getMethod("set", Object.class).invoke(v, before);
            } catch (ReflectiveOperationException e) {
                // left at the default
            }
        });
    }

    // ------------------------------------------------------------------ the scene

    private void build(ServerPlayer p) {
        ServerLevel level = p.level();
        level.getGameRules().set(net.minecraft.world.level.gamerules.GameRules.ADVANCE_TIME, false, level.getServer());
        org.overengineer.bettacraft.gametest.framework.DevTime.set(level, 4500);
        DevClientWorldTour.clearWeather(level);
        BlockPos origin = p.blockPosition().offset(-20, 0, 70);
        floor(level, origin.offset(-12, 0, -60), 44, 76);
        BlockPos dmin = origin.offset(0, 1, 0);
        List<BlockPos> blocks = new ArrayList<>();
        for (int y = 0; y < DevShowcaseM801.SY; y++)
            for (int z = 0; z < DevShowcaseM801.SZ; z++) for (int x = 0; x < DevShowcaseM801.SX; x++) blocks.add(dmin.offset(x, y, z));
        TankBlockEntity dc = tank(level, p, blocks, dmin);
        String what = DevShowcaseM801.fillDense(level, dc, 80100L);
        int bettas = DevShowcaseM801.fillBettas(level, dc, 5, 8300L);
        for (int x = 0; x < DevShowcaseM801.SX; x++) {
            level.setBlockAndUpdate(dmin.offset(x, DevShowcaseM801.SY, 1), ModBlocks.TANK_LIGHT.get().defaultBlockState()
                    .setValue(org.overengineer.bettacraft.equipment.TankLightBlock.AXIS, Direction.Axis.X)
                    .setValue(org.overengineer.bettacraft.equipment.TankLightBlock.NEG, x > 0)
                    .setValue(org.overengineer.bettacraft.equipment.TankLightBlock.POS, x < DevShowcaseM801.SX - 1));
        }
        dense = new int[] {dmin.getX(), dmin.getY(), dmin.getZ(), DevShowcaseM801.SX, DevShowcaseM801.SY, DevShowcaseM801.SZ};
        controller = dc.getBlockPos();
        denseRegion = InteriorManager.ensureRegion(level, dc).id();
        // the control wall: the same wall as "hidden", 16 blocks to the east, nothing behind it
        wall(level, CONTROL_DX - 3, CONTROL_DX + DevShowcaseM801.SX + 2, true);
        built = true;
        LOGGER.info("[smoketest] M83 scene: dense tank {} (controller {}) region {}: {}, {} bettas", dmin, controller, denseRegion, what, bettas);
    }

    /** The walls of a case, one block in front of the glass: none, the spark bench's (x -1..3), or the whole front (x -3..SX+2). */
    private void walls(ServerLevel level, String what) {
        wall(level, -3, DevShowcaseM801.SX + 2, false);
        wall(level, -3, DevShowcaseM801.SX + 2, false, 2);
        if (what.equals("wall23")) wall(level, -1, 3, true);
        if (what.equals("hidden")) wall(level, -3, DevShowcaseM801.SX + 2, true);
        if (what.equals("hidden2") || what.equals("oracle")) wall(level, -3, DevShowcaseM801.SX + 2, true, 2);
    }

    private void wall(ServerLevel level, int fromX, int toX, boolean on) {
        wall(level, fromX, toX, on, 1);
    }

    private void wall(ServerLevel level, int fromX, int toX, boolean on, int before) {
        for (int x = fromX; x <= toX; x++)
            for (int y = -1; y <= dense[4] + 2; y++) {
                BlockPos pos = new BlockPos(dense[0] + x, dense[1] + y, dense[2] - before);
                level.setBlockAndUpdate(pos, on ? Blocks.STONE_BRICKS.defaultBlockState() : y == -1 ? Blocks.SMOOTH_STONE.defaultBlockState() : Blocks.AIR.defaultBlockState());
            }
    }

    private static void floor(ServerLevel level, BlockPos min, int sx, int sz) {
        for (int x = 0; x < sx; x++)
            for (int z = 0; z < sz; z++) {
                for (int y = 1; y < 12; y++) {
                    BlockPos pos = min.offset(x, y, z);
                    if (!level.getBlockState(pos).isAir()) level.setBlock(pos, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
                }
                level.setBlock(min.offset(x, 0, z), Blocks.SMOOTH_STONE.defaultBlockState(), Block.UPDATE_CLIENTS);
            }
    }

    private static TankBlockEntity tank(ServerLevel level, ServerPlayer p, List<BlockPos> blocks, BlockPos min) {
        for (BlockPos pos : blocks) {
            level.setBlockAndUpdate(pos, ModBlocks.TANK.get().defaultBlockState());
            if (level.getBlockEntity(pos) instanceof TankBlockEntity be) {
                be.setGlassId(Identifier.withDefaultNamespace("glass"));
                be.setStyle(TankStyle.CLEAN);
            }
        }
        for (BlockPos pos : blocks) TankMultiblock.onTankBlockAdded(level, pos, null);
        TankBlockEntity c = TankMultiblock.getController(level, min);
        TankInteractions.changeWater(level, c, blocks.size() * 1000L, 0F);
        c.getTank().setName("M83");
        c.getTank().setFront(Direction.NORTH);
        c.getTank().setSignVisible(true);
        c.getTank().setOwner(p.getUUID());
        c.getTank().setWaterTemp(25F);
        c.getTank().setTargetTemp(25F);
        c.getTank().setWaterQuality(1F);
        c.markTankChanged();
        return c;
    }

    // ------------------------------------------------------------------ frame times

    private final List<Long> frames = new ArrayList<>();
    private boolean measuring;
    private long lastFrame;
    private final Consumer<RenderLevelStageEvent> frameHook = e -> {
        if (e.getStage() != RenderLevelStageEvent.Stage.AFTER_LEVEL || IrisCompat.renderingShadowPass()) return;
        long now = System.nanoTime();
        if (measuring && lastFrame != 0) {
            frames.add(now - lastFrame);
            miniFramesSeen++;
            if (MiniatureStats.tanksOccluded > 0) miniOccludedFrames++;
        }
        lastFrame = now;
    };

    private void waitReady(String what) {
        then(1, () -> waited = 0);
        then(1, new Runnable() {
            int calm;

            @Override
            public void run() {
                boolean ready = idle(denseRegion);
                calm = ready ? calm + 1 : 0;
                if (calm < 20 && waited++ < 2400) {
                    steps.addFirst(new Step(1, this));
                    return;
                }
                check(ready, what + ": the miniature is meshed");
            }
        });
    }

    private static boolean idle(int id) {
        try {
            Object r = Class.forName("org.overengineer.bettacraft.client.interior.ClientInteriorCache").getMethod("get", int.class).invoke(null, id);
            if (r == null) return false;
            Class<?> c = r.getClass();
            java.lang.reflect.Field meshes = c.getDeclaredField("meshes"), dirty = c.getDeclaredField("dirtyCells"), pending = c.getDeclaredField("pendingJobs");
            meshes.setAccessible(true);
            dirty.setAccessible(true);
            pending.setAccessible(true);
            return !((Map<?, ?>) meshes.get(r)).isEmpty() && ((java.util.Set<?>) dirty.get(r)).isEmpty() && pending.getInt(r) == 0;
        } catch (ReflectiveOperationException e) {
            return true;
        }
    }

    // ------------------------------------------------------------------ helpers

    private static String f3(double d) {
        return String.format(Locale.ROOT, "%.3f", d);
    }

    private static String f2(double d) {
        return String.format(Locale.ROOT, "%.2f", d);
    }

    private static String f1(double d) {
        return String.format(Locale.ROOT, "%.1f", d);
    }

    private String oldPack;
    private boolean oldEnabled;

    private void iris(String pack, boolean enabled) {
        try {
            Class<?> c = Class.forName("net.irisshaders.iris.Iris");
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
            LOGGER.info("[smoketest] M83 Iris pack {} ({})", pack, enabled);
        } catch (Throwable t) {
            LOGGER.warn("[smoketest] M83 could not switch Iris to {}", pack, t);
        }
    }

    int problems() {
        return problems;
    }

    private void check(boolean ok, String what) {
        if (ok) return;
        problems++;
        LOGGER.error("[smoketest] M83 FAIL: {}", what);
    }

    private void look(double x, double eyeY, double z, float yaw, float pitch) {
        server(p -> {
            if (InteriorManager.isInterior(p.level())) p.teleportTo(p.level().getServer().overworld(), x, eyeY - p.getEyeHeight(), z, java.util.Set.of(), yaw, pitch, false);
            else p.teleportTo(p.level(), x, eyeY - p.getEyeHeight(), z, java.util.Set.of(), yaw, pitch, false);
        });
    }

    private void expand(Runnable planner) {
        then(1, () -> {
            Deque<Step> rest = new ArrayDeque<>(steps);
            steps.clear();
            planner.run();
            steps.addAll(rest);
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
            LOGGER.error("[smoketest] M83 FAIL: step threw", e);
        }
        return steps.isEmpty();
    }

    private void server(Consumer<ServerPlayer> action) {
        var server = mc.getSingleplayerServer();
        server.execute(() -> action.accept(server.getPlayerList().getPlayers().getFirst()));
    }

    private void shot(String name) {
        mc.gui.toastManager().clear();
        Screenshot.grab(mc.gameDirectory, "bettacraft_m83_" + TAG + "_" + name + ".png", mc.gameRenderer.mainRenderTarget(), 1,
                c -> LOGGER.info("[smoketest] {}", c.getString()));
    }
}
