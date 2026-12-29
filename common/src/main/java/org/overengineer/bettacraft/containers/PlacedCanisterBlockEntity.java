package org.overengineer.bettacraft.containers;

import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponentMap;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import org.overengineer.bettacraft.registry.ModBlockEntities;
import org.overengineer.bettacraft.registry.ModDataComponents;
import org.overengineer.bettacraft.registry.ModItems;

/** M84.2 (F20 d): the water of a placed water canister (kept when it is broken: the item gets it back). */
public class PlacedCanisterBlockEntity extends BlockEntity {
    private int mb;
    private WaterFill.Kind kind = WaterFill.Kind.PLAIN;

    public PlacedCanisterBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.PLACED_CANISTER.get(), pos, state);
    }

    public int water() {
        return mb;
    }

    public WaterFill.Kind kind() {
        return kind;
    }

    public void set(int mb, WaterFill.Kind kind) {
        this.mb = Math.max(0, Math.min(WaterCanisterItem.CAPACITY, mb));
        this.kind = this.mb > 0 ? kind : WaterFill.Kind.PLAIN;
        setChanged();
    }

    /** The canister as an item with this water. */
    public ItemStack asItem() {
        ItemStack s = new ItemStack(ModItems.WATER_CANISTER.get());
        WaterCanisterItem.set(s, mb, kind);
        return s;
    }

    @Override
    protected void applyImplicitComponents(net.minecraft.core.component.DataComponentGetter input) {
        super.applyImplicitComponents(input);
        Integer m = input.get(ModDataComponents.CANISTER_MB.get());
        Integer k = input.get(ModDataComponents.CANISTER_KIND.get());
        WaterFill.Kind[] all = WaterFill.Kind.values();
        set(m == null ? 0 : m, k == null || k < 0 || k >= all.length ? WaterFill.Kind.PLAIN : all[k]);
    }

    @Override
    protected void collectImplicitComponents(DataComponentMap.Builder components) {
        super.collectImplicitComponents(components);
        if (mb > 0) {
            components.set(ModDataComponents.CANISTER_MB.get(), mb);
            components.set(ModDataComponents.CANISTER_KIND.get(), kind.ordinal());
        }
    }

    @Override
    public void removeComponentsFromTag(net.minecraft.world.level.storage.ValueOutput output) {
        output.discard("water");
        output.discard("kind");
    }

    @Override
    protected void saveAdditional(net.minecraft.world.level.storage.ValueOutput output) {
        super.saveAdditional(output);
        output.putInt("water", mb);
        output.putInt("kind", kind.ordinal());
    }

    @Override
    protected void loadAdditional(net.minecraft.world.level.storage.ValueInput input) {
        super.loadAdditional(input);
        WaterFill.Kind[] all = WaterFill.Kind.values();
        int k = input.getIntOr("kind", 0);
        mb = Math.max(0, Math.min(WaterCanisterItem.CAPACITY, input.getIntOr("water", 0)));
        kind = k < 0 || k >= all.length ? WaterFill.Kind.PLAIN : all[k];
    }
}
