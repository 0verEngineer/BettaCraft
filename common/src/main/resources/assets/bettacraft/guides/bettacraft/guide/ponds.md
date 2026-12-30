---
navigation:
  title: Ponds
  icon: bettacraft:pond_pump
  position: 78
feature: ponds.enabled
---

# Ponds

<GameScene zoom="3" interactive={true}>
  <Block id="minecraft:stone" x="0" />
  <Block id="minecraft:water" x="1" />
  <Block id="minecraft:water" x="2" />
  <Block id="minecraft:stone" x="3" />
  <Block id="bettacraft:pond_pump" x="0" y="1" p:facing="west" />
  <Block id="minecraft:water" x="1" y="1" />
  <Block id="minecraft:water" x="2" y="1" />
  <Block id="minecraft:lily_pad" x="2" y="2" />
</GameScene>

A pond is water you dug and filled yourself, outside of any tank, with the care of a tank: its water has a **temperature,
quality, nitrate, oxygen and salt**, and the animals swimming in it are looked after like in an aquarium. Everything stays
1:1 in the world: the fish swim in the real water, the plants grow on its bottom and banks.

![A garden pond of the showcase: koi, goldfish and shubunkin between water lilies, cattails, reeds and irises](images/pond_garden.png)

## Making a pond

1. Dig a hole and fill it with water (source or flowing water; waterlogged blocks such as seagrass count too).
2. Place a [pond pump](ponds/pond_pump.md) **at its edge**, so that it touches the water.
3. The pump looks at all the water joined to it (every 5 seconds, and at once when a block next to it changes). Right-click
   it: the **pond menu** shows what it found (see the [pond pump](ponds/pond_pump.md)).

What the pump can find:

| Status | Meaning |
|---|---|
| **Pond** | a working pond: its care runs |
| **Open water** | the water reaches a biome of the sea, a river or a beach<Tech> (`#bettacraft:open_waters`)</Tech>: no pond, the care rests. Wall it off and it is a pond again; its values are kept. |
| **Too big** | more than <Setting key="ponds.maxWaterBlocks"/> water blocks (1024 by default): the care rests until it is smaller |
| **No water** | the pump touches no water |
| **Secondary** | another pond pump at the same water controls it (the lowest one); this pump does nothing |

![Open water (the pond reaches a river) and a pond too big for the pump: the care rests in both](images/pond_open.png)

## The water of a pond

* **Temperature** follows the air: the biome, the time of day and, with Serene Seasons, the season. Much water changes its
  temperature slowly (<Setting key="ponds.temperatureTauDays"/>). Tropical fish such as bettas need a **heater** in a cold pond: the
  [pond heaters and pond coolers](ponds/pond_heater.md) (256 water blocks each), segments of a **multiblock filter** on the pump,
  heat or cool the pond to its target temperature (at most six per filter; the small, medium and large heaters do nothing for a
  pond).
* **Rain and sun:** rain on the open surface tops the **level** up and dilutes salt, waste and nitrate; sun and warmth let it
  evaporate (what is dissolved stays behind). The level is a share of the dug water; no water blocks are added or removed.
  Below <Setting key="ponds.lowLevelBelow"/> % the water is bad for the animals.
* **Frost:** below 0 °C the open surface **freezes over** (real ice on the water); under the ice the water stays liquid, but
  no oxygen comes in. A heated pond thaws again. Floating [pond plants](plants/pond_plants.md) on the surface come off as items
  when it freezes.
* **Water quality and nitrate:** the animals foul the water; the pump itself, a multiblock filter, the open surface and the
  **plants** clean it. A small pond with few fish does without a filter for a while: a 6 x 6 x 2 pond with four small fish
  keeps good water for about seven weeks without one (with a two-chamber multiblock filter almost four times as long); rain and
  water changes freshen it. A water change controller on the pump's lines changes water at its interval.
* **Oxygen:** from the open surface, air pumps and filters; warm water and many animals use more. Plants make oxygen in the sun.
* **Salt:** right-click the pump with **sea salt** (sneaking: the whole stack) or a salt water bottle for a salt water pond.
  Rain dilutes it, evaporation concentrates it. Fresh water fish get a salt shock in it, sea fish need it.

With `features.ponds.nature = false` there is no weather: every pond keeps <Setting key="ponds.mildTemperature"/> and its level.

![Two winter ponds: the one without a heater froze over, the heated one stays open](images/pond_winter.png)

![A tropical pond heated by the pond heaters of its multiblock filter: bettas, danios and guppies between aquarium plants and a lotus](images/pond_tropical.png)

![A salt water pond: garibaldi and clownfish between corals](images/pond_salt.png)

## Animals

