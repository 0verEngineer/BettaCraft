package org.overengineer.bettacraft.compat;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.overengineer.bettacraft.config.Feature;
import org.overengineer.bettacraft.config.Features;
import org.overengineer.bettacraft.containers.CanisterBottleRecipe;
import org.overengineer.bettacraft.containers.WaterCanisterItem;
import org.overengineer.bettacraft.containers.WaterFill;
import org.overengineer.bettacraft.registry.ModItems;

/**
 * M84.2 (F21 a): the examples the recipe viewers (JEI, REI, EMI) show for the canister recipe ({@link CanisterBottleRecipe}, a special
 * recipe they cannot show by themselves): for each water (plain, swamp, salt) a full canister and an empty bottle give a bottle of that
 * water, and an empty canister and a bottle of it give the canister with 250 mB. {@code fill}: the first kind (the canister stays in the
 * grid with less water), else the second (the empty bottle stays).
 */
public record CanisterBottleInfo(List<ItemStack> inputs, ItemStack result, boolean fill) {
    /** The examples, none while {@code features.liveFood.canisterBottles} is off. */
    public static List<CanisterBottleInfo> pages() {
        List<CanisterBottleInfo> out = new ArrayList<>();
        if (!Features.enabled(Feature.CANISTER_BOTTLES)) return out;
        for (WaterFill.Kind kind : WaterFill.Kind.values()) {
            if (kind == WaterFill.Kind.SALT && !Features.enabled(Feature.SALTWATER)) continue;
            out.add(new CanisterBottleInfo(List.of(canister(WaterCanisterItem.CAPACITY, kind), new ItemStack(Items.GLASS_BOTTLE)), WaterFill.bottle(kind), true));
            out.add(new CanisterBottleInfo(List.of(new ItemStack(ModItems.WATER_CANISTER.get()), WaterFill.bottle(kind)),
                    canister(CanisterBottleRecipe.BOTTLE_MB, kind), false));
        }
        return out;
    }

    /** The line under the example. */
    public String noteKey() {
        return fill ? "jei.bettacraft.canister_bottles.fill" : "jei.bettacraft.canister_bottles.pour";
    }

    private static ItemStack canister(int mb, WaterFill.Kind kind) {
        ItemStack c = new ItemStack(ModItems.WATER_CANISTER.get());
        WaterCanisterItem.set(c, mb, kind);
        return c;
    }
}
