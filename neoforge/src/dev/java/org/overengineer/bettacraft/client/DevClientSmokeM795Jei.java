package org.overengineer.bettacraft.client;

import java.util.ArrayDeque;
import java.util.Deque;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import org.overengineer.bettacraft.BettaCraft;
import org.overengineer.bettacraft.compat.RecipeViewerSubtypes;
import org.overengineer.bettacraft.equipment.CabinetBlockItem;
import org.overengineer.bettacraft.equipment.TankLightItem;
import org.overengineer.bettacraft.registry.ModItems;
import org.overengineer.bettacraft.tank.TankBlockEntity;
import org.overengineer.bettacraft.tank.TankBlockItem;
import org.overengineer.bettacraft.tank.TankStyle;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * M79.5 part jei ({@code -Psmoketestm795jei}, both loaders; with JEI, on Fabric also {@code -Prei} / {@code -Pemi}): the recipe
 * viewer lists tanks of different glass / style, cabinets of different wood and lights of different colour as separate
 * entries, and "textured to clean" cannot be transferred with only clear tanks in the inventory. JEI is read through its runtime
 * (ingredient manager, recipe transfer manager, a real recipe layout), REI and EMI by the Fabric class
 * {@code RecipeViewerSubtypeChecks} (reflection, it is only there on Fabric). Screenshots {@code bettacraft_m795jei_*}.
 */
final class DevClientSmokeM795Jei {
    private static final Logger LOGGER = LoggerFactory.getLogger("bettacraft/smoketest");
    private static final Identifier TO_CLEAN = BettaCraft.id("tank_textured_to_clean");

    private record Step(int delay, Runnable action) {}

    private final Minecraft mc = Minecraft.getInstance();
    private final Deque<Step> steps = new ArrayDeque<>();
    private int wait, problems;
    private final boolean jei = org.overengineer.bettacraft.platform.Platform.get().isModLoaded("jei");

