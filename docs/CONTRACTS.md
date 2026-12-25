# Contracts: food, dungeons, treasure and books

Four agents work at the same time, each in its own worktree. This file says who owns what. It is deleted after the last merge. Read `docs/ARCHITECTURE.md` first, and the parts of `docs/PARITY.md` about your area.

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

| | Area | Files |
|---|---|---|
| A | Food, the last steps: another agent built it on the branch `t3/port-food-gameplay-parity`, which has `main` merged in. Its tests, what fails, what is missing | `food/`, `GTFood`, `resource/Food*`, and whatever that branch already touches |
| D | Dungeons: `WorldgenDungeonGT` with its layout, corridors, doors, entrance, pillars, barracks, and all rooms that need no other mod (workshop, bedrock mining, normal library, farms of mobs, crops and fish, storage, vault, portals to nether and end) | `worldgen/dungeon/`, `GTDungeons` |
| L | Treasure: everything of `Loader_Loot`, both the original's own kinds (`gt.flawless`, `gt.gems`, `gt.misc`, `gt.seeds`, `gt.saplings`, `gt.bottles`, `gt.books`, `gt.matdicts` and so on) and what it adds to or takes from the chests of vanilla; coins in chests; what mobs drop (dynamite, beer and the like); bags of loot; loot crate; where a ZPM comes from | `loot/`, `machine/storage/DungeonLoot`, `resource/Loot*`, `item/gadget/LootBagItem` |
| B | Books: all of `MultiItemBooks` and `Loader_Books`, with their texts, authors and pictures, reading them, material dictionaries, copying, binding printed pages, what the printer and scanner do with them, bookshelves with them, the canvas and paper items that wait for them | `book/`, `GTBooks`, `resource/Book*`, `item/PaperItem`, `PrinterRecipes`, `VisualScannerRecipes` |

## Names that others rely on

- **Kinds of treasure** are found with `DungeonLoot.byOldName()`, vanilla's by their old names such as `dungeonChest` and the original's own by names such as `gt.gems`. L registers those as loot tables `gregtech:chests/gems` and so on. D asks only through that map, by name, and leaves a chest empty while a name is missing. Chests, safes, lockers and shelves already take a kind of treasure and fill themselves for the first visitor (`machine/storage`, and `machine/storage/shelf` for D to extend if a shelf cannot do it yet).
- **Books** are found with `OldItems.find("gregtech:gt.multiitem.books", number)`. L and D use nothing else of B.
- **Everything in a dungeon** is found by its old number with `OldItems.find` or `MaterialItemLookup`. Something that is missing is left out and reported, and never stops generation.
- Food by its old numbers may be missing until A is merged. L names it anyway through `OldItems.find` at generation time, so that it appears afterwards.
