---
navigation:
  title: Amphibien und Reptilien
  icon: bettacraft:dart_frog_spawn_egg
  parent: terrarium.md
  position: 60
item_ids:
  - bettacraft:frog_eggs
---

# Amphibien und Reptilien

Neben den Schildkröten leben fünf weitere Terrarientiere in den Becken: zwei Frösche, zwei Geckos und eine Schlange. Sie
brauchen dieselben Klimawerte wie die Schildkröten (Luft, Luftfeuchte, UV, Sonnenplatz, Land), bewegen sich aber auf ihre
eigene Art: die Frösche **hüpfen**, der Hornfrosch **sitzt eingegraben** im Boden, der Kronengecko **klettert am Glas**
und die Kornnatter **schlängelt** sich. Alle reisen in einer [Terrarienbox](../terrarium.md) (Rechtsklick mit einer
leeren <ItemLink id="bettacraft:terrarium_box" /> auf das Tier).

| Tier | Becken | Luft, Luftfeuchte | Futter | Zucht |
|---|---|---|---|---|
| [Pfeilgiftfrösche](dart_frog.md) (drei Arten) | Paludarium, viel Land | 21-28 °C, 75-100 % | Fruchtfliegen | Eier auf Moos, Laub oder Erde; Kaulquappen ins Wasser |
| [Schmuckhornfrosch](horned_frog.md) | feuchtes Terrarium | 23-30 °C, 60-95 % | Heimchen | keine im Becken |
| [Leopardgecko](leopard_gecko.md) | trockenes Terrarium, Sonnenplatz | 24-33 °C, 20-55 % | Heimchen | zwei Eier, Geschlecht nach Temperatur |
| [Kronengecko](crested_gecko.md) | Terrarium mit Höhe | 19-27 °C, 55-95 % | Obst, Heimchen, Fruchtfliegen | zwei Eier |
| [Kornnatter](corn_snake.md) | trockenes Terrarium, Sonnenplatz, 8 Blöcke | 21-31 °C, 35-70 % | ein Beutetier pro Woche | Eier; Winterstarre bei Kälte |

Ihr Futter: [Futterinsekten](feeder_insects.md) (Heimchen und Fruchtfliegen aus Zuchten), weiches Obst für den Kronengecko
und rohes Kaninchen oder Huhn für die Schlange.

## Wie sie sich bewegen

Sie leben wie die echten Tiere, in der Welt wie im Becken (Schalter <Setting key="features.visuals.livelyMovement"/>):

* **Ihre eigenen Zeiten.** Außerhalb davon ruhen sie mehr und länger, und die, die sich verstecken, gehen **in Deckung**: im
  Becken in eine Höhle oder unter einen Überhang der Deko, in der Welt unter Blätter oder ein Dach.
* **Ein ruhiges Tempo mit kurzen schnellen Phasen:** die Schlange schnellt vor, die Echsen sprinten los, die Frösche hüpfen in
  schnellen Folgen.
* **Die Einrichtung:** die Schlange und die Geckos **klettern** auf Steine, Wurzeln und Äste der Deko (Kanten bis fast einen
  Block hoch), die Pfeilgiftfrösche sitzen oben auf **Blättern** und Pflanzen, und Schildkröten und Echsen sonnen sich unter
  dem [Wärmestrahler](basking_lamp.md).
* **Wenn sie still sitzen**, tun sie etwas: die Kornnatter **stellt den Kopf auf** und **züngelt** (ab und zu auch beim
  Kriechen) und liegt beim Ruhen **eingerollt**; Echsen sehen sich um, strecken sich hoch und wedeln mit der Schwanzspitze;
  Frösche sehen sich um und **rufen** (die Kehle pumpt); Schildkröten sehen sich um und strecken den Hals.

| Tier | Aktiv | Tempo | Klettert, versteckt sich |
|---|---|---|---|
| Kornnatter | Dämmerung, Nacht | ruhig, schnellt vor | klettert auf Steine und Äste, versteckt sich tagsüber |
| Leopardgecko | nachts | bedächtig, sprintet | niedrige Steine, versteckt sich tagsüber |
| Kronengecko | nachts | langsam, sprunghaft | die Scheibe, Äste und Blätter |
| Pfeilgiftfrösche | tagsüber | schnelle Sprünge | sitzen auf Blättern, nachts unter den Blättern |
| Schmuckhornfrosch | nachts | sitzt eingegraben, schnellt vor | eingegraben im Boden |
| Schildkröten | tagsüber (die Moschusschildkröte nachts) | langsam, im Wasser schneller | verstecken sich in Höhlen, sonnen sich |

![Die Kornnatter mit aufgestelltem Kopf und eingerollt, ein Leopardgecko, der sich streckt, ein Terrarium mit Stein und Überhang](../images/herps_moves.png)

In der Welt sonnen sie sich außerdem an hellen Tagen, und die kleinen, scheuen laufen vor einem Spieler davon, der zu nah
kommt. Mit dem Schalter aus bewegen sie sich wie vorher (1.43). Derselbe Schalter lässt **Fische** ab und zu davonflitzen und
nachts mehr ruhen und **Krebse** tagsüber in ihren Verstecken bleiben.

