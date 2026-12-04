package org.overengineer.bettacraft.client.interior;

import javax.annotation.Nullable;

/**
 * M75: keeps the vertices of a plant mesh inside its tank. A mesh reaches further than the blocks of its plant (leaves are
 * drawn longer and wider than their blocks, a mushroom coral's disc and the anemone's oral disc are round around their
 * middle, sway and the coral motions move them): next to the glass the blocks stop at the wall, the mesh did not (the
 * bubble tip anemone's disc reached 6 interior blocks, a third of a tank block, out of the miniature into the world).
 * <p>
 * The area is the box of the interior (interior-local {@code [0, size]}, the floor half a block deeper) and, for free
 * shapes, its cells: a vertex in a cell that is no part of the tank is moved along the fewest axes back into the root's
 * cell. Coordinates are those of the mesh (relative to the root corner). Only meshes that can reach out at all get a clip
 * ({@link #forMesh}): the plants in the middle of a tank are drawn exactly as before, at no cost.
 */
public final class PlantClip {
    /** The floor: the substrate lies just below the interior's floor, so the plants may reach half a block into it. */
    static final float FLOOR = -0.5F;
    /** How far sway and the coral motions may move a vertex from its rest position (interior blocks, besides the sway). */
    static final float MOTION = 1.5F;
    /**
     * How far the coral motions may move a vertex downwards (interior blocks): a mushroom disc sinks by 0.28 ({@code ANIM_RISE}),
     * a wiggling or pulsing tip less; the sway moves sideways only.
     */
    static final float DOWN = 0.28F;
    /** Dev: the tour proves its guard with the clip off (set by reflection; never in a normal game). */
    public static volatile boolean offForTest;

    /** The box, relative to the root corner. */
    final float x0, y0, z0, x1, y1, z1;
    /** Free shapes: per tank cell (x fastest, then z, then y) whether it is part of the tank; null for a full box. */
    @Nullable
    private final boolean[] cells;
    private final int cellsX, cellsY, cellsZ;
    /** The cell grid relative to the root corner: its origin and the size of a cell, per axis. */
    private final float ox, oy, oz, sx, sy, sz;
    /** The cell of the root. */
    private final int rcx, rcy, rcz;

    private PlantClip(float x0, float y0, float z0, float x1, float y1, float z1, @Nullable boolean[] cells, int cellsX, int cellsY, int cellsZ,
                      float ox, float oy, float oz, float sx, float sy, float sz) {
        this.x0 = x0;
        this.y0 = y0;
        this.z0 = z0;
        this.x1 = x1;
        this.y1 = y1;
        this.z1 = z1;
        this.cells = cells;
        this.cellsX = cellsX;
        this.cellsY = cellsY;
        this.cellsZ = cellsZ;
        this.ox = ox;
        this.oy = oy;
        this.oz = oz;
        this.sx = sx;
        this.sy = sy;
        this.sz = sz;
        this.rcx = cellsX > 0 ? cellOf(0.5F - ox, sx, cellsX) : 0;
        this.rcy = cellsY > 0 ? cellOf(0.5F - oy, sy, cellsY) : 0;
        this.rcz = cellsZ > 0 ? cellOf(0.5F - oz, sz, cellsZ) : 0;
    }

    /**
     * The miniature: an interior of {@code sizeX * sizeY * sizeZ} blocks over a tank of {@code tx * ty * tz} cells
     * ({@code cells} per cell, x fastest, then z, then y; null for a full box), the root at interior-local (rx, ry, rz).
     */
    static PlantClip region(int sizeX, int sizeY, int sizeZ, int tx, int ty, int tz, @Nullable boolean[] cells, int rx, int ry, int rz) {
        return new PlantClip(-rx, FLOOR - ry, -rz, sizeX - rx, sizeY - ry, sizeZ - rz, cells, tx, ty, tz, -rx, -ry, -rz,
                sizeX / (float) Math.max(1, tx), sizeY / (float) Math.max(1, ty), sizeZ / (float) Math.max(1, tz));
    }

    /** Inside the interior: a box relative to the root corner (no cells; the walls were found by the caller). */
    static PlantClip box(float x0, float y0, float z0, float x1, float y1, float z1) {
        return new PlantClip(x0, y0, z0, x1, y1, z1, null, 0, 0, 0, 0, 0, 0, 1, 1, 1);
    }

    private static int cellOf(float v, float size, int n) {
        return Math.clamp((int) Math.floor(v / size), 0, n - 1);
    }

