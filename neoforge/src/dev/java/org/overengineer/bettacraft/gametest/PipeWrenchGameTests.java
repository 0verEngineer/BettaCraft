package org.overengineer.bettacraft.gametest;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import org.overengineer.bettacraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import org.overengineer.bettacraft.gametest.framework.GameTestHolder;
import org.overengineer.bettacraft.gametest.framework.PrefixGameTestTemplate;
import org.overengineer.bettacraft.BettaCraft;
import org.overengineer.bettacraft.plumbing.PipeBlock;
import org.overengineer.bettacraft.plumbing.PipeBlockEntity;
import org.overengineer.bettacraft.plumbing.PipeBundleBlock;
import org.overengineer.bettacraft.plumbing.PipeSlots;
import org.overengineer.bettacraft.plumbing.PipeUpdates;
import org.overengineer.bettacraft.plumbing.PipeWrenchItem;
import org.overengineer.bettacraft.plumbing.Pipes;
import org.overengineer.bettacraft.registry.ModBlocks;
import org.overengineer.bettacraft.registry.ModItems;

/**
 * M80.2 part B GameTests: the pipe wrench from an angle. A ray like a player's look (against the pipe's outline, as the game picks the
 * block) from the front, 45 degrees from the side, from above and from below hits the stub of a closed side (its click box is in
 * the outline now) and the arm of a joined side; every click toggles exactly that side. A click on the core takes the face clicked;
 * the collision keeps no stub. One bundle: the stub of one pipe from several angles, the manifold's face for the nearest pipe.
 */
@GameTestHolder(BettaCraft.MOD_ID)
@PrefixGameTestTemplate(false)
public final class PipeWrenchGameTests {
    private static final String EMPTY = "empty_32x10x32";

    private PipeWrenchGameTests() {}

    /** A point of the block at {@code pos} in pixels. */
    private static Vec3 px(BlockPos pos, double x, double y, double z) {
        return Vec3.atLowerCornerOf(pos).add(x / 16, y / 16, z / 16);
    }

    /** The block hit by a look along {@code dir} at {@code target} (from 2.5 blocks before it), against the outlines. */
    private static BlockHitResult ray(ServerLevel level, ServerPlayer p, Vec3 target, Vec3 dir) {
        Vec3 d = dir.normalize();
        return level.clip(new ClipContext(target.subtract(d.scale(2.5)), target.add(d.scale(0.5)), ClipContext.Block.OUTLINE, ClipContext.Fluid.NONE, p));
    }

    /** A wrench click along {@code dir} at {@code target}; fails unless the ray hits the block at {@code pos}. */
    private static void click(GameTestHelper h, ServerPlayer p, ItemStack wrench, BlockPos pos, Vec3 target, Vec3 dir, String what) {
        BlockHitResult hit = ray(h.getLevel(), p, target, dir);
        h.assertTrue(hit.getType() == HitResult.Type.BLOCK && hit.getBlockPos().equals(pos),
                what + ": the look hits the pipe (" + hit.getType() + " " + hit.getBlockPos() + " " + hit.getLocation() + ")");
        h.assertTrue(wrench.useOn(new UseOnContext(p, InteractionHand.MAIN_HAND, hit)).consumesAction(), what + ": the wrench works");
    }

    private static int closed(ServerLevel level, BlockPos pos) {
        return level.getBlockEntity(pos) instanceof PipeBlockEntity be ? be.closed() : -1;
    }

