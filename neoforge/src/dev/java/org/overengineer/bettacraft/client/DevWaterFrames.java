package org.overengineer.bettacraft.client;

import java.awt.image.BufferedImage;
import java.io.File;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import org.overengineer.bettacraft.client.interior.IrisCompat;
import org.overengineer.bettacraft.client.render.BlockEntityCull;
import org.overengineer.bettacraft.client.render.WaterFeatureRenderer;
import org.overengineer.bettacraft.platform.client.ClientEvents;
import org.overengineer.bettacraft.platform.client.RenderLevelStageEvent;

/**
 * M75 (dev only, both loaders): consecutive frames of the water features, for flicker and colour checks. Every level frame (the
 * end of the level stage outside Iris' shadow pass) queues a task that runs at the start of the next frame (see {@link #register}):
 * then the main target holds the finished picture (also after Iris' final pass) and is read back and halved, together with the
 * renderer's counters of that frame. Reading every frame back stalls the GPU, so the
 * frame rate drops while a sequence is taken; the frames stay consecutive.
 */
final class DevWaterFrames {
    /** One frame: the picture at half size (ARGB) and the counters of the water features since the frame before. */
    record Frame(BufferedImage img, long levelFrame, int sheets, int ringSets, int jets, int culled, int repeats, long nanos, boolean hidden) {}

    private static boolean registered;
    private static volatile int left;
    private static volatile boolean pending;
    /** Screenshots asked for whose pictures have not come back yet (26.x reads the target back asynchronously). */
    private static volatile int outstanding;
    private static final List<Frame> FRAMES = new ArrayList<>();
    private static final java.util.Map<Frame, Integer> ORDER = new java.util.IdentityHashMap<>();
    private static int sheets0, rings0, jets0, culled0, repeats0, seq;

    private DevWaterFrames() {}

    /**
     * 26.1.2: there is no {@code RenderSystem.recordRenderCall} any more. At the end of each level frame the counters are taken and
     * a task is queued on the client's loop: it runs at the start of the next frame, before anything of it is drawn, when the main
     * target still holds the finished picture (also after Iris' final pass and the GUI), and asks for its read-back (asynchronous).
     */
    static synchronized void register() {
        if (registered) return;
        registered = true;
        ClientEvents.RENDER_LEVEL.add(e -> {
            if (e.getStage() != RenderLevelStageEvent.Stage.AFTER_LEVEL || left <= 0 || pending || IrisCompat.renderingShadowPass()) return;
            pending = true;
            int sh = WaterFeatureRenderer.sheetsDrawn, ri = WaterFeatureRenderer.ringSetsDrawn, je = WaterFeatureRenderer.jetsDrawn,
                    cu = WaterFeatureRenderer.culled, re = WaterFeatureRenderer.repeats;
            int[] counts = {sh - sheets0, ri - rings0, je - jets0, cu - culled0, re - repeats0};
            sheets0 = sh;
            rings0 = ri;
            jets0 = je;
            culled0 = cu;
            repeats0 = re;
            long levelFrame = BlockEntityCull.levelFrames;
            boolean hidden = hiddenNow;
            Minecraft.getInstance().schedule(() -> grab(counts, levelFrame, hidden));
        });
    }

    /** Switches what is measured off ({@code true}) and on, frame by frame in an alternating sequence; null: a plain sequence. */
    private static volatile java.util.function.Consumer<Boolean> alternate;
    private static boolean hiddenNow;

    /** Starts a sequence of {@code n} consecutive frames (the frames of an earlier one are dropped). */
    static void start(int n) {
        start(n, null);
    }

    /**
     * A sequence whose frames alternate: the first with {@code hide.accept(true)}, the next shown, and so on (each shown frame has
     * the frame just before it as its reference: a shader pack's water hardly moves between them). Leaves it shown.
     */
    static void start(int n, java.util.function.Consumer<Boolean> hide) {
        alternate = hide;
        hiddenNow = hide != null;
        if (hide != null) hide.accept(true);
        register();
        synchronized (FRAMES) {
            FRAMES.clear();
            ORDER.clear();
        }
        sheets0 = WaterFeatureRenderer.sheetsDrawn;
        rings0 = WaterFeatureRenderer.ringSetsDrawn;
        jets0 = WaterFeatureRenderer.jetsDrawn;
        culled0 = WaterFeatureRenderer.culled;
        repeats0 = WaterFeatureRenderer.repeats;
        left = n;
    }

