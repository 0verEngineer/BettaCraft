package org.overengineer.bettacraft.tank;

/**
 * M79.6: the thickness of a tank's glass. What is inside the tank starts at the glass' inner face: the miniature of the
 * interior (substrate, built blocks, plants), the animals walking on the substrate and the glass, and (a quarter pixel further
 * in, {@link #WATER}) the water's side faces. Before M79.6 the miniature reached half a pixel into the glass, so from above the
 * substrate ran on under the glass rim.
 * <p>
 * M79.9: the glass counts as a quarter pixel thick (the width of the edge lines, {@code render.tankEdgeWidth}), no longer one
 * pixel. The glass has no drawn thickness (its quads lie on the tank's outer face), so a one-pixel inset left an empty gap
 * between the drawn glass and the substrate, and from above one saw the substrate's side face down in that gap.
 */
public final class TankGlass {
    /** The inner face of the glass, measured from the tank's outer face (blocks). */
    public static final double INNER = 0.25 / 16;
    /**
     * M79.9: how far everything of a small animal stays inside the glass (a quarter pixel behind the water's faces), so all of it
     * is in the water.
     */
    public static final double WATER = INNER + 0.25 / 16;
    /**
     * M79.9 (2c): the miniature (substrate, built blocks, plants) and the ground the small animals see end at the glass' inner
     * face, exactly where the water's side and bottom faces lie ({@code TankWaterGeometry.SIDE_INSET}): both flush with the glass.
     * Where a block of the miniature stands at the glass the two are in one plane; the miniature is drawn with a polygon offset
     * towards the camera ({@code MiniatureRenderer}), so the block wins the depth test there (not tinted, no z-fighting, M65)
     * and the water shows everywhere else. (2b had put the miniature a quarter pixel behind the water: a tinted rim of water in
     * front of the substrate and a water layer under it; before that the substrate stood a quarter pixel in front of the water.)
     */
    public static final double MINIATURE = INNER;

    private TankGlass() {}
}
