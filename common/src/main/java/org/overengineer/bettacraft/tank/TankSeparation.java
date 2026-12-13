package org.overengineer.bettacraft.tank;

import java.util.ArrayList;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.phys.Vec3;
import org.overengineer.bettacraft.config.Feature;
import org.overengineer.bettacraft.config.Features;

/**
 * M80: two equal tanks right next to each other. The tank divider ({@code TankDividerItem}) clicked on a tank's glass near an
 * edge points at the seam to the tank block behind that edge ({@link #seam}); the click separates the whole plane of the tank
 * at that seam, so it falls apart into two tanks ({@link TankMultiblock#splitAt}), or joins two separated tanks there again
 * ({@link TankMultiblock#joinAt}). Separating needs a tank without animals (fish, small animals, herps, eggs, spawn and young).
 * <p>
 * A separated seam is a mark on the faces of both blocks ({@link TankBlockEntity#separatedFaces}, saved with the blocks, turned
 * with a travelling tank). No block joins across a marked face, a block placed against two tanks that touch across one joins
 * only one of them, and such a block takes the separation over to its faces towards the other tank ({@link #inherit}), so the
 * plane stays separated when the tanks grow along it. Only the divider joins the tanks again. Breaking a block takes its own
 * marks away, the mark on the other side stays. Switch {@code features.equipment.separateTanks} (off: the marks are ignored).
 */
public final class TankSeparation {
    /** The block entity key of the marked faces (a byte, bit = {@link Direction#get3DDataValue}; other bits are ignored). */
    public static final String KEY = "separated";
    /** How close to an edge of a face (in blocks) a click points at the seam behind that edge: the outer 4 of 16 pixels. */
    public static final double EDGE = 0.25;

    private TankSeparation() {}

    public static boolean enabled() {
        return Features.enabled(Feature.SEPARATE_TANKS);
    }

    public static int bit(Direction d) {
        return 1 << d.get3DDataValue();
    }

    /**
     * The seam a click at {@code hit} on face {@code face} of the block at {@code pos} points at: the direction from the block to
     * the neighbour behind the nearest edge when the click is in the outer {@link #EDGE} of the face, else null (the middle).
     */
    @Nullable
    public static Direction seam(BlockPos pos, Direction face, Vec3 hit) {
        double lx = hit.x - pos.getX(), ly = hit.y - pos.getY(), lz = hit.z - pos.getZ();
        Direction best = null;
        double bestDist = EDGE;
        for (Direction d : Direction.values()) {
            if (d.getAxis() == face.getAxis()) continue;
            double c = switch (d.getAxis()) {
                case X -> lx;
                case Y -> ly;
                case Z -> lz;
            };
            double dist = d.getAxisDirection() == Direction.AxisDirection.POSITIVE ? 1 - c : c;
            if (dist < bestDist) {
                bestDist = dist;
                best = d;
            }
        }
        return best;
    }

    /** Whether the block at {@code pos} and its neighbour across {@code d} must not join (either one marked that face). */
    public static boolean blocked(ServerLevel level, BlockPos pos, Direction d) {
        if (!enabled()) return false; // off: the marks are ignored (they stay on the blocks)
        TankBlockEntity a = level.isLoaded(pos) ? TankMultiblock.getBE(level, pos) : null;
        if (a != null && (a.separatedFaces() & bit(d)) != 0) return true;
        BlockPos n = pos.relative(d);
        TankBlockEntity b = level.isLoaded(n) ? TankMultiblock.getBE(level, n) : null;
        return b != null && (b.separatedFaces() & bit(d.getOpposite())) != 0;
    }

    /** Marks (or clears) the seam between {@code pos} and its neighbour across {@code d}, on both blocks. */
    public static void mark(ServerLevel level, BlockPos pos, Direction d, boolean on) {
        TankBlockEntity a = TankMultiblock.getBE(level, pos), b = TankMultiblock.getBE(level, pos.relative(d));
        if (a != null) a.setSeparatedFaces(on ? a.separatedFaces() | bit(d) : a.separatedFaces() & ~bit(d));
        if (b != null) b.setSeparatedFaces(on ? b.separatedFaces() | bit(d.getOpposite()) : b.separatedFaces() & ~bit(d.getOpposite()));
    }

    /** Whether the two tanks touch across a marked face (a block placed against both must not make them one). */
    public static boolean apart(ServerLevel level, TankData x, TankData y) {
        return !seams(level, x, y, true).isEmpty();
    }

