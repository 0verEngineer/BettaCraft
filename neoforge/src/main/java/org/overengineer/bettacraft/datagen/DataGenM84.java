package org.overengineer.bettacraft.datagen;

import java.util.List;
import java.util.function.Function;
import net.minecraft.core.Direction;
import net.minecraft.data.recipes.RecipeCategory;
import net.minecraft.data.recipes.RecipeOutput;
import net.minecraft.data.recipes.ShapedRecipeBuilder;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.ItemTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.neoforged.neoforge.client.model.generators.BlockModelBuilder;
import net.neoforged.neoforge.client.model.generators.BlockStateProvider;
import net.neoforged.neoforge.client.model.generators.ItemModelProvider;
import net.neoforged.neoforge.client.model.generators.MultiPartBlockStateBuilder;
import net.neoforged.neoforge.common.Tags;
import org.overengineer.bettacraft.BettaCraft;
import org.overengineer.bettacraft.food.FoodBenchBlock;
import org.overengineer.bettacraft.registry.ModBlocks;
import org.overengineer.bettacraft.registry.ModItems;

/**
 * M84 (F2): the food bench: a table whose top runs through when benches stand side by side (multipart: the top, a leg at every
 * outer corner, an apron on every open side), its item, recipe and tags. Textures from {@code tools/assetgen/food_bench.py}.
 */
final class DataGenM84 {
    private DataGenM84() {}

    static List<Block> blocks() {
        return List.of(ModBlocks.FOOD_BENCH.get());
    }

    /** M84.1 (F1): the top texture of a bench block alone (no neighbours). */
    static final String ALONE = "0000_0000";

    private static BlockModelBuilder model(BlockStateProvider p, String name) {
        return model(p, name, ALONE);
    }

    private static BlockModelBuilder model(BlockStateProvider p, String name, String top) {
        return p.models().getBuilder(name).parent(p.models().getExistingFile(p.mcLoc("block/block")))
                .texture("top", p.modLoc("block/food_bench_top_" + top)).texture("board", p.modLoc("block/food_bench_board"))
                .texture("side", p.modLoc("block/food_bench_side")).texture("particle", p.modLoc("block/food_bench_side")).renderType("cutout");
    }

    private static void box(BlockModelBuilder m, float x0, float y0, float z0, float x1, float y1, float z1) {
        box(m, x0, y0, z0, x1, y1, z1, false);
    }

    /** {@code wood}: every face in the side's wood (the shelf; the top's mat only on the table top). */
    private static void box(BlockModelBuilder m, float x0, float y0, float z0, float x1, float y1, float z1, boolean wood) {
        m.element().from(x0, y0, z0).to(x1, y1, z1).allFaces((d, f) -> {
            f.texture(wood || d.getAxis() != Direction.Axis.Y ? "#side" : d == Direction.UP ? "#top" : "#board");
            // the faces cut out of the textures where the box is (so the wood grain lines up)
            switch (d) {
                case UP, DOWN -> f.uvs(x0, z0, x1, z1);
                case NORTH, SOUTH -> f.uvs(x0, 16 - y1, x1, 16 - y0);
                default -> f.uvs(z0, 16 - y1, z1, 16 - y0);
            }
        }).end();
    }

