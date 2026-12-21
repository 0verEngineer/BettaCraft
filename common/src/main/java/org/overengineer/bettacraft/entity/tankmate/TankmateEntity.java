package org.overengineer.bettacraft.entity.tankmate;

import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.level.storage.ValueInput;
import org.overengineer.bettacraft.util.NbtCompat;
import net.minecraft.world.InteractionResult;
import org.overengineer.bettacraft.config.Features;
import org.overengineer.bettacraft.config.Feature;
import javax.annotation.Nullable;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.SpawnGroupData;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.animal.fish.AbstractFish;
import net.minecraft.world.entity.Bucketable;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.phys.Vec3;
import org.overengineer.bettacraft.entity.betta.BettaBreeding;
import org.overengineer.bettacraft.entity.betta.BettaHealth;
import org.overengineer.bettacraft.entity.betta.LifeStage;
import org.overengineer.bettacraft.registry.ModItems;
import org.overengineer.bettacraft.tank.TankWaterVolume;
import org.overengineer.bettacraft.tankmates.TankmateGenes;
import org.overengineer.bettacraft.tankmates.TankmateSpecies;

/**
 * M19: a tankmate fish (one entity type per {@link TankmateSpecies}). Like the betta it has health timers, grows through
 * the life stages and breeds, but only inside a Bettacraft tank; outside it just swims around. Inside a tank it keeps to
 * its zone of the water column, shoals with its kind, rests on the bottom or sticks to the glass (corydoras, plecos,
 * otocinclus), hides in caves and plants and avoids the interior decoration ({@link TankmateBehaviour}); the needs are in
 * {@link TankmateCare}, the tank-level breeding and predation in {@link org.overengineer.bettacraft.tankmates.TankmateBreeding}.
 */
public class TankmateEntity extends AbstractFish {
    /** Variety, sex and stage for the renderer (server -> client). */
    private static final EntityDataAccessor<String> DATA_LOOK = SynchedEntityData.defineId(TankmateEntity.class, EntityDataSerializers.STRING); // M52b: SNBT
    private static final EntityDataAccessor<Byte> DATA_FLAGS = SynchedEntityData.defineId(TankmateEntity.class, EntityDataSerializers.BYTE);
    public static final int FLAG_SICK = 1, FLAG_GRAVID = 2, FLAG_GUARD = 4, FLAG_GLASS = 8, FLAG_REST = 16, FLAG_STRESS = 32, FLAG_HIDDEN = 64,
            /** M81: a resting stingray dug into the substrate ({@link org.overengineer.bettacraft.entity.FishBehaviour}). */
            FLAG_BURIED = 128;
    public static final String KEY = "tankmate";
    /** M48 part b: copepods a mandarin ate since its last meal (portions, not saved). */
    public double copepodMeal;
    static final double TICKS_PER_DAY = 24000.0;

    private final TankmateSpecies species;
    TankmateGenes genes;
    boolean female;
    LifeStage stage = LifeStage.ADULT;
    double stageDays;
    int generation;
    BettaHealth health = new BettaHealth();
    BettaBreeding breeding = new BettaBreeding();
    /** Livebearer females: days pregnant (-1 = not pregnant) and the father's genes. */
    double gravidDays = -1;
    @Nullable
    TankmateGenes gravidFather;
    long lastSimTime = -1;
    boolean simStarted;
    /** Stress reasons of the last care step (menu): bit 0 shoal too small, 1 harassed, 2 temperature, 3 water, 4 crowded. */
    int stress;
    /** Same species in the tank at the last care step (adults and subadults; menu). */
    int shoalSize;
    /** Flags from the care step (sick, gravid, guarding, stressed); the behaviour adds its own. */
    int careFlags;
    /** A male guarding a cave clutch or a foam nest (set by the tank's breeding step). */
    boolean guarding;
    /** M29 part b: puffers: days since the last snail or hard food (the teeth grow; {@code tankmates.behaviour.pufferTeethDays}). */
    double teethDays;

