package org.overengineer.bettacraft.reef;

import net.minecraft.core.BlockPos;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemUtils;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BucketPickup;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.gameevent.GameEvent;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.overengineer.bettacraft.platform.event.SubscribeEvent;
import org.overengineer.bettacraft.platform.event.PlayerInteractEvent;
import org.overengineer.bettacraft.config.ServerConfig;
import org.overengineer.bettacraft.registry.ModItems;
import org.overengineer.bettacraft.registry.ModTags;
import org.overengineer.bettacraft.tank.TankBlock;
import static org.overengineer.bettacraft.reef.ReefEvents.*;

/** M52: the game event handlers of {@link ReefEvents} (M52: on the common game events, fired by each loader). */
public final class ReefEventsHandlers {
    private ReefEventsHandlers() {}

    @SubscribeEvent
    public static void onRightClickItem(PlayerInteractEvent.RightClickItem event) {
        ItemStack stack = event.getItemStack();
        if (!stack.is(Items.BUCKET) || !ServerConfig.getOr(ServerConfig.SALT_OCEAN_BUCKETS, true)) return;
        Player player = event.getEntity();
        Level level = event.getLevel();
        Vec3 eye = player.getEyePosition();
        Vec3 end = eye.add(player.getViewVector(1.0F).scale(player.blockInteractionRange()));
        BlockHitResult hit = level.clip(new ClipContext(eye, end, ClipContext.Block.OUTLINE, ClipContext.Fluid.SOURCE_ONLY, player));
        if (hit.getType() != HitResult.Type.BLOCK) return;
        BlockPos pos = hit.getBlockPos();
        BlockState state = level.getBlockState(pos);
        if (state.getBlock() instanceof TankBlock) return;
        if (!level.getFluidState(pos).is(FluidTags.WATER) || !level.getFluidState(pos).isSource()) return;
        if (org.overengineer.bettacraft.containers.WaterFill.place(level, pos) != org.overengineer.bettacraft.containers.WaterFill.Kind.SALT
                && !level.getBiome(pos).is(ModTags.SALT_WATER_BIOMES)) return;
        // M84.2 (F4): a normal click gives a plain water bucket at sea too (the game's own); sneaking gives sea water
        if (org.overengineer.bettacraft.containers.WaterFill.kind(level, pos, player.isShiftKeyDown()) != org.overengineer.bettacraft.containers.WaterFill.Kind.SALT) {
            if (!level.isClientSide && org.overengineer.bettacraft.config.Features.enabled(org.overengineer.bettacraft.config.Feature.SALTWATER))
                player.displayClientMessage(net.minecraft.network.chat.Component.translatable("message.bettacraft.water.plain_bucket_at_sea"), true);
            return;
        }
        if (!(state.getBlock() instanceof BucketPickup pickup)) return;
        if (!level.mayInteract(player, pos) || !player.mayUseItemAt(pos.relative(hit.getDirection()), hit.getDirection(), stack)) return;
        event.setCanceled(true);
        event.setCancellationResult(InteractionResult.sidedSuccess(level.isClientSide));
        if (level.isClientSide) return;
        ItemStack picked = pickup.pickupBlock(player, level, pos, state);
        if (picked.isEmpty()) return;
        level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.BUCKET_FILL, SoundSource.NEUTRAL, 1.0F, 1.0F);
        level.gameEvent(player, GameEvent.FLUID_PICKUP, pos);
        player.setItemInHand(event.getHand(), ItemUtils.createFilledResult(stack, player, new ItemStack(ModItems.SEA_WATER_BUCKET.get())));
    }
}
