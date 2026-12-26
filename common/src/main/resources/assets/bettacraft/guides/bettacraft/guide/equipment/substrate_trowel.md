---
navigation:
  title: Substrate trowel
  icon: bettacraft:substrate_trowel
  parent: equipment/tools.md
  position: 31
item_ids:
  - bettacraft:substrate_trowel
feature: interior.substrateTrowel
---

# Substrate trowel

<ItemImage id="bettacraft:substrate_trowel" scale="2" />

Lays [substrate](../interior/substrate.md) on many floor blocks of a tank interior at once, instead of one sneak +
right-click per block.

![A tank floor laid with the trowel: gravel, sand and coarse dirt mixed by weight, the outline of the next 9x9](../images/substrate_trowel.png)

* **Right-click** the interior floor: the area of the trowel gets the linked blocks. **Hold** the button to keep painting.
* **Shift + mouse wheel** changes the area: **1x1**, **3x3**, **5x5**, **9x9** or **Fill** (every connected floor block
  that looks like the clicked one, inside the fill area of the server, <Setting key="interior.trowelFillArea"/>, 64x64 by default). An
  outline on the floor shows the area (orange when the trowel removes).
* **Right-click into the air** opens its menu.

## The menu

![The trowel's menu: three linked blocks with their weights](../images/substrate_trowel_menu.png)

* **Link** up to five blocks: drag a block from your inventory onto a slot, or shift-click it. The block is only
  linked: it stays in your inventory. Only blocks that can be substrate are taken.
* The **weight** under each slot ("-" / "+", shift: by 10) says how often the block comes; the percentage is its share of
  the floor. The pattern is fixed by the position: painting over the same floor again changes nothing.
* A click on a slot with an empty cursor unlinks it. The button on the left changes the area, like the mouse wheel.
* **Nothing linked:** the trowel removes the substrate in its area instead.

## Material

The blocks come from your **whole inventory** (the main inventory first, the hotbar last). **One block covers two floor
blocks** (<Setting key="interior.trowelFloorsPerBlock"/>): a 3x3 needs 4.5 blocks, so 5 are taken and half a block stays in the trowel
as **credit** of that block for the next click (the tooltip shows it). Floor blocks that already show their block are
skipped and cost nothing.

When the material runs out, the trowel sets the floor from the click outwards as far as it lasts and says how many of
how many it set. With several blocks linked, a block that ran out is replaced by the others.

Every floor block remembers what it cost. Replacing or removing it gives back exactly that: half a block for a trowel
floor (two of them make a block, a single half waits in the credit), a whole block for a floor of the single click,
nothing for a floor laid in creative mode or on a server where substrate is free (<Setting key="interior.substrateCostsBlock"/>). So the
trowel never makes blocks out of nothing.

Servers can switch the trowel off (<Setting key="features.interior.substrateTrowel"/>).

## Obtaining

Crafting:

<RecipesFor id="bettacraft:substrate_trowel" />
