package org.overengineer.bettacraft.compat.jei;

import java.util.ArrayList;
import java.util.List;
import mezz.jei.api.IModPlugin;
import mezz.jei.api.JeiPlugin;
import mezz.jei.api.constants.VanillaTypes;
import mezz.jei.api.registration.IRecipeRegistration;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import org.overengineer.bettacraft.BettaCraft;
import org.overengineer.bettacraft.progression.ItemHints;
import org.overengineer.bettacraft.registry.ModItems;

/** JEI information pages for Bettacraft items (M6). Only loaded by JEI (annotation scan), never without it. */
@JeiPlugin
public final class BettaCraftJeiPlugin implements IModPlugin {
    private static mezz.jei.api.runtime.IJeiRuntime runtime;

    /** The running JEI (null before it started); the dev smokes open recipe pages with it. */
    public static mezz.jei.api.runtime.IJeiRuntime runtime() {
        return runtime;
    }

    /** M33 part b: the stacks this plugin took out of JEI's list (features that are off), to give back when they are on. */
    private static final List<ItemStack> removed = new ArrayList<>();
    private static final java.util.Set<mezz.jei.api.recipe.RecipeType<?>> hiddenCategories = new java.util.HashSet<>();

    /**
     * M79.5: tanks (glass, style), cabinets (wood or stone) and lights (colour) are separate entries and separate recipe
     * ingredients (a clear tank is no ingredient of "textured to clean"); the key is shared with REI and EMI.
     */
    @Override
    public void registerItemSubtypes(mezz.jei.api.registration.ISubtypeRegistration registration) {
        var interpreter = new mezz.jei.api.ingredients.subtypes.ISubtypeInterpreter<ItemStack>() {
            @Override
            public Object getSubtypeData(ItemStack stack, mezz.jei.api.ingredients.subtypes.UidContext context) {
                String key = org.overengineer.bettacraft.compat.RecipeViewerSubtypes.key(stack);
                return key.isEmpty() ? null : key;
            }

            @Override
            public String getLegacyStringSubtypeInfo(ItemStack stack, mezz.jei.api.ingredients.subtypes.UidContext context) {
                return org.overengineer.bettacraft.compat.RecipeViewerSubtypes.key(stack);
            }
        };
        for (Item item : org.overengineer.bettacraft.compat.RecipeViewerSubtypes.items()) registration.registerSubtypeInterpreter(item, interpreter);
    }

    @Override
    public void onRuntimeAvailable(mezz.jei.api.runtime.IJeiRuntime jeiRuntime) {
        runtime = jeiRuntime;
        removed.clear();
        hiddenCategories.clear();
        hideVariantRecipes(jeiRuntime);
        applyFeatures();
    }

    /** The recipes the plugin reads: the ones the server sent (Fabric's JEI starts before the client level exists). */
    @javax.annotation.Nullable
    private static net.minecraft.world.item.crafting.RecipeManager recipes() {
        var connection = net.minecraft.client.Minecraft.getInstance().getConnection();
        var mcLevel = net.minecraft.client.Minecraft.getInstance().level;
        return connection != null ? connection.getRecipeManager() : mcLevel != null ? mcLevel.getRecipeManager() : null;
    }

    @javax.annotation.Nullable
    private static net.minecraft.core.HolderLookup.Provider registries() {
        var connection = net.minecraft.client.Minecraft.getInstance().getConnection();
        return connection != null ? connection.registryAccess() : null;
    }

    /**
     * M80: the cabinet, stone cabinet and tank recipes show one display recipe per material ({@link #registerRecipes}); the
     * recipes themselves (one result only) are hidden.
     */
    private static void hideVariantRecipes(mezz.jei.api.runtime.IJeiRuntime rt) {
        var rm = recipes();
        if (rm == null) return;
        List<net.minecraft.world.item.crafting.RecipeHolder<net.minecraft.world.item.crafting.CraftingRecipe>> hide = new ArrayList<>();
        for (var h : rm.getAllRecipesFor(net.minecraft.world.item.crafting.RecipeType.CRAFTING)) {
            if (org.overengineer.bettacraft.compat.RecipeViewerVariants.hasVariants(h.value())) hide.add(h);
        }
        if (!hide.isEmpty()) rt.getRecipeManager().hideRecipes(mezz.jei.api.constants.RecipeTypes.CRAFTING, hide);
    }

    @Override
    public void onRuntimeUnavailable() {
        runtime = null;
        removed.clear();
        hiddenCategories.clear();
    }

