---
navigation:
  title: Water features
  icon: bettacraft:water_spout
  parent: ponds.md
  position: 3
feature: ponds.waterFeatures
item_ids:
  - bettacraft:water_spout
  - bettacraft:waterfall_stone
  - bettacraft:garden_fountain
---

# Water features

<Row>
  <ItemImage id="bettacraft:water_spout" scale="2" />
  <ItemImage id="bettacraft:waterfall_stone" scale="2" />
  <ItemImage id="bettacraft:garden_fountain" scale="2" />
</Row>

| Block | What it does |
|---|---|
| <ItemLink id="bettacraft:water_spout" /> | an arc of water from the pond wall into the pond |
| <ItemLink id="bettacraft:waterfall_stone" /> | water runs over its front edge; as steps a cascade |
| <ItemLink id="bettacraft:garden_fountain" /> | stands in the pond and sprays upwards |

Three decorations for a [pond](../ponds.md) that also do something: the splashing water brings the pond a little **oxygen**.
They are fed with water through pipes, from a side of the [pond pump](pond_pump.md) or from the outlet of the pond's
[multiblock filter](../equipment/multiblock_filter.md).

![A pond with a water spout, a cascade and a garden fountain, seen from above](../images/pond_water_features.png)

## Placing

* **Water spout:** set it on the wall at the edge of the pond; it faces out of the wall you click. Join a pipe to its **back,
  top or bottom**. Its arc lands one to two blocks in front of it, in the pond, at most six blocks below it.
  ![A water spout on the pond wall](../images/water_spout.png)
* **Waterfall stone:** join a pipe to its **back or bottom**. Water runs over its front edge. Set further stones as **steps**,
  each one block lower and one block further out (the next one may be up to four blocks lower in the column in front of the
  one above): a cascade. The water of the last stone must reach the pond, at most six blocks below it. A stone that another one feeds from behind and above
  gets a **notch** in its back rim by itself, so the water of the upper stone falls through it into its channel (it closes again
  when the upper stone goes or a block stands on the lower one).
  ![A cascade of three waterfall stones](../images/waterfall_cascade.png)
  ![The notch of a cascade's lower stone](../images/waterfall_notch.png)
* **Garden fountain:** set it into the pond water (it is waterlogged); in a deep pond on a pillar of stone. Feed it with a
  pipe **from below or from the side**. Its jet rises above the surface and falls back in four arcs.
  ![A garden fountain in the pond](../images/garden_fountain.png)

## Disguising

A water spout or waterfall stone can take the look of a block: **right-click it with a full, opaque block** (any stone, planks,
bricks, logs, also of other mods). One block is used up (not in creative); its shape stays, drawn with that block's textures.
Another block swaps it and gives the old one back; the **pipe wrench** or a **sneak-click with an empty hand** takes it off,
and breaking the feature drops it. Glass, leaves, slabs, blocks with a block entity and Bettacraft's own blocks are refused
(they are placed as usual; sneak to place a block against a feature). Switch: <Setting key="features.ponds.waterFeatureDisguise"/>.

![A cascade in andesite, deepslate bricks and oak planks next to the plain one, and a disguised spout](../images/water_features_disguised.png)

## Feeding

* **A pump side with the role "water feature":** set one side of the pond pump to this role (see the [pond pump](pond_pump.md)).
  The pipes at that side carry the water to every water feature on them. They **share the rate of the pipe**, each with at most
  <Setting key="ponds.waterFeatureFlow"/> mB/t (40 by default).
* **The outlet of a multiblock filter:** a water feature on the outlet's line is fed by the filter and runs on the filter's
  flow. The returning water falls through the feature into the pond.

## Effect and power

Each running feature adds <Setting key="ponds.waterFeatureOxygen"/> (5 by default) times its **weight** times its share of the full flow
(flow / 40 mB/t, at most 1) to the pond's oxygen:

| Feature | Weight |
|---|---|
| water spout | 1 |
| garden fountain | 1.5 |
| cascade | 1 for the first stone, +0.5 for every further stone (at most 3) |

With power costs (<Setting key="power.costs"/> `EASY` or `HARD`) the pond pump takes <Setting key="ponds.waterFeatureFe"/> (4 by default) FE/t for every
feature it feeds (the pump has an FE store for it). Features fed by a filter cost nothing extra.

## States

The overlays (Jade, WTHIT, The One Probe) and the devices tab of the pond menu show what a feature does:

* **Runs:** its flow in mB/t and where the water comes from (the pond pump or a multiblock filter).
* **Dry:** no pump or filter feeds it.
* **No water:** the pond is too low, or the filter does not pump.
* **The pump lacks FE:** with power costs the pump has too little energy.
* **Its water does not fall into the pond:** the arc or the last step lands somewhere else.
* **Switched off:** <Setting key="features.ponds.waterFeatures"/> is off.

With `features.ponds.waterFeatures = false` they are gone from the recipes and placed ones stand dry.

## Obtaining

Crafting:

<RecipesFor id="bettacraft:water_spout" />
<RecipesFor id="bettacraft:waterfall_stone" />
<RecipesFor id="bettacraft:garden_fountain" />
