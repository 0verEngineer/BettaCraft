package org.overengineer.bettacraft.client;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.Locale;
import java.util.function.Consumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import org.overengineer.bettacraft.client.tank.TankWaterGeometry;
import org.overengineer.bettacraft.critters.Critter;
import org.overengineer.bettacraft.critters.CritterGenes;
import org.overengineer.bettacraft.critters.CritterMovement;
import org.overengineer.bettacraft.critters.CritterSpecies;
import org.overengineer.bettacraft.critters.TankCritters;
import org.overengineer.bettacraft.critters.TankTerrain;
import org.overengineer.bettacraft.registry.ModBlocks;
import org.overengineer.bettacraft.tank.TankBlockEntity;
import org.overengineer.bettacraft.tank.TankData;
import org.overengineer.bettacraft.tank.TankInteractions;
import org.overengineer.bettacraft.tank.TankMultiblock;
import org.overengineer.bettacraft.tank.TankStyle;
import org.overengineer.bettacraft.tank.interior.InteriorManager;
import org.overengineer.bettacraft.tank.interior.InteriorRegion;
import org.overengineer.bettacraft.tank.interior.Substrate;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * M79.9 client smoke ({@code -Psmoketestm799}, NeoForge and Fabric, background window): small animals on the glass. Three
 * 4 x 2 x 3 tanks (clear glass with a sand substrate, textured glass with the substrate, textured glass with a bare floor),
 * each with snails and shrimp on all four glass walls (low at the substrate, in the middle, close to the corners), on the floor
 * at the substrate's edge, one dead on the glass and one dead shrimp on the floor; on the west glass of the first tank one
 * snail steps onto the glass and one off it (a frame sequence). The animals are put where 1.66.0 put them (the pivot at the
 * substrate on the glass, at the old glass plane); the server's next step moves them where the movement wants them. Guards
 * (server, after the steps): every animal on the glass lies behind the water's side face, its body above the substrate and
 * below the surface and clear of the side glass; a dead one is off the glass. Pictures {@code bettacraft_m799_<tag>_*.png}
 * ({@code -Pm799tag}, default {@code run}): each glass from outside, from above along it, the corners, the substrate edge from
 * above. The scene compiles against 1.66.0 too (only APIs it had), so the same pictures are made for the comparison.
 */
final class DevClientSmokeM799 {
    private static final Logger LOGGER = LoggerFactory.getLogger("bettacraft/smoketest");
    private static final String TAG = System.getProperty("bettacraft.smoketest.m799tag", "run");
    /** {@code -Pm799parts}: climbers (the animals on the glass), tub (the larva tub's water), edge (the substrate at the glass). */
    private static final String PARTS = System.getProperty("bettacraft.smoketest.m799parts", "climbers,tub,edge");
    /** {@code -Pm799pack=<pack.zip>} (with {@code -Pshaders}): the scene with this Iris shader pack. */
    private static final String PACK = System.getProperty("bettacraft.smoketest.m799pack", "");

    private record Step(int delay, Runnable action) {}

    private final Minecraft mc = Minecraft.getInstance();
    private final Deque<Step> steps = new ArrayDeque<>();
    private int wait, problems;
    /** Min corners of the three tanks (set by the server thread). */
    private final List<BlockPos> tanks = new ArrayList<>();
    /** Point 2b: the substrate edge tanks (clear glass on sand, on gravel, a clear paludarium with land at the glass; textured glass on sand). */
    private final List<BlockPos> edgeTanks = new ArrayList<>();
    private volatile boolean built;

