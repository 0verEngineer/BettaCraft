package org.overengineer.bettacraft.client;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.List;
import java.util.function.Consumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.overengineer.bettacraft.client.interior.MiniaturePlants;
import org.overengineer.bettacraft.client.interior.PlantMeshRenderer;
import org.overengineer.bettacraft.command.DevShowcaseM796Epi;
import org.overengineer.bettacraft.plants.AttachedPlantBlock;
import org.overengineer.bettacraft.plants.InteriorPlant;
import org.overengineer.bettacraft.tank.TankBlockEntity;
import org.overengineer.bettacraft.tank.interior.InteriorManager;
import org.overengineer.bettacraft.tank.interior.InteriorRegion;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * M79.6 part epi client smoke ({@code -Psmoketestm796epi}, NeoForge and Fabric, background window): the showcase tank of
 * {@link DevShowcaseM796Epi} (epiphytes and mosses on the north, east and west faces of a stone, on a log, under a roof, on the
 * side of a gravel heap, one upright for comparison). Checks the faces of the plants on the client (their blocks in the
 * miniature's copy carry the face), the miniature drawing their meshes, and inside the interior the meshes of the side plants.
 * Screenshots {@code run/screenshots/bettacraft_m796epi_*.png}: outside from the front, the east, above and far away (the voxels),
 * inside at the stone, at its east face and under the roof.
 */
final class DevClientSmokeM796Epi {
    private static final Logger LOGGER = LoggerFactory.getLogger("bettacraft/smoketest");

    private record Step(int delay, Runnable action) {}

    private final Minecraft mc = Minecraft.getInstance();
    private final Deque<Step> steps = new ArrayDeque<>();
    private int wait;
    private int problems;
    private volatile BlockPos base;
    private volatile InteriorRegion region;
    private volatile List<InteriorPlant> plants = List.of();
    /** {@code -Pm796pack=<pack.zip>}: the shots with this Iris shader pack (with {@code -Pshaders}); restored at the end. */
    private static final String PACK = System.getProperty("bettacraft.smoketest.m796pack", "");
    private String oldPack;
    private boolean oldEnabled;

    DevClientSmokeM796Epi() {
        then(1, () -> {
            mc.getTutorial().setStep(net.minecraft.client.tutorial.TutorialSteps.NONE);
            org.overengineer.bettacraft.client.DevHud.setHidden(mc, true);
            if (!PACK.isEmpty()) iris(PACK, true);
            server(this::build);
        });
        then(100, () -> {
            if (base == null) problem("the scene was not built");
        });
        // outside: from the front (north), the east, above, far away
        then(1, () -> look(base.getX() + 2.0, base.getY() + 1.1, base.getZ() - 3.2, 0F, 8F));
        then(80, () -> {
            if (MiniaturePlants.lastDrawn <= 0) problem("the miniature draws no plant meshes outside");
            LOGGER.info("[smoketest] M79.6 epi: {} plant meshes drawn outside", MiniaturePlants.lastDrawn);
            shot("outside_front");
        });
        then(1, () -> look(base.getX() + 1.4, base.getY() + 1.0, base.getZ() - 1.4, 0F, 6F));
        then(40, () -> shot("outside_front_near"));
        then(1, () -> look(base.getX() + 7.0, base.getY() + 1.2, base.getZ() + 1.5, 90F, 8F));
        then(40, () -> shot("outside_east"));
        then(1, () -> look(base.getX() + 2.0, base.getY() + 5.0, base.getZ() + 1.5, 0F, 89F));
        then(40, () -> shot("outside_top"));
        then(1, () -> look(base.getX() + 2.0, base.getY() + 3.0, base.getZ() - 40, 0F, 3F));
        then(60, () -> shot("outside_far"));
        // the faces of the plants in the client's copy of the interior (the miniature's blocks)
        then(1, () -> checkClientFaces());
        // inside: in front of the stone's north face, at its east face, under the roof
        then(1, () -> server(p -> {
            InteriorManager.enter(p, base);
            stand(p, 25.5, 9, 6, 25, 9, 19);
        }));
        then(100, () -> {
            if (!InteriorManager.isInterior(mc.level)) problem("not in the interior");
            insideMeshes();
            shot("inside_front");
        });
        then(1, () -> server(p -> stand(p, 44, 9, 24.5, 32, 7, 24)));
        then(60, () -> shot("inside_east"));
        then(1, () -> server(p -> stand(p, 46.5, 12, 12, 46, 21, 22)));
        then(60, () -> shot("inside_under_roof"));
        then(1, () -> server(p -> stand(p, 8, 10, 1, 7, 12, 8)));
        then(60, () -> shot("inside_log"));
        then(1, () -> server(p -> stand(p, 51, 6, 2, 44, 2, 6)));
        then(60, () -> shot("inside_heap"));
        then(1, () -> {
            org.overengineer.bettacraft.client.DevHud.setHidden(mc, false);
            server(InteriorManager::leave);
            if (oldPack != null) iris(oldPack.isEmpty() ? null : oldPack, oldEnabled);
        });
        then(40, () -> LOGGER.info("[smoketest] M79.6 epi done: {} problem(s)", problems));
    }

    int problems() {
        return problems;
    }

    private void build(ServerPlayer p) {
        ServerLevel level = p.level();
        level.getGameRules().set(net.minecraft.world.level.gamerules.GameRules.ADVANCE_TIME, false, level.getServer());
        org.overengineer.bettacraft.gametest.framework.DevTime.set(level, 6000);
        BlockPos b = p.blockPosition().offset(-1, 0, 6);
        for (BlockPos q : BlockPos.betweenClosed(b.offset(-3, -1, -6), b.offset(8, 5, 6))) {
            level.setBlock(q, q.getY() < b.getY() ? Blocks.SMOOTH_STONE.defaultBlockState() : Blocks.AIR.defaultBlockState(), 2);
        }
        p.getAbilities().mayfly = true;
        p.getAbilities().flying = true;
        p.onUpdateAbilities();
        TankBlockEntity c = DevShowcaseM796Epi.tank(level, b);
        region = InteriorManager.ensureRegion(level, c);
        ServerLevel in = InteriorManager.interiorLevel(level.getServer());
        List<InteriorPlant> list = new java.util.ArrayList<>();
        for (DevShowcaseM796Epi.Spot s : DevShowcaseM796Epi.SPOTS) {
            InteriorPlant pl = region.plants().at(s.x(), s.y(), s.z());
            list.add(pl);
            if (pl == null || pl.face != s.face() || !pl.fullGrown()) {
                problem("plant " + s + " on the server: " + pl);
                continue;
            }
            BlockState root = in.getBlockState(region.toWorld(s.x(), s.y(), s.z()));
            if (AttachedPlantBlock.attach(root) != s.face()) problem("root block of " + s + ": " + root);
        }
        plants = list;
        base = b;
        LOGGER.info("[smoketest] M79.6 epi scene: tank at {}, region {}, {} plants", b, region.id(), region.plants().size());
    }

    /** The client's copy of the interior (the miniature) holds the turned blocks of every side plant. */
    private void checkClientFaces() {
        var cr = org.overengineer.bettacraft.client.interior.ClientInteriorCache.get(region.id());
        if (cr == null) {
            problem("no client copy of the interior");
            return;
        }
        int ok = 0;
        for (DevShowcaseM796Epi.Spot s : DevShowcaseM796Epi.SPOTS) {
            BlockState st = cr.get(s.x(), s.y(), s.z());
            if (AttachedPlantBlock.attach(st) != s.face() || !(st.getBlock() instanceof AttachedPlantBlock)) problem("client block of " + s + ": " + st);
            else ok++;
        }
        LOGGER.info("[smoketest] M79.6 epi: {} of {} plants face the right way in the client's copy", ok, DevShowcaseM796Epi.SPOTS.size());
    }

    /** Inside: every plant of the scene has its mesh (built from its root, turned). */
    private void insideMeshes() {
        int with = 0;
        for (DevShowcaseM796Epi.Spot s : DevShowcaseM796Epi.SPOTS) {
            BlockPos root = region.toWorld(s.x(), s.y(), s.z());
            if (PlantMeshRenderer.meshBlocks(root) > 1) with++;
            else problem("no mesh inside for " + s + " (" + PlantMeshRenderer.meshBlocks(root) + ")");
        }
        LOGGER.info("[smoketest] M79.6 epi: {} of {} plants have their mesh inside", with, DevShowcaseM796Epi.SPOTS.size());
    }

    private void problem(String what) {
        problems++;
        LOGGER.error("[smoketest] M79.6 epi FAIL: {}", what);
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
            LOGGER.error("[smoketest] M79.6 epi step", e);
        }
        return false;
    }

    private void server(Consumer<ServerPlayer> action) {
        var server = mc.getSingleplayerServer();
        server.execute(() -> action.accept(server.getPlayerList().getPlayers().getFirst()));
    }

    private void shot(String name) {
        String tag = PACK.isEmpty() ? "" : "_" + PACK.replaceAll("[^A-Za-z]", "").toLowerCase(java.util.Locale.ROOT);
        Screenshot.grab(mc.gameDirectory, "bettacraft_m796epi_" + name + tag + ".png", mc.gameRenderer.mainRenderTarget(), 1, c -> {});
    }

    /** Switches Iris (when installed) to a pack; the first call remembers the old settings. */
    private void iris(String pack, boolean enabled) {
        Class<?> c;
        try {
            c = Class.forName("net.irisshaders.iris.Iris");
        } catch (Throwable t) {
            problem("-Pm796pack without Iris (add -Pshaders)");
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
            LOGGER.info("[smoketest] M79.6 epi Iris pack {} ({})", pack, enabled);
        } catch (Throwable t) {
            problem("could not switch Iris to " + pack + ": " + t);
        }
    }
}
