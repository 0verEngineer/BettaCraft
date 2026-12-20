package org.overengineer.bettacraft.entity.betta;

import java.util.EnumSet;
import javax.annotation.Nullable;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.phys.Vec3;

/**
 * Short-lived behaviours the tank simulation switches on (fights, nest defence, fleeing, staying at the nest). The
 * simulation refreshes them every second with an expiry time; they stop by themselves when not refreshed.
 */
final class BettaBehaviourGoals {
    private BettaBehaviourGoals() {}

    static Vec3 clampToTank(BettaEntity fish, Vec3 v) {
        var water = fish.tankWater;
        if (water == null) return v;
        return water.clamp(v, 0.2 + 1.0 / 16, 1.0 / 16 + 0.1, 0.3);
    }

    /**
     * M81: at night in a dark tank a betta rests just under the surface (real bettas sleep near the top, often on a leaf): on a
     * leaf of the interior if there is one within reach (the betta hammock, {@link org.overengineer.bettacraft.tankmates.TankmateSpots#leaves}),
     * else at a spot below the surface near where it is. It hardly moves there until the light or the morning comes, food is
     * thrown in or a rival comes.
     */
    static final class NightRest extends Goal {
        private final BettaEntity fish;
        @Nullable
        private Vec3 spot;
        private int ticks;

        NightRest(BettaEntity fish) {
            this.fish = fish;
            setFlags(EnumSet.of(Flag.MOVE));
        }

        private boolean dark() {
            return fish.tankWater != null && fish.level() instanceof net.minecraft.server.level.ServerLevel
                    && org.overengineer.bettacraft.entity.FishBehaviour.on() && org.overengineer.bettacraft.entity.FishBehaviour.dark(fish.level(), fish.blockPosition())
                    && (fish.foodTarget == null || fish.level().getGameTime() >= fish.foodUntil) && fish.pursueTarget == null;
        }

        @Override
        public boolean canUse() {
            if ((fish.tickCount + fish.getId()) % 40 != 0 || !dark()) return false;
            spot = restSpot();
            return spot != null;
        }

        @Nullable
        private Vec3 restSpot() {
            var water = fish.tankWater;
            var server = (net.minecraft.server.level.ServerLevel) fish.level();
            var c = org.overengineer.bettacraft.tank.TankInhabitants.resolveController(server, fish);
            if (c != null) {
                Vec3 best = null;
                double bestD = 4.0 * 4.0;
                for (var s : org.overengineer.bettacraft.tankmates.TankmateSpots.leaves(server.getServer(), c.getTank())) {
                    double d = s.pos().distanceToSqr(fish.position());
                    if (d < bestD && s.pos().y < water.surface() - 0.05) {
                        best = s.pos();
                        bestD = d;
                    }
                }
                if (best != null) return clampToTank(fish, best);
            }
            var r = fish.getRandom();
            return clampToTank(fish, new Vec3(fish.getX() + (r.nextDouble() - 0.5), water.surface() - 0.22, fish.getZ() + (r.nextDouble() - 0.5)));
        }

        @Override
        public void start() {
            ticks = 0;
            if (fish.getMoveControl() instanceof BettaMoveControl m) m.swimTo(spot.x, spot.y, spot.z, 0.5);
        }

        @Override
        public boolean canContinueToUse() {
            return ++ticks < 2400 && spot != null && dark();
        }

        @Override
        public void tick() {
            if (spot == null) return;
            if (fish.position().distanceToSqr(spot) > 0.15 * 0.15) {
                if (fish.tickCount % 20 == 0 && fish.getMoveControl() instanceof BettaMoveControl m) m.swimTo(spot.x, spot.y, spot.z, 0.5);
                return;
            }
            // resting: the fins barely move, it drifts on the spot
            if (fish.getMoveControl() instanceof BettaMoveControl m) m.stopDirect();
            fish.setDeltaMovement(fish.getDeltaMovement().scale(0.6).add(spot.subtract(fish.position()).scale(0.05)));
        }

