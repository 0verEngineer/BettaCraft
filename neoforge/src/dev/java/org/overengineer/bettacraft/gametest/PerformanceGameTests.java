package org.overengineer.bettacraft.gametest;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import org.overengineer.bettacraft.gametest.framework.GameTest;
import org.overengineer.bettacraft.gametest.framework.GameTestFailure;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.phys.Vec3;
import org.overengineer.bettacraft.gametest.framework.GameTestHolder;
import org.overengineer.bettacraft.gametest.framework.PrefixGameTestTemplate;
import org.overengineer.bettacraft.BettaCraft;
import org.overengineer.bettacraft.config.ServerConfig;
import org.overengineer.bettacraft.entity.betta.LifeStage;
import org.overengineer.bettacraft.entity.tankmate.FishAiThrottle;
import org.overengineer.bettacraft.entity.tankmate.TankmateEntity;
import org.overengineer.bettacraft.equipment.CabinetBlock;
import org.overengineer.bettacraft.registry.ModBlocks;
import org.overengineer.bettacraft.registry.ModItems;
import org.overengineer.bettacraft.tank.TankBlockEntity;
import org.overengineer.bettacraft.tank.TankCare;
import org.overengineer.bettacraft.tank.TankEquipment;
import org.overengineer.bettacraft.tank.TankWaterVolume;
import org.overengineer.bettacraft.tank.interior.InteriorRegion;
import org.overengineer.bettacraft.tank.interior.InteriorSnapshots;
import org.overengineer.bettacraft.tank.interior.InteriorSync;
import org.overengineer.bettacraft.tank.interior.InteriorWorldOps;
import org.overengineer.bettacraft.tankmates.TankmateBreeding;
import org.overengineer.bettacraft.tankmates.TankmateGenes;
import org.overengineer.bettacraft.tankmates.TankmateSpecies;
import org.overengineer.bettacraft.terrarium.TankClimate;

/**
 * M70 (performance, server): the miniature snapshots on disk (save, load as after a restart, no chunk asked for, dropped when
 * the region changes, checked against a loaded chunk, the background encoding without a snapshot, the switch off), the scan
 * caches of the care loop (equipment, land) and the throttled AI of fish far from players.
 */
@GameTestHolder(BettaCraft.MOD_ID)
@PrefixGameTestTemplate(false)
public final class PerformanceGameTests {
    private static final String EMPTY = "empty_32x10x32";
    /** The snapshot tests share the store and the background switch: one batch, one after another. */
    private static final String SNAPSHOTS = "bettacraft_m70_snapshots";

    private PerformanceGameTests() {}

    /** A 2x1x2 tank with a sand floor layer and one stone in its interior, encoded. */
    private static InteriorRegion filled(GameTestHelper h, TankBlockEntity c) {
        InteriorRegion r = InteriorGameTests.region(h, c);
        ServerLevel in = InteriorGameTests.interior(h);
        InteriorWorldOps.fill(in, r.originX(), InteriorRegion.BASE_Y, r.originZ(), r.originX() + r.sizeX() - 1, InteriorRegion.BASE_Y,
                r.originZ() + r.sizeZ() - 1, Blocks.SAND.defaultBlockState(), new it.unimi.dsi.fastutil.longs.LongOpenHashSet());
        InteriorSync.markAllDirty(r.id());
        in.setBlockAndUpdate(r.toWorld(5, 3, 5), Blocks.STONE.defaultBlockState());
        InteriorSync.prepareFull(h.getLevel().getServer(), r.id());
        return r;
    }

