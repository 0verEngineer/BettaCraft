package org.overengineer.bettacraft.network;

import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import org.overengineer.bettacraft.BettaCraft;

/**
 * Client -> server (M80.5): the "+" of a recipe viewer (JEI, REI, EMI, Fast Craft Book) at a food maker or crucible recipe: put the
 * ingredients of recipe {@code recipe} into the open menu {@code containerId} ({@code max}: as many batches as fit). The recipe goes by
 * its id, never by an index; the server checks the menu, the recipe and the inventory ({@link org.overengineer.bettacraft.compat.RecipeTransfer#transfer}).
 */
public record RecipeTransferPayload(int containerId, ResourceLocation recipe, boolean max) implements CustomPacketPayload {
    public static final Type<RecipeTransferPayload> TYPE = new Type<>(BettaCraft.id("recipe_transfer"));

    public static final StreamCodec<ByteBuf, RecipeTransferPayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, RecipeTransferPayload::containerId, ResourceLocation.STREAM_CODEC, RecipeTransferPayload::recipe,
            ByteBufCodecs.BOOL, RecipeTransferPayload::max, RecipeTransferPayload::new);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
