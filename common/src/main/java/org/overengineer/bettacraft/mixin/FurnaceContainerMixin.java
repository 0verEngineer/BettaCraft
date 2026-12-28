package org.overengineer.bettacraft.mixin;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.AbstractFurnaceBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import org.overengineer.bettacraft.food.FurnaceContainers;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** M84.1 (point 9): a furnace gives back the empty bucket or bottle of the sea water, salt water or swamp water it cooked. */
@Mixin(AbstractFurnaceBlockEntity.class)
public abstract class FurnaceContainerMixin {
    @Inject(method = "serverTick", at = @At("HEAD"))
    private static void bettacraft$before(net.minecraft.server.level.ServerLevel level, BlockPos pos, BlockState state, AbstractFurnaceBlockEntity be, CallbackInfo ci) {
        FurnaceContainers.before(be);
    }

    @Inject(method = "serverTick", at = @At("RETURN"))
    private static void bettacraft$after(net.minecraft.server.level.ServerLevel level, BlockPos pos, BlockState state, AbstractFurnaceBlockEntity be, CallbackInfo ci) {
        FurnaceContainers.after(level, pos, be);
    }
}
