package org.overengineer.bettacraft.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import java.util.List;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.overengineer.bettacraft.BettaCraft;
import org.overengineer.bettacraft.client.interior.IrisCompat;
import org.overengineer.bettacraft.pond.feature.WaterFeatureBlockEntity;
import org.overengineer.bettacraft.pond.feature.WaterFeatureKind;

/**
 * M74: the water of a running water feature: the spout's arc and the fountain's jet with its four falling arcs as the filter's
 * jet ribbons ({@link FlowRenderer#jet}), the waterfall's sheet over its lip down to the next stone or the water (our own
 * scrolling sheet texture) with a ring of foam where it lands in water. Nothing while it stands still, nothing in Iris' shadow
 * pass (translucent water casts no shadow), nothing beyond the tank detail distance. A handful of quads per feature: the time is
 * counted for the smoke's measurement ({@link #nanos}, {@link #draws}).
 */
public class WaterFeatureRenderer implements BlockEntityRenderer<WaterFeatureBlockEntity> {
    public static final ResourceLocation SHEET = BettaCraft.id("textures/entity/pond/waterfall_sheet.png");
    public static final ResourceLocation FOAM = BettaCraft.id("textures/entity/pond/foam.png");
    /** Render time and calls of the features that drew (the M74 smoke reads and resets them). */
    public static volatile long nanos;
    public static volatile int draws;
    /** Second draws of a feature in the same level frame, skipped (Fabric's global list; the smoke logs it). */
    public static volatile int repeats;

    public WaterFeatureRenderer(BlockEntityRendererProvider.Context ctx) {}

    public static RenderType sheetType() {
        return RenderType.entityTranslucent(SHEET);
    }

    public static RenderType foamType() {
        return RenderType.entityTranslucent(FOAM);
    }

    @Override
    public void render(WaterFeatureBlockEntity be, float partialTick, PoseStack ps, MultiBufferSource buffers, int light, int overlay) {
        Level level = be.getLevel();
        if (level == null || !be.running() || IrisCompat.renderingShadowPass()) return;
        if (BlockEntityCull.outside(getRenderBoundingBox(be))) return;
        if (!BlockEntityCull.firstDrawThisFrame(be)) { // M74: Fabric draws an off-screen block entity twice a frame
            repeats++;
            return;
        }
        long t0 = System.nanoTime();
        float time = (level.getGameTime() + partialTick) / 20F;
        BlockPos pos = be.getBlockPos();
        Vec3 origin = Vec3.atLowerCornerOf(pos);
        double s = WaterFeatureLook.strength(be);
        switch (be.kind()) {
            case SPOUT -> {
                List<Vec3> arc = WaterFeatureLook.spoutArc(be, 10);
                int l = LevelRenderer.getLightColor(level, BlockPos.containing(arc.get(arc.size() / 2)));
                FlowRenderer.jet(ps, buffers.getBuffer(FlowRenderer.jetType()), arc, WaterFeatureLook.facing(be), origin, l, time, (float) (0.045 + 0.03 * s), 1F);
                Vec3 end = arc.getLast();
                foam(ps, buffers.getBuffer(foamType()), end.subtract(origin), 0.22 + 0.12 * s, time, LevelRenderer.getLightColor(level, BlockPos.containing(end.add(0, 0.2, 0))));
            }
            case WATERFALL -> sheet(be, level, ps, buffers, origin, time, s);
            case FOUNTAIN -> {
                Vec3 foot = WaterFeatureLook.fountainFoot(be);
                double h = WaterFeatureLook.fountainHeight(be);
                int l = LevelRenderer.getLightColor(level, BlockPos.containing(foot.add(0, h * 0.5 + 0.2, 0)));
                VertexConsumer vc = buffers.getBuffer(FlowRenderer.jetType());
                // from the nozzle (under water a short rising current) up through the surface
                Vec3 nozzle = Vec3.atLowerCornerOf(pos).add(0.5, 13 / 16.0, 0.5);
                List<Vec3> up = nozzle.y < foot.y - 0.05 ? List.of(nozzle, foot, foot.add(0, h * 0.5, 0), foot.add(0, h, 0)) : List.of(foot, foot.add(0, h * 0.5, 0), foot.add(0, h, 0));
                FlowRenderer.jet(ps, vc, up, Direction.NORTH, origin, l, -time, (float) (0.04 + 0.02 * s), 1F);
                for (Direction d : Direction.Plane.HORIZONTAL) FlowRenderer.jet(ps, vc, WaterFeatureLook.fountainArc(be, d, 8), d, origin, l, time, 0.03F, 0.85F);
                foam(ps, buffers.getBuffer(foamType()), foot.subtract(origin), 0.45 + 0.25 * s, time, l);
            }
        }
        nanos += System.nanoTime() - t0;
        draws++;
    }

