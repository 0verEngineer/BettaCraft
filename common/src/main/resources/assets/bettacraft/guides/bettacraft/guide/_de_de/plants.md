---
navigation:
  title: Pflanzen
  icon: bettacraft:java_fern
  position: 80
---

# Pflanzen

![Ein bepflanztes Aquarium von außen](images/aquatic_plants.png)

Aquarienpflanzen wachsen im [Innenraum](interior.md) eines Aquariums. Gepflanzt wird ein **Steckling**, kleiner als
ein Block, und im Lauf der Tage wächst daraus eine Pflanze aus vielen Blöcken: Wedel, Blätter, Stängel, Blattbänder. Im
Aquarium sieht man sie als Teil der Miniatur hinter dem Glas. Jede Pflanze sieht etwas anders aus.
Kelp, Seegras, Korallen und die Wasserpflanzen anderer Mods wirken im Innenraum ebenfalls, ohne zu wachsen: siehe
[Pflanzen anderer Mods](plants/foreign_plants.md).
Über dem Wasser eines feuchten Paludariums wachsen sie in ihrer **emersen Form**, mit halber Geschwindigkeit; das Land selbst hat
eigene [Terrarienpflanzen](terrarium/plants.md).

## Im Teich

Aquarienpflanzen und Korallen lassen sich auch ins Wasser eines **Teichs** pflanzen (ein Gewässer, das eine Teichpumpe betreut):
die Pflanze auf den Grund des Teichs setzen, dort wächst sie als Block der Welt, ein Steckling zuerst klein, dann zu ihrer vollen
Gestalt; die sich ausbreitenden Arten (Stängelpflanzen, Bodendecker, Vallisnerien, die Cryptocorynen, Polypen) setzen junge
Pflanzen neben sich. Das Tempo bestimmt der Teich: sein Tageslicht, Wassertemperatur und Wasserqualität, und sein Salz:
Süßwasserpflanzen nur in Süßwasserteichen, Korallen nur in Salzwasserteichen (25–42 ppt). Außerhalb eines Teichs wachsen sie nur
im Innenraum; abgebaut gibt eine gepflanzte ihre Pflanze zurück. Die Pflanzen der Gartenteiche selbst sind die
[Teichpflanzen](plants/pond_plants.md). Config: <Setting key="features.ponds.aquaticPlants"/>.

## Wild in der Welt

![Wilde Aquarien- und Schwimmpflanzen in einem Sumpftümpel](images/wild_plants.png)

Jede Aquarienpflanze und jede Schwimmpflanze wächst auch wild, in kleinen Gruppen in den Gewässern ihrer Herkunft (neue
Chunks):

| Gewässer | Wächst dort |
|---|---|
| Dschungelgewässer | Anubias, Bucephalandra und Javafarn auf Steinen und versunkenen Wurzeln, die Cryptocorynen, Schwertpflanzen, Hygrophila pinnatifida, Aponogeton, roter Tigerlotus, selten Pogostemon und Rotala wallichii; Muschelblume, Schwimmfarn, Rote Wurzelflosse |
| Sümpfe | Stängelpflanzen (Ludwigia, Limnophila, Bacopa, Rotala, selten die roten und Starklicht-Arten), Bodendecker (Marsilea, Staurogyne, selten Monte Carlo und HC Cuba), grüner und roter Tigerlotus; Wasserlinse, Schwimmfarn, Froschbiss, Hornkraut, schwimmendes Riccia |
| Flüsse | Vallisneria, Sagittaria, Nadelsimse, Javamoos, Christmasmoos und Flammenmoos, Amazonas-Schwertpflanze, Riccia |
| Mangrovensümpfe | die Cryptocorynen, Javafarn und Javamoos; Wasserlinse, Muschelblume, Schwimmfarn, Froschbiss, Rote Wurzelflosse |
| Kalte Seen und gefrorene Flüsse | Marimo-Kugeln, Nadelsimse; Hornkraut |
| Üppige Höhlen | Javamoos, Christmasmoos und Flammenmoos auf dem Stein der Tümpel |

