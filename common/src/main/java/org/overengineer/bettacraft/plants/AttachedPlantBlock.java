package org.overengineer.bettacraft.plants;

import java.util.EnumMap;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * M79.6: the block of an epiphyte or a moss ({@link PlantAttach#attachable}): an aquarium plant block that also knows the
 * face its plant sits on ({@link #ATTACH}, up for a plant on top as before). Every block of a plant on a side carries the
 * face, so its model is turned away from the face (blockstate rotation) and the plant meshes of the interior and the
 * miniature are built upright and turned the same way. Old worlds have no such property: their blocks load as {@code up}.
 */
public class AttachedPlantBlock extends AquaticPlantBlock {
    public static final EnumProperty<Direction> ATTACH = EnumProperty.create("attach", Direction.class);

    private final Map<Direction, Map<PlantPart, VoxelShape>> shapes = new EnumMap<>(Direction.class);

    public AttachedPlantBlock(PlantSpecies species, Properties props) {
        super(species, props);
        registerDefaultState(defaultBlockState().setValue(ATTACH, Direction.UP));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) {
        super.createBlockStateDefinition(b);
        b.add(ATTACH);
    }

    /** The face a block's plant sits on (up for every block that is no attached plant block). */
    public static Direction attach(BlockState s) {
        return s.hasProperty(ATTACH) ? s.getValue(ATTACH) : Direction.UP;
    }

    /** A tank turned by a move turns its interior blocks: the face turns with them. */
    @Override
    protected BlockState rotate(BlockState s, net.minecraft.world.level.block.Rotation rot) {
        return s.setValue(ATTACH, rot.rotate(s.getValue(ATTACH)));
    }

    @Override
    protected VoxelShape getShape(BlockState s, BlockGetter level, BlockPos pos, CollisionContext ctx) {
        VoxelShape upright = super.getShape(s, level, pos, ctx);
        Direction f = s.getValue(ATTACH);
        if (f == Direction.UP) return upright;
        PlantPart look = looks(s);
        synchronized (shapes) {
            return shapes.computeIfAbsent(f, k -> new EnumMap<>(PlantPart.class)).computeIfAbsent(look, k -> turned(upright, f));
        }
    }

    /** An upright shape turned about the block centre so that its up points away from face {@code f}. */
    static VoxelShape turned(VoxelShape upright, Direction f) {
        VoxelShape out = Shapes.empty();
        for (AABB b : upright.toAabbs()) {
            org.joml.Vector3f a = PlantAttach.toWorld(f, new org.joml.Vector3f((float) b.minX - 0.5F, (float) b.minY - 0.5F, (float) b.minZ - 0.5F));
            org.joml.Vector3f c = PlantAttach.toWorld(f, new org.joml.Vector3f((float) b.maxX - 0.5F, (float) b.maxY - 0.5F, (float) b.maxZ - 0.5F));
            out = Shapes.or(out, Shapes.create(Math.min(a.x, c.x) + 0.5, Math.min(a.y, c.y) + 0.5, Math.min(a.z, c.z) + 0.5,
                    Math.max(a.x, c.x) + 0.5, Math.max(a.y, c.y) + 0.5, Math.max(a.z, c.z) + 0.5));
        }
        return out;
    }
}
