package org.overengineer.bettacraft.client;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.EnumSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Consumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import org.overengineer.bettacraft.client.screen.PondScreen;
import org.overengineer.bettacraft.client.screen.StatusMarkIcons;
import org.overengineer.bettacraft.client.screen.TankScreen;
import org.overengineer.bettacraft.critters.Critter;
import org.overengineer.bettacraft.critters.CritterGenes;
import org.overengineer.bettacraft.critters.CritterSpecies;
import org.overengineer.bettacraft.critters.TankCritters;
import org.overengineer.bettacraft.entity.betta.BettaCare;
import org.overengineer.bettacraft.entity.betta.BettaData;
import org.overengineer.bettacraft.entity.betta.BettaEntity;
import org.overengineer.bettacraft.entity.betta.BettaHealth;
import org.overengineer.bettacraft.entity.betta.LifeStage;
import org.overengineer.bettacraft.entity.tankmate.TankmateEntity;
import org.overengineer.bettacraft.genetics.BettaGenotype;
import org.overengineer.bettacraft.pond.PondCare;
import org.overengineer.bettacraft.pond.PondMenu;
import org.overengineer.bettacraft.pond.PondMenuView;
import org.overengineer.bettacraft.pond.PondPumpBlockEntity;
import org.overengineer.bettacraft.pond.PondStatus;
import org.overengineer.bettacraft.registry.ModBlocks;
import org.overengineer.bettacraft.registry.ModEntities;
import org.overengineer.bettacraft.tank.TankBlockEntity;
import org.overengineer.bettacraft.tank.TankInhabitants;
import org.overengineer.bettacraft.tank.TankInteractions;
import org.overengineer.bettacraft.tank.TankMultiblock;
import org.overengineer.bettacraft.tank.TankStyle;
import org.overengineer.bettacraft.tank.menu.StatusMarks;
import org.overengineer.bettacraft.tank.menu.TankMenu;
import org.overengineer.bettacraft.tank.menu.TankView;
import org.overengineer.bettacraft.tankmates.TankmateGenes;
import org.overengineer.bettacraft.tankmates.TankmateSpecies;
import org.overengineer.bettacraft.terrarium.HerpEntity;
import org.overengineer.bettacraft.terrarium.HerpSpecies;
import org.overengineer.bettacraft.terrarium.TankClimate;
import org.overengineer.bettacraft.terrarium.TerrariumNeeds;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * M82.1 client smoke ({@code -Psmoketestm821}, NeoForge and Fabric, background window): the status marks of the animal lists.
 * <ul>
 *     <li>an aquarium with bettas fed, hungry, sick, hungry and sick, stressed, in the breeding mood, a pregnant guppy and a betta
 *     with a very long name and all four marks: the fish page (every mark of the view drawn behind the right name, the long name
 *     cut, its marks inside the list), the tooltip of a mark;</li>
 *     <li>its small animals: Neocaridina (one hungry, two berried, all stressed by the water quality) and ramshorns (fine): the
 *     kinds with their marks and the tooltip with the count, then the Neocaridina opened: every animal with its own marks;</li>
 *     <li>a terrarium with leopard geckos: the female carrying eggs, the male stressed by the cold;</li>
 *     <li>a pond with goldfish (hungry, sick) in the pond menu's list.</li>
 * </ul>
 * The ticks of the world are frozen while the menus are open, so the care does not change the states. Screenshots
 * {@code run/screenshots/bettacraft_m821_*.png}.
 */
final class DevClientSmokeM821 {
    private static final Logger LOGGER = LoggerFactory.getLogger("bettacraft/smoketest");
    static final String LONG_NAME = "Prinzessin Wasserlilie von Hohenschwangau";

    private record Step(int delay, Runnable action) {}

    private final Minecraft mc = Minecraft.getInstance();
    private final Deque<Step> steps = new ArrayDeque<>();
    private int wait, problems;
    private volatile BlockPos tank, terrarium, pump;
    /** The expected marks by the animal's name (tank) or uuid (terrarium, pond). */
    private final Map<String, Integer> expectTank = new LinkedHashMap<>();
    private final Map<UUID, Integer> expectHerp = new LinkedHashMap<>(), expectPond = new LinkedHashMap<>();

