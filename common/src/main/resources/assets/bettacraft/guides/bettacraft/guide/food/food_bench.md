---
navigation:
  title: Food bench
  icon: bettacraft:food_bench
  parent: food/live_food.md
  position: 60
item_ids:
  - bettacraft:food_bench
---

# Food bench

<ItemImage id="bettacraft:food_bench" scale="2" />

![The aquarist at a food bench with culture jars, a larva tub and a food maker](../images/food_bench.png)

The food bench is the work place of the [hired aquarist](../getting_started/hired_aquarist.md) for live food. Benches placed side by
side join into **one table** in any shape (rows, L, T, crosses and areas: the top, its green mat and the shelf below run through,
legs only at the outer corners), up to 16 blocks. Right-click a bench to see its
size, the food devices on and beside it and its free places.

Put [culture jars](culture_jars.md), a [larva tub](larva_tub.md) or an [artemia hatchery](artemia_hatchery.md) **on** the bench, a
[food maker](food_maker.md) beside it or anywhere near, and keep the bench within **16 blocks** of the aquarist's breeding basin
(also up and down, <Setting key="hiredAquarist.foodRange"/>). Larva tubs, hatcheries, food makers, daphnia barrels, tubifex dishes,
composters and furnaces may stand anywhere within those 16 blocks (a basement, a first floor): he walks there; culture jars only
on the bench. With his task
**Food** (setting <Setting key="features.aquaristNpc.food"/>) he works there on his rounds, about once a minute when something is due:

| Level | What he does |
|---|---|
| 1 | harvests: the ripe culture jars (the food), the larvae of the larva tubs (into glass bottles from his chests), the filled bottles of the tubs and hatcheries and the ready worms and daphnia of a [tubifex dish](tubifex_dish.md) or [daphnia barrel](daphnia_barrel.md) beside the bench go into his chests |
| 2 | also refills: organic matter and water buckets for the larva tubs, artemia cysts, salt water bottles and glass bottles for the hatcheries; takes the food out of the food makers and puts the ingredients of one batch in (the chosen recipe, or the first his chests hold) |
| 3 (the default) | also sets up: new culture jars and larva tubs or hatcheries (as items in his chests) go onto the free places of the bench; and he **makes the food himself** from raw materials (below) |

He takes everything from his chests and puts the harvest and the empty buckets back. He touches nothing but the bench and what
stands on and beside it and the food devices within his range. When a tub needs refilling and his chests have nothing for it, he tells you once a day.

You can use the bench yourself too: it is a table, culture jars stand on it.

## He makes the food himself (level 3)

![An example: a food bench with jars, a food maker beside it, water, a chest and a furnace nearby](../images/food_bench_setup.png)

On level 3 he keeps a **stock of every food his tanks need** in his chests: what the animals of his tanks eat (their diet and the
size of the food; when there are young, the fry food first). The stock is **16** of each, set in his menu from 4 to 64 (tab Work,
**Food stock**; setting <Setting key="features.aquaristNpc.foodMaking"/>). He makes it down to the raw materials:

* **crafts** at the bench the cultures (infusoria, hay infusion, artemia, rotifers, phytoplankton, green water, crickets, fruit flies)
  and salt water bottles, only Bettacraft's food recipes;
* **fills** empty bottles and buckets at **water within 16 blocks** of his basin: plain water everywhere, swamp water in a swamp
  and salt water in the sea when he needs those (buckets only at endless water); daphnia sometimes come up with swamp water;
* **smelts** in **furnaces and smokers within 16 blocks** of his basin: dried kelp, mosquito larvae, almond leaves, sea salt
  from calcite. He only loads a furnace whose input and output are **empty** (fuel already in it he may use), adds fuel from
  his chests (coal and charcoal first) and takes out only what he put in: your own loads stay untouched; salt comes out as a
  bottle or bucket of salt, which he crafts to sea salt at the bench (the container goes back into his chest);
* keeps **daphnia barrels and tubifex dishes** within 16 blocks of his basin running: water from buckets, starters (daphnia,
  tubifex), food (yeast he crafts of a brown mushroom and sugar, green water cultures he sets up, mulm, plant trimmings), mud for
  the dish and empty bottles for the barrel from his chests; he harvests them
  too. He places no barrel or dish himself; a barrel in the dark is reported (it needs light);
* puts the cultures as **jars** onto the free places of the bench and loads the **food makers** beside it with the recipe of a food
  that is short.

**What he needs**, by level:

| Level | Put into his chest (or near) |
|---|---|
| 1 | glass bottles (for the larvae) |
| 2 | also organic matter (rotten flesh, worms ...), water buckets, artemia cysts, salt water bottles |
| 3 | also the raw materials: glass bottles and buckets, leaves, wheat or hay, artemia cysts, salt (or calcite, or sea water), kelp, wheat, any protein (raw fish, worms, insects, eggs ...), bone meal, fuel; for barrels and dishes brown mushrooms and sugar, mulm, mud, daphnia, tubifex; water and a furnace within 16 blocks of his basin, free places on the bench |

When something is missing he says so once a day (for up to three foods), and a right-click on the bench shows **what he lacks,
per food**: for each food only the closest way to make it (two ways that are equally close as "or"), e.g. "Betta Pellets: Raw Cod,
Raw Salmon or a similar item" or "Bottle of Rotifers: Bottle of Phytoplankton (grows from: Phytoplankton Culture)". An item of a group (any raw fish,
any leaves) is named by two examples, an ingredient that grows says where; what all ways lack comes first, a food is never its own
ingredient (it is "a starter"), and a bench full of ripening jars is no lack. Swamp water or salt water is only named when no other way exists (infusoria come from a hay infusion
too). His menu shows the first food; the mouse on that line shows all of them. Level 1 and 2 make nothing themselves; the bench
says so too.

## Obtaining

Crafting:

<RecipesFor id="bettacraft:food_bench" />
