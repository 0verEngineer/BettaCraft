package org.overengineer.bettacraft.client.render;

import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.EmptyLevelChunk;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.overengineer.bettacraft.client.interior.IrisCompat;
import org.overengineer.bettacraft.config.ClientConfig;
import org.overengineer.bettacraft.tank.TankBlockEntity;
import org.overengineer.bettacraft.tank.TankData;

/**
 * M83: occlusion culling of whole tanks, terraria and paludaria, and of our own animals. A tank hidden behind full opaque blocks
 * (all rays of {@link OcclusionRays} from the camera to its faces end in one) is not drawn: the controller's draw (small animals
 * incl. the far critter mesh of M80.9, floating plants, algae, nest, clutches, sign) and the miniature are left out, and so are
 * our animals inside it (bettas, tankmates, reptiles and amphibians: their renderers ask {@link #entityHidden}). Our animals
 * outside a tank (ponds, the world) are tested with their own box: the client does not know a pond's shape, a pond is open at
 * the top and usually large, so a box over the whole pond would almost never be hidden and would need many rays; the animals in
 * it are what we draw there (the pond plants and water are terrain), and each of them needs a few rays only.
 * <p>
 * Why our own test: Entity Culling computes a hidden tank correctly but draws it anyway, because the controller draws off screen
 * ({@code shouldRenderOffScreen}, 26.x: the global list), and it widens its boxes, so a wall right at the glass never hides
 * (M83 step 1). Rules: never in the Iris shadow pass (a hidden tank still casts its shadow into view), never with the camera in
 * or right at the box, never for a travelling tank (Create, Sable); only full opaque blocks occlude ({@code isSolidRender}:
 * not glass, leaves, fences, slabs). Off with the client option {@code render.occlusionCulling}.
 * <p>
 * Cost (M83.1): the results are kept per tank / animal by {@link OcclusionCache} (its rules there: a hidden answer is kept while the
 * camera moves less than a quarter block, for at most 10 ticks and while no block between changed); the rays test their blocks from
 * the box's end first ({@link OcclusionRays}); the block lookups keep the last chunk section ({@link SectionGrid}); our animals find
 * their tank in an index made once per tick ({@link #tankAt}) instead of a loop over every controller per animal and frame.
 * Everything runs on the render thread.
 */
public final class OcclusionCull {
    /** Block tests of one box at most (then: visible). */
    static final int BUDGET = OcclusionCache.BUDGET;
    /** Our animals' boxes are widened by this much (they move between two tests; kept while inside it). */
    static final double ANIMAL_MARGIN = OcclusionCache.ANIMAL_MARGIN;

    /** Tests: the culling off regardless of the option. */
    public static volatile boolean disabledForTest;
    /** Counters for the smokes (render thread). */
    public static long tests, rays, steps, nanos, tanksHidden, tankDrawsSkipped, tankDrawsInShadow, miniaturesSkipped, entitiesSkipped, entityTests;
    /**
     * M83.1 counters: answers kept, block lookups, lookups that needed a new chunk section, point lists made, tank index rebuilds, tests
     * of animal boxes (outside tanks), questions about a travelling tank (never tested, always drawn).
     */
    public static long cacheHits, lookups, sectionMisses, pointLists, indexBuilds, animalTests, travellingAsked, blockInvalidations;

    private static final OcclusionCache CACHE = new OcclusionCache();
    private static final SectionGrid GRID = new SectionGrid();

    private OcclusionCull() {}

    /** Whether the culling may hide anything right now (option on, not the shadow pass, a level). */
    public static boolean active() {
        if (disabledForTest || !ClientConfig.occlusionCulling()) return false;
        if (IrisCompat.renderingShadowPass()) return false;
        Minecraft mc = Minecraft.getInstance();
        return mc.level != null && mc.isSameThread(); // the cache is not thread safe: the render thread only
    }

    /** The tank's block box (not widened). */
    public static AABB tankBox(TankData t) {
        BlockPos mn = t.min(), mx = t.max();
        return new AABB(mn.getX(), mn.getY(), mn.getZ(), mx.getX() + 1, mx.getY() + 1, mx.getZ() + 1);
    }