    DevClientSmokeM821() {
        LOGGER.info("[smoketest] M82.1 scene");
        then(1, () -> {
            mc.getTutorial().setStep(net.minecraft.client.tutorial.TutorialSteps.NONE);
            StatusMarkIcons.recordForTest = true;
            server(this::build);
        });
        then(60, () -> {
            if (tank == null) problem("the scene was not built");
        });
        // the aquarium: fish page, tooltip, small animals collapsed and open
        then(1, () -> look(tank, 3));
        then(6, () -> openTank(tank));
        then(25, () -> {
            if (mc.gui.screen() instanceof TankScreen s) s.showFishPageForTest();
            else problem("no tank menu: " + mc.gui.screen());
        });
        then(8, () -> StatusMarkIcons.resetDrawn());
        then(3, () -> {
            checkFish();
            shot("fish");
            hover("gravid", true);
        });
        then(6, () -> shot("fish_tooltip"));
        then(1, () -> {
            mouseTo(2, 2);
            if (mc.gui.screen() instanceof TankScreen s) {
                s.showCrittersPageForTest();
                s.collapseCrittersForTest();
            }
        });
        then(8, () -> StatusMarkIcons.resetDrawn());
        then(3, () -> {
            checkCritters(false);
            shot("critters");
            hover("hungry", false);
        });
        then(6, () -> shot("critters_tooltip"));
        then(1, () -> {
            mouseTo(2, 2);
            if (mc.gui.screen() instanceof TankScreen s) s.selectFirstCritterForTest();
        });
        then(8, () -> StatusMarkIcons.resetDrawn());
        then(3, () -> {
            checkCritters(true);
            shot("critters_open");
        });
        // the same in German (the handbook's German pictures)
        then(1, () -> language("de_de"));
        then(3, () -> {
            if (mc.gui.screen() instanceof TankScreen s) s.showFishPageForTest();
        });
        then(8, () -> hover("gravid", true));
        then(6, () -> shot("fish_tooltip_de"));
        then(1, () -> {
            mouseTo(2, 2);
            if (mc.gui.screen() instanceof TankScreen s) {
                s.showCrittersPageForTest();
                s.selectFirstCritterForTest();
            }
        });
        then(8, () -> shot("critters_open_de"));
        then(1, () -> language("en_us"));
        closeAll();
        // the terrarium
        then(1, () -> look(terrarium, 3));
        then(6, () -> openTank(terrarium));
        then(25, () -> {
            if (mc.gui.screen() instanceof TankScreen s) s.showFishPageForTest();
            else problem("no terrarium menu: " + mc.gui.screen());
        });
        then(8, () -> StatusMarkIcons.resetDrawn());
        then(3, () -> {
            checkByUuid("terrarium", expectHerp, view() == null ? List.of() : view().inhabitants.stream().map(i -> new Object[]{i.uuid(), i.marks()}).toList());
            shot("terrarium");
        });
        closeAll();
        // the pond
        then(1, () -> server(p -> {
            if (!(p.level().getBlockEntity(pump) instanceof PondPumpBlockEntity be)) {
                problem("no pond pump");
                return;
            }
            p.teleportTo(p.level(), pump.getX() - 1.5, pump.getY() + 1, pump.getZ() + 0.5, java.util.Set.of(), -90F, 30F, false);
            p.setShiftKeyDown(false);
            PondCare.use(p, be);
            if (!(p.containerMenu instanceof PondMenu)) problem("the pond menu did not open");
        }));
        then(25, () -> {
            if (mc.gui.screen() instanceof PondScreen s) s.selectTabForTest(2);
            else problem("no pond menu: " + mc.gui.screen());
        });
        then(8, () -> StatusMarkIcons.resetDrawn());
        then(3, () -> {
            PondMenuView v = mc.player != null && mc.player.containerMenu instanceof PondMenu m ? m.view() : null;
            checkByUuid("pond", expectPond, v == null ? List.of() : v.inhabitants.stream().map(a -> new Object[]{a.id(), a.marks()}).toList());
            shot("pond");
        });
        closeAll();
        then(2, () -> {
            StatusMarkIcons.recordForTest = false;
            server(p -> p.level().getServer().tickRateManager().setFrozen(false));
        });
        then(5, () -> LOGGER.info("[smoketest] M82.1 done: {} problem(s)", problems));
    }

