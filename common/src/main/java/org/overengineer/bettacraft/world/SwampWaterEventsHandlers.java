package org.overengineer.bettacraft.world;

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
import net.minecraft.world.level.gameevent.GameEvent;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.overengineer.bettacraft.platform.event.SubscribeEvent;
import org.overengineer.bettacraft.platform.event.PlayerInteractEvent;
import org.overengineer.bettacraft.registry.ModItems;
import org.overengineer.bettacraft.registry.ModTags;
import static org.overengineer.bettacraft.world.SwampWaterEvents.*;

/** M52: the game event handlers of {@link SwampWaterEvents} (M52: on the common game events, fired by each loader). */
public final class SwampWaterEventsHandlers {
    private SwampWaterEventsHandlers() {}

    @SubscribeEvent
    public static void onRightClickItem(PlayerInteractEvent.RightClickItem event) {
        ItemStack stack = event.getItemStack();
        if (!stack.is(Items.GLASS_BOTTLE)) return;
        Player player = event.getEntity();
        Level level = event.getLevel();
        Vec3 eye = player.getEyePosition();
        Vec3 end = eye.add(player.getViewVector(1.0F).scale(player.blockInteractionRange()));
        BlockHitResult hit = level.clip(new ClipContext(eye, end, ClipContext.Block.OUTLINE, ClipContext.Fluid.SOURCE_ONLY, player));
        if (hit.getType() != HitResult.Type.BLOCK) return;
        BlockPos pos = hit.getBlockPos();
        if (!level.getFluidState(pos).is(FluidTags.WATER)) return;
        // M84.2 (F4): plain water also in a swamp and at sea; sneaking gives the water of the place (WaterFill)
        org.overengineer.bettacraft.containers.WaterFill.Kind place = org.overengineer.bettacraft.containers.WaterFill.place(level, pos);
        org.overengineer.bettacraft.containers.WaterFill.Kind kind = org.overengineer.bettacraft.containers.WaterFill.kind(level, pos, player.isShiftKeyDown());
        boolean freshDaphnia = false;
        ItemStack result;
        if (kind == org.overengineer.bettacraft.containers.WaterFill.Kind.SALT) result = new ItemStack(ModItems.SALT_WATER_BOTTLE.get()); // M33
        else if (kind == org.overengineer.bettacraft.containers.WaterFill.Kind.SWAMP) result = new ItemStack(ModItems.SWAMP_WATER_BOTTLE.get());
        else {
            // plain water: the game fills it; M84.2 (F9 d): river, pond and lake water now and then brings daphnia (then filled here)
            if (!level.isClientSide && place != org.overengineer.bettacraft.containers.WaterFill.Kind.PLAIN) player.displayClientMessage(net.minecraft.network.chat.Component.translatable(
                    place == org.overengineer.bettacraft.containers.WaterFill.Kind.SALT ? "message.bettacraft.water.plain_at_sea" : "message.bettacraft.water.plain_in_swamp"), true);
            if (level.isClientSide || place == org.overengineer.bettacraft.containers.WaterFill.Kind.SALT
                    || !org.overengineer.bettacraft.config.Features.enabled(org.overengineer.bettacraft.config.Feature.WILD_STARTERS)
                    || level.getRandom().nextDouble() >= org.overengineer.bettacraft.config.ServerConfig.getOr(org.overengineer.bettacraft.config.ServerConfig.LIVE_FOOD_FRESH_DAPHNIA_CHANCE, 0.02)) return;
            result = net.minecraft.world.item.alchemy.PotionContents.createItemStack(Items.POTION, net.minecraft.world.item.alchemy.Potions.WATER);
            freshDaphnia = true;
        }
        if (!level.mayInteract(player, pos)) return;
        event.setCanceled(true);
        event.setCancellationResult(InteractionResult.sidedSuccess(level.isClientSide));
        if (level.isClientSide) return;
        level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.BOTTLE_FILL, SoundSource.NEUTRAL, 1.0F, 1.0F);
        level.gameEvent(player, GameEvent.FLUID_PICKUP, pos);
        // M84.2 (point 5): what was filled is known before: createFilledResult empties the stack it puts into the inventory, so the
        // finds below only came with the last bottle of a stack (64 bottles of swamp water: at most one chance instead of 64)
        boolean swamp = result.is(ModItems.SWAMP_WATER_BOTTLE.get());
        player.setItemInHand(event.getHand(), ItemUtils.createFilledResult(stack, player, result));
        // M12: swamp water sometimes brings up a bit of duckweed
        // M33: each find only while its feature is on
        if (swamp && org.overengineer.bettacraft.config.Features.enabled(org.overengineer.bettacraft.config.Feature.FLOATING_PLANTS) && level.getRandom().nextDouble()
                < org.overengineer.bettacraft.config.ServerConfig.getOr(org.overengineer.bettacraft.config.ServerConfig.PLANTS_BOTTLE_CHANCE, 0.15)) {
            ItemStack duckweed = org.overengineer.bettacraft.tank.plants.TankPlants.item(org.overengineer.bettacraft.tank.plants.FloatingPlantType.DUCKWEED);
            giveOrAtFeet(player, duckweed); // M76; M84.2: at his feet, not into the water
            player.displayClientMessage(net.minecraft.network.chat.Component.translatable("message.bettacraft.plants.duckweed_in_bottle"), true);
        } else if (swamp && org.overengineer.bettacraft.config.Features.enabled(org.overengineer.bettacraft.config.Feature.AQUATIC_PLANTS) && level.getRandom().nextDouble()
                < org.overengineer.bettacraft.config.ServerConfig.getOr(org.overengineer.bettacraft.config.ServerConfig.AQUATIC_BOTTLE_CHANCE, 0.05)) {
            // M13: or a cutting of a swamp plant (Cryptocoryne, Ludwigia, Rotala)
            var r = level.getRandom();
            var species = org.overengineer.bettacraft.sources.WildTables.BOTTLE_CUTTINGS.pick(r::nextLong); // M22.4: its own table
            ItemStack cutting = org.overengineer.bettacraft.plants.InteriorPlants.item(species, 0);
            giveOrAtFeet(player, cutting); // M76
            player.displayClientMessage(net.minecraft.network.chat.Component.translatable("message.bettacraft.aquatic.cutting_in_bottle",
                    cutting.getHoverName()), true);
        }
        // M26: and now and then a few daphnia (the start of a daphnia barrel)
        if (freshDaphnia || swamp && org.overengineer.bettacraft.config.Features.enabled(org.overengineer.bettacraft.config.Feature.LIVE_FOOD_CULTURES) && level.getRandom().nextDouble()
                < org.overengineer.bettacraft.config.ServerConfig.getOr(org.overengineer.bettacraft.config.ServerConfig.LIVE_FOOD_BOTTLE_DAPHNIA_CHANCE, 0.12)) {
            // M79.9: they go into a second empty bottle of the player (they came with a bottle of their own before)
            if (org.overengineer.bettacraft.food.FoodBottles.takeEmptyBottle(player)) {
                ItemStack daphnia = new ItemStack(ModItems.DAPHNIA.get());
                giveOrAtFeet(player, daphnia); // M76
                player.displayClientMessage(net.minecraft.network.chat.Component.translatable("message.bettacraft.live_food.daphnia_in_bottle"), true);
            } else {
                player.displayClientMessage(net.minecraft.network.chat.Component.translatable("message.bettacraft.live_food.daphnia_no_bottle")
                        .withStyle(net.minecraft.ChatFormatting.GOLD), true);
            }
        }
    }

    /** M84.2 (point 5): a find goes into the inventory; when it is full it lies at the player's feet (it was thrown into the water). */
    static void giveOrAtFeet(Player player, ItemStack find) {
        var inv = player.getInventory();
        boolean room = inv.getFreeSlot() >= 0 || inv.getSlotWithRemainingSpace(find) >= 0;
        if (room && inv.add(find) && find.isEmpty()) return;
        net.minecraft.world.entity.item.ItemEntity e = new net.minecraft.world.entity.item.ItemEntity(player.level(), player.getX(), player.getY(), player.getZ(), find.copy());
        e.setDeltaMovement(Vec3.ZERO);
        e.setNoPickUpDelay();
        player.level().addFreshEntity(e);
    }
}
