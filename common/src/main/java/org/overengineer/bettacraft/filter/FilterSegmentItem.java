package org.overengineer.bettacraft.filter;

import java.util.function.Consumer;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;

/**
 * M72: the item of the pond heater and cooler segment blocks of the multiblock filter; says what they do (their capacity,
 * the limit per filter). On 1.21.1 the block's {@code appendHoverText} does this; blocks have none since 1.21.5.
 */
public class FilterSegmentItem extends BlockItem {
    public FilterSegmentItem(FilterPartBlock block, Properties properties) {
        super(block, properties);
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay tooltipDisplay, Consumer<Component> tooltip, TooltipFlag flag) {
        super.appendHoverText(stack, context, tooltipDisplay, tooltip, flag);
        if (!(getBlock() instanceof FilterPartBlock b) || !b.part().segment()) return;
        String k = b.part() == FilterPartBlock.Part.POND_COOLER ? "cooler" : "heater";
        tooltip.accept(Component.translatable("tooltip.bettacraft." + k + ".capacity", MultiblockFilter.SEGMENT_BLOCKS).withStyle(ChatFormatting.GRAY));
        tooltip.accept(Component.translatable("tooltip.bettacraft.pond_" + k + ".usage", MultiblockFilter.MAX_SEGMENTS).withStyle(ChatFormatting.DARK_GRAY));
    }
}
