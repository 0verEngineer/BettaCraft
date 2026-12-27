---
navigation:
  title: Inhabitants
  icon: bettacraft:fish_bag
  parent: aquarium.md
  position: 60
---

# Inhabitants

## Putting animals in

Right-click the aquarium with a **betta bucket**, any other **fish bucket** or a filled **fish bag**. The animal
appears in the water with all its data. The aquarium must be at least a quarter full. A filled *Fish Bag* of Better Fish
Tanks (+100 mB) and a full *Fishnet* of Fintastic (no water) work as well.

Accepted is every **small water animal** (hitbox up to 0.8 x 0.8), also of other mods: fish, axolotls, tadpoles,
squids (with a fish bag, they have no bucket) and more. Refused are animals that are too big, bosses, hostile mobs, land
animals and giant fish of other mods<Tech> (`#bettacraft:tank_blacklist`)</Tech>; the message says why. Some animals of other mods
(e.g. the Fintastic pleco<Tech>, `#bettacraft:tank_inhabitants`</Tech>) are always welcome. Details and settings:
[Animals of other mods](../settings/other_animals.md).

Other animals keep their own behaviour and have **no needs** in the aquarium; only bettas get hungry, need warmth and
breed. Small water animals that get into the aquarium without a bucket (spawn egg, command) are adopted as well.

## Taking animals out

* **Menu:** open the tank menu, select the animal on the *Animals* tab and click *Bucket* or *Fish bag*. You need an
  empty bucket or fish bag in your inventory. A fish bag takes every animal, a bucket only those with a bucket. The button is greyed out if there is not enough water. The *Fish bag*
  button also fills an empty Better Fish Tanks fish bag (-100 mB) or a Fintastic fishnet (no water).
* **The last water:** an empty bucket (-1000 mB) or bag takes tank water out with the animal. If that would be the last
  water of the tank while other animals stay inside, nothing happens at first: a small screen asks, like before emptying
  a bucket with animals. *Cancel* keeps everything, *Take it out* takes the animal and the water. A bucket of water (or one
  of the same species with room) takes it out without the tank's water. The same goes for the small animals.
* **Directly:** right-click a fish in the aquarium with a water bucket, like anywhere else.

## Emptying buckets, bags and bottles

* **Animals into the world:** an animal bucket, a filled fish or critter bag, a terrarium box, a transport tub or a mob
  jar used on the world (the ground, a pond, the sea from the shore or a boat) first asks in a small screen: *Cancel*
  keeps the animals, *Empty* lets them go. Into an aquarium they go without asking (the net brings them back).
* **Catch guard:** for half a second after you caught an animal its container does nothing, so a second click (a
  bouncing mouse button, a held key) does not let it go again (switch <Setting key="features.equipment.catchGuard"/>).
* **Buckets:** the sea water bucket pours like a water bucket, also into the sea and other water surfaces, into a
  cauldron, from a dispenser and into other mods' tanks and pipes.
* **Bottles** (salt water, swamp water, infusoria, artemia nauplii): sneak + right-click (or right-click into the air)
  pours them out anywhere: a splash, an empty glass bottle, no water block. In an aquarium they work as before.
* An empty fish bag can be shaken out with sneak + right-click.

## Stocking

The stocking counts **fish**. Adults count fully, the young only a little (they are small and eat little):

| Stage | counts as | Config |
|---|---|---|
| egg, larva (in the nest) | 0 | <Setting key="stocking.eggStocking"/>, `larvaStocking` |
| fry | 0.02 | <Setting key="stocking.fryStocking"/> |
| juvenile | 0.1 | <Setting key="stocking.juvenileStocking"/> |
| subadult | 0.3 | <Setting key="stocking.subadultStocking"/> |
| adult | 1 | |

A clutch of 20 young bettas is therefore 0.4 fish as fry, 2 fish as juveniles and 6 as subadults: a big brood needs a
bigger aquarium as it grows. Young animals of other mods (a baby axolotl) count like a juvenile, small animals have
their own shares ([Stocking of the small animals](../invertebrates/stocking.md)). Hover over the animals line of the
[menu](menu.md) overview to see the parts; the *Animals* tab shows for each young betta how much it counts (hover over
its stage).

![The parts of the stocking in the menu: adults, young, small animals](../images/menu_stocking.png)

* One adult per water block is fine.
* From **2 adults per water block** the aquarium is overcrowded: the bettas get stressed and eventually sick
  (see [Health](../bettas/health.md)). The menu shows "Overcrowded!".
* At most **6 fish per water block** fit in at all (young in their fractions: no juvenile fits into a full aquarium).
  Only adults get stressed by overcrowding.
* An aquarium holds at most 64 animals in total, young ones included (<Setting key="tank.maxEntities"/>).

## Predators

Pufferfish, axolotls and the predator fish of other mods eat small fish. See [Fights, flaring and predators](../bettas/fighting.md).

## Live prey

Small prey animals of other mods (<Tech>`#bettacraft:betta_prey`: </Tech>Fintastic fairy shrimp, daphnia and copepods) are live
food: a hungry betta eats one and counts as fed with live food, which also helps breeding.
