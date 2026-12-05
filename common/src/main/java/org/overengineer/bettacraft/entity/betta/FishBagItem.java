package org.overengineer.bettacraft.entity.betta;

import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.animal.Bucketable;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemUtils;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.gameevent.GameEvent;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import org.overengineer.bettacraft.registry.ModDataComponents;
import org.overengineer.bettacraft.registry.ModItems;
import org.overengineer.bettacraft.tank.TankInhabitants;

/**
 * Reusable fish bag (PLAN 4.3): holds one fish plus 100 mB of water. Empty bags stack to 16, filled bags do not.
 * The fish is stored like in a bucket ({@code minecraft:bucket_entity_data}, plus {@code bettacraft:fish_data} for
 * bettas); the entity type is the {@code bettacraft:bag_entity} component.
 */
public class FishBagItem extends Item {
    public FishBagItem(Properties properties) {
        super(properties);
    }

    public static boolean isFilled(ItemStack stack) {
        return stack.has(ModDataComponents.BAG_ENTITY.get()) || stack.has(ModDataComponents.CRITTERS.get()) || stack.has(ModDataComponents.TANKMATE_CLUTCH.get())
                || stack.has(ModDataComponents.CRITTER_LARVAE.get()); // M49
    }

    @Nullable
    public static EntityType<?> containedType(ItemStack stack) {
        ResourceLocation id = stack.get(ModDataComponents.BAG_ENTITY.get());
        if (id == null) return null;
        return BuiltInRegistries.ENTITY_TYPE.getOptional(id).orElse(null);
    }

    /** M16: custom data key of the full entity data of a water animal without a bucket (squid, glow squid ...). */
    public static final String STORED_KEY = "BettacraftEntity";

    /** A filled bag holding {@code e} (the entity itself is not removed). */
    public static ItemStack fillWith(Entity e) {
        ItemStack bag = new ItemStack(ModItems.FISH_BAG.get());
        if (e instanceof Bucketable b) {
            b.saveToBucketTag(bag);
        } else {
            // M16: no bucket format: the whole entity, like the Better Fish Tanks bag
            net.minecraft.nbt.CompoundTag t = new net.minecraft.nbt.CompoundTag();
            String id = e.getEncodeId();
            if (id != null) t.putString("id", id);
            e.saveWithoutId(t);
            net.minecraft.nbt.CompoundTag data = new net.minecraft.nbt.CompoundTag();
            data.put(STORED_KEY, t);
            bag.set(DataComponents.CUSTOM_DATA, CustomData.of(data));
        }
        bag.set(ModDataComponents.BAG_ENTITY.get(), BuiltInRegistries.ENTITY_TYPE.getKey(e.getType()));
        bag.set(DataComponents.MAX_STACK_SIZE, 1);
        return bag;
    }

    /**
     * M76.2 (M6): a filled bag holding an animal given as its full entity data (with {@code id}): a packed animal of a travelling
     * tank that could not be put back. Its type need not exist (a removed mod): the bag keeps the data until it does.
     */
    public static ItemStack fillWithData(net.minecraft.nbt.CompoundTag withId) {
        ItemStack bag = new ItemStack(ModItems.FISH_BAG.get());
        net.minecraft.nbt.CompoundTag data = new net.minecraft.nbt.CompoundTag();
        data.put(STORED_KEY, withId.copy());
        bag.set(DataComponents.CUSTOM_DATA, CustomData.of(data));
        ResourceLocation id = ResourceLocation.tryParse(withId.getString("id"));
        if (id != null) bag.set(ModDataComponents.BAG_ENTITY.get(), id);
        bag.set(DataComponents.MAX_STACK_SIZE, 1);
        return bag;
    }

    /** The full entity data (with {@code id}) of a water animal without a bucket in this bag, or null (M16). */
    @Nullable
    public static net.minecraft.nbt.CompoundTag storedEntity(ItemStack stack) {
        if (!(stack.getItem() instanceof FishBagItem) || !stack.has(ModDataComponents.BAG_ENTITY.get())) return null;
        CustomData cd = stack.get(DataComponents.CUSTOM_DATA);
        if (cd == null || !cd.contains(STORED_KEY)) return null;
        net.minecraft.nbt.CompoundTag t = cd.copyTag().getCompound(STORED_KEY);
        return t.contains("id", net.minecraft.nbt.Tag.TAG_STRING) ? t : null;
    }

