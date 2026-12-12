---
navigation:
  title: Heizstäbe
  icon: bettacraft:heater_medium
  parent: equipment.md
  position: 10
item_ids:
  - bettacraft:heater_small
  - bettacraft:heater_medium
  - bettacraft:heater_large
---

# Heizstäbe

<Row>
  <ItemImage id="bettacraft:heater_small" scale="2" />
  <ItemImage id="bettacraft:heater_medium" scale="2" />
  <ItemImage id="bettacraft:heater_large" scale="2" />
</Row>

| Heizstab | Heizt bis zu |
|---|---|
| <ItemLink id="bettacraft:heater_small" /> | 16 Wasserblöcke |
| <ItemLink id="bettacraft:heater_medium" /> | 32 Wasserblöcke |
| <ItemLink id="bettacraft:heater_large" /> | 64 Wasserblöcke |

## Wo Heizstäbe wirken

* **Im Innenraum:** Setze den Heizstab in den [Innenraum](../interior.md) des Aquariums. Er wird zu einem Heizstab aus
  Blöcken (6, 9 oder 12 Blöcke hoch bei Maßstab 16) und erscheint im Aquarium als dünner Stab. Er heizt nur, solange
  sein unterster Block **unter der Wasseroberfläche** liegt; der Tooltip des Innenraum-Knopfs im Menü zeigt trockene Heizstäbe an.
* **Im Außenfilter:** Ein [Außenfilter](filters.md) hat zwei Plätze für Heizstäbe beliebiger Größe, zum Beispiel zwei
  große. Sie zählen voll, solange der Filter am Aquarium angeschlossen ist.
* **Im Aquariumschrank:** Jeder [Unterschrank](cabinet.md) unter dem Aquarium hat zwei eigene Heizstab-Plätze (in der
  Gruppen-Leiste des Schrank-Menüs). Die Schränke unter einem Aquarium fassen 2 Heizstäbe oder Kühler **je Außenfilter** in
  ihnen (kein Filter: keiner); die Plätze eines Filters dürfen auch in einem Schrank ohne Filter genutzt werden.
* **Nicht für Teiche:** Heizstäbe tun für einen Teich nichts. Einen Teich heizen [Teichheizer](../ponds/pond_heater.md) (je 256
  Wasserblöcke), Segmente eines [Multiblock-Filters](multiblock_filter.md).

Mehrere Heizstäbe addieren sich. Das Aquarium-Menü zeigt, ob sie ausreichen („128 Blöcke für 36 Wasserblöcke“), und
stellt die Zieltemperatur ein (20 bis 32 °C, Standard 27 °C). Siehe [Temperatur](../aquarium/temperature.md).

Baut man einen Block des Heizstabs ab, verschwindet der ganze Stab und man bekommt den Heizstab zurück.

Für heiße Gegenden gibt es [Kühler](coolers.md), die an dieselben Stellen passen. Ein Server kann für Heizer und Kühler
[Strom](power.md) verlangen.

## Bezug

Herstellung:

<RecipesFor id="bettacraft:heater_small" />
<RecipesFor id="bettacraft:heater_medium" />
<RecipesFor id="bettacraft:heater_large" />
