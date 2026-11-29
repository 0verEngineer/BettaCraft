package org.overengineer.bettacraft.network;

import io.netty.buffer.ByteBuf;
import net.minecraft.core.BlockPos;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import org.overengineer.bettacraft.BettaCraft;

/**
 * Client -> server (M72): open the heater slots of the multiblock filter whose pump head is at {@code pos} (the button of its
 * screen). The server checks the distance ({@link org.overengineer.bettacraft.filter.FilterHeatersMenu#open}).
 */
public record FilterHeatersPayload(BlockPos pos) implements CustomPacketPayload {
    public static final Type<FilterHeatersPayload> TYPE = new Type<>(BettaCraft.id("filter_heaters"));

    public static final StreamCodec<ByteBuf, FilterHeatersPayload> STREAM_CODEC = StreamCodec.composite(BlockPos.STREAM_CODEC, FilterHeatersPayload::pos,
            FilterHeatersPayload::new);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
