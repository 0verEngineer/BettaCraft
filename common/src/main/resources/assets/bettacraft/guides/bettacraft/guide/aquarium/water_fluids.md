---
navigation:
  title: Water as a fluid
  icon: bettacraft:ro_water_bucket
  parent: aquarium.md
  position: 38
item_ids:
  - bettacraft:water_canister
  - bettacraft:placed_water_canister
---

# Water as a fluid

Minecraft has one water. Bettacraft adds two fluids of its own, so that the tanks and storage of other mods (AE2,
Refined Storage, Mekanism, Create ...) keep them apart from water:

| Fluid | Values | Bucket |
|---|---|---|
| reverse osmosis water<Tech> (`bettacraft:ro_water`)</Tech> | TDS 0, pH 6.8, nothing dissolved | <ItemLink id="bettacraft:ro_water_bucket" /> |
| sea water<Tech> (`bettacraft:sea_water`)</Tech> | 35 ppt salt, the calcium of the sea, pH 8.2 | <ItemLink id="bettacraft:sea_water_bucket" /> |

* **Poured into the world** both are plain water (there is only one water block).
* **Into an aquarium** (bucket, pipe, [water pump](../equipment/pipes.md), the [water change controller](../equipment/water_change.md)
  or another mod's pipe) they become **water with their values**: they mix into the aquarium by volume like every
  water change (salt, calcium, TDS and pH; see [water chemistry](water_chemistry.md)). So the animals of other mods
  that live in water stay happy too.
* The [pipes](../equipment/pipes.md) and the reservoir carry them like water; water that leaves an aquarium is plain
  water with the aquarium's values.
* Buckets of sea water from earlier versions stay valid (same item); other mods now see our sea water fluid in them<Tech> (`bettacraft:sea_water`)</Tech>.
* RO water comes from the [reverse osmosis unit](../equipment/reverse_osmosis.md), sea water from the ocean or from water
  and [sea salt](../saltwater/water.md).
* The [reverse osmosis unit](../equipment/reverse_osmosis.md) also takes sea water: the membrane holds the salt back.

## Water canister

<ItemImage id="bettacraft:water_canister" scale="2" />

The **water canister** (stainless steel and plastic; dried kelp blocks while no mod has plastic) holds **two buckets** of water.
Right-click water to fill a bucket's worth: **plain water** everywhere, also in a swamp and at sea; **sneak** there for swamp
water or salt water, as with a bottle or a bucket. One kind of water at a time; the bar under it shows how full it is.
Right-click a tank to pour a bucket's worth in, a block to place it as water, a reverse osmosis unit to feed it
(setting <Setting key="features.liveFood.plainWater"/>).

![The water canister in its tooltip](../images/water_canister_item.png)

### Bottles from the canister

* **Crafting grid:** the canister with up to **eight empty bottles** fills them, 250 mB each, as far as its water goes; the
  canister stays in the grid with less water. The canister with **bottles of water** (its kind, or any kind when it is empty)
  takes their water if all of them fit; the empty bottles stay in the grid.
* **Set down:** sneak and right-click a block to set the canister down. Right-click it with an empty bottle for a bottle of its
  water, with a bottle of water to pour it in; an empty bucket takes a bucket's worth (plain or salt water; swamp water only goes
  into bottles), a water or sea water bucket goes in. Right-click with an empty hand shows what it holds, sneaking picks it up;
  broken, it drops with its water.
* **The [hired aquarist](../getting_started/hired_aquarist.md)** fills the bottles of his food making (cultures, salt water for the
  hatchery) from canisters in his chests and from canisters set down near his workplace before he walks to the water; without
  water near him he takes their water for tanks in whole bottles, the water that matches: plain or swamp water for a top-up or a
  fresh tank, salt water for the water change of a sea water tank.

The bottle always gets the canister's water: plain water, swamp water or salt water, never mixed
(setting <Setting key="features.liveFood.canisterBottles"/>). JEI, REI and EMI show all six ways on their page **Water Canister and
Bottles**.

![A water canister set down](../images/canister_placed.png)

![A canister fills three bottles in the crafting grid](../images/canister_crafting.png)

## Obtaining

Crafting:

<RecipesFor id="bettacraft:water_canister" />
