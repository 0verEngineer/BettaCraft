package org.overengineer.bettacraft.client;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.List;
import java.util.function.Consumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import org.overengineer.bettacraft.command.DevShowcaseM796;
import org.overengineer.bettacraft.food.CultureJarsBlockEntity;
import org.overengineer.bettacraft.food.CultureJarsLayout;
import org.overengineer.bettacraft.registry.ModBlocks;
import org.overengineer.bettacraft.registry.ModDataComponents;
import org.overengineer.bettacraft.registry.ModItems;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * M79.6 client smoke, culture jars ({@code -Psmoketestm796cult}, NeoForge and Fabric, background window): a shelf of stone bricks with
 * one to four jars per block, every kind fresh and ripe side by side, a hopper under ripe and fresh jars. Pictures from the front,
 * close up and from above; a jar put down by the player's sneak click and one taken out by a click on it (the client's copy follows);
 * the tooltip of a started culture in the inventory (time left, how to put it down), English and German.
 * Screenshots {@code run/screenshots/bettacraft_m796cult_*.png}.
 */
final class DevClientSmokeM796Cult {
    private static final Logger LOGGER = LoggerFactory.getLogger("bettacraft/smoketest");

    private record Step(int delay, Runnable action) {}

    private final Minecraft mc = Minecraft.getInstance();
    private final Deque<Step> steps = new ArrayDeque<>();
    private int wait;
    private int problems;
    private volatile BlockPos base;
    private String lang;

