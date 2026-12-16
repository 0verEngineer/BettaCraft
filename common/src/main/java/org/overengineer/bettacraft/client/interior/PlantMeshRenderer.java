package org.overengineer.bettacraft.client.interior;

import org.overengineer.bettacraft.config.Features;
import org.overengineer.bettacraft.config.Feature;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import it.unimi.dsi.fastutil.floats.FloatArrayList;
import it.unimi.dsi.fastutil.ints.IntArrayList;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.longs.LongArrayList;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.overengineer.bettacraft.platform.client.RenderLevelStageEvent;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.overengineer.bettacraft.plants.AquaticPlantBlock;
import org.overengineer.bettacraft.plants.PlantPart;
import org.overengineer.bettacraft.plants.PlantSpecies;

/**
 * M21 plant prototype: Rotala (stems with round leaves that sway in the current like kelp), Vallisneria (long ribbons
 * that sway and twist) and Anubias (thick rhizome, petioles, broad ovate leaves) drawn with real leaf shapes in the
 * tank interior. The blocks of the plant stay (invisible, {@link PlantMeshModel}); from its root this renderer collects
 * the blocks of the plant, builds a mesh in the plant's own coordinates and draws it every frame with the sway. Roots are
 * noted by the chunk renderer while it asks the model for its data, so plants in existing worlds work without a block
 * entity.
 * <p>
 * M21 follow-up: a mesh is rebuilt only when a block of its plant (or next to it) changes on the client (shears, growth,
 * breaking, placing; {@code ClientLevelMixin} on {@code sendBlockUpdated}) or its chunk is loaded again, in the next
 * frame; light changes (client light engine, light packets, a recompiled section) only refresh its light values
 * ({@link PlantMeshIndex}). No periodic rebuild. A plant whose root block is gone is dropped at once.
 * <p>
 * With an Iris shader pack the meshes are also drawn in the shadow pass (they cast shadows): Iris renders the terrain
 * layers of its shadow pass through {@code renderSectionLayer}, which fires {@code AFTER_CUTOUT_BLOCKS} with the shadow
 * model-view matrix; there the meshes are drawn without rebuilding anything, into their own buffer (Iris picks the
 * shadow program for the entity render type). Without Iris that stage never sees a shadow pass.
 * <p>
 * M21.1: the structure of a Rotala (shoots as chains of stem nodes, every leaf on a stem) and of a Vallisneria (one
 * continuous ribbon per leaf, round the bend along the surface) comes from {@link PlantSkeleton}. The same meshes are
 * built from the client copy of the interior for the miniature outside ({@link MiniaturePlants}, {@link Style#OUTSIDE}).
 */
public final class PlantMeshRenderer {
    /**
     * Set by {@link PlantMeshModel} for the miniature builder: there the plant keeps its block model (in buffers of its
     * own that are left out while the tank shows the meshes, M21.1).
     */
    public static final org.overengineer.bettacraft.platform.model.ModelKey<Boolean> MINIATURE = new org.overengineer.bettacraft.platform.model.ModelKey<>("miniature");
    /** How a quad moves besides the sway (M22.1, corals): see {@link #drawAt}. */
    static final int ANIM_NONE = 0, ANIM_WIGGLE = 1, ANIM_POLYP = 2, ANIM_PULSE = 3, ANIM_RISE = 4, ANIM_TUFT = 5;
    /** Floats per vertex: x, y, z, u, v, nx, ny, nz, height (sway), anchor x, y, z, weight, phase. */
    static final int STRIDE = 14;
    private static final int MAX_BLOCKS = 2000, REACH = 10, BUILDS_PER_FRAME = 6;
    private static final double DRAW_DISTANCE = 80;
    static final double SHADOW_DISTANCE = 64;

    private static final Set<Long> ROOTS = ConcurrentHashMap.newKeySet();
    /** Sections the chunk compiler rebuilt with plant blocks in them (worker threads): their plants get a relight. */
    private static final Set<Long> COMPILED_SECTIONS = ConcurrentHashMap.newKeySet();
    private static final Long2ObjectOpenHashMap<Mesh> MESHES = new Long2ObjectOpenHashMap<>();
    static final PlantMeshIndex INDEX = new PlantMeshIndex();
    private static ClientLevel meshLevel;
    private static MultiBufferSource.BufferSource shadowBuffers;
    /** Frames drawn (main pass); block changes remember it to measure how soon the mesh follows. */
    private static long frame;
    /** Plants drawn in the last frame / in the last shadow pass (smoke tests). */
    public static int lastDrawn, lastShadowDrawn;
    /** Meshes built in total, and the most frames between a block change of a plant and its new mesh (smoke tests). */
    public static int builds;
    public static long maxRebuildDelay;
    /** Block changes reported without their states (M61: a foreign caller such as Modern Dynamics' pipes; smoke tests). */
    public static int statelessChanges;

    private PlantMeshRenderer() {}

    /**
     * The meshes are drawn: on for the pack ({@code features.visuals.plantMeshes}, common) and for this player
     * ({@code render.plantMeshes}, client, M22.1). Only the client draws them; the blocks and everything on the server
     * stay the same, so every player on a server may choose for themselves.
     */
    public static boolean active() {
        return Features.enabled(Feature.PLANT_MESHES) && org.overengineer.bettacraft.config.ClientConfig.plantMeshes();
    }

    static void noteRoot(BlockPos pos) {
        ROOTS.add(pos.asLong());
    }

    /** The chunk compiler meshed a plant block (any thread): the plants of that section refresh their light. */
    static void noteCompiled(BlockPos pos) {
        COMPILED_SECTIONS.add(net.minecraft.core.SectionPos.asLong(pos));
    }

    // ------------------------------------------------------------------ invalidation (client thread)

    /**
     * Whether {@code s} is a block of a meshed plant. M61: null is none: other mods call {@code sendBlockUpdated} without the
     * states (Modern Dynamics, {@code level.sendBlockUpdated(pos, null, null, 0)} while the client reads a pipe's block
     * entity data); vanilla never reads them there, so neither may we. The guard is here and not in the mixin so that every
     * caller of {@link #onBlockChanged} is covered; the early return below then comes before anything else is touched.
     */
    static boolean meshed(@javax.annotation.Nullable BlockState s) {
        return s != null && s.getBlock() instanceof AquaticPlantBlock pb && pb.species().meshed();
    }

    /**
     * {@code ClientLevel.sendBlockUpdated}: every block change on the client (packets, prediction, shears, growth). Either
     * state may be null (M61, a foreign caller): then that side is no plant.
     */
    public static void onBlockChanged(ClientLevel level, BlockPos pos, BlockState old, BlockState now) {
        if (old == null || now == null) statelessChanges++;
        boolean was = meshed(old), is = meshed(now);
        if (!was && !is) return;
        if (level != meshLevel && meshLevel != null) return;
        long key = pos.asLong();
        boolean rootNow = is && now.getValue(AquaticPlantBlock.PART) == PlantPart.ROOT;
        if (was && old.getValue(AquaticPlantBlock.PART) == PlantPart.ROOT && !rootNow) {
            // the root is gone: the plant goes with it
            ROOTS.remove(key);
            INDEX.remove(key);
            MESHES.remove(key);
        }
        if (rootNow) ROOTS.add(key);
        INDEX.blockChanged(pos.getX(), pos.getY(), pos.getZ(), frame);
    }

