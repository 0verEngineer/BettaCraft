package org.overengineer.bettacraft.datagen;

import net.minecraft.core.Direction;
import net.neoforged.neoforge.client.model.generators.BlockModelBuilder;
import net.neoforged.neoforge.client.model.generators.BlockStateProvider;
import org.overengineer.bettacraft.client.render.CultureJarsRenderer;
import org.overengineer.bettacraft.registry.ModBlocks;

/**
 * M79.6 data: the culture jars on a block. The block state has only a particle model (the jars are drawn by
 * {@link CultureJarsRenderer}); the jar models it loads as extra models: the glass shell ({@code culture_jar_glass}: body and
 * neck) and per kind the content with its lid, unripe and ripe ({@code culture_jar_<kind>[_ripe]}; ripe: fuller). Textures from
 * {@code tools/assetgen/culture_jars.py}. A jar stands in the middle of the block; the renderer moves it to its place.
 */
final class DataGenM796 {
    private DataGenM796() {}

    static void blockStates(BlockStateProvider p) {
        p.simpleBlock(ModBlocks.CULTURE_JARS.get(), p.models().getBuilder("culture_jars").texture("particle", p.modLoc("block/culture_jar_glass")));
        BlockModelBuilder glass = p.models().getBuilder("culture_jar_glass").texture("glass", p.modLoc("block/culture_jar_glass"))
                .texture("particle", p.modLoc("block/culture_jar_glass")).renderType("translucent");
        box(glass, 5.5F, 0, 6F, "#glass", true);
        box(glass, 6.5F, 6F, 7.5F, "#glass", true);
        for (String kind : CultureJarsRenderer.KINDS) {
            boolean insects = kind.equals("cricket") || kind.equals("fruit_fly");
            for (boolean ripe : new boolean[]{false, true}) {
                String name = "culture_jar_" + kind + (ripe ? "_ripe" : "");
                BlockModelBuilder m = p.models().getBuilder(name).texture("content", p.modLoc("block/" + name))
                        .texture("lid", p.modLoc(insects ? "block/culture_jar_cloth" : "block/culture_jar_cork"))
                        .texture("particle", p.modLoc("block/" + name)).renderType("cutout");
                // water cultures: the water (ripe: fuller); insects: the floor and the air with the insects, the whole texture
                box(m, 6F, 0.25F, insects ? 5.75F : ripe ? 5.75F : 4.5F, "#content", insects);
                box(m, 6.25F, 7.25F, 8.5F, "#lid", false);
            }
        }
    }

    /**
     * A square box from {@code lo} to {@code 16 - lo} (x and z) and {@code y0} to {@code y1}; {@code full}: every face maps the whole
     * texture (the glass frame), else the face maps a piece of the texture as big as itself (sides from the bottom of the texture).
     */
    private static void box(BlockModelBuilder m, float lo, float y0, float y1, String tex, boolean full) {
        float hi = 16 - lo, h = y1 - y0;
        m.element().from(lo, y0, lo).to(hi, y1, hi).allFaces((d, f) -> {
            if (full) f.uvs(0, 0, 16, 16);
            else if (d.getAxis().isVertical()) f.uvs(lo, lo, hi, hi);
            else f.uvs(lo, 16 - h, hi, 16);
            f.texture(tex);
        }).end();
    }
}
