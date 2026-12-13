package org.overengineer.bettacraft.client;

import java.awt.image.BufferedImage;
import java.io.File;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.Locale;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.overengineer.bettacraft.client.tank.TankWaterGeometry;
import org.overengineer.bettacraft.client.tank.TankWaterRenderer;
import org.overengineer.bettacraft.plumbing.PipeBundleBlock;
import org.overengineer.bettacraft.registry.ModBlocks;
import org.overengineer.bettacraft.tank.TankBlockEntity;
import org.overengineer.bettacraft.tank.TankInteractions;
import org.overengineer.bettacraft.tank.TankMultiblock;
import org.overengineer.bettacraft.tank.TankStyle;
import org.overengineer.bettacraft.tank.interior.InteriorManager;
import org.overengineer.bettacraft.tank.interior.InteriorRegion;
import org.overengineer.bettacraft.tank.interior.Substrate;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * M65 client smoke ({@code -Psmoketestm65}, NeoForge and Fabric, background window).
 * <ul>
 *     <li>{@code pipes}: a pipe yard: stainless steel and glass pipes (straight, bends, T, cross, up), the four filter lines
 *     with T-pieces, and bundles where the lines come in and leave as single pipes (the step from a bundle's arm to a single
 *     pipe).</li>
 *     <li>{@code wall}: tanks with blocks standing inside against the front glass (a wall in an aquarium with clear glass,
 *     a paludarium's land behind vanilla glass, a wall behind stained glass). Guard: every view three times, without any
 *     water ({@code _dry}), the old way ({@code _old}: the water's side faces where the miniature's blocks are) and M65; on the
 *     blocks at the glass the M65 picture must equal the dry one (no water drawn over them), next to them it must not (the
 *     water is still there). The old way shows the water over the blocks (the red half of the guard).</li>
 * </ul>
 * <ul><li>{@code dock} (Nachtrag 2): a tank with pipes docking on its glass (a filter intake pipe, a bundle with two lines, a steel
 * water pipe, a glass pipe from above) and guards put on from outside: the glass bulkheads outside and inside, and inside the
 * interior the guards joined to their docks. M68 part C: the two-line bundle is a filter's intake and return line (a dock per
 * line, blue and orange, each with its own guard put on at its flange); a bundle of four plain lines docks on the east glass of
 * the upper block, two of its lines run on inside in an interior bundle (along x) and part at its far end (a nozzle, a spray
 * bar), the other two get guards from outside. Views {@code lines_*}: the docks inside, the interior bundle, the miniature.</li></ul>
 * Screenshots {@code bettacraft_m65_<tag>_<pack>_<view>.png} ({@code -Pm65tag}, default {@code run}), packs {@code -Pm65packs}
 * (default none and Complementary Reimagined when Iris is there), summary {@code bettacraft_m65_<tag>_summary.txt}.
 */
final class DevClientSmokeM65 {
    private static final Logger LOGGER = LoggerFactory.getLogger("bettacraft/smoketest");
    private static final String TAG = System.getProperty("bettacraft.smoketest.m65tag", "run");
    private static final String PARTS = System.getProperty("bettacraft.smoketest.m65parts", "pipes,wall,dock");
    private static final String DEFAULT_PACKS = "none,ComplementaryReimagined_r5.10.zip";
    /** The wall tanks: [glass block, style, fill share of the height, what stands at the glass]. */
    private static final Object[][] WALL_TANKS = {
            {"glass", TankStyle.CLEAN, 1.0F, "wall"},
            {"glass", TankStyle.TEXTURED, 0.62F, "land"},
            {"light_blue_stained_glass", TankStyle.TEXTURED, 1.0F, "wall"},
    };
    private static final int WALL_SX = 4, WALL_SY = 3, WALL_SZ = 3;
    /** The patch of blocks against the front glass of a "wall" tank (interior blocks: x0, x1 exclusive, y1 exclusive). */
    private static final int WALL_X0 = 8, WALL_X1 = 36, WALL_Y1 = 30;
    /** The land of the paludarium against the front glass: x from 0 to LAND_X1, up to LAND_Y1 (above the water). */
    private static final int LAND_X1 = 30, LAND_Y1 = 40;

    private record Step(int delay, Runnable action) {}

    private record Cam(double x, double y, double z, float yaw, float pitch, double fov) {}

    private final Minecraft mc = Minecraft.getInstance();
    private final Deque<Step> steps = new ArrayDeque<>();
    private volatile BlockPos origin, yard, dockTank;
    private volatile InteriorRegion dockRegion;
    private final BlockPos[] wall = new BlockPos[WALL_TANKS.length];
    private final List<String> summary = new ArrayList<>();
    private int wait;
    private int problems;
    private volatile boolean built;
    private boolean started;
    private String oldPack;
    private boolean oldEnabled;

    DevClientSmokeM65() {
        then(1, () -> server(this::build));
        then(1, () -> {
            org.overengineer.bettacraft.client.DevHud.setHidden(mc, true);
            mc.options.fovEffectScale().set(0.0);
        });
        then(1, this::rememberIris);
        for (String pack : packs()) {
            String name = shortName(pack);
            then(1, () -> switchPack(pack));
            then(1, () -> time(6000));
            then(200, () -> LOGGER.info("[smoketest] M65 pack {}: shader pack in use {}", pack,
                    org.overengineer.bettacraft.client.interior.IrisCompat.shaderPackInUse()));
            if (PARTS.contains("pipes")) pipeViews(name);
            if (PARTS.contains("wall")) wallViews(name);
            if (PARTS.contains("dock")) dockViews(name);
        }
        then(1, this::restoreIris);
        then(1, () -> time(6000));
        then(40, () -> {
            org.overengineer.bettacraft.client.DevHud.setHidden(mc, false);
            writeSummary();
        });
    }

    int problems() {
        return problems;
    }

    // ------------------------------------------------------------------ pipes

