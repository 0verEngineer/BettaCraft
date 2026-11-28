package org.overengineer.bettacraft.client.model;

/** M70 F1: a model whose animation the renderer switches off beyond {@code render.animationDistance} (rest pose). */
public interface FarPose {
    void setFar(boolean far);
}
