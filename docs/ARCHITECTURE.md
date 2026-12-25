# Architecture

## Folders

```text
reference/                 Data exported from the original mod. The source of truth; never edit by hand.
tools/
  reference-exporter/      Runs the original mod's code and writes reference/
  asset-importer/          Copies the original textures under modern names
src/main/java/gregtech/
  GregTech.java            Entry point; only connects the parts
  material/                Materials, forms and amounts. No Minecraft classes allowed.
  block/                   Block classes, and the types of ore with their numbers
  item/                    Item classes
  tool/                    Tools made of a head and a handle, their wear and their crafting; electric ones in `electric/`, guns in `gun/`, death messages and blocking in `fight/`, what they do to blocks in `use/`
  block/                   Blocks with behaviour, one package for each kind
  recipe/                  Machine recipes and the rules that produce them
    exported/              Recipes that are a plain list in the original, straight from the export
    viewer/                What a recipe viewer shows, without knowing any viewer
    pieces/                Joining and splitting nuggets, piles of dust and the like in a crafting grid
  machine/                 Machine blocks and what they do
    processing/            Energy, progress and overclocking. No Minecraft classes, so tests need no game
    basic/                 Machines that turn items into items, such as ovens
    burningbox/            Burning boxes for solid fuel
    melting/               Temperature, alloys and casting. No Minecraft classes either
    crucible/              Smelting crucibles, molds, basins, and the faucets and crossings between them
    tank/                  Drums and barrels, taps and funnels to use them with, measuring pots
    steam/                 Steam boilers and steam engines. Their two "Process" classes need no game
    rotation/              Steam turbines, axles, gearboxes, rotation engines, the crank. Three "Process" classes and AxleLoad need no game
    electric/              Dynamos, motors, heaters, transformers, batteries, battery boxes, solar panels. The "Process" classes and BatteryCell need no game
    fuel/, autotool/       Heat exchangers and diesel engines; automatic hammers and igniters
    reactor/               Nuclear reactors, their rods and radiation. `ReactorProcess` needs no game
    flux/                  Machines that trade with the energy of other mods
    handwork/, sensor/     Juicer, bowl, grindstone and the like; sensors with a display
    storage/               Chests, safes, drawers, lockers and crafting tables; mass storage and shelves
    hopper/, pipeline/     What moves items and fluids: hoppers, long distance pipelines, pumps
    extender/              Blocks that stand for another one: extenders, bridges and filters
  logistics/               The network of a logistics core: what it finds, plans and moves. `LogisticsPlan` needs no game
  food/, drink/            What eating and drinking does, and everything that can be swallowed
  bee/                     Bumblebees, their genes and hives. Genetics and the work of a hive need no game
  book/                    Texts of the original, and dictionaries written from the data of a material
  loot/                    Treasure in chests and what mobs drop, rolled as 1.7.10 did
  paint/, suit/            Paint on anything, and what protects whoever wears it
  projectile/              Arrows and bullets of materials, in flight and in bows
  tooltip/                 What the original says about anything made of a material
  config/                  The original's settings, and rules of the world that only exist to be switched
  cover/                   What hangs on the sides of machines and pipes
  worldgen/                Layers of rock, ores, veins and trees in new chunks
    bedrock/               Ores in the bedrock, with the trails that lead to them
    fluid/, ground/        Springs, the original's waters, clay, black sand and other ground
    surface/               Flowers, rocks, sticks, bushes and hives
    dungeon/               Dungeons, planned from the seed at once and built chunk by chunk in any order
  fluid/                   Fluids and which material they are a state of
  pipe/                    Blocks that connect to each other, fluid pipes and item pipes
    flow/                  How much flows where. No Minecraft classes either
  wire/                    Electric wires and cables
    flow/                  The way of current through a network, and what each wire carries. No Minecraft classes either
  energy/                  Heat, electricity and other power, and how blocks pass it on
  registry/                What gets registered with the game, and lookups for it
  resource/                Models, names and tags created in memory at startup
  integration/             Support for optional mods, one package for each
  mixin/                   Changes to classes of Minecraft itself. Only for what no event or interface allows
  client/                  Rendering; never loaded on a dedicated server
src/main/resources/        Textures and other files that ship unchanged
src/test/java/             Unit tests, in the same packages as the code they test
```

New systems get their own package next to these. Add a package when its first real class arrives, not before.

## Ideas behind it

**The original mod is the reference, not our reading of it.** The exporter runs the original code and records what it really produces. The port loads that data directly, so thousands of numbers cannot be mistyped, and tests can compare against it.

**Materials × forms.** A `Material` (bronze) in a `MaterialForm` (plate) is an item. The original calls forms "OreDict prefixes". `MaterialCatalog` knows which combinations exist, and `GTMaterialItems` registers one item for each.

