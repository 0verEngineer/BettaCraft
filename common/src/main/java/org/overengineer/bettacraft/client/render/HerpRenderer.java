package org.overengineer.bettacraft.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Function;
import javax.annotation.Nullable;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.core.Direction;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import org.overengineer.bettacraft.BettaCraft;
import org.overengineer.bettacraft.client.model.FrogModel;
import org.overengineer.bettacraft.client.model.GeckoModel;
import org.overengineer.bettacraft.client.model.SnakeModel;
import org.overengineer.bettacraft.client.model.TadpoleModel;
import org.overengineer.bettacraft.terrarium.HerpEntity;
import org.overengineer.bettacraft.terrarium.HerpSpecies;
import org.overengineer.bettacraft.terrarium.LandWalker;
import org.overengineer.bettacraft.terrarium.TerrariumAnimalEntity;

/**
 * M31 part c: renderer of the amphibians and reptiles: the model of the body plan ({@link FrogModel}, {@link GeckoModel},
 * {@link SnakeModel}; a dart frog tadpole the {@link TadpoleModel}), the texture of the variety, the size of the species and
 * of a young one, and the poses of the walker: <b>clinging to a wall</b> (turned head up with the belly on the glass) and
 * <b>buried</b> (sunk into the ground up to the eyes).
 */
public class HerpRenderer extends MobRenderer<TerrariumAnimalEntity, MobState<TerrariumAnimalEntity>, EntityModel<MobState<TerrariumAnimalEntity>>> {
    private static final Map<String, Identifier> TEXTURES = new ConcurrentHashMap<>();
    private final HerpSpecies species;
    private final EntityModel<MobState<TerrariumAnimalEntity>> main;
    @Nullable
    private final EntityModel<MobState<TerrariumAnimalEntity>> tadpole;
    private final float scale, buryDepth;
    /**
     * M72: the ground line under each snake (render thread; 26.x: the state of a frame is drawn after every animal was
     * extracted, so each snake keeps its own line until its model is set up).
     */
    private final Map<TerrariumAnimalEntity, SnakeProfile> profiles = new java.util.WeakHashMap<>();
    /** M72: how the model lies on a face it climbs in the world (its feet on the side of the hitbox). */
    private final ClimbPose climb;

    /** M83: not drawn while full opaque blocks hide it (in a hidden tank: the tank's test; in a pond or the world: its own box). */
    @Override
    public boolean shouldRender(TerrariumAnimalEntity e, net.minecraft.client.renderer.culling.Frustum frustum, double x, double y, double z) {
        return super.shouldRender(e, frustum, x, y, z) && !OcclusionCull.entityHidden(e);
    }

    public HerpRenderer(EntityRendererProvider.Context ctx, HerpSpecies species, float scale, float shadow, float buryDepth) {
        super(ctx, model(ctx, species), shadow);
        this.species = species;
        this.main = model;
        this.tadpole = species.tadpoles() ? new TadpoleModel(ctx.bakeLayer(TerrariumAnimalRenderer.layer(species.id() + "_tadpole"))) : null;
        this.scale = scale;
        this.buryDepth = buryDepth;
        this.climb = ClimbPose.of(ctx.bakeLayer(TerrariumAnimalRenderer.layer(species.id())), 90F);
        if (species.body() == HerpSpecies.Body.GECKO) addLayer(new ShedLayer(this)); // M81: the old skin while it sheds
    }

    private static EntityModel<MobState<TerrariumAnimalEntity>> model(EntityRendererProvider.Context ctx, HerpSpecies s) {
        ModelPart part = ctx.bakeLayer(TerrariumAnimalRenderer.layer(s.id()));
        Function<ModelPart, EntityModel<MobState<TerrariumAnimalEntity>>> f = switch (s.body()) {
            case FROG -> FrogModel::new;
            case SNAKE -> SnakeModel::new;
            default -> GeckoModel::new;
        };
        return f.apply(part);
    }

