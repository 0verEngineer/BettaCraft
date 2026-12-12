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
    /**
     * M79.8: per {@code MiniatureRenderer.OPAQUE} layer, the quads at the start of {@link #buffers} that cast shadows: the side
     * and bottom faces of everything but the floor (the top faces and the flattened substrate are built after them); what the
     * shadow pass draws, 0 = nothing.
     */
    int[] shadowQuads = new int[3];
    /** Interior-local bounds of the cell (for frustum culling): min x/y/z, size in blocks. */
    int minX, minY, minZ, extent;

    // M70: the mesh plants rooted in this cell (P1, P2)
    /** What the cell was built with: 0 the plant voxels only, 1 also the static leaves, 2 also the CPU meshes for swaying. */
    int plantLevel;
    /** Mesh plants rooted in this cell (known at every level). */
    int plantRoots;
    /** The leaves at rest ({@link PlantMeshRenderer.Static#TYPE}), or null; its bytes and vertices. */
    VertexBuffer staticPlants;
    /** M77: {@link #staticPlants} is in the entity format ({@link PlantMeshRenderer.StaticEntity}; near tanks under a shader pack). */
    boolean entityPlants;
    /**
     * M77: near tanks under a shader pack, the same leaves at rest in the block format (never patched), drawn in the pack's shadow pass instead of the
     * swaying ones: before M77 the shadow came from the leaves at rest too, and the packs (BSL most) shade the swaying leaves with
     * it, which is the darker, muted look of the near plants the players know. Its bytes, or null.
     */
    VertexBuffer restPlants;
    long restBytes;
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
     * M77 (level 2): the bytes of {@link #staticPlants} kept to patch the sway into ({@link SwayPatch}), or null; the GL name of
     * that buffer; per root whether its pose in the buffer is not the rest pose, the frame and the time it was last written.
     */
    SwayPatch.Template template;
    int glBuffer;
    boolean[] posed = new boolean[0];
    long[] plantFrame = new long[0], plantNanos = new long[0];
    /** M77: per root, the sway time its pose was worked out at (the hitch log, {@link SwayHitch}). */
    float[] plantTime = new float[0];
    /** M77: level 2 but the buffer was refused for patching (stays static; the guards count it). */
    boolean templateBad;

    /** Gives back the plant resources above {@code level} (render thread). */
    void releasePlants(int level) {
        if (level < 2 && restPlants != null) {
            restPlants.close();
            restPlants = null;
            MiniatureStats.staticPlantBytes -= restBytes;
            restBytes = 0;
        }
        if (level < 2 && template != null) {
            // the static leaves stay: at rest (a camera that jumped away leaves no plant bent)
            if (level == 1) SwayPatch.rest(this);
            MiniatureStats.swayTemplateBytes -= template.size();
            template.free();
            template = null;
        }
        if (level < 2 && templateBad) {
            templateBad = false;
            MiniatureStats.swayBadCells--;
        }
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
