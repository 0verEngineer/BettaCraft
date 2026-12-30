# Bettacraft – notes for Claude Code

Betta fish and aquarium mod for Minecraft 1.21.1 (NeoForge and Fabric; ports to 1.21.11 and 26.x, see Ports). modid `bettacraft`, package `org.overengineer.bettacraft`,
MIT licence (code, generator and all assets). Target: the ATM10 modpack (NeoForge 21.1.x; built against
`neo_version` in `gradle.properties`, runs on `[21.1.200,)`), Java 21, ModDevGradle, Gradle 9. M52: multiloader layout
(`common/` + one module per loader), see the Ports section. The user is German and
writes in German; code, comments, commits, README and CHANGELOG are English, the handbook is English and German.

## Repo layout

| Path | What |
|---|---|
| `common/src/main` | the mod, loader-independent (compiled against vanilla only, NeoForm mode); everything loader-specific goes through `platform/` (`Platform`, `ClientPlatform`, shims with NeoForge's names: `DeferredRegister`, `IItemHandler`, `FluidStack`, `PacketDistributor` ...) |
| `common/src/generated` | output of `gradlew runData` (recipes, tags, models, `en_us.json`, advancements), committed |
| `common/src/test` | JUnit tests (genetics, chemistry, lang completeness, config labels, ids, handbook generator `guide/GuideGen` + `GuideGenTest`, `GuidePagesTest`); compiled in common, run by the neoforge module |
| `common/accesstransformer.cfg` | the vanilla members NeoForge's AT opens and common uses (compile only) |
| `neoforge/src/main` | the NeoForge mod: entry point `neoforge/BettaCraftNeoForge`, platform implementation, capabilities, NeoForge event glue (`*NeoForgeEvents`), datagen, baked models, JEI/REI/EMI/Jade/WTHIT/TOP/GuideME/Create compat (REI/EMI/JEI/Jade/WTHIT/TOP shared with Fabric); jar = common + neoforge |
| `fabric/` | the Fabric mod (Loom): `fabric/BettaCraftFabric` (entry point), `FabricPlatform`, `FabricRegistration`, `FabricNetwork`, `FabricCapabilities`/`FabricTransfer` (transfer API, TR Energy), `FabricGameEvents` + `mixin/` (NeoForge events), `FabricWorld` (spawns, loot), `FabricConditions`, client `FabricClientPlatform`/`FabricDynamicModel`/`FabricModels`; dev: `fabric/src/dev` (smoke, GameTest runner, stubs in `src/devstubs`) |
| `neoforge/src/dev` | development-only source set, merged into the mod in every `gradlew run*` task but never in the jar: smoke scenes `DevSmoke*` / `DevClientSmoke*`, the showcase world (`command/DevShowcase`), GameTests (`gametest/`) and their template |
| `tools/assetgen` | procedural textures, models, sounds, logo, handbook image crops, README media (Python, `py` launcher with PIL + numpy); outputs are committed |
| `modpack/` | files for modpack makers, not in the jar: FTB Quests chapter (made by `tools/modpack/ftbquests_chapter.py`), KubeJS example; `gradlew modpackZip` |
| `tools/ci` | `release_tag.sh` (tag parsing of `release.yml`), `branch.sh` (the branch facts of the workflows), `curseforge-<loader>.txt` (the CurseForge dependencies of this branch), M74: `modrinth.py` (Modrinth version upload and project sync, `test_modrinth.py`), `modrinth-projects.txt` (CurseForge slug -> Modrinth id), `modrinth-project.json` (project fields, AI disclosure, icon) |
| `tools/test-matrix.sh`, `tools/test-matrix.txt` | M69: the test matrix of the branch (see Build and test) |
| `gradle/dev-mods.json`, `gradle/dev-mods.gradle`, `tools/devmods` | M59: the manifest of every foreign test mod of this branch (per loader and group folder: Modrinth / CurseMaven / FTB Maven coordinate, size, SHA-1, SHA-256), the Gradle script that downloads and checks them into the group folders, `update_manifest.py` that rewrites the manifest from the folders |
| `tools/upgrade/references.json` | M59: the commit each upgrade reference world of this branch is built from (`smoketestUpgrade` builds a missing one) |
| `tools/upgrade` | builds the reference world of an old version for `smoketestUpgrade` |
| `docs/description.md` | the CurseForge and Modrinth mod page (English only); `gradlew curseforgeDescription` makes the paste-ready CurseForge version with pinned image links and the Modrinth body (`build/modrinth/`, also `modrinthDescription`) |
| `docs/modrinth-gallery.json` | M74: the Modrinth gallery (files of `docs/images`, titles, captions, order, featured), synced by the release |
| `FEATURES.md` | every feature in detail with its pictures (the README has the short, folded list and links to it); same on every branch |
| `docs/ideas.md` | the backlog of ideas not implemented yet (numbered entries, open / performance / rejected); same on every branch |
| `docs/images` | README / CurseForge / Modrinth media (made by `tools/assetgen/readme_media.py`; banner by `preview.py`) |
| `.github/workflows` | `build.yml` (push to a release branch, PRs; manual *full* run), `release.yml` (tag `v<mod_version>+<loader>-<mc>`), `integration.yml` (manual only); M69: the same files on every branch, the branch facts come from `gradle.properties` (`java_version`, `fabric_game_versions`, `release_make_latest`) and `tools/ci` (`branch.sh`, `release_tag.sh`, `curseforge-<loader>.txt`) |

## Key systems (where to look)

- **Tank multiblock** `tank/`: `TankBlock`, `TankBlockEntity` (controller), `TankMultiblock`, `TankData` (+ schema and
  migrations in `data/schema/Schemas.java`), `TankCare` (care loop every 20 ticks), `TankWater`, `TankBreeding`,
  `TankPower`, `TankWaterVolume` (free shapes), `TankInteractions` / `TankInhabitants` (putting animals in).
- **Interior dimension** `tank/interior/`: a void pocket dimension at 16 blocks per tank block (`InteriorManager`,
  `InteriorRegion`, `InteriorEquipment` index, `Substrate`, `InteriorSync` deltas to the client). The client draws it
  in the tank as a **miniature** (`client/interior/MiniatureRenderer`, plant meshes `MiniaturePlants` /
  `PlantMeshRenderer`, sway `MiniatureSway`, Iris support `IrisCompat`).
- **Bettas and genetics**: `entity/betta/` (entity, care, swim goal), `genetics/` (loci, alleles, Mendel crosses,
  data-driven colours / genes / varieties, `BettaVarietyTable`), livebearer genetics `genetics/livebearer/`; renderers
  and composited skins in `client/render/`; models from `tools/assetgen/model_defs.py`.
- **Tankmates and critters**: fish `tankmates/` + `entity/tankmate/` (real entities); shrimp, snails, crayfish, hermit
  crabs are lightweight `critters/` stored in the tank data and synced. Wild spawns in `world/` and `sources/`.
- **Plants and corals**: `plants/` (`PlantSpecies`, `InteriorPlants`, growth in the interior), floating plants
  `tank/plants/`, reef `reef/` (corals, dosing pump, skimmer). Leaf / polyp meshes `client/interior/PlantMesh*`.
- **Equipment and tech**: `equipment/` (filters, cabinets, lights, feeders, air pump), `filter/` (multiblock filter),
  `plumbing/` (pipes, pumps, reservoir, water changer), `co2/`, `osmosis/`, `chem/` (TDS, pH, hardness), `crucible/`.
- **Food** `food/`: food kinds by tags (`BettaFood`), live food breeders and cultures, the live food pump (`LiveFood`,
  fluid `bettacraft:live_food`), the food maker (`FoodMakerBlockEntity`, recipes `bettacraft:food_maker`) and food
  variety (`FoodDiet`: food groups and diets as item tags, the diet memory in `BettaHealth`).
- **Ponds** `pond/`: the pond pump multiblock (`PondPumpBlockEntity`, `PondScan`, `PondData`), care, climate, breeding,
  feeding, the pump's side roles and lines (`PondFaceRole`, `PondLines`, `PondDevices`), water features `pond/feature/`
  (spout, waterfall stone, fountain; `PondWaterFeatures`), pond plants `pond/plants/`, the menu (`PondMenu`, `PondScreen`),
  `/bettacraft pond` (`PondCommand`).
- **Terraria, paludaria, reptiles and amphibians** `terrarium/`: `HerpEntity` + `HerpSpecies` (geckos, frogs, turtles,
  snakes), climate (`Climate`, basking lamp, heat mat, mister), `HerpBreeding` / `HerpClutch`, land movement, the animal box.
- **Animals of other mods** `foreign/`: data-driven profiles (`ForeignProfiles`, `/bettacraft foreign`), their care, food,
  breeding, nests, terrarium and water-part rules, Minecraft pets; foreign plants in `plants/foreign/`.
- **Big animals** `big/` (the size rule, large net, steel leader, transport tub, dolphin care), **mobs in glass** `mobs/`
  (mob jar, `GlassMobs`), **catchers** `containers/` (buckets, bags, critter buckets, `ContainerRules`, `CatchGuard`).
- **Aquarist villager** `villager/` (profession, trades, prices, breeding basin) and the **hired aquarist** `aquarist/`
  (`AquaristEntity`, work loop `AquaristWork` / `AquaristTask`, arrival and team of friends, menu, records, access rules).
- **Monitor** `monitor/`: the monitor block and its dashboard (`DashboardLayout`, tiles, values, `TankHistory`), alarms
  (`MonitorAlarms`) and their map waypoints (`AlarmWaypointBook`, map mods in `client/map/`).
- **Smaller systems:** `progression/` (advancement triggers `ModTriggers`, the handbook item `GuideBook`, item hints),
  `fertilizer/` (fertilizer maker and bottles), `winding/` (the crank and the springs of devices without FE), `decor/` (decoration
  structures from templates, litter), `tank/interior/trowel/` (substrate trowel: shapes, fill area, credit).
- **Menu**: `client/screen/TankScreen` (tabs) + `tank/menu/`. Info overlays (Jade/TOP/WTHIT) share `compat/info`.
  Other mods only through ids, tags and reflection (`compat/`, `datagen/Compat.java`), no compile dependencies.
- **Config**: `config/ServerConfig`, `CommonConfig`, `ClientConfig`; every option needs an en label (datagen `LangEn.java`
  → `runData`) and a de label (`assets/bettacraft/lang/de_de.json`), see `ConfigLangTest`.
- **Feature switches** (M33) `config/`: the tree `features.<group>.enabled` + sub-switches in the common config, one enum
  `Feature` (path, parent, `requires`, old pre-M33 keys, en label + tooltip; de in `de_de.json`). Ask only
  `Features.enabled(Feature.X)` (own switch, parents and requirements). `FeatureContent` maps items, recipes and source
  targets to features; datagen gives every recipe a `bettacraft:feature` condition (`FeatureCondition`), loot modifiers a
  `bettacraft:feature` loot condition, the trader offers, net tables and spawn rules check `Features`. Old flat keys are
  moved once by `FeatureMigration` before the common config loads.
- **Handbook** (GuideME, M85: embedded on both loaders, NeoForge GuideME from Maven Central, Fabric GuideME-Fabric; jar in jar,
  version + SHA-256 in `gradle/embedded-libs.json`, `gradle/embedded-libs.gradle`: `checkEmbeddedLibs`, `LICENSE-<name>` notices;
  our tags, deep navigation and mixins in `neoforge/compat/guideme` compiled into both jars): `assets/bettacraft/guides/bettacraft/guide/` (en) and `_de_de/` (de), images in
  `guide/images/` cropped from smoke screenshots by `tools/assetgen/guide_images.py`. Obtaining sections, profiles and
  species tables are generated from the game data: sources in `sources/` (`WildTables`, `TraderOffers`, `Sources`),
  page catalogue in `common/src/test/.../guide/GuideGen`, then `gradlew updateGuide`.
  M76: `DocNumbersTest` counts what README, FEATURES, CLAUDE, the mod page and the handbook state (handbook pages,
  advancements, quests, feature switches: exact; GameTests: "over N" in hundreds) and the Fabric minimums of the version table.
- **Debug log** (M57) `debug/`: areas `LogArea` (`care`, `breeding`, `tank`, `interior`, `network`, `compat`, `render`,
  `aquarist`, `world`, `update`); a debug line is always `if (LogArea.X.debug) LogArea.X.debug(...)` (no cost when off), repeating
  warnings `LogArea.X.warnThrottled(kind, ...)`. Common config `debug.logLevel` / `debug.areas`, `/bettacraft debug`, file
  `logs/bettacraft-debug.log` (`DebugLogFile`, background thread, 10 MB); `/bettacraft report` (`BugReport`); issue forms
  in `.github/ISSUE_TEMPLATE`.
- **Update check** (M73): `update/` (`SemVer`, `UpdateCheck`, `BuildInfo`; no Minecraft classes, `UpdateCheckTest`) asks
  GitHub's release list once per client start, `client/UpdateNotifier` writes the chat message (chat / ClickEvent API per
  Minecraft version). Version, Minecraft version, CurseForge and Modrinth page come from `assets/bettacraft/build.json`, expanded by
  `processResources` from `gradle.properties` (`curseforge_url`, `modrinth_url`; empty: no such link). Dev clients never ask GitHub (`DevUpdateCheck.early`, canned
  answers); `runClient -Psmoketestm73` checks every case, `-PrealUpdateCheck=<lower version>` asks the real API once.
