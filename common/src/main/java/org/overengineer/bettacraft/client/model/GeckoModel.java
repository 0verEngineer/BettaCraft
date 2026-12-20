package org.overengineer.bettacraft.client.model;

import org.overengineer.bettacraft.client.render.MobState;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.util.Mth;
import org.overengineer.bettacraft.terrarium.TerrariumAnimalEntity;

/**
 * M31 part c: the model of a gecko ({@code leopard_gecko}, {@code crested_gecko}: body, head, four splayed legs, tail and tail
 * tip). It walks like a lizard: the legs in a diagonal gait while the body and the tail swing from side to side; at rest the
 * tail tip curls slowly. On the glass (the renderer turns it, belly to the wall) the legs reach out wide.
 */
public class GeckoModel extends EntityModel<MobState<TerrariumAnimalEntity>> {
    private final ModelPart body, head, tail, tip, legFr, legFl, legBr, legBl;
    /** M81: the tongue of the geckos (licks an eye), the dorsal fins of the mudskipper (raised when it displays); null without. */
    private final ModelPart tongue, dorsal1, dorsal2;

    public GeckoModel(ModelPart root) {
        super(root);
        ModelPart animal = root.getChild("animal");
        this.body = animal.getChild("body");
        this.head = animal.getChild("head");
        this.tail = animal.getChild("tail");
        this.tip = animal.getChild("tail_tip");
        this.legFr = animal.getChild("leg_fr");
        this.legFl = animal.getChild("leg_fl");
        this.legBr = animal.getChild("leg_br");
        this.legBl = animal.getChild("leg_bl");
        this.tongue = head.hasChild("tongue") ? head.getChild("tongue") : null;
        this.dorsal1 = body.hasChild("dorsal1") ? body.getChild("dorsal1") : null;
        this.dorsal2 = tail.hasChild("dorsal2") ? tail.getChild("dorsal2") : null;
    }

    @Override
    public void setupAnim(MobState<TerrariumAnimalEntity> state) {
        boolean far = state.far; // M70 F1: beyond the animation distance the rest pose
        TerrariumAnimalEntity e = state.entity;
        float limbSwing = state.walkAnimationPos, limbSwingAmount = state.walkAnimationSpeed, ageInTicks = state.ageInTicks, netHeadYaw = state.yRot, headPitch = state.xRot;
        root().getAllParts().forEach(ModelPart::resetPose);
        if (tongue != null) tongue.visible = false; // M81: only out while it licks an eye
        if (far) return; // M70 F1: rest pose beyond the animation distance
        float amount = Math.min(1F, limbSwingAmount * 4F);
        float phase = limbSwing * 2.4F;
        float swing = Mth.sin(phase) * 0.7F * amount;
        legFr.yRot = swing;
        legBl.yRot = swing;
        legFl.yRot = -swing;
        legBr.yRot = -swing;
        legFr.y -= Math.max(0, Mth.sin(phase)) * 0.5F * amount;
        legBl.y -= Math.max(0, Mth.sin(phase)) * 0.5F * amount;
        legFl.y -= Math.max(0, -Mth.sin(phase)) * 0.5F * amount;
        legBr.y -= Math.max(0, -Mth.sin(phase)) * 0.5F * amount;
        // the lateral wave of a lizard: body one way, head and tail the other
        float wave = Mth.cos(phase) * 0.12F * amount;
        body.yRot = wave;
        head.yRot = -wave * 1.2F + Mth.clamp(netHeadYaw, -30F, 30F) * Mth.DEG_TO_RAD * 0.4F;
        float idle = Mth.sin(ageInTicks * 0.04F) * 0.12F;
        tail.yRot = -wave * 1.5F + idle * 0.5F;
        tip.yRot = tail.yRot * 1.6F + idle;
        tip.x += Mth.sin(tail.yRot) * 4.5F;
        // M54: the actions of a lizard while it sits still (eased in and out)
        float look = e.actionWeight(org.overengineer.bettacraft.terrarium.Habits.Action.LOOK, ageInTicks);
        float wag = e.actionWeight(org.overengineer.bettacraft.terrarium.Habits.Action.TAIL, ageInTicks);
        float stretch = e.actionWeight(org.overengineer.bettacraft.terrarium.Habits.Action.STRETCH, ageInTicks);
        if (look > 0) { // turns its head to one side, holds, then the other
            float side = Mth.clamp(Mth.sin(ageInTicks * 0.07F) * 1.8F, -1F, 1F);
            head.yRot += side * 0.55F * look;
            head.xRot -= 0.12F * look;
        }
        if (wag > 0) tip.yRot += Mth.sin(ageInTicks * 0.9F) * 0.7F * wag; // the tail tip waves fast (a hunting gecko)
        if (stretch > 0) { // up on its front legs, head raised
            body.xRot -= 0.14F * stretch;
            head.xRot -= 0.4F * stretch;
            head.y -= 0.7F * stretch;
            legFr.y += 0.4F * stretch;
            legFl.y += 0.4F * stretch;
        }
        // M81: a gecko licks its eye: the head tilts to one side, the tongue comes out and sweeps up over the eye, twice or three
        // times
        float lick = e.actionWeight(org.overengineer.bettacraft.terrarium.Habits.Action.LICK, ageInTicks);
        if (lick > 0) {
            float side = (e.getId() & 1) == 0 ? 1F : -1F;
            head.zRot += 0.25F * side * lick;
            head.yRot += 0.2F * side * lick;
            if (tongue != null && lick > 0.3F) {
                float sweep = Mth.sin(ageInTicks * 0.9F);
                tongue.visible = sweep > -0.3F;
                tongue.zScale = 0.6F + 0.4F * Math.max(0F, sweep);
                tongue.xRot = -0.9F - 0.5F * Math.max(0F, sweep);
                tongue.yRot = 0.7F * side;
                tongue.y -= 0.6F * Math.max(0F, sweep);
            }
        }
        // M81: a mudskipper displays to a rival: the dorsal fins up and spread, the head raised with the mouth wide
        float display = e.actionWeight(org.overengineer.bettacraft.terrarium.Habits.Action.DISPLAY, ageInTicks);
        if (display > 0) {
            if (dorsal1 != null) {
                dorsal1.yScale = 1F + 0.7F * display;
                dorsal1.y -= 0.6F * display;
            }
            if (dorsal2 != null) dorsal2.yScale = 1F + 0.5F * display;
            head.xRot -= 0.3F * display;
            body.xRot -= 0.08F * display;
            body.y -= Math.max(0F, Mth.sin(ageInTicks * 0.5F)) * 0.6F * display;
        }
        if (e.herpPose().wall() != null) {
            // clinging to the glass: legs out wide
            legFr.yRot -= 0.5F;
            legFl.yRot += 0.5F;
            legBr.yRot += 0.5F;
            legBl.yRot -= 0.5F;
            head.xRot = -0.25F;
        }
    }
}