    static boolean done() {
        return left <= 0 && !pending && outstanding <= 0;
    }

    static List<Frame> frames() {
        synchronized (FRAMES) {
            List<Frame> out = new ArrayList<>(FRAMES);
            out.sort(java.util.Comparator.comparingInt(f -> ORDER.getOrDefault(f, 0)));
            return List.copyOf(out);
        }
    }

    private static void grab(int[] c, long levelFrame, boolean hidden) {
        pending = false;
        if (left <= 0) return;
        Minecraft mc = Minecraft.getInstance();
        int index = seq++;
        outstanding++;
        try {
            Screenshot.takeScreenshot(mc.getMainRenderTarget(), 1, n -> {
                try (n) {
                    int w = n.getWidth() / 2, h = n.getHeight() / 2;
                    BufferedImage img = new BufferedImage(w, h, BufferedImage.TYPE_INT_RGB);
                    for (int y = 0; y < h; y++)
                        for (int x = 0; x < w; x++) {
                            // the mean of the 2x2 block (getPixel is ARGB)
                            int r = 0, g = 0, b = 0;
                            for (int dy = 0; dy < 2; dy++)
                                for (int dx = 0; dx < 2; dx++) {
                                    int p = n.getPixel(2 * x + dx, 2 * y + dy);
                                    r += p >> 16 & 255;
                                    g += p >> 8 & 255;
                                    b += p & 255;
                                }
                            img.setRGB(x, y, (r / 4) << 16 | (g / 4) << 8 | (b / 4));
                        }
                    Frame f = new Frame(img, levelFrame, c[0], c[1], c[2], c[3], c[4], System.nanoTime(), hidden);
                    synchronized (FRAMES) {
                        FRAMES.add(f);
                        ORDER.put(f, index);
                    }
                } finally {
                    outstanding--;
                }
            });
        } catch (RuntimeException e) {
            outstanding--;
            throw e;
        }
        left--;
        // the next frame is drawn after this call: switch what it shows
        java.util.function.Consumer<Boolean> hide = alternate;
        if (hide != null) {
            hiddenNow = left > 0 && !hiddenNow;
            hide.accept(hiddenNow);
            if (left <= 0) alternate = null;
        }
    }

    // ------------------------------------------------------------------ measurements

    /** A box of the picture in shares of its width and height. */
    record Box(double x0, double y0, double x1, double y1) {}

    /** The per-pixel mean of {@code imgs}. */
    static BufferedImage mean(List<BufferedImage> imgs) {
        BufferedImage a = imgs.getFirst();
        int w = a.getWidth(), h = a.getHeight();
        BufferedImage out = new BufferedImage(w, h, BufferedImage.TYPE_INT_RGB);
        for (int y = 0; y < h; y++)
            for (int x = 0; x < w; x++) {
                int r = 0, g = 0, b = 0;
                for (BufferedImage i : imgs) {
                    int p = i.getRGB(x, y);
                    r += p >> 16 & 255;
                    g += p >> 8 & 255;
                    b += p & 255;
                }
                int k = imgs.size();
                out.setRGB(x, y, (r / k) << 16 | (g / k) << 8 | (b / k));
            }
        return out;
    }

    /** Share of the pixels in {@code box} whose mean of R, G, B differs by more than {@code limit}. */
    static double differ(BufferedImage a, BufferedImage b, Box box, int limit) {
        int w = a.getWidth(), h = a.getHeight();
        int x0 = (int) (w * box.x0()), x1 = (int) (w * box.x1()), y0 = (int) (h * box.y0()), y1 = (int) (h * box.y1());
        int n = 0, diff = 0;
        for (int y = y0; y < y1; y++)
            for (int x = x0; x < x1; x++) {
                int p = a.getRGB(x, y), q = b.getRGB(x, y);
                int dd = Math.abs((p >> 16 & 255) - (q >> 16 & 255)) + Math.abs((p >> 8 & 255) - (q >> 8 & 255)) + Math.abs((p & 255) - (q & 255));
                n++;
                if (dd / 3 > limit) diff++;
            }
        return diff / (double) Math.max(1, n);
    }

