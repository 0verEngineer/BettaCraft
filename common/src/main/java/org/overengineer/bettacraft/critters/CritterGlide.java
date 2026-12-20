package org.overengineer.bettacraft.critters;

/**
 * Client: the clock and the length of the glide of a tank's small animals between two care steps. The server moves them once per
 * care step (every 20 ticks) and sends the new spots; the client glides them there. It used to glide over 20 ticks of the client's
 * game time: on a server that runs slower than 20 ticks a second (a busy modpack server) the steps come in further apart than that,
 * so every animal stood still at the end of each glide until the next step came (a stop and go about once a second), and the
 * client's game time, set back to the server's with every time update, made them jump back a little too.
 * <p>
 * Now the glide runs on real time ({@link #now}) and lasts as long as the care steps of this tank came apart lately (the shortest
 * of the last three gaps, a tenth longer so that the next step comes in before the animals arrive: they walk on without a stop; a
 * step left out because nothing moved does not count). One per tank on the client.
 */
public final class CritterGlide {
    /** The glide at 20 ticks a second (ms). */
    public static final double DEFAULT_MS = 1000;
    /** Gaps outside this range are not care steps one after the other (an extra update, a pause, a step left out). */
    static final double MIN_GAP_MS = 400, MAX_GAP_MS = 4000;
    static final int KEPT = 3;
    /** The glide is this much longer than the gap between the steps. */
    static final double SLACK = 1.1;

    private final double[] gaps = new double[KEPT];
    private int count, next;
    private long lastMs = Long.MIN_VALUE;

    /** The glide clock (real time, ms; also while the game's ticks lag behind). */
    public static long now() {
        return net.minecraft.Util.getMillis();
    }

    /** An update of the animals came in at {@code ms} ({@link #now}): remembers the gap to the last one. */
    public void update(long ms) {
        if (lastMs != Long.MIN_VALUE) {
            double gap = ms - lastMs;
            if (gap >= MIN_GAP_MS && gap <= MAX_GAP_MS) {
                gaps[next] = gap;
                next = (next + 1) % KEPT;
                if (count < KEPT) count++;
            }
        }
        lastMs = ms;
    }

    /** How long a glide lasts now (ms). */
    public double duration() {
        if (count == 0) return DEFAULT_MS * SLACK;
        double min = Double.MAX_VALUE;
        for (int i = 0; i < count; i++) min = Math.min(min, gaps[i]);
        return Math.max(DEFAULT_MS, min) * SLACK;
    }
}
