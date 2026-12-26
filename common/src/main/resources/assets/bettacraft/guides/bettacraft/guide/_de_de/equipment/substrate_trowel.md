---
navigation:
  title: Bodengrund-Kelle
  icon: bettacraft:substrate_trowel
  parent: equipment/tools.md
  position: 31
item_ids:
  - bettacraft:substrate_trowel
feature: interior.substrateTrowel
---

# Bodengrund-Kelle

<ItemImage id="bettacraft:substrate_trowel" scale="2" />

Legt [Bodengrund](../interior/substrate.md) auf viele Bodenblöcke eines Becken-Innenraums auf einmal, statt eines
Schleichen + Rechtsklicks pro Block.

![Ein mit der Kelle belegter Beckenboden: Kies, Sand und grobe Erde nach Gewicht gemischt, der Umriss der nächsten 9x9-Fläche](../images/substrate_trowel.png)

* **Rechtsklick** auf den Innenraum-Boden: Die Fläche der Kelle bekommt die verlinkten Blöcke. **Gedrückt halten** malt
  weiter.
* **Shift + Mausrad** wechselt die Fläche: **1x1**, **3x3**, **5x5**, **9x9** oder **Füllen** (jeder zusammenhängende
  Bodenblock, der aussieht wie der geklickte, innerhalb der Füllfläche des Servers, <Setting key="interior.trowelFillArea"/>, Vorgabe
  64x64). Ein Umriss auf dem Boden zeigt die Fläche (orange, wenn die Kelle entfernt).
* **Rechtsklick in die Luft** öffnet ihr Menü.

## Das Menü

![Das Menü der Kelle: drei verlinkte Blöcke mit ihren Gewichten](../images/substrate_trowel_menu.png)

* **Verlinke** bis zu fünf Blöcke: Zieh einen Block aus deinem Inventar auf ein Feld oder Shift-Klick ihn. Der Block wird
  nur verlinkt: Er bleibt in deinem Inventar. Es werden nur Blöcke angenommen, die Bodengrund sein können.
* Das **Gewicht** unter jedem Feld („-“ / „+“, mit Shift um 10) bestimmt, wie oft der Block vorkommt; die Prozentzahl ist
  sein Anteil am Boden. Das Muster hängt an der Position: Den gleichen Boden noch einmal zu bemalen ändert nichts.
* Ein Klick mit leerem Zeiger auf ein Feld löst die Verlinkung. Der Knopf links wechselt die Fläche, wie das Mausrad.
* **Nichts verlinkt:** Die Kelle entfernt stattdessen den Bodengrund in ihrer Fläche.

## Material

Die Blöcke kommen aus deinem **ganzen Inventar** (erst das Hauptinventar, die Schnellleiste zuletzt). **Ein Block reicht
für zwei Bodenblöcke** (<Setting key="interior.trowelFloorsPerBlock"/>): Eine 3x3-Fläche braucht 4,5 Blöcke, also werden 5 genommen,
und ein halber Block bleibt als **Guthaben** dieses Blocks für den nächsten Klick in der Kelle (der Tooltip zeigt es).
Bodenblöcke, die ihren Block schon zeigen, werden übersprungen und kosten nichts.

Geht das Material aus, setzt die Kelle den Boden vom Klickpunkt aus nach außen, so weit es reicht, und sagt, wie viele
von wie vielen sie gesetzt hat. Sind mehrere Blöcke verlinkt, ersetzen die anderen einen Block, der ausgegangen ist.

Jeder Bodenblock merkt sich, was er gekostet hat. Ersetzen oder Entfernen gibt genau das zurück: einen halben Block für
einen Kellen-Boden (zwei davon ergeben einen Block, eine einzelne Hälfte wartet im Guthaben), einen ganzen Block für einen
Boden vom Einzelklick, nichts für einen im Kreativmodus oder auf einem Server mit kostenlosem Bodengrund
(<Setting key="interior.substrateCostsBlock"/>) gelegten Boden. So macht die Kelle nie Blöcke aus dem Nichts.

Server können die Kelle ausschalten (<Setting key="features.interior.substrateTrowel"/>).

## Bezug

Herstellung:

<RecipesFor id="bettacraft:substrate_trowel" />
