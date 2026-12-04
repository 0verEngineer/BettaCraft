package org.overengineer.bettacraft.tank.interior.trowel;

import java.util.List;
import java.util.function.Consumer;
import net.minecraft.world.item.component.TooltipDisplay;
import org.overengineer.bettacraft.util.SinkList;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import org.overengineer.bettacraft.config.Feature;
import org.overengineer.bettacraft.config.Features;
import org.overengineer.bettacraft.tank.interior.InteriorManager;
import org.overengineer.bettacraft.tank.interior.Substrate;
import org.overengineer.bettacraft.tank.interior.SubstrateCost;

/**
 * M75 (issue #1): the substrate trowel. Right-click (or hold) on an interior floor block: sets the linked blocks as substrate
 * over the area of its mode, or removes the substrate when nothing is linked ({@link SubstrateTrowel}). Shift + mouse wheel
 * changes the mode (1x1, 3x3, 5x5, 9x9, fill). Right-click elsewhere opens its menu ({@link SubstrateTrowelMenu}): up to five
 * blocks linked from the inventory, each with a weight.
 */
public class SubstrateTrowelItem extends Item {
    /** Ticks between two fills while the button is held (a fill can cover thousands of floor blocks). */
    static final int FILL_COOLDOWN = 10;

    public SubstrateTrowelItem(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResult useOn(UseOnContext ctx) {
        Level level = ctx.getLevel();
        if (!InteriorManager.isInterior(level) || !Substrate.isFloor(level.getBlockState(ctx.getClickedPos())) || ctx.getPlayer() == null) {
            return InteractionResult.PASS;
        }
        if (level.isClientSide()) return InteractionResult.SUCCESS;
        if (ctx.getPlayer() instanceof ServerPlayer sp) {
            SubstrateTrowel.Result r = SubstrateTrowel.apply(sp, ctx.getHand(), ctx.getClickedPos());
            if (r.outcome() == SubstrateTrowel.Outcome.NOT_FLOOR) return InteractionResult.PASS;
            if (TrowelData.of(ctx.getItemInHand()).trowelMode() == TrowelMode.FILL && r.changed() > 0) sp.getCooldowns().addCooldown(ctx.getItemInHand(), FILL_COOLDOWN);
        }
        return InteractionResult.CONSUME;
    }

    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (level.isClientSide()) return InteractionResult.SUCCESS;
        if (!Features.enabled(Feature.SUBSTRATE_TROWEL)) {
            player.sendOverlayMessage(Component.translatable("message.bettacraft.trowel.off").withStyle(ChatFormatting.GOLD));
            return InteractionResult.FAIL;
        }
        if (player instanceof ServerPlayer sp) {
            org.overengineer.bettacraft.platform.Platform.get().openMenu(sp,
                    new SimpleMenuProvider((id, inv, p) -> new SubstrateTrowelMenu(id, inv, hand), stack.getHoverName()),
                    buf -> buf.writeEnum(hand));
        }
        return InteractionResult.CONSUME;
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay tooltipDisplay, Consumer<Component> tooltipAdder, TooltipFlag flag) {
        List<Component> tooltip = new SinkList<>(tooltipAdder);
        super.appendHoverText(stack, context, tooltipDisplay, tooltipAdder, flag);
        TrowelData d = TrowelData.of(stack);
        tooltip.add(Component.translatable("tooltip.bettacraft.substrate_trowel.mode", Component.translatable(d.trowelMode().key()))
                .withStyle(ChatFormatting.AQUA));
        if (d.links().isEmpty()) {
            tooltip.add(Component.translatable("tooltip.bettacraft.substrate_trowel.empty").withStyle(ChatFormatting.GOLD));
        } else {
            int total = 0;
            for (TrowelData.Link l : d.links()) total += l.weight();
            for (TrowelData.Link l : d.links()) {
                Block b = l.blockOrAir();
                Component name = b.defaultBlockState().isAir() ? Component.literal(l.block().toString()) : b.getName();
                tooltip.add(Component.translatable("tooltip.bettacraft.substrate_trowel.link", name, l.weight(), Math.round(100F * l.weight() / Math.max(1, total)))
                        .withStyle(ChatFormatting.GRAY));
            }
        }
        for (var e : d.credit().entrySet()) {
            if (e.getValue() <= 0) continue;
            Block b = net.minecraft.core.registries.BuiltInRegistries.BLOCK.getOptional(e.getKey()).orElse(null);
            Component name = b == null ? Component.literal(e.getKey().toString()) : b.getName();
            tooltip.add(Component.translatable("tooltip.bettacraft.substrate_trowel.credit", name, SubstrateCost.text(e.getValue())).withStyle(ChatFormatting.DARK_GREEN));
        }
        tooltip.add(Component.translatable("tooltip.bettacraft.substrate_trowel.use").withStyle(ChatFormatting.GRAY));
        tooltip.add(Component.translatable("tooltip.bettacraft.substrate_trowel.scroll").withStyle(ChatFormatting.DARK_GRAY));
        tooltip.add(Component.translatable("tooltip.bettacraft.substrate_trowel.menu").withStyle(ChatFormatting.DARK_GRAY));
    }
}
