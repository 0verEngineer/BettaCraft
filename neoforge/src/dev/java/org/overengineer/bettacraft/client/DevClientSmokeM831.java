package org.overengineer.bettacraft.client;

import java.io.File;
import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.StandardOpenOption;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.Property;
import net.minecraft.world.phys.AABB;
import org.overengineer.bettacraft.client.interior.IrisCompat;
import org.overengineer.bettacraft.client.render.OcclusionCull;
import org.overengineer.bettacraft.command.DevShowcaseM801;
import org.overengineer.bettacraft.platform.client.ClientEvents;
import org.overengineer.bettacraft.platform.client.RenderLevelStageEvent;
import org.overengineer.bettacraft.tank.TankBlockEntity;
import org.overengineer.bettacraft.tank.TankMultiblock;

/**
 * M83.1: the parts of {@code -Psmoketestm83} that check and measure the cheaper occlusion test ({@link OcclusionCull}); run by
 * {@link DevClientSmokeM83} (its scene, helpers and options).
 * <ul>
 *     <li>{@code multi}: 16 tanks (3 x 2 x 2 up to 12 x 5 x 5) 10 to 80 blocks in front of a camera that moves sideways: free ones,
 *     a wall over a part, a wall at the glass or two blocks before it, a room around it, a mound halfway. Per mode (on / off): the
 *     tests, block lookups, kept answers and the time of the test per frame and its share of the frame. Guards: a free or partly
 *     covered tank is never hidden, a walled or roomed one is hidden in nearly every frame (with the test on).</li>
 *     <li>{@code sweep}: the camera walks in steps of 0.2 blocks (less than the quarter block a hidden answer is kept for) past the
 *     corner of a wall that hides a still tank; per step a picture
 *     with the test on (right after the step) and off: they must match (the tank never appears late).</li>
 *     <li>{@code breakwall}: a block of the wall in front of the hidden tank is broken: the tank is drawn at the latest one tick after
 *     the client has the change.</li>
 *     <li>{@code pondswim}: the pond's bettas swim (not frozen): the tests of animal boxes per fish and tick (they keep their answer
 *     while they swim within their margin).</li>
 *     <li>{@code travel} (with Create, {@code -Pcreate}): a tank on a turning bearing behind a wall is asked every frame and never
 *     tested or skipped.</li>
 * </ul>
 * Writes {@code run/m831_<tag>.tsv} (appends); the counters that only M83.1 has are read by reflection (NaN on M83), so the same
 * part runs on an M83 build for the before / after measurement.
 */
final class DevClientSmokeM831 {
    private final DevClientSmokeM83 h;
    private final Minecraft mc = Minecraft.getInstance();
    private final List<String> rows = new ArrayList<>();
    /** The frame hook of the current part (null: none). */
    private Consumer<RenderLevelStageEvent> hook;

    DevClientSmokeM831(DevClientSmokeM83 h) {
        this.h = h;
    }

    /** Plans one part (called while the M83 smoke expands its parts). */
    void part(String which) {
        switch (which) {
            case "multi" -> multi();
            case "sweep" -> sweep();
            case "breakwall" -> breakWall();
            case "pondswim" -> pondSwim();
            case "travel" -> travel();
            default -> {
            }
        }
    }

    /** The end of the smoke: the frame hook off, the table written. */
    void end() {
        setHook(null);
        if (rows.isEmpty()) return;
        try {
            File f = new File(mc.gameDirectory, "m831_" + DevClientSmokeM83.TAG + ".tsv");
            List<String> lines = new ArrayList<>();
            if (!f.exists()) lines.add("tag\tloader\tpack\tpart\tmode\tkey\tvalue");
            lines.addAll(rows);
            Files.write(f.toPath(), lines, StandardCharsets.UTF_8, StandardOpenOption.CREATE, StandardOpenOption.APPEND);
            DevClientSmokeM83.LOGGER.info("[smoketest] M83.1 table {}", f.getAbsolutePath());
        } catch (Exception e) {
            DevClientSmokeM83.LOGGER.warn("[smoketest] M83.1 table: {}", e.toString());
        }
    }

    private void row(String part, String mode, String key, String value) {
        rows.add(String.join("\t", DevClientSmokeM83.TAG, h.loader, IrisCompat.shaderPackInUse() ? "pack" : "none", part, mode, key, value));
    }

    private void setHook(Consumer<RenderLevelStageEvent> next) {
        if (hook != null) ClientEvents.RENDER_LEVEL.remove(hook);
        hook = next;
        if (next != null) ClientEvents.RENDER_LEVEL.add(next);
    }

