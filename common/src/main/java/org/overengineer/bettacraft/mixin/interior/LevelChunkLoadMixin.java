package org.overengineer.bettacraft.mixin.interior;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.chunk.LevelChunk;
import org.overengineer.bettacraft.tank.interior.InteriorSync;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * M79.5: also tells the aeration (air outlets skipped while the chunk was unloaded).
 * M70: an interior chunk that becomes a full chunk (loaded from disk or generated) is checked against the miniature
 * snapshot of its region ({@link InteriorSync#crossCheck}): a world changed outside the game does not keep an old miniature.
 */
@Mixin(LevelChunk.class)
public abstract class LevelChunkLoadMixin {
    @Inject(method = "runPostLoad", at = @At("TAIL"))
    private void bettacraft$checkSnapshot(CallbackInfo ci) {
        LevelChunk self = (LevelChunk) (Object) this;
        if (self.getLevel() instanceof ServerLevel level) {
            InteriorSync.crossCheck(level, self);
            // M79.5: air outlets skipped while this chunk was unloaded get their state
            if (org.overengineer.bettacraft.tank.interior.InteriorManager.isInterior(level)) {
                org.overengineer.bettacraft.tank.TankAeration.onInteriorChunkLoaded(
                        org.overengineer.bettacraft.tank.interior.InteriorRegion.idAt(self.getPos().getMinBlockX(), self.getPos().getMinBlockZ()));
            }
        }
    }
}
