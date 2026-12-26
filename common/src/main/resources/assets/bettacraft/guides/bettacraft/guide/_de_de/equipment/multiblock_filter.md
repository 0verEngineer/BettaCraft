---
navigation:
  title: Multiblock-Außenfilter
  icon: bettacraft:filter_pump_head
  parent: equipment.md
  position: 38
item_ids:
  - bettacraft:filter_chamber
  - bettacraft:filter_pump_head
  - bettacraft:filter_inlet
  - bettacraft:filter_outlet
---

# Multiblock-Außenfilter

<GameScene zoom="3" interactive={true}>
  <Block id="bettacraft:filter_chamber" p:medium="sponge" />
  <Block id="bettacraft:filter_chamber" y="1" p:medium="ceramic" />
  <Block id="bettacraft:filter_pump_head" y="2" p:active="true" />
  <Block id="bettacraft:filter_inlet" x="-1" p:facing="west" />
  <Block id="bettacraft:filter_outlet" x="-1" y="1" p:facing="west" />
</GameScene>

![Ein Multiblock-Filter aus vier Kammern mit Rohren zu einem Aquarium](../images/multiblock_filter.png)

Ein großer Außenfilter zum Selbstbauen, in **jeder Größe**:

* <ItemLink id="bettacraft:filter_chamber" />: 1 bis 16 Kammern Seite an Seite (eine Säule, ein 2x2-Block ...). Jede
  hält ein [Filtermedium](filter_media.md): Rechtsklick damit setzt es ein, leere Hand nimmt es heraus.
* <ItemLink id="bettacraft:filter_pump_head" />: **genau einer**, an den Kammern.
* <ItemLink id="bettacraft:filter_inlet" /> (blau) und <ItemLink id="bettacraft:filter_outlet" /> (orange): je mindestens
  einer, an eine Kammer gesetzt; ihre Muffe zeigt nach außen und verbindet ein [Rohr](pipes.md) oder einen Aquariumblock.

Der Pumpenkopf zieht Wasser durch den Einlass und drückt es aus dem Auslass (100 mB/t bei voller Leistung). Führen
**Ein- und Auslass zum selben Aquarium** (direkt, über Rohre oder über eine [Bodendurchführung](bulkhead.md)), hält der
Filter dieses Aquarium sauber: jede Kammer trägt bei, was ihr Medium reinigt (Schwamm 12, Keramik 24, Kohle 16, Torf 6
Wasserblöcke), weniger je schmutziger das Medium, mal Leistungsregler. Verstopfte Schwämme bremsen auch den Durchfluss.

Rechtsklick auf den Pumpenkopf (oder mit leerer Hand auf eine Kammer): das Filter-Fenster mit Größe, Problemen, dem
gereinigten Aquarium, Durchfluss und dem Medium jeder Kammer samt Schmutz. Schleichen + Mausrad:
[Leistungsregler](regulator.md). Mit Stromkosten (<Setting key="power.costs"/> `EASY` oder `HARD`) braucht der Pumpenkopf FE.

**Unter dem Aquarium:** Der Filter kann auch direkt unter seinem Aquarium stehen, wie ein Schrankfilter: Kammern am
Boden, Ein- und Auslass obendrauf mit dem Anschluss nach oben in den Aquariumboden (oder Kammern direkt unter dem Boden
und die Anschlüsse seitlich mit Rohren nach oben). Mit einem Block in der Hand setzt ein Klick auf ein Filterteil den
Block, statt den Bildschirm zu öffnen, so kannst du das Aquarium obendrauf bauen.

Der alte Ein-Block-[Außenfilter](filters.md) bleibt die kleine Variante.

## Teichheizer und -kühler

Der [Teichheizer und Teichkühler](../ponds/pond_heater.md) (je 256 Wasserblöcke) sind **Segmente** des Filters: Blöcke, die wie
eine Kammer an ihn gesetzt werden (an eine Kammer, den Pumpenkopf oder ein anderes Segment). Ein Filter zählt **höchstens sechs**
davon zusammen, beliebig gemischt; ein siebter tut nichts, das Fenster und die Overlays sagen es in Rot. Sie wirken für **jedes
Becken und jeden Teich des Filters**, geteilt nach ihrem Wasser wie die Reinigung, und nur, solange seine Pumpe läuft. Ein Becken
zahlt ihr FE aus seinem Speicher wie bei jedem Heizer; der Anteil eines Teichs kommt aus dem Speicher des Pumpenkopfs. Die
kleinen, mittleren und großen Heizstäbe und Kühler haben am Filter keinen Platz (sie gehören ins Becken oder in einen Außenfilter;
für einen Teich tun sie nichts).

