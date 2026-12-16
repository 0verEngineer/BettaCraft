package org.overengineer.bettacraft.client.interior;

import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import javax.annotation.Nullable;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.client.renderer.block.BlockAndTintGetter;
import net.minecraft.world.level.ColorResolver;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.lighting.LevelLightEngine;
import net.minecraft.world.level.material.FluidState;
import org.overengineer.bettacraft.tank.interior.InteriorSnapshot;

/**
 * Block view over an (immutable) snapshot of a {@link ClientRegion} in interior-local coordinates, used for meshing
 * the miniature on a worker thread. Light comes from a per-tank-block copy taken on the render thread (the miniature
 * "inherits" the tank's light); biome tint is read from the level at the tank position (thread-safe tint cache, as
 * vanilla's section compiler does).
 */
final class RegionBlockGetter implements BlockAndTintGetter {
    private final Long2ObjectOpenHashMap<InteriorSnapshot.Section> sections;
    private final int sizeX, sizeY, sizeZ, scale;
    private final ClientLevel level;
    private final BlockPos tankMin;
    private final int tx, ty, tz;
    /** Per tank block: block light << 4 | sky light. */
    private final byte[] light;
    /** M75: per tank block whether it belongs to the tank (free shapes), or null for a full box ({@link #cells}). */
    @Nullable
    private final boolean[] cells;
    /**
     * M79.6: per tank column (x fastest, then z) whether the bottom of the tank there can never be seen (a block under it hides the
     * tank's bottom face), or null. Below such a column the getter answers a stone, so the substrate's bottom faces (half of the
     * floor's quads, never visible there) are culled like any face against a solid block.
     */
    @Nullable
    private boolean[] hiddenBottom;
    /** M80.1: the region's grown ribbon plants (each drawn along the ribbons it grew; empty: none known). */
    java.util.List<org.overengineer.bettacraft.plants.RibbonPlants.Plant> ribbons = java.util.List.of();

    /** M80.1: the size and scale of the interior (the ribbon layout). */
    int sizeX() {
        return sizeX;
    }

    int sizeY() {
        return sizeY;
    }

    int sizeZ() {
        return sizeZ;
    }

    int scale() {
        return scale;
    }

    RegionBlockGetter(Long2ObjectOpenHashMap<InteriorSnapshot.Section> sections, int sizeX, int sizeY, int sizeZ, int scale,
                      ClientLevel level, BlockPos tankMin, int tx, int ty, int tz, byte[] light, @Nullable boolean[] cells) {
        this.sections = sections;
        this.sizeX = sizeX;
        this.sizeY = sizeY;
        this.sizeZ = sizeZ;
        this.scale = scale;
        this.level = level;
        this.tankMin = tankMin;
        this.tx = tx;
        this.ty = ty;
        this.tz = tz;
        this.light = light;
        this.cells = cells;
    }

    /**
     * M75: the tank blocks of a tank (render thread; x fastest, then z, then y, like the light), or null when every block of
     * its box belongs to it (the plant meshes of a free shape stay in its blocks, {@link PlantClip}).
     */
    @Nullable
    static boolean[] cells(org.overengineer.bettacraft.tank.TankData t) {
        int tx = t.sizeX(), ty = t.sizeY(), tz = t.sizeZ();
        if (t.members().isEmpty() || t.members().size() >= tx * ty * tz) return null;
        boolean[] out = new boolean[tx * ty * tz];
        BlockPos min = t.min();
        for (int y = 0; y < ty; y++)
            for (int z = 0; z < tz; z++)
                for (int x = 0; x < tx; x++) out[(y * tz + z) * tx + x] = t.contains(BlockPos.asLong(min.getX() + x, min.getY() + y, min.getZ() + z));
        return out;
    }

    /** M79.6: see {@link #hiddenBottom}. */
    RegionBlockGetter hiddenBottom(@Nullable boolean[] mask) {
        hiddenBottom = mask;
        return this;
    }

    /**
     * M79.6: per tank column whether a block under the tank hides its bottom face there (render thread; the same test the chunk
     * mesher uses for the tank's own bottom face), or null when every column shows its bottom.
     */
    @Nullable
    static boolean[] hiddenBottoms(ClientLevel level, org.overengineer.bettacraft.tank.TankData t) {
        int tx = t.sizeX(), tz = t.sizeZ();
        boolean[] out = new boolean[tx * tz];
        boolean any = false;
        BlockPos min = t.min();
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos(), below = new BlockPos.MutableBlockPos();
        for (int z = 0; z < tz; z++)
            for (int x = 0; x < tx; x++) {
                p.set(min.getX() + x, min.getY(), min.getZ() + z);
                BlockState tank = level.getBlockState(p);
                if (!(tank.getBlock() instanceof org.overengineer.bettacraft.tank.TankBlock)) continue; // a free shape's gap: keep the faces
                below.setWithOffset(p, net.minecraft.core.Direction.DOWN);
                boolean hidden = !net.minecraft.world.level.block.Block.shouldRenderFace(tank, level.getBlockState(below), net.minecraft.core.Direction.DOWN);
                out[z * tx + x] = hidden;
                any |= hidden;
            }
        return any ? out : null;
    }

