package org.overengineer.bettacraft.datagen;

import java.util.function.Function;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.neoforged.neoforge.client.model.generators.BlockStateProvider;
import net.neoforged.neoforge.client.model.generators.ConfiguredModel;
import net.neoforged.neoforge.client.model.generators.ItemModelProvider;
import net.neoforged.neoforge.client.model.generators.ModelFile;
import org.overengineer.bettacraft.platform.Tags;
import org.overengineer.bettacraft.pond.plants.PondPlant;
import org.overengineer.bettacraft.pond.plants.PondPlantBlock;
import org.overengineer.bettacraft.pond.plants.PondTallPlantBlock;
import org.overengineer.bettacraft.registry.ModBlocks;
import org.overengineer.bettacraft.registry.ModTags;

/**
 * M71 part C data: the models of the pond plants (cross models of the coloured textures of {@code tools/assetgen/pond_plants.py}
 * per age: young, grown, flowering; the floating ones a pad on the water with the flower on it), their item models, the soil
 * they root in and the tag of the plants a pond counts ({@code #bettacraft:pond_plants}: ours, the vanilla water plants, the
 * wild aquarium plants and corals).
 */
final class DataGenM71Plants {
    private DataGenM71Plants() {}

    static void blockStates(BlockStateProvider p) {
        for (var e : ModBlocks.POND_PLANTS.entrySet()) {
            PondPlant pp = e.getKey();
            Block block = e.getValue().get();
            String id = "pond_" + pp.id();
            switch (pp.form()) {
                case FLOATING -> {
                    String pad = "block/" + id + "_pad";
                    ModelFile young = p.models().withExistingParent(id + "_young", p.modLoc("block/template_pond_pad_young")).texture("pad", p.modLoc(pad));
                    ModelFile grown = p.models().withExistingParent(id, p.modLoc("block/template_pond_pad")).texture("pad", p.modLoc(pad));
                    ModelFile flower = p.models().withExistingParent(id + "_flowering", p.modLoc("block/template_pond_pad_flower")).texture("pad", p.modLoc(pad))
                            .texture("flower", p.modLoc("block/" + id + "_flower"));
                    p.getVariantBuilder(block).forAllStates(s -> {
                        int age = s.getValue(PondPlantBlock.AGE);
                        ModelFile m = age == 0 ? young : age == 1 ? grown : flower;
                        return new ConfiguredModel[]{new ConfiguredModel(m), new ConfiguredModel(m, 0, 90, false), new ConfiguredModel(m, 0, 180, false),
                                new ConfiguredModel(m, 0, 270, false)};
                    });
                }
                case TALL -> {
                    ModelFile young = cross(p, id + "_young", id + "_young");
                    ModelFile bottom = cross(p, id + "_bottom", id + "_bottom");
                    ModelFile top = cross(p, id + "_top", id + "_top");
                    ModelFile topFlower = pp.flowers() ? cross(p, id + "_top_flower", id + "_top_flower") : top;
                    ModelFile empty = p.models().withExistingParent(id + "_top_young", p.modLoc("block/template_pond_empty"))
                            .texture("particle", p.modLoc("block/" + id + "_young"));
                    p.getVariantBuilder(block).forAllStatesExcept(s -> {
                        int age = s.getValue(PondPlantBlock.AGE);
                        boolean upper = s.getValue(PondTallPlantBlock.HALF) == DoubleBlockHalf.UPPER;
                        ModelFile m = upper ? age == 0 ? empty : age == 1 ? top : topFlower : age == 0 ? young : bottom;
                        return new ConfiguredModel[]{new ConfiguredModel(m)};
                    }, PondTallPlantBlock.WATERLOGGED);
                }
                default -> {
                    ModelFile young = cross(p, id + "_young", id + "_young");
                    ModelFile grown = cross(p, id, id);
                    ModelFile flower = pp.flowers() ? cross(p, id + "_flower", id + "_flower") : grown;
                    p.getVariantBuilder(block).forAllStatesExcept(s -> {
                        int age = s.getValue(PondPlantBlock.AGE);
                        return new ConfiguredModel[]{new ConfiguredModel(age == 0 ? young : age == 1 ? grown : flower)};
                    }, org.overengineer.bettacraft.pond.plants.PondLowPlantBlock.WATERLOGGED);
                }
            }
        }
    }

    private static ModelFile cross(BlockStateProvider p, String name, String tex) {
        return p.models().withExistingParent(name, p.modLoc("block/template_pond_cross")).texture("cross", p.modLoc("block/" + tex));
    }

    /** The item: its icon (the flowering top of a tall plant, the pad with the flower from above, the flowering plant). */
    static void itemModels(ItemModelProvider p) {
        for (PondPlant pp : PondPlant.values()) p.withExistingParent(pp.id(), p.mcLoc("item/generated")).texture("layer0", p.modLoc("item/" + pp.id()));
    }

    static void blockTags(Function<TagKey<Block>, net.minecraft.data.tags.IntrinsicHolderTagsProvider.IntrinsicTagAppender<Block>> tag) {
        tag.apply(ModTags.POND_PLANT_SOIL).addTag(ModTags.PLANT_SUBSTRATE).addTag(BlockTags.DIRT).addTag(BlockTags.SAND).addTag(Tags.Blocks.GRAVELS)
                .add(Blocks.GRAVEL, Blocks.CLAY, Blocks.MUD, Blocks.MUDDY_MANGROVE_ROOTS, Blocks.PACKED_MUD);
        var pond = tag.apply(ModTags.POND_PLANTS);
        for (var b : ModBlocks.POND_PLANTS.values()) pond.add(b.get());
        pond.add(Blocks.LILY_PAD, Blocks.SEAGRASS, Blocks.TALL_SEAGRASS, Blocks.KELP, Blocks.KELP_PLANT, Blocks.SEA_PICKLE);
        for (var b : ModBlocks.WILD_PLANTS.values()) pond.add(b.get());
        pond.add(ModBlocks.WILD_FLOATING_PLANT.get());
        for (var b : ModBlocks.WILD_CORALS.values()) pond.add(b.get());
        var sword = tag.apply(BlockTags.SWORD_EFFICIENT);
        for (var b : ModBlocks.POND_PLANTS.values()) sword.add(b.get());
    }
}
