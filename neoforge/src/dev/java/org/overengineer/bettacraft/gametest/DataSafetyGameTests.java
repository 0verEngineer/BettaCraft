package org.overengineer.bettacraft.gametest;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.NonNullList;
import org.overengineer.bettacraft.gametest.framework.GameTest;
import org.overengineer.bettacraft.gametest.framework.GameTestFailure;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.projectile.FishingHook;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BaseContainerBlockEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.overengineer.bettacraft.gametest.framework.GameTestHolder;
import org.overengineer.bettacraft.gametest.framework.PrefixGameTestTemplate;
import org.overengineer.bettacraft.BettaCraft;
import org.overengineer.bettacraft.aquarist.AquaristAssign;
import org.overengineer.bettacraft.aquarist.AquaristEntity;
import org.overengineer.bettacraft.big.TransportTubItem;
import org.overengineer.bettacraft.config.ServerConfig;
import org.overengineer.bettacraft.entity.tankmate.TankmateEntity;
import org.overengineer.bettacraft.equipment.CabinetBlockEntity;
import org.overengineer.bettacraft.equipment.Sump;
import org.overengineer.bettacraft.equipment.SumpMenu;
import org.overengineer.bettacraft.food.FoodMakerBlockEntity;
import org.overengineer.bettacraft.genetics.livebearer.LivebearerGenome;
import org.overengineer.bettacraft.genetics.livebearer.LivebearerStrain;
import org.overengineer.bettacraft.network.TankActionPayload;
import org.overengineer.bettacraft.plants.Mangroves;
import org.overengineer.bettacraft.plumbing.ReservoirBlockEntity;
import org.overengineer.bettacraft.registry.ModBlocks;
import org.overengineer.bettacraft.registry.ModDataComponents;
import org.overengineer.bettacraft.registry.ModItems;
import org.overengineer.bettacraft.tank.TankBlockEntity;
import org.overengineer.bettacraft.tank.TankData;
import org.overengineer.bettacraft.tank.interior.InteriorManager;
import org.overengineer.bettacraft.tank.interior.InteriorPreparation;
import org.overengineer.bettacraft.tank.interior.InteriorRegion;
import org.overengineer.bettacraft.tank.interior.InteriorSync;
import org.overengineer.bettacraft.tank.menu.TankActions;
import org.overengineer.bettacraft.tank.menu.TankMenu;
import org.overengineer.bettacraft.tankmates.Clutch;
import org.overengineer.bettacraft.tankmates.TankmateBreeding;
import org.overengineer.bettacraft.tankmates.TankmateGenes;
import org.overengineer.bettacraft.tankmates.TankmateItems;
import org.overengineer.bettacraft.tankmates.TankmateSpecies;

/**
 * M76 (review package 1, data and storage): the dupes, losses and leaks of the review, each with the way it went wrong. The sump's
 * Chaetomorpha by shift-click (both ways, sum kept), a shift-click merge into a machine marks it changed, Fabric's transfer API
 * (two lookups in one transaction share their ledger, no wrapper cache), the steel leader only on a real bite, the ticket
 * renewal of the interior preparation and of the miniature encoding, the sex of the breeding box's young matching their genome,
 * the aquarist's chest only where the player may open it himself, spectators changing nothing in the tank menu, a split tank
 * sharing its plankton and mangroves, and a full creative inventory keeping the eggs from the net.
 */
@GameTestHolder(BettaCraft.MOD_ID)
@PrefixGameTestTemplate(false)
public final class DataSafetyGameTests {
    private static final String EMPTY = "empty_32x10x32";

    private DataSafetyGameTests() {}

    private static void check(boolean ok, String what) {
        if (!ok) throw new GameTestFailure(what);
    }

    private static int count(ServerPlayer p, net.minecraft.world.item.Item item) {
        int n = 0;
        for (ItemStack s : p.getInventory().getNonEquipmentItems()) if (s.is(item)) n += s.getCount();
        return n;
    }

    // ------------------------------------------------------------------ H1: the sump menu

