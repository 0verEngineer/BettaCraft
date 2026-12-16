package org.overengineer.bettacraft.network;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import org.overengineer.bettacraft.BettaCraft;

/**
 * M80.1, server -> client: the grown ribbon plants (Vallisneria) of an interior region, so the miniature draws each one along the
 * ribbons it grew ({@link org.overengineer.bettacraft.plants.RibbonPlants}): per plant 7 ints ({@code RibbonPlants#encode}) and its
 * seed. Sent before the blocks of a full sync and whenever the plants change.
 */
public record InteriorRibbonsPayload(int regionId, int[] data, long[] seeds) implements CustomPacketPayload {
    public static final Type<InteriorRibbonsPayload> TYPE = new Type<>(BettaCraft.id("interior_ribbons"));
    /** At most this many plants (the plant limit of a tank is far lower). */
    public static final int MAX_PLANTS = 4096;

    public static final StreamCodec<FriendlyByteBuf, InteriorRibbonsPayload> STREAM_CODEC = StreamCodec.of(
            (buf, p) -> {
                buf.writeVarInt(p.regionId);
                buf.writeVarIntArray(p.data);
                buf.writeVarInt(p.seeds.length);
                for (long seed : p.seeds) buf.writeLong(seed);
            },
            buf -> {
                int region = buf.readVarInt();
                int[] data = buf.readVarIntArray(MAX_PLANTS * 7);
                int n = buf.readVarInt();
                if (n < 0 || n > MAX_PLANTS) throw new io.netty.handler.codec.DecoderException("ribbon plants: " + n);
                long[] seeds = new long[n];
                for (int i = 0; i < n; i++) seeds[i] = buf.readLong();
                return new InteriorRibbonsPayload(region, data, seeds);
            });

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
