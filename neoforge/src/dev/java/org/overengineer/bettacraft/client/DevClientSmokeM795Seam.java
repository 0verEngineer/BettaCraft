package org.overengineer.bettacraft.client;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.resources.model.geometry.BakedQuad;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.renderer.block.dispatch.BlockStateModel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.gamerules.GameRules;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.overengineer.bettacraft.client.interior.IrisCompat;
import org.overengineer.bettacraft.client.model.CabinetBakedModel;
import org.overengineer.bettacraft.equipment.CabinetBlock;
import org.overengineer.bettacraft.equipment.CabinetBlockEntity;
import org.overengineer.bettacraft.platform.client.DynamicModel;
import org.overengineer.bettacraft.platform.model.ModelValues;
import org.overengineer.bettacraft.registry.ModBlocks;
import org.overengineer.bettacraft.tank.TankBlockEntity;
import org.overengineer.bettacraft.tank.TankInteractions;
import org.overengineer.bettacraft.tank.TankMultiblock;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * M79.5 dev client smoke scene ({@code -Psmoketestm795seam}), screenshots {@code bettacraft_m795seam_<pack>_<material>_<j|n>_<view>.png}:
 * the gap between the doors of two cabinets (a double door over two blocks) in stones and woods, with and without the dark
 * joints, close, at angles, from above and far, once per shader pack ({@code -Pm795packs=none,<pack.zip>,...} with
 * {@code -Pshaders}). Guards (log, {@code FAIL}): no quad of any cabinet state keeps the placeholder texture, and no quad leaves
 * its sprite when its texture coordinates are rounded the way Iris stores them in an atlas of 16384 or 32768 pixels (a modpack's
 * atlas; half of such a face showed the next texture of the atlas, a wood-coloured line between the doors of two cabinets).
 * The dev runtime's block atlas (2048 px) is too small to show that line itself; the guard reproduces Iris' rounding.
 */
final class DevClientSmokeM795Seam {
    private static final Logger LOGGER = LoggerFactory.getLogger("bettacraft/smoketest");
    private static final String PACKS = System.getProperty("bettacraft.smoketest.m795packs", "");
    private static final String MATS = System.getProperty("bettacraft.smoketest.m795mats",
            "chiseled_deepslate,deepslate_bricks,deepslate_tiles,polished_blackstone_bricks,stone_bricks,quartz_block,oak_planks,spruce_planks,dark_oak_planks,cherry_planks");
    private static final String VIEWS = System.getProperty("bettacraft.smoketest.m795views", "front,near,left,right,above,zoom,far");

    private record Step(int delay, Runnable action) {}

    private final Minecraft mc = Minecraft.getInstance();
    private final Deque<Step> steps = new ArrayDeque<>();
    private final List<Identifier> mats = new ArrayList<>();
    private BlockPos base;
    private int wait, problems;
    private String packName = "default";
    private int oldFov = 70;

    DevClientSmokeM795Seam() {
        for (String m : MATS.split(",")) if (!m.isBlank()) mats.add(Identifier.parse(m.trim().contains(":") ? m.trim() : "minecraft:" + m.trim()));
        LOGGER.info("[smoketest] M79.5 seam scene: materials {}, views {}, packs '{}'", mats, VIEWS, PACKS);
        then(1, () -> server(this::build));
        then(1, () -> {
            org.overengineer.bettacraft.client.DevHud.setHidden(mc, true);
            oldFov = mc.options.fov().get();
        });
        then(80, this::audit);
        for (String pk : PACKS.isEmpty() ? new String[] {""} : PACKS.split(",")) {
            String pack = pk.trim();
            if (!pack.isEmpty()) then(1, () -> iris(pack.equals("none") ? null : pack, !pack.equals("none")));
            then(pack.isEmpty() ? 20 : 200, () -> {
                packName = IrisCompat.shaderPackInUse() ? (pack.isEmpty() || pack.equals("none") ? "pack" : pack.replace(".zip", "").replaceAll("[^A-Za-z0-9.]", "")) : (irisLoaded() ? "sodium" : "vanilla");
                LOGGER.info("[smoketest] M79.5 seam pack {}", packName);
            });
            for (int i = 0; i < mats.size(); i++) for (int j = 0; j < 2; j++) views(i, j == 0);
        }
        then(1, () -> mc.options.fov().set(oldFov));
        then(1, () -> {
            if (oldPack != null) iris(oldPack.isEmpty() ? null : oldPack, oldEnabled);
        });
        then(5, () -> LOGGER.info("[smoketest] M79.5 seam done: {} problem(s)", problems));
    }

