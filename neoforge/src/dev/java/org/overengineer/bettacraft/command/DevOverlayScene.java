package org.overengineer.bettacraft.command;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import org.overengineer.bettacraft.BettaCraft;
import org.overengineer.bettacraft.entity.betta.BettaEntity;
import org.overengineer.bettacraft.entity.betta.LifeStage;
import org.overengineer.bettacraft.genetics.BettaVarietyTable;
import org.overengineer.bettacraft.registry.ModBlocks;
import org.overengineer.bettacraft.registry.ModEntities;
import org.overengineer.bettacraft.tank.TankBlockEntity;
import org.overengineer.bettacraft.tank.TankInhabitants;
import org.overengineer.bettacraft.tank.TankMultiblock;
import org.overengineer.bettacraft.tankmates.TankmateGenes;
import org.overengineer.bettacraft.tankmates.TankmateSpecies;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * M69.5, development only: the scene of the overlay smoke ({@code -Psmoketestoverlays}): every block of ours with overlay lines and
 * every kind of animal, each as a {@link Target} the client looks at (unsneaked and sneaked). The stations: the water change at a
 * named tank (the tank, its two rows of cabinets, the controller, the level sensor, the drain, the reservoir, steel pipes), a multiblock
 * filter with a pipe bundle at a tank with guppies, an unnamed tank with an external filter, bettas and a frog, a paludarium, a
 * terrarium, mobs in glass, a big fish, a row with every other device of ours (one of each block with a block entity, the lights) and
 * a pool with a wild betta, a wild critter and an aquarist.
 */
public final class DevOverlayScene {
    private static final Logger LOGGER = LoggerFactory.getLogger("bettacraft/smoketest");

    /** One thing to look at: a block (from {@code from}, null = the first free side) or an entity; the per-target expectations. */
    public static final class Target {
        public final String id;
        public final String group;
        public final BlockPos pos;
        @Nullable public final UUID entity;
        @Nullable public Direction from;
        /** M69.5 point 13: the power costs the smoke sets before looking at this target (null: as they are). */
        @Nullable public org.overengineer.bettacraft.config.ServerConfig.PowerCosts costs;
        /** Regular expressions (English) of lines that must be there unsneaked / sneaked, and of lines that must not. */
        public final List<String> plain = new ArrayList<>(), sneak = new ArrayList<>(), plainNot = new ArrayList<>(), sneakNot = new ArrayList<>();

        Target(String id, String group, BlockPos pos, @Nullable UUID entity) {
            this.id = id;
            this.group = group;
            this.pos = pos;
            this.entity = entity;
        }

        Target from(Direction d) {
            from = d;
            return this;
        }

        /** M79: the eye of the look at an entity, as an offset from the entity's centre (null: {@link #from}). */
        @Nullable public net.minecraft.world.phys.Vec3 eye;

        Target eye(double dx, double dy, double dz) {
            eye = new net.minecraft.world.phys.Vec3(dx, dy, dz);
            return this;
        }

        Target costs(org.overengineer.bettacraft.config.ServerConfig.PowerCosts c) {
            costs = c;
            return this;
        }

        Target plain(String... re) {
            plain.addAll(List.of(re));
            return this;
        }

        Target sneak(String... re) {
            sneak.addAll(List.of(re));
            return this;
        }

        Target plainNot(String... re) {
            plainNot.addAll(List.of(re));
            return this;
        }

        Target sneakNot(String... re) {
            sneakNot.addAll(List.of(re));
            return this;
        }
    }

    /** Lines of a tank's short view that must never be there: the amounts of water and energy (only while sneaking). */
    private static final String[] NO_AMOUNTS = {".*/ [\\d,]+ mB$", ".*/ [\\d,]+ FE.*"};

    private DevOverlayScene() {}

