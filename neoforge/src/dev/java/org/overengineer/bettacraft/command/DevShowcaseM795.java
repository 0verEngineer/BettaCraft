package org.overengineer.bettacraft.command;

import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import org.overengineer.bettacraft.equipment.CabinetBlock;
import org.overengineer.bettacraft.equipment.CabinetBlockEntity;
import org.overengineer.bettacraft.equipment.FilterHeaters;
import org.overengineer.bettacraft.equipment.OutletSide;
import org.overengineer.bettacraft.registry.ModBlocks;
import org.overengineer.bettacraft.registry.ModItems;

/**
 * M79.5 in the showcase: a tank of 4 x 2 x 3 on an L of cabinets (three along the front facing north, two down the west side
 * facing west) with stone bricks under the rest, two filters with different outlet sides (front left: back wall, with an
 * intake sponge; the back of the leg: left wall), an air pump and a heater without a filter in two others (the group strip of
 * the menu) and food in the storage of two cabinets. Its menu opens all five cabinets. M79.6: a cooler in a fourth cabinet uses
 * the last of the group's four heater places (2 per external filter), the other places show greyed out.
 */
public final class DevShowcaseM795 {
    private DevShowcaseM795() {}

    /** The cabinets under the tank with its min corner at {@code at} (the L), in the order they are placed. */
    static List<BlockPos> cabinets(BlockPos at) {
        BlockPos b = at.below();
        return List.of(b, b.east(), b.east(2), b.south(), b.south(2));
    }

    /** Builds the tank with its min corner at {@code at}; returns that corner. */
    static BlockPos build(ServerLevel level, BlockPos at) {
        BlockPos b = at.below();
        List<BlockPos> cabs = cabinets(at);
        for (int x = 0; x < 4; x++)
            for (int z = 0; z < 3; z++) {
                BlockPos p = b.offset(x, 0, z);
                if (cabs.contains(p)) {
                    Direction facing = p.getZ() == b.getZ() ? Direction.NORTH : Direction.WEST;
                    level.setBlockAndUpdate(p, ModBlocks.CABINET.get().defaultBlockState().setValue(CabinetBlock.FACING, facing));
                } else {
                    level.setBlockAndUpdate(p, Blocks.STONE_BRICKS.defaultBlockState()); // normal blocks between the cabinets
                }
            }
        for (BlockPos p : cabs) level.setBlockAndUpdate(p, Block.updateFromNeighbourShapes(level.getBlockState(p), level, p));
        filter(level, cabs.get(0), OutletSide.BACK, true);
        filter(level, cabs.get(4), OutletSide.LEFT, false);
        if (level.getBlockEntity(cabs.get(1)) instanceof CabinetBlockEntity c) c.storage().insertItem(0, new ItemStack(ModItems.BETTA_PELLETS.get(), 32), false);
        if (level.getBlockEntity(cabs.get(3)) instanceof CabinetBlockEntity c) c.storage().insertItem(0, new ItemStack(ModItems.BETTA_PELLETS.get(), 16), false);
        // the group strip: an air pump in cabinet 2
        if (level.getBlockEntity(cabs.get(1)) instanceof CabinetBlockEntity c) c.items().setStackInSlot(CabinetBlockEntity.AIR_PUMP_SLOT, new ItemStack(ModItems.AIR_PUMP.get()));
        DevShowcase.tank(level, at, 4, 2, 3, 0F, true);
        // M79.6: two filters, four heater places (the group's): the two heaters of the filters, a small one in cabinet 3 and a
        // small cooler in cabinet 4 (no filter in either: the places belong to the group); all four used, the rest greyed out
        if (level.getBlockEntity(cabs.get(2)) instanceof CabinetBlockEntity c) c.insertHeater(new ItemStack(ModItems.HEATER_SMALL.get()));
        if (level.getBlockEntity(cabs.get(3)) instanceof CabinetBlockEntity c) c.insertHeater(new ItemStack(ModItems.COOLER_SMALL.get()));
        DevShowcase.name(level, at, "Unterschrank-Gruppe");
        return at;
    }

    private static void filter(ServerLevel level, BlockPos p, OutletSide side, boolean sponge) {
        if (!(level.getBlockEntity(p) instanceof CabinetBlockEntity c)) return;
        ItemStack f = new ItemStack(ModItems.EXTERNAL_FILTER.get());
        FilterHeaters.write(f, List.of(new ItemStack(ModItems.HEATER_MEDIUM.get()), ItemStack.EMPTY));
        c.items().setStackInSlot(CabinetBlockEntity.FILTER_SLOT, f);
        c.setOutletSide(side);
        c.setIntakeSponge(sponge);
        c.setChanged();
    }
}
