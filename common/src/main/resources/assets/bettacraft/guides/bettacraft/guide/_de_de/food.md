---
navigation:
  title: Futter und Lebendfutter
  icon: bettacraft:betta_pellets
  position: 90
item_ids:
  - bettacraft:swamp_water_bottle
  - bettacraft:mosquito_larvae
  - bettacraft:betta_pellets
---

# Futter und Lebendfutter

Bettas brauchen mindestens **einmal am Tag** Futter. Hungrig ist ein Fisch einen Tag nach seiner letzten Mahlzeit, nach
7 Tagen ohne Futter wird er krank (siehe [Gesundheit](bettas/health.md)).

## Die Futterkette

<Row>
  <ItemImage id="minecraft:glass_bottle" scale="2" />
  <ItemImage id="bettacraft:swamp_water_bottle" scale="2" />
  <ItemImage id="bettacraft:mosquito_larvae" scale="2" />
  <ItemImage id="bettacraft:betta_pellets" scale="2" />
</Row>

1. **Sumpfwasser:** Wende eine Glasflasche auf Wasser in einem Sumpf an. Ob Wasser als Sumpfwasser zählt, entscheidet
   das Biom des angeklickten Wasserblocks. Du bekommst eine <ItemLink id="bettacraft:swamp_water_bottle" />;
   manchmal kommt etwas [Wasserlinse](plants/floating_plants.md) mit.
2. **Mückenlarven:** Erhitze die Flasche im Ofen, Räucherofen oder am Lagerfeuer, dann schlüpfen die Larven, oder
   züchte sie in einem [Larvenbottich](food/live_food.md). Beim
   Abbauen von Schlamm im Sumpf fallen manchmal auch <ItemLink id="bettacraft:mosquito_larvae" /> heraus, wenn du eine leere
   Glasflasche für sie dabeihast.
3. **Betta-Pellets:** ein Eiweiß (roher Fisch, Meeresfrüchte, Würmer, Insekten, ein Ei …), ein Lebendfutter (Mückenlarven, Würmer, Heimchen, Fruchtfliegen, Tubifex, Daphnien, Artemia), Knochenmehl und getrockneter Seetang ergeben 8: ohne Fisch, zwei Mückenlarven reichen
   <ItemLink id="bettacraft:betta_pellets" />.

| Futter | Füttert | Besonderheit |
|---|---|---|
| Betta-Pellets | bis zu 4 Tiere | Alltagsfutter ab Juvenil |
| Mückenlarven | bis zu 4 Tiere | Lebendfutter: Ein Zuchtpaar kommt doppelt so schnell in Stimmung |
| [Tubifex](food/tubifex_dish.md) | bis zu 4 Tiere | Lebendfutter: konditioniert doppelt so lange wie das übrige |
| [Daphnien](food/daphnia_barrel.md) | bis zu 4 Tiere | Lebendfutter, auch für Beifische, Frösche und Seepferdchen |
| [Flockenfutter](food/food_variety.md) | bis zu 4 Tiere | schwimmt: Lieblingsfutter der Fische im freien Wasser, erreicht die Bodenfische kaum |
| [Granulatfutter](food/food_variety.md) | bis zu 4 Tiere | sinkt: die Bodenfische bekommen ihren Anteil |
| [Frostfutter](food/food_variety.md) | bis zu 4 Tiere | wird wie Lebendfutter gefressen, hält sich; Lieblingsfutter von Bettas, Bodenfischen und Seepferdchen |
| [Garnelenfutter](food/food_variety.md) | die Kleintiere | nur Garnelen, Krebse und Schnecken fressen es |
| [Infusorien, Artemia-Nauplien](food/fry_food.md) | 20 Jungfische | nur für Jungfische |

**Portionen:** Ein Futter-Item (ein Pellet, eine Portion Lebendfutter, Flocken, Granulat, Frostfutter) sind 4 Portionen,
Jungfischfutter 20. Jedes Tier, das das Futter frisst, bekommt eine Portion: Bettas, Beifische, Zwergkrallenfrösche,
Terrarientiere und die Tiere anderer Mods. Ein Futterautomat oder der Aquarianer nimmt so viele Items, wie hungrige Mäuler
da sind (ein Item je 4); ein Rechtsklick von Hand wirft ein Item hinein.

* Die **Bettas fressen zuerst**, die hungrigsten zuerst; dann die Beifische, die Frösche, die Kaulquappen und die
  Plankton-Larven, die Terrarientiere und die Tiere anderer Mods.
* Die **Kleintiere** eines Beckens (Garnelen, Krebse, Schnecken, Einsiedlerkrebse) zählen zusammen als ein Maul, ebenso die
  **Kaulquappen** und die **Plankton-Larven** eines Riffbeckens.
* **Reste sinken ab:** Die Putzkolonne eines Terrariums und die Kleintiere fressen, was sonst keiner genommen hat (haben die
  anderen alles gefressen, bekommen die Kleintiere die Krümel).

