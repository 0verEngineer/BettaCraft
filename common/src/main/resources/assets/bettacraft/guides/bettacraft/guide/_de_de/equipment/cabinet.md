---
navigation:
  title: Schrank
  icon: bettacraft:cabinet
  parent: equipment.md
  position: 80
item_ids:
  - bettacraft:cabinet
---

# Aquariumschrank

![Schränke aus verschiedenen Hölzern mit Aquarien](../images/cabinets.png)

Der <ItemLink id="bettacraft:cabinet" /> ist ein Unterbau für das Aquarium aus **jedem Holz**: fünf Bretter einer Sorte
(auch aus anderen Mods), drei Holzstufen und eine Holztruhe. Der Schrank bekommt das Aussehen seiner Bretter.

* Nebeneinander stehende Schränke, die in dieselbe Richtung zeigen, verbinden sich zu einem langen Schrank mit
  durchgehender Arbeitsplatte, und auch nach hinten: eine ganze Fläche unter einem großen Becken wird ein Unterschrank
  (siehe unten).
* **Filterplatz:** Lege einen [Außenfilter](filters.md) hinein. Ein Schrank direkt unter dem Aquarium zählt dann als
  angeschlossener Außenfilter; der Schlauch läuft an der Wand seiner **Auslass-Seite** hoch (siehe unten; an der
  Rückwand, wenn du keine andere wählst).
* **Zwei Heizstab-Plätze:** [Heizstäbe](heaters.md) oder [Kühler](coolers.md) darin heizen oder kühlen das Aquarium
  darüber. Die Schränke unter einem Aquarium (seine Schrank-Gruppe, siehe unten) fassen **2 Heizstäbe oder Kühler je
  Außenfilter** in ihnen: ein Filter in der Gruppe gibt zwei Plätze, drei Filter sechs, kein Filter keinen. Die Plätze gehören
  der ganzen Gruppe: die zwei eines Filters dürfen auch in einem Schrank ohne Filter sitzen. Ein Heizstab-Platz, für den die
  Gruppe keinen Platz hat, ist **ausgegraut** (sein Tooltip sagt, wie viele Plätze belegt sind). Nimmst du einen Filter heraus
  und die Gruppe hat mehr Heizstäbe als Plätze, kommt der Überschuss ins **Lager** seines Schranks (ist es voll, fällt er vor
  dem Schrank heraus). Ein Filter, der aus einer älteren Welt noch Heizstäbe trägt, gibt sie beim Einsetzen an den Schrank ab
  (soweit Plätze frei sind).
* **Luftpumpen-Platz:** Eine [Luftpumpe](air_pump.md) im Schrank treibt die Ausströmer und Schwammfilter des Aquariums
  darüber an, wie eine daneben; ihr eigener Luftschlauch läuft an der Wand der
  Auslass-Seite hoch ins Becken, mit oder ohne Filter im Schrank; neben dem Filterschlauch, wenn es einen gibt. Jedes Gerät zeichnet
  nur seine eigenen Leitungen: ein Filterplatz ohne Filter hat keinen Schlauch, ein leerer Schrank gar keinen.
* **Neun Lagerplätze** für Futter und anderes. Trichter können sie benutzen, und der [Futterautomat](feeder.md) auf dem
  Aquarium nimmt Futter aus den Schränken darunter.
* Abgebaut droppt der Schrank seinen Inhalt wie eine Truhe und behält sein Holz, seine Auslass-Seite und seine Front.

## Alle Schränke unter einem Becken

![Das Menü von sechs Schränken unter einem Becken: die Gruppen-Leiste mit Luftpumpen, Technikbecken und Heizstäben, die Liste mit Filtern, Auslass-Seiten und Lager](../images/cabinet_group_menu.png)

**Alle Schränke direkt unter einem Becken gehören zu einer Gruppe**, egal in welcher Form: eine gerade Reihe, ein L, ein
Ring mit normalen Blöcken dazwischen, Schränke in verschiedene Richtungen oder aus verschiedenen Hölzern. Schränke unter
keinem Becken bleiben für sich, und die Schränke zweier Becken sind zwei Gruppen, auch wo sie sich berühren.

