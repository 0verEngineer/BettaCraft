package org.overengineer.bettacraft.gametest;

import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import org.overengineer.bettacraft.BettaCraft;
import org.overengineer.bettacraft.config.ServerConfig;
import org.overengineer.bettacraft.platform.Platform;
import org.overengineer.bettacraft.pond.PondSpawns;

/**
 * M74 follow-up GameTests: no natural spawns in a working pond ({@link PondSpawns}). A cod and a drowned spawning naturally (or
 * with the world) in its water or on its surface are refused by the spawn position check of the loader (NeoForge: our listener of
 * its event; Fabric: the platform check like it); a spawn egg or a bucket there still works, water outside the pond is not touched,
 * and with {@code ponds.blockNaturalSpawns} off natural spawns are allowed again (own batch).
 */
@GameTestHolder(BettaCraft.MOD_ID)
@PrefixGameTestTemplate(false)
public final class PondSpawnGameTests {
    private static final String EMPTY = "empty_32x10x32";

    private PondSpawnGameTests() {}

    /** The pond (water (10..15, 2..3, 3..8), scanned) and a lone water block outside it at (3, 3, 20). */
    private static BlockPos[] setUp(GameTestHelper h) {
        PondGameTests.Basin b = PondLinesGameTests.basin(h);
        PondGameTests.pump(h, b.pump()).rescan(h.getLevel());
        for (int x = 2; x <= 4; x++) for (int z = 19; z <= 21; z++) {
            h.setBlock(new BlockPos(x, 2, z), Blocks.STONE.defaultBlockState());
            h.setBlock(new BlockPos(x, 3, z), x == 3 && z == 20 ? Blocks.WATER.defaultBlockState() : Blocks.STONE.defaultBlockState());
        }
        return new BlockPos[]{h.absolutePos(new BlockPos(12, 2, 5)), h.absolutePos(new BlockPos(12, 4, 5)), h.absolutePos(new BlockPos(3, 3, 20))};
    }

    /** Whether the loader's spawn position check lets {@code type} spawn at {@code pos} for {@code reason}. */
    private static boolean may(ServerLevel level, EntityType<? extends Mob> type, BlockPos pos, MobSpawnType reason) {
        Mob m = type.create(level);
        if (m == null) throw new net.minecraft.gametest.framework.GameTestAssertException("no " + type);
        m.moveTo(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5, 0, 0);
        try {
            return Platform.get().checkSpawnPosition(m, level, reason);
        } finally {
            m.discard();
        }
    }

    @GameTest(template = EMPTY, timeoutTicks = 100)
    public static void pondRefusesNaturalSpawns(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        BlockPos[] p = setUp(h);
        BlockPos water = p[0], surface = p[1], outside = p[2];
        h.assertTrue(PondSpawns.blocked(level, water, MobSpawnType.NATURAL, EntityType.COD), "a natural cod in the pond: refused");
        h.assertTrue(PondSpawns.blocked(level, water, MobSpawnType.CHUNK_GENERATION, EntityType.SQUID), "a squid of the world generation: refused");
        h.assertTrue(PondSpawns.blocked(level, surface, MobSpawnType.NATURAL, EntityType.DROWNED), "on the surface: refused");
        h.assertFalse(may(level, EntityType.COD, water, MobSpawnType.NATURAL), "the loader's position check refuses the natural cod");
        h.assertFalse(may(level, EntityType.DROWNED, water, MobSpawnType.NATURAL), "the loader's position check refuses the natural drowned");
        // other reasons stay allowed
        for (MobSpawnType r : new MobSpawnType[]{MobSpawnType.SPAWN_EGG, MobSpawnType.BUCKET, MobSpawnType.BREEDING, MobSpawnType.SPAWNER,
                MobSpawnType.TRIAL_SPAWNER, MobSpawnType.COMMAND, MobSpawnType.DISPENSER}) {
            h.assertFalse(PondSpawns.blocked(level, water, r, EntityType.COD), "allowed: " + r);
        }
        h.assertTrue(may(level, EntityType.COD, water, MobSpawnType.SPAWN_EGG), "a cod from a spawn egg in the pond");
        h.assertTrue(may(level, EntityType.COD, water, MobSpawnType.BUCKET), "a cod from a bucket in the pond");
        // water outside the pond
        h.assertFalse(PondSpawns.blocked(level, outside, MobSpawnType.NATURAL, EntityType.COD), "outside the pond: not refused");
        h.assertTrue(may(level, EntityType.COD, outside, MobSpawnType.NATURAL), "outside the pond the natural cod may spawn");
        h.succeed();
    }

    @GameTest(template = EMPTY, batch = "bettacraft_pond_spawns_off", timeoutTicks = 100)
    public static void pondNaturalSpawnsOptionOff(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        boolean saved = ServerConfig.POND_BLOCK_NATURAL_SPAWNS.get();
        try {
            BlockPos[] p = setUp(h);
            ServerConfig.POND_BLOCK_NATURAL_SPAWNS.set(false);
            h.assertFalse(PondSpawns.blocked(level, p[0], MobSpawnType.NATURAL, EntityType.COD), "option off: allowed");
            h.assertTrue(may(level, EntityType.COD, p[0], MobSpawnType.NATURAL), "option off: the natural cod may spawn in the pond");
            ServerConfig.POND_BLOCK_NATURAL_SPAWNS.set(true);
            h.assertTrue(PondSpawns.blocked(level, p[0], MobSpawnType.NATURAL, EntityType.COD), "on again: refused");
        } finally {
            ServerConfig.POND_BLOCK_NATURAL_SPAWNS.set(saved);
        }
        h.succeed();
    }
}
