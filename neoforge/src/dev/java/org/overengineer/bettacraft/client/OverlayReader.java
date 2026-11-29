package org.overengineer.bettacraft.client;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FormattedText;

/**
 * M69.5, development only: reads what the installed overlay mod (Jade, WTHIT or The One Probe) shows right now, out of the mod's own
 * tooltip model (by reflection: no compile dependency, the same code on NeoForge and Fabric). Every line is one string; the bars and
 * gauges of the mod are lines starting with {@code [BAR]} / {@code [FLUID]} / {@code [TANK]} (the overlay smoke flags them on our blocks).
 */
final class OverlayReader {
    /** What the reader saw: the lines (empty when the overlay shows nothing) or an error. */
    record Read(List<String> lines, String error) {}

    private OverlayReader() {}

    static Read read(String mod) {
        try {
            return new Read(switch (mod) {
                case "jade" -> jade();
                case "wthit" -> wthit();
                case "top" -> top();
                default -> List.of();
            }, null);
        } catch (Throwable t) {
            return new Read(List.of(), t.toString());
        }
    }

    private static Object field(Object o, Class<?> c, String name) throws ReflectiveOperationException {
        for (Class<?> k = c; k != null; k = k.getSuperclass()) {
            try {
                Field f = k.getDeclaredField(name);
                f.setAccessible(true);
                return f.get(o);
            } catch (NoSuchFieldException ignored) {
            }
        }
        throw new NoSuchFieldException(c.getName() + "." + name);
    }

    private static String text(Object t) {
        String s = t instanceof Component c ? c.getString() : t instanceof FormattedText f ? f.getString() : String.valueOf(t);
        return s.replaceAll("§.", "").replaceAll("\\{=.=\\}", ""); // WTHIT's legacy colour codes, TOP's style markers
    }

    // ------------------------------------------------------------------ Jade: WailaTickHandler.rootElement (BoxElement) -> Tooltip.lines

    private static List<String> jade() throws ReflectiveOperationException {
        Class<?> h = Class.forName("snownee.jade.overlay.WailaTickHandler");
        // 1.21.11 (Jade 21): the handler is JadeClient.tickHandler(), the root a BoxElementImpl, a line's elements in elements()
        Object handler = Class.forName("snownee.jade.JadeClient").getMethod("tickHandler").invoke(null);
        Object root = h.getField("rootElement").get(handler);
        List<String> out = new ArrayList<>();
        if (root != null) jadeBox(root, "", out);
        // 1.21.11: what is drawn comes from the box's renderables, laid out from the lines only when the box is marked dirty; a bar
        // taken out of the lines but still drawn (stale layout) counts as drawn
        if (root != null && out.stream().noneMatch(l -> l.contains("[BAR]") || l.contains("[FLUID]"))) {
            try {
                for (Object r : (List<?>) field(root, root.getClass(), "renderables")) {
                    String n = r.getClass().getSimpleName();
                    if (n.contains("Progress") || n.contains("Fluid")) {
                        out.add("[BAR] drawn but not in the lines: " + message(r));
                        break;
                    }
                }
            } catch (ReflectiveOperationException ignored) {
            }
        }
        return out;
    }

    private static void jadeBox(Object box, String indent, List<String> out) throws ReflectiveOperationException {
        Object tooltip = field(box, box.getClass(), "tooltip");
        List<?> lines = (List<?>) field(tooltip, tooltip.getClass(), "lines");
        for (Object line : lines) {
            Method sorted = line.getClass().getMethod("elements");
            sorted.setAccessible(true);
            StringBuilder sb = new StringBuilder();
            for (Object e : (List<?>) sorted.invoke(line)) {
                String n = e.getClass().getSimpleName();
                if (n.startsWith("BoxElement")) {
                    if (!sb.isEmpty()) {
                        out.add(indent + sb);
                        sb.setLength(0);
                    }
                    jadeBox(e, indent + "  ", out);
                    continue;
                }
                String part;
                if (n.startsWith("TextElement") || n.startsWith("SpecialTextElement")) part = text(field(e, e.getClass(), "text"));
                else if (n.contains("Progress")) part = "[BAR] " + message(e);
                else if (n.contains("Fluid")) part = "[FLUID] " + message(e);
                else if (n.contains("Spacer") || n.contains("Sprite") || n.contains("ItemStack") || n.contains("HorizontalLine")) continue;
                else part = "[" + n + "] " + message(e);
                if (!sb.isEmpty()) sb.append(' ');
                sb.append(part);
            }
            if (!sb.isEmpty()) out.add(indent + sb);
        }
    }

