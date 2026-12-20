package org.overengineer.bettacraft.client.render;

import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.world.phys.AABB;
import org.overengineer.bettacraft.client.interior.IrisCompat;
import org.overengineer.bettacraft.platform.client.RenderLevelStageEvent;

/**
 * M66.5: frustum culling for our block entity renderers that sit in the always-drawn ("global") list: the tank controllers
 * (algae of travelling tanks, floating plants, small animals, nests, clutches, sign) and the cabinets and external filters
 * (hose and water jet). Vanilla and NeoForge test a global block entity against the view; Sodium draws every global block entity
 * in range without that test, so every hose and every tank's small animals of the loaded world were built every frame, also
 * behind the camera (a third of the render thread in the showcase with Sodium). The renderers ask {@link #outside} first.
 * <p>
 * The frustum is the main camera's of the frame, taken at the first render stage before the block entities. In the Iris shadow
 * pass nothing is culled (its view is the sun's). A frustum older than a quarter second (no stage fired, e.g. another renderer
 * replaced the level rendering) culls nothing.
 */
public final class BlockEntityCull {
    private static volatile Frustum frustum;
    private static volatile long takenAt;
    /** Tests: switch the culling off to compare. */
    public static volatile boolean disabledForTest;
    /** M74: level frames drawn (the end of the level stage outside the shadow pass; the smokes divide their counters by it). */
    public static volatile long levelFrames;
    private static volatile long levelFrameAt;
    /** M76: the time between two level frames, smoothed (ns; the window of {@link #firstDrawThisFrame} follows it). */
    private static volatile long frameInterval = 50_000_000L;
    private static final java.util.Map<Object, Long> DRAWN = java.util.Collections.synchronizedMap(new java.util.WeakHashMap<>());
    /** Dev only (M76 smoke): the guard of {@link #firstDrawThisFrame} off, to measure the second draws it saves. */
    public static volatile boolean repeatGuardOffForTest;

    /**
     * M74: whether {@code be} is drawn for the first time in this level frame. On Fabric (vanilla) a block entity whose renderer
     * draws off screen is drawn twice a frame, once with its section and once from the global list (MC-112730; NeoForge fixes it);
     * a translucent jet drawn twice looks thicker and costs twice. M76: every renderer of ours that draws off screen asks it (the
     * filters' hoses and jets, the air hoses, the monitors, the tank controllers). Only while the frame counter runs: it moved
     * within three frame intervals (at least 100 ms, at most 2 s; M76: was a fixed 100 ms, so below 10 frames a second every draw
     * counted as the first again). In Iris' shadow pass every draw counts and nothing is noted (the main pass of the same frame
     * follows it).
     */
    public static boolean firstDrawThisFrame(Object be) {
        if (repeatGuardOffForTest || IrisCompat.renderingShadowPass()) return true;
        long window = Math.max(100_000_000L, Math.min(2_000_000_000L, 3 * frameInterval));
        if (System.nanoTime() - levelFrameAt > window) return true;
        Long last = DRAWN.put(be, levelFrames);
        return last == null || last != levelFrames;
    }

    private BlockEntityCull() {}

    public static void onRenderStage(RenderLevelStageEvent e) {
        RenderLevelStageEvent.Stage s = e.getStage();
        if (s == RenderLevelStageEvent.Stage.AFTER_LEVEL && !IrisCompat.renderingShadowPass()) { // M74 (both loaders fire it once a frame)
            long now = System.nanoTime();
            long since = now - levelFrameAt;
            if (levelFrameAt != 0 && since > 0 && since < 5_000_000_000L) frameInterval = (frameInterval * 7 + since) / 8;
            levelFrames++;
            levelFrameAt = now;
        }
        if (s != RenderLevelStageEvent.Stage.AFTER_SKY && s != RenderLevelStageEvent.Stage.AFTER_SOLID_BLOCKS && s != RenderLevelStageEvent.Stage.AFTER_ENTITIES) return;
        if (e.getFrustum() == null || IrisCompat.renderingShadowPass()) return;
        frustum = e.getFrustum();
        takenAt = System.nanoTime();
    }

    /** Whether {@code box} lies outside the camera's view this frame (false when unsure: then it is drawn). */
    public static boolean outside(AABB box) {
        Frustum f = frustum;
        if (f == null || disabledForTest || box == null || IrisCompat.renderingShadowPass()) return false;
        if (System.nanoTime() - takenAt > 250_000_000L) return false;
        return !f.isVisible(box);
    }

    /**
     * M80.8: the camera's frustum of this frame for a test of many small boxes (the critters of a tank, one by one), or null when
     * nothing may be culled (no fresh frustum, culling off for a test, the Iris shadow pass).
     */
    @javax.annotation.Nullable
    public static Frustum current() {
        Frustum f = frustum;
        if (f == null || disabledForTest || IrisCompat.renderingShadowPass()) return null;
        return System.nanoTime() - takenAt > 250_000_000L ? null : f;
    }

    /** Logout ({@code ClientSetup.onLogout}): no frustum, no frame counter and no draws of the old level. */
    public static void reset() {
        frustum = null;
        takenAt = 0;
        levelFrameAt = 0;
        frameInterval = 50_000_000L;
        DRAWN.clear();
    }
}