    /** Builds the scene with its row start at {@code at} (tank height; the ground two below); returns the targets in order. */
    public static List<Target> build(ServerLevel level, BlockPos at) {
        List<Target> out = new ArrayList<>();
        clear(level, at.offset(-4, -2, -6), at.offset(150, 8, 14));
        RandomSource r = RandomSource.create(695);
        int x = 0;
        // 1: the water change at a named tank: tank 3 x 2 x 2 on two rows of cabinets (the front row with the filter), the controller
        // east at z 1, fresh water from a reservoir (south), old water into a drain (north), the level sensor west
        Map<String, BlockPos> p = new LinkedHashMap<>();
        DevShowcaseM68.contact(level, at.offset(x, 0, 0), true, false, p, "c");
        BlockPos t = p.get("c_tank");
        out.add(new Target("tank_named_front_low", "tank_named", t, null).from(Direction.NORTH)
                .plain("^Wasserwechsel am Becken – \\d+ ?% \\(.*\\)$", "^Sneak for details.*").plainNot(NO_AMOUNTS)
                .sneak("^Glass: .*", "^Water [\\d.]+ °C$", "^Water: [\\d,]+ / [\\d,]+ mB$", "^Animals: .*", "^Small animals: .*|.*shrimp.*|.*Shrimp.*"));
        out.add(new Target("tank_named_front_high_right", "tank_named", t.offset(2, 1, 0), null).from(Direction.NORTH)
                .plain("^Wasserwechsel am Becken – .*").plainNot(NO_AMOUNTS).sneak("^Water: [\\d,]+ / [\\d,]+ mB$"));
        out.add(new Target("tank_named_top_back", "tank_named", t.offset(1, 1, 1), null).from(Direction.UP)
                .plain("^Wasserwechsel am Becken – .*").plainNot(NO_AMOUNTS).sneak("^Water: [\\d,]+ / [\\d,]+ mB$"));
        for (int i = 0; i < 3; i++)
            out.add(new Target("cabinet_front_" + i, "cabinet_front", t.offset(i, -1, 0), null).from(Direction.NORTH)
                    .plain("^Filter: 1 heater.*", "^Storage: \\d+ items$", "^Pumps into: Wasserwechsel am Becken$").plainNot(NO_AMOUNTS));
        out.add(new Target("cabinet_back_0", "cabinet_back", t.offset(0, -1, 1), null).from(Direction.WEST).plain("^Filter: .*", "^Storage: \\d+ items$")); // M79.5: a cabinet of a group shows the group's filter
        out.add(new Target("water_change_controller", "", p.get("c_changer"), null).from(Direction.EAST));
        out.add(new Target("level_sensor", "", p.get("c_sensor"), null).from(Direction.NORTH));
        out.add(new Target("drain", "", p.get("c_drain"), null).from(Direction.NORTH));
        out.add(new Target("reservoir", "", p.get("c_reservoir"), null).from(Direction.EAST)
                .plainNot(NO_AMOUNTS).sneak("^Water: [\\d,]+ / [\\d,]+ mB$"));
        out.add(new Target("steel_pipe_closed_side", "", t.offset(3, 0, 0), null).from(Direction.NORTH).plain(".*mB/s.*"));
        out.add(new Target("steel_pipe", "", t.offset(4, 0, 2), null).from(Direction.SOUTH).plain(".*mB/s.*"));
        x += 12;
        // 2: a multiblock filter (chambers x 6, y 0..1, the pump head on top, inlet and outlet x 5) with a bundle of two intake lines
        // at a tank with guppies
        p.clear();
        DevShowcaseM68.sameRoleBundle(level, at.offset(x, 0, 0), p, r);
        BlockPos s = p.get("same_tank");
        BlockPos ch = s.offset(6, 0, 1);
        out.add(new Target("tank_bundle", "", s, null).from(Direction.NORTH).plain("^Bündel: zwei Zuläufe – .*").plainNot(NO_AMOUNTS));
        out.add(new Target("filter_chamber_low", "mb_filter", ch, null).from(Direction.EAST));
        out.add(new Target("filter_chamber_high", "mb_filter", ch.above(), null).from(Direction.EAST));
        out.add(new Target("filter_pump_head", "mb_filter", ch.above(2), null).from(Direction.EAST));
        out.add(new Target("filter_inlet", "mb_filter", ch.west(), null).from(Direction.SOUTH));
        out.add(new Target("filter_outlet", "mb_filter", ch.west().above(), null).from(Direction.NORTH));
        out.add(new Target("pipe_bundle", "", p.get("same_bundle"), null).from(Direction.SOUTH).plain("^Pipe 1: .*", "^Pipe 2: .*"));
        out.add(new Target("glass_pipe", "", s.offset(5, 0, -1), null).from(Direction.NORTH).plain(".*mB/s.*"));
        Entity guppy = front(level, s, 3, 2, ModEntities.TANKMATES.get(TankmateSpecies.GUPPY).get());
        if (guppy != null) out.add(new Target("guppy", "", s, guppy.getUUID()).plain("^. (Female|Male), .*", "^Health \\d+%.*", "^Sneak for details$")
                .sneak("^Lives in: Bündel: zwei Zuläufe$"));
        x += 10;
        // 3: an unnamed tank with an external filter (west, a large heater), two bettas (one named) and a frog
        TankBlockEntity u = DevShowcase.tank(level, at.offset(x, 0, 0), 3, 2, 2, 0F, true);
        BlockPos ut = at.offset(x, 0, 0);
        BlockPos ef = ut.west();
        level.setBlockAndUpdate(ef.below(), Blocks.POLISHED_ANDESITE.defaultBlockState());
        level.setBlockAndUpdate(ef, ModBlocks.EXTERNAL_FILTER.get().defaultBlockState()
                .setValue(org.overengineer.bettacraft.equipment.ExternalFilterBlock.FACING, Direction.EAST));
        if (level.getBlockEntity(ef) instanceof org.overengineer.bettacraft.equipment.ExternalFilterBlockEntity f)
            f.insertHeater(new net.minecraft.world.item.ItemStack(org.overengineer.bettacraft.registry.ModItems.HEATER_LARGE.get()));
        org.overengineer.bettacraft.tank.TankEquipment.invalidate(u);
        DevShowcase.betta(level, u, BettaVarietyTable.VARIETIES.getFirst().example(), false);
        DevShowcase.betta(level, u, BettaVarietyTable.VARIETIES.get(1).example(), true);
        DevShowcase.frog(level, u);
        out.add(new Target("tank_unnamed", "", ut.offset(2, 1, 0), null).from(Direction.NORTH).plain("^Aquarium – \\d+ ?% \\(.*\\)$", "^Sneak for details.*")
                .plainNot(NO_AMOUNTS).sneak("^Water: [\\d,]+ / [\\d,]+ mB$", "^\\s*♀ .* hungry$")); // M79.9: the female betta is hungry
        out.add(new Target("external_filter", "", ef, null).from(Direction.NORTH).plain("^Heaters: 1 .*", "^Pumps into the tank$").plainNot(NO_AMOUNTS));
        List<Entity> bettas = new ArrayList<>();
        for (Entity e : TankInhabitants.liveInhabitants(level, u.getTank())) if (e instanceof BettaEntity) bettas.add(e);
        bettas.sort(java.util.Comparator.comparing(e -> ((BettaEntity) e).isFemale())); // the male first (the order of the inhabitants differs)
        if (!bettas.isEmpty()) {
            bettas.getFirst().setCustomName(Component.literal("Indigo"));
            place(bettas.getFirst(), ut, 0, 0);
            out.add(new Target("betta_named", "", ut, bettas.getFirst().getUUID()).plain("^Indigo.*", "^Betta \\(.*\\)$", "^. (Female|Male), .*", "^Health .*", "^Sneak for details$"));
        }
        if (bettas.size() > 1) {
            // M79.9: more than half hungry (three quarters of the days until hunger makes it sick): "hungry" in the tank's list
            ((BettaEntity) bettas.get(1)).health().feedPoorly(org.overengineer.bettacraft.entity.betta.BettaCare.params().daysUntilSick() * 0.75);
            place(bettas.get(1), ut, 1, 0);
            out.add(new Target("betta_female", "", ut.east(), bettas.get(1).getUUID()).plain("^Betta \\(.*\\)$", "^. Female, .*"));
        }
        for (Entity e : TankInhabitants.liveInhabitants(level, u.getTank())) {
            if (!(e instanceof org.overengineer.bettacraft.entity.frog.DwarfFrogEntity frog)) continue;
            frog.setFemale(true); // the same in every run (the compare script compares the runs)
            place(e, ut, 2, 0);
            out.add(new Target("dwarf_frog", "", ut.east(2), e.getUUID()).plain("^. (Female|Male), .*", "^Health \\d+%.*").sneak("^Lives in: Aquarium$"));
        }
        x += 6;
        // 4: a paludarium (half the water) with a slider
        TankBlockEntity pc = DevShowcase.tank(level, at.offset(x, 0, 0), 3, 2, 2, 0F, false);
        var pr = DevShowcase.region(level, pc, Blocks.SAND.defaultBlockState());
        ServerLevel in = org.overengineer.bettacraft.tank.interior.InteriorManager.interiorLevel(level.getServer());
        for (int ix = pr.sizeX() / 2; ix < pr.sizeX(); ix++) for (int iz = 0; iz < pr.sizeZ(); iz++) {
            int h = Math.min(24, 2 + (ix - pr.sizeX() / 2) * 2);
            for (int iy = 0; iy < h; iy++) in.setBlock(pr.toWorld(ix, iy, iz), iy == h - 1 ? Blocks.GRASS_BLOCK.defaultBlockState() : Blocks.DIRT.defaultBlockState(), 2);
        }
        org.overengineer.bettacraft.tank.TankInteractions.changeWater(level, pc, 4000);
        org.overengineer.bettacraft.terrarium.TankClimate.refreshMode(level, pc);
        DevShowcase.herp(level, pc, org.overengineer.bettacraft.terrarium.HerpSpecies.SLIDER, true, 0);
        out.add(new Target("tank_paludarium", "", at.offset(x + 2, 1, 0), null).from(Direction.NORTH).plain("^Paludarium.*", "^Air .*").plainNot(NO_AMOUNTS)
                .sneak("^Water: [\\d,]+ / [\\d,]+ mB$"));
        animal(level, out, "herp_slider", pc, at.offset(x, 0, 0), null);
        x += 6;
        // 5: a dry terrarium with a leopard gecko under a basking lamp
        TankBlockEntity dc = DevShowcase.tank(level, at.offset(x, 0, 0), 2, 2, 2, 0F, false);
        level.setBlockAndUpdate(at.offset(x + 1, 2, 1), ModBlocks.BASKING_LAMP.get().defaultBlockState());
        org.overengineer.bettacraft.terrarium.TankClimate.refreshMode(level, dc);
        DevShowcase.herp(level, dc, org.overengineer.bettacraft.terrarium.HerpSpecies.LEOPARD_GECKO, false, 0);
        out.add(new Target("tank_terrarium", "", at.offset(x + 1, 1, 0), null).from(Direction.NORTH).plain("^Terrarium.*", "^Air .*")
                .plainNot(NO_AMOUNTS).sneakNot("^Water: [\\d,]+ / [\\d,]+ mB$"));
        out.add(new Target("basking_lamp", "", at.offset(x + 1, 2, 1), null).from(Direction.UP));
        animal(level, out, "herp_gecko", dc, at.offset(x, 0, 0), null);
        x += 5;
        // 6: mobs in glass
        TankBlockEntity gc = DevShowcase.tank(level, at.offset(x, 0, 0), 2, 2, 2, 0F, true);
        DevShowcase.glassMob(level, gc, net.minecraft.world.entity.EntityTypes.DROWNED, false);
        animal(level, out, "glass_mob_drowned", gc, at.offset(x, 0, 0), "^Health \\d+%.*");
        x += 5;
        // 7: a big fish (put in by hand: the smoke does not need the size rule)
        TankBlockEntity bc = DevShowcase.tank(level, at.offset(x, 0, 0), 4, 2, 3, 0F, true);
        var ray = org.overengineer.bettacraft.tankmates.TankmateBreeding.spawn(level, bc, TankmateSpecies.MOTORO_STINGRAY, TankmateGenes.wild(TankmateSpecies.MOTORO_STINGRAY),
                true, LifeStage.ADULT, 0, net.minecraft.world.phys.Vec3.atCenterOf(at.offset(x + 1, 0, 0)));
        if (ray != null) {
            place(ray, at.offset(x, 0, 0), 1, 0);
            out.add(new Target("big_fish_stingray", "", at.offset(x + 1, 0, 0), ray.getUUID()).plain("^. Female, .*", "^Health \\d+%.*"));
        }
        x += 7;
        // 8: every other block of ours with a block entity (devices, breeders, monitors ...) and the lights, one per two blocks
        floor(level, at.offset(x - 1, -2, -3), at.offset(x + 2 * devices().size() + 1, -2, 2));
        for (Block b : devices()) {
            BlockPos d = at.offset(x, -1, 0);
            level.setBlockAndUpdate(d, b.defaultBlockState());
            out.add(new Target("device_" + BuiltInRegistries.BLOCK.getKey(b).getPath(), "", d, null).from(Direction.NORTH));
            x += 2;
        }
        // M79.6: culture jars on a block: a ripe one and two fresh ones, one line each (three jars: the look from the north hits the
        // front jar; the middle of two or four jars is a gap)
        // (ports: behind the last device, so the pond and everything after it stay where they were in 1.66.0: one block further
        // east, the swimming views of the pond fish looked over the cod, the betta and the goldfish)
        BlockPos jarAt = at.offset(x - 2, -1, -3);
        level.setBlockAndUpdate(jarAt.below(), Blocks.STONE.defaultBlockState());
        DevShowcaseM796.jars(level, jarAt, List.of(org.overengineer.bettacraft.registry.ModItems.INFUSORIA_CULTURE.get(),
                org.overengineer.bettacraft.registry.ModItems.ROTIFER_CULTURE.get(), org.overengineer.bettacraft.registry.ModItems.CRICKET_CULTURE.get()), 1);
        String fresh = "^Rotifer Culture: ripe in [\\d.]+ days \\(\\d+ min\\)$", crickets = "^Cricket Culture: ripe in [\\d.]+ days \\(\\d+ min\\)$";
        out.add(new Target("culture_jars", "", jarAt, null).from(Direction.NORTH).plain("^Infusoria Culture: ripe$", fresh, crickets)
                .sneak("^Infusoria Culture: ripe$", fresh, crickets));
        x += 2;
        // 9: a pool with a wild betta and a wild critter, an aquarist beside it
        BlockPos pool = at.offset(x, -2, 0);
        for (int dx = 0; dx < 4; dx++) for (int dz = 0; dz < 3; dz++) {
            level.setBlockAndUpdate(pool.offset(dx, -1, dz), Blocks.SAND.defaultBlockState());
            level.setBlockAndUpdate(pool.offset(dx, 0, dz), Blocks.WATER.defaultBlockState());
        }
        BettaEntity wild = ModEntities.BETTA.get().create(level, net.minecraft.world.entity.EntitySpawnReason.MOB_SUMMONED);
        if (wild != null) {
            wild.snapTo(pool.getX() + 0.5, pool.getY() + 0.2, pool.getZ() + 0.5, 90F, 0F);
            wild.setPersistenceRequired();
            level.addFreshEntity(wild);
            org.overengineer.bettacraft.client.SmokeFreeze.freeze(wild, true);
            out.add(new Target("betta_wild", "", pool, wild.getUUID()).from(Direction.UP).plain("^Betta \\(.*\\)$"));
        }
        var critter = ModEntities.WILD_CRITTER.get().create(level, net.minecraft.world.entity.EntitySpawnReason.MOB_SUMMONED);
        if (critter != null) {
            var k = new org.overengineer.bettacraft.critters.Critter(0, org.overengineer.bettacraft.critters.CritterSpecies.TYLOMELANIA, true,
                    org.overengineer.bettacraft.critters.CritterGenes.WILD, 0, 0, 0);
            k.age = org.overengineer.bettacraft.critters.CritterSpecies.TYLOMELANIA.juvenileDays() + 2;
            critter.setAnimal(k);
            critter.snapTo(pool.getX() + 2.5, pool.getY() + 0.05, pool.getZ() + 0.5, 90F, 0F);
            critter.setPersistenceRequired();
            level.addFreshEntity(critter);
            org.overengineer.bettacraft.client.SmokeFreeze.freeze(critter, false);
            out.add(new Target("wild_critter", "", pool.east(2), critter.getUUID()).from(Direction.UP));
        }
        var aq = ModEntities.HIRED_AQUARIST.get().create(level, net.minecraft.world.entity.EntitySpawnReason.MOB_SUMMONED);
        if (aq != null) {
            aq.setNoAi(true);
            aq.snapTo(pool.getX() + 5.5, at.getY() - 1, pool.getZ() + 1.5, 180F, 0F);
            aq.setYHeadRot(180F);
            aq.setYBodyRot(180F);
            level.addFreshEntity(aq);
            out.add(new Target("aquarist", "", pool.offset(5, 1, 1), aq.getUUID()).from(Direction.NORTH).plain(".*"));
        }
        // M71 part D: a water lily on the pool, which is no pond: decoration
        DevPonds.plant(level, pool.offset(3, 1, 2), org.overengineer.bettacraft.pond.plants.PondPlant.WATER_LILY_WHITE, 2);
        out.add(new Target("pond_plant_no_pond", "", pool.offset(3, 1, 2), null).from(Direction.UP).plain("^No pond: decoration, it does not grow$"));
        x += 9;
        // 11 (M71 part D): a pond (7 x 5, 2 deep, a shallow shelf in the west) with its pump, a pond plant of each form, an aquarium
        // plant planted in it, a koi and a goldfish; a small salt pond with a garibaldi beside it
        x += pondStation(level, out, at.offset(x, -2, 0));
        // M79: fish in a pond seen from outside at an angle, from above and swimming, with and without plants on the water
        x += pondViewStation(level, out, at.offset(x, -2, 0));
        // 10 (M69.5 point 13): devices without power, the last targets (the smoke sets power.costs EASY for them; the stores are empty):
        // a tank with an external filter (west), a light on it and a water pump in front of it
        var easy = org.overengineer.bettacraft.config.ServerConfig.PowerCosts.EASY;
        TankBlockEntity nc = DevShowcase.tank(level, at.offset(x, 0, 0), 2, 1, 2, 0F, true);
        BlockPos nt = at.offset(x, 0, 0);
        level.setBlockAndUpdate(nt.west().below(), Blocks.POLISHED_ANDESITE.defaultBlockState());
        level.setBlockAndUpdate(nt.west(), ModBlocks.EXTERNAL_FILTER.get().defaultBlockState()
                .setValue(org.overengineer.bettacraft.equipment.ExternalFilterBlock.FACING, Direction.EAST));
        level.setBlockAndUpdate(nt.offset(1, 1, 1), ModBlocks.TANK_LIGHT.get().defaultBlockState());
        BlockPos np = nt.offset(3, -1, 0);
        level.setBlockAndUpdate(np, ModBlocks.WATER_PUMP.get().defaultBlockState());
        nc.getTank().setPowerBuffer(0);
        org.overengineer.bettacraft.tank.TankEquipment.invalidate(nc);
        out.add(new Target("nopower_tank", "", nt.east(), null).from(Direction.NORTH).costs(easy).plain("^No power$", "^Sneak for details.*")
                .sneak("^Power: .*no power!$"));
        out.add(new Target("nopower_external_filter", "", nt.west(), null).from(Direction.NORTH).costs(easy).plain("^no power!$"));
        out.add(new Target("nopower_light", "", nt.offset(1, 1, 1), null).from(Direction.UP).costs(easy).plain("^No power$"));
        out.add(new Target("nopower_water_pump", "", np, null).from(Direction.NORTH).costs(easy).plain("^No power$"));
        org.overengineer.bettacraft.plumbing.PipeUpdates.flush(level);
        LOGGER.info("[smoketest] overlays: scene at {} with {} targets", at, out.size());
        return out;
    }

