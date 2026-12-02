package org.overengineer.bettacraft.pond.feature;

import java.util.Locale;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.Vec3;

/**
 * M74: the three water features of a pond. The geometry is given for a feature facing north (its water leaves towards -z) in
 * sixteenths and turned with the block ({@link #at}).
 * <ul>
 * <li>{@link #SPOUT}: a stone head on the wall at the pond's edge; a jet arcs from its nozzle into the pond. Pipes join its back,
 * top and bottom.</li>
 * <li>{@link #WATERFALL}: an overflow stone; a sheet of water runs over its front lip and falls into the pond, foaming where it
 * lands. Steps of them make a cascade (a running stone feeds a waterfall stone in the column in front of it, up to
 * {@link #CASCADE_DROP} blocks lower). Pipes join its back and bottom.</li>
 * <li>{@link #FOUNTAIN}: a fountain standing in the pond (waterlogged); a jet rises above the surface and falls back in four
 * arcs. Pipes join its bottom and sides.</li>
 * </ul>
 */
public enum WaterFeatureKind {
    SPOUT(1.0, new Vec3(8, 7, 0.5)),
    WATERFALL(1.0, new Vec3(8, 10, 0)),
    FOUNTAIN(1.5, new Vec3(8, 13, 8));

    /** Blocks a waterfall's water may fall to reach the next stone of a cascade. */
    public static final int CASCADE_DROP = 4;
    /** Blocks a spout's or waterfall's water may fall to reach the pond. */
    public static final int MAX_DROP = 6;

    private final double weight;
    private final Vec3 outlet;

    WaterFeatureKind(double weight, Vec3 outlet) {
        this.weight = weight;
        this.outlet = outlet;
    }

    /** How much it aerates at full flow, against a spout (a cascade adds half of it per further stone, see {@link PondWaterFeatures}). */
    public double weight() {
        return weight;
    }

    public String key() {
        return name().toLowerCase(Locale.ROOT);
    }

    /** Where its water leaves the block, in block coordinates (0..1) for a feature facing {@code facing}. */
    public Vec3 outlet(Direction facing) {
        return at(outlet.scale(1 / 16.0), facing);
    }

    /** A point given for a north-facing block (block coordinates 0..1) turned to {@code facing}. */
    public static Vec3 at(Vec3 p, Direction facing) {
        double x = p.x - 0.5, z = p.z - 0.5;
        return switch (facing) {
            case SOUTH -> new Vec3(0.5 - x, p.y, 0.5 - z);
            case WEST -> new Vec3(0.5 + z, p.y, 0.5 - x);
            case EAST -> new Vec3(0.5 - z, p.y, 0.5 + x);
            default -> p;
        };
    }

    /** Whether pipes join this feature on its side {@code side} (facing {@code facing}: where the water goes). */
    public boolean pipeSide(Direction facing, Direction side) {
        return switch (this) {
            case SPOUT -> side == facing.getOpposite() || side.getAxis() == Direction.Axis.Y;
            case WATERFALL -> side == facing.getOpposite() || side == Direction.DOWN;
            case FOUNTAIN -> side != Direction.UP;
        };
    }
}
