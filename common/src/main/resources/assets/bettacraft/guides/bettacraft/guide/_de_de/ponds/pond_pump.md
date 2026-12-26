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

## Seiten mit Rollen

Jede Seite der Pumpe hat eine **Rolle** für die Rohre an ihr:

| Rolle | Bedeutung |
|---|---|
| **Aus (einfache Leitung)** | wie bisher: Luftpumpen, Wasserpumpen, die Wasserwechsel-Steuerung und Filter an den Rohren arbeiten für den Teich |
| **Zum Filter** | der Zulauf zum Einlass eines Multiblock-Filters |
| **Vom Filter** | der Rücklauf vom Auslass eines Multiblock-Filters |
| **Wasserspiel** | speist die [Wasserspiele](water_features.md) an ihren Rohren |

Eine Rolle stellst du mit der **Rohrzange** ein (eine Seite anklicken; beim Schleichen zurück) oder mit den sechs Seitenknöpfen
(N, O, S, W, oben, unten) im **Reiter Technik** des Teichmenüs (Klick: nächste Rolle, Umschalt-Klick: die davor). Ein
**Rohrbündel** an der Pumpe trägt beide Filterbahnen (Zulauf und Rücklauf) an einer Seite.

![Der Reiter Technik mit den sechs Seitenknöpfen](../images/pond_menu_sides.png)

**Ein Filter abseits des Teichs:** ein [Multiblock-Filter](../equipment/multiblock_filter.md) arbeitet für einen Teich, wenn sein
Zulauf **und** sein Rücklauf zum Teich gehören: Ein- und Auslass an der Pumpe oder im Teichwasser, eine Leitung zu einer Seite
„Zum Filter“ oder „Vom Filter“, oder der Rücklauf über ein [Wasserspiel](water_features.md). Ein Filter direkt am Teich (an der
Pumpe, oder Ein- und Auslass im Wasser am Ufer) braucht keine Rollen. Sonst sagen der Reiter Technik und die Overlays, welcher der
beiden Wege fehlt, und eine Filterleitung an einer Seite mit der falschen Rolle.

![Ein Multiblock-Filter abseits des Teichs an Rohren: Zulauf und Rücklauf zu den Seiten der Pumpe](../images/pond_filter_pipes.png)

**Alte Teiche** arbeiten weiter: ihre Rollen werden aus ihren Leitungen gesetzt, und die alte Regel (ein Filter, der die Pumpe
oder ihre Rohre berührt) gilt, bis du an einer Seite eine Rolle einstellst.

Die Pumpe selbst hält <Setting key="ponds.pumpFilterBlocks"/> Wasserblöcke sauber (Vorgabe 16); für einen größeren oder dichter besetzten Teich
kommt ein [Multiblock-Filter](../equipment/multiblock_filter.md) an die Pumpe oder ihre Rohre (ein Außenfilter tut für einen Teich
nichts).

Mit `features.ponds.enabled = false` tut die Pumpe nichts.

## Das Teich-Menü

Sechs Reiter, wie im Menü eines Beckens:

* **Übersicht:** der Status (ein Teich, offenes Gewässer, zu groß, kein Wasser, eine zweite Pumpe) und warum; Größe, Tiefe, die
  Oberfläche und wie viel davon unter freiem Himmel liegt, die Temperatur von Wasser und Luft, der Wasserstand und wie er sich
  ändert (Regen, Verdunstung), die Tiere und der Besatz, die Pflanzen, der Grund und das Eis.
* **Wasser:** Qualität, Nitrat, Sauerstoff und sein Austausch, Salz, Temperatur; mit Teichheizern an den Leitungen ihre
  **Zieltemperatur** (die Knöpfe -/+, Schleichen: 2-°C-Schritte), Regen und der Anteil, den die Filter sauber halten.
* **Tiere:** jedes Tier im Teich mit Gesundheit und Futter und den [Zustandszeichen](../aquarium/menu.md) hinter dem Namen
  (hungrig, krank, trägt Eier, gestresst); **eines herausnehmen** in einen leeren Eimer, Fischbeutel (oder
  Kescher) oder, bei einem großen wie dem Koi, eine Transportwanne.
* **Zucht:** ob Wasser und Platz Jungtiere erlauben, der Anteil der Jungen, die überleben (mehr mit Pflanzen), die fitten
  Männchen und Weibchen jeder Art, ihre Zuchttemperatur und wie bereit sie ist, und die letzten Jungtiere.
* **Technik:** die sechs Seitenknöpfe (Rollen), die Pumpe selbst, jeder Multiblock-Filter (sein Anteil am Teich, seine Reinigung, seine Teichheizer- und
  Teichkühler-Segmente), jede Luftpumpe, Wasserpumpe, Wasserwechsel-Steuerung und jeder Niveausensor an ihren Leitungen und was sie zusammen
  bringen; Außenfilter an den Leitungen in Rot (sie tun für einen Teich nichts).
* **Logbuch:** was im Teich geschah, das Neueste zuerst.

![Die Übersicht des Teich-Menüs](../images/pond_menu_overview.png)

![Der Reiter Technik: ein Multiblock-Filter und eine Luftpumpe](../images/pond_menu_devices.png)

Jade, WTHIT und The One Probe zeigen an der Pumpe den Status und die wichtigsten Werte des Teichs (beim Schleichen mehr).

## Bezug

Herstellung:

<RecipesFor id="bettacraft:pond_pump" />