    DevClientSmokeM795Jei() {
        LOGGER.info("[smoketest] M795 jei scene, jei {}", jei);
        then(1, () -> org.overengineer.bettacraft.client.DevHud.setHidden(mc, false));
        then(1, () -> server(p -> {
            p.getInventory().clearContent();
            p.getInventory().add(TankBlockItem.of(ModItems.TANK.get(), TankBlockEntity.DEFAULT_GLASS, TankStyle.CLEAN, 2));
        }));
        then(20, () -> {});
        if (jei) {
            // JEI's runtime starts a little after the world is joined
            then(200, () -> {});
            then(1, () -> check(Jei.runtime() != null, "JEI has a runtime"));
            then(1, () -> check(Jei.entries(), "JEI list entries"));
            // M79.6: every cabinet (each wood and stone) and every tank of the list opens a recipe that makes it
            then(1, () -> check(Jei.variantRecipes(), "JEI: every cabinet and tank variant of the list has a recipe with that output"));
            // the recipe page of the cherry cabinet and of a tank of red stained glass (R on the list entry)
            then(1, () -> Jei.showOutput(org.overengineer.bettacraft.equipment.CabinetBlockItem.setWood(new ItemStack(ModItems.CABINET.get()),
                    Identifier.withDefaultNamespace("cherry_planks"))));
            then(30, () -> shot("jei_cherry_cabinet"));
            then(1, () -> Jei.showOutput(TankBlockItem.of(ModItems.TANK.get(), Identifier.withDefaultNamespace("red_stained_glass"), TankStyle.TEXTURED, 1)));
            then(30, () -> shot("jei_red_glass_tank"));
            then(1, () -> mc.gui.setScreen(null));
            then(1, () -> mc.gui.setScreen(new InventoryScreen(mc.player)));
            then(20, () -> Jei.filter("tank"));
            then(30, () -> shot("jei_list_tank"));
            then(1, () -> Jei.filter("cabinet"));
            then(30, () -> shot("jei_list_cabinet"));
            then(1, () -> Jei.filter("light"));
            then(30, () -> shot("jei_list_light"));
            then(1, () -> Jei.filter(""));
            // only clear tanks in the inventory: the transfer is refused (the recipe page with its red transfer button)
            then(1, () -> check(Jei.transferRefused(TO_CLEAN), "JEI refuses the transfer of tank_textured_to_clean with only clear tanks"));
            then(1, () -> Jei.show(TO_CLEAN));
            then(30, () -> shot("jei_transfer_clear_only"));
            then(1, () -> mc.gui.setScreen(new InventoryScreen(mc.player)));
            then(1, () -> server(p -> p.getInventory().add(TankBlockItem.of(ModItems.TANK.get(), TankBlockEntity.DEFAULT_GLASS, TankStyle.TEXTURED, 1))));
            then(20, () -> check(!Jei.transferRefused(TO_CLEAN), "JEI allows the transfer with a textured tank in the inventory"));
            then(1, () -> Jei.show(TO_CLEAN));
            then(30, () -> shot("jei_transfer_textured"));
            then(1, () -> mc.gui.setScreen(new InventoryScreen(mc.player)));
            // a tank made before M11 has no style component and counts as textured
            then(1, () -> server(p -> {
                p.getInventory().clearContent();
                p.getInventory().add(new ItemStack(ModItems.TANK.get()));
            }));
            then(20, () -> check(!Jei.transferRefused(TO_CLEAN), "JEI allows the transfer with a tank without style component"));
            then(1, () -> mc.gui.setScreen(null));
            if (org.overengineer.bettacraft.platform.Platform.get().isModLoaded("fastcraftbook")) fastCraftBook();
        }
        then(1, () -> {
            try {
                Class<?> c = Class.forName("org.overengineer.bettacraft.client.RecipeViewerSubtypeChecks");
                int n = (int) c.getDeclaredMethod("run", Logger.class).invoke(null, LOGGER);
                problems += n;
            } catch (ClassNotFoundException e) {
                LOGGER.info("[smoketest] M795 jei: no REI / EMI checks on this loader");
            } catch (ReflectiveOperationException e) {
                problems++;
                LOGGER.error("[smoketest] M795 jei FAIL: REI / EMI checks threw", e);
            }
        });
        then(5, () -> LOGGER.info("[smoketest] M795 jei done: {} problem(s)", problems));
    }

    /**
     * Fast Craft Book (only when it is loaded, {@code -Plocal} with its jar in {@code run/local-mods}): in a crafting table
     * the book must not offer "textured to clean" as craftable with only clear tanks, and must with a textured tank or a
     * tank without style component. Read through its public debug hooks by reflection (no compile dependency).
     */
    private void fastCraftBook() {
        java.util.function.Consumer<ItemStack[]> setInventory = stacks -> server(p -> {
            p.closeContainer();
            p.getInventory().clearContent();
            for (ItemStack st : stacks) p.getInventory().add(st.copy());
            var pos = p.blockPosition().above(2);
            p.level().setBlockAndUpdate(pos, net.minecraft.world.level.block.Blocks.CRAFTING_TABLE.defaultBlockState());
            p.openMenu(net.minecraft.world.level.block.Blocks.CRAFTING_TABLE.defaultBlockState().getMenuProvider(p.level(), pos));
        });
        record Case(String name, ItemStack[] inventory, boolean craftable) {}
        Case[] cases = {
                new Case("clear_only", new ItemStack[]{TankBlockItem.of(ModItems.TANK.get(), TankBlockEntity.DEFAULT_GLASS, TankStyle.CLEAN, 2)}, false),
                new Case("textured", new ItemStack[]{TankBlockItem.of(ModItems.TANK.get(), TankBlockEntity.DEFAULT_GLASS, TankStyle.CLEAN, 2),
                        TankBlockItem.of(ModItems.TANK.get(), TankBlockEntity.DEFAULT_GLASS, TankStyle.TEXTURED, 1)}, true),
                new Case("no_style", new ItemStack[]{new ItemStack(ModItems.TANK.get())}, true),
        };
        for (Case c : cases) {
            then(1, () -> setInventory.accept(c.inventory()));
            // the first case also waits for the book's index (built in the background after joining)
            then(c == cases[0] ? 400 : 40, () -> {});
            then(1, () -> {
                try {
                    Boolean craftable = Fcb.craftable("|" + TO_CLEAN);
                    if (craftable == null) {
                        check(false, "Fast Craft Book (" + c.name() + "): tank_textured_to_clean found in the book's index and list");
                    } else if (c.name().equals("no_style")) {
                        // a tank made before M11 (no style component): the book matches components exactly and does not count
                        // it as textured (Fast Craft Book 0.2.11 and 0.2.23); JEI's own transfer does. Logged, not failed.
                        LOGGER.info("[smoketest] M795 jei note: Fast Craft Book (no_style) offers tank_textured_to_clean: {}", craftable);
                    } else {
                        check(craftable == c.craftable(), "Fast Craft Book (" + c.name() + "): tank_textured_to_clean "
                                + (c.craftable() ? "is" : "is not") + " offered as craftable (book says " + craftable + ")");
                    }
                } catch (ReflectiveOperationException e) {
                    problems++;
                    LOGGER.error("[smoketest] M795 jei FAIL: Fast Craft Book hooks", e);
                }
            });
            then(20, () -> shot("fcb_" + c.name()));
        }
        then(1, () -> server(p -> p.closeContainer()));
    }