    /** Light of a section changed (client light engine or a light packet): only the light values are read again. */
    public static void onSectionLight(int sx, int sy, int sz) {
        INDEX.sectionChanged(sx, sy, sz, false, frame);
    }

    /** A chunk arrived (again): the plants reaching into it are built again (their blocks may differ). */
    public static void onChunkLoad(int cx, int cz) {
        INDEX.chunkChanged(cx, cz, true, frame);
    }

    /** A chunk left the client: its plants are forgotten (the chunk compiler notes them again when it comes back). */
    public static void onChunkUnload(int cx, int cz) {
        for (long k : INDEX.rootsInChunk(cx, cz, BlockPos::getX, BlockPos::getZ)) {
            INDEX.remove(k);
            MESHES.remove(k);
        }
        ROOTS.removeIf(k -> BlockPos.getX(k) >> 4 == cx && BlockPos.getZ(k) >> 4 == cz);
    }

    /** Blocks in the mesh of the plant at {@code root}, or -1 without a mesh (smoke tests). */
    public static int meshBlocks(BlockPos root) {
        Mesh m = MESHES.get(root.asLong());
        return m == null ? -1 : m.blocks;
    }

    /** Plants waiting for a rebuild (smoke tests). */
    public static int pendingRebuilds() {
        return INDEX.dirtyCount();
    }

    /** Roots known right now (smoke tests). */
    public static int knownRoots() {
        return ROOTS.size();
    }

    public static void clear() {
        ROOTS.clear();
        COMPILED_SECTIONS.clear();
        MESHES.clear();
        INDEX.clear();
        meshLevel = null;
    }

    // ------------------------------------------------------------------ mesh

    /**
     * How a mesh is built. Inside: the leaf textures of their own. Outside (M21.1, the miniature at 1/16): the "mini"
     * leaf textures from the block atlas (mipmapped like terrain, see {@link Mini#TYPE}), leaves a little longer and wider,
     * stems thicker and the colours a little stronger, so the tiny leaves do not flicker or vanish.
     */
    record Style(float leafLong, float leafWide, float stem, float ribbon, float saturate, boolean atlas, float detail) {
        static final Style INSIDE = new Style(1F, 1F, 1F, 1F, 1F, false, 1F);
        /** M22.1: polyps, tufts and bubble tips of the corals a little larger outside ({@code detail}). */
        static final Style OUTSIDE = new Style(1.25F, 1.5F, 1.8F, 1.35F, 1.18F, true, 1.3F);
    }

    /**
     * Quads of one texture: 4 vertices of {@link #STRIDE} floats and a colour each, per quad the index of its light and
     * how it moves ({@code ANIM_*}).
     */
    static final class Layer {
        final FloatArrayList v = new FloatArrayList();
        final IntArrayList color = new IntArrayList();
        final IntArrayList light = new IntArrayList();
        final IntArrayList mode = new IntArrayList();
        /**
         * M70 (P5): per vertex the sway worked out once at build time: amplitude ({@code min(swayMax, swayPerBlock * h^1.25)}),
         * sin and cos of {@code h * 0.12} and of {@code h * 0.1}; the frame then needs only sin/cos of the time per plant
         * (addition theorem), no {@code Math.pow} and no trigonometry per vertex.
         */
        float[] pre;
        /**
         * M77 (A2): per vertex of a coral quad ({@code ANIM_*} not none) sin and cos of its phase and of 1.3 times its phase, so
         * that the coral motions need only the time terms per plant ({@link SwayKernel}); null when the layer has no such quad.
         */
        float[] coral;
    }

    /** Floats per vertex in {@link Layer#pre} and in {@link Layer#coral}. */
    static final int PRE = 5, CORAL = 4;

    static final class Mesh {
        final Layer[] layers = new Layer[PlantTex.ALL.length];
        final LongArrayList lightPos = new LongArrayList();
        final it.unimi.dsi.fastutil.longs.Long2IntOpenHashMap lightIndex = new it.unimi.dsi.fastutil.longs.Long2IntOpenHashMap();
        int[] lights = new int[0];
        AABB box;
        int blocks, quads;
        /** Box of the plant's blocks (inclusive), in the coordinates it was built in. */
        int minX, minY, minZ, maxX, maxY, maxZ;
        double swayPerBlock, swayMax;
        float phase;
        /** M22.1: polyps that close when something swims by (zoanthids, star polyps). */
        boolean reactive;
        /** Disturbances (x, y, z relative to the root corner, time) of the last seconds; at most {@link #MAX_DIST}. */
        final float[] dist = new float[MAX_DIST * 4];
        int distCount;
        long lastCheck = -1000;
        static final int MAX_DIST = 6;
        /** Ticks to close, ticks to open again, reach of a disturbance (interior blocks). */
        static final float CLOSE = 4, OPEN = 70, RANGE = 7;
        BlockPos rootPos = BlockPos.ZERO;
        /** M77: the species (smoke tests name the plants by it). */
        @javax.annotation.Nullable
        PlantSpecies species;
        /**
         * M75: keeps the vertices in the tank (the miniature: the interior's box and cells; inside: the walls), or null when the
         * mesh cannot reach out of it ({@link PlantClip#forMesh}). Set by whoever builds the mesh, before it is drawn.
         */
        @javax.annotation.Nullable
        PlantClip clip;
        /** M75: the box of the vertices at rest (min x, y, z, max x, y, z, relative to the root corner). */
        private final float[] extent = {0, 0, 0, 0, 0, 0};
        /** M77: the {@code ANIM_*} modes of its quads as bits ({@code 1 << mode}; 0: no coral motion). */
        int coralModes;
        /**
         * M77: the fastest a vertex moves at full sway / full coral motion, in interior blocks per second (the update interval of
         * the patched sway, {@link SwaySchedule}).
         */
        float swaySpeed, coralSpeed;

        /**
         * Something swam by at (x, y, z), relative to the root corner: the polyps around close. A disturbance near a
         * recent one renews it (a fish that stays keeps them closed).
         */
        void disturb(float x, float y, float z, float time) {
            float rx = rootPos.getX(), ry = rootPos.getY(), rz = rootPos.getZ();
            if (x < minX - rx - RANGE || x > maxX - rx + 1 + RANGE || z < minZ - rz - RANGE || z > maxZ - rz + 1 + RANGE
                    || y < minY - ry - RANGE || y > maxY - ry + 1 + RANGE) return;
            int oldest = 0;
            for (int i = 0; i < distCount; i++) {
                float dx = dist[i * 4] - x, dy = dist[i * 4 + 1] - y, dz = dist[i * 4 + 2] - z;
                float age = time - dist[i * 4 + 3];
                if (dx * dx + dy * dy + dz * dz < 4 && age < OPEN) {
                    dist[i * 4] = x;
                    dist[i * 4 + 1] = y;
                    dist[i * 4 + 2] = z;
                    // stays closed: renewed as if it had closed just now, without opening in between
                    if (age >= CLOSE) dist[i * 4 + 3] = time - CLOSE;
                    return;
                }
                if (dist[i * 4 + 3] < dist[oldest * 4 + 3]) oldest = i;
            }
            int i = distCount < MAX_DIST ? distCount++ : oldest;
            dist[i * 4] = x;
            dist[i * 4 + 1] = y;
            dist[i * 4 + 2] = z;
            dist[i * 4 + 3] = time;
        }

