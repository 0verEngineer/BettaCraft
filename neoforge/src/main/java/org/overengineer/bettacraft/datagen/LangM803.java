package org.overengineer.bettacraft.datagen;

import java.util.function.BiConsumer;

/**
 * M80.3 English texts: the hired aquarist finds his way (complaints with the place, the path diagnosis), water sources near his
 * workplace, bottles for small tanks, the feeder alarm of the waypoints. The German ones are in de_de.json; edit both.
 */
final class LangM803 {
    private LangM803() {}

    static void addAll(BiConsumer<String, String> a) {
        a.accept("message.bettacraft.aquarist.complaint.unreachable_tank_from", "I can't get to the tank %s (no way from %s).");
        a.accept("message.bettacraft.aquarist.complaint.unreachable_workplace_from", "I can't get to my workplace at %s (no way from %s).");
        a.accept("message.bettacraft.aquarist.complaint.unreachable_chest_from", "I can't get to my chest at %s (no way from %s).");
        a.accept("message.bettacraft.aquarist.complaint.unreachable_water_from", "I can't get to the water at %s (no way from %s).");
        a.accept("message.bettacraft.aquarist.complaint.no_water_fresh", "I find no water for the water change: put a water block, a reservoir or a pipe right next to my breeding basin at %s, or have a water source within %s blocks of it.");
        a.accept("log.bettacraft.aquarist.complaint.no_water_fresh", "%s: no water for the water change (none next to the breeding basin and no water source near it).");
        a.accept("message.bettacraft.aquarist.complaint.no_water_salt", "The tank %s needs salt water: I find none in a reservoir or pipe right next to my breeding basin at %s (tap water does not do for salt and brackish tanks).");
        a.accept("log.bettacraft.aquarist.complaint.no_water_salt", "%s: no salt water for the water change (a reservoir or pipe with water of this salinity next to the breeding basin).");
        a.accept("log.bettacraft.aquarist.water_bottle", "%s changed %s bottle of water (%s mB)");
        a.accept("log.bettacraft.aquarist.water_bottles", "%s changed %s bottles of water (%s mB)");
        a.accept("message.bettacraft.aquarist.basin_unreachable", "I find no way to the breeding basin at %s from where I stand %s. Is there a way (doors, ladders, stairs) and room to stand next to it?");
        a.accept("message.bettacraft.aquarist.path.complete", "%s: way to %s found: %s steps, %s nodes searched, %s places to stand (from %s)");
        a.accept("message.bettacraft.aquarist.path.none", "%s: no way to %s: the search ends at %s after %s nodes, %s places to stand (from %s)");
        a.accept("message.bettacraft.aquarist.path.nowhere", "%s has no job and no workplace to go to.");
        a.accept("message.bettacraft.aquarist.path.none_near", "No aquarist of yours within 64 blocks.");
        a.accept("message.bettacraft.aquarist.path.not_aquarist", "That is not a hired aquarist.");
        a.accept("waypoint.bettacraft.alarm.feeder_low", "feeder nearly empty");
    }
}