    /** Fast Craft Book's debug hooks by reflection. */
    private static final class Fcb {
        /** Whether the book's entry holding the recipe whose key ends with the suffix is craftable; null if it is not listed. */
        static Boolean craftable(String keySuffix) throws ReflectiveOperationException {
            Object index = Class.forName("org.overengineer.fastcraftbook.BookRuntime").getMethod("index").invoke(null);
            Object panel = Class.forName("org.overengineer.fastcraftbook.ui.BookController").getMethod("panel").invoke(null);
            LOGGER.info("[smoketest] M795 jei Fast Craft Book: index {}, panel {}", index != null, panel != null);
            if (index == null || panel == null) return null;
            String[] keys = (String[]) index.getClass().getField("recipeKey").get(index);
            int recipe = -1;
            for (int r = 0; r < keys.length; r++) {
                if (keys[r] != null && keys[r].endsWith(keySuffix)) recipe = r;
            }
            LOGGER.info("[smoketest] M795 jei Fast Craft Book: recipe {} ({})", recipe, recipe >= 0 ? keys[recipe] : "-");
            if (recipe < 0) return null;
            Class<?> pc = panel.getClass();
            pc.getMethod("debugSearch", String.class).invoke(panel, "");
            pc.getMethod("debugRefresh").invoke(panel);
            int size = (int) pc.getMethod("debugListSize").invoke(panel);
            for (int i = 0; i < size; i++) {
                int len = (int) pc.getMethod("debugEntryLength", int.class).invoke(panel, i);
                for (int k = 0; k < len; k++) {
                    if ((int) pc.getMethod("debugEntryMember", int.class, int.class).invoke(panel, i, k) == recipe) {
                        int ps = (int) pc.getMethod("debugPageSize").invoke(panel);
                        pc.getMethod("debugSetPage", int.class).invoke(panel, i / Math.max(1, ps));
                        boolean craftable = (boolean) pc.getMethod("debugEntryCraftable", int.class).invoke(panel, i);
                        LOGGER.info("[smoketest] M795 jei Fast Craft Book: entry {} of {}, craftable {}", i, size, craftable);
                        return craftable;
                    }
                }
            }
            // not listed at all: not offered (the book lists what the inventory touches)
            LOGGER.info("[smoketest] M795 jei Fast Craft Book: the recipe is not in the list of {} entries", size);
            return false;
        }
    }

    private void check(boolean ok, String what) {
        if (ok) {
            LOGGER.info("[smoketest] M795 jei ok: {}", what);
        } else {
            problems++;
            LOGGER.error("[smoketest] M795 jei FAIL: {}", what);
        }
    }

