package org.overengineer.bettacraft.containers;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import org.overengineer.bettacraft.config.Feature;
import org.overengineer.bettacraft.config.Features;
import org.overengineer.bettacraft.registry.ModTags;

/**
 * M84.2 (F4 with the user's note): which water a bottle, a bucket or the water canister gets at a water block. In a swamp and at sea a
 * normal click gives plain water, sneaking gives the water of the place (swamp water, salt water); elsewhere always plain water. With
 * {@code features.liveFood.plainWater} off: the water of the place always, as before.
 */
public final class WaterFill {
    public enum Kind {
        PLAIN, SWAMP, SALT;

        /** The name of this water ("plain water", "swamp water", "salt water"). */
        public String key() {
            return "gui.bettacraft.water_kind." + name().toLowerCase(java.util.Locale.ROOT);
        }
    }

    private WaterFill() {}

    /**
     * GameTests only: the water of a place without changing the biome (fillbiome is not reliable next to other tests that change
     * biomes); null answers fall through to the biome.
     */
    @javax.annotation.Nullable
    public static volatile java.util.function.BiFunction<Level, BlockPos, Kind> testPlace;

    /** The water of the place, whatever the player does: SALT at sea, SWAMP in a swamp, else PLAIN. */
    public static Kind place(Level level, BlockPos pos) {
        var t = testPlace;
        Kind forced = t == null ? null : t.apply(level, pos);
        if (forced != null) return forced == Kind.SALT && !Features.enabled(Feature.SALTWATER) ? Kind.PLAIN : forced;
        var biome = level.getBiome(pos);
        if (biome.is(ModTags.SALT_WATER_BIOMES) && Features.enabled(Feature.SALTWATER)) return Kind.SALT;
        if (biome.is(ModTags.BETTA_SPAWN_BIOMES)) return Kind.SWAMP;
        return Kind.PLAIN;
    }

    /** M84.2 (F20): a glass bottle of this water (plain: the game's water bottle). */
    public static net.minecraft.world.item.ItemStack bottle(Kind kind) {
        return switch (kind) {
            case SWAMP -> new net.minecraft.world.item.ItemStack(org.overengineer.bettacraft.registry.ModItems.SWAMP_WATER_BOTTLE.get());
            case SALT -> new net.minecraft.world.item.ItemStack(org.overengineer.bettacraft.registry.ModItems.SALT_WATER_BOTTLE.get());
            default -> net.minecraft.world.item.alchemy.PotionContents.createItemStack(net.minecraft.world.item.Items.POTION,
                    net.minecraft.world.item.alchemy.Potions.WATER);
        };
    }

    /** M84.2 (F20): the water of a filled bottle, or null when it is no bottle of water. */
    @javax.annotation.Nullable
    public static Kind bottleKind(net.minecraft.world.item.ItemStack s) {
        if (s.is(org.overengineer.bettacraft.registry.ModItems.SWAMP_WATER_BOTTLE.get())) return Kind.SWAMP;
        if (s.is(org.overengineer.bettacraft.registry.ModItems.SALT_WATER_BOTTLE.get())) return Kind.SALT;
        if (s.is(net.minecraft.world.item.Items.POTION)) {
            var pc = s.get(net.minecraft.core.component.DataComponents.POTION_CONTENTS);
            if (pc != null && pc.is(net.minecraft.world.item.alchemy.Potions.WATER) && pc.customEffects().isEmpty()) return Kind.PLAIN;
        }
        return null;
    }

    /** What a container gets at {@code pos}: the water of the place only when sneaking (or with the switch off). */
    public static Kind kind(Level level, BlockPos pos, boolean sneaking) {
        Kind here = place(level, pos);
        return here == Kind.PLAIN || sneaking || !Features.enabled(Feature.PLAIN_WATER) ? here : Kind.PLAIN;
    }
}
