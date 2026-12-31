---
navigation:
  title: Angestellter Aquarist
  icon: minecraft:emerald
  parent: getting_started.md
  position: 40
feature: aquaristNpc.enabled
---

# Angestellter Aquarist

![Der angestellte Aquarist an seinem Arbeitsplatz: Zuchtbecken, Kiste, Reservoir und sein Bett](../images/hired_aquarist.png)

Hast du ein paar Aquarien und etwas gezüchtet, kommt ein **Aquarist** vorbei und bietet dir an, deine Becken zu pflegen.
Er ist eine eigene Person (kein Dorfbewohner, nicht der [Aquarianer](aquarist.md), der nur handelt): ein Mann oder eine
Frau mit türkiser Gummischürze, blauen Handschuhen und Gummistiefeln, mit einem Vornamen. Eingestellt wohnt er in einem Bett
nahe einem Zuchtbecken, nimmt jeden Morgen seinen Lohn und **läuft wirklich zu deinen Becken**, um zu füttern, Wasser zu
wechseln, zu putzen, zu schneiden und Jungtiere umzusetzen.

Am Vornamen siehst du, ob es eine Aquaristin oder ein Aquarist ist, und die Menüs, der Chat und die Overlays sagen
entsprechend „sie“ oder „er“ (ein Namensschild mit einem anderen Namen ändert das nicht). Diese Seite sagt kurz „er“.

## Wann er kommt

* Jeder Spieler bekommt seinen eigenen Aquaristen. Er kommt, wenn **du** mindestens **3 Becken** besitzt und **etwas
  gezüchtet** hast (ein Zucht-Fortschritt: ein Betta-Laichen, ein Wurf, junge Garnelen, ein Gelege ...), bei Tag, während du
  **in der Nähe eines deiner Becken** bist (höchstens 32 Blöcke, höchstens 16 Blöcke darüber oder darunter,
  <Setting key="hiredAquarist.arrivalRadius"/>; nicht weit weg in einer Höhle), 10 bis 20 Blöcke von dir entfernt; er läuft zu dir.
* Er bietet seine Arbeit im Chat an, mit zwei Knöpfen **[Einstellen]** und **[Nein, danke]**; ein Rechtsklick auf ihn
  zeigt dasselbe Angebot in seinem Fenster. Er wartet einen Spieltag auf die Antwort.
* **Abgelehnt** (oder ohne Antwort) geht er. Der nächste kommt nach **5 bis 10 Spieltagen und einer weiteren Zucht**.
  Dasselbe gilt, wenn ein angestellter Aquarist geht (kein Lohn, kein Zuhause, entlassen).
* `/bettacraft aquarist status` sagt dir, warum noch keiner gekommen ist.

![Sein Angebot](../images/hired_aquarist_offer.png)

## Zuhause und Lohn

* Er braucht ein **freies Bett** und ein **freies [Zuchtbecken](aquarist.md)** (seinen Arbeitsplatz) im Umkreis von 32
  Blöcken um die Stelle, an der er beim Einstellen steht. Er nimmt sie für sich (kein Dorfbewohner benutzt sie dann).
* **Zuchtbecken, Bett und Kiste zuweisen** (Reiter **Arbeit** seines Menüs): **Zuweisen...** neben Becken, Bett oder Kiste, dann das freie Zuchtbecken
  (ein belegtes wird abgelehnt), das Bett oder die Kiste (auch Fässer und Speicher anderer Mods) rechtsklicken, höchstens 32 Blöcke von seinem Zuchtbecken; **Auto** gibt es zurück, und er sucht wieder
  selbst. Eine zweite Kiste, die **Pflanzenkiste**, nimmt die Pflanzen, die er schneidet und auslichtet; ohne sie oder wenn sie voll ist,
  kommen sie in seine Kiste (Einstellung <Setting key="features.aquaristNpc.plantChest"/>). Ohne zugewiesene Kiste:
* **Kisten neben dem Zuchtbecken** (an jeder Seite, auch schräg; auch Fässer und Speicher anderer Mods) halten, was er
  braucht: das **Futter** für die Becken, die **Stecklinge**, die er zurückbringt, und seinen **Lohn**.