    /**
     * M33 part b: JEI follows the feature switches (of the server on a remote one, {@link org.overengineer.bettacraft.client.ClientFeatures}):
     * the items of a feature that is off leave the item list, the crucible and food maker categories hide with their
     * features; {@code features.compat.jei} off hides our categories and hides nothing else. Called when the runtime starts
     * and whenever the switches change (client thread).
     */
    public static void applyFeatures() {
        var rt = runtime;
        if (rt == null) return;
        boolean on = org.overengineer.bettacraft.config.Features.enabled(org.overengineer.bettacraft.config.Feature.COMPAT_JEI);
        category(rt, CrucibleJei.TYPE, !on || !org.overengineer.bettacraft.config.Features.enabled(org.overengineer.bettacraft.config.Feature.STAINLESS_STEEL));
        category(rt, FoodMakerJei.TYPE, !on || !org.overengineer.bettacraft.config.Features.enabled(org.overengineer.bettacraft.config.Feature.FOOD_MACHINE));
        var im = rt.getIngredientManager();
        List<ItemStack> show = new ArrayList<>();
        for (ItemStack s : removed) if (!on || org.overengineer.bettacraft.config.FeatureGate.stack(s)) show.add(s);
        List<ItemStack> hide = new ArrayList<>();
        if (on) {
            for (ItemStack s : im.getAllItemStacks()) {
                if (BettaCraft.MOD_ID.equals(BuiltInRegistries.ITEM.getKey(s.getItem()).getNamespace()) && !org.overengineer.bettacraft.config.FeatureGate.stack(s)) {
                    hide.add(s);
                }
            }
        }
        if (!show.isEmpty()) {
            im.addIngredientsAtRuntime(VanillaTypes.ITEM_STACK, show);
            removed.removeIf(s -> show.stream().anyMatch(t -> t == s));
        }
        if (!hide.isEmpty()) {
            im.removeIngredientsAtRuntime(VanillaTypes.ITEM_STACK, hide);
            removed.addAll(hide);
        }
    }

    private static void category(mezz.jei.api.runtime.IJeiRuntime rt, mezz.jei.api.recipe.RecipeType<?> type, boolean hidden) {
        if (hidden == hiddenCategories.contains(type)) return;
        if (hidden) {
            rt.getRecipeManager().hideRecipeCategory(type);
            hiddenCategories.add(type);
        } else {
            rt.getRecipeManager().unhideRecipeCategory(type);
            hiddenCategories.remove(type);
        }
    }

    /** M33 part b smoke scenes / tests: how many of our stacks JEI has hidden (-1 without a runtime). */
    public static int hiddenForTest() {
        return runtime == null ? -1 : removed.size();
    }

    /** Dev smoke test: opens the JEI information page of {@code stack}. False if JEI is not ready or there is none. */
    public static boolean showInfo(ItemStack stack) {
        var rt = runtime;
        if (rt == null) return false;
        for (var role : mezz.jei.api.recipe.RecipeIngredientRole.values()) {
            var focus = rt.getJeiHelpers().getFocusFactory().createFocus(role, VanillaTypes.ITEM_STACK, stack);
            var recipes = rt.getRecipeManager().createRecipeLookup(mezz.jei.api.constants.RecipeTypes.INFORMATION)
                    .limitFocus(List.of(focus)).get().toList();
            if (recipes.isEmpty()) continue;
            rt.getRecipesGui().showRecipes(rt.getRecipeManager().getRecipeCategory(mezz.jei.api.constants.RecipeTypes.INFORMATION),
                    recipes, List.of(focus));
            return true;
        }
        return false;
    }

    /** M21.7 dev smoke test: opens JEI's crafting page of the stone cabinet. False if JEI is not ready or it is missing. */
    /** M21.8 smoke scenes: sets the search text of the JEI item list (false without JEI). */
    public static boolean filterForTest(String text) {
        var rt = runtime;
        if (rt == null) return false;
        rt.getIngredientFilter().setFilterText(text);
        return true;
    }

    public static boolean showStoneCabinet() {
        var rt = runtime;
        if (rt == null) return false;
        var focus = rt.getJeiHelpers().getFocusFactory().createFocus(mezz.jei.api.recipe.RecipeIngredientRole.OUTPUT, VanillaTypes.ITEM_STACK,
                new ItemStack(ModItems.CABINET.get()));
        var recipes = rt.getRecipeManager().createRecipeLookup(mezz.jei.api.constants.RecipeTypes.CRAFTING).limitFocus(List.of(focus)).get()
                .filter(r -> r.value() instanceof org.overengineer.bettacraft.equipment.StoneCabinetRecipe).toList();
        if (recipes.isEmpty()) return false;
        rt.getRecipesGui().showRecipes(rt.getRecipeManager().getRecipeCategory(mezz.jei.api.constants.RecipeTypes.CRAFTING), recipes, List.of());
        return true;
    }

    @Override
    public ResourceLocation getPluginUid() {
        return BettaCraft.id("jei");
    }

    /** M62: the tank menu grows with the screen beyond its slot frame: JEI keeps clear of the whole panel. */
    @Override
    public void registerGuiHandlers(mezz.jei.api.registration.IGuiHandlerRegistration registration) {
        registration.addGuiContainerHandler(org.overengineer.bettacraft.client.screen.TankScreen.class,
                new mezz.jei.api.gui.handlers.IGuiContainerHandler<org.overengineer.bettacraft.client.screen.TankScreen>() {
                    @Override
                    public List<net.minecraft.client.renderer.Rect2i> getGuiExtraAreas(org.overengineer.bettacraft.client.screen.TankScreen screen) {
                        int[] p = screen.panelBounds();
                        return List.of(new net.minecraft.client.renderer.Rect2i(p[0], p[1], p[2], p[3]));
                    }
                });
    }

