package org.overengineer.bettacraft.client;

import java.util.ArrayDeque;
import java.util.Deque;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.resources.ResourceLocation;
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
    private static final ResourceLocation TO_CLEAN = BettaCraft.id("tank_textured_to_clean");

    private record Step(int delay, Runnable action) {}

    private final Minecraft mc = Minecraft.getInstance();
    private final Deque<Step> steps = new ArrayDeque<>();
    private int wait, problems;
    private final boolean jei = org.overengineer.bettacraft.platform.Platform.get().isModLoaded("jei");

    DevClientSmokeM795Jei() {
        LOGGER.info("[smoketest] M795 jei scene, jei {}", jei);
        then(1, () -> mc.options.hideGui = false);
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
            then(1, () -> mc.setScreen(new InventoryScreen(mc.player)));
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
            then(1, () -> mc.setScreen(new InventoryScreen(mc.player)));
            then(1, () -> server(p -> p.getInventory().add(TankBlockItem.of(ModItems.TANK.get(), TankBlockEntity.DEFAULT_GLASS, TankStyle.TEXTURED, 1))));
            then(20, () -> check(!Jei.transferRefused(TO_CLEAN), "JEI allows the transfer with a textured tank in the inventory"));
            then(1, () -> Jei.show(TO_CLEAN));
            then(30, () -> shot("jei_transfer_textured"));
            then(1, () -> mc.setScreen(new InventoryScreen(mc.player)));
            // a tank made before M11 has no style component and counts as textured
            then(1, () -> server(p -> {
                p.getInventory().clearContent();
                p.getInventory().add(new ItemStack(ModItems.TANK.get()));
            }));
            then(20, () -> check(!Jei.transferRefused(TO_CLEAN), "JEI allows the transfer with a tank without style component"));
            then(1, () -> mc.setScreen(null));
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

        private static int fail(String what) {
            LOGGER.error("[smoketest] M795 jei FAIL: {}", what);
            return 1;
        }

        /** Whether JEI's transfer handler of the player's crafting grid refuses (only checks, nothing moves) the recipe. */
        static boolean transferRefused(ResourceLocation recipeId) {
            Minecraft mc = Minecraft.getInstance();
            var holder = mc.level.getRecipeManager().byKey(recipeId).orElseThrow();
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
            LOGGER.info("[smoketest] M795 jei transfer of {} (inventory {}): {}", recipeId, mc.player.getInventory().items.stream().filter(s -> !s.isEmpty()).map(ItemStack::toString).toList(),
                    error == null ? "possible" : "refused (" + error.getType() + ")");
            return error != null && !error.getType().allowsTransfer;
        }

        static void show(ResourceLocation recipeId) {
            var rt = runtime();
            var out = Minecraft.getInstance().level.getRecipeManager().byKey(recipeId).orElseThrow().value().getResultItem(Minecraft.getInstance().level.registryAccess());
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
        if (mc.screen instanceof net.minecraft.client.gui.screens.PauseScreen) mc.setScreen(null);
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
        mc.getToasts().clear();
        Screenshot.grab(mc.gameDirectory, "bettacraft_m795" + name + ".png", mc.getMainRenderTarget(), c -> LOGGER.info("[smoketest] {}", c.getString()));
    }
}
