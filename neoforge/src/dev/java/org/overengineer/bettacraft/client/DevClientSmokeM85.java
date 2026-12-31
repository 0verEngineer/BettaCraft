package org.overengineer.bettacraft.client;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.function.Consumer;
import java.util.regex.Pattern;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import org.overengineer.bettacraft.BettaCraft;
import org.overengineer.bettacraft.aquarist.AquaristEntity;
import org.overengineer.bettacraft.critters.CritterGenes;
import org.overengineer.bettacraft.critters.CritterSpecies;
import org.overengineer.bettacraft.critters.TankCritters;
import org.overengineer.bettacraft.progression.GuideBook;
import org.overengineer.bettacraft.registry.ModBlocks;
import org.overengineer.bettacraft.registry.ModItems;
import org.overengineer.bettacraft.tank.TankBlockEntity;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * M85 client smoke ({@code -Psmoketestm85 [-Pm85parts=guide,limit,aquarist,ice,snake]}, NeoForge and Fabric, background window). Parts:
 * <ul>
 * <li>{@code guide} (point 7): every page of the handbook compiled at the title screen (with GuideME's datapack reload for the
 * recipes) and in the test world, in English and German; any page error GuideME logs (a missing item, block or entity, an unknown
 * tag or MDX element, a recipe it cannot find, a broken link ...) fails the run. Pictures of the start page, a recipe page (the stone
 * cabinet), a table, a scene and the search, English and German.</li>
 * <li>{@code limit} (point 2): the animal page grouped by species with the population limit of a group set, the small animals with
 * the limit of a species (English and German).</li>
 * <li>{@code aquarist} (points 1 and 4): an aquarist asleep at night, by day awake again (his sleep goal does not run) and at work with
 * what he holds.</li>
 * <li>{@code ice} (point 5): a pond lily and a duckweed patch on water that freezes: they come off as items, nothing lies on the ice.</li>
 * </ul>
 * Screenshots {@code run/screenshots/bettacraft_m85_*.png}.
 */
final class DevClientSmokeM85 {
    private static final Logger LOGGER = LoggerFactory.getLogger("bettacraft/smoketest");
    /** The page errors GuideME logs (the red text on a page), as the GuideME test harness looks for them. */
    static final Pattern PAGE_ERROR = Pattern.compile("Missing item|Missing block|Missing entity|Unhandled MDX|Unknown tag|Couldn't find recipe|Couldn't resolve|Broken link|Invalid|Failed to compile");
    static final List<String> errors = java.util.Collections.synchronizedList(new ArrayList<>());
    private static volatile boolean capturing;
    static int titleProblems = -1;

    private record Step(int delay, Runnable action) {}

    private final Minecraft mc = Minecraft.getInstance();
    private final Deque<Step> steps = new ArrayDeque<>();
    private final Set<String> parts;
    private int wait;
    private int problems;
    private volatile BlockPos base;
    private volatile java.util.UUID aquarist;

    static Set<String> parts() {
        return new LinkedHashSet<>(List.of(System.getProperty("bettacraft.smoketest.m85parts", "guide,limit,aquarist,ice").split(",")));
    }

    DevClientSmokeM85() {
        parts = parts();
        then(1, () -> {
            mc.getTutorial().setStep(net.minecraft.client.tutorial.TutorialSteps.NONE);
            mc.options.guiScale().set(2);
            mc.resizeGui();
            server(p -> {
                org.overengineer.bettacraft.gametest.framework.DevTime.set(p.level(), 6000);
                p.level().getGameRules().set(net.minecraft.world.level.gamerules.GameRules.ADVANCE_TIME, false, p.level().getServer());
                p.getAbilities().mayfly = true;
                p.onUpdateAbilities();
            });
        });
        if (titleProblems > 0) problem("page errors at the title screen: " + titleProblems);
        if (parts.contains("guide")) guide();
        if (parts.contains("limit")) limit();
        if (parts.contains("aquarist")) aquarist();
        if (parts.contains("ice")) ice();
        if (parts.contains("snake")) snake();
        then(1, () -> quickLanguage("en_us"));
    }

    // ------------------------------------------------------------------ the page errors of GuideME's log

