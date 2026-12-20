package org.overengineer.bettacraft.client;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.function.Consumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import org.overengineer.bettacraft.BettaCraft;
import org.overengineer.bettacraft.compat.RecipeTransfer;
import org.overengineer.bettacraft.crucible.CrucibleBlockEntity;
import org.overengineer.bettacraft.crucible.CrucibleMenu;
import org.overengineer.bettacraft.food.FoodMakerBlockEntity;
import org.overengineer.bettacraft.food.FoodMakerMenu;
import org.overengineer.bettacraft.platform.Platform;
import org.overengineer.bettacraft.platform.crafting.SizedIngredient;
import org.overengineer.bettacraft.registry.ModBlocks;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * M80.5 client smoke ({@code -Psmoketestm805 [-Pm805parts=jei,rei,emi,fcb]}, NeoForge with JEI, Fabric with {@code -Poverlays} (JEI),
 * {@code -Prei}, {@code -Pemi}; Fast Craft Book with {@code -Pfcb}; background window). For every recipe viewer that is loaded: the food
 * maker's window with a different product chosen, the viewer's page of the algae wafers (screenshot: the "+"), the "+" pressed through
 * the viewer's own API (JEI's transfer manager, REI's transfer handlers, EMI's filler; never the mouse); then the inputs hold 2 dried
 * kelp, a vegetable and wheat, the food maker makes the algae wafers; the check with a dried kelp short refuses (JEI: a user-facing
 * error with the missing slot, REI: failed, EMI: cannot craft); the crucible gets 4 iron, a coal and a quartz and keeps its 2 blaze
 * rods of fuel; the fertilizer maker's page. With Fast Craft Book: its book lists the food maker and crucible categories at their
 * windows, and a click on the algae wafers / the stainless steel fills the inputs. Screenshots {@code run/screenshots/bettacraft_m805_*.png}.
 */
final class DevClientSmokeM805 {
    private static final Logger LOGGER = LoggerFactory.getLogger("bettacraft/smoketest");
    private static final Identifier WAFER = BettaCraft.id("food_maker/algae_wafer");
    private static final Identifier PELLETS = BettaCraft.id("food_maker/betta_pellets");
    private static final Identifier STEEL = BettaCraft.id("stainless_steel_ingot_from_crucible");

    private record Step(int delay, Runnable action) {}

    private final Minecraft mc = Minecraft.getInstance();
    private final Deque<Step> steps = new ArrayDeque<>();
    private final String parts = System.getProperty("bettacraft.smoketest.m805parts", "jei,rei,emi,fcb");
    private int wait, problems;
    private volatile BlockPos maker, crucible;
    private AbstractContainerScreen<?> machineScreen;
    private final int[] fcbEntry = {-1};

    DevClientSmokeM805() {
        boolean jei = Platform.get().isModLoaded("jei") && parts.contains("jei");
        boolean rei = Platform.get().isModLoaded("roughlyenoughitems") && parts.contains("rei");
        boolean emi = Platform.get().isModLoaded("emi") && parts.contains("emi");
        boolean fcb = Platform.get().isModLoaded("fastcraftbook") && parts.contains("fcb");
        LOGGER.info("[smoketest] M80.5 scene: jei {}, rei {}, emi {}, fast craft book {}", jei, rei, emi, fcb);
        then(1, () -> {
            mc.getTutorial().setStep(net.minecraft.client.tutorial.TutorialSteps.NONE);
            server(this::build);
        });
        then(jei || rei || emi ? 200 : 40, () -> { // the viewers start a little after the world is joined
            if (maker == null) problem("the scene was not built");
            if (!jei && !rei && !emi) problem("no recipe viewer loaded (NeoForge: JEI; Fabric: -Poverlays, -Prei or -Pemi)");
        });
        for (String viewer : new String[]{"jei", "rei", "emi"}) {
            if (viewer.equals("jei") ? !jei : viewer.equals("rei") ? !rei : !emi) continue;
            viewerPart(viewer);
        }
        if (fcb) fcbPart();
        then(5, () -> LOGGER.info("[smoketest] M80.5 done: {} problem(s)", problems));
    }

    int problems() {
        return problems;
    }

    // ------------------------------------------------------------------ the scene

