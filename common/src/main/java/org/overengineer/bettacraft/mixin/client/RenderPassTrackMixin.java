package org.overengineer.bettacraft.mixin.client;

import com.mojang.renderpearl.api.commands.RenderPass;
import com.mojang.renderpearl.api.commands.RenderPassDescriptor;
import com.mojang.renderpearl.frontend.FrontendCommandEncoder;
import org.overengineer.bettacraft.client.render.LevelDraws;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * M74 follow-up: the render pass opened last (see {@link LevelDraws#replay}). Iris (also with shaders off) closes vanilla's main
 * pass before the translucent part and draws it in a pass of its own; the draws of our translucent stage (the water features'
 * jets and rings) belong into that pass. Without it they were left out (a draw while another pass is open).
 */
@Mixin(FrontendCommandEncoder.class)
public abstract class RenderPassTrackMixin {
    @Inject(method = "createRenderPass(Lcom/mojang/renderpearl/api/commands/RenderPassDescriptor;)Lcom/mojang/renderpearl/api/commands/RenderPass;",
            at = @At("RETURN"), require = 1)
    private void bettacraft$opened(RenderPassDescriptor descriptor, CallbackInfoReturnable<RenderPass> cir) {
        LevelDraws.opened(cir.getReturnValue());
    }
}
