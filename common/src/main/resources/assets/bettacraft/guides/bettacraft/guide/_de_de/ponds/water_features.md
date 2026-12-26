---
navigation:
  title: Wasserspiele
  icon: bettacraft:water_spout
  parent: ponds.md
  position: 3
feature: ponds.waterFeatures
item_ids:
  - bettacraft:water_spout
  - bettacraft:waterfall_stone
  - bettacraft:garden_fountain
---

# Wasserspiele

<Row>
  <ItemImage id="bettacraft:water_spout" scale="2" />
  <ItemImage id="bettacraft:waterfall_stone" scale="2" />
  <ItemImage id="bettacraft:garden_fountain" scale="2" />
</Row>

| Block | Was er tut |
|---|---|
| <ItemLink id="bettacraft:water_spout" /> | ein Wasserbogen von der Teichwand in den Teich |
| <ItemLink id="bettacraft:waterfall_stone" /> | Wasser läuft über seine Vorderkante; als Stufen eine Kaskade |
| <ItemLink id="bettacraft:garden_fountain" /> | steht im Teich und sprüht nach oben |

Drei Dekorationen für einen [Teich](../ponds.md), die auch etwas tun: das plätschernde Wasser bringt dem Teich etwas
**Sauerstoff**. Sie bekommen ihr Wasser durch Rohre, von einer Seite der [Teichpumpe](pond_pump.md) oder vom Auslass des
[Multiblock-Filters](../equipment/multiblock_filter.md) des Teichs.

![Ein Teich mit Wasserspeier, Kaskade und Springbrunnen von oben](../images/pond_water_features.png)

## Aufstellen

* **Wasserspeier:** an die Wand am Teichrand setzen; er schaut aus der angeklickten Wand heraus. Ein Rohr an **hinten, oben
  oder unten** anschließen. Sein Bogen landet ein bis zwei Blöcke vor ihm im Teich, höchstens sechs Blöcke unter ihm.
  ![Ein Wasserspeier an der Teichwand](../images/water_spout.png)
* **Wasserfallstein:** ein Rohr an **hinten oder unten** anschließen. Das Wasser läuft über seine Vorderkante. Weitere Steine
  als **Stufen** setzen, jeder einen Block tiefer und einen Block weiter vorn (der nächste darf bis zu vier Blöcke tiefer in der
  Spalte vor dem oberen liegen): eine Kaskade. Das Wasser des letzten Steins muss den Teich erreichen, höchstens sechs Blöcke unter ihm. Ein Stein, den ein anderer
  von hinten oben speist, bekommt von selbst eine **Kerbe** in seiner hinteren Kante, durch die das Wasser des oberen Steins in
  seine Rinne fällt (sie schließt sich wieder, wenn der obere Stein fehlt oder ein Block auf dem unteren steht).
  ![Eine Kaskade aus drei Wasserfallsteinen](../images/waterfall_cascade.png)
  ![Die Kerbe des unteren Steins einer Kaskade](../images/waterfall_notch.png)
* **Springbrunnen:** ins Teichwasser setzen (er ist wassergefüllt); in einem tiefen Teich auf eine Säule aus Stein. Mit einem
  Rohr **von unten oder von der Seite** speisen. Sein Strahl steigt über die Oberfläche und fällt in vier Bögen zurück.
  ![Ein Springbrunnen im Teich](../images/garden_fountain.png)

## Tarnen

Ein Wasserspeier oder Wasserfallstein kann das Aussehen eines Blocks annehmen: **mit einem vollen, undurchsichtigen Block
rechtsklicken** (jeder Stein, Bretter, Ziegel, Stämme, auch aus anderen Mods). Ein Block wird verbraucht (nicht im
Kreativmodus); die Form bleibt, gezeichnet mit den Texturen dieses Blocks. Ein anderer Block tauscht ihn und gibt den alten
zurück; die **Rohrzange** oder ein **Schleich-Klick mit leerer Hand** nimmt ihn ab, und beim Abbauen fällt er heraus. Glas, Laub,
Stufen, Blöcke mit Blockobjekt und Bettacrafts eigene Blöcke werden abgelehnt (sie werden wie üblich gesetzt; zum Setzen an ein
Wasserspiel schleichen). Schalter: <Setting key="features.ponds.waterFeatureDisguise"/>.

![Eine Kaskade aus Andesit, Tiefenschieferziegeln und Eichenbrettern neben der einfachen, und ein getarnter Speier](../images/water_features_disguised.png)

## Speisen

* **Eine Pumpenseite mit der Rolle „Wasserspiel“:** eine Seite der Teichpumpe auf diese Rolle stellen (siehe
  [Teichpumpe](pond_pump.md)). Die Rohre an dieser Seite tragen das Wasser zu jedem Wasserspiel an ihnen. Sie **teilen sich die
  Rate des Rohrs**, jedes mit höchstens <Setting key="ponds.waterFeatureFlow"/> mB/t (standardmäßig 40).
* **Der Auslass eines Multiblock-Filters:** ein Wasserspiel an der Leitung des Auslasses wird vom Filter gespeist und läuft mit
  dem Durchfluss des Filters. Das zurückkehrende Wasser fällt durch das Wasserspiel in den Teich.

## Wirkung und Strom

Jedes laufende Wasserspiel bringt dem Teich <Setting key="ponds.waterFeatureOxygen"/> (standardmäßig 5) mal sein **Gewicht** mal seinen Anteil
am vollen Durchfluss (Durchfluss / 40 mB/t, höchstens 1) an Sauerstoff:

| Wasserspiel | Gewicht |
|---|---|
| Wasserspeier | 1 |
| Springbrunnen | 1,5 |
| Kaskade | 1 für den ersten Stein, +0,5 für jeden weiteren (höchstens 3) |

Mit Stromkosten (<Setting key="power.costs"/> `EASY` oder `HARD`) nimmt die Teichpumpe <Setting key="ponds.waterFeatureFe"/> (standardmäßig 4) FE/t für jedes
Wasserspiel, das sie speist (die Pumpe hat dafür einen FE-Speicher). Von einem Filter gespeiste Wasserspiele kosten nichts
extra.

## Zustände

Die Overlays (Jade, WTHIT, The One Probe) und der Reiter Technik des Teichmenüs zeigen, was ein Wasserspiel tut:

* **Läuft:** sein Durchfluss in mB/t und woher das Wasser kommt (die Teichpumpe oder ein Multiblock-Filter).
* **Trocken:** keine Pumpe und kein Filter speist es.
* **Kein Wasser:** der Teich ist zu niedrig, oder der Filter pumpt nicht.
* **Der Pumpe fehlt FE:** mit Stromkosten hat die Pumpe zu wenig Energie.
* **Sein Wasser fällt nicht in den Teich:** der Bogen oder die letzte Stufe landet woanders.
* **Ausgeschaltet:** <Setting key="features.ponds.waterFeatures"/> ist aus.

Mit `features.ponds.waterFeatures = false` fehlen sie in den Rezepten, und gesetzte stehen trocken.

## Bezug

Herstellung:

<RecipesFor id="bettacraft:water_spout" />
<RecipesFor id="bettacraft:waterfall_stone" />
<RecipesFor id="bettacraft:garden_fountain" />
