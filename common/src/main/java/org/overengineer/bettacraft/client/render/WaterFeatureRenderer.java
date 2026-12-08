package org.overengineer.bettacraft.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import java.util.List;
import net.minecraft.client.renderer.BiomeColors;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.overengineer.bettacraft.BettaCraft;
import org.overengineer.bettacraft.client.interior.IrisCompat;
import org.overengineer.bettacraft.pond.feature.WaterFeatureBlockEntity;
import org.overengineer.bettacraft.pond.feature.WaterFeatureKind;

/**
 * M74: the water of a running water feature. The spout's arc and the fountain's jet with its four falling arcs are the filter's
 * jet ribbons ({@link FlowRenderer#jet}). The waterfall stone shows the water flowing in its channel up to the lip, the sheet over
 * the lip with a short bend outwards and then straight down to the next stone or the water: two layers of a sheet with soft edges
 * that scroll at different speeds, tinted with the biome's water colour like vanilla water. Where water hits the pond: ripple rings
 * that grow and fade (and the splash particles of {@code WaterFeatureEffects}); no foam patch (its flicker looked wrong, M74
 * follow-up). A cascade's upper sheet falls through the notch of the lower stone onto its channel water, with small rings there.
 * Nothing while it stands still, nothing in Iris' shadow pass (translucent water casts no shadow), nothing beyond the tank detail
 * distance. A few dozen quads per feature: the time is counted for the smoke's measurement ({@link #nanos}, {@link #draws}).
 * M75: the block entity only queues its water; all of it is drawn after the water in buffers of our own ({@link #onRenderStage}).
 */
public class WaterFeatureRenderer extends LegacyBlockEntityRenderer<WaterFeatureBlockEntity> {
    public static final Identifier SHEET = BettaCraft.id("textures/entity/pond/water_sheet.png");
    public static final Identifier SURFACE = BettaCraft.id("textures/entity/pond/water_surface.png");
    public static final Identifier RIPPLE = BettaCraft.id("textures/entity/pond/ripple.png");
    /** Render time and calls of the features that drew (the M74 smoke reads and resets them). */
    public static volatile long nanos;
    public static volatile int draws;
    /** Second draws of a feature in the same level frame, skipped (Fabric's global list; the smoke logs it). */
    public static volatile int repeats;
    /** Jets queued by the block entities and jets / ring sets drawn after the translucent blocks (the M74 smoke checks them). */
    public static volatile int jetsQueued, jetsDrawn, ringSetsDrawn;
    /** M75: waterfall sheets drawn and features left out by the view test (the smoke's frame sequences log them per frame). */
    public static volatile int sheetsDrawn, culled;
    /** Dev only (M74 smoke): nothing of the features is drawn, for the picture compared with the water shown. */
    public static volatile boolean hiddenForTest;
    /** Dev only (M75 smoke): only the ripple rings are left out (their colour is measured against the water without them). */
    public static volatile boolean ringsHiddenForTest;
    /** Dev only (M75 smoke): the features' splashes and bubbles are not spawned (they move between the pictures of the rings). */
    public static volatile boolean particlesOffForTest;
    /** Dev only (M75 smoke): the animation time of the features held still (NaN: running), so two frames differ only by the rings. */
    public static volatile float timeForTest = Float.NaN;
    /** Segments of a ripple ring (round from the smallest to a block wide). */
    private static final int RIPPLE_SEGMENTS = 48;
    private static final float[] RCOS = new float[RIPPLE_SEGMENTS + 1], RSIN = new float[RIPPLE_SEGMENTS + 1];

    static {
        for (int i = 0; i <= RIPPLE_SEGMENTS; i++) {
            RCOS[i] = (float) Math.cos(2 * Math.PI * i / RIPPLE_SEGMENTS);
            RSIN[i] = (float) Math.sin(2 * Math.PI * i / RIPPLE_SEGMENTS);
        }
    }
    /** Height of the water in a waterfall stone's channel (its floor is at 10/16). */
    private static final double CHANNEL_Y = WaterFeatureLook.CHANNEL_Y;

    public WaterFeatureRenderer(BlockEntityRendererProvider.Context ctx) {}

    private static RenderType type(Identifier tex) {
        return RenderTypes.entityTranslucent(tex);
    }

