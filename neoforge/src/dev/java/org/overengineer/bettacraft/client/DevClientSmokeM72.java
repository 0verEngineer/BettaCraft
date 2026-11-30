package org.overengineer.bettacraft.client;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Consumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.overengineer.bettacraft.entity.betta.LifeStage;
import org.overengineer.bettacraft.entity.tankmate.TankmateEntity;
import org.overengineer.bettacraft.registry.ModBlocks;
import org.overengineer.bettacraft.registry.ModEntities;
import org.overengineer.bettacraft.tank.TankBlockEntity;
import org.overengineer.bettacraft.tank.TankData;
import org.overengineer.bettacraft.tank.TankInhabitants;
import org.overengineer.bettacraft.tank.TankInteractions;
import org.overengineer.bettacraft.tank.TankMultiblock;
import org.overengineer.bettacraft.tank.interior.InteriorManager;
import org.overengineer.bettacraft.tank.interior.InteriorRegion;
import org.overengineer.bettacraft.tank.interior.Substrate;
import org.overengineer.bettacraft.tankmates.TankmateBreeding;
import org.overengineer.bettacraft.tankmates.TankmateGenes;
import org.overengineer.bettacraft.tankmates.TankmateSpecies;
import org.overengineer.bettacraft.terrarium.Climate;
import org.overengineer.bettacraft.terrarium.HerpEntity;
import org.overengineer.bettacraft.terrarium.HerpSpecies;
import org.overengineer.bettacraft.terrarium.LandWalker;
import org.overengineer.bettacraft.terrarium.TankClimate;
import org.overengineer.bettacraft.terrarium.WorldClimbing;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * M72 client smoke ({@code -Psmoketestm72}, NeoForge and Fabric, background window; parts by
 * {@code -Pm72parts=snake,herps,tank,jump,bigfish,climb}, default all; {@code -Pm72tag=before|after} names the pictures):
 * frame sequences of the movement fixed in M72.
 * <ul>
 *     <li>snake: a corn snake goes up a one-block step in the world and down again (scripted path: along the floor, up the face,
 *     on over the top; back over the edge, down, along the floor), from the side;</li>
 *     <li>herps: the leopard gecko, the crested gecko, a dart frog, the horned frog and a slider up the same step (the wall pose on
 *     the face: nothing may stick out over the top edge);</li>
 *     <li>tank: the snake and the leopard gecko up a rock in a terrarium and down again, from the front;</li>
 *     <li>jump: a goldfish leaps out of a pond (upright in the air, along its path) and one lies on the bank (on its side);</li>
 *     <li>bigfish: three koi in a pond from above and a bamboo shark in a big sea water tank (at night), the distance per second
 *     and the tail beats per second of each in the log.</li>
 *     <li>climb (point 11): every animal that climbs in the world walks into its face by its own AI (a one-block step of stone
 *     for the step climbers, a three-block wall of stone for the crested gecko, of logs for the mudskipper) and is frozen half
 *     way up; shot from the side, from the front corner and from above, the gap between its hitbox and the face in the log.</li>
 * </ul>
 * Screenshots {@code bettacraft_m72_<tag>_*.png}; log lines "[smoketest] M72 ...".
 */
final class DevClientSmokeM72 {
    private static final Logger LOGGER = LoggerFactory.getLogger("bettacraft/smoketest");

    private record Step(int delay, Runnable action) {}

    /** A scripted animal: held at its place every tick (no AI, no gravity). */
    private record Hold(Vec3 pos, float yaw, LandWalker.Pose pose) {}

    private final Minecraft mc = Minecraft.getInstance();
    private final Deque<Step> steps = new ArrayDeque<>();
    private final Set<String> parts;
    private final String tag;
    private int wait, problems;
    private BlockPos base;
    /** Written by the client thread (the scene), read every tick by the server thread: concurrent (a HashMap threw on the server). */
    private final Map<UUID, Hold> holds = new java.util.concurrent.ConcurrentHashMap<>();
    private final List<UUID> made = new ArrayList<>();
    private TankBlockEntity terrarium, sharkTank;

