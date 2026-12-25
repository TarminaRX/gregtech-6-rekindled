# Contracts: storage, logistics and the rest of the world

Eight agents work at the same time, each in its own worktree. This file says who owns what. It is deleted after the last merge. Read `docs/ARCHITECTURE.md` first, and the parts of `docs/PARITY.md` about your area.

## Rules for everybody

1. **Only touch files you own**, and create new ones. If you need a change elsewhere, describe it under "Requests" and put a tested patch into your scratchpad with its full path.
2. **Hook files may get single added lines from anyone:** `GregTech`, `OldItems.machines()` and `findOwn()`, `GeneratedPacks`, `GregTechClient`, `GTFeatures`, `WorldgenResources` (one call), `DimensionGenerator.create` (one case), the lists of recipe sources and `LISTED_RECIPES`, processResources in `build.gradle`. Add lines next to related ones, not at the very end, and do not reorder. Put the work itself into a class of your own.
3. **Nobody edits** `docs/`, `README.md`, `reference/`, or an existing test. If you need data that is not in `reference/`, extend the exporter with a class of its own that writes a new file, and say so. Counts in tests grow by themselves: use `Growth` in yours too. An existing test that fails is a bug, yours or the test's: say which.
4. **The original is the truth.** Read it in the main checkout, `/Users/renz/Documents/Personal Projects/gregtech-port/old_ver/upstream`, which is not in your worktree. Never write there. Numbers of blocks come from `reference/machines.json` through `MachineDefinitions`. Port loops as rules, compare in both directions. Behaviour is 1:1: slots, sizes, speeds, sides, tools that work on a block, comparator values, messages. What the original does with vanilla items that are newer than 1.7.10, decide in its spirit.
5. **Never fake an item to make a number go up.** Look items up by their old number with `OldItems.find` at generation time and leave a recipe out if one is missing. It appears after the merge.
6. **Crafting recipes of your blocks are yours**, in a new `resource/<Area>Crafting`, compared with `reference/crafting.json.gz`. So are names, models, textures (import them with the tools in `tools/asset-importer`), loot, tags, tooltips and creative tabs.
7. **Mind the memory.** There are hundreds of blocks per kind: share models and tint them, as `StorageBlockRendering` does, and use one block entity type per kind.
8. **Never lose or double items.** Every inventory keeps its contents through saving, breaking and explosions the way the original does, and every mover simulates before it moves. Test exactly that.
9. **Run only your own tests, and those of classes you changed. Not the full suite.** The integrator does. Use the build box: `"/Users/renz/Documents/Personal Projects/gregtech-port/local/remote.sh" test --tests '*X'`. Compile on the Mac with `./gradlew compileTestJava`. No client, no server, no `eula.txt`, no ssh, nothing about the box in a commit.
10. Be fast: no polishing beyond the goal, short report. Commit early and often on your branch, do not merge, rebase or push.

## Who owns what

Numbers are those of `gt.multitileentity` in the original.

