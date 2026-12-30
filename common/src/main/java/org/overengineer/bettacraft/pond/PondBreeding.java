package org.overengineer.bettacraft.pond;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import org.overengineer.bettacraft.config.Feature;
import org.overengineer.bettacraft.config.Features;
import org.overengineer.bettacraft.config.ServerConfig;
import org.overengineer.bettacraft.entity.betta.BettaData;
import org.overengineer.bettacraft.entity.betta.BettaEntity;
import org.overengineer.bettacraft.entity.betta.LifeStage;
import org.overengineer.bettacraft.entity.tankmate.TankmateEntity;
import org.overengineer.bettacraft.genetics.BettaGenotype;
import org.overengineer.bettacraft.registry.ModEntities;
import org.overengineer.bettacraft.tank.TankBreeding;
import org.overengineer.bettacraft.tank.TankCare;
import org.overengineer.bettacraft.tank.TankNitrate;
import org.overengineer.bettacraft.tankmates.TankmateBreeding;
import org.overengineer.bettacraft.tankmates.TankmateGenes;
import org.overengineer.bettacraft.tankmates.TankmateSpecies;

/**
 * M71 ({@code features.ponds.breeding}): breeding in a pond with the conditions of the tank breeding and a simpler course. A fit
 * pair (healthy, fed, adult; the female rested) at the species' breeding temperature in water that is not bad gets ready over the
 * days (faster with plants, live food, slower with much nitrate); when ready, the young hatch right away among the plants of the
 * pond (no nest or clutch to watch). Their genes come from the same crosses as in a tank: the betta genotype cross
 * ({@link BettaGenotype#cross}), the tankmates' {@link TankmateGenes#cross} with the wild mutations (so the colour genes of other
 * species, like the koi's, come along). How many survive: more with plants to hide in. No young above {@code ponds.maxAnimals}.
 */
public final class PondBreeding {
    private PondBreeding() {}

    /** Days a fit tankmate pair needs until the young hatch (plants and conditioning make it faster). */
    public static final double TANKMATE_DAYS = 1.0;

    /** Days a fit betta pair needs: ready, the nest built, the eggs and larvae of the tank course. */
    public static double bettaDays() {
        return ServerConfig.getOr(ServerConfig.BREEDING_READY_DAYS, 0.25) + ServerConfig.getOr(ServerConfig.BREEDING_NEST_BUILD_DAYS, 0.25)
                + LifeStage.EGG.days() + LifeStage.LARVA.days();
    }

    /** Share of the young that survive: 0.25 in a bare pond up to the tank's survival with plants on a quarter of the surface. */
    static double survival(PondPumpBlockEntity be) {
        PondScan.Result r = be.scan;
        double plants = r == null ? 0 : Math.min(1.0, be.plants / Math.max(1.0, r.surface().length * 0.25));
        double hi = ServerConfig.getOr(ServerConfig.BREEDING_MAX_SURVIVAL, 0.9);
        return 0.25 + (hi - 0.25) * plants;
    }

    static double plantBonus(PondPumpBlockEntity be) {
        PondScan.Result r = be.scan;
        double plants = r == null ? 0 : Math.min(1.0, be.plants / Math.max(1.0, r.surface().length * 0.25));
        return 1.0 + plants;
    }

    public static void step(ServerLevel level, PondPumpBlockEntity be, List<Entity> live, double days) {
        if (PondCare.waterBad(be)) return;
        int room = ServerConfig.getOr(ServerConfig.POND_MAX_ANIMALS, 96) - live.size();
        if (room <= 0) return;
        double nitrate = TankNitrate.enabled() && be.data.nitrate >= TankNitrate.stressFrom() ? 0.5 : 1.0;
        RandomSource r = level.getRandom();
        if (Features.enabled(Feature.BETTAS)) room -= bettas(level, be, live, days * nitrate, room, r);
        if (room > 0 && Features.enabled(Feature.TANKMATES)) tankmates(level, be, live, days * nitrate, room, r);
    }

