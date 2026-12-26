---
navigation:
  title: Filters
  icon: bettacraft:internal_filter
  parent: equipment.md
  position: 30
item_ids:
  - bettacraft:internal_filter
  - bettacraft:external_filter
---

# Filters

Filters bring movement into the aquarium: a water jet, bubbles and a quiet bubbling sound (can be turned off in the
client config, <Setting key="sound.filterSound"/>). The flow itself has no effect on the fish, but filters **keep the water clean**:
an external filter handles 32 water blocks, an internal filter under water 16 (see
[Water quality](../aquarium/water_quality.md)).

## Internal filter

<ItemImage id="bettacraft:internal_filter" scale="2" />

Place the <ItemLink id="bettacraft:internal_filter" /> in the [interior](../interior.md): it becomes a filter tower
(2x2x8 blocks at scale 16) whose outlet faces you. The aquarium shows a water jet at its outlet.

## External filter

![An external filter next to an aquarium](../images/external_filter.png)

The <ItemLink id="bettacraft:external_filter" /> stands **next to the aquarium** and points at it: placed against a
tank block it turns towards it, at any height of any side wall. A hose runs over the glass rim and a jet pours into the
water (under water it is a short current).

* It has **two slots** for [heaters](heaters.md) or [coolers](coolers.md) of any size. Open it with a right-click or
  right-click it with a heater. While the filter is attached, its heaters heat and its coolers cool the aquarium.
* Its menu (bigger since 1.55.0) shows the **energy** stored in the store of its tank (with a bar); the filter keeps none of its own.
* Broken, it keeps its heaters in the item (the tooltip lists them).
* It can also go into an [aquarium cabinet](cabinet.md) under the aquarium.
* It may also stand **one or two blocks lower** than the tank, beside the cabinet or without one (see below).
* It is the small variant: a [multiblock external filter](multiblock_filter.md) of any size, with filter media and
  pipes, cleans much more.

The tank menu shows "Filters: 1 outside (heaters: 2), 1 inside".

### Below the tank

![External filters one and two blocks below their tanks, and the chosen tank outlined](../images/filter_below.png)

Next to a tank the filter connects by itself. **One or two blocks lower** (beside the cabinet, or on the ground next to a
stand) it does not guess, because several tanks side by side would make a guess wrong: the overlay says "Not attached to a
tank" and so does a message when you place it.

![The choice of the tank](../images/filter_choice.png)

**Sneak + right-click the filter with an empty hand**: a list shows every tank in reach with its name, position, side and
how far below it the filter stands. The tank under the mouse is **outlined** in the world (cyan, the wall block the hose
goes up in yellow). Click one: the filter turns to it, and the hose runs the longer way up the cabinet and the glass. The
same click also lets a filter between two tanks change its tank. Filters of older worlds right at their tank stay
connected. The setting <Setting key="features.equipment.filterBelowTank"/> allows only filters beside a tank again (a chosen tank below is
kept for later).

## More internal filters, fry and the power regulator

* The [sponge filter](sponge_filter.md) (air-driven, gentle for fry) and the [corner filter](corner_filter.md) are
  further internal filters.
* Filters with a motor (internal, corner, external and cabinet filter) **suck in young animals** (fry, young shrimp, tadpoles) unless an
  [intake sponge](intake_sponge.md) is fitted.
* Every filter has a [power regulator](regulator.md) (0 to 100 %): less power cleans less, needs less energy and is
  quieter. Filter outlets also bring a little **oxygen** into the water (see [Oxygen](../aquarium/oxygen.md)).

## Obtaining

Crafting:

<RecipesFor id="bettacraft:internal_filter" />
<RecipesFor id="bettacraft:external_filter" />