    DevClientSmokeM796Cult() {
        then(1, () -> {
            mc.getTutorial().setStep(net.minecraft.client.tutorial.TutorialSteps.NONE);
            lang = mc.options.languageCode;
            server(p -> org.overengineer.bettacraft.gametest.framework.DevTime.set(p.level(), 6000));
            server(this::build);
        });
        then(80, () -> {
            if (base == null) problem("the scene was not built");
        });
        then(1, () -> {
            org.overengineer.bettacraft.client.DevHud.setHidden(mc, true);
            look(base.getX() + 4.5, base.getY() + 1.6, base.getZ() - 3.2, 0F, 22F);
        });
        then(40, () -> {
            checkClient(0, 1, false);
            checkClient(1, 1, true);
            checkClient(6, 4, false);
            checkClient(7, 4, true);
            shot("shelf");
        });
        then(1, () -> look(base.getX() + 6.5, base.getY() + 0.9, base.getZ() - 1.1, 0F, 25F));
        then(30, () -> shot("close_four"));
        then(1, () -> look(base.getX() + 2.5, base.getY() + 1.0, base.getZ() - 1.1, 0F, 25F));
        then(30, () -> shot("close_two_three"));
        then(1, () -> look(base.getX() + 4.5, base.getY() + 3.0, base.getZ() + 0.5, 0F, 90F));
        then(30, () -> shot("above"));
        then(1, () -> look(base.getX() + 10.0, base.getY() + 1.0, base.getZ() - 1.4, 0F, 25F));
        then(30, () -> {
            shot("hopper");
            BlockPos h = base.offset(9, -1, 0);
            if (mc.level != null && mc.level.getBlockEntity(h) instanceof net.minecraft.world.level.block.entity.HopperBlockEntity hb) {
                int n = 0;
                for (int i = 0; i < hb.getContainerSize(); i++) n += hb.getItem(i).getCount();
                LOGGER.info("[smoketest] M79.6 cult the hopper holds {} items (client copy may lag)", n);
            }
        });
        // a jar put down with the player's sneak click (on the free block), then the third of four taken out by a click on it
        then(1, () -> server(p -> {
            BlockPos free = base.offset(0, -1, 2);
            p.level().setBlockAndUpdate(free, Blocks.STONE_BRICKS.defaultBlockState());
            p.setShiftKeyDown(true);
            click(p, free, 8, 8, 1.0, new ItemStack(ModItems.ARTEMIA_CULTURE.get(), 2));
            click(p, free.above(), 8, 8, CultureJarsLayout.HEIGHT / 16.0, p.getMainHandItem());
            p.setShiftKeyDown(false);
            if (!(p.level().getBlockEntity(free.above()) instanceof CultureJarsBlockEntity be) || be.jars().size() != 2)
                problem("the sneak clicks did not put two jars down");
            BlockPos four = base.offset(6, 0, 0);
            double[] c = CultureJarsLayout.center(4, 2);
            p.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY); // (creative: the cultures of the sneak clicks are still in the hand)
            int before = count(p, ModItems.ARTEMIA_CULTURE.get());
            click(p, four, c[0], c[1], CultureJarsLayout.HEIGHT / 16.0, ItemStack.EMPTY);
            if (count(p, ModItems.ARTEMIA_CULTURE.get()) != before + 1) problem("the click on the third jar did not take out the artemia");
        }));
        then(20, () -> {
            if (!(mc.level.getBlockEntity(base.offset(6, 0, 0)) instanceof CultureJarsBlockEntity be) || be.jars().size() != 3)
                problem("the client still shows four jars after one was taken out");
            if (!(mc.level.getBlockEntity(base.offset(0, 0, 2)) instanceof CultureJarsBlockEntity be2) || be2.jars().size() != 2)
                problem("the client does not show the two jars put down");
        });
        then(1, () -> look(base.getX() + 3.5, base.getY() + 1.4, base.getZ() - 1.6, 0F, 30F));
        then(30, () -> shot("after_clicks"));
        // the tooltip of a started culture (half way): the time left and how to put it down
        then(1, () -> server(p -> {
            ItemStack s = new ItemStack(ModItems.ARTEMIA_CULTURE.get(), 3);
            s.set(ModDataComponents.CULTURE_START.get(), p.level().getGameTime() - 12_000L);
            p.getInventory().setItem(0, s);
            p.getInventory().setSelectedSlot(0);
            p.setGameMode(net.minecraft.world.level.GameType.SURVIVAL); // the survival inventory (the creative one has other slots)
        }));
        then(10, () -> {
            org.overengineer.bettacraft.client.DevHud.setHidden(mc, false);
            tooltip("en");
            mc.gui.setScreen(new InventoryScreen(mc.player));
        });
        then(10, () -> hoverHotbar0());
        then(10, () -> shot("tooltip_en"));
        then(1, () -> quickLanguage("de_de"));
        then(20, () -> {
            tooltip("de");
            hoverHotbar0();
        });
        then(10, () -> shot("tooltip_de"));
        then(1, () -> {
            quickLanguage(lang);
            mc.gui.setScreen(null);
            server(p -> p.setGameMode(net.minecraft.world.level.GameType.CREATIVE));
        });
        then(5, () -> LOGGER.info("[smoketest] M79.6 cult done, {} problems", problems));
    }

    // ------------------------------------------------------------------ the scene

    private void build(ServerPlayer p) {
        ServerLevel level = p.level();
        BlockPos b = p.blockPosition().offset(-3, 0, 5);
        for (BlockPos q : BlockPos.betweenClosed(b.offset(-3, -2, -6), b.offset(14, 6, 5)))
            level.setBlock(q, q.getY() < b.getY() - 1 ? Blocks.SMOOTH_STONE.defaultBlockState() : Blocks.AIR.defaultBlockState(), 2);
        DevShowcaseM796.build(level, b);
        base = b;
    }

    /** The client's copy of the jars at shelf block {@code i}: {@code n} jars, ripe or not. */
    private void checkClient(int i, int n, boolean ripe) {
        if (!(mc.level.getBlockEntity(base.offset(i, 0, 0)) instanceof CultureJarsBlockEntity be)) {
            problem("no jars on the client at shelf block " + i);
            return;
        }
        if (be.jars().size() != n) problem("shelf block " + i + ": " + be.jars().size() + " jars on the client, want " + n);
        else if (be.jars().getFirst().ripe() != ripe) problem("shelf block " + i + ": the first jar ripe " + be.jars().getFirst().ripe() + ", want " + ripe);
        if (mc.level.getBlockState(base.offset(i, 0, 0)).getBlock() != ModBlocks.CULTURE_JARS.get()) problem("no jars block at " + i);
    }

    private void tooltip(String which) {
        ItemStack s = mc.player.getInventory().getItem(0);
        List<Component> lines = s.getTooltipLines(net.minecraft.world.item.Item.TooltipContext.of(mc.level), mc.player, TooltipFlag.NORMAL);
        List<String> text = lines.stream().map(Component::getString).toList();
        LOGGER.info("[smoketest] M79.6 cult tooltip ({}): {}", which, text);
        String left = which.equals("de") ? "Reif in " : "Ripe in ";
        String place = which.equals("de") ? "stellt das Glas hin" : "puts the jar down";
        if (text.stream().noneMatch(t -> t.startsWith(left) && t.contains("(") && !t.contains("tooltip."))) problem("no time left in the tooltip (" + which + "): " + text);
        if (text.stream().noneMatch(t -> t.startsWith(place))) problem("no placing hint in the tooltip (" + which + "): " + text);
    }

    private void hoverHotbar0() {
        if (!(mc.gui.screen() instanceof InventoryScreen)) return;
        int left = (mc.getWindow().getGuiScaledWidth() - 176) / 2, top = (mc.getWindow().getGuiScaledHeight() - 166) / 2;
        mouseTo(left + 8 + 8, top + 142 + 8);
    }

    private static int count(ServerPlayer p, Item item) {
        int n = 0;
        for (int i = 0; i < p.getInventory().getContainerSize(); i++) if (p.getInventory().getItem(i).is(item)) n += p.getInventory().getItem(i).getCount();
        return n;
    }

    /** A right-click at pixel ({@code px}, {@code pz}) of the top of {@code at} with {@code stack} in the main hand, the game's own path. */
    private static void click(ServerPlayer p, BlockPos at, double px, double pz, double top, ItemStack stack) {
        p.setItemInHand(InteractionHand.MAIN_HAND, stack);
        p.gameMode.useItemOn(p, p.level(), p.getMainHandItem(), InteractionHand.MAIN_HAND,
                new BlockHitResult(new Vec3(at.getX() + px / 16.0, at.getY() + top, at.getZ() + pz / 16.0), Direction.UP, at, false));
    }

    // ------------------------------------------------------------------ helpers

    int problems() {
        return problems;
    }

    private void problem(String what) {
        problems++;
        LOGGER.error("[smoketest] M79.6 cult FAIL: {}", what);
    }

    private void look(double x, double eyeY, double z, float yaw, float pitch) {
        server(p -> p.teleportTo(p.level(), x, eyeY - p.getEyeHeight(), z, java.util.Set.of(), yaw, pitch, false));
    }

    private void quickLanguage(String code) {
        mc.options.languageCode = code;
        mc.getLanguageManager().setSelected(code);
        mc.getLanguageManager().onResourceManagerReload(mc.getResourceManager());
        if (mc.gui.screen() != null) mc.gui.screen().resize(mc.getWindow().getGuiScaledWidth(), mc.getWindow().getGuiScaledHeight());
    }

    private void mouseTo(int x, int y) {
        double scale = mc.getWindow().getGuiScale();
        mc.mouseHandler.onMove(mc.getWindow().handle(), x * scale, y * scale, 0, 0); // M52e: never the OS cursor (SDL warps it even without focus)
        try {
            for (String f : new String[]{"xpos", "ypos"}) {
                java.lang.reflect.Field fld = net.minecraft.client.MouseHandler.class.getDeclaredField(f);
                fld.setAccessible(true);
                fld.setDouble(mc.mouseHandler, f.equals("xpos") ? x * scale : y * scale);
            }
        } catch (ReflectiveOperationException e) {
            LOGGER.warn("[smoketest] M79.6 cult could not move the mouse: {}", e.toString());
        }
    }

    private void then(int delay, Runnable action) {
        steps.add(new Step(delay, action));
    }

    boolean tick() {
        if (mc.player != null && !steps.isEmpty()) {
            mc.player.getAbilities().flying = true;
            mc.player.setDeltaMovement(Vec3.ZERO);
        }
        if (mc.gui.screen() instanceof net.minecraft.client.gui.screens.PauseScreen) mc.gui.setScreen(null);
        mc.gui.toastManager().clear();
        if (steps.isEmpty()) return true;
        Step st = steps.peek();
        if (wait < st.delay()) {
            wait++;
            return false;
        }
        steps.poll();
        wait = 0;
        st.action().run();
        return steps.isEmpty();
    }

    private void server(Consumer<ServerPlayer> action) {
        var server = mc.getSingleplayerServer();
        server.execute(() -> action.accept(server.getPlayerList().getPlayers().getFirst()));
    }

    private void shot(String name) {
        Screenshot.grab(mc.gameDirectory, "bettacraft_m796cult_" + name + ".png", mc.gameRenderer.mainRenderTarget(), 1, c -> {});
    }
}
