package org.overengineer.bettacraft.client;

import org.overengineer.bettacraft.critters.Critter;
import org.overengineer.bettacraft.critters.CritterGlide;
import org.overengineer.bettacraft.tank.TankBlockEntity;

/** The motion smoke ({@link DevClientSmokeMotion}): where a small animal is drawn in this frame, as {@code CritterRenderer} places it. */
final class CritterMotionProbe {
    private CritterMotionProbe() {}

    /** {@code time}: client game time + partial tick; {@code nanos}: {@link System#nanoTime} of the frame. */
    static double[] drawn(Critter k, TankBlockEntity be, double time, long nanos) {
        double now = CritterGlide.now(), ms = be.critterGlide.duration();
        return new double[] {k.renderX(now, ms), k.renderY(now, ms), k.renderZ(now, ms)};
    }
}
