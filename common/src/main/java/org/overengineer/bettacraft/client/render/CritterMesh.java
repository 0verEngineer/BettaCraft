package org.overengineer.bettacraft.client.render;

import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import it.unimi.dsi.fastutil.floats.FloatArrayList;
import javax.annotation.Nullable;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import org.joml.Matrix3f;
import org.joml.Matrix4f;

/**
 * M80.1: a part of a critter model baked once into a flat list of quads ({@link ModelPart#render} into a recording consumer, its own
 * pose at zero, so the quads are in the part's frame with every child's pose applied). Per frame and animal only the part's matrix
 * is worked out; the quads go straight into the buffer: no walk over the parts, no {@code PoseStack} push and pop and no quaternion
 * per part, the same vertices in the same order as vanilla's {@code Cube.compile}.
 * <p>
 * Back faces: the boxes of the critter models are closed, and a box whose six faces show only opaque texels hides its own back
 * faces (they lie behind its front faces). Those quads are left out when they face away from the camera (about half of all
 * vertices), never in the shadow pass of a shader pack (its camera is the sun) and never for a box with a transparent texel on a
 * face (checked once against the texture when baked).
 */
final class CritterMesh {
    /** Floats per quad: the normal (3), then per corner x, y, z, u, v. */
    static final int QUAD = 3 + 4 * 5;
    /** The quads. */
    final float[] quads;
    /** Per quad: its box shows only opaque texels (its back faces may be left out). */
    final boolean[] cullable;

    /** M80.9: whether some quads are {@link #cullable} and whether some are not (the buffers of {@link CritterMeshes} they go into). */
    final boolean hasCullable, hasOpen;

    private CritterMesh(float[] quads, boolean[] cullable) {
        this.quads = quads;
        this.cullable = cullable;
        boolean c = false, o = false;
        for (boolean b : cullable) {
            if (b) c = true;
            else o = true;
        }
        hasCullable = c;
        hasOpen = o;
    }

    int quadCount() {
        return quads.length / QUAD;
    }

    /**
     * Bakes {@code part} with all its children (its own pose and scale at zero for the bake, put back after); {@code texture} the
     * model's texture (null: no back faces left out).
     */
    static CritterMesh bake(ModelPart part, @Nullable NativeImage texture) {
        PartPose was = part.storePose();
        float xs = part.xScale, ys = part.yScale, zs = part.zScale;
        boolean vis = part.visible;
        part.loadPose(PartPose.ZERO);
        part.xScale = part.yScale = part.zScale = 1F;
        part.visible = true;
        Recorder r = new Recorder();
        try {
            part.render(new PoseStack(), r, 0, 0, -1);
        } finally {
            part.loadPose(was);
            part.xScale = xs;
            part.yScale = ys;
            part.zScale = zs;
            part.visible = vis;
        }
        float[] q = r.out.toFloatArray();
        int n = q.length / QUAD;
        boolean[] cull = new boolean[n];
        // vanilla's boxes have six faces each, written one after the other
        if (texture != null && n % 6 == 0) {
            for (int box = 0; box < n / 6; box++) {
                boolean opaque = true;
                for (int f = 0; f < 6 && opaque; f++) opaque = opaque(q, (box * 6 + f) * QUAD, texture);
                for (int f = 0; f < 6; f++) cull[box * 6 + f] = opaque;
            }
        }
        return new CritterMesh(q, cull);
    }

    /** Whether every texel under the quad at {@code o} is opaque. */
    private static boolean opaque(float[] q, int o, NativeImage img) {
        float u0 = Float.MAX_VALUE, v0 = Float.MAX_VALUE, u1 = -Float.MAX_VALUE, v1 = -Float.MAX_VALUE;
        for (int c = 0; c < 4; c++) {
            int p = o + 3 + c * 5;
            u0 = Math.min(u0, q[p + 3]);
            u1 = Math.max(u1, q[p + 3]);
            v0 = Math.min(v0, q[p + 4]);
            v1 = Math.max(v1, q[p + 4]);
        }
        int w = img.getWidth(), h = img.getHeight();
        int x0 = (int) Math.floor(u0 * w + 1e-3), x1 = (int) Math.ceil(u1 * w - 1e-3), y0 = (int) Math.floor(v0 * h + 1e-3), y1 = (int) Math.ceil(v1 * h - 1e-3);
        if (x1 <= x0) x1 = x0 + 1; // a face of no width samples one column
        if (y1 <= y0) y1 = y0 + 1;
        for (int y = Math.max(0, y0); y < Math.min(h, y1); y++)
            for (int x = Math.max(0, x0); x < Math.min(w, x1); x++) {
                if (((img.getPixelRGBA(x, y) >>> 24) & 0xFF) != 0xFF) return false;
            }
        return true;
    }

