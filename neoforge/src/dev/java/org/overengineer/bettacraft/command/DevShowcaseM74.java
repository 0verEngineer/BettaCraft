package org.overengineer.bettacraft.command;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import org.overengineer.bettacraft.filter.FilterChamberBlockEntity;
import org.overengineer.bettacraft.filter.FilterPartBlock;
import org.overengineer.bettacraft.filter.FilterPumpHeadBlockEntity;
import org.overengineer.bettacraft.plumbing.PipeBundleBlock;
import org.overengineer.bettacraft.plumbing.PipeNetwork;
import org.overengineer.bettacraft.plumbing.PipeUpdates;
import org.overengineer.bettacraft.plumbing.PipeWrenchItem;
import org.overengineer.bettacraft.pond.PondCare;
import org.overengineer.bettacraft.pond.PondFaceRole;
import org.overengineer.bettacraft.pond.PondPumpBlockEntity;
import org.overengineer.bettacraft.pond.PondStatus;
import org.overengineer.bettacraft.pond.feature.WaterFeatureBlock;
import org.overengineer.bettacraft.pond.feature.WaterFeatureBlockEntity;
import org.overengineer.bettacraft.pond.feature.WaterFeatureDisguise;
import org.overengineer.bettacraft.pond.plants.PondPlant;
import org.overengineer.bettacraft.registry.ModBlocks;
import org.overengineer.bettacraft.registry.ModItems;
import org.overengineer.bettacraft.tankmates.TankmateSpecies;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * M74: the showcase pond "Wasserspiele" (after the M71 pond row in {@link DevShowcase}; also built by the M74 client smoke): a pond of
 * 12 x 9, 2 deep, its multiblock filter standing 5 blocks off on the grass west of the pump, joined underground by two pipes that
 * meet in one pipe bundle right under the pump (the side "to filter": the bundle carries the supply and the return). The pump's top
 * (side "water feature") feeds a water spout on the north rim and a cascade of two waterfall stones in the north-east, its south side
 * (also "water feature") a garden fountain in the middle of the pond through a pipe under the floor. Koi and lilies. M74 follow-up:
 * the lower stone of the cascade shows its notch; east of it a second cascade of three stones disguised as andesite, deepslate
 * bricks and oak planks, west of the spout a second spout disguised as stone bricks. Checked after building ({@link #PROBLEMS}): a
 * pond, the filter works for it through the bundle, all features run, the notches are there.
 */
public final class DevShowcaseM74 {
    private static final Logger LOGGER = LoggerFactory.getLogger("bettacraft/showcase");
    public static final List<String> PROBLEMS = new ArrayList<>();

    private DevShowcaseM74() {}

    private static void set(ServerLevel level, BlockPos p, BlockState s) {
        level.setBlock(p, s, Block.UPDATE_ALL);
    }

    private static void pipe(ServerLevel level, BlockPos... ps) {
        for (BlockPos p : ps) set(level, p, ModBlocks.GLASS_PIPE.get().defaultBlockState());
    }

    /** Closes the sides between two neighbouring single pipes (two lines that pass each other). */
    private static void apart(ServerLevel level, BlockPos a, BlockPos b) {
        for (Direction d : Direction.values()) if (a.relative(d).equals(b)) PipeWrenchItem.setClosed(level, a, -1, d, true);
    }

    /**
     * Builds the pond with {@code at} the row position at tank height (the ground two below, like the M71 row); returns the positions
     * the M74 smoke looks at ({@code pond}, {@code pump}, {@code filter}, {@code bundle}, {@code spout}, {@code fall1}, {@code fall2},
     * {@code fountain}, {@code end}; M74 follow-up: {@code spout2}, {@code fallA}, {@code fallB}, {@code fallC} disguised).
     */
    public static Map<String, BlockPos> pond(ServerLevel level, BlockPos at) {
        PROBLEMS.clear();
        Map<String, BlockPos> out = new LinkedHashMap<>();
        BlockPos nw = at.below(2).offset(9, 0, 1);
        DevPonds.Pond p = DevPonds.pond(level, nw, 12, 9, 2, (dx, dz) -> Blocks.GRAVEL.defaultBlockState(), Blocks.DIRT.defaultBlockState(),
                Blocks.MOSSY_COBBLESTONE.defaultBlockState());
        BlockPos pump = p.pumpPos();
        PondPumpBlockEntity be = p.pump();
        // the filter on the grass west of the pump: chambers at (-6, 1..2), the pump head above, inlet and outlet facing east
        BlockPos c0 = pump.offset(-6, 1, 0);
        for (BlockPos q : BlockPos.betweenClosed(pump.offset(-8, 1, -2), pump.offset(-1, 5, 2))) set(level, q.immutable(), Blocks.AIR.defaultBlockState());
        set(level, c0, ModBlocks.FILTER_CHAMBER.get().defaultBlockState());
        set(level, c0.above(), ModBlocks.FILTER_CHAMBER.get().defaultBlockState());
        set(level, c0.above(2), ModBlocks.FILTER_PUMP_HEAD.get().defaultBlockState());
        set(level, c0.east(), ModBlocks.FILTER_INLET.get().defaultBlockState().setValue(FilterPartBlock.FACING, Direction.EAST));
        set(level, c0.above().east(), ModBlocks.FILTER_OUTLET.get().defaultBlockState().setValue(FilterPartBlock.FACING, Direction.EAST));
        if (level.getBlockEntity(c0) instanceof FilterChamberBlockEntity ch) ch.setMedium(new ItemStack(ModItems.CERAMIC_RINGS.get()));
        if (level.getBlockEntity(c0.above()) instanceof FilterChamberBlockEntity ch) ch.setMedium(new ItemStack(ModItems.FILTER_FOAM.get()));
        // the supply: from the inlet (-5, 1, 0) down at x -4 and east at y -1 into the bundle under the pump
        pipe(level, pump.offset(-4, 1, 0), pump.offset(-4, 0, 0), pump.offset(-4, -1, 0), pump.offset(-3, -1, 0), pump.offset(-2, -1, 0), pump.offset(-1, -1, 0));
        // the return: from the outlet (-5, 2, 0) north at x -4, down to y -2, east along z -1 and up into the bundle from below
        pipe(level, pump.offset(-4, 2, 0), pump.offset(-4, 2, -1), pump.offset(-4, 1, -1), pump.offset(-4, 0, -1), pump.offset(-4, -1, -1), pump.offset(-4, -2, -1));
        for (int x = -3; x <= 0; x++) pipe(level, pump.offset(x, -2, -1));
        pipe(level, pump.offset(0, -2, 0), pump.offset(0, -1, 0));
        apart(level, pump.offset(-4, 1, 0), pump.offset(-4, 2, 0));
        for (int y = -1; y <= 1; y++) apart(level, pump.offset(-4, y, 0), pump.offset(-4, y, -1));
        BlockPos bundle = pump.below();
        PipeBundleBlock.addPipe(level, bundle, false, null, null);
        PipeWrenchItem.setClosed(level, bundle, 0, Direction.DOWN, true);
        // the features: a spout on the north rim, two waterfall stones as steps in the north-east, a fountain in the middle
        BlockPos spout = nw.offset(3, 1, -1), fall2 = nw.offset(8, 1, -1), fall1 = nw.offset(8, 2, -2), fountain = nw.offset(6, 0, 4);
        BlockState south = ModBlocks.WATERFALL_STONE.get().defaultBlockState().setValue(WaterFeatureBlock.FACING, Direction.SOUTH);
        set(level, spout, ModBlocks.WATER_SPOUT.get().defaultBlockState().setValue(WaterFeatureBlock.FACING, Direction.SOUTH));
        set(level, fall1.below(), Blocks.MOSSY_COBBLESTONE.defaultBlockState());
        set(level, fall1, south);
        set(level, fall2, south);
        set(level, fountain, ModBlocks.GARDEN_FOUNTAIN.get().defaultBlockState().setValue(WaterFeatureBlock.WATERLOGGED, true));
        // M74 follow-up: a second spout west of the first (its back on the top's pipe), a cascade of three east of the first one
        BlockPos spout2 = nw.offset(1, 1, -1), fallA = nw.offset(10, 3, -3), fallB = nw.offset(10, 2, -2), fallC = nw.offset(10, 1, -1);
        set(level, spout2, ModBlocks.WATER_SPOUT.get().defaultBlockState().setValue(WaterFeatureBlock.FACING, Direction.SOUTH));
        set(level, fallA.below(), Blocks.MOSSY_COBBLESTONE.defaultBlockState());
        set(level, fallA.below(2), Blocks.MOSSY_COBBLESTONE.defaultBlockState());
        set(level, fallB.below(), Blocks.MOSSY_COBBLESTONE.defaultBlockState());
        set(level, fallA, south);
        set(level, fallB, south);
        set(level, fallC, south);
        // the top: north along the rim's back to z -6, east to the spout's back, then north of it and on to the first stone's back
        int zs = spout.getZ() - pump.getZ() - 1; // the row behind the spout
        pipe(level, pump.above());
        for (int z = -1; z >= zs; z--) pipe(level, pump.offset(0, 1, z));
        int xs = spout.getX() - pump.getX(), xf = fall1.getX() - pump.getX();
        for (int x = 1; x <= xs; x++) pipe(level, pump.offset(x, 1, zs));
        pipe(level, pump.offset(xs, 1, zs - 1));
        for (int x = xs + 1; x <= xf; x++) pipe(level, pump.offset(x, 1, zs - 1));
        pipe(level, pump.offset(xf, 2, zs - 1));
        // on east, north behind the supports, east and up to the back of the disguised cascade's top stone
        pipe(level, pump.offset(xf + 1, 1, zs - 1), pump.offset(xf + 1, 1, zs - 2), pump.offset(xf + 2, 1, zs - 2), pump.offset(xf + 2, 2, zs - 2),
                pump.offset(xf + 2, 3, zs - 2));
        // the south side: along the rim to z +2, out west, down under the pond's floor and east under the fountain
        pipe(level, pump.south(), pump.offset(0, 0, 2), pump.offset(-1, 0, 2), pump.offset(-1, -1, 2), pump.offset(-1, -2, 2), pump.offset(-1, -3, 2));
        int xc = fountain.getX() - pump.getX(), zc = fountain.getZ() - pump.getZ();
        for (int x = 0; x <= xc; x++) pipe(level, pump.offset(x, -3, 2));
        for (int z = 1; z >= zc; z--) pipe(level, pump.offset(xc, -3, z));
        pipe(level, fountain.below(), fountain.below(2)); // up through the lower water to the fountain in the top layer
        PipeUpdates.flush(level);
        PipeNetwork.invalidate(level);
        // the roles: the bundle's side to the filter, the top and the south side to the water features
        be.setRole(Direction.DOWN, PondFaceRole.TO_FILTER);
        be.setRole(Direction.UP, PondFaceRole.FEATURE);
        be.setRole(Direction.SOUTH, PondFaceRole.FEATURE);
        // the disguises (a block each, as a player's click would put on)
        for (Map.Entry<BlockPos, Block> e : Map.of(fallA, Blocks.ANDESITE, fallB, Blocks.DEEPSLATE_BRICKS, fallC, Blocks.OAK_PLANKS, spout2, Blocks.STONE_BRICKS).entrySet()) {
            if (!WaterFeatureDisguise.apply(level, e.getKey(), e.getValue().defaultBlockState(), new ItemStack(e.getValue()), null))
                PROBLEMS.add("no disguise at " + e.getKey());
        }
        // fish and plants
        for (int i = 0; i < 4; i++) DevPonds.fish(level, p.bottom(4 + i * 2, 3 + i % 3), TankmateSpecies.KOI, null, i % 2 == 0, 90F * i);
        DevPonds.plant(level, p.top(2, 6).above(), PondPlant.WATER_LILY_PINK, 2);
        DevPonds.plant(level, p.top(10, 7).above(), PondPlant.WATER_LILY_WHITE, 2);
        DevPonds.plant(level, p.top(1, 1).above(), PondPlant.YELLOW_POND_LILY, 2);
        // run: the pond, its filter (through the bundle) and the features
        FilterPumpHeadBlockEntity head = level.getBlockEntity(c0.above(2)) instanceof FilterPumpHeadBlockEntity h ? h : null;
        be.rescan(level);
        for (int i = 0; i < 6; i++) {
            PondCare.care(level, be, 20);
            if (head != null) head.run(level, i == 0);
        }
        PondCare.care(level, be, 20);
        if (be.status() != PondStatus.POND) PROBLEMS.add("not a pond: " + be.status());
        if (head == null || !be.devices().filters().contains(head)) PROBLEMS.add("the filter does not work through the bundle: " + be.devices().filters() + " " + be.devices().issues());
        for (BlockPos n : List.of(fall2, fallB, fallC)) {
            if (!level.getBlockState(n).getValue(WaterFeatureBlock.NOTCH)) PROBLEMS.add("no notch at " + n);
        }
        if (level.getBlockState(fall1).getValue(WaterFeatureBlock.NOTCH)) PROBLEMS.add("a notch at the top stone " + fall1);
        for (Map.Entry<String, BlockPos> e : Map.of("spout", spout, "fall1", fall1, "fall2", fall2, "fountain", fountain, "spout2", spout2, "fallA", fallA,
                "fallB", fallB, "fallC", fallC).entrySet()) {
            if (!(level.getBlockEntity(e.getValue()) instanceof WaterFeatureBlockEntity f) || !f.running())
                PROBLEMS.add(e.getKey() + " does not run: " + (level.getBlockEntity(e.getValue()) instanceof WaterFeatureBlockEntity f ? f.state() : "no block entity"));
        }
        for (String s : PROBLEMS) LOGGER.error("[showcase] M74 {}", s);
        out.put("pond", p.center());
        out.put("pump", pump);
        out.put("filter", c0);
        out.put("bundle", bundle);
        out.put("spout", spout);
        out.put("fall1", fall1);
        out.put("fall2", fall2);
        out.put("fountain", fountain);
        out.put("spout2", spout2);
        out.put("fallA", fallA);
        out.put("fallB", fallB);
        out.put("fallC", fallC);
        out.put("end", at.offset(9 + 12 + 6, 0, 0));
        return out;
    }
}
