package org.overengineer.bettacraft.pond.plants;

import javax.annotation.Nullable;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import org.overengineer.bettacraft.config.Feature;
import org.overengineer.bettacraft.config.Features;
import org.overengineer.bettacraft.plants.InteriorPlants;
import org.overengineer.bettacraft.plants.PlantSpecies;
import org.overengineer.bettacraft.plants.wild.WildPlantBlock;
import org.overengineer.bettacraft.plants.wild.WildPlantKind;
import org.overengineer.bettacraft.pond.Ponds;
import org.overengineer.bettacraft.reef.Corals;
import org.overengineer.bettacraft.reef.WildCoralBlock;
import org.overengineer.bettacraft.registry.ModBlocks;
import org.overengineer.bettacraft.registry.ModTags;

/**
 * M71 part C ({@code ponds.aquaticPlants}): Bettacraft's aquarium plants and corals planted into the water of a working pond.
 * The plant item used on the bottom of a pond becomes the world block of the species (the wild plant block of its growth form,
 * a coral its wild coral block), marked {@code planted}: a cutting starts small ({@code trimmed}), grows to its full look and the
 * spreading species put out young plants next to themselves, at a pace from the pond's light, temperature, water and salt:
 * fresh-water plants only in fresh ponds, corals only in salt water ponds. Outside a pond the item is refused as before (only in
 * the tank interior). Broken, a planted one gives its plant back.
 */
public final class PondAquaticPlants {
    private PondAquaticPlants() {}

    /** No new plant where this many of the same block stand around it (3 x 3 x 3). */
    public static final int CROWDED = 4;

    public static boolean enabled(PlantSpecies s) {
        return Features.enabled(Feature.POND_AQUATIC_PLANTS) && (!s.marine() || Features.enabled(Feature.CORALS));
    }

    /**
     * The plant item used outside the tank interior: planted when the clicked water is a working pond, null when it is no pond
     * (the caller refuses it as before), FAIL when the pond refuses it (with a message).
     */
    @Nullable
    public static InteractionResult plant(ServerLevel level, UseOnContext ctx, PlantSpecies s, int stage) {
        if (s.land() || !enabled(s)) return null;
        BlockPos clicked = ctx.getClickedPos();
        BlockPos pos = PondPlantLife.waterBlock(level, clicked) ? clicked : clicked.relative(ctx.getClickedFace());
        if (!PondPlantLife.waterBlock(level, pos)) return null;
        Ponds.PondView pond = Ponds.at(level, pos);
        if (pond == null) return null;
        Player player = ctx.getPlayer();
        if (player != null && !player.mayBuild()) return InteractionResult.FAIL;
        String problem = problem(level, pos, s, pond);
        if (problem != null) {
            if (player != null) player.displayClientMessage(Component.translatable("message.bettacraft.aquatic." + problem).withStyle(ChatFormatting.GOLD), true);
            return InteractionResult.FAIL;
        }
        level.setBlock(pos, state(s, stage < Math.max(1, s.stages() / 2)), Block.UPDATE_ALL);
        level.playSound(null, pos, SoundEvents.BIG_DRIPLEAF_PLACE, SoundSource.BLOCKS, 0.8F, 1.3F);
        if (player != null && !player.getAbilities().instabuild) ctx.getItemInHand().shrink(1);
        if (player != null) pond.log("log.bettacraft.pond_plant.planted", org.overengineer.bettacraft.tank.TankCare.nameArg(player),
                "@" + InteriorPlants.item(s, 0).getItem().getDescriptionId());
        return InteractionResult.CONSUME;
    }

    /** Why the species cannot grow at {@code pos} of the pond (a key under {@code message.bettacraft.aquatic.}), or null. */
    @Nullable
    public static String problem(Level level, BlockPos pos, PlantSpecies s, Ponds.PondView pond) {
        if (s.marine() ? Corals.salinityFactor(pond.salinityPpt()) <= 0 : Corals.freshFactor(pond.salinityPpt()) <= 0) {
            return s.marine() ? "pond_needs_salt" : "pond_too_salty";
        }
        if (!s.marine() && WildPlantKind.of(s) == null) return "pond_cannot";
        BlockPos below = pos.below();
        BlockState b = level.getBlockState(below);
        if (!b.isFaceSturdy(level, below, Direction.UP)) return "needs_solid";
        if (s.marine() || s.form() == PlantSpecies.Form.MOSS) return null;
        if (s.form() == PlantSpecies.Form.EPIPHYTE || s.onlyOnHardscape()) return b.is(ModTags.EPIPHYTE_SURFACES) || b.is(net.minecraft.tags.BlockTags.BASE_STONE_OVERWORLD)
                || b.is(net.minecraft.tags.BlockTags.LOGS) ? null : "needs_hardscape";
        return b.is(ModTags.PLANT_SUBSTRATE) || s.alsoOnHardscape() && b.is(ModTags.EPIPHYTE_SURFACES) ? null : "needs_substrate";
    }

