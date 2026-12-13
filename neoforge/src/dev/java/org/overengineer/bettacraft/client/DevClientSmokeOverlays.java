package org.overengineer.bettacraft.client;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.overengineer.bettacraft.command.DevOverlayScene;
import org.overengineer.bettacraft.command.DevOverlayScene.Target;
import org.overengineer.bettacraft.compat.info.InfoData;
import org.overengineer.bettacraft.compat.info.InfoLines;
import org.overengineer.bettacraft.entity.betta.BettaEntity;
import org.overengineer.bettacraft.tank.TankBlock;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * M69.5 point 12, development only: the overlay smoke ({@code runClient -Psmoketestoverlays -Poverlay=jade|wthit|top}, Fabric
 * {@code runFabricClient}). With one overlay mod alone it looks at every target of {@link DevOverlayScene} (every block of ours with
 * lines, every kind of animal), unsneaked and sneaked, reads what the mod shows out of its own tooltip model ({@link OverlayReader})
 * and checks it against what our lines are ({@link InfoData} / {@link InfoLines}) and the target's expected list:
 * <ul>
 *     <li>the name (or the tank's title) is there, every one of our lines is there;</li>
 *     <li>the short view has the sneak hint when sneaking shows more, the sneak view never has it;</li>
 *     <li>no amount of water or energy in the short view; no bar or gauge of the overlay mod on our blocks and animals;</li>
 *     <li>every block of a multiblock (tank, row of cabinets, multiblock filter) shows the same.</li>
 * </ul>
 * Results: {@code overlays/<loader>-<mod>.tsv} (what each target showed, digits masked: the overlay compare script checks that all
 * mods and both loaders say the same), {@code overlays/<loader>-<mod>-summary.txt}, screenshots in
 * {@code screenshots/overlays/<loader>-<mod>/}. {@link #problems()} counts the deviations.
 */
final class DevClientSmokeOverlays {
    private static final Logger LOGGER = LoggerFactory.getLogger("bettacraft/smoketest");
    private static final Pattern DIGITS = Pattern.compile("\\d[\\d,.]*");
    private static final Pattern AMOUNT = Pattern.compile(".*/ [\\d,]+ (mB|FE)(?!/).*");

    private static final String ONLY = System.getenv().getOrDefault("BETTACRAFT_OVERLAY_ONLY", "");

    private record Step(int delay, Runnable action) {}

    private final Minecraft mc = Minecraft.getInstance();
    private final Deque<Step> steps = new ArrayDeque<>();
    private final String mod;
    private final String tag;
    private final List<String> problems = new ArrayList<>();
    private final List<String> tsv = new ArrayList<>();
    private final Map<String, List<String>> groupLines = new LinkedHashMap<>();
    private List<Target> targets = List.of();
    private volatile CompoundTag serverData;
    private volatile boolean serverDone;
    /** M71 part D: where the player's feet stay until the next look (no falling, no sinking in water while sneaking). */
    private volatile Vec3 hold;
    /** Ports: the looked-at animal is held where it was aimed at (a frozen pond fish drifted in the water's flow and the ray missed it). */
    private volatile java.util.UUID holdEntity;
    private volatile Vec3 holdEntityPos;
    private int shot;

    DevClientSmokeOverlays() {
        String m = System.getProperty("bettacraft.smoketest.overlay", "");
        if (m.isEmpty()) {
            for (String k : List.of("jade", "wthit", "theoneprobe")) if (org.overengineer.bettacraft.platform.Platform.get().isModLoaded(k)) {
                m = k.equals("theoneprobe") ? "top" : k;
                break;
            }
        }
        mod = m;
        tag = org.overengineer.bettacraft.platform.Platform.get().loader().toLowerCase(java.util.Locale.ROOT) + "-" + mod;
        LOGGER.info("[smoketest] overlays: {} ({})", mod, tag);
        for (String k : List.of("jade", "wthit", "theoneprobe")) {
            String s = k.equals("theoneprobe") ? "top" : k;
            boolean loaded = org.overengineer.bettacraft.platform.Platform.get().isModLoaded(k);
            if (s.equals(mod) && !loaded) problem("the overlay mod " + k + " is not loaded");
            if (!s.equals(mod) && loaded) problem("another overlay mod is loaded too: " + k + " (run each one alone)");
        }
        // the pictures of an earlier run go (the target list changes)
        try (var old = Files.list(mc.gameDirectory.toPath().resolve("screenshots/overlays/" + tag))) {
            for (Path f : old.toList()) Files.deleteIfExists(f);
        } catch (IOException ignored) {
        }
        then(1, () -> server(p -> {
            targets = DevOverlayScene.build(p.level(), p.blockPosition().offset(0, 2, 40));
            p.getAbilities().flying = false;
            p.onUpdateAbilities();
            p.setNoGravity(true);
            p.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, net.minecraft.world.item.ItemStack.EMPTY);
        }));
        then(1, () -> org.overengineer.bettacraft.client.DevHud.setHidden(mc, false));
        then(60, this::plan);
    }

    int problems() {
        return problems.size();
    }

    /** The steps for every target, once the scene is there. */
    private void plan() {
        if (targets.isEmpty()) {
            problem("no targets");
            return;
        }
        var costs = org.overengineer.bettacraft.config.ServerConfig.POWER_COSTS.get();
        var now = costs;
        for (int i = 0; i < targets.size(); i++) {
            Target t = targets.get(i);
            int n = i;
            if (!ONLY.isEmpty() && !t.id.startsWith(ONLY)) continue; // M79: BETTACRAFT_OVERLAY_ONLY=pondview: only those targets
            if (t.costs != null && t.costs != now) { // M69.5 point 13: the devices without power (the care steps decide it)
                var c = t.costs;
                now = c;
                then(1, () -> server(p -> org.overengineer.bettacraft.config.ServerConfig.POWER_COSTS.set(c)));
                then(80, () -> {});
            }
            for (boolean details : new boolean[]{false, true}) {
                then(1, () -> sneak(details));
                then(1, () -> look(t));
                then(8, () -> look(t)); // again once the crouch has lowered the eyes
                then(40, () -> askServer(t));
                then(3, () -> capture(n, t, details));
            }
        }
        then(1, () -> sneak(false));
        if (now != costs) then(1, () -> server(p -> org.overengineer.bettacraft.config.ServerConfig.POWER_COSTS.set(costs)));
        then(1, this::finish);
    }

    // ------------------------------------------------------------------ looking

    /** The eye in front of the target (from its side, 1.2 blocks off), looking at its centre. */
    private void look(Target t) {
        server(p -> {
            ServerLevel level = p.level();
            Vec3 at;
            Vec3 eye;
            if (t.entity != null) {
                Entity e = level.getEntity(t.entity);
                at = e == null ? Vec3.atCenterOf(t.pos) : e.getBoundingBox().getCenter();
                holdEntity = e == null ? null : e.getUUID();
                holdEntityPos = e == null ? null : e.position();
                Direction d = t.from == null ? Direction.NORTH : t.from;
                if (t.eye != null) eye = at.add(t.eye);
                else if (d == Direction.NORTH && level.getBlockState(t.pos).getBlock() instanceof TankBlock) eye = new Vec3(at.x, at.y, t.pos.getZ() - 0.9);
                else eye = at.add(d.getStepX() * 1.6, d.getStepY() * 1.6, d.getStepZ() * 1.6);
            } else {
                holdEntity = null;
                Direction d = t.from != null ? t.from : free(level, t.pos);
                // the centre of the block's shape (a lid, a panel, a pipe port is thin: the block's centre would be missed)
                var shape = level.getBlockState(t.pos).getShape(level, t.pos);
                at = shape.isEmpty() ? Vec3.atCenterOf(t.pos) : shape.bounds().getCenter().add(t.pos.getX(), t.pos.getY(), t.pos.getZ());
                Vec3 face = Vec3.atCenterOf(t.pos).add(d.getStepX() * 0.5, d.getStepY() * 0.5, d.getStepZ() * 0.5);
                eye = new Vec3(d.getAxis() == Direction.Axis.X ? face.x + d.getStepX() * 0.7 : at.x, d.getAxis() == Direction.Axis.Y ? face.y + d.getStepY() * 0.7 : at.y,
                        d.getAxis() == Direction.Axis.Z ? face.z + d.getStepZ() * 0.7 : at.z);
                if (d == Direction.UP) eye = eye.add(0.01, 0, 0.01);
            }
            Vec3 v = at.subtract(eye);
            float yaw = (float) (Math.toDegrees(Math.atan2(v.z, v.x)) - 90.0);
            float pitch = (float) -Math.toDegrees(Math.atan2(v.y, Math.sqrt(v.x * v.x + v.z * v.z)));
            // ports: the standing eye height (under water the player may be in the swimming pose on the server, eye 0.4 instead of
            // 1.62, while the client stands: the camera ended 1.2 blocks above the aim and the swimming views missed small fish)
            p.setSprinting(false);
            p.setSwimming(false);
            p.setPose(net.minecraft.world.entity.Pose.STANDING);
            double eyeH = p.getDimensions(net.minecraft.world.entity.Pose.STANDING).eyeHeight();
            p.teleportTo(level, eye.x, eye.y - eyeH, eye.z, java.util.Set.of(), yaw, pitch, false);
            p.setDeltaMovement(Vec3.ZERO);
            hold = new Vec3(eye.x, eye.y - eyeH, eye.z);
        });
    }

    private static Direction free(ServerLevel level, BlockPos pos) {
        for (Direction d : new Direction[]{Direction.NORTH, Direction.EAST, Direction.WEST, Direction.SOUTH, Direction.UP})
            if (level.getBlockState(pos.relative(d)).isAir()) return d;
        return Direction.NORTH;
    }

    private void sneak(boolean on) {
        // M67.5: every key mapping on the sneak key (Jade has its own "show details" mapping on Shift)
        for (net.minecraft.client.KeyMapping k : mc.options.keyMappings) if (k.same(mc.options.keyShift)) k.setDown(on);
        mc.options.keyShift.setDown(on);
    }

    // ------------------------------------------------------------------ checking

    private void askServer(Target t) {
        serverDone = false;
        server(p -> {
            ServerLevel level = p.level();
            CompoundTag d = null;
            if (t.entity != null) {
                Entity e = level.getEntity(t.entity);
                if (e instanceof BettaEntity b) d = InfoData.betta(b);
                else if (e != null) d = InfoData.animal(e);
            } else if (level.getBlockState(t.pos).getBlock() instanceof TankBlock) d = InfoData.tank(level, t.pos);
            else d = InfoData.block(level, t.pos);
            // M71 part D: WTHIT sends no server data for blocks without a block entity: a plant's pond lines are the client's guess
            if ("wthit".equals(mod) && d != null && t.entity == null && level.getBlockEntity(t.pos) == null) {
                for (String k : List.copyOf(d.keySet())) if (k.startsWith("pp") || k.startsWith("pa")) d.remove(k);
                if (d.isEmpty()) d = null;
            }
            serverData = d;
            serverDone = true;
        });
    }

    /** Our lines of {@code t} (from the server's data, as every overlay builds them); element 0: the name or title. */
    private List<String> expected(Target t, CompoundTag d, boolean details) {
        List<String> out = new ArrayList<>();
        var level = mc.level;
        if (t.entity != null) {
            Entity e = null;
            for (Entity x : level.entitiesForRendering()) if (x.getUUID().equals(t.entity)) e = x;
            if (e == null) {
                out.add("?");
                return out;
            }
            out.add(e.getDisplayName().getString());
            List<Component> l;
            if (e instanceof BettaEntity b) l = InfoLines.betta(b, d, details);
            else if (e instanceof org.overengineer.bettacraft.aquarist.AquaristEntity a) l = InfoLines.aquarist(a);
            else l = InfoLines.animal(d, details);
            for (Component c : l) out.add(c.getString());
            return out;
        }
        BlockState s = level.getBlockState(t.pos);
        if (s.getBlock() instanceof TankBlock) {
            Component title = InfoLines.tankTitle(d);
            out.add(title == null ? s.getBlock().getName().getString() : title.getString());
            for (Component c : InfoLines.tank(d, details)) out.add(c.getString());
        } else {
            // M71 part D: The One Probe names a planted aquarium plant by its item (the species), the others by the block
            boolean planted = s.hasProperty(org.overengineer.bettacraft.plants.wild.WildPlantBlock.PLANTED) && s.getValue(org.overengineer.bettacraft.plants.wild.WildPlantBlock.PLANTED)
                    || s.hasProperty(org.overengineer.bettacraft.reef.WildCoralBlock.PLANTED) && s.getValue(org.overengineer.bettacraft.reef.WildCoralBlock.PLANTED);
            out.add(planted && "top".equals(mod) ? s.getCloneItemStack(level, t.pos, false).getHoverName().getString() : s.getBlock().getName().getString());
            for (Component c : InfoLines.block(level, t.pos, s, d, details)) out.add(c.getString());
        }
        return out;
    }

    private static String mask(String s) {
        return DIGITS.matcher(s.trim()).replaceAll("#");
    }

    private void capture(int n, Target t, boolean details) {
        String mode = details ? "sneak" : "plain";
        String id = t.id + "/" + mode;
        if (!serverDone) problem(id + ": no server data");
        CompoundTag d = serverData;
        List<String> want = expected(t, d, details);
        List<String> other = expected(t, d, !details);
        OverlayReader.Read r = OverlayReader.read(mod);
        if (r.error() != null) problem(id + ": reading " + mod + " failed: " + r.error());
        List<String> seen = r.lines();
        List<String> seenMasked = seen.stream().map(DevClientSmokeOverlays::mask).toList();
        String hint = Component.translatable("jade.bettacraft.sneak").getString();
        // the name or the tank's title
        if (seenMasked.stream().noneMatch(o -> o.contains(mask(want.getFirst())))) problem(id + ": name '" + want.getFirst() + "' missing");
        // every one of our lines
        for (String w : want.subList(1, want.size())) {
            String m = mask(w);
            if (seenMasked.stream().noneMatch(o -> o.contains(m))) problem(id + ": our line missing: '" + w.trim() + "'");
        }
        // the sneak hint when sneaking shows more; never while sneaking
        boolean more = !want.subList(1, want.size()).stream().map(DevClientSmokeOverlays::mask).filter(x -> !x.startsWith(mask(hint))).toList()
                .equals(other.subList(1, other.size()).stream().map(DevClientSmokeOverlays::mask).filter(x -> !x.startsWith(mask(hint))).toList());
        boolean hinted = seen.stream().anyMatch(o -> o.trim().startsWith(hint));
        if (!details && more && !hinted) problem(id + ": sneaking shows more, but no sneak hint");
        if (!details && !more && hinted) problem(id + ": a sneak hint, but sneaking shows nothing more");
        if (details && hinted) problem(id + ": the sneak hint while sneaking");
        // no amounts unsneaked, no foreign bars
        for (String o : seen) {
            if (!details && AMOUNT.matcher(o).matches()) problem(id + ": an amount unsneaked: '" + o + "'");
            // (an entity's bar is the overlay's own health bar: allowed, like Jade's hearts)
            if ((t.entity == null && (o.startsWith("[BAR]") || o.contains(" [BAR]"))) || o.startsWith("[FLUID]") || o.startsWith("[TANK]") || o.contains(" [FLUID]"))
                problem(id + ": a bar of " + mod + ": '" + o + "'");
        }
        // the target's expected list
        for (String re : details ? t.sneak : t.plain) if (seen.stream().noneMatch(o -> o.trim().matches(re))) problem(id + ": expected a line like /" + re + "/");
        for (String re : details ? t.sneakNot : t.plainNot) for (String o : seen) if (o.trim().matches(re)) problem(id + ": unwanted line '" + o + "' (/" + re + "/)");
        // the same on every block of a multiblock
        List<String> ours = want.subList(1, want.size()).stream().map(DevClientSmokeOverlays::mask).toList();
        if (!t.group.isEmpty()) {
            String g = t.group + "/" + mode;
            List<String> before = groupLines.putIfAbsent(g, ours);
            if (before != null && !before.equals(ours)) problem(id + ": not the same as the rest of " + t.group + ": " + ours + " vs " + before);
        }
        tsv.add(t.id + "\t" + mode + "\t" + String.join(" ¦ ", ours) + "\t" + String.join(" ¦ ", seen));
        LOGGER.info("[smoketest] overlays {} {}: {}", tag, id, seen);
        shot(String.format(java.util.Locale.ROOT, "%03d_%s_%s", n, t.id, mode));
    }

    private void finish() {
        Path dir = mc.gameDirectory.toPath().resolve("overlays");
        try {
            Files.createDirectories(dir);
            Files.write(dir.resolve(tag + ".tsv"), tsv, StandardCharsets.UTF_8);
            List<String> sum = new ArrayList<>();
            sum.add(tag + ": " + targets.size() + " targets x 2, " + problems.size() + " problems");
            sum.addAll(problems);
            Files.write(dir.resolve(tag + "-summary.txt"), sum, StandardCharsets.UTF_8);
        } catch (IOException e) {
            problem("writing the results: " + e);
        }
        LOGGER.info("[smoketest] overlays {}: {} targets, {} problems", tag, targets.size(), problems.size());
    }

    private void problem(String what) {
        problems.add(what);
        LOGGER.error("[smoketest] overlays {} problem: {}", tag, what);
    }

    // ------------------------------------------------------------------ plumbing

    private void then(int delay, Runnable action) {
        steps.add(new Step(delay, action));
    }

    /** Returns true when all steps are done. */
    boolean tick() {
        if (mc.player != null && !steps.isEmpty()) {
            mc.player.getAbilities().flying = false;
            mc.player.setDeltaMovement(Vec3.ZERO);
            mc.player.setSprinting(false);
            mc.player.setSwimming(false);
            Vec3 h = hold;
            if (h != null) mc.player.setPos(h.x, h.y, h.z);
            java.util.UUID he = holdEntity;
            Vec3 hp = holdEntityPos;
            if (he != null && hp != null) server(p -> {
                Entity e = p.level().getEntity(he);
                if (e != null) {
                    e.setDeltaMovement(Vec3.ZERO);
                    if (e.position().distanceToSqr(hp) > 1.0E-6) e.setPos(hp.x, hp.y, hp.z);
                }
            });
        }
        if (mc.gui.screen() instanceof net.minecraft.client.gui.screens.PauseScreen || mc.gui.screen() instanceof net.minecraft.client.gui.screens.ChatScreen) mc.gui.setScreen(null);
        if (steps.isEmpty()) return true;
        Step s = steps.peek();
        if (s.delay() > 0) {
            steps.poll();
            steps.addFirst(new Step(s.delay() - 1, s.action()));
            return false;
        }
        steps.poll();
        s.action().run();
        return steps.isEmpty();
    }

    private void server(java.util.function.Consumer<ServerPlayer> action) {
        var server = mc.getSingleplayerServer();
        server.execute(() -> action.accept(server.getPlayerList().getPlayers().getFirst()));
    }

    private void shot(String name) {
        mc.gui.toastManager().clear();
        mc.gui.hud.getChat().clearMessages(false);
        String file = "overlays/" + tag + "/" + name + ".png";
        try {
            Files.createDirectories(mc.gameDirectory.toPath().resolve("screenshots/overlays/" + tag));
        } catch (IOException ignored) {
        }
        Screenshot.grab(mc.gameDirectory, file, mc.gameRenderer.mainRenderTarget(), 1, c -> {});
    }
}
