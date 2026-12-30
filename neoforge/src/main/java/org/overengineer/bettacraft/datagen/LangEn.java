package org.overengineer.bettacraft.datagen;

import java.util.function.BiConsumer;
import org.overengineer.bettacraft.genetics.BettaColorTable;

/** English texts (en_us is generated from this; de_de.json is maintained by hand, LangCompletenessTest checks it). */
final class LangEn {
    /** Vanilla woods: id, English name (de_de: same keys by hand). */
    static final String[][] WOODS = {{"oak", "Oak"}, {"spruce", "Spruce"}, {"birch", "Birch"}, {"jungle", "Jungle"}, {"acacia", "Acacia"},
            {"dark_oak", "Dark Oak"}, {"mangrove", "Mangrove"}, {"cherry", "Cherry"}, {"bamboo", "Bamboo"}, {"crimson", "Crimson"},
            {"warped", "Warped"}};

    private LangEn() {}

    static void addAll(BiConsumer<String, String> out) {
        // M84.2: the entity names are kept for their plurals (LangM842.wantsNames, at the end)
        java.util.Map<String, String> entityNames = new java.util.TreeMap<>();
        BiConsumer<String, String> a = (k, v) -> {
            if (k.startsWith("entity.bettacraft.") && k.indexOf('.', "entity.bettacraft.".length()) < 0) entityNames.put(k, v);
            out.accept(k, v);
        };
        LangM14.addAll(a); // M14
        LangM15.addAll(a); // M15
        LangM18.addAll(a); // M18
        LangM19.addAll(a); // M19
        LangM20.addAll(a); // M20
        LangM215.addAll(a); // M21.5
        LangM216.addAll(a); // M21.6
        LangM217.addAll(a); // M21.7
        LangM218.addAll(a); // M21.8
        LangM221.addAll(a); // M22.1
        LangM223.addAll(a); // M22.3
        LangM224.addAll(a); // M22.4
        LangM23.addAll(a); // M23
        LangM24.addAll(a); // M24
        LangM25.addAll(a); // M25
        LangM25b.addAll(a); // M25 part b
        LangM25c.addAll(a); // M25 part c
        LangM25d.addAll(a); // M25 part d
        LangM26.addAll(a); // M26 part a
        LangM26b.addAll(a); // M26 part b
        LangM27.addAll(a); // M27
        LangM28c.addAll(a); // M28 part c
        LangM281.addAll(a); // M28.1
        LangM29.addAll(a); // M29 part a
        LangM29b.addAll(a); // M29 part b
        LangM29c.addAll(a); // M29 part c
        LangM29d.addAll(a); // M29 part d
        LangM291.addAll(a); // M29.1
        LangM30.addAll(a); // M30 part a
        LangM31.addAll(a); // M31 part a
        LangM31b.addAll(a); // M31 part b
        LangM31c.addAll(a); // M31 part c
        LangM31d.addAll(a); // M31 part d
        LangM32a.addAll(a); // M32 part a
        LangM32b.addAll(a); // M32 part b
        LangM32c.addAll(a); // M32 part c
        LangM32d.addAll(a); // M32 part d
        LangM45.addAll(a); // M45: advancements and quests
        LangM47.addAll(a); // M47: aquarist villager, ram forms, frog breeding
        LangM48.addAll(a); // M48: tetra and cory forms, bronze cory, panda garra, reef animals, clownfish larvae
        LangM49.addAll(a); // M49: sump, refugium, calcium reactor; the brackish water theme
        LangM50.addAll(a); // M50: care on the road (Create contraptions, airships), sloshing water
        LangM51.addAll(a); // M51: the hired aquarist
        LangM53.addAll(a); // M53: tank users, alarm waypoint switches, map mods
        LangM56.addAll(a); // M56: terrarium plants
        LangM62Menu.addAll(a); // M62 part 4: the tank menu (small shoals)
        LangM62b.addAll(a); // M62 parts 2 and 3: the shared cabinet spring, the external filter below the tank
        LangM33c.addAll(a); // M33 part c
        LangM33d.addAll(a); // M33 part d
        LangM331.addAll(a); // M33.1
        LangM35a.addAll(a); // M35 part a
        LangM35b.addAll(a); // M35 part b
        LangM36.addAll(a); // M36
        LangM37.addAll(a); // M37
        LangM38.addAll(a); // M38
        LangM39a.addAll(a); // M39 part a
        LangM39b.addAll(a); // M39 part b
        LangM39c.addAll(a); // M39 part c
        LangM40a.addAll(a); // M40 part a
        LangM40b.addAll(a); // M40 part b
        LangM40c.addAll(a); // M40 part c
        LangM41.addAll(a); // M41
        LangM44.addAll(a); // M44
        LangM66.addAll(a); // M66
        LangM67.addAll(a); // M67
        LangM68.addAll(a); // M68
        LangM68b.addAll(a); // M68 part B
        LangM71.addAll(a); // M71 part A: ponds
        LangM69.addAll(a); // M69
        LangM71Fish.addAll(a); // M71 part b: the pond fish
        LangM71Plants.addAll(a); // M71 part C: pond plants
        LangM71Menu.addAll(a); // M71 part D: the pond menu, overlays
        LangM72Pond.addAll(a); // M72 point 10: ponds on the multiblock filter, the pond heater and cooler segments
        LangM73.addAll(a); // M73: the update check
        LangM74.addAll(a); // M74: pump sides, water features
        LangM75.addAll(a); // M75: the substrate trowel
        LangM80.addAll(a); // M80: the tank divider
        LangM803.addAll(a); // M80.3: the hired aquarist finds his way, water sources, bottles
        LangM805.addAll(a); // M80.5: the recipe viewers (the fertilizer maker's page)
        LangM795Cab.addAll(a); // M79.5: the cabinets under a tank as one group
        LangM796Misc.addAll(a); // M79.6: the minimum render distance of small animals, the last water of a tank
        LangM796Cab.addAll(a); // M79.6: 2 heaters per external filter of the cabinet group
        LangM796Cult.addAll(a); // M79.6: culture jars set down on a block
        LangM81.addAll(a); // M81: new species and the behaviour of the animals
        LangM821.addAll(a); // M82.1: the status marks of the animal lists
        LangM84.addAll(a); // M84: larva tub, food sizes, the aquarist and food, the food bench, handbook settings
        LangM841.addAll(a); // M84.1: hay infusion, the aquarist makes food himself, plant chest
        LangM842.addAll(a); // M84.2: salt containers, protein food, plain water, top-up, food messages, doors
        LangM85.addAll(a); // M85: the population limit, the aquarist's food maker and rearing tank messages
        a.accept("itemGroup.bettacraft", "Bettacraft");
        a.accept("block.bettacraft.tank", "Tank");
        a.accept("block.bettacraft.tank.with_glass", "%s Tank");
        a.accept("block.bettacraft.interior_floor", "Interior Floor");
        a.accept("block.bettacraft.interior_wall", "Interior Wall");
        a.accept("block.bettacraft.feeder", "Aquarium Feeder");
        a.accept("block.bettacraft.tank_light", "Aquarium Light");
        a.accept("entity.bettacraft.betta", "Betta");
        a.accept("item.bettacraft.betta_bucket", "Bucket of Betta");
        a.accept("item.bettacraft.fish_bag", "Fish Bag");
        a.accept("item.bettacraft.fish_bag.filled", "Fish Bag (%s)");
        a.accept("item.bettacraft.betta_spawn_egg", "Betta Spawn Egg");
        a.accept("item.bettacraft.swamp_water_bottle", "Bottle of Swamp Water");
        a.accept("item.bettacraft.betta_pellets", "Betta Pellets");
        a.accept("item.bettacraft.mosquito_larvae", "Mosquito Larvae");
        a.accept("item.bettacraft.heater_small", "Small Aquarium Heater");
        a.accept("item.bettacraft.heater_medium", "Medium Aquarium Heater");
        a.accept("item.bettacraft.heater_large", "Large Aquarium Heater");

        // M11: tank styles, glass in the overlays, mirror stick
        a.accept("block.bettacraft.tank.clean", "Clear Glass Tank");
        a.accept("tooltip.bettacraft.tank.style", "Style: %s");
        a.accept("gui.bettacraft.tank.style.textured", "textured");
        a.accept("gui.bettacraft.tank.style.clean", "clear, no texture");
        a.accept("jade.bettacraft.tank.glass", "Glass: %s (%s)");
        a.accept("item.bettacraft.mirror_stick", "Mirror Stick");
        a.accept("tooltip.bettacraft.mirror_stick", "Hold it up in front of a tank: male bettas that see it flare at their reflection");
        a.accept("info.bettacraft.mirror_stick", "Hold the mirror stick in either hand and look at a male betta (up to 6 blocks, also through the glass): it flares at its reflection, holds still and shows the mirror its side (bettas see sideways).\nMirror training: a male that flared at the mirror during the last day gets ready for a bubble nest a little faster (server config, 1.25x by default).\nCraft: glass pane, iron nugget and stick, one above the other.");
        a.accept("gui.bettacraft.breeding.cond.mirror", "~ Male trained at the mirror (gets ready faster)");
        a.accept("jade.bettacraft.betta.trained", "Trained at the mirror");
        a.accept("advancements.bettacraft.mirror.title", "Mirror, Mirror");
        a.accept("advancements.bettacraft.mirror.description", "Make a male betta flare at a mirror stick");
        a.accept("bettacraft.configuration.connectedGlass", "Connected glass");
        a.accept("bettacraft.configuration.connectedGlass.tooltip", "Connected glass textures on textured tanks: the frame of the glass texture only along the outer edges of the whole tank (off: every block shows its own frame)");
        a.accept("bettacraft.configuration.tankEdgeWidth", "Tank edge width");
        a.accept("bettacraft.configuration.tankEdgeWidth.tooltip", "Width of the dark edge lines along the outer edges of a tank, in pixels (1/16 block): 0 = no edge lines, otherwise 0.1 to 1");
        a.accept("bettacraft.configuration.mirrorReadinessBonus", "Mirror training bonus");
        a.accept("bettacraft.configuration.mirrorReadinessBonus.tooltip", "Mirror training: a male that flared at a mirror stick during the last in-game day gets ready for a nest this many times faster (1 = no bonus, the mirror is then purely cosmetic)");
        a.accept("tooltip.bettacraft.tank", "Aquarium block. Place several of the same glass next to each other to build a larger tank.");
        a.accept("tooltip.bettacraft.heater.capacity", "Heats up to %s water blocks");
        a.accept("tooltip.bettacraft.heater.usage", "Place it inside the tank interior (heats while under water) or put it into an external filter or an under-cabinet");

        // M4: external filter, cabinet, sounds
        a.accept("block.bettacraft.external_filter", "External Filter");
        a.accept("block.bettacraft.cabinet", "Aquarium Cabinet");
        a.accept("block.bettacraft.cabinet.with_wood", "%s Aquarium Cabinet");
        a.accept("tooltip.bettacraft.external_filter.usage", "Place it next to a tank or into a cabinet under the tank. Cleans the water, holds two heaters or coolers.");
        a.accept("tooltip.bettacraft.external_filter.no_heaters", "No heaters inside");
        a.accept("tooltip.bettacraft.cabinet", "Put a tank on it. Holds an external filter and nine stacks; the feeder takes food from it.");
        a.accept("message.bettacraft.filter.full", "Both slots of this filter are taken");
        a.accept("gui.bettacraft.filter.heaters_hint", "Two heaters or coolers of any size");
        a.accept("gui.bettacraft.cabinet.filter", "Filter");
        a.accept("gui.bettacraft.cabinet.heaters", "Heaters / coolers");
        a.accept("gui.bettacraft.tank.filters", "Filters: %s");
        a.accept("gui.bettacraft.tank.filter_state", "%s outside (devices: %s), %s inside");
        a.accept("gui.bettacraft.tank.legacy_heaters", "%s heater(s) left in the old slots (left): take out or attach a filter");
        a.accept("log.bettacraft.heaters_moved", "%s heater(s) moved from the old tank slots into the filter");
        a.accept("subtitles.bettacraft.block.filter.running", "Filter bubbles");
        a.accept("subtitles.bettacraft.block.tank.fill", "Tank filled");
        a.accept("subtitles.bettacraft.block.tank.drain", "Tank drained");
        a.accept("jade.bettacraft.filter.tank", "Pumps into: %s");
        a.accept("jade.bettacraft.filter.tank_unnamed", "Pumps into the tank");
        a.accept("jade.bettacraft.filter.no_tank", "Not attached to a tank");
        a.accept("jade.bettacraft.filter.heaters", "Heaters: %s (%s water blocks)");
        a.accept("jade.bettacraft.cabinet.filter", "Filter: %s heater(s)");
        a.accept("jade.bettacraft.cabinet.no_filter", "No filter");
        a.accept("jade.bettacraft.cabinet.storage", "Storage: %s items");
        a.accept("jade.bettacraft.tank.filters", "Filters: %s outside, %s inside");

        // M3: interior, substrate, equipment and decoration
        a.accept("block.bettacraft.heater_segment", "Aquarium Heater");
        a.accept("block.bettacraft.filter_segment", "Internal Filter");
        a.accept("item.bettacraft.internal_filter", "Internal Filter");
        a.accept("tooltip.bettacraft.internal_filter.usage", "Place it inside the tank interior; the outlet with the water jet faces you");
        a.accept("item.bettacraft.decor_castle", "Mini Castle");
        a.accept("item.bettacraft.decor_shipwreck", "Shipwreck");
        a.accept("item.bettacraft.decor_dino_skull", "Dinosaur Skull");
        a.accept("item.bettacraft.decor_volcano", "Volcano");
        a.accept("item.bettacraft.decor_driftwood", "Driftwood");
        a.accept("item.bettacraft.decor_stones", "River Stones");
        a.accept("item.bettacraft.decor_moss_ball", "Moss Ball");
        a.accept("item.bettacraft.decor_hammock", "Betta Hammock");
        a.accept("item.bettacraft.decor_almond_leaf", "Indian Almond Leaf");
        a.accept("item.bettacraft.decor_cave", "Rock Cave");
        a.accept("item.bettacraft.interior_chest", "Tank interior (%s/%s)");
        a.accept("tooltip.bettacraft.decor.size", "Size: %sx%s, %s high (blocks, = tank pixels at scale 16)");
        a.accept("tooltip.bettacraft.decor.usage", "Places a structure facing you, in the tank interior or anywhere in the world");
        a.accept("message.bettacraft.decor.missing", "Decoration structure %s is missing");
        a.accept("message.bettacraft.decor.no_room", "Not enough room for this decoration here");
        a.accept("message.bettacraft.decor.blocked", "Something is in the way");
        a.accept("message.bettacraft.equipment.interior_only", "Place it inside a tank interior (shift + right-click a tank with an empty hand)");
        a.accept("message.bettacraft.equipment.no_room", "Needs a free space of %sx%sx%s blocks here");
        a.accept("message.bettacraft.substrate.invalid", "%s cannot be used as substrate");
        a.accept("message.bettacraft.interior.preparing", "Preparing the tank interior...");
        a.accept("message.bettacraft.interior.preparing_progress", "Preparing the tank interior... %s%%");
        a.accept("message.bettacraft.interior.no_sleep", "You cannot sleep or set a spawn point inside a tank");
        a.accept("gui.bettacraft.interior.size", "Interior %sx%sx%s, scale %s (1 block = %s px)");
        a.accept("gui.bettacraft.interior.not_built", "Not created yet - enter it once to build");
        a.accept("gui.bettacraft.interior.blocks", "Blocks shown: %s of max. %s");
        a.accept("gui.bettacraft.interior.blocks_unknown", "Blocks shown: -");
        a.accept("gui.bettacraft.interior.limit", "Render limit reached: not everything is shown");
        a.accept("gui.bettacraft.interior.substrate", "Substrate: %s floor blocks");
        a.accept("gui.bettacraft.interior.heaters", "Heaters inside: %s (%s blocks in water)");
        a.accept("gui.bettacraft.interior.heaters_dry", "+%s dry");
        a.accept("gui.bettacraft.interior.filters", "Internal filters: %s, floating plants: %s");
        a.accept("gui.bettacraft.interior.decor", "Decoration (hover for details)");
        a.accept("gui.bettacraft.interior.hint_enter", "Enter: shift + right-click. Leave: sneak + look up");
        a.accept("gui.bettacraft.interior.hint_substrate", "Substrate: shift + right-click floor");
        a.accept("tooltip.bettacraft.fish_bag.empty", "Right-click a small fish to catch it. Holds the fish and 100 mB of water.");
        a.accept("tooltip.bettacraft.betta.sex_shape", "%s, %s");
        a.accept("tooltip.bettacraft.betta.colors", "Body %s, fins %s");
        a.accept("tooltip.bettacraft.betta.pattern", "Pattern: %s");
        a.accept("tooltip.bettacraft.betta.iridescence", "Iridescence: %s");

        // genetics
        for (BettaColorTable.Entry e : BettaColorTable.COLORS) a.accept("color.bettacraft." + e.id(), e.en());
        a.accept("shape.bettacraft.round", "Roundtail");
        a.accept("shape.bettacraft.spade", "Spadetail");
        a.accept("shape.bettacraft.veil", "Veiltail");
        a.accept("shape.bettacraft.delta", "Delta");
        a.accept("shape.bettacraft.halfmoon", "Halfmoon");
        a.accept("shape.bettacraft.rosetail", "Rosetail");
        a.accept("shape.bettacraft.crowntail", "Crowntail");
        a.accept("shape.bettacraft.doubletail", "Doubletail");
        a.accept("fin_length.bettacraft.short", "short (plakat)");
        a.accept("fin_length.bettacraft.long", "long");
        a.accept("form.bettacraft.plakat", "Plakat");
        a.accept("form.bettacraft.short", "%s Plakat");
        a.accept("pattern.bettacraft.none", "solid");
        a.accept("pattern.bettacraft.butterfly", "Butterfly");
        a.accept("pattern.bettacraft.marble", "Marble");
        a.accept("pattern.bettacraft.dragon", "Dragon Scale");
        a.accept("pattern.bettacraft.koi", "Koi");
        a.accept("pattern.bettacraft.mask", "Mask");
        a.accept("pattern.bettacraft.tipped", "Tipped");
        a.accept("pattern.bettacraft.fade", "Fade");
        a.accept("pattern.bettacraft.grizzle", "Grizzle");
        a.accept("pattern.bettacraft.bars", "Bars");
        a.accept("pattern.bettacraft.piebald", "Piebald");
        a.accept("pattern.bettacraft.dalmatian", "Dalmatian");
        a.accept("pattern.bettacraft.galaxy", "Galaxy");
        a.accept("iridescence.bettacraft.none", "none");
        a.accept("iridescence.bettacraft.low", "low");
        a.accept("iridescence.bettacraft.high", "high");
        // M5: type names (BettaTypes)
        a.accept("type.bettacraft.full", "%2$s %1$s");
        a.accept("type.bettacraft.solid", "Solid %s");
        a.accept("type.bettacraft.bicolor", "%s/%s Bicolor");
        a.accept("type.bettacraft.patterned", "%s %s");
        a.accept("type.bettacraft.metallic", "Metallic %s");
        for (org.overengineer.bettacraft.genetics.BettaVarietyTable.Entry e : org.overengineer.bettacraft.genetics.BettaVarietyTable.VARIETIES) {
            a.accept("variety.bettacraft." + e.id(), e.en());
        }
        // M5: cabinet wood names (other mods: their planks name without "Planks")
        for (String[] w : WOODS) a.accept("wood.minecraft." + w[0], w[1]);
        a.accept("stage.bettacraft.egg", "Egg");
        a.accept("stage.bettacraft.larva", "Larva");
        a.accept("stage.bettacraft.fry", "Fry");
        a.accept("stage.bettacraft.juvenile", "Juvenile");
        a.accept("stage.bettacraft.subadult", "Subadult");
        a.accept("stage.bettacraft.adult", "Adult");

        // messages
        a.accept("message.bettacraft.tank.not_cuboid", "This block does not complete a cuboid, so it forms a separate tank");
        a.accept("message.bettacraft.tank.too_large", "Connecting would exceed the maximum tank size of %sx%sx%s, so this block forms a separate tank");
        a.accept("message.bettacraft.tank.unloaded", "The neighbouring tank is not completely loaded");
        a.accept("message.bettacraft.tank.other_glass", "Tanks only connect when they are made of the same glass in the same style");
        a.accept("message.bettacraft.tank.split", "The tank was split into %s tanks");
        a.accept("message.bettacraft.tank.full", "The tank is full");
        a.accept("message.bettacraft.tank.not_enough_water", "There is not enough water in the tank");
        a.accept("message.bettacraft.tank.not_formed", "This tank is not ready (its controller is not loaded)");
        a.accept("message.bettacraft.tank.info", "Tank %sx%sx%s | %s/%s mB | scale %s | %s");
        a.accept("message.bettacraft.tank.locked", "This tank is locked by its owner");
        a.accept("message.bettacraft.tank.only_owner", "Only the owner or a caretaker of this tank can do that");
        a.accept("message.bettacraft.tank.too_little_water", "Fill the tank to at least %s%% before adding animals");
        a.accept("message.bettacraft.tank.keep_water", "The inhabitants need at least %s%% water in the tank");
        a.accept("message.bettacraft.tank.rejected", "%s cannot live in this tank");
        a.accept("message.bettacraft.tank.too_big", "%s is too big for an aquarium");
        a.accept("message.bettacraft.tank.max_entities", "This tank already holds the maximum of %s animals");
        a.accept("message.bettacraft.tank.crowded_full", "The tank is full: at most %s adult animals for this amount of water");
        a.accept("message.bettacraft.tank.not_inside", "That animal is no longer in this tank");
        a.accept("message.bettacraft.tank.take_out_by_menu", "%s lives in this tank: take it out with the tank menu (Bucket or Fish bag)");
        a.accept("message.bettacraft.tank.cannot_take", "%s cannot be put into a bucket");
        a.accept("message.bettacraft.tank.need_bucket", "You need an empty bucket in your inventory");
        a.accept("message.bettacraft.tank.need_bag", "You need an empty fish bag in your inventory (a Better Fish Tanks fish bag or a Fintastic fishnet works too)");
        a.accept("message.bettacraft.compat.bft_failed", "This Better Fish Tanks aquarium cannot take the animal (is it built and filled?)");
        a.accept("message.bettacraft.compat.bft_not_catchable", "%s is not allowed in Better Fish Tanks aquariums");
        a.accept("message.bettacraft.tank.no_bettas", "There are no bettas in this tank to feed");
        a.accept("message.bettacraft.tank.break_blocked", "%s animal(s) still live in this tank (%s). Take them out first.");
        a.accept("message.bettacraft.fish_bag.needs_water", "Release the fish into water");
        a.accept("message.bettacraft.betta.died", "%s died (%s)");
        a.accept("message.bettacraft.interior.nested", "You cannot enter a tank from inside a tank interior");
        a.accept("message.bettacraft.interior.missing_dimension", "The tank interior dimension is missing");
        a.accept("message.bettacraft.interior.entered", "Tank interior %sx%sx%s - sneak and look up to leave");
        a.accept("message.bettacraft.interior.leaving", "Leaving in %s s...");
        a.accept("message.bettacraft.interior.invalid", "This tank interior no longer exists");
        a.accept("cause.bettacraft.hunger", "hunger");
        a.accept("cause.bettacraft.temperature", "wrong temperature");
        a.accept("cause.bettacraft.overcrowding", "overcrowding");
        a.accept("cause.bettacraft.illness", "illness");
        a.accept("cause.bettacraft.old_age", "old age"); // M33 part d
        a.accept("cause.bettacraft.both", "hunger and wrong temperature");
        a.accept("cause.bettacraft.and", "%s and %s");

        // tank log
        a.accept("log.bettacraft.inserted", "%s was put in");
        a.accept("log.bettacraft.taken_out", "%s was taken out");
        a.accept("command.bettacraft.wateranimals", "Found %s water animals: %s may live in tanks, %s may not. Table: %s");
        // M53c: /bettacraft interior cleanup
        a.accept("command.bettacraft.interior.cleanup.preview", "Interior regions: %s living, %s removed (%s of them with files on the disk: %s MB in %s files), %s free for new tanks, %s kept. Files of no known region (left alone): %s MB. All interior files: %s MB.");
        a.accept("command.bettacraft.interior.cleanup.hint", "The automatic clean-up is %s. /bettacraft interior cleanup run saves the world and deletes the chunks of the removed regions now; their region files (%s MB) go at the next start.");
        a.accept("command.bettacraft.interior.cleanup.on", "on");
        a.accept("command.bettacraft.interior.cleanup.off", "off");
        a.accept("command.bettacraft.interior.cleanup.run", "World saved. Cleaning up %s removed interior region(s): their chunks are deleted once nothing of them is loaded, their region files (%s MB) at the next start.");
        a.accept("message.bettacraft.tank.boss", "%s is a boss and does not belong in an aquarium");
        a.accept("message.bettacraft.tank.hostile", "%s is hostile and cannot live in an aquarium");
        a.accept("message.bettacraft.tank.not_aquatic", "%s is not a water animal");
        a.accept("message.bettacraft.tank.blacklisted", "%s does not belong in an aquarium");
        a.accept("message.bettacraft.interior.no_tank", "No tank inside a tank");
        a.accept("message.bettacraft.fish_bag.release_failed", "The animal could not be released here");
        a.accept("bettacraft.configuration.hungryAfterDays", "Hungry after (days)");
        a.accept("bettacraft.configuration.hungryAfterDays.tooltip", "Days after a meal until a betta is hungry again (and eats from the feeder or the player's hand)");
        a.accept("bettacraft.configuration.toleratedMin", "Lowest tolerated temperature");
        a.accept("bettacraft.configuration.toleratedMin.tooltip", "Lowest water temperature (C) bettas tolerate; colder water stresses them (the best range is the breeding range)");
        a.accept("bettacraft.configuration.toleratedMax", "Highest tolerated temperature");
        a.accept("bettacraft.configuration.toleratedMax.tooltip", "Highest water temperature (C) bettas tolerate; warmer water stresses them");
        a.accept("bettacraft.configuration.conditioningDays", "Conditioning by live food (days)");
        a.accept("bettacraft.configuration.conditioningDays.tooltip", "Days a betta stays conditioned (ready for breeding sooner) after a portion of live food");
        a.accept("bettacraft.configuration.frogStarveDays", "Frogs starve after (days)");
        a.accept("bettacraft.configuration.frogStarveDays.tooltip", "Days without food after which a frog starts to starve (loses health now and then)");
        a.accept("bettacraft.configuration.preparationBudgetMs", "Interior building per tick (ms)");
        a.accept("bettacraft.configuration.preparationBudgetMs.tooltip", "Server time per tick in milliseconds for building new interiors in the background (more = ready sooner, less = smoother ticks)");
        a.accept("bettacraft.configuration.tankDetailDistance", "Tank detail distance");
        a.accept("bettacraft.configuration.tankDetailDistance.tooltip", "Distance in blocks up to which the name sign, bubble nest, floating plants, small animals, algae and filter hoses of a tank are drawn");
        a.accept("log.bettacraft.tadpole_left", "%s grew into a frog and hopped out");
        a.accept("log.bettacraft.outgrown", "%s grew too big for the aquarium and waits in a fish bag in front of it");
        a.accept("bettacraft.configuration.outgrown", "Animals that grew too big");
        a.accept("bettacraft.configuration.outgrown.tooltip", "An animal of another mod that grew bigger than the largest animal while it lived in a tank (a young animal of a big species): BAG_IN_FRONT = it is put into a fish bag that drops in front of the tank, KEEP = it stays");
        a.accept("bettacraft.configuration.inhabitants", "Animals in tanks");
        a.accept("bettacraft.configuration.allow", "Always allowed");
        a.accept("bettacraft.configuration.allow.tooltip", "Entity ids that always go into tanks, whatever their size: \"modid:name\", or \"modid:*\" for all animals of a mod");
        a.accept("bettacraft.configuration.deny", "Never allowed");
        a.accept("bettacraft.configuration.deny.tooltip", "Entity ids that never go into tanks (wins over everything else): \"modid:name\", \"modid:*\"");
        a.accept("bettacraft.configuration.maxHitbox", "Largest animal");
        a.accept("bettacraft.configuration.maxHitbox.tooltip", "Largest hitbox width and height in blocks of an animal in a tank (unless it is always allowed)");
        a.accept("bettacraft.configuration.refuseHostile", "No hostile mobs");
        a.accept("bettacraft.configuration.refuseHostile.tooltip", "Refuse hostile mobs (spawn category monster, e.g. the Cataclysm lionfish) unless they are always allowed");
        a.accept("bettacraft.configuration.tadpoles", "Tadpoles growing up");
        a.accept("bettacraft.configuration.tadpoles.tooltip", "A tadpole in a tank that grows up: LEAVE_AS_FROG = the frog hops out in front of the tank, STAY_TADPOLE = it stays a tadpole while it lives in a tank");
        a.accept("log.bettacraft.fed", "%s fish fed with %s");
        a.accept("log.bettacraft.feeder_empty", "The feeder is empty");
        a.accept("log.bettacraft.sick", "%s is sick");
        a.accept("log.bettacraft.recovered", "%s has recovered");
        a.accept("log.bettacraft.died", "%s died (%s)");

        // tank menu
        a.accept("gui.bettacraft.tank.title", "Aquarium");
        a.accept("gui.bettacraft.loading", "Loading...");
        a.accept("gui.bettacraft.tab.overview", "Overview");
        a.accept("gui.bettacraft.tab.inhabitants", "Animals");
        a.accept("gui.bettacraft.tab.log", "Log");
        a.accept("gui.bettacraft.tank.name", "Tank name");
        a.accept("gui.bettacraft.tank.name_hint", "Name"); // M56: the hint fits next to the lock button; the sign in the tooltip
        a.accept("gui.bettacraft.tank.locked", "Locked");
        a.accept("gui.bettacraft.tank.unlocked", "Unlocked");
        a.accept("gui.bettacraft.tank.lock_tooltip", "Owner: %s. When locked, only the owner, the caretakers (users tab) and operators can change this tank; other players can only look.");
        a.accept("gui.bettacraft.tank.no_owner", "nobody");
        a.accept("gui.bettacraft.tank.sign_on", "Sign: on");
        a.accept("gui.bettacraft.tank.sign_off", "Sign: off");
        a.accept("gui.bettacraft.tank.front", "Front: %s");
        a.accept("gui.bettacraft.sign_pos.top_left", "Top left");
        a.accept("gui.bettacraft.sign_pos.top_center", "Top centre");
        a.accept("gui.bettacraft.sign_pos.top_right", "Top right");
        a.accept("gui.bettacraft.sign_pos.bottom_left", "Bottom left");
        a.accept("gui.bettacraft.sign_pos.bottom_center", "Bottom centre");
        a.accept("gui.bettacraft.sign_pos.bottom_right", "Bottom right");
        a.accept("gui.bettacraft.direction.north", "North");
        a.accept("gui.bettacraft.direction.south", "South");
        a.accept("gui.bettacraft.direction.east", "East");
        a.accept("gui.bettacraft.direction.west", "West");
        a.accept("gui.bettacraft.tank.size_water", "%sx%sx%s | Water %s / %s mB (%s%%)");
        a.accept("gui.bettacraft.tank.temperature", "Water %s °C (surroundings %s °C)");
        a.accept("gui.bettacraft.tank.target", "Target temperature:");
        a.accept("gui.bettacraft.tank.heaters", "Heaters: %s");
        a.accept("gui.bettacraft.tank.heaters_none", "none");
        a.accept("gui.bettacraft.tank.heaters_ok", "%s blocks for %s water blocks");
        a.accept("gui.bettacraft.tank.heaters_weak", "only %s blocks for %s water blocks");
        a.accept("gui.bettacraft.tank.feeder", "Feeder: %s");
        a.accept("gui.bettacraft.tank.feeder_state", "%s food, %sx/day");
        a.accept("gui.bettacraft.tank.light", "Light: %s");
        a.accept("gui.bettacraft.tank.light_state", "%s/%s on");
        a.accept("gui.bettacraft.tank.none", "none");
        a.accept("gui.bettacraft.tank.inhabitants", "Animals: %s (%s adults, max %s)");
        a.accept("gui.bettacraft.tank.crowded", "Overcrowded!");
        a.accept("gui.bettacraft.tank.fill_hint", "Fill to %s mB to add animals");
        a.accept("gui.bettacraft.tank.enter", "Interior");
        a.accept("gui.bettacraft.male", "♂ Male");
        a.accept("gui.bettacraft.female", "♀ Female");
        a.accept("gui.bettacraft.dumbo", "%s Dumbo");
        a.accept("gui.bettacraft.pattern_with_color", "%s (%s)");
        a.accept("gui.bettacraft.fish.empty", "No animals");
        a.accept("gui.bettacraft.fish.foreign", "No needs in this tank");
        a.accept("gui.bettacraft.fish.sex_stage", "%s, %s");
        a.accept("gui.bettacraft.fish.health", "Health");
        a.accept("gui.bettacraft.fish.satiation", "Fed");
        a.accept("gui.bettacraft.fish.healthy", "Healthy");
        a.accept("gui.bettacraft.fish.sick", "Sick");
        a.accept("gui.bettacraft.fish.name", "Name");
        a.accept("gui.bettacraft.fish.rename", "Name");
        a.accept("gui.bettacraft.fish.take_bucket", "Bucket");
        a.accept("gui.bettacraft.fish.take_bag", "Fish bag");
        a.accept("gui.bettacraft.fish.body", "Body: %s");
        a.accept("gui.bettacraft.fish.fins", "Fins: %s");
        a.accept("gui.bettacraft.fish.take_bucket_tooltip", "Take out with an empty bucket from your inventory (-%s mB)");
        a.accept("gui.bettacraft.fish.take_bag_tooltip", "Take out with an empty fish bag from your inventory (-%s mB)");
        a.accept("gui.bettacraft.fish.none_selected", "Select an animal");
        a.accept("gui.bettacraft.fish.not_bucketable", "This animal does not fit into a bucket");
        a.accept("gui.bettacraft.log.empty", "Nothing happened yet");
        a.accept("gui.bettacraft.log.line", "Day %s: %s");
        a.accept("gui.bettacraft.feeder.per_day", "%sx / day");
        a.accept("gui.bettacraft.feeder.tooltip", "Feedings per in-game day (morning, afternoon, evening). Place the feeder on top of a tank.");

        // M2 (breeding, fry food, fights, Jade)
        a.accept("item.bettacraft.salt_water_bottle", "Bottle of Salt Water");
        a.accept("item.bettacraft.infusoria_culture", "Infusoria Culture");
        a.accept("item.bettacraft.infusoria", "Bottle of Infusoria");
        a.accept("item.bettacraft.artemia_culture", "Artemia Hatchery");
        a.accept("item.bettacraft.artemia_nauplii", "Bottle of Artemia Nauplii");
        a.accept("item.bettacraft.artemia_cysts", "Artemia Cysts");
        a.accept("tooltip.bettacraft.culture", "Ready after %s in-game day(s) (keep it in your inventory or a chest)");
        a.accept("tooltip.bettacraft.culture.light", "Ready after %s in-game day(s), needs light to hatch");
        a.accept("tooltip.bettacraft.artemia_cysts", "One jar, one culture: craft it with a bottle of salt water or put it in an artemia hatchery.");
        a.accept("pectoral.bettacraft.normal", "Normal");
        a.accept("pectoral.bettacraft.dumbo", "Dumbo");
        a.accept("locus.bettacraft.finform", "Tail");
        a.accept("locus.bettacraft.fin_length", "Fin length");
        a.accept("locus.bettacraft.pectoral", "Pectorals");
        a.accept("locus.bettacraft.body_color", "Body");
        a.accept("locus.bettacraft.fin_color", "Fin colour");
        a.accept("locus.bettacraft.pattern", "Pattern");
        a.accept("locus.bettacraft.pattern_color", "Pattern colour");
        a.accept("locus.bettacraft.iridescence", "Iridescence");
        a.accept("locus.bettacraft.iridescence_color", "Sheen colour");
        a.accept("gui.bettacraft.genotype.line", "%s: %s");
        a.accept("message.bettacraft.tank.nobody_eats", "Nobody in this tank eats %s");
        a.accept("message.bettacraft.tank.break_blocked_nest", "The bubble nest still holds %s eggs or larvae. Wait until the fry swim free.");
        a.accept("cause.bettacraft.chased", "chased by %s");
        a.accept("cause.bettacraft.fight", "fight with %s");
        a.accept("cause.bettacraft.predator", "eaten by %s");
        a.accept("cause.bettacraft.injuries", "injuries");
        a.accept("log.bettacraft.grown_up", "%s is grown up");
        a.accept("log.bettacraft.nest_started", "%s started a bubble nest");
        a.accept("log.bettacraft.nest_built", "%s finished the bubble nest");
        a.accept("log.bettacraft.nest_abandoned", "The bubble nest was abandoned");
        a.accept("log.bettacraft.nest_collapsed", "The bubble nest collapsed (no female)");
        a.accept("log.bettacraft.spawned", "%s and %s spawned: %s eggs");
        a.accept("log.bettacraft.female_chased", "%s guards the nest and chases %s. Take the female out!");
        a.accept("log.bettacraft.larvae", "%s larvae hatched");
        a.accept("log.bettacraft.fry_free", "%s fry swim free (%s did not survive)");
        a.accept("log.bettacraft.fry_eaten", "%s fry were eaten by %s");
        a.accept("log.bettacraft.ate_prey", "%s ate %s (live food)");
        a.accept("log.bettacraft.eaten", "%s was eaten by %s");
        a.accept("log.bettacraft.fight", "%s and %s are fighting!");
        a.accept("log.bettacraft.killed_fight", "%s was killed in a fight with %s");
        a.accept("log.bettacraft.killed_chased", "%s was chased to death by %s");
        a.accept("log.bettacraft.killed_predator", "%s was killed by %s");
        a.accept("gui.bettacraft.tab.breeding", "Breeding");
        a.accept("gui.bettacraft.log.filter.all", "Show: all");
        a.accept("gui.bettacraft.log.filter.breeding", "Show: breeding");
        a.accept("gui.bettacraft.log.filter.health", "Show: health");
        a.accept("gui.bettacraft.log.filter.feeding", "Show: feeding");
        a.accept("gui.bettacraft.log.count", "%s entries (scroll for more)");
        a.accept("gui.bettacraft.fish.stage_progress", "%s %s%%");
        a.accept("gui.bettacraft.fish.genotype", "Genotype (shown / hidden allele)");
        a.accept("gui.bettacraft.fish.generation", "Generation %s");
        a.accept("gui.bettacraft.fish.genotype_hint", "The first allele is the one you see.");
        a.accept("gui.bettacraft.breeding.warn.remove_female", "Take the female out!");
        a.accept("gui.bettacraft.breeding.warn.remove_male", "Take the male out! (he eats the fry)");
        a.accept("gui.bettacraft.breeding.warn.fight", "Males are fighting! Separate them.");
        a.accept("gui.bettacraft.breeding.warn.predator", "A predator hunts the small fish!");
        a.accept("gui.bettacraft.breeding.nest.none", "Bubble nest: none yet");
        a.accept("gui.bettacraft.breeding.nest.building", "The male builds a bubble nest (%s%%)");
        a.accept("gui.bettacraft.breeding.nest.built", "Bubble nest ready, waiting for a female");
        a.accept("gui.bettacraft.breeding.nest.egg", "Bubble nest with %s eggs");
        a.accept("gui.bettacraft.breeding.nest.larva", "Bubble nest with %s larvae");
        a.accept("gui.bettacraft.breeding.nest.free_in", "Fry swim free in %s days, care %s%%");
        a.accept("gui.bettacraft.breeding.cond.pair", "Adult male and female in the tank");
        a.accept("gui.bettacraft.breeding.cond.temp", "Water %s-%s °C (now %s °C)");
        a.accept("gui.bettacraft.breeding.cond.male_fit", "Male healthy and fed");
        a.accept("gui.bettacraft.breeding.cond.female_fit", "Female healthy and fed");
        a.accept("gui.bettacraft.breeding.cond.cooldown", "Female still recovering (%s days)");
        a.accept("gui.bettacraft.breeding.cond.live_yes", "Live food: yes (faster)");
        a.accept("gui.bettacraft.breeding.cond.live_no", "Tip: mosquito larvae speed up breeding");
        a.accept("gui.bettacraft.breeding.cond.ready", "Breeding mood: %s%%");
        a.accept("gui.bettacraft.breeding.young", "Young: %s fry, %s juveniles, %s subadults");
        a.accept("gui.bettacraft.breeding.fry_food", "Fry eat infusoria, from half of the stage also artemia nauplii");
        a.accept("gui.bettacraft.breeding.parents", "Parents: %s × %s");
        a.accept("gui.bettacraft.breeding.prediction", "Expected offspring (Punnett square):");
        a.accept("gui.bettacraft.breeding.cross", "%s × %s");
        a.accept("gui.bettacraft.breeding.sex_ratio", "Sex: 50% male, 50% female");
        a.accept("gui.bettacraft.breeding.no_pair", "Put an adult male and female in to see the expected offspring.");
        // NeoForge config screen (M8)
        a.accept("bettacraft.configuration.title", "Bettacraft Configuration");
        a.accept("bettacraft.configuration.section.bettacraft.server.toml", "World settings");
        a.accept("bettacraft.configuration.section.bettacraft.server.toml.title", "Bettacraft: world settings");
        a.accept("bettacraft.configuration.section.bettacraft.common.toml", "Common settings");
        a.accept("bettacraft.configuration.section.bettacraft.common.toml.title", "Bettacraft: common settings");
        a.accept("bettacraft.configuration.section.bettacraft.client.toml", "Client settings");
        a.accept("bettacraft.configuration.section.bettacraft.client.toml.title", "Bettacraft: client settings");
        a.accept("bettacraft.configuration.tank", "Tank");
        a.accept("bettacraft.configuration.tank.tooltip", "Aquarium tank (multiblock) settings");
        a.accept("bettacraft.configuration.maxSizeX", "Maximum size X");
        a.accept("bettacraft.configuration.maxSizeX.tooltip", "Maximum tank size along X in blocks");
        a.accept("bettacraft.configuration.maxSizeY", "Maximum size Y");
        a.accept("bettacraft.configuration.maxSizeY.tooltip", "Maximum tank size along Y in blocks");
        a.accept("bettacraft.configuration.maxSizeZ", "Maximum size Z");
        a.accept("bettacraft.configuration.maxSizeZ.tooltip", "Maximum tank size along Z in blocks");
        a.accept("bettacraft.configuration.freeShapes", "Free tank shapes");
        a.accept("bettacraft.configuration.freeShapes.tooltip", "Allow any face-connected tank shape (L, T, steps ...) within the maximum size; off = cuboids only");
        a.accept("bettacraft.configuration.maxEntities", "Maximum animals");
        a.accept("bettacraft.configuration.maxEntities.tooltip", "Maximum number of inhabitant entities per tank");
        a.accept("bettacraft.configuration.hardCapPerWaterBlock", "Hard limit per water block");
        a.accept("bettacraft.configuration.hardCapPerWaterBlock.tooltip", "Hard limit of adult animals per water block");
        a.accept("bettacraft.configuration.overcrowdedPerWaterBlock", "Overcrowded per water block");
        a.accept("bettacraft.configuration.overcrowdedPerWaterBlock.tooltip", "Adults per water block from which health starts to drop");
        a.accept("bettacraft.configuration.minFillToInsert", "Minimum fill to insert");
        a.accept("bettacraft.configuration.minFillToInsert.tooltip", "Minimum fill fraction before inhabitants can be inserted; a tank with animals is not drained below it");
        a.accept("bettacraft.configuration.waterHeadroom", "Air gap at the top");
        a.accept("bettacraft.configuration.waterHeadroom.tooltip", "Air gap below the top glass of a full tank in 1/16 block (same amount of water, it only looks less full); 0 = water up to the rim");
        a.accept("bettacraft.configuration.health", "Health");
        a.accept("bettacraft.configuration.health.tooltip", "Health of bettas");
        a.accept("bettacraft.configuration.daysUntilSick", "Days until sick");
        a.accept("bettacraft.configuration.daysUntilSick.tooltip", "Days without food, or with a wrong temperature or overcrowding, until a betta gets sick");
        a.accept("bettacraft.configuration.daysSickUntilDeath", "Sick days until death");
        a.accept("bettacraft.configuration.daysSickUntilDeath.tooltip", "Days of sickness until death");
        a.accept("bettacraft.configuration.bothBadMultiplier", "Multiplier for several problems");
        a.accept("bettacraft.configuration.bothBadMultiplier.tooltip", "Speed multiplier of all health timers while two or more conditions (food, temperature, stocking) are bad");
        a.accept("bettacraft.configuration.recoveryPerDay", "Recovery per day");
        a.accept("bettacraft.configuration.recoveryPerDay.tooltip", "Sick days removed per good day");
        a.accept("bettacraft.configuration.oldAge", "Old age");
        a.accept("bettacraft.configuration.oldAge.tooltip", "Death of old age (off by default)");
        a.accept("bettacraft.configuration.enabled", "Enabled");
        a.accept("bettacraft.configuration.enabled.tooltip", "Whether bettas and tankmates die of old age after the lifespan (not in care.mode NO_DEATH or DECOR)");
        a.accept("bettacraft.configuration.years", "Lifespan (years)");
        a.accept("bettacraft.configuration.years.tooltip", "Lifespan in in-game years");
        a.accept("bettacraft.configuration.daysPerYear", "Days per year");
        a.accept("bettacraft.configuration.daysPerYear.tooltip", "In-game days per year (Serene Seasons default: 96)");
        a.accept("bettacraft.configuration.temperature", "Temperature");
        a.accept("bettacraft.configuration.temperature.tooltip", "Water temperature");
        a.accept("bettacraft.configuration.tauDays", "Time constant (days)");
        a.accept("bettacraft.configuration.tauDays.tooltip", "Time constant (in-game days) of the exponential approach of the water to its equilibrium temperature");
        a.accept("bettacraft.configuration.breeding", "Breeding");
        a.accept("bettacraft.configuration.breeding.tooltip", "Breeding in Bettacraft tanks: conditioning, bubble nest, spawning, eggs and fry");
        a.accept("bettacraft.configuration.minTemp", "Minimum temperature");
        a.accept("bettacraft.configuration.minTemp.tooltip", "Lowest water temperature for nest building and spawning");
        a.accept("bettacraft.configuration.maxTemp", "Maximum temperature");
        a.accept("bettacraft.configuration.maxTemp.tooltip", "Highest water temperature for nest building and spawning");
        a.accept("bettacraft.configuration.readyDays", "Days until ready");
        a.accept("bettacraft.configuration.readyDays.tooltip", "Days a healthy, fed pair needs in breeding conditions before the male starts a nest (live food halves it)");
        a.accept("bettacraft.configuration.nestBuildDays", "Nest building days");
        a.accept("bettacraft.configuration.nestBuildDays.tooltip", "Days the male needs to build the bubble nest");
        a.accept("bettacraft.configuration.minEggs", "Minimum eggs");
        a.accept("bettacraft.configuration.minEggs.tooltip", "Minimum eggs per spawning");
        a.accept("bettacraft.configuration.maxEggs", "Maximum eggs");
        a.accept("bettacraft.configuration.maxEggs.tooltip", "Maximum eggs per spawning");
        a.accept("bettacraft.configuration.minSurvival", "Minimum survival");
        a.accept("bettacraft.configuration.minSurvival.tooltip", "Share of larvae that become fry with poor care");
        a.accept("bettacraft.configuration.maxSurvival", "Maximum survival");
        a.accept("bettacraft.configuration.maxSurvival.tooltip", "Share of larvae that become fry with perfect care (temperature, stocking, fed male)");
        a.accept("bettacraft.configuration.femaleCooldownDays", "Female cooldown (days)");
        a.accept("bettacraft.configuration.femaleCooldownDays.tooltip", "Days before a female can spawn again");
        a.accept("bettacraft.configuration.femaleDamagePerDay", "Female damage per day");
        a.accept("bettacraft.configuration.femaleDamagePerDay.tooltip", "Health points per day a female loses while the male guards the nest and chases her (bettas have 6)");
        a.accept("bettacraft.configuration.maleEatsFryPerDay", "Male eats fry per day");
        a.accept("bettacraft.configuration.maleEatsFryPerDay.tooltip", "Chance per day and free-swimming fry that an adult male in the tank eats it");
        a.accept("bettacraft.configuration.mutationChance", "Mutation chance");
        a.accept("bettacraft.configuration.mutationChance.tooltip", "Chance per allele that it mutates into a random allele");
        a.accept("bettacraft.configuration.combat", "Fights");
        a.accept("bettacraft.configuration.combat.tooltip", "Fights between males and predators (#bettacraft:predators) in tanks");
        a.accept("bettacraft.configuration.malesFight", "Males fight");
        a.accept("bettacraft.configuration.malesFight.tooltip", "Adult males in the same tank fight until one dies");
        a.accept("bettacraft.configuration.fightDays", "Fight duration (days)");
        a.accept("bettacraft.configuration.fightDays.tooltip", "In-game days a fight between two males lasts (until the loser dies)");
        a.accept("bettacraft.configuration.predatorAttacksPerDay", "Predator attacks per day");
        a.accept("bettacraft.configuration.predatorAttacksPerDay.tooltip", "Attacks per in-game day of a predator (#bettacraft:predators) on small inhabitants");
        a.accept("bettacraft.configuration.healPerDay", "Healing per day");
        a.accept("bettacraft.configuration.healPerDay.tooltip", "Health points per day a fed, healthy betta in a tank regains (wounds from fights and chasing)");
        a.accept("bettacraft.configuration.food", "Food");
        a.accept("bettacraft.configuration.food.tooltip", "Food");
        a.accept("bettacraft.configuration.fryPerItem", "Fry per portion");
        a.accept("bettacraft.configuration.fryPerItem.tooltip", "Fry fed by one portion of fry food (infusoria, artemia nauplii)");
        a.accept("bettacraft.configuration.cultureDays", "Culture days");
        a.accept("bettacraft.configuration.cultureDays.tooltip", "Days an infusoria or artemia culture needs to become ready");
        a.accept("bettacraft.configuration.stages", "Life stages");
        a.accept("bettacraft.configuration.stages.tooltip", "Duration of the life stages in in-game days");
        a.accept("bettacraft.configuration.eggDays", "Egg (days)");
        a.accept("bettacraft.configuration.eggDays.tooltip", "Egg in the bubble nest");
        a.accept("bettacraft.configuration.larvaDays", "Larva (days)");
        a.accept("bettacraft.configuration.larvaDays.tooltip", "Larva hanging in the bubble nest");
        a.accept("bettacraft.configuration.fryDays", "Fry (days)");
        a.accept("bettacraft.configuration.fryDays.tooltip", "Free-swimming fry (needs fry food)");
        a.accept("bettacraft.configuration.juvenileDays", "Juvenile (days)");
        a.accept("bettacraft.configuration.juvenileDays.tooltip", "Juvenile");
        a.accept("bettacraft.configuration.subadultDays", "Subadult (days)");
        a.accept("bettacraft.configuration.subadultDays.tooltip", "Subadult, then the betta is adult");
        a.accept("bettacraft.configuration.interior", "Interior");
        a.accept("bettacraft.configuration.interior.tooltip", "Tank interior dimension");
        a.accept("bettacraft.configuration.defaultScale", "Default scale");
        a.accept("bettacraft.configuration.defaultScale.tooltip", "Interior blocks per tank block for NEW tanks (4, 8 or 16). Existing tanks keep their scale.");
        a.accept("bettacraft.configuration.substrateCostsBlock", "Substrate costs a block");
        a.accept("bettacraft.configuration.substrateCostsBlock.tooltip", "Setting a floor texture consumes one block");
        a.accept("bettacraft.configuration.maxRenderedBlocks", "Maximum rendered blocks");
        a.accept("bettacraft.configuration.maxRenderedBlocks.tooltip", "Maximum number of non-air interior blocks synced/rendered as miniature per tank");
        a.accept("bettacraft.configuration.leaveSneakTicks", "Sneak ticks to leave");
        a.accept("bettacraft.configuration.leaveSneakTicks.tooltip", "Ticks you have to sneak (and look up) to leave the interior");
        a.accept("bettacraft.configuration.syncRange", "Sync range");
        a.accept("bettacraft.configuration.syncRange.tooltip", "Players within this many blocks of a tank receive its miniature");
        a.accept("bettacraft.configuration.drops", "Drops");
        a.accept("bettacraft.configuration.drops.tooltip", "Drops");
        a.accept("bettacraft.configuration.artemiaFromSandChance", "Artemia cysts from sand");
        a.accept("bettacraft.configuration.artemiaFromSandChance.tooltip", "Chance that breaking sand (#bettacraft:artemia_sand) drops a jar of artemia cysts");
        a.accept("bettacraft.configuration.guide", "Handbook");
        a.accept("bettacraft.configuration.guide.tooltip", "Handbook (needs the GuideME mod; without it there is no book)");
        a.accept("bettacraft.configuration.giveBook", "Give the handbook");
        a.accept("bettacraft.configuration.giveBook.tooltip", "When each player gets the handbook, once: ON_JOIN = on the first join, ON_FIRST_CATCH_OR_CRAFT = with the first caught betta or the first crafted Bettacraft item, NEVER = not at all (craft it from a book and betta pellets)");
        a.accept("bettacraft.configuration.performance", "Performance");
        a.accept("bettacraft.configuration.performance.tooltip", "Server performance: optimisations that change nothing in the game; switch one off only to rule it out");
        a.accept("bettacraft.configuration.interiorSnapshots", "Interior snapshots on disk");
        a.accept("bettacraft.configuration.interiorSnapshots.tooltip", "Keep a snapshot of every tank interior's miniature on disk (saved with the world) and answer the players' miniature requests from it instead of loading the interior chunks (off: every miniature is encoded from the interior chunks again after each start, as before)");
        a.accept("bettacraft.configuration.throttleFarFishAi", "Calmer fish AI far from players");
        a.accept("bettacraft.configuration.throttleFarFishAi.tooltip", "Fish in tanks with no player within 64 blocks choose their next move and look for their way around the decoration only every 4 ticks (they keep swimming every tick)");
        a.accept("bettacraft.configuration.simulateUnloadedTime", "Time in unloaded chunks");
        a.accept("bettacraft.configuration.simulateUnloadedTime.tooltip", "If true, time passes for tanks in unloaded chunks (catch-up on load). Default: time stands still.");
        a.accept("bettacraft.configuration.spawn", "Spawning");
        a.accept("bettacraft.configuration.spawn.tooltip", "Natural spawning of wild bettas");
        a.accept("bettacraft.configuration.weight", "Spawn weight");
        a.accept("bettacraft.configuration.weight.tooltip", "Spawn weight of wild bettas in #bettacraft:betta_spawn_biomes (swamps); 0 disables natural spawning");
        a.accept("bettacraft.configuration.minGroupSize", "Minimum group size");
        a.accept("bettacraft.configuration.minGroupSize.tooltip", "Smallest group of wild bettas that spawns together");
        a.accept("bettacraft.configuration.maxGroupSize", "Maximum group size");
        a.accept("bettacraft.configuration.maxGroupSize.tooltip", "Largest group of wild bettas that spawns together");
        a.accept("bettacraft.configuration.recipes", "Recipes");
        a.accept("bettacraft.configuration.recipes.tooltip", "Recipes");
        a.accept("bettacraft.configuration.fishBag", "Fish bag recipe");
        a.accept("bettacraft.configuration.fishBag.tooltip", "Fish bag recipe: AUTO = plastic if #bettacraft:plastic_sheets is not empty, otherwise dried kelp; KELP or PLASTIC force one");
        a.accept("bettacraft.configuration.compat", "Other mods");
        a.accept("bettacraft.configuration.compat.tooltip", "Integration with other mods");
        a.accept("bettacraft.configuration.overlayProvider", "Overlay mod");
        a.accept("bettacraft.configuration.overlayProvider.tooltip", "Which overlay mod shows the Bettacraft lines (tank, betta, filter, culture): AUTO = only the first installed one in the order Jade, WTHIT, The One Probe (no doubled boxes with two overlay mods); JADE, TOP or WTHIT = only that one; ALL = every installed one");
        // M57: the debug log and the bug report
        a.accept("bettacraft.configuration.debug", "Debug log");
        a.accept("bettacraft.configuration.debug.tooltip", "Debug log for bug reports: logs/bettacraft-debug.log");
        a.accept("bettacraft.configuration.logLevel", "Debug log level");
        a.accept("bettacraft.configuration.logLevel.tooltip", "INFO = no debug lines (no cost); DEBUG = what happens and why (deaths with their reason, breeding results, refused animals, packet sizes, errors of integrations) in logs/bettacraft-debug.log; TRACE = also every care step and every packet (large)");
        a.accept("bettacraft.configuration.areas", "Debug log areas");
        a.accept("bettacraft.configuration.areas.tooltip", "Areas the debug log level applies to: all, or some of care, breeding, tank, interior, network, compat, render, aquarist, world, update");
        a.accept("command.bettacraft.debug.header", "Debug log %s (config debug.logLevel = %s):");
        a.accept("command.bettacraft.debug.area", "  %s: %s");
        a.accept("command.bettacraft.debug.area_command", "  %s: %s (by command until the restart; /bettacraft debug reset)");
        a.accept("command.bettacraft.debug.set", "Debug log %s: %s until the restart, in %s");
        a.accept("command.bettacraft.algae.done", "Algae at %s on %s tanks within %s chunks");
        a.accept("command.bettacraft.debug.reset", "Debug log back to the config (debug.logLevel, debug.areas)");
        a.accept("command.bettacraft.debug.level.info", "off");
        a.accept("command.bettacraft.debug.level.debug", "debug");
        a.accept("command.bettacraft.debug.level.trace", "trace (everything)");
        a.accept("command.bettacraft.report.written", "Bug report written: %s (click to copy the path)");
        a.accept("command.bettacraft.report.written_tank", "Bug report with the tank you look at written: %s (click to copy the path)");
        a.accept("command.bettacraft.report.issue", "Attach it to a bug report on GitHub: %s");
        a.accept("command.bettacraft.report.link", "open the form");
        a.accept("command.bettacraft.report.copy", "Click to copy");
        a.accept("command.bettacraft.report.failed", "Could not write the bug report: %s");
        a.accept("command.bettacraft.report.debug_hint", "Tip: /bettacraft debug all on, then reproduce the problem and run /bettacraft report again: the report then ends with the debug log.");
        a.accept("bettacraft.configuration.features", "Features");
        a.accept("bettacraft.configuration.features.tooltip", "Switches per feature: every group has its switch enabled, sub-switches are off when their group is off; "
                + "a feature that is off loses its recipes, trader offers, loot, catches and wild spawns, its items and blocks stay registered");
        // M33: the feature tree (labels and tooltips from the Feature enum; German in de_de.json)
        for (var e : org.overengineer.bettacraft.config.Feature.SECTIONS.entrySet()) a.accept("bettacraft.configuration.features." + e.getKey(), e.getValue());
        for (var f : org.overengineer.bettacraft.config.Feature.values()) {
            a.accept(f.translationKey(), f.label());
            a.accept(f.translationKey() + ".tooltip", f.tooltip());
        }
        // M33 part b: a feature that is off
        a.accept("message.bettacraft.feature_off_named", "Turned off on this server: %s");
        a.accept("guide.bettacraft.feature_off", "Turned off on this server: %s (%s). The things of this page are not made and do not live on here; what is already in the world stays.");
        a.accept("bettacraft.configuration.plantMeshes", "New plant look");
        a.accept("bettacraft.configuration.plantMeshes.tooltip", "Aquarium plants and corals with real leaves, polyps and tentacles that move in the water, inside the tank and in the miniature outside (off: the old blocks). Under Features for everyone (modpack, server), under Rendering only for you");
        a.accept("bettacraft.configuration.render", "Rendering");
        a.accept("bettacraft.configuration.render.tooltip", "Rendering of tanks, fish and interior miniatures");
        a.accept("bettacraft.configuration.animationDistance", "Animation distance");
        a.accept("bettacraft.configuration.animationDistance.tooltip", "Fish further away than this (blocks) are not animated");
        a.accept("bettacraft.configuration.critterDetailDistance", "Critter detail distance"); // M80.1
        a.accept("bettacraft.configuration.critterDetailDistance.tooltip", "Shrimp, snails and crayfish in tanks further away than this (blocks) keep their legs and feelers at rest; beyond twice this distance only their body and shell are drawn (a few pixels then). 0 = always full detail");
        a.accept("bettacraft.configuration.critterRenderDistance", "Critters drawn up to"); // M80.8
        a.accept("bettacraft.configuration.critterRenderDistance.tooltip", "Shrimp, snails and crayfish in tanks further away than this (blocks) are not drawn at all (they are smaller than a pixel there). 0 = no limit (the tank detail distance still applies to the whole tank)");
        a.accept("bettacraft.configuration.critterShadows", "Critter shadows with shaders"); // M80.8
        a.accept("bettacraft.configuration.critterShadows.tooltip", "With a shader pack: how shrimp, snails and crayfish are drawn in the shadow pass. NONE = not at all, they cast no shadow (the fastest; the shadow of such a small animal is hardly ever seen); SIMPLE = only their body and shell; FULL = in full, like in the picture");
        a.accept("bettacraft.configuration.critterMesh", "Critters as one mesh"); // M80.9
        a.accept("bettacraft.configuration.critterMesh.tooltip", "Shrimp, snails and crayfish in tanks beyond the critter detail distance are kept as one ready mesh per tank on the graphics card and rebuilt only when an animal has visibly moved (much less work per frame in densely stocked tanks). ON = always; NO_SHADER_PACK = not while a shader pack is in use (then drawn one by one); OFF = always drawn one by one, as before");
        a.accept("bettacraft.configuration.critterMeshRate", "Critter mesh rebuilds per second"); // M80.9
        a.accept("bettacraft.configuration.critterMeshRate.tooltip", "How often per second the critter mesh of a tank is rebuilt at most while animals in it move (the near animals within the detail distance move in every frame anyway)");
        a.accept("bettacraft.configuration.occlusionCulling", "Skip hidden tanks and animals"); // M83
        a.accept("bettacraft.configuration.occlusionCulling.tooltip", "Tanks, terraria and paludaria that full opaque blocks (stone, wood, dirt; not glass or leaves) hide completely are not drawn: no miniature, small animals, floating plants, sign, and none of our fish, reptiles and amphibians in them; our animals in ponds and in the world the same. A few rays from the camera per tank, only on your client (off: drawn as before)");
        a.accept("bettacraft.configuration.waterSurfaceAnimation", "Water surface animation");
        a.accept("bettacraft.configuration.waterSurfaceAnimation.tooltip", "Animated glitter on the tank water surface");
        a.accept("bettacraft.configuration.miniatureRenderDistance", "Miniature render distance");
        a.accept("bettacraft.configuration.miniatureRenderDistance.tooltip", "Distance (blocks) up to which tank interiors are rendered as miniature");
        a.accept("bettacraft.configuration.miniaturePlantMeshDistance", "Real plant leaves in miniatures up to");
        a.accept("bettacraft.configuration.miniaturePlantMeshDistance.tooltip",
                "Distance (blocks) up to which the miniature of a tank shows the plants and corals with real leaves like inside (needs the new plant look). Further away they are drawn as pixels again. 0 = always as pixels");
        a.accept("bettacraft.configuration.miniaturePlantSwayDistance", "Swaying plant leaves in miniatures up to");
        a.accept("bettacraft.configuration.miniaturePlantSwayDistance.tooltip",
                "Distance (blocks) to a plant up to which the real leaves in a miniature sway and the corals move; every plant this close sways. Further away (up to the distance of the real leaves) they stand still. 0 = never sway");
        a.accept("bettacraft.configuration.miniaturePlantSwayTimeBudget", "Frame time for swaying plants (ms)");
        a.accept("bettacraft.configuration.miniaturePlantSwayTimeBudget.tooltip",
                "Frame time in milliseconds the swaying plants of the miniatures may take. Over it, every plant is updated a little less often, and only at the limit the sway distance shrinks from the far end; no plant stands still");
        a.accept("bettacraft.configuration.miniatureShaderFlush", "Flush before miniatures with shaders");
        a.accept("bettacraft.configuration.miniatureShaderFlush.tooltip",
                "With a shader pack: send the frame's commands so far to the graphics card right before the tank miniatures are drawn, so it does not sit idle. Faster frames with a pack, no effect without one. Turn off if it makes your frames slower");
        a.accept("bettacraft.configuration.miniatureShadows", "Miniature shadows with shaders");
        a.accept("bettacraft.configuration.miniatureShadows.tooltip",
                "With a shader pack: the rocks, hills, trees and decoration of the tank miniatures cast shadows, like the plant leaves do. Costs frame time in the shadow pass, so it is off by default");
        a.accept("bettacraft.configuration.miniaturePlantShadows", "Plant shadows with shaders");
        a.accept("bettacraft.configuration.miniaturePlantShadows.tooltip",
                "With a shader pack: the plant leaves inside tanks and in the tank miniatures cast shadows. Off: they cast none, which is a little faster");
        a.accept("bettacraft.configuration.logMiniatureStats", "Log miniature statistics");
        a.accept("bettacraft.configuration.logMiniatureStats.tooltip", "Write mesh build and sync statistics of tank miniatures to the log (for debugging)");
        a.accept("bettacraft.configuration.sound", "Sounds");
        a.accept("bettacraft.configuration.sound.tooltip", "Sounds");
        a.accept("bettacraft.configuration.filterSound", "Filter sound");
        a.accept("bettacraft.configuration.filterSound.tooltip", "Play the filter bubbling sound");
        a.accept("config.jade.plugin_bettacraft.tank", "Bettacraft tank");
        a.accept("config.jade.plugin_bettacraft.betta", "Bettacraft betta");
        a.accept("config.jade.plugin_bettacraft.filter", "Bettacraft devices, filters and pipes");
        a.accept("config.jade.plugin_bettacraft.culture", "Bettacraft larva tub and artemia hatchery");
        a.accept("jade.bettacraft.tank.water", "Water %s °C");
        a.accept("jade.bettacraft.tank.volume", "Water: %s / %s mB");
        a.accept("jade.bettacraft.energy", "Energy: %s / %s FE"); // M69.5: the tank's store, while sneaking
        a.accept("jade.bettacraft.fluid", "%s: %s / %s mB"); // M69.5: a device's fluid store, while sneaking
        a.accept("jade.bettacraft.fluid.empty", "Empty");
        a.accept("jade.bettacraft.animal.health", "Health %s"); // M69.5: the other animals
        a.accept("jade.bettacraft.animal.tank", "Lives in: %s");
        a.accept("config.jade.plugin_bettacraft.animal", "Bettacraft animals");
        a.accept("jade.bettacraft.tank.animals", "Animals: %s (%s adults)");
        a.accept("jade.bettacraft.tank.nest", "Nest: %s");
        a.accept("jade.bettacraft.nest.building", "being built");
        a.accept("jade.bettacraft.nest.built", "ready");
        a.accept("jade.bettacraft.nest.egg", "%s eggs");
        a.accept("jade.bettacraft.nest.larva", "%s larvae");
        a.accept("jade.bettacraft.sneak", "Sneak for details");
        a.accept("jade.bettacraft.sneak_warnings", "Sneak for details (warnings: %s)"); // M64
        a.accept("jade.bettacraft.betta.type", "Betta (%s)");
        a.accept("jade.bettacraft.betta.health", "Health %s, fed %s");
        a.accept("jade.bettacraft.betta.hungry", "hungry");

        // M6: handbook, item details (tooltips with Shift, JEI information), advancements
        a.accept("item.bettacraft.guide", "Bettacraft Handbook");
        a.accept("item.bettacraft.guide.tooltip", "Everything about bettas and aquariums");
        // M52: the handbook as a Patchouli book (Fabric)
        a.accept("book.bettacraft.handbook.name", "Bettacraft Handbook");
        a.accept("book.bettacraft.handbook.subtitle", "Bettas, tanks and their care");
        a.accept("book.bettacraft.handbook.landing", "Everything about bettas, tankmates, plants and the devices of your tanks. Pick a chapter on the left.");
        a.accept("message.bettacraft.guide.received", "You received the Bettacraft Handbook. Right-click it to read.");
        a.accept("message.bettacraft.guide.dropped", "Your inventory is full: the Bettacraft Handbook lies at your feet. For %s seconds only you can pick it up.");
        a.accept("tooltip.bettacraft.hold_shift", "Hold %s for details");
        a.accept("tooltip.bettacraft.shift", "Shift");
        a.accept("info.bettacraft.tank", "Craft from 6 glass of one kind and 3 iron ingots: the tank shows the texture of that glass, connected across the whole tank.\nClear glass tank: 6 (vanilla) glass, 1 iron nugget in the middle and 3 iron ingots below. A single vanilla-glass tank converts between both styles in the crafting grid.\nPlace tanks of the same glass and style next to each other to build one large tank of any connected shape (L, T, steps; up to 16x16x16).\nFill it with water buckets: 1 bucket = 1000 mB, from 50% on animals can move in.\nRight-click: tank menu. Shift + right-click: enter the interior to decorate it.");
        a.accept("info.bettacraft.betta_bucket", "A betta in a bucket. Use it on a tank to put the fish in (adds 1000 mB water), or on water to release it.\nCatch bettas in swamps with a water bucket or a fish bag.");
        a.accept("info.bettacraft.fish_bag", "Right-click a small fish to catch it. A bag holds the fish and 100 mB of water.\nIt takes every small water animal, also of other mods and those without a bucket (squids).\nUse it on a tank to put the fish in, or take a fish out in the tank menu.\nA bag holds several animals of one species, half of what a bucket holds (e.g. 16 shrimp, 12 rasboras, 1 betta).\nReusable; empty bags stack to 16.");
        a.accept("info.bettacraft.swamp_water_bottle", "Use a glass bottle on water in a swamp.\nSmelt it (furnace, smoker or campfire) to hatch mosquito larvae, or mix it with seagrass or leaves for an infusoria culture.");
        a.accept("info.bettacraft.mosquito_larvae", "Live food: one portion feeds up to 4 animals and gets a breeding pair in the mood twice as fast.\nFrom a smelted bottle of swamp water or a larva tub, sometimes from mud mined in a swamp (with an empty glass bottle in your inventory).");
        a.accept("info.bettacraft.betta_pellets", "Everyday food: one pellet feeds up to 4 animals (bettas from the juvenile stage on, tankmates, frogs ...).\nRight-click a tank with it or put it into a feeder.");
        a.accept("info.bettacraft.salt_water_bottle", "Use a glass bottle on water in an ocean. Mix it with artemia cysts for an artemia hatchery.");
        a.accept("info.bettacraft.artemia_cysts", "Dried brine shrimp eggs, found now and then when you mine sand.\nOne jar is one artemia culture or one batch of the artemia hatchery. Jars stack to 64.");
        a.accept("info.bettacraft.infusoria_culture", "Turns into a bottle of infusoria after one in-game day, in your inventory, a chest or on the ground.");
        a.accept("info.bettacraft.infusoria", "First food for fry. One bottle feeds 20 fry. Hand feeding gives the bottle back.");
        a.accept("info.bettacraft.artemia_culture", "Hatches into artemia nauplii after one in-game day, but only in light (level 9 or more).");
        a.accept("info.bettacraft.artemia_nauplii", "Food for fry in the second half of the fry stage. One bottle feeds 20 fry.");
        a.accept("info.bettacraft.heater_small", "Heats up to 16 water blocks towards the target temperature of the tank (default 27 °C).\nPlace it in the tank interior (under water) or into an external filter or an under-cabinet. Heaters add up.");
        a.accept("info.bettacraft.heater_medium", "Heats up to 32 water blocks. Place it in the tank interior or into an external filter or an under-cabinet.");
        a.accept("info.bettacraft.heater_large", "Heats up to 64 water blocks. Place it in the tank interior or into an external filter or an under-cabinet.");
        a.accept("info.bettacraft.internal_filter", "Place it in the tank interior: a filter tower with a visible water jet.\nWhile it stands under water it keeps 16 water blocks clean (water quality) and moves the surface (oxygen). Without an intake sponge it sucks in young animals. Right-click or sneak + mouse wheel: power regulator.");
        a.accept("info.bettacraft.external_filter", "Place it next to a tank (facing it) or put it into a cabinet under the tank.\nKeeps 32 water blocks clean and holds two heaters or coolers of any size. It does nothing for a pond (use a multiblock filter there).");
        a.accept("info.bettacraft.feeder", "Place it on top of a tank and fill it with food (also by hopper).\nFeeds 1 to 3 times a day, picks fry food for fry and takes food from cabinets under the tank.");
        a.accept("info.bettacraft.tank_light", "Place it on or above a tank, or onto a lid on a tank (it lies on the lid in the same block); neighbouring lights join into one bar.\nLight level 15, the weakest of the three light tiers (stronger: LED panel, high-power LED). A redstone signal switches the whole bar off; dimmer and daylight timer in the tank menu (tab Devices).\nDye it (right-click dyes the whole bar, or in the crafting grid): 16 colours tint the water, the plants get the same light.");
        a.accept("info.bettacraft.cabinet", "Made from any planks or stone (with the slabs of the same stone). Put a tank on it.\nHolds an external filter (with two heaters) and nine stacks the feeder can use.\nThe button \"Outlet\" in its menu chooses the tank wall the filter hose goes up: back (default), left, right or front. Jet, bubbles and the current follow it; in front of the outlet the water moves faster (seahorses mind it, corals like it). Broken, the cabinet keeps the setting.\nCabinets side by side make one front: drawers at both ends, double doors between them. The button \"Front\" in the menu fixes the front of one cabinet, the small button next to it switches the dark joints.");
        a.accept("info.bettacraft.betta_spawn_egg", "Spawns a betta with random domestic genes.");
        a.accept("info.bettacraft.decor", "A decoration structure: places a small build facing you.\nWorks in a tank interior (it then shows up in the tank in miniature) and anywhere in the world.");
        a.accept("advancements.bettacraft.root.title", "Bettacraft");
        a.accept("advancements.bettacraft.root.description", "Bettas, aquariums and everything in between");
        a.accept("advancements.bettacraft.catch_betta.title", "Labyrinth Fish");
        a.accept("advancements.bettacraft.catch_betta.description", "Catch a wild betta in a swamp with a bucket or a fish bag");
        a.accept("advancements.bettacraft.build_tank.title", "Glass House");
        a.accept("advancements.bettacraft.build_tank.description", "Build an aquarium tank");
        a.accept("advancements.bettacraft.fill_tank.title", "Water Works");
        a.accept("advancements.bettacraft.fill_tank.description", "Fill a tank at least halfway with water");
        a.accept("advancements.bettacraft.insert_betta.title", "Moving In");
        a.accept("advancements.bettacraft.insert_betta.description", "Put a betta into a tank");
        a.accept("advancements.bettacraft.ideal_temperature.title", "Tropical");
        a.accept("advancements.bettacraft.ideal_temperature.description", "Keep a tank with bettas at 26 to 28 °C (check it in the tank menu)");
        a.accept("advancements.bettacraft.feeder.title", "Room Service");
        a.accept("advancements.bettacraft.feeder.description", "Let an aquarium feeder feed your fish");
        a.accept("advancements.bettacraft.recovered.title", "Fish Doctor");
        a.accept("advancements.bettacraft.recovered.description", "Nurse a sick betta back to health");
        a.accept("advancements.bettacraft.fight.title", "Fighting Fish");
        a.accept("advancements.bettacraft.fight.description", "Two adult males meet in one tank. Separate them!");
        a.accept("advancements.bettacraft.nest_built.title", "Bubble Architect");
        a.accept("advancements.bettacraft.nest_built.description", "A male builds a bubble nest");
        a.accept("advancements.bettacraft.spawned.title", "Clutch");
        a.accept("advancements.bettacraft.spawned.description", "A pair spawns into the bubble nest");
        a.accept("advancements.bettacraft.fry_free.title", "Free Swimming");
        a.accept("advancements.bettacraft.fry_free.description", "Raise larvae until the fry swim free");
        a.accept("advancements.bettacraft.grown_up.title", "All Grown Up");
        a.accept("advancements.bettacraft.grown_up.description", "Raise a tank-bred betta to adulthood");
        a.accept("advancements.bettacraft.variety_bred.title", "Designer Fish");
        a.accept("advancements.bettacraft.variety_bred.description", "Breed a named variety such as Koi Galaxy, Samurai or Nemo");
        a.accept("advancements.bettacraft.dynasty.title", "Dynasty");
        a.accept("advancements.bettacraft.dynasty.description", "Raise a betta of the fifth generation");
        a.accept("advancements.bettacraft.big_tank.title", "Public Aquarium");
        a.accept("advancements.bettacraft.big_tank.description", "Build a tank of at least 64 blocks");
        a.accept("advancements.bettacraft.enter_interior.title", "Honey, I Shrunk Myself");
        a.accept("advancements.bettacraft.enter_interior.description", "Enter a tank interior (sneak + right-click a tank)");
        a.accept("advancements.bettacraft.decor.title", "Interior Designer");
        a.accept("advancements.bettacraft.decor.description", "Place a decoration structure");
        a.accept("advancements.bettacraft.substrate.title", "Groundwork");
        a.accept("advancements.bettacraft.substrate.description", "Lay substrate on an interior floor block (sneak + right-click with a block)");
        a.accept("advancements.bettacraft.filter.title", "Plumbing");
        a.accept("advancements.bettacraft.filter.description", "Attach an external filter to a tank");
        a.accept("advancements.bettacraft.cabinet.title", "Furnished");
        a.accept("advancements.bettacraft.cabinet.description", "Craft an aquarium cabinet");
        a.accept("advancements.bettacraft.swamp_water.title", "Murky Waters");
        a.accept("advancements.bettacraft.swamp_water.description", "Fill a glass bottle with swamp water");
        a.accept("advancements.bettacraft.mosquito_larvae.title", "Live Food");
        a.accept("advancements.bettacraft.mosquito_larvae.description", "Hatch mosquito larvae");
        a.accept("advancements.bettacraft.pellets.title", "Fish Flakes");
        a.accept("advancements.bettacraft.pellets.description", "Craft betta pellets");
        a.accept("advancements.bettacraft.fry_food.title", "Microscopic Menu");
        a.accept("advancements.bettacraft.fry_food.description", "Culture infusoria or hatch artemia nauplii for fry");

        m9(a);
        m12(a);
        m13(a);
        m28Plants(a);
        m28bPlants(a);
        LangM842.wantsNames(entityNames, out);
    }

