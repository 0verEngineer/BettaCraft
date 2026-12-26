---
navigation:
  title: Culture jars on a block
  icon: bettacraft:infusoria_culture
  parent: food/live_food.md
  position: 45
item_ids:
  - bettacraft:culture_jars
feature: liveFood.cultureJars
---

# Culture jars on a block

![Culture jars on a shelf: one to four per block, fresh ones next to ripe ones, and a hopper under ripe jars](../images/culture_jars.png)

Every culture in a jar or bottle can be set down instead of being carried around: the
<ItemLink id="bettacraft:infusoria_culture" />, the <ItemLink id="bettacraft:artemia_culture" />, the
<ItemLink id="bettacraft:rotifer_culture" />, the <ItemLink id="bettacraft:phytoplankton_culture" />, the
<ItemLink id="bettacraft:green_water_culture" />, the <ItemLink id="bettacraft:cricket_culture" /> and the
<ItemLink id="bettacraft:fruit_fly_culture" />.

* **Put it down:** sneak and right-click the top of a block with the culture. Up to **four jars** fit on one block, like
  candles, and the kinds may be mixed. Without sneaking the right-click does what it always did.
* **Ripening:** a jar on a block ripens just like in the inventory: after <Setting key="food.cultureDays"/> from when it was started. The
  cultures that need light (artemia, phytoplankton, green water) need **light 9 or more at the block** to finish. A jar that
  was already started keeps its time.
* **Ripe jars look different:** the water turns cloudy and full (infusoria, rotifers, artemia), deep green (phytoplankton,
  green water), or the jar teems with insects (crickets, fruit flies).
* **Taking it out:** right-click the jar you want (with an empty hand or anything but a culture while not sneaking). A ripe
  jar comes out as its food (for example a bottle of infusoria); an unripe one comes out as the culture and keeps ripening
  in your inventory. Breaking the block drops every jar the same way.
* **Hoppers:** a hopper under the block takes out the ripe jars only, as their food. The jars stand on a hopper's rim. A
  comparator reads three per ripe jar.

Jade, The One Probe and WTHIT show the time left for each jar on the block, and the tooltip of a started culture shows its
time left too. The switch is <Setting key="features.liveFood.cultureJars"/>: off, no jar can be set down; jars already on a block rest
(their time stands still) and can still be taken out.
