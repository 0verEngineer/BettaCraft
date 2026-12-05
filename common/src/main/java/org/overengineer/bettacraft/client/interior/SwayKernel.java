package org.overengineer.bettacraft.client.interior;

/**
 * M77 (A2): the pose of a plant mesh at a moment: its sway (like kelp, by the height above the root) and the coral motions
 * ({@code ANIM_*}, see {@link PlantMeshRenderer#drawAt}), then {@link PlantClip}. One formula for the meshes inside the tank
 * ({@link PlantMeshRenderer#drawAt}) and for the patched static buffers of the miniature ({@link SwayPatch}).
 * <p>
 * Everything that depends only on the time is worked out once per plant in {@link #begin}: sine and cosine of the sway (P5,
 * M70) and of every coral motion the mesh has; per vertex the phase terms come from {@link PlantMeshRenderer.Layer#pre} and
 * {@link PlantMeshRenderer.Layer#coral} (addition theorem: {@code sin(t + ph) = sin t cos ph + cos t sin ph}), so a vertex
 * costs only multiplications. Before M77 every moving coral vertex called {@code Math.sin} / {@code Math.cos} up to three
 * times (about half the cost of a reef). Not thread safe: one instance per thread (the render thread).
 */
final class SwayKernel {
    /** Amplitude and frequency (per tick) of the motion of each {@code ANIM_*} mode (0 = none, RISE has its own). */
    static final float[] AMP = {0, 0.12F, 0.08F, 0.22F, 0, 0.06F};
    static final float[] FREQ = {0, 0.3F, 0.3F, 0.09F, 0, 0.45F};
    /** Angular speed of the sway per tick (a period of 22.2 ticks). */
    static final double W = 0.045 * Math.PI * 2;

    private PlantMeshRenderer.Mesh m;
    private float time, sway, anim;
    private boolean swaying, animate, polypsMove;
    private float sA, cA, sC, cC;
    private final float[] s1 = new float[6], c1 = new float[6], s2 = new float[6], c2 = new float[6], s3 = new float[6], c3 = new float[6];
    private float sP, cP, sR, cR, sR2, cR2;
    private float lastAx, lastAy, lastAz, lastClosed;
    private final float[] cp = new float[3];
    /** The vertex of the last {@link #vertex} call, relative to the root corner. */
    float x, y, z;

    /**
     * Starts a plant: {@code sway} and {@code anim} scale the sway and the coral motions (0 = at rest). Returns whether
     * anything moves (false: every vertex is its rest position, clipped).
     */
    boolean begin(PlantMeshRenderer.Mesh mesh, float time, float sway, float anim) {
        this.m = mesh;
        this.time = time;
        this.sway = sway;
        this.anim = anim;
        swaying = mesh.swayMax > 0 && sway > 0;
        if (swaying) {
            double a = time * W + mesh.phase, c = time * W * 0.8 + mesh.phase * 1.3;
            sA = (float) Math.sin(a);
            cA = (float) Math.cos(a);
            sC = (float) Math.sin(c);
            cC = (float) Math.cos(c);
        }
        animate = anim > 0 && mesh.coralModes != 0;
        polypsMove = false;
        lastAx = lastAy = lastAz = Float.NaN;
        lastClosed = 0;
        if (animate) {
            int modes = mesh.coralModes;
            for (int md = 1; md < 6; md++) {
                if ((modes & 1 << md) == 0 || AMP[md] == 0) continue;
                float tf = time * FREQ[md];
                float t2 = tf * 0.83F, t3 = tf * 1.3F;
                s1[md] = (float) Math.sin(tf);
                c1[md] = (float) Math.cos(tf);
                s2[md] = (float) Math.sin(t2);
                c2[md] = (float) Math.cos(t2);
                s3[md] = (float) Math.sin(t3);
                c3[md] = (float) Math.cos(t3);
            }
            if ((modes & 1 << PlantMeshRenderer.ANIM_PULSE) != 0) {
                sP = (float) Math.sin(time * 0.06F);
                cP = (float) Math.cos(time * 0.06F);
            }
            if ((modes & 1 << PlantMeshRenderer.ANIM_RISE) != 0) {
                sR = (float) Math.sin(time * 0.025F);
                cR = (float) Math.cos(time * 0.025F);
                sR2 = (float) Math.sin(time * 0.02F);
                cR2 = (float) Math.cos(time * 0.02F);
            }
            polypsMove = (modes & 1 << PlantMeshRenderer.ANIM_POLYP) != 0 && mesh.anyDisturbance(time);
        }
        return swaying || animate;
    }

    /** Vertex {@code vi} of layer {@code l} (quad mode {@code mode}) into {@link #x}, {@link #y}, {@link #z}. */
    void vertex(PlantMeshRenderer.Layer l, int vi, int mode) {
        float[] v = l.v.elements();
        int o = vi * PlantMeshRenderer.STRIDE;
        float x = v[o], y = v[o + 1], z = v[o + 2];
        if (mode != PlantMeshRenderer.ANIM_NONE && animate) {
            float[] cor = l.coral;
            int c = vi * PlantMeshRenderer.CORAL;
            float sph = cor[c], cph = cor[c + 1];
            float wt = v[o + 12] * anim;
            if (mode == PlantMeshRenderer.ANIM_RISE) {
                y += wt * 0.28F * (sR * cph + cR * sph);
                // sin(t + 2 ph): cos 2ph = cos^2 - sin^2, sin 2ph = 2 sin cos
                x += wt * 0.05F * (sR2 * (cph * cph - sph * sph) + cR2 * (2 * sph * cph));
            } else {
                float ax = v[o + 9], ay = v[o + 10], az = v[o + 11];
                float scale = 1;
                if (mode == PlantMeshRenderer.ANIM_POLYP) {
                    if (polypsMove && (ax != lastAx || ay != lastAy || az != lastAz)) {
                        // the vertices of one polyp share its anchor: how far it is closed once per anchor (M66.5)
                        lastAx = ax;
                        lastAy = ay;
                        lastAz = az;
                        lastClosed = m.closed(ax, ay, az, time);
                    }
                    scale = 1 - 0.8F * anim * (polypsMove ? lastClosed : 0);
                } else if (mode == PlantMeshRenderer.ANIM_PULSE) {
                    scale = 1 + 0.12F * wt * (sP * cph + cP * sph);
                }
                if (scale != 1) {
                    x = ax + (x - ax) * scale;
                    y = ay + (y - ay) * scale;
                    z = az + (z - az) * scale;
                }
                float am = wt * AMP[mode];
                if (am != 0) {
                    float s13 = cor[c + 2], c13 = cor[c + 3];
                    x += am * (s1[mode] * cph + c1[mode] * sph);
                    z += am * (c2[mode] * c13 - s2[mode] * s13);
                    y += am * 0.3F * (s3[mode] * cph + c3[mode] * sph);
                }
            }
        }
        if (swaying) {
            // like kelp: the higher, the further the plant swings in the current
            float[] pre = l.pre;
            int p = vi * PlantMeshRenderer.PRE;
            float amp = pre[p] * sway;
            x += amp * (sA * pre[p + 2] + cA * pre[p + 1]);
            z += amp * 0.6F * (cC * pre[p + 4] - sC * pre[p + 3]);
        }
        PlantClip clip = m.clip;
        if (clip != null) {
            // M75: after the sway and the coral motions, so that nothing moves out of the tank either
            cp[0] = x;
            cp[1] = y;
            cp[2] = z;
            clip.apply(cp);
            x = cp[0];
            y = cp[1];
            z = cp[2];
        }
        this.x = x;
        this.y = y;
        this.z = z;
    }
}
