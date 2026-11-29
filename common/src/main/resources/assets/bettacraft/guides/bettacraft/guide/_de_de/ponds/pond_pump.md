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

* **Rechtsklick:** das **Teich-Menü** (unten). Nur die Pumpe öffnet es; ein Klick ins Wasser, auf die Pflanzen oder die Tiere
  des Teichs tut, was er immer tut. Eine zweite Pumpe am selben Teich öffnet das Menü der Pumpe, die ihn führt.
* **Schleichen + Rechtsklick:** der Zustand des Teichs im Chat: Status, Wasserblöcke, Tiefe und Tiere, die Wasserwerte
  (Temperatur, Qualität, Nitrat, Sauerstoff, Salz, Wasserstand) und die Geräte an ihren Leitungen.
* **Meersalz / Salzwasserflasche:** salzt den Teich (mit Meersalz beim Schleichen: der ganze Stapel).
* **Ansaugschutz:** einmal angebracht, saugt die Pumpe keine Jungfische mehr an.
* **Rohre** verbinden sich an jeder Seite mit ihr. Wasser, das durch ein Rohr kommt (eine Wasserpumpe, die Pumpe einer anderen
  Mod), füllt den Wasserstand des Teichs auf; die Pumpe zieht auch Wasser aus Reservoirs und Tanks anderer Mods an den Enden
  ihrer Leitungen, solange der Wasserstand niedrig ist. Die Geräte an ihren Rohren arbeiten für den Teich (siehe [Teiche](../ponds.md)).
* Ein **Niveausensor** direkt neben der Pumpe misst den Wasserstand des Teichs und gibt unter seinem Ziel sein Redstone-Signal.
* Nur eine Pumpe betreibt einen Teich: eine zweite am selben Wasser sagt, welche Pumpe ihn steuert.

Die Pumpe selbst hält `ponds.pumpFilterBlocks` Wasserblöcke sauber (Vorgabe 16); für einen größeren oder dichter besetzten Teich
kommt ein [Multiblock-Filter](../equipment/multiblock_filter.md) an die Pumpe oder ihre Rohre (ein Außenfilter tut für einen Teich
nichts).

Mit `features.ponds.enabled = false` tut die Pumpe nichts.

## Das Teich-Menü

Sechs Reiter, wie im Menü eines Beckens:

* **Übersicht:** der Status (ein Teich, offenes Gewässer, zu groß, kein Wasser, eine zweite Pumpe) und warum; Größe, Tiefe, die
  Oberfläche und wie viel davon unter freiem Himmel liegt, die Temperatur von Wasser und Luft, der Wasserstand und wie er sich
  ändert (Regen, Verdunstung), die Tiere und der Besatz, die Pflanzen, der Grund und das Eis.
* **Wasser:** Qualität, Nitrat, Sauerstoff und sein Austausch, Salz, Temperatur; mit Heizern an den Leitungen ihre
  **Zieltemperatur** (die Knöpfe -/+, Schleichen: 2-°C-Schritte), Regen und der Anteil, den die Filter sauber halten.
* **Tiere:** jedes Tier im Teich mit Gesundheit und Futter; **eines herausnehmen** in einen leeren Eimer, Fischbeutel (oder
  Kescher) oder, bei einem großen wie dem Koi, eine Transportwanne.
* **Zucht:** ob Wasser und Platz Jungtiere erlauben, der Anteil der Jungen, die überleben (mehr mit Pflanzen), die fitten
  Männchen und Weibchen jeder Art, ihre Zuchttemperatur und wie bereit sie ist, und die letzten Jungtiere.
* **Technik:** die Pumpe selbst, jeder Multiblock-Filter (sein Anteil am Teich, seine Reinigung, die Heizer und Kühler seiner
  Plätze), jede Luftpumpe, Wasserpumpe, Wasserwechsel-Steuerung und jeder Niveausensor an ihren Leitungen und was sie zusammen
  bringen; Außenfilter an den Leitungen in Rot (sie tun für einen Teich nichts).
* **Logbuch:** was im Teich geschah, das Neueste zuerst.

![Die Übersicht des Teich-Menüs](../images/pond_menu_overview.png)

![Der Reiter Technik: ein Multiblock-Filter mit seinen Heizern und eine Luftpumpe](../images/pond_menu_devices.png)

Jade, WTHIT und The One Probe zeigen an der Pumpe den Status und die wichtigsten Werte des Teichs (beim Schleichen mehr).

## Bezug

Herstellung:

<RecipesFor id="bettacraft:pond_pump" />
