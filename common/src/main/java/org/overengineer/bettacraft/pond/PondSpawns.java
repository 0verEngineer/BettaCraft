package org.overengineer.bettacraft.pond;

import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.ServerLevelAccessor;
import org.overengineer.bettacraft.config.Feature;
import org.overengineer.bettacraft.config.Features;
import org.overengineer.bettacraft.config.ServerConfig;
import org.overengineer.bettacraft.debug.LogArea;

/**
 * M74 follow-up: no natural spawns in a working pond. A mob that the world spawns by itself ({@link EntitySpawnReason#NATURAL},
 * {@link EntitySpawnReason#CHUNK_GENERATION}) in the water of a working pond ({@link Ponds#at}) or on its surface (the block above it) is
 * refused: a cod, a squid, another mod's piranha or a drowned would otherwise be adopted by the pond or hunt its animals. Every other
 * reason stays allowed (spawn eggs, buckets, our tubs and bags, breeding, spawners, trial spawners, commands, dispensers). Asked by
 * the NeoForge spawn position check, the Fabric mixin on {@code SpawnPlacements.checkSpawnRules} and our own spawn passes.
 * Server option {@code ponds.blockNaturalSpawns}.
 */
public final class PondSpawns {
    private PondSpawns() {}

    /** Whether the world may not spawn a mob ({@code type}, null: unknown) for {@code reason} at {@code pos}. */
    public static boolean blocked(LevelAccessor level, BlockPos pos, EntitySpawnReason reason, @Nullable EntityType<?> type) {
        if (reason != EntitySpawnReason.NATURAL && reason != EntitySpawnReason.CHUNK_GENERATION) return false;
        Level l = level instanceof Level lv ? lv : level instanceof ServerLevelAccessor s ? s.getLevel() : null;
        if (l == null || l.isClientSide()) return false;
        if (Ponds.at(l, pos) == null && Ponds.at(l, pos.below()) == null) return false; // the cheap test first: no pond here
        if (!enabled()) return false;
        if (LogArea.WORLD.debug) LogArea.WORLD.debug("pond spawns: refused {} spawn of {} at {} (water of a working pond)", reason, type, pos);
        return true;
    }

    /** Whether the option is on (and ponds are); on when the server config is not loaded yet. */
    public static boolean enabled() {
        if (!Features.enabled(Feature.PONDS)) return false;
        try {
            return ServerConfig.POND_BLOCK_NATURAL_SPAWNS.get();
        } catch (IllegalStateException e) {
            return true;
        }
    }
}
