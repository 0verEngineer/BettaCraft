package org.overengineer.bettacraft.tank;

import java.util.Collections;
import java.util.Set;
import java.util.WeakHashMap;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import org.overengineer.bettacraft.config.Feature;
import org.overengineer.bettacraft.config.Features;

/**
 * M80: two equal tanks right next to each other. A tank block placed while the player holds the key "Do not join tanks"
 * (default left Alt, {@code client/TankSeparationClient}; the client tells the server whether it is held,
 * {@code network/TankSeparatePayload}) joins none of the tank blocks next to it that were placed without the key: each face
 * towards such a block is marked on the block ({@link TankBlockEntity#separatedFaces}). Blocks placed with the key join each
 * other (the wall of the new tank along the old one, or a whole one block wide tank, is placed with the key), and their free
 * faces join as usual, so the tank goes on growing from there with blocks placed normally. The marks stay with the block (saved, turned with a travelling tank) until it is broken:
 * no block joins across a marked face later ({@link #blocked}), and a block placed against both never joins two tanks that
 * touch across a marked face ({@link #apart}). The split of a tank is not affected (its pieces are its own blocks anyway).
 * Switch {@code features.equipment.separateTanks}.
 */
public final class TankSeparation {
    /** The block entity key of the marked faces (a byte, bit = {@link Direction#get3DDataValue}). */
    public static final String KEY = "separated";
    /** The bit of {@link TankBlockEntity#separation} that says the block was placed with the key. */
    public static final int PLACED_APART = 0x40;
    /** The players whose client says the key is held now (server side; weak, a player who left is gone). */
    private static final Set<ServerPlayer> HELD = Collections.synchronizedSet(Collections.newSetFromMap(new WeakHashMap<>()));

    private TankSeparation() {}

    public static boolean enabled() {
        return Features.enabled(Feature.SEPARATE_TANKS);
    }

    /** The client's report: the key is held (true) or let go. */
    public static void setHeld(ServerPlayer player, boolean held) {
        if (held) HELD.add(player);
        else HELD.remove(player);
    }

    /** Whether a block {@code player} places now joins no neighbour (the key is held and the switch is on). */
    public static boolean holds(@Nullable ServerPlayer player) {
        return player != null && enabled() && HELD.contains(player);
    }

    public static int bit(Direction d) {
        return 1 << d.get3DDataValue();
    }

    /**
     * Marks the new block at {@code pos} as placed with the key and every face of it that touches a tank block placed without
     * the key (of any glass: the wall stays if that block is replaced later). Returns the marked faces (0: none).
     */
    public static int separate(ServerLevel level, BlockPos pos, TankBlockEntity be) {
        int mask = 0;
        for (Direction d : Direction.values()) {
            BlockPos n = pos.relative(d);
            TankBlockEntity nbe = level.isLoaded(n) ? TankMultiblock.getBE(level, n) : null;
            if (nbe != null && !nbe.placedApart()) mask |= bit(d);
        }
        be.setSeparation(mask | PLACED_APART);
        return mask;
    }

    /** Whether the block at {@code pos} and its neighbour across {@code d} must not join (either one marked that face). */
    public static boolean blocked(ServerLevel level, BlockPos pos, Direction d) {
        if (!enabled()) return false; // off: the marks are ignored (they stay on the blocks)
        TankBlockEntity a = TankMultiblock.getBE(level, pos);
        if (a != null && (a.separatedFaces() & bit(d)) != 0) return true;
        BlockPos n = pos.relative(d);
        TankBlockEntity b = level.isLoaded(n) ? TankMultiblock.getBE(level, n) : null;
        return b != null && (b.separatedFaces() & bit(d.getOpposite())) != 0;
    }

    /**
     * Whether the two tanks touch across a marked face (a block placed against both must not make them one). Walks the
     * smaller tank's blocks; only blocks next to the other tank are looked at.
     */
    public static boolean apart(ServerLevel level, TankData x, TankData y) {
        if (!enabled()) return false;
        TankData small = x.memberCount() <= y.memberCount() ? x : y, big = small == x ? y : x;
        // quick: boxes that do not touch cannot share a face
        if (small.max().getX() + 1 < big.min().getX() || big.max().getX() + 1 < small.min().getX()
                || small.max().getY() + 1 < big.min().getY() || big.max().getY() + 1 < small.min().getY()
                || small.max().getZ() + 1 < big.min().getZ() || big.max().getZ() + 1 < small.min().getZ()) return false;
        BlockPos.MutableBlockPos q = new BlockPos.MutableBlockPos();
        for (long l : small.members()) {
            BlockPos p = BlockPos.of(l);
            for (Direction d : Direction.values()) {
                q.setWithOffset(p, d);
                if (!big.contains(q) || !level.isLoaded(p) || !level.isLoaded(q)) continue;
                if (blocked(level, p, d)) return true;
            }
        }
        return false;
    }

    /** The marked faces turned with a travelling tank ({@link TankMoveMap#direction}). */
    public static int turn(int mask, TankMoveMap map) {
        if ((mask & 0x3F) == 0 || map.identityRotation()) return mask;
        int out = mask & PLACED_APART;
        for (Direction d : Direction.values()) if ((mask & bit(d)) != 0) out |= bit(map.direction(d));
        return out;
    }
}
