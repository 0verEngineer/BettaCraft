package org.overengineer.bettacraft.datagen;

import java.util.function.BiConsumer;

/**
 * M71 English texts of part b (the pond fish: koi, goldfish, shubunkin, sunbleak, bitterling, stickleback, golden orfe,
 * pumpkinseed, garibaldi). German in {@code de_de.json}.
 */
final class LangM71Fish {
    private LangM71Fish() {}

    static void addAll(BiConsumer<String, String> a) {
        a.accept("tankmate.bettacraft.group.pond", "Pond fish");
        a.accept("entity.bettacraft.koi", "Koi");
        a.accept("item.bettacraft.koi_spawn_egg", "Koi Spawn Egg");
        a.accept("info.bettacraft.tankmate.koi", "Koi (Cyprinus rubrofuscus), the nishikigoi of Japan: the coloured domestic form of the Amur carp, with barbels and a long dorsal fin; 0.8 m in the game.\nBig animal: needs a tank of at least 10 × 5 × 3 blocks and 52 water blocks each; best in a pond. A group of 3 or more.\nCold-hardy: 2–30 °C, no heater needed. Eats everything. Lives long.\nColours on one gene: the wild colour (magoi) is dominant; of two bred colours the one higher in the list shows (Ogon, Shusui, Asagi, Chagoi, Showa, Taisho Sanke, Kohaku, Tancho).\nScatters its eggs over plants at 18–24 °C, only with room for the young (size rule). Not wild: wandering trader (in a transport tub), breeding.");
        a.accept("variety.bettacraft.koi.wild", "Magoi (wild colour)");
        a.accept("variety.bettacraft.koi.ogon", "Ogon");
        a.accept("variety.bettacraft.koi.shusui", "Shusui");
        a.accept("variety.bettacraft.koi.asagi", "Asagi");
        a.accept("variety.bettacraft.koi.chagoi", "Chagoi");
        a.accept("variety.bettacraft.koi.showa", "Showa");
        a.accept("variety.bettacraft.koi.taisho_sanke", "Taisho Sanke");
        a.accept("variety.bettacraft.koi.kohaku", "Kohaku");
        a.accept("variety.bettacraft.koi.tancho", "Tancho");
        a.accept("entity.bettacraft.goldfish", "Goldfish");
        a.accept("item.bettacraft.goldfish_bucket", "Bucket of Goldfish");
        a.accept("item.bettacraft.goldfish_spawn_egg", "Goldfish Spawn Egg");
        a.accept("info.bettacraft.tankmate.goldfish", "Goldfish (Carassius auratus) of China, the domestic form of the Prussian carp: a short, deep body; about 11 cm in a tank (pond fish grow bigger).\nA group of 3 or more, 2–30 °C (no heater needed), hardy. Counts 2 fish in the stocking. Eats everything and much.\nColours on one gene: the wild colour (bronze) is dominant, then red, red and white, yellow, black, calico and the comet with its long tail.\nScatters its eggs over plants at 18–24 °C. Not wild: wandering trader, breeding.");
        a.accept("variety.bettacraft.goldfish.wild", "Wild colour (bronze)");
        a.accept("variety.bettacraft.goldfish.red", "Red");
        a.accept("variety.bettacraft.goldfish.red_white", "Red and White");
        a.accept("variety.bettacraft.goldfish.yellow", "Yellow");
        a.accept("variety.bettacraft.goldfish.black", "Black");
        a.accept("variety.bettacraft.goldfish.calico", "Calico");
        a.accept("variety.bettacraft.goldfish.comet", "Comet");
        a.accept("entity.bettacraft.shubunkin", "Shubunkin");
        a.accept("item.bettacraft.shubunkin_bucket", "Bucket of Shubunkin");
        a.accept("item.bettacraft.shubunkin_spawn_egg", "Shubunkin Spawn Egg");
        a.accept("info.bettacraft.tankmate.shubunkin", "Shubunkin (Carassius auratus), a single-tailed calico goldfish from Japan: blue-grey with black speckles and orange patches, long fins; about 10 cm in a tank.\nA group of 3 or more, 3–30 °C (no heater needed), hardy. Eats everything.\nScatters its eggs over plants at 18–24 °C. Not wild: wandering trader, breeding.");
        a.accept("entity.bettacraft.sunbleak", "Sunbleak");
        a.accept("item.bettacraft.sunbleak_bucket", "Bucket of Sunbleak");
        a.accept("item.bettacraft.sunbleak_spawn_egg", "Sunbleak Spawn Egg");
        a.accept("info.bettacraft.tankmate.sunbleak", "Sunbleak (Leucaspius delineatus) of the ponds and ditches of Europe: small and silvery with a shining blue-green line; about 7 cm.\nA shoal of 8 or more near the surface, 4–25 °C (no heater). Peaceful.\nThe female lays her eggs in rings round plant stems at 16–22 °C. Catch: aquarium net in swamps and rivers, wild there, wandering trader.");
        a.accept("entity.bettacraft.bitterling", "European Bitterling");
        a.accept("item.bettacraft.bitterling_bucket", "Bucket of European Bitterling");
        a.accept("item.bettacraft.bitterling_spawn_egg", "European Bitterling Spawn Egg");
        a.accept("info.bettacraft.tankmate.bitterling", "European bitterling (Rhodeus amarus): small and deep-bodied; the male in spawning colours violet with a green stripe, a red throat and red fins; about 7 cm.\nA group of 6 or more, 4–25 °C (no heater), clean water.\nIn nature the female lays her eggs into a pond mussel; here it spawns over fine plants at 16–22 °C. Catch: aquarium net in swamps and rivers, wild there, wandering trader.");
        a.accept("entity.bettacraft.stickleback", "Three-spined Stickleback");
        a.accept("item.bettacraft.stickleback_bucket", "Bucket of Three-spined Stickleback");
        a.accept("item.bettacraft.stickleback_spawn_egg", "Three-spined Stickleback Spawn Egg");
        a.accept("info.bettacraft.tankmate.stickleback", "Three-spined stickleback (Gasterosteus aculeatus) of the cool waters of the north: three free spines on the back; the male with a red throat and blue eyes; about 6 cm.\nCold water 2–22 °C, fresh to brackish. The males are territorial.\nThe male builds a nest on the ground (here: a cave), leads the females in at 14–20 °C and guards eggs and young alone. Catch: aquarium net in rivers, swamps and mangroves, wild there, wandering trader.");
        a.accept("entity.bettacraft.golden_orfe", "Golden Orfe");
        a.accept("item.bettacraft.golden_orfe_bucket", "Bucket of Golden Orfe");
        a.accept("item.bettacraft.golden_orfe_spawn_egg", "Golden Orfe Spawn Egg");
        a.accept("info.bettacraft.tankmate.golden_orfe", "Golden orfe, the golden form of the ide (Leuciscus idus) of the rivers and lakes of northern Europe: slim and lively; 30–50 cm in nature, about 12 cm in the game.\nA shoal of 5 or more near the surface of bigger ponds, 4–25 °C, needs clean water rich in oxygen. Counts 2.5 fish in the stocking.\nColours on one gene: the wild silver ide is dominant over the golden and the rare blue orfe. Spawns over plants at 10–16 °C. Catch: aquarium net in rivers (mostly silver), wild there, wandering trader (golden).");
        a.accept("variety.bettacraft.golden_orfe.wild", "Ide (silver)");
        a.accept("variety.bettacraft.golden_orfe.golden", "Golden");
        a.accept("variety.bettacraft.golden_orfe.blue", "Blue");
        a.accept("entity.bettacraft.pumpkinseed", "Pumpkinseed");
        a.accept("item.bettacraft.pumpkinseed_bucket", "Bucket of Pumpkinseed");
        a.accept("item.bettacraft.pumpkinseed_spawn_egg", "Pumpkinseed Spawn Egg");
        a.accept("info.bettacraft.tankmate.pumpkinseed", "Pumpkinseed sunfish (Lepomis gibbosus) of North America, set free in Europe: deep and round, olive with orange spots, blue lines on the cheeks and a black ear flap with a red tip; about 10 cm.\nLives alone or in pairs, 4–30 °C, hardy. Territorial; eats snails and fish that fit its mouth.\nThe male digs a nest pit at 18–26 °C and guards eggs and young with the female. Catch: aquarium net in swamps and rivers, wild there, wandering trader (rare).");
        a.accept("entity.bettacraft.garibaldi", "Garibaldi");
        a.accept("item.bettacraft.garibaldi_bucket", "Bucket of Garibaldi");
        a.accept("item.bettacraft.garibaldi_spawn_egg", "Garibaldi Spawn Egg");
        a.accept("info.bettacraft.tankmate.garibaldi", "Garibaldi (Hypsypops rubicundus) of the kelp forests of California: a bright orange damselfish of cool sea water; 30 cm in nature, about 12 cm in the game.\nSea water (sea salt), cool: 12–24 °C – for a cool salt water pond or an unheated reef tank. Lives alone and defends its rock fiercely. Counts 2.5 fish in the stocking.\nIts larvae drift in the open sea: does not breed in a tank. Catch: aquarium net in lukewarm oceans, wild there, wandering trader (rare).");
    }
}
