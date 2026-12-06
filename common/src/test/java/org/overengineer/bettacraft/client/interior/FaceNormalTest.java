package org.overengineer.bettacraft.client.interior;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

/** M77: the face normal the near leaves under a shader pack get, as Iris computes and packs it ((p2 - p0) x (p3 - p1), 127 per unit). */
class FaceNormalTest {
    private static int pack(int x, int y, int z) {
        return (x & 255) | (y & 255) << 8 | (z & 255) << 16;
    }

    @Test
    void quadInTheGroundPlane() {
        // counter-clockwise seen from above: up
        assertEquals(pack(0, 127, 0), MiniaturePlants.faceNormal(0, 0, 0, 0, 0, 1, 1, 0, 1, 1, 0, 0));
        // the other way round: down
        assertEquals(pack(0, -127, 0), MiniaturePlants.faceNormal(0, 0, 0, 1, 0, 0, 1, 0, 1, 0, 0, 1));
    }

    @Test
    void scaleDoesNotMatterAndDegenerateQuadsAreLeftAlone() {
        assertEquals(MiniaturePlants.faceNormal(0, 0, 0, 0, 0, 1, 1, 0, 1, 1, 0, 0), MiniaturePlants.faceNormal(0, 0, 0, 0, 0, 16, 16, 0, 16, 16, 0, 0));
        assertEquals(pack(0, 0, 127), MiniaturePlants.faceNormal(0, 0, 0, 1, 0, 0, 1, 1, 0, 0, 1, 0));
        assertEquals(Integer.MIN_VALUE, MiniaturePlants.faceNormal(1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1));
    }
}