    @GameTest(template = EMPTY, batch = SNAPSHOTS)
    public static void snapshotAnswersTheRequestAfterARestart(GameTestHelper h) {
        MinecraftServer server = h.getLevel().getServer();
        TankBlockEntity c = InteriorGameTests.tank(h, 2, 1, 2, 2, 1, 2, 0);
        InteriorRegion r = filled(h, c);
        ServerLevel in = InteriorGameTests.interior(h);
        int v = InteriorSync.version(r.id()), blocks = InteriorSync.syncedBlocks(r.id());
        h.assertTrue(blocks == r.sizeX() * r.sizeZ() + 1, "encoded: " + blocks);
        InteriorSnapshots.worldSaved(server, true);
        h.assertTrue(InteriorSnapshots.onDisk(server, r.id()) && InteriorSync.diskVersion(r.id()) == v, "written at the save: v" + InteriorSync.diskVersion(r.id()));
        // as after a restart: the state is gone, the request is answered from the file
        InteriorSync.forgetForTest(r.id());
        int tickets = InteriorSync.jobTickets, loaded = InteriorSync.loadedInteriorChunks(server);
        InteriorSync.backgroundForTests(true);
        try {
            InteriorSync.request(server, r.id());
        } finally {
            InteriorSync.backgroundForTests(false);
        }
        h.assertTrue(InteriorSync.fromDisk(r.id()) && InteriorSync.encoded(r.id()), "the miniature comes from the snapshot");
        h.assertTrue(!InteriorSync.encoding(r.id()) && InteriorSync.jobTickets == tickets, "no chunk was asked for");
        h.assertTrue(InteriorSync.loadedInteriorChunks(server) <= loaded, "no interior chunk more: " + loaded + " -> " + InteriorSync.loadedInteriorChunks(server));
        h.assertTrue(InteriorSync.version(r.id()) == v && InteriorSync.syncedBlocks(r.id()) == blocks, "same version and blocks");
        // the scans of unloaded columns read the miniature: the same walkable tops as from the chunk
        for (int[] col : new int[][]{{5, 5}, {6, 6}, {0, 0}, {20, 9}}) {
            int fromChunk = org.overengineer.bettacraft.tank.interior.InteriorGround.top16(server, r, col[0], col[1]);
            int fromMini = org.overengineer.bettacraft.tank.interior.InteriorGround.topFromMiniature(server, r, col[0], col[1]);
            h.assertTrue(fromChunk == fromMini, "top of column " + col[0] + "/" + col[1] + ": chunk " + fromChunk + ", miniature " + fromMini);
        }
        // the fish's obstacle grid reads the miniature too (fish near a player kept their tank's interior chunks loaded)
        for (int[] b : new int[][]{{5, 3, 5}, {6, 3, 6}, {5, 0, 5}, {20, 2, 9}}) {
            boolean fromChunk = org.overengineer.bettacraft.tank.interior.InteriorObstacles.solidForTest(server, r, b[0], b[1], b[2], false);
            boolean fromMini = org.overengineer.bettacraft.tank.interior.InteriorObstacles.solidForTest(server, r, b[0], b[1], b[2], true);
            h.assertTrue(fromChunk == fromMini, "obstacle " + b[0] + "/" + b[1] + "/" + b[2] + ": chunk " + fromChunk + ", miniature " + fromMini);
        }
        h.assertTrue(org.overengineer.bettacraft.tank.interior.InteriorObstacles.solidForTest(server, r, 5, 3, 5, true)
                && !org.overengineer.bettacraft.tank.interior.InteriorObstacles.solidForTest(server, r, 6, 3, 6, true), "the stone is an obstacle, the water above the sand is not");
        // a change: the delta goes on from the snapshot's version; the file is stale and goes at the next save
        in.setBlockAndUpdate(r.toWorld(6, 3, 6), Blocks.STONE.defaultBlockState());
        InteriorSync.flush(server);
        h.assertTrue(InteriorSync.version(r.id()) == v + 1 && InteriorSync.syncedBlocks(r.id()) == blocks + 1, "delta on top of the snapshot");
        h.assertTrue(!InteriorSync.fromDisk(r.id()), "changed since the snapshot");
        InteriorSnapshots.worldSaved(server, true);
        h.assertTrue(!InteriorSnapshots.onDisk(server, r.id()) && InteriorSync.diskVersion(r.id()) == -1, "no current encoding: the old file went");
        // encoded again: written again
        InteriorSync.prepareFull(server, r.id());
        InteriorSnapshots.worldSaved(server, true);
        h.assertTrue(InteriorSnapshots.onDisk(server, r.id()) && InteriorSync.diskVersion(r.id()) == InteriorSync.version(r.id()), "written again");
        h.succeed();
    }

