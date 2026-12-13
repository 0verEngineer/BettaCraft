package org.overengineer.bettacraft.gametest;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import org.overengineer.bettacraft.gametest.framework.GameTest;
import org.overengineer.bettacraft.gametest.framework.GameTestFailure;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import org.overengineer.bettacraft.gametest.framework.GameTestHolder;
import org.overengineer.bettacraft.gametest.framework.PrefixGameTestTemplate;
import org.overengineer.bettacraft.BettaCraft;
import org.overengineer.bettacraft.config.Feature;
import org.overengineer.bettacraft.config.Features;
import org.overengineer.bettacraft.equipment.TankLightBlock;
import org.overengineer.bettacraft.plants.AquaticPlantBlock;
import org.overengineer.bettacraft.plants.AttachedPlantBlock;
import org.overengineer.bettacraft.plants.InteriorPlant;
import org.overengineer.bettacraft.plants.InteriorPlants;
import org.overengineer.bettacraft.plants.PlantPart;
import org.overengineer.bettacraft.plants.PlantSpecies;
import org.overengineer.bettacraft.registry.ModBlocks;
import org.overengineer.bettacraft.tank.TankBlockEntity;
import org.overengineer.bettacraft.tank.TankInteractions;
import org.overengineer.bettacraft.tank.TankMultiblock;
import org.overengineer.bettacraft.tank.interior.InteriorManager;
import org.overengineer.bettacraft.tank.interior.InteriorRegion;
import org.overengineer.bettacraft.tank.interior.InteriorSnapshot;
import org.overengineer.bettacraft.tank.interior.InteriorWorldOps;
import org.overengineer.bettacraft.tank.interior.Substrate;

/**
 * M79.6 GameTests: epiphytes and mosses on the sides of blocks in the tank interior. Put on by a player
 * ({@code ServerPlayerGameMode.useItemOn} on a side face): on stone, on the side of substrate, under a block (mosses), never
 * on the glass or in the substrate; the plant grows away from its face (every block turned, nothing inside the support),
 * keeps its face through saving and in the snapshot of the miniature, stays when its support is broken; full-grown it
 * spreads onto free sides nearby (the same way in two equal tanks: reproducible). With the switch off it is as before.
 */
@GameTestHolder(BettaCraft.MOD_ID)
@PrefixGameTestTemplate(false)
public final class EpiphyteSideGameTests {
    private static final String EMPTY = "empty_32x10x32";

    private EpiphyteSideGameTests() {}

    // ------------------------------------------------------------------ helpers

    private static TankBlockEntity tank(GameTestHelper h, int x, int y, int z, int sx, int sy, int sz, long water) {
        for (int a = 0; a < sx; a++)
            for (int b = 0; b < sy; b++)
                for (int c = 0; c < sz; c++) {
                    BlockPos p = new BlockPos(x + a, y + b, z + c);
                    h.setBlock(p, ModBlocks.TANK.get().defaultBlockState());
                    TankMultiblock.onTankBlockAdded(h.getLevel(), h.absolutePos(p), null);
                }
        TankBlockEntity c = TankMultiblock.getController(h.getLevel(), h.absolutePos(new BlockPos(x, y, z)));
        if (c == null) throw new GameTestFailure("tank did not form");
        if (water > 0) TankInteractions.changeWater(h.getLevel(), c, water);
        c.getTank().setWaterTemp(25F);
        c.getTank().setTargetTemp(25F);
        return c;
    }

    private static ServerLevel interior(GameTestHelper h) {
        ServerLevel l = InteriorManager.interiorLevel(h.getLevel().getServer());
        if (l == null) throw new GameTestFailure("interior dimension not loaded");
        return l;
    }

    private static InteriorRegion region(GameTestHelper h, TankBlockEntity c) {
        interior(h);
        return InteriorManager.ensureRegion(h.getLevel(), c);
    }

