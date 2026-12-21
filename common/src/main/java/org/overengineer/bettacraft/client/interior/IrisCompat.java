package org.overengineer.bettacraft.client.interior;

import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;

/**
 * Optional Iris integration without a compile dependency (PLAN 3.3 / M3 Iris analysis): reads
 * {@code net.irisshaders.iris.api.v0.IrisApi#isShaderPackInUse()} and {@code #isRenderingShadowPass()} via method
 * handles. Without Iris both are false.
 */
public final class IrisCompat {
    private static final Object API;
    private static final MethodHandle PACK_IN_USE, SHADOW_PASS;

    static {
        Object api = null;
        MethodHandle pack = null, shadow = null;
        if ((org.overengineer.bettacraft.platform.Platform.get().isModLoaded("iris") || org.overengineer.bettacraft.platform.Platform.get().isModLoaded("oculus"))) {
            try {
                Class<?> c = Class.forName("net.irisshaders.iris.api.v0.IrisApi");
                MethodHandles.Lookup l = MethodHandles.publicLookup();
                api = l.findStatic(c, "getInstance", MethodType.methodType(c)).invoke();
                pack = l.findVirtual(c, "isShaderPackInUse", MethodType.methodType(boolean.class));
                shadow = l.findVirtual(c, "isRenderingShadowPass", MethodType.methodType(boolean.class));
            } catch (Throwable t) {
                MiniatureRenderer.LOGGER.warn("Iris is loaded but its API could not be bound; miniatures ignore shader state", t);
                api = null;
            }
        }
        API = api;
        PACK_IN_USE = pack;
        SHADOW_PASS = shadow;
    }

    private IrisCompat() {}

    public static boolean shaderPackInUse() {
        if (API == null) return false;
        try {
            return (boolean) PACK_IN_USE.invoke(API);
        } catch (Throwable t) {
            return false;
        }
    }

    /** M80.9: the elements of Iris' extended entity vertex format, its rendering state and its phases (null without Iris). */
    private static final Object ENTITY_ID_ELEMENT, MID_TEXTURE_ELEMENT, TANGENT_ELEMENT;
    private static final Object CAPTURED;
    private static final MethodHandle CUR_ENTITY, CUR_BLOCK_ENTITY, CUR_ITEM;
    private static final MethodHandle CURRENT_PHASE, BEGIN_BLOCK_ENTITIES, END_BLOCK_ENTITIES;
    private static final Object PHASE_NONE;

    static {
        Object el = null, mid = null, tan = null, cap = null, none = null;
        MethodHandle e = null, be = null, it = null, phase = null, begin = null, end = null;
        if (API != null) {
            try { // up to 26.1: elements of their own (from 26.2 the elements are found by their names)
                Class<?> f = Class.forName("net.irisshaders.iris.vertices.IrisVertexFormats");
                el = f.getField("ENTITY_ID_ELEMENT").get(null);
                mid = f.getField("MID_TEXTURE_ELEMENT").get(null);
                tan = f.getField("TANGENT_ELEMENT").get(null);
            } catch (Throwable t) {
                el = mid = tan = null;
            }
            try {
                Class<?> c = Class.forName("net.irisshaders.iris.uniforms.CapturedRenderingState");
                cap = c.getField("INSTANCE").get(null);
                MethodHandles.Lookup l = MethodHandles.publicLookup();
                e = l.findVirtual(c, "getCurrentRenderedEntity", MethodType.methodType(int.class));
                be = l.findVirtual(c, "getCurrentRenderedBlockEntity", MethodType.methodType(int.class));
                it = l.findVirtual(c, "getCurrentRenderedItem", MethodType.methodType(int.class));
            } catch (Throwable t) {
                MiniatureRenderer.LOGGER.warn("Iris is loaded but its rendering state could not be bound; critter meshes get no entity ids", t);
                cap = null;
            }
            try {
                Class<?> g = Class.forName("net.irisshaders.iris.layer.GbufferPrograms");
                Class<?> p = Class.forName("net.irisshaders.iris.pipeline.WorldRenderingPhase");
                MethodHandles.Lookup l = MethodHandles.publicLookup();
                phase = l.findStatic(g, "getCurrentPhase", MethodType.methodType(p));
                begin = l.findStatic(g, "beginBlockEntities", MethodType.methodType(void.class));
                end = l.findStatic(g, "endBlockEntities", MethodType.methodType(void.class));
                none = p.getField("NONE").get(null);
            } catch (Throwable t) {
                MiniatureRenderer.LOGGER.info("Iris' rendering phases could not be bound; critter meshes are drawn in the phase Iris is in");
                phase = begin = end = null;
                none = null;
            }
        }
        ENTITY_ID_ELEMENT = el;
        MID_TEXTURE_ELEMENT = mid;
        TANGENT_ELEMENT = tan;
        CAPTURED = cap;
        CUR_ENTITY = e;
        CUR_BLOCK_ENTITY = be;
        CUR_ITEM = it;
        CURRENT_PHASE = phase;
        BEGIN_BLOCK_ENTITIES = begin;
        END_BLOCK_ENTITIES = end;
        PHASE_NONE = none;
    }