    private boolean check(int fails, String what) {
        check(fails == 0, what);
        return fails == 0;
    }

    int problems() {
        return problems;
    }

    /** JEI in a class of its own: loaded only when the mod is there. */
    private static final class Jei {
        static mezz.jei.api.runtime.IJeiRuntime runtime() {
            return org.overengineer.bettacraft.compat.jei.BettaCraftJeiPlugin.runtime();
        }

        static void filter(String text) {
            runtime().getIngredientFilter().setFilterText(text);
        }

        /** The list has separate entries of the tank (glass x style), cabinet (wood) and light (colour) variants. Returns the number of failures. */
        static int entries() {
            int fails = 0;
            var all = runtime().getIngredientManager().getAllItemStacks();
            java.util.Set<String> tanks = new java.util.TreeSet<>(), cabinets = new java.util.TreeSet<>(), lights = new java.util.TreeSet<>();
            for (ItemStack s : all) {
                if (s.getItem() instanceof TankBlockItem) tanks.add(RecipeViewerSubtypes.key(s));
                else if (s.getItem() instanceof CabinetBlockItem) cabinets.add(RecipeViewerSubtypes.key(s));
                else if (s.getItem() instanceof TankLightItem) lights.add(ModItems.TANK_LIGHT.get() == s.getItem() ? RecipeViewerSubtypes.key(s) : "led:" + RecipeViewerSubtypes.key(s));
            }
            LOGGER.info("[smoketest] M795 jei list: tank variants {}, cabinet variants {}, light variants {}", tanks, cabinets.size(), lights.size());
            if (!tanks.contains(RecipeViewerSubtypes.tankKey(TankBlockEntity.DEFAULT_GLASS, TankStyle.TEXTURED))) fails += fail("no textured glass tank in JEI's list");
            if (!tanks.contains(RecipeViewerSubtypes.tankKey(TankBlockEntity.DEFAULT_GLASS, TankStyle.CLEAN))) fails += fail("no clear glass tank in JEI's list");
            if (cabinets.size() < 2) fails += fail("JEI lists " + cabinets.size() + " cabinet variants");
            if (lights.size() < 2) fails += fail("JEI lists " + lights.size() + " light variants");
            // the stacks of the list: one entry per key
            long tankStacks = all.stream().filter(s -> s.getItem() instanceof TankBlockItem).count();
            if (tankStacks != tanks.size()) fails += fail("JEI lists " + tankStacks + " tank stacks for " + tanks.size() + " variants");
            return fails;
        }

        /**
         * M79.6: for every cabinet and tank stack of the list, JEI's crafting lookup with that stack as output focus finds a
         * recipe (the cherry cabinet had none: the recipe's result was an oak cabinet). Returns the number of failures.
         */
        static int variantRecipes() {
            var rt = runtime();
            var lookupType = mezz.jei.api.constants.RecipeTypes.CRAFTING;
            int checked = 0, fails = 0;
            java.util.List<String> missing = new java.util.ArrayList<>();
            for (ItemStack s : rt.getIngredientManager().getAllItemStacks()) {
                if (!(s.getItem() instanceof TankBlockItem) && !(s.getItem() instanceof CabinetBlockItem)) continue;
                checked++;
                var focus = rt.getJeiHelpers().getFocusFactory().createFocus(mezz.jei.api.recipe.RecipeIngredientRole.OUTPUT,
                        mezz.jei.api.constants.VanillaTypes.ITEM_STACK, s);
                boolean found = rt.getRecipeManager().createRecipeLookup(lookupType).limitFocus(java.util.List.of(focus)).get().findAny().isPresent();
                if (!found) missing.add(s.getHoverName().getString() + " [" + RecipeViewerSubtypes.key(s) + "]");
            }
            LOGGER.info("[smoketest] M795 jei variant recipes: {} cabinet / tank stacks checked, {} without a recipe {}", checked, missing.size(), missing);
            if (checked < 4) fails += fail("only " + checked + " cabinet / tank stacks in JEI's list");
            if (!missing.isEmpty()) fails += fail("cabinet / tank variants without a recipe: " + missing);
            return fails;
        }