    /** M9: water quality, evaporation, coolers, power, lid, larva tub and artemia hatchery. */
    /** M12: floating plants. */
    private static void m12(BiConsumer<String, String> a) {
        a.accept("item.bettacraft.duckweed", "Duckweed");
        a.accept("item.bettacraft.amazon_frogbit", "Amazon Frogbit");
        a.accept("item.bettacraft.salvinia", "Salvinia");
        a.accept("item.bettacraft.red_root_floater", "Red Root Floater");
        a.accept("tooltip.bettacraft.duckweed", "Tiny leaves, grows fastest");
        a.accept("tooltip.bettacraft.amazon_frogbit", "Round leaves with long roots: the favourite nest site");
        a.accept("tooltip.bettacraft.salvinia", "Small paired, hairy leaves, robust");
        a.accept("tooltip.bettacraft.red_root_floater", "Turns red under strong light, green under weak light");
        a.accept("tooltip.bettacraft.floating_plant", "Use on a tank: floats on the water surface");
        a.accept("info.bettacraft.duckweed", "A floating plant for the water surface of a tank. Use it on a tank: it floats where you look at the water.\nDuckweed grows fastest and takes up waste from the water. With light (a lit tank light or daylight) and nutrients (the waste of the animals) it forms offshoots until the surface is covered (60 % by default).\nFind it: fill a glass bottle with swamp water (sometimes a bit of duckweed comes up), fishing in swamps.\nTake plants out: right-click the surface with an empty hand or an aquarium net; net + sneak thins the whole tank out by half.");
        a.accept("info.bettacraft.amazon_frogbit", "A floating plant with round leaves and long roots hanging into the water. Males like to build their bubble nest under a cluster of frogbit most of all.\nGrows with light and nutrients, forms offshoots and takes up waste.\nFind it: the wandering trader sells it, fishing in swamps.\nTake plants out: right-click the surface with an empty hand or an aquarium net; net + sneak thins the whole tank out by half.");
        a.accept("info.bettacraft.salvinia", "A robust floating fern with small paired, hairy leaves. Medium growth.\nGrows with light and nutrients, forms offshoots and takes up waste.\nFind it: the wandering trader sells it, fishing in swamps.\nTake plants out: right-click the surface with an empty hand or an aquarium net; net + sneak thins the whole tank out by half.");
        a.accept("info.bettacraft.red_root_floater", "A rare floating plant with small round leaves and red roots. Under strong light (a lit tank light or full daylight) its leaves turn red, under weak light they stay green. Grows slowly.\nFind it: rarely from the wandering trader, rarely when fishing in mangrove swamps.\nTake plants out: right-click the surface with an empty hand or an aquarium net; net + sneak thins the whole tank out by half.");
        a.accept("item.bettacraft.tank_net", "Aquarium Net");
        a.accept("tooltip.bettacraft.tank_net", "Right-click a tank: takes out the floating plant or small animal you look at");
        a.accept("tooltip.bettacraft.tank_net.sneak", "Sneak + right-click: thins the tank out by half");
        a.accept("info.bettacraft.tank_net", "Takes floating plants off the water surface of a tank and small animals out of it. Right-click the tank: the plant (or the shrimp, crayfish, snail, clutch or shed shell) where you look comes out, from above as well as from the side through the glass. Animals go into a fish bag.\nSneak + right-click: thins the floating plants out by half (lily pads stay), like the button on the plants tab of the tank menu.\nIn open water (rivers, swamps, mangroves, beaches, jungle, caves) it catches shrimp, snails and frogs into an empty fish bag; that wears it a little. In rivers, jungle water and swamps it now and then brings up an aquarium plant from the bottom, on a reef a piece of coral.\nCraft: four string in a square with a stick below on the left.");
        a.accept("message.bettacraft.plants.none_here", "No floating plants there");
        a.accept("gui.bettacraft.tab.plants", "Plants");
        a.accept("message.bettacraft.plants.no_water", "The tank needs water for floating plants");
        a.accept("message.bettacraft.plants.full", "No room on the water surface");
        a.accept("message.bettacraft.plants.none", "No floating plants to take out");
        a.accept("message.bettacraft.plants.taken", "Took out %s floating plant(s), %s left");
        a.accept("message.bettacraft.plants.thinned", "Thinned out: %s floating plant(s) taken, %s left");
        a.accept("message.bettacraft.plants.duckweed_in_bottle", "A bit of duckweed came up with the water");
        a.accept("log.bettacraft.plants_full", "Floating plants cover %s%% of the surface: no more offshoots");
        a.accept("log.bettacraft.plant_added", "%s put in %s");
        a.accept("log.bettacraft.plants_thinned", "%s thinned out the floating plants (%s taken)");
        a.accept("log.bettacraft.pellets_on_leaves", "%s portion(s) of food stayed on the leaves and rot");
        a.accept("gui.bettacraft.plants.thin", "Thin out");
        a.accept("gui.bettacraft.plants.thin_tooltip", "Takes out half of the floating plants (lily pads stay); you get them as items");
        a.accept("gui.bettacraft.plants.count", "Floating plants: %s (at most %s)");
        a.accept("gui.bettacraft.plants.coverage", "Cover: %s %% (up to %s %%)");
        a.accept("gui.bettacraft.plants.none", "No floating plants: use one on the tank");
        a.accept("gui.bettacraft.plants.species", "%s: %s");
        a.accept("gui.bettacraft.plants.light", "Light at the surface: %s (%s)");
        a.accept("gui.bettacraft.plants.light.dark", "too dark");
        a.accept("gui.bettacraft.plants.light.weak", "weak");
        a.accept("gui.bettacraft.plants.light.good", "good");
        a.accept("gui.bettacraft.plants.light.strong", "strong");
        a.accept("gui.bettacraft.plants.growth_off", "Growth is off (server config)");
        a.accept("gui.bettacraft.plants.too_dark", "No growth: too dark (tank light, daylight)");
        a.accept("gui.bettacraft.plants.full", "Surface full: no new offshoots");
        a.accept("gui.bettacraft.plants.growing", "Growing (light and nutrients)");
        a.accept("gui.bettacraft.plants.uptake", "Improves water quality: +%s %% per day");
        a.accept("gui.bettacraft.plants.dense", "Dense cover (from %s %%): shade, feeder food stays on the floating plants");
        a.accept("gui.bettacraft.plants.hint", "Hand or net: take out");
        a.accept("gui.bettacraft.breeding.cond.plants", "Floating plants: a good nest site (faster ready)");
        a.accept("gui.bettacraft.breeding.warn.dense_plants", "Floating plants cover the surface densely: thin them out");
        a.accept("jade.bettacraft.tank.plants", "Floating plants: %s (%s%% cover)");
        a.accept("bettacraft.configuration.floatingPlants", "Floating plants");
        a.accept("bettacraft.configuration.floatingPlants.tooltip", "Floating plants on the water surface of tanks: growth, cover, waste uptake and how to find them");
        a.accept("bettacraft.configuration.growthSpeed", "Growth speed");
        a.accept("bettacraft.configuration.growthSpeed.tooltip", "Growth speed of floating plants (1 = normal, 0 = they never grow or multiply)");
        a.accept("bettacraft.configuration.maxCoverage", "Most cover");
        a.accept("bettacraft.configuration.maxCoverage.tooltip", "Share of the water surface covered by leaves above which no new offshoots form (0.6 = 60%)");
        a.accept("bettacraft.configuration.denseCoverFrom", "Dense cover from");
        a.accept("bettacraft.configuration.denseCoverFrom.tooltip", "From this cover the menu warns, the plants shade each other (slower growth) and some food of the feeder stays on the leaves");
        a.accept("bettacraft.configuration.wasteUptake", "Waste uptake");
        a.accept("bettacraft.configuration.wasteUptake.tooltip", "Water quality per in-game day the plants take up for each block of leaf area per water block, while they have light (0 = off)");
        a.accept("bettacraft.configuration.breedingBonus", "Breeding bonus of plants");
        a.accept("bettacraft.configuration.breedingBonus.tooltip", "Floating plants (at least 10% cover) make a male ready for a nest this many times faster (1 = off)");
        a.accept("bettacraft.configuration.pelletsOnLeaves", "Food on the leaves");
        a.accept("bettacraft.configuration.pelletsOnLeaves.tooltip", "Share of the feeder's food that stays on the leaves under a full cover and rots (starts at the dense cover, 0 = off)");
        a.accept("bettacraft.configuration.maxPerTank", "Most plants per tank");
        a.accept("bettacraft.configuration.maxPerTank.tooltip", "Most floating plants one tank holds");
        a.accept("bettacraft.configuration.bottleDuckweedChance", "Duckweed from swamp water");
        a.accept("bettacraft.configuration.bottleDuckweedChance.tooltip", "Chance that filling a glass bottle with swamp water also brings up duckweed");
        a.accept("bettacraft.configuration.fishingChance", "Floating plants from fishing");
        a.accept("bettacraft.configuration.fishingChance.tooltip", "Chance that fishing in a swamp or mangrove swamp brings up a floating plant instead of the catch");
    }



