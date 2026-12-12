package org.overengineer.bettacraft.fabric.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.RenderType;
import org.joml.Matrix4f;
import org.overengineer.bettacraft.client.interior.IrisCompat;
import org.overengineer.bettacraft.platform.client.ClientEvents;
import org.overengineer.bettacraft.platform.client.RenderLevelStageEvent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * M79.8: Iris' shadow pass on Fabric. Iris draws the terrain of its shadow map through {@code renderSectionLayer} (solid,
 * cutout mipped, cutout) but fires none of Fabric's world render events there, so {@code AFTER_CUTOUT_BLOCKS} (the plant
 * leaves' and the miniature voxels' shadows) never came in the shadow pass; NeoForge fires its stage event inside that method.
 * After the cutout layer, only while Iris renders the shadow map, with the shadow model-view and projection of the call.
 * Without Iris nothing happens; if the target changes, the injection is skipped (require 0) and the shadows are missing, as before.
 * Priority above Sodium's (which takes over the method body) so the injection lands on the final body.
 */
@Mixin(value = LevelRenderer.class, priority = 1100)
public abstract class ShadowStageMixin {
    @Inject(method = "renderSectionLayer", at = @At("RETURN"), require = 0)
    private void bettacraft$shadowStage(RenderType type, double x, double y, double z, Matrix4f modelView, Matrix4f projection, CallbackInfo ci) {
        if (type != RenderType.cutout() || !IrisCompat.renderingShadowPass()) return;
        Minecraft mc = Minecraft.getInstance();
        ClientEvents.fireRenderLevel(new RenderLevelStageEvent(RenderLevelStageEvent.Stage.AFTER_CUTOUT_BLOCKS, (LevelRenderer) (Object) this, new PoseStack(),
                modelView, projection, 0, mc.getTimer(), mc.gameRenderer.getMainCamera(), null));
    }
}