    /** M71 part D: the pond station (from the ground block {@code g} at its north-west corner); returns its width. */
    private static int pondStation(ServerLevel level, List<Target> out, BlockPos g) {
        floor(level, g.offset(-4, 0, -3), g.offset(14, 0, 8));
        DevPonds.Pond p = DevPonds.pond(level, g, 7, 5, 2, (dx, dz) -> dx % 2 == 0 ? Blocks.SAND.defaultBlockState() : Blocks.GRAVEL.defaultBlockState(),
                Blocks.DIRT.defaultBlockState(), Blocks.GRASS_BLOCK.defaultBlockState());
        for (int dz = 0; dz < 5; dz++) DevPonds.shelf(level, p, 0, dz, Blocks.DIRT.defaultBlockState());
        BlockPos ext = DevPonds.devices(level, p, 1, true); // M72: an external filter on the lines does nothing for the pond
        var mbHead = DevPonds.multiblockFilter(level, p, 2, org.overengineer.bettacraft.registry.ModItems.CERAMIC_RINGS.get(),
                org.overengineer.bettacraft.registry.ModBlocks.POND_HEATER.get()); // M72: the pond's filter with a pond heater segment
        // M72: a filter of its own (no pond) with seven segments: six count, the seventh is ignored (screen and overlays say so)
        var seven = DevPonds.multiblockFilter(level, g.offset(1, 0, 7), Direction.EAST, 2, org.overengineer.bettacraft.registry.ModItems.FILTER_FOAM.get(),
                sevenSegments());
        // the plants of a working pond grow and spread on random ticks: their stages must stay as set while the overlays are read
        level.getGameRules().set(net.minecraft.world.level.gamerules.GameRules.RANDOM_TICK_SPEED, 0, level.getServer());
        BlockPos lily = p.top(4, 1).above(), cattail = p.top(0, 1), marigold = p.top(0, 3), soldier = p.bottom(5, 3), sword = p.bottom(3, 3);
        DevPonds.plant(level, lily, org.overengineer.bettacraft.pond.plants.PondPlant.WATER_LILY_WHITE, 2);
        DevPonds.plant(level, cattail, org.overengineer.bettacraft.pond.plants.PondPlant.CATTAIL, 2);
        DevPonds.plant(level, marigold, org.overengineer.bettacraft.pond.plants.PondPlant.MARSH_MARIGOLD, 2);
        DevPonds.plant(level, soldier, org.overengineer.bettacraft.pond.plants.PondPlant.WATER_SOLDIER, 1);
        DevPonds.aquatic(level, sword, org.overengineer.bettacraft.plants.PlantSpecies.AMAZON_SWORD, false);
        Entity koi = DevPonds.fish(level, p.bottom(2, 1), TankmateSpecies.KOI, "kohaku", true, 180F);
        Entity gold = DevPonds.fish(level, p.bottom(5, 1), TankmateSpecies.GOLDFISH, "red", false, 180F);
        DevPonds.settle(level, p, 3);
        if (koi != null) DevPonds.freeze(koi, 180F);
        if (gold != null) DevPonds.freeze(gold, 180F);
        String grows = "^Grows in this pond$|^Rests.*|^In a pond$"; // WTHIT: the client's guess
        out.add(new Target("pond_pump", "", p.pumpPos(), null).from(Direction.EAST) /* M72: the filter stands on it: from the water */
                .plain("^Pond: \\d+ water blocks, [\\d.]+ °C, \\d+ animals$", "^Water quality \\d+%, oxygen .*", "^Sneak for details$")
                .plain("^External filters do nothing here \\(1\\): use a multiblock filter$")
                .sneak("^Depth \\d+, surface \\d+, plants \\d+$", "^Air .* °C, nitrate .*", "^Filters 1, heaters 1, air pumps 1, lines \\d+$", "^Keeps \\d+ water blocks clean$"));
        // M72: the pond's multiblock filter (pump head, a chamber, the inlet on the pump) and the external filter that does nothing
        out.add(new Target("pond_filter_head", "pond_mb_filter", mbHead.getBlockPos(), null).from(Direction.UP)
                .plain("^Multiblock filter: 2 chambers, cleans \\d+ water blocks$", "^Pond heaters 1 \\(256 blocks\\), pond coolers 0 \\(0 blocks\\)$", "^Runs for 1 pond\\(s\\)$")
                .sneak("^Pond at .*: 100 %, cleans \\d+, (heats|cools) \\d+ blocks$", "^Tanks: 0$"));
        out.add(new Target("pond_filter_chamber", "pond_mb_filter", mbHead.getBlockPos().below(), null).from(Direction.NORTH)
                .plain("^Multiblock filter: 2 chambers, cleans \\d+ water blocks$"));
        out.add(new Target("pond_filter_inlet", "pond_mb_filter", p.pumpPos().above(), null).from(Direction.NORTH));
        // M72: the pond heater segment on the pond's filter, and the filter with seven segments (its head, a counted one, the ignored one)
        out.add(new Target("pond_heater_segment", "", mbHead.getBlockPos().east(), null).from(Direction.UP)
                .plain("^This segment heats 256 water blocks$", "^Multiblock filter: 2 chambers, cleans \\d+ water blocks$",
                        "^Pond heaters 1 \\(256 blocks\\), pond coolers 0 \\(0 blocks\\)$"));
        if (seven.ignoredSegments().size() != 1) LOGGER.warn("[smoketest] overlays: the seven-segment filter ignores {}", seven.ignoredSegments());
        String sevenSum = "^Pond heaters \\d \\(\\d+ blocks\\), pond coolers \\d \\(\\d+ blocks\\)$", sevenIgnored = "^1 segment\\(s\\) not counted \\(at most 6\\)$";
        out.add(new Target("seven_segments_head", "", seven.getBlockPos(), null).from(Direction.SOUTH)
                .plain("^Multiblock filter: 2 chambers, cleans \\d+ water blocks$", sevenSum, sevenIgnored));
        BlockPos counted = DevPonds.segmentSpots(g.offset(1, 0, 7), Direction.EAST, 2, 1).get(0);
        out.add(new Target("seven_segments_counted", "", counted, null).from(Direction.SOUTH)
                .plain("^This segment (heats|cools) 256 water blocks$", sevenSum, sevenIgnored));
        if (!seven.ignoredSegments().isEmpty()) out.add(new Target("seven_segments_ignored", "", seven.ignoredSegments().get(0), null)
                .from(Direction.SOUTH).plain("^Not counted: more than 6 segments$", sevenSum, sevenIgnored));
        out.add(new Target("pond_external_filter", "", ext, null).from(Direction.UP).plain("^No effect on the pond: ponds need a multiblock filter$"));
        out.add(new Target("pond_plant_floating", "", lily, null).from(Direction.UP).plain("^Flowering$", grows).sneak("^Nymphaea alba$", "^Floating leaves.*"));
        out.add(new Target("pond_plant_tall_lower", "pond_cattail", cattail, null).from(Direction.EAST).plain("^Flowering$", grows).sneak("^Typha latifolia$"));
        out.add(new Target("pond_plant_tall_upper", "pond_cattail", cattail.above(), null).from(Direction.NORTH).plain("^Flowering$", grows));
        out.add(new Target("pond_plant_low", "", marigold, null).from(Direction.UP).plain("^Flowering$", grows).sneak("^Caltha palustris$"));
        out.add(new Target("pond_plant_submerged", "", soldier, null).from(Direction.UP).plain("^Grown$", grows).sneak("^Stratiotes aloides$"));
        out.add(new Target("pond_aquarium_plant", "", sword, null).from(Direction.UP).plain("^Amazon Sword$", "^Grown$", grows));
        if (koi != null) out.add(new Target("pond_koi", "", p.bottom(2, 1), koi.getUUID()).from(Direction.UP).plain("^. Female, .*", "^Health \\d+%.*", "^Sneak for details$")
                .sneak("^Lives in a pond \\(water [\\d.]+ °C\\)$"));
        if (gold != null) out.add(new Target("pond_goldfish", "", p.bottom(5, 1), gold.getUUID()).from(Direction.UP).plain("^. Male, .*", "^Health \\d+%.*")
                .sneak("^Lives in a pond \\(water [\\d.]+ °C\\)$"));
        // the salt pond
        DevPonds.Pond salt = DevPonds.pond(level, g.offset(10, 0, 0), 3, 3, 2, (dx, dz) -> Blocks.SAND.defaultBlockState(),
                Blocks.STONE.defaultBlockState(), Blocks.SMOOTH_SANDSTONE.defaultBlockState());
        salt.pump().data().setSalinity(35F);
        Entity gari = DevPonds.fish(level, salt.bottom(1, 1), TankmateSpecies.GARIBALDI, null, false, 180F);
        DevPonds.settle(level, salt, 2);
        if (gari != null) {
            DevPonds.freeze(gari, 180F);
            out.add(new Target("pond_garibaldi", "", salt.bottom(1, 1), gari.getUUID()).from(Direction.UP).plain("^. Male, .*", "^Health \\d+%.*")
                    .sneak("^Lives in a pond \\(water [\\d.]+ °C\\)$"));
        }
        out.add(new Target("pond_pump_salt", "", salt.pumpPos(), null).from(Direction.UP).plain("^Pond: 18 water blocks, .*").sneak("^Air .*salt 35.0 ppt.*"));
        return 16;
    }

