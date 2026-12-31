package org.overengineer.bettacraft.terrarium;

import org.overengineer.bettacraft.util.NbtCompat;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.level.storage.ValueInput;
import java.util.EnumSet;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.SpawnGroupData;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.animal.Bucketable;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemUtils;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.phys.Vec3;
import org.overengineer.bettacraft.config.ServerConfig;
import org.overengineer.bettacraft.food.BettaFood;
import org.overengineer.bettacraft.registry.ModItems;
import org.overengineer.bettacraft.tank.TankBlockEntity;
import org.overengineer.bettacraft.tank.TankData;

/**
 * M31: an egg-laying terrarium animal of the mod ({@link HerpSpecies}: part b the turtles, part c the dart frogs, the horned
 * frog, the geckos and the corn snake). On top of the {@link TerrariumAnimalEntity}:
 * <ul>
 *     <li>a sex (decided by the nest temperature when it hatched, {@link EggSex}, or genetic; random for a wild one) and a
 *     variety (the slider: red-eared or yellow-bellied; part c: the three dart frogs, the gecko and snake morphs);</li>
 *     <li>part c: the young of the dart frogs hatch as <b>tadpoles</b> ({@link #isTadpole}): they swim only, eat aquarium
 *     food and need water until they turn into froglets at {@link #METAMORPHOSIS} of their growth;</li>
 *     <li>growth from a hatchling over {@link HerpSpecies#growDays} (size, stocking weight, the tank size it needs);</li>
 *     <li>brumation of the tortoise in a cold tank ({@code terrarium.brumation}): it rests with its head pulled in, does
 *     not get hungry and takes no harm from the cold (only from frost);</li>
 *     <li>the nesting walk of a female ({@link HerpBreeding}) and a bucket of water or a terrarium box.</li>
 * </ul>
 */
