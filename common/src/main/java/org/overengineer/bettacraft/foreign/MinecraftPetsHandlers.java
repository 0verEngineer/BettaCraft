package org.overengineer.bettacraft.foreign;

import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.item.ItemStack;
import org.overengineer.bettacraft.platform.event.EventPriority;
import org.overengineer.bettacraft.platform.event.SubscribeEvent;
import org.overengineer.bettacraft.platform.event.LivingDropsEvent;
import org.overengineer.bettacraft.platform.event.LivingExperienceDropEvent;
import org.overengineer.bettacraft.platform.event.PlayerInteractEvent;
import static org.overengineer.bettacraft.foreign.MinecraftPets.*;

/** M52: the game event handlers of {@link MinecraftPets} (M52: on the common game events, fired by each loader). */
public final class MinecraftPetsHandlers {
    private MinecraftPetsHandlers() {}

    @SubscribeEvent
    public static void onDrops(LivingDropsEvent e) {
        if (noDrops(e.getEntity())) e.setCanceled(true);
    }

    @SubscribeEvent
    public static void onExperience(LivingExperienceDropEvent e) {
        if (noDrops(e.getEntity())) {
            e.setDroppedExperience(0);
            e.setCanceled(true);
        }
    }

    /** Shears, a bucket, a bowl or a brush on a pet give nothing (no wool, milk, stew or scute farm). */
    @SubscribeEvent(priority = EventPriority.HIGH)
    public static void onInteract(PlayerInteractEvent.EntityInteract event) {
        Entity target = event.getTarget();
        if (!(target instanceof Animal) || !noDrops(target)) return;
        ItemStack stack = event.getItemStack();
        if (!farmTool(stack)) return;
        event.setCanceled(true);
        event.setCancellationResult(InteractionResult.sidedSuccess(event.getLevel().isClientSide));
        if (!event.getLevel().isClientSide) {
            event.getEntity().displayClientMessage(Component.translatable("message.bettacraft.pet.no_farm", target.getDisplayName()), true);
        }
    }
}