    @GameTest(template = EMPTY, batch = SNAPSHOTS)
    public static void snapshotGoesWhenTheRegionIsRebuiltOrRemoved(GameTestHelper h) {
        MinecraftServer server = h.getLevel().getServer();
        TankBlockEntity c = InteriorGameTests.tank(h, 2, 1, 2, 2, 1, 2, 0);
        InteriorRegion r = filled(h, c);
        InteriorSnapshots.worldSaved(server, true);
        h.assertTrue(InteriorSnapshots.onDisk(server, r.id()), "written");
        // rebuilt (merge, split, turn, rescale, interior dropped: all of them mark the whole region)
        InteriorSync.markAllDirty(r.id());
        InteriorSnapshots.worldSaved(server, true);
        h.assertTrue(!InteriorSnapshots.onDisk(server, r.id()), "a rebuilt region loses its file");
        InteriorSync.prepareFull(server, r.id());
        InteriorSnapshots.worldSaved(server, true);
        h.assertTrue(InteriorSnapshots.onDisk(server, r.id()), "written again");
        // removed: its file goes at the next save and is never read again
        InteriorSync.forget(r.id());
        InteriorSync.forgetForTest(r.id());
        InteriorSync.request(server, r.id());
        h.assertTrue(!InteriorSync.fromDisk(r.id()), "a forgotten region is not read from its old file");
        InteriorSync.forget(r.id());
        InteriorSnapshots.worldSaved(server, true);
        h.assertTrue(!InteriorSnapshots.onDisk(server, r.id()), "the removed region's file went");
        h.succeed();
    }

    @GameTest(template = EMPTY, batch = SNAPSHOTS)
    public static void loadedChunkIsCheckedAgainstTheSnapshot(GameTestHelper h) {
        MinecraftServer server = h.getLevel().getServer();
        TankBlockEntity c = InteriorGameTests.tank(h, 2, 1, 2, 2, 1, 2, 0);
        InteriorRegion r = filled(h, c);
        ServerLevel in = InteriorGameTests.interior(h);
        InteriorSnapshots.worldSaved(server, true);
        InteriorSync.forgetForTest(r.id());
        InteriorSync.request(server, r.id());
        h.assertTrue(InteriorSync.fromDisk(r.id()), "from the snapshot");
        LevelChunk chunk = in.getChunkSource().getChunkNow(r.originX() >> 4, r.originZ() >> 4);
        h.assertTrue(chunk != null, "chunk loaded");
        int checks = InteriorSync.crossChecks, bad = InteriorSync.crossMismatches;
        InteriorSync.crossCheck(in, chunk);
        h.assertTrue(InteriorSync.crossChecks == checks + 1 && InteriorSync.crossMismatches == bad && InteriorSync.fromDisk(r.id()), "the same chunk matches");
        // a change behind the game's back (as a region file from a backup): the block goes straight into the section
        BlockPos p = r.toWorld(2, 4, 2);
        chunk.getSection(chunk.getSectionIndex(p.getY())).setBlockState(p.getX() & 15, p.getY() & 15, p.getZ() & 15, Blocks.GLOWSTONE.defaultBlockState(), false);
        InteriorSync.crossCheck(in, chunk);
        h.assertTrue(InteriorSync.crossMismatches == bad + 1 && !InteriorSync.fromDisk(r.id()), "the other chunk does not match: encoded again");
        int blocks = InteriorSync.syncedBlocks(r.id());
        InteriorSync.flush(server);
        InteriorSync.prepareFull(server, r.id());
        h.assertTrue(InteriorSync.syncedBlocks(r.id()) == blocks + 1, "the new block is in the miniature: " + blocks + " -> " + InteriorSync.syncedBlocks(r.id()));
        h.succeed();
    }

