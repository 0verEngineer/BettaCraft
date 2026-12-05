package org.overengineer.bettacraft.gametest;

import org.overengineer.bettacraft.gametest.framework.GameTestFailure;
import org.overengineer.bettacraft.config.Features;
import org.overengineer.bettacraft.config.Feature;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Proxy;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import org.overengineer.bettacraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestAssertException;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import org.overengineer.bettacraft.tank.PackedTank;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.Property;
import org.overengineer.bettacraft.gametest.framework.GameTestHolder;
import org.overengineer.bettacraft.gametest.framework.PrefixGameTestTemplate;
import org.overengineer.bettacraft.BettaCraft;
import org.overengineer.bettacraft.config.CommonConfig;
import org.overengineer.bettacraft.critters.CritterGenes;
import org.overengineer.bettacraft.critters.CritterSpecies;
import org.overengineer.bettacraft.entity.betta.BettaEntity;
import org.overengineer.bettacraft.genetics.BettaGenotype;
import org.overengineer.bettacraft.genetics.BettaSpecies;
import org.overengineer.bettacraft.registry.ModAttachments;
import org.overengineer.bettacraft.tank.TankBlock;
import org.overengineer.bettacraft.tank.TankBlockEntity;
import org.overengineer.bettacraft.tank.TankData;
import org.overengineer.bettacraft.tank.TankInhabitants;
import org.overengineer.bettacraft.tank.TankMultiblock;
import org.overengineer.bettacraft.tank.interior.InteriorManager;
import org.overengineer.bettacraft.tank.interior.InteriorRegion;
import org.overengineer.bettacraft.tank.interior.InteriorRegions;

/**
 * M32 part b, dev group {@code -Pcreate} (Create, Create Aeronautics and Sable in run/create-mods): tanks travel on a
 * mechanical bearing (moved up, turned by a quarter) and on a Sable sub-level, by Create's and Sable's public classes
 * through reflection. Nothing may be lost or doubled: blocks, water, small animals, the interior region and its blocks,
 * the bettas (packed during the trip, back afterwards, each exactly once). Without Create the tests pass at once.
 */
@GameTestHolder(BettaCraft.MOD_ID)
@PrefixGameTestTemplate(false)
public final class CreateGameTests {
    private static final String EMPTY = "empty_32x10x32";

    private CreateGameTests() {}

    static boolean create() {
        return org.overengineer.bettacraft.platform.Platform.get().isModLoaded("create");
    }

