package org.overengineer.bettacraft.command;

import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.HopperBlock;
import org.overengineer.bettacraft.food.CultureJarsBlockEntity;
import org.overengineer.bettacraft.registry.ModBlocks;
import org.overengineer.bettacraft.registry.ModDataComponents;
import org.overengineer.bettacraft.registry.ModItems;

/**
 * M79.6 in the showcase: culture jars set down on a shelf of stone bricks: one to four jars per block (the candle layout), every kind
 * of culture, fresh ones beside ripe ones (cloudy, full, teeming), and a hopper under a block of ripe and fresh jars (it takes the
 * ripe ones). A sign names them.
 */
public final class DevShowcaseM796 {
    private DevShowcaseM796() {}

    /** The cultures of the shelf, block by block. */
    static List<List<Item>> shelf() {
        return List.of(List.of(ModItems.INFUSORIA_CULTURE.get()),
                List.of(ModItems.ARTEMIA_CULTURE.get(), ModItems.ROTIFER_CULTURE.get()),
                List.of(ModItems.PHYTOPLANKTON_CULTURE.get(), ModItems.GREEN_WATER_CULTURE.get(), ModItems.CRICKET_CULTURE.get()),
                List.of(ModItems.FRUIT_FLY_CULTURE.get(), ModItems.INFUSORIA_CULTURE.get(), ModItems.ARTEMIA_CULTURE.get(), ModItems.ROTIFER_CULTURE.get()));
    }

    /** Builds the shelf with its first jar block at {@code at} (the height of a tank's min corner); returns {@code at}. */
    public static BlockPos build(ServerLevel level, BlockPos at) {
        List<List<Item>> shelf = shelf();
        for (int i = 0; i < shelf.size() * 2; i++) {
            BlockPos b = at.offset(i, -1, 0);
            level.setBlockAndUpdate(b, Blocks.STONE_BRICKS.defaultBlockState());
            boolean ripe = i % 2 == 1; // fresh and ripe of the same jars side by side
            jars(level, b.above(), shelf.get(i / 2), ripe ? 2 : 0);
        }
        // a hopper under two ripe and two fresh jars: it takes the ripe ones
        BlockPos hopper = at.offset(shelf.size() * 2 + 1, -1, 0);
        level.setBlockAndUpdate(hopper, Blocks.HOPPER.defaultBlockState().setValue(HopperBlock.FACING, Direction.DOWN));
        jars(level, hopper.above(), List.of(ModItems.CRICKET_CULTURE.get(), ModItems.PHYTOPLANKTON_CULTURE.get(), ModItems.FRUIT_FLY_CULTURE.get(),
                ModItems.GREEN_WATER_CULTURE.get()), 2);
        DevShowcase.sign(level, at.offset(-1, 0, -1), "Kulturgläser", "Schleichen +", "Rechtsklick", "(bis zu 4)");
        return at;
    }

    /** Puts {@code cultures} down at {@code at}; the first {@code ripe} of them long started (ripe within a second, in light). */
    public static void jars(ServerLevel level, BlockPos at, List<Item> cultures, int ripe) {
        level.setBlockAndUpdate(at, ModBlocks.CULTURE_JARS.get().defaultBlockState());
        if (!(level.getBlockEntity(at) instanceof CultureJarsBlockEntity be)) return;
        for (int i = 0; i < cultures.size(); i++) {
            ItemStack s = new ItemStack(cultures.get(i));
            if (i < ripe || ripe >= cultures.size()) s.set(ModDataComponents.CULTURE_START.get(), level.getGameTime() - 10_000_000L);
            be.add(s, level.getGameTime());
        }
        be.ripen(level);
    }
}
