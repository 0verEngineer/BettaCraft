package org.overengineer.bettacraft.gametest;

import org.overengineer.bettacraft.gametest.framework.GameTest;
import org.overengineer.bettacraft.gametest.framework.GameTestFailure;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.TicketType;
import net.minecraft.world.level.ChunkPos;
import org.overengineer.bettacraft.gametest.framework.GameTestHolder;
import org.overengineer.bettacraft.gametest.framework.PrefixGameTestTemplate;
import org.overengineer.bettacraft.BettaCraft;

/**
 * M75: Minecraft 1.21.1 hung for good in "Saving worlds" when it stopped while chunks were loading: a chunk holder that waited
 * in the unload queue was taken back into use (a ticket came back for it, e.g. the next column of a background encoding of a
 * miniature) and a chunk generation around it claimed it; its old unload task then found it "not ready for saving" and queued
 * itself again at once, and the stop loop ({@code processUnloads(() -> true)}) ran that queue until it was empty: forever, on
 * the server thread the generation needed to finish. On 1.21.1 an inject of {@code ChunkMapMixin} into {@code scheduleUnload} drops
 * such an outdated unload task (the holder is no longer waiting to unload; when it drops again a new one is scheduled); this
 * branch's {@code ChunkMapMixin} has no such inject (M76, B8/K4), see the 1.21.11 paragraph below.
 *
 * <p>The test makes exactly that state: chunk A is loaded by a ticket, the ticket goes and one unload step (with no time left,
 * as on a busy server) puts its holders into the unload queue without running their tasks; then a ticket for the neighbour B
 * (never generated) takes them back and B's generation claims them. The next unload step gets a time check that counts its
 * calls: with the old behaviour the outdated tasks queue themselves again and again until the count runs out.
 *
 * <p>1.21.11: vanilla's {@code ChunkMap#scheduleUnload} already compares the holder's save future and waits for the new one (no
 * mixin here); the test checks that the same state does not spin on this version either. Tickets by {@code addTicketWithRadius}
 * with a ticket type of the test's own (loading, no timeout, not saved).
 */
@GameTestHolder(BettaCraft.MOD_ID)
@PrefixGameTestTemplate(false)
public final class StopHangGameTests {
    private StopHangGameTests() {}

    private static final TicketType TICKET = new TicketType(TicketType.NO_TIMEOUT, TicketType.FLAG_LOADING);
    /** Calls of the time check before the unload step counts as hanging (a normal step needs a few hundred). */
    private static final int LIMIT = 200_000;

    @GameTest(template = "empty_32x10x32", batch = "bettacraft_m75_stop_hang", timeoutTicks = 20000)
    public static void anOutdatedChunkUnloadDoesNotSpin(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        ChunkPos origin = new ChunkPos(h.absolutePos(net.minecraft.core.BlockPos.ZERO));
        ChunkPos a = new ChunkPos(origin.x, origin.z + 300); // 4800 blocks away: never loaded by another test
        ChunkPos b = new ChunkPos(a.x + 1, a.z);
        var source = level.getChunkSource();
        source.addTicketWithRadius(TICKET, a, 0);
        await(h, System.nanoTime(), () -> source.getChunkNow(a.x, a.z) != null, () -> {
            source.removeTicketWithRadius(TICKET, a, 0);
            source.tick(() -> false, false); // A's holders drop: into the unload queue, their tasks not run yet
            source.addTicketWithRadius(TICKET, b, 0);
            source.tick(() -> false, false); // they are taken back, B's generation claims them
            int[] calls = {0};
            source.tick(() -> ++calls[0] < LIMIT, false); // the unload queue with time left (as in the stop loop)
            source.removeTicketWithRadius(TICKET, b, 0);
            if (calls[0] >= LIMIT) throw new GameTestFailure("the unload queue spun: " + calls[0] + " time checks in one unload step");
            h.succeed();
        });
    }

    private static void await(GameTestHelper h, long start, java.util.function.BooleanSupplier done, Runnable then) {
        if (done.getAsBoolean()) {
            then.run();
            return;
        }
        if (System.nanoTime() - start > 120_000_000_000L) throw new GameTestFailure("the far chunk did not load in 120 s");
        h.runAfterDelay(1, () -> await(h, start, done, then));
    }
}