    DevClientSmokeM799() {
        LOGGER.info("[smoketest] M79.9 climbers scene, tag {}", TAG);
        then(1, () -> server(this::build));
        then(1, new Runnable() {
            int n;

            @Override
            public void run() {
                if (!built && n++ < 600) steps.addFirst(new Step(1, this));
            }
        });
        then(1, () -> {
            org.overengineer.bettacraft.client.DevHud.setHidden(mc, true);
            mc.options.fovEffectScale().set(0.0);
            mc.options.cloudStatus().set(net.minecraft.client.CloudStatus.OFF);
        });
        if (!PACK.isEmpty()) {
            then(1, () -> iris(PACK.equals("none") ? null : PACK, !PACK.equals("none")));
            then(120, () -> {});
        }
        // the server's steps put the animals where the movement wants them (or leave them, 1.66.0): three seconds
        then(80, () -> server(this::guards));
        then(40, () -> {});
        if (PARTS.contains("climbers")) {
            expand(this::views);
            expand(this::transition);
        }
        if (PARTS.contains("tub")) expand(this::tubColour);
        if (PARTS.contains("edge")) expand(this::edgeViews);
        if (!PACK.isEmpty()) then(1, () -> {
            if (oldPack != null) iris(oldPack.isEmpty() ? null : oldPack, oldEnabled);
        });
        then(5, () -> LOGGER.info("[smoketest] M79.9 climbers done: {} problem(s)", problems));
    }

    // ------------------------------------------------------------------ views

    private void views() {
        String[] names = {"clean_sand", "textured_sand", "textured_bare"};
        for (int i = 0; i < tanks.size(); i++) {
            BlockPos m = tanks.get(i);
            String n = names[i];
            double x0 = m.getX(), y0 = m.getY(), z0 = m.getZ();
            then(1, () -> look(x0 + 2, y0 + 1, z0 - 2.5, 0F, 10F));
            then(60, () -> {});
            // each glass from outside, close
            view(n + "_north", x0 + 2, y0 + 0.7, z0 - 1.4, 0F, 12F);
            view(n + "_south", x0 + 2, y0 + 0.7, z0 + 3 + 1.4, 180F, 12F);
            view(n + "_west", x0 - 1.4, y0 + 0.7, z0 + 1.5, -90F, 12F);
            view(n + "_east", x0 + 4 + 1.4, y0 + 0.7, z0 + 1.5, 90F, 12F);
            // down along the north and west glass from just above the rim (the animals' backs, the substrate edge, the gap)
            view(n + "_rim_north", x0 + 2, y0 + 2.45, z0 + 0.05, 0F, 72F);
            view(n + "_rim_west", x0 + 0.05, y0 + 2.45, z0 + 1.5, -90F, 72F);
            // the bottom corners from outside, the north-west and south-east
            view(n + "_corner_nw", x0 - 0.55, y0 + 0.45, z0 - 0.55, -45F, 18F);
            view(n + "_corner_se", x0 + 4.55, y0 + 0.45, z0 + 3.55, 135F, 18F);
            // the north bottom edge at the height of the substrate, very close
            view(n + "_edge", x0 + 1.2, y0 + 0.2, z0 - 0.45, 0F, 8F);
            // the whole tank from above at an angle
            view(n + "_top", x0 + 2, y0 + 4.2, z0 - 1.6, 0F, 55F);
        }
    }

    private void view(String name, double x, double eyeY, double z, float yaw, float pitch) {
        then(1, () -> look(x, eyeY, z, yaw, pitch));
        then(14, () -> shot(name));
    }

    /** A snail steps onto the west glass of the first tank, another off it: frames every four ticks. */
    private void transition() {
        BlockPos m = tanks.get(0);
        then(1, () -> look(m.getX() - 1.3, m.getY() + 0.55, m.getZ() + 1.5, -90F, 10F));
        then(30, () -> server(p -> stage(p, m)));
        for (int i = 0; i < 16; i++) {
            int k = i;
            then(4, () -> shot(String.format(Locale.ROOT, "transition_%02d", k)));
        }
    }

