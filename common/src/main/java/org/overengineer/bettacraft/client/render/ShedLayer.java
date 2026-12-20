package org.overengineer.bettacraft.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import org.overengineer.bettacraft.BettaCraft;
import org.overengineer.bettacraft.terrarium.HerpEntity;
import org.overengineer.bettacraft.terrarium.TerrariumAnimalEntity;

/**
 * M81: the old skin of a shedding gecko ({@link HerpEntity#isShedding}): the model once more with a dull white, patchy film
 * ({@code textures/entity/terrarium/gecko_shed.png}, tools/assetgen/terrarium_animals.py) over its own texture. Only while it
 * sheds (half a day every few days), so it costs nothing the rest of the time.
 */
public class ShedLayer extends RenderLayer<TerrariumAnimalEntity, EntityModel<TerrariumAnimalEntity>> {
    private static final ResourceLocation SHED = BettaCraft.id("textures/entity/terrarium/gecko_shed.png");

    public ShedLayer(RenderLayerParent<TerrariumAnimalEntity, EntityModel<TerrariumAnimalEntity>> parent) {
        super(parent);
    }

    @Override
    public void render(PoseStack pose, MultiBufferSource buffers, int light, TerrariumAnimalEntity e, float limbSwing, float limbSwingAmount,
                       float partialTick, float ageInTicks, float netHeadYaw, float headPitch) {
        if (!(e instanceof HerpEntity h) || !h.isShedding() || e.isInvisible()) return;
        getParentModel().renderToBuffer(pose, buffers.getBuffer(RenderType.entityTranslucent(SHED)), light, OverlayTexture.NO_OVERLAY, 0xFFFFFFFF);
    }
}
