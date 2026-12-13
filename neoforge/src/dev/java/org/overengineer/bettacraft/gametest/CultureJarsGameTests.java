package org.overengineer.bettacraft.gametest;

import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import org.overengineer.bettacraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.HopperBlock;
import net.minecraft.world.level.block.entity.HopperBlockEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import org.overengineer.bettacraft.gametest.framework.GameTestHolder;
import org.overengineer.bettacraft.gametest.framework.PrefixGameTestTemplate;
import org.overengineer.bettacraft.BettaCraft;
import org.overengineer.bettacraft.compat.info.InfoData;
import org.overengineer.bettacraft.compat.info.InfoLines;
import org.overengineer.bettacraft.config.Feature;
import org.overengineer.bettacraft.config.Features;
import org.overengineer.bettacraft.food.CultureItem;
import org.overengineer.bettacraft.food.CultureJarsBlock;
import org.overengineer.bettacraft.food.CultureJarsBlockEntity;
import org.overengineer.bettacraft.food.CultureJarsLayout;
import org.overengineer.bettacraft.registry.ModBlocks;
import org.overengineer.bettacraft.registry.ModDataComponents;
import org.overengineer.bettacraft.registry.ModItems;

/**
 * M79.6: culture jars set down on a block, the way a player does it (the real click through {@code ServerPlayerGameMode.useItemOn}):
 * sneak + right-click on the top of a block puts a jar down (up to four, mixed kinds; a fifth is refused; without sneaking nothing
 * is put down); a right-click takes out the jar under the cursor (unripe: the culture with its start time; ripe: its food); the
 * jars ripen on the block (the light-needing ones only in light at the block); a hopper below takes only the ripe ones; breaking
 * the block drops every jar; the overlay shows the time left per jar; with {@link Feature#CULTURE_JARS} off nothing is put down and
 * standing jars rest but can be taken out.
 */
@GameTestHolder(BettaCraft.MOD_ID)
@PrefixGameTestTemplate(false)
public final class CultureJarsGameTests {
    private static final String EMPTY = "empty_32x10x32";

    private CultureJarsGameTests() {}

    /** A survival player (a plain ServerPlayer) standing next to {@code near}. */
    private static ServerPlayer player(GameTestHelper h, BlockPos near) {
        ServerPlayer sp = MockPlayers.serverPlayer(h, true);
        sp.setGameMode(net.minecraft.world.level.GameType.SURVIVAL);
        BlockPos a = h.absolutePos(near);
        sp.teleportTo(a.getX() + 0.5, a.getY(), a.getZ() - 1.5);
        return sp;
    }

    /** A right-click of {@code sp} with what it holds at the point {@code (px, pz)} (pixels) of the top of the block at {@code abs}. */
    private static void click(ServerPlayer sp, BlockPos abs, double px, double pz, double top) {
        sp.gameMode.useItemOn(sp, sp.level(), sp.getMainHandItem(), InteractionHand.MAIN_HAND,
                new BlockHitResult(new Vec3(abs.getX() + px / 16.0, abs.getY() + top, abs.getZ() + pz / 16.0), Direction.UP, abs, false));
    }

    private static void clickTop(ServerPlayer sp, BlockPos abs) {
        click(sp, abs, 8, 8, 1.0);
    }

    /** A right-click on jar {@code i} of the jars at {@code abs} (its top, where the player sees it). */
    private static void clickJar(ServerPlayer sp, BlockPos abs, int count, int i) {
        double[] c = CultureJarsLayout.center(count, i);
        click(sp, abs, c[0], c[1], CultureJarsLayout.HEIGHT / 16.0);
    }

