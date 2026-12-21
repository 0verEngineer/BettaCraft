package org.overengineer.bettacraft.client;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.overengineer.bettacraft.command.DevShowcaseM81;
import org.overengineer.bettacraft.critters.Critter;
import org.overengineer.bettacraft.critters.CritterBehaviour;
import org.overengineer.bettacraft.critters.CritterSpecies;
import org.overengineer.bettacraft.critters.CritterSync;
import org.overengineer.bettacraft.critters.TankCritters;
import org.overengineer.bettacraft.entity.betta.BettaEntity;
import org.overengineer.bettacraft.entity.tankmate.TankmateEntity;
import org.overengineer.bettacraft.tank.TankBlockEntity;
import org.overengineer.bettacraft.tank.TankMultiblock;
import org.overengineer.bettacraft.tankmates.TankmateSpecies;
import org.overengineer.bettacraft.terrarium.Habits;
import org.overengineer.bettacraft.terrarium.HerpBehaviour;
import org.overengineer.bettacraft.terrarium.HerpEntity;
import org.overengineer.bettacraft.terrarium.HerpSpecies;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * M81 client smoke ({@code -Psmoketestm81}, NeoForge and Fabric, background window): the four tanks of {@link DevShowcaseM81}.
 * Part a: the four Tylomelania close (the Himalaya's ribbed shell and golden dots), the three new fish one by one (frozen,
 * from the side). Parts b and c, each checked on the client: a tortoise pulled in, a gecko shedding (the synced flag) and one
 * licking its eye; the ram and the betta begging at the glass in front of the player; a blown-up puffer; two crayfish raising
 * their claws and shrimp skins on the floor (the threat flag and the moult objects reached the client); the night: the light
 * off, the fish pale. Screenshots {@code run/screenshots/bettacraft_m81_*.png}.
 */
final class DevClientSmokeM81 {
    private static final Logger LOGGER = LoggerFactory.getLogger("bettacraft/smoketest");

    private record Step(int delay, Runnable action) {}

    private final Minecraft mc = Minecraft.getInstance();
    private final Deque<Step> steps = new ArrayDeque<>();
    private final Map<String, BlockPos> at = new HashMap<>();
    private int wait;
    private int problems;

