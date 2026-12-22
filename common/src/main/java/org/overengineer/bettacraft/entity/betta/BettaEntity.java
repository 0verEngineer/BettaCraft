package org.overengineer.bettacraft.entity.betta;

import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.level.storage.ValueInput;
import org.overengineer.bettacraft.util.NbtCompat;
import org.overengineer.bettacraft.config.Features;
import org.overengineer.bettacraft.config.Feature;
import javax.annotation.Nullable;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySelector;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.SpawnGroupData;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.AvoidEntityGoal;
import net.minecraft.world.entity.ai.goal.PanicGoal;
import net.minecraft.world.entity.animal.fish.AbstractFish;
import net.minecraft.world.entity.Bucketable;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.overengineer.bettacraft.BettaCraft;
import org.overengineer.bettacraft.genetics.BettaGenome;
import org.overengineer.bettacraft.genetics.BettaGenotype;
import org.overengineer.bettacraft.registry.ModDataComponents;
import org.overengineer.bettacraft.registry.ModItems;

/**
 * The betta (PLAN 5.1). Wild bettas have no needs. Inside a Bettacraft tank (attachment {@code bettacraft:tank_ref})
 * the fish is confined to the tank's water, its health timers run and it grows ({@link BettaCare}); breeding, fights
 * and predators are handled per tank ({@link org.overengineer.bettacraft.tank.TankBreeding}).
 */
public class BettaEntity extends AbstractFish {
    /** Genome, sex and stage for the renderer (server -> client). */
    private static final EntityDataAccessor<String> DATA_LOOK = SynchedEntityData.defineId(BettaEntity.class, EntityDataSerializers.STRING); // M52b: SNBT
    private static final EntityDataAccessor<Boolean> DATA_SICK = SynchedEntityData.defineId(BettaEntity.class, EntityDataSerializers.BOOLEAN);
    /** Bit 0: flaring, bit 1: breeding colours (female bars). */
    private static final EntityDataAccessor<Byte> DATA_FLAGS = SynchedEntityData.defineId(BettaEntity.class, EntityDataSerializers.BYTE);
    private static final Identifier SICK_SLOW = BettaCraft.id("sick_slowness");
    public static final int FLAG_FLARE = 1, FLAG_MOOD = 2, FLAG_VARIED = 4;
    /** M26 part b: a varied diet (stronger colours), server side; synced in the flags. */
    boolean varied;

    private BettaData data;
    BettaHealth health = new BettaHealth();
    BettaBreeding breeding = new BettaBreeding();
    LifeStage liveStage = LifeStage.ADULT;
    double stageDays;
    /** Game time up to which the health timers have been simulated (-1 = never). */
    long lastSimTime = -1;
    /** False until the first server tick after loading (catch-up or "time stood still"). */
    boolean simStarted;
    /** Water volume of the tank this fish lives in (server, refreshed regularly; M10: the actual shape); null outside tanks. */
    @Nullable
    org.overengineer.bettacraft.tank.TankWaterVolume tankWater;

    /** Water volume of the tank this fish lives in (server); null outside tanks. */
    @Nullable
    public org.overengineer.bettacraft.tank.TankWaterVolume tankWater() {
        return tankWater;
    }
    /** Hand-fed food sinking here (server); bettas swim towards it until {@link #foodUntil}. */
    @Nullable
    Vec3 foodTarget;
    long foodUntil;

    // behaviour set by the tank simulation (server, transient)
    @Nullable
    Entity pursueTarget;
    long pursueUntil;
    @Nullable
    Entity fleeFrom;
    long fleeUntil;
    @Nullable
    Vec3 nestSpot;
    long nestUntil;
    long flareUntil, moodUntil;
    /**
     * M11: a mirror stick this male flares at (transient): it holds still and shows it its side - bettas see with the
     * eyes on the sides of the head, so a displaying male stands broadside to its rival, not nose to nose.
     */
    @Nullable
    Vec3 mirrorAt;
    long mirrorUntil;
    /** Which side faces the mirror while displaying (+90 or -90 degrees from the direction to it; 0 = not chosen yet). */
    int mirrorSide;
    /** Fractional damage (fights, chasing) not applied yet; applied in whole points. */
    double pendingDamage;
    @Nullable
    Entity pendingAttacker;