    // tank state (server, transient)
    @Nullable
    TankWaterVolume tankWater;
    final TankmateBehaviour behaviour = new TankmateBehaviour(this);
    @Nullable
    Vec3 foodTarget;
    long foodUntil;
    @Nullable
    Entity fleeFrom;
    long fleeUntil;
    /** Where a guarding male (cave, foam nest) or a female about to spawn stays. */
    @Nullable
    Vec3 holdAt;
    long holdUntil;
    double pendingDamage;
    @Nullable
    Entity pendingAttacker;

    // client cache
    private String lookVariety = "wild";
    private boolean lookFemale;
    private LifeStage lookStage = LifeStage.ADULT;
    /** M21.6: the guppy or endler genome the server sends while features.tankmates.livebearerGenetics is on (null: the old varieties). */
    @Nullable
    private org.overengineer.bettacraft.genetics.livebearer.LivebearerGenome lookLb;

    public TankmateEntity(EntityType<? extends TankmateEntity> type, Level level) {
        super(type, level);
        TankmateSpecies s = TankmateSpecies.of(type);
        this.species = s == null ? TankmateSpecies.NEON_TETRA : s;
        this.genes = TankmateGenes.wild(species);
        this.lookVariety = species.variety(0);
        // M30: big animals swim wide curves and turn slowly
        this.moveControl = species.isLarge() ? new LargeMoveControl(this) : new TankmateMoveControl(this);
    }

    public static AttributeSupplier.Builder createAttributes(TankmateSpecies s) {
        double speed = switch (s.model()) {
            case TETRA, RASBORA -> 0.75;
            case LIVEBEARER, PLATY, SWORDTAIL -> 0.65;
            case RAINBOW -> 0.7; // M29 part c
            case CORY -> 0.5;
            case PLECO -> 0.35;
            case OTO -> 0.4;
            case KUHLI -> 0.45;
            case LOACH -> 0.6;
            case GOURAMI -> 0.45;
            case CLOWN -> 0.55; // M20
            case TANG -> 0.7;
            case GOBY -> 0.4;
            case DAMSEL -> 0.7;
            case SEAHORSE -> 0.22; // M21.8: slow, upright swimmers
            case CICHLID, APISTO -> 0.5; // M29
            case ANGEL -> 0.45;
            case DISCUS -> 0.4;
            case PUFFER -> 0.4; // M29 part b: puffers hover and paddle with their fins
            case BARB -> 0.75;
            case GARRA -> 0.55;
            case PANGASIUS, REDTAIL, WELS, ARAPAIMA, STINGRAY, BAMBOO_SHARK, REEF_SHARK, EAGLE_RAY, COWNOSE_RAY, MORAY, KOI -> s.large().speed(); // M30, M71 the koi
            case GOLDFISH -> 0.55; // M71 part b
            case STICKLEBACK -> 0.65;
        };
        if (s.isLarge()) speed = s.large().speed();
        double hp = s.isLarge() ? 10.0 + 10.0 * s.large().lengthM() : s.length() >= 0.6 ? 6.0 : s.length() >= 0.35 ? 4.0 : 3.0;
        return Mob.createMobAttributes().add(Attributes.MAX_HEALTH, hp).add(Attributes.MOVEMENT_SPEED, speed);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(DATA_LOOK, "");
        builder.define(DATA_FLAGS, (byte) 0);
    }

    @Override
    protected void registerGoals() {
        // no vanilla goals: the behaviour knows the tank (TankmateBehaviour, run in customServerAiStep)
    }

    // ------------------------------------------------------------------ data

    public TankmateSpecies species() {
        return species;
    }