    /**
     * M80.9 (render thread): the entity, block entity and item ids Iris writes into its extended entity vertex format right now (the ones
     * of the block entity being drawn), or null. A mesh built on another thread writes these ids of its tank into its vertices.
     */
    @org.jetbrains.annotations.Nullable
    public static short[] entityIds() {
        if (CAPTURED == null) return null;
        try {
            return new short[] {(short) (int) CUR_ENTITY.invoke(CAPTURED), (short) (int) CUR_BLOCK_ENTITY.invoke(CAPTURED), (short) (int) CUR_ITEM.invoke(CAPTURED)};
        } catch (Throwable t) {
            return null;
        }
    }

    /** M80.9: Iris' id element of its extended entity format (entity, block entity, item), or null. */
    @org.jetbrains.annotations.Nullable
    public static Object entityIdElement() {
        return ENTITY_ID_ELEMENT;
    }

    /** M80.9: Iris' mid texture coordinate element, or null. */
    @org.jetbrains.annotations.Nullable
    public static Object midTextureElement() {
        return MID_TEXTURE_ELEMENT;
    }

    /** M80.9: Iris' tangent element, or null. */
    @org.jetbrains.annotations.Nullable
    public static Object tangentElement() {
        return TANGENT_ELEMENT;
    }

    /**
     * M80.9 (ports): with a shader pack in use and Iris in no phase, puts Iris into its block entity phase (the pack's block entity
     * program for the entity pipelines, as for the critters drawn one by one) and returns what ends it; else null.
     */
    @org.jetbrains.annotations.Nullable
    public static Runnable beginBlockEntities() {
        if (BEGIN_BLOCK_ENTITIES == null || !shaderPackInUse()) return null;
        try {
            if (CURRENT_PHASE.invoke() != PHASE_NONE) return null;
            BEGIN_BLOCK_ENTITIES.invoke();
            return () -> {
                try {
                    END_BLOCK_ENTITIES.invoke();
                } catch (Throwable ignored) {
                }
            };
        } catch (Throwable t) {
            return null;
        }
    }

    public static boolean renderingShadowPass() {
        if (API == null) return false;
        try {
            return (boolean) SHADOW_PASS.invoke(API);
        } catch (Throwable t) {
            return false;
        }
    }

    /** M67.5: Iris's per-thread switch that keeps a block-format buffer builder in the plain block format, or null. */
    @SuppressWarnings("unchecked")
    private static final ThreadLocal<Boolean> SKIP_EXTENSION = skipExtension();

    @SuppressWarnings("unchecked")
    private static ThreadLocal<Boolean> skipExtension() {
        if (API == null) return null;
        try {
            java.lang.reflect.Field f = Class.forName("net.irisshaders.iris.vertices.ImmediateState").getField("skipExtension");
            return (ThreadLocal<Boolean>) f.get(null);
        } catch (Throwable t) {
            return null;
        }
    }

    /**
     * M67.5: makes {@code make} with Iris's vertex format extension switched off (or on) on this thread. Iris turns a buffer
     * builder of the block format into its extended terrain format while a pack is in use and the level renders.
     */
    public static <T> T withExtension(boolean extend, java.util.function.Supplier<T> make) {
        if (SKIP_EXTENSION == null) return make.get();
        Boolean before = SKIP_EXTENSION.get();
        SKIP_EXTENSION.set(!extend);
        // Iris extends only while it thinks the level is being drawn; our cells are scheduled outside that window on 26.3
        boolean rendering = renderingLevel();
        if (extend) setRenderingLevel(true);
        try {
            return make.get();
        } finally {
            SKIP_EXTENSION.set(before);
            if (extend) setRenderingLevel(rendering);
        }
    }

    private static final java.lang.reflect.Field RENDERING_LEVEL = renderingLevelField();

    private static java.lang.reflect.Field renderingLevelField() {
        if (API == null) return null;
        try {
            return Class.forName("net.irisshaders.iris.vertices.ImmediateState").getField("isRenderingLevel");
        } catch (Throwable t) {
            return null;
        }
    }

    private static boolean renderingLevel() {
        try {
            return RENDERING_LEVEL != null && RENDERING_LEVEL.getBoolean(null);
        } catch (Throwable t) {
            return false;
        }
    }

    private static void setRenderingLevel(boolean on) {
        try {
            if (RENDERING_LEVEL != null) RENDERING_LEVEL.setBoolean(null, on);
        } catch (Throwable ignored) {
        }
    }

    /**
     * M79.9 (2c): Iris draws {@code to} with the shader pack's programs of {@code from} (main and shadow pass;
     * {@code net.irisshaders.iris.pipeline.IrisPipelines#copyPipeline}). Iris maps every pipeline it knows to a program and does
     * not know ours (the miniature's terrain pipelines with a polygon offset). Without Iris, or if that method is missing, nothing.
     */
    public static void copyPipeline(com.mojang.renderpearl.api.pipeline.RenderPipeline from, com.mojang.renderpearl.api.pipeline.RenderPipeline to) {
        if (API == null) return;
        try {
            Class<?> c = Class.forName("net.irisshaders.iris.pipeline.IrisPipelines");
            c.getMethod("copyPipeline", com.mojang.renderpearl.api.pipeline.RenderPipeline.class, com.mojang.renderpearl.api.pipeline.RenderPipeline.class).invoke(null, from, to);
        } catch (Throwable t) {
            MiniatureRenderer.LOGGER.warn("Iris' pipelines could not be extended; the miniature's blocks at the glass may be drawn without the shader pack", t);
        }
    }
}