* **Ein Menü für alle:** Rechtsklick auf irgendeinen Schrank der Gruppe, und das Menü listet **jeden Schrank** auf, eine
  Zeile pro Schrank (bei mehr als drei mit dem Mausrad oder dem Balken scrollen): seine Nummer, sein **Filterplatz**, die
  **Auslass-Seite** dieses Filters und seine **neun Lagerplätze**. Über dieses eine Menü kannst du mehrere Filter einsetzen.
  Shift-Klick legt Gegenstände zuerst auf die Stapel der Gruppe, dann in den ersten freien Platz irgendeines Schranks; ein
  Filter kommt in den ersten freien Filterplatz.
* **Die Gruppen-Leiste** über der Liste enthält die **Luftpumpen**, **Technikbecken** und **Heizstäbe / Kühler** aller
  Schränke der Gruppe, fünf Schränke auf einmal (die Pfeile zeigen die nächsten; mit der Maus über einem Platz siehst du,
  zu welchem Schrank er gehört). Die erste Zeile hat die Luftpumpen-Plätze, dann die Technikbecken-Plätze (der kleine Knopf
  neben einem Technikbecken öffnet seine Kammern), die zweite Zeile zwei Heizstab-Plätze pro Schrank. Shift-Klick legt eine
  Luftpumpe, einen Heizstab, Kühler oder ein Technikbecken in den ersten freien Platz der Gruppe, die gezeigten zuerst.
  Heizstab-Plätze, für die die Gruppe keinen freien Platz hat (2 je Außenfilter), sind ausgegraut.
* **Der gewählte Schrank:** Die Zeile ganz oben zeigt die **Leistung** des Filters des Schranks, den du angeklickt hast
  (seine Zeile ist hervorgehoben), seine Create-Welle und oben rechts seine Front. Ein Klick auf die Nummer einer anderen
  Zeile zeigt dort diesen Schrank.
* Jeder Schrank behält seine eigenen Plätze: abgebaut droppt ein Schrank nur seinen eigenen Inhalt (das Menü schließt
  sich), die anderen behalten ihren. Ältere Welten behalten alles, wo es war.
* Neben dem gewählten Schrank zeigt das Menü, wie viele Filter der Gruppe einen [Ansaugschutz](intake_sponge.md) haben (zum
  Beispiel **2/3**). Rechtsklick mit einem Ansaugschutz auf **irgendeinen** Schrank der Gruppe setzt ihn auf den nächsten
  Filter ohne einen (zuerst den des angeklickten Schranks); ein Heizstab oder Kühler auf einem Schrank kommt in einen freien
  Heizstab-Platz der Gruppe (zuerst den des angeklickten Schranks). Ohne freien Platz wird er mit einer Meldung abgelehnt,
  und das Menü öffnet sich.
* Das Overlay (Jade, WTHIT, The One Probe) zeigt auf jedem Schrank die ganze Gruppe: Filter, Heizstäbe, die Heizstab-Plätze
  (belegt / 2 je Filter), Lager und Ansaugschutz.

## Unter dem ganzen Becken

![Ein 10 × 5 Becken auf einer ganzen Fläche aus Schränken von vorne und von hinten, und ein Ring aus Schränken um Stein](../images/cabinet_area.png)

Schränke verbinden sich auch **nach hinten**, so steht selbst ein 10 × 5 Becken auf einem durchgehenden Unterschrank:

* Die **vordere Reihe** zeigt die Fronten (Schubladen an den Enden, Türen dazwischen), die Seiten der äußeren Schränke
  die glatten Seitenwände. Jeder Schrank, vor dem ein anderer steht (die hinteren Reihen und das Innere der Fläche), ist
  ein glatter Korpus: keine Türen, Deckplatte und Seiten gehen durch.
* Du kannst die ganze Fläche aus Schränken bauen (bei 4 × 4 auch die inneren vier) oder nur einen **Ring** aus Schränken
  mit **normalen Blöcken in der Mitte** (billiger): von außen sieht es trotzdem aus wie aus einem Stück.
