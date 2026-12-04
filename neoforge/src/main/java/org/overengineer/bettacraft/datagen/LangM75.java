package org.overengineer.bettacraft.datagen;

import java.util.function.BiConsumer;

/**
 * M75 English texts: the substrate trowel (issue #1): item, tooltips, menu, messages, modes, config, advancement and quest. The
 * German ones are in de_de.json; edit both.
 */
final class LangM75 {
    private LangM75() {}

    static void addAll(BiConsumer<String, String> a) {
        a.accept("item.bettacraft.substrate_trowel", "Substrate Trowel");
        a.accept("info.bettacraft.substrate_trowel", "Sets the substrate of many interior floor blocks at once. Right-click (or hold) on the floor of a tank interior: the area of its mode (1x1, 3x3, 5x5, 9x9, or a fill of the connected floor of the same look) gets the linked blocks, mixed by their weights. Shift + mouse wheel changes the area. Right-click into the air opens its menu: drag up to five blocks from your inventory onto its slots to link them (they stay in your inventory) and set how often each comes. The blocks are taken from your whole inventory; one block covers two floor blocks (a server setting), the rest of a block stays in the trowel as credit. With nothing linked it removes the substrate and gives back what each floor block cost.");
        // tooltips
        a.accept("tooltip.bettacraft.substrate_trowel.mode", "Area: %s");
        a.accept("tooltip.bettacraft.substrate_trowel.empty", "Nothing linked: removes the substrate");
        a.accept("tooltip.bettacraft.substrate_trowel.link", "%s: weight %s (%s%%)");
        a.accept("tooltip.bettacraft.substrate_trowel.credit", "Credit: %2$s %1$s");
        a.accept("tooltip.bettacraft.substrate_trowel.use", "Right-click the interior floor: sets the linked blocks (hold to paint)");
        a.accept("tooltip.bettacraft.substrate_trowel.scroll", "Shift + mouse wheel: the area");
        a.accept("tooltip.bettacraft.substrate_trowel.menu", "Right-click into the air: link blocks and set weights");
        // modes
        a.accept("trowel.bettacraft.mode.one", "1x1");
        a.accept("trowel.bettacraft.mode.three", "3x3");
        a.accept("trowel.bettacraft.mode.five", "5x5");
        a.accept("trowel.bettacraft.mode.nine", "9x9");
        a.accept("trowel.bettacraft.mode.fill", "Fill");
        // the menu
        a.accept("gui.bettacraft.trowel.mode", "Area: %s");
        a.accept("gui.bettacraft.trowel.mode.tooltip", "Click: the next area, shift-click: the one before (in the world: shift + mouse wheel). Fill: every connected floor block of the same look, within the fill area of the server");
        a.accept("gui.bettacraft.trowel.weight_minus", "Less often (shift: by 10)");
        a.accept("gui.bettacraft.trowel.weight_plus", "More often (shift: by 10)");
        a.accept("gui.bettacraft.trowel.hint", "Sets the linked blocks, mixed by weight");
        a.accept("gui.bettacraft.trowel.hint_empty", "Nothing linked: the trowel removes the substrate");
        a.accept("gui.bettacraft.trowel.drag", "Drag blocks from your inventory onto the slots (or shift-click them) to link them; they stay in your inventory. Click a slot with an empty cursor to unlink it.");
        a.accept("gui.bettacraft.trowel.link_this", "Link %s");
        a.accept("gui.bettacraft.trowel.not_substrate", "%s cannot be a substrate (only full blocks without a block entity)");
        a.accept("gui.bettacraft.trowel.slot_empty", "Empty: drop a block here to link it");
        a.accept("gui.bettacraft.trowel.slot_weight", "Weight %s (%s%% of the floor)");
        a.accept("gui.bettacraft.trowel.slot_stock", "In your inventory: %s");
        a.accept("gui.bettacraft.trowel.slot_credit", "Credit in the trowel: %s block");
        a.accept("gui.bettacraft.trowel.slot_remove", "Click with an empty cursor: unlink");
        // messages
        a.accept("message.bettacraft.trowel.set", "%s floor blocks set (%s blocks used)");
        a.accept("message.bettacraft.trowel.partial", "%s of %s set - material missing");
        a.accept("message.bettacraft.trowel.removed", "%s floor blocks cleared (%s blocks back)");
        a.accept("message.bettacraft.trowel.nothing", "The floor already shows that substrate");
        a.accept("message.bettacraft.trowel.nothing_to_remove", "No substrate to remove here");
        a.accept("message.bettacraft.trowel.limited", " (the fill stopped at its %s area)");
        a.accept("message.bettacraft.trowel.mode", "Trowel area: %s");
        a.accept("message.bettacraft.trowel.off", "The substrate trowel is switched off on this server");
        // config
        a.accept("bettacraft.configuration.trowelFloorsPerBlock", "Trowel: floor blocks per block");
        a.accept("bettacraft.configuration.trowelFloorsPerBlock.tooltip", "Substrate trowel: how many floor blocks one block covers (the use is rounded up, the rest stays as credit in the trowel; removing gives back what each floor block cost)");
        a.accept("bettacraft.configuration.trowelFillArea", "Trowel: fill area");
        a.accept("bettacraft.configuration.trowelFillArea.tooltip", "Substrate trowel: a fill stays in a rectangle of this size around the clicked floor block, width x depth, e.g. 64x64 (each 1 to 1024; an invalid value becomes 64x64)");
        // advancement and quest
        a.accept("advancements.bettacraft.substrate_trowel.title", "Broad Strokes");
        a.accept("advancements.bettacraft.substrate_trowel.description", "Lay substrate on 64 or more floor blocks with one click of the substrate trowel");
        a.accept("quest.bettacraft.substrate_trowel.title", "Broad Strokes");
        a.accept("quest.bettacraft.substrate_trowel.desc", "Big tanks need a lot of substrate. The substrate trowel lays it over a whole area at once: link sand, gravel or soil in its menu (right-click into the air), choose the area with shift + mouse wheel and click the floor. Mix several blocks by their weights; one block covers two floor blocks.");
    }
}