    /** Shift-clicks between the Chaetomorpha chamber and an almost full inventory move items, never make or lose them. */
    @GameTest(template = EMPTY, timeoutTicks = 100)
    public static void sumpShiftClickNeitherDuplicatesNorLosesChaetomorpha(GameTestHelper h) {
        SumpGameTests.tankWithCabinet(h, 2, 2, 0F);
        CabinetBlockEntity cab = SumpGameTests.cabinet(h, 2, 2);
        ItemStack[] ch = new ItemStack[Sump.CHAMBERS];
        java.util.Arrays.fill(ch, ItemStack.EMPTY);
        ch[Sump.ALGAE] = new ItemStack(ModItems.CHAETOMORPHA.get(), Sump.MAX_ALGAE);
        SumpGameTests.putSump(cab, ch);
        ServerPlayer sp = MockPlayers.serverPlayer(h);
        try {
            var inv = sp.getInventory();
            for (int i = 0; i < 36; i++) inv.setItem(i, new ItemStack(Blocks.STONE, 64));
            inv.setItem(0, new ItemStack(ModItems.CHAETOMORPHA.get(), 60)); // room for 4
            SumpMenu menu = new SumpMenu(77, inv, cab);
            int hotbar0 = SumpMenu.PLAYER0 + 27;
            int before = Sump.MAX_ALGAE + 60;
            // (a) chamber -> player: 4 fit, 12 stay in the chamber
            menu.quickMoveStack(sp, Sump.ALGAE);
            int chamber = Sump.read(cab.sumpItem()).get(Sump.ALGAE).getCount();
            check(count(sp, ModItems.CHAETOMORPHA.get()) == 64 && chamber == 12,
                    "4 out, 12 stay: player " + count(sp, ModItems.CHAETOMORPHA.get()) + ", chamber " + chamber);
            check(count(sp, ModItems.CHAETOMORPHA.get()) + chamber == before, "the sum is kept (out)");
            // (b) player -> chamber on top of its stack: 4 go in, the chamber is full again
            menu.quickMoveStack(sp, hotbar0);
            chamber = Sump.read(cab.sumpItem()).get(Sump.ALGAE).getCount();
            check(chamber == Sump.MAX_ALGAE && count(sp, ModItems.CHAETOMORPHA.get()) == 60,
                    "4 back in: player " + count(sp, ModItems.CHAETOMORPHA.get()) + ", chamber " + chamber);
            check(count(sp, ModItems.CHAETOMORPHA.get()) + chamber == before, "the sum is kept (in)");
            // the menu sees what the item holds after a change from elsewhere (the algae grew)
            NonNullList<ItemStack> list = Sump.read(cab.sumpItem());
            list.set(Sump.ALGAE, new ItemStack(ModItems.CHAETOMORPHA.get(), 5));
            ItemStack sump = cab.sumpItem().copy();
            Sump.write(sump, list);
            cab.setSumpItem(sump);
            check(menu.getSlot(Sump.ALGAE).getItem().getCount() == 5, "the chamber shows the new count: " + menu.getSlot(Sump.ALGAE).getItem().getCount());
            h.succeed();
        } finally {
            sp.discard();
        }
    }

    // ------------------------------------------------------------------ M16: machines by shift-click

    /** A shift-click that merges into a machine's stack marks the machine changed (its chunk is saved with the new count). */
    @GameTest(template = EMPTY, timeoutTicks = 100)
    public static void shiftClickMergeIntoAMachineMarksItChanged(GameTestHelper h) {
        FoodMakerBlockEntity maker = FoodMakerGameTests.maker(h, new BlockPos(4, 1, 4));
        maker.items().setStackInSlot(0, new ItemStack(Items.WHEAT, 10));
        ServerPlayer sp = MockPlayers.serverPlayer(h);
        try {
            sp.getInventory().setItem(0, new ItemStack(Items.WHEAT, 20));
            var menu = maker.createMenu(78, sp.getInventory(), sp);
            check(menu != null, "the food maker's menu");
            var chunk = h.getLevel().getChunkAt(maker.getBlockPos());
            chunk.tryMarkSaved();
            int hotbar0 = FoodMakerBlockEntity.SLOTS + 27;
            menu.quickMoveStack(sp, hotbar0);
            check(maker.items().getStackInSlot(0).getCount() == 30, "merged into the input: " + maker.items().getStackInSlot(0));
            check(chunk.isUnsaved(), "the merge marked the food maker changed (its chunk is saved)");
            h.succeed();
        } finally {
            sp.discard();
        }
    }

    // ------------------------------------------------------------------ H2, U2: Fabric's transfer API

