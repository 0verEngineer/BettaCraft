package org.overengineer.bettacraft.gametest;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import org.overengineer.bettacraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import org.overengineer.bettacraft.gametest.framework.GameTestHolder;
import org.overengineer.bettacraft.gametest.framework.PrefixGameTestTemplate;
import org.overengineer.bettacraft.BettaCraft;
import org.overengineer.bettacraft.compat.info.InfoData;
import org.overengineer.bettacraft.compat.info.InfoLines;
import org.overengineer.bettacraft.equipment.CabinetBlock;
import org.overengineer.bettacraft.equipment.CabinetBlockEntity;
import org.overengineer.bettacraft.equipment.CabinetGroup;
import org.overengineer.bettacraft.equipment.CabinetMenu;
import org.overengineer.bettacraft.equipment.ExternalFilterBlockEntity;
import org.overengineer.bettacraft.equipment.FilterFlow;
import org.overengineer.bettacraft.equipment.OutletSide;
import org.overengineer.bettacraft.registry.ModBlocks;
import org.overengineer.bettacraft.registry.ModItems;
import org.overengineer.bettacraft.tank.TankBlockEntity;
import org.overengineer.bettacraft.tank.TankCurrents;
import org.overengineer.bettacraft.tank.TankEquipment;

/**
 * M79.5: every cabinet under a tank is one group, whatever its shape. An L of cabinets with normal blocks between them is one
 * group, a cabinet beside the tank stays alone, two tanks are two groups even when their cabinets touch; the overlay shows the
 * group. The intake sponge fitted like a player does it (the real click through {@code ServerPlayerGameMode.useItemOn}): on a
 * free-standing external filter and on any cabinet of the group (the next filter without one), without opening the menu; a
 * heater on a cabinet goes into a free heater slot of the group (M79.6: while the group has places, 2 per external filter in its
 * cabinets; none left: refused with a message, the menu opens). The group menu shows every
 * cabinet, scrolls, puts slot clicks and shift-clicks into the right cabinet, sets the outlet side of each filter on its own, works
 * for two players at once and closes when a cabinet is broken, which drops only that cabinet's content. The group strip shows the
 * air pumps, sumps and heaters of every cabinet (paged), shift-clicks fill its first free slot, heaters in a cabinet without a
 * filter heat the tank while the group has the places for them, and the heaters an older cabinet kept in its filter item move
 * into its own slots. M79.6: a filter taken out leaves surplus heaters in the cabinet's storage (a full storage drops them),
 * heaters of an older world beyond the places leave their slots at the next care step and never heat.
 */
@GameTestHolder(BettaCraft.MOD_ID)
@PrefixGameTestTemplate(false)
public final class CabinetGroupGameTests {
    private static final String EMPTY = "empty_32x10x32";

    private CabinetGroupGameTests() {}

    /**
     * A 4 x 2 x 3 tank with its min corner at (x, 2, z) on an L of five cabinets: three along the front (z) facing north, two
     * down the west side facing west; stone under the rest. Returns the cabinets in group order.
     */
    private static List<CabinetBlockEntity> lTank(GameTestHelper h, int x, int z, TankBlockEntity[] tankOut) {
        List<BlockPos> cabs = List.of(new BlockPos(x, 1, z), new BlockPos(x + 1, 1, z), new BlockPos(x + 2, 1, z), new BlockPos(x, 1, z + 1), new BlockPos(x, 1, z + 2));
        for (int a = 0; a < 4; a++)
            for (int c = 0; c < 3; c++) {
                BlockPos p = new BlockPos(x + a, 1, z + c);
                if (cabs.contains(p)) h.setBlock(p, cabinet(c == 0 ? Direction.NORTH : Direction.WEST));
                else h.setBlock(p, Blocks.STONE.defaultBlockState());
            }
        shapes(h, cabs);
        TankBlockEntity t = SeahorseGameTests.tank(h, x, 2, z, 4, 2, 3, 24000, 0F, 25F);
        TankEquipment.invalidate(t);
        tankOut[0] = t;
        List<CabinetBlockEntity> out = new ArrayList<>();
        for (BlockPos p : cabs) out.add(h.getBlockEntity(p, CabinetBlockEntity.class));
        return out;
    }

    private static net.minecraft.world.level.block.state.BlockState cabinet(Direction facing) {
        return ModBlocks.CABINET.get().defaultBlockState().setValue(CabinetBlock.FACING, facing);
    }

    private static void shapes(GameTestHelper h, List<BlockPos> rel) {
        for (BlockPos p : rel) {
            BlockPos a = h.absolutePos(p);
            h.getLevel().setBlockAndUpdate(a, Block.updateFromNeighbourShapes(h.getLevel().getBlockState(a), h.getLevel(), a));
        }
    }

    private static ItemStack filter() {
        return new ItemStack(ModItems.EXTERNAL_FILTER.get());
    }

    private static List<BlockPos> positions(List<CabinetBlockEntity> l) {
        return l.stream().map(CabinetBlockEntity::getBlockPos).toList();
    }

    /** A survival player (a plain ServerPlayer) standing next to {@code near}. */
    private static ServerPlayer player(GameTestHelper h, BlockPos near) {
        ServerPlayer sp = MockPlayers.serverPlayer(h, true);
        sp.setGameMode(net.minecraft.world.level.GameType.SURVIVAL); // the test server's default is creative (it would keep the items)
        BlockPos a = h.absolutePos(near);
        sp.teleportTo(a.getX() + 0.5, a.getY(), a.getZ() - 1.5);
        return sp;
    }

    /** A right-click of {@code sp} with what it holds on the top of the block at {@code abs}, as the game sends it. */
    private static void click(ServerPlayer sp, BlockPos abs) {
        sp.gameMode.useItemOn(sp, sp.level(), sp.getMainHandItem(), InteractionHand.MAIN_HAND,
                new BlockHitResult(Vec3.atCenterOf(abs).add(0, 0.5, 0), Direction.UP, abs, false));
    }

    // ------------------------------------------------------------------ the group

