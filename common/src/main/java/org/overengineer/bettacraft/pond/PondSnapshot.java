package org.overengineer.bettacraft.pond;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import javax.annotation.Nullable;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import org.overengineer.bettacraft.tank.TankData;

/**
 * M71: everything a pond pump knows of its pond at one moment, for the chat line now and the menu and the info overlays later
 * (server side; a later network payload can carry it as it is).
 */
public record PondSnapshot(BlockPos pump, PondStatus status, @Nullable BlockPos primary, int waterBlocks, int surface, int skySurface,
                           int iceBlocks, int depth, @Nullable BlockPos min, @Nullable BlockPos max, int plants, Map<String, Integer> substrate,
                           float waterTemp, float airTemp, float targetTemp, float quality, float nitrate, float oxygen, float salinity,
                           double levelPct, boolean frozen, boolean raining, int animals, double stocking, boolean crowded, double filterBlocks,
                           int filters, int heaters, int heaterBlocks, int coolerBlocks, int airPumps, int lines, int waterPumps,
                           boolean changer, int sensors, boolean intakeSponge, double oxygenExchange, long scanMicros, int externalFilters,
                           List<TankData.LogEntry> log) {

    public static PondSnapshot of(PondPumpBlockEntity be) {
        PondScan.Result r = be.scan;
        PondData d = be.data;
        PondDevices.Devices dev = be.devices;
        return new PondSnapshot(be.getBlockPos(), be.status, be.primary, r == null ? 0 : r.waterBlocks(), r == null ? 0 : r.surface().length,
                r == null ? 0 : r.skySurface().length, be.iceBlocks, r == null ? 0 : r.depth(), r == null ? null : r.min(), r == null ? null : r.max(),
                r == null ? 0 : r.plants().size(), r == null ? Map.of() : Map.copyOf(r.substrate()), be.waterTemp(), be.airTemp, d.targetTemp,
                d.quality, d.nitrate, d.oxygen, d.salinity, d.levelPct, be.frozen(), be.rainingNow, be.inhabitants.size(), be.stocking, be.crowded,
                be.filterBlocks, dev.filters().size(), dev.heaters(), dev.heaterBlocks(), dev.coolerBlocks(), dev.airPumps().size(), dev.lines().size(),
                dev.waterPumps().size(), dev.changer() != null, dev.sensors().size(), d.intakeSponge, be.oxygenExchange,
                r == null ? 0 : r.nanos() / 1000, dev.externalFilters().size(), List.copyOf(d.log));
    }

    private static String f1(double v) {
        return String.format(Locale.ROOT, "%.1f", v);
    }

    /** The lines the pump says in the chat. */
    public List<Component> chatLines() {
        List<Component> out = new ArrayList<>();
        String key = "message.bettacraft.pond.status." + status.key();
        switch (status) {
            case POND -> {
                out.add(Component.translatable(key, waterBlocks, depth, animals).withStyle(crowded ? ChatFormatting.GOLD : ChatFormatting.AQUA));
                out.add(Component.translatable("message.bettacraft.pond.values", f1(waterTemp), f1(airTemp), Math.round(quality * 100),
                        Math.round(nitrate), Float.isNaN(oxygen) ? "-" : f1(oxygen), f1(salinity), Math.round(levelPct)).withStyle(ChatFormatting.GRAY));
                out.add(Component.translatable("message.bettacraft.pond.devices", filters, heaters, airPumps, lines, Math.round(filterBlocks))
                        .withStyle(ChatFormatting.GRAY));
                if (externalFilters > 0) out.add(Component.translatable("message.bettacraft.pond.external_off", externalFilters).withStyle(ChatFormatting.RED)); // M72
                if (frozen) out.add(Component.translatable("message.bettacraft.pond.frozen").withStyle(ChatFormatting.AQUA));
                if (crowded) out.add(Component.translatable("message.bettacraft.pond.crowded").withStyle(ChatFormatting.GOLD));
            }
            case SECONDARY -> out.add(Component.translatable(key, primary == null ? "?" : primary.getX() + " " + primary.getY() + " " + primary.getZ())
                    .withStyle(ChatFormatting.YELLOW));
            case TOO_BIG -> out.add(Component.translatable(key, org.overengineer.bettacraft.config.ServerConfig.getOr(
                    org.overengineer.bettacraft.config.ServerConfig.POND_MAX_WATER_BLOCKS, 1024)).withStyle(ChatFormatting.YELLOW));
            default -> out.add(Component.translatable(key).withStyle(ChatFormatting.YELLOW));
        }
        return out;
    }
}
