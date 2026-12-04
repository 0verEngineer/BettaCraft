package org.overengineer.bettacraft.client;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.core.BlockPos;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.overengineer.bettacraft.config.Feature;
import org.overengineer.bettacraft.config.Features;
import org.overengineer.bettacraft.network.TrowelModePayload;
import org.overengineer.bettacraft.platform.client.ClientEvents;
import org.overengineer.bettacraft.platform.client.RenderLevelStageEvent;
import org.overengineer.bettacraft.platform.network.PacketDistributor;
import org.overengineer.bettacraft.tank.interior.InteriorManager;
import org.overengineer.bettacraft.tank.interior.Substrate;
import org.overengineer.bettacraft.tank.interior.trowel.SubstrateTrowelItem;
import org.overengineer.bettacraft.tank.interior.trowel.TrowelArea;
import org.overengineer.bettacraft.tank.interior.trowel.TrowelData;
import org.overengineer.bettacraft.tank.interior.trowel.TrowelMode;

/**
 * M75: the substrate trowel on the client. Shift + mouse wheel with the trowel in a hand changes its mode (the server does it,
 * {@link TrowelModePayload}; the hotbar does not move). While it points at an interior floor block, an outline on the floor
 * shows the area of a click: the square of its mode (clipped to the floor), or for a fill the clicked block and the rectangle a
 * fill stays in ({@link TrowelArea}). Cyan: linked blocks are set; orange: nothing linked, the substrate is removed.
 */
public final class TrowelClient {
    private TrowelClient() {}

    /** Outlines drawn (the smoke checks it). */
    public static volatile int drawn;
    /** The last outline's box (the smoke checks it). */
    public static volatile AABB lastBox;

    public static void init() {
        ClientEvents.MOUSE_SCROLL.add(TrowelClient::onScroll);
        ClientEvents.RENDER_LEVEL.add(TrowelClient::onRenderStage);
    }

    /** The hand holding a trowel (main hand first), or null. */
    static InteractionHand hand(Minecraft mc) {
        if (mc.player == null) return null;
        if (mc.player.getMainHandItem().getItem() instanceof SubstrateTrowelItem) return InteractionHand.MAIN_HAND;
        if (mc.player.getOffhandItem().getItem() instanceof SubstrateTrowelItem) return InteractionHand.OFF_HAND;
        return null;
    }

    /** Whether the player holds a trowel (other shift + wheel uses step back). */
    public static boolean holding() {
        return hand(Minecraft.getInstance()) != null;
    }

    private static boolean onScroll(double dx, double dy) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.gui.screen() != null || !mc.player.isShiftKeyDown()) return false;
        InteractionHand hand = hand(mc);
        if (hand == null || !Features.enabled(Feature.SUBSTRATE_TROWEL)) return false;
        int step = dy > 0 ? -1 : dy < 0 ? 1 : 0; // wheel down: the next (bigger) area
        if (step == 0) return true;
        PacketDistributor.sendToServer(new TrowelModePayload(hand == InteractionHand.OFF_HAND, step));
        return true;
    }

    private static void onRenderStage(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_TRANSLUCENT_BLOCKS) return;
        Minecraft mc = Minecraft.getInstance();
        InteractionHand hand = hand(mc);
        if (hand == null || mc.level == null || !InteriorManager.isInterior(mc.level) || !Features.enabled(Feature.SUBSTRATE_TROWEL)) return;
        if (!(mc.hitResult instanceof BlockHitResult hit) || hit.getType() != HitResult.Type.BLOCK) return;
        BlockPos at = hit.getBlockPos();
        if (!Substrate.isFloor(mc.level.getBlockState(at))) return;
        ItemStack stack = mc.player.getItemInHand(hand);
        TrowelData data = TrowelData.of(stack);
        TrowelMode mode = data.trowelMode();
        boolean removal = data.links().isEmpty();
        float r = removal ? 1F : 0.3F, g = removal ? 0.55F : 0.95F, b = removal ? 0.2F : 1F;
        Vec3 cam = event.getCamera().position();
        PoseStack ps = event.getPoseStack();
        var buffers = org.overengineer.bettacraft.client.render.ImmediateBuffers.shared();
        float lw = mc.getWindow().getAppropriateLineWidth();
        var lines = RenderTypes.lines();
        ps.pushPose();
        ps.translate(-cam.x, -cam.y, -cam.z);
        double y0 = at.getY() + 1.002, y1 = at.getY() + 1.05;
        AABB box;
        if (mode.fill()) {
            TrowelArea area = TrowelArea.forClient();
            AABB limit = new AABB(at.getX() + area.minDx(), y0, at.getZ() + area.minDz(), at.getX() + area.minDx() + area.width(), y1,
                    at.getZ() + area.minDz() + area.depth());
            box(ps, buffers.getBuffer(lines), limit, net.minecraft.util.ARGB.colorFromFloat(0.8F, 1F, 0.8F, 0.2F), lw);
            box = new AABB(at.getX(), y0, at.getZ(), at.getX() + 1, y1, at.getZ() + 1);
        } else {
            // the square, clipped to the floor blocks in it (walls and the next interior are left out)
            int half = (mode.size() - 1) / 2;
            int minX = Integer.MAX_VALUE, minZ = Integer.MAX_VALUE, maxX = Integer.MIN_VALUE, maxZ = Integer.MIN_VALUE;
            BlockPos.MutableBlockPos m = new BlockPos.MutableBlockPos();
            for (int dx = -half; dx <= half; dx++)
                for (int dz = -half; dz <= half; dz++) {
                    m.set(at.getX() + dx, at.getY(), at.getZ() + dz);
                    if (!Substrate.isFloor(mc.level.getBlockState(m))) continue;
                    minX = Math.min(minX, m.getX());
                    maxX = Math.max(maxX, m.getX());
                    minZ = Math.min(minZ, m.getZ());
                    maxZ = Math.max(maxZ, m.getZ());
                }
            box = new AABB(minX, y0, minZ, maxX + 1, y1, maxZ + 1);
        }
        box(ps, buffers.getBuffer(lines), box.inflate(0.002, 0, 0.002), net.minecraft.util.ARGB.colorFromFloat(1F, r, g, b), lw);
        ps.popPose();
        buffers.endBatch(lines);
        drawn++;
        lastBox = box;
    }

    /** The edges of a box as lines (26.x has no LevelRenderer.renderLineBox). */
    private static void box(PoseStack ps, com.mojang.blaze3d.vertex.VertexConsumer vc, AABB b, int color, float width) {
        PoseStack.Pose pose = ps.last();
        net.minecraft.world.phys.shapes.Shapes.create(b.move(-b.minX, -b.minY, -b.minZ)).forAllEdges((x1, y1, z1, x2, y2, z2) -> {
            org.joml.Vector3f n = new org.joml.Vector3f((float) (x2 - x1), (float) (y2 - y1), (float) (z2 - z1)).normalize();
            vc.addVertex(pose, (float) (x1 + b.minX), (float) (y1 + b.minY), (float) (z1 + b.minZ)).setColor(color).setNormal(pose, n).setLineWidth(width);
            vc.addVertex(pose, (float) (x2 + b.minX), (float) (y2 + b.minY), (float) (z2 + b.minZ)).setColor(color).setNormal(pose, n).setLineWidth(width);
        });
    }
}
