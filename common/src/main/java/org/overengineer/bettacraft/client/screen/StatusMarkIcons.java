package org.overengineer.bettacraft.client.screen;

import java.util.ArrayList;
import java.util.List;
import java.util.function.IntUnaryOperator;
import javax.annotation.Nullable;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import org.overengineer.bettacraft.BettaCraft;
import org.overengineer.bettacraft.tank.menu.StatusMarks;

/**
 * M82.1: the status marks behind the names of the animal lists (tank menu: animals and small animals; pond menu): one 7 x 7
 * sprite per mark ({@code textures/gui/sprites/status/*.png} from {@code tools/assetgen/status_marks.py}), the tooltip names the
 * mark (and for a kind of small animals how many of them have it).
 */
public final class StatusMarkIcons {
    public static final int SIZE = 7, STEP = 8;
    private static final Identifier[] SPRITES = new Identifier[StatusMarks.ALL.length];

    static {
        for (int i = 0; i < SPRITES.length; i++) SPRITES[i] = BettaCraft.id("status/" + StatusMarks.KEYS[i]);
    }

    /** Dev smoke test only: a mark drawn at (x, y) of the screen (scaled GUI pixels). */
    public record Drawn(String key, int x, int y) {}

    /** Dev smoke test only: every mark drawn since the last {@link #resetDrawn}, in drawing order. */
    public static final List<Drawn> DRAWN = new ArrayList<>();
    /** Dev smoke test only: whether {@link #DRAWN} is filled. */
    public static boolean recordForTest;

    private StatusMarkIcons() {}

    public static void resetDrawn() {
        DRAWN.clear();
    }

    /** Called by the menus at the start of every frame: {@link #DRAWN} holds the marks of the last frame only. */
    public static void beginFrame() {
        if (recordForTest) DRAWN.clear();
    }

    /** The width the marks take (0 without marks), with a gap of one pixel before them. */
    public static int width(int marks) {
        int n = Integer.bitCount(marks & 0xF);
        return n == 0 ? 0 : 1 + n * STEP;
    }

    /**
     * Draws the marks from {@code x} (the end of the name) at the text line {@code y} and returns the tooltip of the mark under the
     * mouse, or null.
     *
     * @param count for a kind of small animals: how many of them have a mark (null for one animal)
     * @param total the animals of the kind
     */
    @Nullable
    public static List<Component> draw(GuiGraphicsExtractor g, int marks, int x, int y, int mx, int my, @Nullable IntUnaryOperator count, int total) {
        if ((marks & 0xF) == 0) return null;
        List<Component> tip = null;
        int ix = x + 1;
        for (int i = 0; i < StatusMarks.ALL.length; i++) {
            int m = StatusMarks.ALL[i];
            if ((marks & m) == 0) continue;
            g.blitSprite(net.minecraft.client.renderer.RenderPipelines.GUI_TEXTURED, SPRITES[i], ix, y, SIZE, SIZE);
            if (recordForTest && DRAWN.size() < 256) {
                org.joml.Vector2f at = g.pose().transformPosition(ix, y, new org.joml.Vector2f());
                DRAWN.add(new Drawn(StatusMarks.KEYS[i], Math.round(at.x), Math.round(at.y)));
            }
            if (mx >= ix && mx < ix + SIZE && my >= y - 1 && my < y + SIZE + 1) tip = tooltip(m, count, total);
            ix += STEP;
        }
        return tip;
    }

    /** The tooltip of one mark: its name (with the count for a kind) and what it means. */
    public static List<Component> tooltip(int mark, @Nullable IntUnaryOperator count, int total) {
        String key = "gui.bettacraft.mark." + StatusMarks.key(mark);
        List<Component> out = new ArrayList<>();
        Component name = Component.translatable(key);
        out.add(count == null ? name : Component.translatable("gui.bettacraft.mark.count", name, count.applyAsInt(mark), total));
        out.add(Component.translatable(key + ".desc").withStyle(ChatFormatting.GRAY));
        return out;
    }

    /** A name cut with "..." to {@code room} pixels (at least the first letter). */
    public static String cut(Font font, String full, int room) {
        if (font.width(full) <= room) return full;
        return font.plainSubstrByWidth(full, Math.max(0, room - font.width("..."))) + "...";
    }
}