    /**
     * Writes the quads through {@code m} (positions) and {@code n} (normals) into {@code vc}; {@code cull}: leave out the back faces
     * of the opaque boxes (the positions after {@code m} are relative to the camera).
     */
    void draw(Matrix4f m, Matrix3f n, VertexConsumer vc, int color, int light, int overlay, boolean cull) {
        float[] q = quads;
        float m00 = m.m00(), m01 = m.m01(), m02 = m.m02(), m10 = m.m10(), m11 = m.m11(), m12 = m.m12(), m20 = m.m20(), m21 = m.m21(), m22 = m.m22();
        float m30 = m.m30(), m31 = m.m31(), m32 = m.m32();
        float n00 = n.m00(), n01 = n.m01(), n02 = n.m02(), n10 = n.m10(), n11 = n.m11(), n12 = n.m12(), n20 = n.m20(), n21 = n.m21(), n22 = n.m22();
        int quadsN = q.length / QUAD;
        for (int i = 0, o = 0; i < quadsN; i++, o += QUAD) {
            float ax = q[o], ay = q[o + 1], az = q[o + 2];
            float nx = n00 * ax + n10 * ay + n20 * az, ny = n01 * ax + n11 * ay + n21 * az, nz = n02 * ax + n12 * ay + n22 * az;
            float len = nx * nx + ny * ny + nz * nz;
            if (len > 0) {
                float inv = (float) (1.0 / Math.sqrt(len));
                nx *= inv;
                ny *= inv;
                nz *= inv;
            }
            int p = o + 3;
            float x0 = q[p], y0 = q[p + 1], z0 = q[p + 2];
            float wx = m00 * x0 + m10 * y0 + m20 * z0 + m30, wy = m01 * x0 + m11 * y0 + m21 * z0 + m31, wz = m02 * x0 + m12 * y0 + m22 * z0 + m32;
            // a back face of an opaque box: the camera (the origin) lies behind its plane
            if (cull && cullable[i] && nx * wx + ny * wy + nz * wz > 0) continue;
            vc.addVertex(wx, wy, wz, color, q[p + 3], q[p + 4], overlay, light, nx, ny, nz);
            for (int c = 1; c < 4; c++) {
                int pc = p + c * 5;
                float x = q[pc], y = q[pc + 1], z = q[pc + 2];
                vc.addVertex(m00 * x + m10 * y + m20 * z + m30, m01 * x + m11 * y + m21 * z + m31, m02 * x + m12 * y + m22 * z + m32, color, q[pc + 3], q[pc + 4], overlay, light,
                        nx, ny, nz);
            }
        }
    }

