package org.overengineer.bettacraft.compat.jade;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.EntityHitResult;
import org.overengineer.bettacraft.compat.info.InfoData;
import org.overengineer.bettacraft.compat.info.InfoLines;
import org.overengineer.bettacraft.compat.info.InfoTarget;
import org.overengineer.bettacraft.compat.info.OverlayProvider;
import org.overengineer.bettacraft.entity.betta.BettaEntity;
import org.overengineer.bettacraft.tank.TankBlock;
import snownee.jade.api.Accessor;
import snownee.jade.api.BlockAccessor;
import snownee.jade.api.EntityAccessor;
import snownee.jade.api.IBlockComponentProvider;
import snownee.jade.api.IEntityComponentProvider;
import snownee.jade.api.ITooltip;
import snownee.jade.api.IWailaClientRegistration;
import snownee.jade.api.config.IPluginConfig;

/** Client side of the Jade integration (PLAN 10, OFFEN 33); the lines come from {@link InfoLines}. */
final class JadeClientTooltips {
    private JadeClientTooltips() {}

    /**
     * M69.5: the details with Jade's "show details" key or while the player sneaks (crouches), as in WTHIT and The One Probe: on
     * Fabric Jade reads the physical Shift key only, so a sneak key on another key showed no details although the hint says "sneak".
     */
    private static boolean details(Accessor<?> accessor) {
        return accessor.showDetails() || accessor.getPlayer() != null && accessor.getPlayer().isShiftKeyDown();
    }

    private static boolean shows() {
        return OverlayProvider.shows(OverlayProvider.Overlay.JADE);
    }

    /** If the view ray hits a tank block but an animal inside the tank is behind the glass, show that animal instead. */
    static Accessor<?> retarget(IWailaClientRegistration reg, Accessor<?> accessor) {
        if (!(accessor instanceof BlockAccessor block) || !(block.getBlock() instanceof TankBlock)) return accessor;
        if (!shows()) return accessor;
        EntityHitResult hit = InfoTarget.inhabitantBehindGlass(accessor.getLevel(), accessor.getPlayer());
        if (hit == null) return accessor;
        return reg.entityAccessor().level(accessor.getLevel()).player(accessor.getPlayer()).hit(hit).entity(hit.getEntity())
                .serverConnected(accessor.isServerConnected()).showDetails(accessor.showDetails()).requireVerification().build();
    }

    static final class Tank implements IBlockComponentProvider {
        static final Tank INSTANCE = new Tank();

        @Override
        public void appendTooltip(ITooltip tooltip, BlockAccessor accessor, IPluginConfig config) {
            if (!shows()) return;
            OverlayProvider.used(OverlayProvider.Overlay.JADE); // M69.5
            net.minecraft.nbt.CompoundTag d = accessor.getServerData().getCompound(InfoData.KEY);
            // M64: the tank's name instead of the block name "Tank"
            net.minecraft.network.chat.Component title = InfoLines.tankTitle(d);
            if (title != null) tooltip.replace(snownee.jade.api.JadeIds.CORE_OBJECT_NAME, snownee.jade.api.theme.IThemeHelper.get().title(title));
            InfoLines.tank(d, details(accessor)).forEach(tooltip::add);
        }

        @Override
        public ResourceLocation getUid() {
            return BettaCraftJadePlugin.TANK;
        }
    }

    /**
     * M69.5: every block of ours but the tank: filters and cabinets, the culture tub, the springs and water devices, the parts of the
     * multiblock filter, the pipes (their role and flow instead of Jade's "Empty 500 mB"), the drain, the energy and fluid stores.
     */
    static final class Block implements IBlockComponentProvider {
        static final Block INSTANCE = new Block();

        @Override
        public void appendTooltip(ITooltip tooltip, BlockAccessor accessor, IPluginConfig config) {
            if (accessor.getBlock() instanceof TankBlock || !InfoData.ours(accessor.getBlockState()) || !shows()) return;
            net.minecraft.nbt.CompoundTag d = accessor.getServerData().getCompound(InfoData.KEY);
            InfoLines.block(accessor.getLevel(), accessor.getPosition(), accessor.getBlockState(), d.isEmpty() ? null : d, details(accessor))
                    .forEach(tooltip::add);
        }

        @Override
        public ResourceLocation getUid() {
            return BettaCraftJadePlugin.BLOCK;
        }
    }

    /** M51: the hired aquarist (synced data only). */
    static final class Aquarist implements IEntityComponentProvider {
        static final Aquarist INSTANCE = new Aquarist();

        @Override
        public void appendTooltip(ITooltip tooltip, EntityAccessor accessor, IPluginConfig config) {
            if (!shows()) return;
            if (accessor.getEntity() instanceof org.overengineer.bettacraft.aquarist.AquaristEntity a) InfoLines.aquarist(a).forEach(tooltip::add);
        }

        @Override
        public ResourceLocation getUid() {
            return BettaCraftJadePlugin.AQUARIST;
        }
    }

    static final class Betta implements IEntityComponentProvider {
        static final Betta INSTANCE = new Betta();

        @Override
        public void appendTooltip(ITooltip tooltip, EntityAccessor accessor, IPluginConfig config) {
            if (!shows()) return;
            if (!(accessor.getEntity() instanceof BettaEntity b)) return;
            InfoLines.betta(b, accessor.getServerData().getCompound(InfoData.KEY), details(accessor)).forEach(tooltip::add);
        }

        @Override
        public ResourceLocation getUid() {
            return BettaCraftJadePlugin.BETTA;
        }
    }

    /** M69.5: every other animal of ours or in a tank (tankmates, frogs, terrarium animals, mobs in glass). */
    static final class Animal implements IEntityComponentProvider {
        static final Animal INSTANCE = new Animal();

        @Override
        public void appendTooltip(ITooltip tooltip, EntityAccessor accessor, IPluginConfig config) {
            if (accessor.getEntity() instanceof BettaEntity || accessor.getEntity() instanceof org.overengineer.bettacraft.aquarist.AquaristEntity || !shows()) return;
            net.minecraft.nbt.CompoundTag d = accessor.getServerData().getCompound(InfoData.KEY);
            if (!d.isEmpty()) InfoLines.animal(d, details(accessor)).forEach(tooltip::add);
        }

        @Override
        public ResourceLocation getUid() {
            return BettaCraftJadePlugin.ANIMAL;
        }
    }
}