    /** The step: from z = base + FACE on, one block high. */
    private static final int FACE = 6;
    private static final HerpSpecies[] LANES = {HerpSpecies.CORN_SNAKE, HerpSpecies.LEOPARD_GECKO, HerpSpecies.CRESTED_GECKO, HerpSpecies.DART_FROG,
            HerpSpecies.HORNED_FROG, HerpSpecies.SLIDER};

    DevClientSmokeM72() {
        String p = System.getProperty("bettacraft.smoketest.m72parts", "snake,herps,tank,jump,bigfish,climb");
        parts = Set.of(p.toLowerCase(Locale.ROOT).split(","));
        tag = System.getProperty("bettacraft.smoketest.m72tag", "after");
        LOGGER.info("[smoketest] M72 parts {} tag {}", parts, tag);
        then(1, () -> server(this::build));
        then(60, () -> {});
        then(1, () -> {
            org.overengineer.bettacraft.client.DevHud.setHidden(mc, true);
            mc.options.fov().set(50);
        });
        // (queued after the build: the places depend on where the player stands)
        if (parts.contains("snake") || parts.contains("herps")) then(1, this::steps);
        if (parts.contains("tank")) then(1, this::tank);
        if (parts.contains("jump")) then(1, this::jump);
        if (parts.contains("bigfish")) then(1, this::bigFish);
        if (parts.contains("climb")) then(1, this::climb);
        then(1, () -> org.overengineer.bettacraft.client.DevHud.setHidden(mc, false));
        then(5, () -> LOGGER.info("[smoketest] M72 done ({} problems)", problems));
    }

    int problems() {
        return problems;
    }

    // ------------------------------------------------------------------ set-up

    private void build(ServerPlayer p) {
        ServerLevel level = p.level();
        org.overengineer.bettacraft.gametest.framework.DevTime.set(level, 6000);
        level.getServer().setWeatherParameters(6000, 0, false, false);
        base = p.blockPosition().offset(0, 0, 10);
        for (int x = -14; x <= 14; x++) for (int z = -4; z <= 32; z++) {
            level.setBlock(base.offset(x, -1, z), Blocks.GRASS_BLOCK.defaultBlockState(), 2);
            for (int y = 0; y < 7; y++) level.setBlock(base.offset(x, y, z), Blocks.AIR.defaultBlockState(), 2);
        }
        // the step for the lanes (x -12 .. 12, from z FACE to FACE + 4)
        for (int x = -12; x <= 12; x++) for (int z = FACE; z <= FACE + 4; z++) level.setBlock(base.offset(x, 0, z), Blocks.STONE.defaultBlockState(), 2);
        // a pond 10 x 7, 2 deep (sand under it), flush with the grass, at x 2 .. 11, z 13 .. 19
        for (int x = 2; x <= 11; x++) for (int z = 13; z <= 19; z++) {
            level.setBlock(base.offset(x, -3, z), Blocks.SAND.defaultBlockState(), 2);
            level.setBlock(base.offset(x, -2, z), Blocks.WATER.defaultBlockState(), 2);
            level.setBlock(base.offset(x, -1, z), Blocks.WATER.defaultBlockState(), 2);
        }
        // a terrarium 6 x 3 x 3 with a rock, and a sea water tank 12 x 3 x 6 for the shark
        // point 11: the climbing lanes (x -18 .. 18, z 40 .. 52): a step or a wall from z 46 on
        BlockPos cb = base.offset(0, 0, CLIMB_Z);
        for (int x = -18; x <= 18; x++) for (int z = 0; z <= 12; z++) {
            level.setBlock(cb.offset(x, -1, z), Blocks.GRASS_BLOCK.defaultBlockState(), 2);
            for (int y = 0; y < 7; y++) level.setBlock(cb.offset(x, y, z), Blocks.AIR.defaultBlockState(), 2);
        }
        for (int i = 0; i < CLIMBERS.length; i++) {
            WorldClimbing.Style st = WorldClimbing.style(CLIMBERS[i]);
            int h = st == WorldClimbing.Style.STEP ? 1 : 3;
            BlockState wall = st == WorldClimbing.Style.ROOTS ? Blocks.OAK_LOG.defaultBlockState() : Blocks.STONE.defaultBlockState();
            int lx = -16 + 4 * i;
            for (int x = lx - 1; x <= lx + 1; x++) for (int z = 6; z <= 8; z++) for (int y = 0; y < h; y++) level.setBlock(cb.offset(x, y, z), wall, 2);
        }
        terrarium = tank(level, base.offset(-12, 0, 13), 6, 3, 3);
        sharkTank = tank(level, base.offset(-12, 0, 22), 12, 3, 6);
        LOGGER.info("[smoketest] M72 base {}, terrarium {}, shark tank {}", base, terrarium.getBlockPos(), sharkTank.getBlockPos());
    }