    private boolean in(int cx, int cy, int cz) {
        return cells == null || cells[(cy * cellsZ + cz) * cellsX + cx];
    }

    /**
     * The clip this mesh needs: null when its vertices, with the reach of their motion, stay inside the area anyway (the
     * plants away from the glass), else {@code area}.
     */
    @Nullable
    static PlantClip forMesh(PlantMeshRenderer.Mesh m, @Nullable PlantClip area) {
        if (area == null || m.quads == 0) return null;
        float[] e = m.extent();
        float r = (float) m.swayMax + MOTION;
        float ax = e[0] - r, ay = e[1] - DOWN, az = e[2] - r, bx = e[3] + r, by = e[4] + r, bz = e[5] + r;
        if (ax < area.x0 || ay < area.y0 || az < area.z0 || bx > area.x1 || by > area.y1 || bz > area.z1) return area;
        if (area.cells == null) return null;
        int cx0 = cellOf(ax - area.ox, area.sx, area.cellsX), cx1 = cellOf(bx - area.ox, area.sx, area.cellsX);
        int cy0 = cellOf(ay - area.oy, area.sy, area.cellsY), cy1 = cellOf(by - area.oy, area.sy, area.cellsY);
        int cz0 = cellOf(az - area.oz, area.sz, area.cellsZ), cz1 = cellOf(bz - area.oz, area.sz, area.cellsZ);
        for (int y = cy0; y <= cy1; y++)
            for (int z = cz0; z <= cz1; z++)
                for (int x = cx0; x <= cx1; x++) if (!area.in(x, y, z)) return area;
        return null;
    }

    /** Moves the vertex {@code p} (x, y, z relative to the root corner) into the area, in place. */
    void apply(float[] p) {
        if (offForTest) return;
        p[0] = Math.clamp(p[0], x0, x1);
        p[1] = Math.clamp(p[1], y0, y1);
        p[2] = Math.clamp(p[2], z0, z1);
        if (cells == null) return;
        int cx = cellOf(p[0] - ox, sx, cellsX), cy = cellOf(p[1] - oy, sy, cellsY), cz = cellOf(p[2] - oz, sz, cellsZ);
        if (in(cx, cy, cz)) return;
        // back into the root's cell along the fewest axes (the smallest move of those that land in the tank)
        float bestX = p[0], bestY = p[1], bestZ = p[2], best = Float.MAX_VALUE;
        for (int mask = 1; mask < 8; mask++) {
            float qx = (mask & 1) != 0 ? Math.clamp(p[0], ox + rcx * sx, ox + (rcx + 1) * sx) : p[0];
            float qy = (mask & 2) != 0 ? Math.clamp(p[1], oy + rcy * sy, oy + (rcy + 1) * sy) : p[1];
            float qz = (mask & 4) != 0 ? Math.clamp(p[2], oz + rcz * sz, oz + (rcz + 1) * sz) : p[2];
            int nx = (mask & 1) != 0 ? rcx : cx, ny = (mask & 2) != 0 ? rcy : cy, nz = (mask & 4) != 0 ? rcz : cz;
            if (!in(nx, ny, nz)) continue;
            float d = Math.abs(qx - p[0]) + Math.abs(qy - p[1]) + Math.abs(qz - p[2]);
            if (d < best) {
                best = d;
                bestX = qx;
                bestY = qy;
                bestZ = qz;
            }
        }
        p[0] = bestX;
        p[1] = bestY;
        p[2] = bestZ;
    }

    /**
     * How far a point (relative to the root corner) lies outside the area: 0 inside, else the distance (interior blocks) to
     * the box, or how deep it lies in a cell that is no part of the tank (the guards).
     */
    float outside(float x, float y, float z) {
        float d = Math.max(Math.max(Math.max(x0 - x, x - x1), Math.max(Math.max(y0 - y, y - y1), Math.max(z0 - z, z - z1))), 0F);
        if (d > 0 || cells == null) return d;
        int cx = cellOf(x - ox, sx, cellsX), cy = cellOf(y - oy, sy, cellsY), cz = cellOf(z - oz, sz, cellsZ);
        if (in(cx, cy, cz)) return 0;
        // inside the box but in a missing cell: how deep in it (the nearest face of that cell towards a tank cell)
        float dx = Math.min(x - (ox + cx * sx), ox + (cx + 1) * sx - x), dy = Math.min(y - (oy + cy * sy), oy + (cy + 1) * sy - y),
                dz = Math.min(z - (oz + cz * sz), oz + (cz + 1) * sz - z);
        return Math.max(0F, Math.min(dx, Math.min(dy, dz)));
    }
}
