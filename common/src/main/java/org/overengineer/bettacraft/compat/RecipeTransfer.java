package org.overengineer.bettacraft.compat;

import java.util.ArrayList;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeManager;
import org.overengineer.bettacraft.config.Feature;
import org.overengineer.bettacraft.config.Features;
import org.overengineer.bettacraft.crucible.CrucibleMenu;
import org.overengineer.bettacraft.crucible.CrucibleRecipe;
import org.overengineer.bettacraft.food.FoodMakerBlockEntity;
import org.overengineer.bettacraft.food.FoodMakerMenu;
import org.overengineer.bettacraft.food.FoodMakerRecipe;
import org.overengineer.bettacraft.platform.crafting.SizedIngredient;
import org.overengineer.bettacraft.registry.ModRecipes;

/**
 * M80.5: the recipe transfer ("+" of JEI, REI, EMI and Fast Craft Book) into the food maker and the crucible, one path for every
 * viewer and loader. The viewer's handler asks {@link #check} on the client (which ingredients are missing) and sends
 * {@link org.overengineer.bettacraft.network.RecipeTransferPayload}; the server runs {@link #transfer}: the four inputs are
 * emptied into the inventory and filled again with every sized ingredient in its own slot, in the recipe's amounts (shift: as many
 * batches as fit in a stack), from the inventory and what lay in the inputs. The food maker then makes that recipe (its product
 * choice is set to it); the crucible's fuel and both outputs are not touched. Nothing changes when an ingredient is missing.
 */
public final class RecipeTransfer {
    /** The machine inputs are the menu slots 0-3 of both menus. */
    public static final int INPUTS = 4;
    /** The most batches a shift transfer puts in (a full stack of a one-item ingredient). */
    static final int MAX_SETS = 64;

    private RecipeTransfer() {}

    /** The switch {@code features.compat.recipeTransfer} (needs {@code features.compat.jei}). */
    public static boolean enabled() {
        return Features.enabled(Feature.COMPAT_RECIPE_TRANSFER);
    }

    /** One of our machine menus (food maker, crucible). */
    public static boolean supports(@Nullable AbstractContainerMenu menu) {
        return menu instanceof FoodMakerMenu || menu instanceof CrucibleMenu;
    }

    /**
     * The result of planning a transfer: {@code fill} holds the stack for each input slot (one per ingredient, in recipe order) when
     * it works, {@code missing} the indices of the ingredients the player does not have enough of.
     */
    public record Plan(int sets, List<ItemStack> fill, List<Integer> missing) {
        public boolean ok() {
            return missing.isEmpty() && !fill.isEmpty();
        }
    }

    /**
     * Pure: plans a transfer of {@code ingredients} from {@code pool} (the stacks the player can give: inventory and the current
     * inputs). Every ingredient goes into one slot, so its items must be one kind (item and components) and fit in a stack; a kind
     * the pool has the most of wins. {@code max}: as many batches as fit, else one.
     */
    public static Plan plan(List<ItemStack> pool, List<SizedIngredient> ingredients, boolean max) {
        if (ingredients.isEmpty() || ingredients.size() > INPUTS) return new Plan(0, List.of(), List.of(0));
        for (int sets = max ? MAX_SETS : 1; sets >= 1; sets--) {
            List<ItemStack> fill = tryPlan(pool, ingredients, sets, null);
            if (fill != null) return new Plan(sets, fill, List.of());
        }
        List<Integer> missing = new ArrayList<>();
        tryPlan(pool, ingredients, 1, missing);
        if (missing.isEmpty()) missing.add(0);
        return new Plan(0, List.of(), missing);
    }