- IDs must never contain `aquarium`, `fishtank`, `fish_tank`, `fishbowl`, `fish_bowl` (`CompatIdsTest`).

## Build and test

Always add `--no-configuration-cache` to `runClient`, `runServer`, `runData` and the GameTest runs.

```
./gradlew build                                   # jar + unit tests + verifyReleaseJar
./gradlew runGameTestServer --no-configuration-cache          # GameTests (add -Ppower for the FE mods)
./gradlew integrationTests --no-configuration-cache           # optional integration suite: every integrated mod (~6 min)
./gradlew zooTests --no-configuration-cache                   # optional zoo suite: mods we do NOT integrate (animals, plants)
./gradlew runData --no-configuration-cache        # regenerate common/src/generated
./gradlew updateGuide                             # regenerate the data-driven handbook sections
./gradlew runServer -Psmoketest --no-configuration-cache      # server smoke (also with -PnoCompat)
./gradlew runClient -Psmoketestm25c --no-configuration-cache  # a milestone's client smoke scene (background window)
./gradlew runClient -Psmoketestm43 -PnoJei --no-configuration-cache   # README / mod page media in a copy of the showcase world
                                                  # (after buildShowcase; again with -Pshaders), then py tools/assetgen/readme_media.py
                                                  # M58: -Pmediaparts=room,extras,showcase,m58,create (create: -Pcreate),
                                                  # -PmediaSource=<world> -PmediaWorld=<copy>; buildShowcase -PshowcaseWorld=<name>
                                                  # (never overwrite the user's "Bettacraft Schaukasten" / "Bettacraft Medien")
                                                  # M76: world names are plain folder names of run/saves (gradle/dev-runs.gradle);
                                                  # "Bettacraft Medien" and worlds not made by buildShowcase / the media run are
                                                  # replaced only with -PreplaceWorld=<name>
./gradlew runMultiplayerTest --no-configuration-cache         # dedicated server + two background clients
./gradlew smoketestUpgrade                        # loads a reference world of an old version, nothing may be lost
                                                  # (M59: built first from tools/upgrade/references.json when missing)
./gradlew smoketestWorldCleanup                   # M59: two server smokes in a row, the world is deleted and does not grow
./gradlew buildShowcase                           # showcase world "Bettacraft Schaukasten" (then -Pshowcasetour)
./gradlew verifyReleaseJar                        # jar has no dev/GameTest code, no foreign assets, right version
                                                  # (M76: rules shared with verifyFabricJar in gradle/verify-jar.gradle)
./gradlew releaseNotes                            # build/release-notes.md from the top CHANGELOG section
                                                  # (-PstrictReleaseNotes, as on a tag: fails on a filled [Unreleased])
bash tools/ci/push_tags.sh --version <v>          # M76: checks the release tags, prints the pushes (two tags per push;
                                                  # GitHub starts nothing for more than three); --push only with the user's OK
./gradlew curseforgeDescription                   # build/curseforge/ description (md + html) from docs/description.md
                                                  # (+ the Modrinth body build/modrinth/description.md, modrinthDescription)
py -I tools/ci/test_modrinth.py                   # M74: Modrinth release payloads offline (CI build.yml runs it too)
```