    /** M28 part a: more Anubias, Bucephalandras and stem plants. */
    private static void m28Plants(BiConsumer<String, String> a) {
        a.accept("item.bettacraft.anubias_nana_petite", "Anubias Nana 'Petite'");
        a.accept("block.bettacraft.anubias_nana_petite", "Anubias Nana 'Petite'");
        a.accept("info.bettacraft.anubias_nana_petite", "The smallest Anubias: tiny, dark green leaves close on the rhizome; grows very slowly.\nPlant it in a tank interior on the top or a side of stone, wood or decoration (also the sides of the substrate, not the glass); it grows away from that face and, full-grown, spreads onto free sides nearby. From a cutting it grows into a plant of many blocks, about 30 days to full size with little light, nutrients (waste in the water) and 20-30 °C, also while nobody is inside.\nFind it: fishing in jungles, sometimes the aquarium net in jungle water; cuttings from trimming.\nShears: trim it (cuttings), inside or from outside on the tank where you look. Break the root: take the whole plant out. Break a rhizome piece to divide it (half of it as an item).");
        a.accept("item.bettacraft.anubias_pinto", "Anubias 'Pinto'");
        a.accept("block.bettacraft.anubias_pinto", "Anubias 'Pinto'");
        a.accept("info.bettacraft.anubias_pinto", "A rare Anubias with white marbled leaves; grows very slowly.\nPlant it in a tank interior on the top or a side of stone, wood or decoration (also the sides of the substrate, not the glass); it grows away from that face and, full-grown, spreads onto free sides nearby. From a cutting it grows into a plant of many blocks, about 32 days to full size with little light, nutrients (waste in the water) and 20-30 °C, also while nobody is inside.\nFind it: rarely when fishing in jungles; cuttings from trimming.\nShears: trim it (cuttings), inside or from outside on the tank where you look. Break the root: take the whole plant out. Break a rhizome piece to divide it (half of it as an item).");
        a.accept("item.bettacraft.anubias_white", "Anubias 'White'");
        a.accept("block.bettacraft.anubias_white", "Anubias 'White'");
        a.accept("info.bettacraft.anubias_white", "Almost white leaves, the young ones pure white; needs a little more light than the green Anubias.\nPlant it in a tank interior on the top or a side of stone, wood or decoration (also the sides of the substrate, not the glass); it grows away from that face and, full-grown, spreads onto free sides nearby. From a cutting it grows into a plant of many blocks, about 30 days to full size with medium light, nutrients (waste in the water) and 20-30 °C, also while nobody is inside.\nFind it: rarely when fishing in jungles; cuttings from trimming.\nShears: trim it (cuttings), inside or from outside on the tank where you look. Break the root: take the whole plant out. Break a rhizome piece to divide it (half of it as an item).");
        a.accept("item.bettacraft.anubias_coffeefolia", "Anubias Coffeefolia");
        a.accept("block.bettacraft.anubias_coffeefolia", "Anubias Coffeefolia");
        a.accept("info.bettacraft.anubias_coffeefolia", "Dark green, puckered leaves like those of the coffee plant; the young leaves are reddish brown.\nPlant it in a tank interior on the top or a side of stone, wood or decoration (also the sides of the substrate, not the glass); it grows away from that face and, full-grown, spreads onto free sides nearby. From a cutting it grows into a plant of many blocks, about 25 days to full size with little light, nutrients (waste in the water) and 20-30 °C, also while nobody is inside.\nFind it: fishing in jungles, sometimes the aquarium net in jungle water; cuttings from trimming.\nShears: trim it (cuttings), inside or from outside on the tank where you look. Break the root: take the whole plant out. Break a rhizome piece to divide it (half of it as an item).");
        a.accept("item.bettacraft.anubias_barteri_round_leaf", "Anubias Barteri 'Round Leaf'");
        a.accept("block.bettacraft.anubias_barteri_round_leaf", "Anubias Barteri 'Round Leaf'");
        a.accept("info.bettacraft.anubias_barteri_round_leaf", "Large, almost round leaves on long stalks; grows very slowly.\nPlant it in a tank interior on the top or a side of stone, wood or decoration (also the sides of the substrate, not the glass); it grows away from that face and, full-grown, spreads onto free sides nearby. From a cutting it grows into a plant of many blocks, about 28 days to full size with little light, nutrients (waste in the water) and 20-30 °C, also while nobody is inside.\nFind it: fishing in jungles, sometimes the aquarium net in jungle water; cuttings from trimming.\nShears: trim it (cuttings), inside or from outside on the tank where you look. Break the root: take the whole plant out. Break a rhizome piece to divide it (half of it as an item).");
        a.accept("item.bettacraft.bucephalandra_kedagang", "Bucephalandra 'Kedagang'");
        a.accept("block.bettacraft.bucephalandra_kedagang", "Bucephalandra 'Kedagang'");
        a.accept("info.bettacraft.bucephalandra_kedagang", "Narrow, dark green leaves with a bluish shimmer.\nPlant it in a tank interior on the top or a side of stone, wood or decoration (also the sides of the substrate, not the glass); it grows away from that face and, full-grown, spreads onto free sides nearby. From a cutting it grows into a plant of many blocks, about 22 days to full size with little light, nutrients (waste in the water) and 20-30 °C, also while nobody is inside.\nFind it: fishing in rivers, sometimes the aquarium net in rivers; cuttings from trimming.\nShears: trim it (cuttings), inside or from outside on the tank where you look. Break the root: take the whole plant out. Break a rhizome piece to divide it (half of it as an item).");
        a.accept("item.bettacraft.bucephalandra_theia", "Bucephalandra 'Theia'");
        a.accept("block.bettacraft.bucephalandra_theia", "Bucephalandra 'Theia'");
        a.accept("info.bettacraft.bucephalandra_theia", "Bright green, slightly wavy leaves on a compact rhizome.\nPlant it in a tank interior on the top or a side of stone, wood or decoration (also the sides of the substrate, not the glass); it grows away from that face and, full-grown, spreads onto free sides nearby. From a cutting it grows into a plant of many blocks, about 20 days to full size with little light, nutrients (waste in the water) and 20-30 °C, also while nobody is inside.\nFind it: fishing in rivers, sometimes the aquarium net in rivers; cuttings from trimming.\nShears: trim it (cuttings), inside or from outside on the tank where you look. Break the root: take the whole plant out. Break a rhizome piece to divide it (half of it as an item).");
        a.accept("item.bettacraft.bucephalandra_godzilla", "Bucephalandra 'Godzilla'");
        a.accept("block.bettacraft.bucephalandra_godzilla", "Bucephalandra 'Godzilla'");
        a.accept("info.bettacraft.bucephalandra_godzilla", "A large Bucephalandra with broad, wavy leaves, olive brown and redder under strong light.\nPlant it in a tank interior on the top or a side of stone, wood or decoration (also the sides of the substrate, not the glass); it grows away from that face and, full-grown, spreads onto free sides nearby. From a cutting it grows into a plant of many blocks, about 24 days to full size with little light, nutrients (waste in the water) and 20-30 °C, also while nobody is inside.\nFind it: fishing in rivers; cuttings from trimming.\nShears: trim it (cuttings), inside or from outside on the tank where you look. Break the root: take the whole plant out. Break a rhizome piece to divide it (half of it as an item).");
        a.accept("item.bettacraft.bucephalandra_pink_lady", "Bucephalandra 'Pink Lady'");
        a.accept("block.bettacraft.bucephalandra_pink_lady", "Bucephalandra 'Pink Lady'");
        a.accept("info.bettacraft.bucephalandra_pink_lady", "Greenish leaves that turn white and pink only under strong light (best an LED panel or a high-power LED).\nPlant it in a tank interior on the top or a side of stone, wood or decoration (also the sides of the substrate, not the glass); it grows away from that face and, full-grown, spreads onto free sides nearby. From a cutting it grows into a plant of many blocks, about 24 days to full size with medium light, nutrients (waste in the water) and 20-30 °C, also while nobody is inside.\nFind it: rarely when fishing in rivers; cuttings from trimming.\nShears: trim it (cuttings), inside or from outside on the tank where you look. Break the root: take the whole plant out. Break a rhizome piece to divide it (half of it as an item).");
        a.accept("item.bettacraft.bucephalandra_mini_pink", "Bucephalandra 'Mini Pink'");
        a.accept("block.bettacraft.bucephalandra_mini_pink", "Bucephalandra 'Mini Pink'");
        a.accept("info.bettacraft.bucephalandra_mini_pink", "A small Bucephalandra; its tiny leaves turn pink only under strong light (best an LED panel or a high-power LED).\nPlant it in a tank interior on the top or a side of stone, wood or decoration (also the sides of the substrate, not the glass); it grows away from that face and, full-grown, spreads onto free sides nearby. From a cutting it grows into a plant of many blocks, about 22 days to full size with medium light, nutrients (waste in the water) and 20-30 °C, also while nobody is inside.\nFind it: rarely when fishing in rivers; cuttings from trimming.\nShears: trim it (cuttings), inside or from outside on the tank where you look. Break the root: take the whole plant out. Break a rhizome piece to divide it (half of it as an item).");
        a.accept("item.bettacraft.bucephalandra_snow_white", "Bucephalandra 'Snow White'");
        a.accept("block.bettacraft.bucephalandra_snow_white", "Bucephalandra 'Snow White'");
        a.accept("info.bettacraft.bucephalandra_snow_white", "Also sold as 'Biblis': greenish leaves that turn almost white only under strong light (best an LED panel or a high-power LED).\nPlant it in a tank interior on the top or a side of stone, wood or decoration (also the sides of the substrate, not the glass); it grows away from that face and, full-grown, spreads onto free sides nearby. From a cutting it grows into a plant of many blocks, about 26 days to full size with medium light, nutrients (waste in the water) and 20-30 °C, also while nobody is inside.\nFind it: rarely when fishing in rivers; cuttings from trimming.\nShears: trim it (cuttings), inside or from outside on the tank where you look. Break the root: take the whole plant out. Break a rhizome piece to divide it (half of it as an item).");
        a.accept("item.bettacraft.ludwigia_super_red", "Ludwigia 'Super Red'");
        a.accept("block.bettacraft.ludwigia_super_red", "Ludwigia 'Super Red'");
        a.accept("info.bettacraft.ludwigia_super_red", "A Ludwigia bred for its colour: deep wine-red leaves, the reddest under strong light. Grows well only with CO2.\nPlant it in a tank interior on substrate; grows up to the water surface. From a cutting it grows into a plant of many blocks, about 3.5 days to full size with strong light (a lit tank light), nutrients (waste in the water) and 20-30 °C, also while nobody is inside.\nFind it: rarely when fishing in swamps; cuttings from trimming.\nShears: trim it (cuttings), inside or from outside on the tank where you look. Break the root: take the whole plant out. Full-grown it forms side shoots; at the surface it shades the tank.");
        a.accept("item.bettacraft.rotala_hra", "Rotala 'H'ra'");
        a.accept("block.bettacraft.rotala_hra", "Rotala 'H'ra'");
        a.accept("info.bettacraft.rotala_hra", "A Rotala with narrow leaves that turn orange and pink under strong light. Grows well only with CO2.\nPlant it in a tank interior on substrate; grows up to the water surface. From a cutting it grows into a plant of many blocks, about 3 days to full size with strong light (a lit tank light), nutrients (waste in the water) and 20-30 °C, also while nobody is inside.\nFind it: fishing in swamps, sometimes the aquarium net in swamps; cuttings from trimming.\nShears: trim it (cuttings), inside or from outside on the tank where you look. Break the root: take the whole plant out. Full-grown it forms side shoots; at the surface it shades the tank.");
        a.accept("item.bettacraft.rotala_wallichii", "Rotala Wallichii");
        a.accept("block.bettacraft.rotala_wallichii", "Rotala Wallichii");
        a.accept("info.bettacraft.rotala_wallichii", "Fine needle leaves in whorls with pink tips; needs very strong light, CO2 and soft water.\nPlant it in a tank interior on substrate; grows up to the water surface. From a cutting it grows into a plant of many blocks, about 3.5 days to full size with very strong light (an LED panel or a high-power LED), nutrients (waste in the water) and 20-30 °C, also while nobody is inside.\nFind it: rarely when fishing in swamps; cuttings from trimming.\nShears: trim it (cuttings), inside or from outside on the tank where you look. Break the root: take the whole plant out. Full-grown it forms side shoots; at the surface it shades the tank.");
        a.accept("item.bettacraft.hygrophila_pinnatifida", "Hygrophila Pinnatifida");
        a.accept("block.bettacraft.hygrophila_pinnatifida", "Hygrophila Pinnatifida");
        a.accept("info.bettacraft.hygrophila_pinnatifida", "Deeply lobed, olive brown leaves, reddish under strong light; roots in the substrate and also on stone and wood.\nPlant it in a tank interior on substrate or on stone and wood; grows up to the water surface. From a cutting it grows into a plant of many blocks, about 5 days to full size with medium light, nutrients (waste in the water) and 20-30 °C, also while nobody is inside.\nFind it: fishing in rivers, sometimes the aquarium net in rivers; cuttings from trimming.\nShears: trim it (cuttings), inside or from outside on the tank where you look. Break the root: take the whole plant out. Full-grown it forms side shoots; at the surface it shades the tank.");
        a.accept("item.bettacraft.pogostemon_helferi", "Pogostemon Helferi 'Downoi'");
        a.accept("block.bettacraft.pogostemon_helferi", "Pogostemon Helferi 'Downoi'");
        a.accept("info.bettacraft.pogostemon_helferi", "A low bush of crinkled, light green leaves; stays small. Grows well only with CO2.\nPlant it in a tank interior on substrate; stays low. From a cutting it grows into a plant of many blocks, about 6 days to full size with strong light (a lit tank light), nutrients (waste in the water) and 20-30 °C, also while nobody is inside.\nFind it: fishing in rivers, sometimes the aquarium net in rivers; cuttings from trimming.\nShears: trim it (cuttings), inside or from outside on the tank where you look. Break the root: take the whole plant out. Full-grown it forms side shoots.");
        a.accept("item.bettacraft.limnophila_sessiliflora", "Limnophila Sessiliflora");
        a.accept("block.bettacraft.limnophila_sessiliflora", "Limnophila Sessiliflora");
        a.accept("info.bettacraft.limnophila_sessiliflora", "Soft, feathery whorls of light green leaves; grows fast and is undemanding.\nPlant it in a tank interior on substrate; grows up to the water surface. From a cutting it grows into a plant of many blocks, about 2.5 days to full size with medium light, nutrients (waste in the water) and 20-30 °C, also while nobody is inside.\nFind it: fishing in swamps, sometimes the aquarium net in swamps; cuttings from trimming.\nShears: trim it (cuttings), inside or from outside on the tank where you look. Break the root: take the whole plant out. Full-grown it forms side shoots; at the surface it shades the tank.");
        a.accept("item.bettacraft.myriophyllum_red", "Myriophyllum 'Red'");
        a.accept("block.bettacraft.myriophyllum_red", "Myriophyllum 'Red'");
        a.accept("info.bettacraft.myriophyllum_red", "Feathery red whorls; needs strong light, CO2 and soft water.\nPlant it in a tank interior on substrate; grows up to the water surface. From a cutting it grows into a plant of many blocks, about 3 days to full size with strong light (a lit tank light), nutrients (waste in the water) and 20-30 °C, also while nobody is inside.\nFind it: fishing in swamps, sometimes the aquarium net in swamps; cuttings from trimming.\nShears: trim it (cuttings), inside or from outside on the tank where you look. Break the root: take the whole plant out. Full-grown it forms side shoots; at the surface it shades the tank.");
        a.accept("item.bettacraft.bacopa_caroliniana", "Bacopa Caroliniana");
        a.accept("block.bettacraft.bacopa_caroliniana", "Bacopa Caroliniana");
        a.accept("info.bettacraft.bacopa_caroliniana", "Thick, round leaves on sturdy stems; the tips turn copper under strong light.\nPlant it in a tank interior on substrate; grows up to the water surface. From a cutting it grows into a plant of many blocks, about 4 days to full size with medium light, nutrients (waste in the water) and 20-30 °C, also while nobody is inside.\nFind it: fishing in swamps, sometimes the aquarium net in swamps; cuttings from trimming.\nShears: trim it (cuttings), inside or from outside on the tank where you look. Break the root: take the whole plant out. Full-grown it forms side shoots; at the surface it shades the tank.");
    }

