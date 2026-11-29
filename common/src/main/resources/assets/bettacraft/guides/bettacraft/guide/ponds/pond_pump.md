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

* **Right-click:** the pond's state in the chat: its status, water blocks, depth and animals, the water values (temperature,
  quality, nitrate, oxygen, salt, level) and the devices on its lines.
* **Sea salt / salt water bottle:** salts the pond (sneak with sea salt: the whole stack).
* **Intake sponge:** fitted once, the pump no longer sucks in fry.
* **Pipes** join it on every side. Water that comes down a pipe (a water pump, another mod's pump) tops the pond's level up;
  the pump also draws water from reservoirs and other mods' tanks at the ends of its lines while the level is low. The devices
  touching its pipes work for the pond (see [ponds](../ponds.md)).
* A **level sensor** right next to the pump measures the pond's level and gives its redstone signal below its target.
* Only one pump runs a pond: a second one at the same water says which pump controls it.

The pump itself keeps `ponds.pumpFilterBlocks` water blocks clean (16 by default); for a bigger or busier pond add external
filters on a pipe.

With `features.ponds.enabled = false` the pump does nothing.

## Obtaining

Crafting:

<RecipesFor id="bettacraft:pond_pump" />