    private static ServerPlayer playerIn(GameTestHelper h, ServerLevel level, BlockPos at) {
        ServerPlayer sp = MockPlayers.serverPlayer(h);
        sp.teleportTo(level, at.getX() + 0.5, at.getY(), at.getZ() + 0.5, java.util.Set.of(), 0F, 0F, false);
        sp.gameMode.changeGameModeForPlayer(GameType.SURVIVAL);
        sp.getInventory().setSelectedSlot(8);
        return sp;
    }

    /** Uses the item on a face of a block, like a right-click. */
    private static void use(ServerPlayer sp, ServerLevel level, BlockPos pos, Direction face, ItemStack stack) {
        sp.setItemInHand(InteractionHand.MAIN_HAND, stack);
        Vec3 hit = Vec3.atCenterOf(pos).add(face.getStepX() * 0.5, face.getStepY() * 0.5, face.getStepZ() * 0.5);
        sp.gameMode.useItemOn(sp, level, stack, InteractionHand.MAIN_HAND, new BlockHitResult(hit, face, pos, false));
    }

    private static void check(boolean ok, String what) {
        if (!ok) throw new GameTestFailure(what);
    }

    /** Every interior block of a plant's species with the plant's own blocks: their positions. */
    private static List<BlockPos> blocksOf(ServerLevel in, InteriorRegion r, InteriorPlant p) {
        List<BlockPos> out = new ArrayList<>();
        InteriorWorldOps.forEachBlock(in, r.originX(), InteriorRegion.BASE_Y, r.originZ(), r.originX() + r.sizeX() - 1,
                InteriorRegion.BASE_Y + r.sizeY() - 1, r.originZ() + r.sizeZ() - 1, (x, y, z, st) -> {
                    BlockPos at = new BlockPos(x, y, z);
                    if (InteriorPlants.speciesOf(st) == p.species && InteriorPlants.ownerOf(r, at, p.species) == p) out.add(at);
                });
        return out;
    }

    private static void light(GameTestHelper h, BlockPos rel) {
        h.setBlock(rel, ModBlocks.TANK_LIGHT.get().defaultBlockState().setValue(TankLightBlock.LIT, true));
    }

    // ------------------------------------------------------------------ putting on