    /**
     * M79.9 (7): the larva tub's water, clear until the first organic matter and green from then on (the artemia hatchery beside
     * it as it was). Pictures {@code tub_clear} and {@code tub_fouled}; guard: the block state says so (read by name, so the scene
     * compiles against 1.66.0 too).
     */
    private void tubColour() {
        BlockPos m = tanks.get(0);
        BlockPos tub = m.offset(-3, 0, -4), hatch = m.offset(-1, 0, -4);
        then(1, () -> server(p -> {
            ServerLevel level = p.level();
            level.setBlockAndUpdate(tub, ModBlocks.LARVA_TUB.get().defaultBlockState());
            level.setBlockAndUpdate(hatch, ModBlocks.ARTEMIA_HATCHERY.get().defaultBlockState());
            if (level.getBlockEntity(tub) instanceof org.overengineer.bettacraft.food.CultureTubBlockEntity t) t.setWater(1000);
            if (level.getBlockEntity(hatch) instanceof org.overengineer.bettacraft.food.CultureTubBlockEntity t) t.setWater(1000);
        }));
        then(1, () -> look(tub.getX() + 1.5, tub.getY() + 2.2, tub.getZ() - 1.2, 0F, 50F));
        then(40, () -> shot("tub_clear"));
        then(1, () -> server(p -> {
            if (fouled(p.level(), tub)) problem("the new larva tub's water is green");
            if (p.level().getBlockEntity(tub) instanceof org.overengineer.bettacraft.food.CultureTubBlockEntity t) {
                t.automation().insertItem(org.overengineer.bettacraft.food.CultureTubBlockEntity.INPUT, new net.minecraft.world.item.ItemStack(
                        net.minecraft.world.item.Items.WHEAT), false);
            }
        }));
        then(30, () -> shot("tub_fouled"));
        then(1, () -> server(p -> {
            if (!fouled(p.level(), tub)) problem("the larva tub's water did not turn green with organic matter");
            if (fouled(p.level(), hatch)) problem("the hatchery's water is marked green");
        }));
    }

    /**
     * Point 2b: the substrate (and the paludarium's land) at the glass against the water: from the side at the substrate, from
     * above at the rim, at the corners at a flat angle, close; {@code edge_<tank>_<view>} (no animals in these tanks).
     */
    private void edgeViews() {
        // the user: clear glass (TankStyle.CLEAN, as the landscape media) shows the strip; textured glass only as a second row
        String[] names = {"clear_sand", "clear_gravel", "clear_paludarium", "textured_sand", "clear_single"};
        for (int i = 0; i < edgeTanks.size(); i++) {
            BlockPos m = edgeTanks.get(i);
            String n = "edge_" + names[i];
            double x0 = m.getX(), y0 = m.getY(), z0 = m.getZ();
            then(1, () -> look(x0 + 2, y0 + 1, z0 - 2.5, 0F, 10F));
            then(60, () -> {});
            if (i == 4) {
                // the one-block tank, at the user's three angles (2c) and from the side
                view(n + "_front_above", x0 + 0.5, y0 + 1.55, z0 - 0.75, 0F, 52F);
                view(n + "_corner_above", x0 - 0.5, y0 + 1.55, z0 - 0.5, -45F, 50F);
                view(n + "_below", x0 + 0.5, y0 - 0.85, z0 + 0.5, 0F, -90F);
                view(n + "_side", x0 + 0.5, y0 + 0.2, z0 - 0.6, 0F, 15F);
                continue;
            }
            // M79.9 (2c): the user's angles: the front from above at an angle, the corner from above, from below through the bottom
            view(n + "_front_above", x0 + 2, y0 + 2.7, z0 - 1.0, 0F, 45F);
            view(n + "_corner_above", x0 - 0.8, y0 + 2.7, z0 - 0.8, -45F, 45F);
            view(n + "_below", x0 + 1.5, y0 - 1.3, z0 + 1.0, 0F, -90F);
            view(n + "_side", x0 + 1.5, y0 + 0.25, z0 - 0.5, 0F, 20F);
            view(n + "_side_close", x0 + 1.2, y0 + 0.16, z0 - 0.22, 0F, 30F);
            view(n + "_rim", x0 + 2, y0 + 2.45, z0 + 0.05, 0F, 72F);
            view(n + "_rim_close", x0 + 1.5, y0 + 2.2, z0 - 0.02, 0F, 80F);
            view(n + "_corner", x0 - 0.45, y0 + 0.3, z0 - 0.45, -45F, 22F);
            view(n + "_corner_flat", x0 - 0.9, y0 + 0.2, z0 + 0.04, -88F, 8F);
            view(n + "_top", x0 + 2, y0 + 4.2, z0 - 1.6, 0F, 55F);
            if (i == 2) {
                // the land at the glass above and below the water line
                view(n + "_waterline", x0 + 1.0, y0 + 0.95, z0 - 0.7, 0F, 12F);
                view(n + "_waterline_close", x0 + 0.8, y0 + 0.9, z0 - 0.3, 0F, 12F);
            }
        }
    }

