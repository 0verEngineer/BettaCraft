---
navigation:
  title: Kulturgläser auf einem Block
  icon: bettacraft:infusoria_culture
  parent: food/live_food.md
  position: 45
item_ids:
  - bettacraft:culture_jars
feature: liveFood.cultureJars
---

# Kulturgläser auf einem Block

![Kulturgläser auf einem Regal: eins bis vier pro Block, frische neben reifen, und ein Trichter unter reifen Gläsern](../images/culture_jars.png)

Jede Kultur im Glas oder in der Flasche lässt sich hinstellen, statt sie herumzutragen: der
<ItemLink id="bettacraft:infusoria_culture" />, der <ItemLink id="bettacraft:artemia_culture" />, die
<ItemLink id="bettacraft:rotifer_culture" />, die <ItemLink id="bettacraft:phytoplankton_culture" />, der
<ItemLink id="bettacraft:green_water_culture" />, die <ItemLink id="bettacraft:cricket_culture" /> und der
<ItemLink id="bettacraft:fruit_fly_culture" />.

* **Hinstellen:** schleichen und mit der Kultur auf die Oberseite eines Blocks rechtsklicken. Bis zu **vier Gläser** passen
  auf einen Block, wie Kerzen, und die Sorten dürfen gemischt sein. Ohne Schleichen macht der Rechtsklick, was er immer
  gemacht hat.
* **Reifen:** ein Glas auf einem Block reift genau wie im Inventar: nach <Setting key="food.cultureDays"/> ab dem Ansetzen. Die Kulturen,
  die Licht brauchen (Artemia, Phytoplankton, Grünwasser), brauchen zum Fertigwerden **Licht 9 oder mehr am Block**. Ein
  schon angesetztes Glas behält seine Zeit.
* **Reife Gläser sehen anders aus:** das Wasser wird trüb und voll (Infusorien, Rotatorien, Artemia), tiefgrün
  (Phytoplankton, Grünwasser), oder im Glas wimmelt es von Insekten (Heimchen, Fruchtfliegen).
* **Herausnehmen:** auf das gewünschte Glas rechtsklicken (mit leerer Hand oder mit allem außer einer Kultur, ohne zu
  schleichen). Ein reifes Glas kommt als sein Futter heraus (zum Beispiel eine Flasche Infusorien), ein unreifes als
  Kultur und reift im Inventar weiter. Wird der Block abgebaut, fallen alle Gläser genauso heraus.
* **Trichter:** ein Trichter unter dem Block nimmt nur die reifen Gläser heraus, als ihr Futter. Die Gläser stehen auf dem
  Rand eines Trichters. Ein Komparator liest drei pro reifem Glas.

Jade, The One Probe und WTHIT zeigen für jedes Glas auf dem Block die Restzeit, und der Tooltip einer angesetzten Kultur
zeigt ihre Restzeit auch. Der Schalter ist <Setting key="features.liveFood.cultureJars"/>: aus lässt sich kein Glas hinstellen; Gläser,
die schon auf einem Block stehen, ruhen (ihre Zeit steht still) und lassen sich weiter herausnehmen.
