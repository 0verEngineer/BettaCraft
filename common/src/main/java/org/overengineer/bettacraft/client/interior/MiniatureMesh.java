package org.overengineer.bettacraft.client.interior;

import com.mojang.renderpearl.api.buffers.GpuBuffer;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.MeshData;
import java.util.EnumMap;
import java.util.List;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import java.util.Map;
import net.minecraft.client.renderer.chunk.ChunkSectionLayer;

/**
 * GPU buffers of one miniature cell (2x2x2 sections), one per chunk layer. M52b (1.21.11): GPU buffers of the blaze3d
 * device (the vertex buffers of 1.21.1 are gone), drawn with the terrain pipelines like vanilla's chunk sections.
 */
final class MiniatureMesh implements AutoCloseable {
    /**
     * A vertex buffer with its quad count (the indices come from the shared sequential quad index buffer) and its vertex format
     * (M53b: with an Iris shader pack the terrain pipelines take Iris's extended format; a buffer in another format is not drawn).
     */
    record Buffer(GpuBuffer vertices, int indexCount, com.mojang.renderpearl.api.vertex.VertexFormat format) {
        static Buffer upload(MeshData d, String label) {
            try (d) {
                GpuBuffer vb = RenderSystem.getDevice().createBuffer(() -> label, GpuBuffer.USAGE_VERTEX, d.vertexBuffer());
                return new Buffer(vb, d.drawState().indexCount(), d.drawState().format());
            }
        }

        void close() {
            vertices.close();
        }
    }

    final Map<ChunkSectionLayer, Buffer> buffers = new EnumMap<>(ChunkSectionLayer.class);
    /** M21.1: the blocks of the mesh plants (Rotala, Vallisneria, Anubias), left out while the tank shows their meshes. */
    final Map<ChunkSectionLayer, Buffer> plantBuffers = new EnumMap<>(ChunkSectionLayer.class);
    /** M22.1: the swaying water plants (kelp, seagrass, corals ...): static, drawn while they do not sway ({@link MiniatureSway}). */
    final Map<ChunkSectionLayer, Buffer> swayBuffers = new EnumMap<>(ChunkSectionLayer.class);
    /** M22.1: the same blocks for drawing with their sway, or null. */
    MiniatureSway.Data sway;
    long vertexBytes;
    int quads;
    /** Interior-local bounds of the cell (for frustum culling): min x/y/z, size in blocks. */
    int minX, minY, minZ, extent;

    /** M53b: a buffer is in another vertex format than its pipeline takes; the cell is rebuilt (asked once). */
    boolean formatStale;

    /** M53b: every buffer of this layer is in the vertex format of the layer's pipeline. */
    boolean formatMatches(ChunkSectionLayer layer, com.mojang.renderpearl.api.vertex.VertexFormat format) {
        for (Map<ChunkSectionLayer, Buffer> m : List.of(buffers, plantBuffers, swayBuffers)) {
            Buffer b = m.get(layer);
            if (b != null && !b.format().equals(format)) return false;
        }
        // M70: the static leaves are drawn with the cut-out layer
        return layer != ChunkSectionLayer.CUTOUT || staticPlants == null || staticPlants.format().equals(format);
    }

    // M70: the mesh plants rooted in this cell (P1, P2)
    /** What the cell was built with: 0 the plant voxels only, 1 also the static leaves, 2 also the CPU meshes for swaying. */
    int plantLevel;
    /** Mesh plants rooted in this cell (known at every level). */
    int plantRoots;
    /** The leaves at rest (block format, drawn with the cut-out layer, both sides; see PlantMeshRenderer.emitStatic), or null; its bytes and vertices. */
    Buffer staticPlants;
    long staticBytes;
    int staticVertices;
    /** Interior-local bounds of the leaves (they may reach out of the cell). */
    float plantMinX, plantMinY, plantMinZ, plantMaxX, plantMaxY, plantMaxZ;
    /** Per root (level 1 and up): its key, its blocks and the box of its blocks (6 ints, inclusive, interior-local). */
    long[] rootKeys = new long[0];
    int[] rootBlocks = new int[0], rootBoxes = new int[0];
    /** Level 2: the meshes for the CPU stage (root -> mesh) and their vertices. */
    Long2ObjectOpenHashMap<PlantMeshRenderer.Mesh> cpu;
    int cpuVertices;
    /** This frame: the plants rooted here sway on the CPU (within the vertex budget); their static leaves are left out. */
    boolean swayNow;

    /** Gives back the plant resources above {@code level} (render thread). */
    void releasePlants(int level) {
        if (level < 2 && cpu != null) {
            cpu = null;
            cpuVertices = 0;
        }
        if (level < 1 && staticPlants != null) {
            staticPlants.close();
            staticPlants = null;
            MiniatureStats.staticPlantBytes -= staticBytes;
            MiniatureStats.staticPlantVertices -= staticVertices;
            staticBytes = 0;
            staticVertices = 0;
        }
        if (level < plantLevel) plantLevel = level;
    }

    @Override
    public void close() {
        for (Buffer b : buffers.values()) b.close();
        buffers.clear();
        for (Buffer b : plantBuffers.values()) b.close();
        plantBuffers.clear();
        for (Buffer b : swayBuffers.values()) b.close();
        swayBuffers.clear();
        sway = null;
        releasePlants(0);
    }
}
