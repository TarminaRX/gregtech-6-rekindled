# Contracts: large machines, storage blocks and crates

Five agents work at the same time, each in its own worktree. This file says who owns what. It is deleted after the last merge.

## Rules for everybody

1. **Only touch files you own**, and create new ones. If you need a change elsewhere, describe it under "Requests" and put a tested patch into your scratchpad with its full path. Hook files (`GregTech`, `OldItems`, `GeneratedPacks`, `GregTechClient`) may get single added lines from A and B.
2. **Nobody edits** `docs/`, `README.md`, `reference/`, `Structure`, `PartRole`, or an existing test. Counts in tests grow by themselves now (`Growth`): use `Growth.check` in yours too. The log line `GROWTH` shows new numbers. An existing test that fails is a bug, yours or the test's: say which.
3. **The original is the truth.** Read it in the main checkout, `/Users/renz/Documents/Personal Projects/gregtech-port/old_ver/upstream`, which is not in your worktree. Never write there. Port loops as rules, compare in both directions.
4. **Never fake an item to make a number go up.** A recipe file must not name an item that does not exist: look items up by their old number with `OldItems.find` at generation time and leave the recipe out if one is missing, as `CircuitCrafting` does. It then appears after the merge.
5. **Run only your own tests, and those of classes you changed. Do not run the full suite.** The integrator does. Use the build box: `"/Users/renz/Documents/Personal Projects/gregtech-port/local/remote.sh" test --tests '*X'`. Compile on the Mac with `./gradlew compileTestJava`. No client, no server, no `eula.txt`, no ssh, nothing about the box in a commit.
6. Be fast: no polishing beyond the goal, short report. Commit early and often on your branch, do not merge, rebase or push.

## Who owns what

| | Area | Files |
|---|---|---|
| A | The system: main blocks, parts, forming, and how parts lead to the machine. Distillation tower, cryo distillation tower and coke oven as the first machines | `machine/multiblock/` (but the files of C and E), `GTMultiblocks`, `BasicMachineBlockEntity`, `MachineTanks`, `MachineProcess` and the rest of `machine/basic` |
| B | Storage blocks and crates | `GTStorageBlocks` and everything new for them, `MaterialItemLookup`, `MaterialAssets`, `MaterialItemTags` |
| C | Structures of all 35 kinds of large machine, as data | `machine/multiblock/structure/` |
| D | Recipes that only large machines have, fuels, and crafting recipes of all parts and main blocks | `DistillationTowerRecipes`, `CryoDistillationTowerRecipes`, `CokeOvenRecipes`, `ImplosionRecipes`, `FusionRecipes`, new fuel classes, `MultiblockCrafting` |
| E | Arithmetic of large boilers, turbines, dynamos, heat exchangers, fusion reactors and tanks, without Minecraft | `machine/multiblock/process/` |
| F | Covers: the system, the air vent, and pumps, conveyors and robot arms as covers | `cover/` (new package), `GTCovers`, `CoverItems`, `CoverCrafting`. Covers hang on block entities as NeoForge data attachments, so that the classes of A and others need no change |

## Names that others rely on

- Parts 18000 to 18299: `gregtech:wall/<material>`, `dense_wall/<material>`, `large_coil/<material>`, all others `multiblock_part/<name in snake case>`, such as `multiblock_part/heat_transmitter`, `multiblock_part/fire_bricks`.
- Main blocks: `gregtech:multiblock/<name in snake case>`, such as `multiblock/cryo_distillation_tower`. If there are several of different materials, `multiblock/<kind>/<material>`.
- `Structures.of(int mainBlock)` in `machine/multiblock/structure` gives the `Structure` of a main block by its number in the original. C provides it. A writes the three it needs in a class of its own for its tests, and the integrator switches over.
- Storage blocks: `gregtech:storage/<raw, gem, dust, ingot, plate, plate_gem, solid>/<material>`. Crates: `gregtech:crate/<...>/<material>` for 16 pieces and `gregtech:crate_64/<...>/<material>` for 64.
