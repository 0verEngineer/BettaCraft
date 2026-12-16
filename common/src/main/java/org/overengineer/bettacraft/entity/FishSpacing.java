package org.overengineer.bettacraft.entity;

import java.util.List;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.overengineer.bettacraft.config.Feature;
import org.overengineer.bettacraft.config.Features;
import org.overengineer.bettacraft.entity.betta.BettaEntity;
import org.overengineer.bettacraft.entity.tankmate.TankmateEntity;
import org.overengineer.bettacraft.tank.TankBlockEntity;
import org.overengineer.bettacraft.tank.TankInhabitants;

/**
 * M80.1 ({@code features.visuals.fishSpacing}): the water animals living in a tank or a pond (bettas, tankmates, the water animals of
 * other mods, pond fish) no longer push each other: vanilla made every one of them search its box for others every tick and shove
 * them away (in a small tank full of young bettas they never stood still). Instead, when one picks where to swim next, it prefers a
 * spot away from the others ({@link #crowded}), so they do not stack on one spot. Off: the vanilla pushing.
 * <p>
 * Which animals live in a tank or pond is known to the care steps (every 20 ticks): they mark them ({@link #mark}) for a while; our
 * own fish in a tank also know it themselves. A marked animal skips {@code LivingEntity#pushEntities} on the server
 * ({@code LivingEntityPushMixin}); a player or a wild animal still pushes it.
 */
public final class FishSpacing {
    private FishSpacing() {}

    /** An entity's mark (an interface the entity mixin adds to every entity). */
    public interface Holder {
        long bettacraft$spacedUntil();

        void bettacraft$setSpacedUntil(long gameTime);
    }

    /** Spots closer than this (blocks, horizontally) to another animal count as taken when a fish picks where to swim. */
    public static final double SPACING = 0.45;

    /** Marks {@code e} as living in a tank or pond until game time {@code until}. */
    public static void mark(Entity e, long until) {
        if (e instanceof Holder h && h.bettacraft$spacedUntil() < until) h.bettacraft$setSpacedUntil(until);
    }

    /** Whether {@code e} lives in a tank or a pond now (server side). */
    public static boolean housed(Entity e) {
        if (e instanceof BettaEntity b && b.isInTank()) return true;
        if (e instanceof TankmateEntity t && t.isInTank()) return true;
        return e instanceof Holder h && h.bettacraft$spacedUntil() >= e.level().getGameTime();
    }

    /** The switch is on. */
    public static boolean on() {
        return Features.enabled(Feature.FISH_SPACING);
    }

    /** Whether {@code e} skips its pushing this tick (server, housed, the switch on). */
    public static boolean noPush(LivingEntity e) {
        return !e.level().isClientSide() && !(e instanceof Player) && housed(e) && on();
    }

    /** The care step of a tank ({@code dt} ticks since the last): its water animals are marked until the step after the next. */
    public static void markTank(ServerLevel level, TankBlockEntity c, long dt) {
        if (c.getTank() == null || c.getTank().inhabitants().isEmpty()) return;
        long until = level.getGameTime() + 2 * Math.max(20, dt) + 20;
        for (Entity e : TankInhabitants.liveInhabitants(level, c.getTank())) {
            if (e instanceof BettaEntity || e instanceof TankmateEntity || TankInhabitants.isWaterAnimal(e)) mark(e, until);
        }
    }

    /** The care step of a pond: its animals are marked until the step after the next. */
    public static void markPond(ServerLevel level, List<Entity> animals, long dt) {
        long until = level.getGameTime() + 2 * Math.max(20, dt) + 20;
        for (Entity e : animals) mark(e, until);
    }

    // ------------------------------------------------------------------ picking a spot

    /** The animals around {@code fish} that a new spot should keep away from (one box search, when a target is picked). */
    public static List<Entity> neighbours(Entity fish, double radius) {
        if (!on() || !housed(fish)) return List.of();
        AABB box = fish.getBoundingBox().inflate(radius, radius * 0.5, radius);
        return fish.level().getEntities(fish, box, e -> e instanceof LivingEntity && !(e instanceof Player) && e.isAlive() && housed(e));
    }

    /** Whether the spot {@code c} lies on another animal of {@code others} (closer than {@link #SPACING} sideways, 0.3 up or down). */
    public static boolean crowded(Vec3 c, List<Entity> others) {
        for (Entity o : others) {
            double dx = o.getX() - c.x, dz = o.getZ() - c.z, dy = o.getY() - c.y;
            double r = SPACING + o.getBbWidth() * 0.25;
            if (dx * dx + dz * dz < r * r && Math.abs(dy) < 0.3 + o.getBbHeight() * 0.5) return true;
        }
        return false;
    }
}