    private static boolean mainFrame(RenderLevelStageEvent e) {
        return e.getStage() == RenderLevelStageEvent.Stage.AFTER_LEVEL && !IrisCompat.renderingShadowPass();
    }

    // ------------------------------------------------------------------ counters (by reflection: M83 lacks the M83.1 ones)

    /** Every public static long counter of {@link OcclusionCull}. */
    private static Map<String, Long> counters() {
        Map<String, Long> m = new LinkedHashMap<>();
        for (Field f : OcclusionCull.class.getFields()) {
            if (!Modifier.isStatic(f.getModifiers()) || f.getType() != long.class) continue;
            try {
                m.put(f.getName(), f.getLong(null));
            } catch (IllegalAccessException e) {
                // left out
            }
        }
        return m;
    }

    private static void restore(Map<String, Long> m) {
        m.forEach((k, v) -> {
            try {
                OcclusionCull.class.getField(k).setLong(null, v);
            } catch (ReflectiveOperationException e) {
                // left as it is
            }
        });
    }

    /** The cached answer for a tank without counting it (the guards' question must not show in the measurement). */
    private static boolean quietHidden(TankBlockEntity be) {
        Map<String, Long> before = counters();
        try {
            return OcclusionCull.tankHidden(be);
        } finally {
            restore(before);
        }
    }

    private static double delta(Map<String, Long> a, Map<String, Long> b, String k) {
        Long x = a.get(k), y = b.get(k);
        return x == null || y == null ? Double.NaN : y - x;
    }

    // ------------------------------------------------------------------ multi: many tanks, a moving camera

    private enum Kind { FREE, PART, WALL0, WALL2, ROOM, MOUND }

    /** One tank of the field: offset from the camera's foot (x across, z ahead), size, what stands around it. */
    private record Spot(int dx, int dz, int sx, int sy, int sz, Kind kind) {}

    /**
     * The field: the visible tanks on the right (nothing opaque between them and the camera on its whole path; tanks are glass), the
     * hidden ones on the left (their walls, rooms and mounds hide nothing of the right half).
     */
    private static final Spot[] FIELD = {
            new Spot(0, 10, 3, 2, 2, Kind.FREE), new Spot(24, 22, 6, 3, 3, Kind.PART), new Spot(6, 34, 12, 5, 5, Kind.FREE),
            new Spot(12, 52, 6, 3, 3, Kind.FREE), new Spot(20, 70, 8, 4, 4, Kind.FREE),
            new Spot(-10, 12, 4, 2, 3, Kind.WALL0), new Spot(-16, 18, 6, 3, 3, Kind.ROOM), new Spot(-12, 26, 4, 2, 3, Kind.WALL2),
            new Spot(-22, 32, 8, 4, 4, Kind.WALL0), new Spot(-14, 42, 12, 5, 5, Kind.ROOM), new Spot(-30, 46, 6, 3, 3, Kind.MOUND),
            new Spot(-30, 58, 12, 5, 5, Kind.WALL0), new Spot(-20, 64, 8, 4, 4, Kind.MOUND), new Spot(-34, 68, 4, 2, 3, Kind.ROOM),
            new Spot(-16, 76, 12, 5, 5, Kind.WALL2), new Spot(-36, 82, 12, 5, 5, Kind.ROOM)};

    private BlockPos fieldFoot;
    private final List<BlockPos> fieldControllers = new ArrayList<>();
    private volatile boolean fieldBuilt;

    private void multi() {
        h.then(1, () -> h.server(p -> buildField(p.serverLevel(), p)));
        waitFlag(() -> fieldBuilt, "the tank field");
        h.then(1, () -> {
            h.occlusion(true);
            fieldTeleport(0);
        });
        h.then(200, () -> {}); // chunks, interiors, miniatures
        for (String mode : new String[] {"on", "off"}) measureField(mode);
    }

