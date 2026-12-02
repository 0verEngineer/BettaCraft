package org.overengineer.bettacraft.pond;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import org.overengineer.bettacraft.plumbing.PipeBlock;
import org.overengineer.bettacraft.plumbing.PipeBundleBlock;
import org.overengineer.bettacraft.plumbing.PipeNetwork;
import org.overengineer.bettacraft.plumbing.PipeRole;
import org.overengineer.bettacraft.plumbing.PipeSlots;
import org.overengineer.bettacraft.plumbing.Pipes;

/**
 * M74: the lines at the sides of a pond pump. A single pipe at a side is one line; a pipe bundle joins the pump with every lane
 * (the pump is a hub for bundles like a tank, {@link Pipes#canJoin}), so one side can carry the supply to a multiblock filter and
 * its return. What a line is for comes from the side's role ({@link PondFaceRole}) and, on the filter sides, from the filter
 * connector at its other end (the network's {@link PipeRole}: an inlet makes it a supply, an outlet a return).
 */
public final class PondLines {
    private PondLines() {}

    /** A line at a side: its network, whether it comes from a bundle, and what it does for the pond. */
    public record Lane(Direction face, PipeNetwork network, boolean bundle, Use use) {}

    /** What a lane does for the pond. */
    public enum Use {
        /** A plain line (side "off"): the devices on it work as before M74. */
        PLAIN,
        /** The supply to a filter's inlet. */
        SUPPLY,
        /** The return from a filter's outlet. */
        RETURN,
        /** The feed of water features. */
        FEATURE,
        /** A filter line at a side of the other filter role (a single pipe the wrong way round): it does nothing. */
        WRONG,
        /** A filter line at a side that is "off" (a pump of M74 or later): it does nothing until the side gets a filter role. */
        UNSET,
        /** A short circuit (the network touches an inlet and an outlet) or a filter line at a water feature side: nothing. */
        NONE;

        public String key() {
            return name().toLowerCase(java.util.Locale.ROOT);
        }
    }

    /** Every lane at the sides of the pump at {@code pump} with the roles of {@code data}. */
    public static List<Lane> lanes(Level level, BlockPos pump, PondData data) {
        List<Lane> out = new ArrayList<>();
        for (Direction d : Direction.values()) lanes(level, pump, d, data.role(d), out);
        return out;
    }

    /** The lanes at side {@code d} (the networks of the pipes there that are joined towards the pump). */
    public static void lanes(Level level, BlockPos pump, Direction d, PondFaceRole role, List<Lane> out) {
        BlockPos n = pump.relative(d);
        if (!level.isLoaded(n)) return;
        BlockState s = level.getBlockState(n);
        Direction back = d.getOpposite();
        if (s.getBlock() instanceof PipeBlock) {
            if (!s.getValue(PipeBlock.SIDES.get(back))) return;
            PipeNetwork net = PipeNetwork.of(level, n, 0);
            if (net != null) out.add(new Lane(d, net, false, use(role, net, false)));
        } else if (s.getBlock() instanceof PipeBundleBlock) {
            int[] slots = Pipes.slotsAt(level, n);
            for (int i = 0; i < slots.length; i++) {
                if (!PipeSlots.present(slots[i]) || !PipeSlots.joined(slots[i], back)) continue;
                PipeNetwork net = PipeNetwork.of(level, n, i);
                if (net != null && out.stream().noneMatch(l -> l.network() == net)) out.add(new Lane(d, net, true, use(role, net, true)));
            }
        }
    }

    /** What a lane of a network does at a side of {@code role} (a bundle on a filter side carries both filter lanes). */
    static Use use(PondFaceRole role, PipeNetwork net, boolean bundle) {
        if (net.shortCircuit()) return Use.NONE;
        PipeRole r = net.role();
        boolean intake = r == PipeRole.INTAKE, ret = r == PipeRole.RETURN;
        return switch (role) {
            case OFF -> intake || ret ? Use.UNSET : Use.PLAIN;
            case FEATURE -> intake || ret ? Use.NONE : Use.FEATURE;
            case TO_FILTER -> intake ? Use.SUPPLY : ret ? (bundle ? Use.RETURN : Use.WRONG) : Use.NONE;
            case FROM_FILTER -> ret ? Use.RETURN : intake ? (bundle ? Use.SUPPLY : Use.WRONG) : Use.NONE;
        };
    }

    /**
     * M74 migration: a pump saved before M74 sets its roles once from the lines at its sides: a line to a filter inlet makes the
     * side "to filter", one from an outlet "from filter" (a bundle with both: "to filter", which carries both), else "off".
     * Returns false while a side's block is not loaded (tried again on the next search).
     */
    public static boolean migrate(Level level, BlockPos pump, PondData data) {
        for (Direction d : Direction.values()) if (!level.isLoaded(pump.relative(d))) return false;
        for (Direction d : Direction.values()) {
            List<Lane> l = new ArrayList<>();
            lanes(level, pump, d, PondFaceRole.OFF, l);
            boolean in = false, out = false;
            for (Lane x : l) {
                if (x.network().shortCircuit()) continue;
                in |= x.network().role() == PipeRole.INTAKE;
                out |= x.network().role() == PipeRole.RETURN;
            }
            data.setRole(d, in ? PondFaceRole.TO_FILTER : out ? PondFaceRole.FROM_FILTER : PondFaceRole.OFF);
        }
        data.rolesPending = false;
        return true;
    }
}
