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
     * M79.9: the water's faces at the glass (sides and bottom), a quarter pixel behind the front of the miniature's blocks (M65:
     * the blocks hide the water where they stand). Everything of a small animal stays at least this far inside the glass, so
     * all of it is in the water.
     */
    public static final double WATER = INNER + 0.25 / 16;
    /**
     * M79.9 (2b): the miniature (substrate, built blocks, plants) and the ground the small animals see: a quarter pixel behind
     * the water's faces, at the sides and at the bottom. The substrate stood a quarter pixel in front of the water (at
     * {@link #INNER}) and showed outside the water body; now the water lies in front of everything under the water line and
     * tints it like the rest of the tank (M65 kept its quarter pixel between the two, the other way round). The water's faces
     * stay at {@link #WATER}, where the translucent glass is cut for them (M11).
     */
    public static final double MINIATURE = WATER + 0.25 / 16;

    private TankGlass() {}
}