* Das Wasser für den Wasserwechsel kommt aus einem **Reservoir**, einem Rohr, einem Tank einer anderen Mod oder einer
  Wasserquelle **neben dem Zuchtbecken** (Salzwasser für Salzbecken). Für Süßwasserbecken geht er auch zu **endlosem Wasser
  im Umkreis von 16 Blöcken** um das Zuchtbecken, auch nach oben und unten (ein Becken von mindestens 2 x 2 Wasserblöcken;
  Server-Config <Setting key="hiredAquarist.foodRange"/>) und schöpft dort; einen Eimer braucht er dafür nicht. Einen **einzelnen** Wasserblock
  oder eine wassergefüllte Stufe verbraucht er nie: Er sagt das und wo sie ist. Salz- und Brackwasserbecken nehmen für den
  Wasserwechsel nie Leitungswasser: Sie brauchen ein Reservoir oder Rohr mit Wasser ihres Salzgehalts direkt am Zuchtbecken
  (das Nachfüllen nach dem Verdunsten ist klares Wasser, siehe unten). Ohne Wasser sagt er, was fehlt („Stell einen Wasserblock,
  ein Reservoir oder ein Rohr direkt an mein Zuchtbecken bei ..., oder sorg für eine Wasserquelle im Umkreis von 16 Blöcken“;
  beim Salzbecken, dass es Salzwasser braucht).
* **Lohn:** jeden Morgen **1 Smaragd**, oder **3 Stück Essen** (Brot, gebratener Fisch ...), wenn kein Smaragd da ist. Der
  erste Tag ist frei. Ohne Lohn arbeitet er **halb so schnell**; nach **3 Tagen** ohne Lohn (oder ohne Bett und
  Zuchtbecken) geht er.
* Nachts (von 18 bis 6 Uhr) schläft er in seinem Bett; morgens steht er auf, auch wenn seine Gegend der Welt entladen war,
  während er schlief, und ohne sein Bett steht er sofort auf. Er kann nicht verletzt werden (nur `/kill` entfernt ihn), läuft vor Monstern weg, lässt
  sich nicht schieben, anleinen oder fangen, und nur du (oder ein Operator) kannst sein Menü benutzen. Ein Namensschild
  benennt ihn um (nur deines).

## Seine Aufgaben

Rechtsklick auf ihn: Sein Menü hat fünf Reiter (den Reiter Freund nur bei dem, der Freunde empfiehlt, siehe unten). **Arbeit** zeigt sein Zuchtbecken, Bett und Kiste (mit den Knöpfen zum Zuweisen), den Lohn und die
sieben Aufgaben: ein Klick auf den Namen einer Aufgabe schaltet sie an oder aus, die Zahl stellt ihre Stufe 1 bis 3. **Aufzuchtbecken** und
**Becken** stehen weiter unten:

| Aufgabe | Was er tut | Stufe 1 / 2 / 3 |
|---|---|---|
| Füttern | nimmt Futter aus den Kisten (Lebendfutter zuerst, mehrere Sorten im Wechsel) und füttert jedes Becken; nicht Becken, deren eigener Futterautomat Futter hat (ein leerer oder ausgeschalteter Automat zählt nicht: dann füttert er) | einmal / zweimal / dreimal am Tag |
| Wasserwechsel | trägt Wasser aus dem Reservoir am Zuchtbecken (oder einer Wasserquelle in der Nähe) heran und wechselt es, wenn der Abstand des [Wasserwechsel-Reglers](../equipment/water_change.md) um ist oder das Wasser schlecht; in einem kleinen Becken (weniger als ein Eimer) in ganzen **Flaschen** zu 250 mB, mindestens einer, nie unter die Mindestfüllung. Einmal am Tag **füllt** er außerdem bis zum Soll-Stand des Beckens **nach** (siehe unten) | 15 / 25 / 35 % |
| Algen putzen | kratzt die Algen von der Scheibe | ab 50 / 30 / 15 % Algen |
| Pflanzen schneiden | dünnt Schwimmpflanzen aus und schneidet ausgewachsene Aquarienpflanzen zurück; Pflanzen und Stecklinge kommen in die Kiste | ab 90 / 75 / 60 % Bedeckung, ausgewachsene / fast / halb gewachsene Pflanzen |
| Jungtiere umsetzen | trägt junge Bettas, junge Beifische und Jungfrösche in eins seiner **Aufzuchtbecken** (Reiter Aufzuchtbecken)  2 / 4 / 8 je Gang |
| Futter | züchtet Lebendfutter an den [Futtertischen](../food/food_bench.md) nahe seinem Zuchtbecken: erntet Gläser, Bottiche und Brüter, füllt sie nach, bedient die Futtermaschinen, stellt neue Gläser und Bottiche auf und stellt (Stufe 3, Standard) jedes Futter, das seine Becken brauchen, selbst her, bis zum **Futtervorrat** seines Menüs (16 von jedem) | ernten / auch nachfüllen und Futtermaschinen / auch aufstellen und Futter herstellen |
| Warnungen | sagt dir im Chat, was nicht stimmt (mit einer Karten-Mod auch als Wegpunkt am Becken, wenn dein Wegpunkt-Schalter dort an ist) | kranke Tiere und zu wenig Wasser / auch Temperatur, Wasser, Hunger, Überbesatz / auch die Zuchtwarnungen |

