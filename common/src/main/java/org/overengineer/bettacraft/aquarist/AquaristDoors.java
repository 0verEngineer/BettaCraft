package org.overengineer.bettacraft.aquarist;

import java.util.Iterator;
import java.util.LinkedHashSet;
import java.util.Set;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.FenceGateBlock;
import net.minecraft.world.level.block.TrapDoorBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.gameevent.GameEvent;
import net.minecraft.world.level.pathfinder.Node;
import net.minecraft.world.level.pathfinder.Path;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * M80.3 (F2, F14): the hired aquarist opens the wooden doors, fence gates and the wooden trapdoors on top of ladders that lie on
 * his way when he gets to them, and closes each one he opened behind him once he is two blocks past it and nobody stands in it
 * (like a villager). Iron doors and iron trapdoors stay shut (his nodes never lead through them). M84.2 (point 11): every door
 * his way goes through is closed behind him, also one that was open before; as soon as his body has left it, he is 1.5 blocks away
 * and his way does not lead through it again; both wings of a double door together (F15 a); the doors he holds open are saved with
 * him (after a load or a chunk reload he closes them at once; before, a door stayed open for good).
 */
public final class AquaristDoors {
    /** How near (block centre to his middle) he opens a door on his way, and how far he is when he closes it again. */
    static final double OPEN_AT = 1.9, CLOSE_AT = 1.5;

    private final Set<BlockPos> opened = new LinkedHashSet<>();
    /** Doors he opened since he was created (GameTests). */
    public int openedCount;

    /** One tick: opens what is next on his way, closes what he passed. */
    void tick(ServerLevel level, AquaristEntity npc) {
        AquaristNavigation nav = npc.getNavigation() instanceof AquaristNavigation n ? n : null;
        Path path = npc.getNavigation().getPath();
        if (path != null && !path.isDone()) {
            int from = Math.max(0, path.getNextNodeIndex() - 1), to = Math.min(path.getNodeCount(), path.getNextNodeIndex() + 3);
            for (int i = from; i < to; i++) {
                Node node = path.getNode(i);
                BlockPos p = new BlockPos(node.x, node.y, node.z);
                boolean vertical = i > 0 && path.getNode(i - 1).y != node.y || i + 1 < path.getNodeCount() && path.getNode(i + 1).y != node.y;
                tryOpen(level, npc, nav, p, vertical);
                tryOpen(level, npc, nav, p.above(), vertical);
            }
        }
        if (opened.isEmpty()) return;
        Vec3 mid = npc.position().add(0, npc.getBbHeight() / 2, 0);
        for (Iterator<BlockPos> it = opened.iterator(); it.hasNext(); ) {
            BlockPos p = it.next();
            BlockState s = level.getBlockState(p);
            if (!openable(s) || !isOpen(s)) { // gone, or somebody shut it
                it.remove();
                continue;
            }
            // M84.2 follow-up: standing still beside the door (he works at a tank just behind it) he shuts it as soon as he is out
            // of its box; while walking the distance keeps it open a moment longer, so it never swings into him
            boolean walking = path != null && !path.isDone();
            if (npc.isAlive() && !npc.isRemoved() && (walking && Vec3.atCenterOf(p).distanceTo(mid) < CLOSE_AT
                    || npc.getBoundingBox().inflate(0.05).intersects(doorBox(p, s)) || ahead(path, p))) continue;
            if (occupied(level, p, s)) continue;
            set(level, npc, nav, p, s, false);
            it.remove();
        }
    }

    /** The block box of a door (both halves) or gate. */
    private static AABB doorBox(BlockPos p, BlockState s) {
        return new AABB(p).expandTowards(0, s.getBlock() instanceof DoorBlock ? 1 : 0, 0);
    }

    /** M84.2: whether the rest of his way goes through this door again (then it stays open until he is through). */
    private static boolean ahead(@Nullable Path path, BlockPos p) {
        if (path == null || path.isDone()) return false;
        for (int i = path.getNextNodeIndex(); i < path.getNodeCount(); i++) {
            Node n = path.getNode(i);
            if (n.x == p.getX() && n.z == p.getZ() && (n.y == p.getY() || n.y == p.getY() + 1 || n.y + 1 == p.getY())) return true;
        }
        return false;
    }

    /** M84.2 (point 11): saves the doors he holds open (closed after a load). */
    public net.minecraft.nbt.ListTag save() {
        net.minecraft.nbt.ListTag l = new net.minecraft.nbt.ListTag();
        for (BlockPos p : opened) l.add(net.minecraft.nbt.LongTag.valueOf(p.asLong()));
        return l;
    }

    public void load(net.minecraft.nbt.ListTag l) {
        opened.clear();
        for (int i = 0; i < l.size(); i++) if (l.get(i) instanceof net.minecraft.nbt.LongTag t) opened.add(BlockPos.of(t.getAsLong()));
    }

    /** Closes every door he opened at once (he leaves, is removed). */
    void closeAll(ServerLevel level, AquaristEntity npc) {
        AquaristNavigation nav = npc.getNavigation() instanceof AquaristNavigation n ? n : null;
        for (BlockPos p : opened) {
            BlockState s = level.getBlockState(p);
            if (openable(s) && isOpen(s) && !occupied(level, p, s)) set(level, npc, nav, p, s, false);
        }
        opened.clear();
    }

