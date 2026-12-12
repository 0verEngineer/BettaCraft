package org.overengineer.bettacraft.plants;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import org.joml.Vector3f;
import org.overengineer.bettacraft.config.Feature;
import org.overengineer.bettacraft.config.Features;

/**
 * M79.6: epiphytes and mosses on the sides of blocks. A plant's shape ({@link PlantShapes}) is always made upright (y up
 * from its root); a plant attached to a side (or, mosses, hanging under a block) is that shape turned so that its "up"
 * points away from the face it sits on ({@link InteriorPlant#face}). These are the turns: a proper rotation (no mirror)
 * per face, from the upright frame ("canonical") to the world and back. The blocks of such a plant carry the face as
 * {@link AttachedPlantBlock#ATTACH}, so the block models and the meshes of the miniature are turned the same way.
 */
public final class PlantAttach {
    private PlantAttach() {}

    /** Whether a species can sit on the side of a block (epiphytes and mosses, not the rolling Marimo). */
    public static boolean attachable(PlantSpecies s) {
        return !s.marine() && (s.form() == PlantSpecies.Form.EPIPHYTE || s.form() == PlantSpecies.Form.MOSS && s != PlantSpecies.MARIMO);
    }

    /** The feature switch {@code features.aquaticPlants.epiphyteSides}. */
    public static boolean enabled() {
        return Features.enabled(Feature.EPIPHYTE_SIDES);
    }

    /** Whether a species sits on sides and spreads over them right now (attachable and the switch on). */
    public static boolean active(PlantSpecies s) {
        return attachable(s) && enabled();
    }

    /** Interior blocks a plant on a side may reach away from its face (its shape is fitted into that). */
    public static int sideRoom(int scale) {
        return Math.max(4, scale);
    }

    // ------------------------------------------------------------------ canonical (upright) -> world

    public static int wx(Direction f, int x, int y, int z) {
        return switch (f) {
            case EAST -> y;
            case WEST -> -y;
            default -> x;
        };
    }

    public static int wy(Direction f, int x, int y, int z) {
        return switch (f) {
            case DOWN -> -y;
            case NORTH -> z;
            case SOUTH -> -z;
            case EAST -> -x;
            case WEST -> x;
            default -> y;
        };
    }

    public static int wz(Direction f, int x, int y, int z) {
        return switch (f) {
            case DOWN -> -z;
            case NORTH -> -y;
            case SOUTH -> y;
            default -> z;
        };
    }

    /** The world offset of an upright offset of a plant on face {@code f}. */
    public static BlockPos toWorld(Direction f, int x, int y, int z) {
        return new BlockPos(wx(f, x, y, z), wy(f, x, y, z), wz(f, x, y, z));
    }

    // ------------------------------------------------------------------ world -> canonical (the inverse)

    public static int cx(Direction f, int x, int y, int z) {
        return switch (f) {
            case EAST -> -y;
            case WEST -> y;
            default -> x;
        };
    }

    public static int cy(Direction f, int x, int y, int z) {
        return switch (f) {
            case DOWN -> -y;
            case NORTH -> -z;
            case SOUTH -> z;
            case EAST -> x;
            case WEST -> -x;
            default -> y;
        };
    }

    public static int cz(Direction f, int x, int y, int z) {
        return switch (f) {
            case DOWN -> -z;
            case NORTH -> y;
            case SOUTH -> -y;
            default -> z;
        };
    }

    /** Turns a vector of the upright frame into the world frame (in place). */
    public static Vector3f toWorld(Direction f, Vector3f v) {
        float x = v.x, y = v.y, z = v.z;
        return switch (f) {
            case DOWN -> v.set(x, -y, -z);
            case NORTH -> v.set(x, z, -y);
            case SOUTH -> v.set(x, -z, y);
            case EAST -> v.set(y, -x, z);
            case WEST -> v.set(-y, x, z);
            default -> v;
        };
    }

    /**
     * The block model rotation of a face (blockstate {@code x} and {@code y} in degrees) that turns an upright model to
     * point away from the face, like the amethyst cluster's.
     */
    public static int modelX(Direction f) {
        return switch (f) {
            case UP -> 0;
            case DOWN -> 180;
            default -> 90;
        };
    }

    public static int modelY(Direction f) {
        return switch (f) {
            case SOUTH -> 180;
            case EAST -> 90;
            case WEST -> 270;
            default -> 0;
        };
    }
}