    // ------------------------------------------------------------------ the scene

    private void build(ServerPlayer p) {
        ServerLevel level = p.level();
        level.getGameRules().set(net.minecraft.world.level.gamerules.GameRules.ADVANCE_TIME, false, level.getServer());
        org.overengineer.bettacraft.gametest.framework.DevTime.set(level, 6000);
        BlockPos b = p.blockPosition().offset(4, 0, 6);
        for (BlockPos q : BlockPos.betweenClosed(b.offset(-4, -4, -6), b.offset(24, 6, 14))) {
            level.setBlock(q, q.getY() < b.getY() ? Blocks.SMOOTH_STONE.defaultBlockState() : Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
        }
        UUID me = p.getUUID();
        BettaHealth.Params params = BettaCare.params();
        // 1. the aquarium
        BlockPos t = b.offset(0, 0, 0);
        TankBlockEntity c = tank(level, t, 4, 2, 2, me, 8000);
        c.getTank().setName("M82.1");
        String[] names = {"Satt", "Hungrig", "Krank", "Hungrig und krank", "Gestresst", "Laichbereit", LONG_NAME};
        long seed = 82100;
        for (int i = 0; i < names.length; i++) {
            BettaEntity e = ModEntities.BETTA.get().create(level, net.minecraft.world.entity.EntitySpawnReason.COMMAND);
            e.setBettaData(BettaData.create(BettaGenotype.randomDomestic(RandomSource.create(seed++)), true, 0));
            e.setCustomName(Component.literal(names[i]));
            put(level, c, e, t.getX() + 0.6 + 0.4 * i, t.getY() + 0.7, t.getZ() + 0.6);
            BettaHealth h = e.health();
            int want = switch (i) {
                case 0 -> 0;
                case 1 -> state(h, params, true, false, false);
                case 2 -> state(h, params, false, true, false);
                case 3 -> state(h, params, true, true, false);
                case 4 -> state(h, params, false, false, true);
                case 5 -> StatusMarks.GRAVID;
                default -> state(h, params, true, true, true) | StatusMarks.GRAVID;
            };
            if (i >= 5) e.showBreedingMood(level.getGameTime() + 1_000_000L);
            expectTank.put(names[i], want);
        }
        TankmateEntity guppy = ModEntities.TANKMATES.get(TankmateSpecies.GUPPY).get().create(level, net.minecraft.world.entity.EntitySpawnReason.COMMAND);
        guppy.setup(TankmateGenes.wild(TankmateSpecies.GUPPY), true, LifeStage.ADULT, 0);
        guppy.setCustomName(Component.literal("Guppy"));
        put(level, c, guppy, t.getX() + 3.4, t.getY() + 0.7, t.getZ() + 1.4);
        guppy.health().feed();
        guppy.setGravid(0.5, null);
        expectTank.put("Guppy", StatusMarks.GRAVID);
        // the small animals: Neocaridina (one hungry, two berried) and ramshorns; quality between their limits: the shrimp are stressed
        List<Critter> shrimp = new ArrayList<>();
        for (int i = 0; i < 6; i++) shrimp.add(TankCritters.add(level, c, CritterSpecies.NEOCARIDINA, CritterGenes.WILD, i % 2 == 0, 30));
        for (int i = 0; i < 4; i++) TankCritters.add(level, c, CritterSpecies.RAMSHORN, CritterGenes.WILD, i % 2 == 0, 30);
        shrimp.get(1).hunger = 2;
        shrimp.get(0).eggs = 1;
        shrimp.get(2).eggs = 1;
        c.getTank().setWaterQuality(0.4F);
        c.markTankChanged();
        tank = t;
        // 2. the terrarium with two leopard geckos (no water, a gravel floor: no nest ground, she keeps her eggs)
        BlockPos tt = b.offset(8, 0, 0);
        TankBlockEntity tc = tank(level, tt, 3, 2, 2, me, 0);
        org.overengineer.bettacraft.command.DevShowcaseM80.floor(level, org.overengineer.bettacraft.tank.interior.InteriorManager.interiorLevel(level.getServer()), tc,
                Blocks.GRAVEL.defaultBlockState());
        TankClimate.step(level, tc, 0.01);
        HerpEntity f = herp(level, tc, true, tt.getX() + 0.8, tt.getY() + 0.3, tt.getZ() + 0.8);
        HerpEntity m = herp(level, tc, false, tt.getX() + 2.0, tt.getY() + 0.3, tt.getZ() + 1.2);
        f.feed();
        m.feed();
        f.setNextLayForTest(0);
        f.onTerrariumCare(level, tc, TerrariumNeeds.Assessment.FINE, 0);
        m.onTerrariumCare(level, tc, new TerrariumNeeds.Assessment(EnumSet.of(TerrariumNeeds.Problem.TOO_COLD), 0.05), 0);
        expectHerp.put(f.getUUID(), StatusMarks.GRAVID);
        expectHerp.put(m.getUUID(), StatusMarks.STRESSED);
        terrarium = tt;
        // 3. a pond 6 x 6 x 2 with its pump and three goldfish
        BlockPos pb = b.offset(14, -3, 2);
        for (int x = -1; x <= 6; x++) for (int z = -1; z <= 6; z++) for (int y = 0; y <= 2; y++) {
            boolean wall = x < 0 || x >= 6 || z < 0 || z >= 6 || y == 0;
            level.setBlock(pb.offset(x, y, z), wall ? Blocks.STONE.defaultBlockState() : Blocks.WATER.defaultBlockState(), Block.UPDATE_CLIENTS);
        }
        for (int x = -1; x <= 6; x++) for (int z = -1; z <= 6; z++) level.setBlock(pb.offset(x, 3, z), Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
        BlockPos pp = pb.offset(-1, 2, 0);
        level.setBlock(pp, ModBlocks.POND_PUMP.get().defaultBlockState(), 3);
        pump = pp;
        if (level.getBlockEntity(pp) instanceof PondPumpBlockEntity be) {
            be.overrides.raining = false;
            be.overrides.day = true;
            if (be.rescan(level).status() != PondStatus.POND) problem("no pond");
            TankmateEntity[] fish = new TankmateEntity[3];
            for (int i = 0; i < 3; i++) {
                fish[i] = ModEntities.TANKMATES.get(TankmateSpecies.GOLDFISH).get().create(level, net.minecraft.world.entity.EntitySpawnReason.COMMAND);
                fish[i].setup(TankmateGenes.wild(TankmateSpecies.GOLDFISH), i != 1, LifeStage.ADULT, 0);
                fish[i].snapTo(pb.getX() + 1.5 + i * 1.5, pb.getY() + 1.4, pb.getZ() + 2.5, 0F, 0F);
                level.addFreshEntity(fish[i]);
                SmokeFreeze.freeze(fish[i], true);
            }
            PondCare.care(level, be, 20);
            expectPond.put(fish[0].getUUID(), 0);
            fish[0].health().feed();
            expectPond.put(fish[1].getUUID(), state(fish[1].health(), params, true, false, false));
            expectPond.put(fish[2].getUUID(), state(fish[2].health(), params, true, true, false));
        } else {
            problem("no pond pump block entity");
        }
        // nothing ticks from now on (the care would change the states); the players and their menus still do
        level.getServer().tickRateManager().setFrozen(true);
        LOGGER.info("[smoketest] M82.1 scene at {}: tank {}, terrarium {} ({}), pond pump {}", b, t, tt, tc.getTank().terrariumMode(), pp);
    }

    /** The health of a fish: hungry, sick, stressed by bad water (any mix); returns the marks it has now. */
    static int state(BettaHealth h, BettaHealth.Params p, boolean hungry, boolean sick, boolean stressed) {
        h.feed();
        if (sick) {
            for (double d = 0; d < p.daysUntilSick() + 1 && !h.isSick(); d += 0.5) {
                h.step(0.5, new BettaHealth.Conditions(false, true), p);
                h.feed();
            }
            // sick for a few days already: it does not recover at once when the trouble ends
            for (int i = 0; i < 8; i++) {
                h.step(0.5, new BettaHealth.Conditions(false, true), p);
                h.feed();
            }
        }
        if (hungry) h.step(p.hungryAfterDays() + 0.25, BettaHealth.Conditions.GOOD, p);
        if (stressed) {
            h.step(0.5, new BettaHealth.Conditions(false, false, true), p);
            if (!hungry) h.feed();
        }
        return (hungry ? StatusMarks.HUNGRY : 0) | (sick ? StatusMarks.SICK : 0) | (stressed ? StatusMarks.STRESSED : 0);
    }

    private static void put(ServerLevel level, TankBlockEntity c, Entity e, double x, double y, double z) {
        e.snapTo(x, y, z, 180F, 0F);
        TankInhabitants.adopt(e, c);
        level.addFreshEntity(e);
        c.getTank().inhabitants().add(e.getUUID());
        if (e instanceof Mob m) SmokeFreeze.freeze(m, true);
    }

    private static HerpEntity herp(ServerLevel level, TankBlockEntity c, boolean female, double x, double y, double z) {
        HerpEntity e = ModEntities.herp(HerpSpecies.LEOPARD_GECKO).create(level, net.minecraft.world.entity.EntitySpawnReason.COMMAND);
        e.setFemale(female);
        e.setVariety(0);
        put(level, c, e, x, y, z);
        return e;
    }

    private static TankBlockEntity tank(ServerLevel level, BlockPos min, int sx, int sy, int sz, UUID owner, long water) {
        List<BlockPos> blocks = new ArrayList<>();
        for (int y = 0; y < sy; y++) for (int z = 0; z < sz; z++) for (int x = 0; x < sx; x++) blocks.add(min.offset(x, y, z));
        for (BlockPos pos : blocks) {
            level.setBlock(pos, ModBlocks.TANK.get().defaultBlockState(), 3);
            if (level.getBlockEntity(pos) instanceof TankBlockEntity be) {
                be.setGlassId(Identifier.withDefaultNamespace("glass"));
                be.setStyle(TankStyle.CLEAN);
            }
        }
        for (BlockPos pos : blocks) TankMultiblock.onTankBlockAdded(level, pos, null);
        TankBlockEntity c = TankMultiblock.getController(level, min);
        if (water > 0) TankInteractions.changeWater(level, c, water, 0F);
        c.getTank().setFront(Direction.NORTH);
        c.getTank().setOwner(owner);
        c.getTank().setWaterTemp(25F);
        c.getTank().setTargetTemp(25F);
        c.getTank().setWaterQuality(0.9F);
        return c;
    }

    // ------------------------------------------------------------------ checks

    private TankView view() {
        return mc.player != null && mc.player.containerMenu instanceof TankMenu m ? m.view() : null;
    }

    private static String names(int marks) {
        List<String> out = new ArrayList<>();
        for (int i = 0; i < StatusMarks.ALL.length; i++) if ((marks & StatusMarks.ALL[i]) != 0) out.add(StatusMarks.KEYS[i]);
        return out.toString();
    }

    /** Counts of the drawn marks by key. */
    private static Map<String, Integer> drawn() {
        Map<String, Integer> n = new LinkedHashMap<>();
        for (var d : StatusMarkIcons.DRAWN) n.merge(d.key(), 1, Integer::sum);
        return n;
    }

    private static Map<String, Integer> counts(List<Integer> marks) {
        Map<String, Integer> n = new LinkedHashMap<>();
        for (int m : marks) for (int i = 0; i < StatusMarks.ALL.length; i++) if ((m & StatusMarks.ALL[i]) != 0) n.merge(StatusMarks.KEYS[i], 1, Integer::sum);
        return n;
    }

    private void same(String what, Map<String, Integer> want, Map<String, Integer> got) {
        for (String k : StatusMarks.KEYS) {
            if (want.getOrDefault(k, 0).intValue() != got.getOrDefault(k, 0).intValue()) problem(what + ": " + k + " drawn " + got.getOrDefault(k, 0)
                    + " times, expected " + want.getOrDefault(k, 0));
        }
        LOGGER.info("[smoketest] M82.1 {}: drawn {}", what, got);
    }

    private void checkFish() {
        TankView v = view();
        if (v == null) {
            problem("no tank view");
            return;
        }
        List<Integer> all = new ArrayList<>();
        for (var e : expectTank.entrySet()) {
            TankView.Inhabitant i = v.inhabitants.stream().filter(x -> x.customName().equals(e.getKey())).findFirst().orElse(null);
            if (i == null) {
                problem("not in the list: " + e.getKey());
                continue;
            }
            all.add(i.marks());
            if (i.marks() != e.getValue()) problem("'" + e.getKey() + "': marks " + names(i.marks()) + ", expected " + names(e.getValue()));
            else LOGGER.info("[smoketest] M82.1 '{}': {}", e.getKey(), names(i.marks()));
        }
        same("fish page", counts(all), drawn());
        // the long name: all four marks, inside the list (the name is cut for them)
        var last = StatusMarkIcons.DRAWN.stream().filter(d -> d.key().equals("stressed")).reduce((a, bb) -> bb).orElse(null);
        if (mc.gui.screen() instanceof TankScreen s && last != null) {
            int[] o = s.listBoundsForTest();
            if (last.x() + StatusMarkIcons.SIZE > o[2]) problem("the last mark ends at x " + (last.x() + StatusMarkIcons.SIZE) + ", the list at " + o[2]);
        }
    }

    private void checkCritters(boolean open) {
        TankView v = view();
        if (v == null) {
            problem("no tank view");
            return;
        }
        TankView.CritterGroup neo = null, ram = null;
        for (var g : v.critters.groups) {
            if (g.species() == CritterSpecies.NEOCARIDINA.ordinal()) neo = g;
            if (g.species() == CritterSpecies.RAMSHORN.ordinal()) ram = g;
        }
        if (neo == null || ram == null) {
            problem("kinds missing: " + v.critters.groups);
            return;
        }
        int neoWant = StatusMarks.HUNGRY | StatusMarks.GRAVID | StatusMarks.STRESSED;
        if (neo.marks() != neoWant) problem("Neocaridina: " + names(neo.marks()) + ", expected " + names(neoWant));
        if (neo.count(StatusMarks.HUNGRY) != 1 || neo.count(StatusMarks.GRAVID) != 2 || neo.count(StatusMarks.STRESSED) != 6)
            problem("Neocaridina counts: hungry " + neo.hungry() + ", eggs " + neo.gravid() + ", stressed " + neo.stressed());
        if (ram.marks() != 0) problem("ramshorns: " + names(ram.marks()) + ", expected none");
        List<Integer> marks = new ArrayList<>();
        marks.add(neo.marks());
        marks.add(ram.marks());
        if (open) {
            // the first kind (Neocaridina) open: its six animals with their own marks
            int n = 0;
            for (var k : v.critters.animals) {
                if (k.species() != CritterSpecies.NEOCARIDINA.ordinal()) continue;
                marks.add(k.marks());
                n++;
                if ((k.marks() & StatusMarks.STRESSED) == 0) problem("shrimp " + k.id() + " not stressed: " + names(k.marks()));
            }
            if (n != 6) problem("six single Neocaridina: " + n);
        }
        same(open ? "small animals open" : "small animals", counts(marks), drawn());
    }

    private void checkByUuid(String what, Map<UUID, Integer> want, List<Object[]> got) {
        List<Integer> marks = new ArrayList<>();
        for (var e : want.entrySet()) {
            Object[] row = got.stream().filter(r -> r[0].equals(e.getKey())).findFirst().orElse(null);
            if (row == null) {
                problem(what + ": an animal is missing");
                continue;
            }
            int m = (Integer) row[1];
            marks.add(m);
            if (m != e.getValue()) problem(what + ": marks " + names(m) + ", expected " + names(e.getValue()));
        }
        same(what, counts(marks), drawn());
    }

    // ------------------------------------------------------------------ helpers

    /** The mouse onto the first (or last) drawn mark of this key: its tooltip shows. */
    private void hover(String key, boolean last) {
        StatusMarkIcons.Drawn d = null;
        for (var x : StatusMarkIcons.DRAWN) if (x.key().equals(key) && (d == null || last)) d = x;
        if (d == null) {
            problem("no drawn mark " + key + " to hover");
            return;
        }
        mouseTo(d.x() + 3, d.y() + 3);
    }

    private void language(String code) {
        mc.options.languageCode = code;
        mc.getLanguageManager().setSelected(code);
        mc.getLanguageManager().onResourceManagerReload(mc.getResourceManager());
        if (mc.gui.screen() != null) mc.gui.screen().resize(mc.getWindow().getGuiScaledWidth(), mc.getWindow().getGuiScaledHeight());
    }

    int problems() {
        return problems;
    }

    private void problem(String what) {
        problems++;
        LOGGER.error("[smoketest] M82.1 FAIL: {}", what);
    }

    private void look(BlockPos at, double back) {
        server(p -> p.teleportTo(p.level(), at.getX() + 1.5, at.getY() + 1.5 - p.getEyeHeight(), at.getZ() - back, java.util.Set.of(), 0F, 25F, false));
    }

    private void openTank(BlockPos at) {
        server(p -> {
            TankBlockEntity c = TankMultiblock.getController(p.level(), at);
            if (c == null) {
                problem("no tank at " + at);
                return;
            }
            org.overengineer.bettacraft.platform.Platform.get().openMenu(p, new net.minecraft.world.SimpleMenuProvider((id, inv, pl) -> new TankMenu(id, inv, c),
                    Component.translatable("gui.bettacraft.tank.title")), buf -> buf.writeBlockPos(c.getBlockPos()));
        });
    }

    private void closeAll() {
        then(1, () -> server(ServerPlayer::closeContainer));
        then(3, () -> mc.gui.setScreen(null));
    }

    private void mouseTo(int x, int y) {
        double scale = mc.getWindow().getGuiScale();
        mc.mouseHandler.onMove(mc.getWindow().handle(), x * scale, y * scale, 0, 0); // 26.3: never the OS cursor
        try {
            for (String f : new String[]{"xpos", "ypos"}) {
                java.lang.reflect.Field fld = net.minecraft.client.MouseHandler.class.getDeclaredField(f);
                fld.setAccessible(true);
                fld.setDouble(mc.mouseHandler, f.equals("xpos") ? x * scale : y * scale);
            }
        } catch (ReflectiveOperationException e) {
            // the production runtime has other field names: the cursor position above is enough there
        }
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
        try {
            st.action().run();
        } catch (RuntimeException | LinkageError e) {
            problems++;
            LOGGER.error("[smoketest] M82.1 FAIL: step threw", e);
        }
        return steps.isEmpty();
    }

    private void server(Consumer<ServerPlayer> action) {
        var server = mc.getSingleplayerServer();
        server.execute(() -> {
            try {
                action.accept(server.getPlayerList().getPlayers().getFirst());
            } catch (RuntimeException e) {
                problem("server step threw: " + e);
                LOGGER.error("[smoketest] M82.1 server step", e);
            }
        });
    }

    private void shot(String name) {
        Screenshot.grab(mc.gameDirectory, "bettacraft_m821_" + name + ".png", mc.gameRenderer.mainRenderTarget(), 1, c -> {});
    }
}