    private void build(ServerPlayer p) {
        ServerLevel level = p.level();
        level.getGameRules().set(net.minecraft.world.level.gamerules.GameRules.ADVANCE_TIME, false, level.getServer());
        org.overengineer.bettacraft.gametest.framework.DevTime.set(level, 6000);
        BlockPos b = p.blockPosition().offset(0, 0, 3);
        for (BlockPos q : BlockPos.betweenClosed(b.offset(-3, -1, -4), b.offset(4, 3, 3))) {
            level.setBlock(q, q.getY() < b.getY() ? Blocks.SMOOTH_STONE.defaultBlockState() : Blocks.AIR.defaultBlockState(), 2);
        }
        level.setBlock(b, ModBlocks.FOOD_MAKER.get().defaultBlockState(), 3);
        level.setBlock(b.east(2), ModBlocks.CRUCIBLE.get().defaultBlockState(), 3);
        p.getAbilities().mayfly = true;
        p.getAbilities().flying = true;
        p.onUpdateAbilities();
        p.teleportTo(level, b.getX() + 1.5, b.getY(), b.getZ() - 2.5, java.util.Set.of(), 0F, 30F, false);
        maker = b;
        crucible = b.east(2);
        reset(p);
        LOGGER.info("[smoketest] M80.5 scene: food maker at {}, crucible at {}", maker, crucible);
    }

    /** Empty machines, the pellets chosen, 2 blaze rods of fuel, the inventory: 3 batches of algae wafers, one melt of steel. */
    private void reset(ServerPlayer p) {
        ServerLevel level = p.level();
        p.closeContainer();
        p.getInventory().clearContent();
        if (level.getBlockEntity(maker) instanceof FoodMakerBlockEntity m) {
            for (int i = 0; i < FoodMakerBlockEntity.SLOTS; i++) m.items().setStackInSlot(i, ItemStack.EMPTY);
            m.select(PELLETS);
        } else problem("no food maker");
        if (level.getBlockEntity(crucible) instanceof CrucibleBlockEntity c) {
            for (int i = 0; i < CrucibleBlockEntity.SLOTS; i++) c.items().setStackInSlot(i, ItemStack.EMPTY);
            c.items().setStackInSlot(CrucibleBlockEntity.FUEL, new ItemStack(Items.BLAZE_ROD, 2));
        } else problem("no crucible");
        give(p, WAFER, 3);
        give(p, STEEL, 1);
    }

    private void give(ServerPlayer p, Identifier id, int sets) {
        var h = p.level().recipeAccess().byKey(net.minecraft.resources.ResourceKey.create(net.minecraft.core.registries.Registries.RECIPE, id)).orElse(null);
        if (h == null) {
            problem("no recipe " + id);
            return;
        }
        for (SizedIngredient si : RecipeTransfer.ingredients(h.value())) p.getInventory().add(new ItemStack(si.getItems()[0].getItem(), si.count() * sets));
    }

    private void open(BlockPos at) {
        server(p -> {
            if (p.level().getBlockEntity(at) instanceof net.minecraft.world.MenuProvider be) Platform.get().openMenu(p, be, buf -> buf.writeBlockPos(at));
        });
    }

    // ------------------------------------------------------------------ one viewer

