package org.overengineer.bettacraft.aquarist;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.PathNavigationRegion;
import net.minecraft.world.level.pathfinder.BinaryHeap;
import net.minecraft.world.level.pathfinder.Node;
import net.minecraft.world.level.pathfinder.Path;
import net.minecraft.world.level.pathfinder.PathFinder;

/**
 * M80.3: the hired aquarist's search for a way (an A* over his nodes, {@link AquaristNodes}).
 * <p>
 * Why not vanilla's: it sets the walked distance of a node each time a neighbour looks at it, also when that way to it is not
 * the better one, so on a long detour (a yard whose gate is on the far side) the walked distances grow far beyond the real
 * ones and the range cuts the search off before it gets through the gate. Here a node keeps the walked distance of its best way.
 * The rest is the same idea: several targets (the places he may stand at), the distance to the nearest as the estimate
 * (weighted by {@link #GREED} like vanilla, which finds a good way with far fewer nodes than an exact search), a node budget, a
 * range; a climbing step straight up or down costs {@link AquaristNodes#CLIMB_MALUS} more than a walking step (he takes
 * stairs where both lead there). Without a way to a target the way to the node nearest to one comes back, marked as not
 * reaching it (it is never walked, the work only reads where it ends).
 */
public class AquaristPathFinder extends PathFinder {
    /** The weight of the estimate (vanilla's 1.5). */
    static final float GREED = 1.5F;

    private final AquaristNodes nodes;
    private final int maxVisited;
    private final BinaryHeap open = new BinaryHeap();
    private final Node[] neighbours = new Node[32];

    public AquaristPathFinder(AquaristNodes nodes, int maxVisited) {
        super(nodes, maxVisited);
        this.nodes = nodes;
        this.maxVisited = maxVisited;
    }

    @Override
    protected float distance(Node a, Node b) {
        float d = a.distanceTo(b);
        return a.x == b.x && a.z == b.z && a.y != b.y ? d + AquaristNodes.CLIMB_MALUS : d; // a step on a ladder
    }

    @Override
    @Nullable
    public Path findPath(PathNavigationRegion region, Mob mob, Set<BlockPos> targets, float maxRange, int accuracy, float budget) {
        open.clear();
        nodes.prepare(region, mob);
        try {
            Node start = nodes.getStart();
            if (start == null || targets.isEmpty()) return null;
            List<BlockPos> goals = new ArrayList<>(targets);
            start.g = 0F;
            start.walkedDistance = 0F;
            start.h = nearest(start, goals) * GREED;
            start.f = start.h;
            open.insert(start);
            Node best = start;
            float bestDist = nearest(start, goals);
            int limit = (int) (maxVisited * budget), pops = 0;
            while (!open.isEmpty() && ++pops < limit) {
                Node n = open.pop();
                n.closed = true;
                for (BlockPos t : goals) if (n.distanceManhattan(t) <= accuracy) return path(n, t, true);
                if (n.distanceTo(start) >= maxRange) continue;
                int k = nodes.getNeighbors(neighbours, n);
                for (int i = 0; i < k; i++) {
                    Node m = neighbours[i];
                    if (m.closed) continue;
                    float step = distance(n, m);
                    float walked = n.walkedDistance + step;
                    if (walked >= maxRange) continue;
                    float g = n.g + step + m.costMalus;
                    if (m.inOpenSet() && g >= m.g) continue;
                    m.cameFrom = n;
                    m.g = g;
                    m.walkedDistance = walked;
                    float d = nearest(m, goals);
                    m.h = d * GREED;
                    if (m.inOpenSet()) {
                        open.changeCost(m, m.g + m.h);
                    } else {
                        m.f = m.g + m.h;
                        open.insert(m);
                    }
                    if (d < bestDist) {
                        bestDist = d;
                        best = m;
                    }
                }
            }
            return path(best, nearestTarget(best, goals), false);
        } finally {
            nodes.done();
        }
    }

    private static float nearest(Node n, List<BlockPos> goals) {
        float best = Float.MAX_VALUE;
        for (BlockPos t : goals) best = Math.min(best, n.distanceTo(t));
        return best;
    }

    private static BlockPos nearestTarget(Node n, List<BlockPos> goals) {
        BlockPos best = goals.getFirst();
        float bd = Float.MAX_VALUE;
        for (BlockPos t : goals) {
            float d = n.distanceTo(t);
            if (d < bd) {
                bd = d;
                best = t;
            }
        }
        return best;
    }

    private static Path path(Node end, BlockPos target, boolean reached) {
        List<Node> list = new ArrayList<>();
        for (Node n = end; n != null; n = n.cameFrom) list.add(0, n);
        return new Path(list, target, reached);
    }
}