    /** The views of the seam of material {@code i}, the pair with ({@code joints}) or without joints. */
    private void views(int i, boolean joints) {
        String mat = mats.get(i).getPath();
        String j = joints ? "j" : "n";
        for (String v : VIEWS.split(",")) {
            String view = v.trim();
            float yaw = 0, pitch = 8;
            double d;
            int fov = 70;
            switch (view) {
                case "front" -> d = 1.3;
                case "near" -> d = 3.0;
                case "left" -> { d = 1.6; yaw = -40; }
                case "right" -> { d = 1.6; yaw = 40; }
                case "above" -> { d = 1.8; pitch = 45; }
                case "zoom" -> { d = 9.0; fov = 30; }
                case "far" -> { d = 16.0; pitch = 12; }
                default -> { continue; }
            }
            double dd = d;
            float y = yaw, p = pitch;
            int f = fov;
            then(1, () -> {
                mc.options.fov().set(f);
                Vec3 s = seam(i, joints);
                double yr = Math.toRadians(y), pr = Math.toRadians(p);
                Vec3 dir = new Vec3(-Math.sin(yr) * Math.cos(pr), -Math.sin(pr), Math.cos(yr) * Math.cos(pr));
                Vec3 eye = s.subtract(dir.scale(dd));
                look(eye.x, eye.y, eye.z, y, p);
            });
            then(view.equals("far") ? 40 : 14, () -> shot(packName + "_" + mat + "_" + j + "_" + view));
        }
    }

    /** The middle of the gap between the two doors of pair {@code i}. */
    private Vec3 seam(int i, boolean joints) {
        BlockPos left = pair(i, joints);
        return new Vec3(left.getX() + 1.0, left.getY() + 0.48, left.getZ() - 0.02);
    }

    /**
     * The west block of pair {@code i}: one row along x, two blocks between the pairs, first the pairs with joints, then those
     * without (side by side, so no view of one looks through the other's tanks).
     */
    private BlockPos pair(int i, boolean joints) {
        return base.offset((joints ? i : mats.size() + 1 + i) * 4, 0, 0);
    }

    // ------------------------------------------------------------------ guards