    /** Catch a small water animal (same size rules as the tank; M16: also water animals without a bucket, e.g. squids). */
    @Override
    public InteractionResult interactLivingEntity(ItemStack stack, Player player, LivingEntity target, InteractionHand hand) {
        if (isFilled(stack) || !target.isAlive() || target instanceof Player) return InteractionResult.PASS;
        if (!(target instanceof Bucketable) && !TankInhabitants.isWaterAnimal(target)) return InteractionResult.PASS;
        if (org.overengineer.bettacraft.mobs.GlassMobs.isAllowed(target.getType())) return InteractionResult.PASS; // M31 part d: a drowned goes into a mob jar
        if (!TankInhabitants.bagTakes(target)) { // M35: a sea turtle hatchling too
            if (!player.level().isClientSide && TankInhabitants.isWaterAnimal(target)) {
                player.displayClientMessage(TankInhabitants.rejection(TankInhabitants.accepts(target.getType(), target), target.getType()), true);
            }
            return InteractionResult.PASS;
        }
        if (!player.level().isClientSide) {
            TankInhabitants.release(target);
            ItemStack filled = fillWith(target);
            target.playSound(target instanceof Bucketable b ? b.getPickupSound() : SoundEvents.BUCKET_FILL_FISH, 1.0F, 1.0F);
            // M62 part 7 catch guard inside; M72: the last empty bag is swapped, not used up (the filled bag was lost)
            org.overengineer.bettacraft.containers.AnimalContainers.fillInHand(player, hand, stack, filled);
            target.discard();
            if (target instanceof BettaEntity) org.overengineer.bettacraft.progression.Progress.onBettaCaught(player);
        }
        return InteractionResult.sidedSuccess(player.level().isClientSide);
    }

