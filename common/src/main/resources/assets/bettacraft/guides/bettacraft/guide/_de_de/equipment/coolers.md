---
navigation:
  title: Kühler
  icon: bettacraft:cooler_medium
  parent: equipment.md
  position: 20
item_ids:
  - bettacraft:cooler_small
  - bettacraft:cooler_medium
  - bettacraft:cooler_large
---

# Kühler

<Row>
  <ItemImage id="bettacraft:cooler_small" scale="2" />
  <ItemImage id="bettacraft:cooler_medium" scale="2" />
  <ItemImage id="bettacraft:cooler_large" scale="2" />
</Row>

Kühler sind das Gegenstück zu den [Heizstäben](heaters.md): Wo es wärmer ist als die Zieltemperatur (Wüste, Tafelberge,
Nether), ziehen sie das Wasser auf sie herunter. Heizer heizen nur und Kühler kühlen nur, ein Aquarium kann also beides
haben und nutzt immer das Passende.

| Kühler | Kühlt bis zu |
|---|---|
| <ItemLink id="bettacraft:cooler_small" /> | 16 Wasserblöcke |
| <ItemLink id="bettacraft:cooler_medium" /> | 32 Wasserblöcke |
| <ItemLink id="bettacraft:cooler_large" /> | 64 Wasserblöcke |

Kühler funktionieren überall dort, wo auch Heizer funktionieren:

* **Im Innenraum** als Stab (6, 9 oder 12 Blöcke hoch bei Maßstab 16); er kühlt nur, solange sein unterster Block unter
  Wasser steht.
* **Im Außenfilter** in einem der zwei Plätze, auch gemischt mit einem Heizer (zum Beispiel ein Heizer und ein Kühler).
* In den Heizstab-Plätzen eines [Aquariumschranks](cabinet.md): die Schränke unter einem Aquarium fassen 2 Heizstäbe oder
  Kühler je Außenfilter in ihnen (kein Filter: keiner).
* Nicht für Teiche: einen Teich kühlen [Teichkühler](../ponds/pond_heater.md) (je 256 Wasserblöcke), Segmente eines
  [Multiblock-Filters](multiblock_filter.md).

Bei zu wenig Kapazität kommt das Wasser nur einen passenden Teil des Wegs zur Zieltemperatur. Wenn der Server für Heizer
Strom verlangt, brauchen ihn auch die Kühler (siehe [Strom](power.md)).

## Bezug

Herstellung:

<RecipesFor id="bettacraft:cooler_small" />
<RecipesFor id="bettacraft:cooler_medium" />
<RecipesFor id="bettacraft:cooler_large" />