        /** M66.5: whether any disturbance still closes polyps now ({@link #closed} is 0 everywhere otherwise). */
        boolean anyDisturbance(float time) {
            for (int i = 0; i < distCount; i++) {
                float age = time - dist[i * 4 + 3];
                if (age >= 0 && age <= CLOSE + OPEN) return true;
            }
            return false;
        }

        /** How far the polyp anchored at (x, y, z) is closed (0 open .. 1 closed). */
        float closed(float x, float y, float z, float time) {
            float c = 0;
            for (int i = 0; i < distCount; i++) {
                float age = time - dist[i * 4 + 3];
                if (age < 0 || age > CLOSE + OPEN) continue;
                float env = age < CLOSE ? age / CLOSE : 1 - (age - CLOSE) / OPEN;
                float dx = dist[i * 4] - x, dy = dist[i * 4 + 1] - y, dz = dist[i * 4 + 2] - z;
                float d = (float) Math.sqrt(dx * dx + dy * dy + dz * dz);
                c = Math.max(c, env * Math.clamp(1.4F - d / RANGE, 0F, 1F));
            }
            return c;
        }

        /** Polyps of this mesh closed right now (smoke tests). */
        boolean anyClosed(float time) {
            for (int i = 0; i < distCount; i++) if (time - dist[i * 4 + 3] <= CLOSE + OPEN) return true;
            return false;
        }

        Mesh() {
            for (int i = 0; i < layers.length; i++) layers[i] = new Layer();
        }

        int vertices() {
            return quads * 4;
        }

        /** M75: the box of the vertices at rest (min x, y, z, max x, y, z, relative to the root corner); after {@link #prepareSway}. */
        float[] extent() {
            return extent;
        }

        /**
         * P5: the per-vertex sway factors ({@link Layer#pre}); after the build, on the thread that built the mesh. M75: also the
         * {@link #extent}. M77: the coral phase terms ({@link Layer#coral}), the modes and the speeds.
         */
        void prepareSway() {
            float[] e = {Float.MAX_VALUE, Float.MAX_VALUE, Float.MAX_VALUE, -Float.MAX_VALUE, -Float.MAX_VALUE, -Float.MAX_VALUE};
            int modes = 0;
            float coral = 0;
            for (Layer l : layers) {
                int verts = l.light.size() * 4;
                float[] v = l.v.elements();
                float[] pre = new float[verts * PRE];
                float[] cor = null;
                for (int q = 0; q < l.light.size(); q++) {
                    int md = l.mode.getInt(q);
                    if (md == ANIM_NONE) continue;
                    modes |= 1 << md;
                    if (cor == null) cor = new float[verts * CORAL];
                    for (int k = 0; k < 4; k++) {
                        int i = q * 4 + k, o = i * STRIDE, c = i * CORAL;
                        float ph = v[o + 13], wt = v[o + 12];
                        cor[c] = (float) Math.sin(ph);
                        cor[c + 1] = (float) Math.cos(ph);
                        cor[c + 2] = (float) Math.sin(ph * 1.3F);
                        cor[c + 3] = (float) Math.cos(ph * 1.3F);
                        // the speed of this motion at full weight (per second: 20 ticks)
                        float sp = md == ANIM_RISE ? 0.28F * 0.025F * 20 : SwayKernel.AMP[md] * SwayKernel.FREQ[md] * 20;
                        if (md == ANIM_PULSE) {
                            float dx = v[o] - v[o + 9], dy = v[o + 1] - v[o + 10], dz = v[o + 2] - v[o + 11];
                            sp += 0.12F * 0.06F * 20 * (float) Math.sqrt(dx * dx + dy * dy + dz * dz);
                        }
                        coral = Math.max(coral, sp * wt);
                    }
                }
                l.coral = cor;
                for (int i = 0; i < verts; i++) {
                    for (int j = 0; j < 3; j++) {
                        e[j] = Math.min(e[j], v[i * STRIDE + j]);
                        e[j + 3] = Math.max(e[j + 3], v[i * STRIDE + j]);
                    }
                    float h = v[i * STRIDE + 8];
                    int p = i * PRE;
                    pre[p] = swayMax > 0 ? (float) Math.min(swayMax, swayPerBlock * Math.pow(h, 1.25)) : 0F;
                    pre[p + 1] = (float) Math.sin(h * 0.12);
                    pre[p + 2] = (float) Math.cos(h * 0.12);
                    pre[p + 3] = (float) Math.sin(h * 0.1);
                    pre[p + 4] = (float) Math.cos(h * 0.1);
                }
                l.pre = pre;
            }
            if (e[0] <= e[3]) System.arraycopy(e, 0, extent, 0, 6);
            coralModes = modes;
            coralSpeed = coral;
            swaySpeed = (float) (swayMax * SwayKernel.W * 20);
        }
    }

    /** Plants inside whose polyps are closed right now (smoke tests). */
    public static int closedMeshes(float time) {
        int n = 0;
        for (Mesh m : MESHES.values()) if (m.anyClosed(time)) n++;
        return n;
    }

    /** Blocks the mesh is built from: the client level (inside) or the copy of the interior for the miniature (outside). */
    @FunctionalInterface
    interface BlockSource {
        BlockState get(int x, int y, int z);
    }

    /**
     * The blocks of one plant, collected from its source (parts and redness keyed relative to the root) and their box
     * (inclusive, in the source's coordinates): everything the mesh build needs, so the build itself may run on a worker.
     */
    record Collected(BlockPos root, PlantSpecies sp, Long2ObjectOpenHashMap<PlantPart> parts, it.unimi.dsi.fastutil.longs.Long2IntOpenHashMap tints,
                     int minX, int minY, int minZ, int maxX, int maxY, int maxZ, net.minecraft.core.Direction face,
                     @javax.annotation.Nullable it.unimi.dsi.fastutil.longs.LongOpenHashSet hidden) {
        Collected(BlockPos root, PlantSpecies sp, Long2ObjectOpenHashMap<PlantPart> parts, it.unimi.dsi.fastutil.longs.Long2IntOpenHashMap tints,
                  int minX, int minY, int minZ, int maxX, int maxY, int maxZ) {
            this(root, sp, parts, tints, minX, minY, minZ, maxX, maxY, maxZ, net.minecraft.core.Direction.UP, null);
        }

        Collected(BlockPos root, PlantSpecies sp, Long2ObjectOpenHashMap<PlantPart> parts, it.unimi.dsi.fastutil.longs.Long2IntOpenHashMap tints,
                  int minX, int minY, int minZ, int maxX, int maxY, int maxZ, net.minecraft.core.Direction face) {
            this(root, sp, parts, tints, minX, minY, minZ, maxX, maxY, maxZ, face, null);
        }
    }

    /**
     * The mesh of the plant whose root block is at {@code root} in the coordinates of {@code src}: every block of this
     * species connected to the root (26-neighbourhood), other roots stop the search.
     */
    static Mesh build(BlockSource src, BlockPos root, PlantSpecies sp, Style style) {
        return geometry(collect(src, root, sp), style);
    }

