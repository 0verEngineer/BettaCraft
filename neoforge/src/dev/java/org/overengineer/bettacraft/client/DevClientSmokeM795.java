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
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import org.overengineer.bettacraft.client.screen.CabinetScreen;
import org.overengineer.bettacraft.equipment.CabinetBlock;
import org.overengineer.bettacraft.equipment.CabinetBlockEntity;
import org.overengineer.bettacraft.equipment.CabinetMenu;
import org.overengineer.bettacraft.equipment.FilterHeaters;
import org.overengineer.bettacraft.equipment.OutletSide;
import org.overengineer.bettacraft.registry.ModBlocks;
import org.overengineer.bettacraft.registry.ModItems;
import org.overengineer.bettacraft.tank.TankBlockEntity;
import org.overengineer.bettacraft.tank.TankInteractions;
import org.overengineer.bettacraft.tank.TankMultiblock;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * M79.5 client smoke ({@code -Psmoketestm795}, NeoForge and Fabric, background window): a 5 x 2 x 3 tank on an L of six cabinets
 * (four along the front, two down the west side, stone under the rest), two filters with different outlet sides, one with an
 * intake sponge. The group menu opened by a click on a cabinet without a filter: every cabinet in the list, the client's copy of
 * the rows matches the server after scrolling and selecting, the group strip shows the air pumps, sumps and heaters of every
 * cabinet (two pages; heaters also in a cabinet without a filter), the outlet button of a row sets that filter's side only, the German
 * menu, the intake sponge clicked on a cabinet goes on the next filter without opening the menu, a single cabinet's menu.
 * Screenshots {@code run/screenshots/bettacraft_m795_*.png}.
 */
final class DevClientSmokeM795 {
    private static final Logger LOGGER = LoggerFactory.getLogger("bettacraft/smoketest");

    private record Step(int delay, Runnable action) {}

    private final Minecraft mc = Minecraft.getInstance();
    private final Deque<Step> steps = new ArrayDeque<>();
    private int wait;
    private int problems;
    private volatile BlockPos base, single;
    private final List<BlockPos> cabs = new ArrayList<>();
    private String lang;

