package org.overengineer.bettacraft.client;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.function.Consumer;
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
import org.overengineer.bettacraft.aquarist.AquaristEntity;
import org.overengineer.bettacraft.aquarist.AquaristFood;
import org.overengineer.bettacraft.aquarist.AquaristTask;
import org.overengineer.bettacraft.aquarist.AquaristWork;
import org.overengineer.bettacraft.food.FoodBenchBlock;
import org.overengineer.bettacraft.registry.ModBlocks;
import org.overengineer.bettacraft.registry.ModItems;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * M84.1 client smoke ({@code -Psmoketestm841 [-Pm841parts=bench,aquarist,handbook,shaft] [-Pm841tag=before|after]}, NeoForge and
 * Fabric, background window). Parts:
 * <ul>
 * <li>{@code bench}: the food bench in a row, an L (the corner of the user's picture), a T, a cross, a 2x2 and a U, from above at
 * an angle and from below (the shelf); the states are checked (inner corners only where the bench diagonally there is one).</li>
 * <li>{@code aquarist}: an aquarist at a bench with raw materials in his chest, water nearby and a furnace 12 blocks from his basin;
 * three food rounds as he does them (fill, craft, put down, load the furnace), photographed; the picture for the handbook.</li>
 * <li>{@code handbook} (NeoForge, GuideME): pages with ids and tags without and with the option "Technical details".</li>
 * <li>{@code shaft} (with Create, -Pcreate): a cabinet with the drive on its back and a Create shaft into it, next to a plain Create
 * shaft, from four sides (the flange of point 8).</li>
 * </ul>
 * Screenshots {@code run/screenshots/bettacraft_m841_<tag>_*.png}.
 */
final class DevClientSmokeM841 {
    private static final Logger LOGGER = LoggerFactory.getLogger("bettacraft/smoketest");

    private record Step(int delay, Runnable action) {}

    private final Minecraft mc = Minecraft.getInstance();
    private final Deque<Step> steps = new ArrayDeque<>();
    private final Set<String> parts;
    private final String tag = System.getProperty("bettacraft.smoketest.m841tag", "after");
    private int wait;
    private int problems;
    private volatile BlockPos base;
    private volatile java.util.UUID aquarist;

    DevClientSmokeM841() {
        parts = new LinkedHashSet<>(List.of(System.getProperty("bettacraft.smoketest.m841parts", "bench,aquarist,handbook,shaft").split(",")));
        then(1, () -> {
            mc.getTutorial().setStep(net.minecraft.client.tutorial.TutorialSteps.NONE);
            mc.options.guiScale().set(2);
            mc.resizeGui();
            server(p -> {
                org.overengineer.bettacraft.gametest.framework.DevTime.set(p.level(), 6000);
                p.level().getGameRules().set(net.minecraft.world.level.gamerules.GameRules.ADVANCE_TIME, false, p.level().getServer());
            });
        });
        if (parts.contains("bench")) bench();
        if (parts.contains("aquarist")) aquarist();
        if (parts.contains("handbook")) handbook();
        if (parts.contains("shaft")) shaft();
        if (parts.contains("tub")) tub(); // M84.1 point 11
    }

    // ------------------------------------------------------------------ helpers for building

    private static void clear(ServerLevel level, BlockPos from, BlockPos to, int floorY) {
        for (BlockPos q : BlockPos.betweenClosed(from, to))
            level.setBlock(q, q.getY() < floorY ? Blocks.SMOOTH_STONE.defaultBlockState() : Blocks.AIR.defaultBlockState(), 2);
    }

    private static void bench(ServerLevel level, BlockPos p) {
        level.setBlockAndUpdate(p, ModBlocks.FOOD_BENCH.get().defaultBlockState());
        level.setBlockAndUpdate(p, FoodBenchBlock.connected(level, p, level.getBlockState(p)));
    }

    private void look(Vec3 eye, Vec3 at) {
        server(p -> {
            p.teleportTo(p.level(), eye.x, eye.y - p.getEyeHeight(), eye.z, java.util.Set.of(), p.getYRot(), p.getXRot(), false);
            p.lookAt(net.minecraft.commands.arguments.EntityAnchorArgument.Anchor.EYES, at);
        });
    }

    // ------------------------------------------------------------------ part bench (F1)

    private void bench() {
        then(1, () -> server(p -> {
            ServerLevel level = p.level();
            base = new BlockPos(40, p.blockPosition().getY(), 40);
            clear(level, base.offset(-4, -1, -4), base.offset(40, 6, 12), base.getY());
            BlockPos row = base, l = base.offset(8, 0, 0), t = base.offset(16, 0, 0), x = base.offset(25, 0, 1), sq = base.offset(32, 0, 0), u = base.offset(0, 0, 7);
            for (int i = 0; i < 3; i++) bench(level, row.east(i));
            // the L of the user's picture: three along x, then two along z from the end
            for (int i = 0; i < 3; i++) bench(level, l.east(i));
            for (int i = 1; i < 3; i++) bench(level, l.east(2).south(i));
            for (int i = 0; i < 3; i++) bench(level, t.east(i));
            bench(level, t.east().south());
            bench(level, t.east().south(2));
            bench(level, x);
            for (Direction d : Direction.Plane.HORIZONTAL) bench(level, x.relative(d));
            for (int i = 0; i < 2; i++) for (int j = 0; j < 2; j++) bench(level, sq.offset(i, 0, j));
            for (BlockPos q : List.of(u, u.south(), u.south().east(), u.south().east(2), u.east(2))) bench(level, q);
            // a jar on some of them, as in use
            level.setBlockAndUpdate(l.east().above(), ModBlocks.CULTURE_JARS.get().defaultBlockState());
            if (level.getBlockEntity(l.east().above()) instanceof org.overengineer.bettacraft.food.CultureJarsBlockEntity j) {
                j.add(new ItemStack(ModItems.INFUSORIA_CULTURE.get()), level.getGameTime());
                j.add(new ItemStack(ModItems.ARTEMIA_CULTURE.get()), level.getGameTime());
            }
            // checks: the L corner has no inner corner, the 2x2 has four
            var lc = level.getBlockState(l.east(2));
            boolean ok = lc.getValue(FoodBenchBlock.WEST) && lc.getValue(FoodBenchBlock.SOUTH) && !lc.getValue(FoodBenchBlock.SOUTH_WEST);
            for (int i = 0; i < 2; i++) for (int j = 0; j < 2; j++) {
                var s = level.getBlockState(sq.offset(i, 0, j));
                ok &= s.getValue(FoodBenchBlock.NORTH_EAST) || s.getValue(FoodBenchBlock.SOUTH_EAST) || s.getValue(FoodBenchBlock.SOUTH_WEST) || s.getValue(FoodBenchBlock.NORTH_WEST);
            }
            if (!ok) problem("the bench states are wrong (L corner " + lc + ")");
            p.level().getServer().tickRateManager().setFrozen(false);
        }));
        then(20, () -> hideHud(true));
        // the L as in the user's picture: from the outer side, a little above, looking down at the corner
        view("bench_L", 8 + 4.6, 2.4, -2.2, 8 + 1.6, 0.6, 1.2);
        view("bench_L_below", 8 + 4.8, 0.9, -1.6, 8 + 2.2, 0.25, 1.0);
        view("bench_L_top", 8 + 1.8, 5.2, 1.4, 8 + 1.8, 0.9, 1.4);
        view("bench_row", 1.5, 2.6, -3.0, 1.5, 0.8, 0.5);
        view("bench_T", 16 + 1.5, 3.4, -2.6, 16 + 1.5, 0.8, 1.2);
        view("bench_cross", 25.5, 4.2, -2.0, 25.5, 0.8, 1.5);
        view("bench_2x2", 33.0, 3.0, -2.4, 33.0, 0.8, 1.0);
        view("bench_U", 1.5 + 0.5, 3.6, 4.0, 1.5 + 0.5, 0.8, 8.0);
        then(1, () -> hideHud(false));
    }

    /** A picture from {@code eye} towards {@code at}, both relative to {@link #base} (block coordinates). */
    private void view(String name, double ex, double ey, double ez, double ax, double ay, double az) {
        then(1, () -> look(Vec3.atLowerCornerOf(base).add(ex, ey, ez), Vec3.atLowerCornerOf(base).add(ax, ay, az)));
        then(25, () -> shot(name));
    }

    // ------------------------------------------------------------------ part aquarist (point 5)

    private void aquarist() {
        then(1, () -> server(p -> {
            ServerLevel level = p.level();
            base = new BlockPos(110, p.blockPosition().getY(), 40);
            clear(level, base.offset(-10, -1, -6), base.offset(18, 6, 14), base.getY());
            for (BlockPos q : BlockPos.betweenClosed(base.offset(-10, -1, -6), base.offset(18, -1, 14))) level.setBlock(q, Blocks.GRASS_BLOCK.defaultBlockState(), 2);
            // the bench (an L), a food maker beside it, a pond beside it, a chest, a furnace 12 blocks from his basin
            for (int i = 0; i < 3; i++) bench(level, base.east(i));
            bench(level, base.east(2).south());
            level.setBlockAndUpdate(base.north(), ModBlocks.FOOD_MAKER.get().defaultBlockState());
            for (BlockPos w : List.of(base.offset(5, -1, 0), base.offset(6, -1, 0), base.offset(5, -1, 1), base.offset(6, -1, 1))) level.setBlockAndUpdate(w, Blocks.WATER.defaultBlockState());
            BlockPos basin = base.offset(-4, 0, 3);
            level.setBlockAndUpdate(basin, ModBlocks.BREEDING_BASIN.get().defaultBlockState());
            level.setBlockAndUpdate(basin.east(), Blocks.CHEST.defaultBlockState());
            var foot = Blocks.BED.pick(net.minecraft.world.item.DyeColor.RED).defaultBlockState().setValue(net.minecraft.world.level.block.BedBlock.FACING, Direction.SOUTH)
                    .setValue(net.minecraft.world.level.block.BedBlock.PART, net.minecraft.world.level.block.state.properties.BedPart.FOOT);
            level.setBlockAndUpdate(basin.offset(0, 0, 4), foot);
            level.setBlockAndUpdate(basin.offset(0, 0, 5), foot.setValue(net.minecraft.world.level.block.BedBlock.PART, net.minecraft.world.level.block.state.properties.BedPart.HEAD));
            BlockPos furnace = basin.offset(12, 0, -2);
            level.setBlockAndUpdate(furnace, Blocks.FURNACE.defaultBlockState().setValue(net.minecraft.world.level.block.FurnaceBlock.FACING, Direction.NORTH));
            // a tank of his with a betta
            BlockPos tankAt = base.offset(-8, 0, -4);
            for (int a = 0; a < 3; a++) for (int b = 0; b < 2; b++) for (int c = 0; c < 2; c++) {
                BlockPos q = tankAt.offset(a, b, c);
                level.setBlockAndUpdate(q, ModBlocks.TANK.get().defaultBlockState());
                org.overengineer.bettacraft.tank.TankMultiblock.onTankBlockAdded(level, q, null);
            }
            var tank = org.overengineer.bettacraft.tank.TankMultiblock.getController(level, tankAt);
            if (tank != null) {
                org.overengineer.bettacraft.tank.TankInteractions.changeWater(level, tank, tank.getTank().capacityMb(), 0F);
                tank.getTank().setOwner(p.getUUID());
                org.overengineer.bettacraft.aquarist.AquaristRecords.get(level.getServer()).noteTank(level, tank);
                var d = org.overengineer.bettacraft.entity.betta.BettaData.create(org.overengineer.bettacraft.genetics.BettaGenotype.randomDomestic(
                        net.minecraft.util.RandomSource.create(84101)), false, 0);
                org.overengineer.bettacraft.tank.TankInhabitants.insert(level, tank, org.overengineer.bettacraft.entity.betta.BettaBucketItem.withFish(
                        new ItemStack(ModItems.BETTA_BUCKET.get()), d), org.overengineer.bettacraft.registry.ModEntities.BETTA.get(), null, false);
            }
            var chest = org.overengineer.bettacraft.platform.Platform.get().itemHandler(level, basin.east(), null);
            if (chest != null) {
                for (ItemStack s : List.of(new ItemStack(Items.GLASS_BOTTLE, 16), new ItemStack(Items.WHEAT, 32), new ItemStack(Items.KELP, 16),
                        new ItemStack(Items.COD, 8), new ItemStack(ModItems.ARTEMIA_CYSTS.get(), 4), new ItemStack(Items.CALCITE, 4),
                        new ItemStack(ModItems.SEA_SALT.get(), 2), new ItemStack(Items.COAL, 8), new ItemStack(Items.EMERALD, 8))) put(chest, s);
            }
            AquaristEntity npc = org.overengineer.bettacraft.aquarist.AquaristArrival.spawnHiredHomeless(level, p.getUUID(), p.getGameProfile().name(),
                    Vec3.atBottomCenterOf(basin.offset(1, 0, 2)));
            npc.setHome(level, basin, basin.offset(0, 0, 5));
            npc.alwaysDay = true;
            aquarist = npc.getUUID();
        }));
        then(60, () -> hideHud(true)); // he finds his home a moment after he came
        view("aquarist_setup", 1.0, 5.5, -7.5, 1.5, 0.5, 1.5);
        for (int r = 1; r <= 3; r++) {
            int round = r;
            then(1, () -> server(p -> {
                ServerLevel level = p.level();
                if (!(level.getEntity(aquarist) instanceof AquaristEntity npc)) {
                    problem("no aquarist");
                    return;
                }
                npc.setTaskLevel(AquaristTask.FOOD, 3);
                if (npc.workplace() == null) npc.setHome(level, base.offset(-4, 0, 3), base.offset(-4, 0, 8));
                // the round as he walks it (the test does the walking: fetch, water, bench, furnaces, chest)
                AquaristFood.Need n = AquaristFood.due(level, npc);
                npc.setFoodRound(n);
                if (n == null) {
                    LOGGER.info("[smoketest] M84.1 aquarist round {}: nothing due, missing {} (workplace {})", round, npc.foodMissing(), npc.workplace());
                    if (round == 1) problem("round 1: nothing due");
                    return;
                }
                AquaristWork.perform(level, npc, new AquaristWork.Job(AquaristWork.Kind.FETCH_FOOD_SUPPLIES, null));
                if (n.plan() != null && n.plan().water != null) AquaristWork.perform(level, npc, new AquaristWork.Job(AquaristWork.Kind.FOOD_FILL, null, null, n.plan().water));
                AquaristWork.perform(level, npc, new AquaristWork.Job(AquaristWork.Kind.FOOD_WORK, null, null, n.bench().getFirst()));
                if (n.plan() != null) for (BlockPos f : n.plan().furnaces()) AquaristWork.perform(level, npc, new AquaristWork.Job(AquaristWork.Kind.FOOD_FURNACE, null, null, f));
                AquaristWork.perform(level, npc, new AquaristWork.Job(AquaristWork.Kind.DEPOSIT, null));
                LOGGER.info("[smoketest] M84.1 aquarist round {}: {}, missing {}", round, n.plan(), npc.foodMissing());
                if (round == 1 && (n.plan() == null || n.plan().crafts.isEmpty() || n.plan().loads.isEmpty())) problem("round 1 made nothing: " + n.plan());
                // the furnace finishes at once (the smoke does not wait ten seconds per item)
                BlockPos furnace = npc.workplace().offset(12, 0, -2);
                if (level.getBlockEntity(furnace) instanceof net.minecraft.world.level.block.entity.AbstractFurnaceBlockEntity fb && !fb.getItem(0).isEmpty()) {
                    var rec = level.recipeAccess().getRecipeFor(net.minecraft.world.item.crafting.RecipeType.SMELTING,
                            new net.minecraft.world.item.crafting.SingleRecipeInput(fb.getItem(0)), level);
                    if (rec.isPresent()) {
                        fb.setItem(2, rec.get().value().assemble(new net.minecraft.world.item.crafting.SingleRecipeInput(fb.getItem(0))).copyWithCount(fb.getItem(0).getCount()));
                        fb.setItem(0, ItemStack.EMPTY);
                    }
                }
            }));
            view("aquarist_round" + r, 1.0, 4.2, -5.5, 1.5, 0.6, 1.0);
        }
        view("aquarist_furnace", -4 + 12 + 0.5, 2.0, 3 - 2 - 3.0, -4 + 12 + 0.5, 0.5, 3 - 2 + 0.5);
        // the handbook picture: the bench with its jars, the food maker, the water, the chest and the furnace
        view("handbook_food_bench_setup", -2.0, 4.6, -5.0, 2.5, 0.2, 1.8);
        then(1, () -> server(p -> {
            if (!(p.level().getEntity(aquarist) instanceof AquaristEntity npc)) return;
            var status = AquaristFood.benchStatus(p.level(), FoodBenchBlock.group(p.level(), base));
            LOGGER.info("[smoketest] M84.1 bench status: {}", status == null ? "none" : status.getString());
            if (status == null) problem("the bench does not name the aquarist");
            p.sendSystemMessage(status == null ? net.minecraft.network.chat.Component.literal("-") : status);
            // M84.1 point 12: what he says once a day, per food (said again here for the picture)
            if (!npc.foodMissing().isEmpty()) p.sendSystemMessage(net.minecraft.network.chat.Component.translatable("message.bettacraft.aquarist.complaint.food_missing",
                    org.overengineer.bettacraft.aquarist.AquaristCook.missingText(npc.foodMissing(), org.overengineer.bettacraft.aquarist.FoodMissing.CHAT_FOODS))
                    .withStyle(net.minecraft.ChatFormatting.YELLOW));
            for (String e : npc.foodMissing()) LOGGER.info("[smoketest] M84.1 point 12 lacks: {} -> {}", e,
                    org.overengineer.bettacraft.aquarist.AquaristCook.missingLine(e).getString());
            if (npc.foodMissing().stream().anyMatch(e -> e.contains("key:water ") || e.endsWith("key:water"))) problem("water is reported missing beside the pond: " + npc.foodMissing());
            menuView = org.overengineer.bettacraft.aquarist.AquaristMenu.view(p, npc);
        }));
        then(1, () -> hideHud(false));
        then(20, () -> mc.gui.setScreen(new net.minecraft.client.gui.screens.ChatScreen("", false)));
        then(20, () -> shot("aquarist_chat"));
        // straight from the chat to his menu (a moment without a screen would pause the game in the background window); the menu
        // closes when he is more than 8 blocks away, so the player stands beside him
        then(1, () -> server(p -> {
            if (p.level().getEntity(aquarist) instanceof AquaristEntity npc) p.teleportTo(npc.getX() + 1.5, npc.getY(), npc.getZ() - 1.5);
        }));
        then(5, () -> {
            if (menuView == null) problem("no view of his menu");
            else org.overengineer.bettacraft.client.screen.AquaristScreen.accept(menuView);
        });
        then(30, () -> {
            if (mc.gui.screen() == null) problem("the aquarist menu did not open");
            shot("aquarist_menu");
        });
        // the mouse on the line of what he lacks: every food in the tooltip
        then(1, () -> {
            int w = mc.getWindow().getGuiScaledWidth(), hh = mc.getWindow().getGuiScaledHeight();
            int sw = Math.max(300, Math.min(344, w - 6));
            int left = (w - sw) / 2, top = Math.max(0, (hh - 236) / 2);
            mouseTo(left + 60, top + 202);
        });
        then(10, () -> shot("aquarist_menu_missing"));
        then(1, () -> mc.gui.setScreen(null));
    }

    private volatile net.minecraft.nbt.CompoundTag menuView;

    /** The mouse at a GUI position (the window is in the background: the cursor and the handler's position both). */
    private void mouseTo(int x, int y) {
        double scale = mc.getWindow().getGuiScale();
        mc.mouseHandler.onMove(mc.getWindow().handle(), x * scale, y * scale, 0, 0); // never the OS cursor (SDL)
        try {
            for (String f : new String[]{"xpos", "ypos"}) {
                java.lang.reflect.Field fld = net.minecraft.client.MouseHandler.class.getDeclaredField(f);
                fld.setAccessible(true);
                fld.setDouble(mc.mouseHandler, f.equals("xpos") ? x * scale : y * scale);
            }
        } catch (ReflectiveOperationException e) {
            LOGGER.warn("[smoketest] cannot move the mouse: {}", e.toString());
        }
    }

    private static void put(org.overengineer.bettacraft.platform.item.IItemHandler h, ItemStack s) {
        ItemStack rest = s;
        for (int i = 0; i < h.getSlots() && !rest.isEmpty(); i++) rest = h.insertItem(i, rest, false);
    }

    // ------------------------------------------------------------------ part handbook (point 6)

    private void handbook() {
        if (System.getProperty("bettacraft.smoketest.fabric") != null) {
            then(1, () -> LOGGER.info("[smoketest] M84.1 handbook: GuideME is NeoForge only (the Patchouli book drops the technical details)"));
            return;
        }
        for (boolean tech : new boolean[]{false, true}) {
            then(1, () -> org.overengineer.bettacraft.config.ClientConfig.HANDBOOK_TECHNICAL.set(tech));
            for (String page : new String[]{"terrarium/minecraft_pets.md", "plants/foreign_plants.md", "food/food_bench.md", "settings/foreign_animal_list.md"}) {
                then(10, () -> openGuide(page));
                then(30, () -> {
                    if (mc.gui.screen() == null) {
                        problem("the handbook did not open at " + page);
                        return;
                    }
                    mc.mouseHandler.onMove(mc.getWindow().handle(), 0, 0, 0, 0); // never the OS cursor (SDL)
                    shot("handbook_" + (tech ? "tech" : "plain") + "_" + page.replace('/', '_').replace(".md", ""));
                });
                then(1, () -> mc.gui.setScreen(null));
            }
        }
        then(1, () -> org.overengineer.bettacraft.config.ClientConfig.HANDBOOK_TECHNICAL.set(false));
    }

    private void openGuide(String page) {
        try {
            Class<?> c = Class.forName("org.overengineer.bettacraft.compat.guideme.GuideMECompat");
            c.getMethod("open", net.minecraft.world.entity.player.Player.class, net.minecraft.resources.Identifier.class, net.minecraft.resources.Identifier.class)
                    .invoke(null, mc.player, org.overengineer.bettacraft.progression.GuideBook.GUIDE_ID, org.overengineer.bettacraft.BettaCraft.id(page));
        } catch (ReflectiveOperationException | LinkageError e) {
            LOGGER.info("[smoketest] M84.1 handbook: no GuideME here ({})", e.toString());
        }
    }

    // ------------------------------------------------------------------ part shaft (point 8, with Create)

    private void shaft() {
        if (!org.overengineer.bettacraft.platform.Platform.get().isModLoaded("create")) {
            then(1, () -> LOGGER.info("[smoketest] M84.1 shaft: Create is not loaded (-Pcreate), part skipped"));
            return;
        }
        then(1, () -> server(p -> {
            ServerLevel level = p.level();
            base = new BlockPos(160, p.blockPosition().getY(), 40);
            clear(level, base.offset(-6, -1, -6), base.offset(10, 6, 10), base.getY());
            var shaftBlock = net.minecraft.core.registries.BuiltInRegistries.BLOCK.getValue(net.minecraft.resources.Identifier.fromNamespaceAndPath("create", "shaft"));
            // a tank on two cabinets; the left cabinet takes the shaft at its back (north), a Create shaft runs into it from the north
            BlockPos cab = base;
            for (int i = 0; i < 2; i++) level.setBlockAndUpdate(cab.east(i), ModBlocks.CABINET.get().defaultBlockState()
                    .setValue(org.overengineer.bettacraft.equipment.CabinetBlock.FACING, Direction.SOUTH));
            if (level.getBlockEntity(cab) instanceof org.overengineer.bettacraft.equipment.CabinetBlockEntity c) c.setDriveSide(org.overengineer.bettacraft.equipment.DriveSide.BACK);
            if (level.getBlockEntity(cab.east()) instanceof org.overengineer.bettacraft.equipment.CabinetBlockEntity c) c.setDriveSide(org.overengineer.bettacraft.equipment.DriveSide.LEFT);
            var axisZ = shaftBlock.defaultBlockState().hasProperty(net.minecraft.world.level.block.state.properties.BlockStateProperties.AXIS)
                    ? shaftBlock.defaultBlockState().setValue(net.minecraft.world.level.block.state.properties.BlockStateProperties.AXIS, Direction.Axis.Z) : shaftBlock.defaultBlockState();
            level.setBlockAndUpdate(cab.north(), axisZ);
            level.setBlockAndUpdate(cab.north(2), axisZ);
            // the right cabinet's drive is on its left (east, it faces south): no shaft there, the bare flange
            // a plain Create shaft beside for comparison
            level.setBlockAndUpdate(cab.offset(4, 0, -1), axisZ);
            level.setBlockAndUpdate(cab.offset(4, 0, -2), axisZ);
        }));
        then(20, () -> hideHud(true));
        view("shaft_back_left", -1.6, 1.8, -2.6, 0.5, 0.5, 0.0);
        view("shaft_back_right", 2.6, 1.6, -2.4, 0.5, 0.5, 0.0);
        view("shaft_above", 0.5, 3.0, -1.4, 0.5, 0.5, -0.2);
        view("shaft_close", -0.4, 1.0, -1.2, 0.5, 0.5, -0.1);
        view("shaft_bare_flange", 3.4, 1.2, 0.5, 2.0, 0.5, 0.5);
        view("shaft_compare", 2.5, 2.0, -4.5, 2.5, 0.5, -1.0);
        then(1, () -> hideHud(false));
    }

    // ------------------------------------------------------------------ part tub (point 11)

    /** The transport tub with a cow: the dry icon next to the water tub in the inventory, the cow let out onto the ground and into water. */
    private void tub() {
        then(1, () -> server(p -> {
            ServerLevel level = p.level();
            base = new BlockPos(220, p.blockPosition().getY(), 40);
            clear(level, base.offset(-6, -1, -6), base.offset(10, 6, 10), base.getY());
            for (BlockPos q : BlockPos.betweenClosed(base.offset(-6, -1, -6), base.offset(10, -1, 10))) level.setBlock(q, Blocks.GRASS_BLOCK.defaultBlockState(), 2);
            for (BlockPos q : BlockPos.betweenClosed(base.offset(4, -2, 0), base.offset(7, -1, 3))) level.setBlock(q, Blocks.WATER.defaultBlockState(), 2);
            var cow = net.minecraft.world.entity.EntityTypes.COW.create(level, net.minecraft.world.entity.EntitySpawnReason.COMMAND);
            var dolphin = net.minecraft.world.entity.EntityTypes.DOLPHIN.create(level, net.minecraft.world.entity.EntitySpawnReason.COMMAND);
            p.getInventory().clearContent();
            p.getInventory().setItem(0, org.overengineer.bettacraft.big.TransportTubItem.fillWith(cow));
            p.getInventory().setItem(1, org.overengineer.bettacraft.big.TransportTubItem.fillWith(dolphin));
            p.getInventory().setItem(2, new ItemStack(ModItems.TRANSPORT_TUB.get()));
            p.getInventory().setItem(3, org.overengineer.bettacraft.big.TransportTubItem.fillWith(cow));
            p.getInventory().setSelectedSlot(0);
            if (!org.overengineer.bettacraft.big.TransportTubItem.holdsLand(p.getInventory().getItem(0))) problem("the cow's tub is no land tub");
            p.teleportTo(level, base.getX() + 0.5, base.getY(), base.getZ() - 3.5, java.util.Set.of(), 0F, 35F, false);
        }));
        then(30, () -> {
            mc.gui.setScreen(new net.minecraft.client.gui.screens.inventory.InventoryScreen(mc.player));
        });
        then(20, () -> shot("tub_inventory"));
        then(1, () -> mc.gui.setScreen(null));
        then(10, () -> shot("tub_hotbar"));
        // the cow onto the ground (two blocks in front), then the second cow into the pool
        then(1, () -> server(p -> {
            p.getInventory().setSelectedSlot(0);
            p.lookAt(net.minecraft.commands.arguments.EntityAnchorArgument.Anchor.EYES, Vec3.atCenterOf(base.above(0)).add(0, -0.45, 0));
            org.overengineer.bettacraft.containers.ContainerRules.confirm(p, net.minecraft.world.InteractionHand.MAIN_HAND);
        }));
        then(20, () -> server(p -> {
            var cows = p.level().getEntitiesOfClass(net.minecraft.world.entity.LivingEntity.class, new net.minecraft.world.phys.AABB(base).inflate(3), e -> e.getType() == net.minecraft.world.entity.EntityTypes.COW);
            LOGGER.info("[smoketest] M84.1 tub: cows on the land {}", cows.size());
            if (cows.isEmpty()) problem("the cow was not let out onto the ground");
            if (org.overengineer.bettacraft.big.TransportTubItem.isFilled(p.getInventory().getItem(0))) problem("the tub is still full after letting the cow out");
        }));
        then(10, () -> shot("tub_cow_land"));
        then(1, () -> server(p -> {
            p.getInventory().setSelectedSlot(3);
            p.teleportTo(p.level(), base.getX() + 5.5, base.getY(), base.getZ() - 2.5, java.util.Set.of(), 0F, 45F, false);
            p.lookAt(net.minecraft.commands.arguments.EntityAnchorArgument.Anchor.EYES, Vec3.atCenterOf(base.offset(5, -1, 1)).add(0, 0.45, 0));
            org.overengineer.bettacraft.containers.ContainerRules.confirm(p, net.minecraft.world.InteractionHand.MAIN_HAND);
        }));
        then(20, () -> server(p -> {
            var cows = p.level().getEntitiesOfClass(net.minecraft.world.entity.LivingEntity.class, new net.minecraft.world.phys.AABB(Vec3.atLowerCornerOf(base.offset(4, -2, 0)), Vec3.atLowerCornerOf(base.offset(8, 2, 4))), e -> e.getType() == net.minecraft.world.entity.EntityTypes.COW);
            LOGGER.info("[smoketest] M84.1 tub: cows in the water {}", cows.size());
            if (cows.isEmpty()) problem("the cow was not let out into the water");
        }));
        then(10, () -> shot("tub_cow_water"));
        // the dolphin does not go onto the ground
        then(1, () -> server(p -> {
            p.getInventory().setSelectedSlot(1);
            p.teleportTo(p.level(), base.getX() + 0.5, base.getY(), base.getZ() - 3.5, java.util.Set.of(), 0F, 35F, false);
            p.lookAt(net.minecraft.commands.arguments.EntityAnchorArgument.Anchor.EYES, Vec3.atCenterOf(base).add(0, -0.45, 0));
            org.overengineer.bettacraft.containers.ContainerRules.confirm(p, net.minecraft.world.InteractionHand.MAIN_HAND);
        }));
        then(10, () -> server(p -> {
            if (!org.overengineer.bettacraft.big.TransportTubItem.isFilled(p.getInventory().getItem(1))) problem("the dolphin went onto the ground");
            p.getInventory().clearContent();
        }));
    }

    // ------------------------------------------------------------------ the queue

    int problems() {
        return problems;
    }

    private void problem(String what) {
        problems++;
        LOGGER.error("[smoketest] M84.1 FAIL: {}", what);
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
        if (steps.isEmpty()) LOGGER.info("[smoketest] M84.1 done ({}), {} problems", tag, problems);
        return steps.isEmpty();
    }

    private void server(Consumer<ServerPlayer> action) {
        var server = mc.getSingleplayerServer();
        server.execute(() -> action.accept(server.getPlayerList().getPlayers().getFirst()));
    }

    /** Ports (26.2+): the HUD is hidden through the gui's hud. */
    private void hideHud(boolean hide) {
        if (mc.gui.hud.isHidden() != hide) mc.gui.hud.toggle();
    }

    private void shot(String name) {
        Screenshot.grab(mc.gameDirectory, "bettacraft_m841_" + tag + "_" + name + ".png", mc.gameRenderer.mainRenderTarget(), 1, c -> {});
    }
}
