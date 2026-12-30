package org.overengineer.bettacraft.compat.guideme;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.resources.ResourceLocation;

/**
 * M85 (point 7): compiles every page of a guide, so GuideME reports its page errors (the red text at the top of a page: a missing
 * item, an unknown tag, a recipe it cannot find ...) in its log without anybody opening the pages. Used by the handbook smoke on both
 * loaders, in a world and at the title screen (there with GuideME's datapack reload for the recipes). Client side only; callers check
 * that GuideME is loaded.
 */
public final class GuidePageCheck {
    private GuidePageCheck() {}

    /** The ids of the guide's pages (of the current language), sorted; empty without the guide. */
    public static List<ResourceLocation> pages(ResourceLocation guideId) {
        guideme.Guide guide = guideme.Guides.getById(guideId);
        List<ResourceLocation> out = new ArrayList<>();
        if (guide == null) return out;
        for (guideme.compiler.ParsedGuidePage p : guide.getPages()) out.add(p.getId());
        out.sort(java.util.Comparator.comparing(ResourceLocation::toString));
        return out;
    }

    /** Compiles every page once (their errors go to GuideME's log); returns how many pages were compiled. */
    public static int compileAll(ResourceLocation guideId) {
        guideme.Guide guide = guideme.Guides.getById(guideId);
        if (guide == null) return 0;
        int n = 0;
        for (ResourceLocation id : pages(guideId)) {
            if (guide.getPage(id) != null) n++;
        }
        return n;
    }

    /** Outside a world: the recipes of the data packs for the recipe blocks of the pages (as GuideME's show-on-startup does). */
    public static boolean loadRecipesOutsideWorld() {
        try {
            guideme.internal.GuideOnStartup.runDatapackReload();
            return true;
        } catch (LinkageError | RuntimeException e) {
            org.slf4j.LoggerFactory.getLogger("bettacraft/guide").warn("GuideME's datapack reload is not available: {}", e.toString());
            return false;
        }
    }

    /** Opens the guide at a page on the client (also outside a world). */
    public static void open(ResourceLocation guideId, ResourceLocation page) {
        guideme.Guide guide = guideme.Guides.getById(guideId);
        if (guide == null) return;
        net.minecraft.client.Minecraft.getInstance().setScreen(guideme.internal.screen.GuideScreen.openNew(guide, guideme.PageAnchor.page(page)));
    }
}