    /** M28 part b: carpets, mosses, rosettes and tubers, the new floating plants, the rolling Marimo. */
    private static void m28bPlants(BiConsumer<String, String> a) {
        a.accept("item.bettacraft.hemianthus_callitrichoides", "Hemianthus Callitrichoides 'Cuba'");
        a.accept("block.bettacraft.hemianthus_callitrichoides", "Hemianthus Callitrichoides 'Cuba'");
        a.accept("info.bettacraft.hemianthus_callitrichoides", "The finest carpet of all: tiny, bright green leaves in a dense cushion. Needs very strong light and grows well only with CO2.\nPlant it in a tank interior on substrate. From a cutting it grows into a plant of many blocks, about 4 days to full size with very strong light (an LED panel or a high-power LED), nutrients (waste in the water) and 20-30 °C, also while nobody is inside.\nFind it: rarely when fishing in rivers, rarely the aquarium net in rivers; cuttings from trimming.\nShears: trim it (cuttings), inside or from outside on the tank where you look. Break the root: take the whole plant out. Full-grown it sends out runners.");
        a.accept("item.bettacraft.eleocharis_acicularis", "Eleocharis (Hairgrass)");
        a.accept("block.bettacraft.eleocharis_acicularis", "Eleocharis (Hairgrass)");
        a.accept("info.bettacraft.eleocharis_acicularis", "Hairgrass: a lawn of thin, upright needles that spreads by runners.\nPlant it in a tank interior on substrate. From a cutting it grows into a plant of many blocks, about 3.5 days to full size with medium light, nutrients (waste in the water) and 20-30 °C, also while nobody is inside.\nFind it: fishing in swamps, sometimes the aquarium net in swamps; cuttings from trimming.\nShears: trim it (cuttings), inside or from outside on the tank where you look. Break the root: take the whole plant out. Full-grown it sends out runners.");
        a.accept("item.bettacraft.staurogyne_repens", "Staurogyne Repens");
        a.accept("block.bettacraft.staurogyne_repens", "Staurogyne Repens");
        a.accept("info.bettacraft.staurogyne_repens", "A low, bushy carpet of short shoots with small lanceolate leaves; undemanding.\nPlant it in a tank interior on substrate. From a cutting it grows into a plant of many blocks, about 4.5 days to full size with medium light, nutrients (waste in the water) and 20-30 °C, also while nobody is inside.\nFind it: fishing in jungles, sometimes the aquarium net in jungle water; cuttings from trimming.\nShears: trim it (cuttings), inside or from outside on the tank where you look. Break the root: take the whole plant out. Full-grown it sends out runners.");
        a.accept("item.bettacraft.marsilea_hirsuta", "Marsilea (Water Clover)");
        a.accept("block.bettacraft.marsilea_hirsuta", "Marsilea (Water Clover)");
        a.accept("info.bettacraft.marsilea_hirsuta", "Water clover: a slow carpet of small four-leaved clovers on thin stalks; content with little light.\nPlant it in a tank interior on substrate. From a cutting it grows into a plant of many blocks, about 6 days to full size with little light, nutrients (waste in the water) and 20-30 °C, also while nobody is inside.\nFind it: fishing in swamps, sometimes the aquarium net in swamps; cuttings from trimming.\nShears: trim it (cuttings), inside or from outside on the tank where you look. Break the root: take the whole plant out. Full-grown it sends out runners.");
        a.accept("item.bettacraft.christmas_moss", "Christmas Moss");
        a.accept("block.bettacraft.christmas_moss", "Christmas Moss");
        a.accept("info.bettacraft.christmas_moss", "A moss whose flat fronds stand in tiers like little fir trees.\nPlant it in a tank interior on any solid block. From a cutting it grows into a plant of many blocks, about 8 days to full size with little light, nutrients (waste in the water) and 20-30 °C, also while nobody is inside.\nFind it: fishing in rivers, sometimes the aquarium net in rivers; cuttings from trimming.\nShears: trim it (cuttings), inside or from outside on the tank where you look. Break the root: take the whole plant out.");
        a.accept("item.bettacraft.flame_moss", "Flame Moss");
        a.accept("block.bettacraft.flame_moss", "Flame Moss");
        a.accept("info.bettacraft.flame_moss", "A moss that grows in upright, twisted tufts like little green flames.\nPlant it in a tank interior on any solid block. From a cutting it grows into a plant of many blocks, about 8 days to full size with little light, nutrients (waste in the water) and 20-30 °C, also while nobody is inside.\nFind it: fishing in rivers, sometimes the aquarium net in rivers; cuttings from trimming.\nShears: trim it (cuttings), inside or from outside on the tank where you look. Break the root: take the whole plant out.");
        a.accept("item.bettacraft.riccia_fluitans", "Riccia (Crystalwort)");
        a.accept("block.bettacraft.riccia_fluitans", "Riccia (Crystalwort)");
        a.accept("info.bettacraft.riccia_fluitans", "A liverwort of forked, bright green thalli: tied onto stone or wood it grows into a shining cushion, on the surface it floats; males like to build their bubble nest in it.\nTie it onto stone or wood in a tank interior (rocks, roots, decoration), or use it on a tank from outside: then it floats on the surface like a floating plant. From a cutting it grows into a plant of many blocks, about 4 days to full size with strong light (a lit tank light), nutrients (waste in the water) and 20-30 °C, also while nobody is inside.\nFind it: fishing in swamps, sometimes the aquarium net in swamps; cuttings from trimming.\nShears: trim it (cuttings), inside or from outside on the tank where you look. Break the root: take the whole plant out.");
        a.accept("item.bettacraft.marimo", "Marimo Ball");
        a.accept("block.bettacraft.marimo", "Marimo Ball");
        a.accept("info.bettacraft.marimo", "A velvety ball of green algae: grows extremely slowly, never minds cool water and lives practically forever. In the current of a filter or outlet it rolls slowly over the floor.\nPut it in a tank interior on the floor or any solid block. From a cutting it grows into a plant of many blocks, about 60 days to full size with little light, nutrients (waste in the water) and 5-30 °C, also while nobody is inside.\nFind it: rarely when fishing in rivers, rarely the aquarium net in rivers; cuttings from trimming.\nShears: trim it (cuttings), inside or from outside on the tank where you look. Break the root: take the whole plant out. It rolls with the current (config features.aquaticPlants.marimoRolling).");
        a.accept("item.bettacraft.echinodorus_red_diamond", "Echinodorus 'Red Diamond'");
        a.accept("block.bettacraft.echinodorus_red_diamond", "Echinodorus 'Red Diamond'");
        a.accept("info.bettacraft.echinodorus_red_diamond", "A compact sword plant with wine-red leaves, the redder the stronger the light.\nPlant it in a tank interior on substrate (the interior floor with a substrate, sand, gravel or dirt). From a cutting it grows into a plant of many blocks, about 8 days to full size with medium light, nutrients (waste in the water) and 20-30 °C, also while nobody is inside.\nFind it: fishing in jungles, sometimes the aquarium net in jungle water; cuttings from trimming.\nShears: trim it (cuttings), inside or from outside on the tank where you look. Break the root: take the whole plant out.");
        a.accept("item.bettacraft.cryptocoryne_parva", "Cryptocoryne Parva");
        a.accept("block.bettacraft.cryptocoryne_parva", "Cryptocoryne Parva");
        a.accept("info.bettacraft.cryptocoryne_parva", "The smallest Cryptocoryne: narrow little leaves that slowly grow into a lawn by runners.\nPlant it in a tank interior on substrate (the interior floor with a substrate, sand, gravel or dirt). From a cutting it grows into a plant of many blocks, about 16 days to full size with little light, nutrients (waste in the water) and 20-30 °C, also while nobody is inside.\nFind it: fishing in rivers, sometimes the aquarium net in rivers; cuttings from trimming.\nShears: trim it (cuttings), inside or from outside on the tank where you look. Break the root: take the whole plant out. Full-grown it sends out runners.");
        a.accept("item.bettacraft.sagittaria_subulata", "Sagittaria Subulata");
        a.accept("block.bettacraft.sagittaria_subulata", "Sagittaria Subulata");
        a.accept("info.bettacraft.sagittaria_subulata", "Dwarf sagittaria: grass-like, narrow leaves; spreads quickly by runners.\nPlant it in a tank interior on substrate (the interior floor with a substrate, sand, gravel or dirt). From a cutting it grows into a plant of many blocks, about 4 days to full size with little light, nutrients (waste in the water) and 20-30 °C, also while nobody is inside.\nFind it: fishing in rivers, sometimes the aquarium net in rivers; cuttings from trimming.\nShears: trim it (cuttings), inside or from outside on the tank where you look. Break the root: take the whole plant out. Full-grown it sends out runners.");
        a.accept("item.bettacraft.aponogeton_ulvaceus", "Aponogeton Ulvaceus");
        a.accept("block.bettacraft.aponogeton_ulvaceus", "Aponogeton Ulvaceus");
        a.accept("info.bettacraft.aponogeton_ulvaceus", "Long, light green, undulate leaves from a tuber; grown up it raises a flower spike to the surface.\nPlant it in a tank interior on substrate. From a cutting it grows into a plant of many blocks, about 6 days to full size with medium light, nutrients (waste in the water) and 20-30 °C, also while nobody is inside.\nFind it: fishing in rivers, sometimes the aquarium net in swamps; cuttings from trimming.\nShears: trim it (cuttings), inside or from outside on the tank where you look. Break the root: take the whole plant out.");
        a.accept("item.bettacraft.nymphaea_lotus_green", "Green Tiger Lotus");
        a.accept("block.bettacraft.nymphaea_lotus_green", "Green Tiger Lotus");
        a.accept("info.bettacraft.nymphaea_lotus_green", "The green form of the tiger lotus (Nymphaea lotus): green leaves with brown spots from a tuber; grown up it sends floating leaves to the surface.\nPlant it in a tank interior on substrate. From a cutting it grows into a plant of many blocks, about 6 days to full size with medium light, nutrients (waste in the water) and 20-30 °C, also while nobody is inside.\nFind it: fishing in jungles, sometimes the aquarium net in swamps; cuttings from trimming.\nShears: trim it (cuttings), inside or from outside on the tank where you look. Break the root: take the whole plant out. The floating leaves shade the tank like floating plants.");
        a.accept("item.bettacraft.water_lettuce", "Water Lettuce");
        a.accept("tooltip.bettacraft.water_lettuce", "Velvety rosettes, long feathery roots");
        a.accept("info.bettacraft.water_lettuce", "Water lettuce (Pistia stratiotes): rosettes of velvety, ribbed leaves standing up like a cup, with long feathery roots; takes up much waste. Use it on a tank: it floats where you look at the water.\nGrows with light and nutrients, forms offshoots and takes up waste.\nFind it: fishing in swamps and mangrove swamps.\nTake plants out: right-click the surface with an empty hand or an aquarium net; net + sneak thins the whole tank out by half.");
        a.accept("item.bettacraft.hornwort", "Hornwort");
        a.accept("tooltip.bettacraft.hornwort", "Free-floating shoots deep into the water");
        a.accept("info.bettacraft.hornwort", "Hornwort (Ceratophyllum demersum) has no roots: its shoots with whorls of stiff leaves float free just under the surface and hang deep into the water. Grows fast and takes up the most waste. Use it on a tank: it floats where you look at the water.\nGrows with light and nutrients, forms offshoots and takes up waste.\nFind it: fishing in swamps and mangrove swamps.\nTake plants out: right-click the surface with an empty hand or an aquarium net; net + sneak thins the whole tank out by half.");
    }

