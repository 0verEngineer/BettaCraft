package org.overengineer.bettacraft.client;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import java.util.function.Consumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.overengineer.bettacraft.client.render.BlockEntityCull;
import org.overengineer.bettacraft.client.render.MonitorRenderer;
import org.overengineer.bettacraft.client.render.RenderCost;
import org.overengineer.bettacraft.equipment.CabinetBlock;
import org.overengineer.bettacraft.equipment.CabinetBlockEntity;
import org.overengineer.bettacraft.equipment.ExternalFilterBlock;
import org.overengineer.bettacraft.monitor.MonitorBlock;
import org.overengineer.bettacraft.monitor.MonitorBlockEntity;
import org.overengineer.bettacraft.monitor.MonitorSync;
import org.overengineer.bettacraft.registry.ModBlocks;
import org.overengineer.bettacraft.registry.ModItems;
import org.overengineer.bettacraft.tank.TankBlockEntity;
import org.overengineer.bettacraft.tank.TankInteractions;
import org.overengineer.bettacraft.tank.TankMultiblock;
import org.overengineer.bettacraft.tank.plants.FloatingPlantType;
import org.overengineer.bettacraft.tank.plants.TankPlants;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * M76 client smoke ({@code -Psmoketestm76}, NeoForge and Fabric, background window): the render cost of our block entity renderers
 * that draw off screen ({@link RenderCost}: the filters' hoses and jets, the air hoses, the monitor, the tank controllers) in a scene
 * of four tanks on cabinets with external filters, air pumps and floating plants and a monitor wall of 4 x 3 showing them. Three
 * phases of five seconds each: as before M76 (second draws in the same frame not skipped, the dashboard worked out every frame), with
 * the guard against second draws, and with the kept dashboard. Logged per renderer and phase: draws, skipped second draws and
 * view-culled draws per frame and the time per frame. Checks: with the guard no block entity is drawn more than once a frame (Fabric
 * drew them twice, MC-112730), the kept dashboard is worked out again only when new data comes, and it looks the same as the one worked
 * out every frame (pictures of the monitor compared). Screenshots {@code run/screenshots/bettacraft_m76_*.png}.
 */
final class DevClientSmokeM76 {
    private static final Logger LOGGER = LoggerFactory.getLogger("bettacraft/smoketest");
    private static final int SETUPS = 4, PHASE_TICKS = 100;

    private record Step(int delay, Runnable action) {}

    private final Minecraft mc = Minecraft.getInstance();
    private final Deque<Step> steps = new ArrayDeque<>();
    private int wait;
    private int problems;
    private BlockPos base;
    private BlockPos monitor;
    private long levelFrames0, ticks0;
    private int rebuilds0;
    /** The block entities of each kind in the scene (the most draws a frame with the guard). */
    private final int[] count = new int[RenderCost.Kind.values().length];
    private final StringBuilder table = new StringBuilder();
    private final List<UUID> tanks = new ArrayList<>();

    DevClientSmokeM76() {
        then(1, () -> {
            mc.getTutorial().setStep(net.minecraft.client.tutorial.TutorialSteps.NONE);
            mc.options.hideGui = true;
            server(this::build);
        });
        then(100, () -> {
            if (base == null) problem("the scene was not built");
            else LOGGER.info("[smoketest] M76 scene at {}: {} filters/cabinets, {} air pumps, {} monitor, {} tanks", base, count[0], count[1], count[2], count[3]);
        });
        // the whole scene in view
        then(1, () -> look(base.getX() + 10, base.getY() + 8, base.getZ() - 22, 0F, 15F));
        then(60, () -> {
            if (!(mc.level.getBlockEntity(monitor) instanceof MonitorBlockEntity m) || m.clientTanks.isEmpty()) problem("the monitor has no data");
            shot("scene");
        });
        phase("old", true, true);
        phase("guard", false, true);
        phase("new", false, false);
        // the dashboard kept and worked out every frame look the same (in front of the monitor)
        then(1, () -> look(base.getX() - 6.0, base.getY() + 1.5, base.getZ() - 3.6, 0F, 0F));
        then(60, () -> {});
        compareDashboard();
        alarmBlinks();
        then(5, () -> {
            BlockEntityCull.repeatGuardOffForTest = false;
            MonitorRenderer.cacheOffForTest = false;
            mc.options.hideGui = false;
            LOGGER.info("[smoketest] M76 render cost per frame (loader {}):\n{}", fabric() ? "fabric" : "neoforge", table);
            LOGGER.info("[smoketest] M76 done: {} problem(s)", problems);
        });
    }

    private static boolean fabric() {
        return Boolean.getBoolean("bettacraft.smoketest.fabric");
    }

    // ------------------------------------------------------------------ the phases

    private void phase(String name, boolean guardOff, boolean cacheOff) {
        then(1, () -> {
            BlockEntityCull.repeatGuardOffForTest = guardOff;
            MonitorRenderer.cacheOffForTest = cacheOff;
        });
        then(20, () -> {
            RenderCost.reset();
            levelFrames0 = BlockEntityCull.levelFrames;
            ticks0 = mc.level.getGameTime();
            rebuilds0 = MonitorRenderer.rebuilds;
        });
        then(PHASE_TICKS, () -> {
            long frames = Math.max(1, BlockEntityCull.levelFrames - levelFrames0);
            long ticks = Math.max(1, mc.level.getGameTime() - ticks0);
            int rebuilds = MonitorRenderer.rebuilds - rebuilds0;
            double total = 0;
            for (RenderCost.Kind k : RenderCost.Kind.values()) {
                int i = k.ordinal();
                double draws = RenderCost.DRAWS[i] / (double) frames, repeats = RenderCost.REPEATS[i] / (double) frames,
                        culled = RenderCost.CULLED[i] / (double) frames, us = RenderCost.NANOS[i] / 1e3 / frames;
                total += us;
                String line = String.format(Locale.ROOT, "%-6s %-9s %3d block entities: %6.2f draws, %6.2f second draws skipped, %5.2f culled, %8.1f us",
                        name, k.name().toLowerCase(Locale.ROOT), count[i], draws, repeats, culled, us);
                table.append(line).append('\n');
                LOGGER.info("[smoketest] M76 {}", line);
                if (!guardOff && draws > count[i] + 0.05) problem(name + ": " + k + " drawn " + draws + " times a frame, " + count[i] + " block entities (second draws)");
                if (RenderCost.DRAWS[i] == 0) problem(name + ": no " + k + " was drawn");
            }
            String sum = String.format(Locale.ROOT, "%-6s all       %d frames in %d ticks (%.0f fps): %.1f us per frame; dashboard worked out %d times", name, frames, ticks,
                    frames * 20.0 / ticks, total, rebuilds);
            table.append(sum).append('\n');
            LOGGER.info("[smoketest] M76 {}", sum);
            // the kept dashboard: worked out again for new data only (the monitor sends once a second), not every frame
            if (!cacheOff && rebuilds > ticks / MonitorSync.INTERVAL + 3) problem(name + ": the dashboard was worked out " + rebuilds + " times in " + ticks + " ticks");
            if (!cacheOff && frames > 3L * rebuilds && rebuilds == 0) LOGGER.info("[smoketest] M76 {}: the dashboard was kept the whole phase", name);
        });
    }

    /**
     * The monitor from the front with the kept dashboard, with the one worked out every frame, and kept again: the two kept pictures
     * tell how much moves by itself (nothing on the screen should); the other one may not differ from them by more than that.
     */
    private void compareDashboard() {
        Shot[] img = new Shot[3];
        then(1, () -> MonitorRenderer.cacheOffForTest = false);
        then(3, () -> grab("dashboard_kept", img, 0));
        then(1, () -> MonitorRenderer.cacheOffForTest = true);
        then(3, () -> grab("dashboard_every_frame", img, 1));
        then(1, () -> MonitorRenderer.cacheOffForTest = false);
        then(3, () -> grab("dashboard_kept2", img, 2));
        then(3, () -> { // 1.21.11: the pictures arrive in a callback a frame or two later
            if (img[0] == null || img[1] == null || img[2] == null) {
                problem("no pictures of the dashboard");
                return;
            }
            double noise = differ(img[0], img[2]), d1 = differ(img[0], img[1]), d2 = differ(img[2], img[1]);
            LOGGER.info("[smoketest] M76 dashboard kept vs worked out every frame: {} / {} of the pixels differ (kept vs kept: {})",
                    String.format(Locale.ROOT, "%.5f", d1), String.format(Locale.ROOT, "%.5f", d2), String.format(Locale.ROOT, "%.5f", noise));
            if (Math.min(d1, d2) > noise + 0.002) problem("the kept dashboard looks different from the one worked out every frame: " + d1 + " / " + d2 + " (noise " + noise + ")");
        });
    }

    /** The alarm tile past its limit: the kept dashboard still blinks (worked out again every half second, two pictures differ). */
    private void alarmBlinks() {
        Shot[] img = new Shot[4];
        int[] r0 = new int[1];
        then(1, () -> server(p -> {
            if (p.level().getBlockEntity(monitor) instanceof MonitorBlockEntity m) {
                TankBlockEntity t = null;
                for (int i = 0; i < SETUPS && t == null; i++) {
                    TankBlockEntity c = TankMultiblock.getController(p.level(), base.offset(i * 8, 1, 0));
                    if (c != null && c.getTank() != null && c.getTank().id().equals(tanks.get(1))) t = c;
                }
                if (t != null) t.getTank().setWaterTemp(45F);
                MonitorSync.cycle(p.level(), m);
            }
        }));
        then(40, () -> r0[0] = MonitorRenderer.rebuilds);
        then(40, () -> {
            int n = MonitorRenderer.rebuilds - r0[0];
            LOGGER.info("[smoketest] M76 alarm past its limit: the dashboard worked out {} times in 40 ticks (blinking)", n);
            if (n < 5) problem("the alarm tile does not blink: " + n + " new dashboards in 40 ticks");
        });
        // 1.21.11: the pictures arrive in a callback; four of them a quarter second apart (the tile turns red every half second)
        for (int i = 0; i < 4; i++) {
            int k = i;
            then(i == 0 ? 1 : 5, () -> {
                LOGGER.info("[smoketest] M76 alarm picture {} at game time {}", k, mc.level == null ? -1 : mc.level.getGameTime());
                grab("dashboard_alarm_" + (char) ('a' + k), img, k);
            });
        }
        then(5, () -> {
            double d = 0;
            for (int i = 0; i < 4; i++) for (int j = i + 1; j < 4; j++) if (img[i] != null && img[j] != null) d = Math.max(d, differ(img[i], img[j]));
            LOGGER.info("[smoketest] M76 alarm blink: up to {} of the pixels differ between the pictures", String.format(Locale.ROOT, "%.4f", d));
            if (d < 0.005) problem("the alarm tile looks the same over a second: " + d);
        });
    }

    /** Share of the pixels in the middle 60 %of the picture that differ by more than 8 (mean of R, G, B). */
    /** 1.21.11: the pixels (ARGB) of a picture, copied in the screenshot callback. */
    private record Shot(int width, int height, int[] px) {
        int getPixel(int x, int y) {
            return px[y * width + x];
        }
    }

    private static double differ(Shot a, Shot b) {
        int w = Math.min(a.width(), b.width()), h = Math.min(a.height(), b.height());
        int x0 = (int) (w * 0.2), x1 = (int) (w * 0.8), y0 = (int) (h * 0.2), y1 = (int) (h * 0.8);
        int n = 0, diff = 0;
        for (int y = y0; y < y1; y++)
            for (int x = x0; x < x1; x++) {
                int p = a.getPixel(x, y), q = b.getPixel(x, y);
                int dd = Math.abs((p >> 16 & 255) - (q >> 16 & 255)) + Math.abs((p >> 8 & 255) - (q >> 8 & 255)) + Math.abs((p & 255) - (q & 255));
                n++;
                if (dd / 3 > 8) diff++;
            }
        return diff / (double) Math.max(1, n);
    }

    /** 1.21.11: the picture arrives in a callback (a frame or two later); a copy of its pixels goes into {@code into[i]}. */
    private void grab(String name, Shot[] into, int i) {
        Screenshot.takeScreenshot(mc.getMainRenderTarget(), 1, img -> {
            try {
                java.io.File dir = new java.io.File(mc.gameDirectory, "screenshots");
                dir.mkdirs();
                img.writeToFile(new java.io.File(dir, "bettacraft_m76_" + name + ".png"));
                int w = img.getWidth(), h = img.getHeight();
                int[] px = new int[w * h];
                for (int y = 0; y < h; y++) for (int x = 0; x < w; x++) px[y * w + x] = img.getPixel(x, y);
                into[i] = new Shot(w, h, px);
            } catch (Exception e) {
                problem("screenshot " + name + ": " + e);
            }
        });
    }

    // ------------------------------------------------------------------ the scene

    private void build(ServerPlayer p) {
        ServerLevel level = p.level();
        level.setDayTime(6000);
        level.setWeatherParameters(24000, 0, false, false);
        level.getGameRules().set(net.minecraft.world.level.gamerules.GameRules.ADVANCE_TIME, false, level.getServer());
        level.getGameRules().set(net.minecraft.world.level.gamerules.GameRules.SPAWN_MOBS, false, level.getServer());
        p.getAbilities().flying = true;
        p.onUpdateAbilities();
        BlockPos b = p.blockPosition().offset(-12, 0, 14);
        for (int x = -10; x <= 40; x++) for (int z = -6; z <= 10; z++) {
            level.setBlock(b.offset(x, -1, z), Blocks.SMOOTH_QUARTZ.defaultBlockState(), 2);
            for (int y = 0; y < 8; y++) level.setBlock(b.offset(x, y, z), Blocks.AIR.defaultBlockState(), 2);
        }
        UUID me = p.getUUID();
        RandomSource r = RandomSource.create(7600);
        BlockState cab = ModBlocks.CABINET.get().defaultBlockState().setValue(CabinetBlock.FACING, Direction.NORTH);
        for (int i = 0; i < SETUPS; i++) {
            BlockPos o = b.offset(i * 8, 0, 0);
            // three cabinets, a tank of 3 x 2 x 2 on them; the middle cabinet holds a filter and an air pump
            for (int x = 0; x < 3; x++) level.setBlock(o.offset(x, 0, 0), cab, 3);
            for (int x = 0; x < 3; x++) level.setBlock(o.offset(x, 0, 1), cab, 3);
            TankBlockEntity t = tank(level, o.offset(0, 1, 0), me);
            t.getTank().setName("M76 tank " + (i + 1));
            tanks.add(t.getTank().id());
            if (level.getBlockEntity(o.offset(1, 0, 0)) instanceof CabinetBlockEntity c) {
                c.items().setStackInSlot(CabinetBlockEntity.FILTER_SLOT, new ItemStack(ModItems.EXTERNAL_FILTER.get()));
                c.items().setStackInSlot(CabinetBlockEntity.AIR_PUMP_SLOT, new ItemStack(ModItems.AIR_PUMP.get()));
                org.overengineer.bettacraft.tank.TankEquipment.invalidate(t);
            }
            // an external filter at the east side, an air pump at the west side and one on the tank
            level.setBlock(o.offset(3, 0, 0), Blocks.SMOOTH_STONE.defaultBlockState(), 3);
            level.setBlock(o.offset(3, 1, 0), ModBlocks.EXTERNAL_FILTER.get().defaultBlockState().setValue(ExternalFilterBlock.FACING, Direction.WEST), 3);
            level.setBlock(o.offset(-1, 0, 0), Blocks.SMOOTH_STONE.defaultBlockState(), 3);
            level.setBlock(o.offset(-1, 1, 0), ModBlocks.AIR_PUMP.get().defaultBlockState(), 3);
            level.setBlock(o.offset(2, 3, 1), ModBlocks.AIR_PUMP.get().defaultBlockState(), 3);
            var min = t.getTank().min();
            for (int k = 0; k < 12; k++) {
                TankPlants.add(t, k % 2 == 0 ? FloatingPlantType.SALVINIA : FloatingPlantType.DUCKWEED, min.getX() + 0.5 + r.nextDouble() * 2, min.getZ() + 0.5 + r.nextDouble(),
                        0.8F, r.nextFloat() * 360F);
            }
            t.markTankChanged();
        }
        count[RenderCost.Kind.FILTER.ordinal()] = SETUPS * 7; // six cabinets and one external filter each
        count[RenderCost.Kind.AIR_HOSE.ordinal()] = SETUPS * 2;
        count[RenderCost.Kind.MONITOR.ordinal()] = 1;
        count[RenderCost.Kind.TANK.ordinal()] = SETUPS;
        // a monitor wall of 4 x 3 west of the tanks, facing north
        BlockPos m = b.offset(-8, 0, 0);
        for (int y = 0; y < 3; y++) for (int x = 0; x < 4; x++) {
            level.setBlock(m.offset(x, y, 0), ModBlocks.MONITOR.get().defaultBlockState().setValue(MonitorBlock.FACING, Direction.NORTH), 3);
        }
        // the controller is the top left block as seen from the front (north): the east end of the top row
        monitor = m.offset(3, 2, 0);
        for (int y = 0; y < 3; y++) for (int x = 0; x < 4; x++) {
            if (level.getBlockEntity(m.offset(x, y, 0)) instanceof MonitorBlockEntity be && be.isController()) {
                monitor = m.offset(x, y, 0);
                MonitorSync.discover(level, be);
                // every kind of tile (the kept dashboard is compared with the one worked out every frame); the alarm does not go off
                // (its blinking would differ between the pictures)
                UUID t1 = tanks.get(0), t2 = tanks.get(1);
                org.overengineer.bettacraft.monitor.DashboardLayout l = new org.overengineer.bettacraft.monitor.DashboardLayout();
                l.auto = false;
                l.tiles.add(new org.overengineer.bettacraft.monitor.DashboardTile(l.nextId++, 0, 0, 4, 6, org.overengineer.bettacraft.monitor.DashboardTile.STATUS, t1));
                l.tiles.add(new org.overengineer.bettacraft.monitor.DashboardTile(l.nextId++, 4, 0, 4, 6, org.overengineer.bettacraft.monitor.DashboardTile.ANIMALS, t1));
                l.tiles.add(new org.overengineer.bettacraft.monitor.DashboardTile(l.nextId++, 8, 0, 4, 6, org.overengineer.bettacraft.monitor.DashboardTile.DEVICES, t1));
                l.tiles.add(new org.overengineer.bettacraft.monitor.DashboardTile(l.nextId++, 12, 0, 4, 6, org.overengineer.bettacraft.monitor.DashboardTile.LOG, null));
                l.tiles.add(org.overengineer.bettacraft.monitor.DashboardTile.graph(l.nextId++, 0, 6, 8, 6, t1, 1, org.overengineer.bettacraft.monitor.MonitorValue.TEMPERATURE,
                        org.overengineer.bettacraft.monitor.MonitorValue.WATER_QUALITY));
                l.tiles.add(org.overengineer.bettacraft.monitor.DashboardTile.value(l.nextId++, 8, 6, 4, 6, t2, org.overengineer.bettacraft.monitor.MonitorValue.TEMPERATURE, true));
                l.tiles.add(org.overengineer.bettacraft.monitor.DashboardTile.alarm(l.nextId++, 12, 6, 4, 6, t2, org.overengineer.bettacraft.monitor.MonitorValue.TEMPERATURE, false, 40F, false));
                be.setLayout(l);
                MonitorSync.cycle(level, be);
            }
        }
        base = b;
    }

    private static TankBlockEntity tank(ServerLevel level, BlockPos min, UUID owner) {
        List<BlockPos> blocks = new ArrayList<>();
        for (int y = 0; y < 2; y++) for (int z = 0; z < 2; z++) for (int x = 0; x < 3; x++) blocks.add(min.offset(x, y, z));
        for (BlockPos pos : blocks) level.setBlock(pos, ModBlocks.TANK.get().defaultBlockState(), 3);
        for (BlockPos pos : blocks) TankMultiblock.onTankBlockAdded(level, pos, null);
        TankBlockEntity c = TankMultiblock.getController(level, min);
        TankInteractions.changeWater(level, c, 12_000, 0F);
        c.getTank().setOwner(owner);
        c.getTank().setFront(Direction.NORTH);
        c.getTank().setWaterTemp(26F);
        c.getTank().setTargetTemp(26F);
        return c;
    }

    // ------------------------------------------------------------------ helpers

    int problems() {
        return problems;
    }

    private void problem(String what) {
        problems++;
        LOGGER.error("[smoketest] M76 FAIL: {}", what);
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
        if (mc.screen instanceof net.minecraft.client.gui.screens.PauseScreen) mc.setScreen(null);
        mc.getToastManager().clear();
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
        Screenshot.grab(mc.gameDirectory, "bettacraft_m76_" + name + ".png", mc.getMainRenderTarget(), 1, c -> {});
    }
}