In der Hand hält er, was er tut: am Becken das Futter, das er gibt (Lebendfutter zuerst), den Algenschaber für die Algen, die
Schere für die Pflanzen, nichts für einen Blick auf die Warnungen; Wasserflaschen oder einen Eimer für das Wasser, einen
Fischbeutel für die Jungen. Nach der Arbeit ist seine Hand leer.

Was er selbst behebt, verschweigt er: hungrige Tiere, solange sein Füttern für das Becken an ist und Futter in seiner Tasche
oder Kiste ist, schlechtes Wasser, solange sein Wasserwechsel an ist und am Zuchtbecken Wasser ist. Er meldet sich nur, wenn er
es nicht lösen kann (kein Futter, kein Wasser, die Aufgabe für das Becken aus, ein Becken, zu dem er nicht hinkommt) oder wenn
es nach einem Tag noch nicht gelöst ist, und dieselbe Warnung eines Beckens höchstens einmal am Tag. Jede Meldung nennt das
Becken mit Namen und Koordinaten, ohne Namen nur mit den Koordinaten: `Becken "Team 3" (120, 64, -30): die Tiere hungern`,
`Ich komme zu Becken (120, 64, -30) nicht hin.`

**Sein Tagesbericht** (<Setting key="hiredAquarist.chatReports"/>, Standard `DAILY`): Was ihm für seine Becken fehlt (passendes Futter, Futter
fürs Selbermachen, Wasser, Tüten, Platz in seinen Kisten ...), sagt er nicht Becken für Becken, sondern in **einer kurzen
Nachricht bei Arbeitsbeginn** für alle seine Becken: die ersten 3 Punkte, dasselbe Problem mehrerer Becken einmal
(`3 Becken (... und weitere)`), den Rest als `(und 2 weitere: siehe mein Menü und den Futtertisch)`; die Einzelheiten stehen in
seinem Menü, am Futtertisch und am Monitor. `CHANGES` sagt diesen Bericht nur, wenn sich seine Probleme seit dem letzten geändert
haben, `OFF` sagt keinen. Einen **fehlenden Weg** sagt er sofort, aber insgesamt höchstens **einmal am Tag**; die **Warnungen**
eines Beckens (hungrige Tiere, zu wenig Wasser ...) bleiben einzeln und sofort.

Er pflegt bis zu **16 Becken im Umkreis von 32 Blöcken** um sein Zuchtbecken (die nächsten zuerst), und nur Becken, die
**geladen** sind. Jede Runde holt er am Zuchtbecken, was er braucht, geht von Becken zu Becken und bringt Stecklinge und
übriges Futter zurück. Alles, was er trägt, legt er zurück, wenn er geht; Jungtiere kommen zurück in ihr Becken, wenn das
Aufzuchtbecken sie nicht nimmt (voll, falsches Wasser), oder als gefüllter Fischbeutel in eine Kiste, wenn auch das nicht
geht.

