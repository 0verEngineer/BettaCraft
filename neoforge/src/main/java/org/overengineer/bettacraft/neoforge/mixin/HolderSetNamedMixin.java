package org.overengineer.bettacraft.neoforge.mixin;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import net.minecraft.core.HolderSet;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Mutable;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * M72: NeoForge patches {@code HolderSet.Named} with a plain {@code ArrayList} of invalidation listeners, filled by
 * {@code addInvalidationListener} whenever a composite holder set ({@code neoforge:and} / {@code neoforge:or} /
 * {@code neoforge:not}) over a tag is decoded. Since 26.1 the registries are decoded in parallel
 * ({@code ParallelMapTransform}) and every decode of the same tag gets the same shared {@code Named}, so two biome
 * modifiers naming one tag (ours: {@code #c:is_cave} in several modifiers) add to that list at once and the start fails
 * now and then ("Failed to parse bettacraft:wild_land_plants", {@code ArrayIndexOutOfBoundsException} in
 * {@code ArrayList.add}). The list is made a {@link CopyOnWriteArrayList} right after construction: adding is
 * thread-safe and the rebind loop iterates a snapshot. Not needed on 1.21.x, whose registries load on one thread.
 */
@Mixin(HolderSet.Named.class)
public abstract class HolderSetNamedMixin {
    @Shadow(remap = false)
    @Final
    @Mutable
    private List<Runnable> invalidationCallbacks;

    @Inject(method = "<init>", at = @At("RETURN"))
    private void bettacraft$threadSafeInvalidationListeners(CallbackInfo ci) {
        this.invalidationCallbacks = new CopyOnWriteArrayList<>(this.invalidationCallbacks);
    }
}