    /**
     * M80.9 (worker thread of {@link CritterMeshes}): writes every quad through the matrices at {@code mat[o]} (4x3 position, then 3x3
     * normal, as {@link #draw} reads them from its {@code Matrix4f} and {@code Matrix3f}): the quads of the closed opaque boxes into
     * {@code culled} (the graphics card leaves out their back faces), the others into {@code open}. {@code lights}: the entity shader's
     * two light directions, baked into the colour (null: the colour as it is, the shader lights it). Returns the vertices written.
     */
    int emit(float[] mat, int o, int color, int light, @Nullable float[] lights, @Nullable VertexConsumer open, @Nullable VertexConsumer culled) {
        float[] q = quads;
        float m00 = mat[o], m01 = mat[o + 1], m02 = mat[o + 2], m10 = mat[o + 3], m11 = mat[o + 4], m12 = mat[o + 5], m20 = mat[o + 6], m21 = mat[o + 7], m22 = mat[o + 8];
        float m30 = mat[o + 9], m31 = mat[o + 10], m32 = mat[o + 11];
        float n00 = mat[o + 12], n01 = mat[o + 13], n02 = mat[o + 14], n10 = mat[o + 15], n11 = mat[o + 16], n12 = mat[o + 17], n20 = mat[o + 18], n21 = mat[o + 19],
                n22 = mat[o + 20];
        int overlay = net.minecraft.client.renderer.texture.OverlayTexture.NO_OVERLAY;
        int quadsN = q.length / QUAD, written = 0;
        for (int i = 0, b = 0; i < quadsN; i++, b += QUAD) {
            VertexConsumer vc = cullable[i] ? culled : open;
            if (vc == null) continue;
            float ax = q[b], ay = q[b + 1], az = q[b + 2];
            float nx = n00 * ax + n10 * ay + n20 * az, ny = n01 * ax + n11 * ay + n21 * az, nz = n02 * ax + n12 * ay + n22 * az;
            float len = nx * nx + ny * ny + nz * nz;
            if (len > 0) {
                float inv = (float) (1.0 / Math.sqrt(len));
                nx *= inv;
                ny *= inv;
                nz *= inv;
            }
            int c = color;
            if (lights != null) {
                // minecraft_mix_light of the entity shader: two lights, power 0.6, ambient 0.4
                float l = Math.min(1F, (Math.max(0F, lights[0] * nx + lights[1] * ny + lights[2] * nz) + Math.max(0F, lights[3] * nx + lights[4] * ny + lights[5] * nz)) * 0.6F + 0.4F);
                c = color & 0xFF000000 | Math.round((color >> 16 & 255) * l) << 16 | Math.round((color >> 8 & 255) * l) << 8 | Math.round((color & 255) * l);
            }
            for (int k = 0; k < 4; k++) {
                int pc = b + 3 + k * 5;
                float x = q[pc], y = q[pc + 1], z = q[pc + 2];
                vc.addVertex(m00 * x + m10 * y + m20 * z + m30, m01 * x + m11 * y + m21 * z + m31, m02 * x + m12 * y + m22 * z + m32, c, q[pc + 3], q[pc + 4], overlay, light,
                        nx, ny, nz);
            }
            written += 4;
        }
        return written;
    }

    /** The matrices of a part in its parent's frame ({@code ModelPart#translateAndRotate}) without a {@code PoseStack}. */
    static void partMatrix(ModelPart p, Matrix4f parent, Matrix3f parentNormal, Matrix4f out, Matrix3f outNormal) {
        out.set(parent).translate(p.x / 16F, p.y / 16F, p.z / 16F);
        outNormal.set(parentNormal);
        if (p.xRot != 0F || p.yRot != 0F || p.zRot != 0F) {
            out.rotateZYX(p.zRot, p.yRot, p.xRot);
            outNormal.rotateZYX(p.zRot, p.yRot, p.xRot);
        }
        if (p.xScale != 1F || p.yScale != 1F || p.zScale != 1F) {
            out.scale(p.xScale, p.yScale, p.zScale);
            // the inverse transpose of a scale (the normals are normalized when drawn)
            outNormal.scale(p.xScale == 0 ? 1F : 1F / p.xScale, p.yScale == 0 ? 1F : 1F / p.yScale, p.zScale == 0 ? 1F : 1F / p.zScale);
        }
    }

    /** Records what {@code Cube.compile} writes: per quad the normal and the corners. */
    private static final class Recorder implements VertexConsumer {
        final FloatArrayList out = new FloatArrayList();
        private int corner;

        @Override
        public void addVertex(float x, float y, float z, int color, float u, float v, int overlay, int light, float nx, float ny, float nz) {
            if (corner == 0) {
                out.add(nx);
                out.add(ny);
                out.add(nz);
            }
            out.add(x);
            out.add(y);
            out.add(z);
            out.add(u);
            out.add(v);
            corner = (corner + 1) & 3;
        }

        @Override
        public VertexConsumer addVertex(float x, float y, float z) {
            throw new UnsupportedOperationException("critter bake: only whole vertices");
        }

        @Override
        public VertexConsumer setColor(int r, int g, int b, int a) {
            return this;
        }

        @Override
        public VertexConsumer setUv(float u, float v) {
            return this;
        }

        @Override
        public VertexConsumer setUv1(int u, int v) {
            return this;
        }

        @Override
        public VertexConsumer setUv2(int u, int v) {
            return this;
        }

        @Override
        public VertexConsumer setNormal(float x, float y, float z) {
            return this;
        }
    }
}
