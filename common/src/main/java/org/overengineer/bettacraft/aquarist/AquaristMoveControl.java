package org.overengineer.bettacraft.aquarist;

import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.control.MoveControl;
import net.minecraft.world.level.block.Blocks;

/**
 * M80.3: the hired aquarist's moves with climbing. Vanilla climbs a ladder only when a mob runs against a wall while it is on the
 * ladder; a path straight up a ladder (his nodes, {@link AquaristNodes}) would leave him standing at its foot. On a climbable block
 * with the next point of his way above him he climbs (the jump of a player on a ladder: up at ladder speed), below him he lets
 * himself sink (the ladder slows the fall; on scaffolding he sneaks to get through it, like a player). Straight up or down he does
 * not walk off the ladder; to the side (the floor at the top) he climbs and steps over at the same time.
 */
public class AquaristMoveControl extends MoveControl {
    private boolean sneaking;

    public AquaristMoveControl(Mob mob) {
        super(mob);
    }

    @Override
    public void tick() {
        boolean sneak = false;
        if (operation == Operation.MOVE_TO) {
            double dx = wantedX - mob.getX(), dz = wantedZ - mob.getZ(), dy = wantedY - mob.getY();
            double h2 = dx * dx + dz * dz;
            BlockPos feet = mob.blockPosition();
            boolean onScaffold = mob.level().getBlockState(feet).is(Blocks.SCAFFOLDING) || mob.level().getBlockState(feet.below()).is(Blocks.SCAFFOLDING);
            if (dy < -0.3 && h2 < 0.36 && onScaffold) sneak = true; // through the scaffolding downwards
            if (mob.onClimbable()) {
                if (dy > 0.1) mob.getJumpControl().jump(); // up the ladder
                if (h2 < 0.04 && Math.abs(dy) > 0.1) {
                    // straight up or down: stay on the ladder, only drift to the middle of it
                    operation = Operation.WAIT;
                    mob.setZza(0F);
                    mob.setXxa(0F);
                    var v = mob.getDeltaMovement();
                    mob.setDeltaMovement(dx * 0.3, v.y, dz * 0.3);
                    setSneaking(sneak);
                    return;
                }
            }
        }
        setSneaking(sneak);
        super.tick();
    }

    private void setSneaking(boolean on) {
        if (on == sneaking) return;
        sneaking = on;
        mob.setShiftKeyDown(on);
    }
}