Nach jedem Füttern (deinem von Hand, dem eines Futterautomaten, seinem) und jede Sekunde in der Pflege des Beckens werden die
noch offenen Warnungen am Becken neu geprüft: Eine, die vorbei ist (die Tiere haben gefressen, das Wasser ist wieder da),
nimmt ihren Wegpunkt sofort weg, ohne dass er hinlaufen muss. Der Wegpunkt nennt jede noch offene Warnung („Becken-Alarm: Riff
(zu wenig Wasser, Hunger)“); ein [Monitor](../equipment/monitor.md)-Alarm auf den Futterwert sagt „Futterautomat fast leer“,
denn er beobachtet den Futterautomaten, nicht den Hunger der Fische.

![Sein Menü](../images/hired_aquarist_menu.png)

## Wasser nachfüllen

Durch Verdunstung sinkt das Wasser offener Becken. Mit seiner Aufgabe Wasser **füllt er jedes Becken einmal am Tag** bis zu
seinem **Soll-Stand** nach (wenn es mehr als 2 %, mindestens eine Flasche, darunter liegt), mit klarem Wasser, auch ein
Salzwasserbecken (das Salz bleibt im Becken). Der Reiter **Wasser** im [Beckenmenü](../aquarium/menu.md) zeigt das Soll:

* **Automatisch** (Standard): voll; ein Paludarium oder Terrarium bis zur Oberkante seines Wasserteils, damit der Landteil
  trocken bleibt; hast du das Becken von Hand oder über Rohre gefüllt, der Stand, bis zu dem du gefüllt hast.
* **Stand übernehmen** setzt den jetzigen Stand als Soll (aufgerundet auf ganze Flaschen); **Automatisch** stellt es zurück.
* Ein Pegelsensor am Becken setzt sein eigenes Soll; füllt ein Wasserwechsel-Regler das Becken nach, überlässt er es dem Regler.
  Einstellung <Setting key="features.aquaristNpc.topUp"/>.
* Ein **Paludarium oder Terrarium** (dessen Land das Klima sieht) behält seinen Landteil trocken, was das Soll auch sagt: Er füllt es
  höchstens bis zur Oberkante seines Wasserteils, in ganzen Flaschen darunter, auch mit einem Soll aus dem Menü, einem Sensor oder
  einer Füllung von Hand.

![Der Reiter Wasser eines Paludariums: das Soll und Stand übernehmen](../images/menu_water_target.png)

![Ein Paludarium und ein Terrarium mit Teich nach seinem Nachfüllen: das Land bleibt trocken](../images/paludarium_topped_up.png)

## Was er nahe seinem Arbeitsplatz nutzt

Alles im Umkreis von **16 Blöcken** um sein Zuchtbecken, auch 16 nach oben und unten (<Setting key="hiredAquarist.foodRange"/>, 8 bis 32),
solange er einen Weg dorthin findet:

| Block | Was er tut |
|---|---|
| [Futtertisch](../food/food_bench.md) | craftet dort; Kulturgläser nur auf dem Tisch |
| [Larvenbottich](../food/larva_tub.md), [Artemia-Zuchtbecken](../food/artemia_hatchery.md) | erntet, füllt nach (auch mit Pflanzenresten) |
| [Futtermaschine](../food/food_maker.md) | nimmt das Futter heraus, nimmt die leeren Flaschen heraus, belädt eine Charge; eine Maschine, die gerade nichts herstellt, aber noch Reste hat, leert er in seine Kiste (was er gleich brauchen kann, lädt er wieder ein), nur so viel, wie seine Kisten fassen (sonst „Kisten voll“ in seiner Futtermeldung) |
| [Daphnien-Fass](../food/daphnia_barrel.md), [Tubifex-Zuchtschale](../food/tubifex_dish.md) | Wasser, Ansatz, Futter (Hefe craftet er, Grünwasser setzt er an), ernten |
| Ofen, Räucherofen | getrockneter Seetang, Mückenlarven, Salz (Stufe 3) |
| Komposter | Pflanzenreste hinein, Knochenmehl heraus (<Setting key="features.aquaristNpc.plantFood"/>) |
| Wasserkanister (abgestellt oder in seinen Kisten) | füllt die Flaschen seiner Futterherstellung mit seinem Wasser, bevor er zum Wasser geht; ohne Wasser in der Nähe nimmt er sein passendes Wasser für Becken in ganzen Flaschen (klares oder Sumpfwasser für Süßwasserbecken und zum Nachfüllen, Salzwasser für den Wasserwechsel eines Meerwasserbeckens) (<Setting key="features.liveFood.canisterBottles"/>) |
| Wasser | Flaschen und Eimer für das Futter, Wasser für die Becken |

