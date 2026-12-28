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

    /** What a container gets at {@code pos}: the water of the place only when sneaking (or with the switch off). */
    public static Kind kind(Level level, BlockPos pos, boolean sneaking) {
        Kind here = place(level, pos);
        return here == Kind.PLAIN || sneaking || !Features.enabled(Feature.PLAIN_WATER) ? here : Kind.PLAIN;
    }
}