    private String oldPack;
    private boolean oldEnabled;

    /** Switches Iris (when installed) to a pack; the first call remembers the old settings (as the M79.6 perf scene). */
    private void iris(String pack, boolean enabled) {
        Class<?> c;
        try {
            c = Class.forName("net.irisshaders.iris.Iris");
        } catch (Throwable t) {
            return;
        }
        try {
            Object cfg = c.getMethod("getIrisConfig").invoke(null);
            if (oldPack == null) {
                Object name = cfg.getClass().getMethod("getShaderPackName").invoke(cfg);
                oldPack = name instanceof java.util.Optional<?> o ? o.map(String::valueOf).orElse("") : String.valueOf(name);
                oldEnabled = (boolean) cfg.getClass().getMethod("areShadersEnabled").invoke(cfg);
            }
            if (pack != null) cfg.getClass().getMethod("setShaderPackName", String.class).invoke(cfg, pack);
            cfg.getClass().getMethod("setShadersEnabled", boolean.class).invoke(cfg, enabled);
            cfg.getClass().getMethod("save").invoke(cfg);
            c.getMethod("reload").invoke(null);
            LOGGER.info("[smoketest] M79.9 Iris pack {} ({})", pack, enabled);
        } catch (Throwable t) {
            LOGGER.warn("[smoketest] M79.9 could not switch Iris to {}", pack, t);
        }
    }

    private static boolean fouled(ServerLevel level, BlockPos pos) {
        var s = level.getBlockState(pos);
        var prop = s.getBlock().getStateDefinition().getProperty("fouled");
        return prop != null && Boolean.TRUE.equals(s.getValue(prop));
    }

    // ------------------------------------------------------------------ the scene

