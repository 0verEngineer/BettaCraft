package org.overengineer.bettacraft.gametest;

import java.util.List;
import net.minecraft.core.BlockPos;
import org.overengineer.bettacraft.gametest.framework.GameTest;
import org.overengineer.bettacraft.gametest.framework.GameTestFailure;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.overengineer.bettacraft.gametest.framework.GameTestHolder;
import org.overengineer.bettacraft.gametest.framework.PrefixGameTestTemplate;
import org.overengineer.bettacraft.BettaCraft;
import org.overengineer.bettacraft.compat.RecipeTransfer;
import org.overengineer.bettacraft.config.Feature;
import org.overengineer.bettacraft.config.Features;
import org.overengineer.bettacraft.crucible.CrucibleBlockEntity;
import org.overengineer.bettacraft.crucible.CrucibleMenu;
import org.overengineer.bettacraft.food.FoodMakerBlockEntity;
import org.overengineer.bettacraft.food.FoodMakerMenu;
import org.overengineer.bettacraft.platform.crafting.SizedIngredient;
import org.overengineer.bettacraft.registry.ModBlocks;
import org.overengineer.bettacraft.registry.ModRecipes;

/**
 * M80.5 GameTests: the recipe transfer ("+" of JEI, REI, EMI and Fast Craft Book) the server runs for the viewers
 * ({@link RecipeTransfer#transfer}): the food maker's inputs get every ingredient in the recipe's amount (2 dried kelp for the
 * algae wafers) and the machine chooses that recipe; shift fills as many batches as the inventory holds; what lay in the inputs goes
 * back to the inventory; the crucible's fuel stays; a missing ingredient, a recipe of the other machine, a stale menu id and the
 * switch {@code features.compat.recipeTransfer} off change nothing.
 */
@GameTestHolder(BettaCraft.MOD_ID)
@PrefixGameTestTemplate(false)
public final class RecipeTransferGameTests {
    private static final String EMPTY = "empty_32x10x32";
    private static final Identifier WAFER = BettaCraft.id("food_maker/algae_wafer");
    private static final Identifier PELLETS = BettaCraft.id("food_maker/betta_pellets");
    private static final Identifier STEEL = BettaCraft.id("stainless_steel_ingot_from_crucible");

    private RecipeTransferGameTests() {}

    private record Scene(ServerPlayer player, AbstractContainerMenu menu, FoodMakerBlockEntity maker, CrucibleBlockEntity crucible) {}

    private static Scene foodMaker(GameTestHelper h) {
        h.setBlock(new BlockPos(2, 1, 2), ModBlocks.FOOD_MAKER.get().defaultBlockState());
        if (!(h.getLevel().getBlockEntity(h.absolutePos(new BlockPos(2, 1, 2))) instanceof FoodMakerBlockEntity be)) throw new GameTestFailure("no food maker");
        ServerPlayer p = MockPlayers.serverPlayer(h);
        p.getInventory().clearContent();
        p.setPos(h.absoluteVec(new net.minecraft.world.phys.Vec3(2.5, 2, 3.5)));
        AbstractContainerMenu menu = be.createMenu(11, p.getInventory(), p);
        p.containerMenu = menu;
        return new Scene(p, menu, be, null);
    }

    private static Scene crucible(GameTestHelper h) {
        h.setBlock(new BlockPos(2, 1, 2), ModBlocks.CRUCIBLE.get().defaultBlockState());
        if (!(h.getLevel().getBlockEntity(h.absolutePos(new BlockPos(2, 1, 2))) instanceof CrucibleBlockEntity be)) throw new GameTestFailure("no crucible");
        ServerPlayer p = MockPlayers.serverPlayer(h);
        p.getInventory().clearContent();
        p.setPos(h.absoluteVec(new net.minecraft.world.phys.Vec3(2.5, 2, 3.5)));
        AbstractContainerMenu menu = be.createMenu(12, p.getInventory(), p);
        p.containerMenu = menu;
        return new Scene(p, menu, null, be);
    }

    private static List<SizedIngredient> ingredients(GameTestHelper h, Identifier id) {
        var holder = h.getLevel().recipeAccess().byKey(key(id)).orElseThrow(() -> new GameTestFailure("no recipe " + id));
        return RecipeTransfer.ingredients(holder.value());
    }