    private static TankBlockEntity tank(ServerLevel level, BlockPos at, int sx, int sy, int sz) {
        List<BlockPos> blocks = new ArrayList<>();
        for (int x = 0; x < sx; x++) for (int y = 0; y < sy; y++) for (int z = 0; z < sz; z++) blocks.add(at.offset(x, y, z));
        for (BlockPos q : blocks) level.setBlock(q, ModBlocks.TANK.get().defaultBlockState(), 2);
        TankData t = TankMultiblock.formAll(level, blocks);
        TankBlockEntity c = TankMultiblock.getController(level, at);
        t.setFront(Direction.NORTH);
        return c;
    }

    private static void fill(ServerLevel in, InteriorRegion r, int x0, int x1, int y0, int y1, int z0, int z1, BlockState s) {
        for (int x = x0; x <= x1; x++) for (int y = y0; y <= y1; y++) for (int z = z0; z <= z1; z++) in.setBlock(r.toWorld(x, y, z), s, 2);
    }

    // ------------------------------------------------------------------ the scripted animals

    private HerpEntity spawn(ServerLevel level, HerpSpecies s, Vec3 at, float yaw) {
        HerpEntity e = ModEntities.herp(s).create(level, net.minecraft.world.entity.EntitySpawnReason.MOB_SUMMONED);
        e.snapTo(at.x, at.y, at.z, yaw, 0F);
        e.setNoAi(true);
        e.setNoGravity(true);
        e.setPersistenceRequired();
        level.addFreshEntity(e);
        made.add(e.getUUID());
        return e;
    }

    /** Holds the animal at the place (server, every tick until the next hold). */
    private void hold(UUID id, Vec3 at, float yaw, LandWalker.Pose pose) {
        holds.put(id, new Hold(at, yaw, pose));
    }

    private void applyHolds(ServerPlayer p) {
        ServerLevel level = p.level();
        for (var en : holds.entrySet()) {
            Entity e = level.getEntity(en.getKey());
            if (e == null) continue;
            Hold h = en.getValue();
            e.setNoGravity(true);
            e.setDeltaMovement(Vec3.ZERO);
            e.snapTo(h.pos().x, h.pos().y, h.pos().z, h.yaw(), 0F);
            e.setYHeadRot(h.yaw());
            e.setYBodyRot(h.yaw());
            if (e instanceof HerpEntity herp) herp.setPoseForTest(h.pose());
        }
    }

    /**
     * A path of {@code frames} frames from a to b (a straight line), each frame held for 4 ticks and shot ({@code name_fNN}),
     * in the pose {@code pose}.
     */
    private int path(UUID id, String name, int from, int frames, Vec3 a, Vec3 b, float yaw, LandWalker.Pose pose) {
        for (int f = 0; f < frames; f++) {
            double t = frames == 1 ? 1 : f / (double) (frames - 1);
            Vec3 at = a.lerp(b, t);
            int n = from + f;
            then(1, () -> hold(id, at, yaw, pose));
            then(4, () -> shot(name + "_f" + two(n)));
        }
        return from + frames;
    }

    // ------------------------------------------------------------------ a step in the world

    private double laneX(int i) {
        return base.getX() - 10 + i * 4 + 0.5;
    }

