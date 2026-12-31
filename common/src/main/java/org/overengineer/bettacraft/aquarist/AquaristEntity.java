package org.overengineer.bettacraft.aquarist;

import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.level.storage.ValueInput;
import org.overengineer.bettacraft.util.Perms;
import org.overengineer.bettacraft.util.NbtCompat;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import javax.annotation.Nullable;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.LongTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.AvoidEntityGoal;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.util.DefaultRandomPos;
import net.minecraft.world.entity.ai.village.poi.PoiTypes;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.phys.Vec3;
import org.overengineer.bettacraft.platform.fluid.FluidStack;
import org.overengineer.bettacraft.platform.fluid.IFluidHandler;
import org.overengineer.bettacraft.platform.item.IItemHandler;
import org.overengineer.bettacraft.platform.item.ItemHandlerHelper;
import org.overengineer.bettacraft.platform.item.ItemStackHandler;
import org.overengineer.bettacraft.config.Feature;
import org.overengineer.bettacraft.config.Features;
import org.overengineer.bettacraft.config.ServerConfig;
import org.overengineer.bettacraft.plumbing.WaterSources;
import org.overengineer.bettacraft.registry.ModBlocks;
import org.overengineer.bettacraft.registry.ModItems;
import org.overengineer.bettacraft.registry.ModTags;
import org.overengineer.bettacraft.tank.TankBlockEntity;
import org.overengineer.bettacraft.tank.TankData;
import org.overengineer.bettacraft.tank.WaterValues;
import org.overengineer.bettacraft.villager.ModVillagers;

/**
 * M51 (question E1): the hired aquarist, a person of his own (not a villager): a human model with procedural work clothes
 * ({@code tools/assetgen/hired_aquarist.py}), a first name (a name tag renames him, only for his employer). He cannot be
 * hurt (only {@code /kill} and the void remove him), runs away from monsters, cannot be pushed, leashed, ridden or
 * caught, and only his employer (or an operator) can use his menu.
 * <p>
 * Life: he comes to a player and offers his work ({@link Phase#OFFERING}, {@link AquaristArrival}); hired
 * ({@link Phase#HIRED}) he takes a free bed and a free breeding basin (the POI tickets, so villagers leave them alone)
 * within {@code hiredAquarist.homeRadius}, sleeps at night, takes his wage each morning from the chests at the basin and
 * works by day ({@link AquaristWork}); refused, dismissed or unpaid he leaves ({@link Phase#LEAVING}) after putting back
 * whatever he carries.
 */
public class AquaristEntity extends PathfinderMob {
    public enum Phase { OFFERING, HIRED, LEAVING }

    public static final int VARIANTS = 4;
    public static final int BAG_SLOTS = 18;
    static final String[] NAMES = AquaristWords.NAMES;

