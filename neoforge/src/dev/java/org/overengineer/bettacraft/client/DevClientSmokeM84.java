package org.overengineer.bettacraft.client;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.function.Consumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.components.AbstractButton;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import org.overengineer.bettacraft.command.DevOverlayScene;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * M84 client smoke ({@code -Psmoketestm84 [-Pm84parts=menus,...] [-Pm84tag=before|after|dark]}, NeoForge and Fabric, background
 * window). Parts:
 * <ul>
 * <li>{@code menus}: the overlay scene ({@link DevOverlayScene}: every block of ours, tanks, ponds, an aquarist); every block is
 * clicked with an empty hand, every window that opens is photographed (the tank's window once per tab), then the aquarist's
 * windows. The server's ticks are frozen first, so the numbers stay the same from run to run: {@code tools/assetgen/compare_menus.py}
 * compares the runs (before / after M84 without Dark Mode Everywhere: the same pixels; with it: dark).</li>
 * </ul>
 * Screenshots {@code run/screenshots/bettacraft_m84_<tag>_*.png}.
 */
final class DevClientSmokeM84 {
    private static final Logger LOGGER = LoggerFactory.getLogger("bettacraft/smoketest");

    private record Step(int delay, Runnable action) {}

    private final Minecraft mc = Minecraft.getInstance();
    private final Deque<Step> steps = new ArrayDeque<>();
    private final Set<String> parts;
    private final String tag = System.getProperty("bettacraft.smoketest.m84tag", "after");
    private int wait;
    private int problems;
    private volatile List<DevOverlayScene.Target> targets;
    private volatile BlockPos sceneAt;
    private volatile java.util.UUID tankId;
    private final List<String> opened = new ArrayList<>();

    DevClientSmokeM84() {
        parts = new LinkedHashSet<>(List.of(System.getProperty("bettacraft.smoketest.m84parts", "menus").split(",")));
        then(1, () -> {
            mc.getTutorial().setStep(net.minecraft.client.tutorial.TutorialSteps.NONE);
            mc.options.guiScale().set(2);
            mc.resizeGui();
            server(p -> org.overengineer.bettacraft.gametest.framework.DevTime.set(p.level(), 6000));
            darkMode();
        });
        if (parts.contains("menus")) menus();
        if (parts.contains("foodmaker")) foodMaker();
        if (parts.contains("larva")) larvaTub();
        if (parts.contains("workspace")) workspace();
        if (parts.contains("handbook")) handbook();
    }

    // ------------------------------------------------------------------ part menus

    private void menus() {
        then(1, () -> server(p -> {
            // a fixed place (not the spawn, which differs from world to world), so the views of two runs are the same
            sceneAt = new BlockPos(4, p.blockPosition().getY() + 2, 12);
            p.teleportTo(p.level(), 0.5, p.getY(), 0.5, java.util.Set.of(), 0F, 0F, false);
            targets = DevOverlayScene.build(p.level(), sceneAt);
        }));
        then(120, () -> {
            if (targets == null) {
                problem("the scene was not built");
                return;
            }
            server(p -> p.level().getServer().tickRateManager().setFrozen(true));
            List<BlockPos> seen = new ArrayList<>();
            for (DevOverlayScene.Target t : targets) {
                if (t.entity != null || seen.contains(t.pos)) continue;
                // the tank window: three tanks (named with cabinets, unnamed with animals, the paludarium with its climate tab)
                if (t.id.startsWith("tank_") || t.id.startsWith("nopower_tank")) {
                    if (!List.of("tank_named_front_low", "tank_unnamed", "tank_paludarium").contains(t.id)) continue;
                }
                seen.add(t.pos);
                menuAt(t);
            }
            aquarist();
            clientWindows();
            then(1, () -> server(p -> p.level().getServer().tickRateManager().setFrozen(false)));
            then(1, () -> {
                if (opened.size() < 15) problem("only " + opened.size() + " windows opened: " + opened);
            });
        });
    }

    /** Clicks the block of {@code t} with an empty hand from in front of it; photographs the window that opens (if any). */
    private void menuAt(DevOverlayScene.Target t) {
        Direction from = t.from == null ? Direction.NORTH : t.from;
        then(1, () -> {
            mc.gui.setScreen(null);
            server(p -> {
                Vec3 eye = Vec3.atCenterOf(t.pos).relative(from, 2.2);
                p.teleportTo(p.level(), eye.x, eye.y - p.getEyeHeight(), eye.z, java.util.Set.of(), p.getYRot(), p.getXRot(), false);
                p.lookAt(net.minecraft.commands.arguments.EntityAnchorArgument.Anchor.EYES, Vec3.atCenterOf(t.pos));
                p.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
                p.setShiftKeyDown(false);
                Vec3 hit = Vec3.atCenterOf(t.pos).relative(from, 0.5);
                p.gameMode.useItemOn(p, p.level(), ItemStack.EMPTY, InteractionHand.MAIN_HAND, new BlockHitResult(hit, from, t.pos, false));
            });
        });
        then(12, () -> {
            Screen s = mc.gui.screen();
            if (s == null || s instanceof net.minecraft.client.gui.screens.PauseScreen) return;
            String name = t.id + "_" + s.getClass().getSimpleName();
            if (opened.stream().anyMatch(o -> o.endsWith("_" + s.getClass().getSimpleName())) && !s.getClass().getSimpleName().equals("TankScreen")) {
                // one picture per kind of window (the second tank window is the same kind, kept: the tanks differ)
                return;
            }
            opened.add(name);
            mouseAway();
            if (s instanceof org.overengineer.bettacraft.client.screen.TankScreen) tankTabs(t.id);
            shotNext("menu_" + name);
        });
        then(1, () -> {
            if (mc.player != null) mc.player.closeContainer();
            mc.gui.setScreen(null);
        });
    }

    /** Presses each tab of the open tank window and photographs it. */
    private void tankTabs(String id) {
        if (!(mc.gui.screen() instanceof org.overengineer.bettacraft.client.screen.TankScreen ts)) return;
        List<AbstractButton> tabs = new ArrayList<>();
        for (var c : ts.children()) if (c instanceof org.overengineer.bettacraft.client.screen.TankScreen.TabButton b) tabs.add(b);
        for (int i = 1; i < tabs.size(); i++) {
            int k = i;
            stepsFront(List.of(new Step(1, () -> {
                if (mc.gui.screen() == ts) tabs.get(k).onPress(new net.minecraft.client.input.MouseButtonInfo(0, 0));
            }), new Step(6, () -> {
                mouseAway();
                shot("menu_" + id + "_TankScreen_tab" + k);
            })));
        }
    }

    /** The aquarist of the scene: hired by the player, his window and the window of one species. */
    private void aquarist() {
        then(1, () -> {
            mc.gui.setScreen(null);
            server(p -> {
                Entity aq = null;
                for (DevOverlayScene.Target t : targets) if (t.id.equals("aquarist") && t.entity != null) aq = p.level().getEntity(t.entity);
                if (!(aq instanceof org.overengineer.bettacraft.aquarist.AquaristEntity a)) {
                    problem("no aquarist in the scene");
                    return;
                }
                p.teleportTo(p.level(), a.getX(), a.getY(), a.getZ() - 2.0, java.util.Set.of(), 0F, 10F, false);
                var tc = org.overengineer.bettacraft.tank.TankMultiblock.getController(p.level(), pos("tank_unnamed"));
                if (tc != null) tankId = tc.getTank().id();
                p.interactOn(a, InteractionHand.MAIN_HAND, Vec3.ZERO);
            });
        });
        then(15, () -> {
            if (mc.gui.screen() == null) {
                problem("the aquarist's window did not open");
                return;
            }
            opened.add("aquarist_" + mc.gui.screen().getClass().getSimpleName());
            mouseAway();
            shot("menu_aquarist_" + mc.gui.screen().getClass().getSimpleName());
        });
        then(1, () -> {
            if (mc.gui.screen() instanceof org.overengineer.bettacraft.client.screen.AquaristScreen as && tankId != null)
                mc.gui.setScreen(new org.overengineer.bettacraft.client.screen.AquaristSpeciesScreen(as, tankId));
            else problem("no aquarist species window (tank " + tankId + ")");
        });
        then(8, () -> photograph("aquarist_species"));
        then(1, () -> {
            if (mc.player != null) mc.player.closeContainer();
            mc.gui.setScreen(null);
        });
    }

    /** The windows that open on the client alone (their blocks open them by a packet) and the sump's window. */
    private void clientWindows() {
        clientWindow("regulator", () -> new org.overengineer.bettacraft.client.screen.RegulatorScreen(pos("external_filter")));
        clientWindow("water_changer", () -> new org.overengineer.bettacraft.client.screen.WaterChangerScreen(pos("water_change_controller")));
        clientWindow("multiblock_filter", () -> new org.overengineer.bettacraft.client.screen.MultiblockFilterScreen(pos("filter_pump_head")));
        clientWindow("monitor_editor", () -> new org.overengineer.bettacraft.client.screen.MonitorEditorScreen(pos("device_monitor")));
        clientWindow("filter_link", () -> new org.overengineer.bettacraft.client.screen.FilterLinkScreen(new org.overengineer.bettacraft.network.FilterLinkPayload(
                pos("external_filter"), List.of(new org.overengineer.bettacraft.network.FilterLinkPayload.Option(pos("external_filter").east(), pos("tank_unnamed"),
                        "Aquarium", 0, 3, 2, 2)), 0)));
        then(1, () -> {
            mc.gui.setScreen(null);
            org.overengineer.bettacraft.client.screen.ConfirmEmptyScreen.open(InteractionHand.MAIN_HAND, new ItemStack(net.minecraft.world.item.Items.WATER_BUCKET));
        });
        then(8, () -> photograph("confirm_empty"));
        // the sump's chambers (a cabinet's window opens it by a button; here directly)
        then(1, () -> nearTo(pos("cabinet_front_0")));
        then(6, () -> {
            mc.gui.setScreen(null);
            server(p -> {
                BlockPos c = pos("cabinet_front_0");
                if (p.level().getBlockEntity(c) instanceof org.overengineer.bettacraft.equipment.CabinetBlockEntity cab) {
                    if (!cab.hasSump()) cab.setSumpItem(new ItemStack(org.overengineer.bettacraft.registry.ModItems.SUMP.get()));
                    org.overengineer.bettacraft.platform.Platform.get().openMenu(p, new net.minecraft.world.SimpleMenuProvider(
                            (cid, inv, pl) -> new org.overengineer.bettacraft.equipment.SumpMenu(cid, inv, cab),
                            net.minecraft.network.chat.Component.translatable("gui.bettacraft.sump.title")), b -> b.writeBlockPos(c));
                } else problem("no cabinet for the sump window");
            });
        });
        then(12, () -> photograph("sump"));
        then(1, () -> {
            if (mc.player != null) mc.player.closeContainer();
            mc.gui.setScreen(null);
        });
    }

    private void clientWindow(String name, java.util.function.Supplier<Screen> make) {
        then(1, () -> nearTo(pos(name.equals("regulator") || name.equals("filter_link") ? "external_filter" : name.equals("water_changer") ? "water_change_controller"
                : name.equals("multiblock_filter") ? "filter_chamber_low" : "device_monitor")));
        then(6, () -> {
            mc.gui.setScreen(null);
            try {
                mc.gui.setScreen(make.get());
            } catch (RuntimeException e) {
                problem("the window " + name + " did not open: " + e);
            }
        });
        then(8, () -> photograph(name));
        then(1, () -> mc.gui.setScreen(null));
    }

    /** The player two blocks north of {@code at}, looking at it (the windows close beyond eight blocks). */
    private void nearTo(BlockPos at) {
        server(p -> {
            p.teleportTo(p.level(), at.getX() + 0.5, at.getY(), at.getZ() - 1.5, java.util.Set.of(), 0F, 20F, false);
        });
    }

    private void photograph(String name) {
        if (mc.gui.screen() == null) {
            problem("no window for " + name);
            return;
        }
        opened.add(name + "_" + mc.gui.screen().getClass().getSimpleName());
        mouseAway();
        shot("menu_" + name + "_" + mc.gui.screen().getClass().getSimpleName());
    }

    private BlockPos pos(String id) {
        for (DevOverlayScene.Target t : targets) if (t.id.equals(id)) return t.pos;
        problem("no target " + id);
        return sceneAt;
    }

    /**
     * With {@code -Pdarkmode} in the run: switches Dark Mode Everywhere to its first dark shader ("Perfect Dark"), as its inventory
     * button would (dev code only, by reflection; the mod itself never looks for it).
     */
    private void darkMode() {
        try {
            Class<?> c = Class.forName("com.buuz135.darkmodeeverywhere.ClientProxy");
            List<?> values = (List<?>) c.getField("SHADER_VALUES").get(null);
            Object dark = values.stream().filter(java.util.Objects::nonNull).findFirst().orElse(null);
            c.getField("SELECTED_SHADER_VALUE").set(null, dark);
            LOGGER.info("[smoketest] M84 Dark Mode Everywhere: shader {} of {}", values.indexOf(dark), values.size());
        } catch (ReflectiveOperationException | RuntimeException e) {
            if (tag.contains("dark")) problem("Dark Mode Everywhere could not be switched on: " + e);
        }
    }


    // ------------------------------------------------------------------ part foodmaker (F1)

    private volatile BlockPos makerAt;

    /** The food maker's window with ingredients, without power (the spring) and with power (FE bar and spring gauge), en and de. */
    private void foodMaker() {
        then(1, () -> server(p -> {
            ServerLevel level = p.level();
            BlockPos at = new BlockPos(40, p.blockPosition().getY(), 40);
            for (BlockPos q : BlockPos.betweenClosed(at.offset(-3, -1, -3), at.offset(3, 3, 3)))
                level.setBlock(q, q.getY() < at.getY() ? net.minecraft.world.level.block.Blocks.STONE.defaultBlockState() : net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), 2);
            level.setBlockAndUpdate(at, org.overengineer.bettacraft.registry.ModBlocks.FOOD_MAKER.get().defaultBlockState());
            if (level.getBlockEntity(at) instanceof org.overengineer.bettacraft.food.FoodMakerBlockEntity m) {
                m.items().setStackInSlot(0, new ItemStack(net.minecraft.world.item.Items.COD, 4));
                m.items().setStackInSlot(1, new ItemStack(net.minecraft.world.item.Items.WHEAT, 4));
                m.items().setStackInSlot(2, new ItemStack(net.minecraft.world.item.Items.KELP, 4));
                m.items().setStackInSlot(3, new ItemStack(net.minecraft.world.item.Items.SUGAR, 4));
                m.setSpring(org.overengineer.bettacraft.food.FoodMakerBlockEntity.springMax() / 2);
            }
            makerAt = at;
        }));
        for (String mode : new String[]{"spring", "power"}) {
            then(5, () -> server(p -> {
                org.overengineer.bettacraft.config.ServerConfig.POWER_COSTS.set(mode.equals("power")
                        ? org.overengineer.bettacraft.config.ServerConfig.PowerCosts.EASY : org.overengineer.bettacraft.config.ServerConfig.PowerCosts.OFF);
                openAt(p, makerAt);
            }));
            then(15, () -> photograph("foodmaker_" + mode));
            then(1, () -> {
                if (mode.equals("power")) checkMakerGap();
                quickLanguage("de_de");
            });
            then(15, () -> photograph("foodmaker_" + mode + "_de"));
            then(1, () -> {
                quickLanguage("en_us");
                if (mc.player != null) mc.player.closeContainer();
                mc.gui.setScreen(null);
            });
        }
        then(1, () -> server(p -> org.overengineer.bettacraft.config.ServerConfig.POWER_COSTS.set(org.overengineer.bettacraft.config.ServerConfig.PowerCosts.OFF)));
    }

    /** F1: with power the spring gauge ends at x 25 of the window; the first input field (its frame at slot x - 1) must start right of it. */
    private void checkMakerGap() {
        if (!(mc.gui.screen() instanceof net.minecraft.client.gui.screens.inventory.AbstractContainerScreen<?> s)) {
            problem("no food maker window");
            return;
        }
        int firstInput = s.getMenu().slots.get(0).x - 1;
        if (firstInput - 25 < 4) problem("the food maker's inputs touch the gauges: frame at x " + firstInput);
        else LOGGER.info("[smoketest] M84 food maker: the inputs start at x {} ({} px right of the spring gauge)", firstInput, firstInput - 25);
    }

    private static void openAt(ServerPlayer p, BlockPos at) {
        p.teleportTo(p.level(), at.getX() + 0.5, at.getY(), at.getZ() - 1.6, java.util.Set.of(), 0F, 20F, false);
        p.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        p.gameMode.useItemOn(p, p.level(), ItemStack.EMPTY, InteractionHand.MAIN_HAND,
                new BlockHitResult(Vec3.atCenterOf(at).relative(Direction.NORTH, 0.5), Direction.NORTH, at, false));
    }

    // ------------------------------------------------------------------ part larva (F7)

    /** The larva tub without bottles: larvae counted, one bottle in hand takes one, the slot's bottles are filled. */
    private void larvaTub() {
        then(1, () -> server(p -> {
            ServerLevel level = p.level();
            BlockPos at = new BlockPos(52, p.blockPosition().getY(), 40);
            for (BlockPos q : BlockPos.betweenClosed(at.offset(-3, -1, -3), at.offset(3, 6, 3)))
                level.setBlock(q, q.getY() < at.getY() ? net.minecraft.world.level.block.Blocks.GRASS_BLOCK.defaultBlockState() : net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), 2);
            level.setBlockAndUpdate(at, org.overengineer.bettacraft.registry.ModBlocks.LARVA_TUB.get().defaultBlockState());
            if (!(level.getBlockEntity(at) instanceof org.overengineer.bettacraft.food.CultureTubBlockEntity tub)) {
                problem("no larva tub");
                return;
            }
            tub.setWater(1000);
            tub.items().insertItem(org.overengineer.bettacraft.food.CultureTubBlockEntity.INPUT, new ItemStack(net.minecraft.world.item.Items.WHEAT, 4), false);
            int n = tub.advance(level, tub.batchDays() * 2.05);
            if (n < 1 && !"sky".equals(tub.blocker(level))) problem("the larva tub made no batch without bottles: " + tub.blocker(level));
            if (tub.larvae() <= 0 && n > 0) problem("no larvae counted");
            int before = tub.larvae();
            p.getInventory().clearContent();
            p.setGameMode(net.minecraft.world.level.GameType.SURVIVAL);
            p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(net.minecraft.world.item.Items.GLASS_BOTTLE, 2));
            tub.use(level, p, InteractionHand.MAIN_HAND, p.getMainHandItem());
            if (before > 0 && tub.larvae() != before - 1) problem("a bottle in hand did not take one bottle of larvae");
            p.setGameMode(net.minecraft.world.level.GameType.CREATIVE);
            LOGGER.info("[smoketest] M84 larva tub: {} batches, {} larvae left, hand {}", n, tub.larvae(), p.getMainHandItem());
            p.teleportTo(level, at.getX() + 0.5, at.getY() + 0.4, at.getZ() - 2.2, java.util.Set.of(), 0F, 30F, false);
        }));
        then(30, () -> {
            org.overengineer.bettacraft.client.DevHud.setHidden(mc, true);
            shot("larva_tub");
            org.overengineer.bettacraft.client.DevHud.setHidden(mc, false);
        });
    }

    // ------------------------------------------------------------------ part workspace (F2)

    private volatile BlockPos benchAt;
    private volatile java.util.UUID aquaristId;
    private int frames;

    /**
     * The food bench: three benches as one table with a ripe infusoria jar, a larva tub with larvae, a free place, a food maker beside
     * it, the aquarist's home with supplies in the chest; the aquarist (level 3) walks there and works it. Frames every two
     * seconds; afterwards the jar is harvested, the larvae bottled and a new jar stands on the free place.
     */
    private void workspace() {
        then(1, () -> server(p -> {
            ServerLevel level = p.level();
            org.overengineer.bettacraft.gametest.framework.DevTime.set(level, 3000);
            BlockPos base = new BlockPos(70, p.blockPosition().getY(), 40);
            for (BlockPos q : BlockPos.betweenClosed(base.offset(-8, -1, -8), base.offset(10, 5, 10)))
                level.setBlock(q, q.getY() < base.getY() ? net.minecraft.world.level.block.Blocks.GRASS_BLOCK.defaultBlockState() : net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), 2);
            for (int i = 0; i < 3; i++) level.setBlockAndUpdate(base.east(i), org.overengineer.bettacraft.registry.ModBlocks.FOOD_BENCH.get().defaultBlockState());
            for (int i = 0; i < 3; i++) level.setBlockAndUpdate(base.east(i), level.getBlockState(base.east(i)).getBlock().defaultBlockState()
                    .setValue(org.overengineer.bettacraft.food.FoodBenchBlock.WEST, i > 0).setValue(org.overengineer.bettacraft.food.FoodBenchBlock.EAST, i < 2));
            level.setBlockAndUpdate(base.above(), org.overengineer.bettacraft.registry.ModBlocks.CULTURE_JARS.get().defaultBlockState());
            if (level.getBlockEntity(base.above()) instanceof org.overengineer.bettacraft.food.CultureJarsBlockEntity jars) {
                ItemStack ripe = new ItemStack(org.overengineer.bettacraft.registry.ModItems.INFUSORIA_CULTURE.get());
                ripe.set(org.overengineer.bettacraft.registry.ModDataComponents.CULTURE_START.get(), level.getGameTime() - 10_000_000L);
                jars.add(ripe, level.getGameTime());
                jars.add(new ItemStack(org.overengineer.bettacraft.registry.ModItems.ROTIFER_CULTURE.get()), level.getGameTime());
                jars.ripen(level);
            }
            level.setBlockAndUpdate(base.east().above(), org.overengineer.bettacraft.registry.ModBlocks.LARVA_TUB.get().defaultBlockState());
            if (level.getBlockEntity(base.east().above()) instanceof org.overengineer.bettacraft.food.CultureTubBlockEntity tub) {
                tub.setWater(1000);
                tub.setLarvae(3);
            }
            level.setBlockAndUpdate(base.south(), org.overengineer.bettacraft.registry.ModBlocks.FOOD_MAKER.get().defaultBlockState());
            // the home: a breeding basin with a chest, a bed
            BlockPos basin = base.offset(-4, 0, 2);
            level.setBlockAndUpdate(basin, org.overengineer.bettacraft.registry.ModBlocks.BREEDING_BASIN.get().defaultBlockState());
            level.setBlockAndUpdate(basin.east(), net.minecraft.world.level.block.Blocks.CHEST.defaultBlockState());
            var foot = net.minecraft.world.level.block.Blocks.BED.pick(net.minecraft.world.item.DyeColor.RED).defaultBlockState().setValue(net.minecraft.world.level.block.BedBlock.FACING, Direction.SOUTH)
                    .setValue(net.minecraft.world.level.block.BedBlock.PART, net.minecraft.world.level.block.state.properties.BedPart.FOOT);
            level.setBlockAndUpdate(basin.offset(0, 0, 4), foot);
            level.setBlockAndUpdate(basin.offset(0, 0, 5), foot.setValue(net.minecraft.world.level.block.BedBlock.PART, net.minecraft.world.level.block.state.properties.BedPart.HEAD));
            var chest = org.overengineer.bettacraft.platform.Platform.get().itemHandler(level, basin.east(), null);
            if (chest != null) {
                put(chest, new ItemStack(net.minecraft.world.item.Items.GLASS_BOTTLE, 16));
                put(chest, new ItemStack(net.minecraft.world.item.Items.WHEAT, 16));
                put(chest, new ItemStack(org.overengineer.bettacraft.registry.ModItems.ARTEMIA_CULTURE.get(), 4));
                put(chest, new ItemStack(net.minecraft.world.item.Items.EMERALD, 8));
            }
            var npc = org.overengineer.bettacraft.aquarist.AquaristArrival.spawnHiredHomeless(level, p.getUUID(), p.getGameProfile().name(),
                    Vec3.atBottomCenterOf(basin.offset(1, 0, 2)));
            if (!npc.setHome(level, basin, basin.offset(0, 0, 5))) LOGGER.info("[smoketest] M84 workspace: the home is taken by his own search ({})", npc.workplace()); // he finds it himself a tick later
            npc.alwaysDay = true;
            npc.setTaskLevel(org.overengineer.bettacraft.aquarist.AquaristTask.FOOD, 3);
            aquaristId = npc.getUUID();
            benchAt = base;
            p.teleportTo(level, base.getX() + 1.5, base.getY() + 2.6, base.getZ() - 4.5, java.util.Set.of(), 0F, 22F, false);
        }));
        then(40, () -> org.overengineer.bettacraft.client.DevHud.setHidden(mc, true));
        for (int i = 0; i < 12; i++) then(40, () -> shot("workspace_frame" + (frames++)));
        then(1, () -> server(p -> {
            ServerLevel level = p.level();
            boolean harvested = !(level.getBlockEntity(benchAt.above()) instanceof org.overengineer.bettacraft.food.CultureJarsBlockEntity j)
                    || j.jars().stream().noneMatch(org.overengineer.bettacraft.food.CultureJarsBlockEntity.Jar::ripe);
            int larvae = level.getBlockEntity(benchAt.east().above()) instanceof org.overengineer.bettacraft.food.CultureTubBlockEntity t ? t.larvae() : -1;
            boolean placed = level.getBlockEntity(benchAt.east(2).above()) instanceof org.overengineer.bettacraft.food.CultureJarsBlockEntity;
            LOGGER.info("[smoketest] M84 workspace: jar harvested {}, larvae left {}, jars on the free place {}", harvested, larvae, placed);
            if (!harvested || larvae != 0 || !placed) problem("the aquarist did not work the food bench (harvested " + harvested + ", larvae " + larvae + ", placed " + placed + ")");
        }));
        then(5, () -> shot("workspace_done"));
        then(1, () -> org.overengineer.bettacraft.client.DevHud.setHidden(mc, false));
    }

    private static void put(org.overengineer.bettacraft.platform.item.IItemHandler h, ItemStack s) {
        ItemStack rest = s;
        for (int i = 0; i < h.getSlots() && !rest.isEmpty(); i++) rest = h.insertItem(i, rest, false);
    }

    // ------------------------------------------------------------------ part handbook (F6, NeoForge: GuideME)

    /** Handbook pages with options (names, no keys), en and de; the settings table; NeoForge only (GuideME). */
    private void handbook() {
        for (String lang : new String[]{"en_us", "de_de"}) {
            String l = lang.equals("en_us") ? "en" : "de";
            then(1, () -> quickLanguage(lang));
            for (String page : new String[]{"food/larva_tub.md", "food.md", "food/food_bench.md", "settings.md"}) {
                then(10, () -> openGuide(page));
                then(30, () -> {
                    if (mc.gui.screen() == null) {
                        if (System.getProperty("bettacraft.smoketest.fabric") == null) problem("the handbook did not open at " + page);
                        return;
                    }
                    mouseAway();
                    shot("handbook_" + l + "_" + page.replace('/', '_').replace(".md", ""));
                });
                then(1, () -> mc.gui.setScreen(null));
            }
        }
        then(1, () -> quickLanguage("en_us"));
    }

    private void openGuide(String page) {
        try {
            Class<?> c = Class.forName("org.overengineer.bettacraft.compat.guideme.GuideMECompat");
            c.getMethod("open", net.minecraft.world.entity.player.Player.class, net.minecraft.resources.Identifier.class, net.minecraft.resources.Identifier.class)
                    .invoke(null, mc.player, org.overengineer.bettacraft.progression.GuideBook.GUIDE_ID, org.overengineer.bettacraft.BettaCraft.id(page));
        } catch (ReflectiveOperationException | LinkageError e) {
            LOGGER.info("[smoketest] M84 handbook: no GuideME here ({})", e.toString());
        }
    }

    private void quickLanguage(String code) {
        mc.options.languageCode = code;
        mc.getLanguageManager().setSelected(code);
        mc.getLanguageManager().onResourceManagerReload(mc.getResourceManager());
        if (mc.gui.screen() != null) mc.gui.screen().resize(mc.getWindow().getGuiScaledWidth(), mc.getWindow().getGuiScaledHeight());
    }

    // ------------------------------------------------------------------ helpers

    int problems() {
        return problems;
    }

    private void problem(String what) {
        problems++;
        LOGGER.error("[smoketest] M84 FAIL: {}", what);
    }

    private void mouseAway() {
        mc.mouseHandler.onMove(mc.getWindow().handle(), 0, 0, 0, 0); // never the OS cursor (SDL)
        try {
            for (String f : new String[]{"xpos", "ypos"}) {
                java.lang.reflect.Field fld = net.minecraft.client.MouseHandler.class.getDeclaredField(f);
                fld.setAccessible(true);
                fld.setDouble(mc.mouseHandler, 0);
            }
        } catch (ReflectiveOperationException e) {
            // the obfuscated runtime (prod Fabric) has other names: the cursor stays where GLFW put it
        }
    }

    private void then(int delay, Runnable action) {
        steps.add(new Step(delay, action));
    }

    /** Puts steps at the front of the queue (in their order), to run before what is queued already. */
    private void stepsFront(List<Step> list) {
        for (int i = list.size() - 1; i >= 0; i--) steps.addFirst(list.get(i));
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
        if (steps.isEmpty()) LOGGER.info("[smoketest] M84 done ({}), {} windows {}, {} problems", tag, opened.size(), opened, problems);
        return steps.isEmpty();
    }

    private void server(Consumer<ServerPlayer> action) {
        var server = mc.getSingleplayerServer();
        server.execute(() -> action.accept(server.getPlayerList().getPlayers().getFirst()));
    }

    /** A screenshot in the next step (the frame of this tick shows the window). */
    private void shotNext(String name) {
        stepsFront(List.of(new Step(3, () -> shot(name))));
    }

    private void shot(String name) {
        Screenshot.grab(mc.gameDirectory, "bettacraft_m84_" + tag + "_" + name + ".png", mc.gameRenderer.mainRenderTarget(), 1, c -> {});
    }

    @SuppressWarnings("unused")
    private static ServerLevel level(ServerPlayer p) {
        return p.level();
    }
}