        @Override
        public void stop() {
            if (fish.getMoveControl() instanceof BettaMoveControl m) m.stopDirect();
            spot = null;
        }

        /** GameTests: where it rests (null: not resting). */
        @Nullable
        Vec3 spot() {
            return spot;
        }
    }

    /** Swim at a rival / the female; a quick dart when close. */
    static final class Pursue extends Goal {
        private final BettaEntity fish;

        Pursue(BettaEntity fish) {
            this.fish = fish;
            setFlags(EnumSet.of(Flag.MOVE));
        }

        @Nullable
        private Entity target() {
            Entity t = fish.pursueTarget;
            if (t == null || !t.isAlive() || fish.level().getGameTime() >= fish.pursueUntil || t.level() != fish.level()) return null;
            return t;
        }

        @Override
        public boolean canUse() {
            return target() != null && fish.isInWater();
        }

        @Override
        public boolean canContinueToUse() {
            return canUse();
        }

        @Override
        public void tick() {
            Entity t = target();
            if (t == null) return;
            fish.getLookControl().setLookAt(t, 30F, 30F);
            if (fish.tickCount % 10 == 0 || fish.getNavigation().isDone()) {
                fish.getNavigation().moveTo(t.getX(), t.getY(), t.getZ(), 1.5);
            }
            if (fish.distanceToSqr(t) < 0.25 && fish.getRandom().nextInt(8) == 0) {
                Vec3 d = t.position().subtract(fish.position()).normalize().scale(0.08);
                t.push(d.x, d.y * 0.3, d.z);
            }
        }

        @Override
        public void stop() {
            fish.getNavigation().stop();
        }
    }

    /** Keep away from a pursuer (inside the tank). */
    static final class Flee extends Goal {
        private final BettaEntity fish;

        Flee(BettaEntity fish) {
            this.fish = fish;
            setFlags(EnumSet.of(Flag.MOVE));
        }

        @Nullable
        private Entity from() {
            Entity f = fish.fleeFrom;
            if (f == null || !f.isAlive() || fish.level().getGameTime() >= fish.fleeUntil) return null;
            return f;
        }

        @Override
        public boolean canUse() {
            Entity f = from();
            return f != null && fish.isInWater() && fish.distanceToSqr(f) < 4.0;
        }

        @Override
        public boolean canContinueToUse() {
            return from() != null && fish.isInWater() && !fish.getNavigation().isDone();
        }

        @Override
        public void start() {
            Entity f = from();
            if (f == null) return;
            Vec3 away = fish.position().subtract(f.position());
            if (away.lengthSqr() < 1e-4) away = new Vec3(fish.getRandom().nextDouble() - 0.5, 0, fish.getRandom().nextDouble() - 0.5);
            Vec3 goal = clampToTank(fish, fish.position().add(away.normalize().scale(2.5)));
            fish.getNavigation().moveTo(goal.x, goal.y, goal.z, 1.6);
        }
    }

    /** Hover just below the nest. */
    static final class Nest extends Goal {
        private final BettaEntity fish;

        Nest(BettaEntity fish) {
            this.fish = fish;
            setFlags(EnumSet.of(Flag.MOVE));
        }

        @Override
        public boolean canUse() {
            return fish.nestSpot != null && fish.level().getGameTime() < fish.nestUntil && fish.isInWater()
                    && fish.getRandom().nextInt(4) == 0;
        }

        @Override
        public boolean canContinueToUse() {
            return fish.nestSpot != null && fish.level().getGameTime() < fish.nestUntil && !fish.getNavigation().isDone();
        }

        @Override
        public void start() {
            Vec3 s = fish.nestSpot;
            var r = fish.getRandom();
            Vec3 goal = clampToTank(fish, new Vec3(s.x + (r.nextDouble() - 0.5) * 0.6, s.y - 0.25 - r.nextDouble() * 0.3,
                    s.z + (r.nextDouble() - 0.5) * 0.6));
            fish.getNavigation().moveTo(goal.x, goal.y, goal.z, 0.9);
        }
    }
}