    /**
     * A line of three steel pipes (x 2..4); the middle one has a closed north side (a stub) and its east arm joins the next pipe.
     * Front, 45 degrees from the side, straight from above, 45 degrees from above and from below: on the stub each opens the north
     * side, on the arm each closes the east side, nothing else changes. The core's top face closes the top; a look at it from an
     * angle then hits the new stub and opens it again. The collision has no stub.
     */
    @GameTest(template = EMPTY, timeoutTicks = 100)
    public static void pipeWrenchHitsStubAndArmFromAnyAngle(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        for (int x = 2; x <= 4; x++) h.setBlock(new BlockPos(x, 3, 3), ModBlocks.STAINLESS_STEEL_PIPE.get().defaultBlockState());
        PipeUpdates.flush(level);
        BlockPos m = h.absolutePos(new BlockPos(3, 3, 3));
        int joined = PipeSlots.bit(Direction.EAST) | PipeSlots.bit(Direction.WEST);
        h.assertTrue(PipeBlock.sides(level.getBlockState(m)) == joined, "the middle pipe joins east and west: " + level.getBlockState(m));
        PipeWrenchItem.setClosed(level, m, -1, Direction.NORTH, true);
        h.assertTrue(level.getBlockState(m).getShape(level, m).bounds().minZ < 6.5 / 16 - 1e-3, "the stub's click box is in the outline");
        h.assertTrue(level.getBlockState(m).getCollisionShape(level, m, CollisionContext.empty()).bounds().minZ > 6.5 / 16 - 1e-3, "but not in the collision");
        ServerPlayer p = MockPlayers.serverPlayer(h);
        try {
            ItemStack wrench = new ItemStack(ModItems.PIPE_WRENCH.get());
            p.setItemInHand(InteractionHand.MAIN_HAND, wrench);
            // the stub on the north side (click box z 2.5..6.5 px, 6..10 px across)
            Object[][] stub = {
                    {"stub from the front", px(m, 8, 8, 4.5), new Vec3(0, 0, 1)},
                    {"stub 45 degrees from the side", px(m, 8, 8, 5), new Vec3(1, 0, 1)},
                    {"stub 45 degrees from the other side", px(m, 8, 8, 5), new Vec3(-1, 0, 1)},
                    {"stub from above", px(m, 8, 8, 4.5), new Vec3(0, -1, 0)},
                    {"stub 45 degrees from above", px(m, 8, 8, 5), new Vec3(0, -1, 1)},
                    {"stub from below", px(m, 8, 8, 4.5), new Vec3(0, 1, 0)},
                    {"stub 45 degrees from below", px(m, 8, 8, 5), new Vec3(0, 1, 1)}};
            for (Object[] c : stub) {
                String what = (String) c[0];
                click(h, p, wrench, m, (Vec3) c[1], (Vec3) c[2], what);
                h.assertTrue(closed(level, m) == 0 && PipeBlock.sides(level.getBlockState(m)) == joined,
                        what + ": the north side opens, nothing else (closed " + closed(level, m) + ", " + level.getBlockState(m) + ")");
                PipeWrenchItem.setClosed(level, m, -1, Direction.NORTH, true);
            }
            // the east arm (x 9.5..16 px, joined to the pipe at x 4)
            Object[][] arm = {
                    {"arm from the front", px(m, 13, 8, 8), new Vec3(0, 0, -1)},
                    {"arm 45 degrees from the side", px(m, 13, 8, 8), new Vec3(-1, 0, -1)},
                    {"arm from above", px(m, 13, 8, 8), new Vec3(0, -1, 0)},
                    {"arm 45 degrees from above", px(m, 13, 8.5, 8), new Vec3(0, -1, -1)},
                    {"arm 45 degrees from below", px(m, 13, 7.5, 8), new Vec3(0, 1, -1)}};
            int north = PipeSlots.bit(Direction.NORTH);
            for (Object[] c : arm) {
                String what = (String) c[0];
                click(h, p, wrench, m, (Vec3) c[1], (Vec3) c[2], what);
                h.assertTrue(closed(level, m) == (north | PipeSlots.bit(Direction.EAST)) && PipeBlock.sides(level.getBlockState(m)) == PipeSlots.bit(Direction.WEST),
                        what + ": the east side closes, nothing else (closed " + closed(level, m) + ", " + level.getBlockState(m) + ")");
                PipeWrenchItem.setClosed(level, m, -1, Direction.EAST, false);
                h.assertTrue(PipeBlock.sides(level.getBlockState(m)) == joined, what + ": joined again");
            }
            // the core's top face (no arm, no stub there): the face clicked
            click(h, p, wrench, m, px(m, 8, 9.5, 8), new Vec3(0, -1, 0), "core from above");
            h.assertTrue(closed(level, m) == (north | PipeSlots.bit(Direction.UP)), "the core's top face closes the top: " + closed(level, m));
            // the same spot from an angle now hits the new stub above the core: open again
            click(h, p, wrench, m, px(m, 8, 9.5, 8), new Vec3(0, -1, 1), "the top stub 45 degrees from above");
            h.assertTrue(closed(level, m) == north, "the top opens again: " + closed(level, m));
        } finally {
            p.level().getServer().getPlayerList().remove(p);
        }
        h.succeed();
    }

