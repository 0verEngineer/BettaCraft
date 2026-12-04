package org.overengineer.bettacraft.gametest;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import org.overengineer.bettacraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtIo;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import org.overengineer.bettacraft.gametest.framework.GameTestHolder;
import org.overengineer.bettacraft.gametest.framework.PrefixGameTestTemplate;
import org.overengineer.bettacraft.BettaCraft;
import org.overengineer.bettacraft.config.Feature;
import org.overengineer.bettacraft.config.Features;
import org.overengineer.bettacraft.config.ServerConfig;
import org.overengineer.bettacraft.network.TrowelModePayload;
import org.overengineer.bettacraft.registry.ModItems;
import org.overengineer.bettacraft.tank.TankBlockEntity;
import org.overengineer.bettacraft.tank.interior.InteriorFloorBlock;
import org.overengineer.bettacraft.tank.interior.InteriorFloorBlockEntity;
import org.overengineer.bettacraft.tank.interior.InteriorRegion;
import org.overengineer.bettacraft.tank.interior.InteriorSync;
import org.overengineer.bettacraft.tank.interior.Substrate;
import org.overengineer.bettacraft.tank.interior.SubstrateCost;
import org.overengineer.bettacraft.tank.interior.trowel.SubstrateTrowel;
import org.overengineer.bettacraft.tank.interior.trowel.SubstrateTrowelMenu;
import org.overengineer.bettacraft.tank.interior.trowel.TrowelData;
import org.overengineer.bettacraft.tank.interior.trowel.TrowelMode;

/**
 * M75 (issue #1): the substrate trowel. Every mode sets its area and costs what the factor says (rounded up, the rest as credit);
 * material missing sets from the click outwards; replacing and removing give back exactly what each floor block cost (no
 * duplication over a long random run, also with floors of the old single click and free ones); a fill follows the look and stops
 * at the fill area of the config; the mixed floor follows the weights; the lock of a tank; the menu links without taking blocks;
 * the switch; the factor of the config. One test measures a 64 x 64 fill (server time, the miniature's delta, the block entity
 * data the chunk sends) and writes the numbers to the log ("[M75] fill 64x64").
 */
@GameTestHolder(BettaCraft.MOD_ID)
@PrefixGameTestTemplate(false)
public final class TrowelGameTests {
    private static final String EMPTY = "empty_32x10x32";
    private static final org.slf4j.Logger LOGGER = org.slf4j.LoggerFactory.getLogger("bettacraft/gametest");
    private static final int HALF = SubstrateCost.UNIT / 2;

    private TrowelGameTests() {}

    /** A tank of {@code sx} x 1 x {@code sz} blocks with its interior loaded, a survival player standing on its floor with a trowel. */
    private record Scene(TankBlockEntity tank, InteriorRegion region, ServerLevel in, ServerPlayer player) {
        BlockPos floor(int lx, int lz) {
            return new BlockPos(region.originX() + lx, InteriorRegion.FLOOR_Y, region.originZ() + lz);
        }

        ItemStack trowel() {
            return player.getMainHandItem();
        }

        SubstrateTrowel.Result click(int lx, int lz) {
            return SubstrateTrowel.apply(player, InteractionHand.MAIN_HAND, floor(lx, lz));
        }

        void close() {
            player.level().getServer().getPlayerList().remove(player);
        }
    }