    private void pipeViews(String pack) {
        // overview from the front and above, then close-ups
        then(1, () -> lookAt(yard.getX() + 6, yard.getY() + 9.0, yard.getZ() - 6.0, new Vec3(yard.getX() + 6, yard.getY(), yard.getZ() + 12)));
        then(80, () -> shot(pack, "pipes_overview"));
        // the steel row (z 0) and the glass row (z 4)
        then(1, () -> lookAt(yard.getX() + 3.5, yard.getY() + 2.2, yard.getZ() - 2.8, new Vec3(yard.getX() + 3.5, yard.getY() + 0.5, yard.getZ() + 0.5)));
        then(40, () -> shot(pack, "pipes_steel"));
        then(1, () -> lookAt(yard.getX() + 3.5, yard.getY() + 2.2, yard.getZ() + 1.2, new Vec3(yard.getX() + 3.5, yard.getY() + 0.5, yard.getZ() + 4.5)));
        then(40, () -> shot(pack, "pipes_glass"));
        // the filter lines with T-pieces (z 8..17)
        then(1, () -> lookAt(yard.getX() + 4.5, yard.getY() + 3.2, yard.getZ() + 4.5, new Vec3(yard.getX() + 4.5, yard.getY() + 0.5, yard.getZ() + 12.5)));
        then(40, () -> shot(pack, "pipes_tee"));
        then(1, () -> lookAt(yard.getX() + 4.5, yard.getY() + 1.0, yard.getZ() + 6.6, new Vec3(yard.getX() + 4.5, yard.getY() + 0.5, yard.getZ() + 8.5)));
        then(40, () -> shot(pack, "pipes_tee_close"));
        // the bundles (z 23): single pipes going into a bundle and leaving it
        then(1, () -> lookAt(yard.getX() + 5.5, yard.getY() + 3.2, yard.getZ() + 19.0, new Vec3(yard.getX() + 5.5, yard.getY() + 0.5, yard.getZ() + 23.5)));
        then(40, () -> shot(pack, "pipes_bundle"));
        then(1, () -> lookAt(yard.getX() + 2.6, yard.getY() + 1.1, yard.getZ() + 21.6, new Vec3(yard.getX() + 3.0, yard.getY() + 0.5, yard.getZ() + 23.5)));
        then(40, () -> shot(pack, "pipes_bundle_step"));
        then(1, () -> lookAt(yard.getX() + 1.0, yard.getY() + 1.4, yard.getZ() + 22.0, new Vec3(yard.getX() + 3.0, yard.getY() + 0.5, yard.getZ() + 23.5)));
        then(40, () -> shot(pack, "pipes_bundle_step_side"));
        then(1, () -> lookAt(yard.getX() + 8.5, yard.getY() + 2.4, yard.getZ() + 26.4, new Vec3(yard.getX() + 7.0, yard.getY() + 0.5, yard.getZ() + 23.5)));
        then(40, () -> shot(pack, "pipes_bundle_back"));
    }