    /** The field of {@link #FIELD} in front of the camera foot (40 blocks south of the scene, the camera looks south, +z). */
    private void buildField(ServerLevel level, net.minecraft.server.level.ServerPlayer p) {
        BlockPos o = h.origin;
        fieldFoot = o.offset(0, 0, 32);
        DevClientSmokeM83.floor(level, fieldFoot.offset(-60, 0, -4), 120, 96);
        BlockState stone = Blocks.STONE_BRICKS.defaultBlockState(), dirt = Blocks.DIRT.defaultBlockState();
        fieldControllers.clear();
        int n = 0;
        for (Spot s : FIELD) {
            BlockPos min = fieldFoot.offset(s.dx() - s.sx() / 2, 1, s.dz());
            List<BlockPos> blocks = new ArrayList<>();
            for (int y = 0; y < s.sy(); y++) for (int z = 0; z < s.sz(); z++) for (int x = 0; x < s.sx(); x++) blocks.add(min.offset(x, y, z));
            TankBlockEntity c = DevClientSmokeM83.tank(level, p, blocks, min);
            c.getTank().setName("M83.1 " + s.kind() + " " + s.sx() + "x" + s.sy() + "x" + s.sz());
            n += DevShowcaseM801.fillBettas(level, c, 3, 8310L + fieldControllers.size());
            fieldControllers.add(c.getBlockPos());
            int x0 = min.getX(), y0 = min.getY(), z0 = min.getZ(), x1 = x0 + s.sx() - 1, y1 = y0 + s.sy() - 1, z1 = z0 + s.sz() - 1;
            switch (s.kind()) {
                case WALL0, WALL2 -> {
                    int z = z0 - (s.kind() == Kind.WALL0 ? 1 : 3);
                    fill(level, x0 - 4, y0 - 1, z, x1 + 4, y1 + 3, z, stone);
                }
                case PART -> fill(level, x0 - 2, y0 - 1, z0 - 1, x0 + s.sx() / 2 - 1, y1 + 2, z0 - 1, stone);
                case ROOM -> {
                    // a room one block around the tank, with a roof (the camera may look at its top)
                    for (int x = x0 - 2; x <= x1 + 2; x++)
                        for (int y = y0 - 1; y <= y1 + 2; y++)
                            for (int z = z0 - 2; z <= z1 + 2; z++) {
                                boolean shell = x == x0 - 2 || x == x1 + 2 || y == y1 + 2 || z == z0 - 2 || z == z1 + 2;
                                if (shell) level.setBlock(new BlockPos(x, y, z), stone, Block.UPDATE_CLIENTS);
                            }
                }
                case MOUND -> {
                    // a mound of dirt halfway between the camera and the tank (the walk meets it in the middle)
                    int zm = fieldFoot.getZ() + s.dz() / 2;
                    int xm = fieldFoot.getX() + s.dx() / 2;
                    int half = s.sx() / 2 + 3;
                    fill(level, xm - half, y0 - 1, zm, xm + half, y1 + 4, zm + 1, dirt);
                }
                default -> {
                }
            }
        }
        // the animals of the field stand still (steady pictures and a repeatable measurement)
        for (BlockPos c : fieldControllers) {
            if (!(level.getBlockEntity(c) instanceof TankBlockEntity be) || be.getTank() == null) continue;
            AABB box = new AABB(be.getTank().min().getX(), be.getTank().min().getY(), be.getTank().min().getZ(), be.getTank().max().getX() + 1,
                    be.getTank().max().getY() + 1, be.getTank().max().getZ() + 1).inflate(0.5);
            for (Mob m : level.getEntitiesOfClass(Mob.class, box)) SmokeFreeze.freeze(m, true);
        }
        fieldBuilt = true;
        DevClientSmokeM83.LOGGER.info("[smoketest] M83.1 field: {} tanks in front of {}, {} bettas", FIELD.length, fieldFoot, n);
    }

    private static void fill(ServerLevel level, int x0, int y0, int z0, int x1, int y1, int z1, BlockState s) {
        for (int x = x0; x <= x1; x++) for (int y = y0; y <= y1; y++) for (int z = z0; z <= z1; z++) level.setBlock(new BlockPos(x, y, z), s, Block.UPDATE_CLIENTS);
    }

    /**
     * The camera of the field at a sideways offset by the server (a jump: the server refuses a client moving that far and puts the
     * player back); the small steps after it are the client's own ({@link #fieldCamera}).
     */
    private void fieldTeleport(double dx) {
        if (fieldFoot == null) return;
        h.look(fieldFoot.getX() + 0.5 + dx, fieldFoot.getY() + 1 + 2.4, fieldFoot.getZ() + 0.5, 0F, 4F);
    }

    /** The camera of the field at a sideways offset (blocks), looking south (+z) a little down: a small step of the client. */
    private void fieldCamera(double dx) {
        if (mc.player == null || fieldFoot == null) return;
        double eye = fieldFoot.getY() + 1 + 2.4;
        mc.player.setPos(fieldFoot.getX() + 0.5 + dx, eye - mc.player.getEyeHeight(), fieldFoot.getZ() + 0.5);
        mc.player.setYRot(0F);
        mc.player.setXRot(4F);
    }

