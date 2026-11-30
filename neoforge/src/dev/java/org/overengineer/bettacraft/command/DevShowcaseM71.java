package org.overengineer.bettacraft.command;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import org.overengineer.bettacraft.plants.PlantSpecies;
import org.overengineer.bettacraft.pond.PondStatus;
import org.overengineer.bettacraft.pond.plants.PondPlant;
import org.overengineer.bettacraft.registry.ModItems;
import org.overengineer.bettacraft.tankmates.TankmateSpecies;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * M71 part D: the showcase row "Teiche" (built by {@link DevShowcase} and by the M71 client smoke, which takes its pictures of
 * these ponds): a garden pond of fresh water (every pond fish and every pond plant, a substrate of vanilla blocks, a multiblock
 * filter on the pump and an air pump on pipes), a tropical pond heated by pond heater segments of its multiblock filter
 * (M72; bettas, tankmates, aquarium plants planted in it, a lotus), a salt pond (sea salt, corals, garibaldi and clownfish), a pond
 * joined to a river ("open"), one too big for a pond, and two winter ponds in a frozen biome (one freezes over, the one with a
 * pond heater on its multiblock filter stays open). Every pond is checked after building;
 * what is wrong goes to {@link #PROBLEMS} and the log ({@code [showcase] M71 ...}). {@code at}: the row start at tank height (the
 * ground two below).
 */
public final class DevShowcaseM71 {
    private static final Logger LOGGER = LoggerFactory.getLogger("bettacraft/showcase");
    public static final List<String> PROBLEMS = new ArrayList<>();
    private static final int GAP = 5;

    private DevShowcaseM71() {}

    private static BlockState b(net.minecraft.world.level.block.Block block) {
        return block.defaultBlockState();
    }

    /** A floor of vanilla blocks in patches (sand, gravel, clay, dirt, mud). */
    private static BlockState substrate(int dx, int dz) {
        int k = Math.floorMod(dx / 3 * 7 + dz / 2 * 3, 5);
        return switch (k) {
            case 0 -> b(Blocks.SAND);
            case 1 -> b(Blocks.GRAVEL);
            case 2 -> b(Blocks.CLAY);
            case 3 -> b(Blocks.MUD);
            default -> b(Blocks.DIRT);
        };
    }