    /** Fabric: two lookups of one side in one transaction share their ledger; ten thousand lookups leave nothing behind. */
    @GameTest(template = EMPTY, timeoutTicks = 200)
    public static void transferLookupsShareTheirLedgerAndLeaveNothingBehind(GameTestHelper h) {
        BlockPos res = new BlockPos(2, 1, 2), food = new BlockPos(5, 1, 2);
        h.setBlock(res, ModBlocks.RESERVOIR.get().defaultBlockState());
        FoodMakerBlockEntity maker = FoodMakerGameTests.maker(h, food);
        ReservoirBlockEntity r = h.getBlockEntity(res, ReservoirBlockEntity.class);
        r.water().fill(new org.overengineer.bettacraft.platform.fluid.FluidStack(net.minecraft.world.level.material.Fluids.WATER, 1000),
                org.overengineer.bettacraft.platform.fluid.IFluidHandler.FluidAction.EXECUTE);
        check(r.water().amount() == 1000, "1000 mB in the reservoir: " + r.water().amount());
        maker.items().setStackInSlot(FoodMakerBlockEntity.OUTPUT, new ItemStack(Items.BREAD, 10));
        String err = LoaderHooks.get().transferChecks(h.getLevel(), h.absolutePos(res), h.absolutePos(food));
        check(err == null, String.valueOf(err));
        h.succeed();
    }

    // ------------------------------------------------------------------ H4: the steel leader

    private static void biome(ServerLevel level, BlockPos at, String biome) {
        for (int x = at.getX() - 4; x <= at.getX() + 4; x += 4) for (int z = at.getZ() - 4; z <= at.getZ() + 4; z += 4) level.getChunk(x >> 4, z >> 4);
        var src = level.getServer().createCommandSourceStack().withSuppressedOutput().withLevel(level);
        level.getServer().getCommands().performPrefixedCommand(src, "fillbiome " + (at.getX() - 4) + " " + (at.getY() - 3) + " " + (at.getZ() - 4) + " "
                + (at.getX() + 4) + " " + (at.getY() + 4) + " " + (at.getZ() + 4) + " " + biome);
    }

    private static int filledTubs(ServerPlayer p) {
        int n = 0;
        for (ItemStack s : p.getInventory().getNonEquipmentItems()) if (s.getItem() instanceof TransportTubItem && TransportTubItem.isFilled(s)) n++;
        return n;
    }

    private static void nibble(FishingHook hook, int ticks) {
        try {
            var f = FishingHook.class.getDeclaredField("nibble");
            f.setAccessible(true);
            f.setInt(hook, ticks);
        } catch (ReflectiveOperationException e) {
            throw new GameTestFailure("cannot set the bite: " + e);
        }
    }

    /**
     * Reeling in without a bite hooks no big animal (Fabric fired the catch on every reel-in); with a bite and the chance at 1 it
     * does (on both loaders the event of a real catch).
     */
    @GameTest(template = EMPTY, batch = "bettacraft_m76_fishing", timeoutTicks = 100)
    public static void steelLeaderNeedsARealBite(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        BlockPos water = new BlockPos(6, 1, 6);
        for (int x = 4; x <= 8; x++) for (int z = 4; z <= 8; z++) h.setBlock(new BlockPos(x, 1, z), Blocks.WATER);
        biome(level, h.absolutePos(water), "minecraft:warm_ocean");
        double chance = ServerConfig.BIG_LEADER_CHANCE.get();
        ServerPlayer sp = MockPlayers.serverPlayer(h, true);
        try {
            ServerConfig.BIG_LEADER_CHANCE.set(1.0);
            Vec3 stand = h.absoluteVec(new Vec3(2.5, 1, 6.5));
            sp.teleportTo(level, stand.x, stand.y, stand.z, java.util.Set.of(), 0, 0, true);
            ItemStack rod = new ItemStack(Items.FISHING_ROD);
            sp.setItemInHand(InteractionHand.MAIN_HAND, rod);
            sp.setItemInHand(InteractionHand.OFF_HAND, new ItemStack(ModItems.STEEL_LEADER.get()));
            sp.getInventory().setItem(5, new ItemStack(ModItems.TRANSPORT_TUB.get()));
            Vec3 at = h.absoluteVec(new Vec3(6.5, 1.5, 6.5));
            // no bite: reeled in, nothing hooked
            FishingHook hook = new FishingHook(sp, level, 0, 0);
            hook.setPos(at);
            nibble(hook, 0);
            hook.retrieve(rod);
            check(filledTubs(sp) == 0, "no bite, no big animal");
            // a bite: the catch is a big animal of the warm ocean
            hook = new FishingHook(sp, level, 0, 0);
            hook.setPos(at);
            nibble(hook, 20);
            hook.retrieve(rod);
            var w = org.overengineer.bettacraft.critters.NetCatching.water(level, BlockPos.containing(at));
            check(filledTubs(sp) == 1, "a bite with the leader and chance 1: a big animal in the tub (water " + w
                    + ", " + org.overengineer.bettacraft.world.Wildlife.bigTable(w).size() + " big species, hook removed " + hook.isRemoved() + ")");
            h.succeed();
        } finally {
            ServerConfig.BIG_LEADER_CHANCE.set(chance);
            sp.discard();
        }
    }