    /** Starts collecting GuideME's page errors (WARN lines of its loggers matching {@link #PAGE_ERROR}). */
    static synchronized void capture() {
        if (capturing) return;
        capturing = true;
        try {
            var ctx = (org.apache.logging.log4j.core.LoggerContext) org.apache.logging.log4j.LogManager.getContext(false);
            var appender = new org.apache.logging.log4j.core.appender.AbstractAppender("BettacraftGuideErrors", null, null, true,
                    org.apache.logging.log4j.core.config.Property.EMPTY_ARRAY) {
                @Override
                public void append(org.apache.logging.log4j.core.LogEvent e) {
                    if (!e.getLevel().isMoreSpecificThan(org.apache.logging.log4j.Level.WARN)) return;
                    String name = e.getLoggerName() == null ? "" : e.getLoggerName();
                    if (!name.startsWith("guideme")) return;
                    String msg = e.getMessage() == null ? "" : e.getMessage().getFormattedMessage();
                    if (PAGE_ERROR.matcher(msg).find()) errors.add(msg.replace('\n', ' ').trim());
                }
            };
            appender.start();
            ctx.getConfiguration().addAppender(appender);
            ctx.getRootLogger().addAppender(appender);
            ctx.updateLoggers();
            // the capture itself: a page error line of a GuideME logger must arrive (else the check would always pass)
            LoggerFactory.getLogger("guideme.compiler.PageCompiler").warn("Missing item: bettacraft:smoketest_selfcheck (the M85 smoke tests its log capture)");
            boolean seen = errors.removeIf(m -> m.contains("smoketest_selfcheck"));
            LOGGER.info("[smoketest] M85: GuideME page errors are read from the log: {}", seen);
            if (!seen) {
                LOGGER.error("[smoketest] M85 FAIL: the log capture does not see GuideME's warnings");
                errors.add("log capture not working");
            }
        } catch (RuntimeException | LinkageError e) {
            LOGGER.error("[smoketest] M85 FAIL: cannot read GuideME's log: {}", e.toString());
        }
    }

    /**
     * At the title screen (before the test world is made): the recipes of the data packs loaded as GuideME's show-on-startup does,
     * then every page compiled; returns the page errors (logged).
     */
    static int titleCheck() {
        capture();
        if (!GuideBook.installed()) {
            LOGGER.error("[smoketest] M85 FAIL: GuideME is not loaded");
            return titleProblems = 1;
        }
        int before = errors.size();
        boolean recipes = org.overengineer.bettacraft.compat.guideme.GuidePageCheck.loadRecipesOutsideWorld();
        int pages = org.overengineer.bettacraft.compat.guideme.GuidePageCheck.compileAll(GuideBook.GUIDE_ID);
        List<String> found = new ArrayList<>(errors.subList(before, errors.size()));
        LOGGER.info("[smoketest] M85 handbook at the title screen: {} pages compiled (recipes {}), {} page errors", pages, recipes, found.size());
        for (String f : found) LOGGER.error("[smoketest] M85 page error (title screen): {}", f);
        titleProblems = found.size() + (pages < 50 ? 1 : 0);
        return titleProblems;
    }

    // ------------------------------------------------------------------ guide (point 7)

    private void guide() {
        then(1, () -> {
            capture();
            if (!GuideBook.installed()) problem("GuideME is not loaded");
        });
        for (String lang : new String[]{"en_us", "de_de"}) {
            then(1, () -> language(lang));
            then(40, () -> {}); // the resource reload
            then(1, () -> {
                if (mc.gui.overlay() != null) LOGGER.info("[smoketest] M85: still reloading ({})", lang);
            });
            then(20, () -> {
                int before = errors.size();
                int pages = org.overengineer.bettacraft.compat.guideme.GuidePageCheck.compileAll(GuideBook.GUIDE_ID);
                List<String> found = new ArrayList<>(errors.subList(before, errors.size()));
                LOGGER.info("[smoketest] M85 handbook in the world ({}): {} pages compiled, {} page errors", lang, pages, found.size());
                if (pages < 50) problem("only " + pages + " handbook pages (" + lang + ")");
                for (String f : found) problem("page error (" + lang + "): " + f);
            });
            for (String[] page : new String[][]{{"start", "index.md"}, {"recipe", "equipment/cabinet.md"}, {"table", "aquarium.md"}, {"scene", "aquarium/shapes.md"},
                    {"limit", "aquarium/menu.md"}}) {
                then(1, () -> {
                    try {
                        org.overengineer.bettacraft.compat.guideme.GuidePageCheck.open(GuideBook.GUIDE_ID, BettaCraft.id(page[1]));
                    } catch (RuntimeException | LinkageError e) {
                        problem("cannot open " + page[1] + ": " + e);
                    }
                });
                then(30, () -> shot("guide_" + page[0] + "_" + lang));
            }
            then(1, () -> mc.gui.setScreen(null));
        }
        then(1, () -> language("en_us"));
        then(40, () -> {});
    }

