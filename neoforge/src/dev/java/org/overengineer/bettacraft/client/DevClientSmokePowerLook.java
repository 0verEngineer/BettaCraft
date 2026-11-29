package org.overengineer.bettacraft.client;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.function.Consumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import org.overengineer.bettacraft.config.Feature;
import org.overengineer.bettacraft.config.Features;
import org.overengineer.bettacraft.config.ServerConfig;
import org.overengineer.bettacraft.equipment.ExternalFilterBlock;
import org.overengineer.bettacraft.equipment.TankLightBlock;
import org.overengineer.bettacraft.registry.ModBlocks;
import org.overengineer.bettacraft.tank.PowerLook;
import org.overengineer.bettacraft.tank.TankBlockEntity;
import org.overengineer.bettacraft.tank.TankInteractions;
import org.overengineer.bettacraft.tank.TankMultiblock;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * M69.5 point 13 client smoke ({@code -Psmoketestpowerlook}, NeoForge and Fabric, background window): two equal tanks side by side,
 * each with an external filter (its jet and bubbles), an internal filter (its jet in the miniature), an air pump with an air stone
 * and a light; the left one has a full energy store, the right one an empty one. Pictures at {@code power.costs} OFF (both run) and
 * EASY (the right one looks off: no jet, no bubbles, the light dark), from the front and from above. Checks on the client: the tank
 * state the server sent ({@link PowerLook}) and the lights' block state. Screenshots {@code bettacraft_powerlook_<costs>_<view>.png}.
 */
final class DevClientSmokePowerLook {
    private static final Logger LOGGER = LoggerFactory.getLogger("bettacraft/smoketest");

    private record Step(int delay, Runnable action) {}

    private final Minecraft mc = Minecraft.getInstance();
    private final Deque<Step> steps = new ArrayDeque<>();
    private int wait;
    private int problems;
    private volatile BlockPos left, right, center;
    private ServerConfig.PowerCosts costs;
    private boolean power;

    DevClientSmokePowerLook() {
        then(1, () -> {
            mc.getTutorial().setStep(net.minecraft.client.tutorial.TutorialSteps.NONE);
            org.overengineer.bettacraft.client.DevHud.setHidden(mc, true);
            server(this::setup);
        });
        then(80, () -> {});
        for (ServerConfig.PowerCosts c : new ServerConfig.PowerCosts[]{ServerConfig.PowerCosts.OFF, ServerConfig.PowerCosts.EASY}) {
            String name = c.name().toLowerCase(java.util.Locale.ROOT);
            then(1, () -> server(p -> {
                ServerConfig.POWER_COSTS.set(c);
                TankBlockEntity l = TankMultiblock.getController(p.level(), left), r = TankMultiblock.getController(p.level(), right);
                if (l != null) l.getTank().setPowerBuffer(500_000);
                if (r != null) r.getTank().setPowerBuffer(0);
            }));
            // two care steps decide and send the state; the lights tick
            then(70, () -> check(c));
            then(1, () -> look(center, 0.0, 2.0, -7.0));
            then(30, () -> shot(name + "_front"));
            then(1, () -> look(center, 0.0, 7.0, -3.5));
            then(30, () -> shot(name + "_above"));
        }
        then(1, () -> {
            org.overengineer.bettacraft.client.DevHud.setHidden(mc, false);
            server(p -> restore());
        });
        then(5, () -> LOGGER.info("[smoketest] power look done: {} problem(s)", problems));
    }

    int problems() {
        return problems;
    }

    /** What the client got: the left tank runs, the right one only at costs OFF. */
    private void check(ServerConfig.PowerCosts c) {
        var level = mc.level;
        if (level == null) return;
        TankBlockEntity l = level.getBlockEntity(left) instanceof TankBlockEntity a ? TankMultiblock.getController(level, left) : null;
        TankBlockEntity r = level.getBlockEntity(right) instanceof TankBlockEntity b ? TankMultiblock.getController(level, right) : null;
        if (l == null || r == null) {
            problem("no tanks on the client");
            return;
        }
        boolean off = c != ServerConfig.PowerCosts.OFF;
        if (!PowerLook.filtersRun(l) || !PowerLook.airRuns(l)) problem(c + ": the powered tank looks off on the client");
        if (PowerLook.filtersRun(r) == off || PowerLook.airRuns(r) == off) problem(c + ": the tank without FE: filters " + PowerLook.filtersRun(r) + ", air " + PowerLook.airRuns(r));
        boolean litL = level.getBlockState(left.offset(0, 2, 0)).getValue(TankLightBlock.LIT), litR = level.getBlockState(right.offset(0, 2, 0)).getValue(TankLightBlock.LIT);
        if (!litL || litR == off) problem(c + ": the lights: left " + litL + ", right " + litR);
        BlockPos lf = left.offset(-1, 0, 1), rf = right.offset(-1, 0, 1);
        if (!PowerLook.filterRuns(level, level.getBlockEntity(lf)) || PowerLook.filterRuns(level, level.getBlockEntity(rf)) == off)
            problem(c + ": the external filters' jets: left " + PowerLook.filterRuns(level, level.getBlockEntity(lf)) + ", right " + PowerLook.filterRuns(level, level.getBlockEntity(rf)));
        LOGGER.info("[smoketest] power look {}: right tank filters {} air {} light {}", c, PowerLook.filtersRun(r), PowerLook.airRuns(r), litR);
    }