    /** M70 (P6): the blocks of the plant (reads the source: on the render thread for the level, any thread for a snapshot). */
    static Collected collect(BlockSource src, BlockPos root, PlantSpecies sp) {
        Long2ObjectOpenHashMap<BlockState> blocks = new Long2ObjectOpenHashMap<>();
        ArrayDeque<BlockPos> q = new ArrayDeque<>();
        q.add(root);
        java.util.HashSet<Long> seen = new java.util.HashSet<>();
        seen.add(root.asLong());
        BlockState rs = src.get(root.getX(), root.getY(), root.getZ());
        // M79.6: a plant on a side: searched and built upright (the parts keyed in its upright frame), turned at the end
        net.minecraft.core.Direction face = org.overengineer.bettacraft.plants.AttachedPlantBlock.attach(rs);
        while (!q.isEmpty() && blocks.size() < MAX_BLOCKS) {
            BlockPos p = q.poll();
            BlockState s = src.get(p.getX(), p.getY(), p.getZ());
            if (s.getBlock() != rs.getBlock()) continue;
            if (!p.equals(root) && s.getValue(AquaticPlantBlock.PART) == PlantPart.ROOT) continue;
            blocks.put(BlockPos.asLong(p.getX() - root.getX(), p.getY() - root.getY(), p.getZ() - root.getZ()), s);
            for (int dy = -1; dy <= 1; dy++)
                for (int dz = -1; dz <= 1; dz++)
                    for (int dx = -1; dx <= 1; dx++) {
                        BlockPos n = p.offset(dx, dy, dz);
                        int ox = n.getX() - root.getX(), oy = n.getY() - root.getY(), oz = n.getZ() - root.getZ();
                        if (face != net.minecraft.core.Direction.UP) {
                            int ux = org.overengineer.bettacraft.plants.PlantAttach.cx(face, ox, oy, oz), uy = org.overengineer.bettacraft.plants.PlantAttach.cy(face, ox, oy, oz),
                                    uz = org.overengineer.bettacraft.plants.PlantAttach.cz(face, ox, oy, oz);
                            ox = ux;
                            oy = uy;
                            oz = uz;
                        }
                        if (Math.abs(ox) > REACH || Math.abs(oz) > REACH || oy < -4) continue;
                        if (seen.add(n.asLong())) q.add(n);
                    }
        }
        Long2ObjectOpenHashMap<PlantPart> parts = new Long2ObjectOpenHashMap<>(blocks.size());
        it.unimi.dsi.fastutil.longs.Long2IntOpenHashMap tints = new it.unimi.dsi.fastutil.longs.Long2IntOpenHashMap(blocks.size());
        it.unimi.dsi.fastutil.longs.LongOpenHashSet hidden = org.overengineer.bettacraft.plants.MossCover.applies(sp) ? new it.unimi.dsi.fastutil.longs.LongOpenHashSet() : null;
        for (var e : blocks.long2ObjectEntrySet()) {
            long k = e.getLongKey();
            boolean covered = false;
            if (hidden != null) {
                // M80.1: a moss block with moss or solid blocks on all six sides cannot be seen
                covered = org.overengineer.bettacraft.plants.MossCover.covered(src::get, root.getX() + BlockPos.getX(k), root.getY() + BlockPos.getY(k), root.getZ() + BlockPos.getZ(k));
            }
            if (face != net.minecraft.core.Direction.UP) {
                int x = BlockPos.getX(k), y = BlockPos.getY(k), z = BlockPos.getZ(k);
                k = BlockPos.asLong(org.overengineer.bettacraft.plants.PlantAttach.cx(face, x, y, z), org.overengineer.bettacraft.plants.PlantAttach.cy(face, x, y, z),
                        org.overengineer.bettacraft.plants.PlantAttach.cz(face, x, y, z));
            }
            parts.put(k, e.getValue().getValue(AquaticPlantBlock.PART));
            tints.put(k, (int) e.getValue().getValue(AquaticPlantBlock.TINT));
            if (covered) hidden.add(k);
        }
        int minX = 0, minY = 0, minZ = 0, maxX = 1, maxY = 1, maxZ = 1;
        for (long k : blocks.keySet()) {
            minX = Math.min(minX, BlockPos.getX(k));
            minY = Math.min(minY, BlockPos.getY(k));
            minZ = Math.min(minZ, BlockPos.getZ(k));
            maxX = Math.max(maxX, BlockPos.getX(k) + 1);
            maxY = Math.max(maxY, BlockPos.getY(k) + 1);
            maxZ = Math.max(maxZ, BlockPos.getZ(k) + 1);
        }
        BlockPos r = root.immutable();
        return new Collected(r, sp, parts, tints, r.getX() + minX, r.getY() + minY, r.getZ() + minZ, r.getX() + maxX - 1, r.getY() + maxY - 1,
                r.getZ() + maxZ - 1, face, hidden);
    }

    /**
     * M80.1: the mesh of a ribbon plant (Vallisneria) along the ribbons it grew ({@link org.overengineer.bettacraft.plants.RibbonPlants}),
     * with the blocks no ribbon holds that fall to it (their ribbons found in them as before): every block of a dense wall drawn once
     * (or by the few plants whose ribbons really share it), no longer by every root that reaches it.
     */
    static Mesh buildGrown(BlockSource src, BlockPos root, PlantSpecies sp, org.overengineer.bettacraft.plants.RibbonPlants.Layout layout, Style style) {
        long rk = root.asLong();
        Long2ObjectOpenHashMap<PlantPart> parts = new Long2ObjectOpenHashMap<>();
        it.unimi.dsi.fastutil.longs.Long2IntOpenHashMap tints = new it.unimi.dsi.fastutil.longs.Long2IntOpenHashMap();
        List<PlantSkeleton.Ribbon> ribbons = new java.util.ArrayList<>();
        for (it.unimi.dsi.fastutil.longs.LongArrayList run : layout.runs.get(rk)) {
            it.unimi.dsi.fastutil.longs.LongArrayList cells = new it.unimi.dsi.fastutil.longs.LongArrayList(run.size());
            for (long k : run) {
                int dx = BlockPos.getX(k) - root.getX(), dy = BlockPos.getY(k) - root.getY(), dz = BlockPos.getZ(k) - root.getZ();
                take(src, BlockPos.getX(k), BlockPos.getY(k), BlockPos.getZ(k), BlockPos.asLong(dx, dy, dz), parts, tints);
                cells.add(PlantSkeleton.key(dx, dy, dz));
            }
            ribbons.add(new PlantSkeleton.Ribbon(cells, PlantSkeleton.FLOOR));
        }
        Long2ObjectOpenHashMap<PlantPart> left = new Long2ObjectOpenHashMap<>();
        for (var e : layout.leftovers.long2LongEntrySet()) {
            if (e.getLongValue() != rk) continue;
            long k = e.getLongKey();
            int dx = BlockPos.getX(k) - root.getX(), dy = BlockPos.getY(k) - root.getY(), dz = BlockPos.getZ(k) - root.getZ();
            take(src, BlockPos.getX(k), BlockPos.getY(k), BlockPos.getZ(k), BlockPos.asLong(dx, dy, dz), parts, tints);
            left.put(PlantSkeleton.key(dx, dy, dz), parts.get(BlockPos.asLong(dx, dy, dz)));
        }
        if (!left.isEmpty()) ribbons.addAll(PlantSkeleton.ribbons(left));
        int minX = 0, minY = 0, minZ = 0, maxX = 1, maxY = 1, maxZ = 1;
        for (long k : parts.keySet()) {
            minX = Math.min(minX, BlockPos.getX(k));
            minY = Math.min(minY, BlockPos.getY(k));
            minZ = Math.min(minZ, BlockPos.getZ(k));
            maxX = Math.max(maxX, BlockPos.getX(k) + 1);
            maxY = Math.max(maxY, BlockPos.getY(k) + 1);
            maxZ = Math.max(maxZ, BlockPos.getZ(k) + 1);
        }
        BlockPos r = root.immutable();
        Collected c = new Collected(r, sp, parts, tints, r.getX() + minX, r.getY() + minY, r.getZ() + minZ, r.getX() + maxX - 1, r.getY() + maxY - 1,
                r.getZ() + maxZ - 1, net.minecraft.core.Direction.UP, null);
        return geometry(c, style, ribbons);
    }

