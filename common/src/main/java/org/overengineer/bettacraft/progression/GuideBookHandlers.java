package org.overengineer.bettacraft.progression;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.item.ItemEntity;
import org.overengineer.bettacraft.platform.event.SubscribeEvent;
import org.overengineer.bettacraft.platform.event.ItemEntityPickupEvent;
import org.overengineer.bettacraft.platform.event.PlayerEvent;
import static org.overengineer.bettacraft.progression.GuideBook.*;

/** M52: the game event handlers of {@link GuideBook} (M52: on the common game events, fired by each loader). */
public final class GuideBookHandlers {
    private GuideBookHandlers() {}

    /** After the owner-only time anyone may pick the book up. */
    @SubscribeEvent
    public static void onPickup(ItemEntityPickupEvent.Pre event) {
        ItemEntity item = event.getItemEntity();
        CompoundTag data = org.overengineer.bettacraft.platform.Platform.get().persistentData(item);
        if (!data.contains(OWNER_UNTIL)) return;
        if (item.level().getGameTime() >= data.getLongOr(OWNER_UNTIL, 0L)) {
            item.setTarget(null);
            data.remove(OWNER_UNTIL);
        }
    }

    @SubscribeEvent
    public static void onLogin(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer sp) {
            GuideBook.replaceOldBooks(sp); // M85: the Patchouli / Modonomicon book of older Fabric versions becomes the GuideME handbook
            handle(sp, Trigger.JOIN);
        }
    }

    @SubscribeEvent
    public static void onCrafted(PlayerEvent.ItemCraftedEvent event) {
        if (event.getEntity() instanceof ServerPlayer sp) crafted(sp, event.getCrafting());
    }

    @SubscribeEvent
    public static void onSmelted(PlayerEvent.ItemSmeltedEvent event) {
        if (event.getEntity() instanceof ServerPlayer sp) crafted(sp, event.getSmelting());
    }
}