    @GameTest(template = EMPTY, batch = "bettacraft_cabgroup", timeoutTicks = 100)
    public static void lShapeOfCabinetsIsOneGroup(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        TankBlockEntity[] tk = new TankBlockEntity[1];
        List<CabinetBlockEntity> cabs = lTank(h, 4, 4, tk);
        // a cabinet beside the tank, joined to the front row (same facing): under no tank, so alone
        h.setBlock(new BlockPos(3, 1, 4), cabinet(Direction.NORTH));
        shapes(h, List.of(new BlockPos(3, 1, 4), new BlockPos(4, 1, 4)));
        CabinetBlockEntity beside = h.getBlockEntity(new BlockPos(3, 1, 4), CabinetBlockEntity.class);
        h.assertTrue(h.getBlockState(new BlockPos(3, 1, 4)).getValue(CabinetBlock.LEFT) || h.getBlockState(new BlockPos(3, 1, 4)).getValue(CabinetBlock.RIGHT),
                "the cabinet beside the tank joins the front row (texture)");
        List<BlockPos> want = positions(cabs);
        for (CabinetBlockEntity c : cabs) {
            List<CabinetBlockEntity> g = CabinetGroup.of(level, c);
            h.assertTrue(positions(g).equals(want), "every cabinet of the L sees the same group of five: " + positions(g));
        }
        h.assertTrue(CabinetGroup.of(level, beside).equals(List.of(beside)), "the cabinet beside the tank is alone");
        // the overlay shows the group: the same data on every block, with the filters and intake sponges of the group
        cabs.get(0).items().setStackInSlot(CabinetBlockEntity.FILTER_SLOT, filter());
        cabs.get(0).setIntakeSponge(true);
        cabs.get(4).items().setStackInSlot(CabinetBlockEntity.FILTER_SLOT, filter());
        cabs.get(1).storage().insertItem(0, new ItemStack(ModItems.BETTA_PELLETS.get(), 10), false);
        cabs.get(3).storage().insertItem(0, new ItemStack(ModItems.BETTA_PELLETS.get(), 5), false);
        CompoundTag first = InfoData.filter(level, cabs.get(0));
        for (CabinetBlockEntity c : cabs) h.assertTrue(InfoData.filter(level, c).equals(first), "the same overlay on " + c.getBlockPos() + ": " + InfoData.filter(level, c) + " / " + first);
        h.assertTrue(first.getIntOr("group", 0) == 5 && first.getIntOr("group_filters", 0) == 2 && first.getIntOr("group_sponged", 0) == 1 && first.getIntOr("storage", 0) == 15,
                "the overlay counts the group: " + first);
        List<String> lines = InfoLines.filter(first, false).stream().map(net.minecraft.network.chat.Component::getString).toList();
        h.assertTrue(lines.stream().anyMatch(l -> l.contains("5")) && lines.size() >= 4, "the group lines: " + lines);
        CompoundTag alone = InfoData.filter(level, beside);
        h.assertTrue(!alone.contains("group"), "no group line beside the tank: " + alone);
        h.succeed();
    }

    @GameTest(template = EMPTY, batch = "bettacraft_cabgroup", timeoutTicks = 100)
    public static void twoTanksAreTwoGroupsEvenWhenTheirCabinetsTouch(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        // a row of five joined cabinets: two under tank A, one between the tanks, two under tank B
        List<BlockPos> row = new ArrayList<>();
        for (int x = 2; x <= 6; x++) row.add(new BlockPos(x, 1, 4));
        for (BlockPos p : row) h.setBlock(p, cabinet(Direction.NORTH));
        shapes(h, row);
        TankBlockEntity a = SeahorseGameTests.tank(h, 2, 2, 4, 2, 2, 2, 8000, 0F, 25F);
        TankBlockEntity b = SeahorseGameTests.tank(h, 5, 2, 4, 2, 2, 2, 8000, 0F, 25F);
        h.assertTrue(a != b, "two tanks");
        List<CabinetBlockEntity> ga = CabinetGroup.of(level, h.getBlockEntity(row.get(1), CabinetBlockEntity.class));
        List<CabinetBlockEntity> gb = CabinetGroup.of(level, h.getBlockEntity(row.get(3), CabinetBlockEntity.class));
        List<CabinetBlockEntity> gm = CabinetGroup.of(level, h.getBlockEntity(row.get(2), CabinetBlockEntity.class));
        h.assertTrue(positions(ga).equals(List.of(h.absolutePos(row.get(0)), h.absolutePos(row.get(1)))), "tank A: its two cabinets " + positions(ga));
        h.assertTrue(positions(gb).equals(List.of(h.absolutePos(row.get(3)), h.absolutePos(row.get(4)))), "tank B: its two cabinets " + positions(gb));
        h.assertTrue(gm.size() == 1, "the cabinet between them is alone: " + positions(gm));
        h.succeed();
    }

    // ------------------------------------------------------------------ the intake sponge and the heater, clicked like a player