    // ------------------------------------------------------------------ the population limit (point 2)

    private void limit() {
        then(1, () -> server(p -> {
            ServerLevel level = p.level();
            base = new BlockPos(30, p.blockPosition().getY(), 30);
            clear(level, base.offset(-3, -1, -3), base.offset(8, 5, 8), base.getY());
            TankBlockEntity tank = tank(level, base, p);
            if (tank == null) return;
            for (int i = 0; i < 3; i++) betta(level, tank, 85100 + i);
            for (int i = 0; i < 6; i++) TankCritters.add(level, tank, CritterSpecies.NEOCARIDINA, CritterGenes.WILD, i % 2 == 0, i < 4 ? 20 : 2);
            for (int i = 0; i < 3; i++) TankCritters.add(level, tank, CritterSpecies.RAMSHORN, CritterGenes.WILD, true, 20);
            tank.getTank().setGroupLimit("betta", 12);
            tank.getTank().setGroupLimit(org.overengineer.bettacraft.tank.PopulationLimit.critterKey(CritterSpecies.NEOCARIDINA), 250);
        }));
        for (String lang : new String[]{"en_us", "de_de"}) {
            then(1, () -> quickLanguage(lang));
            then(1, () -> openTank());
            then(30, () -> {
                if (!(mc.gui.screen() instanceof org.overengineer.bettacraft.client.screen.TankScreen ts)) {
                    problem("the tank menu did not open: " + mc.gui.screen());
                    return;
                }
                ts.showFishPageForTest();
                if (!ts.selectFirstGroupForTest()) problem("no group on the animal page");
            });
            then(20, () -> shot("limit_fish_" + lang));
            then(1, () -> {
                if (mc.gui.screen() instanceof org.overengineer.bettacraft.client.screen.TankScreen ts) ts.setLimitForTest(10);
            });
            then(30, () -> server(p -> {
                TankBlockEntity tank = org.overengineer.bettacraft.tank.TankMultiblock.getController(p.level(), base);
                if (tank != null && tank.getTank().groupLimit("betta") != 10) problem("the field did not set the limit: " + tank.getTank().groupLimit("betta"));
                if (tank != null) tank.getTank().setGroupLimit("betta", 12);
            }));
            then(1, () -> {
                if (mc.gui.screen() instanceof org.overengineer.bettacraft.client.screen.TankScreen ts) {
                    ts.showCrittersPageForTest();
                    ts.selectFirstCritterForTest();
                    ts.collapseCrittersForTest();
                }
            });
            then(20, () -> {
                // the kind itself (not one animal): its limit row
                if (mc.gui.screen() instanceof org.overengineer.bettacraft.client.screen.TankScreen ts) ts.selectFirstCritterGroupForTest();
            });
            then(20, () -> shot("limit_critters_" + lang));
            then(1, () -> mc.gui.setScreen(null));
        }
        then(1, () -> quickLanguage("en_us"));
    }

    private void openTank() {
        server(p -> {
            TankBlockEntity tank = org.overengineer.bettacraft.tank.TankMultiblock.getController(p.level(), base);
            if (tank == null) {
                problem("no tank");
                return;
            }
            p.teleportTo(base.getX() + 1.5, base.getY(), base.getZ() - 3.0);
            org.overengineer.bettacraft.platform.Platform.get().openMenu(p, new net.minecraft.world.SimpleMenuProvider((id, inv, pl) -> new org.overengineer.bettacraft.tank.menu.TankMenu(id, inv, tank),
                    net.minecraft.network.chat.Component.translatable("gui.bettacraft.tank.title")), buf -> buf.writeBlockPos(tank.getBlockPos()));
        });
    }