Bettas, tankmates, dwarf clawed frogs, axolotls and the fish of Minecraft and other mods in the pond's water are its
inhabitants. They stay in the world (they do not despawn) and have their needs as in a tank: food, temperature, water,
oxygen, salt and space (<Setting key="ponds.blocksPerFish"/> water blocks per adult fish). Animals that belong to a tank stay the tank's.
Nothing spawns by itself in the water of a working pond or on its surface (no wild cod, squid, drowned or other mod's
predator; spawn eggs, buckets, tubs, bags, breeding and spawners still work; <Setting key="ponds.blockNaturalSpawns"/>).

* **Feeding:** throw food into the water: the fish that eat it take it, the hungriest first. A tank feeder on a block right
  above the open water feeds the pond at its feeding times.
* **Breeding** (<Setting key="features.ponds.breeding"/>): a fit pair at its breeding temperature gets ready over the days (faster among
  plants) and the young hatch right away among the plants; the genetics are those of the tank breeding. The animals tab of the
  pond menu lists the animals by species; click a species for its **population limit**, as in the
  [tank menu](aquarium/menu.md) (<Setting key="features.breeding.populationLimit"/>).
* The intake of the pump sucks in fry now and then; an **intake sponge** (right-click the pump with it) protects them.

## Aquarium plants and corals in a pond

With <Setting key="features.ponds.aquaticPlants"/> the aquarium plants and corals of Bettacraft grow in a pond too, not only in the
[interior](interior.md) of a tank.

* **Planting:** right-click the **bottom of a running pond** (a pond the [pond pump](ponds/pond_pump.md) found, status *Pond*)
  with the plant or coral. It becomes a block of the world, a **cutting** that starts small. Outside a pond the plant is still
  refused (it grows only in the interior of a tank).
* **Where:** the bottom must be solid. Rooted plants want a plant substrate (gravel, sand, soil ...), epiphytes such as Java
  fern, Anubias and the Bucephalandra only stone, logs and similar hardscape; mosses and corals take any solid ground. A message
  says what is missing.
* **Water:** fresh-water plants grow only in a **fresh** pond (a salt pond refuses them with a message), corals only
  in a **salt water** pond (25 to 42 ppt; a fresh pond says it needs salt). See [salt water](saltwater/water.md).
* **Growing:** the cutting grows to its full look over about half the days the plant needs in a tank, and the spreading species
  (stem plants, carpets, Vallisneria, the crypts, polyps) put out young plants next to themselves, not where it is crowded. The
  pace is set by the pond: its **light** at the plant, the **water temperature**, the **water quality** and, for corals, salt and
  warmth. A frozen pond rests.
* **Breaking** a planted plant or coral gives the plant back (the dug-up item of its species).

![A planted aquarium plant on the bottom of a pond](images/pond_aquatic_plants.png)

![A coral planted in a salt water pond](images/pond_corals.png)

The plants of garden ponds themselves (lilies, reeds, cattails) are the [pond plants](plants/pond_plants.md), the overview of
the aquarium plants is [Plants](plants.md).

## Technology through pipes

With <Setting key="features.ponds.devices"/> the devices on the pump's pipes work for the pond (a device touching the pump or a pipe of its
lines): a **[multiblock filter](equipment/multiblock_filter.md)** (its cleaning and its pond heater and cooler segments; its
supply **and** its return must both belong to the pond, see the [pond pump](ponds/pond_pump.md)), **air pumps**, water sources at the end of a line
(reservoirs, other mods' tanks; water pumps push water in) that top the level up, the **water change controller** and a
**level sensor** right at the pump, which gives its redstone signal while the pond is below its target. See
[pipes](equipment/pipes.md) and the [water system](equipment/water_system.md).

The pump's sides have **roles** (plain line, to filter, from filter, water feature): so the multiblock filter can stand **away from
the pond** on pipes (see the [pond pump](ponds/pond_pump.md)). The [water features](ponds/water_features.md) (water spout, waterfall
stone, garden fountain) splash into the pond and add a little oxygen.

**Ponds are filtered by the multiblock filter.** An external filter is made for one tank: on a pond pump's lines it does
**nothing** (no cleaning, its heaters and coolers do not work). The pond's log says so once, the devices tab of the pond menu
and the overlays of the pump and of the filter say so too; a filter built that way before (Bettacraft 1.60) stays where it is.

* A multiblock filter in a pond cleans <Setting key="ponds.multiblockFilterFactor"/> times (3 by default) the water blocks of its media (a
  pond is stocked thinner than a tank and its surface and plants help): two ceramic chambers keep 144 water blocks clean, a
  full filter of 16 ceramic chambers 1152, enough for the biggest pond. One filter may also serve tanks: its cleaning and its
  pond heaters are shared by the water volumes.
* Its pump head shows the ponds it runs for (share, cleaning, heating) in its screen.

![The tropical pond's multiblock filter on its pump: inlet on the pump, chambers over the water, the outlet into the pond](images/pond_filter_screen.png)

## In this chapter

<SubPages icons={true} />
