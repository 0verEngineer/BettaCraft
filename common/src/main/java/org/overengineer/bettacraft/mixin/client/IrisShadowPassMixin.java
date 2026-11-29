package org.overengineer.bettacraft.mixin.client;

import org.overengineer.bettacraft.client.interior.IrisShadowStage;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * M72: Iris' shadow pass fires none of our render stages since Minecraft 1.21.9 (it draws the shadow terrain by itself), so the
 * miniatures cast no shadows there. Before Iris submits the block entities of the shadow pass, {@link IrisShadowStage} fires
 * our {@code AFTER_CUTOUT_BLOCKS} stage with the shadow matrices, as the level renderer did on 1.21.1. Only the method name is
 * matched (no Minecraft types in the descriptor: the same on both loaders and in production). Iris is optional: without it this
 * mixin is skipped ({@link Pseudo}, {@code require = 0}); the M70 client smoke fails when the shadow pass draws nothing.
 */
@Pseudo
@Mixin(targets = "net.irisshaders.iris.shadows.ShadowRenderer", remap = false)
public abstract class IrisShadowPassMixin {
    @Inject(method = "renderBlockEntities", at = @At("HEAD"), require = 0, remap = false)
    private void bettacraft$miniatureShadows(CallbackInfoReturnable<Integer> cir) {
        IrisShadowStage.fire();
    }
}
