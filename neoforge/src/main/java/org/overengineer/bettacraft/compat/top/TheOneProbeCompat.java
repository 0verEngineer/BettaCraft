package org.overengineer.bettacraft.compat.top;

import java.util.List;
import java.util.function.Function;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.EntityHitResult;
import org.overengineer.bettacraft.BettaCraft;
import org.overengineer.bettacraft.compat.info.InfoData;
import org.overengineer.bettacraft.compat.info.InfoLines;
import org.overengineer.bettacraft.compat.info.InfoTarget;
import org.overengineer.bettacraft.compat.info.OverlayProvider;
import org.overengineer.bettacraft.entity.betta.BettaEntity;
import org.overengineer.bettacraft.tank.TankBlock;
import mcjty.theoneprobe.api.IProbeHitData;
import mcjty.theoneprobe.api.IProbeHitEntityData;
import mcjty.theoneprobe.api.IProbeInfo;
import mcjty.theoneprobe.api.IProbeInfoEntityProvider;
import mcjty.theoneprobe.api.IProbeInfoProvider;
import mcjty.theoneprobe.api.ITheOneProbe;
import mcjty.theoneprobe.api.ProbeMode;

/**
 * The One Probe integration (optional, PLAN 10, M8): the same information as the Jade plugin, built by
 * {@link InfoData}/{@link InfoLines}. TOP asks on the server, so the lines are built there and sent as components.
 * Only touched after {@code ModList.isLoaded("theoneprobe")} ({@link #register}). M69.5: every other block of ours and every
 * other animal through one call each ({@link InfoData#block} / {@link InfoData#animal}), the same as in Jade and WTHIT.
 */
public final class TheOneProbeCompat implements Function<ITheOneProbe, Void> {
    public static final String MOD_ID = "theoneprobe";

    @Override
    public Void apply(ITheOneProbe probe) {
        probe.registerProvider(new Blocks());
        probe.registerEntityProvider(new Animals());
        // M52 (1.21.11): The One Probe 1.21.11_neo-13.0.0 crashes the client when it draws its own fluid bar (it asks for the
        // block atlas by its pre-1.21.9 id): no fluid bar of TOP on our blocks, our own lines show the water anyway (M66 on
        // 1.21.1 switches it off for the tank and the pipes only; here it stays off for every block of the mod)
        probe.registerProbeConfigProvider(new mcjty.theoneprobe.api.IProbeConfigProvider() {
            @Override
            public void getProbeConfig(mcjty.theoneprobe.api.IProbeConfig config, Player player, Level world, Entity entity, IProbeHitEntityData data) {
            }

            @Override
            public void getProbeConfig(mcjty.theoneprobe.api.IProbeConfig config, Player player, Level world, BlockState state, IProbeHitData data) {
                // also when another overlay carries our lines, and for the pipes (their connection is a pass-through, not stored water)
                // M69.5: on every block of ours neither TOP's tank gauge nor its energy bar: water and energy are our own lines, while sneaking
                if (InfoData.ours(state)) {
                    config.showTankSetting(mcjty.theoneprobe.api.IProbeConfig.ConfigMode.NOT);
                    config.setTankMode(0);
                    config.setRFMode(0);
                }
            }
        });
        // looking through the glass at an animal shows the animal, not the tank block
        probe.registerBlockDisplayOverride((mode, info, player, level, state, data) -> {
            // M69.5: a bundle of pipes is called so (TOP's header named it after the item it drops: "Glass Pipe")
            // M79.9: so are the culture jars set down on a block (TOP named them after the jar a pick-block gives: "Infusoria Culture")
            if ((state.getBlock() instanceof org.overengineer.bettacraft.plumbing.PipeBundleBlock || state.getBlock() instanceof org.overengineer.bettacraft.food.CultureJarsBlock)
                    && OverlayProvider.shows(OverlayProvider.Overlay.TOP)) {
                IProbeInfo head = info.horizontal();
                head.item(org.overengineer.bettacraft.plumbing.PipeBundleBlock.pipeItem(true)); // 1.21.11: the clone item of a bundle needs the player's pick
                IProbeInfo names = head.vertical();
                names.mcText(state.getBlock().getName().copy().withStyle(ChatFormatting.WHITE));
                names.mcText(Component.literal("Bettacraft").withStyle(ChatFormatting.BLUE, ChatFormatting.ITALIC));
                return true;
            }
            if (!(state.getBlock() instanceof TankBlock)) return false;
            if (!OverlayProvider.shows(OverlayProvider.Overlay.TOP)) return false;
            EntityHitResult hit = InfoTarget.inhabitantBehindGlass(level, player);
            if (hit == null) {
                // M64: the tank's name instead of the block name "Tank" (the icon and the mod name as in TOP's own header)
                if (!(level instanceof ServerLevel server)) return false;
                Component title = InfoLines.tankTitle(tankData(server, data.getPos()));
                if (title == null) return false;
                IProbeInfo head = info.horizontal();
                head.item(new net.minecraft.world.item.ItemStack(state.getBlock().asItem())); // 1.21.11: getCloneItemStack is protected
                IProbeInfo names = head.vertical();
                names.mcText(title.copy().withStyle(ChatFormatting.WHITE));
                names.mcText(Component.literal("Bettacraft").withStyle(ChatFormatting.BLUE, ChatFormatting.ITALIC));
                return true;
            }
            Entity e = hit.getEntity();
            IProbeInfo head = info.horizontal();
            head.entity(e);
            IProbeInfo names = head.vertical();
            names.mcText(e.getDisplayName().copy().withStyle(ChatFormatting.WHITE));
            names.mcText(Component.literal(modName(e)).withStyle(ChatFormatting.BLUE, ChatFormatting.ITALIC));
            entity(info, mode, player, e);
            return true;
        });
        return null;
    }