    /** M13: aquarium plants. */
    private static void m13(BiConsumer<String, String> a) {
        a.accept("item.bettacraft.java_fern", "Java Fern");
        a.accept("block.bettacraft.java_fern", "Java Fern");
        a.accept("info.bettacraft.java_fern", "A robust fern with long, lance-shaped fronds on a creeping rhizome.\nPlant it in a tank interior on the top or a side of stone, wood or decoration (also the sides of the substrate, not the glass); it grows away from that face and, full-grown, spreads onto free sides nearby. From a cutting it grows into a plant of many blocks, about 12 days to full size with little light, nutrients (waste in the water) and 20-30 °C, also while nobody is inside.\nFind it: fishing in jungles and rivers; cuttings from trimming.\nShears: trim it (cuttings), inside or from outside on the tank where you look. Break the root: take the whole plant out. Break a rhizome piece to divide it (half of it as an item).");
        a.accept("item.bettacraft.anubias_nana", "Anubias Nana");
        a.accept("block.bettacraft.anubias_nana", "Anubias Nana");
        a.accept("info.bettacraft.anubias_nana", "Dark green, leathery leaves on short stalks; grows very slowly.\nPlant it in a tank interior on the top or a side of stone, wood or decoration (also the sides of the substrate, not the glass); it grows away from that face and, full-grown, spreads onto free sides nearby. From a cutting it grows into a plant of many blocks, about 25 days to full size with little light, nutrients (waste in the water) and 20-30 °C, also while nobody is inside.\nFind it: fishing in jungles and rivers; cuttings from trimming.\nShears: trim it (cuttings), inside or from outside on the tank where you look. Break the root: take the whole plant out. Break a rhizome piece to divide it (half of it as an item).");
        a.accept("item.bettacraft.bucephalandra_green_wavy", "Bucephalandra 'Green Wavy'");
        a.accept("block.bettacraft.bucephalandra_green_wavy", "Bucephalandra 'Green Wavy'");
        a.accept("info.bettacraft.bucephalandra_green_wavy", "Small wavy green leaves on a compact rhizome.\nPlant it in a tank interior on the top or a side of stone, wood or decoration (also the sides of the substrate, not the glass); it grows away from that face and, full-grown, spreads onto free sides nearby. From a cutting it grows into a plant of many blocks, about 20 days to full size with little light, nutrients (waste in the water) and 20-30 °C, also while nobody is inside.\nFind it: fishing in jungles and rivers; cuttings from trimming.\nShears: trim it (cuttings), inside or from outside on the tank where you look. Break the root: take the whole plant out. Break a rhizome piece to divide it (half of it as an item).");
        a.accept("item.bettacraft.bucephalandra_brownie_red", "Bucephalandra 'Brownie Red'");
        a.accept("block.bettacraft.bucephalandra_brownie_red", "Bucephalandra 'Brownie Red'");
        a.accept("info.bettacraft.bucephalandra_brownie_red", "Brown leaves that turn red under strong light.\nPlant it in a tank interior on the top or a side of stone, wood or decoration (also the sides of the substrate, not the glass); it grows away from that face and, full-grown, spreads onto free sides nearby. From a cutting it grows into a plant of many blocks, about 22 days to full size with little light, nutrients (waste in the water) and 20-30 °C, also while nobody is inside.\nFind it: rarely when fishing in jungles and rivers; cuttings from trimming.\nShears: trim it (cuttings), inside or from outside on the tank where you look. Break the root: take the whole plant out. Break a rhizome piece to divide it (half of it as an item).");
        a.accept("item.bettacraft.bucephalandra_blue", "Bucephalandra 'Blue'");
        a.accept("block.bettacraft.bucephalandra_blue", "Bucephalandra 'Blue'");
        a.accept("info.bettacraft.bucephalandra_blue", "Dark leaves with a bluish shimmer.\nPlant it in a tank interior on the top or a side of stone, wood or decoration (also the sides of the substrate, not the glass); it grows away from that face and, full-grown, spreads onto free sides nearby. From a cutting it grows into a plant of many blocks, about 22 days to full size with little light, nutrients (waste in the water) and 20-30 °C, also while nobody is inside.\nFind it: rarely when fishing in jungles and rivers; cuttings from trimming.\nShears: trim it (cuttings), inside or from outside on the tank where you look. Break the root: take the whole plant out. Break a rhizome piece to divide it (half of it as an item).");
        a.accept("item.bettacraft.bucephalandra_mini_needle", "Bucephalandra 'Mini Needle'");
        a.accept("block.bettacraft.bucephalandra_mini_needle", "Bucephalandra 'Mini Needle'");
        a.accept("info.bettacraft.bucephalandra_mini_needle", "Narrow, needle-like leaves; stays small.\nPlant it in a tank interior on the top or a side of stone, wood or decoration (also the sides of the substrate, not the glass); it grows away from that face and, full-grown, spreads onto free sides nearby. From a cutting it grows into a plant of many blocks, about 20 days to full size with little light, nutrients (waste in the water) and 20-30 °C, also while nobody is inside.\nFind it: fishing in jungles and rivers; cuttings from trimming.\nShears: trim it (cuttings), inside or from outside on the tank where you look. Break the root: take the whole plant out. Break a rhizome piece to divide it (half of it as an item).");
        a.accept("item.bettacraft.java_moss", "Java Moss");
        a.accept("block.bettacraft.java_moss", "Java Moss");
        a.accept("info.bettacraft.java_moss", "Fine moss that spreads in a cushion over stone, wood and the floor.\nPlant it in a tank interior on any solid block. From a cutting it grows into a plant of many blocks, about 6 days to full size with little light, nutrients (waste in the water) and 20-30 °C, also while nobody is inside.\nFind it: shears on a moss block next to water (lush caves), sometimes the aquarium net in rivers and jungle water; cuttings from trimming.\nShears: trim it (cuttings), inside or from outside on the tank where you look. Break the root: take the whole plant out.");
        a.accept("item.bettacraft.cryptocoryne_wendtii_green", "Cryptocoryne Wendtii (Green)");
        a.accept("block.bettacraft.cryptocoryne_wendtii_green", "Cryptocoryne Wendtii (Green)");
        a.accept("info.bettacraft.cryptocoryne_wendtii_green", "A rosette of green, slightly wavy leaves; sends out runners now and then.\nPlant it in a tank interior on substrate (the interior floor with a substrate, sand, gravel or dirt). From a cutting it grows into a plant of many blocks, about 9 days to full size with little light, nutrients (waste in the water) and 20-30 °C, also while nobody is inside.\nFind it: fishing in swamps, sometimes in a bottle of swamp water or the aquarium net in swamps; cuttings from trimming.\nShears: trim it (cuttings), inside or from outside on the tank where you look. Break the root: take the whole plant out.");
        a.accept("item.bettacraft.cryptocoryne_wendtii_brown", "Cryptocoryne Wendtii (Brown)");
        a.accept("block.bettacraft.cryptocoryne_wendtii_brown", "Cryptocoryne Wendtii (Brown)");
        a.accept("info.bettacraft.cryptocoryne_wendtii_brown", "Brown-red wavy leaves, redder under strong light; sends out runners now and then.\nPlant it in a tank interior on substrate (the interior floor with a substrate, sand, gravel or dirt). From a cutting it grows into a plant of many blocks, about 9 days to full size with medium light, nutrients (waste in the water) and 20-30 °C, also while nobody is inside.\nFind it: fishing in swamps, sometimes in a bottle of swamp water or the aquarium net in swamps; cuttings from trimming.\nShears: trim it (cuttings), inside or from outside on the tank where you look. Break the root: take the whole plant out.");
        a.accept("item.bettacraft.cryptocoryne_flamingo", "Cryptocoryne 'Flamingo'");
        a.accept("block.bettacraft.cryptocoryne_flamingo", "Cryptocoryne 'Flamingo'");
        a.accept("info.bettacraft.cryptocoryne_flamingo", "A rare crypt with whitish pink leaves that get brighter and pinker in strong light; slow.\nPlant it in a tank interior on substrate (the interior floor with a substrate, sand, gravel or dirt). From a cutting it grows into a plant of many blocks, about 14 days to full size with medium light, nutrients (waste in the water) and 20-30 °C, also while nobody is inside.\nFind it: rarely the aquarium net or fishing in swamps, rarely from the wandering trader; cuttings from trimming.\nShears: trim it (cuttings), inside or from outside on the tank where you look. Break the root: take the whole plant out.");
        a.accept("item.bettacraft.amazon_sword", "Amazon Sword");
        a.accept("block.bettacraft.amazon_sword", "Amazon Sword");
        a.accept("info.bettacraft.amazon_sword", "A large rosette of long, sword-shaped leaves: the centre piece of a big tank.\nPlant it in a tank interior on substrate (the interior floor with a substrate, sand, gravel or dirt). From a cutting it grows into a plant of many blocks, about 7 days to full size with medium light, nutrients (waste in the water) and 20-30 °C, also while nobody is inside.\nFind it: the aquarium net in jungle water (sometimes in rivers), rarely fishing in jungles, the wandering trader; cuttings from trimming.\nShears: trim it (cuttings), inside or from outside on the tank where you look. Break the root: take the whole plant out.");
        a.accept("item.bettacraft.rotala_rotundifolia", "Rotala Rotundifolia");
        a.accept("block.bettacraft.rotala_rotundifolia", "Rotala Rotundifolia");
        a.accept("info.bettacraft.rotala_rotundifolia", "A fast stem plant with small round leaves; the tips turn pink-red under strong light.\nPlant it in a tank interior on substrate; grows up to the water surface. From a cutting it grows into a plant of many blocks, about 2.5 days to full size with strong light (a lit tank light), nutrients (waste in the water) and 20-30 °C, also while nobody is inside.\nFind it: fishing in swamps, sometimes in a bottle of swamp water; cuttings from trimming.\nShears: trim it (cuttings), inside or from outside on the tank where you look. Break the root: take the whole plant out. Full-grown it forms side shoots; at the surface it shades the tank.");
        a.accept("item.bettacraft.ludwigia_repens", "Ludwigia Repens");
        a.accept("block.bettacraft.ludwigia_repens", "Ludwigia Repens");
        a.accept("info.bettacraft.ludwigia_repens", "A fast stem plant with copper-red leaves, redder under strong light.\nPlant it in a tank interior on substrate; grows up to the water surface. From a cutting it grows into a plant of many blocks, about 3 days to full size with medium light, nutrients (waste in the water) and 20-30 °C, also while nobody is inside.\nFind it: fishing in swamps, sometimes in a bottle of swamp water; cuttings from trimming.\nShears: trim it (cuttings), inside or from outside on the tank where you look. Break the root: take the whole plant out. Full-grown it forms side shoots; at the surface it shades the tank.");
        a.accept("item.bettacraft.alternanthera_reineckii", "Alternanthera Reineckii");
        a.accept("block.bettacraft.alternanthera_reineckii", "Alternanthera Reineckii");
        a.accept("info.bettacraft.alternanthera_reineckii", "A stem plant with deep red leaves; needs strong light.\nPlant it in a tank interior on substrate; grows up to the water surface. From a cutting it grows into a plant of many blocks, about 3.5 days to full size with strong light (a lit tank light), nutrients (waste in the water) and 20-30 °C, also while nobody is inside.\nFind it: the aquarium net in swamps, jungle water and rivers, rarely fishing in swamps, the wandering trader; cuttings from trimming.\nShears: trim it (cuttings), inside or from outside on the tank where you look. Break the root: take the whole plant out. Full-grown it forms side shoots; at the surface it shades the tank.");
        a.accept("item.bettacraft.vallisneria", "Vallisneria");
        a.accept("block.bettacraft.vallisneria", "Vallisneria");
        a.accept("info.bettacraft.vallisneria", "Long ribbon leaves up to the surface; spreads quickly by runners.\nPlant it in a tank interior on substrate; grows up to the water surface. From a cutting it grows into a plant of many blocks, about 2.5 days to full size with medium light, nutrients (waste in the water) and 20-30 °C, also while nobody is inside.\nFind it: the aquarium net in rivers, rarely fishing in rivers, the wandering trader; cuttings from trimming.\nShears: trim it (cuttings), inside or from outside on the tank where you look. Break the root: take the whole plant out. Full-grown it sends out runners.");
        a.accept("item.bettacraft.monte_carlo", "Monte Carlo");
        a.accept("block.bettacraft.monte_carlo", "Monte Carlo");
        a.accept("info.bettacraft.monte_carlo", "A carpet of tiny round leaves on the floor; spreads by runners; needs strong light.\nPlant it in a tank interior on substrate. From a cutting it grows into a plant of many blocks, about 3 days to full size with strong light (a lit tank light), nutrients (waste in the water) and 20-30 °C, also while nobody is inside.\nFind it: the aquarium net in swamps and rivers, rarely fishing in rivers, the wandering trader; cuttings from trimming.\nShears: trim it (cuttings), inside or from outside on the tank where you look. Break the root: take the whole plant out. Full-grown it sends out runners.");
        a.accept("item.bettacraft.red_tiger_lotus", "Red Tiger Lotus");
        a.accept("block.bettacraft.red_tiger_lotus", "Red Tiger Lotus");
        a.accept("info.bettacraft.red_tiger_lotus", "Large red, mottled leaves from a tuber; grown up it sends floating leaves to the surface.\nPlant it in a tank interior on substrate. From a cutting it grows into a plant of many blocks, about 6 days to full size with medium light, nutrients (waste in the water) and 20-30 °C, also while nobody is inside.\nFind it: the aquarium net in jungle water and swamps, rarely fishing in jungles and swamps, rarely from the wandering trader; cuttings from trimming.\nShears: trim it (cuttings), inside or from outside on the tank where you look. Break the root: take the whole plant out. The floating leaves shade the tank like floating plants.");
        a.accept("item.bettacraft.aquatic_plant.cutting", "Cutting: plant it in a tank interior");
        a.accept("item.bettacraft.aquatic_plant.grown", "Grown plant (%s %% of full size)");
        a.accept("item.bettacraft.aquatic_plant.form.epiphyte", "Grows on the top or a side of stone, wood and decoration (not on the glass, not in the substrate)");
        a.accept("item.bettacraft.aquatic_plant.form.moss", "Grows on any solid block");
        a.accept("item.bettacraft.aquatic_plant.form.rosette", "Rosette: plant it on substrate");
        a.accept("item.bettacraft.aquatic_plant.form.stem", "Stem plant: on substrate, grows up to the surface");
        a.accept("item.bettacraft.aquatic_plant.form.ribbon", "Ribbon leaves: on substrate, spreads by runners");
        a.accept("item.bettacraft.aquatic_plant.form.carpet", "Carpet: on substrate, spreads by runners");
        a.accept("item.bettacraft.aquatic_plant.form.bulb", "Tuber: on substrate, floating leaves at the surface");
        a.accept("message.bettacraft.aquatic.only_interior", "Aquarium plants grow only inside a tank interior (sneak + right-click a tank) or in the water of a pond");
        a.accept("message.bettacraft.aquatic.occupied", "There is no room here");
        a.accept("message.bettacraft.aquatic.needs_hardscape", "Needs stone or wood to grow on (rocks, roots, decoration)");
        a.accept("message.bettacraft.aquatic.needs_solid", "Needs a solid block to grow on");
        // M79.6: epiphytes and mosses on the sides of blocks
        a.accept("message.bettacraft.aquatic.needs_support", "Needs the top or a side of a solid block to sit on (stone, roots, decoration, the sides of the substrate)");
        a.accept("message.bettacraft.aquatic.no_glass", "Does not grow on the glass");
        a.accept("message.bettacraft.aquatic.not_in_substrate", "Its rhizome must not be buried: tie it onto a stone, a root or the side of the substrate");
        a.accept("message.bettacraft.aquatic.needs_substrate", "Needs substrate: the floor with a substrate, sand, gravel or dirt");
        a.accept("message.bettacraft.aquatic.full", "This tank holds no more plants");
        a.accept("message.bettacraft.aquatic.too_close", "Too close to another plant");
        a.accept("message.bettacraft.aquatic.none", "No aquarium plants in this tank");
        a.accept("message.bettacraft.aquatic.none_here", "No aquarium plant there");
        a.accept("message.bettacraft.aquatic.too_small", "Too small to trim");
        a.accept("message.bettacraft.aquatic.trimmed", "Trimmed: %s cutting(s) of %s");
        a.accept("message.bettacraft.aquatic.taken_out", "Plant taken out");
        a.accept("message.bettacraft.aquatic.divided", "Rhizome divided: a new plant");
        a.accept("message.bettacraft.aquatic.moss_found", "Java moss!");
        a.accept("message.bettacraft.aquatic.cutting_in_bottle", "A cutting came up with the water: %s");
        a.accept("log.bettacraft.aquatic_planted", "%s planted %s");
        a.accept("log.bettacraft.aquatic_grown", "%s is fully grown");
        a.accept("log.bettacraft.aquatic_side_shoot", "%s formed a side shoot");
        a.accept("log.bettacraft.aquatic_runner", "%s sent out a runner");
        a.accept("log.bettacraft.aquatic_spread_side", "%s grew onto a new spot nearby"); // M79.6
        a.accept("log.bettacraft.aquatic_trimmed", "%s trimmed %s (%s cuttings)");
        a.accept("log.bettacraft.aquatic_taken_out", "%s took out %s");
        a.accept("log.bettacraft.aquatic_divided", "%s divided %s");
        a.accept("gui.bettacraft.breeding.warn.overgrown", "Plants overgrow the surface: trim them (shears)");
        a.accept("gui.bettacraft.breeding.cond.aquatic", "Well planted: hiding spots, faster ready");
        a.accept("bettacraft.configuration.interiorPlants", "Aquarium plants");
        a.accept("bettacraft.configuration.interiorPlants.tooltip", "Aquarium plants in the tank interior: growth, waste uptake, hiding spots and how to find them");
        a.accept("bettacraft.configuration.plantGrowthSpeed", "Growth speed");
        a.accept("bettacraft.configuration.plantGrowthSpeed.tooltip", "Growth speed of aquarium plants (1 = normal, 0 = they never grow or spread)");
        a.accept("bettacraft.configuration.plantWasteUptake", "Waste uptake");
        a.accept("bettacraft.configuration.plantWasteUptake.tooltip", "Water quality per in-game day taken up per tank block of plant mass (4096 plant blocks at scale 16) and water block, with light (0 = off)");
        a.accept("bettacraft.configuration.plantBreedingBonus", "Breeding bonus of plants");
        a.accept("bettacraft.configuration.plantBreedingBonus.tooltip", "A well planted tank (plants of at least 3% of the water volume) makes a male ready for a nest this many times faster (1 = off)");
        a.accept("bettacraft.configuration.hidingSpots", "Hiding spots");
        a.accept("bettacraft.configuration.hidingSpots.tooltip", "Share of the chases after spawning a female escapes by hiding in dense plants (reached at 8% of the water volume; 0 = off)");
        a.accept("bettacraft.configuration.maxPlantsPerTank", "Most plants per tank");
        a.accept("bettacraft.configuration.maxPlantsPerTank.tooltip", "Most aquarium plants (roots) one tank interior holds; side shoots and runners stop there");
        a.accept("bettacraft.configuration.plantsSpread", "Side shoots and runners");
        a.accept("bettacraft.configuration.plantsSpread.tooltip", "Whether full-grown stem plants, Vallisneria, Monte Carlo and Cryptocoryne form side shoots and runners");
        a.accept("bettacraft.configuration.plantFishingChance", "Aquarium plants from fishing");
        a.accept("bettacraft.configuration.plantFishingChance.tooltip", "Chance that fishing in a jungle, river or swamp brings up an aquarium plant instead of the catch");
        a.accept("bettacraft.configuration.bottleCuttingChance", "Cuttings from swamp water");
        a.accept("bettacraft.configuration.bottleCuttingChance.tooltip", "Chance that filling a glass bottle with swamp water also brings up a cutting (Cryptocoryne, Ludwigia, Rotala)");
        a.accept("bettacraft.configuration.mossChance", "Java moss from moss blocks");
        a.accept("bettacraft.configuration.mossChance.tooltip", "Chance that shears on a moss block next to water give Java moss");
        a.accept("gui.bettacraft.plants.page_aquatic", "Interior plants");
        a.accept("gui.bettacraft.plants.page_floating", "Floating plants");
        a.accept("gui.bettacraft.aquatic.count", "Interior plants: %s (at most %s)");
        a.accept("gui.bettacraft.aquatic.none", "No aquarium plants: plant cuttings in the interior");
        a.accept("gui.bettacraft.aquatic.none_built", "No interior yet: sneak + right-click to enter");
        a.accept("gui.bettacraft.aquatic.mass", "Plant mass: %s blocks (%s %% of the water)");
        a.accept("gui.bettacraft.aquatic.more", "... and %s more species");
        a.accept("gui.bettacraft.aquatic.temp", "No growth: %s °C (needs 20-30 °C)");
        a.accept("gui.bettacraft.aquatic.growing", "Growing: %s, full-grown: %s");
        a.accept("gui.bettacraft.aquatic.dark", "too dark: %s");
        a.accept("gui.bettacraft.aquatic.dry", "dry: %s");
        a.accept("gui.bettacraft.aquatic.hiding", "Hiding spots: %s %%");
        a.accept("gui.bettacraft.aquatic.bonus", "Breeding bonus ✔");
        a.accept("gui.bettacraft.aquatic.overgrown", "Plants at the surface: %s %% shade, trim them");
        a.accept("gui.bettacraft.aquatic.hint", "Shears: trim (also from outside)");
    }

