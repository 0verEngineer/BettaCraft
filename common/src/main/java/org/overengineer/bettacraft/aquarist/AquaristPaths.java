package org.overengineer.bettacraft.aquarist;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.pathfinder.Node;
import net.minecraft.world.level.pathfinder.Path;
import net.minecraft.world.level.pathfinder.PathType;
import net.minecraft.world.level.pathfinder.WalkNodeEvaluator;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.overengineer.bettacraft.tank.TankBlock;
import org.overengineer.bettacraft.tank.TankData;
import org.overengineer.bettacraft.tank.TankInhabitants;

/**
 * M80.3 (part A): where the hired aquarist stands to work and how he finds the way there.
 * <p>
 * The places he stands at (F0.1): around a block (his breeding basin, his chest, a water source) every place within
 * {@link #BLOCK_REACH} of its middle, around a tank every place in {@link AquaristWork#reach} outside the tank, each with floor
 * under it, room for his body and a free line from his eyes to the block or the glass. The way goes to the best of them he can
 * reach (vanilla's search to several targets): not to the block itself (the ground navigation lifted a solid target on top of
 * it and walked to the nearest point in a straight line, through a wall) and not to the place nearest in a straight line.
 * <p>
 * The search (F3): with the normal node budget first; only when that finds no way to the end, once more with
 * {@link #RETRY_BUDGET} times the nodes and {@link #RETRY_RANGE} times the range. A way that does not reach a place is never
 * walked (F0.2: it ended at the wall nearest to the target); the work complains at once, with where he stands (F4).
 */
public final class AquaristPaths {
    /** How far from a block's middle he works at it (his arrival at the workplace counts at 2.6 blocks). */
    public static final double BLOCK_REACH = 2.5;
    public static final float RETRY_BUDGET = 4F, RETRY_RANGE = 2F;
    /** Most places one search aims at (a big tank has hundreds; they are thinned out evenly). */
    static final int MAX_SPOTS = 128;

    private AquaristPaths() {}

    /** One search: the way (null: none at all), whether it reaches a place, the nodes visited and where it ends. */
    public record Result(@Nullable Path path, boolean complete, int visited, boolean retried, BlockPos end, int spots) {
        public int nodes() {
            return path == null ? 0 : path.getNodeCount();
        }
    }

    // ------------------------------------------------------------------ places to stand

    /** The places to stand at when working at the block {@code target} (his basin, his chest, a water source). */
    public static Set<BlockPos> spotsAt(ServerLevel level, AquaristEntity npc, BlockPos target) {
        List<BlockPos> all = new ArrayList<>(), seen = new ArrayList<>();
        Vec3 mid = Vec3.atCenterOf(target);
        for (BlockPos p : BlockPos.betweenClosed(target.offset(-2, -3, -2), target.offset(2, 2, 2))) {
            if (p.equals(target) || !level.isLoaded(p)) continue;
            double floor = floorAt(level, npc, p);
            if (Double.isNaN(floor)) continue;
            Vec3 feet = new Vec3(p.getX() + 0.5, floor, p.getZ() + 0.5);
            if (feet.distanceTo(mid) > BLOCK_REACH) continue;
            BlockPos q = p.immutable();
            all.add(q);
            if (sees(level, npc, feet, mid, target, null)) seen.add(q);
        }
        return thin(seen.isEmpty() ? all : seen);
    }

    /** The places to stand at when working at a tank: in its reach, outside the glass, seeing the glass. */
    public static Set<BlockPos> spotsAtTank(ServerLevel level, AquaristEntity npc, TankData t) {
        List<BlockPos> all = new ArrayList<>(), seen = new ArrayList<>();
        AABB reach = AquaristWork.reach(t), box = TankInhabitants.tankBox(t);
        AABB inside = reach.deflate(0.15);
        BlockPos lo = BlockPos.containing(reach.minX, reach.minY - 1, reach.minZ), hi = BlockPos.containing(reach.maxX, reach.maxY, reach.maxZ);
        for (BlockPos p : BlockPos.betweenClosed(lo, hi)) {
            if (t.contains(p) || !level.isLoaded(p)) continue;
            double floor = floorAt(level, npc, p);
            if (Double.isNaN(floor)) continue;
            Vec3 feet = new Vec3(p.getX() + 0.5, floor, p.getZ() + 0.5);
            if (!inside.contains(feet) || box.contains(feet)) continue;
            BlockPos q = p.immutable();
            all.add(q);
            Vec3 eye = feet.add(0, npc.getEyeHeight(), 0);
            Vec3 glass = new Vec3(clamp(eye.x, box.minX + 0.05, box.maxX - 0.05), clamp(eye.y, box.minY + 0.05, box.maxY - 0.05),
                    clamp(eye.z, box.minZ + 0.05, box.maxZ - 0.05));
            if (sees(level, npc, feet, glass, null, t)) seen.add(q);
        }
        return thin(seen.isEmpty() ? all : seen);
    }