    // ------------------------------------------------------------------ M1, M2: interior tickets

    /**
     * A preparation that takes longer than the ticket lifespan (300 ticks) renews its window every 100 ticks, its chunks stay
     * loaded, and it finishes once it may write again (the renewal never ran: an int overflow).
     */
    @GameTest(template = EMPTY, batch = "bettacraft_m76_interior", timeoutTicks = 1200)
    public static void interiorPreparationRenewsItsTickets(GameTestHelper h) {
        MinecraftServer server = h.getLevel().getServer();
        ServerLevel in = InteriorGameTests.interior(h);
        TankBlockEntity c = InteriorGameTests.tank(h, 2, 1, 2, 2, 1, 2, 0);
        InteriorRegion r = InteriorManager.regionFor(h.getLevel(), c);
        check(!r.built(), "a new region");
        InteriorPreparation.holdWritesForTests = true;
        InteriorPreparation.prepare(server, r, null);
        h.startSequence().thenIdle(450).thenExecute(() -> {
            int refreshes;
            boolean loaded;
            try {
                refreshes = InteriorPreparation.refreshes(r.id());
                loaded = in.getChunkSource().getChunkNow(r.originX() >> 4, r.originZ() >> 4) != null;
            } finally {
                InteriorPreparation.holdWritesForTests = false;
            }
            check(refreshes >= 3, "the window was renewed: " + refreshes);
            check(loaded, "its first chunk is still loaded after 450 ticks");
        }).thenWaitUntil(() -> check(r.built() && !InteriorPreparation.isPreparing(r.id()), "the region is built"))
                .thenExecute(() -> InteriorManager.freeRegion(h.getLevel(), c.getTank())).thenSucceed();
    }

    /**
     * A miniature job that waits longer than its tickets live (another region held the time budget) keeps its chunks: the
     * tickets are renewed, and the job finishes when it may go on (dead tickets used to block it and the window for good).
     */
    @GameTest(template = EMPTY, batch = "bettacraft_m76_interior", timeoutTicks = 1500)
    public static void miniatureEncodingRenewsItsTickets(GameTestHelper h) {
        MinecraftServer server = h.getLevel().getServer();
        ServerLevel in = InteriorGameTests.interior(h);
        TankBlockEntity c = InteriorGameTests.tank(h, 2, 1, 2, 2, 1, 2, 0);
        InteriorRegion r = InteriorGameTests.region(h, c);
        InteriorSync.prepareFull(server, r.id());
        int blocks = InteriorSync.syncedBlocks(r.id());
        List<ChunkPos> columns = new ArrayList<>();
        for (int cx = r.originX() >> 4; cx <= (r.originX() + r.sizeX() - 1) >> 4; cx++)
            for (int cz = r.originZ() >> 4; cz <= (r.originZ() + r.sizeZ() - 1) >> 4; cz++) columns.add(new ChunkPos(cx, cz));
        int[] renewals = new int[1];
        h.startSequence()
                // the region's chunks unload first (the build's tickets run out), so the job has to ticket them
                .thenWaitUntil(() -> {
                    for (ChunkPos cp : columns) check(in.getChunkSource().getChunkNow(cp.x(), cp.z()) == null, "chunk " + cp + " still loaded");
                })
                .thenExecute(() -> {
                    InteriorSync.forgetForTest(r.id());
                    InteriorSync.holdJobsForTests = true;
                    InteriorSync.backgroundForTests(true);
                    try {
                        InteriorSync.request(server, r.id());
                    } finally {
                        InteriorSync.backgroundForTests(false);
                    }
                    renewals[0] = InteriorSync.ticketRenewals;
                    check(InteriorSync.encoding(r.id()), "a background job");
                })
                .thenIdle(260)
                .thenExecute(() -> {
                    int unloaded = 0;
                    try {
                        for (ChunkPos cp : columns) if (in.getChunkSource().getChunkNow(cp.x(), cp.z()) == null) unloaded++;
                    } finally {
                        InteriorSync.holdJobsForTests = false;
                    }
                    check(InteriorSync.ticketRenewals > renewals[0], "the tickets were renewed: " + (InteriorSync.ticketRenewals - renewals[0]));
                    check(unloaded == 0, unloaded + " of " + columns.size() + " columns unloaded while the job waited 260 ticks");
                })
                .thenWaitUntil(() -> check(!InteriorSync.encoding(r.id()) && InteriorSync.encoded(r.id()), "encoded after the wait"))
                .thenExecute(() -> check(InteriorSync.syncedBlocks(r.id()) == blocks, "the same blocks: " + InteriorSync.syncedBlocks(r.id()) + " / " + blocks))
                .thenSucceed();
    }