    @Override
    public SpawnGroupData finalizeSpawn(ServerLevelAccessor level, DifficultyInstance difficulty, EntitySpawnReason spawnType,
                                        @Nullable SpawnGroupData groupData) {
        if (spawnType != EntitySpawnReason.BUCKET) {
            female = random.nextBoolean();
            // M22.3: wild ones (natural spawns): rarely a bred colour openly; they despawn far from players like vanilla fish
            wild = spawnType == EntitySpawnReason.NATURAL || spawnType == EntitySpawnReason.CHUNK_GENERATION;
            genes = wild ? org.overengineer.bettacraft.world.Wildlife.tankmate(species, random::nextLong) : TankmateGenes.wild(species, 0.08, random::nextLong);
            // spawn eggs and commands: a random bred variety now and then
            if (spawnType == EntitySpawnReason.SPAWN_ITEM_USE || spawnType == EntitySpawnReason.COMMAND) {
                if (TankmateGenes.livebearer(species) && Features.enabled(Feature.LIVEBEARER_GENETICS)) {
                    // M21.6: a named strain of the species now and then
                    if (random.nextInt(3) == 0) {
                        var strains = org.overengineer.bettacraft.genetics.livebearer.LivebearerStrain.of(species == org.overengineer.bettacraft.tankmates.TankmateSpecies.ENDLER_GUPPY);
                        genes = TankmateGenes.strain(species, strains.get(random.nextInt(strains.size())));
                    }
                } else if (species.varieties().size() > 1 && random.nextInt(3) == 0 && species.randomBred(random::nextLong) instanceof String bred) {
                    genes = TankmateGenes.pure(species, bred); // M48
                }
            }
            syncLook();
        }
        return super.finalizeSpawn(level, difficulty, spawnType, groupData);
    }

    /** Sets everything that makes up this fish (offspring, tests, catches). */
    public void setup(TankmateGenes genes, boolean female, LifeStage stage, int generation) {
        this.genes = genes;
        this.female = female;
        this.stage = stage.isEntity() ? stage : LifeStage.FRY;
        this.stageDays = 0;
        this.generation = generation;
        syncLook();
        refreshDimensions();
    }

    public TankmateGenes genes() {
        return genes;
    }

    /** M22.3: the hidden genes were analysed with the magnifier. */
    private boolean analysed;
    /** M22.3: spawned wild in the world (despawns far from players like vanilla fish). */
    private boolean wild;

    public boolean analysed() {
        return analysed;
    }

    public void setAnalysed(boolean analysed) {
        this.analysed = analysed;
    }

    public boolean isWild() {
        return wild;
    }

    public String variety() {
        return level().isClientSide() ? lookVariety : genes.phenotype(species);
    }

    public boolean isFemale() {
        return level().isClientSide() ? lookFemale : female;
    }

    /**
     * M21.6: the guppy or endler genome that decides the look (client: as sent by the server), or null when the species
     * has none or features.tankmates.livebearerGenetics is off (then the old fixed varieties show).
     */
    @Nullable
    public org.overengineer.bettacraft.genetics.livebearer.LivebearerGenome livebearerGenome() {
        if (level().isClientSide()) return lookLb;
        return Features.enabled(Feature.LIVEBEARER_GENETICS) ? genes.lb() : null;
    }

    /** M21.6: what a guppy or endler shows (null: no genome, see {@link #livebearerGenome()}). */
    @Nullable
    public org.overengineer.bettacraft.genetics.livebearer.LbPhenotype livebearerPhenotype() {
        var g = livebearerGenome();
        return g == null ? null : g.express(isFemale());
    }

    public LifeStage lifeStage() {
        LifeStage s = level() != null && level().isClientSide() ? lookStage : stage;
        return s == null ? LifeStage.ADULT : s;
    }

    public boolean isAdult() {
        return lifeStage() == LifeStage.ADULT;
    }

    @Override
    public boolean isBaby() {
        return !isAdult();
    }

    @Override
    public float getAgeScale() {
        return lifeStage().scale();
    }

    public int generation() {
        return generation;
    }

    public BettaHealth health() {
        return health;
    }

    public BettaBreeding breeding() {
        return breeding;
    }

    public double stageProgress() {
        double d = stageDuration(stage);
        return Double.isInfinite(d) || d <= 0 ? 1.0 : Mth.clamp(stageDays / d, 0, 1);
    }

    /** Duration of a life stage of this species (the bettas' stages times the species' growth). */
    public double stageDuration(LifeStage s) {
        return s.days() * species.growth();
    }

    public boolean isGravid() {
        return level().isClientSide() ? (entityData.get(DATA_FLAGS) & FLAG_GRAVID) != 0 : gravidDays >= 0;
    }

    public double gravidDays() {
        return gravidDays;
    }

    @Nullable
    public TankmateGenes gravidFather() {
        return gravidFather;
    }