    /** M80.1: the part and redness of the plant block at (x, y, z) of the source under the root-relative {@code key}. */
    private static void take(BlockSource src, int x, int y, int z, long key, Long2ObjectOpenHashMap<PlantPart> parts, it.unimi.dsi.fastutil.longs.Long2IntOpenHashMap tints) {
        BlockState s = src.get(x, y, z);
        if (!(s.getBlock() instanceof AquaticPlantBlock)) return;
        parts.put(key, s.getValue(AquaticPlantBlock.PART));
        tints.put(key, (int) s.getValue(AquaticPlantBlock.TINT));
    }

    /** M70 (P6): the mesh of collected blocks (pure computation, any thread; with {@link Style#OUTSIDE} it reads the atlas sprites). */
    static Mesh geometry(Collected c, Style style) {
        return geometry(c, style, null);
    }

    /** As above; {@code ribbons}: the ribbons of a ribbon plant as it grew (M80.1; null: found in its blocks). */
    static Mesh geometry(Collected c, Style style, @javax.annotation.Nullable List<PlantSkeleton.Ribbon> ribbons) {
        BlockPos root = c.root();
        PlantMeshBuilder b = new PlantMeshBuilder(root, c.sp(), c.parts(), c.tints(), style);
        b.hidden = c.hidden();
        b.grown = ribbons;
        b.build();
        Mesh m = b.m;
        if (c.face() != net.minecraft.core.Direction.UP) turn(m, root, c.face()); // M79.6
        m.rootPos = root;
        m.species = c.sp();
        m.box = new AABB(c.minX(), c.minY(), c.minZ(), c.maxX() + 1, c.maxY() + 1, c.maxZ() + 1).inflate(m.swayMax + 1.5);
        m.blocks = c.parts().size();
        m.minX = c.minX();
        m.minY = c.minY();
        m.minZ = c.minZ();
        m.maxX = c.maxX();
        m.maxY = c.maxY();
        m.maxZ = c.maxZ();
        // the same phase inside and outside: interior x/z origins are chunk aligned
        m.phase = (float) ((Math.floorMod(root.getX(), 16) * 0.37 + Math.floorMod(root.getZ(), 16) * 0.61) % (Math.PI * 2));
        m.prepareSway();
        return m;
    }

    /**
     * M79.6: turns a mesh built upright into the frame of the face its plant sits on: the vertices, normals and coral anchors
     * about the centre of the root block, the light positions about the root. The sway height stays the distance from the
     * face (the plant sways more away from its rock).
     */
    static void turn(Mesh m, BlockPos root, net.minecraft.core.Direction face) {
        org.joml.Vector3f t = new org.joml.Vector3f();
        for (Layer l : m.layers) {
            float[] v = l.v.elements();
            int n = l.v.size() / STRIDE;
            for (int i = 0; i < n; i++) {
                int o = i * STRIDE;
                org.overengineer.bettacraft.plants.PlantAttach.toWorld(face, t.set(v[o] - 0.5F, v[o + 1] - 0.5F, v[o + 2] - 0.5F));
                v[o] = t.x + 0.5F;
                v[o + 1] = t.y + 0.5F;
                v[o + 2] = t.z + 0.5F;
                org.overengineer.bettacraft.plants.PlantAttach.toWorld(face, t.set(v[o + 5], v[o + 6], v[o + 7]));
                v[o + 5] = t.x;
                v[o + 6] = t.y;
                v[o + 7] = t.z;
                org.overengineer.bettacraft.plants.PlantAttach.toWorld(face, t.set(v[o + 9] - 0.5F, v[o + 10] - 0.5F, v[o + 11] - 0.5F));
                v[o + 9] = t.x + 0.5F;
                v[o + 10] = t.y + 0.5F;
                v[o + 11] = t.z + 0.5F;
            }
        }
        m.lightIndex.clear();
        for (int i = 0; i < m.lightPos.size(); i++) {
            long k = m.lightPos.getLong(i);
            int x = BlockPos.getX(k) - root.getX(), y = BlockPos.getY(k) - root.getY(), z = BlockPos.getZ(k) - root.getZ();
            long w = BlockPos.asLong(root.getX() + org.overengineer.bettacraft.plants.PlantAttach.wx(face, x, y, z),
                    root.getY() + org.overengineer.bettacraft.plants.PlantAttach.wy(face, x, y, z), root.getZ() + org.overengineer.bettacraft.plants.PlantAttach.wz(face, x, y, z));
            m.lightPos.set(i, w);
            m.lightIndex.put(w, i);
        }
    }

    static net.minecraft.client.renderer.texture.TextureAtlasSprite[] miniSprites() {
        var atlas = Minecraft.getInstance().getModelManager().getAtlas(net.minecraft.world.inventory.InventoryMenu.BLOCK_ATLAS);
        var out = new net.minecraft.client.renderer.texture.TextureAtlasSprite[PlantTex.ALL.length];
        for (int i = 0; i < out.length; i++) out[i] = atlas.getSprite(PlantTex.ALL[i].sprite);
        return out;
    }

    /**
     * Outside (the miniature): the block atlas with its mipmaps (the "mini" leaf textures are in it, being under
     * textures/block), drawn with the entity cut-out shader like the meshes inside (so shader packs treat both the same).
     */
    // a holder: the render type is made on first use (the class itself loads without the render system, JUnit M61)
    static final class Mini {
        private Mini() {}

        static final RenderType TYPE = RenderType.create("bettacraft_plant_mesh_mini", com.mojang.blaze3d.vertex.DefaultVertexFormat.NEW_ENTITY,
                com.mojang.blaze3d.vertex.VertexFormat.Mode.QUADS, 1 << 18, true, false,
                RenderType.CompositeState.builder()
                        .setShaderState(net.minecraft.client.renderer.RenderStateShard.RENDERTYPE_ENTITY_CUTOUT_NO_CULL_SHADER)
                        .setTextureState(new net.minecraft.client.renderer.RenderStateShard.TextureStateShard(net.minecraft.world.inventory.InventoryMenu.BLOCK_ATLAS, false, true))
                        .setTransparencyState(net.minecraft.client.renderer.RenderStateShard.NO_TRANSPARENCY)
                        .setCullState(net.minecraft.client.renderer.RenderStateShard.NO_CULL)
                        .setLightmapState(net.minecraft.client.renderer.RenderStateShard.LIGHTMAP)
                        .setOverlayState(net.minecraft.client.renderer.RenderStateShard.OVERLAY)
                        .createCompositeState(true));
    }

    /**
     * M70 (P1): the static stage of the miniature: the leaves at rest, baked into the GPU buffers of the miniature cells
     * ({@link MiniatureRenderer}) in the block format and drawn like the voxel cells. The cut-out terrain shader (alpha
     * cut-off 0.1 like the entity cut-out of {@link Mini#TYPE}), the mipmapped block atlas and no back-face culling (the
     * leaves are one-sided quads, as in the CPU stage); shader packs treat it as terrain (Iris maps the cut-out shader to
     * its terrain program and, in the shadow pass, its shadow program).
     */
    static final class Static {
        private Static() {}