    /** M79: the views of a pond's fish (see {@link #build}); returns the width. */
    private static int pondViewStation(ServerLevel level, List<Target> out, BlockPos g) {
        floor(level, g.offset(-1, 0, -4), g.offset(12, 0, 9));
        DevPonds.Pond p = DevPonds.pond(level, g, 7, 5, 2, (dx, dz) -> Blocks.SAND.defaultBlockState(), Blocks.DIRT.defaultBlockState(),
                Blocks.GRASS_BLOCK.defaultBlockState());
        // fish at (dx, dz) of the water; a water lily over the second koi, a lily pad over the goldfish
        int[][] pos = {{1, 1}, {3, 1}, {5, 3}, {1, 3}, {3, 3}};
        String[] names = {"koi_open", "koi_under_lily", "goldfish_under_pad", "cod", "betta"};
        Entity[] fish = {DevPonds.fish(level, p.bottom(1, 1), TankmateSpecies.KOI, "kohaku", true, 180F),
                DevPonds.fish(level, p.bottom(3, 1), TankmateSpecies.KOI, "kohaku", false, 180F),
                DevPonds.fish(level, p.bottom(5, 3), TankmateSpecies.GOLDFISH, "red", false, 180F),
                vanilla(level, p.bottom(1, 3), net.minecraft.world.entity.EntityTypes.COD), pondBetta(level, p.bottom(3, 3))};
        DevPonds.plant(level, p.top(3, 1).above(), org.overengineer.bettacraft.pond.plants.PondPlant.WATER_LILY_WHITE, 2);
        level.setBlockAndUpdate(p.top(5, 3).above(), Blocks.LILY_PAD.defaultBlockState());
        // frozen before the pond settles: a cod or betta left free swims to the bank, and the swimming view's eye ends in the sand
        for (Entity e : fish) if (e != null) DevPonds.freeze(e, 180F);
        DevPonds.settle(level, p, 3);
        for (int i = 0; i < fish.length; i++) {
            Entity e = fish[i];
            if (e == null) continue;
            BlockPos at = p.bottom(pos[i][0], pos[i][1]);
            boolean north = pos[i][1] < 2;
            // outside: on the ground beside the rim, steeply above the water (the rim is one block high, 4.4 blocks to the fish)
            double dz = north ? p.nw().getZ() - 1.2 - (at.getZ() + 0.5) : p.nw().getZ() + 6.2 - (at.getZ() + 0.5);
            String id = "pondview_" + names[i];
            out.add(new Target(id + "_outside", "", at, e.getUUID()).eye(0, 3.5, dz));
            // straight down through a lily or a lily pad the overlay shows the plant (the ray's first hit, as for any block): not a view of the fish
            if (i != 1 && i != 2) out.add(new Target(id + "_above", "", at, e.getUUID()).eye(0.01, 3.1, 0));
            out.add(new Target(id + "_swim", "", at, e.getUUID()).eye(pos[i][0] > 3 ? -1.8 : 1.8, 0.7, 0));
        }
        return 18;
    }