    // ------------------------------------------------------------------ M7: the breeding box

    /** The young of the breeding box have the sex their genome was made for (the X and Y of the guppies). */
    @GameTest(template = EMPTY, timeoutTicks = 100)
    public static void breedingBoxYoungMatchTheirGenome(GameTestHelper h) {
        TankBlockEntity c = CritterGameTests.tank(h, 2, 2, 2, 4, 2, 3, 24000);
        c.getTank().setWaterTemp(25F);
        c.getTank().setTargetTemp(25F);
        c.getTank().setWaterQuality(1F);
        TankData t = c.getTank();
        t.setBreedingBox(true);
        TankmateGenes base = TankmateGenes.strain(TankmateSpecies.GUPPY, LivebearerStrain.RED_COBRA);
        // mother: two tuxedo X; father: a moscow X and the cobra Y; a daughter gets his X, a son his Y and her X twice
        TankmateGenes mother = new TankmateGenes(base.a(), base.b(), base.lb().toBuilder().x("tuxedo").y("none").build());
        TankmateGenes father = new TankmateGenes(base.a(), base.b(), base.lb().toBuilder().x("moscow").y("cobra").build());
        BlockPos mn = t.min();
        Clutch k = new Clutch(t.nextClutchId(), TankmateSpecies.GUPPY, Clutch.Kind.BOX, mn.getX() + 1.0, mn.getY() + 1.2, mn.getZ() + 1.0, 16, mother, father);
        t.clutches().add(k);
        ServerPlayer sp = MockPlayers.serverPlayer(h);
        try {
            TankmateItems.removeBox(h.getLevel(), c, sp);
            int young = 0, wrong = 0, sons = 0;
            StringBuilder bad = new StringBuilder();
            for (TankmateEntity e : TankmateBreeding.tankmates(h.getLevel(), t)) {
                if (e.species() != TankmateSpecies.GUPPY) continue;
                young++;
                LivebearerGenome g = e.genes().lb();
                boolean ok = e.isFemale() ? "moscow".equals(g.xb) && "none".equals(g.y) : "cobra".equals(g.y) && "tuxedo".equals(g.xb);
                if (!e.isFemale()) sons++;
                if (!ok) {
                    wrong++;
                    bad.append(e.isFemale() ? " female " : " male ").append(g.xa).append('/').append(g.xb).append('/').append(g.y);
                }
            }
            check(young >= 8, "the young swim free: " + young);
            check(sons > 0 && sons < young, "sons and daughters: " + sons + " of " + young);
            check(wrong == 0, wrong + " of " + young + " young carry the genome of the other sex:" + bad);
            h.succeed();
        } finally {
            sp.discard();
        }
    }

    // ------------------------------------------------------------------ M10: the aquarist's chest

