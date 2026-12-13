package org.overengineer.bettacraft.datagen;

import java.util.function.BiConsumer;

/** M80 English texts: the tank divider (item, tooltips, information, messages, quest). The German ones are in de_de.json; edit both. */
final class LangM80 {
    private LangM80() {}

    static void addAll(BiConsumer<String, String> a) {
        a.accept("item.bettacraft.tank_divider", "Tank Divider");
        a.accept("tooltip.bettacraft.tank_divider.usage", "Right-click a tank's glass near an edge: separates the tank at the seam behind that edge, or joins two separated tanks");
        a.accept("tooltip.bettacraft.tank_divider.animals", "Separating needs a tank without animals");
        a.accept("info.bettacraft.tank_divider", "Puts two tanks of the same glass right next to each other. Right-click a tank's glass near an edge (the outer quarter of a face): the seam to the tank block behind that edge is meant, outlined while you hold the divider (red: separates, green: joins). A click separates the whole plane of the tank there, so it becomes two tanks with a glass wall between them: the water is shared by volume, plants, substrate, decoration and devices stay where they are. Only a tank without animals (fish, small animals, eggs and young) can be separated. The same click on a separated seam joins the two tanks again (same glass and style). Blocks placed later at a separated plane never join across it. It is not used up.");
        a.accept("message.bettacraft.tank_divider.edge", "Click near an edge of the glass: the seam behind that edge is meant");
        a.accept("message.bettacraft.tank_divider.no_seam", "There is no tank block behind that edge");
        a.accept("message.bettacraft.tank_divider.animals", "Take the animals out first: only a tank without animals, eggs and young can be separated");
        a.accept("message.bettacraft.tank_divider.still_one", "The tank stays connected around that seam, so it cannot be separated there");
        a.accept("message.bettacraft.tank_divider.separated", "Separated: two tanks now");
        a.accept("message.bettacraft.tank_divider.joined", "Joined: one tank now");
        a.accept("message.bettacraft.tank_divider.other_glass", "Only tanks of the same glass in the same style can be joined");
        a.accept("message.bettacraft.tank_divider.scale", "These tanks have different interior scales and cannot be joined");
        a.accept("quest.bettacraft.tank_divider.title", "Side by Side");
        a.accept("quest.bettacraft.tank_divider.desc", "Tank blocks of the same glass always join. To keep two tanks right next to each other, craft a tank divider and right-click the glass near the edge where they meet: the seam is outlined red before you click, and the tank becomes two. Clicking a separated seam (green) joins them again.");
    }
}