    /** Builds the row; returns the positions the M71 client smoke looks at ({@code end}: the x after the row). */
    public static Map<String, BlockPos> row(ServerLevel level, BlockPos at) {
        PROBLEMS.clear();
        Map<String, BlockPos> out = new LinkedHashMap<>();
        BlockPos g0 = at.below(2);
        int x = 0;

        // 1: the garden pond (fresh water): 17 x 11, 2 deep, a shallow shelf in the west for the marsh plants
        DevPonds.Pond garden = DevPonds.pond(level, g0.offset(x + 1, 0, 1), 17, 11, 2, DevShowcaseM71::substrate, b(Blocks.DIRT), b(Blocks.GRASS_BLOCK));
        for (int dz = 0; dz < 11; dz++) for (int dx = 0; dx < 2; dx++) DevPonds.shelf(level, garden, dx, dz, b(Blocks.MUD));
        DevPonds.airPump(level, garden);
        // M72: ponds are filtered by a multiblock filter (four chambers: the outlet over the open water past the shelf's plants)
        DevPonds.multiblockFilter(level, garden, 4, ModItems.FILTER_FOAM.get());
        PondPlant[] tall = {PondPlant.SACRED_LOTUS, PondPlant.MARES_TAIL, PondPlant.CATTAIL, PondPlant.COMMON_REED, PondPlant.FLOWERING_RUSH,
                PondPlant.PICKERELWEED, PondPlant.YELLOW_FLAG_IRIS, PondPlant.ARROWHEAD, PondPlant.MARSH_MARIGOLD};
        for (int i = 0; i < tall.length; i++) {
            BlockPos q = garden.top(i % 2, 1 + i);
            if (!DevPonds.plant(level, q, tall[i], 2)) PROBLEMS.add("garden: " + tall[i] + " not placed at " + q);
            out.put("plant_" + tall[i].id(), q);
        }
        // the young and grown ones of the cattail beside the flowering one (all ages), and bank plants on the north bank
        DevPonds.plant(level, garden.top(1, 3), PondPlant.CATTAIL, 0);
        DevPonds.plant(level, garden.top(1, 5), PondPlant.CATTAIL, 1);
        BlockPos bank = garden.nw().offset(3, 1, -1);
        DevPonds.plant(level, bank, PondPlant.YELLOW_FLAG_IRIS, 2);
        DevPonds.plant(level, bank.east(), PondPlant.MARSH_MARIGOLD, 2);
        out.put("plant_marsh_marigold", bank.east()); // M72: its picture shows the one on the bank (the shelf's stands in the water)
        DevPonds.plant(level, bank.east(2), PondPlant.COMMON_REED, 2);
        out.put("bank", bank);
        PondPlant[] floating = {PondPlant.WATER_LILY_WHITE, PondPlant.WATER_LILY_PINK, PondPlant.WATER_LILY_RED, PondPlant.WATER_LILY_YELLOW, PondPlant.YELLOW_POND_LILY};
        for (int i = 0; i < floating.length; i++) {
            BlockPos q = garden.top(4 + i * 2, 2 + (i % 2) * 5).above();
            if (!DevPonds.plant(level, q, floating[i], 2)) PROBLEMS.add("garden: " + floating[i] + " not placed");
            out.put("plant_" + floating[i].id(), q);
        }
        DevPonds.plant(level, garden.top(12, 4).above(), PondPlant.WATER_LILY_WHITE, 0);
        DevPonds.plant(level, garden.top(12, 5).above(), PondPlant.WATER_LILY_WHITE, 1);
        DevPonds.plant(level, garden.bottom(6, 5), PondPlant.WATER_SOLDIER, 2);
        DevPonds.plant(level, garden.bottom(8, 5), PondPlant.WATER_VIOLET, 2);
        DevPonds.plant(level, garden.bottom(10, 5), PondPlant.WATER_SOLDIER, 0);
        out.put("plant_water_soldier", garden.bottom(6, 5));
        out.put("plant_water_violet", garden.bottom(8, 5));
        Object[][] fish = {{TankmateSpecies.KOI, "kohaku"}, {TankmateSpecies.KOI, "showa"}, {TankmateSpecies.KOI, "ogon"}, {TankmateSpecies.KOI, "tancho"},
                {TankmateSpecies.GOLDFISH, "red"}, {TankmateSpecies.GOLDFISH, "calico"}, {TankmateSpecies.GOLDFISH, "comet"},
                {TankmateSpecies.SHUBUNKIN, null}, {TankmateSpecies.SHUBUNKIN, null}, {TankmateSpecies.GOLDEN_ORFE, "golden"}, {TankmateSpecies.GOLDEN_ORFE, null},
                {TankmateSpecies.SUNBLEAK, null}, {TankmateSpecies.SUNBLEAK, null}, {TankmateSpecies.SUNBLEAK, null}, {TankmateSpecies.BITTERLING, null},
                {TankmateSpecies.BITTERLING, null}, {TankmateSpecies.STICKLEBACK, null}, {TankmateSpecies.STICKLEBACK, null}, {TankmateSpecies.PUMPKINSEED, null}};
        for (int i = 0; i < fish.length; i++) {
            TankmateSpecies s = (TankmateSpecies) fish[i][0];
            String v = (String) fish[i][1];
            if (v != null && !s.varieties().contains(v)) v = null;
            Entity e = DevPonds.fish(level, garden.bottom(3 + i % 10, 2 + (i / 10) * 4), s, v, i % 2 == 0, i * 37F);
            if (e == null) PROBLEMS.add("garden: no " + s);
            else out.putIfAbsent("fish_" + s.id(), e.blockPosition());
        }
        DevPonds.settle(level, garden, 3);
        expect(garden, PondStatus.POND, "garden pond");
        if (garden.pump().multiblockFilters() != 1) PROBLEMS.add("garden pond: its multiblock filter does not run for it"); // M72
        out.put("garden", garden.center());
        out.put("garden_pump", garden.pumpPos());
        x += 17 + 2 + GAP;

        // 2: the tropical pond, heated by two pond heater segments of its multiblock filter (27 °C, M72): bettas, tankmates,
        // aquarium plants and a lotus
        DevPonds.Pond tropic = DevPonds.pond(level, g0.offset(x + 1, 0, 1), 9, 7, 2, (dx, dz) -> b(Blocks.SAND), b(Blocks.DIRT), b(Blocks.STONE_BRICKS));
        DevPonds.shelf(level, tropic, 0, 0, b(Blocks.MUD));
        DevPonds.airPump(level, tropic);
        var tropicFilter = DevPonds.multiblockFilter(level, tropic, 3, ModItems.CERAMIC_RINGS.get(),
                org.overengineer.bettacraft.registry.ModBlocks.POND_HEATER.get(), org.overengineer.bettacraft.registry.ModBlocks.POND_HEATER.get());
        tropic.pump().data().setTargetTemp(27F);
        PlantSpecies[] aq = {PlantSpecies.AMAZON_SWORD, PlantSpecies.CRYPT_GREEN, PlantSpecies.CRYPT_FLAMINGO, PlantSpecies.ROTALA};
        for (int i = 0; i < aq.length; i++) {
            DevPonds.aquatic(level, tropic.bottom(2 + i * 2, 5), aq[i], i == 3);
            out.put("aquatic_" + aq[i].id(), tropic.bottom(2 + i * 2, 5));
        }
        DevPonds.plant(level, tropic.top(0, 0), PondPlant.SACRED_LOTUS, 2);
        DevPonds.betta(level, tropic.bottom(3, 2), false, 711);
        DevPonds.betta(level, tropic.bottom(5, 2), true, 712);
        DevPonds.betta(level, tropic.bottom(6, 3), true, 713);
        for (int i = 0; i < 4; i++) DevPonds.fish(level, tropic.bottom(2 + i, 1), TankmateSpecies.ZEBRA_DANIO, null, i % 2 == 0, i * 50F);
        for (int i = 0; i < 3; i++) DevPonds.fish(level, tropic.bottom(6, 1 + i), TankmateSpecies.GUPPY, null, i % 2 == 0, i * 50F);
        DevPonds.settle(level, tropic, 3);
        expect(tropic, PondStatus.POND, "tropical pond");
        if (tropic.pump().multiblockFilters() != 1 || tropicFilter.heatBlocks() < 512) PROBLEMS.add("tropical pond: its multiblock filter with the pond heaters does not run for it ("
                + tropic.pump().multiblockFilters() + " filters, " + tropic.pump().heatBlocks() + " blocks, problem " + tropicFilter.problem() + ")");
        out.put("tropic", tropic.center());
        out.put("tropic_pump", tropic.pumpPos());
        out.put("tropic_filter", tropicFilter.getBlockPos()); // M72
        x += 9 + 2 + GAP;

        // 3: the salt pond (sea water, a pond heater segment on its multiblock filter for the corals' warmth): corals, garibaldi and clownfish
        DevPonds.Pond salt = DevPonds.pond(level, g0.offset(x + 1, 0, 1), 8, 6, 2, (dx, dz) -> b(Blocks.SAND), b(Blocks.STONE), b(Blocks.SMOOTH_SANDSTONE));
        salt.pump().data().setSalinity(35F);
        DevPonds.airPump(level, salt);
        DevPonds.multiblockFilter(level, salt, 2, ModItems.CERAMIC_RINGS.get(), org.overengineer.bettacraft.registry.ModBlocks.POND_HEATER.get());
        salt.pump().data().setTargetTemp(24F);
        PlantSpecies[] corals = {PlantSpecies.ZOANTHUS, PlantSpecies.MUSHROOM_CORAL, PlantSpecies.LEATHER_CORAL, PlantSpecies.HAMMER_CORAL, PlantSpecies.ACROPORA};
        for (int i = 0; i < corals.length; i++) {
            if (!org.overengineer.bettacraft.registry.ModBlocks.WILD_CORALS.containsKey(corals[i])) continue;
            DevPonds.aquatic(level, salt.bottom(1 + i, 4), corals[i], false);
            out.put("coral_" + corals[i].id(), salt.bottom(1 + i, 4));
        }
        Entity g1 = DevPonds.fish(level, salt.bottom(2, 1), TankmateSpecies.GARIBALDI, null, false, 0F);
        DevPonds.fish(level, salt.bottom(5, 1), TankmateSpecies.GARIBALDI, null, true, 90F);
        DevPonds.fish(level, salt.bottom(3, 2), TankmateSpecies.OCELLARIS_CLOWNFISH, null, false, 0F);
        DevPonds.fish(level, salt.bottom(4, 2), TankmateSpecies.OCELLARIS_CLOWNFISH, null, true, 0F);
        if (g1 != null) out.put("fish_garibaldi", g1.blockPosition());
        DevPonds.settle(level, salt, 3);
        expect(salt, PondStatus.POND, "salt pond");
        if (salt.pump().data().salinity() < 30) PROBLEMS.add("salt pond: salinity " + salt.pump().data().salinity());
        out.put("salt", salt.center());
        out.put("salt_pump", salt.pumpPos());
        x += 8 + 2 + GAP;

        // 4: a pond joined to a river: open water, no pond care
        BlockPos onw = g0.offset(x + 1, 0, 1);
        DevPonds.biome(level, onw.offset(-1, -3, -1), onw.offset(6, 3, 5), "minecraft:river");
        DevPonds.Pond open = DevPonds.pond(level, onw, 6, 5, 2, (dx, dz) -> b(Blocks.GRAVEL), b(Blocks.DIRT), b(Blocks.GRASS_BLOCK));
        DevPonds.fish(level, open.bottom(2, 2), TankmateSpecies.GOLDFISH, "red", true, 0F);
        open.pump().rescan(level);
        expect(open, PondStatus.OPEN, "open pond");
        out.put("open", open.center());
        out.put("open_pump", open.pumpPos());
        x += 6 + 2 + GAP;

        // 5: a pond too big for a pond (22 x 12 x 4 = 1056 water blocks, two of them raised)
        DevPonds.Pond big = DevPonds.pond(level, g0.offset(x + 1, 0, 1), 22, 12, 4, (dx, dz) -> b(Blocks.DIRT), b(Blocks.DIRT), b(Blocks.STONE_BRICKS));
        big.pump().rescan(level);
        expect(big, PondStatus.TOO_BIG, "big pond");
        out.put("big", big.center());
        out.put("big_pump", big.pumpPos());
        x += 22 + 2 + GAP;

        // 6: two winter ponds in a frozen biome: the one without a heater freezes over, the one with a pond heater on its multiblock filter
        // stays open
        BlockPos wnw = g0.offset(x + 1, 0, 1);
        DevPonds.biome(level, wnw.offset(-6, -3, -2), wnw.offset(18, 4, 7), "minecraft:frozen_peaks");
        DevPonds.Pond cold = DevPonds.pond(level, wnw, 5, 4, 2, (dx, dz) -> b(Blocks.GRAVEL), b(Blocks.DIRT), b(Blocks.SNOW_BLOCK));
        DevPonds.fish(level, cold.bottom(2, 1), TankmateSpecies.GOLDFISH, "red", true, 0F);
        DevPonds.Pond warm = DevPonds.pond(level, wnw.offset(10, 0, 0), 5, 4, 2, (dx, dz) -> b(Blocks.GRAVEL), b(Blocks.DIRT), b(Blocks.SNOW_BLOCK));
        var warmFilter = DevPonds.multiblockFilter(level, warm, 2, ModItems.FILTER_FOAM.get(), org.overengineer.bettacraft.registry.ModBlocks.POND_HEATER.get());
        warm.pump().data().setTargetTemp(12F);
        DevPonds.fish(level, warm.bottom(2, 1), TankmateSpecies.GOLDFISH, "red_white", false, 0F);
        for (int i = 0; i < 40; i++) {
            org.overengineer.bettacraft.pond.PondCare.care(level, cold.pump(), 200);
            org.overengineer.bettacraft.pond.PondCare.care(level, warm.pump(), 200);
            warmFilter.run(level, false);
        }
        cold.pump().rescan(level);
        warm.pump().rescan(level);
        expect(cold, PondStatus.POND, "winter pond");
        expect(warm, PondStatus.POND, "heated winter pond");
        if (!cold.pump().frozen()) PROBLEMS.add("winter pond: not frozen (water " + cold.pump().waterTemp() + " °C, air " + cold.pump().airTemp() + ")");
        if (warm.pump().frozen()) PROBLEMS.add("heated winter pond: frozen (water " + warm.pump().waterTemp() + " °C)");
        out.put("cold", cold.center());
        out.put("cold_pump", cold.pumpPos());
        out.put("warm", warm.center());
        out.put("warm_pump", warm.pumpPos());
        x += 20 + GAP;
        out.put("end", at.offset(x, 0, 0));
        if (PROBLEMS.isEmpty()) LOGGER.info("[showcase] M71 ponds: all as expected");
        else LOGGER.error("[showcase] M71 ponds: {} problem(s): {}", PROBLEMS.size(), PROBLEMS);
        return out;
    }

    private static void expect(DevPonds.Pond p, PondStatus want, String what) {
        if (p.pump().status() != want) PROBLEMS.add(what + ": " + p.pump().status() + " instead of " + want + " (" + p.pump().waterBlocks() + " water blocks)");
    }
}