    /** A locked chest and a chest a protection mod keeps from the player cannot become the aquarist's chest. */
    @GameTest(template = EMPTY, batch = "bettacraft_m66_assign", timeoutTicks = 200)
    public static void aquaristChestOnlyWhereThePlayerMayOpenIt(GameTestHelper h) {
        HiredAquaristGameTests.floor(h);
        HiredAquaristGameTests.home(h);
        ServerPlayer sp = HiredAquaristGameTests.player(h);
        ServerLevel level = h.getLevel();
        LoaderHooks.get().installProtection();
        BlockPos locked = new BlockPos(8, 1, 12), guarded = new BlockPos(9, 1, 12), free = new BlockPos(10, 1, 12);
        try {
            AquaristEntity npc = HiredAquaristGameTests.npc(h, sp);
            h.setBlock(locked, Blocks.CHEST);
            h.setBlock(guarded, Blocks.BARREL);
            h.setBlock(free, Blocks.BARREL);
            BaseContainerBlockEntity be = h.getBlockEntity(locked, BaseContainerBlockEntity.class);
            CompoundTag tag = be.saveWithoutMetadata(level.registryAccess());
            // 26.x: the lock is an item predicate ("lock"); the player holds nothing, so a diamond key keeps him out
            tag.put(net.minecraft.world.LockCode.TAG_LOCK, net.minecraft.world.LockCode.CODEC.encodeStart(level.registryAccess().createSerializationContext(net.minecraft.nbt.NbtOps.INSTANCE),
                    new net.minecraft.world.LockCode(net.minecraft.advancements.predicates.ItemPredicate.Builder.item()
                            .of(level.registryAccess().lookupOrThrow(net.minecraft.core.registries.Registries.ITEM), Items.DIAMOND).build())).getOrThrow());
            be.loadWithComponents(org.overengineer.bettacraft.util.NbtCompat.input(level.registryAccess(), tag));
            check(!be.canOpen(sp), "the chest is locked");
            LoaderHooks.PROTECTED.add(h.absolutePos(guarded));
            check(AquaristAssign.assign(level, sp, npc, h.absolutePos(locked), AquaristAssign.Kind.CHEST) != null, "a locked chest is refused");
            check(AquaristAssign.assign(level, sp, npc, h.absolutePos(guarded), AquaristAssign.Kind.CHEST) != null, "a protected barrel is refused");
            check(npc.chest() == null, "nothing assigned");
            check(AquaristAssign.assign(level, sp, npc, h.absolutePos(free), AquaristAssign.Kind.CHEST) == null, "a free barrel is his");
            check(h.absolutePos(free).equals(npc.chest()), "the free barrel is his chest");
            h.succeed();
        } finally {
            LoaderHooks.PROTECTED.remove(h.absolutePos(guarded));
            HiredAquaristGameTests.cleanup(h, sp.getUUID());
        }
    }

    // ------------------------------------------------------------------ N1: spectators

    /** A spectator with the tank menu open changes nothing; the same action of a survival player does. */
    @GameTest(template = EMPTY, timeoutTicks = 100)
    public static void spectatorsChangeNothingInTheTankMenu(GameTestHelper h) {
        TankBlockEntity c = CritterGameTests.tank(h, 2, 1, 2, 2, 2, 2, 8000);
        ServerPlayer sp = MockPlayers.serverPlayer(h, true);
        try {
            Vec3 at = h.absoluteVec(new Vec3(1.5, 1, 1.5));
            sp.teleportTo(h.getLevel(), at.x, at.y, at.z, java.util.Set.of(), 0, 0, true);
            TankMenu menu = new TankMenu(1234, sp.getInventory(), c);
            sp.containerMenu = menu;
            String before = c.getTank().name();
            sp.setGameMode(GameType.SPECTATOR);
            check(sp.isSpectator(), "the player is a spectator now");
            TankActions.handle(sp, new TankActionPayload(menu.containerId, TankActions.SET_NAME, 0, "Spy", Optional.empty()));
            check(java.util.Objects.equals(c.getTank().name(), before), "a spectator renamed the tank: " + c.getTank().name());
            sp.setGameMode(GameType.SURVIVAL);
            sp.containerMenu = menu;
            TankActions.handle(sp, new TankActionPayload(menu.containerId, TankActions.SET_NAME, 0, "Mine", Optional.empty()));
            check("Mine".equals(c.getTank().name()), "a survival player renames it: " + c.getTank().name());
            h.succeed();
        } finally {
            sp.discard();
        }
    }

    // ------------------------------------------------------------------ N2: splitting a tank

