package org.overengineer.bettacraft.client;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.function.Consumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.overengineer.bettacraft.client.interior.ClientInteriorCache;
import org.overengineer.bettacraft.command.DevShowcaseM804;
import org.overengineer.bettacraft.registry.ModBlocks;
import org.overengineer.bettacraft.tank.TankBlockEntity;
import org.overengineer.bettacraft.tank.interior.InteriorManager;
import org.overengineer.bettacraft.tank.interior.InteriorRegion;
import org.overengineer.bettacraft.tank.interior.Substrate;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * M80.4 client smoke ({@code -Psmoketestm804}, NeoForge and Fabric, background window): the overhang tank of
 * {@link DevShowcaseM804} (one block wide at the bottom, two on top; sand on the bottom floor, gravel on the floor under the
 * overhang). Checks that the client's copy of the interior (the miniature's) has the gravel at the terrace's height and the sand
 * at the bottom, and inside that the terrace is a floor block that shows its substrate. Screenshots
 * {@code run/screenshots/bettacraft_m804_*.png}: outside from the front, the east (the overhang's side), from below the overhang
 * and above; inside from the lower floor up to the terrace, from the terrace down, sideways along its edge and from below at its
 * underside.
 */
final class DevClientSmokeM804 {
    private static final Logger LOGGER = LoggerFactory.getLogger("bettacraft/smoketest");

    private record Step(int delay, Runnable action) {}

    private final Minecraft mc = Minecraft.getInstance();
    private final Deque<Step> steps = new ArrayDeque<>();
    private int wait;
    private int problems;
    private volatile BlockPos base;
    private volatile InteriorRegion region;

    DevClientSmokeM804() {
        then(1, () -> {
            mc.getTutorial().setStep(net.minecraft.client.tutorial.TutorialSteps.NONE);
            org.overengineer.bettacraft.client.DevHud.setHidden(mc, true);
            server(this::build);
        });
        then(100, () -> {
            if (base == null) problem("the scene was not built");
        });
        // outside: the front (north), the east side (the overhang), from below the overhang, above
        then(1, () -> look(base.getX() + 1.0, base.getY() + 1.2, base.getZ() - 3.4, 0F, 6F));
        then(80, () -> {
            checkClientCopy();
            shot("outside_front");
        });
        then(1, () -> look(base.getX() + 5.0, base.getY() + 1.3, base.getZ() + 1.0, 90F, 8F));
        then(40, () -> shot("outside_east"));
        then(1, () -> look(base.getX() + 3.2, base.getY() + 0.3, base.getZ() - 1.6, 30F, -28F));
        then(40, () -> shot("outside_below"));
        then(1, () -> look(base.getX() + 1.0, base.getY() + 5.5, base.getZ() + 1.0, 0F, 89F));
        then(40, () -> shot("outside_top"));
        // inside: from the lower floor up to the terrace, from the terrace down, sideways along its edge, at its underside
        then(1, () -> server(p -> {
            InteriorManager.enter(p, base);
            stand(p, 4.5, 4, 3.5, 24, 17, 16);
        }));
        then(100, () -> {
            if (!InteriorManager.isInterior(mc.level)) problem("not in the interior");
            checkInside();
            shot("inside_up");
        });
        then(1, () -> server(p -> stand(p, 28.5, 22, 28.5, 6, 0, 6)));
        then(60, () -> shot("inside_down"));
        then(1, () -> server(p -> stand(p, 3.5, 21, 30.5, 22, 14, 10)));
        then(60, () -> shot("inside_edge"));
        then(1, () -> server(p -> stand(p, 3.5, 6, 16.5, 22, 15, 16)));
        then(60, () -> shot("inside_underside"));
        then(1, () -> {
            org.overengineer.bettacraft.client.DevHud.setHidden(mc, false);
            server(InteriorManager::leave);
        });
        then(40, () -> LOGGER.info("[smoketest] M80.4 done: {} problem(s)", problems));
    }

    int problems() {
        return problems;
    }

    private void build(ServerPlayer p) {
        ServerLevel level = p.level();
        level.getGameRules().set(net.minecraft.world.level.gamerules.GameRules.ADVANCE_TIME, false, level.getServer());
        org.overengineer.bettacraft.gametest.framework.DevTime.set(level, 6000);
        BlockPos b = p.blockPosition().offset(-1, 0, 6);
        for (BlockPos q : BlockPos.betweenClosed(b.offset(-4, -2, -6), b.offset(6, 5, 6))) {
            level.setBlock(q, q.getY() < b.getY() - 1 ? Blocks.SMOOTH_STONE.defaultBlockState() : Blocks.AIR.defaultBlockState(), 2);
        }
        p.getAbilities().mayfly = true;
        p.getAbilities().flying = true;
        p.onUpdateAbilities();
        TankBlockEntity c = DevShowcaseM804.tank(level, b);
        region = InteriorManager.ensureRegion(level, c);
        ServerLevel in = InteriorManager.interiorLevel(level.getServer());
        int s = region.scale();
        BlockPos ledge = region.toWorld(s + 3, s - 1, 3);
        if (!region.hasOverhangs() || Substrate.active(in, ledge) == null) problem("no substrate on the floor under the overhang on the server");
        base = b;
        LOGGER.info("[smoketest] M80.4 scene: tank at {}, region {}, floor areas {}", b, region.id(), region.floorAreas().size());
    }

    /** The client's copy of the interior: gravel at the terrace's height (local y s - 1), sand at the bottom, nothing under E. */
    private void checkClientCopy() {
        var cr = ClientInteriorCache.get(region.id());
        if (cr == null) {
            problem("no client copy of the interior");
            return;
        }
        int s = region.scale(), gravel = 0, sand = 0;
        for (int x = 0; x < s; x++)
            for (int z = 0; z < 2 * s; z++) {
                if (cr.get(s + x, s - 1, z).is(Blocks.GRAVEL)) gravel++;
                if (cr.get(x, -1, z).is(Blocks.SAND)) sand++;
            }
        int gaps = 0;
        for (int x = 0; x < s; x++) if (!cr.get(s + x, -1, 5).isAir()) gaps++;
        // a stone, a plant: not every position shows its floor; most must
        if (gravel < s * 2 * s - 40) problem("the client's copy has gravel on " + gravel + " of " + (2 * s * s) + " terrace floor blocks");
        if (sand < s * 2 * s - 60) problem("the client's copy has sand on " + sand + " of " + (2 * s * s) + " bottom floor blocks");
        if (gaps > 0) problem("the client's copy has floor under the empty cell: " + gaps);
        LOGGER.info("[smoketest] M80.4 client copy: gravel {} on the terrace, sand {} at the bottom", gravel, sand);
    }

    /** Inside: the terrace is a floor block with its substrate (the block entity's model data reaches the client). */
    private void checkInside() {
        int s = region.scale();
        BlockPos ledge = region.toWorld(s + 3, s - 1, 3);
        BlockState st = mc.level.getBlockState(ledge);
        if (!st.is(ModBlocks.INTERIOR_FLOOR.get()) || !Substrate.isFloor(st)) problem("inside, the terrace is " + st);
        else if (!(mc.level.getBlockEntity(ledge) instanceof org.overengineer.bettacraft.tank.interior.InteriorFloorBlockEntity be) || !be.substrate().is(Blocks.GRAVEL)) {
            problem("inside, the terrace shows no gravel");
        }
    }

    private void problem(String what) {
        problems++;
        LOGGER.error("[smoketest] M80.4 FAIL: {}", what);
    }

    private void look(double x, double eyeY, double z, float yaw, float pitch) {
        server(p -> p.teleportTo(p.level(), x, eyeY - p.getEyeHeight(), z, java.util.Set.of(), yaw, pitch, false));
    }

    /** The player in the interior with the eye at local (x, y, z), looking at the centre of local block (tx, ty, tz). */
    private void stand(ServerPlayer p, double x, double y, double z, int tx, int ty, int tz) {
        ServerLevel in = InteriorManager.interiorLevel(p.level().getServer());
        if (in == null || region == null) return;
        Vec3 eye = new Vec3(region.originX() + x, InteriorRegion.BASE_Y + y, region.originZ() + z);
        Vec3 target = Vec3.atCenterOf(region.toWorld(tx, ty, tz));
        Vec3 d = target.subtract(eye);
        float yaw = (float) Math.toDegrees(Math.atan2(-d.x, d.z));
        float pitch = (float) -Math.toDegrees(Math.atan2(d.y, Math.hypot(d.x, d.z)));
        p.teleportTo(in, eye.x, eye.y - p.getEyeHeight(), eye.z, java.util.Set.of(), yaw, pitch, false);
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
        mc.gui.toastManager().clear();
        if (steps.isEmpty()) return true;
        Step st = steps.peek();
        if (wait < st.delay()) {
            wait++;
            return false;
        }
        wait = 0;
        steps.poll();
        try {
            st.action().run();
        } catch (RuntimeException e) {
            problem("step failed: " + e);
            LOGGER.error("[smoketest] M80.4 step", e);
        }
        return false;
    }

    private void server(Consumer<ServerPlayer> action) {
        var server = mc.getSingleplayerServer();
        server.execute(() -> action.accept(server.getPlayerList().getPlayers().getFirst()));
    }

    private void shot(String name) {
        Screenshot.grab(mc.gameDirectory, "bettacraft_m804_" + name + ".png", mc.gameRenderer.mainRenderTarget(), 1, c -> {});
    }
}
