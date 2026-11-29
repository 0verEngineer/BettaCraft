package org.overengineer.bettacraft.pond.plants;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.IntegerProperty;

/**
 * M71 part C: a pond plant block (one of the four forms of {@link PondPlant.Form}). Every one has an {@link #AGE}: 0 young
 * (small; spread plants start so), 1 grown, 2 flowering (grown plants spread from here).
 */
public interface PondPlantBlock {
    IntegerProperty AGE = BlockStateProperties.AGE_2;
    int MAX_AGE = 2;

    PondPlant plant();

    /** The block of the plant at {@code pos} that carries its growth (the lower half of a tall plant). */
    default BlockPos root(BlockState state, BlockPos pos) {
        return pos;
    }

    /** Sets the age (both halves of a tall plant). */
    default void setAge(LevelAccessor level, BlockPos pos, BlockState state, int age) {
        level.setBlock(pos, state.setValue(AGE, age), 2);
    }

    /** Places the plant at {@code pos} (both halves of a tall plant; waterlogged where it stands in water). */
    void place(LevelAccessor level, BlockPos pos, int age, int flags);
}
