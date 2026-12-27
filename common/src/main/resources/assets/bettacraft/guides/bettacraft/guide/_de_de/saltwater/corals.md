---
navigation:
  title: Korallen
  icon: bettacraft:acropora
  parent: saltwater.md
  position: 30
feature: corals.enabled
---

# Korallen

![Korallen auf Riffgestein im Innenraum](../images/reef_corals.png)

Korallen wachsen im [Innenraum](../interior.md) wie die Aquarienpflanzen, aber nur im **Salzwasser** und nur auf
**Riffgestein**, Lebendgestein oder Korallenblöcken. In das Aquarium steigen und den Ableger oben oder seitlich auf einen
Stein setzen. Eine Koralle wächst über die Tage Stufe für Stufe, wenn die Bedingungen stimmen:

* **Salzwasser** (30–38 ‰ volles Tempo, 25–42 ‰ halb), **23–29 °C** (21–31 halb).
* **Licht** nach Bedarf, von einer Aquariumleuchte; aktinisch + Weiß ist am besten (siehe [Rifftechnik](technique.md)).
* **Strömung** nach Bedarf (Strömungspumpen); stehendes Wasser ein Zehntel des Tempos.
* Steinkorallen: **Kalzium** (voll ab 380 mg/L, nichts unter 250; jede Wachstumsstufe verbraucht etwas) und **sauberes
  Wasser** (wenig Nitrat).

## Wilde Korallen

Alle Korallen der Mod und die Blasenanemone wachsen auch **wild an den Riffen warmer Ozeane**, als große Kolonien
zwischen den Vanilla-Korallen (neue Chunks; auch in warmen Ozeanen von Biome-Mods<Tech>, `#bettacraft:coral_reef_biomes`</Tech>). Rechtsklick mit der **Schere** auf eine Kolonie: Ein Ableger für dein
Meerwasserbecken fällt ab, und die Kolonie wächst nach einer Weile nach. Abgebaut lässt eine Kolonie nichts fallen (mit
Behutsamkeit: sich selbst, für ein eigenes Riff unter Wasser). Config-Schalter: <Setting key="features.corals.wildCorals"/>.

## Arten

| | Koralle | Licht | Strömung | Kalzium | Volle Größe |
|---|---|---|---|---|---|
| <ItemImage id="bettacraft:zoanthus" /> | [Krustenanemonen (Zoanthus)](zoanthus.md) | mittel | sanft | nein | etwa 5 Tage |
| <ItemImage id="bettacraft:green_star_polyps" /> | [Grüne Sternpolypen](green_star_polyps.md) | mittel | mittel | nein | etwa 4 Tage |
| <ItemImage id="bettacraft:mushroom_coral" /> | [Scheibenanemone](mushroom_coral.md) | wenig | sanft | nein | etwa 8 Tage |
| <ItemImage id="bettacraft:leather_coral" /> | [Lederkoralle](leather_coral.md) | mittel | mittel | nein | etwa 10 Tage |
| <ItemImage id="bettacraft:hammer_coral" /> | [Hammerkoralle](hammer_coral.md) | mittel | mittel | ja | etwa 12 Tage |
| <ItemImage id="bettacraft:lobophyllia" /> | [Lobophyllia](lobophyllia.md) | mittel | sanft | ja | etwa 15 Tage |
| <ItemImage id="bettacraft:acropora" /> | [Acropora](acropora.md) | viel | stark | ja | etwa 14 Tage |
| <ItemImage id="bettacraft:bubble_tip_anemone" /> | [Blasenanemone](bubble_tip_anemone.md) | mittel | mittel | nein | etwa 6 Tage |

## Form und Bewegung

Jede Koralle hat ihre eigene Form, die sich im Wasser bewegt, innen und in der Miniatur: **Zoanthus** stehen auf
Säulen über einer dünnen Matte, **Grüne Sternpolypen** überziehen den Stein mit einer violetten Matte und grünen
Sternen; beide **ziehen sich kurz zusammen, wenn ein Fisch vorbeischwimmt** (oder du innen zu ihnen schwimmst).
**Scheibenanemonen** heben und senken langsam ihre Scheiben, die **Lederkoralle** hat einen starren Stamm und ein Dach,
dessen Polypenrasen wogt, **Acropora** und **Lobophyllia** sind starr mit kleinen wedelnden Polypen, die
**Hammerkoralle** wiegt und pulsiert mit ihren hammerförmigen Tentakeln und die **Blasenanemone** mit ihren Tentakeln.
Minecrafts Korallen und Korallenfächer wippen in der Miniatur auch leicht.

![Korallen mit ihren Formen](../images/reef_corals_mesh.png)

## Farben

![Acropora gebleicht, blass, gesund und leuchtend unter aktinischem Licht](../images/reef_coral_colors.png)

Eine Koralle zeigt, wie es ihr geht: unter guten Bedingungen hat sie ihre Farben, unter **aktinischem Licht** leuchtet sie;
bei schlechten Bedingungen wird sie **blass**, im falschen Wasser, zu warm oder zu kalt oder im Dunkeln **bleicht** sie weiß
aus (und wächst nicht mehr). Die Farbe folgt über etwa zwei Tage.

## Ableger und Bezugsquellen

* Die **Schere** auf einer Koralle schneidet Ableger ab (Polypenteppiche und Äste geben mehrere); im Innenraum und von außen
  durchs Glas wie bei den Aquarienpflanzen.
* **Vanilla-Korallen** mit Riffgestein hergestellt geben zwei Ableger: Röhrenkoralle → Grüne Sternpolypen, Hirnkoralle →
  Lobophyllia, Blasenkoralle → Hammerkoralle, Feuerkoralle → Acropora, Hornkoralle → Lederkoralle.
* Der **fahrende Händler** verkauft Krustenanemonen, Scheibenanemonen, Sternpolypen und die Anemone; der
  [Kescher](reef_animals.md) bringt auf einem warmen Riff manchmal einen Ableger hoch.
* Vanilla-Korallenblöcke, -Korallen und -Fächer leben auch im Innenraum. Mit der Config <Setting key="saltwater.vanillaCoralsNeedSalt"/>
  sterben sie im Süßwasser wie an Land (standardmäßig aus, damit dekorierte Süßwasserbecken bleiben, wie sie sind).