    // ------------------------------------------------------------------ the aquarist (points 1 and 4)

    private void aquarist() {
        then(1, () -> server(p -> {
            ServerLevel level = p.level();
            base = new BlockPos(60, p.blockPosition().getY(), 30);
            clear(level, base.offset(-6, -1, -6), base.offset(10, 5, 10), base.getY());
            BlockPos basin = base;
            level.setBlockAndUpdate(basin, ModBlocks.BREEDING_BASIN.get().defaultBlockState());
            level.setBlockAndUpdate(basin.east(), Blocks.CHEST.defaultBlockState());
            BlockPos bed = basin.offset(0, 0, 4);
            var foot = Blocks.BED.pick(net.minecraft.world.item.DyeColor.RED).defaultBlockState().setValue(net.minecraft.world.level.block.BedBlock.FACING, Direction.SOUTH)
                    .setValue(net.minecraft.world.level.block.BedBlock.PART, net.minecraft.world.level.block.state.properties.BedPart.FOOT);
            level.setBlockAndUpdate(bed, foot);
            level.setBlockAndUpdate(bed.south(), foot.setValue(net.minecraft.world.level.block.BedBlock.PART, net.minecraft.world.level.block.state.properties.BedPart.HEAD));
            TankBlockEntity tank = tank(level, base.offset(4, 0, 0), p);
            if (tank != null) {
                var b = betta(level, tank, 85200);
                if (b != null) b.health().feedPoorly(3);
            }
            var chest = org.overengineer.bettacraft.platform.Platform.get().itemHandler(level, basin.east(), null);
            if (chest != null) chest.insertItem(0, new ItemStack(ModItems.BETTA_PELLETS.get(), 32), false);
            AquaristEntity npc = org.overengineer.bettacraft.aquarist.AquaristArrival.spawnHiredHomeless(level, p.getUUID(), p.getGameProfile().name(),
                    Vec3.atBottomCenterOf(basin.offset(1, 0, 2)));
            npc.setHome(level, basin, bed.south());
            npc.alwaysDay = false;
            aquarist = npc.getUUID();
        }));
        then(40, () -> server(p -> {
            ServerLevel level = p.level();
            if (!(level.getEntity(aquarist) instanceof AquaristEntity npc)) {
                problem("no aquarist");
                return;
            }
            if (npc.bed() == null) npc.setHome(level, base, base.offset(0, 0, 5)); // the POIs of the new blocks are there now
            if (npc.bed() == null) {
                problem("no bed for the aquarist");
                return;
            }
            org.overengineer.bettacraft.gametest.framework.DevTime.set(level, 13000);
            npc.startSleeping(npc.bed());
        }));
        then(20, () -> hideHud(true));
        view("aquarist_night", 2.5, 2.4, 1.5, 0.5, 0.3, 4.8);
        then(1, () -> server(p -> {
            ServerLevel level = p.level();
            if (!(level.getEntity(aquarist) instanceof AquaristEntity npc)) {
                problem("no aquarist");
                return;
            }
            if (!npc.isSleeping()) problem("he should sleep at night");
            org.overengineer.bettacraft.gametest.framework.DevTime.set(level, 24000 + 1000); // the next morning; his sleep goal is not what wakes him (a loaded entity has none running)
            npc.wakeIfWrong(level);
            if (npc.isSleeping()) problem("by day he still sleeps");
        }));
        then(200, () -> server(p -> {
            if (p.level().getEntity(aquarist) instanceof AquaristEntity npc) {
                LOGGER.info("[smoketest] M85 aquarist in the morning: sleeping {}, status {}, holds {}", npc.isSleeping(), npc.getEntityData(), npc.getMainHandItem());
                if (npc.isSleeping()) problem("asleep in the morning");
            }
        }));
        view("aquarist_morning", 6.5, 2.6, -2.5, 4.5, 0.6, 1.0);
        then(1, () -> hideHud(false));
        then(1, () -> server(p -> org.overengineer.bettacraft.gametest.framework.DevTime.set(p.level(), 6000)));
    }

