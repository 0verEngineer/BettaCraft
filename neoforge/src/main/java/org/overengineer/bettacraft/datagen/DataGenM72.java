package org.overengineer.bettacraft.datagen;

import java.util.List;
import java.util.function.Function;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.block.Block;
import net.neoforged.neoforge.client.model.generators.BlockStateProvider;
import net.neoforged.neoforge.client.model.generators.ConfiguredModel;
import net.neoforged.neoforge.client.model.generators.ItemModelProvider;
import net.neoforged.neoforge.client.model.generators.ModelFile;
import org.overengineer.bettacraft.filter.FilterPartBlock;
import org.overengineer.bettacraft.registry.ModBlocks;

/**
 * M72 data (point 10): the pond heater and the pond cooler, segment blocks of the multiblock filter (block states, models, item
 * models, pickaxe; each drops itself). Their recipes are in {@link ModDataGen}.
 */
final class DataGenM72 {
    private DataGenM72() {}

    /** The new blocks (each drops itself). */
    static List<Block> blocks() {
        return List.of(ModBlocks.POND_HEATER.get(), ModBlocks.POND_COOLER.get());
    }

    static void blockStates(BlockStateProvider p) {
        for (String n : List.of("pond_heater", "pond_cooler")) {
            Block b = n.equals("pond_heater") ? ModBlocks.POND_HEATER.get() : ModBlocks.POND_COOLER.get();
            ModelFile m = p.models().cubeColumn(n, p.modLoc("block/" + n + "_side"), p.modLoc("block/" + n + "_top"));
            p.getVariantBuilder(b).forAllStatesExcept(s -> ConfiguredModel.builder().modelFile(m).build(),
                    FilterPartBlock.FACING, FilterPartBlock.MEDIUM, FilterPartBlock.ACTIVE);
        }
    }

    static void itemModels(ItemModelProvider p) {
        p.withExistingParent("pond_heater", p.modLoc("block/pond_heater"));
        p.withExistingParent("pond_cooler", p.modLoc("block/pond_cooler"));
    }

    static void blockTags(Function<TagKey<Block>, net.minecraft.data.tags.IntrinsicHolderTagsProvider.IntrinsicTagAppender<Block>> tag) {
        tag.apply(BlockTags.MINEABLE_WITH_PICKAXE).add(ModBlocks.POND_HEATER.get(), ModBlocks.POND_COOLER.get());
    }
}