* Ein Schrank, den du an die Seite, Rückseite oder Front eines anderen setzt, übernimmt **dessen Ausrichtung**, so kannst
  du die Fläche von jeder Seite aus bauen. Auf den Boden gesetzt schaut er wie bisher zu dir.
* Die Einstellung <Setting key="features.equipment.cabinetArea"/> schaltet das ab: Schränke verbinden sich dann nur links und rechts,
  und jeder zeigt seine Front.

**Ein größerer Energiespeicher.** Mit Stromkosten (siehe [Strom](power.md)) fügt jeder Schrankblock unter einem Becken
dem einen Energiespeicher des Beckens 20.000 FE hinzu (<Setting key="power.storePerCabinet"/>), ebenso jeder daran angebaute Schrank,
der unter keinem anderen Becken steht (ein angebauter Schrank zwischen zwei Becken gehört zum näheren). Die
[Kurbel](crank.md) an jedem dieser Schränke lädt diesen Speicher. Federn, die Schränke älterer Welten aufgezogen hatten,
gehen in den Speicher. Die Einstellung <Setting key="features.power.cabinetSharedSpring"/> lässt nur die Schränke direkt unter dem
Becken zählen.

## Fronten

![Schrankreihen von einem bis zwölf Blöcken mit ihren Fronten](../images/cabinet_fronts.png)

Eine Reihe nebeneinander stehender Schränke (in dieselbe Richtung) zeigt **eine Front** statt zwei schmaler Türen auf
jedem Block:

* **1 Block:** die zwei Türen wie immer. **2 Blöcke:** eine Doppeltür.
* **Ab 3 Blöcken:** ein **Schubladenblock an beiden Enden** und dazwischen **Doppeltüren** über je zwei Blöcke. Eine
  ungerade Reihe bekommt in der Mitte eine **Einzeltür** mit seitlichem Griff (bei 5, 9, 13 … Blöcken mit einem
  Schubladenblock auf jeder Seite, damit die Reihe symmetrisch bleibt).
* Die Fronten folgen der Reihe von selbst, wenn du einen Schrank setzt, abbaust oder drehst, bei Reihen bis 32 Blöcke
  (längere Reihen bekommen durchgehend Doppeltüren). Zwei Reihen, die sich an einer Ecke treffen, behalten ihre eigenen
  Fronten.

![Das Schrank-Menü mit den Knöpfen Front und Fugen](../images/cabinet_front_menu.png)

Das Schrank-Menü zeigt die **Energie** im Speicher des Beckens, das der Filter des Schranks versorgt (mit einem Balken): der Filter speichert selbst keine Energie, was in ihn hineinfließt, geht in
diesen Speicher, und alle Geräte des Beckens ziehen von dort (siehe [Strom](power.md)).

Der Knopf **„Schrankfront: Automatisch“** oben rechts im Schrank-Menü legt die Front des gewählten Schranks fest:
**Auto** (aus der Reihe, Standard), **Doppeltür, linker Flügel**, **Doppeltür, rechter Flügel**, **Einzeltür**,
**Schubladen** oder **zwei Türen (alt)**. Klick: nächste, Schleichen + Klick: vorige. Der kleine Knopf daneben schaltet
die dünnen **dunklen Fugen** zwischen Türen und Schubladen (standardmäßig an; aus: nur Bretter). Abgebaut und neu gesetzt
behält der Schrank beides (sein Item zeigt es an). Schränke aus älteren Welten werden zu Auto mit Fugen. Die Einstellung
<Setting key="features.equipment.cabinetFronts"/> schaltet die Fronten ab: Dann zeigt jeder Schrank wie bisher seine zwei Türen, und die
Knöpfe sind ausgeblendet (die Einstellungen bleiben erhalten).

## Auslass-Seite

![Die vier Auslass-Seiten: hinten, links, rechts und vorne](../images/cabinet_outlets.png)