    /** M76 (U7): the tank data of the last probe (the header and the lines of one probe asked for it twice in the same tick). */
    private static java.lang.ref.WeakReference<ServerLevel> lastLevel = new java.lang.ref.WeakReference<>(null);
    private static long lastPos, lastTick = Long.MIN_VALUE;
    private static net.minecraft.nbt.CompoundTag lastTank;

    /** {@link InfoData#tank} once per level, position and tick (TOP calls its providers on the server thread). */
    static synchronized net.minecraft.nbt.CompoundTag tankData(ServerLevel level, net.minecraft.core.BlockPos pos) {
        long tick = level.getGameTime();
        if (level != lastLevel.get() || pos.asLong() != lastPos || tick != lastTick) {
            lastTank = InfoData.tank(level, pos);
            lastLevel = new java.lang.ref.WeakReference<>(level);
            lastPos = pos.asLong();
            lastTick = tick;
        }
        return lastTank;
    }

    /** The name of the mod of {@code e} (TOP's own header shows it). */
    private static String modName(Entity e) {
        String ns = net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE.getKey(e.getType()).getNamespace();
        return ns.equals(BettaCraft.MOD_ID) ? "Bettacraft" : ns.equals("minecraft") ? "Minecraft" : ns;
    }

    private static void add(IProbeInfo info, List<Component> lines) {
        for (Component c : lines) info.mcText(c);
    }

    /** Our lines of an entity: the betta, the aquarist or another animal (ours or in a tank). */
    private static void entity(IProbeInfo info, ProbeMode mode, Player player, Entity e) {
        if (e instanceof BettaEntity b) add(info, InfoLines.betta(b, InfoData.betta(b), details(mode, player)));
        else if (e instanceof org.overengineer.bettacraft.aquarist.AquaristEntity a) add(info, InfoLines.aquarist(a));
        else add(info, InfoLines.animal(InfoData.animal(e), details(mode, player)));
    }

    /**
     * M67.5: the details with TOP's extended mode or while the player sneaks. TOP's default ({@code needsProbe = 3}) gives the
     * extended mode only with a probe: its server turns a sneaking player's request without one back into NORMAL, so the
     * hint "sneak for details" did nothing. Sneaking is synced to the server, and TOP asks again every few hundred ms.
     */
    static boolean details(ProbeMode mode, Player player) {
        return mode != ProbeMode.NORMAL || player != null && player.isShiftKeyDown();
    }

    /** The tank and every other block of ours. */
    static final class Blocks implements IProbeInfoProvider {
        @Override
        public Identifier getID() {
            return BettaCraft.id("blocks");
        }

        @Override
        public void addProbeInfo(ProbeMode mode, IProbeInfo info, Player player, Level level, BlockState state, IProbeHitData data) {
            if (!(level instanceof ServerLevel server) || !InfoData.ours(state)) return;
            if (!OverlayProvider.shows(OverlayProvider.Overlay.TOP)) return;
            if (state.getBlock() instanceof TankBlock) {
                if (InfoTarget.inhabitantBehindGlass(level, player) != null) return; // the display override shows the animal
                OverlayProvider.used(OverlayProvider.Overlay.TOP); // M69.5
                add(info, InfoLines.tank(tankData(server, data.getPos()), details(mode, player)));
                return;
            }
            add(info, InfoLines.block(level, data.getPos(), state, InfoData.block(server, data.getPos()), details(mode, player)));
        }
    }

    static final class Animals implements IProbeInfoEntityProvider {
        @Override
        public String getID() {
            return BettaCraft.id("betta").toString();
        }

        @Override
        public void addProbeEntityInfo(ProbeMode mode, IProbeInfo info, Player player, Level level, Entity entity, IProbeHitEntityData data) {
            if (OverlayProvider.shows(OverlayProvider.Overlay.TOP)) entity(info, mode, player, entity);
        }
    }
}
