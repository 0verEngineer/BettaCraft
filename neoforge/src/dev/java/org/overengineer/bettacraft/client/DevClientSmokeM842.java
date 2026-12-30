package org.overengineer.bettacraft.client;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.function.Consumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import org.overengineer.bettacraft.aquarist.AquaristEntity;
import org.overengineer.bettacraft.aquarist.AquaristFood;
import org.overengineer.bettacraft.aquarist.AquaristTask;
import org.overengineer.bettacraft.aquarist.AquaristWork;
import org.overengineer.bettacraft.food.FoodBenchBlock;
import org.overengineer.bettacraft.registry.ModBlocks;
import org.overengineer.bettacraft.registry.ModItems;
import org.overengineer.bettacraft.tank.TankBlockEntity;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * M84.2 client smoke ({@code -Psmoketestm842 [-Pm842parts=items,furnace,water,aquarist,doors,jei]}, NeoForge and Fabric, background
 * window). Parts:
 * <ul>
 * <li>{@code items}: the bottle and the bucket of salt, the water canister (half full), fruit flies and yeast in the inventory with a
 * tooltip.</li>
 * <li>{@code furnace}: 16 salt water bottles boiled in a furnace: 16 bottles of salt in its output, nothing on top (the old furnace
 * rule left 15 bottles there); a bucket of salt in a crafting grid gives 4 sea salt.</li>
 * <li>{@code water}: a swamp pool: a normal click gives plain water (the hint), sneaking swamp water; a stack of bottles brings daphnia
 * with every bottle (chance 1 for the picture).</li>
 * <li>{@code aquarist}: an aquarist whose tank lost water (tops it up: the tank menu's water target), a larva tub in a basement 6
 * blocks below his workplace with a ladder (his range), a composter, and the exact message when no food suits the tank.</li>
 * <li>{@code paludarium} (after {@code aquarist}, his workplace): a paludarium and a terrarium with a pool topped up by him from every
 * source (automatic, the menu's target, a level sensor, the fill mark): the land stays dry; pictures from outside and the water tab
 * (English and German at GUI scale 4 for the handbook).</li>
 * <li>{@code canister}: the water canister set down as a block, bottles filled from it, the crafting grid (bottles filled, bottles
 * poured in).</li>
 * <li>{@code doors}: an open door on his way is shut behind him.</li>
 * <li>{@code jei} (NeoForge with JEI): the recipes of betta pellets (any protein) and of a bucket of salt.</li>
 * <li>{@code viewers} (F21 a, both loaders): the page "Water Canister and Bottles" of every loaded recipe viewer (JEI; REI with
 * {@code -Prei}, EMI with {@code -Pemi}): its six examples read through the viewer's API and compared with the real recipe
 * ({@code RecipeViewerCanisterChecks}), a picture of the page.</li>
 * </ul>
 * Screenshots {@code run/screenshots/bettacraft_m842_*.png}.
 */
final class DevClientSmokeM842 {
    private static final Logger LOGGER = LoggerFactory.getLogger("bettacraft/smoketest");

    private record Step(int delay, Runnable action) {}

    private final Minecraft mc = Minecraft.getInstance();
    private final Deque<Step> steps = new ArrayDeque<>();
    private final Set<String> parts;
    private int wait;
    private int problems;
    private volatile BlockPos base;
    private volatile java.util.UUID aquarist;
    private volatile net.minecraft.world.level.block.entity.AbstractFurnaceBlockEntity furnaceBe;
    private volatile BlockPos aquaristBase;

    DevClientSmokeM842() {
        parts = new LinkedHashSet<>(List.of(System.getProperty("bettacraft.smoketest.m842parts", "items,furnace,water,aquarist,paludarium,canister,doors,jei,viewers").split(",")));
        then(1, () -> {
            mc.getTutorial().setStep(net.minecraft.client.tutorial.TutorialSteps.NONE);
            mc.options.guiScale().set(2);
            mc.resizeGui();
            server(p -> {
                org.overengineer.bettacraft.gametest.framework.DevTime.set(p.level(), 6000);
                p.level().getGameRules().set(net.minecraft.world.level.gamerules.GameRules.ADVANCE_TIME, false, p.level().getServer());
                p.setGameMode(net.minecraft.world.level.GameType.SURVIVAL);
                p.getAbilities().mayfly = true;
                p.onUpdateAbilities();
            });
        });
        if (parts.contains("items")) items();
        if (parts.contains("furnace")) furnace();
        if (parts.contains("water")) water();
        if (parts.contains("aquarist")) aquarist();
        if (parts.contains("paludarium")) paludarium();
        if (parts.contains("canister")) canister();
        if (parts.contains("doors")) doors();
        if (parts.contains("jei")) jei();
        if (parts.contains("viewers")) viewers();
        then(1, () -> server(p -> p.setGameMode(net.minecraft.world.level.GameType.CREATIVE)));
    }

    // ------------------------------------------------------------------ helpers

    private static void clear(ServerLevel level, BlockPos from, BlockPos to, int floorY) {
        for (BlockPos q : BlockPos.betweenClosed(from, to))
            level.setBlock(q, q.getY() < floorY ? Blocks.SMOOTH_STONE.defaultBlockState() : Blocks.AIR.defaultBlockState(), 2);
    }

    private void look(Vec3 eye, Vec3 at) {
        server(p -> {
            p.teleportTo(p.level(), eye.x, eye.y - p.getEyeHeight(), eye.z, java.util.Set.of(), p.getYRot(), p.getXRot(), false);
            p.lookAt(net.minecraft.commands.arguments.EntityAnchorArgument.Anchor.EYES, at);
        });
    }

    /** A picture from {@code eye} towards {@code at}, both relative to {@link #base}. */
    private void view(String name, double ex, double ey, double ez, double ax, double ay, double az) {
        then(1, () -> look(Vec3.atLowerCornerOf(base).add(ex, ey, ez), Vec3.atLowerCornerOf(base).add(ax, ay, az)));
        then(25, () -> shot(name));
    }

    private void mouseTo(int x, int y) {
        double scale = mc.getWindow().getGuiScale();
        mc.mouseHandler.onMove(mc.getWindow().handle(), x * scale, y * scale, 0, 0); // never the OS cursor (SDL)
        try {
            for (String f : new String[]{"xpos", "ypos"}) {
                java.lang.reflect.Field fld = net.minecraft.client.MouseHandler.class.getDeclaredField(f);
                fld.setAccessible(true);
                fld.setDouble(mc.mouseHandler, f.equals("xpos") ? x * scale : y * scale);
            }
        } catch (ReflectiveOperationException e) {
            LOGGER.warn("[smoketest] cannot move the mouse: {}", e.toString());
        }
    }

    private static int count(ServerPlayer p, net.minecraft.world.item.Item item) {
        int n = 0;
        for (int i = 0; i < p.getInventory().getContainerSize(); i++) if (p.getInventory().getItem(i).is(item)) n += p.getInventory().getItem(i).getCount();
        return n;
    }

    // ------------------------------------------------------------------ items

    private void items() {
        then(1, () -> server(p -> {
            p.getInventory().clearContent();
            p.getInventory().setItem(0, new ItemStack(ModItems.SALT_BOTTLE.get(), 4));
            p.getInventory().setItem(1, new ItemStack(ModItems.SALT_BUCKET.get(), 2));
            ItemStack can = new ItemStack(ModItems.WATER_CANISTER.get());
            org.overengineer.bettacraft.containers.WaterCanisterItem.set(can, 1000, org.overengineer.bettacraft.containers.WaterFill.Kind.PLAIN);
            p.getInventory().setItem(2, can);
            p.getInventory().setItem(3, new ItemStack(ModItems.FRUIT_FLIES.get(), 6));
            p.getInventory().setItem(4, new ItemStack(ModItems.YEAST.get(), 8));
            p.getInventory().setItem(5, new ItemStack(ModItems.SEA_SALT.get(), 4));
        }));
        then(20, () -> mc.gui.setScreen(new net.minecraft.client.gui.screens.inventory.InventoryScreen(mc.player)));
        then(10, () -> {
            int w = mc.getWindow().getGuiScaledWidth(), h = mc.getWindow().getGuiScaledHeight();
            int left = (w - 176) / 2, top = (h - 166) / 2;
            mouseTo(left + 8 + 8, top + 142 + 8); // the bottle of salt in the first hotbar slot
        });
        then(15, () -> shot("items_salt_bottle"));
        then(1, () -> {
            int w = mc.getWindow().getGuiScaledWidth(), h = mc.getWindow().getGuiScaledHeight();
            mouseTo((w - 176) / 2 + 8 + 18 + 8, (h - 166) / 2 + 142 + 8); // the bucket of salt
        });
        then(15, () -> shot("items_salt_bucket"));
        then(1, () -> {
            int w = mc.getWindow().getGuiScaledWidth(), h = mc.getWindow().getGuiScaledHeight();
            mouseTo((w - 176) / 2 + 8 + 18 * 2 + 8, (h - 166) / 2 + 142 + 8); // the canister
        });
        then(15, () -> shot("items_canister"));
        then(1, () -> mc.gui.setScreen(null));
    }

    // ------------------------------------------------------------------ furnace (F14)

    private void furnace() {
        then(1, () -> server(p -> {
            ServerLevel level = p.level();
            base = new BlockPos(40, p.blockPosition().getY(), 40);
            clear(level, base.offset(-4, -1, -4), base.offset(8, 5, 8), base.getY());
            level.setBlockAndUpdate(base, Blocks.FURNACE.defaultBlockState().setValue(net.minecraft.world.level.block.FurnaceBlock.FACING, Direction.NORTH));
            if (!(level.getBlockEntity(base) instanceof net.minecraft.world.level.block.entity.AbstractFurnaceBlockEntity f)) {
                problem("no furnace");
                return;
            }
            f.setItem(0, new ItemStack(ModItems.SALT_WATER_BOTTLE.get(), 16));
            f.setItem(1, new ItemStack(Items.COAL, 4));
            for (int i = 0; i < 16 * 220; i++) net.minecraft.world.level.block.entity.AbstractFurnaceBlockEntity.serverTick(level, base, level.getBlockState(base), f);
            var drops = level.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class, new net.minecraft.world.phys.AABB(base).inflate(3));
            LOGGER.info("[smoketest] M84.2 furnace: output {}, input {}, items on top {}", f.getItem(2), f.getItem(0), drops.size());
            if (!f.getItem(2).is(ModItems.SALT_BOTTLE.get()) || f.getItem(2).getCount() != 16) problem("16 bottles of salt expected: " + f.getItem(2));
            if (!drops.isEmpty()) problem("items lie on the furnace: " + drops);
            furnaceBe = f;
        }));
        then(10, () -> hideHud(true));
        view("furnace_top", 0.5, 2.6, -1.6, 0.5, 1.0, 0.5);
        then(1, () -> hideHud(false));
        then(1, () -> server(p -> {
            if (furnaceBe != null) p.openMenu(furnaceBe);
        }));
        then(2, () -> mouseTo(2, 2));
        then(20, () -> {
            if (mc.gui.screen() == null) problem("the furnace menu did not open");
            shot("furnace_menu");
        });
        then(1, () -> server(p -> p.closeContainer()));
        // a bucket of salt in a crafting grid: 4 sea salt
        then(5, () -> server(p -> {
            ServerLevel level = p.level();
            BlockPos table = base.offset(3, 0, 0);
            level.setBlockAndUpdate(table, Blocks.CRAFTING_TABLE.defaultBlockState());
            p.openMenu(new net.minecraft.world.SimpleMenuProvider((id, inv, pl) -> new net.minecraft.world.inventory.CraftingMenu(id, inv,
                    net.minecraft.world.inventory.ContainerLevelAccess.create(level, table)), net.minecraft.network.chat.Component.translatable("container.crafting")));
            if (p.containerMenu instanceof net.minecraft.world.inventory.CraftingMenu cm) {
                cm.getSlot(1).set(new ItemStack(ModItems.SALT_BUCKET.get()));
                ItemStack out = cm.getSlot(0).getItem();
                LOGGER.info("[smoketest] M84.2 crafting a bucket of salt: {}", out);
                if (!out.is(ModItems.SEA_SALT.get()) || out.getCount() != 4) problem("a bucket of salt should give 4 sea salt: " + out);
            }
        }));
        then(2, () -> mouseTo(2, 2));
        then(20, () -> shot("crafting_salt_bucket"));
        then(1, () -> server(p -> {
            if (p.containerMenu instanceof net.minecraft.world.inventory.CraftingMenu cm) cm.getSlot(1).set(ItemStack.EMPTY);
            p.closeContainer();
        }));
    }

    // ------------------------------------------------------------------ water (F4, point 5)

    private void water() {
        then(1, () -> server(p -> {
            ServerLevel level = p.level();
            base = new BlockPos(70, p.blockPosition().getY(), 40);
            clear(level, base.offset(-4, -1, -4), base.offset(8, 5, 8), base.getY());
            for (int x = 0; x < 3; x++) for (int z = 0; z < 3; z++) level.setBlockAndUpdate(base.offset(x, -1, z), Blocks.WATER.defaultBlockState());
            level.getServer().getCommands().performPrefixedCommand(level.getServer().createCommandSourceStack().withSuppressedOutput().withLevel(level),
                    "fillbiome " + (base.getX() - 6) + " " + (base.getY() - 4) + " " + (base.getZ() - 6) + " " + (base.getX() + 10) + " " + (base.getY() + 6) + " " + (base.getZ() + 10) + " minecraft:swamp");
            p.getInventory().clearContent();
            p.getInventory().setItem(0, new ItemStack(Items.GLASS_BOTTLE, 64));
            p.getInventory().setSelectedSlot(0);
        }));
        then(5, () -> look(Vec3.atLowerCornerOf(base).add(1.5, 1.6, -1.2), Vec3.atLowerCornerOf(base).add(1.5, -0.6, 1.0)));
        then(5, () -> server(p -> {
            p.setShiftKeyDown(false);
            org.overengineer.bettacraft.world.SwampWaterEventsHandlers.onRightClickItem(new org.overengineer.bettacraft.platform.event.PlayerInteractEvent.RightClickItem(p, InteractionHand.MAIN_HAND));
        }));
        then(5, () -> shot("swamp_plain_hint"));
        then(1, () -> server(p -> {
            var cv = org.overengineer.bettacraft.config.ServerConfig.LIVE_FOOD_BOTTLE_DAPHNIA_CHANCE;
            double was = cv.get();
            cv.set(1.0);
            // the plain water bottle of the click before may have brought daphnia too (2 %, F9): only these 8 fills count
            int daphniaBefore = count(p, ModItems.DAPHNIA.get());
            p.setShiftKeyDown(true);
            for (int i = 0; i < 8; i++) org.overengineer.bettacraft.world.SwampWaterEventsHandlers.onRightClickItem(
                    new org.overengineer.bettacraft.platform.event.PlayerInteractEvent.RightClickItem(p, InteractionHand.MAIN_HAND));
            p.setShiftKeyDown(false);
            cv.set(was);
            int swamp = count(p, ModItems.SWAMP_WATER_BOTTLE.get()), daphnia = count(p, ModItems.DAPHNIA.get()) - daphniaBefore;
            LOGGER.info("[smoketest] M84.2 swamp: 8 sneaking fills -> {} swamp water, {} daphnia", swamp, daphnia);
            if (swamp != 8 || daphnia != 8) problem("8 fills from one stack: " + swamp + " swamp water, " + daphnia + " daphnia");
        }));
        then(10, () -> mc.gui.setScreen(new net.minecraft.client.gui.screens.inventory.InventoryScreen(mc.player)));
        then(15, () -> shot("swamp_daphnia_stack"));
        then(1, () -> mc.gui.setScreen(null));
    }

    // ------------------------------------------------------------------ aquarist (points 3, 4, 6, 8)

    private void aquarist() {
        then(1, () -> server(p -> {
            ServerLevel level = p.level();
            base = new BlockPos(110, p.blockPosition().getY() + 10, 40); // raised: the basement must stay above the bottom of the flat world
            aquaristBase = base;
            clear(level, base.offset(-10, -8, -8), base.offset(14, 6, 14), base.getY());
            for (BlockPos q : BlockPos.betweenClosed(base.offset(-10, -1, -8), base.offset(14, -1, 14))) level.setBlock(q, Blocks.GRASS_BLOCK.defaultBlockState(), 2);
            for (int x = 0; x < 2; x++) for (int z = 0; z < 2; z++) level.setBlockAndUpdate(base.offset(5 + x, -1, z), Blocks.WATER.defaultBlockState());
            BlockPos basin = base.offset(-4, 0, 3);
            level.setBlockAndUpdate(basin, ModBlocks.BREEDING_BASIN.get().defaultBlockState());
            level.setBlockAndUpdate(basin.east(), Blocks.CHEST.defaultBlockState());
            level.setBlockAndUpdate(base, ModBlocks.FOOD_BENCH.get().defaultBlockState());
            level.setBlockAndUpdate(base, FoodBenchBlock.connected(level, base, level.getBlockState(base)));
            var foot = Blocks.BED.pick(net.minecraft.world.item.DyeColor.RED).defaultBlockState().setValue(net.minecraft.world.level.block.BedBlock.FACING, Direction.SOUTH)
                    .setValue(net.minecraft.world.level.block.BedBlock.PART, net.minecraft.world.level.block.state.properties.BedPart.FOOT);
            level.setBlockAndUpdate(basin.offset(0, 0, 4), foot);
            level.setBlockAndUpdate(basin.offset(0, 0, 5), foot.setValue(net.minecraft.world.level.block.BedBlock.PART, net.minecraft.world.level.block.state.properties.BedPart.HEAD));
            // a basement 6 below the bench with a larva tub, reached by a ladder (his range is 16 up and down)
            BlockPos cellar = base.offset(2, -7, 6);
            for (BlockPos q : BlockPos.betweenClosed(cellar.offset(-2, 0, -2), cellar.offset(2, 2, 2))) level.setBlock(q, Blocks.AIR.defaultBlockState(), 2);
            for (BlockPos q : BlockPos.betweenClosed(cellar.offset(-2, -1, -2), cellar.offset(2, -1, 2))) level.setBlock(q, Blocks.STONE_BRICKS.defaultBlockState(), 2);
            level.setBlockAndUpdate(cellar, ModBlocks.LARVA_TUB.get().defaultBlockState());
            level.setBlockAndUpdate(cellar.offset(1, 0, 1), Blocks.LANTERN.defaultBlockState());
            for (int y = -7; y < 0; y++) {
                level.setBlockAndUpdate(base.offset(0, y, 4), Blocks.AIR.defaultBlockState());
                level.setBlockAndUpdate(base.offset(0, y, 5), Blocks.STONE_BRICKS.defaultBlockState());
                level.setBlockAndUpdate(base.offset(0, y, 4), Blocks.LADDER.defaultBlockState().setValue(net.minecraft.world.level.block.LadderBlock.FACING, Direction.NORTH));
            }
            level.setBlockAndUpdate(base.offset(4, 0, -2), Blocks.COMPOSTER.defaultBlockState().setValue(net.minecraft.world.level.block.ComposterBlock.LEVEL, 8));
            // a tank of his with a betta, a third of its water gone
            BlockPos tankAt = base.offset(-8, 0, -6);
            for (int a = 0; a < 3; a++) for (int b = 0; b < 2; b++) for (int c = 0; c < 2; c++) {
                BlockPos q = tankAt.offset(a, b, c);
                level.setBlockAndUpdate(q, ModBlocks.TANK.get().defaultBlockState());
                org.overengineer.bettacraft.tank.TankMultiblock.onTankBlockAdded(level, q, null);
            }
            TankBlockEntity tank = org.overengineer.bettacraft.tank.TankMultiblock.getController(level, tankAt);
            if (tank != null) {
                org.overengineer.bettacraft.tank.TankInteractions.changeWater(level, tank, Math.round(tank.getTank().capacityMb() * 0.66), 0F);
                tank.getTank().setOwner(p.getUUID());
                tank.getTank().setName("Living room");
                tank.getTank().setLastWaterChange(level.getGameTime());
                org.overengineer.bettacraft.aquarist.AquaristRecords.get(level.getServer()).noteTank(level, tank);
                var d = org.overengineer.bettacraft.entity.betta.BettaData.create(org.overengineer.bettacraft.genetics.BettaGenotype.randomDomestic(
                        net.minecraft.util.RandomSource.create(84201)), false, 0);
                org.overengineer.bettacraft.tank.TankInhabitants.insert(level, tank, org.overengineer.bettacraft.entity.betta.BettaBucketItem.withFish(
                        new ItemStack(ModItems.BETTA_BUCKET.get()), d), org.overengineer.bettacraft.registry.ModEntities.BETTA.get(), null, false);
            }
            var chest = org.overengineer.bettacraft.platform.Platform.get().itemHandler(level, basin.east(), null);
            if (chest != null) for (ItemStack s : List.of(new ItemStack(Items.EMERALD, 8), new ItemStack(Items.GLASS_BOTTLE, 8))) {
                ItemStack rest = s;
                for (int i = 0; i < chest.getSlots() && !rest.isEmpty(); i++) rest = chest.insertItem(i, rest, false);
            }
            AquaristEntity npc = org.overengineer.bettacraft.aquarist.AquaristArrival.spawnHiredHomeless(level, p.getUUID(), p.getGameProfile().name(),
                    Vec3.atBottomCenterOf(basin.offset(1, 0, 2)));
            npc.setHome(level, basin, basin.offset(0, 0, 5));
            npc.alwaysDay = true;
            npc.setNoAi(true);
            aquarist = npc.getUUID();
        }));
        then(60, () -> server(p -> {
            ServerLevel level = p.level();
            if (!(level.getEntity(aquarist) instanceof AquaristEntity npc)) {
                problem("no aquarist");
                return;
            }
            if (npc.workplace() == null) npc.setHome(level, base.offset(-4, 0, 3), base.offset(-4, 0, 8));
            // his range: the larva tub in the basement is his
            var tubs = org.overengineer.bettacraft.aquarist.AquaristScan.blockEntities(level, npc.workplace(), AquaristWork.range(), org.overengineer.bettacraft.food.CultureTubBlockEntity.class);
            LOGGER.info("[smoketest] M84.2 aquarist: tubs in range {} (basement 7 below)", tubs.size());
            if (tubs.isEmpty()) problem("the larva tub in the basement is not in his range");
            // the top-up: one water trip
            TankBlockEntity tank = org.overengineer.bettacraft.tank.TankMultiblock.getController(level, base.offset(-8, 0, -6));
            if (tank == null) {
                problem("no tank");
                return;
            }
            long before = tank.getTank().waterMb();
            long due = AquaristWork.topUpDue(level, npc, tank);
            BlockPos at = AquaristWork.nearWater(level, npc);
            AquaristWork.perform(level, npc, new AquaristWork.Job(AquaristWork.Kind.FETCH_WATER, tank.getTank().id(), null, at));
            AquaristWork.perform(level, npc, new AquaristWork.Job(AquaristWork.Kind.CHANGE_WATER, tank.getTank().id()));
            LOGGER.info("[smoketest] M84.2 top-up: due {}, {} -> {} of {}", due, before, tank.getTank().waterMb(), tank.getTank().capacityMb());
            if (tank.getTank().waterMb() <= before) problem("the tank was not topped up: " + before + " -> " + tank.getTank().waterMb());
            // the food message: only crickets in his bag at a betta tank
            for (int i = 0; i < npc.bag().getSlots(); i++) npc.bag().setStackInSlot(i, ItemStack.EMPTY);
            npc.bag().setStackInSlot(0, new ItemStack(ModItems.CRICKETS.get(), 6));
            AquaristWork.perform(level, npc, new AquaristWork.Job(AquaristWork.Kind.TEND, tank.getTank().id()));
            // the composter
            npc.bag().setStackInSlot(1, new ItemStack(ModItems.AQUATIC_PLANTS.values().iterator().next().get(), 12));
            AquaristWork.perform(level, npc, new AquaristWork.Job(AquaristWork.Kind.FOOD_FURNACE, null, null, base.offset(4, 0, -2)));
            int fill = level.getBlockState(base.offset(4, 0, -2)).getValue(net.minecraft.world.level.block.ComposterBlock.LEVEL);
            LOGGER.info("[smoketest] M84.2 composter after his visit: level {}", fill);
            if (fill >= 8) problem("the ready composter was not emptied");
            npc.bag().setStackInSlot(0, ItemStack.EMPTY);
        }));
        then(5, () -> mc.gui.setScreen(new net.minecraft.client.gui.screens.ChatScreen("", false)));
        then(20, () -> shot("aquarist_food_message"));
        then(1, () -> mc.gui.setScreen(null));
        then(5, () -> hideHud(true));
        view("aquarist_setup", 1.0, 5.5, -9.5, 0.0, 0.5, 1.5);
        view("aquarist_basement", 3.8, -5.2, 7.8, 1.5, -6.6, 5.5);
        view("aquarist_composter", 4.5, 2.2, -4.5, 4.5, 0.5, -1.5);
        then(1, () -> hideHud(false));
        // the tank menu, tab Water: the water target
        then(1, () -> server(p -> {
            TankBlockEntity tank = org.overengineer.bettacraft.tank.TankMultiblock.getController(p.level(), base.offset(-8, 0, -6));
            if (tank == null) return;
            p.teleportTo(base.getX() - 7.0, base.getY(), base.getZ() - 8.0);
            org.overengineer.bettacraft.platform.Platform.get().openMenu(p, new net.minecraft.world.SimpleMenuProvider((id, inv, pl) -> new org.overengineer.bettacraft.tank.menu.TankMenu(id, inv, tank),
                    net.minecraft.network.chat.Component.translatable("gui.bettacraft.tank.title")), buf -> buf.writeBlockPos(tank.getBlockPos()));
        }));
        then(30, () -> {
            if (!(mc.gui.screen() instanceof org.overengineer.bettacraft.client.screen.TankScreen ts)) {
                problem("the tank menu did not open: " + mc.gui.screen());
                return;
            }
            ts.selectTabForTest(5); // the tab Water
        });
        then(30, () -> shot("tank_water_target"));
        then(1, () -> mc.gui.setScreen(null));
    }

    // ------------------------------------------------------------------ paludarium (follow-up point 4)

    /** A 4x3x3 tank of the player at {@code at} with a sand floor and dirt land from interior x {@code landFrom} on (30 blocks high). */
    private static TankBlockEntity landTank(ServerLevel level, ServerPlayer p, BlockPos at, int landFrom, String name) {
        for (int a = 0; a < 4; a++) for (int b = 0; b < 3; b++) for (int c = 0; c < 3; c++) {
            BlockPos q = at.offset(a, b, c);
            level.setBlockAndUpdate(q, ModBlocks.TANK.get().defaultBlockState());
            org.overengineer.bettacraft.tank.TankMultiblock.onTankBlockAdded(level, q, null);
        }
        TankBlockEntity c = org.overengineer.bettacraft.tank.TankMultiblock.getController(level, at);
        if (c == null) return null;
        var r = org.overengineer.bettacraft.tank.interior.InteriorManager.ensureRegion(level, c);
        ServerLevel in = org.overengineer.bettacraft.tank.interior.InteriorManager.interiorLevel(level.getServer());
        for (int a = 0; a < r.sizeX(); a++) for (int b = 0; b < r.sizeZ(); b++)
            org.overengineer.bettacraft.tank.interior.Substrate.set(in, new BlockPos(r.originX() + a, org.overengineer.bettacraft.tank.interior.InteriorRegion.FLOOR_Y,
                    r.originZ() + b), Blocks.SAND.defaultBlockState(), false);
        for (int a = landFrom; a < r.sizeX(); a++) for (int b = 0; b < r.sizeZ(); b++) for (int y = 0; y < 30; y++)
            in.setBlock(r.toWorld(a, y, b), y == 29 ? Blocks.GRASS_BLOCK.defaultBlockState() : Blocks.DIRT.defaultBlockState(), 3);
        org.overengineer.bettacraft.terrarium.TankClimate.refreshMode(level, c);
        c.getTank().setOwner(p.getUUID());
        c.getTank().setName(name);
        c.getTank().setWaterQuality(1F);
        c.getTank().setLastWaterChange(level.getGameTime());
        org.overengineer.bettacraft.aquarist.AquaristRecords.get(level.getServer()).noteTank(level, c);
        return c;
    }

    /** The water a tank with land may hold with its land dry (the limit of a fixed paludarium). */
    private static long waterPart(ServerLevel level, TankBlockEntity c) {
        var t = c.getTank();
        var was = t.tankMode();
        t.setTankMode(org.overengineer.bettacraft.terrarium.TankModeSetting.PALUDARIUM);
        c.limitMb = -1;
        org.overengineer.bettacraft.terrarium.TankClimate.refreshMode(level, c);
        long part = org.overengineer.bettacraft.terrarium.WaterLimit.maxWaterMb(level, c);
        t.setTankMode(was);
        c.limitMb = -1;
        org.overengineer.bettacraft.terrarium.TankClimate.refreshMode(level, c);
        return part;
    }

    private void paludarium() {
        then(1, () -> server(p -> {
            ServerLevel level = p.level();
            if (aquaristBase == null || !(level.getEntity(aquarist) instanceof AquaristEntity npc)) {
                problem("paludarium: the aquarist part did not run");
                return;
            }
            base = aquaristBase;
            String[] names = {"Paludarium", "Terrarium"};
            int[] land = {32, 3}; // half land; 61 of 64 interior columns land (over the 90 % of a terrarium)
            for (int i = 0; i < 2; i++) {
                BlockPos at = base.offset(-10 + 6 * i, 0, 10); // apart: a sensor beside one is beside no other; clear of his bed
                TankBlockEntity c = landTank(level, p, at, land[i], names[i]);
                if (c == null) {
                    problem("no " + names[i]);
                    continue;
                }
                var t = c.getTank();
                long part = waterPart(level, c);
                org.overengineer.bettacraft.tank.TankInteractions.changeWater(level, c, Math.max(250, part / 3), 0F);
                org.overengineer.bettacraft.terrarium.TankClimate.refreshMode(level, c);
                String what = names[i] + " (" + t.terrariumMode() + ", water part " + part + " of " + t.capacityMb() + ")";
                if (t.terrariumMode() == null || !t.terrariumMode().hasLand()) problem(what + ": no land seen");
                var auto = org.overengineer.bettacraft.tank.TankWaterTarget.of(level, c);
                // automatic: up to the water part
                long due = AquaristWork.topUpDue(level, npc, c);
                BlockPos water = AquaristWork.nearWater(level, npc);
                AquaristWork.perform(level, npc, new AquaristWork.Job(AquaristWork.Kind.FETCH_WATER, t.id(), null, water));
                AquaristWork.perform(level, npc, new AquaristWork.Job(AquaristWork.Kind.CHANGE_WATER, t.id()));
                LOGGER.info("[smoketest] M84.2 {}: automatic target {}, due {}, topped up to {}", what, auto, due, t.waterMb());
                if (auto.mb() > part) problem(what + ": automatic target over the land: " + auto);
                if (t.waterMb() > part) problem(what + ": the land got wet: " + t.waterMb());
                if (due <= 0 || t.waterMb() < auto.mb() - 250) problem(what + ": not topped up: due " + due + ", " + t.waterMb());
                // the menu's target: over the land it is held at the water part
                t.setWaterTarget(t.capacityMb());
                long menu = org.overengineer.bettacraft.tank.TankWaterTarget.mb(level, c);
                if (menu > part) problem(what + ": a menu target over the land: " + menu);
                // a level sensor at 100 % beside the tank
                BlockPos sensor = at.offset(-1, 0, 1);
                t.setWaterTarget(-1);
                level.setBlockAndUpdate(sensor, ModBlocks.LEVEL_SENSOR.get().defaultBlockState().setValue(org.overengineer.bettacraft.plumbing.WaterDeviceBlock.FACING, Direction.EAST));
                if (level.getBlockEntity(sensor) instanceof org.overengineer.bettacraft.plumbing.LevelSensorBlockEntity s) {
                    s.setTarget(100);
                    s.check(level);
                    var st = org.overengineer.bettacraft.tank.TankWaterTarget.of(level, c);
                    LOGGER.info("[smoketest] M84.2 {}: sensor target {}", what, st);
                    if (st.source() != org.overengineer.bettacraft.tank.TankWaterTarget.Source.SENSOR || st.mb() > part) problem(what + ": sensor target " + st);
                }
                level.removeBlock(sensor, false);
                // the fill mark of a filling by hand
                t.setFillMark(t.capacityMb());
                var mk = org.overengineer.bettacraft.tank.TankWaterTarget.of(level, c);
                if (mk.source() != org.overengineer.bettacraft.tank.TankWaterTarget.Source.MARK || mk.mb() > part) problem(what + ": fill mark target " + mk);
                t.setFillMark(-1);
                // the paludarium keeps a menu target (half of its water part) for the picture of the water tab
                if (i == 0) t.setWaterTarget(org.overengineer.bettacraft.tank.TankWaterTarget.roundUp(part / 2, t.capacityMb()));
                c.setChanged();
            }
        }));
        then(40, () -> hideHud(true));
        view("paludarium_front", -5.0, 3.4, 18.5, -5.0, 1.0, 11.0); // from behind: his bed stays out of the picture
        view("paludarium_side", -14.5, 2.8, 11.5, -8.0, 1.0, 11.5);
        then(1, () -> hideHud(false));
        // the water tab of the paludarium at GUI scale 4, English and German (the handbook)
        for (String lang : new String[]{"en_us", "de_de"}) {
            then(1, () -> quickLanguage(lang));
            then(1, () -> {
                mc.options.guiScale().set(4);
                mc.resizeGui();
            });
            then(1, () -> server(p -> {
                TankBlockEntity tank = org.overengineer.bettacraft.tank.TankMultiblock.getController(p.level(), base.offset(-10, 0, 10));
                if (tank == null) return;
                p.teleportTo(base.getX() - 8.0, base.getY(), base.getZ() + 7.0);
                org.overengineer.bettacraft.platform.Platform.get().openMenu(p, new net.minecraft.world.SimpleMenuProvider((id, inv, pl) -> new org.overengineer.bettacraft.tank.menu.TankMenu(id, inv, tank),
                        net.minecraft.network.chat.Component.translatable("gui.bettacraft.tank.title")), buf -> buf.writeBlockPos(tank.getBlockPos()));
            }));
            then(30, () -> {
                if (!(mc.gui.screen() instanceof org.overengineer.bettacraft.client.screen.TankScreen ts)) {
                    problem("the paludarium's menu did not open: " + mc.gui.screen());
                    return;
                }
                ts.selectTabForTest(5); // the tab Water
                mouseTo(2, 2);
            });
            then(30, () -> shot("menu_water_target_" + lang.substring(0, 2) + "_gui4"));
            then(1, () -> mc.gui.setScreen(null));
        }
        then(1, () -> {
            quickLanguage("en_us");
            mc.options.guiScale().set(2);
            mc.resizeGui();
        });
    }

    private void quickLanguage(String code) {
        mc.options.languageCode = code;
        mc.getLanguageManager().setSelected(code);
        mc.getLanguageManager().onResourceManagerReload(mc.getResourceManager());
    }

    // ------------------------------------------------------------------ canister (F20)

    private void canister() {
        then(1, () -> server(p -> {
            ServerLevel level = p.level();
            base = new BlockPos(70, p.blockPosition().getY(), 100);
            clear(level, base.offset(-6, -1, -6), base.offset(8, 5, 8), base.getY());
            BlockPos at = base;
            level.setBlockAndUpdate(at, ModBlocks.PLACED_CANISTER.get().defaultBlockState().setValue(org.overengineer.bettacraft.containers.PlacedCanisterBlock.FACING, Direction.NORTH));
            level.setBlockAndUpdate(at.east(), Blocks.CHEST.defaultBlockState());
            if (!(level.getBlockEntity(at) instanceof org.overengineer.bettacraft.containers.PlacedCanisterBlockEntity be)) {
                problem("no placed canister");
                return;
            }
            be.set(2000, org.overengineer.bettacraft.containers.WaterFill.Kind.PLAIN);
            p.getInventory().clearContent();
            ItemStack hand = org.overengineer.bettacraft.containers.PlacedCanisterBlock.use(be, new ItemStack(Items.GLASS_BOTTLE, 3), p);
            LOGGER.info("[smoketest] M84.2 canister: a bottle from the placed canister: hand {}, left {}", hand, be.water());
            if (hand == null || hand.getCount() != 2 || be.water() != 1750) problem("the placed canister did not fill a bottle: " + hand + ", " + be.water());
            p.getInventory().clearContent();
        }));
        then(10, () -> hideHud(true));
        view("canister_placed", 0.5, 1.6, -1.6, 0.6, 0.4, 0.5);
        then(1, () -> hideHud(false));
        // the crafting grid: a full canister and three empty bottles; an empty canister and two salt water bottles
        for (int k = 0; k < 2; k++) {
            final int kk = k;
            then(5, () -> server(p -> {
                ServerLevel level = p.level();
                BlockPos table = base.offset(3, 0, 0);
                level.setBlockAndUpdate(table, Blocks.CRAFTING_TABLE.defaultBlockState());
                p.openMenu(new net.minecraft.world.SimpleMenuProvider((id, inv, pl) -> new net.minecraft.world.inventory.CraftingMenu(id, inv,
                        net.minecraft.world.inventory.ContainerLevelAccess.create(level, table)), net.minecraft.network.chat.Component.translatable("container.crafting")));
                if (!(p.containerMenu instanceof net.minecraft.world.inventory.CraftingMenu cm)) return;
                ItemStack can = new ItemStack(ModItems.WATER_CANISTER.get());
                if (kk == 0) {
                    org.overengineer.bettacraft.containers.WaterCanisterItem.set(can, 2000, org.overengineer.bettacraft.containers.WaterFill.Kind.PLAIN);
                    cm.getSlot(1).set(can);
                    for (int i = 0; i < 3; i++) cm.getSlot(4 + i).set(new ItemStack(Items.GLASS_BOTTLE));
                } else {
                    cm.getSlot(1).set(can);
                    for (int i = 0; i < 2; i++) cm.getSlot(4 + i).set(new ItemStack(ModItems.SALT_WATER_BOTTLE.get()));
                }
                cm.slotsChanged(cm.getSlot(1).container);
                ItemStack out = cm.getSlot(0).getItem();
                LOGGER.info("[smoketest] M84.2 crafting the canister ({}): {}", kk == 0 ? "fill" : "pour", out);
                if (kk == 0 && !out.is(Items.POTION)) problem("a canister and bottles should give a water bottle: " + out);
                if (kk == 1 && (!out.is(ModItems.WATER_CANISTER.get()) || org.overengineer.bettacraft.containers.WaterCanisterItem.water(out) != 500))
                    problem("an empty canister and two salt water bottles should give a canister of 500 mB: " + out);
            }));
            then(2, () -> mouseTo(2, 2));
            then(20, () -> shot(kk == 0 ? "crafting_canister_fill" : "crafting_canister_pour"));
            then(1, () -> server(p -> {
                if (p.containerMenu instanceof net.minecraft.world.inventory.CraftingMenu cm) for (int i = 1; i <= 9; i++) cm.getSlot(i).set(ItemStack.EMPTY);
                p.closeContainer();
            }));
        }
    }

    // ------------------------------------------------------------------ doors (point 11)

    private void doors() {
        then(1, () -> server(p -> {
            ServerLevel level = p.level();
            base = new BlockPos(160, p.blockPosition().getY(), 40);
            clear(level, base.offset(-2, -1, -2), base.offset(30, 5, 20), base.getY());
            for (int z = 0; z < 20; z++) for (int y = 0; y < 3; y++) level.setBlock(base.offset(12, y, z), Blocks.STONE_BRICKS.defaultBlockState(), 2);
            BlockPos door = base.offset(12, 0, 10);
            var d = Blocks.OAK_DOOR.defaultBlockState().setValue(net.minecraft.world.level.block.DoorBlock.FACING, Direction.EAST).setValue(net.minecraft.world.level.block.DoorBlock.OPEN, true);
            level.setBlock(door.above(), d.setValue(net.minecraft.world.level.block.DoorBlock.HALF, net.minecraft.world.level.block.state.properties.DoubleBlockHalf.UPPER), 2 | 16);
            level.setBlock(door, d.setValue(net.minecraft.world.level.block.DoorBlock.HALF, net.minecraft.world.level.block.state.properties.DoubleBlockHalf.LOWER), 2 | 16);
            BlockPos basin = base.offset(4, 0, 4);
            level.setBlockAndUpdate(basin, ModBlocks.BREEDING_BASIN.get().defaultBlockState());
            var foot = Blocks.BED.pick(net.minecraft.world.item.DyeColor.RED).defaultBlockState().setValue(net.minecraft.world.level.block.BedBlock.FACING, Direction.SOUTH)
                    .setValue(net.minecraft.world.level.block.BedBlock.PART, net.minecraft.world.level.block.state.properties.BedPart.FOOT);
            level.setBlockAndUpdate(base.offset(4, 0, 8), foot);
            level.setBlockAndUpdate(base.offset(4, 0, 9), foot.setValue(net.minecraft.world.level.block.BedBlock.PART, net.minecraft.world.level.block.state.properties.BedPart.HEAD));
            BlockPos tankAt = base.offset(18, 0, 10);
            for (int a = 0; a < 3; a++) for (int b = 0; b < 2; b++) for (int c = 0; c < 2; c++) {
                BlockPos q = tankAt.offset(a, b, c);
                level.setBlockAndUpdate(q, ModBlocks.TANK.get().defaultBlockState());
                org.overengineer.bettacraft.tank.TankMultiblock.onTankBlockAdded(level, q, null);
            }
            TankBlockEntity tank = org.overengineer.bettacraft.tank.TankMultiblock.getController(level, tankAt);
            if (tank == null) {
                problem("no tank behind the door");
                return;
            }
            org.overengineer.bettacraft.tank.TankInteractions.changeWater(level, tank, tank.getTank().capacityMb(), 0F);
            tank.getTank().setOwner(p.getUUID());
            org.overengineer.bettacraft.aquarist.AquaristRecords.get(level.getServer()).noteTank(level, tank);
            var data = org.overengineer.bettacraft.entity.betta.BettaData.create(org.overengineer.bettacraft.genetics.BettaGenotype.randomDomestic(
                    net.minecraft.util.RandomSource.create(84202)), false, 0);
            org.overengineer.bettacraft.tank.TankInhabitants.insert(level, tank, org.overengineer.bettacraft.entity.betta.BettaBucketItem.withFish(
                    new ItemStack(ModItems.BETTA_BUCKET.get()), data), org.overengineer.bettacraft.registry.ModEntities.BETTA.get(), null, false);
            AquaristEntity npc = org.overengineer.bettacraft.aquarist.AquaristArrival.spawnHiredHomeless(level, p.getUUID(), p.getGameProfile().name(),
                    Vec3.atBottomCenterOf(basin.offset(2, 0, 2)));
            npc.setHome(level, basin, base.offset(4, 0, 9));
            npc.alwaysDay = true;
            for (AquaristTask k : AquaristTask.values()) npc.setTaskLevel(k, 0);
            npc.setTaskLevel(AquaristTask.FEED, 1);
            npc.bag().setStackInSlot(0, new ItemStack(ModItems.BETTA_PELLETS.get(), 8));
            npc.startJob(new AquaristWork.Job(AquaristWork.Kind.TEND, tank.getTank().id()));
            aquarist = npc.getUUID();
        }));
        then(10, () -> hideHud(true));
        view("door_open_before", 9.0, 3.0, 6.0, 12.5, 1.0, 10.5);
        // F21 e: wait until he is really past the door (out of its box, at most 60 s), then a moment for the door
        then(20, () -> pollDoor(120));
        then(40, () -> server(p -> {
            var st = p.level().getBlockState(base.offset(12, 0, 10));
            boolean open = st.getValue(net.minecraft.world.level.block.DoorBlock.OPEN);
            AquaristEntity npc = p.level().getEntity(aquarist) instanceof AquaristEntity a ? a : null;
            LOGGER.info("[smoketest] M84.2 door: open {}, aquarist at {}, opened {}", open, npc == null ? null : npc.position(), npc == null ? 0 : npc.doors.openedCount);
            if (!pastDoor) problem("the aquarist never got past the door");
            else if (open) problem("the open door was not shut behind him");
        }));
        view("door_shut_after", 9.0, 3.0, 6.0, 12.5, 1.0, 10.5);
        then(1, () -> hideHud(false));
    }

    private volatile boolean pastDoor;

    /** F21 e: polls every 10 ticks whether the aquarist is past the door (x beyond its block and his box), up to {@code left} times. */
    private void pollDoor(int left) {
        server(p -> {
            AquaristEntity npc = p.level().getEntity(aquarist) instanceof AquaristEntity a ? a : null;
            pastDoor = npc != null && npc.getBoundingBox().minX > base.getX() + 13.05;
        });
        if (!pastDoor && left > 0) steps.addFirst(new Step(10, () -> pollDoor(left - 1)));
    }

    // ------------------------------------------------------------------ JEI

    private void jei() {
        if (!org.overengineer.bettacraft.platform.Platform.get().isModLoaded("jei") || System.getProperty("bettacraft.smoketest.fabric") != null) {
            then(1, () -> LOGGER.info("[smoketest] M84.2 jei: JEI not loaded here, part skipped"));
            return;
        }
        then(40, () -> Jei.showOutput(new ItemStack(ModItems.BETTA_PELLETS.get())));
        then(40, () -> shot("jei_pellets"));
        then(1, () -> mc.gui.setScreen(null));
        then(5, () -> Jei.showOutput(new ItemStack(ModItems.SEA_SALT.get())));
        then(40, () -> shot("jei_sea_salt"));
        then(1, () -> mc.gui.setScreen(null));
    }

    /** F21 a: the canister page of each loaded viewer, checked and photographed. */
    private void viewers() {
        int[] loaded = {0};
        for (String v : new String[]{"jei", "rei", "emi"}) {
            String mod = v.equals("rei") ? "roughlyenoughitems" : v;
            if (!org.overengineer.bettacraft.platform.Platform.get().isModLoaded(mod)) continue;
            // with EMI JEI starts no runtime of its own (EMI shows JEI's plugins): EMI's page is checked instead
            if (v.equals("jei") && org.overengineer.bettacraft.platform.Platform.get().isModLoaded("emi")) {
                then(1, () -> LOGGER.info("[smoketest] M84.2 viewer jei: skipped, EMI runs JEI's plugins"));
                continue;
            }
            loaded[0]++;
            then(20, () -> problems += RecipeViewerCanisterChecks.check(v, line -> LOGGER.info("[smoketest] M84.2 viewer {}", line)));
            then(1, () -> RecipeViewerCanisterChecks.open(v));
            then(40, () -> {
                if (mc.gui.screen() == null) problem(v + ": the canister page did not open");
                mouseTo(2, 2);
            });
            then(5, () -> shot("viewer_" + v + "_canister"));
            then(1, () -> mc.gui.setScreen(null));
        }
        if (loaded[0] == 0) then(1, () -> LOGGER.info("[smoketest] M84.2 viewers: no recipe viewer loaded, part skipped"));
    }

    private static final class Jei {
        static void showOutput(ItemStack out) {
            var rt = org.overengineer.bettacraft.compat.jei.BettaCraftJeiPlugin.runtime();
            if (rt == null) return;
            rt.getRecipesGui().show(rt.getJeiHelpers().getFocusFactory().createFocus(mezz.jei.api.recipe.RecipeIngredientRole.OUTPUT,
                    mezz.jei.api.constants.VanillaTypes.ITEM_STACK, out));
        }
    }

    // ------------------------------------------------------------------ the queue

    int problems() {
        return problems;
    }

    private void problem(String what) {
        problems++;
        LOGGER.error("[smoketest] M84.2 FAIL: {}", what);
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
        if (steps.isEmpty()) LOGGER.info("[smoketest] M84.2 done, {} problems", problems);
        return steps.isEmpty();
    }

    private void server(Consumer<ServerPlayer> action) {
        var server = mc.getSingleplayerServer();
        server.execute(() -> action.accept(server.getPlayerList().getPlayers().getFirst()));
    }

    private void shot(String name) {
        Screenshot.grab(mc.gameDirectory, "bettacraft_m842_" + name + ".png", mc.gameRenderer.mainRenderTarget(), 1, c -> {});
    }

    /** Ports (26.2+): the HUD is hidden through the gui's hud. */
    private void hideHud(boolean hide) {
        if (mc.gui.hud.isHidden() != hide) mc.gui.hud.toggle();
    }
}
