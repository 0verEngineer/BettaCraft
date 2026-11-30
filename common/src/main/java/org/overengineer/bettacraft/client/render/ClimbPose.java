package org.overengineer.bettacraft.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.model.geom.ModelPart;

/**
 * M72 point 11: where a model lies when it climbs a face in the world. The renderer turns the animal to the face and tips it up
 * (90 degrees for the lizards, 60 for a scrambling turtle) about its position; this measures, once per model in its rest pose,
 * how far the model then reaches from that pivot towards the face and below it, so that the renderer can put the nearest part
 * (the feet, a turtle's front) on the side of the hitbox, which the server keeps on the face.
 *
 * @param toFace how far the model reaches towards the face from the pivot (blocks at model scale 1; negative: it stays behind)
 * @param below  how far the model reaches below the pivot (blocks at model scale 1)
 */
public record ClimbPose(float toFace, float below) {
    /** How far the nearest part stays off the face (blocks; no flicker against the block face). */
    public static final float INSET = 0.01F;

    /** The reach of the model {@code root} tipped up by {@code tilt} degrees (the transforms of the living entity renderer). */
    public static ClimbPose of(ModelPart root, float tilt) {
        PoseStack ps = new PoseStack();
        // facing south, the face at +z: the renderer's yaw turn, the tilt, then the model space of the living entity renderer
        ps.rotate(Axis.YP.rotationDegrees(180F));
        ps.rotate(Axis.XP.rotationDegrees(tilt));
        ps.scale(-1.0F, -1.0F, 1.0F);
        ps.translate(0.0F, -1.501F, 0.0F);
        Extent ext = new Extent();
        root.render(ps, ext, 0, 0);
        if (ext.empty) return new ClimbPose(0F, 0F);
        return new ClimbPose(ext.maxZ, -ext.minY);
    }

    /** How far the pivot goes towards the face (blocks) for an animal of hitbox width {@code width} drawn at {@code scale}. */
    public float offset(float width, float scale) {
        return width * 0.5F - toFace * scale - INSET;
    }

    /** Collects the extent of the vertices drawn. */
    private static final class Extent implements VertexConsumer {
        boolean empty = true;
        float maxZ = -Float.MAX_VALUE, minY = Float.MAX_VALUE;

        @Override
        public VertexConsumer addVertex(float x, float y, float z) {
            empty = false;
            maxZ = Math.max(maxZ, z);
            minY = Math.min(minY, y);
            return this;
        }

        @Override
        public VertexConsumer setColor(int r, int g, int b, int a) {
            return this;
        }

        @Override
        public VertexConsumer setColor(int argb) {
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

        @Override
        public VertexConsumer setUv3(float u, float v) {
            return this;
        }

        @Override
        public VertexConsumer setLineWidth(float width) {
            return this;
        }
    }
}
