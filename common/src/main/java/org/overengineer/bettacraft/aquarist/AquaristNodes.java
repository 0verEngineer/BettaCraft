package org.overengineer.bettacraft.aquarist;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.FenceGateBlock;
import net.minecraft.world.level.block.LadderBlock;
import net.minecraft.world.level.block.TrapDoorBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.pathfinder.Node;
import net.minecraft.world.level.pathfinder.PathType;
import net.minecraft.world.level.pathfinder.PathfindingContext;
import net.minecraft.world.level.pathfinder.WalkNodeEvaluator;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.overengineer.bettacraft.tank.TankBlock;

/**
 * The hired aquarist's nodes: vanilla's ground nodes with three changes.
 * <ul>
 * <li>M69.5: a tank block is a wall (its collision is only the glass, vanilla would count it as passable).</li>
 * <li>M80.3: a closed wooden fence gate is a door he opens ({@link AquaristDoors}); vanilla counts every fence gate as a fence.
 * Wooden doors are vanilla's (the navigation may open doors); iron doors and iron trapdoors stay walls.</li>
 * <li>M80.3: ladders, vines, scaffolding and the other climbable blocks lead up and down: a node in a climbable block has the
 * climbable block above and below as neighbours, a climbable block in the floor next to a node is a way down, and a closed
 * wooden trapdoor on top of a ladder counts as part of the ladder (he opens it). A climbing step costs a few walking steps
 * ({@link #CLIMB_MALUS}, added by {@link AquaristPathFinder}), so he takes stairs where both lead there.</li>
 * </ul>
 * It also counts the nodes a search visits (the diagnosis {@code /bettacraft aquarist path} and the debug log show them).
 */
public class AquaristNodes extends WalkNodeEvaluator {
    /** The extra cost of one climbing step straight up or down (a walking step costs 1). */
    public static final float CLIMB_MALUS = 2.0F;
    private final BlockPos.MutableBlockPos at = new BlockPos.MutableBlockPos();
    /** Nodes expanded by the last search (each visited node once). */
    public int visited;

    @Override
    public void prepare(net.minecraft.world.level.PathNavigationRegion level, net.minecraft.world.entity.Mob mob) {
        super.prepare(level, mob);
        visited = 0;
    }

    @Override
    public PathType getPathType(PathfindingContext context, int x, int y, int z) {
        BlockState s = context.getBlockState(at.set(x, y, z));
        if (s.getBlock() instanceof TankBlock) return PathType.BLOCKED;
        if (s.getBlock() instanceof FenceGateBlock && !s.getValue(FenceGateBlock.OPEN) && canOpenDoors()) return PathType.WALKABLE_DOOR;
        return super.getPathType(context, x, y, z);
    }

    @Override
    public Node getStart() {
        // on a ladder (not on the ground) vanilla starts the way at the ground below; he starts where he hangs
        if (mob.onClimbable() && !mob.onGround()) {
            BlockPos p = mob.blockPosition();
            if (climbable(currentContext.level(), p)) return getStartNode(p);
        }
        return super.getStart();
    }

    @Override
    public int getNeighbors(Node[] out, Node node) {
        visited++;
        int n = super.getNeighbors(out, node);
        BlockGetter level = currentContext.level();
        BlockPos here = new BlockPos(node.x, node.y, node.z);
        boolean inClimbable = climbable(level, here);
        // up: from a climbable block (or from the ground just under one) into the climbable block above
        BlockPos up = here.above();
        if ((inClimbable || standsOnGround(level, here)) && climbable(level, up) && headRoom(level, up)) n = add(out, n, climbNode(up));
        // down: into the climbable block below
        BlockPos down = here.below();
        if (climbable(level, down) && headRoom(level, down)) n = add(out, n, climbNode(down));
        // a way down from the floor: the climbable block in the floor next to this node (the top of a ladder in a hole)
        if (!inClimbable || standsOnGround(level, here)) {
            for (Direction d : Direction.Plane.HORIZONTAL) {
                BlockPos side = here.relative(d);
                BlockPos below = side.below();
                if (!passable(level, side) || !climbable(level, below) || !headRoom(level, below)) continue;
                n = add(out, n, climbNode(below));
            }
        }
        return n;
    }

    private int add(Node[] out, int n, Node node) {
        if (node == null || node.closed || n >= out.length) return n;
        for (int i = 0; i < n; i++) if (out[i] == node) return n;
        out[n++] = node;
        return n;
    }

    private Node climbNode(BlockPos p) {
        Node node = getNode(p.getX(), p.getY(), p.getZ());
        if (node.type == PathType.BLOCKED || node.costMalus < 0F) { // vanilla saw a fall too deep or no floor: on the ladder it is a way
            node.type = PathType.OPEN;
            node.costMalus = 0F;
        }
        return node;
    }

    /** Whether the block at {@code p} is climbed (also a closed wooden trapdoor on a ladder: he opens it). */
    boolean climbable(BlockGetter level, BlockPos p) {
        BlockState s = level.getBlockState(p);
        if (s.isAir()) return false;
        if (s.getBlock() instanceof TrapDoorBlock) return trapdoorOnLadder(level, p, s);
        return org.overengineer.bettacraft.platform.Platform.get().isClimbable(s, mob.level(), p, mob);
    }

    /** A wooden trapdoor right above a ladder of the same facing: open, it is part of the ladder (vanilla's rule). */
    static boolean trapdoorOnLadder(BlockGetter level, BlockPos p, BlockState s) {
        if (!s.is(BlockTags.WOODEN_TRAPDOORS)) return false;
        BlockState below = level.getBlockState(p.below());
        return below.is(Blocks.LADDER) && below.getValue(LadderBlock.FACING) == s.getValue(TrapDoorBlock.FACING);
    }

    /** Whether he fits upright at {@code p}: the block and the one above it leave his body free (or are climbed). */
    private boolean headRoom(BlockGetter level, BlockPos p) {
        return passable(level, p) && passable(level, p.above());
    }

    /** Whether the block does not stand in his way (no collision in the middle of the block, or one he climbs or opens). */
    private boolean passable(BlockGetter level, BlockPos p) {
        BlockState s = level.getBlockState(p);
        if (s.isAir()) return true;
        if (s.getBlock() instanceof TankBlock) return false;
        if (s.getBlock() instanceof TrapDoorBlock) return s.is(BlockTags.WOODEN_TRAPDOORS) || s.getValue(TrapDoorBlock.OPEN);
        if (s.is(Blocks.SCAFFOLDING) || s.is(BlockTags.CLIMBABLE)) return true;
        VoxelShape shape = s.getCollisionShape(level, p, CollisionContext.empty());
        if (shape.isEmpty()) return true;
        // only a thin plate at a side (a ladder, an open trapdoor, a door): the middle of the block is free
        return !shape.bounds().intersects(0.3, 0.0, 0.3, 0.7, 1.0, 0.7);
    }

    /** Whether something under {@code p} carries him (he stands there and can jump onto a ladder above). */
    private static boolean standsOnGround(BlockGetter level, BlockPos p) {
        BlockPos b = p.below();
        VoxelShape shape = level.getBlockState(b).getCollisionShape(level, b, CollisionContext.empty());
        return !shape.isEmpty() && shape.max(Direction.Axis.Y) >= 0.5;
    }
}
