package org.overengineer.bettacraft.network;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentSerialization;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import org.overengineer.bettacraft.BettaCraft;

/**
 * Server -> client (M79.6): taking an animal out of the tank menu would scoop the last water of the tank while other
 * animals stay inside ({@link org.overengineer.bettacraft.tank.LastWater}). The client asks like before emptying a bucket
 * with animals ({@code ConfirmEmptyScreen}) and sends {@code action} again with {@link org.overengineer.bettacraft.tank.menu.TankActions#CONFIRMED}.
 */
public record LastWaterPayload(TankActionPayload action, Component text) implements CustomPacketPayload {
    public static final Type<LastWaterPayload> TYPE = new Type<>(BettaCraft.id("last_water"));

    public static final StreamCodec<RegistryFriendlyByteBuf, LastWaterPayload> STREAM_CODEC = StreamCodec.composite(
            TankActionPayload.STREAM_CODEC, LastWaterPayload::action,
            ComponentSerialization.TRUSTED_STREAM_CODEC, LastWaterPayload::text,
            LastWaterPayload::new);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
