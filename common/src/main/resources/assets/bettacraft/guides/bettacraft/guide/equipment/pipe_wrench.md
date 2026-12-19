---
navigation:
  title: Pipe pliers
  icon: bettacraft:pipe_wrench
  parent: equipment/water_system.md
  position: 2
feature: pipes.pipeWrench
item_ids:
  - bettacraft:pipe_wrench
---

# Pipe pliers

<GameScene zoom="3" interactive={true}>
  <Block id="bettacraft:stainless_steel_pipe" p:west="true" p:east="true" p:ring="intake" />
  <Block id="bettacraft:stainless_steel_pipe" x="1" p:west="true" p:east="true" p:ring="intake" />
  <Block id="bettacraft:stainless_steel_pipe" x="2" p:west="true" p:east="true" p:ring="intake" />
  <Block id="bettacraft:glass_pipe" z="1" p:west="true" p:east="true" p:ring="return" />
  <Block id="bettacraft:glass_pipe" x="1" z="1" p:west="true" p:east="true" p:ring="return" />
  <Block id="bettacraft:glass_pipe" x="2" z="1" p:west="true" p:east="true" p:ring="return" />
</GameScene>

A [pipe](pipes.md) joins every neighbour that fits. The <ItemLink id="bettacraft:pipe_wrench" /> decides where it does not:

* **Right-click a side** of a pipe (an arm of the pipe, or a face of its middle): that side is **closed**. The pipe no
  longer joins what is there, and a small steel **stub** on that side shows it. Right-click the stub again to **open**
  the side; the block outline around the stub is a little bigger than the stub, so you hit it from an angle, from above
  and from below as well.
* The side is always the part you click: an arm or a stub, from whatever side you look at it. Only a click on the middle
  of the pipe takes the face you click.
* A side closed on one of two pipes is enough: they stay apart.
* On a [pipe bundle](pipe_bundle.md) the pliers work on the pipe you look at. **Sneak + right-click** moves that pipe to
  the next spot of the bundle, to line it up with the next bundle.
* The pliers are not used up.

What it is for:

* **Two lines side by side**, as in the scene above: an intake line and a return line in neighbouring blocks would join and
  be a short circuit; close the sides between them and both keep their own role.
* **Moving a joint:** close a side here and open one there, and a branch goes where you want it.
* **Passing by:** a plain water line that runs past a filter chamber, a device or an aquarium joins it; close that side and
  the line passes by.

![An intake line and a return line one above the other: the stubs of the pliers keep them apart](../images/pipe_wrench_caps.png)

With `features.pipes.pipeWrench = false` the pliers do nothing; closed sides stay closed.

## Obtaining

Crafting:

<RecipesFor id="bettacraft:pipe_wrench" />