        static final RenderType TYPE = RenderType.create("bettacraft_plant_mesh_static", com.mojang.blaze3d.vertex.DefaultVertexFormat.BLOCK,
                com.mojang.blaze3d.vertex.VertexFormat.Mode.QUADS, 1 << 16, true, false,
                RenderType.CompositeState.builder()
                        .setShaderState(net.minecraft.client.renderer.RenderStateShard.RENDERTYPE_CUTOUT_SHADER)
                        .setTextureState(net.minecraft.client.renderer.RenderStateShard.BLOCK_SHEET_MIPPED)
                        .setLightmapState(net.minecraft.client.renderer.RenderStateShard.LIGHTMAP)
                        .setCullState(net.minecraft.client.renderer.RenderStateShard.NO_CULL)
                        .createCompositeState(true));
    }

    /**
     * M77: the static stage of the near tanks under a shader pack, in the entity format and drawn with the entity cut-out shader
     * like {@link Mini#TYPE}: the pack lights these leaves with its entity program, as it did the swaying leaves before M77 (with
     * the terrain program they came out lighter and paler, and the extended terrain format got a meaningless {@code at_midBlock}
     * for vertices that are not in a block of their own). Without a pack the near tanks keep {@link Static#TYPE}.
     */
    static final class StaticEntity {
        private StaticEntity() {}

        static final RenderType TYPE = RenderType.create("bettacraft_plant_mesh_static_entity", com.mojang.blaze3d.vertex.DefaultVertexFormat.NEW_ENTITY,
                com.mojang.blaze3d.vertex.VertexFormat.Mode.QUADS, 1 << 16, true, false,
                RenderType.CompositeState.builder()
                        .setShaderState(net.minecraft.client.renderer.RenderStateShard.RENDERTYPE_ENTITY_CUTOUT_NO_CULL_SHADER)
                        .setTextureState(new net.minecraft.client.renderer.RenderStateShard.TextureStateShard(net.minecraft.world.inventory.InventoryMenu.BLOCK_ATLAS, false, true))
                        .setTransparencyState(net.minecraft.client.renderer.RenderStateShard.NO_TRANSPARENCY)
                        .setCullState(net.minecraft.client.renderer.RenderStateShard.NO_CULL)
                        .setLightmapState(net.minecraft.client.renderer.RenderStateShard.LIGHTMAP)
                        .setOverlayState(net.minecraft.client.renderer.RenderStateShard.OVERLAY)
                        .createCompositeState(true));
    }

    /** The two light directions of the entity shader in a level ({@code Lighting.setupLevel}). */
    private static final float L0X, L0Y, L0Z, L1X, L1Y, L1Z;

    static {
        Vector3f a = new Vector3f(0.2F, 1.0F, -0.7F).normalize(), b = new Vector3f(-0.2F, 1.0F, 0.7F).normalize();
        L0X = a.x;
        L0Y = a.y;
        L0Z = a.z;
        L1X = b.x;
        L1Y = b.y;
        L1Z = b.z;
    }

    /**
     * The directional shading of the entity shader ({@code minecraft_mix_light}: two lights, power 0.6, ambient 0.4) baked
     * into the colour, for the static stage without a shader pack: the terrain shader has no lights of its own, so the
     * leaves look the same as in the CPU stage (drawn with the entity shader). With a pack the pack lights them.
     */
    static int shade(int argb, float nx, float ny, float nz) {
        float l = Math.min(1F, (Math.max(0F, L0X * nx + L0Y * ny + L0Z * nz) + Math.max(0F, L1X * nx + L1Y * ny + L1Z * nz)) * 0.6F + 0.4F);
        int r = Math.round((argb >> 16 & 255) * l), g = Math.round((argb >> 8 & 255) * l), bl = Math.round((argb & 255) * l);
        return argb & 0xFF000000 | r << 16 | g << 8 | bl;
    }

    /**
     * Writes the mesh at rest (no sway, corals still) into a buffer in the block format, its root corner at (ox, oy, oz).
     * Worker thread (the cell build). Returns the vertices written.
     */
    static int emitStatic(Mesh m, VertexConsumer vc, float ox, float oy, float oz, boolean shade) {
        return emitStatic(m, vc, ox, oy, oz, shade, null, null);
    }

    /**
     * As above; M75: with {@code area} (relative to the root corner) {@code worst[0]} becomes the furthest any vertex written
     * lies outside it (the guards: what the static leaves really put out of the tank).
     */
    static int emitStatic(Mesh m, VertexConsumer vc, float ox, float oy, float oz, boolean shade, @javax.annotation.Nullable PlantClip area,
                          @javax.annotation.Nullable float[] worst) {
        int n = 0;
        PlantClip clip = m.clip;
        float[] p = new float[3];
        for (Layer l : m.layers) {
            int quads = l.light.size();
            if (quads == 0) continue;
            float[] v = l.v.elements();
            int[] col = l.color.elements();
            for (int q = 0; q < quads; q++) {
                int li = l.light.getInt(q);
                int light = m.lights.length > li ? m.lights[li] : net.minecraft.client.renderer.LightTexture.FULL_BRIGHT;
                for (int k = 0; k < 4; k++) {
                    int o = (q * 4 + k) * STRIDE;
                    float nx = v[o + 5], ny = v[o + 6], nz = v[o + 7];
                    int c = shade ? shade(col[q * 4 + k], nx, ny, nz) : col[q * 4 + k];
                    p[0] = v[o];
                    p[1] = v[o + 1];
                    p[2] = v[o + 2];
                    if (clip != null) clip.apply(p); // M75: never out of the tank
                    if (area != null) worst[0] = Math.max(worst[0], area.outside(p[0], p[1], p[2]));
                    // the overlay only lands in the entity format (M77, near tanks under a shader pack); the block format has none
                    vc.addVertex(ox + p[0], oy + p[1], oz + p[2]).setColor(c).setUv(v[o + 3], v[o + 4]).setOverlay(OverlayTexture.NO_OVERLAY)
                            .setLight(light).setNormal(nx, ny, nz);
                    n++;
                }
            }
        }
        return n;
    }

    // ------------------------------------------------------------------ drawing

    /** M70 (P6): plant meshes inside on the worker threads: finished builds, and the roots building right now (root -> dirty frame). */
    private record Built(ClientLevel level, long key, Mesh mesh, long since) {}

    private static final java.util.concurrent.ConcurrentLinkedQueue<Built> BUILT = new java.util.concurrent.ConcurrentLinkedQueue<>();
    private static final it.unimi.dsi.fastutil.longs.Long2LongOpenHashMap PENDING = new it.unimi.dsi.fastutil.longs.Long2LongOpenHashMap();
    private static final int MAX_PENDING = 12;
    /** Inside: the plants drawn in the last main pass (they sway; their shadows sway too, the others stand still). */
    private static final it.unimi.dsi.fastutil.longs.LongOpenHashSet SWAYING_INSIDE = new it.unimi.dsi.fastutil.longs.LongOpenHashSet();

    /** A plant inside to draw this frame. */
    private record Candidate(long key, BlockPos pos, Mesh mesh) {}