    private static int bettas(ServerLevel level, PondPumpBlockEntity be, List<Entity> live, double days, int room, RandomSource r) {
        BettaEntity male = null, female = null;
        for (Entity e : live) {
            if (!(e instanceof BettaEntity b) || !TankBreeding.fit(b)) continue;
            if (b.isFemale()) {
                if (female == null && b.breeding().cooldown() <= 0) female = b;
            } else if (male == null) {
                male = b;
            }
        }
        PondData d = be.data;
        double t = be.waterTemp();
        if (male == null || female == null || t < TankBreeding.minTemp() - 1e-4 || t > TankBreeding.maxTemp() + 1e-4) return 0;
        int limitRoom = org.overengineer.bettacraft.tank.PopulationLimit.room(live, d.groupLimit("betta"), "betta"); // M85 (2, F8 b)
        if (limitRoom <= 0) return 0;
        boolean conditioned = male.breeding().isConditioned() || female.breeding().isConditioned();
        d.bettaReady += days * (conditioned ? 2.0 : 1.0) * plantBonus(be);
        if (d.bettaReady < bettaDays()) return 0;
        d.bettaReady = 0;
        int min = ServerConfig.getOr(ServerConfig.BREEDING_MIN_EGGS, 8);
        int max = Math.max(min, ServerConfig.getOr(ServerConfig.BREEDING_MAX_EGGS, 20));
        int eggs = min + r.nextInt(max - min + 1);
        int young = Mth.clamp((int) Math.round(eggs * survival(be)), 1, Math.min(room, limitRoom));
        double mutation = ServerConfig.getOr(ServerConfig.BREEDING_MUTATION_CHANCE, 0.01);
        BettaData md = female.getBettaData(), fd = male.getBettaData();
        int generation = Math.max(md.generation(), fd.generation()) + 1;
        int made = 0;
        for (int i = 0; i < young; i++) {
            BettaEntity fry = ModEntities.BETTA.get().create(level, net.minecraft.world.entity.EntitySpawnReason.MOB_SUMMONED);
            if (fry == null) continue;
            fry.setBettaData(BettaData.offspring(BettaGenotype.cross(female.genotype(), male.genotype(), r, mutation), r.nextBoolean(), md.fishId(),
                    fd.fishId(), generation, level.getGameTime()));
            Vec3 p = spot(be, female, r);
            fry.snapTo(p.x, p.y, p.z, r.nextFloat() * 360F, 0F);
            fry.setPersistenceRequired();
            if (level.addFreshEntity(fry)) made++;
        }
        female.breeding().setCooldown(ServerConfig.getOr(ServerConfig.BREEDING_FEMALE_COOLDOWN_DAYS, 3.0));
        level.sendParticles(ParticleTypes.BUBBLE_POP, female.getX(), female.getY(), female.getZ(), 12, 0.3, 0.1, 0.3, 0.01);
        PondCare.log(level, be, "log.bettacraft.pond.betta_young", TankCare.nameArg(female), TankCare.nameArg(male), String.valueOf(made));
        notifyBreeding(level, be);
        return made;
    }