    private static boolean tadpole(TerrariumAnimalEntity e) {
        return e instanceof HerpEntity h && h.isTadpole();
    }

    @Override
    public MobState<TerrariumAnimalEntity> createRenderState() {
        return new MobState<>();
    }

    /** M72: the snake's body length in model pixels in front of and behind its position (the head and the tail tip). */
    private static final float AHEAD_PX = 19.5F, BEHIND_PX = 22.5F;

    /**
     * M72: samples the ground under the snake along its heading (the world's blocks, or the interior of its tank from the
     * miniature); true when its body lies on a line that is not flat (a step, an edge, a face it climbs).
     */
    private boolean layOnGround(TerrariumAnimalEntity e, SnakeProfile profile, float partialTick) {
        if (!SnakeProfile.enabled()) return false;
        if (AnimationLod.far(e) || e.isInWater() || e.isPassenger() || e.level() == null) return false;
        Direction wall = e.herpPose().wall();
        float yaw = wall != null ? wall.toYRot() : Mth.rotLerp(partialTick, e.yBodyRotO, e.yBodyRot);
        double x = Mth.lerp(partialTick, e.xo, e.getX()), y = Mth.lerp(partialTick, e.yo, e.getY()), z = Mth.lerp(partialTick, e.zo, e.getZ());
        SnakeProfile.Ground ground;
        if (e.inTank()) {
            org.overengineer.bettacraft.tank.TankData t = org.overengineer.bettacraft.client.interior.ClientGround.tankAt(x, y + 0.01, z);
            if (t == null) return false;
            ground = (gx, gy, gz) -> org.overengineer.bettacraft.client.interior.ClientGround.tankFloorAt(t, gx, gy, gz);
        } else {
            var level = e.level();
            ground = (gx, gy, gz) -> SnakeProfile.worldFloorAt(level, gx, gy, gz);
        }
        float s = scale * e.getAgeScale();
        return profile.build(ground, x, y, z, yaw, s / 16F, AHEAD_PX, BEHIND_PX) && profile.bent();
    }

    /** M72: how far the head reaches in front of the position (model pixels) by body plan. */
    private float frontPx() {
        return switch (species.body()) {
            case GECKO -> 8.6F;
            case FROG -> 7F;
            default -> 8F;
        };
    }

    /**
     * M72: an animal clinging to a face whose top edge is within its front half: {how far its position is below the edge,
     * how far its head reaches} (blocks), else null (the top far above, or no top found: the glass of a tank).
     */
    @Nullable
    private double[] overEdge(TerrariumAnimalEntity e, Direction wall, float partialTick) {
        if (!SnakeProfile.enabled() || e.level() == null || tadpole != null && tadpole(e)) return null;
        double front = frontPx() * scale * e.getAgeScale() / 16.0;
        double x = Mth.lerp(partialTick, e.xo, e.getX()), y = Mth.lerp(partialTick, e.yo, e.getY()), z = Mth.lerp(partialTick, e.zo, e.getZ());
        double in = Math.max(0.25, e.getBbWidth() * 0.5) + 0.1; // past the face (a small frog may hold on further off it)
        double px = x + wall.getStepX() * in, pz = z + wall.getStepZ() * in;
        double g;
        if (e.inTank()) {
            org.overengineer.bettacraft.tank.TankData t = org.overengineer.bettacraft.client.interior.ClientGround.tankAt(x, y + 0.01, z);
            if (t == null) return null;
            g = org.overengineer.bettacraft.client.interior.ClientGround.tankFloorAt(t, px, y + front + 0.05, pz);
        } else {
            g = SnakeProfile.worldFloorAt(e.level(), px, y + front + 0.05, pz);
        }
        if (!Double.isFinite(g) || g < y - 0.02 || g > y + front) return null;
        return new double[] {Math.max(0, g - y), front};
    }

