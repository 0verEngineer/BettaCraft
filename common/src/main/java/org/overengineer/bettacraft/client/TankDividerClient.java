package org.overengineer.bettacraft.client;

import com.mojang.blaze3d.vertex.PoseStack;
import it.unimi.dsi.fastutil.longs.LongArrayFIFOQueue;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import java.util.ArrayList;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.overengineer.bettacraft.platform.client.ClientEvents;
import org.overengineer.bettacraft.platform.client.RenderLevelStageEvent;
import org.overengineer.bettacraft.tank.TankBlockEntity;
import org.overengineer.bettacraft.tank.TankDividerItem;
import org.overengineer.bettacraft.tank.TankSeparation;

/**
 * M80: the seam the tank divider points at, outlined while the player holds it and looks at a tank's glass near an edge: the
 * whole plane of the tank there, red when the click separates it (one tank), green when it joins two separated tanks (the same
 * glass and style). Found from what the client knows: the controller position of each tank block ({@link TankBlockEntity#getControllerPos}).
 * The outline sits a little outside the glass, so it shows round the tank where the plane meets the glass.
 */
public final class TankDividerClient {
    private TankDividerClient() {}

    /** The last outline (the smoke checks it): whether it joins, and its blocks on the clicked side. */
    public static volatile boolean lastJoins;
    public static volatile List<BlockPos> lastCells = List.of();
    public static volatile int drawn;

    public static void init() {
        ClientEvents.RENDER_LEVEL.add(TankDividerClient::onRenderStage);
    }

    static boolean holding(Minecraft mc) {
        return mc.player != null && (mc.player.getMainHandItem().getItem() instanceof TankDividerItem
                || mc.player.getOffhandItem().getItem() instanceof TankDividerItem);
    }

    /** The plane the divider points at now: the blocks on the clicked side, the direction across the seam, and whether it joins. */
    public record Target(List<BlockPos> cells, Direction dir, boolean joins) {}

    @Nullable
    public static Target target(Level level, BlockHitResult hit) {
        BlockPos pos = hit.getBlockPos();
        if (!(level.getBlockEntity(pos) instanceof TankBlockEntity be) || be.getControllerPos() == null) return null;
        Direction d = TankSeparation.seam(pos, hit.getDirection(), hit.getLocation());
        if (d == null) return null;
        if (!(level.getBlockEntity(pos.relative(d)) instanceof TankBlockEntity other) || other.getControllerPos() == null) return null;
        BlockPos mine = be.getControllerPos(), theirs = other.getControllerPos();
        boolean joins = !mine.equals(theirs);
        if (joins && !be.sameMaterial(other)) return null;
        // the blocks of this tank in the clicked layer that face the other side across the plane
        Direction.Axis axis = d.getAxis();
        List<BlockPos> cells = new ArrayList<>();
        LongOpenHashSet seen = new LongOpenHashSet();
        LongArrayFIFOQueue queue = new LongArrayFIFOQueue();
        queue.enqueue(pos.asLong());
        seen.add(pos.asLong());
        while (!queue.isEmpty() && seen.size() < 4096) {
            BlockPos q = BlockPos.of(queue.dequeueLong());
            if (level.getBlockEntity(q.relative(d)) instanceof TankBlockEntity across && theirs.equals(across.getControllerPos())) cells.add(q);
            for (Direction s : Direction.values()) {
                if (s.getAxis() == axis) continue;
                BlockPos n = q.relative(s);
                if (seen.contains(n.asLong())) continue;
                if (level.getBlockEntity(n) instanceof TankBlockEntity nb && mine.equals(nb.getControllerPos())) {
                    seen.add(n.asLong());
                    queue.enqueue(n.asLong());
                }
            }
        }
        return cells.isEmpty() ? null : new Target(cells, d, joins);
    }

    private static void onRenderStage(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_TRANSLUCENT_BLOCKS) return;
        Minecraft mc = Minecraft.getInstance();
        if (!holding(mc) || mc.level == null || !TankSeparation.enabled()) return;
        if (!(mc.hitResult instanceof BlockHitResult hit) || hit.getType() != HitResult.Type.BLOCK) return;
        Target t = target(mc.level, hit);
        if (t == null) return;
        float r = t.joins() ? 0.3F : 1F, g = t.joins() ? 1F : 0.25F, b = t.joins() ? 0.35F : 0.2F;
        Direction d = t.dir();
        Vec3 cam = event.getCamera().position();
        PoseStack ps = event.getPoseStack();
        var buffers = org.overengineer.bettacraft.client.render.ImmediateBuffers.shared();
        float lw = mc.getWindow().getAppropriateLineWidth();
        ps.pushPose();
        ps.translate(-cam.x, -cam.y, -cam.z);
        for (BlockPos q : t.cells()) {
            double c = q.get(d.getAxis()) + (d.getAxisDirection() == Direction.AxisDirection.POSITIVE ? 1 : 0);
            // a thin slab on the plane, a little larger than the block, so its edges show outside the glass
            AABB box = switch (d.getAxis()) {
                case X -> new AABB(c - 0.03, q.getY() - 0.02, q.getZ() - 0.02, c + 0.03, q.getY() + 1.02, q.getZ() + 1.02);
                case Y -> new AABB(q.getX() - 0.02, c - 0.03, q.getZ() - 0.02, q.getX() + 1.02, c + 0.03, q.getZ() + 1.02);
                case Z -> new AABB(q.getX() - 0.02, q.getY() - 0.02, c - 0.03, q.getX() + 1.02, q.getY() + 1.02, c + 0.03);
            };
            box(ps, buffers.getBuffer(RenderTypes.lines()), box, net.minecraft.util.ARGB.colorFromFloat(1F, r, g, b), lw);
        }
        ps.popPose();
        buffers.endBatch(RenderTypes.lines());
        drawn++;
        lastJoins = t.joins();
        lastCells = t.cells();
    }

    /** Ports: the outline of a box (LevelRenderer.renderLineBox of 1.21.1), as TrowelClient draws it. */
    private static void box(PoseStack ps, com.mojang.blaze3d.vertex.VertexConsumer vc, AABB b, int color, float width) {
        PoseStack.Pose pose = ps.last();
        net.minecraft.world.phys.shapes.Shapes.create(b.move(-b.minX, -b.minY, -b.minZ)).forAllEdges((x1, y1, z1, x2, y2, z2) -> {
            org.joml.Vector3f n = new org.joml.Vector3f((float) (x2 - x1), (float) (y2 - y1), (float) (z2 - z1)).normalize();
            vc.addVertex(pose, (float) (x1 + b.minX), (float) (y1 + b.minY), (float) (z1 + b.minZ)).setColor(color).setNormal(pose, n).setLineWidth(width);
            vc.addVertex(pose, (float) (x2 + b.minX), (float) (y2 + b.minY), (float) (z2 + b.minZ)).setColor(color).setNormal(pose, n).setLineWidth(width);
        });
    }
}