    DevClientSmokeM795() {
        then(1, () -> {
            mc.getTutorial().setStep(net.minecraft.client.tutorial.TutorialSteps.NONE);
            lang = mc.options.languageCode;
            server(this::build);
        });
        then(80, () -> {
            if (base == null) problem("the scene was not built");
        });
        then(1, () -> look(base.getX() + 2.5, base.getY() + 3.5, base.getZ() - 6, 0F, 25F));
        then(40, () -> {
            org.overengineer.bettacraft.client.DevHud.setHidden(mc, true);
            shot("scene");
        });
        // a click with an empty hand on the second cabinet (no filter): the menu of all six
        then(5, () -> {
            org.overengineer.bettacraft.client.DevHud.setHidden(mc, false);
            server(p -> click(p, cabs.get(1), ItemStack.EMPTY));
        });
        then(30, () -> {
            if (!(mc.gui.screen() instanceof CabinetScreen s)) {
                problem("no cabinet menu: " + mc.gui.screen());
                return;
            }
            CabinetMenu m = s.getMenu();
            if (m.size() != 6 || m.visibleRows() != 3 || m.selected() != 1) problem("the menu: " + m.size() + " cabinets, " + m.visibleRows() + " rows, selected " + m.selected());
            if (m.filters() != 2 || m.sponged() != 1) problem("filters / sponges in the menu: " + m.sponged() + "/" + m.filters());
            if (m.outletSide(0) != OutletSide.BACK || m.outletSide(5) != OutletSide.LEFT) problem("outlet sides: " + m.outletSide(0) + " " + m.outletSide(5));
            mouseTo(-50, -50);
            compareRows("opened");
        });
        then(5, () -> shot("menu"));
        // scrolled to the end: the rows show cabinets 4 to 6 (filled from the client's copy, then from the server)
        then(1, () -> {
            if (mc.gui.screen() instanceof CabinetScreen s) s.scrollForTest(3);
        });
        then(10, () -> compareRows("scrolled"));
        then(1, () -> shot("menu_scrolled"));
        // the group strip, page 1: cabinets 1 to 5 (the heater of cabinet 1's filter, the cooler of cabinet 2 without a filter,
        // the air pump of cabinet 3, the sump of cabinet 4)
        then(1, () -> {
            if (!(mc.gui.screen() instanceof CabinetScreen s)) return;
            CabinetMenu m = s.getMenu();
            if (m.pages() != 2 || m.page() != 0) problem("the strip: " + m.pages() + " pages, page " + m.page());
            if (!m.getSlot(CabinetMenu.HEATER0).getItem().is(ModItems.HEATER_MEDIUM.get())) problem("cabinet 1's heater not in the strip: " + m.getSlot(CabinetMenu.HEATER0).getItem());
            if (!m.getSlot(CabinetMenu.HEATER0 + 2).getItem().is(ModItems.COOLER_SMALL.get())) problem("cabinet 2's cooler not in the strip: " + m.getSlot(CabinetMenu.HEATER0 + 2).getItem());
            if (!m.getSlot(CabinetMenu.AIR_PUMP0 + 2).getItem().is(ModItems.AIR_PUMP.get())) problem("cabinet 3's air pump not in the strip");
            compareStrip("page 1");
        });
        // cabinet 6 selected (its filter's power at the top), the strip's page 2: cabinet 6's heater
        then(1, () -> {
            if (mc.gui.screen() instanceof CabinetScreen s) {
                s.selectForTest(5);
                s.pageForTest(1);
            }
        });
        then(10, () -> {
            if (mc.gui.screen() instanceof CabinetScreen s && (!s.getMenu().hasFilter() || !s.getMenu().getSlot(CabinetMenu.HEATER0).getItem().is(ModItems.HEATER_MEDIUM.get())
                    || s.getMenu().getSlot(CabinetMenu.AIR_PUMP0 + 1).isActive())) problem("page 2 of the strip: cabinet 6's heater, no second column");
            compareRows("selected");
            compareStrip("page 2");
        });
        then(1, () -> shot("menu_selected"));
        then(1, () -> {
            if (mc.gui.screen() instanceof CabinetScreen s) mouseTo(s.leftForTest() + CabinetMenu.HEATER_X + 20, s.topForTest() + CabinetMenu.HEATER_Y + 8);
        });
        then(10, () -> shot("menu_strip_tooltip"));
        then(1, () -> {
            mouseTo(-50, -50);
            if (mc.gui.screen() instanceof CabinetScreen s) s.pageForTest(0);
        });
        // the outlet button in the row of cabinet 6 (the last row): its filter only
        then(1, () -> {
            if (mc.gui.screen() instanceof CabinetScreen s) {
                double x = s.leftForTest() + CabinetScreen.OUTLET_X + 10, y = s.topForTest() + CabinetScreen.OUTLET_Y + 2 * CabinetMenu.ROW_H + 5;
                var ev = new net.minecraft.client.input.MouseButtonEvent(x, y, new net.minecraft.client.input.MouseButtonInfo(com.mojang.blaze3d.platform.InputConstants.MOUSE_BUTTON_LEFT, 0));
                s.mouseClicked(ev, false);
                s.mouseReleased(ev);
            }
        });
        then(10, () -> server(p -> {
            ServerLevel level = p.level();
            OutletSide six = ((CabinetBlockEntity) level.getBlockEntity(cabs.get(5))).outletSetting(), one = ((CabinetBlockEntity) level.getBlockEntity(cabs.get(0))).outletSetting();
            if (six != OutletSide.RIGHT || one != OutletSide.BACK) problem("the row's outlet button: cabinet 6 " + six + " (want right), cabinet 1 " + one + " (want back)");
            else LOGGER.info("[smoketest] M79.5 the outlet button of row 6 set its filter to {}", six);
        }));
        then(5, () -> {
            if (mc.gui.screen() instanceof CabinetScreen s) mouseTo(s.leftForTest() + CabinetScreen.OUTLET_X + 20, s.topForTest() + CabinetScreen.OUTLET_Y + 2 * CabinetMenu.ROW_H + 5);
        });
        then(10, () -> shot("menu_outlet_tooltip"));
        then(1, () -> {
            mouseTo(-50, -50);
            quickLanguage("de_de");
        });
        then(20, () -> shot("menu_de"));
        then(1, () -> quickLanguage(lang));
        // M79.6: two filters, four heater places: a fourth heater (cabinet 3) uses the last one, the empty places grey out
        then(1, () -> server(p -> ((CabinetBlockEntity) p.level().getBlockEntity(cabs.get(2))).insertHeater(new ItemStack(ModItems.HEATER_SMALL.get()))));
        then(10, () -> {
            if (!(mc.gui.screen() instanceof CabinetScreen s)) return;
            CabinetMenu m = s.getMenu();
            if (m.heaterPlaces() != 4 || m.heaterCount() != 4) problem("M79.6 heater places in the menu: " + m.heaterCount() + "/" + m.heaterPlaces() + " (want 4/4)");
            if (m.heaterPlaceAllowed(3, 0) || !m.heaterPlaceAllowed(0, 0)) problem("M79.6 the empty heater places are not closed / a used one is closed");
            else LOGGER.info("[smoketest] M79.6 heater places 4/4: the empty ones are closed");
            mouseTo(s.leftForTest() + CabinetMenu.HEATER_X + 6 * 18 + 8, s.topForTest() + CabinetMenu.HEATER_Y + 8); // cabinet 4's first place
        });
        then(10, () -> shot("menu_heaters_full"));
        // cabinet 6's filter taken out: two places for four heaters, two go into the storage of their cabinets
        then(1, () -> server(p -> ((CabinetBlockEntity) p.level().getBlockEntity(cabs.get(5))).items().setStackInSlot(CabinetBlockEntity.FILTER_SLOT, ItemStack.EMPTY)));
        then(10, () -> server(p -> {
            int n = 0, stored = 0;
            for (BlockPos c : cabs) {
                CabinetBlockEntity be = (CabinetBlockEntity) p.level().getBlockEntity(c);
                n += be.ownHeaterCount();
                for (int k = 1; k <= CabinetBlockEntity.STORAGE; k++) if (FilterHeaters.isHeater(be.items().getStackInSlot(k))) stored += be.items().getStackInSlot(k).getCount();
            }
            if (n != 2 || stored != 2) problem("M79.6 after taking a filter out: " + n + " heaters in slots (want 2), " + stored + " in storage (want 2)");
            else LOGGER.info("[smoketest] M79.6 a filter out: the two surplus heaters went into the storage");
        }));
        then(10, () -> {
            if (mc.gui.screen() instanceof CabinetScreen s) mouseTo(s.leftForTest() + CabinetMenu.HEATER_X + 4 * 18 + 8, s.topForTest() + CabinetMenu.HEATER_Y + 8);
        });
        then(10, () -> shot("menu_filter_out"));
        then(1, () -> {
            mouseTo(-50, -50);
            server(p -> ((CabinetBlockEntity) p.level().getBlockEntity(cabs.get(5))).items().setStackInSlot(CabinetBlockEntity.FILTER_SLOT, new ItemStack(ModItems.EXTERNAL_FILTER.get())));
        });
        then(1, () -> {
            if (mc.player != null) mc.player.closeContainer();
        });
        // the intake sponge on a cabinet without a filter: it goes on cabinet 6's filter (2/2), no menu
        then(10, () -> server(p -> click(p, cabs.get(2), new ItemStack(ModItems.INTAKE_SPONGE.get()))));
        then(20, () -> {
            if (mc.gui.screen() != null) problem("the sponge opened a screen: " + mc.gui.screen());
            server(p -> {
                CabinetBlockEntity six = (CabinetBlockEntity) p.level().getBlockEntity(cabs.get(5));
                if (!six.intakeSponge()) problem("the sponge did not go on cabinet 6's filter");
                else LOGGER.info("[smoketest] M79.5 the intake sponge went on cabinet 6's filter");
            });
            shot("sponge_message");
        });
        // a cabinet under no tank: the menu of that one cabinet
        then(1, () -> look(single.getX() + 0.5, single.getY() + 2, single.getZ() - 2, 0F, 40F)); // the menu closes farther than 8 blocks away
        then(10, () -> server(p -> click(p, single, ItemStack.EMPTY)));
        then(30, () -> {
            if (!(mc.gui.screen() instanceof CabinetScreen s) || s.getMenu().size() != 1) problem("a single cabinet's menu: " + mc.gui.screen());
            mouseTo(-50, -50);
        });
        then(5, () -> shot("menu_single"));
        then(1, () -> {
            if (mc.player != null) mc.player.closeContainer();
            LOGGER.info("[smoketest] M79.5 done: {} problem(s)", problems);
        });
    }

