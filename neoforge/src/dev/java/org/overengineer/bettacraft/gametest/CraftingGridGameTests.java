package org.overengineer.bettacraft.gametest;

import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.FrontAndTop;
import net.minecraft.core.registries.BuiltInRegistries;
import org.overengineer.bettacraft.gametest.framework.GameTest;
import org.overengineer.bettacraft.gametest.framework.GameTestFailure;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.CraftingContainer;
import net.minecraft.world.inventory.TransientCraftingContainer;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.entity.CrafterBlockEntity;
import org.overengineer.bettacraft.gametest.framework.GameTestHolder;
import org.overengineer.bettacraft.gametest.framework.PrefixGameTestTemplate;
import org.overengineer.bettacraft.BettaCraft;
import org.overengineer.bettacraft.equipment.CabinetBlockItem;
import org.overengineer.bettacraft.equipment.CabinetRecipe;
import org.overengineer.bettacraft.equipment.StoneCabinetRecipe;
import org.overengineer.bettacraft.registry.ModItems;
import org.overengineer.bettacraft.tank.TankBlockEntity;
import org.overengineer.bettacraft.tank.TankBlockItem;
import org.overengineer.bettacraft.tank.TankRecipe;
import org.overengineer.bettacraft.tank.TankStyle;
import org.overengineer.bettacraft.tank.TankStyleRecipe;

/**
 * M79.6: every custom crafting recipe of ours (the wooden cabinet, the stone cabinet, the tank, the tank style change) crafts
 * in any crafting grid, not only in the crafting table: a plain {@link CraftingContainer} that is not the crafting menu (as the
 * crafting upgrades of Sophisticated Backpacks / Storage and the crafting terminals and grids of AE2 and Refined Storage use
 * it), looked up both ways those mods do ({@code getRecipeFor}, the first match, and {@code getRecipesFor}, every match sorted
 * by the result's name, Sophisticated's crafting upgrade), also a recipe asked without a level; the vanilla crafter block (a
 * real redstone craft into a chest); with {@code -Pstorage} Sophisticated Core's own crafting grid class and recipe helper,
 * with {@code -Pcreate} Create's mechanical crafter grid (not the single-item style change: Create takes no such recipe). The
 * result always carries the material of the grid. AE2's crafting terminal and Refined Storage's grid look recipes up with the
 * plain {@code getRecipeFor} of the first test.
 */
@GameTestHolder(BettaCraft.MOD_ID)
@PrefixGameTestTemplate(false)
public final class CraftingGridGameTests {
    private static final String EMPTY = "empty_32x10x32";

    private CraftingGridGameTests() {}

    /** One craft: the 3 x 3 grid (row by row) and how to check the result. */
    private record Craft(String name, List<ItemStack> grid, Class<?> recipe, java.util.function.Predicate<ItemStack> result) {}

    private static Identifier blockId(Item item) {
        return BuiltInRegistries.BLOCK.getKey(((BlockItem) item).getBlock());
    }

    private static List<ItemStack> grid(Item... items) {
        List<ItemStack> out = new ArrayList<>();
        for (Item i : items) out.add(i == null ? ItemStack.EMPTY : new ItemStack(i));
        return out;
    }

    /** Our custom crafting recipes, each with a material other than the one of the recipe JSON's result. */
    private static List<Craft> crafts() {
        Item cs = Items.BIRCH_SLAB, cp = Items.CHERRY_PLANKS, ch = Items.CHEST;
        Item ss = Items.DEEPSLATE_BRICK_SLAB, sp = Items.DEEPSLATE_BRICKS;
        Item g = Items.STAINED_GLASS.pick(net.minecraft.world.item.DyeColor.RED), ir = Items.IRON_INGOT;
        List<Craft> out = new ArrayList<>();
        out.add(new Craft("cherry cabinet", grid(cs, Items.OAK_SLAB, cs, cp, ch, cp, cp, cp, cp), CabinetRecipe.class,
                r -> r.is(ModItems.CABINET.get()) && CabinetBlockItem.getWood(r).equals(blockId(cp))));
        out.add(new Craft("deepslate brick cabinet", grid(ss, ss, ss, sp, ch, sp, sp, sp, sp), StoneCabinetRecipe.class,
                r -> r.is(ModItems.CABINET.get()) && CabinetBlockItem.getWood(r).equals(blockId(sp))));
        out.add(new Craft("red glass tank", grid(g, g, g, g, ir, g, ir, ir, ir), TankRecipe.class,
                r -> r.is(ModItems.TANK.get()) && r.getCount() == 4 && TankBlockItem.getGlass(r).equals(blockId(g)) && TankBlockItem.getStyle(r) == TankStyle.TEXTURED));
        List<ItemStack> clean = new ArrayList<>(grid(null, null, null, null, null, null, null, null, null));
        clean.set(4, TankBlockItem.of(ModItems.TANK.get(), TankBlockEntity.DEFAULT_GLASS, TankStyle.CLEAN, 1));
        out.add(new Craft("clean tank to textured", clean, TankStyleRecipe.class,
                r -> r.is(ModItems.TANK.get()) && TankBlockItem.getStyle(r) == TankStyle.TEXTURED));
        return out;
    }

