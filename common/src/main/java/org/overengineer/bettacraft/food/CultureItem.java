package org.overengineer.bettacraft.food;

import org.overengineer.bettacraft.util.SinkList;
import net.minecraft.world.item.component.TooltipDisplay;
import java.util.function.Consumer;
import java.util.List;
import java.util.function.Supplier;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import org.overengineer.bettacraft.config.ServerConfig;
import org.overengineer.bettacraft.registry.ModDataComponents;

/**
 * A food culture that becomes ready after {@code food.cultureDays} (PLAN 6.3): infusoria (swamp water + plant matter) or
 * artemia nauplii (salt water + cysts, needs light). The start time is stamped on the first tick in an inventory or as a
 * dropped item; the culture turns into the food item once enough game time has passed and it is ticked again (also
 * after being stored in a chest). Light (level 9+) is checked when it finishes. M79.6: sneak + right-click on the top of a block
 * puts the jar down ({@link CultureJarsBlock}, up to four on a block), where it ripens by the same rules.
 */
public class CultureItem extends Item {
    public static final int MIN_LIGHT = 9;
    private final Supplier<? extends Item> result;
    private final boolean needsLight;
    /** M84.1 (F2): how many times {@code food.cultureDays} this culture needs (the hay infusion: 1.5). */
    private final double slowness;

    public CultureItem(Supplier<? extends Item> result, boolean needsLight, Properties properties) {
        this(result, needsLight, 1.0, properties);
    }

    public CultureItem(Supplier<? extends Item> result, boolean needsLight, double slowness, Properties properties) {
        super(properties);
        this.result = result;
        this.needsLight = needsLight;
        this.slowness = slowness;
    }

    /** M84.1: the days this culture needs ({@code food.cultureDays} times its slowness). */
    public double days() {
        return ServerConfig.getOr(ServerConfig.FOOD_CULTURE_DAYS, 1.0) * slowness;
    }

    /** M84.1: the game ticks this culture needs. */
    public long duration() {
        return Math.round(days() * 24000.0);
    }

    /** M84.2 (F11): the days of this stack (its own slowness, e.g. green water of plain water, instead of the kind's). */
    public double days(ItemStack stack) {
        Float slow = stack.get(ModDataComponents.CULTURE_SLOWNESS.get());
        return slow == null ? days() : ServerConfig.getOr(ServerConfig.FOOD_CULTURE_DAYS, 1.0) * slow;
    }

    /** M84.2 (F11): the game ticks of this stack. */
    public long duration(ItemStack stack) {
        return Math.round(days(stack) * 24000.0);
    }

    public boolean needsLight() {
        return needsLight;
    }

    public Item result() {
        return result.get();
    }

    /** Game ticks the culture needs. */
    public static long durationTicks() {
        return Math.round(ServerConfig.getOr(ServerConfig.FOOD_CULTURE_DAYS, 1.0) * 24000.0);
    }

    /** Returns the ripe item stack, or null if the culture is not ready yet (stamps the start time if missing). */
    public ItemStack ripen(ItemStack stack, Level level, Entity holder) {
        return ripenAt(stack, level, holder.blockPosition());
    }

    /**
     * M79.6: {@link #ripen} with the light measured at {@code pos} (a holder's position, or the block a jar stands on): the ripe
     * stack, or null while it is not ready (stamps the start time if missing; with its feature off the time stands still).
     */
    public ItemStack ripenAt(ItemStack stack, Level level, BlockPos pos) {
        Long start = stack.get(ModDataComponents.CULTURE_START.get());
        long now = level.getGameTime();
        // M33 part b: its feature off (live food): the culture rests; its time goes on from where it stood when it is on again
        if (!org.overengineer.bettacraft.config.FeatureGate.item(this)) {
            if (start != null) stack.set(ModDataComponents.CULTURE_START.get(), start + 20);
            return null;
        }
        if (start == null) {
            stack.set(ModDataComponents.CULTURE_START.get(), now);
            return null;
        }
        if (now - start < duration(stack)) return null;
        if (needsLight && level.getMaxLocalRawBrightness(pos) < MIN_LIGHT) return null;
        return new ItemStack(result.get(), stack.getCount());
    }