    // client cache of DATA_LOOK
    private BettaGenome lookGenome = BettaGenome.DEFAULT;
    private boolean lookFemale;
    private LifeStage lookStage = LifeStage.ADULT;

    public BettaEntity(EntityType<? extends BettaEntity> type, Level level) {
        super(type, level);
        this.data = BettaData.create(BettaGenome.DEFAULT, false, 0);
        this.moveControl = new BettaMoveControl(this); // smooth curves instead of the vanilla fish's snap turns
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Mob.createMobAttributes().add(Attributes.MAX_HEALTH, 6.0).add(Attributes.MOVEMENT_SPEED, 0.7);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(DATA_LOOK, "");
        builder.define(DATA_SICK, false);
        builder.define(DATA_FLAGS, (byte) 0);
    }

    private BettaBehaviourGoals.NightRest nightRest;

    /** M81 GameTests: where it rests at night (null: not resting). */
    @javax.annotation.Nullable
    public Vec3 nightRestSpot() {
        return nightRest == null ? null : nightRest.spot();
    }

    /** M81 (client): how pale it is in a dark tank at night (0..1), and the last tick's value. */
    public float nightPale, nightPaleO;
    private boolean darkNow;

    @Override
    protected void registerGoals() {
        // Not calling super: AbstractFish's random swim goal is replaced by one that knows the tank.
        this.goalSelector.addGoal(0, new PanicGoal(this, 1.25) {
            @Override
            public boolean canUse() {
                return pursueTarget == null && super.canUse();
            }
        });
        this.goalSelector.addGoal(1, new BettaBehaviourGoals.Flee(this));
        this.goalSelector.addGoal(1, new BettaBehaviourGoals.Pursue(this));
        this.goalSelector.addGoal(2, new AvoidEntityGoal<>(this, Player.class, 8.0F, 1.6, 1.4,
                e -> EntitySelector.NO_SPECTATORS.test(e) && tankWater == null));
        this.goalSelector.addGoal(3, new BettaBehaviourGoals.Nest(this));
        this.goalSelector.addGoal(4, nightRest = new BettaBehaviourGoals.NightRest(this)); // M81
        this.goalSelector.addGoal(4, new BettaSwimGoal(this));
    }

    // ------------------------------------------------------------------ data

    @Override
    public SpawnGroupData finalizeSpawn(ServerLevelAccessor level, DifficultyInstance difficulty, EntitySpawnReason spawnType,
                                        @Nullable SpawnGroupData groupData) {
        boolean wild = spawnType == EntitySpawnReason.NATURAL || spawnType == EntitySpawnReason.CHUNK_GENERATION;
        // M22.3: now and then a wild betta shows bred colours openly
        BettaGenotype genotype = wild ? org.overengineer.bettacraft.world.Wildlife.betta(random) : BettaGenotype.randomDomestic(random);
        setBettaData(BettaData.create(genotype, random.nextBoolean(), level.getLevel().getGameTime()));
        return super.finalizeSpawn(level, difficulty, spawnType, groupData);
    }

    /** Current data including the live health, breeding and growth state (server). */
    public BettaData getBettaData() {
        return data.withLive(health, breeding, liveStage, stageDays);
    }

    public void setBettaData(BettaData d) {
        this.data = d;
        this.health = d.healthState();
        this.breeding = d.breedingState();
        this.liveStage = d.lifeStage().isEntity() ? d.lifeStage() : LifeStage.FRY;
        this.stageDays = d.stageDays();
        syncLook();
        refreshDimensions();
    }

    /** Moves to the next life stage (server). */
    void setStage(LifeStage s) {
        this.liveStage = s;
        this.stageDays = 0;
        this.data = data.withStage(s);
        syncLook();
        refreshDimensions();
    }

