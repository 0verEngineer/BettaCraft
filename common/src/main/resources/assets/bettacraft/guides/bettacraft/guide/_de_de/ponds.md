---
navigation:
  title: Teiche
  icon: bettacraft:pond_pump
  position: 78
feature: ponds.enabled
---

# Teiche

<GameScene zoom="3" interactive={true}>
  <Block id="minecraft:stone" x="0" />
  <Block id="minecraft:water" x="1" />
  <Block id="minecraft:water" x="2" />
  <Block id="minecraft:stone" x="3" />
  <Block id="bettacraft:pond_pump" x="0" y="1" p:facing="west" />
  <Block id="minecraft:water" x="1" y="1" />
  <Block id="minecraft:water" x="2" y="1" />
  <Block id="minecraft:lily_pad" x="2" y="2" />
</GameScene>

Ein Teich ist Wasser, das du selbst gegraben und gefüllt hast, außerhalb jedes Beckens, mit der Pflege eines Beckens: sein
Wasser hat **Temperatur, Qualität, Nitrat, Sauerstoff und Salz**, und die Tiere darin werden versorgt wie im Aquarium.
Alles bleibt 1:1 in der Welt: die Fische schwimmen im echten Wasser, die Pflanzen wachsen auf seinem Grund und am Ufer.

![Ein Gartenteich des Schaukastens: Koi, Goldfische und Shubunkin zwischen Seerosen, Rohrkolben, Schilf und Schwertlilien](images/pond_garden.png)

## Einen Teich anlegen

1. Grabe ein Loch und fülle es mit Wasser (Quell- oder Fließwasser; wassergeloggte Blöcke wie Seegras zählen mit).
2. Stelle eine [Teichpumpe](ponds/pond_pump.md) **an seinen Rand**, sodass sie das Wasser berührt.
3. Die Pumpe sieht sich alles Wasser an, das mit ihr zusammenhängt (alle 5 Sekunden und sofort, wenn sich ein Block neben
   ihr ändert). Ein Rechtsklick öffnet das **Teich-Menü** und zeigt, was sie gefunden hat (siehe [Teichpumpe](ponds/pond_pump.md)).

Was die Pumpe finden kann:

| Status | Bedeutung |
|---|---|
| **Teich** | ein arbeitender Teich: seine Pflege läuft |
| **Offenes Gewässer** | das Wasser erreicht ein Biom des Meeres, eines Flusses oder eines Strandes<Tech> (`#bettacraft:open_waters`)</Tech>: kein Teich, die Pflege ruht. Trennst du es ab, ist es wieder ein Teich; seine Werte bleiben erhalten. |
| **Zu groß** | mehr als <Setting key="ponds.maxWaterBlocks"/> Wasserblöcke (Vorgabe 1024): die Pflege ruht, bis er kleiner ist |
| **Kein Wasser** | die Pumpe berührt kein Wasser |
| **Zweite Pumpe** | eine andere Teichpumpe am selben Wasser steuert ihn (die unterste); diese Pumpe tut nichts |

![Offenes Gewässer (der Teich reicht an einen Fluss) und ein zu großer Teich: in beiden ruht die Pflege](images/pond_open.png)

## Das Wasser eines Teichs

* Die **Temperatur** folgt der Luft: dem Biom, der Tageszeit und mit Serene Seasons der Jahreszeit. Viel Wasser ändert seine
  Temperatur langsam (<Setting key="ponds.temperatureTauDays"/>). Tropische Fische wie Bettas brauchen in einem kalten Teich einen **Heizer**:
  die [Teichheizer und Teichkühler](ponds/pond_heater.md) (je 256 Wasserblöcke), Segmente eines **Multiblock-Filters** an der
  Pumpe, heizen oder kühlen den Teich auf seine Zieltemperatur (höchstens sechs je Filter; die kleinen, mittleren und großen
  Heizstäbe tun für einen Teich nichts).
* **Regen und Sonne:** Regen auf die offene Oberfläche füllt den **Wasserstand** auf und verdünnt Salz, Abfall und Nitrat; Sonne
  und Wärme lassen ihn verdunsten (was gelöst ist, bleibt zurück). Der Wasserstand ist ein Anteil des gegrabenen Wassers; es
  kommen keine Wasserblöcke dazu und keine weg. Unter <Setting key="ponds.lowLevelBelow"/> % ist das Wasser schlecht für die Tiere.
* **Frost:** unter 0 °C **friert** die offene Oberfläche **zu** (echtes Eis auf dem Wasser); unter dem Eis bleibt das Wasser
  flüssig, aber es kommt kein Sauerstoff hinein. Ein beheizter Teich taut wieder auf. Schwimmende [Teichpflanzen](plants/pond_plants.md)
  an der Oberfläche lösen sich beim Zufrieren als Items.