    /**
     * A Java fern put by a player on the north side of a stone sits there and grows north (every block turned, none in the
     * stone); an Anubias on the side of a gravel block, not on its top; nothing on the glass; Java moss under a stone hangs
     * down. The face survives saving and the snapshot of the miniature; breaking the stone leaves the plant (as before).
     */
    @GameTest(template = EMPTY, timeoutTicks = 100)
    public static void epiphytesSitOnTheSidesOfBlocks(GameTestHelper h) {
        check(Features.enabled(Feature.EPIPHYTE_SIDES), "the switch is on by default");
        TankBlockEntity c = tank(h, 2, 1, 2, 2, 1, 1, 2000);
        InteriorRegion r = region(h, c);
        ServerLevel in = interior(h);
        ServerPlayer sp = playerIn(h, in, r.toWorld(4, 0, 4));
        try {
            // a full-grown Java fern on the north side of a floating stone
            BlockPos stone = r.toWorld(12, 6, 10);
            in.setBlock(stone, Blocks.STONE.defaultBlockState(), 3);
            PlantSpecies fern = PlantSpecies.JAVA_FERN;
            use(sp, in, stone, Direction.NORTH, InteriorPlants.item(fern, fern.stages()).copyWithCount(2));
            InteriorPlant p = r.plants().at(12, 6, 9);
            check(p != null && p.species == fern, "fern on the side of the stone: " + r.plants().all());
            check(p.face == Direction.NORTH, "it sits on the north face: " + p.face);
            check(sp.getMainHandItem().getCount() == 1, "one item used");
            check(p.stage == fern.stages(), "planted full-grown: " + p);
            BlockState root = in.getBlockState(stone.north());
            check(root.getBlock() instanceof AttachedPlantBlock && root.getValue(AttachedPlantBlock.ATTACH) == Direction.NORTH
                    && root.getValue(AquaticPlantBlock.PART) == PlantPart.ROOT, "root block turned north: " + root);
            List<BlockPos> blocks = blocksOf(in, r, p);
            check(blocks.size() > 10 && blocks.size() == p.blocks, "its blocks: " + blocks.size() + " (index " + p.blocks + ")");
            int farthest = 0;
            for (BlockPos b : blocks) {
                BlockState st = in.getBlockState(b);
                check(st.getValue(AttachedPlantBlock.ATTACH) == Direction.NORTH, "every block turned north: " + st + " at " + b);
                check(b.getZ() <= stone.getZ() - 1, "nothing in or behind the stone: " + b);
                farthest = Math.max(farthest, stone.getZ() - b.getZ());
            }
            check(farthest >= 4, "the fern grows away from the stone: " + farthest);
            check(in.getBlockState(stone).is(Blocks.STONE), "the stone stays");
            // an Anubias on the east side of a gravel block (substrate), not on its top
            BlockPos gravel = r.toWorld(20, 0, 10);
            in.setBlock(gravel, Blocks.GRAVEL.defaultBlockState(), 3);
            ItemStack anubias = InteriorPlants.item(PlantSpecies.ANUBIAS_NANA, 0).copyWithCount(3);
            use(sp, in, gravel, Direction.UP, anubias);
            check(r.plants().at(20, 1, 10) == null && sp.getMainHandItem().getCount() == 3, "no Anubias buried in the substrate");
            use(sp, in, gravel, Direction.EAST, sp.getMainHandItem());
            InteriorPlant a = r.plants().at(21, 0, 10);
            check(a != null && a.face == Direction.EAST, "Anubias on the side of the substrate: " + a);
            check(in.getBlockState(gravel.east()).getValue(AttachedPlantBlock.ATTACH) == Direction.EAST, "its cutting faces east");
            // never on the glass: a glass block and the wall of the interior
            BlockPos glass = r.toWorld(26, 6, 4);
            in.setBlock(glass, Blocks.GLASS.defaultBlockState(), 3);
            int n = r.plants().size();
            use(sp, in, glass, Direction.SOUTH, sp.getMainHandItem());
            check(r.plants().size() == n && in.getBlockState(glass.south()).isAir(), "nothing on a glass block");
            BlockPos wall = r.toWorld(-1, 6, 6);
            check(InteriorManager.isShellBlock(in.getBlockState(wall)), "the wall of the interior at " + wall + ": " + in.getBlockState(wall));
            use(sp, in, wall, Direction.EAST, sp.getMainHandItem());
            check(r.plants().size() == n && in.getBlockState(wall.east()).isAir(), "nothing on the glass wall");
            check(sp.getMainHandItem().getCount() == 2, "the refused cuttings stay in the hand: " + sp.getMainHandItem().getCount());
            // Java moss under a stone hangs down
            BlockPos roof = r.toWorld(6, 10, 12);
            in.setBlock(roof, Blocks.COBBLESTONE.defaultBlockState(), 3);
            use(sp, in, roof, Direction.DOWN, InteriorPlants.item(PlantSpecies.JAVA_MOSS, PlantSpecies.JAVA_MOSS.stages()));
            InteriorPlant moss = r.plants().at(6, 9, 12);
            check(moss != null && moss.face == Direction.DOWN, "moss under the stone: " + moss);
            for (BlockPos b : blocksOf(in, r, moss)) check(b.getY() < roof.getY(), "the moss hangs below the stone: " + b);
            // saved and loaded: the faces stay
            InteriorRegion again = InteriorRegion.load(r.save());
            check(again.plants().at(12, 6, 9).face == Direction.NORTH && again.plants().at(21, 0, 10).face == Direction.EAST
                    && again.plants().at(6, 9, 12).face == Direction.DOWN, "faces saved with the region");
            // the snapshot of the miniature carries the turned blocks
            InteriorSnapshot snap = new InteriorSnapshot();
            BlockState[] states = new BlockState[InteriorSnapshot.SECTION_VOLUME];
            java.util.Arrays.fill(states, Blocks.AIR.defaultBlockState());
            states[InteriorSnapshot.index(1, 2, 3)] = root;
            snap.addSection(0, 0, 0, states);
            BlockState back = InteriorSnapshot.decode(snap.bytes()).getFirst().palette()[1];
            check(back == root, "the snapshot keeps the face: " + back);
            // breaking the stone leaves the plant (like every plant before: no support check)
            int before = blocksOf(in, r, p).size();
            sp.gameMode.changeGameModeForPlayer(GameType.CREATIVE);
            sp.gameMode.destroyBlock(stone);
            check(in.getBlockState(stone).isAir(), "stone broken");
            check(r.plants().all().contains(p) && blocksOf(in, r, p).size() == before, "the fern stays: " + p);
        } finally {
            sp.level().getServer().getPlayerList().remove(sp);
        }
        h.succeed();
    }