    /** The fill for {@code sets} batches, or null; with {@code missing} it goes on past a missing ingredient and lists it. */
    @Nullable
    private static List<ItemStack> tryPlan(List<ItemStack> pool, List<SizedIngredient> ingredients, int sets, @Nullable List<Integer> missing) {
        List<ItemStack> left = new ArrayList<>();
        for (ItemStack s : pool) if (!s.isEmpty()) left.add(s.copy());
        List<ItemStack> fill = new ArrayList<>();
        for (int i = 0; i < ingredients.size(); i++) {
            SizedIngredient si = ingredients.get(i);
            int need = Math.max(1, si.count()) * sets;
            ItemStack best = ItemStack.EMPTY;
            int bestTotal = 0;
            for (ItemStack s : left) {
                if (s.isEmpty() || !si.test(s) || need > s.getMaxStackSize()) continue;
                int total = 0;
                for (ItemStack t : left) if (ItemStack.isSameItemSameComponents(s, t)) total += t.getCount();
                if (total >= need && total > bestTotal) {
                    best = s;
                    bestTotal = total;
                }
            }
            if (best.isEmpty()) {
                if (missing == null) return null;
                missing.add(i);
                continue;
            }
            ItemStack kind = best.copyWithCount(need);
            fill.add(kind);
            int rest = need;
            for (ItemStack t : left) {
                if (rest <= 0) break;
                if (!ItemStack.isSameItemSameComponents(kind, t)) continue;
                int n = Math.min(rest, t.getCount());
                t.shrink(n);
                rest -= n;
            }
        }
        return missing != null && !missing.isEmpty() ? null : fill;
    }

    /** The player's inventory slots of a menu (its main inventory and hotbar). */
    static List<Slot> inventorySlots(AbstractContainerMenu menu, Player player) {
        Inventory inv = player.getInventory();
        List<Slot> out = new ArrayList<>();
        for (Slot s : menu.slots) if (s.container == inv && s.getContainerSlot() < Inventory.INVENTORY_SIZE) out.add(s);
        return out;
    }

    /** What the player can give for a transfer: the inventory of the menu and the items lying in the inputs. */
    static List<ItemStack> pool(AbstractContainerMenu menu, Player player) {
        List<ItemStack> pool = new ArrayList<>();
        for (Slot s : inventorySlots(menu, player)) pool.add(s.getItem());
        for (int i = 0; i < INPUTS; i++) pool.add(menu.slots.get(i).getItem());
        return pool;
    }

    /** The sized ingredients of one of our recipes (food maker or crucible; empty for others). */
    public static List<SizedIngredient> ingredients(Object recipe) {
        if (recipe instanceof FoodMakerRecipe r) return r.ingredients();
        if (recipe instanceof CrucibleRecipe r) return r.ingredients();
        return List.of();
    }

    /** Client side (the viewers): whether the recipe can be transferred into this menu, and what is missing. */
    public static Plan check(AbstractContainerMenu menu, Player player, Object recipe, boolean max) {
        if (!supports(menu) || !fits(menu, recipe)) return new Plan(0, List.of(), List.of(0));
        return plan(pool(menu, player), ingredients(recipe), max);
    }

    /** A food maker recipe belongs into the food maker, a crucible melt into the crucible. */
    public static boolean fits(AbstractContainerMenu menu, Object recipe) {
        return menu instanceof FoodMakerMenu ? recipe instanceof FoodMakerRecipe : menu instanceof CrucibleMenu && recipe instanceof CrucibleRecipe;
    }

    /** The id of a recipe value the viewer shows (JEI's categories hold the values; ports: the recipes our recipe sync sent), or null. */
    @Nullable
    public static Identifier idOf(Object recipe) {
        var synced = org.overengineer.bettacraft.crafting.RecipeSync.client();
        List<? extends RecipeHolder<?>> all = recipe instanceof FoodMakerRecipe ? synced.foodMaker()
                : recipe instanceof CrucibleRecipe ? synced.crucible() : List.of();
        for (RecipeHolder<?> h : all) if (h.value() == recipe) return h.id().identifier();
        for (RecipeHolder<?> h : all) if (h.value().equals(recipe)) return h.id().identifier();
        return null;
    }

    /** Client side (REI, EMI): the recipe value of a recipe id in the recipes our recipe sync sent, or null. */
    @Nullable
    public static Object clientRecipe(@Nullable Identifier id) {
        if (id == null) return null;
        var synced = org.overengineer.bettacraft.crafting.RecipeSync.client();
        for (var h : synced.foodMaker()) if (h.id().identifier().equals(id)) return h.value();
        for (var h : synced.crucible()) if (h.id().identifier().equals(id)) return h.value();
        return null;
    }

    /** Client side: asks the server to transfer the recipe {@code id} into the open menu. */
    public static void request(AbstractContainerMenu menu, Identifier id, boolean max) {
        org.overengineer.bettacraft.platform.network.PacketDistributor.sendToServer(
                new org.overengineer.bettacraft.network.RecipeTransferPayload(menu.containerId, id, max));
    }

