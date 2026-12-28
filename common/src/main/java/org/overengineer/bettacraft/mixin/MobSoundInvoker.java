package org.overengineer.bettacraft.mixin;

import javax.annotation.Nullable;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.entity.Mob;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

/** M84.1 (point 11): the ambient sound of a mob (a quiet sound of the animal when it goes into or out of the transport tub). */
@Mixin(Mob.class)
public interface MobSoundInvoker {
    @Nullable
    @Invoker("getAmbientSound")
    SoundEvent bettacraft$ambientSound();
}