    /**
     * The faces between the two tanks (a block of the smaller one and the direction to the other): all of them, or only the
     * marked ones. Walks the smaller tank's blocks.
     */
    public static List<Seam> seams(ServerLevel level, TankData x, TankData y, boolean markedOnly) {
        List<Seam> out = new ArrayList<>();
        if (markedOnly && !enabled()) return out;
        TankData small = x.memberCount() <= y.memberCount() ? x : y, big = small == x ? y : x;
        // quick: boxes that do not touch cannot share a face
        if (small.max().getX() + 1 < big.min().getX() || big.max().getX() + 1 < small.min().getX()
                || small.max().getY() + 1 < big.min().getY() || big.max().getY() + 1 < small.min().getY()
                || small.max().getZ() + 1 < big.min().getZ() || big.max().getZ() + 1 < small.min().getZ()) return out;
        BlockPos.MutableBlockPos q = new BlockPos.MutableBlockPos();
        for (long l : small.members()) {
            BlockPos p = BlockPos.of(l);
            for (Direction d : Direction.values()) {
                q.setWithOffset(p, d);
                if (!big.contains(q) || !level.isLoaded(p) || !level.isLoaded(q)) continue;
                if (!markedOnly || blocked(level, p, d)) out.add(new Seam(p, d));
            }
        }
        return out;
    }

    /** A face between two tank blocks: {@code pos} and its neighbour across {@code dir}. */
    public record Seam(BlockPos pos, Direction dir) {}

    /**
     * F16: a block that just joined a tank takes the separation over to its faces towards tanks that are separated from its own:
     * the plane between two separated tanks stays separated when they grow along it.
     */
    public static void inherit(ServerLevel level, BlockPos pos) {
        if (!enabled()) return;
        TankBlockEntity mine = TankMultiblock.getController(level, pos);
        if (mine == null) return;
        for (Direction d : Direction.values()) {
            BlockPos n = pos.relative(d);
            if (!level.isLoaded(n) || TankMultiblock.getBE(level, n) == null) continue;
            TankBlockEntity other = TankMultiblock.getController(level, n);
            if (other == null || other == mine) continue;
            if (!blocked(level, pos, d) && apart(level, mine.getTank(), other.getTank())) mark(level, pos, d, true);
        }
    }

    /** F11/F15: whether the tank holds animals (fish and other animals, small animals, eggs, spawn, nests and young). */
    public static boolean hasAnimals(ServerLevel level, TankData t) {
        return !t.inhabitants().isEmpty() || !t.critters().isEmpty() || !t.clutches().isEmpty() || !t.frogSpawn().isEmpty()
                || !t.tadpoles().isEmpty() || !t.herpClutches().isEmpty() || t.nest() != null && t.nest().hasEggs()
                || !TankInhabitants.liveInhabitants(level, t).isEmpty();
    }

    /** The marked faces turned with a travelling tank ({@link TankMoveMap#direction}). */
    public static int turn(int mask, TankMoveMap map) {
        if ((mask & 0x3F) == 0 || map.identityRotation()) return mask & 0x3F;
        int out = 0;
        for (Direction d : Direction.values()) if ((mask & bit(d)) != 0) out |= bit(map.direction(d));
        return out;
    }

    /**
     * The divider's click on the seam between {@code pos} and its neighbour across {@code d}: separates the plane (one tank) or
     * joins (two separated tanks). Returns the message for the action bar.
     */
    public static Component toggle(ServerLevel level, BlockPos pos, Direction d) {
        if (!enabled()) return Component.translatable("message.bettacraft.feature_off").withStyle(ChatFormatting.GOLD);
        BlockPos n = pos.relative(d);
        TankBlockEntity a = TankMultiblock.getController(level, pos), b = TankMultiblock.getController(level, n);
        TankBlockEntity pbe = TankMultiblock.getBE(level, pos), nbe = TankMultiblock.getBE(level, n);
        if (a == null || pbe == null || nbe == null) return Component.translatable("message.bettacraft.tank_divider.no_seam").withStyle(ChatFormatting.GRAY);
        if (b == a) {
            if (hasAnimals(level, a.getTank())) return Component.translatable("message.bettacraft.tank_divider.animals").withStyle(ChatFormatting.RED);
            int parts = TankMultiblock.splitAt(level, a, pos, d);
            return parts < 2 ? Component.translatable("message.bettacraft.tank_divider.still_one").withStyle(ChatFormatting.GOLD)
                    : Component.translatable("message.bettacraft.tank_divider.separated").withStyle(ChatFormatting.AQUA);
        }
        if (b == null) return Component.translatable("message.bettacraft.tank.unloaded").withStyle(ChatFormatting.GOLD);
        if (!pbe.sameMaterial(nbe)) return Component.translatable("message.bettacraft.tank_divider.other_glass").withStyle(ChatFormatting.GOLD);
        Component refused = TankMultiblock.joinAt(level, a, b);
        return refused != null ? refused : Component.translatable("message.bettacraft.tank_divider.joined").withStyle(ChatFormatting.AQUA);
    }
}
