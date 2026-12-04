package org.overengineer.bettacraft.tank.interior.trowel;

import java.util.regex.Matcher;
import java.util.regex.Pattern;
import javax.annotation.Nullable;

/**
 * M75: the rectangle a fill of the substrate trowel stays in ({@code interior.trowelFillArea}, a text "width x depth" such as
 * {@code "64x64"}): width along X, depth along Z, centred on the clicked floor block (an even size has one more block on the
 * negative side). The parser never throws: an invalid text is {@code null} for the config validator, and {@link #of} falls
 * back to {@link #DEFAULT}.
 */
public record TrowelArea(int width, int depth) {
    public static final TrowelArea DEFAULT = new TrowelArea(64, 64);
    public static final String DEFAULT_TEXT = "64x64";
    public static final int MAX = 1024;
    private static final Pattern FORMAT = Pattern.compile("^\\s*(\\d{1,4})\\s*[xX×]\\s*(\\d{1,4})\\s*$");

    /** The area of a text, or null when it is not "width x depth" with both numbers in 1..{@link #MAX}. */
    @Nullable
    public static TrowelArea parse(@Nullable Object value) {
        if (!(value instanceof String text)) return null;
        Matcher m = FORMAT.matcher(text);
        if (!m.matches()) return null;
        int w = Integer.parseInt(m.group(1)), d = Integer.parseInt(m.group(2)); // at most 4 digits: no overflow
        if (w < 1 || d < 1 || w > MAX || d > MAX) return null;
        return new TrowelArea(w, d);
    }

    /** For the config validator. */
    public static boolean valid(@Nullable Object value) {
        return parse(value) != null;
    }

    /** The area of a text, {@link #DEFAULT} when it is invalid. */
    public static TrowelArea of(@Nullable Object value) {
        TrowelArea a = parse(value);
        return a == null ? DEFAULT : a;
    }

    @Nullable
    private static volatile TrowelArea client;

    /** The server's area as the client knows it (the server settings; the own config before the first). */
    public static TrowelArea forClient() {
        TrowelArea a = client;
        return a != null ? a : of(org.overengineer.bettacraft.config.ServerConfig.getOr(org.overengineer.bettacraft.config.ServerConfig.INTERIOR_TROWEL_FILL_AREA, DEFAULT_TEXT));
    }

    public static void setClient(String text) {
        client = of(text);
    }

    /** The lowest offset from the click along X (the rectangle is {@code minDx .. minDx + width - 1}). */
    public int minDx() {
        return -(width / 2);
    }

    public int minDz() {
        return -(depth / 2);
    }

    public boolean contains(int dx, int dz) {
        return dx >= minDx() && dx < minDx() + width && dz >= minDz() && dz < minDz() + depth;
    }

    public int blocks() {
        return width * depth;
    }

    @Override
    public String toString() {
        return width + "x" + depth;
    }
}