    private void steps() {
        UUID[] ids = new UUID[LANES.length];
        then(1, () -> server(p -> {
            for (int i = 0; i < LANES.length; i++) {
                if (i == 0 ? !parts.contains("snake") : !parts.contains("herps")) continue;
                HerpEntity e = spawn(p.level(), LANES[i], new Vec3(laneX(i), base.getY(), base.getZ() + FACE - 1.5), 0F);
                ids[i] = e.getUUID();
            }
        }));
        then(30, () -> {});
        for (int i = 0; i < LANES.length; i++) {
            if (i == 0 ? !parts.contains("snake") : !parts.contains("herps")) continue;
            int lane = i;
            String name = "step_" + LANES[i].id();
            double x = laneX(i), y0 = base.getY(), face = base.getZ() + FACE;
            // the camera from the west side of the lane, a little below the top of the step
            then(1, () -> look(x - 3.2, y0 + 0.85, face - 0.3, 270F, 6F));
            then(1, () -> {
                UUID id = ids[lane];
                double off = LANES[lane] == HerpSpecies.CORN_SNAKE ? 0.25 : 0.25;
                int n = 0;
                Direction south = Direction.SOUTH;
                // up: along the floor to the face, up the face (the wall pose), on over the top
                n = path(id, name + "_up", n, 4, new Vec3(x, y0, face - 1.5), new Vec3(x, y0, face - off), 0F, LandWalker.Pose.NONE);
                n = path(id, name + "_up", n, 8, new Vec3(x, y0 + 0.12, face - off), new Vec3(x, y0 + 1.0, face - off), 0F, LandWalker.Pose.wall(south));
                n = path(id, name + "_up", n, 5, new Vec3(x, y0 + 1.0, face - off + 0.25), new Vec3(x, y0 + 1.0, face + 1.2), 0F, LandWalker.Pose.NONE);
                if (LANES[lane] != HerpSpecies.CORN_SNAKE) return;
                // down: back to the edge facing north, over it until the body is past the edge, down, along the floor
                n = 0;
                n = path(id, name + "_down", n, 5, new Vec3(x, y0 + 1.0, face + 1.2), new Vec3(x, y0 + 1.0, face - 0.25), 180F, LandWalker.Pose.NONE);
                n = path(id, name + "_down", n, 5, new Vec3(x, y0 + 0.8, face - 0.25), new Vec3(x, y0, face - 0.25), 180F, LandWalker.Pose.NONE);
                path(id, name + "_down", n, 4, new Vec3(x, y0, face - 0.5), new Vec3(x, y0, face - 1.6), 180F, LandWalker.Pose.NONE);
            });
            then(1, () -> {}); // the frames of the path are queued above
        }
        // (the paths are queued when the lambdas above run; see then())
    }

    // ------------------------------------------------------------------ point 11: climbing a face in the world

    /** The climbing lanes: z of their area from the base, the face 6 blocks further. */
    private static final int CLIMB_Z = 40;
    private static final HerpSpecies[] CLIMBERS = {HerpSpecies.MUSK, HerpSpecies.SLIDER, HerpSpecies.HERMANN, HerpSpecies.REEVES,
            HerpSpecies.LEOPARD_GECKO, HerpSpecies.CRESTED_GECKO, HerpSpecies.CORN_SNAKE, HerpSpecies.MUDSKIPPER};
    /** Climbers walking to their face by their own AI (server): id -> {x of the lane, z of the face, height to freeze at}. */
    private final Map<UUID, double[]> drives = new java.util.concurrent.ConcurrentHashMap<>();
    private final Set<UUID> frozen = java.util.concurrent.ConcurrentHashMap.newKeySet();

