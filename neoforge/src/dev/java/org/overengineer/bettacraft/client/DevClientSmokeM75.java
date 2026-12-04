package org.overengineer.bettacraft.client;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.List;
import java.util.function.Consumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.overengineer.bettacraft.client.screen.SubstrateTrowelScreen;
import org.overengineer.bettacraft.command.DevShowcaseM75;
import org.overengineer.bettacraft.registry.ModBlocks;
import org.overengineer.bettacraft.registry.ModItems;
import org.overengineer.bettacraft.tank.TankBlockEntity;
import org.overengineer.bettacraft.tank.TankMultiblock;
import org.overengineer.bettacraft.tank.interior.InteriorManager;
import org.overengineer.bettacraft.tank.interior.InteriorRegion;
import org.overengineer.bettacraft.tank.interior.trowel.SubstrateTrowel;
import org.overengineer.bettacraft.tank.interior.trowel.SubstrateTrowelMenu;
import org.overengineer.bettacraft.tank.interior.trowel.TrowelData;
import org.overengineer.bettacraft.tank.interior.trowel.TrowelMode;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * M75 client smoke ({@code -Psmoketestm75}, NeoForge and Fabric, background window): the substrate trowel in a 3 x 1 x 3 tank's
 * interior. The outline of a 9x9 (cyan), a fill (the clicked block and the fill area) and of the removing trowel (orange), the
 * messages of a set and of missing material, the mixed floor (gravel 5 : sand 3 : coarse dirt 2, the handbook picture), shift +
 * mouse wheel through the real mouse handler (the mode changes, the hotbar does not), the menu en and de with a link slot's
 * tooltip (text read out, raw keys and overflow checked) and the item tooltip. Screenshots {@code run/screenshots/bettacraft_m75_*.png}.
 */
final class DevClientSmokeM75 {
    private static final Logger LOGGER = LoggerFactory.getLogger("bettacraft/smoketest");

    private record Step(int delay, Runnable action) {}

    private final Minecraft mc = Minecraft.getInstance();
    private final Deque<Step> steps = new ArrayDeque<>();
    private int wait;
    private int problems;
    private volatile BlockPos tankPos;
    private volatile InteriorRegion region;
    private int guiScale;
    private String lang;
    private int drawn0;
    private volatile int filled, bare;

