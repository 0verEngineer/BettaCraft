package org.overengineer.bettacraft.gametest;

import org.overengineer.bettacraft.gametest.framework.GameTestFailure;
import static org.overengineer.bettacraft.gametest.HiredAquaristGameTests.betta;
import static org.overengineer.bettacraft.gametest.HiredAquaristGameTests.chest;
import static org.overengineer.bettacraft.gametest.HiredAquaristGameTests.cleanup;
import static org.overengineer.bettacraft.gametest.HiredAquaristGameTests.floor;
import static org.overengineer.bettacraft.gametest.HiredAquaristGameTests.home;
import static org.overengineer.bettacraft.gametest.HiredAquaristGameTests.npc;
import static org.overengineer.bettacraft.gametest.HiredAquaristGameTests.player;
import static org.overengineer.bettacraft.gametest.HiredAquaristGameTests.put;
import static org.overengineer.bettacraft.gametest.HiredAquaristGameTests.run;
import static org.overengineer.bettacraft.gametest.HiredAquaristGameTests.tank;

import java.util.List;
import org.overengineer.bettacraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import org.overengineer.bettacraft.gametest.framework.GameTestHolder;
import org.overengineer.bettacraft.gametest.framework.PrefixGameTestTemplate;
import org.overengineer.bettacraft.BettaCraft;
import org.overengineer.bettacraft.aquarist.AquaristEntity;
import org.overengineer.bettacraft.aquarist.AquaristTask;
import org.overengineer.bettacraft.aquarist.AquaristWork;
import org.overengineer.bettacraft.registry.ModItems;
import org.overengineer.bettacraft.tank.TankBlockEntity;
import org.overengineer.bettacraft.util.Places;

/**
 * M69.5 point 6: an aquarist does not fill the chat with problems he solves himself (hungry animals while his feeding is on, food
 * is at hand and the tank is his and reachable): he says them only when they stay unsolved for a day, or at once when he cannot
 * solve them (no food, the task off, the tank out of reach), and the same warning of a tank at most once a day. The messages
 * name the tank: {@code "Team 3" (x, y, z)}, without a name {@code (x, y, z)}.
 */
@GameTestHolder(BettaCraft.MOD_ID)
@PrefixGameTestTemplate(false)
public final class AquaristMessageGameTests {
    private static final String EMPTY = "empty_32x10x32";

    private AquaristMessageGameTests() {}

    private static void check(boolean ok, String what) {
        if (!ok) throw new GameTestFailure(what);
    }

    /** A tank of the player with a hungry betta whose feeding is not due (he fed it a moment ago, the betta still feels it). */
    private static TankBlockEntity hungryTank(GameTestHelper h, ServerPlayer sp, int x, int z, long seed) {
        TankBlockEntity c = tank(h, x, z, sp.getUUID());
        betta(h, c, seed).health().feedPoorly(4);
        c.getTank().setAquaristDone(AquaristTask.FEED.id(), Long.MAX_VALUE / 4);
        check(AquaristWork.warnings(h.getLevel(), c, 2).contains("hungry"), "the betta is hungry: " + AquaristWork.warnings(h.getLevel(), c, 2));
        return c;
    }

    private static long count(AquaristEntity npc, TankBlockEntity c, String w) {
        return npc.warningsSaid.stream().filter(k -> k.equals(c.getTank().id() + "|" + w)).count();
    }

    /** The text of the last thing he said: its key and the place it names (the first argument). */
    private static String[] lastSaid(AquaristEntity npc) {
        Component said = npc.lastSaid;
        check(said != null && said.getContents() instanceof TranslatableContents, "he said something: " + said);
        TranslatableContents tc = (TranslatableContents) said.getContents();
        Object place = tc.getArgs().length > 0 ? tc.getArgs()[0] : null;
        return new String[]{tc.getKey(), place instanceof Component pc ? pc.getString() : String.valueOf(place)};
    }

    /** Hungry animals, food in the chest, feeding on: not a word, also after several looks; a day unsolved: once, then not again. */
    @GameTest(template = EMPTY, batch = "bettacraft_m695_quiet", timeoutTicks = 200)
    public static void quietWhileTheTeamSolvesIt(GameTestHelper h) {
        floor(h);
        home(h);
        ServerPlayer sp = player(h);
        try {
            TankBlockEntity c = hungryTank(h, sp, 10, 4, 69501);
            put(chest(h), new ItemStack(ModItems.BETTA_PELLETS.get(), 16));
            AquaristEntity npc = npc(h, sp);
            check(AquaristWork.teamSolves(h.getLevel(), npc, c, "hungry"), "food at hand, feeding on: he solves it");
            for (int i = 0; i < 3; i++) run(h, npc, AquaristWork.Kind.TEND, c);
            check(npc.warningsSaid.isEmpty(), "nothing said while he is on it: " + npc.warningsSaid);
            check(!npc.reported().containsKey(c.getTank().id()), "no open warning: " + npc.reported());
            // a day later it is still not solved: now he says it, once
            npc.ageWarnings(AquaristEntity.UNSOLVED_REPORT_TICKS);
            run(h, npc, AquaristWork.Kind.TEND, c);
            run(h, npc, AquaristWork.Kind.TEND, c);
            check(count(npc, c, "hungry") == 1, "a day unsolved: said once " + npc.warningsSaid);
            h.succeed();
        } finally {
            cleanup(h, sp.getUUID());
        }
    }