    private void climb() {
        for (int i = 0; i < CLIMBERS.length; i++) {
            HerpSpecies s = CLIMBERS[i];
            double lx = base.getX() - 16 + 4 * i + 0.5, y0 = base.getY(), face = base.getZ() + CLIMB_Z + 6;
            double stop = WorldClimbing.style(s) == WorldClimbing.Style.STEP ? 0.45 : 1.4;
            UUID[] id = new UUID[1];
            then(1, () -> server(p -> {
                HerpEntity e = ModEntities.herp(s).create(p.level(), net.minecraft.world.entity.EntitySpawnReason.MOB_SUMMONED);
                e.snapTo(lx, y0, face - 2.2, 0F, 0F);
                e.setPersistenceRequired();
                p.level().addFreshEntity(e);
                e.stopGoalsForTest();
                made.add(e.getUUID());
                id[0] = e.getUUID();
                drives.put(e.getUUID(), new double[] {lx, face, y0 + stop});
            }));
            then(2, () -> look(lx - 1.75, y0 + stop + 0.15, face - 0.4, 270F, 4F));
            waitFor(() -> id[0] != null && frozen.contains(id[0]), 600, "climb " + s.id());
            then(15, () -> shot("climb_" + s.id() + "_side"));
            then(1, () -> look(lx - 1.3, y0 + stop + 0.6, face - 1.5, 320F, 18F));
            then(8, () -> shot("climb_" + s.id() + "_corner"));
            then(1, () -> look(lx, y0 + stop + 1.9, face - 0.45, 0F, 90F));
            then(8, () -> shot("climb_" + s.id() + "_top"));
            then(1, () -> server(p -> {
                Entity e = p.level().getEntity(id[0]);
                if (e != null) e.discard();
            }));
        }
    }

    private void applyDrives(ServerPlayer p) {
        ServerLevel level = p.level();
        for (var en : drives.entrySet()) {
            if (!(level.getEntity(en.getKey()) instanceof HerpEntity e)) continue;
            double[] d = en.getValue();
            if (e.climbingInWorld() && e.getY() >= d[2]) {
                SmokeFreeze.freeze(e, true);
                e.setDeltaMovement(Vec3.ZERO);
                var bb = e.getBoundingBox();
                LOGGER.info(String.format(Locale.ROOT, "[smoketest] M72 climb %s: hitbox gap to the face %.3f (z max %.3f, face %.3f), y %.2f, pose %s, health %.1f/%.1f",
                        e.species().id(), d[1] - bb.maxZ, bb.maxZ, d[1], e.getY() - base.getY(), e.herpPose(), e.getHealth(), e.getMaxHealth()));
                drives.remove(en.getKey());
                frozen.add(en.getKey());
            } else if (!e.climbingInWorld()) {
                e.getMoveControl().setWantedPosition(d[0], e.getY(), d[1] + 0.5, 1.0);
            }
        }
    }

    /** Waits (at most {@code max} ticks) until the condition holds; a problem when it never does. */
    private void waitFor(java.util.function.BooleanSupplier c, int max, String what) {
        int[] n = {0};
        Runnable[] r = new Runnable[1];
        r[0] = () -> {
            if (c.getAsBoolean()) return;
            if (++n[0] < max) then(1, r[0]);
            else {
                problems++;
                LOGGER.info("[smoketest] M72 PROBLEM: {} never happened", what);
            }
        };
        then(1, r[0]);
    }

    // ------------------------------------------------------------------ a rock in a terrarium