    public void setGravid(double days, @Nullable TankmateGenes father) {
        this.gravidDays = days;
        this.gravidFather = father;
    }

    public int stressBits() {
        return stress;
    }

    public int shoalSize() {
        return shoalSize;
    }

    public boolean flag(int f) {
        return (entityData.get(DATA_FLAGS) & f) != 0;
    }

    public boolean isSick() {
        return level().isClientSide() ? flag(FLAG_SICK) : health.isSick();
    }

    /** Set by the tank step: size of the shoal (same species, juveniles and older) and whether it is too small. */
    public void setShoal(int n, boolean tooSmall) {
        this.shoalSize = n;
        stress = tooSmall ? stress | TankmateCare.STRESS_SHOAL : stress & ~TankmateCare.STRESS_SHOAL;
    }

    /** M29 part b: fin nippers go for it. */
    public void setNipped(boolean nipped) {
        stress = nipped ? stress | TankmateCare.STRESS_NIPPED : stress & ~TankmateCare.STRESS_NIPPED;
    }

    public void setChased(boolean chased) {
        stress = chased ? stress | TankmateCare.STRESS_CHASED : stress & ~TankmateCare.STRESS_CHASED;
    }

    /** The spawning cave of a pleco male (set by the tank step), or null. */
    @Nullable
    public Vec3 cave() {
        return cave;
    }

    public void setCave(@Nullable Vec3 cave, Vec3 dir) {
        this.cave = cave;
        this.caveDir = dir;
    }

    /** Out of the mouth of the cave (a pleco in it looks out). */
    public Vec3 caveDir() {
        return caveDir;
    }

    @Nullable
    private Vec3 cave;
    private Vec3 caveDir = Vec3.ZERO;

    /** M29 part b: days since a puffer last cracked a snail or hard food. */
    public double teethDays() {
        return teethDays;
    }

    /** M29 part b: a snail or hard food wears the teeth of a puffer down. */
    public void wearTeeth() {
        this.teethDays = 0;
    }

    public void setTeethDaysForTest(double days) {
        this.teethDays = days;
    }

    public boolean isGuarding() {
        return level().isClientSide() ? flag(FLAG_GUARD) : guarding;
    }

    public void setGuarding(boolean g) {
        this.guarding = g;
    }

    /** Distance the centre keeps from the glass: half the body (rendered length) or the hitbox, plus the glass. */
    public double sideMargin() {
        // M21.8: a seahorse stands upright (its length is its height; the snout and the curled tail reach a little forward)
        // M67.5: half the length as drawn (the model is snout to tail tip, with the sex and hybrid scale of the renderer): with
        // 0.4 of the species length a fish that turned towards the glass put its snout through it (a female livebearer, 1.2
        // times as long, by a third of its body)
        double drawn = species.length() * lifeStage().scale() * TankmateExtents.sexScale(species, isFemale()) * TankmateExtents.hybridScale(this);
        double half = Math.max(getBbWidth() * 0.5, Math.min(0.45, drawn * (species.seahorse() ? 0.2 : 0.5)));
        // M30: a big animal keeps half its body length from the glass (it turns in wide curves, the head must not poke out)
        if (species.isLarge()) half = Math.max(getBbWidth() * 0.5, drawn * 0.5);
        return half + 1.0 / 16 + 0.005;
    }

    /** Smoke scenes: shows a pose (resting, on the glass) while the fish is frozen (its behaviour does not run then). */
    public void setPoseForSmoke(int behaviourFlags) {
        behaviour.behaviourFlags = behaviourFlags;
        setFlags(careFlags | behaviourFlags);
    }

    /** M21.5 GameTests: swim to the glass now (false if there is no free spot). */
    public boolean swimToGlassForTest() {
        return behaviour.glassNow();
    }

    /** M52 GameTests: swim to this spot on the glass of wall {@code face} (0 north, 1 south, 2 west, 3 east); false before it knows its tank. */
    public boolean swimToGlassForTest(Vec3 spot, int face) {
        return behaviour.glassAt(spot, face);
    }

    /** M21.8: a seahorse that holds on to a hitching post (server). */
    public boolean isHitched() {
        return behaviour.hitched && behaviour.hitchPost != null;
    }

