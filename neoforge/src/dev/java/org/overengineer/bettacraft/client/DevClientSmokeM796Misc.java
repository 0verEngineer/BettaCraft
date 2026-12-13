package org.overengineer.bettacraft.client;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.function.Consumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import org.overengineer.bettacraft.config.ClientConfig;
import org.overengineer.bettacraft.entity.RenderReach;
import org.overengineer.bettacraft.entity.betta.LifeStage;
import org.overengineer.bettacraft.entity.tankmate.TankmateEntity;
import org.overengineer.bettacraft.registry.ModBlocks;
import org.overengineer.bettacraft.tank.TankBlockEntity;
import org.overengineer.bettacraft.tank.TankInteractions;
import org.overengineer.bettacraft.tank.TankMultiblock;
import org.overengineer.bettacraft.tank.TankWaterVolume;
import org.overengineer.bettacraft.tankmates.TankmateBreeding;
import org.overengineer.bettacraft.tankmates.TankmateGenes;
import org.overengineer.bettacraft.tankmates.TankmateSpecies;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * M79.6 client smoke ({@code -Psmoketestm796misc}, NeoForge and Fabric, background window): the minimum render distance of
 * small animals. A 3 x 2 x 2 tank with ember tetra fry (hitbox a few hundredths of a block: vanilla drew them up to about
 * three blocks) and one adult, the camera 7 blocks away. With {@code render.smallAnimalRenderDistance} 8 every fry is drawn
 * (the client's entities say so, and the level renderer draws more entities than with the option at 0, where they vanish);
 * screenshots {@code run/screenshots/bettacraft_m796misc_*.png} (zoomed in, both settings, and the wide view).
 */
final class DevClientSmokeM796Misc {
    private static final Logger LOGGER = LoggerFactory.getLogger("bettacraft/smoketest");
    private static final int FRY = 5;
    private static final double DISTANCE = 7;

    private record Step(int delay, Runnable action) {}

    private final Minecraft mc = Minecraft.getInstance();
    private final Deque<Step> steps = new ArrayDeque<>();
    private int wait;
    private int problems;
    private volatile BlockPos base;
    private int fov;
    private final int[] drawn = new int[2];
    private int vanillaDrawn;

    DevClientSmokeM796Misc() {
        then(1, () -> {
            mc.getTutorial().setStep(net.minecraft.client.tutorial.TutorialSteps.NONE);
            fov = mc.options.fov().get();
            server(this::build);
        });
        then(80, () -> {
            if (base == null) problem("the scene was not built");
        });
        // the camera 7 blocks south of the tank's middle, at the height of the fry
        then(1, () -> {
            hookStats();
            look(base.getX() + 1.5, base.getY() + 1.0, base.getZ() + 2 + DISTANCE, 180F, 0F);
        });
        then(40, () -> {
            org.overengineer.bettacraft.client.DevHud.setHidden(mc, true);
            ClientConfig.SMALL_ANIMAL_RENDER_DISTANCE.set(8);
            mc.options.fov().set(30);
        });
        then(20, () -> {
            checkEntities(8);
            drawn[0] = renderedEntities();
            shot("fry_8_zoom");
        });
        then(1, () -> ClientConfig.SMALL_ANIMAL_RENDER_DISTANCE.set(0));
        then(20, () -> {
            checkEntities(0);
            drawn[1] = renderedEntities();
            shot("fry_0_zoom");
            LOGGER.info("[smoketest] M79.6 entities drawn at {} blocks: {} with the option at 8, {} at 0 (vanilla)", DISTANCE, drawn[0], drawn[1]);
            if (drawn[0] - drawn[1] < FRY - vanillaDrawn) problem("the level renderer drew " + drawn[0] + " entities at 8 and " + drawn[1] + " at 0: the " + FRY + " fry should make the difference");
        });
        then(1, () -> {
            ClientConfig.SMALL_ANIMAL_RENDER_DISTANCE.set(8);
            mc.options.fov().set(fov);
        });
        then(20, () -> shot("fry_8_wide"));
        // the question before an empty bucket takes the last water (M79.6 item 4), as the server's payload opens it
        then(1, () -> {
            org.overengineer.bettacraft.client.DevHud.setHidden(mc, false);
            org.overengineer.bettacraft.client.screen.ConfirmEmptyScreen.lastWater(new org.overengineer.bettacraft.network.LastWaterPayload(
                    new org.overengineer.bettacraft.network.TankActionPayload(0, org.overengineer.bettacraft.tank.menu.TankActions.TAKE_OUT, 0, "", java.util.Optional.empty()),
                    net.minecraft.network.chat.Component.translatable("gui.bettacraft.last_water.text", "Ember Tetra", 3)));
        });
        then(10, () -> {
            var sc = org.overengineer.bettacraft.client.screen.ConfirmEmptyScreen.last;
            if (!(mc.gui.screen() instanceof org.overengineer.bettacraft.client.screen.ConfirmEmptyScreen) || sc == null || !sc.textAboveButtons()) problem("the last-water question: " + mc.gui.screen());
            shot("last_water_question");
        });
        then(1, () -> {
            if (mc.gui.screen() instanceof org.overengineer.bettacraft.client.screen.ConfirmEmptyScreen sc) sc.cancel();
        });
        then(5, () -> {
            if (mc.gui.screen() != null) problem("Cancel left a screen open: " + mc.gui.screen());
            LOGGER.info("[smoketest] M79.6 misc done ({} problems)", problems);
        });
    }

    /** Every fry on the client is drawn at the camera's distance with the option at {@code option} blocks (0: none of them). */
    private void checkEntities(int option) {
        Vec3 cam = mc.gameRenderer.mainCamera().position();
        List<String> seen = new ArrayList<>();
        int fry = 0, drawnFry = 0, vanillaFry = 0;
        for (Entity e : mc.level.entitiesForRendering()) {
            if (!(e instanceof TankmateEntity m) || m.lifeStage() != LifeStage.FRY) continue;
            fry++;
            double d2 = e.distanceToSqr(cam);
            boolean draws = e.shouldRenderAtSqrDistance(d2);
            if (draws) drawnFry++;
            if (d2 < Math.pow(RenderReach.reach(e.getBoundingBox().getSize(), Entity.getViewScale(), 0), 2)) vanillaFry++;
            seen.add(String.format(java.util.Locale.ROOT, "%.2f blocks, box %.3f, vanilla reach %.2f, drawn %s", Math.sqrt(d2), e.getBoundingBox().getSize(),
                    RenderReach.reach(e.getBoundingBox().getSize(), Entity.getViewScale(), 0), draws));
        }
        LOGGER.info("[smoketest] M79.6 option {} (view scale {}): {} fry, {} drawn, {} by vanilla's rule: {}", option, Entity.getViewScale(), fry, drawnFry, vanillaFry, seen);
        vanillaDrawn = vanillaFry;
        if (fry != FRY) problem("fry on the client: " + fry + " (want " + FRY + ")");
        if (option > 0 && drawnFry != fry) problem("with the option at " + option + " only " + drawnFry + " of " + fry + " fry are drawn");
        if (option == 0 && drawnFry != vanillaFry) problem("with the option at 0 " + drawnFry + " fry are drawn, vanilla's rule draws " + vanillaFry);
        if (option == 0 && vanillaFry > 0) LOGGER.warn("[smoketest] M79.6 the view scale {} lets vanilla draw {} fry at {} blocks already", Entity.getViewScale(), vanillaFry, DISTANCE);
    }

    /**
     * 26.3: the entity statistics count the render states of the frame being drawn and are empty between frames, so they are
     * taken while the frame is drawn (after its block entities).
     */
    private static volatile String frameStats;
    private static boolean statsHooked;

    private static void hookStats() {
        if (statsHooked) return;
        statsHooked = true;
        org.overengineer.bettacraft.platform.client.ClientEvents.RENDER_LEVEL.add(e -> {
            if (e.getStage() == org.overengineer.bettacraft.platform.client.RenderLevelStageEvent.Stage.AFTER_BLOCK_ENTITIES) {
                frameStats = net.minecraft.client.Minecraft.getInstance().levelExtractor.entityStatistics();
            }
        });
    }

    /** The entities the level renderer drew in the last frame ("E: drawn/total" of the debug screen). */
    private int renderedEntities() {
        hookStats();
        String s = frameStats != null ? frameStats : mc.levelExtractor.entityStatistics();
        try {
            return Integer.parseInt(s.substring(s.indexOf("E: ") + 3, s.indexOf('/')));
        } catch (RuntimeException e) {
            problem("cannot read the entity statistics: " + s);
            return -1;
        }
    }

    // ------------------------------------------------------------------ the scene

    private void build(ServerPlayer p) {
        ServerLevel level = p.level();
        BlockPos b = p.blockPosition().offset(-1, 1, -14);
        for (BlockPos q : BlockPos.betweenClosed(b.offset(-4, -1, -4), b.offset(6, 5, 12)))
            level.setBlock(q, q.getY() < b.getY() ? Blocks.SMOOTH_STONE.defaultBlockState() : Blocks.AIR.defaultBlockState(), 2);
        List<BlockPos> blocks = new ArrayList<>();
        for (int y = 0; y < 2; y++) for (int z = 0; z < 2; z++) for (int x = 0; x < 3; x++) blocks.add(b.offset(x, y, z));
        for (BlockPos q : blocks) level.setBlock(q, ModBlocks.TANK.get().defaultBlockState(), 3);
        for (BlockPos q : blocks) TankMultiblock.onTankBlockAdded(level, q, null);
        TankBlockEntity c = TankMultiblock.getController(level, b);
        if (c == null) {
            problem("the tank did not form");
            return;
        }
        TankInteractions.changeWater(level, c, 12_000, 0F);
        c.getTank().setFront(Direction.SOUTH);
        TankWaterVolume w = new TankWaterVolume(c.getTank());
        for (int i = 0; i <= FRY; i++) {
            // the fry in a row across the front, at mid height; the last one an adult
            Vec3 at = new Vec3(w.box().minX + 0.4 + i * 0.45, w.box().minY + 0.9, w.box().maxZ - 0.35);
            TankmateEntity e = TankmateBreeding.spawn(level, c, TankmateSpecies.EMBER_TETRA, TankmateGenes.pure(TankmateSpecies.EMBER_TETRA, ""), i % 2 == 0,
                    i < FRY ? LifeStage.FRY : LifeStage.ADULT, 0, at);
            if (e == null) {
                problem("ember tetra " + i + " not spawned");
                continue;
            }
            e.health().feed();
            e.snapTo(at.x, at.y, at.z, 0F, 0F); // facing the camera's side
            SmokeFreeze.freeze(e, true);
        }
        base = b;
    }

    // ------------------------------------------------------------------ helpers

    int problems() {
        return problems;
    }

    private void problem(String what) {
        problems++;
        LOGGER.error("[smoketest] M79.6 misc FAIL: {}", what);
    }

    private void look(double x, double eyeY, double z, float yaw, float pitch) {
        server(p -> p.teleportTo(p.level(), x, eyeY - p.getEyeHeight(), z, java.util.Set.of(), yaw, pitch, false));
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
        Screenshot.grab(mc.gameDirectory, "bettacraft_m796misc_" + name + ".png", mc.gameRenderer.mainRenderTarget(), 1, c -> {});
    }
}