    private void tank() {
        UUID[] snake = new UUID[1], gecko = new UUID[1];
        double[] geo = new double[4]; // x of the rock's west face, top y, floor y, z of the middle
        then(1, () -> server(p -> {
            ServerLevel level = p.level();
            ServerLevel in = InteriorManager.interiorLevel(level.getServer());
            InteriorRegion r = InteriorManager.ensureRegion(level, terrarium);
            for (int x = 0; x < r.sizeX(); x++) for (int z = 0; z < r.sizeZ(); z++) {
                Substrate.set(in, new BlockPos(r.originX() + x, InteriorRegion.FLOOR_Y, r.originZ() + z), Blocks.SAND.defaultBlockState(), false);
            }
            // a rock 20 x 10 x 20 interior blocks (x 60 .. 79): its west face at 60
            fill(in, r, 60, 79, 0, 9, 14, 33, Blocks.STONE.defaultBlockState());
            TankClimate.step(level, terrarium, 0.01);
            terrarium.getTank().setClimate(new Climate.State(26, 30, 34, 60, 3, 0));
            TankData t = terrarium.getTank();
            double m = 0.5 / 16;
            double fx = (t.sizeX() - 2 * m) / r.sizeX(), fy = (t.sizeY() - 2 * m) / r.sizeY(), fz = (t.sizeZ() - 2 * m) / r.sizeZ();
            geo[0] = t.min().getX() + m + 60 * fx;
            geo[1] = t.min().getY() + m + 10 * fy;
            geo[2] = t.min().getY() + m;
            geo[3] = t.min().getZ() + m + 24 * fz;
            snake[0] = put(level, HerpSpecies.CORN_SNAKE);
            gecko[0] = put(level, HerpSpecies.LEOPARD_GECKO);
            LOGGER.info(String.format(Locale.ROOT, "[smoketest] M72 terrarium rock: face x %.3f, top y %.3f, floor y %.3f, z %.3f", geo[0], geo[1], geo[2], geo[3]));
        }));
        then(60, () -> look(terrarium.getBlockPos().getX() + 3.6, terrarium.getBlockPos().getY() + 1.3, terrarium.getBlockPos().getZ() - 1.7, 0F, 16F));
        then(1, () -> {
            if (snake[0] == null) {
                problems++;
                LOGGER.info("[smoketest] M72 no snake in the terrarium");
                return;
            }
            double face = geo[0], top = geo[1], floor = geo[2], z = geo[3] - 0.25;
            Direction east = Direction.EAST;
            // the gecko waits on the floor in front, the snake goes up and down
            if (gecko[0] != null) hold(gecko[0], new Vec3(face - 1.4, floor, z + 0.55), 270F, LandWalker.Pose.NONE);
            int n = path(snake[0], "tank_snake_up", 0, 4, new Vec3(face - 2.0, floor, z), new Vec3(face - 0.03, floor, z), 270F, LandWalker.Pose.NONE);
            n = path(snake[0], "tank_snake_up", n, 6, new Vec3(face - 0.03, floor + 0.08, z), new Vec3(face - 0.03, top, z), 270F, LandWalker.Pose.wall(east));
            path(snake[0], "tank_snake_up", n, 5, new Vec3(face + 0.05, top, z), new Vec3(face + 1.0, top, z), 270F, LandWalker.Pose.NONE);
            n = path(snake[0], "tank_snake_down", 0, 5, new Vec3(face + 1.0, top, z), new Vec3(face - 0.03, top, z), 90F, LandWalker.Pose.NONE);
            n = path(snake[0], "tank_snake_down", n, 4, new Vec3(face - 0.08, top - 0.1, z), new Vec3(face - 0.08, floor, z), 90F, LandWalker.Pose.NONE);
            path(snake[0], "tank_snake_down", n, 4, new Vec3(face - 0.2, floor, z), new Vec3(face - 1.6, floor, z), 90F, LandWalker.Pose.NONE);
            if (gecko[0] == null) return;
            // the gecko up the rock (the snake waits on top)
            then(1, () -> hold(snake[0], new Vec3(face - 1.9, floor, z - 0.5), 90F, LandWalker.Pose.NONE));
            int g = path(gecko[0], "tank_gecko_up", 0, 6, new Vec3(face - 0.03, floor + 0.05, z + 0.55), new Vec3(face - 0.03, top, z + 0.55), 270F, LandWalker.Pose.wall(east));
            path(gecko[0], "tank_gecko_up", g, 3, new Vec3(face + 0.1, top, z + 0.55), new Vec3(face + 0.6, top, z + 0.55), 270F, LandWalker.Pose.NONE);
        });
    }

    /** A herp into the terrarium by its bucket (as a player does); its id. */
    private UUID put(ServerLevel level, HerpSpecies s) {
        HerpEntity e = ModEntities.herp(s).create(level, net.minecraft.world.entity.EntitySpawnReason.MOB_SUMMONED);
        var stack = e.getBucketItemStack();
        e.saveToBucketTag(stack);
        e.discard();
        List<Entity> before = TankInhabitants.liveInhabitants(level, terrarium.getTank());
        var err = TankInhabitants.insert(level, terrarium, stack, ModEntities.herp(s), null, 0L);
        if (err != null) LOGGER.info("[smoketest] M72 {} not in the tank: {}", s.id(), err.getString());
        for (Entity n : TankInhabitants.liveInhabitants(level, terrarium.getTank())) {
            if (n instanceof HerpEntity h && !before.contains(n)) {
                h.setNoAi(true);
                return h.getUUID();
            }
        }
        return null;
    }