    private static void m9(BiConsumer<String, String> a) {
        a.accept("block.bettacraft.cooler_segment", "Aquarium Cooler");
        a.accept("block.bettacraft.tank_lid", "Aquarium Lid");
        a.accept("block.bettacraft.larva_tub", "Larva Tub");
        a.accept("block.bettacraft.artemia_hatchery", "Artemia Hatchery");
        a.accept("item.bettacraft.cooler_small", "Small Aquarium Cooler");
        a.accept("item.bettacraft.cooler_medium", "Medium Aquarium Cooler");
        a.accept("item.bettacraft.cooler_large", "Large Aquarium Cooler");
        a.accept("tooltip.bettacraft.cooler.capacity", "Cools up to %s water blocks");
        a.accept("tooltip.bettacraft.cooler.usage", "Place it inside the tank interior (cools while under water) or put it into an external filter or an under-cabinet");
        a.accept("info.bettacraft.cooler_small", "Cools up to 16 water blocks towards the target temperature of the tank when it is warmer around the tank (deserts, the Nether).\nPlace it in the tank interior (under water) or into an external filter or an under-cabinet. Coolers add up.");
        a.accept("info.bettacraft.cooler_medium", "Cools up to 32 water blocks. Place it in the tank interior or into an external filter or an under-cabinet.");
        a.accept("info.bettacraft.cooler_large", "Cools up to 64 water blocks. Place it in the tank interior or into an external filter or an under-cabinet.");
        a.accept("info.bettacraft.tank_lid", "Lay it on a top block of a tank: that block no longer loses water by evaporation.\nThe feeder and lights cover the block they stand on as well; the light bar can also lie on the lid itself.");
        a.accept("info.bettacraft.larva_tub", "Breeds mosquito larvae under the open sky.\nFill it with a water bucket (or a pipe) and add organic matter: leaves, wheat, rotten flesh or bone meal (also by hopper).\nA batch takes about 2 days, faster at night, in swamps and in the rain. The larvae are filled into glass bottles: put empty bottles in (right-click or hopper), take the larvae with an empty hand or let a hopper below take them.");
        a.accept("info.bettacraft.artemia_hatchery", "Hatches artemia nauplii in the light (level 9 or more).\nPour in salt water bottles, add artemia cysts and glass bottles (also by hopper; emptied salt water bottles are reused).\nA batch takes 1 day. Take the nauplii with an empty hand or let a hopper below take them.");

        a.accept("gui.bettacraft.tab.water", "Water");
        a.accept("gui.bettacraft.tank.coolers", "Coolers: %s");
        a.accept("gui.bettacraft.interior.coolers", "Coolers: %s (%s blocks)");
        a.accept("gui.bettacraft.water.volume", "Water: %s / %s mB (%s%%)");
        a.accept("gui.bettacraft.water.quality", "Water quality: %s%% (%s)");
        a.accept("gui.bettacraft.water.state.clean", "clean");
        a.accept("gui.bettacraft.water.state.good", "good");
        a.accept("gui.bettacraft.water.state.poor", "poor");
        a.accept("gui.bettacraft.water.state.bad", "bad");
        a.accept("gui.bettacraft.water.decline", "Loses %s%%/day (%s animals per block)");
        a.accept("gui.bettacraft.water.no_filter", "No filter: the water fouls fast");
        a.accept("gui.bettacraft.water.filters", "Filters: %s outside, %s inside (%s blocks, %s%%)");
        a.accept("gui.bettacraft.water.quality_off", "Water quality is switched off (config)");
        a.accept("gui.bettacraft.water.fresh_never", "No fresh water poured in yet");
        a.accept("gui.bettacraft.water.fresh", "Last fresh water: day %s");
        a.accept("gui.bettacraft.water.evaporation_off", "Evaporation is switched off (config)");
        a.accept("gui.bettacraft.water.covered", "Covered: no evaporation");
        a.accept("gui.bettacraft.water.evaporation", "Evaporates %s mB/day (%s/%s top blocks open)");
        a.accept("gui.bettacraft.water.temp_equipment", "Heaters: %s blocks, coolers: %s blocks");
        a.accept("gui.bettacraft.water.power_off", "Power: not needed (config)");
        a.accept("gui.bettacraft.water.power", "Power: %s / %s FE (%s FE/t)");
        a.accept("gui.bettacraft.water.power_heat", "Heating");
        a.accept("gui.bettacraft.water.power_filter", "Filters");
        a.accept("gui.bettacraft.water.power_light", "Light");
        a.accept("gui.bettacraft.water.power_free", "free");
        a.accept("gui.bettacraft.water.no_power", "No power: %s");
        a.accept("gui.bettacraft.water.warn_poor", "Poor water: %s%%");
        a.accept("gui.bettacraft.water.warn_bad", "Bad water: %s%%!");
        a.accept("gui.bettacraft.water.hint", "Water change: buckets out, fresh water in");

        a.accept("log.bettacraft.water_poor", "Water quality is poor (%s%%)");
        a.accept("log.bettacraft.water_bad", "Water quality is bad (%s%%): the bettas suffer");
        a.accept("log.bettacraft.water_low", "Water evaporated down to %s mB: top it up");
        a.accept("cause.bettacraft.water_quality", "bad water");

        a.accept("jade.bettacraft.tank.quality", "Water quality: %s%% (%s)");
        a.accept("jade.bettacraft.tank.evaporation", "Evaporates %s mB/day");
        a.accept("jade.bettacraft.tank.power", "Power: %s / %s FE (%s FE/t)");
        a.accept("jade.bettacraft.no_power", "no power!");
        a.accept("jade.bettacraft.device.no_power", "No power"); // M69.5 point 13
        a.accept("jade.bettacraft.filter.coolers", "Coolers: %s (%s water blocks)");
        a.accept("jade.bettacraft.culture.water", "Water: %s / %s mB");
        a.accept("jade.bettacraft.culture.organic", "Organic matter: %s");
        a.accept("jade.bettacraft.culture.cysts", "Cysts: %s jars");
        a.accept("jade.bettacraft.culture.bottles", "Glass bottles: %s");
        a.accept("jade.bettacraft.culture.progress", "Batch: %s%%");
        a.accept("jade.bettacraft.culture.ready_larvae", "Ready: %s mosquito larvae");
        a.accept("jade.bettacraft.culture.ready_nauplii", "Ready: %s bottles of nauplii");

        a.accept("message.bettacraft.culture.needs_salt_water", "The hatchery needs salt water: pour in salt water bottles");
        a.accept("message.bettacraft.culture.full_water", "There is no room for more water");
        a.accept("message.bettacraft.culture.status", "Water %s/%s mB, ingredient %s, batch %s%%, ready %s");
        a.accept("message.bettacraft.culture.blocked.water", "(needs water)");
        a.accept("message.bettacraft.culture.blocked.salt_water", "(needs salt water)");
        a.accept("message.bettacraft.culture.blocked.organic", "(needs organic matter)");
        a.accept("message.bettacraft.culture.blocked.cysts", "(needs artemia cysts)");
        a.accept("message.bettacraft.culture.blocked.bottles", "(needs glass bottles)");
        a.accept("message.bettacraft.culture.blocked.full", "(full: take the food out)");
        a.accept("message.bettacraft.culture.blocked.dark", "(too dark)");
        a.accept("message.bettacraft.culture.blocked.sky", "(needs the open sky)");

        a.accept("advancements.bettacraft.water_change.title", "Fresh Start");
        a.accept("advancements.bettacraft.water_change.description", "Change water: pour fresh water into a tank with used water");
        a.accept("advancements.bettacraft.cooler.title", "Keep Cool");
        a.accept("advancements.bettacraft.cooler.description", "Get an aquarium cooler for hot places");
        a.accept("advancements.bettacraft.food_bred.title", "Larva Farmer");
        a.accept("advancements.bettacraft.food_bred.description", "Take live food out of a larva tub or an artemia hatchery");

        // config screen
        a.accept("bettacraft.configuration.waterQuality", "Water quality");
        a.accept("bettacraft.configuration.waterQuality.tooltip", "Waste of the animals and of uneaten food lowers the water quality, filters slow that down, a water change brings it back");
        a.accept("bettacraft.configuration.qualityEnabled", "Water quality on");
        a.accept("bettacraft.configuration.qualityEnabled.tooltip", "Whether the water quality changes at all and stresses bettas when it is bad");
        a.accept("bettacraft.configuration.baseDeclinePerDay", "Loss per day");
        a.accept("bettacraft.configuration.baseDeclinePerDay.tooltip", "Water quality lost per in-game day in every tank, even without animals (0.01 = 1%)");
        a.accept("bettacraft.configuration.declinePerAnimalPerDay", "Loss per animal");
        a.accept("bettacraft.configuration.declinePerAnimalPerDay.tooltip", "Additional water quality lost per in-game day for each animal per water block");
        a.accept("bettacraft.configuration.declinePerOverfedPortion", "Loss per overfed portion");
        a.accept("bettacraft.configuration.declinePerOverfedPortion.tooltip", "Water quality lost per water block for each portion a fish gets that is not hungry (fed again within half a day)");
        a.accept("bettacraft.configuration.filterEfficiency", "Filter efficiency");
        a.accept("bettacraft.configuration.filterEfficiency.tooltip", "Share of the waste that a filter removes when it is large enough for the tank");
        a.accept("bettacraft.configuration.externalFilterBlocks", "External filter capacity");
        a.accept("bettacraft.configuration.externalFilterBlocks.tooltip", "Water blocks one external filter (block or in a cabinet) keeps clean");
        a.accept("bettacraft.configuration.internalFilterBlocks", "Internal filter capacity");
        a.accept("bettacraft.configuration.internalFilterBlocks.tooltip", "Water blocks one internal filter (in the interior) keeps clean");
        a.accept("bettacraft.configuration.badBelow", "Bad below");
        a.accept("bettacraft.configuration.badBelow.tooltip", "Below this water quality bettas are stressed (like by a wrong temperature)");
        a.accept("bettacraft.configuration.evaporation", "Evaporation");
        a.accept("bettacraft.configuration.evaporation.tooltip", "Open tanks slowly lose water; a lid, the feeder or a light covers a top block");
        a.accept("bettacraft.configuration.evaporationEnabled", "Evaporation on");
        a.accept("bettacraft.configuration.evaporationEnabled.tooltip", "Whether open tanks lose water");
        a.accept("bettacraft.configuration.mbPerBlockPerDay", "mB per block and day");
        a.accept("bettacraft.configuration.mbPerBlockPerDay.tooltip", "Water (mB) one uncovered top block loses per in-game day at 25 C (warmer water evaporates faster)");
        a.accept("bettacraft.configuration.power", "Power");
        a.accept("bettacraft.configuration.power.tooltip", "The devices can need Forge Energy (FE) (power.costs); every tank has one energy store for all its devices, charged by cables or the crank");
        a.accept("bettacraft.configuration.heaterFePerBlock", "Heater FE per water block");
        a.accept("bettacraft.configuration.heaterFePerBlock.tooltip", "FE per tick a heater needs for each water block it heats (only while it heats)");
        a.accept("bettacraft.configuration.coolerFePerBlock", "Cooler FE per water block");
        a.accept("bettacraft.configuration.coolerFePerBlock.tooltip", "FE per tick a cooler needs for each water block it cools (only while it cools)");
        a.accept("bettacraft.configuration.filterFePerTick", "Filter FE per tick");
        a.accept("bettacraft.configuration.filterFePerTick.tooltip", "FE per tick of each filter");
        a.accept("bettacraft.configuration.lightFePerTick", "Light FE per tick");
        a.accept("bettacraft.configuration.lightFePerTick.tooltip", "FE per tick of each lit light block on a tank");
        a.accept("bettacraft.configuration.foodBreeding", "Food breeding");
        a.accept("bettacraft.configuration.foodBreeding.tooltip", "Larva tub (mosquito larvae) and artemia hatchery (artemia nauplii)");
        a.accept("bettacraft.configuration.larvaTubDays", "Larva tub days");
        a.accept("bettacraft.configuration.larvaTubDays.tooltip", "In-game days a larva tub needs for one batch (faster at night, in swamps and in the rain)");
        a.accept("bettacraft.configuration.larvaTubYield", "Larvae per batch");
        a.accept("bettacraft.configuration.larvaTubYield.tooltip", "Mosquito larvae per batch (uses one piece of organic matter and 250 mB of water)");
        a.accept("bettacraft.configuration.hatcheryDays", "Hatchery days");
        a.accept("bettacraft.configuration.hatcheryDays.tooltip", "In-game days an artemia hatchery needs for one batch (needs light)");
        a.accept("bettacraft.configuration.hatcheryYield", "Nauplii per batch");
        a.accept("bettacraft.configuration.hatcheryYield.tooltip", "Bottles of artemia nauplii per batch (uses one jar of cysts, 250 mB of salt water and one glass bottle per bottle)");
    }
}
