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

| Gerät | Leistung |
|---|---|
| <ItemLink id="bettacraft:pond_heater" /> | heizt bis zu 256 Wasserblöcke |
| <ItemLink id="bettacraft:pond_cooler" /> | kühlt bis zu 256 Wasserblöcke |

Vier große Heizstäbe (oder Kühler) in einem, für [Teiche](../ponds.md). Für ein Becken und den Außenfilter sind sie zu groß:
sie kommen nur in die **sechs Heizerplätze eines [Multiblock-Filters](../equipment/multiblock_filter.md)** (mit einem davon ein
Teil des Filters rechtsklicken oder der Knopf **Heizer …** im Fenster des Filters). Die Plätze nehmen auch die kleinen, mittleren
und großen [Heizstäbe](../equipment/heaters.md) und [Kühler](../equipment/coolers.md), beliebig gemischt.

![Die sechs Heizerplätze eines Multiblock-Filters mit einem Teichheizer](../images/pond_filter_heaters.png)

* **Ein Teich:** der Multiblock-Filter muss die [Teichpumpe](pond_pump.md) oder ein Rohr ihrer Leitungen berühren (irgendein
  Teil von ihm). Seine Heizer heizen den Teich dann auf seine Zieltemperatur (die Knöpfe -/+ im Reiter Wasser des Teichmenüs),
  seine Kühler kühlen ihn. Bei zu wenig Leistung kommt das Wasser nur einen passenden Teil des Wegs, wie im Becken: vier
  Teichheizer halten den größten Teich (1024 Wasserblöcke) auch bei 0 °C Luft auf 26 °C; drei schaffen etwa 19,5 °C.
* **Geteilt:** die Plätze wirken für jeden Teich und jedes Becken, für das der Filter läuft, geteilt nach ihrem Wasser, und nur,
  solange seine Pumpe läuft (kein Redstone-Signal, Leistung über 0 %, mit Stromkosten ihr FE).
* **Strom:** mit Stromkosten (`power.costs` `EASY` oder `HARD`) nehmen die Heizer eines Teichs ihr FE aus dem eigenen Speicher
  des Filters (`power.heaterFePerBlock` je beheiztem Wasserblock, bei `EASY` ein Drittel); den Anteil eines Beckens zahlt der
  Speicher des Beckens wie bei jedem Heizer. Ohne genug FE sagen es das Filterfenster und die Overlays, und die Teichheizer
  stehen still.

| Teich | Heizer (Ziel 26 °C, Luft 0 °C) |
|---|---|
| bis 256 Wasserblöcke | 1 Teichheizer |
| bis 512 Wasserblöcke | 2 Teichheizer |
| bis 1024 Wasserblöcke | 4 Teichheizer |

Mit `features.ponds.pondHeaters = false` fehlen sie in den Rezepten und tun in den Plätzen nichts; die anderen Heizer und Kühler
wirken dort weiter.

## Bezug

Herstellung:

<RecipesFor id="bettacraft:pond_heater" />
<RecipesFor id="bettacraft:pond_cooler" />