    /** A crafting grid that belongs to no crafting menu (like the crafting upgrades and terminals of other mods). */
    private static CraftingContainer container(List<ItemStack> grid) {
        AbstractContainerMenu none = new AbstractContainerMenu(null, -1) {
            @Override
            public ItemStack quickMoveStack(Player player, int index) {
                return ItemStack.EMPTY;
            }

            @Override
            public boolean stillValid(Player player) {
                return true;
            }
        };
        CraftingContainer c = new TransientCraftingContainer(none, 3, 3);
        for (int i = 0; i < 9; i++) c.setItem(i, grid.get(i).copy());
        return c;
    }

    private static void check(GameTestHelper h, Craft c, String grid, Optional<? extends RecipeHolder<?>> found, CraftingInput input) {
        h.assertTrue(found.isPresent(), grid + ": no recipe for the " + c.name());
        h.assertTrue(c.recipe().isInstance(found.get().value()), grid + ": the " + c.name() + " found " + found.get().id());
        ItemStack r = ((CraftingRecipe) found.get().value()).assemble(input);
        h.assertTrue(c.result().test(r), grid + ": the " + c.name() + " made " + r + " " + r.getComponents());
    }

    /** A plain crafting container, the first match and every match (sorted, as Sophisticated's crafting upgrade lists them). */
    @GameTest(template = EMPTY, batch = "bettacraft_craftgrid", timeoutTicks = 60)
    public static void ourRecipesCraftInACraftingGridOfAnotherMod(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        for (Craft c : crafts()) {
            CraftingInput input = container(c.grid()).asCraftInput();
            check(h, c, "getRecipeFor", level.recipeAccess().getRecipeFor(RecipeType.CRAFTING, input, level), input);
            @SuppressWarnings("unchecked") // 1.21.11: no getRecipesFor; every crafting recipe that matches
            List<RecipeHolder<CraftingRecipe>> all = level.recipeAccess().getRecipes().stream()
                    .filter(r -> r.value() instanceof CraftingRecipe cr && cr.matches(input, level)).map(r -> (RecipeHolder<CraftingRecipe>) r).toList();
            check(h, c, "getRecipesFor", all.stream().filter(r -> c.recipe().isInstance(r.value())).findFirst(), input);
            h.assertTrue(all.size() == 1, "getRecipesFor: only our recipe matches the " + c.name() + ": " + all.stream().map(RecipeHolder::id).toList());
            // asked without a level (some mods check recipes that way): the same answer
            h.assertTrue(all.getFirst().value().matches(input, null), "the " + c.name() + " matches without a level");
        }
        h.succeed();
    }

    /** The vanilla crafter: a redstone pulse crafts each recipe into the chest in front of it. */
    @GameTest(template = EMPTY, batch = "bettacraft_craftgrid", timeoutTicks = 200)
    public static void ourRecipesCraftInTheCrafter(GameTestHelper h) {
        List<Craft> crafts = crafts();
        List<BlockPos> chests = new ArrayList<>();
        for (int k = 0; k < crafts.size(); k++) {
            BlockPos crafter = new BlockPos(2 + k * 4, 2, 4), chest = crafter.north(), button = crafter.east();
            h.setBlock(chest, Blocks.CHEST.defaultBlockState());
            h.setBlock(crafter, Blocks.CRAFTER.defaultBlockState().setValue(net.minecraft.world.level.block.state.properties.BlockStateProperties.ORIENTATION, FrontAndTop.NORTH_UP));
            CrafterBlockEntity be = h.getBlockEntity(crafter, CrafterBlockEntity.class);
            for (int i = 0; i < 9; i++) be.setItem(i, crafts.get(k).grid().get(i).copy());
            h.setBlock(button, Blocks.REDSTONE_BLOCK.defaultBlockState());
            chests.add(chest);
        }
        h.succeedWhen(() -> {
            for (int k = 0; k < crafts.size(); k++) {
                ChestBlockEntity chest = h.getBlockEntity(chests.get(k), ChestBlockEntity.class);
                ItemStack r = chest.getItem(0);
                if (r.isEmpty()) throw new GameTestFailure("the crafter has not made the " + crafts.get(k).name() + " yet");
                h.assertTrue(crafts.get(k).result().test(r), "the crafter made " + r + " " + r.getComponents() + " for the " + crafts.get(k).name());
            }
        });
    }

