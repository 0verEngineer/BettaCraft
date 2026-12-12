package org.overengineer.bettacraft.food;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

/** M79.6: the candle-like places of the culture jars on a block, and the click that picks one. */
class CultureJarsLayoutTest {
    @Test
    void everyJarStandsOnTheBlockAndApartFromTheOthers() {
        for (int n = 1; n <= CultureJarsLayout.MAX; n++) {
            for (int i = 0; i < n; i++) {
                double[] c = CultureJarsLayout.center(n, i);
                assertTrue(c[0] - CultureJarsLayout.RADIUS >= 0 && c[0] + CultureJarsLayout.RADIUS <= 16, "x of jar " + i + " of " + n);
                assertTrue(c[1] - CultureJarsLayout.RADIUS >= 0 && c[1] + CultureJarsLayout.RADIUS <= 16, "z of jar " + i + " of " + n);
                for (int j = 0; j < i; j++) {
                    double[] d = CultureJarsLayout.center(n, j);
                    boolean apart = Math.abs(c[0] - d[0]) >= 2 * CultureJarsLayout.RADIUS || Math.abs(c[1] - d[1]) >= 2 * CultureJarsLayout.RADIUS;
                    assertTrue(apart, "jars " + j + " and " + i + " of " + n + " overlap");
                }
            }
        }
    }

    @Test
    void aClickOnAJarPicksThatJar() {
        for (int n = 1; n <= CultureJarsLayout.MAX; n++)
            for (int i = 0; i < n; i++) {
                double[] c = CultureJarsLayout.center(n, i);
                assertEquals(i, CultureJarsLayout.pick(n, c[0], c[1]), "the centre of jar " + i + " of " + n);
                assertEquals(i, CultureJarsLayout.pick(n, c[0] + 1, c[1] - 1), "near jar " + i + " of " + n);
            }
        assertEquals(0, CultureJarsLayout.pick(1, 0, 0), "one jar: any click takes it");
        assertEquals(3, CultureJarsLayout.pick(4, 15, 15), "the corner of the back right jar");
    }
}