    /** A domestic betta of the first variety (the same on every loader: randomDomestic is not). */
    private static Entity pondBetta(ServerLevel level, BlockPos pos) {
        BettaEntity b = ModEntities.BETTA.get().create(level, net.minecraft.world.entity.EntitySpawnReason.MOB_SUMMONED);
        if (b == null) return null;
        b.setBettaData(org.overengineer.bettacraft.entity.betta.BettaData.create(
                org.overengineer.bettacraft.genetics.BettaGenome.of(BettaVarietyTable.VARIETIES.getFirst().example(), org.overengineer.bettacraft.genetics.BettaGenome.DEFAULT), true, 0));
        b.snapTo(pos.getX() + 0.5, pos.getY() + 0.3, pos.getZ() + 0.5, 180F, 0F);
        b.setPersistenceRequired();
        return level.addFreshEntity(b) ? b : null;
    }

    private static Entity vanilla(ServerLevel level, BlockPos pos, net.minecraft.world.entity.EntityType<?> type) {
        Entity e = type.create(level, net.minecraft.world.entity.EntitySpawnReason.MOB_SUMMONED);
        if (e == null) return null;
        e.snapTo(pos.getX() + 0.5, pos.getY() + 0.3, pos.getZ() + 0.5, 180F, 0F);
        if (e instanceof Mob m) m.setPersistenceRequired();
        return level.addFreshEntity(e) ? e : null;
    }

