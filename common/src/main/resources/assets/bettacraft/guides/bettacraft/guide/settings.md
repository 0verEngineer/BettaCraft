---
navigation:
  title: Settings and other mods
  icon: minecraft:comparator
  position: 120
---

# Settings and other mods

## Server config (per world)

| Option | Default | |
|---|---|---|
| `tank.maxSizeX/Y/Z` | 16 | largest aquarium (up to 64), the bounding box for free shapes |
| `tank.freeShapes` | true | any connected shape (L, T, steps); false = cuboids only |
| `tank.maxEntities` | 64 | animals per aquarium |
| `tank.hardCapPerWaterBlock` | 6 | adults per water block at most |
| `tank.overcrowdedPerWaterBlock` | 2 | adults per water block from which the fish get stressed |
| `tank.minFillToInsert` | 0.25 | fill needed to put animals in |
| `inhabitants.allow`, `inhabitants.deny` | empty | animals always / never allowed in aquariums<Tech> (`modid:name`, `modid:*`)</Tech> |
| `inhabitants.maxHitbox` | 0.8 | largest animal (hitbox width and height in blocks) |
| `inhabitants.refuseHostile` | true | no hostile mobs in aquariums |
| `inhabitants.tadpoles` | LEAVE_AS_FROG | a grown tadpole hops out as a frog; STAY_TADPOLE = it stays a tadpole |
| `inhabitants.outgrown` | BAG_IN_FRONT | an animal that grew bigger than `maxHitbox` in the aquarium waits in a fish bag in front of it; KEEP = it stays |
| `care.mode` | NORMAL | NO_DEATH = needs and sickness, but nobody dies; DECOR = no needs at all (see Presets under Feature switches) |
| `health.daysUntilSick` | 7 | days of hunger or wrong temperature until sick |
| `health.daysSickUntilDeath` | 14 | sick days until death |
| `health.bothBadMultiplier` | 2 | faster stress with two bad conditions |
| `health.recoveryPerDay` | 2 | sick days healed per good day |
| `health.hungryAfterDays` | 1 | days after a meal until a betta is hungry again |
| `health.oldAge.enabled` | false | death of old age of bettas and tankmates (`years` 2, `daysPerYear` 96) |
| `temperature.tauDays` | 0.1 | how fast the water changes its temperature |
| `temperature.toleratedMin`, `toleratedMax` | 24, 30 | water temperatures bettas tolerate (°C); the best range is `breeding.minTemp` to `maxTemp` |
| `breeding.*` | | temperatures, nest time, eggs, survival, female cooldown and damage, males eating fry, mutation, mirror training (`mirrorReadinessBonus` 1.25), days live food keeps a fish conditioned (`conditioningDays` 2) |
| `combat.*` | | `malesFight`, `fightDays`, `predatorAttacksPerDay`, `healPerDay` |
| `food.fryPerItem`, `food.cultureDays` | 20, 1 | fry per bottle, days a culture needs |
| `stages.*Days` | | duration of the life stages |
| `sizes.betta` | NORMAL | how big the [bettas](bettas.md#size) are drawn, with their hitbox: NORMAL or LARGE (the size before 1.28); only the look, works at once for every player |
| `interior.defaultScale` | 16 | 4, 8 or 16 interior blocks per tank block (new aquariums) |
| `interior.substrateCostsBlock` | true | substrate costs a block |
| `interior.trowelFloorsPerBlock` | 2 | floor blocks one block covers with the [substrate trowel](equipment/substrate_trowel.md) (1 to 16) |
| `interior.trowelFillArea` | 64x64 | the rectangle ("width x depth") a fill of the substrate trowel stays in |
| `interior.maxRenderedBlocks` | 262144 | limit of the miniature |
| `interior.leaveSneakTicks` | 60 | how long to sneak (and look up) to leave |
| `interior.leaveLookUpDegrees` | 60 | how steeply up you have to look while sneaking to leave (0 = sneaking alone) |
| `interior.syncRange`, `preparationBudgetMs` | 96, 8 | players this close get the miniature; server time per tick for building new interiors |
| `drops.artemiaFromSandChance` | 0.04 | a jar of artemia cysts from sand (one jar is one culture) |
| `waterQuality.qualityEnabled` | true | water quality on (loss per day 0.01, per animal 0.04, per overfed portion 0.01, filters remove 0.8, bad below 0.35) |
| `waterQuality.externalFilterBlocks`, `internalFilterBlocks` | 32, 16 | water blocks a filter keeps clean |
| `evaporation.evaporationEnabled` | true | open tanks lose water (`mbPerBlockPerDay` 20) |
| `waterchange.difficulty` | NORMAL | [nitrate](aquarium/nitrate.md): OFF, EASY (25 % every 20 days), NORMAL (14 days), REALISTIC (7 days) |
| `waterchange.nitrateStressFrom`, `nitrateLethalFrom`, `plantUptake`, `referenceFishPerBlock` | 50, 120, 1.2, 0.5 | less breeding and more algae from, bad water from, uptake of dense plants, a normally stocked tank |
| `chemistry.tdsPerDay`, `remineraliserPpm`, `leafBlocks`, `leafHalfLifeDays` | 0.6, 400, 1.0, 7 | [water chemistry](aquarium/water_chemistry.md): TDS from food and waste per day, TDS of a remineralising salt per bucket, water blocks an almond leaf colours, days until half of its tannins are gone |
| `co2Dosing.co2PerBubble`, `co2StressFrom`, `co2LethalFrom`, `co2Breath`, `co2PlantUptake` | 150, 35, 50, 2, 30 | [CO2 dosing](equipment/co2.md): mg/L a day one bubble per second gives a water block, CO2 that stresses and that harms the animals, breath per animal, uptake of a densely planted aquarium |
| `co2Dosing.bioCo2Bubbles`, `bioCo2Days`, `cylinderBubbleDays`, `stationTicksPerCylinder`, `stationFe`, `foreignCo2Mb` | 1, 4, 60, 24000, 20, 1000 | bubbles and days of bio CO2, days a cylinder lasts at one bubble per second, ticks of burning to fill one, FE of the compressor, mB of another mod's CO2 per cylinder |
| `osmosis.roRate`, `roPumpBoost`, `roPumpFe`, `roWastePerPart`, `roMembraneBuckets`, `roPrefilterBuckets` | 1, 4, 20, 3, 128, 32 | [reverse osmosis unit](equipment/reverse_osmosis.md): mB per tick, how much faster with FE, FE per tick, waste water per part, life of membrane and prefilter |
| `dosing.calciumPerMl`, `alkalinityPerMl`, `magnesiumPerMl`, `tracePerMl`, `magnesiumDropPerDay`, `traceUsePerDay`, `canisterMl`, `maxMlPerDay` | 2, 0.07, 4, 0.15, 1, 0.04, 500, 100 | [dosing pump](saltwater/dosing_pump.md) and [reef chemistry](saltwater/reef_chemistry.md): what one mL adds to a water block, magnesium loss and trace element use per day, mL of a canister, most mL per day of a channel |
| `pipes.glassPipeRate`, `steelPipeRate`, `pumpRate` | 50, 250, 200 | [pipes and the water pump](equipment/pipes.md) in mB per tick |
| `pipes.pumpFePerTick` | 8 | FE of water pumps, filter pump heads, and water change controllers (with `power.costs`) |
| `crucible.meltTicks`, `fePerTick` | 200, 20 | [crucible](equipment/crucible.md): time of a melt, FE instead of fuel |
| `multiblockFilter.spongeBlocks`, `ceramicBlocks`, `carbonBlocks`, `peatBlocks`, `dirtPerDay`, `maxChambers` | 12, 24, 16, 6, 0.04, 16 | [multiblock filter](equipment/multiblock_filter.md): water blocks per medium, how fast media clog, chambers at most |
| `power.costs` | OFF | [power](equipment/power.md): OFF (no device needs FE), EASY (a third of the FE values), HARD (the FE values) |
| `power.heaterFePerBlock`, `coolerFePerBlock`, `filterFePerTick`, `lightFePerTick` | 8, 8, 10, 4 | FE use (HARD; EASY a third) |
| `power.storePerWaterBlock`, `storePerCabinet`, `crankFePerClick` | 80000, 20000, 6500 | the tank's one energy store: per water block, per cabinet, FE of one crank click |
| `foodBreeding.*` | | larva tub (`larvaTubDays` 2, `larvaTubYield` 3) and artemia hatchery (`hatcheryDays` 1, `hatcheryYield` 2); at most 16 per batch |
| `liveFood.*` | | [tubifex dish](food/tubifex_dish.md) (`tubifexDays` 4, `tubifexRoom` 8, `tubifexConditioning` 2, `poorTubifexStress` 0.5), [daphnia barrel](food/daphnia_barrel.md) (`daphniaDays` 3, `daphniaRoom` 16, `crowdedDays` 1, `bottleDaphniaChance` 0.08), [live food pump](food/live_food_pump.md) (`pumpFePerPortion` 200) |
| `foodMaking.*` | | [food maker](food/food_maker.md): `ticksPerBatch` 200, `springTicks` 24000 (a full spring), `windsToFull` 25 (crank clicks), `makerFePerTick` 10 |
| `winding.*` | | [crank](equipment/crank.md): `ticksPerCharge` 24000 (one charge = a day of one device), `clicksPerCharge` 25 (5 seconds), the charges of each device (`multiblockFilterCharges` 6, `osmosisCharges`, `waterChangerCharges`, `waterPumpCharges`, `fertilizerMakerCharges` 1) |
| `fertilizer.*` | | [liquid fertilizer](plants/fertilizer.md): `portionWaterBlocks` 4, `growthBoost` 0.5, `plantUsePerDay` 0.5, `fertilizerDecayPerDay` 0.05, `overdoseAt` 1.5, `overdoseAlgae` 3, `pipeUpTo` 1; [fertilizer maker](plants/fertilizer_maker.md) `fertilizerTicksPerBatch` 200, `fertilizerFePerTick` 10 |
| `monitor.*` | | [monitors](equipment/monitor.md): `range` 32 (blocks to the tanks), `fePerBlock` 1 (FE per tick and block while power costs are on) |
| `diet.*` | | [food variety](food/food_variety.md): `varietyDays` 3, `varietyGroups` 3, `varietyRecovery` 1.5, `poorFoodFedDays` 0.5, `shrimpFoodFactor` 2 |
| `floatingPlants.growthSpeed`, `maxCoverage`, `denseCoverFrom`, `maxPerTank` | 1, 0.6, 0.5, 256 | [floating plants](plants/floating_plants.md): growth (0 = none), the most of the surface they cover, dense cover from, plants per aquarium |
| `floatingPlants.wasteUptake`, `breedingBonus`, `pelletsOnLeaves` | 0.04, 1.15, 0.25 | waste they take up, faster nest under them, share of pellets that stay on the leaves |
| `floatingPlants.bottleDuckweedChance`, `fishingChance` | 0.15, 0.06 | duckweed in a bottle of swamp water, a floating plant from fishing in swamps (see [Where to find what](getting_started/sources.md)) |
| `interiorPlants.plantGrowthSpeed`, `plantWasteUptake`, `plantBreedingBonus`, `hidingSpots` | 1, 0.5, 1.1, 0.6 | [aquarium plants](plants.md): growth (0 = none), waste uptake, nest bonus in a planted tank, hiding spots |
| `interiorPlants.maxPlantsPerTank`, `plantsSpread` | 48, true | plants per aquarium, side shoots and runners |
| `interiorPlants.plantFishingChance`, `bottleCuttingChance`, `mossChance` | 0.05, 0.05, 0.5 | a plant from fishing, a cutting in swamp water, Java moss from shears on moss |
| `interiorPlants.netPlantShare`, `netPlantsRiver`, `netPlantsJungle`, `netPlantsSwamp` | 0.2, lists | share of the [net's](equipment/tank_net.md) catches in rivers, jungle water and swamps that is a plant, and the plants per water (`plant_id=weight`) |
| `interiorPlants.fishingPlantsJungle`, `fishingPlantsRiver`, `fishingPlantsSwamp`, `fishingPlantsMangrove` | lists | the plants fishing brings up per water (`plant_id=weight`; see [Where to find what](getting_started/sources.md)) |
| `invertebrates.maxCrittersPerTank` | 200 | shrimp, crayfish and snails per aquarium |
| `invertebrates.shrimpBreeding`, `crayfishBreeding`, `snailBreeding` | 1 | breeding speed (0 = never) |
| `invertebrates.bettasHuntShrimp` | true | bettas hunt young shrimp and crayfish |
| `invertebrates.biofilmPerWaterBlock` | 0.03 | food a water block grows on its own |
| `invertebrates.netCatchChance`, `netCooldownTicks`, `mudSnailChance` | 0.3, 40, 0.08 | catching in open water, snails in mud |
| `frogs.frogFoodShareWithBettas`, `frogAirMinutes`, `frogStarveDays` | 0.4, 2, 4 | frogs: their share of the food, air under water, days without food until they starve |
| `stocking.snailsPerFish`, `shrimpPerFish`, `crayfishPerFish`, `frogsPerFish` | 50, 25, 12, 1 | small animals per fish |
| `stocking.eggStocking`, `larvaStocking`, `fryStocking`, `juvenileStocking`, `subadultStocking` | 0, 0, 0.02, 0.1, 0.3 | how much of a fish one young animal counts (juvenile also for young animals of other mods and young small animals) |
| `algae.algaeGrowthSpeed`, `cleanerStrength` | 0.25, 1 | algae on the glass (0 = none), how much the crew grazes |
| `tankmates.breeding.tankmateBreedingSpeed`, `clutchSpeed`, `gestationDays` | 1, 1, 3 | [tankmates](tankmates.md): how readily they spawn, how fast eggs develop, days a livebearer carries |
| `tankmates.breeding.maxFryPerClutch`, `breedingBoxCapacity` | 20, 20 | fry that swim free from one clutch, young in a breeding box |
| `tankmates.breeding.waterChangeCools`, `coolChangeShare`, `coolChangeDrop` | true, 0.25, 1.5 | fresh water cools the tank; the cool water change that sets the corydoras off |
| `tankmates.behaviour.fryEatenPerDay`, `eggsEatenPerDay` | 0.5, 1.5 | how fast the adults hunt fry and eat eggs (plants and mops protect them) |
| `tankmates.behaviour.shoalStress`, `bettaAggression`, `clownLoachSnailsPerDay` | true, 1, 0.5 | stress in small shoals, male bettas against guppy and gourami males, snails eaten by clown loaches |
| `tankmates.behaviour.bottomFoodShare`, `tankmateStockingFactor`, `netFishShare` | 0.6, 1, 0.4 | food for the bottom fish, how much tankmates count for the stocking, share of fish in the net |
| `saltwater.salinityShock`, `refuseDeadlyWater` | 1, true | [reef tanks](saltwater.md): how fast the wrong salinity harms animals (0 = never); refuse animals the water would kill |
| `saltwater.oceanWaterIsSalty`, `foreignAnimals`, `vanillaCoralsNeedSalt` | true, LENIENT, false | sea water buckets from the ocean; salt and animals of vanilla / other mods (LENIENT or REALISTIC); vanilla corals die in fresh water |
| `saltwater.skimmerBlocks`, `liveRockBlocks`, `pumpFlowBlocks` | 48, 24, 24 | water blocks a protein skimmer and a tank block of live rock keep clean in salt water, water blocks a flow pump moves |
| `saltwater.coralGrowthSpeed`, `calciumPerStage`, `calciumPerDose`, `reefNetFishShare` | 1, 40, 200, 0.4 | coral growth, calcium a stony coral uses per stage and one additive adds (mg/L in one water block), share of reef fish in the net |
| `seahorses.maxFlow`, `needHitchingPosts`, `feedingsPerDay`, `foodShareWithFastFish`, `harassedByFastFish`, `pouchDays` | 0.6, on, 2, 0.35, on, 4 | [seahorses](saltwater/seahorses.md): highest flow, stress without a post, feedings a day, food share next to fast fish, tangs and damsels harass them, days in the brood pouch |
| `foreign.foreignBreedingSpeed`, `foreignHealthSpeed` | 1, 1 | [animals of other mods](settings/foreign_profiles.md) with a profile: their breeding speed (0 = never), how fast their hunger and sickness run |
| `guide.giveBook` | ON_FIRST_CATCH_OR_CRAFT | when players get this handbook |
| `performance.interiorSnapshots` | true | the miniature of every interior is kept on disk (saved with the world) and sent from there, so joining a world with many tanks loads no interior chunks for it; off only to rule it out |
| `performance.throttleFarFishAi` | true | fish with no player within 64 blocks choose their next move and their way around the decoration only every 4 ticks (they keep swimming every tick) |
| `simulateUnloadedTime` | false | time passes in unloaded chunks |

The **common config** sets the spawn weight and group size of wild bettas and the fish bag recipe (`recipes.fishBag`:
AUTO, KELP or PLASTIC), which overlay mod shows the Bettacraft lines (`compat.overlayProvider`: AUTO = only the first
installed one of Jade, WTHIT and The One Probe, so two overlay mods do not show every aquarium twice; JADE, TOP, WTHIT or
ALL), the feature switches (`features.*`, see Feature switches below) and the debug log (`debug.logLevel`, `debug.areas`,
see [Reporting bugs](settings/bug_reports.md)). The common config
`sounds.useVanilla` switches the device sounds back to Minecraft's own; the client config has a volume per kind of
device (`sound.filterVolume`, `airPumpVolume`, `airStoneVolume`, `flowPumpVolume`, `feederVolume`); the hum of the air pumps
and the whir of the flow pumps are off until `sound.airPumpSound` or `sound.flowPumpSound` is switched on. The client
command `/bettacraft sounds` (NeoForge only) plays every device sound once, one after another, with its name in the chat. The server config `tank.protectFromExplosionsAndPistons`
decides whether the break protection also stops explosions and pistons. The **client config** has the animation and miniature distances, the distance up to which small animals such as fry stay
visible (`render.smallAnimalRenderDistance`, 0 to 64 blocks, default 8, times the entity distance of the video settings;
Minecraft alone hides an animal with a tiny hitbox after two or three blocks; 0 = like Minecraft), the detail distance of the
shrimp, snails and crayfish (`render.critterDetailDistance`, 0 to 64 blocks, default 12: further away their legs and feelers
stand still, beyond twice the distance only their body and shell are drawn; 0 = always full detail), the distance beyond which
they are not drawn at all (`render.critterRenderDistance`, 0 to 256 blocks, default 48: smaller than a pixel there; 0 = no
limit), how they are drawn in the shadow pass of a shader pack (`render.critterShadows`: `NONE`, the default, draws them
not at all, so they cast no shadow, the shadow of a shrimp is hardly ever seen;
`SIMPLE` only their body and shell; `FULL` in full as before; with Iris this concerns the wild ones and, with packs that give
block entities a shadow (such as BSL), the tanks' animals too; critters outside the camera's view are never drawn), whether the
critters beyond their detail distance are kept as one ready mesh per tank on the graphics card (`render.critterMesh`: `ON`, the
default: rebuilt only when one of them has visibly moved, a tank at rest costs next to nothing; `NO_SHADER_PACK` draws them one by
one while a shader pack is on; `OFF` always one by one as before) and how often a second that mesh is rebuilt at most while
animals in it move (`render.critterMeshRate`, 2 to 60, default 20; the near animals walk in every frame anyway), whether tanks hidden behind walls are skipped (`render.occlusionCulling`, on by default: a tank, terrarium or paludarium that full opaque blocks such as stone, wood or dirt hide completely is not drawn, neither its miniature, small animals, floating plants and sign nor our fish, reptiles and amphibians in it; our animals in ponds and in the world the same; glass, leaves and fences never hide anything; a few rays from the camera per tank, tested again every quarter block you move, at the latest every half second and at once when a block between changes; off: drawn as before), the distance up to which the
miniature shows those plants with real leaves (`render.miniaturePlantMeshDistance`, 32; further away pixels, 0 = always
pixels), the distance up to which those leaves sway and the corals move (`render.miniaturePlantSwayDistance`, 0 to 64,
default 12, measured to each plant; every plant this close sways, further away they stand still at almost no cost; the
sway fades out over the last two blocks; with a shader pack their shadows sway along), the frame time the swaying plants
may take (`render.miniaturePlantSwayTimeBudget`, 0.5 to 10 ms, default 2; over it every plant is updated a little less
often, and only at the limit the sway distance shrinks from the far end, no plant stands still; all three in the Mod
settings under *Rendering*; inside a tank every plant in view sways), with a shader pack one flush right before the
miniatures are drawn (`render.miniatureShaderFlush`, on by default: the commands of the frame so far go to the graphics card
early, so it does not sit idle; about half a millisecond faster per frame with a big tank in view, no effect without a pack;
turn it off if your frames get slower), with a shader pack the shadows of the plant leaves inside tanks and in the miniatures
(`render.miniaturePlantShadows`, on by default) and the shadows of the miniature's rocks, hills, trees and decoration
(`render.miniatureShadows`, off by default: it costs about half a millisecond per frame with a big decorated tank nearby), the plant look and the swaying water plants for this player alone (`render.plantMeshes`, `render.swayingPlants`;
both in the Mod settings, also on a server), the water surface glitter,
the filter sound, the connected glass textures (`render.connectedGlass`) and the width of the tank edge lines
(`render.tankEdgeWidth`, in pixels of 1/16 block, 0.1 to 1, default 0.25; 0 = none), the size of the name sign
(`render.signScale`, 0.5 to 2 times the default height of 0.12 blocks), the distance up to which the name sign, nest,
floating plants, small animals, algae and filter hoses are drawn (`render.tankDetailDistance`, 48), how strongly coloured lights tint
the water (`render.lightTint`, 0 to 1, default 0.6; 0 = the colour only shows at the lamp), the leg movement of mobs and pets
walking in tanks (`render.walkAnimationBoost`: `auto` matches it to their size, a factor from 0.1 to 10, 0 = vanilla), the leave hint in the
interior (`hud.interiorLeaveHint`) and the alarm waypoints of all tanks on your own map (`map.showAlarmWaypoints`, per map mod `map.journeyMap`, `map.xaerosMinimap`, `map.ftbChunks`; also behind the gear in the tank menu).

## Update notice

Once per game start Bettacraft asks GitHub's release list whether a newer version for your loader and Minecraft version
is out. If there is one, the chat says so once, when you are in a world: "Bettacraft 1.66.0 is available (installed:
1.65.0)" with four links: **[CurseForge]** and **[Modrinth]** (the project pages), **[Direct]** (the jar of exactly your loader and
Minecraft version, only if the release has one) and **[GitHub]** (the release page). A prerelease (alpha, beta) hears of newer
prereleases and full releases, a full release only of newer full releases. Nothing about you or your computer is sent; without a network or
when GitHub refuses, nothing is shown (the debug log area `update` says why). The client config
`checkForUpdates` switches it off (no request at all); a dedicated server never asks.