    private static net.minecraft.resources.ResourceKey<net.minecraft.world.item.crafting.Recipe<?>> key(Identifier id) {
        return net.minecraft.resources.ResourceKey.create(net.minecraft.core.registries.Registries.RECIPE, id);
    }

    /** One item of every ingredient's first choice. */
    private static Item item(SizedIngredient si) {
        return si.getItems()[0].getItem();
    }

    /** Gives the player {@code sets} batches of the recipe (each ingredient split over two stacks, so the transfer must join them). */
    private static void give(ServerPlayer p, List<SizedIngredient> in, int sets) {
        for (SizedIngredient si : in) {
            int n = si.count() * sets;
            int a = n / 2;
            if (a > 0) p.getInventory().add(new ItemStack(item(si), a));
            p.getInventory().add(new ItemStack(item(si), n - a));
        }
    }

    private static int count(ServerPlayer p, Item item) {
        int n = 0;
        for (int i = 0; i < p.getInventory().getContainerSize(); i++) {
            ItemStack s = p.getInventory().getItem(i);
            if (s.is(item)) n += s.getCount();
        }
        return n;
    }

    /** Every input i holds ingredient i in {@code sets} times its amount, the rest is empty. */
    private static void assertFilled(GameTestHelper h, AbstractContainerMenu menu, List<SizedIngredient> in, int sets, String what) {
        for (int i = 0; i < RecipeTransfer.INPUTS; i++) {
            ItemStack s = menu.slots.get(i).getItem();
            if (i < in.size()) {
                h.assertTrue(s.is(item(in.get(i))) && s.getCount() == in.get(i).count() * sets,
                        what + ": input " + i + " holds " + s + ", want " + in.get(i).count() * sets + " " + item(in.get(i)));
            } else {
                h.assertTrue(s.isEmpty(), what + ": input " + i + " should be empty: " + s);
            }
        }
    }

    /** The algae wafers (2 dried kelp, a vegetable, wheat): amounts as in the recipe, the old input back, the recipe chosen. */
    @GameTest(template = EMPTY, batch = "bettacraft_m805", timeoutTicks = 40)
    public static void recipeTransferFillsTheFoodMakerAndChoosesTheRecipe(GameTestHelper h) {
        if (!RecipeTransfer.enabled()) {
            h.succeed(); // the switch is off in this run (the off test covers it)
            return;
        }
        Scene s = foodMaker(h);
        List<SizedIngredient> in = ingredients(h, WAFER);
        h.assertTrue(in.stream().anyMatch(si -> si.count() == 2), "the algae wafer recipe has an ingredient of 2");
        give(s.player(), in, 3);
        s.menu().slots.get(3).set(new ItemStack(Items.COBBLESTONE, 5)); // something already lying in the machine
        s.maker().select(PELLETS); // another product chosen
        h.assertTrue(RecipeTransfer.transfer(s.player(), s.menu().containerId, WAFER, false), "the transfer worked");
        assertFilled(h, s.menu(), in, 1, "one batch");
        h.assertTrue(WAFER.equals(s.maker().selected()), "the food maker chose the algae wafers: " + s.maker().selected());
        h.assertTrue(count(s.player(), Items.COBBLESTONE) == 5, "the cobblestone went back to the inventory");
        for (SizedIngredient si : in) {
            int left = count(s.player(), item(si));
            int inInputs = 0;
            for (int i = 0; i < RecipeTransfer.INPUTS; i++) if (s.menu().slots.get(i).getItem().is(item(si))) inInputs += s.menu().slots.get(i).getItem().getCount();
            int given = 0;
            for (SizedIngredient o : in) if (item(o) == item(si)) given += o.count() * 3;
            h.assertTrue(left + inInputs == given, "no " + item(si) + " lost or made: " + left + " + " + inInputs + " of " + given);
        }
        h.assertTrue(s.maker().current(h.getLevel()) != null, "the food maker has a recipe to make");
        h.assertTrue(s.maker().current(h.getLevel()).result().is(org.overengineer.bettacraft.registry.ModItems.ALGAE_WAFER.get()),
                "it makes algae wafers: " + s.maker().current(h.getLevel()).result());
        // again: the inputs are taken back and filled the same, nothing grows
        h.assertTrue(RecipeTransfer.transfer(s.player(), s.menu().containerId, WAFER, false), "the second transfer worked");
        assertFilled(h, s.menu(), in, 1, "one batch again");
        h.succeed();
    }

