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

    /** M80.9: Iris's entity id element of its extended entity vertex format and its rendering state (null without Iris). */
    private static final Object ENTITY_ID_ELEMENT;
    private static final Object CAPTURED;
    private static final MethodHandle CUR_ENTITY, CUR_BLOCK_ENTITY, CUR_ITEM;

    static {
        Object el = null, cap = null;
        MethodHandle e = null, be = null, it = null;
        if (API != null) {
            try {
                el = Class.forName("net.irisshaders.iris.vertices.IrisVertexFormats").getField("ENTITY_ID_ELEMENT").get(null);
                Class<?> c = Class.forName("net.irisshaders.iris.uniforms.CapturedRenderingState");
                cap = c.getField("INSTANCE").get(null);
                MethodHandles.Lookup l = MethodHandles.publicLookup();
                e = l.findVirtual(c, "getCurrentRenderedEntity", MethodType.methodType(int.class));
                be = l.findVirtual(c, "getCurrentRenderedBlockEntity", MethodType.methodType(int.class));
                it = l.findVirtual(c, "getCurrentRenderedItem", MethodType.methodType(int.class));
            } catch (Throwable t) {
                MiniatureRenderer.LOGGER.warn("Iris is loaded but its entity id state could not be bound; critter meshes keep the ids of their build", t);
                el = null;
                cap = null;
            }
        }
        ENTITY_ID_ELEMENT = el;
        CAPTURED = cap;
        CUR_ENTITY = e;
        CUR_BLOCK_ENTITY = be;
        CUR_ITEM = it;
    }

    /**
     * M80.9 (render thread): the entity, block entity and item ids Iris writes into its extended entity vertex format right now (the ones
     * of the block entity being drawn), or null. A mesh built on another thread gets whatever Iris is drawing there at that moment, so
     * the critter meshes write these ids of their tank into their vertices after the build ({@link #patchEntityIds}).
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

    /** M80.9: writes {@code ids} (of {@link #entityIds}) into every vertex of {@code buf} in {@code format}, if the format has Iris's id element. */
    public static void patchEntityIds(com.mojang.blaze3d.vertex.VertexFormat format, java.nio.ByteBuffer buf, @org.jetbrains.annotations.Nullable short[] ids) {
        if (ids == null || !(ENTITY_ID_ELEMENT instanceof com.mojang.blaze3d.vertex.VertexFormatElement el) || !format.contains(el)) return;
        int off = format.getOffset(el), stride = format.getVertexSize(), start = buf.position(), end = buf.limit();
        for (int p = start + off; p + 6 <= end; p += stride) {
            buf.putShort(p, ids[0]);
            buf.putShort(p + 2, ids[1]);
            buf.putShort(p + 4, ids[2]);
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
}
