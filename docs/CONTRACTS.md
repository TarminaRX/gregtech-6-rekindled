# Contracts: power, reactors, electric tools and building blocks

Six agents work at the same time, each in its own worktree. This file says who owns what. It is deleted after the last merge. Read `docs/ARCHITECTURE.md` first, and the parts of `docs/PARITY.md` about your area.

## Rules for everybody

1. **Only touch files you own**, and create new ones. If you need a change elsewhere, describe it under "Requests" and put a tested patch into your scratchpad with its full path.
2. **Hook files may get single added lines from anyone:** `GregTech`, `OldItems.machines()` and `findOwn()`, `GeneratedPacks`, `GregTechClient`, `gregtech.mixins.json`, the lists of recipe sources and `LISTED_RECIPES`, processResources in `build.gradle`. Add lines next to related ones, not at the very end, and do not reorder. Prefer an `@EventBusSubscriber` or a registration class of your own over touching them. Put the work itself into a class of your own.
3. **Nobody edits** `docs/`, `README.md`, `reference/`, or an existing test. If you need data that is not in `reference/`, extend the exporter with a class of its own that writes a new file, and say so. Counts in tests grow by themselves: use `Growth` in yours too. An existing test that fails is a bug, yours or the test's: say which.
4. **The original is the truth.** Read it in the main checkout, `/Users/renz/Documents/Personal Projects/gregtech-port/old_ver/upstream`, which is not in your worktree. Never write there. Numbers of blocks come from `reference/machines.json` through `MachineDefinitions`. Port loops as rules, compare in both directions. Behaviour is 1:1: slots, sizes, speeds, sides, tools that work on a block, comparator values, messages. What the original does with vanilla items that are newer than 1.7.10, decide in its spirit.
5. **Never fake an item to make a number go up.** Look items up by their old number with `OldItems.find` at generation time and leave a recipe out if one is missing. It appears after the merge.
6. **Crafting recipes of your blocks are yours**, in a new `resource/<Area>Crafting`, compared with `reference/crafting.json.gz`. So are names, models, textures (import them with the tools in `tools/asset-importer`), loot, tags, tooltips and creative tabs.
7. **Mind the memory.** There are hundreds of blocks per kind: share models and tint them, as `StorageBlockRendering` does, and use one block entity type per kind.
8. **Never lose or double items.** Every inventory keeps its contents through saving, breaking and explosions the way the original does, and every mover simulates before it moves. Test exactly that. The same goes for energy: nothing may come from nowhere.
9. **Run only your own tests, and those of classes you changed. Not the full suite.** The integrator does. Small classes also run on the Mac with `./gradlew test --tests`, one build at a time. Otherwise use the build box: `"/Users/renz/Documents/Personal Projects/gregtech-port/local/remote.sh" test --tests '*X'`. Compile on the Mac with `./gradlew compileTestJava`. No client, no server, no `eula.txt`, no ssh, nothing about the box in a commit.
10. **A picture that no test checks is broken.** `AllModelsTest` loads every generated model, state and texture: run it. Item models, tints and screens need a look at existing ones that work, since nobody can start a client but the integrator. Name in your report what most needs a look.
11. Searching items and recipes is hot code. `RecipePerformanceTest` and `MixerPerformanceTest` must stay green if you add recipe sources.
12. Be fast: no polishing beyond the goal, short report. Commit early and often on your branch, do not merge, rebase or push.

## Who owns what

Numbers are those of `gt.multitileentity` in the original.

| | Area | Files |
|---|---|---|
| A | Everything that burns: burning boxes for liquids (1402 and up, 22), gas (1602 and up, 22) and fluidized beds (9000 and up, 26), heat exchangers (9103 and up, 8), diesel engines (9145 and up, 8), automatic igniters (15010, 6) and hammers (15001, 4). Their fuels | `machine/burningbox/`, `machine/fuel/`, `machine/autotool/`, `GTBurners`, `GTFuels`; also the fuel classes in `recipe/` |
| B | Nuclear reactors: both cores, all rods (empty, fuel, depleted, breeder, product, absorber, reflector, moderator), coolants, meltdown, radiation, the geiger counter as an item and as sensor 31020, recipes for making and recycling rods | `machine/reactor/`, `GTReactors` |
| C | The rest of electricity: flux machines (heater, engine, motor, magnet, laser, dynamo, cooler, 5 each, with NeoForge's energy as flux), laser absorbers (10151, 5), long distance transformers (10064, 5) with their wire blocks, crystal chargers (10130 and 10140, 20), power cells (14700, 2), aneutronic fusion cells (14600, 2), ZPM with both dechargers | `machine/electric/`, `machine/flux/`, `energy/`, `GTElectric`, `GTFluxMachines`, `GTPowerItems`, `ElectricData`, `ElectricAssets`; also `LaserWireBlock.givesLight` |
| D | Electric tools: drills, chainsaws, buzzsaw, jackhammers, mining drills, wrenches, monkey wrenches, screwdriver, trimmer, mixer in all voltages, with their power units, heads, batteries inside, charging, looks and crafting | `tool/` with a new package `tool/electric/`, `GTTools`, `ToolData`, `ToolAssets`, `GTElectricTools` |
| E | Blocks of rock: all 16 shapes of the 15 rocks and of both prismarines, their slabs, moss that grows and burns, chiselling, the modules that generate stone, basalt and blackstone, and every recipe that waits for them: hammer, buzzsaw, laser, shredder, pressure washer, mortar, generifier, gears of stone and so on | `block/Rock*`, `GTRocks`, `RockAssets`, `RockData`, `GTSlabs`, `resource/Stone*` |
| F | Made building blocks: concrete and reinforced concrete, asphalt, construction foam (fresh and hard, with its spray can and owner's variant), clear and glowing glass, their slabs, stairs or whatever shapes the original has, panels of concrete, asphalt and foam (48) with their covers, scaffolds (8400, 60), ropes (32011, 6), paths and railway blocks, and every recipe that waits for them | `block/building/`, `GTBuildingBlocks`, `GTScaffolds`, `resource/Building*` |

## Names that others rely on

- Heat, rotation, electricity and light go through `GTCapabilities` and `EnergyType`. Whatever B heats up, A's and C's machines see only that way.
- Tools act through `GTItemAbilities` and the tags `gregtech:tools/<name>`. D's electric tools carry the tags of their hand tools, so that crafting and blocks need no change.
- Electric items are charged through `EnergyItem`. D reads batteries only through it, C must not change its methods.
- Rock shapes: `RockShape` gets the missing 13, with paths such as `bricks/<rock>`, `tiles/<rock>`, and the two enum values that exist stay. Slabs are `<shape>_slab/<rock>`. F uses rocks only through `OldItems`.
- Paths: `burning_box/liquid|gas|fluidized_bed/<material>` and `..._dense/...`, `heat_exchanger/<material>`, `diesel_engine/<material>`, `reactor/core_1x1`, `reactor/rod/<kind>/<material>`, `flux_<kind>/<material>`, `concrete/<colour>`, `reinforced_concrete/<colour>`, `asphalt/<colour>`, `construction_foam/<colour>`, `glass/<colour>`, `glowing_glass/<colour>`, `scaffold/<material>`, `rope/<material>`. If the original has two of a name, append what tells them apart.
- Paint on machines is not part of this round, and neither are guns, pocket tools, sensors other than the geiger counter, and food.
