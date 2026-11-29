package org.overengineer.bettacraft.mixin.client;

import net.minecraft.client.renderer.chunk.SectionCompiler;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.overengineer.bettacraft.client.render.TankRenderFilter;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * M70 (D1): a tank block that is not the controller draws nothing, so the section mesher leaves it out of the section's
 * block entities (otherwise every frame looks each one up for every tank block in view). Sodium meshes on its own and asks
 * its render predicate instead ({@link TankRenderFilter#registerSodium}).
 */
@Mixin(SectionCompiler.class)
public abstract class SectionCompilerMixin {
    @Inject(method = "handleBlockEntity", at = @At("HEAD"), cancellable = true, require = 0)
    private void bettacraft$onlyTankControllers(SectionCompiler.Results results, BlockEntity be, CallbackInfo ci) {
        if (!TankRenderFilter.draws(be)) ci.cancel();
    }
}