    @GameTest(template = EMPTY, batch = "bettacraft_cabgroup", timeoutTicks = 100)
    public static void intakeSpongeGoesOnTheNextFilterWithoutOpeningTheMenu(GameTestHelper h) {
        TankBlockEntity[] tk = new TankBlockEntity[1];
        List<CabinetBlockEntity> cabs = lTank(h, 4, 4, tk);
        for (int i : new int[]{0, 2, 4}) cabs.get(i).items().setStackInSlot(CabinetBlockEntity.FILTER_SLOT, filter());
        // a free-standing external filter
        BlockPos fp = new BlockPos(20, 1, 20);
        h.setBlock(fp, ModBlocks.EXTERNAL_FILTER.get().defaultBlockState());
        ExternalFilterBlockEntity ef = h.getBlockEntity(fp, ExternalFilterBlockEntity.class);
        ServerPlayer sp = player(h, fp);
        try {
            ItemStack sponges = new ItemStack(ModItems.INTAKE_SPONGE.get(), 8);
            sp.setItemInHand(InteractionHand.MAIN_HAND, sponges);
            click(sp, h.absolutePos(fp));
            h.assertTrue(ef.intakeSponge(), "the free-standing external filter took the sponge");
            h.assertTrue(sp.getMainHandItem().getCount() == 7, "one sponge used: " + sp.getMainHandItem());
            h.assertTrue(sp.containerMenu == sp.inventoryMenu, "no menu opened: " + sp.containerMenu);
            // the group: a click on a cabinet without a filter fits the first filter of the group without a sponge
            sp.teleportTo(h.absolutePos(new BlockPos(5, 1, 3)).getX() + 0.5, h.absolutePos(new BlockPos(5, 1, 3)).getY(), h.absolutePos(new BlockPos(5, 1, 3)).getZ() + 0.5);
            click(sp, cabs.get(1).getBlockPos());
            h.assertTrue(cabs.get(0).intakeSponge() && !cabs.get(2).intakeSponge() && !cabs.get(4).intakeSponge() && !cabs.get(1).intakeSponge(),
                    "a click on cabinet 2 (no filter) fitted the filter of cabinet 1");
            // a click on a cabinet with a filter without a sponge: its own
            click(sp, cabs.get(4).getBlockPos());
            h.assertTrue(cabs.get(4).intakeSponge() && !cabs.get(2).intakeSponge(), "a click on cabinet 5 fitted its own filter");
            click(sp, cabs.get(3).getBlockPos());
            h.assertTrue(cabs.get(2).intakeSponge(), "the third one: cabinet 3");
            h.assertTrue(CabinetGroup.sponged(cabs) == 3 && sp.getMainHandItem().getCount() == 4, "3/3 protected, three more sponges used: " + sp.getMainHandItem());
            click(sp, cabs.get(1).getBlockPos());
            h.assertTrue(sp.getMainHandItem().getCount() == 4, "all have one: nothing used");
            h.assertTrue(sp.containerMenu == sp.inventoryMenu, "no cabinet menu opened by the sponge: " + sp.containerMenu);
            // a heater on a cabinet without a filter goes into that cabinet (the group's three filters give six places), more into the next ones
            sp.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ModItems.HEATER_MEDIUM.get(), 4));
            click(sp, cabs.get(1).getBlockPos());
            h.assertTrue(cabs.get(1).heaterCount() == 1 && sp.getMainHandItem().getCount() == 3, "the heater went into cabinet 2: " + cabs.get(1).heaterCount());
            click(sp, cabs.get(1).getBlockPos());
            click(sp, cabs.get(1).getBlockPos());
            h.assertTrue(cabs.get(1).heaterCount() == 2 && cabs.get(0).heaterCount() == 1 && sp.getMainHandItem().getCount() == 1,
                    "cabinet 2 full: the third into cabinet 1: " + cabs.get(0).heaterCount());
            h.assertTrue(sp.containerMenu == sp.inventoryMenu, "no menu for the heater");
            // with an empty hand the click opens the menu of all five
            sp.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
            click(sp, cabs.get(3).getBlockPos());
            h.assertTrue(sp.containerMenu instanceof CabinetMenu m && m.size() == 5 && m.selected() == 3, "the group menu, cabinet 4 selected: " + sp.containerMenu);
            sp.closeContainer();
        } finally {
            sp.level().getServer().getPlayerList().remove(sp);
        }
        h.succeed();
    }

    // ------------------------------------------------------------------ the group menu

    @GameTest(template = EMPTY, batch = "bettacraft_cabgroup", timeoutTicks = 100)
    public static void groupMenuShowsAndFillsEveryCabinet(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        TankBlockEntity[] tk = new TankBlockEntity[1];
        List<CabinetBlockEntity> cabs = lTank(h, 4, 4, tk);
        ServerPlayer sp = player(h, new BlockPos(5, 1, 4)), other = player(h, new BlockPos(5, 1, 4));
        try {
            cabs.get(2).storage().insertItem(3, new ItemStack(ModItems.BETTA_PELLETS.get(), 10), false);
            CabinetMenu.open(sp, cabs.get(1));
            CabinetMenu m = (CabinetMenu) sp.containerMenu;
            h.assertTrue(m.size() == 5 && m.visibleRows() == 3 && m.selected() == 1 && m.offset() == 0, "five cabinets, three rows, cabinet 2 selected");
            int row = CabinetMenu.ROW0, per = CabinetMenu.PER_ROW, p0 = m.player0();
            h.assertTrue(m.getSlot(row + 2 * per + 1 + 3).getItem().is(ModItems.BETTA_PELLETS.get()), "row 3 shows the storage of cabinet 3");
            // scrolled by one: row 2 shows cabinet 3; by two: row 3 cabinet 5
            h.assertTrue(m.clickMenuButton(sp, CabinetMenu.BUTTON_SCROLL0 + 1) && m.offset() == 1, "scrolled");
            h.assertTrue(m.getSlot(row + per + 1 + 3).getItem().getCount() == 10, "after scrolling row 2 shows cabinet 3");
            h.assertTrue(!m.clickMenuButton(sp, CabinetMenu.BUTTON_SCROLL0 + 3), "not past the end");
            h.assertTrue(m.clickMenuButton(sp, CabinetMenu.BUTTON_SCROLL0 + 2) && m.offset() == 2, "scrolled to the end");
            // a slot click lands in the cabinet of that row
            m.setCarried(new ItemStack(Items.KELP, 5));
            m.clicked(row + 2 * per + 1, 0, ContainerInput.PICKUP, sp);
            h.assertTrue(cabs.get(4).storage().getStackInSlot(0).is(Items.KELP) && m.getCarried().isEmpty(), "the kelp is in cabinet 5: " + cabs.get(4).storage().getStackInSlot(0));
            m.setCarried(filter());
            m.clicked(row + per, 0, ContainerInput.PICKUP, sp);
            h.assertTrue(cabs.get(3).hasFilter() && !cabs.get(1).hasFilter(), "a filter put into the row of cabinet 4");
            // shift-clicks from the inventory: onto the stack in cabinet 3 first, then the first free slot of the group
            sp.getInventory().setItem(0, new ItemStack(ModItems.BETTA_PELLETS.get(), 20));
            m.clicked(p0 + 27, 0, ContainerInput.QUICK_MOVE, sp);
            h.assertTrue(cabs.get(2).storage().getStackInSlot(3).getCount() == 30 && sp.getInventory().getItem(0).isEmpty(), "pellets onto the stack in cabinet 3");
            sp.getInventory().setItem(1, new ItemStack(Items.COBBLESTONE, 64));
            m.clicked(p0 + 28, 0, ContainerInput.QUICK_MOVE, sp);
            h.assertTrue(cabs.get(0).storage().getStackInSlot(0).is(Items.COBBLESTONE) && cabs.get(0).storage().getStackInSlot(0).getCount() == 64,
                    "cobblestone into the first free slot (cabinet 1, out of view): " + cabs.get(0).storage().getStackInSlot(0));
            sp.getInventory().setItem(2, new ItemStack(ModItems.EXTERNAL_FILTER.get(), 2));
            m.clicked(p0 + 29, 0, ContainerInput.QUICK_MOVE, sp);
            h.assertTrue(cabs.get(1).hasFilter() && cabs.get(0).hasFilter() && sp.getInventory().getItem(2).isEmpty(),
                    "two filters: the selected cabinet 2 first, then cabinet 1");
            // shift-click out of a row: into the inventory
            m.clicked(row + 2 * per + 1, 0, ContainerInput.QUICK_MOVE, sp);
            h.assertTrue(cabs.get(4).storage().getStackInSlot(0).isEmpty() && sp.getInventory().countItem(Items.KELP) == 5, "the kelp came back");
            // the group strip: the air pump slot of cabinet 5, no selection needed
            h.assertTrue(m.clickMenuButton(sp, CabinetMenu.BUTTON_SELECT0 + 4) && m.selected() == 4, "cabinet 5 selected");
            h.assertTrue(m.pages() == 1 && m.pageCabinet(4) == 4 && m.pageCabinet(0) == 0, "one page, all five in the strip");
            m.setCarried(new ItemStack(ModItems.AIR_PUMP.get()));
            m.clicked(CabinetMenu.AIR_PUMP0 + 4, 0, ContainerInput.PICKUP, sp);
            h.assertTrue(cabs.get(4).hasAirPump() && !cabs.get(1).hasAirPump(), "the air pump went into cabinet 5");
            m.broadcastChanges();
            // a second player in the menu of the same group sees the same and fills it too
            CabinetMenu.open(other, cabs.get(3));
            CabinetMenu m2 = (CabinetMenu) other.containerMenu;
            h.assertTrue(m2.selected() == 3 && m2.offset() == 1, "the second menu: cabinet 4 selected, rows from cabinet 2 (it is in view)");
            h.assertTrue(m2.clickMenuButton(other, CabinetMenu.BUTTON_SCROLL0) && m2.offset() == 0 && m.offset() == 2, "each menu scrolls on its own");
            h.assertTrue(m2.clickMenuButton(other, CabinetMenu.BUTTON_SCROLL0 + 2) && m2.offset() == 2, "the second menu at the end too");
            m2.setCarried(new ItemStack(Items.SAND, 7));
            m2.clicked(row + 2 * per + 1 + 8, 0, ContainerInput.PICKUP, other); // row 3 = cabinet 5, its last slot
            h.assertTrue(cabs.get(4).storage().getStackInSlot(8).getCount() == 7, "the second player put sand into cabinet 5");
            h.assertTrue(m.getSlot(row + 2 * per + 1 + 8).getItem().getCount() == 7, "the first player's menu shows it");
            m.broadcastChanges();
            m2.broadcastChanges();
            // breaking cabinet 5 drops only its content (air pump, sand, the cabinet), nothing else; both menus close
            Map<Item, Integer> before = new HashMap<>();
            for (int i = 0; i < 4; i++) for (int k = 0; k < cabs.get(i).items().getSlots(); k++) before.merge(cabs.get(i).items().getStackInSlot(k).getItem(), cabs.get(i).items().getStackInSlot(k).getCount(), Integer::sum);
            BlockPos five = cabs.get(4).getBlockPos();
            level.destroyBlock(five, true);
            Map<Item, Integer> drops = new HashMap<>();
            for (ItemEntity e : level.getEntitiesOfClass(ItemEntity.class, new AABB(five).inflate(2))) drops.merge(e.getItem().getItem(), e.getItem().getCount(), Integer::sum);
            h.assertTrue(drops.getOrDefault(Items.SAND, 0) == 7 && drops.getOrDefault(ModItems.AIR_PUMP.get(), 0) == 1 && drops.getOrDefault(ModItems.CABINET.get(), 0) == 1
                    && drops.getOrDefault(ModItems.BETTA_PELLETS.get(), 0) == 0 && drops.getOrDefault(ModItems.EXTERNAL_FILTER.get(), 0) == 0, "only cabinet 5's content dropped: " + drops);
            Map<Item, Integer> after = new HashMap<>();
            for (int i = 0; i < 4; i++) for (int k = 0; k < cabs.get(i).items().getSlots(); k++) after.merge(cabs.get(i).items().getStackInSlot(k).getItem(), cabs.get(i).items().getStackInSlot(k).getCount(), Integer::sum);
            h.assertTrue(before.equals(after), "the other cabinets keep theirs: " + before + " / " + after);
            h.assertTrue(!m.stillValid(sp) && !m2.stillValid(other), "the menus close (no slot of the broken cabinet stays reachable)");
            h.assertTrue(m.getSlot(row + 2 * per + 1 + 8).getItem().isEmpty() && !m.getSlot(row + 2 * per + 1 + 8).mayPickup(sp), "its slots are empty and closed");
        } finally {
            sp.level().getServer().getPlayerList().remove(sp);
            other.level().getServer().getPlayerList().remove(other);
        }
        h.succeed();
    }

    /** The outlet side belongs to each filter: set for one in the group menu, only its hose, jet and current move. */
    @GameTest(template = EMPTY, batch = "bettacraft_cabgroup", timeoutTicks = 100)
    public static void groupMenuSetsTheOutletSideOfEachFilter(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        TankBlockEntity[] tk = new TankBlockEntity[1];
        List<CabinetBlockEntity> cabs = lTank(h, 4, 4, tk);
        TankBlockEntity t = tk[0];
        CabinetBlockEntity front = cabs.get(0), leg = cabs.get(4);
        front.items().setStackInSlot(CabinetBlockEntity.FILTER_SLOT, filter());
        leg.items().setStackInSlot(CabinetBlockEntity.FILTER_SLOT, filter());
        TankEquipment.invalidate(t);
        h.assertTrue(TankEquipment.filters(level, t).size() == 2, "two filters on the tank");
        ServerPlayer sp = player(h, new BlockPos(5, 1, 4));
        try {
            CabinetMenu.open(sp, cabs.get(1)); // opened at a cabinet without a filter
            CabinetMenu m = (CabinetMenu) sp.containerMenu;
            h.assertTrue(m.outletSide(0) == OutletSide.BACK && m.outletSide(4) == OutletSide.BACK, "both on the back wall");
            h.assertTrue((m.info(0) & CabinetMenu.INFO_FILTER) != 0 && (m.info(1) & CabinetMenu.INFO_FILTER) == 0, "the menu knows which rows have a filter");
            FilterFlow.Path frontBefore = FilterFlow.forCabinet(t.getTank(), front);
            h.assertTrue(m.clickMenuButton(sp, CabinetMenu.BUTTON_ROW_OUTLET0 + 4 * 4 + OutletSide.LEFT.ordinal()), "the leg's filter: left");
            h.assertTrue(leg.outletSetting() == OutletSide.LEFT && front.outletSetting() == OutletSide.BACK, "only that filter changed");
            h.assertTrue(m.outletSide(4) == OutletSide.LEFT && m.outletSide(0) == OutletSide.BACK, "the menu shows it per filter");
            FilterFlow.Path legPath = FilterFlow.forCabinet(t.getTank(), leg), frontPath = FilterFlow.forCabinet(t.getTank(), front);
            Direction legWall = OutletSide.LEFT.wall(Direction.WEST);
            h.assertTrue(legPath != null && legPath.inward() == legWall.getOpposite(), "the leg's hose on its left wall: " + (legPath == null ? null : legPath.inward()));
            h.assertTrue(frontPath != null && frontBefore != null && frontPath.inward() == frontBefore.inward() && frontPath.bottom().equals(frontBefore.bottom()),
                    "the front filter's hose stays");
            List<TankCurrents.Current> cs = TankCurrents.of(level, t);
            h.assertTrue(cs.size() == 2, "two currents: " + cs.size());
            h.assertTrue(cs.stream().anyMatch(c -> Math.round(c.dx()) == legWall.getOpposite().getStepX() && Math.round(c.dz()) == legWall.getOpposite().getStepZ()),
                    "one current from the leg's wall");
            h.assertTrue(cs.stream().anyMatch(c -> Math.round(c.dz()) == Direction.NORTH.getStepZ() && Math.round(c.dx()) == 0), "one from the back wall");
            // a cabinet without a filter keeps its setting too (for a filter or an air pump put in later)
            h.assertTrue(m.clickMenuButton(sp, CabinetMenu.BUTTON_ROW_OUTLET0 + 2 * 4 + OutletSide.RIGHT.ordinal()) && cabs.get(2).outletSetting() == OutletSide.RIGHT,
                    "an empty cabinet's side is kept");
            // saved and loaded (an older world: the same data, nothing moved between the cabinets)
            for (CabinetBlockEntity c : List.of(front, leg)) {
                CompoundTag saved = c.saveWithFullMetadata(level.registryAccess());
                CabinetBlockEntity copy = new CabinetBlockEntity(c.getBlockPos(), c.getBlockState());
                copy.loadWithComponents(org.overengineer.bettacraft.util.NbtCompat.input(level.registryAccess(), saved));
                h.assertTrue(copy.outletSetting() == c.outletSetting() && copy.filterItem().is(ModItems.EXTERNAL_FILTER.get()), "kept after loading: " + c.getBlockPos());
            }
            sp.closeContainer();
        } finally {
            sp.level().getServer().getPlayerList().remove(sp);
        }
        h.succeed();
    }

    // ------------------------------------------------------------------ the group strip (air pumps, sumps, heaters)

    /** A 4 x 2 x 3 tank on twelve cabinets (its whole footprint, facing north); the cabinets in group order. */
    private static List<CabinetBlockEntity> fullTank(GameTestHelper h, int x, int z, TankBlockEntity[] tankOut) {
        List<BlockPos> cabs = new ArrayList<>();
        for (int c = 0; c < 3; c++) for (int a = 0; a < 4; a++) cabs.add(new BlockPos(x + a, 1, z + c));
        for (BlockPos p : cabs) h.setBlock(p, cabinet(Direction.NORTH));
        shapes(h, cabs);
        TankBlockEntity t = SeahorseGameTests.tank(h, x, 2, z, 4, 2, 3, 24000, 0F, 25F);
        TankEquipment.invalidate(t);
        tankOut[0] = t;
        List<CabinetBlockEntity> out = new ArrayList<>();
        for (BlockPos p : cabs) out.add(h.getBlockEntity(p, CabinetBlockEntity.class));
        out.sort(CabinetGroup.ORDER);
        return out;
    }

    /**
     * The group strip of twelve cabinets: three pages of five; slot clicks land in the cabinet of the page, shift-clicks of air
     * pumps, heaters and sumps go into the first free slot of the group (the page shown first); a heater in a cabinet without a
     * filter counts for the tank; the chambers button opens the sump of that cabinet.
     */
    @GameTest(template = EMPTY, batch = "bettacraft_cabgroup", timeoutTicks = 100)
    public static void groupStripPagesAndFillsAirPumpsHeatersAndSumps(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        TankBlockEntity[] tk = new TankBlockEntity[1];
        List<CabinetBlockEntity> cabs = fullTank(h, 4, 4, tk);
        ServerPlayer sp = player(h, new BlockPos(5, 1, 4));
        try {
            h.assertTrue(cabs.stream().noneMatch(CabinetBlockEntity::hasFilter), "no filter anywhere");
            CabinetMenu.open(sp, cabs.get(0));
            CabinetMenu m = (CabinetMenu) sp.containerMenu;
            int p0 = m.player0();
            h.assertTrue(m.size() == 12 && m.pages() == 3 && m.page() == 0, "twelve cabinets, three pages: " + m.size() + " / " + m.pages());
            // M79.6: no filter in the group: no heater place, the strip refuses heaters
            sp.getInventory().setItem(0, new ItemStack(ModItems.HEATER_SMALL.get(), 4));
            m.clicked(p0 + 27, 0, ContainerInput.QUICK_MOVE, sp);
            h.assertTrue(sp.getInventory().getItem(0).getCount() == 4 && cabs.stream().allMatch(c -> c.heaterCount() == 0), "no filter: shift-click refused");
            h.assertTrue(m.heaterPlaces() == 0 && !m.heaterPlaceAllowed(0, 0) && !m.getSlot(CabinetMenu.HEATER0).mayPlace(new ItemStack(ModItems.HEATER_SMALL.get())),
                    "no filter: every heater place is closed");
            // two filters (cabinets 3 and 7): four places for the whole group
            cabs.get(2).items().setStackInSlot(CabinetBlockEntity.FILTER_SLOT, filter());
            cabs.get(6).items().setStackInSlot(CabinetBlockEntity.FILTER_SLOT, filter());
            m.broadcastChanges();
            h.assertTrue(m.heaterPlaces() == 4 && m.heaterPlaceAllowed(0, 0), "two filters: four places: " + m.heaterPlaces());
            // shift-click four heaters: cabinets 1 and 2 (the page first; the places are the group's), two each
            for (int k = 0; k < 4; k++) m.clicked(p0 + 27, 0, ContainerInput.QUICK_MOVE, sp);
            h.assertTrue(cabs.get(0).heaterCount() == 2 && cabs.get(1).heaterCount() == 2 && cabs.get(2).heaterCount() == 0 && sp.getInventory().getItem(0).isEmpty(),
                    "heaters into cabinets 1 and 2: " + cabs.get(0).heaterCount() + "/" + cabs.get(1).heaterCount());
            h.assertTrue(m.getSlot(CabinetMenu.HEATER0 + 3).getItem().is(ModItems.HEATER_SMALL.get()), "the strip shows cabinet 2's second heater");
            double heat = org.overengineer.bettacraft.tank.TankCare.filterHeaterBlocks(level, tk[0].getTank());
            int small = ((org.overengineer.bettacraft.equipment.HeaterItem) ModItems.HEATER_SMALL.get()).capacityBlocks();
            h.assertTrue(Math.abs(heat - 4 * small) < 1e-6, "the four heaters in cabinets without a filter heat the tank: " + heat);
            h.assertTrue(TankEquipment.heaterHosts(level, tk[0]).size() == 12, "every cabinet holds heaters");
            // all four places used: a cooler is refused, the free slots are closed
            m.setCarried(new ItemStack(ModItems.COOLER_SMALL.get()));
            m.clicked(CabinetMenu.HEATER0 + 4 * 2 + 1, 0, ContainerInput.PICKUP, sp);
            h.assertTrue(cabs.get(4).coolerCount() == 0 && !m.getCarried().isEmpty() && !m.heaterPlaceAllowed(4, 1) && m.heaterPlaceAllowed(0, 0),
                    "four of four places used: the cooler stays on the cursor");
            // a third filter (cabinet 5): two more places
            cabs.get(4).items().setStackInSlot(CabinetBlockEntity.FILTER_SLOT, filter());
            m.clicked(CabinetMenu.HEATER0 + 4 * 2 + 1, 0, ContainerInput.PICKUP, sp);
            h.assertTrue(cabs.get(4).coolerCount() == 1 && m.getCarried().isEmpty(), "the cooler went into cabinet 5");
            // the next page: cabinets 6 to 10
            h.assertTrue(m.clickMenuButton(sp, CabinetMenu.BUTTON_PAGE0 + 1) && m.page() == 1 && m.pageCabinet(0) == 5, "page 2");
            h.assertTrue(!m.clickMenuButton(sp, CabinetMenu.BUTTON_PAGE0 + 3), "not past the last page");
            m.setCarried(new ItemStack(ModItems.AIR_PUMP.get()));
            m.clicked(CabinetMenu.AIR_PUMP0, 0, ContainerInput.PICKUP, sp);
            h.assertTrue(cabs.get(5).hasAirPump() && !cabs.get(0).hasAirPump(), "the air pump went into cabinet 6");
            // shift-clicked air pumps: the free ones of the page first, then the rest of the group
            sp.getInventory().setItem(1, new ItemStack(ModItems.AIR_PUMP.get(), 5));
            for (int k = 0; k < 5; k++) m.clicked(p0 + 28, 0, ContainerInput.QUICK_MOVE, sp);
            int pumps = 0;
            for (CabinetBlockEntity c : cabs) if (c.hasAirPump()) pumps++;
            h.assertTrue(pumps == 6 && cabs.get(9).hasAirPump() && cabs.get(0).hasAirPump() && !cabs.get(1).hasAirPump() && sp.getInventory().getItem(1).isEmpty(),
                    "pumps 7 to 10 on this page, then cabinet 1: " + pumps);
            h.assertTrue(TankEquipment.airPumps(level, tk[0]).size() >= 6, "the tank has their air: " + TankEquipment.airPumps(level, tk[0]).size());
            // the last page has two cabinets: the other columns are closed
            h.assertTrue(m.clickMenuButton(sp, CabinetMenu.BUTTON_PAGE0 + 2) && m.pageCabinet(1) == 11 && m.pageCabinet(2) == -1, "page 3: cabinets 11 and 12");
            h.assertTrue(!m.getSlot(CabinetMenu.AIR_PUMP0 + 2).isActive() && !m.getSlot(CabinetMenu.HEATER0 + 4).mayPlace(new ItemStack(ModItems.HEATER_SMALL.get())),
                    "no cabinet: the slots are closed");
            // a sump (where they are on): shift-clicked into the first free sump slot, its chambers button
            if (org.overengineer.bettacraft.equipment.Sump.enabled()) {
                sp.getInventory().setItem(2, new ItemStack(ModItems.SUMP.get()));
                m.clicked(p0 + 29, 0, ContainerInput.QUICK_MOVE, sp);
                h.assertTrue(cabs.get(10).hasSump() && sp.getInventory().getItem(2).isEmpty(), "the sump went into cabinet 11 (the page shown)");
                h.assertTrue(m.clickMenuButton(sp, CabinetMenu.BUTTON_SUMP0 + 10) && sp.containerMenu instanceof org.overengineer.bettacraft.equipment.SumpMenu, "its chambers open");
                h.assertTrue(!m.clickMenuButton(sp, CabinetMenu.BUTTON_SUMP0 + 3), "no sump in cabinet 4: nothing opens");
            }
            sp.closeContainer();
        } finally {
            sp.level().getServer().getPlayerList().remove(sp);
        }
        h.succeed();
    }

    /**
     * The heaters belonged to the filter item before: a filter with heaters put into a cabinet (through the menu) hands them to
     * the cabinet; taking the filter out leaves them there; an older cabinet whose filter item holds heaters moves them when it
     * loads (12 slots then, 14 now).
     */
    @GameTest(template = EMPTY, batch = "bettacraft_cabgroup", timeoutTicks = 100)
    public static void heatersOfAFilterItemMoveIntoTheCabinet(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        TankBlockEntity[] tk = new TankBlockEntity[1];
        List<CabinetBlockEntity> cabs = lTank(h, 4, 4, tk);
        ItemStack withHeaters = filter();
        org.overengineer.bettacraft.equipment.FilterHeaters.write(withHeaters, List.of(new ItemStack(ModItems.HEATER_MEDIUM.get()), new ItemStack(ModItems.COOLER_SMALL.get())));
        ServerPlayer sp = player(h, new BlockPos(5, 1, 4));
        try {
            CabinetMenu.open(sp, cabs.get(0));
            CabinetMenu m = (CabinetMenu) sp.containerMenu;
            m.setCarried(withHeaters.copy());
            m.clicked(CabinetMenu.ROW0 + 2 * CabinetMenu.PER_ROW, 0, ContainerInput.PICKUP, sp); // the filter slot of cabinet 3
            CabinetBlockEntity c = cabs.get(2);
            h.assertTrue(c.hasFilter() && c.heaterCount() == 2 && c.coolerCount() == 1, "the cabinet took the heater and the cooler: " + c.heaterCount());
            h.assertTrue(org.overengineer.bettacraft.equipment.FilterHeaters.read(c.filterItem()).stream().allMatch(ItemStack::isEmpty), "the filter item is empty now");
            h.assertTrue(org.overengineer.bettacraft.tank.TankCare.rawCoolerBlocks(level, tk[0].getTank()) > 0, "its cooler counts");
            m.clicked(CabinetMenu.ROW0 + 2 * CabinetMenu.PER_ROW, 0, ContainerInput.PICKUP, sp); // the filter taken out again
            h.assertTrue(!c.hasFilter() && m.getCarried().is(ModItems.EXTERNAL_FILTER.get()), "the filter is out");
            m.setCarried(ItemStack.EMPTY);
            sp.closeContainer();
        } finally {
            sp.level().getServer().getPlayerList().remove(sp);
        }
        // M79.6: without a filter the group has no heater place: a tick later both are in the cabinet's storage
        h.runAfterDelay(3, () -> {
            CabinetBlockEntity c = cabs.get(2);
            h.assertTrue(c.heaterCount() == 0, "no heater left in its slots: " + c.heaterCount());
            h.assertTrue(storageCount(c, ModItems.HEATER_MEDIUM.get()) == 1 && storageCount(c, ModItems.COOLER_SMALL.get()) == 1, "both went into its storage");
            h.assertTrue(org.overengineer.bettacraft.tank.TankCare.rawCoolerBlocks(level, tk[0].getTank()) == 0, "the cooler counts no more");
            loadOldCabinet(h, level, cabs, withHeaters);
            h.succeed();
        });
    }

    private static int storageCount(CabinetBlockEntity c, Item item) {
        int n = 0;
        for (int k = 1; k <= CabinetBlockEntity.STORAGE; k++) if (c.items().getStackInSlot(k).is(item)) n += c.items().getStackInSlot(k).getCount();
        return n;
    }

    private static void loadOldCabinet(GameTestHelper h, ServerLevel level, List<CabinetBlockEntity> cabs, ItemStack withHeaters) {
        // an older cabinet: 12 slots, the heaters in its filter item
        CabinetBlockEntity old = new CabinetBlockEntity(cabs.get(4).getBlockPos(), cabs.get(4).getBlockState());
        old.items().setStackInSlot(CabinetBlockEntity.FILTER_SLOT, withHeaters.copy()); // (no level: nothing moves yet)
        CompoundTag tag = old.saveWithFullMetadata(level.registryAccess());
        CompoundTag items = tag.getCompoundOrEmpty("items");
        items.putInt("Size", 12);
        h.assertTrue(org.overengineer.bettacraft.equipment.FilterHeaters.read(old.filterItem()).get(0).is(ModItems.HEATER_MEDIUM.get()), "the old layout: heaters in the filter item");
        CabinetBlockEntity loaded = new CabinetBlockEntity(old.getBlockPos(), old.getBlockState());
        loaded.loadWithComponents(org.overengineer.bettacraft.util.NbtCompat.input(level.registryAccess(), tag));
        h.assertTrue(loaded.items().getSlots() == CabinetBlockEntity.SLOTS, "the new slots are there: " + loaded.items().getSlots());
        h.assertTrue(loaded.heaterCount() == 2 && loaded.coolerCount() == 1 && loaded.filterItem().is(ModItems.EXTERNAL_FILTER.get()),
                "after loading the heaters are the cabinet's: " + loaded.heaterCount());
        h.assertTrue(org.overengineer.bettacraft.equipment.FilterHeaters.read(loaded.filterItem()).stream().allMatch(ItemStack::isEmpty), "and not in the filter item any more");
    }

    /**
     * M79.6: a heater used on a cabinet (the real click) while the group's places are used: refused, a message, the menu opens;
     * one filter in the group gives two places, wherever in the group the heaters go.
     */
    @GameTest(template = EMPTY, batch = "bettacraft_cabgroup", timeoutTicks = 100)
    public static void heaterClickRefusedWithoutAFreePlace(GameTestHelper h) {
        TankBlockEntity[] tk = new TankBlockEntity[1];
        List<CabinetBlockEntity> cabs = lTank(h, 4, 4, tk);
        ServerPlayer sp = player(h, new BlockPos(5, 1, 4));
        try {
            sp.teleportTo(h.absolutePos(new BlockPos(5, 1, 3)).getX() + 0.5, h.absolutePos(new BlockPos(5, 1, 3)).getY(), h.absolutePos(new BlockPos(5, 1, 3)).getZ() + 0.5);
            sp.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ModItems.HEATER_MEDIUM.get(), 4));
            click(sp, cabs.get(1).getBlockPos());
            h.assertTrue(cabs.stream().allMatch(c -> c.heaterCount() == 0) && sp.getMainHandItem().getCount() == 4, "no filter: the heater is refused");
            h.assertTrue(sp.containerMenu instanceof CabinetMenu, "and the menu opens: " + sp.containerMenu);
            sp.closeContainer();
            cabs.get(4).items().setStackInSlot(CabinetBlockEntity.FILTER_SLOT, filter()); // one filter in cabinet 5
            click(sp, cabs.get(1).getBlockPos());
            click(sp, cabs.get(1).getBlockPos());
            h.assertTrue(cabs.get(1).heaterCount() == 2 && sp.getMainHandItem().getCount() == 2 && sp.containerMenu == sp.inventoryMenu,
                    "one filter: two places, both in the clicked cabinet 2 (no filter of its own): " + cabs.get(1).heaterCount());
            click(sp, cabs.get(0).getBlockPos());
            h.assertTrue(cabs.get(0).heaterCount() == 0 && sp.getMainHandItem().getCount() == 2 && sp.containerMenu instanceof CabinetMenu,
                    "both places used: the third is refused: " + cabs.get(0).heaterCount());
            sp.closeContainer();
            h.assertTrue(CabinetGroup.nextWithHeaterRoom(cabs, cabs.get(0)) == null && cabs.get(0).freeHeaterSlots() == 0, "no cabinet has room");
        } finally {
            sp.level().getServer().getPlayerList().remove(sp);
        }
        h.succeed();
    }

    /**
     * M79.6: heaters of an older world (M79.5 let a cabinet hold two without a filter): beyond the group's places they leave
     * their slots at the next care step, before they heat: into their cabinet's storage, out in front of it when that is full.
     * The heaters of the cabinet with the filter stay.
     */
    @GameTest(template = EMPTY, batch = "bettacraft_cabgroup", timeoutTicks = 100)
    public static void heatersBeyondThePlacesOfAnOlderWorldLeaveAtTheNextCareStep(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        TankBlockEntity[] tk = new TankBlockEntity[1];
        List<CabinetBlockEntity> cabs = lTank(h, 4, 4, tk);
        // as an M79.5 world left them: one filter (cabinet 4), two heaters in every cabinet (set directly, no rule then)
        cabs.get(3).items().setStackInSlot(CabinetBlockEntity.FILTER_SLOT, filter());
        for (CabinetBlockEntity c : cabs) {
            c.items().setStackInSlot(CabinetBlockEntity.HEATER_SLOT0, new ItemStack(ModItems.HEATER_SMALL.get()));
            c.items().setStackInSlot(CabinetBlockEntity.HEATER_SLOT0 + 1, new ItemStack(ModItems.HEATER_SMALL.get()));
        }
        // cabinet 5's storage is full: its heaters drop out in front of it
        for (int k = 1; k <= CabinetBlockEntity.STORAGE; k++) cabs.get(4).items().setStackInSlot(k, new ItemStack(Items.COBBLESTONE, 64));
        org.overengineer.bettacraft.tank.TankCare.care(level, tk[0], 20);
        h.assertTrue(cabs.get(3).heaterCount() == 2, "the cabinet with the filter keeps its two: " + cabs.get(3).heaterCount());
        int total = 0;
        for (CabinetBlockEntity c : cabs) total += c.heaterCount();
        h.assertTrue(total == 2, "two places, two heaters left in slots: " + total);
        for (int i : new int[]{0, 1, 2}) h.assertTrue(storageCount(cabs.get(i), ModItems.HEATER_SMALL.get()) == 2, "cabinet " + (i + 1) + "'s two are in its storage");
        BlockPos p5 = cabs.get(4).getBlockPos();
        int dropped = 0;
        for (ItemEntity e : level.getEntitiesOfClass(ItemEntity.class, new AABB(p5).inflate(2))) if (e.getItem().is(ModItems.HEATER_SMALL.get())) dropped += e.getItem().getCount();
        h.assertTrue(dropped == 2, "cabinet 5's storage is full: its two dropped out: " + dropped);
        int small = ((org.overengineer.bettacraft.equipment.HeaterItem) ModItems.HEATER_SMALL.get()).capacityBlocks();
        double heat = org.overengineer.bettacraft.tank.TankCare.filterHeaterBlocks(level, tk[0].getTank());
        h.assertTrue(Math.abs(heat - 2 * small) < 1e-6, "only the two kept heat: " + heat);
        // the overlay of the group: two of two places
        CompoundTag d = InfoData.filter(level, cabs.get(0));
        h.assertTrue(d.getIntOr("heater_places", 0) == 2 && d.getIntOr("heaters_in", 0) == 2, "overlay: 2/2 places: " + d);
        h.succeed();
    }
}
