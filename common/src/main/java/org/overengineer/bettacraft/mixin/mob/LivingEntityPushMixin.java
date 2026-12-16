package org.overengineer.bettacraft.mixin.mob;

import net.minecraft.world.entity.LivingEntity;
import org.overengineer.bettacraft.entity.FishSpacing;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** M80.1: a water animal living in a tank or a pond pushes nobody and searches its box for nobody ({@link FishSpacing}). */
@Mixin(LivingEntity.class)
public abstract class LivingEntityPushMixin {
    @Inject(method = "pushEntities", at = @At("HEAD"), cancellable = true)
    private void bettacraft$noPushInTank(CallbackInfo ci) {
        if (FishSpacing.noPush((LivingEntity) (Object) this)) ci.cancel();
    }
}