    // the field's measurement
    private Map<String, Long> fieldA;
    private long fieldNs, fieldFrames, fieldT0, fieldTick0;
    private long lastFrameNs;
    private int[] fieldHiddenFrames, fieldSeenFrames;

    private void measureField(String mode) {
        int hold = DevClientSmokeM83.HOLD;
        h.then(1, () -> {
            h.occlusion(mode.equals("on"));
            fieldTeleport(-6);
        });
        h.then(40, () -> {
            h.shot("multi", mode);
            fieldHiddenFrames = new int[FIELD.length];
            fieldSeenFrames = new int[FIELD.length];
            fieldNs = fieldFrames = 0;
            lastFrameNs = 0;
            fieldA = counters();
            fieldT0 = System.nanoTime();
            fieldTick0 = mc.level.getGameTime();
            setHook(e -> {
                if (!mainFrame(e)) return;
                long now = System.nanoTime();
                if (lastFrameNs != 0) {
                    fieldNs += now - lastFrameNs;
                    fieldFrames++;
                }
                lastFrameNs = now;
                for (int i = 0; i < fieldControllers.size(); i++) {
                    if (!(mc.level.getBlockEntity(fieldControllers.get(i)) instanceof TankBlockEntity be)) continue;
                    fieldSeenFrames[i]++;
                    if (quietHidden(be)) fieldHiddenFrames[i]++;
                }
            });
        });
        // sideways at 0.1 blocks per tick, there and back (as walking past a base)
        for (int i = 0; i < hold; i++) {
            int k = i;
            h.then(1, () -> fieldCamera(-6 + 12.0 * triangle(k, hold)));
        }
        h.then(1, () -> {
            setHook(null);
            Map<String, Long> b = counters();
            double frames = Math.max(1, fieldFrames), ticks = Math.max(1, mc.level.getGameTime() - fieldTick0);
            double testMs = delta(fieldA, b, "nanos") / 1e6 / frames, frameMs = fieldNs / 1e6 / frames;
            double share = fieldNs == 0 ? Double.NaN : 100.0 * delta(fieldA, b, "nanos") / fieldNs;
            String[] keys = {"tests", "rays", "steps", "lookups", "sectionMisses", "cacheHits", "pointLists", "entityTests", "animalTests", "indexBuilds"};
            StringBuilder sb = new StringBuilder();
            for (String k : keys) {
                double v = delta(fieldA, b, k) / frames;
                sb.append(k).append(' ').append(DevClientSmokeM83.f2(v)).append(", ");
                row("multi", mode, k + "_per_frame", DevClientSmokeM83.f3(v));
            }
            row("multi", mode, "frames", String.valueOf(fieldFrames));
            row("multi", mode, "ticks", DevClientSmokeM83.f1(ticks));
            row("multi", mode, "frame_ms", DevClientSmokeM83.f3(frameMs));
            row("multi", mode, "test_ms_per_frame", String.format(java.util.Locale.ROOT, "%.5f", testMs));
            row("multi", mode, "test_share_percent", String.format(java.util.Locale.ROOT, "%.4f", share));
            DevClientSmokeM83.LOGGER.info("[smoketest] M83.1 multi {}: {} frames, frame {} ms, the test {} ms per frame = {} % of the frame; per frame: {}",
                    mode, fieldFrames, DevClientSmokeM83.f3(frameMs), String.format(java.util.Locale.ROOT, "%.5f", testMs),
                    String.format(java.util.Locale.ROOT, "%.4f", share), sb);
            for (int i = 0; i < FIELD.length && i < fieldControllers.size(); i++) {
                Spot s = FIELD[i];
                double hidden = fieldSeenFrames[i] == 0 ? Double.NaN : (double) fieldHiddenFrames[i] / fieldSeenFrames[i];
                String name = s.kind() + " " + s.sx() + "x" + s.sy() + "x" + s.sz() + " at " + s.dz();
                row("multi", mode, "hidden_share " + name, DevClientSmokeM83.f3(hidden));
                DevClientSmokeM83.LOGGER.info("[smoketest] M83.1 multi {}: {} hidden in {} of {} frames", mode, name, DevClientSmokeM83.f2(hidden), fieldSeenFrames[i]);
                h.check(fieldSeenFrames[i] > 0, "multi " + mode + ": " + name + " never asked (no controller on the client)");
                if (mode.equals("off")) {
                    h.check(fieldHiddenFrames[i] == 0, "multi off: " + name + " hidden with the test off");
                    continue;
                }
                switch (s.kind()) {
                    case FREE, PART -> h.check(fieldHiddenFrames[i] == 0, "multi: the visible " + name + " was hidden in " + fieldHiddenFrames[i] + " frames");
                    case WALL0, WALL2, ROOM -> h.check(hidden > 0.98, "multi: the walled " + name + " was hidden in only " + DevClientSmokeM83.f2(hidden) + " of the frames");
                    default -> {
                    } // the mound: hidden unless a test ran out of its budget (reported)
                }
            }
        });
        h.then(20, () -> {});
    }

