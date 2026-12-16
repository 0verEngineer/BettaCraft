package org.overengineer.bettacraft.client;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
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
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.overengineer.bettacraft.client.interior.IrisCompat;
import org.overengineer.bettacraft.client.interior.MiniatureRenderer;
import org.overengineer.bettacraft.client.render.CritterRenderer;
import org.overengineer.bettacraft.command.DevShowcaseM801;
import org.overengineer.bettacraft.critters.Critter;
import org.overengineer.bettacraft.critters.CritterGenes;
import org.overengineer.bettacraft.critters.CritterSpecies;
import org.overengineer.bettacraft.critters.TankCritters;
import org.overengineer.bettacraft.critters.TankTerrain;
import org.overengineer.bettacraft.platform.client.ClientEvents;
import org.overengineer.bettacraft.platform.client.RenderLevelStageEvent;
import org.overengineer.bettacraft.plants.PlantSpecies;
import org.overengineer.bettacraft.registry.ModBlocks;
import org.overengineer.bettacraft.tank.TankBlockEntity;
import org.overengineer.bettacraft.tank.TankData;
import org.overengineer.bettacraft.tank.TankInteractions;
import org.overengineer.bettacraft.tank.TankMultiblock;
import org.overengineer.bettacraft.tank.TankStyle;
import org.overengineer.bettacraft.tank.interior.InteriorManager;
import org.overengineer.bettacraft.tank.interior.InteriorRegion;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * M80.1 client smoke ({@code -Psmoketestm801}, NeoForge and Fabric, background window). Parts ({@code -Pm801parts=...}, default
 * {@code counts,bench,tick,pictures}):
 * <ul>
 *     <li><b>counts</b>: the dense tank ({@link DevShowcaseM801#fillDense}, like the user's): its Vallisneria blocks, the ribbons the
 *     miniature draws, the cells drawn in total and the blocks drawn more than once, its moss blocks and moss sprigs, the swaying
 *     vertices in range ({@code m801counts_<tag>.tsv}).</li>
 *     <li><b>bench</b>: at three views of the dense tank (in front of it at a player's distance, close to the glass, far away)
 *     rounds of windows: everything, without the critters, without the miniature, without both (the order rotated each round);
 *     per window the mean frame time; per view the median frame times and the costs (median of the differences in a round), the
 *     critters' render-thread time per frame and the sway's ({@code m801perf_<tag>.tsv}).</li>
 *     <li><b>tick</b>: the server tick time with four small tanks of 14 betta subadults each plus the dense tank's fish (the fish
 *     pushing each other), measured over {@code -Pm801ticks} ticks (default 600) per round; on a version with the switch
 *     {@code features.visuals.fishSpacing} three rounds each with it on and off (vanilla pushing), the order alternating.</li>
 *     <li><b>pictures</b>: a close-up tank with one animal of every critter model in a line on the floor and some on the glass, frozen
 *     (the server's ticks stopped), from 0.9 blocks and from 8, 13 and 26 blocks (the detail levels); the dense tank from the front,
 *     the side and above with and without the critters, the Vallisneria wall and the moss close up. Screenshots
 *     {@code bettacraft_m801_<tag>_<pack>_<view>.png}.</li>
 * </ul>
 * Everything of M80.1 is read by reflection, so the same scene measures the code before M80.1 ({@code -Pm801tag=before}).
 * {@code -Pm801packs=none,<pack.zip>,...} runs the parts once per shader pack (with {@code -Pshaders}).
 */
final class DevClientSmokeM801 {
    private static final Logger LOGGER = LoggerFactory.getLogger("bettacraft/smoketest");
    private static final String PARTS = System.getProperty("bettacraft.smoketest.m801parts", "counts,bench,tick,pictures");
    private static final String PACKS = System.getProperty("bettacraft.smoketest.m801packs", "");
    private static final String TAG = System.getProperty("bettacraft.smoketest.m801tag", "run");
    private static final int ROUNDS = Integer.getInteger("bettacraft.smoketest.m801rounds", 6);
    private static final int WINDOW = Integer.getInteger("bettacraft.smoketest.m801window", 40);
    private static final int TICKS = Integer.getInteger("bettacraft.smoketest.m801ticks", 600);
    private static final String STATS = "org.overengineer.bettacraft.client.interior.MiniatureStats";

    private record Step(int delay, Runnable action) {}

    private final Minecraft mc = Minecraft.getInstance();
    private final Deque<Step> steps = new ArrayDeque<>();
    private int wait, problems, waited;
    private String packName = "default";
    private BlockPos origin;
    /** The dense tank, the close-up tank (min corner, size). */
    private int[] dense, closeup;
    private int denseRegion = -1, closeRegion = -1;
    private final List<String> table = new ArrayList<>(), counts = new ArrayList<>(), ticks = new ArrayList<>();
    private volatile boolean built;

    DevClientSmokeM801() {
        LOGGER.info("[smoketest] M80.1 scene, parts {}, tag {}", PARTS, TAG);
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
        });
        if (PARTS.contains("tick")) expand(this::tickBench);
        for (String pk : PACKS.isEmpty() ? new String[] {""} : PACKS.split(",")) {
            String pack = pk.trim();
            if (!pack.isEmpty()) then(1, () -> iris(pack.equals("none") ? null : pack, !pack.equals("none")));
            then(80, () -> {
                packName = IrisCompat.shaderPackInUse() ? (pack.isEmpty() || pack.equals("none") ? "pack" : pack.replace(".zip", "")) : "none";
                LOGGER.info("[smoketest] M80.1 pack {}", packName);
            });
            if (PARTS.contains("counts")) expand(this::countsPart);
            if (PARTS.contains("bench")) expand(this::bench);
            if (PARTS.contains("pictures")) expand(this::pictures);
        }
        then(1, () -> {
            if (oldPack != null) iris(oldPack.isEmpty() ? null : oldPack, oldEnabled);
        });
        then(1, () -> {
            ClientEvents.RENDER_LEVEL.remove(frameHook);
            MiniatureRenderer.hiddenForTest = false;
            CritterRenderer.hiddenForTest = false;
            server(p -> p.level().getServer().tickRateManager().setFrozen(false));
            write("m801perf_", "tag\tpack\tview\tall_ms\tno_critters_ms\tno_miniature_ms\tnone_ms\tcritter_cost_ms\tminiature_cost_ms\tcritter_thread_ms\tcritters_per_frame\tsway_ms\tsway_vertices_in_range", table);
            write("m801counts_", "tag\tpack\tvallisneria_blocks\tribbons\tribbon_cells\tribbon_blocks\tblocks_drawn_more_than_once\textra_draws\tvallisneria_blocks_not_drawn\tmoss_blocks\tmoss_sprigs\tstatic_plant_vertices", counts);
            write("m801tick_", "tag\tcase\tfish\tticks\tmspt_mean\tmspt_median", ticks);
        });
        then(5, () -> LOGGER.info("[smoketest] M80.1 done: {} problem(s)", problems));
    }

    // ------------------------------------------------------------------ counts

    private void countsPart() {
        then(1, () -> look(dense[0] + dense[3] / 2.0, dense[1] + 1.6, dense[2] - 3.5, 0F, 10F));
        then(60, () -> {});
        waitReady("counts", denseRegion);
        then(1, () -> {
            setStatic("countPlants", true);
            clearCounts();
            markAllDirty(denseRegion);
        });
        then(20, () -> {});
        waitReady("counts rebuilt", denseRegion);
        then(1, () -> {
            setStatic("countPlants", false);
            int valli = 0;
            Object region = region(denseRegion);
            java.util.Map<Long, Integer> cells = ribbonCells();
            int notDrawn = 0;
            if (region != null) {
                int sx = intField(region, "sizeX"), sy = intField(region, "sizeY"), sz = intField(region, "sizeZ");
                for (int x = 0; x < sx; x++)
                    for (int y = 0; y < sy; y++)
                        for (int z = 0; z < sz; z++) {
                            BlockState s = blockAt(region, x, y, z);
                            if (s != null && s.getBlock() instanceof org.overengineer.bettacraft.plants.AquaticPlantBlock pb && pb.species() == PlantSpecies.VALLISNERIA
                                    && s.getValue(org.overengineer.bettacraft.plants.AquaticPlantBlock.PART) != org.overengineer.bettacraft.plants.PlantPart.CUTTING) {
                                valli++;
                                if (!cells.containsKey(BlockPos.asLong(x, y, z))) notDrawn++;
                            }
                        }
            }
            long total = 0, multi = 0, extra = 0;
            for (int n : cells.values()) {
                total += n;
                if (n > 1) {
                    multi++;
                    extra += n - 1;
                }
            }
            int ribbons = atomic("RIBBONS"), moss = atomic("MOSS_BLOCKS"), sprigs = atomic("MOSS_SPRIGS");
            double verts = stat("staticPlantVertices");
            LOGGER.info("[smoketest] M80.1 counts {}: {} Vallisneria blocks, {} ribbons over {} cells on {} blocks, {} blocks drawn more than once ({} extra draws), "
                    + "{} not drawn by a ribbon; {} moss blocks, {} moss sprigs; {} static plant vertices", packName, valli, ribbons, total, cells.size(), multi, extra,
                    notDrawn, moss, sprigs, (long) verts);
            counts.add(String.join("\t", TAG, packName, String.valueOf(valli), String.valueOf(ribbons), String.valueOf(total), String.valueOf(cells.size()),
                    String.valueOf(multi), String.valueOf(extra), String.valueOf(notDrawn), String.valueOf(moss), String.valueOf(sprigs), String.valueOf((long) verts)));
        });
    }

    // ------------------------------------------------------------------ bench

    private static final String[] VARIANTS = {"all", "nocrit", "nomini", "none"};

    private void bench() {
        double cx = dense[0] + dense[3] / 2.0, cy = dense[1] + dense[4] / 2.0;
        stretch("front", cx, cy + 0.4, dense[2] - 4.5, 0F, 8F);
        stretch("close", cx - 1.0, cy, dense[2] - 1.3, 10F, 12F);
        stretch("far", cx, cy + 3, dense[2] - 18, 0F, 10F);
    }

    private void stretch(String what, double x, double eyeY, double z, float yaw, float pitch) {
        then(1, () -> look(x, eyeY, z, yaw, pitch));
        then(60, () -> {});
        waitReady(what, denseRegion);
        then(40, () -> {});
        Map<String, List<Double>> res = new LinkedHashMap<>();
        for (String v : VARIANTS) res.put(v, new ArrayList<>());
        double[] crit = new double[3];
        double[] sway = new double[3];
        for (int round = 0; round < ROUNDS; round++) {
            for (int k = 0; k < VARIANTS.length; k++) {
                String v = VARIANTS[(k + round) % VARIANTS.length];
                double[] mark = new double[4];
                then(1, () -> apply(v));
                then(6, () -> {
                    frames.clear();
                    mark[0] = CritterRenderer.nanosTotal;
                    mark[1] = CritterRenderer.drawnTotal;
                    mark[2] = stat("swayWorkNanosTotal");
                    mark[3] = stat("swayFrames");
                    measuring = true;
                });
                then(WINDOW, () -> {
                    measuring = false;
                    res.get(v).add(mean(frames));
                    if (v.equals("all")) {
                        crit[0] += CritterRenderer.nanosTotal - mark[0];
                        crit[1] += CritterRenderer.drawnTotal - mark[1];
                        crit[2] += frames.size();
                        sway[0] += stat("swayWorkNanosTotal") - mark[2];
                        sway[1] += stat("swayFrames") - mark[3];
                        sway[2] = Math.max(sway[2], stat("swayVerticesInRange"));
                    }
                });
            }
        }
        then(1, () -> {
            apply("all");
            double all = median(res.get("all")), nocrit = median(res.get("nocrit")), nomini = median(res.get("nomini")), none = median(res.get("none"));
            double critCost = pairedMedian(res.get("all"), res.get("nocrit")), miniCost = pairedMedian(res.get("all"), res.get("nomini"));
            double critMs = crit[2] == 0 ? Double.NaN : crit[0] / crit[2] / 1e6, perFrame = crit[2] == 0 ? Double.NaN : crit[1] / crit[2];
            double swayMs = sway[1] == 0 ? 0 : sway[0] / sway[1] / 1e6;
            LOGGER.info("[smoketest] M80.1 bench {} {}: frame {} ms (no critters {}, no miniature {}, none {}); critters cost {} ms, render thread {} ms for {} per frame; "
                            + "miniature cost {} ms; sway {} ms/frame, {} vertices in range", packName, what, f3(all), f3(nocrit), f3(nomini), f3(none), f3(critCost), f3(critMs),
                    f3(perFrame), f3(miniCost), f3(swayMs), (long) sway[2]);
            table.add(String.join("\t", TAG, packName, what, f3(all), f3(nocrit), f3(nomini), f3(none), f3(critCost), f3(miniCost), f3(critMs), f3(perFrame), f3(swayMs),
                    String.valueOf((long) sway[2])));
            shot("bench_" + what);
        });
    }

    private static void apply(String v) {
        CritterRenderer.hiddenForTest = v.equals("nocrit") || v.equals("none");
        MiniatureRenderer.hiddenForTest = v.equals("nomini") || v.equals("none");
    }

    // ------------------------------------------------------------------ tick

    /** The server tick time with the crowded betta tanks; with the M80.1 switch also once with vanilla pushing. */
    private void tickBench() {
        boolean hasSwitch = featureSwitch() != null;
        then(200, () -> {}); // warm-up
        if (!hasSwitch) {
            tickRun("default");
            return;
        }
        // three rounds, the order alternating (the machine's load drifts): the switch on, then off, then off, then on ...
        for (int round = 0; round < 3; round++) {
            for (int k = 0; k < 2; k++) {
                boolean on = (round + k) % 2 == 0;
                then(1, () -> server(p -> setFeature(on)));
                tickRun(on ? "default" : "vanilla_push");
            }
        }
        then(1, () -> server(p -> setFeature(true)));
    }

    private void tickRun(String what) {
        long[] sum = new long[1];
        List<Long> samples = new ArrayList<>();
        int[] fish = new int[1];
        then(100, () -> server(p -> {
            fish[0] = p.level().getEntitiesOfClass(org.overengineer.bettacraft.entity.betta.BettaEntity.class, new net.minecraft.world.phys.AABB(origin).inflate(64)).size()
                    + p.level().getEntitiesOfClass(org.overengineer.bettacraft.entity.tankmate.TankmateEntity.class, new net.minecraft.world.phys.AABB(origin).inflate(64)).size();
        }));
        for (int i = 0; i < TICKS / 100; i++) {
            then(100, () -> {
                var s = mc.getSingleplayerServer();
                if (s != null) samples.add(s.getAverageTickTimeNanos());
            });
        }
        then(1, () -> {
            double mean = samples.stream().mapToLong(Long::longValue).average().orElse(Double.NaN) / 1e6;
            double med = samples.isEmpty() ? Double.NaN : samples.stream().mapToLong(Long::longValue).sorted().toArray()[samples.size() / 2] / 1e6;
            LOGGER.info("[smoketest] M80.1 tick {}: {} fish, mean {} ms, median {} ms over {} ticks", what, fish[0], f3(mean), f3(med), samples.size() * 100);
            ticks.add(String.join("\t", TAG, what, String.valueOf(fish[0]), String.valueOf(samples.size() * 100), f3(mean), f3(med)));
        });
    }

    /** The M80.1 feature constant of the fish spacing, or null on a version without it. */
    private static Object featureSwitch() {
        try {
            Class<?> f = Class.forName("org.overengineer.bettacraft.config.Feature");
            return f.getField("FISH_SPACING").get(null);
        } catch (ReflectiveOperationException e) {
            return null;
        }
    }

    private static void setFeature(boolean on) {
        Object f = featureSwitch();
        if (f == null) return;
        try {
            Class.forName("org.overengineer.bettacraft.config.Features").getMethod("set", Class.forName("org.overengineer.bettacraft.config.Feature"), boolean.class)
                    .invoke(null, f, on);
        } catch (ReflectiveOperationException e) {
            LOGGER.warn("[smoketest] M80.1 could not switch the fish spacing: {}", e.toString());
        }
    }

    // ------------------------------------------------------------------ pictures

    private void pictures() {
        int[] t = closeup;
        // the close-up tank: the animals stand still (the server's ticks frozen once they are placed)
        then(1, () -> look(t[0] + t[3] / 2.0, t[1] + 0.35, t[2] - 0.9, 0F, 12F));
        then(40, () -> server(p -> p.level().getServer().tickRateManager().setFrozen(true)));
        then(20, () -> {});
        double cx = t[0] + t[3] / 2.0;
        view("critters_close", cx - 0.5, t[1] + 0.3, t[2] - 0.55, 0F, 18F);
        view("critters_close_right", cx + 0.5, t[1] + 0.3, t[2] - 0.55, 0F, 18F);
        view("critters_glass", cx, t[1] + 0.5, t[2] - 0.35, 0F, 0F);
        view("critters_08", cx, t[1] + 1.2, t[2] - 8, 0F, 6F);
        view("critters_13", cx, t[1] + 1.5, t[2] - 13, 0F, 5F);
        view("critters_26", cx, t[1] + 2.5, t[2] - 26, 0F, 4F);
        // the dense tank
        int[] d = dense;
        double dx = d[0] + d[3] / 2.0, dy = d[1] + d[4] / 2.0;
        then(1, () -> look(dx, dy + 0.4, d[2] - 4.5, 0F, 8F));
        then(60, () -> {});
        waitReady("pictures", denseRegion);
        for (boolean crit : new boolean[] {true, false}) {
            String sfx = crit ? "" : "_nocrit";
            then(1, () -> CritterRenderer.hiddenForTest = !crit);
            view("dense_front" + sfx, dx, dy + 0.4, d[2] - 4.5, 0F, 8F);
            view("dense_side" + sfx, d[0] - 3.5, dy + 0.6, d[2] + d[5] / 2.0, -90F, 8F);
            view("dense_above" + sfx, dx, d[1] + d[4] + 3, d[2] + d[5] / 2.0 - 2.5, 0F, 55F);
            view("dense_valli" + sfx, dx, dy + 0.5, d[2] - 1.6, 0F, 5F);
            view("dense_moss" + sfx, d[0] + d[3] / 6.0, d[1] + 0.8, d[2] - 0.9, 0F, 25F);
        }
        then(1, () -> CritterRenderer.hiddenForTest = false);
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
        org.overengineer.bettacraft.gametest.framework.DevTime.set(level, 6000);
        DevClientWorldTour.clearWeather(level);
        origin = p.blockPosition().offset(-20, 0, 50);
        floor(level, origin.offset(-12, 0, -30), 60, 60);
        // the dense tank
        BlockPos dmin = origin.offset(0, 1, 0);
        TankBlockEntity dc = tank(level, p, boxBlocks(dmin, DevShowcaseM801.SX, DevShowcaseM801.SY, DevShowcaseM801.SZ), dmin, "M80.1 dense");
        String what = DevShowcaseM801.fillDense(level, dc, 80100L);
        light(level, dmin, DevShowcaseM801.SX, DevShowcaseM801.SY);
        dense = new int[] {dmin.getX(), dmin.getY(), dmin.getZ(), DevShowcaseM801.SX, DevShowcaseM801.SY, DevShowcaseM801.SZ};
        denseRegion = InteriorManager.ensureRegion(level, dc).id();
        // four small tanks full of betta subadults (behind the dense tank, out of its views)
        int bettas = 0;
        for (int i = 0; i < 4; i++) {
            BlockPos bmin = origin.offset(i * 5, 1, 12);
            TankBlockEntity bc = tank(level, p, boxBlocks(bmin, 3, 2, 2), bmin, "M80.1 bettas " + i);
            bettas += DevShowcaseM801.fillBettas(level, bc, 14, 80110L + i * 20);
        }
        // the close-up tank: every critter model, still
        BlockPos cmin = origin.offset(-10, 1, 0);
        TankBlockEntity cc = tank(level, p, boxBlocks(cmin, 3, 1, 1), cmin, "M80.1 close-up");
        light(level, cmin, 3, 1);
        closeup = new int[] {cmin.getX(), cmin.getY(), cmin.getZ(), 3, 1, 1};
        closeRegion = InteriorManager.ensureRegion(level, cc).id();
        arrange(level, cc);
        built = true;
        LOGGER.info("[smoketest] M80.1 scene at {}: dense tank {} region {}: {}; {} betta subadults in four tanks", origin, dmin, denseRegion, what, bettas);
    }

    /** One animal of every model in a line on the floor of the close-up tank, a few on the north glass, a berried, a dead and a bee shrimp. */
    private void arrange(ServerLevel level, TankBlockEntity c) {
        TankData t = c.getTank();
        t.critters().clear();
        TankTerrain terrain = TankCritters.terrain(level, t);
        double x0 = t.min().getX(), z0 = t.min().getZ();
        CritterSpecies[] line = {CritterSpecies.NEOCARIDINA, CritterSpecies.CARIDINA, CritterSpecies.AMANO_SHRIMP, CritterSpecies.DWARF_CRAYFISH, CritterSpecies.ZEBRA_NERITE,
                CritterSpecies.APPLE_SNAIL, CritterSpecies.RAMSHORN, CritterSpecies.BLADDER_SNAIL, CritterSpecies.TRUMPET_SNAIL, CritterSpecies.ASSASSIN_SNAIL,
                CritterSpecies.TURBO_SNAIL, CritterSpecies.TYLOMELANIA, CritterSpecies.HORNED_NERITE};
        for (int i = 0; i < line.length; i++) {
            Critter k = place(t, terrain, line[i], line[i] == CritterSpecies.CARIDINA ? CritterGenes.pure(0, 0.6F) : CritterGenes.WILD, x0 + 0.25 + i * 0.2, z0 + 0.35, i * 37F);
            if (i == 0) k.eggs = 0.5; // a berried female
        }
        Critter deadOne = place(t, terrain, CritterSpecies.NEOCARIDINA, CritterGenes.WILD, x0 + 2.75, z0 + 0.3, 30F);
        deadOne.dead = 0;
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
                for (int y = 1; y < 10; y++) {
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

    // ------------------------------------------------------------------ reflection (the scene runs on the code before M80.1 too)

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
                LOGGER.info("[smoketest] M80.1 {} ready after {} ticks", what, waited);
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
            return !((Map<?, ?>) meshes.get(r)).isEmpty() && ((java.util.Set<?>) dirty.get(r)).isEmpty() && pending.getInt(r) == 0;
        } catch (ReflectiveOperationException e) {
            return true;
        }
    }

    private static void markAllDirty(int id) {
        Object r = region(id);
        if (r == null) return;
        try {
            java.lang.reflect.Method m = r.getClass().getDeclaredMethod("markAllDirty");
            m.setAccessible(true);
            m.invoke(r);
        } catch (ReflectiveOperationException e) {
            LOGGER.warn("[smoketest] M80.1 markAllDirty: {}", e.toString());
        }
    }

    private static int intField(Object o, String name) {
        try {
            java.lang.reflect.Field f = o.getClass().getDeclaredField(name);
            f.setAccessible(true);
            return f.getInt(o);
        } catch (ReflectiveOperationException e) {
            return 0;
        }
    }

    private static BlockState blockAt(Object region, int x, int y, int z) {
        try {
            return (BlockState) region.getClass().getMethod("get", int.class, int.class, int.class).invoke(region, x, y, z);
        } catch (ReflectiveOperationException e) {
            return null;
        }
    }

    private static double stat(String field) {
        try {
            Object o = Class.forName(STATS).getField(field).get(null);
            return o instanceof Number n ? n.doubleValue() : Double.NaN;
        } catch (ReflectiveOperationException e) {
            return Double.NaN;
        }
    }

    private static int atomic(String field) {
        try {
            Object o = Class.forName(STATS).getField(field).get(null);
            return o instanceof java.util.concurrent.atomic.AtomicInteger a ? a.get() : -1;
        } catch (ReflectiveOperationException e) {
            return -1;
        }
    }

    private static void setStatic(String field, Object value) {
        try {
            Class.forName(STATS).getField(field).set(null, value);
        } catch (ReflectiveOperationException e) {
            LOGGER.warn("[smoketest] M80.1 no {} in this version", field);
        }
    }

    private static void clearCounts() {
        try {
            Class<?> s = Class.forName(STATS);
            Object cells = s.getField("RIBBON_CELLS").get(null);
            synchronized (cells) {
                ((Map<?, ?>) cells).clear();
            }
            for (String f : new String[] {"RIBBONS", "MOSS_SPRIGS", "MOSS_BLOCKS"}) ((java.util.concurrent.atomic.AtomicInteger) s.getField(f).get(null)).set(0);
        } catch (ReflectiveOperationException e) {
            LOGGER.warn("[smoketest] M80.1 counters: {}", e.toString());
        }
    }

    @SuppressWarnings("unchecked")
    private static Map<Long, Integer> ribbonCells() {
        try {
            Object cells = Class.forName(STATS).getField("RIBBON_CELLS").get(null);
            synchronized (cells) {
                return new java.util.HashMap<>((Map<Long, Integer>) cells);
            }
        } catch (ReflectiveOperationException e) {
            return Map.of();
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
            LOGGER.info("[smoketest] M80.1 table {}", f.getAbsolutePath());
        } catch (Exception e) {
            LOGGER.warn("[smoketest] M80.1 table: {}", e.toString());
        }
    }

    private static String f3(double d) {
        return String.format(Locale.ROOT, "%.3f", d);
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
            LOGGER.info("[smoketest] M80.1 Iris pack {} ({})", pack, enabled);
        } catch (Throwable t) {
            LOGGER.warn("[smoketest] M80.1 could not switch Iris to {}", pack, t);
        }
    }

    int problems() {
        return problems;
    }

    private void check(boolean ok, String what) {
        if (ok) return;
        problems++;
        LOGGER.error("[smoketest] M80.1 FAIL: {}", what);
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
            LOGGER.error("[smoketest] M80.1 FAIL: step threw", e);
        }
        return steps.isEmpty();
    }

    private void server(Consumer<ServerPlayer> action) {
        var server = mc.getSingleplayerServer();
        server.execute(() -> action.accept(server.getPlayerList().getPlayers().getFirst()));
    }

    private void shot(String name) {
        mc.gui.toastManager().clear();
        Screenshot.grab(mc.gameDirectory, "bettacraft_m801_" + TAG + "_" + packName + "_" + name + ".png", mc.gameRenderer.mainRenderTarget(), 1,
                c -> LOGGER.info("[smoketest] {}", c.getString()));
    }
}
