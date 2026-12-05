package org.overengineer.bettacraft.gametest;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import org.overengineer.bettacraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import org.overengineer.bettacraft.gametest.framework.GameTestHolder;
import org.overengineer.bettacraft.gametest.framework.PrefixGameTestTemplate;
import org.overengineer.bettacraft.BettaCraft;
import org.overengineer.bettacraft.critters.CritterGenes;
import org.overengineer.bettacraft.critters.CritterSpecies;
import org.overengineer.bettacraft.critters.TankCritters;
import org.overengineer.bettacraft.entity.betta.FishBagItem;
import org.overengineer.bettacraft.plants.Mangroves;
import org.overengineer.bettacraft.registry.ModBlocks;
import org.overengineer.bettacraft.registry.ModItems;
import org.overengineer.bettacraft.tank.TankBlockEntity;
import org.overengineer.bettacraft.tank.TankData;
import org.overengineer.bettacraft.tank.TankInhabitants;
import org.overengineer.bettacraft.tank.TankMoves;
import org.overengineer.bettacraft.tank.TankMultiblock;
import org.overengineer.bettacraft.tank.interior.InteriorManager;
import org.overengineer.bettacraft.tankmates.Clutch;
import org.overengineer.bettacraft.tankmates.TankmateGenes;
import org.overengineer.bettacraft.tankmates.TankmateSpecies;

/**
 * M76.2: tanks moved, copied and joined (review findings M3-M6). A move saved before it ended goes on after loading; a copy of a
 * standing tank ({@code /clone}) is a new, empty tank, not a second one with the same id and interior; joining two tanks keeps
 * the clutches, the breeding box, the flies, the log and the mangroves of the smaller one; packed animals keep the tank from being
 * broken and are never dropped silently. Vanilla only: runs on both loaders.
 */
@GameTestHolder(BettaCraft.MOD_ID)
@PrefixGameTestTemplate(false)
public final class TankMoveGameTests {
    private static final String EMPTY = "empty_32x10x32";
    private static final String BATCH = "bettacraft_m76_moves";

    private TankMoveGameTests() {}

    /**
     * M3: a 2x1x1 tank moved as data (what Create, Sable or a carry mod do: the block entities' data put down six blocks further)
     * and saved at once, before its blocks found each other (the chunk unloads in the waiting time): loaded again, the move goes
     * on and the tank stands at the new place with its id, water and snails (it used to lose its data as an orphan).
     */
    @GameTest(template = EMPTY, batch = BATCH, timeoutTicks = 200)
    public static void aMoveSavedBeforeItEndedGoesOn(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        var reg = level.registryAccess();
        TankBlockEntity c = CritterGameTests.tank(h, 2, 2, 2, 2, 1, 1, 2000);
        TankCritters.add(level, c, CritterSpecies.ZEBRA_NERITE, CritterGenes.WILD, true, 10);
        TankCritters.add(level, c, CritterSpecies.ZEBRA_NERITE, CritterGenes.WILD, false, 10);
        UUID id = c.getTank().id();
        long water = c.getTank().waterMb();
        BlockPos a = c.getBlockPos(), b = a.east();
        BlockState state = level.getBlockState(a);
        CompoundTag da = c.saveWithoutMetadata(reg), db = TankMultiblock.getBE(level, b).saveWithoutMetadata(reg);
        // the mover takes the blocks with their data (no removal of the tank) ...
        for (BlockPos p : List.of(a, b)) {
            level.removeBlockEntity(p);
            level.setBlock(p, Blocks.AIR.defaultBlockState(), 3);
        }
        // ... and puts them down six blocks further south
        BlockPos na = a.south(6), nb = b.south(6);
        level.setBlock(na, state, 3);
        level.setBlock(nb, state, 3);
        TankMultiblock.getBE(level, na).loadWithComponents(org.overengineer.bettacraft.util.NbtCompat.input(reg, da));
        TankMultiblock.getBE(level, nb).loadWithComponents(org.overengineer.bettacraft.util.NbtCompat.input(reg, db));
        h.assertTrue(TankMultiblock.getBE(level, na).movedFrom() != null, "the controller knows it was moved");
        // saved and loaded again before any tick (the chunk unloaded while the blocks waited for each other)
        for (BlockPos p : List.of(na, nb)) {
            TankBlockEntity be = TankMultiblock.getBE(level, p);
            be.loadWithComponents(org.overengineer.bettacraft.util.NbtCompat.input(reg, be.saveWithoutMetadata(reg)));
        }
        h.assertTrue(a.equals(TankMultiblock.getBE(level, na).movedFrom()), "the reloaded controller still knows where it came from");
        h.succeedWhen(() -> {
            TankBlockEntity n = TankMultiblock.getController(level, na);
            h.assertTrue(n != null && n.getBlockPos().equals(na), "the tank stands at the new place");
            TankData t = n.getTank();
            h.assertTrue(t.id().equals(id), "with its id: " + t.id());
            h.assertTrue(t.memberCount() == 2 && t.contains(nb), "both blocks: " + t);
            h.assertTrue(t.waterMb() == water, "its water: " + t.waterMb());
            h.assertTrue(t.critters().size() == 2, "its snails: " + t.critters().size());
            for (var k : t.critters()) h.assertTrue(t.contains(BlockPos.containing(k.x, k.y + 0.01, k.z)), "a snail inside the moved tank");
            h.assertTrue(TankMultiblock.getBE(level, nb).movedFrom() == null && n.movedFrom() == null, "the move ended");
        });
    }