    private void build(ServerPlayer p) {
        ServerLevel level = p.level();
        ServerLevel in = InteriorManager.interiorLevel(p.level().getServer());
        level.getGameRules().set(net.minecraft.world.level.gamerules.GameRules.ADVANCE_TIME, false, level.getServer());
        org.overengineer.bettacraft.gametest.framework.DevTime.set(level, 6000);
        DevClientWorldTour.clearWeather(level);
        BlockPos origin = p.blockPosition().offset(-8, 0, 24);
        for (int x = -4; x < 32; x++)
            for (int z = -6; z < 12; z++) {
                for (int y = 1; y < 10; y++) {
                    BlockPos q = origin.offset(x, y, z);
                    if (!level.getBlockState(q).isAir()) level.setBlock(q, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
                }
                level.setBlock(origin.offset(x, 0, z), Blocks.SMOOTH_STONE.defaultBlockState(), Block.UPDATE_CLIENTS);
            }
        Object[][] kinds = {{TankStyle.CLEAN, true}, {TankStyle.TEXTURED, true}, {TankStyle.TEXTURED, false}};
        for (int i = 0; i < kinds.length; i++) {
            BlockPos min = origin.offset(i * 9, 1, 0);
            TankBlockEntity c = tank(level, p, min, (TankStyle) kinds[i][0]);
            InteriorRegion r = InteriorManager.ensureRegion(level, c);
            if ((Boolean) kinds[i][1]) {
                for (int x = 0; x < r.sizeX(); x++)
                    for (int z = 0; z < r.sizeZ(); z++) {
                        Substrate.set(in, new BlockPos(r.originX() + x, InteriorRegion.FLOOR_Y, r.originZ() + z), Blocks.SAND.defaultBlockState(), false);
                        for (int y = 0; y < 2; y++) in.setBlock(r.toWorld(x, y, z), Blocks.SAND.defaultBlockState(), 2);
                    }
            }
            tanks.add(min);
        }
        // point 2b: the substrate edge tanks, south of the climbers (no animals)
        // M79.9 (2c): two blocks above the floor (the user's view from below through the bottom), and a one-block tank like his
        for (int i = 0; i < 5; i++) {
            BlockPos min = i < 4 ? origin.offset(i * 7, 3, 6) : origin.offset(29, 3, 6);
            TankBlockEntity c = i < 4 ? tank(level, p, min, i < 3 ? TankStyle.CLEAN : TankStyle.TEXTURED) : tank(level, p, min, TankStyle.CLEAN, 1, 1, 1);
            InteriorRegion r = InteriorManager.ensureRegion(level, c);
            var ground = i == 1 ? Blocks.GRAVEL.defaultBlockState() : i == 4 ? Blocks.COARSE_DIRT.defaultBlockState() : Blocks.SAND.defaultBlockState();
            for (int x = 0; x < r.sizeX(); x++)
                for (int z = 0; z < r.sizeZ(); z++) {
                    Substrate.set(in, new BlockPos(r.originX() + x, InteriorRegion.FLOOR_Y, r.originZ() + z), ground, false);
                    for (int y = 0; y < 3; y++) in.setBlock(r.toWorld(x, y, z), ground, 2);
                }
            if (i == 2) {
                // a paludarium: half the water, land in the west half up to a block and a half, against the glass
                TankInteractions.changeWater(level, c, -14000); // 10,000 of 24,000 mB: the surface at about 0.8 blocks
                for (int x = 0; x < r.sizeX() / 2; x++)
                    for (int z = 0; z < r.sizeZ(); z++)
                        for (int y = 0; y < 24; y++) in.setBlock(r.toWorld(x, y, z), y == 23 ? Blocks.GRASS_BLOCK.defaultBlockState() : Blocks.DIRT.defaultBlockState(), 2);
            }
            edgeTanks.add(min);
        }
        // the animals once the interior is there (the ground under them)
        p.level().getServer().schedule(new net.minecraft.server.TickTask(p.level().getServer().getTickCount() + 20, () -> {
            for (BlockPos min : tanks) arrange(level, min);
            built = true;
        }));
        LOGGER.info("[smoketest] M79.9 climbers scene at {}", origin);
    }

    private static TankBlockEntity tank(ServerLevel level, ServerPlayer p, BlockPos min, TankStyle style) {
        return tank(level, p, min, style, 4, 2, 3);
    }

    private static TankBlockEntity tank(ServerLevel level, ServerPlayer p, BlockPos min, TankStyle style, int sx, int sy, int sz) {
        List<BlockPos> blocks = new ArrayList<>();
        for (int y = 0; y < sy; y++) for (int z = 0; z < sz; z++) for (int x = 0; x < sx; x++) blocks.add(min.offset(x, y, z));
        for (BlockPos pos : blocks) {
            level.setBlockAndUpdate(pos, ModBlocks.TANK.get().defaultBlockState());
            if (level.getBlockEntity(pos) instanceof TankBlockEntity be) {
                be.setGlassId(Identifier.withDefaultNamespace("glass"));
                be.setStyle(style);
            }
        }
        for (BlockPos pos : blocks) TankMultiblock.onTankBlockAdded(level, pos, null);
        TankBlockEntity c = TankMultiblock.getController(level, min);
        TankInteractions.changeWater(level, c, blocks.size() * 1000L, 0F);
        c.getTank().setFront(Direction.NORTH);
        c.getTank().setSignVisible(false);
        c.getTank().setOwner(p.getUUID());
        c.getTank().setWaterTemp(25F);
        c.getTank().setTargetTemp(25F);
        c.markTankChanged();
        return c;
    }

    /** The animals, where 1.66.0 put them: on the glass with the pivot at the ground there, on its old plane. */
    private void arrange(ServerLevel level, BlockPos min) {
        TankBlockEntity c = TankMultiblock.getController(level, min);
        if (c == null) {
            problem("no tank at " + min);
            return;
        }
        TankData t = c.getTank();
        t.critters().clear();
        t.critterObjects().clear();
        TankTerrain terrain = TankCritters.terrain(level, t);
        double x0 = min.getX(), z0 = min.getZ(), x1 = x0 + 4, z1 = z0 + 3;
        double in = CritterMovement.GLASS_INSET;
        // north glass (the front): low ones at the substrate and close to the corners, one in the middle
        glass(t, terrain, CritterSpecies.ZEBRA_NERITE, Critter.GLASS_NORTH, x0 + 1.3, Double.NaN, z0 + in, 20F);
        glass(t, terrain, CritterSpecies.AMANO_SHRIMP, Critter.GLASS_NORTH, x0 + 0.12, Double.NaN, z0 + in, -40F);
        glass(t, terrain, CritterSpecies.TYLOMELANIA, Critter.GLASS_NORTH, x1 - 0.12, Double.NaN, z0 + in, 50F);
        glass(t, terrain, CritterSpecies.RAMSHORN, Critter.GLASS_NORTH, x0 + 2.4, 0.9, z0 + in, 0F);
        glass(t, terrain, CritterSpecies.APPLE_SNAIL, Critter.GLASS_NORTH, x0 + 3.0, Double.NaN, z0 + in, 170F);
        // south glass
        glass(t, terrain, CritterSpecies.APPLE_SNAIL, Critter.GLASS_SOUTH, x0 + 1.5, Double.NaN, z1 - in, 0F);
        glass(t, terrain, CritterSpecies.NEOCARIDINA, Critter.GLASS_SOUTH, x0 + 2.6, 0.8, z1 - in, 90F);
        glass(t, terrain, CritterSpecies.TURBO_SNAIL, Critter.GLASS_SOUTH, x1 - 0.1, Double.NaN, z1 - in, -30F);
        // west glass
        glass(t, terrain, CritterSpecies.OLIVE_NERITE, Critter.GLASS_WEST, x0 + in, Double.NaN, z0 + 0.4, 0F);
        glass(t, terrain, CritterSpecies.CLEANER_SHRIMP, Critter.GLASS_WEST, x0 + in, 1.0, z0 + 2.4, 60F);
        // east glass
        glass(t, terrain, CritterSpecies.TURBO_SNAIL, Critter.GLASS_EAST, x1 - in, Double.NaN, z0 + 1.0, 0F);
        glass(t, terrain, CritterSpecies.BLADDER_SNAIL, Critter.GLASS_EAST, x1 - in, 0.7, z0 + 2.0, -90F);
        glass(t, terrain, CritterSpecies.FIRE_SHRIMP, Critter.GLASS_EAST, x1 - in, Double.NaN, z1 - 0.1, 20F);
        // on the floor at the substrate's edge, 1.66.0's margin from the glass
        floor(t, terrain, CritterSpecies.RAMSHORN, x0 + 2.0, z0 + CritterMovement.margin(CritterSpecies.RAMSHORN), 180F);
        floor(t, terrain, CritterSpecies.TYLOMELANIA, x0 + CritterMovement.margin(CritterSpecies.TYLOMELANIA), z0 + 1.3, -90F);
        // dead: a shrimp that died on the north glass, a dwarf crayfish on the floor
        Critter d1 = glass(t, terrain, CritterSpecies.SULAWESI_SHRIMP, Critter.GLASS_NORTH, x0 + 1.8, 0.7, z0 + in, 0F);
        d1.dead = 0;
        plantedDead.add(d1.id);
        Critter d2 = floor(t, terrain, CritterSpecies.DWARF_CRAYFISH, x0 + 3.2, z0 + 1.4, 60F);
        d2.dead = 0;
        c.markTankChanged();
        TankCritters.sync(level, c);
    }

    private static Critter glass(TankData t, TankTerrain terrain, CritterSpecies s, byte face, double x, double yAbove, double z, float yaw) {
        double g = terrain.ground(x, z);
        if (!Double.isFinite(g)) g = t.min().getY() + 0.05;
        Critter k = new Critter(t.nextCritterId(), s, true, CritterGenes.WILD, x, Double.isFinite(yAbove) ? t.min().getY() + yAbove : g, z);
        k.age = s.juvenileDays() + 2;
        k.face = face;
        k.yaw = yaw;
        k.idle = 1_000_000;
        k.tx = k.x;
        k.ty = k.y;
        k.tz = k.z;
        t.critters().add(k);
        return k;
    }

    private static Critter floor(TankData t, TankTerrain terrain, CritterSpecies s, double x, double z, float yaw) {
        double g = terrain.ground(x, z);
        Critter k = new Critter(t.nextCritterId(), s, true, CritterGenes.WILD, x, Double.isFinite(g) ? g : t.min().getY() + 0.05, z);
        k.age = s.juvenileDays() + 2;
        k.yaw = yaw;
        k.idle = 1_000_000;
        k.tx = k.x;
        k.tz = k.z;
        t.critters().add(k);
        return k;
    }

    /** One onto the west glass (at its foot, the goal set), one off it (at the bottom, arrived): they move on the next step. */
    private void stage(ServerPlayer p, BlockPos min) {
        ServerLevel level = p.level();
        TankBlockEntity c = TankMultiblock.getController(level, min);
        if (c == null) return;
        TankData t = c.getTank();
        TankTerrain terrain = TankCritters.terrain(level, t);
        double x0 = min.getX(), z0 = min.getZ();
        Critter on = floor(t, terrain, CritterSpecies.TYLOMELANIA, x0 + CritterMovement.margin(CritterSpecies.TYLOMELANIA) + 0.001, z0 + 1.0, -90F);
        on.idle = 0;
        // the goal of a walk to the glass (package-private fields: set by reflection)
        field(on, "goalFace", Critter.GLASS_WEST);
        field(on, "goalBx", min.getX());
        field(on, "goalBy", min.getY());
        field(on, "goalBz", min.getZ() + 1);
        Critter off = glass(t, terrain, CritterSpecies.ZEBRA_NERITE, Critter.GLASS_WEST, x0 + CritterMovement.GLASS_INSET, Double.NaN, z0 + 2.0, 180F);
        off.idle = 0;
        c.markTankChanged();
        TankCritters.sync(level, c);
        LOGGER.info("[smoketest] M79.9 transition staged: onto the glass {}, off it {}", on.id, off.id);
    }

    private void field(Critter k, String name, Object value) {
        try {
            java.lang.reflect.Field f = Critter.class.getDeclaredField(name);
            f.setAccessible(true);
            f.set(k, value);
        } catch (ReflectiveOperationException e) {
            problem("cannot set " + name + ": " + e);
        }
    }

    // ------------------------------------------------------------------ guards (server)

    /** The animals the scene put on the glass dead (they must be off it by the guards). */
    private final java.util.Set<Integer> plantedDead = java.util.concurrent.ConcurrentHashMap.newKeySet();

    /** Every animal of the scene where the rule wants it: in the water, clear of the glass and the substrate. */
    private void guards(ServerPlayer p) {
        ServerLevel level = p.level();
        double water = TankWaterGeometry.SIDE_INSET;
        int checked = 0;
        for (BlockPos min : tanks) {
            TankBlockEntity c = TankMultiblock.getController(level, min);
            if (c == null) continue;
            TankData t = c.getTank();
            TankTerrain terrain = TankCritters.terrain(level, t);
            double x0 = min.getX(), z0 = min.getZ(), x1 = x0 + 4, z1 = z0 + 3;
            for (Critter k : t.critters()) {
                checked++;
                double e = k.species.length() * k.size() * CritterMovement.reach(k.species.model());
                String who = String.format(Locale.ROOT, "%s %s at %.3f %.3f %.3f face %d", min, k.species.id(), k.x, k.y, k.z, k.face);
                if (k.onGlass()) {
                    // an animal planted dead must be off the glass; one that just died here (a marine snail in fresh water) gets the
                    // step it needs to come off (it died after the last movement step: the guard caught it in between)
                    if (!k.alive() && (plantedDead.contains(k.id) || k.dead > 5.0 / 1200)) problem("dead on the glass: " + who);
                    int dir = CritterMovement.dir(k.face);
                    double from = switch (dir) {
                        case 0 -> z1 - k.z;
                        case 2 -> k.z - z0;
                        case 1 -> k.x - x0;
                        default -> x1 - k.x;
                    };
                    if (from < water - 1e-4) problem(String.format(Locale.ROOT, "in front of the water's side face (%.4f < %.4f): %s", from, water, who));
                    double g = terrain.ground(k.x, k.z);
                    if (Double.isFinite(g) && k.y - e < g - 1e-3) problem(String.format(Locale.ROOT, "its body in the substrate (%.3f below): %s", g - (k.y - e), who));
                    double along = dir == 0 || dir == 2 ? k.x : k.z, a0 = dir == 0 || dir == 2 ? x0 : z0, a1 = dir == 0 || dir == 2 ? x1 : z1;
                    if (along - e < a0 + water - 1e-3 || a1 - along - e < water - 1e-3) problem("its body in the side glass: " + who);
                } else {
                    double near = Math.min(Math.min(k.x - x0, x1 - k.x), Math.min(k.z - z0, z1 - k.z));
                    if (near < water + e - 0.011) problem(String.format(Locale.ROOT, "its body in the glass on the floor (%.3f from it, reach %.3f): %s", near, e, who));
                }
            }
        }
        LOGGER.info("[smoketest] M79.9 guards checked {} animals", checked);
        if (checked < 30) problem("only " + checked + " animals in the scene");
    }

    // ------------------------------------------------------------------ helpers

    int problems() {
        return problems;
    }

    private void problem(String what) {
        problems++;
        LOGGER.error("[smoketest] M79.9 FAIL: {}", what);
    }

    private void look(double x, double eyeY, double z, float yaw, float pitch) {
        server(p -> p.teleportTo(p.level(), x, eyeY - p.getEyeHeight(), z, java.util.Set.of(), yaw, pitch, false));
    }

    /** A step that plans its steps when it runs (the scene's tanks exist only then), in front of the steps still waiting. */
    private void expand(Runnable planner) {
        then(1, () -> {
            Deque<Step> rest = new ArrayDeque<>(steps);
            steps.clear();
            planner.run();
            steps.addAll(rest);
        });
    }

    private void then(int delay, Runnable action) {
        steps.add(new Step(delay, action));
    }

    boolean tick() {
        if (mc.player != null && !steps.isEmpty()) {
            mc.player.getAbilities().flying = true;
            mc.player.setDeltaMovement(Vec3.ZERO);
        }
        if (mc.gui.screen() instanceof net.minecraft.client.gui.screens.PauseScreen) mc.gui.setScreen(null);
        mc.gui.toastManager().clear();
        if (steps.isEmpty()) return true;
        Step s = steps.peek();
        if (wait < s.delay()) {
            wait++;
            return false;
        }
        steps.poll();
        wait = 0;
        try {
            s.action().run();
        } catch (RuntimeException e) {
            problems++;
            LOGGER.error("[smoketest] M79.9 FAIL: step threw", e);
        }
        return steps.isEmpty();
    }

    private void server(Consumer<ServerPlayer> action) {
        var server = mc.getSingleplayerServer();
        server.execute(() -> action.accept(server.getPlayerList().getPlayers().getFirst()));
    }

    private void shot(String name) {
        Screenshot.grab(mc.gameDirectory, "bettacraft_m799_" + TAG + "_" + name + ".png", mc.gameRenderer.mainRenderTarget(), 1, c -> {});
    }
}
