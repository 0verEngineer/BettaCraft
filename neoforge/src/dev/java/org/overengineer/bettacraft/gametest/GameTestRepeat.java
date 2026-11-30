package org.overengineer.bettacraft.gametest;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import net.minecraft.gametest.framework.TestFunction;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * M63: {@code -Pgametestrepeat=<n>} (both loaders): every test that runs (after {@code -Pgametests}) n times, the copies
 * named {@code <test>_r<i>}. For hunting flaky tests: one run gives n tries.
 * <p>
 * M72: copy i of every test goes into its own batch {@code <batch>_r<i>}, so the run holds each batch n times with the
 * neighbours it has in the normal suite. The copies used to sit side by side in the original batch: a test that changes
 * the config (its own batch, saves the old value and restores it at the end) then ran next to its copies, which saved the
 * value the first copy had already changed, and the batch left the switch changed for every later batch (Fabric
 * {@code movementgametests} 49 of 100 failed). Batches run one after another on both loaders, so config batches stay alone.
 */
public final class GameTestRepeat {
    private static final Logger LOGGER = LoggerFactory.getLogger("bettacraft/gametest");

    private GameTestRepeat() {}

    public static void repeat(Collection<TestFunction> tests, int n) {
        if (n <= 1) return;
        List<TestFunction> copies = new ArrayList<>();
        for (TestFunction t : tests) {
            for (int i = 2; i <= n; i++) copies.add(copy(t, i));
        }
        tests.addAll(copies);
        LOGGER.info("[gametest] -Pgametestrepeat={}: {} tests, each batch {} times", n, tests.size(), n);
    }

    /** Copy {@code i} of a test: name {@code <test>_r<i>}, batch {@code <batch>_r<i>}. */
    static TestFunction copy(TestFunction t, int i) {
        return new TestFunction(t.batchName() + "_r" + i, t.testName() + "_r" + i, t.structureName(), t.rotation(), t.maxTicks(), t.setupTicks(),
                t.required(), t.manualOnly(), t.maxAttempts(), t.requiredSuccesses(), t.skyAccess(), t.function());
    }
}