    /** The waterfall's sheet: over the lip with a short bend outwards, then straight down; foam where it meets water. */
    private static void sheet(WaterFeatureBlockEntity be, Level level, PoseStack ps, MultiBufferSource buffers, Vec3 origin, float time, double s) {
        Direction f = WaterFeatureLook.facing(be);
        Vec3 lip = WaterFeatureLook.lip(be);
        double[] drop = WaterFeatureLook.dropTo(be, 1);
        double bottom = Math.min(lip.y - 0.05, drop[0]);
        Vec3 out = new Vec3(f.getStepX(), 0, f.getStepZ());
        Vec3 across = new Vec3(-f.getStepZ(), 0, f.getStepX()).scale(WaterFeatureLook.SHEET_HALF);
        double push = 0.06 + 0.1 * s;
        // the bend: lip, a little out and down, then the fall a bit further out
        Vec3 p0 = lip.subtract(origin).add(out.scale(-0.05)).add(0, 0.02, 0);
        Vec3 p1 = lip.subtract(origin).add(out.scale(push * 0.6)).add(0, -0.08, 0);
        Vec3 p2 = lip.subtract(origin).add(out.scale(push)).add(0, -0.22, 0);
        Vec3 p3 = new Vec3(p2.x, bottom - origin.y, p2.z);
        int light = LevelRenderer.getLightColor(level, be.getBlockPos().relative(f));
        VertexConsumer vc = buffers.getBuffer(sheetType());
        Matrix4f m = ps.last().pose();
        float scroll = -time * (float) (1.4 + 1.2 * s);
        int a = (int) Math.round(255 * (0.75 + 0.25 * s));
        float v0 = scroll, v1 = v0 + 0.15F, v2 = v1 + 0.2F, v3 = v2 + (float) Math.max(0.1, p2.y - p3.y) * 0.5F;
        quad(m, vc, p0, p1, across, 0, 1, v0, v1, a, light);
        quad(m, vc, p1, p2, across, 0, 1, v1, v2, a, light);
        if (p2.y - p3.y > 0.01) quad(m, vc, p2, p3, across.scale(1.04), 0, 1, v2, v3, a, light);
        if (drop[1] > 0) foam(ps, buffers.getBuffer(foamType()), p3.add(out.scale(0.05)), 0.4 + 0.2 * s, time, light);
    }

    /** One quad of the sheet from {@code a} to {@code b}, {@code half} wide to each side (both sides drawn: no culling). */
    private static void quad(Matrix4f m, VertexConsumer vc, Vec3 a, Vec3 b, Vec3 half, float u0, float u1, float va, float vb, int alpha, int light) {
        vertex(m, vc, a.subtract(half), u0, va, alpha, light);
        vertex(m, vc, a.add(half), u1, va, alpha, light);
        vertex(m, vc, b.add(half), u1, vb, alpha, light);
        vertex(m, vc, b.subtract(half), u0, vb, alpha, light);
    }

    /** A flat ring of foam on the water at {@code c} (block relative), slowly turning. */
    private static void foam(PoseStack ps, VertexConsumer vc, Vec3 c, double r, float time, int light) {
        Matrix4f m = ps.last().pose();
        double ang = time * 0.6;
        double cx = Math.cos(ang) * r, sz = Math.sin(ang) * r;
        Vec3 a = new Vec3(cx, 0, sz), b = new Vec3(-sz, 0, cx);
        Vec3 y = c.add(0, 0.012, 0);
        int alpha = 210;
        vertex(m, vc, y.subtract(a).subtract(b), 0, 0, alpha, light);
        vertex(m, vc, y.add(a).subtract(b), 1, 0, alpha, light);
        vertex(m, vc, y.add(a).add(b), 1, 1, alpha, light);
        vertex(m, vc, y.subtract(a).add(b), 0, 1, alpha, light);
    }

    private static void vertex(Matrix4f m, VertexConsumer vc, Vec3 p, float u, float v, int alpha, int light) {
        vc.addVertex(m, (float) p.x, (float) p.y, (float) p.z).setColor(255, 255, 255, alpha).setUv(u, v)
                .setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(0F, 1F, 0F);
    }

    @Override
    public boolean shouldRenderOffScreen(WaterFeatureBlockEntity be) {
        return true;
    }

    @Override
    public int getViewDistance() {
        return org.overengineer.bettacraft.config.ClientConfig.TANK_DETAIL_DISTANCE.get();
    }

    /** The block and the room its water takes: two blocks out and down to the water, three up for a fountain. */
    public AABB getRenderBoundingBox(WaterFeatureBlockEntity be) {
        BlockPos p = be.getBlockPos();
        if (be.kind() == WaterFeatureKind.FOUNTAIN) return new AABB(p).inflate(1.2, 0, 1.2).expandTowards(0, 3, 0);
        Direction f = WaterFeatureLook.facing(be);
        return new AABB(p).expandTowards(f.getStepX() * 2.5, -(WaterFeatureKind.MAX_DROP + 1), f.getStepZ() * 2.5).inflate(0.5);
    }
}