    /**
     * Sophisticated Core's crafting grid ({@code CraftingItemHandler}, the grid of the crafting upgrade of backpacks and storage)
     * and its recipe lookup ({@code RecipeHelper.safeGetRecipesFor}), by reflection (no compile dependency).
     */
    @GameTest(template = EMPTY, batch = "bettacraft_craftgrid", timeoutTicks = 60)
    public static void ourRecipesCraftInSophisticatedCraftingUpgradeGrid(GameTestHelper h) throws Exception {
        if (!TestGuards.needs(h, "sophisticatedcore")) return;
        ServerLevel level = h.getLevel();
        // 1.21.11: Sophisticated's grid takes NeoForge's transfer API (a ResourceHandler of items) and its lookup any RecipeInput
        Class<?> handlerClass = Class.forName("net.neoforged.neoforge.transfer.item.ItemStacksResourceHandler");
        Class<?> gridClass = Class.forName("net.p3pp3rf1y.sophisticatedcore.upgrades.crafting.CraftingItemHandler");
        Constructor<?> make = gridClass.getConstructor(java.util.function.Supplier.class, java.util.function.Consumer.class);
        Method lookup = Class.forName("net.p3pp3rf1y.sophisticatedcore.util.RecipeHelper").getMethod("safeGetRecipesFor",
                RecipeType.class, net.minecraft.world.item.crafting.RecipeInput.class, net.minecraft.world.level.Level.class);
        for (Craft c : crafts()) {
            Object inventory = handlerClass.getConstructor(int.class).newInstance(9);
            java.util.function.Supplier<Object> supply = () -> inventory;
            java.util.function.Consumer<Object> changed = x -> {};
            CraftingContainer grid = (CraftingContainer) make.newInstance(supply, changed);
            for (int i = 0; i < 9; i++) grid.setItem(i, c.grid().get(i).copy());
            CraftingInput input = grid.asCraftInput();
            @SuppressWarnings("unchecked")
            List<RecipeHolder<?>> found = (List<RecipeHolder<?>>) lookup.invoke(null, RecipeType.CRAFTING, input, level);
            check(h, c, "Sophisticated", found.stream().filter(r -> c.recipe().isInstance(r.value())).findFirst(), input);
            h.assertTrue(found.size() == 1, "Sophisticated: only our recipe for the " + c.name() + " (the first one is shown): " + found.stream().map(RecipeHolder::id).toList());
        }
        h.succeed();
    }

    /** Create's mechanical crafter: its recipe grid ({@code RecipeGridHandler.tryToApplyRecipe}), by reflection. */
    @GameTest(template = EMPTY, batch = "bettacraft_craftgrid", timeoutTicks = 60)
    public static void ourRecipesCraftInCreatesMechanicalCrafterGrid(GameTestHelper h) throws Exception {
        if (!TestGuards.needs(h, "create")) return;
        ServerLevel level = h.getLevel();
        Class<?> grouped = Class.forName("com.simibubi.create.content.kinetics.crafter.RecipeGridHandler$GroupedItems");
        Method apply = Class.forName("com.simibubi.create.content.kinetics.crafter.RecipeGridHandler").getMethod("tryToApplyRecipe",
                net.minecraft.world.level.Level.class, grouped);
        Field gridField = grouped.getDeclaredField("grid");
        gridField.setAccessible(true);
        Class<?> pair = Class.forName("org.apache.commons.lang3.tuple.Pair");
        Method pairOf = pair.getMethod("of", Object.class, Object.class);
        for (Craft c : crafts()) {
            if (c.recipe() == TankStyleRecipe.class) continue; // Create takes no shapeless recipe of a single item (no uncrafting)
            Object items = grouped.getConstructor().newInstance();
            Map<Object, ItemStack> map = new HashMap<>();
            for (int i = 0; i < 9; i++) {
                ItemStack s = c.grid().get(i);
                if (!s.isEmpty()) map.put(pairOf.invoke(null, i % 3, 2 - i / 3), s.copy()); // Create's grid: y up (the top row is the highest)
            }
            gridField.set(items, map);
            ItemStack r = (ItemStack) apply.invoke(null, level, items);
            h.assertTrue(r != null && c.result().test(r), "Create's mechanical crafter made " + r + (r == null ? "" : " " + r.getComponents()) + " for the " + c.name());
        }
        h.succeed();
    }
}
