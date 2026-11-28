package org.overengineer.bettacraft.client.model;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.lang.reflect.Modifier;
import java.util.Set;
import java.util.TreeSet;
import net.minecraft.core.Direction;
import org.junit.jupiter.api.Test;
import org.overengineer.bettacraft.platform.model.ModelKey;
import org.overengineer.bettacraft.plumbing.PipeBundleBlock;
import org.overengineer.bettacraft.plumbing.PipeRing;
import org.overengineer.bettacraft.plumbing.PipeSlots;

/**
 * M69.5: a side closed with the pipe wrench shows only a small stub: short, narrow (clearly thinner than the pipe), sitting on the
 * pipe's core (or the bundle's manifold) and inside the block, no big plate. The quads need the texture atlas, so this guards the
 * boxes they are made from and the structure of the models.
 */
class PipeClosedSideTest {
    private static final float CORE = PipeQuads.B - PipeQuads.A;

    @Test
    void theStubOfASinglePipeIsASmallNubOnTheCore() {
        for (Direction d : Direction.values()) {
            float[] b = PipeQuads.stubBox(d);
            int a = d.getAxis().ordinal();
            for (int i = 0; i < 3; i++) {
                assertTrue(b[i] >= 0 && b[i + 3] <= 16 && b[i] < b[i + 3], d + " inside the block");
                if (i == a) continue;
                assertTrue(b[i + 3] - b[i] <= CORE * 0.6F, d + " is clearly thinner than the pipe");
                assertTrue(b[i] >= PipeQuads.A && b[i + 3] <= PipeQuads.B, d + " sits within the core's cross-section");
            }
            float len = b[a + 3] - b[a];
            assertTrue(len <= 2F, d + " is short");
            // it starts at the core's face and goes out, nothing reaches into or beyond the pipe
            assertTrue(d.getAxisDirection() == Direction.AxisDirection.POSITIVE ? b[a] == PipeQuads.B : b[a + 3] == PipeQuads.A, d + " on the core");
        }
    }

    @Test
    void theStubsOfABundleAreSmallAndNeverTouch() {
        float[][][] boxes = new float[PipeSlots.COUNT][6][];
        for (int l = 0; l < PipeSlots.COUNT; l++) for (Direction d : Direction.values()) {
            float[] b = PipeBundleBlock.arm(l, d, PipeQuads.STUB / 2, PipeQuads.STUB_LEN, false);
            boxes[l][d.ordinal()] = b;
            for (int i = 0; i < 3; i++) {
                assertTrue(b[i] >= 0 && b[i + 3] <= 16 && b[i] < b[i + 3], l + " " + d + " inside the block");
                if (i != d.getAxis().ordinal()) assertTrue(b[i + 3] - b[i] < 2 * PipeBundleBlock.ARM, l + " " + d + " thinner than an arm");
                else assertTrue(b[i + 3] - b[i] <= 2.5F, l + " " + d + " short");
            }
        }
        for (int l = 0; l < PipeSlots.COUNT; l++) for (int m = l + 1; m < PipeSlots.COUNT; m++)
            for (Direction d : Direction.values()) for (Direction e : Direction.values()) {
                float[] a = boxes[l][d.ordinal()], c = boxes[m][e.ordinal()];
                boolean overlap = true;
                for (int i = 0; i < 3; i++) overlap &= a[i] < c[i + 3] && c[i] < a[i + 3];
                assertFalse(overlap, l + " " + d + " stub touches " + m + " " + e);
            }
    }

    @Test
    void modelsAddOnlyTheStubs() {
        Set<String> keys = new TreeSet<>();
        for (Class<?> c : new Class<?>[]{PipeModel.class, PipeBundleModel.class})
            for (var f : c.getDeclaredFields()) if (f.getType() == ModelKey.class) keys.add(c.getSimpleName() + "." + f.getName());
        assertEquals(Set.of("PipeModel.CAPS", "PipeBundleModel.CAPS", "PipeBundleModel.CENTRED"), keys);
        Set<String> made = new TreeSet<>();
        for (var m : PipeQuads.class.getDeclaredMethods())
            if (Modifier.isPublic(m.getModifiers()) && java.util.List.class.isAssignableFrom(m.getReturnType())) made.add(m.getName());
        assertEquals(Set.of("bundleArm", "pipeCap", "bundleCap"), made, "PipeQuads makes something besides arms and stubs");
        assertTrue(PipeSlots.joined(PipeSlots.of(true, PipeSlots.bit(Direction.NORTH), PipeSlots.bit(Direction.UP), PipeRing.NONE), Direction.NORTH));
    }
}
