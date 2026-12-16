package org.overengineer.bettacraft.client.interior;

/**
 * M70 (X1): counters of the plant rendering for the bench and the smoke tests, read by the dev tour by reflection. Plain
 * fields, written on the render thread; the names stay stable. "Last frame" counters are set again by every main frame
 * (outside the Iris shadow pass), the shadow counters by every shadow pass.
 */
public final class MiniatureStats {
    /**
     * Miniature plants (outside): vertices written on the CPU in the last main pass / the last shadow pass (M77: always 0, the
     * plants sway in their patched static buffers, {@link SwayPatch}).
     */
    public static int cpuPlantVerticesMain, cpuPlantVerticesShadow;
    /** Swaying foreign water plants of the miniatures ({@link MiniatureSway}): vertices of the last main / shadow pass. */
    public static int cpuSwayVerticesMain, cpuSwayVerticesShadow;
    /** Static plant buffers drawn (draw calls) in the last main pass / the last shadow pass. */
    public static int staticPlantDraws, staticPlantDrawsShadow;
    /** Bytes of all static plant buffers on the GPU right now (VRAM), and their vertices. */
    public static long staticPlantBytes, staticPlantVertices;
    /** Tanks in the sway stage / the static stage / with plant voxels in the last main frame (only tanks with mesh plants). */
    public static int tanksSway, tanksStatic, tanksVoxel;
    /** Plants swaying / static in the last main frame. */
    public static int plantsSway, plantsStatic;
    /** Tanks without static buffers for the VRAM budget. */
    public static int tanksOverVramBudget;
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
    /**
     * M77, the patched sway of the last main frame ({@link SwayPatch}): time writing the poses and uploading, bytes uploaded,
     * plants updated, plants in range (swaying), those whose pose is fresh (updated within the longest interval; equal to the
     * plants in range unless a cell's buffer was refused), the oldest pose in range (ns).
     */
    public static long swayPatchNanos, swayUploadNanos, swayUploadBytes, swayMaxAgeNanos;
    public static int swayPlantsUpdated, swayPlantsInRange, swayPlantsFresh, swayVerticesInRange;
    /** M77: the governor ({@link SwaySchedule}): its factor on the threshold, its factor on the sway distance, the longest interval (frames). */
    public static double swayGovernor = 1, swayRangeFactor = 1;
    public static int swayMaxInterval;
    /** M77: the governor's running mean of patching and uploading (ns), plants in range below the longest interval, vertices written. */
    public static double swayGovernorMeanNanos;
    public static int swayNotAtMax, swayVerticesUpdated, swayFastPlants;
    public static long swayVerticesUpdatedTotal;
    /**
     * M77, the guard "no plant stands still that is nearer than a swaying one" (tanks in view): the distance of the nearest plant
     * that could move but stands still, of the farthest that moves (blocks).
     */
    public static double swayNearestStill, swayFarthestMoving;
    /** M77: native memory of the templates kept for patching (bytes), cells whose buffer was refused for patching (they stay static). */
    public static long swayTemplateBytes;
    public static int swayBadCells;
    /**
     * M77, running totals for the guards of a stretch (the smoke scene takes differences): main frames patched, frames in which
     * a plant in range had no fresh pose, frames in which a plant stood still nearer than a swaying one, the time patching and
     * uploading (ns).
     */
    public static long swayFrames, swayFramesStale, swayFramesOrder, swayWorkNanosTotal, swayUploadNanosTotal, swayUploadBytesTotal;

    /**
     * M79.6: running totals of the miniature cells uploaded to the GPU (each one a rebuilt cell) and the render-thread time of
     * those uploads (ns); the bench takes differences over a stretch.
     */
    public static long cellsUploaded, uploadNanosTotal;

    /** M79.7: running total of the flushes before the miniatures' draws (shader pack in use, {@code render.miniatureShaderFlush}). */
    public static long shaderFlushes;

    /** M79.8: running totals of the voxel draws in the Iris shadow pass, their quads and their render-thread time (ns). */
    public static long shadowVoxelDraws, shadowVoxelQuads, shadowVoxelNanos;

    /**
     * M79.11 (M0, measurement): running totals of the voxel shadow passes, of the shader applies in them (one per tank and layer)
     * and of the render-thread time of the layer setups, applies and clears (ns); the rest of {@link #shadowVoxelNanos} is the
     * tank and cell selection plus the binds and draws.
     */
    public static long shadowVoxelPasses, shadowVoxelApplies, shadowVoxelSetupNanos;

    private MiniatureStats() {}
    /**
     * M80.1 bench: while on, the plant meshes of the miniature count what they draw: per interior block (interior-local key) how
     * many Vallisneria ribbons pass through it ({@link #RIBBON_CELLS}), the ribbons drawn and the moss sprigs. The mesh builds run on
     * worker threads: read and clear under the lock of {@link #RIBBON_CELLS}.
     */
    public static volatile boolean countPlants;
    public static final it.unimi.dsi.fastutil.longs.Long2IntOpenHashMap RIBBON_CELLS = new it.unimi.dsi.fastutil.longs.Long2IntOpenHashMap();
    public static final java.util.concurrent.atomic.AtomicInteger RIBBONS = new java.util.concurrent.atomic.AtomicInteger(),
            MOSS_SPRIGS = new java.util.concurrent.atomic.AtomicInteger(), MOSS_BLOCKS = new java.util.concurrent.atomic.AtomicInteger();

    /** M80.1 bench: one ribbon of the plant rooted at (rx, ry, rz) through these cells (offsets from the root, {@link PlantSkeleton} keys). */
    static void countRibbon(int rx, int ry, int rz, it.unimi.dsi.fastutil.longs.LongList cells) {
        RIBBONS.incrementAndGet();
        synchronized (RIBBON_CELLS) {
            for (long k : cells) RIBBON_CELLS.addTo(net.minecraft.core.BlockPos.asLong(rx + PlantSkeleton.x(k), ry + PlantSkeleton.y(k), rz + PlantSkeleton.z(k)), 1);
        }
    }
}
