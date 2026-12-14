package org.overengineer.bettacraft.tank;

import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import org.overengineer.bettacraft.platform.UseFirstItem;

/**
 * M80: the tank divider ({@code features.equipment.separateTanks}). Right-click a tank's glass near an edge (the outer 4 pixels of
 * a face): the seam to the tank block behind that edge is separated for the whole plane of the tank (it falls apart into two
 * tanks; only a tank without animals) or, when the two tanks there are separated, joined again ({@link TankSeparation#toggle}).
 * With the divider in the hand the seam is outlined before the click: red separates, green joins (client
 * {@code TankDividerClient}). A click in the middle of a face does nothing; the divider never opens the tank menu. Not used up.
 */
public class TankDividerItem extends Item implements UseFirstItem {
    public TankDividerItem(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResult onItemUseFirst(ItemStack stack, UseOnContext ctx) {
        Level level = ctx.getLevel();
        BlockPos pos = ctx.getClickedPos();
        if (!(level.getBlockState(pos).getBlock() instanceof TankBlock)) return InteractionResult.PASS;
        Player player = ctx.getPlayer();
        Direction d = TankSeparation.seam(pos, ctx.getClickedFace(), ctx.getClickLocation());
        if (level.isClientSide()) return InteractionResult.SUCCESS;
        Component msg;
        if (d == null) {
            msg = Component.translatable("message.bettacraft.tank_divider.edge").withStyle(ChatFormatting.GRAY);
        } else {
            msg = TankSeparation.toggle((ServerLevel) level, pos, d);
            level.playSound(null, pos, SoundEvents.GLASS_HIT, SoundSource.BLOCKS, 0.8F, 1.4F);
        }
        if (player != null) player.displayClientMessage(msg, true);
        return InteractionResult.CONSUME;
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, net.minecraft.world.item.component.TooltipDisplay display, java.util.function.Consumer<Component> tooltip, TooltipFlag flag) {
        tooltip.accept(Component.translatable("tooltip.bettacraft.tank_divider.usage").withStyle(ChatFormatting.GRAY));
        tooltip.accept(Component.translatable("tooltip.bettacraft.tank_divider.animals").withStyle(ChatFormatting.DARK_GRAY));
    }
}
