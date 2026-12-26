package org.overengineer.bettacraft.client.screen;

import java.util.List;
import java.util.function.IntConsumer;
import java.util.function.IntSupplier;
import net.minecraft.client.gui.GuiGraphicsExtractor;

/**
 * M80: the one scroll bar of every scrolling list and text of our menus, so they all behave the same: the mouse wheel (handled
 * by the screen as before), a press on the thumb grabs it where it was hit, a press on the free track jumps there (the thumb
 * centred on the mouse) and keeps dragging from there, letting go of the button stops. The bar is laid out where it is drawn
 * ({@link #layout}, every frame it is visible), so input always matches what the last frame showed; {@link #beginFrame} at the
 * start of a frame hides the bars the frame does not draw (another tab). Values are whole units of the screen's own scroll
 * (rows or pixels); {@code fromBottom} bars count from the bottom (the log: 0 = the newest lines at the bottom).
 */
public final class ScrollBar {
    /** How a bar is drawn: a thin line (tank, pond, aquarist menus) or the vanilla-style slider of the cabinet. */
    public enum Look { THIN, SLIDER }

    private final Look look;
    private final int trackColor, thumbColor, activeColor, minThumb, pad;
    private final IntSupplier get;
    private final IntConsumer set;
    /** The track in screen coordinates, and the offset of the coordinates the bar is drawn in (a translated pose). */
    private int x, y, w, h, originX, originY, total, shown;
    private boolean fromBottom, laidOut, dragging;
    private double grab;

    private ScrollBar(Look look, int trackColor, int thumbColor, int activeColor, int minThumb, int pad, IntSupplier get, IntConsumer set) {
        this.look = look;
        this.trackColor = trackColor;
        this.thumbColor = thumbColor;
        this.activeColor = activeColor;
        this.minThumb = minThumb;
        this.pad = pad;
        this.get = get;
        this.set = set;
    }

    /** A thin bar (2 px drawn, a few px either side still grab it) in the given colours. */
    public static ScrollBar thin(int trackColor, int thumbColor, int minThumb, IntSupplier get, IntConsumer set) {
        return new ScrollBar(Look.THIN, trackColor, thumbColor, 0xFFE8E8E8, minThumb, 3, get, set);
    }

    /** The thin bar of the tank and aquarist menus. */
    public static ScrollBar thin(int minThumb, IntSupplier get, IntConsumer set) {
        return thin(0x40000000, 0xFFA0A0A0, minThumb, get, set);
    }

    /** The vanilla-style slider (dark track, light bevelled thumb) of the cabinet menu. */
    public static ScrollBar slider(int minThumb, IntSupplier get, IntConsumer set) {
        return new ScrollBar(Look.SLIDER, 0xFF373737, 0xFFC6C6C6, 0xFFE0E0E0, minThumb, 0, get, set);
    }

    // ------------------------------------------------------------------ layout

    /** Hides every bar until it is laid out again this frame. */
    public static void beginFrame(List<ScrollBar> bars) {
        for (ScrollBar b : bars) b.laidOut = false;
    }

    /**
     * Lays the bar out for this frame and draws it: the track at ({@code lx}, {@code ly}), {@code lw} x {@code lh}, in the
     * coordinates of {@code g}'s pose, which are offset by ({@code originX}, {@code originY}) from the screen's; {@code total}
     * units of which {@code shown} fit. Nothing is drawn (and nothing grabs the mouse) when everything fits.
     */
    public void layoutAndDraw(GuiGraphicsExtractor g, int originX, int originY, int lx, int ly, int lw, int lh, int total, int shown, boolean fromBottom) {
        layout(originX, originY, lx, ly, lw, lh, total, shown, fromBottom);
        draw(g);
    }

    public void layout(int originX, int originY, int lx, int ly, int lw, int lh, int total, int shown, boolean fromBottom) {
        this.originX = originX;
        this.originY = originY;
        this.x = originX + lx;
        this.y = originY + ly;
        this.w = lw;
        this.h = lh;
        this.total = total;
        this.shown = shown;
        this.fromBottom = fromBottom;
        this.laidOut = true;
    }

    /** Whether the bar was drawn in the last frame and has something to scroll. */
    public boolean active() {
        return laidOut && total > shown && h > 0;
    }