    /** M72: four pond heaters and three pond coolers (seven segments: one more than a filter counts). */
    public static Block[] sevenSegments() {
        Block h = org.overengineer.bettacraft.registry.ModBlocks.POND_HEATER.get(), c = org.overengineer.bettacraft.registry.ModBlocks.POND_COOLER.get();
        return new Block[]{h, c, h, c, h, c, h};
    }

    /** The other blocks of ours: every one with a block entity but the stations' and the interior's, and the lights. */
    public static List<Block> devices() {
        List<Block> out = new ArrayList<>();
        List<String> extra = List.of("tank_light", "led_panel", "high_power_led", "heat_mat", "protein_skimmer", "tank_lid", "air_pump");
        List<String> skip = List.of("tank", "cabinet", "external_filter", "filter_chamber", "filter_pump_head", "filter_inlet", "filter_outlet", "glass_pipe",
                "stainless_steel_pipe", "filter_pipe_bundle", "water_change_controller", "level_sensor", "reservoir", "drain", "basking_lamp",
                "culture_jars"); // M79.6: its own target (jars in it)
        for (var e : BuiltInRegistries.BLOCK.entrySet()) {
            Identifier id = e.getKey().identifier();
            if (!id.getNamespace().equals(BettaCraft.MOD_ID)) continue;
            String n = id.getPath();
            if (skip.contains(n) || n.contains("interior") || n.contains("segment")) continue;
            BlockState s = e.getValue().defaultBlockState();
            if (s.hasBlockEntity() || extra.contains(n)) out.add(e.getValue());
        }
        out.sort(java.util.Comparator.comparing(b -> BuiltInRegistries.BLOCK.getKey(b).getPath()));
        return out;
    }

