package org.overengineer.bettacraft.gametest;

import org.overengineer.bettacraft.gametest.framework.GameTestFailure;
import static org.overengineer.bettacraft.gametest.HiredAquaristGameTests.betta;
import static org.overengineer.bettacraft.gametest.HiredAquaristGameTests.cleanup;
import static org.overengineer.bettacraft.gametest.HiredAquaristGameTests.floor;
import static org.overengineer.bettacraft.gametest.HiredAquaristGameTests.logged;
import static org.overengineer.bettacraft.gametest.HiredAquaristGameTests.player;
import static org.overengineer.bettacraft.gametest.HiredAquaristGameTests.put;
import static org.overengineer.bettacraft.gametest.HiredAquaristGameTests.tankAt;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import org.overengineer.bettacraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BedPart;
import net.minecraft.world.phys.Vec3;
import org.overengineer.bettacraft.gametest.framework.GameTestHolder;
import org.overengineer.bettacraft.gametest.framework.PrefixGameTestTemplate;
import org.overengineer.bettacraft.BettaCraft;
import org.overengineer.bettacraft.aquarist.AquaristArrival;
import org.overengineer.bettacraft.aquarist.AquaristEntity;
import org.overengineer.bettacraft.aquarist.AquaristTask;
import org.overengineer.bettacraft.equipment.CabinetBlock;
import org.overengineer.bettacraft.plumbing.WaterDeviceBlock;
import org.overengineer.bettacraft.registry.ModBlocks;
import org.overengineer.bettacraft.registry.ModItems;
import org.overengineer.bettacraft.tank.TankBlockEntity;

/**
 * M69.5 point 6: the pathing guard of the showcase case. Lena (station "Aquaristen-Team") also cared for a tank of the row in front
 * (the controller against a single tank: a 3x2x2 tank on cabinets, a water change controller, pipes, a drain, a reservoir on a
 * raised floor, a level sensor with a lamp) and said "I cannot get to a tank": the path went to the tank block itself, which the
 * ground navigation lifts on top of the tank, so the nearest node was on the devices around it. The layout is that of the
 * showcase world (relative to the controller tank), her home behind three tanks on the ground.
 */
@GameTestHolder(BettaCraft.MOD_ID)
@PrefixGameTestTemplate(false)
public final class AquaristReachGameTests {
    private static final String EMPTY = "empty_32x10x32";
    /** The controller tank's min corner (on cabinets, the ground at y 0). */
    static final BlockPos T = new BlockPos(4, 2, 4);

    private AquaristReachGameTests() {}

    private static void check(boolean ok, String what) {
        if (!ok) throw new GameTestFailure(what);
    }

    /** The station "controller against a single tank" of the showcase's water row around {@link #T}; returns the tank. */
    static TankBlockEntity contactStation(GameTestHelper h, ServerPlayer owner) {
        for (int x = 0; x < 3; x++)
            for (int z = 0; z < 2; z++)
                h.setBlock(T.offset(x, -1, z), ModBlocks.CABINET.get().defaultBlockState().setValue(CabinetBlock.FACING, Direction.NORTH));
        TankBlockEntity c = tankAt(h, h.absolutePos(T), owner.getUUID());
        for (int x = 3; x <= 5; x++) for (int z = 0; z <= 2; z++) h.setBlock(T.offset(x, -1, z), Blocks.POLISHED_ANDESITE);
        h.setBlock(T.offset(3, 0, 1), ModBlocks.WATER_CHANGE_CONTROLLER.get().defaultBlockState().setValue(WaterDeviceBlock.FACING, Direction.EAST));
        h.setBlock(T.offset(3, 0, 2), ModBlocks.STAINLESS_STEEL_PIPE.get());
        h.setBlock(T.offset(4, 0, 2), ModBlocks.STAINLESS_STEEL_PIPE.get());
        h.setBlock(T.offset(5, 0, 2), ModBlocks.RESERVOIR.get());
        h.setBlock(T.offset(3, 0, 0), ModBlocks.STAINLESS_STEEL_PIPE.get());
        h.setBlock(T.offset(4, 0, 0), ModBlocks.STAINLESS_STEEL_PIPE.get());
        h.setBlock(T.offset(5, 0, 0), ModBlocks.DRAIN.get());
        h.setBlock(T.offset(-1, -1, 0), Blocks.POLISHED_ANDESITE);
        h.setBlock(T.offset(-1, 0, 0), ModBlocks.LEVEL_SENSOR.get());
        h.setBlock(T.offset(-1, 1, 0), Blocks.REDSTONE_LAMP);
        return c;
    }

    /** Her home of the showcase (basin, reservoir west, chest east, bed head 4 east); returns the basin. */
    static BlockPos showcaseHome(GameTestHelper h) {
        BlockPos basin = T.offset(3, -1, 13);
        h.setBlock(basin, ModBlocks.BREEDING_BASIN.get());
        h.setBlock(basin.west(), ModBlocks.RESERVOIR.get());
        h.setBlock(basin.east(), Blocks.CHEST);
        BlockState foot = Blocks.BED.pick(net.minecraft.world.item.DyeColor.RED).defaultBlockState().setValue(BedBlock.FACING, Direction.EAST).setValue(BedBlock.PART, BedPart.FOOT);
        h.setBlock(basin.offset(3, 0, 0), foot);
        h.setBlock(basin.offset(4, 0, 0), foot.setValue(BedBlock.PART, BedPart.HEAD));
        return basin;
    }

