package org.overengineer.bettacraft.command;

import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.LadderBlock;
import net.minecraft.world.level.block.TrapDoorBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BedPart;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.block.state.properties.Half;
import net.minecraft.world.phys.Vec3;
import org.overengineer.bettacraft.aquarist.AquaristArrival;
import org.overengineer.bettacraft.aquarist.AquaristEntity;
import org.overengineer.bettacraft.aquarist.AquaristRecords;
import org.overengineer.bettacraft.entity.betta.BettaBucketItem;
import org.overengineer.bettacraft.entity.betta.BettaData;
import org.overengineer.bettacraft.genetics.BettaGenotype;
import org.overengineer.bettacraft.platform.item.IItemHandler;
import org.overengineer.bettacraft.registry.ModBlocks;
import org.overengineer.bettacraft.registry.ModEntities;
import org.overengineer.bettacraft.registry.ModItems;
import org.overengineer.bettacraft.tank.TankBlockEntity;
import org.overengineer.bettacraft.tank.TankInhabitants;
import org.overengineer.bettacraft.tank.TankMultiblock;

/**
 * M80.3 in the showcase: the station "Aquarist-Wege". Ida works for the offline player "Gast" (so she never touches the tanks of
 * the other rows): her breeding basin with a chest (food, wage) and a bed, no reservoir but an endless pool three blocks away
 * (she walks there for the water), a tank behind a wall whose only way through is a wooden door (she opens and shuts it), a tank
 * on a platform four blocks up whose only way is a ladder under a wooden trapdoor, and a one-block tank (water changes in
 * bottles). {@code /bettacraft aquarist path} next to her shows her way (as an operator: the argument picks her).
 */
final class DevShowcaseM803 {
    static final String PLAYER = "Gast";

    private DevShowcaseM803() {}