    void syncLook() {
        CompoundTag look = new CompoundTag();
        BettaGenome.CODEC.encodeStart(NbtOps.INSTANCE, data.genome()).result().ifPresent(t -> look.put("genome", t));
        look.putBoolean("female", data.female());
        look.putString("stage", liveStage.id());
        entityData.set(DATA_LOOK, NbtCompat.syncTag(look));
        entityData.set(DATA_SICK, health.isSick());
        AttributeInstance speed = getAttribute(Attributes.MOVEMENT_SPEED);
        if (speed != null) {
            if (health.isSick()) {
                speed.addOrUpdateTransientModifier(new AttributeModifier(SICK_SLOW, -0.4, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
            } else {
                speed.removeModifier(SICK_SLOW);
            }
        }
    }

    @Override
    public void onSyncedDataUpdated(EntityDataAccessor<?> key) {
        super.onSyncedDataUpdated(key);
        if (DATA_LOOK.equals(key)) {
            CompoundTag look = NbtCompat.unsyncTag(entityData.get(DATA_LOOK));
            lookGenome = BettaGenome.CODEC.parse(NbtOps.INSTANCE, look.getCompoundOrEmpty("genome")).result().orElse(BettaGenome.DEFAULT);
            lookFemale = look.getBooleanOr("female", false);
            lookStage = NbtCompat.has(look, "stage", Tag.TAG_STRING) ? LifeStage.byId(look.getStringOr("stage", "")) : LifeStage.ADULT;
            refreshDimensions();
        }
    }

    /** Genome as known on this side (server: authoritative, client: synced). */
    public BettaGenome genome() {
        if (level().isClientSide()) return lookGenome;
        // M17: expressing the genotype every tick (aiStep, extents) allocated a genome per fish and tick; it only
        // changes with the data or the genetics (datapack reload)
        org.overengineer.bettacraft.genetics.GeneticsData g = org.overengineer.bettacraft.genetics.GeneticsData.get();
        if (expressedFor != data || expressedWith != g || expressed == null) {
            expressed = data.genome();
            expressedFor = data;
            expressedWith = g;
        }
        return expressed;
    }

    private BettaGenome expressed;
    private BettaData expressedFor;
    private org.overengineer.bettacraft.genetics.GeneticsData expressedWith;

    /** Genotype (server only; the client sees it through the tank menu). */
    public BettaGenotype genotype() {
        return data.genotype();
    }

    public boolean isFemale() {
        return level().isClientSide() ? lookFemale : data.female();
    }

    public LifeStage lifeStage() {
        LifeStage s = level() != null && level().isClientSide() ? lookStage : liveStage;
        return s == null ? LifeStage.ADULT : s;
    }

    public String stage() {
        return lifeStage().id();
    }

    public boolean isAdult() {
        return lifeStage() == LifeStage.ADULT;
    }

    /** Progress 0..1 within the current stage (server). */
    public double stageProgress() {
        double d = liveStage.days();
        return Double.isInfinite(d) || d <= 0 ? 1.0 : Mth.clamp(stageDays / d, 0, 1);
    }

    /**
     * Young fish are tiny (fry 1/4 size): a slightly larger target for the crosshair (bucket, fish bag, Jade) without
     * changing the collision box.
     */
    @Override
    public float getPickRadius() {
        return switch (lifeStage()) {
            case FRY, EGG, LARVA -> 0.18F;
            case JUVENILE -> 0.1F;
            default -> 0.0F;
        };
    }

    @Override
    public boolean isBaby() {
        return !isAdult();
    }

    @Override
    public float getAgeScale() {
        return lifeStage().scale();
    }

    /**
     * M36: the hitbox (and, in the renderer, the model) times the size setting ({@code sizes.betta}: Normal 0.77, Large 1).
     * The stocking, the breeding and every other game value do not depend on it.
     */
    @Override
    protected net.minecraft.world.entity.EntityDimensions getDefaultDimensions(net.minecraft.world.entity.Pose pose) {
        float f = org.overengineer.bettacraft.config.AnimalSizes.bettaFactor();
        sizeFactor = f; // the tick sees no change after a refresh from elsewhere
        return super.getDefaultDimensions(pose).scale(f);
    }

    /** M36: how big the fish is drawn relative to an adult of the size before M36 (life stage times the size setting). */
    public float sizeScale() {
        return lifeStage().scale() * org.overengineer.bettacraft.config.AnimalSizes.bettaFactor();
    }

    public boolean isSick() {
        return entityData.get(DATA_SICK);
    }

    /** Client: how far the fins are spread for flaring, 0..1, interpolated for the frame. */
    public float flareAmount(float partialTick) {
        return net.minecraft.util.Mth.lerp(partialTick, flareAmountO, flareAmount);
    }

    private float flareAmount, flareAmountO;

    public boolean isFlaring() {
        return (entityData.get(DATA_FLAGS) & FLAG_FLARE) != 0;
    }

    public boolean isInBreedingMood() {
        return (entityData.get(DATA_FLAGS) & FLAG_MOOD) != 0;
    }

    /** M26 part b: a varied diet (client: synced flag); the colours are a little stronger. */
    public boolean isVaried() {
        return (entityData.get(DATA_FLAGS) & FLAG_VARIED) != 0;
    }

    /** M26 part b: recomputes the varied-diet flag (server, after a meal and in the care step). */
    public void syncDiet() {
        varied = health.varied(org.overengineer.bettacraft.food.FoodDiet.params());
    }

    public BettaHealth health() {
        return health;
    }

    public BettaBreeding breeding() {
        return breeding;
    }

    /** M81 GameTests: until when it swims to food or to a begging spot. */
    public long foodUntilForTest() {
        return foodUntil;
    }

    /** Hand-fed food: swim towards {@code spot} until game time {@code until}. */
    public void setFoodTarget(Vec3 spot, long until) {
        this.foodTarget = spot;
        this.foodUntil = until;
    }

    /** Chase {@code target} (fights, nest defence) for a while. */
    public void pursue(Entity target, long until) {
        this.pursueTarget = target;
        this.pursueUntil = until;
    }

    /** M54 (GameTests): drops every goal (the fish then only drifts by its move control). */
    public void stopGoalsForTest() {
        // M63: removeAllGoals does not stop a running goal: a swim that had begun went on (straight swim of the move control,
        // or a path of the navigation, whose nodes then set the wanted position again every tick) and carried the "waiting"
        // betta up to a block away (the flaky aWaitingBettaKeepsItsHeight). Stop the goals, the path and the straight swim.
        goalSelector.getAvailableGoals().stream().filter(net.minecraft.world.entity.ai.goal.WrappedGoal::isRunning).toList().forEach(net.minecraft.world.entity.ai.goal.WrappedGoal::stop);
        goalSelector.removeAllGoals(g -> true);
        getNavigation().stop();
        if (moveControl instanceof BettaMoveControl bmc) bmc.hold();
        setSpeed(0);
        setZza(0);
    }

    public void flee(Entity from, long until) {
        this.fleeFrom = from;
        this.fleeUntil = until;
    }

    /** Stay below the nest (building, guarding, spawning). */
    public void keepAtNest(Vec3 spot, long until) {
        this.nestSpot = spot;
        this.nestUntil = until;
    }

    public void flare(long until) {
        this.flareUntil = Math.max(flareUntil, until);
    }

    /**
     * M11: flare at a mirror stick held at {@code at} (purely cosmetic: flaring, slowing down, facing the mirror) and
     * refresh the mirror training of the breeding state.
     */
    public void flareAtMirror(Vec3 at, long until) {
        flare(until);
        this.mirrorAt = at;
        this.mirrorUntil = until;
        breeding().train();
    }

    /** M82.1 (server): whether the breeding mood lasts at {@code now} (the synced flag follows a tick later). */
    public boolean inBreedingMoodAt(long now) {
        return now < moodUntil;
    }

    public void showBreedingMood(long until) {
        this.moodUntil = Math.max(moodUntil, until);
    }

    /**
     * Adds damage from a fight or chase; whole points are dealt as a hit by {@code attacker} (fractions accumulate so
     * slow damage over a day stays exact without a red flash every second).
     */
    public void addDamage(double amount, @Nullable Entity attacker) {
        pendingDamage += amount;
        if (attacker != null) pendingAttacker = attacker;
        if (pendingDamage >= 1.0) {
            float dmg = (float) Math.floor(pendingDamage);
            pendingDamage -= dmg;
            DamageSource src = pendingAttacker instanceof net.minecraft.world.entity.LivingEntity le
                    ? damageSources().mobAttack(le) : damageSources().generic();
            setInvulnerableTime(0);
            damageCooldownTime = 0; // M52e: 26.3 keeps the damage cooldown of living entities here
            hurt(src, dmg);
        }
    }

    public boolean isInTank() {
        return tankWater != null;
    }

    @Override
    public void addAdditionalSaveData(ValueOutput output) {
        CompoundTag tag = new CompoundTag();
        super.addAdditionalSaveData(output);
        tag.put(BettaData.KEY, getBettaData().save());
        tag.putLong("last_sim", lastSimTime);
        NbtCompat.write(output, tag);
    }

    @Override
    public void readAdditionalSaveData(ValueInput input) {
        CompoundTag tag = NbtCompat.read(input);

        super.readAdditionalSaveData(input);
        if (NbtCompat.has(tag, BettaData.KEY, Tag.TAG_COMPOUND)) {
            setBettaData(BettaData.load(tag.getCompoundOrEmpty(BettaData.KEY)));
        }
        lastSimTime = tag.contains("last_sim") ? tag.getLongOr("last_sim", 0L) : -1;
        simStarted = false;
    }

    // ------------------------------------------------------------------ bucket

    @Override
    public void saveToBucketTag(ItemStack stack) {
        Bucketable.saveDefaultDataToBucketTag(this, stack);
        BettaData d = getBettaData();
        // identical keys in entity NBT and bucket data (key "betta")
        CustomData.update(DataComponents.BUCKET_ENTITY_DATA, stack, t -> t.put(BettaData.KEY, d.save()));
        stack.set(ModDataComponents.FISH_DATA.get(), d);
    }

    @Override
    public void loadFromBucketTag(CompoundTag tag) {
        Bucketable.loadDefaultDataFromBucketTag(this, tag);
        BettaData d = BettaData.fromBucketTag(tag);
        if (d != null) setBettaData(d);
        // time in a bucket stands still
        lastSimTime = level().getGameTime();
    }

    /** Bucket pickup (vanilla, via AbstractFish): counts as catching a betta (advancement, handbook). */
    @Override
    protected net.minecraft.world.InteractionResult mobInteract(net.minecraft.world.entity.player.Player player, net.minecraft.world.InteractionHand hand) {
        boolean wasPresent = !isRemoved();
        net.minecraft.world.InteractionResult r = super.mobInteract(player, hand);
        if (!level().isClientSide() && wasPresent && isRemoved() && r.consumesAction()) {
            org.overengineer.bettacraft.progression.Progress.onBettaCaught(player);
        }
        return r;
    }

    @Override
    public ItemStack getBucketItemStack() {
        return new ItemStack(ModItems.BETTA_BUCKET.get());
    }

    // ------------------------------------------------------------------ ticking

    /** M21.5: the smoothed swimming pose on the client. */
    public final org.overengineer.bettacraft.entity.SwimPose swimPose = new org.overengineer.bettacraft.entity.SwimPose();

    /** M36: the size factor the hitbox was last made with ({@link org.overengineer.bettacraft.config.AnimalSizes}). */
    private float sizeFactor = org.overengineer.bettacraft.config.AnimalSizes.bettaFactor();

    @Override
    public void tick() {
        super.tick();
        // M36: the size setting changed (config reload, the server's setting arrived): the hitbox follows at once
        float f = org.overengineer.bettacraft.config.AnimalSizes.bettaFactor();
        if (f != sizeFactor) {
            sizeFactor = f;
            refreshDimensions();
        }
        if (level().isClientSide()) {
            // fins spread and fold smoothly (~8 ticks) instead of jumping when the synced flare flag toggles
            flareAmountO = flareAmount;
            flareAmount = net.minecraft.util.Mth.approach(flareAmount, isFlaring() ? 1F : 0F, 0.125F);
            // M81: the night colours (paler in a dark tank at night)
            nightPaleO = nightPale;
            if ((tickCount + getId()) % 10 == 0) darkNow = org.overengineer.bettacraft.entity.FishBehaviour.on()
                    && org.overengineer.bettacraft.entity.FishBehaviour.dark(level(), blockPosition());
            nightPale = net.minecraft.util.Mth.approach(nightPale, darkNow ? 1F : 0F, 0.01F);
            // M21.5: eased swimming speed and body yaw (the wiggle followed the raw last-tick speed, the body the synced yaw steps)
            swimPose.tick(this, 0.6F, 0F, 0F, false);
            if (Features.enabled(Feature.SMOOTH_SWIMMING)) {
                yBodyRot = swimPose.yaw();
                yHeadRot = yBodyRot;
            }
        }
        if (level() instanceof ServerLevel server && isAlive()) {
            BettaCare.serverTick(server, this);
            long now = server.getGameTime();
            byte flags = (byte) ((now < flareUntil ? FLAG_FLARE : 0) | (now < moodUntil ? FLAG_MOOD : 0) | (varied ? FLAG_VARIED : 0));
            if (flags != entityData.get(DATA_FLAGS)) entityData.set(DATA_FLAGS, flags);
        }
    }

    @Override
    public void aiStep() {
        super.aiStep();
        if (tankWater != null && !tankWater.near(position())) tankWater = null; // M50: moved by another mod, the care finds the tank again
        var water = tankWater;
        if (water != null && !level().isClientSide() && isInWater()) {
            // Keep our bettas inside the tank water (walls stop them anyway; this keeps them off the surface and, in a
            // free-shape tank, out of the notches).
            Vec3 p = position();
            double m = Math.max(0.05, 0.2 * sizeScale()); // M36: the drawn size
            Vec3 c = water.clamp(p, m + 1.0 / 16, 1.0 / 16 + 0.05, 0.3 * sizeScale());
            double cx = c.x, cy = c.y, cz = c.z;
            if (cx != p.x || cy != p.y || cz != p.z) {
                setDeltaMovement(getDeltaMovement().scale(0.5).add((cx - p.x) * 0.05, (cy - p.y) * 0.05, (cz - p.z) * 0.05));
            }
            // the fins reach well beyond the hitbox: keep the whole rendered fish (tail, fins) inside the glass
            Vec3 fin = BettaExtents.push(water, p, yBodyRot, genome().shape(), sizeScale(),
                    level().getGameTime() < flareUntil, 1.0 / 16 + 0.01);
            if (fin.lengthSqr() > 1e-8) {
                setPos(p.x + fin.x, p.y + fin.y, p.z + fin.z);
                Vec3 dm = getDeltaMovement();
                // no speed towards the glass the fish was pushed away from
                setDeltaMovement(fin.x * dm.x < 0 ? 0 : dm.x, fin.y * dm.y < 0 ? 0 : dm.y, fin.z * dm.z < 0 ? 0 : dm.z);
                p = position();
            }
            // M11: flaring at a mirror stick: hold still, broadside to the mirror (one eye on it), swaying slowly
            if (mirrorAt != null && level().getGameTime() < mirrorUntil) {
                double dx = mirrorAt.x - p.x, dz = mirrorAt.z - p.z;
                if (dx * dx + dz * dz > 1e-4) {
                    float towards = (float) (net.minecraft.util.Mth.atan2(dz, dx) * (180F / Math.PI)) - 90F;
                    if (mirrorSide == 0) {
                        // the side that needs the smaller turn
                        float a = net.minecraft.util.Mth.wrapDegrees(towards + 90F - getYRot());
                        float b = net.minecraft.util.Mth.wrapDegrees(towards - 90F - getYRot());
                        mirrorSide = Math.abs(a) <= Math.abs(b) ? 90 : -90;
                    }
                    float sway = 15F * net.minecraft.util.Mth.sin(level().getGameTime() * 0.06F + getId());
                    float want = towards + mirrorSide + sway;
                    setYRot(net.minecraft.util.Mth.approachDegrees(getYRot(), want, 6F));
                    setYBodyRot(getYRot());
                    setYHeadRot(getYRot());
                }
                setDeltaMovement(getDeltaMovement().scale(0.6));
                getNavigation().stop();
                if (moveControl instanceof BettaMoveControl bmc) bmc.stopDirect();
            } else {
                mirrorAt = null;
                mirrorSide = 0;
            }
            // inside interior decoration (rock, castle ...): swim up and out, and drop a path that leads through it
            if (tickCount % 5 == 0 && level() instanceof ServerLevel server && insideDecor(server, p)) {
                setDeltaMovement(getDeltaMovement().scale(0.3).add(0, 0.04, 0));
                getNavigation().stop();
                if (moveControl instanceof BettaMoveControl bmc) bmc.stopDirect();
            }
        }
    }

    private boolean insideDecor(ServerLevel server, Vec3 p) {
        var c = org.overengineer.bettacraft.tank.TankInhabitants.resolveController(server, this);
        return c != null && org.overengineer.bettacraft.tank.interior.InteriorObstacles.blocked(server.getServer(), c.getTank(), p);
    }

    /** True if the straight path from {@code a} to {@code b} does not cross solid interior decoration (samples every 1/8 block). */
    boolean pathFreeOfDecor(Vec3 a, Vec3 b) {
        if (!(level() instanceof ServerLevel server)) return true;
        var c = org.overengineer.bettacraft.tank.TankInhabitants.resolveController(server, this);
        if (c == null || c.getTank().regionId() < 0) return true;
        return org.overengineer.bettacraft.tank.interior.InteriorObstacles.lineFree(server.getServer(), c.getTank(), a, b);
    }

    @Override
    public void die(DamageSource source) {
        if (level() instanceof ServerLevel server && !isRemoved() && !dead) {
            BettaCare.onDeath(server, this, source);
        }
        super.die(source);
    }

    @Override
    protected boolean shouldDropLoot(ServerLevel serverLevel) {
        return tankWater == null && super.shouldDropLoot(serverLevel); // tank deaths: no drops (PLAN 5.5)
    }

    @Override
    public boolean shouldDropExperience() {
        return tankWater == null && super.shouldDropExperience();
    }

    @Override
    protected boolean canRandomSwim() {
        return true;
    }

    @Override
    public boolean removeWhenFarAway(double distance) {
        return tankWater == null && super.removeWhenFarAway(distance);
    }

    // ------------------------------------------------------------------ sounds

    @Override
    protected SoundEvent getFlopSound() {
        return SoundEvents.TROPICAL_FISH_FLOP;
    }

    @Override
    protected SoundEvent getAmbientSound() {
        return SoundEvents.TROPICAL_FISH_AMBIENT;
    }

    @Override
    protected SoundEvent getDeathSound() {
        return SoundEvents.TROPICAL_FISH_DEATH;
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return SoundEvents.TROPICAL_FISH_HURT;
    }

    /** M79.6: drawn at least {@code render.smallAnimalRenderDistance} blocks away, however tiny the hitbox ({@link org.overengineer.bettacraft.entity.RenderReach}). */
    @Override
    public boolean shouldRenderAtSqrDistance(double distSq) {
        return org.overengineer.bettacraft.entity.RenderReach.shouldRender(this, distSq);
    }
}