    /** M21.8: the hitching post a seahorse holds on to or swims to (server; null if none). */
    @Nullable
    public Vec3 hitchPost() {
        return behaviour.hitchPost;
    }

    /** M21.8 GameTests and smoke scenes: swim to the nearest hitching post now (false if the tank has none). */
    public boolean hitchNowForTest() {
        return behaviour.hitchNow();
    }

    /** M21.5 GameTests: the behaviour target (null if none). */
    @Nullable
    public Vec3 behaviourTarget() {
        return behaviour.target;
    }

    /** M62 GameTests: the leader of its school outside a tank (itself when it leads or swims alone; null: not shoaling or the switch off). */
    @Nullable
    public TankmateEntity wildSchoolLeader() {
        return behaviour.wildLeaderNow();
    }

    /** Behaviour tests and smoke scenes: stop and stay where it is. */
    public void freezeBehaviour() {
        behaviour.freeze();
    }

    public boolean isInTank() {
        return tankWater != null;
    }

    @Nullable
    public TankWaterVolume tankWater() {
        return tankWater;
    }

    public void setFoodTarget(Vec3 spot, long until) {
        this.foodTarget = spot;
        this.foodUntil = until;
    }

    /** M81 GameTests: until when it swims to food or to a begging spot. */
    public long foodUntilForTest() {
        return foodUntil;
    }

    public void flee(Entity from, long until) {
        this.fleeFrom = from;
        this.fleeUntil = until;
    }

    public void holdAt(Vec3 spot, long until) {
        this.holdAt = spot;
        this.holdUntil = until;
    }

    @Nullable
    public Vec3 holdSpot() {
        return holdAt != null && level().getGameTime() < holdUntil ? holdAt : null;
    }

    /** Damage from a chase or a fight, in whole points (fractions add up, like the bettas). */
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

    /** Moves to the next life stage (server). */
    void setStage(LifeStage s) {
        this.stage = s;
        this.stageDays = 0;
        syncLook();
        refreshDimensions();
    }

    void syncLook() {
        CompoundTag look = new CompoundTag();
        look.putString("variety", genes.phenotype(species));
        look.putBoolean("female", female);
        look.putString("stage", stage.id());
        if (genes.lb() != null && Features.enabled(Feature.LIVEBEARER_GENETICS)) look.put("lb", genes.lb().save());
        entityData.set(DATA_LOOK, NbtCompat.syncTag(look));
    }

    void setFlags(int flags) {
        byte b = (byte) flags;
        if (entityData.get(DATA_FLAGS) != b) entityData.set(DATA_FLAGS, b);
    }

    @Override
    public void onSyncedDataUpdated(EntityDataAccessor<?> key) {
        super.onSyncedDataUpdated(key);
        if (DATA_LOOK.equals(key)) {
            CompoundTag look = NbtCompat.unsyncTag(entityData.get(DATA_LOOK));
            lookVariety = NbtCompat.has(look, "variety", Tag.TAG_STRING) ? look.getStringOr("variety", "") : species.variety(0);
            lookFemale = look.getBooleanOr("female", false);
            lookStage = NbtCompat.has(look, "stage", Tag.TAG_STRING) ? LifeStage.byId(look.getStringOr("stage", "")) : LifeStage.ADULT;
            lookLb = NbtCompat.has(look, "lb", Tag.TAG_COMPOUND)
                    ? org.overengineer.bettacraft.genetics.livebearer.LivebearerGenome.load(look.getCompoundOrEmpty("lb"), species == org.overengineer.bettacraft.tankmates.TankmateSpecies.ENDLER_GUPPY)
                    : null;
            refreshDimensions();
        }
    }

    @Override
    public float getPickRadius() {
        return switch (lifeStage()) {
            case FRY, EGG, LARVA -> 0.15F;
            case JUVENILE -> 0.08F;
            default -> species.length() < 0.25 ? 0.06F : 0.0F;
        };
    }

    // ------------------------------------------------------------------ save / bucket