    /** 0 to 1 and back over n steps. */
    private static double triangle(int i, int n) {
        double t = (double) i / Math.max(1, n - 1) * 2;
        return t <= 1 ? t : 2 - t;
    }

    // ------------------------------------------------------------------ sweep and breakwall: one still tank behind a wall

    /** The still tank (4 x 3 x 3, water, no animals) of sweep and breakwall, west of the dense tank. */
    private BlockPos stillMin, stillController;
    private volatile boolean stillBuilt;
    private static final int STILL_DX = -30, STILL_DZ = -40;

    private void buildStill() {
        h.then(1, () -> h.server(p -> {
            ServerLevel level = p.serverLevel();
            stillMin = h.origin.offset(STILL_DX, 1, STILL_DZ);
            List<BlockPos> blocks = new ArrayList<>();
            for (int y = 0; y < 3; y++) for (int z = 0; z < 3; z++) for (int x = 0; x < 4; x++) blocks.add(stillMin.offset(x, y, z));
            if (!(level.getBlockEntity(stillMin) instanceof TankBlockEntity)) {
                TankBlockEntity c = DevClientSmokeM83.tank(level, p, blocks, stillMin);
                c.getTank().setName("M83.1 still");
            }
            TankBlockEntity c = TankMultiblock.getController(level, stillMin);
            stillController = c == null ? null : c.getBlockPos();
            // the wall right at the glass, from far west to one block east of the tank (its east side shows past the corner)
            fill(level, stillMin.getX() - 10, stillMin.getY() - 1, stillMin.getZ() - 1, stillMin.getX() + 4, stillMin.getY() + 4, stillMin.getZ() - 1,
                    Blocks.STONE_BRICKS.defaultBlockState());
            stillBuilt = true;
        }));
        waitFlag(() -> stillBuilt, "the still tank");
        h.then(100, () -> {});
    }

    /** The camera 8 blocks in front of the still tank's glass at {@code x}, eye at the tank's middle, looking at its centre. */
    private void stillCamera(double x) {
        if (stillMin == null) return;
        double eye = stillMin.getY() + 1.5, z = stillMin.getZ() - 8.0;
        double tx = stillMin.getX() + 2.0, ty = stillMin.getY() + 1.5, tz = stillMin.getZ() + 1.5;
        double dx = tx - x, dz = tz - z, dy = ty - eye;
        float yaw = (float) Math.toDegrees(Math.atan2(-dx, dz)), pitch = (float) -Math.toDegrees(Math.atan2(dy, Math.sqrt(dx * dx + dz * dz)));
        h.look(x, eye, z, yaw, pitch); // by the server (a client jump would be refused)
    }

