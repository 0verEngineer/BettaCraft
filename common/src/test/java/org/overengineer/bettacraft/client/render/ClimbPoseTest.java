package org.overengineer.bettacraft.client.render;

import static org.junit.jupiter.api.Assertions.assertTrue;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import java.util.Locale;
import net.minecraft.client.model.geom.ModelPart;
import org.junit.jupiter.api.Test;
import org.overengineer.bettacraft.client.model.TerrariumModelDefinitions;

/**
 * M72 point 11: every animal that climbs a face in the world is drawn on it: with the hitbox's side on the face (the server keeps it
 * there, {@code ClimbGameTests}) the nearest part of the model (feet, a turtle's front) lies {@link ClimbPose#INSET} off the face,
 * nothing goes into the stone, a lizard's belly lies within a few hundredths of a block of it, and a scrambling turtle's rear stays
 * on the ground. The transforms are those of the renderers (turned to the face, tipped up, model space, renderer scale).
 */
class ClimbPoseTest {
    /** A climber: its model, hitbox width and renderer scale (ClientSetup / ModEntities), and how far it is tipped up. */
    record Climber(String model, float width, float scale, float tilt) {}

    static final Climber[] CLIMBERS = {new Climber("musk_turtle", 0.5F, 0.8F, 60F), new Climber("slider_turtle", 0.78F, 0.9F, 60F),
            new Climber("hermann_tortoise", 0.62F, 0.85F, 60F), new Climber("reeves_turtle", 0.58F, 0.85F, 60F),
            new Climber("leopard_gecko", 0.36F, 0.52F, 90F), new Climber("crested_gecko", 0.32F, 0.52F, 90F),
            new Climber("mudskipper", 0.28F, 0.42F, 90F), new Climber("corn_snake", 0.5F, 0.88F, 90F)};

    private static final class Extent implements VertexConsumer {
        float maxZ = -Float.MAX_VALUE, minY = Float.MAX_VALUE;

        @Override
        public VertexConsumer addVertex(float x, float y, float z) {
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

    /** The model drawn on a face to the south as the renderer does it, positions relative to the animal's position (blocks). */
    private static Extent drawn(ModelPart root, Climber c, ClimbPose pose, float ageScale) {
        float s = c.scale() * ageScale, w = c.width() * ageScale;
        PoseStack ps = new PoseStack();
        float off = pose.offset(w, s);
        ps.translate(0, c.tilt() < 90F ? pose.below() * s : 0F, off);
        ps.rotate(Axis.YP.rotationDegrees(180F));
        ps.rotate(Axis.XP.rotationDegrees(c.tilt()));
        ps.scale(-1, -1, 1);
        ps.scale(s, s, s);
        ps.translate(0, -1.501F, 0);
        Extent e = new Extent();
        root.render(ps, e, 0, 0);
        return e;
    }

    @Test
    void climbersLieOnTheFace() {
        for (Climber c : CLIMBERS) {
            ModelPart root = TerrariumModelDefinitions.create(c.model()).bakeRoot();
            ClimbPose pose = ClimbPose.of(root, c.tilt());
            for (float age : new float[] {1F, 0.4F}) {
                float face = c.width() * age * 0.5F;
                Extent all = drawn(root, c, pose, age);
                String n = String.format(Locale.ROOT, "%s (age scale %.1f): nearest part %.3f off the face", c.model(), age, face - all.maxZ);
                assertTrue(Math.abs(face - all.maxZ - ClimbPose.INSET) < 1e-3, n);
                if (c.tilt() < 90F) {
                    assertTrue(Math.abs(all.minY) < 1e-3, n + ", rear on the ground: " + all.minY);
                    continue;
                }
                // a lizard: the body without its legs lies close to the face too (the belly, not only the feet)
                ModelPart animal = root.getChild("animal");
                for (String l : new String[] {"leg_fr", "leg_fl", "leg_br", "leg_bl"}) if (animal.hasChild(l)) animal.getChild(l).visible = false;
                Extent body = drawn(root, c, pose, age);
                for (String l : new String[] {"leg_fr", "leg_fl", "leg_br", "leg_bl"}) if (animal.hasChild(l)) animal.getChild(l).visible = true;
                assertTrue(face - body.maxZ < 0.06, n + ", belly " + (face - body.maxZ) + " off the face");
            }
        }
    }
}