**Klettern in der Welt** (Schalter <Setting key="features.visuals.worldClimbing"/>): Schildkröten, der Leopardgecko und die Kornnatter steigen
eine 1 Block hohe Stufe hoch, statt zu springen (eine Schildkröte krabbelt mit erhobenem Vorderkörper hinauf, Echsen und
Schlange liegen flach an der Wand), der **Kronengecko** klettert ganze Wände hoch (Stämme, Felsen, Hauswände) bis oben und
darüber, ab und zu nur ein Stück, hält sich dort eine Weile fest und kommt wieder herunter, und der **Schlammspringer** klettert
genauso an Wurzeln und Stämmen (Holz, Mangrovenwurzeln). Die Frösche hüpfen weiter hinauf.

**Über die Kante** (Schalter <Setting key="features.visuals.snakeOnSteps"/>): eine **Kornnatter** auf einer Stufe oder einem Felsen legt den
Körper über die Kante: Kopf und Vorderkörper liegen schon flach oben, ein Stück hängt an der Wand, der Rest liegt noch am Boden,
und der Knick wandert beim Klettern am Körper entlang (hinunter umgekehrt), in der Welt wie im Terrarium. Geckos und Frösche
kippen an der Oberkante einer Wand über die Kante, statt über sie hinaus in die Luft zu ragen.

![Eine Schmuckschildkröte und ein Leopardgecko an einer Stufe, ein Kronengecko hoch an einer Wand, eine Garnele an einem Stein unter Wasser](../images/world_climbing.png)

## Zucht

Ein ausgewachsenes, gefüttertes Weibchen (zwei Tage), ohne schädliches Problem und mit wenig Stress, und ein ausgewachsenes
Männchen derselben Art legen Eier auf dem Land wie die Schildkröten ([Schildkrötenzucht](turtle_breeding.md)): Das Weibchen
läuft zu einem Nistplatz und legt dort.

* **Pfeilgiftfrösche** legen ein kleines Gelege aus Gallerte mit dunklen Embryonen (3-6 Eier) auf **Moos, Laub oder Erde**
 <Tech> (`#bettacraft:frog_nest_ground`)</Tech>. Nur Frösche **derselben Art** paaren sich (die drei Arten kreuzen sich nicht). Die Jungen
  schlüpfen als **Kaulquappen** und kommen direkt ins Wasser (ein Paludarium ohne Wasser: sie sterben). Eine Kaulquappe
  schwimmt, frisst Pellets oder Jungfischfutter und wird bei 40 % ihres Wachstums zum Fröschchen; dann klettert sie an Land.
* **Geckos** legen zwei Eier in Sand oder Erde. Beim **Leopardgecko** bestimmt die Temperatur das Geschlecht, mit Weibchen
  an beiden Enden: kühle Nester (26-29 °C) geben **Weibchen**, etwa 32-33 °C meist **Männchen**, sehr heiße Nester (ab
  35 °C) wieder Weibchen. Beim Kronengecko ist das Geschlecht genetisch (halb und halb).
* Die **Kornnatter** legt 4-8 Eier in Sand oder Erde; ihr Geschlecht ist genetisch.
* Der **Hornfrosch** züchtet nicht im Becken: In Gefangenschaft laicht er nur nach einer nachgestellten Regenzeit und mit
  Hormonen.

Die Eier entwickeln sich mit der Wärme des Bodens ([Heizmatten](heat_mat.md)); der Klima-Reiter zeigt sie. Morphe: Ab und zu
zeigt ein Schlüpfling von Leopardgecko, Kronengecko oder Kornnatter einen eigenen Zucht-Morph (4 %; das Logbuch nennt ihn).
Die Besatzgrenzen zählen jedes Jungtier wie die Schlüpflinge der Schildkröten.

## Wild

| Tier | Wo |
|---|---|
| Pfeilgiftfrösche, Kronengecko | auf dem Boden von Dschungeln |
| Hornfrosch | Savannen und trockenes Buschland, selten Sümpfe |
| Leopardgecko | Wüsten und Tafelberge<Tech> (`#bettacraft:arid_lands`)</Tech> |
| Kornnatter | Wälder und Ebenen<Tech> (`#bettacraft:snake_lands`)</Tech> |

Sie spawnen auf Erde, Sand oder Terrakotta bei Tageslicht (auch unter dem Laub des Dschungels, nicht in Höhlen), höchstens
zwei einer Art in der Nähe; die wilden sind die Wildform (die Morphe sind gezüchtet). Schalter: <Setting key="features.terrariums.wildHerps"/>.

## Einstellungen

Common-Config: <Setting key="features.terrariums.herps"/> (aus: keine kommen ins Becken), <Setting key="features.terrariums.herpBreeding"/>, <Setting key="features.terrariums.wildHerps"/>. Brutgeschwindigkeit,
Tage zwischen den Gelegen und Winterstarre sind die der Schildkröten (<Setting key="terrarium.*"/>).
