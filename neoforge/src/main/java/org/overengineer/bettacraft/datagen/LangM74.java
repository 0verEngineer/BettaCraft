package org.overengineer.bettacraft.datagen;

import java.util.function.BiConsumer;

/**
 * M74 English texts: the roles of the pond pump's sides (filter lines through pipes, a bundle with both lanes) and the water
 * features (spout, waterfall stone, garden fountain). The German ones are in de_de.json; edit both.
 */
final class LangM74 {
    private LangM74() {}

    static void addAll(BiConsumer<String, String> a) {
        // the blocks
        a.accept("block.bettacraft.water_spout", "Water Spout");
        a.accept("block.bettacraft.waterfall_stone", "Waterfall Stone");
        a.accept("block.bettacraft.garden_fountain", "Garden Fountain");
        a.accept("tooltip.bettacraft.water_spout.usage", "Set on the pond's wall: fed by a pipe, it arcs a jet of water into the pond. Right-click with a block to disguise it");
        a.accept("tooltip.bettacraft.waterfall_stone.usage", "Water runs over its front lip into the pond; steps of them make a cascade. Right-click with a block to disguise it");
        a.accept("tooltip.bettacraft.garden_fountain.usage", "Stands in the pond: fed by a pipe from below or the side, it sprays upwards");
        a.accept("info.bettacraft.water_spout", "A water feature for a pond. Set it on the wall at the edge of the pond (it faces out of the wall you click) and join a pipe to its back, top or bottom: from a pond pump side with the role \"water feature\" (pipe wrench or the pump's menu) or from the outlet of the pond's multiblock filter. Its jet arcs into the pond one or two blocks out; while it runs it adds a little oxygen to the pond (more with more flow) and the pump needs a little more FE. Without water, power or a pond in front of it, it stands dry.");
        a.accept("info.bettacraft.waterfall_stone", "A water feature for a pond: water runs over its front lip and falls into the pond. Join a pipe to its back or bottom (a pond pump side \"water feature\" or a multiblock filter's outlet). Place more of them as steps, each one lower and one further out (the next one up to four blocks below in the column in front): a cascade; every further stone adds half the oxygen of the first, up to three times. Water must reach the pond at the end. A stone that another one feeds from above gets a notch in its back rim, so the water falls into its channel.");
        a.accept("info.bettacraft.garden_fountain", "A water feature standing in a pond: place it in the pond's water (on a pillar in a deep pond) and feed it with a pipe from below or the side: a pond pump side \"water feature\" or a multiblock filter's outlet. Its jet rises above the surface, stronger with more flow, and falls back in four arcs; it adds one and a half times the oxygen of a spout.");
        a.accept("subtitles.bettacraft.block.water_spout.splash", "Water spout splashes");
        a.accept("subtitles.bettacraft.block.waterfall_stone.rush", "Waterfall rushes");
        a.accept("subtitles.bettacraft.block.garden_fountain.splash", "Fountain splashes");
        // the pump's sides
        a.accept("gui.bettacraft.pond.face_role.off", "Off (plain line)");
        a.accept("gui.bettacraft.pond.face_role.to_filter", "To filter");
        a.accept("gui.bettacraft.pond.face_role.from_filter", "From filter");
        a.accept("gui.bettacraft.pond.face_role.feature", "Water feature");
        a.accept("gui.bettacraft.pond.face_role.off.tooltip", "A plain line: air pumps, water pumps, the water change controller and multiblock filters touching its pipes work for the pond");
        a.accept("gui.bettacraft.pond.face_role.to_filter.tooltip", "The supply to a multiblock filter's inlet (a pipe bundle here carries the supply and the return)");
        a.accept("gui.bettacraft.pond.face_role.from_filter.tooltip", "The return from a multiblock filter's outlet (a pipe bundle here carries the supply and the return)");
        a.accept("gui.bettacraft.pond.face_role.feature.tooltip", "Feeds the water features on its pipes (spouts, waterfall stones, fountains); each needs a little FE");
        a.accept("gui.bettacraft.pond.face_short.off", "off");
        a.accept("gui.bettacraft.pond.face_short.to_filter", "to filter");
        a.accept("gui.bettacraft.pond.face_short.from_filter", "from filter");
        a.accept("gui.bettacraft.pond.face_short.feature", "feature");
        a.accept("gui.bettacraft.pond.face_button", "%s: %s");
        a.accept("gui.bettacraft.pond.face_dir.north", "N");
        a.accept("gui.bettacraft.pond.face_dir.east", "E");
        a.accept("gui.bettacraft.pond.face_dir.south", "S");
        a.accept("gui.bettacraft.pond.face_dir.west", "W");
        a.accept("gui.bettacraft.pond.face_dir.up", "Up");
        a.accept("gui.bettacraft.pond.face_dir.down", "Down");
        a.accept("gui.bettacraft.pond.face_tooltip", "Pump side %s: %s (%s line(s) at it). Click: next role, shift-click: the one before.");
        a.accept("message.bettacraft.pond.face_role", "Pump side %s: %s");
        // the devices tab
        a.accept("gui.bettacraft.pond.dev.mb_filter_no_return", "Multiblock filter at %s: its return does not come back to the pond (an outlet into the pond, a line to a \"from filter\" side or a water feature)");
        a.accept("gui.bettacraft.pond.dev.mb_filter_no_supply", "Multiblock filter at %s: its supply does not come from the pond (an inlet in the pond, on the pump or a line to a \"to filter\" side)");
        a.accept("gui.bettacraft.pond.dev.lane_wrong", "A filter line at side %s (%s) runs the wrong way: it does nothing");
        a.accept("gui.bettacraft.pond.dev.lane_unset", "A filter line at side %s (%s): give the side the role \"to filter\" or \"from filter\"");
        a.accept("gui.bettacraft.pond.dev.feature_by_pump", "the pump");
        a.accept("gui.bettacraft.pond.dev.feature_by_filter", "a filter");
        a.accept("gui.bettacraft.pond.dev.feature_running", "%s (fed by %s): runs with %s mB/t");
        a.accept("gui.bettacraft.pond.dev.feature_idle", "%s (fed by %s): waits for water");
        a.accept("gui.bettacraft.pond.dev.feature_not_at_pond", "%s (fed by %s): its water does not fall into this pond");
        a.accept("gui.bettacraft.pond.dev.feature_no_power", "%s (fed by %s): the pump lacks FE for it");
        a.accept("gui.bettacraft.pond.dev.feature_no_water", "%s (fed by %s): no water (pond too low, or the filter does not pump)");
        a.accept("gui.bettacraft.pond.dev.feature_off", "%s (fed by %s): water features are switched off");
        a.accept("gui.bettacraft.pond.dev.features_total", "Water features: %s of %s run, oxygen +%s, %s FE/t from the pump");
        // overlays
        a.accept("jade.bettacraft.pond.sides", "Pump sides: %s");
        a.accept("jade.bettacraft.pond.side", "%s %s (%s)");
        a.accept("jade.bettacraft.pond.lanes_wrong", "%s filter line(s) at a side of the wrong role");
        a.accept("jade.bettacraft.pond.filter_issues", "%s multiblock filter(s) with only one way to the pond");
        a.accept("jade.bettacraft.pond.features", "Water features: %s of %s run, oxygen +%s");
        a.accept("jade.bettacraft.pond.features_no_power", "Not enough FE for the water features");
        a.accept("jade.bettacraft.water_feature.running", "Runs: %s mB/t from %s");
        a.accept("jade.bettacraft.water_feature.idle", "Dry: no pond pump or filter feeds it");
        a.accept("jade.bettacraft.water_feature.not_at_pond", "Its water does not fall into its pond");
        a.accept("jade.bettacraft.water_feature.no_power", "The pond pump lacks FE for it");
        a.accept("jade.bettacraft.water_feature.no_water", "No water: the pond is too low or its filter does not pump");
        a.accept("jade.bettacraft.water_feature.off", "Switched off (features.ponds.waterFeatures)");
        a.accept("jade.bettacraft.water_feature.source.pump", "the pond pump");
        a.accept("jade.bettacraft.water_feature.source.filter", "a multiblock filter");
        a.accept("jade.bettacraft.water_feature.source.none", "nothing");
        a.accept("jade.bettacraft.water_feature.pump", "Pond pump at %s");
        a.accept("jade.bettacraft.water_feature.cascade", "Step %s of a cascade");
        // config
        a.accept("bettacraft.configuration.waterFeatureOxygen", "Water feature oxygen");
        a.accept("bettacraft.configuration.blockNaturalSpawns", "No natural spawns in ponds");
        a.accept("bettacraft.configuration.blockNaturalSpawns.tooltip", "No mob spawns by itself (natural spawning and world generation) in the water of a working pond or on its surface, so no wild fish, squid, drowned or other mod's predator joins the pond. Spawn eggs, buckets, tubs, bags, breeding, spawners and commands still work");
        a.accept("bettacraft.configuration.waterFeatureOxygen.tooltip", "Oxygen exchange a running water feature adds to its pond at full flow (a fountain 1.5 times, each further stone of a cascade half of it; the pump itself adds 6, an air stone 30)");
        a.accept("bettacraft.configuration.waterFeatureFlow", "Water feature flow");
        a.accept("bettacraft.configuration.waterFeatureFlow.tooltip", "mB per tick a water feature needs for its full effect (a pump line shares its pipe's rate among its features)");
        a.accept("bettacraft.configuration.waterFeatureFe", "Water feature FE");
        a.accept("bettacraft.configuration.waterFeatureFe.tooltip", "FE per tick the pond pump needs for each water feature it feeds (only with power.costs on); features fed by a multiblock filter run on its own pump");
        // quest
        a.accept("quest.bettacraft.water_features.title", "Splashing Water");
        a.accept("quest.bettacraft.water_features.desc", "Give your pond a water spout, a waterfall stone or a garden fountain. Feed it from a pond pump side set to \"water feature\" (pipe wrench or the pump's menu) or from the outlet of the pond's multiblock filter: the splashing water adds a little oxygen. The filter itself can stand away from the pond: run its supply and return through pipes, or one pipe bundle, to the pump's \"to filter\" and \"from filter\" sides.");
    }
}