* **Wasserqualität und Nitrat:** die Tiere verschmutzen das Wasser; die Pumpe selbst, ein Multiblock-Filter, die offene
  Oberfläche und die **Pflanzen** reinigen es. Ein kleiner Teich mit wenigen Fischen kommt eine Weile ohne Filter aus: ein Teich
  von 6 x 6 x 2 mit vier kleinen Fischen hält ohne Filter etwa sieben Wochen gutes Wasser (mit einem Multiblock-Filter aus zwei
  Kammern fast viermal so lange); Regen und Wasserwechsel frischen es auf. Eine Wasserwechsel-Steuerung an den Leitungen der Pumpe wechselt Wasser in ihrem Abstand.
* **Sauerstoff:** von der offenen Oberfläche, Luftpumpen und Filtern; warmes Wasser und viele Tiere verbrauchen mehr. Pflanzen
  machen in der Sonne Sauerstoff.
* **Salz:** ein Rechtsklick auf die Pumpe mit **Meersalz** (beim Schleichen: der ganze Stapel) oder einer Salzwasserflasche
  ergibt einen Salzwasserteich. Regen verdünnt ihn, Verdunstung macht ihn salziger. Süßwasserfische bekommen darin einen
  Salzschock, Meeresfische brauchen ihn.

Mit `features.ponds.nature = false` gibt es kein Wetter: jeder Teich behält <Setting key="ponds.mildTemperature"/> und seinen Wasserstand.

![Zwei Winterteiche: der ohne Heizer ist zugefroren, der beheizte bleibt offen](images/pond_winter.png)

![Ein tropischer Teich, beheizt von den Teichheizern seines Multiblock-Filters: Bettas, Danios und Guppys zwischen Aquarienpflanzen und einem Lotos](images/pond_tropical.png)

![Ein Salzwasserteich: Garibaldis und Clownfische zwischen Korallen](images/pond_salt.png)

## Tiere

Bettas, Beifische, Zwergkrallenfrösche, Axolotl und die Fische von Minecraft und anderen Mods im Wasser des Teichs sind seine
Bewohner. Sie bleiben in der Welt (sie verschwinden nicht) und haben ihre Bedürfnisse wie im Becken: Futter, Temperatur, Wasser,
Sauerstoff, Salz und Platz (<Setting key="ponds.blocksPerFish"/> Wasserblöcke je erwachsenem Fisch). Tiere eines Beckens bleiben die des Beckens.
Im Wasser eines laufenden Teichs und auf seiner Oberfläche spawnt nichts von selbst (kein wilder Kabeljau, Tintenfisch,
Ertrunkener oder Räuber anderer Mods; Spawn-Eier, Eimer, Wannen, Beutel, Zucht und Spawner wirken weiter;
<Setting key="ponds.blockNaturalSpawns"/>).

* **Füttern:** wirf Futter ins Wasser: die Fische, die es fressen, nehmen es, die hungrigsten zuerst. Ein Futterautomat auf
  einem Block direkt über dem offenen Wasser füttert den Teich zu seinen Futterzeiten.
* **Zucht** (<Setting key="features.ponds.breeding"/>): ein fittes Paar bei seiner Zuchttemperatur wird über die Tage bereit (schneller
  zwischen Pflanzen), und die Jungen schlüpfen sofort zwischen den Pflanzen; die Genetik ist die der Beckenzucht. Der Tierreiter
  des Teichmenüs listet die Tiere nach Arten; ein Klick auf eine Art zeigt ihre **Bestandsgrenze**, wie im
  [Beckenmenü](aquarium/menu.md) (<Setting key="features.breeding.populationLimit"/>).
* Die Ansaugung der Pumpe saugt ab und zu Jungfische an; ein **Ansaugschutz** (Rechtsklick mit ihm auf die Pumpe) schützt sie.

## Aquarienpflanzen und Korallen im Teich

Mit <Setting key="features.ponds.aquaticPlants"/> wachsen die Aquarienpflanzen und Korallen von Bettacraft auch in einem Teich, nicht nur im
[Innenraum](interior.md) eines Beckens.

* **Pflanzen:** Rechtsklick auf den **Boden eines laufenden Teichs** (einen Teich, den die [Teichpumpe](ponds/pond_pump.md)
  gefunden hat, Status *Teich*) mit der Pflanze oder Koralle. Sie wird zu einem Block der Welt, einem **Steckling**, der klein
  anfängt. Außerhalb eines Teichs wird die Pflanze weiter abgelehnt (sie wächst nur im Innenraum eines Beckens).
