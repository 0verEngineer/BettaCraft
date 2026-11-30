package org.overengineer.bettacraft.filter;

import java.util.function.Consumer;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;

/**
 * M72: the item of the pond heater and the pond cooler segment ({@link FilterPartBlock.Part#POND_HEATER},
 * {@link FilterPartBlock.Part#POND_COOLER}); its tooltip says what the segment does (blocks have no hover text on 26.x).
 */
public class PondSegmentItem extends BlockItem {
    private final boolean cooler;

    public PondSegmentItem(FilterPartBlock block, Properties properties) {
        super(block, properties);
        this.cooler = block.part() == FilterPartBlock.Part.POND_COOLER;
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay tooltipDisplay, Consumer<Component> tooltipAdder, TooltipFlag flag) {
        super.appendHoverText(stack, context, tooltipDisplay, tooltipAdder, flag);
        String k = cooler ? "cooler" : "heater";
        tooltipAdder.accept(Component.translatable("tooltip.bettacraft." + k + ".capacity", MultiblockFilter.SEGMENT_BLOCKS).withStyle(ChatFormatting.GRAY));
        tooltipAdder.accept(Component.translatable("tooltip.bettacraft.pond_" + k + ".usage", MultiblockFilter.MAX_SEGMENTS).withStyle(ChatFormatting.DARK_GRAY));
    }
}
