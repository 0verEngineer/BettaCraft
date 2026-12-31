---
navigation:
  title: Hired aquarist
  icon: minecraft:emerald
  parent: getting_started.md
  position: 40
feature: aquaristNpc.enabled
---

# Hired aquarist

![The hired aquarist at his workplace: breeding basin, chest, reservoir and his bed](../images/hired_aquarist.png)

Once you keep a few aquariums and have bred something, an **aquarist** comes by and offers to look after your tanks. He
is a person of his own (not a villager, not the [aquarist villager](aquarist.md) who only trades): a man or woman in a
teal rubber apron with blue gloves and rubber boots, with a first name. Hired, he lives in a bed near a breeding basin,
takes his wage every morning and **really walks to your tanks** to feed, change water, clean, trim and move the young.

The first name says whether the aquarist is a woman or a man, and the menus, the chat and the overlays say "she" or "he"
accordingly (a name tag with another name keeps it). This page says "he" for short.

## When he comes

* Each player gets his own aquarist. He comes when **you** own at least **3 tanks** and **bred something** (any breeding
  advancement: a betta spawn, a litter, young shrimp, a clutch ...), by day, while you are **near one of your tanks** (within
  32 blocks, at most 16 blocks above or below it, <Setting key="hiredAquarist.arrivalRadius"/>; not far away in a cave), 10 to 20 blocks from
  you; he walks up to you.
* He offers his work in the chat with two buttons, **[Hire]** and **[No, thanks]**; right-click him for the same offer in
  his window. He waits one in-game day for the answer.
* **Refused** (or not answered), he leaves. The next one comes after **5 to 10 in-game days and another breeding**. The
  same holds when a hired aquarist leaves (no wage, no home, dismissed).
* `/bettacraft aquarist status` tells you why none has come yet.

![His offer](../images/hired_aquarist_offer.png)

## His home and wage

* He needs a **free bed** and a **free [breeding basin](aquarist.md)** (his workplace) within 32 blocks of where he
  stands when you hire him. He takes them for himself (no villager uses them then).
* **Assign basin, bed and chest** (tab **Work** of his menu): **Assign...** next to the basin, the bed or the chest, then right-click the
  free breeding basin (an occupied one is refused), the bed or the chest (barrels and the storage of other mods too) within 32 blocks of his basin; **Auto** gives it back and he looks by himself again.
  A second chest, the **plant chest**, takes the plants he trims and thins out; without one, or when it is full, they go into his
  chest (setting <Setting key="features.aquaristNpc.plantChest"/>).
  Without an assigned chest:
* **Chests next to the basin** (any side, also diagonally; barrels and the storage of other mods too) hold what he needs:
  the **food** for the tanks, the **cuttings** he brings back, and his **wage**.
* Water for the water changes comes from a **reservoir**, a pipe, another mod's tank or a water source **next to the
  basin** (salt water for salt tanks). For fresh-water tanks he also walks to **endless water within 16 blocks** of the
  basin, also up and down (a pool of at least 2 x 2 water blocks; server config <Setting key="hiredAquarist.foodRange"/>) and fetches it
  there; he needs no bucket for it. A **single** water block or a water-filled slab he never uses up: he says so and where it is.
  Salt and brackish tanks never take tap water for a water change: they need a reservoir or pipe with water of their salt next
  to the basin (topping up after evaporation is plain water, see below). Without water he says what is missing ("put a water
  block, a reservoir or a pipe right next to my breeding basin at ..., or have a water source within 16 blocks of it"; for a salt
  tank that it needs salt water).
* **Wage:** every morning **1 emerald**, or **3 pieces of food** (bread, cooked fish ...) when there is no emerald. The
  first day is free. Without his wage he works at **half speed**; after **3 days** without wage (or without a bed and a
  basin) he leaves.
* At night (from 6 in the evening to 6 in the morning) he sleeps in his bed; in the morning he gets up, also when his part of the
  world was unloaded while he slept, and without his bed he gets up at once. He cannot be hurt (only `/kill` removes him), runs away from monsters, cannot be pushed,
  leashed or caught, and only you (or an operator) can use his menu. A name tag renames him (only yours).

## His tasks

Right-click him: his menu has five tabs (the tab Friend only at the one who recommends friends, see below). **Work** shows his basin, bed and chest (with the buttons to assign them), the wage and the seven
tasks: click a task's name to switch it on or off, the number to set its level 1 to 3. **Rearing tanks** and **Tanks** are described below.

