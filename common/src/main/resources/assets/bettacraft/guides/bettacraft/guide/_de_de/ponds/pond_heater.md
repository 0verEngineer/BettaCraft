---
navigation:
  title: Teichheizer und -kühler
  icon: bettacraft:pond_heater
  parent: ponds.md
  position: 2
feature: ponds.pondHeaters
item_ids:
  - bettacraft:pond_heater
  - bettacraft:pond_cooler
---

# Teichheizer und Teichkühler

<Row>
  <ItemImage id="bettacraft:pond_heater" scale="2" />
  <ItemImage id="bettacraft:pond_cooler" scale="2" />
</Row>

| Block | Leistung |
|---|---|
| <ItemLink id="bettacraft:pond_heater" /> | heizt bis zu 256 Wasserblöcke |
| <ItemLink id="bettacraft:pond_cooler" /> | kühlt bis zu 256 Wasserblöcke |

Vier große Heizstäbe (oder Kühler) in einem Block, für [Teiche](../ponds.md). Sie sind **Segmente eines
[Multiblock-Filters](../equipment/multiblock_filter.md)**: wie eine Kammer an den Filter setzen (an eine Kammer, den Pumpenkopf
oder ein anderes Segment), wo Platz ist: auf die Kammern, daneben, gestapelt.

![Der Multiblock-Filter des Tropenteichs mit zwei Teichheizern auf seinen Kammern](../images/pond_filter_segments.png)

* **Höchstens sechs:** ein Filter zählt höchstens **sechs** Teichheizer und -kühler zusammen, beliebig gemischt (die sechs, die
  dem Pumpenkopf am nächsten sind). Ein siebter tut nichts: das Filterfenster und die Overlays sagen es in Rot.
* **Ein Teich:** der Multiblock-Filter muss für den Teich arbeiten: direkt am Teich (an der [Teichpumpe](pond_pump.md), oder Ein-
  und Auslass im Teichwasser) oder mit Zulauf **und** Rücklauf an den Seiten „Zum Filter“ und „Vom Filter“ der Pumpe (siehe
  [Ein Filter abseits des Teichs](pond_pump.md)). Seine Teichheizer heizen den Teich dann auf seine Zieltemperatur (die Knöpfe -/+ im Reiter Wasser des
  Teichmenüs), seine Teichkühler kühlen ihn. Bei zu wenig Leistung kommt das Wasser nur einen passenden Teil des Wegs, wie im
  Becken: vier Teichheizer halten den größten Teich (1024 Wasserblöcke) auch bei 0 °C Luft auf 26 °C; drei schaffen etwa 19,5 °C.
* **Nur diese:** die kleinen, mittleren und großen [Heizstäbe](../equipment/heaters.md) und [Kühler](../equipment/coolers.md)
  tun für einen Teich nichts (weder in einem Außenfilter an den Leitungen der Pumpe noch anderswo).
* **Geteilt:** die Segmente wirken für jeden Teich und jedes Becken, für das der Filter läuft, geteilt nach ihrem Wasser, und
  nur, solange seine Pumpe läuft (kein Redstone-Signal, Leistung über 0 %, mit Stromkosten ihr FE).
* **Strom:** mit Stromkosten (<Setting key="power.costs"/> `EASY` oder `HARD`) nimmt der Anteil eines Teichs sein FE aus dem Speicher des
  Pumpenkopfs (<Setting key="power.heaterFePerBlock"/> je beheiztem Wasserblock, bei `EASY` ein Drittel); den Anteil eines Beckens zahlt der
  Speicher des Beckens wie bei jedem Heizer. Ohne genug FE sagen es das Filterfenster und die Overlays, und die Teichheizer
  stehen still.
* **Abbauen:** ein abgebautes Segment zählt sofort nicht mehr; alle zählen nicht mehr, wenn der Filter zerbricht (kein
  Pumpenkopf, Ein- oder Auslass fehlt). Ein Segment lässt sich selbst fallen.

![Ein Filter mit sieben Segmenten: das Fenster sagt, dass das siebte nicht zählt](../images/pond_filter_seven.png)

| Teich | Teichheizer (Ziel 26 °C, Luft 0 °C) |
|---|---|
| bis 256 Wasserblöcke | 1 |
| bis 512 Wasserblöcke | 2 |
| bis 1024 Wasserblöcke | 4 |

Mit `features.ponds.pondHeaters = false` fehlen sie in den Rezepten, und gesetzte tun nichts.

## Bezug

Herstellung:

<RecipesFor id="bettacraft:pond_heater" />
<RecipesFor id="bettacraft:pond_cooler" />
