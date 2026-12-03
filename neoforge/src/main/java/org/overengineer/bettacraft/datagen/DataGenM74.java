package org.overengineer.bettacraft.datagen;

import java.util.List;
import java.util.function.Function;
import net.minecraft.core.Direction;
import net.minecraft.data.recipes.RecipeCategory;
import net.minecraft.data.recipes.RecipeOutput;
import net.minecraft.data.recipes.ShapedRecipeBuilder;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import org.overengineer.bettacraft.datagen.model.BlockModelBuilder;
import org.overengineer.bettacraft.datagen.model.BlockStateProvider;
import org.overengineer.bettacraft.datagen.model.ConfiguredModel;
import org.overengineer.bettacraft.datagen.model.ItemModelProvider;
import org.overengineer.bettacraft.datagen.model.ModelFile;
import org.overengineer.bettacraft.BettaCraft;
import org.overengineer.bettacraft.pond.feature.WaterFeatureBlock;
import org.overengineer.bettacraft.registry.ModBlocks;
import org.overengineer.bettacraft.registry.ModItems;

/**
 * M74 data: the water features of a pond (the spout, the waterfall stone, the garden fountain): element models in the boxes of
 * their shapes ({@link WaterFeatureBlock}), block states turned by their facing, item models, recipes, pickaxe; each drops itself.
 */
final class DataGenM74 {
    private DataGenM74() {}

    static List<Block> blocks() {
        return List.of(ModBlocks.WATER_SPOUT.get(), ModBlocks.WATERFALL_STONE.get(), ModBlocks.GARDEN_FOUNTAIN.get());
    }

    private static void box(BlockModelBuilder m, float x0, float y0, float z0, float x1, float y1, float z1, String side, String top, String front) {
        m.element().from(x0, y0, z0).to(x1, y1, z1).allFaces((d, f) -> {
            String tex = d == Direction.NORTH ? front : d.getAxis() == Direction.Axis.Y ? top : side;
            f.texture(tex);
            // the texture of each face from its place in the block (no stretching)
            switch (d) {
                case NORTH, SOUTH -> f.uvs(x0, 16 - y1, x1, 16 - y0);
                case EAST, WEST -> f.uvs(z0, 16 - y1, z1, 16 - y0);
                default -> f.uvs(x0, z0, x1, z1);
            }
        }).end();
    }

