package org.overengineer.bettacraft.aquarist;

import java.util.Set;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.navigation.GroundPathNavigation;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.PathNavigationRegion;
import net.minecraft.world.level.pathfinder.Path;
import net.minecraft.world.level.pathfinder.PathFinder;

/**
 * M80.3: the hired aquarist's navigation. Vanilla's ground navigation with his nodes ({@link AquaristNodes}: tanks are walls,
 * wooden doors and fence gates are ways, ladders lead up and down), his own search ({@link AquaristPathFinder}: long detours, a
 * climbing step costs more than a walking step), the path followed also while he hangs on a ladder (vanilla only follows it on
 * the ground), and {@link #search}:
 * a search that does not touch the path he follows, with a node budget and a range of its own (the second, bigger search when
 * the first found no way to the end).
 */
public class AquaristNavigation extends GroundPathNavigation {
    /** Set by {@link #createPathFinder} (called by the super constructor, so no initializer here). */
    private PathFinder finder;
    private AquaristNodes nodes;

    public AquaristNavigation(Mob mob, Level level) {
        super(mob, level);
        setCanOpenDoors(true);
        setCanFloat(true);
    }

    @Override
    protected PathFinder createPathFinder(int maxVisitedNodes) {
        nodes = new AquaristNodes();
        nodes.setCanPassDoors(true);
        nodes.setCanOpenDoors(true);
        nodeEvaluator = nodes;
        finder = new AquaristPathFinder(nodes, maxVisitedNodes);
        return finder;
    }

    /** On a ladder he follows the path too (vanilla's ground navigation only on the ground, in water or riding). */
    @Override
    protected boolean canUpdatePath() {
        return super.canUpdatePath() || mob.onClimbable();
    }

    /** Whether he follows a path of {@link #search} (block changes near it do not make vanilla look for its own target again). */
    private boolean own;
    /** A block next to his own path changed since he set out (a door shut, a block placed): the work looks for the way again. */
    public boolean changed;

    /** Follows a path of {@link #search}. */
    public boolean follow(Path p, double speed) {
        own = true;
        changed = false;
        return super.moveTo(p, speed);
    }

    /** Whether the path he follows now is one of {@link #search}. */
    public boolean followsOwn() {
        return own && !isDone();
    }

    @Override
    @Nullable
    protected Path createPath(Set<BlockPos> targets, int regionOffset, boolean offsetUpward, int accuracy, float followRange) {
        own = false; // a vanilla target (a walk home, to the bed, away from a monster)
        return super.createPath(targets, regionOffset, offsetUpward, accuracy, followRange);
    }

    /** {@link AquaristDoors} opens or closes a door on his path: not a reason to look for the way again. */
    boolean quiet;

    @Override
    public void recomputePath() {
        if (quiet) return;
        if (own) {
            changed = true; // his work looks for the way to the same places again; vanilla would only know one block of them
            return;
        }
        super.recomputePath();
    }

    @Override
    public void stop() {
        super.stop();
        own = false;
    }

    /** The nodes of his searches (the visited count of the last one). */
    public AquaristNodes nodes() {
        return nodes;
    }

    /**
     * A way to one of {@code targets} (each reached exactly: accuracy 0) with {@code budget} times the node budget and up to
     * {@code range} blocks of walking; does not change the path he follows (null: no start, nothing loaded).
     */
    @Nullable
    public Path search(Set<BlockPos> targets, float budget, float range) {
        if (targets.isEmpty() || mob.getY() < level.getMinY()) return null;
        BlockPos from = mob.blockPosition();
        int r = (int) (range + 8);
        PathNavigationRegion region = new PathNavigationRegion(level, from.offset(-r, -r, -r), from.offset(r, r, r));
        net.minecraft.util.profiling.Profiler.get().push("bettacraft_aquarist_path");
        try {
            return finder.findPath(region, mob, targets, range, 0, budget);
        } finally {
            net.minecraft.util.profiling.Profiler.get().pop();
        }
    }
}