public class HerpEntity extends TerrariumAnimalEntity implements Bucketable {
    /** Part c: a tadpole becomes a froglet at this growth (0..1). */
    public static final float METAMORPHOSIS = 0.4F;
    private static final EntityDataAccessor<Integer> DATA_VARIETY = SynchedEntityData.defineId(HerpEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Boolean> DATA_BRUMATING = SynchedEntityData.defineId(HerpEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Float> DATA_GROWTH = SynchedEntityData.defineId(HerpEntity.class, EntityDataSerializers.FLOAT);
    /** M81: a gecko sheds its skin (pale and patchy, {@link HerpBehaviour}). */
    private static final EntityDataAccessor<Boolean> DATA_SHED = SynchedEntityData.defineId(HerpEntity.class, EntityDataSerializers.BOOLEAN);
    /** Air (°C) below which even a brumating tortoise takes harm (frost). */
    public static final double FROST = 2.0;
    private static final double TICKS_PER_DAY = 24000.0;

    private final HerpSpecies species;
    private boolean female;
    private boolean fromBucket;
    private int generation;
    /** Game time from which a female may lay again. */
    private long nextLay;
    @Nullable
    private Vec3 nestTarget;
    /** The air of its tank was below {@link #FROST} at the last care step. */
    private boolean frost;
    /** M49: a brackish water animal sits in fresh water (set by the care step). */
    private boolean fresh;
    private int nestTicks;

    public HerpEntity(EntityType<? extends Animal> type, Level level, HerpSpecies species) {
        super(type, level);
        this.species = species;
        this.female = level.getRandom().nextBoolean();
    }

    /**
     * M85 (point 11): a snake's body follows where it crawls (its heading) at most {@link #SNAKE_TURN} degrees a tick and never its
     * head: the vanilla body control turned the long body towards where the head looked while it lay still (looking around, at a
     * player) and snapped it back when it crawled on, so it seemed to hang in a turn and the turn back. Other herps as before.
     */
    @Override
    protected net.minecraft.world.entity.ai.control.BodyRotationControl createBodyControl() {
        return new net.minecraft.world.entity.ai.control.BodyRotationControl(this) {
            @Override
            public void clientTick() {
                if (snake()) {
                    yBodyRot = Mth.approachDegrees(yBodyRot, getYRot(), SNAKE_TURN);
                    // the head stays within its small reach of the body (no body turn after it)
                    yHeadRot = yBodyRot + Mth.clamp(Mth.wrapDegrees(yHeadRot - yBodyRot), -SNAKE_HEAD, SNAKE_HEAD);
                } else {
                    super.clientTick();
                }
            }
        };
    }

    /** M85 (point 11): degrees a snake's body turns at most per tick. */
    public static final float SNAKE_TURN = 12F;
    /** M85 (point 11): degrees a snake's head turns at most away from its body. */
    public static final float SNAKE_HEAD = 20F;

    /** The goals and whether they run (GameTests). */
    public java.util.Set<net.minecraft.world.entity.ai.goal.WrappedGoal> goalSelectorForTest() {
        return goalSelector.getAvailableGoals();
    }

    /** M85 (point 11): a snake (the body of the model). */
    public boolean snake() {
        return species != null && species.body() == HerpSpecies.Body.SNAKE;
    }

    @Override
    public int getMaxHeadYRot() {
        return snake() ? (int) SNAKE_HEAD : super.getMaxHeadYRot();
    }

    public static AttributeSupplier.Builder createAttributes(HerpSpecies s) {
        double health = s.stock() >= 6 ? 16.0 : s.stock() >= 4 ? 12.0 : 8.0;
        return Mob.createMobAttributes().add(Attributes.MAX_HEALTH, health).add(Attributes.MOVEMENT_SPEED, s.box() ? 0.08 : 0.12);
    }

    public HerpSpecies species() {
        return species;
    }

    /** M72: the water turtles (musk, slider, Reeves') and the tadpoles do not drown (they sat on the bottom of a river and drowned). */
    @Override
    protected boolean breathesUnderwater() {
        return species != null && (species.turtle() && species.needs().habitat() == TerrariumNeeds.Habitat.PALUDARIUM || isTadpole());
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder b) {
        super.defineSynchedData(b);
        b.define(DATA_VARIETY, 0);
        b.define(DATA_BRUMATING, false);
        b.define(DATA_GROWTH, 1F);
        b.define(DATA_SHED, false);
    }

    // ------------------------------------------------------------------ sex, variety, growth

    public boolean isFemale() {
        return female;
    }

    public void setFemale(boolean f) {
        female = f;
    }

    public int variety() {
        return Mth.clamp(entityData.get(DATA_VARIETY), 0, species.varieties().size() - 1);
    }

    public void setVariety(int v) {
        entityData.set(DATA_VARIETY, Mth.clamp(v, 0, species.varieties().size() - 1));
    }

    public int generation() {
        return generation;
    }

    public void setGeneration(int g) {
        generation = Math.max(0, g);
    }

    /** Ticks from hatchling to grown. */
    public int growTicks() {
        return (int) Math.max(1, Math.round(species.growDays() * TICKS_PER_DAY));
    }

    /** 0 = just hatched .. 1 = grown (synced). */
    public float growth() {
        if (level().isClientSide()) return entityData.get(DATA_GROWTH);
        return isBaby() ? (float) Mth.clamp(1.0 + getAge() / (double) growTicks(), 0, 1) : 1F;
    }

    /** Makes it a hatchling (it grows up over {@link #growTicks}). */
    public void makeHatchling() {
        setAge(-growTicks());
        entityData.set(DATA_GROWTH, 0F);
        refreshDimensions();
    }

    @Override
    public float getAgeScale() {
        if (!isBaby()) return 1F;
        return species.hatchScale() + (1F - species.hatchScale()) * growth();
    }

    @Override
    public void tick() {
        super.tick();
        if (!level().isClientSide() && isAlive()) habitsTick();
        if (level() instanceof ServerLevel sl && isAlive() && (tickCount + getId()) % 20 == 0) HerpBehaviour.second(sl, this); // M81
        if (!level().isClientSide() && withdrawn() && !inTank()) { // M81: a pulled-in turtle out of a tank stays where it is
            getNavigation().stop();
            setDeltaMovement(getDeltaMovement().multiply(0, 1, 0));
        }
        if (!level().isClientSide() && isBaby() && tickCount % 100 == 0) {
            float g = growth();
            if (Math.abs(g - entityData.get(DATA_GROWTH)) > 0.005F) {
                entityData.set(DATA_GROWTH, g);
                refreshDimensions();
            }
        }
    }

    @Override
    public void onSyncedDataUpdated(EntityDataAccessor<?> key) {
        super.onSyncedDataUpdated(key);
        if (DATA_GROWTH.equals(key)) refreshDimensions();
    }

    @Override
    protected void ageBoundaryReached() {
        super.ageBoundaryReached();
        entityData.set(DATA_GROWTH, 1F);
    }

    @Override
    protected Component getTypeName() {
        if (species.varieties().size() > 1) return Component.translatable(species.translationKey() + "." + species.varieties().get(variety()));
        return super.getTypeName();
    }

    // ------------------------------------------------------------------ M54: habits

    @Nullable
    @Override
    public Habits habits() {
        Habits h = Habits.enabled() && !isTadpole() ? Habits.of(species) : null;
        return h != null && isShedding() && HerpBehaviour.on() ? HerpBehaviour.shy(h) : h; // M81: a shedding gecko hides more
    }

    // ------------------------------------------------------------------ M81: behaviour (HerpBehaviour)

    /** M81: ticks it stays pulled in (a turtle; server). */
    private int withdrawLeft;
    /** M81: the tortoise sleeps pulled in (server). */
    private boolean sleeping;
    /** M81: game time of the next shed of a gecko (-1: not planned yet) and the end of the current one. */
    private long nextShed = -1, shedUntil = -1;
    /** M81: where an animal that displays looks (its rival). */
    @Nullable
    private Vec3 faceAt;

    /** M81: pulls head and legs in for at least {@code ticks} (a turtle that is not brumating). */
    public void withdraw(int ticks) {
        if (!species.turtle() || isBrumating() || !HerpBehaviour.on()) return;
        withdrawLeft = Math.max(withdrawLeft, ticks);
    }

    /** M81: pulled in now (server: the timer or the sleep; client: the synced action). */
    public boolean withdrawn() {
        if (level().isClientSide()) return action() == Habits.Action.WITHDRAW;
        return withdrawLeft > 0 || sleeping;
    }

    void setSleeping(boolean s) {
        sleeping = s;
    }

    /** M81: ticks it has not moved. */
    public int stillTicks() {
        return still;
    }

    /** M81: the tank it lives in (server), for the behaviour. */
    @Nullable
    TankData tankForBehaviour() {
        return tankData();
    }

    /** M81: shedding its skin now (synced). */
    public boolean isShedding() {
        return entityData.get(DATA_SHED);
    }

    public void setShedding(boolean s) {
        if (s != isShedding()) entityData.set(DATA_SHED, s);
    }

    long nextShed() {
        return nextShed;
    }

    long shedUntil() {
        return shedUntil;
    }

    void setShedTimes(long next, long until) {
        nextShed = next;
        shedUntil = until;
    }

    /** M81 GameTests: the next shed starts at this game time. */
    public void setNextShedForTest(long time) {
        nextShed = time;
        shedUntil = -1;
        setShedding(false);
    }

    Habits.Action syncedActionNow() {
        return syncedAction();
    }

    /** M81: starts an action now for {@code ticks}, facing {@code at} (null: as it is). */
    void startAction(Habits.Action a, int ticks, @Nullable Vec3 at) {
        actionLeft = ticks;
        faceAt = at;
        setAction(a);
    }

    @Override
    public boolean hurtServer(ServerLevel level, net.minecraft.world.damagesource.DamageSource source, float amount) {
        boolean hit = super.hurtServer(level, source, amount);
        if (hit && isAlive()) HerpBehaviour.hurt(this);
        return hit;
    }

    @Nullable
    private Vec3 lastPos;
    private int still, actionLeft, hopWait;

    /**
     * M54: what it does while it sits still: a snake lies coiled through a rest; otherwise now and then one of its idle actions
     * for a while (a step ends it, the tongue of a snake goes on while it crawls).
     */
    private void habitsTick() {
        Habits hb = isBrumating() ? null : habits();
        Habits.Action now = syncedAction();
        // M81: a turtle pulled in stays so (it does not move: resting); afterwards the head comes out again
        if (HerpBehaviour.on() && !isBrumating() && (withdrawLeft > 0 || sleeping)) {
            if (withdrawLeft > 0) withdrawLeft--;
            if (now != Habits.Action.WITHDRAW) setAction(Habits.Action.WITHDRAW);
            return;
        }
        withdrawLeft = 0;
        if (now == Habits.Action.WITHDRAW) {
            setAction(Habits.Action.NONE);
            now = Habits.Action.NONE;
        }
        if (now == Habits.Action.DISPLAY && faceAt != null) { // M81: the mudskipper turns to its rival and hops at it now and then
            setYRot(Mth.approachDegrees(getYRot(), HerpBehaviour.yawTo(position(), faceAt), 15F));
            yBodyRot = getYRot();
            if (!inTank() && onGround() && random.nextInt(25) == 0) setDeltaMovement(getDeltaMovement().add(0, 0.18, 0));
        }
        if (hb == null) {
            if (now != Habits.Action.NONE) setAction(Habits.Action.NONE);
            return;
        }
        Vec3 p = position();
        boolean moved = lastPos != null && p.distanceToSqr(lastPos) > 1e-6;
        lastPos = p;
        still = moved ? 0 : still + 1;
        boolean settled = inTank() ? walker.settled() : worldResting || worldBasking;
        if (now == Habits.Action.COIL) {
            if (moved || !settled) setAction(Habits.Action.NONE);
            return;
        }
        if (now != Habits.Action.NONE) {
            if (moved && now != Habits.Action.TONGUE || --actionLeft <= 0) setAction(Habits.Action.NONE);
            return;
        }
        if (moved) return;
        if (hb.coils() && settled && still > 40) {
            setAction(Habits.Action.COIL);
            return;
        }
        // M81: a frog calls much more while it rains or a mister sprays
        if (still > 15 && species.body() == HerpSpecies.Body.FROG && HerpBehaviour.on() && level() instanceof ServerLevel sl
                && random.nextInt(20) == 0 && HerpBehaviour.raining(sl, this)) {
            actionLeft = Habits.Action.CALL.ticks(random::nextLong);
            setAction(Habits.Action.CALL);
            if (random.nextInt(3) == 0) playAmbientSound();
            return;
        }
        if (still > 15 && random.nextInt(settled ? 70 : 140) == 0) {
            Habits.Action a = hb.randomIdle(random::nextLong);
            if (a.behaviour() && !HerpBehaviour.on()) return; // M81: the eye licking of the geckos
            actionLeft = a.ticks(random::nextLong);
            setAction(a);
        }
    }

    /**
     * M54: a frog or a mudskipper outside a tank hops (it used to glide over the ground with its legs still): while it walks on
     * the ground it jumps a little every few ticks.
     */
    @Override
    public void aiStep() {
        if (!level().isClientSide()) climbTick();
        super.aiStep();
        if (level().isClientSide() || inTank() || isTadpole() || isInWater() || climbPhase != 0) return;
        if (species.body() != HerpSpecies.Body.FROG && species.body() != HerpSpecies.Body.MUDSKIPPER) return;
        if (hopWait > 0) hopWait--;
        Vec3 v = getDeltaMovement();
        boolean walking = !getNavigation().isDone() && v.x * v.x + v.z * v.z > 1e-5;
        if (walking && onGround() && hopWait <= 0) {
            double up = species == HerpSpecies.HORNED_FROG ? 0.24 : species.body() == HerpSpecies.Body.MUDSKIPPER ? 0.2 : 0.3;
            setDeltaMovement(v.x * 1.6, up, v.z * 1.6);
            hopWait = 8 + random.nextInt(8);
        }
    }

    // ------------------------------------------------------------------ M62: climbing in the world

    /** M62: the face it climbs (direction from the animal to the face), while {@link #climbPhase} is not 0. */
    @Nullable
    private Direction climbFace;
    /** M62: the height its feet climb to. */
    private double climbTop;
    /** M62: 0 = not climbing, 1 = up, 2 = holding on, 3 = down. */
    private int climbPhase;
    /** M62: walks on over the edge at the top (else it holds on there and comes down again). */
    private boolean climbOver;
    private int climbTicks, climbHold, climbRest;
    /** M62: the next climb stops this many blocks up and holds on for {@link #climbLimitHold} ticks (0: to the top and over). */
    private int climbLimit, climbLimitHold;

    /** M62: how it climbs outside a tank ({@link WorldClimbing}). */
    public WorldClimbing.Style worldClimb() {
        return isTadpole() ? WorldClimbing.Style.NONE : WorldClimbing.style(species);
    }

    /** M62: on a face in the world now (server). */
    public boolean climbingInWorld() {
        return climbPhase != 0;
    }

    /** M62: holding on high up a wall (server). */
    public boolean clingingInWorld() {
        return climbPhase == 2;
    }

    /** M62 (the wall goal): the next climb goes only {@code blocks} up and holds on there for {@code hold} ticks. */
    public void climbPart(int blocks, int hold) {
        climbLimit = Math.max(0, blocks);
        climbLimitHold = Math.max(1, hold);
    }

    @Override
    protected boolean holdsOnInWorld() {
        return climbPhase != 0;
    }

    @Override
    protected LandWalker.Pose worldPose() {
        return climbPhase != 0 && climbFace != null ? LandWalker.Pose.wall(climbFace) : LandWalker.Pose.NONE;
    }

    /** M62: a climber does not jump up a step outside the water (it climbs it); the frogs and the mudskipper still do. */
    @Override
    public void jumpFromGround() {
        WorldClimbing.Style st = worldClimb();
        if (!inTank() && !isInWater() && (st == WorldClimbing.Style.STEP || st == WorldClimbing.Style.WALL)) return;
        super.jumpFromGround();
    }

    @Override
    public void travel(Vec3 input) {
        // M62: on a face it does not walk (the climb moves it)
        super.travel(climbPhase != 0 && !inTank() ? Vec3.ZERO : input);
    }

    /** M62: the face it is about to walk into: towards where its move control wants to go, else its heading. */
    private Direction aim() {
        var mc = getMoveControl();
        if (mc.hasWanted()) {
            double dx = mc.getWantedX() - getX(), dz = mc.getWantedZ() - getZ();
            if (dx * dx + dz * dz > 1e-4) return Direction.getApproximateNearest(dx, 0, dz);
        }
        return Direction.fromYRot(getYRot());
    }

    /**
     * M62 (server, every tick before the vanilla AI): starts a climb when it walks into a face it can climb and moves it along
     * the face: up at its climbing speed, over the edge at the top (or holding on and down again), with no gravity on the way.
     */
    private void climbTick() {
        if (isNoAi()) return; // M72: an animal without AI (a frozen smoke animal, a map maker's) stays where it is, on a face too
        WorldClimbing.Style style = worldClimb();
        if (style == WorldClimbing.Style.NONE || inTank() || isInWater() || isBrumating() || isPassenger() || !isAlive()) {
            if (climbPhase != 0) endClimb(0);
            return;
        }
        if (climbRest > 0) climbRest--;
        if (climbPhase == 0) {
            if (climbRest > 0 || !horizontalCollision || !onGround()) return;
            BlockPos feet = BlockPos.containing(getX(), getY() + 0.05, getZ());
            // M72: the face it climbs is one its hitbox touches (the renderer lays the belly on the hitbox's side): the face towards
            // its aim, else the touching face most along its aim (it used to climb towards its aim with the face up to 0.6 off when
            // it bumped into another face, and hung in the air beside the face it climbed)
            Direction d = WorldClimbing.touchedFace(level(), getBoundingBox(), feet, aim(), style);
            if (d == null) return;
            int h = WorldClimbing.climbable(level(), feet, d, style);
            if (h <= 0) return;
            BlockPos front = feet.relative(d);
            climbOver = WorldClimbing.free(level(), front.above(h)) && WorldClimbing.free(level(), feet.above(h));
            int rise = h;
            climbHold = 200 + random.nextInt(400);
            if (climbLimit > 0 && climbLimit < h) {
                rise = climbLimit;
                climbOver = false;
                climbHold = climbLimitHold;
            }
            climbLimit = 0;
            climbFace = d;
            climbTop = feet.getY() + rise;
            climbPhase = 1;
            climbTicks = 0;
            setNoGravity(true);
            // (a step climber keeps its path: it walks on along it over the edge; the wall goal stops it at the top)
        }
        Direction d = climbFace;
        double v = WorldClimbing.speed(species);
        double px = d.getStepX(), pz = d.getStepZ();
        setYRot(d.toYRot());
        yBodyRot = getYRot();
        yHeadRot = getYRot();
        climbTicks++;
        // M72: on the face it holds on: going down along it is no fall (a crested gecko took 2-3 hearts of fall damage at the
        // foot of a five-block wall); a real fall starts where it lets go
        resetFallDistance();
        switch (climbPhase) {
            case 1 -> {
                if (getY() >= climbTop - 1e-4) {
                    if (climbOver) {
                        // over the edge onto the top
                        setPos(getX(), climbTop + 0.001, getZ());
                        endClimb(10);
                        setDeltaMovement(px * 0.12, 0.0, pz * 0.12);
                        return;
                    }
                    climbPhase = 2;
                    setDeltaMovement(px * 0.01, 0, pz * 0.01);
                    return;
                }
                if (climbTicks > 400 || verticalCollision && !onGround() && climbTicks > 2) {
                    endClimb(80); // stuck: it lets go
                    return;
                }
                setDeltaMovement(px * 0.03, v, pz * 0.03);
            }
            case 2 -> {
                setDeltaMovement(px * 0.01, 0, pz * 0.01);
                getNavigation().stop();
                if (--climbHold <= 0) {
                    climbPhase = 3;
                    climbTicks = 0; // M72: the way down has its own time limit (it let go high up after a long hold and fell)
                }
            }
            default -> {
                if (onGround() || climbTicks > 600) {
                    endClimb(100);
                    return;
                }
                setDeltaMovement(px * 0.01, -v, pz * 0.01);
                getNavigation().stop();
            }
        }
    }

    private void endClimb(int rest) {
        climbPhase = 0;
        climbFace = null;
        climbRest = rest;
        setNoGravity(inTank());
    }

    // ------------------------------------------------------------------ needs, food

    // ------------------------------------------------------------------ M56: the tadpole in a bromeliad

    /** M56: the water cup of a bromeliad this tadpole lives in (tank position), or null (it swims in the tank's water). */
    @Nullable
    private Vec3 nursery;

    @Nullable
    public Vec3 nursery() {
        return nursery;
    }

    /** M56: puts a tadpole into the water cup of a bromeliad (it stays there until it is a froglet). */
    public void putInNursery(Vec3 cup) {
        nursery = cup;
        snapTo(cup.x, cup.y, cup.z, getYRot(), 0F);
    }

    /** M56: a tadpole in a bromeliad's cup right now. */
    public boolean inNursery() {
        return nursery != null && isTadpole();
    }

    @Override
    protected void customServerAiStep(net.minecraft.server.level.ServerLevel serverLevel) {
        if (inNursery() && inTank()) {
            // it stays in its cup (the bromeliad holds it; the walker waits)
            if (position().distanceToSqr(nursery) > 1e-5) setPos(nursery.x, nursery.y, nursery.z);
            walker.hold();
            return;
        }
        super.customServerAiStep(serverLevel);
    }

    /** Part c: a dart frog tadpole (in the water until {@link #METAMORPHOSIS}). */
    public boolean isTadpole() {
        return species.tadpoles() && isBaby() && growth() < METAMORPHOSIS;
    }

    /** Part c: what a tadpole needs: the water of a paludarium at the species' water temperature, nothing of the air. */
    public static TerrariumNeeds tadpoleNeeds(HerpSpecies s) {
        TerrariumNeeds n = s.needs();
        return new TerrariumNeeds(TerrariumNeeds.Habitat.PALUDARIUM, TerrariumNeeds.Range.ANY, TerrariumNeeds.Range.ANY, 0, TerrariumNeeds.Range.ANY, false,
                n.water(), 0);
    }

    @Override
    public TerrariumNeeds terrariumNeeds() {
        return isTadpole() ? tadpoleNeeds(species) : species.needs(!isBaby());
    }

    @Override
    public LandWalker.Gait gait() {
        return isTadpole() ? species.gait().with(LandWalker.Style.SWIM) : species.gait();
    }

    @Override
    protected boolean usesBox() {
        return species.box();
    }

    /** Hungry enough to eat (the snake waits about a week after a meal). */
    private boolean hungry() {
        return !isBrumating() && daysSinceFed() >= species.mealDays() - 1e-9;
    }

    @Override
    public boolean eatsFood(BettaFood.Kind kind) {
        if (isTadpole()) return kind == BettaFood.Kind.NORMAL || kind == BettaFood.Kind.FRY || kind == BettaFood.Kind.FRY_START; // algae, fine food
        return species.eats(TerrariumFood.Diet.ANIMAL) && (kind == BettaFood.Kind.NORMAL || kind == BettaFood.Kind.LIVE) && hungry();
    }

    @Override
    public boolean eats(TerrariumFood.Diet d) {
        return !isTadpole() && species.eats(d) && hungry();
    }

    @Override
    public double stockWeight() {
        return species.stock() * (isBaby() ? 0.1 + 0.9 * growth() : 1.0);
    }

    @Override
    public double starveDays() {
        return species.starveDays();
    }

    // ------------------------------------------------------------------ brumation

    public boolean isBrumating() {
        return entityData.get(DATA_BRUMATING);
    }

    public void setBrumating(boolean b) {
        if (b != isBrumating()) entityData.set(DATA_BRUMATING, b);
    }

    public static boolean brumationOn() {
        return ServerConfig.getOr(ServerConfig.TERRA_BRUMATION, true);
    }

    public static double brumationBelow() {
        return ServerConfig.getOr(ServerConfig.TERRA_BRUMATION_BELOW, 12.0);
    }

    @Override
    protected boolean resting() {
        return isBrumating() || withdrawn(); // M81: pulled in, it does not walk
    }

    @Override
    public void onTerrariumCare(ServerLevel level, TankBlockEntity c, TerrariumNeeds.Assessment a, double days) {
        TankData t = c.getTank();
        if (species.brumates() && brumationOn() && t.hasClimate()) {
            double air = t.airTemp(), below = brumationBelow();
            if (!isBrumating() && air < below) {
                setBrumating(true);
                org.overengineer.bettacraft.tank.TankCare.log(level, c, "log.bettacraft.turtle.brumation_start", org.overengineer.bettacraft.tank.TankCare.nameArg(this));
            } else if (isBrumating() && air > below + 2) {
                setBrumating(false);
                org.overengineer.bettacraft.tank.TankCare.log(level, c, "log.bettacraft.turtle.brumation_end", org.overengineer.bettacraft.tank.TankCare.nameArg(this));
            }
        } else if (isBrumating()) {
            setBrumating(false);
        }
        frost = t.hasClimate() && t.airTemp() < FROST;
        if (nursery != null && !isTadpole()) {
            // M56: a froglet now: it leaves the bromeliad
            nursery = null;
            org.overengineer.bettacraft.tank.TankCare.log(level, c, "log.bettacraft.terrarium_plant.froglet", org.overengineer.bettacraft.tank.TankCare.nameArg(this));
        }
        if (inNursery()) feed(); // M56: the mother feeds the tadpoles in the bromeliads (unfertilized eggs)
        fresh = species.brackish() && org.overengineer.bettacraft.terrarium.Mudskippers.fresh(t); // M49
        if (isBrumating()) pauseHunger(days);
        super.onTerrariumCare(level, c, adjust(a), days);
    }

    /** A brumating tortoise does not mind the cold, the missing basking spot or UV; frost and the wrong tank still count. */
    @Override
    public TerrariumNeeds.Assessment adjust(TerrariumNeeds.Assessment a) {
        if (inNursery()) return TerrariumNeeds.Assessment.FINE; // M56: the cup of a bromeliad is all it needs
        if (fresh) { // M49: the mudskipper in fresh water
            EnumSet<TerrariumNeeds.Problem> p = EnumSet.noneOf(TerrariumNeeds.Problem.class);
            p.addAll(a.problems());
            p.add(TerrariumNeeds.Problem.FRESH_WATER);
            a = new TerrariumNeeds.Assessment(p, a.severity() + 0.1);
        }
        if (!isBrumating() || a.fine()) return a;
        EnumSet<TerrariumNeeds.Problem> left = EnumSet.noneOf(TerrariumNeeds.Problem.class);
        for (var p : a.problems()) {
            if (p == TerrariumNeeds.Problem.TOO_COLD && !frost) continue;
            if (p == TerrariumNeeds.Problem.NO_BASKING || p == TerrariumNeeds.Problem.NO_UV || p == TerrariumNeeds.Problem.TOO_DRY) continue;
            left.add(p);
        }
        return left.isEmpty() ? TerrariumNeeds.Assessment.FINE : new TerrariumNeeds.Assessment(left, frost ? a.severity() : 0.1);
    }

    // ------------------------------------------------------------------ breeding (HerpBreeding)

    public boolean layReady(long now) {
        return female && !isBaby() && !isBrumating() && now >= nextLay;
    }

    public void laid(long now, double intervalDays) {
        nextLay = now + Math.round(intervalDays * TICKS_PER_DAY);
        nestTarget = null;
        nestTicks = 0;
    }

    /** GameTests: she may lay now. */
    public void setNextLayForTest(long time) {
        nextLay = time;
    }

    @Nullable
    public Vec3 nestTarget() {
        return nestTarget;
    }

    /** Walk to the nest (up to 30 s). */
    public void goNest(ServerLevel level, TankData t, Vec3 nest) {
        nestTarget = nest;
        nestTicks = 0;
        walker.goTo(this, level, t, nest, 600);
    }

    /** One more second on the way to the nest; true when she gave up (the walker lost it). */
    public boolean nestTimeout() {
        nestTicks += 20;
        if (nestTicks > 900) {
            nestTarget = null;
            nestTicks = 0;
            return true;
        }
        return false;
    }

    public void forgetNest() {
        nestTarget = null;
        nestTicks = 0;
    }

    // ------------------------------------------------------------------ spawning

    @Nullable
    @Override
    public SpawnGroupData finalizeSpawn(ServerLevelAccessor level, DifficultyInstance difficulty, EntitySpawnReason spawnType, @Nullable SpawnGroupData data) {
        SpawnGroupData out = super.finalizeSpawn(level, difficulty, spawnType, data);
        female = random.nextBoolean();
        if (species.varieties().size() > 1) setVariety(HerpSpawns.variety(species, level.getBiome(blockPosition()), random, spawnType));
        wild = spawnType == EntitySpawnReason.NATURAL;
        if (isBaby()) makeHatchling();
        return out;
    }

    // ------------------------------------------------------------------ bucket / box

    @Override
    public boolean fromBucket() {
        return fromBucket;
    }

    @Override
    public void setFromBucket(boolean b) {
        fromBucket = b;
    }

    /** What the bucket or box keeps besides the vanilla data. */
    public CompoundTag saveTurtle() {
        CompoundTag t = saveTerrarium();
        t.putBoolean("female", female);
        t.putInt("variety", variety());
        t.putInt("age", getAge());
        t.putInt("gen", generation);
        if (isBrumating()) t.putBoolean("brumating", true);
        return t;
    }

    public void loadTurtle(CompoundTag t) {
        loadTerrarium(t);
        if (t.contains("female")) female = t.getBooleanOr("female", false);
        setVariety(t.getIntOr("variety", 0));
        if (t.contains("age")) setAge(t.getIntOr("age", 0));
        generation = t.getIntOr("gen", 0);
        setBrumating(t.getBooleanOr("brumating", false));
        if (isBaby()) entityData.set(DATA_GROWTH, growth());
        refreshDimensions();
    }

    @Override
    public void saveToBucketTag(ItemStack stack) {
        Bucketable.saveDefaultDataToBucketTag(this, stack);
        CompoundTag t = saveTurtle();
        CustomData.update(DataComponents.BUCKET_ENTITY_DATA, stack, c -> c.put("terrarium", t));
    }

    @Override
    public void loadFromBucketTag(CompoundTag tag) {
        Bucketable.loadDefaultDataFromBucketTag(this, tag);
        wild = false;
        if (tag.contains("terrarium")) loadTurtle(tag.getCompoundOrEmpty("terrarium"));
        withdraw(100 + random.nextInt(60)); // M81: carried in a bucket or a box, a turtle comes out pulled in
    }

    @Override
    public ItemStack getBucketItemStack() {
        return new ItemStack(ModItems.herpContainer(species));
    }

    @Override
    public SoundEvent getPickupSound() {
        return species.box() ? SoundEvents.ARMOR_EQUIP_LEATHER.value() : SoundEvents.BUCKET_FILL_FISH;
    }

    @Override
    public boolean requiresCustomPersistence() {
        return super.requiresCustomPersistence() || fromBucket;
    }

    @Override
    public void addAdditionalSaveData(ValueOutput output) {
        CompoundTag tag = new CompoundTag();
        super.addAdditionalSaveData(output);
        tag.putBoolean("FromBucket", fromBucket);
        tag.putBoolean("Female", female);
        tag.putInt("Variety", variety());
        tag.putInt("Generation", generation);
        tag.putLong("NextLay", nextLay);
        tag.putBoolean("Brumating", isBrumating());
        if (nextShed >= 0) tag.putLong("ShedIn", nextShed - level().getGameTime()); // M81: relative, so a bucket keeps the time
        if (isShedding()) tag.putLong("ShedLeft", shedUntil - level().getGameTime());
        if (nursery != null) { // M56
            tag.putDouble("NurseryX", nursery.x);
            tag.putDouble("NurseryY", nursery.y);
            tag.putDouble("NurseryZ", nursery.z);
        }
        NbtCompat.write(output, tag);
    }

    @Override
    public void readAdditionalSaveData(ValueInput input) {
        CompoundTag tag = NbtCompat.read(input);

        super.readAdditionalSaveData(input);
        fromBucket = tag.getBooleanOr("FromBucket", false);
        if (tag.contains("Female")) female = tag.getBooleanOr("Female", false);
        setVariety(tag.getIntOr("Variety", 0));
        generation = tag.getIntOr("Generation", 0);
        nextLay = tag.getLongOr("NextLay", 0L);
        setBrumating(tag.getBooleanOr("Brumating", false));
        if (tag.contains("ShedIn")) nextShed = level().getGameTime() + tag.getLongOr("ShedIn", 0L); // M81
        if (tag.contains("ShedLeft")) {
            shedUntil = level().getGameTime() + tag.getLongOr("ShedLeft", 0L);
            setShedding(true);
        }
        nursery = tag.contains("NurseryX") ? new Vec3(tag.getDoubleOr("NurseryX", 0d), tag.getDoubleOr("NurseryY", 0d), tag.getDoubleOr("NurseryZ", 0d)) : null; // M56
        if (isBaby()) entityData.set(DATA_GROWTH, growth());
    }

    // ------------------------------------------------------------------ sounds by body plan (vanilla sounds)

    /** M52c (26.1): the hiss of the classic cat (the cat sounds are sound variants since 26.1). */
    private static final SoundEvent CAT_HISS = SoundEvents.CAT_SOUNDS.get(net.minecraft.world.entity.animal.feline.CatSoundVariants.SoundSet.CLASSIC)
            .adultSounds().hissSound().value();

    @Override
    protected SoundEvent getHurtSound(net.minecraft.world.damagesource.DamageSource source) {
        return switch (species.body()) {
            case TURTLE -> isBaby() ? SoundEvents.TURTLE_HURT_BABY : SoundEvents.TURTLE_HURT;
            case FROG -> SoundEvents.FROG_HURT;
            case GECKO -> SoundEvents.ARMADILLO_HURT;
            case SNAKE -> CAT_HISS; // M52c (26.1): the cat sounds are variants
            case MUDSKIPPER -> SoundEvents.TROPICAL_FISH_HURT;
        };
    }

    @Override
    protected SoundEvent getDeathSound() {
        return switch (species.body()) {
            case TURTLE -> isBaby() ? SoundEvents.TURTLE_DEATH_BABY : SoundEvents.TURTLE_DEATH;
            case FROG -> SoundEvents.FROG_DEATH;
            case GECKO -> SoundEvents.ARMADILLO_DEATH;
            case SNAKE -> CAT_HISS; // M52c (26.1): the cat sounds are variants
            case MUDSKIPPER -> SoundEvents.TROPICAL_FISH_DEATH;
        };
    }

    @Override
    protected SoundEvent getAmbientSound() {
        // part c: a frog calls now and then (a dart frog high and soft), the others are silent
        return species.body() == HerpSpecies.Body.FROG && !isTadpole() && random.nextInt(4) == 0 ? SoundEvents.FROG_AMBIENT : null;
    }

    @Override
    public float getVoicePitch() {
        return species == HerpSpecies.DART_FROG ? 1.8F : super.getVoicePitch();
    }

    @Override
    protected float getSoundVolume() {
        return species.body() == HerpSpecies.Body.TURTLE ? super.getSoundVolume() : 0.35F;
    }

    @Override
    public int getAmbientSoundInterval() {
        return 600;
    }

    @Override
    protected void playStepSound(BlockPos pos, net.minecraft.world.level.block.state.BlockState state) {
        switch (species.body()) {
            case TURTLE -> playSound(isBaby() ? SoundEvents.TURTLE_SHAMBLE_BABY : SoundEvents.TURTLE_SHAMBLE, 0.15F, 1.0F);
            case FROG -> playSound(SoundEvents.FROG_STEP, 0.1F, 1.4F);
            case MUDSKIPPER -> playSound(SoundEvents.TROPICAL_FISH_FLOP, 0.06F, 1.6F);
            default -> playSound(SoundEvents.ARMADILLO_STEP, 0.08F, 1.5F);
        }
    }
}
