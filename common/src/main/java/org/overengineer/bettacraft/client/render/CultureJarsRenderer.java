package org.overengineer.bettacraft.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import java.util.ArrayList;
import java.util.List;
import org.overengineer.bettacraft.client.render.MultiBufferSource;
import net.minecraft.client.renderer.Sheets;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.renderer.block.dispatch.BlockStateModel;
import net.minecraft.resources.Identifier;
import org.overengineer.bettacraft.BettaCraft;
import org.overengineer.bettacraft.food.CultureJarsBlockEntity;
import org.overengineer.bettacraft.food.CultureJarsLayout;
import org.overengineer.bettacraft.platform.client.ClientPlatform;

/**
 * M79.6: the culture jars on a block, each where {@link CultureJarsLayout} puts it: the content of its kind (ripe: fuller and
 * cloudy, or teeming) with its lid, then the shared glass shell, both baked models loaded as extra models
 * ({@code block/culture_jar_<kind>[_ripe]}, {@code block/culture_jar_glass}; made by the datagen from the assetgen textures).
 */
public class CultureJarsRenderer extends LegacyBlockEntityRenderer<CultureJarsBlockEntity> {
    /** The kinds of culture with a jar model (the item id without {@code _culture}). */
    public static final List<String> KINDS = List.of("infusoria", "artemia", "rotifer", "phytoplankton", "green_water", "cricket", "fruit_fly",
            "hay_infusion"); // M84.1 (F2)
    public static final Identifier GLASS = BettaCraft.id("block/culture_jar_glass");

    public CultureJarsRenderer(BlockEntityRendererProvider.Context ctx) {}

    /** The extra models to load: the glass and every kind, unripe and ripe. */
    public static List<Identifier> models() {
        List<Identifier> out = new ArrayList<>();
        out.add(GLASS);
        for (String k : KINDS) {
            out.add(content(k, false));
            out.add(content(k, true));
        }
        return out;
    }

    public static Identifier content(String kind, boolean ripe) {
        return BettaCraft.id("block/culture_jar_" + kind + (ripe ? "_ripe" : ""));
    }

    @Override
    public void render(CultureJarsBlockEntity be, float partialTick, PoseStack ps, MultiBufferSource buffers, int light, int overlay) {
        var jars = be.jars();
        int n = jars.size();
        if (n == 0) return;
        BlockStateModel glass = ClientPlatform.get().standaloneModel(GLASS);
        for (int i = 0; i < n; i++) {
            var j = jars.get(i);
            String kind = j.item().kind();
            if (!KINDS.contains(kind)) kind = KINDS.getFirst();
            double[] c = CultureJarsLayout.center(n, i);
            ps.pushPose();
            ps.translate(c[0] / 16.0 - 0.5, 0, c[1] / 16.0 - 0.5);
            // a small turn per place so the jars do not stand in a grid (fixed: they do not turn when one is taken out)
            ps.translate(0.5, 0, 0.5);
            ps.mulPose(com.mojang.math.Axis.YP.rotationDegrees((float) ((c[0] * 37 + c[1] * 11) % 40 - 20)));
            ps.translate(-0.5, 0, -0.5);
            BlockStateModel content = ClientPlatform.get().standaloneModel(content(kind, j.ripe()));
            drawModel(ps.last(), buffers.getBuffer(Sheets.cutoutBlockItemSheet()), content, light);
            drawModel(ps.last(), buffers.getBuffer(Sheets.translucentBlockItemSheet()), glass, light);
            ps.popPose();
        }
    }

    private static final net.minecraft.core.Direction[] SIDES = {null, net.minecraft.core.Direction.DOWN, net.minecraft.core.Direction.UP,
            net.minecraft.core.Direction.NORTH, net.minecraft.core.Direction.SOUTH, net.minecraft.core.Direction.WEST, net.minecraft.core.Direction.EAST};

    /** 26.1: every quad of a baked model into {@code vc}, white, with the block's light (ModelBlockRenderer has no static model draw any more). */
    private static void drawModel(PoseStack.Pose pose, com.mojang.blaze3d.vertex.VertexConsumer vc, BlockStateModel model, int light) {
        com.mojang.blaze3d.vertex.QuadInstance qi = new com.mojang.blaze3d.vertex.QuadInstance();
        qi.setLightCoords(light);
        qi.setOverlayCoords(OverlayTexture.NO_OVERLAY);
        net.minecraft.util.RandomSource rand = net.minecraft.util.RandomSource.create(42L);
        for (net.minecraft.core.Direction d : SIDES) {
            for (var q : ClientPlatform.get().quads(model, null, d, rand, null)) vc.putBakedQuad(pose, q, qi);
        }
    }
}