    public CompoundTag saveTankmate() {
        CompoundTag t = new CompoundTag();
        t.putString("species", species.id());
        t.put("genes", genes.save());
        t.putBoolean("female", female);
        t.putString("stage", stage.id());
        t.putDouble("stage_days", stageDays);
        t.putInt("gen", generation);
        t.put("health", health.save());
        t.put("breeding", breeding.save());
        t.putDouble("gravid", gravidDays);
        if (gravidFather != null) t.put("gravid_father", gravidFather.save());
        if (teethDays > 0) t.putDouble("teeth", teethDays); // M29 part b
        org.overengineer.bettacraft.genetics.GeneVisibility.write(t, analysed); // M22.3
        return t;
    }

    public void loadTankmate(CompoundTag t) {
        genes = TankmateGenes.load(t.getCompoundOrEmpty("genes"), species);
        female = t.getBooleanOr("female", false);
        LifeStage s = NbtCompat.has(t, "stage", Tag.TAG_STRING) ? LifeStage.byId(t.getStringOr("stage", "")) : LifeStage.ADULT;
        stage = s.isEntity() ? s : LifeStage.FRY;
        double sd = t.getDoubleOr("stage_days", 0d);
        stageDays = Double.isFinite(sd) ? Math.max(0, sd) : 0;
        generation = t.getIntOr("gen", 0);
        health = BettaHealth.load(t.getCompoundOrEmpty("health"));
        breeding = BettaBreeding.load(t.getCompoundOrEmpty("breeding"));
        gravidDays = NbtCompat.has(t, "gravid", NbtCompat.ANY_NUMERIC) ? t.getDoubleOr("gravid", 0d) : -1;
        if (!Double.isFinite(gravidDays)) gravidDays = -1;
        gravidFather = NbtCompat.has(t, "gravid_father", Tag.TAG_COMPOUND) ? TankmateGenes.load(t.getCompoundOrEmpty("gravid_father"), species) : null;
        if (gravidDays >= 0 && gravidFather == null) gravidFather = TankmateGenes.wild(species);
        double teeth = t.getDoubleOr("teeth", 0d);
        teethDays = Double.isFinite(teeth) ? Math.max(0, teeth) : 0;
        analysed = org.overengineer.bettacraft.genetics.GeneVisibility.analysed(t); // M22.3: older worlds: analysed
        syncLook();
        refreshDimensions();
    }

    @Override
    public void addAdditionalSaveData(ValueOutput output) {
        CompoundTag tag = new CompoundTag();
        super.addAdditionalSaveData(output);
        tag.put(KEY, saveTankmate());
        tag.putLong("last_sim", lastSimTime);
        if (wild) tag.putBoolean("wild", true); // M22.3
        NbtCompat.write(output, tag);
    }

    @Override
    public void readAdditionalSaveData(ValueInput input) {
        CompoundTag tag = NbtCompat.read(input);

        super.readAdditionalSaveData(input);
        if (NbtCompat.has(tag, KEY, Tag.TAG_COMPOUND)) loadTankmate(tag.getCompoundOrEmpty(KEY));
        lastSimTime = tag.contains("last_sim") ? tag.getLongOr("last_sim", 0L) : -1;
        simStarted = false;
        wild = tag.getBooleanOr("wild", false);
    }

    @Override
    public void saveToBucketTag(ItemStack stack) {
        Bucketable.saveDefaultDataToBucketTag(this, stack);
        CompoundTag d = saveTankmate();
        CustomData.update(DataComponents.BUCKET_ENTITY_DATA, stack, t -> t.put(KEY, d));
    }

    @Override
    public void loadFromBucketTag(CompoundTag tag) {
        Bucketable.loadDefaultDataFromBucketTag(this, tag);
        wild = false; // M22.3: caught once, it stays
        if (NbtCompat.has(tag, KEY, Tag.TAG_COMPOUND)) loadTankmate(tag.getCompoundOrEmpty(KEY));
        lastSimTime = level().getGameTime(); // time in a bucket or bag stands still
    }

    @Override
    public ItemStack getBucketItemStack() {
        var bucket = ModItems.TANKMATE_BUCKETS.get(species);
        return bucket == null ? new ItemStack(ModItems.FISH_BAG.get()) : new ItemStack(bucket.get());
    }

