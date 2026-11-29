package org.overengineer.bettacraft.gametest;

import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import org.overengineer.bettacraft.gametest.framework.GameTest;
import org.overengineer.bettacraft.gametest.framework.GameTestFailure;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import org.overengineer.bettacraft.gametest.framework.GameTestHolder;
import org.overengineer.bettacraft.gametest.framework.PrefixGameTestTemplate;
import org.overengineer.bettacraft.BettaCraft;
import org.overengineer.bettacraft.compat.info.InfoData;
import org.overengineer.bettacraft.compat.info.InfoLines;
import org.overengineer.bettacraft.equipment.CabinetBlock;
import org.overengineer.bettacraft.equipment.CabinetBlockEntity;
import org.overengineer.bettacraft.equipment.FilterHeaters;
import org.overengineer.bettacraft.registry.ModBlocks;
import org.overengineer.bettacraft.registry.ModItems;

/**
 * M69.5 point 10: a row of joined cabinets is one cabinet in the overlays (Jade, WTHIT, The One Probe build their lines from
 * {@link InfoData}): both halves of a two-block cabinet show the same lines, the filter, its heater and the storage of the
 * whole row, also when the filter sits in the other half.
 */
@GameTestHolder(BettaCraft.MOD_ID)
@PrefixGameTestTemplate(false)
public final class OverlayRowGameTests {
    private static final String EMPTY = "empty_32x10x32";

    private OverlayRowGameTests() {}

    private static void check(boolean ok, String what) {
        if (!ok) throw new GameTestFailure(what);
    }

    private static List<String> lines(CompoundTag d, boolean details) {
        return InfoLines.filter(d, details).stream().map(c -> c.getString()).toList();
    }

    @GameTest(template = EMPTY, timeoutTicks = 40)
    public static void bothHalvesOfACabinetShowTheSameLines(GameTestHelper h) {
        BlockPos left = new BlockPos(4, 1, 4), right = new BlockPos(3, 1, 4); // facing north: left is west... see CabinetBlock#left
        for (BlockPos p : List.of(left, right)) h.setBlock(p, ModBlocks.CABINET.get().defaultBlockState().setValue(CabinetBlock.FACING, Direction.NORTH));
        for (BlockPos p : List.of(left, right)) {
            BlockPos a = h.absolutePos(p);
            h.getLevel().setBlockAndUpdate(a, Block.updateFromNeighbourShapes(h.getLevel().getBlockState(a), h.getLevel(), a));
        }
        CabinetBlockEntity withFilter = h.getBlockEntity(right, CabinetBlockEntity.class), other = h.getBlockEntity(left, CabinetBlockEntity.class);
        check(h.getBlockState(right).getValue(CabinetBlock.LEFT) || h.getBlockState(right).getValue(CabinetBlock.RIGHT), "the two cabinets are joined");
        ItemStack f = new ItemStack(ModItems.EXTERNAL_FILTER.get());
        FilterHeaters.write(f, List.of(new ItemStack(ModItems.HEATER_MEDIUM.get()), ItemStack.EMPTY));
        withFilter.items().setStackInSlot(CabinetBlockEntity.FILTER_SLOT, f);
        withFilter.storage().insertItem(0, new ItemStack(ModItems.BETTA_PELLETS.get(), 10), false);
        other.storage().insertItem(0, new ItemStack(ModItems.BETTA_PELLETS.get(), 14), false);
        check(InfoData.cabinetRow(h.getLevel(), other).size() == 2 && InfoData.cabinetRow(h.getLevel(), withFilter).size() == 2, "a row of two");
        CompoundTag a = InfoData.filter(h.getLevel(), withFilter), b = InfoData.filter(h.getLevel(), other);
        check(a.equals(b), "both halves, the same data:\n" + a + "\n" + b);
        check(a.getBooleanOr("has_filter", false) && a.getIntOr("heaters", 0) == 1 && a.getIntOr("storage", 0) == 24, "the whole row: filter, heater, storage " + a);
        for (boolean details : new boolean[]{false, true}) check(lines(a, details).equals(lines(b, details)), "the same lines: " + lines(a, details) + " / " + lines(b, details));
        // a cabinet alone stays itself
        h.setBlock(new BlockPos(10, 1, 4), ModBlocks.CABINET.get().defaultBlockState().setValue(CabinetBlock.FACING, Direction.NORTH));
        CabinetBlockEntity alone = h.getBlockEntity(new BlockPos(10, 1, 4), CabinetBlockEntity.class);
        check(InfoData.cabinetRow(h.getLevel(), alone).size() == 1 && !InfoData.filter(h.getLevel(), alone).getBooleanOr("has_filter", false), "a single cabinet: its own");
        h.succeed();
    }
}
