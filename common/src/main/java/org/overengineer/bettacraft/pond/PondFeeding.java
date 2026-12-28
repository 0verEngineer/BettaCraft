package org.overengineer.bettacraft.pond;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.AABB;
import org.overengineer.bettacraft.entity.betta.BettaEntity;
import org.overengineer.bettacraft.entity.betta.BettaHealth;
import org.overengineer.bettacraft.entity.tankmate.TankmateEntity;
import org.overengineer.bettacraft.equipment.FeederBlockEntity;
import org.overengineer.bettacraft.food.BettaFood;
import org.overengineer.bettacraft.registry.ModTags;
import org.overengineer.bettacraft.tank.TankCare;
import org.overengineer.bettacraft.tank.TankWater;
import org.overengineer.bettacraft.tank.WaterQuality;

/**
 * M71: feeding a pond. Food thrown into its water (an item on or in a water block of the pond) is eaten by the bettas and
 * tankmates that take that food, the hungriest first (one item feeds {@link BettaFood#fishPerItem} fish, like in a tank); a fish
 * fed again although it was not hungry leaves its portion to rot. A tank feeder standing on a block right above the open water
 * feeds the pond at its feeding times (FeederBlockEntity asks {@link #feedFromFeeder}).
 */
public final class PondFeeding {
    private PondFeeding() {}

    /** One food item for the fish that eat it; the portions eaten (0: nobody takes it). */
    static int feedOne(ServerLevel level, PondPumpBlockEntity be, List<Entity> live, ItemStack food) {
        BettaFood.Kind kind = BettaFood.kind(food);
        if (kind == null) return 0;
        List<BettaEntity> bettas = new ArrayList<>();
        List<TankmateEntity> mates = new ArrayList<>();
        for (Entity e : live) {
            if (e instanceof BettaEntity b && b.isAlive() && BettaFood.canEat(b.lifeStage(), b.stageProgress(), kind)) bettas.add(b);
            else if (e instanceof TankmateEntity m && m.isAlive() && !m.species().copepodEater() && !m.species().seahorse()
                    && BettaFood.canEat(m.lifeStage(), m.stageProgress(), kind)) mates.add(m);
        }
        if (bettas.isEmpty() && mates.isEmpty()) return 0;
        List<Entity> eaters = new ArrayList<>(bettas);
        eaters.addAll(mates);
        eaters.sort(Comparator.comparingDouble((Entity e) -> health(e).daysSinceFed()).reversed());
        int per = BettaFood.fishPerItem(kind);
        int fed = 0, overfed = 0;
        for (Entity e : eaters) {
            if (fed >= per) break;
            BettaHealth h = health(e);
            if (h.daysSinceFed() < TankCare.OVERFED_DAYS) overfed++;
            h.feed();
            if (e instanceof BettaEntity b) {
                org.overengineer.bettacraft.food.LiveFood.eaten(food, b.health(), b.breeding(), b.isAdult(), org.overengineer.bettacraft.food.FoodDiet.Diet.BETTA);
                b.syncDiet();
            } else if (e instanceof TankmateEntity m) {
                org.overengineer.bettacraft.food.LiveFood.eaten(food, m.health(), m.breeding(), m.isAdult(), org.overengineer.bettacraft.food.FoodDiet.of(m.species()));
            }
            fed++;
        }
        if (overfed > 0 && TankWater.qualityEnabled()) {
            PondData d = be.data;
            d.setQuality(WaterQuality.overfed(d.quality, overfed, Math.max(1, be.waterBlocks() * d.levelPct / 100.0), be.filterBlocks, TankWater.params()));
        }
        return fed;
    }

    private static BettaHealth health(Entity e) {
        return e instanceof BettaEntity b ? b.health() : ((TankmateEntity) e).health();
    }