    /** An animal of the tank at {@code min} (the first one that is no betta) at the front left, the target looking at it. */
    private static void animal(ServerLevel level, List<Target> out, String id, TankBlockEntity c, BlockPos min, @Nullable String extra) {
        for (Entity e : TankInhabitants.liveInhabitants(level, c.getTank())) {
            if (e instanceof BettaEntity) continue;
            place(e, min, 0, 0);
            Target t = new Target(id, "", min, e.getUUID());
            if (extra != null) t.plain(extra);
            out.add(t);
            return;
        }
        LOGGER.warn("[smoketest] overlays: no animal for {}", id);
    }

    /** The first animal of {@code type} in the tank at {@code min} at the front, the others to the back. */
    @Nullable
    private static Entity front(ServerLevel level, BlockPos min, int sx, int sz, net.minecraft.world.entity.EntityType<?> type) {
        TankBlockEntity c = TankMultiblock.getController(level, min);
        if (c == null) return null;
        Entity first = null;
        int i = 0;
        List<Entity> all = new ArrayList<>(TankInhabitants.liveInhabitants(level, c.getTank()));
        // a female first, the same in every run (the order of the inhabitants differs)
        all.sort(java.util.Comparator.comparing(e -> !(e instanceof org.overengineer.bettacraft.entity.tankmate.TankmateEntity m && m.isFemale())));
        for (Entity e : all) {
            if (e.getType() != type) continue;
            if (first == null) {
                first = e;
                place(e, min, 0, 0);
            } else {
                place(e, min, Math.min(sx - 1, 1 + i++), sz - 1);
            }
        }
        return first;
    }

