package org.overengineer.bettacraft.datagen;

import java.util.function.BiConsumer;

/**
 * M85 English texts: the population limit per species (tank and pond menu, logs, breeding tab), the aquarist's food maker and rearing
 * tank messages. German in {@code de_de.json}.
 */
final class LangM85 {
    private LangM85() {}

    static void addAll(BiConsumer<String, String> a) {
        // point 10: the aquarist's daily report
        a.accept("message.bettacraft.aquarist.report", "What I lacked yesterday:");
        a.accept("message.bettacraft.aquarist.report.tanks", "%s tanks (%s and more)");
        a.accept("message.bettacraft.aquarist.report.more", "(and %s more: see my menu and the food bench)");
        a.accept("bettacraft.configuration.chatReports", "Chat reports");
        a.accept("bettacraft.configuration.chatReports.tooltip", "What the hired aquarist says in the chat about missing food, water, bags, full chests ...: "
                + "DAILY = one short report a day at work start for all tanks (the first 3 points, the same problem of several tanks once), CHANGES = that "
                + "report only when its problems changed, OFF = none (menu, food bench and monitor still show them). A missing way is said at once, at most "
                + "once a day; the warnings of a tank stay single and immediate.");
        // the population limit
        a.accept("gui.bettacraft.limit.box", "Population limit");
        a.accept("gui.bettacraft.limit.none_short", "none");
        a.accept("gui.bettacraft.limit.tooltip", "Population limit of this species: no new brood while it has this many animals (adults and young), and a brood that hatches gives at most the missing number. Empty: no limit; 0: no breeding. Enter sets it. Animals put in by hand are never refused.");
        a.accept("gui.bettacraft.limit.step_tooltip", "-1 / +1 (Shift: 10); the mouse wheel on the field works too. Below 0 is no limit; + without a limit starts at the number now.");
        a.accept("gui.bettacraft.limit.group_count", "%s animals: %s grown, %s young");
        a.accept("gui.bettacraft.limit.hint", "Click the species again to fold it; click an animal for its details.");
        a.accept("gui.bettacraft.limit.line", "Population limit: %s (now %s)");
        a.accept("gui.bettacraft.limit.line_none", "Population limit: none (now %s)");
        a.accept("gui.bettacraft.limit.pond_count", "%s animals in the pond");
        a.accept("gui.bettacraft.breeding.c.limit", "Below the population limit (%s of %s)");
        a.accept("log.bettacraft.population_limit.set", "%s set the population limit of %s to %s");
        a.accept("log.bettacraft.population_limit.cleared", "%s removed the population limit of %s");
        a.accept("log.bettacraft.population_limit.lost", "%s young of %s did not hatch (population limit %s)");
        // the aquarist
        a.accept("message.bettacraft.aquarist.complaint.maker_full", "A food maker still holds leftovers, but my chests are too full to take them out.");
        a.accept("log.bettacraft.aquarist.complaint.maker_full", "%s: A food maker still holds leftovers, but my chests are too full to take them out.");
        a.accept("message.bettacraft.aquarist.complaint.rearing_limit", "The rearing tank has reached its population limit for these young: they stay where they are.");
        a.accept("log.bettacraft.aquarist.complaint.rearing_limit", "%s: The rearing tank has reached its population limit for these young.");
        a.accept("gui.bettacraft.aquarist.food_missing.chest_room", "room in his chests to empty it");
    }
}