    private static void tankmates(ServerLevel level, PondPumpBlockEntity be, List<Entity> live, double days, int room, RandomSource r) {
        Map<TankmateSpecies, List<TankmateEntity>> by = new EnumMap<>(TankmateSpecies.class);
        for (Entity e : live) if (e instanceof TankmateEntity m) by.computeIfAbsent(m.species(), k -> new ArrayList<>()).add(m);
        double speed = ServerConfig.getOr(ServerConfig.TANKMATES_BREEDING_SPEED, 1.0);
        int maxFry = ServerConfig.getOr(ServerConfig.TANKMATES_MAX_FRY, 20);
        for (var en : by.entrySet()) {
            if (room <= 0) return;
            TankmateSpecies s = en.getKey();
            // species that do not breed in captivity (Breeding.NONE) do not in a pond either
            if (s.breeding() == TankmateSpecies.Breeding.NONE || !Features.enabled(s.feature()) || !s.breedingTemp(be.waterTemp())) continue;
            TankmateEntity male = null;
            for (TankmateEntity m : en.getValue()) if (!m.isFemale() && TankmateBreeding.fit(m)) {
                male = m;
                break;
            }
            if (male == null) continue;
            int bredHere = 0; // M85: the young of this step count for the limit too (they are not in live yet)
            for (TankmateEntity f : en.getValue()) {
                if (room <= 0) return;
                if (!f.isFemale() || !TankmateBreeding.fit(f) || f.breeding().cooldown() > 0) continue;
                int limitRoom = org.overengineer.bettacraft.tank.PopulationLimit.room(live, be.data.groupLimit(s.id()), s.id()) - bredHere; // M85 (2, F8 b)
                if (limitRoom <= 0) continue;
                f.breeding().addReady(days * speed * plantBonus(be) * (f.breeding().isConditioned() ? 1.5 : 1.0));
                if (f.breeding().ready() < TANKMATE_DAYS) continue;
                f.breeding().resetReady();
                int brood = s.broodMin() + r.nextInt(Math.max(1, s.broodMax() - s.broodMin() + 1));
                int young = Mth.clamp((int) Math.round(brood * survival(be)), 1, Math.min(Math.min(room, maxFry), limitRoom));
                int made = 0;
                for (int i = 0; i < young; i++) {
                    boolean female = r.nextBoolean();
                    TankmateGenes g = org.overengineer.bettacraft.world.Wildlife.mutate(s, TankmateGenes.cross(f.genes(), male.genes(), female, r::nextLong), r::nextLong);
                    if (spawn(level, be, s, g, female, Math.max(f.generation(), male.generation()) + 1, spot(be, f, r)) != null) made++;
                }
                room -= made;
                bredHere += made;
                f.breeding().setCooldown(ServerConfig.getOr(ServerConfig.BREEDING_FEMALE_COOLDOWN_DAYS, 3.0));
                PondCare.log(level, be, "log.bettacraft.pond.tm_young", "@" + s.translationKey(), String.valueOf(made));
                notifyBreeding(level, be);
            }
        }
    }

    /** A young tankmate in the pond (also for GameTests and the other parts). */
    public static TankmateEntity spawn(ServerLevel level, PondPumpBlockEntity be, TankmateSpecies s, TankmateGenes genes, boolean female, int generation, Vec3 p) {
        TankmateEntity e = ModEntities.TANKMATES.get(s).get().create(level, net.minecraft.world.entity.EntitySpawnReason.MOB_SUMMONED);
        if (e == null) return null;
        e.setup(genes, female, LifeStage.FRY, generation);
        e.snapTo(p.x, p.y, p.z, level.getRandom().nextFloat() * 360F, 0F);
        e.setPersistenceRequired();
        return level.addFreshEntity(e) ? e : null;
    }

    /** Where a young one hatches: in the water next to a plant of the pond (fry hide there), else near its mother. */
    static Vec3 spot(PondPumpBlockEntity be, Entity mother, RandomSource r) {
        PondScan.Result res = be.scan;
        if (res != null && !res.plants().isEmpty()) {
            long[] plants = res.plants().toLongArray();
            for (int i = 0; i < 6; i++) {
                BlockPos p = BlockPos.of(plants[r.nextInt(plants.length)]);
                for (BlockPos q : new BlockPos[]{p, p.below(), p.north(), p.south(), p.east(), p.west()}) {
                    if (res.blocks().contains(q.asLong())) return new Vec3(q.getX() + 0.3 + r.nextDouble() * 0.4, q.getY() + 0.2 + r.nextDouble() * 0.4, q.getZ() + 0.3 + r.nextDouble() * 0.4);
                }
            }
        }
        return mother.position().add((r.nextDouble() - 0.5) * 0.4, 0, (r.nextDouble() - 0.5) * 0.4);
    }

    private static void notifyBreeding(ServerLevel level, PondPumpBlockEntity be) {
        for (var p : level.players()) {
            if (p.distanceToSqr(net.minecraft.world.phys.Vec3.atCenterOf(be.getBlockPos())) <= 48 * 48) org.overengineer.bettacraft.progression.Progress.award(p, org.overengineer.bettacraft.progression.Progress.FRY_FREE);
        }
    }
}
