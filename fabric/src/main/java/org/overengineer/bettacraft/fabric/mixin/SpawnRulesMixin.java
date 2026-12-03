package org.overengineer.bettacraft.fabric.mixin;

import net.minecraft.core.BlockPos;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.SpawnPlacements;
import net.minecraft.world.level.ServerLevelAccessor;
import org.overengineer.bettacraft.pond.PondSpawns;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * M74: NeoForge's MobSpawnEvent.SpawnPlacementCheck for our one listener: no natural spawns (natural spawner, world generation)
 * in the water of a working pond ({@link PondSpawns}).
 */
@Mixin(SpawnPlacements.class)
public abstract class SpawnRulesMixin {
    @Inject(method = "checkSpawnRules", at = @At("HEAD"), cancellable = true)
    private static <T extends net.minecraft.world.entity.Entity> void bettacraft$pondSpawns(EntityType<T> type, ServerLevelAccessor level, EntitySpawnReason reason,
            BlockPos pos, RandomSource random, CallbackInfoReturnable<Boolean> cir) {
        if (PondSpawns.blocked(level, pos, reason, type)) cir.setReturnValue(false);
    }
}