* **Wo:** Der Boden muss fest sein. Wurzelnde Pflanzen wollen ein Pflanzsubstrat (Kies, Sand, Erde ...), Aufsitzerpflanzen wie
  Javafarn, Anubias und Bucephalandra nur Stein, Stämme und ähnliche Hartscape; Moose und Korallen nehmen jeden festen Grund.
  Eine Meldung sagt, was fehlt.
* **Wasser:** Süßwasserpflanzen wachsen nur in einem **Süßwasserteich** (ein Salzteich lehnt sie mit einer Meldung ab),
  Korallen nur in einem **Salzwasserteich** (25 bis 42 ppt; ein Süßwasserteich sagt, dass er Salz braucht). Siehe
  [Salzwasser](saltwater/water.md).
* **Wachsen:** Der Steckling wächst in etwa der halben Zeit, die die Pflanze im Becken braucht, zu ihrer vollen Gestalt, und die
  sich ausbreitenden Arten (Stängelpflanzen, Bodendecker, Vallisnerien, die Cryptocorynen, Polypen) setzen junge Pflanzen neben
  sich, nicht wo es eng ist. Das Tempo bestimmt der Teich: sein **Licht** an der Pflanze, die **Wassertemperatur**, die
  **Wasserqualität** und bei Korallen Salz und Wärme. Ein zugefrorener Teich ruht.
* **Abbauen** einer gepflanzten Pflanze oder Koralle gibt die Pflanze zurück (das Item ihrer Art).

![Eine gepflanzte Aquarienpflanze auf dem Boden eines Teichs](images/pond_aquatic_plants.png)

![Eine Koralle, in einen Salzwasserteich gepflanzt](images/pond_corals.png)

Die Pflanzen der Gartenteiche selbst (Seerosen, Schilf, Rohrkolben) sind die [Teichpflanzen](plants/pond_plants.md), die Übersicht
der Aquarienpflanzen ist [Pflanzen](plants.md).

## Technik über Rohre

Mit <Setting key="features.ponds.devices"/> arbeiten die Geräte an den Rohren der Pumpe für den Teich (ein Gerät, das die Pumpe oder ein Rohr
ihrer Leitungen berührt): ein **[Multiblock-Filter](equipment/multiblock_filter.md)** (seine Reinigung und seine
Teichheizer- und Teichkühler-Segmente; Zulauf **und** Rücklauf müssen beide zum Teich gehören, siehe die
[Teichpumpe](ponds/pond_pump.md)), **Luftpumpen**, Wasserquellen am Ende einer
Leitung (Reservoirs, Tanks anderer Mods; Wasserpumpen drücken Wasser hinein), die den Wasserstand auffüllen, die
**Wasserwechsel-Steuerung** und ein **Niveausensor** direkt an der Pumpe, der sein Redstone-Signal gibt, solange der Teich unter
seinem Ziel steht. Siehe [Rohre](equipment/pipes.md) und das [Wassersystem](equipment/water_system.md).

Die Seiten der Pumpe haben **Rollen** (einfache Leitung, zum Filter, vom Filter, Wasserspiel): damit kann der Multiblock-Filter
**abseits des Teichs** an Rohren stehen (siehe [Teichpumpe](ponds/pond_pump.md)). Die [Wasserspiele](ponds/water_features.md)
(Wasserspeier, Wasserfallstein, Springbrunnen) plätschern in den Teich und bringen etwas Sauerstoff.

**Teiche filtert der Multiblock-Filter.** Ein Außenfilter ist für ein Becken gemacht: an den Leitungen einer Teichpumpe tut er
**nichts** (keine Reinigung, seine Heizer und Kühler wirken nicht). Das Logbuch des Teichs sagt es einmal, der Reiter Technik des
Teichmenüs und die Overlays der Pumpe und des Filters sagen es ebenfalls; ein so gebauter Filter von früher (Bettacraft 1.60)
bleibt stehen.

* Ein Multiblock-Filter reinigt in einem Teich <Setting key="ponds.multiblockFilterFactor"/>-mal (Vorgabe 3) die Wasserblöcke seiner Medien
  (ein Teich ist dünner besetzt als ein Becken, seine Oberfläche und Pflanzen helfen mit): zwei Keramikkammern halten 144
  Wasserblöcke sauber, ein voller Filter mit 16 Keramikkammern 1152, genug für den größten Teich. Ein Filter kann zugleich Becken
  versorgen: seine Reinigung und seine Teichheizer werden nach dem Wasser geteilt.
* Sein Pumpenkopf zeigt in seinem Fenster die Teiche, für die er läuft (Anteil, Reinigung, Heizung).

![Der Multiblock-Filter des Tropenteichs auf seiner Pumpe: Einlass auf der Pumpe, Kammern über dem Wasser, der Auslass in den Teich](images/pond_filter_screen.png)

## In diesem Kapitel

<SubPages icons={true} />