![Der Filter des Tropenteichs mit zwei Teichheizern](../images/pond_filter_segments.png)

## Teiche

Ein Multiblock-Filter ist der Filter eines [Teichs](../ponds.md): berührt irgendein Teil von ihm die
[Teichpumpe](../ponds/pond_pump.md) oder ein Rohr ihrer Leitungen, arbeitet er für diesen Teich (ohne Schutzgitter). Zum Beispiel
der Einlass direkt auf der Pumpe, die Kammern daneben und der Auslass ins Wasser des Teichs gerichtet. Im Teich reinigt er
<Setting key="ponds.multiblockFilterFactor"/>-mal (3) die Wasserblöcke seiner Medien, und seine Teichheizer- und Teichkühler-Segmente wärmen
oder kühlen den Teich. Sein Fenster listet die Teiche, für die er läuft. Außenfilter tun für einen Teich nichts.

Der Filter muss nicht am Teich stehen: sind die Seiten der Pumpe auf **zum Filter** und **vom Filter** gestellt (oder ein Rohrbündel
mit beiden Bahnen), kann er abseits an Rohren stehen, solange sein Zulauf und sein Rücklauf beide zum Teich gehören (siehe
[Teichpumpe](../ponds/pond_pump.md)).

![Ein Multiblock-Filter abseits des Teichs an Rohren](../images/pond_filter_pipes.png)


## Mehrere Aquarien, Rohre und Wasserwechsel

* [Filterleitungen](filter_lines.md): Rohre am Einlass sind seine Zulaufleitung (blau), am Auslass seine Rücklaufleitung
  (orange); sie verzweigen zu jedem Aquarium, das sie erreichen, und jedes Aquarium braucht innen einen Ansaug- und einen
  Auslass-[Schutzaufsatz](guards.md). Das Fenster sagt „Versorgt 3 Becken:“ über der Liste seiner Aquarien.
* **Durchfluss:** der Pumpenkopf bewegt bis zu 100 mB/t, aber nie mehr, als seine Leitungen tragen (Glas 50, Edelstahl
  250 mB/t; mehrere Leitungen zählen zusammen).
* **Andere Rohre:** Rohre verbinden sich mit den Kammern und dem Pumpenkopf an jeder Fläche, als normale Enden ohne Aufgabe.
  Ein Rohr an Einlass oder Auslass, das auch einen anderen Anschluss erreicht, ist ein Kurzschluss.
* **Wasserwechsel:** der Filter hat keine Frisch- oder Abwasseranschlüsse. Eine [Wasserwechsel-Steuerung](water_change.md)
  an einer Kammer oder dem Pumpenkopf (oder mit ihren Leitungen Frischwasser raus und Abwasser rein bis zu einem davon)
  wechselt das Wasser aller Aquarien des Filters und füllt die mit [Niveausensor](level_sensor.md) nach.
* [Wasser im Aquarium](water_system.md): Beispielaufbauten mit einem Filter für mehrere Aquarien und einem zentralen
  Technikraum.

**Wichtig für alte Welten:** Jeder Multiblock-Filter braucht in jedem seiner Aquarien einen **Ansaug- und einen
Auslassschutz**, auch Filter, die gebaut wurden, bevor es Schutzaufsätze gab. Bis sie eingebaut sind, **filtert der Filter
nicht** (rote Notiz in seinem Fenster und im Aquariummenü). Server können mit `features.pipes.filterLines = false` beim alten
Weg bleiben.

<SubPages icons={true} />

## Bezug

Herstellung:

<RecipesFor id="bettacraft:filter_chamber" />
<RecipesFor id="bettacraft:filter_pump_head" />
<RecipesFor id="bettacraft:filter_inlet" />
<RecipesFor id="bettacraft:filter_outlet" />