    // ------------------------------------------------------------------ spreading

    /** Builds a tank with a lit light, a stone wall and a full-grown Java fern on its side (seed 4711). */
    private static InteriorPlant fernTank(GameTestHelper h, int z, List<Object> out) {
        TankBlockEntity c = tank(h, 2, 1, z, 2, 1, 1, 2000);
        light(h, new BlockPos(2, 2, z));
        light(h, new BlockPos(3, 2, z));
        InteriorRegion r = region(h, c);
        ServerLevel in = interior(h);
        // a stone wall across the tank: room on both sides
        for (int x = 8; x < 24; x++) for (int y = 0; y < 12; y++) in.setBlock(r.toWorld(x, y, 8), Blocks.STONE.defaultBlockState(), 3);
        InteriorPlant p = InteriorPlants.plantAt(in, r, PlantSpecies.JAVA_FERN, 16, 5, 7, PlantSpecies.JAVA_FERN.stages(), 4711L, Direction.NORTH);
        check(p != null && p.face == Direction.NORTH && p.fullGrown(), "fern on the wall: " + p);
        out.add(c);
        out.add(r);
        return p;
    }

    /**
     * Full-grown, the fern spreads onto a free face of the wall or a block next to it at the speed of its growth (logged),
     * the new plant sits on a face it may sit on; two equal tanks grow it at the same place (reproducible).
     */
    @GameTest(template = EMPTY, timeoutTicks = 200)
    public static void epiphytesSpreadOntoFreeSides(GameTestHelper h) {
        List<Object> ta = new ArrayList<>(), tb = new ArrayList<>();
        InteriorPlant pa = fernTank(h, 2, ta), pb = fernTank(h, 8, tb);
        // the light engine needs a few ticks
        h.runAfterDelay(20, () -> {
            ServerLevel level = h.getLevel();
            ServerLevel in = interior(h);
            TankBlockEntity ca = (TankBlockEntity) ta.get(0), cb = (TankBlockEntity) tb.get(0);
            InteriorRegion ra = (InteriorRegion) ta.get(1), rb = (InteriorRegion) tb.get(1);
            for (int i = 0; i < 60 && (ra.plants().size() < 2 || rb.plants().size() < 2); i++) {
                if (ra.plants().size() < 2) InteriorPlants.grow(level, ca, ra, 0.25);
                if (rb.plants().size() < 2) InteriorPlants.grow(level, cb, rb, 0.25);
            }
            check(ra.plants().size() == 2, "spread within 15 days: " + ra.plants().all());
            InteriorPlant na = ra.plants().all().stream().filter(q -> q != pa).findFirst().orElseThrow();
            InteriorPlant nb = rb.plants().all().stream().filter(q -> q != pb).findFirst().orElseThrow();
            check(na.species == PlantSpecies.JAVA_FERN && na.stage >= 1, "a young fern: " + na);
            int d = Math.max(Math.abs(na.x - pa.x), Math.max(Math.abs(na.y - pa.y), Math.abs(na.z - pa.z)));
            check(d >= InteriorPlants.MIN_ROOT_DISTANCE && d <= 4, "near the old one: " + d);
            BlockPos at = ra.toWorld(na.x, na.y, na.z);
            BlockPos support = at.relative(na.face.getOpposite());
            check(InteriorPlants.supportProblem(na.species, in, support, in.getBlockState(support), na.face) == null,
                    "it sits on a face it may sit on: " + na + " on " + in.getBlockState(support));
            check(in.getBlockState(at).getValue(AttachedPlantBlock.ATTACH) == na.face, "its root faces away from its support");
            check(ca.getTank().log().stream().anyMatch(e -> e.key().equals("log.bettacraft.aquatic_spread_side")), "logged");
            check(na.x - pa.x == nb.x - pb.x && na.y - pa.y == nb.y - pb.y && na.z - pa.z == nb.z - pb.z && na.face == nb.face,
                    "the same in both tanks: " + na + " / " + nb);
            h.succeed();
        });
    }