    public static void onRenderStage(RenderLevelStageEvent event) {
        RenderLevelStageEvent.Stage stage = event.getStage();
        if (stage == RenderLevelStageEvent.Stage.AFTER_CUTOUT_BLOCKS) {
            // M79.8: render.miniaturePlantShadows off: nothing in the shadow pass
            if (shadows && org.overengineer.bettacraft.config.ClientConfig.plantShadows() && IrisCompat.renderingShadowPass()) renderShadow(event);
            return;
        }
        if (stage != RenderLevelStageEvent.Stage.AFTER_BLOCK_ENTITIES) return;
        Minecraft mc = Minecraft.getInstance();
        ClientLevel level = mc.level;
        if (level == null || IrisCompat.renderingShadowPass()) return;
        if (level != meshLevel) {
            MESHES.clear();
            INDEX.clear();
            PENDING.clear();
            BUILT.clear();
            SWAYING_INSIDE.clear();
            if (meshLevel != null) ROOTS.clear();
            meshLevel = level;
        }
        frame++;
        lastDrawn = 0;
        MiniatureStats.interiorVerticesMain = 0;
        MiniatureStats.interiorPlantsSway = 0;
        MiniatureStats.interiorPlantsRest = 0;
        if (!COMPILED_SECTIONS.isEmpty()) {
            for (Long k : COMPILED_SECTIONS.toArray(new Long[0])) {
                COMPILED_SECTIONS.remove(k);
                INDEX.sectionChanged(net.minecraft.core.SectionPos.x(k), net.minecraft.core.SectionPos.y(k), net.minecraft.core.SectionPos.z(k), false, frame);
            }
        }
        Built b;
        while ((b = BUILT.poll()) != null) {
            PENDING.remove(b.key());
            if (b.level() != level || !ROOTS.contains(b.key())) continue;
            MESHES.put(b.key(), b.mesh());
            builds++;
            MiniatureStats.interiorWorkerBuilds++;
            if (b.since() >= 0) maxRebuildDelay = Math.max(maxRebuildDelay, frame - b.since());
        }
        MiniatureStats.interiorPendingBuilds = PENDING.size();
        SWAYING_INSIDE.clear();
        MiniatureStats.interiorNanos = 0;
        if (!active() || ROOTS.isEmpty()) return;
        long t0 = System.nanoTime();
        float time = SwayClock.now(Minecraft.getInstance()); // M77: continuous, see SwayClock
        Vec3 cam = event.getCamera().getPosition();
        PoseStack ps = event.getPoseStack();
        MultiBufferSource.BufferSource buffers = mc.renderBuffers().bufferSource();
        int budget = BUILDS_PER_FRAME;
        List<Candidate> shown = new ArrayList<>();
        for (Long key : ROOTS.toArray(new Long[0])) {
            BlockPos pos = BlockPos.of(key);
            if (pos.distToCenterSqr(cam) > DRAW_DISTANCE * DRAW_DISTANCE) continue;
            BlockState s = level.getBlockState(pos);
            if (!meshed(s) || s.getValue(AquaticPlantBlock.PART) != PlantPart.ROOT) {
                if (level.isLoaded(pos)) {
                    ROOTS.remove(key);
                    INDEX.remove(key);
                    MESHES.remove((long) key);
                }
                continue;
            }
            Mesh m = MESHES.get((long) key);
            long since = m == null ? -1 : INDEX.dirtySince(key);
            if ((m == null || since >= 0) && budget > 0 && !PENDING.containsKey((long) key) && PENDING.size() < MAX_PENDING) {
                budget--;
                submitInside(level, key, pos, ((AquaticPlantBlock) s.getBlock()).species(), since);
            }
            if (m == null) continue;
            if (INDEX.takeRelight(key) || m.lights.length != m.lightPos.size()) {
                int[] l = new int[m.lightPos.size()];
                for (int i = 0; i < l.length; i++) l[i] = LevelRenderer.getLightColor(level, BlockPos.of(m.lightPos.getLong(i)));
                m.lights = l;
            }
            if (!event.getFrustum().isVisible(m.box)) continue;
            shown.add(new Candidate(key, pos, m));
        }
        // M77: every plant in view sways (the vertex budget of M70 is gone; the coral motions are cheaper since the kernel
        // works out their time terms once per plant)
        for (Candidate c : shown) {
            SWAYING_INSIDE.add(c.key());
            MiniatureStats.interiorPlantsSway++;
            if (c.mesh().reactive) senseInside(level, c.mesh(), c.pos(), time);
            MiniatureStats.interiorVerticesMain += draw(c.mesh(), c.pos(), cam, ps, buffers, time, 1F);
            lastDrawn++;
        }
        for (PlantTex t : PlantTex.ALL) buffers.endBatch(RenderType.entityCutoutNoCull(t.texture));
        MiniatureStats.interiorNanos = System.nanoTime() - t0;
        MiniatureStats.interiorNanosTotal += MiniatureStats.interiorNanos;
    }

    /** P6: the blocks of the plant are read here (render thread), its mesh is built on a worker thread. */
    private static void submitInside(ClientLevel level, long key, BlockPos pos, PlantSpecies sp, long since) {
        Collected c = collect((x, y, z) -> level.getBlockState(new BlockPos(x, y, z)), pos, sp);
        PlantClip area = insideArea(level, pos);
        // the flags are cleared now: a change while the mesh is building marks the plant again (built once more afterwards)
        INDEX.put(key, c.minX(), c.minY(), c.minZ(), c.maxX(), c.maxY(), c.maxZ());
        PENDING.put(key, since);
        MiniatureRenderer.submit(() -> {
            Mesh m;
            try {
                m = geometry(c, Style.INSIDE);
                m.clip = PlantClip.forMesh(m, area);
            } catch (Throwable e) {
                org.overengineer.bettacraft.debug.LogArea.RENDER.errorThrottled("plant_mesh_job", "Plant mesh build failed at {}", pos, e);
                m = new Mesh();
                m.box = new AABB(pos);
                m.rootPos = pos;
            }
            BUILT.add(new Built(level, key, m, since));
        });
    }

    /**
     * M75: inside the interior, the walls and the floor around a plant (along the axes through its root, as far as a mesh
     * reaches): its mesh must not reach through them into the void. Null when there are none near (no interior).
     */
    @javax.annotation.Nullable
    static PlantClip insideArea(ClientLevel level, BlockPos root) {
        int reach = REACH + 6;
        float x0 = -Float.MAX_VALUE, x1 = Float.MAX_VALUE, z0 = -Float.MAX_VALUE, z1 = Float.MAX_VALUE, y0 = -Float.MAX_VALUE;
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
        for (int k = 1; k <= reach; k++) {
            if (x1 == Float.MAX_VALUE && shell(level, p.setWithOffset(root, k, 0, 0))) x1 = k;
            if (x0 == -Float.MAX_VALUE && shell(level, p.setWithOffset(root, -k, 0, 0))) x0 = 1 - k;
            if (z1 == Float.MAX_VALUE && shell(level, p.setWithOffset(root, 0, 0, k))) z1 = k;
            if (z0 == -Float.MAX_VALUE && shell(level, p.setWithOffset(root, 0, 0, -k))) z0 = 1 - k;
            if (y0 == -Float.MAX_VALUE && shell(level, p.setWithOffset(root, 0, -k, 0))) y0 = 1 - k + PlantClip.FLOOR;
        }
        boolean any = x0 != -Float.MAX_VALUE || x1 != Float.MAX_VALUE || z0 != -Float.MAX_VALUE || z1 != Float.MAX_VALUE || y0 != -Float.MAX_VALUE;
        return any ? PlantClip.box(x0, y0, z0, x1, Float.MAX_VALUE, z1) : null;
    }