| Task | What he does | Level 1 / 2 / 3 |
|---|---|---|
| Feeding | takes food from the chests (live food first, several kinds in turn) and feeds every tank; not tanks whose own feeder has food (an empty or switched-off feeder does not count: then he feeds) | once / twice / three times a day |
| Water change | carries water from the reservoir at the basin (or a water source nearby) and changes it, when the interval of the [water change controller](../equipment/water_change.md) has passed or the water is bad; in a small tank (less than a bucket) in whole **bottles** of 250 mB, at least one, never below the minimum fill. Once a day he also **tops the water up** to the tank's water target (see below) | 15 / 25 / 35 % |
| Algae | scrapes the algae off the glass | from 50 / 30 / 15 % algae |
| Plants | thins out floating plants and trims grown aquarium plants; plants and cuttings go into the chest | from 90 / 75 / 60 % cover, full-grown / nearly / half-grown plants |
| Moving young | carries young bettas, young tankmates and froglets into one of his **rearing tanks** (tab Rearing tanks), in **empty fish bags** (or buckets) from his chests that he brings back empty; without any he tells you and the young stay (setting <Setting key="features.aquaristNpc.bags"/>) | 2 / 4 / 8 per trip |
| Food | breeds live food at the [food benches](../food/food_bench.md) near his basin: harvests the jars, tubs and hatcheries, refills them, works the food makers, sets up new jars and tubs and (level 3, the default) makes every food his tanks need himself, keeping the **food stock** of his menu (16 of each) | harvest / also refill and food makers / also set up and make the food |
| Warnings | tells you in the chat what is wrong (with a map mod also as a waypoint at the tank, when your waypoint switch is on there) | sick animals and too little water / also temperature, water, hunger, crowding / also the breeding warnings |

In his hand he holds what he does: at a tank the food he gives (live food first), the algae scraper for the algae, the shears
for the plants, nothing for a look at the warnings; water bottles or a bucket for the water, a fish bag for the young. Off work
his hand is empty.

He keeps quiet about what he puts right himself: hungry animals while his feeding is on for the tank and there is food in
his bag or chest, bad water while his water change is on and there is water at the basin. He tells you only when he cannot
solve it (no food, no water, the task switched off for the tank, a tank he does not get to) or when it is still not solved
after a day, and the same warning of a tank at most once a day. Each message names the tank by its name and coordinates,
without a name by its coordinates only: `Tank "Team 3" (120, 64, -30): the animals are hungry`,
`I can't get to the tank (120, 64, -30).`

**His daily report** (<Setting key="hiredAquarist.chatReports"/>, default `DAILY`): what he lacks for his tanks (food that suits the animals, food
for his food making, water, bags, room in his chests ...) he does not say tank by tank, but in **one short message at work start**
for all of his tanks: the first 3 points, the same problem of several tanks once (`3 tanks (... and more)`), the rest as
`(and 2 more: see my menu and the food bench)`; the details stay in his menu, at the food bench and on the monitor. `CHANGES`
says that report only when its problems changed since the last one, `OFF` says none. A **missing way** he says at once, but at
most **once a day** in all; the **warnings** of a tank (hungry animals, too little water ...) stay single and immediate.

