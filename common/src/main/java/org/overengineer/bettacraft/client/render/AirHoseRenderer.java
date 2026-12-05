package org.overengineer.bettacraft.client.render;

import net.minecraft.client.renderer.rendertype.RenderTypes;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.overengineer.bettacraft.BettaCraft;
import org.overengineer.bettacraft.client.interior.MiniatureJets;
import org.overengineer.bettacraft.equipment.AirPumpBlockEntity;
import org.overengineer.bettacraft.equipment.CabinetBlock;
import org.overengineer.bettacraft.equipment.CabinetBlockEntity;
import org.overengineer.bettacraft.equipment.FilterFlow;
import org.overengineer.bettacraft.equipment.FilterHost;
import org.overengineer.bettacraft.tank.TankBlockEntity;
import org.overengineer.bettacraft.tank.TankData;
import org.overengineer.bettacraft.tank.TankMultiblock;

/**
 * M23: the air hose of an air pump: from the pump up the glass, over the rim and down into the water of the tank it
 * serves (a pump on the tank: straight down). Thin clear silicone tube. M29.1: the hose goes down along the glass to
 * the floor (M64: not over the floor to the stones any more); an air pump in the cabinet sends its hose up next to the
 * filter hose at the cabinet's outlet side.
 */
public class AirHoseRenderer extends org.overengineer.bettacraft.client.render.LegacyBlockEntityRenderer<AirPumpBlockEntity> {
    public static final Identifier TEXTURE = BettaCraft.id("textures/entity/filter/air_hose.png");
    private static final float HALF = 0.02F;

    public AirHoseRenderer(BlockEntityRendererProvider.Context ctx) {}

    @Override
    public void render(AirPumpBlockEntity be, float partialTick, PoseStack ps, MultiBufferSource buffers, int light, int overlay) {
        Level level = be.getLevel();
        if (level == null) return;
        Hose h = hose(level, be);
        if (h == null) return;
        // M76: the view test (the hose was built every frame for every pump of the world, Sodium draws the global list without one)
        // and Fabric's second draw of a block entity drawn off screen
        if (!RenderCost.admit(RenderCost.Kind.AIR_HOSE, be, BlockEntityCull.outside(h.box()))) return;
        long t0 = System.nanoTime();
        BlockPos pos = be.getBlockPos();
        draw(ps, buffers.getBuffer(RenderTypes.entityCutoutNoCull(TEXTURE)), new Vec3(pos.getX(), pos.getY(), pos.getZ()), h.points(),
                LevelRenderer.getLightColor(level, pos));
        RenderCost.drawn(RenderCost.Kind.AIR_HOSE, t0);
    }

    /** M76: the hose of a pump: its tank block, the tank data it was worked out from, its points and its box. */
    private record Hose(BlockPos tankBlock, TankData tank, List<Vec3> points, AABB box) {}

    private record Kept(long at, @javax.annotation.Nullable Hose hose) {}

    /**
     * M76 (U4): the tank block and its controller were looked up and the hose worked out twice a frame for every pump (for the box and
     * for the drawing). Kept per pump while its tank data stays the same object (the client's tank data is replaced on every update)
     * and looked at again every 20 ticks (a tank block placed or broken next to the pump).
     */
    private final java.util.Map<AirPumpBlockEntity, Kept> hoses = new java.util.WeakHashMap<>();

    @javax.annotation.Nullable
    private Hose hose(Level level, AirPumpBlockEntity be) {
        long now = level.getGameTime();
        Kept k = hoses.get(be);
        if (k != null && now >= k.at() && now - k.at() < 20) {
            Hose h = k.hose();
            if (h == null) return null;
            TankBlockEntity tc = TankMultiblock.getController(level, h.tankBlock());
            if (tc != null && tc.getTank() == h.tank()) return h;
        }
        Hose h = build(level, be.getBlockPos());
        hoses.put(be, new Kept(now, h));
        return h;
    }

    @javax.annotation.Nullable
    private static Hose build(Level level, BlockPos pos) {
        BlockPos tb = AirPumpBlockEntity.tankBlock(level, pos);
        if (tb == null) return null;
        TankBlockEntity c = TankMultiblock.getController(level, tb);
        if (c == null || c.getTank() == null) return null;
        TankData t = c.getTank();
        Vec3 out = new Vec3(pos.getX() + 0.5, pos.getY() + 0.3, pos.getZ() + 0.5);
        List<Vec3> pts = new ArrayList<>();
        pts.add(out);
        if (!tb.equals(pos.below())) {
            Direction d = Direction.getApproximateNearest(tb.getX() - pos.getX(), 0, tb.getZ() - pos.getZ());
            double rim = t.max().getY() + 1.06;
            Vec3 a = new Vec3(out.x + d.getStepX() * 0.3, out.y, out.z + d.getStepZ() * 0.3);
            pts.add(a);
            pts.add(new Vec3(a.x, rim, a.z));
            // over the rim and down on the inside of the glass
            pts.add(new Vec3(out.x + d.getStepX() * 0.58, rim, out.z + d.getStepZ() * 0.58));
        }
        inWater(pts, t);
        AABB box = new AABB(pos);
        for (Vec3 p : pts) box = box.minmax(new AABB(p, p));
        return new Hose(tb.immutable(), t, List.copyOf(pts), box.inflate(0.1));
    }