    static void blockStates(BlockStateProvider p) {
        MultiPartBlockStateBuilder mp = p.getMultipartBuilder(ModBlocks.FOOD_BENCH.get());
        Direction[] order = {Direction.NORTH, Direction.EAST, Direction.SOUTH, Direction.WEST};
        // M84.1 (F1): the top with the green mat joined to the neighbours: one model per way of neighbours (four sides; a corner
        // counts only where both of its sides are benches), the textures from tools/assetgen/food_bench.py
        for (int m = 0; m < 16; m++) {
            List<Integer> corners = new java.util.ArrayList<>();
            for (int i = 0; i < 4; i++) if ((m >> i & 1) != 0 && (m >> ((i + 1) % 4) & 1) != 0) corners.add(i);
            for (int cm = 0; cm < 1 << corners.size(); cm++) {
                StringBuilder sides = new StringBuilder(), cs = new StringBuilder();
                boolean[] c = new boolean[4];
                for (int j = 0; j < corners.size(); j++) c[corners.get(j)] = (cm >> j & 1) != 0;
                for (int i = 0; i < 4; i++) {
                    sides.append((m >> i & 1) != 0 ? '1' : '0');
                    cs.append(c[i] ? '1' : '0');
                }
                String name = sides + "_" + cs;
                BlockModelBuilder top = model(p, "food_bench_top_" + name, name);
                box(top, 0, 13, 0, 16, 16, 16);
                var part = mp.part().modelFile(top).addModel();
                for (int i = 0; i < 4; i++) part.condition(FoodBenchBlock.side(order[i]), (m >> i & 1) != 0);
                for (int i : corners) part.condition(FoodBenchBlock.corner(order[i]), c[i]);
                part.end();
            }
        }
        // a leg at the north-west corner (turned for the others)
        BlockModelBuilder leg = model(p, "food_bench_leg");
        box(leg, 1, 0, 1, 3, 13, 3);
        // an apron under the top on the north side (turned for the others)
        BlockModelBuilder apron = model(p, "food_bench_apron");
        box(apron, 0, 10, 0, 16, 13, 1);
        // M84.1 (F1): the shelf board low between the legs runs on into every neighbour: its middle, a strip to each side that has a
        // bench and the corner square where both sides of a corner have one (the north strip and north-east corner turned for the others)
        BlockModelBuilder shelf = model(p, "food_bench_shelf");
        box(shelf, 1.5F, 3, 1.5F, 14.5F, 4, 14.5F, true);
        BlockModelBuilder shelfSide = model(p, "food_bench_shelf_side");
        box(shelfSide, 1.5F, 3, 0, 14.5F, 4, 1.5F, true);
        BlockModelBuilder shelfCorner = model(p, "food_bench_shelf_corner");
        box(shelfCorner, 14.5F, 3, 0, 16, 4, 1.5F, true);
        mp.part().modelFile(shelf).addModel().end();
        for (int i = 0; i < 4; i++) {
            Direction a = order[i], b = order[(i + 3) % 4], next = order[(i + 1) % 4]; // the corner between a and the side before it (NW for north)
            int rot = i * 90;
            mp.part().modelFile(leg).rotationY(rot).addModel().condition(FoodBenchBlock.side(a), false).condition(FoodBenchBlock.side(b), false).end();
            mp.part().modelFile(apron).rotationY(rot).addModel().condition(FoodBenchBlock.side(a), false).end();
            mp.part().modelFile(shelfSide).rotationY(rot).addModel().condition(FoodBenchBlock.side(a), true).end();
            mp.part().modelFile(shelfCorner).rotationY(rot).addModel().condition(FoodBenchBlock.side(a), true).condition(FoodBenchBlock.side(next), true).end();
        }
        // the inventory: the whole table alone
        BlockModelBuilder inv = model(p, "food_bench_inventory");
        box(inv, 0, 13, 0, 16, 16, 16);
        box(inv, 1.5F, 3, 1.5F, 14.5F, 4, 14.5F, true);
        box(inv, 1, 0, 1, 3, 13, 3);
        box(inv, 13, 0, 1, 15, 13, 3);
        box(inv, 13, 0, 13, 15, 13, 15);
        box(inv, 1, 0, 13, 3, 13, 15);
        box(inv, 0, 10, 0, 16, 13, 1);
        box(inv, 0, 10, 15, 16, 13, 16);
        box(inv, 0, 10, 0, 1, 13, 16);
        box(inv, 15, 10, 0, 16, 13, 16);
    }

    static void itemModels(ItemModelProvider p) {
        p.withExistingParent("food_bench", p.modLoc("block/food_bench_inventory"));
    }

    static void recipes(RecipeOutput out, net.minecraft.advancements.Criterion<?> has) {
        ShapedRecipeBuilder.shaped(RecipeCategory.DECORATIONS, ModItems.FOOD_BENCH.get(), 2)
                .pattern("PPP").pattern("SBS").pattern("S S")
                .define('P', ItemTags.WOODEN_SLABS).define('S', Tags.Items.RODS_WOODEN).define('B', Items.GLASS_BOTTLE)
                .unlockedBy("has_larva_tub", has).save(out, BettaCraft.id("food_bench"));
    }

    static void blockTags(Function<TagKey<Block>, net.minecraft.data.tags.IntrinsicHolderTagsProvider.IntrinsicTagAppender<Block>> tag) {
        tag.apply(BlockTags.MINEABLE_WITH_AXE).add(ModBlocks.FOOD_BENCH.get());
    }
}