    /** Food items floating in or sinking through the pond's water are eaten. */
    static void thrown(ServerLevel level, PondPumpBlockEntity be, List<Entity> live) {
        PondScan.Result r = be.scan;
        if (r == null || r.min() == null || live.isEmpty()) return;
        AABB box = new AABB(r.min().getX(), r.min().getY(), r.min().getZ(), r.max().getX() + 1, r.max().getY() + 1.5, r.max().getZ() + 1);
        int fed = 0;
        String what = null;
        for (ItemEntity item : level.getEntitiesOfClass(ItemEntity.class, box, i -> i.isAlive() && i.getItem().is(ModTags.BETTA_FOOD))) {
            BlockPos p = item.blockPosition();
            if (!r.blocks().contains(p.asLong()) && !r.blocks().contains(p.below().asLong())) continue;
            ItemStack stack = item.getItem();
            while (!stack.isEmpty()) {
                int n = feedOne(level, be, live, stack);
                if (n <= 0) break;
                fed += n;
                what = stack.getItem().getDescriptionId();
                // M79.9: a bottled food leaves its glass floating there
                ItemStack e = org.overengineer.bettacraft.food.FoodBottles.empties(stack, 1);
                stack.shrink(1);
                // M84.2 (F19): the glass goes to the player who threw the food in when he is near, else it floats there
                if (!e.isEmpty() && item.getOwner() instanceof net.minecraft.world.entity.player.Player thrower && thrower.isAlive()
                        && thrower.level() == level && thrower.distanceToSqr(item) < 32 * 32) org.overengineer.bettacraft.food.FoodBottles.give(thrower, e);
                else if (!e.isEmpty()) net.minecraft.world.Containers.dropItemStack(level, item.getX(), item.getY() + 0.2, item.getZ(), e);
            }
            if (stack.isEmpty()) item.discard();
            else item.setItem(stack);
        }
        if (fed > 0) PondCare.log(level, be, "log.bettacraft.pond.fed", String.valueOf(fed), "@" + what);
    }

    /** A feeder on a block right above the pond's open water, or null. */
    @Nullable
    static FeederBlockEntity feederOver(ServerLevel level, PondPumpBlockEntity be) {
        PondScan.Result r = be.scan;
        if (r == null) return null;
        BlockPos.MutableBlockPos q = new BlockPos.MutableBlockPos();
        for (long l : r.surface()) {
            q.set(l).move(0, 1, 0);
            if (level.isLoaded(q) && level.getBlockEntity(q) instanceof FeederBlockEntity f) return f;
        }
        return null;
    }

    /** A feeder above a pond feeds it at its feeding time (called by the feeder when there is no tank below it). */
    public static int feedFromFeeder(ServerLevel level, FeederBlockEntity feeder) {
        Ponds.PondView v = Ponds.at(level, feeder.getBlockPos().below());
        if (!(v instanceof PondPumpBlockEntity be) || be.status != PondStatus.POND) return 0;
        List<Entity> live = PondCare.inhabitants(level, be);
        int used = 0, fed = 0;
        var items = feeder.items();
        for (int i = 0; i < items.getSlots(); i++) {
            ItemStack s = items.getStackInSlot(i);
            if (s.isEmpty() || !s.is(ModTags.BETTA_FOOD)) continue;
            ItemStack one = s.copyWithCount(1);
            for (int k = 0; k < s.getCount(); k++) {
                int n = feedOne(level, be, live, one);
                if (n <= 0) break;
                fed += n;
                used++;
                // stop when every fish has eaten this round
                boolean hungry = false;
                for (Entity e : live) if ((e instanceof BettaEntity || e instanceof TankmateEntity) && health(e).daysSinceFed() > 1e-6) hungry = true;
                if (!hungry) break;
            }
            if (used > 0) {
                ItemStack e = org.overengineer.bettacraft.food.FoodBottles.empties(items.extractItem(i, used, false), used);
                org.overengineer.bettacraft.food.FoodBottles.store(level, feeder.getBlockPos(), e, org.overengineer.bettacraft.food.FoodBottles.shelvesOf(level, feeder.getBlockPos(), null)); // M79.9
                break;
            }
        }
        if (fed > 0) PondCare.log(level, be, "log.bettacraft.pond.feeder", String.valueOf(fed));
        return used;
    }
}