    /** M24: the crucible. */
    @Override
    public void registerCategories(mezz.jei.api.registration.IRecipeCategoryRegistration registration) {
        registration.addRecipeCategories(new CrucibleJei(registration.getJeiHelpers().getGuiHelper()));
        registration.addRecipeCategories(new FoodMakerJei(registration.getJeiHelpers().getGuiHelper())); // M26 part b
    }

    @Override
    public void registerRecipeCatalysts(mezz.jei.api.registration.IRecipeCatalystRegistration registration) {
        registration.addRecipeCatalyst(new ItemStack(ModItems.CRUCIBLE.get()), CrucibleJei.TYPE);
        registration.addRecipeCatalyst(new ItemStack(ModItems.FOOD_MAKER.get()), FoodMakerJei.TYPE);
    }

    @Override
    public void registerRecipes(IRecipeRegistration registration) {
        // M24: the melts of the crucible (from the recipe manager of the world)
        // M52: the recipes the server sent (Fabric's JEI starts before the client level exists)
        var rm = recipes();
        if (rm != null) {
            // M80: one crafting recipe per material of the cabinet, stone cabinet and tank (the recipes themselves are hidden)
            registration.addRecipes(mezz.jei.api.constants.RecipeTypes.CRAFTING,
                    org.overengineer.bettacraft.compat.RecipeViewerVariants.displayRecipes(rm, registries()));
            registration.addRecipes(CrucibleJei.TYPE, rm.getAllRecipesFor(org.overengineer.bettacraft.registry.ModRecipes.CRUCIBLE_TYPE.get())
                    .stream().map(net.minecraft.world.item.crafting.RecipeHolder::value).toList());
            registration.addRecipes(FoodMakerJei.TYPE, org.overengineer.bettacraft.food.FoodMakerBlockEntity.recipes(rm)
                    .stream().map(net.minecraft.world.item.crafting.RecipeHolder::value).toList()); // M26 part b
        }
        // M33 part b: no info pages with features.compat.jei off, none for the items of a feature that is off (at JEI's start)
        if (!org.overengineer.bettacraft.config.Features.enabled(org.overengineer.bettacraft.config.Feature.COMPAT_JEI)) return;
        for (String path : ItemHints.ITEMS) {
            Item item = BuiltInRegistries.ITEM.get(BettaCraft.id(path));
            if (item == net.minecraft.world.item.Items.AIR) continue; // M41: the drive adapter exists only with Create
            info(registration, List.of(new ItemStack(item)), "info.bettacraft." + path);
        }
        List<ItemStack> decor = new ArrayList<>();
        for (var d : ModItems.DECOR.values()) decor.add(new ItemStack(d.get()));
        info(registration, decor, "info.bettacraft.decor");
        // M22.3: the wild corals of the reefs
        List<ItemStack> wild = new ArrayList<>();
        for (var c : ModItems.WILD_CORALS.values()) wild.add(new ItemStack(c.get()));
        info(registration, wild, "info.bettacraft.wild_coral");
        // M71 part C: the pond plants (one text per species: the four water lilies share theirs)
        for (String sp : org.overengineer.bettacraft.pond.plants.PondPlant.speciesIds()) {
            List<ItemStack> l = new ArrayList<>();
            for (var e : ModItems.POND_PLANTS.entrySet()) if (e.getKey().species().equals(sp)) l.add(new ItemStack(e.getValue().get()));
            info(registration, l, "info.bettacraft.pond_plant." + sp);
        }
        // M19: a care sheet per tankmate species (bucket and spawn egg)
        for (var sp : org.overengineer.bettacraft.tankmates.TankmateSpecies.values()) {
            var bucket = ModItems.TANKMATE_BUCKETS.get(sp); // M30: none for the big animals
            info(registration, bucket == null ? List.of(new ItemStack(ModItems.TANKMATE_SPAWN_EGGS.get(sp).get()))
                            : List.of(new ItemStack(bucket.get()), new ItemStack(ModItems.TANKMATE_SPAWN_EGGS.get(sp).get())),
                    "info.bettacraft.tankmate." + sp.id());
        }
    }

    /** A translatable text (JEI wraps it; the line breaks in the text stay), no client-only classes here. */
    private static void info(IRecipeRegistration registration, List<ItemStack> stacks, String key) {
        stacks = stacks.stream().filter(org.overengineer.bettacraft.config.FeatureGate::stack).toList();
        if (stacks.isEmpty()) return;
        registration.addIngredientInfo(stacks, VanillaTypes.ITEM_STACK, Component.translatable(key));
    }
}
