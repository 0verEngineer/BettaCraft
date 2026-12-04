package org.overengineer.bettacraft.client.render;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.phys.Vec3;
import org.overengineer.bettacraft.pond.feature.WaterFeatureBlock;
import org.overengineer.bettacraft.pond.feature.WaterFeatureBlockEntity;
import org.overengineer.bettacraft.pond.feature.WaterFeatureKind;

/**
 * M74: the shape of a running water feature's water on the client, shared by its renderer ({@link WaterFeatureRenderer}) and its
 * particles and sound ({@code WaterFeatureEffects}): the spout's arc, the waterfall's sheet from its lip down to the next stone or
 * the water, the fountain's jet and its four falling arcs. The height the water falls to is looked up in the world once a second
 * (cached per feature); the server's surface height is used when the column is not loaded.
 */
public final class WaterFeatureLook {
    private WaterFeatureLook() {}

    /** The full flow (mB per tick) of the look; the server's {@code ponds.waterFeatureFlow} default. */
    public static final double FULL_FLOW = 40.0;

    /** How strong the water runs: 0.35 at a trickle to 1 at the full flow. */
    public static double strength(WaterFeatureBlockEntity be) {
        return 0.35 + 0.65 * Math.min(1.0, be.flow() / FULL_FLOW);
    }

    public static Direction facing(WaterFeatureBlockEntity be) {
        BlockState s = be.getBlockState();
        return s.hasProperty(WaterFeatureBlock.FACING) ? s.getValue(WaterFeatureBlock.FACING) : Direction.NORTH;
    }

    /** What the water of a spout or waterfall lands on ({@link #dropTo}): a block, water, the channel of a notched waterfall stone. */
    public static final int SOLID = 0, WATER = 1, CHANNEL = 2;

    private record Drop(long time, double y, int type) {}

    private static final Map<WaterFeatureBlockEntity, Drop> DROPS = new WeakHashMap<>();

    /**
     * The world height the water of a spout or waterfall falls to in the column {@code dist} blocks in front of it (the top of the
     * first water, of the channel of a notched waterfall stone (a cascade), or of a block) and what it is ({@link #SOLID},
     * {@link #WATER}, {@link #CHANNEL}). Looked up once a second.
     */
    /** Height of the water in a waterfall stone's channel (block relative; its floor is at 10/16). */
    public static final double CHANNEL_Y = 10.7 / 16.0;

    public static synchronized double[] dropTo(WaterFeatureBlockEntity be, int dist) {
        Level level = be.getLevel();
        long now = level == null ? 0 : level.getGameTime();
        Drop d = DROPS.get(be);
        if (d == null || now - d.time() >= 20 || now < d.time()) {
            d = lookUp(be, dist, now);
            DROPS.put(be, d);
        }
        return new double[]{d.y(), d.type()};
    }

    private static Drop lookUp(WaterFeatureBlockEntity be, int dist, long now) {
        Level level = be.getLevel();
        BlockPos col = be.getBlockPos().relative(facing(be), dist);
        double fallback = Double.isNaN(be.surfaceY()) ? be.getBlockPos().getY() - 1.0 : be.surfaceY();
        if (level == null) return new Drop(now, fallback, WATER);
        for (int dy = 0; dy <= WaterFeatureKind.MAX_DROP + 2; dy++) {
            BlockPos p = col.below(dy);
            if (!level.isLoaded(p)) break;
            BlockState s = level.getBlockState(p);
            if (s.isAir()) continue;
            FluidState f = s.getFluidState();
            // M74: a notched waterfall stone takes the sheet through its notch: it ends on the water of its channel
            if (s.getBlock() instanceof WaterFeatureBlock b && b.kind() == WaterFeatureKind.WATERFALL && s.getValue(WaterFeatureBlock.NOTCH))
                return new Drop(now, p.getY() + CHANNEL_Y, CHANNEL);
            if (!f.isEmpty()) return new Drop(now, p.getY() + f.getHeight(level, p), WATER);
            return new Drop(now, p.getY() + Math.max(0.05, s.getShape(level, p).max(Direction.Axis.Y)), SOLID);
        }
        return new Drop(now, fallback, WATER);
    }

    /** The spout's nozzle (world). */
    public static Vec3 nozzle(WaterFeatureBlockEntity be) {
        BlockPos p = be.getBlockPos();
        return Vec3.atLowerCornerOf(p).add(WaterFeatureKind.SPOUT.outlet(facing(be)));
    }

