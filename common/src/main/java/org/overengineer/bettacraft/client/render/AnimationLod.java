package org.overengineer.bettacraft.client.render;

import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Entity;
import org.overengineer.bettacraft.config.ClientConfig;

/** M70 F1: the client option {@code render.animationDistance}: animals further from the camera keep their rest pose (no fin waves). */
public final class AnimationLod {
    private AnimationLod() {}

    /** True when the animal at {@code distSq} (squared blocks) is beyond {@code animationDistance} blocks. */
    public static boolean far(double distSq, int animationDistance) {
        return distSq > (double) animationDistance * animationDistance;
    }

    /** M70 D2: critters up to 16 blocks from the camera are drawn in full. */
    public static final double CRITTER_ANIMATED = 16;
    /** M70 D2: beyond 24 blocks only the body and the shell are drawn. */
    public static final double CRITTER_BODY_ONLY = 24;

    /** M70 D2: 0 full detail, 1 legs and feelers at rest (and the tank's light), 2 body and shell only. */
    public static int critterLevel(double distSq) {
        if (distSq <= CRITTER_ANIMATED * CRITTER_ANIMATED) return 0;
        return distSq <= CRITTER_BODY_ONLY * CRITTER_BODY_ONLY ? 1 : 2;
    }

    /** Switches a model's animation off (rest pose) or on, by the distance of {@code e} to the camera. */
    public static void apply(Object model, Entity e) {
        if (model instanceof org.overengineer.bettacraft.client.model.FarPose f) f.setFar(far(e));
    }

    /** True when {@code e} is further from the camera than the configured animation distance. */
    public static boolean far(Entity e) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.gameRenderer == null) return false;
        return far(mc.gameRenderer.getMainCamera().getPosition().distanceToSqr(e.getX(), e.getY(), e.getZ()), ClientConfig.ANIMATION_DISTANCE.get());
    }
}