    /** The client's group strip shows what the server's cabinets of the page hold (air pump, sump, heaters). */
    private void compareStrip(String when) {
        if (!(mc.gui.screen() instanceof CabinetScreen s)) return;
        CabinetMenu m = s.getMenu();
        List<String> shown = new ArrayList<>();
        List<Integer> which = new ArrayList<>();
        for (int k = 0; k < CabinetMenu.GROUP_PAGE; k++) {
            if (m.pageCabinet(k) < 0) continue;
            which.add(m.pageCabinet(k));
            shown.add(m.getSlot(CabinetMenu.AIR_PUMP0 + k).getItem().getCount() + "," + m.getSlot(CabinetMenu.SUMP0 + k).getItem().getCount() + ","
                    + net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(m.getSlot(CabinetMenu.HEATER0 + 2 * k).getItem().getItem()).getPath() + ","
                    + net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(m.getSlot(CabinetMenu.HEATER0 + 2 * k + 1).getItem().getItem()).getPath());
        }
        server(p -> {
            List<String> real = new ArrayList<>();
            for (int i : which) {
                CabinetBlockEntity c = (CabinetBlockEntity) p.level().getBlockEntity(cabs.get(i));
                real.add(c.items().getStackInSlot(CabinetBlockEntity.AIR_PUMP_SLOT).getCount() + "," + c.items().getStackInSlot(CabinetBlockEntity.SUMP_SLOT).getCount() + ","
                        + net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(c.heater(0).getItem()).getPath() + ","
                        + net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(c.heater(1).getItem()).getPath());
            }
            if (!real.equals(shown)) problem(when + ": the client's strip " + shown + " differs from the cabinets " + real);
            else LOGGER.info("[smoketest] M79.5 {}: the strip matches the cabinets {}", when, real);
        });
    }