    static Block block(String id) {
        Block b = BuiltInRegistries.BLOCK.getValue(Identifier.parse(id));
        if (b == Blocks.AIR) throw new GameTestFailure("no block " + id);
        return b;
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    static BlockState with(BlockState s, String property, Comparable value) {
        for (Property<?> p : s.getProperties()) if (p.getName().equals(property)) return s.setValue((Property) p, value);
        throw new GameTestFailure("no property " + property + " on " + s);
    }

    static Field field(Class<?> c, String name) {
        for (Class<?> k = c; k != null; k = k.getSuperclass()) {
            try {
                Field f = k.getDeclaredField(name);
                f.setAccessible(true);
                return f;
            } catch (NoSuchFieldException ignored) {
            }
        }
        throw new GameTestFailure("no field " + c.getName() + "." + name);
    }

    static Method method(Class<?> c, String name, int params) {
        for (Method m : c.getMethods()) if (m.getName().equals(name) && m.getParameterCount() == params) return m;
        throw new GameTestFailure("no method " + c.getName() + "." + name);
    }

    /** A tank of sx x sy x sz blocks at rel (x, y, z), full of water, with two bettas and two snails. */
    static TankBlockEntity stockedTank(GameTestHelper h, int x, int y, int z, int sx, int sy, int sz) {
        TankBlockEntity c = CritterGameTests.tank(h, x, y, z, sx, sy, sz, (long) sx * sy * sz * 1000L);
        c.getTank().setWaterQuality(1F);
        RandomSource r = RandomSource.create(32);
        CommunityFishGameTests.betta(h, c, BettaGenotype.randomWild(BettaSpecies.SPLENDENS, r), false);
        CommunityFishGameTests.betta(h, c, BettaGenotype.randomWild(BettaSpecies.SPLENDENS, r), true);
        org.overengineer.bettacraft.critters.TankCritters.add(h.getLevel(), c, CritterSpecies.APPLE_SNAIL, CritterGenes.pure(0, 0.5F), true, 30);
        org.overengineer.bettacraft.critters.TankCritters.add(h.getLevel(), c, CritterSpecies.APPLE_SNAIL, CritterGenes.pure(0, 0.5F), false, 30);
        return c;
    }

    static List<UUID> animals(GameTestHelper h, TankBlockEntity c) {
        List<UUID> out = new ArrayList<>();
        for (Entity e : TankInhabitants.liveInhabitants(h.getLevel(), c.getTank())) out.add(e.getUUID());
        return out;
    }

    /** How many live entities with this id the level has (0 while packed, exactly 1 afterwards). */
    static int alive(ServerLevel level, UUID id) {
        Entity e = level.getEntity(id);
        return e != null && e.isAlive() ? 1 : 0;
    }

    /** The bearing below {@code anchor} (rel), facing up, and its block entity. */
    static BlockEntity bearing(GameTestHelper h, BlockPos rel) {
        h.setBlock(rel, with(block("create:mechanical_bearing").defaultBlockState(), "facing", Direction.UP));
        BlockEntity be = h.getLevel().getBlockEntity(h.absolutePos(rel));
        if (be == null) throw new GameTestFailure("no bearing block entity");
        return be;
    }

    /** Assembles the bearing's contraption; returns the contraption entity. */
    static Entity assemble(BlockEntity bearing) throws Exception {
        method(bearing.getClass(), "assemble", 0).invoke(bearing);
        Object moved = field(bearing.getClass(), "movedContraption").get(bearing);
        if (moved == null) {
            Object ex = field(bearing.getClass(), "lastException").get(bearing);
            throw new GameTestFailure("the bearing did not assemble: " + ex);
        }
        hold(bearing);
        return (Entity) moved;
    }

    /** A bearing without rotation would put its contraption down again on its next tick: it waits for the test. */
    static void hold(BlockEntity bearing) {
        try {
            field(bearing.getClass(), "assembleNextTick").setBoolean(bearing, false);
        } catch (IllegalAccessException e) {
            throw new GameTestFailure("bearing: " + e);
        }
    }

    /** Puts the contraption down after moving it by {@code offset} and turning it by {@code angle} degrees. */
    static void disassemble(BlockEntity bearing, Entity contraption, BlockPos offset, float angle) throws Exception {
        contraption.setPos(contraption.getX() + offset.getX(), contraption.getY() + offset.getY(), contraption.getZ() + offset.getZ());
        method(contraption.getClass(), "setAngle", 1).invoke(contraption, angle);
        method(bearing.getClass(), "disassemble", 0).invoke(bearing);
    }

    private static int interiorBlocks(ServerLevel interior, InteriorRegion r, Block b) {
        int n = 0;
        BlockPos.MutableBlockPos m = new BlockPos.MutableBlockPos();
        for (int x = 0; x < r.sizeX(); x++)
            for (int y = 0; y < r.sizeY(); y++)
                for (int z = 0; z < r.sizeZ(); z++) if (interior.getBlockState(m.set(r.toWorld(x, y, z))).is(b)) n++;
        return n;
    }

    // ------------------------------------------------------------------ tests

    /**
     * A 2x2x2 tank on a bearing goes up three blocks: on the contraption the bettas are packed (not in the world), the
     * tank is gone from its place; put down, the same tank stands three blocks higher with its water, snails, interior
     * region (same id, its stone still there) and the same two bettas, each exactly once, adopted by it.
     */
    @GameTest(template = EMPTY, batch = "bettacraft_create", timeoutTicks = 200)
    public static void bearingCarriesTankWithEverything(GameTestHelper h) throws Exception {
        if (!create()) {
            h.succeed();
            return;
        }
        ServerLevel level = h.getLevel();
        BlockEntity bearing = bearing(h, new BlockPos(4, 1, 4));
        TankBlockEntity c = stockedTank(h, 4, 2, 4, 2, 2, 2);
        TankData t = c.getTank();
        UUID tankId = t.id();
        long water = t.waterMb();
        int critters = t.critters().size();
        InteriorRegion r = InteriorManager.ensureRegion(level, c);
        ServerLevel interior = InteriorManager.interiorLevel(level.getServer());
        interior.setBlockAndUpdate(r.toWorld(3, 0, 3), Blocks.STONE.defaultBlockState());
        interior.setBlockAndUpdate(r.toWorld(20, 5, 9), Blocks.STONE.defaultBlockState());
        int regionId = r.id();
        List<UUID> bettas = animals(h, c);
        h.assertTrue(bettas.size() == 2, "two bettas in the tank: " + bettas.size());
        BlockPos oldAnchor = c.getBlockPos();
        Entity contraption = assemble(bearing);
        h.assertTrue(!(level.getBlockState(oldAnchor).getBlock() instanceof TankBlock), "the tank left its place");
        h.onEachTick(() -> hold(bearing));
        h.runAfterDelay(2, () -> {
            for (UUID u : bettas) h.assertTrue(alive(level, u) == 0, "a betta travels packed, not in the world");
            h.assertTrue(InteriorRegions.get(level.getServer()).get(regionId) != null, "the region stays while the tank travels");
            try {
                disassemble(bearing, contraption, new BlockPos(0, 3, 0), 0F);
            } catch (Exception e) {
                throw new GameTestFailure("disassembly failed: " + e);
            }
            h.succeedWhen(() -> {
                TankBlockEntity n = TankMultiblock.getController(level, oldAnchor.above(3));
                h.assertTrue(n != null, "a tank stands three blocks higher");
                TankData nt = n.getTank();
                h.assertTrue(nt.id().equals(tankId), "the same tank");
                h.assertTrue(nt.memberCount() == 8 && nt.min().equals(oldAnchor.above(3)), "all eight blocks: " + nt);
                h.assertTrue(nt.waterMb() == water, "the water: " + nt.waterMb() + " of " + water);
                h.assertTrue(nt.critters().size() == critters, "the snails: " + nt.critters().size());
                for (var k : nt.critters()) h.assertTrue(nt.contains(BlockPos.containing(k.x, k.y + 0.01, k.z)), "a snail inside the moved tank");
                h.assertTrue(nt.regionId() == regionId, "the same interior region");
                InteriorRegion nr = InteriorRegions.get(level.getServer()).get(regionId);
                h.assertTrue(nr != null && interiorBlocks(interior, nr, Blocks.STONE) == 2, "the interior keeps its stones");
                for (UUID u : bettas) {
                    h.assertTrue(alive(level, u) == 1, "the betta is back exactly once");
                    Entity e = level.getEntity(u);
                    h.assertTrue(nt.contains(e.blockPosition()), "the betta swims in the moved tank: " + e.blockPosition());
                    h.assertTrue(ModAttachments.TANK_REF.get(e).tankId().equals(tankId)
                            && ModAttachments.TANK_REF.get(e).controller().equals(n.getBlockPos()), "adopted by the moved tank");
                }
                h.assertTrue(n.stowed().isEmpty(), "nothing left packed");
                h.assertTrue(TankInhabitants.liveInhabitants(level, nt).size() == 2, "two bettas in the moved tank");
            });
        });
    }

    /**
     * A 3x1x2 tank turned by a quarter on the bearing: it comes back as 2x1x3, its interior turned with it (a new region of
     * the turned shape; the marker block at the turned place, the old region gone), the front turned, the bettas inside.
     */
    @GameTest(template = EMPTY, batch = "bettacraft_create", timeoutTicks = 200)
    public static void bearingTurnsTankAndInterior(GameTestHelper h) throws Exception {
        if (!create()) {
            h.succeed();
            return;
        }
        ServerLevel level = h.getLevel();
        BlockEntity bearing = bearing(h, new BlockPos(10, 1, 10));
        TankBlockEntity c = stockedTank(h, 10, 2, 10, 3, 1, 2);
        c.getTank().setFront(Direction.SOUTH);
        UUID tankId = c.getTank().id();
        InteriorRegion r = InteriorManager.ensureRegion(level, c);
        ServerLevel interior = InteriorManager.interiorLevel(level.getServer());
        // marker in the tank block (x+2, z+0) of the 3 x 2 footprint: the far end of the long side
        interior.setBlockAndUpdate(r.toWorld(2 * 16 + 8, 0, 4), Blocks.GOLD_BLOCK.defaultBlockState());
        int oldRegion = r.id();
        List<UUID> bettas = animals(h, c);
        BlockPos anchor = c.getBlockPos();
        Entity contraption = assemble(bearing);
        h.onEachTick(() -> hold(bearing));
        h.runAfterDelay(2, () -> {
            try {
                disassemble(bearing, contraption, BlockPos.ZERO, 90F);
            } catch (Exception e) {
                throw new GameTestFailure("disassembly failed: " + e);
            }
            h.succeedWhen(() -> {
                TankBlockEntity n = null;
                for (int dx = -3; dx <= 3 && n == null; dx++)
                    for (int dz = -3; dz <= 3 && n == null; dz++) {
                        TankBlockEntity k = TankMultiblock.getController(level, anchor.offset(dx, 0, dz));
                        if (k != null && k.getTank().id().equals(tankId)) n = k;
                    }
                h.assertTrue(n != null, "the turned tank formed");
                TankData nt = n.getTank();
                h.assertTrue(nt.memberCount() == 6 && nt.sizeX() == 2 && nt.sizeZ() == 3, "turned to 2 x 3: " + nt);
                h.assertTrue(nt.front().getAxis() == Direction.Axis.X, "the front turned with it: " + nt.front());
                h.assertTrue(InteriorRegions.get(level.getServer()).get(oldRegion) == null, "the old region is gone");
                InteriorRegion nr = InteriorRegions.get(level.getServer()).get(nt.regionId());
                h.assertTrue(nr != null && nr.sizeX() == 32 && nr.sizeZ() == 48, "a region of the turned shape");
                h.assertTrue(interiorBlocks(interior, nr, Blocks.GOLD_BLOCK) == 1, "the marker block came along");
                for (UUID u : bettas) {
                    h.assertTrue(alive(level, u) == 1, "the betta is back exactly once");
                    h.assertTrue(nt.contains(level.getEntity(u).blockPosition()), "the betta is in the turned tank");
                }
                // the marker lies in the block that was at the far end of the long side: after a quarter turn about the
                // bearing's axis that block is in the turned tank's z extent
                BlockPos gold = null;
                for (int x = 0; x < nr.sizeX() && gold == null; x++)
                    for (int z = 0; z < nr.sizeZ() && gold == null; z++)
                        if (interior.getBlockState(nr.toWorld(x, 0, z)).is(Blocks.GOLD_BLOCK)) gold = new BlockPos(x, 0, z);
                h.assertTrue(gold != null, "found the marker");
            });
        });
    }

    /** Only one block of a long tank sits on the bearing: all its blocks move together (they are attached to each other). */
    @GameTest(template = EMPTY, batch = "bettacraft_create", timeoutTicks = 200)
    public static void tankMovesAsAWhole(GameTestHelper h) throws Exception {
        if (!create()) {
            h.succeed();
            return;
        }
        ServerLevel level = h.getLevel();
        BlockEntity bearing = bearing(h, new BlockPos(18, 1, 4));
        TankBlockEntity c = stockedTank(h, 16, 2, 4, 4, 1, 1);
        UUID tankId = c.getTank().id();
        Set<Long> old = new HashSet<>(c.getTank().members());
        var watcher = QuestAdv.watcher(h, c); // M45
        Entity contraption = assemble(bearing);
        for (long l : old) h.assertTrue(level.getBlockState(BlockPos.of(l)).isAir(), "every block of the tank left");
        h.onEachTick(() -> hold(bearing));
        h.runAfterDelay(2, () -> {
            try {
                disassemble(bearing, contraption, new BlockPos(0, 2, 0), 0F);
            } catch (Exception e) {
                throw new GameTestFailure("disassembly failed: " + e);
            }
            h.succeedWhen(() -> {
                TankBlockEntity n = TankMultiblock.getController(level, BlockPos.of(old.iterator().next()).above(2));
                h.assertTrue(n != null && n.getTank().id().equals(tankId) && n.getTank().memberCount() == 4, "the whole tank came back");
                h.assertTrue(TankInhabitants.liveInhabitants(level, n.getTank()).size() == 2, "with both bettas");
                QuestAdv.check(h, watcher, "travelling_tank"); // M45
            });
        });
    }

    /** Eggs in the bubble nest: the tank refuses the trip, the contraption does not assemble and nothing changes. */
    @GameTest(template = EMPTY, batch = "bettacraft_create", timeoutTicks = 100)
    public static void tankWithEggsStaysPut(GameTestHelper h) throws Exception {
        if (!create()) {
            h.succeed();
            return;
        }
        ServerLevel level = h.getLevel();
        BlockEntity bearing = bearing(h, new BlockPos(24, 1, 20));
        TankBlockEntity c = stockedTank(h, 24, 2, 20, 2, 2, 2);
        List<UUID> bettas = animals(h, c);
        BettaEntity male = null, female = null;
        for (Entity e : TankInhabitants.liveInhabitants(level, c.getTank())) {
            if (e instanceof BettaEntity b) {
                if (b.isFemale()) female = b;
                else male = b;
            }
        }
        h.assertTrue(male != null && female != null, "a pair");
        TankData t = c.getTank();
        t.setTargetTemp(27F);
        t.setWaterTemp(27F);
        RandomSource r = RandomSource.create(7);
        for (int i = 0; i < 60 && (t.nest() == null || !t.nest().hasEggs()); i++) org.overengineer.bettacraft.tank.TankBreeding.step(level, c, 0.05, r);
        h.assertTrue(t.nest() != null && t.nest().hasEggs(), "eggs in the nest");
        method(bearing.getClass(), "assemble", 0).invoke(bearing);
        h.assertTrue(field(bearing.getClass(), "movedContraption").get(bearing) == null, "the bearing did not take the tank");
        h.runAfterDelay(2, () -> {
            h.assertTrue(TankMultiblock.getController(level, c.getBlockPos()) == c, "the tank stands where it was");
            for (UUID u : bettas) h.assertTrue(alive(level, u) == 1, "the bettas are still there");
            h.succeed();
        });
    }

    /** With features.compat.create.contraptions off Create cannot move a tank (as before M32). */
    @GameTest(template = EMPTY, batch = "bettacraft_create_config", timeoutTicks = 60)
    public static void switchOffKeepsTanksUnmovable(GameTestHelper h) throws Exception {
        if (!create()) {
            h.succeed();
            return;
        }
        boolean saved = Features.own(Feature.CREATE_CONTRAPTIONS);
        try {
            Features.set(Feature.CREATE_CONTRAPTIONS, false);
            BlockEntity bearing = bearing(h, new BlockPos(4, 1, 20));
            TankBlockEntity c = CritterGameTests.tank(h, 4, 2, 20, 2, 1, 2, 4000L);
            method(bearing.getClass(), "assemble", 0).invoke(bearing);
            h.assertTrue(field(bearing.getClass(), "movedContraption").get(bearing) == null, "the bearing did not take the tank");
            h.assertTrue(TankMultiblock.getController(h.getLevel(), c.getBlockPos()) == c, "the tank stays");
        } finally {
            Features.set(Feature.CREATE_CONTRAPTIONS, saved);
        }
        h.succeed();
    }

    /**
     * Sable (Create Aeronautics): the tank is assembled into a sub-level like a physics assembler does; there it is the
     * same tank (region, water) with its bettas packed and its care paused. Disassembled a quarter turned onto the ground
     * again, the bettas come back into the turned tank.
     */
    @GameTest(template = EMPTY, batch = "bettacraft_create_config", timeoutTicks = 300)
    public static void airshipCarriesTank(GameTestHelper h) throws Exception {
        if (!org.overengineer.bettacraft.platform.Platform.get().isModLoaded("sable")) {
            h.succeed();
            return;
        }
        // M50: this is the trip with features.compat.create.travelCare off (M32 B2); with it on see CreateTravelGameTests
        boolean saved = Features.own(Feature.CREATE_TRAVEL_CARE);
        Features.set(Feature.CREATE_TRAVEL_CARE, false);
        CreateTravelGameTests.atEnd(h, () -> Features.set(Feature.CREATE_TRAVEL_CARE, saved));
        ServerLevel level = h.getLevel();
        TankBlockEntity c = stockedTank(h, 12, 3, 22, 2, 1, 3);
        UUID tankId = c.getTank().id();
        long water = c.getTank().waterMb();
        int regionId = InteriorManager.ensureRegion(level, c).id();
        List<UUID> bettas = animals(h, c);
        BlockPos anchor = c.getBlockPos();
        Class<?> helper = Class.forName("dev.ryanhcode.sable.api.SubLevelAssemblyHelper");
        Class<?> predicate = Class.forName("dev.ryanhcode.sable.api.SubLevelAssemblyHelper$FrontierPredicate");
        Object onlyTanks = Proxy.newProxyInstance(predicate.getClassLoader(), new Class<?>[]{predicate}, (p, m, a) -> {
            if (m.getName().equals("isValidConnection")) return ((BlockState) a[3]).getBlock() instanceof TankBlock;
            return m.getName().equals("hashCode") ? 0 : m.getName().equals("equals") ? p == a[0] : null;
        });
        Object gathered = method(helper, "gatherConnectedBlocks", 4).invoke(null, anchor, level, 64, onlyTanks);
        Object blocks = gathered.getClass().getMethod("blocks").invoke(gathered);
        Object bounds = gathered.getClass().getMethod("boundingBox").invoke(gathered);
        h.assertTrue(blocks instanceof Set<?> s && s.size() == 6, "Sable gathers the six tank blocks: " + blocks);
        Object subLevel = method(helper, "assembleBlocks", 4).invoke(null, level, anchor, blocks, bounds);
        Object plot = subLevel.getClass().getMethod("getPlot").invoke(subLevel);
        BlockPos plotAnchor = (BlockPos) plot.getClass().getMethod("getCenterBlock").invoke(plot);
        h.runAfterDelay(5, () -> {
            TankBlockEntity up = TankMultiblock.getController(level, plotAnchor);
            h.assertTrue(up != null && up.getTank().id().equals(tankId), "the tank is on the airship: " + up);
            h.assertTrue(up.getTank().regionId() == regionId && up.getTank().waterMb() == water, "with its region and water");
            h.assertTrue(up.stowed().size() == 2, "the bettas travel packed: " + up.stowed().size());
            for (UUID u : bettas) h.assertTrue(alive(level, u) == 0, "no betta left behind in the world");
            h.assertTrue(!(level.getBlockState(anchor).getBlock() instanceof TankBlock), "nothing left at the old place");
            try {
                Class<?> sim = Class.forName("dev.simulated_team.simulated.util.SimAssemblyHelper");
                Method dis = null;
                for (Method m : sim.getMethods()) if (m.getName().equals("disassembleSubLevel")) dis = m;
                if (dis == null) throw new GameTestFailure("no disassembleSubLevel");
                dis.invoke(null, level, subLevel, plotAnchor, anchor.above(2), Rotation.CLOCKWISE_90, false);
            } catch (ReflectiveOperationException e) {
                throw new GameTestFailure("disassembly failed: " + e);
            }
            h.succeedWhen(() -> {
                TankBlockEntity n = null;
                for (int dx = -3; dx <= 3 && n == null; dx++)
                    for (int dz = -3; dz <= 3 && n == null; dz++) {
                        TankBlockEntity k = TankMultiblock.getController(level, anchor.offset(dx, 2, dz));
                        if (k != null && k.getTank().id().equals(tankId)) n = k;
                    }
                h.assertTrue(n != null, "the tank is back on the ground");
                h.assertTrue(n.getTank().memberCount() == 6 && n.getTank().sizeX() == 3 && n.getTank().sizeZ() == 2, "turned: " + n.getTank());
                h.assertTrue(n.getTank().waterMb() == water, "the water");
                for (UUID u : bettas) {
                    h.assertTrue(alive(level, u) == 1, "the betta is back exactly once");
                    h.assertTrue(n.getTank().contains(level.getEntity(u).blockPosition()), "in the tank");
                }
            });
        });
    }

    // ------------------------------------------------------------------ M32 part c: endings without a landing

    /** The tank (controller) with this id within {@code r} blocks of {@code at}, or null. */
    static TankBlockEntity tankNear(ServerLevel level, BlockPos at, UUID id, int r) {
        for (BlockPos p : BlockPos.betweenClosed(at.offset(-r, -r, -r), at.offset(r, r, r))) {
            TankBlockEntity k = TankMultiblock.getController(level, p);
            if (k != null && k.getTank().id().equals(id)) return k;
        }
        return null;
    }

    private static List<ItemEntity> tankItems(ServerLevel level, BlockPos at) {
        List<ItemEntity> out = new ArrayList<>();
        for (ItemEntity e : level.getEntitiesOfClass(ItemEntity.class, new AABB(at).inflate(8))) {
            if (e.getItem().getItem() instanceof BlockItem bi && bi.getBlock() instanceof TankBlock) out.add(e);
        }
        return out;
    }

    /**
     * Create cannot place the controller of a 2x2x2 tank (bedrock at its target): the other seven blocks form the tank
     * with its id, both bettas exactly once, the snails, the stone of the interior; the dropped block keeps its glass.
     */
    @GameTest(template = EMPTY, batch = "bettacraft_create", timeoutTicks = 200)
    public static void controllerThatCannotBePutDownLosesNothing(GameTestHelper h) throws Exception {
        if (!create()) {
            h.succeed();
            return;
        }
        ServerLevel level = h.getLevel();
        BlockEntity bearing = bearing(h, new BlockPos(4, 1, 4));
        TankBlockEntity c = stockedTank(h, 4, 2, 4, 2, 2, 2);
        UUID tankId = c.getTank().id();
        InteriorRegion r = InteriorManager.ensureRegion(level, c);
        ServerLevel interior = InteriorManager.interiorLevel(level.getServer());
        interior.setBlockAndUpdate(r.toWorld(20, 3, 20), Blocks.STONE.defaultBlockState()); // in the far block (+1, 0, +1)
        List<UUID> bettas = animals(h, c);
        BlockPos oldAnchor = c.getBlockPos();
        Entity contraption = assemble(bearing);
        h.onEachTick(() -> hold(bearing));
        h.runAfterDelay(2, () -> {
            level.setBlockAndUpdate(oldAnchor.above(3), Blocks.BEDROCK.defaultBlockState());
            try {
                disassemble(bearing, contraption, new BlockPos(0, 3, 0), 0F);
            } catch (Exception e) {
                throw new GameTestFailure("disassembly failed: " + e);
            }
            h.succeedWhen(() -> {
                TankBlockEntity n = tankNear(level, oldAnchor.above(3), tankId, 2);
                h.assertTrue(n != null, "the tank formed from its other blocks with its id");
                h.assertTrue(level.getBlockState(oldAnchor.above(3)).is(Blocks.BEDROCK), "bedrock stays");
                int blocks = 0, snails = 0;
                Set<Integer> regions = new HashSet<>();
                for (BlockPos p : BlockPos.betweenClosed(oldAnchor.above(3), oldAnchor.offset(1, 4, 1))) {
                    TankBlockEntity k = TankMultiblock.getController(level, p);
                    if (k != null && k.getBlockPos().equals(p)) {
                        blocks += k.getTank().memberCount();
                        snails += k.getTank().critters().size();
                        regions.add(k.getTank().regionId());
                    }
                }
                h.assertTrue(blocks == 7, "seven blocks in tanks: " + blocks);
                h.assertTrue(snails == 2, "both snails: " + snails);
                for (UUID u : bettas) {
                    h.assertTrue(alive(level, u) == 1, "the betta is back exactly once");
                    h.assertTrue(TankMultiblock.getController(level, level.getEntity(u).blockPosition()) != null, "the betta is in a tank");
                }
                int stones = 0;
                for (int id : regions) {
                    InteriorRegion k = InteriorRegions.get(level.getServer()).get(id);
                    if (k != null) stones += interiorBlocks(interior, k, Blocks.STONE);
                }
                h.assertTrue(stones == 1, "the interior stone came along: " + stones);
                boolean glass = false;
                for (ItemEntity e : tankItems(level, oldAnchor)) {
                    if (e.getItem().get(org.overengineer.bettacraft.registry.ModDataComponents.GLASS.get()) != null) glass = true;
                }
                h.assertTrue(glass, "the dropped tank block keeps its glass");
            });
        });
    }

    /**
     * A one-block tank that Create cannot put down becomes a packed tank item (its data, the two packed bettas); placed
     * again somewhere else, the same tank comes back with its region, snails and the two bettas, each exactly once.
     */
    @GameTest(template = EMPTY, batch = "bettacraft_create", timeoutTicks = 200)
    public static void tankThatCannotBePutDownBecomesAPackedItem(GameTestHelper h) throws Exception {
        if (!create()) {
            h.succeed();
            return;
        }
        ServerLevel level = h.getLevel();
        BlockEntity bearing = bearing(h, new BlockPos(4, 1, 4));
        TankBlockEntity c = stockedTank(h, 4, 2, 4, 1, 1, 1);
        UUID tankId = c.getTank().id();
        int regionId = InteriorManager.ensureRegion(level, c).id();
        List<UUID> bettas = animals(h, c);
        BlockPos oldAnchor = c.getBlockPos();
        Entity contraption = assemble(bearing);
        h.onEachTick(() -> hold(bearing));
        h.runAfterDelay(2, () -> {
            level.setBlockAndUpdate(oldAnchor.above(3), Blocks.BEDROCK.defaultBlockState());
            try {
                disassemble(bearing, contraption, new BlockPos(0, 3, 0), 0F);
            } catch (Exception e) {
                throw new GameTestFailure("disassembly failed: " + e);
            }
            h.runAfterDelay(2, () -> {
                List<ItemEntity> items = tankItems(level, oldAnchor);
                h.assertTrue(items.size() == 1 && PackedTank.isPacked(items.getFirst().getItem()), "one packed tank item, no plain one: " + items.size());
                h.assertTrue(PackedTank.animals(items.getFirst().getItem()) == 2, "with both bettas");
                h.assertTrue(InteriorRegions.get(level.getServer()).get(regionId) != null, "the region waits for the packed tank");
                for (UUID u : bettas) h.assertTrue(alive(level, u) == 0, "a betta is packed, not in the world");
                // a player puts it down somewhere else
                ItemStack stack = items.getFirst().getItem().copy();
                items.getFirst().discard();
                BlockPos floor = h.absolutePos(new BlockPos(12, 1, 12));
                level.setBlockAndUpdate(floor, Blocks.STONE.defaultBlockState());
                ServerPlayer sp = MockPlayers.serverPlayer(h);
                try {
                    sp.setItemInHand(InteractionHand.MAIN_HAND, stack);
                    stack.useOn(new UseOnContext(level, sp, InteractionHand.MAIN_HAND, stack,
                            new BlockHitResult(Vec3.atCenterOf(floor).add(0, 0.5, 0), Direction.UP, floor, false)));
                } finally {
                    sp.level().getServer().getPlayerList().remove(sp);
                }
                h.succeedWhen(() -> {
                    TankBlockEntity n = TankMultiblock.getController(level, floor.above());
                    h.assertTrue(n != null && n.getTank().id().equals(tankId), "the same tank stands where it was placed");
                    h.assertTrue(n.getTank().regionId() == regionId, "with its interior region");
                    h.assertTrue(n.getTank().critters().size() == 2, "and its snails");
                    for (UUID u : bettas) {
                        h.assertTrue(alive(level, u) == 1, "the betta is back exactly once");
                        h.assertTrue(n.getTank().contains(level.getEntity(u).blockPosition()), "in the placed tank");
                    }
                    h.assertTrue(n.stowed().isEmpty(), "nothing left packed");
                });
            });
        });
    }

    /** The contraption with a tank is destroyed (killed): the tank's interior region is freed, no orphan stays behind. */
    @GameTest(template = EMPTY, batch = "bettacraft_create", timeoutTicks = 100)
    public static void destroyedContraptionFreesTheRegion(GameTestHelper h) throws Exception {
        if (!create()) {
            h.succeed();
            return;
        }
        ServerLevel level = h.getLevel();
        BlockEntity bearing = bearing(h, new BlockPos(4, 1, 4));
        TankBlockEntity c = stockedTank(h, 4, 2, 4, 2, 1, 2);
        int regionId = InteriorManager.ensureRegion(level, c).id();
        Entity contraption = assemble(bearing);
        h.onEachTick(() -> hold(bearing));
        h.runAfterDelay(2, () -> {
            h.assertTrue(InteriorRegions.get(level.getServer()).get(regionId) != null, "the region stays while the tank travels");
            contraption.kill((net.minecraft.server.level.ServerLevel) contraption.level());
            h.succeedWhen(() -> h.assertTrue(InteriorRegions.get(level.getServer()).get(regionId) == null, "the region of the destroyed tank is freed"));
        });
    }

    /**
     * M76.2 (U1): a tank on a minecart contraption (Create's cart assembler) picked up with the wrench: Create discards the
     * contraption entity and keeps its data in the minecart contraption item. The tank's interior region stays (it used to be
     * freed like a destroyed contraption's); placed again on a rail and put down, the same tank comes back with its interior.
     */
    @GameTest(template = EMPTY, batch = "bettacraft_create", timeoutTicks = 200)
    public static void pickedUpMinecartContraptionKeepsTheRegion(GameTestHelper h) throws Exception {
        if (!create()) {
            h.succeed();
            return;
        }
        ServerLevel level = h.getLevel();
        BlockPos assemblerRel = new BlockPos(4, 1, 4);
        h.setBlock(new BlockPos(4, 0, 4), Blocks.STONE);
        h.setBlock(assemblerRel, block("create:cart_assembler").defaultBlockState());
        TankBlockEntity c = stockedTank(h, 4, 2, 4, 1, 1, 1);
        UUID tankId = c.getTank().id();
        InteriorRegion r0 = InteriorManager.ensureRegion(level, c);
        int regionId = r0.id();
        ServerLevel interior = InteriorManager.interiorLevel(level.getServer());
        interior.setBlockAndUpdate(r0.toWorld(3, 0, 3), Blocks.STONE.defaultBlockState());
        BlockPos assembler = h.absolutePos(assemblerRel);
        net.minecraft.world.entity.vehicle.Minecart cart = net.minecraft.world.entity.EntityType.MINECART.create(level);
        cart.moveTo(assembler.getX() + 0.5, assembler.getY(), assembler.getZ() + 0.5, 0, 0);
        level.addFreshEntity(cart);
        BlockEntity abe = level.getBlockEntity(assembler);
        h.assertTrue(abe != null, "the cart assembler's block entity");
        Method assemble = null;
        for (Class<?> k = abe.getClass(); k != null && assemble == null; k = k.getSuperclass()) {
            for (Method m : k.getDeclaredMethods()) if (m.getName().equals("assemble") && m.getParameterCount() == 3) assemble = m;
        }
        h.assertTrue(assemble != null, "CartAssemblerBlockEntity.assemble");
        assemble.setAccessible(true);
        assemble.invoke(abe, level, assembler, cart);
        h.assertTrue(!cart.getPassengers().isEmpty(), "the contraption rides the cart");
        h.assertTrue(TankMultiblock.getBE(level, c.getBlockPos()) == null, "the tank left its place");
        level.setBlockAndUpdate(assembler, Blocks.RAIL.defaultBlockState()); // an unpowered assembler would put it down again
        h.runAfterDelay(3, () -> {
            ServerPlayer sp = MockPlayers.serverPlayer(h);
            try {
                sp.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(BuiltInRegistries.ITEM.get(ResourceLocation.parse("create:wrench"))));
                sp.setShiftKeyDown(true);
                sp.teleportTo(cart.getX() + 1.5, cart.getY(), cart.getZ()); // beside the cart, as a player with a wrench is
                net.neoforged.neoforge.common.NeoForge.EVENT_BUS.post(new net.neoforged.neoforge.event.entity.player.PlayerInteractEvent.EntityInteract(sp, InteractionHand.MAIN_HAND, cart));
                ItemStack picked = ItemStack.EMPTY;
                for (ItemStack st : sp.getInventory().items) {
                    if (BuiltInRegistries.ITEM.getKey(st.getItem()).getPath().contains("minecart_contraption")) picked = st.copy();
                }
                h.assertTrue(!picked.isEmpty(), "the wrench picked the contraption up as an item (cart alive " + cart.isAlive() + ", passengers " + cart.getPassengers() + ")");
                h.assertTrue(!cart.isAlive(), "the cart is gone");
                ItemStack item = picked;
                h.runAfterDelay(3, () -> {
                    sp.getServer().getPlayerList().remove(sp); // the player with the item stays until the end of the tick
                    h.assertTrue(InteriorRegions.get(level.getServer()).get(regionId) != null, "the region of the picked-up tank stays");
                    // placed again on a rail and put down: the same tank with its region
                    BlockPos rail = h.absolutePos(new BlockPos(12, 1, 12));
                    level.setBlockAndUpdate(rail.below(), Blocks.STONE.defaultBlockState());
                    level.setBlockAndUpdate(rail, Blocks.RAIL.defaultBlockState());
                    ServerPlayer p2 = MockPlayers.serverPlayer(h);
                    try {
                        p2.setItemInHand(InteractionHand.MAIN_HAND, item);
                        item.useOn(new UseOnContext(level, p2, InteractionHand.MAIN_HAND, item, new BlockHitResult(Vec3.atCenterOf(rail), Direction.UP, rail, false)));
                    } finally {
                        p2.getServer().getPlayerList().remove(p2);
                    }
                    Entity contraption = null;
                    for (Entity e : level.getEntities((Entity) null, new AABB(rail).inflate(3), e -> e.getClass().getName().endsWith("OrientedContraptionEntity"))) contraption = e;
                    h.assertTrue(contraption != null, "the contraption is back on the rail");
                    Entity placed = contraption;
                    h.runAfterDelay(2, () -> {
                        try {
                            method(placed.getClass(), "disassemble", 0).invoke(placed);
                        } catch (Exception e) {
                            throw new GameTestAssertException("disassembly failed: " + e);
                        }
                        h.succeedWhen(() -> {
                            TankBlockEntity n = tankNear(level, rail.above(), tankId, 3);
                            h.assertTrue(n != null, "the tank stands again");
                            // the cart put it down turned: its interior turned with it into a new region (bearingTurnsTankAndInterior)
                            InteriorRegion nr = InteriorRegions.get(level.getServer()).get(n.getTank().regionId());
                            h.assertTrue(nr != null && interiorBlocks(interior, nr, Blocks.STONE) == 1, "with its interior (the stone came along)");
                        });
                    });
                });
            } catch (RuntimeException e) {
                sp.getServer().getPlayerList().remove(sp);
                throw e;
            }
        });
    }