    public int max() {
        return Math.max(0, total - shown);
    }

    public int thumbSize() {
        return Math.min(h, Math.max(minThumb, h * shown / Math.max(1, total)));
    }

    /** The screen y of the top of the thumb at the scroll value {@code value}. */
    public int thumbTop(int value) {
        int m = max();
        double f = m <= 0 ? 0 : Math.max(0, Math.min(1, value / (double) m));
        if (fromBottom) f = 1 - f;
        return y + (int) Math.round((h - thumbSize()) * f);
    }

    /** Whether the screen point is on the bar (the thin bar also a few pixels either side). */
    public boolean over(double mx, double my) {
        return active() && mx >= x - pad && mx < x + w + pad && my >= y && my < y + h;
    }

    public boolean dragging() {
        return dragging;
    }

    /** The scroll value that puts the thumb (held {@link #grab} below its top) at the screen y {@code my}. */
    private int valueAt(double my) {
        int range = h - thumbSize();
        if (range <= 0) return 0;
        double f = Math.max(0, Math.min(1, (my - grab - y) / range));
        if (fromBottom) f = 1 - f;
        return (int) Math.round(f * max());
    }

    // ------------------------------------------------------------------ input

    /** A mouse press: true when the bar took it (it then follows the mouse until the button is let go). */
    public boolean press(double mx, double my, int button) {
        if (button != com.mojang.blaze3d.platform.InputConstants.MOUSE_BUTTON_LEFT || !over(mx, my)) return false; // ports: the left button's number
        int value = get.getAsInt(), top = thumbTop(value), th = thumbSize();
        dragging = true;
        if (my >= top && my < top + th) {
            grab = my - top; // grabbed where it was hit: the thumb does not jump
        } else {
            grab = th / 2.0; // the free track: the thumb jumps there, centred on the mouse
            apply(valueAt(my));
        }
        return true;
    }

    /** The mouse moved with the button down: true while this bar is being dragged. */
    public boolean drag(double my) {
        if (!dragging) return false;
        if (active()) apply(valueAt(my));
        return true;
    }

    /** The button was let go: true if this bar was being dragged. */
    public boolean release() {
        boolean was = dragging;
        dragging = false;
        return was;
    }

    private void apply(int value) {
        if (value != get.getAsInt()) set.accept(value);
    }

    /** The first bar of {@code bars} that takes the press. */
    public static boolean press(List<ScrollBar> bars, double mx, double my, int button) {
        for (ScrollBar b : bars) if (b.press(mx, my, button)) return true;
        return false;
    }

    public static boolean drag(List<ScrollBar> bars, double my) {
        boolean any = false;
        for (ScrollBar b : bars) any |= b.drag(my);
        return any;
    }

    public static boolean release(List<ScrollBar> bars) {
        boolean any = false;
        for (ScrollBar b : bars) any |= b.release();
        return any;
    }

    // ------------------------------------------------------------------ drawing

    /** Draws the bar where {@link #layout} put it (nothing when everything fits). */
    public void draw(GuiGraphicsExtractor g) {
        if (!active()) return;
        int lx = x - originX, ly = y - originY;
        int ty = thumbTop(get.getAsInt()) - originY, th = thumbSize();
        if (look == Look.SLIDER) {
            GuiSkin.fill(g, lx, ly, lx + w, ly + h, trackColor);
            GuiSkin.fill(g, lx + 1, ty, lx + w - 1, ty + th, dragging ? activeColor : thumbColor);
            GuiSkin.fill(g, lx + 1, ty, lx + w - 2, ty + 1, 0xFFFFFFFF);
            GuiSkin.fill(g, lx + 1, ty + th - 1, lx + w - 1, ty + th, 0xFF555555);
        } else {
            GuiSkin.fill(g, lx, ly, lx + w, ly + h, trackColor);
            GuiSkin.fill(g, lx, ty, lx + w, ty + th, dragging ? activeColor : thumbColor);
        }
    }

    // ------------------------------------------------------------------ dev smoke tests

    /** The track in screen coordinates (x, y, w, h), for the smoke scenes that drag it like a player. */
    public int[] boundsForTest() {
        return new int[]{x, y, w, h};
    }

    public int valueForTest() {
        return get.getAsInt();
    }
}