Die **Schere** schneidet einen Ableger von einer wilden Pflanze (bei Stängelpflanzen zwei); danach wächst sie etwa einen
Spieltag lang nach. Von Hand abgebaut gibt sie nichts, wie Seegras; mit **Behutsamkeit** bekommt man die ganze Pflanze,
halb ausgewachsen. Schwimmpflanzen liegen wie Seerosenblätter auf ruhigem Wasser: mit der Hand oder der Schere aufsammeln
oder mit dem [Kescher](equipment/tank_net.md) abschöpfen. Starklicht-Pflanzen wachsen nur in flachem Wasser und sind, wie
die Weichwasser-Pflanzen, selten. Config: <Setting key="features.aquaticPlants.wildPlants"/>, <Setting key="spawn.wildPlantFrequency"/>.

![Wilde Bodendecker in einem Tümpel: feine Triebe von HC Cuba, Marsilea, Staurogyne und Nadelsimse, gewachsen und geschnitten](images/wild_carpets.png)

Wilde Bodendecker wachsen als feine Triebe mit Lücken dazwischen, jede Art in ihrer Blattform; wilde Moose bilden runde
Polster auf Stein und Holz, die Mooskugeln liegen als runde Kugeln am Grund.

![Wilde Moose: runde Polster aus Javamoos, Weihnachtsmoos und Riccia, Mooskugeln, gewachsen und geschnitten](images/wild_mosses.png)

## Alle Pflanzen