## Feature switches

Every part of Bettacraft can be switched off in the **common config** under `features` (also in the Mod settings), so a
modpack keeps only what it wants. Every group has its switch `enabled`, its sub-switches sit next to it
(`features.tankmates.enabled`, `features.tankmates.cichlids`). A sub-switch is off when its group is off, and some need
another group (reef fish and seahorses need the tankmates, corals need salt water, every breeding switch needs
`breeding.enabled`, turtles need the terrariums). Off means:

* **No new content:** its recipes (also of the food maker and the crucible), wandering trader offers, loot, net and fishing
  catches and wild spawns are gone. Datapacks can use the same condition: `{"type": "bettacraft:feature", "feature": "corals.enabled"}`
  in recipes and loot tables.
* **Hidden:** the creative tab, JEI (with the categories of the food maker and the crucible) and this handbook leave it out;
  a page reached through a link says that it is off. A client on a server follows the server's switches.
* **Its logic rests:** nothing of it is deleted and nothing dies. Animals, plants, blocks and items stay in the world and
  wait; switched on again, everything goes on where it stood.

| Switch | Off: what rests |
|---|---|
| `bettas.enabled` | betta care (hunger, illness, growth), nests and fights |
| `breeding.enabled` | every breeding: nests, spawning, pregnancies, clutches, shrimp and snail young |
| `interior.enabled` | nobody can go into a tank (who is inside can leave); the plants inside do not grow |
| `interior.cleanup` | removed interiors stay on the disk and empty interior chunks are stored, as before 1.43 ([disk space](interior.md)) |
| `floatingPlants.enabled`, `aquaticPlants.enabled`, `corals.enabled` | these plants neither grow, spread nor take up waste |
| `invertebrates.enabled` | shrimp, snails and crayfish stand still (no eating, ageing, breeding, dying) |
| `algae.enabled` | algae neither grow nor get grazed |
| `frogs.enabled` | dwarf frogs neither get hungry nor need air |
| `tankmates.enabled` (and each group, `saltwater.reefFish`) | their care, shoals, fights and breeding |
| `saltwater.enabled` | salinity harms nobody |
| `power.enabled` | no device needs FE (as with `power.costs` OFF) |
| `power.winding` | with power costs, the food maker and the fertilizer maker run on FE only and no other device takes the crank |
| `power.tankCrank` | the crank at a cabinet or an external filter charges no tank (only FE does) |
| `fertilizer.enabled` (`fertilizer.dosing`) | the fertilizer does nothing (the level stays), the fertilizer maker stands still (the dosing pump skips fertilizer canisters) |
| `liveFood.enabled` | breeders and cultures stand still |
| `sounds.enabled` | the device sounds are silent |
| `foreignAnimals.enabled`, `decor.enabled`, `compat.create.enabled` | their sub-switches (care, breeding, leaf litter, contraptions ...) |
| `compat.jei`, `compat.overlays`, `compat.guideme`, `compat.betterFishTanks` | the integration with that mod (no JEI pages, no overlay lines, no handbook item, no release into BFT tanks) |
| `compat.recipeTransfer` | the **+** of JEI, REI and EMI (and Fast Craft Book) at the food maker and crucible recipes |
| `compat.mekanism`, `compat.enderio`, `compat.thermal` | the stainless steel recipe of that mod's machine |
| `aquaristNpc.enabled` | no [hired aquarist](getting_started/hired_aquarist.md) comes; hired ones wait without working |
| `visuals.fishSpacing` | the fish in tanks and ponds push each other about again (the pushing of Minecraft) instead of keeping their distance |
| `visuals.statusMarks` | no marks for hungry, sick, carrying eggs and stressed behind the names of the animal lists (a sick animal's name stays red) |

Every switch has its own line in the Mod settings with an explanation. A config from before 1.26 is moved to these keys
by itself when the game starts (the old file stays as `bettacraft-common.toml.pre-m33`); after a change in the file `/reload`
brings the recipes and loot up to date.

### Presets

Instead of setting every switch, a modpack or a server picks a ready-made profile with **one key** at the top of the
common config: `preset = "SIMPLE"`, `"REALISTIC"` or `"DECOR"` (`"CUSTOM"` = none, the default). Operators can also type
`/bettacraft preset <custom|simple|realistic|decor>`: it saves the key and sends it to every player; `/bettacraft preset`
shows the active preset and every value it sets now. A preset sets feature switches here and game values in the server
config of every world:

* **Simple:** no water chemistry, CO2 or reverse osmosis, no forced water changes, no evaporation, no power; animals get
  sick later and recover faster, a wider temperature range, a gentler salt shock, single shoal fish are not stressed.
* **Realistic:** every feature on, strict values: water changes every week, sick sooner, a narrower temperature range,
  the devices need FE (an energy mod with cables and generators is needed), animals of other mods mind the salt, vanilla
  corals need sea water, deadly water is not refused.
* **Decor only:** no care. `care.mode = DECOR`: no animal is ever hungry or sick and none dies; no water chemistry, water
  quality, water changes, evaporation, power or algae; no breeding (nothing dies, so the tanks would only fill up), no fights.

| Key | Default | Simple | Realistic | Decor only |
|---|---|---|---|---|
| `features.waterChemistry.enabled`, `features.co2.enabled`, `features.osmosis.enabled` | on | off |  | off |
| `features.power.enabled` | on | off |  | off |
| `features.algae.enabled`, `features.breeding.enabled` | on |  |  | off |
| `care.mode` | NORMAL |  |  | DECOR |
| `waterchange.difficulty` | NORMAL | off | REALISTIC | off |
| `waterQuality.qualityEnabled` | true |  |  | false |
| `evaporation.evaporationEnabled` | true | false |  | false |
| `health.daysUntilSick` / `daysSickUntilDeath` | 7 / 14 | 14 / 28 | 5 / 10 |  |
| `health.hungryAfterDays` / `recoveryPerDay` | 1 / 2 | 2 / 3 |  |  |
| `temperature.toleratedMin` / `toleratedMax` | 24 / 30 | 22 / 32 | 25 / 29 |  |
| `saltwater.salinityShock` | 1.0 | 0.5 |  |  |
| `saltwater.foreignAnimals` | LENIENT |  | REALISTIC |  |
| `saltwater.vanillaCoralsNeedSalt` | false |  | true |  |
| `saltwater.refuseDeadlyWater` | true |  | false |  |
| `power.costs` | OFF |  | HARD |  |
| `tankmates.behaviour.shoalStress` | true | false |  |  |
| `frogs.frogStarveDays` | 4 | 8 |  |  |
| `bigAnimalRules.dolphinHungryDays` | 2 | 4 |  |  |
| `terrarium.harmAfterDays` | 1 | 2 |  |  |
| `foreign.foreignHealthSpeed` | 1.0 | 0.5 |  |  |
| `combat.malesFight` | true |  |  | false |
| `invertebrates.bettasHuntShrimp` | true |  |  | false |

* A value still at its default follows the preset, a value changed in the file wins. To keep a default the preset would
  change, list its path in `presetKeep`: `presetKeep = ["features.breeding.enabled"]` is decor with breeding.
* Nothing is written into the files: back on `CUSTOM` every value is the file's again. The Mod settings show the file
  values, not the preset's.
* Changed in a running game, the clients follow at once; `/reload` brings the recipes and loot up to date.
* `care.mode` also works without a preset: `NO_DEATH` keeps the needs and the sickness, but no animal in a tank or
  terrarium dies of them, is eaten by another or dies of damage that is not a player's (it waits at half a heart);
  `DECOR` has no needs at all. A player and `/kill` still kill.

## This handbook

The handbook is a **GuideME** guide on both loaders: Bettacraft brings GuideME with it (embedded in the jar, nothing to
install). On NeoForge it is GuideME by AppliedEnergistics, on Fabric **GuideME-Fabric**, an unofficial port of GuideME
(github.com/0verEngineer/GuideME-Fabric, not affiliated with AppliedEnergistics); both are licensed under the LGPL-3.0, and the
jar carries their licence and the link to their source (`LICENSE-GuideME`, `LICENSE-GuideME-Fabric`). A GuideME in the modpack's
mods folder is used instead (on NeoForge also an older one; Fabric takes the higher version). Each player gets the handbook once, depending on `guide.giveBook`:

* `ON_JOIN`: on the first join,
* `ON_FIRST_CATCH_OR_CRAFT`: with the first caught betta or the first crafted Bettacraft item,
* `NEVER`: not at all.

If the inventory is full, the book is dropped at your feet and for 60 seconds only you can pick it up. A new copy:
craft a book with betta pellets, or ask an operator for `/guideme give <player> bettacraft:guide`.

With the handbook switched off (<Setting key="features.compat.guideme"/>) every Bettacraft item still explains itself in its
tooltip (hold Shift) and in JEI.

On **Fabric** the handbook is a book of another mod with the same pages: **Patchouli** on Minecraft 1.21.1,
**Modonomicon** on 1.21.11, 26.1.2, 26.2 and 26.3 (Patchouli has no release for them). There the scenes of this handbook (tank shapes,
animals) are shown as items, and after changing the language the book shows the new one once you join the world again.

On **Minecraft 26.1.2** (Fabric also 26.1 and 26.1.1) everything works as on 1.21.1, with two differences of Minecraft itself: the offers of the
wandering trader and the aquarist are data<Tech> (`villager_trade`, in the trade tags `minecraft:wandering_trader/common` /
`uncommon` and `bettacraft:aquarist/level_1` ... `level_5`)</Tech>, so data packs can remove or add single offers; and mods
without a 26.1.2 version (Create, Mekanism, Flux Networks, Industrial Foregoing, Farmer's Delight,
Fintastic, Naturalist, Critters and Companions, Alex's Caves, Cataclysm, Deeper and Darker, Oh The Biomes We've Gone, EMI)
have no integration there. The FTB Quests chapter is `bettacraft.json5` there (FTB Quests 26.1 reads JSON5).

On **Minecraft 26.2** everything works as on 26.1.2 (the trades are data there too). Mods without a 26.2 version have no
integration there: FTB Quests (so there is no quest chapter), KubeJS, Create, Mekanism, Flux Networks, EnderIO, Oritech,
Industrial Foregoing, Refined Storage, LaserIO, Cable Facades, Fintastic, Critters and Companions, The
Undergarden, Ice and Fire, Twilight Forest, Regions Unexplored, Alex's Caves, Cataclysm, Deeper and Darker, Oh The Biomes
We've Gone and EMI. Naturalist is back on 26.2 (NeoForge and Fabric). In a **peaceful** world 26.2 has no monsters at all: a mob jar
with a monster can neither be opened nor put into a terrarium there, and a monster in a terrarium is gone once its chunk is
loaded in peaceful (like every other monster).

On **Minecraft 26.3** everything works as on 26.2 (also on the Vulkan renderer of 26.3). On NeoForge the server config is
`config/bettacraft-server.toml` for every world; a world that should differ keeps its own copy in `<world>/syncedconfig/`
(on 26.2 and older: `<world>/serverconfig/`). Mods without a 26.3 version have no integration there: the same as on 26.2 and
Modular Routers. Shaders: Iris works on Fabric 26.3; on NeoForge 26.3 Sodium and Iris have no working
release yet.

## Other mods

* **Jade, The One Probe and WTHIT:** (with several of them only the first one, see `compat.overlayProvider`) looking at an aquarium shows its name as the
  title (an aquarium without a name: its kind, aquarium, paludarium or terrarium), the air of a terrarium or paludarium and
  the water quality; sneak (The One Probe: its probe) for everything else: glass, temperature and water (not for a
  terrarium), animals with their health, nest, filters, tankmates, small animals, salt, algae, floating plants,
  evaporation, power and warnings (their number shows in the short view). Looking at a betta through the glass shows its
  type, sex, health, hunger, stage and genes. Filters and cabinets show their heaters and coolers and the aquarium they
  pump into, larva tubs and hatcheries their batch.
* **Energy mods:** every mod with Forge Energy (FE) cables can power aquariums when a server turns on `power.*`; pipes
  for water can fill and drain aquariums and fill the larva tub, hoppers and item pipes work with the feeder, the
  cabinet, the larva tub and the hatchery.
* **JEI:** information pages for all Bettacraft items.
* **Sodium and Iris:** the aquarium water and the miniatures work with both. With shader packs (tested: Complementary
  Reimagined and Unbound, BSL, MakeUp) the water surface stays flat and is lit smoothly, without block seams.
* **Better Fish Tanks:** its *Fish Bag* puts animals into Bettacraft aquariums and takes them out through the menu.
  The other way round, bettas fit in its bag and its fish tanks; a filled Bettacraft fish bag or a betta bucket
  releases its animal into a Better Fish Tanks aquarium with a right-click.
* **Fintastic:** its fish and the *Fishnet* work in both directions; its fish feed feeds bettas, fairy shrimp, daphnia
  and copepods are live prey, and its water plants (also duckweed and lotus pads) can be placed in the dry interior.
  Arapaima and coelacanth are too big for an aquarium.
* **Fish of Thieves:** its fish live in Bettacraft aquariums (battlegill, wrecker and devilfish are predators), and a
  betta bucket puts a betta on its *Fish Plaque*. Earthworms are live food.
* **Aquaculture 2:** its small fish are welcome, the large ones (tuna, arapaima, halibut, catfish, carp, ...) are not;
  the piranha is a predator. Worms are live food, its raw fish and fillets make betta pellets.
* **Naturalist:** bass, catfish and other small animals are accepted; piranha and anglerfish are predators.
* **Our care and breeding for their animals:** Fintastic's guppy, gourami, pleco, small catfish, minnow, moony, cod and
  salmon, Aquaculture's small fish, the koi of Critters and Companions and Naturalist's bass, catfish and piranha have a
  profile: in a Bettacraft aquarium they get hungry, mind the water and breed by our rules, and their own breeding is
  suppressed there. Modpacks can add profiles for any animal, see [Profiles for animals of other mods](settings/foreign_profiles.md).
* **Create and Create Aeronautics:** aquariums travel on pistons, bearings, pulleys, gantries, carts, trains and
  airships, cared for on the road (on airships the animals swim on), with sloshing water; Create's rotation drives the pumps, the reverse osmosis unit
  and the food maker, Display Links show tank values, Create pipes fill aquariums, see
  [Moving tanks with Create](settings/create.md).
* **Applied Energistics 2 and Refined Storage:** buses, interfaces, importers and exporters move food, ingredients and
  products through the same item and fluid connections as hoppers and pipes (the feeder, the food maker, the crucible,
  the cultures, the reverse osmosis unit). For **autocrafting**, encode a processing pattern
  (JEI's recipe transfer works for the food maker and the crucible) and put the pattern provider or RS autocrafter next
  to the machine; it puts the ingredients into the input slots (into the crucible from the side or the top, not from
  below), and an import bus or importer on the machine brings the product back.
* **Mekanism:** its tanks, pipes and machines take and give the Bettacraft fluids (reverse osmosis water, sea water, live
  food) like any fluid. Mekanism has no carbon dioxide gas, so its chemicals do not feed the CO2 station; the CO2 fluid
  of other mods (<Tech>`#c:carbon_dioxide`, </Tech>for example from Create: The Factory Must Grow) does.
* **FTB Quests:** a quest chapter "Bettacraft" for modpacks, **KubeJS:** events when animals are born or die and when a
  monitor alarm goes off, see [Modpacks: quests and scripts](settings/modpacks.md).
* **JourneyMap, Xaero's Minimap / World Map, FTB Chunks:** a waypoint at a tank whose [monitor alarm](equipment/monitor.md) went off, until it clears (owner and listed users only).
* **Every other mod with water animals** (Alex's Caves, Critters and Companions, Living Things, Deeper Darker, The
  Undergarden, Shiny, Sushi Go Crafting, DragN's Just Bettas, ...): its small water animals go into aquariums, large
  and hostile ones are refused. See [Animals of other mods](settings/other_animals.md).
* **Biome mods** (Regions Unexplored, Oh The Biomes We've Gone, Biomes O' Plenty, Terralith, Twilight Forest, ...): the
  wild animals, the net, fishing and the wild corals go by biome tags of Bettacraft, so the swamps, rivers, mangroves,
  reefs and lush caves of biome mods count too. Wild bettas spawn in swamp biomes<Tech> (`#bettacraft:betta_spawn_biomes` with `#c:is_swamp`)</Tech>.

<Tech>

### Biome tags for modpacks

Add biomes to these tags with a data pack (or `"replace": true` for a list of your own). The checks run in this order;
the first that fits decides.

| Tag | Water | Default |
|---|---|---|
| `#bettacraft:mangrove_waters` | Mangrove swamp | <Name id="minecraft:mangrove_swamp"/>, Oh The Biomes We've Gone white mangrove marshes |
| `#bettacraft:swamp_waters` | Swamp | <Name id="minecraft:swamp"/>, `#c:is_swamp`, the Twilight Forest swamp |
| `#bettacraft:lush_cave_waters` | Lush caves (net) | <Name id="minecraft:lush_caves"/>; also every biome in both `#c:is_lush` and `#c:is_cave` |
| `#bettacraft:cold_waters` | Cold lakes (wild Marimo, hairgrass, hornwort) | <Name id="minecraft:frozen_river"/>, the taigas and snowy plains; also every land biome in `#c:is_cold/overworld` |
| `#bettacraft:river_waters` | River | `#minecraft:is_river`, the Twilight Forest stream |
| `#bettacraft:beach_waters` | Beach | `#minecraft:is_beach` |
| `#bettacraft:warm_ocean_waters` | Warm ocean (reef) | <Name id="minecraft:warm_ocean"/>, the Regions Unexplored rocky reef; also every biome in both `#c:is_ocean` and `#c:is_hot` |
| `#bettacraft:lukewarm_ocean_waters` | Lukewarm ocean | <Name id="minecraft:lukewarm_ocean"/>, <Name id="minecraft:deep_lukewarm_ocean"/> |
| `#bettacraft:jungle_waters` | Jungle water | `#minecraft:is_jungle`, the tropics of Regions Unexplored and Biomes O' Plenty |
| `#bettacraft:coral_reef_biomes` | Wild corals (new chunks) | `#bettacraft:warm_ocean_waters`; also `#c:is_ocean` and `#c:is_hot` |

Plants are fished in swamp water (`#bettacraft:swamp_waters` and `#bettacraft:betta_spawn_biomes`). Spawns and corals are set when
the world loads, a changed tag needs a restart. Entries of other mods are optional: without the mod they are skipped.

</Tech>

### Wild animals in the world

The wild fish, frogs and small animals belong to the vanilla spawn group *water ambient*, like cod, salmon and tropical
fish. Its cap is 20 per player, and with many fish mods (Fish of Thieves, Naturalist, ...) the fish of the oceans nearby
often fill it. So Bettacraft also has its own frugal spawn pass (common config `features.wildSpawnPass.enabled`, on): every
`wildlife.spawnPassInterval` ticks (200 = 10 seconds) each player gets one try in fitting water 24 to 48 blocks away,
while fewer than `wildlife.spawnPassPerPlayer` (10) wild fish, frogs and turtles of the mod live within 48 blocks. The
small animals (shrimp, snails, crayfish, hermit crabs) have their own limit and their own try each pass:
`wildlife.spawnPassCrittersPerPlayer` (12) within 48 blocks, so fish and small animals never take each other's room. Their
try prefers shallow water (1 to 6 blocks deep) over sand, gravel or stone or by water plants, in small groups, so they can
be seen from the bank; deep ground stays possible. When they spawn the apple snail is picked a quarter as often as the net
catches it, so the other animals of the jungle show up too. The usual rules stay: a few per 32 blocks (`wildlife.wildFishNearby` 6, `wildCrittersNearby` 8), never in an aquarium, and far from the player
they vanish again like vanilla fish. The weights are `spawn.wildFishWeight` and `spawn.wildCritterWeight` (common config).

<Tech>All animals of the mod are in the entity tag `#bettacraft:all_animals`, the ones that spawn by themselves in
`#bettacraft:wild_animals`</Tech>. The animals near you light up with `/effect give @e[type=#bettacraft:all_animals,distance=..64] minecraft:glowing 30`.

### Wild plants in the world

Every aquarium and floating plant grows wild in new chunks (common config `features.aquaticPlants.wildPlants`, on): at most one try per
chunk (three in the lush caves), a group of one species on the bottom or a patch of floating plants on calm water. The
chance per try is 50 % in jungle water, 40 % in swamps and mangroves, 35 % in rivers and the lush caves, 15 % in cold
waters, times `spawn.wildPlantFrequency` (1.0; 0 = none, up to 10). A biome modifier<Tech> (`bettacraft:wild_plants`)</Tech> adds the
features to the tags of the waters above, so the biomes of biome mods count; which plants grow where is listed in
[Plants](plants.md).

## Commands

* `/bettacraft interior leave`: leave an interior.
* Operators: `/bettacraft interior cleanup` (what the removed interiors leave on the disk; `... cleanup run` saves the world
  and deletes it now, see [disk space](interior.md)), `/bettacraft interior resync` (send all miniatures again),
  `/bettacraft interior bench` (measure),
  `/bettacraft wateranimals` (every water animal of the loaded mods and whether aquariums take it, as a table in
  `bettacraft-water-animals.tsv`).
* Operators: `/bettacraft pond` lists every working pond within 64 blocks (its pump, status, values, devices and its last
  scan) and the time the pond pumps took since the start.
* Operators: `/bettacraft wildlife` shows for your position the biome, its kind of water, the animals of the mod that
  spawn there with their weights, our wild animals nearby, how full the water-ambient cap is (and which mods fill it)
  and whether vanilla or the own spawn pass can spawn now. `/bettacraft wildlife list [radius]` lists our animals nearby
  with their coordinates (64 blocks; tank inhabitants left out), `/bettacraft wildlife glow [radius]` lets them glow for
  30 seconds.
* `/bettacraft preset` shows the active preset and the values it sets; operators (level 3): `/bettacraft preset <name>`
  switches it (see Presets above).
* Operators: `/bettacraft foreign list [radius]` lists the animals of vanilla and other mods in the tank you look at (or in
  the tanks nearby) with their profile, and the types of other mods without one ([profiles](settings/foreign_profiles.md));
  `/bettacraft foreign plants [radius]` does the same for the plants, corals and live rock of Minecraft and other mods in the
  interiors.
* `/bettacraft aquarist hire` / `decline`: the answer to an aquarist's offer (the buttons in the chat);
  `/bettacraft aquarist status`: why no [hired aquarist](getting_started/hired_aquarist.md) has come yet. Operators:
  `/bettacraft aquarist arrive [player]` lets one come now. `/bettacraft aquarist friend show` / `hire` / `decline`: the
  buttons of a recommended friend; operators: `/bettacraft aquarist friend [player]` recommends one now (whatever the
  conditions but the team limit).
* Operators and the owner of a single player world: `/bettacraft debug <area|all> <on|off|trace>` switches the debug log,
  `/bettacraft debug` shows its state, `/bettacraft debug reset` goes back to the config's values,
  `/bettacraft report` writes a bug report with the tank you look at ([Reporting bugs](settings/bug_reports.md)).
* Operators: `/bettacraft algae <0..1> [radius]` sets the algae on the glass of every tank within the radius (in chunks,
  16) to that level, `0` cleans them (for trying how algae look and what they cost).

## All settings

Every option by its name in the config screen (Mods > Bettacraft > Config), its key in the file and its default. The other pages name the options only by their name; the client option *Technical details in the handbook* shows the key behind the name there too.

**Server config (per world, `serverconfig/bettacraft-server.toml`)**

| Option | Key | Default |
|---|---|---|
| Maximum size X | `tank.maxSizeX` | 16 |
| Maximum size Y | `tank.maxSizeY` | 16 |
| Maximum size Z | `tank.maxSizeZ` | 16 |
| Free tank shapes | `tank.freeShapes` | true |
| Maximum animals | `tank.maxEntities` | 64 |
| Hard limit per water block | `tank.hardCapPerWaterBlock` | 6 |
| Overcrowded per water block | `tank.overcrowdedPerWaterBlock` | 2 |
| Minimum fill to insert | `tank.minFillToInsert` | 0.25 |
| Air gap at the top | `tank.waterHeadroom` | 1 |
| Protection against explosions and pistons | `tank.protectFromExplosionsAndPistons` | true |
| Always allowed | `inhabitants.allow` | [] |
| Never allowed | `inhabitants.deny` | [] |
| Largest animal | `inhabitants.maxHitbox` | 0.8 |
| No hostile mobs | `inhabitants.refuseHostile` | true |
| Tadpoles growing up | `inhabitants.tadpoles` | LEAVE_AS_FROG |
| Animals that grew too big | `inhabitants.outgrown` | BAG_IN_FRONT |
| Care mode | `care.mode` | NORMAL |
| Days until sick | `health.daysUntilSick` | 7.0 |
| Sick days until death | `health.daysSickUntilDeath` | 14.0 |
| Hungry after (days) | `health.hungryAfterDays` | 1.0 |
| Multiplier for several problems | `health.bothBadMultiplier` | 2.0 |
| Recovery per day | `health.recoveryPerDay` | 2.0 |
| Enabled | `health.oldAge.enabled` | false |
| Lifespan (years) | `health.oldAge.years` | 2.0 |
| Days per year | `health.oldAge.daysPerYear` | 96 |
| Time constant (days) | `temperature.tauDays` | 0.1 |
| Lowest tolerated temperature | `temperature.toleratedMin` | 24.0 |
| Highest tolerated temperature | `temperature.toleratedMax` | 30.0 |
| Minimum temperature | `breeding.minTemp` | 26.0 |
| Maximum temperature | `breeding.maxTemp` | 28.0 |
| Conditioning by live food (days) | `breeding.conditioningDays` | 2.0 |
| Days until ready | `breeding.readyDays` | 0.25 |
| Nest building days | `breeding.nestBuildDays` | 0.25 |
| Minimum eggs | `breeding.minEggs` | 8 |
| Maximum eggs | `breeding.maxEggs` | 20 |
| Minimum survival | `breeding.minSurvival` | 0.6 |
| Maximum survival | `breeding.maxSurvival` | 0.9 |
| Female cooldown (days) | `breeding.femaleCooldownDays` | 3.0 |
| Female damage per day | `breeding.femaleDamagePerDay` | 2.0 |
| Male eats fry per day | `breeding.maleEatsFryPerDay` | 0.3 |
| Mutation chance | `breeding.mutationChance` | 0.01 |
| Mirror training bonus | `breeding.mirrorReadinessBonus` | 1.25 |
| Males fight | `combat.malesFight` | true |
| Fight duration (days) | `combat.fightDays` | 1.0 |
| Predator attacks per day | `combat.predatorAttacksPerDay` | 4.0 |
| Healing per day | `combat.healPerDay` | 2.0 |
| Fry per portion | `food.fryPerItem` | 20 |
| Culture days | `food.cultureDays` | 1.0 |
| Egg (days) | `stages.eggDays` | 0.5 |
| Larva (days) | `stages.larvaDays` | 0.5 |
| Fry (days) | `stages.fryDays` | 2.0 |
| Juvenile (days) | `stages.juvenileDays` | 2.5 |
| Subadult (days) | `stages.subadultDays` | 3.5 |
| Default scale | `interior.defaultScale` | 16 |
| Substrate costs a block | `interior.substrateCostsBlock` | true |
| Trowel: floor blocks per block | `interior.trowelFloorsPerBlock` | 2 |
| Trowel: fill area | `interior.trowelFillArea` | 64x64 |
| Maximum rendered blocks | `interior.maxRenderedBlocks` | 262144 |
| Sneak ticks to leave | `interior.leaveSneakTicks` | 60 |
| Look up to leave (degrees) | `interior.leaveLookUpDegrees` | 60 |
| Sync range | `interior.syncRange` | 96 |
| Interior building per tick (ms) | `interior.preparationBudgetMs` | 8 |
| Artemia cysts from sand | `drops.artemiaFromSandChance` | 0.04 |
| Water quality on | `waterQuality.qualityEnabled` | true |
| Loss per day | `waterQuality.baseDeclinePerDay` | 0.01 |
| Loss per animal | `waterQuality.declinePerAnimalPerDay` | 0.04 |
| Loss per overfed portion | `waterQuality.declinePerOverfedPortion` | 0.01 |
| Filter efficiency | `waterQuality.filterEfficiency` | 0.8 |
| External filter capacity | `waterQuality.externalFilterBlocks` | 32 |
| Internal filter capacity | `waterQuality.internalFilterBlocks` | 16 |
| Bad below | `waterQuality.badBelow` | 0.35 |
| Growth speed | `floatingPlants.growthSpeed` | 1.0 |
| Most cover | `floatingPlants.maxCoverage` | 0.6 |
| Dense cover from | `floatingPlants.denseCoverFrom` | 0.5 |
| Waste uptake | `floatingPlants.wasteUptake` | 0.04 |
| Breeding bonus of plants | `floatingPlants.breedingBonus` | 1.15 |
| Food on the leaves | `floatingPlants.pelletsOnLeaves` | 0.25 |
| Most plants per tank | `floatingPlants.maxPerTank` | 256 |
| Duckweed from swamp water | `floatingPlants.bottleDuckweedChance` | 0.15 |
| Floating plants from fishing | `floatingPlants.fishingChance` | 0.06 |
| Growth speed | `interiorPlants.plantGrowthSpeed` | 1.0 |
| Waste uptake | `interiorPlants.plantWasteUptake` | 0.5 |
| Breeding bonus of plants | `interiorPlants.plantBreedingBonus` | 1.1 |
| Hiding spots | `interiorPlants.hidingSpots` | 0.6 |
| Most plants per tank | `interiorPlants.maxPlantsPerTank` | 48 |
| Plants of other mods | `interiorPlants.foreignPlantFactor` | 0.6 |
| Side shoots and runners | `interiorPlants.plantsSpread` | true |
| Aquarium plants from fishing | `interiorPlants.plantFishingChance` | 0.05 |
| Cuttings from swamp water | `interiorPlants.bottleCuttingChance` | 0.05 |
| Java moss from moss blocks | `interiorPlants.mossChance` | 0.5 |
| Plants in the net | `interiorPlants.netPlantShare` | 0.2 |
| Net plants in rivers | `interiorPlants.netPlantsRiver` | [vallisneria=45, monte_carlo=20, java_… |
| Net plants in jungle water | `interiorPlants.netPlantsJungle` | [amazon_sword=45, alternanthera_reinec… |
| Net plants in swamps | `interiorPlants.netPlantsSwamp` | [monte_carlo=25, alternanthera_reineck… |
| Fishing plants in jungles | `interiorPlants.fishingPlantsJungle` | [java_fern=30, anubias_nana=30, buceph… |
| Fishing plants in rivers | `interiorPlants.fishingPlantsRiver` | [java_fern=30, anubias_nana=30, buceph… |
| Fishing plants in swamps | `interiorPlants.fishingPlantsSwamp` | [cryptocoryne_wendtii_green=35, crypto… |
| Fishing plants in mangrove swamps | `interiorPlants.fishingPlantsMangrove` | [cryptocoryne_wendtii_green=35, crypto… |
| Evaporation on | `evaporation.evaporationEnabled` | true |
| mB per block and day | `evaporation.mbPerBlockPerDay` | 20.0 |
| Power costs | `power.costs` | OFF |
| Heater FE per water block | `power.heaterFePerBlock` | 8.0 |
| Cooler FE per water block | `power.coolerFePerBlock` | 8.0 |
| Filter FE per tick | `power.filterFePerTick` | 10 |
| Light FE per tick | `power.lightFePerTick` | 4 |
| Store per water block | `power.storePerWaterBlock` | 80000 |
| Store per cabinet | `power.storePerCabinet` | 20000 |
| FE per crank click | `power.crankFePerClick` | 6500 |
| Air pump FE per air stone | `aeration.airPumpFePerOutlet` | 2.0 |
| Air stones per pump | `aeration.outletsPerPump` | 4 |
| Air stone exchange | `aeration.airStoneExchange` | 30.0 |
| Sponge filter exchange | `aeration.spongeFilterExchange` | 15.0 |
| Filter exchange | `aeration.filterExchange` | 6.0 |
| Flow pump exchange | `aeration.flowPumpExchange` | 8.0 |
| Surface exchange | `aeration.surfaceExchange` | 2.0 |
| Oxygen use per fish | `aeration.oxygenPerAnimal` | 6.0 |
| Oxygen from plants | `aeration.plantOxygen` | 8.0 |
| Oxygen stress below | `aeration.oxygenStressBelow` | 3.5 |
| Labyrinth fish stress below | `aeration.labyrinthStressBelow` | 1.0 |
| Sponge filter cleans | `internalFilters.spongeFilterBlocks` | 12 |
| Corner filter cleans | `internalFilters.cornerFilterBlocks` | 20 |
| Young animals sucked in per day | `internalFilters.fryIntakePerDay` | 0.15 |
| LED panel boost | `lights.panelBoost` | 2.5 |
| High-power LED boost | `lights.highPowerBoost` | 5.0 |
| Water change difficulty | `waterchange.difficulty` | NORMAL |
| Nitrate stress from | `waterchange.nitrateStressFrom` | 50.0 |
| Nitrate dangerous from | `waterchange.nitrateLethalFrom` | 120.0 |
| Nitrate uptake of plants | `waterchange.plantUptake` | 1.2 |
| Normal stocking | `waterchange.referenceFishPerBlock` | 0.5 |
| TDS per day | `chemistry.tdsPerDay` | 0.6 |
| Remineralising salt | `chemistry.remineraliserPpm` | 400.0 |
| Almond leaf strength | `chemistry.leafBlocks` | 1.0 |
| Almond leaf half-life | `chemistry.leafHalfLifeDays` | 7.0 |
| CO2 per bubble | `co2Dosing.co2PerBubble` | 150.0 |
| CO2 stress from | `co2Dosing.co2StressFrom` | 35.0 |
| CO2 lethal from | `co2Dosing.co2LethalFrom` | 50.0 |
| CO2 breath | `co2Dosing.co2Breath` | 2.0 |
| CO2 plant uptake | `co2Dosing.co2PlantUptake` | 30.0 |
| Bio CO2 bubbles | `co2Dosing.bioCo2Bubbles` | 1.0 |
| Bio CO2 days | `co2Dosing.bioCo2Days` | 4.0 |
| Cylinder size | `co2Dosing.cylinderBubbleDays` | 60.0 |
| Filling time | `co2Dosing.stationTicksPerCylinder` | 24000 |
| Compressor FE | `co2Dosing.stationFe` | 20 |
| Foreign CO2 per cylinder | `co2Dosing.foreignCo2Mb` | 1000 |
| RO water per tick | `osmosis.roRate` | 1.0 |
| Pressure pump boost | `osmosis.roPumpBoost` | 4.0 |
| Pressure pump FE | `osmosis.roPumpFe` | 20 |
| Waste water | `osmosis.roWastePerPart` | 3.0 |
| Membrane life | `osmosis.roMembraneBuckets` | 128.0 |
| Prefilter life | `osmosis.roPrefilterBuckets` | 32.0 |
| Calcium per mL | `dosing.calciumPerMl` | 2.0 |
| Alkalinity per mL | `dosing.alkalinityPerMl` | 0.07 |
| Magnesium per mL | `dosing.magnesiumPerMl` | 4.0 |
| Trace elements per mL | `dosing.tracePerMl` | 0.15 |
| Magnesium loss | `dosing.magnesiumDropPerDay` | 1.0 |
| Trace element use | `dosing.traceUsePerDay` | 0.04 |
| Canister size | `dosing.canisterMl` | 500 |
| Most mL per day | `dosing.maxMlPerDay` | 100 |
| Glass pipe throughput | `pipes.glassPipeRate` | 50 |
| Stainless steel pipe throughput | `pipes.steelPipeRate` | 250 |
| Water pump rate | `pipes.pumpRate` | 200 |
| Water pump FE | `pipes.pumpFePerTick` | 8 |
| Melt time | `crucible.meltTicks` | 200 |
| Crucible FE | `crucible.fePerTick` | 20 |
| Filter sponge cleans | `multiblockFilter.spongeBlocks` | 12 |
| Ceramic rings clean | `multiblockFilter.ceramicBlocks` | 24 |
| Activated carbon cleans | `multiblockFilter.carbonBlocks` | 16 |
| Filter peat cleans | `multiblockFilter.peatBlocks` | 6 |
| Media clog per day | `multiblockFilter.dirtPerDay` | 0.04 |
| Most filter chambers | `multiblockFilter.maxChambers` | 16 |
| Larva tub days | `foodBreeding.larvaTubDays` | 2.0 |
| Larvae per batch | `foodBreeding.larvaTubYield` | 3 |
| Hatchery days | `foodBreeding.hatcheryDays` | 1.0 |
| Nauplii per batch | `foodBreeding.hatcheryYield` | 2 |
| Tubifex growth days | `liveFood.tubifexDays` | 4.0 |
| Tubifex dish room | `liveFood.tubifexRoom` | 8 |
| Daphnia growth days | `liveFood.daphniaDays` | 3.0 |
| Daphnia barrel room | `liveFood.daphniaRoom` | 16 |
| Days until a crowded culture collapses | `liveFood.crowdedDays` | 1.0 |
| Tubifex conditioning | `liveFood.tubifexConditioning` | 2.0 |
| Stress of poor tubifex | `liveFood.poorTubifexStress` | 0.5 |
| Daphnia in swamp water | `liveFood.bottleDaphniaChance` | 0.12 |
| Daphnia in plain fresh water | `liveFood.freshBottleDaphniaChance` | 0.02 |
| Daphnia in the net | `liveFood.netDaphniaChance` | 0.1 |
| Tubifex in the net | `liveFood.netTubifexChance` | 0.08 |
| Live food pump FE per portion | `liveFood.pumpFePerPortion` | 200 |
| Ticks per batch | `foodMaking.ticksPerBatch` | 200 |
| Spring ticks | `foodMaking.springTicks` | 24000 |
| Winds to a full spring | `foodMaking.windsToFull` | 25 |
| Food maker FE per tick | `foodMaking.makerFePerTick` | 10 |
| Ticks per charge | `winding.ticksPerCharge` | 24000 |
| Crank clicks per charge | `winding.clicksPerCharge` | 25 |
| Multiblock filter charges | `winding.multiblockFilterCharges` | 6.0 |
| Reverse osmosis charges | `winding.osmosisCharges` | 1.0 |
| Water change controller charges | `winding.waterChangerCharges` | 1.0 |
| Water pump charges | `winding.waterPumpCharges` | 1.0 |
| Fertilizer maker charges | `winding.fertilizerMakerCharges` | 1.0 |
| Full speed (RPM) | `createDrive.fullSpeedRpm` | 64 |
| FE per tick per input | `createDrive.fePerTickPerInput` | 256 |
| Limit per tank (FE/t) | `createDrive.maxFePerTickPerTank` | 1024 |
| Stress per FE/t | `createDrive.stressPerFe` | 2.0 |
| Idle stress per RPM | `createDrive.idleStressPerRpm` | 0.5 |
| Cabinet sides for the shaft | `createDrive.cabinetSides` | [back, left, right, front, bottom] |
| Drive adapter on the road: full speed (blocks/s) | `createTravel.dynamoFullSpeed` | 8.0 |
| FE per battery on the road | `createTravel.batteryFePerTick` | 256 |
| Water blocks per portion | `fertilizer.portionWaterBlocks` | 4.0 |
| Fertilizer loss per day | `fertilizer.fertilizerDecayPerDay` | 0.05 |
| Plant use per day | `fertilizer.plantUsePerDay` | 0.5 |
| Growth boost | `fertilizer.growthBoost` | 0.5 |
| Overdosed from | `fertilizer.overdoseAt` | 1.5 |
| Algae when overdosed | `fertilizer.overdoseAlgae` | 3.0 |
| Piped fertilizer up to | `fertilizer.pipeUpTo` | 1.0 |
| Fertilizer maker ticks per batch | `fertilizer.fertilizerTicksPerBatch` | 200 |
| Fertilizer maker FE per tick | `fertilizer.fertilizerFePerTick` | 10 |
| Days a fish remembers its food | `diet.varietyDays` | 3.0 |
| Food kinds for a varied diet | `diet.varietyGroups` | 3 |
| Recovery with a varied diet | `diet.varietyRecovery` | 1.5 |
| Poor food: hungry sooner | `diet.poorFoodFedDays` | 0.5 |
| Shrimp food strength | `diet.shrimpFoodFactor` | 2.0 |
| Monitor range | `monitor.range` | 32 |
| Monitor FE per block | `monitor.fePerBlock` | 1 |
| Small animals per tank | `invertebrates.maxCrittersPerTank` | 200 |
| Shrimp breeding | `invertebrates.shrimpBreeding` | 1.0 |
| Crayfish breeding | `invertebrates.crayfishBreeding` | 1.0 |
| Snail breeding | `invertebrates.snailBreeding` | 1.0 |
| Bettas hunt shrimp | `invertebrates.bettasHuntShrimp` | true |
| Small animals a big crayfish catches | `invertebrates.bigCrayfishPreyPerDay` | 0.4 |
| Fish a big crayfish goes for | `invertebrates.bigCrayfishFishPerDay` | 0.15 |
| Plants a big crayfish damages | `invertebrates.bigCrayfishPlantsPerDay` | 0.3 |
| Axolotl breeding | `invertebrates.axolotlBreeding` | 1.0 |
| Axolotl egg days | `invertebrates.axolotlEggDays` | 1.5 |
| Axolotl heat damage | `invertebrates.axolotlHeatDamage` | 1.0 |
| Biofilm per water block | `invertebrates.biofilmPerWaterBlock` | 0.03 |
| Net catch chance | `invertebrates.netCatchChance` | 0.3 |
| Net cooldown | `invertebrates.netCooldownTicks` | 40 |
| Snails in mud | `invertebrates.mudSnailChance` | 0.08 |
| Frog food with bettas | `frogs.frogFoodShareWithBettas` | 0.4 |
| Frog air (minutes) | `frogs.frogAirMinutes` | 2.0 |
| Frogs starve after (days) | `frogs.frogStarveDays` | 4.0 |
| Frog breeding speed | `frogs.frogBreedingSpeed` | 1.0 |
| Frog spawn: days to hatch | `frogs.frogSpawnHatchDays` | 2.0 |
| Tadpole days | `frogs.tadpoleDays` | 6.0 |
| Froglet days | `frogs.frogletDays` | 4.0 |
| Most tadpoles per tank | `frogs.maxTadpoles` | 40 |
| Snails per fish | `stocking.snailsPerFish` | 50 |
| Shrimp per fish | `stocking.shrimpPerFish` | 25 |
| Crayfish per fish | `stocking.crayfishPerFish` | 12 |
| Frogs per fish | `stocking.frogsPerFish` | 1.0 |
| Egg (share of a fish) | `stocking.eggStocking` | 0.0 |
| Larva (share of a fish) | `stocking.larvaStocking` | 0.0 |
| Fry (share of a fish) | `stocking.fryStocking` | 0.02 |
| Juvenile (share of a fish) | `stocking.juvenileStocking` | 0.1 |
| Subadult (share of a fish) | `stocking.subadultStocking` | 0.3 |
| Algae growth | `algae.algaeGrowthSpeed` | 0.25 |
| Cleaning crew | `algae.cleanerStrength` | 1.0 |
| Breeding speed | `tankmates.breeding.tankmateBreedingSpeed` | 1.0 |
| Egg development speed | `tankmates.breeding.clutchSpeed` | 1.0 |
| Gestation (days) | `tankmates.breeding.gestationDays` | 3.0 |
| Most fry per clutch | `tankmates.breeding.maxFryPerClutch` | 20 |
| Breeding box capacity | `tankmates.breeding.breedingBoxCapacity` | 20 |
| Water changes cool the tank | `tankmates.breeding.waterChangeCools` | true |
| Cool water change: share | `tankmates.breeding.coolChangeShare` | 0.25 |
| Cool water change: degrees | `tankmates.breeding.coolChangeDrop` | 1.5 |
| Fry hunted per day | `tankmates.behaviour.fryEatenPerDay` | 0.5 |
| Eggs eaten per day | `tankmates.behaviour.eggsEatenPerDay` | 1.5 |
| Stress in small shoals | `tankmates.behaviour.shoalStress` | true |
| Betta aggression | `tankmates.behaviour.bettaAggression` | 1.0 |
| Snails a loach eats | `tankmates.behaviour.clownLoachSnailsPerDay` | 0.5 |
| Small fish an angelfish eats | `tankmates.behaviour.angelfishPreyPerDay` | 0.3 |
| Cichlid brood defence | `tankmates.behaviour.broodDefence` | 1.0 |
| Snails a puffer eats | `tankmates.behaviour.pufferSnailsPerDay` | 1.0 |
| Days until a puffer's teeth overgrow | `tankmates.behaviour.pufferTeethDays` | 8.0 |
| Fin nipping | `tankmates.behaviour.finNipping` | 0.6 |
| Food for the bottom fish | `tankmates.behaviour.bottomFoodShare` | 0.6 |
| Stocking factor | `tankmates.behaviour.tankmateStockingFactor` | 1.0 |
| Fish in the net | `tankmates.behaviour.netFishShare` | 0.4 |
| Salt shock | `saltwater.salinityShock` | 1.0 |
| Refuse deadly water | `saltwater.refuseDeadlyWater` | true |
| Sea water from the ocean | `saltwater.oceanWaterIsSalty` | true |
| Salt and foreign animals | `saltwater.foreignAnimals` | LENIENT |
| Vanilla corals need salt | `saltwater.vanillaCoralsNeedSalt` | false |
| Protein skimmer capacity | `saltwater.skimmerBlocks` | 48 |
| Live rock capacity | `saltwater.liveRockBlocks` | 24.0 |
| Flow pump capacity | `saltwater.pumpFlowBlocks` | 24 |
| Coral growth speed | `saltwater.coralGrowthSpeed` | 1.0 |
| Calcium per growth stage | `saltwater.calciumPerStage` | 40.0 |
| Calcium per dose | `saltwater.calciumPerDose` | 200.0 |
| Reef fish in the net | `saltwater.reefNetFishShare` | 0.4 |
| Copepods per live rock | `saltwater.copepodsPerLiveRock` | 24.0 |
| Copepods of a mandarin per day | `saltwater.mandarinCopepodsPerDay` | 1.0 |
| Clownfish larva days | `saltwater.clownLarvaDays` | 3.0 |
| Clownfish larvae surviving without food | `saltwater.clownLarvaSurvival` | 0.05 |
| Highest flow for seahorses | `seahorses.maxFlow` | 0.6 |
| Seahorses need hitching posts | `seahorses.needHitchingPosts` | true |
| Seahorse feedings per day | `seahorses.feedingsPerDay` | 2.0 |
| Seahorse food share next to fast fish | `seahorses.foodShareWithFastFish` | 0.35 |
| Fast fish harass seahorses | `seahorses.harassedByFastFish` | true |
| Days in the brood pouch | `seahorses.pouchDays` | 4.0 |
| Beautiful wild animals | `wildlife.beautifulWildChance` | 0.03 |
| Mutations of the other animals | `wildlife.otherMutationChance` | 0.003 |
| Genes always visible | `wildlife.genesAlwaysVisible` | false |
| Wild fish nearby at most | `wildlife.wildFishNearby` | 6 |
| Wild small animals nearby at most | `wildlife.wildCrittersNearby` | 8 |
| Spawn pass interval | `wildlife.spawnPassInterval` | 200 |
| Wild fish per player at most | `wildlife.spawnPassPerPlayer` | 10 |
| Wild small animals per player at most | `wildlife.spawnPassCrittersPerPlayer` | 12 |
| Big tank: maximum size X | `bigTankRules.bigMaxSizeX` | 32 |
| Big tank: maximum size Y | `bigTankRules.bigMaxSizeY` | 16 |
| Big tank: maximum size Z | `bigTankRules.bigMaxSizeZ` | 32 |
| Interior scale 8 above | `bigTankRules.interiorScale8Above` | 16 |
| Interior scale 4 above | `bigTankRules.interiorScale4Above` | 32 |
| Longer side per metre | `bigAnimalRules.longSidePerMetre` | 12.0 |
| Shorter side per metre | `bigAnimalRules.shortSidePerMetre` | 6.0 |
| Height per metre | `bigAnimalRules.heightPerMetre` | 3.0 |
| Water per cubic metre | `bigAnimalRules.waterPerCubicMetre` | 100.0 |
| Dolphin hungry after | `bigAnimalRules.dolphinHungryDays` | 2.0 |
| Wild big animals nearby | `bigAnimalRules.bigWildNearby` | 1 |
| Big animal spawn chance | `bigAnimalRules.bigSpawnChance` | 0.25 |
| Transport tub slowness | `bigAnimalRules.tubSlowness` | 0.35 |
| Large net chance | `bigAnimalRules.largeNetChance` | 0.04 |
| Steel leader chance | `bigAnimalRules.steelLeaderChance` | 0.05 |
| Paludarium from land share | `terrarium.paludariumLandShare` | 0.15 |
| Terrarium from land share | `terrarium.terrariumLandShare` | 0.9 |
| Heat mat lift | `terrarium.heatMatLift` | 8.0 |
| Basking lamp: air warming | `terrarium.baskingLampAir` | 4.0 |
| Basking spot warmer by | `terrarium.baskingSpotLift` | 12.0 |
| Basking lamp UV | `terrarium.baskingLampUv` | 5.0 |
| Sunlight UV | `terrarium.sunUv` | 3.0 |
| Mister humidity | `terrarium.misterHumidity` | 40.0 |
| Humidity from water | `terrarium.waterHumidity` | 35.0 |
| Humidity from plants | `terrarium.plantHumidity` | 15.0 |
| Air temperature time constant | `terrarium.airTauDays` | 0.05 |
| Humidity time constant | `terrarium.humidityTauDays` | 0.03 |
| Mister water use | `terrarium.misterMbPerSecond` | 2.0 |
| Harm after | `terrarium.harmAfterDays` | 1.0 |
| Brumation | `terrarium.brumation` | true |
| Brumation below | `terrarium.brumationBelow` | 12.0 |
| Incubation speed | `terrarium.incubationSpeed` | 1.0 |
| Days between clutches | `terrarium.clutchIntervalDays` | 4.0 |
| Mob jar: health at most | `terrarium.mobCatchHealth` | 0.25 |
| Undead burn without a lid | `terrarium.mobUndeadBurn` | false |
| Mobs in glass breed | `terrarium.mobBreeding` | true |
| Terrarium box: more animals | `terrarium.boxAllow` | [] |
| Heat mat FE per tick | `terrarium.heatMatFePerTick` | 4.0 |
| Mister FE per tick | `terrarium.misterFePerTick` | 6.0 |
| Breeding speed | `foreign.foreignBreedingSpeed` | 1.0 |
| Health timer speed | `foreign.foreignHealthSpeed` | 1.0 |
| Betta size | `sizes.betta` | NORMAL |
| Water per sump | `sump.sumpWaterBlocks` | 0.5 |
| Nitrate per Chaetomorpha | `sump.refugiumNitratePerAlgae` | 0.6 |
| Chaetomorpha doubling (days) | `sump.chaetoDoublingDays` | 4.0 |
| Calcium of the calcium reactor per day | `sump.calciumReactorCalciumPerDay` | 40.0 |
| Coral rubble of the calcium reactor per day | `sump.calciumReactorRubblePerDay` | 2.0 |
| Insects for the archerfish per day | `brackish.archerfishInsectsPerDay` | 6.0 |
| Archerfish splashes players | `brackish.archerfishSplashChance` | 0.02 |
| Larva days of the Amano shrimp | `brackish.amanoLarvaDays` | 3.0 |
| Amano larvae in fresh water (days) | `brackish.amanoFreshLarvaDays` | 1.0 |
| Survival of the Amano larvae | `brackish.amanoLarvaSurvival` | 0.35 |
| Days per mangrove growth stage | `brackish.mangroveStageDays` | 1.5 |
| Own tanks before he comes | `hiredAquarist.minOwnTanks` | 3 |
| Arrival near own tanks | `hiredAquarist.arrivalRadius` | 32 |
| Return after at least (days) | `hiredAquarist.returnDaysMin` | 5 |
| Return after at most (days) | `hiredAquarist.returnDaysMax` | 10 |
| Waits for an answer (days) | `hiredAquarist.offerDays` | 1.0 |
| Tanks per aquarist | `hiredAquarist.maxTanksCared` | 16 |
| Work radius | `hiredAquarist.workRadius` | 32 |
| Range of the food devices | `hiredAquarist.foodRange` | 16 |
| Home radius | `hiredAquarist.homeRadius` | 32 |
| Wage | `hiredAquarist.wage` | true |
| Wage in emeralds | `hiredAquarist.wageEmeralds` | 1 |
| Wage in food | `hiredAquarist.wageFood` | 3 |
| Leaves after (days without wage) | `hiredAquarist.unpaidDaysUntilLeave` | 3 |
| Work speed without wage | `hiredAquarist.unpaidWorkSpeed` | 0.5 |
| Chat reports | `hiredAquarist.chatReports` | DAILY |
| FTB Teams: team tanks | `hiredAquarist.ftbTeams` | true |
| Aquarists per player | `hiredAquarist.maxAquarists` | 3 |
| Days before a friend | `hiredAquarist.friendAfterDays` | 7 |
| Tanks per aquarist | `hiredAquarist.tanksPerAquarist` | 3 |
| Days without trouble | `hiredAquarist.friendCalmDays` | 3 |
| Days a friend waits for a home | `hiredAquarist.friendHomeGraceDays` | 5 |
| Give the handbook | `guide.giveBook` | ON_FIRST_CATCH_OR_CRAFT |
| Largest pond | `ponds.maxWaterBlocks` | 1024 |
| Scan interval | `ponds.rescanTicks` | 100 |
| Thermal inertia of ponds | `ponds.temperatureTauDays` | 1.0 |
| Temperature without weather | `ponds.mildTemperature` | 18.0 |
| Rain | `ponds.rainPerDay` | 30.0 |
| Evaporation | `ponds.evaporationPerDay` | 4.0 |
| Low level | `ponds.lowLevelBelow` | 40 |
| Pump filter | `ponds.pumpFilterBlocks` | 16 |
| Multiblock filter in a pond | `ponds.multiblockFilterFactor` | 3.0 |
| Water feature oxygen | `ponds.waterFeatureOxygen` | 5.0 |
| Water feature flow | `ponds.waterFeatureFlow` | 40 |
| Water feature FE | `ponds.waterFeatureFe` | 4 |
| No natural spawns in ponds | `ponds.blockNaturalSpawns` | true |
| Self-cleaning | `ponds.naturalCleaning` | 0.25 |
| Cleaning by plants | `ponds.plantCleaning` | 2.0 |
| Water per fish | `ponds.blocksPerFish` | 4.0 |
| Most animals per pond | `ponds.maxAnimals` | 96 |
| Interior snapshots on disk | `performance.interiorSnapshots` | true |
| Calmer fish AI far from players | `performance.throttleFarFishAi` | true |
| Time in unloaded chunks | `simulateUnloadedTime` | false |

**Common config (`config/bettacraft-common.toml`: feature switches, debug log)**

| Option | Key | Default |
|---|---|---|
| Preset | `preset` | CUSTOM |
| Keep despite the preset | `presetKeep` | [] |
| Spawn weight | `spawn.weight` | 8 |
| Minimum group size | `spawn.minGroupSize` | 1 |
| Maximum group size | `spawn.maxGroupSize` | 2 |
| Spawn weight of wild fish | `spawn.wildFishWeight` | 5 |
| Spawn weight of wild small animals | `spawn.wildCritterWeight` | 6 |
| Wild plant frequency | `spawn.wildPlantFrequency` | 1.0 |
| Big animal spawn weight | `spawn.bigAnimalWeight` | 1 |
| Fish bag recipe | `recipes.fishBag` | AUTO |
| Overlay mod | `compat.overlayProvider` | AUTO |
| Bettas | `features.bettas.enabled` | true |
| Wild bettas spawn | `features.bettas.wildSpawns` | true |
| Wild betta species | `features.bettas.wildSpecies` | true |
| Breeding | `features.breeding.enabled` | true |
| Mutations of every animal | `features.breeding.mutations` | true |
| Beautiful wild colours | `features.breeding.wildColors` | true |
| Magnifier | `features.breeding.magnifier` | true |
| Filters suck in young animals | `features.breeding.fryIntake` | true |
| Population limit per species | `features.breeding.populationLimit` | true |
| Tank interior | `features.interior.enabled` | true |
| Path finding in the interior | `features.interior.pathfinding` | true |
| Clean up removed interiors | `features.interior.cleanup` | true |
| Substrate trowel | `features.interior.substrateTrowel` | true |
| Floating plants | `features.floatingPlants.enabled` | true |
| Wild floating plants | `features.floatingPlants.wildPlants` | true |
| Aquarium plants | `features.aquaticPlants.enabled` | true |
| Wild aquarium plants | `features.aquaticPlants.wildPlants` | true |
| Plants with the net | `features.aquaticPlants.netCatches` | true |
| Rolling Marimo balls | `features.aquaticPlants.marimoRolling` | true |
| Epiphytes and mosses on block sides | `features.aquaticPlants.epiphyteSides` | true |
| Plants of Minecraft and other mods work | `features.aquaticPlants.foreignPlants` | true |
| Algae | `features.algae.enabled` | true |
| Shrimp, snails and crayfish | `features.invertebrates.enabled` | true |
| Wild small animals in the world | `features.invertebrates.wildSpawns` | true |
| Caridina bee shrimp | `features.invertebrates.caridina` | true |
| Sulawesi animals | `features.invertebrates.sulawesi` | true |
| Big crayfish | `features.invertebrates.bigCrayfish` | true |
| Snail colours | `features.invertebrates.snailColors` | true |
| List of single small animals | `features.invertebrates.animalList` | true |
| Dwarf clawed frogs | `features.frogs.enabled` | true |
| Wild frogs spawn | `features.frogs.wildSpawns` | true |
| Frog breeding | `features.frogs.breeding` | true |
| Tankmate fish | `features.tankmates.enabled` | true |
| Wild tankmates spawn | `features.tankmates.wildSpawns` | true |
| Schools in the wild | `features.tankmates.wildSchools` | true |
| Guppy and endler genetics | `features.tankmates.livebearerGenetics` | true |
| Green neon tetra | `features.tankmates.greenNeonTetra` | true |
| Cichlids | `features.tankmates.cichlids` | true |
| Puffers | `features.tankmates.puffers` | true |
| Barbs and loaches | `features.tankmates.barbsAndLoaches` | true |
| More community fish | `features.tankmates.communityFish` | true |
| Gouramis | `features.tankmates.gouramis` | true |
| Bred forms of tetras and corydoras | `features.tankmates.tetraCoryForms` | true |
| Killifish | `features.tankmates.killifish` | true |
| More bottom fish | `features.tankmates.moreBottomFish` | true |
| Salt water | `features.saltwater.enabled` | true |
| Salt from the furnace | `features.saltwater.mineralSalt` | true |
| Reef fish | `features.saltwater.reefFish` | true |
| Seahorses | `features.saltwater.seahorses` | true |
| More reef animals | `features.saltwater.moreReefAnimals` | true |
| Clownfish larvae and their food chain | `features.saltwater.larvaRearing` | true |
| Corals | `features.corals.enabled` | true |
| Wild corals on the reefs | `features.corals.wildCorals` | true |
| Reef dosing | `features.corals.reefDosing` | true |
| Vanilla and mod animals | `features.foreignAnimals.enabled` | true |
| Care for animals of other mods | `features.foreignAnimals.care` | true |
| Breeding of animals of other mods | `features.foreignAnimals.breeding` | true |
| Suppress their own breeding | `features.foreignAnimals.suppressOwnBreeding` | true |
| Axolotl care | `features.foreignAnimals.axolotlCare` | true |
| Land and marsh animals of other mods | `features.foreignAnimals.terrarium` | true |
| Minecraft animals as terrarium pets | `features.foreignAnimals.vanillaPets` | true |
| Power (FE) | `features.power.enabled` | true |
| Power regulator | `features.power.regulator` | true |
| Winding with the crank | `features.power.winding` | true |
| Joined cabinets add to the tank's store | `features.power.cabinetSharedSpring` | true |
| Crank charges the tank's store | `features.power.tankCrank` | true |
| Catch guard | `features.equipment.catchGuard` | true |
| Break protection | `features.equipment.breakProtection` | true |
| Tank users | `features.equipment.tankUsers` | true |
| Clip-on feeder | `features.equipment.clipOnFeeder` | true |
| Stone cabinets | `features.equipment.stoneCabinets` | true |
| Outlet side of the cabinet filter | `features.equipment.cabinetOutletSide` | true |
| Cabinet fronts | `features.equipment.cabinetFronts` | true |
| Several animals per bucket and bag | `features.equipment.bigContainers` | true |
| Aeration | `features.equipment.aeration` | true |
| More internal filters | `features.equipment.moreInternalFilters` | true |
| Cabinets under the whole tank | `features.equipment.cabinetArea` | true |
| External filter below the tank | `features.equipment.filterBelowTank` | true |
| Multiblock external filter | `features.equipment.multiblockFilter` | true |
| Filter media by automation | `features.equipment.filterMediaAutomation` | true |
| LED tiers | `features.equipment.ledTiers` | true |
| Dimmer and daylight timer | `features.equipment.lightTimer` | true |
| Light bar on a lid | `features.equipment.lightOnLid` | true |
| Tanks side by side | `features.equipment.separateTanks` | true |
| Stainless steel | `features.equipment.stainlessSteel` | true |
| Pipes | `features.pipes.enabled` | true |
| Interior pipes | `features.pipes.interiorPipes` | true |
| Automatic water change | `features.pipes.autoWaterChange` | true |
| Top-off | `features.pipes.topOff` | true |
| Drain | `features.pipes.drain` | true |
| Filter lines and guards | `features.pipes.filterLines` | true |
| Water change at the filter | `features.pipes.filterWater` | true |
| Pipe covers | `features.pipes.pipeCovers` | true |
| Pipe pliers | `features.pipes.pipeWrench` | true |
| Water chemistry | `features.waterChemistry.enabled` | true |
| Oxygen | `features.waterChemistry.oxygen` | true |
| CO2 dosing | `features.co2.enabled` | true |
| Reverse osmosis | `features.osmosis.enabled` | true |
| Live food | `features.liveFood.enabled` | true |
| Live food cultures | `features.liveFood.cultures` | true |
| Live food pump | `features.liveFood.pump` | true |
| Culture jars on blocks | `features.liveFood.cultureJars` | true |
| Plain water in swamps and seas | `features.liveFood.plainWater` | true |
| Water canister and bottles | `features.liveFood.canisterBottles` | true |
| Wild daphnia and tubifex | `features.liveFood.wildStarters` | true |
| Hay infusion | `features.liveFood.hayInfusion` | true |
| Food maker | `features.foodMachine.enabled` | true |
| Food variety | `features.foodVariety.enabled` | true |
| Food sizes | `features.foodVariety.foodSizes` | true |
| Liquid fertilizer | `features.fertilizer.enabled` | true |
| Fertilizer in the dosing pump | `features.fertilizer.dosing` | true |
| Monitors | `features.monitors.enabled` | true |
| Big tanks | `features.bigTanks.enabled` | true |
| Big animals | `features.bigTanks.bigAnimals` | true |
| Terrarium and paludarium | `features.terrariums.enabled` | true |
| Terrarium devices | `features.terrariums.devices` | true |
| Tank type switch | `features.terrariums.tankMode` | true |
| Amphibians and reptiles | `features.terrariums.herps` | true |
| Breeding of amphibians and reptiles | `features.terrariums.herpBreeding` | true |
| Rain starts the courtship | `features.terrariums.rainCourtship` | true |
| Wild amphibians and reptiles | `features.terrariums.wildHerps` | true |
| Turtles | `features.turtles.enabled` | true |
| Turtle breeding | `features.turtles.breeding` | true |
| Wild turtles | `features.turtles.wildSpawns` | true |
| Sea turtles | `features.turtles.seaTurtles` | true |
| Terrarium plants | `features.terrariumPlants.enabled` | true |
| Wild terrarium plants | `features.terrariumPlants.wildPlants` | true |
| Tortoises graze | `features.terrariumPlants.tortoiseGrazing` | true |
| Dart frog tadpoles in bromeliads | `features.terrariumPlants.bromeliadTadpoles` | true |
| Snakes and geckos hide in plants | `features.terrariumPlants.hiding` | true |
| Mobs in glass | `features.mobsInGlass.enabled` | true |
| Sump | `features.sump.enabled` | true |
| Refugium | `features.sump.refugium` | true |
| Calcium reactor | `features.sump.calciumReactor` | true |
| Brackish water | `features.brackish.enabled` | true |
| Archerfish | `features.brackish.archerfish` | true |
| Mudskipper | `features.brackish.mudskipper` | true |
| Mangroves | `features.brackish.mangroves` | true |
| Amano shrimp | `features.brackish.amanoShrimp` | true |
| Decoration | `features.decor.enabled` | true |
| Detailed skull and shipwreck | `features.decor.detailed` | true |
| Leaf litter and shelter | `features.decor.effects` | true |
| New plant look | `features.visuals.plantMeshes` | true |
| Swaying water plants (Minecraft, other mods) | `features.visuals.swayingForeignPlants` | true |
| Smooth swimming | `features.visuals.smoothSwimming` | true |
| Lively animal movement | `features.visuals.livelyMovement` | true |
| Fish keep their distance | `features.visuals.fishSpacing` | true |
| Status marks in the animal lists | `features.visuals.statusMarks` | true |
| Animal behaviour | `features.visuals.animalBehaviour` | true |
| Climbing animals in the world | `features.visuals.worldClimbing` | true |
| Snakes lie over steps | `features.visuals.snakeOnSteps` | true |
| Device sounds | `features.sounds.enabled` | true |
| Own spawn pass for wild animals | `features.wildSpawnPass.enabled` | true |
| Aquarist villager | `features.sources.aquaristVillager` | true |
| Hired aquarist | `features.aquaristNpc.enabled` | true |
| Several aquarists | `features.aquaristNpc.team` | true |
| Aquarist breeds food | `features.aquaristNpc.food` | true |
| Aquarist makes food himself | `features.aquaristNpc.foodMaking` | true |
| Aquarist plant chest | `features.aquaristNpc.plantChest` | true |
| Aquarist tops up the water | `features.aquaristNpc.topUp` | true |
| Aquarist washes out filters | `features.aquaristNpc.filterMulm` | true |
| Aquarist uses the plant trimmings | `features.aquaristNpc.plantFood` | true |
| Aquarist crafts basic ingredients | `features.aquaristNpc.vanillaRecipes` | true |
| Aquarist needs fish bags | `features.aquaristNpc.bags` | true |
| Ponds | `features.ponds.enabled` | true |
| Weather and seasons | `features.ponds.nature` | true |
| Pond technology through pipes | `features.ponds.devices` | true |
| Pond heaters and coolers | `features.ponds.pondHeaters` | true |
| Water features | `features.ponds.waterFeatures` | true |
| Disguising water features | `features.ponds.waterFeatureDisguise` | true |
| Breeding in ponds | `features.ponds.breeding` | true |
| Pond fish | `features.ponds.pondFish` | true |
| Pond plants | `features.ponds.pondPlants` | true |
| Aquarium plants and corals in ponds | `features.ponds.aquaticPlants` | true |
| Create | `features.compat.create.enabled` | true |
| Tanks on Create contraptions | `features.compat.create.contraptions` | true |
| Care on the road | `features.compat.create.travelCare` | true |
| Create rotation for devices | `features.compat.create.rotation` | true |
| Create Display Links | `features.compat.create.displayLinks` | true |
| Create drive for tanks | `features.compat.create.drive` | true |
| Create shaft on the cabinet | `features.compat.create.cabinetDrive` | true |
| Mekanism | `features.compat.mekanism` | true |
| EnderIO | `features.compat.enderio` | true |
| Thermal | `features.compat.thermal` | true |
| JEI | `features.compat.jei` | true |
| Recipe transfer (+ button) | `features.compat.recipeTransfer` | true |
| Jade, The One Probe, WTHIT | `features.compat.overlays` | true |
| GuideME handbook | `features.compat.guideme` | true |
| Better Fish Tanks | `features.compat.betterFishTanks` | true |
| Waypoints for alarms (map mods) | `features.compat.journeymap` | true |
| Events for modpack scripts | `features.compat.modpackEvents` | true |
| Minecraft sounds | `sounds.useVanilla` | false |
| Find other water plants by themselves | `swaying.autoDetect` | true |
| Never sway | `swaying.exclude` | [] |
| Debug log level | `debug.logLevel` | INFO |
| Debug log areas | `debug.areas` | [all] |

**Client config (`config/bettacraft-client.toml`)**

| Option | Key | Default |
|---|---|---|
| Check for updates | `checkForUpdates` | true |
| Animation distance | `render.animationDistance` | 48 |
| Small animals visible up to | `render.smallAnimalRenderDistance` | 8 |
| Critter detail distance | `render.critterDetailDistance` | 12 |
| Critters drawn up to | `render.critterRenderDistance` | 48 |
| Critter shadows with shaders | `render.critterShadows` | NONE |
| Critters as one mesh | `render.critterMesh` | ON |
| Critter mesh rebuilds per second | `render.critterMeshRate` | 20 |
| Skip hidden tanks and animals | `render.occlusionCulling` | true |
| Water surface animation | `render.waterSurfaceAnimation` | true |
| Miniature render distance | `render.miniatureRenderDistance` | 64 |
| Real plant leaves in miniatures up to | `render.miniaturePlantMeshDistance` | 32 |
| Swaying plant leaves in miniatures up to | `render.miniaturePlantSwayDistance` | 12 |
| Frame time for swaying plants (ms) | `render.miniaturePlantSwayTimeBudget` | 2.0 |
| Flush before miniatures with shaders | `render.miniatureShaderFlush` | true |
| Miniature shadows with shaders | `render.miniatureShadows` | false |
| Plant shadows with shaders | `render.miniaturePlantShadows` | true |
| New plant look | `render.plantMeshes` | true |
| Swaying water plants in miniatures | `render.swayingPlants` | true |
| Tank detail distance | `render.tankDetailDistance` | 48 |
| Connected glass | `render.connectedGlass` | true |
| Tank edge width | `render.tankEdgeWidth` | 0.25 |
| Name sign size | `render.signScale` | 1.0 |
| Water tint of coloured lights | `render.lightTint` | 0.6 |
| Sloshing water on the road | `render.travelSloshing` | 1.0 |
| Walk animation in tanks | `render.walkAnimationBoost` | auto |
| Log miniature statistics | `render.logMiniatureStats` | false |
| Leave hint in the interior | `hud.interiorLeaveHint` | true |
| Filter sound | `sound.filterSound` | true |
| Filter volume | `sound.filterVolume` | 1.0 |
| Air pump volume | `sound.airPumpVolume` | 1.0 |
| Air stone volume | `sound.airStoneVolume` | 1.0 |
| Flow pump volume | `sound.flowPumpVolume` | 1.0 |
| Feeder volume | `sound.feederVolume` | 1.0 |
| Air pump sound | `sound.airPumpSound` | false |
| Flow pump sound | `sound.flowPumpSound` | false |
| Alarm waypoints of all tanks | `map.showAlarmWaypoints` | true |
| JourneyMap | `map.journeyMap` | true |
| Xaero's Minimap / World Map | `map.xaerosMinimap` | true |
| FTB Chunks | `map.ftbChunks` | true |
| Technical details in the handbook | `handbook.technicalDetails` | false |

## In this chapter

<SubPages icons={true} />