    // ------------------------------------------------------------------ switch off

    /**
     * {@code features.aquaticPlants.epiphyteSides} off: as before M79.6. A fern on the side of a stone grows upright (face
     * up), nothing on a wool block, and a full-grown fern does not spread.
     */
    @GameTest(template = EMPTY, timeoutTicks = 200, batch = "bettacraft_epiphyte_sides_off")
    public static void epiphyteSidesSwitchOff(GameTestHelper h) {
        boolean saved = Features.enabled(Feature.EPIPHYTE_SIDES);
        TestGuards.atEnd(h, () -> Features.set(Feature.EPIPHYTE_SIDES, saved));
        Features.set(Feature.EPIPHYTE_SIDES, false);
        TankBlockEntity c = tank(h, 2, 1, 2, 2, 1, 1, 2000);
        light(h, new BlockPos(2, 2, 2));
        light(h, new BlockPos(3, 2, 2));
        InteriorRegion r = region(h, c);
        ServerLevel in = interior(h);
        ServerPlayer sp = playerIn(h, in, r.toWorld(4, 0, 4));
        try {
            BlockPos stone = r.toWorld(12, 4, 10);
            in.setBlock(stone, Blocks.STONE.defaultBlockState(), 3);
            use(sp, in, stone, Direction.NORTH, InteriorPlants.item(PlantSpecies.JAVA_FERN, PlantSpecies.JAVA_FERN.stages()));
            InteriorPlant p = r.plants().at(12, 4, 9);
            check(p != null && p.face == Direction.UP, "fern beside the stone grows upright as before: " + p);
            check(in.getBlockState(stone.north()).getValue(AttachedPlantBlock.ATTACH) == Direction.UP, "its blocks are upright");
            BlockPos wool = r.toWorld(24, 4, 10);
            in.setBlock(wool, Blocks.WOOL.pick(net.minecraft.world.item.DyeColor.WHITE).defaultBlockState(), 3);
            use(sp, in, wool, Direction.NORTH, InteriorPlants.item(PlantSpecies.ANUBIAS_NANA, 0));
            check(r.plants().size() == 1, "no Anubias on wool: " + r.plants().all());
        } finally {
            sp.level().getServer().getPlayerList().remove(sp);
        }
        h.runAfterDelay(20, () -> {
            for (int i = 0; i < 40; i++) InteriorPlants.grow(h.getLevel(), c, r, 0.5);
            check(r.plants().size() == 1, "no spreading with the switch off: " + r.plants().all());
            Features.set(Feature.EPIPHYTE_SIDES, saved);
            h.succeed();
        });
    }
}
