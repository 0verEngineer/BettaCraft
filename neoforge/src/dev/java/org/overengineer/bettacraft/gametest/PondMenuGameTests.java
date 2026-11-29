package org.overengineer.bettacraft.gametest;

import java.util.Optional;
import net.minecraft.core.BlockPos;
import org.overengineer.bettacraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.overengineer.bettacraft.gametest.framework.GameTestHolder;
import org.overengineer.bettacraft.gametest.framework.PrefixGameTestTemplate;
import org.overengineer.bettacraft.BettaCraft;
import org.overengineer.bettacraft.entity.betta.BettaEntity;
import org.overengineer.bettacraft.network.TankActionPayload;
import org.overengineer.bettacraft.pond.PondCare;
import org.overengineer.bettacraft.pond.PondMenu;
import org.overengineer.bettacraft.pond.PondMenuView;
import org.overengineer.bettacraft.pond.PondPumpBlockEntity;
import org.overengineer.bettacraft.pond.PondStatus;
import org.overengineer.bettacraft.registry.ModBlocks;
import org.overengineer.bettacraft.tank.menu.TankActions;
import org.overengineer.bettacraft.tankmates.TankmateSpecies;

/**
 * M71 part D GameTests: the pond menu. The view of a pond with a heater filter on a pipe, a betta and a goldfish (status, size,
 * the animals, the device and breeding lines, the log); the target temperature from the menu; taking the betta out into an empty
 * bucket; a second pump at the same pond opens the menu of the first; the menu stays valid near the pond only.
 */
@GameTestHolder(BettaCraft.MOD_ID)
@PrefixGameTestTemplate(false)
public final class PondMenuGameTests {
    private static final String EMPTY = "empty_32x10x32";

    private PondMenuGameTests() {}

    @GameTest(template = EMPTY, batch = "bettacraft_pond", timeoutTicks = 100)
    public static void pondMenuShowsThePond(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        PondGameTests.Basin b = PondGameTests.basin(h, 4, 4, 5, 5, 2);
        var head = PondGameTests.mbFilter(h, b, org.overengineer.bettacraft.registry.ModItems.HEATER_LARGE.get(), org.overengineer.bettacraft.registry.ModItems.POND_HEATER.get());
        PondGameTests.externalFilter(h, b); // M72: it does nothing; the devices tab says so
        PondPumpBlockEntity be = PondGameTests.pump(h, b.pump());
        be.rescan(level);
        BettaEntity betta = PondGameTests.betta(h, new BlockPos(6, 2, 6), false, 3);
        PondGameTests.mate(h, new BlockPos(7, 2, 6), TankmateSpecies.GOLDFISH, true);
        for (int i = 0; i < 5; i++) {
            PondCare.care(level, be, 200);
            head.run(level, false);
        }
        ServerPlayer sp = MockPlayers.serverPlayer(h);
        BlockPos at = h.absolutePos(b.pump());
        sp.snapTo(at.getX() + 0.5, at.getY() + 1, at.getZ() - 1.5);
        PondMenu menu = new PondMenu(7, sp.getInventory(), be);
        sp.containerMenu = menu;
        h.assertTrue(menu.stillValid(sp), "valid at the pump");
        PondMenuView v = PondMenuView.read(PondMenuView.build(sp, be));
        h.assertTrue(v.status == PondStatus.POND && v.waterBlocks == 50 && v.depth == 2 && v.sizeX == 5 && v.sizeZ == 5,
                "the pond: " + v.status + " " + v.waterBlocks + " " + v.depth + " " + v.sizeX + "x" + v.sizeZ);
        h.assertTrue(v.inhabitants.size() == 2, "two animals: " + v.inhabitants.size());
        h.assertTrue(v.heaterBlocks > 0, "the heaters count: " + v.heaterBlocks);
        h.assertTrue(v.devices.stream().anyMatch(l -> l.key().endsWith("dev.mb_filter")) && v.devices.stream().anyMatch(l -> l.key().endsWith("dev.mb_heaters"))
                && v.devices.stream().anyMatch(l -> l.key().endsWith("dev.external_off")), "the multiblock filter, its heaters and the external filter's warning: " + v.devices);
        h.assertTrue(v.breeding.stream().anyMatch(l -> l.key().endsWith("breed.bettas")) && v.breeding.stream().anyMatch(l -> l.key().endsWith("breed.species")),
                "a betta line and a goldfish line: " + v.breeding);
        h.assertTrue(!v.log.isEmpty(), "the log (formed)");
        // the target temperature
        TankActions.handle(sp, new TankActionPayload(menu.containerId, TankActions.SET_TARGET, 56, "", Optional.empty()));
        h.assertTrue(Math.abs(be.data().targetTemp() - 28.0F) < 1e-3, "target 28: " + be.data().targetTemp());
        // take the betta out into an empty bucket
        sp.getInventory().clearContent();
        sp.getInventory().setItem(0, new ItemStack(Items.BUCKET));
        TankActions.handle(sp, new TankActionPayload(menu.containerId, TankActions.TAKE_OUT, 0, "", Optional.of(betta.getUUID())));
        h.assertTrue(betta.isRemoved(), "the betta left the pond");
        boolean filled = false;
        for (ItemStack s : sp.getInventory().getNonEquipmentItems()) if (!s.isEmpty() && !s.is(Items.BUCKET)) filled = true;
        h.assertTrue(filled, "a filled container: " + sp.getInventory().getNonEquipmentItems());
        // far away the menu closes
        sp.snapTo(at.getX() + 40, at.getY(), at.getZ() + 40);
        h.assertTrue(!menu.stillValid(sp), "not valid far away");
        h.succeed();
    }

    @GameTest(template = EMPTY, batch = "bettacraft_pond", timeoutTicks = 100)
    public static void pondMenuSecondPumpOpensTheFirst(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        PondGameTests.Basin b = PondGameTests.basin(h, 4, 4, 5, 5, 2);
        BlockPos second = new BlockPos(4 + 5, 3, 4 + 4);
        h.setBlock(second, ModBlocks.POND_PUMP.get().defaultBlockState());
        PondPumpBlockEntity first = PondGameTests.pump(h, b.pump());
        PondPumpBlockEntity be2 = PondGameTests.pump(h, second);
        first.rescan(level);
        be2.rescan(level);
        h.assertTrue(be2.status() == PondStatus.SECONDARY, "secondary: " + be2.status());
        h.assertTrue(PondCare.menuTarget(level, be2) == first, "the second pump opens the first's menu");
        h.assertTrue(PondCare.menuTarget(level, first) == first, "the first opens its own");
        // a pump without water: the menu shows why
        BlockPos dry = new BlockPos(20, 2, 20);
        h.setBlock(dry, ModBlocks.POND_PUMP.get().defaultBlockState());
        PondPumpBlockEntity d = PondGameTests.pump(h, dry);
        d.rescan(level);
        ServerPlayer sp = MockPlayers.serverPlayer(h);
        PondMenuView v = PondMenuView.read(PondMenuView.build(sp, d));
        h.assertTrue(v.status == PondStatus.NO_WATER && v.inhabitants.isEmpty(), "no water: " + v.status);
        h.succeed();
    }
}
