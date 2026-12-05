package org.overengineer.bettacraft.util;

import java.util.List;
import java.util.Objects;
import javax.annotation.Nullable;
import net.minecraft.world.item.ItemStack;

/**
 * M76: the result of a recipe search kept with what it was made from: copies of the input stacks (item, count and components; the
 * stacks are compared, not trusted to report their changes: a machine shrinks them in place), the recipes (by identity: a reload
 * makes new ones) and the choice. A machine asks {@link #valid} every tick and searches only when something of it changed.
 */
public final class InputMemo<R> {
    private ItemStack[] inputs;
    private Object recipes;
    private Object choice;
    private R value;
    private boolean set;

    public boolean valid(List<ItemStack> in, Object recipes, @Nullable Object choice) {
        if (!set || this.recipes != recipes || !Objects.equals(this.choice, choice) || inputs.length != in.size()) return false;
        for (int i = 0; i < inputs.length; i++) if (!ItemStack.matches(inputs[i], in.get(i))) return false;
        return true;
    }

    public R value() {
        return value;
    }

    public void put(List<ItemStack> in, Object recipes, @Nullable Object choice, @Nullable R value) {
        ItemStack[] copy = new ItemStack[in.size()];
        for (int i = 0; i < copy.length; i++) copy[i] = in.get(i).copy();
        this.inputs = copy;
        this.recipes = recipes;
        this.choice = choice;
        this.value = value;
        this.set = true;
    }

    public void clear() {
        set = false;
        inputs = null;
        value = null;
    }
}