    private void buildYard(ServerLevel level) {
        BlockPos y = yard;
        for (BlockPos q : BlockPos.betweenClosed(y.offset(-3, -1, -3), y.offset(20, 6, 29)))
            level.setBlock(q, q.getY() == y.getY() - 1 ? Blocks.SMOOTH_STONE.defaultBlockState() : Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
        Block steel = ModBlocks.STAINLESS_STEEL_PIPE.get(), glass = ModBlocks.GLASS_PIPE.get();
        for (int r = 0; r < 2; r++) {
            Block b = r == 0 ? steel : glass;
            BlockPos o = y.offset(0, 0, r * 4);
            // a straight run, a bend, a T and a cross, a pipe going up
            for (int x = 0; x <= 7; x++) set(level, o.offset(x, 0, 0), b);
            set(level, o.offset(0, 0, 1), b);
            set(level, o.offset(0, 0, 2), b);
            set(level, o.offset(3, 0, 1), b);
            set(level, o.offset(5, 0, 1), b);
            set(level, o.offset(5, 0, -1), b);
            for (int h = 1; h <= 2; h++) set(level, o.offset(7, h, 0), b);
            set(level, o.offset(8, 2, 0), b);
            set(level, o.offset(9, 2, 0), b);
        }
        // the filter lines with T-pieces: four parallel runs (z 8, 11, 14, 17), each with a branch
        Block[] lines = {ModBlocks.STAINLESS_STEEL_PIPE.get(), ModBlocks.STAINLESS_STEEL_PIPE.get(), ModBlocks.STAINLESS_STEEL_PIPE.get(), ModBlocks.STAINLESS_STEEL_PIPE.get()};
        for (int i = 0; i < lines.length; i++) {
            BlockPos o = y.offset(0, 0, 8 + 3 * i);
            for (int x = 0; x <= 8; x++) set(level, o.offset(x, 0, 0), lines[i]);
            set(level, o.offset(4, 0, 1), lines[i]);
        }
        // M68: the rings of the roles: an inlet at the east end of the first run (intake, blue), an outlet at the second (return,
        // orange), both at the third (a short circuit, red); the fourth stays plain, its branch closed with the wrench (a cap)
        var facing = org.overengineer.bettacraft.filter.FilterPartBlock.FACING;
        level.setBlock(y.offset(9, 0, 8), ModBlocks.FILTER_INLET.get().defaultBlockState().setValue(facing, net.minecraft.core.Direction.WEST), Block.UPDATE_ALL);
        level.setBlock(y.offset(9, 0, 11), ModBlocks.FILTER_OUTLET.get().defaultBlockState().setValue(facing, net.minecraft.core.Direction.WEST), Block.UPDATE_ALL);
        level.setBlock(y.offset(9, 0, 14), ModBlocks.FILTER_INLET.get().defaultBlockState().setValue(facing, net.minecraft.core.Direction.WEST), Block.UPDATE_ALL);
        level.setBlock(y.offset(-1, 0, 14), ModBlocks.FILTER_OUTLET.get().defaultBlockState().setValue(facing, net.minecraft.core.Direction.EAST), Block.UPDATE_ALL);
        org.overengineer.bettacraft.plumbing.PipeWrenchItem.setClosed(level, y.offset(4, 0, 17), -1, net.minecraft.core.Direction.SOUTH, true);
        // the bundles: the intake runs along x (z 23); the return comes in from the north at x 3, the waste water from the south
        // at x 4; the return leaves to the south at x 7, the waste water at x 9 to the south, the intake goes on east
        BlockPos o = y.offset(0, 0, 23);
        for (int x = 0; x <= 11; x++) set(level, o.offset(x, 0, 0), ModBlocks.STAINLESS_STEEL_PIPE.get());
        for (int z = -3; z <= -1; z++) set(level, o.offset(3, 0, z), ModBlocks.STAINLESS_STEEL_PIPE.get());
        for (int z = 1; z <= 3; z++) set(level, o.offset(7, 0, z), ModBlocks.STAINLESS_STEEL_PIPE.get());
        for (int x = 3; x <= 7; x++) PipeBundleBlock.addPipe(level, o.offset(x, 0, 0), true, null, null);
        for (int z = 1; z <= 3; z++) set(level, o.offset(4, 0, z), ModBlocks.STAINLESS_STEEL_PIPE.get());
        for (int x = 4; x <= 9; x++) PipeBundleBlock.addPipe(level, o.offset(x, 0, 0), false, null, null); // M68: a glass pipe in the bundles
        for (int z = 1; z <= 3; z++) set(level, o.offset(9, 0, z), ModBlocks.STAINLESS_STEEL_PIPE.get());
        // a T-piece on the intake line inside a bundle and on a single pipe
        set(level, o.offset(1, 0, -1), ModBlocks.STAINLESS_STEEL_PIPE.get());
        // M68: the line along the bundles is an intake line (an inlet at its west end): blue rings on the bundles' arms too
        level.setBlock(o.offset(-1, 0, 0), ModBlocks.FILTER_INLET.get().defaultBlockState().setValue(facing, net.minecraft.core.Direction.EAST), Block.UPDATE_ALL);
        org.overengineer.bettacraft.plumbing.PipeUpdates.flush(level);
        LOGGER.info("[smoketest] M65 pipe yard at {}", y);
    }

    private static void set(ServerLevel level, BlockPos pos, Block b) {
        level.setBlock(pos, b.defaultBlockState(), Block.UPDATE_ALL);
    }

    // ------------------------------------------------------------------ glass bulkheads, docks and guards

    private void dockViews(String pack) {
        BlockPos[] t = new BlockPos[1];
        then(1, () -> t[0] = dockTank);
        then(1, () -> lookAt(t[0].getX() + 1.5, t[0].getY() + 1.3, t[0].getZ() - 2.2, new Vec3(t[0].getX() + 1.5, t[0].getY() + 0.8, t[0].getZ())));
        then(80, () -> shot(pack, "dock_front"));
        then(1, () -> lookAt(t[0].getX() + 0.9, t[0].getY() + 0.7, t[0].getZ() - 0.9, new Vec3(t[0].getX() + 0.5, t[0].getY() + 0.5, t[0].getZ())));
        then(40, () -> shot(pack, "dock_close"));
        then(1, () -> lookAt(t[0].getX() + 1.6, t[0].getY() + 0.9, t[0].getZ() + 0.35, new Vec3(t[0].getX() + 0.5, t[0].getY() + 0.5, t[0].getZ())));
        then(40, () -> shot(pack, "dock_inside_glass"));
        then(1, () -> lookAt(t[0].getX() + 4.4, t[0].getY() + 1.0, t[0].getZ() + 1.0, new Vec3(t[0].getX() + 3, t[0].getY() + 0.5, t[0].getZ() + 1.0)));
        then(40, () -> shot(pack, "dock_side"));
        then(1, () -> lookAt(t[0].getX() + 1.5, t[0].getY() + 3.2, t[0].getZ() + 1.0, new Vec3(t[0].getX() + 1.5, t[0].getY() + 2, t[0].getZ() + 1.0)));
        then(40, () -> shot(pack, "dock_top"));
        // inside the interior: the north dock of the first tank block and its guard
        then(1, () -> server(p -> {
            BlockPos a = dockRegion.toWorld(8, 8, 0);
            p.teleportTo(InteriorManager.interiorLevel(p.level().getServer()), a.getX() + 3.5, a.getY() + 1.0 - p.getEyeHeight(), a.getZ() + 4.0, java.util.Set.of(), 140F, 10F, false);
        }));
        then(80, () -> shot(pack, "dock_interior"));
        then(1, () -> server(p -> {
            BlockPos a = dockRegion.toWorld(8, 8, 0);
            p.teleportTo(InteriorManager.interiorLevel(p.level().getServer()), a.getX() - 2.5, a.getY() + 2.5 - p.getEyeHeight(), a.getZ() + 3.5, java.util.Set.of(), -140F, 30F, false);
        }));
        then(40, () -> shot(pack, "dock_interior_b"));
        // M68 part C: the line docks of the filter bundle (north face of the third block) and of the four-line bundle (east, upper block)
        then(1, () -> server(p -> inside(p, 40.5, 10.5, 6.5, 39.5, 9.0, 0.0)));
        then(80, () -> shot(pack, "lines_filter_docks"));
        then(1, () -> server(p -> inside(p, 41.0, 27.5, 13.5, 45.5, 24.0, 7.5)));
        then(40, () -> shot(pack, "lines_interior_bundle"));
        then(1, () -> server(p -> inside(p, 38.0, 25.5, 2.5, 46.0, 23.5, 8.0)));
        then(40, () -> shot(pack, "lines_east_docks"));
        // back outside: the four flanges on the east glass and the miniature behind it
        then(1, () -> lookAt(t[0].getX() + 4.3, t[0].getY() + 2.6, t[0].getZ() - 1.2, new Vec3(t[0].getX() + 3.0, t[0].getY() + 1.5, t[0].getZ() + 0.5)));
        then(80, () -> shot(pack, "lines_east_flanges"));
        then(1, () -> lookAt(t[0].getX() + 2.85, t[0].getY() + 2.4, t[0].getZ() + 0.45, new Vec3(t[0].getX() + 2.85, t[0].getY() + 1.5, t[0].getZ() + 0.45)));
        then(40, () -> shot(pack, "lines_miniature_top"));
    }

    /** Puts the player into the dock tank's interior at local (x, y, z) (eye height), looking at local (tx, ty, tz). */
    private void inside(ServerPlayer p, double x, double y, double z, double tx, double ty, double tz) {
        BlockPos o = dockRegion.toWorld(0, 0, 0);
        double dx = tx - x, dy = ty - y, dz = tz - z;
        float yaw = (float) Math.toDegrees(Math.atan2(-dx, dz));
        float pitch = (float) -Math.toDegrees(Math.atan2(dy, Math.sqrt(dx * dx + dz * dz)));
        p.teleportTo(InteriorManager.interiorLevel(p.level().getServer()), o.getX() + x, o.getY() + y - p.getEyeHeight(), o.getZ() + z, java.util.Set.of(), yaw, pitch, false);
    }

    private void buildDock(ServerPlayer p, ServerLevel level, ServerLevel in, BlockPos base) {
        clear(level, base.offset(-4, 0, -6), 12, 8, 12);
        for (int x = 0; x < 3; x++) for (int z = 0; z < 2; z++) level.setBlockAndUpdate(base.offset(x, 0, z), Blocks.OAK_PLANKS.defaultBlockState());
        dockTank = base.offset(0, 1, 0);
        TankBlockEntity c = tank(level, p, dockTank, Identifier.withDefaultNamespace("glass"), TankStyle.TEXTURED, 0.8F, "M65 docks", 3, 2, 2);
        InteriorRegion r = InteriorManager.ensureRegion(level, c);
        dockRegion = r;
        for (int x = 0; x < r.sizeX(); x++) for (int z = 0; z < r.sizeZ(); z++)
            Substrate.set(in, new BlockPos(r.originX() + x, InteriorRegion.FLOOR_Y, r.originZ() + z), Blocks.SAND.defaultBlockState(), false);
        BlockPos t = dockTank;
        // north: a filter intake pipe into the first block
        for (int z = -3; z <= -1; z++) set(level, t.offset(0, 0, z), ModBlocks.STAINLESS_STEEL_PIPE.get());
        // M68 part C: a filter north of the third block, its intake line (y 0) and return line (y 1) end in one bundle at its glass
        BlockPos ch = t.offset(2, 0, -4);
        level.setBlock(ch, ModBlocks.FILTER_CHAMBER.get().defaultBlockState(), Block.UPDATE_ALL);
        level.setBlock(ch.above(), ModBlocks.FILTER_CHAMBER.get().defaultBlockState(), Block.UPDATE_ALL);
        level.setBlock(ch.above(2), ModBlocks.FILTER_PUMP_HEAD.get().defaultBlockState(), Block.UPDATE_ALL);
        level.setBlock(ch.south(), ModBlocks.FILTER_INLET.get().defaultBlockState().setValue(org.overengineer.bettacraft.filter.FilterPartBlock.FACING, Direction.SOUTH), Block.UPDATE_ALL);
        level.setBlock(ch.above().south(), ModBlocks.FILTER_OUTLET.get().defaultBlockState().setValue(org.overengineer.bettacraft.filter.FilterPartBlock.FACING, Direction.SOUTH), Block.UPDATE_ALL);
        for (int z = -2; z <= -1; z++) for (int y = 0; y <= 1; y++) set(level, t.offset(2, y, z), ModBlocks.STAINLESS_STEEL_PIPE.get());
        org.overengineer.bettacraft.plumbing.PipeWrenchItem.setClosed(level, t.offset(2, 0, -2), -1, Direction.UP, true);
        org.overengineer.bettacraft.plumbing.PipeWrenchItem.setClosed(level, t.offset(2, 1, -1), -1, Direction.SOUTH, true); // the return line docks below, in the bundle
        PipeBundleBlock.addPipe(level, t.offset(2, 0, -1), true, null, null);
        org.overengineer.bettacraft.plumbing.PipeWrenchItem.setClosed(level, t.offset(2, 0, -1), 0, Direction.UP, true);
        // M68 part C: a bundle of four plain lines into the east glass of the upper block (x 3..5)
        for (int x = 3; x <= 5; x++) {
            set(level, t.offset(x, 1, 0), ModBlocks.STAINLESS_STEEL_PIPE.get());
            for (int i = 0; i < 3; i++) PipeBundleBlock.addPipe(level, t.offset(x, 1, 0), i != 1, null, null);
        }
        // east: a stainless steel water pipe, top: a glass pipe coming down
        for (int x = 3; x <= 5; x++) set(level, t.offset(x, 0, 1), ModBlocks.STAINLESS_STEEL_PIPE.get());
        for (int y = 2; y <= 4; y++) set(level, t.offset(1, y, 1), ModBlocks.GLASS_PIPE.get());
        // the guards behind the filter docks (put on from outside, like a player does)
        org.overengineer.bettacraft.plumbing.interior.TankAnchors.installGuard(level, t, Direction.NORTH, null,
                new net.minecraft.world.item.ItemStack(org.overengineer.bettacraft.registry.ModItems.INTAKE_GUARD.get()), org.overengineer.bettacraft.plumbing.interior.Plumb.INTAKE_GUARD);
        org.overengineer.bettacraft.plumbing.PipeUpdates.flush(level);
        // M68 part C: a guard per line at its flange (slot 0 the intake line, slot 1 the return line)
        guard(level, t.offset(2, 0, 0), Direction.NORTH, 0, true);
        guard(level, t.offset(2, 0, 0), Direction.NORTH, 1, false);
        buildLines(level, in, r, c, t.offset(2, 1, 0));
        LOGGER.info("[smoketest] M65 dock tank at {}", t);
    }

    private static void guard(ServerLevel level, BlockPos member, Direction face, int slot, boolean intake) {
        var kind = intake ? org.overengineer.bettacraft.plumbing.interior.Plumb.INTAKE_GUARD : org.overengineer.bettacraft.plumbing.interior.Plumb.OUTLET_GUARD;
        var item = intake ? org.overengineer.bettacraft.registry.ModItems.INTAKE_GUARD.get() : org.overengineer.bettacraft.registry.ModItems.OUTLET_GUARD.get();
        var res = org.overengineer.bettacraft.plumbing.interior.TankAnchors.installGuard(level, member, face, slot, null, new net.minecraft.world.item.ItemStack(item), kind);
        if (!res.consumesAction()) LOGGER.error("[smoketest] M68 no guard behind slot {} at {} {}", slot, member, face);
    }

    /**
     * M68 part C: the four line docks on the east glass of {@code member}; lines 1 and 2 run on in an interior bundle along x (lanes:
     * line 1 the middle one, line 2 the top one) and part at its west end (a nozzle, a spray bar); lines 3 and 4 get guards from
     * outside.
     */
    private void buildLines(ServerLevel level, ServerLevel in, InteriorRegion r, TankBlockEntity c, BlockPos member) {
        long[] d = new long[4];
        for (int i = 0; i < 4; i++) d[i] = org.overengineer.bettacraft.plumbing.interior.TankAnchors.ensure(level, c, member, Direction.EAST, i);
        for (int i = 0; i < 4; i++) if (d[i] == Long.MIN_VALUE) LOGGER.error("[smoketest] M68 no dock for line {}", i + 1);
        LOGGER.info("[smoketest] M68 east line docks {} {} {} {}", BlockPos.of(d[0]), BlockPos.of(d[1]), BlockPos.of(d[2]), BlockPos.of(d[3]));
        BlockState glass = ModBlocks.INTERIOR_PIPE.get().defaultBlockState();
        int x = BlockPos.getX(d[0]), ya = BlockPos.getY(d[0]), za = BlockPos.getZ(d[0]), yb = BlockPos.getY(d[1]), zb = BlockPos.getZ(d[1]);
        int ry = ya - 1, rz = za + 1; // the run: one below line 1's dock, between the docks
        int x0 = x - 7, x1 = x - 2;
        for (int rx = x0; rx <= x1; rx++) in.setBlock(r.toWorld(rx, ry, rz), glass, Block.UPDATE_ALL);
        for (int rx = x0; rx <= x1; rx++)
            for (int k = 0; k < 2; k++)
                if (org.overengineer.bettacraft.plumbing.interior.InteriorBundleBlock.addPipe(in, r.toWorld(rx, ry, rz), false, null, null, Direction.WEST) < 0)
                    LOGGER.error("[smoketest] M68 no interior bundle at {}", rx);
        // line 1: from its dock down to the run's east end (the middle lane), out of the west end into a nozzle
        in.setBlock(r.toWorld(x - 1, ya, za), glass, Block.UPDATE_ALL);
        in.setBlock(r.toWorld(x - 1, ry, za), glass, Block.UPDATE_ALL);
        in.setBlock(r.toWorld(x - 1, ry, rz), glass, Block.UPDATE_ALL);
        in.setBlock(r.toWorld(x0 - 1, ry, rz), glass, Block.UPDATE_ALL);
        in.setBlock(r.toWorld(x0 - 2, ry, rz), ModBlocks.NOZZLE.get().defaultBlockState().setValue(org.overengineer.bettacraft.plumbing.interior.PlumbingBlock.FACING, Direction.WEST), Block.UPDATE_ALL);
        // line 2: along z to above the run, into its top lane; out of the top at the west end into a spray bar
        for (int xx = x - 1; xx >= x - 3; xx--) in.setBlock(r.toWorld(xx, yb, zb), glass, Block.UPDATE_ALL);
        for (int zz = zb - 1; zz >= rz; zz--) in.setBlock(r.toWorld(x - 3, yb, zz), glass, Block.UPDATE_ALL);
        in.setBlock(r.toWorld(x0, ry + 1, rz), ModBlocks.SPRAY_BAR.get().defaultBlockState().setValue(org.overengineer.bettacraft.plumbing.interior.PlumbingBlock.FACING, Direction.WEST), Block.UPDATE_ALL);
        var n1 = org.overengineer.bettacraft.plumbing.interior.InteriorPlumbing.net(r, d[0]);
        var n2 = org.overengineer.bettacraft.plumbing.interior.InteriorPlumbing.net(r, d[1]);
        if (n1.outflows().size() != 1 || n2.outflows().size() != 1 || n1.passThrough() || n2.passThrough())
            LOGGER.error("[smoketest] M68 the interior bundle does not carry the two lines apart: {} / {}", n1, n2);
        guard(level, member, Direction.EAST, 2, true);
        guard(level, member, Direction.EAST, 3, false);
    }

    // ------------------------------------------------------------------ water at blocks against the glass

    private void wallViews(String pack) {
        for (int t = 0; t < WALL_TANKS.length; t++) {
            final int ti = t;
            String kind = (String) WALL_TANKS[t][3] + t;
            for (double d : new double[] {3.2, 8, 20}) {
                String view = "wall_" + kind + "_front_" + (int) d;
                wallShot(pack, view, ti, () -> {
                    BlockPos m = wall[ti];
                    lookAt(m.getX() + WALL_SX / 2.0, m.getY() + 1.2, m.getZ() - d, new Vec3(m.getX() + WALL_SX / 2.0, m.getY() + 1.2, m.getZ()));
                });
            }
            String view = "wall_" + kind + "_oblique";
            wallShot(pack, view, ti, () -> {
                BlockPos m = wall[ti];
                lookAt(m.getX() - 1.6, m.getY() + 2.0, m.getZ() - 3.6, new Vec3(m.getX() + 1.5, m.getY() + 1.0, m.getZ()));
            });
        }
    }

    /**
     * Every view three times: no water ({@code _dry}), the old way ({@code _old}) and M65. On the blocks at the glass (inside a
     * margin) M65 must equal the dry picture; beside them, where the water is, M65 must differ from it.
     */
    private void wallShot(String pack, String view, int tank, Runnable aim) {
        Cam[] cam = new Cam[1];
        String[] modes = {"dry", "old", "new", "dry2"};
        for (String mode : modes) {
            String v = mode.equals("new") ? view : view + "_" + mode;
            // the camera set again for every picture (a client that drifted between two pictures compared different views)
            then(1, aim);
            then(1, () -> {
                TankWaterRenderer.hiddenForTest = mode.startsWith("dry");
                TankWaterGeometry.oldSideInsetForTest = mode.equals("old");
                mc.levelExtractor.allChanged();
            });
            then(60, () -> {
                cam[0] = new Cam(mc.player.getX(), mc.player.getEyeY(), mc.player.getZ(), mc.player.getYRot(), mc.player.getXRot(), mc.options.fov().get());
                shot(pack, v);
            });
        }
        then(1, () -> {
            TankWaterRenderer.hiddenForTest = false;
            TankWaterGeometry.oldSideInsetForTest = false;
            mc.levelExtractor.allChanged();
        });
        then(20, () -> {
            double[] old = compare(pack, view, view + "_old", tank, cam[0]);
            double[] now = compare(pack, view, view, tank, cam[0]);
            double[] noise = compare(pack, view, view + "_dry2", tank, cam[0]);
            if (old == null || now == null || noise == null) {
                problems++;
                guard(false, "wall " + pack + " " + view + ": pictures missing");
                return;
            }
            if (now[0] < 0) {
                guard(true, "wall " + pack + " " + view + ": not checked (the blocks are too small on screen)");
                return;
            }
            if (old[0] >= 0 && old[0] < 5) {
                // the water does not show on the blocks even the old way (a shader pack that draws the water almost clear there)
                guard(true, String.format(Locale.ROOT, "wall %s %s: not checked (the water shows on the blocks neither way: old way %.2f %%, now %.2f %%)",
                        pack, view, old[0], now[0]));
                return;
            }
            // on the blocks: like the dry picture (at most the noise of two dry pictures plus a little), or, with shader packs whose
            // light and shadows change with the water around (BSL), at least ten times cleaner than the old way; beside them: water.
            // M79.9 (2c): the water now lies in the plane of the blocks at the glass; the miniature's polygon offset keeps it off them
            // (the old way: drawn without the offset, the water wins and tints them)
            boolean blocks = now[0] <= 1.0 + 2 * noise[0] || now[0] <= 6.0 && now[0] <= old[0] * 0.1;
            boolean water = now[1] < 0 || now[1] >= 20;
            boolean ok = blocks && water;
            if (!ok) problems++;
            String line = String.format(Locale.ROOT, "%s wall %s %s: on the blocks at the glass %.2f %% differ from no water (old way %.2f %%, noise %.2f %%), "
                    + "the water beside them %.2f %% (old way %.2f %%)", ok ? "PASS" : "FAIL", pack, view, now[0], old[0], noise[0], now[1], old[1]);
            summary.add(line);
            LOGGER.info("[smoketest] M65 guard {}", line);
        });
    }

    /**
     * {share of the pixels on the blocks at the glass that differ from the dry picture, the same beside them in the water}
     * (percent; -1 when the area is too small on screen), null when a picture is missing.
     */
    private double[] compare(String pack, String view, String test, int tank, Cam cam) {
        File dir = new File(mc.gameDirectory, "screenshots");
        BufferedImage ref, img;
        try {
            ref = javax.imageio.ImageIO.read(new File(dir, "bettacraft_m65_" + TAG + "_" + pack + "_" + view + "_dry.png"));
            img = javax.imageio.ImageIO.read(new File(dir, "bettacraft_m65_" + TAG + "_" + pack + "_" + test + ".png"));
        } catch (java.io.IOException e) {
            return null;
        }
        if (ref == null || img == null || ref.getWidth() != img.getWidth() || ref.getHeight() != img.getHeight()) return null;
        BlockPos m = wall[tank];
        boolean land = WALL_TANKS[tank][3].equals("land");
        double z = m.getZ() + 0.02, u = 1 / 16.0, in = 2.5 * u;
        double fillTop = m.getY() + WALL_SY * (float) WALL_TANKS[tank][2] - 3 * u;
        // the blocks: a margin inside the patch, below the water surface
        double bx0 = m.getX() + (land ? 0 : WALL_X0) * u + in, bx1 = m.getX() + (land ? LAND_X1 : WALL_X1) * u - in;
        double by0 = m.getY() + in, by1 = Math.min(m.getY() + (land ? LAND_Y1 : WALL_Y1) * u - in, fillTop);
        // the water: right of the patch, the same height
        double wx0 = m.getX() + (land ? LAND_X1 : WALL_X1) * u + in, wx1 = Math.min(wx0 + 1.5, m.getX() + WALL_SX - in);
        return new double[] {share(img, ref, cam, bx0, by0, bx1, by1, z), share(img, ref, cam, wx0, by0, wx1, by1, z)};
    }

    private static double share(BufferedImage img, BufferedImage ref, Cam cam, double x0, double y0, double x1, double y1, double z) {
        int[][] c = {project(img, cam, x0, y0, z), project(img, cam, x1, y0, z), project(img, cam, x1, y1, z), project(img, cam, x0, y1, z)};
        for (int[] p : c) if (p == null) return -1;
        int px0 = Integer.MAX_VALUE, px1 = Integer.MIN_VALUE, py0 = Integer.MAX_VALUE, py1 = Integer.MIN_VALUE;
        for (int[] p : c) {
            px0 = Math.min(px0, p[0]);
            px1 = Math.max(px1, p[0]);
            py0 = Math.min(py0, p[1]);
            py1 = Math.max(py1, p[1]);
        }
        long n = 0, differ = 0;
        for (int y = py0; y <= py1; y++) for (int x = px0; x <= px1; x++) {
            if (!inside(c, x, y)) continue;
            n++;
            if (Math.abs(luma(img, x, y) - luma(ref, x, y)) > 6 || colourDiff(img, ref, x, y) > 14) differ++;
        }
        if (n < 150) return -1;
        return differ * 100.0 / n;
    }

    private static int colourDiff(BufferedImage a, BufferedImage b, int x, int y) {
        int p = a.getRGB(x, y), q = b.getRGB(x, y);
        return Math.max(Math.abs((p >> 16 & 255) - (q >> 16 & 255)), Math.max(Math.abs((p >> 8 & 255) - (q >> 8 & 255)), Math.abs((p & 255) - (q & 255))));
    }

    private static boolean inside(int[][] c, int x, int y) {
        int sign = 0;
        for (int i = 0; i < 4; i++) {
            int[] a = c[i], b = c[(i + 1) % 4];
            long cross = (long) (b[0] - a[0]) * (y - a[1]) - (long) (b[1] - a[1]) * (x - a[0]);
            int sg = cross > 0 ? 1 : cross < 0 ? -1 : 0;
            if (sg == 0) continue;
            if (sign == 0) sign = sg;
            else if (sg != sign) return false;
        }
        return true;
    }

    private static double luma(BufferedImage img, int x, int y) {
        int p = img.getRGB(x, y);
        return 0.299 * (p >> 16 & 255) + 0.587 * (p >> 8 & 255) + 0.114 * (p & 255);
    }

    private static int[] project(BufferedImage img, Cam cam, double px, double py, double pz) {
        int w = img.getWidth(), h = img.getHeight();
        double yr = Math.toRadians(cam.yaw()), pr = Math.toRadians(cam.pitch());
        double fX = -Math.sin(yr) * Math.cos(pr), fY = -Math.sin(pr), fZ = Math.cos(yr) * Math.cos(pr);
        double rX = -Math.cos(yr), rY = 0, rZ = -Math.sin(yr);
        double uX = rY * fZ - rZ * fY, uY = rZ * fX - rX * fZ, uZ = rX * fY - rY * fX;
        double k = (h / 2.0) / Math.tan(Math.toRadians(cam.fov()) / 2);
        double dx = px - cam.x(), dy = py - cam.y(), dz = pz - cam.z();
        double zc = dx * fX + dy * fY + dz * fZ;
        if (zc < 0.05) return null;
        double sx = w / 2.0 + (dx * rX + dy * rY + dz * rZ) / zc * k, sy = h / 2.0 - (dx * uX + dy * uY + dz * uZ) / zc * k;
        if (sx < 1 || sy < 1 || sx >= w - 1 || sy >= h - 1) return null;
        return new int[] {(int) Math.round(sx), (int) Math.round(sy)};
    }

    // ------------------------------------------------------------------ scene

    private void build(ServerPlayer p) {
        ServerLevel level = p.level();
        ServerLevel in = InteriorManager.interiorLevel(p.level().getServer());
        level.getGameRules().set(net.minecraft.world.level.gamerules.GameRules.ADVANCE_TIME, false, level.getServer());
        DevClientWorldTour.clearWeather(level);
        origin = p.blockPosition().offset(-20, 0, 180);
        yard = origin.offset(0, 1, 0);
        buildYard(level);
        buildDock(p, level, in, origin.offset(60, 0, 0));
        BlockPos row = origin.offset(30, 0, 0);
        clear(level, row.offset(-4, 0, -24), 30, 10, 30);
        for (int t = 0; t < WALL_TANKS.length; t++) {
            BlockPos base = row.offset(t * 7, 0, 0);
            for (int x = 0; x < WALL_SX; x++) for (int z = 0; z < WALL_SZ; z++) level.setBlockAndUpdate(base.offset(x, 0, z), Blocks.OAK_PLANKS.defaultBlockState());
            wall[t] = base.offset(0, 1, 0);
            TankBlockEntity c = tank(level, p, wall[t], Identifier.withDefaultNamespace((String) WALL_TANKS[t][0]), (TankStyle) WALL_TANKS[t][1],
                    (float) WALL_TANKS[t][2], "M65 " + WALL_TANKS[t][3] + " " + t, WALL_SX, WALL_SY, WALL_SZ);
            InteriorRegion r = InteriorManager.ensureRegion(level, c);
            for (int x = 0; x < r.sizeX(); x++) for (int z = 0; z < r.sizeZ(); z++)
                Substrate.set(in, new BlockPos(r.originX() + x, InteriorRegion.FLOOR_Y, r.originZ() + z), Blocks.SAND.defaultBlockState(), false);
            boolean land = WALL_TANKS[t][3].equals("land");
            BlockState a = land ? Blocks.DIRT.defaultBlockState() : Blocks.GRANITE.defaultBlockState();
            BlockState b = land ? Blocks.COARSE_DIRT.defaultBlockState() : Blocks.POLISHED_GRANITE.defaultBlockState();
            int x0 = land ? 0 : WALL_X0, x1 = land ? LAND_X1 : WALL_X1, y1 = land ? LAND_Y1 : WALL_Y1;
            // one block thick at the front glass, a slope behind it for the land
            for (int x = x0; x < x1; x++) for (int y = 0; y < y1; y++) {
                int depth = land ? Math.max(1, (y1 - y) / 2) : 2;
                for (int z = 0; z < depth && z < r.sizeZ(); z++) in.setBlock(r.toWorld(x, y, z), (x / 4 + y / 4) % 2 == 0 ? a : b, 2);
            }
            // a back wall in the aquarium (the user's case of a wall built into a tank)
            if (!land) for (int x = 0; x < r.sizeX(); x++) for (int y = 0; y < r.sizeY() - 4; y++) in.setBlock(r.toWorld(x, y, r.sizeZ() - 1), Blocks.STONE_BRICKS.defaultBlockState(), 2);
        }
        built = true;
        LOGGER.info("[smoketest] M65 scene at {}: wall tanks {} {} {}", origin, wall[0], wall[1], wall[2]);
    }

    private static void clear(ServerLevel level, BlockPos min, int sx, int sy, int sz) {
        for (int x = 0; x < sx; x++) for (int y = 0; y < sy; y++) for (int z = 0; z < sz; z++) {
            BlockPos pos = min.offset(x, y, z);
            if (!level.getBlockState(pos).isAir()) level.setBlock(pos, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
        }
        for (int x = 0; x < sx; x++) for (int z = 0; z < sz; z++) level.setBlock(min.offset(x, -1, z), Blocks.GRASS_BLOCK.defaultBlockState(), Block.UPDATE_CLIENTS);
    }

    private static TankBlockEntity tank(ServerLevel level, ServerPlayer p, BlockPos min, Identifier glassId, TankStyle style, float fill, String name,
                                        int sx, int sy, int sz) {
        List<BlockPos> blocks = new ArrayList<>();
        for (int y = 0; y < sy; y++) for (int z = 0; z < sz; z++) for (int x = 0; x < sx; x++) blocks.add(min.offset(x, y, z));
        for (BlockPos pos : blocks) {
            level.setBlockAndUpdate(pos, ModBlocks.TANK.get().defaultBlockState());
            if (level.getBlockEntity(pos) instanceof TankBlockEntity be) {
                be.setGlassId(glassId);
                be.setStyle(style);
            }
        }
        for (BlockPos pos : blocks) TankMultiblock.onTankBlockAdded(level, pos, null);
        TankBlockEntity c = TankMultiblock.getController(level, min);
        TankInteractions.changeWater(level, c, (long) (sx * sy * sz * 1000 * fill), 0F);
        c.getTank().setName(name);
        c.getTank().setFront(Direction.NORTH);
        c.getTank().setSignVisible(false);
        c.getTank().setOwner(p.getUUID());
        c.getTank().setWaterTemp(25F);
        c.getTank().setTargetTemp(25F);
        c.markTankChanged();
        return c;
    }

    private void time(long t) {
        server(p -> DevClientWorldTour.clearWeather(p.level()));
        server(p -> org.overengineer.bettacraft.gametest.framework.DevTime.set(p.level(), t));
    }

    // ------------------------------------------------------------------ shader packs (Iris, by reflection; dev only)

    private static List<String> packs() {
        String wanted = System.getProperty("bettacraft.smoketest.m65packs", DEFAULT_PACKS);
        List<String> out = new ArrayList<>();
        boolean iris = irisClass() != null;
        File dir = new File(Minecraft.getInstance().gameDirectory, "shaderpacks");
        for (String s : wanted.split(",")) {
            String pack = s.trim();
            if (pack.isEmpty()) continue;
            if (pack.equals("none")) out.add(pack);
            else if (!iris) LOGGER.info("[smoketest] M65 pack {} skipped: no Iris", pack);
            else if (!new File(dir, pack).exists()) LOGGER.info("[smoketest] M65 pack {} skipped: not in {}", pack, dir);
            else out.add(pack);
        }
        return out;
    }

    private static Class<?> irisClass() {
        try {
            return Class.forName("net.irisshaders.iris.Iris");
        } catch (Throwable t) {
            return null;
        }
    }

    private static Object irisConfig() throws ReflectiveOperationException {
        return irisClass().getMethod("getIrisConfig").invoke(null);
    }

    private void rememberIris() {
        if (irisClass() == null) return;
        try {
            Object cfg = irisConfig();
            Object name = cfg.getClass().getMethod("getShaderPackName").invoke(cfg);
            oldPack = name instanceof java.util.Optional<?> o ? o.map(String::valueOf).orElse("") : String.valueOf(name);
            oldEnabled = (boolean) cfg.getClass().getMethod("areShadersEnabled").invoke(cfg);
        } catch (Throwable t) {
            LOGGER.warn("[smoketest] M65 could not read the Iris config", t);
        }
    }

    private void restoreIris() {
        if (irisClass() == null || oldPack == null) return;
        apply(oldPack.isEmpty() ? null : oldPack, oldEnabled);
    }

    private void switchPack(String pack) {
        if (irisClass() == null) return;
        apply(pack.equals("none") ? null : pack, !pack.equals("none"));
    }

    private void apply(String pack, boolean enabled) {
        try {
            Object cfg = irisConfig();
            if (pack != null) cfg.getClass().getMethod("setShaderPackName", String.class).invoke(cfg, pack);
            cfg.getClass().getMethod("setShadersEnabled", boolean.class).invoke(cfg, enabled);
            cfg.getClass().getMethod("save").invoke(cfg);
            irisClass().getMethod("reload").invoke(null);
        } catch (Throwable t) {
            problems++;
            LOGGER.error("[smoketest] M65 FAIL: could not switch Iris to {} ({})", pack, enabled, t);
        }
    }

    private static String shortName(String pack) {
        if (pack.equals("none")) return "noshader";
        String s = pack.replace(".zip", "").toLowerCase(Locale.ROOT);
        if (s.startsWith("complementaryreimagined")) return "reimagined";
        if (s.startsWith("complementaryunbound")) return "unbound";
        if (s.startsWith("bsl")) return "bsl";
        if (s.startsWith("makeup")) return "makeup";
        return s.replaceAll("[^a-z0-9]+", "_");
    }

    // ------------------------------------------------------------------ helpers

    private void guard(boolean ok, String line) {
        String l = (ok ? "PASS " : "FAIL ") + line;
        summary.add(l);
        LOGGER.info("[smoketest] M65 guard {}", l);
    }

    private void writeSummary() {
        try {
            File dir = new File(mc.gameDirectory, "screenshots");
            java.nio.file.Files.write(new File(dir, "bettacraft_m65_" + TAG + "_summary.txt").toPath(), summary, java.nio.charset.StandardCharsets.UTF_8);
        } catch (java.io.IOException e) {
            LOGGER.warn("[smoketest] M65 summary not written", e);
        }
    }

    private void look(double x, double eyeY, double z, float yaw, float pitch) {
        server(p -> {
            ServerLevel to = InteriorManager.isInterior(p.level()) ? p.level().getServer().overworld() : p.level();
            p.teleportTo(to, x, eyeY - p.getEyeHeight(), z, java.util.Set.of(), yaw, pitch, false);
        });
    }

    private void lookAt(double x, double eyeY, double z, Vec3 target) {
        double dx = target.x - x, dy = target.y - eyeY, dz = target.z - z;
        float yaw = (float) (Math.toDegrees(Math.atan2(dz, dx)) - 90.0);
        float pitch = (float) -Math.toDegrees(Math.atan2(dy, Math.sqrt(dx * dx + dz * dz)));
        look(x, eyeY, z, yaw, pitch);
    }

    private void then(int delay, Runnable action) {
        steps.add(new Step(delay, action));
    }

    /** Returns true when all steps are done. */
    boolean tick() {
        if (mc.player != null && !steps.isEmpty()) {
            mc.player.getAbilities().flying = true;
            mc.player.setDeltaMovement(Vec3.ZERO);
        }
        if (mc.gui.screen() instanceof net.minecraft.client.gui.screens.PauseScreen) mc.gui.setScreen(null);
        if (steps.isEmpty()) return true;
        if (started && !built) return false;
        Step s = steps.peek();
        if (wait < s.delay()) {
            wait++;
            return false;
        }
        steps.poll();
        wait = 0;
        started = true;
        s.action().run();
        return steps.isEmpty();
    }

    private void server(java.util.function.Consumer<ServerPlayer> action) {
        var server = mc.getSingleplayerServer();
        server.execute(() -> action.accept(server.getPlayerList().getPlayers().getFirst()));
    }

    private void shot(String pack, String view) {
        mc.gui.toastManager().clear();
        Screenshot.grab(mc.gameDirectory, "bettacraft_m65_" + TAG + "_" + pack + "_" + view + ".png", mc.gameRenderer.mainRenderTarget(), 1, c -> {});
    }
}
