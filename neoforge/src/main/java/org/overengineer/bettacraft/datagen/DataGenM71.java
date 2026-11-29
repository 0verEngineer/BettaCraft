package org.overengineer.bettacraft.datagen;

import java.util.function.Function;
import net.minecraft.core.Direction;
import net.minecraft.data.recipes.RecipeCategory;
import net.minecraft.data.recipes.RecipeOutput;
import net.minecraft.data.recipes.ShapedRecipeBuilder;
import net.minecraft.tags.BiomeTags;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.Block;
import org.overengineer.bettacraft.datagen.model.BlockStateProvider;
import org.overengineer.bettacraft.datagen.model.ConfiguredModel;
import org.overengineer.bettacraft.datagen.model.ItemModelProvider;
import org.overengineer.bettacraft.datagen.model.ModelFile;
import org.overengineer.bettacraft.BettaCraft;
import org.overengineer.bettacraft.pond.PondPumpBlock;
import org.overengineer.bettacraft.registry.ModBlocks;
import org.overengineer.bettacraft.registry.ModItems;
import org.overengineer.bettacraft.registry.ModTags;

/**
 * M71 data (part A, the pond core): the pond pump (block state, models, item model, recipe, pickaxe) and the biome tag
 * {@code #bettacraft:open_waters} (oceans, rivers, beaches: water connected to them is no pond).
 */
final class DataGenM71 {
    private DataGenM71() {}

    static void blockStates(BlockStateProvider p) {
        ModelFile[] m = new ModelFile[2];
        for (int i = 0; i < 2; i++) {
            String name = i == 0 ? "pond_pump" : "pond_pump_active";
            m[i] = p.models().cube(name, p.modLoc("block/pond_pump_bottom"), p.modLoc("block/pond_pump_top"),
                            p.modLoc(i == 0 ? "block/pond_pump_front" : "block/pond_pump_front_active"), p.modLoc("block/pond_pump_side"),
                            p.modLoc("block/pond_pump_side"), p.modLoc("block/pond_pump_side"))
                    .texture("particle", p.modLoc("block/pond_pump_side"));
        }
        p.getVariantBuilder(ModBlocks.POND_PUMP.get()).forAllStates(s -> {
            Direction f = s.getValue(PondPumpBlock.FACING);
            return ConfiguredModel.builder().modelFile(m[s.getValue(PondPumpBlock.ACTIVE) ? 1 : 0]).rotationY(((int) f.toYRot() + 180) % 360).build();
        });
    }

    static void itemModels(ItemModelProvider p) {
        p.withExistingParent("pond_pump", p.modLoc("block/pond_pump"));
    }

    static void recipes(RecipeOutput out, net.minecraft.advancements.Criterion<?> hasPump) {
        ShapedRecipeBuilder.shaped(RecipeCompat.items(), RecipeCategory.MISC, ModItems.POND_PUMP.get())
                .pattern(" G ").pattern("KPK").pattern(" S ")
                .define('G', ModItems.GLASS_PIPE.get()).define('K', Items.KELP).define('P', ModItems.WATER_PUMP.get())
                .define('S', ModTags.STAINLESS_STEEL_INGOTS)
                .unlockedBy("has_water_pump", hasPump).save(out, RecipeCompat.key(BettaCraft.id("pond_pump")));
    }

    static void blockTags(Function<TagKey<Block>, net.minecraft.data.tags.TagAppender<Block, Block>> tag) {
        tag.apply(BlockTags.MINEABLE_WITH_PICKAXE).add(ModBlocks.POND_PUMP.get());
    }

    static void biomeTags(Function<TagKey<Biome>, net.minecraft.data.tags.TagAppender<net.minecraft.resources.ResourceKey<Biome>, Biome>> tag) {
        tag.apply(ModTags.OPEN_WATERS).addTag(BiomeTags.IS_OCEAN).addTag(BiomeTags.IS_DEEP_OCEAN).addTag(BiomeTags.IS_RIVER).addTag(BiomeTags.IS_BEACH);
    }
}