    /** M79.6: a hash of {@link #hiddenBottoms} (0 = none hidden), for the rebuild when it changes. */
    static int hiddenBottomsHash(@Nullable boolean[] mask) {
        return mask == null ? 0 : java.util.Arrays.hashCode(mask);
    }

    /** M75: the area the plant rooted at interior-local (x, y, z) must stay in. */
    PlantClip clipArea(int x, int y, int z) {
        return PlantClip.region(sizeX, sizeY, sizeZ, tx, ty, tz, cells, x, y, z);
    }

    /** Copies the light of all tank blocks (render thread). */
    static byte[] captureLight(ClientLevel level, BlockPos min, int tx, int ty, int tz) {
        byte[] out = new byte[tx * ty * tz];
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
        for (int y = 0; y < ty; y++)
            for (int z = 0; z < tz; z++)
                for (int x = 0; x < tx; x++) {
                    p.set(min.getX() + x, min.getY() + y, min.getZ() + z);
                    out[(y * tz + z) * tx + x] = (byte) (level.getBrightness(LightLayer.BLOCK, p) << 4 | level.getBrightness(LightLayer.SKY, p));
                }
        return out;
    }

    private int lightAt(BlockPos local) {
        int x = Math.clamp(Math.floorDiv(local.getX(), scale), 0, tx - 1);
        int y = Math.clamp(Math.floorDiv(Math.max(0, local.getY()), scale), 0, ty - 1);
        int z = Math.clamp(Math.floorDiv(local.getZ(), scale), 0, tz - 1);
        return light[(y * tz + z) * tx + x] & 0xFF;
    }

    /** M70: the block at interior-local coordinates without a position object (the plant meshes of a cell). */
    BlockState state(int x, int y, int z) {
        return ClientRegion.get(sections, x, y, z, sizeX, sizeY, sizeZ);
    }

    /** M70: the packed light ({@code LightTexture.pack}) of the tank block an interior-local position lies in. */
    int packedLight(int x, int y, int z) {
        int cx = Math.clamp(Math.floorDiv(x, scale), 0, tx - 1);
        int cy = Math.clamp(Math.floorDiv(Math.max(0, y), scale), 0, ty - 1);
        int cz = Math.clamp(Math.floorDiv(z, scale), 0, tz - 1);
        int l = light[(cy * tz + cz) * tx + cx] & 0xFF;
        return net.minecraft.util.LightCoordsUtil.pack(l >> 4, l & 15);
    }

    @Override
    public BlockState getBlockState(BlockPos pos) {
        if (pos.getY() == -2 && hiddenBottom != null && pos.getX() >= 0 && pos.getZ() >= 0 && pos.getX() < sizeX && pos.getZ() < sizeZ
                && hiddenBottom[Math.min(tz - 1, pos.getZ() / scale) * tx + Math.min(tx - 1, pos.getX() / scale)]) {
            return BELOW_HIDDEN;
        }
        return ClientRegion.get(sections, pos.getX(), pos.getY(), pos.getZ(), sizeX, sizeY, sizeZ);
    }

    private static final BlockState BELOW_HIDDEN = net.minecraft.world.level.block.Blocks.STONE.defaultBlockState();

    @Override
    public FluidState getFluidState(BlockPos pos) {
        return getBlockState(pos).getFluidState();
    }

    @Nullable
    @Override
    public BlockEntity getBlockEntity(BlockPos pos) {
        return null;
    }

    @Override
    public int getBrightness(LightLayer layer, BlockPos pos) {
        int l = lightAt(pos);
        return layer == LightLayer.BLOCK ? l >> 4 : l & 15;
    }

    @Override
    public int getRawBrightness(BlockPos pos, int amount) {
        int l = lightAt(pos);
        return Math.max(l >> 4, (l & 15) - amount);
    }

    @Override
    public boolean canSeeSky(BlockPos pos) {
        return (lightAt(pos) & 15) >= 15;
    }

    /** M52c (26.1): the face shading of the level ({@code getShade} became the level's cardinal lighting). */
    @Override
    public net.minecraft.world.level.CardinalLighting cardinalLighting() {
        return level.cardinalLighting();
    }

    @Override
    public LevelLightEngine getLightEngine() {
        return level.getLightEngine();
    }

    @Override
    public int getBlockTint(BlockPos pos, ColorResolver resolver) {
        BlockPos t = new BlockPos(tankMin.getX() + Math.clamp(Math.floorDiv(pos.getX(), scale), 0, tx - 1),
                tankMin.getY() + Math.clamp(Math.floorDiv(Math.max(0, pos.getY()), scale), 0, ty - 1),
                tankMin.getZ() + Math.clamp(Math.floorDiv(pos.getZ(), scale), 0, tz - 1));
        return level.getBlockTint(t, resolver);
    }

    @Override
    public int getHeight() {
        return sizeY + 1;
    }

    @Override
    public int getMinY() {
        return -1;
    }
}
