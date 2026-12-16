package org.overengineer.bettacraft.plants;

import net.minecraft.core.Direction;
import net.minecraft.world.level.block.state.BlockState;

/**
 * M80.1: which moss blocks nobody can see: a block of Java moss, Christmas moss or flame moss with moss (of any kind) or a full
 * opaque block on all six sides. The plant meshes give such a block no sprig (an overgrown hardscape has thousands of them), and the
 * mosses no longer sway (they stay in the static buffers of the miniature).
 */
public final class MossCover {
    private MossCover() {}

    /** The blocks around, by position (the client copy of an interior or a level). */
    @FunctionalInterface
    public interface Source {
        BlockState get(int x, int y, int z);
    }

    /** The mosses this applies to. */
    public static boolean applies(PlantSpecies sp) {
        return sp == PlantSpecies.JAVA_MOSS || sp == PlantSpecies.CHRISTMAS_MOSS || sp == PlantSpecies.FLAME_MOSS;
    }

    /** A neighbour that hides a moss block's side: moss of any kind or a full opaque block. */
    public static boolean hides(BlockState n) {
        return n.getBlock() instanceof AquaticPlantBlock pb ? pb.species().form() == PlantSpecies.Form.MOSS : n.canOcclude();
    }

    /** Whether the moss block at (x, y, z) has moss or opaque blocks on all six sides. */
    public static boolean covered(Source src, int x, int y, int z) {
        for (Direction d : Direction.values()) {
            if (!hides(src.get(x + d.getStepX(), y + d.getStepY(), z + d.getStepZ()))) return false;
        }
        return true;
    }
}
