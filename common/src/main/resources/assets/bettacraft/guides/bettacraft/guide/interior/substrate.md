---
navigation:
  title: Substrate
  icon: minecraft:gravel
  parent: interior.md
  position: 10
---

# Substrate

The floor of an interior consists of special floor blocks. Give each of them the look of another block:

* **Sneak + right-click** a floor block **with a block** in your hand: the floor block takes its texture (sand,
  gravel, moss, anything). Only the surface changes, no block is placed on top. Mix as you like, block by block.
* **Sneak + right-click** with an **empty hand** removes the substrate again.
* A normal right-click builds on the floor as usual.

Each covered floor block **costs one block**; you get it back when you replace or remove the substrate. Servers can make
substrate free (`interior.substrateCostsBlock = false`).

## Big floors: the substrate trowel

Block by block is slow in a big tank (a 5 x 3 tank has 3840 floor blocks). The [substrate trowel](../equipment/substrate_trowel.md)
lays substrate over a 3x3, 5x5 or 9x9 area or fills a whole floor of the same look with one click, mixes up to five
blocks by weight and takes them from your whole inventory: **one block covers two floor blocks**. Without linked blocks it
removes substrate over its area. Every floor block remembers what it cost: removing gives back exactly that (half a block
for a trowel floor, a whole block for one of the single click).

![A tank floor laid with the trowel: gravel, sand and coarse dirt mixed](../images/substrate_trowel.png)

The substrate also sets the [water chemistry](../aquarium/water_chemistry.md): [active soil](active_soil.md) keeps the
water soft and acidic, plain soil a little, limestone (calcite, dripstone) makes it hard.

Only full blocks with a normal model and without a block entity can be used (and the mod's own active soil). The block tag
`#bettacraft:substrate_blacklist` excludes more blocks.

In the aquarium the substrate shows as a thin layer at the bottom. The tooltip of the interior button in the menu counts the covered
floor blocks.
