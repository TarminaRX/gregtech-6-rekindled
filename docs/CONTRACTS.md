# Contracts: food, plants, bees and everything small

Nine agents work at the same time, each in its own worktree. This file says who owns what. It is deleted after the last merge. Read `docs/ARCHITECTURE.md` first, and the parts of `docs/PARITY.md` about your area.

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
10. **A picture that no test checks is broken.** `AllModelsTest` loads every generated model, state and texture: run it. Item models, tints and screens need a look at existing ones that work, since nobody can start a client but the integrator. Name in your report what most needs a look. Data attached to a block entity must be announced again at the end of the tick, see "Things attached to a block" in ARCHITECTURE.md.
11. Searching items and recipes is hot code. `RecipePerformanceTest` and `MixerPerformanceTest` must stay green if you add recipe sources.
12. **Vanilla recipes and loot** are replaced only where the original does it, as files in `data/minecraft`. Run the tests for that with `-Pwith_optional_mods=false` as well.
13. **Never end your turn while you wait for a test run.** Run tests in the foreground, in parts of less than ten minutes. Whoever stops to wait is not woken up again.
14. Be fast: no polishing beyond the goal, short report. Commit early and often on your branch, do not merge, rebase or push.

## Who owns what

Numbers are those of `gt.multitileentity` in the original if nothing else is said.

| | Area | Files |
|---|---|---|
| A | Food: what eating does (alcohol, caffeine, sugar, fat, thirst, radiation; the settings as they are by default), all of `gt.multiitem.food` and `gt.multiitem.cans`, sandwiches, feeding animals, Radaway, food molds, `Loader_Recipes_Food`, and the machine recipes that wait for food | `food/`, `GTFood`, `resource/Food*` |
| B | Drinks and small containers: all of `gt.multiitem.bottles`, what drinking a fluid does, drinking from anything that holds one, wooden and other buckets (randomtools 2000 to 2815), jug, cup, thermos cans, gas cylinders with gauge (32055), nozzles and cap nozzles (32058, 32079 and so on), dynamite and boomsticks (32104, 32713), `Loader_Recipes_Potions` | `drink/`, `machine/tank/small/`, `block/explosive/`, `GTDrinks`, `GTBottles`, `GTSmallTanks`, `GTExplosives`, `fluid/FluidContainers` and `FixedContainer` |
| C | Plants: bushes with berries and their generator, bales of grass and crops with drying and rotting, plant pot, plant remains, balls of clay and dough as far as nobody has them, `Loader_Recipes_Crops`, recipes for leaves, flowers and saplings that wait for remains | `block/plant/`, `GTPlants`, `GTBales`, `worldgen/surface/Bush*`, `resource/Plant*` |
| D | Hand-worked blocks: juicer, mixing bowl and its table, grindstone, sifting table, dust funnel, four bathing pots, mold for coins | `machine/handwork/`, `GTHandwork` |
| E | Bees: bumblebees with their genes, both bumbliaries, hives and their generator, combs, the queen's recipes, bumblelyzer recipes, stings, scoop use, everything that waits for bees | `bee/`, `GTBees`, `worldgen/surface/Hive*`, `BumblelyzerRecipes` |
| F | Sensors: all 23 missing ones (31000 to 31023), switches for USB sticks and hard disks, advanced button, the scanners and sensor kits among the small items | `machine/sensor/`, `GTSensors`, `SensorProcess`, `SensorSettings`, `GeigerSensorBlock*` |
| G | All tools that are missing: spade, club, scoop, double axe, plow, sense, butchery knife, universal spade, gem and construction pickaxe, small bending cylinder, flint and tinder, builder wand, pocket tools; lighters, extinguisher, watering, remote and other small things of randomtools with a use that no other row names | `tool/`, `GTTools`, `ToolData`, `ToolAssets`, `GTGadgets`, `item/gadget/` |
| H | Paint: spray cans in 16 colours and the remover, painting machines, pipes, wires, tanks, blocks and grass, how paint looks, mixes, stays on items and in crafting and baths, what it does to connections of pipes and wires | `paint/`, `GTPaint`, and the tints in `client/*Rendering` where paint needs them |
| I | Leftovers: hazmat suits of all kinds with what they protect from, wired to the places that hurt (heat, frost, gas, shock); spikes (5 blocks of 6) and bars (6); ores in mud and in prismarine; coins, certificate, Greg o'Lantern, loot of placed ingots, plates and scrap (32084 to 32103, 32700), mini portals for nether and end, magic field absorber if it works without other mods | `suit/`, `block/misc/`, `GTSuits`, `GTMiscBlocks`, `OreBlockTypes`, `HeatDamage`, `ChemicalDamage`, and the suit in `GTReactors` |

## Names that others rely on

- **`gregtech.food.FoodStat` and `Eating.swallow` exist already.** A fills in the rest of `Eating` and keeps both signatures. B and D call them. A item that is eaten uses them, whoever owns it.
- **`gregtech.suit.Protection` exists already** and works by tags. I fills the tags. E asks `INSECTS`, B asks `GAS` and `HEAT`.
- Radiation in the body stays in `GTReactors.RADIATION_DOSE`. A changes it only through `Radiation`.
- Tools act through `GTItemAbilities` and the tags `gregtech:tools/<name>`. E asks `gregtech:tools/scoop`, C `sense` and `plow`, D `rolling_pin` and `knife`: G makes them, everybody else asks the tag and tests with a stand-in.
- D's juicer and bowl read `gt.recipe.juicer` and the mixer's recipes. Fluids are drunk from them through B's `drink/`, so D offers an ordinary fluid handler and nothing else.
- Dusts, bottles and foods are found by their old numbers with `OldItems.find`. Whoever registers an item makes it known there.
- Paths: `food/<name>`, `can/<name>`, `bottle/<name>` for new ones while those that exist keep their names, `bush`, `bale/<name>`, `bumblebee/<kind>/<stage>`, `comb/<name>`, `sensor/<name>`, `spray_can/paint/<colour>`, `<kind>_suit/<piece>`, `spikes/<material>`, `bars/<material>`.
- H must not add block states or block entities: paint is data attached to block entities, or another colour of a coloured block. What is not painted must cost nothing.
- Books, dungeons, guns with arrows and bullets, and armour with batteries are not part of this round.
