package org.overengineer.bettacraft.fabric.dev.mixin;

import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * M75 (dev only, Fabric): the end of a frame, right before the main target is shown (like {@code RenderSystem.flipFrame} of
 * 1.21.1): the M74 smoke's frame sequences ({@code DevWaterFrames}) read the finished picture there. At the end of the level
 * stage an Iris shader pack has not written its final pass into the main target yet (every frame looked empty).
 */
@Mixin(Minecraft.class)
public abstract class DevFrameEndMixin {
    @Inject(method = "renderFrame", at = @At(value = "INVOKE_STRING", target = "Lnet/minecraft/util/profiling/ProfilerFiller;push(Ljava/lang/String;)V", args = "ldc=swapchainBlit"))
    private void bettacraft$frameEnd(boolean advanceGameTime, CallbackInfo ci) {
        org.overengineer.bettacraft.client.DevWaterFrames.frameEnd();
    }
}
