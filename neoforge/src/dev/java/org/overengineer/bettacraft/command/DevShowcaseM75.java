package org.overengineer.bettacraft.command;

import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import org.overengineer.bettacraft.registry.ModItems;
import org.overengineer.bettacraft.tank.TankBlockEntity;
import org.overengineer.bettacraft.tank.interior.InteriorManager;
import org.overengineer.bettacraft.tank.interior.InteriorRegion;
import org.overengineer.bettacraft.tank.interior.Substrate;
import org.overengineer.bettacraft.tank.interior.trowel.TrowelData;
import org.overengineer.bettacraft.tank.interior.trowel.TrowelMode;
import org.overengineer.bettacraft.tank.interior.trowel.TrowelShape;

/**
 * M75 in the showcase: at the end of the row "Lichtfarben" a tank of 4 x 2 x 3 whose floor is laid like the substrate trowel
 * lays it (gravel 5 : sand 3 : coarse dirt 2, the trowel's weighted pick with its seed, free like a creative trowel) with a
 * mossy stone, and a chest beside it with a trowel that has these three blocks linked (9x9) and a stack of each.
 */
public final class DevShowcaseM75 {
    private DevShowcaseM75() {}

    /** The seed of the showcase trowel (the floor and the trowel in the chest match). */
    public static final int SEED = 75;
    static final Block[] BLOCKS = {Blocks.GRAVEL, Blocks.SAND, Blocks.COARSE_DIRT};
    static final int[] WEIGHTS = {5, 3, 2};

    /** The trowel of the showcase: the three blocks linked with their weights, area 9x9. */
    public static ItemStack trowel() {
        ItemStack t = new ItemStack(ModItems.SUBSTRATE_TROWEL.get());
        List<TrowelData.Link> links = new java.util.ArrayList<>();
        for (int i = 0; i < BLOCKS.length; i++) links.add(new TrowelData.Link(BuiltInRegistries.BLOCK.getKey(BLOCKS[i]), WEIGHTS[i]));
        TrowelData.EMPTY.withLinks(links, SEED).withMode(TrowelMode.NINE).store(t);
        return t;
    }

    /** Lays the mixed floor of a region (every floor block, free). */
    public static void mixedFloor(ServerLevel in, InteriorRegion r) {
        for (int x = 0; x < r.sizeX(); x++)
            for (int z = 0; z < r.sizeZ(); z++) {
                BlockPos p = new BlockPos(r.originX() + x, InteriorRegion.FLOOR_Y, r.originZ() + z);
                int i = TrowelShape.pick(WEIGHTS, null, p.getX(), p.getZ(), SEED);
                Substrate.set(in, p, BLOCKS[i].defaultBlockState(), 0, null);
            }
    }

    /** Builds the tank with its min corner at {@code at} and the chest east of it; returns the tank's min corner. */
    static BlockPos build(ServerLevel level, BlockPos at) {
        TankBlockEntity c = DevShowcase.tank(level, at, 4, 2, 3, 0F, true);
        InteriorRegion r = InteriorManager.ensureRegion(level, c);
        ServerLevel in = InteriorManager.interiorLevel(level.getServer());
        mixedFloor(in, r);
        DevShowcase.rock(in, r, r.sizeX() * 2 / 3, r.sizeZ() / 2, 5, 6, Blocks.MOSSY_COBBLESTONE.defaultBlockState());
        DevShowcase.name(level, at, "Bodengrund-Kelle");
        BlockPos chest = at.offset(5, -1, 0);
        level.setBlockAndUpdate(chest, Blocks.CHEST.defaultBlockState());
        if (level.getBlockEntity(chest) instanceof ChestBlockEntity ch) {
            ch.setItem(0, trowel());
            ch.setItem(1, new ItemStack(Items.GRAVEL, 64));
            ch.setItem(2, new ItemStack(Items.SAND, 64));
            ch.setItem(3, new ItemStack(Items.COARSE_DIRT, 64));
            ch.setItem(4, new ItemStack(ModItems.SUBSTRATE_TROWEL.get())); // an empty one: removes substrate
        }
        return at;
    }
}
