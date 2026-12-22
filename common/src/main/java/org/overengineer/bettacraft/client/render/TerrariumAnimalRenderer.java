package org.overengineer.bettacraft.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.resources.ResourceLocation;
import org.overengineer.bettacraft.BettaCraft;
import org.overengineer.bettacraft.client.model.TerrariumAnimalModel;
import org.overengineer.bettacraft.terrarium.TerrariumAnimalEntity;

/**
 * M31: renderer of a terrarium animal: its model ({@code TerrariumModelDefinitions}) and texture
 * ({@code textures/entity/terrarium/<model>.png}) drawn at its size ({@code scale}: the 16 px model is one block long at 1).
 */
public class TerrariumAnimalRenderer extends MobRenderer<TerrariumAnimalEntity, TerrariumAnimalModel> {
    private final ResourceLocation texture;
    private final float scale;
    /** M72: how the turtle lies on a step it climbs (its front on the side of the hitbox, its rear on the ground). */
    private final ClimbPose climb;

    /** M83: not drawn while full opaque blocks hide it (in a hidden tank: the tank's test; in a pond or the world: its own box). */
    @Override
    public boolean shouldRender(TerrariumAnimalEntity e, net.minecraft.client.renderer.culling.Frustum frustum, double x, double y, double z) {
        return super.shouldRender(e, frustum, x, y, z) && !OcclusionCull.entityHidden(e);
    }

    public TerrariumAnimalRenderer(EntityRendererProvider.Context ctx, String model, float scale, float shadow) {
        super(ctx, new TerrariumAnimalModel(ctx.bakeLayer(layer(model))), shadow);
        this.texture = BettaCraft.id("textures/entity/terrarium/" + model + ".png");
        this.scale = scale;
        this.climb = ClimbPose.of(ctx.bakeLayer(layer(model)), CLIMB);
    }

    public static ModelLayerLocation layer(String model) {
        return new ModelLayerLocation(BettaCraft.id(model), "main");
    }

    @Override
    public void render(TerrariumAnimalEntity e, float yaw, float partialTick, com.mojang.blaze3d.vertex.PoseStack pose, net.minecraft.client.renderer.MultiBufferSource buffers, int light) {
        AnimationLod.apply(model, e); // M70 F1
        super.render(e, yaw, partialTick, pose, buffers, light);
    }

    @Override
    public ResourceLocation getTextureLocation(TerrariumAnimalEntity e) {
        // M31 part b: the varieties (the slider: red-eared, yellow-bellied) have their own textures
        if (e instanceof org.overengineer.bettacraft.terrarium.HerpEntity t && t.species().varieties().size() > 1) {
            return VARIETIES.computeIfAbsent(t.species().texture(t.variety()), k -> BettaCraft.id("textures/entity/terrarium/" + k + ".png"));
        }
        return texture;
    }

    private static final java.util.Map<String, ResourceLocation> VARIETIES = new java.util.concurrent.ConcurrentHashMap<>();

    /**
     * M62: a turtle climbing a step in the world (wall pose) scrambles up it nose first: turned to the face, its front raised
     * (about 60 degrees), lifted so that its rear stays on the ground. M72: its front on the face (it was drawn a quarter of its
     * length into the stone, the rear far off the face).
     */
    @Override
    protected void setupRotations(TerrariumAnimalEntity e, PoseStack pose, float bob, float bodyRot, float partialTick, float scale) {
        net.minecraft.core.Direction wall = e.inTank() ? null : e.herpPose().wall();
        if (wall == null) {
            super.setupRotations(e, pose, bob, bodyRot, partialTick, scale);
            // M81: a brumating tortoise has dug itself in halfway
            if (e instanceof org.overengineer.bettacraft.terrarium.HerpEntity t && t.isBrumating() && t.species().needs().habitat()
                    == org.overengineer.bettacraft.terrarium.TerrariumNeeds.Habitat.DRY && org.overengineer.bettacraft.terrarium.HerpBehaviour.on()) {
                pose.translate(0, -e.getBbHeight() * 0.45F, 0);
            }
            return;
        }
        float s = this.scale * e.getAgeScale();
        float off = climb.offset(e.getBbWidth(), s);
        pose.translate(wall.getStepX() * off, climb.below() * s, wall.getStepZ() * off);
        super.setupRotations(e, pose, bob, wall.toYRot(), partialTick, scale);
        pose.mulPose(com.mojang.math.Axis.XP.rotationDegrees(CLIMB));
    }

    /** M62: how far a climbing turtle raises its front (degrees). */
    private static final float CLIMB = 60F;

    @Override
    protected void scale(TerrariumAnimalEntity e, PoseStack pose, float partialTick) {
        float s = scale * e.getAgeScale(); // M31 part b: a turtle hatchling grows from its hatch size
        pose.scale(s, s, s);
    }
}