    private static final EntityDataAccessor<Byte> DATA_PHASE = SynchedEntityData.defineId(AquaristEntity.class, EntityDataSerializers.BYTE);
    private static final EntityDataAccessor<Integer> DATA_VARIANT = SynchedEntityData.defineId(AquaristEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<String> DATA_EMPLOYER = SynchedEntityData.defineId(AquaristEntity.class, EntityDataSerializers.STRING);
    private static final EntityDataAccessor<String> DATA_STATUS = SynchedEntityData.defineId(AquaristEntity.class, EntityDataSerializers.STRING);
    /** M85 (point 8): a woman (she/her) or a man (he/his), as the name says ({@link AquaristWords}). */
    private static final EntityDataAccessor<Boolean> DATA_FEMALE = SynchedEntityData.defineId(AquaristEntity.class, EntityDataSerializers.BOOLEAN);

    @Nullable
    private UUID employer;
    private long offerUntil = Long.MAX_VALUE;
    private boolean offerSaid;
    @Nullable
    private BlockPos workplace, bed;
    private final int[] levels = new int[AquaristTask.ALL.length];
    /** M66: the rearing tanks in the order the young are offered to them, each with the species it takes (empty: all). */
    private final List<RearingTank> rearing = new ArrayList<>();
    /** M66: the tasks switched off per tank (bit = task ordinal); a tank not in the map gets everything. */
    private final Map<UUID, Integer> tankOff = new HashMap<>();
    /** M66: the chest of his wage and his food, assigned in the menu; null: he looks in the blocks around the workplace. */
    @Nullable
    private BlockPos chest;
    private final ItemStackHandler bag = new ItemStackHandler(BAG_SLOTS);
    private int waterMb;
    @Nullable
    private WaterValues waterValues;
    private boolean tapWater;
    @Nullable
    private UUID waterFor;
    private final List<ItemStack> carried = new ArrayList<>();
    /** M84 (F3): the empty bags and buckets the carried young are in (they come back when the young are let out). */
    private final List<ItemStack> usedContainers = new ArrayList<>();
    /** M84 (F2): when he last looked whether a food round is due. */
    private long lastFoodRound = Long.MIN_VALUE / 2;
    /** M84.1 (F4): the assigned chest for the plants he trims (null: his normal chest). */
    @Nullable private BlockPos plantChest;
    /** M84.1 (F6): how many of each food his tanks need he keeps in his chests. */
    private int foodStock = AquaristCook.STOCK_DEFAULT;
    /** M84.1 (F11): his own furnace loads: the furnace and the result he waits for. */
    private final Map<BlockPos, ItemStack> furnaceLoads = new HashMap<>();
    /** M84.1: what his food making lacks at the moment (keys of {@link AquaristCook#missingText}); not saved. */
    private List<String> foodMissing = List.of();
    /** M84.1: the food round under way (fetch, fill, bench, furnaces); not saved: after a reload the round goes on without it. */
    @Nullable private AquaristFood.Need foodRound;
    @Nullable
    private UUID carriedFrom;
    /** M66: the rearing tank the carried young are on their way to (null: the first). */
    @Nullable
    private UUID carriedTo;
    private long lastWageDay = Long.MIN_VALUE;
    private int unpaidDays, homelessDays;
    /** M69: a hired friend waits for a home next to the one who recommended him until this day time (no homeless days). */
    private long graceUntil = Long.MIN_VALUE;
    private long leaveAt = -1;
    /** Warnings reported per tank (until they clear). */
    private final Map<UUID, Set<String>> reported = new HashMap<>();
    /** Complaints said (key, game time), at most one of a kind per in-game day. */
    private final Map<String, Long> complained = new HashMap<>();
    /** M85 (point 10): the problems of the day for his next report (by throttle key, in the order they came). */
    private final Map<String, Report> report = new java.util.LinkedHashMap<>();
    /** M85 (point 10): what the last report said (its groups), for the mode CHANGES. */
    private Set<String> lastReport = Set.of();
    /** M85 (point 10): the day a missing way was said last (at most once a day in total). */
    private long pathSaidDay = Long.MIN_VALUE;
    /** M85 (point 10): reports said (GameTests). */
    public int reportsSaid;
    /** M69.5: when a warning ("tank|warning") was first seen while not yet said (the clock of a problem the team solves). */
    private final Map<String, Long> warnSeen = new HashMap<>();
    /** M69.5: when a warning ("tank|warning") was last said (said again at most once a day). */
    private final Map<String, Long> warnSaid = new HashMap<>();
    /** M69.5: the last {@link #WARNINGS_SAID_KEPT} warnings he said, "tank|warning" (GameTests). */
    public final List<String> warningsSaid = new ArrayList<>();
    /** M76.7 (U12): how many of the said warnings {@link #warningsSaid} keeps (it grew for as long as he lived). */
    public static final int WARNINGS_SAID_KEPT = 64;
    /** M69.5: what he said last and how often he spoke since he was created (GameTests). */
    @Nullable
    public Component lastSaid;
    public int said;
    // transient
    private final ArrayDeque<AquaristWork.Job> jobs = new ArrayDeque<>();
    @Nullable
    private AquaristWork.Job current;
    private int jobTicks, travelTicks;
    /** M76 (N8): the travel tick from which he may look for a way again after a search that found none (or none to the end). */
    private int pathRetryAt;
    /** M76: the ticks he waits after such a search (the search ran every tick until he gave up). */
    public static final int PATH_RETRY_TICKS = 30;
    /** M80.3: standstills on a found way after which he gives up the job (and says so). */
    public static final int MAX_STANDSTILLS = 3;
    private int standstills;
    /** M76: the path searches he made (the GameTest counts them). */
    public int pathSearches;
    /** M80.3: the places he stands at for the current job (null: not looked for yet), his position at the last look for a standstill. */
    @Nullable
    private Set<BlockPos> spots;
    @Nullable
    private Vec3 lastMovePos;
    private int lastMoveTick;
    /** M80.3: the ticks without moving after which he looks for the way again (standstill, F0.4). */
    public static final int STANDSTILL_TICKS = 40;
    /** M80.3: how long a place he found no way to is left out of his rounds (then he tries again). */
    public static final long UNREACHABLE_PAUSE = 1200L;
    /** M80.3: places he found no way to: key (a tank id, "workplace", "chest", "water") -> game time until he tries again. */
    private final Map<String, Long> unreachable = new HashMap<>();
    /** M80.3: the doors he opens and closes on his way. */
    public final AquaristDoors doors = new AquaristDoors();
    /** M80.3: the last search of his way (the diagnosis, GameTests). */
    @Nullable
    public AquaristPaths.Result lastPath;
    private long nextPlan;
    private final Map<UUID, Long> warnLooks = new HashMap<>();
    /** GameTests and the client smoke: works around the clock (no sleep, no time windows). */
    public boolean alwaysDay;
    /** Jobs done since he was created (GameTests). */
    public int jobsDone;

    public AquaristEntity(EntityType<? extends AquaristEntity> type, Level level) {
        super(type, level);
        for (AquaristTask t : AquaristTask.ALL) levels[t.ordinal()] = t.defaultLevel();
        setPersistenceRequired();
        setCanPickUpLoot(false);
        for (EquipmentSlot s : EquipmentSlot.values()) setDropChance(s, 0F);
        moveControl = new AquaristMoveControl(this); // M80.3: climbs ladders
    }

    /**
     * M69.5: his paths never lead through a tank (a tank block's collision is only its glass, vanilla counts it as passable).
     * M80.3: his own navigation ({@link AquaristNavigation}, {@link AquaristNodes}): doors, fence gates, ladders.
     */
    @Override
    protected net.minecraft.world.entity.ai.navigation.PathNavigation createNavigation(Level level) {
        return new AquaristNavigation(this, level);
    }

    public static AttributeSupplier.Builder createAttributes() {
        return PathfinderMob.createMobAttributes().add(Attributes.MAX_HEALTH, 20.0).add(Attributes.MOVEMENT_SPEED, 0.5).add(Attributes.FOLLOW_RANGE, 48.0);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder b) {
        super.defineSynchedData(b);
        b.define(DATA_PHASE, (byte) Phase.OFFERING.ordinal());
        b.define(DATA_VARIANT, 0);
        b.define(DATA_EMPLOYER, "");
        b.define(DATA_STATUS, "offering");
        b.define(DATA_FEMALE, false);
    }

    /** M85 (point 8): she (true) or he (false). */
    public boolean female() {
        return entityData.get(DATA_FEMALE);
    }

    public void setFemale(boolean f) {
        entityData.set(DATA_FEMALE, f);
    }

    @Override
    protected void registerGoals() {
        goalSelector.addGoal(0, new FloatGoal(this));
        goalSelector.addGoal(1, new AvoidEntityGoal<>(this, Monster.class, 10.0F, 0.6, 0.75));
        goalSelector.addGoal(2, new OfferGoal());
        goalSelector.addGoal(2, new LeaveGoal());
        goalSelector.addGoal(3, new SleepGoal());
        goalSelector.addGoal(4, new WorkGoal());
        goalSelector.addGoal(5, new HomeGoal());
        goalSelector.addGoal(6, new LookAtPlayerGoal(this, Player.class, 8.0F));
        goalSelector.addGoal(7, new RandomLookAroundGoal(this));
    }

    // ------------------------------------------------------------------ accessors

    public Phase phase() {
        int i = entityData.get(DATA_PHASE);
        return i >= 0 && i < Phase.values().length ? Phase.values()[i] : Phase.OFFERING;
    }

    void setPhase(Phase p) {
        entityData.set(DATA_PHASE, (byte) p.ordinal());
    }

    public int variant() {
        return Math.floorMod(entityData.get(DATA_VARIANT), VARIANTS);
    }

    public void setVariant(int v) {
        entityData.set(DATA_VARIANT, Math.floorMod(v, VARIANTS));
    }

    /** The employer's name (synced; empty while he offers to nobody). */
    public String employerName() {
        return entityData.get(DATA_EMPLOYER);
    }

    /** The status key (synced): offering, working, idle, sleeping, no_workplace, no_bed, unpaid, leaving, off. */
    public String status() {
        return entityData.get(DATA_STATUS);
    }

    @Nullable
    public UUID employer() {
        return employer;
    }

    void setEmployer(@Nullable UUID id, String name) {
        employer = id;
        entityData.set(DATA_EMPLOYER, name == null ? "" : name);
    }

    @Nullable
    public BlockPos workplace() {
        return workplace;
    }

    @Nullable
    public BlockPos bed() {
        return bed;
    }

    public int taskLevel(AquaristTask t) {
        return levels[t.ordinal()];
    }

    public void setTaskLevel(AquaristTask t, int lvl) {
        levels[t.ordinal()] = Math.max(0, Math.min(AquaristTask.MAX_LEVEL, lvl));
    }

    /** M66: a rearing tank with the species it takes (their keys, {@link AquaristWork#speciesKey}); no species: every one. */
    public static final class RearingTank {
        private final UUID tank;
        private final java.util.LinkedHashSet<String> species = new java.util.LinkedHashSet<>();

        RearingTank(UUID tank) {
            this.tank = tank;
        }

        public UUID tank() {
            return tank;
        }

        public Set<String> species() {
            return java.util.Collections.unmodifiableSet(species);
        }

        public boolean takes(String key) {
            return species.isEmpty() || species.contains(key);
        }
    }

    /** M66: every rearing tank he has, in order. */
    public List<RearingTank> rearingTanks() {
        return java.util.Collections.unmodifiableList(rearing);
    }

    /** The first rearing tank (before M66 the only one), or null. */
    @Nullable
    public UUID rearingTank() {
        return rearing.isEmpty() ? null : rearing.get(0).tank;
    }

    /** Makes {@code id} his only rearing tank (null: none). */
    public void setRearingTank(@Nullable UUID id) {
        rearing.clear();
        if (id != null) rearing.add(new RearingTank(id));
    }

    /** M66: adds a rearing tank at the end of the list (false when it is one already). */
    public boolean addRearingTank(UUID id) {
        for (RearingTank r : rearing) if (r.tank.equals(id)) return false;
        rearing.add(new RearingTank(id));
        return true;
    }

    public boolean removeRearingTank(UUID id) {
        return rearing.removeIf(r -> r.tank.equals(id));
    }

    /** M66: the species a rearing tank takes: switches {@code key} on or off (none switched on: every species). */
    public void toggleRearingSpecies(UUID id, String key) {
        for (RearingTank r : rearing) {
            if (!r.tank.equals(id)) continue;
            if (!r.species.remove(key)) r.species.add(key);
        }
    }

    public void clearRearingSpecies(UUID id) {
        for (RearingTank r : rearing) if (r.tank.equals(id)) r.species.clear();
    }

    /** M66: whether he may do {@code task} at the tank {@code id} (everything unless switched off for it in the menu). */
    public boolean mayDo(@Nullable UUID id, AquaristTask task) {
        return id == null || (tankOff.getOrDefault(id, 0) & (1 << task.ordinal())) == 0;
    }

    public void setMayDo(UUID id, AquaristTask task, boolean on) {
        int m = tankOff.getOrDefault(id, 0);
        m = on ? m & ~(1 << task.ordinal()) : m | (1 << task.ordinal());
        if (m == 0) tankOff.remove(id);
        else tankOff.put(id, m);
    }

    /** The bit mask of the tasks switched off at a tank (for the menu). */
    public int tasksOff(UUID id) {
        return tankOff.getOrDefault(id, 0);
    }

    /** M66: forgets the bed without giving back its ticket (the caller did). */
    void clearBed() {
        if (isSleeping()) stopSleeping();
        bed = null;
    }

    /** M66: the assigned chest (null: automatic). */
    @Nullable
    public BlockPos chest() {
        return chest;
    }

    public void setChest(@Nullable BlockPos pos) {
        chest = pos == null ? null : pos.immutable();
    }

    /** M84.1 (F4): the assigned plant chest (null: none). */
    @Nullable
    public BlockPos plantChest() {
        return plantChest;
    }

    public void setPlantChest(@Nullable BlockPos pos) {
        plantChest = pos == null ? null : pos.immutable();
    }

    /** M84.1 (F6): the stock of each food he keeps (4 to 64). */
    public int foodStock() {
        return foodStock;
    }

    public void setFoodStock(int n) {
        foodStock = Math.max(AquaristCook.STOCK_MIN, Math.min(AquaristCook.STOCK_MAX, n));
    }

    public Map<BlockPos, ItemStack> furnaceLoads() {
        return furnaceLoads;
    }

    public List<String> foodMissing() {
        return foodMissing;
    }

    public void setFoodMissing(List<String> m) {
        foodMissing = List.copyOf(m);
    }

    @Nullable
    public AquaristFood.Need foodRound() {
        return foodRound;
    }

    public void setFoodRound(@Nullable AquaristFood.Need n) {
        foodRound = n;
    }

    /**
     * M66: makes the bed at {@code pos} (either half) his: gives back the old bed and takes the new one (its POI ticket).
     * Returns false when it is no bed or not free.
     */
    public boolean assignBed(ServerLevel level, BlockPos pos) {
        var state = level.getBlockState(pos);
        if (!(state.getBlock() instanceof BedBlock)) return false;
        BlockPos head = state.getValue(BedBlock.PART) == net.minecraft.world.level.block.state.properties.BedPart.HEAD ? pos
                : pos.relative(state.getValue(BedBlock.FACING));
        if (head.equals(bed)) return true;
        var poi = level.getPoiManager();
        if (!poi.existsAtPosition(PoiTypes.HOME, head)) return false;
        BlockPos old = bed;
        if (old != null && poi.existsAtPosition(PoiTypes.HOME, old)) poi.release(old);
        BlockPos taken = poi.take(h -> h.is(PoiTypes.HOME), (h, p) -> p.equals(head), head, 1).map(BlockPos::immutable).orElse(null);
        if (taken == null) { // taken by someone else: take the old one back
            if (old != null) poi.take(h -> h.is(PoiTypes.HOME), (h, p) -> p.equals(old), old, 1);
            return false;
        }
        if (isSleeping()) stopSleeping();
        bed = taken;
        return true;
    }

    /**
     * M66: makes the free breeding basin at {@code pos} his workplace: gives back the old basin and takes the new one (its POI
     * ticket). Returns false when it is no basin or somebody else has it.
     */
    public boolean assignBasin(ServerLevel level, BlockPos pos) {
        if (!level.getBlockState(pos).is(ModBlocks.BREEDING_BASIN.get())) return false;
        if (pos.equals(workplace)) return true;
        var poi = level.getPoiManager();
        if (!poi.existsAtPosition(ModVillagers.AQUARIST_POI_KEY, pos)) return false;
        BlockPos old = workplace;
        if (old != null && poi.existsAtPosition(ModVillagers.AQUARIST_POI_KEY, old)) poi.release(old);
        BlockPos taken = poi.take(h -> h.is(ModVillagers.AQUARIST_POI_KEY), (h, p) -> p.equals(pos), pos, 1).map(BlockPos::immutable).orElse(null);
        if (taken == null) { // occupied: take the old one back
            if (old != null) poi.take(h -> h.is(ModVillagers.AQUARIST_POI_KEY), (h, p) -> p.equals(old), old, 1);
            return false;
        }
        workplace = taken;
        AquaristTeam.note(level, this); // M69
        return true;
    }

    /** M66: "auto" for the basin: gives it back and looks for another free one (the old one again when there is none). */
    public void autoBasin(ServerLevel level) {
        BlockPos old = workplace;
        var poi = level.getPoiManager();
        if (old != null && poi.existsAtPosition(ModVillagers.AQUARIST_POI_KEY, old)) poi.release(old);
        workplace = null;
        int r = ServerConfig.getOr(ServerConfig.AQUARIST_HOME_RADIUS, 32);
        takeNearest(poi, h -> h.is(ModVillagers.AQUARIST_POI_KEY), p -> !p.equals(old), blockPosition(), r).ifPresent(p -> workplace = p.immutable());
        if (workplace == null && old != null) poi.take(h -> h.is(ModVillagers.AQUARIST_POI_KEY), (h, p) -> p.equals(old), old, 1).ifPresent(p -> workplace = p.immutable());
        if (level() instanceof ServerLevel sl) AquaristTeam.note(sl, this); // M69
    }

    /**
     * M69: takes the free point of interest of that type nearest to {@code center} (its ticket). Vanilla's take() takes the
     * first one it finds in range, so with several free basins and beds (a team of aquarists) one could take a far one.
     */
    static java.util.Optional<BlockPos> takeNearest(net.minecraft.world.entity.ai.village.poi.PoiManager poi,
                                                    java.util.function.Predicate<net.minecraft.core.Holder<net.minecraft.world.entity.ai.village.poi.PoiType>> type,
                                                    java.util.function.Predicate<BlockPos> where, BlockPos center, int radius) {
        return poi.findClosest(type, where, center, radius, net.minecraft.world.entity.ai.village.poi.PoiManager.Occupancy.HAS_SPACE)
                .flatMap(found -> poi.take(type, (h, p) -> p.equals(found), found, 1));
    }

    public ItemStackHandler bag() {
        return bag;
    }

    public long offerUntil() {
        return offerUntil;
    }

    public void setOfferUntil(long t) {
        offerUntil = t;
    }

    public int unpaidDays() {
        return unpaidDays;
    }

    /** M69: the day time until which a hired friend may wait for a home ({@link AquaristTeam}). */
    public long graceUntil() {
        return graceUntil;
    }

    public void setGraceUntil(long t) {
        graceUntil = t;
    }

    /** M69: a hired friend without a home who still waits for one (he does not work, no homeless day counts). */
    public boolean waitingForHome() {
        return !housed() && level() instanceof ServerLevel l && AquaristTeam.now(l.getServer()) < graceUntil;
    }

    public int homelessDays() {
        return homelessDays;
    }

    @Nullable
    public AquaristWork.Job currentJob() {
        return current;
    }

    public int queuedJobs() {
        return jobs.size() + (current == null ? 0 : 1);
    }

    /** The name in the tank log ("Lena (aquarist)"). */
    public String logName() {
        return getName().getString();
    }

    public boolean hasFood() {
        for (int i = 0; i < bag.getSlots(); i++) if (AquaristWork.isTankFood(bag.getStackInSlot(i))) return true;
        return false;
    }

    public boolean hasCarriedItems() {
        for (int i = 0; i < bag.getSlots(); i++) if (!bag.getStackInSlot(i).isEmpty()) return true;
        return false;
    }

    public int bagFreeSlots() {
        int n = 0;
        for (int i = 0; i < bag.getSlots(); i++) if (bag.getStackInSlot(i).isEmpty()) n++;
        return n;
    }

    /** Into the bag; what does not fit goes into the chests at the workplace, else onto the ground at his feet (never lost). */
    public void putInBag(ServerLevel level, ItemStack s) {
        ItemStack rest = ItemHandlerHelper.insertItemStacked(bag, s.copy(), false);
        if (rest.isEmpty()) return;
        for (IItemHandler h : AquaristWork.chests(level, this)) {
            rest = ItemHandlerHelper.insertItemStacked(h, rest, false);
            if (rest.isEmpty()) return;
        }
        spawnAtLocation((net.minecraft.server.level.ServerLevel) level(), rest);
    }

    // ---- water

    public int waterMb() {
        return waterMb;
    }

    @Nullable
    public WaterValues waterValues() {
        return tapWater ? null : waterValues;
    }

    @Nullable
    public UUID waterFor() {
        return waterFor;
    }

    void setWaterFor(@Nullable UUID id) {
        waterFor = id;
    }

    /** Adds water he took (values null: tap water). */
    void addWater(int mb, @Nullable WaterValues v) {
        if (mb <= 0) return;
        if (waterMb <= 0) {
            waterValues = v;
            tapWater = v == null;
        } else if (!tapWater || v != null) {
            WaterValues a = tapWater ? WaterValues.tap(org.overengineer.bettacraft.tank.WaterValues.FLUID_TEMP) : waterValues;
            waterValues = org.overengineer.bettacraft.plumbing.WaterStore.mix(a, waterMb, v == null ? WaterValues.tap(WaterValues.FLUID_TEMP) : v, mb);
            tapWater = false;
        }
        waterMb += mb;
    }

    void useWater(int mb) {
        waterMb = Math.max(0, waterMb - mb);
        if (waterMb == 0) {
            waterValues = null;
            tapWater = false;
            waterFor = null;
        }
    }

    /** Pours what is left in his can back into the source at the workplace (tap water just goes down the drain). */
    void pourBackWater(ServerLevel level) {
        if (waterMb <= 0) {
            useWater(0);
            return;
        }
        if (!tapWater && workplace != null) {
            FluidStack s = WaterValues.stack(waterMb, waterValues);
            for (IFluidHandler h : WaterSources.handlers(level, workplace)) {
                int n = h.fill(s, IFluidHandler.FluidAction.EXECUTE);
                s.shrink(n);
                if (s.isEmpty()) break;
            }
        }
        useWater(waterMb);
    }

    // ---- young

    public List<ItemStack> carriedAnimals() {
        return carried;
    }

    /** M84 (F3): the empty containers of the carried young. */
    public List<ItemStack> usedContainers() {
        return usedContainers;
    }

    public long lastFoodRound() {
        return lastFoodRound;
    }

    public void setLastFoodRound(long t) {
        lastFoodRound = t;
    }

    @Nullable
    public UUID carriedFrom() {
        return carriedFrom;
    }

    @Nullable
    public UUID carriedTo() {
        return carriedTo;
    }

    void setCarriedTo(@Nullable UUID id) {
        carriedTo = id;
    }

    void carry(ItemStack filledBag, UUID from) {
        carried.add(filledBag);
        carriedFrom = from;
    }

    void setCarried(List<ItemStack> left) {
        carried.clear();
        carried.addAll(left);
        if (carried.isEmpty()) carriedFrom = carriedTo = null;
    }

    /** Nowhere to put the animals he carries: as filled fish bags into a chest at the workplace (else dropped there). */
    void storeCarriedAnimals(ServerLevel level) {
        for (ItemStack b : carried) {
            ItemStack rest = b.copy();
            for (IItemHandler h : AquaristWork.chests(level, this)) {
                rest = ItemHandlerHelper.insertItemStacked(h, rest, false);
                if (rest.isEmpty()) break;
            }
            boolean dropped = !rest.isEmpty();
            if (dropped) {
                BlockPos at = workplace != null ? workplace.above() : blockPosition();
                net.minecraft.world.Containers.dropItemStack(level, at.getX() + 0.5, at.getY() + 0.2, at.getZ() + 0.5, rest);
            }
            // M76.7 (N12): a debug line (it repeats for every bag), the player hears it once a day by the complaint below
            if (org.overengineer.bettacraft.debug.LogArea.AQUARIST.debug) org.overengineer.bettacraft.debug.LogArea.AQUARIST.debug(
                    "{} {} a fish bag he could not empty at the workplace {}", logName(), dropped ? "dropped" : "stored", workplace);
        }
        if (!carried.isEmpty()) complain(level, "young_stored", null);
        // M84 (F3): a fish bag he used is the filled bag now; a bucket comes back
        for (ItemStack c : usedContainers) if (!(c.getItem() instanceof org.overengineer.bettacraft.entity.betta.FishBagItem)) putInBag(level, c);
        usedContainers.clear();
        setCarried(List.of());
    }

    // ---- warnings and messages

    long lastWarnLook(UUID tank) {
        return warnLooks.getOrDefault(tank, Long.MIN_VALUE / 2);
    }

    void markWarnLook(UUID tank, long time) {
        warnLooks.put(tank, time);
    }

    /** M69.5: a problem the team solves itself is reported once it stays unsolved this long (one in-game day). */
    public static final long UNSOLVED_REPORT_TICKS = 24000L;
    /** M69.5: the same warning of the same tank is said at most once in this time (it may clear and come back). */
    public static final long WARNING_REPEAT_TICKS = 24000L;

    /**
     * Tells the employer the new warnings of a tank (chat and, with JourneyMap, a waypoint) and clears the ones that went away.
     * M69.5: a warning the team solves itself ({@link AquaristWork#teamSolves}: hunger with food at hand, bad water with water at
     * hand, the task on and the tank reachable) is not said, unless it stays unsolved for {@link #UNSOLVED_REPORT_TICKS}; the
     * same warning of a tank is said at most once in {@link #WARNING_REPEAT_TICKS}.
     */
    void reportWarnings(ServerLevel level, TankBlockEntity c, Set<String> now) {
        TankData t = c.getTank();
        long time = level.getGameTime();
        Set<String> had = reported.computeIfAbsent(t.id(), k -> new HashSet<>());
        String tankName = t.name().isEmpty() ? "" : t.name();
        Set<String> open = new HashSet<>();
        for (String w : now) {
            String key = t.id() + "|" + w;
            if (had.contains(w)) {
                open.add(w);
                // M80.3: still open; its waypoint again in case the tank closed it while he was away (a no-op when it is open)
                org.overengineer.bettacraft.monitor.MonitorAlarms.external(level, t.id(), "aquarist:" + getUUID() + ":" + w, c.getBlockPos(), tankName,
                        "aquarist:warning." + w, true, employer);
                continue;
            }
            long first = warnSeen.computeIfAbsent(key, k -> time);
            if (time - first < UNSOLVED_REPORT_TICKS && AquaristWork.teamSolves(level, this, c, w)) continue; // he is on it
            open.add(w);
            Long lastSaidAt = warnSaid.get(key);
            if (lastSaidAt == null || time - lastSaidAt >= WARNING_REPEAT_TICKS || time < lastSaidAt) {
                warnSaid.put(key, time);
                warningsSaid.add(key);
                if (warningsSaid.size() > WARNINGS_SAID_KEPT) warningsSaid.remove(0);
                say(level, Component.translatable("message.bettacraft.aquarist.warning", org.overengineer.bettacraft.util.Places.tank(c),
                        Component.translatable("aquarist.bettacraft.warning." + w)), ChatFormatting.GOLD);
            }
            org.overengineer.bettacraft.monitor.MonitorAlarms.external(level, t.id(), "aquarist:" + getUUID() + ":" + w, c.getBlockPos(), tankName,
                    "aquarist:warning." + w, true, employer);
        }
        for (String w : new ArrayList<>(had)) {
            if (now.contains(w)) continue;
            org.overengineer.bettacraft.monitor.MonitorAlarms.external(level, t.id(), "aquarist:" + getUUID() + ":" + w, c.getBlockPos(), tankName,
                    "aquarist:warning." + w, false, employer);
        }
        String prefix = t.id() + "|";
        warnSeen.keySet().removeIf(k -> k.startsWith(prefix) && !now.contains(k.substring(prefix.length()))); // solved: the clock starts again
        had.clear();
        had.addAll(open);
        if (had.isEmpty()) reported.remove(t.id());
    }

    /** M80.3: the tank closed this warning (it is gone, {@link AquaristWork#recheckWarnings}): he no longer counts it as reported. */
    void forgetWarning(UUID tank, String w) {
        Set<String> had = reported.get(tank);
        if (had == null) return;
        had.remove(w);
        if (had.isEmpty()) reported.remove(tank);
    }

    /** Warnings he reported and that are still open (GameTests, menu). */
    public Map<UUID, Set<String>> reported() {
        return reported;
    }

    /** Says something to his employer (chat, if online): "<Lena> ...". */
    public void say(ServerLevel level, Component what, ChatFormatting style) {
        lastSaid = what;
        said++;
        if (employer == null) return;
        ServerPlayer p = level.getServer().getPlayerList().getPlayer(employer);
        if (p == null) return;
        p.sendSystemMessage(Component.translatable("message.bettacraft.aquarist.say", getName(), what.copy().withStyle(style)));
    }

    /** A complaint (no food, no water, chest full ...), at most once per kind and in-game day. */
    void complain(ServerLevel level, String key, @Nullable TankBlockEntity c) {
        complain(level, key, key, Component.translatable("message.bettacraft.aquarist.complaint." + key), c);
    }

    /**
     * A complaint, at most once per {@code throttle} (a kind, or a kind and a tank) and in-game day. M85 (point 10): it goes into his
     * daily report ({@code hiredAquarist.chatReports}); a missing way is said at once, at most once a day in total.
     */
    public void complain(ServerLevel level, String key, String throttle, Component what, @Nullable TankBlockEntity c) {
        complain(level, key, throttle, what, c, null, null);
    }

    /**
     * M85 (point 10): as above; {@code place} is the tank's place in {@code what} and {@code rebuild} makes the same text for several
     * tanks (the same problem of several tanks is said once: "3 tanks (... and 2 more)").
     */
    public void complain(ServerLevel level, String key, String throttle, Component what, @Nullable TankBlockEntity c, @Nullable Component place,
            @Nullable java.util.function.Function<Component, Component> rebuild) {
        long now = level.getGameTime();
        Long last = complained.get(throttle);
        if (last != null && now - last < 24000L && now >= last) return;
        complained.put(throttle, now);
        if (c != null) org.overengineer.bettacraft.tank.TankCare.log(level, c, "log.bettacraft.aquarist.complaint." + key, logName());
        ServerConfig.ChatReports mode = ServerConfig.getOr(ServerConfig.AQUARIST_CHAT_REPORTS, ServerConfig.ChatReports.DAILY);
        if (key.startsWith("unreachable")) { // F24 (b): at once, at most once a day in total
            long day = day(level);
            lastSaid = what;
            if (mode == ServerConfig.ChatReports.OFF || pathSaidDay == day) return;
            pathSaidDay = day;
            say(level, what, ChatFormatting.YELLOW);
            return;
        }
        lastSaid = what;
        String group = key + "|" + sig(rebuild != null && place != null ? rebuild.apply(Component.empty()) : what);
        report.put(throttle, new Report(group, what, place, rebuild));
    }

    /** M85 (point 10): what a text says, also on a server without its translations (keys, arguments, literal parts). */
    public static String sig(Object o) {
        if (!(o instanceof Component c)) return String.valueOf(o);
        StringBuilder b = new StringBuilder();
        if (c.getContents() instanceof net.minecraft.network.chat.contents.TranslatableContents t) {
            b.append(t.getKey()).append('(');
            for (Object arg : t.getArgs()) b.append(sig(arg)).append(',');
            b.append(')');
        } else {
            b.append(c.getContents());
        }
        for (Component s : c.getSiblings()) b.append(sig(s));
        return b.toString();
    }

    /** M85 (point 10): one problem for the report. */
    record Report(String group, Component what, @Nullable Component place, @Nullable java.util.function.Function<Component, Component> rebuild) {}

    /** M85 (point 10): forgets which complaints were said today (GameTests: the next day). */
    public void forgetComplaints() {
        complained.clear();
    }

    /** M85 (point 10): the problems waiting for his next report (GameTests). */
    public int reportSize() {
        return report.size();
    }

    /**
     * M85 (point 10, F20 a, F21 a): his report at work start: one message for all of his tanks, the first 3 points, the same problem of
     * several tanks once; CHANGES: only when the problems differ from the last report; OFF: nothing.
     */
    public void sayReport(ServerLevel level) {
        ServerConfig.ChatReports mode = ServerConfig.getOr(ServerConfig.AQUARIST_CHAT_REPORTS, ServerConfig.ChatReports.DAILY);
        Map<String, List<Report>> groups = new java.util.LinkedHashMap<>();
        for (Report r : report.values()) groups.computeIfAbsent(r.group(), g -> new ArrayList<>()).add(r);
        report.clear();
        if (groups.isEmpty()) {
            if (mode == ServerConfig.ChatReports.CHANGES) lastReport = Set.of();
            return;
        }
        Set<String> now = new java.util.LinkedHashSet<>(groups.keySet());
        if (mode == ServerConfig.ChatReports.OFF || mode == ServerConfig.ChatReports.CHANGES && now.equals(lastReport)) {
            lastReport = now;
            return;
        }
        lastReport = now;
        List<Component> points = new ArrayList<>();
        for (List<Report> g : groups.values()) {
            Report first = g.get(0);
            if (g.size() == 1 || first.rebuild() == null || first.place() == null) {
                points.add(first.what());
            } else {
                points.add(first.rebuild().apply(Component.translatable("message.bettacraft.aquarist.report.tanks", g.size(), first.place())));
            }
        }
        net.minecraft.network.chat.MutableComponent text = Component.translatable("message.bettacraft.aquarist.report");
        for (int i = 0; i < Math.min(REPORT_POINTS, points.size()); i++) text.append(" ").append(points.get(i));
        if (points.size() > REPORT_POINTS) text.append(" ").append(Component.translatable("message.bettacraft.aquarist.report.more", points.size() - REPORT_POINTS));
        reportsSaid++;
        say(level, text, ChatFormatting.YELLOW);
    }

    /** M85 (point 10, F21 a): the points one report names. */
    public static final int REPORT_POINTS = 3;

    /**
     * M69.5: he does not get to this tank: says which one (name and coordinates), once a day per tank. M80.3 (F4): and from where he
     * found no way ({@code from}, null: not known).
     */
    public void complainUnreachable(ServerLevel level, @Nullable TankBlockEntity c) {
        complainUnreachable(level, c, null);
    }

    public void complainUnreachable(ServerLevel level, @Nullable TankBlockEntity c, @Nullable BlockPos from) {
        if (c == null) {
            complain(level, "unreachable", null);
            return;
        }
        Component what = from == null ? Component.translatable("message.bettacraft.aquarist.complaint.unreachable_tank", org.overengineer.bettacraft.util.Places.tank(c))
                : Component.translatable("message.bettacraft.aquarist.complaint.unreachable_tank_from", org.overengineer.bettacraft.util.Places.tank(c),
                org.overengineer.bettacraft.util.Places.of(from));
        complain(level, "unreachable_tank", "unreachable_tank:" + c.getTank().id(), what, c);
    }

    /**
     * M80.3 (F4): he found no way to the place of {@code job} (also not with the bigger search): says so at once, with where he
     * stands, leaves the place out of his rounds for {@link #UNREACHABLE_PAUSE} and drops the job (what he carries is put back).
     */
    void cannotGetThere(ServerLevel level, AquaristWork.Job job, @Nullable BlockPos target) {
        BlockPos from = blockPosition();
        String key = placeKey(job);
        if (!job.atWorkplace()) {
            complainUnreachable(level, AquaristWork.tank(level, this, job.tank()), from);
        } else {
            // M84.2: a food device away from the bench (a tub in the basement, a composter) is named as such, not as a furnace
            boolean furnace = job.at() != null && level.getBlockEntity(job.at()) instanceof net.minecraft.world.level.block.entity.AbstractFurnaceBlockEntity;
            String kind = job.kind() == AquaristWork.Kind.FOOD_WORK ? "unreachable_bench" : job.kind() == AquaristWork.Kind.FOOD_FURNACE ? furnace ? "unreachable_furnace" : "unreachable_device"
                    : job.at() != null ? "unreachable_water"
                    : "chest".equals(key) ? "unreachable_chest" : "unreachable_workplace";
            BlockPos where = target != null ? target : workplace != null ? workplace : from;
            complain(level, kind, kind, Component.translatable("message.bettacraft.aquarist.complaint." + kind + "_from",
                    org.overengineer.bettacraft.util.Places.of(where), org.overengineer.bettacraft.util.Places.of(from)), null);
        }
        unreachable.put(key, level.getGameTime() + UNREACHABLE_PAUSE);
        dropJob(level, job);
    }

    /** The job cannot be done: what he carries for it goes back (the young into a chest, the water back to its source). */
    private void dropJob(ServerLevel level, AquaristWork.Job job) {
        if (job.kind() == AquaristWork.Kind.RELEASE_YOUNG || job.kind() == AquaristWork.Kind.RETURN_YOUNG) storeCarriedAnimals(level);
        if (job.kind() == AquaristWork.Kind.CHANGE_WATER) pourBackWater(level);
        current = null;
        spots = null;
        getNavigation().stop();
    }

    /** M80.3: the place a job goes to, as the key of {@link #unreachable}. */
    String placeKey(AquaristWork.Job job) {
        if (!job.atWorkplace()) return String.valueOf(job.tank());
        if (job.kind() == AquaristWork.Kind.FOOD_WORK) return "bench"; // M84
        if (job.kind() == AquaristWork.Kind.FOOD_FURNACE) return "furnace"; // M84.1
        if (job.at() != null) return "water";
        return job.kind() != AquaristWork.Kind.FETCH_WATER && chest != null ? "chest" : "workplace";
    }

    /** M80.3: whether he found no way to this place a short while ago (it stays out of his rounds until then). */
    public boolean unreachableNow(ServerLevel level, String key) {
        Long until = unreachable.get(key);
        if (until == null) return false;
        if (level.getGameTime() >= until || level.getGameTime() < until - UNREACHABLE_PAUSE) {
            unreachable.remove(key);
            return false;
        }
        return true;
    }

    /** M80.3: the places he stands at for the job: around the block (basin, chest, water source) or around the tank. */
    Set<BlockPos> spotsFor(ServerLevel level, AquaristWork.Job job, BlockPos target) {
        if (job.atWorkplace()) return AquaristPaths.spotsAt(level, this, target);
        TankBlockEntity c = AquaristWork.tank(level, this, job.tank());
        return c == null ? Set.of() : AquaristPaths.spotsAtTank(level, this, c.getTank());
    }

    /** GameTests: as if the warnings he saw and said were seen and said {@code ticks} earlier. */
    public void ageWarnings(long ticks) {
        warnSeen.replaceAll((k, v) -> v - ticks);
        warnSaid.replaceAll((k, v) -> v - ticks);
    }

    /** M69.5: whether he said in the last day that he does not get to this tank. */
    boolean cannotReach(ServerLevel level, UUID tank) {
        Long last = complained.get("unreachable_tank:" + tank);
        return last != null && level.getGameTime() - last < 24000L && level.getGameTime() >= last;
    }

    /** Complaints said (GameTests). */
    public Set<String> complaints() {
        return complained.keySet();
    }

    /** Swings his arm at a place (the work shows). */
    void swingWork(ServerLevel level, @Nullable BlockPos at) {
        swing(InteractionHand.MAIN_HAND, net.minecraft.world.item.component.SwingAnimation.DEFAULT, false);
        if (at != null) getLookControl().setLookAt(Vec3.atCenterOf(at));
    }

    // ------------------------------------------------------------------ home

    /** Takes a free breeding basin and a free bed within {@code hiredAquarist.homeRadius} (the POI tickets). */
    public void findHome(ServerLevel level) {
        int r = ServerConfig.getOr(ServerConfig.AQUARIST_HOME_RADIUS, 32);
        var poi = level.getPoiManager();
        BlockPos center = blockPosition();
        if (workplace == null) {
            takeNearest(poi, h -> h.is(ModVillagers.AQUARIST_POI_KEY), p -> true, center, r).ifPresent(p -> workplace = p.immutable());
        }
        if (bed == null) {
            takeNearest(poi, h -> h.is(PoiTypes.HOME), p -> true, workplace != null ? workplace : center, r).ifPresent(p -> bed = p.immutable());
        }
        AquaristTeam.note(level, this); // M69: the team knows his workplace at once (the tanks are shared out by it)
    }

    /**
     * Takes exactly this basin and bed (their POI tickets; GameTests and the client smoke, where several homes lie close
     * together). Returns whether both were free.
     */
    public boolean setHome(ServerLevel level, BlockPos basin, BlockPos bedHead) {
        releaseHome(level);
        var poi = level.getPoiManager();
        workplace = poi.take(h -> h.is(ModVillagers.AQUARIST_POI_KEY), (h, p) -> p.equals(basin), basin, 1).map(BlockPos::immutable).orElse(null);
        bed = poi.take(h -> h.is(PoiTypes.HOME), (h, p) -> p.equals(bedHead), bedHead, 1).map(BlockPos::immutable).orElse(null);
        AquaristTeam.note(level, this); // M69
        return housed();
    }

    /**
     * Gives back the basin and the bed (the POI tickets). M76.7 (U11): also when their chunk is not loaded (the POI storage
     * reads its section as vanilla's villagers do when they release a job site); the ticket used to stay taken for good.
     */
    public void releaseHome(ServerLevel level) {
        var poi = level.getPoiManager();
        if (workplace != null && poi.existsAtPosition(ModVillagers.AQUARIST_POI_KEY, workplace)) poi.release(workplace);
        if (bed != null && poi.existsAtPosition(PoiTypes.HOME, bed)) poi.release(bed);
        if (isSleeping()) stopSleeping();
        workplace = null;
        bed = null;
    }

    /** Forgets a basin or bed that is gone (broken), then looks for new ones. */
    void checkHome(ServerLevel level) {
        if (workplace != null && level.isLoaded(workplace) && !level.getBlockState(workplace).is(ModBlocks.BREEDING_BASIN.get())) workplace = null;
        if (bed != null && level.isLoaded(bed) && !(level.getBlockState(bed).getBlock() instanceof BedBlock)) {
            if (isSleeping()) stopSleeping();
            bed = null;
        }
        if (chest != null && level.isLoaded(chest) && org.overengineer.bettacraft.platform.Platform.get().itemHandler(level, chest, null) == null) chest = null; // M66: broken
        if (workplace == null || bed == null) findHome(level);
    }

    public boolean housed() {
        return workplace != null && bed != null;
    }

    // ------------------------------------------------------------------ wage

    static long day(Level level) {
        return Math.floorDiv(level.getOverworldClockTime(), 24000L);
    }

    /** Once per in-game day (the first time he is loaded on a new day): the wage, or one more day without it. */
    public void payDay(ServerLevel level) {
        payDay(level, day(level));
    }

    /** As {@link #payDay(ServerLevel)} for day {@code day} (GameTests). */
    public void payDay(ServerLevel level, long day) {
        if (lastWageDay == day) return;
        boolean first = lastWageDay == Long.MIN_VALUE;
        lastWageDay = day;
        forgetOld(level.getGameTime());
        sayReport(level); // M85 (point 10): at work start, what the day before lacked
        if (first) return; // the first day is free
        boolean waiting = waitingForHome(); // M69: a friend waiting for his home: no day without a home counts
        homelessDays = housed() || waiting ? 0 : homelessDays + 1;
        if (!housed()) complain(level, workplace == null ? "no_workplace" : "no_bed", null);
        if (!ServerConfig.getOr(ServerConfig.AQUARIST_WAGE, true)) {
            unpaidDays = 0;
        } else if (housed() && takeWage(level)) {
            if (unpaidDays > 0) say(level, Component.translatable("message.bettacraft.aquarist.paid_again"), ChatFormatting.GREEN);
            unpaidDays = 0;
        } else if (housed()) {
            AquaristTeam.notePay(level, this, false); // M69: the streak of the friend's conditions starts again
            unpaidDays++;
            say(level, Component.translatable("message.bettacraft.aquarist.unpaid", unpaidDays, ServerConfig.getOr(ServerConfig.AQUARIST_LEAVE_DAYS, 3)),
                    ChatFormatting.RED);
        }
        int leave = ServerConfig.getOr(ServerConfig.AQUARIST_LEAVE_DAYS, 3);
        if (unpaidDays >= leave) AquaristArrival.leave(level, this, "unpaid");
        else if (homelessDays >= leave) AquaristArrival.leave(level, this, "homeless");
    }

    /** M69.5 warnings first seen this long ago and still not solved nor said belong to a tank he no longer looks at. */
    static final long WARN_SEEN_FORGET_TICKS = 4 * 24000L;

    /**
     * M76.7 (U12): once a day, forgets the times that no longer change anything: complaints and said warnings older than
     * their one-day pause (an old entry acts as no entry), the warning looks older than their pause and warnings first seen
     * days ago (a tank broken or given away). These maps are saved with him and grew by every tank and complaint he ever had.
     */
    public void forgetOld(long now) {
        complained.values().removeIf(t -> now - t >= 24000L || now < t);
        warnSaid.values().removeIf(t -> now - t >= WARNING_REPEAT_TICKS || now < t);
        warnSeen.values().removeIf(t -> now - t >= WARN_SEEN_FORGET_TICKS || now < t);
        warnLooks.values().removeIf(t -> now - t >= AquaristWork.WARN_EVERY || now < t);
    }

    /** Sizes of the remembered times: complaints, warnings seen, warnings said, warning looks (GameTests). */
    public int[] rememberedTimes() {
        return new int[] {complained.size(), warnSeen.size(), warnSaid.size(), warnLooks.size()};
    }

    /** Takes the day's wage from the chests at the workplace: emeralds, else food. */
    boolean takeWage(ServerLevel level) {
        int emeralds = ServerConfig.getOr(ServerConfig.AQUARIST_WAGE_EMERALDS, 1), food = ServerConfig.getOr(ServerConfig.AQUARIST_WAGE_FOOD, 3);
        if (emeralds <= 0 && food <= 0) return true;
        List<IItemHandler> chests = AquaristWork.chests(level, this);
        if (emeralds > 0 && takeExactly(chests, s -> s.is(Items.EMERALD), emeralds)) return true;
        java.util.function.Predicate<ItemStack> meal = s -> !s.isEmpty() && org.overengineer.bettacraft.platform.Platform.get().foodProperties(s, this) != null && !AquaristWork.isTankFood(s)
                && !s.is(ModTags.BETTA_FOOD);
        return food > 0 && takeExactly(chests, meal, food);
    }

    /**
     * M76.7 (U11): takes {@code n} matching items from the handlers, or nothing. What counts is what the handlers really give
     * (a simulated extraction first), not what their slots show: a handler that shows items but refuses to give them (or gives
     * fewer) no longer pays a smaller wage. When the real extraction still comes up short (two handlers of one double chest
     * show the same items), what was taken goes back. Returns whether all {@code n} were taken.
     */
    public static boolean takeExactly(List<IItemHandler> hs, java.util.function.Predicate<ItemStack> p, int n) {
        if (count(extract(hs, p, n, true)) < n) return false;
        List<ItemStack> taken = extract(hs, p, n, false);
        if (count(taken) >= n) return true;
        for (ItemStack back : taken) { // short: nothing is taken
            ItemStack rest = back;
            for (IItemHandler h : hs) {
                rest = ItemHandlerHelper.insertItemStacked(h, rest, false);
                if (rest.isEmpty()) break;
            }
            if (!rest.isEmpty()) org.overengineer.bettacraft.debug.LogArea.AQUARIST.warnThrottled("wage_rollback",
                    "Could not put {} back into the wage chest after a short wage", rest);
        }
        return false;
    }

    private static int count(List<ItemStack> stacks) {
        int n = 0;
        for (ItemStack s : stacks) n += s.getCount();
        return n;
    }

    private static List<ItemStack> extract(List<IItemHandler> hs, java.util.function.Predicate<ItemStack> p, int n, boolean simulate) {
        List<ItemStack> got = new ArrayList<>();
        int left = n;
        for (IItemHandler h : hs) {
            for (int i = 0; i < h.getSlots() && left > 0; i++) {
                ItemStack s = h.getStackInSlot(i);
                if (s.isEmpty() || !p.test(s)) continue;
                ItemStack out = h.extractItem(i, left, simulate);
                if (out.isEmpty()) continue;
                got.add(out);
                left -= out.getCount();
            }
        }
        return got;
    }

    /** How fast he works now (slower without his wage). */
    public double workSpeed() {
        return unpaidDays > 0 ? ServerConfig.getOr(ServerConfig.AQUARIST_UNPAID_SPEED, 0.5) : 1.0;
    }

    // ------------------------------------------------------------------ leaving

    /** Puts back everything he carries (animals into their tank or a chest, food and cuttings into the chests, water back). */
    void putEverythingBack(ServerLevel level) {
        if (!carried.isEmpty()) {
            TankBlockEntity from = AquaristWork.tank(level, this, carriedFrom);
            if (from != null) AquaristWork.releaseYoung(level, this, from, true);
            if (!carried.isEmpty()) storeCarriedAnimals(level);
        }
        AquaristWork.deposit(level, this);
        for (int i = 0; i < bag.getSlots(); i++) {
            ItemStack s = bag.getStackInSlot(i);
            if (s.isEmpty()) continue;
            BlockPos at = workplace != null ? workplace.above() : blockPosition();
            net.minecraft.world.Containers.dropItemStack(level, at.getX() + 0.5, at.getY() + 0.2, at.getZ() + 0.5, s.copy());
            bag.setStackInSlot(i, ItemStack.EMPTY);
        }
        pourBackWater(level);
        jobs.clear();
        current = null;
    }

    /** Starts to leave (the records were updated by the caller): puts things back, gives the home back, walks off. */
    void startLeaving(ServerLevel level) {
        if (phase() == Phase.LEAVING) return;
        doors.closeAll(level, this);
        putEverythingBack(level);
        releaseHome(level);
        for (Map.Entry<UUID, Set<String>> e : new HashMap<>(reported).entrySet()) {
            for (String w : e.getValue()) {
                org.overengineer.bettacraft.monitor.MonitorAlarms.external(level, e.getKey(), "aquarist:" + getUUID() + ":" + w, BlockPos.ZERO, "",
                        "aquarist:warning." + w, false, employer);
            }
        }
        reported.clear();
        setPhase(Phase.LEAVING);
        leaveAt = level.getGameTime() + 200;
        setItemSlot(EquipmentSlot.MAINHAND, ItemStack.EMPTY);
    }

    // ------------------------------------------------------------------ ticking

    @Override
    protected void customServerAiStep(ServerLevel serverLevel) {
        super.customServerAiStep(serverLevel);
        if (level() instanceof ServerLevel sl) {
            doors.tick(sl, this); // M80.3: doors, fence gates and trapdoors on his way
            AquaristPathShow.tick(sl, this); // M80.3: the diagnosis /bettacraft aquarist path
        }
        if (!(level() instanceof ServerLevel level) || tickCount % 20 != 0) return;
        AquaristArrival.check(level, this);
        if (isRemoved()) return;
        wakeIfWrong(level);
        if (phase() == Phase.LEAVING) {
            if (leaveAt < 0) leaveAt = level.getGameTime() + 200;
            if (level.getGameTime() >= leaveAt) {
                level.sendParticles(ParticleTypes.POOF, getX(), getY() + 1, getZ(), 12, 0.3, 0.6, 0.3, 0.02);
                discard();
            }
            return;
        }
        // switched off he only waits: no wage day counts, nothing makes him leave
        if (phase() == Phase.HIRED && Features.enabled(Feature.AQUARIST_NPC)) {
            if (tickCount % 100 == 0) {
                checkHome(level);
                noteTeam(level); // M69
            }
            payDay(level);
        }
        entityData.set(DATA_STATUS, computeStatus(level));
    }

    /**
     * M69: every 5 s while hired: his name, status, workplace and tanks for the team of his employer, and whether a tank in
     * his care has bad water (trouble: no friend is recommended for a while).
     */
    void noteTeam(ServerLevel level) {
        AquaristTeam.note(level, this);
        List<TankBlockEntity> mine = AquaristWork.tanks(level, this);
        AquaristTeam.noteCared(level, this, mine.size());
        for (TankBlockEntity c : mine) {
            if (c.getTank().waterMb() > 0 && org.overengineer.bettacraft.tank.TankWater.isBad(c.getTank())) {
                AquaristTeam.noteTrouble(level, this);
                break;
            }
        }
    }

    String computeStatus(ServerLevel level) {
        if (phase() == Phase.OFFERING) return "offering";
        if (phase() == Phase.LEAVING) return "leaving";
        if (!Features.enabled(Feature.AQUARIST_NPC)) return "off";
        if (waitingForHome()) return "waiting_home";
        if (workplace == null) return "no_workplace";
        if (bed == null) return "no_bed";
        if (isSleeping()) return "sleeping";
        if (unpaidDays > 0) return "unpaid";
        return current != null ? "working" : "idle";
    }

    /**
     * M85 (4): he wakes up when he should not lie in bed. Vanilla saves the sleeping place and restores the pose when the chunk loads;
     * his {@link SleepGoal} does not run by day then, so its stop() never came and he slept for ever (no work, no feeding). Checked every
     * second: by day, not hired, without his bed or away from it he gets up.
     */
    public void wakeIfWrong(ServerLevel level) {
        if (!isSleeping()) return;
        String why = null;
        if (phase() != Phase.HIRED) why = "not hired";
        else if (bed == null) why = "no bed";
        else if (workTime()) why = "day";
        else if (getSleepingPos().map(p -> !p.equals(bed)).orElse(true)) why = "not his bed";
        else if (!level.isLoaded(bed) || !level.getBlockState(bed).is(net.minecraft.tags.BlockTags.BEDS)) why = "bed gone";
        if (why == null) return;
        stopSleeping();
        if (org.overengineer.bettacraft.debug.LogArea.AQUARIST.debug) org.overengineer.bettacraft.debug.LogArea.AQUARIST.debug(
                "aquarist {} woke up: {}", getUUID(), why);
    }

    /** Day for his work: 0:00 to 12:00 of the day (6 to 18 o'clock). */
    boolean workTime() {
        if (alwaysDay) return true;
        long t = Math.floorMod(level().getOverworldClockTime(), 24000L);
        return t < 12000L || t >= 23500L;
    }

    public boolean canWork() {
        return phase() == Phase.HIRED && Features.enabled(Feature.AQUARIST_NPC) && housed() && workTime() && !isSleeping();
    }

    /** The place a job takes him to (the workplace or the tank's nearest block), null when it cannot be done any more. */
    @Nullable
    BlockPos target(ServerLevel level, AquaristWork.Job job) {
        if (job.at() != null) return job.at(); // M80.3: a water source near the workplace
        if (job.atWorkplace()) return job.kind() != AquaristWork.Kind.FETCH_WATER && chest != null ? chest : workplace; // M66: the assigned chest
        TankBlockEntity c = AquaristWork.tank(level, this, job.tank());
        if (c == null) return null;
        BlockPos best = null;
        double bd = Double.MAX_VALUE;
        for (long l : c.getTank().members()) {
            BlockPos p = BlockPos.of(l);
            if (c.getTank().contains(p.below())) continue; // the bottom layer: where he stands next to the tank
            double d = p.distSqr(blockPosition());
            if (d < bd) {
                bd = d;
                best = p;
            }
        }
        return best;
    }

    boolean arrived(ServerLevel level, AquaristWork.Job job, BlockPos target) {
        // M80.3: on one of the places found for the job, or near enough and seeing it (not behind a wall)
        if (spots != null && spots.contains(blockPosition()) && getNavigation().isDone()) return true;
        if (job.atWorkplace()) return position().distanceToSqr(Vec3.atCenterOf(target)) <= 2.6 * 2.6 && AquaristPaths.seesBlock(level, this, target);
        TankBlockEntity c = AquaristWork.tank(level, this, job.tank());
        return c != null && AquaristWork.reach(c.getTank()).contains(position()) && AquaristPaths.seesTank(level, this, c.getTank());
    }

    /** One tick of work: walk to the job's place, work there for two seconds (longer without wage), do it. */
    void workTick(ServerLevel level) {
        if (current == null) {
            current = jobs.poll();
            jobTicks = 0;
            travelTicks = 0;
            pathRetryAt = 0;
            spots = null;
            lastMovePos = null;
            standstills = 0;
            if (current == null) {
                setItemSlot(EquipmentSlot.MAINHAND, ItemStack.EMPTY);
                return;
            }
            setItemSlot(EquipmentSlot.MAINHAND, tool(level, current));
        }
        BlockPos target = target(level, current);
        if (target == null) { // the tank is gone, unloaded, locked or not his any more
            if (current.kind() == AquaristWork.Kind.RELEASE_YOUNG || current.kind() == AquaristWork.Kind.RETURN_YOUNG) {
                jobs.addAll(AquaristWork.perform(level, this, current)); // sends the young back or into a chest
            } else if (current.kind() == AquaristWork.Kind.CHANGE_WATER) {
                pourBackWater(level);
            }
            current = null;
            return;
        }
        double speed = workSpeed();
        if (!arrived(level, current, target)) {
            travelTicks++;
            // M80.3 (F0.4): he keeps his way while he gets on; a new search only without one, after a block changed next to it, or
            // when he stood still for STANDSTILL_TICKS
            boolean standstill = false;
            if (lastMovePos == null) {
                lastMovePos = position();
                lastMoveTick = travelTicks;
            } else if (travelTicks - lastMoveTick >= STANDSTILL_TICKS) {
                standstill = position().distanceToSqr(lastMovePos) < 0.5 * 0.5;
                lastMovePos = position();
                lastMoveTick = travelTicks;
            }
            AquaristNavigation nav = getNavigation() instanceof AquaristNavigation n ? n : null;
            boolean search = nav == null || !nav.followsOwn() || nav.changed || standstill;
            if (search && travelTicks >= pathRetryAt) {
                if (standstill && ++standstills > MAX_STANDSTILLS) { // a way that looks fine and still does not get him on
                    cannotGetThere(level, current, target);
                    return;
                }
                spots = spotsFor(level, current, target);
                AquaristPaths.Result r = AquaristPaths.find(level, this, spots);
                lastPath = r;
                pathSearches++;
                pathRetryAt = travelTicks + PATH_RETRY_TICKS; // M76 (N8): never a search every tick
                if (!r.complete() || nav == null) { // F0.2, F4: no way to the end: he does not walk to the wall, he says so now
                    cannotGetThere(level, current, target);
                    return;
                }
                nav.follow(r.path(), 0.6 * speed);
            }
            if (travelTicks > 900 / speed) cannotGetThere(level, current, target); // he still does not get there
            return;
        }
        getNavigation().stop();
        getLookControl().setLookAt(Vec3.atCenterOf(target));
        jobTicks++;
        if (jobTicks % 10 == 1) swing(InteractionHand.MAIN_HAND, net.minecraft.world.item.component.SwingAnimation.DEFAULT, false);
        if (jobTicks < 40 / speed) return;
        List<AquaristWork.Job> follow = AquaristWork.perform(level, this, current);
        for (int i = follow.size() - 1; i >= 0; i--) jobs.addFirst(follow.get(i));
        jobsDone++;
        current = null;
    }

    /** What he holds while he does a job (looks only; never dropped). M80.3 (F11): a water bottle for a small water change. */
    ItemStack tool(ServerLevel level, AquaristWork.Job job) {
        return switch (job.kind()) {
            case FETCH_FOOD -> new ItemStack(ModItems.BETTA_PELLETS.get());
            case TEND -> AquaristWork.tendTool(level, this, job); // M85 (F3 a): the food he gives, the scraper, the shears, or nothing
            case FETCH_WATER, CHANGE_WATER -> AquaristWork.inBottles(level, this, job)
                    ? net.minecraft.world.item.alchemy.PotionContents.createItemStack(Items.POTION, net.minecraft.world.item.alchemy.Potions.WATER)
                    : new ItemStack(Items.WATER_BUCKET);
            case TAKE_YOUNG, RELEASE_YOUNG, RETURN_YOUNG, FETCH_BAGS -> new ItemStack(ModItems.FISH_BAG.get());
            case FETCH_FOOD_SUPPLIES, FOOD_WORK, FOOD_FILL -> new ItemStack(Items.GLASS_BOTTLE); // M84: the food bench
            case FOOD_FURNACE -> new ItemStack(Items.COAL); // M84.1
            case DEPOSIT -> ItemStack.EMPTY;
        };
    }

    /** Plans the next round when it is time and nothing is left. */
    boolean planIfIdle(ServerLevel level) {
        if (current != null || !jobs.isEmpty()) return true;
        if (level.getGameTime() < nextPlan) return false;
        nextPlan = level.getGameTime() + 100;
        jobs.addAll(AquaristWork.plan(level, this));
        return !jobs.isEmpty();
    }

    /** GameTests: this one job now, nothing planned after it (the next one again by this call or {@link #planNow}). */
    public void startJob(AquaristWork.Job job) {
        jobs.clear();
        current = null;
        spots = null;
        jobs.add(job);
        nextPlan = Long.MAX_VALUE;
    }

    /** GameTests: plans now (ignores the pause between rounds). */
    public List<AquaristWork.Job> planNow(ServerLevel level) {
        nextPlan = 0;
        jobs.clear();
        current = null;
        planIfIdle(level);
        return new ArrayList<>(jobs);
    }

    // ------------------------------------------------------------------ goals

    /** Offering: walks to the player he offers his work to and says it once. */
    final class OfferGoal extends Goal {
        OfferGoal() {
            setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
        }

        @Nullable
        private Player target() {
            if (employer == null) return null;
            Player p = level().getPlayerByUUID(employer);
            return p != null && p.isAlive() && !p.isSpectator() && p.distanceToSqr(AquaristEntity.this) < 64 * 64 ? p : null;
        }

        @Override
        public boolean canUse() {
            return phase() == Phase.OFFERING && target() != null;
        }

        @Override
        public void tick() {
            Player p = target();
            if (p == null) return;
            getLookControl().setLookAt(p, 30F, 30F);
            if (distanceToSqr(p) > 3.5 * 3.5) {
                if (getNavigation().isDone() || tickCount % 40 == 0) getNavigation().moveTo(p, 0.6);
            } else {
                getNavigation().stop();
            }
            if (!offerSaid && distanceToSqr(p) < 8 * 8 && p instanceof ServerPlayer sp) {
                offerSaid = true;
                AquaristArrival.sayOffer(sp, AquaristEntity.this);
            }
        }
    }

    /** Leaving: walks away. */
    final class LeaveGoal extends Goal {
        LeaveGoal() {
            setFlags(EnumSet.of(Flag.MOVE));
        }

        @Override
        public boolean canUse() {
            return phase() == Phase.LEAVING;
        }

        @Override
        public void tick() {
            if (!getNavigation().isDone()) return;
            Vec3 away = DefaultRandomPos.getPos(AquaristEntity.this, 16, 4);
            if (away != null) getNavigation().moveTo(away.x, away.y, away.z, 0.6);
        }
    }

    /** At night: to his bed and sleep; in the morning up again. */
    final class SleepGoal extends Goal {
        SleepGoal() {
            setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK, Flag.JUMP));
        }