    /** The doors he holds open now (GameTests). */
    public Set<BlockPos> open() {
        return opened;
    }

    private void tryOpen(ServerLevel level, AquaristEntity npc, @Nullable AquaristNavigation nav, BlockPos p, boolean vertical) {
        if (!level.isLoaded(p)) return;
        BlockState s = level.getBlockState(p);
        if (!openable(s)) return;
        // a trapdoor only where his way goes up or down through it (the one on top of a ladder), never one he walks over
        if (s.getBlock() instanceof TrapDoorBlock && !(vertical && AquaristNodes.trapdoorOnLadder(level, p, s))) return;
        double reach = s.getBlock() instanceof TrapDoorBlock ? OPEN_AT + 1.2 : OPEN_AT;
        if (Vec3.atCenterOf(p).distanceTo(npc.position().add(0, npc.getBbHeight() / 2, 0)) > reach) return;
        BlockPos key = lower(p, s).immutable();
        // M84.2: a door that was open already goes into the list too (he closes it behind him)
        if (!isOpen(s)) {
            set(level, npc, nav, key, level.getBlockState(key), true);
            openedCount++;
        }
        opened.add(key);
        // F15 a: the other wing of a double door opens with it
        BlockPos wing = otherWing(level, key);
        if (wing != null) {
            BlockState ws = level.getBlockState(wing);
            if (!isOpen(ws)) set(level, npc, nav, wing, ws, true);
            opened.add(wing);
        }
    }

    /** M84.2 (F15 a): the lower half of the other wing of a double door (a door beside it, same facing, the other hinge); null: none. */
    @Nullable
    static BlockPos otherWing(ServerLevel level, BlockPos lower) {
        BlockState s = level.getBlockState(lower);
        if (!(s.getBlock() instanceof DoorBlock) || !openable(s)) return null;
        net.minecraft.core.Direction facing = s.getValue(DoorBlock.FACING);
        var hinge = s.getValue(DoorBlock.HINGE);
        for (net.minecraft.core.Direction side : new net.minecraft.core.Direction[]{facing.getClockWise(), facing.getCounterClockWise()}) {
            BlockPos q = lower.relative(side);
            BlockState o = level.getBlockState(q);
            if (!(o.getBlock() instanceof DoorBlock) || !openable(o) || o.getValue(DoorBlock.HALF) != DoubleBlockHalf.LOWER) continue;
            if (o.getValue(DoorBlock.FACING) == facing && o.getValue(DoorBlock.HINGE) != hinge) return q.immutable();
        }
        return null;
    }

    /** A wooden door, a fence gate or a wooden trapdoor. */
    static boolean openable(BlockState s) {
        if (s.getBlock() instanceof DoorBlock) return DoorBlock.isWoodenDoor(s);
        if (s.getBlock() instanceof FenceGateBlock) return true;
        return s.getBlock() instanceof TrapDoorBlock && s.is(BlockTags.WOODEN_TRAPDOORS);
    }

    private static boolean isOpen(BlockState s) {
        return s.hasProperty(BlockStateProperties.OPEN) && s.getValue(BlockStateProperties.OPEN);
    }

    /** The lower half of a door (the one that counts), else the block itself. */
    private static BlockPos lower(BlockPos p, BlockState s) {
        return s.getBlock() instanceof DoorBlock && s.getValue(DoorBlock.HALF) == DoubleBlockHalf.UPPER ? p.below() : p;
    }

    /** Somebody (he or another entity) stands in the door: it stays open. */
    private static boolean occupied(ServerLevel level, BlockPos p, BlockState s) {
        AABB box = new AABB(p).expandTowards(0, s.getBlock() instanceof DoorBlock ? 1 : 0, 0);
        return !level.getEntitiesOfClass(Entity.class, box, e -> e.isAlive() && !e.isSpectator() && e.isPickable()).isEmpty();
    }

    private static void set(ServerLevel level, AquaristEntity npc, @Nullable AquaristNavigation nav, BlockPos p, BlockState s, boolean open) {
        if (!openable(s) || isOpen(s) == open) return;
        if (nav != null) nav.quiet = true;
        try {
            if (s.getBlock() instanceof DoorBlock door) {
                door.setOpen(npc, level, s, p, open); // both halves, its sound and game event
                return;
            }
            level.setBlock(p, s.setValue(BlockStateProperties.OPEN, open), 10);
            boolean gate = s.getBlock() instanceof FenceGateBlock;
            var sound = gate ? (open ? SoundEvents.FENCE_GATE_OPEN : SoundEvents.FENCE_GATE_CLOSE)
                    : (open ? SoundEvents.WOODEN_TRAPDOOR_OPEN : SoundEvents.WOODEN_TRAPDOOR_CLOSE);
            level.playSound(null, p, sound, SoundSource.BLOCKS, 1.0F, level.getRandom().nextFloat() * 0.1F + 0.9F);
            level.gameEvent(npc, open ? GameEvent.BLOCK_OPEN : GameEvent.BLOCK_CLOSE, p);
        } finally {
            if (nav != null) nav.quiet = false;
        }
    }
}