    /** Puts the animal at the centre of the bottom block (dx, 0, dz) of the tank at {@code min}, a little behind the front glass, and freezes it. */
    private static void place(Entity e, BlockPos min, int dx, int dz) {
        e.snapTo(min.getX() + dx + 0.5, min.getY() + 0.25, min.getZ() + dz + 0.5, 180F, 0F);
        e.setYRot(180F);
        e.setYHeadRot(180F);
        if (e instanceof Mob m) {
            m.setYBodyRot(180F);
            org.overengineer.bettacraft.client.SmokeFreeze.freeze(m, true);
        }
    }

    /** Air from {@code a} to {@code b}, a floor of smooth stone at {@code a}'s height. */
    private static void clear(ServerLevel level, BlockPos a, BlockPos b) {
        for (BlockPos q : BlockPos.betweenClosed(a, b)) {
            BlockState want = q.getY() == a.getY() ? Blocks.SMOOTH_STONE.defaultBlockState() : Blocks.AIR.defaultBlockState();
            if (q.getY() < a.getY() + 1 && q.getY() > a.getY()) want = Blocks.AIR.defaultBlockState();
            if (level.getBlockState(q) != want) level.setBlock(q, want, Block.UPDATE_CLIENTS);
        }
    }

    private static void floor(ServerLevel level, BlockPos a, BlockPos b) {
        for (BlockPos q : BlockPos.betweenClosed(a, b)) level.setBlock(q, Blocks.POLISHED_ANDESITE.defaultBlockState(), Block.UPDATE_CLIENTS);
    }
}
