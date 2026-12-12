package org.overengineer.bettacraft.entity;

import net.minecraft.world.entity.Entity;
import org.overengineer.bettacraft.config.ClientConfig;

/**
 * M79.6: how far away our animals are drawn. Vanilla's {@code Entity.shouldRenderAtSqrDistance} allows the hitbox size x 64
 * blocks (times the entity distance of the video settings), so a fry with a hitbox of a few hundredths of a block vanished
 * two or three blocks from the tank. Our animals keep vanilla's distance but at least the client option
 * {@code render.smallAnimalRenderDistance} (blocks, scaled by the same entity distance; 0 = vanilla). Client only.
 */
public final class RenderReach {
    private RenderReach() {}

    /** Vanilla's rule with the minimum: true when an entity of hitbox size {@code boxSize} at {@code distSq} is drawn. */
    public static boolean shouldRender(double distSq, double boxSize, double viewScale, int minBlocks) {
        return distSq < reach(boxSize, viewScale, minBlocks) * reach(boxSize, viewScale, minBlocks);
    }

    /** The distance (blocks) up to which an entity of hitbox size {@code boxSize} is drawn. */
    public static double reach(double boxSize, double viewScale, int minBlocks) {
        double size = Double.isNaN(boxSize) ? 1.0 : boxSize;
        return Math.max(size * 64.0 * viewScale, Math.max(0, minBlocks) * viewScale);
    }

    /** For the overrides of {@code shouldRenderAtSqrDistance} in our animal entities. */
    public static boolean shouldRender(Entity e, double distSq) {
        return shouldRender(distSq, e.getBoundingBox().getSize(), Entity.getViewScale(), ClientConfig.smallAnimalRenderDistance());
    }
}
