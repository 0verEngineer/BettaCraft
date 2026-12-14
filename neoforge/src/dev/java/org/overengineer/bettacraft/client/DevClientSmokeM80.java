package org.overengineer.bettacraft.client;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Consumer;
import java.util.function.Supplier;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BedPart;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import org.overengineer.bettacraft.aquarist.AquaristArrival;
import org.overengineer.bettacraft.aquarist.AquaristEntity;
import org.overengineer.bettacraft.aquarist.AquaristMenu;
import org.overengineer.bettacraft.aquarist.AquaristRecords;
import org.overengineer.bettacraft.client.screen.AquaristScreen;
import org.overengineer.bettacraft.client.screen.AquaristSpeciesScreen;
import org.overengineer.bettacraft.client.screen.CabinetScreen;
import org.overengineer.bettacraft.client.screen.PondScreen;
import org.overengineer.bettacraft.client.screen.ScrollBar;
import org.overengineer.bettacraft.client.screen.TankScreen;
import org.overengineer.bettacraft.command.DevShowcaseM71;
import org.overengineer.bettacraft.command.DevShowcaseM80;
import org.overengineer.bettacraft.critters.CritterGenes;
import org.overengineer.bettacraft.critters.CritterSpecies;
import org.overengineer.bettacraft.critters.TankCritters;
import org.overengineer.bettacraft.equipment.CabinetBlock;
import org.overengineer.bettacraft.pond.PondCare;
import org.overengineer.bettacraft.pond.PondMenu;
import org.overengineer.bettacraft.pond.PondPumpBlockEntity;
import org.overengineer.bettacraft.registry.ModBlocks;
import org.overengineer.bettacraft.registry.ModEntities;
import org.overengineer.bettacraft.registry.ModItems;
import org.overengineer.bettacraft.tank.TankBlock;
import org.overengineer.bettacraft.tank.TankBlockEntity;
import org.overengineer.bettacraft.tank.TankBlockItem;
import org.overengineer.bettacraft.tank.TankInhabitants;
import org.overengineer.bettacraft.tank.TankInteractions;
import org.overengineer.bettacraft.tank.TankMultiblock;
import org.overengineer.bettacraft.tank.TankStyle;
import org.overengineer.bettacraft.tank.TankUsers;
import org.overengineer.bettacraft.tankmates.TankmateSpecies;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * M80 client smoke ({@code -Psmoketestm80 [-Pm80parts=scroll,recipes,tanks]}, NeoForge and Fabric, background window; the recipe
 * part with JEI, on Fabric also {@code -Prei} / {@code -Pemi}):
 * <ul>
 *     <li>scroll: every scroll bar of our menus dragged like a player (tank: fish, small animals, users, log, breeding and the text
 *     tabs; cabinet group; pond text and animal list; aquarist tank list and species list): a press on the free track jumps there,
 *     a drag to the middle of the track lands in the middle of the list, a press on the thumb grabs it without a jump, the wheel
 *     still scrolls. Positions checked, screenshots before / after.</li>
 *     <li>recipes: one crafting recipe per material in JEI (REI / EMI by {@code RecipeViewerM80Checks} on Fabric): the cherry
 *     cabinet shows cherry planks and the cherry slab, the stone brick cabinet and the red glass tank their own.</li>
 *     <li>tanks: the client holds the tank divider at a seam of a clear tank: the red outline, the click separates it (through
 *     the client's own use path, no menu opens), the green outline; two equal stocked tanks side by side from several angles.</li>
 * </ul>
 * Screenshots {@code run/screenshots/bettacraft_m80_*.png}.
 */
final class DevClientSmokeM80 {
    private static final Logger LOGGER = LoggerFactory.getLogger("bettacraft/smoketest");

    private record Step(int delay, Runnable action) {}

    private final Minecraft mc = Minecraft.getInstance();
    private final Deque<Step> steps = new ArrayDeque<>();
    private final String parts = System.getProperty("bettacraft.smoketest.m80parts", "scroll,fit,recipes,tanks");
    private int wait, problems;
    private volatile BlockPos base, tank, cabinet, homeBasin, pairCorner, placeAt, monitor;
    private final List<BlockPos> aquaristTanks = new ArrayList<>();
    private volatile Map<String, BlockPos> ponds;
    private volatile AquaristEntity npc;
    private int oldScale;

    DevClientSmokeM80() {
        LOGGER.info("[smoketest] M80 scene, parts {}", parts);
        then(1, () -> {
            mc.getTutorial().setStep(net.minecraft.client.tutorial.TutorialSteps.NONE);
            oldScale = mc.options.guiScale().get();
            server(this::build);
        });
        then(120, () -> {
            if (base == null) problem("the scene was not built");
        });
        if (parts.contains("scroll")) {
            then(1, () -> server(this::setupAquarist)); // after the basin and the bed have their point of interest tickets
            then(5, () -> scale(4)); // the default scale of the 1280 x 960 window: the smallest menus, the most scrolling
            scrollPart();
            then(1, () -> scale(oldScale));
        }
        if (parts.contains("fit") && parts.contains("scroll")) {
            then(5, () -> scale(4));
            fitPart();
            then(1, () -> scale(oldScale));
        }
        if (parts.contains("recipes")) recipePart();
        if (parts.contains("tanks")) tanksPart();
        then(5, () -> LOGGER.info("[smoketest] M80 done: {} problem(s)", problems));
    }

    // ------------------------------------------------------------------ part scroll

    private void scrollPart() {
        // the tank menu: every tab that scrolls
        then(1, () -> near(tank));
        then(6, () -> openTank(tank));
        then(20, () -> {
            if (!(mc.gui.screen() instanceof TankScreen)) problem("no tank menu: " + mc.gui.screen());
        });
        tankArea("fish", s -> s.showFishPageForTest());
        tankArea("critters", TankScreen::showCrittersPageForTest);
        tankArea("users", s -> s.selectTabForTest(4));
        tankArea("log", s -> s.selectTabForTest(3));
        tankArea("breeding", s -> s.selectTabForTest(2));
        tankArea("devices", s -> s.selectTabForTest(7));
        closeAll();
        // the cabinet group under the tank (8 cabinets, 3 rows shown)
        then(1, () -> server(p -> click(p, cabinet, ItemStack.EMPTY)));
        then(25, () -> {
            if (!(mc.gui.screen() instanceof CabinetScreen)) problem("no cabinet menu: " + mc.gui.screen());
        });
        drag("cabinet", () -> mc.gui.screen() instanceof CabinetScreen s ? s.scrollBarForTest() : null);
        closeAll();
        // the pond (the garden pond of the M71 row): its text tabs and its animal list
        then(1, () -> openPond("garden_pump"));
        then(20, () -> {
            if (!(mc.gui.screen() instanceof PondScreen)) problem("no pond menu: " + mc.gui.screen());
        });
        for (int[] t : new int[][]{{2, 1}, {5, 0}}) {
            String name = "pond_" + (t[0] == 2 ? "animals" : "log");
            then(1, () -> {
                if (mc.gui.screen() instanceof PondScreen s) s.selectTabForTest(t[0]);
            });
            drag(name, () -> mc.gui.screen() instanceof PondScreen s ? s.scrollBarForTest() : null);
        }
        closeAll();
        // the hired aquarist: his tank list and the species list of a rearing tank
        then(1, () -> server(p -> p.teleportTo(p.level(), npc.getX() - 2, npc.getY() + 0.5, npc.getZ() - 3, java.util.Set.of(), 0F, 10F, false)));
        then(10, () -> server(p -> AquaristMenu.open(p, npc)));
        then(25, () -> {
            if (mc.gui.screen() instanceof AquaristScreen s) s.showTabForTest(2);
            else problem("no aquarist menu: " + mc.gui.screen());
        });
        drag("aquarist_tanks", () -> mc.gui.screen() instanceof AquaristScreen s ? s.scrollBarForTest() : null);
        then(1, () -> {
            if (mc.gui.screen() instanceof AquaristScreen s) {
                s.showTabForTest(1);
                s.openSpeciesForTest();
            }
        });
        then(10, () -> {
            if (!(mc.gui.screen() instanceof AquaristSpeciesScreen)) problem("no species list: " + mc.gui.screen());
        });
        drag("aquarist_species", () -> mc.gui.screen() instanceof AquaristSpeciesScreen s ? s.scrollBarForTest() : null);
        then(1, () -> mc.gui.setScreen(null));
        closeAll();
    }

    // ------------------------------------------------------------------ part fit

    /**
     * Every menu with a scroll bar (and the monitor editor) at the smallest screen: GUI scale 4 in the 1280 x 960 window is
     * 320 x 240 scaled pixels, the least Minecraft allows. The panel, every visible button and the active scroll bar lie inside
     * the screen (and the bar inside the panel). Screenshots {@code bettacraft_m80_fit_*}.
     */
    private void fitPart() {
        then(1, () -> LOGGER.info("[smoketest] M80 fit: the screen is {} x {} scaled", mc.getWindow().getGuiScaledWidth(), mc.getWindow().getGuiScaledHeight()));
        then(1, () -> near(tank));
        then(6, () -> openTank(tank));
        for (int[] t : new int[][]{{0}, {1}, {2}, {3}, {4}, {5}, {6}, {7}}) {
            then(t[0] == 0 ? 20 : 1, () -> {
                if (mc.gui.screen() instanceof TankScreen s) s.selectTabForTest(t[0]);
            });
            then(6, () -> fits("tank_tab" + t[0]));
        }
        closeAll();
        then(1, () -> server(p -> click(p, cabinet, ItemStack.EMPTY)));
        then(25, () -> fits("cabinet"));
        closeAll();
        then(1, () -> openPond("garden_pump"));
        for (int t = 0; t < PondScreen.tabCountForTest(); t++) {
            int tab = t;
            then(t == 0 ? 20 : 1, () -> {
                if (mc.gui.screen() instanceof PondScreen s) s.selectTabForTest(tab);
            });
            then(6, () -> fits("pond_tab" + tab));
        }
        closeAll();
        then(1, () -> server(p -> p.teleportTo(p.level(), npc.getX() - 2, npc.getY() + 0.5, npc.getZ() - 3, java.util.Set.of(), 0F, 10F, false)));
        then(10, () -> server(p -> AquaristMenu.open(p, npc)));
        for (int t = 0; t < 4; t++) {
            int tab = t;
            then(t == 0 ? 25 : 1, () -> {
                if (mc.gui.screen() instanceof AquaristScreen s) {
                    s.showTabForTest(tab);
                    if (tab == 2) s.selectFirstTankForTest(); // the task buttons of a selected tank
                }
            });
            then(6, () -> fits("aquarist_tab" + tab));
        }
        then(1, () -> {
            if (mc.gui.screen() instanceof AquaristScreen s) {
                s.showTabForTest(1);
                s.openSpeciesForTest();
            }
        });
        then(10, () -> fits("aquarist_species"));
        then(1, () -> mc.gui.setScreen(null));
        closeAll();
        then(1, () -> near(monitor));
        then(10, () -> mc.gui.setScreen(new org.overengineer.bettacraft.client.screen.MonitorEditorScreen(monitor)));
        then(10, () -> fits("monitor_editor"));
        then(1, () -> mc.gui.setScreen(null));
    }

    /** The open screen fits the screen: its panel, its visible buttons and fields, its active scroll bar (inside the panel too). */
    private void fits(String name) {
        Screen s = mc.gui.screen();
        if (s == null) {
            problem("fit " + name + ": no screen open");
            return;
        }
        mouseTo(-50, -50);
        int sw = s.width, sh = s.height;
        List<String> out = new ArrayList<>();
        int[] panel = null;
        for (String m : new String[]{"panelBoundsForTest", "panelBounds"}) {
            try {
                panel = (int[]) s.getClass().getMethod(m).invoke(s);
                break;
            } catch (ReflectiveOperationException ignored) {
                // the next name, or a screen without a panel (the monitor editor fills the screen)
            }
        }
        if (panel != null && (panel[0] < 0 || panel[1] < 0 || panel[0] + panel[2] > sw || panel[1] + panel[3] > sh)) {
            out.add("panel " + java.util.Arrays.toString(panel) + " outside " + sw + " x " + sh);
        }
        for (var c : s.children()) {
            if (!(c instanceof net.minecraft.client.gui.components.AbstractWidget w) || !w.visible) continue;
            if (w.getX() < 0 || w.getY() < 0 || w.getX() + w.getWidth() > sw || w.getY() + w.getHeight() > sh) {
                out.add("'" + w.getMessage().getString() + "' at " + w.getX() + "," + w.getY() + " " + w.getWidth() + "x" + w.getHeight());
            }
        }
        try {
            ScrollBar b = (ScrollBar) s.getClass().getMethod("scrollBarForTest").invoke(s);
            if (b != null && b.active()) {
                int[] r = b.boundsForTest();
                if (r[0] < 0 || r[1] < 0 || r[0] + r[2] > sw || r[1] + r[3] > sh) out.add("scroll bar " + java.util.Arrays.toString(r) + " off the screen");
                if (panel != null && (r[0] < panel[0] || r[0] + r[2] > panel[0] + panel[2])) out.add("scroll bar " + java.util.Arrays.toString(r) + " outside the panel");
            }
        } catch (ReflectiveOperationException ignored) {
            // a screen without a scroll bar
        }
        if (!out.isEmpty()) problem("fit " + name + " (" + sw + " x " + sh + "): " + out);
        else LOGGER.info("[smoketest] M80 fit {}: inside {} x {} (panel {})", name, sw, sh, panel == null ? "-" : java.util.Arrays.toString(panel));
        shot("fit_" + name);
    }

    private void tankArea(String name, Consumer<TankScreen> open) {
        then(1, () -> {
            if (mc.gui.screen() instanceof TankScreen s) open.accept(s);
        });
        drag("tank_" + name, () -> mc.gui.screen() instanceof TankScreen s ? s.scrollBarForTest() : null);
    }

    /**
     * Drags the bar of the open area like a player: a press on the free track at the far end (the thumb jumps there), a drag to
     * the middle of the track (the list follows to its middle), let go; a press on the thumb (no jump) and a drag a quarter of
     * the way back; the wheel one step. Screenshots before, after the jump and after the drag.
     */
    private void drag(String name, Supplier<ScrollBar> barOf) {
        int[] start = new int[1];
        then(8, () -> {
            mouseTo(-50, -50);
            ScrollBar b = barOf.get();
            if (b == null || !b.active()) {
                problem(name + ": no scroll bar to drag (nothing to scroll?)");
                return;
            }
            start[0] = b.valueForTest();
            shot("scroll_" + name + "_before");
        });
        then(1, () -> {
            ScrollBar b = barOf.get();
            Screen s = mc.gui.screen();
            if (b == null || !b.active() || s == null) return;
            int[] r = b.boundsForTest();
            int max = b.max();
            int value = b.valueForTest();
            int thumb = b.thumbTop(value), th = b.thumbSize();
            // the free track at the end away from the thumb
            boolean thumbLow = thumb + th / 2 > r[1] + r[3] / 2;
            double tx = r[0] + r[2] / 2.0, ty = thumbLow ? r[1] + 1 : r[1] + r[3] - 2;
            boolean took = s.mouseClicked(ev(tx, ty), false);
            int jumped = b.valueForTest();
            int thumbNow = b.thumbTop(jumped);
            boolean atEnd = thumbLow ? thumbNow <= r[1] + 1 : thumbNow + th >= r[1] + r[3] - 1;
            if (!took || !atEnd || jumped == value) {
                problem(name + ": a press on the free track did not jump there (taken " + took + ", value " + value + " -> " + jumped + " of " + max
                        + ", thumb " + thumbNow + " in " + r[1] + ".." + (r[1] + r[3]) + ")");
            }
            LOGGER.info("[smoketest] M80 {}: track press at y {} -> value {} -> {} of {}", name, (int) ty, value, jumped, max);
        });
        then(4, () -> shot("scroll_" + name + "_jumped"));
        then(1, () -> {
            ScrollBar b = barOf.get();
            Screen s = mc.gui.screen();
            if (b == null || !b.active() || s == null) return;
            int[] r = b.boundsForTest();
            int max = b.max();
            s.mouseDragged(ev(r[0] + r[2] / 2.0, r[1] + r[3] / 2.0), 0, 0);
            s.mouseReleased(ev(r[0] + r[2] / 2.0, r[1] + r[3] / 2.0));
            int mid = b.valueForTest();
            if (Math.abs(mid - max / 2.0) > Math.max(1, max * 0.1)) problem(name + ": dragged to the middle of the track, the value is " + mid + " of " + max);
            if (b.dragging()) problem(name + ": still dragging after the button was let go");
            LOGGER.info("[smoketest] M80 {}: dragged to the middle -> {} of {}", name, mid, max);
        });
        then(4, () -> shot("scroll_" + name + "_dragged"));
        then(1, () -> {
            ScrollBar b = barOf.get();
            Screen s = mc.gui.screen();
            if (b == null || !b.active() || s == null) return;
            int[] r = b.boundsForTest();
            int max = b.max(), value = b.valueForTest(), th = b.thumbSize();
            double gy = b.thumbTop(value) + th / 2.0;
            s.mouseClicked(ev(r[0] + r[2] / 2.0, gy), false);
            int pressed = b.valueForTest();
            if (pressed != value) problem(name + ": a press on the thumb moved it (" + value + " -> " + pressed + ")");
            double dy = (r[3] - th) / 4.0;
            s.mouseDragged(ev(r[0] + r[2] / 2.0, gy + dy), 0, dy);
            s.mouseReleased(ev(r[0] + r[2] / 2.0, gy + dy));
            int moved = b.valueForTest();
            // a quarter of the track down: a quarter of the list further (towards the start of a list counted from the bottom)
            double want = value + (b.thumbTop(0) > b.thumbTop(max) ? -1 : 1) * max / 4.0;
            if (Math.abs(moved - want) > Math.max(1.5, max * 0.1)) problem(name + ": the thumb dragged a quarter down: " + value + " -> " + moved + " (want about " + want + ")");
            // the wheel still scrolls (one step towards the start)
            s.mouseScrolled(r[0] - 10, r[1] + r[3] / 2.0, 0, 1);
            int wheeled = b.valueForTest();
            if (wheeled == moved && moved != 0) problem(name + ": the mouse wheel did not scroll (" + moved + ")");
            LOGGER.info("[smoketest] M80 {}: thumb press {} -> {}, quarter drag -> {} (want {}), wheel -> {}; start {}", name, value, pressed, moved, want, wheeled, start[0]);
        });
        then(4, () -> shot("scroll_" + name + "_after"));
    }

    // ------------------------------------------------------------------ part recipes

    private void recipePart() {
        boolean jei = org.overengineer.bettacraft.platform.Platform.get().isModLoaded("jei");
        boolean rei = org.overengineer.bettacraft.platform.Platform.get().isModLoaded("roughlyenoughitems");
        boolean emi = org.overengineer.bettacraft.platform.Platform.get().isModLoaded("emi");
        LOGGER.info("[smoketest] M80 recipe viewers: jei {}, rei {}, emi {}", jei, rei, emi);
        then(1, () -> mc.gui.setScreen(null));
        then(jei || rei || emi ? 200 : 1, () -> {}); // the viewers start a little after the world is joined
        record Show(String name, ItemStack stack, String slab) {}
        List<Show> shows = List.of(
                new Show("cherry_cabinet", org.overengineer.bettacraft.equipment.CabinetBlockItem.setWood(new ItemStack(ModItems.CABINET.get()),
                        Identifier.withDefaultNamespace("cherry_planks")), "minecraft:cherry_slab"),
                new Show("warped_cabinet", org.overengineer.bettacraft.equipment.CabinetBlockItem.setWood(new ItemStack(ModItems.CABINET.get()),
                        Identifier.withDefaultNamespace("warped_planks")), "minecraft:warped_slab"),
                new Show("stone_brick_cabinet", org.overengineer.bettacraft.equipment.CabinetBlockItem.setWood(new ItemStack(ModItems.CABINET.get()),
                        Identifier.withDefaultNamespace("stone_bricks")), "minecraft:stone_brick_slab"),
                new Show("red_glass_tank", TankBlockItem.of(ModItems.TANK.get(), Identifier.withDefaultNamespace("red_stained_glass"), TankStyle.TEXTURED, 1), null));
        if (jei) {
            then(1, () -> {
                if (BettaJei.runtime() == null) problem("JEI has no runtime");
            });
            then(1, () -> problems += BettaJei.check(shows.get(0).stack(), shows.get(0).slab()));
            then(1, () -> problems += BettaJei.check(shows.get(1).stack(), shows.get(1).slab()));
            then(1, () -> problems += BettaJei.check(shows.get(2).stack(), shows.get(2).slab()));
            then(1, () -> problems += BettaJei.check(shows.get(3).stack(), null));
            then(1, () -> problems += BettaJei.hidden());
            for (Show s : shows) {
                then(1, () -> BettaJei.showOutput(s.stack()));
                then(30, () -> shot("jei_" + s.name()));
            }
            then(1, () -> mc.gui.setScreen(null));
        }
        for (String viewer : new String[]{"rei", "emi"}) {
            if (viewer.equals("rei") ? !rei : !emi) continue;
            for (Show s : shows) {
                then(1, () -> problems += fabricChecks("check", viewer, s.stack(), s.slab()));
                then(1, () -> fabricChecks("open", viewer, s.stack(), s.slab()));
                then(30, () -> shot(viewer + "_" + s.name()));
                then(1, () -> mc.gui.setScreen(null));
            }
        }
    }

    /** REI and EMI live in the Fabric dev class {@code RecipeViewerM80Checks} (reflection: only there on Fabric). */
    private int fabricChecks(String what, String viewer, ItemStack stack, String slab) {
        try {
            Class<?> c = Class.forName("org.overengineer.bettacraft.client.RecipeViewerM80Checks");
            return (int) c.getDeclaredMethod(what, String.class, ItemStack.class, String.class, Logger.class).invoke(null, viewer, stack, slab, LOGGER);
        } catch (ReflectiveOperationException e) {
            LOGGER.error("[smoketest] M80 FAIL: {} {} checks threw", viewer, what, e);
            return 1;
        }
    }

    /** JEI in a class of its own: loaded only when the mod is there. */
    private static final class BettaJei {
        static mezz.jei.api.runtime.IJeiRuntime runtime() {
            return org.overengineer.bettacraft.compat.jei.BettaCraftJeiPlugin.runtime();
        }

        /** The crafting recipes JEI shows for {@code out}: exactly one, with the material's slab when given. Returns the failures. */
        static int check(ItemStack out, String slab) {
            var rt = runtime();
            if (rt == null) return 1;
            var focus = rt.getJeiHelpers().getFocusFactory().createFocus(mezz.jei.api.recipe.RecipeIngredientRole.OUTPUT, mezz.jei.api.constants.VanillaTypes.ITEM_STACK, out);
            var found = rt.getRecipeManager().createRecipeLookup(mezz.jei.api.constants.RecipeTypes.CRAFTING).limitFocus(List.of(focus)).get().toList();
            String key = org.overengineer.bettacraft.compat.RecipeViewerSubtypes.key(out);
            if (found.size() != 1) {
                LOGGER.error("[smoketest] M80 FAIL: JEI shows {} crafting recipes for {} [{}] (want 1): {}", found.size(), out, key, found.stream().map(h -> h.id().toString()).toList());
                return 1;
            }
            // ports: the display recipes are shaped recipes with optional ingredients
            if (!(found.getFirst().value() instanceof net.minecraft.world.item.crafting.ShapedRecipe shaped)) {
                LOGGER.error("[smoketest] M80 FAIL: JEI's recipe of {} [{}] is no shaped recipe: {}", out, key, found.getFirst().value());
                return 1;
            }
            var ing = shaped.getIngredients();
            if (slab != null) {
                var items = org.overengineer.bettacraft.crafting.RecipeCompat.stacks(ing.get(0));
                String got = items.size() == 1 ? net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(items.getFirst().getItem()).toString() : items.size() + " items";
                if (!slab.equals(got)) {
                    LOGGER.error("[smoketest] M80 FAIL: JEI's recipe of {} [{}] shows the slab {} (want {})", out, key, got, slab);
                    return 1;
                }
            }
            LOGGER.info("[smoketest] M80 JEI ok: {} [{}] has one recipe {}", out.getHoverName().getString(), key, found.getFirst().id());
            return 0;
        }

        /** The cabinet, stone cabinet and tank recipes themselves are hidden (their display recipes replace them). */
        static int hidden() {
            var rt = runtime();
            if (rt == null) return 1;
            var all = rt.getRecipeManager().createRecipeLookup(mezz.jei.api.constants.RecipeTypes.CRAFTING).get()
                    .filter(h -> org.overengineer.bettacraft.compat.RecipeViewerVariants.hasVariants(h.value())).toList();
            if (!all.isEmpty()) {
                LOGGER.error("[smoketest] M80 FAIL: JEI still shows the recipes {}", all.stream().map(h -> h.id().toString()).toList());
                return 1;
            }
            long shown = rt.getRecipeManager().createRecipeLookup(mezz.jei.api.constants.RecipeTypes.CRAFTING).get()
                    .filter(h -> h.id().identifier().getNamespace().equals("bettacraft") && h.id().identifier().getPath().startsWith("viewer/")).count();
            LOGGER.info("[smoketest] M80 JEI ok: the recipes themselves are hidden, {} display recipes", shown);
            return 0;
        }

        static void showOutput(ItemStack out) {
            var rt = runtime();
            if (rt == null) return;
            rt.getRecipesGui().show(rt.getJeiHelpers().getFocusFactory().createFocus(mezz.jei.api.recipe.RecipeIngredientRole.OUTPUT,
                    mezz.jei.api.constants.VanillaTypes.ITEM_STACK, out));
        }
    }

    // ------------------------------------------------------------------ part tanks

    private void tanksPart() {
        // the client holds the tank divider and points at the front glass of a clear 4 x 2 x 2 tank near the seam between its
        // second and third column: the plane is outlined red; the click separates it; the outline turns green (joins)
        then(1, () -> server(p -> p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ModItems.TANK_DIVIDER.get()))));
        then(1, () -> aimAtSeam());
        then(25, () -> {
            if (TankDividerClient.lastCells.isEmpty() || TankDividerClient.lastJoins) problem("no red outline at the seam (cells " + TankDividerClient.lastCells.size() + ", joins " + TankDividerClient.lastJoins + ")");
            else LOGGER.info("[smoketest] M80 divider: red outline over {} blocks", TankDividerClient.lastCells.size());
            shot("divider_red");
        });
        then(1, this::clientClickSeam);
        then(15, () -> shot("divider_hint"));
        then(5, () -> server(p -> {
            ServerLevel level = p.level();
            TankBlockEntity w = TankMultiblock.getController(level, placeAt), e = TankMultiblock.getController(level, placeAt.offset(2, 0, 0));
            if (w == null || e == null || w == e) problem("the client's divider click did not separate the tank");
            else if (w.getTank().memberCount() != 8 || e.getTank().memberCount() != 8) problem("separated into " + w.getTank().memberCount() + " + " + e.getTank().memberCount() + " blocks (want 8 + 8)");
            else LOGGER.info("[smoketest] M80 the client's divider click separated the tank: 8 + 8 blocks, water {} + {}", w.getTank().waterMb(), e.getTank().waterMb());
        }));
        then(1, () -> aimAtSeam());
        then(25, () -> {
            if (TankDividerClient.lastCells.isEmpty() || !TankDividerClient.lastJoins) problem("no green outline at the separated seam (cells " + TankDividerClient.lastCells.size() + ", joins " + TankDividerClient.lastJoins + ")");
            else LOGGER.info("[smoketest] M80 divider: green outline over {} blocks", TankDividerClient.lastCells.size());
            shot("divider_green");
        });
        then(1, () -> server(p -> p.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY)));
        then(1, () -> {
            hideHud(true);
            look(placeAt.getX() + 2, placeAt.getY() + 1.4, placeAt.getZ() - 3.4, 0F, 12F);
        });
        then(25, () -> shot("divider_after"));
        // the showcase pair (made with the divider, stocked afterwards), from the front, above, the side and close to the wall
        then(1, () -> look(pairCorner.getX() + 2, pairCorner.getY() + 1.4, pairCorner.getZ() - 3.4, 0F, 12F));
        then(40, () -> shot("pair_front"));
        then(1, () -> look(pairCorner.getX() + 2, pairCorner.getY() + 4.6, pairCorner.getZ() - 1.2, 0F, 70F));
        then(25, () -> shot("pair_above"));
        then(1, () -> look(pairCorner.getX() + 0.3, pairCorner.getY() + 1.9, pairCorner.getZ() - 2.4, -35F, 20F));
        then(25, () -> shot("pair_corner"));
        then(1, () -> look(pairCorner.getX() + 2, pairCorner.getY() + 1.2, pairCorner.getZ() - 1.1, 0F, 10F));
        then(25, () -> shot("pair_wall_close"));
        then(1, () -> hideHud(false));
    }

    /** The point on the front (north) glass of the divider tank just west of the seam between its x 1 and x 2 columns, lower row. */
    private Vec3 seamPoint() {
        return new Vec3(placeAt.getX() + 1.93, placeAt.getY() + 0.5, placeAt.getZ());
    }

    /** The player's eye 2.6 blocks in front of the seam point, looking straight at it. */
    private void aimAtSeam() {
        Vec3 t = seamPoint(), eye = t.add(0.3, 0.4, -2.6);
        Vec3 d = t.subtract(eye);
        float yaw = (float) Math.toDegrees(Math.atan2(-d.x, d.z));
        float pitch = (float) -Math.toDegrees(Math.atan2(d.y, Math.hypot(d.x, d.z)));
        look(eye.x, eye.y, eye.z, yaw, pitch);
    }

    /** A right-click of the client's player with the divider at the seam point (the game's own path to the server). */
    private void clientClickSeam() {
        if (mc.player == null || mc.gameMode == null) return;
        BlockPos at = placeAt.offset(1, 0, 0);
        var r = mc.gameMode.useItemOn(mc.player, InteractionHand.MAIN_HAND, new BlockHitResult(seamPoint(), Direction.NORTH, at, false));
        LOGGER.info("[smoketest] M80 client clicked the divider at {}: {}, screen {}", seamPoint(), r, mc.gui.screen());
        if (mc.gui.screen() != null) problem("the divider opened a screen: " + mc.gui.screen());
    }

    // ------------------------------------------------------------------ the scene

    private void build(ServerPlayer p) {
        ServerLevel level = p.level();
        level.getGameRules().set(net.minecraft.world.level.gamerules.GameRules.ADVANCE_TIME, false, level.getServer());
        org.overengineer.bettacraft.gametest.framework.DevTime.set(level, 6000);
        BlockPos b = p.blockPosition().offset(6, 0, 8);
        for (BlockPos q : BlockPos.betweenClosed(b.offset(-4, -1, -8), b.offset(40, 8, 12))) {
            level.setBlock(q, q.getY() < b.getY() ? Blocks.SMOOTH_STONE.defaultBlockState() : Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
        }
        UUID me = p.getUUID();
        // 1. a 4 x 2 x 2 tank on eight cabinets, many fish, small animals, users and log lines
        BlockPos t = b.offset(0, 1, 0);
        for (int x = 0; x < 4; x++)
            for (int z = 0; z < 2; z++) level.setBlock(b.offset(x, 0, z), ModBlocks.CABINET.get().defaultBlockState().setValue(CabinetBlock.FACING, Direction.NORTH), 3);
        for (int x = 0; x < 4; x++) for (int z = 0; z < 2; z++) level.setBlockAndUpdate(b.offset(x, 0, z), Block.updateFromNeighbourShapes(level.getBlockState(b.offset(x, 0, z)), level, b.offset(x, 0, z)));
        TankBlockEntity c = tank(level, t, 4, 2, 2, me);
        cabinet = b.offset(1, 0, 0);
        int fish = 0;
        for (int round = 0; round < 3 && fish < 36; round++) for (TankmateSpecies sp : TankmateSpecies.values()) {
            if (fish >= 36) break;
            var type = ModEntities.TANKMATES.get(sp);
            if (type == null || sp.marine() || sp.isLarge()) continue;
            Entity e = type.get().create(level, net.minecraft.world.entity.EntitySpawnReason.COMMAND);
            if (e == null) continue;
            e.snapTo(t.getX() + 1 + (fish % 3), t.getY() + 0.6, t.getZ() + 0.8, 0F, 0F);
            TankInhabitants.adopt(e, c);
            level.addFreshEntity(e);
            c.getTank().inhabitants().add(e.getUUID());
            if (e instanceof Mob m) SmokeFreeze.freeze(m, true);
            fish++;
        }
        CritterSpecies[] critters = {CritterSpecies.NEOCARIDINA, CritterSpecies.RAMSHORN, CritterSpecies.AMANO_SHRIMP, CritterSpecies.ZEBRA_NERITE};
        for (int i = 0; i < 24; i++) TankCritters.add(level, c, critters[i % critters.length], CritterGenes.WILD, i % 2 == 0, 30 + i);
        for (int i = 0; i < 14; i++) c.getTank().users().put(UUID.nameUUIDFromBytes(("m80user" + i).getBytes()), "Pfleger_" + (i + 1), i % 3 == 0 ? TankUsers.Role.CARETAKER : TankUsers.Role.VIEWER);
        for (int i = 0; i < 40; i++) c.getTank().addLog(level.getGameTime() - 40L * (40 - i), "log.bettacraft.aquarist.fed", "Testpfleger", String.valueOf(5 + i));
        c.markTankChanged();
        tank = t;
        // 2. the home of an aquarist (basin, chest, bed) and eight small tanks of the player around it
        BlockPos h = b.offset(12, 1, 0);
        homeBasin = h;
        level.setBlock(h, ModBlocks.BREEDING_BASIN.get().defaultBlockState(), 3);
        level.setBlock(h.east(), Blocks.CHEST.defaultBlockState(), 3);
        BlockState foot = Blocks.BED.pick(net.minecraft.world.item.DyeColor.CYAN).defaultBlockState().setValue(BedBlock.FACING, Direction.SOUTH).setValue(BedBlock.PART, BedPart.FOOT);
        level.setBlock(h.offset(0, 0, 3), foot, 3);
        level.setBlock(h.offset(0, 0, 4), foot.setValue(BedBlock.PART, BedPart.HEAD), 3);
        aquaristTanks.clear();
        for (int i = 0; i < 8; i++) {
            BlockPos at = h.offset(3 + (i % 4) * 2, 0, -3 + (i / 4) * 8);
            TankBlockEntity small = tank(level, at, 1, 1, 1, me);
            small.getTank().setName("Becken " + (i + 1));
            AquaristRecords.get(level.getServer()).noteTank(level, small);
            aquaristTanks.add(at);
        }
        // 3. the pair of equal tanks side by side (showcase), stocked, and the place where the client builds a pair itself
        BlockPos pairSpawn = b.offset(10, 0, 8); // DevShowcaseM80 puts the pair at spawn + (-9, 1, -16): north of the menu tank
        pairCorner = DevShowcaseM80.build(level, pairSpawn);
        for (BlockPos corner : DevShowcaseM80.corners(pairSpawn)) {
            TankBlockEntity pc = TankMultiblock.getController(level, corner);
            if (pc == null) {
                problem("the showcase pair has no tank at " + corner);
                continue;
            }
            for (int i = 0; i < 6; i++) TankCritters.add(level, pc, i % 2 == 0 ? CritterSpecies.NEOCARIDINA : CritterSpecies.RAMSHORN, CritterGenes.WILD, i % 3 == 0, 40);
            var type = ModEntities.TANKMATES.get(TankmateSpecies.values()[corner.equals(pairCorner) ? 0 : 1]);
            if (type != null) {
                Entity e = type.get().create(level, net.minecraft.world.entity.EntitySpawnReason.COMMAND);
                if (e != null) {
                    e.snapTo(corner.getX() + 1.0, corner.getY() + 0.8, corner.getZ() + 0.6, 90F, 0F);
                    TankInhabitants.adopt(e, pc);
                    level.addFreshEntity(e);
                    pc.getTank().inhabitants().add(e.getUUID());
                    if (e instanceof Mob m) SmokeFreeze.freeze(m, true);
                }
            }
        }
        BlockPos pa = b.offset(24, 1, 9); // clear of the aquarist's tanks (x 15..21, z -3 and 5)
        TankBlockEntity dt = tank(level, pa, 4, 2, 2, me); // the tank the client separates with the divider
        org.overengineer.bettacraft.command.DevShowcaseM80.floor(level, org.overengineer.bettacraft.tank.interior.InteriorManager.interiorLevel(level.getServer()), dt,
                Blocks.SAND.defaultBlockState());
        placeAt = pa;
        // 4. the ponds of the M71 row (the garden pond's menu)
        if (parts.contains("scroll")) {
            BlockPos pr = b.offset(-4, 0, 30);
            ponds = DevShowcaseM71.row(level, pr);
            BlockPos pump = ponds.get("garden_pump");
            if (pump != null && level.getBlockEntity(pump) instanceof PondPumpBlockEntity pb) {
                for (int i = 0; i < 30; i++) org.overengineer.bettacraft.pond.PondCare.log(level, pb, "log.bettacraft.aquarist.fed", "Testpfleger", String.valueOf(i + 1));
            }
            for (Entity e : level.getEntities((Entity) null, new AABB(Vec3.atCenterOf(pr.offset(-8, -6, -5)), Vec3.atCenterOf(pr.offset(150, 8, 32))), e -> e instanceof Mob)) {
                if (e instanceof Mob m) SmokeFreeze.freeze(m, true);
            }
        }
        // 5. a monitor for its editor
        monitor = b.offset(-2, 1, -2);
        level.setBlock(monitor, ModBlocks.MONITOR.get().defaultBlockState(), 3);
        base = b;
        LOGGER.info("[smoketest] M80 scene at {}: {} fish, aquarist tanks {}", b, fish, aquaristTanks.size());
    }

    private void setupAquarist(ServerPlayer p) {
        ServerLevel level = p.level();
        BlockPos h = homeBasin;
        npc = AquaristArrival.spawnHiredHomeless(level, p.getUUID(), p.getGameProfile().name(), Vec3.atCenterOf(h.offset(2, 0, 1)));
        npc.alwaysDay = true;
        npc.setNoAi(true);
        if (!npc.setHome(level, h, h.offset(0, 0, 4))) problem("the aquarist found no home");
        TankBlockEntity rear = TankMultiblock.getController(level, aquaristTanks.getFirst());
        if (rear != null) npc.setRearingTank(rear.getTank().id());
    }

    private static TankBlockEntity tank(ServerLevel level, BlockPos min, int sx, int sy, int sz, UUID owner) {
        List<BlockPos> blocks = new ArrayList<>();
        for (int y = 0; y < sy; y++) for (int z = 0; z < sz; z++) for (int x = 0; x < sx; x++) blocks.add(min.offset(x, y, z));
        for (BlockPos pos : blocks) {
            level.setBlock(pos, ModBlocks.TANK.get().defaultBlockState(), 3);
            if (level.getBlockEntity(pos) instanceof TankBlockEntity be) {
                be.setGlassId(Identifier.withDefaultNamespace("glass"));
                be.setStyle(TankStyle.CLEAN);
            }
        }
        for (BlockPos pos : blocks) TankMultiblock.onTankBlockAdded(level, pos, null);
        TankBlockEntity c = TankMultiblock.getController(level, min);
        TankInteractions.changeWater(level, c, (long) sx * sy * sz * 1000, 0F);
        c.getTank().setFront(Direction.NORTH);
        c.getTank().setOwner(owner);
        c.getTank().setWaterTemp(26F);
        c.getTank().setTargetTemp(26F);
        c.getTank().setWaterQuality(0.9F);
        return c;
    }

    // ------------------------------------------------------------------ helpers

    int problems() {
        return problems;
    }

    private void problem(String what) {
        problems++;
        LOGGER.error("[smoketest] M80 FAIL: {}", what);
    }

    private void near(BlockPos at) {
        look(at.getX() + 1.5, at.getY() + 2.5, at.getZ() - 3.5, 0F, 30F);
    }

    private void openTank(BlockPos at) {
        server(p -> {
            TankBlockEntity c = TankMultiblock.getController(p.level(), at);
            if (c == null) {
                problem("no tank at " + at);
                return;
            }
            org.overengineer.bettacraft.platform.Platform.get().openMenu(p, new net.minecraft.world.SimpleMenuProvider((id, inv, pl) -> new org.overengineer.bettacraft.tank.menu.TankMenu(id, inv, c),
                    net.minecraft.network.chat.Component.translatable("gui.bettacraft.tank.title")), buf -> buf.writeBlockPos(c.getBlockPos()));
        });
    }

    private void openPond(String pumpKey) {
        server(p -> {
            BlockPos pos = ponds == null ? null : ponds.get(pumpKey);
            if (pos == null || !(p.level().getBlockEntity(pos) instanceof PondPumpBlockEntity be)) {
                problem("no pond pump " + pumpKey);
                return;
            }
            p.teleportTo(p.level(), pos.getX() - 1.5, pos.getY() + 1, pos.getZ() + 0.5, java.util.Set.of(), -90F, 30F, false);
            p.setShiftKeyDown(false);
            PondCare.use(p, be);
            if (!(p.containerMenu instanceof PondMenu)) problem("the pond menu did not open");
        });
    }

    /** A right-click on the top of {@code at} with {@code stack} in the main hand, through the game's own path (server side). */
    private static void click(ServerPlayer p, BlockPos at, ItemStack stack) {
        p.setItemInHand(InteractionHand.MAIN_HAND, stack);
        p.gameMode.useItemOn(p, p.level(), p.getMainHandItem(), InteractionHand.MAIN_HAND,
                new BlockHitResult(Vec3.atCenterOf(at).add(0, 0.5, 0), Direction.UP, at, false));
    }

    private void closeAll() {
        then(1, () -> server(ServerPlayer::closeContainer));
        then(3, () -> mc.gui.setScreen(null));
    }

    private void look(double x, double eyeY, double z, float yaw, float pitch) {
        server(p -> p.teleportTo(p.level(), x, eyeY - p.getEyeHeight(), z, java.util.Set.of(), yaw, pitch, false));
    }

    private void scale(int s) {
        mc.options.guiScale().set(s);
        mc.resizeGui();
    }

    private void mouseTo(int x, int y) {
        double scale = mc.getWindow().getGuiScale();
        mc.mouseHandler.onMove(mc.getWindow().handle(), x * scale, y * scale, 0, 0); // 26.3: never the OS cursor (SDL warps it even without focus)
        try {
            for (String f : new String[]{"xpos", "ypos"}) {
                java.lang.reflect.Field fld = net.minecraft.client.MouseHandler.class.getDeclaredField(f);
                fld.setAccessible(true);
                fld.setDouble(mc.mouseHandler, f.equals("xpos") ? x * scale : y * scale);
            }
        } catch (ReflectiveOperationException e) {
            // the production runtime has other field names: the cursor position above is enough there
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
        try {
            st.action().run();
        } catch (RuntimeException | LinkageError e) {
            problems++;
            LOGGER.error("[smoketest] M80 FAIL: step threw", e);
        }
        return steps.isEmpty();
    }

    private void server(Consumer<ServerPlayer> action) {
        var server = mc.getSingleplayerServer();
        server.execute(() -> {
            try {
                action.accept(server.getPlayerList().getPlayers().getFirst());
            } catch (RuntimeException e) {
                problem("server step threw: " + e);
                LOGGER.error("[smoketest] M80 server step", e);
            }
        });
    }

    private void shot(String name) {
        Screenshot.grab(mc.gameDirectory, "bettacraft_m80_" + name + ".png", mc.gameRenderer.mainRenderTarget(), 1, c -> {});
    }

    /** Ports: a press of the left mouse button at the screen point (the input event of 1.21.9+). */
    private static net.minecraft.client.input.MouseButtonEvent ev(double x, double y) {
        return new net.minecraft.client.input.MouseButtonEvent(x, y, new net.minecraft.client.input.MouseButtonInfo(com.mojang.blaze3d.platform.InputConstants.MOUSE_BUTTON_LEFT, 0));
    }

    /** Ports (26.2+): the HUD is hidden through the gui's hud (options.hideGui is gone). */
    private void hideHud(boolean hide) {
        if (mc.gui.hud.isHidden() != hide) mc.gui.hud.toggle();
    }
}