    // ------------------------------------------------------------------ a leap out of a pond, a fish on the bank

    private void jump() {
        UUID[] fish = new UUID[2];
        double px = base.getX() + 5.5, pz = base.getZ() + 15.5, surface = base.getY();
        then(1, () -> server(p -> {
            ServerLevel level = p.level();
            TankmateEntity a = ModEntities.TANKMATES.get(TankmateSpecies.GOLDFISH).get().create(level, net.minecraft.world.entity.EntitySpawnReason.MOB_SUMMONED);
            a.snapTo(px, surface - 0.3, pz, 0F, 0F);
            a.setPersistenceRequired();
            level.addFreshEntity(a);
            fish[0] = a.getUUID();
            TankmateEntity b = ModEntities.TANKMATES.get(TankmateSpecies.GOLDFISH).get().create(level, net.minecraft.world.entity.EntitySpawnReason.MOB_SUMMONED);
            b.snapTo(px - 4.0, surface + 0.05, base.getZ() + 11.5, 90F, 0F);
            b.setPersistenceRequired();
            level.addFreshEntity(b);
            fish[1] = b.getUUID();
            made.add(a.getUUID());
            made.add(b.getUUID());
        }));
        then(40, () -> look(px - 2.6, surface + 0.45, pz, 270F, 4F));
        then(5, () -> shot("jump_f00"));
        // the leap (as the old vertical push gave it): from just over the surface up and forward (no goal: nothing steers it)
        then(1, () -> server(p -> {
            Entity e = p.level().getEntity(fish[0]);
            if (e != null) {
                e.snapTo(px, surface + 0.05, pz, 0F, 0F);
                e.setDeltaMovement(0, 0.36, 0.07);
                e.hurtMarked = true;
            }
        }));
        for (int f = 1; f <= 12; f++) {
            int n = f;
            then(2, () -> shot("jump_f" + two(n)));
        }
        then(1, () -> look(px - 4.0 - 1.6, surface + 0.7, base.getZ() + 11.5, 270F, 20F));
        then(20, () -> shot("jump_bank"));
    }

    // ------------------------------------------------------------------ big fish

    private void bigFish() {
        List<UUID> koi = new ArrayList<>();
        UUID[] shark = new UUID[1];
        double cx = base.getX() + 7.0, cz = base.getZ() + 16.5, surface = base.getY();
        then(1, () -> server(p -> {
            ServerLevel level = p.level();
            for (int i = 0; i < 3; i++) {
                TankmateEntity k = ModEntities.TANKMATES.get(TankmateSpecies.KOI).get().create(level, net.minecraft.world.entity.EntitySpawnReason.MOB_SUMMONED);
                k.snapTo(cx - 2.5 + i * 2.0, surface - 1.0, cz - 1.0 + i, i * 120F, 0F);
                k.setPersistenceRequired();
                level.addFreshEntity(k);
                koi.add(k.getUUID());
                made.add(k.getUUID());
            }
            TankData t = sharkTank.getTank();
            TankInteractions.changeWater(level, sharkTank, t.capacityMb(), 35F);
            t.setWaterTemp(25F);
            t.setTargetTemp(25F);
            t.setWaterQuality(1F);
            TankmateSpecies s = TankmateSpecies.BAMBOO_SHARK;
            TankmateEntity sh = TankmateBreeding.spawn(level, sharkTank, s, TankmateGenes.wild(s), false, LifeStage.ADULT, 0,
                    new Vec3(t.min().getX() + 3.0, t.min().getY() + 0.6, t.min().getZ() + 3.0));
            if (sh != null) shark[0] = sh.getUUID();
            org.overengineer.bettacraft.gametest.framework.DevTime.set(level, 18000); // night: the shark hunts
        }));
        then(60, () -> look(cx, surface + 6.5, cz, 180F, 89.9F));
        measure("koi", koi, 100);
        for (int f = 0; f < 16; f++) {
            int n = f;
            then(5, () -> shot("bigfish_koi_f" + two(n)));
        }
        then(1, () -> look(sharkTank.getBlockPos().getX() + 6.0, sharkTank.getBlockPos().getY() + 7.5, sharkTank.getBlockPos().getZ() + 3.0, 180F, 89.9F));
        then(1, () -> measure("bamboo_shark", shark[0] == null ? List.of() : List.of(shark[0]), 100));
        for (int f = 0; f < 16; f++) {
            int n = f;
            then(5, () -> shot("bigfish_shark_f" + two(n)));
        }
        then(1, () -> server(p -> org.overengineer.bettacraft.gametest.framework.DevTime.set(p.level(), 6000)));
    }

