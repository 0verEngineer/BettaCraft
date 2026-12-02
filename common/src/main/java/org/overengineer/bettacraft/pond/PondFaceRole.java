package org.overengineer.bettacraft.pond;

import java.util.Locale;

/**
 * M74: what a side of the pond pump does with the pipes at it. Set with the pipe wrench (a click on the side cycles it) or in the
 * pond menu (devices tab); saved in {@link PondData}.
 * <ul>
 * <li>{@link #OFF}: a plain line as before M74 (air pumps, water pumps, the water change controller and level sensors on its
 * pipes work for the pond; a multiblock filter touching its pipes too).</li>
 * <li>{@link #TO_FILTER}: the supply line to a multiblock filter's inlet;</li>
 * <li>{@link #FROM_FILTER}: the return line from a filter's outlet. A pipe bundle at a side of either filter role carries both
 * lanes: the lane to an inlet is the supply, the lane from an outlet the return.</li>
 * <li>{@link #FEATURE}: the line feeds the water features on it (spouts, waterfall stones, fountains).</li>
 * </ul>
 */
public enum PondFaceRole {
    OFF, TO_FILTER, FROM_FILTER, FEATURE;

    private static final PondFaceRole[] VALUES = values();

    public static PondFaceRole byIndex(int i) {
        return i >= 0 && i < VALUES.length ? VALUES[i] : OFF;
    }

    public String key() {
        return name().toLowerCase(Locale.ROOT);
    }

    /** One of the two filter roles. */
    public boolean filter() {
        return this == TO_FILTER || this == FROM_FILTER;
    }

    /** The next role (a wrench click, a menu button); {@code back}: the one before. */
    public PondFaceRole next(boolean back) {
        return VALUES[(ordinal() + (back ? VALUES.length - 1 : 1)) % VALUES.length];
    }

    /** The translation key of the role's name. */
    public String nameKey() {
        return "gui.bettacraft.pond.face_role." + key();
    }
}
