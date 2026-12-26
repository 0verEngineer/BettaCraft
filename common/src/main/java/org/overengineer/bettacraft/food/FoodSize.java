package org.overengineer.bettacraft.food;

import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;
import org.overengineer.bettacraft.config.Feature;
import org.overengineer.bettacraft.config.Features;
import org.overengineer.bettacraft.registry.ModTags;

/**
 * M84 (F4 b): the size of a food against the size of an animal ({@code features.foodVariety.foodSizes}). Worms and grubs
 * ({@code #bettacraft:food_size/large}) are too big for bettas, small fish, dwarf frogs, tadpoles and the small animals: only big
 * fish (the big animals of {@code big/}), terrarium animals and the animals of other mods eat them. The finest food
 * ({@code #bettacraft:food_size/tiny}: infusoria, rotifers, artemia nauplii, phytoplankton, fry powder) is too small for a big fish or a
 * terrarium animal; everybody else takes it (fry and shrimp above all). Both are item tags, so packs can change them.
 */
public final class FoodSize {
    public enum Size { TINY, NORMAL, LARGE }

    private FoodSize() {}

    public static boolean enabled() {
        return Features.enabled(Feature.FOOD_SIZES);
    }

    public static Size of(ItemStack food) {
        if (food.is(ModTags.FOOD_SIZE_LARGE)) return Size.LARGE;
        if (food.is(ModTags.FOOD_SIZE_TINY)) return Size.TINY;
        return Size.NORMAL;
    }

    /** Whether the animal is big enough for large food (and too big for tiny food). */
    public static boolean big(Entity e) {
        if (e instanceof org.overengineer.bettacraft.entity.tankmate.TankmateEntity m) return m.species().large() != null;
        return e instanceof org.overengineer.bettacraft.terrarium.TerrariumAnimal;
    }

    /** Whether this animal eats this food by its size (always true with the switch off; animals of other mods: always). */
    public static boolean fits(Entity e, ItemStack food) {
        if (!enabled()) return true;
        Size s = of(food);
        if (s == Size.NORMAL) return true;
        boolean ours = e instanceof org.overengineer.bettacraft.entity.betta.BettaEntity || e instanceof org.overengineer.bettacraft.entity.tankmate.TankmateEntity
                || e instanceof org.overengineer.bettacraft.entity.frog.DwarfFrogEntity || e instanceof org.overengineer.bettacraft.terrarium.TerrariumAnimal;
        if (!ours) return true;
        return s == Size.LARGE ? big(e) : !big(e);
    }

    /** Whether the small animals of the floor (shrimp, snails), the tadpoles and the clownfish larvae take it: not large food. */
    public static boolean fitsSmall(ItemStack food) {
        return !enabled() || of(food) != Size.LARGE;
    }
}