**One item per combination.** The original packed all materials of a form into one item and told them apart by damage value. That no longer exists. Separate items also let tags, recipes and other mods work normally.

**One block per ore.** `OreBlockTypes` lists the grounds that ores exist in, one line each. `GTOreBlocks` registers a block for every material in each of them, normal, small and as rubble, and textures, drops and tags follow from that. None of these blocks has a block entity.

**Generated resources stay in memory.** Models, names and tags follow from the catalog, so `resource` creates them at startup instead of filling the repository with files. Any resource pack or data pack can override them.

**Shared models.** All metallic plates use the same model and differ only in tint. `MaterialItemRendering` makes the items share one baked copy.

**Recipes follow from rules.** Most of the original's 700,000 machine recipes are one rule applied to every material. A `RecipeSource` works out the recipe that is needed, and tests compare the results with the export.

**Machines come from the export.** `GTMachines` registers one block per tier listed in `machines.json`, and the block reads its own numbers from there. All tiers of a machine share a block entity type and models; only tint and numbers differ. A new basic machine needs one line in `GTMachines.BASIC_MACHINE_TYPES` with its `RecipeMap`, and its name in `import_machine_textures.py`. Slots, tanks, sides, screen, names and models follow from the export. `RecipeInput.kept` is for things like molds that a recipe needs but does not use up, and a `FluidRecipeSource` can ask for fluids.

**Rules first, then the export.** Look for the loop in the original's loaders before treating recipes as a list. `ExtruderRecipes`, `SmelterRecipes`, `SteamCrackerRecipes` and `BiomassRecipes` are such loops. What is left goes through `ExportedRecipes`: `ExportedRecipes.map("gt.recipe.distillery")` is a whole machine, and a filter leaves out what a rule covers. It skips and counts recipes with items that do not exist yet. `OldItems` knows what an old name and damage value have become, so a new item has to be added there once. `IndexedRecipes` files each recipe under its rarest ingredient, so that no search is long. The name of the file has to be in `build.gradle`.

**Clashing recipes.** In a mixer, the ingredients of one recipe can be part of another. `ClashingRecipes` chooses between the candidates of several `CandidateSource`s by the original's order, and the `RecipeMemory` of a machine makes it stay with its last recipe. Any machine with several slots or tanks should use it. 61,593 of the mixer's recipes are two rules, `FoamRecipes` and `ConcreteRecipes`, which saves 30 MB and two seconds at startup.

**Every recipe is compared both ways.** `RecipeComparison` looks up each exported recipe and then tries every item with every fluid to find what the original does not have.

**Time is energy, too.** Baths, coagulators, autoclaves and generifiers take `EnergyType.TIME`, which nothing gives: `MachineProcess.passTime` adds one unit per tick. `MaterialSwapRecipes` turns a material into another in every form, for polarizers, and `BathSwaps` does the same with a fluid.

**Large machines are data, a main block and parts.** `Structures` says what has to be where, checked against recordings of the original's own code. `Formation` looks after the parts, and each `MultiblockPartBlockEntity` passes on what its `PartRole` allows. A large machine with recipes is one line in `GTMultiblocks.LARGE_MACHINES`. For one without:

1. Extend `MultiblockMainBlock` and `MultiblockMainBlockEntity`. Forming, building by hand, the magnifying glass and tooltips are done. Write `work()`, which also runs while the machine is incomplete, so ask `formation().isFormed()`.
2. In your registry class: a list of blocks made with `GTMultiblocks.main(number, path, factory)`, a `BlockEntityType` in `GTMultiblocks.BLOCK_ENTITIES`, and the capabilities of the main block itself in `registerCapabilities`.
3. Override `partItems`, `partFluids` or `partEnergy` for what goes through parts, and `givesEnergy` so that wires and axles connect to `ENERGY_OUT` parts. Send energy from `formation().at(right, up, back)`.

- A side of a part counts as the same direction in the world on the main block.
- `MachineBlock` faces horizontally. For up and down, override `facingProperty()` and `getStateForPlacement`.
- Extra conditions go into `isRight`. A structure of variable height needs its own `structure` and `owns`.
- `machine/multiblock/process` has the arithmetic, checked against the original's own code. The class comments say which sides and parts take and give what.
- Test with `MultiblockSite`, which has room for 15 by 15 blocks. `FormationTest` covers every main block by itself.

**Covers hang on blocks from outside.** They are a data attachment, so no block entity knows about them, and `CoveredModel` paints them on. `CoverTicker` only knows blocks that have some. Changes reach clients at once, but a block placed with its covers has to announce them again at the end of the tick, when clients know the block.

**Counts in tests may only grow.** `Growth` fails if a recipe differs, gets lost or stops working, but not if new items make more of them work. The log line `GROWTH` has the new numbers.

