package org.overengineer.bettacraft.pond;

import java.util.UUID;
import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.animal.Bucketable;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import org.overengineer.bettacraft.compat.FishContainers;
import org.overengineer.bettacraft.containers.AnimalContainers;
import org.overengineer.bettacraft.entity.betta.FishBagItem;
import org.overengineer.bettacraft.network.TankActionPayload;
import org.overengineer.bettacraft.tank.TankCare;
import org.overengineer.bettacraft.tank.TankInhabitants;
import org.overengineer.bettacraft.tank.menu.TankActions;

/**
 * M71 part D: the server side of the pond menu's actions (sent with the tank's action payload, {@link TankActions} hands them
 * here): the target temperature of the heaters and taking an animal out (the containers of the tank's take-out: a bucket, a
 * fish bag or net of another mod, a transport tub for big animals; no water is counted, a pond has plenty).
 */
public final class PondActions {
    private PondActions() {}

    public static void handle(ServerPlayer player, TankActionPayload p) {
        if (player.isSpectator()) return; // M76
        if (!(player.containerMenu instanceof PondMenu menu) || menu.containerId != p.containerId() || !menu.stillValid(player)) return;
        PondPumpBlockEntity be = menu.pump();
        if (be == null) return;
        Component error = null;
        switch (p.action()) {
            case TankActions.SET_TARGET -> {
                be.data.setTargetTemp(p.value() / 2.0F);
                be.setChanged();
            }
            case TankActions.POND_FACE_ROLE -> { // M74
                if (!PondDevices.enabled()) error = Component.translatable("message.bettacraft.feature_off");
                else be.setRole(net.minecraft.core.Direction.from3DDataValue(Math.floorMod(p.value() / 4, 6)), PondFaceRole.byIndex(Math.floorMod(p.value(), 4)));
            }
            case TankActions.TAKE_OUT -> {
                if (p.target().isPresent()) error = takeOut(player, be, p.target().get(), p.value() == 1);
            }
            case TankActions.SET_GROUP_LIMIT -> { // M85 (2, F8 b)
                if (org.overengineer.bettacraft.tank.PopulationLimit.on() && !p.text().isEmpty() && p.text().length() <= 128) {
                    int lim = p.value() < 0 ? -1 : Math.min(p.value(), org.overengineer.bettacraft.tank.PopulationLimit.MAX);
                    if (be.data.groupLimit(p.text()) != lim) {
                        be.data.setGroupLimit(p.text(), lim);
                        PondCare.log(player.serverLevel(), be, lim < 0 ? "log.bettacraft.population_limit.cleared" : "log.bettacraft.population_limit.set",
                                org.overengineer.bettacraft.tank.TankCare.nameArg(player), "@" + org.overengineer.bettacraft.tank.PopulationLimit.nameKey(p.text()), String.valueOf(lim));
                        be.setChanged();
                    }
                }
            }
            default -> {
            }
        }
        if (error != null) player.displayClientMessage(error.copy().withStyle(ChatFormatting.RED), true);
        menu.requestSync();
    }

    /** Takes an animal of the pond into a container of the player; null when done, else the reason. */
    public static Component takeOut(ServerPlayer player, PondPumpBlockEntity be, UUID id, boolean bag) {
        ServerLevel level = player.serverLevel();
        Entity e = level.getEntity(id);
        if (e == null || !e.isAlive() || !PondCare.pondAnimal(e) || be.scan == null || !be.scan.blocks().contains(e.blockPosition().asLong())) {
            return Component.translatable("message.bettacraft.pond.not_inside");
        }
        ItemStack filled;
        int slot;
        if (org.overengineer.bettacraft.big.BigAnimals.isBig(e)) {
            slot = -1;
            for (int i = 0; i < player.getInventory().getContainerSize() && slot < 0; i++) {
                ItemStack s = player.getInventory().getItem(i);
                if (s.getItem() instanceof org.overengineer.bettacraft.big.TransportTubItem && !org.overengineer.bettacraft.big.TransportTubItem.isFilled(s)) slot = i;
            }
            if (slot < 0) return Component.translatable("message.bettacraft.big.need_tub", e.getName());
            filled = org.overengineer.bettacraft.big.TransportTubItem.fillWith(e);
        } else {
            Bucketable bucketable = e instanceof Bucketable b ? b : null;
            if (bucketable == null && !bag) return Component.translatable("message.bettacraft.tank.cannot_take", e.getName());
            slot = TankInhabitants.findContainer(player, bag);
            if (slot < 0) return Component.translatable(bag ? "message.bettacraft.tank.need_bag" : "message.bettacraft.tank.need_bucket");
            ItemStack container = player.getInventory().getItem(slot);
            if (bag && FishContainers.kind(container) != null) {
                filled = FishContainers.fill(container, e, player);
            } else if (bag) {
                filled = FishBagItem.fillWith(e);
            } else {
                filled = bucketable.getBucketItemStack();
                bucketable.saveToBucketTag(filled);
                if (e instanceof net.minecraft.world.entity.animal.axolotl.Axolotl) {
                    CompoundTag data = filled.getOrDefault(DataComponents.BUCKET_ENTITY_DATA, CustomData.EMPTY).copyTag();
                    org.overengineer.bettacraft.tank.AxolotlCare.toBucket(e, data);
                    filled.set(DataComponents.BUCKET_ENTITY_DATA, CustomData.of(data));
                }
            }
        }
        AnimalContainers.give(player, slot, filled);
        PondCare.log(level, be, "log.bettacraft.taken_out", TankCare.nameArg(e));
        be.inhabitants.remove(e.getUUID());
        e.discard();
        level.playSound(null, player.blockPosition(), SoundEvents.BUCKET_FILL_FISH, SoundSource.NEUTRAL, 1.0F, 1.0F);
        return null;
    }
}
