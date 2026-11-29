package org.overengineer.bettacraft.compat.wthit;

import mcp.mobius.waila.api.IBlockAccessor;
import mcp.mobius.waila.api.IBlockComponentProvider;
import mcp.mobius.waila.api.IClientRegistrar;
import mcp.mobius.waila.api.IEntityAccessor;
import mcp.mobius.waila.api.IEntityComponentProvider;
import mcp.mobius.waila.api.IPluginConfig;
import mcp.mobius.waila.api.ITargetRedirector;
import mcp.mobius.waila.api.ITooltip;
import mcp.mobius.waila.api.IWailaClientPlugin;
import net.minecraft.world.phys.EntityHitResult;
import org.overengineer.bettacraft.compat.info.InfoData;
import org.overengineer.bettacraft.compat.info.InfoLines;
import org.overengineer.bettacraft.compat.info.InfoTarget;
import org.overengineer.bettacraft.compat.info.OverlayProvider;
import org.overengineer.bettacraft.entity.betta.BettaEntity;
import org.overengineer.bettacraft.tank.TankBlock;

/**
 * WTHIT integration, client side: the lines of {@link InfoLines}; sneaking shows the details like Jade. M69.5: every other block of
 * ours and every other animal through one provider each, the same as in Jade and The One Probe.
 */
public final class WthitClientPlugin implements IWailaClientPlugin {
    @Override
    public void register(IClientRegistrar registrar) {
        registrar.body(new Tank(), TankBlock.class);
        registrar.head(new Tank(), TankBlock.class, 5000); // M64: the tank's name instead of the block name (after the core name)
        registrar.body(new Block(), net.minecraft.world.level.block.Block.class); // M69.5
        // M69.5: before anything is drawn, drop WTHIT's fluid and energy data on our blocks: the server's block does not reach the
        // client's reader, which kept the first tank's "Water 12K/12K mB" bar and drew it on every block of ours after it
        registrar.head(new NoBars(), net.minecraft.world.level.block.Block.class, 0);
        registrar.body(new Betta(), BettaEntity.class);
        registrar.body(new Aquarist(), org.overengineer.bettacraft.aquarist.AquaristEntity.class); // M51
        registrar.body(new Animal(), net.minecraft.world.entity.Entity.class); // M69.5
        // looking through the glass at an animal shows the animal, not the tank block
        registrar.redirect(new Tank(), TankBlock.class);
    }

    private static boolean shows() {
        return OverlayProvider.shows(OverlayProvider.Overlay.WTHIT);
    }

    private static boolean details(net.minecraft.world.entity.player.Player player) {
        return player != null && player.isShiftKeyDown();
    }

    static final class Tank implements IBlockComponentProvider {
        @Override
        public ITargetRedirector.Result redirect(ITargetRedirector redirect, IBlockAccessor accessor, IPluginConfig config) {
            if (!shows()) return redirect.toSelf();
            EntityHitResult hit = InfoTarget.inhabitantBehindGlass(accessor.getLevel(), accessor.getPlayer());
            return hit == null ? redirect.toSelf() : redirect.to(hit);
        }

        @Override
        public void appendHead(ITooltip tooltip, IBlockAccessor accessor, IPluginConfig config) {
            if (!shows()) return;
            net.minecraft.network.chat.Component title = InfoLines.tankTitle(accessor.getData().raw().getCompoundOrEmpty(InfoData.KEY));
            if (title != null) tooltip.setLine(mcp.mobius.waila.api.WailaConstants.OBJECT_NAME_TAG,
                    mcp.mobius.waila.api.IWailaConfig.get().getFormatter().blockName(title.getString()));
        }

        @Override
        public void appendBody(ITooltip tooltip, IBlockAccessor accessor, IPluginConfig config) {
            if (!shows()) return;
            OverlayProvider.used(OverlayProvider.Overlay.WTHIT); // M69.5
            InfoLines.tank(accessor.getData().raw().getCompoundOrEmpty(InfoData.KEY), details(accessor.getPlayer())).forEach(tooltip::addLine);
        }
    }

    /** M69.5: no fluid or energy bar of WTHIT on our blocks (water and energy are our own lines, while sneaking). */
    static final class NoBars implements IBlockComponentProvider {
        @Override
        public void appendHead(ITooltip tooltip, IBlockAccessor accessor, IPluginConfig config) {
            if (!InfoData.ours(accessor.getBlockState())) return;
            accessor.getData().invalidate(mcp.mobius.waila.api.data.FluidData.TYPE);
            accessor.getData().invalidate(mcp.mobius.waila.api.data.EnergyData.TYPE);
        }
    }

    /** M69.5: every block of ours but the tank (filters, cabinets, devices, pipes, the parts of the multiblock filter, the drain). */
    static final class Block implements IBlockComponentProvider {
        @Override
        public void appendBody(ITooltip tooltip, IBlockAccessor accessor, IPluginConfig config) {
            if (accessor.getBlock() instanceof TankBlock || !InfoData.ours(accessor.getBlockState()) || !shows()) return;
            net.minecraft.nbt.CompoundTag d = accessor.getData().raw().getCompoundOrEmpty(InfoData.KEY);
            // M69.5: WTHIT sends server data only for block entities; a light or heat mat says "No power" from the client's tank state
            d = InfoData.clientBlock(accessor.getWorld(), accessor.getPosition(), accessor.getBlockState(), d.isEmpty() ? null : d);
            InfoLines.block(accessor.getWorld(), accessor.getPosition(), accessor.getBlockState(), d, details(accessor.getPlayer()))
                    .forEach(tooltip::addLine);
        }
    }

    /** M51: the hired aquarist (synced data only). */
    static final class Aquarist implements IEntityComponentProvider {
        @Override
        public void appendBody(ITooltip tooltip, IEntityAccessor accessor, IPluginConfig config) {
            if (!shows()) return;
            if (accessor.getEntity() instanceof org.overengineer.bettacraft.aquarist.AquaristEntity a) InfoLines.aquarist(a).forEach(tooltip::addLine);
        }
    }

    static final class Betta implements IEntityComponentProvider {
        @Override
        public void appendBody(ITooltip tooltip, IEntityAccessor accessor, IPluginConfig config) {
            if (!shows()) return;
            if (!(accessor.getEntity() instanceof BettaEntity b)) return;
            InfoLines.betta(b, accessor.getData().raw().getCompoundOrEmpty(InfoData.KEY), details(accessor.getPlayer())).forEach(tooltip::addLine);
        }
    }

    /** M69.5: every other animal of ours or in a tank (tankmates, frogs, terrarium animals, mobs in glass). */
    static final class Animal implements IEntityComponentProvider {
        @Override
        public void appendBody(ITooltip tooltip, IEntityAccessor accessor, IPluginConfig config) {
            if (accessor.getEntity() instanceof BettaEntity || accessor.getEntity() instanceof org.overengineer.bettacraft.aquarist.AquaristEntity || !shows()) return;
            net.minecraft.nbt.CompoundTag d = accessor.getData().raw().getCompoundOrEmpty(InfoData.KEY);
            if (!d.isEmpty()) InfoLines.animal(d, details(accessor.getPlayer())).forEach(tooltip::addLine);
        }
    }
}
