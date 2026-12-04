package org.overengineer.bettacraft.tank.interior.trowel;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.netty.buffer.ByteBuf;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import javax.annotation.Nullable;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import org.overengineer.bettacraft.registry.ModDataComponents;

/**
 * M75: what a substrate trowel remembers (item data {@code bettacraft:trowel}): its {@link TrowelMode}, up to {@link #MAX_LINKS}
 * linked blocks with a weight each (ids only; the blocks stay in the inventory), the credit per block (shares of a block in
 * {@link org.overengineer.bettacraft.tank.interior.SubstrateCost#UNIT}s, always less than one block) and the seed of the mixed
 * floor (new when the links change). Blocks are kept as ids, like the tank's glass, so a removed mod's block does not break it.
 */
public record TrowelData(int mode, List<Link> links, Map<ResourceLocation, Integer> credit, int seed) {
    public static final int MAX_LINKS = 5;
    public static final int MIN_WEIGHT = 1, MAX_WEIGHT = 100;
    public static final TrowelData EMPTY = new TrowelData(TrowelMode.THREE.ordinal(), List.of(), Map.of(), 0);

    public record Link(ResourceLocation block, int weight) {
        public static final Codec<Link> CODEC = RecordCodecBuilder.create(i -> i.group(
                ResourceLocation.CODEC.fieldOf("block").forGetter(Link::block),
                Codec.INT.optionalFieldOf("weight", 1).forGetter(Link::weight)).apply(i, Link::new));
        public static final StreamCodec<ByteBuf, Link> STREAM_CODEC = StreamCodec.composite(
                ResourceLocation.STREAM_CODEC, Link::block, ByteBufCodecs.VAR_INT, Link::weight, Link::new);

        public Link {
            weight = Math.max(MIN_WEIGHT, Math.min(MAX_WEIGHT, weight));
        }

        /** The block, or air when it is not registered (a removed mod). */
        public Block blockOrAir() {
            return BuiltInRegistries.BLOCK.getOptional(block).orElse(Blocks.AIR);
        }
    }

    public static final Codec<TrowelData> CODEC = RecordCodecBuilder.create(i -> i.group(
            Codec.INT.optionalFieldOf("mode", TrowelMode.THREE.ordinal()).forGetter(TrowelData::mode),
            Link.CODEC.listOf().optionalFieldOf("links", List.of()).forGetter(TrowelData::links),
            Codec.unboundedMap(ResourceLocation.CODEC, Codec.INT).optionalFieldOf("credit", Map.of()).forGetter(TrowelData::credit),
            Codec.INT.optionalFieldOf("seed", 0).forGetter(TrowelData::seed)).apply(i, TrowelData::new));

    public static final StreamCodec<ByteBuf, TrowelData> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, TrowelData::mode,
            Link.STREAM_CODEC.apply(ByteBufCodecs.list(MAX_LINKS)), TrowelData::links,
            ByteBufCodecs.map(HashMap::new, ResourceLocation.STREAM_CODEC, ByteBufCodecs.VAR_INT, 64), TrowelData::credit,
            ByteBufCodecs.INT, TrowelData::seed,
            TrowelData::new);

    public TrowelData {
        links = links.size() > MAX_LINKS ? List.copyOf(links.subList(0, MAX_LINKS)) : List.copyOf(links);
        credit = Map.copyOf(credit);
    }

    public TrowelMode trowelMode() {
        return TrowelMode.byOrdinal(mode);
    }

    public static TrowelData of(ItemStack stack) {
        TrowelData d = stack.get(ModDataComponents.TROWEL.get());
        return d == null ? EMPTY : d;
    }

    public void store(ItemStack stack) {
        stack.set(ModDataComponents.TROWEL.get(), this);
    }

    public TrowelData withMode(TrowelMode m) {
        return new TrowelData(m.ordinal(), links, credit, seed);
    }

    /** New links (a new seed for the mixed floor). */
    public TrowelData withLinks(List<Link> l, int newSeed) {
        return new TrowelData(mode, l, credit, newSeed);
    }

    public TrowelData withCredit(Map<ResourceLocation, Integer> c) {
        Map<ResourceLocation, Integer> clean = new HashMap<>();
        for (var e : c.entrySet()) if (e.getValue() != null && e.getValue() > 0) clean.put(e.getKey(), e.getValue());
        return new TrowelData(mode, links, clean, seed);
    }

    public int credit(ResourceLocation block) {
        return credit.getOrDefault(block, 0);
    }

    @Nullable
    public Link link(int slot) {
        return slot >= 0 && slot < links.size() ? links.get(slot) : null;
    }

    /** A copy of the links as a mutable list. */
    public List<Link> linkList() {
        return new ArrayList<>(links);
    }
}
