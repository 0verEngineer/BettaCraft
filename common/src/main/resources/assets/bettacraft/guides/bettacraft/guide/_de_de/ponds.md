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
| **Offenes Gewässer** | das Wasser erreicht ein Biom des Meeres, eines Flusses oder eines Strandes (`#bettacraft:open_waters`): kein Teich, die Pflege ruht. Trennst du es ab, ist es wieder ein Teich; seine Werte bleiben erhalten. |
| **Zu groß** | mehr als `ponds.maxWaterBlocks` Wasserblöcke (Vorgabe 1024): die Pflege ruht, bis er kleiner ist |
| **Kein Wasser** | die Pumpe berührt kein Wasser |
| **Zweite Pumpe** | eine andere Teichpumpe am selben Wasser steuert ihn (die unterste); diese Pumpe tut nichts |

![Offenes Gewässer (der Teich reicht an einen Fluss) und ein zu großer Teich: in beiden ruht die Pflege](images/pond_open.png)

## Das Wasser eines Teichs

* Die **Temperatur** folgt der Luft: dem Biom, der Tageszeit und mit Serene Seasons der Jahreszeit. Viel Wasser ändert seine
  Temperatur langsam (`ponds.temperatureTauDays`). Tropische Fische wie Bettas brauchen in einem kalten Teich einen **Heizer**:
  Außenfilter mit Heizern an den Rohren der Pumpe heizen den Teich auf seine Zieltemperatur.
* **Regen und Sonne:** Regen auf die offene Oberfläche füllt den **Wasserstand** auf und verdünnt Salz, Abfall und Nitrat; Sonne
  und Wärme lassen ihn verdunsten (was gelöst ist, bleibt zurück). Der Wasserstand ist ein Anteil des gegrabenen Wassers; es
  kommen keine Wasserblöcke dazu und keine weg. Unter `ponds.lowLevelBelow` % ist das Wasser schlecht für die Tiere.
* **Frost:** unter 0 °C **friert** die offene Oberfläche **zu** (echtes Eis auf dem Wasser); unter dem Eis bleibt das Wasser
  flüssig, aber es kommt kein Sauerstoff hinein. Ein beheizter Teich taut wieder auf.
* **Wasserqualität und Nitrat:** die Tiere verschmutzen das Wasser; die Pumpe selbst, Außenfilter, die offene Oberfläche und
  die **Pflanzen** reinigen es. Eine Wasserwechsel-Steuerung an den Leitungen der Pumpe wechselt Wasser in ihrem Abstand.
* **Sauerstoff:** von der offenen Oberfläche, Luftpumpen und Filtern; warmes Wasser und viele Tiere verbrauchen mehr. Pflanzen
  machen in der Sonne Sauerstoff.
* **Salz:** ein Rechtsklick auf die Pumpe mit **Meersalz** (beim Schleichen: der ganze Stapel) oder einer Salzwasserflasche
  ergibt einen Salzwasserteich. Regen verdünnt ihn, Verdunstung macht ihn salziger. Süßwasserfische bekommen darin einen
  Salzschock, Meeresfische brauchen ihn.

Mit `features.ponds.nature = false` gibt es kein Wetter: jeder Teich behält `ponds.mildTemperature` und seinen Wasserstand.

![Zwei Winterteiche: der ohne Heizer ist zugefroren, der beheizte bleibt offen](images/pond_winter.png)

![Ein tropischer Teich, beheizt von einem Heizfilter an den Rohren: Bettas, Danios und Guppys zwischen Aquarienpflanzen und einem Lotos](images/pond_tropical.png)

![Ein Salzwasserteich: Garibaldis und Clownfische zwischen Korallen](images/pond_salt.png)

## Tiere

Bettas, Beifische, Zwergkrallenfrösche, Axolotl und die Fische von Minecraft und anderen Mods im Wasser des Teichs sind seine
Bewohner. Sie bleiben in der Welt (sie verschwinden nicht) und haben ihre Bedürfnisse wie im Becken: Futter, Temperatur, Wasser,
Sauerstoff, Salz und Platz (`ponds.blocksPerFish` Wasserblöcke je erwachsenem Fisch). Tiere eines Beckens bleiben die des Beckens.

* **Füttern:** wirf Futter ins Wasser: die Fische, die es fressen, nehmen es, die hungrigsten zuerst. Ein Futterautomat auf
  einem Block direkt über dem offenen Wasser füttert den Teich zu seinen Futterzeiten.
* **Zucht** (`features.ponds.breeding`): ein fittes Paar bei seiner Zuchttemperatur wird über die Tage bereit (schneller
  zwischen Pflanzen), und die Jungen schlüpfen sofort zwischen den Pflanzen; die Genetik ist die der Beckenzucht.
* Die Ansaugung der Pumpe saugt ab und zu Jungfische an; ein **Ansaugschutz** (Rechtsklick mit ihm auf die Pumpe) schützt sie.

## Technik über Rohre

Mit `features.ponds.devices` arbeiten die Geräte an den Rohren der Pumpe für den Teich (ein Gerät, das die Pumpe oder ein Rohr
ihrer Leitungen berührt): **Außenfilter** (Reinigung, Heizer, Kühler, Ansaugschutz), **Luftpumpen**, Wasserquellen am Ende einer
Leitung (Reservoirs, Tanks anderer Mods; Wasserpumpen drücken Wasser hinein), die den Wasserstand auffüllen, die
**Wasserwechsel-Steuerung** und ein **Niveausensor** direkt an der Pumpe, der sein Redstone-Signal gibt, solange der Teich unter
seinem Ziel steht. Siehe [Rohre](equipment/pipes.md) und das [Wassersystem](equipment/water_system.md).

## In diesem Kapitel

<SubPages icons={true} />