    /** No placeholder quad in any state, and no quad whose texture coordinates leave its sprite after Iris' rounding. */
    private void audit() {
        RandomSource r = RandomSource.create(42);
        List<Identifier> woods = new ArrayList<>(mats);
        int states = 0, quads = 0, edge = 0;
        Map<String, Integer> edgeKinds = new java.util.TreeMap<>();
        for (BlockState s : ModBlocks.CABINET.get().getStateDefinition().getPossibleStates()) {
            BlockStateModel model = mc.getModelManager().getBlockStateModelSet().get(s);
            DynamicModel dyn = dynamic(model);
            if (dyn == null) {
                problems++;
                LOGGER.error("[smoketest] M79.5 seam FAIL: the cabinet model of {} is not ours ({})", s, model.getClass().getName());
                return;
            }
            states++;
            for (Identifier w : woods) {
                BlockState wood = net.minecraft.core.registries.BuiltInRegistries.BLOCK.getValue(w).defaultBlockState();
                ModelValues data = ModelValues.builder().with(CabinetBlockEntity.WOOD_STATE, wood).build();
                for (Direction side : new Direction[] {null, Direction.NORTH, Direction.SOUTH, Direction.EAST, Direction.WEST, Direction.UP, Direction.DOWN}) {
                    for (BakedQuad q : dyn.quads(s, side, r, data, null)) {
                        quads++;
                        TextureAtlasSprite sp = q.materialInfo().sprite();
                        if (sp.contents().name().equals(CabinetBakedModel.PLACEHOLDER)) {
                            problems++;
                            LOGGER.error("[smoketest] M79.5 seam FAIL: placeholder quad in {} wood {} side {} dir {}", s, w, side, q.direction());
                            continue;
                        }
                        // Iris keeps texture coordinates as 15-bit fractions of the atlas, rounded and pushed towards the
                        // middle of the face; in an atlas of 16384 / 32768 pixels a unit is half a / one pixel
                        for (float unit : new float[] {0.5F, 1F}) {
                            String out = leaves(q, unit);
                            if (out != null) {
                                edge++;
                                String k = s.getValue(CabinetBlock.FRONT) + (s.getValue(CabinetBlock.JOINTS) ? "/joints" : "") + (s.getValue(CabinetBlock.COVERED) ? "/covered" : "")
                                        + "/" + q.direction() + "/" + sp.contents().name().getPath().replaceAll(".*/", "") + "/unit " + unit + " " + out;
                                edgeKinds.merge(k, 1, Integer::sum);
                            }
                        }
                    }
                }
            }
        }
        LOGGER.info("[smoketest] M79.5 seam audit: {} states, {} quads, {} quads leave their sprite after Iris' rounding (atlas 16384 or 32768 px)", states, quads, edge);
        int shown = 0;
        for (var en : edgeKinds.entrySet()) if (shown++ < 60) LOGGER.info("[smoketest] M79.5 seam leaving quads {} x{}", en.getKey(), en.getValue());
        if (edge > 0) {
            problems++;
            LOGGER.error("[smoketest] M79.5 seam FAIL: {} quads of the cabinet leave their sprite after Iris' rounding of texture coordinates", edge);
        }
        neighbours();
    }

    /**
     * Iris' encoding of a texture coordinate ({@code XHFPTerrainVertex.encodeTexture}: {@code round(x * 32768)} plus one unit
     * towards the middle of the face, the shader takes that unit back but for 1/64) for every corner of the quad, in texels of
     * its sprite with {@code unit} texels per step; null when every corner stays inside the sprite, else where it went.
     */
    private static String leaves(BakedQuad q, float unit) {
        TextureAtlasSprite sp = q.materialInfo().sprite();
        int[] v = org.overengineer.bettacraft.platform.client.ClientPlatform.get().vertices(q); // the 1.21.1 layout
        int stride = v.length / 4;
        float w = sp.contents().width(), h = sp.contents().height();
        float[] us = new float[4], vs = new float[4];
        float cu = 0, cv = 0;
        for (int i = 0; i < 4; i++) {
            us[i] = (Float.intBitsToFloat(v[i * stride + 4]) - sp.getU0()) / (sp.getU1() - sp.getU0()) * w;
            vs[i] = (Float.intBitsToFloat(v[i * stride + 5]) - sp.getV0()) / (sp.getV1() - sp.getV0()) * h;
            cu += us[i] / 4;
            cv += vs[i] / 4;
        }
        for (int i = 0; i < 4; i++) {
            float du = Math.round(us[i] / unit) * unit + (us[i] < cu ? 1 : -1) * unit / 64;
            float dv = Math.round(vs[i] / unit) * unit + (vs[i] < cv ? 1 : -1) * unit / 64;
            if (du < 0 || du > w || dv < 0 || dv > h) return String.format(Locale.ROOT, "uv %.2f,%.2f -> %.3f,%.3f", us[i], vs[i], du, dv);
        }
        return null;
    }