    @Override
    public void render(WaterFeatureBlockEntity be, float partialTick, PoseStack ps, MultiBufferSource buffers, int light, int overlay) {
        Level level = be.getLevel();
        if (level == null || !be.running() || hiddenForTest || IrisCompat.renderingShadowPass()) return;
        if (BlockEntityCull.outside(getRenderBoundingBox(be))) {
            culled++;
            return;
        }
        if (!BlockEntityCull.firstDrawThisFrame(be)) { // M74: Fabric draws an off-screen block entity twice a frame
            repeats++;
            return;
        }
        long t0 = System.nanoTime();
        BlockPos pos = be.getBlockPos();
        Vec3 origin = Vec3.atLowerCornerOf(pos);
        double s = WaterFeatureLook.strength(be);
        int water = level instanceof net.minecraft.client.renderer.block.BlockAndTintGetter tint ? BiomeColors.getAverageWaterColor(tint, pos) : 0x3F76E4;
        switch (be.kind()) {
            case SPOUT -> {
                List<Vec3> arc = WaterFeatureLook.spoutArc(be, 10);
                int l = LevelRenderer.getLightCoords(level, BlockPos.containing(arc.get(arc.size() / 2)));
                queueJet(arc, WaterFeatureLook.facing(be), l, 1F, (float) (0.045 + 0.03 * s), 1F, water);
                Vec3 end = arc.getLast().subtract(origin);
                int ls = LevelRenderer.getLightCoords(level, BlockPos.containing(arc.getLast().add(0, 0.2, 0)));
                queue(origin, end, new Surface(0.06, 0.42 + 0.15 * s, 3, 1.3F, 0, ls));
            }
            case WATERFALL -> waterfall(be, level, origin, s, water);
            case FOUNTAIN -> {
                Vec3 foot = WaterFeatureLook.fountainFoot(be);
                double h = WaterFeatureLook.fountainHeight(be);
                int l = LevelRenderer.getLightCoords(level, BlockPos.containing(foot.add(0, h * 0.5 + 0.2, 0)));
                // from the nozzle (under water a short rising current) up through the surface
                Vec3 nozzle = Vec3.atLowerCornerOf(pos).add(0.5, 13 / 16.0, 0.5);
                List<Vec3> up = nozzle.y < foot.y - 0.05 ? List.of(nozzle, foot, foot.add(0, h * 0.5, 0), foot.add(0, h, 0)) : List.of(foot, foot.add(0, h * 0.5, 0), foot.add(0, h, 0));
                queueJet(up, Direction.NORTH, l, -1F, (float) (0.04 + 0.02 * s), 1F, water);
                java.util.List<Vec3> landings = new java.util.ArrayList<>(4);
                for (Direction d : Direction.Plane.HORIZONTAL) {
                    List<Vec3> a = WaterFeatureLook.fountainArc(be, d, 8);
                    queueJet(a, d, l, 1F, 0.03F, 0.85F, water);
                    landings.add(a.getLast().subtract(origin));
                }
                // where each arc comes down: small rings, each arc out of step with the others; around the jet's foot larger ones
                for (int i = 0; i < landings.size(); i++) queue(origin, landings.get(i), new Surface(0.03, 0.22 + 0.08 * s, 2, 1.6F, 0.27F * i, l));
                queue(origin, foot.subtract(origin), new Surface(0.12, 0.75 + 0.25 * s, 3, 0.8F, 0.5F, l));
            }
        }
        nanos += System.nanoTime() - t0;
        draws++;
    }