    /** The planted world block of a species: small ({@code trimmed}) or grown. */
    public static BlockState state(PlantSpecies s, boolean small) {
        if (s.marine()) {
            return ModBlocks.WILD_CORALS.get(s).get().defaultBlockState().setValue(WildCoralBlock.TRIMMED, small).setValue(WildCoralBlock.PLANTED, true);
        }
        WildPlantBlock b = ModBlocks.WILD_PLANTS.get(WildPlantKind.of(s)).get();
        return b.withSpecies(s).setValue(WildPlantBlock.TRIMMED, small).setValue(WildPlantBlock.PLANTED, true);
    }

    /** Growth rate 0..1 of a species in a pond at the light: light x temperature x nutrients x salt (corals: reef salt and warmth). */
    public static double rate(PlantSpecies s, Ponds.PondView pond, int light) {
        if (pond.frozen()) return 0;
        double l = InteriorPlants.lightFactor(light, PlantSpecies.Light.need(s.light()));
        if (s.marine()) return l * Corals.salinityFactor(pond.salinityPpt()) * Corals.temperatureFactor(pond.waterTemp())
                * Corals.waterFactor(pond.waterQuality(), s.stony());
        double temp = InteriorPlants.temperatureFactor(pond.waterTemp());
        if (s.rolls()) temp = Math.max(0.8, temp); // the Marimo does not mind cool water
        return l * temp * InteriorPlants.nutrientFactor((float) pond.waterQuality()) * Corals.freshFactor(pond.salinityPpt());
    }

    /** The random tick of a planted aquarium plant or coral. */
    public static void randomTick(ServerLevel level, BlockPos pos, BlockState state, RandomSource r) {
        step(level, pos, state, r, level.getMaxLocalRawBrightness(pos));
    }

    /**
     * One random tick of a planted plant with the given light: in a working pond a small one grows to its full look (in half the
     * days the species needs to full size), a grown spreading one puts out a small one next to itself. True when something changed.
     */
    public static boolean step(ServerLevel level, BlockPos pos, BlockState state, RandomSource r, int light) {
        PlantSpecies s = species(state);
        if (s == null || !enabled(s)) return false;
        Ponds.PondView pond = Ponds.at(level, pos);
        if (pond == null) return false;
        double rate = rate(s, pond, light);
        double days = Math.max(0.5, s.daysToFull() / 2);
        if (rate <= 0 || r.nextDouble() >= rate / (PondPlantLife.RANDOM_TICKS_PER_DAY * days)) return false;
        var small = state.getBlock() instanceof WildCoralBlock ? WildCoralBlock.TRIMMED : WildPlantBlock.TRIMMED;
        if (state.getValue(small)) {
            level.setBlock(pos, state.setValue(small, false), Block.UPDATE_CLIENTS);
            return true;
        }
        if (!s.spreads()) return false;
        return spread(level, pos, state, s, pond, r) != null;
    }

    @Nullable
    static BlockPos spread(ServerLevel level, BlockPos pos, BlockState state, PlantSpecies s, Ponds.PondView pond, RandomSource r) {
        int n = 0;
        for (BlockPos q : BlockPos.betweenClosed(pos.offset(-1, -1, -1), pos.offset(1, 1, 1))) if (level.getBlockState(q).is(state.getBlock()) && ++n > CROWDED) return null;
        for (int t = 0; t < 6; t++) {
            int dx = r.nextInt(3) - 1, dz = r.nextInt(3) - 1;
            if (dx == 0 && dz == 0) continue;
            for (int dy : new int[]{0, -1, 1}) {
                BlockPos to = pos.offset(dx, dy, dz);
                if (!PondPlantLife.waterBlock(level, to)) continue;
                Ponds.PondView there = Ponds.at(level, to);
                if (there == null || !there.id().equals(pond.id()) || problem(level, to, s, pond) != null) continue;
                level.setBlock(to, state(s, true), Block.UPDATE_ALL);
                return to;
            }
        }
        return null;
    }

    @Nullable
    private static PlantSpecies species(BlockState state) {
        if (state.getBlock() instanceof WildPlantBlock b && state.getValue(WildPlantBlock.PLANTED)) return b.species(state);
        if (state.getBlock() instanceof WildCoralBlock c && state.getValue(WildCoralBlock.PLANTED)) return c.species();
        return null;
    }
}