    static String build(ServerLevel level, BlockPos at) {
        UUID gast = net.minecraft.core.UUIDUtil.createOfflinePlayerUUID(PLAYER);
        BlockState stone = Blocks.SMOOTH_STONE.defaultBlockState();
        // the ground (standing level y -1, as in the other rows) and free air above it
        for (int x = -1; x <= 30; x++)
            for (int z = 0; z <= 20; z++) {
                level.setBlockAndUpdate(at.offset(x, -2, z), stone);
                for (int y = -1; y <= 8; y++) level.setBlockAndUpdate(at.offset(x, y, z), Blocks.AIR.defaultBlockState());
            }
        // her home: basin, chest with food and wage, bed
        BlockPos basin = at.offset(2, -1, 3);
        level.setBlockAndUpdate(basin, ModBlocks.BREEDING_BASIN.get().defaultBlockState());
        level.setBlockAndUpdate(basin.east(), Blocks.CHEST.defaultBlockState());
        IItemHandler chest = org.overengineer.bettacraft.platform.Platform.get().itemHandler(level, basin.east(), null);
        if (chest != null) {
            chest.insertItem(0, new ItemStack(Items.EMERALD, 64), false);
            chest.insertItem(1, new ItemStack(ModItems.BETTA_PELLETS.get(), 64), false);
        }
        BlockState foot = Blocks.BED.pick(net.minecraft.world.item.DyeColor.CYAN).defaultBlockState().setValue(BedBlock.FACING, Direction.SOUTH).setValue(BedBlock.PART, BedPart.FOOT);
        level.setBlockAndUpdate(basin.offset(0, 0, 4), foot);
        level.setBlockAndUpdate(basin.offset(0, 0, 5), foot.setValue(BedBlock.PART, BedPart.HEAD));
        // the endless pool, sunk into the ground three blocks from the basin
        for (int x = 5; x <= 6; x++)
            for (int z = 3; z <= 4; z++) {
                level.setBlockAndUpdate(at.offset(x, -3, z), Blocks.STONE.defaultBlockState());
                level.setBlockAndUpdate(at.offset(x, -2, z), Blocks.WATER.defaultBlockState());
            }
        // a wall with a wooden door; the tank behind it
        for (int z = 0; z <= 12; z++) for (int y = -1; y <= 1; y++) level.setBlockAndUpdate(at.offset(10, y, z), Blocks.STONE_BRICKS.defaultBlockState());
        BlockState door = Blocks.SPRUCE_DOOR.defaultBlockState().setValue(DoorBlock.FACING, Direction.EAST);
        level.setBlock(at.offset(10, 0, 10), door.setValue(DoorBlock.HALF, DoubleBlockHalf.UPPER), 2 | 16);
        level.setBlock(at.offset(10, -1, 10), door.setValue(DoorBlock.HALF, DoubleBlockHalf.LOWER), 2 | 16);
        TankBlockEntity behind = tank(level, at.offset(13, -1, 2), gast, "Hinter der Tür (M80.3)", 2, 80301L);
        // a platform four blocks up, the only way a ladder under a wooden trapdoor
        for (int x = 16; x <= 26; x++) for (int z = 6; z <= 14; z++) level.setBlockAndUpdate(at.offset(x, 3, z), stone);
        BlockPos ladder = at.offset(17, -1, 10);
        for (int y = 0; y < 4; y++) {
            level.setBlockAndUpdate(ladder.offset(1, y, 0), Blocks.STONE_BRICKS.defaultBlockState());
            level.setBlockAndUpdate(ladder.above(y), Blocks.LADDER.defaultBlockState().setValue(LadderBlock.FACING, Direction.WEST));
        }
        level.setBlockAndUpdate(ladder.above(4), Blocks.SPRUCE_TRAPDOOR.defaultBlockState().setValue(TrapDoorBlock.FACING, Direction.WEST)
                .setValue(TrapDoorBlock.HALF, Half.TOP).setValue(TrapDoorBlock.OPEN, false));
        TankBlockEntity up = tank(level, at.offset(21, 4, 8), gast, "Oben über die Leiter (M80.3)", 2, 80302L);
        // a one-block tank: water changes in bottles
        BlockPos small = at.offset(6, -1, 9);
        level.setBlockAndUpdate(small, ModBlocks.TANK.get().defaultBlockState());
        TankMultiblock.onTankBlockAdded(level, small, null);
        TankBlockEntity one = TankMultiblock.getController(level, small);
        if (one != null) {
            org.overengineer.bettacraft.tank.TankInteractions.changeWater(level, one, one.getTank().capacityMb(), 0F);
            one.getTank().setOwner(gast);
            one.getTank().setWaterQuality(0.45F);
            AquaristRecords.get(level.getServer()).noteTank(level, one);
            fish(level, one, 1, 80303L);
            DevShowcase.name(level, small, "Flaschen (M80.3)");
        }
        AquaristEntity ida = AquaristArrival.spawnHiredHomeless(level, gast, PLAYER, Vec3.atCenterOf(basin.offset(1, 0, 2)));
        ida.setCustomName(Component.literal("Ida"));
        boolean home = ida.setHome(level, basin, basin.offset(0, 0, 5));
        return "Ida " + (home ? "at home" : "WITHOUT HOME") + ", tanks " + (behind != null) + " " + (up != null) + " " + (one != null);
    }

    private static TankBlockEntity tank(ServerLevel level, BlockPos min, UUID owner, String name, int bettas, long seed) {
        TankBlockEntity c = DevShowcase.tank(level, min, 3, 2, 2, 0F, true);
        if (c == null) return null;
        c.getTank().setOwner(owner);
        AquaristRecords.get(level.getServer()).noteTank(level, c);
        fish(level, c, bettas, seed);
        DevShowcase.name(level, min, name);
        return c;
    }

    private static void fish(ServerLevel level, TankBlockEntity c, int n, long seed) {
        RandomSource r = RandomSource.create(seed);
        for (int k = 0; k < n; k++) {
            BettaData d = BettaData.create(BettaGenotype.randomDomestic(RandomSource.create(r.nextLong())), k == 1, 0);
            TankInhabitants.insert(level, c, BettaBucketItem.withFish(new ItemStack(ModItems.BETTA_BUCKET.get()), d), ModEntities.BETTA.get(), null, false);
        }
    }
}
