---
navigation:
  title: Food and live food
  icon: bettacraft:betta_pellets
  position: 90
item_ids:
  - bettacraft:swamp_water_bottle
  - bettacraft:mosquito_larvae
  - bettacraft:betta_pellets
---

# Food and live food

Bettas need food at least **once a day**. A fish counts as hungry one day after its last meal and gets sick after
7 days without food (see [Health](bettas/health.md)).

## The food chain

<Row>
  <ItemImage id="minecraft:glass_bottle" scale="2" />
  <ItemImage id="bettacraft:swamp_water_bottle" scale="2" />
  <ItemImage id="bettacraft:mosquito_larvae" scale="2" />
  <ItemImage id="bettacraft:betta_pellets" scale="2" />
</Row>

1. **Swamp water:** use a glass bottle on water in a swamp. Whether water counts as swamp water depends on the biome
   of the water block you click. You get a <ItemLink id="bettacraft:swamp_water_bottle" />;
   sometimes a bit of [duckweed](plants/floating_plants.md) comes up with it.
2. **Mosquito larvae:** heat the bottle in a furnace, smoker or on a campfire and the larvae hatch, or breed them in a
   [larva tub](food/live_food.md). Mining mud in a
   swamp sometimes drops <ItemLink id="bettacraft:mosquito_larvae" /> as well, if you carry an empty glass bottle for them.
3. **Betta pellets:** a protein (raw fish, seafood, worms, insects, an egg ...), a live food (mosquito larvae, worms, crickets, fruit flies, tubifex, daphnia, artemia), bone meal and dried kelp give 8: no fish needed, two mosquito larvae do
   <ItemLink id="bettacraft:betta_pellets" />.

| Food | Feeds | Special |
|---|---|---|
| Betta pellets | up to 4 animals | everyday food from the juvenile stage on |
| Mosquito larvae | up to 4 animals | live food: a breeding pair gets in the mood twice as fast |
| [Tubifex](food/tubifex_dish.md) | up to 4 animals | live food: conditions twice as long as the others |
| [Daphnia](food/daphnia_barrel.md) | up to 4 animals | live food, also for tankmates, frogs and seahorses |
| [Fish flakes](food/food_variety.md) | up to 4 animals | float: a favourite of the midwater fish, hardly reach the bottom fish |
| [Food granules](food/food_variety.md) | up to 4 animals | sink: the bottom fish get their share |
| [Frozen food](food/food_variety.md) | up to 4 animals | eaten like live food, keeps; a favourite of bettas, bottom fish and seahorses |
| [Shrimp food](food/food_variety.md) | the small animals | only shrimp, crayfish and snails eat it |
| [Infusoria, artemia nauplii](food/fry_food.md) | 20 fry | only for fry |

**Portions:** one item of food (a pellet, a portion of live food, flakes, granules, frozen food) is 4 portions, fry food
20. Every animal that eats the food takes one portion: bettas, tankmates, dwarf clawed frogs, terrarium animals and the animals
of other mods. A feeder or the aquarist uses as many items as there are hungry mouths (one item per 4); a right-click by
hand throws in one item.

* The **bettas eat first**, the hungriest first; then the tankmates, the frogs, the tadpoles and the plankton larvae, the
  terrarium animals and the animals of other mods.
* The **small animals** of a tank (shrimp, crayfish, snails, hermit crabs) count together as one mouth, and so do the
  **tadpoles** and the **plankton larvae** of a reef tank.
* **Leftovers sink:** the clean-up crew of a terrarium and the small animals eat what nobody else took (if the others ate
  it all, the small animals get the crumbs).

The [food maker](food/food_maker.md) makes pellets, flakes, granules, algae wafers, fry powder, shrimp food and frozen food
from vanilla ingredients. Different foods suit different species differently, and a **varied diet** helps the fish
recover faster (see [Food variety](food/food_variety.md)).

## Food sizes

Not every food fits every mouth (setting <Setting key="features.foodVariety.foodSizes"/>):

* **Worms and grubs** (the worms of other mods,<Tech> item tag `#bettacraft:food_size/large`</Tech>) are too big for bettas, small fish,
  dwarf clawed frogs, tadpoles and the small animals. Only the [big fish](big_tanks.md), the terrarium animals and the animals of
  other mods eat them.
* The **finest food** (infusoria, rotifers, artemia nauplii, phytoplankton and fry powder<Tech>, `#bettacraft:food_size/tiny`</Tech>) does
  not feed a big fish or a terrarium animal; fry, shrimp and the small fish take it.

## Food of other mods

Fish food and worms of other mods count as our food when that mod is installed (all through item tags, no mod is needed):

<IfMod id="fishofthieves">

* **Fish of Thieves:** earthworms, grubs and leeches are live food (large); they also go into the [larva tub](food/larva_tub.md)
  and, as protein, into food granules.

</IfMod>

<IfMod id="aquaculture">

* **Aquaculture:** the worm is live food (large), larva tub matter and granule protein; its raw fish fillet makes pellets.

</IfMod>

<IfMod id="actuallyadditions">

* **Actually Additions:** the worm is live food (large), larva tub matter and granule protein.

</IfMod>

<IfMod id="betterfishtanks">

* **Better Fish Tanks:** the raw minishrimp is live food, the pellet mix is everyday food.

</IfMod>

<IfMod id="fintastic">

* **Fintastic:** its fish feeds are everyday food; copepods are the finest food.

</IfMod>

## Feeding

* **By hand:** right-click the aquarium with the food. The food particles sink and the bettas swim to them. The
  hungriest fish eat first. If nobody in the aquarium eats that food, you get a message and keep it.
* **Automatically:** an [aquarium feeder](equipment/feeder.md) on the aquarium feeds 1 to 3 times a day. The animals
  prefer live food: the feeder gives live food first and the rest only to those that have not eaten yet. Its slots take
  turns, so several foods in it give a varied diet.
* **Live food through pipes:** a [live food pump](food/live_food_pump.md) next to a breeder pumps live food into the
  tanks on a schedule.

Overfeeding does the fish no harm, but a fish fed again within half a day was not hungry: its portion
rots in the water unless the small animals eat it (see [Water quality](aquarium/water_quality.md)).

## In this chapter

<SubPages icons={true} />

## Obtaining

* <ItemLink id="bettacraft:swamp_water_bottle" />: **Glass bottle** filled with water in swamps.
* <ItemLink id="bettacraft:mosquito_larvae" />: **Breaking mud** in swamps: 4 % per block, with an empty glass bottle in your inventory.
* <ItemLink id="bettacraft:betta_pellets" />: **[Aquarist villager](getting_started/aquarist.md)** (Novice): 8 for 1 emerald; one of about 4 in this offer (setting <Setting key="features.sources.aquaristVillager"/>).
* <ItemLink id="bettacraft:betta_pellets" />: **[Food maker](food/food_maker.md)**: 1 × <ItemLink id="bettacraft:mosquito_larvae" /> + 1 × <ItemLink id="minecraft:wheat" /> + 1 × <ItemLink id="minecraft:dried_kelp" /> → 12.

Crafting:

<RecipesFor id="bettacraft:mosquito_larvae" />
<RecipesFor id="bettacraft:betta_pellets" />