    /** The spout's arc from its nozzle to the water ({@code n + 1} points, world). */
    public static List<Vec3> spoutArc(WaterFeatureBlockEntity be, int n) {
        Vec3 noz = nozzle(be);
        Direction f = facing(be);
        double s = strength(be);
        double reach = 0.45 + 0.85 * s;
        int dist = reach > 1.2 ? 2 : 1;
        double bottom = dropTo(be, dist)[0];
        double drop = Math.max(0.1, noz.y - bottom);
        List<Vec3> out = new ArrayList<>(n + 1);
        // a short rise out of the nozzle, then the fall: y = h0 + a t - drop' t^2 with the end at the surface
        double rise = 0.08 * s;
        for (int i = 0; i <= n; i++) {
            double t = i / (double) n;
            double y = rise * 4 * t * (1 - t) - drop * t * t;
            out.add(noz.add(f.getStepX() * reach * t, y, f.getStepZ() * reach * t));
        }
        return out;
    }

    /** The waterfall's lip: the middle of its front edge (world) and the half width of the sheet. */
    public static Vec3 lip(WaterFeatureBlockEntity be) {
        return Vec3.atLowerCornerOf(be.getBlockPos()).add(WaterFeatureKind.WATERFALL.outlet(facing(be)));
    }

    public static final double SHEET_HALF = 6 / 16.0;

    /**
     * M75: the waterfall's sheet (world): {@code p0} on the channel water at the lip, {@code p1} the bend a little out and down,
     * {@code p2} where it falls straight, {@code p3} its foot (the next stone or the water), {@code rings} where the rings spread;
     * {@code drop} as {@link #dropTo}. Shared by the renderer and the M74/M75 smoke's views.
     */
    public record Sheet(Vec3 p0, Vec3 p1, Vec3 p2, Vec3 p3, Vec3 rings, double[] drop) {}

    public static Sheet sheet(WaterFeatureBlockEntity be) {
        Direction f = facing(be);
        Vec3 lip = lip(be);
        double[] drop = dropTo(be, 1);
        double s = strength(be);
        Vec3 out = new Vec3(f.getStepX(), 0, f.getStepZ());
        Vec3 lipTop = new Vec3(lip.x, be.getBlockPos().getY() + CHANNEL_Y, lip.z);
        double bottom = Math.min(lip.y - 0.05, drop[0]);
        double push = 0.06 + 0.1 * s;
        Vec3 p0 = lipTop.add(out.scale(-0.02));
        Vec3 p1 = lip.add(out.scale(push * 0.6)).add(0, -0.06, 0);
        Vec3 p2 = lip.add(out.scale(push)).add(0, -0.2, 0);
        Vec3 p3 = new Vec3(p2.x, bottom, p2.z);
        return new Sheet(p0, p1, p2, p3, p3.add(out.scale(0.22)), drop);
    }

    /** The fountain's jet: its foot (world), its height, and where its four arcs come down (their foot height). */
    public static Vec3 fountainFoot(WaterFeatureBlockEntity be) {
        BlockPos p = be.getBlockPos();
        double top = p.getY() + 13 / 16.0;
        double surface = be.surfaceY();
        return new Vec3(p.getX() + 0.5, Double.isNaN(surface) ? top : Math.max(top, surface), p.getZ() + 0.5);
    }

    public static double fountainHeight(WaterFeatureBlockEntity be) {
        return 0.5 + 1.3 * strength(be);
    }

    /** One of the fountain's four falling arcs (along {@code d}) from the top of the jet down to its foot height. */
    public static List<Vec3> fountainArc(WaterFeatureBlockEntity be, Direction d, int n) {
        Vec3 foot = fountainFoot(be);
        double h = fountainHeight(be);
        double r = 0.35 + 0.3 * strength(be);
        List<Vec3> out = new ArrayList<>(n + 1);
        for (int i = 0; i <= n; i++) {
            double t = i / (double) n;
            // up a little further out of the top, then down to the surface
            double y = foot.y + h + 0.12 * h * 4 * t * (1 - t) * 0.5 - h * t * t;
            out.add(new Vec3(foot.x + d.getStepX() * r * t, y, foot.z + d.getStepZ() * r * t));
        }
        return out;
    }
}
