---
navigation:
  title: Tank divider
  icon: bettacraft:tank_divider
  parent: equipment/tools.md
  position: 32
item_ids:
  - bettacraft:tank_divider
feature: equipment.separateTanks
---

# Tank divider

<ItemImage id="bettacraft:tank_divider" scale="2" />

Puts two aquariums of the same glass right next to each other. Tank blocks of the same glass and style always join; the
divider separates an aquarium into two along a plane, or joins two separated ones again.

![A clear aquarium divided in the middle: gravel in one half, sand in the other, a glass wall between them](../images/tanks_side_by_side.png)

* **Right-click the glass near an edge** (the outer quarter of a face): the seam to the tank block behind that edge is
  meant. While you hold the divider the seam is **outlined**: **red** separates, **green** joins. A click in the middle of a
  face does nothing, and the divider never opens the tank menu.
* **Separating** cuts the whole plane of the aquarium at that seam, so it becomes two aquariums with a glass wall between
  them. The water is shared by volume; plants, substrate, decoration and devices stay where they are. Only an aquarium
  **without animals** can be separated: take out the fish, small animals, eggs and young first.
* **Joining** (the same click on a separated seam) makes one aquarium again, with everything of both (also animals), like a
  block placed between two aquariums. Both must be of the same glass and style.
* Blocks placed later at a separated plane **never join across it**: build both aquariums higher or longer along the wall
  and they stay two. Breaking a block of the wall and placing it again keeps the wall too.
* The divider is not used up.

Servers can switch it off (<Setting key="features.equipment.separateTanks"/>): then it cannot be crafted and does nothing, and separated
seams are ignored.

## Obtaining

Crafting:

<RecipesFor id="bettacraft:tank_divider" />
