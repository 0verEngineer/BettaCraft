package org.overengineer.bettacraft.client.interior;

import com.mojang.renderpearl.api.buffers.GpuBuffer;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.MeshData;
import java.util.EnumMap;
import java.util.List;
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
    record Buffer(GpuBuffer vertices, int indexCount, com.mojang.renderpearl.api.vertex.VertexFormat format, int firstIndex) {
        static Buffer upload(MeshData d, String label) {
            return upload(d, label, false);
        }

        /**
         * M77: {@code writable}: the buffer can be written again ({@code COPY_DST}: the sway is patched into it with
         * {@code writeToBuffer}) and copied from ({@code COPY_SRC}: the smoke scene reads it back).
         */
        static Buffer upload(MeshData d, String label, boolean writable) {
            try (d) {
                int usage = GpuBuffer.USAGE_VERTEX | (writable ? GpuBuffer.USAGE_COPY_DST | GpuBuffer.USAGE_COPY_SRC : 0);
                GpuBuffer vb = RenderSystem.getDevice().createBuffer(() -> label, usage, d.vertexBuffer());
                return new Buffer(vb, d.drawState().indexCount(), d.drawState().format(), 0);
            }
        }

        /**
         * M70: quads {@code [fromQuad, toQuad)} of this buffer (6 indices of the shared quad index buffer per quad), drawn with
         * a first index (render pass {@code drawIndexed}); a view for one draw list, never closed itself.
         */
        Buffer quads(int fromQuad, int toQuad) {
            return new Buffer(vertices, (toQuad - fromQuad) * 6, format, firstIndex + fromQuad * 6);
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
    /**
     * M79.8: per {@code MiniatureRenderer.OPAQUE} layer, the quads at the start of {@link #buffers} that cast shadows: the side
     * and bottom faces of everything but the floor (the top faces and the flattened substrate are built after them); what the
     * shadow pass draws, 0 = nothing.
     */
    int[] shadowQuads = new int[2];
    /** M79.8 (1.21.11): per opaque layer, the first {@link #shadowQuads} quads of its buffer as a draw of their own (made once, never closed). */
    private final Buffer[] shadowParts = new Buffer[2];

    /** M79.8: the shadow part of {@code whole}, the buffer of opaque layer {@code layer}: its first {@code quads} quads. */
    Buffer shadowPart(int layer, Buffer whole, int quads) {
        Buffer b = shadowParts[layer];
        if (b == null || b.vertices() != whole.vertices() || b.indexCount() != quads * 6) {
            shadowParts[layer] = b = new Buffer(whole.vertices(), whole.firstIndex(), quads * 6, whole.format());
        }
        return b;
    }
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
        // M70: the static leaves are drawn with the cut-out layer (M77: the entity-format ones with the entity pipeline; the rest
        // copy for the shadow in the layer's format)
        if (layer != ChunkSectionLayer.CUTOUT) return true;
        if (restPlants != null && !restPlants.format().equals(format)) return false;
        return staticPlants == null || staticPlants.format().equals(entityPlants ? MiniatureRenderer.entityLeafFormat() : format);
    }

    // M70: the mesh plants rooted in this cell (P1, P2)
    /** What the cell was built with: 0 the plant voxels only, 1 also the static leaves, 2 also the CPU meshes for swaying. */
    int plantLevel;
    /** Mesh plants rooted in this cell (known at every level). */
    int plantRoots;
    /** The leaves at rest (block format, drawn with the cut-out layer, both sides; see PlantMeshRenderer.emitStatic), or null; its bytes and vertices. */
    Buffer staticPlants;
    /** M77: {@link #staticPlants} is in the entity format (drawn with the entity cut-out pipeline; near tanks under a shader pack). */
    boolean entityPlants;
    /**
     * M77: near tanks under a shader pack, the same leaves at rest in the cut-out layer's format (never patched), drawn in the
     * pack's shadow pass instead of the swaying ones: before M77 the shadow came from the leaves at rest too, and the packs (BSL
     * most) shade the swaying leaves with it, which is the darker, muted look of the near plants the players know. Its bytes, or null.
     */
    Buffer restPlants;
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
     * M77 (level 2): the bytes of {@link #staticPlants} kept to patch the sway into ({@link SwayPatch}), or null (then
     * {@link #staticPlants} is a writable buffer); per root whether its pose in the buffer is not the rest pose, the frame and
     * the time it was last written.
     */
    SwayPatch.Template template;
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
