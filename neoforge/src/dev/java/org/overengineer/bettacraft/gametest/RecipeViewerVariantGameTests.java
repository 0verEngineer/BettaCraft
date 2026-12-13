package org.overengineer.bettacraft.gametest;

import java.util.HashSet;
import java.util.Set;
import net.minecraft.core.registries.BuiltInRegistries;
import org.overengineer.bettacraft.gametest.framework.GameTest;
import org.overengineer.bettacraft.gametest.framework.GameTestFailure;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.RecipeType;
import org.overengineer.bettacraft.gametest.framework.GameTestHolder;
import org.overengineer.bettacraft.gametest.framework.PrefixGameTestTemplate;
import org.overengineer.bettacraft.crafting.RecipeCompat;
import org.overengineer.bettacraft.BettaCraft;
import org.overengineer.bettacraft.compat.RecipeViewerSubtypes;
import org.overengineer.bettacraft.compat.RecipeViewerVariants;
import org.overengineer.bettacraft.equipment.CabinetBlockItem;
import org.overengineer.bettacraft.equipment.CabinetRecipe;
import org.overengineer.bettacraft.tank.TankBlockItem;
import org.overengineer.bettacraft.tank.TankRecipe;

/**
 * M80: the recipe viewers' display recipes (JEI, REI and EMI share them): one crafting recipe per planks of the wooden cabinet
 * with the slab of that wood, one per glass of the tank, one per stone of the stone cabinet; each one crafts with the real
 * recipe into exactly the cabinet or tank it shows.
 */
@GameTestHolder(BettaCraft.MOD_ID)
@PrefixGameTestTemplate(false)
public final class RecipeViewerVariantGameTests {
    private RecipeViewerVariantGameTests() {}

    private static void check(boolean ok, String what) {
        if (!ok) throw new GameTestFailure(what);
    }

    @GameTest(template = "empty_32x10x32", timeoutTicks = 100)
    public static void oneDisplayRecipePerMaterialThatCrafts(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        var rm = level.recipeAccess();
        var displays = RecipeViewerVariants.displayRecipes(rm, level.registryAccess());
        int cabinets = 0, tanks = 0, stones = 0;
        Set<String> outputs = new HashSet<>();
        for (var d : displays) {
            var shaped = (net.minecraft.world.item.crafting.ShapedRecipe) d.value();
            ItemStack out = shaped.assemble(CraftingInput.EMPTY, level.registryAccess());
            check(outputs.add(out.getItem() + "|" + RecipeViewerSubtypes.key(out)), "two display recipes make " + out + " " + RecipeViewerSubtypes.key(out));
            // the shown grid, one stack per slot, crafts with the real recipe into the shown result
            java.util.List<ItemStack> grid = new java.util.ArrayList<>();
            for (var in : shaped.getIngredients()) grid.add(in.isEmpty() ? ItemStack.EMPTY : RecipeCompat.stacks(in).getFirst().copy());
            CraftingInput input = CraftingInput.of(3, 3, grid);
            var real = rm.getRecipeFor(RecipeType.CRAFTING, input, level);
            check(real.isPresent() && RecipeViewerVariants.hasVariants(real.get().value()), "the grid of " + d.id() + " is no recipe of ours");
            ItemStack made = real.get().value().assemble(input, level.registryAccess());
            check(ItemStack.isSameItemSameComponents(made.copyWithCount(1), out.copyWithCount(1)) && made.getCount() == out.getCount(),
                    d.id() + " shows " + out + " " + out.getComponents() + " but makes " + made + " " + made.getComponents());
            if (real.get().value() instanceof CabinetRecipe) {
                cabinets++;
                Identifier wood = CabinetBlockItem.getWood(out);
                ItemStack slab = RecipeCompat.stacks(shaped.getIngredients().get(0)).getFirst();
                // vanilla wood: the slab of the same wood (oak_planks -> oak_slab, bamboo_planks -> bamboo_slab)
                if (wood.getNamespace().equals("minecraft")) {
                    String want = wood.getPath().replace("_planks", "_slab");
                    check(RecipeCompat.stacks(shaped.getIngredients().get(0)).size() == 1 && BuiltInRegistries.ITEM.getKey(slab.getItem()).getPath().equals(want),
                            d.id() + ": the slab of " + wood + " is " + BuiltInRegistries.ITEM.getKey(slab.getItem()) + " (want " + want + ")");
                }
                check(slab.is(ItemTags.WOODEN_SLABS), d.id() + ": the slab is no wooden slab");
            } else if (real.get().value() instanceof TankRecipe) {
                tanks++;
                check(!TankBlockItem.getGlass(out).equals(Identifier.withDefaultNamespace("air")), "a tank without glass");
            } else {
                stones++;
            }
        }
        long planks = BuiltInRegistries.ITEM.stream().filter(i -> i instanceof net.minecraft.world.item.BlockItem && new ItemStack(i).is(ItemTags.PLANKS)).count();
        check(cabinets == planks, cabinets + " wooden cabinet recipes for " + planks + " planks");
        check(tanks >= 17, tanks + " tank recipes (glass, tinted and 16 stained glass at least)");
        check(stones >= 20, stones + " stone cabinet recipes");
        h.succeed();
    }
}