    /** Shift (max): as many batches as the inventory holds (3 here), still one ingredient per input. */
    @GameTest(template = EMPTY, batch = "bettacraft_m805", timeoutTicks = 40)
    public static void recipeTransferWithShiftFillsEveryBatch(GameTestHelper h) {
        if (!RecipeTransfer.enabled()) {
            h.succeed();
            return;
        }
        Scene s = foodMaker(h);
        List<SizedIngredient> in = ingredients(h, WAFER);
        give(s.player(), in, 3);
        h.assertTrue(RecipeTransfer.transfer(s.player(), s.menu().containerId, WAFER, true), "the transfer worked");
        assertFilled(h, s.menu(), in, 3, "three batches");
        for (SizedIngredient si : in) h.assertTrue(count(s.player(), item(si)) == 0, "all of " + item(si) + " went in");
        h.succeed();
    }

    /** The crucible: four iron, a coal and a quartz in the inputs, the blaze rod in the fuel slot and the output untouched. */
    @GameTest(template = EMPTY, batch = "bettacraft_m805", timeoutTicks = 40)
    public static void recipeTransferFillsTheCrucibleAndLeavesTheFuel(GameTestHelper h) {
        if (!RecipeTransfer.enabled() || h.getLevel().recipeAccess().byKey(key(STEEL)).isEmpty()) { // stainless steel off: no melt
            h.succeed();
            return;
        }
        Scene s = crucible(h);
        List<SizedIngredient> in = ingredients(h, STEEL);
        give(s.player(), in, 1);
        s.player().getInventory().add(new ItemStack(Items.BLAZE_ROD, 3));
        s.menu().slots.get(CrucibleBlockEntity.FUEL).set(new ItemStack(Items.BLAZE_ROD, 2));
        h.assertTrue(RecipeTransfer.transfer(s.player(), s.menu().containerId, STEEL, false), "the transfer worked");
        assertFilled(h, s.menu(), in, 1, "the crucible");
        ItemStack fuel = s.menu().slots.get(CrucibleBlockEntity.FUEL).getItem();
        h.assertTrue(fuel.is(Items.BLAZE_ROD) && fuel.getCount() == 2, "the fuel stays as it was: " + fuel);
        h.assertTrue(count(s.player(), Items.BLAZE_ROD) == 3, "the blaze rods in the inventory stay there");
        h.assertTrue(s.menu().slots.get(CrucibleBlockEntity.OUTPUT).getItem().isEmpty(), "nothing in the output");
        // a food maker recipe does not go into the crucible
        h.assertTrue(!RecipeTransfer.transfer(s.player(), s.menu().containerId, WAFER, false), "a food maker recipe is refused");
        h.succeed();
    }

    /** One ingredient short, a stale menu id, an item on the cursor, a crucible melt in the food maker: nothing changes. */
    @GameTest(template = EMPTY, batch = "bettacraft_m805", timeoutTicks = 40)
    public static void recipeTransferRefusesAndChangesNothing(GameTestHelper h) {
        if (!RecipeTransfer.enabled()) {
            h.succeed();
            return;
        }
        Scene s = foodMaker(h);
        List<SizedIngredient> in = ingredients(h, WAFER);
        give(s.player(), in, 1);
        Item kelp = in.stream().filter(si -> si.count() == 2).map(RecipeTransferGameTests::item).findFirst().orElseThrow();
        // one dried kelp too few
        for (int i = 0; i < s.player().getInventory().getContainerSize(); i++) {
            if (s.player().getInventory().getItem(i).is(kelp)) {
                s.player().getInventory().getItem(i).shrink(1);
                break;
            }
        }
        s.menu().slots.get(0).set(new ItemStack(Items.WHEAT, 1));
        s.maker().select(PELLETS);
        h.assertTrue(!RecipeTransfer.transfer(s.player(), s.menu().containerId, WAFER, false), "refused with a dried kelp short");
        var plan = RecipeTransfer.check(s.menu(), s.player(), h.getLevel().recipeAccess().byKey(key(WAFER)).orElseThrow().value(), false);
        h.assertTrue(!plan.ok() && plan.missing().size() == 1 && in.get(plan.missing().get(0)).count() == 2, "the check names the dried kelp: " + plan.missing());
        h.assertTrue(s.menu().slots.get(0).getItem().is(Items.WHEAT) && s.menu().slots.get(0).getItem().getCount() == 1, "the input stays");
        h.assertTrue(PELLETS.equals(s.maker().selected()), "the choice stays");
        // enough again, but a stale menu id, the crucible's melt and an item on the cursor
        s.player().getInventory().add(new ItemStack(kelp, 1));
        h.assertTrue(!RecipeTransfer.transfer(s.player(), s.menu().containerId + 1, WAFER, false), "a stale menu id is refused");
        h.assertTrue(!RecipeTransfer.transfer(s.player(), s.menu().containerId, STEEL, false), "a crucible melt is refused");
        h.assertTrue(!RecipeTransfer.transfer(s.player(), s.menu().containerId, BettaCraft.id("food_maker/none"), false), "an unknown recipe is refused");
        s.menu().setCarried(new ItemStack(Items.STICK));
        h.assertTrue(!RecipeTransfer.transfer(s.player(), s.menu().containerId, WAFER, false), "refused with an item on the cursor");
        s.menu().setCarried(ItemStack.EMPTY);
        h.assertTrue(PELLETS.equals(s.maker().selected()), "the choice still stays");
        h.assertTrue(RecipeTransfer.transfer(s.player(), s.menu().containerId, WAFER, false), "with everything there it works");
        h.succeed();
    }

