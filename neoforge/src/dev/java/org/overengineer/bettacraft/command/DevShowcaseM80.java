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
import org.overengineer.bettacraft.tank.TankMultiblock;
import org.overengineer.bettacraft.tank.TankSeparation;
import org.overengineer.bettacraft.tank.TankStyle;
import org.overengineer.bettacraft.tank.interior.InteriorManager;
import org.overengineer.bettacraft.tank.interior.InteriorRegion;

/**
 * M80: two equal tanks right next to each other, one glass wall between them: a clear 4 x 2 x 2 tank separated in the middle with
 * the tank divider (as a player would do it), sand in the west half, gravel in the east one; a tank divider in an item frame on a
 * post next to them. North of the M79.9 row of clear tanks in front of the spawn.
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
        DevShowcase.tank(level, DevShowcase.cuboid(west, 4, 2, 2), west, 0F, true, glass, TankStyle.CLEAN);
        TankSeparation.toggle(level, west.offset(1, 0, 0), Direction.EAST); // the tank divider's click
        TankBlockEntity a = TankMultiblock.getController(level, west), b = TankMultiblock.getController(level, east);
        if (a == null || b == null || a == b) throw new IllegalStateException("the showcase pair did not separate");
        floor(level, in, a, Blocks.SAND.defaultBlockState());
        DevShowcase.name(level, west, "Nebeneinander A");
        floor(level, in, b, Blocks.GRAVEL.defaultBlockState());
        DevShowcase.name(level, east, "Nebeneinander B (Beckenteiler)");
        // the divider on show: an item frame on a post west of the pair
        BlockPos post = west.offset(-2, -1, 0);
        level.setBlockAndUpdate(post, Blocks.SPRUCE_FENCE.defaultBlockState());
        level.setBlockAndUpdate(post.above(), Blocks.SPRUCE_PLANKS.defaultBlockState());
        var frame = new net.minecraft.world.entity.decoration.ItemFrame(level, post.above().north(), Direction.NORTH);
        frame.setItem(new net.minecraft.world.item.ItemStack(org.overengineer.bettacraft.registry.ModItems.TANK_DIVIDER.get()), false);
        level.addFreshEntity(frame);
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
