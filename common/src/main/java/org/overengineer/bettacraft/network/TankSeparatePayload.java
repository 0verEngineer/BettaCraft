package org.overengineer.bettacraft.network;

import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import org.overengineer.bettacraft.BettaCraft;

/**
 * Client -> server (M80): the key "Do not join tanks" is held now ({@code held}) or was let go. Sent when it changes; the
 * server only remembers it for this player ({@link org.overengineer.bettacraft.tank.TankSeparation#setHeld}) and asks it when
 * the player places a tank block, so a held key can do nothing else.
 */
public record TankSeparatePayload(boolean held) implements CustomPacketPayload {
    public static final Type<TankSeparatePayload> TYPE = new Type<>(BettaCraft.id("tank_separate"));

    public static final StreamCodec<ByteBuf, TankSeparatePayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.BOOL, TankSeparatePayload::held, TankSeparatePayload::new);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
