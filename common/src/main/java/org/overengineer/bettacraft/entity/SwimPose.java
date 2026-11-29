package org.overengineer.bettacraft.entity;

import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;

/**
 * M21.5: the smoothed swimming pose of a fish on the client (the renderer used to take the raw movement of the last
 * tick: the pitch jumped in and out above a speed threshold, the tail beat jumped whenever the speed changed because its
 * frequency multiplied the whole age, and the body followed the synced yaw in 1.4° steps). Updated once per client tick,
 * interpolated with the partial tick when drawing:
 * <ul>
 *   <li>{@code swim} 0..1 - how fast the fish swims, eased;</li>
 *   <li>{@code phase} - the tail beat / body wave, advanced by a speed-dependent frequency (no jumps);</li>
 *   <li>{@code pitch} - nose up/down in degrees, eased towards the direction of movement, fading out smoothly at low speed;</li>
 *   <li>{@code glass} 0..1 - how far a pleco or otocinclus is turned upright onto the glass;</li>
 *   <li>{@code yaw} - the body yaw eased towards the entity's (synced) yaw;</li>
 *   <li>M72 {@code roll} 0..90 - lying on its side: only on land (on the ground out of the water, until it is back in the
 *   water); a fish that leaps out of the water stays upright in the air and points along its path.</li>
 * </ul>
 * M72: with the length of the fish the beat follows its speed like a real fish's (about one beat per 0.6 body lengths it
 * swims, and slower at rest for a big body): a koi (1.6 blocks) beat four times a second and got 0.1 body lengths per beat.
 */
public final class SwimPose {
    private float swimO, swim, phaseO, phase, pitchO, pitch, glassO, glass, yawO, yaw, rollO, roll;
    /** M72: out of the water and has touched the ground since it left the water (lies on its side). */
    private boolean landed;
    /** M72: a beat per this many body lengths swum (the cap of the beat of a big fish). */
    public static final float STRIDE = 0.6F;
    /** Eased movement (the synced positions arrive in uneven steps). */
    private double svy, sh;
    private boolean started;

    /**
     * One client tick.
     *
     * @param freqSlow  phase per tick at rest
     * @param freqFast  extra phase per tick at full speed
     * @param maxPitch  largest pitch in degrees (0 = never tilts)
     * @param onGlass   the fish is (to be) upright on the glass
     */
    public void tick(Entity e, float freqSlow, float freqFast, float maxPitch, boolean onGlass) {
        tick(e, freqSlow, freqFast, maxPitch, onGlass, 0F);
    }

    /**
     * M72: as above for a fish {@code length} blocks long (0: no cap): the beat is at most one per {@link #STRIDE} body lengths
     * it swims (never below its beat at rest), and the beat at rest is slower for a fish longer than 0.3 blocks.
     */
    public void tick(Entity e, float freqSlow, float freqFast, float maxPitch, boolean onGlass, float length) {
        double vx = e.getX() - e.xo, vy = e.getY() - e.yo, vz = e.getZ() - e.zo;
        double h = Math.sqrt(vx * vx + vz * vz);
        if (!started) {
            started = true;
            yaw = yawO = e.getYRot();
            glass = glassO = onGlass ? 1 : 0;
            phase = phaseO = e.getId() * 1.7F;
        }
        swimO = swim;
        phaseO = phase;
        pitchO = pitch;
        glassO = glass;
        yawO = yaw;
        rollO = roll;
        svy += (vy - svy) * 0.25;
        sh += (h - sh) * 0.25;
        float wantSwim = (float) Mth.clamp(sh / 0.03, 0, 1);
        swim += (wantSwim - swim) * 0.2F;
        if (length > 0.3F) {
            // M72: a big fish: a calmer beat at rest, and no faster than its speed needs
            float rest = freqSlow * Mth.sqrt(0.3F / length);
            float bySpeed = (float) (Mth.TWO_PI / 20.0 * (sh * 20.0) / (STRIDE * length));
            phase += Math.min(rest + freqFast * swim, Math.max(rest, bySpeed));
        } else {
            phase += freqSlow + freqFast * swim;
        }
        // keep the numbers small (sin is periodic; both old and new phase move together)
        if (phase > 1000F * Mth.TWO_PI) {
            phase -= 1000F * Mth.TWO_PI;
            phaseO -= 1000F * Mth.TWO_PI;
        }
        float wantPitch = 0;
        if (maxPitch > 0 && e.isInWater() && !onGlass) {
            float raw = (float) Math.toDegrees(Math.atan2(svy, Math.max(sh, 0.015)));
            // fades in with the speed instead of a hard threshold
            float weight = (float) Mth.clamp((sh + Math.abs(svy) - 0.002) / 0.012, 0, 1);
            wantPitch = Mth.clamp(raw, -maxPitch, maxPitch) * weight * weight * (3 - 2 * weight);
        }
        // M72: out of the water: on its side once it touched the ground, upright and along its path while it flies
        boolean out = !e.isInWater();
        if (!out) landed = false;
        else if (e.onGround()) landed = true;
        boolean flying = out && !landed;
        if (flying) wantPitch = (float) Mth.clamp(Math.toDegrees(Math.atan2(vy, Math.max(h, 0.02))), -60, 60);
        roll += Mth.clamp(((out && landed ? 90F : 0F) - roll) * 0.4F, -20F, 20F);
        // eased, and at most 4 degrees a tick (in the air quicker: it turns with its path)
        pitch += flying ? Mth.clamp((wantPitch - pitch) * 0.5F, -15F, 15F) : Mth.clamp((wantPitch - pitch) * 0.15F, -4F, 4F);
        glass = Mth.approach(glass, onGlass ? 1F : 0F, 0.08F);
        yaw += Mth.wrapDegrees(e.getYRot() - yaw) * 0.35F;
    }

    public float swim(float pt) {
        return Mth.lerp(pt, swimO, swim);
    }

    public float phase(float pt) {
        return Mth.lerp(pt, phaseO, phase);
    }

    public float pitch(float pt) {
        return Mth.lerp(pt, pitchO, pitch);
    }

    /** 0..1, eased (smoothstep) for the upright turn. */
    public float glass(float pt) {
        float g = Mth.lerp(pt, glassO, glass);
        return g * g * (3 - 2 * g);
    }

    /** M72: how far it lies on its side (degrees, 0 upright .. 90 on land). */
    public float roll(float pt) {
        return Mth.lerp(pt, rollO, roll);
    }

    public float glassRaw() {
        return glass;
    }

    /** The smoothed body yaw (set as yBodyRot, the renderer interpolates yBodyRotO..yBodyRot). */
    public float yaw() {
        return yaw;
    }
}
