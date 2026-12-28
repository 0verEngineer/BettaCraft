---
navigation:
  title: Food maker
  icon: bettacraft:food_maker
  parent: food.md
  position: 30
item_ids:
  - bettacraft:food_maker
---

# Food maker

<ItemImage id="bettacraft:food_maker" scale="2" />

![A food maker with its crank next to a tank](../images/food_maker.png)

The food maker makes fish food in **batches** from vanilla ingredients and live food. Put the ingredients into its four
input slots; after a batch (10 seconds) the food lies in the output slot.

![The window of the food maker](../images/food_maker_menu.png)

* **Product:** choose it with **\<** and **\>**, or leave it on **Automatic**: then it makes the recipe with the most
  ingredients the inputs hold (fish, wheat, kelp and sugar give flakes, not pellets).
* **Spring:** without power it runs on a spring. Right-click it with the [crank](../equipment/crank.md) to wind it (hold
  the button): the crank turns a quarter and the ratchet clicks at every click. About five seconds fill it, and a full
  spring works for **one in-game day** (<Setting key="foodMaking.springTicks"/>). The bar on the left shows how much is left.
* **FE:** while power costs are on (<Setting key="power.costs"/> `EASY` or `HARD`) it takes
  <Setting key="foodMaking.makerFePerTick"/> FE per tick while it works; the bar shows the stored FE. When the FE is short it runs on its
  spring (the brass gauge beside it), so it also works without a generator.
* A redstone signal pauses it. A comparator reads how full the output is.

| Food | Batch | Ingredients |
|---|---|---|
| Betta pellets | 12 | a protein (raw fish, seafood, worms, insects, tubifex, daphnia, artemia, an egg<Tech>, `#bettacraft:food_protein`</Tech>), wheat, dried kelp |
| [Fish flakes](food_variety.md) | 12 | a protein, wheat, kelp, sugar |
| [Food granules](food_variety.md) | 12 | a protein (spider eye, raw fish, worms, mosquito larvae or artemia nauplii<Tech>, `#bettacraft:granule_protein`</Tech>), 2 wheat, dried kelp |
| Algae wafers | 8 | 2 dried kelp, a vegetable (carrot, pumpkin, melon, beetroot) or 4 plant trimmings, wheat |
| [Shrimp food](food_variety.md) | 8 | kelp, a vegetable or 4 plant trimmings, bone meal |
| [Fry powder](fry_food.md) | 8 | egg, wheat |
| [Frozen food](food_variety.md) | 4 | 4 mosquito larvae, artemia nauplii or daphnia, and ice (also packed or blue ice, snow) |

The recipes are data<Tech> (`bettacraft:food_maker`)</Tech>, so modpacks can add their own; JEI, REI and EMI list them.

## Recipe viewers

![JEI's page of the algae wafers with the + beside the recipe](../images/food_maker_jei.png)

Open the food maker, look up a food in **JEI**, **REI** or **EMI** and press the **+** of its recipe: the ingredients go
from your inventory into the inputs **in the recipe's amounts** (2 dried kelp for the algae wafers), and the food maker
**chooses that recipe** as its product, so it makes what you clicked even if another product was chosen. With **shift**
it puts in as many batches as fit in a stack. Whatever lay in the inputs goes back to your inventory. A **red +** (the
missing slots marked) means an ingredient is missing. **Fast Craft Book** fills the food maker the same way from its book.
The **+** can be switched off (<Setting key="features.compat.recipeTransfer"/>).

## Automation

Hoppers, pipes of other mods and the storage mods use the machine without any special setup: items go into the inputs
from every side and only the food comes out of the output. An **AE2** export bus or interface and an **import bus**, or
the **importer and exporter of Refined Storage**, fill and empty it; with Automatic chosen, a processing pattern only has
to put the ingredients in. The [feeder](../equipment/feeder.md) and the [reservoir](../equipment/reservoir.md) work with
these mods the same way.

## Obtaining

Crafting:

<RecipesFor id="bettacraft:food_maker" />
