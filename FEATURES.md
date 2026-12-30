# Bettacraft features

Everything Bettacraft does, in detail and with pictures. The short version is in the [README](README.md#features); the
handbook in the game (GuideME, Patchouli or Modonomicon) has a page for every animal, plant, coral and device. Every
picture and animation here is a real capture of the game, taken automatically in the showcase world (see "Building from
source" in the README); the ones marked "shaders" use Complementary Reimagined, all others are without shaders. Every
feature is on every Minecraft version and loader unless the README's "What is missing where" says otherwise.

- [Bettas and genetics](#bettas-and-genetics)
- [Aquariums and the interior](#aquariums-and-the-interior)
- [Plants and corals](#plants-and-corals)
- [Tankmates and small animals](#tankmates-and-small-animals)
- [Reef tanks and seahorses](#reef-tanks-and-seahorses)
- [Brackish water and mangroves](#brackish-water-and-mangroves)
- [Big tanks and big animals](#big-tanks-and-big-animals)
- [Ponds](#ponds)
- [Terraria, paludaria and their plants](#terraria-paludaria-and-their-plants)
- [Turtles, frogs, geckos and snakes](#turtles-frogs-geckos-and-snakes)
- [Guests: pets, animals of other mods and mobs in glass](#guests-pets-animals-of-other-mods-and-mobs-in-glass)
- [Equipment and water](#equipment-and-water)
- [Monitors, maps and waypoints](#monitors-maps-and-waypoints)
- [Food and live food](#food-and-live-food)
- [The aquarist villager and the hired aquarist](#the-aquarist-villager-and-the-hired-aquarist)
- [Handbook, progression, switches](#handbook-progression-switches)
- [Update check](#update-check)
- [Debug log and bug reports](#debug-log-and-bug-reports)

![An aquarium room: a reef tank, a planted show tank with LED panels, CO2 and a multiblock filter, and a betta nano tank](docs/images/bettacraft-aquarium-room.jpg)

## Bettas and genetics

- **Wild bettas** spawn in swamps (also those of biome mods); catch them with a water bucket or a fish bag, the fish keeps
  all its genes. A **magnifier** (or the aquarium) analyses the hidden genes of a new animal. Some wild bettas are
  *Betta imbellis* or *Betta smaragdina*: they cross with *B. splendens* into fertile hybrids.
- **Mendel genetics:** nine loci with two alleles each (tail shape, fin length, pectorals, body colour, fin colour,
  pattern, pattern colour, iridescence and its colour), dominance, carriers and mutations: 8 tail shapes, short and
  long fins, dumbo ears, 43 colours, 12 patterns and 16 named varieties (Koi Galaxy, Nemo, Black Orchid, Mustard Gas
  ...), all data-driven and changeable with datapacks.
- **Breeding:** conditioning with live food, bubble nest under floating plants, spawning, eggs, larvae and six life
  stages; fry need infusoria and artemia that you culture yourself (larva tub, artemia hatchery). The breeding tab of the
  tank menu shows Punnett squares. Two adult males fight (they flare first, also at a mirror stick).
- **Two sizes:** bettas are drawn at **Normal** size (the default since 1.28, about halfway between the old size and the
  bettas of other mods) or **Large** (the size before 1.28); the server sets it for everyone (`sizes.betta`), the hitbox
  follows the look, nothing else changes.
- **Lively swimming:** bettas dart off now and then, rest more at night and flare at rivals; a betta that waits holds its
  height.

![Six betta varieties in a row: Koi Galaxy, Black Orchid, Mustard Gas, Samurai, Avatar, Hellboy](docs/images/bettacraft-betta-varieties.jpg)

![A Mustard Gas halfmoon male spreads its fins and flares](docs/images/bettacraft-betta-flaring.gif)

## Aquariums and the interior

- **Multiblock tanks** of any glass and any connected shape (box, L, T, steps ...), up to 16x16x16 (configurable to
  64; big tanks up to 32x16x32), with the connected texture of the glass or perfectly clear. A part that sticks out over
  the air (a tank that gets wider towards the top) has its own floor inside, a terrace for substrate, plants and decoration. Real vanilla water, filled
  bucket by bucket, rendered clear (also with Sodium and Iris). The animals are real entities.
- **Tanks side by side:** the **tank divider** separates a tank along a plane into two (a click on the glass near the
  edge where the wall shall be, outlined red before the click; only without animals, the water is shared by volume) or
  joins two separated tanks again (outlined green). Blocks added later at the separated plane never join across it.
- **Interior:** sneak and right-click with an empty hand to step inside a pocket dimension at 16 blocks per tank block
  and build with any block: substrates, equipment and 29 decorations (castle, wrecks, skull, aquascaping stones such
  as Seiryu, dragon stone and holey rock, roots, mangrove stilt roots, clay tubes that are spawning caves, a diving helmet,
  a treasure chest that bubbles from the air pump ...). Almond leaves and alder cones on the floor lower the pH and feed
  the shrimp. The **substrate trowel** lays substrate over 1x1, 3x3, 5x5 or 9x9 floor blocks or fills a whole floor of the
  same look with one click (shift + mouse wheel), mixes up to five linked blocks by weight and takes them from the whole
  inventory, one block for two floor blocks; empty, it removes substrate and gives back exactly what each floor block cost. The aquarium shows the result as a live miniature; several players can build at once. The interiors of
  removed tanks are cleaned up on the disk (`/bettacraft interior cleanup` shows what they take).
- **Care:** temperature from biome and time of day, heaters and coolers, hunger, overcrowding, water quality, oxygen,
  sickness and recovery; a tank log tells you what happened. Tank menu with overview, inhabitants and their genotype,
  breeding tab with Punnett squares, water, devices, plants, users and log; name sign, owner lock and a break protection.
  The menu grows with the screen where the GUI scale leaves room (longer lists, full-size labels, all warnings at once,
  long names in full under the mouse); small marks behind the names in the animal lists show who is hungry, sick, pregnant or
  carrying eggs, or stressed by bad water (`features.visuals.statusMarks`, also in the pond menu); a shoal that is too small is named with its fish and minimum ("Neon Tetra: 3 of
  6") in the overview, the breeding tab and the info overlays.
- **Tank users:** the users tab lists other players as **caretakers** (they may do everything the owner may) or
  **viewers** (they see the menu and change nothing); everybody else is ruled by the lock, the owner's FTB Teams party
  counts as caretakers. Every user switches his own alarm waypoint of the tank there. A gear button in the overview opens
  Bettacraft's client settings.

![Inside the planted tank at 16 blocks per tank block, the plants swaying](docs/images/bettacraft-tank-interior-swaying.gif)

![A landscape built inside a tank with any blocks: trees, boulders, a stone arch and a mixed substrate, shown outside as the live miniature (Complementary Reimagined shaders)](docs/images/bettacraft-landscape-tank-shaders.jpg)

![The users tab of the tank menu: the owner, a caretaker and a viewer, each with an alarm waypoint switch](docs/images/bettacraft-menu-users.png)

![The tank menu with the genes of a betta and the water values, and the handbook page on genetics](docs/images/bettacraft-menus.png)

## Plants and corals

- **49 aquarium plants** (Java fern, six Anubias, ten Bucephalandras, Java, Christmas and flame moss, Riccia,
  Cryptocorynes, Amazon sword and Echinodorus 'Red Diamond', Rotalas, Ludwigias and other stem plants, carpets such as
  Monte Carlo, HC 'Cuba', hairgrass and Marsilea, Vallisneria, Sagittaria, Aponogeton, tiger lotus ...) grow over the
  days from a cutting into plants of many blocks, get redder (or white) in strong light, some need CO2 or soft water,
  are trimmed with shears and clean the water. The **Marimo** ball rolls with the current. **Floating plants**
  (duckweed, frogbit, salvinia, red root floater, water lettuce, hornwort, Riccia) drift on the surface, grow and
  spread; lily pads stay put.
- **Epiphytes and mosses on every side:** Java fern, Anubias, Bucephalandra and the mosses sit on the top or any side of
  a stone, root, log or decoration in the interior (also the sides of the substrate, mosses also under a block, never on
  the glass), grow away from that face and spread onto free sides nearby once full-grown.
- **Plants of Minecraft and other mods work too:** kelp, seagrass, lily pads and corals, and the water plants of
  Fintastic, Regions Unexplored, Twilight Forest and Alex's Caves in the interior lower the nitrate and count for
  breeding like a full-grown plant of ours (a little less), without growing and without needs; Fintastic's live rock
  filters salt water. Modpacks add more with profiles.
- **Liquid fertilizer** makes them grow up to half as fast again; the plants use it up, too much feeds the algae. A
  **fertilizer maker** mixes it from kelp meal, nutrient salt and water and pipes it into the tank; the dosing pump doses
  it too.
- **Every plant grows wild** in the waters of its origin: Anubias and Bucephalandra on stones in jungle water, stem
  plants in swamps, Vallisneria in rivers, Marimo balls in cold lakes, floating plants on calm water. The wild carpets
  are fine sprigs standing apart on loose leaves (each species with its own leaf form), the wild mosses round cushions of
  leafy discs, the Marimo round balls. Shears cut a cutting, the plant grows back.
- Every plant and coral has **real leaves, polyps and tentacles that sway** in the water, inside and in the miniature
  outside; zoanthids and star polyps close when a fish swims by. Kelp and seagrass sway too.

![A time lapse: cuttings grow into Vallisneria, Rotala, Ludwigia, a sword plant and a Monte Carlo carpet](docs/images/bettacraft-plant-growth.gif)

![A pond in the world: wild carpets, mosses, stem plants and floating plants in the water, sedges and carnivorous plants on the bank (Complementary Reimagined shaders)](docs/images/bettacraft-wild-plants-shaders.jpg)

![The planted tank with Complementary Reimagined shaders](docs/images/bettacraft-planted-tank-shaders.jpg)

## Tankmates and small animals

- **53 freshwater tankmates** with their own models and behaviour: tetras (neons also Diamond, Gold and Albino, gold
  cardinals, albino glowlights), rasboras and danios, rainbowfish, corydoras (albino and longfin panda, albino sterbai, the
  bronze cory with Albino and Gold Laser), plecos, otocinclus, loaches, the garra and the panda garra, barbs, guppies and
  endlers (own genetics with 28 strains), platys, mollies and swordtails, gouramis, **cichlids** (rams in six forms with
  Black and German Blue, Apistogramma, angelfish, discus) and **puffers**. Shoals, water ranges, predators and prey, fin
  nippers, snail eaters, and a breeding style per species (glued eggs, caves, egg scatterers, livebearers, foam nests,
  open and cave brooders that guard their young, a mouthbrooder). Small fish dart off now and then and the shoal follows
  its leader, bottom fish scoot, fish that are active by day rest more at night. **In the wild** (and once you let them
  go) a shoal swims as a school behind its leader too. In a tank or a pond the fish **keep their distance** instead of
  pushing each other about, and pick spots away from the others when they swim on (`features.visuals.fishSpacing`).
- **Small animals:** Neocaridina in eleven colours with selection grades, bee shrimp (Crystal Red/Black S to SSS, Blue
  Bolt, Wine Red, Tiger), Sulawesi shrimp and four Tylomelania (orange, the Himalaya with its ribbed shell and golden dots,
  gold, chocolate), dwarf crayfish, nerites, apple snails, ramshorns and more crawl
  over floor, plants and glass; algae grow and the cleaning crew eats them. Crayfish stay in their hides by day and come
  out at night. **Dwarf clawed frogs** breed like in nature: a cool water change sets a pair off (amplexus), the spawn
  floats at the surface (fish eat it, floating plants hide it), the tadpoles need infusoria and become froglets. **Big
  crayfish** (the Florida crayfish in blue and orange, the all-female marbled crayfish) eat plants, dig them up and catch
  slow fish.
- **New in M81:** the sparkling gourami (the males **croak**, you hear them outside the tank), the white cloud mountain
  minnow (cool water, also a pond fish in summer) and the lyretail killifish, each with its own textures and the minnow and
  the killifish with a gold form.
- **Animal behaviour** (`features.visuals.animalBehaviour`): hungry cichlids, puffers, pond fish and bettas **beg at the
  glass** in front of you; at night in a dark tank the fish **rest and turn pale** (bettas under the surface or on the betta
  hammock); puffers **blow themselves up** when hurt; stingrays dig into the sand. Snails **pull into their shells** in water
  that does not suit them and racer nerites **climb out** of bad water; shrimp **moult** and leave their skins and **gather
  at the food**; crayfish **raise their claws** at each other.
- **Every animal has its own icon** in its bucket, fish bag or transport tub (and every amphibian and reptile in its box):
  you see which fish, shrimp, snail or crayfish is inside (the gene-coloured ones in their colour).
- **Axolotls** (vanilla) get real care in a tank: cool water with a cooler, eggs on the plants, larvae, and the five
  colours inherited by Mendel (blue recessive and rare).
- **Wild animals and corals** live in the waters they come from (jungle, swamp, river, mangrove, warm and lukewarm
  ocean); the waters are biome tags, so the biomes of biome mods count too. Catch them with the aquarium net. An own
  frugal spawn pass keeps them findable next to the fish of other mods (the shrimp and snails with their own limit, in
  shallow water by the bank); `/bettacraft wildlife` shows what lives where.
- **Water animals of all mods** (fish, axolotls, tadpoles, seahorses ...) live in the aquariums; whales, bosses and
  hostile mobs are refused with a reason, other big animals go by the size rule of the big tanks.

![An Amazon tank: discus, angelfish, rummy nose and cardinal tetras between sword plants](docs/images/bettacraft-amazon-tank-swimming.gif)

![A shrimp tank: Neocaridina in every colour, bee shrimp, nerites and a dwarf crayfish](docs/images/bettacraft-shrimp-tank-crawling.gif)

![Buckets, critter buckets, fish bags and terrarium boxes, each with the animal inside as its icon](docs/images/bettacraft-animal-icons.png)

## Reef tanks and seahorses

- Sea water, salinity, protein skimmer, flow pump, reef and live rock, actinic light. Seven corals and the bubble tip
  anemone grow with light, flow, calcium, alkalinity and magnesium (four-channel dosing pump), bleach or glow and give
  frags. Clownfish spawn at their anemone, and their **larvae need rotifers** that live on phytoplankton (both cultured in
  bottles); tang, goby, chromis, damsel, the lyretail anthias (a shoal fed often), the **Banggai cardinalfish** (the male
  broods in his mouth), the **mandarinfish** that lives only on the copepods of the live rock, cleaner and fire shrimp,
  hermit crabs, turbo snails.
- **Seahorses** (the lined seahorse in three colours and the dwarf seahorse) swim upright, hold on to seagrass, kelp and
  corals with their tails, eat live food, and the male gives birth from his brood pouch.
- **Sump** in the cabinet under the tank: its water counts with the tank, its chambers hold heaters, a protein skimmer,
  filter media and a **refugium** with Chaetomorpha that takes up nitrate; a **calcium reactor** dissolves coral rubble with
  CO2 for the stony corals.

![A reef tank: clownfish at their anemone, green chromis, a yellow tang, seahorses and corals](docs/images/bettacraft-reef-tank-swimming.gif)

![A seahorse tank: yellow, orange and wild lined seahorses and dwarf seahorses between seagrass, kelp and soft corals](docs/images/bettacraft-seahorse-tank-swimming.gif)

## Brackish water and mangroves

- The **archerfish** shoots insects off the leaves above an open tank with a jet of water (and now and then a player), the
  **mudskipper** skips over the mud of a brackish paludarium and climbs roots, the **Amano shrimp** needs brackish water for
  its larvae (net them over into a brackish tank), and a **mangrove propagule** grows into a small mangrove with stilt
  roots and a crown over the water.

![A brackish mangrove paludarium: archerfish spit at the leaves of the mangrove, mudskippers on the mud beach](docs/images/bettacraft-mangrove-archerfish.gif)

## Big tanks and big animals

- **Big tanks** up to 32 x 16 x 32 blocks with a coarser interior (scale 8 or 4); a decorated tank that grows past 16
  blocks keeps its layout at the new scale, and nothing is lost.
- **A size rule** for big animals by their real length (12 x 6 x 3 blocks and 100 water blocks per metre, adding up).
- **Ten giants:** pangasius, redtail and wels catfish, arapaima and motoro stingray in fresh water; bamboo shark (it lays
  egg cases that hatch when there is room), blacktip reef shark, spotted eagle ray, schooling cownose rays and the
  honeycomb moray in its lair in sea water. Wild in rivers, jungle water and warm oceans; vanilla **dolphins** in very
  big sea water tanks (they want raw fish by hand or from a feeder). The giant fish of other mods (arapaimas, coelacanth,
  tuna, gar, catfish, the manta ray and shark of Living Things) go into big tanks by the same rule with their real length.
- Caught with the **large net** or the **steel leader** into a **transport tub** that carries one animal; big animals
  swim wide curves, turn slowly and eat the small fish of their tank.

![A blacktip reef shark in a big sea water tank](docs/images/bettacraft-giant-shark.jpg)

![A spotted eagle ray](docs/images/bettacraft-giant-eagle-ray.jpg)

![A wels catfish in a big freshwater tank](docs/images/bettacraft-giant-wels.jpg)

![Two dolphins in a 32 x 8 x 16 sea water tank](docs/images/bettacraft-giant-dolphin.jpg)

![A big sea water tank with a blacktip reef shark, eagle and cownose rays and a bamboo shark](docs/images/bettacraft-big-sea-tank.jpg)

## Ponds

- **Ponds of your own:** dig a hole, fill it with water and place a **pond pump** at its edge. The pump finds all the water
  joined to it (up to `ponds.maxWaterBlocks`, 1024 by default) and gives it the care of a tank: temperature, water quality,
  nitrate, oxygen, salt and a log. Everything stays 1:1 in the world: the fish swim in the real water, the plants grow on its
  bottom and banks. Water joined to a river, a beach or the sea is **open water**, a bigger one is **too big**: the care rests
  until it is walled off or made smaller.
- **Weather and seasons:** the water follows the air of the biome, the time of day and the seasons of Serene Seasons; rain
  tops the level up and dilutes, the sun lets it evaporate, frost **freezes the surface** over (real ice, no oxygen through
  it). Tropical fish need a heater in a cold pond.
- **Technology on pipes:** a **multiblock filter** touching the pump or its pipes filters the pond (three times its media's
  blocks) and heats or cools it with its **pond heater** and **pond cooler** segments (blocks placed against the filter, 256
  water blocks each, at most six per filter; the small, medium and large heaters do nothing for a pond); external filters do
  nothing for a pond (the log, the menu and the overlays say so). Air pumps, water pumps and reservoirs, the water change controller and level sensors on the pump's lines work for the pond; sea salt at the pump makes a **salt water pond** with
  corals and sea fish. Bettas, tankmates, frogs and the fish of other mods breed in a pond with the genetics of a tank.
- **Pump sides with roles:** every side of the pond pump is a plain line, **to filter**, **from filter** or **water feature**
  (pipe wrench, or the six side buttons in the devices tab of the pond menu; a pipe bundle carries both filter lanes). A
  multiblock filter works for a pond when its supply and its return both belong to it, so it can stand **away from the pond**
  on pipes; filters right at the pond need no roles, old ponds keep working.
- **Water features:** the **water spout** (on the pond wall), the **waterfall stone** (as steps a cascade) and the **garden
  fountain** (in the water) are fed by a pump side with the role water feature (`ponds.waterFeatureFlow` mB/t each) or a filter's
  outlet and add oxygen by their flow (`ponds.waterFeatureOxygen`, more for a fountain and a longer cascade); with power costs the
  pump needs `ponds.waterFeatureFe` FE/t for each. Dry without power, water or when the water misses the pond; the overlays say
  why. Switch `features.ponds.waterFeatures`. As steps, the lower waterfall stone of each step gets a notch in its back rim by
  itself, so the upper sheet falls into its channel.
- **Disguised water features:** a right-click with a full, opaque block (any stone, planks, bricks, logs, also of other mods)
  gives a spout or a waterfall stone that block's look. Switch `features.ponds.waterFeatureDisguise`.
- **The pond menu** at the pump (only there; clicking the water does what it always does): overview, water, animals with
  take-out, breeding, devices and log. Jade, WTHIT and The One Probe show the pond at the pump.
- **Nine pond fish:** koi in nine colour varieties (Kohaku, Taisho Sanke, Showa, Ogon, Asagi, Chagoi, Shusui, Tancho and the
  wild Magoi), goldfish (red, red-white, yellow, black, calico, comet), shubunkin, sunbleak, bitterling, stickleback, golden
  orfe, pumpkinseed and, for salt ponds, the garibaldi.
- **Thirteen pond plants** that grow at the water of a pond: water lilies in four colours, the sacred lotus, the yellow pond
  lily, cattail, common reed, flowering rush, pickerelweed, yellow flag iris, arrowhead, marsh marigold, mare's tail, water
  soldier and water violet; young, grown and flowering, wild at swamps and rivers. Our **aquarium plants and corals** can be
  planted in a pond too and grow there.

![A garden pond between cherry trees and flower beds: koi, goldfish and orfes, water lilies and marsh plants, a cascade in the rockery, two spouts in the garden wall and a fountain (Complementary Reimagined shaders)](docs/images/bettacraft-pond-garden-shaders.jpg)

![Koi in many colours and goldfish between water lilies, seen from above (Complementary Reimagined shaders)](docs/images/bettacraft-pond-koi-shaders.jpg)

![Under water in the garden pond: koi and goldfish over a ground of sand, gravel and clay (Complementary Reimagined shaders)](docs/images/bettacraft-pond-under-water-shaders.jpg)

![A cascade of three waterfall stones in a rockery, disguised as mossy cobblestone; the water falls into the notch of each lower step (Complementary Reimagined shaders)](docs/images/bettacraft-pond-cascade-flowing-shaders.gif)

![The garden fountain sprays upwards and falls back in four arcs](docs/images/bettacraft-pond-fountain-spraying.gif)

![Two water spouts in a garden wall, disguised as stone bricks (Complementary Reimagined shaders)](docs/images/bettacraft-pond-spouts-shaders.jpg)

![A salt water pond on the beach: corals, garibaldis, clownfish and a yellow tang, a fountain, the multiblock filter with a pond heater (Complementary Reimagined shaders)](docs/images/bettacraft-pond-salt-shaders.jpg)

![Two winter ponds between snowy spruces: the one without a heater froze over, the one with a pond heater on its filter stays open (Complementary Reimagined shaders)](docs/images/bettacraft-pond-winter-shaders.jpg)

## Terraria, paludaria and their plants

- **Terrarium and paludarium:** a tank without water is a terrarium, one with water and land built in its interior a
  paludarium, with air temperature, humidity and UV; heat mats, basking lamps, misters and a thermo-hygrometer. The
  tank type can also be fixed in the menu, so a terrarium is never flooded by mistake.
- **36 terrarium plants** for the land of terraria and paludaria, in three habitats: bromeliads (Neoregelia, Guzmania,
  Vriesea), the air plant, Fittonia, Pothos, Marcgravia, ferns, cushion moss, reindeer lichen, Selaginella, a miniature
  orchid, the rex begonia and Peperomia for the rainforest; sundew, trumpet pitcher, Nepenthes, Venus flytrap,
  butterwort, sedges, soft rush and papyrus for the swamp and the shore; cacti, Echeveria, Haworthia, aloe, agave, living
  stones, stonecrop and grasses for the desert.
- They grow by the **light, humidity and air temperature** of the tank (each species its own ranges, shown in its
  tooltip), languish in the wrong climate or under water, spread (side shoots, runners, offsets) and keep the air humid.
  Shears take cuttings, **offsets** (cacti, succulents, bromeliads, the air plant) and **divide** the mosses.
- **Wild** in jungles, lush caves, swamps and mangroves, deserts, badlands and savannas; outside a tank they can be planted
  as decoration. Tortoises **graze** the prickly pear, the stonecrop and the grasses, dart frogs carry their **tadpoles
  into the cups of grown bromeliads**, snakes and geckos **hide** among the plants; aquarium plants grow emersed above the
  water of a humid paludarium.

![A rainforest paludarium: dart frogs hop over moss between bromeliads, ferns and orchids, Endler guppies in the water](docs/images/bettacraft-paludarium-frogs.gif)

![A rainforest terrarium full of terrarium plants: bromeliads, Fittonia, ferns, Pothos, orchids and an air plant on a branch, crested geckos](docs/images/bettacraft-terrarium-plants.jpg)

![Inside the rainforest terrarium: the plants at their own size](docs/images/bettacraft-terrarium-plants-inside.jpg)

![A desert terrarium: leopard geckos and a corn snake between cacti, agave, aloe and living stones under a basking lamp](docs/images/bettacraft-desert-terrarium.jpg)

![A swamp paludarium: Minecraft frogs on the bank between pitcher plants, sundews and sedges, dwarf clawed frogs and a betta under the lily pads](docs/images/bettacraft-swamp-frogs.jpg)

## Turtles, frogs, geckos and snakes

- **Turtles:** musk turtle, red-eared and yellow-bellied slider, Hermann's tortoise (brumates in the cold) and Reeves'
  turtle; eggs in sand or soil, and the **nest temperature decides the sex** of the hatchlings. **Grown sea turtles** go
  into big sea water paludaria with a beach.
- **Amphibians and reptiles:** poison dart frogs (tadpoles in the water or in the bromeliads), Cranwell's horned frog,
  leopard and crested geckos (the crested one climbs the glass) and the corn snake, with crickets and fruit flies from
  their cultures; wild in jungles, deserts, forests, savannas and swamps.
- They **move like the real animals**, in the world as in the tank: each keeps its hours (dart frogs, the mudskipper and
  the turtles by day, the geckos, the horned frog and the musk turtle at night, the corn snake at dusk and dawn), goes at a
  calm pace with short sprints, climbs branches, roots and rocks, sits on leaves, hides in caves and under overhangs, and
  does things while it sits still: the snake raises its head, flicks its tongue and lies coiled, lizards look around and
  wave the tail tip, frogs call with a pumping throat, turtles stretch their necks. In the world they bask in the sun and
  run from a player who comes close. **Climbing in the world:** turtles, the tortoise, the leopard gecko and the corn
  snake climb one-block steps instead of jumping (the snake lays its body over the edge: head on top, a piece on the face,
  the rest on the floor), the crested gecko climbs whole walls (to the top and over, or part of
  the way to hold on), the mudskipper climbs logs and mangrove roots; snails and shrimp climb walls under water.
- **Behaviour** (`features.visuals.animalBehaviour`): turtles **pull in head and legs** when hurt, when you walk up to them or
  after a box or bucket; the tortoise sleeps pulled in at night and digs in halfway to brumate; water turtles **dive off the
  land** when you come running. Geckos **shed their skin** (pale and patchy for half a day; a crested gecko in dry air sheds
  badly) and lick their eyes; two male mudskippers display; frogs **call when the mister sprays** or it rains, and the dart
  frogs court after it (`features.terrariums.rainCourtship`). The handbook page *Animal behaviour* lists it all, the quest
  *Animal Watcher* asks you to see it.

![A desert terrarium in motion: the leopard geckos walk and look around, the corn snake crawls](docs/images/bettacraft-desert-terrarium-walking.gif)

![A sea water paludarium with a beach: a sea turtle swims, a hatchling sits on the sand](docs/images/bettacraft-sea-turtle.jpg)

![A turtle paludarium: red-eared and yellow-bellied sliders bask on a log and on the bank under a basking lamp, a Reeves' turtle swims among frogbit](docs/images/bettacraft-turtle-paludarium.jpg)

![A paludarium with sliders and a musk turtle under a basking lamp, and a leopard gecko terrarium](docs/images/bettacraft-terraria.jpg)

## Guests: pets, animals of other mods and mobs in glass

- **Land animals of other mods:** with a terrarium profile they get our care, breeding and walker in terraria and
  paludaria: the Naturalist tortoise, alligator, lizard, snake, scorpions, snail, crab, dragonfly, duck and capybara, the
  Critters and Companions dragonfly, leaf insect and otter; the terrarium box catches them. Fish live in the water part of
  a paludarium.
- **Insects, small mammals and birds of other mods:** butterflies, fireflies (they glow at night), beetles, ladybugs,
  hedgehogs, rats, ferrets, red pandas, koalas, owls, penguins, flamingos and more of Naturalist, Critters and Companions
  and Living Things; fliers need a lid, woodlice and snails are the clean-up crew, mammals and birds breed as pairs; the
  komodo dragon, bears, deer, zebras and lions in big terraria. The Aquaculture turtles follow our turtle rules.
- **Minecraft animals as pets:** chickens (chicks from eggs in the sand), rabbits on grass, bees with flowers and a mini
  beehive in the interior, frogs in paludaria, cats, foxes, parrots, armadillos, bats and wolves at their real size; pigs,
  sheep, cows, horses, llamas and pandas in big terraria. Caught with the terrarium box or bait; no drops, no farm.
- **Mobs in glass:** drowned, zombies, skeletons, spiders, small slimes and a few more live **shrunk and harmless** in
  tanks: caught with the mob jar, lured with bait or put in from an EnderIO soul vial; a zombie under water becomes a
  drowned, fed pairs breed, and they never drop anything. Mobs and pets walk with real steps in their tanks.

![A terrarium with Minecraft pets: chickens, rabbits, a bee at its mini beehive and a cat](docs/images/bettacraft-terrarium-pets.jpg)

![Mobs in glass: a spider, a skeleton, a zombie and a small slime in a terrarium with a lid](docs/images/bettacraft-mobs-in-glass.jpg)

## Equipment and water

- Internal, external, sponge and corner filters (the external filter may stand beside its tank or one or two blocks lower;
  sneak-click it to choose the tank from a list), cabinets of any wood or stone (with the filter, two heaters and an air pump inside; a
  row of cabinets gets one front with drawers at both ends and double doors between them, or a front of your choice;
  cabinets join to the back as well, so a 10 x 5 tank stands on one under-cabinet, the middle may be normal blocks; all
  cabinets under one tank open as one menu, in any shape, every filter with its own outlet side, the air pumps, sumps and
  heaters of all of them in one strip; two heaters or coolers per external filter in the cabinets),
  automatic and clip-on feeders, air pumps with air stones (bubble columns), light bar (also lying directly on a lid), LED panel and high-power LED in 16
  colours with dimmer and daylight timer.
- **One pipe system:** two pipes for everything, glass (50 mB/t) and stainless steel (250 mB/t), carry water with all its
  values. A pipe joins every neighbour that fits, on every side, so lines branch by themselves; the **pipe pliers** closes
  single sides, so lines side by side stay apart. A line takes its **role from the port it reaches** (filter inlet: intake
  line, blue rings; outlet: return line, orange; the controller's fresh water ports green, its waste water ports brown; no
  port: a plain water line), and a line at ports of two roles is a **short circuit** (red) that stops the filter or the
  controller. A line carries what its weakest pipe carries; several lines of one role add up. Jade, The One Probe and WTHIT
  show every line's role and flow.
- **Bundles and the interior:** two to four pipes of any role in one block, each its own line; where a bundle docks on a
  tank, every line gets its own flange and its own dock inside, with its own guard (also put on from outside onto the
  clicked flange). Glass and steel pipes placed inside a tank are its interior pipes, also as interior bundles of up to four
  lanes; a bulkhead leads through the floor; lily pipes, nozzles, spray bars and intake strainers make their own currents.
- **One filter, many aquariums:** a multiblock filter of any size with media that clog serves every tank its intake and
  return lines reach (guards inside keep the animals out), the cleaning and flow shared by water volume; a pipe cover (or
  the facades of AE2, EnderIO, Mekanism Covers and Cable Facades) hides the pipes behind any block.
- **Water changes and top-off:** nitrate makes water changes matter. The **water change controller** has four ports (fresh
  water in and out, waste water in and out); against a tank or a multiblock filter two pipes do, standing free in a central
  technical room all four run through pipes. Fresh water always comes through a pipe (reservoir, a pump at a water source,
  the reverse osmosis unit, another mod's tank), the old water goes to a **drain**. The **level sensor** only measures and
  gives a redstone signal; the controller reads it and tops off evaporated water. Without an intake guard the waste water
  line sucks in the drained share of the young animals.
- **Water chemistry:** TDS, pH and hardness from water, substrate (active soil), driftwood, leaves and CO2, with a range
  for every animal; CO2 cylinders and bio CO2, a reverse osmosis unit, and RO and sea water as fluids for other mods.
- **Power, your choice:** by default nothing needs energy; one setting, `power.costs` (OFF / EASY / HARD), says what the
  devices cost. Every tank has **one energy store** for all its devices, charged by Forge Energy (Team Reborn Energy on
  Fabric) at any tank block, filter, cabinet or light; it grows with the tank's water blocks and the cabinets under it. A
  power regulator, own procedural sounds. No generator? The **crank** at a cabinet or the external filter charges the
  tank's store (about 20 seconds for a day of a medium tank on EASY), and it winds the springs of the water devices and
  machines. A device without power looks switched off (no jet, bubbles, glow or running sound) and the overlays say "No power". With **Create** a drive adapter on the tank or on its cabinet (or a shaft in the cabinet) charges the store from rotation,
  with real stress.
- **Tanks on the road** (Create, NeoForge 1.21.1): on Create contraptions, carts and trains the care goes on with the
  tank's data (hunger, temperature, water quality, the filters and heaters that travel along, powered by the tank's buffer,
  a drive adapter that turns with the trip or FE batteries of the contraption); on Create Aeronautics airships the animals
  stay real and everything runs as on the ground. The water sloshes in curves and when a contraption stops.

![One multiblock filter for three tanks: its blue intake line and orange return line branch to every tank](docs/images/bettacraft-filter-lines.jpg)

![A planted tank with two bettas on a Create minecart contraption: the water sloshes in the curve](docs/images/bettacraft-create-cart.jpg)

## Monitors, maps and waypoints

- **Monitors:** monitor blocks join into screens of up to 8 x 5 blocks that find every tank around them and show a
  dashboard: values, traffic lights with the tank's warnings, graphs over up to 7 in-game days, animals and breeding,
  devices and power, alarms with a redstone signal and the logbook; arranged by drag and drop in an editor.
- **Alarm waypoints:** a monitor alarm (and a warning of the hired aquarist) sets a waypoint at the tank in **JourneyMap**,
  **Xaero's Minimap** and World Map and **FTB Chunks**, for the owner and the listed users of the tank only. Every user
  switches it per tank in the users tab, the owner and the caretakers for all users; the client config has a switch per
  map mod for packs with several of them.

![A monitor wall between a betta tank and a reef tank: status, a temperature graph, a salinity alarm, animals, devices and the logbook](docs/images/bettacraft-monitors.jpg)

## Food and live food

- **Live food cultures:** tubifex worms in a dish with mud and mulm (or the waste water of a tank), daphnia in a barrel
  with yeast or green water and light, mosquito larvae and artemia; they grow, go stale, crash when crowded or hot. A
  **live food pump** feeds them through the pipes into the tanks on a schedule.
- **Culture jars on a block:** sneak + right-click puts an infusoria, artemia, rotifer, phytoplankton, green water, cricket
  or fruit fly culture down on the top of a block, up to four per block like candles; they ripen there (cloudy, full or
  teeming when ripe), a right-click takes out the jar you point at, a hopper below takes the ripe ones, and the overlays
  and the tooltip show the time left.
- **Food maker:** pellets, flakes, granules, algae wafers, fry powder, shrimp food and frozen food from wheat, kelp, fish,
  spider eyes, sugar, eggs, vegetables and live food; runs on a spring wound with the crank (a day per spring) or on FE.
  Hoppers, AE2 and Refined Storage fill and empty it, the feeder and the reservoir.
- **Water canister:** two buckets of water to carry, plain water also in swamps and at sea (sneak for swamp or salt water); it
  fills glass bottles in a crafting grid (up to eight, 250 mB each) and takes their water back, can be set down as a small block
  to fill bottles and buckets at, and the hired aquarist fills his bottles from it. Bottles never change their water.
- **Food variety:** favourite and poorly suited food for every kind of eater; a varied diet helps the fish recover and
  makes the bettas' colours stronger. All data-driven (item tags).

## The aquarist villager and the hired aquarist

- **Aquarist villager:** place a breeding basin in a village and an unemployed villager becomes an aquarist. He sells
  food, floating and aquarium plants, terrarium plants, shrimp, snails, test kits, substrate and live food cultures, as a
  master pairs of rare bred tankmate varieties, and **buys your bettas and bred tankmates** for emeralds by the rarity of
  their visible genes (a data file modpacks can change).
- **Hired aquarist:** once a player keeps three tanks and bred something, an aquarist (a person of his own, with four
  procedural looks) comes by and offers his work; refused, the next one comes days later after another breeding. Hired, he
  lives in a bed near a breeding basin, takes an emerald (or some bread) a day from a chest there and really walks to the
  tanks: feeding from the chest, water changes from the reservoir, algae, trimming plants (cuttings into the chest),
  moving young into a rearing tank (in empty fish bags from his chests) and warnings in the chat (map waypoints); seven tasks
  with three levels each in his menu. Multiplayer: each player has his own; he works only at his employer's tanks, those of the FTB Teams party and
  those released for him in the tank menu, never at locked ones. Without wage he slows down and leaves after three days.
  He finds his way to a place to stand next to the basin or tank (the best one he can reach), opens and shuts wooden doors,
  fence gates and the trapdoor on top of a ladder (and shuts each behind him, also one that was open, both wings of a double door),
  climbs ladders, vines and scaffolding (stairs where both lead there), fetches water from endless water within 16 blocks of the
  basin when there is none at it (never using up a single water block), changes the water of small tanks in bottles, **tops every
  tank up** once a day to its water target (the Water tab: full, a paludarium up to its water part, or set there), washes out
  simple filters for mulm and says at once, with where he stands, when he finds no way; `/bettacraft aquarist path` shows his way
  with particles. When no food in his chest suits a tank he names the animals and what they want.
- **Food bench:** benches side by side join into one table in any shape near his basin; with his task Food he harvests the
  culture jars on it and the larva tubs, hatcheries, food makers, barrels, dishes, composters and furnaces anywhere within 16
  blocks (also a basement or a first floor) into his chests, refills them, works the food makers and
  (level 3, the default) sets up new jars and tubs on its free places and **makes every food his tanks need himself** from the
  raw materials in his chests: cultures and salt water crafted at the bench, bottles filled at water nearby, dried kelp and sea
  salt from empty furnaces within 16 blocks (your own loads stay untouched), the food makers loaded, a stock of 16 of each food
  (4 to 64 in his menu); his menu and the bench say what he lacks. A second chest takes the plants he trims, and he uses those
  trimmings as organic matter, tubifex food and compost. Dry food takes any protein (larvae, worms, insects, eggs, seafood):
  fish is never a must.
- **A team of aquarists:** after a week of work without a break, enough tanks (three per aquarist), another breeding and no
  trouble, the first aquarist recommends a friend (tab Friend in his menu, and in the chat); up to three per player
  (configurable up to ten). Each has his own bed, basin, chests and wage, every tank is looked after by exactly one of them
  (the nearest workplace, or chosen in the menu), and the tab Team of every aquarist's menu shows them all.

![The aquarist villager at his breeding basin, two betta tanks beside him](docs/images/bettacraft-aquarist-villager.jpg)

![Two hired aquarists at work at their employer's tanks: one with the pellets, one with the fish bag](docs/images/bettacraft-hired-aquarist.jpg)

## Handbook, progression, switches

- Every catcher (buckets, bags, terrarium boxes, transport tubs, mob jars) asks before it lets an animal go into the world,
  and none lets go for half a second after a catch, so a double click never releases what you just caught.
- 412 handbook pages in English and German with a page for every animal, plant, coral and device and where to get it
  (generated from the game data): GuideME on NeoForge; on Fabric the same pages as a Patchouli book (1.21.1) or a
  Modonomicon book (1.21.11 and 26.x), converted at build time. 79 advancements, information pages in JEI, REI and
  EMI (both loaders), the **+** of their food maker and crucible recipes (the ingredients in the recipe's amounts from the
  inventory into the inputs, the food maker chooses that recipe; Fast Craft Book too), tooltips, and an FTB Quests chapter of 130 quests for modpacks.
- Every feature has its own switch (`features.<group>.enabled` and sub-switches, 189 feature switches in all): off, it loses its recipes,
  trades, loot and spawns, hides from the creative tab, JEI and the handbook, and its logic rests (nothing is deleted).
- Presets for modpacks (`preset = SIMPLE | REALISTIC | DECOR`), a care mode without deaths (`care.mode`), optional death of
  old age (`health.oldAge.enabled`).

## Update check

- Once per game start the client asks GitHub's release list whether a newer Bettacraft for its loader and Minecraft version
  is out and says so once in the chat: "Bettacraft 1.66.0 is available (installed: 1.65.0): [CurseForge]
  [Modrinth] [Direct] [GitHub]" (the project pages, the jar of exactly this loader and version, the release page). A prerelease install
  (alpha, beta) also hears of newer prereleases, a full release install only of full releases. Nothing about the player or the computer is sent;
  errors (no network, rate limit) stay quiet. Client option `checkForUpdates` (off: no request at all); a dedicated server
  never asks.

## Debug log and bug reports

- `/bettacraft debug all on` (operators, and the owner of a single player world) writes what happens and why to
  `logs/bettacraft-debug.log`: deaths with their reason, breeding results, refused animals, the tank log, packet sizes,
  the jobs of the hired aquarist, wild spawns and the errors of integrations, in ten areas that can be switched one by
  one (also for good in the common config: `debug.logLevel`, `debug.areas`). The normal log stays clean; warnings that
  repeat come at most once a minute. Switched off (the default) a debug line costs nothing.
- `/bettacraft report` writes `logs/bettacraft-report-<date>.txt` with the versions, the integrations and every loaded
  mod, the config values that differ from the default, the tank you look at with its animals and the end of the debug
  log, for the [bug report form](https://github.com/0verEngineer/BettaCraft/issues/new?template=bug_report.yml). See
  "Reporting bugs" in the README.

More pictures, most also with shaders, are in [docs/images](docs/images).
