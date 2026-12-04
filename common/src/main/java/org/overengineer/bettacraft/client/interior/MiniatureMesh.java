package org.overengineer.bettacraft.client.interior;

import com.mojang.blaze3d.vertex.VertexBuffer;
import java.util.LinkedHashMap;
import java.util.Map;
import net.minecraft.client.renderer.RenderType;

/** GPU buffers of one miniature cell (2x2x2 sections), one per chunk render layer. */
final class MiniatureMesh implements AutoCloseable {
    final Map<RenderType, VertexBuffer> buffers = new LinkedHashMap<>();
    /** M21.1: the blocks of the mesh plants (Rotala, Vallisneria, Anubias), left out while the tank shows their meshes. */
    final Map<RenderType, VertexBuffer> plantBuffers = new LinkedHashMap<>();
    /** M22.1: the swaying water plants (kelp, seagrass, corals ...): static, drawn while they do not sway ({@link MiniatureSway}). */
    final Map<RenderType, VertexBuffer> swayBuffers = new LinkedHashMap<>();
    /** M22.1: the same blocks for drawing with their sway, or null. */
    MiniatureSway.Data sway;
    long vertexBytes;
    int quads;
    /** Interior-local bounds of the cell (for frustum culling): min x/y/z, size in blocks. */
    int minX, minY, minZ, extent;

    // M70: the mesh plants rooted in this cell (P1, P2)
    /** What the cell was built with: 0 the plant voxels only, 1 also the static leaves, 2 also the CPU meshes for swaying. */
    int plantLevel;
    /** Mesh plants rooted in this cell (known at every level). */
    int plantRoots;
    /** The leaves at rest ({@link PlantMeshRenderer.Static#TYPE}), or null; its bytes and vertices. */
    VertexBuffer staticPlants;
    long staticBytes;
    int staticVertices;
    /** Interior-local bounds of the leaves (they may reach out of the cell). */
    float plantMinX, plantMinY, plantMinZ, plantMaxX, plantMaxY, plantMaxZ;
    /** M75: how far the static leaves of this cell were written out of the tank (interior blocks; 0 = nowhere; the guards). */
    float plantOutside;
    /** Per root (level 1 and up): its key, its blocks and the box of its blocks (6 ints, inclusive, interior-local). */
    long[] rootKeys = new long[0];
    int[] rootBlocks = new int[0], rootBoxes = new int[0];
    /** Per root: its quads in {@link #staticPlants} (first quad, quad count; the plants lie one after the other). */
    int[] rootQuadStart = new int[0], rootQuadCount = new int[0];
    /** Level 2: the meshes for the CPU stage, one per root (same order as {@link #rootKeys}), and their vertices. */
    PlantMeshRenderer.Mesh[] cpu;
    int cpuVertices;
    /**
     * This frame, per root: the plant sways on the CPU (within the vertex budget, nearest plants first) and its quads are
     * left out of the static draw; {@link #swayNow} when any does.
     */
    boolean[] swayPlant = new boolean[0];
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
        for (VertexBuffer vb : buffers.values()) vb.close();
        buffers.clear();
        for (VertexBuffer vb : plantBuffers.values()) vb.close();
        plantBuffers.clear();
        for (VertexBuffer vb : swayBuffers.values()) vb.close();
        swayBuffers.clear();
        sway = null;
        releasePlants(0);
    }
}
