package org.overengineer.bettacraft.network;

import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import org.overengineer.bettacraft.BettaCraft;
import org.overengineer.bettacraft.tank.interior.trowel.SubstrateTrowel;

/**
 * Client -> server (M75): shift + mouse wheel with the substrate trowel: its mode one step on ({@code step} 1) or back (-1). The
 * server only changes the trowel in that hand (nothing else can be reached by it).
 */
public record TrowelModePayload(boolean offHand, int step) implements CustomPacketPayload {
    public static final Type<TrowelModePayload> TYPE = new Type<>(BettaCraft.id("trowel_mode"));

    public static final StreamCodec<ByteBuf, TrowelModePayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.BOOL, TrowelModePayload::offHand, ByteBufCodecs.VAR_INT, TrowelModePayload::step, TrowelModePayload::new);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void apply(ServerPlayer player, TrowelModePayload p) {
        if (player.isSpectator()) return;
        SubstrateTrowel.cycleMode(player, p.offHand() ? InteractionHand.OFF_HAND : InteractionHand.MAIN_HAND, Integer.signum(p.step()));
    }
}
