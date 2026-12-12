---
navigation:
  title: Heaters
  icon: bettacraft:heater_medium
  parent: equipment.md
  position: 10
item_ids:
  - bettacraft:heater_small
  - bettacraft:heater_medium
  - bettacraft:heater_large
---

# Heaters

<Row>
  <ItemImage id="bettacraft:heater_small" scale="2" />
  <ItemImage id="bettacraft:heater_medium" scale="2" />
  <ItemImage id="bettacraft:heater_large" scale="2" />
</Row>

| Heater | Heats up to |
|---|---|
| <ItemLink id="bettacraft:heater_small" /> | 16 water blocks |
| <ItemLink id="bettacraft:heater_medium" /> | 32 water blocks |
| <ItemLink id="bettacraft:heater_large" /> | 64 water blocks |

## Where heaters work

* **In the interior:** place the heater in the [interior](../interior.md) of the aquarium. It becomes a heater rod
  (6, 9 or 12 blocks high at scale 16) and shows up in the aquarium as a thin rod. It only heats while its lowest
  block is **under the water surface**; the tooltip of the interior button in the menu shows heaters that are dry.
* **In an external filter:** an [external filter](filters.md) has two heater slots for heaters of any size, for example
  two large ones. They count fully while the filter is attached to the aquarium.
* **In an aquarium cabinet:** every [cabinet](cabinet.md) under the aquarium has two heater slots of its own (in the group
  strip of the cabinet menu). The cabinets under one aquarium hold 2 heaters or coolers **per external filter** in them (no
  filter: none); the places of a filter can also be used in a cabinet without one.
* **Not for ponds:** heaters do nothing for a pond. A pond is heated by [pond heaters](../ponds/pond_heater.md) (256 water
  blocks each), segments of a [multiblock filter](multiblock_filter.md).

Several heaters add up. The tank menu says whether they are enough ("128 blocks for 36 water blocks") and sets the
target temperature (20 to 32 °C, default 27 °C). See [Temperature](../aquarium/temperature.md).

Breaking one block of a heater rod removes the whole rod and gives the heater back.

For hot places there are [coolers](coolers.md), which go into the same places. A server can make heaters and coolers
need [power](power.md).

## Obtaining

Crafting:

<RecipesFor id="bettacraft:heater_small" />
<RecipesFor id="bettacraft:heater_medium" />
<RecipesFor id="bettacraft:heater_large" />