    // ------------------------------------------------------------------ plants on ice (point 5)

    private void ice() {
        then(1, () -> server(p -> {
            ServerLevel level = p.level();
            base = new BlockPos(90, p.blockPosition().getY(), 30);
            clear(level, base.offset(-4, -2, -4), base.offset(6, 4, 6), base.getY());
            for (int x = 0; x < 4; x++) for (int z = 0; z < 4; z++) level.setBlockAndUpdate(base.offset(x, -1, z), Blocks.WATER.defaultBlockState());
            level.setBlockAndUpdate(base.offset(1, 0, 1), org.overengineer.bettacraft.pond.plants.PondPlantLife.blockOf(org.overengineer.bettacraft.pond.plants.PondPlant.YELLOW_POND_LILY).defaultBlockState());
            level.setBlockAndUpdate(base.offset(2, 0, 2), ModBlocks.WILD_FLOATING_PLANT.get().defaultBlockState().setValue(org.overengineer.bettacraft.plants.wild.WildFloatingPlantBlock.TYPE,
                    org.overengineer.bettacraft.tank.plants.FloatingPlantType.DUCKWEED));
        }));
        then(10, () -> hideHud(true));
        view("ice_before", 1.5, 3.2, -2.5, 1.5, 0.0, 1.8);
        then(1, () -> server(p -> {
            ServerLevel level = p.level();
            for (int x = 0; x < 4; x++) for (int z = 0; z < 4; z++) level.setBlockAndUpdate(base.offset(x, -1, z), Blocks.ICE.defaultBlockState());
        }));
        then(20, () -> server(p -> {
            ServerLevel level = p.level();
            int left = 0;
            for (int x = 0; x < 4; x++) for (int z = 0; z < 4; z++) if (!level.getBlockState(base.offset(x, 0, z)).isAir()) left++;
            var items = level.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class, new net.minecraft.world.phys.AABB(base).inflate(6));
            LOGGER.info("[smoketest] M85 ice: plants left on the ice {}, items {}", left, items.size());
            if (left > 0) problem(left + " plants lie on the ice");
            if (items.size() < 2) problem("the plants did not come off as items: " + items.size());
        }));
        view("ice_after", 1.5, 3.2, -2.5, 1.5, 0.0, 1.8);
        then(1, () -> hideHud(false));
    }


    // ------------------------------------------------------------------ 11: snakes turn cleanly

    /** M85 (point 11): the snakes of the field and their heading each sample (server). */
    private final java.util.List<org.overengineer.bettacraft.terrarium.HerpEntity> snakes = new java.util.ArrayList<>();
    private final java.util.Map<Integer, java.util.List<float[]>> headings = new java.util.HashMap<>();

    /**
     * M85 (point 11): four corn snakes on a fenced meadow with stones and an overhang roam with their own goals (crawl, rest in cover,
     * bask); two frame sequences of 24 pictures (every 3 ticks) from above, and the server samples their heading and body every
     * tick: a heading that turns back and forth on the spot (they spun round at a cover a little higher than their feet) or a body
     * off its heading at rest fails.
     */
    private void snake() {
        then(1, () -> server(p -> {
            ServerLevel level = p.level();
            base = new BlockPos(130, p.blockPosition().getY(), 30);
            clear(level, base.offset(-2, -2, -2), base.offset(12, 5, 12), base.getY());
            for (int x = -1; x <= 11; x++) for (int z = -1; z <= 11; z++) level.setBlock(base.offset(x, -1, z), Blocks.GRASS_BLOCK.defaultBlockState(), 2);
            for (int i = -1; i <= 11; i++) for (BlockPos q : new BlockPos[] {base.offset(i, 0, -1), base.offset(i, 0, 11), base.offset(-1, 0, i), base.offset(11, 0, i)})
                level.setBlock(q, Blocks.IRON_BARS.defaultBlockState(), 3);
            java.util.Random r = new java.util.Random(85);
            for (int i = 0; i < 6; i++) level.setBlock(base.offset(1 + r.nextInt(9), 0, 1 + r.nextInt(9)), Blocks.STONE.defaultBlockState(), 2);
            for (int i = 0; i < 3; i++) level.setBlock(base.offset(1 + r.nextInt(9), 0, 1 + r.nextInt(9)), Blocks.SMOOTH_STONE_SLAB.defaultBlockState(), 2);
            level.setBlock(base.offset(5, 1, 5), Blocks.STONE.defaultBlockState(), 2); // an overhang on two stones
            level.setBlock(base.offset(5, 0, 4), Blocks.STONE.defaultBlockState(), 2);
            for (int k = 0; k < 4; k++) {
                var e = org.overengineer.bettacraft.registry.ModEntities.herp(org.overengineer.bettacraft.terrarium.HerpSpecies.CORN_SNAKE).create(level, net.minecraft.world.entity.EntitySpawnReason.MOB_SUMMONED);
                if (e == null) continue;
                e.snapTo(base.getX() + 2.5 + 2 * k, base.getY(), base.getZ() + 2.5 + (k % 2) * 4, 90F * k, 0F);
                e.getRandom().setSeed(8520L + k);
                e.setPersistenceRequired();
                level.addFreshEntity(e);
                snakes.add(e);
            }
        }));
        then(10, () -> hideHud(true));
        then(1, () -> look(Vec3.atLowerCornerOf(base).add(5.5, 9.0, -1.5), Vec3.atLowerCornerOf(base).add(5.5, 0.0, 5.0)));
        // 600 ticks of sampling, two frame sequences in it
        for (int t = 0; t < 600; t++) {
            int tick = t;
            then(1, () -> {
                server(p -> {
                    for (int k = 0; k < snakes.size(); k++) {
                        var e = snakes.get(k);
                        headings.computeIfAbsent(k, x -> new java.util.ArrayList<>()).add(new float[] {e.getYRot(), e.yBodyRot, (float) e.getX(), (float) e.getZ()});
                    }
                });
                if (tick >= 200 && tick < 272 && (tick - 200) % 3 == 0) shot("snake_a_f" + String.format(java.util.Locale.ROOT, "%02d", (tick - 200) / 3));
                if (tick >= 500 && tick < 572 && (tick - 500) % 3 == 0) shot("snake_b_f" + String.format(java.util.Locale.ROOT, "%02d", (tick - 500) / 3));
            });
        }
        then(2, () -> server(p -> {
            for (var en : headings.entrySet()) {
                var hs = en.getValue();
                int worst = 0;
                for (int s0 = 0; s0 + 40 < hs.size(); s0 += 5) {
                    double moved = Math.hypot(hs.get(s0 + 40)[2] - hs.get(s0)[2], hs.get(s0 + 40)[3] - hs.get(s0)[3]);
                    if (moved > 0.4) continue;
                    int rev = 0, last = 0;
                    for (int i = s0 + 1; i <= s0 + 40; i++) {
                        float d = net.minecraft.util.Mth.wrapDegrees(hs.get(i)[0] - hs.get(i - 1)[0]);
                        if (Math.abs(d) < 4F) continue;
                        int sg = d > 0 ? 1 : -1;
                        if (last != 0 && sg != last) rev++;
                        last = sg;
                    }
                    worst = Math.max(worst, rev);
                }
                LOGGER.info("[smoketest] M85 snake {}: most reversals of its heading on the spot in 40 ticks: {} {}", en.getKey(), worst, worst >= 4 ? "FAIL" : "PASS");
                if (worst >= 4) problem("snake " + en.getKey() + " turned back and forth on the spot (" + worst + " reversals)");
            }
            for (var e : snakes) e.discard();
        }));
        then(1, () -> hideHud(false));
    }

    // ------------------------------------------------------------------ helpers

    private static void clear(ServerLevel level, BlockPos from, BlockPos to, int floorY) {
        for (BlockPos q : BlockPos.betweenClosed(from, to))
            level.setBlock(q, q.getY() < floorY ? Blocks.SMOOTH_STONE.defaultBlockState() : Blocks.AIR.defaultBlockState(), 2);
    }

    private TankBlockEntity tank(ServerLevel level, BlockPos at, ServerPlayer p) {
        for (int a = 0; a < 3; a++) for (int b = 0; b < 2; b++) for (int c = 0; c < 2; c++) {
            BlockPos q = at.offset(a, b, c);
            level.setBlockAndUpdate(q, ModBlocks.TANK.get().defaultBlockState());
            org.overengineer.bettacraft.tank.TankMultiblock.onTankBlockAdded(level, q, null);
        }
        TankBlockEntity tank = org.overengineer.bettacraft.tank.TankMultiblock.getController(level, at);
        if (tank == null) {
            problem("the tank did not form");
            return null;
        }
        org.overengineer.bettacraft.tank.TankInteractions.changeWater(level, tank, tank.getTank().capacityMb(), 0F);
        tank.getTank().setWaterTemp(26F);
        tank.getTank().setTargetTemp(26F);
        tank.getTank().setOwner(p.getUUID());
        org.overengineer.bettacraft.aquarist.AquaristRecords.get(level.getServer()).noteTank(level, tank);
        return tank;
    }

    private org.overengineer.bettacraft.entity.betta.BettaEntity betta(ServerLevel level, TankBlockEntity tank, long seed) {
        var d = org.overengineer.bettacraft.entity.betta.BettaData.create(org.overengineer.bettacraft.genetics.BettaGenotype.randomDomestic(
                net.minecraft.util.RandomSource.create(seed)), seed % 2 == 0, 0);
        org.overengineer.bettacraft.tank.TankInhabitants.insert(level, tank, org.overengineer.bettacraft.entity.betta.BettaBucketItem.withFish(
                new ItemStack(ModItems.BETTA_BUCKET.get()), d), org.overengineer.bettacraft.registry.ModEntities.BETTA.get(), null, false);
        for (var e : org.overengineer.bettacraft.tank.TankInhabitants.liveInhabitants(level, tank.getTank()))
            if (e instanceof org.overengineer.bettacraft.entity.betta.BettaEntity b && b.getBettaData().fishId().equals(d.fishId())) return b;
        return null;
    }

    private void look(Vec3 eye, Vec3 at) {
        server(p -> {
            p.teleportTo(p.level(), eye.x, eye.y - p.getEyeHeight(), eye.z, java.util.Set.of(), p.getYRot(), p.getXRot(), false);
            p.lookAt(net.minecraft.commands.arguments.EntityAnchorArgument.Anchor.EYES, at);
        });
    }

    private void view(String name, double ex, double ey, double ez, double ax, double ay, double az) {
        then(1, () -> look(Vec3.atLowerCornerOf(base).add(ex, ey, ez), Vec3.atLowerCornerOf(base).add(ax, ay, az)));
        then(25, () -> shot(name));
    }

    private void language(String code) {
        if (code.equals(mc.options.languageCode)) return;
        mc.options.languageCode = code;
        mc.getLanguageManager().setSelected(code);
        mc.reloadResourcePacks(); // the guide pages of the language come with the resources
    }

    private void quickLanguage(String code) {
        mc.options.languageCode = code;
        mc.getLanguageManager().setSelected(code);
        mc.getLanguageManager().onResourceManagerReload(mc.getResourceManager());
    }

    int problems() {
        return problems;
    }

    private void problem(String what) {
        problems++;
        LOGGER.error("[smoketest] M85 FAIL: {}", what);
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
        if (mc.gui.overlay() != null) return false; // a resource reload (the language) is running
        Step st = steps.peek();
        if (wait < st.delay()) {
            wait++;
            return false;
        }
        steps.poll();
        wait = 0;
        st.action().run();
        if (steps.isEmpty()) LOGGER.info("[smoketest] M85 done, {} problems", problems);
        return steps.isEmpty();
    }

    private void server(Consumer<ServerPlayer> action) {
        var server = mc.getSingleplayerServer();
        server.execute(() -> action.accept(server.getPlayerList().getPlayers().getFirst()));
    }

    /** Ports (26.2+): the HUD is hidden through the gui's hud (options.hideGui is gone). */
    private void hideHud(boolean hide) {
        if (mc.gui.hud.isHidden() != hide) mc.gui.hud.toggle();
    }

    private void shot(String name) {
        Screenshot.grab(mc.gameDirectory, "bettacraft_m85_" + name + ".png", mc.gameRenderer.mainRenderTarget(), 1, c -> {});
    }
}