    private void sweep() {
        if (!stillBuilt) buildStill();
        List<String[]> pairs = new ArrayList<>();
        int stepsN = 91;
        for (int i = 0; i < stepsN; i++) {
            int k = i;
            // from well behind the wall to well past its corner, 0.2 blocks per step
            h.then(1, () -> {
                h.occlusion(true);
                stillCamera(stillMin.getX() - 4.0 + 0.2 * k);
            });
            h.then(4, () -> h.shot("sweep" + k, "on")); // the server's teleport has arrived
            h.then(1, () -> h.occlusion(false));
            h.then(2, () -> {
                h.shot("sweep" + k, "off");
                pairs.add(new String[] {"bettacraft_m83_" + DevClientSmokeM83.TAG + "_sweep" + k + "_on.png", "bettacraft_m83_" + DevClientSmokeM83.TAG + "_sweep" + k + "_off.png"});
            });
        }
        h.then(40, () -> {
            h.occlusion(true);
            double worst = 0;
            int compared = 0;
            for (int i = 0; i < pairs.size(); i++) {
                File a = new File(mc.gameDirectory, "screenshots/" + pairs.get(i)[0]), b = new File(mc.gameDirectory, "screenshots/" + pairs.get(i)[1]);
                double d = DevClientSmokeM83.imageDiff(a, b);
                h.check(d >= 0, "sweep step " + i + ": the pictures could not be compared");
                h.check(d <= DevClientSmokeM83.IMAGE_LIMIT_STILL, "sweep step " + i + ": the picture with the test on differs from the one with it off (" + DevClientSmokeM83.f3(d) + ")");
                worst = Math.max(worst, d);
                compared++;
                // the passing pairs are not kept (two pictures per step); every sixth stays as a sample
                if (d >= 0 && d <= DevClientSmokeM83.IMAGE_LIMIT_STILL && i % 15 != 0) {
                    a.delete();
                    b.delete();
                }
            }
            row("sweep", "on/off", "steps_compared", String.valueOf(compared));
            row("sweep", "on/off", "worst_diff", DevClientSmokeM83.f3(worst));
            DevClientSmokeM83.LOGGER.info("[smoketest] M83.1 sweep: {} steps compared, the largest difference {}", compared, DevClientSmokeM83.f3(worst));
        });
    }

    // breakwall: the frames after the client has the broken block
    private long holeTick = Long.MIN_VALUE, visibleTick = Long.MIN_VALUE;
    private int hiddenFramesBefore, framesAfterHole;

    private void breakWall() {
        if (!stillBuilt) buildStill();
        BlockPos[] hole = new BlockPos[1];
        h.then(1, () -> {
            h.occlusion(true);
            stillCamera(stillMin.getX() + 2.0);
            hole[0] = stillMin.offset(2, 1, -1);
        });
        h.then(40, () -> {
            holeTick = visibleTick = Long.MIN_VALUE;
            hiddenFramesBefore = framesAfterHole = 0;
            setHook(e -> {
                if (!mainFrame(e) || stillController == null || !(mc.level.getBlockEntity(stillController) instanceof TankBlockEntity be)) return;
                long tick = mc.level.getGameTime();
                boolean open = mc.level.getBlockState(hole[0]).isAir();
                boolean hidden = quietHidden(be);
                if (!open) {
                    if (hidden) hiddenFramesBefore++;
                    return;
                }
                if (holeTick == Long.MIN_VALUE) holeTick = tick;
                framesAfterHole++;
                if (!hidden && visibleTick == Long.MIN_VALUE) visibleTick = tick;
                if (hidden && tick > holeTick + 1) h.check(false, "breakwall: the tank is still hidden " + (tick - holeTick) + " ticks after the wall was opened");
            });
        });
        h.then(20, () -> h.check(hiddenFramesBefore > 0, "breakwall: the tank was not hidden behind the closed wall"));
        h.then(1, () -> h.server(p -> p.serverLevel().setBlock(hole[0], Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL)));
        h.then(30, () -> {
            setHook(null);
            h.check(holeTick != Long.MIN_VALUE, "breakwall: the client never had the broken block");
            h.check(visibleTick != Long.MIN_VALUE && visibleTick - holeTick <= 1, "breakwall: the tank was drawn " + (visibleTick - holeTick) + " ticks after the wall was opened");
            row("breakwall", "on", "ticks_until_drawn", String.valueOf(visibleTick == Long.MIN_VALUE ? -1 : visibleTick - holeTick));
            DevClientSmokeM83.LOGGER.info("[smoketest] M83.1 breakwall: hidden in {} frames before, drawn {} ticks after the client had the hole ({} frames after)",
                    hiddenFramesBefore, visibleTick == Long.MIN_VALUE ? "never" : String.valueOf(visibleTick - holeTick), framesAfterHole);
            h.server(p -> p.serverLevel().setBlock(hole[0], Blocks.STONE_BRICKS.defaultBlockState(), Block.UPDATE_ALL));
        });
        h.then(10, () -> {});
    }

    // ------------------------------------------------------------------ pondswim