    private static String message(Object e) {
        try {
            Object m = e.getClass().getMethod("getMessage").invoke(e);
            return m == null ? "" : m.toString();
        } catch (ReflectiveOperationException ex) {
            return "";
        }
    }

    // ------------------------------------------------------------------ WTHIT: TooltipRenderer.TOOLTIP (lines of components)

    private static List<String> wthit() throws ReflectiveOperationException {
        Class<?> r = Class.forName("mcp.mobius.waila.gui.hud.TooltipRenderer");
        List<String> out = new ArrayList<>();
        for (Object line : (List<?>) field(null, r, "TOOLTIP")) {
            StringBuilder sb = new StringBuilder();
            for (Object c : (List<?>) field(line, line.getClass(), "components")) {
                String part = wthitComponent(c);
                if (part.isEmpty()) continue;
                if (!sb.isEmpty()) sb.append(' ');
                sb.append(part);
            }
            if (!sb.isEmpty()) out.add(sb.toString());
        }
        return out;
    }

    private static String wthitComponent(Object c) throws ReflectiveOperationException {
        String n = c.getClass().getSimpleName();
        return switch (n) {
            case "WrappedComponent" -> text(field(c, c.getClass(), "component"));
            case "PairComponent" -> wthitComponent(field(c, c.getClass(), "key")) + ": " + wthitComponent(field(c, c.getClass(), "value"));
            case "BarComponent", "ProgressBarComponent", "SpriteBarComponent" -> "[BAR] " + barText(c);
            case "ItemComponent", "SpacingComponent", "EmptyComponent", "SpriteComponent", "TextureComponent", "ColorComponent" -> "";
            default -> n.contains("Fluid") ? "[FLUID] " + n : "[" + n + "]";
        };
    }

    private static String barText(Object c) {
        try {
            return text(field(c, c.getClass(), "text"));
        } catch (ReflectiveOperationException e) {
            return "";
        }
    }

    // ------------------------------------------------------------------ The One Probe: OverlayRenderer.lastPair (ProbeInfo elements)

    private static List<String> top() throws ReflectiveOperationException {
        Class<?> r = Class.forName("mcjty.theoneprobe.rendering.OverlayRenderer");
        Object pair = field(null, r, "lastPair");
        List<String> out = new ArrayList<>();
        if (pair == null) return out;
        Object info = pair.getClass().getMethod("getRight").invoke(pair);
        if (info != null) topPanel(info, out);
        return out;
    }

    /** A vertical panel: one line per child; a horizontal one: its children in one line. */
    private static void topPanel(Object panel, List<String> out) throws ReflectiveOperationException {
        boolean horizontal = panel.getClass().getSimpleName().contains("Horizontal");
        List<?> children = (List<?>) panel.getClass().getMethod("getElements").invoke(panel);
        if (horizontal) {
            List<String> parts = new ArrayList<>();
            for (Object c : children) {
                if (isPanel(c)) {
                    List<String> sub = new ArrayList<>();
                    topPanel(c, sub);
                    parts.add(String.join(" | ", sub));
                } else {
                    String s = topElement(c);
                    if (!s.isEmpty()) parts.add(s);
                }
            }
            String joined = String.join(" ", parts).trim();
            if (!joined.isEmpty()) {
                // a header: the icon and the names (title | mod name) as separate lines
                for (String l : joined.split(" \\| ")) if (!l.isBlank()) out.add(l.trim());
            }
            return;
        }
        for (Object c : children) {
            if (isPanel(c)) topPanel(c, out);
            else {
                String s = topElement(c);
                if (!s.isEmpty()) out.add(s);
            }
        }
    }

    private static boolean isPanel(Object c) {
        for (Class<?> k = c.getClass(); k != null; k = k.getSuperclass()) if (k.getSimpleName().equals("AbstractElementPanel")) return true;
        return false;
    }

    private static String topElement(Object c) throws ReflectiveOperationException {
        String n = c.getClass().getSimpleName();
        if (n.equals("ElementText")) return text(field(c, c.getClass(), "text"));
        if (n.equals("ElementItemLabel")) return ((net.minecraft.world.item.ItemStack) field(c, c.getClass(), "itemStack")).getHoverName().getString();
        if (n.contains("Progress")) return "[BAR]";
        if (n.contains("Tank")) return "[TANK]";
        if (n.contains("Fluid")) return "[FLUID]";
        return "";
    }
}
