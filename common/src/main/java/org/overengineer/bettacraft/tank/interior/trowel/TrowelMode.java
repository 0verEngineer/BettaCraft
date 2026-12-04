package org.overengineer.bettacraft.tank.interior.trowel;

/** M75: the area one click of the substrate trowel covers: a square around the clicked floor block or a fill. */
public enum TrowelMode {
    ONE(1), THREE(3), FIVE(5), NINE(9), FILL(0);

    private final int size;

    TrowelMode(int size) {
        this.size = size;
    }

    /** The side of the square (0 for the fill). */
    public int size() {
        return size;
    }

    public boolean fill() {
        return this == FILL;
    }

    /** The next mode ({@code step} 1) or the one before (-1), round. */
    public TrowelMode step(int step) {
        TrowelMode[] all = values();
        return all[Math.floorMod(ordinal() + Integer.signum(step), all.length)];
    }

    public static TrowelMode byOrdinal(int i) {
        TrowelMode[] all = values();
        return i >= 0 && i < all.length ? all[i] : THREE;
    }

    /** The translation key of its name ("1x1", "3x3", ..., "Fill"). */
    public String key() {
        return "trowel.bettacraft.mode." + name().toLowerCase(java.util.Locale.ROOT);
    }
}