    /** Without a snapshot the region is encoded in the background with own tickets and comes out as the encoding on the spot. */
    @GameTest(template = EMPTY, batch = SNAPSHOTS, timeoutTicks = 200)
    public static void withoutSnapshotTheRegionIsEncodedInTheBackground(GameTestHelper h) {
        MinecraftServer server = h.getLevel().getServer();
        TankBlockEntity c = InteriorGameTests.tank(h, 2, 1, 2, 2, 1, 2, 0);
        InteriorRegion r = filled(h, c);
        int blocks = InteriorSync.syncedBlocks(r.id());
        InteriorSync.forgetForTest(r.id()); // no state, and no file: it was never saved
        InteriorSync.backgroundForTests(true);
        try {
            InteriorSync.request(server, r.id());
        } finally {
            InteriorSync.backgroundForTests(false);
        }
        h.assertTrue(InteriorSync.encoding(r.id()) && !InteriorSync.fromDisk(r.id()), "a background job");
        h.succeedWhen(() -> {
            h.assertTrue(!InteriorSync.encoding(r.id()) && InteriorSync.encoded(r.id()), "encoded in the background");
            h.assertTrue(InteriorSync.syncedBlocks(r.id()) == blocks, "the same blocks: " + InteriorSync.syncedBlocks(r.id()) + " / " + blocks);
        });
    }

    /**
     * M72: a region never encoded (a world from before M70) gets its miniature in the background when a fish or small animal
     * scans an unloaded column of it, instead of holding the chunk with a ticket (an old showcase on 26.2 kept ~60 000 interior
     * chunks loaded with one player); with an encoding or the switch off the scans load the chunk as before.
     */
    @GameTest(template = EMPTY, batch = SNAPSHOTS, timeoutTicks = 200)
    public static void scansOfARegionNeverEncodedWaitForItsMiniature(GameTestHelper h) {
        MinecraftServer server = h.getLevel().getServer();
        TankBlockEntity c = InteriorGameTests.tank(h, 2, 1, 2, 2, 1, 2, 0);
        InteriorRegion r = filled(h, c);
        int blocks = InteriorSync.syncedBlocks(r.id());
        h.assertTrue(!InteriorSync.viewComing(server, r) && !InteriorSync.encoding(r.id()), "encoded: the scans read the miniature or load the chunk, no job");
        InteriorSync.forgetForTest(r.id()); // no state, and no file: never saved
        int started = InteriorSync.viewEncodes;
        h.assertTrue(InteriorSync.viewComing(server, r) && InteriorSync.encoding(r.id()), "never encoded: a background job, the scan waits for it");
        h.assertTrue(InteriorSync.viewComing(server, r) && InteriorSync.viewEncodes == started + 1, "asked again: the same job");
        boolean saved = ServerConfig.PERFORMANCE_INTERIOR_SNAPSHOTS.get();
        try {
            ServerConfig.PERFORMANCE_INTERIOR_SNAPSHOTS.set(false);
            h.assertTrue(!InteriorSync.viewComing(server, r), "switch off: no miniature for the scans, they load the chunk");
        } finally {
            ServerConfig.PERFORMANCE_INTERIOR_SNAPSHOTS.set(saved);
        }
        h.succeedWhen(() -> {
            h.assertTrue(!InteriorSync.encoding(r.id()) && InteriorSync.encoded(r.id()), "encoded in the background");
            h.assertTrue(InteriorSync.syncedBlocks(r.id()) == blocks, "the same blocks: " + InteriorSync.syncedBlocks(r.id()) + " / " + blocks);
            h.assertTrue(InteriorSync.view(server, r) != null && !InteriorSync.viewComing(server, r), "the scans read the miniature now");
        });
    }