| | Pflanze | Wuchsform | Licht | Volle Größe |
|---|---|---|---|---|
| <ItemImage id="bettacraft:java_fern" /> | [Javafarn](plants/java_fern.md) | Aufsitzerpflanze (Rhizom) | wenig | etwa 12 Tage |
| <ItemImage id="bettacraft:anubias_nana" /> | [Anubias nana](plants/anubias_nana.md) | Aufsitzerpflanze (Rhizom) | wenig | etwa 25 Tage |
| <ItemImage id="bettacraft:bucephalandra_green_wavy" /> | [Bucephalandra „Green Wavy“](plants/bucephalandra_green_wavy.md) | Aufsitzerpflanze (Rhizom) | wenig | etwa 20 Tage |
| <ItemImage id="bettacraft:bucephalandra_brownie_red" /> | [Bucephalandra „Brownie Red“](plants/bucephalandra_brownie_red.md) | Aufsitzerpflanze (Rhizom) | wenig | etwa 22 Tage |
| <ItemImage id="bettacraft:bucephalandra_blue" /> | [Bucephalandra „Blue“](plants/bucephalandra_blue.md) | Aufsitzerpflanze (Rhizom) | wenig | etwa 22 Tage |
| <ItemImage id="bettacraft:bucephalandra_mini_needle" /> | [Bucephalandra „Mini Needle“](plants/bucephalandra_mini_needle.md) | Aufsitzerpflanze (Rhizom) | wenig | etwa 20 Tage |
| <ItemImage id="bettacraft:java_moss" /> | [Javamoos](plants/java_moss.md) | Moos | wenig | etwa 6 Tage |
| <ItemImage id="bettacraft:cryptocoryne_wendtii_green" /> | [Cryptocoryne wendtii (grün)](plants/cryptocoryne_wendtii_green.md) | Rosettenpflanze | wenig | etwa 9 Tage |
| <ItemImage id="bettacraft:cryptocoryne_wendtii_brown" /> | [Cryptocoryne wendtii (braunrot)](plants/cryptocoryne_wendtii_brown.md) | Rosettenpflanze | mittel | etwa 9 Tage |
| <ItemImage id="bettacraft:cryptocoryne_flamingo" /> | [Cryptocoryne „Flamingo“](plants/cryptocoryne_flamingo.md) | Rosettenpflanze | mittel | etwa 14 Tage |
| <ItemImage id="bettacraft:amazon_sword" /> | [Amazonas-Schwertpflanze](plants/amazon_sword.md) | Rosettenpflanze | mittel | etwa 7 Tage |
| <ItemImage id="bettacraft:rotala_rotundifolia" /> | [Rotala rotundifolia](plants/rotala_rotundifolia.md) | Stängelpflanze | viel | etwa 2,5 Tage |
| <ItemImage id="bettacraft:ludwigia_repens" /> | [Ludwigia repens](plants/ludwigia_repens.md) | Stängelpflanze | mittel | etwa 3 Tage |
| <ItemImage id="bettacraft:alternanthera_reineckii" /> | [Alternanthera reineckii](plants/alternanthera_reineckii.md) | Stängelpflanze | sehr viel | etwa 3,5 Tage |
| <ItemImage id="bettacraft:vallisneria" /> | [Vallisneria](plants/vallisneria.md) | Bänder mit Ausläufern | mittel | etwa 2,5 Tage |
| <ItemImage id="bettacraft:monte_carlo" /> | [Monte Carlo](plants/monte_carlo.md) | Bodendecker | sehr viel | etwa 3 Tage |
| <ItemImage id="bettacraft:red_tiger_lotus" /> | [Roter Tigerlotus](plants/red_tiger_lotus.md) | Knolle mit Schwimmblättern | mittel | etwa 6 Tage |
| <ItemImage id="bettacraft:anubias_nana_petite" /> | [Anubias nana „Petite“](plants/anubias_nana_petite.md) | Aufsitzerpflanze (Rhizom) | wenig | etwa 30 Tage |
| <ItemImage id="bettacraft:anubias_pinto" /> | [Anubias „Pinto“](plants/anubias_pinto.md) | Aufsitzerpflanze (Rhizom) | wenig | etwa 32 Tage |
| <ItemImage id="bettacraft:anubias_white" /> | [Anubias „White“](plants/anubias_white.md) | Aufsitzerpflanze (Rhizom) | mittel | etwa 30 Tage |
| <ItemImage id="bettacraft:anubias_coffeefolia" /> | [Anubias coffeefolia](plants/anubias_coffeefolia.md) | Aufsitzerpflanze (Rhizom) | wenig | etwa 25 Tage |
| <ItemImage id="bettacraft:anubias_barteri_round_leaf" /> | [Anubias barteri „Round Leaf“](plants/anubias_barteri_round_leaf.md) | Aufsitzerpflanze (Rhizom) | wenig | etwa 28 Tage |
| <ItemImage id="bettacraft:bucephalandra_kedagang" /> | [Bucephalandra „Kedagang“](plants/bucephalandra_kedagang.md) | Aufsitzerpflanze (Rhizom) | wenig | etwa 22 Tage |
| <ItemImage id="bettacraft:bucephalandra_theia" /> | [Bucephalandra „Theia“](plants/bucephalandra_theia.md) | Aufsitzerpflanze (Rhizom) | wenig | etwa 20 Tage |
| <ItemImage id="bettacraft:bucephalandra_godzilla" /> | [Bucephalandra „Godzilla“](plants/bucephalandra_godzilla.md) | Aufsitzerpflanze (Rhizom) | wenig | etwa 24 Tage |
| <ItemImage id="bettacraft:bucephalandra_pink_lady" /> | [Bucephalandra „Pink Lady“](plants/bucephalandra_pink_lady.md) | Aufsitzerpflanze (Rhizom) | mittel | etwa 24 Tage |
| <ItemImage id="bettacraft:bucephalandra_mini_pink" /> | [Bucephalandra „Mini Pink“](plants/bucephalandra_mini_pink.md) | Aufsitzerpflanze (Rhizom) | mittel | etwa 22 Tage |
| <ItemImage id="bettacraft:bucephalandra_snow_white" /> | [Bucephalandra „Snow White“](plants/bucephalandra_snow_white.md) | Aufsitzerpflanze (Rhizom) | mittel | etwa 26 Tage |
| <ItemImage id="bettacraft:ludwigia_super_red" /> | [Ludwigia „Super Red“](plants/ludwigia_super_red.md) | Stängelpflanze | viel | etwa 3,5 Tage |
| <ItemImage id="bettacraft:rotala_hra" /> | [Rotala „H'ra“](plants/rotala_hra.md) | Stängelpflanze | viel | etwa 3 Tage |
| <ItemImage id="bettacraft:rotala_wallichii" /> | [Rotala wallichii](plants/rotala_wallichii.md) | Stängelpflanze | sehr viel | etwa 3,5 Tage |
| <ItemImage id="bettacraft:hygrophila_pinnatifida" /> | [Hygrophila pinnatifida](plants/hygrophila_pinnatifida.md) | Stängelpflanze | mittel | etwa 5 Tage |
| <ItemImage id="bettacraft:pogostemon_helferi" /> | [Pogostemon helferi „Downoi“](plants/pogostemon_helferi.md) | Stängelpflanze | viel | etwa 6 Tage |
| <ItemImage id="bettacraft:limnophila_sessiliflora" /> | [Limnophila sessiliflora](plants/limnophila_sessiliflora.md) | Stängelpflanze | mittel | etwa 2,5 Tage |
| <ItemImage id="bettacraft:myriophyllum_red" /> | [Myriophyllum „Red“](plants/myriophyllum_red.md) | Stängelpflanze | viel | etwa 3 Tage |
| <ItemImage id="bettacraft:bacopa_caroliniana" /> | [Bacopa caroliniana](plants/bacopa_caroliniana.md) | Stängelpflanze | mittel | etwa 4 Tage |
| <ItemImage id="bettacraft:hemianthus_callitrichoides" /> | [Hemianthus callitrichoides „Cuba“](plants/hemianthus_callitrichoides.md) | Bodendecker | sehr viel | etwa 4 Tage |
| <ItemImage id="bettacraft:eleocharis_acicularis" /> | [Nadelsimse (Eleocharis)](plants/eleocharis_acicularis.md) | Bodendecker | mittel | etwa 3,5 Tage |
| <ItemImage id="bettacraft:staurogyne_repens" /> | [Staurogyne repens](plants/staurogyne_repens.md) | Bodendecker | mittel | etwa 4,5 Tage |
| <ItemImage id="bettacraft:marsilea_hirsuta" /> | [Kleefarn (Marsilea)](plants/marsilea_hirsuta.md) | Bodendecker | wenig | etwa 6 Tage |
| <ItemImage id="bettacraft:christmas_moss" /> | [Christmas-Moos](plants/christmas_moss.md) | Moos | wenig | etwa 8 Tage |
| <ItemImage id="bettacraft:flame_moss" /> | [Flame-Moos](plants/flame_moss.md) | Moos | wenig | etwa 8 Tage |
| <ItemImage id="bettacraft:riccia_fluitans" /> | [Teichlebermoos (Riccia)](plants/riccia_fluitans.md) | Moos | viel | etwa 4 Tage |
| <ItemImage id="bettacraft:marimo" /> | [Marimo-Kugel](plants/marimo.md) | Moos | wenig | etwa 60 Tage |
| <ItemImage id="bettacraft:echinodorus_red_diamond" /> | [Echinodorus „Red Diamond“](plants/echinodorus_red_diamond.md) | Rosettenpflanze | mittel | etwa 8 Tage |
| <ItemImage id="bettacraft:cryptocoryne_parva" /> | [Cryptocoryne parva](plants/cryptocoryne_parva.md) | Rosettenpflanze | wenig | etwa 16 Tage |
| <ItemImage id="bettacraft:sagittaria_subulata" /> | [Pfeilkraut (Sagittaria subulata)](plants/sagittaria_subulata.md) | Rosettenpflanze | wenig | etwa 4 Tage |
| <ItemImage id="bettacraft:aponogeton_ulvaceus" /> | [Aponogeton ulvaceus](plants/aponogeton_ulvaceus.md) | Knolle mit Schwimmblättern | mittel | etwa 6 Tage |
| <ItemImage id="bettacraft:nymphaea_lotus_green" /> | [Grüner Tigerlotus](plants/nymphaea_lotus_green.md) | Knolle mit Schwimmblättern | mittel | etwa 6 Tage |

## In diesem Kapitel

<SubPages icons={true} />
