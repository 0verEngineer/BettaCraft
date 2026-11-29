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
| **Open water** | the water reaches a biome of the sea, a river or a beach (`#bettacraft:open_waters`): no pond, the care rests. Wall it off and it is a pond again; its values are kept. |
| **Too big** | more than `ponds.maxWaterBlocks` water blocks (1024 by default): the care rests until it is smaller |
| **No water** | the pump touches no water |
| **Secondary** | another pond pump at the same water controls it (the lowest one); this pump does nothing |

![Open water (the pond reaches a river) and a pond too big for the pump: the care rests in both](images/pond_open.png)

## The water of a pond

* **Temperature** follows the air: the biome, the time of day and, with Serene Seasons, the season. Much water changes its
  temperature slowly (`ponds.temperatureTauDays`). Tropical fish such as bettas need a **heater** in a cold pond: external
  filters with heaters on the pump's pipes heat the pond to its target temperature.
* **Rain and sun:** rain on the open surface tops the **level** up and dilutes salt, waste and nitrate; sun and warmth let it
  evaporate (what is dissolved stays behind). The level is a share of the dug water; no water blocks are added or removed.
  Below `ponds.lowLevelBelow` % the water is bad for the animals.
* **Frost:** below 0 °C the open surface **freezes over** (real ice on the water); under the ice the water stays liquid, but
  no oxygen comes in. A heated pond thaws again.
* **Water quality and nitrate:** the animals foul the water; the pump itself, external filters, the open surface and the
  **plants** clean it. A water change controller on the pump's lines changes water at its interval.
* **Oxygen:** from the open surface, air pumps and filters; warm water and many animals use more. Plants make oxygen in the sun.
* **Salt:** right-click the pump with **sea salt** (sneaking: the whole stack) or a salt water bottle for a salt water pond.
  Rain dilutes it, evaporation concentrates it. Fresh water fish get a salt shock in it, sea fish need it.

With `features.ponds.nature = false` there is no weather: every pond keeps `ponds.mildTemperature` and its level.

![Two winter ponds: the one without a heater froze over, the heated one stays open](images/pond_winter.png)

![A tropical pond heated by a heater filter on the pipes: bettas, danios and guppies between aquarium plants and a lotus](images/pond_tropical.png)

![A salt water pond: garibaldi and clownfish between corals](images/pond_salt.png)

## Animals

Bettas, tankmates, dwarf clawed frogs, axolotls and the fish of Minecraft and other mods in the pond's water are its
inhabitants. They stay in the world (they do not despawn) and have their needs as in a tank: food, temperature, water,
oxygen, salt and space (`ponds.blocksPerFish` water blocks per adult fish). Animals that belong to a tank stay the tank's.

* **Feeding:** throw food into the water: the fish that eat it take it, the hungriest first. A tank feeder on a block right
  above the open water feeds the pond at its feeding times.
* **Breeding** (`features.ponds.breeding`): a fit pair at its breeding temperature gets ready over the days (faster among
  plants) and the young hatch right away among the plants; the genetics are those of the tank breeding.
* The intake of the pump sucks in fry now and then; an **intake sponge** (right-click the pump with it) protects them.

## Technology through pipes

With `features.ponds.devices` the devices on the pump's pipes work for the pond (a device touching the pump or a pipe of its
lines): **external filters** (cleaning, heaters, coolers, intake sponge), **air pumps**, water sources at the end of a line
(reservoirs, other mods' tanks; water pumps push water in) that top the level up, the **water change controller** and a
**level sensor** right at the pump, which gives its redstone signal while the pond is below its target. See
[pipes](equipment/pipes.md) and the [water system](equipment/water_system.md).

## In this chapter

<SubPages icons={true} />