Die [Futtermaschine](food/food_maker.md) stellt Pellets, Flocken, Granulat, Futtertabletten, Staubfutter, Garnelenfutter
und Frostfutter aus Vanilla-Zutaten her. Verschiedene Futter passen unterschiedlich gut zu den Arten, und
**abwechslungsreiches Futter** hilft den Fischen, sich schneller zu erholen (siehe [Futtervielfalt](food/food_variety.md)).

## Futtergrößen

Nicht jedes Futter passt in jedes Maul (Einstellung <Setting key="features.foodVariety.foodSizes"/>):

* **Würmer und Maden** (die Würmer anderer Mods,<Tech> Item-Tag `#bettacraft:food_size/large`</Tech>) sind zu groß für Bettas, kleine Fische,
  Zwergkrallenfrösche, Kaulquappen und die Kleintiere. Nur die [großen Fische](big_tanks.md), die Terrarientiere und die Tiere
  anderer Mods fressen sie.
* Das **feinste Futter** (Infusorien, Rädertierchen, Artemia-Nauplien, Phytoplankton und Aufzuchtpulver<Tech>, `#bettacraft:food_size/tiny`</Tech>)
  macht einen großen Fisch oder ein Terrarientier nicht satt; Jungfische, Garnelen und die kleinen Fische nehmen es.

## Futter anderer Mods

Fischfutter und Würmer anderer Mods zählen als unser Futter, wenn die Mod installiert ist (alles über Item-Tags, keine Mod ist nötig):

<IfMod id="fishofthieves">

* **Fish of Thieves:** Regenwürmer, Maden und Egel sind Lebendfutter (groß); sie gehen auch in den [Larvenbottich](food/larva_tub.md)
  und als Eiweiß in Futtergranulat.

</IfMod>

<IfMod id="aquaculture">

* **Aquaculture:** der Wurm ist Lebendfutter (groß), Larvenbottich-Material und Granulat-Eiweiß; sein rohes Fischfilet ergibt Pellets.

</IfMod>

<IfMod id="actuallyadditions">

* **Actually Additions:** der Wurm ist Lebendfutter (groß), Larvenbottich-Material und Granulat-Eiweiß.

</IfMod>

<IfMod id="betterfishtanks">

* **Better Fish Tanks:** die rohe Minigarnele ist Lebendfutter, die Pelletmischung Alltagsfutter.

</IfMod>

<IfMod id="fintastic">

* **Fintastic:** seine Fischfutter sind Alltagsfutter; Ruderfußkrebse sind feinstes Futter.

</IfMod>

## Füttern

* **Von Hand:** Rechtsklicke das Aquarium mit dem Futter. Die Futterteilchen sinken ab und die Bettas schwimmen hin. Die
  hungrigsten Fische fressen zuerst. Frisst niemand im Aquarium dieses Futter, bekommst du eine Meldung und behältst es.
* **Automatisch:** Ein [Futterautomat](equipment/feeder.md) auf dem Aquarium füttert 1- bis 3-mal am Tag. Die Tiere
  mögen Lebendfutter lieber: der Automat gibt zuerst Lebendfutter und den Rest nur denen, die noch nichts bekommen haben.
  Seine Plätze wechseln sich ab, so geben mehrere Futtersorten darin Abwechslung.
* **Lebendfutter durch Rohre:** Eine [Lebendfutter-Pumpe](food/live_food_pump.md) neben einer Zuchtanlage pumpt nach
  Zeitplan Lebendfutter in die Becken.

Überfüttern schadet den Fischen nicht, aber ein Fisch, der innerhalb eines halben Tages wieder Futter bekommt, war nicht
hungrig: Seine Portion verrottet im Wasser, wenn die Kleintiere sie nicht fressen (siehe [Wasserqualität](aquarium/water_quality.md)).

## In diesem Kapitel

<SubPages icons={true} />

## Bezug

* <ItemLink id="bettacraft:swamp_water_bottle" />: **Glasflasche** mit Wasser gefüllt in Sümpfen.
* <ItemLink id="bettacraft:mosquito_larvae" />: **Schlamm abbauen** in Sümpfen: 4 % pro Block, mit einer leeren Glasflasche im Inventar.
* <ItemLink id="bettacraft:betta_pellets" />: **[Aquarianer](getting_started/aquarist.md)** (Neuling): 8 für 1 Smaragd; eins von etwa 4 in diesem Angebot (Einstellung <Setting key="features.sources.aquaristVillager"/>).
* <ItemLink id="bettacraft:betta_pellets" />: **[Futtermaschine](food/food_maker.md)**: 1 × <ItemLink id="bettacraft:mosquito_larvae" /> + 1 × <ItemLink id="minecraft:wheat" /> + 1 × <ItemLink id="minecraft:dried_kelp" /> → 12.

Herstellung:

<RecipesFor id="bettacraft:mosquito_larvae" />
<RecipesFor id="bettacraft:betta_pellets" />