    /**
     * What he cannot solve he says at once and once: no food at all, the feeding switched off for the tank; the message names
     * the tank (name and coordinates). Cleared and back within the day: not again.
     */
    @GameTest(template = EMPTY, batch = "bettacraft_m695_unsolvable", timeoutTicks = 200)
    public static void reportsWhatTheTeamCannotSolve(GameTestHelper h) {
        floor(h);
        home(h);
        ServerPlayer sp = player(h);
        try {
            TankBlockEntity a = hungryTank(h, sp, 10, 4, 69502);
            a.getTank().setName("Team 3");
            TankBlockEntity b = hungryTank(h, sp, 10, 12, 69503);
            AquaristEntity npc = npc(h, sp);
            // no food anywhere
            check(!AquaristWork.teamSolves(h.getLevel(), npc, a, "hungry"), "no food: he cannot solve it");
            run(h, npc, AquaristWork.Kind.TEND, a);
            run(h, npc, AquaristWork.Kind.TEND, a);
            check(count(npc, a, "hungry") == 1, "no food: said once " + npc.warningsSaid);
            String[] said = lastSaid(npc);
            check("message.bettacraft.aquarist.warning".equals(said[0]), "the warning: " + said[0]);
            check(Places.label("Team 3", a.getBlockPos().getX(), a.getBlockPos().getY(), a.getBlockPos().getZ()).equals(said[1]),
                    "the tank by name and coordinates: " + said[1]);
            // cleared (reported set empty: the betta ate) and back the same day: not said again
            npc.reported().remove(a.getTank().id());
            run(h, npc, AquaristWork.Kind.TEND, a);
            check(count(npc, a, "hungry") == 1, "back within the day: not again " + npc.warningsSaid);
            // food now, but the feeding is switched off for the other tank: he says it, naming it by its coordinates
            put(chest(h), new ItemStack(ModItems.BETTA_PELLETS.get(), 16));
            npc.setMayDo(b.getTank().id(), AquaristTask.FEED, false);
            check(!AquaristWork.teamSolves(h.getLevel(), npc, b, "hungry"), "feeding off: he cannot solve it");
            run(h, npc, AquaristWork.Kind.TEND, b);
            check(count(npc, b, "hungry") == 1, "feeding off: said once " + npc.warningsSaid);
            check(Places.coords(b.getBlockPos().getX(), b.getBlockPos().getY(), b.getBlockPos().getZ()).equals(lastSaid(npc)[1]),
                    "an unnamed tank by its coordinates: " + lastSaid(npc)[1]);
            h.succeed();
        } finally {
            cleanup(h, sp.getUUID());
        }
    }

    /**
     * "I can't get to the tank ..." names the tank (name and coordinates, or the coordinates), once a day per tank; a tank he
     * does not get to is no longer one he solves himself.
     */
    @GameTest(template = EMPTY, batch = "bettacraft_m695_unreachable", timeoutTicks = 200)
    public static void unreachableNamesTheTank(GameTestHelper h) {
        floor(h);
        home(h);
        ServerPlayer sp = player(h);
        try {
            TankBlockEntity a = hungryTank(h, sp, 10, 4, 69504);
            a.getTank().setName("Team 3");
            TankBlockEntity b = tank(h, 10, 12, sp.getUUID());
            put(chest(h), new ItemStack(ModItems.BETTA_PELLETS.get(), 16));
            AquaristEntity npc = npc(h, sp);
            check(AquaristWork.teamSolves(h.getLevel(), npc, a, "hungry"), "reachable: he solves it");
            npc.complainUnreachable(h.getLevel(), a);
            String[] said = lastSaid(npc);
            check("message.bettacraft.aquarist.complaint.unreachable_tank".equals(said[0]), "the complaint: " + said[0]);
            check(("\"Team 3\" " + Places.coords(a.getBlockPos().getX(), a.getBlockPos().getY(), a.getBlockPos().getZ())).equals(said[1]),
                    "name and coordinates: " + said[1]);
            int n = npc.said;
            npc.complainUnreachable(h.getLevel(), a);
            check(npc.said == n, "once a day per tank");
            npc.complainUnreachable(h.getLevel(), b);
            check(npc.said == n, "another tank the same day: not said again (M85 F24 b: a missing way once a day in total)");
            check(Places.coords(b.getBlockPos().getX(), b.getBlockPos().getY(), b.getBlockPos().getZ()).equals(lastSaid(npc)[1]),
                    "without a name the coordinates: " + lastSaid(npc)[1]);
            check(!AquaristWork.teamSolves(h.getLevel(), npc, a, "hungry"), "out of reach: he cannot solve it");
            run(h, npc, AquaristWork.Kind.TEND, a);
            check(count(npc, a, "hungry") == 1 && List.copyOf(npc.reported().get(a.getTank().id())).contains("hungry"), "said at once: " + npc.warningsSaid);
            h.succeed();
        } finally {
            cleanup(h, sp.getUUID());
        }
    }
}