    /** Logs the distance per second and the tail beats per second (client) of the fish over {@code ticks} ticks. */
    private void measure(String name, List<UUID> ids, int ticks) {
        Map<UUID, double[]> start = new HashMap<>();
        then(1, () -> {
            for (UUID id : ids) {
                Entity e = findClient(id);
                if (e instanceof TankmateEntity f) start.put(id, new double[] {f.getX(), f.getZ(), f.swimPose.phase(1F), 0});
            }
        });
        // the path length: sampled every 5 ticks (the queue runs alongside the frames: one tick per step)
        then(ticks, () -> {
            StringBuilder b = new StringBuilder();
            for (UUID id : ids) {
                Entity e = findClient(id);
                double[] s = start.get(id);
                if (!(e instanceof TankmateEntity f) || s == null) continue;
                double d = Math.hypot(f.getX() - s[0], f.getZ() - s[1]);
                double beats = (f.swimPose.phase(1F) - s[2]) / (2 * Math.PI);
                b.append(String.format(Locale.ROOT, "%s %.3f blocks/s (straight line), %.2f beats/s; ", name, d / ticks * 20, beats / ticks * 20));
            }
            LOGGER.info("[smoketest] M72 {}: {}", name, b);
        });
    }

    @javax.annotation.Nullable
    private Entity findClient(UUID id) {
        if (mc.level == null) return null;
        for (Entity e : mc.level.entitiesForRendering()) if (e.getUUID().equals(id)) return e;
        return null;
    }

    // ------------------------------------------------------------------ helpers

    private static String two(int n) {
        return n < 10 ? "0" + n : String.valueOf(n);
    }

    private void look(double x, double eyeY, double z, float yaw, float pitch) {
        server(p -> p.teleportTo(p.level().getServer().overworld(), x, eyeY - p.getEyeHeight(), z, java.util.Set.of(), yaw, pitch, false));
    }

    /** Queues a step; a step queued while another runs goes right after it (the paths queue their frames this way). */
    private void then(int delay, Runnable action) {
        if (running) pending.add(new Step(delay, action));
        else steps.add(new Step(delay, action));
    }

    private boolean running;
    private final List<Step> pending = new ArrayList<>();

    boolean tick() {
        if (mc.player != null && !steps.isEmpty()) {
            mc.player.getAbilities().flying = true;
            mc.player.setDeltaMovement(Vec3.ZERO);
        }
        if (!holds.isEmpty()) server(this::applyHolds);
        if (!drives.isEmpty()) server(this::applyDrives);
        if (steps.isEmpty()) {
            if (!made.isEmpty()) {
                List<UUID> gone = new ArrayList<>(made);
                made.clear();
                holds.clear();
                server(p -> {
                    for (UUID id : gone) {
                        Entity e = p.level().getEntity(id);
                        if (e != null) e.discard();
                    }
                });
            }
            return true;
        }
        Step st = steps.peek();
        if (wait < st.delay()) {
            wait++;
            return false;
        }
        steps.poll();
        wait = 0;
        running = true;
        st.action().run();
        running = false;
        // the steps the action queued go first
        for (int i = pending.size() - 1; i >= 0; i--) steps.addFirst(pending.get(i));
        pending.clear();
        return false;
    }

    private void server(Consumer<ServerPlayer> action) {
        var server = mc.getSingleplayerServer();
        server.execute(() -> action.accept(server.getPlayerList().getPlayers().getFirst()));
    }

    private void shot(String name) {
        mc.gui.toastManager().clear();
        Screenshot.grab(mc.gameDirectory, "bettacraft_m72_" + tag + "_" + name + ".png", mc.gameRenderer.mainRenderTarget(), 1, c -> {});
    }
}