    /**
     * The showcase case with her AI on: she starts where Lena stood wedged (on the foot of the breeding basin, south of it), fetches
     * food, walks to the three tanks of her row and to the controller tank of the row in front, feeds every one and never says
     * that she cannot get to a tank.
     */
    @GameTest(template = EMPTY, batch = "bettacraft_m695_reach", timeoutTicks = 3000)
    public static void reachesTheTankAmongTheDevices(GameTestHelper h) {
        floor(h);
        ServerPlayer sp = player(h);
        List<TankBlockEntity> tanks = new ArrayList<>();
        tanks.add(contactStation(h, sp));
        for (int i = 0; i < 3; i++) tanks.add(tankAt(h, h.absolutePos(T.offset(-1 + 5 * i, -1, 9)), sp.getUUID()));
        long seed = 69500;
        for (TankBlockEntity c : tanks) betta(h, c, seed++).health().feedPoorly(3);
        BlockPos basin = showcaseHome(h);
        put(org.overengineer.bettacraft.platform.Platform.get().itemHandler(h.getLevel(), h.absolutePos(basin.east()), null),
                new ItemStack(ModItems.BETTA_PELLETS.get(), 64));
        AquaristEntity npc = AquaristArrival.spawnHiredHomeless(h.getLevel(), sp.getUUID(), "tester", h.absoluteVec(new Vec3(basin.getX() + 0.5, basin.getY() + 0.25, basin.getZ() + 1.175)));
        check(npc.setHome(h.getLevel(), h.absolutePos(basin), h.absolutePos(basin.offset(4, 0, 0))), "her home");
        npc.alwaysDay = true;
        h.succeedWhen(() -> {
            check(npc.complaints().stream().noneMatch(k -> k.startsWith("unreachable")), "she says she cannot get to a tank (at " + npc.blockPosition() + ")");
            for (TankBlockEntity c : tanks)
                check(logged(c.getTank(), "log.bettacraft.aquarist.fed"), "fed " + c.getBlockPos() + " (she is at " + npc.blockPosition() + ", job " + npc.currentJob() + ")");
            cleanup(h, sp.getUUID());
        });
    }

    /**
     * Vanilla lets a mob path through every block whose collision is not a full cube unless the block says otherwise: the
     * aquarist walked into the breeding basin (its node counted as open air) and stood wedged on its foot. None of our
     * blocks a mob cannot pass (devices, pipes, tanks, the basin) may be pathfindable on land; low ones (up to a slab) and
     * plants stay walkable.
     */
    @GameTest(template = EMPTY, batch = "bettacraft_m695_paths", timeoutTicks = 20)
    public static void devicesAreNoPathThrough(GameTestHelper h) {
        List<String> bad = new ArrayList<>();
        for (net.minecraft.world.level.block.Block b : net.minecraft.core.registries.BuiltInRegistries.BLOCK) {
            net.minecraft.resources.Identifier id = net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(b);
            // the tank: its collision is only the glass, the animals inside walk and swim in it (the aquarist's own nodes avoid it)
            if (!BettaCraft.MOD_ID.equals(id.getNamespace()) || "tank".equals(id.getPath())) continue;
            BlockState s = b.defaultBlockState();
            net.minecraft.world.phys.shapes.VoxelShape shape;
            try {
                shape = s.getCollisionShape(net.minecraft.world.level.EmptyBlockGetter.INSTANCE, BlockPos.ZERO);
            } catch (RuntimeException e) {
                continue; // a shape that needs its block entity
            }
            if (shape.isEmpty() || shape.max(Direction.Axis.Y) <= 0.6) continue; // stepped over like a slab or a carpet
            if (s.isPathfindable(net.minecraft.world.level.pathfinder.PathComputationType.LAND)) bad.add(id.getPath());
        }
        check(bad.isEmpty(), "mobs would path through " + bad);
        // the aquarist's own nodes: a tank block is a wall for him
        h.setBlock(new BlockPos(2, 1, 2), ModBlocks.TANK.get());
        var nodes = new org.overengineer.bettacraft.aquarist.AquaristEntity.TankAvoidingNodes();
        AquaristEntity npc = org.overengineer.bettacraft.registry.ModEntities.HIRED_AQUARIST.get().create(h.getLevel(), net.minecraft.world.entity.EntitySpawnReason.MOB_SUMMONED);
        if (npc == null) throw new GameTestFailure("no aquarist");
        npc.snapTo(h.absoluteVec(new Vec3(5.5, 1, 5.5)));
        var ctx = new net.minecraft.world.level.pathfinder.PathfindingContext(h.getLevel(), npc);
        BlockPos at = h.absolutePos(new BlockPos(2, 1, 2));
        check(nodes.getPathType(ctx, at.getX(), at.getY(), at.getZ()) == net.minecraft.world.level.pathfinder.PathType.BLOCKED, "a tank block is a wall for him");
        h.succeed();
    }
}