* **Minecraft-Rezepte:** Für die Zutaten seines Futters craftet er an der Futterbank auch die Minecraft-Rezepte, die dorthin führen,
  bis zu den Rohstoffen (Zucker aus Zuckerrohr für Hefe, Knochenmehl aus Knochen, Glasflaschen aus Glas, Schüsseln aus Brettern);
  nie ein Rezept eines anderen Mods und nur, was ein Futter braucht, das er herstellt (<Setting key="features.aquaristNpc.vanillaRecipes"/>).
* **Pflanzenreste:** Was er schneidet, kommt in seine Pflanzenkiste. Bei der Futterherstellung nimmt er auch daraus (die Sorte,
  von der er am meisten hat, zuerst): organisches Material für den Larvenbottich, Tubifexfutter, Heu-Aufguss, Kompost.
* **Filtermulm:** Ein Becken mit Innen-, Eck-, Schwamm- oder Außenfilter und ohne Filter mit eigenen Medien wäscht er höchstens
  alle drei Tage aus: ein Mulm (zwei bei vielen Tieren) in seine Kiste, Futter für eine Tubifex-Zuchtschale
  (<Setting key="features.aquaristNpc.filterMulm"/>). Seine Mulmglocke bringt ab und zu Tubifex mit.
* **Kein Futter:** Eine leere Kiste nennt er mit ihrem Ort; Futter, das kein Tier eines Beckens frisst, nennt er mit den Tieren und
  dem, was sie wollen, z. B. „Nichts in meiner Kiste passt zu den Tieren von Becken „Riff“ (12, 64, -30). 2 Leopardgeckos wollen
  Heimchen, Fruchtfliegen.“

## Wie er hinkommt

* Er geht zu einem **Stehplatz** neben seinem Zuchtbecken, seiner Kiste, einer Wasserquelle oder einem Becken: ein freier Platz
  mit Boden darunter, Platz für ihn (zwei Blöcke hoch) und freier Sicht auf den Block oder die Scheibe, in Reichweite. Von allen
  nimmt er den besten, den er **erreicht**; ein erhöhtes Zuchtbecken an der Wand oder ein Becken mit verbauter Rückseite ist kein
  Problem, solange eine Seite frei ist.
* **Türen:** Er öffnet **Holztüren, Zauntore** und die **Holzfalltür** über einer Leiter auf seinem Weg und schließt jede hinter
  sich, sobald er durch ist, auch eine, die vorher offen war; bei einer Doppeltür beide Flügel zusammen. Eisentüren und
  Eisenfalltüren bleiben zu: Bau ihm eine aus Holz.
* **Leitern:** Er klettert **Leitern, Ranken, Gerüste** (und Leitern anderer Mods) hoch und runter, auch durch eine Holzfalltür
  oben, die an der Leiter anliegt. Wo auch eine Treppe hinführt, nimmt er die Treppe.
* **Kein Weg:** Findet er keinen Weg (auch nicht mit einer zweiten, längeren Suche für weite Umwege), läuft er nicht gegen die
  Wand: Er sagt es sofort (höchstens einmal am Tag) und wo er steht, z. B. `Ich komme zu Becken (120, 64, -30) nicht hin (kein Weg ab (100, 64, -20)).`,
  und lässt den Ort eine Minute lang aus seinen Runden. Weist du ihm ein Zuchtbecken zu, sagt er sofort, wenn er keinen Weg
  dorthin findet.
