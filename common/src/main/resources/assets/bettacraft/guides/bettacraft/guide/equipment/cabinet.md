---
navigation:
  title: Cabinet
  icon: bettacraft:cabinet
  parent: equipment.md
  position: 80
item_ids:
  - bettacraft:cabinet
---

# Aquarium cabinet

![Cabinets of different woods with aquariums](../images/cabinets.png)

The <ItemLink id="bettacraft:cabinet" /> is a stand for the aquarium, made of **any wood**: five planks of one kind
(also from other mods), three wooden slabs and a wooden chest. The cabinet takes the look of its planks.

* Cabinets next to each other that face the same way join into one long cabinet with a continuous top, and also to the
  back: a whole area under a big tank becomes one under-cabinet (see below).
* **Filter slot:** put an [external filter](filters.md) in. A cabinet directly under the aquarium then counts as an
  attached external filter; the hose runs up the wall of its **outlet side** (see below; the back wall unless you
  choose another).
* **Two heater slots:** [heaters](heaters.md) or [coolers](coolers.md) in them heat or cool the aquarium above. The
  cabinets under one aquarium (its cabinet group, see below) hold **2 heaters or coolers per external filter** in them: one
  filter in the group gives two places, three filters six, no filter none. The places belong to the whole group: the two of
  one filter can also sit in a cabinet without a filter. A heater slot the group has no place for is **greyed out** (its
  tooltip says how many places are used). Take a filter out and the group holds more heaters than places: the surplus goes
  into the **storage** of its cabinet (when that is full, it drops out in front of it). A filter that still carries heaters
  from an older world hands them to the cabinet when it goes in (as far as there are free places).
* **Air pump slot:** an [air pump](air_pump.md) in the cabinet drives the air stones and sponge filters of the
  aquarium above, like one beside it. Its own air hose goes up the wall of the outlet side and into the tank, with or
  without a filter in the cabinet; next to the filter hose when there is one. Every device draws only its own lines: a
  filter slot without a filter has no hose, an empty cabinet none at all.
* **Nine storage slots** for food and other things. Hoppers can use them, and the [feeder](feeder.md) on the aquarium
  takes food from the cabinets under it.
* Broken, the cabinet drops its contents like a chest and keeps its wood, its outlet side and its front.

## All cabinets under one tank

![The menu of six cabinets under one tank: the group strip with air pumps, sumps and heaters, the list with filters, outlet sides and storage](../images/cabinet_group_menu.png)

**Every cabinet directly under a tank belongs to one group**, whatever the shape: a straight row, an L, a ring with normal
blocks in between, cabinets facing different ways or of different woods. Cabinets under no tank stay on their own, and the
cabinets of two tanks are two groups even where they touch.

* **One menu for all of them:** right-click any cabinet of the group and the menu lists **every cabinet** of it, one row each
  (scroll with the mouse wheel or the bar when there are more than three): its number, its **filter slot**, the **outlet side**
  of that filter and its **nine storage slots**. You can put several filters in through this one menu. Shift-click puts
  items onto the stacks of the group first, then into the first free slot of any cabinet; a filter goes into the first
  free filter slot.
* **The group strip** above the list holds the **air pumps**, **sumps** and **heaters / coolers** of all cabinets of the
  group, five cabinets at a time (the arrows show the next ones; hover a slot to see whose cabinet it is). The first line has
  the air pump slots, then the sump slots (the small button next to a sump opens its chambers), the second line two heater
  slots per cabinet (greyed out where the group has no free place: 2 per external filter). Shift-click puts an air pump,
  heater, cooler or sump into the first free slot of the group, those shown first.
* **The selected cabinet:** the line at the top shows the **power** of the filter of the cabinet you clicked (its row is
  highlighted), its Create shaft and, at the top right, its front. Click the number of another row to show that cabinet
  there.
* Every cabinet still keeps its own slots: broken, a cabinet drops only its own content (the menu closes), the others keep
  theirs. Older worlds keep everything where it was.