    /**
     * Whether the tank of this controller is hidden from the camera this frame (false: drawn). Asked by its block entity renderer,
     * the miniature and our animals inside it; the test runs once per camera position and tick.
     */
    public static boolean tankHidden(TankBlockEntity be) {
        if (!active()) return false;
        TankData t = be.getTank();
        if (t == null || be.getLevel() == null) return false;
        if (TravellingTankRenderer.travelling(be)) {
            travellingAsked++;
            return false;
        }
        BlockPos mn = t.min(), mx = t.max();
        return hidden(be, mn.getX(), mn.getY(), mn.getZ(), mx.getX() + 1, mx.getY() + 1, mx.getZ() + 1, 0);
    }

    /**
     * Whether one of our animals is hidden: in a tank, the tank's answer; elsewhere (a pond, the world) its own box. Never in the
     * shadow pass. Asked by the renderers' {@code shouldRender} after their own tests passed.
     */
    public static boolean entityHidden(Entity e) {
        if (!active()) return false;
        TankBlockEntity be = tankAt(e.level(), e.position());
        if (be != null) {
            boolean h = tankHidden(be);
            if (h) entitiesSkipped++;
            return h;
        }
        AABB b = e.getBoundingBox();
        entityTests++;
        boolean h = hidden(e, b.minX, b.minY, b.minZ, b.maxX, b.maxY, b.maxZ, ANIMAL_MARGIN);
        if (h) entitiesSkipped++;
        return h;
    }

    // ------------------------------------------------------------------ the tank index (M83.1)

    /** Controllers by chunk section of their box, made once per tick (and when the controllers or the level change). */
    private static final Long2ObjectOpenHashMap<List<TankBlockEntity>> INDEX = new Long2ObjectOpenHashMap<>();
    private static long indexTick = Long.MIN_VALUE;
    private static int indexCount = -1;
    private static Level indexLevel;

    /** The client controller whose tank box holds the point (box edges included, as before), null if none. */
    static TankBlockEntity tankAt(Level level, Vec3 p) {
        long tick = level.getGameTime();
        int count = TankBlockEntity.CLIENT_CONTROLLERS.size();
        if (tick != indexTick || count != indexCount || level != indexLevel) {
            INDEX.clear();
            for (TankBlockEntity be : TankBlockEntity.CLIENT_CONTROLLERS) {
                TankData t = be.getTank();
                if (t == null || be.getLevel() != level) continue;
                BlockPos mn = t.min(), mx = t.max();
                // the box's far edges (max + 1) belong to it too: their sections as well
                for (int sx = mn.getX() >> 4; sx <= (mx.getX() + 1) >> 4; sx++)
                    for (int sy = mn.getY() >> 4; sy <= (mx.getY() + 1) >> 4; sy++)
                        for (int sz = mn.getZ() >> 4; sz <= (mx.getZ() + 1) >> 4; sz++)
                            INDEX.computeIfAbsent(SectionPos.asLong(sx, sy, sz), k -> new ArrayList<>(1)).add(be);
            }
            indexTick = tick;
            indexCount = count;
            indexLevel = level;
            indexBuilds++;
        }
        if (INDEX.isEmpty()) return null;
        List<TankBlockEntity> list = INDEX.get(SectionPos.asLong(OcclusionRays.floor(p.x) >> 4, OcclusionRays.floor(p.y) >> 4, OcclusionRays.floor(p.z) >> 4));
        if (list == null) return null;
        for (TankBlockEntity be : list) {
            TankData t = be.getTank();
            if (t == null || be.getLevel() != level) continue;
            BlockPos mn = t.min(), mx = t.max();
            if (p.x >= mn.getX() && p.x <= mx.getX() + 1 && p.y >= mn.getY() && p.y <= mx.getY() + 1 && p.z >= mn.getZ() && p.z <= mx.getZ() + 1) return be;
        }
        return null;
    }

    // ------------------------------------------------------------------ the test