        @Override
        public boolean canUse() {
            return phase() == Phase.HIRED && bed != null && !workTime();
        }

        @Override
        public boolean canContinueToUse() {
            return canUse();
        }

        @Override
        public void tick() {
            if (isSleeping() || bed == null) return;
            if (position().distanceToSqr(Vec3.atBottomCenterOf(bed)) <= 1.8 * 1.8) {
                getNavigation().stop();
                startSleeping(bed);
            } else if (getNavigation().isDone() || tickCount % 40 == 0) {
                getNavigation().moveTo(bed.getX() + 0.5, bed.getY(), bed.getZ() + 0.5, 0.5);
            }
        }

        @Override
        public void stop() {
            if (isSleeping()) stopSleeping();
        }
    }

    /** By day: his jobs. */
    final class WorkGoal extends Goal {
        WorkGoal() {
            setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
        }

        @Override
        public boolean canUse() {
            return level() instanceof ServerLevel level && canWork() && planIfIdle(level);
        }

        @Override
        public boolean canContinueToUse() {
            return canWork() && (current != null || !jobs.isEmpty());
        }

        @Override
        public boolean requiresUpdateEveryTick() {
            return true;
        }

        @Override
        public void start() {
            // M85 (1): a job left at the end of the day goes on with its tool in hand
            if (current != null && level() instanceof ServerLevel level) setItemSlot(EquipmentSlot.MAINHAND, tool(level, current));
        }

        @Override
        public void tick() {
            if (level() instanceof ServerLevel level) workTick(level);
        }

        @Override
        public void stop() {
            getNavigation().stop();
            setItemSlot(EquipmentSlot.MAINHAND, ItemStack.EMPTY); // M85 (1): never a tool in hand off work (in bed it showed pellets)
        }
    }

    /** Idle: stays near his workplace and strolls around it. */
    final class HomeGoal extends Goal {
        private int wait;

        HomeGoal() {
            setFlags(EnumSet.of(Flag.MOVE));
        }

        @Override
        public boolean canUse() {
            if (phase() != Phase.HIRED || isSleeping()) return false;
            if (--wait > 0) return false;
            wait = 80 + getRandom().nextInt(120);
            return true;
        }

        @Override
        public boolean canContinueToUse() {
            return !getNavigation().isDone() && phase() == Phase.HIRED;
        }

        @Override
        public void start() {
            BlockPos home = workplace != null ? workplace : bed;
            if (home == null && waitingForHome() && level() instanceof ServerLevel sl) { // M69: a friend waits next to the one who recommended him
                AquaristRecords.PlayerRecord r = employer == null ? null : AquaristRecords.get(sl.getServer()).peek(employer);
                AquaristEntity med = r == null ? null : AquaristTeam.mediatorEntity(sl.getServer(), r);
                if (med != null && med != AquaristEntity.this && med.level() == level() && distanceToSqr(med) > 4 * 4) {
                    getNavigation().moveTo(med, 0.5);
                    return;
                }
            }
            if (home == null) {
                Vec3 v = DefaultRandomPos.getPos(AquaristEntity.this, 6, 2);
                if (v != null) getNavigation().moveTo(v.x, v.y, v.z, 0.45);
                return;
            }
            if (position().distanceToSqr(Vec3.atCenterOf(home)) > 8 * 8) {
                getNavigation().moveTo(home.getX() + 0.5, home.getY(), home.getZ() + 0.5, 0.5);
                return;
            }
            BlockPos p = home.offset(getRandom().nextInt(9) - 4, 0, getRandom().nextInt(9) - 4);
            getNavigation().moveTo(p.getX() + 0.5, p.getY(), p.getZ() + 0.5, 0.4);
        }
    }

    // ------------------------------------------------------------------ interaction and protection

    @Override
    protected InteractionResult mobInteract(Player player, InteractionHand hand) {
        if (level().isClientSide()) return InteractionResult.SUCCESS;
        if (!(player instanceof ServerPlayer sp)) return InteractionResult.PASS;
        boolean boss = player.getUUID().equals(employer) || Perms.has(player, 2);
        ItemStack held = player.getItemInHand(hand);
        if (held.is(Items.NAME_TAG) && player.getUUID().equals(employer) && phase() == Phase.HIRED) return InteractionResult.PASS; // the name tag renames him
        if (!boss) {
            sp.sendOverlayMessage(Component.translatable(phase() == Phase.OFFERING ? "message.bettacraft.aquarist.offers_to"
                    : "message.bettacraft.aquarist.works_for", getName(), employerName()));
            return InteractionResult.CONSUME;
        }
        if (phase() == Phase.LEAVING) return InteractionResult.CONSUME;
        AquaristMenu.open(sp, this);
        return InteractionResult.CONSUME;
    }

    @Override
    public boolean hurtServer(net.minecraft.server.level.ServerLevel level, DamageSource source, float amount) {
        if (source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) return super.hurtServer(level, source, amount);
        // he cannot be hurt; a monster that comes close sends him running (the avoid goal)
        return false;
    }

    @Override
    public boolean isPushable() {
        return false;
    }

    @Override
    protected void doPush(Entity e) {
    }

    @Override
    public boolean canBeLeashed() {
        return false;
    }

    @Override
    public boolean startRiding(Entity vehicle, boolean force, boolean sendEvent) {
        return false;
    }

    @Override
    public boolean canTeleport(Level from, Level to) {
        return false;
    }

    @Override
    public boolean removeWhenFarAway(double distance) {
        return false;
    }

    @Override
    public boolean requiresCustomPersistence() {
        return true;
    }

    @Override
    public boolean canBeSeenAsEnemy() {
        return false;
    }

    @Override
    public boolean isPersistenceRequired() {
        return true;
    }

    @Override
    protected void dropCustomDeathLoot(ServerLevel level, DamageSource source, boolean recentlyHit) {
        super.dropCustomDeathLoot(level, source, recentlyHit);
        // removed by /kill: nothing he carried is lost
        for (int i = 0; i < bag.getSlots(); i++) {
            ItemStack s = bag.getStackInSlot(i);
            if (!s.isEmpty()) spawnAtLocation((net.minecraft.server.level.ServerLevel) level(), s.copy());
            bag.setStackInSlot(i, ItemStack.EMPTY);
        }
        for (ItemStack b : carried) spawnAtLocation((net.minecraft.server.level.ServerLevel) level(), b.copy());
        carried.clear();
        for (ItemStack b : usedContainers) spawnAtLocation((net.minecraft.server.level.ServerLevel) level(), b.copy()); // M84
        usedContainers.clear();
    }

    @Override
    public void die(DamageSource source) {
        super.die(source);
        if (level() instanceof ServerLevel level) AquaristArrival.onGone(level, this); // /kill: the records know at once
    }

    @Override
    public void remove(RemovalReason reason) {
        if (reason.shouldDestroy() && level() instanceof ServerLevel sl) doors.closeAll(sl, this); // M80.3: no door he opened stays open
        if (reason.shouldDestroy() && level() instanceof ServerLevel level) AquaristArrival.onGone(level, this);
        super.remove(reason);
    }

    @Override
    public void setCustomName(@Nullable Component name) {
        Component n = name == null || name.getString().isBlank() ? Component.literal(NAMES[Math.floorMod(getUUID().hashCode(), NAMES.length)]) : name;
        super.setCustomName(n);
        // M85 (point 8): a name of the lists says she or he; any other name (a name tag) keeps what the aquarist was
        Boolean f = AquaristWords.femaleName(n.getString());
        if (f != null) setFemale(f);
    }

    // ------------------------------------------------------------------ save

    @Override
    public void addAdditionalSaveData(ValueOutput output) {
        CompoundTag tag = new CompoundTag();
        super.addAdditionalSaveData(output);
        CompoundTag a = new CompoundTag();
        a.putString("phase", phase().name().toLowerCase(java.util.Locale.ROOT));
        a.putInt("variant", variant());
        a.putBoolean("female", female()); // M85 (point 8)
        if (employer != null) NbtCompat.putUUID(a, "employer", employer);
        a.putString("employer_name", employerName());
        if (offerUntil != Long.MAX_VALUE) a.putLong("offer_until", offerUntil);
        a.putBoolean("offer_said", offerSaid);
        if (graceUntil != Long.MIN_VALUE) a.putLong("grace_until", graceUntil); // M69
        if (workplace != null) a.put("workplace", NbtCompat.writeBlockPos(workplace));
        if (bed != null) a.put("bed", NbtCompat.writeBlockPos(bed));
        CompoundTag lv = new CompoundTag();
        for (AquaristTask t : AquaristTask.ALL) lv.putInt(t.id(), levels[t.ordinal()]);
        a.put("tasks", lv);
        ListTag rl = new ListTag();
        for (RearingTank r : rearing) {
            CompoundTag e = new CompoundTag();
            org.overengineer.bettacraft.util.NbtCompat.putUUID(e, "id", r.tank);
            ListTag sp = new ListTag();
            for (String k : r.species) sp.add(StringTag.valueOf(k));
            e.put("species", sp);
            rl.add(e);
        }
        if (!rl.isEmpty()) a.put("rearing_tanks", rl);
        ListTag off = new ListTag();
        for (var e : tankOff.entrySet()) {
            CompoundTag c = new CompoundTag();
            org.overengineer.bettacraft.util.NbtCompat.putUUID(c, "id", e.getKey());
            c.putInt("off", e.getValue());
            off.add(c);
        }
        if (!off.isEmpty()) a.put("tank_off", off);
        if (chest != null) a.put("chest", org.overengineer.bettacraft.util.NbtCompat.writeBlockPos(chest));
        if (plantChest != null) a.put("plant_chest", org.overengineer.bettacraft.util.NbtCompat.writeBlockPos(plantChest)); // M84.1
        if (foodStock != AquaristCook.STOCK_DEFAULT) a.putInt("food_stock", foodStock);
        if (!furnaceLoads.isEmpty()) {
            ListTag fl = new ListTag();
            for (var e : furnaceLoads.entrySet()) {
                CompoundTag c = new CompoundTag();
                c.put("pos", org.overengineer.bettacraft.util.NbtCompat.writeBlockPos(e.getKey()));
                c.put("result", org.overengineer.bettacraft.util.NbtCompat.saveStack(registryAccess(), e.getValue()));
                fl.add(c);
            }
            a.put("furnace_loads", fl);
        }
        a.put("bag", bag.serializeNBT(registryAccess()));
        if (!doors.open().isEmpty()) a.put("open_doors", doors.save()); // M84.2 (point 11)
        if (waterMb > 0) {
            a.putInt("water_mb", waterMb);
            a.putBoolean("tap_water", tapWater);
            if (waterValues != null) WaterValues.CODEC.encodeStart(net.minecraft.nbt.NbtOps.INSTANCE, waterValues).result().ifPresent(v -> a.put("water_values", v));
            if (waterFor != null) NbtCompat.putUUID(a, "water_for", waterFor);
        }
        if (!usedContainers.isEmpty()) { // M84 (F3)
            ListTag u = new ListTag();
            for (ItemStack s : usedContainers) u.add(NbtCompat.saveStack(registryAccess(), s));
            a.put("used_containers", u);
        }
        if (!carried.isEmpty()) {
            ListTag l = new ListTag();
            for (ItemStack s : carried) l.add(NbtCompat.saveStack(registryAccess(), s));
            a.put("carried", l);
            if (carriedFrom != null) org.overengineer.bettacraft.util.NbtCompat.putUUID(a, "carried_from", carriedFrom);
            if (carriedTo != null) org.overengineer.bettacraft.util.NbtCompat.putUUID(a, "carried_to", carriedTo);
        }
        if (lastWageDay != Long.MIN_VALUE) a.putLong("wage_day", lastWageDay);
        a.putInt("unpaid_days", unpaidDays);
        a.putInt("homeless_days", homelessDays);
        if (leaveAt >= 0) a.putLong("leave_at", leaveAt);
        CompoundTag rep = new CompoundTag();
        for (var e : reported.entrySet()) {
            ListTag l = new ListTag();
            for (String w : e.getValue()) l.add(StringTag.valueOf(w));
            rep.put(e.getKey().toString(), l);
        }
        a.put("reported", rep);
        CompoundTag com = new CompoundTag();
        for (var e : complained.entrySet()) com.put(e.getKey(), LongTag.valueOf(e.getValue()));
        a.put("complained", com);
        CompoundTag seen = new CompoundTag(), said = new CompoundTag(); // M69.5
        for (var e : warnSeen.entrySet()) seen.put(e.getKey(), LongTag.valueOf(e.getValue()));
        for (var e : warnSaid.entrySet()) said.put(e.getKey(), LongTag.valueOf(e.getValue()));
        a.put("warn_seen", seen);
        a.put("warn_said", said);
        tag.put("bettacraft_aquarist", a);
        NbtCompat.write(output, tag);
    }

    @Override
    public void readAdditionalSaveData(ValueInput input) {
        CompoundTag tag = NbtCompat.read(input);

        super.readAdditionalSaveData(input);
        CompoundTag a = tag.getCompoundOrEmpty("bettacraft_aquarist");
        Phase p = Phase.OFFERING;
        for (Phase x : Phase.values()) if (x.name().toLowerCase(java.util.Locale.ROOT).equals(a.getStringOr("phase", ""))) p = x;
        setPhase(p);
        setVariant(a.getIntOr("variant", 0));
        if (a.contains("female")) setFemale(a.getBooleanOr("female", false)); // M85 (point 8); older saves: from the name (setCustomName)
        else {
            Boolean f = AquaristWords.femaleName(getName().getString());
            setFemale(f != null && f);
        }
        employer = org.overengineer.bettacraft.util.NbtCompat.hasUUID(a, "employer") ? org.overengineer.bettacraft.util.NbtCompat.getUUID(a, "employer") : null;
        entityData.set(DATA_EMPLOYER, a.getStringOr("employer_name", ""));
        offerUntil = a.contains("offer_until") ? a.getLongOr("offer_until", 0L) : Long.MAX_VALUE;
        offerSaid = a.getBooleanOr("offer_said", false);
        graceUntil = a.contains("grace_until") ? a.getLongOr("grace_until", 0L) : Long.MIN_VALUE;
        workplace = NbtCompat.readBlockPos(a, "workplace").orElse(null);
        bed = NbtCompat.readBlockPos(a, "bed").orElse(null);
        CompoundTag lv = a.getCompoundOrEmpty("tasks");
        for (AquaristTask t : AquaristTask.ALL) if (lv.contains(t.id())) setTaskLevel(t, lv.getIntOr(t.id(), 0));
        rearing.clear();
        if (a.contains("rearing_tanks")) { // M66
            for (Tag t : a.getListOrEmpty("rearing_tanks")) {
                CompoundTag e = (CompoundTag) t;
                if (!org.overengineer.bettacraft.util.NbtCompat.hasUUID(e, "id")) continue;
                RearingTank r = new RearingTank(org.overengineer.bettacraft.util.NbtCompat.getUUID(e, "id"));
                for (Tag k : e.getListOrEmpty("species")) r.species.add(org.overengineer.bettacraft.util.NbtCompat.asString(k));
                rearing.add(r);
            }
        } else if (org.overengineer.bettacraft.util.NbtCompat.hasUUID(a, "rearing")) { // before M66: the one rearing tank stays his rearing tank
            rearing.add(new RearingTank(org.overengineer.bettacraft.util.NbtCompat.getUUID(a, "rearing")));
        }
        tankOff.clear();
        for (Tag t : a.getListOrEmpty("tank_off")) {
            CompoundTag e = (CompoundTag) t;
            if (org.overengineer.bettacraft.util.NbtCompat.hasUUID(e, "id") && e.getIntOr("off", 0) != 0) tankOff.put(org.overengineer.bettacraft.util.NbtCompat.getUUID(e, "id"), e.getIntOr("off", 0));
        }
        chest = NbtCompat.readBlockPos(a, "chest").orElse(null);
        plantChest = NbtCompat.readBlockPos(a, "plant_chest").orElse(null); // M84.1
        foodStock = a.contains("food_stock") ? Math.max(AquaristCook.STOCK_MIN, Math.min(AquaristCook.STOCK_MAX, a.getIntOr("food_stock", AquaristCook.STOCK_DEFAULT))) : AquaristCook.STOCK_DEFAULT;
        furnaceLoads.clear();
        for (Tag t : a.getListOrEmpty("furnace_loads")) {
            CompoundTag c = (CompoundTag) t;
            var pos = NbtCompat.readBlockPos(c, "pos");
            var res = NbtCompat.parseStack(registryAccess(), c.getCompoundOrEmpty("result"));
            if (pos.isPresent() && res.isPresent()) furnaceLoads.put(pos.get(), res.get());
        }
        if (a.contains("bag")) bag.deserializeNBT(registryAccess(), a.getCompoundOrEmpty("bag"));
        a.getList("open_doors").ifPresent(doors::load); // M84.2 (point 11): he closes them in his first tick
        waterMb = Math.max(0, a.getIntOr("water_mb", 0));
        tapWater = a.getBooleanOr("tap_water", false);
        waterValues = a.contains("water_values") ? WaterValues.CODEC.parse(net.minecraft.nbt.NbtOps.INSTANCE, a.get("water_values")).result().orElse(null) : null;
        waterFor = NbtCompat.hasUUID(a, "water_for") ? NbtCompat.getUUID(a, "water_for") : null;
        carried.clear();
        for (Tag t : a.getListOrEmpty("carried")) org.overengineer.bettacraft.util.NbtCompat.parseStack(registryAccess(), t).ifPresent(carried::add);
        usedContainers.clear();
        for (Tag t : a.getListOrEmpty("used_containers")) org.overengineer.bettacraft.util.NbtCompat.parseStack(registryAccess(), t).ifPresent(usedContainers::add);
        carriedFrom = org.overengineer.bettacraft.util.NbtCompat.hasUUID(a, "carried_from") ? org.overengineer.bettacraft.util.NbtCompat.getUUID(a, "carried_from") : null;
        carriedTo = org.overengineer.bettacraft.util.NbtCompat.hasUUID(a, "carried_to") ? org.overengineer.bettacraft.util.NbtCompat.getUUID(a, "carried_to") : null;
        lastWageDay = a.contains("wage_day") ? a.getLongOr("wage_day", 0L) : Long.MIN_VALUE;
        unpaidDays = a.getIntOr("unpaid_days", 0);
        homelessDays = a.getIntOr("homeless_days", 0);
        leaveAt = a.contains("leave_at") ? a.getLongOr("leave_at", 0L) : -1;
        reported.clear();
        CompoundTag rep = a.getCompoundOrEmpty("reported");
        for (String k : rep.keySet()) {
            try {
                Set<String> s = new HashSet<>();
                for (Tag t : rep.getListOrEmpty(k)) s.add(NbtCompat.asString(t));
                reported.put(UUID.fromString(k), s);
            } catch (IllegalArgumentException ignored) {
                // a broken key: forget it
            }
        }
        complained.clear();
        CompoundTag com = a.getCompoundOrEmpty("complained");
        for (String k : com.keySet()) complained.put(k, com.getLongOr(k, 0L));
        warnSeen.clear();
        warnSaid.clear();
        CompoundTag seen = a.getCompoundOrEmpty("warn_seen"), said = a.getCompoundOrEmpty("warn_said");
        for (String k : seen.keySet()) warnSeen.put(k, seen.getLongOr(k, 0L));
        for (String k : said.keySet()) warnSaid.put(k, said.getLongOr(k, 0L));
    }
}
