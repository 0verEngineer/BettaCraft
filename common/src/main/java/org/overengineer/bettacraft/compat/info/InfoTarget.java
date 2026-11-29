package org.overengineer.bettacraft.compat.info;

import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;
import org.overengineer.bettacraft.entity.betta.BettaEntity;

/** Looking through the glass of a tank at an animal shows the animal, not the tank block (all info plugins). */
public final class InfoTarget {
    private InfoTarget() {}

    /** The betta on the view ray of {@code player} (a bit beyond the interaction range), or null. */
    public static EntityHitResult bettaBehindGlass(Level level, Player player) {
        return behindGlass(level, player, e -> e instanceof BettaEntity);
    }

    /**
     * M69.5: the animal on the view ray of {@code player} that lives in a tank (a betta, a tankmate, a frog, a terrarium animal, a
     * mob in glass: any living thing inside a tank block but a player), or null. The client has no tank reference, so the test is
     * where the animal is.
     */
    public static EntityHitResult inhabitantBehindGlass(Level level, Player player) {
        if (level == null) return null;
        return behindGlass(level, player, e -> e instanceof BettaEntity || e instanceof LivingEntity && !(e instanceof Player)
                && level.getBlockState(e.blockPosition()).getBlock() instanceof org.overengineer.bettacraft.tank.TankBlock);
    }

    private static EntityHitResult behindGlass(Level level, Player player, java.util.function.Predicate<Entity> which) {
        if (level == null || player == null) return null;
        Vec3 eye = player.getEyePosition();
        Vec3 end = eye.add(player.getViewVector(1.0F).scale(player.entityInteractionRange() + 3.0));
        AABB area = new AABB(eye, end).inflate(1.0);
        return ProjectileUtil.getEntityHitResult(level, player, eye, end, area, e -> e.isAlive() && which.test(e), 0.0F);
    }
}
