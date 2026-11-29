package org.overengineer.bettacraft.datagen;

import java.util.function.BiConsumer;

/**
 * M71 part C English texts: the pond plants (names, info), their messages and the pond log line. The German ones are in
 * de_de.json. Written by a script from one table (both languages).
 */
final class LangM71Plants {
    private LangM71Plants() {}

    static void addAll(BiConsumer<String, String> a) {
        a.accept("block.bettacraft.water_lily_white", "White Water Lily");
        a.accept("block.bettacraft.water_lily_pink", "Pink Water Lily");
        a.accept("block.bettacraft.water_lily_red", "Red Water Lily");
        a.accept("block.bettacraft.water_lily_yellow", "Yellow Water Lily");
        a.accept("block.bettacraft.sacred_lotus", "Sacred Lotus");
        a.accept("block.bettacraft.yellow_pond_lily", "Yellow Pond Lily");
        a.accept("block.bettacraft.flowering_rush", "Flowering Rush");
        a.accept("block.bettacraft.cattail", "Cattail");
        a.accept("block.bettacraft.common_reed", "Common Reed");
        a.accept("block.bettacraft.marsh_marigold", "Marsh Marigold");
        a.accept("block.bettacraft.pickerelweed", "Pickerelweed");
        a.accept("block.bettacraft.yellow_flag_iris", "Yellow Flag Iris");
        a.accept("block.bettacraft.mares_tail", "Mare's Tail");
        a.accept("block.bettacraft.water_soldier", "Water Soldier");
        a.accept("block.bettacraft.water_violet", "Water Violet");
        a.accept("block.bettacraft.arrowhead", "Arrowhead");
        a.accept("info.bettacraft.pond_plant.water_lily", "Water lilies (Nymphaea): round floating leaves with a notch and big cup flowers, white, pink, red or yellow. Put it onto still water up to 4 blocks deep, like a lily pad.\nWater 10-30 °C, fresh water (up to 2 ppt salt), strong light.\nIt grows and spreads only in a pond (its water or its wet bank): by the water temperature, the daylight and the nitrate; under ice it rests. Outside a pond it is a decoration that does not grow. Bone meal: grows a stage, on a flowering plant a second plant.");
        a.accept("info.bettacraft.pond_plant.sacred_lotus", "Sacred lotus (Nelumbo nucifera): round, bluish leaves and big pink flowers stand high above the water. Two blocks high, the foot in water one block deep.\nWarm water 18-35 °C, fresh water (up to 2 ppt), strong light.\nIt grows and spreads only in a pond (its water or its wet bank): by the water temperature, the daylight and the nitrate; under ice it rests. Outside a pond it is a decoration that does not grow. Bone meal: grows a stage, on a flowering plant a second plant.");
        a.accept("info.bettacraft.pond_plant.yellow_pond_lily", "Yellow pond lily (Nuphar lutea): oval floating leaves and small yellow globes on stalks, also in deeper and cooler water. Put it onto still water up to 5 blocks deep.\nWater 6-28 °C, up to 3 ppt salt, medium light.\nIt grows and spreads only in a pond (its water or its wet bank): by the water temperature, the daylight and the nitrate; under ice it rests. Outside a pond it is a decoration that does not grow. Bone meal: grows a stage, on a flowering plant a second plant.");
        a.accept("info.bettacraft.pond_plant.flowering_rush", "Flowering rush (Butomus umbellatus): narrow, three-edged leaves and an umbel of pink flowers. Two blocks high, the foot in shallow water or on the wet bank.\nWater 8-28 °C, up to 3 ppt salt, strong light.\nIt grows and spreads only in a pond (its water or its wet bank): by the water temperature, the daylight and the nitrate; under ice it rests. Outside a pond it is a decoration that does not grow. Bone meal: grows a stage, on a flowering plant a second plant.");
        a.accept("info.bettacraft.pond_plant.cattail", "Cattail (Typha latifolia): broad blade leaves and the brown cobs. Two blocks high, the foot in shallow water or on the wet bank.\nWater 5-32 °C, up to 8 ppt salt, strong light.\nIt grows and spreads only in a pond (its water or its wet bank): by the water temperature, the daylight and the nitrate; under ice it rests. Outside a pond it is a decoration that does not grow. Bone meal: grows a stage, on a flowering plant a second plant.");
        a.accept("info.bettacraft.pond_plant.common_reed", "Common reed (Phragmites australis): tall stalks with feathery, brownish panicles; bears brackish water. Two blocks high, the foot in shallow water or on the wet bank.\nWater 4-32 °C, up to 15 ppt salt, strong light.\nIt grows and spreads only in a pond (its water or its wet bank): by the water temperature, the daylight and the nitrate; under ice it rests. Outside a pond it is a decoration that does not grow. Bone meal: grows a stage, on a flowering plant a second plant.");
        a.accept("info.bettacraft.pond_plant.marsh_marigold", "Marsh marigold (Caltha palustris): round, glossy leaves and golden cups in spring. One block, on the wet bank or in the shallowest water.\nWater 2-24 °C, fresh water (up to 2 ppt), medium light.\nIt grows and spreads only in a pond (its water or its wet bank): by the water temperature, the daylight and the nitrate; under ice it rests. Outside a pond it is a decoration that does not grow. Bone meal: grows a stage, on a flowering plant a second plant.");
        a.accept("info.bettacraft.pond_plant.pickerelweed", "Pickerelweed (Pontederia cordata): heart-shaped leaves on long stalks and blue flower spikes. Two blocks high, the foot in shallow water or on the wet bank.\nWater 12-32 °C, up to 3 ppt salt, strong light.\nIt grows and spreads only in a pond (its water or its wet bank): by the water temperature, the daylight and the nitrate; under ice it rests. Outside a pond it is a decoration that does not grow. Bone meal: grows a stage, on a flowering plant a second plant.");
        a.accept("info.bettacraft.pond_plant.yellow_flag_iris", "Yellow flag iris (Iris pseudacorus): a fan of sword leaves and yellow flowers. Two blocks high, the foot in shallow water or on the wet bank.\nWater 5-28 °C, up to 8 ppt salt, medium light.\nIt grows and spreads only in a pond (its water or its wet bank): by the water temperature, the daylight and the nitrate; under ice it rests. Outside a pond it is a decoration that does not grow. Bone meal: grows a stage, on a flowering plant a second plant.");
        a.accept("info.bettacraft.pond_plant.mares_tail", "Mare's tail (Hippuris vulgaris): upright stems with whorls of narrow leaves, like little fir trees. Two blocks high, the foot always in water one block deep.\nWater 4-26 °C, up to 5 ppt salt, medium light.\nIt grows and spreads only in a pond (its water or its wet bank): by the water temperature, the daylight and the nitrate; under ice it rests. Outside a pond it is a decoration that does not grow. Bone meal: grows a stage, on a flowering plant a second plant.");
        a.accept("info.bettacraft.pond_plant.water_soldier", "Water soldier (Stratiotes aloides): a rosette of stiff, serrated leaves under the water, with small white flowers. On the bottom, in water up to 4 blocks deep.\nWater 6-26 °C, fresh water (up to 2 ppt), medium light.\nIt grows and spreads only in a pond (its water or its wet bank): by the water temperature, the daylight and the nitrate; under ice it rests. Outside a pond it is a decoration that does not grow. Bone meal: grows a stage, on a flowering plant a second plant.");
        a.accept("info.bettacraft.pond_plant.water_violet", "Water violet (Hottonia palustris): feathery leaves under the water and a stalk of pale lilac flowers. On the bottom, in water up to 3 blocks deep.\nWater 5-24 °C, fresh water (up to 2 ppt), medium light.\nIt grows and spreads only in a pond (its water or its wet bank): by the water temperature, the daylight and the nitrate; under ice it rests. Outside a pond it is a decoration that does not grow. Bone meal: grows a stage, on a flowering plant a second plant.");
        a.accept("info.bettacraft.pond_plant.arrowhead", "Arrowhead (Sagittaria sagittifolia): arrow-shaped leaves above the water and white flowers with a purple eye. Two blocks high, the foot in shallow water or on the wet bank.\nWater 8-28 °C, up to 3 ppt salt, strong light.\nIt grows and spreads only in a pond (its water or its wet bank): by the water temperature, the daylight and the nitrate; under ice it rests. Outside a pond it is a decoration that does not grow. Bone meal: grows a stage, on a flowering plant a second plant.");
        a.accept("message.bettacraft.pond_plant.needs_water", "This plant needs still water here");
        a.accept("message.bettacraft.pond_plant.too_deep", "The water is too deep for this plant");
        a.accept("message.bettacraft.pond_plant.needs_soil", "Needs soil, sand, gravel, clay or mud to root in");
        a.accept("message.bettacraft.pond_plant.no_room", "There is no room here");
        a.accept("message.bettacraft.pond_plant.needs_wet_bank", "Needs water: plant it in shallow water or on the bank right next to the water");
        a.accept("message.bettacraft.pond_plant.salt", "The water of this pond is too salty for this plant");
        a.accept("message.bettacraft.aquatic.pond_needs_salt", "Corals live only in a salt water pond (25-42 ppt)");
        a.accept("message.bettacraft.aquatic.pond_too_salty", "This pond is too salty for fresh-water plants");
        a.accept("message.bettacraft.aquatic.pond_cannot", "This plant cannot be planted in a pond");
        a.accept("log.bettacraft.pond_plant.planted", "%s planted %s");
    }
}