    /**
     * A bundle of a steel and a glass pipe (slots 0 and 1) with the glass pipe's top closed: its stub from above, from the front,
     * 45 degrees from the side and from below opens exactly that side; the steel pipe stays as it was. A click on the manifold's
     * face goes to the nearest pipe and the face clicked.
     */
    @GameTest(template = EMPTY, timeoutTicks = 100)
    public static void pipeWrenchHitsBundleStubFromAnyAngle(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        h.setBlock(new BlockPos(8, 3, 8), ModBlocks.STAINLESS_STEEL_PIPE.get().defaultBlockState());
        BlockPos b = h.absolutePos(new BlockPos(8, 3, 8));
        h.assertTrue(PipeBundleBlock.addPipe(level, b, false, null, null) == 1, "a glass pipe into the steel pipe: a bundle");
        PipeUpdates.flush(level);
        PipeWrenchItem.setClosed(level, b, 1, Direction.UP, true);
        int steel = Pipes.slotsAt(level, b)[0];
        h.assertTrue(PipeSlots.closed(Pipes.slotsAt(level, b)[1], Direction.UP), "the glass pipe's top is closed");
        h.assertTrue(level.getBlockState(b).getShape(level, b).bounds().maxY > PipeBundleBlock.HUB_MAX / 16 + 1e-3, "the stub's click box is in the outline");
        h.assertTrue(level.getBlockState(b).getCollisionShape(level, b, CollisionContext.empty()).bounds().maxY < PipeBundleBlock.HUB_MAX / 16 + 1e-3, "but not in the collision");
        ServerPlayer p = MockPlayers.serverPlayer(h);
        try {
            ItemStack wrench = new ItemStack(ModItems.PIPE_WRENCH.get());
            p.setItemInHand(InteractionHand.MAIN_HAND, wrench);
            // slot 1's stub on the top: x and z 7.875..11.375 px, y 11.375..15.375 px
            Object[][] stub = {
                    {"bundle stub from above", px(b, 9.625, 14, 9.625), new Vec3(0, -1, 0)},
                    {"bundle stub from the front", px(b, 9.625, 14, 9.625), new Vec3(0, 0, -1)},
                    {"bundle stub 45 degrees from the side", px(b, 9.625, 14, 9.625), new Vec3(-1, -1, 0)},
                    {"bundle stub 45 degrees from below", px(b, 9.625, 14, 9.625), new Vec3(0, 1, -1)}};
            for (Object[] c : stub) {
                String what = (String) c[0];
                click(h, p, wrench, b, (Vec3) c[1], (Vec3) c[2], what);
                int[] s = Pipes.slotsAt(level, b);
                h.assertTrue(PipeSlots.closed(s[1]) == 0 && s[0] == steel, what + ": the glass pipe's top opens, nothing else");
                PipeWrenchItem.setClosed(level, b, 1, Direction.UP, true);
            }
            // the manifold's south face near the glass pipe's corner: that pipe, the south side
            click(h, p, wrench, b, px(b, 9.875, 9.875, 11), new Vec3(0, 0, -1), "bundle manifold from the front");
            int[] s = Pipes.slotsAt(level, b);
            h.assertTrue(PipeSlots.closed(s[1], Direction.SOUTH) && PipeSlots.closed(s[1], Direction.UP) && s[0] == steel,
                    "the manifold's face: the glass pipe's south side closes");
        } finally {
            p.level().getServer().getPlayerList().remove(p);
        }
        h.succeed();
    }
}
