package org.overengineer.bettacraft.compat.info;

import java.util.function.Predicate;

/**
 * M21: which block/entity overlay mod shows our lines (config {@code compat.overlayProvider}). With two overlay mods in
 * one pack (e.g. Jade and The One Probe) both used to show the tank, one box next to the other. {@link Choice#AUTO}
 * hands our lines only to the first installed overlay in the order Jade, WTHIT, The One Probe; {@link Choice#ALL}
 * keeps the old behaviour.
 */
public final class OverlayProvider {
    public enum Choice { AUTO, JADE, TOP, WTHIT, ALL }

    public enum Overlay {
        JADE("jade"), WTHIT("wthit"), TOP("theoneprobe");

        public final String modId;

        Overlay(String modId) {
            this.modId = modId;
        }
    }

    /** M69.5: the overlays that drew our tank lines since the start (the overlay smoke checks that each one does). */
    private static final java.util.Set<Overlay> USED = java.util.concurrent.ConcurrentHashMap.newKeySet();

    private OverlayProvider() {}

    /** M69.5: {@code overlay} drew our lines of a tank. */
    public static void used(Overlay overlay) {
        USED.add(overlay);
    }

    /** M69.5: the overlays that drew our tank lines (smoke tests). */
    public static java.util.Set<Overlay> used() {
        return java.util.Set.copyOf(USED);
    }

    /** Pure selection (unit tested): whether {@code overlay} shows our lines for the given choice and installed mods. */
    public static boolean shows(Choice choice, Overlay overlay, Predicate<String> loaded) {
        if (!loaded.test(overlay.modId)) return false;
        return switch (choice) {
            case ALL -> true;
            case JADE -> overlay == Overlay.JADE;
            case TOP -> overlay == Overlay.TOP;
            case WTHIT -> overlay == Overlay.WTHIT;
            case AUTO -> {
                for (Overlay o : Overlay.values()) {
                    if (loaded.test(o.modId)) yield o == overlay;
                }
                yield false;
            }
        };
    }

    /** Whether {@code overlay} shows our lines in this game (config + installed mods). */
    public static boolean shows(Overlay overlay) {
        if (!org.overengineer.bettacraft.config.Features.enabled(org.overengineer.bettacraft.config.Feature.COMPAT_OVERLAYS)) return false; // M33 part b
        Choice c = org.overengineer.bettacraft.config.CommonConfig.getOr(org.overengineer.bettacraft.config.CommonConfig.OVERLAY_PROVIDER, Choice.AUTO);
        return shows(c, overlay, id -> org.overengineer.bettacraft.platform.Platform.get().isModLoaded(id));
    }
}