    /** Logs the textures next to each material's sprite in the block atlas (where a bleeding edge takes its colour from). */
    private void neighbours() {
        TextureAtlas atlas = mc.getAtlasManager().getAtlasOrThrow(net.minecraft.data.AtlasIds.BLOCKS);
        Map<Identifier, TextureAtlasSprite> all = null;
        for (java.lang.reflect.Field f : TextureAtlas.class.getDeclaredFields()) {
            if (!Map.class.isAssignableFrom(f.getType())) continue;
            try {
                f.setAccessible(true);
                Object o = f.get(atlas);
                if (o instanceof Map<?, ?> m && !m.isEmpty() && m.values().iterator().next() instanceof TextureAtlasSprite) {
                    @SuppressWarnings("unchecked") Map<Identifier, TextureAtlasSprite> mm = (Map<Identifier, TextureAtlasSprite>) m;
                    all = mm;
                }
            } catch (ReflectiveOperationException | RuntimeException e) {
                LOGGER.warn("[smoketest] M79.5 seam atlas: {}", e.toString());
            }
        }
        if (all == null) return;
        List<TextureAtlasSprite> sprites = new ArrayList<>();
        sprites.add(atlas.getSprite(org.overengineer.bettacraft.BettaCraft.id("block/cabinet_trim")));
        for (Identifier w : mats) sprites.add(CabinetBakedModel.woodSprite(net.minecraft.core.registries.BuiltInRegistries.BLOCK.getValue(w).defaultBlockState()));
        for (TextureAtlasSprite sp : sprites) {
            Object w = sp.contents().name();
            List<String> near = new ArrayList<>();
            int x0 = sp.getX(), y0 = sp.getY(), x1 = x0 + sp.contents().width(), y1 = y0 + sp.contents().height();
            for (TextureAtlasSprite o : all.values()) {
                if (o == sp) continue;
                int ox0 = o.getX(), oy0 = o.getY(), ox1 = ox0 + o.contents().width(), oy1 = oy0 + o.contents().height();
                boolean side = (ox1 == x0 || ox0 == x1) && oy0 < y1 && oy1 > y0;
                boolean top = (oy1 == y0 || oy0 == y1) && ox0 < x1 && ox1 > x0;
                if (side || top) near.add((ox1 == x0 ? "W " : ox0 == x1 ? "E " : oy1 == y0 ? "N " : "S ") + o.contents().name());
            }
            LOGGER.info("[smoketest] M79.5 seam atlas: {} uses {} at {},{}; neighbours {}", w, sp.contents().name(), x0, y0, near);
        }
    }

    private static DynamicModel dynamic(BlockStateModel model) {
        DynamicModel pd = org.overengineer.bettacraft.platform.client.ClientPlatform.get().dynamic(model);
        if (pd != null) return pd;
        if (model instanceof DynamicModel d) return d;
        for (String name : new String[] {"dynamic"}) {
            try {
                var m = model.getClass().getMethod(name);
                Object o = m.invoke(model);
                if (o instanceof DynamicModel d) return d;
            } catch (ReflectiveOperationException e) {
                // try the field
            }
        }
        for (java.lang.reflect.Field f : model.getClass().getDeclaredFields()) {
            if (!DynamicModel.class.isAssignableFrom(f.getType())) continue;
            try {
                f.setAccessible(true);
                return (DynamicModel) f.get(model);
            } catch (ReflectiveOperationException e) {
                return null;
            }
        }
        return null;
    }

    // ------------------------------------------------------------------ building