        private static int fail(String what) {
            LOGGER.error("[smoketest] M795 jei FAIL: {}", what);
            return 1;
        }

        /** Whether JEI's transfer handler of the player's crafting grid refuses (only checks, nothing moves) the recipe. */
        static boolean transferRefused(Identifier recipeId) {
            Minecraft mc = Minecraft.getInstance();
            var holder = mc.getSingleplayerServer().getRecipeManager().byKey(net.minecraft.resources.ResourceKey.create(net.minecraft.core.registries.Registries.RECIPE, recipeId)).orElseThrow(); // 1.21.11: the client has no recipes
            @SuppressWarnings("unchecked")
            var category = (mezz.jei.api.recipe.category.IRecipeCategory<net.minecraft.world.item.crafting.RecipeHolder<net.minecraft.world.item.crafting.CraftingRecipe>>)
                    runtime().getRecipeManager().getRecipeCategory(mezz.jei.api.constants.RecipeTypes.CRAFTING);
            @SuppressWarnings("unchecked")
            var crafting = (net.minecraft.world.item.crafting.RecipeHolder<net.minecraft.world.item.crafting.CraftingRecipe>) (Object) holder;
            var layout = runtime().getRecipeManager().createRecipeLayoutDrawable(category, crafting,
                    runtime().getJeiHelpers().getFocusFactory().getEmptyFocusGroup()).orElseThrow();
            var menu = mc.player.inventoryMenu;
            var handler = runtime().getRecipeTransferManager().getRecipeTransferHandler(menu, category).orElseThrow();
            var error = handler.transferRecipe(menu, crafting, layout.getRecipeSlotsView(), mc.player, false, false);
            LOGGER.info("[smoketest] M795 jei transfer of {} (inventory {}): {}", recipeId, mc.player.getInventory().getNonEquipmentItems().stream().filter(s -> !s.isEmpty()).map(ItemStack::toString).toList(),
                    error == null ? "possible" : "refused (" + error.getType() + ")");
            return error != null && !error.getType().allowsTransfer;
        }

        /** The recipe pages that make {@code out} (JEI's R on that stack). */
        static void showOutput(ItemStack out) {
            var rt = runtime();
            rt.getRecipesGui().show(rt.getJeiHelpers().getFocusFactory().createFocus(mezz.jei.api.recipe.RecipeIngredientRole.OUTPUT,
                    mezz.jei.api.constants.VanillaTypes.ITEM_STACK, out));
        }

        static void show(Identifier recipeId) {
            var rt = runtime();
            var server = Minecraft.getInstance().getSingleplayerServer(); // 1.21.11: the client has no recipes
            var recipe = server.getRecipeManager().byKey(net.minecraft.resources.ResourceKey.create(net.minecraft.core.registries.Registries.RECIPE, recipeId)).orElseThrow().value();
            var out = recipe.display().getFirst().result().resolveForFirstStack(net.minecraft.world.item.crafting.display.SlotDisplayContext.fromLevel(server.overworld()));
            rt.getRecipesGui().show(rt.getJeiHelpers().getFocusFactory().createFocus(mezz.jei.api.recipe.RecipeIngredientRole.OUTPUT,
                    mezz.jei.api.constants.VanillaTypes.ITEM_STACK, out));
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
            LOGGER.error("[smoketest] M795 jei FAIL: step threw", e);
        }
        return steps.isEmpty();
    }

    private void server(java.util.function.Consumer<ServerPlayer> action) {
        var server = mc.getSingleplayerServer();
        server.execute(() -> action.accept(server.getPlayerList().getPlayers().getFirst()));
    }

    private void shot(String name) {
        mc.gui.toastManager().clear();
        Screenshot.grab(mc.gameDirectory, "bettacraft_m795" + name + ".png", mc.gameRenderer.mainRenderTarget(), 1, c -> LOGGER.info("[smoketest] {}", c.getString()));
    }
}
