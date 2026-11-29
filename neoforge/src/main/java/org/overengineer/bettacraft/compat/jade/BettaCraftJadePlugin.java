package org.overengineer.bettacraft.compat.jade;

import net.minecraft.resources.Identifier;
import org.overengineer.bettacraft.BettaCraft;
import org.overengineer.bettacraft.entity.betta.BettaEntity;
import org.overengineer.bettacraft.tank.TankBlock;
import org.overengineer.bettacraft.tank.TankBlockEntity;
import snownee.jade.api.IWailaClientRegistration;
import snownee.jade.api.IWailaCommonRegistration;
import snownee.jade.api.IWailaPlugin;
import snownee.jade.api.WailaPlugin;

/**
 * Jade integration (optional, PLAN 10): only loaded by Jade itself, so the mod runs without it. Server providers
 * collect the data (tank: temperature, water, animals, nest; betta: health, stage, genotype), client providers draw it.
 * M69.5: every other block of ours and every other animal go through one provider each ({@code InfoData.block} / {@code animal}),
 * the same as in WTHIT and The One Probe.
 */
@WailaPlugin(BettaCraft.MOD_ID)
public class BettaCraftJadePlugin implements IWailaPlugin {
    public static final Identifier TANK = BettaCraft.id("tank");
    public static final Identifier BETTA = BettaCraft.id("betta");
    /** M69.5: every block of ours but the tank (filters, cabinets, devices, pipes ...); the old uid of the filter lines. */
    public static final Identifier BLOCK = BettaCraft.id("filter");
    /** M69.5: every animal but the betta and the aquarist. */
    public static final Identifier ANIMAL = BettaCraft.id("animal");
    /** M51: the hired aquarist. */
    public static final Identifier AQUARIST = BettaCraft.id("hired_aquarist");

    @Override
    public void register(IWailaCommonRegistration registration) {
        registration.registerBlockDataProvider(JadeServerData.Tank.INSTANCE, TankBlockEntity.class);
        registration.registerEntityDataProvider(JadeServerData.Betta.INSTANCE, BettaEntity.class);
        registration.registerBlockDataProvider(JadeServerData.Block.INSTANCE, net.minecraft.world.level.block.Block.class); // M69.5
        registration.registerEntityDataProvider(JadeServerData.Animal.INSTANCE, net.minecraft.world.entity.Entity.class); // M69.5
        // M69.5 (26.x): no fluid or energy view of Jade's on our blocks (JadeHideStorage)
        registration.registerFluidStorage(new JadeHideStorage<snownee.jade.api.view.FluidView.Data, snownee.jade.api.view.FluidView>(), net.minecraft.world.level.block.Block.class);
        registration.registerEnergyStorage(new JadeHideStorage<snownee.jade.api.view.EnergyView.Data, snownee.jade.api.view.EnergyView>(), net.minecraft.world.level.block.Block.class);
    }

    @Override
    public void registerClient(IWailaClientRegistration registration) {
        registration.registerBlockComponent(JadeClientTooltips.Tank.INSTANCE, TankBlock.class);
        registration.registerEntityComponent(JadeClientTooltips.Betta.INSTANCE, BettaEntity.class);
        registration.registerEntityComponent(JadeClientTooltips.Aquarist.INSTANCE, org.overengineer.bettacraft.aquarist.AquaristEntity.class); // M51
        registration.registerBlockComponent(JadeClientTooltips.Block.INSTANCE, net.minecraft.world.level.block.Block.class); // M69.5
        registration.registerEntityComponent(JadeClientTooltips.Animal.INSTANCE, net.minecraft.world.entity.Entity.class); // M69.5
        registration.registerFluidStorageClient(new JadeHideStorage<snownee.jade.api.view.FluidView.Data, snownee.jade.api.view.FluidView>()); // M69.5 (26.x)
        registration.registerEnergyStorageClient(new JadeHideStorage<snownee.jade.api.view.EnergyView.Data, snownee.jade.api.view.EnergyView>());
        // M66: Jade's own fluid view (the tank's and the pipes' fluid connections as 'Water 12 mB' / 'Empty 500 mB') comes after
        // every provider whatever their priority, so it is taken out once the whole tooltip is collected; also when another overlay
        // carries our lines (overlay.provider): the line is wrong in every overlay (a pass-through connection, not stored water)
        registration.addTooltipCollectedCallback((box, accessor) -> {
            // M69.5: on every block of ours, and Jade's energy bar too: water and energy are our own lines, only while sneaking
            if (accessor instanceof snownee.jade.api.BlockAccessor b && org.overengineer.bettacraft.compat.info.InfoData.ours(b.getBlockState())) {
                box.getTooltip().remove(snownee.jade.api.JadeIds.UNIVERSAL_FLUID_STORAGE);
                box.getTooltip().remove(snownee.jade.api.JadeIds.UNIVERSAL_ENERGY_STORAGE);
                // M71 part D: a pond plant says its stage itself (young, grown, flowering), not Jade's "Growth: Mature" of its age
                if (b.getBlock() instanceof org.overengineer.bettacraft.pond.plants.PondPlantBlock) box.getTooltip().remove(snownee.jade.api.JadeIds.MC_CROP_PROGRESS);
            }
        });
        // looking through the glass at an animal shows the animal, not the tank block
        registration.addRayTraceCallback((hit, accessor, original) -> JadeClientTooltips.retarget(registration, accessor));
    }
}
