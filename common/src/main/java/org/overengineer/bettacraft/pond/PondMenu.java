package org.overengineer.bettacraft.pond;

import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import org.overengineer.bettacraft.network.TankViewPayload;
import org.overengineer.bettacraft.platform.network.PacketDistributor;
import org.overengineer.bettacraft.registry.ModMenus;

/**
 * M71 part D: the pond menu at the pond pump (no slots). Everything it shows comes from a {@link PondMenuView} that the server
 * sends while the menu is open and only when it changed (through the tank's view payload); its actions go through the tank's
 * action payload to {@link PondActions}. It only opens at a pond device (the pump), never by clicking the water.
 */
public class PondMenu extends AbstractContainerMenu {
    private static final int SYNC_INTERVAL = 10;
    /** How far from the pump (or from its water) the menu stays open. */
    public static final double REACH = 10.0;

    private final BlockPos pumpPos;
    private final Player player;
    @Nullable
    private final PondPumpBlockEntity pump;
    @Nullable
    private CompoundTag lastSent;
    private int syncCooldown;
    @Nullable
    private PondMenuView view;

    /** Client constructor. */
    public PondMenu(int id, Inventory inv, RegistryFriendlyByteBuf buf) {
        this(id, inv, buf.readBlockPos(), null);
    }

    /** Server constructor. */
    public PondMenu(int id, Inventory inv, PondPumpBlockEntity pump) {
        this(id, inv, pump.getBlockPos(), pump);
    }

    private PondMenu(int id, Inventory inv, BlockPos pos, @Nullable PondPumpBlockEntity pump) {
        super(ModMenus.POND.get(), id);
        this.pumpPos = pos;
        this.player = inv.player;
        this.pump = pump;
    }

    public BlockPos pumpPos() {
        return pumpPos;
    }

    @Nullable
    public PondPumpBlockEntity pump() {
        return pump;
    }

    @Nullable
    public PondMenuView view() {
        return view;
    }

    public void acceptView(PondMenuView v) {
        view = v;
    }

    /** Forces a view update in the next tick (after an action). */
    public void requestSync() {
        syncCooldown = 0;
    }

    @Override
    public void broadcastChanges() {
        super.broadcastChanges();
        if (pump == null || !(player instanceof ServerPlayer sp)) return;
        if (--syncCooldown > 0) return;
        syncCooldown = SYNC_INTERVAL;
        if (!stillValid(player)) return;
        CompoundTag tag = PondMenuView.build(sp, pump);
        if (!tag.equals(lastSent)) {
            lastSent = tag;
            PacketDistributor.sendToPlayer(sp, new TankViewPayload(containerId, tag));
        }
    }

    @Override
    public boolean stillValid(Player player) {
        if (pump == null) return true;
        if (pump.isRemoved() || player.level() != pump.getLevel()) return false;
        if (player.distanceToSqr(net.minecraft.world.phys.Vec3.atCenterOf(pumpPos)) <= REACH * REACH) return true;
        PondScan.Result r = pump.scan;
        if (r == null || r.min() == null) return false;
        return new net.minecraft.world.phys.AABB(r.min().getX(), r.min().getY(), r.min().getZ(), r.max().getX() + 1, r.max().getY() + 1, r.max().getZ() + 1)
                .inflate(6).contains(player.position());
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        return ItemStack.EMPTY;
    }
}
