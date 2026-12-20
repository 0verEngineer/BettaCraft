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

    /**
     * M80.1 (M70 D2): the detail level of a critter at {@code distSq} (squared blocks) for {@code render.critterDetailDistance} =
     * {@code detail}: 0 full detail (walking legs, swaying feelers, the light at its block), 1 beyond {@code detail} legs and feelers
     * at rest (and the tank's light), 2 beyond twice {@code detail} only the body and the shell. {@code detail} 0: always 0.
     */
    public static int critterLevel(double distSq, int detail) {
        if (detail <= 0 || distSq <= (double) detail * detail) return 0;
        return distSq <= 4.0 * detail * detail ? 1 : 2;
    }

    /**
     * M80.8: whether a critter at {@code distSq} (squared blocks) is not drawn at all for {@code render.critterRenderDistance} =
     * {@code renderDistance} (blocks; 0 = no limit).
     */
    public static boolean critterHidden(double distSq, int renderDistance) {
        return renderDistance > 0 && distSq > (double) renderDistance * renderDistance;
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