    private void viewerPart(String viewer) {
        // the food maker: the algae wafers' page with the "+", then the "+"
        then(1, () -> server(this::reset));
        then(10, () -> open(maker));
        then(25, () -> {
            if (!(mc.gui.screen() instanceof AbstractContainerScreen<?> s) || !(s.getMenu() instanceof FoodMakerMenu)) {
                problem(viewer + ": no food maker window: " + mc.gui.screen());
                return;
            }
            machineScreen = s;
            shot(viewer + "_food_before");
            showPage(viewer, WAFER);
        });
        then(40, () -> shot(viewer + "_food_page"));
        then(1, () -> {
            if (machineScreen != null) mc.gui.setScreen(machineScreen);
        });
        then(5, () -> expect(viewer, "food maker", transfer(viewer, WAFER, true), true));
        then(20, () -> {
            checkInputs(viewer + " food maker", WAFER, 1);
            server(p -> {
                if (p.level().getBlockEntity(maker) instanceof FoodMakerBlockEntity m && !WAFER.equals(m.selected())) {
                    problem(viewer + ": the food maker chose " + m.selected() + ", not the algae wafers");
                }
            });
            shot(viewer + "_food_after");
        });
        // a dried kelp short: the "+" is refused (only checked, nothing sent)
        then(1, () -> server(p -> {
            for (int i = 0; i < p.getInventory().getContainerSize(); i++) { // 26.3: clearOrCountMatchingItems takes other arguments
                if (p.getInventory().getItem(i).is(Items.DRIED_KELP)) p.getInventory().setItem(i, ItemStack.EMPTY);
            }
            if (p.containerMenu instanceof FoodMakerMenu fm) for (int i = 0; i < RecipeTransfer.INPUTS; i++) fm.slots.get(i).set(ItemStack.EMPTY);
            p.getInventory().add(new ItemStack(Items.DRIED_KELP, 1));
            p.containerMenu.broadcastChanges();
        }));
        then(10, () -> expect(viewer, "food maker short", transfer(viewer, WAFER, false), false));
        then(1, () -> showPage(viewer, WAFER));
        then(40, () -> shot(viewer + "_food_missing"));
        // the crucible: inputs filled, the fuel stays
        then(1, () -> server(this::reset));
        then(10, () -> open(crucible));
        then(25, () -> {
            if (!(mc.gui.screen() instanceof AbstractContainerScreen<?> s) || !(s.getMenu() instanceof CrucibleMenu)) {
                problem(viewer + ": no crucible window: " + mc.gui.screen());
                return;
            }
            machineScreen = s;
            showPage(viewer, STEEL);
        });
        then(40, () -> shot(viewer + "_crucible_page"));
        then(1, () -> {
            if (machineScreen != null) mc.gui.setScreen(machineScreen);
        });
        then(5, () -> expect(viewer, "crucible", transfer(viewer, STEEL, true), true));
        then(20, () -> {
            checkInputs(viewer + " crucible", STEEL, 1);
            ItemStack fuel = mc.player.containerMenu.slots.get(CrucibleBlockEntity.FUEL).getItem();
            // the crucible may already burn one rod (it heats as soon as its inputs are full); none may leave the slot
            int rods = mc.player.getInventory().countItem(Items.BLAZE_ROD);
            if (!fuel.is(Items.BLAZE_ROD) || fuel.getCount() < 1 || rods != 0) problem(viewer + ": the crucible's fuel changed: " + fuel + ", " + rods + " in the inventory");
            shot(viewer + "_crucible_after");
        });
        // the fertilizer maker's page (no "+")
        then(1, () -> showPage(viewer, BettaCraft.id("fertilizer_maker")));
        then(40, () -> shot(viewer + "_fertilizer_page"));
        then(1, () -> server(ServerPlayer::closeContainer));
        then(5, () -> mc.gui.setScreen(null));
    }

    private void expect(String viewer, String what, String result, boolean ok) {
        LOGGER.info("[smoketest] M80.5 {} {}: {}", viewer, what, result);
        if (ok != result.startsWith("ok")) problem(viewer + " " + what + ": the transfer said " + result + (ok ? ", want ok" : ", want a refusal"));
        if (!ok && viewer.equals("jei") && !result.startsWith("error:USER_FACING")) problem("jei " + what + ": want a user-facing error (red slot), got " + result);
    }

    /** The open menu's inputs hold the recipe's ingredients in their amounts (as the client sees them). */
    private void checkInputs(String what, Identifier id, int sets) {
        LOGGER.info("[smoketest] M80.5 {}: the server's last transfer {}, last refusal {}", what, RecipeTransfer.lastForTest, RecipeTransfer.lastRefusalForTest);
        Object h = RecipeTransfer.clientRecipe(id); // ports: the client has the recipes of our recipe sync only
        AbstractContainerMenu menu = mc.player.containerMenu;
        if (h == null || !RecipeTransfer.supports(menu)) {
            problem(what + ": no recipe or no machine window");
            return;
        }
        List<SizedIngredient> in = RecipeTransfer.ingredients(h);
        List<String> got = new ArrayList<>();
        for (int i = 0; i < RecipeTransfer.INPUTS; i++) {
            ItemStack s = menu.slots.get(i).getItem();
            got.add(s.getCount() + " " + s.getItem());
            if (i < in.size() ? !in.get(i).test(s) || s.getCount() != in.get(i).count() * sets : !s.isEmpty()) problem(what + ": input " + i + " holds " + s);
        }
        LOGGER.info("[smoketest] M80.5 {}: inputs {}", what, got);
    }

    // ------------------------------------------------------------------ the viewers (JEI here, REI / EMI in the Fabric dev class)