    /** Release the fish into water. Clicking a tank is handled by the tank block before this. */
    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (!isFilled(stack)) {
            // M22.1: an empty bag is shaken out anywhere (sneak + right-click): a few drops, no water block
            if (!player.isSecondaryUseActive()) return InteractionResultHolder.pass(stack);
            org.overengineer.bettacraft.containers.ContainerRules.pour(level, player,
                    org.overengineer.bettacraft.containers.ContainerRules.pourSpot(player, getPlayerPOVHitResult(level, player, ClipContext.Fluid.ANY)));
            return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
        }
        if (stack.has(ModDataComponents.CRITTER_LARVAE.get())) { // M49: larvae only go into a tank
            if (!level.isClientSide) player.displayClientMessage(Component.translatable("message.bettacraft.amano.larvae_need_tank"), true);
            return InteractionResultHolder.fail(stack);
        }
        if (stack.has(ModDataComponents.CRITTERS.get()) || stack.has(ModDataComponents.TANKMATE_CLUTCH.get())) return releaseCritters(level, player, hand, stack);
        EntityType<?> type = containedType(stack);
        if (type == null) return InteractionResultHolder.pass(stack);
        BlockHitResult hit = getPlayerPOVHitResult(level, player, ClipContext.Fluid.SOURCE_ONLY);
        if (hit.getType() != HitResult.Type.BLOCK) return InteractionResultHolder.pass(stack);
        BlockPos pos = hit.getBlockPos();
        if (!level.getFluidState(pos).is(FluidTags.WATER)) {
            if (!level.isClientSide) player.displayClientMessage(Component.translatable("message.bettacraft.fish_bag.needs_water"), true);
            return InteractionResultHolder.fail(stack);
        }
        // M22.1: animals only go into the world once the player confirmed it
        if (!org.overengineer.bettacraft.containers.ContainerRules.release(level, player, hand, stack)) {
            return org.overengineer.bettacraft.containers.ContainerRules.waiting(stack);
        }
        if (level instanceof ServerLevel server && stack.has(ModDataComponents.TANKMATE_GROUP.get())) {
            // M19: a group of tankmates swims off
            org.overengineer.bettacraft.tankmates.TankmateItems.release(server, stack, pos, player);
            level.playSound(null, pos, SoundEvents.BUCKET_EMPTY_FISH, SoundSource.NEUTRAL, 1.0F, 1.0F);
        } else if (level instanceof ServerLevel server) {
            net.minecraft.nbt.CompoundTag stored = storedEntity(stack);
            Entity e;
            if (stored != null) { // M16: a water animal without a bucket, with its full data
                e = org.overengineer.bettacraft.compat.FishContainers.create(server, stored);
                if (e != null) {
                    e.moveTo(pos.getX() + 0.5, pos.getY() + 0.1, pos.getZ() + 0.5, player.getYRot(), 0);
                    if (!server.addFreshEntity(e)) e = null;
                }
            } else {
                e = type.spawn(server, stack, player, pos, MobSpawnType.BUCKET, false, false);
            }
            if (e == null) {
                // M17: the animal could not be created (removed mod, another mod cancelled the spawn): keep the bag filled
                player.displayClientMessage(Component.translatable("message.bettacraft.fish_bag.release_failed"), true);
                return InteractionResultHolder.fail(stack);
            }
            if (e instanceof Bucketable b) {
                b.loadFromBucketTag(stack.getOrDefault(DataComponents.BUCKET_ENTITY_DATA, CustomData.EMPTY).copyTag());
                b.setFromBucket(true);
            }
            level.playSound(null, pos, SoundEvents.BUCKET_EMPTY_FISH, SoundSource.NEUTRAL, 1.0F, 1.0F);
            level.gameEvent(player, GameEvent.ENTITY_PLACE, pos);
        }
        ItemStack empty = new ItemStack(ModItems.FISH_BAG.get());
        return InteractionResultHolder.sidedSuccess(ItemUtils.createFilledResult(stack, player, empty), level.isClientSide);
    }

    /** M14: shrimp, crayfish or snails let go into open water (they are gone). */
    private InteractionResultHolder<ItemStack> releaseCritters(Level level, Player player, InteractionHand hand, ItemStack stack) {
        BlockHitResult hit = getPlayerPOVHitResult(level, player, ClipContext.Fluid.SOURCE_ONLY);
        if (hit.getType() != HitResult.Type.BLOCK) return InteractionResultHolder.pass(stack);
        if (!level.getFluidState(hit.getBlockPos()).is(FluidTags.WATER)) {
            if (!level.isClientSide) player.displayClientMessage(Component.translatable("message.bettacraft.fish_bag.needs_water"), true);
            return InteractionResultHolder.fail(stack);
        }
        if (!org.overengineer.bettacraft.containers.ContainerRules.release(level, player, hand, stack)) {
            return org.overengineer.bettacraft.containers.ContainerRules.waiting(stack);
        }
        if (level instanceof ServerLevel server) {
            level.playSound(null, hit.getBlockPos(), SoundEvents.BUCKET_EMPTY_FISH, SoundSource.NEUTRAL, 0.8F, 1.3F);
            var critters = stack.get(ModDataComponents.CRITTERS.get());
            if (critters != null && !critters.isEmpty()) {
                // M22.3: they live in the world now (crawl off as wild animals)
                org.overengineer.bettacraft.entity.critter.WildCritterEntity.release(server, critters, hit.getBlockPos(), player);
            } else {
                player.displayClientMessage(Component.translatable("message.bettacraft.critters.released"), true);
            }
        }
        return InteractionResultHolder.sidedSuccess(ItemUtils.createFilledResult(stack, player, new ItemStack(ModItems.FISH_BAG.get())), level.isClientSide);
    }

    @Override
    public Component getName(ItemStack stack) {
        Component tm = org.overengineer.bettacraft.tankmates.TankmateItems.bagName(stack); // M19
        if (tm != null) return tm;
        var critters = stack.get(ModDataComponents.CRITTERS.get());
        if (critters != null && !critters.isEmpty()) {
            return Component.translatable("item.bettacraft.fish_bag.critters", critters.size(),
                    org.overengineer.bettacraft.critters.CritterTooltip.bagName(critters));
        }
        EntityType<?> type = containedType(stack);
        if (type == null) return super.getName(stack);
        Component inner = stack.has(DataComponents.CUSTOM_NAME) ? stack.get(DataComponents.CUSTOM_NAME) : type.getDescription();
        return Component.translatable("item.bettacraft.fish_bag.filled", inner);
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        BettaData data = stack.get(ModDataComponents.FISH_DATA.get());
        var critters = stack.get(ModDataComponents.CRITTERS.get());
        if (critters != null && !critters.isEmpty()) {
            org.overengineer.bettacraft.critters.CritterTooltip.append(critters, tooltip);
        } else if (org.overengineer.bettacraft.tankmates.TankmateItems.appendBag(stack, tooltip)) {
            // M19: tankmates (one or a group) or a clutch
        } else if (data != null) {
            BettaTooltip.append(data, tooltip);
        } else if (!isFilled(stack)) {
            tooltip.add(Component.translatable("tooltip.bettacraft.fish_bag.empty").withStyle(ChatFormatting.GRAY));
        }
    }
}
