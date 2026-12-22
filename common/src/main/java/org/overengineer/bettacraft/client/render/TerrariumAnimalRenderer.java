package org.overengineer.bettacraft.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.resources.Identifier;
import org.overengineer.bettacraft.BettaCraft;
import org.overengineer.bettacraft.client.model.TerrariumAnimalModel;
import org.overengineer.bettacraft.terrarium.TerrariumAnimalEntity;

/**
 * M31: renderer of a terrarium animal: its model ({@code TerrariumModelDefinitions}) and texture
 * ({@code textures/entity/terrarium/<model>.png}) drawn at its size ({@code scale}: the 16 px model is one block long at 1).
 */
public class TerrariumAnimalRenderer extends MobRenderer<TerrariumAnimalEntity, MobState<TerrariumAnimalEntity>, TerrariumAnimalModel> {
    private final Identifier texture;
    private final float scale;
    /** M72: how the turtle lies on a step it climbs (its front on the side of the hitbox, its rear on the ground). */
    private final ClimbPose climb;

    /** M83: not drawn while full opaque blocks hide it (in a hidden tank: the tank's test; in a pond or the world: its own box). */
    @Override
    public boolean shouldRender(TerrariumAnimalEntity e, net.minecraft.client.renderer.culling.Frustum frustum, double x, double y, double z, float partialTick) {
        return super.shouldRender(e, frustum, x, y, z, partialTick) && !OcclusionCull.entityHidden(e);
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
    public MobState<TerrariumAnimalEntity> createRenderState() {
        return new MobState<>();
    }

    @Override
    public void extractRenderState(TerrariumAnimalEntity e, MobState<TerrariumAnimalEntity> state, float partialTick) {
        super.extractRenderState(e, state, partialTick);
        state.entity = e;
        state.far = AnimationLod.far(e); // M70 F1
        state.partialTick = partialTick;
        state.skin = texture(e);
    }

    private Identifier texture(TerrariumAnimalEntity e) {
        // M31 part b: the varieties (the slider: red-eared, yellow-bellied) have their own textures
        if (e instanceof org.overengineer.bettacraft.terrarium.HerpEntity t && t.species().varieties().size() > 1) {
            return VARIETIES.computeIfAbsent(t.species().texture(t.variety()), k -> BettaCraft.id("textures/entity/terrarium/" + k + ".png"));
        }
        return texture;
    }

    @Override
    public Identifier getTextureLocation(MobState<TerrariumAnimalEntity> state) {
        return state.skin != null ? state.skin : texture;
    }

    private static final java.util.Map<String, Identifier> VARIETIES = new java.util.concurrent.ConcurrentHashMap<>();

    /**
     * M62: a turtle climbing a step in the world (wall pose) scrambles up it nose first: turned to the face, its front raised
     * (about 60 degrees), lifted so that its rear stays on the ground. M72: its front on the face (it was drawn a quarter of its
     * length into the stone, the rear far off the face).
     */
    @Override
    protected void setupRotations(MobState<TerrariumAnimalEntity> state, PoseStack pose, float bodyRot, float scale) {
        TerrariumAnimalEntity e = state.entity;
        net.minecraft.core.Direction wall = e == null || e.inTank() ? null : e.herpPose().wall();
        if (wall == null) {
            super.setupRotations(state, pose, bodyRot, scale);
            // M81: a brumating tortoise has dug itself in halfway
            if (state.entity instanceof org.overengineer.bettacraft.terrarium.HerpEntity t && t.isBrumating() && t.species().needs().habitat()
                    == org.overengineer.bettacraft.terrarium.TerrariumNeeds.Habitat.DRY && org.overengineer.bettacraft.terrarium.HerpBehaviour.on()) {
                pose.translate(0, -t.getBbHeight() * 0.45F, 0);
            }
            return;
        }
        float s = this.scale * e.getAgeScale();
        float off = climb.offset(e.getBbWidth(), s);
        pose.translate(wall.getStepX() * off, climb.below() * s, wall.getStepZ() * off);
        super.setupRotations(state, pose, wall.toYRot(), scale);
        pose.rotate(com.mojang.math.Axis.XP.rotationDegrees(CLIMB));
    }

    /** M62: how far a climbing turtle raises its front (degrees). */
    private static final float CLIMB = 60F;

    @Override
    protected void scale(MobState<TerrariumAnimalEntity> state, PoseStack pose) {
        float s = scale * state.entity.getAgeScale(); // M31 part b: a turtle hatchling grows from its hatch size
        pose.scale(s, s, s);
    }
}
