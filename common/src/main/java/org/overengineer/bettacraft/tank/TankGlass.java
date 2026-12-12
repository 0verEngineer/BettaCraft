package org.overengineer.bettacraft.tank;

/**
 * M79.6: the thickness of a tank's glass. The glass of every tank counts as one pixel (1/16 block) thick, the frame of a glass
 * texture (vanilla's and that of most mods): what is inside the tank starts at its inner face. The miniature of the interior
 * (substrate, built blocks, plants), the animals walking on the substrate and the glass, and (a quarter pixel further in) the
 * water's side faces. Before M79.6 the miniature reached half a pixel into the glass, so from above the substrate ran on under
 * the glass rim.
 */
public final class TankGlass {
    /** The inner face of the glass, measured from the tank's outer face (blocks). */
    public static final double INNER = 1.0 / 16;

    private TankGlass() {}
}
