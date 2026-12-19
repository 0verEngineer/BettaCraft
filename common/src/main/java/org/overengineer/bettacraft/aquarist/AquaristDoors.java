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
 * (like a villager). Iron doors and iron trapdoors stay shut (his nodes never lead through them). A door that was open already
 * is left open.
 */
public final class AquaristDoors {
    /** How near (block centre to his middle) he opens a door on his way, and how far he is when he closes it again. */
    static final double OPEN_AT = 1.9, CLOSE_AT = 2.3;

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
            if (Vec3.atCenterOf(p).distanceTo(mid) < CLOSE_AT && npc.isAlive() && !npc.isRemoved()) continue;
            if (occupied(level, p, s)) continue;
            set(level, npc, nav, p, s, false);
            it.remove();
        }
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
        if (!openable(s) || isOpen(s)) return;
        // a trapdoor only where his way goes up or down through it (the one on top of a ladder), never one he walks over
        if (s.getBlock() instanceof TrapDoorBlock && !(vertical && AquaristNodes.trapdoorOnLadder(level, p, s))) return;
        double reach = s.getBlock() instanceof TrapDoorBlock ? OPEN_AT + 1.2 : OPEN_AT;
        if (Vec3.atCenterOf(p).distanceTo(npc.position().add(0, npc.getBbHeight() / 2, 0)) > reach) return;
        BlockPos key = lower(p, s);
        set(level, npc, nav, key, level.getBlockState(key), true);
        opened.add(key.immutable());
        openedCount++;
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