    @Override
    public void extractRenderState(TerrariumAnimalEntity e, MobState<TerrariumAnimalEntity> state, float partialTick) {
        super.extractRenderState(e, state, partialTick);
        state.entity = e;
        state.far = AnimationLod.far(e); // M70 F1
        state.partialTick = partialTick;
        boolean young = tadpole != null && tadpole(e);
        state.model = young ? tadpole : main;
        String name = young ? species.id() + "_tadpole" : species.texture(e instanceof HerpEntity h ? h.variety() : 0);
        state.skin = TEXTURES.computeIfAbsent(name, k -> BettaCraft.id("textures/entity/terrarium/" + k + ".png"));
        // M72: a snake over a step lies on the ground line (SnakeModel reads it from the state)
        state.snakeProfile = null;
        if (state.model instanceof SnakeModel) {
            SnakeProfile profile = profiles.computeIfAbsent(e, k -> new SnakeProfile());
            if (layOnGround(e, profile, partialTick)) state.snakeProfile = profile;
            else if (!SnakeProfile.enabled() || state.far) profiles.remove(e);
        }
    }

    @Override
    @SuppressWarnings("unchecked")
    public void submit(MobState<TerrariumAnimalEntity> state, PoseStack pose, net.minecraft.client.renderer.SubmitNodeCollector collector,
                       net.minecraft.client.renderer.state.level.CameraRenderState camera) {
        model = state.model instanceof EntityModel<?> m ? (EntityModel<MobState<TerrariumAnimalEntity>>) m : main;
        super.submit(state, pose, collector, camera);
    }

    @Override
    public Identifier getTextureLocation(MobState<TerrariumAnimalEntity> state) {
        return state.skin;
    }

    @Override
    protected void scale(MobState<TerrariumAnimalEntity> state, PoseStack pose) {
        float s = scale * state.entity.getAgeScale();
        pose.scale(s, s, s);
    }

    @Override
    protected void setupRotations(MobState<TerrariumAnimalEntity> state, PoseStack pose, float bodyRot, float scale) {
        TerrariumAnimalEntity e = state.entity;
        LandWalker.Pose p = e.herpPose();
        Direction wall = p.wall();
        if (wall != null && state.snakeProfile != null) {
            // M72: a snake on a step lies along the ground line (SnakeModel): only turned to the face, not stood up
            super.setupRotations(state, pose, wall.toYRot(), scale);
            return;
        }
        if (wall != null) {
            // clinging: head towards the wall, then turned nose up, so the belly lies on the glass
            // M62: in the world the animal stands half its width off the face it climbs: the belly onto the face
            // (M72: by the reach of the model, so that its feet lie on the side of the hitbox, which the server keeps on the face)
            if (!e.inTank()) {
                float off = climb.offset(e.getBbWidth(), this.scale * e.getAgeScale()); // the renderer scale (the parameter is the entity scale)
                pose.translate(wall.getStepX() * off, 0, wall.getStepZ() * off);
            }
            // M72: near the top of the face the front would stick up into the air over the edge: the animal tips over the edge
            // instead (turned about the edge, from upright to flat on top as it comes up the last bit)
            float tilt = 0;
            double[] edge = overEdge(e, wall, state.partialTick);
            if (edge != null) {
                double below = edge[0], front = edge[1];
                tilt = (float) Mth.clamp(1 - below / front, 0, 1) * 90F;
                double t = tilt * Mth.DEG_TO_RAD;
                double back = below * Math.sin(t), up = below * (1 - Math.cos(t));
                pose.translate(-wall.getStepX() * back, up, -wall.getStepZ() * back);
            }
            super.setupRotations(state, pose, wall.toYRot(), scale);
            pose.mulPose(Axis.XP.rotationDegrees(90F - tilt));
            return;
        }
        super.setupRotations(state, pose, bodyRot, scale);
        if (p == LandWalker.Pose.BURIED) pose.translate(0, -buryDepth * e.getAgeScale(), 0);
    }
}
