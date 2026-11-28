package org.overengineer.bettacraft.mixin.client;

import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.ViewArea;
import net.minecraft.client.renderer.chunk.SectionRenderDispatcher;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/**
 * M70 (M2): the sections vanilla's world renderer draws this frame (reached by its occlusion graph and in the frustum), for
 * the occlusion test of the tank miniatures ({@code client.interior.MiniatureOcclusion}); unused while Sodium renders the world.
 */
@Mixin(LevelRenderer.class)
public interface LevelRendererAccessor {
    @Accessor("visibleSections")
    ObjectArrayList<SectionRenderDispatcher.RenderSection> bettacraft$visibleSections();

    @Accessor("viewArea")
    ViewArea bettacraft$viewArea();
}