    /**
     * M4: {@code /clone} copies a stocked tank (a betta, two snails, an interior region): the copy is a new, empty tank with its own
     * id and without the original's region, snails or animals; the original keeps everything, the betta swims in it exactly once.
     */
    @GameTest(template = EMPTY, batch = BATCH, timeoutTicks = 200)
    public static void aClonedTankIsANewEmptyTank(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        TankBlockEntity c = CritterGameTests.tank(h, 2, 2, 2, 2, 1, 1, 2000);
        TankCritters.add(level, c, CritterSpecies.ZEBRA_NERITE, CritterGenes.WILD, true, 10);
        TankCritters.add(level, c, CritterSpecies.ZEBRA_NERITE, CritterGenes.WILD, false, 10);
        UUID betta = LiveFoodGameTests.betta(h, c, false, 76_2_4L).getUUID();
        int region = InteriorManager.ensureRegion(level, c).id();
        UUID id = c.getTank().id();
        BlockPos a = c.getBlockPos(), to = a.south(6);
        String cmd = String.format("clone %d %d %d %d %d %d %d %d %d", a.getX(), a.getY(), a.getZ(), a.getX() + 1, a.getY(), a.getZ(),
                to.getX(), to.getY(), to.getZ());
        level.getServer().getCommands().performPrefixedCommand(level.getServer().createCommandSourceStack().withLevel(level).withSuppressedOutput(), cmd);
        h.assertTrue(level.getBlockState(to).is(ModBlocks.TANK.get()) && level.getBlockState(to.east()).is(ModBlocks.TANK.get()), "the clone was made");
        h.runAfterDelay(20, () -> {
            TankBlockEntity o = TankMultiblock.getController(level, a);
            h.assertTrue(o != null && o.getTank().id().equals(id), "the original stands with its id");
            h.assertTrue(o.getTank().regionId() == region, "and its interior region");
            h.assertTrue(o.getTank().critters().size() == 2, "and its snails");
            h.assertTrue(o.getTank().inhabitants().contains(betta), "and its betta");
            TankBlockEntity n = TankMultiblock.getController(level, to);
            h.assertTrue(n != null, "the copy forms a tank");
            h.assertTrue(!n.getTank().id().equals(id), "a new tank, not a second one with the same id");
            h.assertTrue(n.getTank().regionId() != region, "not the same interior: " + n.getTank().regionId());
            h.assertTrue(n.getTank().memberCount() == 2 && n.getTank().contains(to.east()), "both copied blocks in it: " + n.getTank());
            h.assertTrue(n.getTank().critters().isEmpty() && n.getTank().inhabitants().isEmpty() && n.stowed().isEmpty(), "no animals of the original");
            Entity e = level.getEntity(betta);
            h.assertTrue(e != null && e.isAlive() && o.getTank().contains(e.blockPosition()), "the betta stays in the original");
            h.assertTrue(level.getEntities((Entity) null, new AABB(a).inflate(30), x -> x.getUUID().equals(betta)).size() == 1, "exactly once");
            h.succeed();
        });
    }

