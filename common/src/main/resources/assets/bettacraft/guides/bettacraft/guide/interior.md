---
navigation:
  title: Interior and decoration
  icon: bettacraft:decor_castle
  position: 100
feature: interior.enabled
---

# Interior and decoration

Every aquarium has a room of its own: its **interior**. Step inside, build whatever you like with any blocks, and the
aquarium shows it as a **miniature** behind the glass.

![Inside an aquarium: a castle on a gravel and sand floor](images/interior.png)

## Entering and leaving

* **Enter:** **sneak + right-click** the aquarium with an empty hand, or use the *Interior* button in the tank menu.
  The first time the room has to be prepared ("Preparing the tank interior... 40 %"), that takes a moment.
* **Leave:** **sneak and look steeply up** (at the ceiling) for **3 seconds**, or use `/bettacraft interior leave`. You
  return to where you stood. Sneaking alone does not count, so you can sneak to set substrate without being thrown out;
  placing or breaking a block starts the 3 seconds over. A small hint at the bottom left of the screen reminds you
  ("Sneak + look up: leave") and fills a bar while you hold it; the client config <Setting key="hud.interiorLeaveHint"/> turns the
  hint off (the bar still shows).
* If you log out inside, you stay inside. Several players can be in the same interior at the same time; each sees what
  the others build, and the miniature outside follows.
* While anyone is inside, the aquarium **cannot be broken**: not by hand (any of its blocks), not by explosions, and
  pistons cannot move tank blocks anyway. The message names who is inside.
* The aquarium's **care goes on while you are inside**, also when nobody else is near it: water values, feeding,
  growth and breeding, the air of the air stones, and the Bettacraft devices next to it (feeders, filters, CO2, dosing
  pumps) keep running. Nothing else around the aquarium is kept running.

![The leave hint at the bottom left of the screen](images/interior_leave_hint.png)
* For a locked aquarium only the owner and operators may enter and build.

## Size

At the default **scale 16** one tank block becomes 16x16x16 interior blocks, so one interior block is one pixel of
the aquarium. A 2x1x1 aquarium has an interior of 32x16x16 blocks. Servers can choose scale 8 or 4 for new aquariums
(<Setting key="interior.defaultScale"/>); an aquarium keeps the scale it was built with. For an aquarium with a
[free shape](aquarium/shapes.md) the interior covers its bounding box; the parts outside the shape are walled off.

## Building

* Build with any block of the game and of other mods. Walls and floor of the room cannot be broken.
* The interior is **dry**, but water plants work there: seagrass, kelp, corals and sea pickles can be placed and do not
  break; corals do not die.
* **Lily pads**<Tech> (`#bettacraft:floating_plants`)</Tech> can be placed anywhere and float. Bettas build their bubble nest under
  them.
* Beds and respawn anchors cannot be used inside.
* **No tank inside a tank:** aquarium blocks (also the fish tanks of Better Fish Tanks<Tech>, block tag
  `#bettacraft:not_in_tank_interior`</Tech>) cannot be placed in here, neither by hand nor by machines; one set with a command
  or a building tool breaks at once and drops as an item.
* Bettas swim around solid decoration. Other animals swim through it.
* [Heaters](equipment/heaters.md) and [internal filters](equipment/filters.md) are placed in here.

## The miniature

The miniature is built in the background and updated block by block. Block entities like chests or signs are not
shown. Very large builds stop at a limit (<Setting key="interior.maxRenderedBlocks"/>); the tooltip of the interior button in the menu then says
"Render limit reached". The miniature and the water both end at the inner face of the glass (the glass counts as a quarter pixel thick, the width of the
edge lines): the substrate and the blocks built against the glass reach right up to the glass, flush with the water, with no strip
and no water in front of or under them; where they touch the glass you see them directly, not through the water. Snails and
shrimp on the glass and on the floor stay wholly in the water. Trees and leaves built in the
interior stand still in the miniature; only water plants sway.

## Disk space

Every interior lies in its own area of the interior dimension. When a tank is broken, grown, split, merged or turned, its
old interior is removed: after the next save of the world its chunks are deleted from the disk while the game runs (the space
inside the region files is used again), its region files at the next start, and its number goes to the next new tank. Empty
chunks of the interior (nothing but air) are not stored at all. The interiors of standing tanks, of tanks packed into an item
and of tanks travelling on a contraption are never touched; an old interior whose walls are still there is kept. Operators see
with `/bettacraft interior cleanup` how much the removed interiors take and start the clean-up at once with
`/bettacraft interior cleanup run`. Switch: <Setting key="features.interior.cleanup"/> (off: everything stays on the disk as before).

## In this chapter

<SubPages icons={true} />
