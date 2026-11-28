package org.overengineer.bettacraft.client.interior;

/**
 * M70: the distance stages of the miniature's plants, as plain logic (unit tested, no GL).
 * <ul>
 *     <li>{@link #SWAY}: up to {@code render.miniaturePlantSwayDistance} (never further than the mesh distance) the plants
 *     are drawn on the CPU every frame with their sway and the coral motions ({@link PlantMeshRenderer#drawAt}); the sway
 *     amplitude fades to 0 over the last {@link #FADE} blocks, so the switch to the static stage does not jump. A frame
 *     sways at most {@code render.miniaturePlantVertexBudget} vertices: the plants of all tanks sorted by distance, the rest static.</li>
 *     <li>{@link #STATIC}: up to {@code render.miniaturePlantMeshDistance} the same leaves, baked into static GPU buffers
 *     of the miniature cells on the worker threads (rest pose, no CPU work per frame).</li>
 *     <li>{@link #VOXEL}: further away the plant blocks as pixels, as before.</li>
 * </ul>
 * Every distance is the camera's distance to the nearest point of the tank (0 inside it), not to its centre.
 */
public final class PlantStages {
    public static final int VOXEL = 0, STATIC = 1, SWAY = 2;
    /** Blocks over which the sway amplitude fades to 0 before the sway distance. */
    public static final double FADE = 2;
    /** Coral motions (polyps, tentacles, discs) only up to this distance (and never beyond the sway distance). */
    public static final double CORAL_DISTANCE = 8;
    /**
     * Resources are made a little before they are needed and released a little after (hysteresis): the static buffers
     * from mesh distance + {@link #STATIC_PRELOAD}, released beyond + {@link #STATIC_RELEASE}; the CPU meshes from sway
     * distance + {@link #CPU_PRELOAD}, released beyond + {@link #CPU_RELEASE}.
     */
    public static final double STATIC_PRELOAD = 4, STATIC_RELEASE = 8, CPU_PRELOAD = 6, CPU_RELEASE = 10;
    /** P9: the static plant buffers of all tanks together stay below this (bytes); further tanks fall back to voxels. */
    public static volatile long vramBudget = 256L * 1024 * 1024;

    private PlantStages() {}

    /** The sway distance in effect: never beyond the mesh distance (0 = meshes off, then nothing sways either). */
    public static double swayDistance(double sway, double mesh) {
        return mesh <= 0 || sway <= 0 ? 0 : Math.min(sway, mesh);
    }

    /** The wanted stage at this distance ({@code sway} the sway distance in effect). */
    public static int stage(double dist, double sway, double mesh) {
        if (mesh <= 0 || dist > mesh) return VOXEL;
        return sway > 0 && dist <= sway ? SWAY : STATIC;
    }

    /** Factor on the amplitude: 1 up to {@code limit - FADE}, falling linearly to 0 at {@code limit}. */
    public static float fade(double dist, double limit) {
        if (limit <= 0) return 0F;
        return (float) Math.clamp((limit - dist) / FADE, 0.0, 1.0);
    }

    /** Factor of the coral motions at this distance. */
    public static float coralFade(double dist, double sway) {
        return fade(dist, Math.min(CORAL_DISTANCE, sway));
    }

    /**
     * Which resources a tank keeps: 0 none (voxels), 1 the static buffers, 2 also the CPU meshes for swaying. With
     * hysteresis on {@code prev} (the level of the last frame), so a player standing at a border does not rebuild.
     */
    public static int resourceLevel(int prev, double dist, double sway, double mesh) {
        if (mesh <= 0) return 0;
        boolean st = dist <= mesh + STATIC_PRELOAD || prev >= 1 && dist <= mesh + STATIC_RELEASE;
        if (!st) return 0;
        boolean cpu = sway > 0 && (dist <= sway + CPU_PRELOAD || prev >= 2 && dist <= sway + CPU_RELEASE);
        return cpu ? 2 : 1;
    }

    /**
     * P3: the tanks (sorted by distance, nearest first) that sway on the CPU: each one whose vertices still fit into what
     * is left of the budget; one that does not fit stays static, a smaller one further away may still fit.
     */
    public static boolean[] vertexBudget(int[] vertices, int budget) {
        boolean[] out = new boolean[vertices.length];
        long used = 0;
        for (int i = 0; i < vertices.length; i++) {
            if (vertices[i] <= 0) {
                out[i] = true;
                continue;
            }
            if (used + vertices[i] <= budget) {
                used += vertices[i];
                out[i] = true;
            }
        }
        return out;
    }

    /**
     * P9: the tanks (sorted by distance, nearest first) that keep their static plant buffers: as long as the bytes add up
     * to at most the budget; from the first one that does not fit on, every further tank falls back to voxels (the
     * farthest are released first). Unknown sizes count as 0 (the tank builds, its size is then known).
     */
    public static boolean[] vram(long[] bytes, long budget) {
        boolean[] out = new boolean[bytes.length];
        long used = 0;
        for (int i = 0; i < bytes.length; i++) {
            used += Math.max(0, bytes[i]);
            if (used > budget) break;
            out[i] = true;
        }
        return out;
    }

    /** Distance from (x, y, z) to the nearest point of the box (0 inside). */
    public static double distanceToBox(double x, double y, double z, double minX, double minY, double minZ, double maxX, double maxY, double maxZ) {
        double dx = Math.max(Math.max(minX - x, 0), x - maxX);
        double dy = Math.max(Math.max(minY - y, 0), y - maxY);
        double dz = Math.max(Math.max(minZ - z, 0), z - maxZ);
        return Math.sqrt(dx * dx + dy * dy + dz * dz);
    }
}
