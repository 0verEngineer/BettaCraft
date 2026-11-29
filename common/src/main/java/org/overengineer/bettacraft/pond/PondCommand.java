package org.overengineer.bettacraft.pond;

import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;

/**
 * M71, operators: {@code /bettacraft pond} tells every working pond within 64 blocks (its pump, status, values, devices, the
 * time of its last scan) and the scan and care time of all pond pumps since the start.
 */
public final class PondCommand {
    private PondCommand() {}

    public static LiteralArgumentBuilder<CommandSourceStack> build() {
        return Commands.literal("pond").requires(s -> org.overengineer.bettacraft.util.Perms.has(s, 2)).executes(ctx -> run(ctx.getSource()));
    }

    private static int run(CommandSourceStack src) {
        ServerLevel level = src.getLevel();
        int n = 0;
        for (Ponds.PondView v : Ponds.all(level)) {
            if (!(v instanceof PondPumpBlockEntity be) || net.minecraft.world.phys.Vec3.atCenterOf(be.getBlockPos()).distanceToSqr(src.getPosition()) > 64 * 64) continue;
            n++;
            PondSnapshot s = PondSnapshot.of(be);
            src.sendSuccess(() -> Component.translatable("command.bettacraft.pond.pump", be.getBlockPos().toShortString(), s.scanMicros()), false);
            for (Component c : s.chatLines()) src.sendSuccess(() -> c, false);
        }
        long scans = Math.max(1, PondPumpBlockEntity.scanRuns), cares = Math.max(1, PondPumpBlockEntity.careRuns);
        final int count = n;
        src.sendSuccess(() -> Component.translatable("command.bettacraft.pond.total", count, PondPumpBlockEntity.scanRuns,
                PondPumpBlockEntity.scanNanos / scans / 1000, PondPumpBlockEntity.careRuns, PondPumpBlockEntity.careNanos / cares / 1000), false);
        return n;
    }
}
