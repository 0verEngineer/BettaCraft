---
navigation:
  title: Daphnien-Fass
  icon: bettacraft:daphnia_barrel
  parent: food/live_food.md
  position: 40
item_ids:
  - bettacraft:daphnia_barrel
  - bettacraft:daphnia
  - bettacraft:green_water_culture
  - bettacraft:green_water_bottle
---

# Daphnien-Fass

<Row>
  <ItemImage id="bettacraft:daphnia_barrel" scale="2" />
  <ItemImage id="bettacraft:daphnia" scale="2" />
  <ItemImage id="bettacraft:green_water_bottle" scale="2" />
</Row>

**Daphnien** (Wasserflöhe) sind Lebendfutter für Bettas, Beifische, Zwergkrallenfrösche und Seepferdchen. Das Daphnien-Fass
hält eine Kultur davon, ohne Fische darin.

1. Mit **Wasser** füllen: mindestens 2 Eimer (2000 mB), es fasst 4000; Rohre füllen es auch.
2. Die Kultur mit ein paar **Daphnien** starten: eine Flasche Sumpfwasser bringt manchmal welche mit
   (<Setting key="liveFood.bottleDaphniaChance"/>); sie kommen in eine zweite leere Glasflasche, die du dabeihast, ohne eine schwimmen sie davon.
   (zum Abfüllen von Sumpfwasser schleichen; 12 %). Außerdem: das Netz an stillem Süßwasser (eine leere Flasche dabei), ab und zu eine
   Flasche Fluss- oder Teichwasser, der Aquaristik-Dorfbewohner (Experte) und der Wandernde Händler (Einstellung
   <Setting key="features.liveFood.wildStarters"/>).
3. Mit **Hefe** oder **Grünwasser** füttern (<Tech>`#bettacraft:daphnia_food`; </Tech>Grünwasser nährt mehr). Hefe: ein brauner Pilz und
   Zucker geben 8. Grünwasser: Sumpfwasser mit Knochenmehl ergibt einen Grünwasser-Ansatz, der nach einem Tag im Licht grün wird
   (klares Wasser mit Knochenmehl geht auch und braucht anderthalb Tage; auch
   [auf einem Block hingestellt](culture_jars.md)). Von Hand behältst du die leere
   Flasche, aus einem Trichter bleibt sie für die Ernte im Fass.
4. Es braucht **Licht** 9 oder mehr und keine **heiße Sonne**: in einem heißen Biom (Wüste, Savanne, Tafelberge) stirbt
   ein Fass unter freiem Himmel am Tag, also in den Schatten mit einer Lampe stellen. Im Nether ist es immer zu heiß.
5. Gefüttert und beleuchtet füllt es sich in etwa **3 Spieltagen** (<Setting key="liveFood.daphniaDays"/>) und hält dann 16 Portionen
   (<Setting key="liveFood.daphniaRoom"/>).

## Rechtzeitig ernten

Ein volles Fass ist **überbesetzt**. Erntet niemand einen Tag lang (<Setting key="liveFood.crowdedDays"/>), **bricht die Kultur
zusammen** auf wenige Tiere und muss neu wachsen. Mit dem **Kescher** ernten (bis zu 4 Portionen), mit einem Trichter
darunter oder mit einer [Lebendfutter-Pumpe](live_food_pump.md), die deine Becken von selbst füttert; ein paar bleiben
immer für die Kultur.

Daphnien werden in **Glasflaschen** abgefüllt, eine je Portion. Das Fass behält die leeren Flaschen von Grünwasser und
Daphnien im Glas und die, die du hineingibst (Rechtsklick mit Flaschen, im Schleichen der ganze Stapel, oder Trichter und
Rohr; bis zu 16); ein Trichter darunter und die Pumpe nehmen nur so viele Portionen, wie Flaschen darin sind (die Pumpe
gibt die Flasche zurück). Der Kescher nimmt zuerst die Flaschen des Fasses, dann die leeren Flaschen in deinem Inventar;
ohne eine fängt er nichts.

Rechtsklick mit leerer Hand zeigt Wasser, Kultur, Futter, fertige Portionen und Flaschen; ein Komparator liest ab, wie voll es ist.

## Bezug

* <ItemLink id="bettacraft:daphnia" />: **Glasflasche** mit Wasser gefüllt in Sümpfen: 12 % pro Flasche, zusätzlich zum Wasser (in eine zweite leere Glasflasche, die du dabeihast).
* <ItemLink id="bettacraft:daphnia" />: **Glasflasche** mit Wasser gefüllt neben Wasser: 2 % pro Flasche, zusätzlich zum Wasser (in eine zweite leere Glasflasche, die du dabeihast).
* <ItemLink id="bettacraft:daphnia" />: **[Kescher](../equipment/tank_net.md)** neben Wasser: 10 % pro Schwung (etwa 1 von 10 Schwüngen) (Einstellung <Setting key="features.liveFood.wildStarters"/>).
* <ItemLink id="bettacraft:daphnia" />: **Fahrender Händler** (seltene Angebote): 2 für 3 Smaragde (Einstellung <Setting key="features.liveFood.wildStarters"/>).
* <ItemLink id="bettacraft:daphnia" />: **[Aquarianer](../getting_started/aquarist.md)** (Experte): 2 für 3 Smaragde; eins von etwa 2 in diesem Angebot (Einstellung <Setting key="features.liveFood.wildStarters"/>).
* <ItemLink id="bettacraft:green_water_culture" />: **[Aquarianer](../getting_started/aquarist.md)** (Experte): 1 für 3 Smaragde; eins von etwa 4 in diesem Angebot (Einstellung <Setting key="features.sources.aquaristVillager"/>).

Herstellung:

<RecipesFor id="bettacraft:daphnia_barrel" />
<RecipesFor id="bettacraft:green_water_culture" />
