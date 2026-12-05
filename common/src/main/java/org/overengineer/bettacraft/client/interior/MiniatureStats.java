package org.overengineer.bettacraft.client.interior;

/**
 * M70 (X1): counters of the plant rendering for the bench and the smoke tests, read by the dev tour by reflection. Plain
 * fields, written on the render thread; the names stay stable. "Last frame" counters are set again by every main frame
 * (outside the Iris shadow pass), the shadow counters by every shadow pass.
 */
public final class MiniatureStats {
    /** Miniature plants (outside): vertices written on the CPU in the last main pass / the last shadow pass. */
    public static int cpuPlantVerticesMain, cpuPlantVerticesShadow;
    /** Swaying foreign water plants of the miniatures ({@link MiniatureSway}): vertices of the last main / shadow pass. */
    public static int cpuSwayVerticesMain, cpuSwayVerticesShadow;
    /** Static plant buffers drawn (draw calls) in the last main pass / the last shadow pass. */
    public static int staticPlantDraws, staticPlantDrawsShadow;
    /** Bytes of all static plant buffers on the GPU right now (VRAM), and their vertices. */
    public static long staticPlantBytes, staticPlantVertices;
    /** Tanks in the sway stage / the static stage / with plant voxels in the last main frame (only tanks with mesh plants). */
    public static int tanksSway, tanksStatic, tanksVoxel;
    /** Plants drawn swaying (CPU) / static in the last main frame. */
    public static int plantsSway, plantsStatic;
    /** Tanks that wanted to sway but stayed static for the vertex budget, tanks without static buffers for the VRAM budget. */
    public static int tanksOverVertexBudget, tanksOverVramBudget;
    /** Tank miniatures left out in the last frame because the world renderer did not draw their chunk sections (M2). */
    public static int tanksOccluded;
    /** Which occlusion source is in use: "sodium", "vanilla" or "none". */
    public static String occlusionSource = "none";
    /** Inside (the tank interior at full size): vertices of the last main / shadow pass, plants swaying / at rest. */
    public static int interiorVerticesMain, interiorVerticesShadow, interiorPlantsSway, interiorPlantsRest;
    /** Plant mesh builds waiting on the worker threads (inside), and builds finished in total (inside). */
    public static int interiorPendingBuilds, interiorWorkerBuilds;
    /** Miniature passes that ran while Iris rendered its shadow map (diagnostics). */
    public static int opaqueStagesInShadow;
    /**
     * M77 (A1): render-thread time of the last main frame: the upload and draw of the swaying miniature plants
     * ({@code endBatch} of their render type), the interior loop (every plant inside, with its {@code endBatch}), the interior
     * meshes in the last shadow pass.
     */
    public static long swayEndBatchNanos, interiorNanos, interiorShadowNanos;
    /**
     * M77 (A1): running totals since the start, for averages over a stretch (the tour's stroll prints them; the difference of
     * two lines divided by the difference of {@link #frames} is the mean per frame): main frames, the time of the swaying
     * miniature plants (filling + upload/draw), the interior loop, the whole miniature pass.
     */
    public static long frames, swayNanosTotal, interiorNanosTotal, miniatureNanosTotal;

    private MiniatureStats() {}
}