    /**
     * The colour the rings add to the water in {@code box}: over the pixels that differ from the hidden picture by more than 16,
     * the mean change of R, G, B and luminance, and the share of "dirty" pixels (darker than the water by more than 8, or with
     * less blue by more than 20: the brown of a ring that shows the pond's floor).
     */
    record Tint(int pixels, double dr, double dg, double db, double dl, double dirty) {
        String text() {
            return String.format(Locale.ROOT, "%d px, dRGB %+.1f %+.1f %+.1f, dL %+.1f, dirty %.3f", pixels, dr, dg, db, dl, dirty);
        }
    }

    static Tint tint(BufferedImage shown, BufferedImage hidden, Box box) {
        int w = shown.getWidth(), h = shown.getHeight();
        int x0 = (int) (w * box.x0()), x1 = (int) (w * box.x1()), y0 = (int) (h * box.y0()), y1 = (int) (h * box.y1());
        int n = 0, dirty = 0;
        double sr = 0, sg = 0, sb = 0, sl = 0;
        for (int y = y0; y < y1; y++)
            for (int x = x0; x < x1; x++) {
                int p = shown.getRGB(x, y), q = hidden.getRGB(x, y);
                int dr = (p >> 16 & 255) - (q >> 16 & 255), dg = (p >> 8 & 255) - (q >> 8 & 255), db = (p & 255) - (q & 255);
                if ((Math.abs(dr) + Math.abs(dg) + Math.abs(db)) / 3 <= 16) continue;
                double dl = 0.299 * dr + 0.587 * dg + 0.114 * db;
                n++;
                sr += dr;
                sg += dg;
                sb += db;
                sl += dl;
                if (dl < -8 || db < -20) dirty++;
            }
        int k = Math.max(1, n);
        return new Tint(n, sr / k, sg / k, sb / k, sl / k, dirty / (double) k);
    }

    /** The boxes of {@code frames} side by side (up to 8 a row), with the failed ones framed red: one picture to look at. */
    static void strip(List<BufferedImage> frames, Box box, java.util.Set<Integer> failed, File out) {
        if (frames.isEmpty()) return;
        BufferedImage a = frames.getFirst();
        int w = a.getWidth(), h = a.getHeight();
        int x0 = (int) (w * box.x0()), x1 = (int) (w * box.x1()), y0 = (int) (h * box.y0()), y1 = (int) (h * box.y1());
        int cw = x1 - x0, ch = y1 - y0, cols = Math.min(8, frames.size()), rows = (frames.size() + cols - 1) / cols;
        BufferedImage s = new BufferedImage(cols * (cw + 4), rows * (ch + 4), BufferedImage.TYPE_INT_RGB);
        java.awt.Graphics2D g = s.createGraphics();
        for (int i = 0; i < frames.size(); i++) {
            int cx = (i % cols) * (cw + 4), cy = (i / cols) * (ch + 4);
            g.setColor(failed.contains(i) ? java.awt.Color.RED : java.awt.Color.DARK_GRAY);
            g.fillRect(cx, cy, cw + 4, ch + 4);
            g.drawImage(frames.get(i).getSubimage(x0, y0, cw, ch), cx + 2, cy + 2, null);
        }
        g.dispose();
        try {
            out.getParentFile().mkdirs();
            javax.imageio.ImageIO.write(s, "png", out);
        } catch (java.io.IOException e) {
            throw new java.io.UncheckedIOException(e);
        }
    }

    static void save(BufferedImage img, File out) {
        try {
            out.getParentFile().mkdirs();
            javax.imageio.ImageIO.write(img, "png", out);
        } catch (java.io.IOException e) {
            throw new java.io.UncheckedIOException(e);
        }
    }
}