    private static void hold(ServerPlayer sp, Item item, int n) {
        sp.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(item, n));
    }

    private static CultureJarsBlockEntity jars(GameTestHelper h, BlockPos rel) {
        return h.getLevel().getBlockEntity(h.absolutePos(rel)) instanceof CultureJarsBlockEntity be ? be : null;
    }

    /** A culture whose time is long over (ripe at its next step, in light where it needs it). */
    private static ItemStack old(Item culture, ServerLevel level) {
        ItemStack s = new ItemStack(culture);
        s.set(ModDataComponents.CULTURE_START.get(), level.getGameTime() - 10_000_000L);
        return s;
    }

    private static int count(ServerPlayer sp, Item item) {
        int n = 0;
        for (int i = 0; i < sp.getInventory().getContainerSize(); i++) if (sp.getInventory().getItem(i).is(item)) n += sp.getInventory().getItem(i).getCount();
        return n;
    }

    private static List<String> keys(List<Component> lines) {
        return lines.stream().map(c -> c.getContents() instanceof TranslatableContents t ? t.getKey() : c.getString()).toList();
    }

    @GameTest(template = EMPTY, batch = "bettacraft_culturejars", timeoutTicks = 100)
    public static void cultureJarsPutDownBySneakClick(GameTestHelper h) {
        BlockPos stone = new BlockPos(2, 1, 2), at = stone.above();
        h.setBlock(stone, Blocks.STONE);
        ServerPlayer sp = player(h, stone);
        BlockPos abs = h.absolutePos(stone);
        // without sneaking the click does what it did before: nothing is put down
        hold(sp, ModItems.INFUSORIA_CULTURE.get(), 3);
        clickTop(sp, abs);
        h.assertTrue(h.getBlockState(at).isAir() && sp.getMainHandItem().getCount() == 3, "no jar without sneaking: " + h.getBlockState(at));
        sp.setShiftKeyDown(true);
        clickTop(sp, abs);
        h.assertTrue(h.getBlockState(at).is(ModBlocks.CULTURE_JARS.get()) && sp.getMainHandItem().getCount() == 2, "one jar put down: " + h.getBlockState(at));
        CultureJarsBlockEntity be = jars(h, at);
        h.assertTrue(be != null && be.jars().size() == 1 && be.jars().getFirst().culture().has(ModDataComponents.CULTURE_START.get()),
                "the jar keeps a start time");
        // mixed kinds on the same block (a click on the top of the stone or on the jars)
        Item[] more = {ModItems.ARTEMIA_CULTURE.get(), ModItems.CRICKET_CULTURE.get(), ModItems.GREEN_WATER_CULTURE.get()};
        for (int i = 0; i < more.length; i++) {
            hold(sp, more[i], 1);
            if (i == 0) clickTop(sp, abs);
            else clickJar(sp, h.absolutePos(at), be.jars().size(), 0);
            h.assertTrue(be.jars().size() == i + 2 && sp.getMainHandItem().isEmpty(), "jar " + (i + 2) + " put down: " + be.jars().size());
            h.assertTrue(h.getBlockState(at).getValue(CultureJarsBlock.JARS) == i + 2, "the state counts the jars");
        }
        // a fifth is refused
        hold(sp, ModItems.ROTIFER_CULTURE.get(), 1);
        clickJar(sp, h.absolutePos(at), 4, 2);
        h.assertTrue(be.jars().size() == 4 && sp.getMainHandItem().getCount() == 1, "no fifth jar: " + be.jars().size());
        // not on the side of a block
        BlockPos side = new BlockPos(6, 1, 2);
        h.setBlock(side, Blocks.STONE);
        BlockPos sideAbs = h.absolutePos(side);
        sp.gameMode.useItemOn(sp, sp.level(), sp.getMainHandItem(), InteractionHand.MAIN_HAND,
                new BlockHitResult(Vec3.atCenterOf(sideAbs).add(0, 0, -0.5), Direction.NORTH, sideAbs, false));
        h.assertTrue(h.getBlockState(side.north()).isAir() && sp.getMainHandItem().getCount() == 1, "no jar on the side of a block");
        h.succeed();
    }

    @GameTest(template = EMPTY, batch = "bettacraft_culturejars", timeoutTicks = 100)
    public static void cultureJarsTakeOutTheClickedJar(GameTestHelper h) {
        BlockPos stone = new BlockPos(2, 1, 2), at = stone.above();
        h.setBlock(stone, Blocks.STONE);
        ServerLevel level = h.getLevel();
        h.setBlock(at, ModBlocks.CULTURE_JARS.get());
        CultureJarsBlockEntity be = jars(h, at);
        long now = level.getGameTime();
        be.add(new ItemStack(ModItems.ROTIFER_CULTURE.get()), now);
        be.add(old(ModItems.INFUSORIA_CULTURE.get(), level), now);
        be.add(new ItemStack(ModItems.FRUIT_FLY_CULTURE.get()), now);
        be.add(new ItemStack(ModItems.PHYTOPLANKTON_CULTURE.get()), now);
        h.assertTrue(h.getBlockState(at).getValue(CultureJarsBlock.JARS) == 4, "four jars");
        ServerPlayer sp = player(h, stone);
        sp.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        BlockPos abs = h.absolutePos(at);
        // jar 3 (back right) of four: the fruit flies (unripe: the culture with its start time)
        long start = be.jars().get(2).culture().get(ModDataComponents.CULTURE_START.get());
        clickJar(sp, abs, 4, 2);
        h.assertTrue(count(sp, ModItems.FRUIT_FLY_CULTURE.get()) == 1 && be.jars().size() == 3, "the clicked jar came out: " + be.jars().size());
        ItemStack got = null;
        for (int i = 0; i < sp.getInventory().getContainerSize(); i++) if (sp.getInventory().getItem(i).is(ModItems.FRUIT_FLY_CULTURE.get())) got = sp.getInventory().getItem(i);
        h.assertTrue(got != null && got.get(ModDataComponents.CULTURE_START.get()) == start, "its start time stays (its time goes on)");
        // the old infusoria ripen on the block, then come out as infusoria
        be.ripen(level);
        h.assertTrue(be.jars().get(1).ripe() && !be.jars().get(0).ripe(), "the old infusoria are ripe, the new rotifers not");
        clickJar(sp, abs, 3, 1);
        h.assertTrue(count(sp, ModItems.INFUSORIA.get()) == 1 && count(sp, ModItems.INFUSORIA_CULTURE.get()) == 0, "a ripe jar comes out as its food");
        h.assertTrue(be.jars().size() == 2 && h.getBlockState(at).getValue(CultureJarsBlock.JARS) == 2, "two jars left");
        clickJar(sp, abs, 2, 0);
        clickJar(sp, abs, 1, 0);
        h.assertTrue(h.getBlockState(at).isAir() && count(sp, ModItems.ROTIFER_CULTURE.get()) == 1 && count(sp, ModItems.PHYTOPLANKTON_CULTURE.get()) == 1,
                "the last jar out: the block is gone");
        h.succeed();
    }

    @GameTest(template = EMPTY, batch = "bettacraft_culturejars", timeoutTicks = 400)
    public static void cultureJarsNeedLightAtTheBlock(GameTestHelper h) {
        // a closed stone box around the jars: no light; infusoria ripen in the dark, artemia wait for light
        BlockPos at = new BlockPos(3, 2, 3);
        for (int dx = -1; dx <= 1; dx++) for (int dy = -1; dy <= 1; dy++) for (int dz = -1; dz <= 1; dz++)
            if (dx != 0 || dy != 0 || dz != 0) h.setBlock(at.offset(dx, dy, dz), Blocks.STONE);
        h.setBlock(at, ModBlocks.CULTURE_JARS.get());
        CultureJarsBlockEntity be = jars(h, at);
        ServerLevel level = h.getLevel();
        be.add(new ItemStack(ModItems.ARTEMIA_CULTURE.get()), level.getGameTime());
        be.add(new ItemStack(ModItems.INFUSORIA_CULTURE.get()), level.getGameTime());
        BlockPos abs = h.absolutePos(at);
        h.startSequence()
                .thenWaitUntil(() -> h.assertTrue(level.getMaxLocalRawBrightness(abs) < CultureItem.MIN_LIGHT, "dark in the box"))
                .thenExecute(() -> {
                    for (var j : be.jars()) j.culture().set(ModDataComponents.CULTURE_START.get(), level.getGameTime() - 10_000_000L);
                    be.ripen(level);
                    h.assertTrue(!be.jars().get(0).ripe() && be.jars().get(1).ripe(), "in the dark only the infusoria ripen");
                    h.assertTrue(be.waitsForLight(be.jars().get(0), level.getGameTime()), "the artemia waits for light");
                    List<String> lines = keys(InfoLines.cultureJars(InfoData.cultureJars(level, be)));
                    h.assertTrue(lines.equals(List.of("jade.bettacraft.culture_jars.light", "jade.bettacraft.culture_jars.ripe")), "the overlay lines: " + lines);
                    h.setBlock(at.east(), Blocks.GLOWSTONE);
                })
                .thenWaitUntil(() -> {
                    be.ripen(level);
                    h.assertTrue(be.jars().get(0).ripe(), "the artemia hatches in the light of the glowstone");
                })
                .thenSucceed();
    }

    @GameTest(template = EMPTY, batch = "bettacraft_culturejars", timeoutTicks = 200)
    public static void cultureJarsHopperBelowTakesTheRipe(GameTestHelper h) {
        BlockPos hopper = new BlockPos(2, 1, 2), at = hopper.above();
        h.setBlock(hopper, Blocks.HOPPER.defaultBlockState().setValue(HopperBlock.FACING, Direction.DOWN));
        h.setBlock(new BlockPos(2, 0, 2), Blocks.STONE);
        ServerLevel level = h.getLevel();
        // put down by hand on the hopper (its rim carries the jars)
        ServerPlayer sp = player(h, hopper);
        sp.setShiftKeyDown(true);
        hold(sp, ModItems.ROTIFER_CULTURE.get(), 1);
        clickTop(sp, h.absolutePos(hopper));
        CultureJarsBlockEntity be = jars(h, at);
        h.assertTrue(be != null && be.jars().size() == 1, "a jar stands on the hopper");
        be.jars().getFirst().culture().set(ModDataComponents.CULTURE_START.get(), level.getGameTime() - 10_000_000L);
        be.add(new ItemStack(ModItems.CRICKET_CULTURE.get()), level.getGameTime());
        be.ripen(level);
        h.assertTrue(be.jars().get(0).ripe() && !be.jars().get(1).ripe(), "the rotifers ripe, the crickets not");
        h.succeedWhen(() -> {
            HopperBlockEntity hb = h.getBlockEntity(hopper, HopperBlockEntity.class);
            int rot = 0, other = 0;
            for (int i = 0; i < hb.getContainerSize(); i++) {
                ItemStack s = hb.getItem(i);
                if (s.is(ModItems.ROTIFERS.get())) rot += s.getCount();
                else if (!s.isEmpty()) other++;
            }
            h.assertTrue(rot == 1, "the hopper took the ripe rotifers");
            h.assertTrue(other == 0 && be.jars().size() == 1 && !be.jars().getFirst().ripe(), "the unripe crickets stay");
            h.assertTrue(h.getBlockState(at).getValue(CultureJarsBlock.JARS) == 1, "one jar left");
        });
    }

    @GameTest(template = EMPTY, batch = "bettacraft_culturejars", timeoutTicks = 100)
    public static void cultureJarsDropWhenBroken(GameTestHelper h) {
        BlockPos stone = new BlockPos(2, 1, 2), at = stone.above();
        h.setBlock(stone, Blocks.STONE);
        h.setBlock(at, ModBlocks.CULTURE_JARS.get());
        CultureJarsBlockEntity be = jars(h, at);
        ServerLevel level = h.getLevel();
        be.add(new ItemStack(ModItems.INFUSORIA_CULTURE.get()), level.getGameTime());
        be.add(old(ModItems.ROTIFER_CULTURE.get(), level), level.getGameTime());
        be.add(new ItemStack(ModItems.CRICKET_CULTURE.get()), level.getGameTime());
        be.ripen(level);
        CompoundTag info = InfoData.block(level, h.absolutePos(at));
        h.assertTrue(info != null && info.getListOrEmpty("culture_jars").size() == 3, "the overlay data has the three jars: " + info);
        // the stone below goes: the jars fall off and drop
        h.setBlock(stone, Blocks.AIR);
        h.assertTrue(h.getBlockState(at).isAir(), "without the stone the jars cannot stand");
        AABB box = new AABB(h.absolutePos(at)).inflate(2);
        List<ItemEntity> drops = level.getEntitiesOfClass(ItemEntity.class, box);
        long infusoria = drops.stream().filter(e -> e.getItem().is(ModItems.INFUSORIA_CULTURE.get())).count();
        long green = drops.stream().filter(e -> e.getItem().is(ModItems.ROTIFERS.get())).count();
        long crickets = drops.stream().filter(e -> e.getItem().is(ModItems.CRICKET_CULTURE.get())).count();
        h.assertTrue(infusoria == 1 && green == 1 && crickets == 1, "every jar dropped (the ripe one as its food): " + drops.stream().map(e -> e.getItem().toString()).toList());
        h.succeed();
    }

    /** With the switch off: no jar is put down, standing jars rest (their time stands still) and can still be taken out. */
    @GameTest(template = EMPTY, batch = "bettacraft_culturejars_off", timeoutTicks = 100)
    public static void cultureJarsSwitchOff(GameTestHelper h) {
        boolean saved = Features.own(Feature.CULTURE_JARS);
        TestGuards.atEnd(h, () -> Features.set(Feature.CULTURE_JARS, saved));
        BlockPos stone = new BlockPos(2, 1, 2), at = stone.above();
        h.setBlock(stone, Blocks.STONE);
        h.setBlock(at, ModBlocks.CULTURE_JARS.get());
        ServerLevel level = h.getLevel();
        CultureJarsBlockEntity be = jars(h, at);
        be.add(new ItemStack(ModItems.INFUSORIA_CULTURE.get()), level.getGameTime());
        long start = be.jars().getFirst().culture().get(ModDataComponents.CULTURE_START.get());
        Features.set(Feature.CULTURE_JARS, false);
        be.ripen(level);
        h.assertTrue(be.jars().getFirst().culture().get(ModDataComponents.CULTURE_START.get()) == start + 20, "the jar rests: its time stands still");
        List<String> lines = keys(InfoLines.cultureJars(InfoData.cultureJars(level, be)));
        h.assertTrue(lines.equals(List.of("jade.bettacraft.culture_jars.off")), "the overlay says it rests: " + lines);
        ServerPlayer sp = player(h, stone);
        sp.setShiftKeyDown(true);
        BlockPos other = new BlockPos(5, 1, 2);
        h.setBlock(other, Blocks.STONE);
        hold(sp, ModItems.ARTEMIA_CULTURE.get(), 2);
        clickTop(sp, h.absolutePos(other));
        h.assertTrue(h.getBlockState(other.above()).isAir() && sp.getMainHandItem().getCount() == 2, "no jar is put down with the switch off");
        clickJar(sp, h.absolutePos(at), 1, 0);
        h.assertTrue(be.jars().size() == 1, "sneaking with an item adds nothing either");
        sp.setShiftKeyDown(false);
        sp.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        clickJar(sp, h.absolutePos(at), 1, 0);
        h.assertTrue(h.getBlockState(at).isAir() && count(sp, ModItems.INFUSORIA_CULTURE.get()) == 1, "the jar can still be taken out");
        Features.set(Feature.CULTURE_JARS, saved);
        h.succeed();
    }
}
