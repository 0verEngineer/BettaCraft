package org.overengineer.bettacraft.compat;

import java.util.List;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.overengineer.bettacraft.config.FeatureGate;
import org.overengineer.bettacraft.fertilizer.Fertilizer;
import org.overengineer.bettacraft.registry.ModItems;

/**
 * M80.5: the one "recipe" the recipe viewers (JEI, REI, EMI) show for the fertilizer maker: a kelp meal, a nutrient salt and
 * {@link Fertilizer#BATCH_MB} mB of water (shown as a water bucket) fill an empty bottle with liquid fertilizer. The machine has fixed
 * ingredients and no recipes, so there is nothing to transfer.
 */
public record FertilizerMakerInfo(List<ItemStack> inputs, ItemStack result, int waterMb) {
    /** The index of the water in {@link #inputs}. */
    public static final int WATER = 2;

    /** The page, or none while the fertilizer feature is off. */
    public static List<FertilizerMakerInfo> pages() {
        if (!FeatureGate.stack(new ItemStack(ModItems.FERTILIZER_MAKER.get()))) return List.of();
        return List.of(new FertilizerMakerInfo(List.of(new ItemStack(ModItems.KELP_MEAL.get()), new ItemStack(ModItems.NUTRIENT_SALT.get()),
                new ItemStack(Items.WATER_BUCKET), new ItemStack(Items.GLASS_BOTTLE)), new ItemStack(ModItems.LIQUID_FERTILIZER.get()), Fertilizer.BATCH_MB));
    }
}