    /**
     * M29.1: the part in the water, from the last point of {@code pts} (inside the tank, above the water or at its rim):
     * straight down along the glass. M64: it ends on the floor by the glass; it no longer runs over the floor to the air
     * stones and sponge filters (a hose lying on the substrate looked out of place; the stones still bubble).
     */
    static void inWater(List<Vec3> pts, TankData t) {
        Vec3 entry = pts.getLast();
        pts.add(new Vec3(entry.x, MiniatureJets.floorY(t), entry.z));
    }

    /** Draws the hose through the points (every segment is a box along one axis: {@link FlowRenderer#segment}). */
    static void draw(PoseStack ps, VertexConsumer vc, Vec3 origin, List<Vec3> pts, int light) {
        for (int i = 1; i < pts.size(); i++) {
            if (pts.get(i).distanceToSqr(pts.get(i - 1)) < 1e-6) continue;
            FlowRenderer.segment(ps, vc, pts.get(i - 1).subtract(origin), pts.get(i).subtract(origin), HALF, light);
        }
    }

    /**
     * M29.1: the air hose of the air pump in a cabinet: out of the cabinet's side next to the filter hose, up the wall of
     * the cabinet's outlet side beside it, over the rim and down the inside of the glass to the stones.
     */
    public static void renderCabinet(CabinetBlockEntity cab, PoseStack ps, MultiBufferSource buffers) {
        Level level = cab.getLevel();
        if (level == null || !cab.hasAirPump() || !(cab.getBlockState().getBlock() instanceof CabinetBlock)) return; // M69.5: its own hose iff its own pump is there
        TankBlockEntity c = FilterHost.tankOf(level, cab.tankBlockPos());
        if (c == null || c.getTank() == null) return;
        TankData t = c.getTank();
        FilterFlow.Path p = FilterFlow.forCabinet(t, cab);
        if (p == null) return;
        BlockPos pos = cab.getBlockPos();
        Direction out = cab.outletSide().wall(cab.getBlockState().getValue(CabinetBlock.FACING));
        // beside the filter hose: a little along the wall, towards the middle of the cabinet's column
        Direction along = out.getClockWise();
        double sign = (along.getAxis() == Direction.Axis.X ? p.top().x - (pos.getX() + 0.5) : p.top().z - (pos.getZ() + 0.5))
                * (along.getAxisDirection() == Direction.AxisDirection.POSITIVE ? 1 : -1) > 0.05 ? -1 : 1;
        Vec3 off = new Vec3(along.getStepX() * 0.075 * sign, 0, along.getStepZ() * 0.075 * sign);
        Vec3 source = new Vec3(pos.getX() + 0.5 + out.getStepX() * 0.5, pos.getY() + 0.62, pos.getZ() + 0.5 + out.getStepZ() * 0.5).add(off);
        Vec3 in = new Vec3(p.inward().getStepX(), 0, p.inward().getStepZ());
        Vec3 top = p.top().add(off);
        double reach = Math.abs((p.inside().x - p.top().x) + (p.inside().z - p.top().z));
        List<Vec3> pts = new ArrayList<>();
        pts.add(source);
        pts.add(new Vec3(p.bottom().x, source.y, p.bottom().z).add(off));
        pts.add(top);
        pts.add(top.add(in.scale(Math.max(0.12, reach - 0.18))));
        inWater(pts, t);
        int light = LevelRenderer.getLightColor(level, BlockPos.containing(p.top()));
        draw(ps, buffers.getBuffer(RenderTypes.entityCutoutNoCull(TEXTURE)), new Vec3(pos.getX(), pos.getY(), pos.getZ()), pts, light);
    }

    @Override
    public boolean shouldRenderOffScreen() {
        return true;
    }

    public AABB getRenderBoundingBox(AirPumpBlockEntity be) {
        // M76 (U4): the hose's own box (kept with the hose) instead of the pump's column of 32 blocks and the whole tank, looked up anew
        Level level = be.getLevel();
        Hose h = level == null ? null : hose(level, be);
        return h == null ? new AABB(be.getBlockPos()) : h.box();
    }
}