    /** M79.6: game ticks until the culture of {@code stack} is ready at game time {@code now} (the whole time when it has not started). */
    public static long remainingTicks(ItemStack stack, long now) {
        Long start = stack.get(ModDataComponents.CULTURE_START.get());
        long d = stack.getItem() instanceof CultureItem c ? c.duration(stack) : durationTicks();
        if (start == null) return d;
        return Math.max(0, start + d - now);
    }

    /** M79.6: the kind of the culture for its jar model and texts ({@code infusoria} of {@code infusoria_culture}). */
    public String kind() {
        String path = net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(this).getPath();
        return path.endsWith("_culture") ? path.substring(0, path.length() - "_culture".length()) : path;
    }

    /** M79.6: "in 0.4 days (9 min)" of a number of game ticks, for the tooltip and the overlays. */
    public static Component timeLeft(long ticks) {
        return Component.translatable("tooltip.bettacraft.culture.time", String.format(java.util.Locale.ROOT, "%.1f", ticks / 24000.0),
                String.valueOf((ticks + 1199) / 1200));
    }

    /** M79.6: the client's game time for the tooltip (set by the client setup; null on a server). */
    public static volatile java.util.function.LongSupplier clientTime;

    /** M79.6: sneak + right-click on the top of a block puts the jar down ({@link CultureJarsBlock#place}); else as before. */
    @Override
    public InteractionResult useOn(UseOnContext context) {
        InteractionResult r = CultureJarsBlock.place(context);
        return r != null ? r : super.useOn(context);
    }

    @Override
    public void inventoryTick(ItemStack stack, net.minecraft.server.level.ServerLevel level, Entity entity, @javax.annotation.Nullable net.minecraft.world.entity.EquipmentSlot slot) {
        // M52b: server only, no slot number any more (1.21.5): spread over the ticks by the stack instead
        if ((level.getGameTime() + System.identityHashCode(stack)) % 20 != 0) return;
        ItemStack ripe = ripen(stack, level, entity);
        if (ripe == null || !(entity instanceof Player p)) return;
        var inv = p.getInventory();
        for (int i = 0; i < inv.getContainerSize(); i++) {
            if (inv.getItem(i) == stack) {
                inv.setItem(i, ripe);
                return;
            }
        }
    }

    public boolean onEntityItemUpdate(ItemStack stack, ItemEntity entity) {
        if (!entity.level().isClientSide() && entity.tickCount % 20 == 0) {
            ItemStack ripe = ripen(stack, entity.level(), entity);
            if (ripe != null) entity.setItem(ripe);
        }
        return false;
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay tooltipDisplay, Consumer<Component> tooltipAdder, TooltipFlag flag) {
        List<Component> tooltip = new SinkList<>(tooltipAdder);
        double days = days(stack);
        tooltip.add(Component.translatable(needsLight ? "tooltip.bettacraft.culture.light" : "tooltip.bettacraft.culture",
                String.format(java.util.Locale.ROOT, "%.1f", days)).withStyle(ChatFormatting.GRAY));
        // M79.6: the time left of a started culture, and how to put it down
        java.util.function.LongSupplier time = clientTime;
        long now = time == null ? -1 : time.getAsLong();
        if (now >= 0 && stack.has(ModDataComponents.CULTURE_START.get())) {
            long left = remainingTicks(stack, now);
            tooltip.add((left > 0 ? Component.translatable("tooltip.bettacraft.culture.left", timeLeft(left))
                    : Component.translatable(needsLight ? "tooltip.bettacraft.culture.ready_light" : "tooltip.bettacraft.culture.ready", MIN_LIGHT))
                    .withStyle(ChatFormatting.AQUA));
        }
        if (org.overengineer.bettacraft.config.Features.enabled(org.overengineer.bettacraft.config.Feature.CULTURE_JARS)) {
            tooltip.add(Component.translatable("tooltip.bettacraft.culture.place").withStyle(ChatFormatting.DARK_GRAY));
            tooltip.add(Component.translatable("tooltip.bettacraft.culture.place2", CultureJarsBlock.MAX_JARS).withStyle(ChatFormatting.DARK_GRAY));
        }
    }
}
