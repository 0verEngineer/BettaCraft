package org.overengineer.bettacraft.client.render;

import java.lang.reflect.Proxy;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.overengineer.bettacraft.registry.ModBlockEntities;
import org.overengineer.bettacraft.tank.TankBlockEntity;

/**
 * M70 (D1): only the controller of a tank draws (the whole tank: sign, critters, floating plants, travelling copies). Since
 * Minecraft 1.21.11 the renderer cannot say so per block entity ({@code shouldRenderOffScreen()} has none), so every block of
 * every tank landed in the lists the game walks every frame: the level's always-extracted list ({@link TankSignRenderer#syncGlobal}),
 * the section lists of vanilla ({@code SectionCompilerMixin}) and of Sodium (its render predicate, registered here by
 * reflection, no compile dependency). A change of the controller rebuilds the section (TankBlockEntity).
 */
public final class TankRenderFilter {
    private static boolean sodiumDone;

    private TankRenderFilter() {}

    /** Whether the block entity belongs into the lists of drawn block entities (everything but a tank's other blocks). */
    public static boolean draws(BlockEntity be) {
        return !(be instanceof TankBlockEntity t) || t.isController();
    }

    /** Once, when the registries are ready (first client tick): Sodium's predicate for the tank block entity type. */
    public static void registerSodium() {
        if (sodiumDone) return;
        sodiumDone = true;
        if (!org.overengineer.bettacraft.platform.Platform.get().isModLoaded("sodium")) return;
        try {
            Class<?> handler = Class.forName("net.caffeinemc.mods.sodium.api.blockentity.BlockEntityRenderHandler");
            Class<?> predicate = Class.forName("net.caffeinemc.mods.sodium.api.blockentity.BlockEntityRenderPredicate");
            Object instance = handler.getMethod("instance").invoke(null);
            Object p = Proxy.newProxyInstance(TankRenderFilter.class.getClassLoader(), new Class<?>[] {predicate}, (proxy, m, args) -> switch (m.getName()) {
                case "shouldRender" -> draws((BlockEntity) args[2]);
                case "hashCode" -> System.identityHashCode(proxy);
                case "equals" -> proxy == args[0];
                case "toString" -> "Bettacraft tank controllers only";
                default -> null;
            });
            handler.getMethod("addRenderPredicate", net.minecraft.world.level.block.entity.BlockEntityType.class, predicate)
                    .invoke(instance, ModBlockEntities.TANK.get(), p);
        } catch (Throwable t) {
            org.overengineer.bettacraft.debug.LogArea.RENDER.warnThrottled("sodium_predicate", "Sodium's block entity predicate could not be registered: {}", t.toString());
        }
    }
}