    private void pondSwim() {
        for (String where : new String[] {"pondFree", "pondHidden"}) {
            Map<String, Long>[] a = new Map[1];
            long[] t0 = new long[1], frames = new long[1];
            double[] fishSeen = new double[2];
            h.then(1, () -> {
                h.occlusion(true);
                h.server(p -> {
                    ServerLevel level = p.serverLevel();
                    int[] b = h.pond;
                    BlockPos pmin = new BlockPos(b[0], b[1], b[2]);
                    // the case's wall (the M83 cases' walls are gone after their part)
                    BlockState s = where.equals("pondHidden") ? Blocks.STONE_BRICKS.defaultBlockState() : Blocks.AIR.defaultBlockState();
                    fill(level, pmin.getX() - 3, pmin.getY(), pmin.getZ() - 2, pmin.getX() + b[3] + 2, pmin.getY() + b[4] + 7, pmin.getZ() - 2, s);
                    AABB box = new AABB(b[0], b[1], b[2], b[0] + b[3], b[1] + b[4], b[2] + b[5]).inflate(0.5);
                    for (Mob m : level.getEntitiesOfClass(Mob.class, box)) SmokeFreeze.freeze(m, false);
                });
                h.look(h.pond[0] + h.pond[3] / 2.0, h.pond[1] + 4.5, h.pond[2] - 5.0, 0F, 35F);
            });
            h.then(80, () -> {
                a[0] = counters();
                t0[0] = mc.level.getGameTime();
                frames[0] = 0;
                setHook(e -> {
                    if (!mainFrame(e)) return;
                    frames[0]++;
                    int[] b = h.pond;
                    fishSeen[0] += mc.level.getEntities((Entity) null, new AABB(b[0], b[1], b[2], b[0] + b[3], b[1] + b[4] + 1, b[2] + b[5]),
                            en -> en instanceof Mob).size();
                    fishSeen[1]++;
                });
            });
            h.then(DevClientSmokeM83.HOLD, () -> {
                setHook(null);
                Map<String, Long> b = counters();
                double ticks = Math.max(1, mc.level.getGameTime() - t0[0]), fish = fishSeen[1] == 0 ? 0 : fishSeen[0] / fishSeen[1];
                double perFishTick = delta(a[0], b, "animalTests") / Math.max(1, fish) / ticks;
                double asked = delta(a[0], b, "entityTests") / Math.max(1, frames[0]);
                double skipped = delta(a[0], b, "entitiesSkipped") / Math.max(1, frames[0]);
                row("pondswim", where, "fish", DevClientSmokeM83.f1(fish));
                row("pondswim", where, "animal_tests_per_fish_and_tick", DevClientSmokeM83.f3(perFishTick));
                row("pondswim", where, "asked_per_frame", DevClientSmokeM83.f2(asked));
                row("pondswim", where, "skipped_per_frame", DevClientSmokeM83.f2(skipped));
                DevClientSmokeM83.LOGGER.info("[smoketest] M83.1 pondswim {}: {} fish swimming, asked {} per frame, {} skipped per frame, {} box tests per fish and tick",
                        where, DevClientSmokeM83.f1(fish), DevClientSmokeM83.f2(asked), DevClientSmokeM83.f2(skipped), DevClientSmokeM83.f3(perFishTick));
                h.check(fish > 3, "pondswim " + where + ": the bettas left the pond");
                if (where.equals("pondFree")) {
                    h.check(skipped < 0.01, "pondswim: visible swimming bettas were skipped (" + DevClientSmokeM83.f2(skipped) + " per frame)");
                    // a visible answer is kept for up to 8 ticks while the fish stays within its margin
                    if (!Double.isNaN(perFishTick)) h.check(perFishTick < 0.5, "pondswim: " + DevClientSmokeM83.f3(perFishTick) + " box tests per fish and tick");
                } else {
                    h.check(skipped > 0.5 * fish, "pondswim: the hidden swimming bettas were not skipped (" + DevClientSmokeM83.f2(skipped) + " per frame)");
                }
            });
        }
        h.then(1, () -> h.server(p -> {
            int[] b = h.pond;
            fill(p.serverLevel(), b[0] - 3, b[1], b[2] - 2, b[0] + b[3] + 2, b[1] + b[4] + 7, b[2] - 2, Blocks.AIR.defaultBlockState());
            AABB box = new AABB(b[0], b[1], b[2], b[0] + b[3], b[1] + b[4], b[2] + b[5]).inflate(0.5);
            for (Mob m : p.serverLevel().getEntitiesOfClass(Mob.class, box)) SmokeFreeze.freeze(m, true);
        }));
    }

    // ------------------------------------------------------------------ travel (Create)

    private Object bearing;
    private BlockPos bearingPos;
    private float angle = Float.NaN;