Der Knopf **„Auslass: hinten“** in der Zeile eines Schranks wählt die Beckenwand, an der der Schlauch **des Filters in
diesem Schrank** hochgeht, von der Schranktür aus gesehen: **hinten** (Standard), **links**, **rechts** oder **vorne**
(unüblich, geht aber). Jeder Filter hat seine eigene Seite, auch mehrere Filter unter einem großen Becken: stell jede in
ihrer Zeile ein. In einem Schrank ohne Filter und ohne Luftpumpe ist der Knopf ausgegraut (die Seite bleibt für ein
später eingesetztes Gerät gespeichert). Klick: nächste Seite, Schleichen + Klick: vorige.

* Schlauch, Auslass, Wasserstrahl und Blasen wandern an diese Wand.
* Die **Strömung** kommt von dort: Schwimmpflanzen treiben vom Auslass weg, und vor ihm strömt das Wasser stärker als im
  übrigen Becken (bis fast doppelt so stark wie die Strömung des Beckens, über acht Blöcke schwächer werdend).
  [Seepferdchen](../saltwater/seahorses.md) dort leiden früher unter der Strömung, also den Auslass auf die andere Seite
  ihrer Haltepunkte legen; Korallen vor ihm bekommen mehr Strömung (gut für Acropora, zu viel für Scheibenanemonen).
* Abgebaut und neu gesetzt behält der Schrank die Seite (sein Item zeigt sie an). Schränke aus älteren Welten bleiben an
  der Rückwand. Die Einstellung <Setting key="features.equipment.cabinetOutletSide"/> schaltet den Knopf ab (dann nutzt jeder Schrank die Rückwand,
  und die Strömung ist wieder gleichmäßig).

## Create-Welle

Mit **Create** nimmt ein Schrank eine drehende Welle, die das Aquarium darüber mit Strom versorgt, wie ein
[Antriebsadapter](drive_adapter.md): der Knopf mit dem Wellen-Symbol links vom Filterplatz wählt die Seite (**keine**,
hinten, links, rechts, vorne oder unten; Klick: nächste, Schleichen + Klick: vorige), ein Messingflansch markiert sie.
Eine Welle, ein Zahnrad oder Getriebe dort lädt den Energiespeicher des Beckens und kostet Stress im Netz von Create. Der Schrank behält die Seite auf seinem Item. Server können das
abschalten (<Setting key="features.compat.create.cabinetDrive"/>) oder nur einige Seiten erlauben (<Setting key="createDrive.cabinetSides"/>).

## Steinschränke

![Schränke aus verschiedenen Steinen mit Aquarien](../images/cabinets_stone.png)

Ein Schrank lässt sich auch aus **Stein** bauen: fünf Blöcke einer Steinart, drei **Stufen derselben Steinart** und eine
Holztruhe (Steinziegel mit Steinziegelstufen, Sandstein mit Sandsteinstufen …). Jede Steinart mit eigenen Stufen geht:
Stein, Bruchstein, Granit, Diorit, Andesit, Tiefenschiefer, Tuffstein, Schwarzstein, Sandstein, Ziegel, Netherziegel,
Quarz, Terrakotta mit Stufen und die Steine anderer Mods. Metall- und Kupferblöcke, Glas, Purpur, Endstein, Prismarin,
Beton und Schlammziegel gehen nicht.

<Recipe id="bettacraft:stone_cabinet" />

* Der Steinschrank sieht aus wie sein Stein und kann dasselbe wie ein Holzschrank (Filter, Heizstäbe, Lager,
  verbundene Arbeitsplatte).
* Er wird abgebaut wie sein Stein: mit der **Spitzhacke** (mit der Hand droppt nur sein Inhalt), so hart und so
  explosionsfest wie der Stein.
* Modpacks können Steine hinzufügen und welche ausschließen<Tech> (die Item-Tags `#bettacraft:cabinet_stones` und
  `#bettacraft:cabinet_excluded`)</Tech>. Die Einstellung <Setting key="features.equipment.stoneCabinets"/> schaltet das Steinrezept ab.

## Bezug

Herstellung:

<RecipesFor id="bettacraft:cabinet" />
