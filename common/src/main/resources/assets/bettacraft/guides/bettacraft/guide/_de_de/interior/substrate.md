---
navigation:
  title: Bodengrund
  icon: minecraft:gravel
  parent: interior.md
  position: 10
---

# Bodengrund

Der Boden eines Innenraums besteht aus besonderen Bodenblöcken. Gib jedem davon das Aussehen eines anderen Blocks:

* **Schleichen + Rechtsklick** auf einen Bodenblock **mit einem Block** in der Hand: Der Bodenblock übernimmt dessen
  Textur (Sand, Kies, Moos, was du willst). Nur die Oberfläche ändert sich, es wird kein Block daraufgesetzt. Misch nach
  Belieben, Block für Block.
* **Schleichen + Rechtsklick** mit **leerer Hand** entfernt den Bodengrund wieder.
* Ein normaler Rechtsklick baut wie gewohnt auf den Boden.

Jeder belegte Bodenblock **kostet einen Block**; beim Ersetzen oder Entfernen bekommst du ihn zurück. Server können den
Bodengrund kostenlos machen (`interior.substrateCostsBlock = false`).

## Große Böden: die Bodengrund-Kelle

Block für Block dauert in einem großen Becken lange (ein 5 x 3-Becken hat 3840 Bodenblöcke). Die
[Bodengrund-Kelle](../equipment/substrate_trowel.md) legt Bodengrund mit einem Klick auf eine 3x3-, 5x5- oder 9x9-Fläche
oder füllt einen ganzen Boden mit demselben Aussehen, mischt bis zu fünf Blöcke nach Gewicht und nimmt sie aus deinem
ganzen Inventar: **Ein Block reicht für zwei Bodenblöcke.** Ohne verlinkte Blöcke entfernt sie den Bodengrund auf ihrer
Fläche. Jeder Bodenblock merkt sich, was er gekostet hat: Entfernen gibt genau das zurück (einen halben Block für einen
Kellen-Boden, einen ganzen für einen vom Einzelklick).

![Ein mit der Kelle belegter Beckenboden: Kies, Sand und grobe Erde gemischt](../images/substrate_trowel.png)

Der Bodengrund bestimmt auch die [Wasserchemie](../aquarium/water_chemistry.md): [Aktivboden](active_soil.md) hält das
Wasser weich und sauer, einfache Erde ein wenig, Kalkstein (Kalzit, Tropfstein) macht es hart.

Nur volle Blöcke mit normalem Modell und ohne Block-Entity gehen (und der Aktivboden der Mod). Modpacks können
weitere Blöcke ausschließen<Tech> (der Block-Tag `#bettacraft:substrate_blacklist`)</Tech>.

Im Aquarium erscheint der Bodengrund als dünne Schicht ganz unten. Der Tooltip des Innenraum-Knopfs im Menü zählt die belegten
Bodenblöcke.

## Boden unter einem Überhang

Ein Aquarium, das nach oben breiter wird (ein Block der Form über der Luft, siehe [Formen](../aquarium/shapes.md)), hat auch
unter diesem Block einen Boden: eine Terrasse 16 Innenblöcke über dem unteren Boden. Sie funktioniert wie jeder Boden:
Bodengrund von Hand und mit der Kelle (eine Füllung bleibt auf der angeklickten Höhe), Pflanzen wurzeln darin, Deko steht
darauf, und sie zählt für die Wasserchemie. In der Miniatur liegt ihr Bodengrund auf dem Glasboden dieses Blocks.

* Wer den Block darüber abbaut oder einen Aquariumblock darunter setzt (die Terrasse wird zu Wasser), bekommt ihren
  Bodengrund zurück wie beim Abbauen. Teilen, Verbinden mit einem größeren Aquarium, ein gröberer Innenraum und eine
  Drehung auf einer beweglichen Konstruktion behalten ihn.
* Früher gebaute Aquarien hatten dort eine unsichtbare Wand; sie bekommen den leeren Boden beim Laden von selbst. Was dort
  lag, bleibt.