    private void travel() {
        if (!org.overengineer.bettacraft.platform.Platform.get().isModLoaded("create")) {
            DevClientSmokeM83.LOGGER.info("[smoketest] M83.1 travel part skipped (no Create, -Pcreate)");
            return;
        }
        h.then(1, () -> h.server(p -> {
            ServerLevel level = p.serverLevel();
            bearingPos = h.origin.offset(-36, 1, -16);
            var bearingBlock = BuiltInRegistries.BLOCK.get(ResourceLocation.parse("create:mechanical_bearing"));
            level.setBlock(bearingPos, with(bearingBlock.defaultBlockState(), "facing", Direction.UP), 3);
            bearing = level.getBlockEntity(bearingPos);
            BlockPos min = bearingPos.above();
            List<BlockPos> blocks = new ArrayList<>();
            for (int y = 0; y < 2; y++) for (int z = 0; z < 2; z++) for (int x = 0; x < 3; x++) blocks.add(min.offset(x, y, z));
            DevClientSmokeM83.tank(level, p, blocks, min);
            // a wall 4 blocks in front of the bearing: the turning tank never touches it and is hidden behind it
            fill(level, bearingPos.getX() - 6, bearingPos.getY() - 1, bearingPos.getZ() - 4, bearingPos.getX() + 8, bearingPos.getY() + 6, bearingPos.getZ() - 4,
                    Blocks.STONE_BRICKS.defaultBlockState());
        }));
        h.then(100, () -> {});
        h.then(1, () -> h.server(p -> {
            try {
                bearing.getClass().getMethod("assemble").invoke(bearing);
                angle = 0F;
                holdBearing(0F);
            } catch (ReflectiveOperationException e) {
                h.check(false, "travel: the bearing did not assemble: " + e);
            }
        }));
        h.then(1, () -> {
            h.occlusion(true);
            h.look(bearingPos.getX() + 1.5, bearingPos.getY() + 2.0, bearingPos.getZ() - 9.0, 0F, 4F);
        });
        // per tick: was the travelling tank asked (drawn) since the last tick? (frames are not counted: with Create and Sable the
        // level stages run more than once per frame)
        long[] last = {-1}, ticks = {0, 0};
        h.then(80, () -> last[0] = OcclusionCull.travellingAsked);
        for (int i = 0; i < DevClientSmokeM83.HOLD; i++) h.then(1, () -> {
            h.server(p -> {
                if (!Float.isNaN(angle)) holdBearing(angle += 1.5F);
            });
            long now = OcclusionCull.travellingAsked;
            ticks[0]++;
            if (now > last[0]) ticks[1]++;
            last[0] = now;
        });
        h.then(1, () -> {
            double share = ticks[0] == 0 ? Double.NaN : (double) ticks[1] / ticks[0];
            row("travel", "on", "ticks_with_the_travelling_tank_drawn", DevClientSmokeM83.f3(share));
            DevClientSmokeM83.LOGGER.info("[smoketest] M83.1 travel: the travelling tank behind the wall was asked (drawn, never tested) in {} of {} ticks",
                    DevClientSmokeM83.f3(share), ticks[0]);
            h.check(share > 0.95, "travel: the travelling tank behind the wall was not drawn in every tick (" + DevClientSmokeM83.f3(share) + ")");
            angle = Float.NaN;
        });
    }

    private void holdBearing(float degrees) {
        try {
            field(bearing.getClass(), "assembleNextTick").setBoolean(bearing, false);
            field(bearing.getClass(), "angle").setFloat(bearing, degrees);
        } catch (ReflectiveOperationException e) {
            h.check(false, "travel: bearing angle: " + e);
        }
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    private static BlockState with(BlockState s, String property, Comparable value) {
        for (Property<?> p : s.getProperties()) if (p.getName().equals(property)) return s.setValue((Property) p, value);
        return s;
    }

    private static Field field(Class<?> c, String name) throws NoSuchFieldException {
        for (Class<?> k = c; k != null; k = k.getSuperclass()) {
            try {
                Field f = k.getDeclaredField(name);
                f.setAccessible(true);
                return f;
            } catch (NoSuchFieldException ignored) {
            }
        }
        throw new NoSuchFieldException(name);
    }

    /** Waits (at most 2400 ticks) for a flag set on the server thread. */
    private void waitFlag(java.util.function.BooleanSupplier done, String what) {
        int[] n = {0};
        h.then(1, new Runnable() {
            @Override
            public void run() {
                if (done.getAsBoolean()) return;
                if (++n[0] > 2400) {
                    h.check(false, "no " + what + " after 2400 ticks");
                    return;
                }
                h.steps.addFirst(new DevClientSmokeM83.Step(1, this));
            }
        });
    }
}