    static void blockStates(BlockStateProvider p) {
        BlockModelBuilder spout = p.models().getBuilder("water_spout").parent(p.models().getExistingFile(p.mcLoc("block/block")))
                .texture("side", p.modLoc("block/water_spout_side")).texture("front", p.modLoc("block/water_spout_front"))
                .texture("nozzle", p.modLoc("block/water_spout_nozzle")).texture("particle", p.modLoc("block/water_spout_side"));
        box(spout, 3, 2, 10, 13, 14, 16, "#side", "#side", "#side");
        box(spout, 4, 3, 4, 12, 12, 10, "#side", "#side", "#front");
        box(spout, 6, 5, 1, 10, 9, 4, "#nozzle", "#nozzle", "#nozzle");
        BlockModelBuilder fall = p.models().getBuilder("waterfall_stone").parent(p.models().getExistingFile(p.mcLoc("block/block")))
                .texture("side", p.modLoc("block/waterfall_stone_side")).texture("top", p.modLoc("block/waterfall_stone_top"))
                .texture("particle", p.modLoc("block/waterfall_stone_side"));
        box(fall, 0, 0, 0, 16, 10, 16, "#side", "#top", "#side");
        box(fall, 0, 10, 11, 16, 14, 16, "#side", "#side", "#side");
        box(fall, 0, 10, 0, 2, 13, 11, "#side", "#side", "#side");
        box(fall, 14, 10, 0, 16, 13, 11, "#side", "#side", "#side");
        // M74: the notched stone of a cascade (another stone feeds it from behind): the back rim cut down to the channel floor
        BlockModelBuilder notched = p.models().getBuilder("waterfall_stone_notched").parent(p.models().getExistingFile(p.mcLoc("block/block")))
                .texture("side", p.modLoc("block/waterfall_stone_side")).texture("top", p.modLoc("block/waterfall_stone_top"))
                .texture("particle", p.modLoc("block/waterfall_stone_side"));
        box(notched, 0, 0, 0, 16, 10, 16, "#side", "#top", "#side");
        box(notched, 0, 10, 11, 3, 14, 16, "#side", "#side", "#side");
        box(notched, 13, 10, 11, 16, 14, 16, "#side", "#side", "#side");
        box(notched, 0, 10, 0, 2, 13, 11, "#side", "#side", "#side");
        box(notched, 14, 10, 0, 16, 13, 11, "#side", "#side", "#side");
        BlockModelBuilder fountain = p.models().getBuilder("garden_fountain").parent(p.models().getExistingFile(p.mcLoc("block/block")))
                .texture("side", p.modLoc("block/garden_fountain_side")).texture("top", p.modLoc("block/garden_fountain_top"))
                .texture("nozzle", p.modLoc("block/garden_fountain_nozzle")).texture("particle", p.modLoc("block/garden_fountain_side"));
        box(fountain, 2, 0, 2, 14, 4, 14, "#side", "#top", "#side");
        box(fountain, 6, 4, 6, 10, 11, 10, "#side", "#side", "#side");
        box(fountain, 7, 11, 7, 9, 13, 9, "#nozzle", "#nozzle", "#nozzle");
        for (var e : List.of(java.util.Map.entry(ModBlocks.WATER_SPOUT.get(), (ModelFile) spout), java.util.Map.entry(ModBlocks.WATERFALL_STONE.get(), (ModelFile) fall),
                java.util.Map.entry(ModBlocks.GARDEN_FOUNTAIN.get(), (ModelFile) fountain))) {
            boolean turn = e.getKey() != ModBlocks.GARDEN_FOUNTAIN.get();
            p.getVariantBuilder(e.getKey()).forAllStatesExcept(s -> {
                Direction f = s.getValue(WaterFeatureBlock.FACING);
                ModelFile m = s.getValue(WaterFeatureBlock.NOTCH) && e.getKey() == ModBlocks.WATERFALL_STONE.get() ? notched : e.getValue();
                return ConfiguredModel.builder().modelFile(m).rotationY(turn ? ((int) f.toYRot() + 180) % 360 : 0).build();
            }, WaterFeatureBlock.WATERLOGGED);
        }
    }

    static void itemModels(ItemModelProvider p) {
        for (String n : List.of("water_spout", "waterfall_stone", "garden_fountain")) p.withExistingParent(n, p.modLoc("block/" + n));
    }

    /** Stone and a glass pipe; the spout and the fountain with a copper nozzle. */
    static void recipes(RecipeOutput out, net.minecraft.advancements.Criterion<?> hasPump) {
        ShapedRecipeBuilder.shaped(RecipeCompat.items(), RecipeCategory.DECORATIONS, ModItems.WATER_SPOUT.get(), 2)
                .pattern("SSS").pattern("CPS").pattern("SSS")
                .define('S', Items.MOSSY_STONE_BRICKS).define('C', Items.COPPER_INGOT).define('P', ModItems.GLASS_PIPE.get())
                .unlockedBy("has_pond_pump", hasPump).save(out, RecipeCompat.key(BettaCraft.id("water_spout")));
        ShapedRecipeBuilder.shaped(RecipeCompat.items(), RecipeCategory.DECORATIONS, ModItems.WATERFALL_STONE.get(), 3)
                .pattern("S S").pattern("SPS").pattern("SSS")
                .define('S', Items.SMOOTH_STONE).define('P', ModItems.GLASS_PIPE.get())
                .unlockedBy("has_pond_pump", hasPump).save(out, RecipeCompat.key(BettaCraft.id("waterfall_stone")));
        ShapedRecipeBuilder.shaped(RecipeCompat.items(), RecipeCategory.DECORATIONS, ModItems.GARDEN_FOUNTAIN.get())
                .pattern(" C ").pattern(" P ").pattern("SSS")
                .define('S', Items.SANDSTONE_SLAB).define('C', Items.COPPER_INGOT).define('P', ModItems.GLASS_PIPE.get())
                .unlockedBy("has_pond_pump", hasPump).save(out, RecipeCompat.key(BettaCraft.id("garden_fountain")));
    }

    static void blockTags(Function<TagKey<Block>, net.minecraft.data.tags.TagAppender<Block, Block>> tag) {
        tag.apply(BlockTags.MINEABLE_WITH_PICKAXE).add(ModBlocks.WATER_SPOUT.get(), ModBlocks.WATERFALL_STONE.get(), ModBlocks.GARDEN_FOUNTAIN.get());
    }
}