    /** The client's rows show what the server's cabinets hold. */
    private void compareRows(String when) {
        if (!(mc.gui.screen() instanceof CabinetScreen s)) {
            problem(when + ": no cabinet menu");
            return;
        }
        CabinetMenu m = s.getMenu();
        List<String> shown = new ArrayList<>();
        for (int r = 0; r < m.visibleRows(); r++) {
            StringBuilder b = new StringBuilder();
            for (int k = 0; k < CabinetMenu.PER_ROW; k++) b.append(m.getSlot(CabinetMenu.ROW0 + r * CabinetMenu.PER_ROW + k).getItem().getCount()).append(',');
            shown.add(b.toString());
        }
        int offset = m.offset();
        server(p -> {
            List<String> real = new ArrayList<>();
            for (int r = 0; r < shown.size(); r++) {
                CabinetBlockEntity c = (CabinetBlockEntity) p.level().getBlockEntity(cabs.get(offset + r));
                StringBuilder b = new StringBuilder();
                for (int k = 0; k < CabinetMenu.PER_ROW; k++) b.append(c.items().getStackInSlot(k).getCount()).append(',');
                real.add(b.toString());
            }
            if (!real.equals(shown)) problem(when + ": the client's rows " + shown + " differ from the cabinets " + real);
            else LOGGER.info("[smoketest] M79.5 {}: the rows match the cabinets {}", when, real);
        });
    }

