package org.overengineer.bettacraft.tank;

import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import javax.annotation.Nullable;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import org.overengineer.bettacraft.critters.Critter;

/**
 * M79.6: taking an animal out with an empty bucket (or bag) scoops tank water with it. When that would be the last water
 * of the tank and other animals stay inside, nothing happens at first: the player is asked like before emptying a bucket
 * with animals ({@code containers.ContainerRules}, the same {@code ConfirmEmptyScreen} with "Cancel" and the action), and
 * only the confirmed action takes the animal and the water ({@link #confirmed}). A bucket of water, a bucket of the same
 * species with room or a tank with water left takes it out at once.
 */
public final class LastWater {
    /** Players whose confirmed take-out runs right now (server thread). */
    private static final Set<UUID> CONFIRMED = ConcurrentHashMap.newKeySet();
    /** The warning of the action that runs now, per player (read by {@code TankActions} to ask the client). */
    private static final Map<UUID, Component> WARNED = new ConcurrentHashMap<>();

    private LastWater() {}

    /** The rule: {@code cost} mB taken from {@code waterMb} leaves no water while {@code others} animals stay. */
    public static boolean warns(long waterMb, long cost, int others) {
        return cost > 0 && others > 0 && waterMb - cost <= 0;
    }

    /** Animals that stay in the tank without {@code taken} / {@code takenCritter}: water animals and every small animal. */
    public static int othersLeft(ServerLevel level, TankData tank, @Nullable Entity taken, @Nullable Critter takenCritter) {
        int n = 0;
        for (Entity e : TankInhabitants.liveInhabitants(level, tank)) {
            if (e != taken && TankInhabitants.isWaterAnimal(e)) n++;
        }
        for (Critter k : tank.critters()) if (k != takenCritter && k.alive()) n++;
        return n;
    }

    /**
     * Null: the take-out may go on. Otherwise the warning: nothing is taken, and the menu asks the player (unless this
     * is the confirmed action).
     */
    @Nullable
    public static Component check(ServerLevel level, TankData tank, Player player, long cost, @Nullable Entity taken,
                                  @Nullable Critter takenCritter, Component what) {
        if (cost <= 0 || tank.waterMb() - cost > 0) return null;
        int others = othersLeft(level, tank, taken, takenCritter);
        if (!warns(tank.waterMb(), cost, others) || CONFIRMED.contains(player.getUUID())) return null;
        Component text = Component.translatable("gui.bettacraft.last_water.text", what, others);
        WARNED.put(player.getUUID(), text);
        return Component.translatable("message.bettacraft.tank.last_water", what, others);
    }

    /** Runs {@code action} as confirmed by {@code player} (the button of the question). */
    public static void confirmed(Player player, Runnable action) {
        CONFIRMED.add(player.getUUID());
        try {
            action.run();
        } finally {
            CONFIRMED.remove(player.getUUID());
        }
    }

    /** The question for the action that just ran (and forgets it), or null. */
    @Nullable
    public static Component takeQuestion(Player player) {
        return WARNED.remove(player.getUUID());
    }
}