    private static Scene scene(GameTestHelper h, int x, int z, int sx, int sz) {
        TankBlockEntity c = InteriorGameTests.tank(h, x, 1, z, sx, 1, sz, 0);
        InteriorRegion r = InteriorGameTests.region(h, c);
        ServerLevel in = InteriorGameTests.interior(h);
        for (int cx = r.originX() >> 4; cx <= (r.originX() + r.sizeX() - 1) >> 4; cx++)
            for (int cz = r.originZ() >> 4; cz <= (r.originZ() + r.sizeZ() - 1) >> 4; cz++) in.getChunk(cx, cz); // loaded like around a player
        ServerPlayer p = MockPlayers.serverPlayer(h);
        p.teleportTo(in, r.originX() + 4.5, InteriorRegion.FLOOR_Y + 1, r.originZ() + 4.5, java.util.Set.of(), 0F, 0F, false);
        p.gameMode.changeGameModeForPlayer(GameType.SURVIVAL);
        p.getInventory().clearContent();
        p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ModItems.SUBSTRATE_TROWEL.get()));
        return new Scene(c, r, in, p);
    }

    private static void link(ItemStack trowel, TrowelMode mode, Object... blockWeight) {
        List<TrowelData.Link> links = new ArrayList<>();
        for (int i = 0; i < blockWeight.length; i += 2) {
            links.add(new TrowelData.Link(BuiltInRegistries.BLOCK.getKey((Block) blockWeight[i]), (Integer) blockWeight[i + 1]));
        }
        TrowelData.of(trowel).withLinks(links, 1234).withMode(mode).store(trowel);
    }

    private static void mode(ItemStack trowel, TrowelMode mode) {
        TrowelData.of(trowel).withMode(mode).store(trowel);
    }

    private static int credit(ItemStack trowel, Block b) {
        return TrowelData.of(trowel).credit(BuiltInRegistries.BLOCK.getKey(b));
    }

    private static int count(ServerPlayer p, Item item) {
        return p.getInventory().countItem(item);
    }

    private static void give(ServerPlayer p, Item item, int n) {
        while (n > 0) {
            int k = Math.min(64, n);
            p.getInventory().add(new ItemStack(item, k));
            n -= k;
        }
    }

    /** The substrate block of a floor block, null when bare. */
    private static Block look(Scene s, int lx, int lz) {
        BlockPos pos = s.floor(lx, lz);
        BlockState st = s.in().getBlockState(pos);
        return st.getValue(InteriorFloorBlock.SUBSTRATE) && s.in().getBlockEntity(pos) instanceof InteriorFloorBlockEntity be ? be.substrate().getBlock() : null;
    }

    /** All units of a block the region's floor cost. */
    private static long floorUnits(Scene s, Block b) {
        long u = 0;
        for (int x = 0; x < s.region().sizeX(); x++)
            for (int z = 0; z < s.region().sizeZ(); z++) {
                if (s.in().getBlockEntity(s.floor(x, z)) instanceof InteriorFloorBlockEntity be && be.substrate().is(b)
                        && s.in().getBlockState(s.floor(x, z)).getValue(InteriorFloorBlock.SUBSTRATE)) u += be.costUnits();
            }
        return u;
    }

    /** Blocks of {@code b} needed for {@code floors} at {@code per} with {@code credit} units in the trowel. */
    private static int expectBlocks(int floors, int per, int credit) {
        long need = (long) floors * SubstrateCost.units(per) - credit;
        return need <= 0 ? 0 : (int) ((need + SubstrateCost.UNIT - 1) / SubstrateCost.UNIT);
    }

    // ------------------------------------------------------------------ the modes and their cost

    /** 1x1, 3x3, 5x5, 9x9 on a fresh floor: the area, the share per floor block, the blocks rounded up and the credit after each. */
    @GameTest(template = EMPTY, batch = "bettacraft_trowel")
    public static void trowelModesSetTheirSquareAndCostHalfABlockEach(GameTestHelper h) {
        Scene s = scene(h, 2, 2, 2, 2);
        try {
            give(s.player(), Items.SAND, 128);
            link(s.trowel(), TrowelMode.ONE, Blocks.SAND, 1);
            int sand = 128;
            int[][] at = {{5, 5}, {12, 5}, {22, 6}, {8, 20}};
            TrowelMode[] modes = {TrowelMode.ONE, TrowelMode.THREE, TrowelMode.FIVE, TrowelMode.NINE};
            for (int i = 0; i < modes.length; i++) {
                mode(s.trowel(), modes[i]);
                int creditBefore = credit(s.trowel(), Blocks.SAND);
                SubstrateTrowel.Result r = s.click(at[i][0], at[i][1]);
                int n = modes[i].size() * modes[i].size();
                int used = expectBlocks(n, 2, creditBefore);
                sand -= used;
                h.assertTrue(r.outcome() == SubstrateTrowel.Outcome.DONE && r.changed() == n, modes[i] + ": " + r);
                h.assertTrue(r.taken() == used && count(s.player(), Items.SAND) == sand, modes[i] + ": " + used + " sand used, " + count(s.player(), Items.SAND) + " left");
                long creditNow = (long) creditBefore + (long) used * SubstrateCost.UNIT - (long) n * HALF;
                h.assertTrue(credit(s.trowel(), Blocks.SAND) == creditNow, modes[i] + ": credit " + credit(s.trowel(), Blocks.SAND) + " != " + creditNow);
                int half = modes[i].size() / 2;
                for (int dx = -half; dx <= half; dx++)
                    for (int dz = -half; dz <= half; dz++) {
                        BlockPos p = s.floor(at[i][0] + dx, at[i][1] + dz);
                        h.assertTrue(s.in().getBlockEntity(p) instanceof InteriorFloorBlockEntity be && be.substrate().is(Blocks.SAND) && be.costPer() == 2,
                                modes[i] + ": sand at half a block at " + dx + "/" + dz);
                    }
                h.assertTrue(look(s, at[i][0] + half + 1, at[i][1]) == null, modes[i] + ": nothing beside the square");
            }
            // 1x1 then 3x3: after 1x1 half a sand is left, the 3x3 needs 4.5 -> 4 more; nothing more for the same area again
            mode(s.trowel(), TrowelMode.THREE);
            SubstrateTrowel.Result again = s.click(12, 5);
            h.assertTrue(again.outcome() == SubstrateTrowel.Outcome.NOTHING && again.taken() == 0, "the same floor again costs nothing: " + again);
            // the mode wheel (the client's packet): 3x3 -> 5x5 -> 3x3; FILL wraps to 1x1
            TrowelModePayload.apply(s.player(), new TrowelModePayload(false, 1));
            h.assertTrue(TrowelData.of(s.trowel()).trowelMode() == TrowelMode.FIVE, "wheel: next");
            TrowelModePayload.apply(s.player(), new TrowelModePayload(false, -1));
            h.assertTrue(TrowelData.of(s.trowel()).trowelMode() == TrowelMode.THREE, "wheel: back");
            mode(s.trowel(), TrowelMode.FILL);
            TrowelModePayload.apply(s.player(), new TrowelModePayload(false, 5));
            h.assertTrue(TrowelData.of(s.trowel()).trowelMode() == TrowelMode.ONE, "wheel: round");
            h.succeed();
        } finally {
            s.close();
        }
    }

    /** Creative: free (no blocks, no credit, the floor stores a cost of 0); and removing it gives nothing back. */
    @GameTest(template = EMPTY, batch = "bettacraft_trowel")
    public static void trowelIsFreeInCreative(GameTestHelper h) {
        Scene s = scene(h, 2, 2, 1, 1);
        try {
            s.player().gameMode.changeGameModeForPlayer(GameType.CREATIVE);
            link(s.trowel(), TrowelMode.FIVE, Blocks.GRAVEL, 1);
            SubstrateTrowel.Result r = s.click(8, 8);
            h.assertTrue(r.changed() == 25 && r.taken() == 0 && credit(s.trowel(), Blocks.GRAVEL) == 0, "free: " + r);
            h.assertTrue(s.in().getBlockEntity(s.floor(8, 8)) instanceof InteriorFloorBlockEntity be && be.costPer() == 0, "the floor cost nothing");
            s.player().gameMode.changeGameModeForPlayer(GameType.SURVIVAL);
            TrowelData.of(s.trowel()).withLinks(List.of(), 1).store(s.trowel());
            SubstrateTrowel.Result back = s.click(8, 8);
            h.assertTrue(back.changed() == 25 && back.given() == 0 && count(s.player(), Items.GRAVEL) == 0 && credit(s.trowel(), Blocks.GRAVEL) == 0,
                    "free floors give nothing back: " + back);
            h.succeed();
        } finally {
            s.close();
        }
    }

    // ------------------------------------------------------------------ material missing

    /** 3 sand for a 9x9: 6 floor blocks from the click outwards (the click and its nearest), the message says 6 of 81. */
    @GameTest(template = EMPTY, batch = "bettacraft_trowel")
    public static void trowelWithoutEnoughMaterialSetsFromTheClickOutwards(GameTestHelper h) {
        Scene s = scene(h, 2, 2, 2, 2);
        try {
            give(s.player(), Items.SAND, 3);
            link(s.trowel(), TrowelMode.NINE, Blocks.SAND, 1);
            SubstrateTrowel.Result r = s.click(16, 16);
            h.assertTrue(r.outcome() == SubstrateTrowel.Outcome.PARTIAL && r.changed() == 6 && r.wanted() == 81 && r.taken() == 3, "6 of 81: " + r);
            h.assertTrue(count(s.player(), Items.SAND) == 0 && credit(s.trowel(), Blocks.SAND) == 0, "all used, no credit");
            h.assertTrue(look(s, 16, 16) == Blocks.SAND && look(s, 17, 16) == Blocks.SAND && look(s, 15, 16) == Blocks.SAND
                    && look(s, 16, 17) == Blocks.SAND && look(s, 16, 15) == Blocks.SAND, "the click and its four neighbours");
            h.assertTrue(look(s, 20, 20) == null && look(s, 12, 12) == null, "the corners stay bare");
            // mixed with one block missing: the other one takes its place
            give(s.player(), Items.GRAVEL, 64);
            link(s.trowel(), TrowelMode.THREE, Blocks.SAND, 1, Blocks.GRAVEL, 1);
            SubstrateTrowel.Result m = s.click(5, 5);
            h.assertTrue(m.outcome() == SubstrateTrowel.Outcome.DONE && m.changed() == 9, "gravel stands in for the missing sand: " + m);
            for (int dx = -1; dx <= 1; dx++) for (int dz = -1; dz <= 1; dz++) h.assertTrue(look(s, 5 + dx, 5 + dz) == Blocks.GRAVEL, "gravel at " + dx + "/" + dz);
            h.succeed();
        } finally {
            s.close();
        }
    }

    // ------------------------------------------------------------------ giving back, no duplication

    /** Gravel replaced by sand gives the gravel back by the share each floor block cost; removing gives the sand back. */
    @GameTest(template = EMPTY, batch = "bettacraft_trowel")
    public static void trowelReplacingAndRemovingGiveBackWhatWasPaid(GameTestHelper h) {
        Scene s = scene(h, 2, 2, 2, 2);
        try {
            give(s.player(), Items.GRAVEL, 20);
            give(s.player(), Items.SAND, 20);
            link(s.trowel(), TrowelMode.THREE, Blocks.GRAVEL, 1);
            s.click(10, 10); // 9 gravel floors: 5 gravel, 1/2 credit
            h.assertTrue(count(s.player(), Items.GRAVEL) == 15 && credit(s.trowel(), Blocks.GRAVEL) == HALF, "5 gravel paid, half left");
            link(s.trowel(), TrowelMode.THREE, Blocks.SAND, 1);
            SubstrateTrowel.Result r = s.click(10, 10);
            h.assertTrue(r.changed() == 9 && r.given() == 5, "9 half gravel + the half credit = 5 gravel back: " + r);
            h.assertTrue(count(s.player(), Items.GRAVEL) == 20 && credit(s.trowel(), Blocks.GRAVEL) == 0, "all gravel back: " + count(s.player(), Items.GRAVEL));
            h.assertTrue(count(s.player(), Items.SAND) == 15 && credit(s.trowel(), Blocks.SAND) == HALF, "5 sand paid");
            // one floor block removed: half a sand -> with the half credit one whole sand
            TrowelData.of(s.trowel()).withLinks(List.of(), 7).withMode(TrowelMode.ONE).store(s.trowel());
            SubstrateTrowel.Result one = s.click(10, 10);
            h.assertTrue(one.changed() == 1 && one.given() == 1 && count(s.player(), Items.SAND) == 16 && credit(s.trowel(), Blocks.SAND) == 0, "one back: " + one);
            mode(s.trowel(), TrowelMode.ONE);
            SubstrateTrowel.Result next = s.click(11, 10);
            h.assertTrue(next.given() == 0 && credit(s.trowel(), Blocks.SAND) == HALF, "half a block: kept as credit, no block yet");
            mode(s.trowel(), TrowelMode.THREE);
            SubstrateTrowel.Result rest = s.click(10, 10);
            h.assertTrue(rest.changed() == 7 && count(s.player(), Items.SAND) == 20 && credit(s.trowel(), Blocks.SAND) == 0, "all sand back: " + count(s.player(), Items.SAND));
            // a floor of the old single click (a whole block) and a free one: the trowel gives back 1 and 0
            BlockPos a = s.floor(3, 3), b = s.floor(3, 4);
            Substrate.set(s.in(), a, Blocks.DIRT.defaultBlockState(), true);
            Substrate.set(s.in(), b, Blocks.DIRT.defaultBlockState(), false);
            mode(s.trowel(), TrowelMode.THREE);
            SubstrateTrowel.Result old = s.click(3, 3);
            h.assertTrue(old.changed() == 2 && count(s.player(), Items.DIRT) == 1 && credit(s.trowel(), Blocks.DIRT) == 0, "old floor: a whole dirt; free: nothing");
            // the single click on a trowel floor with the trowel in the inventory: the half goes to the trowel
            link(s.trowel(), TrowelMode.ONE, Blocks.SAND, 1);
            s.click(20, 20);
            ItemStack trowel = s.trowel().copy();
            s.player().setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
            s.player().getInventory().setItem(20, trowel); // in the main inventory, not in the hand
            int sandBefore = count(s.player(), Items.SAND);
            Substrate.use(s.player(), InteractionHand.MAIN_HAND, s.floor(20, 20));
            ItemStack kept = ItemStack.EMPTY;
            for (int i = 0; i < s.player().getInventory().getContainerSize(); i++) if (s.player().getInventory().getItem(i).is(ModItems.SUBSTRATE_TROWEL.get())) kept = s.player().getInventory().getItem(i);
            h.assertTrue(count(s.player(), Items.SAND) == sandBefore + 1 && credit(kept, Blocks.SAND) == 0, "single click: half + half credit = one sand");
            h.succeed();
        } finally {
            s.close();
        }
    }

    /**
     * No duplication: 300 random clicks (every mode, setting sand / gravel / both, removing, replacing, old single clicks with and
     * without blocks) with a fixed seed: after every click the blocks in the inventory plus the trowel's credit plus what the floor
     * cost never exceed what the player had at the start, and nothing is lost either while the trowel is held (the shares stay in
     * the credit).
     */
    @GameTest(template = EMPTY, batch = "bettacraft_trowel", timeoutTicks = 400)
    public static void trowelNeverDuplicatesBlocks(GameTestHelper h) {
        Scene s = scene(h, 2, 2, 2, 2);
        try {
            give(s.player(), Items.SAND, 200);
            give(s.player(), Items.GRAVEL, 200);
            Random rnd = new Random(75);
            Block[] kinds = {Blocks.SAND, Blocks.GRAVEL};
            for (int i = 0; i < 300; i++) {
                int op = rnd.nextInt(10);
                int x = rnd.nextInt(32), z = rnd.nextInt(32);
                TrowelMode m = TrowelMode.values()[rnd.nextInt(TrowelMode.values().length)];
                if (op < 4) link(s.trowel(), m, Blocks.SAND, 1 + rnd.nextInt(5), Blocks.GRAVEL, 1 + rnd.nextInt(5));
                else if (op < 6) link(s.trowel(), m, kinds[rnd.nextInt(2)], 1);
                else if (op < 8) TrowelData.of(s.trowel()).withLinks(List.of(), rnd.nextInt()).withMode(m).store(s.trowel());
                if (op < 8) s.click(x, z);
                else {
                    // the old single click: shift + right-click with a block from the off hand, or with an empty hand
                    ItemStack off = op == 8 ? new ItemStack(kinds[rnd.nextInt(2)].asItem()) : ItemStack.EMPTY;
                    Item it = off.getItem();
                    if (op == 8 && count(s.player(), it) == 0) continue;
                    if (op == 8) s.player().getInventory().clearOrCountMatchingItems(st -> st.is(it), false, 1, s.player().inventoryMenu.getCraftSlots());
                    s.player().setItemInHand(InteractionHand.OFF_HAND, off);
                    Substrate.use(s.player(), InteractionHand.OFF_HAND, s.floor(x, z));
                    ItemStack rest = s.player().getOffhandItem();
                    s.player().setItemInHand(InteractionHand.OFF_HAND, ItemStack.EMPTY);
                    if (!rest.isEmpty()) s.player().getInventory().add(rest);
                }
                for (Block b : kinds) {
                    long total = (long) count(s.player(), b.asItem()) * SubstrateCost.UNIT + credit(s.trowel(), b) + floorUnits(s, b);
                    if (total != 200L * SubstrateCost.UNIT) {
                        h.fail("click " + i + " (op " + op + ", " + m + "): " + b + " adds up to " + SubstrateCost.text(total) + " blocks, not 200");
                        return;
                    }
                }
            }
            h.succeed();
        } finally {
            s.close();
        }
    }

    // ------------------------------------------------------------------ fill

    /** A fill follows the floor of the same look (around a patch of gravel), and stops at the config's area (8x8 here). */
    @GameTest(template = EMPTY, batch = "bettacraft_trowel_config")
    public static void trowelFillFollowsTheLookAndStopsAtTheArea(GameTestHelper h) {
        Scene s = scene(h, 2, 2, 2, 2);
        String saved = ServerConfig.INTERIOR_TROWEL_FILL_AREA.get();
        try {
            s.player().gameMode.changeGameModeForPlayer(GameType.CREATIVE);
            // a gravel band across the floor at z 10 with a gap at x 30..31
            for (int x = 0; x < 30; x++) Substrate.set(s.in(), s.floor(x, 10), Blocks.GRAVEL.defaultBlockState(), false);
            link(s.trowel(), TrowelMode.FILL, Blocks.SAND, 1);
            ServerConfig.INTERIOR_TROWEL_FILL_AREA.set("8x8");
            SubstrateTrowel.Result small = s.click(16, 20);
            h.assertTrue(small.changed() == 64 && small.limited(), "8x8: 64 floor blocks, limited: " + small);
            h.assertTrue(look(s, 12, 16) == Blocks.SAND && look(s, 19, 23) == Blocks.SAND && look(s, 11, 20) == null && look(s, 20, 20) == null, "centred 8x8");
            ServerConfig.INTERIOR_TROWEL_FILL_AREA.set("64x64");
            SubstrateTrowel.Result all = s.click(16, 20);
            h.assertTrue(all.outcome() == SubstrateTrowel.Outcome.NOTHING, "the sand patch is already sand: " + all);
            ServerConfig.INTERIOR_TROWEL_FILL_AREA.set("not a size"); // read through the parser: 64x64
            SubstrateTrowel.Result bare = s.click(2, 2);
            int bareCount = 32 * 32 - 30 - 64;
            h.assertTrue(bare.changed() == bareCount && !bare.limited(), "every bare floor block, round the gap: " + bare.changed() + " of " + bareCount);
            h.assertTrue(look(s, 5, 10) == Blocks.GRAVEL, "the gravel band stays");
            h.succeed();
        } finally {
            ServerConfig.INTERIOR_TROWEL_FILL_AREA.set(saved);
            s.close();
        }
    }

    /**
     * M75 measurement: a 64 x 64 fill of a 4 x 1 x 4 tank's whole floor with 2048 sand: 4096 floor blocks, the server time, the
     * delta of the miniature (one, its size) and the block entity data the chunks send (estimated from one floor block's tag).
     */
    @GameTest(template = EMPTY, batch = "bettacraft_trowel_measure", timeoutTicks = 400)
    public static void trowelFill64x64IsOneDelta(GameTestHelper h) {
        Scene s = scene(h, 2, 2, 4, 4);
        try {
            give(s.player(), Items.SAND, 2048);
            link(s.trowel(), TrowelMode.FILL, Blocks.SAND, 1);
            var server = h.getLevel().getServer();
            InteriorSync.prepareFull(server, s.region().id()); // the miniature encoded: the next change goes as a delta
            int changesBefore = InteriorSync.changes(s.region().id());
            SubstrateTrowel.Result r = s.click(32, 32);
            h.assertTrue(r.changed() == 4096 && r.taken() == 2048 && count(s.player(), Items.SAND) == 0, "the whole floor for 2048 sand: " + r);
            int version = InteriorSync.version(s.region().id());
            InteriorSync.lastDeltaBytes = -1;
            InteriorSync.flush(server);
            int delta = InteriorSync.lastDeltaBytes;
            h.assertTrue(delta > 0 && InteriorSync.version(s.region().id()) == version + 1, "one delta for the fill (version " + version + " -> " + InteriorSync.version(s.region().id()) + ")");
            int tagBytes;
            try {
                var be = (InteriorFloorBlockEntity) s.in().getBlockEntity(s.floor(32, 32));
                CompoundTag tag = be.getUpdateTag(s.in().registryAccess());
                java.io.ByteArrayOutputStream out = new java.io.ByteArrayOutputStream();
                NbtIo.write(tag, new java.io.DataOutputStream(out));
                tagBytes = out.size();
            } catch (java.io.IOException e) {
                throw new RuntimeException(e);
            }
            LOGGER.info("[M75] fill 64x64: {} floor blocks in {} ms, {} sand, miniature delta {} bytes ({} block changes counted), "
                            + "block entity data to players in the interior about {} KB ({} bytes per floor block)", r.changed(),
                    String.format(java.util.Locale.ROOT, "%.1f", r.nanos() / 1e6), r.taken(), delta, InteriorSync.changes(s.region().id()) - changesBefore,
                    tagBytes * r.changed() / 1024, tagBytes);
            h.assertTrue(r.nanos() < 2_000_000_000L, "a 64x64 fill takes less than 2 s on the server: " + r.nanos() / 1e6 + " ms");
            h.succeed();
        } finally {
            s.close();
        }
    }

    // ------------------------------------------------------------------ mixed floor, rights, menu, switch, factor

    /** Sand 1 : gravel 3 over a whole 32x32 fill: about a quarter sand; clicking again changes nothing. */
    @GameTest(template = EMPTY, batch = "bettacraft_trowel")
    public static void trowelMixesByWeight(GameTestHelper h) {
        Scene s = scene(h, 2, 2, 2, 2);
        try {
            s.player().gameMode.changeGameModeForPlayer(GameType.CREATIVE);
            link(s.trowel(), TrowelMode.FILL, Blocks.SAND, 1, Blocks.GRAVEL, 3);
            SubstrateTrowel.Result r = s.click(16, 16);
            int sand = 0, gravel = 0;
            for (int x = 0; x < 32; x++)
                for (int z = 0; z < 32; z++) {
                    Block b = look(s, x, z);
                    if (b == Blocks.SAND) sand++;
                    else if (b == Blocks.GRAVEL) gravel++;
                }
            h.assertTrue(r.changed() == 1024 && sand + gravel == 1024, "the whole floor: " + r);
            double share = sand / 1024.0;
            h.assertTrue(share > 0.19 && share < 0.31, "a quarter sand: " + share);
            mode(s.trowel(), TrowelMode.NINE);
            SubstrateTrowel.Result again = s.click(16, 16);
            h.assertTrue(again.outcome() == SubstrateTrowel.Outcome.NOTHING, "painting over it again changes nothing: " + again);
            h.succeed();
        } finally {
            s.close();
        }
    }

    /** A locked tank of someone else: nothing changes. */
    @GameTest(template = EMPTY, batch = "bettacraft_trowel")
    public static void trowelRespectsTheLock(GameTestHelper h) {
        Scene s = scene(h, 2, 2, 1, 1);
        try {
            s.tank().getTank().setOwner(java.util.UUID.randomUUID());
            s.tank().getTank().setLocked(true);
            give(s.player(), Items.SAND, 64);
            link(s.trowel(), TrowelMode.FIVE, Blocks.SAND, 1);
            h.assertFalse(org.overengineer.bettacraft.tank.interior.InteriorManager.canBuild(s.player(), s.floor(8, 8)), "the test player is no operator");
            SubstrateTrowel.Result r = s.click(8, 8);
            h.assertTrue(r.outcome() == SubstrateTrowel.Outcome.LOCKED && look(s, 8, 8) == null && count(s.player(), Items.SAND) == 64, "locked: " + r);
            h.succeed();
        } finally {
            s.close();
        }
    }

    /** The menu: a block on the cursor clicked onto a slot is linked and stays on the cursor; invalid ones are refused; weights; unlink. */
    @GameTest(template = EMPTY, batch = "bettacraft_trowel")
    public static void trowelMenuLinksWithoutTakingBlocks(GameTestHelper h) {
        Scene s = scene(h, 2, 2, 1, 1);
        try {
            ServerPlayer p = s.player();
            give(p, Items.GRAVEL, 10);
            SubstrateTrowelMenu menu = new SubstrateTrowelMenu(1, p.getInventory(), InteractionHand.MAIN_HAND);
            menu.setCarried(new ItemStack(Items.SAND, 64));
            menu.clicked(0, 0, ContainerInput.PICKUP, p);
            h.assertTrue(menu.getCarried().is(Items.SAND) && menu.getCarried().getCount() == 64, "the sand stays on the cursor");
            h.assertTrue(TrowelData.of(s.trowel()).links().size() == 1 && TrowelData.of(s.trowel()).links().getFirst().block().getPath().equals("sand"), "sand linked");
            h.assertTrue(menu.linked(0).is(Items.SAND), "the slot shows sand");
            menu.setCarried(new ItemStack(Items.CHEST));
            menu.clicked(1, 0, ContainerInput.PICKUP, p);
            h.assertTrue(TrowelData.of(s.trowel()).links().size() == 1, "a chest cannot be a substrate");
            menu.setCarried(new ItemStack(Items.SAND));
            menu.clicked(1, 0, ContainerInput.PICKUP, p);
            h.assertTrue(TrowelData.of(s.trowel()).links().size() == 1, "each block once");
            menu.setCarried(ItemStack.EMPTY);
            // shift-click gravel in the inventory: linked to the next slot, the gravel stays where it is
            int idx = -1;
            for (int i = SubstrateTrowelMenu.LINKS; i < menu.slots.size(); i++) if (menu.slots.get(i).getItem().is(Items.GRAVEL)) idx = i;
            menu.quickMoveStack(p, idx);
            h.assertTrue(TrowelData.of(s.trowel()).links().size() == 2 && count(p, Items.GRAVEL) == 10, "gravel linked, still 10 in the inventory");
            menu.clickMenuButton(p, SubstrateTrowelMenu.BUTTON_WEIGHT + 4 + 3); // slot 1 +10
            menu.clickMenuButton(p, SubstrateTrowelMenu.BUTTON_WEIGHT + 4 + 1); // +1
            h.assertTrue(TrowelData.of(s.trowel()).links().get(1).weight() == 12 && menu.weight(1) == 12, "weight 1 + 10 + 1");
            for (int i = 0; i < 20; i++) menu.clickMenuButton(p, SubstrateTrowelMenu.BUTTON_WEIGHT + 3);
            h.assertTrue(TrowelData.of(s.trowel()).links().getFirst().weight() == TrowelData.MAX_WEIGHT, "at most 100");
            menu.clickMenuButton(p, SubstrateTrowelMenu.BUTTON_MODE_NEXT);
            h.assertTrue(TrowelData.of(s.trowel()).trowelMode() == TrowelMode.FIVE && menu.mode() == TrowelMode.FIVE, "the mode button");
            // the trowel's own slot cannot be taken or swapped while the menu is open
            int locked = SubstrateTrowelMenu.LINKS + 27 + p.getInventory().getSelectedSlot();
            menu.clicked(locked, 0, ContainerInput.PICKUP, p);
            h.assertTrue(p.getMainHandItem().is(ModItems.SUBSTRATE_TROWEL.get()) && menu.getCarried().isEmpty(), "the trowel stays in the hand");
            // unlink with an empty cursor: gravel moves up
            menu.clicked(0, 0, ContainerInput.PICKUP, p);
            h.assertTrue(TrowelData.of(s.trowel()).links().size() == 1 && TrowelData.of(s.trowel()).links().getFirst().block().getPath().equals("gravel")
                    && menu.linked(0).is(Items.GRAVEL) && menu.linked(1).isEmpty(), "sand unlinked");
            h.assertTrue(menu.stillValid(p), "valid with the trowel in hand");
            h.succeed();
        } finally {
            s.close();
        }
    }

    /** {@code features.interior.substrateTrowel} off: the trowel does nothing; on again it works. */
    @GameTest(template = EMPTY, batch = "bettacraft_trowel_switch")
    public static void trowelSwitchOff(GameTestHelper h) {
        Scene s = scene(h, 2, 2, 1, 1);
        boolean on = Features.own(Feature.SUBSTRATE_TROWEL);
        try {
            give(s.player(), Items.SAND, 64);
            link(s.trowel(), TrowelMode.THREE, Blocks.SAND, 1);
            Features.set(Feature.SUBSTRATE_TROWEL, false);
            SubstrateTrowel.Result off = s.click(8, 8);
            h.assertTrue(off.outcome() == SubstrateTrowel.Outcome.OFF && look(s, 8, 8) == null && count(s.player(), Items.SAND) == 64, "off: " + off);
            h.assertFalse(Features.enabled(Feature.SUBSTRATE_TROWEL), "switched off");
            Features.set(Feature.SUBSTRATE_TROWEL, true);
            SubstrateTrowel.Result again = s.click(8, 8);
            h.assertTrue(again.changed() == 9 && look(s, 8, 8) == Blocks.SAND, "on again: " + again);
        } finally {
            Features.set(Feature.SUBSTRATE_TROWEL, on);
            s.close();
        }
        h.succeed();
    }

    /** {@code interior.trowelFloorsPerBlock} 4: a 3x3 costs 3 blocks (2.25) with 3/4 left; after the factor goes back to 2 removing gives the quarters back. */
    @GameTest(template = EMPTY, batch = "bettacraft_trowel_config")
    public static void trowelFactorOfTheConfig(GameTestHelper h) {
        Scene s = scene(h, 2, 2, 1, 1);
        int saved = ServerConfig.INTERIOR_TROWEL_FLOORS_PER_BLOCK.get();
        try {
            give(s.player(), Items.SAND, 10);
            link(s.trowel(), TrowelMode.THREE, Blocks.SAND, 1);
            ServerConfig.INTERIOR_TROWEL_FLOORS_PER_BLOCK.set(4);
            SubstrateTrowel.Result r = s.click(8, 8);
            h.assertTrue(r.taken() == 3 && count(s.player(), Items.SAND) == 7 && credit(s.trowel(), Blocks.SAND) == SubstrateCost.UNIT * 3 / 4, "3 sand, 3/4 left: " + r);
            h.assertTrue(s.in().getBlockEntity(s.floor(8, 8)) instanceof InteriorFloorBlockEntity be && be.costPer() == 4, "a quarter each");
            ServerConfig.INTERIOR_TROWEL_FLOORS_PER_BLOCK.set(2);
            TrowelData.of(s.trowel()).withLinks(List.of(), 3).store(s.trowel());
            s.click(8, 8);
            h.assertTrue(count(s.player(), Items.SAND) == 10 && credit(s.trowel(), Blocks.SAND) == 0, "9 quarters + 3/4 = 3 sand back: " + count(s.player(), Items.SAND));
            h.succeed();
        } finally {
            ServerConfig.INTERIOR_TROWEL_FLOORS_PER_BLOCK.set(saved);
            s.close();
        }
    }

    /** Breaking a tank block gives the whole blocks of the trowel floor under it back (16 x 16 halves = 128 sand). */
    @GameTest(template = EMPTY, batch = "bettacraft_trowel")
    public static void trowelFloorComesBackWhenTheTankBreaks(GameTestHelper h) {
        Scene s = scene(h, 2, 2, 1, 1);
        try {
            s.player().gameMode.changeGameModeForPlayer(GameType.SURVIVAL);
            give(s.player(), Items.SAND, 128);
            link(s.trowel(), TrowelMode.FILL, Blocks.SAND, 1);
            SubstrateTrowel.Result r = s.click(8, 8);
            h.assertTrue(r.changed() == 256 && r.taken() == 128, "the whole floor: " + r);
            org.overengineer.bettacraft.tank.interior.InteriorManager.dropInteriorOfBlock(h.getLevel(), s.tank().getTank(), s.tank().getBlockPos());
            int dropped = 0;
            for (var e : h.getLevel().getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class, new net.minecraft.world.phys.AABB(s.tank().getBlockPos()).inflate(4))) {
                if (e.getItem().is(Items.SAND)) dropped += e.getItem().getCount();
            }
            h.assertTrue(dropped == 128, "128 sand dropped: " + dropped);
            h.succeed();
        } finally {
            s.close();
        }
    }

}
