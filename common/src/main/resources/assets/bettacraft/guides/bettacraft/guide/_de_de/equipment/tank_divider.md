---
navigation:
  title: Beckenteiler
  icon: bettacraft:tank_divider
  parent: equipment/tools.md
  position: 32
item_ids:
  - bettacraft:tank_divider
feature: equipment.separateTanks
---

# Beckenteiler

<ItemImage id="bettacraft:tank_divider" scale="2" />

Stellt zwei Aquarien aus demselben Glas direkt nebeneinander. Beckenblöcke aus demselben Glas in derselben Ausführung
verbinden sich immer; der Beckenteiler trennt ein Aquarium entlang einer Ebene in zwei oder verbindet zwei getrennte wieder.

![Ein klares Aquarium in der Mitte geteilt: Kies in der einen Hälfte, Sand in der anderen, eine Glaswand dazwischen](../images/tanks_side_by_side.png)

* **Rechtsklick auf das Glas nahe einer Kante** (das äußere Viertel einer Fläche): gemeint ist die Naht zum Beckenblock hinter
  dieser Kante. Solange du den Teiler hältst, ist die Naht **umrandet**: **rot** trennt, **grün** verbindet. Ein Klick in die
  Mitte einer Fläche tut nichts, und der Teiler öffnet nie das Beckenmenü.
* **Trennen** schneidet die ganze Ebene des Aquariums an dieser Naht, so werden zwei Aquarien mit einer Glaswand dazwischen
  daraus. Das Wasser wird nach Volumen geteilt; Pflanzen, Bodengrund, Deko und Technik bleiben, wo sie sind. Nur ein Aquarium
  **ohne Tiere** lässt sich trennen: erst Fische, Kleintiere, Eier und Jungtiere herausnehmen.
* **Verbinden** (derselbe Klick auf eine getrennte Naht) macht wieder ein Aquarium daraus, mit allem aus beiden (auch Tieren),
  wie ein Block zwischen zwei Aquarien. Beide müssen aus demselben Glas in derselben Ausführung sein.
* Später an einer getrennten Ebene gesetzte Blöcke **verbinden sich nie über sie hinweg**: baue beide Aquarien an der Wand
  entlang höher oder länger, sie bleiben zwei. Auch ein abgebauter und neu gesetzter Block der Wand hält die Trennung.
* Der Teiler wird nicht verbraucht.

Server können ihn ausschalten (<Setting key="features.equipment.separateTanks"/>): dann lässt er sich nicht herstellen und tut nichts, und
getrennte Nähte werden ignoriert.

## Bezug

Herstellung:

<RecipesFor id="bettacraft:tank_divider" />