| | Area | Files |
|---|---|---|
| A | Chests (0 and up, 121), safes (2000, 3000) with keys and locks, drawers (4000), lockers and charging lockers (7300, 7500), charging crafting tables (5500), crystal chargers if they are inventories only, ender garbage bin and dump, loot crate 32110 | `machine/storage/` (but the package `machine/storage/mass`), `GTStorage` |
| B | Mass storage standard, logistics, barrel, box (6000, 6200, 6983 and up), storage inserter, bookshelves (7000), bottle crates (8600) | `machine/storage/mass/`, `machine/storage/shelf/`, `GTMassStorage` |
| C | Item pipes (25002 and up), hoppers and queue hoppers (8000, 8200), long distance pipelines for items and fluids, pumps (16001) | `pipe/item/`, `machine/hopper/`, `machine/pipeline/`, `GTItemPipes`, `GTHoppers`; also `ConnectorBlock` and `ConveyorCover`, `RobotArmCover`, `StackMover` where they must know item pipes |
| D | Logistics: network of the core, logistics wire (24901), all logistics covers (1086 to 1099 and what else the original has), displays of the core, logistics drum (32072), extenders, bridges, filters (30000 to 30755) | `logistics/`, `machine/extender/`, `GTLogistics`, `LogisticsCoreBlock*`, `LogisticsCoreProcess` |
| E | All other covers (1002, 1004, 1007 to 1019, 1027 to 1031, pressure valve 2000, redstone torch and repeater, canvas), redstone wires (27000 and up), plunger, crowbar that unpacks crates and storage blocks | `cover/`, `GTCovers`, `CoverItems`, `CoverCrafting`, `wire/redstone/`, `GTRedstoneWires`, `tool/`, `GTTools`, `ToolData`, `ToolAssets` |
| F | Bedrock ores with their ore blocks, indicator flowers and rocks. Also rocks, sticks and glowtus on the ground, and flowers in general | `worldgen/bedrock/`, `worldgen/surface/`, `block/plant/`, `GTPlants`, `GTPlacedRocks`, `OreBlockTypes`, `BedrockFloor`, `DrilledRocks` |
| G | Fluids that lie in the world (oils, sea, dirty and swamp water, hot springs, gas and the like) with their buckets and behaviour, all fluid springs, ocean, river and swamp, black sand, turf, pits, nether clay and crystals, racks, coltan. The diggable ground blocks these need | `worldgen/fluid/`, `worldgen/ground/`, `block/ground/`, `GTFluids`, `GTWorldFluids`, `GTGround`, `FluidAssets` |
| H | The eight other trees with leaves, saplings, logs, beams, planks, slabs, sap holes of maple and rainbowood; dead logs (dry, rotten, mossy, frozen); all other planks, among them treated, polished and fireproof; everything crafted from those: glue barrels, wooden panels (32252 and up) and the wooden items PARITY.md lists as waiting | `block/tree/`, `GTTrees`, `worldgen/Tree*`, `worldgen/tree/`, `GTWoods`, `WoodCrafting`, `TreeCrafting`, `BathCrafting` |

## Names that others rely on

- `gregtech.logistics.LogisticsStorage` exists already. B implements it on logistics mass storage, D on the logistics drum, and D's network asks for it with `instanceof` on block entities. Nobody changes it without asking.
- All blocks of A to C are reached through NeoForge's `Capabilities.ItemHandler.BLOCK` and `FluidHandler.BLOCK`, on the sides the original allows. That is the only way movers, pipes, covers and the network see them.
- A block that takes covers says so the way existing ones do, see `CoverHosts`. A tool acts through `GTItemAbilities`. E adds the ability of the plunger as `GTItemAbilities.PLUNGE`, the only change there.
- Paths: `chest/<material>`, `safe/<material>`, `locked_safe/<material>`, `drawer/<material>`, `locker/<material>`, `charging_locker/<material>`, `mass_storage/<material>`, `logistics_mass_storage/<material>`, `hopper/<material>`, `queue_hopper/<material>`, `item_pipe/<material>/<size>`, `bookshelf/<wood>`, `bottle_crate/<wood>`, `redstone_wire/<material>`, `leaves|sapling|log|beam|planks|slab/<tree>` as for rubber, `flower/<name>`, `fluid_block/<fluid>`. If the original has two of a name, append what tells them apart.

## World generation

- `DimensionGenerator` hands one `Random` from generator to generator, and samples of 36 chunks prove that ores match. **New generators must not draw from it**, or everything after them moves. Each takes a random of its own: `ChunkRandom.create(seed ^ name.hashCode(), dimension, x, z)`. F adds the seed-aware hook to `DimensionGenerator` for that; G and H use features of their own, registered in `GTFeatures` and placed by a class of their own.
- A feature may only write to its chunk and the eight around it. Rarities, heights, sizes and biomes are the original's; old biomes are translated by `OldBiomes`.
- Test with real generated chunks in both directions: what should appear does, at the original's rate, and nothing appears where it should not.
- Do not touch generators for dungeons, hives, bushes, streets and the centre of the world. They are not part of this round.
