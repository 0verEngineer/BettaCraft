package org.overengineer.bettacraft.datagen;

import java.util.function.BiConsumer;

/**
 * M81 English texts: part a, the new species (the Himalaya, gold and chocolate Tylomelania, the sparkling gourami, the white
 * cloud mountain minnow, the lyretail killifish); parts b and c, the behaviour of the animals. German in {@code de_de.json}.
 */
final class LangM81 {
    private LangM81() {}

    static void addAll(BiConsumer<String, String> a) {
        // ---------------------------------------------------------------- part a: species
        a.accept("critter.bettacraft.tylomelania_himalaya", "Himalaya Tylomelania");
        a.accept("critter.bettacraft.tylomelania_gold", "Gold Tylomelania");
        a.accept("critter.bettacraft.tylomelania_chocolate", "Chocolate Tylomelania");
        a.accept("tankmate.bettacraft.group.killifish", "Killifish");
        a.accept("entity.bettacraft.sparkling_gourami", "Sparkling Gourami");
        a.accept("item.bettacraft.sparkling_gourami_bucket", "Bucket of Sparkling Gourami");
        a.accept("item.bettacraft.sparkling_gourami_spawn_egg", "Sparkling Gourami Spawn Egg");
        a.accept("info.bettacraft.tankmate.sparkling_gourami", "Sparkling Gourami (Trichopsis pumila) of the rice fields and ditches of South-East Asia: olive brown with a dark line, blue-green sparkles and red-dotted fins; about 3.5 cm.\nA group of 4 or more in the middle of the water, 22–30 °C, soft to medium water. Peaceful, fine with bettas.\nThe males croak: a soft purring you hear outside the tank. A labyrinth fish: the male builds a small foam nest at 26–29 °C.\nCatch: aquarium net in swamps and jungle water, wild there, wandering trader.");
        a.accept("subtitles.bettacraft.entity.sparkling_gourami.croak", "Gourami croaks");
        a.accept("entity.bettacraft.white_cloud_minnow", "White Cloud Mountain Minnow");
        a.accept("item.bettacraft.white_cloud_minnow_bucket", "Bucket of White Cloud Mountain Minnows");
        a.accept("item.bettacraft.white_cloud_minnow_spawn_egg", "White Cloud Mountain Minnow Spawn Egg");
        a.accept("info.bettacraft.tankmate.white_cloud_minnow", "White Cloud Mountain Minnow (Tanichthys albonubes) of the cool hill streams of southern China: slim, a gold line over a dark one, red fins; about 4 cm.\nA shoal of 6 or more near the surface, 10–24 °C: no heater, and through the summer in a garden pond. Hardy and peaceful.\nScatters its eggs into fine plants at 18–22 °C. The gold form of the trade is pale gold.\nCatch: aquarium net in rivers, wild there, wandering trader.");
        a.accept("variety.bettacraft.white_cloud_minnow.wild", "Wild type");
        a.accept("variety.bettacraft.white_cloud_minnow.gold", "Gold");
        a.accept("entity.bettacraft.lyretail_killi", "Lyretail Killifish");
        a.accept("item.bettacraft.lyretail_killi_bucket", "Bucket of Lyretail Killifish");
        a.accept("item.bettacraft.lyretail_killi_spawn_egg", "Lyretail Killifish Spawn Egg");
        a.accept("info.bettacraft.tankmate.lyretail_killi", "Lyretail Killifish (Aphyosemion australe), the Cape Lopez lyretail of the coastal swamps of Gabon: the male orange-brown with red dots and a lyre-shaped tail with white and orange tips, the female plain brown; about 5.5 cm.\nA pair or a trio near the surface, 21–27 °C, soft, slightly acid water.\nLays its eggs into moss or a spawning mop at 22–25 °C. The gold form is orange-gold.\nCatch: aquarium net in swamps and jungle water, wild there, wandering trader (rare).");
        a.accept("variety.bettacraft.lyretail_killi.wild", "Wild type");
        a.accept("variety.bettacraft.lyretail_killi.gold", "Gold");
        a.accept("quest.bettacraft.killifish.title", "Killifish");
        a.accept("quest.bettacraft.killifish.desc", "Killifish are a hobby of their own: small, colourful fish that are kept as a pair or a trio. The lyretail killifish comes from the coastal swamps of Gabon; the male has a lyre-shaped tail with white and orange tips. Keep them in soft, slightly acid water at 21–27 °C near the surface, and give them moss or a spawning mop for their eggs.");
        // ---------------------------------------------------------------- parts b and c: behaviour
        a.accept("advancements.bettacraft.animal_watcher.title", "Animal Watcher");
        a.accept("advancements.bettacraft.animal_watcher.description", "See an animal do something of its own: a turtle pulls in its head, fish beg at the glass, a gecko sheds its skin");
        a.accept("quest.bettacraft.animal_watcher.title", "Animal Watcher");
        a.accept("quest.bettacraft.animal_watcher.desc", "The animals react to you and live their own lives. Walk up to a turtle quickly and it pulls in its head and legs (a water turtle dives off its basking spot); stand in front of a tank with hungry cichlids, goldfish, puffers or bettas and they come to the glass to beg. At night in a dark tank the fish rest and turn pale; shrimp moult and leave their skins, geckos shed theirs, frogs call when the mister sprays. Watch for it: the handbook page Animal behaviour lists everything.");
        a.accept("log.bettacraft.behaviour.gecko_shed", "%s sheds its skin");
        a.accept("log.bettacraft.behaviour.gecko_shed_dry", "%s sheds its skin badly: the air is too dry");
        a.accept("log.bettacraft.behaviour.shrimp_molt", "The shrimp are moulting: their shed skins lie on the floor");
        a.accept("log.bettacraft.behaviour.snails_retract", "The snails pull into their shells: the water does not suit them");
        a.accept("log.bettacraft.behaviour.nerites_out", "Racer nerites climb out of the water: the water does not suit them!");
    }
}