    /** The parts of a split tank share its plankton, food and flies by size; each mangrove goes to the part that holds its root. */
    @GameTest(template = EMPTY, timeoutTicks = 100)
    public static void splitTankSharesItsPlanktonAndMangroves(GameTestHelper h) {
        BlockPos o0 = h.absolutePos(new BlockPos(2, 1, 2));
        List<BlockPos> all = new ArrayList<>(), left = new ArrayList<>(), right = new ArrayList<>();
        for (int x = 0; x < 4; x++) all.add(o0.offset(x, 0, 0));
        left.add(o0);
        left.add(o0.offset(1, 0, 0));
        right.add(o0.offset(3, 0, 0));
        TankData old = TankData.create(all, 16);
        old.setCopepods(40);
        old.setRotifers(20);
        old.setPhytoplankton(8);
        old.setNauplii(4);
        old.setTadpoleFood(12);
        old.setFlies(32);
        old.mangroves().add(new Mangroves.Tree(8, 1, 8, 1L));
        old.mangroves().add(new Mangroves.Tree(3 * 16 + 8, 1, 8, 2L));
        TankData a = TankData.create(left, 16), b = TankData.create(right, 16);
        a.copySettingsFrom(old);
        b.copySettingsFrom(old);
        check(Math.abs(a.copepods() - 20) < 1e-6 && Math.abs(b.copepods() - 10) < 1e-6, "copepods by size: " + a.copepods() + " / " + b.copepods());
        check(Math.abs(a.rotifers() + b.rotifers() - 15) < 1e-6 && Math.abs(a.phytoplankton() + b.phytoplankton() - 6) < 1e-6
                && Math.abs(a.nauplii() + b.nauplii() - 3) < 1e-6, "the rest of the plankton by size (one block was the broken one)");
        check(Math.abs(a.tadpoleFood() - 6) < 1e-6 && Math.abs(a.flies() - 16) < 1e-6 && Math.abs(b.flies() - 8) < 1e-6,
                "tadpole food and flies by size: " + a.tadpoleFood() + ", " + a.flies() + " / " + b.flies());
        check(a.mangroves().size() == 1 && a.mangroves().getFirst().seed == 1L && a.mangroves().getFirst().x == 8, "the left part keeps its mangrove");
        check(b.mangroves().size() == 1 && b.mangroves().getFirst().seed == 2L && b.mangroves().getFirst().x == 8,
                "the right part keeps its own, moved into its interior: " + (b.mangroves().isEmpty() ? "none" : b.mangroves().getFirst().x));
        h.succeed();
    }

    // ------------------------------------------------------------------ N3: full creative inventory

    /** Eggs taken out with the net into a full creative inventory are dropped, not deleted. */
    @GameTest(template = EMPTY, timeoutTicks = 100)
    public static void netIntoAFullCreativeInventoryDropsTheEggs(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        TankBlockEntity a = CritterGameTests.tank(h, 2, 2, 2, 2, 2, 2, 8000);
        TankData t = a.getTank();
        BlockPos mn = t.min();
        Clutch k = new Clutch(t.nextClutchId(), TankmateSpecies.PANDA_CORY, Clutch.Kind.GLASS, mn.getX() + 1.0, mn.getY() + 0.4, mn.getZ() + 1.0 / 16 + 0.004,
                16, TankmateGenes.wild(TankmateSpecies.PANDA_CORY), TankmateGenes.wild(TankmateSpecies.PANDA_CORY));
        t.clutches().add(k);
        ServerPlayer sp = MockPlayers.serverPlayer(h);
        try {
            sp.setGameMode(GameType.CREATIVE);
            var inv = sp.getInventory();
            for (int i = 0; i < 36; i++) inv.setItem(i, new ItemStack(Blocks.STONE, 64));
            inv.setItem(0, new ItemStack(ModItems.FISH_BAG.get()));
            check(TankmateItems.net(level, a, sp, k) != null && t.clutches().isEmpty(), "taken out");
            boolean inInventory = false;
            for (ItemStack s : inv.getNonEquipmentItems()) inInventory |= s.has(ModDataComponents.TANKMATE_CLUTCH.get());
            List<ItemEntity> dropped = level.getEntitiesOfClass(ItemEntity.class, new AABB(sp.blockPosition()).inflate(4),
                    e -> e.getItem().has(ModDataComponents.TANKMATE_CLUTCH.get()));
            check(inInventory || !dropped.isEmpty(), "the bag with the eggs is in the inventory or dropped, not deleted");
            h.succeed();
        } finally {
            sp.discard();
        }
    }
}