    /** The cached test of one box for {@code key} ({@code margin} above 0: an animal, see {@link OcclusionCache}). */
    static boolean hidden(Object key, double minX, double minY, double minZ, double maxX, double maxY, double maxZ, double margin) {
        Minecraft mc = Minecraft.getInstance();
        ClientLevel level = mc.level;
        if (level == null) return false;
        Vec3 cam = mc.gameRenderer.getMainCamera().getPosition();
        long tick = level.getGameTime();
        long t0 = CACHE.tests, h0 = CACHE.hits, s0 = CACHE.steps, r0 = CACHE.rays, n0 = CACHE.nanos, p0 = CACHE.pointLists, b0 = CACHE.blockInvalidations;
        GRID.reset(level);
        boolean h = CACHE.hidden(key, GRID, cam.x, cam.y, cam.z, tick, minX, minY, minZ, maxX, maxY, maxZ, margin);
        tests += CACHE.tests - t0;
        cacheHits += CACHE.hits - h0;
        steps += CACHE.steps - s0;
        rays += CACHE.rays - r0;
        nanos += CACHE.nanos - n0;
        pointLists += CACHE.pointLists - p0;
        blockInvalidations += CACHE.blockInvalidations - b0;
        lookups += GRID.lookups;
        sectionMisses += GRID.misses;
        if (CACHE.tests != t0) {
            if (margin > 0) animalTests++;
            else if (h) tanksHidden++;
        }
        return h;
    }

    /**
     * A block of the client level changed (from {@code ClientLevel.sendBlockUpdated}): a hidden answer whose rays may pass it is
     * tested again at once (a wall broken open shows the tank in the next frame, not only after the camera moved).
     */
    public static void onBlockChanged(BlockPos pos) {
        if (pos != null && Minecraft.getInstance().isSameThread()) CACHE.blockChanged(pos.getX(), pos.getY(), pos.getZ());
    }

    /** Client tick: a level that was left (or none) is forgotten, so the index and the cache hold none of its tanks. */
    public static void tick() {
        Level now = Minecraft.getInstance().level;
        if (indexLevel != null && indexLevel != now) clear();
    }

    /** A new level was loaded: forget everything. */
    public static void clear() {
        CACHE.clear();
        INDEX.clear();
        indexLevel = null;
        indexTick = Long.MIN_VALUE;
        GRID.reset(null);
    }

    /**
     * M83.1: the block grid of the rays on the client level, keeping the chunk sections it read (the blocks of a ray mostly lie in a
     * few sections; {@code Level.getBlockState} looked the chunk up for every block). Reset for every test ({@link #reset}), so a
     * section never outlives the frame it was read in. Missing chunks, empty sections and blocks outside the build height are air,
     * as {@code Level.getBlockState} answers there.
     */
    static final class SectionGrid implements OcclusionRays.Grid {
        /** Sections kept per test (direct mapped): a ray's two ends and the rays next to it share a few sections. */
        private static final int SLOTS = 16;
        private final BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        private ClientLevel level;
        private final long[] keys = new long[SLOTS];
        private final LevelChunkSection[] sections = new LevelChunkSection[SLOTS]; // null: air (missing chunk, empty section, outside the height)
        private int last = -1;
        int lookups, misses;

        void reset(ClientLevel level) {
            this.level = level;
            java.util.Arrays.fill(keys, Long.MIN_VALUE);
            java.util.Arrays.fill(sections, null);
            last = -1;
            lookups = misses = 0;
        }

        @Override
        public boolean occludes(int x, int y, int z) {
            lookups++;
            int sx = x >> 4, sy = y >> 4, sz = z >> 4;
            long key = SectionPos.asLong(sx, sy, sz);
            int slot = last;
            if (slot < 0 || keys[slot] != key) {
                slot = (int) ((sx * 0x9E3779B1L + sy * 0x85EBCA6BL + sz * 0xC2B2AE35L) >>> 28) & (SLOTS - 1);
                if (keys[slot] != key) {
                    misses++;
                    keys[slot] = key;
                    sections[slot] = section(sx, sy, sz);
                }
                last = slot;
            }
            LevelChunkSection section = sections[slot];
            if (section == null) return false;
            BlockState s = section.getBlockState(x & 15, y & 15, z & 15);
            return s.isSolidRender(level, pos.set(x, y, z));
        }

        private LevelChunkSection section(int sx, int sy, int sz) {
            if (level == null) return null;
            LevelChunk chunk = level.getChunkSource().getChunkNow(sx, sz);
            if (chunk == null || chunk instanceof EmptyLevelChunk) return null;
            LevelChunkSection[] secs = chunk.getSections();
            int idx = chunk.getSectionIndexFromSectionY(sy);
            if (idx < 0 || idx >= secs.length) return null;
            LevelChunkSection s = secs[idx];
            return s == null || s.hasOnlyAir() ? null : s;
        }
    }
}