    /** Switch {@code performance.interiorSnapshots} off: encoded on the spot as before, nothing is written. */
    @GameTest(template = EMPTY, batch = SNAPSHOTS)
    public static void snapshotSwitchOff(GameTestHelper h) {
        MinecraftServer server = h.getLevel().getServer();
        boolean saved = ServerConfig.PERFORMANCE_INTERIOR_SNAPSHOTS.get();
        try {
            ServerConfig.PERFORMANCE_INTERIOR_SNAPSHOTS.set(false);
            TankBlockEntity c = InteriorGameTests.tank(h, 2, 1, 2, 2, 1, 2, 0);
            InteriorRegion r = filled(h, c);
            InteriorSync.forgetForTest(r.id());
            InteriorSync.backgroundForTests(true);
            try {
                InteriorSync.request(server, r.id());
            } finally {
                InteriorSync.backgroundForTests(false);
            }
            h.assertTrue(!InteriorSync.encoding(r.id()) && InteriorSync.encoded(r.id()), "encoded on the spot");
            InteriorSnapshots.worldSaved(server, true);
            h.assertTrue(!InteriorSnapshots.onDisk(server, r.id()), "nothing written with the switch off");
        } finally {
            ServerConfig.PERFORMANCE_INTERIOR_SNAPSHOTS.set(saved);
        }
        h.succeed();
    }

    // ------------------------------------------------------------------ S3: scan caches

    /** The equipment is scanned again after a change next to the tank, not every second; the care loop sees what came and went. */
    @GameTest(template = EMPTY, timeoutTicks = 200)
    public static void equipmentScanFollowsChangesOnly(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        TankBlockEntity c = InteriorGameTests.tank(h, 2, 2, 2, 2, 1, 2, 0);
        BlockPos below = new BlockPos(2, 1, 2);
        h.assertTrue(TankEquipment.cabinets(level, c).isEmpty(), "no cabinet yet");
        int scans = c.equipmentScans;
        h.runAfterDelay(40, () -> {
            TankEquipment.cabinets(level, c);
            h.assertTrue(c.equipmentScans == scans, "nothing changed: no new scan after 2 s (" + scans + " -> " + c.equipmentScans + ")");
            h.setBlock(below, ModBlocks.CABINET.get().defaultBlockState().setValue(CabinetBlock.FACING, Direction.SOUTH));
            TankCare.care(level, c, 20);
            h.assertTrue(TankEquipment.cabinets(level, c).size() == 1, "the care loop sees the new cabinet: scans " + scans + " -> " + c.equipmentScans + ", block " + h.getBlockState(below) + ", tank " + c.getTank().min() + " controller " + c.getBlockPos());
            h.assertTrue(c.equipmentScans == scans + 1, "one scan for the change: " + c.equipmentScans);
            h.runAfterDelay(25, () -> {
                h.setBlock(below, Blocks.AIR.defaultBlockState());
                TankCare.care(level, c, 20);
                h.assertTrue(TankEquipment.cabinets(level, c).isEmpty(), "the removed cabinet is gone");
                h.succeed();
            });
        });
    }

    /** The land of a terrarium is scanned again only when its interior changed. */
    @GameTest(template = EMPTY)
    public static void landScanFollowsInteriorChanges(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        TankBlockEntity c = InteriorGameTests.tank(h, 2, 1, 2, 1, 1, 1, 0);
        InteriorRegion r = InteriorGameTests.region(h, c);
        ServerLevel in = InteriorGameTests.interior(h);
        TankClimate.step(level, c, 0.001);
        int scans = c.climateScans;
        h.assertTrue(scans >= 1 && c.climateScanComplete, "scanned once, complete");
        c.climateScanTime -= 1000; // the scan is due
        TankClimate.step(level, c, 0.001);
        h.assertTrue(c.climateScans == scans, "nothing changed: no new scan");
        in.setBlockAndUpdate(r.toWorld(8, 0, 8), Blocks.GRASS_BLOCK.defaultBlockState());
        c.climateScanTime -= 1000;
        TankClimate.step(level, c, 0.001);
        h.assertTrue(c.climateScans == scans + 1, "the interior changed: scanned again");
        h.succeed();
    }