    /** The switch {@code features.compat.recipeTransfer} off: the server refuses the transfer, nothing moves. */
    @GameTest(template = EMPTY, batch = "bettacraft_m805_off", timeoutTicks = 40)
    public static void recipeTransferSwitchOffRefuses(GameTestHelper h) {
        boolean saved = Features.own(Feature.COMPAT_RECIPE_TRANSFER);
        TestGuards.atEnd(h, () -> Features.set(Feature.COMPAT_RECIPE_TRANSFER, saved));
        Features.set(Feature.COMPAT_RECIPE_TRANSFER, false);
        Scene s = foodMaker(h);
        List<SizedIngredient> in = ingredients(h, WAFER);
        give(s.player(), in, 1);
        h.assertTrue(!RecipeTransfer.enabled(), "the switch is off");
        h.assertTrue(!RecipeTransfer.transfer(s.player(), s.menu().containerId, WAFER, false), "refused while off");
        for (int i = 0; i < RecipeTransfer.INPUTS; i++) h.assertTrue(s.menu().slots.get(i).getItem().isEmpty(), "input " + i + " stays empty");
        h.assertTrue(s.maker().selected() == null, "the choice stays automatic");
        h.succeed();
    }

    /** The pure planner: a kind of item the inventory has enough of wins, the amounts fit in one stack. */
    @GameTest(template = EMPTY, batch = "bettacraft_m805", timeoutTicks = 20)
    public static void recipeTransferPlanPicksOneKindPerInput(GameTestHelper h) {
        List<SizedIngredient> in = List.of(SizedIngredient.of(net.minecraft.tags.ItemTags.PLANKS, 3), SizedIngredient.of(Items.STICK, 2));
        // 2 oak + 4 birch: the birch (one kind, enough for 3) is taken, not 2 oak + 1 birch in one slot
        var plan = RecipeTransfer.plan(List.of(new ItemStack(Items.OAK_PLANKS, 2), new ItemStack(Items.BIRCH_PLANKS, 4), new ItemStack(Items.STICK, 64)), in, false);
        h.assertTrue(plan.ok() && plan.fill().get(0).is(Items.BIRCH_PLANKS) && plan.fill().get(0).getCount() == 3, "birch planks: " + plan);
        h.assertTrue(plan.fill().get(1).is(Items.STICK) && plan.fill().get(1).getCount() == 2, "two sticks: " + plan);
        var max = RecipeTransfer.plan(List.of(new ItemStack(Items.OAK_PLANKS, 64), new ItemStack(Items.STICK, 64)), in, true);
        h.assertTrue(max.ok() && max.sets() == 21, "shift: 21 batches of 3 planks fit in a stack: " + max.sets());
        var none = RecipeTransfer.plan(List.of(new ItemStack(Items.OAK_PLANKS, 2), new ItemStack(Items.BIRCH_PLANKS, 2)), in, false);
        h.assertTrue(!none.ok() && none.missing().equals(List.of(0, 1)), "both missing: " + none.missing());
        h.succeed();
    }
}