    // ------------------------------------------------------------------ the scene

    private void build(ServerPlayer p) {
        ServerLevel level = p.level();
        BlockPos b = p.blockPosition().offset(6, 1, 8);
        for (BlockPos q : BlockPos.betweenClosed(b.offset(-3, -1, -8), b.offset(9, 6, 5))) level.setBlock(q, q.getY() < b.getY() ? Blocks.SMOOTH_STONE.defaultBlockState() : Blocks.AIR.defaultBlockState(), 2);
        cabs.clear();
        for (int x = 0; x < 4; x++) cabs.add(b.offset(x, 0, 0));
        cabs.add(b.offset(0, 0, 1));
        cabs.add(b.offset(0, 0, 2));
        for (int x = 0; x < 5; x++)
            for (int z = 0; z < 3; z++) {
                BlockPos q = b.offset(x, 0, z);
                if (cabs.contains(q)) level.setBlock(q, ModBlocks.CABINET.get().defaultBlockState().setValue(CabinetBlock.FACING, z == 0 ? Direction.NORTH : Direction.WEST), 3);
                else level.setBlock(q, Blocks.STONE_BRICKS.defaultBlockState(), 3);
            }
        for (BlockPos q : cabs) level.setBlockAndUpdate(q, Block.updateFromNeighbourShapes(level.getBlockState(q), level, q));
        filter((CabinetBlockEntity) level.getBlockEntity(cabs.get(0)), OutletSide.BACK, true);
        filter((CabinetBlockEntity) level.getBlockEntity(cabs.get(5)), OutletSide.LEFT, false);
        ((CabinetBlockEntity) level.getBlockEntity(cabs.get(1))).storage().insertItem(0, new ItemStack(ModItems.BETTA_PELLETS.get(), 32), false);
        ((CabinetBlockEntity) level.getBlockEntity(cabs.get(3))).storage().insertItem(4, new ItemStack(ModItems.BETTA_PELLETS.get(), 12), false);
        ((CabinetBlockEntity) level.getBlockEntity(cabs.get(4))).storage().insertItem(8, new ItemStack(net.minecraft.world.item.Items.KELP, 9), false);
        // M79.5: the group strip: a cooler in cabinet 2 (no filter; below, once the tank makes the cabinets one group), an air
        // pump in cabinet 3, a sump in cabinet 4
        ((CabinetBlockEntity) level.getBlockEntity(cabs.get(2))).items().setStackInSlot(CabinetBlockEntity.AIR_PUMP_SLOT, new ItemStack(ModItems.AIR_PUMP.get()));
        if (org.overengineer.bettacraft.equipment.Sump.enabled())
            ((CabinetBlockEntity) level.getBlockEntity(cabs.get(3))).items().setStackInSlot(CabinetBlockEntity.SUMP_SLOT, new ItemStack(ModItems.SUMP.get()));
        List<BlockPos> blocks = new ArrayList<>();
        for (int y = 1; y <= 2; y++) for (int z = 0; z < 3; z++) for (int x = 0; x < 5; x++) blocks.add(b.offset(x, y, z));
        for (BlockPos q : blocks) level.setBlock(q, ModBlocks.TANK.get().defaultBlockState(), 3);
        for (BlockPos q : blocks) TankMultiblock.onTankBlockAdded(level, q, null);
        TankBlockEntity c = TankMultiblock.getController(level, b.above());
        if (c == null) {
            problem("the tank did not form");
            return;
        }
        // M79.6: the group's two filters give four heater places; the cooler in cabinet 2 uses one of them
        if (!((CabinetBlockEntity) level.getBlockEntity(cabs.get(1))).insertHeater(new ItemStack(ModItems.COOLER_SMALL.get()))) problem("M79.6 the cooler found no place in cabinet 2");
        TankInteractions.changeWater(level, c, 30_000, 0F);
        c.getTank().setFront(Direction.NORTH);
        // a cabinet alone, under no tank
        single = b.offset(8, 0, 0);
        level.setBlock(single, ModBlocks.CABINET.get().defaultBlockState().setValue(CabinetBlock.FACING, Direction.NORTH), 3);
        base = b;
    }