    // ------------------------------------------------------------------ F3: far fish

    /** M72: waits (up to 400 more ticks) until a decision of a fish was put off by the throttle, then switches the throttle back. */
    private static void putOff(GameTestHelper h, long before, int waited) {
        if (FishAiThrottle.skipped > before) {
            FishAiThrottle.forTests(null);
            h.succeed();
            return;
        }
        if (waited >= 400) {
            FishAiThrottle.forTests(null);
            throw new org.overengineer.bettacraft.gametest.framework.GameTestFailure("decisions were put off: " + (FishAiThrottle.skipped - before) + " in " + (100 + waited) + " ticks");
        }
        h.runAfterDelay(10, () -> putOff(h, before, waited + 10));
    }

    /** With the throttle on (no player near a GameTest), fish still swim, follow food and eat; their decisions were put off. */
    @GameTest(template = EMPTY, batch = "bettacraft_m70_fish", timeoutTicks = 600)
    public static void farFishStillSwimAndEat(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        FishAiThrottle.forTests(true);
        try {
            TankBlockEntity c = CritterGameTests.tank(h, 2, 2, 2, 5, 2, 2, 20000);
            c.getTank().setWaterQuality(1F);
            TankWaterVolume w = new TankWaterVolume(c.getTank());
            List<TankmateEntity> fish = new ArrayList<>();
            List<Vec3> start = new ArrayList<>();
            // M72: ten fish (was four): a decision is only put off when a fish needs one off its slot; four fish whose first
            // swims (wild before the care found their tank, a rest, the glass) lasted past the check had none (CI, Fabric)
            for (int i = 0; i < 10; i++) {
                Vec3 p = w.clamp(new Vec3(w.box().minX + 0.5 + (i % 5) * 0.6, w.box().minY + 0.6 + (i / 5) * 0.5, w.box().minZ + 0.5 + (i / 5) * 0.6), 0.35, 0.1, 0.2);
                TankmateEntity e = TankmateBreeding.spawn(level, c, TankmateSpecies.CARDINAL_TETRA, TankmateGenes.wild(TankmateSpecies.CARDINAL_TETRA),
                        i % 2 == 0, LifeStage.ADULT, 0, p);
                if (e == null) throw new GameTestFailure("no tetra");
                fish.add(e);
                start.add(e.position());
            }
            Vec3 food = w.clamp(new Vec3(w.box().maxX - 0.4, w.box().maxY - 0.4, w.box().maxZ - 0.4), 0.35, 0.1, 0.2);
            TankmateEntity hungry = fish.get(0);
            double before = hungry.position().distanceTo(food);
            long skipped = FishAiThrottle.skipped;
            hungry.setFoodTarget(food, level.getGameTime() + 110);
            h.runAfterDelay(100, () -> {
                try {
                    double moved = 0;
                    for (int i = 0; i < fish.size(); i++) moved = Math.max(moved, fish.get(i).position().distanceTo(start.get(i)));
                    h.assertTrue(moved > 0.5, "the far fish swim: " + moved);
                    double after = hungry.position().distanceTo(food);
                    h.assertTrue(after < before - 0.5, "it swam to the food: " + before + " -> " + after);
                    for (TankmateEntity m : fish) org.overengineer.bettacraft.entity.tankmate.TankmateCare.advance(level, c, m, 1.5);
                    TankCare.feed(level, c, new ItemStack(ModItems.BETTA_PELLETS.get()), 4);
                    for (TankmateEntity m : fish) h.assertTrue(m.health().daysSinceFed() < 0.01, "fed: " + m.health().daysSinceFed());
                } catch (RuntimeException e) {
                    FishAiThrottle.forTests(null);
                    throw e;
                }
                putOff(h, skipped, 0);
            });
        } catch (RuntimeException e) {
            FishAiThrottle.forTests(null);
            throw e;
        }
    }
}
