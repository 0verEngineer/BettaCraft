package org.overengineer.bettacraft.client;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.Locale;
import java.util.function.Consumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import org.overengineer.bettacraft.client.interior.IrisCompat;
import org.overengineer.bettacraft.client.render.CritterRenderer;
import org.overengineer.bettacraft.command.DevShowcaseM801;
import org.overengineer.bettacraft.critters.Critter;
import org.overengineer.bettacraft.critters.CritterGenes;
import org.overengineer.bettacraft.critters.CritterSpecies;
import org.overengineer.bettacraft.critters.TankCritters;
import org.overengineer.bettacraft.critters.TankTerrain;
import org.overengineer.bettacraft.platform.client.ClientEvents;
import org.overengineer.bettacraft.platform.client.RenderLevelStageEvent;
import org.overengineer.bettacraft.registry.ModBlocks;
import org.overengineer.bettacraft.tank.TankBlockEntity;
import org.overengineer.bettacraft.tank.TankData;
import org.overengineer.bettacraft.tank.TankInteractions;
import org.overengineer.bettacraft.tank.TankMultiblock;
import org.overengineer.bettacraft.tank.TankStyle;
import org.overengineer.bettacraft.tank.interior.InteriorManager;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * M80.8 client smoke ({@code -Psmoketestm808}, NeoForge and Fabric, background window): the critters drawn cheaper (the shadow pass
 * option {@code render.critterShadows}, the distance {@code render.critterRenderDistance} beyond which they are not drawn, the view
 * test per animal). Parts ({@code -Pm808parts=...}, default {@code bench,shadow,sweep,pictures}):
 * <ul>
 *     <li><b>bench</b>: the dense tank of M80.1 ({@link DevShowcaseM801#fillDense}, 140 critters) from four views: in front of it
 *     (4.5 blocks), close to the glass, close and turned so that half of it is out of view ({@code edge}), and 52 blocks away with
 *     {@code render.tankDetailDistance} raised to 96 for that view ({@code far}; with the default 48 the whole tank is not drawn
 *     there); rounds of windows with and without the critters, per view the median frame time, the critters' cost, their
 *     render-thread time per frame (both passes with a shader pack) and the animals drawn per frame ({@code m808perf_<tag>.tsv}).</li>
 *     <li><b>shadow</b> (with a shader pack only): the front view once per value of {@code render.critterShadows} (none, simple,
 *     full).</li>
 *     <li><b>sweep</b>: the ticks frozen, the camera turned in steps of 10 degrees past the dense tank, each step pictured with the view
 *     test per animal on and off ({@code sweep_<yaw>_on/off}; {@code tools}: the pairs must be equal, no animal pops in at the edge).</li>
 *     <li><b>pictures</b>: a close-up tank with one animal of every model (frozen), from above at an angle (the shadows) per shadow
 *     value, and the dense tank from 30 and 52 blocks.</li>
 * </ul>
 * Everything of M80.8 is read by reflection, so the same scene measures the code before ({@code -Pm808tag=before}).
 * {@code -Pm808packs=none,<pack.zip>,...} runs the parts once per shader pack (with {@code -Pshaders}).
 */
final class DevClientSmokeM808 {
    private static final Logger LOGGER = LoggerFactory.getLogger("bettacraft/smoketest");
    private static final String PARTS = System.getProperty("bettacraft.smoketest.m808parts", "bench,shadow,sweep,pictures");
    private static final String PACKS = System.getProperty("bettacraft.smoketest.m808packs", "");
    private static final String TAG = System.getProperty("bettacraft.smoketest.m808tag", "run");
    private static final int ROUNDS = Integer.getInteger("bettacraft.smoketest.m808rounds", 6);
    private static final int WINDOW = Integer.getInteger("bettacraft.smoketest.m808window", 40);
    private static final String CLIENT_CONFIG = "org.overengineer.bettacraft.config.ClientConfig";

    private record Step(int delay, Runnable action) {}

    private final Minecraft mc = Minecraft.getInstance();
    private final Deque<Step> steps = new ArrayDeque<>();
    private int wait, problems, waited;
    private String packName = "default";
    private BlockPos origin;
    /** The dense tank, the close-up tank (min corner, size). */
    private int[] dense, closeup, pool;
    private int denseRegion = -1;
    private int critterCount;
    private final List<String> table = new ArrayList<>();
    private volatile boolean built;
    private Object shadowsBefore;
    private int tankDetailBefore = -1;

    DevClientSmokeM808() {
        LOGGER.info("[smoketest] M80.8 scene, parts {}, tag {}, critterShadows {}, critterRenderDistance {}", PARTS, TAG, shadowValues(),
                configValue("CRITTER_RENDER_DISTANCE"));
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
            mc.options.framerateLimit().set(260);
            mc.options.enableVsync().set(false);
            mc.options.fovEffectScale().set(0.0);
            mc.options.cloudStatus().set(net.minecraft.client.CloudStatus.OFF);
            ClientEvents.RENDER_LEVEL.add(frameHook);
            shadowsBefore = configValue("CRITTER_SHADOWS");
            Object td = configValue("TANK_DETAIL_DISTANCE");
            tankDetailBefore = td instanceof Integer i ? i : 48;
        });
        for (String pk : PACKS.isEmpty() ? new String[] {""} : PACKS.split(",")) {
            String pack = pk.trim();
            if (!pack.isEmpty()) then(1, () -> iris(pack.equals("none") ? null : pack, !pack.equals("none")));
            then(80, () -> {
                packName = IrisCompat.shaderPackInUse() ? (pack.isEmpty() || pack.equals("none") ? "pack" : pack.replace(".zip", "")) : "none";
                LOGGER.info("[smoketest] M80.8 pack {}", packName);
            });
            if (PARTS.contains("bench")) expand(this::bench);
            if (PARTS.contains("shadow")) expand(this::shadowBench);
            if (PARTS.contains("sweep")) expand(this::sweep);
            if (PARTS.contains("pictures")) expand(this::pictures);
        }
        then(1, () -> {
            if (oldPack != null) iris(oldPack.isEmpty() ? null : oldPack, oldEnabled);
        });
        then(1, () -> {
            ClientEvents.RENDER_LEVEL.remove(frameHook);
            CritterRenderer.hiddenForTest = false;
            setStatic(CritterRenderer.class, "cullDisabledForTest", false);
            if (shadowsBefore != null) setConfig("CRITTER_SHADOWS", shadowsBefore);
            setConfig("TANK_DETAIL_DISTANCE", tankDetailBefore);
            server(p -> p.level().getServer().tickRateManager().setFrozen(false));
            write("m808perf_", "tag\tpack\tview\tcritter_shadows\tall_ms\tno_critters_ms\tcritter_cost_ms\tcritter_thread_ms\tconsidered_per_frame\tdrawn_per_frame"
                    + "\tculled_per_frame\tfar_per_frame\tshadow_skipped_per_frame", table);
        });
        then(5, () -> LOGGER.info("[smoketest] M80.8 done: {} problem(s)", problems));
    }

    // ------------------------------------------------------------------ bench

    private void bench() {
        double cx = dense[0] + dense[3] / 2.0, cy = dense[1] + dense[4] / 2.0;
        stretch("front", cx, cy + 0.4, dense[2] - 4.5, 0F, 8F, null, -1);
        stretch("close", cx - 1.0, cy, dense[2] - 1.3, 10F, 12F, null, -1);
        stretch("edge", cx - 0.5, cy, dense[2] - 1.3, 55F, 10F, null, -1);
        stretch("far", cx, cy + 4, dense[2] - 52, 0F, 4F, null, 96);
    }

    /** With a shader pack: the front view once per shadow value (the code before M80.8 has none: one row, its shadow pass in full). */
    private void shadowBench() {
        if (!packActive()) return;
        double cx = dense[0] + dense[3] / 2.0, cy = dense[1] + dense[4] / 2.0;
        List<String> values = shadowValues();
        if (values.isEmpty()) {
            stretch("shadow", cx, cy + 0.4, dense[2] - 4.5, 0F, 8F, null, -1);
            return;
        }
        for (String v : values) stretch("shadow", cx, cy + 0.4, dense[2] - 4.5, 0F, 8F, v, -1);
    }

    private boolean packActive() {
        return !"none".equals(packName) && IrisCompat.shaderPackInUse();
    }

    /**
     * One view: rounds of two windows (with and without the critters, the order alternating). {@code shadows}: the value of
     * render.critterShadows for it (null: as it is); {@code tankDetail}: render.tankDetailDistance for it (-1: as it is).
     */
    private void stretch(String what, double x, double eyeY, double z, float yaw, float pitch, String shadows, int tankDetail) {
        String[] variants = {"all", "nocrit"};
        then(1, () -> {
            if (shadows != null) setConfig("CRITTER_SHADOWS", enumValue("CRITTER_SHADOWS", shadows));
            if (tankDetail > 0) setConfig("TANK_DETAIL_DISTANCE", tankDetail);
            look(x, eyeY, z, yaw, pitch);
        });
        then(60, () -> {});
        waitReady(what, denseRegion);
        then(40, () -> {});
        List<Double> all = new ArrayList<>(), nocrit = new ArrayList<>();
        double[] sum = new double[7];
        for (int round = 0; round < ROUNDS; round++) {
            for (int k = 0; k < variants.length; k++) {
                String v = variants[(k + round) % variants.length];
                double[] mark = new double[6];
                then(1, () -> CritterRenderer.hiddenForTest = v.equals("nocrit"));
                then(6, () -> {
                    frames.clear();
                    mark[0] = CritterRenderer.nanosTotal;
                    mark[1] = CritterRenderer.drawnTotal;
                    mark[2] = counter("shownTotal");
                    mark[3] = counter("culledTotal");
                    mark[4] = counter("farTotal");
                    mark[5] = counter("shadowSkippedTotal");
                    measuring = true;
                });
                then(WINDOW, () -> {
                    measuring = false;
                    (v.equals("all") ? all : nocrit).add(mean(frames));
                    if (v.equals("all")) {
                        sum[0] += CritterRenderer.nanosTotal - mark[0];
                        sum[1] += CritterRenderer.drawnTotal - mark[1];
                        sum[2] += counter("shownTotal") - mark[2];
                        sum[3] += counter("culledTotal") - mark[3];
                        sum[4] += counter("farTotal") - mark[4];
                        sum[5] += counter("shadowSkippedTotal") - mark[5];
                        sum[6] += frames.size();
                    }
                });
            }
        }
        then(1, () -> {
            CritterRenderer.hiddenForTest = false;
            double a = median(all), n = median(nocrit), cost = pairedMedian(all, nocrit);
            double fr = Math.max(1, sum[6]);
            double ms = sum[0] / fr / 1e6, considered = sum[1] / fr, drawn = sum[2] / fr, culled = sum[3] / fr, far = sum[4] / fr, skipped = sum[5] / fr;
            String sh = String.valueOf(configValue("CRITTER_SHADOWS"));
            LOGGER.info("[smoketest] M80.8 bench {} {} (critterShadows {}): frame {} ms (no critters {}), critters cost {} ms, render thread {} ms; per frame {} considered, "
                    + "{} drawn, {} out of view, {} too far, {} left out in the shadow pass", packName, what, sh, f3(a), f3(n), f3(cost), f3(ms), f1(considered), f1(drawn),
                    f1(culled), f1(far), f1(skipped));
            table.add(String.join("\t", TAG, packName, what, sh, f3(a), f3(n), f3(cost), f3(ms), f1(considered), f1(drawn), f1(culled), f1(far), f1(skipped)));
            shot("bench_" + what + (shadows == null ? "" : "_" + shadows.toLowerCase(Locale.ROOT)));
            if (hasM808()) {
                // the guards of M80.8 (only on the code with it): far away nothing is drawn, in front all are, at the edge some are left out
                if (what.equals("far")) check(drawn == 0 && far > 0, "far: " + f1(drawn) + " critters drawn per frame at 52 blocks (render.critterRenderDistance 48)");
                if (what.equals("front") && !packActive()) check(culled == 0 && drawn >= critterCount * 0.99, "front: every critter in view drawn (" + f1(drawn) + " of " + critterCount + ", " + f1(culled) + " culled)");
                if (what.equals("edge")) check(culled > 0, "edge: no critter left out of the view test");
                if (what.equals("shadow") && "FULL".equals(sh)) check(skipped == 0, "shadow FULL: critters left out of the shadow pass");
            }
            if (tankDetail > 0) setConfig("TANK_DETAIL_DISTANCE", tankDetailBefore);
            if (shadows != null && shadowsBefore != null) setConfig("CRITTER_SHADOWS", shadowsBefore);
        });
    }

    // ------------------------------------------------------------------ sweep

    /** The camera turned past the dense tank: each step with the view test per animal on and off (pairs that must be equal). */
    private void sweep() {
        double cx = dense[0] + dense[3] / 2.0, cy = dense[1] + dense[4] / 2.0;
        then(1, () -> look(cx, cy, dense[2] - 1.6, 0F, 10F));
        then(40, () -> server(p -> p.level().getServer().tickRateManager().setFrozen(true)));
        waitReady("sweep", denseRegion);
        then(20, () -> {});
        for (int yaw = -70; yaw <= 70; yaw += 10) {
            float y = yaw;
            String name = "sweep_" + (yaw < 0 ? "m" + (-yaw) : String.valueOf(yaw));
            for (boolean on : new boolean[] {true, false}) {
                then(1, () -> {
                    setStatic(CritterRenderer.class, "cullDisabledForTest", !on);
                    look(cx, cy, dense[2] - 1.6, y, 10F);
                });
                then(12, () -> shot(name + (on ? "_on" : "_off")));
            }
        }
        then(1, () -> setStatic(CritterRenderer.class, "cullDisabledForTest", false));
        then(1, () -> server(p -> p.level().getServer().tickRateManager().setFrozen(false)));
    }

    // ------------------------------------------------------------------ pictures

    private void pictures() {
        int[] t = closeup;
        double cx = t[0] + t[3] / 2.0;
        then(1, () -> look(cx, t[1] + 1.2, t[2] - 1.0, 0F, 45F));
        then(40, () -> server(p -> p.level().getServer().tickRateManager().setFrozen(true)));
        then(20, () -> {});
        List<String> values = packActive() ? shadowValues() : List.of();
        if (values.isEmpty()) {
            view("closeup_above", cx, t[1] + 1.2, t[2] - 1.0, 0F, 45F);
            view("closeup_front", cx, t[1] + 0.4, t[2] - 0.7, 0F, 15F);
            view("wild", pool[0] + 2.0, pool[1] + 1.3, pool[2] - 0.6, 0F, 50F);
        }
        for (String v : values) {
            then(1, () -> setConfig("CRITTER_SHADOWS", enumValue("CRITTER_SHADOWS", v)));
            view("closeup_above_" + v.toLowerCase(Locale.ROOT), cx, t[1] + 1.2, t[2] - 1.0, 0F, 45F);
            view("closeup_front_" + v.toLowerCase(Locale.ROOT), cx, t[1] + 0.4, t[2] - 0.7, 0F, 15F);
            // the wild ones in the pool (entities: the packs draw them in the shadow pass) and the shadow draws over 40 frames
            then(1, () -> look(pool[0] + 2.0, pool[1] + 1.3, pool[2] - 0.6, 0F, 50F));
            double[] mark = new double[2];
            then(20, () -> {
                mark[0] = counter("shadowDrawnTotal");
                mark[1] = counter("shadowSkippedTotal");
            });
            then(40, () -> {
                double drawn = counter("shadowDrawnTotal") - mark[0], skipped = counter("shadowSkippedTotal") - mark[1];
                LOGGER.info("[smoketest] M80.8 shadow pass {} {}: {} critters drawn, {} left out over 40 ticks", packName, v, (long) drawn, (long) skipped);
                if (v.equals("NONE")) check(drawn == 0, "shadow NONE: " + (long) drawn + " critters drawn in the shadow pass");
                if (!v.equals("NONE") && drawn == 0) LOGGER.info("[smoketest] M80.8 note: {} draws no critter in its shadow pass ({}): its entity shadows are off", packName, v);
                shot("wild_" + v.toLowerCase(Locale.ROOT));
            });
        }
        then(1, () -> {
            if (shadowsBefore != null) setConfig("CRITTER_SHADOWS", shadowsBefore);
        });
        int[] d = dense;
        double dx = d[0] + d[3] / 2.0, dy = d[1] + d[4] / 2.0;
        then(1, () -> setConfig("TANK_DETAIL_DISTANCE", 96));
        view("dense_30", dx, dy + 2, d[2] - 30, 0F, 4F);
        view("dense_52", dx, dy + 4, d[2] - 52, 0F, 4F);
        then(1, () -> setConfig("TANK_DETAIL_DISTANCE", tankDetailBefore));
        then(1, () -> server(p -> p.level().getServer().tickRateManager().setFrozen(false)));
    }

    private void view(String name, double x, double eyeY, double z, float yaw, float pitch) {
        then(1, () -> look(x, eyeY, z, yaw, pitch));
        then(25, () -> shot(name));
    }

    // ------------------------------------------------------------------ the scene

    private void build(ServerPlayer p) {
        ServerLevel level = p.level();
        level.getGameRules().set(net.minecraft.world.level.gamerules.GameRules.ADVANCE_TIME, false, level.getServer());
        org.overengineer.bettacraft.gametest.framework.DevTime.set(level, 4500); // the sun at an angle: the shadows of the animals beside them
        DevClientWorldTour.clearWeather(level);
        origin = p.blockPosition().offset(-20, 0, 70);
        floor(level, origin.offset(-12, 0, -60), 40, 76);
        BlockPos dmin = origin.offset(0, 1, 0);
        TankBlockEntity dc = tank(level, p, boxBlocks(dmin, DevShowcaseM801.SX, DevShowcaseM801.SY, DevShowcaseM801.SZ), dmin, "M80.8 dense");
        String what = DevShowcaseM801.fillDense(level, dc, 80100L);
        light(level, dmin, DevShowcaseM801.SX, DevShowcaseM801.SY);
        dense = new int[] {dmin.getX(), dmin.getY(), dmin.getZ(), DevShowcaseM801.SX, DevShowcaseM801.SY, DevShowcaseM801.SZ};
        denseRegion = InteriorManager.ensureRegion(level, dc).id();
        critterCount = dc.getTank().critters().size();
        BlockPos cmin = origin.offset(-10, 1, 0);
        TankBlockEntity cc = tank(level, p, boxBlocks(cmin, 3, 1, 1), cmin, "M80.8 close-up");
        closeup = new int[] {cmin.getX(), cmin.getY(), cmin.getZ(), 3, 1, 1};
        InteriorManager.ensureRegion(level, cc);
        arrange(level, cc);
        // a pool in front of the close-up tank with wild critters (entities, no AI): their shadows with a pack
        BlockPos pmin = origin.offset(-10, 1, -4);
        pool = new int[] {pmin.getX(), pmin.getY(), pmin.getZ()};
        for (int x = 0; x < 4; x++) for (int z = 0; z < 2; z++) level.setBlockAndUpdate(pmin.offset(x, 0, z), Blocks.WATER.defaultBlockState());
        CritterSpecies[] wild = {CritterSpecies.NEOCARIDINA, CritterSpecies.AMANO_SHRIMP, CritterSpecies.DWARF_CRAYFISH, CritterSpecies.ZEBRA_NERITE,
                CritterSpecies.APPLE_SNAIL, CritterSpecies.RAMSHORN};
        for (int i = 0; i < wild.length; i++) {
            Critter k = new Critter(0, wild[i], true, CritterGenes.WILD, 0, 0, 0);
            k.age = wild[i].juvenileDays() + 2;
            var e = org.overengineer.bettacraft.entity.critter.WildCritterEntity.of(level, k.saveAnimal());
            if (e == null) continue;
            e.snapTo(pmin.getX() + 0.5 + i * 0.6, pmin.getY() + 0.02, pmin.getZ() + 0.6 + (i % 2) * 0.6, i * 50F, 0);
            e.setNoAi(true);
            e.setPersistenceRequired();
            level.addFreshEntity(e);
        }
        built = true;
        LOGGER.info("[smoketest] M80.8 scene at {}: dense tank {} region {}: {} ({} critters)", origin, dmin, denseRegion, what, critterCount);
    }

    /** One animal of every model in a line on the floor of the close-up tank and a few on the north glass. */
    private void arrange(ServerLevel level, TankBlockEntity c) {
        TankData t = c.getTank();
        t.critters().clear();
        TankTerrain terrain = TankCritters.terrain(level, t);
        double x0 = t.min().getX(), z0 = t.min().getZ();
        CritterSpecies[] line = {CritterSpecies.NEOCARIDINA, CritterSpecies.CARIDINA, CritterSpecies.AMANO_SHRIMP, CritterSpecies.DWARF_CRAYFISH, CritterSpecies.ZEBRA_NERITE,
                CritterSpecies.APPLE_SNAIL, CritterSpecies.RAMSHORN, CritterSpecies.BLADDER_SNAIL, CritterSpecies.TRUMPET_SNAIL, CritterSpecies.ASSASSIN_SNAIL,
                CritterSpecies.TURBO_SNAIL, CritterSpecies.TYLOMELANIA, CritterSpecies.HORNED_NERITE};
        for (int i = 0; i < line.length; i++) {
            place(t, terrain, line[i], line[i] == CritterSpecies.CARIDINA ? CritterGenes.pure(0, 0.6F) : CritterGenes.WILD, x0 + 0.25 + i * 0.2, z0 + 0.45, i * 37F);
        }
        for (int i = 0; i < 4; i++) {
            CritterSpecies s = i % 2 == 0 ? CritterSpecies.AMANO_SHRIMP : CritterSpecies.ZEBRA_NERITE;
            Critter k = place(t, terrain, s, CritterGenes.WILD, x0 + 0.5 + i * 0.6, z0 + org.overengineer.bettacraft.critters.CritterMovement.GLASS_INSET, i * 60F);
            k.face = Critter.GLASS_NORTH;
            k.y = t.min().getY() + 0.45 + (i % 2) * 0.15;
            k.ty = k.y;
        }
        c.markTankChanged();
    }

    private static Critter place(TankData t, TankTerrain terrain, CritterSpecies s, CritterGenes g, double x, double z, float yaw) {
        double gy = terrain.ground(x, z);
        Critter k = new Critter(t.nextCritterId(), s, true, g, x, Double.isFinite(gy) ? gy : t.min().getY() + 0.05, z);
        k.age = s.juvenileDays() + 2;
        k.yaw = yaw;
        k.idle = 1_000_000;
        k.tx = k.x;
        k.ty = k.y;
        k.tz = k.z;
        t.critters().add(k);
        return k;
    }

    private static void light(ServerLevel level, BlockPos min, int sx, int sy) {
        for (int x = 0; x < sx; x++) {
            level.setBlockAndUpdate(min.offset(x, sy, 1), ModBlocks.TANK_LIGHT.get().defaultBlockState()
                    .setValue(org.overengineer.bettacraft.equipment.TankLightBlock.AXIS, Direction.Axis.X)
                    .setValue(org.overengineer.bettacraft.equipment.TankLightBlock.NEG, x > 0).setValue(org.overengineer.bettacraft.equipment.TankLightBlock.POS, x < sx - 1));
        }
    }

    private static List<BlockPos> boxBlocks(BlockPos min, int sx, int sy, int sz) {
        List<BlockPos> out = new ArrayList<>();
        for (int y = 0; y < sy; y++) for (int z = 0; z < sz; z++) for (int x = 0; x < sx; x++) out.add(min.offset(x, y, z));
        return out;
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

    private static TankBlockEntity tank(ServerLevel level, ServerPlayer p, List<BlockPos> blocks, BlockPos min, String name) {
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
        c.getTank().setName(name);
        c.getTank().setFront(Direction.NORTH);
        c.getTank().setSignVisible(false);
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
        if (measuring && lastFrame != 0) frames.add(now - lastFrame);
        lastFrame = now;
    };

    private static double mean(List<Long> l) {
        return l.isEmpty() ? Double.NaN : l.stream().mapToLong(Long::longValue).average().orElse(0) / 1e6;
    }

    private static double median(List<Double> l) {
        if (l.isEmpty()) return Double.NaN;
        double[] s = l.stream().mapToDouble(Double::doubleValue).sorted().toArray();
        return s[s.length / 2];
    }

    /** Median of the differences a - b of the same round. */
    private static double pairedMedian(List<Double> a, List<Double> b) {
        List<Double> d = new ArrayList<>();
        for (int i = 0; i < Math.min(a.size(), b.size()); i++) d.add(a.get(i) - b.get(i));
        return median(d);
    }

    // ------------------------------------------------------------------ reflection (the scene runs on the code before M80.8 too)

    private static boolean hasM808() {
        return configField("CRITTER_SHADOWS") != null;
    }

    private static Object configField(String name) {
        try {
            return Class.forName(CLIENT_CONFIG).getField(name).get(null);
        } catch (ReflectiveOperationException e) {
            return null;
        }
    }

    private static Object configValue(String name) {
        Object v = configField(name);
        if (v == null) return null;
        try {
            return v.getClass().getMethod("get").invoke(v);
        } catch (ReflectiveOperationException e) {
            return null;
        }
    }

    private static void setConfig(String name, Object value) {
        Object v = configField(name);
        if (v == null || value == null) return;
        try {
            v.getClass().getMethod("set", Object.class).invoke(v, value);
        } catch (ReflectiveOperationException e) {
            LOGGER.warn("[smoketest] M80.8 could not set {} to {}: {}", name, value, e.toString());
        }
    }

    /** The names of the values of the enum option {@code CRITTER_SHADOWS} (empty on the code before M80.8). */
    private static List<String> shadowValues() {
        Object cur = configValue("CRITTER_SHADOWS");
        if (!(cur instanceof Enum<?> e)) return List.of();
        List<String> out = new ArrayList<>();
        for (Object c : e.getDeclaringClass().getEnumConstants()) out.add(((Enum<?>) c).name());
        return out;
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    private static Object enumValue(String field, String name) {
        Object cur = configValue(field);
        if (!(cur instanceof Enum<?> e)) return null;
        return Enum.valueOf((Class) e.getDeclaringClass(), name);
    }

    private static double counter(String field) {
        try {
            Object o = CritterRenderer.class.getField(field).get(null);
            return o instanceof Number n ? n.doubleValue() : 0;
        } catch (ReflectiveOperationException e) {
            return field.equals("shownTotal") ? CritterRenderer.drawnTotal : 0; // before M80.8 every animal considered was drawn
        }
    }

    private static void setStatic(Class<?> c, String field, Object value) {
        try {
            c.getField(field).set(null, value);
        } catch (ReflectiveOperationException e) {
            // the code before M80.8: nothing to switch
        }
    }

    private void waitReady(String what, int regionId) {
        then(1, () -> waited = 0);
        then(1, new Runnable() {
            int calm;

            @Override
            public void run() {
                boolean ready = idle(regionId);
                calm = ready ? calm + 1 : 0;
                if (calm < 20 && waited++ < 2400) {
                    steps.addFirst(new Step(1, this));
                    return;
                }
                LOGGER.info("[smoketest] M80.8 {} ready after {} ticks", what, waited);
                check(ready, what + ": the miniature is meshed");
            }
        });
    }

    private static Object region(int id) {
        try {
            return Class.forName("org.overengineer.bettacraft.client.interior.ClientInteriorCache").getMethod("get", int.class).invoke(null, id);
        } catch (ReflectiveOperationException e) {
            return null;
        }
    }

    private static boolean idle(int id) {
        Object r = region(id);
        if (r == null) return false;
        try {
            Class<?> c = r.getClass();
            java.lang.reflect.Field meshes = c.getDeclaredField("meshes"), dirty = c.getDeclaredField("dirtyCells"), pending = c.getDeclaredField("pendingJobs");
            meshes.setAccessible(true);
            dirty.setAccessible(true);
            pending.setAccessible(true);
            return !((java.util.Map<?, ?>) meshes.get(r)).isEmpty() && ((java.util.Set<?>) dirty.get(r)).isEmpty() && pending.getInt(r) == 0;
        } catch (ReflectiveOperationException e) {
            return true;
        }
    }

    // ------------------------------------------------------------------ helpers

    private void write(String prefix, String header, List<String> rows) {
        if (rows.isEmpty()) return;
        try {
            File f = new File(mc.gameDirectory, prefix + TAG + ".tsv");
            List<String> lines = new ArrayList<>();
            lines.add(header);
            lines.addAll(rows);
            Files.write(f.toPath(), lines, StandardCharsets.UTF_8);
            LOGGER.info("[smoketest] M80.8 table {}", f.getAbsolutePath());
        } catch (Exception e) {
            LOGGER.warn("[smoketest] M80.8 table: {}", e.toString());
        }
    }

    private static String f3(double d) {
        return String.format(Locale.ROOT, "%.3f", d);
    }

    private static String f1(double d) {
        return String.format(Locale.ROOT, "%.1f", d);
    }

    private String oldPack;
    private boolean oldEnabled;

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
            LOGGER.info("[smoketest] M80.8 Iris pack {} ({})", pack, enabled);
        } catch (Throwable t) {
            LOGGER.warn("[smoketest] M80.8 could not switch Iris to {}", pack, t);
        }
    }

    int problems() {
        return problems;
    }

    private void check(boolean ok, String what) {
        if (ok) return;
        problems++;
        LOGGER.error("[smoketest] M80.8 FAIL: {}", what);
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
            LOGGER.error("[smoketest] M80.8 FAIL: step threw", e);
        }
        return steps.isEmpty();
    }

    private void server(Consumer<ServerPlayer> action) {
        var server = mc.getSingleplayerServer();
        server.execute(() -> action.accept(server.getPlayerList().getPlayers().getFirst()));
    }

    private void shot(String name) {
        mc.gui.toastManager().clear();
        Screenshot.grab(mc.gameDirectory, "bettacraft_m808_" + TAG + "_" + packName + "_" + name + ".png", mc.gameRenderer.mainRenderTarget(), 1,
                c -> LOGGER.info("[smoketest] {}", c.getString()));
    }
}