    /**
     * The waterfall stone: the water flowing along its channel to the lip, the sheet over the lip (a short bend outwards, then
     * straight down) in two layers, and where it lands in water ripple rings (in the channel of a notched stone below: small ones).
     * All queued and drawn after the water ({@link #onRenderStage}).
     */
    private static void waterfall(WaterFeatureBlockEntity be, Level level, Vec3 origin, double s, int water) {
        Direction f = WaterFeatureLook.facing(be);
        Vec3 lip = WaterFeatureLook.lip(be).subtract(origin);
        WaterFeatureLook.Sheet sheet = WaterFeatureLook.sheet(be);
        double[] drop = sheet.drop();
        Vec3 out = new Vec3(f.getStepX(), 0, f.getStepZ());
        Vec3 across = new Vec3(-f.getStepZ(), 0, f.getStepX()).scale(WaterFeatureLook.SHEET_HALF);
        int light = LevelRenderer.getLightCoords(level, be.getBlockPos().relative(f));
        int top = LevelRenderer.getLightCoords(level, be.getBlockPos().above());
        // the channel: from the back rim (11/16 behind the lip; a notched stone: the back face) to the lip, scrolling towards the lip
        Vec3 lipTop = new Vec3(lip.x, CHANNEL_Y, lip.z);
        boolean notch = be.getBlockState().hasProperty(org.overengineer.bettacraft.pond.feature.WaterFeatureBlock.NOTCH)
                && be.getBlockState().getValue(org.overengineer.bettacraft.pond.feature.WaterFeatureBlock.NOTCH);
        double len = notch ? 1.0 : 11 / 16.0;
        Vec3 back = lipTop.add(out.scale(-len));
        // the sheet: lip, a little out and down, then the fall a bit further out; drawn with the channel water after the water
        // (see onRenderStage), in world coordinates
        Vec3 p3 = sheet.p3().subtract(origin);
        synchronized (SURFACES) {
            if (FALLS.size() < 256) FALLS.add(new Fall(origin.add(back), origin.add(lipTop), len, sheet, out, across, s, water, top, light));
        }
        if (drop[1] == WaterFeatureLook.WATER) {
            // where it hits the pond: rings spreading from the sheet's foot (the drops are particles)
            queue(origin, sheet.rings().subtract(origin), new Surface(0.3, 0.95 + 0.25 * s, 3, 0.9F, 0, light));
        } else if (drop[1] == WaterFeatureLook.CHANNEL) {
            // a cascade: the sheet falls through the notch of the stone below onto its channel water; small rings stay in the channel
            Vec3 hit = p3.add(out.scale(0.15));
            int lc = LevelRenderer.getLightCoords(level, BlockPos.containing(origin.add(hit).add(0, 0.2, 0)));
            queue(origin, hit, new Surface(0.04, 0.17 + 0.05 * s, 2, 1.5F, 0, lc));
            queue(origin, hit.add(across.scale(0.5)), new Surface(0.02, 0.11 + 0.03 * s, 2, 1.8F, 0.4F, lc));
            queue(origin, hit.subtract(across.scale(0.5)), new Surface(0.02, 0.11 + 0.03 * s, 2, 1.8F, 0.75F, lc));
        }
    }

    /** A waterfall's channel water (from {@code back} to {@code lipTop}, {@code len} long) and its sheet, world coordinates. */
    private record Fall(Vec3 back, Vec3 lipTop, double len, WaterFeatureLook.Sheet sheet, Vec3 out, Vec3 across, double s, int water, int top, int light) {}

    private static final List<Fall> FALLS = new java.util.ArrayList<>();

    /** The channel water scrolling towards the lip. */
    private static void channel(Matrix4f m, VertexConsumer vc, Fall f, float time) {
        float flow = (float) (time * (0.7 + 0.8 * f.s()));
        quad(m, vc, f.back(), f.lipTop(), f.across(), 0, 1, -flow, (float) f.len() - flow, f.water(), 205, f.top());
    }

    /** The sheet in two layers (the second a hair in front, faster and fainter). */
    private static void sheet(Matrix4f m, VertexConsumer vc, Fall f, float time) {
        double s = f.s();
        WaterFeatureLook.Sheet sh = f.sheet();
        Vec3 p0 = sh.p0(), p1 = sh.p1(), p2 = sh.p2(), p3 = sh.p3();
        double fall = Math.max(0.1, p2.y - p3.y);
        sheetsDrawn++;
        for (int layer = 0; layer < 2; layer++) {
            // the second layer a hair in front, faster and fainter: the water seems to move in depth
            Vec3 o = f.out().scale(layer * 0.012);
            float speed = (float) ((1.3 + 1.2 * s) * (layer == 0 ? 1.0 : 1.7));
            float v0 = -time * speed + layer * 0.37F, v1 = v0 + 0.12F, v2 = v1 + 0.16F, v3 = v2 + (float) fall * 0.5F;
            float u0 = layer * 0.5F, u1 = u0 + 1;
            int a = layer == 0 ? (int) Math.round(225 * (0.8 + 0.2 * s)) : 110;
            quad(m, vc, p0.add(o), p1.add(o), f.across(), u0, u1, v0, v1, f.water(), a, f.top());
            quad(m, vc, p1.add(o), p2.add(o), f.across(), u0, u1, v1, v2, f.water(), a, f.light());
            if (p2.y - p3.y > 0.01) quad(m, vc, p2.add(o), p3.add(o), f.across().scale(1.03), u0, u1, v2, v3, f.water(), a, f.light());
        }
    }

    /** Ripple rings ({@code n} of them from {@code r0} to {@code r1}, {@code rate} a second, shifted by {@code phase}) on the water. */
    private record Surface(double r0, double r1, int n, float rate, float phase, int light) {}

    private record Queued(Vec3 at, Surface s) {}