**Crucibles hold materials, not items.** `CrucibleProcess` and `MoldProcess` do the arithmetic and know nothing about the world. The block entities feed them and carry out what they report through `Surroundings`, such as boiling metal or a meltdown. `ItemContents` says what an item becomes when it falls in.

**Metal is offered, not pushed.** A `MetalSource` (a crucible, or a crossing that leads to one) offers what is molten, and a `MetalTaker` says how much it takes. Molds ask their neighbours, and a faucet hands the offer to the first `MetalReceiver` below.

**Tools are declarations.** `ToolTypes` has the numbers, pictures and special effects of every kind of tool, and a block tag in `data/gregtech/tags/block/mineable` says what it mines. `GTTools` registers it; models, tags and the recipe for its head and handle follow. Only tools that do something of their own, such as felling trees, need a class.

**Blocks say what tools do to them.** `Turnable`, `Hammerable` and `ToolTarget` are for blocks that react to a wrench, a hammer or any other tool. `ToolTarget` also covers the thermometer and the magnifying glass: a block checks for `ToolTypes.THERMOMETER` and answers with `ToolTarget.tell`.

**Crafting recipes are rules as well.** `PartCrafting` lists patterns that hold for every material, with the original's letters: small ones are tools, which stay in the grid and wear. Tests craft everything the export contains.

**Nuggets, piles and blocks share one recipe.** `PieceRules` says that nine nuggets are an ingot, for every material, and `PieceRecipe` works out the result from what lies in the grid. As ordinary recipes these would be 48,000 files, more than twice as many as all others together. Two things need care. Where a single piece lies decides what it becomes, as in the original, but Minecraft hides that from recipes, so `CraftingInputMixin` remembers it. And the game tries recipes in no particular order, so `PieceRecipe` steps back when `OneKindRecipes` knows another one that fits. A recipe of vanilla that turns a single piece into others has to be replaced in `data/minecraft/recipe` if there is more than one rule for that piece. A recipe viewer cannot see any of this by itself, so `recipe/viewer/PieceCrafting` makes the examples for one item at a time.

**Machines that shape things have the same two speeds.** `FormingRules` collects the rules of rolling mills, lathes and the like, and `LeftoverDust` adds the dust of what they take off.

**Optional mods stay optional.** Only `integration/<mod>` may use another mod's classes, and `Integrations` loads that package only if the mod is there. The rest offers hooks, such as `RecipeSelector` for Polymorph and `RecipeSource.examples` for JEI. A new recipe source with several inputs has to override that if trying each item alone does not find its recipes. To see JEI in the game: `./gradlew runClient -Pwith_jei=true`. Run the tests with and without them: `./gradlew test -Pwith_optional_mods=false`. Tests run in several processes of up to 2 GB each; `-Ptest_processes=1` limits that.

**World generation is one feature per dimension.** `OreFeature` runs once in every new chunk, as the last step, and only changes that chunk. It reads all numbers from `worldgen.json` and takes its random numbers from the world seed like the original, so the same seed gives the same layers and veins. The exporter let the original's code fill some chunks in memory, and `OriginalSamplesTest` compares them block by block. `WorldgenResources` hooks the features into the biomes with biome modifiers.

**Energy comes in packets.** `EnergyReceiver` takes a packet size and a count, like the original. Forge Energy has no packet size, so it can only be an adapter at the edges.

**Rotation goes through a whole line at once.** An `AxleBlockEntity` that is turned walks along the line, asks what is at the other end, and then lets every piece check its load on the way back. How an axle turns is part of its block state, so clients need nothing else. To drive a machine, implement `EnergyReceiver` for `EnergyType.ROTATION`. Axles connect to it by themselves, because they ask `EnergyReceiver.takes`. A block that gives rotation has to say so with `RotationPort`.

**Current remembers its way.** In the original every packet walks through the whole network. `WireRoute` walks it once for each place where current comes in, and keeps the consumers in the order in which they were found, with the loss up to each. Sending then only asks consumers, and counts on the wires that lead to one that took something. Every wire knows the routes that lead past it, and throws them away when it or a neighbour changes. Wires have no ticker: `WireLoad` works out from the time of the game what has happened since. `WireRouteTest` compares all of this with the original's own code in random networks, and `WirePerformanceTest` measures it.

**One process, many converters.** `ConverterProcess` turns packets of one kind into another. `ConverterKind` says on which sides of an electric machine energy goes in and out, and the export says which kinds. A block that gives electricity has to say so with `ElectricPort`, so that wires connect to it. An item that holds energy is an `EnergyItem`.

**Connecting is separate from what flows.** `ConnectorBlock` opens and closes sides, keeps them in the block state and works out shapes. It knows nothing about fluids, so axles and wires extend it, and item pipes can. A cover will be asked in `ConnectorBlock.connect` and `disconnect`, and in `FluidPipeBlockEntity.letsThrough`.