* Er behält seinen Weg, solange er vorankommt, und sucht nur einen neuen, wenn er stillsteht oder sich ein Block darauf ändert.
* **`/bettacraft aquarist path`** (in der Nähe deines Aquarianers, oder `/bettacraft aquarist path <Aquarianer>` für Operatoren)
  zeigt zehn Sekunden lang den Weg, den er jetzt nehmen würde, zu seinem aktuellen Auftrag oder sonst zu seinem Zuchtbecken: die
  Stehplätze (weiße Funken), den Weg (grün, wenn er ankommt, Flammen, wenn nicht) und wo er endet, dazu im Chat, ob er vollständig
  ist, seine Schritte, die gesuchten Knoten und wo er endet. Mit dem Debug-Log (Bereich `aquarist`, siehe
  [Fehler melden](../settings/bug_reports.md)) steht jede seiner Suchen auch dort.

## Wessen Becken (Mehrspieler)

Er arbeitet nur an Becken, die er anfassen darf; das prüft er vor jeder Arbeit noch einmal:

* an **deinen eigenen** Becken (Besitzer ist, wer das Becken gesetzt hat; ein Becken ohne Besitzer bekommt der nächste
  Spieler, der es öffnet);
* mit **FTB Teams** an den Becken der Mitglieder deiner Gruppe (Server-Config <Setting key="hiredAquarist.ftbTeams"/>);
* an Becken anderer Spieler nur, wenn ihr Besitzer sie **freigegeben** hat: der Knopf **A** im [Beckenmenü](../aquarium/menu.md)
  (Besitzer oder Operator) wechselt zwischen „der Aquarist des Besitzers“ (A), „die Aquaristen aller Spieler“ (A+, für
  Freunde, die die Arbeit ihres Aquaristen teilen) und „kein Aquarist“ (A-);
* **nie an gesperrten Becken** (die Sperre des Beckenmenüs) und nie an Becken Fremder.

Sein Menü listet die Becken um seinen Arbeitsplatz (ohne Arbeitsplatz keine) und ob sie dem Arbeitgeber, dem Team gehören, freigegeben, fremd,
gesperrt oder unerwünscht sind.

## Aufzuchtbecken und was er wo tut

* **Mehrere Aufzuchtbecken** (bis 5; Reiter **Aufzuchtbecken**): ein Becken mit den Pfeilen wählen und mit dem **Haken** ganz rechts aufnehmen. Die
  Jungtiere kommen in das **erste** Aufzuchtbecken der Liste, das sie nimmt (Art, Salzgehalt und Platz). Jedes Aufzuchtbecken lässt sich auf Arten
  beschränken (der Knopf in seiner Zeile öffnet eine Liste zum Anhaken; nichts angehakt: alle Arten). Das ✕ nimmt ein Becken aus der Liste.
  Das Aufzuchtbecken einer älteren Version bleibt sein Aufzuchtbecken.
* **Je Becken** (Reiter **Becken**): ein Becken in der Liste anklicken und dann die sechs Becken-Aufgaben (alle außer Futter) an- oder ausschalten.
  Standardmäßig tut er an jedem Becken, an dem er arbeiten darf, alles; ein Becken mit abgeschalteten Aufgaben zeigt „4 von 6 Aufgaben“.

![Das Beckenmenü mit dem Aquaristen-Knopf](../images/hired_aquarist_tank_menu.png)

## Ein Team aus Aquaristen

Du kannst **bis zu 3 Aquaristen** haben (Server-Config <Setting key="hiredAquarist.maxAquarists"/>, bis 10; 1 = nur einer). Nur der erste
kommt von selbst. Jeder weitere ist ein **Freund**, den dein Aquarist empfiehlt: der, der am längsten für dich arbeitet
(mit ★ markiert). Der Reiter **Freund** seines Menüs zeigt jede Bedingung mit ✔ / ✘ und wie weit du bist („ein Freund in 3 Tagen“):

* er hat **7 Spieltage ohne Unterbrechung** gearbeitet (Lohn jeden Morgen bezahlt), und seit dem letzten Einstellen sind 7
  Tage vergangen;
* **genug Arbeit**: du besitzt **3 Becken pro Aquarist**, den Freund mitgezählt (der zweite ab 6 Becken, der dritte ab 9);
* **eine weitere Zucht** seit dem letzten Einstellen;
* **kein Ärger** in den letzten 3 Tagen: kein Aquarist des Teams blieb ohne Lohn und kein Becken in ihrer Pflege hatte
  schlechtes Wasser (ein Profi empfiehlt keinen Freund in einen schlecht geführten Betrieb);