    // ------------------------------------------------------------------ M69.5 point 14: the drive adapter on the cabinet

    /**
     * A drive adapter with its plate on the cabinet under a tank and one on a joined block of the row that sticks out beside the tank
     * both charge the tank (two inputs, the same power as at the tank's wall); the cabinet's own shaft on the side of an adapter does
     * not take it as well (no double charging); an adapter on a cabinet without a tank gives nothing (the goggles say "no tank");
     * the adapters stay when the tank is rebuilt (grown over the joined block).
     */
    @GameTest(template = EMPTY, batch = "bettacraft_m695_cabinet_adapter", timeoutTicks = 300)
    public static void driveAdapterOnTheCabinetChargesTheTank(GameTestHelper h) {
        if (!create()) {
            h.succeed();
            return;
        }
        ServerLevel level = h.getLevel();
        CreateDriveGameTests.Saved saved = CreateDriveGameTests.Saved.current();
        CreateDriveGameTests.Saved.powered(false);
        BlockState cabinet = org.overengineer.bettacraft.registry.ModBlocks.CABINET.get().defaultBlockState()
                .setValue(org.overengineer.bettacraft.equipment.CabinetBlock.FACING, Direction.NORTH);
        // the front row x 4..6 (x 6 sticks out east, joined), the back row x 4..5; the tank on x 4..5
        for (int x = 4; x <= 6; x++) h.setBlock(new BlockPos(x, 1, 4), cabinet);
        for (int x = 4; x <= 5; x++) h.setBlock(new BlockPos(x, 1, 5), cabinet);
        TankBlockEntity c0 = AerationGameTests.tank(h, 4, 2, 4, 2, 2, 2);
        c0.getTank().setPowerBuffer(0);
        Block adapter = block("bettacraft:drive_adapter");
        h.setBlock(new BlockPos(4, 1, 3), with(adapter.defaultBlockState(), "facing", Direction.NORTH)); // on the front of the cabinet
        CreateDeviceGameTests.motor(h, new BlockPos(4, 1, 2), Direction.SOUTH, 64);
        h.setBlock(new BlockPos(7, 1, 4), with(adapter.defaultBlockState(), "facing", Direction.EAST)); // on the joined block beside the tank
        CreateDeviceGameTests.motor(h, new BlockPos(8, 1, 4), Direction.WEST, 64);
        // a cabinet without a tank, with an adapter
        h.setBlock(new BlockPos(12, 1, 4), cabinet);
        h.setBlock(new BlockPos(12, 1, 3), with(adapter.defaultBlockState(), "facing", Direction.NORTH));
        CreateDeviceGameTests.motor(h, new BlockPos(12, 1, 2), Direction.SOUTH, 64);
        BlockPos front = h.absolutePos(new BlockPos(4, 1, 3)), side = h.absolutePos(new BlockPos(7, 1, 4)), lone = h.absolutePos(new BlockPos(12, 1, 3));
        h.runAfterDelay(10, () -> {
            try {
                TankBlockEntity c = TankMultiblock.getController(level, h.absolutePos(new BlockPos(4, 2, 4)));
                org.overengineer.bettacraft.tank.TankEquipment.invalidate(c);
                var found = org.overengineer.bettacraft.tank.TankEquipment.driveAdapters(level, c);
                h.assertTrue(found.size() == 2 && found.contains(front) && found.contains(side), "both adapters at the cabinet row: " + found);
                // the cabinet's own shaft on the adapter's side: the adapter is no shaft of the cabinet
                if (level.getBlockEntity(h.absolutePos(new BlockPos(4, 1, 4))) instanceof org.overengineer.bettacraft.equipment.CabinetBlockEntity cab)
                    cab.setDriveSide(org.overengineer.bettacraft.equipment.DriveSide.FRONT);
                long b0 = c.getTank().powerBuffer();
                org.overengineer.bettacraft.tank.TankDrive.step(level, c, 20);
                long added = c.getTank().powerBuffer() - b0;
                h.assertTrue(c.driveInputs() == 2 && added == 2L * 256 * 20 && c.driveFe() == 512, "two inputs, 256 FE/t each: " + c.driveInputs()
                        + " inputs, " + added + " FE (" + c.driveFe() + " FE/t)");
                h.assertTrue(TankMultiblock.getController(level, lone) == null
                        && org.overengineer.bettacraft.tank.TankDrive.BRIDGE.adapterState(level, lone) != null, "the lone adapter exists");
                var info = org.overengineer.bettacraft.compat.info.InfoData.block(level, front);
                h.assertTrue(info != null && info.getIntOr("adapter_state", 0) == 2, "the overlay: charging: " + info);
                // rebuilt: the tank grows over the joined block (a new shape, maybe a new controller): both still charge it
                for (int y = 2; y <= 3; y++) for (int z = 4; z <= 5; z++) {
                    h.setBlock(new BlockPos(6, y, z), org.overengineer.bettacraft.registry.ModBlocks.TANK.get().defaultBlockState());
                    TankMultiblock.onTankBlockAdded(level, h.absolutePos(new BlockPos(6, y, z)), null);
                }
                TankBlockEntity grown = TankMultiblock.getController(level, h.absolutePos(new BlockPos(4, 2, 4)));
                h.assertTrue(grown != null && grown.getTank().sizeX() == 3, "the tank grew");
                org.overengineer.bettacraft.tank.TankEquipment.invalidate(grown);
                var after = org.overengineer.bettacraft.tank.TankEquipment.driveAdapters(level, grown);
                h.assertTrue(after.size() == 2 && after.contains(front) && after.contains(side), "after the rebuild: " + after);
                grown.getTank().setPowerBuffer(0);
                org.overengineer.bettacraft.tank.TankDrive.step(level, grown, 20);
                h.assertTrue(grown.driveInputs() == 2 && grown.driveFe() == 512, "charges after the rebuild: " + grown.driveFe());
            } catch (RuntimeException e) {
                saved.apply();
                throw e;
            }
            // the lone adapter: no care step serves it, it turns idle and shows "no tank"
            h.runAfterDelay(80, () -> {
                try {
                    int[] st = org.overengineer.bettacraft.tank.TankDrive.BRIDGE.adapterState(level, lone);
                    h.assertTrue(st != null && st[0] == 0, "no tank at the lone adapter: " + java.util.Arrays.toString(st));
                    var info = org.overengineer.bettacraft.compat.info.InfoData.block(level, lone);
                    h.assertTrue(info != null && info.getIntOr("adapter_state", 0) == 0 && info.contains("adapter_state"), "the overlay: no tank: " + info);
                } finally {
                    saved.apply();
                }
                h.succeed();
            });
        });
    }
}
