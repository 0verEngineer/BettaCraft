---
navigation:
  title: Futtertisch
  icon: bettacraft:food_bench
  parent: food/live_food.md
  position: 60
item_ids:
  - bettacraft:food_bench
---

# Futtertisch

<ItemImage id="bettacraft:food_bench" scale="2" />

![Der Aquarist an einem Futtertisch mit Kulturgläsern, einem Larvenbottich und einer Futtermaschine](../images/food_bench.png)

Der Futtertisch ist der Arbeitsplatz des [angestellten Aquaristen](../getting_started/hired_aquarist.md) für Lebendfutter. Tische
nebeneinander ergeben **einen Tisch** in jeder Form (Reihen, L, T, Kreuze und Flächen: die Platte, ihre grüne Matte und das Brett
darunter laufen durch, Beine nur an den äußeren Ecken), bis zu 16 Blöcke. Ein Rechtsklick
zeigt seine Größe, die Futtergeräte darauf und daneben und seine freien Plätze.

Stell [Kulturgläser](culture_jars.md), einen [Larvenbottich](larva_tub.md) oder einen [Artemia-Brüter](artemia_hatchery.md) **auf** den
Tisch, eine [Futtermaschine](food_maker.md) daneben oder irgendwo in der Nähe, und den Tisch höchstens **16 Blöcke** vom Zuchtbecken des
Aquaristen entfernt (auch nach oben und unten, <Setting key="hiredAquarist.foodRange"/>). Larvenbottiche, Brüter, Futtermaschinen,
Daphnien-Fässer, Tubifex-Zuchtschalen, Komposter und Öfen dürfen irgendwo in diesen 16 Blöcken stehen (ein Keller, ein erster Stock):
er geht hin; Kulturgläser nur auf dem Tisch.
Mit seiner Aufgabe **Futter** (Einstellung <Setting key="features.aquaristNpc.food"/>) arbeitet er dort auf seinen Runden, etwa einmal
pro Minute, wenn etwas fällig ist:

| Stufe | Was er tut |
|---|---|
| 1 | erntet: die reifen Kulturgläser (das Futter), die Larven der Larvenbottiche (in Glasflaschen aus seinen Kisten), die vollen Flaschen der Bottiche und Brüter und die fertigen Würmer und Daphnien einer [Tubifex-Zuchtschale](tubifex_dish.md) oder einem [Daphnien-Fass](daphnia_barrel.md) neben dem Tisch kommen in seine Kisten |
| 2 | füllt außerdem nach: organisches Material und Wassereimer für die Larvenbottiche, Artemia-Zysten, Salzwasserflaschen und Glasflaschen für die Brüter; nimmt das Futter aus den Futtermaschinen und legt die Zutaten einer Ladung ein (das gewählte Rezept oder das erste, das seine Kisten hergeben) |
| 3 (Standard) | stellt außerdem auf: neue Kulturgläser und Larvenbottiche oder Brüter (als Items in seinen Kisten) kommen auf die freien Plätze des Tisches; und er **stellt das Futter selbst her** aus Rohstoffen (unten) |

Alles nimmt er aus seinen Kisten und legt die Ernte und die leeren Eimer zurück. Er fasst nichts an außer dem Tisch und dem, was
darauf und daneben steht, und den Futtergeräten in seiner Reichweite. Muss ein Bottich nachgefüllt werden und seine Kisten haben nichts dafür, sagt er es dir einmal am Tag.

Du kannst den Tisch auch selbst nutzen: er ist ein Tisch, Kulturgläser stehen darauf.

## Er stellt das Futter selbst her (Stufe 3)

![Ein Beispiel: ein Futtertisch mit Gläsern, eine Futtermaschine daneben, Wasser, eine Kiste und ein Ofen in der Nähe](../images/food_bench_setup.png)

Auf Stufe 3 hält er von **jedem Futter, das seine Becken brauchen,** einen **Vorrat** in seinen Kisten: was die Tiere seiner Becken
fressen (ihre Ernährung und die Größe des Futters; gibt es Jungtiere, zuerst das Jungfischfutter). Der Vorrat ist **16** von jedem,
einstellbar in seinem Menü von 4 bis 64 (Reiter Arbeit, **Futtervorrat**; Einstellung <Setting key="features.aquaristNpc.foodMaking"/>).
Er stellt es bis zu den Rohstoffen her:

* **stellt** am Tisch die Kulturen (Infusorien, Heu-Aufguss, Artemia, Rädertierchen, Phytoplankton, Grünwasser, Grillen,
  Fruchtfliegen) und Salzwasserflaschen **her**, nur die Futterrezepte von Bettacraft;
* **füllt** leere Flaschen und Eimer an **Wasser bis 16 Blöcke** um sein Zuchtbecken: überall klares Wasser, Sumpfwasser im Sumpf
  und Salzwasser im Meer, wenn er sie braucht (Eimer nur an endlosem Wasser); mit Sumpfwasser kommen manchmal Daphnien mit;
* **brennt** in **Öfen und Räucheröfen bis 16 Blöcke** um sein Zuchtbecken: getrockneten Seetang, Mückenlarven,
  Seemandelbaumblätter, Meersalz aus Kalzit. Er belädt nur einen Ofen, dessen Eingabe und Ausgabe **leer** sind (Brennstoff darin darf er
  nutzen), füllt Brennstoff aus seinen Kisten nach (Kohle und Holzkohle zuerst) und nimmt nur heraus, was er eingelegt hat: deine
  eigenen Ladungen bleiben unberührt; Salz kommt als Flasche oder Eimer Salz heraus, das er am Tisch zu Meersalz craftet (der
  Behälter kommt zurück in seine Kiste);
* hält **Daphnienfässer und Tubifexschalen** bis 16 Blöcke um sein Zuchtbecken am Laufen: Wasser aus Eimern, Starter (Daphnien,
  Tubifex), Futter (Hefe craftet er aus braunem Pilz und Zucker, Grünwasser-Kulturen setzt er an, Mulm, Pflanzenreste), Schlamm für
  die Schale und leere Flaschen fürs Fass aus seinen Kisten; er erntet sie
  auch. Er stellt selbst kein Fass und keine Schale auf; ein Fass im Dunkeln meldet er (es braucht Licht);
* stellt die Kulturen als **Gläser** auf die freien Plätze des Tisches und belädt die **Futtermaschinen** daneben mit dem Rezept
  eines Futters, das knapp ist.

**Was er braucht**, je Stufe:

| Stufe | In seine Kiste legen (oder in die Nähe) |
|---|---|
| 1 | Glasflaschen (für die Larven) |
| 2 | außerdem organisches Material (verrottetes Fleisch, Würmer …), Wassereimer, Artemia-Zysten, Salzwasserflaschen |
| 3 | außerdem die Rohstoffe: Glasflaschen und Eimer, Laub, Weizen oder Heu, Artemia-Zysten, Salz (oder Kalzit oder Meerwasser), Seetang, irgendein Eiweiß (roher Fisch, Würmer, Insekten, Eier …), Knochenmehl, Brennstoff; für Fässer und Schalen braune Pilze und Zucker, Mulm, Schlamm, Daphnien, Tubifex; Wasser und ein Ofen bis 16 Blöcke um sein Zuchtbecken, freie Plätze auf dem Tisch |

Fehlt etwas, sagt er es einmal am Tag (für bis zu drei Futter), und ein Rechtsklick auf den Tisch zeigt, **was ihm fehlt, je
Futter**: für jedes Futter nur der nächstliegende Weg, es herzustellen (zwei gleich nahe Wege mit „oder“), z. B. „Betta-Pellets:
Roher Kabeljau, Roher Lachs oder Ähnliches“ oder „Flasche Rotatorien: Flasche Phytoplankton (wächst aus: Phytoplankton-Kultur)“. Ein Gegenstand
einer Gruppe (irgendein roher Fisch, irgendein Laub) wird mit zwei Beispielen genannt, eine Zutat, die wächst, sagt woraus; was alle
Wege brauchen, steht vorn, ein Futter ist nie seine eigene Zutat (dann heißt es „ein Ansatz“), und ein Tisch voller reifender Gläser
ist kein Mangel. Sumpf- oder Salzwasser wird nur genannt, wenn es
keinen anderen Weg gibt (Infusorien gibt es auch aus Heu-Aufguss). Sein Menü zeigt das erste Futter; die Maus auf dieser Zeile zeigt
alle. Stufe 1 und 2 stellen nichts selbst her; auch das sagt der Tisch.

## Bezug

Herstellung:

<RecipesFor id="bettacraft:food_bench" />
