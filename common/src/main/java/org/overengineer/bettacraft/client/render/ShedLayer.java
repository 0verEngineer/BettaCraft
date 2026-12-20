package org.overengineer.bettacraft.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;
import org.overengineer.bettacraft.BettaCraft;
import org.overengineer.bettacraft.terrarium.HerpEntity;
import org.overengineer.bettacraft.terrarium.TerrariumAnimalEntity;

/**
 * M81: the old skin of a shedding gecko ({@link HerpEntity#isShedding}): the model once more with a dull white, patchy film
 * ({@code textures/entity/terrarium/gecko_shed.png}, tools/assetgen/terrarium_animals.py) over its own texture. Only while it
 * sheds (half a day every few days), so it costs nothing the rest of the time.
 */
public class ShedLayer extends RenderLayer<MobState<TerrariumAnimalEntity>, EntityModel<MobState<TerrariumAnimalEntity>>> {
    private static final Identifier SHED = BettaCraft.id("textures/entity/terrarium/gecko_shed.png");

    public ShedLayer(RenderLayerParent<MobState<TerrariumAnimalEntity>, EntityModel<MobState<TerrariumAnimalEntity>>> parent) {
        super(parent);
    }

    @Override
    public void submit(PoseStack pose, SubmitNodeCollector collector, int light, MobState<TerrariumAnimalEntity> state, float yRot, float xRot) {
        if (!(state.entity instanceof HerpEntity h) || !h.isShedding() || state.isInvisible) return;
        collector.order(1).submitModel(getParentModel(), state, pose, RenderTypes.entityTranslucent(SHED), light, OverlayTexture.NO_OVERLAY, -1, null,
                state.outlineColor, null);
    }
}