**All fluid pipes tick together.** `FluidPipeTicker` runs them before the rest of the level and in two turns, like the squares of a chessboard, because the original does and the speed of a pipeline depends on it. `PipeFlow` has the arithmetic. Pipes remember their neighbours in capability caches and create no objects while fluid moves between them; `PipePerformanceTest` watches over that.

**Pipes, axles and gearboxes draw themselves.** `BoxModel` puts faces together at runtime. `PipeModel` uses it for the arms of a pipe or a wire, so the files only contain one model for each size and texture set.

**Fluids are looked up by their old names.** `GTFluids.get("ic2distilledwater")` returns a fluid, `GTFluids.is(fluid, "ACID")` asks for the original's groups, and `MaterialFluids` converts between fluids and materials. Tanks and pipes use NeoForge's fluid capability. `FluidContainers` fills and empties whatever a hand can hold, also milk and potions, which are not fluids in vanilla.

## Things attached to a block

Covers and construction foam are data attached to block entities. Clients hear of a new block only at the end of a tick, and ignore data for blocks they do not know yet. Whatever can be placed together with its block must be sent once more after that, as `CoverTicker.announceAgain` and `FoamedConnectors.announceAgain` do. No test sees this mistake, only somebody who looks.

## Something new in the world

Ores and layers draw their random numbers from one `Random`, one after the other, and 36 chunks of the original prove that they are right. Anything new must not draw from it, or everything after it moves. `SeededGenerator` gives each generator numbers of its own. A feature may only write to its own chunk and the eight around it.

## Names

| Original | Port |
|---|---|
| `OreDictMaterial`, `MT` | `Material`, `MaterialCatalog.material(name)` |
| `OreDictPrefix`, `OP` | `MaterialForm`, `MaterialCatalog.form(name)` |
| `OreDictMaterialStack` | `MaterialAmount` |
| `U`, `UT.Code.units` | `MaterialUnits.UNIT`, `MaterialUnits.convert` |
| `TextureSet` | texture folders `textures/item/material/<set>` and `textures/block/material/<set>` |
| `gt.meta.ore.normal.default`, `gt.meta.ore.broken.default` | `gregtech:ore/stone/<material>`, `gregtech:broken_ore/stone/<material>` |
| `gt.meta.plate` with damage 8610 | `gregtech:plate/bronze` |
| `gt.meta.ore.small.default` | `gregtech:small_ore/stone/<material>` |
| `gt.stone.basalt` with damage 0, 1 and 2 | `gregtech:stone/basalt`, `gregtech:cobblestone/basalt`, `gregtech:mossy_cobblestone/basalt` |
| `gt.multiitem.technological` with damage 10006 and 10206 | `gregtech:extruder_shape/ingot`, `gregtech:low_heat_extruder_shape/ingot` |
| `gt.integrated_circuit` with damage 3 | `gregtech:selector_tag/3` |
| `gt.block.rockores` | `gregtech:rock_ore/<material>` |
| `TileEntityBase09Connector`, `TileEntityBase10ConnectorRendered` | `ConnectorBlock` |
| `TileEntityBase10EnergyConverter`, `TE_Behavior_Energy_Converter` | `ConverterProcess` |
| `MultiTileEntityWireElectric` | `WireBlock`, `WireBlockEntity`, `WireRoute` and `WireLoad` |
| `TileEntityBase10EnergyBatBox`, `TileEntityBase08Battery` | `BatteryBoxProcess`, `BatteryCell` |
| `MultiTileEntityGearBox`, `MultiTileEntityAxle` | `GearboxProcess`, `AxleBlockEntity` and `AxleLoad` |
| `MultiTileEntityPipeFluid`, `FluidTankGT` | `FluidPipeBlock` and `FluidPipeBlockEntity`, `PipeTank` |
| `WorldgenObject`, `StoneLayer` | `OreGenerator`, `StoneLayerGenerator` |
| `MultiTileEntitySmeltery`, `MultiTileEntityMold` | `CrucibleBlock` and `CrucibleProcess`, `MoldBlock` and `MoldProcess` |
| `TileEntityBase08Barrel`, `FluidTankGT` | `BarrelBlock`, `LargeTank` |
| OreDictionary `plateBronze` | tag `c:plates/bronze` |
| `ANY.Steel`, `plateAnyIronSteel` | `MaterialGroup.STEEL`, tag `c:plates/any_iron_steel` |

Identifiers are the original names in snake_case. They are stored in worlds, so the rule in `ResourceNames` must not change.

## Code style

- Full words, no prefixes such as `aStack` or `mName`.
- Small classes with one job. Comments explain why, not what.
- Data that belongs together is a record, and immutable.
- Fail loudly at startup when data is wrong, rather than quietly later.
