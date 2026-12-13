package org.overengineer.bettacraft.command;

import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import org.overengineer.bettacraft.tank.TankBlockEntity;
import org.overengineer.bettacraft.tank.TankSeparation;
import org.overengineer.bettacraft.tank.TankStyle;
import org.overengineer.bettacraft.tank.interior.InteriorManager;
import org.overengineer.bettacraft.tank.interior.InteriorRegion;

/**
 * M80: two equal tanks right next to each other, one glass wall between them: two clear 2 x 2 x 2 tanks, the east one's west
 * wall marked as placed with the key "Do not join tanks" (as a player would build it), sand in the west tank, gravel in the east
 * one. North of the M79.9 row of clear tanks in front of the spawn.
 */
public final class DevShowcaseM80 {
    private DevShowcaseM80() {}

    /** Builds the pair; {@code spawn} is the showcase's spawn at ground height. Returns the west tank's corner. */
    public static BlockPos build(ServerLevel level, BlockPos spawn) {
        BlockPos base = spawn.offset(-9, 0, -16);
        for (int cx = (base.getX() - 2 >> 4); cx <= (base.getX() + 8 >> 4); cx++)
            for (int cz = (base.getZ() - 2 >> 4); cz <= (base.getZ() + 4 >> 4); cz++) level.setChunkForced(cx, cz, true);
        for (int x = -2; x < 8; x++)
            for (int z = -2; z < 4; z++) {
                level.setBlockAndUpdate(base.offset(x, -1, z), Blocks.SMOOTH_STONE.defaultBlockState());
                for (int y = 0; y < 6; y++) {
                    BlockPos p = base.offset(x, y, z);
                    if (!level.getBlockState(p).isAir()) level.setBlockAndUpdate(p, Blocks.AIR.defaultBlockState());
                }
            }
        ServerLevel in = InteriorManager.interiorLevel(level.getServer());
        ResourceLocation glass = ResourceLocation.withDefaultNamespace("glass");
        BlockPos west = base.offset(0, 1, 0), east = base.offset(2, 1, 0);
        TankBlockEntity a = DevShowcase.tank(level, DevShowcase.cuboid(west, 2, 2, 2), west, 0F, true, glass, TankStyle.CLEAN);
        floor(level, in, a, Blocks.SAND.defaultBlockState());
        DevShowcase.name(level, west, "Nebeneinander A");
        TankBlockEntity b = DevShowcase.tank(level, DevShowcase.cuboid(east, 2, 2, 2), east, 0F, true, glass, TankStyle.CLEAN, (pos, be) -> {
            if (pos.getX() == east.getX()) be.setSeparation(TankSeparation.bit(Direction.WEST) | TankSeparation.PLACED_APART); // the wall placed with the key
        });
        floor(level, in, b, Blocks.GRAVEL.defaultBlockState());
        DevShowcase.name(level, east, "Nebeneinander B (Alt)");
        for (int cx = (base.getX() - 2 >> 4); cx <= (base.getX() + 8 >> 4); cx++)
            for (int cz = (base.getZ() - 2 >> 4); cz <= (base.getZ() + 4 >> 4); cz++) level.setChunkForced(cx, cz, false);
        return west;
    }

    public static void floor(ServerLevel level, ServerLevel in, TankBlockEntity c, BlockState ground) {
        InteriorRegion r = DevShowcase.region(level, c, ground);
        int depth = Math.max(2, r.sizeY() / 16 * 2);
        for (int ix = 0; ix < r.sizeX(); ix++)
            for (int iz = 0; iz < r.sizeZ(); iz++)
                for (int iy = 0; iy < depth; iy++) in.setBlock(r.toWorld(ix, iy, iz), ground, Block.UPDATE_CLIENTS);
    }

    /** The two tanks' corners (west, east) for the smoke scene. */
    public static List<BlockPos> corners(BlockPos spawn) {
        BlockPos base = spawn.offset(-9, 0, -16);
        return List.of(base.offset(0, 1, 0), base.offset(2, 1, 0));
    }
}
