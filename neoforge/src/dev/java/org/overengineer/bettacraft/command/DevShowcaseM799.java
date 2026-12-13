package org.overengineer.bettacraft.command;

import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import org.overengineer.bettacraft.tank.TankBlockEntity;
import org.overengineer.bettacraft.tank.TankInteractions;
import org.overengineer.bettacraft.tank.TankStyle;
import org.overengineer.bettacraft.tank.interior.InteriorManager;
import org.overengineer.bettacraft.tank.interior.InteriorRegion;

/**
 * M79.9 (2c): a row of clear-glass tanks right in front of the showcase's spawn (north of it, where the player looks), to see the
 * substrate and the water at the glass without anything in the way: a one-block tank on sand, a two-high tank on gravel, a 2 x 1 x 2
 * tank on red sand, a 3 x 2 x 2 tank on coarse dirt with a rock against the front glass and a 3 x 2 x 2 paludarium (half water, land
 * against the glass in the west half up above the water). The user had to build such a tank himself to check the glass.
 */
final class DevShowcaseM799 {
    private DevShowcaseM799() {}

    /** Builds the row; {@code spawn} is the showcase's spawn at ground height. Returns the start of the row. */
    static BlockPos build(ServerLevel level, BlockPos spawn) {
        BlockPos base = spawn.offset(-9, 0, -9); // ground level of the row: cabinets here, the tanks one above
        // keep the row loaded while it is built (the interiors are made at once)
        for (int cx = (base.getX() - 2 >> 4); cx <= (base.getX() + 24 >> 4); cx++)
            for (int cz = (base.getZ() - 4 >> 4); cz <= (base.getZ() + 4 >> 4); cz++) level.setChunkForced(cx, cz, true);
        // a level pad: smooth stone below, air above
        for (int x = -2; x < 24; x++)
            for (int z = -4; z < 4; z++) {
                level.setBlockAndUpdate(base.offset(x, -1, z), Blocks.SMOOTH_STONE.defaultBlockState());
                for (int y = 0; y < 6; y++) {
                    BlockPos p = base.offset(x, y, z);
                    if (!level.getBlockState(p).isAir()) level.setBlockAndUpdate(p, Blocks.AIR.defaultBlockState());
                }
            }
        ServerLevel in = InteriorManager.interiorLevel(level.getServer());
        ResourceLocation glass = ResourceLocation.withDefaultNamespace("glass");
        int x = 0;
        // 1: one block on sand (the user's tank)
        clear(level, in, base.offset(x, 1, 0), 1, 1, 1, Blocks.SAND.defaultBlockState(), glass, "Klar: 1 Block, Sand", false);
        x += 3;
        // 2: two high on gravel
        clear(level, in, base.offset(x, 1, 0), 1, 2, 1, Blocks.GRAVEL.defaultBlockState(), glass, "Klar: 2 hoch, Kies", false);
        x += 3;
        // 3: 2 x 1 x 2 on red sand
        clear(level, in, base.offset(x, 1, 0), 2, 1, 2, Blocks.RED_SAND.defaultBlockState(), glass, "Klar: Rotsand", false);
        x += 4;
        // 4: 3 x 2 x 2 on coarse dirt, a rock against the front glass
        TankBlockEntity rock = clear(level, in, base.offset(x, 1, 0), 3, 2, 2, Blocks.COARSE_DIRT.defaultBlockState(), glass, "Klar: Erde, Stein am Glas", false);
        InteriorRegion rr = InteriorManager.ensureRegion(level, rock);
        DevShowcase.rock(in, rr, rr.sizeX() / 2, 4, 5, 14, Blocks.MOSSY_COBBLESTONE.defaultBlockState());
        x += 5;
        // 5: 3 x 2 x 2 paludarium: half the water, land against the glass in the west half
        clear(level, in, base.offset(x, 1, 0), 3, 2, 2, Blocks.SAND.defaultBlockState(), glass, "Klar: Paludarium", true);
        for (int cx = (base.getX() - 2 >> 4); cx <= (base.getX() + 24 >> 4); cx++)
            for (int cz = (base.getZ() - 4 >> 4); cz <= (base.getZ() + 4 >> 4); cz++) level.setChunkForced(cx, cz, false);
        return base;
    }

    private static TankBlockEntity clear(ServerLevel level, ServerLevel in, BlockPos min, int sx, int sy, int sz, BlockState ground, ResourceLocation glass,
                                         String name, boolean paludarium) {
        List<BlockPos> blocks = DevShowcase.cuboid(min, sx, sy, sz);
        TankBlockEntity c = DevShowcase.tank(level, blocks, min, 0F, true, glass, TankStyle.CLEAN);
        InteriorRegion r = DevShowcase.region(level, c, ground);
        int depth = Math.max(2, r.sizeY() / 16 * 2); // two to four layers of substrate
        for (int ix = 0; ix < r.sizeX(); ix++)
            for (int iz = 0; iz < r.sizeZ(); iz++)
                for (int iy = 0; iy < depth; iy++) in.setBlock(r.toWorld(ix, iy, iz), ground, Block.UPDATE_CLIENTS);
        if (paludarium) {
            // half the water; land up to three quarters of the height in the west half, against the glass
            TankInteractions.changeWater(level, c, -(long) blocks.size() * 1000 / 2);
            int top = r.sizeY() * 3 / 4;
            for (int ix = 0; ix < r.sizeX() / 2; ix++)
                for (int iz = 0; iz < r.sizeZ(); iz++)
                    for (int iy = 0; iy < top; iy++)
                        in.setBlock(r.toWorld(ix, iy, iz), iy == top - 1 ? Blocks.GRASS_BLOCK.defaultBlockState() : Blocks.DIRT.defaultBlockState(), Block.UPDATE_CLIENTS);
        }
        DevShowcase.name(level, min, name);
        return c;
    }
}
