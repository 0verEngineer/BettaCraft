---
navigation:
  title: Pond pump
  icon: bettacraft:pond_pump
  parent: ponds.md
  position: 1
feature: ponds.enabled
item_ids:
  - bettacraft:pond_pump
---

# Pond pump

<GameScene zoom="4" interactive={true}>
  <Block id="bettacraft:pond_pump" p:facing="south" />
</GameScene>

The <ItemLink id="bettacraft:pond_pump" /> turns water you dug into a [pond](../ponds.md). Place it at the **edge of the
water**, touching it. Its intake glows blue while it runs a pond.

* **Right-click:** the **pond menu** (below). Only the pump opens it; clicking the water, the plants or the animals of the pond
  does what it always does. A second pump at the same pond opens the menu of the pump that controls it.
* **Sneak + right-click:** the pond's state in the chat: its status, water blocks, depth and animals, the water values
  (temperature, quality, nitrate, oxygen, salt, level) and the devices on its lines.
* **Sea salt / salt water bottle:** salts the pond (sneak with sea salt: the whole stack).
* **Intake sponge:** fitted once, the pump no longer sucks in fry.
* **Pipes** join it on every side. Water that comes down a pipe (a water pump, another mod's pump) tops the pond's level up;
  the pump also draws water from reservoirs and other mods' tanks at the ends of its lines while the level is low. The devices
  touching its pipes work for the pond (see [ponds](../ponds.md)).
* A **level sensor** right next to the pump measures the pond's level and gives its redstone signal below its target.
* Only one pump runs a pond: a second one at the same water says which pump controls it.

## Sides with roles

Every side of the pump has a **role** for the pipes at it:

| Role | Meaning |
|---|---|
| **Off (plain line)** | as before: air pumps, water pumps, the water change controller and filters touching the pipes work for the pond |
| **To filter** | the supply to a multiblock filter's inlet |
| **From filter** | the return from a multiblock filter's outlet |
| **Water feature** | feeds the [water features](water_features.md) on its pipes |

Set a role with the **pipe wrench** (click a side; sneaking goes back) or with the six side buttons (N, E, S, W, up, down) in
the **devices tab** of the pond menu (click: next role, shift-click: the one before). A **pipe bundle** at the pump carries both
filter lanes (supply and return) at one side.

![The devices tab with the six side buttons](../images/pond_menu_sides.png)

**A filter away from the pond:** a [multiblock filter](../equipment/multiblock_filter.md) works for a pond when its supply
**and** its return both belong to the pond: the inlet and the outlet on the pump or in the pond water, a line to a "to filter"
or "from filter" side, or the return through a [water feature](water_features.md). A filter right at the pond (on the pump, or
inlet and outlet in the water at the bank) needs no roles. Otherwise the devices tab and the overlays say which of the two ways is
missing, and a filter line at a side of the wrong role.

![A multiblock filter away from the pond on pipes: supply and return to the pump's sides](../images/pond_filter_pipes.png)

**Old ponds** keep working: their roles are set from their lines, and the old rule (a filter touching the pump or its pipes)
stays until you set a role on a side.

The pump itself keeps <Setting key="ponds.pumpFilterBlocks"/> water blocks clean (16 by default); for a bigger or busier pond build a
[multiblock filter](../equipment/multiblock_filter.md) on the pump or its pipes (an external filter does nothing for a pond).

With `features.ponds.enabled = false` the pump does nothing.

## The pond menu

Six tabs, like the menu of a tank:

* **Overview:** the status (a pond, open water, too big, no water, a second pump) and why; size, depth, the surface and how much
  of it is under the open sky, the temperature of the water and the air, the level and how it changes (rain, evaporation), the
  animals and the stocking, the plants, the ground and the ice.
* **Water:** quality, nitrate, oxygen and its exchange, salt, temperature; with pond heaters on the lines their **target
  temperature** (the -/+ buttons, sneak: 2 °C steps), rain and the share the filters keep clean.
* **Animals:** every animal in the pond with its health and food and the [status marks](../aquarium/menu.md) behind its name
  (hungry, sick, carrying eggs, stressed); **take one out** into an empty bucket, fish bag (or net) or,
  for a big one such as a koi, a transport tub.
* **Breeding:** whether the water and the room allow young, the share of the young that survive (more with plants), each
  species' fit males and females, its breeding temperature and how ready it is, and the last young.
* **Devices:** the six side buttons (roles), the pump itself, every multiblock filter (its share of the pond, its cleaning, its pond heater and cooler
  segments), air pump, water pump, water change controller and level sensor on its lines, and what they give together; external
  filters on the lines in red (they do nothing for a pond); the water features with their state, flow and source.
* **Log:** what happened in the pond, the newest first.

![The overview of the pond menu](../images/pond_menu_overview.png)

![The devices tab: a multiblock filter and an air pump](../images/pond_menu_devices.png)

Jade, WTHIT and The One Probe show the pond's status and main values at the pump (sneaking: more).

## Obtaining

Crafting:

<RecipesFor id="bettacraft:pond_pump" />