* das Team ist nicht voll.

Ist alles erfüllt, sagt er es dir im Chat („Mein Freund ... sucht Arbeit – sprich mich an“) mit einem Knopf, der sein
Menü am Reiter Freund öffnet, und der Reiter leuchtet. **[Einstellen]**: der Freund kommt zu ihm und nimmt sich ein freies
Bett und ein freies Zuchtbecken in der Nähe. Ohne sie wartet er bei dem, der ihn empfohlen hat (5 Tage,
`friendHomeGraceDays`), und arbeitet noch nicht; sein Reiter Arbeit zeigt, was fehlt, so kannst du beides danach bauen.
**[Nein, danke]**: der nächste Freund nach 5 bis 10 Tagen und einer weiteren Zucht. Ist das Team voll, zeigt der Reiter
„Team voll (3/3)“.

* **Keine doppelte Arbeit:** jedes Becken pflegt **genau ein** Aquarist: der, dessen Zuchtbecken am nächsten liegt. Im
  Reiter **Becken** ein Becken anklicken: der Knopf rechts zeigt, wer es pflegt; ein Klick gibt das Becken dem nächsten
  Aquaristen des Teams (nach dem letzten wieder dem nächstgelegenen). Die Liste zeigt die Becken der anderen als „pflegt Lena“.
* **Jeder hat sein Eigenes:** Bett, Zuchtbecken, Kisten, Aufzuchtbecken und Lohn gehören ihm (zugewiesen wie oben oder automatisch).
* Der Reiter **Team** im Menü **jedes** Aquaristen listet alle: Name, Zustand, Becken, Arbeitsplatz.
* Geht der erste (entlassen, unbezahlt, `/kill`), empfiehlt von da an der, der am längsten bei dir ist, die Freunde. Erst
  wenn keiner mehr da ist, kommt wieder ein neuer erster Aquarist von selbst.
* Die Freigaben A / A+ des Beckenmenüs gelten für alle Aquaristen des Besitzers. Jeder Spieler hat sein eigenes Team und Limit.
* `/bettacraft aquarist status` listet dein Team und die Bedingungen des nächsten Freundes.

![Der Reiter Team: alle Aquaristen des Arbeitgebers](../images/hired_aquarist_team.png)

![Der Reiter Freund: die Bedingungen des nächsten Freundes, dann das Angebot](../images/hired_aquarist_friend.png)

## Einstellungen

Config <Setting key="features.aquaristNpc.enabled"/> (standardmäßig an). Aus: es kommt kein Aquarist, angestellte warten nur (sie arbeiten
wieder, wenn es an ist), das Beckenmenü zeigt den Knopf nicht. Server-Config <Setting key="hiredAquarist.*"/>: nötige Becken
(`minOwnTanks`, 3), wie nah an einem davon (`arrivalRadius`, 32), die Wartezeit nach einer Ablehnung (`returnDaysMin` 5, `returnDaysMax` 10), wie lange er auf eine
Antwort wartet (`offerDays`, 1), Becken und Umkreis (`maxTanksCared` 16, `workRadius` 32, `homeRadius` 32), der Lohn
(`wage`, `wageEmeralds` 1, `wageFood` 3, `unpaidDaysUntilLeave` 3, `unpaidWorkSpeed` 0,5) und FTB Teams (`ftbTeams`); das
Team (<Setting key="features.aquaristNpc.team"/>, standardmäßig an; aus: kein Freund wird empfohlen, die angestellten bleiben):
`maxAquarists` 3, `friendAfterDays` 7, `tanksPerAquarist` 3, `friendCalmDays` 3, `friendHomeGraceDays` 5. Operatoren:
`/bettacraft aquarist arrive [Spieler]` lässt sofort einen kommen, `/bettacraft aquarist friend [Spieler]` lässt den
ersten sofort seinen Freund empfehlen.

![Die vier Gesichter der Aquaristen](../images/hired_aquarist_looks.png)