    // ------------------------------------------------------------------ ticking

    /** M21.5: the smoothed swimming pose on the client (pitch, tail beat, body yaw, the turn onto the glass). */
    public final org.overengineer.bettacraft.entity.SwimPose swimPose = new org.overengineer.bettacraft.entity.SwimPose();

    @Override
    public void tick() {
        super.tick();
        if (level() instanceof ServerLevel server && isAlive()) TankmateCare.serverTick(server, this);
        if (level().isClientSide()) {
            behaviourLook();
            tickSwimPose(swimPose);
            if (Features.enabled(Feature.SMOOTH_SWIMMING)) {
                yBodyRot = swimPose.yaw();
                yHeadRot = yBodyRot;
            }
        }
    }

    /** M81 (client): how pale it is at night (0..1) and how far a puffer is blown up (0..1), with the values of the last tick. */
    public float nightPale, nightPaleO, puff, puffO;
    private boolean darkNow;
    private int puffTicks;

    /** M81 (client): the night colours and the blown-up puffer ease in and out ({@link org.overengineer.bettacraft.entity.FishBehaviour}). */
    private void behaviourLook() {
        nightPaleO = nightPale;
        puffO = puff;
        boolean on = org.overengineer.bettacraft.entity.FishBehaviour.on();
        if ((tickCount + getId()) % 10 == 0) {
            darkNow = on && org.overengineer.bettacraft.entity.FishBehaviour.pales(species) && org.overengineer.bettacraft.entity.FishBehaviour.dark(level(), blockPosition());
        }
        nightPale = Mth.approach(nightPale, darkNow ? 1F : 0F, 0.01F);
        if (species.puffer() && on && hurtTime > 0) puffTicks = 70;
        if (puffTicks > 0) puffTicks--;
        puff = Mth.approach(puff, puffTicks > 0 ? 1F : 0F, puffTicks > 0 ? 0.2F : 0.04F);
    }

    /** One client tick of a swimming pose of this fish (M72: also run on the server by the GameTests that measure the beat). */
    public void tickSwimPose(org.overengineer.bettacraft.entity.SwimPose pose) {
        boolean eel = species.model() == TankmateSpecies.Model.KUHLI;
        if (species.seahorse()) {
            // M21.8: upright, never pitched; the small dorsal fin flutters fast all the time
            pose.tick(this, 0.9F, 0.6F, 0F, false);
        } else {
            // an eel-like kuhli loach undulates slowly; the other fish beat faster the faster they swim
            // M72: a big fish beats slower and no faster than its speed needs
            pose.tick(this, eel ? 0.16F : 0.45F, eel ? 0.32F : 1.1F, eel ? 12F : 35F, flag(FLAG_GLASS) && isInWater(),
                    Features.enabled(Feature.SMOOTH_SWIMMING) ? (float) (species.length() * getAgeScale()) : 0F);
        }
    }

    /** M70 (F3): no player within {@link FishAiThrottle#RANGE} blocks at the last look (every second, on the fish's own slot). */
    private boolean farFromPlayers;

    /** M70 (F3): whether this fish decides and searches paths only on its slot every {@link FishAiThrottle#PERIOD} ticks now. */
    boolean aiThrottled() {
        return (farFromPlayers || FishAiThrottle.everyFishFar()) && level() instanceof ServerLevel server && FishAiThrottle.active(server);
    }

    @Override
    protected void customServerAiStep(ServerLevel serverLevel) {
        super.customServerAiStep(serverLevel);
        if (Math.floorMod(tickCount + getId(), FishAiThrottle.CHECK_TICKS) == 0 || tickCount <= 1) {
            farFromPlayers = !level().hasNearbyAlivePlayer(getX(), getY(), getZ(), FishAiThrottle.RANGE);
        }
        behaviour.tick();
    }