    private void build(ServerPlayer p) {
        ServerLevel level = p.level();
        base = p.blockPosition().offset(-20, 3, 60);
        org.overengineer.bettacraft.gametest.framework.DevTime.set(level, 6000);
        level.getGameRules().set(net.minecraft.world.level.gamerules.GameRules.ADVANCE_TIME, false, p.level().getServer());
        level.getGameRules().set(net.minecraft.world.level.gamerules.GameRules.ADVANCE_WEATHER, false, p.level().getServer());
        level.getServer().setWeatherParameters(6000, 0, false, false);
        for (int i = 0; i < mats.size(); i++) {
            for (boolean joints : new boolean[] {true, false}) {
                BlockPos at = pair(i, joints);
                // a floor of stone under the pair only (the camera flies in front of it)
                for (int x = -1; x < 3; x++) for (int z = 0; z < 2; z++) level.setBlockAndUpdate(at.offset(x, -1, z), net.minecraft.world.level.block.Blocks.SMOOTH_STONE.defaultBlockState());
                for (int x = 0; x < 2; x++) cabinet(level, at.offset(x, 0, 0), mats.get(i), joints);
                for (int x = 0; x < 2; x++) level.setBlockAndUpdate(at.offset(x, 0, 0), Block.updateFromNeighbourShapes(level.getBlockState(at.offset(x, 0, 0)), level, at.offset(x, 0, 0)));
                if (joints) tank(level, at.above(), 2, p);
                LOGGER.info("[smoketest] M79.5 seam pair {} joints {}: {} / {}", mats.get(i), joints, level.getBlockState(at), level.getBlockState(at.east()));
            }
        }
    }

    private static void cabinet(ServerLevel level, BlockPos at, Identifier wood, boolean joints) {
        level.setBlockAndUpdate(at, ModBlocks.CABINET.get().defaultBlockState().setValue(CabinetBlock.FACING, Direction.NORTH));
        if (level.getBlockEntity(at) instanceof CabinetBlockEntity cab) {
            cab.setWood(wood);
            cab.setJoints(joints);
            level.sendBlockUpdated(at, level.getBlockState(at), level.getBlockState(at), Block.UPDATE_CLIENTS);
        }
    }

    private static void tank(ServerLevel level, BlockPos min, int sx, ServerPlayer owner) {
        List<BlockPos> blocks = new ArrayList<>();
        for (int x = 0; x < sx; x++) blocks.add(min.offset(x, 0, 0));
        for (BlockPos pos : blocks) level.setBlockAndUpdate(pos, ModBlocks.TANK.get().defaultBlockState());
        for (BlockPos pos : blocks) TankMultiblock.onTankBlockAdded(level, pos, null);
        TankBlockEntity c = TankMultiblock.getController(level, min);
        if (c == null) return;
        TankInteractions.changeWater(level, c, blocks.size() * 1000L);
        c.getTank().setFront(Direction.NORTH);
        c.getTank().setSignVisible(false);
        c.getTank().setOwner(owner.getUUID());
        c.markTankChanged();
    }

    // ------------------------------------------------------------------ Iris

    private String oldPack;
    private boolean oldEnabled;

    private static boolean irisLoaded() {
        try {
            Class.forName("net.irisshaders.iris.Iris");
            return true;
        } catch (Throwable t) {
            return false;
        }
    }

    /** Switches Iris (when installed) to a pack; the first call remembers the old settings. */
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
            LOGGER.info("[smoketest] M79.5 seam Iris pack {} ({})", pack, enabled);
        } catch (Throwable t) {
            LOGGER.warn("[smoketest] M79.5 seam could not switch Iris to {}", pack, t);
        }
    }

    // ------------------------------------------------------------------ steps

    int problems() {
        return problems;
    }

    private void look(double x, double eyeY, double z, float yaw, float pitch) {
        server(p -> p.teleportTo(p.level(), x, eyeY - p.getEyeHeight(), z, java.util.Set.of(), yaw, pitch, false));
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
        if (steps.isEmpty()) return true;
        Step s = steps.peek();
        if (wait < s.delay()) {
            wait++;
            return false;
        }
        steps.poll();
        wait = 0;
        s.action().run();
        return steps.isEmpty();
    }

    private void server(java.util.function.Consumer<ServerPlayer> action) {
        var server = mc.getSingleplayerServer();
        server.execute(() -> action.accept(server.getPlayerList().getPlayers().getFirst()));
    }

    private void shot(String name) {
        mc.gui.toastManager().clear();
        Screenshot.grab(mc.gameDirectory, "bettacraft_m795seam_" + name + ".png", mc.gameRenderer.mainRenderTarget(), 1, c -> LOGGER.info("[smoketest] {}", c.getString()));
    }
}
