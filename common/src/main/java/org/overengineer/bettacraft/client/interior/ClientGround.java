package org.overengineer.bettacraft.client.interior;

import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.EmptyBlockGetter;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.overengineer.bettacraft.plants.AquaticPlantBlock;
import org.overengineer.bettacraft.plants.PlantPart;
import org.overengineer.bettacraft.tank.TankBlockEntity;
import org.overengineer.bettacraft.tank.TankData;
import org.overengineer.bettacraft.tank.interior.InteriorManager;

/**
 * M72: the ground the client sees under a point in a tank, for animals that lay their body along it (the corn snake over a
 * step, {@link org.overengineer.bettacraft.client.render.SnakeProfile}; in the world it reads the level's collision shapes):
 * from the interior copy of the miniature ({@link ClientRegion}), mapped like the miniature and like the server's
 * {@code TankTerrain#groundAt}. "At or below {@code y}": the floor under an
 * overhang, not the top of the rock above; a height inside a solid block gives the top of the solid stack (a step it walks
 * onto).
 */
public final class ClientGround {
    private ClientGround() {}

    /** The client tank whose blocks hold (x, y, z), or null. */
    @Nullable
    public static TankData tankAt(double x, double y, double z) {
        BlockPos p = BlockPos.containing(x, y, z);
        for (TankBlockEntity be : TankBlockEntity.CLIENT_CONTROLLERS) {
            TankData t = be.getTank();
            if (t == null) continue;
            BlockPos a = t.min(), b = t.max();
            if (p.getX() >= a.getX() && p.getY() >= a.getY() && p.getZ() >= a.getZ() && p.getX() <= b.getX() && p.getY() <= b.getY() && p.getZ() <= b.getZ()) return t;
        }
        return null;
    }

    /** The ground in a tank under (x, z) at or below y, from the miniature's copy of the interior (NaN: outside the interior). */
    public static double tankFloorAt(TankData t, double x, double y, double z) {
        BlockPos min = t.min();
        int sx = t.sizeX(), sy = t.sizeY(), sz = t.sizeZ();
        float m = MiniatureRenderer.MARGIN;
        double floor = min.getY() + m;
        ClientRegion r = t.regionId() < 0 ? null : ClientInteriorCache.get(t.regionId());
        if (r == null) {
            if (x < min.getX() || z < min.getZ() || x > min.getX() + sx || z > min.getZ() + sz) return Double.NaN;
            return floor;
        }
        double fx = (sx - 2 * m) / r.sizeX, fy = (sy - 2 * m) / r.sizeY, fz = (sz - 2 * m) / r.sizeZ;
        int lx = (int) Math.floor((x - min.getX() - m) / fx), lz = (int) Math.floor((z - min.getZ() - m) / fz);
        if (lx < 0 || lz < 0 || lx >= r.sizeX || lz >= r.sizeZ) return Double.NaN;
        int from16 = (int) Math.floor((y - floor) / fy * 16);
        if (from16 < 0) return floor;
        int start = Math.min(r.sizeY - 1, Math.floorDiv(from16, 16));
        for (int ly = start; ly >= 0; ly--) {
            int top = surface(r, lx, ly, lz);
            if (top < 0) continue;
            if (ly == start && top > from16) {
                for (int up = ly + 1; up < r.sizeY; up++) {
                    int above = surface(r, lx, up, lz);
                    if (above < 0 || above <= top) break;
                    top = above;
                }
            }
            return floor + top / 16.0 * fy;
        }
        return floor;
    }

    /** Top of the walkable surface of one interior block in 1/16 above the interior floor, -1 when it is passable. */
    private static int surface(ClientRegion r, int lx, int ly, int lz) {
        BlockState s = r.get(lx, ly, lz);
        if (s.isAir()) return -1;
        if (InteriorManager.isShellBlock(s)) return (ly + 1) * 16;
        if (s.getBlock() instanceof AquaticPlantBlock) {
            PlantPart part = s.getValue(AquaticPlantBlock.PART);
            if (part == PlantPart.CUTTING) return -1;
            return ly * 16 + (part == PlantPart.MAT ? 6 : 16);
        }
        VoxelShape shape = s.getCollisionShape(EmptyBlockGetter.INSTANCE, BlockPos.ZERO);
        if (shape.isEmpty()) return -1;
        return ly * 16 + (int) Math.round(Math.max(1, Math.min(16, shape.max(Direction.Axis.Y) * 16)));
    }
}
