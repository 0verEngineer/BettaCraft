---
navigation:
  title: Teichpumpe
  icon: bettacraft:pond_pump
  parent: ponds.md
  position: 1
feature: ponds.enabled
item_ids:
  - bettacraft:pond_pump
---

# Teichpumpe

<GameScene zoom="4" interactive={true}>
  <Block id="bettacraft:pond_pump" p:facing="south" />
</GameScene>

Die <ItemLink id="bettacraft:pond_pump" /> macht gegrabenes Wasser zu einem [Teich](../ponds.md). Stelle sie an den **Rand des
Wassers**, sodass sie es berührt. Ihre Ansaugung leuchtet blau, solange sie einen Teich betreibt.

* **Rechtsklick:** der Zustand des Teichs im Chat: Status, Wasserblöcke, Tiefe und Tiere, die Wasserwerte (Temperatur,
  Qualität, Nitrat, Sauerstoff, Salz, Wasserstand) und die Geräte an ihren Leitungen.
* **Meersalz / Salzwasserflasche:** salzt den Teich (mit Meersalz beim Schleichen: der ganze Stapel).
* **Ansaugschutz:** einmal angebracht, saugt die Pumpe keine Jungfische mehr an.
* **Rohre** verbinden sich an jeder Seite mit ihr. Wasser, das durch ein Rohr kommt (eine Wasserpumpe, die Pumpe einer anderen
  Mod), füllt den Wasserstand des Teichs auf; die Pumpe zieht auch Wasser aus Reservoirs und Tanks anderer Mods an den Enden
  ihrer Leitungen, solange der Wasserstand niedrig ist. Die Geräte an ihren Rohren arbeiten für den Teich (siehe [Teiche](../ponds.md)).
* Ein **Niveausensor** direkt neben der Pumpe misst den Wasserstand des Teichs und gibt unter seinem Ziel sein Redstone-Signal.
* Nur eine Pumpe betreibt einen Teich: eine zweite am selben Wasser sagt, welche Pumpe ihn steuert.

Die Pumpe selbst hält `ponds.pumpFilterBlocks` Wasserblöcke sauber (Vorgabe 16); für einen größeren oder dichter besetzten Teich
kommen Außenfilter an ein Rohr.

Mit `features.ponds.enabled = false` tut die Pumpe nichts.

## Bezug

Herstellung:

<RecipesFor id="bettacraft:pond_pump" />