    /**
     * M5: a glass block set between a 2x1x1 and a 1x1x1 tank joins them. The smaller one's tetra eggs, its breeding box with
     * guppy young (the bigger one has a box too: the second box drops as an item, the young move into the kept box), its flies,
     * its log and its mangrove (moved to its place in the joined interior) are all in the joined tank.
     */
    @GameTest(template = EMPTY, batch = BATCH, timeoutTicks = 100)
    public static void joiningTwoTanksKeepsTheSmallerOnesBreedingAndMore(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        TankBlockEntity big = CritterGameTests.tank(h, 2, 2, 4, 2, 1, 1, 2000);
        TankBlockEntity small = CritterGameTests.tank(h, 5, 2, 4, 1, 1, 1, 1000);
        UUID bigId = big.getTank().id();
        TankData s = small.getTank();
        TankData b = big.getTank();
        b.setBreedingBox(true);
        s.setBreedingBox(true);
        s.clutches().add(new Clutch(s.nextClutchId(), TankmateSpecies.NEON_TETRA, Clutch.Kind.SCATTER, s.min().getX() + 0.5, s.min().getY() + 0.1,
                s.min().getZ() + 0.5, 30, TankmateGenes.wild(TankmateSpecies.NEON_TETRA), TankmateGenes.wild(TankmateSpecies.NEON_TETRA)));
        s.clutches().add(new Clutch(s.nextClutchId(), TankmateSpecies.GUPPY, Clutch.Kind.BOX, s.min().getX() + 0.5, s.min().getY() + 0.8,
                s.min().getZ() + 0.5, 6, TankmateGenes.wild(TankmateSpecies.GUPPY), TankmateGenes.wild(TankmateSpecies.GUPPY)));
        s.setFlies(5);
        b.setFlies(3);
        s.addLog(level.getGameTime() - 10, "log.bettacraft.m76_test_small");
        b.addLog(level.getGameTime() - 20, "log.bettacraft.m76_test_big");
        s.mangroves().add(new Mangroves.Tree(7, 2, 9, 76L));
        BlockPos gap = s.min().west();
        level.setBlock(gap, ModBlocks.TANK.get().defaultBlockState(), 3);
        TankMultiblock.onTankBlockAdded(level, gap, null);
        TankBlockEntity j = TankMultiblock.getController(level, gap);
        h.assertTrue(j != null && j.getTank().memberCount() == 4, "the tanks joined: " + (j == null ? null : j.getTank()));
        TankData t = j.getTank();
        h.assertTrue(t.id().equals(bigId), "the bigger tank's id");
        h.assertTrue(t.clutches().stream().anyMatch(k -> k.species == TankmateSpecies.NEON_TETRA && k.count == 30), "the tetra eggs: " + t.clutches().size());
        h.assertTrue(t.clutches().stream().anyMatch(k -> k.kind == Clutch.Kind.BOX && k.species == TankmateSpecies.GUPPY && k.count == 6), "the guppy young in the box");
        h.assertTrue(t.clutches().stream().map(k -> k.id).distinct().count() == t.clutches().size(), "clutch ids unique");
        h.assertTrue(t.breedingBox(), "a breeding box");
        int boxes = 0;
        for (ItemEntity e : level.getEntitiesOfClass(ItemEntity.class, new AABB(gap).inflate(4))) {
            if (e.getItem().is(ModItems.BREEDING_BOX.get())) boxes += e.getItem().getCount();
        }
        h.assertTrue(boxes == 1, "the second breeding box dropped: " + boxes);
        h.assertTrue(Math.abs(t.flies() - 8) < 1e-6, "the flies add up: " + t.flies());
        h.assertTrue(t.log().stream().anyMatch(l -> l.key().equals("log.bettacraft.m76_test_small"))
                && t.log().stream().anyMatch(l -> l.key().equals("log.bettacraft.m76_test_big")), "both logs");
        int sc = t.scale();
        int dx = (s.min().getX() - t.min().getX()) * sc;
        h.assertTrue(t.mangroves().size() == 1 && t.mangroves().getFirst().x == 7 + dx && t.mangroves().getFirst().z == 9
                && t.mangroves().getFirst().y == 2, "the mangrove at its place in the joined interior");
        h.succeed();
    }

    /**
     * M6: a tank with animals packed for a trip cannot be broken; an animal that cannot come back (its mod is gone) drops as a
     * filled fish bag with its data instead of vanishing, the betta comes back exactly once, nothing stays packed.
     */
    @GameTest(template = EMPTY, batch = BATCH, timeoutTicks = 200)
    public static void packedAnimalsKeepTheTankAndAreNeverLost(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        TankBlockEntity c = CritterGameTests.tank(h, 2, 2, 2, 1, 1, 1, 1000);
        UUID betta = LiveFoodGameTests.betta(h, c, false, 76_2_6L).getUUID();
        List<Entity> out = new ArrayList<>();
        ListTag packed = TankMoves.pack(level, c.getTank(), out);
        for (Entity e : out) e.discard();
        CompoundTag ghost = new CompoundTag();
        ghost.putString("id", "bettacraft_m76_missing:ghost_fish");
        ghost.putString("CustomName", "\"Ghost\"");
        packed.add(ghost);
        c.stowed().addAll(packed);
        h.assertTrue(TankInhabitants.breakBlockedReason(level, c.getBlockPos()).isPresent(), "a tank with packed animals cannot be broken");
        BlockPos at = c.getBlockPos();
        h.succeedWhen(() -> {
            h.assertTrue(c.stowed().isEmpty(), "nothing stays packed");
            Entity e = level.getEntity(betta);
            h.assertTrue(e != null && e.isAlive() && c.getTank().contains(e.blockPosition()), "the betta is back in its tank");
            h.assertTrue(level.getEntities((Entity) null, new AABB(at).inflate(30), x -> x.getUUID().equals(betta)).size() == 1, "exactly once");
            ItemEntity bag = null;
            for (ItemEntity i : level.getEntitiesOfClass(ItemEntity.class, new AABB(at).inflate(4))) if (i.getItem().is(ModItems.FISH_BAG.get())) bag = i;
            h.assertTrue(bag != null, "the animal that cannot come back drops as a fish bag");
            CompoundTag stored = FishBagItem.storedEntity(bag.getItem());
            h.assertTrue(stored != null && "bettacraft_m76_missing:ghost_fish".equals(stored.getStringOr("id", "")), "with its data: " + stored);
        });
    }
}