He looks after up to **16 tanks within 32 blocks** of his basin (the nearest first) and only tanks that are **loaded**.
Each round he fetches what he needs at the basin, walks from tank to tank and brings the cuttings and the unused food back.
After every feeding (yours by hand, a feeder's, his) and every second in the tank's care, the warnings still open at the
tank are looked at again: one that is gone (the animals ate, the water is back) takes its waypoint away at once, without him
having to walk there. The waypoint names every warning still open ("Tank alarm: Reef (too little water, hunger)"); a
[monitor](../equipment/monitor.md) alarm on the food value says "feeder nearly empty", since it watches the feeder, not the
hunger of the fish.
Everything he carries goes back when he leaves; the young go back into their tank when the rearing tank does not take
them (full, wrong water) or into a chest as a filled fish bag when even that fails.

![His menu](../images/hired_aquarist_menu.png)

## Topping up the water

Evaporation lowers the water of open tanks. With his task Water he **tops every tank up once a day** to its **water target**
(when it is more than 2 %, at least a bottle, below it), with plain water, also a salt water tank (the salt stays in the tank).
The tab **Water** of the [tank menu](../aquarium/menu.md) shows the target:

* **Automatic** (default): full; a paludarium or terrarium up to the top of its water part, so the land stays dry; once you
  filled the tank by hand or through pipes, the level you filled it to.
* **Use level now** sets the level of now as the target (rounded up to whole bottles); **Automatic** sets it back.
* A level sensor at the tank sets its own target; with a water change controller that tops the tank off he leaves it to the
  controller. Setting <Setting key="features.aquaristNpc.topUp"/>.
* A **paludarium or terrarium** (its land seen by the climate) keeps its land dry whatever the target says: he fills it at most
  to the top of its water part, in whole bottles below it, also with a target from the menu, a sensor or a filling by hand.

![The water tab of a paludarium: the target and Use level now](../images/menu_water_target.png)

![A paludarium and a terrarium with a pool after his top-up: the land stays dry](../images/paludarium_topped_up.png)

## What he uses near his workplace

Everything within **16 blocks** of his breeding basin, also 16 up and down (<Setting key="hiredAquarist.foodRange"/>, 8 to 32), as long as he
finds a way there:

| Block | What he does |
|---|---|
| [Food bench](../food/food_bench.md) | crafts there; culture jars only on the bench |
| [Larva tub](../food/larva_tub.md), [artemia hatchery](../food/artemia_hatchery.md) | harvests, refills (also with plant trimmings) |
| [Food maker](../food/food_maker.md) | takes the food out, takes the empty bottles out, loads a batch; a maker that is not working but still holds leftovers he empties into his chest (what he can use at once he loads again), only as much as his chests take ("chests full" in his food message otherwise) |
| [Daphnia barrel](../food/daphnia_barrel.md), [tubifex dish](../food/tubifex_dish.md) | water, starter, food (yeast he crafts, green water he sets up), harvest |
| Furnace, smoker | dried kelp, mosquito larvae, salt (level 3) |
| Composter | plant trimmings in, bone meal out (<Setting key="features.aquaristNpc.plantFood"/>) |
| Water canister (set down, or in his chests) | fills the bottles of his food making with its water before he walks to the water; without water near him he takes its matching water for tanks in whole bottles (plain or swamp water for fresh tanks and top-ups, salt water for a sea water tank's water change) (<Setting key="features.liveFood.canisterBottles"/>) |
| Water | bottles and buckets for the food, water for the tanks |

* **Minecraft recipes:** for the ingredients of his food he also crafts the Minecraft recipes that lead to them at the food bench,
  down to the raw materials (sugar of sugar cane for yeast, bone meal of bones, glass bottles of glass, bowls of planks); never a
  recipe of another mod, and only what a food he makes needs (<Setting key="features.aquaristNpc.vanillaRecipes"/>).
* **Plant trimmings:** what he trims goes into his plant chest. With his food making he takes ingredients from it too (the kind
  he has most of first): organic matter for the larva tub, tubifex food, hay infusion, compost.
* **Filter mulm:** a tank with an internal, corner, sponge or external filter and no filter of its own media he washes out at
  most every three days: one mulm (two with many animals) into his chest, food for a tubifex dish
  (<Setting key="features.aquaristNpc.filterMulm"/>). His gravel vacuum now and then brings up tubifex.
* **No food:** an empty chest he names with its place; food that no animal of a tank eats he names with the animals and what
  they want, e.g. "Nothing in my chest suits the animals of Tank "Reef" (12, 64, -30). 2 Leopard Geckos want Crickets, Fruit Flies."

## How he gets around

* He walks to a **place to stand** next to his basin, his chest, a water source or a tank: a free place with floor under it, room
  for him (two blocks high) and a free view of the block or the glass, within reach. Of all of them he takes the best one he
  **can reach**; a raised basin at a wall or a tank whose back is built up is no problem as long as one side is free.
* **Doors:** he opens **wooden doors, fence gates** and the **wooden trapdoor** on top of a ladder on his way and shuts each
  one behind him as soon as he is through, also one that was open before; both wings of a double door together. Iron doors
  and iron trapdoors stay shut: build him a wooden one.
* **Ladders:** he climbs **ladders, vines, scaffolding** (and the ladders of other mods) up and down, also through a wooden
  trapdoor at the top that lies against the ladder. Where stairs lead there too, he takes the stairs.
* **No way:** when he finds no way (also not with a second, longer search for long detours), he does not walk against the
  wall: he says so at once (at most once a day) and where he stands, e.g. `I can't get to the tank (120, 64, -30) (no way from (100, 64, -20)).`,
  and leaves that place out of his rounds for a minute. When you assign him a breeding basin he tells you at once if he finds
  no way to it.
* He keeps his way while he gets on and only looks for a new one when he stands still or a block on it changed.
* **`/bettacraft aquarist path`** (near your aquarist, or `/bettacraft aquarist path <aquarist>` for operators) shows the way he
  would take now, to his current job or else to his basin, for ten seconds: the places to stand (white sparks), the way (green
  when it gets there, flames when not) and where it ends, and in the chat whether it is complete, its steps, the nodes searched
  and where it ends. With the debug log (area `aquarist`, see [bug reports](../settings/bug_reports.md)) every search of his
  is written there too.

## Whose tanks (multiplayer)

He only works at tanks he may touch; he checks it again right before every job:

* **your own** tanks (the owner is who placed the tank; a tank without an owner goes to the next player who opens it);
* with **FTB Teams** the tanks of the members of your party (server config <Setting key="hiredAquarist.ftbTeams"/>);
* tanks of other players only when their owner **released** them: the **A** button in the [tank menu](../aquarium/menu.md)
  (owner or operator) switches between "the owner's aquarist" (A), "every player's aquarist" (A+, for friends who share
  their aquarist's work) and "no aquarist" (A-);
* **never locked tanks** (the lock of the tank menu) and never tanks of strangers.

His menu lists the tanks around his workplace (none without a workplace) and whether they are his employer's, the team's, released,
foreign, locked or unwanted.

## Rearing tanks and what he does where

* **Several rearing tanks** (up to 5; tab **Rearing tanks**): choose a tank with the arrows and put it in with the **check mark** at the right. The young go
  into the **first** rearing tank in the list that takes them (the species, the salt and room). Each rearing tank can be limited to species (the
  button at its row opens a list to tick; nothing ticked: all species). The ✕ takes a tank out of the list. The rearing tank of an
  older version stays his rearing tank.
* **Per tank** (tab **Tanks**): click a tank in the list, then switch the six tank tasks (all but Food) on or off for that tank. By default he does everything
  at every tank he may work at; a tank with some tasks off shows "4 of 6 tasks".

![The tank menu with the aquarist button](../images/hired_aquarist_tank_menu.png)

## A team of aquarists

You can have **up to 3 aquarists** (server config <Setting key="hiredAquarist.maxAquarists"/>, up to 10; 1 = only one). Only the first
comes by himself. Every further one is a **friend** whom your aquarist recommends: the one who has worked for you longest
(marked ★). The tab **Friend** of his menu shows each condition with ✔ / ✘ and how far you are ("a friend in 3 days"):

* he worked **7 in-game days without a break** (his wage paid every morning), and 7 days went by since the last hiring;
* **enough work**: you own **3 tanks per aquarist**, the friend included (the second from 6 tanks, the third from 9);
* **another breeding** since the last hiring;
* **no trouble** in the last 3 days: no aquarist of the team went without his wage and no tank in their care had bad water
  (a professional does not recommend a friend into a badly run business);
* the team is not full.

When everything holds he tells you in the chat ("My friend ... is looking for work - talk to me") with a button that
opens his menu at the tab Friend, and the tab shines. **[Hire him]**: the friend comes to him and takes a free bed and a
free breeding basin nearby. Without them he waits next to the one who recommended him (5 days, `friendHomeGraceDays`)
and does not work yet; his tab Work shows what is missing, so you can build them afterwards. **[No, thanks]**: the next
friend after 5 to 10 days and another breeding. When the team is full the tab says "Team full (3/3)".

* **No double work:** every tank is looked after by **exactly one** aquarist: the one whose basin is nearest. On the tab
  **Tanks** click a tank: the button at the right shows who looks after it; click it to give the tank to the next
  aquarist of the team (after the last one it goes back to the nearest). The list shows the tanks of the others as
  "Lena looks after it".
* **Each his own:** bed, breeding basin, chests, rearing tanks and wage are his own (assigned as above, or automatic).
* The tab **Team** in **every** aquarist's menu lists all of them: name, status, tanks, workplace.
* If the first leaves (dismissed, unpaid, `/kill`), the one who has been with you longest recommends the friends from then
  on. Only when nobody is left does a new first aquarist come by himself again.
* The releases A / A+ of the tank menu hold for all aquarists of the owner. Each player has his own team and limit.
* `/bettacraft aquarist status` lists your team and the conditions of the next friend.

![The tab Team: every aquarist of the employer](../images/hired_aquarist_team.png)

![The tab Friend: the conditions of the next friend, then the offer](../images/hired_aquarist_friend.png)

## Settings

Config <Setting key="features.aquaristNpc.enabled"/> (on by default). Off: no aquarist comes, hired ones only wait (they work again when
it is on), the tank menu hides the button. Server config <Setting key="hiredAquarist.*"/>: tanks needed (`minOwnTanks`, 3), how near one of them (`arrivalRadius`, 32), the wait
after a refusal (`returnDaysMin` 5, `returnDaysMax` 10), how long he waits for an answer (`offerDays`, 1), tanks and radius
(`maxTanksCared` 16, `workRadius` 32, `homeRadius` 32), the wage (`wage`, `wageEmeralds` 1, `wageFood` 3,
`unpaidDaysUntilLeave` 3, `unpaidWorkSpeed` 0.5) and FTB Teams (`ftbTeams`); the team (<Setting key="features.aquaristNpc.team"/>, on by
default; off: no friend is recommended, those hired stay): `maxAquarists` 3, `friendAfterDays` 7, `tanksPerAquarist` 3,
`friendCalmDays` 3, `friendHomeGraceDays` 5. Operators: `/bettacraft aquarist arrive [player]` lets one come now,
`/bettacraft aquarist friend [player]` makes the first recommend his friend now.

![The four looks of the aquarists](../images/hired_aquarist_looks.png)
