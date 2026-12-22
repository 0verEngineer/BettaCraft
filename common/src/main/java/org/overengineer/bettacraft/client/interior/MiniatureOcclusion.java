package org.overengineer.bettacraft.client.interior;

import it.unimi.dsi.fastutil.objects.ReferenceOpenHashSet;
import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.ViewArea;
import net.minecraft.client.renderer.chunk.SectionRenderDispatcher;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.overengineer.bettacraft.mixin.client.LevelRendererAccessor;
import org.overengineer.bettacraft.mixin.client.ViewAreaInvoker;

/**
 * M70 (M2): a tank miniature is left out when the world renderer does not draw any chunk section of its tank this frame
 * (behind walls, under ground: the occlusion culling of the world). Glass does not hide anything, so in an open room
 * nothing changes; in a base with walls the tanks of other rooms cost nothing.
 * <ul>
 *     <li>Sodium (by reflection, no compile dependency): {@code SodiumWorldRenderer.instanceNullable().isBoxVisible(...)},
 *     which asks Sodium's section graph of this frame.</li>
 *     <li>Vanilla: the sections of {@code LevelRenderer.visibleSections} (the occlusion graph's sections in the frustum),
 *     as a set made at most once per frame, when a tank asks.</li>
 * </ul>
 * Only the main pass asks (never the Iris shadow pass: a hidden tank may still cast a shadow into view), and never for a
 * tank the camera is in or for a travelling tank (drawn at its contraption's pose by its own path).
 * {@link #disabledForTest} switches it off.
 */
public final class MiniatureOcclusion {
    private static final MethodHandle SODIUM_INSTANCE, SODIUM_BOX;
    private static final ReferenceOpenHashSet<SectionRenderDispatcher.RenderSection> VISIBLE = new ReferenceOpenHashSet<>();
    private static long visibleFrame = -1;
    private static long frame;
    private static boolean vanillaBroken;
    public static volatile boolean disabledForTest;

    static {
        MethodHandle inst = null, box = null;
        if (org.overengineer.bettacraft.platform.Platform.get().isModLoaded("sodium") || org.overengineer.bettacraft.platform.Platform.get().isModLoaded("embeddium")) {
            for (String name : new String[] {"net.caffeinemc.mods.sodium.client.render.SodiumWorldRenderer",
                    "me.jellysquid.mods.sodium.client.render.SodiumWorldRenderer"}) {
                try {
                    Class<?> c = Class.forName(name);
                    MethodHandles.Lookup l = MethodHandles.publicLookup();
                    inst = l.findStatic(c, "instanceNullable", MethodType.methodType(c));
                    box = l.findVirtual(c, "isBoxVisible", MethodType.methodType(boolean.class, double.class, double.class, double.class,
                            double.class, double.class, double.class));
                    break;
                } catch (Throwable t) {
                    inst = null;
                    box = null;
                }
            }
            if (inst == null) MiniatureRenderer.LOGGER.info("Sodium is loaded but its world renderer could not be asked; tank miniatures are not occlusion culled");
        }
        SODIUM_INSTANCE = inst;
        SODIUM_BOX = box;
    }

    private MiniatureOcclusion() {}

    /** A new main frame (the vanilla set is made again when first needed). */
    static void beginFrame() {
        frame++;
    }

    /** Whether Sodium is loaded (then only its answer counts). */
    private static boolean sodiumLoaded() {
        return org.overengineer.bettacraft.platform.Platform.get().isModLoaded("sodium") || org.overengineer.bettacraft.platform.Platform.get().isModLoaded("embeddium");
    }

    /** True when the world renderer drew none of the tank's sections this frame (main pass only). */
    static boolean hidden(AABB tank, Vec3 cam) {
        return hidden(null, tank, cam);
    }

    /**
     * M83: also hidden when the tank's own ray test ({@link org.overengineer.bettacraft.client.render.OcclusionCull}) says so (a wall
     * in the same chunk section, which the section test never sees).
     */
    static boolean hidden(@javax.annotation.Nullable org.overengineer.bettacraft.tank.TankBlockEntity be, AABB tank, Vec3 cam) {
        if (disabledForTest || tank.contains(cam)) return false;
        if (be != null && org.overengineer.bettacraft.client.render.OcclusionCull.tankHidden(be)) {
            org.overengineer.bettacraft.client.render.OcclusionCull.miniaturesSkipped++;
            return true;
        }
        return sectionHidden(tank);
    }

    private static boolean sectionHidden(AABB tank) {
        if (SODIUM_INSTANCE != null) {
            MiniatureStats.occlusionSource = "sodium";
            try {
                Object r = SODIUM_INSTANCE.invoke();
                if (r == null) return false;
                return !(boolean) SODIUM_BOX.invoke(r, tank.minX, tank.minY, tank.minZ, tank.maxX, tank.maxY, tank.maxZ);
            } catch (Throwable t) {
                return false;
            }
        }
        if (sodiumLoaded() || vanillaBroken) {
            MiniatureStats.occlusionSource = "none";
            return false;
        }
        MiniatureStats.occlusionSource = "vanilla";
        try {
            Minecraft mc = Minecraft.getInstance();
            LevelRendererAccessor lr = (LevelRendererAccessor) mc.levelRenderer;
            ViewArea va = lr.bettacraft$viewArea();
            if (va == null) return false;
            if (visibleFrame != frame) {
                VISIBLE.clear();
                VISIBLE.addAll(lr.bettacraft$visibleSections());
                visibleFrame = frame;
            }
            if (VISIBLE.isEmpty()) return false;
            int x0 = (int) Math.floor(tank.minX) >> 4, y0 = (int) Math.floor(tank.minY) >> 4, z0 = (int) Math.floor(tank.minZ) >> 4;
            int x1 = (int) Math.floor(tank.maxX - 1e-4) >> 4, y1 = (int) Math.floor(tank.maxY - 1e-4) >> 4, z1 = (int) Math.floor(tank.maxZ - 1e-4) >> 4;
            BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
            for (int sx = x0; sx <= x1; sx++)
                for (int sy = y0; sy <= y1; sy++)
                    for (int sz = z0; sz <= z1; sz++) {
                        SectionRenderDispatcher.RenderSection s = ((ViewAreaInvoker) va).bettacraft$sectionAt(p.set(sx << 4, sy << 4, sz << 4));
                        // outside the view area (none, or the ring buffer's section of another place): not known, drawn
                        if (s == null || !s.getRenderOrigin().equals(p) || VISIBLE.contains(s)) return false;
                    }
            return true;
        } catch (Throwable t) {
            vanillaBroken = true;
            MiniatureRenderer.LOGGER.warn("Occlusion test of the tank miniatures switched off", t);
            return false;
        }
    }
}