    /**
     * The height of the floor he stands on at {@code p} (feet), NaN when he cannot stand there: the place must be one his nodes
     * stand on (vanilla's path type: walkable, a door, the edge of water ...; not air, water, a wall or a tank), with room for
     * his body above the floor.
     */
    static double floorAt(ServerLevel level, AquaristEntity npc, BlockPos p) {
        if (level.getBlockState(p).getBlock() instanceof TankBlock) return Double.NaN;
        PathType type = npc.getNavigation().getNodeEvaluator().getPathType(npc, p);
        if (type == PathType.OPEN || type == PathType.WATER || type == PathType.BLOCKED || type == PathType.LAVA || npc.getPathfindingMalus(type) < 0) {
            return Double.NaN;
        }
        double floor = WalkNodeEvaluator.getFloorLevel(level, p);
        if (floor < p.getY() - 0.5) return Double.NaN; // nothing under it
        double w = npc.getBbWidth() / 2 - 0.01;
        AABB body = new AABB(p.getX() + 0.5 - w, floor + 0.01, p.getZ() + 0.5 - w, p.getX() + 0.5 + w, floor + npc.getBbHeight(), p.getZ() + 0.5 + w);
        return level.noCollision(body) ? floor : Double.NaN;
    }

    /** A free line from his eyes at {@code feet} to {@code point} (it may end at the target block or the tank's glass). */
    private static boolean sees(ServerLevel level, AquaristEntity npc, Vec3 feet, Vec3 point, @Nullable BlockPos target, @Nullable TankData t) {
        Vec3 eye = feet.add(0, npc.getEyeHeight(), 0);
        BlockHitResult hit = level.clip(new ClipContext(eye, point, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, npc));
        if (hit.getType() == HitResult.Type.MISS) return true;
        BlockPos at = hit.getBlockPos();
        if (target != null && at.equals(target)) return true;
        if (t != null && t.contains(at)) return true;
        return hit.getLocation().distanceTo(point) < 0.3;
    }

    /** Whether he sees the block {@code target} from where he stands now (arrival at the workplace, the chest, a water source). */
    public static boolean seesBlock(ServerLevel level, AquaristEntity npc, BlockPos target) {
        return sees(level, npc, npc.position(), Vec3.atCenterOf(target), target, null);
    }

    /** Whether he sees the glass of the tank from where he stands now (arrival at a tank). */
    public static boolean seesTank(ServerLevel level, AquaristEntity npc, TankData t) {
        AABB box = TankInhabitants.tankBox(t);
        Vec3 eye = npc.getEyePosition();
        Vec3 glass = new Vec3(clamp(eye.x, box.minX + 0.05, box.maxX - 0.05), clamp(eye.y, box.minY + 0.05, box.maxY - 0.05),
                clamp(eye.z, box.minZ + 0.05, box.maxZ - 0.05));
        return sees(level, npc, npc.position(), glass, null, t);
    }

    private static double clamp(double v, double lo, double hi) {
        return Math.max(lo, Math.min(hi, v));
    }

    /** At most {@link #MAX_SPOTS}, spread evenly over all of them (the order of the box: deterministic). */
    private static Set<BlockPos> thin(List<BlockPos> spots) {
        Set<BlockPos> out = new LinkedHashSet<>();
        if (spots.size() <= MAX_SPOTS) {
            out.addAll(spots);
            return out;
        }
        double step = spots.size() / (double) MAX_SPOTS;
        for (int i = 0; i < MAX_SPOTS; i++) out.add(spots.get((int) (i * step)));
        return out;
    }

    // ------------------------------------------------------------------ the search

    /** The way to the best place of {@code spots} he can reach: the normal search, and once a bigger one when it falls short. */
    public static Result find(ServerLevel level, AquaristEntity npc, Set<BlockPos> spots) {
        BlockPos at = npc.blockPosition();
        if (!(npc.getNavigation() instanceof AquaristNavigation nav) || spots.isEmpty()) return new Result(null, false, 0, false, at, spots.size());
        if (spots.contains(at)) { // he stands on one already
            Path here = nav.search(Set.of(at), 1F, 4F);
            if (here != null && here.canReach()) return new Result(here, true, nav.nodes().visited, false, at, spots.size());
        }
        float range = (float) npc.getAttributeValue(Attributes.FOLLOW_RANGE);
        Path p = nav.search(spots, 1F, range);
        int visited = nav.nodes().visited;
        boolean retried = false;
        if (p == null || !p.canReach()) {
            retried = true;
            Path q = nav.search(spots, RETRY_BUDGET, range * RETRY_RANGE);
            visited += nav.nodes().visited;
            if (q != null && (q.canReach() || p == null)) p = q;
        }
        BlockPos end = at;
        if (p != null && p.getNodeCount() > 0) {
            Node n = p.getEndNode();
            if (n != null) end = n.asBlockPos();
        }
        Result r = new Result(p, p != null && p.canReach(), visited, retried, end, spots.size());
        if (org.overengineer.bettacraft.debug.LogArea.AQUARIST.debug) org.overengineer.bettacraft.debug.LogArea.AQUARIST.debug(
                "aquarist {} path from {} to {} places: {}, {} nodes, {} visited{}, ends at {}", npc.getUUID(), at, r.spots(),
                r.complete() ? "complete" : "NO WAY", r.nodes(), r.visited(), r.retried() ? " (also with the bigger search)" : "", r.end());
        return r;
    }
}