    private static void filter(CabinetBlockEntity c, OutletSide side, boolean sponge) {
        ItemStack f = new ItemStack(ModItems.EXTERNAL_FILTER.get());
        FilterHeaters.write(f, List.of(new ItemStack(ModItems.HEATER_MEDIUM.get()), ItemStack.EMPTY));
        c.items().setStackInSlot(CabinetBlockEntity.FILTER_SLOT, f);
        c.setOutletSide(side);
        c.setIntakeSponge(sponge);
    }

    /** A right-click on the top of {@code at} with {@code stack} in the main hand, through the game's own path. */
    private static void click(ServerPlayer p, BlockPos at, ItemStack stack) {
        p.setItemInHand(InteractionHand.MAIN_HAND, stack);
        p.gameMode.useItemOn(p, p.level(), p.getMainHandItem(), InteractionHand.MAIN_HAND,
                new BlockHitResult(Vec3.atCenterOf(at).add(0, 0.5, 0), Direction.UP, at, false));
    }

    // ------------------------------------------------------------------ helpers

    int problems() {
        return problems;
    }

    private void problem(String what) {
        problems++;
        LOGGER.error("[smoketest] M79.5 FAIL: {}", what);
    }

    private void look(double x, double eyeY, double z, float yaw, float pitch) {
        server(p -> p.teleportTo(p.level(), x, eyeY - p.getEyeHeight(), z, java.util.Set.of(), yaw, pitch, false));
    }

    private void quickLanguage(String code) {
        mc.options.languageCode = code;
        mc.getLanguageManager().setSelected(code);
        mc.getLanguageManager().onResourceManagerReload(mc.getResourceManager());
        if (mc.gui.screen() != null) mc.gui.screen().resize(mc.getWindow().getGuiScaledWidth(), mc.getWindow().getGuiScaledHeight());
    }

    private void mouseTo(int x, int y) {
        double scale = mc.getWindow().getGuiScale();
        mc.mouseHandler.onMove(mc.getWindow().handle(), x * scale, y * scale, 0, 0); // M52e: never the OS cursor (SDL warps it even without focus)
        try {
            for (String f : new String[]{"xpos", "ypos"}) {
                java.lang.reflect.Field fld = net.minecraft.client.MouseHandler.class.getDeclaredField(f);
                fld.setAccessible(true);
                fld.setDouble(mc.mouseHandler, f.equals("xpos") ? x * scale : y * scale);
            }
        } catch (ReflectiveOperationException e) {
            LOGGER.warn("[smoketest] M79.5 could not move the mouse: {}", e.toString());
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
        st.action().run();
        return steps.isEmpty();
    }

    private void server(Consumer<ServerPlayer> action) {
        var server = mc.getSingleplayerServer();
        server.execute(() -> action.accept(server.getPlayerList().getPlayers().getFirst()));
    }

    private void shot(String name) {
        Screenshot.grab(mc.gameDirectory, "bettacraft_m795_" + name + ".png", mc.gameRenderer.mainRenderTarget(), 1, c -> {});
    }
}