    DevClientSmokeM81() {
        then(1, () -> {
            mc.getTutorial().setStep(net.minecraft.client.tutorial.TutorialSteps.NONE);
            org.overengineer.bettacraft.client.DevHud.setHidden(mc, true);
            server(this::build);
        });
        then(120, () -> {
            if (at.isEmpty()) problem("the scene was not built");
        });
        // ---------------------------------------------------------------- part a
        then(1, () -> front("tylos", 3, 1.25, 0.55, 1.2));
        then(60, () -> {
            checkTylos();
            shot("tylomelania");
        });
        then(1, () -> eyeAt(tank("tylos").add(1.5, 0.35, -0.25), tank("tylos").add(1.5, 0.05, 0.9)));
        then(30, () -> shot("tylomelania_close"));
        then(1, () -> front("fish", 4, 2.2, 1.0, 2.3));
        then(40, () -> {
            checkFish();
            shot("fish");
        });
        for (TankmateSpecies s : List.of(TankmateSpecies.SPARKLING_GOURAMI, TankmateSpecies.WHITE_CLOUD_MINNOW, TankmateSpecies.LYRETAIL_KILLI)) {
            then(1, () -> portrait(s));
            then(25, () -> shot("fish_" + s.id()));
        }
        // ---------------------------------------------------------------- terrarium: the tortoise pulled in, a gecko sheds, one licks
        then(1, () -> server(p -> {
            ServerLevel level = p.level();
            Vec3 min = tank("terrarium");
            for (HerpEntity h : herps(level, "terrarium")) {
                SmokeFreeze.freeze(h, false);
                double y = h.getY();
                if (h.species() == HerpSpecies.HERMANN) {
                    h.withdraw(2400);
                    h.snapTo(min.x + 1.0, y, min.z + 0.8, 90F, 0F);
                } else if (h.isFemale()) {
                    h.setNextShedForTest(level.getGameTime());
                    HerpBehaviour.second(level, h);
                    h.snapTo(min.x + 2.1, y, min.z + 0.7, 90F, 0F);
                } else {
                    h.snapTo(min.x + 3.0, y, min.z + 0.7, 90F, 0F);
                }
                h.setYBodyRot(90F);
                h.setYHeadRot(90F);
            }
        }));
        then(30, () -> {
            for (Entity e : clientEntities("terrarium", 4)) {
                if (!(e instanceof HerpEntity h)) continue;
                if (h.species() == HerpSpecies.LEOPARD_GECKO && !h.isFemale()) h.setActionForTest(Habits.Action.LICK);
            }
        });
        then(1, () -> front("terrarium", 4, 2.0, 1.2, 2.6));
        then(40, () -> {
            checkTerrarium();
            shot("terrarium");
        });
        then(1, () -> closeTo("terrarium", e -> e instanceof HerpEntity h && h.species() == HerpSpecies.HERMANN));
        then(25, () -> shot("tortoise_withdrawn"));
        then(1, () -> closeTo("terrarium", e -> e instanceof HerpEntity h && h.species() == HerpSpecies.LEOPARD_GECKO && h.isFemale()));
        then(25, () -> shot("gecko_shed"));
        then(1, () -> closeTo("terrarium", e -> e instanceof HerpEntity h && h.species() == HerpSpecies.LEOPARD_GECKO && !h.isFemale()));
        then(10, () -> shot("gecko_lick"));
        // ---------------------------------------------------------------- the aquarium: begging, the puffer, crayfish and shrimp skins
        then(1, () -> server(p -> {
            for (Entity e : serverEntities(p.level(), "aquarium")) {
                if (e instanceof TankmateEntity m) m.health().feedPoorly(1.0);
                if (e instanceof BettaEntity b) b.health().feedPoorly(1.0);
            }
        }));
        then(1, () -> front("aquarium", 4, 2.0, 0.8, 1.9));
        then(120, () -> {
            checkBegging();
            shot("begging");
        });
        then(1, () -> server(p -> {
            ServerLevel level = p.level();
            TankBlockEntity c = controller(level, "aquarium");
            if (c == null) return;
            // two dwarf crayfish meet, the shrimp are due to moult
            List<Critter> cray = c.getTank().critters().stream().filter(k -> k.species == CritterSpecies.DWARF_CRAYFISH).toList();
            if (cray.size() >= 2) {
                Critter a = cray.get(0), b = cray.get(1);
                a.x = c.getTank().min().getX() + 1.3;
                a.z = c.getTank().min().getZ() + 0.6;
                b.x = a.x + 0.18;
                b.z = a.z;
                b.y = a.y;
                b.face = a.face = Critter.FLOOR;
                a.idle = b.idle = 20;
                CritterBehaviour.stepForTest(level, c, 0.001);
            }
            for (Critter k : c.getTank().critters()) if (k.species.isShrimp()) k.sinceMolt = 99;
            for (int i = 0; i < 24 && c.getTank().critterObjects().stream().noneMatch(o -> o.species.isShrimp()); i++) {
                c.getTank().setCritterFood(50);
                TankCritters.step(level, c, 1.0 / 24);
            }
            TankCritters.sync(level, c);
            for (Entity e : serverEntities(level, "aquarium")) {
                if (e instanceof TankmateEntity m && m.species().puffer()) m.hurtServer(level, level.damageSources().generic(), 0.01F);
            }
        }));
        then(1, () -> server(p -> {
            for (Entity e : serverEntities(p.level(), "aquarium")) {
                if (e instanceof TankmateEntity m && m.species().puffer()) {
                    Vec3 c = tank("aquarium").add(2.0, 0.7, 0.55);
                    stage(p.level(), "aquarium", m, c, 90F, 4);
                    eyeAt(new Vec3(c.x, c.y + 0.05, tank("aquarium").z - 0.45), c);
                    return;
                }
            }
        }));
        then(8, this::checkPuffer);
        then(10, () -> shot("puffer"));
        then(30, () -> server(p -> { // the fish to the back for the picture of the floor
            Vec3 min = tank("aquarium");
            int i = 0;
            for (Entity e : serverEntities(p.level(), "aquarium")) {
                if (e instanceof Mob m) {
                    m.snapTo(min.x + 3.6 - (i % 3) * 0.3, min.y + 1.0 + (i / 3) * 0.25, min.z + 1.75, 0F, 0F);
                    i++;
                }
            }
        }));
        then(1, () -> eyeAt(tank("aquarium").add(1.4, 0.45, -0.35), tank("aquarium").add(1.4, 0.05, 0.6)));
        then(30, () -> {
            checkCritters();
            shot("crayfish_and_skins");
        });
        // ---------------------------------------------------------------- the night: the lights off, the fish pale
        then(1, () -> server(p -> {
            ServerLevel level = p.level();
            org.overengineer.bettacraft.gametest.framework.DevTime.set(level, 18000);
            // every lamp of the scene off (the tank lights, the basking lamp of the terrarium lit the aquarium beside it)
            BlockPos min = at.get("tylos");
            if (min != null) {
                for (BlockPos q : BlockPos.betweenClosed(min.offset(-2, 0, -2), min.offset(24, 4, 5))) {
                    if (level.getBlockState(q).getLightEmission() > 0) level.setBlock(q, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
                }
            }
        }));
        then(1, () -> front("aquarium", 4, 2.0, 0.8, 1.9));
        then(160, () -> {
            checkNight();
            shot("night");
        });
        then(1, () -> front("fish", 4, 2.0, 0.8, 2.0));
        then(30, () -> shot("night_fish"));
        then(1, () -> {
            org.overengineer.bettacraft.client.DevHud.setHidden(mc, false);
            server(p -> org.overengineer.bettacraft.gametest.framework.DevTime.set(p.level(), 6000));
        });
        then(20, () -> LOGGER.info("[smoketest] M81 done: {} problem(s)", problems));
    }

    int problems() {
        return problems;
    }

    // ------------------------------------------------------------------ the scene

    private void build(ServerPlayer p) {
        ServerLevel level = p.level();
        level.getGameRules().set(net.minecraft.world.level.gamerules.GameRules.ADVANCE_TIME, false, level.getServer());
        DevClientWorldTour.clearWeather(level);
        org.overengineer.bettacraft.gametest.framework.DevTime.set(level, 6000);
        p.getAbilities().mayfly = true;
        p.getAbilities().flying = true;
        p.onUpdateAbilities();
        BlockPos base = p.blockPosition().offset(-4, 1, 6);
        for (BlockPos q : BlockPos.betweenClosed(base.offset(-3, -2, -6), base.offset(32, 6, 8))) {
            level.setBlock(q, q.getY() < base.getY() - 1 ? Blocks.SMOOTH_STONE.defaultBlockState() : Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
        }
        BlockPos t = base, f = base.east(5), a = base.east(11), r = base.east(17);
        DevShowcaseM81.tylos(level, t);
        DevShowcaseM81.fish(level, f);
        DevShowcaseM81.aquarium(level, a);
        DevShowcaseM81.terrarium(level, r);
        at.put("tylos", t);
        at.put("fish", f);
        at.put("aquarium", a);
        at.put("terrarium", r);
        LOGGER.info("[smoketest] M81 scene at {}", base);
    }

    private Vec3 tank(String key) {
        BlockPos p = at.get(key);
        return p == null ? Vec3.ZERO : Vec3.atLowerCornerOf(p);
    }

    /** The eye in front of the north glass of a tank {@code sx} wide, {@code back} blocks out, at {@code y} over its floor. */
    private void front(String key, int sx, double back, double y, double dist) {
        Vec3 c = tank(key);
        eyeAt(c.add(sx / 2.0, y, -dist), c.add(sx / 2.0, y - 0.25, back * 0.5));
    }

    @javax.annotation.Nullable
    private static TankBlockEntity controller(ServerLevel level, BlockPos min) {
        return min == null ? null : TankMultiblock.getController(level, min);
    }

    @javax.annotation.Nullable
    private TankBlockEntity controller(ServerLevel level, String key) {
        return controller(level, at.get(key));
    }

    private List<Entity> serverEntities(ServerLevel level, String key) {
        BlockPos min = at.get(key);
        if (min == null) return List.of();
        return level.getEntities((Entity) null, new AABB(min).expandTowards(4, 3, 3), e -> e instanceof Mob);
    }

    private List<HerpEntity> herps(ServerLevel level, String key) {
        return serverEntities(level, key).stream().filter(e -> e instanceof HerpEntity).map(e -> (HerpEntity) e).toList();
    }

    private List<Entity> clientEntities(String key, int sx) {
        BlockPos min = at.get(key);
        if (min == null || mc.level == null) return List.of();
        return mc.level.getEntities((Entity) null, new AABB(min).expandTowards(sx, 3, 3), e -> e instanceof Mob);
    }

    /** One fish of the species frozen in the front of the fish tank, its side to the camera outside the front glass. */
    private void portrait(TankmateSpecies s) {
        server(p -> {
            Mob best = null;
            for (Entity e : serverEntities(p.level(), "fish")) {
                if (e instanceof TankmateEntity m && m.species() == s && (best == null || !m.isFemale())) best = m;
            }
            if (best == null) {
                problem("no " + s.id() + " in the fish tank");
                return;
            }
            Vec3 c = tank("fish").add(1.6, 0.95, 0.55);
            stage(p.level(), "fish", best, c, 90F, 4);
            eyeAt(new Vec3(c.x, c.y + 0.03, tank("fish").z - 0.55), c);
        });
    }

    /**
     * For a picture: the animals of the tank frozen, {@code subject} at {@code spot} turned to {@code yaw}, every other fish (not the
     * small animals) pushed to the back right of the tank ({@code sx} blocks wide).
     */
    private void stage(ServerLevel level, String key, Entity subject, Vec3 spot, float yaw, int sx) {
        Vec3 min = tank(key);
        int i = 0;
        for (Entity e : serverEntities(level, key)) {
            if (!(e instanceof Mob m)) continue;
            SmokeFreeze.freeze(m, !(e instanceof HerpEntity));
            if (e == subject) continue;
            if (e instanceof HerpEntity) continue;
            m.snapTo(min.x + sx - 0.35 - (i % 3) * 0.3, min.y + 0.45 + (i / 3) * 0.3, min.z + 1.75, 0F, 0F);
            i++;
        }
        subject.snapTo(spot.x, spot.y, spot.z, yaw, 0F);
        if (subject instanceof Mob m) {
            m.setYBodyRot(yaw);
            m.setYHeadRot(yaw);
        }
    }

    /** The eye close in front of the first animal of the tank that matches (outside the front glass), at its height. */
    private void closeTo(String key, java.util.function.Predicate<Entity> which) {
        server(p -> {
            for (Entity e : serverEntities(p.level(), key)) {
                if (!which.test(e)) continue;
                Vec3 c = e.position().add(0, e.getBbHeight() * 0.5, 0);
                eyeAt(new Vec3(c.x + 0.25, c.y + 0.4, tank(key).z - 0.35), c);
                return;
            }
            problem("nothing to look at in " + key);
        });
    }

    // ------------------------------------------------------------------ checks (client)

    @javax.annotation.Nullable
    private TankBlockEntity clientController(String key) {
        BlockPos min = at.get(key);
        return min == null || mc.level == null ? null : TankMultiblock.getController(mc.level, min);
    }

    private void checkTylos() {
        TankBlockEntity c = clientController("tylos");
        if (c == null || c.getTank() == null) {
            problem("no client tank of the Tylomelania");
            return;
        }
        for (CritterSpecies s : List.of(CritterSpecies.TYLOMELANIA, CritterSpecies.TYLOMELANIA_HIMALAYA, CritterSpecies.TYLOMELANIA_GOLD, CritterSpecies.TYLOMELANIA_CHOCOLATE)) {
            long n = c.getTank().critters().stream().filter(k -> k.species == s).count();
            if (n == 0) problem("no " + s.id() + " on the client");
        }
    }

    private void checkFish() {
        for (TankmateSpecies s : List.of(TankmateSpecies.SPARKLING_GOURAMI, TankmateSpecies.WHITE_CLOUD_MINNOW, TankmateSpecies.LYRETAIL_KILLI)) {
            boolean seen = clientEntities("fish", 4).stream().anyMatch(e -> e instanceof TankmateEntity m && m.species() == s);
            if (!seen) problem("no " + s.id() + " on the client");
        }
    }

    private void checkTerrarium() {
        boolean in = false, shed = false;
        for (Entity e : clientEntities("terrarium", 4)) {
            if (e instanceof HerpEntity h && h.species() == HerpSpecies.HERMANN && h.action() == Habits.Action.WITHDRAW) in = true;
            if (e instanceof HerpEntity h && h.isShedding()) shed = true;
        }
        if (!in) problem("the tortoise is not pulled in on the client");
        if (!shed) problem("no gecko sheds on the client");
    }

    private void checkBegging() {
        double north = tank("aquarium").z;
        int near = 0;
        for (Entity e : clientEntities("aquarium", 4)) {
            boolean beggar = e instanceof BettaEntity || e instanceof TankmateEntity m && m.species() == TankmateSpecies.RAM_CICHLID;
            if (beggar && e.getZ() - north < 0.75) near++;
        }
        LOGGER.info("[smoketest] M81 begging: {} beggars at the front glass", near);
        if (near < 2) problem("only " + near + " beggars came to the glass");
    }

    private void checkPuffer() {
        for (Entity e : clientEntities("aquarium", 4)) {
            if (e instanceof TankmateEntity m && m.species().puffer()) {
                if (m.puff <= 0.2F) problem("the puffer did not blow up: " + m.puff);
                return;
            }
        }
        problem("no puffer on the client");
    }

    private void checkCritters() {
        TankBlockEntity c = clientController("aquarium");
        if (c == null || c.getTank() == null) {
            problem("no client tank of the aquarium");
            return;
        }
        boolean threat = c.getTank().critters().stream().anyMatch(k -> (k.clientFlags & CritterSync.F_THREAT) != 0);
        long skins = c.getTank().critterObjects().stream().filter(o -> o.kind == org.overengineer.bettacraft.critters.CritterObject.Kind.MOLT && o.species.isShrimp()).count();
        LOGGER.info("[smoketest] M81 small animals: threat {}, shrimp skins {}", threat, skins);
        if (!threat) problem("no crayfish threatens on the client");
        if (skins == 0) problem("no shrimp skins on the client");
    }

    private void checkNight() {
        float pale = 0;
        for (Entity e : clientEntities("aquarium", 4)) {
            if (e instanceof TankmateEntity m && m.species() == TankmateSpecies.RAM_CICHLID) pale = Math.max(pale, m.nightPale);
            if (e instanceof BettaEntity b) pale = Math.max(pale, b.nightPale);
        }
        Entity any = clientEntities("aquarium", 4).stream().filter(e -> e instanceof TankmateEntity).findFirst().orElse(null);
        if (any != null) LOGGER.info("[smoketest] M81 night: day time {}, block light {}, sky light {}, dark {}", mc.level.getOverworldClockTime(),
                mc.level.getBrightness(net.minecraft.world.level.LightLayer.BLOCK, any.blockPosition()),
                mc.level.getBrightness(net.minecraft.world.level.LightLayer.SKY, any.blockPosition()),
                org.overengineer.bettacraft.entity.FishBehaviour.dark(mc.level, any.blockPosition()));
        LOGGER.info("[smoketest] M81 night: palest fish {}", pale);
        if (pale < 0.5F) problem("the fish are not pale at night: " + pale);
    }

    // ------------------------------------------------------------------ helpers

    private void problem(String what) {
        problems++;
        LOGGER.error("[smoketest] M81 FAIL: {}", what);
    }

    private void eyeAt(Vec3 eye, Vec3 target) {
        Vec3 d = target.subtract(eye);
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
            LOGGER.error("[smoketest] M81 step", e);
        }
        return false;
    }

    private void server(Consumer<ServerPlayer> action) {
        var server = mc.getSingleplayerServer();
        server.execute(() -> action.accept(server.getPlayerList().getPlayers().getFirst()));
    }

    private void shot(String name) {
        Screenshot.grab(mc.gameDirectory, "bettacraft_m81_" + name + ".png", mc.gameRenderer.mainRenderTarget(), 1, c -> {});
    }
}