    // ------------------------------------------------------------------ the scene

    private void setup(ServerPlayer p) {
        ServerLevel level = p.level();
        costs = ServerConfig.POWER_COSTS.get();
        power = Features.own(Feature.POWER);
        Features.set(Feature.POWER, true);
        org.overengineer.bettacraft.gametest.framework.DevTime.set(level, 6000); // noon: the lights are on by their timer
        level.getServer().setWeatherParameters(24000, 0, false, false);
        p.getAbilities().flying = true;
        BlockPos base = p.blockPosition().offset(0, 0, 12);
        for (int x = -6; x <= 10; x++) for (int z = -6; z <= 6; z++) {
            level.setBlockAndUpdate(base.offset(x, -1, z), Blocks.SMOOTH_STONE.defaultBlockState());
            for (int y = 0; y < 7; y++) level.setBlockAndUpdate(base.offset(x, y, z), Blocks.AIR.defaultBlockState());
        }
        left = station(level, base.offset(-4, 0, 0));
        right = station(level, base.offset(3, 0, 0));
        center = base.offset(0, 1, 1);
    }

    /** A 2 x 2 x 2 tank with an external filter on its west side, an internal filter, an air pump with a stone, a light. */
    private BlockPos station(ServerLevel level, BlockPos min) {
        for (int x = 0; x < 2; x++) for (int y = 0; y < 2; y++) for (int z = 0; z < 2; z++) level.setBlockAndUpdate(min.offset(x, y, z), ModBlocks.TANK.get().defaultBlockState());
        for (int x = 0; x < 2; x++) for (int y = 0; y < 2; y++) for (int z = 0; z < 2; z++) TankMultiblock.onTankBlockAdded(level, min.offset(x, y, z), null);
        TankBlockEntity c = TankMultiblock.getController(level, min);
        if (c == null) {
            problem("a tank did not form at " + min);
            return min;
        }
        TankInteractions.changeWater(level, c, c.getTank().capacityMb(), 0F);
        c.getTank().setFront(Direction.NORTH);
        c.getTank().setSignVisible(false);
        level.setBlockAndUpdate(min.offset(-1, 0, 1), ModBlocks.EXTERNAL_FILTER.get().defaultBlockState().setValue(ExternalFilterBlock.FACING, Direction.EAST));
        level.setBlockAndUpdate(min.offset(0, 2, 0), ModBlocks.TANK_LIGHT.get().defaultBlockState());
        level.setBlockAndUpdate(min.offset(1, 2, 1), ModBlocks.AIR_PUMP.get().defaultBlockState());
        var r = org.overengineer.bettacraft.tank.interior.InteriorManager.ensureRegion(level, c);
        ServerLevel in = org.overengineer.bettacraft.tank.interior.InteriorManager.interiorLevel(level.getServer());
        if (r != null && in != null) {
            for (int x = 0; x < r.sizeX(); x++) for (int z = 0; z < r.sizeZ(); z++)
                org.overengineer.bettacraft.tank.interior.Substrate.set(in, new BlockPos(r.originX() + x, org.overengineer.bettacraft.tank.interior.InteriorRegion.FLOOR_Y, r.originZ() + z),
                        Blocks.SAND.defaultBlockState(), false);
            in.setBlock(r.toWorld(20, 0, 6), ModBlocks.FILTER_SEGMENT.get().defaultBlockState()
                    .setValue(org.overengineer.bettacraft.equipment.SegmentBlock.PART, org.overengineer.bettacraft.equipment.SegmentBlock.Part.ANCHOR)
                    .setValue(org.overengineer.bettacraft.equipment.SegmentBlock.FACING, Direction.WEST), 3);
            in.setBlock(r.toWorld(8, 0, 10), ModBlocks.AIR_STONE.get().defaultBlockState(), 3);
        }
        org.overengineer.bettacraft.tank.TankEquipment.invalidate(c);
        return c.getBlockPos();
    }

    private void restore() {
        ServerConfig.POWER_COSTS.set(costs);
        Features.set(Feature.POWER, power);
    }

    // ------------------------------------------------------------------ helpers

    private void problem(String what) {
        problems++;
        LOGGER.error("[smoketest] power look FAIL: {}", what);
    }

    private void look(BlockPos at, double dx, double dy, double dz) {
        Vec3 c = Vec3.atCenterOf(at);
        Vec3 eye = c.add(dx, dy, dz);
        Vec3 d = c.subtract(eye);
        float yaw = (float) Math.toDegrees(Math.atan2(-d.x, d.z));
        float pitch = (float) -Math.toDegrees(Math.atan2(d.y, Math.hypot(d.x, d.z)));
        server(p -> p.teleportTo(p.level(), eye.x, eye.y - p.getEyeHeight(), eye.z, java.util.Set.of(), yaw, pitch, false));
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
        Step st = steps.peek();
        if (wait < st.delay()) {
            wait++;
            return false;
        }
        steps.poll();
        wait = 0;
        st.action().run();
        return steps.isEmpty();
    }

    private void server(Consumer<ServerPlayer> action) {
        var server = mc.getSingleplayerServer();
        server.execute(() -> action.accept(server.getPlayerList().getPlayers().getFirst()));
    }

    private void shot(String name) {
        mc.gui.toastManager().clear();
        Screenshot.grab(mc.gameDirectory, "bettacraft_powerlook_" + name + ".png", mc.gameRenderer.mainRenderTarget(), 1, c -> {});
    }
}
