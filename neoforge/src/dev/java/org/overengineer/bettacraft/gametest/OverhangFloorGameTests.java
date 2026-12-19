package org.overengineer.bettacraft.gametest;

import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import org.overengineer.bettacraft.gametest.framework.GameTest;
import org.overengineer.bettacraft.gametest.framework.GameTestFailure;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import org.overengineer.bettacraft.gametest.framework.GameTestHolder;
import org.overengineer.bettacraft.gametest.framework.PrefixGameTestTemplate;
import org.overengineer.bettacraft.BettaCraft;
import org.overengineer.bettacraft.config.ServerConfig;
import org.overengineer.bettacraft.data.schema.Schemas;
import org.overengineer.bettacraft.plants.AquaticPlantBlock;
import org.overengineer.bettacraft.plants.InteriorPlant;
import org.overengineer.bettacraft.plants.InteriorPlants;
import org.overengineer.bettacraft.plants.PlantSpecies;
import org.overengineer.bettacraft.registry.ModBlocks;
import org.overengineer.bettacraft.registry.ModItems;
import org.overengineer.bettacraft.tank.TankBlockEntity;
import org.overengineer.bettacraft.tank.TankData;
import org.overengineer.bettacraft.tank.TankMoveMap;
import org.overengineer.bettacraft.tank.TankMultiblock;
import org.overengineer.bettacraft.tank.interior.InteriorEquipment;
import org.overengineer.bettacraft.tank.interior.InteriorManager;
import org.overengineer.bettacraft.tank.interior.InteriorRegion;
import org.overengineer.bettacraft.tank.interior.InteriorRegions;
import org.overengineer.bettacraft.tank.interior.InteriorSnapshot;
import org.overengineer.bettacraft.tank.interior.InteriorSync;
import org.overengineer.bettacraft.tank.interior.Substrate;
import org.overengineer.bettacraft.tank.interior.trowel.SubstrateTrowel;
import org.overengineer.bettacraft.tank.interior.trowel.TrowelData;
import org.overengineer.bettacraft.tank.interior.trowel.TrowelMode;

/**
 * M80.4: a real floor under an overhang (a tank that gets wider towards the top). The tank of most tests: a bottom block B,
 * the block T on it and the overhang O beside T (over the empty cell E beside B). The floor under O is the top layer of E,
 * 16 interior blocks above the bottom floor: substrate by hand and by the trowel (only on its own height), a plant and
 * decoration on it, the water chemistry counts it, the miniature's data has it at its height; taking O away or a block
 * under O gives its paid substrate back; a split that keeps O, the rescale of a growing tank and a turn keep it; breaking the
 * tank gives everything back; a region of the old layout (wall under O) is converted once, what lies there stays.
 */
@GameTestHolder(BettaCraft.MOD_ID)
@PrefixGameTestTemplate(false)
public final class OverhangFloorGameTests {
    private static final String EMPTY = "empty_32x10x32";
    private static final BlockPos B = new BlockPos(2, 1, 2), T = new BlockPos(2, 2, 2), O = new BlockPos(3, 2, 2);

    private OverhangFloorGameTests() {}

    private static void add(GameTestHelper h, BlockPos rel) {
        h.setBlock(rel, ModBlocks.TANK.get().defaultBlockState());
        TankMultiblock.onTankBlockAdded(h.getLevel(), h.absolutePos(rel), null);
    }

    private static TankBlockEntity controller(GameTestHelper h, BlockPos rel) {
        TankBlockEntity c = TankMultiblock.getController(h.getLevel(), h.absolutePos(rel));
        if (c == null) throw new GameTestFailure("no controller for " + rel);
        return c;
    }

    /** B, T and O as one tank with its interior built. */
    private static TankBlockEntity overhangTank(GameTestHelper h) {
        add(h, B);
        add(h, T);
        add(h, O);
        TankBlockEntity c = controller(h, B);
        h.assertTrue(c == controller(h, O) && c.getTank().memberCount() == 3 && !c.getTank().isCuboid(), "B, T and O form one tank");
        InteriorGameTests.region(h, c);
        return c;
    }

    private static InteriorRegion region(GameTestHelper h, TankBlockEntity c) {
        InteriorRegion r = InteriorRegions.get(h.getLevel().getServer()).get(c.getTank().regionId());
        if (r == null) throw new GameTestFailure("no region");
        return r;
    }