    @Override
    public void aiStep() {
        super.aiStep();
        if (tankWater != null && !tankWater.near(position())) tankWater = null; // M50: moved by another mod, the care finds the tank again
        TankWaterVolume w = tankWater;
        if (w != null && !level().isClientSide() && isInWater()) {
            // keep the whole fish inside the water of the tank (not in the glass, not above the surface); 1.33.3: the
            // top of the rendered model (the tall dorsal fin of an angelfish), not 0.8 of the hitbox, stays below the
            // surface, and a fish above that line goes back at once (halfway let it bob up through the surface)
            Vec3 p = position();
            Vec3 c = w.clamp(p, sideMargin(), 1.0 / 16 + 0.005, TankmateExtents.surfaceMargin(this));
            if (c.x != p.x || c.y != p.y || c.z != p.z) {
                setPos(p.x + (c.x - p.x) * 0.5, c.y < p.y ? c.y : p.y + (c.y - p.y) * 0.5, p.z + (c.z - p.z) * 0.5);
                Vec3 dm = getDeltaMovement();
                setDeltaMovement((c.x - p.x) * dm.x < 0 ? 0 : dm.x, (c.y - p.y) * dm.y < 0 ? 0 : dm.y, (c.z - p.z) * dm.z < 0 ? 0 : dm.z);
            }
        }
    }

    @Override
    public void die(DamageSource source) {
        if (level() instanceof ServerLevel server && !isRemoved() && !dead) TankmateCare.onDeath(server, this, source);
        super.die(source);
    }

    @Override
    protected boolean shouldDropLoot(ServerLevel serverLevel) {
        return tankWater == null && super.shouldDropLoot(serverLevel);
    }

    @Override
    public boolean shouldDropExperience() {
        return tankWater == null && super.shouldDropExperience();
    }

    @Override
    public boolean removeWhenFarAway(double distance) {
        // M22.3: only wild ones that nobody caught, named or put into a tank
        return wild && !fromBucket() && !hasCustomName() && !org.overengineer.bettacraft.tank.TankInhabitants.hasTankRef(this);
    }

    /**
     * M30: a big animal does not go into a bucket (vanilla water buckets, Bucketable pick-up): it needs the large net and the
     * transport tub.
     */
    @Override
    protected net.minecraft.world.InteractionResult mobInteract(net.minecraft.world.entity.player.Player player, net.minecraft.world.InteractionHand hand) {
        if (species.isLarge() && player.getItemInHand(hand).is(net.minecraft.world.item.Items.WATER_BUCKET)) {
            if (!level().isClientSide()) player.sendOverlayMessage(net.minecraft.network.chat.Component.translatable("message.bettacraft.big.no_bucket", getDisplayName()));
            return net.minecraft.world.InteractionResult.SUCCESS;
        }
        return super.mobInteract(player, hand);
    }

    @Override
    protected boolean canRandomSwim() {
        return false;
    }

    // ------------------------------------------------------------------ sounds

    @Override
    protected SoundEvent getFlopSound() {
        return SoundEvents.TROPICAL_FISH_FLOP;
    }

    @Override
    protected SoundEvent getDeathSound() {
        return SoundEvents.TROPICAL_FISH_DEATH;
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return SoundEvents.TROPICAL_FISH_HURT;
    }

    @Override
    protected SoundEvent getAmbientSound() {
        // M81 part a: an adult male sparkling gourami croaks now and then (in the water; out of it it only flops)
        if (species().croaks() && !isFemale() && isInWater() && lifeStage().ordinal() >= LifeStage.SUBADULT.ordinal())
            return org.overengineer.bettacraft.registry.ModSounds.pick(org.overengineer.bettacraft.registry.ModSounds.GOURAMI_CROAK, org.overengineer.bettacraft.registry.ModSounds.GOURAMI_CROAK_VANILLA);
        return SoundEvents.TROPICAL_FISH_AMBIENT;
    }

    /** M81 part a: the croaking gourami calls about every half minute (the other fish keep the vanilla interval). */
    @Override
    public int getAmbientSoundInterval() {
        return species().croaks() ? 500 : super.getAmbientSoundInterval();
    }

    /** M79.6: drawn at least {@code render.smallAnimalRenderDistance} blocks away, however tiny the hitbox ({@link org.overengineer.bettacraft.entity.RenderReach}). */
    @Override
    public boolean shouldRenderAtSqrDistance(double distSq) {
        return org.overengineer.bettacraft.entity.RenderReach.shouldRender(this, distSq);
    }
}