    private void showPage(String viewer, Identifier id) {
        boolean shown = viewer.equals("jei") ? org.overengineer.bettacraft.compat.jei.BettaCraftJeiPlugin.showRecipeForTest(id)
                : "ok".equals(fabric("open", viewer, id, false));
        if (!shown) problem(viewer + ": no page for " + id);
    }

    private String transfer(String viewer, Identifier id, boolean doIt) {
        if (viewer.equals("jei")) return org.overengineer.bettacraft.compat.jei.BettaCraftJeiPlugin.transferForTest(mc.player.containerMenu, mc.player, id, false, doIt);
        return fabric("transfer", viewer, id, doIt);
    }

    /** REI and EMI live in the Fabric dev class {@code RecipeViewerM805Checks} (reflection: only there on Fabric). */
    private String fabric(String what, String viewer, Identifier id, boolean doIt) {
        try {
            Class<?> c = Class.forName("org.overengineer.bettacraft.client.RecipeViewerM805Checks");
            return (String) c.getDeclaredMethod(what, String.class, AbstractContainerScreen.class, Identifier.class, boolean.class)
                    .invoke(null, viewer, machineScreen, id, doIt);
        } catch (ReflectiveOperationException | RuntimeException e) {
            LOGGER.error("[smoketest] M80.5 {} {} threw", viewer, what, e);
            return "threw " + e;
        }
    }

    // ------------------------------------------------------------------ Fast Craft Book (reflection: no compile dependency)

    private void fcbPart() {
        // GUI scale 2: room for the book beside the window (at the window's default scale 4 there is none and the book stays shut)
        int[] old = {0};
        then(1, () -> {
            old[0] = mc.options.guiScale().get();
            mc.options.guiScale().set(2);
            mc.resizeGui();
        });
        fcbMachine("food", true, "algae", net.minecraft.core.registries.BuiltInRegistries.ITEM.getValue(BettaCraft.id("algae_wafer")), "food_maker", WAFER);
        fcbMachine("crucible", false, "stainless", net.minecraft.core.registries.BuiltInRegistries.ITEM.getValue(BettaCraft.id("stainless_steel_ingot")), "crucible", STEEL);
        then(1, () -> {
            mc.options.guiScale().set(old[0]);
            mc.resizeGui();
        });
    }

    private void fcbMachine(String name, boolean food, String search, net.minecraft.world.item.Item result, String category, Identifier id) {
        then(1, () -> server(this::reset));
        then(10, () -> open(food ? maker : crucible));
        then(80, () -> { // the book builds its index while the window opens
            Object panel = fcb("org.overengineer.fastcraftbook.ui.BookController", "panel");
            if (panel == null) {
                problem("fast craft book: no book at the " + name + " window");
                return;
            }
            List<String> cats = fcbCategories(panel);
            LOGGER.info("[smoketest] M80.5 fast craft book at the {}: station categories {}", name, cats);
            if (cats.stream().noneMatch(c -> c.contains(category))) problem("fast craft book: the " + name + " window's book has no " + category + " category: " + cats);
            if (!fcbOpen(panel)) {
                // the book button beside the window, pressed the way the loader's screen events pass it to the book
                int[] t = (int[]) call(panel, "debugToggleCenter", new Class<?>[0]);
                if (t != null) fcbClick(t[0], t[1]);
            }
        });
        then(20, () -> {
            Object panel = fcb("org.overengineer.fastcraftbook.ui.BookController", "panel");
            if (panel != null) call(panel, "debugSearch", new Class<?>[]{String.class}, search);
        });
        then(20, () -> shot("fcb_" + name + "_book"));
        then(30, () -> {
            Object panel = fcb("org.overengineer.fastcraftbook.ui.BookController", "panel");
            int pos = panel == null ? -1 : fcbFind(panel, result);
            fcbEntry[0] = pos;
            if (pos < 0) {
                problem("fast craft book: no " + result + " in the " + name + " book");
                return;
            }
            if (!Boolean.TRUE.equals(call(panel, "debugEntryCraftable", new Class<?>[]{int.class}, pos))) problem("fast craft book: " + result + " not craftable");
            int[] c = (int[]) call(panel, "debugCellCenter", new Class<?>[]{int.class}, pos);
            if (c == null) {
                problem("fast craft book: the " + result + " entry has no cell on screen (book shut?)");
                return;
            }
            fcbClick(c[0], c[1]);
        });
        then(30, () -> {
            checkInputs("fast craft book " + name, id, 1);
            shot("fcb_" + name + "_after");
        });
        then(1, () -> server(ServerPlayer::closeContainer));
        then(5, () -> mc.gui.setScreen(null));
    }