    /** The floor block under O at (x, z) of its cell: local y s - 1, x from s. */
    private static BlockPos ledge(InteriorRegion r, int x, int z) {
        int s = r.scale();
        return r.toWorld(s + x, s - 1, z);
    }

    private static BlockPos bottom(InteriorRegion r, int x, int z) {
        return new BlockPos(r.originX() + x, InteriorRegion.FLOOR_Y, r.originZ() + z);
    }

    private static int count(GameTestHelper h, AABB box, Item item) {
        int n = 0;
        for (ItemEntity e : h.getLevel().getEntitiesOfClass(ItemEntity.class, box, e -> e.getItem().is(item))) n += e.getItem().getCount();
        return n;
    }

    private static AABB around(GameTestHelper h) {
        return new AABB(h.absolutePos(new BlockPos(0, 0, 0))).expandTowards(10, 6, 10);
    }

    private static int active(ServerLevel in, InteriorRegion r, int ly) {
        int n = 0;
        for (int x = 0; x < r.sizeX(); x++)
            for (int z = 0; z < r.sizeZ(); z++) if (Substrate.active(in, r.toWorld(x, ly, z)) != null) n++;
        return n;
    }

    // ------------------------------------------------------------------ the floor and what goes on it

    @GameTest(template = EMPTY, timeoutTicks = 200)
    public static void overhangHasARealFloor(GameTestHelper h) {
        TankBlockEntity c = overhangTank(h);
        InteriorRegion r = region(h, c);
        ServerLevel in = InteriorGameTests.interior(h);
        int s = r.scale();
        h.assertTrue(r.hasCell(0, 0, 0) && r.hasCell(0, 1, 0) && r.hasCell(1, 1, 0) && !r.hasCell(1, 0, 0), "cells B, T, O; E empty");
        h.assertTrue(r.shellVersion() == InteriorRegion.SHELL_VERSION && r.floorAreas().size() == 2, "a new region: bottom floor + one ledge");
        // the whole layer under O is floor, also at its edges (flush with the walls of E, no gap)
        for (int x = 0; x < s; x++)
            for (int z = 0; z < s; z++) {
                h.assertTrue(in.getBlockState(ledge(r, x, z)).is(ModBlocks.INTERIOR_FLOOR.get()), "floor under O at " + x + "," + z);
                h.assertTrue(r.isFloorAt(ledge(r, x, z)), "isFloorAt " + x + "," + z);
            }
        h.assertTrue(in.getBlockState(r.toWorld(s, 3, 3)).is(ModBlocks.INTERIOR_WALL.get()), "E stays walled off towards B");
        h.assertTrue(in.getBlockState(r.toWorld(s + 3, 3, 3)).isAir(), "inside E: unreachable air");
        h.assertTrue(in.getBlockState(bottom(r, s + 3, 3)).is(ModBlocks.INTERIOR_WALL.get()), "no bottom floor under E");
        h.assertTrue(in.getBlockState(r.toWorld(3, s - 1, 3)).isAir() && !r.isFloorAt(r.toWorld(3, s - 1, 3)), "no floor between B and T");
        h.assertTrue(r.isFloorAt(bottom(r, 3, 3)) && !r.isFloorAt(bottom(r, s + 3, 3)), "bottom floor only under B");

        // substrate by hand: a sand block on the ledge, paid
        ServerPlayer p = MockPlayers.serverPlayer(h);
        p.teleportTo(in, r.originX() + s + 4.5, InteriorRegion.BASE_Y + s, r.originZ() + 4.5, java.util.Set.of(), 0, 0, false);
        p.gameMode.changeGameModeForPlayer(GameType.SURVIVAL);
        p.getInventory().clearContent();
        try {
            p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.SAND, 4));
            h.assertTrue(Substrate.use(p, InteractionHand.MAIN_HAND, ledge(r, 2, 2)), "substrate set on the ledge");
            h.assertTrue(Substrate.active(in, ledge(r, 2, 2)) != null && p.getMainHandItem().getCount() == 3, "sand on the ledge, one block paid");