    /** Test and dev scenes: the last transfer the server made (the recipe and the batches), null before the first. */
    @Nullable
    public static volatile String lastForTest;

    /** Test and dev scenes: why the last transfer was refused (null before the first refusal). */
    @Nullable
    public static volatile String lastRefusalForTest;

    private static boolean refuse(ServerPlayer player, Identifier id, String why) {
        lastRefusalForTest = id + ": " + why;
        if (org.overengineer.bettacraft.debug.LogArea.COMPAT.debug) {
            org.overengineer.bettacraft.debug.LogArea.COMPAT.debug("recipe transfer {} for {} refused: {}", id, player.getGameProfile().name(), why);
        }
        return false;
    }

    /**
     * Server side: transfers the recipe {@code id} into the player's open menu {@code containerId} (a food maker or crucible menu the
     * player can still use). False (and nothing changed) when the switch is off, the menu or recipe does not fit or something is
     * missing.
     */
    public static boolean transfer(ServerPlayer player, int containerId, Identifier id, boolean max) {
        if (!enabled() || player.isSpectator()) return refuse(player, id, "switched off or spectator");
        AbstractContainerMenu menu = player.containerMenu;
        if (menu == null || menu.containerId != containerId || !supports(menu) || !menu.stillValid(player)) {
            return refuse(player, id, "menu " + (menu == null ? "none" : menu.containerId + " " + menu.getClass().getSimpleName()) + ", asked " + containerId);
        }
        RecipeManager rm = player.level().recipeAccess();
        Object recipe = null;
        if (menu instanceof FoodMakerMenu) {
            for (var h : FoodMakerBlockEntity.recipes(rm)) if (h.id().identifier().equals(id)) recipe = h.value();
        } else {
            for (var h : org.overengineer.bettacraft.crafting.RecipeCompat.byType(rm, ModRecipes.CRUCIBLE_TYPE.get())) {
                if (h.id().identifier().equals(id)) recipe = h.value();
            }
        }
        if (recipe == null) return refuse(player, id, "no such recipe for this machine");
        if (!menu.getCarried().isEmpty()) return refuse(player, id, "an item on the cursor"); // the player is moving something
        Plan plan = plan(pool(menu, player), ingredients(recipe), max);
        if (!plan.ok()) return refuse(player, id, "missing ingredients " + plan.missing());
        for (int i = 0; i < plan.fill().size(); i++) if (!menu.slots.get(i).mayPlace(plan.fill().get(i))) return refuse(player, id, "input " + i + " refuses " + plan.fill().get(i));
        // the inputs come out first; what the fill takes comes from them before the inventory
        List<ItemStack> out = new ArrayList<>();
        for (int i = 0; i < INPUTS; i++) {
            Slot s = menu.slots.get(i);
            if (s.hasItem()) out.add(s.getItem().copy());
            s.set(ItemStack.EMPTY);
        }
        List<Slot> inv = inventorySlots(menu, player);
        for (int i = 0; i < plan.fill().size(); i++) {
            ItemStack want = plan.fill().get(i);
            int rest = want.getCount();
            for (ItemStack t : out) {
                if (rest <= 0) break;
                if (!ItemStack.isSameItemSameComponents(want, t)) continue;
                int n = Math.min(rest, t.getCount());
                t.shrink(n);
                rest -= n;
            }
            for (Slot s : inv) {
                if (rest <= 0) break;
                ItemStack t = s.getItem();
                if (t.isEmpty() || !ItemStack.isSameItemSameComponents(want, t)) continue;
                int n = Math.min(rest, t.getCount());
                s.remove(n);
                rest -= n;
            }
            menu.slots.get(i).set(want.copy());
        }
        for (ItemStack t : out) if (!t.isEmpty()) player.getInventory().placeItemBackInInventory(t, net.minecraft.util.Prediction.SERVER_ONLY);
        if (menu instanceof FoodMakerMenu fm && fm.blockEntity() != null) fm.blockEntity().select(id);
        menu.broadcastChanges();
        lastForTest = id + " x" + plan.sets();
        if (org.overengineer.bettacraft.debug.LogArea.COMPAT.debug) {
            org.overengineer.bettacraft.debug.LogArea.COMPAT.debug("recipe transfer {} x{} for {}", id, plan.sets(), player.getGameProfile().name());
        }
        return true;
    }
}
