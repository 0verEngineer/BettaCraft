package org.overengineer.bettacraft.aquarist;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import javax.annotation.Nullable;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.pathfinder.Path;
import org.overengineer.bettacraft.tank.TankBlockEntity;
import org.overengineer.bettacraft.util.Places;

/**
 * M80.3 (F0.5): {@code /bettacraft aquarist path}: the way the aquarist would take now (to the place of his current job, else to
 * his workplace) searched afresh and shown to the player for ten seconds with particles: the places he may stand at (white), the
 * way (green when it gets there, red when not) and where it ends; in the chat whether it is complete, how many nodes it has and
 * the search visited, where it ends. The same line goes into the debug log (area {@code aquarist}).
 */
public final class AquaristPathShow {
    /** How long the particles are shown (ticks) and how often they are sent again. */
    static final int SHOW_TICKS = 200, EVERY = 10;

    private record Show(UUID viewer, List<BlockPos> way, Set<BlockPos> spots, boolean complete, long until) {}

    private static final Map<UUID, Show> SHOWS = new HashMap<>();

    private AquaristPathShow() {}

    /** Searches the way of {@code npc} now and shows it to {@code viewer}; returns the search (null: nowhere to go). */
    @Nullable
    public static AquaristPaths.Result show(ServerLevel level, AquaristEntity npc, ServerPlayer viewer) {
        AquaristWork.Job job = npc.currentJob();
        Component where;
        Set<BlockPos> spots;
        if (job != null && npc.target(level, job) != null) {
            BlockPos t = npc.target(level, job);
            spots = npc.spotsFor(level, job, t);
            TankBlockEntity c = job.atWorkplace() ? null : AquaristWork.tank(level, npc, job.tank());
            where = c != null ? Places.tank(c) : Places.of(t);
        } else if (npc.workplace() != null) {
            spots = AquaristPaths.spotsAt(level, npc, npc.workplace());
            where = Places.of(npc.workplace());
        } else {
            viewer.sendSystemMessage(Component.translatable("message.bettacraft.aquarist.path.nowhere", npc.getName()).withStyle(ChatFormatting.GRAY));
            return null;
        }
        AquaristPaths.Result r = AquaristPaths.find(level, npc, spots);
        List<BlockPos> way = new ArrayList<>();
        Path p = r.path();
        if (p != null) for (int i = 0; i < p.getNodeCount(); i++) way.add(p.getNodePos(i));
        SHOWS.put(npc.getUUID(), new Show(viewer.getUUID(), way, spots, r.complete(), level.getGameTime() + SHOW_TICKS));
        String from = Places.coords(npc.blockPosition().getX(), npc.blockPosition().getY(), npc.blockPosition().getZ());
        String end = Places.coords(r.end().getX(), r.end().getY(), r.end().getZ());
        Component line = r.complete()
                ? Component.translatable("message.bettacraft.aquarist.path.complete", npc.getName(), where, r.nodes(), r.visited(), r.spots(), from)
                : Component.translatable("message.bettacraft.aquarist.path.none", npc.getName(), where, end, r.visited(), r.spots(), from);
        viewer.sendSystemMessage(line.copy().withStyle(r.complete() ? ChatFormatting.GREEN : ChatFormatting.RED));
        org.overengineer.bettacraft.debug.LogArea.AQUARIST.info("path diagnosis of {} ({}) from {} to {}: {}, {} nodes, {} visited{}, {} places, ends at {}",
                npc.logName(), npc.getUUID(), from, where.getString(), r.complete() ? "complete" : "NO WAY", r.nodes(), r.visited(),
                r.retried() ? " (also with the bigger search)" : "", r.spots(), end);
        return r;
    }

    static void tick(ServerLevel level, AquaristEntity npc) {
        if (SHOWS.isEmpty() || npc.tickCount % EVERY != 0) return;
        Show s = SHOWS.get(npc.getUUID());
        if (s == null) return;
        ServerPlayer viewer = level.getServer().getPlayerList().getPlayer(s.viewer());
        if (viewer == null || viewer.level() != level || level.getGameTime() > s.until()) {
            SHOWS.remove(npc.getUUID());
            return;
        }
        for (BlockPos p : s.spots()) send(level, viewer, ParticleTypes.END_ROD, p, 1, 0.0);
        ParticleOptions way = s.complete() ? ParticleTypes.HAPPY_VILLAGER : ParticleTypes.FLAME;
        for (BlockPos p : s.way()) send(level, viewer, way, p, 2, 0.15);
        if (!s.way().isEmpty()) send(level, viewer, s.complete() ? ParticleTypes.TOTEM_OF_UNDYING : ParticleTypes.ANGRY_VILLAGER, s.way().getLast(), 3, 0.2);
    }

    private static void send(ServerLevel level, ServerPlayer to, ParticleOptions type, BlockPos p, int n, double spread) {
        level.sendParticles(to, type, true, false, p.getX() + 0.5, p.getY() + 0.3, p.getZ() + 0.5, n, spread, 0.1, spread, 0.0);
    }
}