    /** A jet ribbon along {@code line} (world), its texture scrolling with {@code sign} x time, tinted towards the water colour. */
    private record Jet(List<Vec3> line, Direction dir, int light, float sign, float width, float alpha, int rgb) {}

    private static final List<Jet> JETS = new java.util.ArrayList<>();

    private static void queueJet(List<Vec3> line, Direction dir, int light, float sign, float width, float alpha, int water) {
        synchronized (SURFACES) {
            jetsQueued++;
            if (JETS.size() < 512) JETS.add(new Jet(List.copyOf(line), dir, light, sign, width, alpha, mix(water, 0xFFFFFF, 0.7)));
        }
    }

    /** What lies on the water this frame: drawn after the translucent blocks (the water), see {@link #onRenderStage}. */
    private static final List<Queued> SURFACES = new java.util.ArrayList<>();

    private static void queue(Vec3 origin, Vec3 rel, Surface s) {
        synchronized (SURFACES) {
            if (SURFACES.size() < 512) SURFACES.add(new Queued(origin.add(rel), s));
        }
    }

    /**
     * The jets, the waterfalls and the rings on the water, after the translucent blocks: block entities are drawn before the water,
     * so a translucent quad on the surface would blend with the pond's floor, keep its depth and hide the water over it (it looked
     * like brown rope). M75: in buffers of our own ({@link #stageBuffers}), the waterfalls too: drawn by the block entity into the
     * level's buffers, a waterfall's sheet vanished in some frames with an Iris shader pack.
     */
    public static void onRenderStage(org.overengineer.bettacraft.platform.client.RenderLevelStageEvent e) {
        if (e.getStage() != org.overengineer.bettacraft.platform.client.RenderLevelStageEvent.Stage.AFTER_TRANSLUCENT_BLOCKS) return;
        List<Queued> list;
        List<Jet> jets;
        List<Fall> falls;
        synchronized (SURFACES) {
            if (SURFACES.isEmpty() && JETS.isEmpty() && FALLS.isEmpty()) return;
            list = List.copyOf(SURFACES);
            jets = List.copyOf(JETS);
            falls = List.copyOf(FALLS);
            SURFACES.clear();
            JETS.clear();
            FALLS.clear();
        }
        if (IrisCompat.renderingShadowPass()) return;
        net.minecraft.client.Minecraft mc = net.minecraft.client.Minecraft.getInstance();
        if (mc.level == null) return;
        long t0 = System.nanoTime();
        Vec3 cam = e.getCamera().position();
        float time = Float.isNaN(timeForTest) ? org.overengineer.bettacraft.client.interior.SwayClock.now(mc) / 20F : timeForTest; // the steady clock of the plants
        PoseStack ps = e.getPoseStack();
        MultiBufferSource.BufferSource buffers = stageBuffers();
        ps.pushPose();
        ps.translate(-cam.x, -cam.y, -cam.z);
        // lowest first: the water in the waterfalls' channels, the rings on the water (also in a channel: after its water, else they
        // keep their depth and the channel's water behind them is left out, its floor shows through), the sheets, the jets (drawn
        // after the water too, else they blend with the floor of the pond behind them: rusty streaks)
        jetsDrawn += jets.size();
        ringSetsDrawn += list.size();
        Matrix4f m = ps.last().pose();
        if (!falls.isEmpty()) {
            VertexConsumer cv = buffers.getBuffer(type(SURFACE));
            for (Fall f : falls) channel(m, cv, f, time);
            buffers.endBatch(type(SURFACE));
        }
        VertexConsumer rv = buffers.getBuffer(type(RIPPLE));
        for (Queued q : list) if (q.s().n() > 0 && !ringsHiddenForTest) rings(ps, rv, q.at(), q.s().r0(), q.s().r1(), q.s().n(), q.s().rate(), time, q.s().light(), q.s().phase());
        buffers.endBatch(type(RIPPLE));
        if (!falls.isEmpty()) {
            VertexConsumer sv = buffers.getBuffer(type(SHEET));
            for (Fall f : falls) sheet(m, sv, f, time);
            buffers.endBatch(type(SHEET));
        }
        VertexConsumer jv = buffers.getBuffer(FlowRenderer.jetType());
        for (Jet j : jets) FlowRenderer.jet(ps, jv, j.line(), j.dir(), Vec3.ZERO, j.light(), time * j.sign(), j.width(), j.alpha(), j.rgb());
        buffers.endBatch(FlowRenderer.jetType());
        ps.popPose();
        nanos += System.nanoTime() - t0;
    }

    private static MultiBufferSource.BufferSource stageBuffers;

