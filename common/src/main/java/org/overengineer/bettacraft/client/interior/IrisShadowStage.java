package org.overengineer.bettacraft.client.interior;

import com.mojang.blaze3d.vertex.PoseStack;
import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.culling.Frustum;
import org.joml.Matrix4f;
import org.overengineer.bettacraft.platform.client.ClientEvents;
import org.overengineer.bettacraft.platform.client.RenderLevelStageEvent;

/**
 * M72: our render stage of the Iris shadow pass. On 1.21.1 Iris draws the shadow terrain through the level renderer's
 * {@code renderSectionLayer}, which fires {@code AFTER_CUTOUT_BLOCKS} with the shadow matrices, and the miniature plants cast
 * their shadows there ({@link PlantMeshRenderer}). Since 1.21.9 Iris draws the shadow terrain by itself and fires none of
 * the loaders' stages, so {@code IrisShadowPassMixin} calls {@link #fire} from Iris' shadow renderer (before its block
 * entities, the shadow framebuffer bound and the model-view stack at identity, like for the entities there): the same stage
 * with the shadow model-view, projection and culling frustum, read from Iris' {@code ShadowRenderer} statics (by method
 * handles, no compile dependency).
 */
public final class IrisShadowStage {
    private static final MethodHandle MODELVIEW, PROJECTION, FRUSTUM;
    /** Shadow passes that reached our stage (smoke tests). */
    public static int fired;
    /** Render-thread time of the last shadow pass's stage (tour counters, frame time checks). */
    public static volatile long lastNanos;

    static {
        MethodHandle mv = null, proj = null, frustum = null;
        try {
            Class<?> c = Class.forName("net.irisshaders.iris.shadows.ShadowRenderer");
            MethodHandles.Lookup l = MethodHandles.publicLookup();
            mv = l.findStaticGetter(c, "MODELVIEW", Matrix4f.class);
            proj = l.findStaticGetter(c, "PROJECTION", Matrix4f.class);
            frustum = l.findStaticGetter(c, "FRUSTUM", Frustum.class);
        } catch (Throwable t) {
            MiniatureRenderer.LOGGER.warn("Iris' shadow renderer could not be bound; the miniatures cast no shadows", t);
            mv = null;
        }
        MODELVIEW = mv;
        PROJECTION = proj;
        FRUSTUM = frustum;
    }

    private IrisShadowStage() {}

    /** Called by the mixin inside Iris' shadow pass. */
    public static void fire() {
        if (MODELVIEW == null) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || !IrisCompat.renderingShadowPass()) return;
        Matrix4f mv, proj;
        Frustum frustum;
        try {
            mv = (Matrix4f) MODELVIEW.invokeExact();
            proj = (Matrix4f) PROJECTION.invokeExact();
            frustum = (Frustum) FRUSTUM.invokeExact();
        } catch (Throwable t) {
            return;
        }
        if (mv == null) return;
        fired++;
        long t0 = System.nanoTime();
        ClientEvents.fireRenderLevel(new RenderLevelStageEvent(RenderLevelStageEvent.Stage.AFTER_CUTOUT_BLOCKS, mc.levelRenderer, new PoseStack(),
                new Matrix4f(mv), proj != null ? new Matrix4f(proj) : new Matrix4f(), 0, mc.getDeltaTracker(), mc.gameRenderer.getMainCamera(),
                frustum != null ? frustum : org.overengineer.bettacraft.platform.client.RenderFrame.frustum()));
        lastNanos = System.nanoTime() - t0;
    }
}
