---
navigation:
  title: Futtermaschine
  icon: bettacraft:food_maker
  parent: food.md
  position: 30
item_ids:
  - bettacraft:food_maker
---

# Futtermaschine

<ItemImage id="bettacraft:food_maker" scale="2" />

![Eine Futtermaschine mit ihrer Kurbel neben einem Aquarium](../images/food_maker.png)

Die Futtermaschine stellt Fischfutter in **Portionen** aus Vanilla-Zutaten und Lebendfutter her. Lege die Zutaten in
ihre vier Eingänge; nach einer Portion (10 Sekunden) liegt das Futter in der Ausgabe.

![Das Fenster der Futtermaschine](../images/food_maker_menu.png)

* **Produkt:** mit **\<** und **\>** wählen oder auf **Automatisch** lassen: dann macht sie das Rezept mit den meisten
  Zutaten, die in den Eingängen liegen (Fisch, Weizen, Seetang und Zucker geben Flocken, keine Pellets).
* **Feder:** Ohne Strom läuft sie mit einer Feder. Ein Rechtsklick mit der [Kurbel](../equipment/crank.md) zieht sie auf
  (Taste halten): bei jedem Klick dreht sich die Kurbel um eine Vierteldrehung und die Ratsche klickt. Etwa fünf Sekunden
  füllen sie, und eine volle Feder arbeitet **einen Spieltag** lang (<Setting key="foodMaking.springTicks"/>). Der Balken links zeigt, wie
  viel noch übrig ist.
* **FE:** Solange Stromkosten an sind (<Setting key="power.costs"/> `EASY` oder `HARD`),
  braucht sie beim Arbeiten <Setting key="foodMaking.makerFePerTick"/> FE pro Tick; der Balken zeigt die gespeicherte FE. Fehlt FE, läuft
  sie mit ihrer Feder (die Messinganzeige daneben), also auch ohne Stromerzeuger.
* Ein Redstone-Signal pausiert sie. Ein Komparator liest, wie voll die Ausgabe ist.

| Futter | Portion | Zutaten |
|---|---|---|
| Betta-Pellets | 12 | ein Eiweiß (roher Fisch, Meeresfrüchte, Würmer, Insekten, Tubifex, Daphnien, Artemia, ein Ei<Tech>, `#bettacraft:food_protein`</Tech>), Weizen, getrockneter Seetang |
| [Flockenfutter](food_variety.md) | 12 | ein Eiweiß, Weizen, Seetang, Zucker |
| [Granulatfutter](food_variety.md) | 12 | ein Eiweiß (Spinnenauge, roher Fisch, Würmer, Mückenlarven oder Artemia-Nauplien<Tech>, `#bettacraft:granule_protein`</Tech>), 2 Weizen, getrockneter Seetang |
| Futtertabletten | 8 | 2 getrockneter Seetang, ein Gemüse (Karotte, Kürbis, Melone, Rote Bete) oder 4 Pflanzenreste, Weizen |
| [Garnelenfutter](food_variety.md) | 8 | Seetang, ein Gemüse oder 4 Pflanzenreste, Knochenmehl |
| [Staubfutter](fry_food.md) | 8 | Ei, Weizen |
| [Frostfutter](food_variety.md) | 4 | 4 Mückenlarven, Artemia-Nauplien oder Daphnien und Eis (auch Packeis, Blaueis, Schnee) |

Die Rezepte sind Daten<Tech> (`bettacraft:food_maker`)</Tech>, Modpacks können eigene hinzufügen; JEI, REI und EMI zeigen sie.

## Rezeptanzeige

![Die JEI-Seite der Algentabletten mit dem + neben dem Rezept](../images/food_maker_jei.png)

Öffne die Futtermaschine, such ein Futter in **JEI**, **REI** oder **EMI** und drück das **+** seines Rezepts: Die Zutaten
gehen aus deinem Inventar **in der Menge des Rezepts** in die Eingänge (2 getrockneter Seetang für die Algentabletten), und
die Futtermaschine **wählt dieses Rezept** als Produkt, macht also das Angeklickte, auch wenn vorher ein anderes Produkt
gewählt war. Mit **Umschalt** legt es so viele Portionen hinein, wie in einen Stapel passen. Was in den Eingängen lag, geht
zurück in dein Inventar. Ein **rotes +** (die fehlenden Felder markiert) heißt: Eine Zutat fehlt. **Fast Craft Book** füllt
die Futtermaschine genauso aus seinem Buch. Das **+** lässt sich abschalten (<Setting key="features.compat.recipeTransfer"/>).

## Automatisierung

Trichter, Rohre anderer Mods und die Lager-Mods nutzen die Maschine ohne besondere Einrichtung: Gegenstände gehen von
allen Seiten in die Eingänge und nur das Futter kommt aus der Ausgabe. Ein **Export-Bus** oder Interface von **AE2** und
ein **Import-Bus** oder der **Importer und Exporter von Refined Storage** befüllen und leeren sie; steht sie auf
Automatisch, muss ein Verarbeitungsmuster nur die Zutaten hineinlegen. Der [Futterautomat](../equipment/feeder.md) und der
[Vorratsbehälter](../equipment/reservoir.md) funktionieren mit diesen Mods genauso.

## Bezug

Herstellung:

<RecipesFor id="bettacraft:food_maker" />
