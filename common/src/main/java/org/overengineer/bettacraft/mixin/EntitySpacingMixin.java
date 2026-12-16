package org.overengineer.bettacraft.mixin;

import net.minecraft.world.entity.Entity;
import org.overengineer.bettacraft.entity.FishSpacing;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;

/** M80.1: the mark of an animal living in a tank or a pond ({@link FishSpacing}), not saved (the care steps renew it). */
@Mixin(Entity.class)
public abstract class EntitySpacingMixin implements FishSpacing.Holder {
    @Unique
    private long bettacraft$spaced = Long.MIN_VALUE;

    @Override
    public long bettacraft$spacedUntil() {
        return bettacraft$spaced;
    }

    @Override
    public void bettacraft$setSpacedUntil(long gameTime) {
        bettacraft$spaced = gameTime;
    }
}