    /**
     * M75: our own buffers for what is drawn at the stage. The level's ({@code mc.renderBuffers().bufferSource()}) is not ours while
     * the level is drawn: Iris (also without a shader pack) hands out its fully buffered source there, whose {@code endBatch(type)}
     * does nothing; the jets and rings then waited for its next full flush (on Fabric the next frame's, before the water: brown
     * rings that show the pond's floor) instead of being drawn here, after the water.
     */
    private static MultiBufferSource.BufferSource stageBuffers() {
        if (stageBuffers == null) stageBuffers = MultiBufferSource.immediate(new com.mojang.blaze3d.vertex.ByteBufferBuilder(1 << 16));
        return stageBuffers;
    }

    /** One quad from {@code a} to {@code b}, {@code half} wide to each side, tinted {@code rgb} (both sides drawn: no culling). */
    private static void quad(Matrix4f m, VertexConsumer vc, Vec3 a, Vec3 b, Vec3 half, float u0, float u1, float va, float vb, int rgb, int alpha, int light) {
        vertex(m, vc, a.subtract(half), u0, va, rgb, alpha, light);
        vertex(m, vc, a.add(half), u1, va, rgb, alpha, light);
        vertex(m, vc, b.add(half), u1, vb, rgb, alpha, light);
        vertex(m, vc, b.subtract(half), u0, vb, rgb, alpha, light);
    }

    /**
     * {@code n} ripple rings on the water at {@code c} (block relative): each grows from {@code r0} to {@code r1} in {@code 1/rate}
     * seconds and fades out as it grows; the rings follow each other evenly ({@code phase}: shift of this set, 0..1).
     */
    private static void rings(PoseStack ps, VertexConsumer vc, Vec3 c, double r0, double r1, int n, float rate, float time, int light, float phase) {
        Matrix4f m = ps.last().pose();
        float y = (float) (c.y + 0.015), cx = (float) c.x, cz = (float) c.z;
        for (int k = 0; k < n; k++) {
            double t = ((time * rate + phase + k / (double) n) % 1.0 + 1.0) % 1.0;
            double r = r0 + (r1 - r0) * Math.sqrt(t); // fast at first, slower as it spreads
            double w = 0.035 + 0.05 * t;
            int a = (int) Math.round(200 * Math.pow(1 - t, 1.4) * Math.min(1, t * 8));
            if (a <= 2) continue;
            float ri = (float) Math.max(0, r - w), ro = (float) (r + w);
            int step = 1; // every ring with all segments: a small one with fewer looked like an octagon
            for (int i = 0; i < RIPPLE_SEGMENTS; i += step) {
                float c0 = RCOS[i], s0 = RSIN[i], c1 = RCOS[i + step], s1 = RSIN[i + step];
                float u0 = i / (float) RIPPLE_SEGMENTS, u1 = (i + step) / (float) RIPPLE_SEGMENTS;
                vertex(m, vc, cx + c0 * ri, y, cz + s0 * ri, u0, 1, 0xFFFFFF, a, light);
                vertex(m, vc, cx + c1 * ri, y, cz + s1 * ri, u1, 1, 0xFFFFFF, a, light);
                vertex(m, vc, cx + c1 * ro, y, cz + s1 * ro, u1, 0, 0xFFFFFF, a, light);
                vertex(m, vc, cx + c0 * ro, y, cz + s0 * ro, u0, 0, 0xFFFFFF, a, light);
            }
        }
    }

    private static int mix(int a, int b, double t) {
        int r = (int) Math.round(((a >> 16) & 0xFF) * (1 - t) + ((b >> 16) & 0xFF) * t);
        int g = (int) Math.round(((a >> 8) & 0xFF) * (1 - t) + ((b >> 8) & 0xFF) * t);
        int bl = (int) Math.round((a & 0xFF) * (1 - t) + (b & 0xFF) * t);
        return r << 16 | g << 8 | bl;
    }

    private static void vertex(Matrix4f m, VertexConsumer vc, Vec3 p, float u, float v, int rgb, int alpha, int light) {
        vertex(m, vc, (float) p.x, (float) p.y, (float) p.z, u, v, rgb, alpha, light);
    }

    private static void vertex(Matrix4f m, VertexConsumer vc, float x, float y, float z, float u, float v, int rgb, int alpha, int light) {
        vc.addVertex(m, x, y, z).setColor((rgb >> 16) & 0xFF, (rgb >> 8) & 0xFF, rgb & 0xFF, alpha).setUv(u, v)
                .setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(0F, 1F, 0F);
    }

    @Override
    public boolean shouldRenderOffScreen() {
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
