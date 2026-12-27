---
navigation:
  title: Bettas
  icon: bettacraft:betta_bucket
  position: 40
item_ids:
  - bettacraft:betta_bucket
  - bettacraft:betta_spawn_egg
---

# Bettas

Bettas (*Betta splendens*) sind kleine Labyrinthfische aus den Reisfeldern und Sümpfen Südostasiens. In Bettacraft sind
sie echte Tiere mit Genen, Geschlecht, sechs Lebensstufen und Bedürfnissen.

<GameScene zoom="5" interactive={true}>
  <Entity id="bettacraft:betta" x="1.2" y="0.5" z="0.5" rotationY="90" data="{betta:{schema:3,sex:male,stage:adult,genome:{finform:[halfmoon,halfmoon],fin_length:[short,short],pectoral:[normal,normal],body_color:[white,white],fin_color:[white,white],pattern:[koi,koi],pattern_color:[red,red],iridescence:[high,high],iridescence_color:[royal_blue,royal_blue]}}}" />
  <Entity id="bettacraft:betta" x="2.4" y="0.5" z="0.5" rotationY="90" data="{betta:{schema:3,sex:male,stage:adult,genome:{finform:[halfmoon,halfmoon],fin_length:[long,long],pectoral:[normal,normal],body_color:[navy,navy],fin_color:[mustard,mustard],pattern:[none,none],pattern_color:[black,black],iridescence:[high,high],iridescence_color:[royal_blue,royal_blue]}}}" />
  <Entity id="bettacraft:betta" x="3.6" y="0.5" z="0.5" rotationY="90" data="{betta:{schema:3,sex:female,stage:adult,genome:{finform:[crowntail,crowntail],fin_length:[long,long],pectoral:[normal,normal],body_color:[royal_blue,royal_blue],fin_color:[red,red],pattern:[butterfly,butterfly],pattern_color:[white,white],iridescence:[low,low],iridescence_color:[steel,steel]}}}" />
</GameScene>

## Wilde Bettas

Wilde Bettas erscheinen im Wasser von Sumpf-Biomen<Tech> (Biom-Tag `#bettacraft:betta_spawn_biomes`, der `#c:is_swamp`
enthält)</Tech>. Sie tragen die Gene der Wildform: kurze Flossen, Rundschwanz und gedeckte Farben. In der Natur haben sie keine
Bedürfnisse und kämpfen nicht.

Die meisten wilden Bettas sind *Betta splendens*; manche sind seine wilden Verwandten [Betta imbellis](bettas/betta_imbellis.md)
(etwa 15 %) und [Betta smaragdina](bettas/betta_smaragdina.md) (etwa 10 %, Config <Setting key="features.bettas.wildSpecies"/>). Alle kreuzen sich
untereinander zu fruchtbaren Hybriden.

## Fangen

* **Wassereimer:** Rechtsklick auf den Fisch. Du bekommst einen <ItemLink id="bettacraft:betta_bucket" />.
* **Fischtüte:** Rechtsklick mit einer leeren <ItemLink id="bettacraft:fish_bag" /> auf den Fisch. Eine Tüte fasst
  einen Fisch und 100 mB Wasser und funktioniert für jedes kleine Wassertier. Sie ist wiederverwendbar; leere Tüten
  stapeln sich bis 16.

Das Rezept der Fischtüte wechselt auf Plastik, wenn eine Mod mit Plastikplatten installiert ist (mehr Tüten pro
Rezept):

Der Tooltip von Eimer und Tüte zeigt Typ, Geschlecht, Farben, Muster und Schimmer des Fisches. Auf ein
[Aquarium](aquarium/inhabitants.md) angewendet setzt du den Fisch ein, auf Wasser lässt du ihn frei.

## Männchen und Weibchen

Männchen haben lange, bunte Flossen. Weibchen haben kürzere Flossen, sind etwas blasser und zeigen in Zuchtstimmung
senkrechte Querstreifen. Das Geschlecht steht als ♂ und ♀ im Aquarium-Menü und in Jade.

## Größe

Bettas gibt es in zwei Größen, die der Server für alle einstellt (Server-Config <Setting key="sizes.betta"/>): **Normal** (Standard)
oder **Groß** (`LARGE`), die Größe von Bettacraft vor 1.28 (Normal ist 0,77 davon, ein erwachsenes Männchen mit
Schwanz etwa einen halben Block lang). Fisch und Hitbox ändern sich zusammen, jedes Lebensstadium im Verhältnis, sofort
und ohne Neustart. Es ist nur das Aussehen: Besatz, Zucht und die Daten der Fische bleiben gleich, man kann also beliebig
hin- und herschalten.

![Dasselbe Becken in Normal (links) und Groß (rechts)](images/betta_sizes.png)

## Verhalten

Nachts im dunklen Becken ruht ein Betta knapp unter der Oberfläche, auf der Betta-Hängematte oder einem Blatt, wenn es eines gibt, und wird blasser; ein hungriger bettelt vor dir an der Scheibe. Mehr: [Verhalten der Tiere](aquarium/animal_behaviour.md).

## Bezug

* **Wild** in Sümpfen, in Gruppen von 1–2 (Spawn-Gewicht 8).
* **[Zucht](bettas/breeding.md)**: Schaumnest, Eier und Jungfische im Aquarium.

Die Biome von Biome-Mods zählen mit ([Biom-Tags](settings.md)).

## In diesem Kapitel

<SubPages icons={true} />