    private static boolean shell(ClientLevel level, BlockPos p) {
        return org.overengineer.bettacraft.tank.interior.InteriorManager.isShellBlock(level.getBlockState(p));
    }

    /** M22.1: everything alive near the polyps of a mesh (inside: the player, other players) closes them for a moment. */
    private static void senseInside(ClientLevel level, Mesh m, BlockPos root, float time) {
        long now = (long) time;
        if (now - m.lastCheck < 4) return;
        m.lastCheck = now;
        AABB box = new AABB(m.minX, m.minY, m.minZ, m.maxX + 1, m.maxY + 1, m.maxZ + 1).inflate(Mesh.RANGE);
        for (var e : level.getEntitiesOfClass(net.minecraft.world.entity.LivingEntity.class, box)) {
            if (e.isSpectator()) continue;
            Vec3 p = e.position();
            m.disturb((float) (p.x - root.getX()), (float) (p.y + e.getBbHeight() * 0.5 - root.getY()), (float) (p.z - root.getZ()), time);
        }
    }

    /**
     * The Iris shadow pass ({@code AFTER_CUTOUT_BLOCKS} while Iris renders the shadow map): the meshes built for the main
     * pass, transformed by the shadow model-view matrix of the event (the pass's own render-system model-view is the
     * identity, like for the entities Iris draws there). The main camera's frustum does not apply, only the distance.
     * Inside, the plants that swayed in the main pass sway here too, the others stand still. M70 (P4): the miniatures cast
     * their shadows from the static buffers ({@link MiniaturePlants#renderShadow}; M77: patched, so they sway too).
     */
    private static void renderShadow(RenderLevelStageEvent event) {
        lastShadowDrawn = 0;
        MiniatureStats.interiorVerticesShadow = 0;
        MiniatureStats.cpuPlantVerticesShadow = 0;
        MiniatureStats.cpuSwayVerticesShadow = 0;
        MiniatureStats.staticPlantDrawsShadow = 0;
        Minecraft mc = Minecraft.getInstance();
        ClientLevel level = mc.level;
        if (level == null || !active()) return;
        long t0 = System.nanoTime();
        if (shadowBuffers == null) shadowBuffers = MultiBufferSource.immediate(new com.mojang.blaze3d.vertex.ByteBufferBuilder(1 << 18));
        float time = SwayClock.now(Minecraft.getInstance()); // M77: continuous, see SwayClock
        Vec3 cam = event.getCamera().getPosition();
        PoseStack ps = new PoseStack();
        ps.mulPose(event.getModelViewMatrix());
        for (var e : MESHES.long2ObjectEntrySet()) {
            BlockPos pos = BlockPos.of(e.getLongKey());
            if (pos.distToCenterSqr(cam) > SHADOW_DISTANCE * SHADOW_DISTANCE) continue;
            if (level != meshLevel) break;
            MiniatureStats.interiorVerticesShadow += draw(e.getValue(), pos, cam, ps, shadowBuffers, time, SWAYING_INSIDE.contains(e.getLongKey()) ? 1F : 0F);
            lastShadowDrawn++;
        }
        MiniatureStats.interiorShadowNanos = System.nanoTime() - t0;
        // M21.1: the meshes of the miniatures shown right now cast shadows too
        lastShadowDrawn += MiniaturePlants.renderShadow(event.getModelViewMatrix(), cam, SHADOW_DISTANCE);
        // (M22.1: the swaying water plants of the miniatures with them)
        shadowBuffers.endBatch();
        shadowPasses++;
    }

    /** Shadow passes the meshes were drawn in (smoke tests). */
    public static int shadowPasses;
    /** Off: the meshes cast no shadow, as before (the smoke test's before/after picture). */
    public static boolean shadows = true;
    /**
     * M70: the picture comparison with the old code: every CPU sway path (miniature outside, inside, the foreign swaying
     * plants through {@link MiniatureSway#swayOffForTest}) with amplitude 0 and the coral motions at rest, so the sway
     * stage and the static stage can be compared in the rest pose. Set by the dev tour by reflection.
     */
    public static volatile boolean swayOffForTest;
    /** M77: the pose kernel of the render thread ({@link #drawAt}). */
    private static final SwayKernel KERNEL = new SwayKernel();

    private static int draw(Mesh m, BlockPos root, Vec3 cam, PoseStack ps, MultiBufferSource buffers, float time, float sway) {
        ps.pushPose();
        ps.translate(root.getX() - cam.x, root.getY() - cam.y, root.getZ() - cam.z);
        int n = drawAt(m, ps, buffers, time, null, sway, sway);
        ps.popPose();
        return n;
    }

    /**
     * Draws a mesh with its sway; {@code ps} is at the corner of the root block. {@code all}: one render type for every
     * layer (the atlas-mapped meshes of the miniature), else each layer with its own texture. {@code sway} and {@code anim}
     * scale the sway and the coral motions (M70: 1 near, fading to 0 towards the static stage; 0 = at rest). Returns the
     * vertices written.
     * <p>
     * M22.1, besides the sway (by the height above the root, like kelp) every quad moves as its {@code ANIM_*} says,
     * around its anchor (the base of its polyp or tentacle) and by its weight (0 at the anchor, 1 at its reach):
     * {@link #ANIM_WIGGLE} and {@link #ANIM_TUFT} wave a little, {@link #ANIM_POLYP} waves and closes towards its base when
     * something swims by ({@link Mesh#closed}), {@link #ANIM_PULSE} swells and shrinks slowly and sways, {@link #ANIM_RISE}
     * lifts and lowers a mushroom disc. Everything at draw time; the mesh is built once.
     */
    static int drawAt(Mesh m, PoseStack ps, MultiBufferSource buffers, float time, @javax.annotation.Nullable RenderType all, float sway, float anim) {
        if (swayOffForTest) {
            sway = 0;
            anim = 0;
        }
        PoseStack.Pose pose = ps.last();
        Matrix4f mat = pose.pose();
        // M77 (A2): the pose from the shared kernel (time terms once per plant, per vertex only multiplications)
        SwayKernel kernel = KERNEL;
        kernel.begin(m, time, sway, anim);
        int n = 0;
        for (int t = 0; t < PlantTex.ALL.length; t++) {
            Layer l = m.layers[t];
            if (l.light.isEmpty()) continue;
            VertexConsumer vc = buffers.getBuffer(all != null ? all : RenderType.entityCutoutNoCull(PlantTex.ALL[t].texture));
            float[] v = l.v.elements();
            int[] col = l.color.elements();
            int quads = l.light.size();
            for (int q = 0; q < quads; q++) {
                int light = m.lights.length > l.light.getInt(q) ? m.lights[l.light.getInt(q)] : net.minecraft.client.renderer.LightTexture.FULL_BRIGHT;
                int mode = l.mode.getInt(q);
                for (int k = 0; k < 4; k++) {
                    int vi = q * 4 + k, o = vi * STRIDE;
                    kernel.vertex(l, vi, mode);
                    vc.addVertex(mat, kernel.x, kernel.y, kernel.z).setColor(col[vi]).setUv(v[o + 3], v[o + 4])
                            .setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(pose, v[o + 5], v[o + 6], v[o + 7]);
                    n++;
                }
            }
        }
        return n;
    }
}
