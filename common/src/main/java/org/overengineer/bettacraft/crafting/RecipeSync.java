package org.overengineer.bettacraft.crafting;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeManager;
import org.overengineer.bettacraft.crucible.CrucibleRecipe;
import org.overengineer.bettacraft.equipment.CabinetStones;
import org.overengineer.bettacraft.food.FoodMakerRecipe;
import org.overengineer.bettacraft.network.RecipeSyncPayload;
import org.overengineer.bettacraft.platform.event.OnDatapackSyncEvent;
import org.overengineer.bettacraft.platform.event.SubscribeEvent;
import org.overengineer.bettacraft.platform.network.PacketDistributor;
import org.overengineer.bettacraft.registry.ModRecipes;

/**
 * M52b: our recipes for the clients ({@link RecipeSyncPayload}). The client keeps them ({@link #client}) until it leaves
 * the server; a single player world gets them the same way.
 */
public final class RecipeSync {
    private static volatile Client client = Client.EMPTY;

    /**
     * What the client got: the food maker and crucible recipes (sorted by id), the stone cabinet pairs and (M79.6) the crafting
     * recipes whose result depends on the material (cabinet, stone cabinet, tank: the recipe viewers show one recipe per variant,
     * {@link org.overengineer.bettacraft.compat.RecipeViewerVariants}).
     */
    public record Client(List<RecipeHolder<FoodMakerRecipe>> foodMaker, List<RecipeHolder<CrucibleRecipe>> crucible,
                         List<CabinetStones.Pair> stones, List<RecipeHolder<?>> variants, java.util.Map<Item, Item> woodSlabs) {
        static final Client EMPTY = new Client(List.of(), List.of(), List.of(), List.of(), java.util.Map.of());

        /** M80: the slab of the same wood as {@code planks} (the wooden cabinet's display recipes), or null. */
        @javax.annotation.Nullable
        public Item woodSlab(Item planks) {
            return woodSlabs.get(planks);
        }
    }

    private RecipeSync() {}

    public static RecipeSyncPayload payload(MinecraftServer server) {
        RecipeManager rm = server.getRecipeManager();
        List<RecipeHolder<?>> recipes = new ArrayList<>();
        recipes.addAll(RecipeCompat.byType(rm, ModRecipes.FOOD_MAKER_TYPE.get()));
        recipes.addAll(RecipeCompat.byType(rm, ModRecipes.CRUCIBLE_TYPE.get()));
        for (RecipeHolder<?> h : rm.getRecipes()) if (org.overengineer.bettacraft.compat.RecipeViewerVariants.hasVariants(h.value())) recipes.add(h); // M79.6
        recipes.sort(Comparator.comparing(h -> h.id().identifier().toString()));
        List<Item> stones = new ArrayList<>(), slabs = new ArrayList<>();
        for (CabinetStones.Pair p : CabinetStones.all(rm, server.registryAccess())) {
            stones.add(p.stone());
            slabs.add(p.slab());
        }
        // M80: the slab of each planks of the wooden cabinet recipe (the recipe viewers show the cabinet with its own wood's slab)
        List<Item> woods = new ArrayList<>(), woodSlabs = new ArrayList<>();
        for (RecipeHolder<?> h : recipes) {
            if (!(h.value() instanceof org.overengineer.bettacraft.equipment.CabinetRecipe r) || r.getIngredients().size() != 9) continue;
            for (var s : RecipeCompat.stacks(r.getIngredients().get(3))) {
                Item slab = CabinetStones.slabFor(rm, server.registryAccess(), s.getItem());
                if (slab != null && !woods.contains(s.getItem())) {
                    woods.add(s.getItem());
                    woodSlabs.add(slab);
                }
            }
        }
        return new RecipeSyncPayload(recipes, stones, slabs, woods, woodSlabs);
    }

    @SubscribeEvent
    static void onDatapackSync(OnDatapackSyncEvent event) {
        List<ServerPlayer> players = event.getRelevantPlayers().toList();
        if (players.isEmpty()) return;
        RecipeSyncPayload p = payload(players.getFirst().level().getServer());
        for (ServerPlayer sp : players) {
            // fake and GameTest mock players have no channel
            if (sp.connection != null && org.overengineer.bettacraft.platform.Platform.get().hasChannel(sp, RecipeSyncPayload.TYPE)) {
                PacketDistributor.sendToPlayer(sp, p);
            }
        }
    }

    /** Client: the recipes of the server (main thread). */
    @SuppressWarnings("unchecked")
    public static void accept(RecipeSyncPayload p) {
        List<RecipeHolder<FoodMakerRecipe>> food = new ArrayList<>();
        List<RecipeHolder<CrucibleRecipe>> crucible = new ArrayList<>();
        List<RecipeHolder<?>> variants = new ArrayList<>();
        for (RecipeHolder<?> h : p.recipes()) {
            if (h.value() instanceof FoodMakerRecipe) food.add((RecipeHolder<FoodMakerRecipe>) h);
            else if (h.value() instanceof CrucibleRecipe) crucible.add((RecipeHolder<CrucibleRecipe>) h);
            else if (org.overengineer.bettacraft.compat.RecipeViewerVariants.hasVariants(h.value())) variants.add(h);
        }
        List<CabinetStones.Pair> stones = new ArrayList<>();
        for (int i = 0; i < Math.min(p.stones().size(), p.slabs().size()); i++) {
            stones.add(new CabinetStones.Pair(p.stones().get(i), p.slabs().get(i)));
        }
        java.util.Map<Item, Item> woodSlabs = new java.util.HashMap<>();
        for (int i = 0; i < Math.min(p.woods().size(), p.woodSlabs().size()); i++) woodSlabs.put(p.woods().get(i), p.woodSlabs().get(i));
        client = new Client(List.copyOf(food), List.copyOf(crucible), List.copyOf(stones), List.copyOf(variants), java.util.Map.copyOf(woodSlabs));
    }

    /** Client: forget them (left the server). */
    public static void clear() {
        client = Client.EMPTY;
    }

    public static Client client() {
        return client;
    }
}
