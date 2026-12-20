package org.overengineer.bettacraft.client;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import net.minecraft.core.Direction;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;
import org.overengineer.bettacraft.client.render.AnimationLod;
import org.overengineer.bettacraft.client.render.FlowRenderer;
import org.overengineer.bettacraft.equipment.FilterFlow;

/** M70: distance levels of the animal animation (F1, D2) and the cached filter hose (D3). */
class AnimationLodTest {
    @Test
    void animationDistanceIsInclusive() {
        assertFalse(AnimationLod.far(48 * 48, 48));
        assertTrue(AnimationLod.far(48.1 * 48.1, 48));
        assertFalse(AnimationLod.far(0, 8));
    }

    @Test
    void critterHiddenBeyondTheRenderDistance() {
        // M80.8: render.critterRenderDistance (default 48): not drawn at all beyond it, 0 = no limit
        assertFalse(AnimationLod.critterHidden(48 * 48, 48));
        assertTrue(AnimationLod.critterHidden(48.1 * 48.1, 48));
        assertFalse(AnimationLod.critterHidden(1000 * 1000, 0));
        assertFalse(AnimationLod.critterHidden(0, 1));
    }

    @Test
    void critterLevels() {
        // M80.1: render.critterDetailDistance (default 12): legs at rest beyond it, the body alone beyond twice it, 0 = always full
        assertEquals(0, AnimationLod.critterLevel(0, 12));
        assertEquals(0, AnimationLod.critterLevel(12 * 12, 12));
        assertEquals(1, AnimationLod.critterLevel(12.1 * 12.1, 12));
        assertEquals(1, AnimationLod.critterLevel(24 * 24, 12));
        assertEquals(2, AnimationLod.critterLevel(24.1 * 24.1, 12));
        assertEquals(0, AnimationLod.critterLevel(500 * 500, 0));
        assertEquals(1, AnimationLod.critterLevel(5 * 5, 4));
    }

    @Test
    void hoseMeshIsStableAndSizedBySegments() {
        FilterFlow.Path p = new FilterFlow.Path(new Vec3(1, 1, 1), new Vec3(1, 3, 1), new Vec3(2, 3, 1), new Vec3(2, 2, 1), Direction.EAST, 2.5, true);
        Vec3 origin = new Vec3(0, 0, 0);
        // 4 boxes (3 segments + nozzle) of 6 faces of 4 vertices
        assertEquals(4 * 24, FlowRenderer.hoseMesh(p, origin, null).vertexCount());
        assertEquals(6 * 24, FlowRenderer.hoseMesh(p, origin, new Vec3(0.5, 0.75, 1)).vertexCount());
        // the cache key: an equal path is an equal key, a moved nozzle is not
        FilterFlow.Path same = new FilterFlow.Path(p.bottom(), p.top(), p.inside(), p.nozzle(), p.inward(), p.surfaceY(), true);
        assertEquals(p, same);
        assertFalse(p.equals(new FilterFlow.Path(p.bottom(), p.top(), p.inside(), p.nozzle(), p.inward(), 2.0, true)));
    }
}
