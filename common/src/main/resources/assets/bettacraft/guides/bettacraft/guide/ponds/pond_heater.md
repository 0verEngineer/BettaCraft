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

| Device | Capacity |
|---|---|
| <ItemLink id="bettacraft:pond_heater" /> | heats up to 256 water blocks |
| <ItemLink id="bettacraft:pond_cooler" /> | cools up to 256 water blocks |

Four large heaters (or coolers) in one, for [ponds](../ponds.md). They are too big for a tank and for the external filter:
they go only into the **six heater slots of a [multiblock filter](../equipment/multiblock_filter.md)** (right-click a part of
the filter with one, or the **Heaters...** button of the filter's screen). The slots also take the small, medium and large
[heaters](../equipment/heaters.md) and [coolers](../equipment/coolers.md), in any mix.

![The six heater slots of a multiblock filter with a pond heater](../images/pond_filter_heaters.png)

* **A pond:** the multiblock filter must touch the [pond pump](pond_pump.md) or a pipe of its lines (any part of it). Its
  heaters then heat the pond to its target temperature (the -/+ buttons in the water tab of the pond menu), its coolers cool
  it. With too little capacity the water only gets the matching part of the way, like in a tank: four pond heaters keep the
  biggest pond (1024 water blocks) at 26 °C even at 0 °C air; three get it to about 19.5 °C.
* **Shared:** the slots work for every pond and every tank the filter runs for, shared by their water volume, and only while
  its pump runs (no redstone signal, power above 0 %, and with power costs its FE).
* **Power:** with power costs (`power.costs` `EASY` or `HARD`) a pond's heaters take their FE from the filter's own store
  (`power.heaterFePerBlock` per heated water block, a third of it at `EASY`); a tank's share is paid by the tank's store like
  any heater. Without enough FE the filter's screen and the overlays say so and the pond heaters stand still.

| Pond | Heaters (target 26 °C, air 0 °C) |
|---|---|
| up to 256 water blocks | 1 pond heater |
| up to 512 water blocks | 2 pond heaters |
| up to 1024 water blocks | 4 pond heaters |

With `features.ponds.pondHeaters = false` they are gone from the recipes and do nothing in the slots; the other heaters and
coolers still work there.

## Obtaining

Crafting:

<RecipesFor id="bettacraft:pond_heater" />
<RecipesFor id="bettacraft:pond_cooler" />