- **Test matrix** (M69, rule): `bash tools/test-matrix.sh [--parallel] ["<client task + flags>" ...]` runs everything that must
  be green, one step after the other with logs and `build/test-matrix/summary.txt` (exit 0 = green): runData diff, `build` +
  `:fabric:build`, both GameTest suites, both server smokes, the client smokes of `tools/test-matrix.txt` plus the
  milestone's own (one client at a time, background, muted, timeouts, stopped at a loading error). **Run it on every branch
  for every milestone and before every release**; while working `bash tools/test-matrix.sh quick <gametest-prefixes>`.

- **Dev clients are silent** (M54, `BackgroundSoundMixin`): every `runClient` / `runFabricClient` / `prodFabricClient`, all
  `-Psmoketest*` and `-Pbackground` runs and the multiplayer test clients play no sound (the volumes read 0, the saved options
  are not changed); `-Psound` to hear a dev client. M67.5: they also run without VSync (`BackgroundVsyncMixin`, the saved option
  stays; `-Pvsync` to keep it). M84.2: background and smoke clients pass NeoForge's loading warning screen by themselves
  (`DevLoadingWarnings`: foreign warnings such as REI's `@OnlyIn`); with loading errors or a screen still open after 15 s they log
  `[smoketest] FAILED: stuck on the loading ... screen` and quit, and the test matrix stops such a client at once. M54 client smoke `-Psmoketestm54` (`-Pm54parts=world,actions,tank,critters`):
  the movement of the animals as frame sequences.
- M53 client smoke `-Psmoketestm53` (both loaders, `runClient` / `runFabricClient`; `-Pm53parts=render,users,maps,interior,animals,critters`):
  users tab, gear + client config, waypoints in every map mod, interior brightness check (the 26.x black interior), every
  animal from six sides, the small animals, M11 + M13 and the frame rate (`render`; with `-Pshaders` / `-Pperf` the render
  matrix). Contact sheets of the animal shots: `builds/m53-textures/<mc>-<loader>/`.
- M63 client smoke `-Psmoketestm63 -Pshaders` (both loaders; `-Pm63packs=none,<pack.zip>,...`, `-Pm63tag=before|after`): the tank
  water in an unevenly lit room and outside, the scene switches Iris through every pack of the manifest (Complementary Reimagined
  and Unbound, BSL, MakeUp) and none (Fabric 1.21.1: `prodFabricClient -Psmoketestm63 -Pshaders` after one `runFabricClient -Pshaders`;
  Iris does not apply in the Fabric dev runtime of 1.21.1). `-Pgametestrepeat=<n>` (GameTests, both loaders) runs every test of the run n times (M72: copy i
  in its own batch `<batch>_r<i>`, so config batches stay alone), for hunting flaky tests (with `-Pgametests=<prefix>`).
  `-Pm63parts=water,decor`: `decor` is a decorated open tank whose miniature must not show outside the tank (with and without it).
- M74 client smoke `-Psmoketestm74 [-Pshaders]` (both loaders; Fabric 1.21.1 with Iris: `prodFabricClient`; `-Pm74parts=all,shaders,frames`,
  `-Pm74packs=none,<pack.zip>,...`): M75 `frames` = 24 consecutive frames (read back at `RenderSystem.flipFrame`, `DevWaterFrames`) of a
  waterfall's stream, bend and rings per pack, guards against frames without the water (flicker) and dark/brown rings
  (`screenshots/m75_frames.tsv`, strips `screenshots/m75/`). Stage draws use their own buffers: Iris swaps the level's buffer source.
- **Real-world tour** (M63b, rule of `AGENT-RULES.md` for every rendering change) `runClient -Psmoketestworldtour -Pshaders` (Fabric:
  `runFabricClient`, 1.21.1 `prodFabricClient`): a fresh copy `Bettacraft Rundgang` of the showcase (`-PtourSource=<world>`; default
  the showcase, else the branch's upgrade reference world), every tank from the front, the side, above and just below the surface,
  360 degree sweeps with the sky, for every pack of `-PtourPacks` (default none, Complementary Reimagined, BSL); guards: no miniature
  geometry outside the tank boxes (each sweep view again without miniatures), no glass on open tops (`summary.txt`). Pictures
  `run/<mc>/tour/<tag>/screenshots/<pack>/` (`-PtourTag`, `-PtourViews` (M63d: `break` = the refused break of every tank with a picture and data guard), `-PtourNames`, `-PtourLimit`, `-PtourRadius`); for the last release the same
  tour in a worktree of its tag with `-PtourBaseline`, then `py tools/tour/compare.py <old run> <new run> <out>` (pairs, diff list,
  contact sheets of every picture).
- **Overlay smoke** (M69.5): `runClient -Psmoketestoverlays -Poverlay=jade|wthit|top` (Fabric `runFabricClient`, each overlay mod
  alone): every block with overlay lines and every kind of animal, unsneaked and sneaked, read out of the mod's tooltip model
  (`OverlayReader`) and checked against `InfoData`/`InfoLines` and the expected list of `DevOverlayScene`; results
  `run[-fabric]/overlays/<loader>-<mod>.tsv` + `-summary.txt`, then `py tools/overlays/compare.py <out> --sheets` (all mods and
  loaders must say the same; contact sheets of the pictures).
- Client smoke scenes: one `DevClientSmokeMxx` per milestone, flag `-PsmoketestmXX` in `build.gradle`, screenshots in
  `run/screenshots/bettacraft_mXX_*.png`; freeze animals with `SmokeFreeze.freeze`. Look at the screenshots.
- **Foreign test mods come from `gradle/dev-mods.json`** (M59): a group flag makes Gradle download the group's jars from their
  official source (Modrinth Maven, CurseMaven, FTB Maven; Gradle cache, `--offline` works afterwards), check SHA-1 and SHA-256
  and copy them under their file names into the group folder (`run/<group>`, Fabric `run-fabric/<group>`, ports
  `run/<mc>/...`). Never copy jars by hand and never commit one. The group folders belong to the manifest (foreign jars are
  moved to `run/local-mods-backup/<date>/`); to try a mod: `run/local-mods` + `-Plocal`. A new test mod: jar into its group
  folder, `py -I tools/devmods/update_manifest.py`, commit `gradle/dev-mods.json`; `DevModsManifestTest` fails when a group the builds read
  is missing (a version without the mod: an entry in `gaps` with the reason). The versions are those of ATM10 / ATM10AA.
- Test worlds (M59): every world a test run makes (server smoke `run/world`, `world_biomes`, `oldworld_check`, client smoke
  `run/saves/bettacraft_smoketest_*` / `bettacraft_fabric_smoketest_*`, GameTest, upgrade, multiplayer, Fabric save/load and
  prod worlds) is deleted before the run and after a successful one; `-PkeepWorld` keeps it. Never the showcase or user worlds.
  The dev servers write `eula.txt` / `server.properties` themselves (offline, port `dev_server_port` / `dev_fabric_server_port`
  of `gradle.properties`, never 25565). M62: every server start checks its port first (not 25565, free), also the old
  version's server of the upgrade reference builder (`tools/upgrade/server_port.sh` pins it to the port Gradle chose); `DevServerPortsTest`.
- Optional dev mod groups, synced into the run's mods folder: `-Pshaders` (`run/shader-mods`: Sodium, Iris; Complementary in `run/shaderpacks`), `-Ppower`
  (`run/power-mods`), `-Paquatic` (`run/aquatic-mods`), `-Pbiomes` (`run/biome-mods`: biome mods such as Regions Unexplored and Oh The
  Biomes We've Gone; servers then use the world `run/world_biomes`; the biome tags `#bettacraft:*_waters` map their
  biomes to the wild animals, see `world/` and the GameTest `biomeModBiomesMapToTheirWaters`), `-Pstorage`
  (`run/storage-mods`: Applied Energistics 2 and Refined Storage; `StorageGameTests` move items with their buses), `-Pcreate`
  (`run/create-mods`: Create 6, Create Aeronautics bundled and Sable of ATM10AA; `CreateGameTests` move tanks on a bearing and a
  Sable sub-level; the travelling tanks are `tank/TankMoves`, `compat/create/`), `-Pquests` (`run/quest-mods`: FTB Quests +
  libraries; the chapter of `modpack/` is copied into the run, `QuestGameTests`), `-Pkubejs` (`run/kubejs-mods`: KubeJS, Rhino;
  the example script is copied into the run), `-Pmaps` (`run/map-mods`: JourneyMap, Xaero's Minimap + World Map, FTB Chunks + FTB Library/Teams/Architectury, client
  only; alarm waypoints), `-Pperf` (`run/perf-mods`, M53: ImmediatelyFast, Entity Culling, ModernFix, FerriteCore, Distant
  Horizons, More Culling, LambDynamicLights, Not Enough Animations, EMF/ETF, Polytone, Fusion; client only; the render matrix), `-Pfacades`
  (`run/facade-mods`: Cable Facades; its block tag `cable_facades:supports_facade` is in our data, `PipeCoverGameTests`; Mekanism
  Covers lies in `run/power-mods`), `-Ppipes` (`run/pipe-mods`, M61: Modern Dynamics, NeoForge only; part of `-Pintegration`;
  `runClient -Ppipes -Psmoketestm61` puts its fluid pipes next to our blocks and rejoins the world: Modern Dynamics calls
  `sendBlockUpdated(pos, null, null, 0)` on the client, so client hooks must never read those states), `-Pfcb` (`run/fcb-mods`,
  M80.5: Fast Craft Book from CurseForge, client only, both loaders; its book takes a viewer category only with a transfer
  handler: `runClient -Pfcb -Psmoketestm805` (Fabric: `runFabricClient -Pfcb -Poverlays|-Prei|-Pemi -Psmoketestm805`) presses
  the + of JEI / REI / EMI and clicks the book at the food maker and crucible; the transfer itself is `compat/RecipeTransfer`). M84.2: `-Prei` (`run/rei-mods`: REI, Architectury,
  Cloth Config) and `-Pemi` (`run/emi-mods`) for `runClient` put REI / EMI on NeoForge too (EMI exists only for 1.21.1); `-Psmoketestm842
  -Pm842parts=viewers` checks the canister page of every loaded viewer (`RecipeViewerCanisterChecks`). The public
  events for scripts are in `api/event` (posted by `api/ApiEvents`). Leave runtime mods out
  with `-PnoJade`, `-PnoJei`, `-PnoCompat` (GuideME is embedded, always there); add `-Ptop`, `-Pwthit`. `-Pbackground` makes a plain
  `runClient` a background window.
- **Optional integration suite** (M42, never part of `build`/`check` or the normal `runGameTestServer`): `gradlew
  integrationTests --no-configuration-cache` (or any run task with `-Pintegration`) switches on every group above that we
  integrate (power, aquatic, biomes, storage, create, quests, kubejs, facades; maps for `runClient`) plus `run/integration-mods`
  (Integrated Dynamics + Tunnels, Cyclops Core, Common Capabilities, XNet, McJtyLib, RFTools Base, LaserIO, Modular Routers,
  Industrial Foregoing, Athena and Farmer's Delight for EnderIO's models and Ice and Fire's recipes, of ATM10AA). The GameTest server then runs in `run/gametest-integration`: the whole normal suite plus
  the integration-only tests of `gametest/integration` (registered by `IntegrationSuite` only with `bettacraft.integration`;
  they fail when a mod of the group is missing, `IntegrationGroupTests` also checks every foreign id of our data). About 5-6
  minutes for over 1200 tests. `gradlew zooTests` (below) takes about 7 minutes. `-Pgametests=<prefix>[,...]` runs only the tests whose method name or batch starts with a prefix
  (e.g. `-Pgametests=bettacraft_integration`), also for the normal suite. The client side: `runClient -Pintegration
  -Psmoketestm42` (JEI, GuideME), `-Psmoketestm8` (overlays; with `-Ptop -PnoJade` / `-Pwthit -PnoJade`), `-Psmoketestm32d`
  (JourneyMap). CI: the manual workflow `integration.yml` (suite `all` / `integration` / `zoo` / `fabric`) runs `integrationTests`,
  `zooTests` and `runFabricGameTest -Pfabricintegration -Pquests` with every mod of `gradle/dev-mods.json` (only logs are uploaded).
- **Optional zoo suite** (M42 part b, the other half of the optional suite, never in `build` or the normal suite): `gradlew
  zooTests --no-configuration-cache` (or any run task with `-Pzoo`) puts `run/zoo-mods` (mods of ATM10AA with animals or
  water plants that we do NOT integrate: Aether, Ars Nouveau + Elemental, Productive Bees, Occultism, Thaumaturge, EvilCraft,
  Actually Additions, Mahou Tsukai, Psychadelic Chemistry, Fungi Delight, Oritech Things, Garnished + libraries; not
  `run/integration-mods`) on the run with the groups aquatic, biomes and create, GameTest dir `run/gametest-zoo`. The zoo
  tests (`gametest/zoo`, registered by `ZooSuite` only with `bettacraft.zoo`) survey every foreign mob and water plant without
  a profile and write what they do in our tanks, terraria and paludaria to `run/gametest-zoo/zoo/*.tsv`; they fail only on
  bugs of ours (exceptions in our code, an animal lost or doubled when taken out, put back, packed or released, refused animals
  left in the tank, a breakable inhabited tank, a plant lost when the tank breaks). Client: `runClient -Pzoo -Psmoketestm42b`
  (the miniature with those animals and plants; the Aether stays out of the dev client, its Accessories mixin crashes there).
- **Breeding runs** (M42 part c, in the normal suite): `GenerationsGameTests` breed bettas, guppies, Neocaridina (by grade),
  ramshorns, axolotls, dart frogs, sliders (TSD), leopard gecko morphs, bamboo sharks, stingrays, tropical fish by a test
  profile, Fintastic guppies and Aquaculture box turtles over two to four generations; the chosen young go by the menu's
  take-out (bucket, bag, net, tub, box) into new tanks (`breeder`, `takeOut`, `putIn`, `move` are public for other
  packages). Config only in their own batches through `withConfig` (also turns `breeding.mutations` off; guppies still
  mutate at 0.4 %). The care uses the level's random and the inhabitants' order, so their numbers differ from run to run:
  the assertions are statistical with wide margins. `-Pgametests=generations`; the koi of Critters and Companions run in the
  integration suite (`IntegrationBreedingTests`, batch `bettacraft_integration_breeding`).
- Other M42 test switches: `runMultiplayerTest -Pmplag` (dev `DevNetLag`: 40-250 ms both ways, every second interior
  delta lost), `bash tools/upgrade/chain.sh` (a reference world saved by an intermediate version, then `smoketestUpgrade
  -PupgradeWorld="Bettacraft Kette 1.13.1-1.31.0"`; M59: built by itself from `tools/upgrade/references.json` when missing).
  Every GameTest run deletes its old world first (it used to grow by every run and filled the disk) and after a pass.
- CI (`build.yml`): build, changelog section, `runData` must not change `common/src/generated`, GameTests, server smoke; the
  manual *full* run adds smokes without optional mods / with TOP + WTHIT and GameTests with `-Ppower`. `release.yml`
  on a `v<mod_version>+<loader>-<mc>` tag (see Ports): full tests of that loader, the jar attached to the one GitHub release `v<mod_version>` (M78, `tools/ci/github_release.sh`), Modrinth upload (`tools/ci/modrinth.py`; the NeoForge tag of `master` also syncs the Modrinth page: body, gallery, icon, fields, AI disclosure) and CurseForge upload; a manual run prints the Modrinth payloads. The local release checklist is
  `RELEASING.md` (not committed).
- **Release jobs** (M80.2, as Fast Craft Book M29): `tag` (tag parsing and the branch check, `fetch-depth: 0`) -> `checks`
  (`build.yml`, full) -> `build` (the only Gradle job of the release: `contents: read`, no secret; jar, `.sha256`, release notes
  and modpack zip as the artifact `release-files/`, the descriptions as a second artifact) -> `github` (only on a tag; the only job
  with `contents: write`, no Gradle: downloads the artifact, `sha256sum -c`, `github_release.sh`) -> `modrinth` (token in the env
  of its python steps; also the dry run of a manual start) and `curseforge` (token only in the `with:` of mc-publish; whether the
  secrets are set comes as a flag from the tag job); both check the checksum first and run no Gradle. Never give a token to a
  job that runs Gradle. Third-party actions (`Kir-Antipov/mc-publish`, `gradle/actions/setup-gradle`) are pinned to a commit SHA
  with the version in a comment and are updated by hand (`gh api repos/<owner>/<repo>/commits/<tag> --jq .sha`, for an
  annotated tag the commit); GitHub's own `actions/*` stay on their major tags. The jars of `build/libs`: NeoForge `jar` and
  Fabric `remapJar` delete the other versions of their own loader's jar first. Python scripts of `tools/ci` and `tools/devmods`
  run with `-I` (the PIL tools of `tools/assetgen`, `tools/tour`, `tools/overlays` keep plain `py`: PIL is in the user site).

## Ports (M52)

Since 1.42.0 the mod is multiloader: `common/` (all game code, vanilla only), `neoforge/` and `fabric/` (thin glue).
Build: ModDevGradle (common in NeoForm mode, neoforge) + Fabric Loom (fabric), the layout of the MultiLoader-Template
(no Architectury, no runtime API mod). Both jars land in `build/libs/` (`bettacraft-neoforge-<mc>-<v>.jar`,
`bettacraft-fabric-<mc>-<v>.jar`), one CurseForge and one Modrinth project, one file per loader and version.

| Branch | MC | Loaders | Java | Maintenance |
|---|---|---|---|---|
| `master` | 1.21.1 | NeoForge + Fabric | 21 | full (main target ATM10) |
| `1.21.11` (M52b) | 1.21.11 | NeoForge + Fabric | 21 | full |
| `26.1.2` (M52c) | 26.1.2 (Fabric: 26.1-26.1.2) | NeoForge + Fabric | 25 | full |
| `26.2` (M52d) | 26.2 | NeoForge + Fabric | 25 | full |
| `26.3` (M52e) | 26.3 (newest) | NeoForge + Fabric | 25 | full |

Fabric on 1.21.1 (this branch). Gradle 9.9.1 with the daemon on JDK 25 (`gradle/gradle-daemon-jvm.properties`, needed by
Fabric Loom 1.19.4; the game still targets Java 21):
```
./gradlew :fabric:build                                    # Fabric jar (GuideME-Fabric embedded, verifyFabricJar)
./gradlew runFabricGameTest --no-configuration-cache       # Fabric GameTests (shared classes; -Pgametests=<prefix>; with mod groups below)
./gradlew runFabricServer -Psmoketest --no-configuration-cache
./gradlew runFabricClient -Psmoketestfabric --no-configuration-cache   # background client: M11 + M13 scenes, run-fabric/screenshots
./gradlew runFabricClient -Psmoketestm85 -Pm85parts=guide --no-configuration-cache   # M85: every handbook page compiled (title screen + world, en+de); a page error fails (also runClient)
./gradlew runClient -Pstorage -PguidemeRuntime=21.1.15 -Psmoketestm85 -Pm85parts=guide --no-configuration-cache   # M85 (F12): the same on ATM10's GuideME 21.1.15 with AE2 (-PguidemeRuntime=<v>: that GuideME in the dev runs; a GuideME in a pack's mods folder wins over the embedded one, also an older one)
./gradlew prodFabricServer -Psmoketest / prodFabricClient -Psmoketestfabric   # production (intermediary) runs with official jars
./gradlew prodFabricClient -Pforeground                  # the production client as a normal window (not in the background), to play it with the mouse
./gradlew fabricMultiplayerTest --no-configuration-cache   # Fabric server + two background clients (Dev1, Dev2)
./gradlew fabricSaveLoadTest --no-configuration-cache      # showcase world built on Fabric, reloaded twice, nothing lost
./gradlew runFabricGameTest -Pfabric_loader_version=<min> -Pfabric_api_version=<min> -PexactFabricVersions --no-configuration-cache   # the declared minimums exactly (fabric.mod.json, README; M80.2: also Forge Config API Port at forgeconfigapiport_min)
```
- Fabric dev mod groups (official Fabric jars downloaded by `gradle/dev-mods.json` into `run-fabric/<group>`, not in git; only for a requested group, so a call without a group flag (every CI build) resolves none, M80.2; nested libraries are extracted for the
  dev runtime): `-Pmaps` (`map-mods`), `-Pshaders` (`shader-mods`: Sodium, Iris, Sodium Extra; Complementary in
  `run-fabric/shaderpacks`), `-Pperf` (`perf-mods`), `-Pvulkanmod` (`vulkan-mods`: VulkanMod where it exists), `-Poverlays` (Jade, JEI + Mezz Config, WTHIT + Bad Packets, The One Probe), `-Prei` (REI, Architectury,
  Cloth Config), `-Pemi`, `-Pfabricintegration` (Refined Storage, JourneyMap + Common Networking, Better Fish Tanks + MINT
  Lib, Naturalist, Fish of Thieves + YACL, Critters and Companions + GeckoLib, Architectury, MidnightLib, Cloth Config),
  `-Pquests` (FTB Quests, Library, Teams from FTB's maven; the chapter of `modpack/` is copied into the run).
- Fabric differences: config by Forge Config API Port (same TOML files and keys), Mod Menu for the screen; transfer API
  items/fluids (81 droplets = 1 mB) and Team Reborn Energy instead of capabilities; the handbook is the same GuideME guide
  (M85: GuideME-Fabric embedded; the NeoForge-only page `equipment/drive_adapter.md` is left out of the Fabric jar and the links
  to it become text, `processResources`); recipe
  conditions and NeoForge ingredient types of our data are converted at build time (`fabricData`), biome / loot
  modifiers come from code (`fabric/FabricWorld`); NeoForge events by Fabric callbacks and mixins (`fabric/mixin`).
  Jade/JEI/WTHIT/TOP/REI/EMI plugins are shared (`neoforge/compat/{jade,jei,wthit,top,rei,emi}` compiled into both jars; M84.2: REI and
  EMI find them on NeoForge through the annotated subclasses in `neoforge/compat`, on Fabric through the entry points). Integrations that exist only on NeoForge (Create, AE2, KubeJS, Aquaculture,
  Fintastic, Cable Facades) stay NeoForge-only. Blocks whose behaviour depends on the block entity (stone cabinets,
  covered pipes) implement `platform/PositionalBlock`; Fabric has no light by position (a glowing pipe cover does not
  emit light there).
- The Fabric dev source set compiles the NeoForge dev files that need nothing else of NeoForge (GameTests, a few smoke
  scenes); a NeoForge dev file using NeoForge APIs is left out automatically, `fabricDevSkip` in `fabric/build.gradle`
  lists the ones that fail otherwise; the GameTest classes left out must match `fabric/dev-excluded-gametests.txt` (M76,
  `fabricGameTestList` fails otherwise). Prefer `Platform` / `GameTestCompat` in new GameTests so they run on both.

**Rule for every milestone from M53 on:**
- New code goes to `common/` (loader-free); only what a loader really needs goes to `neoforge/` / `fabric/`, behind
  `platform/`. A new NeoForge-only API use needs its Fabric counterpart in the same milestone (or a documented gap).
- Work on `master` first (1.21.1, both loaders). Green means: the NeoForge suites as before **and** `:fabric:build`,
  `runFabricGameTest`, `runFabricServer -Psmoketest` (client smoke when rendering changed).
- Then, in the same milestone, forward to all four port branches (`1.21.11`, `26.1.2`, `26.2`, `26.3`) by cherry-pick:
  every branch is fully maintained and gets every feature and every fix. MC-free parts apply cleanly, GUI / rendering by
  hand. Each port branch builds, tests and releases on its own (its own reference world for `smoketestUpgrade`, its own
  CHANGELOG section).
- **A milestone is done only when all 10 combinations (5 Minecraft versions x NeoForge + Fabric) are green** (the
  checks above, on every branch). Something that cannot exist on a version or loader (the foreign mod has no build
  there; checked on Modrinth, CurseForge and the mod's maven) is a documented gap (CHANGELOG, `VersionGaps`).
- Every foreign mod added for testing (a new integration, mod group or single test jar, on any branch and loader) goes
  into the reproducible test suite in the same milestone: pinned with its official source and hashes in the branch's
  `gradle/dev-mods.json` (`py -I tools/devmods/update_manifest.py`), so a fresh clone runs the test without manual work;
  `DevModsManifestTest` checks it. Each port branch has its own manifest (`gradle/dev-mods.gradle` is the same everywhere).
- Push, tag and release of any branch only with the user's OK.
- **Release tags** (M52): `v<mod_version>+<loader>-<mc>`, e.g. `v1.42.0-beta.1+neoforge-1.21.1`,
  `v1.42.0-beta.1+fabric-26.1.2`; one tag per loader, on the branch of that Minecraft version. `release.yml` (parsing in
  `tools/ci/release_tag.sh`) fails at once when the mod version is not `mod_version` or the Minecraft version is not
  `minecraft_version` of the tagged commit or (M76) the commit is not on `origin/<release branch>` (master or the branch
  of that Minecraft version), runs the full tests of that loader (`build.yml` input `loader`), builds only
  that loader's jar and uploads that one file to Modrinth and CurseForge (loader, Minecraft versions incl. widened ranges such as Fabric
  26.1-26.1.2, that loader's dependency slugs, on Modrinth mapped to ids by `tools/ci/modrinth-projects.txt`). A manual run
  (choose the loader) is a dry run. M76: versions have no `-beta` suffix any more (next 1.65.0); the uploads are jobs of their
  own (a failed one is re-run alone); at most three tags per `git push` (`tools/ci/push_tags.sh` pushes two at a time).
  M78: one GitHub release per version, tag `v<mod_version>` on master's release commit (made and pushed first by
  `push_tags.sh`, it starts no workflow); each of the ten runs attaches its jar, the NeoForge tag of `master` sets the notes,
  "latest" and the modpack zip, its text is master's notes plus the entries only the ports' CHANGELOG sections have
  (`tools/ci/release_body.py`, tests `test_release_body.py`). The update check (`update/UpdateCheck`) reads both release forms.
  M80.2: the branch check needs the tagged commit pushed on its release branch first (the tag job fetches the whole history
  and compares with `origin/<branch>`); a missing property of `gradle.properties` ends `release_tag.sh` / `branch.sh` with
  their error message, not silently. The job split and the pinned actions: see "Release jobs" above.

## Working rules

- **Commits:** English messages, logical steps, add paths explicitly (never `git add -A` at the root).
  **No AI attribution** in commits or PRs: no `Co-Authored-By`, no "Generated with" lines.
- **Never commit planning docs** (local only): `RELEASING.md` and the folder `meilensteine/`;
  also nothing under `run/` or `builds/`.
- **Milestones:** read `meilensteine/AGENT-RULES.md` first (local). Open questions go into `meilensteine/mXX-offen.md`;
  if they are unanswered, stop and ask. Branch from `master`, fast-forward `master` only when everything is green;
  push, tag or publish only with the user's OK. Finish with CHANGELOG, README, handbook. **No version bump in a milestone:**
  its changes go into the `## [Unreleased]` section at the top of CHANGELOG.md (`releaseNotes` skips it); only when the user
  asks for a release is `mod_version` bumped and `[Unreleased]` renamed to `## [<version>] - <date>`.
- Every new feature gets a switch in the feature tree: a `Feature` constant (a new group `<group>.enabled` or a child of an
  existing group, never one switch per milestone), en label/tooltip in the enum, de in `de_de.json`; code asks
  `Features.enabled(Feature.X)`, new items/recipes/sources get their feature in `FeatureContent` (recipes then get their
  condition in `runData`), and the switch gets a GameTest that turns it off.
- **Handbook stays current:** every new or changed player-facing thing (species, device, block, mechanic, config option,
  menu) is in the handbook in English and German together: navigation, a page per species / device with `item_ids` for
  every new item, an Obtaining section, images from the smoke screenshots; then `gradlew updateGuide` for the generated
  sections (`GuidePagesTest` must stay green).
- **Quests stay current:** every new player-facing feature (species group, device, system) gets or extends a quest in the
  FTB Quests chapter: `tools/modpack/ftbquests_chapter.py` (advancement or item task, dependency, position), texts
  `quest.bettacraft.<quest>.title/.desc` en (datagen) + de, then `py tools/modpack/ftbquests_chapter.py`; `QuestChapterTest`
  and the `-Pquests` GameTests stay green.
- GameTests are deterministic (fixed seeds, config-changing tests in their own batch, config restored on failure: M76
  `TestGuards.atEnd(h, restore)` runs however the test ends). A test that needs a foreign mod starts with
  `if (!TestGuards.needs(h, "<modid>")) return;` (skipped and counted without the mod, failed when the run asked for its dev
  group). Every feature switch has a GameTest that turns it off or an entry with its reason in `FeatureOffTestTableTest`.
- **Minecraft clients only in background mode** (`-Psmoketest*` flags or `-Pbackground`: unfocused window on the
  secondary monitor) – the user may be working on the PC. Servers / GameTest servers have no window and are fine.
- **Never kill java / gradle processes you did not start** (other agents or the user may be running the game). Do not
  rebuild while a dev client you started is still running.
- **No third-party assets or code** (other mods are ARR): textures, models and sounds are procedural from
  `tools/assetgen`; foreign mod jars are only read or loaded in the dev runtime and never committed.
- Things that cannot be tested automatically go into `docs/manual-testing.md` (local, not in git);
  ideas that are not planned yet go into `docs/ideas.md` (keep the entry numbers, remove an entry when it ships).

## Local planning files (not in git, may be missing)

`meilensteine/` (`AGENT-RULES.md`, one report per milestone, `README.md` overview), `RELEASING.md` and `docs/manual-testing.md`.
The test modpack is a local PolyMC/Prism instance of ATM10 (read only, never move or edit it); its mods are no longer copied:
the dev mod groups come from `gradle/dev-mods.json` (M59).