    DevClientSmokeM75() {
        then(1, () -> {
            mc.getTutorial().setStep(net.minecraft.client.tutorial.TutorialSteps.NONE);
            lang = mc.options.languageCode;
            guiScale = mc.options.guiScale().get();
            org.overengineer.bettacraft.client.DevHud.setHidden(mc, true);
            server(this::build);
        });
        then(40, () -> server(p -> {
            InteriorManager.enter(p, tankPos);
            stand(p, 6, 10, 6, 24, 24);
        }));
        // 1: the outline of a 9x9 (cyan), clipped to the floor
        then(80, () -> {
            if (!InteriorManager.isInterior(mc.level)) problem("not in the interior");
            drawn0 = TrowelClient.drawn;
        });
        then(10, () -> {
            AABB b = TrowelClient.lastBox;
            if (TrowelClient.drawn <= drawn0 || b == null) problem("no outline drawn");
            else if (Math.round(b.getXsize()) != 9 || Math.round(b.getZsize()) != 9) problem("the 9x9 outline is " + b.getXsize() + " x " + b.getZsize());
            else LOGGER.info("[smoketest] M75 outline 9x9 ok: {}", b);
            shot("outline_nine");
        });
        // 2: a click: 81 floor blocks, the message
        then(1, () -> {
            org.overengineer.bettacraft.client.DevHud.setHidden(mc, false);
            server(p -> click(p, 24, 24));
        });
        then(15, () -> {
            check(SubstrateTrowel.last != null && SubstrateTrowel.last.changed() == 81, "81 floor blocks set: " + SubstrateTrowel.last);
            shot("message_set");
        });
        // 3: material missing: 4 gravel for a 9x9 of gravel
        then(1, () -> server(p -> {
            p.getInventory().clearContent();
            p.setItemInHand(InteractionHand.MAIN_HAND, linked(TrowelMode.NINE, Blocks.GRAVEL, 1));
            p.getInventory().add(new ItemStack(Items.GRAVEL, 4));
            click(p, 36, 30);
        }));
        then(15, () -> {
            check(SubstrateTrowel.last != null && SubstrateTrowel.last.outcome() == SubstrateTrowel.Outcome.PARTIAL && SubstrateTrowel.last.changed() == 8,
                    "8 of 81 with 4 gravel: " + SubstrateTrowel.last);
            shot("message_partial");
        });
        // 4: the whole floor mixed (creative), seen from above with the outline of the next 9x9: the handbook picture
        then(1, () -> server(p -> {
            p.setGameMode(GameType.CREATIVE);
            p.setItemInHand(InteractionHand.MAIN_HAND, linked(TrowelMode.FILL, Blocks.GRAVEL, 5, Blocks.SAND, 3, Blocks.COARSE_DIRT, 2));
            filled = 0; // fills of the bare floor: the 64x64 areas around the clicks cover the 48 x 48 floor together
            filled += click(p, 40, 40);
            filled += click(p, 4, 4);
            filled += click(p, 44, 4); // the two corners the 64x64 areas leave out
            filled += click(p, 4, 44);
            bare = 0;
            ServerLevel in = InteriorManager.interiorLevel(p.level().getServer());
            for (int x = 0; x < region.sizeX(); x++)
                for (int z = 0; z < region.sizeZ(); z++) {
                    var st = in.getBlockState(new BlockPos(region.originX() + x, InteriorRegion.FLOOR_Y, region.originZ() + z));
                    if (!st.getValue(org.overengineer.bettacraft.tank.interior.InteriorFloorBlock.SUBSTRATE)) {
                        if (bare++ < 6) LOGGER.info("[smoketest] M75 bare after the fills: {}/{}", x, z);
                    }
                }
            TrowelData.of(p.getMainHandItem()).withMode(TrowelMode.NINE).store(p.getMainHandItem());
            stand(p, 10, 14, 8, 22, 22);
        }));
        then(1, () -> org.overengineer.bettacraft.client.DevHud.setHidden(mc, true));
        then(60, () -> {
            check(bare == 0 && filled > 2000, "the bare floor filled: " + filled + " floor blocks set, " + bare + " left bare");
            shot("mixed_floor");
        });
        // 5: the fill outline: the clicked block and the 64x64 area
        then(1, () -> server(p -> {
            TrowelData.of(p.getMainHandItem()).withMode(TrowelMode.FILL).store(p.getMainHandItem());
            stand(p, 6, 18, 6, 24, 24);
        }));
        then(30, () -> {
            AABB b = TrowelClient.lastBox;
            check(b != null && Math.round(b.getXsize()) == 1, "the fill outline marks the clicked block: " + b);
            shot("outline_fill");
        });
        // 6: the empty trowel removes: orange outline, then a 9x9 hole down to the bare floor
        then(1, () -> server(p -> {
            p.setItemInHand(InteractionHand.MAIN_HAND, linked(TrowelMode.NINE));
            stand(p, 6, 10, 6, 24, 24);
        }));
        then(30, () -> shot("outline_remove"));
        then(1, () -> server(p -> click(p, 24, 24)));
        then(15, () -> {
            check(SubstrateTrowel.last != null && SubstrateTrowel.last.changed() == 81, "81 floor blocks cleared: " + SubstrateTrowel.last);
            BlockPos c = new BlockPos(region.originX() + 24, InteriorRegion.FLOOR_Y, region.originZ() + 24);
            var st = mc.level.getBlockState(c);
            // (the client keeps the old block entity of a floor block that stays a floor block; the model and the tint ask the state)
            check(st.is(ModBlocks.INTERIOR_FLOOR.get()) && !st.getValue(org.overengineer.bettacraft.tank.interior.InteriorFloorBlock.SUBSTRATE),
                    "the client has the cleared floor bare: " + st);
            shot("removed");
        });
        // 7: shift + mouse wheel through the mouse handler: the mode moves on, the hotbar stays
        int[] slot = new int[1];
        then(1, () -> server(p -> p.setItemInHand(InteractionHand.MAIN_HAND, linked(TrowelMode.THREE, Blocks.SAND, 1))));
        then(10, () -> {
            slot[0] = mc.player.getInventory().getSelectedSlot();
            mc.options.keyShift.setDown(true);
        });
        then(3, () -> scroll(-1));
        then(10, () -> {
            TrowelMode m = TrowelData.of(mc.player.getMainHandItem()).trowelMode();
            check(m == TrowelMode.FIVE, "shift + wheel down: 3x3 -> 5x5 (" + m + ")");
            check(mc.player.getInventory().getSelectedSlot() == slot[0], "the hotbar did not move (" + slot[0] + " -> " + mc.player.getInventory().getSelectedSlot() + ")");
            shot("wheel");
            scroll(1);
        });
        then(10, () -> {
            check(TrowelData.of(mc.player.getMainHandItem()).trowelMode() == TrowelMode.THREE, "shift + wheel up: back to 3x3");
            mc.options.keyShift.setDown(false);
        });
        then(5, () -> {
            scroll(-1); // without shift: the hotbar moves, the mode does not
        });
        then(10, () -> {
            check(TrowelData.of(mc.player.getMainHandItem()).trowelMode() == TrowelMode.THREE, "without shift the mode stays");
            check(mc.player.getInventory().getSelectedSlot() != slot[0], "without shift the wheel moves the hotbar");
            mc.player.getInventory().setSelectedSlot(slot[0]);
        });
        // 8: the menu en and de, a link slot's tooltip, the item tooltip
        for (String code : List.of("en_us", "de_de")) {
            then(1, () -> {
                mouseTo(0, 0); // no tooltip in the plain menu picture
                language(code);
                scale(4);
                org.overengineer.bettacraft.client.DevHud.setHidden(mc, false);
                server(p -> {
                    p.setItemInHand(InteractionHand.MAIN_HAND, DevShowcaseM75.trowel());
                    p.getInventory().add(new ItemStack(Items.GRAVEL, 64));
                    p.getInventory().add(new ItemStack(Items.SAND, 32));
                    ModItems.SUBSTRATE_TROWEL.get().use(p.level(), p, InteractionHand.MAIN_HAND);
                });
            });
            then(20, () -> {
                if (!(mc.gui.screen() instanceof SubstrateTrowelScreen s)) {
                    problem("no trowel screen (" + code + "): " + mc.gui.screen());
                    return;
                }
                readOut(code, s);
                shot(code + "_menu");
                hover(s, 0);
            });
            then(5, () -> shot(code + "_menu_tooltip"));
            then(1, () -> {
                server(ServerPlayer::closeContainer);
                mc.gui.setScreen(null);
            });
            then(5, () -> {});
        }
        then(1, () -> {
            language(lang);
            scale(guiScale);
            org.overengineer.bettacraft.client.DevHud.setHidden(mc, false);
            server(p -> {
                p.setGameMode(GameType.CREATIVE);
                var reach = p.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.BLOCK_INTERACTION_RANGE);
                if (reach != null) reach.setBaseValue(reach.getAttribute().value().getDefaultValue());
                InteriorManager.leave(p);
            });
        });
        then(20, () -> LOGGER.info("[smoketest] M75 done: {} problem(s)", problems));
    }

    int problems() {
        return problems;
    }

    // ------------------------------------------------------------------ the scene

    private void build(ServerPlayer p) {
        ServerLevel level = p.level();
        level.getGameRules().set(net.minecraft.world.level.gamerules.GameRules.ADVANCE_TIME, false, level.getServer());
        org.overengineer.bettacraft.gametest.framework.DevTime.set(level, 6000);
        BlockPos base = p.blockPosition().offset(4, 0, 6);
        for (int x = 0; x < 3; x++)
            for (int z = 0; z < 3; z++) {
                BlockPos q = base.offset(x, 0, z);
                level.setBlockAndUpdate(q, ModBlocks.TANK.get().defaultBlockState());
                TankMultiblock.onTankBlockAdded(level, q, null);
            }
        TankBlockEntity c = TankMultiblock.getController(level, base);
        if (c == null) {
            problem("no tank");
            return;
        }
        region = InteriorManager.ensureRegion(level, c);
        tankPos = base;
        p.setGameMode(GameType.SURVIVAL);
        // the views look at the floor from a few blocks away: the reach of the scene's player covers them
        var reach = p.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.BLOCK_INTERACTION_RANGE);
        if (reach != null) reach.setBaseValue(48);
        p.getAbilities().mayfly = true;
        p.getAbilities().flying = true;
        p.onUpdateAbilities();
        p.getInventory().clearContent();
        p.setItemInHand(InteractionHand.MAIN_HAND, linked(TrowelMode.NINE, Blocks.GRAVEL, 5, Blocks.SAND, 3, Blocks.COARSE_DIRT, 2));
        for (Item it : new Item[]{Items.GRAVEL, Items.SAND, Items.COARSE_DIRT}) p.getInventory().add(new ItemStack(it, 64));
        LOGGER.info("[smoketest] M75 scene: tank at {}, region {} ({} x {})", base, region.id(), region.sizeX(), region.sizeZ());
    }

    private static ItemStack linked(TrowelMode mode, Object... blockWeight) {
        ItemStack t = new ItemStack(ModItems.SUBSTRATE_TROWEL.get());
        List<TrowelData.Link> links = new java.util.ArrayList<>();
        for (int i = 0; i < blockWeight.length; i += 2) {
            links.add(new TrowelData.Link(net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey((net.minecraft.world.level.block.Block) blockWeight[i]),
                    (Integer) blockWeight[i + 1]));
        }
        TrowelData.EMPTY.withLinks(links, DevShowcaseM75.SEED).withMode(mode).store(t);
        return t;
    }

    private int click(ServerPlayer p, int lx, int lz) {
        if (region == null) return 0;
        return SubstrateTrowel.apply(p, hand(), new BlockPos(region.originX() + lx, InteriorRegion.FLOOR_Y, region.originZ() + lz)).changed();
    }

    private static InteractionHand hand() {
        return InteractionHand.MAIN_HAND;
    }

    /** The player in the interior at local (x, eye height y above the floor, z), looking at the floor block (tx, tz). */
    private void stand(ServerPlayer p, double x, double eyeY, double z, int tx, int tz) {
        ServerLevel in = InteriorManager.interiorLevel(p.level().getServer());
        if (in == null || region == null) return;
        Vec3 eye = new Vec3(region.originX() + x, InteriorRegion.FLOOR_Y + 1 + eyeY, region.originZ() + z);
        Vec3 target = new Vec3(region.originX() + tx + 0.5, InteriorRegion.FLOOR_Y + 1, region.originZ() + tz + 0.5);
        Vec3 d = target.subtract(eye);
        float yaw = (float) Math.toDegrees(Math.atan2(-d.x, d.z));
        float pitch = (float) -Math.toDegrees(Math.atan2(d.y, Math.hypot(d.x, d.z)));
        p.teleportTo(in, eye.x, eye.y - p.getEyeHeight(), eye.z, java.util.Set.of(), yaw, pitch, false);
    }

    /** The real mouse handler's scroll (as the wheel turns): the loader's hook decides whether the hotbar moves. */
    private void scroll(double dy) {
        try {
            java.lang.reflect.Method m = null;
            for (java.lang.reflect.Method x : net.minecraft.client.MouseHandler.class.getDeclaredMethods()) {
                if (x.getName().equals("onScroll") && x.getParameterCount() == 3) m = x;
            }
            if (m == null) throw new NoSuchMethodException("MouseHandler.onScroll");
            m.setAccessible(true);
            m.invoke(mc.mouseHandler, mc.getWindow().handle(), 0.0, dy);
        } catch (ReflectiveOperationException e) {
            problem("no mouse handler scroll: " + e);
        }
    }

    /** Puts the mouse over link slot {@code i} of the screen (the tooltip shows at the next frame). */
    private void hover(SubstrateTrowelScreen s, int i) {
        double scale = mc.getWindow().getGuiScale();
        int x = (mc.getWindow().getGuiScaledWidth() - SubstrateTrowelMenu.WIDTH) / 2 + SubstrateTrowelMenu.linkX(i) + 8;
        int y = (mc.getWindow().getGuiScaledHeight() - SubstrateTrowelMenu.HEIGHT) / 2 + SubstrateTrowelMenu.LINK_Y + 8;
        mouseTo(x * scale, y * scale);
    }

    private void mouseTo(double px, double py) {
        try {
            for (String f : new String[]{"xpos", "ypos"}) {
                java.lang.reflect.Field fld = net.minecraft.client.MouseHandler.class.getDeclaredField(f);
                fld.setAccessible(true);
                fld.setDouble(mc.mouseHandler, f.equals("xpos") ? px : py);
            }
        } catch (ReflectiveOperationException e) {
            LOGGER.warn("[smoketest] M75 cannot move the mouse: {}", e.toString());
        }
    }

    /** The menu's texts read out: the mode button, the link tooltips, the item tooltip; no raw keys, nothing wider than its room. */
    private void readOut(String code, SubstrateTrowelScreen s) {
        for (int i = 0; i < SubstrateTrowelMenu.LINKS; i++) {
            List<Component> tip = s.linkTooltip(i);
            StringBuilder b = new StringBuilder();
            for (Component c : tip) b.append(c.getString()).append(" | ");
            LOGGER.info("[smoketest] M75 {} link slot {}: {}", code, i, b);
            rawKeys(code + " link slot " + i, b.toString());
        }
        for (var w : s.children()) {
            if (w instanceof net.minecraft.client.gui.components.AbstractWidget aw && aw.visible) {
                String text = aw.getMessage().getString();
                int width = mc.font.width(aw.getMessage());
                LOGGER.info("[smoketest] M75 {} button '{}' {} px of {}", code, text, width, aw.getWidth());
                if (width > aw.getWidth() - 2) problem(code + ": the button text '" + text + "' is wider than the button (" + width + " > " + aw.getWidth() + ")");
                rawKeys(code + " button", text);
            }
        }
        for (String key : new String[]{"gui.bettacraft.trowel.hint", "gui.bettacraft.trowel.hint_empty", "gui.bettacraft.trowel.drag"}) {
            String t = Component.translatable(key).getString();
            rawKeys(code + " " + key, t);
            // the hint: two lines at 0.75 next to the mode button, the drag hint three lines at 0.75 over the panel
            boolean drag = key.endsWith("drag");
            int room = drag ? (int) ((SubstrateTrowelMenu.WIDTH - 16) / 0.75F) : (int) ((SubstrateTrowelMenu.WIDTH - 98) / 0.75F);
            int lines = mc.font.split(Component.translatable(key), room).size(), max = drag ? 3 : 2;
            LOGGER.info("[smoketest] M75 {} {}: {} line(s): {}", code, key, lines, t);
            if (lines > max) problem(code + ": " + key + " needs " + lines + " lines (room for " + max + ")");
        }
        ItemStack stack = mc.player.getMainHandItem();
        List<Component> lines = stack.getTooltipLines(net.minecraft.world.item.Item.TooltipContext.of(mc.level), mc.player, TooltipFlag.NORMAL);
        for (Component c : lines) {
            LOGGER.info("[smoketest] M75 {} item tooltip: {}", code, c.getString());
            rawKeys(code + " item tooltip", c.getString());
        }
        if (lines.size() < 6) problem(code + ": the item tooltip has only " + lines.size() + " lines");
    }

    private void rawKeys(String where, String text) {
        if (text.contains("bettacraft.") || text.contains("trowel.")) problem(where + " shows a raw key: " + text);
    }

    // ------------------------------------------------------------------ helpers

    private void check(boolean ok, String what) {
        if (ok) LOGGER.info("[smoketest] M75 ok: {}", what);
        else problem(what);
    }

    private void problem(String what) {
        problems++;
        LOGGER.error("[smoketest] M75 FAIL: {}", what);
    }

    private void language(String code) {
        mc.options.languageCode = code;
        mc.getLanguageManager().setSelected(code);
        mc.getLanguageManager().onResourceManagerReload(mc.getResourceManager());
        if (mc.gui.screen() != null) mc.gui.screen().resize(mc.getWindow().getGuiScaledWidth(), mc.getWindow().getGuiScaledHeight());
    }

    private void scale(int s) {
        mc.options.guiScale().set(s);
        mc.resizeGui();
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
        Screenshot.grab(mc.gameDirectory, "bettacraft_m75_" + name + ".png", mc.gameRenderer.mainRenderTarget(), 1, c -> {});
    }
}
