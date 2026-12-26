---
navigation:
  title: Pond heater and cooler
  icon: bettacraft:pond_heater
  parent: ponds.md
  position: 2
feature: ponds.pondHeaters
item_ids:
  - bettacraft:pond_heater
  - bettacraft:pond_cooler
---

# Pond heater and pond cooler

<Row>
  <ItemImage id="bettacraft:pond_heater" scale="2" />
  <ItemImage id="bettacraft:pond_cooler" scale="2" />
</Row>

| Block | Capacity |
|---|---|
| <ItemLink id="bettacraft:pond_heater" /> | heats up to 256 water blocks |
| <ItemLink id="bettacraft:pond_cooler" /> | cools up to 256 water blocks |

Four large heaters (or coolers) in one block, for [ponds](../ponds.md). They are **segments of a
[multiblock filter](../equipment/multiblock_filter.md)**: place them against the filter like a chamber (touching a chamber, the
pump head or another segment), wherever there is room: on top of the chambers, beside them, stacked.

![The tropical pond's multiblock filter with two pond heaters on its chambers](../images/pond_filter_segments.png)

* **At most six:** a filter counts at most **six** pond heaters and coolers together, mixed as you like (the six nearest to the
  pump head). A seventh does nothing: the filter's screen and the overlays say so in red.
* **A pond:** the multiblock filter must work for the pond: right at it (on the [pond pump](pond_pump.md), or inlet and outlet
  in the pond water), or with its supply **and** its return on the pump's "to filter" and "from filter" sides (see
  [A filter away from the pond](pond_pump.md)). Its pond heaters then heat the pond to its target temperature (the -/+ buttons in the water tab of the pond menu), its pond coolers
  cool it. With too little capacity the water only gets the matching part of the way, like in a tank: four pond heaters keep
  the biggest pond (1024 water blocks) at 26 °C even at 0 °C air; three get it to about 19.5 °C.
* **Only these:** the small, medium and large [heaters](../equipment/heaters.md) and [coolers](../equipment/coolers.md) do
  nothing for a pond (neither in an external filter on the pump's lines nor anywhere else).
* **Shared:** the segments work for every pond and every tank the filter runs for, shared by their water volume, and only
  while its pump runs (no redstone signal, power above 0 %, and with power costs its FE).
* **Power:** with power costs (<Setting key="power.costs"/> `EASY` or `HARD`) a pond's share takes its FE from the pump head's store
  (<Setting key="power.heaterFePerBlock"/> per heated water block, a third of it at `EASY`); a tank's share is paid by the tank's store like
  any heater. Without enough FE the filter's screen and the overlays say so and the pond heaters stand still.
* **Breaking:** a broken segment stops counting at once; so do all of them when the filter breaks (no pump head, a missing
  inlet or outlet). A segment drops itself.

![A filter with seven segments: the screen says that the seventh is not counted](../images/pond_filter_seven.png)

| Pond | Pond heaters (target 26 °C, air 0 °C) |
|---|---|
| up to 256 water blocks | 1 |
| up to 512 water blocks | 2 |
| up to 1024 water blocks | 4 |

With `features.ponds.pondHeaters = false` they are gone from the recipes and placed ones do nothing.

## Obtaining

Crafting:

<RecipesFor id="bettacraft:pond_heater" />
<RecipesFor id="bettacraft:pond_cooler" />
