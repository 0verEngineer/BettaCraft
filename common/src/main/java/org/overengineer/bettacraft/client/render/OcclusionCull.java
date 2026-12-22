package org.overengineer.bettacraft.client.render;

import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Entity;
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
 * Cost: a result is kept per tank / animal. A hidden result is tested again whenever the camera or the game tick changed (a
 * tank must never appear late); a visible one is kept while the camera stays within {@link #VISIBLE_MOVE} blocks for at most
 * {@link #VISIBLE_TICKS} ticks (it only becomes hidden a little later). Everything runs on the render thread: a test is cheap
 * (a visible box: mostly one ray; a hidden one: rays that end at the wall in front of it), so no background thread is needed.
 */
public final class OcclusionCull {
    /** Block tests of one box at most (then: visible). */
    static final int BUDGET = 20_000;
    /** A visible result is kept while the camera moved less than this (blocks) ... */
    static final double VISIBLE_MOVE = 0.75;
    /** ... and for at most this many ticks. */
    static final int VISIBLE_TICKS = 8;
    /** Our animals' boxes are widened by this much (they move between two tests). */
    static final double ANIMAL_MARGIN = 0.25;

    /** Tests: the culling off regardless of the option. */
    public static volatile boolean disabledForTest;
    /** Counters for the smokes (render thread). */
    public static long tests, rays, steps, nanos, tanksHidden, tankDrawsSkipped, tankDrawsInShadow, miniaturesSkipped, entitiesSkipped, entityTests;

    private static final class Entry {
        double cx = Double.NaN, cy, cz;
        long tick = Long.MIN_VALUE;
        double minX, minY, minZ, maxX, maxY, maxZ;
        boolean hidden;
        int hint;
    }

    private static final Map<Object, Entry> CACHE = new WeakHashMap<>();
    private static final OcclusionRays.Result RESULT = new OcclusionRays.Result();
    private static final BlockPos.MutableBlockPos POS = new BlockPos.MutableBlockPos();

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
        if (t == null || be.getLevel() == null || TravellingTankRenderer.travelling(be)) return false;
        BlockPos mn = t.min(), mx = t.max();
        boolean h = hidden(be, mn.getX(), mn.getY(), mn.getZ(), mx.getX() + 1, mx.getY() + 1, mx.getZ() + 1);
        return h;
    }

    /**
     * Whether one of our animals is hidden: in a tank, the tank's answer; elsewhere (a pond, the world) its own box. Never in the
     * shadow pass. Asked by the renderers' {@code shouldRender} after their own tests passed.
     */
    public static boolean entityHidden(Entity e) {
        if (!active()) return false;
        Vec3 p = e.position();
        for (TankBlockEntity be : TankBlockEntity.CLIENT_CONTROLLERS) {
            TankData t = be.getTank();
            if (t == null || be.getLevel() != e.level()) continue;
            BlockPos mn = t.min(), mx = t.max();
            if (p.x >= mn.getX() && p.x <= mx.getX() + 1 && p.y >= mn.getY() && p.y <= mx.getY() + 1 && p.z >= mn.getZ() && p.z <= mx.getZ() + 1) {
                boolean h = tankHidden(be);
                if (h) entitiesSkipped++;
                return h;
            }
        }
        AABB b = e.getBoundingBox().inflate(ANIMAL_MARGIN);
        entityTests++;
        boolean h = hidden(e, b.minX, b.minY, b.minZ, b.maxX, b.maxY, b.maxZ);
        if (h) entitiesSkipped++;
        return h;
    }

    /** The cached test of one box for {@code key}. */
    static boolean hidden(Object key, double minX, double minY, double minZ, double maxX, double maxY, double maxZ) {
        Minecraft mc = Minecraft.getInstance();
        ClientLevel level = mc.level;
        if (level == null) return false;
        Vec3 cam = mc.gameRenderer.getMainCamera().getPosition();
        long tick = level.getGameTime();
        Entry en = CACHE.get(key);
        if (en == null) CACHE.put(key, en = new Entry());
        boolean sameBox = en.minX == minX && en.minY == minY && en.minZ == minZ && en.maxX == maxX && en.maxY == maxY && en.maxZ == maxZ;
        if (sameBox && !Double.isNaN(en.cx)) {
            if (en.hidden) {
                if (en.cx == cam.x && en.cy == cam.y && en.cz == cam.z && en.tick == tick) return true;
            } else {
                double dx = en.cx - cam.x, dy = en.cy - cam.y, dz = en.cz - cam.z;
                if (dx * dx + dy * dy + dz * dz < VISIBLE_MOVE * VISIBLE_MOVE && tick - en.tick >= 0 && tick - en.tick < VISIBLE_TICKS) return false;
            }
        }
        long t0 = System.nanoTime();
        OcclusionRays.test((x, y, z) -> {
            var s = level.getBlockState(POS.set(x, y, z));
            return s.isSolidRender(level, POS);
        }, cam.x, cam.y, cam.z, minX, minY, minZ, maxX, maxY, maxZ, en.hint, BUDGET, RESULT);
        nanos += System.nanoTime() - t0;
        tests++;
        rays += RESULT.rays;
        steps += RESULT.steps;
        en.cx = cam.x;
        en.cy = cam.y;
        en.cz = cam.z;
        en.tick = tick;
        en.minX = minX;
        en.minY = minY;
        en.minZ = minZ;
        en.maxX = maxX;
        en.maxY = maxY;
        en.maxZ = maxZ;
        en.hidden = RESULT.hidden;
        if (RESULT.freeRay >= 0) en.hint = RESULT.freeRay;
        if (en.hidden && key instanceof TankBlockEntity) tanksHidden++;
        return en.hidden;
    }

    /** A new level was loaded: forget everything. */
    public static void clear() {
        CACHE.clear();
    }
}