            // the trowel fills the ledge, only on its own height (the bottom floor under B stays bare)
            ItemStack trowel = new ItemStack(ModItems.SUBSTRATE_TROWEL.get());
            TrowelData.of(trowel).withLinks(List.of(new TrowelData.Link(net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(Blocks.GRAVEL), 1)), 77)
                    .withMode(TrowelMode.FILL).store(trowel);
            p.setItemInHand(InteractionHand.MAIN_HAND, trowel);
            p.getInventory().add(new ItemStack(Items.GRAVEL, 64));
            p.getInventory().add(new ItemStack(Items.GRAVEL, 64));
            p.getInventory().add(new ItemStack(Items.GRAVEL, 64));
            p.getInventory().add(new ItemStack(Items.GRAVEL, 64));
            SubstrateTrowel.Result res = SubstrateTrowel.apply(p, InteractionHand.MAIN_HAND, ledge(r, 8, 8));
            h.assertTrue(res.outcome() == SubstrateTrowel.Outcome.DONE || res.changed() > 0, "trowel worked: " + res);
            h.assertTrue(res.changed() == s * s - 1, "the fill covers the bare ledge (" + (s * s - 1) + "), changed " + res.changed());
            h.assertTrue(active(in, r, s - 1) == s * s, "the whole ledge has substrate");
            h.assertTrue(active(in, r, -1) == 0, "the bottom floor stays bare");
        } finally {
            p.level().getServer().getPlayerList().remove(p);
        }

        // a plant roots in it, not under it; decoration stands on it
        BlockPos sup = ledge(r, 4, 4);
        h.assertTrue(InteriorPlants.supportProblem(PlantSpecies.ROTALA, in, sup, in.getBlockState(sup), Direction.UP) == null, "a stem plant roots on the ledge");
        h.assertTrue(InteriorPlants.supportProblem(PlantSpecies.ROTALA, in, sup, in.getBlockState(sup), Direction.DOWN) != null, "not under it");
        InteriorPlant plant = InteriorPlants.plantAt(in, r, PlantSpecies.ROTALA, s + 4, s, 4, 0, 7L);
        h.assertTrue(plant != null && in.getBlockState(r.toWorld(s + 4, s, 4)).getBlock() instanceof AquaticPlantBlock, "plant on the ledge");
        BlockPos litter = r.toWorld(s + 10, s, 10);
        h.assertTrue(ModBlocks.ALMOND_LEAF_LITTER.get().defaultBlockState().canSurvive(in, litter), "leaf litter lies on the ledge");
        in.setBlockAndUpdate(r.toWorld(s + 12, s, 12), Blocks.STONE.defaultBlockState());
        h.assertTrue(in.getBlockState(r.toWorld(s + 12, s, 12)).is(Blocks.STONE), "a stone stands on the ledge");

        // the miniature's data has the ledge's substrate at its height (a floor section of world section 1, y index of the ledge)
        InteriorSnapshot snap = new InteriorSnapshot();
        InteriorSync.encodeRegion(in, r, snap, Integer.MAX_VALUE);
        int wy = ledge(r, 0, 0).getY();
        boolean seen = false;
        for (InteriorSnapshot.Section sec : InteriorSnapshot.decode(snap.bytes())) {
            if (sec.sy() != InteriorSnapshot.floorSectionY(wy) || sec.sx() != (s >> 4) || sec.sz() != 0) continue;
            BlockState st = sec.palette()[sec.indices()[InteriorSnapshot.index((s + 3) & 15, wy & 15, 3)]];
            seen = st.is(Blocks.GRAVEL);
        }
        h.assertTrue(seen, "the miniature's data has gravel at the ledge's height");
        h.succeed();
    }

    @GameTest(template = EMPTY, timeoutTicks = 200)
    public static void overhangSubstrateCountsForTheWater(GameTestHelper h) {
        TankBlockEntity c = overhangTank(h);
        InteriorRegion r = region(h, c);
        ServerLevel in = InteriorGameTests.interior(h);
        int s = r.scale();
        InteriorEquipment eq = InteriorManager.equipment(h.getLevel().getServer(), r);
        h.assertTrue(eq.floorBlocks() == 2 * s * s, "floor blocks: under B and under O, " + eq.floorBlocks());
        for (int x = 0; x < 5; x++) Substrate.set(in, ledge(r, x, 0), Blocks.CALCITE.defaultBlockState(), false);
        h.assertTrue(eq.substrateCount() == 5 && eq.limeFloor() == 5, "counted as it is set: " + eq.substrateCount() + " / " + eq.limeFloor());
        r.equipment().markNeedsScan();
        eq = InteriorManager.equipment(h.getLevel().getServer(), r);
        h.assertTrue(eq.substrateCount() == 5 && eq.limeFloor() == 5 && eq.floorBlocks() == 2 * s * s,
                "a full scan counts the ledge too: " + eq.substrateCount() + " / " + eq.limeFloor() + " / " + eq.floorBlocks());
        Substrate.clear(in, ledge(r, 0, 0));
        h.assertTrue(eq.substrateCount() == 4 && eq.limeFloor() == 4, "taken out: counted down");
        h.succeed();
    }

    // ------------------------------------------------------------------ reshaping

    /** Taking O away: the substrate of the floor under it comes back like breaking (paid blocks), the rest of the tank stays. */
    @GameTest(template = EMPTY, timeoutTicks = 200)
    public static void removingTheOverhangRefundsItsFloor(GameTestHelper h) {
        TankBlockEntity c = overhangTank(h);
        InteriorRegion r = region(h, c);
        ServerLevel in = InteriorGameTests.interior(h);
        for (int x = 0; x < 3; x++) Substrate.set(in, ledge(r, x, 0), Blocks.SAND.defaultBlockState(), true);
        for (int x = 0; x < 2; x++) Substrate.set(in, bottom(r, x, 0), Blocks.RED_SAND.defaultBlockState(), true);
        h.getLevel().setBlockAndUpdate(h.absolutePos(O), Blocks.AIR.defaultBlockState());
        h.assertTrue(count(h, around(h), Items.SAND) == 3, "the ledge's 3 paid sand back, got " + count(h, around(h), Items.SAND));
        h.assertTrue(count(h, around(h), Items.RED_SAND) == 0, "the bottom floor's substrate stays");
        TankBlockEntity rest = controller(h, B);
        InteriorRegion nr = InteriorManager.ensureRegion(h.getLevel(), rest);
        h.assertTrue(rest.getTank().memberCount() == 2 && nr.fullBox() && !nr.hasOverhangs(), "B + T remain, no ledge");
        h.assertTrue(Substrate.active(in, bottom(nr, 0, 0)) != null && Substrate.active(in, bottom(nr, 1, 0)) != null, "bottom substrate kept");
        h.succeed();
    }

    /** A block put under O: the ledge becomes water (no floor there), its paid substrate comes back. */
    @GameTest(template = EMPTY, timeoutTicks = 200)
    public static void blockUnderTheOverhangRefundsItsFloor(GameTestHelper h) {
        TankBlockEntity c = overhangTank(h);
        InteriorRegion r = region(h, c);
        ServerLevel in = InteriorGameTests.interior(h);
        int s = r.scale();
        for (int x = 0; x < 4; x++) Substrate.set(in, ledge(r, x, 1), Blocks.SAND.defaultBlockState(), true);
        Substrate.set(in, bottom(r, 5, 5), Blocks.GRAVEL.defaultBlockState(), true);
        add(h, new BlockPos(3, 1, 2));
        TankBlockEntity m = controller(h, B);
        h.assertTrue(m.getTank().memberCount() == 4 && m.getTank().isCuboid(), "a 2x2x1 tank now");
        InteriorRegion nr = InteriorManager.ensureRegion(h.getLevel(), m);
        h.assertTrue(in.getBlockState(ledge(nr, 0, 1)).isAir() && !nr.isFloorAt(ledge(nr, 0, 1)), "where the ledge was is water now");
        h.assertTrue(count(h, around(h), Items.SAND) == 4, "the ledge's 4 paid sand back, got " + count(h, around(h), Items.SAND));
        h.assertTrue(count(h, around(h), Items.GRAVEL) == 0 && Substrate.active(in, bottom(nr, 5, 5)) != null, "the bottom floor keeps its gravel");
        h.assertTrue(active(in, nr, -1) == 1, "nothing else on the new bottom floor (under the new block it is bare): " + active(in, nr, -1));
        h.assertTrue(in.getBlockState(bottom(nr, s + 3, 3)).is(ModBlocks.INTERIOR_FLOOR.get()), "the new block has its own bottom floor");
        h.succeed();
    }

    /** A block beside B taken away again (a split that keeps O): the ledge keeps its substrate in the new region. */
    @GameTest(template = EMPTY, timeoutTicks = 200)
    public static void splitKeepsTheOverhangFloor(GameTestHelper h) {
        TankBlockEntity c = overhangTank(h);
        add(h, new BlockPos(2, 1, 3)); // a block beside B (south)
        c = controller(h, B);
        h.assertTrue(c.getTank().memberCount() == 4, "4 blocks");
        InteriorRegion r = InteriorManager.ensureRegion(h.getLevel(), c);
        ServerLevel in = InteriorGameTests.interior(h);
        int s = r.scale();
        h.assertTrue(r.hasOverhangs(), "O is still an overhang");
        for (int x = 0; x < s; x++) Substrate.set(in, ledge(r, x, 3), Blocks.SAND.defaultBlockState(), true);
        h.getLevel().setBlockAndUpdate(h.absolutePos(new BlockPos(2, 1, 3)), Blocks.AIR.defaultBlockState());
        TankBlockEntity rest = controller(h, B);
        InteriorRegion nr = InteriorManager.ensureRegion(h.getLevel(), rest);
        h.assertTrue(rest.getTank().memberCount() == 3 && nr.hasOverhangs(), "B, T, O remain with the ledge");
        h.assertTrue(active(in, nr, s - 1) == s, "the ledge keeps its " + s + " sand, has " + active(in, nr, s - 1));
        h.assertTrue(count(h, around(h), Items.SAND) == 0, "nothing of it dropped");
        h.succeed();
    }

    /** A turned tank (a mover brings it back a quarter turn round): the ledge turns with its cell and keeps its substrate. */
    @GameTest(template = EMPTY, timeoutTicks = 200)
    public static void turnKeepsTheOverhangFloor(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        TankBlockEntity c = overhangTank(h);
        InteriorRegion r = region(h, c);
        ServerLevel in = InteriorGameTests.interior(h);
        int s = r.scale();
        for (int x = 0; x < s; x++)
            for (int z = 0; z < s; z++) Substrate.set(in, ledge(r, x, z), Blocks.SAND.defaultBlockState(), false);
        Substrate.set(in, bottom(r, 1, 1), Blocks.GRAVEL.defaultBlockState(), false);
        TankData before = TankData.load(c.getTank().save());
        TankData moved = TankData.load(c.getTank().save());
        BlockPos from = c.getTank().min();
        TankMoveMap map = new TankMoveMap(from, from.offset(0, 0, 8), TankMoveMap.rotations().get(1));
        moved.relocate(map, null);
        InteriorManager.onTankTurned(level, before, moved, map);
        InteriorRegion rt = InteriorRegions.get(level.getServer()).get(moved.regionId());
        h.assertTrue(rt != null && rt.id() != r.id() && rt.hasOverhangs(), "the turned tank has a new region with a ledge");
        h.assertTrue(map.upright(), "a turn about the vertical axis");
        h.assertTrue(active(in, rt, s - 1) == s * s, "the ledge keeps all its sand: " + active(in, rt, s - 1));
        h.assertTrue(active(in, rt, -1) == 1, "the bottom floor keeps its gravel");
        int[] a = rt.floorAreas().get(1);
        h.assertTrue(Substrate.active(in, new BlockPos(a[0], a[1], a[2])) != null, "the sand lies on the turned ledge");
        h.succeed();
    }

    /** A tank growing past interiorScale8Above: the coarser interior keeps the ledge's substrate on its own ledge. */
    @GameTest(template = EMPTY, batch = "bettacraft_m804_rescale", timeoutTicks = 200)
    public static void rescaleKeepsTheOverhangFloor(GameTestHelper h) {
        int saved = ServerConfig.INTERIOR_SCALE8_ABOVE.get();
        TestGuards.atEnd(h, () -> ServerConfig.INTERIOR_SCALE8_ABOVE.set(saved));
        ServerConfig.INTERIOR_SCALE8_ABOVE.set(2);
        TankBlockEntity c = overhangTank(h);
        InteriorRegion r = region(h, c);
        ServerLevel in = InteriorGameTests.interior(h);
        h.assertTrue(r.scale() == 16, "scale 16 at 2 blocks wide");
        for (int x = 0; x < 16; x++)
            for (int z = 0; z < 16; z++) Substrate.set(in, ledge(r, x, z), Blocks.SAND.defaultBlockState(), false);
        add(h, new BlockPos(4, 2, 2)); // a second overhang beside O: 3 blocks wide
        TankBlockEntity m = controller(h, B);
        InteriorRegion nr = InteriorManager.ensureRegion(h.getLevel(), m);
        h.assertTrue(nr.scale() == 8 && m.getTank().memberCount() == 4, "scale 8 now, " + nr.scale());
        int onO = 0, onNew = 0;
        for (int x = 0; x < 8; x++)
            for (int z = 0; z < 8; z++) {
                if (Substrate.active(in, nr.toWorld(8 + x, 7, z)) != null) onO++;
                BlockPos n = nr.toWorld(16 + x, 7, z);
                if (Substrate.active(in, n) != null) onNew++;
                h.assertTrue(in.getBlockState(n).is(ModBlocks.INTERIOR_FLOOR.get()), "the new overhang has a floor");
            }
        h.assertTrue(onO == 64 && onNew == 0, "O's ledge keeps its sand (" + onO + "), the new one is bare (" + onNew + ")");
        h.succeed();
    }

    /** Breaking the whole tank block by block: the ledge's paid substrate and the bottom floor's come back. */
    @GameTest(template = EMPTY, timeoutTicks = 200)
    public static void breakingTheTankRefundsTheOverhangFloor(GameTestHelper h) {
        TankBlockEntity c = overhangTank(h);
        InteriorRegion r = region(h, c);
        ServerLevel in = InteriorGameTests.interior(h);
        for (int x = 0; x < 2; x++) Substrate.set(in, ledge(r, x, 5), Blocks.SAND.defaultBlockState(), true);
        Substrate.set(in, bottom(r, 3, 3), Blocks.SAND.defaultBlockState(), true);
        for (BlockPos p : List.of(T, B, O)) h.getLevel().setBlockAndUpdate(h.absolutePos(p), Blocks.AIR.defaultBlockState());
        h.assertTrue(count(h, around(h), Items.SAND) == 3, "all 3 paid sand back, got " + count(h, around(h), Items.SAND));
        h.succeed();
    }

    // ------------------------------------------------------------------ old worlds

    /**
     * A region of a world from before M80.4 (an invisible wall under the overhang, layout 1): the region list migrates to layout
     * 1, the tank's first tick converts the wall into an empty floor once; a block lying there stays; the floor counts.
     */
    @GameTest(template = EMPTY, timeoutTicks = 200)
    public static void oldRegionWithOverhangIsConverted(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        TankBlockEntity c = overhangTank(h);
        InteriorRegion r = region(h, c);
        ServerLevel in = InteriorGameTests.interior(h);
        int s = r.scale();
        // the old layout: wall under O, one block of something else there
        BlockState wall = ModBlocks.INTERIOR_WALL.get().defaultBlockState();
        for (int x = 0; x < s; x++)
            for (int z = 0; z < s; z++) in.setBlock(ledge(r, x, z), wall, Block.UPDATE_CLIENTS);
        in.setBlock(ledge(r, 5, 5), Blocks.MOSSY_COBBLESTONE.defaultBlockState(), Block.UPDATE_CLIENTS);
        // the saved list of before M80.4 (schema 5, no layout) migrates to layout 1
        CompoundTag old = new CompoundTag();
        old.putInt("schema", 5);
        ListTag list = new ListTag();
        CompoundTag reg = r.save();
        reg.remove("shell");
        list.add(reg);
        old.put("regions", list);
        InteriorRegion loaded = InteriorRegion.load(Schemas.INTERIOR_REGIONS.migrate(old).getListOrEmpty("regions").getCompoundOrEmpty(0));
        h.assertTrue(loaded.shellVersion() == 1, "an old region has layout 1: " + loaded.shellVersion());
        r.setShellVersion(1);
        // the tank's first tick
        InteriorManager.checkRegionOwner(level, c);
        h.assertTrue(r.shellVersion() == InteriorRegion.SHELL_VERSION, "converted");
        int floors = 0;
        for (int x = 0; x < s; x++)
            for (int z = 0; z < s; z++) if (in.getBlockState(ledge(r, x, z)).is(ModBlocks.INTERIOR_FLOOR.get())) floors++;
        h.assertTrue(floors == s * s - 1, "the wall became floor: " + floors);
        h.assertTrue(in.getBlockState(ledge(r, 5, 5)).is(Blocks.MOSSY_COBBLESTONE), "the block that lay there stays");
        h.assertTrue(active(in, r, s - 1) == 0, "the new floor is bare");
        h.assertTrue(InteriorManager.upgradeShell(level.getServer(), r) == 0, "only once");
        InteriorEquipment eq = InteriorManager.equipment(level.getServer(), r);
        h.assertTrue(eq.floorBlocks() == 2 * s * s - 1, "the new floor counts: " + eq.floorBlocks());
        // and it takes substrate like any floor
        Substrate.set(in, ledge(r, 1, 1), Blocks.SAND.defaultBlockState(), false);
        h.assertTrue(Substrate.active(in, ledge(r, 1, 1)) != null, "substrate on the converted floor");
        h.succeed();
    }
}