* Next to the selected cabinet the menu shows how many filters of the group have an [intake sponge](intake_sponge.md) (for example
  **2/3**). Right-click **any** cabinet of the group with an intake sponge and it goes on the next filter without one (the
  clicked cabinet's own first); a heater or cooler on a cabinet goes into a free heater slot of the group (the clicked
  cabinet's own first). Without a free place it is refused with a message, and the menu opens.
* The overlay (Jade, WTHIT, The One Probe) shows the whole group on every cabinet: filters, heaters, the heater places
  (used / 2 per filter), storage and intake sponges.

## Under the whole tank

![A 10 x 5 tank on a full area of cabinets from the front and the back, and a ring of cabinets around stone](../images/cabinet_area.png)

Cabinets join **to the back** as well, so even a 10 x 5 tank stands on one continuous under-cabinet:

* The **front row** shows the fronts (drawers at the ends, doors between them), the sides of the outer cabinets the plain
  side panels. Every cabinet with another one **in front of it** (the back rows and the inside of the area) is a plain
  carcass: no doors, the counter top and the sides run through.
* You may also build the whole area of cabinets (a 4 x 4 with the four inside ones) or only a **ring** of cabinets with
  **normal blocks in the middle** (cheaper): from outside it still looks like one piece.
* A cabinet placed against the side, back or front of another one takes **its facing**, so you can build the area from
  any side. Placed on the ground it faces you as before.
* The setting <Setting key="features.equipment.cabinetArea"/> switches this off: cabinets then join only left and right and every one
  shows its front.

**A bigger energy store.** With power costs on (see [Power](power.md)) every cabinet block under a tank adds 20,000 FE to the
tank's one energy store (<Setting key="power.storePerCabinet"/>), and so does every cabinet joined to them that stands under no other
tank (a joined cabinet between two tanks belongs to the nearer one). The [crank](crank.md) at any of these cabinets
charges that store. Springs that cabinets of older worlds had wound go into the store. The setting
<Setting key="features.power.cabinetSharedSpring"/> lets only the cabinets right under the tank count.

## Fronts

![Rows of cabinets from one to twelve blocks with their fronts](../images/cabinet_fronts.png)

A row of cabinets side by side (facing the same way) shows **one front** instead of two narrow doors on every block:

* **1 block:** the two doors as always. **2 blocks:** one double door.
* **3 and more:** a block of **drawers at both ends** and **double doors** over two blocks between them. An odd row gets a
  **single door** with its handle at the side in the middle (in rows of 5, 9, 13 ... with a drawer block on each side of
  it, so the row stays symmetric).
* The fronts follow the row by themselves when you place, break or turn a cabinet, for rows up to 32 blocks (longer rows
  get double doors all along). Two rows meeting at a corner keep their own fronts.

![The cabinet menu with the buttons Front and joints](../images/cabinet_front_menu.png)

The cabinet menu shows the **energy** stored in the store of the tank the cabinet's filter feeds (with a bar): the filter keeps no energy of its own, what flows into it goes into that store,
and all the devices of the tank draw from it (see [Power](power.md)).

The button **"Front: Auto"** at the top right of the cabinet menu fixes the front of the selected cabinet: **Auto** (from the
row, the default), **double door, left leaf**, **double door, right leaf**, **single door**, **drawers** or **two doors
(old)**. Click for the next, sneak + click for the previous one. The small button next to it switches the thin **dark
joints** between the doors and drawers (on by default; off: planks only). Broken and placed again, the cabinet keeps both
(its item shows them). Cabinets of older worlds become Auto with joints. The setting <Setting key="features.equipment.cabinetFronts"/>
switches the fronts off: every cabinet then shows its two doors like before and the buttons are hidden (the settings are
kept).

## Outlet side

![The four outlet sides: back, left, right and front](../images/cabinet_outlets.png)

The button **"Outlet: back"** in the row of a cabinet chooses the tank wall the hose of **that cabinet's filter** goes up,
seen from the cabinet door: **back** (the default), **left**, **right** or **front** (unusual, but possible). Every filter
has its own side, also several filters under one big tank: set each one in its row. The button is greyed out in a cabinet
without a filter and without an air pump (it keeps the side for one put in later). Click for the next side, sneak + click
for the previous one.

* Hose, outlet, water jet and bubbles move to that wall (and the air hose of an air pump in the cabinet with them).
* The **current** comes from there: floating plants drift away from the outlet, and in front of it the water moves
  faster than in the rest of the tank (up to almost twice the tank's flow, fading over eight blocks).
  [Seahorses](../saltwater/seahorses.md) there are stressed by the flow sooner, so put the outlet on the other side of
  their hitching posts; corals in front of it get more flow (good for acropora, too much for mushroom corals).
* Broken and placed again, the cabinet keeps the side (its item shows it). Cabinets of older worlds stay on the back
  wall. The setting <Setting key="features.equipment.cabinetOutletSide"/> switches the button off (every cabinet then uses the back wall and the
  flow is even again).

## Create shaft

With **Create** a cabinet takes a turning shaft that powers the aquarium above it, like a
[drive adapter](drive_adapter.md): the button with the shaft icon left of the filter slot chooses the side (**none**,
back, left, right, front or bottom; click for the next one, sneak + click for the previous one), a brass flange marks it.
A shaft, cogwheel or gearbox there charges the tank's energy store and costs stress in Create's network. The cabinet keeps the side on its item. Servers can switch it off
(<Setting key="features.compat.create.cabinetDrive"/>) or allow only some sides (<Setting key="createDrive.cabinetSides"/>).

## Stone cabinets

![Cabinets of different stones with aquariums](../images/cabinets_stone.png)

A cabinet can also be made of **stone**: five blocks of one stone, three **slabs of the same stone** and a wooden chest
(stone bricks with stone brick slabs, sandstone with sandstone slabs ...). Every stone with its own slabs works: stone,
cobblestone, granite, diorite, andesite, deepslate, tuff, blackstone, sandstone, bricks, nether bricks, quartz, terracotta
with slabs and the stones of other mods. Metal and copper blocks, glass, purpur, end stone, prismarine, concrete and mud
bricks do not.

<Recipe id="bettacraft:stone_cabinet" />

* The stone cabinet looks like its stone and can do the same as a wooden one (filter, heaters, storage, joined counters).
* It is mined like its stone: with a **pickaxe** (by hand it drops nothing but its contents), as hard and as blast
  resistant as the stone.
* Modpacks can add stones and rule some out<Tech> (the item tags `#bettacraft:cabinet_stones` and
  `#bettacraft:cabinet_excluded`)</Tech>. The setting <Setting key="features.equipment.stoneCabinets"/> switches the stone recipe off.

## Obtaining

Crafting:

<RecipesFor id="bettacraft:cabinet" />