    /** Whether the book is open (its static, package-private isOpen). */
    private boolean fcbOpen(Object panel) {
        try {
            var m = panel.getClass().getDeclaredMethod("isOpen");
            m.setAccessible(true);
            return Boolean.TRUE.equals(m.invoke(null));
        } catch (ReflectiveOperationException | RuntimeException e) {
            return false;
        }
    }

    /** A left click on the book: press and release through Fast Craft Book's screen hooks (what the loader's screen events call). */
    private void fcbClick(int x, int y) {
        Class<?> ctl = cls("org.overengineer.fastcraftbook.ui.BookController");
        try {
            Object used = ctl.getMethod("onMousePressed", net.minecraft.client.gui.screens.Screen.class, double.class, double.class, int.class)
                    .invoke(null, mc.gui.screen(), (double) x, (double) y, com.mojang.blaze3d.platform.InputConstants.MOUSE_BUTTON_LEFT); // 26.3: the left button is 1
            ctl.getMethod("onMouseReleased", net.minecraft.client.gui.screens.Screen.class).invoke(null, mc.gui.screen());
            LOGGER.info("[smoketest] M80.5 fast craft book click at {} {}: {}", x, y, used);
        } catch (ReflectiveOperationException | RuntimeException e) {
            problem("fast craft book: the click threw " + e);
        }
    }

    private List<String> fcbCategories(Object panel) {
        List<String> out = new ArrayList<>();
        Object idx = fcb("org.overengineer.fastcraftbook.BookRuntime", "index");
        int[] cats = (int[]) call(panel, "debugStationCategories", new Class<?>[0]);
        if (idx == null || cats == null) return out;
        try {
            String[] uids = (String[]) idx.getClass().getField("categoryUid").get(idx);
            for (int c : cats) out.add(uids[c]);
        } catch (ReflectiveOperationException e) {
            problem("fast craft book: no category ids " + e);
        }
        return out;
    }

    private int fcbFind(Object panel, net.minecraft.world.item.Item result) {
        Object idx = fcb("org.overengineer.fastcraftbook.BookRuntime", "index");
        try {
            int[] results = (int[]) idx.getClass().getField("recipeResultItem").get(idx);
            int want = net.minecraft.core.registries.BuiltInRegistries.ITEM.getId(result);
            int n = (int) call(panel, "debugListSize", new Class<?>[0]);
            for (int i = 0; i < Math.min(n, 40); i++) {
                int r = (int) call(panel, "debugDisplayedRecipe", new Class<?>[]{int.class}, i);
                if (r >= 0 && results[r] == want) return i;
            }
        } catch (ReflectiveOperationException | RuntimeException e) {
            problem("fast craft book: the list could not be read " + e);
        }
        return -1;
    }

    private Class<?> cls(String name) {
        try {
            return Class.forName(name);
        } catch (ClassNotFoundException e) {
            return null;
        }
    }

    private Object fcb(String cls, String method) {
        try {
            Class<?> c = cls(cls);
            return c == null ? null : c.getMethod(method).invoke(null);
        } catch (ReflectiveOperationException e) {
            problem("fast craft book: " + cls + "." + method + " " + e);
            return null;
        }
    }

    private Object call(Object target, String method, Class<?>[] types, Object... args) {
        try {
            return target.getClass().getMethod(method, types).invoke(target, args);
        } catch (ReflectiveOperationException e) {
            problem("fast craft book: " + method + " " + e);
            return null;
        }
    }

    // ------------------------------------------------------------------ helpers

    private void problem(String what) {
        problems++;
        LOGGER.error("[smoketest] M80.5 FAIL: {}", what);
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
            LOGGER.error("[smoketest] M80.5 step", e);
        }
        return false;
    }

    private void server(Consumer<ServerPlayer> action) {
        var server = mc.getSingleplayerServer();
        server.execute(() -> action.accept(server.getPlayerList().getPlayers().getFirst()));
    }

    private void shot(String name) {
        Screenshot.grab(mc.gameDirectory, "bettacraft_m805_" + name + ".png", mc.gameRenderer.mainRenderTarget(), 1, c -> {});
    }
}
